"""Mines, C4, the sapper's tools, the gas grenade and the gas mask: textures and 3D models.

Every device has its own 32x32 texture, cut into named regions, and its own model. In a model the floor is at y = 0:
the same model lies in the world (see DeviceRenderer) and in the hand. Called from gen_assets.py.
"""
import math
import random

from PIL import Image, ImageDraw

# Where each region lies in a texture, in the 0..16 units of model uv; one unit is two pixels.
REGIONS = {
    "top": (0, 0, 8, 8), "side": (8, 0, 16, 4), "dark": (8, 4, 16, 8),
    "a": (0, 8, 4, 12), "b": (4, 8, 8, 12), "c": (8, 8, 12, 12), "d": (12, 8, 16, 12),
    "e": (0, 12, 4, 16), "f": (4, 12, 8, 16), "g": (8, 12, 12, 16), "h": (12, 12, 16, 16),
}
FACES = ("north", "south", "east", "west", "up", "down")


def box(x0, y0, z0, x1, y1, z1, m=None, up=None, side=None, down=None, north=None):
    """A cuboid; m paints every face, the others override single ones."""
    faces = {}
    for face in FACES:
        region = m
        if face == "up":
            region = up or m
        elif face == "down":
            region = down or m or "dark"
        else:
            region = side or m
            if face == "north" and north:
                region = north
        faces[face] = {"uv": list(REGIONS[region]), "texture": "#t"}
    return {"from": [x0, y0, z0], "to": [x1, y1, z1], "faces": faces}


def px(region):
    u0, v0, u1, v1 = REGIONS[region]
    return [u0 * 2, v0 * 2, u1 * 2 - 1, v1 * 2 - 1]


def shade(colour, k):
    return tuple(max(0, min(255, int(c * k))) for c in colour[:3]) + (255,)


