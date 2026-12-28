"""New ores and what is made of them: textures, block models, loot, tags, world generation, furnaces and names.

The ore list here and the one in registry/ModBlocks.java have to agree (tools/test_ores.py checks).
Copper is the game's own ore: the mod uses it as it is instead of adding a second one.
"""
import math
import os
import random
import shutil

from PIL import Image, ImageDraw

from gen_craft import outline

# ------------------------------------------------------------------ what there is

# ore -> colour, shape of the grains, dug-up item, tool it needs, names and where to look
ORES = {
    "tin": {"colour": (205, 224, 226), "shape": "nuggets", "drop": "raw_tin", "tool": "stone",
            "en": ("Tin Ore", "Raw Tin"), "ru": ("Оловянная руда", "Необработанное олово"),
            "where": ("Common. Y 0 to 96, stone pickaxe", "Частая. Высота от 0 до 96, нужна каменная кирка")},
    "zinc": {"colour": (164, 196, 140), "shape": "crystals", "drop": "raw_zinc", "tool": "stone",
             "en": ("Zinc Ore", "Raw Zinc"), "ru": ("Цинковая руда", "Необработанный цинк"),
             "where": ("Common. Y -16 to 72, stone pickaxe", "Частая. Высота от -16 до 72, нужна каменная кирка")},
    "lead": {"colour": (104, 98, 170), "shape": "cubes", "drop": "raw_lead", "tool": "stone",
             "en": ("Lead Ore", "Raw Lead"), "ru": ("Свинцовая руда", "Необработанный свинец"),
             "where": ("Y -48 to 40, plenty in dripstone caves", "Высота от -48 до 40, много в карстовых пещерах")},
    "nickel": {"colour": (214, 190, 112), "shape": "specks", "drop": "raw_nickel", "tool": "iron",
               "en": ("Nickel Ore", "Raw Nickel"), "ru": ("Никелевая руда", "Необработанный никель"),
               "where": ("Uncommon. Y -56 to 24, iron pickaxe", "Нечастая. Высота от -56 до 24, нужна железная кирка")},
    "bauxite": {"colour": (196, 92, 56), "shape": "pebbles", "drop": "bauxite", "tool": "stone",
                "en": ("Bauxite Ore", "Bauxite"), "ru": ("Бокситовая руда", "Боксит"),
                "where": ("Y 32 to 128, rich under jungles, savannas and badlands",
                          "Высота от 32 до 128, богата под джунглями, саваннами и пустошами")},
    "sulfur": {"colour": (246, 224, 44), "shape": "needles", "drop": "raw_sulfur", "tool": "stone",
               "en": ("Sulfur Ore", "Native Sulfur"), "ru": ("Серная руда", "Самородная сера"),
               "where": ("Deep, Y -64 to 8, and in sulfur caves", "Глубоко, высота от -64 до 8, и в серных пещерах")},
    "titanium": {"colour": (232, 240, 255), "shape": "shards", "drop": "raw_titanium", "tool": "iron",
                 "en": ("Titanium Ore", "Raw Titanium"), "ru": ("Титановая руда", "Необработанный титан"),
                 "where": ("Rare. Y -64 to -8, iron pickaxe", "Редкая. Высота от -64 до -8, нужна железная кирка")},
    "tungsten": {"colour": (48, 176, 158), "shape": "prisms", "drop": "raw_tungsten", "tool": "diamond",
                 "en": ("Tungsten Ore", "Raw Tungsten"), "ru": ("Вольфрамовая руда", "Необработанный вольфрам"),
                 "where": ("Very rare. Y -64 to -32, more in the deep dark, diamond pickaxe",
                           "Очень редкая. Высота от -64 до -32, чаще в тёмных глубинах, нужна алмазная кирка")},
}

