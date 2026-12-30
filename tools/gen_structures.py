#!/usr/bin/env python3
"""Builds the military structures (NBT templates) and their world generation files."""
import gzip, io, os, shutil, struct
from gen_assets import DATA, dump, path

DATA_VERSION = 5023
LARGE_STRUCTURES = ("enemy_fortress", "enemy_airfield", "enemy_factory")

# ---------------------------------------------------------------- NBT writer

class Byte(int): pass
class Double(float): pass
class Float(float): pass

def tag_of(v):
    if isinstance(v, Byte): return 1
    if isinstance(v, int): return 3
    if isinstance(v, Float): return 5
    if isinstance(v, Double): return 6
    if isinstance(v, str): return 8
    if isinstance(v, list): return 9
    return 10

def write_payload(out, v):
    t = tag_of(v)
    if t == 1: out.write(struct.pack(">b", v))
    elif t == 3: out.write(struct.pack(">i", v))
    elif t == 5: out.write(struct.pack(">f", v))
    elif t == 6: out.write(struct.pack(">d", v))
    elif t == 8:
        raw = v.encode(); out.write(struct.pack(">H", len(raw))); out.write(raw)
    elif t == 9:
        inner = tag_of(v[0]) if v else 0
        out.write(struct.pack(">bi", inner, len(v)))
        for item in v: write_payload(out, item)
    else:
        for key, item in v.items():
            out.write(struct.pack(">b", tag_of(item))); write_payload(out, key); write_payload(out, item)
        out.write(b"\0")

def write_nbt(file, root):
    raw = io.BytesIO()
    raw.write(b"\x0a\x00\x00")
    write_payload(raw, root)
    with open(file, "wb") as fh:
        with gzip.GzipFile(filename="", mode="wb", fileobj=fh, mtime=0) as gz:
            gz.write(raw.getvalue())

# ---------------------------------------------------------------- building helper

class Build:
    def __init__(self, w, h, d, floor="minecraft:coarse_dirt"):
        self.size = (w, h, d)
        self.blocks = {}
        self.entities = []
        for x in range(w):
            for z in range(d):
                self.set(x, 0, z, floor)
                for y in range(1, h):
                    self.set(x, y, z, "minecraft:air")

    def set(self, x, y, z, name, props=None, nbt=None):
        w, h, d = self.size
        if 0 <= x < w and 0 <= y < h and 0 <= z < d:
            if ":" not in name: name = "minecraft:" + name
            self.blocks[(x, y, z)] = (name, dict(props or {}), nbt)

    def fill(self, x0, y0, z0, x1, y1, z1, name, props=None):
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                for z in range(z0, z1 + 1):
                    self.set(x, y, z, name, props)

    def walls(self, x0, y0, z0, x1, y1, z1, name):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.set(x, y, z0, name); self.set(x, y, z1, name)
            for z in range(z0, z1 + 1):
                self.set(x0, y, z, name); self.set(x1, y, z, name)

    def chest(self, x, y, z, table, facing="north"):
        self.set(x, y, z, "chest", {"facing": facing}, {"id": "minecraft:chest", "LootTable": "warfare:chests/" + table})

    def soldier(self, x, y, z, kind):
        self.entities.append({"pos": [Double(x + .5), Double(y), Double(z + .5)], "blockPos": [x, y, z],
                              "nbt": {"id": "warfare:" + kind, "PersistenceRequired": Byte(1)}})

    def connect(self):
        """Fences, walls and bars need their connections written out."""
        def solid(p):
            b = self.blocks.get(p)
            return b is not None and b[0] not in ("minecraft:air", "minecraft:lantern", "minecraft:ladder", "minecraft:campfire",
                                                  "minecraft:torch", "minecraft:chest")
        for (x, y, z), (name, props, nbt) in list(self.blocks.items()):
            sides = {"north": (x, y, z - 1), "south": (x, y, z + 1), "west": (x - 1, y, z), "east": (x + 1, y, z)}
            if name.endswith("_fence") or name in ("minecraft:iron_bars", "minecraft:glass_pane"):
                for side, p in sides.items(): props[side] = "true" if solid(p) else "false"
            elif name.endswith("_wall"):
                for side, p in sides.items(): props[side] = "low" if solid(p) else "none"
                straight = (solid(sides["north"]) and solid(sides["south"]) and not solid(sides["east"]) and not solid(sides["west"])) \
                    or (solid(sides["east"]) and solid(sides["west"]) and not solid(sides["north"]) and not solid(sides["south"]))
                props["up"] = "false" if straight else "true"

    def save(self, name):
        self.connect()
        palette, index, blocks = [], {}, []
        for pos, (block, props, nbt) in sorted(self.blocks.items(), key=lambda e: (e[0][1], e[0][2], e[0][0])):
            key = (block, tuple(sorted(props.items())))
            if key not in index:
                index[key] = len(palette)
                entry = {"id": block}  # 26.3 names; older versions used "Name"/"Properties"
                if props: entry["properties"] = {k: str(v) for k, v in sorted(props.items())}
                palette.append(entry)
            out = {"pos": list(pos), "state": index[key]}
            if nbt: out["nbt"] = nbt
            blocks.append(out)
        write_nbt(path(DATA, "structure", name + ".nbt"), {"DataVersion": DATA_VERSION, "size": list(self.size),
                  "palette": palette, "blocks": blocks, "entities": self.entities})

