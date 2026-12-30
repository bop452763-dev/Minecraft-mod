#!/usr/bin/env python3
"""Generates textures, models, sounds, translations, recipes and two Java data tables."""
import json, math, os, random, shutil, subprocess, tempfile, wave
import numpy as np
from PIL import Image, ImageDraw
import gen_attach
import gen_smoke
import gen_craft
import gen_guns
import gen_ores
import gen_explosives

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "src/main/resources")
ASSETS = os.path.join(RES, "assets/warfare")
DATA = os.path.join(RES, "data/warfare")
rnd = random.Random(26)
GUNS = gen_guns.build()

def path(*p):
    f = os.path.join(*p)
    os.makedirs(os.path.dirname(f), exist_ok=True)
    return f

def dump(obj, *p):
    with open(path(*p), "w", encoding="utf-8") as fh:
        json.dump(obj, fh, ensure_ascii=False, indent=1)
        fh.write("\n")

def save(img, *p):
    img.save(path(ASSETS, "textures", *p))

def shade(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c[:3]) + (255,)

# ------------------------------------------------------------------ palette

MATS = {"metal": (52, 54, 58), "steel": (128, 132, 138), "black": (32, 33, 36), "wood": (126, 80, 42),
        "tan": (170, 146, 104), "olive": (90, 100, 60), "bakelite": (146, 66, 30), "glove": (58, 54, 46),
        "sleeve": (86, 94, 58), "brass": (196, 158, 62), "red": (240, 40, 30), "glass": (60, 140, 230),
        "silver": (178, 182, 190), "cloth": (206, 196, 170), "green": (70, 190, 80), "flame": (255, 150, 30)}
MAT_ORDER = list(MATS)

