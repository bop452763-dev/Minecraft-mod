"""External model detail only. No ballistics, recipes or attachment rules live here.

Coordinates and animation pivots belong to gen_guns; all small moving features
inherit their parent's group. References and chosen variants: docs/gun-models.md.
"""
import math
from gen_guns import box, rot, raked


def inset_ends(p, keep):
    """Overlapping facets must not end on one plane, or the end cap flickers as the gun moves."""
    for i, e in enumerate(p[keep:]):
        cut = .004 * (i + 1)
        e["f"][2] += cut
        e["t"][2] -= cut


def separate_faces(p):
    """Two surfaces on one plane fight for the same pixels: lift the smaller by an invisible hair."""
    def turn(e):
        r = e.get("r")
        return r and (r["axis"], r["angle"], tuple(r["origin"]))
    def area(e, k):
        u, v = (i for i in range(3) if i != k)
        return (e["t"][u] - e["f"][u]) * (e["t"][v] - e["f"][v])
    for turnover in range(24):
        step = .012 * (1 + turnover % 3)
        clean = True
        for i, a in enumerate(p):
            for b in p[i + 1:]:
                if turn(a) != turn(b):
                    continue
                for k in range(3):
                    if any(min(a["t"][o] , b["t"][o]) - max(a["f"][o], b["f"][o]) < .02 for o in range(3) if o != k):
                        continue
                    for end, out in (("f", -1), ("t", 1)):
                        if abs(a[end][k] - b[end][k]) >= .008:
                            continue
                        small = b if area(b, k) <= area(a, k) else a
                        # Growing a box never opens a joint with its neighbour; shrink only at the model limit.
                        lift = abs(small[end][k] + out * step - 8) <= 23.9
                        small[end][k] = round(small[end][k] + (out if lift else -out) * step, 4)
                        clean = False
        if clean:
            return


def prism(d, y, z0, z1, mat="metal", g="body", x=0):
    """An octagonal cross section assembled from vanilla rotated cuboids."""
    p = [box(d, y - d * .207107, y + d * .207107, z0, z1, mat, g, x),
         box(d * .414214, y - d / 2, y + d / 2, z0, z1, mat, g, x)]
    for dx in (-1, 1):
        for dy in (-1, 1):
            cx, cy = x + dx * d * .207107, y + dy * d * .207107
            p.append(rot(box(d * .414214, cy - d * .207107, cy + d * .207107,
                             z0, z1, mat, g, cx), 45, [8 + cx, cy, (z0 + z1) / 2], "z"))
    inset_ends(p, 1)
    for e in p:
        e["profile"] = True  # Already faceted; never round its component boxes again.
    return p


def tube(d, y, z0, z1, mat="metal", g="body", x=0):
    """Eight actual walls around an empty bore, in the native cuboid format."""
    t = min(.12, d * .14)
    p = []
    for sign in (1, -1):
        p.extend([box(d * .414214 + t, y + sign * (d / 2 - t / 2) - t / 2,
                      y + sign * (d / 2 - t / 2) + t / 2, z0, z1, mat, g, x),
                  box(t, y - d * .207107, y + d * .207107, z0, z1, mat, g,
                      x + sign * (d / 2 - t / 2))])
    for sx in (-1, 1):
        for sy in (-1, 1):
            cx = x + sx * (d * .353553 - t * .353553)
            cy = y + sy * (d * .353553 - t * .353553)
            p.append(rot(box(d * .414214 + t, cy - t / 2, cy + t / 2,
                             z0, z1, mat, g, cx), -45 * sx * sy,
                         [8 + cx, cy, (z0 + z1) / 2], "z"))
    inset_ends(p, 2)
    for e in p:
        e["profile"] = True
        e["bore_wall"] = (8 + x, y, z0 + .025)
    return p


def side(p, x, y, z, length, height, mat="black", g="body"):
    p.append(box(.06, y, y + height, z, z + length, mat, g, x))


def drum(d, y, z, x0, x1, mat, g="mag"):
    """An octagonal drum with its axis across the gun (AA-12 side profile)."""
    out = prism(d, y, x0, x1, mat, g)
    for e in out:
        e["f"] = [8 + e["f"][2], e["f"][1], z + e["f"][0] - 8]
        e["t"] = [8 + e["t"][2], e["t"][1], z + e["t"][0] - 8]
        if "r" in e:
            ox, oy, oz = e["r"]["origin"]
            e["r"] = dict(e["r"], origin=[8 + oz, oy, z + ox - 8], axis="x")
    return out


