#!/usr/bin/env python3
"""Paints the Hummer's texture (32x32, box UV from `cube entity faces backrooms:hummer`).
Run: python3 paint.py  (writes textures/entity/hummer/hummer.png in the mod's resources)."""
import os
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '../../../src/main/resources/assets/backrooms/textures/entity/hummer/hummer.png')

# dusty beige-grey ramps (dark -> light)
P = {
    '.': None,
    # wing top (dorsal): dusty beige, faint pattern
    'a': (0x5c, 0x55, 0x4a), 'b': (0x7a, 0x71, 0x62), 'c': (0x96, 0x8c, 0x79), 'd': (0xab, 0xa1, 0x8b),
    'e': (0xbe, 0xb5, 0x9f),
    # greyer hindwing
    'g': (0x8a, 0x86, 0x7c), 'h': (0x9e, 0x9a, 0x8f), 'G': (0x74, 0x70, 0x67),
    # underside: paler, plainer
    'u': (0xb9, 0xb1, 0x9d), 'v': (0xc8, 0xc1, 0xae), 'w': (0xa7, 0x9f, 0x8b), 'x': (0xb0, 0xad, 0xa2),
    # body fur
    'f': (0x6a, 0x63, 0x58), 'F': (0x86, 0x7d, 0x6d), 'k': (0xa6, 0x9c, 0x87), 'K': (0xc0, 0xb7, 0xa2),
    # eyes, antenna
    'E': (0x24, 0x21, 0x1e), 'n': (0x86, 0x7b, 0x67), 'N': (0xa9, 0x9d, 0x84),
}

img = Image.new('RGBA', (32, 32), (0, 0, 0, 0))

def put(x0, y0, rows):
    for j, row in enumerate(rows):
        for i, ch in enumerate(row):
            if P[ch] is not None:
                img.putpixel((x0 + i, y0 + j), P[ch] + (255,))

def wing_face(rows_front_to_back_body_to_tip):
    """Designed as rows front->back, columns body->tip; the face rect has the front at the bottom and (for the
    right wing) the tip on the left, so flip both ways."""
    return [r[::-1] for r in rows_front_to_back_body_to_tip[::-1]]

# right wing, top (dorsal). columns: body ... tip; rows: front ... back
WING_TOP = [   # c dusty base, d wing, b one discal spot + the dark outer margin, g/h/G grey hindwing
    "...ddb",
    "cddddb",
    "cdbdb.",
    "cddb..",
    "ccb...",
    "gghG..",
    "ghG...",
    ".G....",
]
WING_BOTTOM = [   # paler and plainer, darker margin
    "...vvw",
    "uvvvvw",
    "uvvvw.",
    "uvvw..",
    "uuw...",
    "xxxw..",
    "xxw...",
    ".w....",
]
# match the outlines exactly
for a, b in zip(WING_TOP, WING_BOTTOM):
    assert [c == '.' for c in a] == [c == '.' for c in b], (a, b)
put(8, 0, wing_face(WING_TOP))
put(14, 0, wing_face(WING_BOTTOM))

# thorax 3x3x3: pale fur with a lighter collar at the front; no checker (it reads as noise)
put(3, 8, ["kkk", "kKk", "KKK"])          # top (front row at the bottom: collar)
put(6, 8, ["kkk", "kKk", "kkk"])          # bottom
put(0, 11, ["KkF", "kkF", "kkk"])         # right side (front on the left)
put(3, 11, ["KKK", "KkK", "kkk"])         # front (collar)
put(6, 11, ["FkK", "Fkk", "kkk"])         # left side
put(9, 11, ["kFk", "FFF", "FFF"])         # back

# head 2x2x2: dark eyes on the sides
put(16, 14, ["kK", "KK"])                 # top
put(18, 14, ["kk", "kk"])                 # bottom
put(14, 16, ["EF", "Ef"])                 # right (front on the left): eye
put(16, 16, ["kk", "Fk"])                 # front
put(18, 16, ["FE", "fE"])                 # left: eye
put(20, 16, ["FF", "FF"])                 # back

# abdomen 2x2x4: segment bands
put(16, 8, ["kk", "FF", "kk", "FF"])      # top (front at the bottom)
put(18, 8, ["KK", "kk", "KK", "kk"])      # bottom
put(12, 12, ["kFkF", "FfFf"])             # right (front on the left)
put(16, 12, ["kk", "FF"])                 # front
put(18, 12, ["FkFk", "fFfF"])             # left (front on the right)
put(22, 12, ["FF", "fF"])                 # back (tip)

# antennae 3x4 planes, feathery: shaft on the inner column, barbs out (right antenna: tip on the left, front at the bottom)
ANT = [  # rows front->back, columns body->outer (shaft in the middle, barbs both sides)
    ".n.",
    "NnN",
    "NnN",
    ".n.",
]
put(4, 14, [r[::-1] for r in ANT[::-1]])
put(7, 14, [r[::-1] for r in ANT[::-1]])

os.makedirs(os.path.dirname(OUT), exist_ok=True)
img.save(OUT)
print(OUT)
