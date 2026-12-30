#!/usr/bin/env python3
"""Builds every sound of the mod into tools/sounds/*.ogg from public-domain (CC0) recordings.

The results are committed, so this only has to be run again to change a sound:

    python3 gen_sounds.py <ffsl_dir> <sidekick_dir> <smokeem_dir>

  ffsl_dir      a flat folder with the raw takes (X_4.wav, C_11.wav, ...) from the "Free Firearm Sound Library"
                by Ben Jaszczak and others (github.com/buddingmonkey/FreeFirearmsSFXLibrary, CC0)
  sidekick_dir  a clone of github.com/blkpanfa/sidekick-sounds (single shots cut from the same library, CC0)
  smokeem_dir   a clone of github.com/mrellcrane/smokeem (CC0 effects from OpenGameArt)

gen_assets.py copies the results into the mod and writes sounds.json.
"""
import os
import subprocess
import sys
import tempfile
import wave

import numpy as np
from scipy.ndimage import maximum_filter1d, uniform_filter1d
from scipy.signal import butter, fftconvolve, sosfilt

SR = 44100
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "sounds")
FFSL = SIDEKICK = SMOKEEM = ""

# ------------------------------------------------------------------ building blocks


def load(file, rate=1.0):
    """Mono float audio; rate > 1 plays faster and higher, < 1 slower and deeper."""
    filters = "aresample=%d" % SR
    if rate != 1.0:
        filters += ",asetrate=%d,aresample=%d" % (round(SR * rate), SR)
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", file, "-ac", "1", "-af", filters, "-f", "f32le", "-"],
                         capture_output=True, check=True).stdout
    return np.frombuffer(raw, np.float32).astype(np.float64)


def t(seconds):
    return np.arange(int(SR * seconds)) / SR


def noise(n, seed):
    return np.random.default_rng(seed).uniform(-1, 1, n)


def filt(x, kind, freq, order=2):
    return sosfilt(butter(order, freq, kind, fs=SR, output="sos"), x)


def norm(x, peak=1.0):
    return x * (peak / max(1e-9, np.max(np.abs(x))))


def fade(x, fade_in=0.002, fade_out=0.05):
    x = x.copy()
    a, b = min(len(x), int(SR * fade_in)), min(len(x), int(SR * fade_out))
    x[:a] *= np.linspace(0, 1, a)
    x[len(x) - b:] *= np.linspace(1, 0, b) ** 1.6
    return x


def mix(*layers):
    """layers: (signal, gain, offset seconds)"""
    n = max(int(SR * off) + len(x) for x, gain, off in layers)
    out = np.zeros(n)
    for x, gain, off in layers:
        i = int(SR * off)
        out[i:i + len(x)] += x * gain
    return out


def onset(x, rel=0.08):
    hit = np.flatnonzero(np.abs(x) > np.max(np.abs(x)) * rel)
    return max(0, hit[0] - int(SR * 0.004)) if len(hit) else 0


def save(name, x, peak=0.95):
    x = norm(x, peak)
    with tempfile.TemporaryDirectory() as tmp:
        wav = os.path.join(tmp, "a.wav")
        with wave.open(wav, "wb") as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(SR)
            w.writeframes((np.clip(x, -1, 1) * 32767).astype(np.int16).tobytes())
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-c:a", "libvorbis", "-q:a", "4",
                        "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact",
                        os.path.join(OUT, name + ".ogg")], check=True)


# ------------------------------------------------------------------ gunshots


def thump(freq, seconds, decay):
    x = t(seconds)
    f = freq * (0.55 + 0.45 * np.exp(-x * 18))
    return np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-x * decay) * np.minimum(1, x * 400)


def body_boost(x, amount=0.35):
    """Parallel compression: lifts the body and tail of a shot without flattening the crack."""
    # centred window: the gain must not lag behind the crack
    env = uniform_filter1d(maximum_filter1d(np.abs(x), int(SR * .03)), int(SR * .03)) + 1e-9
    gain = np.minimum(6.0, (np.max(env) / env) ** amount)
    return x * gain