def pin(p, x, y, z, g="body", d=.28):
    # Recessed screw heads with a dark slot, rather than bright painted dots.
    side(p, x, y, z, d, d, "steel", g)
    side(p, x + (.035 if x > 0 else -.035), y + d * .43, z + .03, d - .06, d * .14, "black", g)


def grooves(p, x, y, z, count, step, height, g="body", mat="black"):
    for i in range(count):
        side(p, x, y, z + i * step, .10, height, mat, g)


def port(p, x, y, z, length=2.4, height=.75, g="body"):
    side(p, x, y, z, length, height, "black", g)
    side(p, x + .04, y, z, length, .09, "steel", g)
    side(p, x + .04, y + height - .09, z, length, .09, "metal", g)


def rail(p, y, z0, z1, w=1.3, g="body"):
    p.append(box(w * .7, y, y + .12, z0, z1, "black", g))
    for i in range(int((z1 - z0) / .8)):
        z = z0 + i * .8
        p.append(box(w, y + .12, y + .30, z, z + .32, "metal", g))


def ribs(p, w, y0, y1, z0, count, spacing, mat="black", g="body"):
    for i in range(count):
        p.append(box(w, y0, y1, z0 + i * spacing, z0 + i * spacing + .16, mat, g))


def ring(p, w, y, z, mat="steel", g="body"):
    p.extend(tube(w, y, z, z + .2, mat, g))


def hollow_handguard(p, index, ribs_count, mat):
    """Solid lower furniture with a narrow upper vent band, not a skeletal cage."""
    old = p.pop(index)
    x0, y0, z0 = old["f"]
    x1, y1, z1 = old["t"]
    width, cx = x1 - x0, (x0 + x1) / 2 - 8
    vent_bottom = y1 - .35 - min(.85, (y1 - y0) * .35)
    p.extend([box(width, y0, vent_bottom, z0, z1, mat, x=cx),
              box(width, y1 - .35, y1, z0, z1, mat, x=cx)])
    step = (z1 - z0 - .3) / ribs_count
    for i in range(ribs_count + 1):
        z = z0 + i * step
        p.append(box(width, vent_bottom, y1 - .35, z, min(z + .28, z1), mat, x=cx))
    p.extend(prism(.65, (y0 + y1) / 2 + .2, z0, z1, "metal", x=cx))


def glock(p):
    # Squared polymer dust cover, slide flats, rear cocking cuts, extractor.
    p.extend([box(1.4, 7.2, 7.55, 8.8, 12.1, "black"),
              box(.18, 5.85, 6.5, 13.35, 13.65, "black", x=-.94),
              box(.28, 8.25, 8.5, 13.8, 15.3, "steel", x=-.95),
              box(.15, 7.1, 7.5, 13, 13.7, "metal", x=.9)])
    for x in (-.93, .93):
        grooves(p, x, 8.35, 14.25, 6, .38, 1.25, "bolt")
        pin(p, x, 7.45, 12.5)
        pin(p, x, 7.4, 14.2)
        grooves(p, x, 3.4, 14.6, 5, .4, 2.7, mat="metal")
    port(p, .94, 8.7, 11.6, 2.1, .9, "bolt")
    p.append(box(.12, 5.8, 6.7, 12.6, 12.8, "red"))  # trigger safety blade
    ring(p, .85, 9, 7.55, "steel")
    for e in p:
        if e["g"] == "body" and e["f"][1] == 5 and e["t"][1] == 5.4:
            e["t"][2] = 15.0  # Close the guard against the now-angled grip.
    for e in p:
        if e["g"] == "mag" or (e["g"] == "body" and e["f"][2] >= 14 and e["t"][1] <= 7):
            rot(e, -22.5, [8, 7, 14])


