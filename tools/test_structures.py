#!/usr/bin/env python3
"""Fast, deterministic geometry checks for the assault locations.

The real client test separately checks worldgen registration and placement.
Run: python3 -m unittest discover -s tools -p 'test_structures.py' -v
"""
from collections import deque
import gzip
import io
import json
from pathlib import Path
import unittest
from unittest.mock import patch

from gen_large_structures import FACTORIES
import gen_structures


PASSABLE = {"minecraft:air", "minecraft:ladder", "minecraft:lantern", "minecraft:torch"}


class LargeStructuresTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.builds = {name: factory() for name, factory in FACTORIES.items()}

    def test_scale_and_garrison(self):
        for name, b in self.builds.items():
            with self.subTest(structure=name):
                self.assertGreaterEqual(min(b.size[0], b.size[2]), 65)
                self.assertGreater(sum(v[0] != "minecraft:air" for v in b.blocks.values()), 6000)
                self.assertGreaterEqual(len(b.entities), 24)
                gates = [p for p, v in b.blocks.items() if v[0] == "minecraft:yellow_concrete"
                         and b.blocks.get((p[0], p[1] + 1, p[2]), [""])[0] == "minecraft:sea_lantern"]
                self.assertEqual(len(gates), 2, "Both gateposts must stay lit")
                self.assertGreaterEqual(sum(v[0] == "minecraft:chest" for v in b.blocks.values()), 8)
                for e in b.entities:
                    self.assertTrue(e["nbt"]["id"].startswith("warfare:enemy_"))
                    self.assertEqual(e["nbt"]["PersistenceRequired"], 1)

    def test_soldiers_have_headroom_and_support(self):
        for name, b in self.builds.items():
            for e in b.entities:
                x, y, z = e["blockPos"]
                with self.subTest(structure=name, soldier=(x, y, z)):
                    self.assertIn(b.blocks[x, y, z][0], PASSABLE)
                    self.assertIn(b.blocks[x, y + 1, z][0], PASSABLE)
                    self.assertNotIn(b.blocks[x, y - 1, z][0], PASSABLE)

    def test_committed_templates_match_generator(self):
        for name, factory in FACTORIES.items():
            with self.subTest(structure=name):
                with patch("gen_structures.write_nbt") as writer:
                    factory().save(name)
                expected = io.BytesIO()
                expected.write(b"\x0a\x00\x00")
                gen_structures.write_payload(expected, writer.call_args.args[1])
                template = Path(gen_structures.DATA, "structure", name + ".nbt")
                self.assertEqual(gzip.decompress(template.read_bytes()), expected.getvalue(),
                                 "Regenerate templates with python3 tools/gen_structures.py")

    def test_worldgen_pools_and_placement_limits(self):
        with patch("gen_structures.dump") as dump:
            gen_structures.worldgen()
        files = {args[2]: args[0] for args, kwargs in dump.call_args_list}
        for name in FACTORIES:
            with self.subTest(structure=name):
                config = files[f"worldgen/structure/{name}.json"]
                # Jigsaw's codec includes 12 blocks of terrain-adaptation padding.
                self.assertLessEqual(config["max_distance_from_center"] + 12, 128)
                self.assertEqual(config["start_pool"], f"warfare:{name}")
                self.assertEqual(config["biomes"], "#warfare:has_military")
                pool = files[f"worldgen/template_pool/{name}.json"]
                self.assertEqual(pool["elements"][0]["element"]["location"], f"warfare:{name}")
                placement = files[f"worldgen/structure_set/{name}.json"]["placement"]
                self.assertGreater(placement["spacing"], placement["separation"])
                self.assertEqual(placement["exclusion_zone"]["other_set"], "minecraft:villages")
                for kind in ("structure", "template_pool", "structure_set"):
                    file = f"worldgen/{kind}/{name}.json"
                    self.assertEqual(json.loads(Path(gen_structures.DATA, file).read_text()), files[file],
                                     "Regenerate worldgen with python3 tools/gen_structures.py")

    def test_all_soldiers_and_loot_reachable_from_gate(self):
        """Conservative two-block-high walking/jumping and ladder traversal.

        Does not permit block breaking, flying, climbing props or walking through
        windows. Stairs are treated as a one-block ascent, ladders are vertical.
        """
        for name, b in self.builds.items():
            w, h, d = b.size

            def block(x, y, z):
                return b.blocks.get((x, y, z), ("minecraft:air",))[0]

            def open_at(x, y, z):
                return 0 <= x < w and 1 <= y < h - 1 and 0 <= z < d \
                    and block(x, y, z) in PASSABLE and block(x, y + 1, z) in PASSABLE

            def supported(x, y, z):
                return block(x, y - 1, z) not in PASSABLE or block(x, y, z) == "minecraft:ladder" \
                    or block(x, y - 1, z) == "minecraft:ladder"

            gate = (w // 2, 1, d - 1)
            seen = {gate}
            queue = deque([gate])
            while queue:
                x, y, z = queue.popleft()
                candidates = []
                for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    for dy in (0, 1, -1):
                        xx, yy, zz = x + dx, y + dy, z + dz
                        # An ascent needs headroom above the starting position.
                        if dy == 1 and block(x, y + 2, z) not in PASSABLE:
                            continue
                        if open_at(xx, yy, zz) and supported(xx, yy, zz):
                            candidates.append((xx, yy, zz))
                if block(x, y, z) == "minecraft:ladder" or block(x, y - 1, z) == "minecraft:ladder":
                    for dy in (-1, 1):
                        if open_at(x, y + dy, z) and supported(x, y + dy, z):
                            candidates.append((x, y + dy, z))
                for p in candidates:
                    if p not in seen:
                        seen.add(p)
                        queue.append(p)

            for e in b.entities:
                p = tuple(e["blockPos"])
                with self.subTest(structure=name, soldier=p):
                    self.assertTrue(p in seen, f"{name}: soldier unreachable at {p}")
            for (x, y, z), (kind, props, nbt) in b.blocks.items():
                if kind != "minecraft:chest":
                    continue
                with self.subTest(structure=name, chest=(x, y, z)):
                    self.assertTrue(any((x + dx, y, z + dz) in seen
                                        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))))
                    self.assertIn(nbt["LootTable"], {
                        "warfare:chests/armory", "warfare:chests/bunker",
                        "warfare:chests/camp", "warfare:chests/outpost",
                    })
                    self.assertEqual(block(x, y + 1, z), "minecraft:air",
                                     "Loot chest must have room to open")


if __name__ == "__main__":
    unittest.main()
