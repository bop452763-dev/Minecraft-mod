#!/usr/bin/env python3
"""Reproducible soft cloud sprites; run without regenerating models, recipes or other assets."""
from pathlib import Path
import math
import random
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
TEXTURES = ROOT / "src/main/resources/assets/warfare/textures/particle"


def smooth(t):
    t = np.clip(t, 0, 1)
    return t * t * (3 - 2 * t)


def sprites():
    result = []
    y, x = np.mgrid[-1:1:64j, -1:1:64j]
    for variant in range(4):
        rng = random.Random(7300 + variant)
        density = 0.85 * np.exp(-(x * x + y * y) / 0.38)
        for lobe in range(7):
            angle = lobe * math.tau / 7 + rng.uniform(-0.18, 0.18)
            distance = rng.uniform(0.31, 0.49)
            cx, cy = math.cos(angle) * distance, math.sin(angle) * distance
            width = rng.uniform(0.10, 0.19)
            density += 0.44 * np.exp(-((x - cx) ** 2 + (y - cy) ** 2) / width)
        # Fully transparent atlas border, with a broad soft edge rather than diamond cutouts.
        border = smooth((1 - np.maximum(np.abs(x), np.abs(y))) / 0.18)
        alpha = smooth((density - 0.10) / 0.91) * border
        detail = (np.sin(x * 11 + variant) * np.cos(y * 9 - variant)
                  + 0.4 * np.sin(x * 23 - y * 17)) * 3
        shade = np.clip(237 - y * 7 + detail, 0, 255).astype(np.uint8)
        rgba = np.stack([shade, shade, shade, np.rint(alpha * 255).astype(np.uint8)], axis=-1)
        result.append(Image.fromarray(rgba, "RGBA"))
    return result


if __name__ == "__main__":
    TEXTURES.mkdir(parents=True, exist_ok=True)
    for variant, image in enumerate(sprites()):
        image.save(TEXTURES / f"smoke_{variant}.png")