def deagle(p):
    # The fixed polygonal barrel is NOT part of the cycling slide.
    p[0:1] = [box(2.1, 8, 10.4, 11.2, 17, "silver", "bolt"),
              box(1.65, 8.2, 10.4, 6, 11.2, "silver"),
              box(1.1, 10.4, 10.65, 6.1, 11.1, "steel")]
    p.extend([box(1.3, 7.1, 8.1, 6.6, 11.8, "silver"),
              box(.5, 9.6, 10.8, 16.8, 17.5, "metal", "bolt"),
              box(.22, 8.5, 9.3, 15.4, 16.4, "black", "bolt", x=-1.08)])
    for x in (-1.08, 1.08):
        grooves(p, x, 8.25, 14.2, 6, .4, 1.15, "bolt")
        pin(p, x, 4.2, 15.4)
        pin(p, x, 6.3, 14.8)
        side(p, x, 3.4, 14.8, 1.8, 2.5, "black")
    port(p, 1.08, 9, 11.4, 2, .85, "bolt")
    rail(p, 10.65, 6.2, 10.6, .85)
    ring(p, .85, 9, 5.95, "black")
    for e in p:
        if e["g"] == "body" and e["f"][1] == 5 and e["t"][1] == 5.4:
            e["t"][2] = 15.0
    for e in p:
        if e["g"] == "mag" or (e["g"] == "body" and e["f"][2] >= 14 and e["t"][1] <= 7):
            rot(e, -22.5, [8, 7, 14])


def uzi(p):
    p.extend([box(2.5, 10.4, 10.65, 8, 17.8, "metal"),
              box(1.9, 6.3, 7, 8.2, 11.3, "black"),
              box(.7, 3.7, 4, 12.4, 14.8, "metal"),
              box(.4, 6.2, 6.8, 13.2, 13.8, "black", x=-1.06),
              box(.4, 7.8, 8.1, 18, 22, "steel", "stock", x=-.65),
              box(.4, 7.8, 8.1, 18, 22, "steel", "stock", x=.65),
              box(1.8, 5.9, 8.2, 21.7, 22.3, "metal", "stock")])
    ring(p, 1.7, 8.8, 7.6)
    port(p, 1.24, 8.2, 10, 3, 1.35)
    for x in (-1.25, 1.25):
        pin(p, x, 7.5, 16.5)
        grooves(p, x, 7.25, 8.6, 6, .4, 1.5)
    for x in (-.75, .75):
        grooves(p, x, -1.1, 13, 3, .45, 3.5, "mag", "metal")
    for x in (-.6, .6):
        p.append(box(.2, 10.5, 11.9, 8.4, 9.2, "metal", "sight", x))


def mp5(p):
    # The cocking tube lies on the barrel and runs straight into the receiver.
    p.extend(prism(1.3, 9.6, -3.6, 6.3, "metal"))
    side(p, -.66, 9.75, -1.6, 5.7, .3)
    p.extend([box(.75, 8.5, 9.3, -3.5, -2.7, "metal"),
              box(.95, 8.05, 8.95, -1.9, 6.2, "metal")])
    # Closed polymer handguard, narrower along its top and bottom edges.
    p.extend([box(2.7, 7.45, 8.75, -1.9, 6.1, "black"),
              box(2.3, 8.75, 9.25, -1.9, 6.1, "black"),
              box(2.2, 6.8, 7.45, -1.9, 6.1, "black"),
              box(2.5, 7.0, 9.1, -2.1, -1.75, "metal")])
    for x in (-1.35, 1.35):
        for y in (7.65, 8.05, 8.45):
            side(p, x, y, -1.3, 6.8, .12, "metal")
    # Hooded post on its own foot, clamped to the front of the tube.
    p.extend([box(.95, 10.1, 10.65, -3.5, -2.1, "metal", "sight"),
              box(.6, 10.65, 11.3, -3.2, -2.3, "metal", "sight"),
              box(.16, 11.2, 12, -2.8, -2.64, "steel", "sight")])
    p.extend(tube(1.7, 12, -3.0, -2.45, "metal", "sight"))
    # Low rotary diopter instead of two bare posts.
    p.extend([box(1.5, 9.95, 10.5, 14.4, 16.6, "metal", "sight"),
              box(1.15, 10.5, 11.35, 14.8, 16, "black", "sight")])
    p.extend(tube(1.6, 12, 14.9, 15.7, "black", "sight"))
    for x in (-.68, .68):
        p.append(box(.2, 10.6, 11.2, 15.1, 15.7, "steel", "sight", x))
    # Chamfered shoulders turn the pressed receiver into a rounded tube.
    for x in (-.75, .75):
        p.append(rot(box(.49, 9.08, 9.57, 6, 17, "metal", x=x), 45, [8 + x, 9.325, 11.5], "z"))
    port(p, 1.13, 8.2, 10, 3.5, 1.0)
    p.extend([box(.24, 7.35, 8.3, 13.6, 14, "steel", x=-1.06),
              box(1.1, 5.9, 6.4, 11.3, 11.7, "metal")])
    for x in (-1.12, 1.12):
        for z in (6.7, 16.2):
            pin(p, x, 7.75, z)
    for x in (-.97, .97):
        pin(p, x, 6.9, 12)
    # Magazine: two pressed ribs that follow the curve, and a floor plate.
    mags = [e for e in p if e["g"] == "mag"]
    for e in mags:
        for x in (-.66, .66):
            grooves(p, x, e["f"][1] + .3, e["f"][2] + .6, 2, .8, .6, "mag", "metal")
    low = mags[-1]
    p.append(box(1.5, low["f"][1] - .25, low["f"][1] + .05, low["f"][2] - .1, low["t"][2] + .1, "metal", "mag"))
    # Fixed stock: straight top line, belly falling evenly towards the butt.
    for i in range(28):
        z = 18.7 + i * .25
        p.append(box(1.6, 6.9 - .075 * i, 9.3 - .01 * i, z, z + .27, "black", "stock"))
    p.extend([box(1.1, 9, 9.65, 18.7, 25.6, "black", "stock"),
              box(1.8, 4.7, 9.7, 25.6, 26, "metal", "stock")])
    for x in (-.81, .81):
        side(p, x, 7.4, 19.6, 4.6, .9, "metal", "stock")


