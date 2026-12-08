#!/usr/bin/env python3
"""Paints the Linesman from `cube entity faces backrooms:linesman` (needs a cube server on $CUBE_SOCKET).

Skin: black rubber cable for the core, limbs and leads (like the Burnout's, wound the other way); brown-glazed
porcelain insulators, crazed and chipped to the white clay at the rims; galvanised steel gaffs; copper clamps; an
aqua glass bell for a head, darker where the glass is thick. Glow: linesman_glow.png (a dim arc in the bell, always:
what you see of it in the dark) and linesman_arc.png (the bell and the clamps white-blue, while it discharges and
while it fries).

  python3 paint.py
"""
import json
import os
import subprocess
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../src/main/resources/assets/backrooms')
TEX = os.path.join(ROOT, 'textures/entity/linesman')
CUBE = os.path.expanduser('~/Workspace/exocortex/helper-tools/cube/cube')
ID = 'backrooms:linesman'

C = '#0e0f11 #15161a #1c1e22 #25272c #31343a'.split()          # rubber (the Burnout's)
GLAZE = '#3e2516 #573421 #70452b #8a5735 #a26a43'.split()     # brown porcelain glaze
CLAY = '#c9bfa8 #ddd4bf'.split()                               # bare porcelain at chips
STEEL = '#4e5256 #6b6f73 #8d9296 #aab0b4'.split()
CU = '#5e3a1f #7f4f2b #a5683a #c98a52'.split()
GLASS = '#1f4a44 #2d6a5f #3f877a #5aa392 #7cc4b0'.split()     # old aqua insulator glass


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
    v = (i * 374761393 + j * 668265263 + s * 2147483647) & 0xFFFFFFFF
    v = ((v ^ (v >> 13)) * 1274126177) & 0xFFFFFFFF
    return (v ^ (v >> 16)) % 97


