#!/usr/bin/env python3
"""Paints the Stoker from `cube entity faces backrooms:stoker` (needs a cube server on $CUBE_SOCKET).

Skin: soot-black, with the faint brown of old burns showing through on the arms and legs. Apron: thick leather,
scorched darker at the hem and in a burnt patch, a pale stitched seam. Mask: riveted iron, rust in the seams, the
slit black. Gauntlets and boots: oiled black leather. Key: the valve key's iron. Glow (stoker_glow.png): the slit lit
orange from inside, the one thing of it you see in a dark tunnel.

  python3 paint.py
"""
import os
import subprocess
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../src/main/resources/assets/backrooms')
TEX = os.path.join(ROOT, 'textures/entity/stoker')
CUBE = os.path.expanduser('~/Workspace/exocortex/helper-tools/cube/cube')
ID = 'backrooms:stoker'

SOOT = '#151312 #1e1b19 #282421 #332e2a #3f3933'.split()
BURN = '#3e2a22 #4d342a'.split()
LEATHER = '#2c1e15 #3a281c #4a3424 #5a412d #6b4f37'.split()
SCORCH = '#1a1310 #241a14'.split()
STITCH = '#6f5d45'
IRON = '#25272a #303336 #3b3e42 #474b4f #575c61'.split()
RUST = '#5a3420 #6e4127'.split()
BLACK = '#0c0b0a #161413 #201d1b'.split()
GLOW = ['#ff9a2e', '#ffc25a', '#e86a18']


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


def ramp(pal, seed, base=2, top=True, bottom_dark=True):
    def fn(i, j, w, hh):
        b = base
        if top and j == 0:
            b += 1
        if bottom_dark and j == hh - 1 and hh > 2:
            b -= 1
        r = h(i, j, seed)
        if r < 10:
            b -= 1
        elif r > 88:
            b += 1
        return pal[max(0, min(len(pal) - 1, b))]
    return fn