def p90(p):
    # Two real through-holes in the moulded lower shell.
    p[0:1] = [box(2.8, 8.0, 10, 4, 22, "black"),
              box(2.8, 5.4, 8, 4, 5.5, "black"),
              box(2.8, 5.4, 8, 8.5, 10.6, "black"),
              box(2.8, 5.4, 8, 14.0, 22, "black"),
              box(2.6, 4.9, 5.4, 5, 14.5, "black")]
    # Smoked amber magazine, transverse cartridges visible through its top.
    for e in p:
        if e["g"] == "mag" and e["m"] == "brass":
            e["m"] = "tan"
    for z in (6.6, 7.5, 8.4, 9.3, 10.2, 11.1, 12, 12.9, 13.8, 14.7, 15.6, 16.5, 17.4, 18.3, 19.2):
        p.append(box(1.55, 11.105, 11.16, z, z + .38, "brass", "mag"))
    for z0, z1 in ((5.5, 8.5), (10.6, 14.0)):
        for z in (z0, z1):
            for y in (5.4, 8.0):
                p.append(rot(box(2.8, y - .35, y + .35, z - .35, z + .35, "black"),
                             45, [8, y, z], "x"))
    for x in (-1.43, 1.43):
        pin(p, x, 8.4, 5.5)
        pin(p, x, 6, 20.5)
        side(p, x, 6.6, 16.6, 3.5, .6, "metal")
    p.append(box(1.9, 4.6, 10.2, 23.8, 24.1, "metal", "stock"))
    ring(p, 1.3, 8.1, -.9, "steel")


def ak74(p):
    hollow_handguard(p, 2, 4, "wood")
    for x in (-1.24, 1.24):
        for z in (6.5, 7.3, 15.4, 16.2):
            pin(p, x, 7.5, z, d=.22)
        side(p, x, 9.65, 8.6, 7.7, .15, "metal")
    port(p, 1.25, 8.7, 9.8, 3, .65)
    p.extend([box(.15, 7.9, 8.15, 10.8, 15.7, "steel", x=1.28),
              box(.2, 7.7, 8.15, 15.3, 15.8, "metal", x=1.3),
              box(.8, 6.4, 7.1, 10.4, 11, "metal")])
    for e in list(p):
        if e["g"] == "mag":
            z, y = e["f"][2], e["f"][1]
            for x in (-.79, .79):
                grooves(p, x, y + .15, z + .3, 3, .7, e["t"][1] - y - .3, "mag", "metal")
    ring(p, 1.35, 8.5, -6.8)
    p.append(box(1.2, 9.7, 10.4, -7.8, -7.3, "metal", "sight"))
    ribs(p, 2.08, 5, 9, 26.3, 3, .45, "black", "stock")
    for x in (-.48, .48):
        p.append(box(.15, 10.3, 11.7, -7.8, -7.3, "metal", "sight", x))


