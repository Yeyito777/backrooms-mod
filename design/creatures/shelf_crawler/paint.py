#!/usr/bin/env python3
"""Paints the Shelf crawler from `cube entity faces backrooms:shelf_crawler` (needs a cube server on $CUBE_SOCKET).

Skin: the grey of dust on a top shelf, lighter on its back where the dust lies, darker underneath and at every
joint; knobs of spine down its back; fingers darkening to near-black tips. A small blind head: no eyes, a dark slit of
a mouth and a slack jaw. No glow: in the dark it is unseen; a light finds it.

  python3 paint.py
"""
import json
import os
import subprocess
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../src/main/resources/assets/backrooms')
TEX = os.path.join(ROOT, 'textures/entity/shelf_crawler')
CUBE = os.path.expanduser('~/Workspace/exocortex/helper-tools/cube/cube')

SK = '#4f4c46 #66625a #7d786e #939083 #a8a497 #bab6a9'.split()   # dusty skin, dark to light
DK = '#2b2925 #3a3732'.split()                                   # mouth, fingertips


def faces():
    out = subprocess.run([CUBE, 'entity', 'faces', 'backrooms:shelf_crawler'], capture_output=True, text=True, check=True).stdout
    F = {}
    for line in out.splitlines():
        p = line.split()
        if len(p) >= 7 and not line.startswith('#'):
            F[(p[0], int(p[1]), p[2])] = tuple(map(int, p[3:7]))
    return F


def rgb(c, a=255):
    return tuple(int(c[i:i + 2], 16) for i in (1, 3, 5)) + (a,)


def h(i, j, seed):
    return ((i * 73856093) ^ (j * 19349663) ^ (seed * 83492791)) % 256


def main():
    F = faces()
    img = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
    px = img.load()

    def paint(part, cube, name, fn):
        if (part, cube, name) not in F:
            return
        x0, y0, w, hh = F[(part, cube, name)]
        for j in range(hh):
            for i in range(w):
                c = fn(i, j, w, hh)
                if c is not None:
                    px[x0 + i, y0 + j] = rgb(c)

    def skin(seed, base=3):
        """Mottled dusty skin around shade `base`: mostly base, some one darker or lighter."""
        def fn(i, j, w, hh):
            v = h(i, j, seed)
            return SK[base - 1] if v < 40 else SK[base + 1] if v > 215 else SK[base]
        return fn

    sides = ('left', 'right', 'front', 'back')
    # body: dusty back, sides shading down to a dark belly
    paint('body', 0, 'top', skin(1, 4))
    paint('body', 0, 'bottom', skin(2, 1))
    for n, s in enumerate(sides):
        paint('body', 0, s, lambda i, j, w, hh, n=n: SK[4] if j == 0 else SK[1] if j == hh - 1 else skin(3 + n, 3)(i, j, w, hh))
    # spine: knobs every other pixel along its length
    paint('body', 1, 'top', lambda i, j, w, hh: SK[5] if j % 2 == 0 else SK[3])
    for s in sides:
        paint('body', 1, s, lambda i, j, w, hh: SK[4] if i % 2 == 0 else SK[2])
    # head: blind; the front has a dark slit of a mouth along its bottom and two shallow dents where eyes would be
    for n, s in enumerate(('left', 'right', 'back', 'top')):
        paint('head', 0, s, skin(10 + n, 3 if s != 'top' else 4))
    paint('head', 0, 'bottom', skin(15, 1))

    def face(i, j, w, hh):
        if j == hh - 1:
            return DK[0] if 0 < i < w - 1 else SK[2]
        if j == 1 and i in (1, w - 2):
            return SK[2]
        return SK[4] if j == 0 else SK[3]
    paint('head', 0, 'front', face)
    paint('jaw', 0, 'top', lambda i, j, w, hh: DK[1] if 0 < i < w - 1 else SK[2])
    for s in ('left', 'right', 'front', 'back', 'bottom'):
        paint('jaw', 0, s, skin(20, 2))

    # limbs: lighter along the top, a dark band at each joint end; fingers dark-tipped
    for side in ('left', 'right'):
        for name in ('front', 'hind'):
            up, fa = f'{side}_{name}_upper', f'{side}_{name}_forearm'
            for s in sides:
                # upper limb runs along x: the elbow end is its last column (left) / first (right)
                paint(up, 0, s, lambda i, j, w, hh, s=s: SK[1] if (i == w - 1 or i == 0) and s in ('front', 'back')
                      else SK[4] if j == 0 else SK[2] if j == hh - 1 else SK[3])
                paint(fa, 0, s, lambda i, j, w, hh: SK[1] if j == 0 or j == hh - 1 else SK[2] if j > hh - 4 else
                      (SK[3] if h(i, j, 31) > 60 else SK[4]))
            paint(up, 0, 'top', skin(32, 4))
            paint(up, 0, 'bottom', skin(33, 1))
            paint(fa, 0, 'top', lambda i, j, w, hh: SK[1])
            paint(fa, 0, 'bottom', lambda i, j, w, hh: SK[0])
            for f in range(3):
                fp = f'{side}_{name}_finger{f}'
                for s in ('left', 'right', 'top', 'bottom'):
                    # along z: the tip is the front end (column 0 seen from the side... dark for the last 2 px)
                    paint(fp, 0, s, lambda i, j, w, hh, s=s: DK[0] if (i < 2 if s in ('left', 'top', 'bottom') else i >= w - 2) else SK[2])
                paint(fp, 0, 'front', lambda i, j, w, hh: DK[0])
                paint(fp, 0, 'back', lambda i, j, w, hh: SK[2])

    os.makedirs(TEX, exist_ok=True)
    img.save(os.path.join(TEX, 'shelf_crawler.png'))
    egg()
    print('painted', TEX)


def egg():
    """The spawn egg: the vanilla egg's shading (from the Tenant's egg) in dusty grey with rack-blue spots."""
    ref = Image.open(os.path.join(ROOT, 'textures/item/tenant_spawn_egg.png')).convert('RGBA')
    rp = ref.load()
    img = Image.new('RGBA', ref.size)
    px = img.load()
    ramp = [rgb(c)[:3] for c in SK[1:]]
    for y in range(ref.size[1]):
        for x in range(ref.size[0]):
            r, g, b, a = rp[x, y]
            if a:
                px[x, y] = ramp[min(4, int((r + g + b) / 3 / 256 * 5 * 1.15))] + (a,)
    spots = {(5, 6): '#31608f', (6, 6): '#1f3f63', (9, 9): '#3b6fa1', (10, 9): '#31608f', (9, 10): '#1f3f63',
             (6, 11): '#31608f', (8, 4): DK[0], (7, 8): DK[1]}
    for (x, y), c in spots.items():
        if rp[x, y][3]:
            px[x, y] = rgb(c)
    img.save(os.path.join(ROOT, 'textures/item/shelf_crawler_spawn_egg.png'))
    with open(os.path.join(ROOT, 'models/item/shelf_crawler_spawn_egg.json'), 'w') as f:
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "backrooms:item/shelf_crawler_spawn_egg"}}, f, indent=2)
    with open(os.path.join(ROOT, 'items/shelf_crawler_spawn_egg.json'), 'w') as f:
        json.dump({"model": {"type": "minecraft:model", "model": "backrooms:item/shelf_crawler_spawn_egg"}}, f, indent=2)


if __name__ == '__main__':
    main()
