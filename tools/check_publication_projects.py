"""Read-only publication diagnostics. Never call upload APIs or print tokens/bodies."""
import json
import os
from pathlib import Path
import re
from urllib.error import HTTPError, URLError
from urllib.request import Request, urlopen


def get(url, headers):
    try:
        with urlopen(Request(url, headers={"User-Agent": "ISoulSyntax/Geneva-audit", **headers}), timeout=60) as response:
            return response.status, json.load(response)
    except HTTPError as exc:
        return exc.code, None
    except (URLError, ValueError):
        return "network_or_json_error", None


def check(env=os.environ):
    mr, cf = env.get("MODRINTH_PROJECT_ID", ""), env.get("CURSEFORGE_PROJECT_ID", "")
    report = {"readOnly": True, "modrinth": {"id": mr}, "curseforge": {"id": cf}}
    if not re.fullmatch(r"[A-Za-z0-9]{8}", mr) or not re.fullmatch(r"[1-9]\d*", cf):
        raise ValueError("Invalid project ID format")
    mr_token, cf_token = env.get("MODRINTH_TOKEN", ""), env.get("CURSEFORGE_TOKEN", "")
    report["modrinth"]["tokenPresent"] = bool(mr_token)
    report["curseforge"]["tokenPresent"] = bool(cf_token)
    status, project = get(f"https://api.modrinth.com/v2/project/{mr}",
                          {"Authorization": mr_token} if mr_token else {})
    report["modrinth"]["httpStatus"] = status
    if status == 200 and isinstance(project, dict):
        for key in ("id", "slug", "title", "status", "project_type", "game_versions", "loaders", "source_url"):
            report["modrinth"][key] = project.get(key)
        report["modrinth"]["license"] = project.get("license", {}).get("id")
        report["modrinth"]["originalAuthorMentioned"] = "ruby" in project.get("body", "").lower()
        report["modrinth"]["idMatches"] = project.get("id") == mr
    # The Upload API documents a read-only game-version endpoint, NOT project
    # metadata/permission discovery. This tests token access, not project ownership.
    if cf_token:
        status, versions = get("https://minecraft.curseforge.com/api/game/versions",
                               {"X-Api-Token": cf_token})
        report["curseforge"]["gameVersionsHttpStatus"] = status
        report["curseforge"]["tokenReadAccess"] = status == 200 and isinstance(versions, list)
    report["curseforge"]["projectAccessVerified"] = False
    report["curseforge"]["limitation"] = (
        "Upload API has no documented read-only project lookup. Confirm ID, ownership, "
        "license and upload permission in the author dashboard; no test upload was attempted.")
    return report


if __name__ == "__main__":
    report = check()
    folder = Path("build/release")
    folder.mkdir(parents=True, exist_ok=True)
    (folder / "project-access-audit.json").write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(report, indent=2))
    summary = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary:
        with open(summary, "a", encoding="utf-8") as stream:
            stream.write("## Read-only project audit\n\n```json\n" + json.dumps(report, indent=2) + "\n```\n")
