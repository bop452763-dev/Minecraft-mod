"""Icons of materials, parts and attachments, the melee weapon models and every recipe."""
from PIL import Image, ImageDraw

import gen_attach
import gen_guns
from gen_guns import box, rot

# ------------------------------------------------------------------ icons


def outline(img):
    """A dark rim so that small shapes read against any slot."""
    w, h = img.size
    out = img.copy()
    for x in range(w):
        for y in range(h):
            if img.getpixel((x, y))[3]:
                continue
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, ny = x + dx, y + dy
                if 0 <= nx < w and 0 <= ny < h and img.getpixel((nx, ny))[3]:
                    out.putpixel((x, y), (18, 18, 20, 255))
                    break
    return out


def silhouette(elements, colors, size=16, tilt=False):
    """The side view of some geometry, scaled to fill an icon; the muzzle points left."""
    z0 = min(e["f"][2] for e in elements)
    z1 = max(e["t"][2] for e in elements)
    y0 = min(e["f"][1] for e in elements)
    y1 = max(e["t"][1] for e in elements)
    big = size * 8
    k = (big - 16) / max(z1 - z0, y1 - y0, .1)
    ox = (big - (z1 - z0) * k) / 2
    oy = (big - (y1 - y0) * k) / 2
    img = Image.new("RGBA", (big, big))
    d = ImageDraw.Draw(img)
    # the pieces nearest to the viewer (smallest x) are painted last
    for e in sorted(elements, key=lambda e: -e["f"][0]):
        c = colors[e["m"]]
        light = tuple(min(255, int(v * 1.45) + 12) for v in c)
        x = ox + (e["f"][2] - z0) * k
        y = big - oy - (e["t"][1] - y0) * k
        xx = max(x + 8, ox + (e["t"][2] - z0) * k)
        yy = max(y + 8, big - oy - (e["f"][1] - y0) * k)
        d.rectangle([x, y, xx - 1, yy - 1], fill=c + (255,))
        d.rectangle([x, y, xx - 1, min(yy - 1, y + 7)], fill=light + (255,))
    if tilt:
        img = img.rotate(30, resample=Image.NEAREST)
    return outline(img.resize((size, size), Image.NEAREST))