def m4a1(p):
    p[:] = [e for e in p if not (e["g"] == "sight" and e["f"][2] == -2.6)]
    for sign in (-1, 1):
        p.append(rot(box(.25, 10, 11.9, -2.6, -1.8, "black", "sight", sign * .8),
                     sign * 22.5, [8 + sign * .8, 10, -2.2], "z"))
    p.append(box(.18, 11.8, 12.6, -2.6, -1.8, "metal", "sight"))
    ribs(p, 2.8, 7.05, 10.05, -1.8, 12, .7, "black")
    rail(p, 10.5, -.8, 16.4)
    port(p, 1.14, 8.6, 9, 3.3, .8)
    p.extend([box(.5, 8.1, 8.65, 13.8, 15, "black", x=1.3),
              rot(box(.7, 8.5, 9.7, 13.1, 14, "metal", x=1.3), -22.5, [9.3, 9.1, 13.5], "z"),
              box(.25, 7.4, 8.2, 13.2, 13.6, "steel", x=-1.15),
              box(.5, 7.8, 8.2, 10.6, 11.2, "metal", x=1.2)])
    for x in (-1.15, 1.15):
        for z in (7.3, 12, 16):
            pin(p, x, 7.4, z)
    for x in (-.78, .78):
        grooves(p, x, 1.9, 7.8, 3, .7, 1.9, "mag", "black")
        grooves(p, x, 4.2, 8.3, 3, .7, 2.4, "mag", "black")
    ribs(p, 2.15, 6, 10, 26.5, 3, .4, "metal", "stock")
    ring(p, 1.2, 8.5, -4.4)


def aug(p):
    # Bridge both raised receiver posts; also remains when an optic is replaced.
    # The original sight starts between the posts, not directly over either one.
    p.append(box(1.2, 11.25, 11.4, 9, 15, "metal"))
    port(p, 1.34, 8.1, 18.5, 3.6, 1.2)
    for x in (-1.34, 1.34):
        pin(p, x, 7.1, 24.4)
        pin(p, x, 7.7, 13.2)
        side(p, x, 8.2, 8.4, 6.0, .18, "metal")
    for x in (-.84, .84):
        for y in (2.1, 3, 3.9, 4.8, 5.7):
            side(p, x, y, 18.6, 2.1, .13, "metal", "mag")
    ribs(p, 1.52, 3.4, 7.1, 4.6, 4, .38, "metal")
    ring(p, 1.1, 8.5, -.8)
    p.extend([box(.35, 8.9, 10, 8.2, 8.6, "black", x=-1.6),
              box(2.0, 8.8, 9.55, 2.3, 3.8, "metal"),
              box(.7, 9.4, 9.8, 2.3, 3.8, "black", x=1),
              box(1.45, 6.2, 6.5, 20.5, 22, "black")])
    ribs(p, 2.75, 5.3, 10.1, 26.6, 3, .35, "metal", "stock")


def scar(p):
    rail(p, 11, .1, 16.5)
    for x in (-1.24, 1.24):
        grooves(p, x, 8.6, .7, 6, .7, 1.1)
        side(p, x, 9.5, 5.8, 7.8, .4, "black")
        for z in (4.8, 14, 16):
            pin(p, x, 7.8, z)
    port(p, 1.25, 8.5, 9.5, 3.7, .9)
    p.extend([box(2.65, 7.5, 10.2, 17, 17.6, "black", "stock"),
              box(1.8, 10, 10.65, 21, 25.5, "tan", "stock"),
              box(.22, 7.1, 7.8, 13.8, 14.4, "black", x=-1.25)])
    for x in (-.85, .85):
        grooves(p, x, 2.6, 8.1, 4, .75, 4.1, "mag", "black")
    rail(p, 6.4, .1, 5.5)
    p.append(box(.7, 6.5, 6.9, .1, 5.5, "black"))
    p.append(box(.6, 6.8, 7.3, 12.4, 12.9, "metal"))


def m249(p):
    hollow_handguard(p, 2, 4, "olive")
    # Hinged feed cover, belt links, quick-change handle and gas regulator.
    rail(p, 11.2, 8.5, 15.4)
    # Join the front sight tower and off-axis barrel handle to the gas tube.
    p.append(box(.7, 9.5, 11.3, -.1, 1.1, "metal"))
    p.append(box(.5, 9.4, 9.7, -10.5, -10, "metal"))
    p.append(box(2.6, 10.15, 10.4, 1.2, 2.3, "metal"))
    p.extend([box(.35, 10.2, 12.8, 1.3, 1.8, "metal", x=1.1),
              box(1.8, 12.5, 12.9, 1.3, 2.2, "black", x=1.8),
              box(.35, 8.6, 10.6, 5.3, 5.7, "steel", x=-1.7),
              box(3.8, 9.5, 9.8, 5.2, 7.2, "metal")])
    for z in (8.7, 9.25, 9.8, 10.35):
        p.append(box(2.5, 7.45, 7.8, z, z + .33, "brass", "mag", x=-1.15))
        p.append(box(.6, 7.4, 7.9, z + .13, z + .23, "metal", "mag", x=-1.2))
    for x in (-1.45, 1.45):
        pin(p, x, 8, 17.6)
        pin(p, x, 9.1, 6.5)
    port(p, 1.45, 8.3, 12.5, 3.6, 1.1)
    ring(p, 1.65, 9, -7)
    p.extend([box(.8, 3.6, 3.9, -8.2, -7.4, "black", x=-1.3),
              box(.8, 3.6, 3.9, -8.2, -7.4, "black", x=1.3)])


