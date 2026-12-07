"""Per-tier tooltip sprites (Loot Tint, design/rarity/rarity-A-loot-tint.png) recoloured from vanilla's tooltip sprites.
Writes assets/backrooms/textures/gui/sprites/tooltip/rarity_<tier>_{background,frame}.png (+ .mcmeta)."""
import os, sys, shutil
sys.path.insert(0, os.path.join(os.path.dirname(__file__), '..', 'design', 'tools'))
from assets import ASSETS
from PIL import Image

TIERS = {'uncommon': (0x5E, 0xD8, 0x4E), 'rare': (0x45, 0x9C, 0xFF), 'epic': (0xB2, 0x5B, 0xFF),
         'legendary': (0xFF, 0x9B, 0x1C), 'mythical': (0xFF, 0x36, 0x6A)}
SRC = os.path.join(ASSETS, 'textures/gui/sprites/tooltip')
DST = os.path.join(os.path.dirname(__file__), '..', 'src/main/resources/assets/backrooms/textures/gui/sprites/tooltip')
def mul(c, k): return tuple(min(255, int(v * k)) for v in c)
def lerp(a, b, t): return tuple(int(round(x + (y - x) * t)) for x, y in zip(a, b))
os.makedirs(DST, exist_ok=True)
bg = Image.open(f'{SRC}/background.png').convert('RGBA'); fr = Image.open(f'{SRC}/frame.png').convert('RGBA')
for i, (name, c) in enumerate(TIERS.items(), start=1):
    b = bg.copy(); p = b.load()
    for y in range(b.height):
        for x in range(b.width):
            if p[x, y][3]: p[x, y] = (14, 12, 12, 242)
    b.save(f'{DST}/rarity_{name}_background.png')
    f = fr.copy(); q = f.load()
    for y in range(f.height):
        for x in range(f.width):
            if q[x, y][3]: q[x, y] = lerp(c, mul(c, 0.35), (y - 9) / 81) + (230,)
    if i >= 4:  # corner studs for legendary and mythical
        for x, y in [(9, 9), (90, 9), (9, 90), (90, 90)]: q[x, y] = mul(c, 1.25) + (255,)
    f.save(f'{DST}/rarity_{name}_frame.png')
    for part in ('background', 'frame'):
        shutil.copy(f'{SRC}/{part}.png.mcmeta', f'{DST}/rarity_{name}_{part}.png.mcmeta')
print('ok')
