#!/usr/bin/env python3
"""Paints the Undertow from `cube entity faces backrooms:undertow` (needs a cube server on $CUBE_SOCKET).

Skin: drowned pale, a grey with a little green in it (five shades), mottled darker in blotches, darker underneath and
at the seams; a darker line down the spine. The legs still wear the rags of a blue-grey boiler suit. The head is bald
with a few dark strands, two swollen shut eyes (pale slits with a dark rim) and the inside of the mouth near black.
Long fingers on the flat hands, pale nails. No glow: under the water it is a pale shape on a dark floor.

  python3 paint.py
"""
import json
import os
import subprocess
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../src/main/resources/assets/backrooms')
TEX = os.path.join(ROOT, 'textures/entity/undertow')
CUBE = os.path.expanduser('~/Workspace/exocortex/helper-tools/cube/cube')

SKIN = '#525d58 #66726b #7c8880 #949e95 #aab2a8'.split()   # dark to light
CLOTH = '#252e33 #2f3a40 #3a4850 #47575f'.split()
MOUTH = '#120e0e #2a1a1c #3d2427'.split()
NAIL = '#c4c6b6'
STRAND = '#2a2c28'


def faces():
    out = subprocess.run([CUBE, 'entity', 'faces', 'backrooms:undertow'], capture_output=True, text=True, check=True).stdout
    F = {}
    for line in out.splitlines():
        p = line.split()
        if len(p) >= 7 and not line.startswith('#'):
            F[(p[0], int(p[1]), p[2])] = tuple(map(int, p[3:7]))
    return F


