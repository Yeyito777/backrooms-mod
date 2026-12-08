#!/usr/bin/env python3
"""The Key Ring item sprite (16x16, the Custodian's drop): a brass ring with three keys hanging from it, two brass and
one steel, outlined in a dark shade of their own hue, lit from the top left. Writes textures/item/key_ring.png and
its item model and definition.

  python3 key_ring.py
"""
import json
import math
import os
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../src/main/resources/assets/backrooms')
BRASS = [(74, 52, 16), (122, 90, 28), (166, 126, 44), (207, 168, 72), (240, 210, 120)]
STEEL = [(50, 54, 58), (92, 98, 104), (138, 145, 150), (186, 192, 196), (226, 230, 232)]


def main():
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    px = img.load()
    fill = {}   # (x, y) -> (ramp, shade)

    # the ring: a one-pixel brass band round a wide hole, lighter toward the top left
    cx, cy = 5.5, 5.5
    for y in range(16):
        for x in range(16):
            d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
            if 2.9 <= d <= 3.75:
                lit = ((cx - (x + 0.5)) + (cy - (y + 0.5))) / d   # +1 at the top left
                fill[(x, y)] = (BRASS, 3 if lit > 0.6 else 2 if lit > -0.6 else 1)

    def key(bow, shaft, teeth, ramp):
        """A key: a 2x2 bow, a one-pixel shaft, and its teeth a shade darker."""
        bx, by = bow
        for (dx, dy) in ((0, 0), (1, 0), (0, 1), (1, 1)):
            fill[(bx + dx, by + dy)] = (ramp, 3 if (dx, dy) == (0, 0) else 2)
        for i, p in enumerate(shaft):
            fill[p] = (ramp, 3 if i == 0 else 2)
        for p in teeth:
            fill[p] = (ramp, 1)

    # hanging from the ring's lower right: a brass key out to the right, a steel one down the diagonal, a brass one
    # straight down
    key((10, 8), [(12, 9), (13, 9), (14, 9)], [(13, 10), (14, 10)], BRASS)
    key((9, 11), [(11, 12), (12, 13), (13, 14)], [(12, 14)], STEEL)
    key((6, 11), [(6, 13), (6, 14), (6, 15)], [(7, 14), (7, 15)], BRASS)

    for (x, y), (ramp, s) in fill.items():
        if 0 <= x < 16 and 0 <= y < 16:
            px[x, y] = ramp[s] + (255,)
    # outline: every empty pixel touching a filled one takes the darkest shade of its neighbour's metal
    for y in range(16):
        for x in range(16):
            if (x, y) in fill:
                continue
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                n = fill.get((x + dx, y + dy))
                if n:
                    px[x, y] = n[0][0] + (255,)
                    break
    # one bright glint on the ring's top left
    px[3, 3] = BRASS[4] + (255,)
    img.save(os.path.join(ROOT, 'textures/item/key_ring.png'))
    with open(os.path.join(ROOT, 'models/item/key_ring.json'), 'w') as f:
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "backrooms:item/key_ring"}}, f, indent=2)
    with open(os.path.join(ROOT, 'items/key_ring.json'), 'w') as f:
        json.dump({"model": {"type": "minecraft:model", "model": "backrooms:item/key_ring"}}, f, indent=2)


if __name__ == '__main__':
    main()