def palette():
    img = Image.new("RGBA", (64, 64))
    for i, name in enumerate(MAT_ORDER):
        ox, oy = (i % 4) * 16, (i // 4) * 16
        base = MATS[name]
        for y in range(16):
            for x in range(16):
                k = 1 + rnd.uniform(-.07, .07)
                if name == "wood": k += .14 * math.sin(y * 1.3 + math.sin(x * .5))
                if name == "sleeve": k *= (.72, 1.0, 1.3, .9)[camo_index(x // 2 + 40, y // 2 + 7)]
                if name in ("metal", "steel", "silver", "black") and (y == 0 or x == 0): k *= 1.22
                if y == 15 or x == 15: k *= .86
                img.putpixel((ox + x, oy + y), shade(base, k))
    save(img, "item", "palette.png")

def camo_index(x, y):
    v = math.sin(x * .9 + math.sin(y * .7) * 2) + math.cos(y * 1.1 + math.sin(x * .5) * 2.3)
    return 0 if v < -.7 else 1 if v < .25 else 2 if v < 1.0 else 3

# ------------------------------------------------------------------ 3D models

def element(e):
    i = MAT_ORDER.index(e["m"])
    u, v = (i % 4) * 4, (i // 4) * 4
    size = [e["t"][k] - e["f"][k] for k in range(3)]
    faces = {}
    for face, (a, b) in {"north": (0, 1), "south": (0, 1), "east": (2, 1), "west": (2, 1), "up": (0, 2), "down": (0, 2)}.items():
        w = max(.5, min(4, size[a] / 2)); h = max(.5, min(4, size[b] / 2))
        faces[face] = {"uv": [u, v, round(u + w, 3), round(v + h, 3)], "texture": "#p"}
        if e.get("gun_material"):
            faces[face]["texture"] = "#gun"
        if "marking" in e and face in ("east", "west"):
            faces[face] = {"uv": [0, e["marking"] * .875, 8, (e["marking"] + 1) * .875], "texture": "#markings"}
    out = {"from": [round(c, 3) for c in e["f"]], "to": [round(c, 3) for c in e["t"]], "faces": faces}
    if "r" in e:
        out["rotation"] = {"origin": [round(c, 3) for c in e["r"]["origin"]], "axis": e["r"]["axis"], "angle": e["r"]["angle"]}
    return out

def model(elements, display):
    return {"textures": {"p": "warfare:item/palette", "particle": "warfare:item/palette",
                         **({"gun": "warfare:item/gun_materials", "markings": "warfare:item/gun_markings"}
                            if any(e.get("gun_material") for e in elements) else {})},
            "elements": [element(e) for e in elements], "display": display}

def bounds(elements):
    # Include rotated corners: angled pistol grips otherwise spoil world scale.
    corners = []
    for e in elements:
        for x in (e["f"][0], e["t"][0]):
            for y in (e["f"][1], e["t"][1]):
                for z in (e["f"][2], e["t"][2]):
                    point = [x, y, z]
                    if "r" in e:
                        r = e["r"]
                        axis = "xyz".index(r["axis"])
                        a, b = (axis + 1) % 3, (axis + 2) % 3
                        angle = math.radians(r["angle"])
                        da, db = point[a] - r["origin"][a], point[b] - r["origin"][b]
                        point[a] = r["origin"][a] + da * math.cos(angle) - db * math.sin(angle)
                        point[b] = r["origin"][b] + da * math.sin(angle) + db * math.cos(angle)
                    corners.append(point)
    lo = [min(p[k] for p in corners) for k in range(3)]
    hi = [max(p[k] for p in corners) for k in range(3)]
    return lo, hi

def tr(rotation, translation, scale):
    return {"rotation": rotation, "translation": [round(max(-80, min(80, t)), 3) for t in translation], "scale": [scale] * 3}

BASE = (0.56, -0.52, -0.72)

def hold(g):
    """Scale and position of the grip in front of the camera."""
    return (0.62, (0.27, -0.27, -0.66)) if g["pistol"] else (0.55, (0.27, -0.29, -0.62))

def gun_display(g):
    s, target = hold(g)
    grip = g["grip"]
    fp = [(target[k] - BASE[k]) * 16 - (grip[k] - 8) * s for k in range(3)]
    lo, hi = bounds(g["parts"])
    gui_s = round(min(1.0, 15.5 / max(hi[2] - lo[2], hi[1] - lo[1])), 3)
    cz, cy = (lo[2] + hi[2]) / 2, (lo[1] + hi[1]) / 2
    ts = g.get("length_mm", 1000) * 16 / (1000 * (hi[2] - lo[2]))
    third = [0, (8 - grip[1]) * ts + 0.8, (8 - grip[2]) * ts]
    return {
        "firstperson_righthand": tr([0, 0, 0], fp, s), "firstperson_lefthand": tr([0, 0, 0], fp, s),
        "thirdperson_righthand": tr([0, 0, 0], third, ts), "thirdperson_lefthand": tr([0, 0, 0], third, ts),
        "gui": tr([0, -90, 0], [(cz - 8) * gui_s, -(cy - 8) * gui_s, 0], gui_s),
        "ground": tr([0, 0, 0], [0, 3, 0], ts), "fixed": tr([0, 90, 0], [-(cz - 8) * gui_s, -(cy - 8) * gui_s, 0], gui_s)}

def aim_offset(g):
    s, target = hold(g)
    sight_y = target[1] + (g["sight"] - g["grip"][1]) * s / 16
    return (-target[0], -sight_y, -0.04 if g["pistol"] else 0.05)

def range_model(prefix):
    ref = lambda i: {"type": "minecraft:model", "model": "%s_%d" % (prefix, i)}
    return {"type": "minecraft:range_dispatch", "property": "minecraft:custom_model_data", "index": 0,
            "entries": [{"threshold": i, "model": ref(i)} for i in range(1, 5)], "fallback": ref(0)}

# where a single shell goes in, and its colour, for guns loaded one round at a time
SHELLS = {"m870": ((8, 6.4, 12.0), "red"), "m32": ((10.2, 8.2, 14.0), "olive")}

def gun_parts(name, g):
    """The separately moving pieces the first person animation is built from."""
    # gloves only: the forearm is a separate piece, stretched every frame from the glove to the elbow
    hands = gen_guns.right_hand(g)[:3], gen_guns.left_hand(g["support"])[:3]
    parts = {key: [e for e in g["parts"] if e["g"] == key] for key in ("body", "mag", "bolt", "pump", "sight", "stock")}
    parts["rhand"], parts["lhand"] = hands
    parts["sleeve"] = [b(6.85, 6.85, 8, 9.15, 9.15, 24, "sleeve")]
    if name in SHELLS:
        (x, y, z), colour = SHELLS[name]
        parts["shell"] = [b(x - .7, y - .7, z - 1.9, x + .7, y + .7, z + 1.2, colour),
                          b(x - .75, y - .75, z + 1.2, x + .75, y + .75, z + 2.0, "brass")]
    return {key: value for key, value in parts.items() if value}

def guns():
    from gun_materials import generate
    generate(MATS, ASSETS, list(GUNS))
    for name, g in GUNS.items():
        display = gun_display(g)
        # The gun without its sight and stock: those are separate, so that attachments can replace them.
        bare = dict(g, parts=[e for e in g["parts"] if e["g"] not in ("sight", "stock")])
        for stage in range(5):
            for hands, tag in ((True, "fp"), (False, "w")):
                dump(model(gen_guns.stage_elements(bare, stage, hands), display),
                     ASSETS, "models/item/gun/%s_%s_%d.json" % (name, tag, stage))
        own = gun_parts(name, g)
        for part, elements in own.items():
            part_model(name, part, elements, display)
        fitted = {}
        for att, (slot, _, _) in gen_attach.ATTACHMENTS.items():
            elements = gen_attach.geometry(att, name, g)
            if elements is None:
                continue
            elements, shift = gen_attach.inside(elements)
            part_model(name, "att_" + att, elements, gen_attach.compensate(display, shift))
            fitted.setdefault(slot, []).append(att)
        ref = lambda part: {"type": "minecraft:model", "model": "warfare:item/part/%s_%s" % (name, part)}
        models = [{"type": "minecraft:select", "property": "minecraft:display_context",
                   "cases": [{"when": ["firstperson_righthand", "firstperson_lefthand"],
                              "model": range_model("warfare:item/gun/%s_fp" % name)}],
                   "fallback": range_model("warfare:item/gun/%s_w" % name)}]
        for slot in ("sight", "stock", "muzzle", "laser", "grip", "magazine"):
            fallback = ref(slot) if slot in own else {"type": "minecraft:empty"}
            if slot in fitted:
                models.append({"type": "minecraft:select", "property": "minecraft:component",
                               "component": "warfare:att_" + slot,
                               "cases": [{"when": att, "model": ref("att_" + att)} for att in fitted[slot]],
                               "fallback": fallback})
            elif slot in own:
                models.append(fallback)
        dump({"model": {"type": "minecraft:composite", "models": models}}, ASSETS, "items/%s.json" % name)

def part_model(gun, part, elements, display):
    dump(model(elements, display), ASSETS, "models/item/part/%s_%s.json" % (gun, part))
    dump({"model": {"type": "minecraft:model", "model": "warfare:item/part/%s_%s" % (gun, part)}},
         ASSETS, "items/part/%s_%s.json" % (gun, part))

def held_display(scale):
    """Like a vanilla tool, for a model that stands upright with its grip near the bottom."""
    return {"thirdperson_righthand": tr([0, -90, 10], [0, 4.0, 0.5], scale), "thirdperson_lefthand": tr([0, 90, -10], [0, 4.0, 0.5], scale),
            "firstperson_righthand": tr([0, -90, -18], [1.13, 3.2, 1.13], scale * .8),
            "firstperson_lefthand": tr([0, 90, 18], [1.13, 3.2, 1.13], scale * .8),
            "gui": tr([0, 0, -45], [0, 0, 0], .68), "ground": tr([0, 0, 0], [0, 3, 0], .5), "fixed": tr([0, 0, -45], [0, 0, 0], .68)}

def melee():
    scales = {"combat_knife": .85, "machete": .9, "sledgehammer": 1.05, "iron_bat": .95, "wooden_bat": .95}
    raised = {"combat_knife": 3.8, "machete": 2.8, "sledgehammer": 1.4, "iron_bat": 2.4, "wooden_bat": 2.4}
    for name, elements in gen_craft.melee_shapes().items():
        display = held_display(scales[name])
        # leaning forward and towards the middle of the screen; a long weapon is gripped lower
        for hand, side in (("firstperson_righthand", 1), ("firstperson_lefthand", -1)):
            display[hand] = tr([16.1, -66.5 * side, 44.6 * side], [-1, raised[name], 0], scales[name] * .8)
        # fill the slot whatever the length of the weapon
        lo, hi = bounds(elements)
        k = round(min(1.0, 20.0 / (hi[1] - lo[1])), 3)
        centre = (lo[1] + hi[1]) / 2 - 8
        turned = math.radians(45)
        for context in ("gui", "fixed"):
            display[context] = tr([0, 0, -45], [-centre * k * math.sin(turned), -centre * k * math.cos(turned), 0], k)
        dump(model(elements, display), ASSETS, "models/item/%s.json" % name)
        dump({"model": {"type": "minecraft:model", "model": "warfare:item/%s" % name}}, ASSETS, "items/%s.json" % name)

def craft_icons():
    for name, img in gen_craft.material_icons().items():
        flat(name, img)
    for name, elements in gen_craft.part_shapes().items():
        flat(name, gen_craft.silhouette(elements, MATS))
    flat("gunsmith_manual", gen_craft.manual_icon())
    # each attachment looks as it does on the first gun it fits
    for att in gen_attach.ATTACHMENTS:
        gun = next(g for g in ("m4a1", "mp5", "svd", "m870", "glock17") if gen_attach.fits(att, g))
        elements = gen_attach.geometry(att, gun, GUNS[gun])
        if att.endswith("magazine"):
            elements = elements + [e for e in GUNS[gun]["parts"] if e["g"] == "mag"]
        flat(att, gen_craft.silhouette(elements, MATS))
    for name, img in gen_craft.sight_icons().items():
        flat(name, img)

def small_display(scale):
    return {"firstperson_righthand": tr([0, -20, 10], [1, 2, 1], scale), "firstperson_lefthand": tr([0, 20, -10], [1, 2, 1], scale),
            "thirdperson_righthand": tr([0, 0, 0], [0, 2.5, 1], scale * .8), "thirdperson_lefthand": tr([0, 0, 0], [0, 2.5, 1], scale * .8),
            "gui": tr([25, 35, 0], [0, 0, 0], scale * 1.45), "ground": tr([0, 0, 0], [0, 2, 0], scale * .6),
            "fixed": tr([0, 0, 0], [0, 0, 0], scale)}

def b(x0, y0, z0, x1, y1, z1, m):
    return {"f": [x0, y0, z0], "t": [x1, y1, z1], "m": m, "g": "body"}

def throwables():
    shapes = {
        "frag_grenade": [b(5.5, 3, 5.5, 10.5, 10, 10.5, "olive"), b(5, 4, 6, 11, 9, 10, "olive"), b(6, 4, 5, 10, 9, 11, "olive"),
                         b(6.5, 10, 6.5, 9.5, 11.5, 9.5, "metal"), b(9, 5, 7.5, 10.2 + 1.3, 11.5, 8.5, "steel"),
                         b(4.8, 10.6, 7.6, 6.8, 12.4, 8.4, "brass")],
        "smoke_grenade": [b(5.5, 2, 5.5, 10.5, 12, 10.5, "steel"), b(5.4, 8, 5.4, 10.6, 9.5, 10.6, "green"),
                          b(6.5, 12, 6.5, 9.5, 13.5, 9.5, "metal"), b(9, 6, 7.5, 11.4, 13.5, 8.5, "black")],
        "molotov": [b(5.5, 1, 5.5, 10.5, 9, 10.5, "bakelite"), b(6.5, 9, 6.5, 9.5, 11, 9.5, "bakelite"),
                    b(7, 11, 7, 9, 13, 9, "glass"), b(6.8, 12.5, 6.8, 9.2, 14, 9.2, "cloth"),
                    b(7.3, 14, 7.3, 8.7, 16.5, 8.7, "flame")],
        "ammo_rocket": [b(7, 0, 7, 9, 6, 9, "steel"), b(5.5, 6, 5.5, 10.5, 12, 10.5, "olive"), b(6.5, 12, 6.5, 9.5, 14, 9.5, "olive"),
                        b(7.3, 14, 7.3, 8.7, 16, 8.7, "brass")],
        "ammo_40mm": [b(5.5, 3, 5.5, 10.5, 9, 10.5, "brass"), b(6, 9, 6, 10, 11.5, 10, "olive"), b(7, 11.5, 7, 9, 12.5, 9, "brass")],
    }
    for name, parts in shapes.items():
        dump(model(parts, small_display(0.55)), ASSETS, "models/item/%s.json" % name)
        dump({"model": {"type": "minecraft:model", "model": "warfare:item/%s" % name}}, ASSETS, "items/%s.json" % name)

# ------------------------------------------------------------------ flat icons

def flat(name, img):
    save(img, "item", name + ".png")
    dump({"parent": "minecraft:item/generated", "textures": {"layer0": "warfare:item/" + name}}, ASSETS, "models/item/%s.json" % name)
    dump({"model": {"type": "minecraft:model", "model": "warfare:item/" + name}}, ASSETS, "items/%s.json" % name)

def icon(rows, colors):
    img = Image.new("RGBA", (16, 16))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in colors: img.putpixel((x, y), tuple(colors[ch]) + (255,))
    return img

def ammo_icons():
    spec = {"ammo_9mm": (3, 6, (196, 158, 62), (150, 150, 155)), "ammo_50ae": (2, 7, (196, 158, 62), (180, 110, 60)),
            "ammo_556": (3, 9, (196, 158, 62), (90, 130, 90)), "ammo_762x39": (3, 9, (150, 120, 70), (180, 110, 60)),
            "ammo_762x51": (3, 11, (196, 158, 62), (180, 110, 60)), "ammo_12g": (3, 8, (190, 45, 40), (196, 158, 62)),
            "ammo_338": (2, 12, (196, 158, 62), (120, 90, 70)), "ammo_50bmg": (2, 14, (196, 158, 62), (50, 50, 55))}
    looks = [(name, name, values, None) for name, values in spec.items()]
    for name, (n, h, case, tip) in spec.items():
        for kind in gen_craft.CALIBRE_KINDS[name]:
            tip_colour, band = gen_craft.KIND_LOOK[kind]
            looks.append((name + gen_craft.SUFFIX[kind], name, (n, h, case, tip_colour), band))
    for out, name, (n, h, case, tip), band in looks:
        img = Image.new("RGBA", (16, 16)); d = ImageDraw.Draw(img)
        w = 3 if n == 3 else 4
        x = (16 - n * (w + 1)) // 2 + 1
        for i in range(n):
            top = 15 - h
            tl = max(2, h // 3)
            if name == "ammo_12g":
                d.rectangle([x, top, x + w - 1, 12], fill=case); d.rectangle([x, 13, x + w - 1, 14], fill=tip)
            else:
                d.rectangle([x, top + tl, x + w - 1, 14], fill=case)
                d.rectangle([x, top + 1, x + w - 1, top + tl - 1], fill=tip)
                d.rectangle([x + 1, top, x + w - 2, top], fill=tip)
                d.line([x, 13, x + w - 1, 13], fill=shade(case, .6))
            d.line([x, top + 2, x, 14], fill=shade(case, 1.3))
            if band:
                at = 14 - h // 3
                d.line([x, at, x + w - 1, at], fill=band)
                d.line([x, at + 1, x + w - 1, at + 1], fill=shade(band, .7))
            x += w + 1
        flat(out, img)

def gear_icons():
    o, d, k, s, g = (92, 102, 62), (62, 70, 42), (30, 30, 32), (140, 144, 150), (90, 255, 110)
    c = {"o": o, "d": d, "k": k, "s": s, "g": g, "t": (150, 130, 90), "b": (80, 62, 40)}
    helmet = ["................", "................", "................", ".....oooooo.....", "...oooooooooo...", "..oooooooooooo..",
              "..oooooooooooo..", ".oooooooooooooo.", ".dddddddddddddd.", ".dd..........dd.", ".dk..........kd.", "..k..........k..",
              "...k........k...", "................", "................", "................"]
    flat("combat_helmet", icon(helmet, c))
    assault = helmet[:3] + [".....kkkkkk.....", "...kkddddddkk...", "..kddddddddddk..", "..kddddddddddk..", ".kddddddddddddk.",
                            ".kkkkkkkkkkkkkk.", ".kkssssssssssskk", ".kks........skk.", "..ks........sk..", "...ksssssssk....", "................",
                            "................", "................"]
    flat("assault_helmet", icon(assault, c))
    nvg = helmet[:7] + [".oookkkookkkooo.", ".ddkgggkkgggkdd.", ".dkkgggkkgggkkd.", ".dk.kkk..kkk.kd.", "..k..........k..",
                        "...k........k...", "................", "................", "................"]
    flat("nvg_helmet", icon(nvg, c))
    vest = ["................", "...oo......oo...", "...ooo....ooo...", "...oooooooooo...", "..oooooooooooo..", "..odddddddddoo..",
            "..oooooooooooo..", "..oooooooooooo..", "..okkokkokkooo..", "..okdokdokdooo..", "..okdokdokdooo..", "..ooooooooooo...",
            "..dddddddddddd..", "..dddddddddddd..", "................", "................"]
    flat("plate_carrier", icon(vest, c))
    flat("juggernaut_vest", icon(["....kkkkkkkk....", "..kkddkkkkddkk..", ".kdddddddddddddk"[:16], "kddddddddddddddk", "kddkssssssssskdk"[:16],
                                  "kdkkdddddddddkkk"[:16], "kk.kdddddddddk.k"[:16], "...kssssssssssk."[:16], "...kdddddddddk..",
                                  "...kkkkkkkkkkk..", "...kddddkddddk..", "...kddddkddddk..", "...kkkkkkkkkkk..", "................",
                                  "................", "................"], c))
    flat("ghillie_cloak", icon(["......dddd......", "....ddoootdd....", "...dotodooodd...", "..doootdotooddd."[:16], "..dtodooodotod..",
                                ".ddoootdooooodd.", ".dotdoooodtodod.", ".doooodtoooood..", "..dodoooodotod..", "..doootdodooodd.",
                                "..dtodooooodtod.", "...doodtodoood..", "..d.ddo.dd.od.d.", "..d..d..d..d..d.", "................",
                                "................"], c))
    flat("camo_pants", icon(["................", "....kkkkkkkk....", "....oooddooo....", "....odoooodo....", "....oooooooo....",
                             "....oodooddo....", "....ooo..ooo....", "....odo..odo....", "....ooo..ooo....", "....ooo..ood....",
                             "....ddo..ooo....", "....ooo..odo....", "....ooo..ooo....", "....ddd..ddd....", "................",
                             "................"], c))
    flat("tactical_boots", icon(["................", "................", "................", "..bbb.....bbb...", "..bsb.....bsb...",
                                 "..bbb.....bbb...", "..bsb.....bsb...", "..bbb.....bbb...", "..bsbb....bsbb..", "..bbbbbb..bbbbbb",
                                 "..bbbbbb..bbbbbb", "..kkkkkk..kkkkkk", "................", "................", "................",
                                 "................"], c))
    flat("tripwire_kit", icon(["................", "................", "..s..........b..", "..s.....bb...b..", "..sssssoookssbss"[:16],
                               ".......oooo..b..", "......oooooo.b..", "......ooodoo.b..", "......oddooo.b..", ".......oooo..b..",
                               "........oo...b..", ".............b..", "............bbb.", "................", "................",
                               "................"], c))

def egg_icons():
    for name, ally in ROLE_IDS:
        base = (92, 110, 62) if ally else (150, 126, 88)
        band = (40, 110, 230) if ally else (215, 45, 35)
        img = Image.new("RGBA", (16, 16)); d = ImageDraw.Draw(img)
        d.ellipse([3, 1, 12, 14], fill=base, outline=shade(base, .5))
        for i in range(14):
            x, y = rnd.randint(4, 10), rnd.randint(3, 12)
            d.rectangle([x, y, x + 1, y], fill=shade(base, rnd.choice((.65, 1.3))))
        d.rectangle([4, 8, 11, 9], fill=band)
        role = name.split("_", 1)[1]
        for i in range({"rifleman": 1, "assault": 2, "gunner": 3, "sniper": 4}[role]):
            img.putpixel((5 + i * 2, 5), (255, 255, 255, 255))
        flat(name + "_spawn_egg", img)

def blueprint_icons(targets):
    for t in targets:
        img = Image.new("RGBA", (32, 32)); d = ImageDraw.Draw(img)
        d.rectangle([2, 3, 29, 28], fill=(30, 78, 150), outline=(170, 200, 240))
        for i in range(6, 29, 5):
            d.line([i, 4, i, 27], fill=(45, 100, 175)); d.line([3, i - 1, 28, i - 1], fill=(45, 100, 175))
        white = (235, 242, 255)
        if t in GUNS:
            parts = [e for e in GUNS[t]["parts"]]
            lo, hi = bounds(parts)
            k = min(24 / (hi[2] - lo[2]), 18 / (hi[1] - lo[1]))
            ox = 16 - (hi[2] - lo[2]) * k / 2; oy = 16 + (hi[1] - lo[1]) * k / 2
            for e in parts:
                d.rectangle([ox + (hi[2] - e["t"][2]) * k, oy - (e["t"][1] - lo[1]) * k,
                             ox + (hi[2] - e["f"][2]) * k, oy - (e["f"][1] - lo[1]) * k], fill=white)
        elif t == "explosives":
            d.ellipse([10, 12, 22, 25], fill=white); d.rectangle([13, 8, 19, 12], fill=white); d.line([19, 9, 24, 14], fill=white, width=2)
        elif t == "mines":
            d.ellipse([8, 16, 24, 24], fill=white); d.rectangle([12, 13, 20, 16], fill=white)
            for x in (10, 16, 22): d.line([x, 13, x, 9], fill=white, width=2)
        elif t == "sapper":
            d.line([9, 8, 18, 19], fill=white, width=3); d.line([23, 8, 14, 19], fill=white, width=3)
            d.line([14, 19, 10, 25], fill=white, width=3); d.line([18, 19, 22, 25], fill=white, width=3)
        elif t == "helmets":
            d.pieslice([7, 9, 25, 29], 180, 360, fill=white); d.rectangle([6, 19, 26, 21], fill=white)
        elif t == "muzzles":
            d.rectangle([7, 13, 23, 19], fill=white); d.rectangle([23, 15, 26, 17], fill=white)
        elif t == "sights":
            d.ellipse([9, 9, 23, 23], outline=white, width=2); d.line([16, 6, 16, 26], fill=white); d.line([6, 16, 26, 16], fill=white)
        elif t == "stocks":
            d.polygon([(7, 11), (25, 13), (25, 18), (17, 18), (12, 23), (7, 23)], fill=white)
        elif t == "lasers":
            d.rectangle([6, 13, 13, 19], fill=white); d.line([14, 16, 24, 16], fill=white); d.ellipse([22, 13, 27, 19], fill=white)
        elif t == "tactical":
            d.rectangle([7, 10, 25, 13], fill=white); d.rectangle([9, 13, 13, 25], fill=white); d.polygon([(18, 13), (23, 13), (25, 25), (20, 25)], fill=white)
        elif t == "special_ammo":
            for x in (8, 14, 20):
                d.rectangle([x, 14, x + 4, 25], fill=white); d.polygon([(x, 13), (x + 2, 7), (x + 4, 13)], fill=white)
        elif t == "armor":
            d.polygon([(9, 8), (13, 8), (13, 12), (19, 12), (19, 8), (23, 8), (24, 25), (8, 25)], fill=white)
        else:
            d.rectangle([10, 8, 22, 13], fill=white); d.rectangle([10, 13, 14, 25], fill=white); d.rectangle([18, 13, 22, 25], fill=white)
        flat("blueprint_" + t, img)

# ------------------------------------------------------------------ particles, entities, armour

def particles():
    def puts(name, imgs):
        for i, img in enumerate(imgs): save(img, "particle", "%s_%d.png" % (name, i))
        return ["warfare:%s_%d" % (name, i) for i in range(len(imgs))]
    holes = []
    for v in range(4):
        img = Image.new("RGBA", (16, 16))
        for y in range(16):
            for x in range(16):
                r = math.hypot(x - 7.5, y - 7.5) + rnd.uniform(-.8, .8)
                if r < 3: img.putpixel((x, y), (8, 7, 6, 255))
                elif r < 4.6: img.putpixel((x, y), (40, 34, 28, 235))
                elif r < 6.4 and rnd.random() < .45: img.putpixel((x, y), (70, 62, 52, 170))
        d = ImageDraw.Draw(img)
        for _ in range(4):
            a = rnd.uniform(0, 6.28)
            d.line([7.5 + 3 * math.cos(a), 7.5 + 3 * math.sin(a), 7.5 + 7.5 * math.cos(a + .2), 7.5 + 7.5 * math.sin(a + .2)], fill=(20, 16, 12, 200))
        holes.append(img)
    flashes = []
    for v in range(3):
        img = Image.new("RGBA", (16, 16))
        for y in range(16):
            for x in range(16):
                dx, dy = x - 7.5, y - 7.5
                r = math.hypot(dx, dy); a = math.atan2(dy, dx)
                reach = 4 + 3.8 * max(0, math.cos(a * (4 + v))) ** 3
                if r < reach:
                    k = r / reach
                    img.putpixel((x, y), (255, int(250 - 130 * k), int(200 - 190 * k), int(255 - 90 * k)))
        flashes.append(img)
    tracer = Image.new("RGBA", (8, 8))
    for y in range(8):
        for x in range(8):
            r = math.hypot(x - 3.5, y - 3.5)
            if r < 3.5: tracer.putpixel((x, y), (255, 235, 140, int(255 * (1 - r / 4.5))))
    puffs = []
    for v in range(4):
        blobs = [(rnd.uniform(9, 22), rnd.uniform(9, 22), rnd.uniform(5, 9)) for _ in range(7)]
        img = Image.new("RGBA", (32, 32))
        for y in range(32):
            for x in range(32):
                a = 0
                for bx, by, br in blobs:
                    a = max(a, min(1, (br - math.hypot(x - bx, y - by)) / 3.0))
                if a > 0:
                    k = int(235 - (y * 1.6) + rnd.uniform(-9, 9))
                    img.putpixel((x, y), (k, k, k, int(255 * a)))
        puffs.append(img)
    red = Image.new("RGBA", (8, 8))
    for y in range(8):
        for x in range(8):
            r = math.hypot(x - 3.5, y - 3.5)
            if r < 3.5: red.putpixel((x, y), (255, int(200 - 45 * r), int(150 - 40 * r), int(255 * (1 - r / 5))))
    dots = {}
    for colour, c in (("red", (255, 40, 30)), ("green", (60, 255, 80)), ("blue", (70, 150, 255))):
        img = Image.new("RGBA", (8, 8))
        for y in range(8):
            for x in range(8):
                r = math.hypot(x - 3.5, y - 3.5)
                if r < 1.6: img.putpixel((x, y), tuple(min(255, v + 120) for v in c) + (255,))
                elif r < 3.8: img.putpixel((x, y), c + (int(230 * (1 - (r - 1.6) / 2.6)),))
        dots[colour] = img
    drops = []
    for v in range(3):
        img = Image.new("RGBA", (8, 8))
        for y in range(8):
            for x in range(8):
                r = math.hypot(x - 3.5, (y - 3.5) * (1.0 + .2 * v)) + rnd.uniform(-.5, .5)
                if r < 3: img.putpixel((x, y), (int(150 - 20 * r), 6, 6, 255))
        drops.append(img)
    splats = []
    for v in range(4):
        img = Image.new("RGBA", (16, 16))
        d = ImageDraw.Draw(img)
        for i in range(7):
            cx, cy = 7.5 + rnd.uniform(-3, 3), 7.5 + rnd.uniform(-3, 3)
            r = rnd.uniform(1.4, 3.4)
            d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(rnd.randint(96, 126), 4, 4, 225))
        for i in range(9):
            a, far = rnd.uniform(0, 6.28), rnd.uniform(5, 7.4)
            x, y = int(7.5 + far * math.cos(a)), int(7.5 + far * math.sin(a))
            img.putpixel((max(0, min(15, x)), max(0, min(15, y))), (110, 6, 6, 230))
        splats.append(img)
    dump({"textures": puts("tracer_red", [red])}, ASSETS, "particles/tracer_red.json")
    for colour, img in dots.items():
        dump({"textures": puts("laser_" + colour, [img])}, ASSETS, "particles/laser_%s.json" % colour)
    dump({"textures": puts("blood", drops)}, ASSETS, "particles/blood.json")
    dump({"textures": puts("blood_splat", splats)}, ASSETS, "particles/blood_splat.json")
    dump({"textures": puts("bullet_hole", holes)}, ASSETS, "particles/bullet_hole.json")
    dump({"textures": puts("muzzle_flash", flashes)}, ASSETS, "particles/muzzle_flash.json")
    dump({"textures": puts("tracer", [tracer])}, ASSETS, "particles/tracer.json")
    # Keep the earlier RNG draws stable for unrelated particles; cloud sprites have their own seed.
    smoke = puts("smoke", gen_smoke.sprites())
    dump({"textures": smoke}, ASSETS, "particles/smoke_cloud.json")
    dump({"textures": smoke}, ASSETS, "particles/gun_smoke.json")

def camo_fill(img, box, colors, seed=0):
    x0, y0, x1, y1 = box
    for y in range(y0, y1):
        for x in range(x0, x1):
            c = colors[camo_index(x + seed, y + seed * 3)]
            img.putpixel((x, y), shade(c, 1 + rnd.uniform(-.06, .06)))

ROLE_IDS = [(s + "_" + r, s == "ally") for s in ("ally", "enemy") for r in ("rifleman", "assault", "gunner", "sniper")]

def skins():
    woodland = [(48, 58, 34), (86, 98, 56), (112, 116, 70), (78, 62, 40)]
    desert = [(108, 88, 60), (170, 146, 104), (196, 172, 126), (130, 104, 70)]
    dark = [(34, 36, 40), (60, 62, 66), (84, 84, 80), (48, 44, 40)]
    for name, ally in ROLE_IDS:
        role = name.split("_", 1)[1]
        colors = woodland if ally else dark if role in ("assault", "gunner") else desert
        img = Image.new("RGBA", (64, 64)); d = ImageDraw.Draw(img)
        seed = len(name) + (3 if ally else 11)
        skin = rnd.choice([(196, 150, 116), (168, 122, 90), (214, 170, 136)])
        # head
        for box in ((8, 0, 24, 8), (0, 8, 32, 16)):
            d.rectangle([box[0], box[1], box[2] - 1, box[3] - 1], fill=skin)
        d.rectangle([8, 0, 15, 7], fill=(60, 45, 32)); d.rectangle([0, 8, 31, 9], fill=(60, 45, 32))
        d.rectangle([24, 8, 31, 12], fill=(60, 45, 32))
        for ex in (9, 13):
            img.putpixel((ex, 12), (235, 235, 235, 255)); img.putpixel((ex + 1, 12), (50, 60, 80, 255))
        d.line([11, 14, 12, 14], fill=shade(skin, .65))
        if role in ("assault", "sniper"):
            camo_fill(img, (8, 13, 16, 16), colors, seed)
        # body, arms, legs (both layouts of the right and left limbs)
        camo_fill(img, (16, 16, 40, 32), colors, seed)
        for ox, oy in ((40, 16), (32, 48)):
            camo_fill(img, (ox, oy, ox + 16, oy + 16), colors, seed + 5)
            d.rectangle([ox, oy + 14, ox + 15, oy + 15], fill=(52, 48, 40))
            d.rectangle([ox + 8, oy, ox + 11, oy + 3], fill=(52, 48, 40))
            d.rectangle([ox, oy + 6, ox + 15, oy + 7], fill=(40, 110, 230) if ally else (215, 45, 35))
        for ox, oy in ((0, 16), (16, 48)):
            camo_fill(img, (ox, oy, ox + 16, oy + 16), colors, seed + 9)
            d.rectangle([ox, oy + 12, ox + 15, oy + 15], fill=(48, 38, 28))
        d.rectangle([16, 29, 39, 30], fill=(40, 34, 26))
        save(img, "entity", name + ".png")
    wire = Image.new("RGBA", (16, 16), (176, 176, 168, 255))
    ImageDraw.Draw(wire).rectangle([0, 8, 15, 15], fill=(88, 98, 58))
    ImageDraw.Draw(wire).rectangle([0, 11, 15, 12], fill=(196, 158, 62))
    save(wire, "entity", "tripwire.png")

def armor():
    olive = [(56, 64, 38), (92, 102, 62), (110, 118, 74), (74, 66, 44)]
    dark = [(30, 34, 28), (48, 54, 40), (62, 68, 50), (40, 38, 30)]
    leaf = [(38, 66, 26), (70, 104, 40), (110, 132, 52), (86, 74, 36)]
    black = (30, 31, 34)

    def layer(): return Image.new("RGBA", (64, 32))

    def helmet_base(colors, low=4):
        img = layer()
        camo_fill(img, (8, 0, 16, 8), colors, 2)
        camo_fill(img, (0, 8, 32, 8 + low), colors, 4)
        d = ImageDraw.Draw(img)
        d.rectangle([8, 11, 15, 8 + low - 1], fill=(0, 0, 0, 0))
        d.line([0, 8 + low - 1, 7, 8 + low - 1], fill=shade(colors[0], .8))
        d.line([16, 8 + low - 1, 31, 8 + low - 1], fill=shade(colors[0], .8))
        return img

    res = {}
    img = helmet_base(olive); res["combat_helmet"] = img
    img = helmet_base(dark, 6); d = ImageDraw.Draw(img)
    d.line([8, 10, 15, 10], fill=(90, 140, 170)); d.line([0, 13, 7, 13], fill=black); d.line([16, 13, 23, 13], fill=black)
    res["assault_helmet"] = img
    img = helmet_base(olive); d = ImageDraw.Draw(img)
    d.rectangle([8, 10, 15, 12], fill=black)
    for x in (9, 13): d.rectangle([x, 11, x + 1, 12], fill=(90, 255, 110))
    d.rectangle([11, 8, 12, 10], fill=black)
    res["nvg_helmet"] = img
    img = layer(); d = ImageDraw.Draw(img)
    for box in ((20, 22, 28, 30), (32, 21, 40, 30), (16, 26, 20, 30), (28, 26, 32, 30)):
        camo_fill(img, box, olive, 7)
    for x in (21, 26): d.rectangle([x, 20, x, 22], fill=(70, 74, 48)); d.rectangle([x, 16, x, 19], fill=(70, 74, 48))
    for x in (20, 23, 26): d.rectangle([x, 26, x + 1, 28], fill=(48, 52, 34))
    d.line([16, 29, 39, 29], fill=black)
    res["plate_carrier"] = img
    img = layer(); camo_fill(img, (16, 16, 40, 32), dark, 9); camo_fill(img, (40, 16, 56, 24), dark, 3); d = ImageDraw.Draw(img)
    d.rectangle([20, 22, 27, 27], fill=(70, 74, 70)); d.rectangle([22, 23, 25, 26], fill=(95, 98, 92))
    d.line([16, 29, 39, 29], fill=black); d.line([20, 20, 27, 20], fill=(95, 98, 92)); d.line([40, 23, 55, 23], fill=black)
    res["juggernaut_vest"] = img
    img = layer(); camo_fill(img, (16, 16, 40, 32), leaf, 13); camo_fill(img, (40, 16, 56, 32), leaf, 15)
    for y in range(16, 32):
        for x in range(16, 56):
            if rnd.random() < .16 or (y > 28 and rnd.random() < .45): img.putpixel((x, y), (0, 0, 0, 0))
    res["ghillie_cloak"] = img
    boots = layer(); d = ImageDraw.Draw(boots)
    d.rectangle([0, 26, 15, 31], fill=(78, 60, 40)); d.rectangle([8, 16, 11, 19], fill=(30, 26, 22))
    d.line([0, 31, 15, 31], fill=(30, 26, 22))
    for y in (27, 29): d.line([5, y, 6, y], fill=(160, 150, 130))
    res["tactical_boots"] = boots
    for name, img in res.items():
        save(img, "entity", "equipment", "humanoid", name + ".png")
        dump({"layers": {"humanoid": [{"texture": "warfare:" + name}]}}, ASSETS, "equipment/%s.json" % name)
    pants = layer(); camo_fill(pants, (0, 16, 16, 30), olive, 21); camo_fill(pants, (16, 27, 40, 32), olive, 23)
    d = ImageDraw.Draw(pants); d.line([16, 27, 39, 27], fill=black); d.rectangle([4, 24, 7, 26], fill=(62, 70, 44))
    save(pants, "entity", "equipment", "humanoid_leggings", "camo_pants.png")
    dump({"layers": {"humanoid_leggings": [{"texture": "warfare:camo_pants"}]}}, ASSETS, "equipment/camo_pants.json")

# ------------------------------------------------------------------ sounds

SOUND_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "sounds")
# how many blocks away each kind of sound still carries
CARRY = {"shot": 64, "far": 200, "suppressed": 24, "mech": 16, "tail.out": 80, "tail.in": 24, "casing": 10, "hull": 10, "flyby": 12,
         "ricochet": 32, "explosion": 64, "explosion_far": 200, "draw": 12, "pin": 16, "hiss": 32, "nvg": 16,
         "mine_arm": 10, "mine_trigger": 24, "detector": 8, "c4_beep": 32, "defuse_step": 12, "defuse_ok": 16,
         "defuse_fail": 16, "mask_on": 12, "flare": 64}

def sounds():
    """Copies the recordings built by gen_sounds.py and describes them in sounds.json."""
    files = sorted(f[:-4] for f in os.listdir(SOUND_DIR) if f.endswith(".ogg"))
    os.makedirs(os.path.join(ASSETS, "sounds"), exist_ok=True)
    events = {}
    for f in files:
        shutil.copyfile(os.path.join(SOUND_DIR, f + ".ogg"), path(ASSETS, "sounds", f + ".ogg"))
        base = f.rstrip("0123456789")
        gun, kind = next(((g, k) for g in GUNS for k in ("shot", "far", "suppressed") if f.startswith(g + "_" + k)), (None, None))
        if gun:
            event, carry, subtitle = "gun.%s.%s" % (gun, kind), CARRY[kind], "shot"
        elif base.startswith("tail_"):
            side = base.split("_")[1]
            event, carry, subtitle = "tail.%s_%s" % (side, base.split("_")[2]), CARRY["tail." + side], None
        elif base in CARRY:
            event = base
            carry = CARRY[event]
            subtitle = "explosive" if event in ("explosion", "explosion_far", "pin", "hiss", "mine_trigger", "c4_beep") else None if event in ("casing", "hull") else "gear"
        else:
            family, action = f.split("_", 1)
            event, carry, subtitle = "mech.%s.%s" % (family, action), CARRY["mech"], "gear"
        entry = events.setdefault(event, {"sounds": []})
        if subtitle:
            entry["subtitle"] = "subtitles.warfare." + subtitle
        entry["sounds"].append({"name": "warfare:" + f, "attenuation_distance": carry})
    dump(events, ASSETS, "sounds.json")

# ------------------------------------------------------------------ recipes and blueprints

LETTERS = {"s": "warfare:steel_ingot", "c": "warfare:copper_plate", "I": "minecraft:iron_ingot", "N": "minecraft:iron_nugget", "X": "minecraft:iron_block", "C": "minecraft:copper_ingot",
           "G": "minecraft:gunpowder", "P": "#minecraft:planks", "R": "minecraft:redstone", "S": "minecraft:string",
           "T": "minecraft:stick", "L": "minecraft:leather", "O": "minecraft:gold_ingot", "D": "minecraft:diamond",
           "A": "minecraft:glass_pane", "K": "minecraft:charcoal", "E": "minecraft:green_dye", "W": "#minecraft:wool",
           "F": "#minecraft:leaves", "Y": "minecraft:paper", "Q": "minecraft:quartz", "M": "minecraft:amethyst_shard",
           "Z": "minecraft:tnt", "H": "minecraft:tripwire_hook", "J": "minecraft:glass_bottle", "U": "minecraft:coal",
           "V": "warfare:frag_grenade", "1": "warfare:combat_helmet", "2": "warfare:plate_carrier",
           "a": "warfare:aluminium_ingot", "l": "warfare:lead_core", "z": "warfare:zinc_ingot", "n": "warfare:alloy_steel_ingot",
           "h": "warfare:raw_sulfur", "p": "warfare:polymer", "w": "warfare:copper_wire", "r": "warfare:spring",
           "q": "warfare:armor_plate", "t": "warfare:titanium_plate", "k": "warfare:circuit_board"}
EXAMPLE = {"#minecraft:planks": "minecraft:oak_planks", "#minecraft:coals": "minecraft:coal", "#minecraft:wool": "minecraft:white_wool",
           "#minecraft:leaves": "minecraft:oak_leaves"}

# blueprint -> list of (result, count, rows); B in a row is the blueprint itself
BLUEPRINT_RECIPES = {
    "explosives": [("frag_grenade", 3, ["Bl ", "IGI", " I "]), ("smoke_grenade", 3, ["Bz ", "IKI", " G "]),
                   ("molotov", 2, ["BS ", " U ", " J "]), ("tripwire_kit", 1, ["BH ", " V ", " T "])],
    "mines": [("mine_ap", 2, ["BN ", "lGl", " r "]), ("mine_frag", 2, ["BH ", "lGl", " n "]),
              ("mine_contact", 2, ["BN ", "NGN", " r "]), ("mine_signal", 3, ["BY ", "zGz", " r "]),
              ("mine_gas", 1, ["BA ", "hJh", " n "]), ("gas_grenade", 2, ["Bz ", "hJh", " N "])],
    "sapper": [("c4_charge", 1, ["BwR", "pZp", " k "]), ("detonator", 1, ["Bw ", "pkp", " R "]),
               ("mine_detector", 1, ["Bw ", "wkw", " T "]), ("defusal_kit", 1, ["B  ", "n n", "p p"])],
    "helmets": [("combat_helmet", 1, ["nqn", "nBn"]), ("assault_helmet", 1, ["ntn", "nBn"]),
                ("nvg_helmet", 1, ["ARA", "k1k", " B "]), ("gas_mask", 1, ["LBL", "AaA", " K "])],
    "armor": [("plate_carrier", 1, ["L L", "qBq", "qqq"]), ("juggernaut_vest", 1, ["qBq", "t2t", "qtq"]),
              ("ghillie_cloak", 1, ["FBF", "FSF", "F F"])],
    "uniform": [("camo_pants", 1, ["WBW", "E E", "W W"]), ("tactical_boots", 1, [" B ", "L L", "n n"])],
}
EXPLOSIVE_AMMO = [("ammo_rocket", 2, [" a ", "cZc", "BG "]), ("ammo_40mm", 6, ["asa", "lGl", "Bc "])]

def shaped_json(blueprint, result, count, recipe):
    dump({"type": "minecraft:crafting_shaped", "category": "equipment", "key": recipe["keys"], "pattern": recipe["rows"],
          "result": {"id": "warfare:" + result, "count": count}}, DATA, "recipe/%s.json" % result)

def every_recipe():
    """result -> (blueprint or None, count, recipe): the shaped ones of this file and everything from gen_craft."""
    out = gen_craft.all_recipes()
    older = [(bp, entry) for bp, lst in BLUEPRINT_RECIPES.items() for entry in lst]
    older += [("explosives", entry) for entry in EXPLOSIVE_AMMO]
    for bp, (result, count, rows) in older:
        keys = {ch: "warfare:blueprint_" + bp if ch == "B" else LETTERS[ch] for row in rows for ch in row if ch != " "}
        assert result not in out, result
        out[result] = (bp, count, {"rows": rows, "keys": keys})
    return out

def grid(recipe):
    """The nine cells as shown on a blueprint."""
    example = lambda item: EXAMPLE.get(item, item)
    if "items" in recipe:
        cells = [example(i) for i in recipe["items"]]
        return cells + [""] * (9 - len(cells))
    rows = recipe["rows"]
    cells = []
    for r in range(3):
        for c in range(3):
            ch = rows[r][c] if r < len(rows) and c < len(rows[r]) else " "
            cells.append("" if ch == " " else example(recipe["keys"][ch]))
    return cells

def recipes():
    everything = every_recipe()
    pages = {}
    for result, (bp, count, recipe) in everything.items():
        if "items" in recipe:
            dump({"type": "minecraft:crafting_shapeless", "category": "equipment", "ingredients": recipe["items"],
                  "result": {"id": "warfare:" + result, "count": count}}, DATA, "recipe/%s.json" % result)
        else:
            shaped_json(bp, result, count, recipe)
        # what needs no blueprint is written down in the gunsmith's manual
        pages.setdefault(bp or "manual", []).append((result, count, grid(recipe)))
    lines = []
    for bp, lst in pages.items():
        entries = ['new Recipe("warfare:%s", %d, new String[] {%s})' % (result, count, ", ".join('"%s"' % c for c in cells))
                   for result, count, cells in lst]
        lines.append('\t\tMap.entry("%s", List.of(\n\t\t\t\t%s))' % (bp, ",\n\t\t\t\t".join(entries)))
    java = ("package dev.warfare.item;\n\nimport java.util.List;\nimport java.util.Map;\n\n"
            "/** Generated by tools/gen_assets.py: what every blueprint and the manual teach. */\npublic final class BlueprintData {\n"
            "\tpublic record Recipe(String result, int count, String[] grid) {\n\t}\n\n"
            "\tpublic static final Map<String, List<Recipe>> RECIPES = Map.ofEntries(\n" + ",\n".join(lines) + ");\n}\n")
    with open(path(ROOT, "src/main/java/dev/warfare/item/BlueprintData.java"), "w") as fh: fh.write(java)
    # the game test crafts every one of them
    with open(path(ROOT, "src/gametest/resources/warfare-recipes.txt"), "w") as fh: fh.write("\n".join(sorted(everything)) + "\n")

def wrists(g):
    """Where the sleeves start, in model pixels."""
    grip, support = g["grip"], g["support"]
    _, y, z = gen_guns.raked(g, (grip[0], grip[1], grip[2] + 1.4))
    return (8.7, y - 1.7, z + 1.6), (support[0] - 1.4, max(-9, support[1]) - 2.0, support[2] + 3.0)

def gun_java():
    def vec(values):
        return "new float[] {%s}" % ", ".join("%.4ff" % v for v in values)
    cases = []
    for name, g in GUNS.items():
        scale, _ = hold(g)
        hand = [v / 16 for v in gun_display(g)["firstperson_righthand"]["translation"]]
        port = SHELLS[name][0] if name in SHELLS else g["mag"]
        grip, support = g["grip"], g["support"]
        right_wrist, left_wrist = wrists(g)
        parts = ", ".join('"%s"' % key for key in gun_parts(name, g))
        mount = gen_attach.MOUNTS[name][0][0]
        cases.append("\t\t\tcase %s -> new Gun(%.3ff, %s, %s,\n\t\t\t\t\t%s, %s, %s, %s, %s, %s, %s, %.2ff, %s, %.2ff, %.2ff,\n\t\t\t\t\tnew String[] {%s});\n"
                     % (name.upper(), scale, vec(hand), vec(aim_offset(g)), vec(g["mag"]), vec(g["bolt"]), vec(g["support"]),
                        vec(g["grip"]), vec(port), vec(right_wrist), vec(left_wrist), g["cycle_move"], str(g["pistol"]).lower(), g["sight"], mount, parts))
    eyes = "".join("\t\t\tcase %s -> %.2ff;\n" % (att.upper(), height) for att, height in gen_attach.EYE.items())
    java = ("package dev.warfare.client;\n\nimport dev.warfare.item.Attachment;\nimport dev.warfare.item.GunSpec;\n\n"
            "/** Generated by tools/gen_assets.py: the shape of every gun, for the first person animation. */\n"
            "public final class GunModelData {\n"
            "\t/**\n\t * scale and hand place the model in front of the camera (blocks), aim brings the sights to the eye;\n"
            "\t * the other points are model pixels. sight is the eye height of the gun's own sight, mount where others sit.\n\t */\n"
            "\tpublic record Gun(float scale, float[] hand, float[] aim, float[] mag, float[] bolt, float[] support, float[] grip,\n"
            "\t\t\tfloat[] port, float[] rightWrist, float[] leftWrist, float cycleMove, boolean pistol, float sight, float mount,\n"
            "\t\t\tString[] parts) {\n\t}\n\n"
            "\t/** How high above its mount the eye looks through an attached sight. */\n"
            "\tpublic static float eye(Attachment sight) {\n\t\treturn switch (sight) {\n" + eyes +
            "\t\t\tdefault -> 1.5f;\n\t\t};\n\t}\n\n"
            "\tpublic static Gun of(GunSpec spec) {\n\t\treturn switch (spec) {\n"
            + "".join(cases) + "\t\t};\n\t}\n}\n")
    with open(path(ROOT, "src/client/java/dev/warfare/client/GunModelData.java"), "w") as fh: fh.write(java)

def damage():
    for name, message in (("bullet", "bullet"), ("bullet_ap", "bullet"), ("shrapnel", "shrapnel")):
        dump({"message_id": "warfare." + message, "scaling": "when_caused_by_living_non_player", "exhaustion": 0.1},
             DATA, "damage_type/%s.json" % name)
    rounds = ["warfare:bullet", "warfare:bullet_ap"]
    for tag, values in {"bypasses_cooldown": rounds, "is_projectile": rounds, "no_knockback": rounds,
                        "bypasses_armor": ["warfare:bullet_ap"], "is_explosion": ["warfare:shrapnel"]}.items():
        dump({"values": values}, RES, "data/minecraft/tags/damage_type/%s.json" % tag)

def mod_icon():
    img = Image.new("RGBA", (128, 128), (58, 66, 40, 255)); d = ImageDraw.Draw(img)
    for y in range(128):
        for x in range(128):
            img.putpixel((x, y), shade([(48, 58, 34), (80, 92, 52), (104, 108, 66), (74, 60, 40)][camo_index(x // 6, y // 6)], 1))
    parts = GUNS["ak74"]["parts"]; lo, hi = bounds(parts); k = 112 / (hi[2] - lo[2])
    for e in parts:
        d.rectangle([8 + (hi[2] - e["t"][2]) * k, 90 - (e["t"][1] - lo[1]) * k, 8 + (hi[2] - e["f"][2]) * k, 90 - (e["f"][1] - lo[1]) * k],
                    fill=(20, 20, 22, 255))
    img.save(path(ASSETS, "icon.png"))

def main():
    shutil.rmtree(ASSETS, ignore_errors=True)
    shutil.rmtree(os.path.join(DATA, "recipe"), ignore_errors=True)
    palette(); guns(); throwables(); melee(); ammo_icons(); craft_icons(); gear_icons(); egg_icons()
    gen_ores.build(ASSETS, DATA, RES, dump, save, flat)
    gen_explosives.build(ASSETS, dump, save, flat)
    blueprint_icons(list(GUNS) + list(BLUEPRINT_RECIPES) + ["muzzles", "sights", "stocks", "lasers", "tactical", "special_ammo"]); particles(); skins(); armor(); sounds(); recipes(); gun_java(); damage(); mod_icon()
    import gen_lang
    gen_lang.write(ASSETS, dump)

if __name__ == "__main__":
    main()
