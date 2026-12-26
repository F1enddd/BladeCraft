import unittest
from test_instance import allowed


class RuleTest(unittest.TestCase):
    def test_windows_rules(self):
        self.assertTrue(allowed(None))
        self.assertTrue(allowed([{"action": "allow", "os": {"name": "windows"}}]))
        self.assertFalse(allowed([{"action": "allow", "os": {"name": "linux"}}]))
        self.assertFalse(allowed([{"action": "allow", "features": {"is_demo_user": True}}]))

    def test_last_matching_rule_wins(self):
        self.assertFalse(allowed([{"action": "allow"}, {"action": "disallow"}]))


if __name__ == "__main__":
    unittest.main()
