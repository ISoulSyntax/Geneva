import unittest
from unittest.mock import patch
from tools import check_publication_projects as projects


class ProjectAuditTests(unittest.TestCase):
    def setUp(self):
        self.env = {"MODRINTH_PROJECT_ID": "n5MiKwwZ", "CURSEFORGE_PROJECT_ID": "1860982",
                    "MODRINTH_TOKEN": "fixture-mr", "CURSEFORGE_TOKEN": "fixture-cf"}

    def test_only_documented_read_only_endpoints_are_used(self):
        with patch.object(projects, "get", side_effect=[(200, {
            "id": "n5MiKwwZ", "license": {"id": "AFL-3.0"}, "body": "Original by Ruby"
        }), (200, [])]) as get:
            result = projects.check(self.env)
        self.assertTrue(result["modrinth"]["idMatches"])
        self.assertTrue(result["modrinth"]["originalAuthorMentioned"])
        self.assertTrue(result["curseforge"]["tokenReadAccess"])
        self.assertFalse(result["curseforge"]["projectAccessVerified"])
        self.assertEqual(["https://api.modrinth.com/v2/project/n5MiKwwZ",
                          "https://minecraft.curseforge.com/api/game/versions"],
                         [call.args[0] for call in get.call_args_list])
        self.assertNotIn("fixture", str(result))

    def test_private_or_unavailable_project_is_not_reported_as_verified(self):
        with patch.object(projects, "get", side_effect=[(404, None), (403, None)]):
            result = projects.check(self.env)
        self.assertEqual(404, result["modrinth"]["httpStatus"])
        self.assertNotIn("idMatches", result["modrinth"])
        self.assertFalse(result["curseforge"]["tokenReadAccess"])

    def test_invalid_id_cannot_be_used_in_a_url(self):
        self.env["MODRINTH_PROJECT_ID"] = "../other"
        with patch.object(projects, "get") as get, self.assertRaises(ValueError):
            projects.check(self.env)
        get.assert_not_called()
