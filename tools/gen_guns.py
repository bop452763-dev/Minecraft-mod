"""3D geometry of every gun. Units are model pixels; the barrel points to -Z, x=8 is the middle."""
import math

def box(w, y0, y1, z0, z1, mat, g="body", x=0.0):
    return {"f": [8 + x - w / 2, y0, z0], "t": [8 + x + w / 2, y1, z1], "m": mat, "g": g}

def iron_sights(front_z, rear_z, base, top, mat="metal"):
    return [box(0.3, base, top, front_z, front_z + 0.5, mat, "sight"),
            box(0.35, base, top, rear_z, rear_z + 0.6, mat, "sight", x=-0.55),
            box(0.35, base, top, rear_z, rear_z + 0.6, mat, "sight", x=0.55)]

def red_dot(z0, base, eye):
    """An open reflex sight: the middle stays empty so you can look through it."""
    return [box(2.0, base, base + 0.5, z0, z0 + 2.4, "black", "sight"),
            box(0.3, base + 0.5, eye + 1.0, z0, z0 + 1.0, "black", "sight", x=-0.95),
            box(0.3, base + 0.5, eye + 1.0, z0, z0 + 1.0, "black", "sight", x=0.95),
            box(2.2, eye + 1.0, eye + 1.35, z0, z0 + 1.0, "black", "sight"),
            box(0.14, eye - 0.07, eye + 0.07, z0 + 0.2, z0 + 0.34, "red", "sight")]

def scope(z0, z1, y, r=1.0):
    return [box(r * 2, y - r, y + r, z0, z0 + 2.4, "black", "sight"),
            box(r * 1.4, y - r * .7, y + r * .7, z0 + 2.4, z1 - 2.0, "black", "sight"),
            box(r * 1.8, y - r * .9, y + r * .9, z1 - 2.0, z1, "black", "sight"),
            box(r * 1.6, y - r * .8, y + r * .8, z0 - 0.15, z0, "glass", "sight"),
            box(0.8, y + r * .7, y + r * .7 + 0.7, (z0 + z1) / 2 - .6, (z0 + z1) / 2 + .6, "metal", "sight"),
            box(0.6, y - r - 0.8, y - r * .7, z0 + 3, z0 + 4, "metal", "sight"),
            box(0.6, y - r - 0.8, y - r * .7, z1 - 4, z1 - 3, "metal", "sight")]

def trigger(z, y=7.0, mat="metal"):
    return [box(0.5, y - 2.0, y - 1.6, z - 2.6, z + 0.6, mat),
            box(0.5, y - 2.0, y, z - 3.0, z - 2.6, mat),
            box(0.35, y - 1.3, y, z - 1.2, z - 0.7, "steel")]

def grip(z, mat, y=7.0, height=4.2, w=1.7):
    return [box(w, y - height * .55, y, z, z + 2.3, mat),
            box(w, y - height, y - height * .55, z + 0.5, z + 2.9, mat)]

def curved_mag(z, top, mat, w=1.5):
    return [box(w, top - 2.6, top, z, z + 2.8, mat, "mag"),
            box(w, top - 4.8, top - 2.6, z - 0.8, z + 2.0, mat, "mag"),
            box(w, top - 6.4, top - 4.8, z - 1.9, z + 0.9, mat, "mag")]

def bipod(z, y):
    return [box(0.4, y - 4.6, y, z, z + 0.6, "metal", x=-1.3), box(0.4, y - 4.6, y, z, z + 0.6, "metal", x=1.3),
            box(3.0, y - 0.3, y + 0.2, z - 0.1, z + 0.7, "metal")]

def gun(parts, grip_at, support, sight_y, mag, bolt, muzzle_z, pistol=False, cycle_group="bolt", cycle_move=2.6):
    return dict(parts=parts, grip=grip_at, support=support, sight=sight_y, mag=mag, bolt=bolt,
                muzzle=muzzle_z, pistol=pistol, cycle_group=cycle_group, cycle_move=cycle_move)

