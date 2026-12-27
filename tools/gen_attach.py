"""Geometry of the attachments on every gun. Which attachment fits which gun is read from Attachment.java."""
import math
import os
import re

import gen_guns
from gen_guns import box, rot

HERE = os.path.dirname(os.path.abspath(__file__))
JAVA = os.path.join(HERE, "../src/main/java/dev/warfare/item/Attachment.java")
CLASSES = {"glock17": "PISTOL", "deagle": "PISTOL", "uzi": "SMG", "mp5": "SMG", "p90": "SMG", "ak74": "RIFLE",
           "m4a1": "RIFLE", "aug": "RIFLE", "scar": "RIFLE", "m249": "LMG", "m870": "SHOTGUN", "aa12": "SHOTGUN",
           "svd": "SNIPER", "awp": "SNIPER", "m82": "SNIPER", "rpg7": "LAUNCHER", "m32": "LAUNCHER"}

# id -> (slot, blueprint, classes), in the order of the enum
ATTACHMENTS = {}
for m in re.finditer(r"^\t(\w+)\(Slot\.(\w+), \"(\w+)\", ([^)]*)\)[,;]", open(JAVA, encoding="utf-8").read(), re.M):
    classes = [a.strip() for a in m.group(4).split(",") if a.strip().isalpha()]
    ATTACHMENTS[m.group(1).lower()] = (m.group(2).lower(), m.group(3), classes)

# how high above its mount the eye looks through each sight
EYE = {"red_dot": 1.5, "reflex_sight": 1.2, "holo_sight": 1.8, "acog_scope": 1.8, "sniper_scope": 2.1}

# gun -> where things are fixed: sight (y, z), laser (x, y, z), grip (y, z), stock (y, z)
MOUNTS = {
    "glock17": ((10.0, 12.5), (0, 6.45, 9.0), None, (7.6, 17)),
    "deagle": ((10.4, 12.5), (0, 6.45, 7.0), None, (7.6, 17)),
    "uzi": ((10.4, 8.8), (-1.7, 8.8, 8.5), (7.0, 8.6), (8.2, 18)),
    "mp5": ((10.0, 9.5), (-1.85, 8.2, 1.0), (6.8, 2.5), (8.6, 19)),
    "p90": ((11.1, 8.0), (-1.9, 8.0, 5.0), (4.0, 5.0), (8.0, 24)),
    "ak74": ((10.4, 10.0), (-1.85, 8.3, 0.0), (6.9, 1.0), (8.0, 17)),
    "m4a1": ((10.5, 9.0), (-1.85, 8.5, -1.0), (7.0, 1.0), (8.4, 17)),
    "aug": ((11.4, 10.5), (-1.4, 8.4, 4.2), (7.4, 4.3), (8.0, 26)),
    "scar": ((11.0, 9.0), (-1.75, 9.0, 1.0), (6.8, 1.5), (8.4, 17)),
    "m249": ((11.2, 10.0), (-1.85, 7.6, 0.0), (6.6, 1.0), (8.4, 19)),
    "m870": ((10.0, 11.0), (-1.05, 9.2, -9.0), (6.6, -0.5), (8.0, 17)),
    "aa12": ((12.2, 10.0), (-1.6, 9.0, -1.0), (7.6, 0.0), (8.4, 22)),
    "svd": ((9.6, 9.0), (-1.75, 8.3, -1.0), (7.0, 1.0), (8.0, 18)),
    "awp": ((10.4, 9.0), (-1.9, 8.0, 3.0), (6.2, 4.0), (8.0, 20)),
    "m82": ((10.6, 9.0), (-1.6, 9.2, -1.0), (6.8, 5.0), (8.6, 22)),
    "rpg7": ((12.2, 6.0), None, None, None),
    "m32": ((11.4, 9.0), None, None, None),
}


def fits(att, gun):
    slot, _, classes = ATTACHMENTS[att]
    cls = CLASSES[gun]
    if cls not in classes or gun == "rpg7":
        return False
    if slot == "magazine" and gun == "p90":
        return att == "quick_magazine"
    if att == "drum_magazine" and cls == "SHOTGUN":
        return gun == "aa12"
    if att == "quick_magazine" and cls == "SHOTGUN":
        return False
    return True


