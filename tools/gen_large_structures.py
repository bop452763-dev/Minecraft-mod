#!/usr/bin/env python3
"""Hand-built assault locations. Coordinates are local to the NBT template.

Every garrison is persistent, every upper floor has stairs or a ladder, and
supplies use the existing military loot tables rather than fixed inventory.
"""
from gen_structures import Build, flag, sandbags


def room(b, x0, z0, x1, z1, floor=0, height=5, wall="light_gray_concrete"):
    """A lit, furnished-ready shell with a full-block flat roof."""
    b.fill(x0, floor, z0, x1, floor, z1, "polished_andesite")
    b.walls(x0, floor + 1, z0, x1, floor + height, z1, wall)
    b.fill(x0, floor + height + 1, z0, x1, floor + height + 1, z1, "gray_concrete")
    for x in range(x0 + 3, x1 - 1, 5):
        for z in (z0, z1):
            b.fill(x, floor + 2, z, x + 1, floor + 3, z, "glass")
    for z in range(z0 + 3, z1 - 1, 5):
        for x in (x0, x1):
            b.fill(x, floor + 2, z, x, floor + 3, z + 1, "glass")
    for x in range(x0 + 3, x1, 6):
        for z in range(z0 + 3, z1, 6):
            b.set(x, floor + height, z, "sea_lantern")


def entrance(b, x, z, floor=0, axis="x", width=3):
    b.fill(x, floor + 1, z, x + (width - 1 if axis == "x" else 0),
           floor + 3, z + (width - 1 if axis == "z" else 0), "air")


def stairs(b, x, z, floor, rise, width=3):
    """Northbound stairs; cut headroom through roofs at the landing."""
    for step in range(rise):
        b.fill(x, floor + 1, z - step, x + width - 1, floor + step + 1,
               z - step, "stone_bricks")
        b.fill(x, floor + step + 1, z - step, x + width - 1,
               floor + step + 1, z - step, "stone_brick_stairs", {"facing": "north"})
        b.fill(x, floor + step + 2, z - step, x + width - 1,
               floor + step + 4, z - step, "air")


def crates(b, x, z, floor=0):
    b.fill(x, floor + 1, z, x + 2, floor + 1, z + 1, "barrel", {"facing": "up"})
    b.set(x, floor + 2, z, "barrel", {"facing": "up"})
    b.set(x + 1, floor + 2, z, "spruce_planks")


def bunks(b, x, z, count, floor=0):
    for i in range(count):
        zz = z + i * 3
        for yy in (floor + 1, floor + 3):
            b.set(x, yy, zz, "white_wool")
            b.fill(x + 1, yy, zz, x + 2, yy, zz, "green_wool")
        b.fill(x + 3, floor + 1, zz, x + 3, floor + 3, zz, "spruce_fence")


def perimeter(b, w, d, concrete=True):
    if concrete:
        b.walls(0, 1, 0, w - 1, 3, d - 1, "gray_concrete")
        b.walls(0, 4, 0, w - 1, 4, d - 1, "iron_bars")
    else:
        b.walls(0, 1, 0, w - 1, 2, d - 1, "iron_bars")
        for x in range(0, w, 8):
            for z in (0, d - 1):
                b.fill(x, 1, z, x, 4, z, "stone_bricks")
                b.set(x, 5, z, "sea_lantern")
        for z in range(8, d - 1, 8):
            for x in (0, w - 1):
                b.fill(x, 1, z, x, 4, z, "stone_bricks")
                b.set(x, 5, z, "sea_lantern")
    mid = w // 2
    b.fill(mid - 3, 1, d - 1, mid + 3, 5, d - 1, "air")
    # A continuous open route from the world into the compound.
    b.fill(mid - 3, 0, d - 10, mid + 3, 0, d - 1, "smooth_stone")
    for x in (mid - 4, mid + 4):
        b.fill(x, 1, d - 1, x, 5, d - 1, "yellow_concrete")
        b.set(x, 6, d - 1, "sea_lantern")