def pistol(mat_slide, mat_frame, big=False):
    w, h, L = (2.1, 2.4, 11) if big else (1.8, 2.0, 9)
    z0 = 17 - L
    p = [box(w, 8, 8 + h, z0, 17, mat_slide, "bolt"), box(w - .2, 7, 8, z0 + .8, 17, mat_frame),
         box(0.8, 8.5, 9.5, z0 - .5, z0, "metal"),
         box(1.3, 2.6, 3.0, 14.4, 17.2, "black", "mag"), box(1.1, 3.0, 7.0, 14.2, 16.4, "metal", "mag")]
    p += grip(14, mat_frame, 7, 4.2, w - .1) + trigger(13.6, 7, mat_frame)
    p += iron_sights(z0 + .3, 15.9, 8 + h, 8 + h + .7)
    return gun(p, (8, 4.8, 15.2), (8, 3.6, 14.2), 8 + h + .7, (8, 2.4, 15.6), (8, 9.5, 15.5), z0 - .5, pistol=True)

def build():
    G = {}
    G["glock17"] = pistol("metal", "black")
    G["deagle"] = pistol("silver", "black", big=True)

    p = [box(2.4, 7, 10.4, 8, 18, "metal"), box(1.0, 8.2, 9.4, 4.5, 8, "black"), box(1.4, 8.0, 9.6, 6.8, 8, "metal"),
         box(1.4, -1.5, 2.8, 12.6, 14.6, "black", "mag"), box(1.3, 2.8, 7, 12.4, 14.4, "black", "mag"),
         box(1.0, 10.4, 10.9, 12, 14, "black", "bolt"), box(0.6, 7.6, 8.4, 18, 22, "metal", "stock")]
    p += grip(12.2, "black", 7, 4.4, 2.0) + trigger(11.8) + iron_sights(8.5, 16.8, 10.4, 11.6)
    G["uzi"] = gun(p, (8, 4.6, 13.4), (8, 7.4, 9), 11.6, (8, -1, 13.6), (8, 10.8, 13), 4.5, pistol=True)

    p = [box(2.2, 7.5, 9.35, 6, 17, "metal"), box(1.5, 9.3, 10, 6, 17, "metal"),
         box(0.9, 8, 9, -5, -1.8, "metal"), box(1.2, 7.8, 9.2, -5.8, -5, "black"),
         box(1.9, 6.3, 7.6, 7.7, 11.3, "metal"), box(1.9, 6.4, 7.6, 11.3, 18.4, "black"),
         box(2.3, 6.9, 9.4, 17, 18.8, "black"), box(1.7, 9.3, 10, 17, 18.8, "black"),
         box(0.9, 9.75, 10.2, 0.5, 1.0, "steel", "bolt", x=-1.0)]
    # A gentle curve in short steps: the 9 mm magazine is slim and never folds into a staircase.
    for i in range(12):
        sweep = 1.7 * (i / 11) ** 2
        p.append(box(1.3, 6.1 - .55 * i, 7 - .55 * i, 8.4 - sweep, 10.7 - sweep, "black", "mag"))
    for i in range(8):
        p.append(box(1.7, 6.5 - .525 * (i + 1), 6.5 - .525 * i, 13.4 + .17 * i, 15.7 + .15 * i, "black"))
    p += trigger(13)
    G["mp5"] = gun(p, (8, 4.6, 14.8), (8, 6.4, 3.4), 12, (8, 1, 7.4), (7, 11, 2), -5.8)

    p = [box(2.8, 5.4, 10, 4, 22, "black"), box(2.6, 4.0, 5.4, 4, 9, "black"), box(2.6, 3.4, 5.4, 13, 15, "black"),
         box(2.6, 4.6, 10.2, 22, 24, "black"), box(1.8, 10, 11.1, 6, 20, "brass", "mag"),
         box(1.9, 10, 11.3, 20, 21, "black", "mag"), box(0.9, 7.6, 8.6, 0, 4, "metal"),
         box(1.2, 7.4, 8.8, -1, 0, "black"), box(0.5, 8.6, 9.2, 7, 8.5, "steel", "bolt", x=1.6)]
    p += grip(10.2, "black") + trigger(12.6, 5.4) + red_dot(8, 11.1, 12.6)
    p += [box(0.8, 10, 11.1, 8.4, 9.6, "black")]
    G["p90"] = gun(p, (8, 4.4, 11.6), (8, 4.6, 6), 12.6, (8, 11.5, 14), (9.6, 9, 8), -1)

    p = [box(2.4, 7, 9.6, 6, 17, "metal"), box(2.0, 9.6, 10.4, 8, 17, "steel"), box(2.7, 6.9, 9.4, -1, 6, "wood"),
         box(1.1, 9.4, 10.3, -2, 7, "metal"), box(0.9, 8, 9, -10, -1, "metal"), box(1.3, 7.8, 9.2, -12, -10, "black"),
         box(0.6, 9, 9.8, -8.2, -6.8, "metal"), box(2.0, 6.0, 9.2, 17, 22, "wood", "stock"), box(2.0, 5.0, 9.0, 22, 27, "wood", "stock"),
         box(2.2, 4.8, 9.2, 27, 28, "black", "stock"), box(0.9, 8.9, 9.5, 9.5, 10.5, "steel", "bolt", x=1.6),
         box(0.8, 10.4, 10.8, 6.8, 8.4, "metal")]
    p += curved_mag(7.6, 7, "bakelite") + grip(13.6, "wood") + trigger(13.2) + iron_sights(-7.8, 7.2, 9.8, 11.5)
    G["ak74"] = gun(p, (8, 4.6, 15), (8, 6.4, 2.6), 11.5, (8, 1.4, 6.6), (9.6, 9.2, 10), -12)

    p = [box(2.2, 7, 10, 7, 17, "black"), box(1.3, 10, 10.5, -1, 17, "metal"), box(2.7, 7.0, 10, -2, 7, "black"),
         box(0.9, 8, 9, -9, -2, "metal"), box(1.2, 7.8, 9.2, -11, -9, "black"),
         box(0.5, 10, 12.6, -2.6, -1.8, "black", "sight"), box(1.1, 8, 9.2, 17, 22, "metal", "stock"),
         box(1.9, 6.2, 10, 21, 27, "black", "stock"), box(2.1, 5.8, 10.2, 27, 28, "black", "stock"),
         box(1.5, 4.0, 7, 7.8, 10.8, "steel", "mag"), box(1.5, 1.6, 4.0, 7.2, 10.2, "steel", "mag"),
         box(0.9, 9.4, 10.0, 16.6, 18.2, "steel", "bolt")]
    p += grip(14, "black") + trigger(13.6) + red_dot(9, 10.5, 12.6)
    G["m4a1"] = gun(p, (8, 4.6, 15.2), (8, 6.4, 2.4), 12.6, (8, 2, 8.8), (8, 9.8, 17), -11)

    p = [box(2.6, 6.6, 10, 8, 26, "olive"), box(2.4, 5.4, 6.6, 17, 26, "olive"), box(2.7, 5.2, 10.2, 26, 27.5, "black", "stock"),
         box(1.8, 7.4, 9.8, 4, 8, "metal"), box(0.9, 8, 9, -8, 4, "metal"), box(1.2, 7.8, 9.2, -10, -8, "black"),
         box(1.4, 3.2, 7.4, 4.4, 6.2, "black"), box(1.6, 3.6, 6.6, 18.4, 21.4, "tan", "mag"),
         box(1.6, 1.4, 3.6, 18.0, 21.0, "tan", "mag"), box(0.9, 9.4, 10.0, 7, 8.4, "steel", "bolt", x=-1.5),
         box(0.8, 10, 11.4, 9, 10, "black"), box(0.8, 10, 11.4, 14, 15, "black")]
    p += grip(12.2, "black") + trigger(12, 6.6) + red_dot(10.5, 11.4, 13)
    G["aug"] = gun(p, (8, 4.4, 13.4), (8, 4.6, 5.2), 13, (8, 2.4, 19.6), (6.4, 9.6, 7.6), -10)

    p = [box(2.4, 7.2, 10.6, 0, 17, "tan"), box(1.3, 10.6, 11.0, 0, 17, "metal"), box(2.6, 6.8, 8, 0, 6, "black"),
         box(1.0, 8, 9.2, -9, 0, "metal"), box(1.5, 7.7, 9.5, -11, -9, "black"),
         box(1.6, 2.2, 7.2, 7.8, 11.6, "tan", "mag"), box(1.4, 9.0, 9.6, 6, 7.4, "steel", "bolt", x=-1.5),
         box(1.6, 7.4, 10, 17, 20, "tan", "stock"), box(2.0, 5.2, 10.4, 20, 26, "tan", "stock"), box(2.2, 5.0, 10.6, 26, 27.5, "black", "stock")]
    p += grip(14, "black") + trigger(13.6) + red_dot(9, 11.0, 13.1)
    G["scar"] = gun(p, (8, 4.6, 15.2), (8, 6.2, 3), 13.1, (8, 2.6, 9.6), (6.4, 9.3, 6.6), -11)

    p = [box(2.8, 6.8, 10.4, 5, 19, "black"), box(2.2, 10.4, 11.2, 8, 16, "metal"), box(2.6, 6.6, 8.6, -1, 5, "olive"),
         box(1.1, 8.4, 9.6, -12, 5, "metal"), box(1.5, 8.2, 9.8, -14, -12, "black"), box(1.4, 9.6, 10.4, -3, 5, "metal"),
         box(0.6, 11.2, 12.8, 0, 1, "metal"), box(2.0, 6.4, 10, 19, 23, "black", "stock"), box(2.2, 5.2, 10, 23, 28, "black", "stock"),
         box(3.4, 1.4, 6.8, 7.4, 12.4, "olive", "mag", x=-0.4), box(1.8, 6.8, 7.4, 8.4, 11, "brass", "mag", x=-1.2),
         box(0.9, 8.4, 9.0, 12, 13.2, "steel", "bolt", x=1.8)]
    p += grip(14.6, "black") + trigger(14.2, 6.8) + bipod(-8, 8.4) + iron_sights(-10.5, 15, 11.2, 12.6)
    p += [box(0.5, 9.6, 11.6, -10.5, -10, "metal")]
    G["m249"] = gun(p, (8, 4.4, 15.8), (8, 5.8, 1.5), 12.6, (8, 0.8, 9.8), (9.8, 8.7, 12.6), -14)

    p = [box(2.2, 7, 10, 9, 17, "metal"), box(1.1, 8.7, 9.7, -12, 9, "metal"), box(1.1, 7.2, 8.4, -9, 9, "black"),
         box(2.5, 6.6, 8.9, -3, 4, "wood", "pump"), box(2.0, 6.0, 9.4, 17, 21, "wood", "stock"), box(2.0, 4.8, 8.8, 21, 27, "wood", "stock"),
         box(2.2, 4.6, 9.0, 27, 28.2, "black", "stock"), box(0.4, 9.7, 10.4, -11.5, -10.9, "brass")]
    p += grip(14.4, "wood", 7, 3.6) + trigger(14) + iron_sights(-11.6, 15.6, 10, 10.6)
    G["m870"] = gun(p, (8, 5, 15.6), (8, 6, 0.5), 10.6, (8, 6.0, 10), (8, 7.6, 0.5), -12, cycle_group="pump", cycle_move=3.8)

    p = [box(2.8, 6.8, 11, 4, 22, "black"), box(1.5, 8.2, 9.8, -8, 4, "metal"), box(2.2, 7.6, 10.4, -2, 4, "black"),
         box(2.6, 5.4, 10.6, 22, 27, "black", "stock"), box(1.0, 11, 12.2, 8, 20, "metal"),
         box(3.8, 1.0, 6.8, 6.4, 11.4, "metal", "mag"), box(3.0, 0.4, 1.0, 7.0, 10.8, "metal", "mag"),
         box(0.9, 11, 11.8, 16, 17.4, "steel", "bolt")]
    p += grip(14.6, "black") + trigger(14.2, 6.8) + iron_sights(-1.5, 19, 11, 13)
    p += [box(0.5, 10.4, 11.4, -1.5, -1, "black")]
    G["aa12"] = gun(p, (8, 4.4, 15.8), (8, 6, 1), 13, (8, 0.4, 9), (8, 11.6, 16.6), -8)

    p = [box(2.2, 7, 9.6, 6, 18, "metal"), box(2.5, 7.0, 9.6, -2, 6, "wood"), box(0.9, 8, 9, -14, -2, "metal"),
         box(1.3, 7.8, 9.2, -16, -14, "black"), box(0.5, 9, 10.8, -11, -10.4, "metal"),
         box(1.4, 3.8, 7, 7.6, 10.8, "metal", "mag"), box(1.4, 2.4, 3.8, 7.0, 10.0, "metal", "mag"),
         box(1.8, 7.8, 9.4, 18, 28, "wood", "stock"), box(1.8, 5.0, 6.2, 19, 28, "wood", "stock"), box(2.0, 4.8, 9.6, 27, 29, "wood", "stock"),
         box(0.9, 8.8, 9.4, 10.5, 11.8, "steel", "bolt", x=1.5)]
    p += grip(14, "wood") + trigger(13.6) + scope(7, 19, 12.2)
    G["svd"] = gun(p, (8, 4.6, 15.2), (8, 6.4, 2), 12.2, (8, 2.6, 8.8), (9.5, 9.1, 11), -16)

    p = [box(2.8, 6.2, 9.2, 2, 20, "olive"), box(1.8, 9.2, 10.4, 7, 18, "metal"), box(1.0, 8.8, 10, -14, 7, "metal"),
         box(1.7, 8.4, 10.4, -16, -14, "black"), box(2.6, 6.8, 9.6, 20, 28, "olive", "stock"), box(2.6, 3.8, 6.8, 23, 28, "olive", "stock"),
         box(2.9, 3.6, 9.8, 28, 29.5, "black", "stock"), box(1.5, 4.4, 6.2, 8.4, 11.4, "black", "mag"),
         box(1.6, 9.4, 10.0, 15.5, 16.5, "steel", "bolt", x=1.7), box(0.9, 8.6, 9.8, 15.4, 16.6, "black", "bolt", x=2.8)]
    p += grip(14, "olive", 6.2, 3.6) + trigger(13.8, 6.2) + bipod(-1, 6.6) + scope(6, 19, 12.6, 1.2)
    G["awp"] = gun(p, (8, 4.4, 15.2), (8, 5.6, 4), 12.6, (8, 3.8, 9.8), (10.6, 9.4, 16), -16, cycle_move=2.4)

    p = [box(2.8, 6.8, 10.6, 3, 22, "metal"), box(1.3, 8.4, 10, -12, 3, "metal"), box(2.2, 8.2, 10.2, -2, 3, "black"),
         box(3.2, 8.2, 10.2, -15.5, -12, "black"), box(2.6, 5.8, 10.8, 22, 27, "black", "stock"), box(2.9, 5.6, 11, 27, 29, "black", "stock"),
         box(2.0, 1.8, 6.8, 7.6, 12.4, "metal", "mag"), box(0.9, 9, 9.8, 14, 15.6, "steel", "bolt", x=1.8),
         box(0.7, 10.6, 12.4, -0.5, 0.5, "black", "sight")]
    p += grip(15, "black", 6.8) + trigger(14.6, 6.8) + bipod(-5, 8.4) + scope(7, 20, 13, 1.25)
    G["m82"] = gun(p, (8, 4.4, 16.2), (8, 6, 2), 13, (8, 2.4, 10), (9.8, 9.4, 14.8), -15.5)

    p = [box(1.9, 7.6, 9.8, -4, 22, "olive"), box(2.7, 7.3, 10.1, 7, 15, "wood"), box(2.6, 7.2, 10.2, 22, 25, "olive"),
         box(3.4, 6.8, 10.6, 25, 27, "black"), box(2.9, 7.0, 10.4, -10, -4, "olive", "mag"),
         box(2.0, 7.6, 9.8, -13, -10, "olive", "mag"), box(1.0, 8.2, 9.2, -15.5, -13, "brass", "mag"),
         box(1.5, 3.2, 7.6, 16.6, 18.4, "wood"), box(0.6, 9.8, 12.2, 6, 6.8, "metal"),
         box(1.4, 10.1, 11.4, 13, 15, "black")]
    p += grip(10, "wood", 7.6) + trigger(9.6, 7.6) + iron_sights(-2, 12, 9.8, 12.2)
    G["rpg7"] = gun(p, (8, 5.2, 11.2), (8, 6, 17.4), 12.2, (8, 8.6, -9), (8, 9, 14), -15.5)

    p = [box(2.0, 7.2, 9.8, -6, 5, "metal"), box(5.0, 5.4, 10.4, 5, 13, "black", "mag"),
         box(3.4, 4.8, 11.0, 5.4, 12.6, "black", "mag"), box(1.6, 3.0, 6.4, -1, 1.4, "black"),
         box(1.6, 10.4, 11.4, 1, 17, "metal"), box(1.6, 7.0, 10.0, 13, 19, "black"),
         box(1.0, 8.2, 9.4, 19, 24, "metal"), box(2.0, 5.4, 10.0, 24, 27, "black"),
         box(0.8, 9.0, 9.8, 17, 18.4, "steel", "bolt")]
    p += grip(14.4, "black") + trigger(14, 7) + red_dot(9, 11.4, 13.4)
    G["m32"] = gun(p, (8, 4.6, 15.6), (8, 4.2, 0.2), 13.4, (8, 4, 9), (8, 9.4, 17.6), -6)
    from gun_detail import apply
    from gun_materials import PROTOTYPES
    return apply({name: dict(g, length_mm=PROTOTYPES[name][0]) for name, g in G.items()})

