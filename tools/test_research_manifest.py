import json
import unittest
from pathlib import Path


class ResearchManifestTest(unittest.TestCase):
    def test_pinned_group(self):
        path = Path(__file__).resolve().parents[1] / "test-lab" / "research-mods.json"
        manifest = json.loads(path.read_text(encoding="utf-8"))
        self.assertEqual(manifest["minecraft"], "1.21.1")
        self.assertEqual(manifest["loader_version"], "0.19.3")
        mods = manifest["mods"]
        ids = {m["project_id"] for m in mods}
        self.assertEqual(len(ids), len(mods))
        self.assertEqual(len({m["filename"] for m in mods}), len(mods))
        for mod in mods:
            with self.subTest(mod=mod["project"]):
                self.assertTrue(set(mod["required"]).issubset(ids))
                self.assertRegex(mod["sha512"], r"^[0-9a-f]{128}$")
                self.assertTrue(mod["url"].startswith("https://cdn.modrinth.com/"))


if __name__ == "__main__":
    unittest.main()
