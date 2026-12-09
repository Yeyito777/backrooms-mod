#!/usr/bin/env python3
"""Paints the Plumber from `cube entity faces backrooms:plumber` (needs a cube server on $CUBE_SOCKET).

Skin: a sweat-dark olive canvas boiler suit (darker at the seams and in a wet patch down the back), a scuffed brown
leather apron and tool belt, black rubber gloves, work boots, a navy wool flat cap, the head and neck in a grimy canvas
hood, and where the face should be a brass-rimmed pressure dial: a yellowed face, tick marks, a red arc at the top of
the scale and a red needle. The wrench: a red-painted iron handle, black tape at the grip, a dull steel jaw and nut.

  python3 paint.py
"""
import json
import os
import subprocess
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../src/main/resources/assets/backrooms')
TEX = os.path.join(ROOT, 'textures/entity/plumber')
CUBE = os.path.expanduser('~/Workspace/exocortex/helper-tools/cube/cube')
ID = 'backrooms:plumber'

SU = '#1f1e16 #29281d #333124 #3e3b2c #4a4635'.split()        # olive canvas, dark to light
HO = '#24221c #2e2b23 #38352b #433f33'.split()                # the hood's grimier canvas
AP = '#22160f #2e1e15 #3b281c #4a3324 #5a3f2d'.split()        # apron leather
GL = '#0d0d0e #151517 #1e1e21 #29292d'.split()                # rubber gloves
BT = '#17110d #211912 #2c2219'.split()                        # boots
CP = '#14161b #1c1f26 #252a33 #2f3540'.split()                # wool cap
BR = '#4a3814 #6b5320 #8f722f #b39443'.split()                # brass
DI = '#b8ad8c #cbc19f #ddd3b2'.split()                        # the dial's yellowed face
RD = '#6e1510 #8c1f16 #a92a1e #c23a28'.split()                # red paint (handle, needle, the red arc)
ST = '#2e3032 #3e4143 #505457 #666a6d #7e8285'.split()        # steel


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
    return (i * 73 + j * 151 + s * 37 + (i * j) % 7 * 11) % 100