def m870(p):
    ribs(p, 2.6, 6.55, 8.95, -2.8, 11, .6, "wood", "pump")
    port(p, 1.14, 8, 9.8, 4.2, 1.1)
    for x in (-1.15, 1.15):
        pin(p, x, 7.4, 12.8)
        pin(p, x, 7.3, 15.2)
    ring(p, 1.3, 7.8, -8.8, "steel")
    p.extend([box(.45, 7.9, 9.2, -8.6, -8.2, "metal"),
              box(.7, 6.4, 6.9, 16, 16.4, "black"),
              box(.25, 7.1, 7.5, 14, 15.2, "metal", x=-1.2),
              box(.7, 5.3, 5.7, 22.7, 23.3, "steel", "stock")])
    ribs(p, 2.24, 4.7, 8.9, 27.4, 3, .25, "metal", "stock")


def aa12(p):
    # A real rounded drum rather than the old rectangular ammunition box.
    p[:] = [e for e in p if e["g"] != "mag"]
    p.extend(drum(5.8, 3.9, 9, -1.9, 1.9, "metal"))
    p.extend(drum(4.9, 3.9, 9, -2.05, -1.9, "black"))
    p.extend(drum(1.0, 3.9, 9, -2.2, -2.05, "steel"))
    p.append(box(2.0, 5.8, 6.8, 7.5, 10, "metal", "mag"))
    port(p, 1.44, 8.3, 11.2, 4, 1.4)
    for x in (-1.44, 1.44):
        for z in (5.2, 18.5, 21):
            pin(p, x, 7.4, z)
        grooves(p, x, 8.1, 4.7, 6, .65, 2.0)
    ribs(p, 2.3, 7.55, 10.45, -1.7, 7, .75)
    p.append(box(.8, 11.2, 11.8, 16.1, 17.1, "black", "bolt"))


def svd(p):
    hollow_handguard(p, 1, 6, "wood")
    p.append(box(.5, 8.8, 9.1, -11, -10.4, "metal"))
    for z in (10, 15):
        p.append(box(.9, 9.55, 10.5, z, z + 1, "metal", "sight"))
    port(p, 1.15, 8.4, 10, 3.5, .9)
    p.extend([box(.22, 7.8, 8.1, 11, 16.1, "steel", x=1.18),
              box(1.55, 9.4, 9.8, 20.4, 25.7, "black", "stock"),
              box(1.95, 4.8, 9.6, 28.8, 29, "black", "stock")])
    for x in (-1.15, 1.15):
        pin(p, x, 7.5, 6.7)
        pin(p, x, 7.5, 16.1)
    for x in (-.74, .74):
        grooves(p, x, 3.9, 8, 4, .6, 2.7, "mag")
    ring(p, 1.35, 8.5, -7.5)
    ribs(p, 1.4, 7.75, 9.25, -15.8, 4, .45, "metal")


def awp(p):
    # Open thumbhole, metal chassis screws, adjustable cheekpiece and bolt shroud.
    p[0]["f"][2] = -1.4  # Fore-end reaches the bipod pivot; no floating support.
    for z in (9, 15):
        p.append(box(.9, 10.3, 10.7, z, z + 1, "metal", "sight"))
    p.extend([box(2.2, 9.6, 10.1, 21, 26.6, "olive", "stock"),
              box(.7, 8.2, 8.8, 18, 19.7, "metal"),
              box(.8, 6.0, 6.4, 11.4, 12.2, "black"),
              box(.8, 3.3, 3.6, -1.3, -.4, "black", x=-1.3),
              box(.8, 3.3, 3.6, -1.3, -.4, "black", x=1.3)])
    port(p, .95, 9.4, 10.2, 4.5, .8)
    p.extend(prism(.85, 9.2, 15.5, 16.4, "black", "bolt", x=2.8))
    for x in (-1.44, 1.44):
        for z in (3.3, 7.5, 17.8):
            pin(p, x, 7.2, z, d=.38)
        grooves(p, x, 6.5, 3.6, 4, .8, 1.0, mat="metal")
    for x in (-.79, .79):
        side(p, x, 4.6, 8.7, 2.4, .15, "steel", "mag")
    ring(p, 1.2, 9.4, -13.8)
    ribs(p, 2.94, 3.8, 9.6, 28.3, 3, .4, "metal", "stock")


