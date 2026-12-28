"""The ores agree between the Java registry and the generator, and every one of them is complete."""
import json
import re
import unittest
from pathlib import Path

import gen_craft
import gen_ores

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / 'src/main/resources'
ASSETS = RES / 'assets/warfare'
DATA = RES / 'data/warfare'


def names(java, field):
    text = (ROOT / 'src/main/java/dev/warfare/registry' / java).read_text()
    body = re.search(r'\b%s = \{(.*?)\};' % field, text, re.S).group(1)
    return re.findall(r'"([a-z0-9_]+)"', body)


class OreTest(unittest.TestCase):
    def test_java_and_generator_agree(self):
        self.assertEqual(names('ModBlocks.java', 'ORE_NAMES'), list(gen_ores.ORES))
        self.assertEqual(set(names('ModItems.java', 'RAW')), {spec['drop'] for spec in gen_ores.ORES.values()})
        self.assertEqual(set(names('ModItems.java', 'METALS')), set(gen_ores.MATERIALS))

    def test_every_block_is_complete(self):
        language = [json.loads((ASSETS / ('lang/%s.json' % code)).read_text()) for code in ('en_us', 'ru_ru')]
        for block in gen_ores.blocks():
            for path in (ASSETS / 'blockstates' / (block + '.json'), ASSETS / 'models/block' / (block + '.json'),
                         ASSETS / 'items' / (block + '.json'), DATA / 'loot_table/blocks' / (block + '.json')):
                self.assertTrue(path.is_file(), path)
            for words in language:
                self.assertIn('block.warfare.' + block, words)
        textures = {(ASSETS / 'textures/block' / (ore + '_ore.png')).read_bytes() for ore in gen_ores.ORES}
        self.assertEqual(len(textures), len(gen_ores.ORES), 'every ore has a texture of its own')

    def test_every_material_is_used(self):
        used = set()
        for _, _, recipe in __import__('gen_assets').every_recipe().values():
            used.update(recipe['items'] if 'items' in recipe else recipe['keys'].values())
        for _, _, inputs, *_ in gen_ores.furnace_work():
            used.update(inputs)
        powder = json.loads((DATA / 'recipe/processing/gunpowder.json').read_text())
        used.update(powder['ingredients'])
        for name in (*(spec['drop'] for spec in gen_ores.ORES.values()), *gen_ores.MATERIALS):
            self.assertIn('warfare:' + name, used, name + ' leads nowhere')

    def test_every_ore_generates_underground(self):
        seen = set()
        for name, (ore, size, count, _, low, high, _) in gen_ores.GENERATION.items():
            seen.add(ore)
            self.assertLess(low, high, name)
            self.assertTrue(-64 <= low and high <= 128, name)
            self.assertTrue((DATA / 'worldgen/feature' / (name + '.json')).is_file(), name)
            self.assertTrue((DATA / 'worldgen/placed_feature' / (name + '.json')).is_file(), name)
        self.assertEqual(seen, set(gen_ores.ORES))
        java = (ROOT / 'src/main/java/dev/warfare/world/ModOres.java').read_text()
        self.assertEqual(set(re.findall(r'"(ore_[a-z_]+)"', java)), set(gen_ores.GENERATION))


if __name__ == '__main__':
    unittest.main()
