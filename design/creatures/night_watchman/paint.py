#!/usr/bin/env python3
"""Paints the Night Watchman from `cube entity faces backrooms:night_watchman` (needs a cube server on $CUBE_SOCKET).

Skin: a long dark-navy oilskin watch coat (a sheen down the folds, a shoulder cape, two rows of dull brass buttons, a
small brass badge, a black belt), the hood's opening black all the way in, dark leather gloves, black boots, a
blackened-tin bull's-eye lantern (soot, a brass rim round the lens) and a black rubber truncheon. The glow layer is
only the lantern's lens: warm, full bright.

  python3 paint.py
"""
import os
import subprocess
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../src/main/resources/assets/backrooms')
TEX = os.path.join(ROOT, 'textures/entity/night_watchman')
CUBE = os.path.expanduser('~/Workspace/exocortex/helper-tools/cube/cube')
ID = 'backrooms:night_watchman'

CO = '#101319 #161b23 #1d232d #252d39 #303a48'.split()       # oilskin coat, dark to light
HD = '#030304 #08090b #0e1014'.split()                        # inside the hood
GL = '#1e1612 #2a1f18 #37291f #45342a'.split()                # leather gloves
BT = '#0e0d0c #181614 #23201d'.split()                        # boots
TN = '#1c1d1e #2a2b2c #393a3b #4b4c4c #5e5f5e'.split()        # blackened tin
BR = '#4a3814 #6b5320 #8f722f #b39443'.split()                # brass
RB = '#0b0b0c #141415 #1e1e20'.split()                        # truncheon rubber
LN = '#ffe9b0 #fff6d8 #f6cf7a #e0a94e'.split()                # lens glow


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
    glow = Image.new('RGBA', (128, 64), (0, 0, 0, 0))
    px, gx = img.load(), glow.load()

    def paint(part, cube, name, fn, target=None):
        if (part, cube, name) not in F:
            return
        t = target or px
        x0, y0, w, hh = F[(part, cube, name)]
        for j in range(hh):
            for i in range(w):
                c = fn(i, j, w, hh)
                if c is not None:
                    t[x0 + i, y0 + j] = c if isinstance(c, tuple) else rgb(c)

    def flat(c):
        return lambda i, j, w, hh: c

    # oilskin: long vertical folds (a lighter sheen column, a dark crease), little else
    def coat(seed, folds=(2, 6), creases=(4,), split=None, belt=None):
        def fn(i, j, w, hh):
            if belt is not None and j in belt:
                return '#0a0a0b' if j == belt[0] else '#121213'
            if split is not None and i == split:
                return CO[0]
            if i in creases and h(i, j, seed) < 85:
                return CO[1]
            if i in folds and h(i, j, seed) < 75:
                return CO[3]
            if j == 0:
                return CO[3]
            return CO[1] if h(i, j, seed + 3) < 4 else CO[2]
        return fn

    # body: chest to hip, belt at the bottom
    paint('body', 0, 'front', coat(1, folds=(1, 7), creases=(), belt=(14, 15)))
    paint('body', 0, 'back', coat(2, folds=(2, 6), creases=(4,), belt=(14, 15)))
    paint('body', 0, 'left', coat(3, folds=(2,), creases=(4,), belt=(14, 15)))
    paint('body', 0, 'right', coat(4, folds=(3,), creases=(1,), belt=(14, 15)))
    paint('body', 0, 'top', flat(CO[3]))
    paint('body', 0, 'bottom', flat(CO[0]))
    x0, y0, w, hh = F[('body', 0, 'front')]
    for j in (5, 8, 11):                       # two rows of brass buttons
        px[x0 + 3, y0 + j] = rgb(BR[2])
        px[x0 + 5, y0 + j] = rgb(BR[2])
    for (i, j), c in {(6, 4): BR[3], (7, 4): BR[2], (6, 5): BR[2], (7, 5): BR[1]}.items():   # badge, its left breast
        px[x0 + i, y0 + j] = rgb(c)
    px[x0 + 4, y0 + 14] = rgb(BR[1])             # buckle
    px[x0 + 4, y0 + 15] = rgb(BR[0])
    # shoulder cape: a lighter top edge, a dark hem
    for s in SIDES:
        paint('body', 1, s, lambda i, j, w, hh: CO[4] if j == 0 else CO[0] if j == hh - 1 else CO[3] if h(i, j, 7) < 30 else CO[2])
    paint('body', 1, 'top', lambda i, j, w, hh: CO[4] if h(i, j, 8) < 40 else CO[3])
    paint('body', 1, 'bottom', flat(CO[1]))
    # skirt: folds, the coat's front split, a dark hem
    for n, s in enumerate(SIDES):
        base = coat(10 + n, folds=(2, 7) if s in ('front', 'back') else (3,), creases=(5,) if s != 'front' else (),
                    split=5 if s == 'front' else None)
        paint('skirt', 0, s, lambda i, j, w, hh, base=base: CO[0] if j == hh - 1 else base(i, j, w, hh))
    paint('skirt', 0, 'top', flat(CO[1]))
    paint('skirt', 0, 'bottom', flat(CO[0]))

    # hood: the coat's cloth, and the front an opening black all the way in
    for s in ('back', 'left', 'right'):
        paint('head', 0, s, lambda i, j, w, hh: CO[3] if j == 0 else CO[1] if j == hh - 1 else CO[3] if h(i, j, 21) < 20 else CO[2])
    paint('head', 0, 'top', lambda i, j, w, hh: CO[3] if (i + j) % 5 else CO[4])
    paint('head', 0, 'bottom', flat(HD[0]))

    def opening(i, j, w, hh):
        if i == 0 or i == w - 1:
            return CO[2]
        if i == 1 or i == w - 2:
            return HD[2] if j < hh - 1 else CO[1]
        return HD[0] if 1 < j < hh - 1 else HD[1]
    paint('head', 0, 'front', opening)
    for s in ALL:
        paint('head', 1, s, lambda i, j, w, hh, s=s: CO[3] if s in ('top', 'front') else CO[1])
        paint('head', 2, s, lambda i, j, w, hh, s=s: CO[3] if j == 0 else CO[1] if j == hh - 1 else CO[2])

    # arms: coat sleeves, gloved hands for the last 3 pixels, a cuff
    for side in ('right_arm', 'left_arm'):
        for s in SIDES:
            paint(side, 0, s, lambda i, j, w, hh: (GL[2] if j < hh - 1 else GL[1]) if j >= hh - 3
                  else CO[0] if j == hh - 4 else CO[3] if i == 1 and s != 'back' and h(i, j, 30) < 60 else CO[2])
        paint(side, 0, 'top', flat(CO[3]))
        paint(side, 0, 'bottom', flat(GL[1]))

    # legs: dark trousers under the coat, black boots
    for leg in ('right_leg', 'left_leg'):
        for s in SIDES:
            paint(leg, 0, s, lambda i, j, w, hh: CO[0] if j >= hh - 1 else CO[1] if h(i, j, 40) < 30 else '#171b21')
        paint(leg, 0, 'top', flat(CO[1]))
        paint(leg, 0, 'bottom', flat(CO[0]))
        for s in SIDES + ('top',):
            paint(leg, 1, s, lambda i, j, w, hh: BT[2] if j == 0 else BT[1])
        paint(leg, 1, 'bottom', flat(BT[0]))

    # lantern: bail, chimney cap, chimney (vent holes), tin body (soot darker at the top, a seam at the back),
    # the lens in a brass rim, base
    for s in ALL:
        paint('lantern', 0, s, flat(TN[3]))
        paint('lantern', 1, s, lambda i, j, w, hh: TN[4] if j == 0 else TN[2])
        paint('lantern', 2, s, lambda i, j, w, hh: '#000000' if s in SIDES and i == 0 else TN[1])
        paint('lantern', 5, s, lambda i, j, w, hh: TN[1] if s != 'bottom' else TN[0])
    for s in SIDES:
        paint('lantern', 3, s, lambda i, j, w, hh, s=s: TN[0] if j == 0 else TN[1] if j == 1 else
              TN[1] if s == 'back' and i == 2 else TN[4] if i == 0 else TN[3] if h(i, j, 50) < 25 else TN[2])
    paint('lantern', 3, 'top', flat(TN[1]))
    paint('lantern', 3, 'bottom', flat(TN[1]))
    for s in ('top', 'bottom', 'left', 'right', 'back'):
        paint('lantern', 4, s, flat(BR[2] if s == 'top' else BR[1]))
    # the lens: a brass ring round a warm glass bead; on the glow layer it is full bright
    lens = lambda i, j, w, hh: LN[1] if (i == 1 and j in (1, 2)) else LN[2] if (i == 1 or j in (1, 2)) else LN[3]
    paint('lantern', 4, 'front', lens)
    paint('lantern', 4, 'front', lens, gx)

    # truncheon: black rubber, a grip band
    for s in ALL:
        paint('truncheon', 0, s, lambda i, j, w, hh: RB[2] if j == 0 else RB[0] if j in (1, 2) else RB[1])

    os.makedirs(TEX, exist_ok=True)
    img.save(os.path.join(TEX, 'night_watchman.png'))
    glow.save(os.path.join(TEX, 'night_watchman_glow.png'))

    egg()
    print('painted', os.path.join(TEX, 'night_watchman.png'))