def barrel(g):
    """Height and position of the end of the barrel."""
    # A hollow barrel is made of several walls: its axis is the bore, not any one wall.
    bores = [e["bore_wall"] for e in g["parts"] if e["g"] == "body" and "bore_wall" in e]
    if bores:
        _, y, z = min(bores, key=lambda b: b[2])
        return y, min(e["f"][2] for e in g["parts"] if e["g"] in ("body", "pump"))
    front = min((e for e in g["parts"] if e["g"] in ("body", "pump")), key=lambda e: e["f"][2])
    return (front["f"][1] + front["t"][1]) / 2, front["f"][2]


def cyl(d, y, z0, z1, mat, x=0.0):
    return box(d, y - d / 2, y + d / 2, z0, z1, mat, x=x)


def muzzle(att, y, z):
    if att == "pistol_suppressor":
        return [cyl(1.7, y, z - 7, z, "black"), cyl(1.3, y, z - 7.3, z - 7, "metal"), cyl(1.9, y, z - 1.2, z - .6, "metal")]
    if att == "rifle_suppressor":
        return [cyl(2.0, y, z - 8, z, "metal"), cyl(2.2, y, z - 6.4, z - 5.8, "black"), cyl(2.2, y, z - 2.4, z - 1.8, "black"),
                cyl(1.4, y, z - 8.3, z - 8, "black")]
    if att == "heavy_suppressor":
        out = [cyl(2.5, y, z - 10, z, "black"), cyl(1.7, y, z - 10.4, z - 10, "metal")]
        return out + [cyl(2.75, y, z - a - .5, z - a, "steel") for a in (1, 4.5, 8.5)]
    if att == "shotgun_suppressor":
        return [cyl(2.7, y, z - 8, z - 1, "olive"), cyl(1.8, y, z - 1, z, "black"), cyl(2.3, y, z - 8.4, z - 8, "black"),
                cyl(2.9, y, z - 5, z - 4.4, "black")]
    if att == "compensator":
        return [cyl(1.7, y, z - 2.6, z, "silver"), box(1.9, y + .45, y + .7, z - 2.1, z - 1.7, "black"),
                box(1.9, y + .45, y + .7, z - 1.2, z - .8, "black"), box(.5, y + .85, y + 1.0, z - 2.2, z - .6, "black")]
    if att == "muzzle_brake":
        return [box(2.6, y - .75, y + .75, z - 2.8, z, "metal"), box(2.8, y - .35, y + .35, z - 2.3, z - 1.8, "black"),
                box(2.8, y - .35, y + .35, z - 1.2, z - .7, "black"), cyl(.9, y, z - 3.0, z - 2.8, "black")]
    if att == "flash_hider":
        out = [cyl(1.5, y, z - .9, z, "black")]
        for dx in (-.55, .55):
            for dy in (-.55, .55):
                out.append(box(.4, y + dy - .2, y + dy + .2, z - 2.8, z - .9, "metal", x=dx))
        return out
    if att == "barrel_extension":
        return [cyl(1.0, y, z - 6, z, "steel"), cyl(1.6, y, z - .8, z, "black"), cyl(1.5, y, z - 7.2, z - 6, "black")]
    if att == "choke":
        return [cyl(1.6, y, z - 2.6, z, "silver"), cyl(1.85, y, z - 1.2, z - .7, "black"), cyl(1.85, y, z - 2.6, z - 2.3, "black")]
    raise KeyError(att)


def sight(att, y, z):
    e = y + EYE[att]
    if att == "red_dot":
        return gen_guns.red_dot(z, y, e)
    if att == "reflex_sight":
        return [box(1.6, y, y + .4, z, z + 2.0, "tan"), box(.2, y + .4, e + .7, z, z + .5, "tan", x=-.75),
                box(.2, y + .4, e + .7, z, z + .5, "tan", x=.75), box(1.7, e + .7, e + .95, z, z + .5, "tan"),
                box(.13, e - .06, e + .07, z + .1, z + .22, "red")]
    if att == "holo_sight":
        return [box(2.4, y, y + .6, z, z + 4.2, "black"), box(.35, y + .6, e + 1.1, z, z + 1.6, "black", x=-1.15),
                box(.35, y + .6, e + 1.1, z, z + 1.6, "black", x=1.15), box(2.65, e + 1.1, e + 1.5, z - .2, z + 1.9, "black"),
                box(.12, e - .06, e + .06, z + .2, z + .32, "red"), box(.5, e - .03, e + .03, z + .2, z + .28, "red", x=-.5),
                box(.5, e - .03, e + .03, z + .2, z + .28, "red", x=.5), box(.06, e + .25, e + .7, z + .2, z + .28, "red"),
                box(2.2, y + .6, y + 1.0, z + 2.4, z + 3.8, "olive")]
    if att == "acog_scope":
        return [box(1.6, e - .8, e + .8, z - 1, z + 4.6, "tan"), box(2.1, e - 1.05, e + 1.05, z - 2.6, z - 1, "black"),
                box(1.9, e - .95, e + .95, z + 4.6, z + 6, "black"), box(1.7, e - .85, e + .85, z - 2.75, z - 2.6, "glass"),
                box(.9, y, e - .8, z - .4, z + .8, "black"), box(.9, y, e - .8, z + 2.6, z + 3.8, "black"),
                box(.45, e + .8, e + 1.25, z + .4, z + 3.4, "red")]
    if att == "sniper_scope":
        return gen_guns.scope(z - 2, z + 10, e, 1.15)
    raise KeyError(att)