# smelted or crafted in between: names and how to get each one
MATERIALS = {
    "tin_ingot": ("Tin Ingot", "Оловянный слиток", "Smelt raw tin", "Переплавь олово в печи"),
    "zinc_ingot": ("Zinc Ingot", "Цинковый слиток", "Smelt raw zinc", "Переплавь цинк в печи"),
    "lead_ingot": ("Lead Ingot", "Свинцовый слиток", "Smelt raw lead", "Переплавь свинец в печи"),
    "nickel_ingot": ("Nickel Ingot", "Никелевый слиток", "Smelt raw nickel", "Переплавь никель в печи"),
    "alumina": ("Alumina", "Глинозём", "Smelt bauxite", "Обожги боксит в печи"),
    "aluminium_ingot": ("Aluminium Ingot", "Алюминиевый слиток", "Alumina, blast furnace only",
                        "Глинозём, только в плавильной печи"),
    "titanium_ingot": ("Titanium Ingot", "Титановый слиток", "Raw titanium, blast furnace only",
                       "Титан, только в плавильной печи"),
    "tungsten_ingot": ("Tungsten Ingot", "Вольфрамовый слиток", "Raw tungsten, blast furnace only",
                       "Вольфрам, только в плавильной печи"),
    "solder": ("Solder", "Припой", "Tin and lead on a workbench", "Олово и свинец на верстаке"),
    "alloy_steel_ingot": ("Alloy Steel Ingot", "Слиток легированной стали", "Two steel ingots and nickel",
                          "Два стальных слитка и никель"),
    "lead_core": ("Lead Bullet Cores", "Свинцовые сердечники", "From a lead ingot", "Из свинцового слитка"),
    "tungsten_core": ("Tungsten Cores", "Вольфрамовые сердечники", "From a tungsten ingot", "Из вольфрамового слитка"),
    "armor_plate": ("Armour Plate", "Бронепластина", "Alloy steel on a workbench", "Легированная сталь на верстаке"),
    "titanium_plate": ("Titanium Armour Plate", "Титановая бронеплита", "Titanium and aluminium on a workbench",
                       "Титан и алюминий на верстаке"),
}

# metals with ingots of their own, for the tags other mods look at
METALS = ("tin", "zinc", "lead", "nickel", "aluminium", "titanium", "tungsten")

# furnace work: result -> (inputs, ticks in a plain furnace or None for blast furnace only, ticks in a blast furnace, xp)
def furnace_work():
    def ore(name):
        return ["warfare:%s_ore" % name, "warfare:deepslate_%s_ore" % name]

    out = []
    for metal in ("tin", "zinc", "lead", "nickel"):
        out.append((metal + "_ingot", "raw", ["warfare:raw_" + metal], 200, 100, .7))
        out.append((metal + "_ingot", "ore", ore(metal), 200, 100, .7))
    out.append(("alumina", "bauxite", ["warfare:bauxite"], 200, 100, .3))
    out.append(("alumina", "ore", ore("bauxite"), 200, 100, .3))
    out.append(("aluminium_ingot", "alumina", ["warfare:alumina"], None, 200, .7))
    out.append(("titanium_ingot", "raw", ["warfare:raw_titanium"], None, 300, 1.0))
    out.append(("titanium_ingot", "ore", ore("titanium"), None, 300, 1.0))
    out.append(("tungsten_ingot", "raw", ["warfare:raw_tungsten"], None, 400, 1.4))
    out.append(("tungsten_ingot", "ore", ore("tungsten"), None, 400, 1.4))
    out.append(("raw_sulfur", "ore", ore("sulfur"), 200, 100, .2))
    return out


TROPICS = ("jungle", "sparse_jungle", "bamboo_jungle", "savanna", "savanna_plateau", "windswept_savanna", "badlands",
           "eroded_badlands", "wooded_badlands")

# placed feature -> (ore, blocks in a vein, veins in a chunk, spread, lowest, highest, biomes or None for everywhere)
GENERATION = {
    "ore_tin": ("tin", 9, 12, "trapezoid", 0, 96, None),
    "ore_zinc": ("zinc", 8, 9, "trapezoid", -16, 72, None),
    "ore_lead": ("lead", 8, 8, "trapezoid", -48, 40, None),
    "ore_lead_dripstone": ("lead", 9, 10, "uniform", -48, 64, ("dripstone_caves",)),
    "ore_nickel": ("nickel", 6, 6, "trapezoid", -56, 24, None),
    "ore_bauxite": ("bauxite", 9, 2, "uniform", 32, 96, None),
    "ore_bauxite_tropics": ("bauxite", 12, 10, "uniform", 32, 128, TROPICS),
    "ore_sulfur": ("sulfur", 10, 6, "uniform", -64, 8, None),
    "ore_sulfur_caves": ("sulfur", 12, 20, "uniform", -64, 64, ("sulfur_caves",)),
    "ore_titanium": ("titanium", 5, 3, "trapezoid", -64, -8, None),
    "ore_tungsten": ("tungsten", 4, 1, "uniform", -64, -32, None),
    "ore_tungsten_deep_dark": ("tungsten", 4, 3, "uniform", -64, -8, ("deep_dark",)),
}

