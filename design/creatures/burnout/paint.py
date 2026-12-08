#!/usr/bin/env python3
"""Paints the Burnout from `cube entity faces backrooms:burnout` (needs a cube server on $CUBE_SOCKET).

Skin: black rubber cable wound round every limb (diagonal bands, a dull highlight on each turn), copper where the
wire ends fray, and Level 1's green-enamel lamp for a head: chipped and rusted outside, a grimy shade inside and a
grey dead bulb. Glow layers: burnout_filament.png (the broken filament, a dim orange always on) and
burnout_flare.png (the whole bulb and the inside of the shade, drawn by the game only while it winds up or burns).

  python3 paint.py
"""
import os
import subprocess
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../src/main/resources/assets/backrooms')
TEX = os.path.join(ROOT, 'textures/entity/burnout')
CUBE = os.path.expanduser('~/Workspace/exocortex/helper-tools/cube/cube')

C = '#0e0f11 #15161a #1c1e22 #25272c #31343a'.split()          # rubber, dark to light
CU = '#5e3a1f #7f4f2b #a5683a #c98a52'.split()                 # copper
GRN = '#2c3d33 #36493d #405547 #4b6152'.split()                # lamp enamel (block/industrial_lamp_shade)
RUST = '#4a3322 #6d5a3e'.split()
IN = '#3c3b34 #55534a #6e6b5e #8a8676'.split()                 # inside the shade, grime to bare
BULB = '#3f413f #535652 #6a6d69 #858884'.split()


def faces():
    out = subprocess.run([CUBE, 'entity', 'faces', 'backrooms:burnout'], capture_output=True, text=True, check=True).stdout
    F = {}
    for line in out.splitlines():
        p = line.split()
        if len(p) == 7 and not line.startswith('#'):
            F[(p[0], int(p[1]), p[2])] = tuple(map(int, p[3:]))
    return F


def rgb(c, a=255):
    return tuple(int(c[i:i + 2], 16) for i in (1, 3, 5)) + (a,)