def stock(att, y, z):
    end = min(32.0, z + 10)
    if att == "light_stock":
        return [box(.7, y + .1, y + .9, z, end - 1, "metal"), box(.5, y - 2.1, y - 1.6, z + 2, end - 1, "metal"),
                box(.5, y - 1.6, y + .1, z + 2, z + 2.6, "metal"), box(1.6, y - 2.6, y + 1.2, end - 1, end, "black")]
    if att == "heavy_stock":
        return [box(2.1, y - 1.3, y + 1.0, z, end - 4, "black"), box(2.2, y - 3.1, y + 1.1, end - 4, end - 1.2, "black"),
                box(2.35, y - 3.3, y + 1.3, end - 1.2, end, "olive")]
    if att == "sniper_stock":
        return [box(2.0, y - 1.1, y + .9, z, end - 1, "tan"), box(1.6, y + .9, y + 1.4, z + 2, end - 3, "tan"),
                box(2.0, y - 3.4, y - 1.1, end - 4, end - 1, "tan"), box(2.25, y - 3.7, y + 1.3, end - 1, end, "black"),
                box(.5, y - 4.8, y - 3.4, end - 3.2, end - 2.4, "steel")]
    if att == "pistol_stock":
        out = []
        for x in (-.7, .7):
            out += [box(.3, y - .15, y + .2, z, z + 5.5, "steel", x=x), box(.3, y - 2.6, y - .15, z + 5.2, z + 5.5, "steel", x=x)]
        return out + [box(1.8, y - 3.0, y + .5, z + 5.5, z + 6.2, "black")]
    raise KeyError(att)


def laser(att, x, y, z):
    colour = {"red_laser": "red", "green_laser": "green", "blue_laser": "glass"}[att]
    body = {"red_laser": "black", "green_laser": "olive", "blue_laser": "metal"}[att]
    out = [box(.95, y - .55, y + .55, z, z + 3.2, body, x=x), box(.55, y - .28, y + .28, z - .25, z, colour, x=x),
           box(.2, y + .55, y + .75, z + .6, z + 1.4, colour, x=x)]
    if x:
        out.append(box(.45, y - .2, y + .2, z + 1, z + 2.2, "metal", x=x * .68))
    else:
        out.append(box(.6, y + .55, y + .8, z + .9, z + 2.6, "metal"))
    return out


def grip(att, y, z):
    if att == "vertical_grip":
        return [box(1.25, y - 3.4, y, z, z + 1.3, "black"), box(1.45, y - 3.7, y - 3.4, z - .1, z + 1.4, "metal"),
                box(1.5, y - .4, y, z - .4, z + 1.7, "metal")]
    if att == "angled_grip":
        return [rot(box(1.2, y - 2.6, y - .4, z + .4, z + 1.7, "tan"), 22.5, [8, y, z + 1]),
                box(1.35, y - .6, y, z - 1.4, z + 2.4, "tan")]
    if att == "bipod":
        out = [box(3.2, y - .4, y, z - 1.1, z - .3, "metal")]
        for x in (-1.4, 1.4):
            out += [box(.4, y - 4.8, y - .4, z - 1.0, z - .4, "metal", x=x), box(.7, y - 5.1, y - 4.8, z - 1.2, z - .2, "black", x=x)]
        return out
    raise KeyError(att)