def near_shot(file, rate, length, bass, drive):
    x = load(file, rate)
    x = x[onset(x):][:int(SR * length)]
    x = norm(filt(x, "highpass", 35))
    x = x + bass * filt(x, "lowpass", 180)
    x = body_boost(norm(x))
    # saturate so the shot is loud and punchy instead of a single thin click
    x = np.tanh(norm(x) * drive) / np.tanh(drive)
    return fade(x, 0.001, min(0.4, length * 0.45))


def far_shot(file, rate, length, cutoff):
    x = load(file, rate)
    x = x[onset(x):][:int(SR * length)]
    x = filt(x, "lowpass", cutoff)
    x = norm(x + 0.8 * filt(x, "lowpass", 220))
    x = np.tanh(x * 2.0)
    return fade(x, 0.006, length * 0.5)


def sidekick(kind, weapon, dist, i):
    return os.path.join(SIDEKICK, "gun", kind, "%s-%s-shot%d.flac" % (weapon, dist, i))


# gun -> (folder, recording, near takes, mid takes, pitch, bass, drive, near length, far length)
GUNS = {
    "glock17": ("pistol", "walther-ppq", [1, 2, 3], [1, 2], 1.0, 0.5, 2.4, 0.8, 1.3),
    "deagle": ("pistol", "1911-45", [1, 2], [1, 2], 0.82, 1.3, 3.0, 1.2, 1.7),
    "uzi": ("automatic", "carl-gustav-m45", [1, 2, 3], [1, 2], 1.04, 0.5, 2.4, 0.6, 1.2),
    "mp5": ("automatic", "carl-gustav-m45", [3, 1, 2], [3, 1], 1.14, 0.3, 2.2, 0.55, 1.1),
    "p90": ("automatic", "ppsh", [1, 2, 3, 4], [1, 2], 1.1, 0.3, 2.2, 0.55, 1.1),
    "ak74": ("automatic", "ak-47", [1, 2, 3, 4], [1, 2], 1.02, 0.8, 2.6, 0.9, 1.8),
    "m4a1": ("rifle", "ar-15", [1, 2], [1, 2], 1.04, 0.5, 2.6, 0.85, 1.7),
    "aug": ("rifle", "ar-15", [2, 1], [2, 1], 0.94, 0.8, 2.4, 0.85, 1.7),
    "scar": ("rifle", "sks", [1, 2, 3], [1, 2], 0.86, 1.1, 2.8, 1.1, 2.0),
    "m249": ("rifle", "sks", [4, 5, 2], [2, 3], 0.92, 1.0, 3.0, 0.8, 2.0),
    "m870": ("shotgun", "model-12", [1, 2], [1, 2], 0.9, 1.3, 3.0, 1.3, 2.0),
    "aa12": ("shotgun", "nova", [1, 2], [1, 2], 0.95, 1.0, 3.0, 0.8, 1.6),
    "svd": ("rifle", "mosin-nagant", [1, 2, 3, 4], [1, 2], 0.98, 0.8, 2.6, 1.6, 2.4),
    "awp": ("rifle", "tikka", [1, 2], [1, 2], 0.86, 1.2, 3.0, 2.2, 2.8),
    "m82": ("rifle", "springfield-1917-3006", [1, 2], [1, 2], 0.68, 1.6, 3.6, 2.4, 3.2),
}