def guard_tower(b, x, z):
    room(b, x, z, x + 8, z + 8, height=10, wall="stone_bricks")
    entrance(b, x + 3, z + 8)
    # Ladder shaft with a solid backing, hatch open at the top.
    for y in range(1, 13):
        b.set(x + 1, y, z + 1, "ladder", {"facing": "south"})
    b.walls(x, 12, z, x + 8, 12, z + 8, "stone_brick_wall")
    b.fill(x + 2, 15, z + 2, x + 6, 15, z + 6, "stone_brick_slab", {"type": "bottom"})
    for xx in (x + 2, x + 6):
        for zz in (z + 2, z + 6):
            b.fill(xx, 12, zz, xx, 14, zz, "stone_brick_wall")
    b.set(x + 4, 14, z + 4, "lantern", {"hanging": "true"})
    b.soldier(x + 4, 12, z + 4, "enemy_sniper")


def enemy_fortress():
    """65 x 65 fort: four accessible towers, barracks and two-storey HQ."""
    b = Build(65, 25, 65, "minecraft:gravel")
    perimeter(b, 65, 65)
    for x in (2, 54):
        for z in (2, 54):
            guard_tower(b, x, z)
    # Gatehouse above the open five-block-high entrance.
    b.fill(25, 6, 59, 39, 6, 64, "stone_bricks")
    b.walls(25, 7, 59, 39, 9, 64, "stone_bricks")
    b.fill(25, 10, 59, 39, 10, 64, "stone_bricks")
    for x in (28, 36):
        b.set(x, 6, 64, "sea_lantern")
    for x in (27, 31, 35):
        b.fill(x, 8, 64, x + 1, 8, 64, "iron_bars")
    b.fill(25, 1, 59, 25, 6, 59, "stone_bricks")
    b.fill(26, 1, 59, 26, 9, 59, "air")
    for y in range(1, 9):
        b.set(26, y, 59, "ladder", {"facing": "east"})
    b.soldier(32, 7, 61, "enemy_gunner")
    b.chest(37, 7, 60, "outpost", "south")
    # Headquarters: central lobby, two side rooms and a command floor.
    room(b, 19, 3, 45, 21)
    room(b, 19, 3, 45, 21, floor=6, wall="white_concrete")
    entrance(b, 31, 21)
    for x in (27, 37):
        b.fill(x, 1, 4, x, 5, 18, "light_gray_concrete")
        entrance(b, x, 13, axis="z")
    stairs(b, 30, 12, 0, 6)
    b.fill(22, 7, 9, 26, 7, 10, "dark_oak_planks")
    b.fill(35, 7, 7, 41, 7, 8, "dark_oak_planks")
    for x in (23, 25, 36, 38, 40):
        b.set(x, 8, 7 if x > 30 else 9, "black_concrete")
        b.set(x, 7, 12, "spruce_stairs", {"facing": "north"})
    b.fill(40, 8, 4, 43, 9, 4, "lime_stained_glass")
    b.chest(21, 1, 5, "bunker", "south")
    b.chest(43, 1, 5, "armory", "south")
    b.chest(43, 7, 19, "armory")
    b.set(21, 1, 18, "crafting_table")
    # Two barracks, entrances face the central parade ground.
    for x0 in (3, 47):
        room(b, x0, 17, x0 + 14, 38, wall="green_terracotta")
        door_x = x0 + 14 if x0 == 3 else x0
        entrance(b, door_x, 27, axis="z")
        bunks(b, x0 + 2, 20, 5)
        crates(b, x0 + 8, 19)
        b.chest(x0 + 11, 1, 35, "camp")
        b.set(x0 + 8, 1, 35, "crafting_table")
        b.soldier(x0 + 7, 1, 25, "enemy_assault")
        b.soldier(x0 + 10, 1, 32, "enemy_rifleman")
    # Ammunition building and field hospital with internal cover.
    for x0, table, wall in ((3, "armory", "stone_bricks"), (47, "bunker", "white_concrete")):
        room(b, x0, 41, x0 + 14, 51, wall=wall)
        entrance(b, x0 + 6, 51)
        crates(b, x0 + 2, 43)
        crates(b, x0 + 8, 43)
        b.chest(x0 + 2, 1, 49, table)
        b.chest(x0 + 11, 1, 49, table)
        b.soldier(x0 + 7, 1, 47, "enemy_assault")
    # Courtyard lanes, cover and a helipad.
    b.fill(29, 0, 22, 35, 0, 58, "smooth_stone")
    b.fill(21, 0, 28, 43, 0, 34, "smooth_stone")
    b.fill(24, 0, 38, 40, 0, 53, "gray_concrete")
    b.fill(28, 0, 41, 28, 0, 49, "white_concrete")
    b.fill(36, 0, 41, 36, 0, 49, "white_concrete")
    b.fill(29, 0, 45, 35, 0, 45, "white_concrete")
    for x, z in ((21, 25), (40, 25), (21, 36), (40, 36), (19, 54), (42, 54)):
        crates(b, x, z)
    sandbags(b, [(x, 56) for x in range(27, 31)] + [(x, 56) for x in range(35, 39)])
    flag(b, 22, 39, "red_wool")
    for x, y, z, kind in (
        (24, 1, 11, "enemy_assault"), (40, 1, 13, "enemy_gunner"),
        (32, 1, 18, "enemy_rifleman"), (28, 7, 17, "enemy_assault"),
        (39, 7, 16, "enemy_gunner"), (23, 7, 14, "enemy_rifleman"),
        (28, 1, 55, "enemy_gunner"), (37, 1, 55, "enemy_gunner"),
        (22, 1, 32, "enemy_rifleman"), (41, 1, 32, "enemy_rifleman"),
        (23, 1, 49, "enemy_assault"), (43, 1, 44, "enemy_rifleman"),
        (32, 1, 32, "enemy_assault"), (23, 1, 23, "enemy_rifleman"),
        (40, 1, 23, "enemy_rifleman"), (14, 1, 57, "enemy_rifleman"),
        (50, 1, 57, "enemy_rifleman"),
    ):
        b.soldier(x, y, z, kind)
    return b


