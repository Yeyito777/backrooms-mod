#!/usr/bin/env python3
"""Paints the Hauler from `cube entity faces backrooms:hauler` (needs a cube server on $CUBE_SOCKET).

Skin: hairless and dusty grey, the colour of the warehouse's concrete, darker in the folds and black with grime
at the fingertips. The sack: dirty canvas, patched and stitched, tied with a rope strap. Fuses: cartridge fuses
like the item (glass tube, metal caps). Glow (hauler_eyes.png): two pale eyeshine pinpoints, the one thing of it
you see in the dark.

  python3 paint.py
"""
import json
import os
import subprocess
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../src/main/resources/assets/backrooms')
TEX = os.path.join(ROOT, 'textures/entity/hauler')
CUBE = os.path.expanduser('~/Workspace/exocortex/helper-tools/cube/cube')
ID = 'backrooms:hauler'

SK = '#3b3833 #4c4842 #5d5951 #6f6a61 #807b70'.split()      # skin, dark to light
GRIME = '#24221f #2f2c28'.split()
CV = '#4f4130 #63523b #786447 #8c7754 #9c8862'.split()       # canvas
ROPE = '#5c4c33 #7a6747 #94815c'.split()
GLASS = '#5d8fc2 #8badd0 #b3cfec #d4e5f7'.split()            # the fuse item's glass
CAP = '#5e5e5e #828282 #a8a8a8'.split()


def faces():
    out = subprocess.run([CUBE, 'entity', 'faces', ID], capture_output=True, text=True, check=True).stdout
    F = {}
    for line in out.splitlines():
        p = line.split()
        if len(p) == 7 and not line.startswith('#'):
            F[(p[0], int(p[1]), p[2])] = tuple(map(int, p[3:]))
    return F


def rgb(c, a=255):
    return tuple(int(c[i:i + 2], 16) for i in (1, 3, 5)) + (a,)


def h(i, j, s=0):
    """A small per-texel hash, for sparse marks that don't repeat on a grid."""
    v = (i * 374761393 + j * 668265263 + s * 2147483647) & 0xFFFFFFFF
    v = ((v ^ (v >> 13)) * 1274126177) & 0xFFFFFFFF
    return (v ^ (v >> 16)) % 97