def egg():
    """The spawn egg: the vanilla egg's shading (borrowed from the Tenant's egg) in the coat's navy, with warm lens-gold
    and brass spots. Writes textures/item/night_watchman_spawn_egg.png and its item model/definition."""
    import json
    ref = Image.open(os.path.join(ROOT, 'textures/item/tenant_spawn_egg.png')).convert('RGBA')
    rp = ref.load()
    img = Image.new('RGBA', ref.size)
    px = img.load()
    ramp = [rgb(c)[:3] for c in ('#161b23', '#1f2631', '#2a3340', '#36414f', '#465363')]
    for y in range(ref.size[1]):
        for x in range(ref.size[0]):
            r, g, b, a = rp[x, y]
            if a:
                px[x, y] = ramp[min(4, int((r + g + b) / 3 / 256 * 5 * 1.15))] + (a,)
    spots = {(5, 5): LN[1], (6, 5): LN[2], (5, 6): LN[3], (9, 8): LN[2], (10, 8): LN[3], (9, 9): BR[1],
             (6, 11): BR[2], (7, 11): BR[1], (8, 4): BR[3], (10, 11): LN[3]}
    for (x, y), c in spots.items():
        if rp[x, y][3]:
            px[x, y] = rgb(c)
    img.save(os.path.join(ROOT, 'textures/item/night_watchman_spawn_egg.png'))
    with open(os.path.join(ROOT, 'models/item/night_watchman_spawn_egg.json'), 'w') as f:
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "backrooms:item/night_watchman_spawn_egg"}}, f, indent=2)
    with open(os.path.join(ROOT, 'items/night_watchman_spawn_egg.json'), 'w') as f:
        json.dump({"model": {"type": "minecraft:model", "model": "backrooms:item/night_watchman_spawn_egg"}}, f, indent=2)


if __name__ == '__main__':
    main()