def magazine(att, name, g):
    mag = [e for e in g["parts"] if e["g"] == "mag"]
    if not mag:
        # A tube magazine under the barrel gets longer.
        return [box(1.25, 7.1, 8.5, -14.5, -9, "black"), box(1.45, 7.0, 8.6, -15.1, -14.5, "metal")]
    low = min(e["f"][1] for e in mag)
    foot = [e for e in mag if e["f"][1] == low][0]
    x0, z0, x1, z1 = foot["f"][0], foot["f"][2], foot["t"][0], foot["t"][2]
    w, cx, cz = x1 - x0, (x0 + x1) / 2 - 8, (z0 + z1) / 2
    if att == "extended_magazine":
        out = [box(w, low - 2.6, low, z0, z1, "metal", x=cx), box(w + .3, low - 3.1, low - 2.6, z0 - .15, z1 + .15, "black", x=cx)]
        if name in ("glock17", "deagle"):
            out = [rot(e, -22.5, [8, 7, 14]) for e in out]
        return out
    if att == "drum_magazine":
        if name == "aa12":
            # The standard AA-12 magazine is already a drum; enlarge its shell
            # in place rather than drawing a second drum underneath it.
            from gun_detail import drum
            return drum(6.6, 3.9, 9, -2.1, 2.1, "black")
        cy = low + 1.0
        return [box(3.4, cy - 3.1, cy + 3.1, cz - 1.8, cz + 1.8, "metal", x=cx), box(3.2, cy - 1.8, cy + 1.8, cz - 3.1, cz + 3.1, "metal", x=cx),
                box(3.3, cy - 2.55, cy + 2.55, cz - 2.55, cz + 2.55, "black", x=cx), box(3.8, cy - .7, cy + .7, cz - .7, cz + .7, "steel", x=cx)]
    if att == "quick_magazine":
        if name == "p90":
            return [box(2.2, 9.9, 11.6, 15.2, 16.4, "cloth"), box(2.2, 9.9, 11.6, 7.6, 8.4, "cloth")]
        side = w + .25
        out = []
        for e in mag:
            copy = dict(e, f=[e["f"][0] + side, e["f"][1] - .8, e["f"][2]],
                        t=[e["t"][0] + side, e["t"][1] - .8, e["t"][2]], m="black", g="body")
            if "r" in e:
                ox, oy, oz = e["r"]["origin"]
                copy["r"] = dict(e["r"], origin=[ox + side, oy - .8, oz])
            out.append(copy)
        mid = (low + max(e["t"][1] for e in mag)) / 2
        out.append(box(w + side + .3, mid - .9, mid + .2, cz - 1.0, cz + 1.3, "cloth", x=cx + side / 2))
        return out
    raise KeyError(att)


def geometry(att, name, g):
    """The elements of one attachment on one gun, or None where it does not fit."""
    if not fits(att, name):
        return None
    slot = ATTACHMENTS[att][0]
    sight_at, laser_at, grip_at, stock_at = MOUNTS[name]
    if slot == "muzzle":
        return muzzle(att, *barrel(g))
    if slot == "sight":
        return sight(att, *sight_at)
    if slot == "stock":
        return stock(att, *stock_at)
    if slot == "laser":
        return laser(att, *laser_at)
    if slot == "grip":
        return grip(att, *grip_at)
    return magazine(att, name, g)


def inside(elements):
    """Moves geometry that sticks out of the space of a block model back in; returns the elements and the shift."""
    shift = [0.0, 0.0, 0.0]
    for k in range(3):
        low = min(e["f"][k] for e in elements)
        high = max(e["t"][k] for e in elements)
        if low < -16:
            shift[k] = -16 - low
        elif high > 32:
            shift[k] = 32 - high
    if not any(shift):
        return elements, shift
    moved = []
    for e in elements:
        m = dict(e, f=[e["f"][k] + shift[k] for k in range(3)], t=[e["t"][k] + shift[k] for k in range(3)])
        if "r" in e:
            m["r"] = dict(e["r"], origin=[e["r"]["origin"][k] + shift[k] for k in range(3)])
        moved.append(m)
    return moved, shift


def compensate(display, shift):
    """Display transforms that draw shifted geometry where it belongs."""
    out = {}
    for context, t in display.items():
        angle = math.radians(t["rotation"][1])
        d = [shift[k] * t["scale"][k] for k in range(3)]
        turned = (d[0] * math.cos(angle) + d[2] * math.sin(angle), d[1], -d[0] * math.sin(angle) + d[2] * math.cos(angle))
        translation = [round(t["translation"][k] - turned[k], 3) for k in range(3)]
        assert all(-80 <= v <= 80 for v in translation), (context, translation)
        out[context] = dict(t, translation=translation)
    return out
