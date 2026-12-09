#!/usr/bin/env python3
"""The air bladder's sprite (16x16): the Bellows' lung, a wrinkled grey-pink sack swollen with air, its neck a ring of
off-white cartilage at the top right, tied off with a turn of cord. Palette from the Bellows' hide (paint.py); light
from the top left.

  python3 item.py
"""
import os
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../src/main/resources/assets/backrooms/textures/item/air_bladder.png')


def c(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


O = c('#241a19')                                     # outline
HIDE = [c(x) for x in '#4a3b39 #5e4b48 #75605a #8e766d #a99086'.split()]
BLOTCH = c('#7f4e48')
CART = [c(x) for x in '#7d7464 #a39985 #c8bea6'.split()]
CORD = [c(x) for x in '#4b3a22 #7a6238'.split()]

img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
px = img.load()

# the sack: an egg leaning to the bottom left, centre (6.5, 9), radii 5.6 x 5
cx, cy, rx, ry = 6.6, 9.2, 5.7, 5.2
inside = set()
for y in range(16):
    for x in range(16):
        dx, dy = (x + 0.5 - cx) / rx, (y + 0.5 - cy) / ry
        if dx * dx + dy * dy <= 1.0:
            inside.add((x, y))
for (x, y) in inside:
    dx, dy = (x + 0.5 - cx) / rx, (y + 0.5 - cy) / ry
    light = -0.55 * dx - 0.65 * dy + 0.35 * (1 - dx * dx - dy * dy)      # top-left light, rounded
    k = 1 + int(round(light * 2.2))
    if (x + 2 * y) % 5 == 0 and 0 < k < 4:                                # wrinkles
        k -= 1
    px[x, y] = HIDE[max(0, min(4, k))]
for (x, y) in ((4, 11), (5, 11), (8, 12), (3, 8)):
    if (x, y) in inside:
        px[x, y] = BLOTCH
px[4, 6] = HIDE[4]
px[5, 5] = HIDE[4]

# the neck: cartilage rings up to the top right, a tied cord round it
neck = [(10, 5), (11, 4), (12, 3), (13, 2)]
for i, (x, y) in enumerate(neck):
    for (a, b) in ((0, 0), (1, 0), (0, 1), (1, 1)):
        px[x + a, y + b] = CART[2 if (a == 0 and b == 0) else (1 if i % 2 == 0 else 0)]
for (x, y) in ((11, 5), (12, 4)):
    px[x, y] = CORD[1]
px[12, 5] = CORD[0]
px[13, 4] = CORD[0]
px[14, 2] = CART[0]
px[14, 1] = O

# outline everything
solid = {(x, y) for y in range(16) for x in range(16) if px[x, y][3]}
for (x, y) in list(solid):
    for (a, b) in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        nx, ny = x + a, y + b
        if 0 <= nx < 16 and 0 <= ny < 16 and (nx, ny) not in solid:
            px[nx, ny] = O

img.save(OUT)
print('wrote', OUT)
