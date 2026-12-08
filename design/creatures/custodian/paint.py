#!/usr/bin/env python3
"""Paints the Custodian from `cube entity faces backrooms:custodian` (needs a cube server on $CUBE_SOCKET).

Skin: faded grey-green work coveralls (seams, a chest pocket, a name patch with nothing legible on it, a dark belt),
work boots, long grey-pale hands and face with two small dark eyes and a thin mouth in the shadow of a dark peaked
cap. A yellow mop bucket (scuffed, a dark band where the water line sits, black casters, a grey wringer and a steel
push bar), a wooden mop handle with dingy grey strands, and a ring of brass keys on the belt.

  python3 paint.py
"""
import json
import os
import subprocess
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../src/main/resources/assets/backrooms')
TEX = os.path.join(ROOT, 'textures/entity/custodian')
CUBE = os.path.expanduser('~/Workspace/exocortex/helper-tools/cube/cube')
ID = 'backrooms:custodian'

CV = '#262e2a #303a35 #3b4640 #46524b #536058'.split()       # coveralls, dark to light
SK = '#6f6c60 #868276 #9c988a #aeaa9b #bdb9aa'.split()       # skin
CAP = '#1b1f23 #23292e #2c3338 #363e44'.split()
YE = '#6e5510 #8f7015 #b08c1d #c9a326 #dcb93a'.split()       # bucket yellow
GR = '#2a2a29 #3c3c3a #4f4f4c #63635f #787873'.split()        # wringer plastic, casters
ST = '#5f6366 #7b8083 #979c9e #b2b6b7'.split()                # steel
WD = '#4f3b24 #654b2e #7a5c39 #8f6d45'.split()                # mop handle
MP = '#5e5b50 #737063 #8a8675 #a19c89'.split()                # mop strands
BR = '#5c4718 #7f6322 #a5842f #c7a548'.split()                # brass
BT = '#1d1a17 #2a2520 #362f28'.split()                        # boots
BELT = '#2b2118 #3a2d20'.split()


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
    """A cheap stable hash 0..99 for sparse wear."""
    return (i * 73 + j * 151 + s * 37 + (i * j) % 7 * 11) % 100


