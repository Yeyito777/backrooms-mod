#!/usr/bin/env python3
"""Contact sheet: first frame (and a later frame for animations) of each named texture, upscaled, on grey."""
import sys
from PIL import Image
T, out, names = sys.argv[1], sys.argv[2], sys.argv[3:]
S = 160
sheet = Image.new("RGB", (len(names) * (S + 6), 2 * S + 6), (60, 60, 60))
for i, n in enumerate(names):
    im = Image.open(f"{T}/{n}.png").convert("RGBA")
    w = im.width
    frames = im.height // w
    for row, fi in enumerate([0, min(frames - 1, frames // 2)]):
        fr = im.crop((0, fi * w, w, fi * w + w)).resize((S, S), Image.NEAREST)
        bg = Image.new("RGBA", (S, S), (60, 60, 60, 255)); bg.alpha_composite(fr)
        sheet.paste(bg.convert("RGB"), (i * (S + 6), row * (S + 6)))
sheet.save(out)
