#!/usr/bin/env python3
import sys
from PIL import Image, ImageDraw
out, names = sys.argv[1], sys.argv[2:]
s = Image.new("RGB", (1920, 1080 if len(names) > 2 else 540))
for i, k in enumerate(names):
    im = Image.open(f"shots/{k}.png").resize((960, 540)); ImageDraw.Draw(im).text((8, 8), k, fill=(255, 255, 0))
    s.paste(im, ((i % 2) * 960, (i // 2) * 540))
s.save(out)
