#!/usr/bin/env python3
"""Draws the first person guns without starting the game, to check where the hands and sleeves end up.

Repeats the placement maths of GunRenderer.java and the reload keyframes of GunAnim.java, so keep them in step.
    python3 preview.py OUT.png [gun ...]
"""
import math
import os
import re
import sys

import numpy as np
from PIL import Image, ImageDraw

import gen_assets
import gen_attach
import gen_guns

W, H = 480, 270
FOCAL = (H / 2) / math.tan(math.radians(35))
GUNS = gen_guns.build()
# The right and left elbows, in blocks from the camera, as in GunRenderer.
ELBOWS = ((0.78, -0.85, -0.55), (-0.65, -0.7, -0.65))
SPECS = {m.group(1): [a.strip() for a in m.group(2).split(",")] for m in re.finditer(
    r'\("(\w+)", (AmmoType[^)]*)\)', open(os.path.join(os.path.dirname(os.path.abspath(__file__)),
    "../src/main/java/dev/warfare/item/GunSpec.java"), encoding="utf-8").read())}
RELOAD = {name: int(a[6]) for name, a in SPECS.items()}  # ticks
BOLT_ACTION = {name: int(a[14]) for name, a in SPECS.items() if int(a[14])}
PER_SHELL = ("m870", "m32")
X, Y, Z = gen_assets.BASE


def clamp(v):
    return max(0.0, min(1.0, v))


def smooth(u):
    u = clamp(u)
    return u * u * (3 - 2 * u)


def window(p, a, b):
    return smooth((p - a) / (b - a))


def linear(p, a, b):
    return clamp((p - a) / (b - a))


def bump(p, a, b):
    return 0 if p <= a or p >= b else math.sin(math.pi * (p - a) / (b - a))


def mix(a, b, t):
    return a + (b - a) * t


def vec(*v):
    return np.array(v, dtype=float)


def anim(name, g, p, ammo_empty=True):
    """The offsets of one frame of a reload, as GunAnim works them out."""
    f = {k: vec(0, 0, 0) for k in ("mag", "bolt", "pump", "rhand", "lhand", "shell")}
    f.update(tilt=0.0, mag_shown=True, shell_shown=False, pitch=0.0, roll=0.0, lift=0.0, reload=0.0)
    if p is None:
        return f
    support, mag, bolt, grip = vec(*g["support"]), vec(*g["mag"]), vec(*g["bolt"]), vec(*g["grip"])
    length = RELOAD.get(name, 50)
    tick = p * length
    pistol = g["pistol"] and name != "uzi"
    stop = length * 0.88
    up = min(1.0, 0.2 * tick) if tick < stop or name in PER_SHELL else max(0.0, min(1.0, 0.2 * stop) - 0.2 * (tick - stop))
    f["reload"] = 1.0 if name in PER_SHELL else smooth(up)
    if name in PER_SHELL:
        port = vec(*gen_assets.SHELLS[name][0])
        start = vec(-1.5, -9, -4)
        into = window(p, 0.05, 0.55)
        f["shell"] = start * (1 - into) + vec(0, 0, 1.5 * window(p, 0.5, 0.6))
        f["shell_shown"] = p < 0.58
        away = window(p, 0.66, 1.0)
        hand = port - support + vec(0, -1.6, 0) + start * max(1 - into, away)
        hand += vec(0, 1.2 * bump(p, 0.54, 0.68), 1.5 * (window(p, 0.5, 0.6) - window(p, 0.66, 0.8)))
        f["lhand"] = hand
        return f
    if name == "rpg7":
        start, lined = vec(0, -9, -6), vec(0, 0, -5)
        f["mag"] = mix(start, lined, window(p, 0.18, 0.45)) if p < 0.45 else mix(lined, vec(0, 0, 0), window(p, 0.45, 0.62))
        f["mag_shown"] = p > 0.18
        at = mag - support + vec(0, -1.5, 4)
        if p < 0.18:
            f["lhand"] = mix(vec(0, 0, 0), at + start, window(p, 0.02, 0.18))
        else:
            f["lhand"] = mix(at + f["mag"], vec(0, 0, 0), window(p, 0.68, 0.95))
        return f
    top = name == "p90"
    direction = 1 if top else -1
    travel = 9 if g["pistol"] else 11
    if p < 0.14:
        out = 0
    elif p < 0.30:
        out = travel * linear(p, 0.14, 0.30) ** 2
    elif p < 0.44:
        out = travel + 4 * bump(p, 0.30, 0.44)
    elif p < 0.555:
        out = travel - (travel - 1.6) * (1 - (1 - linear(p, 0.44, 0.555)) ** 2)
    else:
        out = 1.6 * (1 - linear(p, 0.555, 0.59) ** 2)
    f["mag"][1] = direction * out
    f["tilt"] = -14 * (window(p, 0.14, 0.30) if p < 0.44 else 1 - window(p, 0.44, 0.56))
    f["mag_shown"] = p <= 0.31 or p >= 0.44
    f["pitch"] += 2 * bump(p, 0.13, 0.28) + 3.5 * bump(p, 0.555, 0.68)
    f["lift"] += 0.025 * bump(p, 0.555, 0.68)
    rest = vec(0, 0, 0)
    at_mag = mag - support + vec(0, 1.5 if top else -1.2 if g["pistol"] else -1.8, -6 if top else 0)
    at_bolt = bolt - support + vec(0, 0.3, 0)
    at_bolt[0] = min(g["bolt"][0], 8) - 0.8 - g["support"][0]
    cycle = BOLT_ACTION.get(name, 0)
    right_works_bolt = ammo_empty and cycle > 0
    if p < 0.13:
        f["lhand"] = mix(rest, at_mag, window(p, 0.01, 0.13))
    elif p < 0.60:
        f["lhand"] = at_mag + vec(0, direction * out, 0)
    elif p < 0.68:
        f["lhand"] = at_mag + vec(0, direction * 2.4 * bump(p, 0.60, 0.68), 0)
    elif not ammo_empty or right_works_bolt:
        f["lhand"] = mix(at_mag, rest, window(p, 0.68, 0.92))
    elif p < 0.76:
        f["lhand"] = mix(at_mag, at_bolt, window(p, 0.68, 0.76))
    else:
        pull = 1.2 * window(p, 0.76, 0.80) if pistol else g["cycle_move"] * window(p, 0.765, 0.82)
        f["lhand"] = mix(at_bolt + vec(0, 0, pull), rest, window(p, 0.82 if pistol else 0.86, 0.99))
    if not ammo_empty:
        return f
    if pistol:
        f["bolt"][2] = g["cycle_move"] * (1 - linear(p, 0.80, 0.825))
        f["pitch"] -= 3 * bump(p, 0.80, 0.9)
    else:
        f["bolt"][2] = g["cycle_move"] * (window(p, 0.765, 0.82) - linear(p, 0.845, 0.865))
        f["pitch"] -= 3 * bump(p, 0.85, 0.94)
    if right_works_bolt:
        reach = window(p, 0.64, 0.75) - window(p, 0.89, 0.99)
        to = bolt - grip + vec(0.6, -0.4, 0)
        f["rhand"] = to * reach + vec(0, 0, f["bolt"][2])
        f["roll"] += 7 * reach
    return f