# ------------------------------------------------------------------ pictures


def lighter(c, k):
    return tuple(max(0, min(255, int(v * k + (12 if k > 1 else 0)))) for v in c) + (255,)


def grains(shape):
    """One grain of each kind of ore as (dx, dy, tone) pixels; tone 0 dark, 1 body, 2 light."""
    return {
        "nuggets": [(0, 0, 2), (1, 0, 1), (2, 0, 1), (0, 1, 1), (1, 1, 1), (2, 1, 0), (1, 2, 0), (0, 2, 0)],
        "crystals": [(1, 0, 2), (0, 1, 2), (1, 1, 1), (2, 1, 1), (0, 2, 1), (1, 2, 1), (2, 2, 0), (1, 3, 0)],
        "cubes": [(0, 0, 2), (1, 0, 2), (2, 0, 2), (0, 1, 1), (1, 1, 1), (2, 1, 0), (0, 2, 1), (1, 2, 1), (2, 2, 0)],
        "specks": [(0, 0, 2), (1, 0, 1), (0, 1, 1), (3, 1, 2), (2, 3, 1), (3, 3, 0)],
        "pebbles": [(1, 0, 2), (2, 0, 1), (0, 1, 2), (1, 1, 1), (2, 1, 1), (3, 1, 0), (1, 2, 0), (2, 2, 0)],
        "needles": [(3, 0, 2), (2, 1, 2), (3, 1, 1), (1, 2, 2), (2, 2, 1), (0, 3, 1), (1, 3, 0), (3, 3, 2)],
        "shards": [(0, 0, 2), (1, 1, 2), (2, 2, 1), (3, 3, 0), (1, 0, 1), (2, 1, 1), (3, 2, 0)],
        "prisms": [(0, 0, 2), (1, 0, 1), (0, 1, 1), (1, 1, 1), (0, 2, 1), (1, 2, 0), (0, 3, 0), (1, 3, 0)],
    }[shape]


def ore_texture(name, spec):
    """The grains alone on a clear ground: the block model lays them over the game's own stone."""
    rnd = random.Random("ore " + name)
    img = Image.new("RGBA", (16, 16))
    # fixed cells keep the grains apart; each is nudged so that no two ores line up
    cells = [(1, 1), (9, 2), (5, 6), (11, 9), (2, 10), (8, 12)]
    tones = [lighter(spec["colour"], .62), lighter(spec["colour"], 1.0), lighter(spec["colour"], 1.3)]
    painted = set()
    for cx, cy in cells:
        x, y = cx + rnd.randrange(-1, 2), cy + rnd.randrange(-1, 2)
        flip = rnd.random() < .5
        for dx, dy, tone in grains(spec["shape"]):
            px, py = x + (3 - dx if flip else dx), y + dy
            if 0 <= px < 16 and 0 <= py < 16:
                img.putpixel((px, py), tones[tone])
                painted.add((px, py))
    # a shadow under and beside every grain sinks it into the rock
    for px, py in painted:
        for qx, qy in ((px + 1, py), (px, py + 1)):
            if qx < 16 and qy < 16 and (qx, qy) not in painted:
                img.putpixel((qx, qy), (30, 28, 30, 170))
    return img


def canvas():
    img = Image.new("RGBA", (16, 16))
    return img, ImageDraw.Draw(img)


