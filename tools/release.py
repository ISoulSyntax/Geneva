"""Release preparation / fail-closed at-most-once gate. Python 3.11+, stdlib only.

prepare and verify are read-only on remote services; ONLY reserve writes a Git tag.
No upload, token output, tag deletion, overwrite or automatic retry is implemented here.
"""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tomllib
from urllib.error import HTTPError, URLError
from urllib.parse import quote
from urllib.request import Request, urlopen
import zipfile

ROOT = Path(__file__).resolve().parents[1]
GH = "https://api.github.com"
MR = "https://api.modrinth.com/v2"
VERSION = re.compile(r"(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)(?:-(alpha|beta)\.(0|[1-9]\d*))?")


def git(*args, root=ROOT, check=True):
    result = subprocess.run(["git", *args], cwd=root, check=check, capture_output=True, text=True, encoding="utf-8")
    return result.stdout.strip() if check else result.returncode


def api(url, token="", method="GET", body=None, allow_404=False):
    headers = {"User-Agent": "ISoulSyntax/Geneva-release", "Accept": "application/json"}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    data = None if body is None else json.dumps(body).encode()
    if data is not None:
        headers["Content-Type"] = "application/json"
    try:
        with urlopen(Request(url, data=data, headers=headers, method=method), timeout=60) as response:
            return json.load(response)
    except HTTPError as exc:
        if allow_404 and exc.code == 404:
            return None
        # Do not log request headers, tokens or response bodies.
        raise RuntimeError(f"{method} {url}: HTTP {exc.code}; stopped, no retry") from None
    except URLError:
        raise RuntimeError(f"{method} {url}: network failure; stopped, no retry") from None


def repository():
    repo = os.environ.get("GITHUB_REPOSITORY", "ISoulSyntax/Geneva")
    if not re.fullmatch(r"[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+", repo):
        raise ValueError("Invalid GITHUB_REPOSITORY")
    return repo


def channel(version):
    match = VERSION.fullmatch(version)
    if not match:
        raise ValueError("mod_version must be X.Y.Z, X.Y.Z-alpha.N or X.Y.Z-beta.N")
    return match.group(4) or "release"


def validate_metadata(metadata, root=ROOT):
    version = metadata["version"]
    if metadata["tag"] != "v" + version or metadata["channel"] != channel(version):
        raise ValueError("Version, release tag and channel do not agree")
    if (metadata["minecraft"], metadata["loader"], metadata["java"]) != ("1.21.1", "neoforge", 21):
        raise ValueError("This pipeline targets Minecraft 1.21.1 / NeoForge / Java 21 only")
    if metadata["commit"] != git("rev-parse", "HEAD", root=root):
        raise ValueError("Artifact was built from a different commit")
    properties = dict(re.findall(r"^(\w+)=(.*)$", (root / "gradle.properties").read_text(encoding="utf-8"), re.M))
    if properties["mod_version"] != version or properties["mod_id"] != metadata["modId"]:
        raise ValueError("Gradle properties do not match the built artifact")
    path = (root / metadata["artifact"]).resolve()
    if not path.is_relative_to((root / "build/libs").resolve()) or path.suffix != ".jar":
        raise ValueError("Primary artifact must be a JAR in build/libs")
    if hashlib.sha256(path.read_bytes()).hexdigest() != metadata["sha256"]:
        raise ValueError("Built JAR checksum does not match metadata")
    with zipfile.ZipFile(path) as archive:
        config = tomllib.loads(archive.read("META-INF/neoforge.mods.toml").decode("utf-8"))
        mods = [m for m in config["mods"] if m["modId"] == metadata["modId"]]
        if len(mods) != 1 or mods[0]["version"] != version:
            raise ValueError("Embedded mod version does not match release version")
        if not any(n.endswith(".class") for n in archive.namelist()) or "LICENSE" not in archive.namelist():
            raise ValueError("Not a compiled, licensed mod JAR")
    return path


