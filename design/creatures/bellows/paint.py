#!/usr/bin/env python3
"""Paints the Bellows from `cube entity faces backrooms:bellows` (needs a cube server on $CUBE_SOCKET).

Hide: grey-pink and wrinkled like old scalded skin, mottled with redder blotches, darker in the folds between the big
pleats and stained grey with soot along the top. Snout: rings of off-white cartilage, ridged. Lip: wet red-pink,
puckered round a black mouth. No glow: in a dark tunnel you hear it long before you could see it.

  python3 paint.py
"""
import json
import os
import subprocess
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../src/main/resources/assets/backrooms')
TEX = os.path.join(ROOT, 'textures/entity/bellows')
CUBE = os.path.expanduser('~/Workspace/exocortex/helper-tools/cube/cube')
ID = 'backrooms:bellows'

HIDE = '#3e3231 #524240 #66534f #7a645e #8e766d'.split()
BLOTCH = '#6e4440 #7f4e48'.split()
SOOT = '#2c2827 #383331'.split()
CART = '#7d7464 #958b78 #ada28c #c2b8a0'.split()
LIP = '#5a2424 #74302d #8f4039 #a5524a'.split()
HOLE = '#0d0807 #170e0c'.split()


def faces():
    out = subprocess.run([CUBE, 'entity', 'faces', ID], capture_output=True, text=True, check=True).stdout
    F = {}
    for line in out.splitlines():
        p = line.split()
        if len(p) >= 7 and not line.startswith('#') and p[1].isdigit():
            F[(p[0], int(p[1]), p[2])] = tuple(map(int, p[3:7]))
    return F


def rgb(c, a=255):
    return tuple(int(c[i:i + 2], 16) for i in (1, 3, 5)) + (a,)


def h(i, j, s=0):
    v = (i * 374761393 + j * 668265263 + s * 2147483647) & 0xFFFFFFFF
    v = ((v ^ (v >> 13)) * 1274126177) & 0xFFFFFFFF
    return (v ^ (v >> 16)) % 97


def hide(seed, base=2, top_soot=False):
    """Wrinkled hide: horizontal creases every few rows (a darker row, a lighter one above), blotches, soot on top."""
    def fn(i, j, w, hh):
        r = h(i, j, seed)
        crease = (j + h(i // 5, 0, seed) % 3) % 5
        b = base
        if crease == 0:
            b -= 1
        elif crease == 4:
            b += 1
        if r < 6:
            b -= 1
        if h(i // 3, j // 3, seed + 3) < 7 and r < 60:
            return BLOTCH[r % 2]
        if top_soot and j < 2 and r < 70:
            return SOOT[r % 2]
        return HIDE[max(0, min(4, b))]
    return fn


def main():
    F = faces()
    img = Image.new('RGBA', (256, 256), (0, 0, 0, 0))
    px = img.load()
    SIDES = ('front', 'back', 'left', 'right')
    ALL = SIDES + ('top', 'bottom')

    def paint(part, cube, name, fn):
        if (part, cube, name) not in F:
            return
        x0, y0, w, hh = F[(part, cube, name)]
        for j in range(hh):
            for i in range(w):
                c = fn(i, j, w, hh)
                if c is not None:
                    px[x0 + i, y0 + j] = c if isinstance(c, tuple) else rgb(c)

    big = ('body', 'fold2', 'fold4')
    small = ('fold1', 'fold3', 'fold5')
    for k, part in enumerate(big):
        for n in ALL:
            paint(part, 0, n, hide(11 + k, 2, top_soot=(n == 'top')))
    for k, part in enumerate(small):
        for n in ALL:
            paint(part, 0, n, hide(21 + k, 1))     # the folds sit back in shadow
    for n in ALL:
        paint('face', 0, n, hide(31, 2, top_soot=(n == 'top')))

    def cart(seed):
        def fn(i, j, w, hh):
            r = h(i, j, seed)
            b = 2 if (i + j) % 3 else 1
            if j == 0 or i == 0:
                b += 1
            if r < 8:
                b -= 1
            return CART[max(0, min(3, b))]
        return fn
    for c in range(3):
        for n in ALL:
            paint('snout', c, n, cart(41 + c))

    def lip(front):
        def fn(i, j, w, hh):
            if front:
                cx, cy = (w - 1) / 2, (hh - 1) / 2
                d = max(abs(i - cx), abs(j - cy))
                if d < 1.6:
                    return HOLE[h(i, j, 5) % 2]
                if d < 2.6:
                    return LIP[0] if (i + j) % 2 else LIP[1]       # the pucker's folds into the mouth
            r = h(i, j, 51)
            return LIP[2 + (r < 30)] if r < 80 else LIP[1]
        return fn
    for n in ALL:
        paint('lip', 0, n, lip(n == 'front'))

    os.makedirs(TEX, exist_ok=True)
    img.save(os.path.join(TEX, 'bellows.png'))
    egg()
    print('painted', os.path.join(TEX, 'bellows.png'))


def egg():
    """The spawn egg: the vanilla egg's shading (from the Tenant's egg) in hide, blotched, a cartilage ring spot."""
    ref = Image.open(os.path.join(ROOT, 'textures/item/tenant_spawn_egg.png')).convert('RGBA')
    rp = ref.load()
    img = Image.new('RGBA', ref.size)
    p = img.load()
    ramp = [rgb(c)[:3] for c in HIDE]
    for y in range(ref.size[1]):
        for x in range(ref.size[0]):
            r, g, b, a = rp[x, y]
            if a:
                p[x, y] = ramp[min(4, int((r + g + b) / 3 / 256 * 5 * 1.15))] + (a,)
    spots = {(5, 6): BLOTCH[1], (6, 6): BLOTCH[0], (9, 10): BLOTCH[1], (8, 8): CART[2], (9, 8): CART[1], (8, 9): HOLE[0]}
    for (x, y), c in spots.items():
        if rp[x, y][3]:
            p[x, y] = rgb(c)
    img.save(os.path.join(ROOT, 'textures/item/bellows_spawn_egg.png'))
    with open(os.path.join(ROOT, 'models/item/bellows_spawn_egg.json'), 'w') as f:
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "backrooms:item/bellows_spawn_egg"}}, f, indent=2)
    with open(os.path.join(ROOT, 'items/bellows_spawn_egg.json'), 'w') as f:
        json.dump({"model": {"type": "minecraft:model", "model": "backrooms:item/bellows_spawn_egg"}}, f, indent=2)


if __name__ == '__main__':
    main()
