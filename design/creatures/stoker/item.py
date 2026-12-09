#!/usr/bin/env python3
"""The valve chain's sprite (16x16): a length of iron chain looped from the top left, a padlock hanging at the
bottom right. Palette from vanilla's iron chain; outline a same-hue dark; light from the top left.

  python3 item.py
"""
import os
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../src/main/resources/assets/backrooms/textures/item/valve_chain.png')
O = (0x1b, 0x1d, 0x24, 255)          # outline
D = (0x3a, 0x40, 0x4f, 255)          # dark iron
M = (0x5b, 0x62, 0x73, 255)          # mid
L = (0x87, 0x8f, 0xa1, 255)          # light
H = (0xb9, 0xc0, 0xcc, 255)          # highlight
B1 = (0x7a, 0x5f, 0x25, 255)         # brass keyhole shade
B2 = (0xc9, 0xa4, 0x4c, 255)

img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
px = img.load()


def link(x, y, flat):
    """A chain link at (x, y): seen face on (a 3x4 ring) or edge on (a 1x4 bar), outlined."""
    if flat:
        for j in range(4):
            for i in range(3):
                edge = i in (0, 2) or j in (0, 3)
                if edge:
                    px[x + i, y + j] = L if (i == 0 or j == 0) else D
        for (i, j) in ((-1, 0), (-1, 1), (-1, 2), (-1, 3), (3, 0), (3, 1), (3, 2), (3, 3), (0, -1), (1, -1), (2, -1), (0, 4), (1, 4), (2, 4)):
            if 0 <= x + i < 16 and 0 <= y + j < 16 and px[x + i, y + j][3] == 0:
                px[x + i, y + j] = O
    else:
        for j in range(4):
            px[x + 1, y + j] = H if j == 0 else M
        for j in range(-1, 5):
            for i in (0, 2):
                if 0 <= y + j < 16 and px[x + i, y + j][3] == 0:
                    px[x + i, y + j] = O
        for j in (-1, 4):
            if 0 <= y + j < 16 and px[x + 1, y + j][3] == 0:
                px[x + 1, y + j] = O


# a diagonal run of links, alternating face-on and edge-on, from the top left down to the padlock's shackle
for k, (x, y) in enumerate([(1, 1), (3, 3), (4, 5), (6, 6), (7, 8)]):
    link(x, y, k % 2 == 0)

# the padlock: shackle (an arch) and body
sx, sy = 9, 8
for (i, j) in ((0, 1), (0, 2), (1, 0), (2, 0), (3, 1), (3, 2)):
    px[sx + i, sy + j] = L if i < 2 else M
for (i, j) in ((-1, 1), (-1, 2), (0, 0), (1, -1), (2, -1), (3, 0), (4, 1), (4, 2), (1, 1), (2, 1)):
    if px[sx + i, sy + j][3] == 0:
        px[sx + i, sy + j] = O
bx, by = 8, 11
for j in range(4):
    for i in range(6):
        c = M
        if j == 0:
            c = L
        if i == 0:
            c = L if j == 0 else M
        if i == 5 or j == 3:
            c = D
        px[bx + i, by + j] = c
px[bx + 2, by + 1] = B2
px[bx + 2, by + 2] = B1
for j in range(-1, 5):
    for i in range(-1, 7):
        x, y = bx + i, by + j
        if 0 <= x < 16 and 0 <= y < 16 and px[x, y][3] == 0:
            px[x, y] = O
img.save(OUT)
print('wrote', OUT)
