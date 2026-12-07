#!/usr/bin/env python3
"""Paints the Tenant's skin and its eye glow from `cube entity faces backrooms:tenant` (needs a cube server on
$CUBE_SOCKET). The skin is the Level 0 wallpaper's own ramp with its faint vertical stripe (a dark column
beside a light one), lighter on top edges, darker underneath, and the baseboard's damp brown staining the
lower legs. The glow layer is two single warm-white pixels.

  python3 paint.py          writes textures/entity/tenant/tenant.png and tenant_eyes.png
"""
import os
import subprocess
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../src/main/resources/assets/backrooms')
TEX = os.path.join(ROOT, 'textures/entity/tenant')

# backrooms:block/wallpaper (Y2..Y6) and the damp band of the baseboard below it (Y0, Y1)
Y0, Y1, Y2, Y3, Y4, Y5, Y6 = '#9a884d #ac9a59 #c5b46d #cdbc74 #d3c37b #d9c982 #e0d18b'.split()
# baseboard browns, dark to light
B0, B1, B2, B3, B4 = '#624e30 #76603c #8b7248 #9c8254 #aa8f5e'.split()
EYE = (240, 232, 206, 112)   # warm white at ~45%: the eyes pipeline alpha-blends, so it stays dim


def faces():
    out = subprocess.run(['cube', 'entity', 'faces', 'backrooms:tenant'], capture_output=True, text=True,
                         check=True).stdout
    F = {}
    W = H = None
    for line in out.splitlines():
        if line.startswith('#') or not line.strip():
            continue
        p = line.split()
        if len(p) == 7:
            F[(p[0], int(p[1]), p[2])] = tuple(map(int, p[3:]))
    return F


