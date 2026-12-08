"""The loose note's texture: a sheet of yellowed paper lying on the carpet, folded once, pencilled lines.
Paper occupies x 3..12, y 1..13 of the 16x16 sheet (the model's top face maps that region).
Usage: python3 tools/loosenote/paint.py
"""
import os
from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), '../../src/main/resources/assets/backrooms/textures/block/loose_note.png')
PAPER, SHADE, CREASE, EDGE = (236, 231, 212), (225, 219, 199), (212, 205, 184), (198, 191, 170)
INK, INK_LIGHT = (112, 108, 101), (150, 145, 136)

im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
p = im.load()
x0, x1, y0, y1 = 3, 12, 1, 13
for y in range(y0, y1 + 1):
    for x in range(x0, x1 + 1):
        c = PAPER if x < 8 else SHADE  # the fold lifts the right half a touch out of the light
        if x in (x0, x1) or y in (y0, y1):
            c = EDGE
        p[x, y] = c
for y in range(y0 + 1, y1):
    p[8, y] = CREASE
p[x1, y0] = (0, 0, 0, 0)  # dog-eared corner
p[x1 - 1, y0] = EDGE
p[x1, y0 + 1] = EDGE
p[x1 - 1, y0 + 1] = CREASE
# handwriting: short pencil runs, uneven lengths, right half fainter
rows = {3: (4, 7, 9, 11), 5: (4, 6, 9, 10), 7: (5, 7, 9, 11), 9: (4, 7, 9, 10), 11: (4, 5)}
for y, (a, b, *rest) in rows.items():
    for x in range(a, b + 1):
        p[x, y] = INK
    if rest:
        for x in range(rest[0], rest[1] + 1):
            p[x, y] = INK_LIGHT
im.save(OUT)
print(OUT)