def main():
    F = faces()
    img = Image.new('RGBA', (128, 64), (0, 0, 0, 0))
    px = img.load()

    def paint(part, cube, name, fn):
        if (part, cube, name) not in F:
            return
        x0, y0, w, hh = F[(part, cube, name)]
        for j in range(hh):
            for i in range(w):
                c = fn(i, j, w, hh)
                if c is not None:
                    px[x0 + i, y0 + j] = c if isinstance(c, tuple) else rgb(c)

    def flat(c):
        return lambda i, j, w, hh: c

    SIDES = ('front', 'back', 'left', 'right')

    # ---- coveralls: a faded cloth weave, darker seams down the sides, a belt at the waist
    def cloth(seed, seam_cols=()):
        def fn(i, j, w, hh):
            if j >= hh - 3 and j < hh - 1:
                return BELT[1] if j == hh - 3 else BELT[0]
            if i in seam_cols:
                return CV[1]
            v = h(i, j, seed)
            if v < 3:
                return CV[1]
            if j == 0:
                return CV[3]
            return CV[3] if v > 88 else CV[2]
        return fn

    paint('body', 0, 'front', cloth(1, (4, 5)))
    paint('body', 0, 'back', cloth(2, ()))
    paint('body', 0, 'left', cloth(3))
    paint('body', 0, 'right', cloth(4))
    paint('body', 0, 'top', lambda i, j, w, hh: CV[3] if j < 2 else CV[2])
    paint('body', 0, 'bottom', flat(CV[1]))
    # chest pocket (its right breast) and a name patch (its left breast): an off-white oval, scrawl you can't read
    x0, y0, w, hh = F[('body', 0, 'front')]
    for j in range(3, 7):
        for i in range(1, 4):
            px[x0 + i, y0 + j] = rgb(CV[1] if j == 3 else CV[2])
    px[x0 + 2, y0 + 2] = rgb(ST[2])  # a pen clipped in it
    for i in range(6, 9):
        px[x0 + i, y0 + 4] = rgb('#b9b39d')
        px[x0 + i, y0 + 5] = rgb('#a9a38c')
    px[x0 + 7, y0 + 4] = rgb('#6a2a24')
    # brass buckle
    px[x0 + 4, y0 + hh - 3] = rgb(BR[2])
    px[x0 + 5, y0 + hh - 3] = rgb(BR[2])
    px[x0 + 4, y0 + hh - 2] = rgb(BR[1])
    px[x0 + 5, y0 + hh - 2] = rgb(BR[1])

    # arms: sleeves to the wrist, then long pale hands (the last 5 pixels), knuckles a shade darker
    for s in SIDES:
        paint('right_arm', 0, s, lambda i, j, w, hh, s=s: (SK[3] if j < hh - 3 else SK[2]) if j >= hh - 5
              else CV[1] if j == hh - 6 else CV[3] if (i + j) % 6 == 0 and s != 'back' else CV[2])
    paint('right_arm', 0, 'top', flat(CV[3]))
    paint('right_arm', 0, 'bottom', flat(SK[1]))

    # legs: coveralls to the boot, a crease down the front
    for s in SIDES:
        paint('right_leg', 0, s, lambda i, j, w, hh, s=s: CV[1] if j >= hh - 2 else CV[3] if (s == 'front' and i == 1 and j % 3)
              else CV[1] if h(i, j, 9) < 5 else CV[2])
    paint('right_leg', 0, 'top', flat(CV[2]))
    paint('right_leg', 0, 'bottom', flat(CV[1]))
    for s in SIDES + ('top',):
        paint('right_leg', 1, s, lambda i, j, w, hh: BT[2] if j == 0 else BT[1])
    paint('right_leg', 1, 'bottom', flat(BT[0]))

    # ---- head: neck, long pale face; the cap's shadow darkens the brow
    for s in SIDES + ('top', 'bottom'):
        paint('head', 0, s, flat(SK[1]))

    def skin(seed):
        def fn(i, j, w, hh):
            if j == 0:
                return SK[0]
            if j == 1:
                return SK[1]
            return SK[3] if h(i, j, seed) < 70 else SK[2]
        return fn

    for n, s in enumerate(('back', 'left', 'right')):
        paint('head', 1, s, skin(n))
    paint('head', 1, 'top', flat(SK[1]))
    paint('head', 1, 'bottom', flat(SK[1]))

    def face(i, j, w, hh):
        # 6 x 10: brow in shadow, two small dark eyes, a long nose line, a thin mouth low on the long face
        if j <= 1:
            return SK[0]
        if j == 2:
            return SK[1]
        if j == 3 and i in (1, 4):
            return '#121212'
        if j == 3:
            return SK[2]
        if j in (4, 5) and i in (2, 3):
            return SK[2] if i == 3 else SK[4]
        if j == 7 and 1 <= i <= 4:
            return SK[0]
        if j == 8 and i in (0, 5):
            return SK[1]
        return SK[3]

    paint('head', 1, 'front', face)
    for n, s in enumerate(SIDES + ('top', 'bottom')):
        paint('head', 2, s, lambda i, j, w, hh, s=s: CAP[2] if s == 'top' and (i + j) % 4 else CAP[1] if s == 'top'
              else CAP[0] if j == hh - 1 else CAP[2] if j == 0 else CAP[1])
    for s in SIDES + ('top', 'bottom'):
        paint('head', 3, s, lambda i, j, w, hh, s=s: CAP[0] if s == 'bottom' else CAP[2] if s == 'top' else CAP[1])

    # ---- keys: a brass ring and five keys hanging from it (a plane; the rest transparent)
    x0, y0, w, hh = F[('keys', 0, 'right')]
    keys = {(1, 0): BR[3], (0, 1): BR[2], (2, 1): BR[2], (1, 2): BR[1],
            (0, 3): BR[2], (1, 3): BR[3], (2, 3): ST[2], (0, 4): BR[1], (2, 4): ST[1], (1, 4): BR[2]}
    for (i, j), c in keys.items():
        if i < w and j < hh:
            px[x0 + i, y0 + j] = rgb(c)
            if ('keys', 0, 'left') in F:
                lx, ly, lw, lh = F[('keys', 0, 'left')]
                px[lx + (lw - 1 - i), ly + j] = rgb(c)

    # ---- mop: handle, steel clamp, dingy strands darker where they're wet at the bottom
    for s in SIDES + ('top', 'bottom'):
        paint('mop', 0, s, lambda i, j, w, hh: WD[3] if j < 2 else WD[1] if (j * 3 + i) % 7 == 0 else WD[2])
        paint('mop', 1, s, lambda i, j, w, hh: ST[2] if j == 0 else ST[1])
    for s in SIDES:
        paint('mop', 2, s, lambda i, j, w, hh: MP[0] if j >= hh - 2 and (i + j) % 2 else MP[1] if (i % 2) else MP[2]
              if j < hh - 2 else MP[1])
    paint('mop', 2, 'top', flat(MP[2]))
    paint('mop', 2, 'bottom', flat(MP[0]))

    # ---- bucket: yellow tub, scuffed, the lip a shade lighter, a dark grime band near the bottom
    def tub(seed):
        def fn(i, j, w, hh):
            if j == 0:
                return YE[4]
            if j == hh - 1:
                return YE[0]
            if j >= hh - 3:
                return YE[1]
            v = h(i, j, seed)
            if v < 4:
                return YE[1]
            if i == 0 or i == w - 1:
                return YE[2]
            return YE[3]
        return fn

    for n, s in enumerate(SIDES):
        paint('bucket', 0, s, tub(n + 20))
    # the top: grey water ringed by the lip
    paint('bucket', 0, 'top', lambda i, j, w, hh: YE[4] if i in (0, w - 1) or j in (0, hh - 1)
          else '#4a4b3f' if h(i, j, 5) < 12 else '#3c3e34')
    paint('bucket', 0, 'bottom', flat(YE[0]))
    # a CAUTION-like stripe? No: a plain moulded rib along the front
    x0, y0, w, hh = F[('bucket', 0, 'front')]
    for i in range(1, w - 1):
        px[x0 + i, y0 + 3] = rgb(YE[2])
    # wringer: grey plastic, a handle slot
    for s in SIDES + ('top', 'bottom'):
        paint('bucket', 1, s, lambda i, j, w, hh, s=s: GR[4] if j == 0 else GR[1] if (s == 'top' and 2 <= j <= 3 and 2 <= i <= w - 3)
              else GR[3] if s != 'bottom' else GR[1])
    for c in (2, 3, 4):
        for s in SIDES + ('top', 'bottom'):
            paint('bucket', c, s, lambda i, j, w, hh: ST[2] if (i + j) % 3 else ST[1])
    for c in (5, 6, 7, 8):
        for s in SIDES + ('top', 'bottom'):
            paint('bucket', c, s, lambda i, j, w, hh: GR[1] if (i + j) % 2 else GR[0])

    os.makedirs(TEX, exist_ok=True)
    img.save(os.path.join(TEX, 'custodian.png'))
    egg()


