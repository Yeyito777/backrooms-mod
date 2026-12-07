#!/usr/bin/env python3
import sys, glob, os
from PIL import Image, ImageDraw
suf, out = sys.argv[1], sys.argv[2]
files = sorted(glob.glob(f"renders/*_{suf}.png"))
S = 260; cols = 5
sh = Image.new("RGB", (cols * S, ((len(files) + cols - 1) // cols) * S))
for i, f in enumerate(files):
    im = Image.open(f).convert("RGB").resize((S, S)); d = ImageDraw.Draw(im)
    d.text((6, 6), os.path.basename(f)[:-len(suf) - 5], fill=(255, 255, 0))
    sh.paste(im, ((i % cols) * S, (i // cols) * S))
sh.save(out)