def validate_dependencies(root=ROOT):
    """Keep release relations aligned with existing TOML, without editing game metadata."""
    template = (root / "src/main/resources/META-INF/neoforge.mods.toml").read_text(encoding="utf-8")
    template = re.sub(r"\$\{(\w+)\}", lambda m: "cbc_gc" if m[1] == "mod_id" else "placeholder", template)
    deps = tomllib.loads(template)["dependencies"]["cbc_gc"]
    configured = json.loads((root / "gradle/release-dependencies.json").read_text(encoding="utf-8"))
    mapped = {d["modId"]: d for d in configured}
    if len(mapped) != len(configured):
        raise ValueError("Duplicate release dependency")
    for dep in deps:
        if dep["modId"] in ("minecraft", "neoforge"):
            continue
        if mapped.get(dep["modId"], {}).get("type") != dep["type"]:
            raise ValueError(f"Missing/wrong release relation: {dep['modId']}")
    for dep in configured:
        if dep["type"] not in ("required", "optional") or not dep["modrinth"] or not dep["curseforge"]:
            raise ValueError("Invalid release dependency mapping")
    return configured


def releases(repo, token):
    result = []
    for page in range(1, 101):
        rows = api(f"{GH}/repos/{repo}/releases?per_page=100&page={page}", token)
        if not isinstance(rows, list):
            raise ValueError("Unexpected GitHub release list")
        result.extend(rows)
        if len(rows) < 100:
            return result
    raise ValueError("Release pagination limit reached; refusing an incomplete duplicate check")


def previous_release(metadata, rows, root=ROOT):
    candidates = sorted((r for r in rows if not r["draft"] and r["tag_name"] != metadata["tag"]),
                        key=lambda r: r.get("published_at") or "", reverse=True)
    for release in candidates:
        tag = release["tag_name"]
        if not VERSION.fullmatch(tag.removeprefix("v")) or not tag.startswith("v"):
            continue
        ref = f"refs/tags/{tag}"
        if git("rev-parse", "--verify", ref, root=root, check=False) != 0:
            raise ValueError(f"Release tag {tag} is missing locally; fetch full history and tags")
        if git("merge-base", "--is-ancestor", ref, metadata["commit"], root=root, check=False) == 0:
            return tag
    return None


def changelog(metadata, previous, repo, root=ROOT):
    revision = f"refs/tags/{previous}..{metadata['commit']}" if previous else metadata["commit"]
    log = git("log", "--reverse", "--format=%h %s", revision, "--", root=root)
    lines = [f"# {metadata['name']} {metadata['version']}", "",
             f"Minecraft {metadata['minecraft']} · NeoForge · Java {metadata['java']} · {metadata['channel']}", ""]
    lines.append(f"Changes since `{previous}`:" if previous else "First release: available project history.")
    lines.append("")
    lines.extend(f"- {line}" for line in log.splitlines())
    if not log:
        lines.append("- No new commits.")
    if previous:
        lines.extend(["", f"[Full changelog](https://github.com/{repo}/compare/{previous}...{metadata['tag']})"])
    lines.extend(["", f"Commit: `{metadata['commit']}`", ""])
    lines.extend(["## Attribution and source", "",
                  'Based on [CBC: Chemical Warfare](https://www.curseforge.com/minecraft/mc-mods/cbc-chemical-warfare) by Ruby.',
                  "Modified NeoForge port by White_250. Licensed under AFL-3.0; see LICENSE in the JAR.",
                  f"[Source for this build](https://github.com/{repo}/tree/{metadata['commit']}).", ""])
    return "\n".join(lines)