# ---------------------------------------------------------------- hands and stages

def rot(el, angle, origin, axis="x"):
    el["r"] = {"origin": origin, "axis": axis, "angle": angle}
    return el

RAKE_PIVOT = (7, 14)

def raked(g, point):
    """A point on the grip of a pistol whose grip leans back; other guns keep it where it is."""
    if "rake" not in g:
        return tuple(point)
    a = math.radians(g["rake"])
    dy, dz = point[1] - RAKE_PIVOT[0], point[2] - RAKE_PIVOT[1]
    return (point[0], round(RAKE_PIVOT[0] + dy * math.cos(a) - dz * math.sin(a), 4),
            round(RAKE_PIVOT[1] + dy * math.sin(a) + dz * math.cos(a), 4))

def right_hand(g):
    hand = upright_hand(g)
    if "rake" not in g:
        return hand
    # The fingers wrap the leaning grip; the wrist only follows it, so the arm keeps its angle.
    x, y, z = g["grip"]
    _, ny, nz = raked(g, (x, y, z + 1.4))
    return ([rot(e, g["rake"], [8, *RAKE_PIVOT]) for e in hand[:2]]
            + [shift(e, ny - y, nz - z - 1.4) for e in hand[2:]])

def upright_hand(g):
    x, y, z = g["grip"]
    return [box(2.5, y - 1.5, y + 1.4, z - 1.2, z + 1.7, "glove", "rhand", x=0.15),
            box(1.0, y + 1.0, y + 1.9, z - 2.4, z - 0.6, "glove", "rhand", x=1.0),
            rot(box(2.6, y - 2.0, y + 0.5, z + 1.4, z + 4.0, "glove", "rhand", x=0.7), 22.5, [8, y, z + 1.4]),
            rot(box(3.1, y - 2.4, y + 0.7, z + 3.6, min(31.5, z + 14), "sleeve", "rhand", x=1.0), 22.5, [8, y, z + 1.4])]

