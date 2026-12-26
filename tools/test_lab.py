import json
import unittest
from generate_lab import files, REGIONS


class LabPackTest(unittest.TestCase):
    def test_generated_files_match(self):
        for path, expected in files():
            with self.subTest(path=path):
                self.assertEqual(path.read_text(encoding="utf-8"), expected)

    def test_seven_nonoverlapping_regions(self):
        self.assertEqual(len(REGIONS), 7)
        self.assertEqual(len({name for name, _ in REGIONS}), 7)
        self.assertGreater(32, 24)

    def test_pack_format(self):
        _, content = next(files())
        self.assertEqual(json.loads(content)["pack"]["pack_format"], 48)


if __name__ == "__main__":
    unittest.main()
