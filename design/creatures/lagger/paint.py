#!/usr/bin/env python3
"""Paints the Lagger from `cube entity faces backrooms:lagger` (needs a cube server on $CUBE_SOCKET).

Skin: the canvas lagging of the service mains (block/level2/service_lagged: five tans and two greys), so on a pipe
it reads as a patch of lagging; darker straps across it every few pixels the way lagging is bound, a damp darker
underside, and the head, horns and feelers a little fleshier (a pinkish grey). Eye beads near black at the horn tips,
a dark breathing pore on the right of the mantle. No glow: it hides.

  python3 paint.py
"""
import os
import subprocess
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../src/main/resources/assets/backrooms')
TEX = os.path.join(ROOT, 'textures/entity/lagger')
CUBE = os.path.expanduser('~/Workspace/exocortex/helper-tools/cube/cube')

CANVAS = '#7b6f58 #8f8776 #a39a86 #b3aa94 #c0b7a0'.split()  # dark to light (service_lagged)
STRAP = '#6c6962 #5e5b55'.split()
DAMP = '#6f6553 #7b6f58 #857a62'.split()                     # the underside, soaked
FLESH = '#6e605c #85756e #9a8a80 #ad9d91'.split()            # head and horns
EYE = '#1b1714'
PORE = '#3a322b'


def faces():
    out = subprocess.run([CUBE, 'entity', 'faces', 'backrooms:lagger'], capture_output=True, text=True, check=True).stdout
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


def main():
    F = faces()
    img = Image.new('RGBA', (64, 32), (0, 0, 0, 0))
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

    def canvas(seed, strap_every=0, strap_axis='i', damp_rows=0):
        """Canvas: a quiet mix of the mid tans, a lighter weave pixel now and then, straps across, the bottom rows damp."""
        def fn(i, j, w, hh):
            v = h(i, j, seed)
            a = i if strap_axis == 'i' else j
            if strap_every and a % strap_every == strap_every - 2:
                return STRAP[0] if v > 60 else STRAP[1]
            if damp_rows and j >= hh - damp_rows:
                return DAMP[v % 3]
            if j == 0:
                return CANVAS[4] if v > 120 else CANVAS[3]
            return CANVAS[1] if v < 30 else CANVAS[2] if v < 150 else CANVAS[3] if v < 235 else CANVAS[4]
        return fn

    def flesh(seed, dark_rows=1):
        def fn(i, j, w, hh):
            v = h(i, j, seed)
            if j >= hh - dark_rows:
                return FLESH[0] if v < 90 else FLESH[1]
            return FLESH[1] if v < 40 else FLESH[2] if v < 200 else FLESH[3]
        return fn

    def damp(seed):
        def fn(i, j, w, hh):
            v = h(i, j, seed)
            return DAMP[0] if v < 70 else DAMP[1] if v < 190 else DAMP[2]
        return fn

    # middle: sides banded like lagging (straps run across the body: along z on the sides, every 3 px)
    paint('body', 'left', canvas(1, 3, 'i', 1))
    def right(i, j, w, hh):
        if (i, j) in ((3, 1), (3, 2)):
            return PORE
        return canvas(2, 3, 'i', 1)(i, j, w, hh)
    paint('body', 'right', right)
    paint('body', 'top', canvas(3, 3, 'j'))          # the sole, against the pipe: hardly seen
    paint('body', 'bottom', damp(4))                 # the hanging belly seen from below: soaked canvas
    paint('body', 'front', canvas(5, 0, 'i', 1))
    paint('body', 'back', canvas(6, 0, 'i', 1))
    for s in ('left', 'right', 'front', 'back', 'top'):
        paint('tail', s, canvas(10 + len(s), 3 if s in ('left', 'right') else 0, 'i', 1))
        paint('tail_tip', s, canvas(20 + len(s), 0, 'i', 1))
    paint('tail', 'bottom', damp(30))
    paint('tail_tip', 'bottom', damp(31))
    for s in ('left', 'right', 'front', 'back', 'top'):
        paint('head', s, flesh(40 + len(s)))
    paint('head', 'bottom', lambda i, j, w, hh: FLESH[0] if h(i, j, 50) < 120 else FLESH[1])
    # the mouth: a dark slit low on the front
    paint('head', 'front', lambda i, j, w, hh: (FLESH[0] if j == hh - 1 and 1 <= i <= w - 2 else flesh(60)(i, j, w, hh)))
    for side in ('left', 'right'):
        for s in ('left', 'right', 'front', 'back', 'top'):
            paint(f'{side}_horn', s, lambda i, j, w, hh: EYE if j == hh - 1 else FLESH[1] if j == 0 else FLESH[2])
        paint(f'{side}_horn', 'bottom', lambda *a: EYE)
        for s in ('left', 'right', 'front', 'back', 'top', 'bottom'):
            paint(f'{side}_feeler', s, lambda i, j, w, hh: FLESH[1] if s != 'front' else FLESH[0])
        # the lappets: thin canvas skirts cupping the pipe; inside a shade darker
        for s in ('left', 'right'):
            paint(f'{side}_lappet', s, canvas(70 + len(side) + len(s), 3, 'i', 0) if (s == 'left') == (side == 'left')
                  else (lambda i, j, w, hh: DAMP[2] if h(i, j, 80) > 90 else DAMP[1]))
    os.makedirs(TEX, exist_ok=True)
    img.save(os.path.join(TEX, 'lagger.png'))
    egg()


def egg():
    """The spawn egg: the vanilla egg's shading (borrowed from the Tenant's egg) in canvas tans, two strap bands and a
    pink-grey spot. Writes textures/item/lagger_spawn_egg.png and its item model/definition."""
    import json
    ref = Image.open(os.path.join(ROOT, 'textures/item/tenant_spawn_egg.png')).convert('RGBA')
    rp = ref.load()
    img = Image.new('RGBA', ref.size)
    px = img.load()
    ramp = [rgb(c)[:3] for c in CANVAS]
    for y in range(ref.size[1]):
        for x in range(ref.size[0]):
            r, g, b, a = rp[x, y]
            if a:
                px[x, y] = ramp[min(4, int((r + g + b) / 3 / 256 * 5 * 1.15))] + (a,)
                if y in (7, 11) and 0 < x < 15 and rp[x - 1, y][3] and rp[x + 1, y][3]:
                    px[x, y] = rgb(STRAP[0])
    for (x, y), c in {(6, 4): FLESH[2], (7, 4): FLESH[3], (6, 5): FLESH[1]}.items():
        if rp[x, y][3]:
            px[x, y] = rgb(c)
    img.save(os.path.join(ROOT, 'textures/item/lagger_spawn_egg.png'))
    with open(os.path.join(ROOT, 'models/item/lagger_spawn_egg.json'), 'w') as f:
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "backrooms:item/lagger_spawn_egg"}}, f, indent=2)
    with open(os.path.join(ROOT, 'items/lagger_spawn_egg.json'), 'w') as f:
        json.dump({"model": {"type": "minecraft:model", "model": "backrooms:item/lagger_spawn_egg"}}, f, indent=2)


if __name__ == '__main__':
    main()
