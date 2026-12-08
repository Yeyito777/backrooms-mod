#!/usr/bin/env python3
"""Paints the Knocker's sheet from `cube entity faces`: scalded eel skin, blistered pink-grey back, paler belly,
dark fin, milky blind eyes, a red mouth with needle teeth."""
import os, random, subprocess
from PIL import Image

CUBE = os.path.expanduser('~/Workspace/exocortex/helper-tools/cube/cube')
OUT = os.path.join(os.path.dirname(__file__), '../../../src/main/resources/assets/backrooms/textures/entity/knocker/knocker.png')
faces = []
for line in subprocess.run([CUBE, 'entity', 'faces', 'backrooms:knocker'], capture_output=True, text=True, check=True).stdout.splitlines():
    if line.startswith('#') or not line.strip() or ' ' not in line:
        continue
    p = line.split()
    if len(p) != 7:
        continue
    faces.append((p[0], int(p[1]), p[2], int(p[3]), int(p[4]), int(p[5]), int(p[6])))

W = H = 64
img = Image.new('RGBA', (W, H), (0, 0, 0, 0))
glow = Image.new('RGBA', (W, H), (0, 0, 0, 0))
gpx = glow.load()
GLOW = (150, 152, 140)  # milky, dim: in a dark tunnel the eyes are what you catch
px = img.load()
rnd = random.Random(7)

BACK = [(122, 84, 80), (134, 92, 86), (146, 101, 93), (112, 76, 74)]
SIDE = [(158, 112, 102), (170, 122, 110), (148, 104, 96)]
BELLY = [(196, 160, 146), (206, 172, 156), (188, 150, 138)]
BLISTER = [(214, 150, 136), (226, 170, 150)]
SCAR = (92, 58, 58)
FIN = [(96, 52, 54), (108, 60, 60)]
MOUTH = [(84, 22, 26), (102, 30, 32)]
TOOTH = (226, 220, 200)
EYE = (214, 214, 204)
EYE_RIM = (70, 44, 46)


def fill(x, y, w, h, pal, blisters=0.0, scars=0.0):
    for i in range(x, x + w):
        for j in range(y, y + h):
            c = rnd.choice(pal)
            r = rnd.random()
            if r < blisters:
                c = rnd.choice(BLISTER)
            elif r < blisters + scars:
                c = SCAR
            px[i, j] = c + (255,)


for part, cube, face, x, y, w, h in faces:
    if w == 0 or h == 0:
        continue
    if cube == 1 and part.startswith('seg'):
        fill(x, y, w, h, FIN)
        continue
    if part == 'jaw':
        if face == 'top':  # inside of the mouth: gums, teeth along the rim
            fill(x, y, w, h, MOUTH)
            for i in range(x, x + w):
                if (i - x) % 2 == 0:
                    px[i, y + h - 1] = TOOTH + (255,)
            for j in range(y, y + h, 2):
                px[x, j] = TOOTH + (255,)
                px[x + w - 1, j] = TOOTH + (255,)
        elif face == 'bottom':
            fill(x, y, w, h, BELLY, 0.1)
        else:
            fill(x, y, w, h, SIDE, 0.12, 0.05)
        continue
    if part == 'head':
        if face == 'bottom':  # roof of the mouth
            fill(x, y, w, h, MOUTH)
            for i in range(x, x + w):
                if (i - x) % 2 == 1:
                    px[i, y + h - 1] = TOOTH + (255,)
            for j in range(y + 1, y + h, 2):
                px[x, j] = TOOTH + (255,)
                px[x + w - 1, j] = TOOTH + (255,)
        elif face == 'top':
            fill(x, y, w, h, BACK, 0.15, 0.08)
        elif face in ('left', 'right'):
            fill(x, y, w, h, SIDE, 0.12, 0.05)
            # a milky blind eye near the front, top row of the side
            ex = x + (1 if face == 'left' else w - 3)
            px[ex, y] = EYE_RIM + (255,)
            px[ex + 1, y] = EYE_RIM + (255,)
            px[ex, y + 1] = EYE + (255,)
            px[ex + 1, y + 1] = EYE + (255,)
            gpx[ex, y + 1] = GLOW + (255,)
            gpx[ex + 1, y + 1] = GLOW + (255,)
        elif face == 'front':
            fill(x, y, w, h, SIDE, 0.1)
            for i in range(x, x + w, 2):
                px[i, y + h - 1] = TOOTH + (255,)
            for ex in (x, x + w - 1):  # the eyes wrap round the snout: seen head-on as it comes at you
                px[ex, y] = EYE + (255,)
                gpx[ex, y] = GLOW + (255,)
        else:
            fill(x, y, w, h, BACK, 0.1)
        continue
    # body segments
    if face == 'top':
        fill(x, y, w, h, BACK, 0.16, 0.07)
    elif face == 'bottom':
        fill(x, y, w, h, BELLY, 0.08)
    elif face in ('left', 'right'):
        fill(x, y, w, h, SIDE, 0.14, 0.05)
        for i in range(x, x + w):  # pale belly line along the lower edge
            px[i, y + h - 1] = rnd.choice(BELLY) + (255,)
    else:
        fill(x, y, w, h, SIDE, 0.1)

os.makedirs(os.path.dirname(OUT), exist_ok=True)
img.save(OUT)
glow.save(OUT.replace('knocker.png', 'knocker_eyes.png'))
print(OUT)
