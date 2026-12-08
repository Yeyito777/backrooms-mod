#!/usr/bin/env python3
"""Paints the Stowaway from `cube entity faces backrooms:stowaway` (needs a cube server on $CUBE_SOCKET).

Skin: the box is Level 1's cardboard (block/cardboard_box_side's four browns, a strip of packing tape, a grimy
bottom edge and a dark gap under the front flap); legs and pincers are pale grey chitin, darker at the joints and
tips; the eye-beads are near black. Glow layer stowaway_eyes.png: the two beads' fronts in a dim greenish eyeshine,
the only part seen in the dark.

  python3 paint.py
"""
import os
import subprocess
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../src/main/resources/assets/backrooms')
TEX = os.path.join(ROOT, 'textures/entity/stowaway')
CUBE = os.path.expanduser('~/Workspace/exocortex/helper-tools/cube/cube')

CB = '#8a5f30 #9a6c38 #b07c42 #bd894c #c69355'.split()   # cardboard, dark to light (block/cardboard_box_side + 1 darker)
TAPE = '#c9a868 #d9b877 #e4c78a'.split()                 # brown packing tape (block/cardboard_box_top)
GAP = '#1e150c #2c1f12'.split()                          # the dark inside the box
CH = '#5f5850 #7d756a #978e81 #ada395 #c1b8a9'.split()   # chitin, dark to light
EYE = '#14110e #2a2520'.split()
SHINE = '#8f9468'


def faces():
    out = subprocess.run([CUBE, 'entity', 'faces', 'backrooms:stowaway'], capture_output=True, text=True, check=True).stdout
    F = {}
    for line in out.splitlines():
        p = line.split()
        if len(p) >= 7 and not line.startswith('#'):
            F[(p[0], int(p[1]), p[2])] = tuple(map(int, p[3:7]))
    return F


def rgb(c, a=255):
    return tuple(int(c[i:i + 2], 16) for i in (1, 3, 5)) + (a,)