def shots():
    for gun, (folder, weapon, near, far, rate, bass, drive, near_len, far_len) in GUNS.items():
        for n, take in enumerate(near, 1):
            x = near_shot(sidekick(folder, weapon, "near", take), rate * (1 + 0.012 * (n % 3 - 1)), near_len, bass, drive)
            if gun == "m82":
                x = mix((x, 1, 0), (thump(75, 0.8, 7), 0.7, 0))
            save("%s_shot%d" % (gun, n), x)
        for n, take in enumerate(far, 1):
            save("%s_far%d" % (gun, n), far_shot(sidekick(folder, weapon, "mid", take), rate, far_len, 2600), 0.85)

    # the grenade launcher: a hollow "thoomp", and the rocket: ignition and roar
    for n in (1, 2):
        base = load(sidekick("shotgun", "mossberg", "near", n), 0.55)
        base = filt(base[onset(base):][:int(SR * 0.45)], "lowpass", 900, 3)
        x = mix((norm(base), 0.8, 0), (thump(110, 0.45, 11), 1.0, 0), (norm(filt(noise(int(SR * .25), n), "bandpass", [250, 900]) * np.exp(-t(.25) * 18)), 0.35, 0.01))
        save("m32_shot%d" % n, fade(x, 0.001, 0.2))
        save("m32_far%d" % n, fade(filt(x, "lowpass", 700), 0.008, 0.25), 0.8)

        roar_t = t(1.5)
        roar = filt(noise(len(roar_t), 30 + n), "bandpass", [120, 2600]) * np.exp(-roar_t * 2.2) * np.minimum(1, roar_t * 30)
        boom = load(os.path.join(SMOKEEM, "boom-%d.wav" % n), 0.85)
        launch = load(os.path.join(SMOKEEM, "launch.wav"))
        x = mix((norm(boom), 0.8, 0), (norm(launch), 0.8, 0.02), (norm(roar), 0.55, 0.03), (thump(65, 0.7, 6), 0.8, 0))
        x = np.tanh(norm(x) * 2.2)
        save("rpg7_shot%d" % n, fade(x, 0.001, 0.5))
        save("rpg7_far%d" % n, fade(filt(x, "lowpass", 900), 0.01, 0.7), 0.8)


def reverb_tail(source, seconds, decay, cutoff, echoes, seed, predelay):
    """Only the reflections of a shot: what comes back from the surroundings."""
    ir = noise(int(SR * seconds), seed) * np.exp(-t(seconds) * decay) * 0.12
    for delay, gain in echoes:
        i = int(SR * delay)
        # smeared over a few hundredths of a second: walls and trees, not a second shot
        burst = noise(int(SR * .14), seed + i) * np.exp(-t(.14) * 28) * np.minimum(1, t(.14) * 60)
        burst = burst[:max(0, len(ir) - i)]
        ir[i:i + len(burst)] += burst * gain * 0.4
    wet = fftconvolve(source, filt(ir, "lowpass", cutoff))
    wet = np.concatenate([np.zeros(int(SR * predelay)), wet])
    wet = filt(wet, "highpass", 70)
    return fade(np.tanh(norm(wet) * 1.4), 0.004, seconds * 0.45)


def tails():
    for n in (1, 2):
        light = load(sidekick("pistol", "1911-45", "near", n))
        light = norm(light[onset(light):][:int(SR * .09)])
        heavy = load(sidekick("rifle", "springfield-1917-3006", "near", n), 0.85)
        heavy = norm(heavy[onset(heavy):][:int(SR * .18)])
        save("tail_out_light%d" % n, reverb_tail(light, 1.5, 3.2, 2400, [(0.11, .9), (0.29, .55), (0.55, .3)], 50 + n, 0.04), 0.8)
        save("tail_out_heavy%d" % n, reverb_tail(heavy, 2.8, 1.7, 1700, [(0.17, 1.0), (0.43, .7), (0.86, .45), (1.4, .25)], 60 + n, 0.06), 0.9)
        save("tail_in_light%d" % n, reverb_tail(light, 0.55, 8, 4800, [(0.012, 1.0), (0.031, .7), (0.052, .55)], 70 + n, 0.012), 0.75)
        save("tail_in_heavy%d" % n, reverb_tail(heavy, 0.95, 5, 3600, [(0.018, 1.0), (0.044, .8), (0.083, .6), (0.13, .4)], 80 + n, 0.015), 0.85)