def left_hand(at):
    x, y, z = at
    y = max(-9, y)
    return [box(2.6, y - 1.4, y + 0.7, z - 1.4, z + 1.6, "glove", "lhand", x=x - 8 - 0.2),
            box(0.9, y - 0.2, y + 1.7, z - 0.9, z + 0.9, "glove", "lhand", x=x - 8 - 1.6),
            rot(box(2.7, y - 2.4, y + 0.3, z + 1.0, z + 4.4, "glove", "lhand", x=x - 8 - 1.4), 22.5, [8, y, z + 1.0], "x"),
            rot(box(3.0, y - 3.0, y + 0.2, z + 4.0, min(31.5, z + 15), "sleeve", "lhand", x=x - 8 - 2.8), 22.5, [8, y, z + 1.0])]

def shift(el, dy=0.0, dz=0.0):
    e = dict(el, f=[el["f"][0], el["f"][1] + dy, el["f"][2] + dz],
             t=[el["t"][0], el["t"][1] + dy, el["t"][2] + dz])
    if "r" in el:
        o = el["r"]["origin"]
        e["r"] = dict(el["r"], origin=[o[0], o[1] + dy, o[2] + dz])
    return e

def stage_elements(g, stage, hands):
    mx, my, mz = g["mag"]
    support = g["support"]
    moved = {}
    left = support
    drop = 0.0
    if stage == 1:
        drop = -7.0
        left = (mx, my - 8.5, mz)
    elif stage == 2:
        drop = -2.8
        left = (mx, my - 4.0, mz)
    elif stage == 3:
        moved["bolt"] = g["cycle_move"]
        bx, by, bz = g["bolt"]
        left = (min(bx, 8), by - 0.3, bz + g["cycle_move"])
    elif stage == 4:
        moved[g["cycle_group"]] = g["cycle_move"]
        if g["cycle_group"] == "pump":
            left = (support[0], support[1], support[2] + g["cycle_move"])
    out = []
    for el in g["parts"]:
        e = shift(el, drop if el["g"] == "mag" else 0.0, moved.get(el["g"], 0.0))
        if drop and el["g"] == "mag" and "rake" in g:
            a = math.radians(g["rake"])
            e = shift(el, drop * math.cos(a), drop * math.sin(a))
        # Keep everything inside the limits of a block model.
        if e["f"][1] < -16 or e["t"][2] > 32:
            continue
        out.append(e)
    if hands:
        out += right_hand(g) + left_hand(left)
    return out
