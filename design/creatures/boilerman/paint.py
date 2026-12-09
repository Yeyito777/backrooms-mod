#!/usr/bin/env python3
"""Paints the Boilerman from `cube entity faces backrooms:boilerman` (needs a cube server on $CUBE_SOCKET).

Skin: riveted boiler plate, sooty iron with rust bleeding from the seams and rivet heads in rows; the base a heap of
black glassy slag with a few embers; the flue a corrugated iron hose; the domed head with a brass-rimmed round glass
port; a little furnace door in the chest with a grate. The glow layer: the port's glass and the heart door's grate,
fire-orange, full bright.

  python3 paint.py
"""
import json
import os
import subprocess
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../src/main/resources/assets/backrooms')
TEX = os.path.join(ROOT, 'textures/entity/boilerman')
CUBE = os.path.expanduser('~/Workspace/exocortex/helper-tools/cube/cube')
ID = 'backrooms:boilerman'

IR = '#1b1918 #25221f #302c28 #3c3631 #4a433c'.split()       # sooty iron plate
RU = '#3d2416 #56301b #6f3f22'.split()                        # rust
RV = '#5a524a #6d645a'.split()                                # rivet heads
SL = '#0f0e0d #181614 #221f1c #2d2925'.split()                # slag
EM = '#7a2a10 #b4481a'.split()                                # embers in the slag
FL = '#1f1f20 #2b2b2d #38383a'.split()                        # flue hose
BR = '#4a3814 #6b5320 #8f722f #b39443'.split()                # brass
GW = '#ff8c2a #ffb347 #ffd27a #fff0c0'.split()                # fire glow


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
    img = Image.new('RGBA', (256, 128), (0, 0, 0, 0))
    glow = Image.new('RGBA', (256, 128), (0, 0, 0, 0))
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

    # plate: seams every 8 px with rivets along them, rust bleeding down from the seams, soot toward the top
    def plate(seed, seam=8, shade=0):
        def fn(i, j, w, hh):
            base = 2 + shade
            if j % seam == 0 and j > 0:
                return RV[1] if i % 3 == 1 else IR[max(0, base - 2)]
            if i % seam == 0 and i > 0:
                return RV[0] if j % 3 == 1 else IR[max(0, base - 1)]
            # rust streaks running down from a seam in a few columns
            if h(i, 0, seed) < 12 and j % seam in (1, 2, 3):
                return RU[1] if j % seam == 1 else RU[0]
            if j < 1:
                base += 1
            if (i // 3 + j // 4 + seed) % 7 == 0:
                base -= 1
            return IR[max(0, min(4, base))]
        return fn

    for c in range(5):
        for s in ALL:
            sh = 1 if s == 'top' else -1 if s == 'bottom' else 0
            paint('body', c, s, plate(10 + c * 7 + len(s), seam=8 if c == 0 else 4, shade=sh))
    # the heart's furnace door: an iron frame round a barred grate; the bars dark, the gaps glowing
    def door(i, j, w, hh):
        if i in (0, w - 1) or j in (0, hh - 1):
            return IR[4] if j == 0 else IR[1]
        return IR[0] if i % 2 == 1 else None
    paint('body', 3, 'front', lambda i, j, w, hh: door(i, j, w, hh) or GW[0 if j > hh - 3 else 1])
    paint('body', 3, 'front', lambda i, j, w, hh: None if door(i, j, w, hh) else GW[1 if j > hh - 3 else 2], gx)

    # head: a riveted dome, the crown, the safety valve in brass, the port: a brass rim round a fire-lit glass
    for s in ALL:
        paint('head', 0, s, plate(60 + len(s), seam=6, shade=1 if s == 'top' else 0))
        paint('head', 1, s, plate(70 + len(s), seam=5, shade=1))
        paint('head', 2, s, lambda i, j, w, hh: BR[3] if j == 0 else BR[1])
        if s != 'front':
            paint('head', 3, s, lambda i, j, w, hh: BR[1] if j == hh - 1 else BR[2])

    def port(i, j, w, hh):
        if i in (0, w - 1) or j in (0, hh - 1):
            return BR[3] if (i == 0 or j == 0) else BR[1]
        return None
    paint('head', 3, 'front', lambda i, j, w, hh: port(i, j, w, hh) or (GW[3] if (i, j) in ((2, 2), (3, 2), (2, 3)) else GW[2] if 2 <= i <= 5 and 2 <= j <= 5 else GW[1]))
    paint('head', 3, 'front', lambda i, j, w, hh: None if port(i, j, w, hh) else (GW[3] if (i, j) in ((2, 2), (3, 2), (2, 3)) else GW[2] if 2 <= i <= 5 and 2 <= j <= 5 else GW[1]), gx)

    # arms: plate, the fists heavier and darker with big rivets
    for arm in ('right_arm', 'left_arm', 'right_forearm', 'left_forearm'):
        for s in ALL:
            paint(arm, 0, s, plate(90 + len(arm) + len(s), seam=5, shade=1 if s == 'top' else 0))
    for fist in ('right_forearm', 'left_forearm'):
        for s in ALL:
            paint(fist, 1, s, lambda i, j, w, hh, s=s: RV[1] if (i % 4 == 1 and j % 4 == 1) else IR[0] if s == 'bottom' else IR[1] if h(i, j, 5) < 30 else IR[2])

    # base: black glassy slag heaped up, a few embers; the spread flatter and darker
    def slag(seed):
        def fn(i, j, w, hh):
            v = h(i, j, seed)
            if v < 2 and j > 1:
                return EM[1] if (i + j) % 2 else EM[0]
            if j == 0:
                return SL[3]
            return SL[1] if (i // 2 + j // 3 + seed) % 5 else SL[2]
        return fn
    for c in (0, 1):
        for s in ALL:
            paint('base', c, s, slag(120 + c * 9 + len(s)))
    # flue: corrugated hose, a brass-bound iron collar where it goes into the firebox
    for s in ALL:
        paint('flue', 0, s, lambda i, j, w, hh, s=s: FL[0] if (j if s in ('left', 'right', 'top', 'bottom') else i) % 2 == 0 else FL[2] if s == 'top' else FL[1])
        paint('flue', 1, s, lambda i, j, w, hh: BR[1] if (i + j) % 4 == 0 else IR[2])

    os.makedirs(TEX, exist_ok=True)
    img.save(os.path.join(TEX, 'boilerman.png'))
    glow.save(os.path.join(TEX, 'boilerman_glow.png'))
    egg()
    print('painted', os.path.join(TEX, 'boilerman.png'))


def egg():
    """The spawn egg: the vanilla egg's shading (from the Tenant's egg) in sooty iron, with fire and rust spots."""
    ref = Image.open(os.path.join(ROOT, 'textures/item/tenant_spawn_egg.png')).convert('RGBA')
    rp = ref.load()
    img = Image.new('RGBA', ref.size)
    px = img.load()
    ramp = [rgb(c)[:3] for c in ('#1b1918', '#25221f', '#302c28', '#3c3631', '#4a433c')]
    for y in range(ref.size[1]):
        for x in range(ref.size[0]):
            r, g, b, a = rp[x, y]
            if a:
                px[x, y] = ramp[min(4, int((r + g + b) / 3 / 256 * 5 * 1.15))] + (a,)
    spots = {(5, 5): GW[2], (6, 5): GW[1], (5, 6): GW[0], (9, 8): RU[2], (10, 8): RU[1], (9, 9): GW[1],
             (6, 11): RU[2], (7, 11): GW[0], (8, 4): BR[2], (10, 11): GW[1]}
    for (x, y), c in spots.items():
        if rp[x, y][3]:
            px[x, y] = rgb(c)
    img.save(os.path.join(ROOT, 'textures/item/boilerman_spawn_egg.png'))
    with open(os.path.join(ROOT, 'models/item/boilerman_spawn_egg.json'), 'w') as f:
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "backrooms:item/boilerman_spawn_egg"}}, f, indent=2)
    with open(os.path.join(ROOT, 'items/boilerman_spawn_egg.json'), 'w') as f:
        json.dump({"model": {"type": "minecraft:model", "model": "backrooms:item/boilerman_spawn_egg"}}, f, indent=2)


if __name__ == '__main__':
    main()