class Skin:
    """The texture of one device."""

    def __init__(self, name, body):
        self.rnd = random.Random(name)
        self.img = Image.new("RGBA", (32, 32), shade(body, 1))
        self.draw = ImageDraw.Draw(self.img)
        self.fill("top", body, 1.08)
        self.fill("side", body, 1.0)
        self.fill("dark", body, 0.6)
        for region in "abcdefgh":
            self.fill(region, body, 0.85)

    def fill(self, region, colour, k=1.0, grain=0.09, rim=True):
        x0, y0, x1, y1 = px(region)
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                edge = 1.18 if rim and (x == x0 or y == y0) else 0.72 if rim and (x == x1 or y == y1) else 1.0
                self.img.putpixel((x, y), shade(colour, k * edge * (1 + self.rnd.uniform(-grain, grain))))

    def bolts(self, region, colour):
        x0, y0, x1, y1 = px(region)
        for x in (x0 + 2, x1 - 2):
            for y in (y0 + 2, y1 - 2):
                self.draw.point((x, y), fill=shade(colour, 1.4))
                self.draw.point((x + 1, y + 1), fill=shade(colour, 0.45))

    def stripes(self, region, first, second, width=2):
        x0, y0, x1, y1 = px(region)
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.img.putpixel((x, y), shade(first if ((x + y) // width) % 2 else second, 1))


OLIVE, EARTH, STEEL, BLACK = (88, 98, 56), (112, 96, 64), (128, 132, 138), (34, 35, 38)
RED, YELLOW, ORANGE, GREEN = (178, 46, 36), (214, 176, 44), (214, 112, 32), (70, 122, 58)


def mine_ap():
    s = Skin("mine_ap", EARTH)
    s.fill("top", OLIVE, 1.0)
    for r in (7, 4):
        s.draw.ellipse([8 - r, 8 - r, 7 + r, 7 + r], outline=shade(OLIVE, 0.6))
    s.draw.line([4, 4, 11, 11], fill=shade(OLIVE, 0.55))
    s.draw.line([11, 4, 4, 11], fill=shade(OLIVE, 0.55))
    s.bolts("side", EARTH)
    s.fill("a", STEEL)
    s.fill("b", RED)
    s.fill("c", OLIVE, 0.75)
    return s, [
        box(4, 0, 3, 12, 2, 13, up="c", side="side"), box(3, 0, 4, 13, 1.9, 12, up="c", side="side"),
        box(5, 2, 5, 11, 2.6, 11, "a"), box(5.5, 2.6, 5.5, 10.5, 3.5, 10.5, up="top", side="c"),
        box(7, 3.5, 7, 9, 4.1, 9, "b"), box(13, 0.4, 7, 14.2, 1.6, 9, "a")]


def mine_frag():
    s = Skin("mine_frag", OLIVE)
    for x in range(17, 31, 3):
        s.draw.line([x, 1, x, 6], fill=shade(OLIVE, 0.6))
    s.draw.line([17, 4, 30, 4], fill=shade(YELLOW, 0.9))
    s.fill("a", STEEL)
    s.fill("b", YELLOW)
    s.fill("c", BLACK)
    s.bolts("top", OLIVE)
    return s, [
        box(5, 0, 5, 11, 1, 11, "a"), box(6, 1, 5, 10, 8, 11, up="top", side="side"),
        box(5, 1, 6, 11, 7.9, 10, up="top", side="side"), box(4.9, 5.6, 4.9, 11.1, 6.5, 11.1, "b"),
        box(6.5, 8, 6.5, 9.5, 9.4, 9.5, "a"), box(7.6, 9.4, 7.6, 8.4, 12.5, 8.4, "c"),
        box(5.8, 9.4, 7.7, 6.4, 11.4, 8.3, "c"), box(9.6, 9.4, 7.7, 10.2, 11.4, 8.3, "c"),
        box(7.3, 12.5, 7.3, 8.7, 13.2, 8.7, "b")]


def mine_contact():
    s = Skin("mine_contact", (74, 80, 86))
    s.draw.ellipse([2, 2, 13, 13], outline=shade(STEEL, 1.0))
    s.bolts("top", STEEL)
    s.stripes("side", YELLOW, BLACK)
    s.fill("a", STEEL)
    s.fill("b", RED)
    s.fill("c", (74, 80, 86), 1.15)
    horns = []
    for x, z in ((4.6, 4.6), (10.4, 4.6), (4.6, 10.4), (10.4, 10.4)):
        horns += [box(x, 2.4, z, x + 1, 4.6, z + 1, "a"), box(x - 0.15, 4.6, z - 0.15, x + 1.15, 5.4, z + 1.15, "b")]
    return s, [
        box(4, 0, 4, 12, 2.5, 12, up="top", side="side"), box(3, 0, 5, 13, 2.4, 11, up="c", side="side"),
        box(5, 0, 3, 11, 2.3, 13, up="c", side="side"), box(5.8, 2.5, 5.8, 10.2, 4, 10.2, "c"),
        box(7.4, 4, 7.4, 8.6, 6.4, 8.6, "a"), box(7.1, 6.4, 7.1, 8.9, 7.4, 8.9, "b")] + horns


def mine_signal():
    s = Skin("mine_signal", (150, 152, 140))
    s.fill("side", (150, 152, 140))
    s.draw.rectangle([18, 2, 29, 5], fill=shade((232, 228, 210), 1))
    s.draw.line([20, 3, 27, 3], fill=shade(RED, 1))
    s.draw.line([20, 4, 25, 4], fill=shade(BLACK, 1.5))
    s.fill("a", BLACK)
    s.fill("b", ORANGE)
    s.fill("c", STEEL)
    s.fill("top", ORANGE, 1.1)
    s.draw.ellipse([4, 4, 11, 11], fill=shade(BLACK, 1.2))
    return s, [
        box(5, 0, 5, 11, 0.8, 11, "a"), box(6, 0.8, 6, 10, 7, 10, up="c", side="side"),
        box(5.6, 1.6, 5.6, 10.4, 2.4, 10.4, "a"), box(5.7, 7, 5.7, 10.3, 8.6, 10.3, up="top", side="b"),
        box(10, 4.6, 7.5, 11.8, 5.2, 8.5, "c"), box(11.3, 0, 7.6, 11.8, 4.6, 8.4, "a")]


def mine_gas():
    s = Skin("mine_gas", GREEN)
    s.stripes("side", YELLOW, BLACK, 3)
    x0, y0, x1, y1 = px("side")
    s.draw.rectangle([x0, y0, x1, y0 + 4], fill=shade(GREEN, 1))
    s.draw.ellipse([x0 + 6, y0, x0 + 9, y0 + 3], fill=shade((232, 228, 210), 1))
    s.fill("a", STEEL)
    s.fill("b", YELLOW)
    s.fill("c", GREEN, 0.8)
    return s, [
        box(4.5, 0, 4.5, 11.5, 1, 11.5, "a"), box(5, 1, 5, 11, 6, 11, up="c", side="side"),
        box(4.4, 1, 6, 11.6, 5.9, 10, up="c", side="side"), box(6, 1, 4.4, 10, 5.8, 11.6, up="c", side="side"),
        box(6, 6, 6, 10, 7.2, 10, "c"), box(7.3, 7.2, 7.3, 8.7, 8.6, 8.7, "a"),
        box(6, 8.6, 7.4, 10, 9.3, 8.6, "b"), box(7.4, 8.65, 6, 8.6, 9.25, 10, "b")]


def c4(lit=False):
    paste = (188, 172, 128)
    s = Skin("c4", paste)
    for y in (3, 6):
        s.draw.line([17, y, 30, y], fill=shade(paste, 0.8))
    s.draw.rectangle([19, 2, 27, 5], fill=shade((232, 228, 210), 1))
    for x in range(20, 27, 2):
        s.draw.line([x, 3, x, 4], fill=shade(BLACK, 1.4))
    # the face of the control unit: a small screen and nine keys
    s.fill("top", BLACK, 1.3)
    s.draw.rectangle([2, 2, 13, 6], fill=shade((60, 14, 12) if not lit else (235, 60, 40), 1))
    for i, x in enumerate((4, 7, 10)):
        s.draw.line([x, 3, x, 5], fill=shade((140, 30, 26) if not lit else (255, 230, 200), 1))
    for row in range(3):
        for col in range(3):
            x, y = 3 + col * 4, 8 + row * 2
            s.draw.rectangle([x, y, x + 1, y], fill=shade(STEEL, 1.15))
    s.fill("a", BLACK)
    s.fill("b", RED)
    s.fill("c", (255, 70, 50) if lit else (90, 24, 20), 1.0, grain=0.03)
    s.fill("d", (46, 96, 178))
    s.fill("e", STEEL)
    s.fill("f", paste, 1.0)
    return s, [
        box(2, 0, 4, 14, 3, 7.8, up="f", side="side"), box(2, 0, 8.2, 14, 3, 12, up="f", side="side"),
        box(3.2, 0, 3.8, 4.8, 3.2, 12.2, "a"), box(11.2, 0, 3.8, 12.8, 3.2, 12.2, "a"),
        box(5.5, 3, 5, 10.5, 4.6, 11, up="top", side="a"), box(9, 4.6, 5.3, 10.2, 5.2, 6.5, "c"),
        box(3.8, 3.2, 6.2, 5.5, 3.7, 6.8, "b"), box(3.8, 3.2, 6.2, 4.4, 3.7, 10, "b"),
        box(10.5, 3.2, 9.2, 12.2, 3.7, 9.8, "d"), box(11.6, 3.2, 6, 12.2, 3.7, 9.8, "d"),
        box(10.6, 3, 10.4, 11.1, 8.5, 10.9, "e")]


def detonator():
    s = Skin("detonator", (62, 70, 50))
    s.fill("top", (62, 70, 50), 1.1)
    s.draw.rectangle([18, 1, 29, 4], fill=shade((130, 190, 120), 1))
    s.draw.line([20, 2, 27, 2], fill=shade((30, 60, 30), 1))
    for x in (19, 23, 27):
        s.draw.rectangle([x, 6, x + 1, 6], fill=shade(STEEL, 1.2))
    s.fill("a", BLACK)
    s.fill("b", RED, 1.1)
    s.fill("c", STEEL)
    s.fill("d", (62, 70, 50))
    return s, [
        box(5.5, 0, 6.5, 10.5, 9, 9.5, up="top", side="d", north="side"), box(6, 0.5, 6.2, 10, 3.5, 9.8, "a"),
        box(6.8, 9, 7, 8.6, 10.6, 9, "b"), box(6.2, 9, 6.8, 6.8, 10.8, 9.2, "a"),
        box(9.4, 9, 8.4, 10, 15, 9, "c"), box(9.2, 15, 8.2, 10.2, 15.8, 9.2, "a")]


def mine_detector():
    s = Skin("mine_detector", (72, 80, 58))
    s.fill("top", BLACK, 1.4)
    for r in (7, 4):
        s.draw.ellipse([8 - r, 8 - r, 7 + r, 7 + r], outline=shade(ORANGE, 0.9))
    s.draw.rectangle([18, 1, 29, 5], fill=shade((120, 200, 130), 1))
    s.draw.line([19, 4, 22, 4, 23, 2, 24, 4, 28, 4], fill=shade((20, 60, 24), 1))
    s.fill("a", BLACK)
    s.fill("b", STEEL)
    s.fill("c", ORANGE)
    s.fill("d", (72, 80, 58))
    return s, [
        box(7.2, 0, 7.2, 8.8, 5, 8.8, "a"), box(5.8, 5, 6.6, 10.2, 8.6, 9.4, up="d", side="d", north="side"),
        box(9, 8.6, 7.4, 9.8, 9.2, 8.6, "c"), box(7.6, 8.6, 7.6, 8.4, 13, 8.4, "b"),
        box(4, 13, 5, 12, 14, 11, up="top", side="a", down="top"), box(5, 13, 4, 11, 13.9, 12, up="top", side="a", down="top")]


def defusal_kit():
    s = Skin("defusal_kit", STEEL)
    s.fill("a", STEEL, 0.9)
    s.fill("b", YELLOW)
    s.fill("c", BLACK)
    s.fill("d", STEEL, 1.15)
    jaws = [box(6.2, 10, 7.2, 7.7, 13.5, 8.8, "d"), box(8.3, 10, 7.2, 9.8, 13.5, 8.8, "d"),
            box(6.7, 13.5, 7.4, 7.8, 15, 8.6, "a"), box(8.2, 13.5, 7.4, 9.3, 15, 8.6, "a")]
    handles = []
    for x, angle in ((5.4, -10), (9, 10)):
        for part in (box(x, 1, 7.2, x + 1.6, 8.6, 8.8, "b"), box(x - 0.1, 0.4, 7.1, x + 1.7, 1.6, 8.9, "c")):
            part["rotation"] = {"origin": [8, 9, 8], "axis": "z", "angle": angle}
            handles.append(part)
    return s, jaws + handles + [box(6, 8.4, 7, 10, 10, 9, "a"), box(7.3, 8.6, 6.7, 8.7, 9.8, 9.3, "c")]


def gas_grenade():
    s = Skin("gas_grenade", (156, 158, 150))
    x0, y0, x1, y1 = px("side")
    s.draw.rectangle([x0, y0 + 2, x1, y0 + 4], fill=shade(YELLOW, 1))
    s.draw.rectangle([x0, y0 + 5, x1, y0 + 6], fill=shade(GREEN, 1.1))
    for x in range(x0 + 2, x1 - 1, 5):
        s.draw.point((x, y0 + 3), fill=shade(BLACK, 1))
    s.fill("a", STEEL, 0.8)
    s.fill("b", GREEN)
    s.fill("c", BLACK)
    s.fill("d", (190, 160, 90))
    return s, [
        box(5.5, 2, 5.5, 10.5, 11.5, 10.5, up="a", side="side"), box(5.3, 1.4, 5.3, 10.7, 2.4, 10.7, "b"),
        box(5.3, 10.8, 5.3, 10.7, 11.8, 10.7, "b"), box(6.5, 11.8, 6.5, 9.5, 13.4, 9.5, "a"),
        box(9, 6, 7.5, 11.4, 13.6, 8.5, "c"), box(4.6, 12.2, 7.6, 6.6, 14, 8.4, "d")]


def gas_mask():
    rubber = (48, 52, 46)
    s = Skin("gas_mask", rubber)
    s.fill("a", rubber, 0.95)
    s.fill("b", (110, 170, 180), 1.0, grain=0.03)
    x0, y0, x1, y1 = px("b")
    s.draw.line([x0 + 1, y0 + 4, x0 + 4, y0 + 1], fill=shade((235, 250, 250), 1))
    s.fill("c", STEEL)
    s.fill("d", (96, 104, 64))
    s.fill("e", BLACK)
    for x in range(17, 31, 2):
        s.draw.line([x, 1, x, 6], fill=shade((96, 104, 64), 0.6))
    # The head fills 1.6 .. 14.4 of the model; the face looks to the north (-z).
    return s, [
        box(2, 1.4, 0.2, 14, 10, 1.6, "a"), box(1.8, 10, 0, 14.2, 11.4, 1.6, "a"),
        box(2.6, 5.8, -0.2, 7.4, 10.2, 0.2, "c"), box(8.6, 5.8, -0.2, 13.4, 10.2, 0.2, "c"),
        box(3.2, 6.4, -0.5, 6.8, 9.6, -0.2, "b"), box(9.2, 6.4, -0.5, 12.8, 9.6, -0.2, "b"),
        box(5.4, 2, -1.6, 10.6, 5.8, 0.2, "a"), box(5.8, 1, -3.8, 10.2, 5.2, -1.6, up="side", side="side", north="d"),
        box(6.8, 2, -4.4, 9.2, 4.2, -3.8, "e"),
        box(1.0, 6.8, 1.6, 1.6, 8.4, 14.8, "e"), box(14.4, 6.8, 1.6, 15.0, 8.4, 14.8, "e"),
        box(1.0, 6.8, 14.4, 15.0, 8.4, 15.0, "e"),
        box(7.2, 11.4, 0.8, 8.8, 15.0, 1.6, "e"), box(7.2, 14.4, 1.6, 8.8, 15.0, 15.0, "e"),
        box(7.2, 8.4, 14.4, 8.8, 14.4, 15.0, "e")]


# name -> (builder, size of the model in the hand and in a slot)
DEVICES = {
    "mine_ap": (mine_ap, 0.75), "mine_frag": (mine_frag, 0.7), "mine_contact": (mine_contact, 0.75),
    "mine_signal": (mine_signal, 0.75), "mine_gas": (mine_gas, 0.75), "c4_charge": (c4, 0.65),
    "detonator": (detonator, 0.65), "mine_detector": (mine_detector, 0.62), "defusal_kit": (defusal_kit, 0.65),
    "gas_grenade": (gas_grenade, 0.6),
}


def tr(rotation, translation, scale):
    return {"rotation": rotation, "translation": [round(t, 2) for t in translation], "scale": [round(scale, 3)] * 3}


def display(elements, scale):
    low = min(e["from"][1] for e in elements)
    high = max(e["to"][1] for e in elements)
    lift = 8 - (low + high) / 2
    slot = min(1.25, scale * 1.55)
    return {
        "firstperson_righthand": tr([0, -20, 10], [1, 2 + lift * scale, 1], scale),
        "firstperson_lefthand": tr([0, 20, -10], [1, 2 + lift * scale, 1], scale),
        "thirdperson_righthand": tr([0, 0, 0], [0, 2.5 + lift * scale * .8, 1], scale * .8),
        "thirdperson_lefthand": tr([0, 0, 0], [0, 2.5 + lift * scale * .8, 1], scale * .8),
        "gui": tr([28, 40, 0], [0, lift * slot * .85, 0], slot),
        "ground": tr([0, 0, 0], [0, 2 + lift * scale * .6, 0], scale * .6),
        "fixed": tr([0, 0, 0], [0, lift * scale, 0], scale),
    }


def overlay():
    """What the eyes see from inside the mask: two wide lenses that meet, rubber all around."""
    w, h = 384, 216
    img = Image.new("RGBA", (w, h))
    rnd = random.Random("overlay")
    for y in range(h):
        for x in range(w):
            u, v = (x + 0.5) / w, (y + 0.5) / h
            # below 1 is inside a lens
            d = min(math.hypot((u - cx) / 0.30, (v - 0.47) / 0.55) for cx in (0.31, 0.69))
            nose = math.hypot((u - 0.5) / 0.11, (v - 1.03) / 0.30)
            d = max(d, 2.0 - nose)
            if d >= 1.06:
                k = 1 + rnd.uniform(-0.12, 0.12)
                img.putpixel((x, y), (int(22 * k), int(25 * k), int(22 * k), 250))
            elif d >= 1.0:
                img.putpixel((x, y), (78, 84, 76, 245))
            elif d >= 0.82:
                img.putpixel((x, y), (20, 28, 22, int(215 * ((d - 0.82) / 0.18) ** 2) + 14))
            else:
                img.putpixel((x, y), (150, 200, 170, 12))
    return img


def build(assets, dump, save, flat):
    def write(name, skin, elements, shown, texture=None):
        texture = texture or name
        save(skin.img, "item", "device_%s.png" % texture)
        ref = "warfare:item/device_" + texture
        dump({"textures": {"t": ref, "particle": ref}, "elements": elements, "display": shown},
             assets, "models/item/%s.json" % name)
        dump({"model": {"type": "minecraft:model", "model": "warfare:item/" + name}}, assets, "items/%s.json" % name)

    for name, (builder, scale) in DEVICES.items():
        skin, elements = builder()
        write(name, skin, elements, display(elements, scale))
    skin, elements = c4(lit=True)
    write("c4_lit", skin, elements, display(elements, 0.65))
    skin, elements = gas_mask()
    write("gas_mask", skin, elements, {
        # on the head the model is used as it is built
        "firstperson_righthand": tr([0, 160, 0], [1, 2, 1], 0.45), "firstperson_lefthand": tr([0, 200, 0], [1, 2, 1], 0.45),
        "thirdperson_righthand": tr([0, 180, 0], [0, 2, 0], 0.4), "thirdperson_lefthand": tr([0, 180, 0], [0, 2, 0], 0.4),
        "gui": tr([12, 205, 0], [0.5, 0, 0], 0.95), "ground": tr([0, 0, 0], [0, 3, 0], 0.4),
        "fixed": tr([0, 0, 0], [0, 0, 0], 0.7)})
    save(overlay(), "misc", "gas_mask_overlay.png")
    dump({"textures": ["warfare:smoke_%d" % i for i in range(4)]}, assets, "particles/gas_cloud.json")
