#!/usr/bin/env python3
"""Tiles screenshots whose name contains a word into one small JPEG and prints it as base64."""
import base64
import io
import os
import sys

from PIL import Image, ImageDraw

folder, word = sys.argv[1], sys.argv[2]
# the marker in front of every line of the output, so that several sheets can share a log
mark = sys.argv[3] if len(sys.argv) > 3 else "SHEET:"
names = sorted((f for f in os.listdir(folder) if word in f), key=lambda f: f[f.index(word):])
if names:
    w = int(sys.argv[4]) if len(sys.argv) > 4 else 320
    h, columns = w * 9 // 16, 4 if w <= 320 else 2
    sheet = Image.new("RGB", (w * columns, h * ((len(names) + columns - 1) // columns)), "white")
    for i, name in enumerate(names):
        tile = Image.open(os.path.join(folder, name)).convert("RGB").resize((w, h))
        ImageDraw.Draw(tile).text((4, 4), name[name.index(word):-4], fill=(255, 255, 0))
        sheet.paste(tile, ((i % columns) * w, (i // columns) * h))
    buffer = io.BytesIO()
    sheet.save(buffer, "JPEG", quality=62)
    data = base64.b64encode(buffer.getvalue()).decode()
    for i in range(0, len(data), 3000):
        print(mark + data[i:i + 3000])