def main():
    F = faces()
    img = Image.new('RGBA', (64, 32), (0, 0, 0, 0))
    glow = Image.new('RGBA', (64, 32), (0, 0, 0, 0))
    px, gx = img.load(), glow.load()

    def paint(part, cube, name, fn, target=px):
        if (part, cube, name) not in F:
            return
        x0, y0, w, h = F[(part, cube, name)]
        for j in range(h):
            for i in range(w):
                c = fn(i, j, w, h)
                if c is not None:
                    target[x0 + i, y0 + j] = rgb(c)

    def card(seed):
        """Cardboard like block/cardboard_box_side: a quiet mix of its shades, a grimy bottom row."""
        def fn(i, j, w, h):
            v = ((i * 73856093) ^ (j * 19349663) ^ (seed * 83492791)) % 256
            if j == h - 1:
                return CB[1] if v % 3 else CB[0]
            return CB[1] if v < 16 else CB[2] if v < 80 else CB[4] if v < 135 else CB[3]
        return fn

    sides = ('left', 'right', 'back')
    for n, s in enumerate(sides):
        base = card(n + 1)
        # tape runs over the top edge and 2 px down each side's middle
        paint('body', 0, s, lambda i, j, w, h, b=base: TAPE[1] if j < 2 and w // 2 - 1 <= i <= w // 2 and s in ('left', 'right') else b(i, j, w, h))
    # front: the gap under the open flap is dark across the top two rows, the bead eyes sit in it
    paint('body', 0, 'front', lambda i, j, w, h: (GAP[0] if j == 0 else GAP[1]) if j < 2 else card(4)(i, j, w, h))
    # top: two flaps meeting down the middle (taped over), the front strip shows the inside where the flap is up
    def top(i, j, w, h):
        if j >= h - 3:
            return GAP[0] if j == h - 1 else GAP[1]   # the open front, seen from above
        if i in (w // 2 - 1, w // 2):
            return TAPE[2] if (j % 4) == 1 else TAPE[1]
        return card(9)(i, j, w, h + 1)
    paint('body', 0, 'top', top)
    paint('body', 0, 'bottom', lambda i, j, w, h: CB[0] if (i * 3 + j) % 4 else CB[1])
    # the flap: outside (top) cardboard with tape over its middle, inside (bottom) darker and stained
    paint('flap', 0, 'top', lambda i, j, w, h: TAPE[1] if i in (w // 2 - 1, w // 2) else card(7)(i, j, w, h + 1))
    paint('flap', 0, 'bottom', lambda i, j, w, h: CB[1] if (i * 5 + j) % 6 else CB[0])

    for cube in (0, 1):
        for s in ('top', 'bottom', 'left', 'right', 'back'):
            paint('eyes', cube, s, lambda i, j, w, h: EYE[1])
        paint('eyes', cube, 'front', lambda i, j, w, h: EYE[0])
        paint('eyes', cube, 'front', lambda i, j, w, h: SHINE, gx)

    def chitin(i, j, w, h, along_h):
        # lighter on top, a dark band at each end (the joints) and darkest at a shin's foot
        t = j if along_h else i
        n = h if along_h else w
        if t == n - 1:
            return CH[0]
        if t == 0:
            return CH[1]
        return CH[3] if (t + i + j) % 3 else CH[2]

    for side in ('left', 'right'):
        for name in ('front', 'middle', 'hind'):
            for s in ('front', 'back', 'left', 'right'):
                paint(f'{side}_{name}_leg', 0, s, lambda i, j, w, h: CH[3] if j == 0 else CH[2])
                paint(f'{side}_{name}_shin', 0, s, lambda i, j, w, h: chitin(i, j, w, h, True))
            paint(f'{side}_{name}_leg', 0, 'top', lambda i, j, w, h: CH[4] if (i % 2) else CH[3])
            paint(f'{side}_{name}_leg', 0, 'bottom', lambda i, j, w, h: CH[1])
            paint(f'{side}_{name}_shin', 0, 'top', lambda i, j, w, h: CH[2])
            paint(f'{side}_{name}_shin', 0, 'bottom', lambda i, j, w, h: CH[0])
        p = f'{side}_pincer'
        for s in ('top', 'bottom', 'front', 'back', 'left', 'right'):
            paint(p, 0, s, lambda i, j, w, h, s=s: CH[0] if s == 'front' else CH[1] if s == 'bottom'
                  else (CH[1] if (s == 'top' and j == 0) or (s in ('left', 'right') and i == 0) else CH[3]))

    os.makedirs(TEX, exist_ok=True)
    img.save(os.path.join(TEX, 'stowaway.png'))
    glow.save(os.path.join(TEX, 'stowaway_eyes.png'))

    egg()
    print('painted', TEX)


def egg():
    """The spawn egg: the vanilla egg's shading (borrowed from the Tenant's egg) in cardboard, chitin-grey spots and a
    strip of tape. Writes textures/item/stowaway_spawn_egg.png and its item model/definition."""
    import json
    ref = Image.open(os.path.join(ROOT, 'textures/item/tenant_spawn_egg.png')).convert('RGBA')
    rp = ref.load()
    img = Image.new('RGBA', ref.size)
    px = img.load()
    ramp = [rgb(c)[:3] for c in CB]
    for y in range(ref.size[1]):
        for x in range(ref.size[0]):
            r, g, b, a = rp[x, y]
            if a:
                px[x, y] = ramp[min(4, int((r + g + b) / 3 / 256 * 5 * 1.15))] + (a,)
    spots = {(5, 6): CH[3], (6, 6): CH[2], (9, 9): CH[3], (10, 9): CH[2], (9, 10): CH[1], (6, 11): CH[2],
             (7, 4): TAPE[2], (8, 4): TAPE[1], (7, 5): TAPE[1], (8, 5): TAPE[0]}
    for (x, y), c in spots.items():
        if rp[x, y][3]:
            px[x, y] = rgb(c)
    img.save(os.path.join(ROOT, 'textures/item/stowaway_spawn_egg.png'))
    with open(os.path.join(ROOT, 'models/item/stowaway_spawn_egg.json'), 'w') as f:
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "backrooms:item/stowaway_spawn_egg"}}, f, indent=2)
    with open(os.path.join(ROOT, 'items/stowaway_spawn_egg.json'), 'w') as f:
        json.dump({"model": {"type": "minecraft:model", "model": "backrooms:item/stowaway_spawn_egg"}}, f, indent=2)


if __name__ == '__main__':
    main()
