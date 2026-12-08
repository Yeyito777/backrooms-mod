#!/usr/bin/env python3
"""The Vacancy Heart's sprite (16x16, item/vacancy_heart.png): the heart, still red, a knot of vessels on top and a
torn scrap of the wallpaper it grew behind still stuck to it. Lit from the top left, a same-hue dark outline."""
import os
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '../../../src/main/resources/assets/backrooms/textures/item/vacancy_heart.png')
P = {
    '.': None,
    'o': (0x3a, 0x0c, 0x10),   # outline
    'd': (0x62, 0x14, 0x1a), 'r': (0x86, 0x20, 0x24), 'R': (0xa8, 0x32, 0x30), 'h': (0xc8, 0x52, 0x48),  # heart ramp
    'v': (0x4c, 0x18, 0x30), 'V': (0x6a, 0x26, 0x40),   # vessels
    'f': (0xc0, 0xa0, 0x6c),   # fat
    'w': (0xd9, 0xc6, 0x84), 'W': (0xc5, 0xb1, 0x70), 'e': (0xe8, 0xda, 0xa8), 'b': (0x8e, 0x7c, 0x52),  # wallpaper scrap
}
ROWS = [
    "................",
    ".....ov..vo.....",
    "....oVvo.Vvo....",
    "...oovVoovVoo...",
    "..ofhRRffRrrdo..",
    ".ohhRRRRRRrrrdo.",
    ".ohRRRRRRrRrrdo.",
    ".oRRRRRRrRrrrdo.",
    ".oRRRRRrRrrrddo.",
    "..oWwwRRrRrrdo..",
    "..obWewwRrrddo..",
    "...obWwwbrrdo...",
    "....obWbrrdo....",
    ".....oobddo.....",
    ".......ooo......",
    "................",
]
img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
for y, row in enumerate(ROWS):
    assert len(row) == 16, (y, row)
    for x, ch in enumerate(row):
        if P[ch]:
            img.putpixel((x, y), P[ch] + (255,))
img.save(OUT)
print(OUT)
