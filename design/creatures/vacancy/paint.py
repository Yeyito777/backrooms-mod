#!/usr/bin/env python3
"""Paints the Vacancy's texture (box UV from `cube entity faces backrooms:vacancy`).
Run: python3 paint.py  (writes textures/entity/vacancy/vacancy.png in the mod's resources).
The flaps' fronts are the Level 0 wallpaper itself (copied from textures/block/wallpaper.png) with a torn edge;
everything behind them is the room's inside: a dark wound and a red heart with a knot of vessels."""
import os, random
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, '../../../src/main/resources/assets/backrooms/textures')
OUT = os.path.join(RES, 'entity/vacancy/vacancy.png')
WALL = Image.open(os.path.join(RES, 'block/wallpaper.png')).convert('RGBA')

rnd = random.Random(7)
import json
TS = json.load(open(os.path.join(HERE, '../../../src/main/resources/assets/backrooms/cube/entity/vacancy.json')))['texture_size']
img = Image.new('RGBA', tuple(TS), (0, 0, 0, 0))

def rect(x, y, w, h, fn):
    for j in range(h):
        for i in range(w):
            c = fn(i, j, w, h)
            if c is not None:
                img.putpixel((x + i, y + j), tuple(c) + (255,) if len(c) == 3 else tuple(c))

PAPER_EDGE = [(0xdc, 0xcc, 0x92), (0xcf, 0xbe, 0x84)]       # torn fibre, paler than the print
BACKING = [(0x9c, 0x8e, 0x6c), (0x8e, 0x80, 0x60), (0xa8, 0x9a, 0x78)]   # the paper's glued back
STAIN = [(0x8a, 0x5a, 0x3a), (0x74, 0x40, 0x2c)]
WOUND = [(0x24, 0x0b, 0x0c), (0x30, 0x0e, 0x10), (0x3c, 0x12, 0x14)]
WET = (0x6a, 0x24, 0x26)
HEART = [(0x5e, 0x14, 0x18), (0x76, 0x1a, 0x1e), (0x8e, 0x24, 0x26), (0xa6, 0x34, 0x30)]
HI = (0xc0, 0x50, 0x48)
VEIN = [(0x46, 0x16, 0x2a), (0x58, 0x1e, 0x34)]
FAT = [(0xb8, 0x9a, 0x6c), (0xa4, 0x86, 0x5c)]

def wall(ox, oy):
    def f(i, j, w, h):
        return WALL.getpixel(((ox + i) % 16, (oy + j) % 16))[:3]
    return f

# faces from cube (needs the cube server on $CUBE_SOCKET): {(part, cube, face): (x, y, w, h)}
import subprocess
CUBE = os.environ.get('CUBE', os.path.expanduser('~/Workspace/exocortex/helper-tools/cube/cube'))
F = {}
for line in subprocess.run([CUBE, 'entity', 'faces', 'backrooms:vacancy'], capture_output=True, text=True).stdout.splitlines():
    p = line.split()
    if len(p) >= 7 and not line.startswith('#') and p[1].isdigit():
        F[(p[0], int(p[1]), p[2])] = tuple(int(v) for v in p[3:7])

def face(part, cube, name, fn):
    rect(*F[(part, cube, name)], fn)

def paper(i, j, w, h):
    return PAPER_EDGE[(i + j * 3) % 4 == 0]

# the blister's step by the hinge (3x24x2): wallpaper front, paper edges
face('flap_right', 0, 'front', wall(0, 4))
for n in ('right', 'top', 'bottom', 'left', 'back'):
    face('flap_right', 0, n, paper)
# the lip by the split (4x22x4): wallpaper on the front and the riser, the torn face stained where it meets the heart
def lip_front(i, j, w, h):
    if i == w - 1:
        return PAPER_EDGE[(j * 7) % 3 == 0]
    return WALL.getpixel(((3 + i) % 16, (5 + j) % 16))[:3]
face('flap_right', 1, 'front', lip_front)
face('flap_right', 1, 'right', wall(9, 5))
def torn(i, j, w, h):
    if i == 0:
        return PAPER_EDGE[j % 3 == 0]
    if i == w - 1:
        return WOUND[2] if j % 4 else WET
    return STAIN[(i + j) % 3 == 0] if rnd.random() < 0.7 else BACKING[j % 3]
face('flap_right', 1, 'left', torn)
for n in ('top', 'bottom', 'back'):
    face('flap_right', 1, n, paper)

# wound: near black red, a few wet glints low down where it runs
def wound(i, j, w, h):
    v = WOUND[(i * 7 + j * 3 + (i * j) % 5) % 3]
    if j > h * 0.55 and (i * 13 + j * 7) % 17 == 0:
        return WET
    return v
for n in ('front', 'right', 'left', 'back', 'top', 'bottom'):
    face('wound', 0, n, wound)

# heart (8x13x3): lit from above-left, a dark groove running down between the chambers, a vein over the top
def heart_front(i, j, w, h):
    shade = 2 - (j > h * 0.65) + (i < 3 and j < 6)
    c = HEART[max(0, min(3, shade))]
    if i == 4 + (j // 5) % 2 - (j > 9):
        c = HEART[0]
    if (i, j) in ((1, 2), (2, 1), (2, 3)):
        c = HI
    if j < 3 and i in (5, 6) and j != 1:
        c = VEIN[1]
    if j == 1 and i in (2, 3, 4, 5):
        c = FAT[0] if i < 5 else VEIN[0]
    return c
face('heart', 0, 'front', heart_front)
face('heart', 0, 'right', lambda i, j, w, h: HEART[1 + (j < 6)] if j % 4 else HEART[0])
face('heart', 0, 'left', lambda i, j, w, h: HEART[1] if j % 5 else HEART[0])
face('heart', 0, 'back', lambda i, j, w, h: HEART[0])
face('heart', 0, 'top', lambda i, j, w, h: FAT[(i + j) % 2] if j == 0 else HEART[2])
face('heart', 0, 'bottom', lambda i, j, w, h: HEART[0])
knot = lambda i, j, w, h: FAT[(i + j) % 2] if (i * 3 + j) % 4 == 0 else VEIN[(i + j) % 2]
stub = lambda i, j, w, h: VEIN[(i + j) % 2] if j else (0x2a, 0x0c, 0x14)
def apex(i, j, w, h):
    return HEART[0] if j == h - 1 or i in (0, w - 1) else HEART[1]
for n in ('front', 'right', 'left', 'back', 'top', 'bottom'):
    face('heart', 1, n, knot)
    face('heart', 2, n, apex)
    face('vessel_left', 0, n, stub)
    face('vessel_right', 0, n, stub)

os.makedirs(os.path.dirname(OUT), exist_ok=True)
img.save(OUT)
print(OUT)

# The glow layer (full bright, like spider eyes): a faint wet sheen on the heart, so it can still be found once the
# room's lights are out. Only the heart's front and sides, dim.
glow = Image.new('RGBA', img.size, (0, 0, 0, 0))
for name in ('front', 'right', 'left', 'top'):
    x, y, w, h = F[('heart', 0, name)]
    for j in range(h):
        for i in range(w):
            r, g, b, a = img.getpixel((x + i, y + j))
            if a and r > g * 2:
                k = 0.55 if (r, g, b) == HI else 0.32
                glow.putpixel((x + i, y + j), (int(r * k), int(g * k * 0.6), int(b * k * 0.6), 255))
glow.save(OUT.replace('vacancy.png', 'vacancy_glow.png'))