# ------------------------------------------------------------------ mechanisms


def take(name, which=0, rate=1.0, pre=0.012, post=0.12, maxlen=0.7):
    """One take out of a raw recording: the which-th burst of sound in it."""
    x = load(os.path.join(FFSL, name + ".wav"))
    h = 441
    n = len(x) // h
    env = np.abs(x[:n * h]).reshape(n, h).max(1)
    active = np.flatnonzero(env > env.max() * 0.07)
    groups = []
    for i in active:
        if groups and (i - groups[-1][1]) * h < SR * 0.18:
            groups[-1][1] = i
        else:
            groups.append([i, i])
    loud = [g for g in groups if env[g[0]:g[1] + 1].max() > env.max() * 0.25] or groups
    a, b = loud[min(which, len(loud) - 1)]
    start = max(0, a * h - int(SR * pre))
    end = min(len(x), (b + 1) * h + int(SR * post))
    cut = filt(x[start:end], "highpass", 90)[:int(SR * maxlen)]
    cut = fade(norm(cut), 0.003, min(0.08, len(cut) / SR * 0.4))
    if rate != 1.0:
        cut = np.interp(np.arange(0, len(cut) - 1, rate), np.arange(len(cut)), cut)
    return cut


def mech():
    T = take
    families = {
        "pistol": dict(mag_out=T("X_5"), mag_in=T("X_4"), bolt_back=T("X_6"), bolt_fwd=T("X_16"), dry=T("X_19")),
        "deagle": dict(mag_out=mix((T("A_9", rate=.7), .25, 0), (T("A_5", rate=.92), 1, .02)), mag_in=T("A_4", rate=.92),
                       bolt_back=T("A_6", rate=.9), bolt_fwd=T("A_9", rate=.88), dry=T("A_19", rate=.92)),
        "uzi": dict(mag_out=T("G_9"), mag_in=T("G_8"), bolt_back=T("G_2", 0), bolt_fwd=T("G_2", 1), dry=T("G_3")),
        "smg": dict(mag_out=T("P_7", rate=1.05), mag_in=T("P_6", rate=1.05), bolt_back=T("P_0", 1, rate=1.08),
                    bolt_fwd=T("P_0", 2, rate=1.12), dry=T("P_1", rate=1.1)),
        "ak": dict(mag_out=T("C_11"), mag_in=mix((T("C_10"), 1, 0), (T("C_13", rate=.8), .2, .09)),
                   bolt_back=T("C_12", 0), bolt_fwd=T("C_13"), dry=T("C_7")),
        "ar": dict(mag_out=T("D_5"), mag_in=T("D_4"), bolt_back=T("D_9"), bolt_fwd=T("D_11"), dry=T("D_16")),
        "lmg": dict(mag_out=T("N_11", rate=.82), mag_in=T("N_10", rate=.8), bolt_back=T("C_12", 1, rate=.85),
                    bolt_fwd=T("C_13", rate=.82), dry=T("C_7", rate=.85)),
        "pump": dict(bolt_back=T("K_4", 0), bolt_fwd=T("K_5"), dry=T("K_7"), shell=T("H_7", rate=1.05, maxlen=.55),
                     mag_out=T("K_13", 1), mag_in=T("K_4", 1)),
        "autoshotgun": dict(mag_out=T("N_11", rate=.9), mag_in=T("N_10", rate=.9), bolt_back=T("C_12", 0, rate=.9),
                            bolt_fwd=T("C_13", rate=.9), dry=T("O_8")),
        "bolt": dict(mag_out=T("W_5"), mag_in=T("W_4"), bolt_back=mix((T("W_6", 1), .8, 0), (T("W_9", 0), 1, .1)),
                     bolt_fwd=mix((T("W_12", 0), 1, 0), (T("W_6", 0), .8, .2)), dry=T("W_13")),
        "heavy": dict(mag_out=T("N_11", rate=.7), mag_in=T("N_10", rate=.68), bolt_back=T("B_3", rate=.75),
                      bolt_fwd=T("B_5", rate=.75), dry=T("M_10", rate=.8)),
        "launcher": dict(mag_out=mix((T("V_9", maxlen=.6), .5, 0), (T("S_0", rate=.7), 1, .05)),
                         mag_in=mix((T("S_1", rate=.65), 1, 0), (T("V_10", rate=.8), .6, .03)),
                         bolt_back=T("B_3", rate=.8), bolt_fwd=T("S_1", rate=.75), dry=T("S_1", rate=1.1),
                         shell=mix((T("H_7", rate=.72), 1, 0), (thump(160, .12, 30), .25, .12))),
        "rocket": dict(mag_out=T("B_1", rate=.7), mag_in=mix((T("H_7", rate=.6, maxlen=.8), 1, 0), (T("B_6", rate=.7), .7, .42)),
                       bolt_back=T("B_6", rate=.75), bolt_fwd=T("B_6", rate=1.0), dry=T("M_10")),
    }
    for family, sounds in families.items():
        for action, x in sounds.items():
            save("%s_%s" % (family, action), x, 0.9)