def egg():
    """The spawn egg: the vanilla egg's shading (borrowed from the Tenant's egg) in coverall grey-green, with mop-bucket
    yellow and brass spots. Writes textures/item/custodian_spawn_egg.png and its item model/definition."""
    ref = Image.open(os.path.join(ROOT, 'textures/item/tenant_spawn_egg.png')).convert('RGBA')
    rp = ref.load()
    img = Image.new('RGBA', ref.size)
    px = img.load()
    ramp = [rgb(c)[:3] for c in CV]
    for y in range(ref.size[1]):
        for x in range(ref.size[0]):
            r, g, b, a = rp[x, y]
            if a:
                px[x, y] = ramp[min(4, int((r + g + b) / 3 / 256 * 5 * 1.15))] + (a,)
    spots = {(5, 5): YE[4], (6, 5): YE[3], (5, 6): YE[2], (9, 8): YE[3], (10, 8): YE[2], (9, 9): YE[1],
             (6, 11): YE[3], (7, 11): YE[2], (8, 4): BR[3], (10, 11): BR[2]}
    for (x, y), c in spots.items():
        if rp[x, y][3]:
            px[x, y] = rgb(c)
    img.save(os.path.join(ROOT, 'textures/item/custodian_spawn_egg.png'))
    with open(os.path.join(ROOT, 'models/item/custodian_spawn_egg.json'), 'w') as f:
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "backrooms:item/custodian_spawn_egg"}}, f, indent=2)
    with open(os.path.join(ROOT, 'items/custodian_spawn_egg.json'), 'w') as f:
        json.dump({"model": {"type": "minecraft:model", "model": "backrooms:item/custodian_spawn_egg"}}, f, indent=2)


if __name__ == '__main__':
    main()
