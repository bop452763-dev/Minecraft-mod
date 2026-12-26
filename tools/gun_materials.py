"""Deterministic original material and engraving atlases, used only by guns."""
from pathlib import Path
import math
import random
from PIL import Image, ImageDraw, ImageFont

# External prototype dimensions; not gameplay ammunition definitions.
PROTOTYPES = {
    "glock17": (202, "9 X 19", "TRIGGER SAFETY"),
    "deagle": (273, ".50 AE", "S / F"),
    "uzi": (650, "9 X 19", "S / R / A"),
    "mp5": (680, "9 X 19", "0 / 1 / A"),
    "p90": (505, "5.7 X 28", "S / 1 / A"),
    "ak74": (943, "5.45 X 39", "SAFE / A / 1"),
    "m4a1": (838, "5.56 X 45", "SAFE / SEMI / AUTO"),
    "aug": (790, "5.56 X 45", "SAFE / FIRE"),
    "scar": (969, "7.62 X 51", "S / 1 / A"),
    "m249": (1041, "5.56 X 45", "S / F"),
    "m870": (1036, "12 GA", "SAFE / FIRE"),
    "aa12": (966, "12 GA", "S / A"),
    "svd": (1225, "7.62 X 54 R", "SAFE / FIRE"),
    "awp": (1120, "7.62 X 51", "SAFE / FIRE"),
    "m82": (1448, "12.7 X 99", "SAFE / FIRE"),
    "rpg7": (1340, "40 MM", "SAFE / FIRE"),
    "m32": (812, "40 X 46", "SAFE / FIRE"),
}


def generate(mats, assets, names):
    target = Path(assets) / "textures/item"
    target.mkdir(parents=True, exist_ok=True)
    image = Image.new("RGBA", (512, 512))
    rng = random.Random(130001)
    for index, (name, base) in enumerate(mats.items()):
        base = {"metal": (72, 75, 80), "black": (44, 46, 49),
                "steel": (140, 145, 151), "wood": (136, 88, 45)}.get(name, base)
        ox, oy = index % 4 * 128, index // 4 * 128
        for y in range(128):
            for x in range(128):
                noise = rng.uniform(-.035, .035)
                if name == "wood":
                    grain = math.sin(y * .39 + math.sin(x * .035) * 2.2)
                    noise += .14 * grain + .045 * math.sin(y * 1.9 + x * .015)
                elif name == "bakelite":
                    noise += .10 * math.sin(x * .11 + math.sin(y * .07) * 5)
                elif name in ("metal", "steel", "silver"):
                    noise += .025 * math.sin(y * 2.4)
                    if rng.random() < .002:
                        noise += .24
                elif name in ("black", "olive", "tan"):
                    # Fine polymer stippling, not a large repeating pixel border.
                    noise += .022 if (x + y * 3) % 5 == 0 else -.012
                k = 1 + noise
                image.putpixel((ox + x, oy + y), tuple(max(0, min(255, round(c * k))) for c in base) + (255,))
    image.save(target / "gun_materials.png")
    marks = Image.new("RGBA", (512, 512), (42, 44, 47, 255))
    draw = ImageDraw.Draw(marks)
    # Pillow's bundled original bitmap glyphs keep regeneration independent of host fonts.
    font = ImageFont.load_default(size=13)
    for index, name in enumerate(names):
        _, calibre, selector = PROTOTYPES[name]
        draw.text((5, index * 28 + 1), f"{calibre}   WF-{1300 + index:05d}", font=font, fill=(162, 166, 166))
        draw.text((5, index * 28 + 14), selector, font=font, fill=(133, 137, 138))
    marks.save(target / "gun_markings.png")