def main():
    F = faces()
    img = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
    filament = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
    flare = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
    px = img.load()

    def rect(part, cube, name):
        return F[(part, cube, name)]

    def paint(part, cube, name, fn, target=px):
        x0, y0, w, h = rect(part, cube, name)
        for j in range(h):
            for i in range(w):
                c = fn(i, j, w, h)
                if c is not None:
                    target[x0 + i, y0 + j] = c if isinstance(c, tuple) else rgb(c)

    def cable(phase=0, slope=1):
        """Wound cable: diagonal turns 3 px apart, the upper edge of each turn catching a little light."""
        def fn(i, j, w, h):
            t = (j + slope * i + phase) % 3
            return C[3] if t == 0 else C[1] if t == 1 else C[2]
        return fn

    def flat(c):
        return lambda i, j, w, h: c

    sides = ('front', 'back', 'left', 'right')
    # ---- body: wound diagonally, the waist coil wound the other way and a shade lighter
    for n, s in enumerate(sides):
        paint('body', 0, s, cable(n))
    paint('body', 0, 'top', flat(C[2]))
    paint('body', 0, 'bottom', flat(C[0]))
    for n, s in enumerate(sides):
        paint('body', 1, s, lambda i, j, w, h: C[4] if (i - j) % 4 == 0 else C[3] if j == 0 else C[2])
    paint('body', 1, 'top', lambda i, j, w, h: C[3] if (i + j) % 3 else C[4])
    paint('body', 1, 'bottom', flat(C[1]))

    # ---- arms and legs: cable, darker toward the feet
    for part in ('right_arm', 'right_leg'):
        for n, s in enumerate(sides):
            base = cable(n, -1 if part.endswith('leg') else 1)
            paint(part, 0, s, lambda i, j, w, h, b=base: C[1] if j >= h - 3 and b(i, j, w, h) == C[3] else b(i, j, w, h))
        paint(part, 0, 'top', flat(C[2]))
        paint(part, 0, 'bottom', flat(C[0]))
    for part in ('left_wire_outer', 'left_wire_inner', 'left_wire_front',
                 'right_wire_outer', 'right_wire_inner', 'right_wire_front'):
        for s in sides:
            # insulation for the first two pixels, then bare copper with a bright nick near the end
            paint(part, 0, s, lambda i, j, w, h, s=s: C[2] if j < 2 else CU[3] if j == h - 2 and s == 'front'
                  else CU[2] if (j + (s == 'left')) % 2 else CU[1])
        paint(part, 0, 'top', flat(C[2]))
        paint(part, 0, 'bottom', flat(CU[0]))

    # ---- head: stem (cable), cap and dome and rim (enamel), the rim's front is the inside of the shade
    for s in sides + ('top', 'bottom'):
        paint('head', 0, s, flat(C[2]))

    def enamel(seed):
        def fn(i, j, w, h):
            v = (i * 7 + j * 13 + seed * 5) % 17
            if v == 0:
                return RUST[1]
            if v == 9 and j > 0:
                return RUST[0]
            return GRN[3] if j == 0 else GRN[2] if (i + j + seed) % 5 else GRN[1]
        return fn

    for cube in (1, 2, 3):
        for n, s in enumerate(('back', 'left', 'right', 'top', 'bottom')):
            paint('head', cube, s, enamel(cube * 3 + n))
    for cube in (1, 2):
        paint('head', cube, 'front', flat(GRN[0]))   # hidden behind the next ring out
    # the rim, edge-on round the opening; the shade's inside darkens toward the bulb hole
    paint('head', 3, 'front', lambda i, j, w, h: GRN[2] if i in (0, w - 1) or j in (0, h - 1)
          else IN[0] if 2 <= i <= w - 3 and 2 <= j <= h - 3 else IN[(i * 3 + j) % 2 + 1]
          if (i * 5 + j * 3) % 7 else IN[3])
    # the bulb: dull grey glass, a little lighter on its top edge, soot round the base
    for s in ('left', 'right', 'top', 'bottom', 'back'):
        paint('head', 4, s, lambda i, j, w, h, s=s: BULB[3] if s == 'top' else BULB[1] if j == h - 1 else BULB[2])
    paint('head', 4, 'front', lambda i, j, w, h: BULB[0] if (i, j) == (1, 1) else BULB[2] if j == 0 else BULB[1])

    # round the shade off: cut the rim's and dome's corners (an octagon from the front), and the ends of their sides
    def clear(part, cube, name, cells):
        x0, y0, w, h = rect(part, cube, name)
        for i, j in cells(w, h):
            px[x0 + i, y0 + j] = (0, 0, 0, 0)

    for cube, n in ((3, 2), (2, 1)):
        def corners(w, h, n=n):
            out = []
            for a in range(n):
                for b in range(n - a):
                    out += [(a, b), (w - 1 - a, b), (a, h - 1 - b), (w - 1 - a, h - 1 - b)]
            return out
        clear('head', cube, 'front', corners)
        clear('head', cube, 'back', corners)
        for side in ('left', 'right'):
            clear('head', cube, side, lambda w, h, n=n: [(i, j) for i in range(w) for j in list(range(n)) + list(range(h - n, h))])
        for side in ('top', 'bottom'):
            clear('head', cube, side, lambda w, h, n=n: [(i, j) for j in range(h) for i in list(range(n)) + list(range(w - n, w))])

    # ---- the cord: thinner rubber, a faded grey; the plug's body black, its pin brass
    for s in sides + ('top', 'bottom'):
        paint('cord', 0, s, lambda i, j, w, h: C[3] if j % 4 == 0 else C[2])
        paint('plug', 0, s, lambda i, j, w, h: C[4] if j == 0 else C[1])
        paint('plug', 1, s, flat('#a08a45'))

    # ---- glow: the filament, a broken zigzag across the bulb's front, dim orange
    fil = filament.load()
    x0, y0, w, h = rect('head', 4, 'front')
    for (i, j), a in {(0, 1): 120, (1, 1): 150, (2, 0): 110}.items():
        fil[x0 + i, y0 + j] = (255, 140, 48, a)
    # ---- flare: the whole bulb white-hot and the inside of the shade lit round it
    fl = flare.load()
    for s in ('front', 'left', 'right', 'top', 'bottom'):
        x0, y0, w, h = rect('head', 4, s)
        for j in range(h):
            for i in range(w):
                fl[x0 + i, y0 + j] = (255, 236, 196, 255) if s == 'front' else (255, 214, 150, 230)
    x0, y0, w, h = rect('head', 3, 'front')
    for j in range(1, h - 1):
        for i in range(1, w - 1):
            d = max(abs(i - w // 2), abs(j - h // 2))
            fl[x0 + i, y0 + j] = (255, 220, 160, 200 - 50 * d)

    os.makedirs(TEX, exist_ok=True)
    img.save(os.path.join(TEX, 'burnout.png'))
    filament.save(os.path.join(TEX, 'burnout_filament.png'))
    flare.save(os.path.join(TEX, 'burnout_flare.png'))
    egg()


def egg():
    """The spawn egg: the vanilla egg's shading (borrowed from the Tenant's egg) on black rubber, with enamel-green and
    filament-orange spots. Writes textures/item/burnout_spawn_egg.png and its item model/definition."""
    import json
    ref = Image.open(os.path.join(ROOT, 'textures/item/tenant_spawn_egg.png')).convert('RGBA')
    rp = ref.load()
    img = Image.new('RGBA', ref.size)
    px = img.load()
    ramp = [rgb(c)[:3] for c in C]
    for y in range(ref.size[1]):
        for x in range(ref.size[0]):
            r, g, b, a = rp[x, y]
            if a:
                px[x, y] = ramp[min(4, int((r + g + b) / 3 / 256 * 5 * 1.15))] + (a,)
    spots = {(5, 5): GRN[3], (6, 5): GRN[2], (5, 6): GRN[2], (9, 8): GRN[3], (10, 8): GRN[2], (9, 9): GRN[1],
             (6, 11): GRN[2], (7, 11): GRN[1], (8, 4): '#d6843a', (10, 11): '#a5683a', (7, 8): '#d6843a'}
    for (x, y), c in spots.items():
        if rp[x, y][3]:
            px[x, y] = rgb(c)
    img.save(os.path.join(ROOT, 'textures/item/burnout_spawn_egg.png'))
    with open(os.path.join(ROOT, 'models/item/burnout_spawn_egg.json'), 'w') as f:
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "backrooms:item/burnout_spawn_egg"}}, f, indent=2)
    with open(os.path.join(ROOT, 'items/burnout_spawn_egg.json'), 'w') as f:
        json.dump({"model": {"type": "minecraft:model", "model": "backrooms:item/burnout_spawn_egg"}}, f, indent=2)


if __name__ == '__main__':
    main()