def move(v):
    m = np.eye(4)
    m[:3, 3] = v
    return m


def turn(axis, degrees):
    c, s = math.cos(math.radians(degrees)), math.sin(math.radians(degrees))
    i, j = {"x": (1, 2), "y": (2, 0), "z": (0, 1)}[axis]
    m = np.eye(4)
    m[i, i] = m[j, j] = c
    m[i, j], m[j, i] = -s, s
    return m


def corners(e):
    """The eight corners of a box in model pixels, with its own rotation applied."""
    pts = np.array([[x, y, z] for x in (e["f"][0], e["t"][0]) for y in (e["f"][1], e["t"][1])
                    for z in (e["f"][2], e["t"][2])], dtype=float)
    if "r" in e:
        o = np.array(e["r"]["origin"], dtype=float)
        pts = (pts - o) @ turn(e["r"]["axis"], e["r"]["angle"])[:3, :3].T + o
    return pts


def apply(m, pts):
    return pts @ m[:3, :3].T + m[:3, 3]


FACES = ((0, 1, 3, 2, .62), (4, 6, 7, 5, .62), (0, 4, 5, 1, .5), (2, 3, 7, 6, 1.0), (0, 2, 6, 4, .8), (1, 5, 7, 3, .8))


def raster(img, depth, quad, colour):
    near = 0.05
    poly = []
    for i, a in enumerate(quad):
        b = quad[(i + 1) % len(quad)]
        if -a[2] >= near:
            poly.append(a)
        if (-a[2] >= near) != (-b[2] >= near):
            poly.append(a + (b - a) * ((-near - a[2]) / (b[2] - a[2])))
    if len(poly) < 3:
        return
    scr = [(W / 2 + FOCAL * v[0] / -v[2], H / 2 - FOCAL * v[1] / -v[2], 1 / -v[2]) for v in poly]
    for i in range(1, len(scr) - 1):
        (x0, y0, w0), (x1, y1, w1), (x2, y2, w2) = scr[0], scr[i], scr[i + 1]
        area = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0)
        if abs(area) < 1e-9:
            continue
        lx, hx = max(0, int(min(x0, x1, x2))), min(W, int(max(x0, x1, x2)) + 1)
        ly, hy = max(0, int(min(y0, y1, y2))), min(H, int(max(y0, y1, y2)) + 1)
        if lx >= hx or ly >= hy:
            continue
        ys, xs = np.mgrid[ly:hy, lx:hx] + 0.5
        u = ((xs - x0) * (y2 - y0) - (x2 - x0) * (ys - y0)) / area
        v = ((x1 - x0) * (ys - y0) - (xs - x0) * (y1 - y0)) / area
        z = w0 + u * (w1 - w0) + v * (w2 - w0)
        hit = (u >= 0) & (v >= 0) & (u + v <= 1) & (z > depth[ly:hy, lx:hx])
        depth[ly:hy, lx:hx][hit] = z[hit]
        img[ly:hy, lx:hx][hit] = colour