def part_shapes():
    """Each gun part as a little piece of geometry, drawn from the side."""
    b = lambda y0, y1, z0, z1, m: box(2, y0, y1, z0, z1, m)
    return {
        "pistol_receiver": [b(6, 9, 2, 12, "metal"), b(2, 6, 8, 12, "metal"), b(4, 6, 6, 8, "steel")],
        "rifle_receiver": [b(6, 10, 0, 16, "metal"), b(3, 6, 9, 13, "metal"), b(4, 6, 3, 7, "black"), b(8, 9, 2, 8, "steel")],
        "heavy_receiver": [b(5, 11, 0, 16, "black"), b(2, 5, 8, 13, "black"), b(11, 12, 3, 13, "metal"), b(7, 9, 4, 6, "brass")],
        "pistol_barrel": [b(7, 9.6, 2, 13, "steel"), b(6.4, 10.2, 11, 14, "metal")],
        "rifle_barrel": [b(7, 9, 0, 16, "steel"), b(6.4, 9.6, 12, 16, "metal"), b(6.6, 9.4, 0, 2, "black")],
        "shotgun_barrel": [b(5.5, 7.5, 0, 16, "metal"), b(8.5, 11, 0, 16, "metal"), b(5.5, 11, 13, 16, "black")],
        "sniper_barrel": [b(7, 9.2, 0, 16, "metal"), b(6, 10.2, 0, 3, "black"), b(6.4, 9.8, 8, 9, "steel"), b(6.4, 9.8, 11, 12, "steel"),
                          b(6, 10.2, 14, 16, "black")],
        "launcher_tube": [b(5, 11, 0, 16, "olive"), b(4, 12, 0, 2, "black"), b(4.5, 11.5, 13, 16, "black"), b(2, 5, 7, 9, "wood")],
        "pistol_slide": [b(6, 10, 1, 15, "metal"), b(10, 11, 2, 3, "steel"), b(10, 11, 13, 14.5, "steel"),
                         b(7, 9, 11, 12, "black"), b(7, 9, 13, 14, "black")],
        "rifle_bolt": [b(7, 9.5, 2, 14, "silver"), b(3, 7, 9, 11, "silver"), b(2, 4, 8, 12, "metal"), b(6.5, 10, 2, 4, "steel")],
        "heavy_bolt": [b(6, 10.5, 1, 15, "steel"), b(2, 6, 8, 11, "steel"), b(1, 3.5, 7, 12, "black"), b(5.5, 11, 1, 4, "silver")],
        "trigger_group": [b(9, 12, 2, 14, "metal"), b(3, 4, 4, 12, "steel"), b(4, 9, 3, 4.5, "steel"), b(4, 9, 11.5, 13, "steel"),
                          b(5, 9, 7, 8.5, "brass")],
        "polymer_grip": [box(2, 8, 14, 5, 10, "black"), box(2, 4, 8, 6, 11, "black"), box(2, 1, 4, 7, 12, "black")],
        "polymer_furniture": [b(6, 10, 0, 7, "black"), b(5, 11, 10, 16, "black"), b(7, 9, 7, 10, "metal"), b(3, 5, 12, 16, "black")],
        "wood_furniture": [b(6, 9.5, 0, 7, "wood"), b(5, 9, 9, 16, "wood"), b(3, 5, 12, 16, "wood"), b(7, 9, 7, 9, "metal")],
        "pistol_magazine": [b(4, 12, 6, 10, "metal"), b(3, 4, 5.5, 10.5, "black"), b(12, 13, 6.5, 9, "brass")],
        "rifle_magazine": [b(9, 13, 5, 10, "black"), b(6, 9, 6, 11, "black"), b(3, 6, 7.5, 12.5, "black"), b(13, 14, 6, 9, "brass")],
        "box_magazine": [b(2, 11, 2, 14, "olive"), b(11, 12, 3, 13, "brass"), b(12, 13, 5, 11, "brass"), b(6, 8, 4, 12, "black")],
        "shell_tube": [b(7, 10, 0, 14, "metal"), b(6.6, 10.4, 14, 16, "steel"), b(7.4, 9.6, 0, 1.5, "red")],
        "revolver_cylinder": [b(3, 13, 4, 12, "metal"), b(4, 12, 3, 4, "metal"), b(4, 12, 12, 13, "metal"), b(5, 7, 6, 10, "black"),
                              b(9, 11, 6, 10, "black"), b(7.4, 8.6, 1, 3, "steel")],
    }