# ------------------------------------------------------------------ small things: casings, bullets, gear, explosions


def ping(freqs, seconds, decay, seed):
    x = t(seconds)
    out = sum(np.sin(2 * np.pi * f * x + seed * k) * np.exp(-x * decay * (1 + .35 * k)) / (1 + .5 * k) for k, f in enumerate(freqs))
    return out + filt(noise(len(x), seed), "highpass", 3000) * np.exp(-x * 500) * .8


def extras():
    for n in (1, 2, 3):
        rng = np.random.default_rng(100 + n)
        base = 3300 + 350 * n
        bounces = []
        at, gain = 0.0, 1.0
        for b in range(4):
            bounces.append((ping([base * rng.uniform(.97, 1.03), base * 1.58, base * 2.31], .14, 38, n * 7 + b), gain, at))
            at += 0.16 * 0.62 ** b * rng.uniform(.85, 1.15)
            gain *= 0.55
        save("casing%d" % n, fade(mix(*bounces), 0.001, 0.03), 0.55)

        hull, at, gain = [], 0.0, 1.0
        for b in range(3):
            x = t(.09)
            body = np.sin(2 * np.pi * (620 + 60 * n) * x) * np.exp(-x * 55) + filt(noise(len(x), b + 9 * n), "bandpass", [900, 3500]) * np.exp(-x * 90)
            hull.append((body, gain, at))
            at += 0.19 * 0.6 ** b
            gain *= 0.5
        save("hull%d" % n, fade(mix(*hull), 0.001, 0.03), 0.55)

        # a bullet passing close by: the supersonic crack and a short falling whizz
        x = t(.32)
        crack = filt(noise(len(x), 200 + n), "highpass", 1800) * np.exp(-x * 140)
        f = (2600 + 500 * n) * np.exp(-x * 4.5)
        whizz = np.sin(2 * np.pi * np.cumsum(f) / SR) * 0.35 + filt(noise(len(x), 210 + n), "bandpass", [1500, 5000]) * 0.6
        whizz *= np.exp(-((x - .07) / .055) ** 2)
        save("flyby%d" % n, fade(mix((crack, 1.2, 0), (whizz, .55, 0)), 0.001, 0.08), 0.8)

        # ricochet: the hit and a wobbling whine that drops in pitch
        x = t(.55)
        f = (3900 - 500 * n) * np.exp(-x * (1.6 + .3 * n))
        whine = np.sin(2 * np.pi * np.cumsum(f * (1 + .035 * np.sin(2 * np.pi * (26 + 7 * n) * x))) / SR)
        whine *= np.exp(-x * 7) * np.minimum(1, x * 200)
        hit = ping([1900 + 260 * n, 3700, 5200], .12, 55, 220 + n)
        save("ricochet%d" % n, fade(mix((hit, .8, 0), (whine, .5, .008)), 0.001, 0.1), 0.7)

    for n in (1, 2):
        boom = load(os.path.join(SMOKEEM, "boom-%d.wav" % n), 0.72 + 0.06 * n)
        boom = boom[onset(boom):]
        x = t(2.4)
        rumble = filt(noise(len(x), 300 + n), "lowpass", 260) * np.exp(-x * 2.0) * np.minimum(1, x * 60)
        debris = np.zeros(len(x))
        rng = np.random.default_rng(310 + n)
        for _ in range(70):
            at = int(SR * (0.12 + rng.exponential(0.42)))
            piece = noise(int(SR * .02), int(rng.integers(1 << 30))) * np.exp(-t(.02) * 260) * rng.uniform(.2, 1)
            if at + len(piece) < len(debris):
                debris[at:at + len(piece)] += piece
        debris = filt(debris, "bandpass", [700, 6000]) * np.exp(-x * 1.3)
        blast = filt(noise(len(x), 320 + n), "lowpass", 5000) * np.exp(-x * 14)
        body = mix((norm(boom), 1.0, 0), (norm(blast), 0.8, 0), (thump(58, 1.3, 3.2), 1.0, 0), (norm(rumble), 0.6, 0.02))
        near = mix((np.tanh(norm(body) * 3.0), 1.0, 0), (norm(debris), 0.28, 0))
        save("explosion%d" % n, fade(near, 0.001, 0.8))
        far = reverb_tail(norm(body[:int(SR * .5)]), 2.6, 1.6, 650, [(0.0, 3.0), (0.22, 1.0), (0.6, .6), (1.1, .35)], 330 + n, 0.0)
        save("explosion_far%d" % n, mix((norm(filt(body, "lowpass", 380)), .7, 0), (far, .8, .03)), 0.9)

    swap = load(os.path.join(SMOKEEM, "swap.wav"))
    save("draw1", fade(mix((norm(swap), 1, 0), (take("A_30") if os.path.exists(os.path.join(FFSL, "A_30.wav")) else take("D_16", rate=1.3), .5, .16)), .002, .05), 0.6)
    save("draw2", fade(mix((norm(swap), .9, 0), (take("X_6", rate=1.25, maxlen=.25), .45, .12)), .002, .05), 0.6)
    save("pin", mix((take("A_19", rate=1.35), 1, 0), (ping([4100, 6300, 8200], .35, 11, 5), .5, .07)), 0.7)

    x = t(3)
    hiss = filt(noise(len(x), 40), "highpass", 2500) * np.minimum(1, x * 8) * np.minimum(1, (3 - x))
    hiss *= 1 + .2 * np.sin(2 * np.pi * 7 * x)
    save("hiss", hiss, 0.45)
    x = t(.5)
    save("nvg", np.sin(2 * np.pi * (900 * x + 2400 * x * x)) * np.exp(-x * 5), 0.35)