def main():
    F = faces()
    img = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
    eyes = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
    px = img.load()
    SIDES = ('front', 'back', 'left', 'right')
    ALL = SIDES + ('top', 'bottom')

    def paint(part, cube, name, fn, target=px):
        if (part, cube, name) not in F:
            return
        x0, y0, w, hh = F[(part, cube, name)]
        for j in range(hh):
            for i in range(w):
                c = fn(i, j, w, hh)
                if c is not None:
                    target[x0 + i, y0 + j] = c if isinstance(c, tuple) else rgb(c)

    def skin(seed, dark=0):
        def fn(i, j, w, hh):
            r = h(i, j, seed)
            base = 2 - dark
            if j == 0:
                base += 1
            if r < 9:
                base -= 1
            elif r > 90:
                base += 1
            return SK[max(0, min(4, base))]
        return fn

    # ---- torso: ribs show on its underside (the 'front', which faces the floor when bent), knobbed spine on top
    for n, s in enumerate(SIDES):
        paint('body', 0, s, skin(n, 1 if s == 'front' else 0))
    paint('body', 0, 'front', lambda i, j, w, hh: SK[0] if j % 3 == 1 and 1 <= i <= w - 2 and j < 9 else skin(1, 1)(i, j, w, hh))
    paint('body', 0, 'back', lambda i, j, w, hh: SK[4] if i == w // 2 and j % 2 == 0 else skin(5)(i, j, w, hh))
    paint('body', 0, 'top', lambda i, j, w, hh: SK[2])
    paint('body', 0, 'bottom', lambda i, j, w, hh: SK[1])
    # the strap: rope
    for s in ALL:
        paint('body', 1, s, lambda i, j, w, hh: ROPE[2] if (i + j) % 3 == 0 else ROPE[1] if (i + j) % 3 == 1 else ROPE[0])

    # ---- head: a grey skull, two deep sockets with eyeshine in them, a slit of a mouth on the muzzle
    for n, s in enumerate(ALL):
        paint('head', 0, s, skin(20 + n, 1))
        paint('head', 1, s, skin(30 + n))
        paint('head', 2, s, skin(40 + n))
    paint('head', 1, 'top', lambda i, j, w, hh: SK[3] if (i + j) % 4 else SK[4])

    def face(i, j, w, hh):
        if j in (2, 3) and i in (0, 1, 3, 4):
            return SK[0] if (i in (0, 4) or j == 3) else GRIME[0]
        return skin(31)(i, j, w, hh)
    paint('head', 1, 'front', face)
    paint('head', 2, 'front', lambda i, j, w, hh: GRIME[0] if j == 1 else SK[3] if j == 0 else SK[2])
    paint('head', 2, 'bottom', lambda i, j, w, hh: SK[1])
    e = eyes.load()
    x0, y0, w, hh = F[('head', 1, 'front')]
    for i in (1, 3):
        e[x0 + i, y0 + 2] = (232, 236, 176, 255)

    # ---- arms: skin, grime working up from the hands; fingers long and black-tipped
    for part in ('right_arm', 'right_forearm', 'left_arm', 'left_forearm'):
        for n, s in enumerate(ALL):
            fore = part.endswith('forearm')
            paint(part, 0, s, lambda i, j, w, hh, n=n, fore=fore: (GRIME[1] if fore and j >= hh - 2 else skin(50 + n)(i, j, w, hh)))
    for side in ('right', 'left'):
        for f in ('out', 'mid', 'in'):
            for s in ALL:
                paint(f'{side}_finger_{f}', 0, s, lambda i, j, w, hh: GRIME[0] if j >= hh - 2 else GRIME[1] if j == hh - 3 else SK[2])

    # ---- legs: skin, darker at the feet
    for part in ('right_leg', 'left_leg'):
        for n, s in enumerate(ALL):
            paint(part, 0, s, lambda i, j, w, hh, n=n: GRIME[1] if j >= hh - 2 else skin(70 + n, 1 if j > hh // 2 else 0)(i, j, w, hh))

    # ---- the sack: canvas with a vertical seam, a patch, dirt toward the bottom; its mouth gathered tight
    def canvas(seed):
        def fn(i, j, w, hh):
            r = h(i, j, seed)
            c = 2
            if (i + 2 * j) % 5 == 0:
                c = 3
            if r < 10:
                c = 1
            if j >= hh - 3 and r < 40:
                c = 1
            if j == 0:
                c = 3
            return CV[c]
        return fn

    for n, s in enumerate(ALL):
        paint('sack', 0, s, canvas(80 + n))
    paint('sack', 0, 'back', lambda i, j, w, hh: CV[0] if i == w // 2 and j % 2 == 0 else
          (CV[4] if 1 <= i <= 3 and 5 <= j <= 8 and (i, j) not in ((1, 5),) else canvas(81)(i, j, w, hh)))
    for n, s in enumerate(ALL):
        paint('sack', 1, s, lambda i, j, w, hh: CV[1] if (i % 2 == 0) else CV[2])
    paint('sack', 1, 'top', lambda i, j, w, hh: CV[0] if 1 <= i <= w - 2 and 1 <= j <= hh - 2 else CV[1])

    # ---- fuses: glass tube with metal caps at both ends
    for fz in ('fuse_1', 'fuse_2', 'fuse_3'):
        for s in SIDES:
            paint(fz, 0, s, lambda i, j, w, hh: CAP[2] if j == 0 else CAP[1] if j == hh - 1 else GLASS[3] if j == 1 else GLASS[2])
        paint(fz, 0, 'top', lambda i, j, w, hh: CAP[2])
        paint(fz, 0, 'bottom', lambda i, j, w, hh: CAP[0])

    os.makedirs(TEX, exist_ok=True)
    img.save(os.path.join(TEX, 'hauler.png'))
    eyes.save(os.path.join(TEX, 'hauler_eyes.png'))
    egg()


def egg():
    """The spawn egg: the vanilla egg's shading (from the Tenant's egg) on grey skin, canvas-tan spots."""
    ref = Image.open(os.path.join(ROOT, 'textures/item/tenant_spawn_egg.png')).convert('RGBA')
    rp = ref.load()
    img = Image.new('RGBA', ref.size)
    p = img.load()
    ramp = [rgb(c)[:3] for c in SK]
    for y in range(ref.size[1]):
        for x in range(ref.size[0]):
            r, g, b, a = rp[x, y]
            if a:
                p[x, y] = ramp[min(4, int((r + g + b) / 3 / 256 * 5 * 1.15))] + (a,)
    spots = {(5, 5): CV[3], (6, 5): CV[2], (5, 6): CV[2], (9, 8): CV[3], (10, 8): CV[2], (9, 9): CV[1],
             (6, 11): CV[2], (7, 11): CV[1], (8, 4): GLASS[2], (10, 11): GLASS[1]}
    for (x, y), c in spots.items():
        if rp[x, y][3]:
            p[x, y] = rgb(c)
    img.save(os.path.join(ROOT, 'textures/item/hauler_spawn_egg.png'))
    with open(os.path.join(ROOT, 'models/item/hauler_spawn_egg.json'), 'w') as f:
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "backrooms:item/hauler_spawn_egg"}}, f, indent=2)
    with open(os.path.join(ROOT, 'items/hauler_spawn_egg.json'), 'w') as f:
        json.dump({"model": {"type": "minecraft:model", "model": "backrooms:item/hauler_spawn_egg"}}, f, indent=2)


if __name__ == '__main__':
    main()