def material_icons():
    """name -> 16x16 image."""
    out = {}

    def canvas():
        img = Image.new("RGBA", (16, 16))
        return img, ImageDraw.Draw(img)

    def ingot(base):
        img, d = canvas()
        light = tuple(min(255, int(v * 1.35)) for v in base)
        dark = tuple(int(v * .65) for v in base)
        d.polygon([(2, 9), (6, 5), (13, 5), (10, 9)], fill=light)
        d.polygon([(2, 9), (10, 9), (10, 12), (2, 12)], fill=base)
        d.polygon([(10, 9), (13, 5), (13, 8), (10, 12)], fill=dark)
        return outline(img)

    out["steel_ingot"] = ingot((112, 124, 140))
    out["brass_ingot"] = ingot((204, 164, 60))
    img, d = canvas()
    for x, y in ((3, 8), (8, 9), (6, 4), (10, 5)):
        d.ellipse([x, y, x + 3, y + 3], fill=(58, 60, 66))
        d.point((x + 1, y + 1), fill=(140, 144, 152))
    out["polymer"] = outline(img)
    img, d = canvas()
    d.polygon([(2, 6), (10, 3), (14, 9), (6, 13)], fill=(196, 112, 70))
    d.line([(3, 6), (9, 4)], fill=(234, 160, 110))
    for p in ((4, 7), (9, 5), (12, 9), (6, 11)):
        d.point(p, fill=(110, 58, 36))
    out["copper_plate"] = outline(img)
    img, d = canvas()
    for i in range(5):
        d.ellipse([2 + i * 2, 5, 6 + i * 2, 11], outline=(222, 128, 76))
    d.line([(1, 12), (3, 10)], fill=(222, 128, 76))
    out["copper_wire"] = outline(img)
    img, d = canvas()
    for i in range(5):
        d.line([(4, 3 + i * 2), (11, 4 + i * 2)], fill=(190, 196, 204))
        if i < 4:
            d.line([(11, 4 + i * 2), (4, 5 + i * 2)], fill=(112, 116, 124))
    out["spring"] = outline(img)
    img, d = canvas()
    d.ellipse([2, 2, 13, 13], fill=(150, 156, 166))
    d.ellipse([4, 4, 11, 11], fill=(110, 178, 210))
    d.line([(5, 7), (7, 5)], fill=(236, 250, 255))
    d.point((9, 9), fill=(70, 130, 170))
    out["lens"] = outline(img)
    img, d = canvas()
    d.rectangle([2, 3, 13, 12], fill=(40, 110, 66))
    for line in ([(3, 5), (7, 5), (7, 9), (12, 9)], [(3, 10), (5, 10), (5, 7)], [(9, 4), (9, 7), (12, 7)]):
        d.line(line, fill=(206, 150, 70))
    d.rectangle([8, 8, 10, 10], fill=(24, 26, 28))
    out["circuit_board"] = outline(img)

    def casings(w, h):
        img, d = canvas()
        for i, x in enumerate((8 - w - w // 2 - 2, 8 - w // 2, 8 + w - w // 2 + 2)):
            top = 14 - h + (i % 2)
            d.rectangle([x, top, x + w - 1, 13], fill=(196, 158, 62))
            d.line([(x, top), (x + w - 1, top)], fill=(70, 52, 20))
            d.line([(x, 12), (x + w - 1, 12)], fill=(120, 92, 34))
            d.line([(x, top + 1), (x, 11)], fill=(240, 208, 112))
        return outline(img)

    out["pistol_casings"] = casings(3, 6)
    out["rifle_casings"] = casings(3, 10)
    out["heavy_casings"] = casings(4, 12)
    img, d = canvas()
    for x in (2, 9):
        d.rectangle([x, 4, x + 4, 10], fill=(190, 45, 40))
        d.line([(x, 4), (x + 4, 4)], fill=(90, 20, 18))
        d.line([(x + 1, 5), (x + 1, 9)], fill=(236, 110, 96))
        d.rectangle([x, 11, x + 4, 13], fill=(196, 158, 62))
    out["shell_hulls"] = outline(img)
    return out


def sight_icons():
    """Open sights are nearly invisible from the side, so these are drawn as seen through."""
    def frame(box_, body, rounded, base):
        img = Image.new("RGBA", (16, 16))
        d = ImageDraw.Draw(img)
        x0, y0, x1, y1 = box_
        if rounded:
            d.ellipse([x0, y0, x1, y1 + 2], fill=body)
            d.ellipse([x0 + 2, y0 + 2, x1 - 2, y1], fill=(150, 200, 236, 110))
        else:
            d.rectangle([x0, y0, x1, y1], fill=body)
            d.rectangle([x0 + 2, y0 + 2, x1 - 2, y1 - 1], fill=(150, 200, 236, 110))
        d.rectangle([base[0], y1, base[1], 14], fill=body)
        d.line([(base[0], 12), (base[1], 12)], fill=tuple(min(255, v + 60) for v in body))
        cx, cy = (x0 + x1) // 2, (y0 + y1) // 2 + 1
        d.rectangle([cx, cy, cx + 1, cy + 1], fill=(255, 40, 30))
        return outline(img)

    return {"red_dot": frame((3, 2, 12, 10), (44, 46, 52), True, (5, 10)),
            "reflex_sight": frame((3, 3, 12, 11), (168, 144, 100), False, (4, 11)),
            "holo_sight": frame((1, 2, 14, 11), (40, 42, 46), False, (2, 13))}


def manual_icon():
    img = Image.new("RGBA", (16, 16))
    d = ImageDraw.Draw(img)
    d.rectangle([3, 1, 13, 14], fill=(86, 98, 56))
    d.rectangle([3, 1, 4, 14], fill=(56, 64, 36))
    d.line([(5, 14), (13, 14)], fill=(226, 220, 200))
    # a gear and a cartridge on the cover
    d.ellipse([6, 4, 11, 9], fill=(214, 186, 96))
    for p in ((8, 3), (8, 10), (5, 6), (12, 6)):
        d.point(p, fill=(214, 186, 96))
    d.ellipse([8, 6, 9, 7], fill=(86, 98, 56))
    d.rectangle([7, 11, 10, 12], fill=(196, 158, 62))
    return outline(img)


# caliber icon colours: tip, and the band that marks the kind on the case
KIND_LOOK = {"hollow": ((214, 214, 220), (70, 140, 230)), "piercing": ((46, 48, 54), (40, 40, 44)),
             "incendiary": ((236, 90, 30), (236, 90, 30)), "tracer": ((70, 220, 90), (70, 220, 90)),
             "subsonic": ((130, 140, 156), (245, 245, 245)), "slug": ((150, 150, 160), (90, 60, 160))}
SUFFIX = {"hollow": "_hp", "piercing": "_ap", "incendiary": "_inc", "tracer": "_tr", "subsonic": "_sub", "slug": "_slug"}
CALIBRE_KINDS = {
    "ammo_9mm": ("hollow", "piercing", "incendiary", "tracer", "subsonic"),
    "ammo_556": ("hollow", "piercing", "incendiary", "tracer", "subsonic"),
    "ammo_762x39": ("hollow", "piercing", "incendiary", "tracer", "subsonic"),
    "ammo_762x51": ("hollow", "piercing", "incendiary", "tracer", "subsonic"),
    "ammo_50ae": ("hollow", "piercing", "incendiary", "tracer"),
    "ammo_338": ("hollow", "piercing", "incendiary", "tracer"),
    "ammo_50bmg": ("hollow", "piercing", "incendiary", "tracer"),
    "ammo_12g": ("slug", "incendiary", "piercing"),
}

# ------------------------------------------------------------------ melee


def melee_shapes():
    """Held upright: the grip near the bottom, the working end at the top."""
    def shaft(w, y0, y1, m, d=None):
        d = w if d is None else d
        return {"f": [8 - d / 2, y0, 8 - w / 2], "t": [8 + d / 2, y1, 8 + w / 2], "m": m, "g": "body"}

    def flat(x0, x1, y0, y1, m, thick=0.6):
        return {"f": [x0, y0, 8 - thick / 2], "t": [x1, y1, 8 + thick / 2], "m": m, "g": "body"}

    return {
        "combat_knife": [shaft(1.3, 2, 6.6, "black", 1.6), shaft(1.5, 1.2, 2, "steel", 1.8), flat(6.2, 10.4, 6.6, 7.4, "metal", 1.2),
                         flat(7.1, 9.0, 7.4, 13.4, "silver"), flat(7.1, 8.3, 13.4, 14.6, "silver"), flat(7.1, 7.7, 14.6, 15.6, "silver"),
                         flat(7.0, 7.3, 7.4, 13.4, "steel", 0.75)],
        "machete": [shaft(1.3, 0, 5.4, "wood", 1.7), shaft(1.5, -.6, 0, "metal", 1.9), flat(6.6, 9.4, 5.4, 6.2, "metal", 1.0),
                    flat(7.0, 9.2, 6.2, 12, "steel"), flat(6.8, 9.8, 12, 19, "steel"), flat(7.2, 9.8, 19, 20.4, "steel"),
                    flat(8.0, 9.6, 20.4, 21.4, "steel"), flat(6.7, 7.0, 12, 19, "silver", 0.45)],
        "sledgehammer": [shaft(1.4, -2, 16, "wood"), shaft(1.7, -2, 4, "black"), shaft(1.8, 14.6, 16, "metal"),
                         {"f": [3.5, 16, 5.8], "t": [12.5, 21, 10.2], "m": "metal", "g": "body"},
                         {"f": [2.7, 16.3, 6.1], "t": [3.5, 20.7, 9.9], "m": "steel", "g": "body"},
                         {"f": [12.5, 16.3, 6.1], "t": [13.3, 20.7, 9.9], "m": "steel", "g": "body"}],
        "iron_bat": [shaft(1.9, -1, -.1, "metal"), shaft(1.3, -.1, 6, "black"), shaft(1.5, 6, 9, "steel"), shaft(2.1, 9, 13, "steel"),
                     shaft(2.7, 13, 20, "steel"), shaft(2.3, 20, 20.8, "silver")],
        "wooden_bat": [shaft(2.0, -1, 0, "wood"), shaft(1.3, 0, 5.6, "cloth"), shaft(1.5, 5.6, 9, "wood"), shaft(2.0, 9, 12.5, "wood"),
                       shaft(2.6, 12.5, 19, "wood"), shaft(2.2, 19, 20, "wood")],
    }


# ------------------------------------------------------------------ recipes

ITEMS = {"iron": "minecraft:iron_ingot", "nugget": "minecraft:iron_nugget", "coals": "#minecraft:coals",
         "clay": "minecraft:clay_ball", "copper": "minecraft:copper_ingot", "goldn": "minecraft:gold_nugget",
         "gold": "minecraft:gold_ingot", "glass": "minecraft:glass", "redstone": "minecraft:redstone",
         "gunpowder": "minecraft:gunpowder", "paper": "minecraft:paper", "planks": "#minecraft:planks",
         "leather": "minecraft:leather", "stick": "minecraft:stick", "book": "minecraft:book", "flint": "minecraft:flint",
         "diamond": "minecraft:diamond", "green": "minecraft:green_dye", "lapis": "minecraft:lapis_lazuli",
         "bone_meal": "minecraft:bone_meal", "sulfur_block": "minecraft:sulfur"}


def ref(name):
    """A short ingredient name: a vanilla item from ITEMS or an item of the mod."""
    return ITEMS.get(name, "warfare:" + name)


def shaped(rows, **keys):
    return {"rows": rows, "keys": {k: ref(v) for k, v in keys.items()}}


def shapeless(*names):
    """Names may carry a count: "steel_ingot*3"."""
    out = []
    for name in names:
        name, _, n = name.partition("*")
        out += [ref(name)] * int(n or 1)
    assert len(out) <= 9, out
    return {"items": out}


SHAPES = dict(s="steel_ingot", p="polymer", b="brass_ingot", c="copper_plate", r="spring", a="aluminium_ingot",
              d="alloy_steel_ingot", T="titanium_ingot", W="tungsten_ingot")


def parts(rows, **extra):
    keys = dict(SHAPES, **extra)
    used = {ch for row in rows for ch in row if ch != " "}
    return shaped(rows, **{ch: keys[ch] for ch in used})


# Assembly uses existing parts; optics are complete assemblies, not bare lenses.
# Eight consumed slots at most: the ninth holds the reusable blueprint.
GUN_PARTS = {
    "glock17": ("pistol_receiver", "pistol_barrel", "pistol_slide", "trigger_group", "polymer_grip", "pistol_magazine"),
    "deagle": ("pistol_receiver", "pistol_barrel", "pistol_slide", "trigger_group", "polymer_grip", "pistol_magazine", "steel_ingot*2"),
    "uzi": ("pistol_receiver", "pistol_barrel", "rifle_bolt", "trigger_group", "polymer_grip", "rifle_magazine"),
    "mp5": ("rifle_receiver", "pistol_barrel", "rifle_bolt", "trigger_group", "polymer_furniture", "rifle_magazine"),
    "p90": ("rifle_receiver", "pistol_barrel", "rifle_bolt", "trigger_group", "polymer_furniture", "rifle_magazine", "red_dot", "spring"),
    "ak74": ("rifle_receiver", "rifle_barrel", "rifle_bolt", "trigger_group", "wood_furniture", "rifle_magazine"),
    "m4a1": ("rifle_receiver", "rifle_barrel", "rifle_bolt", "trigger_group", "polymer_furniture", "polymer_grip", "rifle_magazine"),
    "aug": ("rifle_receiver", "rifle_barrel", "rifle_bolt", "trigger_group", "polymer_furniture", "rifle_magazine", "acog_scope"),
    "scar": ("heavy_receiver", "rifle_barrel", "heavy_bolt", "trigger_group", "polymer_furniture", "rifle_magazine"),
    "m249": ("heavy_receiver", "rifle_barrel*2", "heavy_bolt", "trigger_group", "polymer_furniture", "box_magazine"),
    "m870": ("rifle_receiver", "shotgun_barrel", "rifle_bolt", "trigger_group", "wood_furniture", "shell_tube"),
    "aa12": ("heavy_receiver", "shotgun_barrel", "heavy_bolt", "trigger_group", "polymer_furniture", "box_magazine"),
    "svd": ("rifle_receiver", "sniper_barrel", "rifle_bolt", "trigger_group", "wood_furniture", "rifle_magazine", "acog_scope"),
    "awp": ("heavy_receiver", "sniper_barrel", "heavy_bolt", "trigger_group", "polymer_furniture", "rifle_magazine", "sniper_scope", "diamond"),
    "m82": ("heavy_receiver", "sniper_barrel", "heavy_bolt", "trigger_group", "heavy_stock", "box_magazine", "sniper_scope", "diamond"),
    "rpg7": ("launcher_tube*2", "trigger_group", "wood_furniture", "polymer_grip", "lens"),
    "m32": ("heavy_receiver", "launcher_tube*2", "trigger_group", "polymer_furniture", "revolver_cylinder", "lens"),
}

ATTACHMENT_PARTS = {
    "pistol_suppressor": ("steel_ingot", "aluminium_ingot", "polymer"),
    "rifle_suppressor": ("alloy_steel_ingot*2", "aluminium_ingot", "polymer"),
    "heavy_suppressor": ("alloy_steel_ingot*3", "titanium_ingot*2", "polymer"),
    "shotgun_suppressor": ("alloy_steel_ingot*2", "aluminium_ingot", "copper_plate"),
    "compensator": ("alloy_steel_ingot", "copper_plate"), "muzzle_brake": ("alloy_steel_ingot*2", "copper_plate"),
    "flash_hider": ("steel_ingot", "nickel_ingot"), "barrel_extension": ("rifle_barrel", "alloy_steel_ingot"),
    "choke": ("steel_ingot", "spring"),
    "red_dot": ("lens", "circuit_board", "polymer"), "reflex_sight": ("lens", "circuit_board", "aluminium_ingot"),
    "holo_sight": ("lens*2", "circuit_board", "aluminium_ingot"),
    "acog_scope": ("lens*2", "steel_ingot", "aluminium_ingot"),
    "sniper_scope": ("lens*3", "steel_ingot*2", "aluminium_ingot", "titanium_ingot"),
    "light_stock": ("polymer*2", "aluminium_ingot"), "heavy_stock": ("polymer_furniture", "alloy_steel_ingot*2"),
    "sniper_stock": ("wood_furniture", "spring", "aluminium_ingot"),
    "pistol_stock": ("aluminium_ingot", "spring", "copper_wire"),
    "red_laser": ("circuit_board", "lens", "redstone", "aluminium_ingot"),
    "green_laser": ("circuit_board*2", "lens*2", "redstone", "green", "aluminium_ingot"),
    "blue_laser": ("circuit_board", "lens", "polymer", "lapis", "aluminium_ingot"),
    "vertical_grip": ("polymer*2",), "angled_grip": ("polymer", "aluminium_ingot"), "bipod": ("aluminium_ingot*2", "spring"),
    "extended_magazine": ("rifle_magazine", "spring", "polymer"), "drum_magazine": ("box_magazine", "spring*2", "steel_ingot"),
    "quick_magazine": ("pistol_magazine", "spring", "copper_wire"),
}

# calibre -> (casing, gunpowder, tip, rounds)
CARTRIDGES = {
    "ammo_9mm": ("pistol_casings", 1, "lead_core", 24), "ammo_50ae": ("pistol_casings", 2, "lead_core", 16),
    "ammo_556": ("rifle_casings", 1, "lead_core", 24), "ammo_762x39": ("rifle_casings", 1, "lead_core*2", 24),
    "ammo_762x51": ("rifle_casings", 2, "lead_core", 16), "ammo_338": ("heavy_casings", 2, "lead_core", 10),
    "ammo_50bmg": ("heavy_casings", 3, "lead_core*2", 10), "ammo_12g": ("shell_hulls", 1, "lead_core", 12),
}
MODIFIER = {"hollow": "copper_plate", "piercing": "tungsten_core", "incendiary": "raw_sulfur", "tracer": "redstone",
            "subsonic": "polymer", "slug": "lead_ingot"}


def all_recipes():
    """result -> (blueprint or None, count, recipe)"""
    out = {}

    def add(result, count, recipe, blueprint=None):
        assert result not in out, result
        if blueprint:
            bp = "warfare:blueprint_" + blueprint
            if "items" in recipe:
                recipe = {"items": [bp] + recipe["items"]}
                assert len(recipe["items"]) <= 9, result
            else:
                recipe = {"rows": recipe["rows"], "keys": dict(recipe["keys"], B=bp)}
        out[result] = (blueprint, count, recipe)

    # materials
    add("steel_ingot", 2, shapeless("iron*2", "coals"))
    add("alloy_steel_ingot", 2, shapeless("steel_ingot*2", "nickel_ingot"))
    add("solder", 4, shapeless("tin_ingot", "lead_ingot"))
    add("lead_core", 8, shapeless("lead_ingot"))
    add("tungsten_core", 6, shapeless("tungsten_ingot"))
    add("armor_plate", 2, parts(["dd", "dd"]))
    add("titanium_plate", 1, parts(["TT", "aa"]))
    # the game's own sulfur blocks give the same powder as the ore
    add("raw_sulfur", 2, shapeless("sulfur_block"))
    add("polymer", 4, shapeless("coals*2", "clay*2"))
    add("brass_ingot", 3, shapeless("copper*2", "zinc_ingot"))
    add("copper_plate", 4, shaped(["CC"], C="copper"))
    add("copper_wire", 6, shaped(["C", "C"], C="copper"))
    add("spring", 6, shapeless("copper_wire*2", "tin_ingot"))
    add("lens", 2, shapeless("glass*2", "lead_ingot"))
    add("circuit_board", 1, shapeless("copper_wire*2", "redstone", "copper_plate", "solder"))
    add("pistol_casings", 2, parts(["b b"]))
    add("rifle_casings", 2, parts(["b", "b"]))
    add("heavy_casings", 2, parts(["b b", "b b"]))
    add("shell_hulls", 2, shapeless("paper", "brass_ingot"))

    # gun parts
    add("pistol_receiver", 1, parts(["ss", "p "]))
    add("rifle_receiver", 1, parts(["sas", "ps "]))
    add("heavy_receiver", 1, parts(["ddd", "dTd", " p "]))
    add("pistol_barrel", 1, parts(["ss"]))
    add("rifle_barrel", 1, parts(["ddd"]))
    add("shotgun_barrel", 1, parts(["ddd", "sss"]))
    add("sniper_barrel", 1, parts(["ddd", " W "]))
    add("launcher_tube", 1, parts(["ddd", "a a", "ddd"]))
    add("pistol_slide", 1, parts(["sr"]))
    add("rifle_bolt", 1, parts(["drd"]))
    add("heavy_bolt", 1, parts(["dTd", "r r"]))
    add("trigger_group", 1, parts(["rs", "s "]))
    add("polymer_grip", 1, parts(["pp", "p "]))
    add("polymer_furniture", 1, parts(["ppp", "a a"]))
    add("wood_furniture", 1, parts(["PPP", "P s"], P="planks"))
    add("pistol_magazine", 1, parts(["c", "r"]))
    add("rifle_magazine", 1, parts(["a", "a", "r"]))
    add("box_magazine", 1, parts(["aaa", "ara", "sss"]))
    add("shell_tube", 1, parts(["aaa", "  r"]))
    add("revolver_cylinder", 1, parts(["dsd", "srs", "dsd"]))

    for gun, needed in GUN_PARTS.items():
        add(gun, 1, shapeless(*needed), gun)
    for name, needed in ATTACHMENT_PARTS.items():
        add(name, 1, shapeless(*needed), gen_attach.ATTACHMENTS[name][1])
    assert set(ATTACHMENT_PARTS) == set(gen_attach.ATTACHMENTS)

    for ammo, (casing, powder, tip, count) in CARTRIDGES.items():
        add(ammo, count, shapeless(casing, "gunpowder*%d" % powder, tip))
        for kind in CALIBRE_KINDS[ammo]:
            add(ammo + SUFFIX[kind], count * 2 // 3, shapeless(casing, "gunpowder*%d" % powder, tip, MODIFIER[kind]),
                "special_ammo")

    add("combat_knife", 1, shapeless("alloy_steel_ingot", "polymer_grip"))
    add("machete", 1, shapeless("steel_ingot*2", "polymer", "leather"))
    add("sledgehammer", 1, parts(["ddd", " t ", " t "], t="stick"))
    add("iron_bat", 1, parts(["s", "s", "L"], L="leather"))
    add("wooden_bat", 1, shapeless("planks", "stick", "copper_wire"))
    add("gunsmith_manual", 1, shapeless("book", "copper"))
    return out
