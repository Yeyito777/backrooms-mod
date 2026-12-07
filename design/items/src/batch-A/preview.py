#!/usr/bin/env python3
"""Quick preview: rows = scales (1,2,3,6), columns = sprites, on slot grey. preview.py OUT name|mc:name ..."""
import sys, os
from PIL import Image
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
VAN = os.path.expanduser('~/.cache/cube/vanilla/current/assets/minecraft/textures/item')
out, names = sys.argv[1], sys.argv[2:]
def load(n):
    p = os.path.join(VAN, n[3:] + '.png') if n.startswith('mc:') else os.path.join(ROOT, 'assets/backrooms/textures/item', n + '.png')
    return Image.open(p).convert('RGBA').crop((0, 0, 16, 16))
ims = [load(n) for n in names]
scales = [1, 2, 3, 6]
W = sum(0 for _ in ims) + len(ims) * (16 * 6 + 8) + 8
H = sum(16 * s + 8 for s in scales) + 8
sheet = Image.new('RGBA', (W, H), (198, 198, 198, 255))
y = 4
for s in scales:
    for i, im in enumerate(ims):
        x = 4 + i * (16 * 6 + 8)
        slot = Image.new('RGBA', (16 * s + 2, 16 * s + 2), (139, 139, 139, 255))
        slot.alpha_composite(im.resize((16 * s, 16 * s), Image.NEAREST), (1, 1))
        sheet.alpha_composite(slot, (x, y))
    y += 16 * s + 8
sheet.save(out)