def sandbags(b, cells, y=1):
    for i, (x, z) in enumerate(cells):
        b.set(x, y, z, "mud_brick_wall")

def tent(b, x0, z0, cloth):
    """A 5 x 5 ridge tent, open at the front."""
    for z in range(z0, z0 + 5):
        for x, y in ((x0, 1), (x0 + 1, 2), (x0 + 2, 3), (x0 + 3, 2), (x0 + 4, 1)):
            b.set(x, y, z, cloth)
    for x, y in ((x0 + 1, 1), (x0 + 2, 1), (x0 + 3, 1), (x0 + 2, 2)):
        b.set(x, y, z0 + 4, cloth)

def tower(b, x0, z0, height, wood="spruce"):
    """A square watchtower with a ladder, platform, rail and roof."""
    for x in (x0, x0 + 4):
        for z in (z0, z0 + 4):
            b.fill(x, 1, z, x, height + 3, z, wood + "_log", {"axis": "y"})
    b.fill(x0, height, z0, x0 + 4, height, z0 + 4, wood + "_planks")
    for x in range(x0 + 1, x0 + 4):
        b.set(x, height + 1, z0, wood + "_fence"); b.set(x, height + 1, z0 + 4, wood + "_fence")
    for z in range(z0 + 1, z0 + 4):
        b.set(x0, height + 1, z, wood + "_fence"); b.set(x0 + 4, height + 1, z, wood + "_fence")
    b.fill(x0, height + 4, z0, x0 + 4, height + 4, z0 + 4, wood + "_slab", {"type": "bottom"})
    b.fill(x0 + 2, 1, z0, x0 + 2, height, z0, wood + "_planks")
    for y in range(1, height + 1):
        b.set(x0 + 2, y, z0 + 1, "ladder", {"facing": "south"})
    b.set(x0 + 2, height + 3, z0 + 2, "lantern", {"hanging": "true"})

def flag(b, x, z, cloth):
    b.fill(x, 1, z, x, 6, z, "spruce_fence")
    b.fill(x + 1, 5, z, x + 2, 6, z, cloth)

def enemy_outpost():
    b = Build(17, 13, 17)
    tower(b, 1, 1, 6, "dark_oak")
    tent(b, 10, 2, "brown_wool")
    b.chest(12, 1, 5, "outpost")
    b.set(8, 1, 8, "campfire", {"lit": "true"})
    b.set(6, 1, 9, "spruce_log", {"axis": "x"}); b.set(10, 1, 8, "spruce_log", {"axis": "z"})
    sandbags(b, [(x, 15) for x in range(2, 7)] + [(x, 15) for x in range(10, 15)])
    sandbags(b, [(15, z) for z in range(9, 15)] + [(1, z) for z in range(9, 15)])
    b.fill(3, 1, 11, 4, 1, 12, "barrel", {"facing": "up"})
    b.chest(13, 1, 12, "outpost", "west")
    flag(b, 8, 2, "red_wool")
    b.soldier(3, 7, 3, "enemy_sniper")
    b.soldier(6, 1, 12, "enemy_rifleman"); b.soldier(11, 1, 11, "enemy_rifleman"); b.soldier(12, 1, 8, "enemy_assault")
    b.save("enemy_outpost")

