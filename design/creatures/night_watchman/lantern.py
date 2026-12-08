#!/usr/bin/env python3
"""The Watchman's Lantern item sprites (16x16, the Night Watchman's drop): a blackened-tin bull's-eye lantern, a
chimney with a little cap, a wire bail over the top, and a round lens in a brass ring on its front. Lit, the lens is a
warm white-gold; with the shutter closed it is dark. Outlined in a dark shade of its own hue, lit from the top left.
Writes textures/item/watchmans_lantern{,_lit}.png, both item models and the item definition (lit while it has
backrooms:lit).

  python3 lantern.py
"""
import json
import os
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../src/main/resources/assets/backrooms')
TIN = [(22, 23, 25), (38, 40, 43), (58, 61, 64), (82, 86, 89), (112, 117, 120)]
BRASS = [(74, 56, 20), (122, 92, 34), (168, 132, 52), (212, 176, 88)]
LENS_LIT = [(224, 150, 62), (246, 204, 112), (255, 236, 176), (255, 250, 228)]
LENS_DARK = [(30, 28, 26), (46, 43, 40), (64, 60, 55), (92, 88, 82)]

# rows of the silhouette: (y, x0, x1) inclusive, by part
BAIL = [(1, 6, 9), (2, 5, 5), (2, 10, 10), (3, 5, 5), (3, 10, 10)]
CAP = [(3, 6, 9)]
CHIMNEY = [(4, 7, 8)]
SHOULDER = [(5, 5, 10)]
BODY = [(y, 4, 11) for y in range(6, 13)]
BASE = [(13, 4, 11), (14, 5, 10)]
LENS_C = (6.5, 8.5)   # lens centre (x, y): left of the body's middle, the lantern turned a little to the right


def draw(lit):
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    px = img.load()
    fill = {}

    def rows(spec, ramp, shade_fn):
        for y, x0, x1 in spec:
            for x in range(x0, x1 + 1):
                fill[(x, y)] = ramp[shade_fn(x, y, x0, x1)]

    rows(BAIL, TIN, lambda x, y, a, b: 3 if y == 1 else 2)
    rows(CAP, TIN, lambda x, y, a, b: 3 if x < 8 else 2)
    rows(CHIMNEY, TIN, lambda x, y, a, b: 2 if x == 7 else 1)
    rows(SHOULDER, TIN, lambda x, y, a, b: 3 if x < 7 else 2)
    # the tin body: a cylinder, lightest a column left of the middle, darker toward the right edge
    col = {4: 2, 5: 3, 6: 4, 7: 3, 8: 2, 9: 2, 10: 1, 11: 1}
    rows(BODY, TIN, lambda x, y, a, b: col[x])
    rows(BASE, BRASS, lambda x, y, a, b: 2 if x < 7 else 1)
    # the lens: a brass ring around a round glass
    lens = LENS_LIT if lit else LENS_DARK
    for y in range(6, 13):
        for x in range(3, 11):
            d = ((x - LENS_C[0]) ** 2 + (y - LENS_C[1]) ** 2) ** 0.5
            if d < 1.0:
                fill[(x, y)] = lens[3 if (x, y) == (6, 8) else 2 if (x, y) in ((7, 8), (6, 9)) else 1]
            elif d <= 1.6:
                fill[(x, y)] = BRASS[3] if (x + y) < 15 else BRASS[1]
    # a seam down the body's right side, soot under the shoulder
    for y in range(6, 13):
        if (10, y) in fill and y % 3 == 0:
            fill[(10, y)] = TIN[0]
    for (x, y), c in fill.items():
        px[x, y] = c + (255,)
    # outline: empty pixels touching the shape get its darkest shade, only where they close the silhouette
    for y in range(16):
        for x in range(16):
            if (x, y) in fill:
                continue
            n = [fill.get((x + dx, y + dy)) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))]
            body = [c for c, (dx, dy) in zip(n, ((1, 0), (-1, 0), (0, 1), (0, -1))) if c is not None and (x + dx, y + dy)[1] >= 4]
            if body and y >= 4:
                px[x, y] = (14, 15, 16, 255)
    return img


def main():
    for lit in (False, True):
        name = 'watchmans_lantern' + ('_lit' if lit else '')
        draw(lit).save(os.path.join(ROOT, 'textures/item', name + '.png'))
        with open(os.path.join(ROOT, 'models/item', name + '.json'), 'w') as f:
            json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "backrooms:item/" + name}}, f, indent=2)
    with open(os.path.join(ROOT, 'items/watchmans_lantern.json'), 'w') as f:
        json.dump({"model": {"type": "minecraft:condition", "property": "minecraft:has_component", "component": "backrooms:lit",
                             "on_true": {"type": "minecraft:model", "model": "backrooms:item/watchmans_lantern_lit"},
                             "on_false": {"type": "minecraft:model", "model": "backrooms:item/watchmans_lantern"}}}, f, indent=2)


if __name__ == '__main__':
    main()