def m82(p):
    # Slotted rectangular muzzle brake and perforated receiver shroud.
    p[0:1] = [box(2.8, 6.8, 10.6, 3, 10, "metal"), box(2.8, 6.8, 10.6, 10, 22, "metal")]
    hollow_handguard(p, 0, 6, "metal")
    p.append(box(.9, 9.7, 10.75, -.5, .5, "metal", "sight"))
    for z in (10, 16):
        p.append(box(.9, 10.5, 11.1, z, z + 1, "metal", "sight"))
    p[:] = [e for e in p if not (e["f"][2] == -15.5 and e["t"][2] == -12)]
    p.extend([box(3.2, 8.2, 8.55, -15.5, -12, "metal"),
              box(3.2, 9.85, 10.2, -15.5, -12, "metal"),
              box(1.0, 8.55, 9.85, -15.5, -12, "metal")])
    for x in (-1.3, 1.3):
        for z in (-15.4, -13.8, -12.3):
            p.append(box(.6, 8.55, 9.85, z, z + .25, "metal", x=x))
    for x in (-1.44, 1.44):
        grooves(p, x, 8.7, 3.6, 7, .9, 1.25)
        for z in (4, 18.5, 21):
            pin(p, x, 7.2, z)
    port(p, 1.45, 8.1, 13, 4.0, 1.4)
    rail(p, 10.6, 3.5, 21)
    p.extend([box(.35, 10.7, 12.5, 4.8, 5.2, "metal", x=-1.1),
              box(.35, 10.7, 12.5, 7, 7.4, "metal", x=-1.1),
              box(.55, 12.2, 12.6, 4.8, 7.4, "black", x=-1.1),
              box(2.3, 10.8, 11.2, 23, 26.5, "black", "stock")])
    for x in (-1.04, 1.04):
        grooves(p, x, 2.2, 8.2, 4, .85, 4.1, "mag")
    ribs(p, 1.5, 8.4, 10.0, -11.5, 8, 1.1, "metal")


def rpg7(p):
    # PG-7 style ogive, forward booster neck, insulated heatshield and venturi.
    p[:] = [e for e in p if e["g"] != "mag"]
    p.pop(0)
    p.extend(prism(2.2, 8.7, -4, 22, "olive"))
    for d, z0, z1 in ((.5, -15.5, -14.8), (1.1, -14.8, -13.8),
                      (2.0, -13.8, -12.4), (3.1, -12.4, -10.5),
                      (3.4, -10.5, -8), (2.8, -8, -6.3), (1.5, -6.3, -4)):
        p.extend(prism(d, 8.7, z0, z1, "olive", "mag"))
    # Replace the square end cap with the stepped bell of the exhaust.
    p[:] = [e for e in p if not (e["f"][2] == 25 and e["t"][2] == 27)]
    for d, z in ((2.9, 24.5), (3.3, 25.3), (3.8, 26.1)):
        p.extend(prism(d, 8.7, z, z + .8, "metal"))
    p.append(box(2.6, 7.7, 9.7, 26.91, 26.96, "black"))
    ribs(p, 2.78, 7.25, 10.15, 7.2, 10, .75, "wood")
    for x in (-1.4, 1.4):
        pin(p, x, 8, 7.4)
        pin(p, x, 8, 14.1)
    p.extend([box(.35, 8.1, 9.2, 9.6, 10.2, "metal", x=1.2),
              box(.35, 7.2, 7.8, 10.1, 11.1, "steel", x=1.2)])