def main():
    F = faces()
    img = Image.new("RGBA", (128, 64), (0, 0, 0, 0))
    glow = Image.new("RGBA", (128, 64), (0, 0, 0, 0))
    arc = Image.new("RGBA", (128, 64), (0, 0, 0, 0))
    px = img.load()
    SIDES = ('front', 'back', 'left', 'right')
    ALL = SIDES + ('top', 'bottom')
    parts = sorted({k[0] for k in F})

    def paint(part, cube, name, fn, target=None):
        if (part, cube, name) not in F:
            return
        t = target if target is not None else px
        x0, y0, w, hh = F[(part, cube, name)]
        for j in range(hh):
            for i in range(w):
                c = fn(i, j, w, hh)
                if c is not None:
                    t[x0 + i, y0 + j] = c if isinstance(c, tuple) else rgb(c)

    def cable(phase=0):
        def fn(i, j, w, hh):
            tt = (j - i + phase) % 3
            return C[3] if tt == 0 else C[1] if tt == 1 else C[2]
        return fn

    # rubber: core, limbs, leads
    for part in parts:
        if part in ('body', 'head') or part.endswith('gaff') or part.endswith('clamp'):
            continue
        for n, s in enumerate(ALL):
            paint(part, 0, s, cable(n))
    for n, s in enumerate(ALL):
        paint('body', 0, s, cable(n))

    # insulators: glaze, lighter on top edges, crazing, chips to clay on the rims
    def glaze(seed):
        def fn(i, j, w, hh):
            r = h(i, j, seed)
            if j == 0 and r < 14:
                return CLAY[0] if r < 7 else CLAY[1]
            c = 3 if j == 0 else 2
            if r > 88:
                c -= 1
            if (i + seed) % 5 == 0 and j > 0:
                c = 1
            return GLAZE[c]
        return fn
    for cube in (1, 2, 3, 4):
        for n, s in enumerate(ALL):
            paint('body', cube, s, glaze(cube * 7 + n))
        paint('body', cube, 'top', lambda i, j, w, hh, cube=cube: GLAZE[4] if (i in (0, w - 1) or j in (0, hh - 1)) and h(i, j, cube) > 20 else GLAZE[3])
        paint('body', cube, 'bottom', lambda i, j, w, hh: GLAZE[1])

    # the bell: aqua glass, thicker (darker) at the crown and the skirt's lip; the mouth underneath dark with a ring
    for cube, base in ((0, 1), (1, 2), (2, 3)):
        for n, s in enumerate(SIDES):
            paint('head', cube, s, lambda i, j, w, hh, base=base, n=n: GLASS[base + 1] if (j == 0 and h(i, j, n) > 60) else
                  GLASS[base - 1] if j == hh - 1 else GLASS[base])
        paint('head', cube, 'top', lambda i, j, w, hh, base=base: GLASS[base])
    paint('head', 2, 'bottom', lambda i, j, w, hh: GLASS[0] if 1 <= i <= w - 2 and 1 <= j <= hh - 2 else GLASS[2])
    paint('head', 0, 'bottom', lambda i, j, w, hh: GLASS[0])
    paint('head', 1, 'bottom', lambda i, j, w, hh: GLASS[1])

    # gaffs: steel, a bright edge; clamps: copper with steel teeth
    for part in parts:
        if part.endswith('gaff'):
            for cube in (0, 1):
                for s in ALL:
                    paint(part, cube, s, lambda i, j, w, hh, s=s: STEEL[3] if s == 'top' else STEEL[1] if j == hh - 1 else STEEL[2])
        if part.endswith('clamp'):
            for s in ALL:
                paint(part, 0, s, lambda i, j, w, hh, s=s: STEEL[2] if j == hh - 1 else CU[3] if j == 0 else CU[2] if i % 2 == 0 else CU[1])

    # glow: a dim arc inside the bell's mouth (its underside), and a faint line of it through the glass sides
    g = glow.load()
    x0, y0, w, hh = F[('head', 2, 'bottom')]
    for (i, j), a in {(w // 2, hh // 2): 200, (w // 2 - 1, hh // 2): 140, (w // 2, hh // 2 - 1): 120, (w // 2 + 1, hh // 2 + 1): 90}.items():
        g[x0 + i, y0 + j] = (150, 230, 255, a)
    for s in SIDES:
        x0, y0, w, hh = F[('head', 2, s)]
        g[x0 + w // 2, y0 + hh - 2] = (120, 210, 240, 110)
    # arc: the whole bell and the clamps lit white-blue
    a = arc.load()
    for cube in (0, 1, 2):
        for s in ALL:
            x0, y0, w, hh = F[('head', cube, s)]
            for j in range(hh):
                for i in range(w):
                    a[x0 + i, y0 + j] = (200, 240, 255, 210 if s == 'bottom' else 150)
    for part in parts:
        if part.endswith('clamp'):
            for s in ALL:
                x0, y0, w, hh = F[(part, 0, s)]
                for j in range(hh):
                    for i in range(w):
                        a[x0 + i, y0 + j] = (220, 245, 255, 230)

    os.makedirs(TEX, exist_ok=True)
    img.save(os.path.join(TEX, 'linesman.png'))
    glow.save(os.path.join(TEX, 'linesman_glow.png'))
    arc.save(os.path.join(TEX, 'linesman_arc.png'))
    egg()


def egg():
    """The spawn egg: the vanilla egg's shading on brown glaze, aqua-glass spots."""
    ref = Image.open(os.path.join(ROOT, 'textures/item/tenant_spawn_egg.png')).convert('RGBA')
    rp = ref.load()
    img = Image.new('RGBA', ref.size)
    p = img.load()
    ramp = [rgb(c)[:3] for c in GLAZE]
    for y in range(ref.size[1]):
        for x in range(ref.size[0]):
            r, g, b, al = rp[x, y]
            if al:
                p[x, y] = ramp[min(4, int((r + g + b) / 3 / 256 * 5 * 1.15))] + (al,)
    spots = {(5, 5): GLASS[4], (6, 5): GLASS[3], (5, 6): GLASS[3], (9, 8): GLASS[4], (10, 8): GLASS[3], (9, 9): GLASS[2],
             (6, 11): C[2], (7, 11): C[1], (8, 4): GLASS[3], (10, 11): C[2]}
    for (x, y), c in spots.items():
        if rp[x, y][3]:
            p[x, y] = rgb(c)
    img.save(os.path.join(ROOT, 'textures/item/linesman_spawn_egg.png'))
    with open(os.path.join(ROOT, 'models/item/linesman_spawn_egg.json'), 'w') as f:
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "backrooms:item/linesman_spawn_egg"}}, f, indent=2)
    with open(os.path.join(ROOT, 'items/linesman_spawn_egg.json'), 'w') as f:
        json.dump({"model": {"type": "minecraft:model", "model": "backrooms:item/linesman_spawn_egg"}}, f, indent=2)


if __name__ == '__main__':
    main()
