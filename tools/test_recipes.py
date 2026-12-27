"""Coverage, matching uniqueness, generation parity and raw-material progression."""
import json
import re
import unittest
from collections import Counter
from pathlib import Path

import gen_assets
import gen_craft
from recipe_audit import ingredients, raw_cost

ROOT = Path(__file__).resolve().parents[1]


class RecipeTest(unittest.TestCase):
    def test_registry_coverage(self):
        guns = (ROOT / 'src/main/java/dev/warfare/item/GunSpec.java').read_text()
        attachments = (ROOT / 'src/main/java/dev/warfare/item/Attachment.java').read_text()
        self.assertEqual(set(re.findall(r'^\s*[A-Z0-9_]+\("([a-z0-9_]+)"', guns, re.M)), set(gen_craft.GUN_PARTS))
        self.assertEqual({s.lower() for s in re.findall(r'^\s*([A-Z0-9_]+)\(Slot\.', attachments, re.M)}, set(gen_craft.ATTACHMENT_PARTS))

    def test_unique_even_without_blueprint(self):
        seen = {}
        recipes = gen_craft.all_recipes()
        for name in (*gen_craft.GUN_PARTS, *gen_craft.ATTACHMENT_PARTS):
            bp, count, recipe = recipes[name]
            items = ingredients(recipe)
            self.assertLessEqual(len(items), 9, name)
            self.assertEqual(count, 1, name)
            self.assertEqual(items.count('warfare:blueprint_' + bp), 1, name)
            # All assembly recipes are shapeless: permutations may not hide duplicates.
            signature = tuple(sorted(i for i in items if not i.startswith('warfare:blueprint_')))
            self.assertNotIn(signature, seen, f'{name} duplicates {seen.get(signature)}')
            seen[signature] = name
            self.assertTrue(raw_cost(name))  # also detects missing components/cycles

    def test_generated_recipe_parity(self):
        recipes = gen_assets.every_recipe()
        names = (ROOT / 'src/gametest/resources/warfare-recipes.txt').read_text().splitlines()
        self.assertEqual(sorted(recipes), names)
        files = ROOT / 'src/main/resources/data/warfare/recipe'
        self.assertEqual({f.stem for f in files.glob('*.json')}, set(recipes))
        for name, (_, count, recipe) in recipes.items():
            actual = json.loads((files / (name + '.json')).read_text())
            self.assertEqual(actual['result'], {'id': 'warfare:' + name, 'count': count}, name)
            if 'items' in recipe:
                self.assertEqual(actual['type'], 'minecraft:crafting_shapeless')
                self.assertEqual(Counter(actual['ingredients']), Counter(recipe['items']), name)
            else:
                self.assertEqual(actual['pattern'], recipe['rows'], name)
                self.assertEqual(actual['key'], recipe['keys'], name)

    def test_balance_progression(self):
        iron = lambda name: raw_cost(name)['minecraft:iron_ingot']
        for low, high in [('glock17', 'deagle'), ('glock17', 'uzi'), ('uzi', 'mp5'),
                          ('m4a1', 'scar'), ('m870', 'aa12'), ('svd', 'awp'), ('awp', 'm82'),
                          ('ak74', 'm249'), ('ak74', 'rpg7'), ('rpg7', 'm32'),
                          ('pistol_suppressor', 'rifle_suppressor'), ('rifle_suppressor', 'heavy_suppressor'),
                          ('light_stock', 'heavy_stock'), ('acog_scope', 'sniper_scope')]:
            self.assertGreater(iron(high), iron(low), (low, high))
        copper = lambda name: raw_cost(name)['minecraft:copper_ingot']
        self.assertGreater(copper('drum_magazine'), copper('extended_magazine'))
        for key in ('minecraft:redstone', 'minecraft:glass'):
            self.assertGreater(raw_cost('green_laser')[key], raw_cost('red_laser')[key])
        self.assertEqual(raw_cost('awp')['minecraft:diamond'], 1)
        self.assertEqual(raw_cost('m82')['minecraft:diamond'], 1)
        # Two steel ingots consume two iron plus one coal, not two whole batches.
        self.assertEqual(raw_cost('pistol_barrel')['minecraft:iron_ingot'], 2)
        self.assertEqual(raw_cost('pistol_barrel')['#minecraft:coals'], 1)


if __name__ == '__main__':
    unittest.main()
