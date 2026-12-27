import os
import unittest
from pathlib import Path
from test_instance import lab_jvm_arguments


class LabLaunchTest(unittest.TestCase):
    def test_companion_and_its_dependency_are_added_beside_production_mods(self):
        companion, fabric_api = Path("build/lab/bladecraft-lab-client.jar"), Path("cache/fabric-api.jar")
        jvm = lab_jvm_arguments(companion, fabric_api, "trail")
        self.assertEqual("-Dbladecraft.lab.autorun=trail", jvm[1])
        self.assertTrue(jvm[0].startswith("-Dfabric.addMods="))
        self.assertEqual([str(companion), str(fabric_api)], jvm[0].split("=", 1)[1].split(os.pathsep))

    def test_scenario_is_passed_through(self):
        jvm = lab_jvm_arguments(Path("a.jar"), Path("b.jar"), "watch")
        self.assertEqual("-Dbladecraft.lab.autorun=watch", jvm[1])


if __name__ == "__main__":
    unittest.main()
