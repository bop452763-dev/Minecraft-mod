"""Configuration regressions; actual vanilla placement sampling lives in the client game test."""
import json
from pathlib import Path
import unittest
from unittest.mock import patch

import gen_structures


class StructureRarityTest(unittest.TestCase):
    def test_all_seven_generated_sets_are_isolated_and_reproducible(self):
        with patch("gen_structures.dump") as dump:
            gen_structures.worldgen()
        generated = {args[2]: args[0] for args, _ in dump.call_args_list
                     if args[2].startswith("worldgen/structure_set/")}
        self.assertEqual(len(generated), 7)
        salts = set()
        for file, config in generated.items():
            with self.subTest(file=file):
                self.assertEqual(json.loads(Path(gen_structures.DATA, file).read_text()), config)
                p = config["placement"]
                self.assertEqual(p["type"], "warfare:isolated_random_spread")
                self.assertEqual(p["minimum_distance"], 16)
                self.assertGreaterEqual(p["separation"], p["minimum_distance"])
                self.assertGreater(p["spacing"], p["separation"])
                self.assertNotIn(p["salt"], salts, "Conflict priority requires unique salts")
                salts.add(p["salt"])
                self.assertEqual(p["exclusion_zone"],
                                 {"other_set": "minecraft:villages",
                                  "chunk_count": 8 if file.endswith("/bunker.json") else 12})
                self.assertEqual(config["structures"][0]["weight"], 1)

    def test_distance_not_just_probability_is_increased(self):
        old = {"bunker": (20, 7), "enemy_outpost": (24, 8), "ally_camp": (32, 12),
               "enemy_base": (48, 20), "enemy_fortress": (64, 24),
               "enemy_airfield": (72, 28), "enemy_factory": (64, 24)}
        for name, (spacing, separation) in old.items():
            p = json.loads(Path(gen_structures.DATA, "worldgen/structure_set",
                                name + ".json").read_text())["placement"]
            with self.subTest(structure=name):
                self.assertEqual(p["spacing"], round(spacing * 1.75))
                self.assertEqual(p["separation"], round(separation * 2.5))
                self.assertEqual(p.get("frequency", 1), 1, "Do not disable generation")
                ratio = (p["separation"] + 1) / (separation + 1)
                self.assertGreaterEqual(ratio, 2)
                self.assertLessEqual(ratio, 3)