def main():
    F = faces()
    img = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
    glow = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
    px, gx = img.load(), glow.load()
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

    def skin(seed, burns=0):
        base = ramp(SOOT, seed)

        def fn(i, j, w, hh):
            if burns and h(i, j, seed + 7) < burns:
                return BURN[h(i, j, seed + 9) % 2]
            return base(i, j, w, hh)
        return fn

    # torso and hump: soot skin; the apron covers the front, its straps cross the back
    for n in ALL:
        paint('body', 0, n, skin(11, 4))
        paint('body', 1, n, skin(12, 3))

    def strap(i, j, w, hh):
        if i in (1, w - 2):
            return LEATHER[1 + (j % 3 == 0)]
        return None
    paint('body', 0, 'back', strap)
    paint('body', 1, 'back', lambda i, j, w, hh: LEATHER[2] if i in (1, w - 2) else None)
    paint('body', 1, 'front', lambda i, j, w, hh: LEATHER[2] if i in (1, w - 2) else None)

    # apron: leather, scorched toward the hem, a burnt patch, a stitched seam down one side
    def apron(seed):
        base = ramp(LEATHER, seed)

        def fn(i, j, w, hh):
            if j >= hh - 3 and h(i, j, seed) < 30 + (j - (hh - 3)) * 25:
                return SCORCH[h(i, j, seed + 1) % 2]
            if 9 <= j <= 12 and 4 <= i <= 6 and h(i, j, seed + 2) < 60:
                return SCORCH[1]
            if i == 1 and 2 <= j < hh - 3 and j % 3 == 0:
                return STITCH
            if j == 0:
                return LEATHER[3]
            return base(i, j, w, hh)
        return fn
    for n in ALL:
        paint('apron', 0, n, apron(21) if n in ('front', 'back') else ramp(LEATHER, 22, 1))

    # head: neck soot; mask riveted iron, rust at the seams, rivets lighter; slit black with the glow behind it
    for n in ALL:
        paint('head', 0, n, skin(31))

    def mask(seed, front=False):
        def fn(i, j, w, hh):
            r = h(i, j, seed)
            b = 2
            if j == 0:
                b = 3
            if j == hh - 1:
                b = 1
            if (i in (0, w - 1)) and (j in (1, hh - 2)):
                return IRON[4]                       # rivets at the corners
            if r < 4 or (j == hh - 2 and r < 30):
                return RUST[r % 2]
            if r > 90:
                b += 1
            if front and j == 3 and 1 <= i <= w - 2:
                return BLACK[0]                      # the slit
            if front and j == hh - 1 and i % 2 == 1:
                return IRON[3]                       # rivets along the chin
            return IRON[b]
        return fn
    for n in ALL:
        paint('head', 1, n, mask(41, front=(n == 'front')))
        paint('head', 2, n, ramp(IRON, 42, 3))
    paint('head', 1, 'front', lambda i, j, w, hh: rgb(GLOW[i % 3]) if j == 3 and 1 <= i <= w - 2 else None, target=gx)

    # arms and legs: soot skin with old burns, gauntlets and boots black leather
    for part in ('right_arm', 'left_arm'):
        for n in ALL:
            paint(part, 0, n, skin(51, 6))
    for part in ('right_forearm', 'left_forearm'):
        for n in ALL:
            paint(part, 0, n, skin(52, 6))
            paint(part, 1, n, ramp(BLACK, 53, 1))
    for part in ('right_leg', 'left_leg'):
        for n in ALL:
            paint(part, 0, n, skin(61, 3))
            paint(part, 1, n, ramp(BLACK, 62, 1))

    # key: iron, darker down the shaft, the socket worn bright at its mouth
    for n in ALL:
        paint('key', 0, n, ramp(IRON, 71, 1))
        paint('key', 1, n, ramp(IRON, 72, 2))
        paint('key', 2, n, ramp(IRON, 73, 2))
    paint('key', 2, 'bottom', lambda i, j, w, hh: IRON[4])

    os.makedirs(TEX, exist_ok=True)
    img.save(os.path.join(TEX, 'stoker.png'))
    glow.save(os.path.join(TEX, 'stoker_glow.png'))

    egg()
    print('painted', os.path.join(TEX, 'stoker.png'))


def egg():
    """The spawn egg: the vanilla egg's shading (from the Tenant's egg) in soot, apron-leather spots, an orange slit."""
    import json
    ref = Image.open(os.path.join(ROOT, 'textures/item/tenant_spawn_egg.png')).convert('RGBA')
    rp = ref.load()
    img = Image.new('RGBA', ref.size)
    p = img.load()
    ramp = [rgb(c)[:3] for c in SOOT]
    for y in range(ref.size[1]):
        for x in range(ref.size[0]):
            r, g, b, a = rp[x, y]
            if a:
                p[x, y] = ramp[min(4, int((r + g + b) / 3 / 256 * 5 * 1.15))] + (a,)
    spots = {(5, 9): LEATHER[3], (6, 9): LEATHER[2], (6, 10): LEATHER[2], (9, 11): LEATHER[3], (10, 11): LEATHER[2],
             (7, 5): GLOW[0], (8, 5): GLOW[1], (9, 5): GLOW[0]}
    for (x, y), c in spots.items():
        if rp[x, y][3]:
            p[x, y] = rgb(c)
    img.save(os.path.join(ROOT, 'textures/item/stoker_spawn_egg.png'))
    with open(os.path.join(ROOT, 'models/item/stoker_spawn_egg.json'), 'w') as f:
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "backrooms:item/stoker_spawn_egg"}}, f, indent=2)
    with open(os.path.join(ROOT, 'items/stoker_spawn_egg.json'), 'w') as f:
        json.dump({"model": {"type": "minecraft:model", "model": "backrooms:item/stoker_spawn_egg"}}, f, indent=2)


if __name__ == '__main__':
    main()