def m32(p):
    p[:] = [e for e in p if e["g"] != "mag"]
    p.pop(0)
    # Axis follows the top chamber of the six-shot cylinder.
    p.extend(tube(2.6, 9.78, -6, 5, "metal"))
    p.append(box(1.7, 6.3, 8.6, -.9, 1.3, "black"))
    p.extend(prism(5.8, 8, 5.3, 12.6, "metal", "mag"))
    # Six chambers arranged around the cylinder axis, not a textured square.
    for i in range(6):
        a = i * math.tau / 6
        x, y = 1.78 * math.sin(a), 8 + 1.78 * math.cos(a)
        p.extend(prism(1.25, y, 5.12, 5.32, "black", "mag", x))
        p.append(box(.4, y - .2, y + .2, 5.06, 5.12, "brass", "mag", x))
    p.extend([box(.35, 7.2, 9.8, 12.6, 13.1, "steel", x=-2),
              box(.35, 7.2, 7.6, 5, 13.1, "steel", x=-2),
              box(.9, 9.5, 10, 13.5, 14.2, "steel", x=-1.15)])
    rail(p, 11.4, 1.2, 7.0)
    ribs(p, 1.7, 3.1, 6.3, -.8, 4, .45)
    for x in (-1, 1):
        pin(p, x, 7.4, 15.8)
        pin(p, x, 8.7, 18)
    ribs(p, 2.08, 5.5, 9.9, 26, 3, .3)


DETAILS = dict(glock17=glock, deagle=deagle, uzi=uzi, mp5=mp5, p90=p90,
               ak74=ak74, m4a1=m4a1, aug=aug, scar=scar, m249=m249,
               m870=m870, aa12=aa12, svd=svd, awp=awp, m82=m82, rpg7=rpg7, m32=m32)


def apply(guns):
    for n, (name, gun) in enumerate(guns.items()):
        p = gun["parts"]
        DETAILS[name](p)
        # Hollow only the mouth, keeping a closed dark breech further inside.
        # The rocket is intentionally solid; M32 already has its large open tube.
        if name not in ("rpg7", "m32"):
            candidates = [e for e in p if e["g"] == "body" and not e.get("profile")
                          and abs(e["f"][2] - gun["muzzle"]) < .01
                          and e["t"][1] - e["f"][1] > .65
                          and e["t"][0] - e["f"][0] <= 2.2]
            for e in candidates:
                p.remove(e)
                w, h, length = (e["t"][i] - e["f"][i] for i in range(3))
                y, x = (e["f"][1] + e["t"][1]) / 2, (e["f"][0] + e["t"][0]) / 2 - 8
                mouth = min(.8, length)
                p.extend(tube(min(w, h), y, e["f"][2], e["f"][2] + mouth, e["m"], x=x))
                d = min(w, h) * .75
                p.append(box(d, y - d / 2, y + d / 2,
                             e["f"][2] + mouth - .02, e["f"][2] + mouth - .01, "black", x=x))
                if length > mouth:
                    p.extend(prism(min(w, h), y, e["f"][2] + mouth, e["t"][2], e["m"], x=x))
        # Round the long exposed barrels (not receivers, stocks or rails).
        for e in list(p):
            w, h, length = (e["t"][i] - e["f"][i] for i in range(3))
            if not e.get("profile") and e["g"] == "body" and e["m"] in ("metal", "black") and .65 <= w <= 1.5 and .65 <= h <= 1.7 and length > 4:
                p.remove(e)
                p.extend(prism(min(w, h), (e["f"][1] + e["t"][1]) / 2,
                               e["f"][2], e["t"][2], e["m"], x=(e["f"][0] + e["t"][0]) / 2 - 8))
            elif name in ("svd", "awp", "m82") and e["g"] == "sight" and w > 1.2 and .9 < w / h < 1.1:
                p.remove(e)
                p.extend(prism(w, (e["f"][1] + e["t"][1]) / 2,
                               e["f"][2], e["t"][2], e["m"], "sight"))
        # Small engraved receiver plates: calibre / fictional serial, no brands.
        bodies = [e for e in p if e["g"] in ("body", "bolt") and e["t"][2] - e["f"][2] >= 4 and e["t"][1] - e["f"][1] >= 1.5]
        plate_base = max(bodies, key=lambda e: e["t"][2] - e["f"][2])
        x0, y0, z0 = plate_base["f"]
        x1, y1, z1 = plate_base["t"]
        for sign, edge in ((-1, x0 - .025), (1, x1 + .025)):
            plate = box(.025, y0 + .25, y0 + .75, z0 + .6, min(z0 + 4.6, z1 - .2),
                        "metal", plate_base["g"], edge - 8)
            plate["marking"] = n
            p.append(plate)
        separate_faces(p)
        for e in p:
            e["gun_material"] = True
        if name in ("glock17", "deagle"):
            # The grip leans back, so the magazine well, the hands and the magazine's path lean with it.
            gun["rake"] = -22.5
            gun["mag"], gun["support"] = raked(gun, gun["mag"]), raked(gun, gun["support"])
    return guns
