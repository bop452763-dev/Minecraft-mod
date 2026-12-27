"""Model/animation regression checks; run with python -m unittest discover -s tools."""
import hashlib
import json
import math
from pathlib import Path
import tempfile
import unittest
from PIL import Image

import gen_assets
import gen_attach
import gen_guns
from gun_materials import generate, PROTOTYPES

ROOT = Path(__file__).resolve().parent.parent


class GunModelsTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.guns = gen_guns.build()

    def test_animation_contract_unchanged(self):
        expected = json.loads((ROOT / "tools/gun-animation-contract.json").read_text())
        actual = {name: {k: v for k, v in g.items() if k not in ("parts", "length_mm")} for name, g in self.guns.items()}
        self.assertEqual(expected, json.loads(json.dumps(actual)))

    def test_attachments_sit_on_the_bore_axis(self):
        """A suppressor once hung from the lower wall of the new hollow barrels."""
        axis = {"glock17": 9, "deagle": 9, "uzi": 8.8, "mp5": 8.5, "p90": 8.1, "ak74": 8.5, "m4a1": 8.5, "aug": 8.5,
                "scar": 8.6, "m249": 9, "m870": 9.2, "aa12": 9, "svd": 8.5, "awp": 9.4, "m82": 9.2, "m32": 9.78}
        for name, y in axis.items():
            gun = self.guns[name]
            self.assertAlmostEqual(gen_attach.barrel(gun)[0], y, 2, name)
            for att, (slot, _, _) in gen_attach.ATTACHMENTS.items():
                if "suppressor" not in att:
                    continue
                parts = gen_attach.geometry(att, name, gun)
                if parts:
                    tube = parts[0]
                    self.assertAlmostEqual((tube["f"][1] + tube["t"][1]) / 2, y, 2, name + " " + att)

    def test_no_two_surfaces_share_a_plane(self):
        """Overlapping coplanar faces flicker whenever the gun moves."""
        turn = lambda e: e.get("r") and (e["r"]["axis"], e["r"]["angle"], tuple(e["r"]["origin"]))
        for name, gun in self.guns.items():
            p = gun["parts"]
            for i, a in enumerate(p):
                for b in p[i + 1:]:
                    if turn(a) != turn(b):
                        continue
                    for k in range(3):
                        if all(min(a["t"][o], b["t"][o]) - max(a["f"][o], b["f"][o]) > .05 for o in range(3) if o != k):
                            for end in "ft":
                                self.assertGreater(abs(a[end][k] - b[end][k]), .004, (name, a, b))

    def test_pistol_hand_and_magazine_follow_the_grip(self):
        for name in ("glock17", "deagle"):
            gun = self.guns[name]
            magazine = [e for e in gun["parts"] if e["g"] == "mag"]
            for e in magazine + gen_guns.right_hand(gun)[:2]:
                self.assertEqual((e["r"]["angle"], tuple(e["r"]["origin"])), (-22.5, (8, 7, 14)))
            low = gen_assets.bounds([magazine[0]])
            self.assertTrue(low[0][2] < gun["mag"][2] < low[1][2], "the hand reaches for the magazine's real place")

    def test_each_gun_has_unique_volumetric_geometry(self):
        self.assertEqual(set(self.guns), set(PROTOTYPES))
        hashes = set()
        for name, gun in self.guns.items():
            with self.subTest(gun=name):
                p = gun["parts"]
                self.assertGreaterEqual(len(p), 45)
                self.assertLessEqual(len(p), 260, "detail budget protects bake time and draw cost")
                hashes.add(hashlib.sha256(json.dumps(p, sort_keys=True).encode()).hexdigest())
                low, high = gen_assets.bounds(p)
                self.assertGreater(high[0] - low[0], 1.5)
                self.assertGreater(high[1] - low[1], 4)
                self.assertGreater(high[2] - low[2], 8)
                self.assertTrue(any("r" in e for e in p), "round profiles must not be plain boxes")
                self.assertTrue(any("marking" in e for e in p))
        self.assertEqual(len(hashes), 17)

    def test_valid_geometry_in_every_animation_stage(self):
        for name, gun in self.guns.items():
            for stage in range(5):
                with self.subTest(gun=name, stage=stage):
                    p = gen_guns.stage_elements(gun, stage, False)
                    self.assertEqual(len(p), len(gun["parts"]), "animated detail must not vanish at model bounds")
                    for e in p:
                        self.assertIn(e["g"], ("body", "mag", "bolt", "pump", "sight", "stock"))
                        for a, b in zip(e["f"], e["t"]):
                            self.assertTrue(math.isfinite(a) and math.isfinite(b))
                            self.assertLess(a, b)
                            self.assertGreaterEqual(a, -16)
                            self.assertLessEqual(b, 32)
                        if "r" in e:
                            self.assertIn(e["r"]["angle"], (-45, -22.5, 0, 22.5, 45))
                        self.assertTrue(e["gun_material"])
                        for face in gen_assets.element(e)["faces"].values():
                            self.assertTrue(all(0 <= uv <= 16 for uv in face["uv"]))

    def test_physical_world_scale(self):
        for name, gun in self.guns.items():
            low, high = gen_assets.bounds(gun["parts"])
            display = gen_assets.gun_display(gun)
            for mode in ("thirdperson_righthand", "thirdperson_lefthand", "ground"):
                length = (high[2] - low[2]) * display[mode]["scale"][0] / 16
                self.assertAlmostEqual(length * 1000, PROTOTYPES[name][0], places=5)

    def test_all_compatible_attachment_models_exist_and_are_valid(self):
        for name, gun in self.guns.items():
            for attachment in gen_attach.ATTACHMENTS:
                with self.subTest(gun=name, attachment=attachment):
                    p = gen_attach.geometry(attachment, name, gun)
                    self.assertEqual(p is not None, gen_attach.fits(attachment, name))
                    if p is None:
                        continue
                    self.assertGreater(len(p), 0)
                    p, _ = gen_attach.inside(p)
                    for e in p:
                        for a, b in zip(e["f"], e["t"]):
                            self.assertLess(a, b)
                            self.assertGreaterEqual(a, -16)
                            self.assertLessEqual(b, 32)
                    stem = ROOT / "src/main/resources/assets/warfare"
                    self.assertTrue((stem / f"models/item/part/{name}_att_{attachment}.json").is_file())
                    self.assertTrue((stem / f"items/part/{name}_att_{attachment}.json").is_file())

    def test_gun_materials_reproduce_byte_for_byte(self):
        with tempfile.TemporaryDirectory() as temp:
            generate(gen_assets.MATS, temp, list(self.guns))
            for name in ("gun_materials", "gun_markings"):
                with Image.open(Path(temp) / f"textures/item/{name}.png") as generated, Image.open(
                        ROOT / f"src/main/resources/assets/warfare/textures/item/{name}.png") as committed:
                    self.assertEqual(generated.size, committed.size)
                    self.assertEqual(generated.mode, committed.mode)
                    self.assertEqual(generated.tobytes(), committed.tobytes())

    def test_generated_model_resources_match_generator(self):
        for name, gun in self.guns.items():
            display = gen_assets.gun_display(gun)
            for part, p in gen_assets.gun_parts(name, gun).items():
                file = ROOT / f"src/main/resources/assets/warfare/models/item/part/{name}_{part}.json"
                self.assertEqual(json.loads(file.read_text()), gen_assets.model(p, display), f"{name}/{part}: regenerate guns")

    def test_generated_world_stages_match_generator(self):
        for name, gun in self.guns.items():
            display = gen_assets.gun_display(gun)
            bare = dict(gun, parts=[e for e in gun["parts"] if e["g"] not in ("sight", "stock")])
            for stage in range(5):
                for hands, suffix in ((True, "fp"), (False, "w")):
                    p = gen_guns.stage_elements(bare, stage, hands)
                    file = ROOT / f"src/main/resources/assets/warfare/models/item/gun/{name}_{suffix}_{stage}.json"
                    self.assertEqual(json.loads(file.read_text()), gen_assets.model(p, display), str(file))

    def test_magazine_attachments_follow_new_profiles(self):
        for name in ("glock17", "deagle"):
            gun = self.guns[name]
            for attachment in ("extended_magazine", "quick_magazine"):
                p = gen_attach.geometry(attachment, name, gun)
                self.assertTrue(any(e.get("r", {}).get("angle") == -22.5 for e in p))
        low, high = gen_assets.bounds(gen_attach.geometry("drum_magazine", "aa12", self.guns["aa12"]))
        self.assertAlmostEqual((low[1] + high[1]) / 2, 3.9)
        self.assertAlmostEqual((low[2] + high[2]) / 2, 9)
        self.assertGreater(high[1] - low[1], 6.5)

    def test_visible_muzzles_are_genuinely_hollow(self):
        def contains(e, point):
            point = list(point)
            if "r" in e:
                r = e["r"]
                axis = "xyz".index(r["axis"])
                a, b = (axis + 1) % 3, (axis + 2) % 3
                angle = -math.radians(r["angle"])
                da, db = point[a] - r["origin"][a], point[b] - r["origin"][b]
                point[a] = r["origin"][a] + da * math.cos(angle) - db * math.sin(angle)
                point[b] = r["origin"][b] + da * math.sin(angle) + db * math.cos(angle)
            return all(a < p < b for a, p, b in zip(e["f"], point, e["t"]))

        for name, gun in self.guns.items():
            if name == "rpg7":  # The visible nose is the rocket, not an empty barrel.
                continue
            with self.subTest(gun=name):
                mouths = [e["bore_wall"] for e in gun["parts"] if "bore_wall" in e]
                self.assertGreaterEqual(len(mouths), 8)
                point = min(mouths, key=lambda p: p[2])
                self.assertFalse(any(contains(e, point) for e in gun["parts"]), "a solid box closes the muzzle")


    def test_elevated_mounts_are_connected_to_receivers(self):
        # Reproduced in real-client side views, then audited across all models.
        # Include rotated bounds, but seed at the actual solid receiver.
        for name, target in (("aug", (8, 11.6, 11.5)), ("m249", (8, 12, .5)),
                             ("m249", (9.1, 12, 1.5)), ("m249", (6.3, 10, 5.5)),
                             ("m249", (8, 12, -10.3)), ("ak74", (7.52, 11, -7.5)),
                             ("svd", (8, 10, -10.7)), ("aug", (9, 9.6, 3)),
                             ("scar", (8, 6.3, 12.6)), ("scar", (8, 6.5, 1)),
                             ("m32", (6.6, 9.7, 13.8))):
            with self.subTest(gun=name):
                parts = self.guns[name]["parts"]
                bounds = [gen_assets.bounds([e]) for e in parts]
                def contains(bounds, point):
                    return all(a <= p <= b for a, p, b in zip(bounds[0], point, bounds[1]))
                def touches(a, b):
                    # Facet ends are inset by up to .02 pixel against flicker: a 1/50 pixel seam is not a gap.
                    return all(a[0][k] <= b[1][k] + .021 and b[0][k] <= a[1][k] + .021
                               for k in range(3))
                seed = next(i for i, e in enumerate(parts)
                            if e["g"] == "body" and contains(bounds[i], (8, 9, 14)))
                visited, todo = {seed}, [seed]
                while todo:
                    i = todo.pop()
                    for j, b in enumerate(bounds):
                        if j not in visited and touches(bounds[i], b):
                            visited.add(j)
                            todo.append(j)
                self.assertTrue(any(contains(bounds[i], target) for i in visited),
                                f"{name}: elevated mount floats above the receiver")

    def test_mp5_cocking_tube_rests_on_the_barrel(self):
        """The tube with the front sight used to hang in the air, joined only at the receiver."""
        gun = self.guns["mp5"]
        solid = [gen_assets.bounds([e]) for e in gun["parts"] if e["g"] == "body"]
        for z in (-3, -1, 1, 3, 5):
            spans = sorted((lo[1], hi[1]) for lo, hi in solid if lo[0] <= 8 <= hi[0] and lo[2] <= z <= hi[2])
            top = gen_attach.barrel(gun)[0]
            for low, high in spans:
                if low <= top + .021:
                    top = max(top, high)
            self.assertGreater(top, 10, f"open air between the barrel and the tube at z={z}")

    def test_mp5_sights_leave_the_aiming_line_open(self):
        gun = self.guns["mp5"]
        for e in gun["parts"]:
            low, high = gen_assets.bounds([e])
            if e["g"] == "sight" and "r" not in e and low[0] < 8 < high[0]:
                self.assertFalse(low[1] < gun["sight"] + .1 < high[1], e)


if __name__ == "__main__":
    unittest.main()