def enemy_airfield():
    """97 x 65 airbase: runway, two hangars, stores, barracks, control tower."""
    b = Build(97, 23, 65, "minecraft:coarse_dirt")
    perimeter(b, 97, 65, concrete=False)
    b.fill(3, 0, 26, 93, 0, 40, "gray_concrete")
    for x in range(5, 93, 8):
        b.fill(x, 0, 33, x + 3, 0, 33, "white_concrete")
    for z in (27, 39):
        for x in range(4, 94, 6):
            b.set(x, 0, z, "sea_lantern")
    for x in (6, 88):
        for z in range(29, 38, 2):
            b.fill(x, 0, z, x + 2, 0, z, "white_concrete")
    # Hangars with genuinely open, seven-block-high doors and overhead beams.
    for x0 in (7, 47):
        room(b, x0, 3, x0 + 31, 23, height=10, wall="light_gray_concrete")
        b.fill(x0 + 7, 1, 23, x0 + 24, 7, 23, "air")
        b.fill(x0 + 7, 8, 23, x0 + 24, 9, 23, "yellow_concrete")
        for x in range(x0 + 4, x0 + 30, 8):
            b.fill(x, 8, 4, x, 8, 22, "dark_oak_log", {"axis": "z"})
        for dx, z in ((2, 5), (2, 17), (25, 5), (25, 17), (12, 5)):
            crates(b, x0 + dx, z)
        b.fill(x0 + 12, 0, 10, x0 + 20, 0, 18, "yellow_concrete")
        # Painted maintenance bays and workbenches leave several combat lanes.
        b.fill(x0 + 14, 0, 12, x0 + 18, 0, 16, "black_concrete")
        b.set(x0 + 3, 1, 11, "anvil", {"facing": "north"})
        b.set(x0 + 3, 1, 12, "crafting_table")
        b.chest(x0 + 28, 1, 10, "armory", "west")
        b.chest(x0 + 28, 1, 13, "armory", "west")
        for dx, z, kind in ((7, 8, "enemy_assault"), (22, 8, "enemy_rifleman"),
                            (8, 17, "enemy_gunner"), (22, 18, "enemy_assault")):
            b.soldier(x0 + dx, 1, z, kind)
    # Supply depot; each aisle can be entered from both ends.
    room(b, 5, 45, 32, 60, wall="stone_bricks")
    entrance(b, 17, 45)
    entrance(b, 17, 60)
    for x in (8, 14, 23, 28):
        for z in (48, 55):
            crates(b, x, z)
    for x in (7, 29):
        b.chest(x, 1, 52, "armory", "south")
    # Barracks and briefing room.
    room(b, 36, 45, 65, 60, wall="green_terracotta")
    entrance(b, 47, 45)
    entrance(b, 47, 60)
    bunks(b, 38, 48, 3)
    bunks(b, 59, 48, 3)
    b.fill(45, 1, 51, 54, 1, 52, "spruce_planks")
    b.chest(63, 1, 58, "camp")
    # Control tower: three occupied floors with stairs, not an inaccessible prop.
    room(b, 72, 44, 92, 61, wall="stone_bricks")
    room(b, 72, 44, 92, 61, floor=6, wall="white_concrete")
    room(b, 72, 44, 92, 61, floor=12, wall="white_concrete")
    entrance(b, 80, 61)
    stairs(b, 74, 57, 0, 6)
    stairs(b, 85, 57, 6, 6)
    for z in (44, 61):
        b.fill(74, 14, z, 90, 16, z, "light_blue_stained_glass")
    for x in (72, 92):
        b.fill(x, 14, 46, x, 16, 59, "light_blue_stained_glass")
    b.fill(79, 13, 46, 89, 13, 47, "gray_concrete")
    for x in (80, 83, 86, 89):
        b.set(x, 14, 46, "black_concrete")
    b.chest(90, 13, 59, "bunker")
    b.chest(90, 7, 46, "armory", "south")
    b.fill(81, 19, 51, 81, 21, 51, "iron_bars")
    b.fill(78, 21, 51, 84, 21, 51, "iron_bars")
    # Fuel tanks, gate checkpoint and runway cover.
    for z in (5, 15):
        b.fill(84, 1, z, 90, 4, z + 5, "red_terracotta")
        b.fill(84, 5, z, 90, 5, z + 5, "stone_slab", {"type": "bottom"})
        b.fill(84, 2, z, 90, 2, z + 5, "white_concrete")
    for x, z in ((39, 24), (80, 25), (34, 42), (66, 42), (40, 57), (53, 57)):
        crates(b, x, z)
    sandbags(b, [(x, 60) for x in range(43, 47)] + [(x, 60) for x in range(51, 55)])
    flag(b, 69, 56, "red_wool")
    for x, y, z, kind in (
        (11, 1, 52, "enemy_gunner"), (25, 1, 52, "enemy_assault"),
        (18, 1, 57, "enemy_rifleman"), (44, 1, 48, "enemy_assault"),
        (56, 1, 56, "enemy_rifleman"), (78, 1, 49, "enemy_assault"),
        (86, 1, 58, "enemy_rifleman"), (80, 7, 49, "enemy_rifleman"),
        (80, 13, 56, "enemy_sniper"), (88, 13, 50, "enemy_gunner"),
        (44, 1, 59, "enemy_gunner"), (53, 1, 59, "enemy_gunner"),
        (20, 1, 42, "enemy_rifleman"), (60, 1, 42, "enemy_rifleman"),
        (86, 1, 25, "enemy_rifleman"), (42, 1, 17, "enemy_assault"),
        (92, 1, 9, "enemy_rifleman"), (10, 1, 25, "enemy_rifleman"),
    ):
        b.soldier(x, y, z, kind)
    return b