def rgb(c):
    return tuple(int(c[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


def h(i, j, s):
    return ((i * 73856093) ^ (j * 19349663) ^ (s * 83492791)) & 255


def blot(i, j, s):
    """A slow blotch field 0-255: neighbouring pixels agree, so mottling comes in patches, not specks."""
    return (h(i // 2, j // 2, s) + h((i + 1) // 2, (j + 1) // 2, s + 7)) // 2


def main():
    F = faces()
    img = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
    px = img.load()

    def paint(part, name, fn):
        if (part, 0, name) not in F:
            return
        x0, y0, w, hh = F[(part, 0, name)]
        for j in range(hh):
            for i in range(w):
                c = fn(i, j, w, hh)
                if c is not None:
                    px[x0 + i, y0 + j] = rgb(c)

    def skin(seed, under=False, dark_bottom=1):
        def fn(i, j, w, hh):
            b = blot(i, j, seed)
            v = h(i, j, seed + 3)
            if under:
                return SKIN[0] if b < 110 else SKIN[1]
            if dark_bottom and j >= hh - dark_bottom:
                return SKIN[1] if v < 140 else SKIN[0]
            if b < 70:
                return SKIN[2]
            if b > 200:
                return SKIN[4] if v > 100 else SKIN[3]
            return SKIN[3]
        return fn

    def cloth(seed):
        def fn(i, j, w, hh):
            v = h(i, j, seed)
            if j == hh - 1:
                return CLOTH[0]
            return CLOTH[1] if v < 70 else CLOTH[2] if v < 210 else CLOTH[3]
        return fn

    # torso: the back is what shows from above: a spine line down the middle, shoulder blades a shade lighter
    def back(i, j, w, hh):
        if i in (w // 2 - 1, w // 2) and 1 <= j <= hh - 2:
            return SKIN[1] if i == w // 2 else SKIN[2]
        if 2 <= j <= 4 and i in (2, 3, w - 4, w - 3):
            return SKIN[4]
        return skin(1, dark_bottom=0)(i, j, w, hh)
    paint('body', 'top', back)
    paint('body', 'bottom', skin(2, under=True))
    for n, s in enumerate(('left', 'right', 'front', 'back')):
        paint('body', s, skin(3 + n))
    # the waist of the boiler suit: the back face (toward the legs) and the last rows of the top
    paint('body', 'back', lambda i, j, w, hh: cloth(9)(i, j, w, hh) if j >= 1 else CLOTH[3])
    for side in ('left', 'right'):
        for s in ('top', 'left', 'right', 'front', 'back'):
            paint(f'{side}_leg', s, cloth(20 + len(s)))
        paint(f'{side}_leg', 'bottom', lambda i, j, w, hh: CLOTH[0])
        # the bare foot at the end
        paint(f'{side}_leg', 'back', skin(30))
        for part in (f'{side}_arm', f'{side}_forearm'):
            for s in ('top', 'left', 'right', 'front', 'back'):
                paint(part, s, skin(40 + len(part) + len(s)))
            paint(part, 'bottom', skin(50, under=True))
        # hands: long fingers (dark gaps between), pale nails at the front edge
        def hand(i, j, w, hh):
            if i % 2 == 1 and j < hh - 1:
                return SKIN[1]
            if j == 0:
                return NAIL
            return SKIN[3] if j < hh - 1 else SKIN[2]
        paint(f'{side}_hand', 'top', hand)
        paint(f'{side}_hand', 'bottom', lambda i, j, w, hh: SKIN[1] if i % 2 else SKIN[2])
        for s in ('left', 'right', 'front', 'back'):
            paint(f'{side}_hand', s, lambda i, j, w, hh: SKIN[2])
    # head: bald, a few strands, swollen shut eyes, the mouth's roof dark
    def scalp(i, j, w, hh):
        if (i, j) in ((1, 0), (5, 0), (6, 1)):
            return SKIN[2]
        return skin(60, dark_bottom=0)(i, j, w, hh)
    paint('head', 'top', scalp)
    def face(i, j, w, hh):
        # rows: 0 brow, 1 eyes, 2 cheeks, 3-4 upper lip into the open mouth
        if j == 1 and i in (1, 2, 4, 5):
            return SKIN[4]
        if j == 1 and i in (0, 3, 6):
            return SKIN[1]
        if j == 0 and i in (1, 2, 4, 5):
            return SKIN[1]
        if j >= 3:
            return MOUTH[1] if 1 <= i <= w - 2 else SKIN[2]
        return skin(61, dark_bottom=0)(i, j, w, hh)
    paint('head', 'front', face)
    for s in ('left', 'right', 'back'):
        paint('head', s, skin(62 + len(s)))
    paint('head', 'bottom', lambda i, j, w, hh: MOUTH[0] if h(i, j, 70) < 150 else MOUTH[2])
    paint('jaw', 'top', lambda i, j, w, hh: MOUTH[0] if j < hh - 1 else MOUTH[2])
    for s in ('left', 'right', 'front', 'back', 'bottom'):
        paint('jaw', s, skin(80 + len(s), dark_bottom=0))
    os.makedirs(TEX, exist_ok=True)
    img.save(os.path.join(TEX, 'undertow.png'))
    egg()


def egg():
    """The spawn egg: the vanilla egg's shading (borrowed from the Tenant's egg) in the drowned greys, boiler-suit
    blue spots. Writes textures/item/undertow_spawn_egg.png and its item model/definition."""
    ref = Image.open(os.path.join(ROOT, 'textures/item/tenant_spawn_egg.png')).convert('RGBA')
    rp = ref.load()
    out = Image.new('RGBA', ref.size)
    px = out.load()
    ramp = [rgb(c)[:3] for c in SKIN]
    for y in range(ref.size[1]):
        for x in range(ref.size[0]):
            r, g, b, a = rp[x, y]
            if a:
                px[x, y] = ramp[min(4, int((r + g + b) / 3 / 256 * 5 * 1.15))] + (a,)
    for (x, y), c in {(5, 8): CLOTH[2], (6, 8): CLOTH[1], (9, 10): CLOTH[2], (10, 10): CLOTH[3], (9, 11): CLOTH[1], (7, 5): CLOTH[3]}.items():
        if rp[x, y][3]:
            px[x, y] = rgb(c)
    out.save(os.path.join(ROOT, 'textures/item/undertow_spawn_egg.png'))
    with open(os.path.join(ROOT, 'models/item/undertow_spawn_egg.json'), 'w') as f:
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "backrooms:item/undertow_spawn_egg"}}, f, indent=2)
    with open(os.path.join(ROOT, 'items/undertow_spawn_egg.json'), 'w') as f:
        json.dump({"model": {"type": "minecraft:model", "model": "backrooms:item/undertow_spawn_egg"}}, f, indent=2)


if __name__ == '__main__':
    main()