def enemy_base():
    b = Build(33, 13, 33, "minecraft:gravel")
    # perimeter with wire on top and a gate to the south
    b.walls(0, 1, 0, 32, 3, 32, "gray_concrete")
    b.walls(0, 4, 0, 32, 4, 32, "iron_bars")
    b.fill(14, 1, 32, 18, 4, 32, "air")
    sandbags(b, [(12, 30), (13, 30), (19, 30), (20, 30), (12, 29), (20, 29)])
    tower(b, 1, 1, 6); tower(b, 27, 1, 6)
    tower(b, 1, 26, 6); tower(b, 27, 26, 6)
    # barracks
    for x0 in (3, 22):
        b.walls(x0, 1, 9, x0 + 7, 3, 18, "spruce_planks")
        b.fill(x0, 4, 9, x0 + 7, 4, 18, "dark_oak_slab", {"type": "bottom"})
        door = x0 + 7 if x0 < 16 else x0
        b.fill(door, 1, 13, door, 2, 14, "air")
        for z in (11, 16):
            b.set(door, 2, z, "glass_pane")
        for z in (10, 12, 15, 17):
            for x in (x0 + 1, x0 + 2) if x0 < 16 else (x0 + 5, x0 + 6):
                b.set(x, 1, z, "green_wool" if x in (x0 + 1, x0 + 6) else "white_wool")
        b.set(x0 + 3, 3, 13, "lantern", {"hanging": "true"})
    b.chest(4, 1, 14, "camp", "east"); b.chest(28, 1, 14, "camp", "west")
    # armory
    b.walls(12, 1, 3, 20, 4, 10, "stone_bricks")
    b.fill(12, 5, 3, 20, 5, 10, "stone_brick_slab", {"type": "bottom"})
    b.fill(15, 1, 10, 17, 2, 10, "air")
    for x in (13, 14, 18, 19):
        b.chest(x, 1, 4, "armory", "south")
    b.set(13, 1, 8, "crafting_table"); b.set(19, 1, 8, "anvil", {"facing": "north"})
    b.set(16, 4, 6, "lantern", {"hanging": "true"})
    # helipad and supplies
    b.fill(12, 0, 17, 20, 0, 25, "gray_concrete")
    b.fill(14, 0, 19, 14, 0, 23, "yellow_concrete"); b.fill(18, 0, 19, 18, 0, 23, "yellow_concrete")
    b.fill(15, 0, 21, 17, 0, 21, "yellow_concrete")
    b.fill(3, 1, 22, 5, 1, 24, "barrel", {"facing": "up"}); b.fill(3, 2, 22, 4, 2, 22, "barrel", {"facing": "up"})
    tent(b, 24, 20, "brown_wool")
    b.set(26, 1, 22, "crafting_table")
    flag(b, 10, 27, "red_wool")
    for x, y, z, kind in ((3, 7, 3, "enemy_sniper"), (29, 7, 28, "enemy_sniper"), (29, 7, 3, "enemy_rifleman"),
                          (3, 7, 28, "enemy_rifleman"), (15, 1, 28, "enemy_gunner"), (17, 1, 13, "enemy_gunner"),
                          (6, 1, 13, "enemy_assault"), (26, 1, 13, "enemy_rifleman"), (16, 1, 7, "enemy_assault"),
                          (10, 1, 20, "enemy_rifleman"), (22, 1, 24, "enemy_rifleman")):
        b.soldier(x, y, z, kind)
    b.save("enemy_base")

