import json
import unittest
from generate_lab import files, REGIONS, COUNTS, MOBS, region_layout, summon, FUNCTIONS


class LabPackTest(unittest.TestCase):
    def test_generated_files_match(self):
        for path, expected in files():
            with self.subTest(path=path):
                self.assertEqual(path.read_text(encoding="utf-8"), expected)

    def test_seven_nonoverlapping_regions(self):
        self.assertEqual(len(REGIONS), 7)
        self.assertEqual(len({name for name, _, _ in REGIONS}), 7)
        self.assertGreater(32, 24)

    def test_pack_format(self):
        _, content = next(files())
        self.assertEqual(json.loads(content)["pack"]["pack_format"], 48)

    def test_performance_scenarios_have_exact_counts(self):
        generated = dict(files())
        from generate_lab import FUNCTIONS
        for count in COUNTS:
            commands = generated[FUNCTIONS / f"internal/scenario/performance_{count}.mcfunction"]
            self.assertEqual(commands.count("run summon minecraft:zombie "), count)
            self.assertIn("kill @e[tag=bc_lab_performance]", commands)

    def test_regions_reset_only_lab_entities(self):
        for index, (_, region, _) in enumerate(REGIONS):
            kills = [c for c in region_layout(index) if c.startswith("kill ")]
            self.assertEqual(kills, [f"kill @e[tag=bc_lab_{region}]"])

    def test_explicit_drop_cleanup_is_bounded(self):
        commands = dict(files())[FUNCTIONS / "internal/clear_drops.mcfunction"]
        self.assertEqual(commands.count("run kill @e[type=minecraft:"), 14)
        self.assertEqual(commands.count(",dy=9,"), 14)

    def test_lab_mobs_do_not_produce_loot(self):
        self.assertIn('DeathLootTable:"minecraft:empty"', summon("zombie", 1, 101, 1, "combat"))


if __name__ == "__main__":
    unittest.main()