def enemy_factory():
    """65 x 73 weapons plant: production hall, warehouse, offices and silos."""
    b = Build(65, 31, 73, "minecraft:gravel")
    perimeter(b, 65, 73)
    # Tall production hall with work cells and a reachable inspection gallery.
    room(b, 3, 3, 38, 40, height=13, wall="bricks")
    entrance(b, 18, 40, width=7)
    b.fill(3, 1, 39, 3, 4, 39, "bricks")
    entrance(b, 38, 23, axis="z")
    for x in (8, 20, 30):
        for z in (9, 20, 31):
            b.fill(x, 1, z, x + 3, 1, z + 3, "polished_deepslate")
            b.fill(x, 2, z, x + 1, 2, z + 1, "blast_furnace", {"facing": "south"})
            b.set(x + 3, 2, z + 3, "anvil", {"facing": "north"})
            b.set(x + 2, 2, z, "crafting_table")
    b.fill(4, 7, 4, 37, 7, 7, "polished_andesite")
    b.fill(4, 7, 8, 7, 7, 39, "polished_andesite")
    b.fill(8, 8, 4, 37, 8, 4, "iron_bars")
    b.fill(7, 8, 10, 7, 8, 39, "iron_bars")
    stairs(b, 4, 18, 0, 7)
    b.fill(4, 8, 9, 6, 10, 12, "air")
    b.chest(5, 8, 5, "armory", "south")
    b.chest(36, 1, 6, "armory", "west")
    b.chest(36, 1, 36, "armory", "west")
    # Warehouse: stacked supply bays on two floors.
    room(b, 3, 45, 27, 66, wall="stone_bricks")
    room(b, 3, 45, 27, 66, floor=6, wall="stone_bricks")
    entrance(b, 27, 54, axis="z", width=4)
    for floor in (0, 6):
        for x in (6, 13, 21):
            for z in (48, 57):
                crates(b, x, z, floor)
        b.chest(5, floor + 1, 63, "armory")
        b.chest(25, floor + 1, 63, "armory")
    stairs(b, 17, 64, 0, 6)
    # Three-storey administration, with an occupied command room at the top.
    for floor in (0, 6, 12):
        room(b, 43, 31, 61, 59, floor=floor, wall="light_gray_concrete")
        b.fill(44, floor + 1, 44, 56, floor + 5, 44, "white_concrete")
        entrance(b, 51, 44, floor=floor)
        b.fill(45, floor + 1, 35, 49, floor + 1, 36, "dark_oak_planks")
        b.set(47, floor + 2, 35, "black_concrete")
        b.chest(45, floor + 1, 57, "bunker")
    entrance(b, 43, 50, axis="z")
    entrance(b, 50, 59)
    stairs(b, 57, 55, 0, 6)
    stairs(b, 57, 40, 6, 6)
    b.fill(51, 14, 31, 59, 16, 31, "light_blue_stained_glass")
    b.chest(59, 13, 57, "armory")
    # Industrial yard: silos, chimneys, pipes, loading bays.
    for x in (46, 56):
        b.walls(x, 1, 5, x + 5, 11, 10, "smooth_stone")
        b.fill(x, 12, 5, x + 5, 12, 10, "iron_block")
        b.fill(x + 2, 13, 7, x + 3, 14, 8, "iron_bars")
    b.fill(47, 4, 11, 47, 4, 26, "copper_block")
    b.fill(47, 4, 26, 59, 4, 26, "copper_block")
    for x, z, h in ((31, 5, 27), (36, 14, 24)):
        b.fill(x, 15, z, x + 1, h, z + 1, "bricks")
        b.fill(x, h - 3, z, x + 1, h - 2, z + 1, "white_concrete")
        b.fill(x, h + 1, z, x + 1, h + 1, z + 1, "iron_bars")
    b.fill(29, 0, 42, 40, 0, 71, "smooth_stone")
    for x, z in ((30, 48), (36, 58), (5, 68), (20, 68), (45, 63), (55, 66), (42, 15)):
        crates(b, x, z)
    sandbags(b, [(x, 67) for x in range(28, 31)] + [(x, 67) for x in range(35, 38)])
    flag(b, 41, 64, "red_wool")
    for x, y, z, kind in (
        (15, 1, 12, "enemy_assault"), (26, 1, 15, "enemy_gunner"),
        (15, 1, 27, "enemy_rifleman"), (26, 1, 34, "enemy_assault"),
        (35, 1, 25, "enemy_rifleman"), (10, 1, 37, "enemy_gunner"),
        (5, 8, 25, "enemy_sniper"), (20, 8, 6, "enemy_gunner"),
        (10, 1, 53, "enemy_assault"), (24, 1, 54, "enemy_rifleman"),
        (10, 7, 53, "enemy_assault"), (24, 7, 54, "enemy_gunner"),
        (52, 1, 38, "enemy_rifleman"), (49, 1, 53, "enemy_assault"),
        (52, 7, 38, "enemy_rifleman"), (49, 7, 53, "enemy_assault"),
        (52, 13, 38, "enemy_gunner"), (49, 13, 53, "enemy_assault"),
        (59, 13, 46, "enemy_sniper"), (32, 1, 66, "enemy_gunner"),
        (39, 1, 65, "enemy_gunner"), (32, 1, 53, "enemy_rifleman"),
        (42, 1, 26, "enemy_rifleman"), (53, 1, 19, "enemy_assault"),
        (58, 1, 63, "enemy_rifleman"), (31, 1, 43, "enemy_rifleman"),
    ):
        b.soldier(x, y, z, kind)
    return b


FACTORIES = {
    "enemy_fortress": enemy_fortress,
    "enemy_airfield": enemy_airfield,
    "enemy_factory": enemy_factory,
}


def generate():
    for name, factory in FACTORIES.items():
        b = factory()
        b.save(name)
        count = sum(block[0] != "minecraft:air" for block in b.blocks.values())
        print(f"{name}: {b.size}, {count} solid/decorative blocks, {len(b.entities)} soldiers")