def ally_camp():
    b = Build(21, 13, 21)
    tent(b, 2, 2, "green_wool"); tent(b, 14, 2, "green_wool")
    tower(b, 14, 13, 5, "oak")
    flag(b, 10, 3, "blue_wool")
    b.set(10, 1, 10, "campfire", {"lit": "true"})
    b.set(8, 1, 10, "oak_log", {"axis": "z"}); b.set(12, 1, 10, "oak_log", {"axis": "z"})
    b.set(4, 1, 13, "crafting_table"); b.set(5, 1, 13, "furnace", {"facing": "south"})
    b.chest(3, 1, 13, "camp", "south"); b.chest(4, 1, 5, "camp")
    b.chest(16, 1, 5, "armory")
    sandbags(b, [(x, 19) for x in range(2, 8)] + [(x, 19) for x in range(13, 19)])
    sandbags(b, [(1, z) for z in range(10, 18)])
    for x, y, z, kind in ((16, 6, 15, "ally_sniper"), (8, 1, 17, "ally_rifleman"), (12, 1, 17, "ally_rifleman"),
                          (6, 1, 9, "ally_assault"), (13, 1, 8, "ally_gunner")):
        b.soldier(x, y, z, kind)
    b.save("ally_camp")

def bunker():
    b = Build(13, 7, 11, "minecraft:deepslate_bricks")
    b.walls(0, 1, 0, 12, 5, 10, "deepslate_bricks")
    b.fill(0, 6, 0, 12, 6, 10, "deepslate_tiles")
    b.fill(6, 1, 0, 6, 2, 0, "air"); b.fill(6, 1, 10, 6, 2, 10, "air")
    b.walls(4, 1, 4, 8, 3, 6, "iron_bars")
    b.fill(5, 1, 5, 7, 3, 5, "air"); b.fill(6, 1, 4, 6, 2, 4, "air")
    b.chest(1, 1, 1, "bunker", "south"); b.chest(11, 1, 1, "bunker", "south"); b.chest(6, 1, 5, "armory", "north")
    b.fill(1, 1, 8, 2, 2, 9, "barrel", {"facing": "up"})
    b.set(10, 1, 9, "crafting_table")
    for x, z in ((2, 2), (10, 2), (2, 8), (10, 8)):
        b.set(x, 5, z, "lantern", {"hanging": "true"})
    b.soldier(3, 1, 3, "enemy_assault"); b.soldier(9, 1, 7, "enemy_rifleman")
    b.save("bunker")

# ---------------------------------------------------------------- loot and world generation

def uni(a, c):
    return {"type": "minecraft:uniform", "min": a, "max": c}

def entry(name, weight, a=1, c=1):
    e = {"type": "minecraft:item", "name": name, "weight": weight}
    if c > 1: e["modifier"] = {"type": "minecraft:set_count", "count": uni(a, c)}
    return e

BLUEPRINTS = ["glock17", "deagle", "uzi", "mp5", "p90", "ak74", "m4a1", "aug", "scar", "m249", "m870", "aa12", "svd", "awp",
              "m82", "rpg7", "m32", "explosives", "mines", "sapper", "helmets", "armor", "uniform"]
AMMO = ["9mm", "50ae", "556", "762x39", "762x51", "12g", "338", "50bmg"]

def loot(name, blueprint_chance_weight, extra):
    supplies = [entry("warfare:ammo_" + a, 10, 6, 24) for a in AMMO]
    supplies += [entry("minecraft:iron_ingot", 14, 2, 6), entry("minecraft:gunpowder", 14, 2, 8),
                 entry("minecraft:copper_ingot", 10, 2, 8), entry("minecraft:bread", 10, 1, 4)] + extra
    blueprints = [entry("warfare:blueprint_" + b, 1) for b in BLUEPRINTS]
    blueprints.append({"type": "minecraft:empty", "weight": blueprint_chance_weight})
    dump({"type": "minecraft:chest", "pools": [{"rolls": uni(3, 6), "entries": supplies},
                                              {"rolls": 1, "entries": blueprints}]}, DATA, "loot_table/chests/%s.json" % name)

