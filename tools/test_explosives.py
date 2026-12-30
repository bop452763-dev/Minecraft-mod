"""Mines, C4, gas and the sapper's tools: every device has its own model, texture, sounds, words and a recipe."""
import json
import re
import unittest
from pathlib import Path

import gen_assets
import gen_explosives

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / 'src/main/resources/assets/warfare'
JAVA = ROOT / 'src/main/java/dev/warfare'


def load(path):
    return json.loads((ASSETS / path).read_text(encoding='utf-8'))


class ExplosivesTest(unittest.TestCase):
    def test_models_and_textures(self):
        textures = set()
        for name in (*gen_explosives.DEVICES, 'gas_mask'):
            model = load(f'models/item/{name}.json')
            texture = model['textures']['t']
            self.assertNotIn(texture, textures, name)
            textures.add(texture)
            self.assertTrue((ASSETS / 'textures' / (texture.split(':')[1] + '.png')).exists(), name)
            self.assertGreaterEqual(len(model['elements']), 6, name)
            for element in model['elements']:
                for low, high in zip(element['from'], element['to']):
                    self.assertTrue(-16 <= low < high <= 32, (name, element['from'], element['to']))
            self.assertEqual(load(f'items/{name}.json')['model']['model'], f'warfare:item/{name}')
        self.assertTrue((ASSETS / 'textures/misc/gas_mask_overlay.png').exists())

    def test_devices_match_the_game(self):
        kinds = re.findall(r'^\s*[A-Z0-9_]+\("([a-z0-9_]+)"', (JAVA / 'entity/DeviceKind.java').read_text(), re.M)
        self.assertEqual(len(kinds), 6)
        names = (ROOT / 'src/gametest/resources/warfare-recipes.txt').read_text().splitlines()
        for language in ('en_us', 'ru_ru'):
            words = load(f'lang/{language}.json')
            for name in (*kinds, 'detonator', 'defusal_kit', 'mine_detector', 'gas_grenade', 'gas_mask'):
                self.assertIn(f'item.warfare.{name}', words, language)
                self.assertIn(f'hint.warfare.{name}.1', words, language)
                self.assertIn(f'hint.warfare.{name}.2', words, language)
            for name in (*kinds, 'tripwire', 'gas_grenade'):
                self.assertIn(f'entity.warfare.{name}', words, language)
        for name in (*kinds, 'detonator', 'defusal_kit', 'mine_detector', 'gas_grenade', 'gas_mask'):
            self.assertIn(name, names)

    def test_sounds(self):
        events = load('sounds.json')
        for name in re.findall(r'register\("([a-z0-9_]+)"\)', (JAVA / 'registry/ModSounds.java').read_text()):
            self.assertIn(name, events)


if __name__ == '__main__':
    unittest.main()
