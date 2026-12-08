import hashlib
import json
import os
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
import zipfile

from tools import release
from tools import prepare_ci_mods


class ReleaseTests(unittest.TestCase):
    def setUp(self):
        temp_root = release.ROOT / "build/tmp/release-tests"
        temp_root.mkdir(parents=True, exist_ok=True)
        self.temp = tempfile.TemporaryDirectory(dir=temp_root)
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.commit = "a" * 40
        self.jar = self.root / "build/libs/example-1.0.0.jar"
        self.jar.parent.mkdir(parents=True)
        with zipfile.ZipFile(self.jar, "w") as archive:
            archive.writestr("META-INF/neoforge.mods.toml", '[[mods]]\nmodId="cbc_gc"\nversion="1.0.0"\n')
            archive.writestr("LICENSE", "fixture")
            archive.writestr("Example.class", b"fixture")
        (self.root / "gradle.properties").write_text("mod_id=cbc_gc\nmod_version=1.0.0\n", encoding="utf-8")
        config = self.root / "src/main/resources/META-INF/neoforge.mods.toml"
        config.parent.mkdir(parents=True)
        config.write_text('[[dependencies.${mod_id}]]\nmodId="create"\ntype="required"\n', encoding="utf-8")
        (self.root / "gradle").mkdir()
        (self.root / "gradle/release-dependencies.json").write_text(json.dumps([
            {"modId": "create", "type": "required", "modrinth": "LNytGWDc", "curseforge": "create"}
        ]), encoding="utf-8")
        notes = self.root / "build/release/CHANGELOG.md"
        notes.parent.mkdir()
        notes.write_text("# Fixture\n", encoding="utf-8")
        self.metadata = {
            "version": "1.0.0", "tag": "v1.0.0", "channel": "release", "name": "Fixture",
            "minecraft": "1.21.1", "loader": "neoforge", "java": 21, "modId": "cbc_gc",
            "commit": self.commit, "artifact": "build/libs/example-1.0.0.jar",
            "sha256": hashlib.sha256(self.jar.read_bytes()).hexdigest(),
            "changelogSha256": hashlib.sha256(notes.read_bytes()).hexdigest()
        }
        self.env = {
            "RELEASES_ENABLED": "true", "RELEASE_CONFIRM": "v1.0.0",
            "GITHUB_TOKEN": "fixture", "MODRINTH_TOKEN": "fixture", "CURSEFORGE_TOKEN": "fixture",
            "MODRINTH_PROJECT_ID": "AbCd1234", "CURSEFORGE_PROJECT_ID": "123456",
            "GITHUB_REPOSITORY": "example/project"
        }

    def git_stub(self, *args, **kwargs):
        if args[0] == "status":
            return ""
        if args[0] == "log":
            return "abc1234 Change one\ndef5678 Change two"
        if not kwargs.get("check", True):
            return 0
        return self.commit

    def reserve(self, replies):
        with patch.dict(os.environ, self.env, clear=True), patch.object(release, "git", side_effect=self.git_stub), \
                patch.object(release, "api", side_effect=replies) as api:
            release.reserve(self.metadata, self.root)
            return api.call_args_list

    def test_channels(self):
        for value, expected in [("1.2.3", "release"), ("1.2.3-alpha.1", "alpha"), ("1.2.3-beta.0", "beta")]:
            self.assertEqual(expected, release.channel(value))

    def test_invalid_versions(self):
        for value in ["latest", "1.2", "1.2.3-rc.1", "1.2.3-alpha", "01.2.3", "1.2.3\nPOST"]:
            with self.assertRaises(ValueError):
                release.channel(value)

    def test_valid_built_jar(self):
        with patch.object(release, "git", return_value=self.commit):
            self.assertEqual(self.jar.resolve(), release.validate_metadata(self.metadata, self.root))

    def test_jar_checksum_change_is_rejected(self):
        self.jar.write_bytes(b"tampered")
        with patch.object(release, "git", return_value=self.commit), self.assertRaisesRegex(ValueError, "checksum"):
            release.validate_metadata(self.metadata, self.root)

    def test_version_tag_channel_must_agree(self):
        self.metadata["tag"] = "v9.9.9"
        with self.assertRaises(ValueError):
            release.validate_metadata(self.metadata, self.root)

    def test_wrong_commit_rejected(self):
        with patch.object(release, "git", return_value="b" * 40), self.assertRaisesRegex(ValueError, "different commit"):
            release.validate_metadata(self.metadata, self.root)

    def test_artifact_cannot_escape_build_libs(self):
        self.metadata["artifact"] = "../outside.jar"
        with patch.object(release, "git", return_value=self.commit), self.assertRaisesRegex(ValueError, "build/libs"):
            release.validate_metadata(self.metadata, self.root)

    def test_embedded_version_is_checked(self):
        with zipfile.ZipFile(self.jar, "w") as archive:
            archive.writestr("META-INF/neoforge.mods.toml", '[[mods]]\nmodId="cbc_gc"\nversion="2.0.0"\n')
        self.metadata["sha256"] = hashlib.sha256(self.jar.read_bytes()).hexdigest()
        with patch.object(release, "git", return_value=self.commit), self.assertRaisesRegex(ValueError, "Embedded"):
            release.validate_metadata(self.metadata, self.root)

    def test_dependency_mapping_matches_toml(self):
        self.assertEqual("required", release.validate_dependencies(self.root)[0]["type"])
        path = self.root / "gradle/release-dependencies.json"
        path.write_text("[]", encoding="utf-8")
        with self.assertRaisesRegex(ValueError, "relation"):
            release.validate_dependencies(self.root)

    def test_real_project_dependency_mapping(self):
        release.validate_dependencies()

    def test_release_lock_prevents_any_api_call(self):
        self.env["RELEASES_ENABLED"] = "false"
        with patch.dict(os.environ, self.env, clear=True), patch.object(release, "api") as api, self.assertRaises(ValueError):
            release.reserve(self.metadata, self.root)
        api.assert_not_called()

    def test_missing_project_id_prevents_any_api_call(self):
        self.env["MODRINTH_PROJECT_ID"] = ""
        with patch.dict(os.environ, self.env, clear=True), patch.object(release, "git", side_effect=self.git_stub), \
                patch.object(release, "api") as api, self.assertRaises(ValueError):
            release.reserve(self.metadata, self.root)
        api.assert_not_called()

    def test_changed_changelog_is_rejected(self):
        (self.root / "build/release/CHANGELOG.md").write_text("changed", encoding="utf-8")
        with self.assertRaisesRegex(ValueError, "Changelog"):
            self.reserve([])

    def test_existing_reservation_blocks_all_uploads(self):
        with self.assertRaisesRegex(ValueError, "already reserved"):
            self.reserve([{"ref": "existing"}])

    def test_existing_draft_or_published_release_blocks(self):
        for draft in (True, False):
            with self.assertRaisesRegex(ValueError, "already exists"):
                self.reserve([None, [{"tag_name": "v1.0.0", "draft": draft}]])

    def test_existing_modrinth_version_blocks(self):
        with self.assertRaisesRegex(ValueError, "Modrinth"):
            self.reserve([None, [], [{"version_number": "1.0.0"}]])

    def test_reservation_is_atomic_and_writes_only_after_all_checks(self):
        calls = self.reserve([None, [], [], {"sha": "c" * 40}, {"ref": "created"}])
        self.assertEqual(5, len(calls))
        self.assertEqual("POST", calls[-1].args[2])
        self.assertEqual("refs/tags/publish-reserved/v1.0.0", calls[-1].args[3]["ref"])
        self.assertEqual(self.commit, calls[-2].args[3]["object"])

    def test_api_failure_cannot_create_reservation(self):
        with self.assertRaisesRegex(RuntimeError, "offline"):
            self.reserve([None, [], RuntimeError("offline")])

    def test_previous_release_skips_drafts_and_current_version(self):
        rows = [
            {"tag_name": "v1.0.0", "draft": False, "published_at": "2026-03-01"},
            {"tag_name": "v0.9.9", "draft": True, "published_at": "2026-02-01"},
            {"tag_name": "v0.9.0-beta.1", "draft": False, "published_at": "2026-01-01"},
        ]
        with patch.object(release, "git", side_effect=self.git_stub):
            self.assertEqual("v0.9.0-beta.1", release.previous_release(self.metadata, rows, self.root))

    def test_first_release_changelog(self):
        with patch.object(release, "git", side_effect=self.git_stub):
            text = release.changelog(self.metadata, None, "example/project", self.root)
        self.assertIn("First release", text)
        self.assertIn("- abc1234 Change one", text)
        self.assertIn("by Ruby", text)
        self.assertIn("AFL-3.0", text)
        self.assertIn(f"https://github.com/example/project/tree/{self.commit}", text)

    def test_previous_release_changelog_has_diff_and_commit_range(self):
        with patch.object(release, "git", side_effect=self.git_stub) as git:
            text = release.changelog(self.metadata, "v0.9.0", "example/project", self.root)
        self.assertIn("v0.9.0...v1.0.0", text)
        self.assertIn(f"refs/tags/v0.9.0..{self.commit}", git.call_args.args)

    def test_offline_preview_makes_no_http_calls(self):
        def fake_git(*args, **kwargs):
            return "" if args[0] == "tag" else self.git_stub(*args, **kwargs)
        with patch.dict(os.environ, {}, clear=True), patch.object(release, "git", side_effect=fake_git), \
                patch.object(release, "api") as api:
            release.prepare(self.metadata, offline=True, root=self.root)
        api.assert_not_called()
        self.assertTrue((self.root / "build/release/metadata.json").is_file())

    def test_wrong_workflow_tag_rejected(self):
        with patch.dict(os.environ, {"REQUESTED_TAG": "v7.0.0"}, clear=True), \
                patch.object(release, "git", side_effect=self.git_stub), self.assertRaisesRegex(ValueError, "Requested tag"):
            release.prepare(self.metadata, offline=True, root=self.root)

    def test_locked_mod_inputs_are_exact_local_artifacts(self):
        rows = json.loads((release.ROOT / "gradle/ci-mods.json").read_text(encoding="utf-8"))
        self.assertEqual(6, len(rows))
        self.assertEqual(6, len({r["filename"] for r in rows}))
        for row in rows:
            self.assertRegex(row["sha512"], r"^[0-9a-f]{128}$")
            self.assertTrue(row["url"].startswith("https://cdn.modrinth.com/data/"))

    def test_dependency_downloader_refuses_to_overwrite_wrong_local_file(self):
        (self.root / "gradle/ci-mods.json").write_text(json.dumps([{
            "filename": "example.jar", "url": "https://cdn.modrinth.com/data/example.jar", "sha512": "0" * 128
        }]), encoding="utf-8")
        dest = self.root / "run/client/mods"
        dest.mkdir(parents=True)
        (dest / "example.jar").write_bytes(b"local user file")
        with self.assertRaisesRegex(ValueError, "refusing to overwrite"):
            prepare_ci_mods.prepare(self.root)
        self.assertEqual(b"local user file", (dest / "example.jar").read_bytes())

    def verify_fixture(self, digest=None):
        folder = self.root / "build/publishMods"
        folder.mkdir(exist_ok=True)
        receipts = {
            "publishModrinth": {"type": "modrinth", "projectId": "AbCd1234", "id": "version1"},
            "publishCurseforge": {"type": "curseforge", "projectId": "123456", "fileId": 123},
            "publishGithub": {"type": "github", "repository": "example/project", "releaseId": 123}
        }
        for task, result in receipts.items():
            (folder / f"{task}.json").write_text(json.dumps(result), encoding="utf-8")
        return [
            {"draft": False, "assets": [{"name": self.jar.name, "size": self.jar.stat().st_size,
                                       "digest": digest or "sha256:" + self.metadata["sha256"]}]},
            [{"version_number": "1.0.0", "files": [{"hashes": {
                "sha512": hashlib.sha512(self.jar.read_bytes()).hexdigest()}}]}]
        ]

    def test_verification_matches_real_receipts_and_uploaded_artifact_hashes(self):
        replies = self.verify_fixture()
        with patch.dict(os.environ, self.env, clear=True), patch.object(release, "git", side_effect=self.git_stub), \
                patch.object(release, "api", side_effect=replies) as api:
            release.verify(self.metadata, self.root)
        self.assertEqual(2, api.call_count)
        self.assertTrue(all(len(c.args) < 3 for c in api.call_args_list))  # GET only

    def test_verification_rejects_mismatched_github_asset(self):
        replies = self.verify_fixture(digest="sha256:wrong")
        with patch.dict(os.environ, self.env, clear=True), patch.object(release, "git", side_effect=self.git_stub), \
                patch.object(release, "api", side_effect=replies), self.assertRaisesRegex(ValueError, "digest"):
            release.verify(self.metadata, self.root)


if __name__ == "__main__":
    unittest.main()
