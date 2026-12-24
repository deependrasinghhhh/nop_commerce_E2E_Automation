import unittest

from verify_jenkins import verify_build


class JenkinsBuildTests(unittest.TestCase):
    def setUp(self):
        self.args = ("a" * 40, "suites/regression.xml", "chromium")
        self.params = [dict(name=k, value=v) for k, v in zip(("EXPECTED_SHA", "SUITE", "BROWSER"), self.args)]
        self.actions = [None, {"parameters": self.params}, {"lastBuiltRevision": {"SHA1": self.args[0]}}]
        self.build = {"building": False, "result": "SUCCESS", "actions": self.actions}

    def test_matching_result(self):
        verify_build(self.build, *self.args)

    def test_premature_or_unsuccessful(self):
        for override in ({"building": True}, {"result": "UNSTABLE"}, {"result": "FAILURE"}):
            self.assertRaises(ValueError, verify_build, self.build | override, *self.args)

    def test_revision_must_be_unique_and_exact(self):
        other = {"lastBuiltRevision": {"SHA1": "b" * 40}}
        for actions in (self.actions[:-1], self.actions[:-1] + [other], self.actions + [other]):
            self.assertRaises(ValueError, verify_build, self.build | {"actions": actions}, *self.args)

    def test_parameter_mismatch(self):
        for param in self.params:
            original = param["value"]
            param["value"] = "different"
            self.assertRaises(ValueError, verify_build, self.build, *self.args)
            param["value"] = original