def render(name, p, label=None, aim=0.0, atts=(), inspect=0.0):
    """One frame: p is how far the reload is, or None for holding the gun."""
    g = GUNS[name]
    s, _ = gen_assets.hold(g)
    hand = vec(*gen_assets.gun_display(g)["firstperson_righthand"]["translation"]) / 16
    f = anim(name, g, p)
    reload = f["reload"]
    lifted = 0.4 if name in ("p90", "m249", "aa12") else 1.0
    slots = {gen_attach.ATTACHMENTS[a][0]: a for a in atts if gen_attach.fits(a, name)}
    offset = vec(*gen_assets.aim_offset(g))
    if "sight" in slots:
        offset[1] -= (gen_attach.MOUNTS[name][0][0] + gen_attach.EYE[slots["sight"]] - g["sight"]) * s / 16
    pose = (move(offset * aim)
            @ move((-0.2 * reload * lifted, 0.2 * reload * lifted, -0.06 * reload)) @ move((0, f["lift"], 0))
            @ move((-0.2 * inspect, 0.09 * inspect, -0.04 * inspect))
            @ move((X, Y, Z)) @ turn("x", reload * 8 + f["pitch"] + 3 * inspect)
            @ turn("z", reload * -22 + f["roll"] - 9 * inspect) @ turn("y", reload * 14 + 40 * inspect) @ move((-X, -Y, -Z)))
    img = np.zeros((H, W, 3), dtype=np.uint8)
    img[:H // 2], img[H // 2:] = (170, 200, 255), (90, 125, 60)
    depth = np.zeros((H, W))

    def draw(pts, material):
        base = np.array(gen_assets.MATS[material])
        for face in FACES:
            raster(img, depth, [pts[i] for i in face[:4]], (base * face[4]).astype(np.uint8))

    def local(pts, offset):
        return vec(X, Y, Z) + hand + s * (pts / 16 - 0.5) + offset * s / 16

    parts = gen_assets.gun_parts(name, g)
    for slot, att in slots.items():
        parts.pop(slot if slot in ("sight", "stock") else "", None)
        parts["att_" + slot] = gen_attach.geometry(att, name, g)
    for part, elements in list(parts.items()):
        if part == "att_magazine" and not f["mag_shown"]:
            continue
        if part == "sleeve" or part == "mag" and not f["mag_shown"] or part == "shell" and not f["shell_shown"]:
            continue
        offset = f.get("mag" if part == "att_magazine" else part, vec(0, 0, 0))
        for e in elements:
            pts = local(corners(e), offset)
            if part == "mag" and f["tilt"]:
                pivot = local(vec(*g["mag"])[None], vec(0, 0, 0))[0] + offset * s / 16
                pts = apply(move(pivot) @ turn("x", f["tilt"]) @ move(-pivot), pts)
            draw(apply(pose, pts), e["m"])

    to_gun = np.linalg.inv(pose)
    right_wrist, left_wrist = gen_assets.wrists(g)
    for wrist, elbow, offset in ((right_wrist, ELBOWS[0], f["rhand"]), (left_wrist, ELBOWS[1], f["lhand"])):
        start = local(vec(*wrist)[None], offset)[0]
        ahead = max(-0.7, min(0.0, s * offset[2] / 16) * 0.9)
        elbow = (elbow[0], elbow[1] + ahead * 0.8, elbow[2] + ahead)
        along = apply(to_gun, vec(*elbow)[None])[0] - start
        length = np.linalg.norm(along)
        d = along / length
        side = np.cross((0, 0, 1), d)
        cos = d[2]
        k = np.array([[0, -side[2], side[1]], [side[2], 0, -side[0]], [-side[1], side[0], 0]])
        rotation = np.eye(3) + k + k @ k / (1 + cos)
        for e in parts["sleeve"]:
            pts = (corners(e) / 16 - 0.5) * s * vec(1, 1, length / s)
            draw(apply(pose, pts @ rotation.T + start), e["m"])

    out = Image.fromarray(img)
    d = ImageDraw.Draw(out)
    d.line((W / 2 - 5, H / 2, W / 2 + 5, H / 2), fill=(255, 255, 255))
    d.line((W / 2, H / 2 - 5, W / 2, H / 2 + 5), fill=(255, 255, 255))
    d.rectangle((W * .77, H * .77, W - 2, H - 2), outline=(0, 0, 0))  # where the hint panel is
    d.text((4, 4), label or "%s %s" % (name, "idle" if p is None else "%.2f" % p), fill=(0, 0, 0))
    return out


def sheet(frames, columns=4):
    out = Image.new("RGB", (W * columns, H * ((len(frames) + columns - 1) // columns)), "white")
    for i, frame in enumerate(frames):
        out.paste(frame, ((i % columns) * W, (i // columns) * H))
    return out


if __name__ == "__main__":
    names = sys.argv[2:] or ["glock17", "ak74", "p90", "awp"]
    moments = (None, 0.2, 0.5, 0.75)
    sheet([render(n, p) for n in names for p in moments]).save(sys.argv[1])