def lump(colour, seed):
    """A rough chunk as it comes out of the rock."""
    rnd = random.Random("lump " + seed)
    img, d = canvas()
    points = []
    for i in range(9):
        a = i / 9 * math.tau
        r = 5 + rnd.uniform(-1.2, 1.4)
        points.append((8 + math.cos(a) * r, 8.5 + math.sin(a) * r * .85))
    d.polygon(points, fill=lighter(colour, .8))
    for _ in range(4):
        x, y = rnd.randrange(4, 11), rnd.randrange(4, 10)
        d.polygon([(x, y), (x + 3, y), (x + 1, y + 2)], fill=lighter(colour, 1.15))
        d.point((x + 1, y), fill=lighter(colour, 1.45))
    for _ in range(9):
        x, y = rnd.randrange(4, 13), rnd.randrange(7, 13)
        if img.getpixel((x, y))[3]:
            d.point((x, y), fill=lighter(colour, .55))
    return outline(img)


def ingot(colour):
    img, d = canvas()
    d.polygon([(2, 9), (6, 5), (13, 5), (10, 9)], fill=lighter(colour, 1.25))
    d.polygon([(2, 9), (10, 9), (10, 12), (2, 12)], fill=colour + (255,))
    d.polygon([(10, 9), (13, 5), (13, 8), (10, 12)], fill=lighter(colour, .66))
    d.line([(7, 6), (11, 6)], fill=lighter(colour, 1.55))
    return outline(img)


def pile(colour):
    img, d = canvas()
    d.polygon([(2, 13), (8, 5), (14, 13)], fill=colour + (255,))
    rnd = random.Random("pile")
    for _ in range(16):
        x, y = rnd.randrange(4, 13), rnd.randrange(7, 13)
        if img.getpixel((x, y))[3]:
            d.point((x, y), fill=lighter(colour, 1.2 if rnd.random() < .5 else .75))
    return outline(img)


def material_icons():
    """name -> 16x16 image, for the drops and everything made in between."""
    out = {spec["drop"]: lump(spec["colour"] if name != "titanium" else (170, 184, 220), name) for name, spec in ORES.items()}
    img, d = canvas()
    for x, y in ((3, 7), (8, 4), (8, 10)):
        d.polygon([(x + 2, y - 2), (x + 4, y + 1), (x + 2, y + 4), (x, y + 1)], fill=(246, 224, 44))
        d.line([(x + 2, y - 1), (x + 1, y + 1)], fill=(255, 250, 170))
        d.line([(x + 3, y + 1), (x + 2, y + 3)], fill=(178, 146, 20))
    out["raw_sulfur"] = outline(img)
    for name, colour in (("tin_ingot", (184, 206, 210)), ("zinc_ingot", (146, 170, 136)), ("lead_ingot", (96, 92, 140)),
                         ("nickel_ingot", (188, 170, 114)), ("aluminium_ingot", (206, 212, 220)),
                         ("titanium_ingot", (150, 164, 200)), ("tungsten_ingot", (62, 108, 104)),
                         ("alloy_steel_ingot", (86, 100, 128))):
        out[name] = ingot(colour)
    out["alumina"] = pile((226, 222, 214))
    img, d = canvas()
    for i in range(3):
        d.ellipse([3 + i, 3 + i * 3, 12 + i, 7 + i * 3], outline=(150, 156, 168))
    d.line([(2, 12), (5, 9)], fill=(206, 212, 224))
    out["solder"] = outline(img)

    def bullets(colour):
        img, d = canvas()
        for x, top in ((2, 5), (7, 3), (12, 6)):
            d.polygon([(x, top + 3), (x + 1, top), (x + 2, top + 3)], fill=lighter(colour, 1.2))
            d.rectangle([x, top + 3, x + 2, 12], fill=colour + (255,))
            d.line([(x, top + 3), (x, 12)], fill=lighter(colour, 1.45))
            d.line([(x, 12), (x + 2, 12)], fill=lighter(colour, .6))
        return outline(img)

    out["lead_core"] = bullets((110, 106, 148))
    out["tungsten_core"] = bullets((58, 112, 106))

    img, d = canvas()
    d.polygon([(3, 2), (12, 2), (13, 5), (13, 13), (2, 13), (2, 5)], fill=(104, 116, 132))
    d.line([(4, 3), (11, 3)], fill=(176, 188, 204))
    d.line([(3, 6), (3, 12)], fill=(150, 162, 178))
    for x, y in ((4, 5), (11, 5), (4, 11), (11, 11)):
        d.point((x, y), fill=(36, 40, 48))
    out["armor_plate"] = outline(img)
    img, d = canvas()
    d.polygon([(5, 1), (10, 1), (14, 6), (12, 14), (3, 14), (1, 6)], fill=(182, 194, 228))
    d.line([(5, 2), (10, 2)], fill=(244, 248, 255))
    d.line([(3, 6), (5, 12)], fill=(228, 236, 255))
    d.polygon([(8, 5), (11, 8), (8, 11), (5, 8)], outline=(112, 124, 164))
    out["titanium_plate"] = outline(img)
    return out