SIDES = ('front', 'back', 'left', 'right')
ALL = SIDES + ('top', 'bottom')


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

    # canvas: a seam or two, faint vertical wear, sweat darkening the middle of the back
    def canvas(seed, seams=(), wet=False, top=True):
        def fn(i, j, w, hh):
            if i in seams:
                return SU[1]
            if wet and abs(i - w / 2 + 0.5) < 2.2 and 2 <= j <= hh - 3:
                return SU[1] if h(i, j, seed) < 70 else SU[2]
            if top and j == 0:
                return SU[3]
            if h(i, j, seed) < 8:
                return SU[3]
            return SU[1] if h(i, j, seed + 5) < 6 else SU[2]
        return fn

    paint('body', 0, 'front', canvas(1, seams=(4,)))
    paint('body', 0, 'back', canvas(2, wet=True))
    paint('body', 0, 'left', canvas(3, seams=(2,)))
    paint('body', 0, 'right', canvas(4, seams=(1,)))
    paint('body', 0, 'top', flat(SU[3]))
    paint('body', 0, 'bottom', flat(SU[0]))
    x0, y0, w, hh = F[('body', 0, 'front')]
    for j in (1, 3):                                   # the suit's top buttons, over the apron's bib
        px[x0 + 4, y0 + j] = rgb(ST[2])

    # apron: a leather bib with a stitched hem, a pocket, scuffs
    def apron(i, j, w, hh):
        if j == 0:
            return AP[4]
        if j == hh - 1 or i in (0, w - 1):
            return AP[1]
        if 5 <= j <= 7 and 1 <= i <= 3:                # pocket
            return AP[1] if j == 5 else AP[2]
        if h(i, j, 9) < 10:
            return AP[4]
        return AP[2] if h(i, j, 11) < 18 else AP[3]
    paint('body', 1, 'front', apron)
    paint('body', 1, 'back', flat(AP[1]))
    # belt: dark leather, a steel buckle in front, pouches implied by darker blocks
    def belt(s):
        def fn(i, j, w, hh):
            if s == 'front' and i in (4,):
                return ST[3] if j == 0 else ST[2]
            if s in ('left', 'right') and 1 <= i <= 3:
                return AP[0]
            return AP[2] if j == 0 else AP[1]
        return fn
    for s in ALL:
        paint('body', 2, s, belt(s))

    # head and neck: a grimy canvas hood pulled tight, laced up the back
    for c in (0, 1):
        for s in ALL:
            if c == 1 and s == 'front':
                continue
            paint('head', c, s, lambda i, j, w, hh, s=s: HO[0] if s == 'bottom' else
                  HO[0] if s == 'back' and i == w // 2 and j % 2 == 0 else
                  HO[3] if h(i, j, 13) < 10 else HO[1] if h(i, j, 14) < 22 else HO[2])
    paint('head', 1, 'front', lambda i, j, w, hh: HO[1] if h(i, j, 15) < 30 else HO[2])
    # cap and its peak
    for s in ALL:
        paint('head', 2, s, lambda i, j, w, hh, s=s: CP[0] if s == 'bottom' else CP[3] if s == 'top' and h(i, j, 16) < 15
              else CP[1] if j == hh - 1 and s != 'top' else CP[2])
        paint('head', 3, s, lambda i, j, w, hh, s=s: CP[3] if s == 'top' else CP[0] if s == 'bottom' else CP[1])

    # the dial: a brass bezel; its face yellowed, ticks round the scale, the red arc at the top right
    for s in ALL:
        if s != 'front':
            paint('head', 4, s, lambda i, j, w, hh: BR[1] if j == hh - 1 or i == w - 1 else BR[2])

    def dial(i, j, w, hh):
        if i in (0, w - 1) or j in (0, hh - 1):
            return BR[3] if (i == 0 or j == 0) and not (i == w - 1 or j == hh - 1) else BR[1]
        if (i, j) in ((3, 1),):
            return RD[2]                                # the red arc
        if (i, j) in ((1, 1), (1, 3)):
            return '#3a3528'                            # ticks
        if (i, j) == (2, 2):
            return '#1a1712'                            # the needle's boss
        return DI[2] if j == 1 else DI[1]
    paint('head', 4, 'front', dial)
    for s in ALL:
        paint('needle', 0, s, lambda i, j, w, hh: RD[3] if j == 0 else RD[2])

    # arms: canvas sleeves, black rubber gloves to the elbow's last third
    for side in ('right_arm', 'left_arm'):
        for s in SIDES:
            paint(side, 0, s, lambda i, j, w, hh, s=s: (GL[2] if (i == 0 and s != 'back') else GL[1]) if j >= hh - 5
                  else GL[3] if j == hh - 6 else canvas(20, seams=(1,) if s == 'back' else ())(i, j, w, hh))
        paint(side, 0, 'top', flat(SU[3]))
        paint(side, 0, 'bottom', flat(GL[1]))
    for s in ALL:
        paint('left_hand', 0, s, lambda i, j, w, hh, s=s: GL[2] if s in ('bottom',) else GL[1] if s != 'top' else GL[0])

    # legs: the suit's legs, darker at the knees, into boots
    for leg in ('right_leg', 'left_leg'):
        for s in SIDES:
            paint(leg, 0, s, lambda i, j, w, hh: SU[0] if j >= hh - 1 else SU[1] if 4 <= j <= 6 and h(i, j, 30) < 60
                  else canvas(31)(i, j, w, hh))
        paint(leg, 0, 'top', flat(SU[1]))
        paint(leg, 0, 'bottom', flat(SU[0]))
        for s in SIDES + ('top',):
            paint(leg, 1, s, lambda i, j, w, hh: BT[2] if j == 0 else BT[1])
        paint(leg, 1, 'bottom', flat(BT[0]))

    # wrench: red handle, chipped to iron here and there; black tape grip; steel jaws; the knurled nut
    for s in ALL:
        paint('wrench', 0, s, lambda i, j, w, hh: ST[1] if h(i, j, 40) < 12 else RD[1] if s in ('back', 'right') else RD[2])
        paint('wrench', 1, s, lambda i, j, w, hh: GL[2] if j % 2 == 0 else GL[1])
        for c in (2, 3, 4):
            paint('wrench', c, s, lambda i, j, w, hh, s=s: ST[4] if s == 'top' else ST[1] if s in ('bottom', 'back') else
                  ST[3] if (i + j) % 3 else ST[2])
        paint('wrench', 5, s, lambda i, j, w, hh: ST[2] if (j % 2) else ST[3])

    os.makedirs(TEX, exist_ok=True)
    img.save(os.path.join(TEX, 'plumber.png'))
    egg()
    print('painted', os.path.join(TEX, 'plumber.png'))


def egg():
    """The spawn egg: the vanilla egg's shading (borrowed from the Tenant's egg) in the suit's olive, with red and brass
    spots. Writes textures/item/plumber_spawn_egg.png and its item model/definition."""
    ref = Image.open(os.path.join(ROOT, 'textures/item/tenant_spawn_egg.png')).convert('RGBA')
    rp = ref.load()
    img = Image.new('RGBA', ref.size)
    px = img.load()
    ramp = [rgb(c)[:3] for c in ('#29281d', '#333124', '#3e3b2c', '#4a4635', '#59543f')]
    for y in range(ref.size[1]):
        for x in range(ref.size[0]):
            r, g, b, a = rp[x, y]
            if a:
                px[x, y] = ramp[min(4, int((r + g + b) / 3 / 256 * 5 * 1.15))] + (a,)
    spots = {(5, 5): RD[3], (6, 5): RD[2], (5, 6): RD[1], (9, 8): BR[3], (10, 8): BR[2], (9, 9): BR[1],
             (6, 11): RD[2], (7, 11): RD[1], (8, 4): BR[2], (10, 11): RD[2]}
    for (x, y), c in spots.items():
        if rp[x, y][3]:
            px[x, y] = rgb(c)
    img.save(os.path.join(ROOT, 'textures/item/plumber_spawn_egg.png'))
    with open(os.path.join(ROOT, 'models/item/plumber_spawn_egg.json'), 'w') as f:
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "backrooms:item/plumber_spawn_egg"}}, f, indent=2)
    with open(os.path.join(ROOT, 'items/plumber_spawn_egg.json'), 'w') as f:
        json.dump({"model": {"type": "minecraft:model", "model": "backrooms:item/plumber_spawn_egg"}}, f, indent=2)


if __name__ == '__main__':
    main()