def prepare(metadata, offline=False, root=ROOT):
    validate_metadata(metadata, root)
    validate_dependencies(root)
    requested = os.environ.get("REQUESTED_TAG", "")
    if os.environ.get("GITHUB_REF_TYPE") == "tag":
        requested = os.environ.get("GITHUB_REF_NAME", "")
    if requested and requested != metadata["tag"]:
        raise ValueError(f"Requested tag {requested} differs from Gradle version {metadata['tag']}")
    repo = repository()
    if offline:
        tags = git("tag", "--merged", metadata["commit"], "--list", "v*", "--sort=-creatordate", root=root)
        rows = [{"draft": False, "tag_name": tag, "published_at": ""}
                for tag in tags.splitlines() if tag]
        print("Offline preview: previous reachable version tag, not verified as a GitHub Release.")
    else:
        rows = releases(repo, os.environ.get("GITHUB_TOKEN", ""))
    previous = previous_release(metadata, rows, root)
    text = changelog(metadata, previous, repo, root)
    folder = root / "build/release"
    folder.mkdir(parents=True, exist_ok=True)
    (folder / "CHANGELOG.md").write_text(text, encoding="utf-8")
    notes_hash = hashlib.sha256(text.encode("utf-8")).hexdigest()
    metadata["changelogSha256"] = notes_hash
    metadata["previousRelease"] = previous
    (folder / "metadata.json").write_text(json.dumps(metadata, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    if os.environ.get("GITHUB_OUTPUT"):
        with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as output:
            for key in ("version", "tag", "channel", "artifact", "sha256"):
                output.write(f"{key}={metadata[key]}\n")
    print(f"Prepared {metadata['tag']} ({metadata['channel']}), previous release: {previous or 'none'}")


def reserve(metadata, root=ROOT):
    """One permanent, atomic reservation per version, including partially failed uploads."""
    if os.environ.get("RELEASES_ENABLED") != "true" or os.environ.get("RELEASE_CONFIRM") != metadata["tag"]:
        raise ValueError("Real publishing is locked; explicit enable + exact tag confirmation required")
    validate_metadata(metadata, root)
    validate_dependencies(root)
    repo = repository()
    required = ("GITHUB_TOKEN", "MODRINTH_TOKEN", "CURSEFORGE_TOKEN", "MODRINTH_PROJECT_ID", "CURSEFORGE_PROJECT_ID")
    if any(not os.environ.get(name, "").strip() for name in required):
        raise ValueError("Both project IDs and all three tokens are required")
    mr_id, cf_id = os.environ["MODRINTH_PROJECT_ID"], os.environ["CURSEFORGE_PROJECT_ID"]
    if not re.fullmatch(r"[A-Za-z0-9]{8}", mr_id) or not re.fullmatch(r"[1-9]\d*", cf_id):
        raise ValueError("Use Modrinth's 8-character project ID and CurseForge's numeric project ID")
    if git("status", "--porcelain", "--untracked-files=no", root=root):
        raise ValueError("Tracked working tree changes: release only from a clean tagged commit")
    tag = metadata["tag"]
    if git("rev-parse", "--verify", f"refs/tags/{tag}^{{commit}}", root=root) != metadata["commit"]:
        raise ValueError("Release tag must exist and point at the built commit")
    text = (root / "build/release/CHANGELOG.md").read_bytes()
    if hashlib.sha256(text).hexdigest() != metadata.get("changelogSha256"):
        raise ValueError("Changelog differs from the prepared release manifest")
    token = os.environ["GITHUB_TOKEN"]
    ref = f"tags/publish-reserved/{tag}"
    if api(f"{GH}/repos/{repo}/git/ref/{quote(ref, safe='/')}", token, allow_404=True) is not None:
        raise ValueError(f"{tag} was already reserved; do not retry an uncertain or completed upload")
    for release in releases(repo, token):
        if release["tag_name"] == tag:
            raise ValueError(f"GitHub Release {tag} already exists (possibly a draft)")
    versions = api(f"{MR}/project/{mr_id}/version", os.environ["MODRINTH_TOKEN"])
    if not isinstance(versions, list):
        raise ValueError("Unexpected Modrinth version list")
    for version in versions:
        if version["version_number"].removeprefix("v") == metadata["version"]:
            raise ValueError("This version already exists on Modrinth")
    # CurseForge's upload API has no file-list endpoint. The permanent reservation
    # provides at-most-once semantics for ALL uploads through this pipeline.
    # External/manual uploads must never reuse versions managed by this pipeline.
    # No automatic retry of this POST or of the subsequent ref creation.
    marker = api(f"{GH}/repos/{repo}/git/tags", token, "POST", {
        "tag": f"publish-reserved/{tag}", "message": json.dumps(metadata, sort_keys=True),
        "object": metadata["commit"], "type": "commit",
    })
    api(f"{GH}/repos/{repo}/git/refs", token, "POST", {"ref": f"refs/{ref}", "sha": marker["sha"]})
    print(f"Reserved {tag} before uploads. Keep refs/{ref}, even if a platform upload fails.")


def verify(metadata, root=ROOT):
    """Read-only check of publish results; a network/approval delay never triggers re-upload."""
    artifact = validate_metadata(metadata, root)
    expected = {"publishModrinth": "modrinth", "publishCurseforge": "curseforge", "publishGithub": "github"}
    for task, platform in expected.items():
        path = root / f"build/publishMods/{task}.json"
        result = json.loads(path.read_text(encoding="utf-8"))
        # Exact response keys are produced by Mod Publish Plugin and archived by the workflow.
        if not result or result.get("type") != platform or "dry-run" in json.dumps(result):
            raise ValueError(f"{platform}: missing real publish receipt")
        if platform == "curseforge" and (result.get("projectId") != os.environ["CURSEFORGE_PROJECT_ID"]
                                        or not isinstance(result.get("fileId"), int) or result["fileId"] <= 0):
            raise ValueError("Invalid CurseForge accepted-file receipt")
        if platform == "modrinth" and (result.get("projectId") != os.environ["MODRINTH_PROJECT_ID"] or not result.get("id")):
            raise ValueError("Invalid Modrinth receipt")
        if platform == "github" and (result.get("repository") != repository() or result.get("releaseId", 0) <= 0):
            raise ValueError("Invalid GitHub receipt")
        print(f"{platform} publish receipt: {path.relative_to(root)}")
    release = api(f"{GH}/repos/{repository()}/releases/tags/{metadata['tag']}", os.environ["GITHUB_TOKEN"])
    assets = [a for a in release["assets"] if a["name"] == artifact.name]
    if release["draft"] or len(assets) != 1 or assets[0]["size"] != artifact.stat().st_size:
        raise ValueError("GitHub release is draft or main artifact missing")
    if assets[0].get("digest") and assets[0]["digest"] != "sha256:" + metadata["sha256"]:
        raise ValueError("GitHub asset digest differs from the tested JAR")
    rows = api(f"{MR}/project/{os.environ['MODRINTH_PROJECT_ID']}/version", os.environ["MODRINTH_TOKEN"])
    sha512 = hashlib.sha512(artifact.read_bytes()).hexdigest()
    if not any(row["version_number"] == metadata["version"] and any(
            file["hashes"].get("sha512") == sha512 for file in row["files"]) for row in rows):
        raise ValueError("Modrinth has not returned the uploaded version; inspect before taking action")
    print("GitHub and Modrinth verified. CurseForge upload accepted; moderation can delay visibility.")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("command", choices=("prepare", "reserve", "verify"))
    parser.add_argument("--metadata", default="build/release/metadata.json")
    parser.add_argument("--offline", action="store_true", help="prepare only: no remote reads or writes")
    args = parser.parse_args()
    if args.offline and args.command != "prepare":
        parser.error("--offline is valid only for prepare")
    metadata = json.loads(Path(args.metadata).read_text(encoding="utf-8"))
    if args.command == "prepare":
        prepare(metadata, args.offline)
    elif args.command == "reserve":
        reserve(metadata)
    else:
        verify(metadata)


if __name__ == "__main__":
    try:
        main()
    except (ValueError, RuntimeError, KeyError, OSError, subprocess.CalledProcessError, zipfile.BadZipFile) as exc:
        print(f"Release stopped: {exc}", file=sys.stderr)
        sys.exit(1)