# ------------------------------------------------------------------ models


FACES = ("down", "up", "north", "south", "west", "east")


def block_model(name, deep):
    rock = "minecraft:block/deepslate" if deep else "minecraft:block/stone"
    textures = {"particle": rock, "side": rock, "end": "minecraft:block/deepslate_top" if deep else rock,
                "ore": "warfare:block/%s_ore" % name}

    def cube(pick):
        return {"from": [0, 0, 0], "to": [16, 16, 16],
                "faces": {f: {"texture": pick(f), "cullface": f} for f in FACES}}

    return {"parent": "minecraft:block/block", "textures": textures,
            "elements": [cube(lambda f: "#end" if f in ("up", "down") else "#side"), cube(lambda f: "#ore")]}


# ------------------------------------------------------------------ data


def loot(ore, spec, block):
    modifiers = []
    if ore == "sulfur":
        modifiers.append({"type": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 2, "max": 4}})
    modifiers += [{"type": "minecraft:apply_bonus", "enchantment": "minecraft:fortune", "formula": "minecraft:ore_drops"},
                  {"type": "minecraft:explosion_decay"}]
    return {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:alternatives", "children": [
        {"type": "minecraft:item", "condition": "minecraft:tool/can_silk_touch", "name": "warfare:" + block},
        {"type": "minecraft:item", "modifier": modifiers, "name": "warfare:" + spec["drop"]}]}]}],
        "random_sequence": "warfare:blocks/" + block}


def ore_feature(ore, size):
    """The same two rules the game's ores use: stone ore above, deepslate ore down where the rock is deepslate."""
    def rule(tag, low, high):
        specific = {"predicate_type": "minecraft:tag_match", "tag": "minecraft:height_specific_ore_replaceables"}
        return {"predicate_type": "minecraft:any_of", "rules": [
            {"predicate_type": "minecraft:all_of", "rules": [
                specific, {"predicate_type": "minecraft:height_match", "min_inclusive": low, "max_inclusive": high}]},
            {"predicate_type": "minecraft:all_of", "rules": [
                {"predicate_type": "minecraft:not", "rule": specific},
                {"predicate_type": "minecraft:tag_match", "tag": tag}]}]}

    return {"type": "minecraft:ore", "size": size, "discard_chance_on_air_exposure": 0.0, "targets": [
        {"state": "warfare:%s_ore" % ore, "target": rule("minecraft:stone_ore_replaceables", 0, 2031)},
        {"state": "warfare:deepslate_%s_ore" % ore, "target": rule("minecraft:deepslate_ore_replaceables", -2032, 8)}]}


def placed(name, count, spread, low, high):
    return {"feature": "warfare:" + name, "placement": [
        {"type": "minecraft:count", "count": count},
        {"type": "minecraft:in_square"},
        {"type": "minecraft:height_range", "height": {"type": "minecraft:" + spread,
                                                      "min_inclusive": {"absolute": low},
                                                      "max_inclusive": {"absolute": high}}},
        {"type": "minecraft:biome"}]}


def blocks():
    return [prefix + ore + "_ore" for ore in ORES for prefix in ("", "deepslate_")]