def devices():
    """Mines, C4, the sapper's work and the gas mask, all synthesised:

        python3 gen_sounds.py --devices
    """
    def beep(freq, seconds, decay=8.0, second=0.3):
        x = t(seconds)
        return (np.sin(2 * np.pi * freq * x) + second * np.sin(4 * np.pi * freq * x)) * np.exp(-x * decay)

    def click(seed, body=2600, decay=260):
        x = t(.05)
        return (filt(noise(len(x), seed), "highpass", 2000) * np.exp(-x * decay)
                + .6 * np.sin(2 * np.pi * body * x) * np.exp(-x * 120))

    save("mine_arm", fade(mix((click(401), 1, 0), (click(402, 1800), .8, .09)), .001, .02), 0.55)
    save("mine_trigger", fade(mix((click(403, 1500, 180), 1, 0), (click(404, 3200), 1, .07),
                                  (beep(2100, .22, 14), .5, .08)), .001, .04), 0.8)
    save("detector", fade(beep(1450, .09, 22), .002, .02), 0.5)
    save("c4_beep", fade(beep(2350, .12, 12, .15), .002, .02), 0.6)
    ratchet = [(click(410 + i, 1900 + 180 * i, 320), 1 - .12 * i, .045 * i) for i in range(4)]
    save("defuse_step", fade(mix(*ratchet), .001, .02), 0.55)
    save("defuse_ok", fade(mix((beep(880, .18, 9), 1, 0), (beep(1320, .3, 7), 1, .12), (click(420), .8, .4)),
                           .002, .06), 0.6)
    x = t(.4)
    buzz = np.sign(np.sin(2 * np.pi * 150 * x)) * (.6 + .4 * np.sin(2 * np.pi * 18 * x))
    save("defuse_fail", fade(filt(buzz, "lowpass", 1800), .003, .08), 0.5)
    x = t(.55)
    rubber = filt(noise(len(x), 430), "bandpass", [300, 2200]) * np.exp(-((x - .12) / .07) ** 2)
    breath = filt(noise(len(x), 431), "bandpass", [500, 1600]) * np.exp(-((x - .38) / .09) ** 2)
    save("mask_on", fade(mix((norm(rubber), 1, 0), (norm(breath), .55, 0), (click(432, 900), .7, .2)), .002, .05), 0.55)
    x = t(1.8)
    f = 500 + 1900 * (1 - np.exp(-x * 3))
    whistle = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-x * 1.7) * .5
    spray = filt(noise(len(x), 440), "bandpass", [1500, 7000]) * np.exp(-x * 1.4) * np.minimum(1, x * 40)
    pop = filt(noise(len(x), 441), "lowpass", 900) * np.exp(-x * 30)
    save("flare", fade(mix((whistle, .8, 0), (norm(spray), .5, 0), (norm(pop), 1, 0)), .001, .3), 0.8)