def worldgen():
    loot("outpost", 40, [entry("warfare:frag_grenade", 6, 1, 3), entry("warfare:molotov", 4, 1, 2)])
    loot("camp", 40, [entry("warfare:smoke_grenade", 6, 1, 3), entry("warfare:combat_helmet", 3),
                      entry("warfare:tactical_boots", 3)])
    loot("armory", 14, [entry("warfare:frag_grenade", 8, 1, 4), entry("warfare:plate_carrier", 3),
                        entry("warfare:ammo_rocket", 3, 1, 2), entry("warfare:ammo_40mm", 3, 2, 6),
                        entry("warfare:gas_mask", 3), entry("warfare:tripwire_kit", 4),
                        entry("warfare:mine_ap", 3, 1, 3), entry("warfare:mine_frag", 2, 1, 2), entry("warfare:c4_charge", 2, 1, 2),
                        entry("warfare:mine_detector", 2), entry("warfare:defusal_kit", 2), entry("warfare:gas_grenade", 2, 1, 2)])
    loot("bunker", 21, [entry("warfare:nvg_helmet", 2), entry("warfare:glock17", 3), entry("warfare:tripwire_kit", 4),
                        entry("warfare:mine_detector", 2), entry("warfare:defusal_kit", 2), entry("warfare:detonator", 2),
                        entry("minecraft:string", 8, 4, 12)])
    dump({"values": ["#minecraft:is_forest", "#minecraft:is_taiga", "#minecraft:is_savanna", "#minecraft:is_hill",
                     "minecraft:plains", "minecraft:sunflower_plains", "minecraft:snowy_plains", "minecraft:desert",
                     "minecraft:meadow"]}, DATA, "tags/worldgen/biome/has_military.json")
    dump({"values": ["#minecraft:is_overworld"]}, DATA, "tags/worldgen/biome/has_bunker.json")
    for name in ("enemy_outpost", "enemy_base", "ally_camp", "bunker") + LARGE_STRUCTURES:
        deep = name == "bunker"
        structure = {"type": "minecraft:jigsaw", "biomes": "#warfare:has_bunker" if deep else "#warfare:has_military",
                     "start_pool": "warfare:" + name, "size": 1, "max_distance_from_center": 112 if name in LARGE_STRUCTURES else 80, "spawn_overrides": {},
                     "use_expansion_hack": False,
                     "step": "underground_structures" if deep else "surface_structures",
                     "terrain_adaptation": "bury" if deep else "beard_thin"}
        if deep:
            structure["start_height"] = {"type": "minecraft:uniform", "min_inclusive": {"absolute": -30},
                                         "max_inclusive": {"absolute": 30}}
        else:
            structure["start_height"] = {"absolute": 0}
            structure["project_start_to_heightmap"] = "WORLD_SURFACE_WG"
        dump(structure, DATA, "worldgen/structure/%s.json" % name)
        dump({"elements": [{"element": {"element_type": "minecraft:single_pool_element", "location": "warfare:" + name,
                                        "processors": {"processors": []}, "projection": "rigid"}, "weight": 1}],
              "fallback": "minecraft:empty"}, DATA, "worldgen/template_pool/%s.json" % name)
    for name, spacing, separation, salt in (("enemy_outpost", 24, 8, 1946201), ("enemy_base", 48, 20, 1946202),
                                            ("ally_camp", 32, 12, 1946203), ("bunker", 20, 7, 1946204),
                                            ("enemy_fortress", 64, 24, 1946205), ("enemy_airfield", 72, 28, 1946206),
                                            ("enemy_factory", 64, 24, 1946207)):
        # Larger regions reduce density by area; larger separation removes the old
        # adjacent-region clusters. The placement codec adds a cross-type buffer.
        placement = {"type": "warfare:isolated_random_spread", "spacing": round(spacing * 1.75),
                     "separation": round(separation * 2.5), "salt": salt,
                     "minimum_distance": 16,
                     "exclusion_zone": {"other_set": "minecraft:villages", "chunk_count": 8 if name == "bunker" else 12}}
        dump({"placement": placement, "structures": [{"structure": "warfare:" + name, "weight": 1}]},
             DATA, "worldgen/structure_set/%s.json" % name)

if __name__ == "__main__":
    # only what this script writes: the ores have their own loot and world generation next to it
    for sub in ("structure", "loot_table/chests", "worldgen/structure", "worldgen/structure_set", "worldgen/template_pool",
                "tags/worldgen"):
        shutil.rmtree(os.path.join(DATA, sub), ignore_errors=True)
    enemy_outpost(); enemy_base(); ally_camp(); bunker()
    from gen_large_structures import generate
    generate()
    worldgen()
    print("structures done")