def tags(res, dump):
    def tag(namespace, kind, name, values):
        dump({"values": values}, res, "data", namespace, "tags", kind, name + ".json")

    ids = ["warfare:" + b for b in blocks()]
    tag("minecraft", "block", "mineable/pickaxe", ids)
    for tool in ("stone", "iron", "diamond"):
        tag("minecraft", "block", "needs_%s_tool" % tool,
            ["warfare:" + prefix + ore + "_ore" for ore, spec in ORES.items() if spec["tool"] == tool
             for prefix in ("", "deepslate_")])
    for kind in ("block", "item"):
        for ore in ORES:
            tag("c", kind, "ores/" + ore, ["warfare:%s_ore" % ore, "warfare:deepslate_%s_ore" % ore])
        tag("c", kind, "ores", ["#c:ores/" + ore for ore in ORES])
    for metal in METALS:
        tag("c", "item", "ingots/" + metal, ["warfare:%s_ingot" % metal])
    tag("c", "item", "ingots", ["#c:ingots/" + metal for metal in METALS])
    raw = [ore for ore, spec in ORES.items() if spec["drop"] == "raw_" + ore and ore != "sulfur"]
    for ore in raw:
        tag("c", "item", "raw_materials/" + ore, ["warfare:raw_" + ore])
    tag("c", "item", "raw_materials", ["#c:raw_materials/" + ore for ore in raw])


def build(assets, data, res, dump, save, flat):
    for ore, spec in ORES.items():
        save(ore_texture(ore, spec), "block", ore + "_ore.png")
        for prefix in ("", "deepslate_"):
            block = prefix + ore + "_ore"
            model = "warfare:block/" + block
            dump(block_model(ore, bool(prefix)), assets, "models/block/%s.json" % block)
            dump({"variants": {"": {"model": model}}}, assets, "blockstates/%s.json" % block)
            dump({"model": {"type": "minecraft:model", "model": model}}, assets, "items/%s.json" % block)
    for name, img in material_icons().items():
        flat(name, img)

    for sub in ("loot_table/blocks", "worldgen/feature", "worldgen/placed_feature", "recipe/furnace", "recipe/processing"):
        shutil.rmtree(os.path.join(data, sub), ignore_errors=True)
    for ore, spec in ORES.items():
        for prefix in ("", "deepslate_"):
            block = prefix + ore + "_ore"
            dump(loot(ore, spec, block), data, "loot_table/blocks/%s.json" % block)
    for name, (ore, size, count, spread, low, high, _) in GENERATION.items():
        dump(ore_feature(ore, size), data, "worldgen/feature/%s.json" % name)
        dump(placed(name, count, spread, low, high), data, "worldgen/placed_feature/%s.json" % name)
    for result, source, inputs, smelting, blasting, xp in furnace_work():
        for kind, ticks in (("smelting", smelting), ("blasting", blasting)):
            if ticks is None:
                continue
            dump({"type": "minecraft:" + kind, "category": "misc", "cookingtime": ticks, "experience": xp,
                  "ingredient": inputs[0] if len(inputs) == 1 else inputs, "result": {"id": "warfare:" + result}},
                 data, "recipe/furnace/%s_from_%s_%s.json" % (result, source, kind))
    # sulfur is the other way to gunpowder
    dump({"type": "minecraft:crafting_shapeless", "category": "misc",
          "ingredients": ["warfare:raw_sulfur", "#minecraft:coals", "minecraft:bone_meal"],
          "result": {"id": "minecraft:gunpowder", "count": 3}}, data, "recipe/processing/gunpowder.json")
    tags(res, dump)


def translations():
    """(key, English, Russian) for every block, item and hint of this file."""
    for ore, spec in ORES.items():
        (block_en, drop_en), (block_ru, drop_ru) = spec["en"], spec["ru"]
        yield "block.warfare.%s_ore" % ore, block_en, block_ru
        yield "block.warfare.deepslate_%s_ore" % ore, "Deepslate " + block_en, block_ru + " в сланце"
        yield "item.warfare." + spec["drop"], drop_en, drop_ru
        yield "source.warfare.%s_ore" % ore, spec["where"][0], spec["where"][1]
        yield "source.warfare." + spec["drop"], "From %s" % block_en.lower(), "Добывается: %s" % block_ru.lower()
    for name, (en, ru, how_en, how_ru) in MATERIALS.items():
        yield "item.warfare." + name, en, ru
        yield "source.warfare." + name, how_en, how_ru
    yield "itemGroup.warfare_materials", "Warfare: Ores and Materials", "Warfare: руды и материалы"