def rgb(c):
    return tuple(int(c[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


def main():
    F = faces()
    w = max(x + fw for x, y, fw, fh in F.values())
    h = max(y + fh for x, y, fw, fh in F.values())
    w = 64 if w <= 64 else 128
    h = 32 if h <= 32 else 64
    img = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    glow = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    px = img.load()

    def face(part, cube, name, grid):
        x0, y0, fw, fh = F[(part, cube, name)]
        assert len(grid) == fh and all(len(r) == fw for r in grid), (part, name, fw, fh)
        for j, row in enumerate(grid):
            for i, c in enumerate(row):
                px[x0 + i, y0 + j] = rgb(c)

    def fill(fw, fh, c):
        return [[c] * fw for _ in range(fh)]

    def clumps(g, spots, c):
        for i, j in spots:
            if 0 <= j < len(g) and 0 <= i < len(g[0]):
                g[j][i] = c
        return g

    def striped(fw, fh, cols, base=Y4, top=Y5, bottom=Y2):
        """Wallpaper skin: cols maps column -> colour for the whole height (the stripe)."""
        g = fill(fw, fh, base)
        for i, c in cols.items():
            for j in range(fh):
                g[j][i] = c
        for i in range(fw):
            g[0][i] = top
            g[-1][i] = bottom
        return g

    # ---- body: 6 x 16 front/back, 3 x 16 sides
    front = striped(7, 16, {1: Y2, 2: Y6})
    clumps(front, [(4, 3), (4, 4), (5, 9), (3, 12), (4, 12), (0, 7), (6, 5)], Y5)
    clumps(front, [(5, 5), (3, 8), (0, 13), (6, 11)], Y3)
    face('body', 0, 'front', front)
    back = striped(7, 16, {4: Y2, 5: Y6})
    clumps(back, [(1, 4), (1, 5), (0, 11), (6, 8), (2, 13)], Y5)
    clumps(back, [(2, 9), (5, 13)], Y3)
    face('body', 0, 'back', back)
    for side, col in (('right', 0), ('left', 1)):
        g = striped(2, 16, {col: Y2}, base=Y3, top=Y4)
        clumps(g, [(1, 5), (0, 10)], Y4)
        face('body', 0, side, g)
    face('body', 0, 'top', fill(7, 2, Y5))
    face('body', 0, 'bottom', fill(7, 2, Y1))

    # ---- head: small, smooth, no features (the eyes are only on the glow layer)
    hf = fill(5, 7, Y5)
    for i in range(5):
        hf[0][i] = Y6
        hf[6][i] = Y3
    hf[1][0] = Y6
    hf[5][4] = Y4
    face('head', 1, 'front', hf)
    for side in ('right', 'left'):
        g = fill(4, 7, Y4)
        for i in range(4):
            g[0][i] = Y5
            g[6][i] = Y2
        face('head', 1, side, g)
    hb = striped(5, 7, {2: Y3}, base=Y4, top=Y5, bottom=Y2)
    face('head', 1, 'back', hb)
    face('head', 1, 'top', clumps(fill(5, 4, Y5), [(1, 1), (3, 2)], Y6))
    face('head', 1, 'bottom', fill(5, 4, Y1))
    for name in ('front', 'back', 'right', 'left'):
        face('head', 0, name, [[Y2, Y2]] * 2)
    face('head', 0, 'top', fill(2, 2, Y2))
    face('head', 0, 'bottom', fill(2, 2, Y2))

    # ---- legs: 3 x 19 front/back, 2 x 19 sides; the damp stain rises unevenly from the feet
    def leg(fw, stripe, rise):
        g = striped(fw, 19, stripe, top=Y4, bottom=B1)
        for i in range(fw):
            r = rise[i % len(rise)]                      # rows of stain in this column
            for k in range(r):
                j = 18 - k
                g[j][i] = (B1 if k < 2 else B2 if k < 4 else B3 if k < 5 else Y0 if k < r - 1 else Y1)
        return g

    face('right_leg', 0, 'front', leg(3, {0: Y5, 2: Y3}, [7, 6, 8]))
    face('right_leg', 0, 'back', leg(3, {0: Y3, 2: Y5}, [6, 8, 7]))
    face('right_leg', 0, 'right', leg(2, {0: Y2, 1: Y6}, [8, 6]))
    face('right_leg', 0, 'left', leg(2, {1: Y3}, [6, 7]))
    face('right_leg', 0, 'top', fill(3, 2, Y4))
    face('right_leg', 0, 'bottom', fill(3, 2, B0))

    # ---- arms: 2 x 20; the hands (last rows) a shade darker, handled things
    def arm(stripe):
        g = striped(2, 20, stripe, base=Y4, top=Y5, bottom=Y2)
        for j in range(16, 19):
            for i in range(2):
                if g[j][i] in (Y4, Y5):
                    g[j][i] = Y3
        return g

    face('right_arm', 0, 'front', arm({1: Y5}))
    face('right_arm', 0, 'back', arm({0: Y3}))
    face('right_arm', 0, 'right', arm({0: Y2, 1: Y6}))
    face('right_arm', 0, 'left', arm({1: Y3}))
    face('right_arm', 0, 'top', fill(2, 2, Y5))
    face('right_arm', 0, 'bottom', fill(2, 2, Y2))

    # ---- fingers: long, skin-coloured, grey-brown at the tips
    for side in ('right', 'left'):
        for f in ('outer', 'inner', 'back'):
            key = f'{side}_finger_{f}'
            x0, y0, fw, fh = F[(key, 0, 'front')]
            for name in ('front', 'back', 'right', 'left'):
                g = fill(1, fh, Y3)
                g[-1][0] = Y0
                g[-2][0] = Y1 if fh > 4 else Y2
                face(key, 0, name, g)
            face(key, 0, 'top', [[Y3]])
            face(key, 0, 'bottom', [[Y0]])

    os.makedirs(TEX, exist_ok=True)
    img.save(os.path.join(TEX, 'tenant.png'))

    # ---- glow: two pinpoints, close together and a little high on the blank face
    gp = glow.load()
    x0, y0, fw, fh = F[('head', 1, 'front')]
    for i in (1, 3):
        gp[x0 + i, y0 + 2] = EYE
    glow.save(os.path.join(TEX, 'tenant_eyes.png'))
    print('wrote', os.path.join(TEX, 'tenant.png'), os.path.join(TEX, 'tenant_eyes.png'), f'{w}x{h}')


if __name__ == '__main__':
    main()
