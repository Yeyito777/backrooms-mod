#!/usr/bin/env python3
"""Spawn egg sprites for the Level 0 creatures: a 16x16 egg in each creature's colours, lit from the top left
with a darker outline, like vanilla's eggs (our own drawing). Run from the repo root."""
from PIL import Image

# rows of the egg's silhouette (x ranges per y), 10 wide, 14 tall, centred
ROWS = {1: (6, 9), 2: (5, 10), 3: (4, 11), 4: (4, 11), 5: (3, 12), 6: (3, 12), 7: (3, 12), 8: (3, 12), 9: (3, 12),
        10: (3, 12), 11: (4, 11), 12: (4, 11), 13: (5, 10), 14: (6, 9)}
EGGS = {  # base, shade, spot, spot shade
    'tenant': ((196, 178, 102), (150, 133, 70), (238, 232, 205), (110, 96, 52)),
    'sop': ((122, 92, 52), (86, 62, 34), (200, 196, 186), (150, 120, 76)),
    'dangler': ((214, 210, 196), (164, 158, 144), (40, 34, 30), (120, 114, 104)),
    'hummer': ((170, 160, 140), (122, 112, 96), (236, 232, 214), (90, 82, 70)),
    'knocker': ((158, 112, 102), (112, 76, 74), (214, 214, 204), (96, 30, 32)),
    'vacancy': ((214, 198, 128), (168, 150, 90), (142, 32, 36), (92, 20, 26)),
    'lookalike': ((176, 180, 186), (124, 128, 136), (204, 164, 130), (122, 92, 72)),
}
SPOTS = [(5, 4), (9, 6), (6, 8), (10, 10), (7, 12), (4, 10)]


def egg(base, shade, spot, spot_shade):
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    inside = {(x, y) for y, (a, b) in ROWS.items() for x in range(a, b + 1)}
    for x, y in inside:
        edge = any((x + dx, y + dy) not in inside for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        lit = (x + y) < 13
        dark = (x - 7) + (y - 7) > 6
        c = shade if edge or dark else base
        if edge:
            c = tuple(int(v * 0.72) for v in shade)
        elif lit and (x + y) < 10:
            c = tuple(min(255, int(v * 1.1)) for v in base)
        im.putpixel((x, y), c + (255,))
    for sx, sy in SPOTS:
        for x, y in ((sx, sy), (sx + 1, sy)):
            if (x, y) in inside and all((x + dx, y + dy) in inside for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                im.putpixel((x, y), (spot if x == sx else spot_shade) + (255,))
    return im


for name, cols in EGGS.items():
    egg(*cols).save(f'src/main/resources/assets/backrooms/textures/item/{name}_spawn_egg.png')