def suppressed():
    """Muffled reports, made from the shots already in the folder, so no recordings are needed:

        python3 gen_sounds.py --suppressed
    """
    for name in sorted(os.listdir(OUT)):
        stem = name[:-4]
        if "_shot" not in stem:
            continue
        gun, n = stem.split("_shot")
        shot = load(os.path.join(OUT, name))
        # what a suppressor leaves: a short dull thud, the hiss of gas and the clatter of the action
        x = shot[:int(SR * 0.34)]
        x = norm(filt(filt(x, "lowpass", 1500, 3), "highpass", 110)) * np.exp(-t(len(x) / SR)[:len(x)] * 17)
        seed = sum(map(ord, stem))
        hiss = filt(noise(int(SR * .16), seed), "bandpass", [1200, 6000]) * np.exp(-t(.16) * 34) * np.minimum(1, t(.16) * 900)
        click = filt(shot[:int(SR * 0.02)], "highpass", 2500)
        out = mix((x, 1.0, 0), (norm(hiss), 0.42, 0.002), (norm(click), 0.22, 0.028), (thump(95, 0.12, 34), 0.5, 0))
        save("%s_suppressed%s" % (gun, n), fade(out, 0.001, 0.06), 0.55)


if __name__ == "__main__":
    if sys.argv[1:] == ["--devices"]:
        devices()
        sys.exit()
    if sys.argv[1:] == ["--suppressed"]:
        suppressed()
        sys.exit()
    FFSL, SIDEKICK, SMOKEEM = sys.argv[1], sys.argv[2], os.path.join(sys.argv[3], "src/audio/samples")
    os.makedirs(OUT, exist_ok=True)
    for name in os.listdir(OUT):
        if name.endswith(".ogg"):
            os.remove(os.path.join(OUT, name))
    shots()
    tails()
    mech()
    extras()
    suppressed()
    print(len(os.listdir(OUT)), "sounds")
