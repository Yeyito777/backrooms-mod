#!/usr/bin/env python3
"""The Plumber's Wrench item sprite (16x16, the Plumber's drop): a long pipe wrench held like a tool, the red-painted
handle running from the bottom left to the jaws at the top right, black tape at the grip, the hook jaw over the heel
jaw with the knurled nut between them. Outlined in a dark shade of its own hue, lit from the top left. Writes
textures/item/plumbers_wrench.png, its item model (handheld) and item definition.

  python3 wrench.py
"""
import json
import os
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../src/main/resources/assets/backrooms')
RED = [(70, 16, 12), (110, 24, 17), (150, 38, 27), (190, 62, 44)]
STEEL = [(34, 36, 38), (62, 65, 68), (92, 96, 100), (128, 132, 136), (170, 174, 177)]
TAPE = [(18, 18, 20), (32, 32, 36), (48, 48, 54)]
OUT_RED = (40, 10, 8)
OUT_STEEL = (20, 21, 23)

# The picture, one character a pixel: r/R/H red (dark, mid, light), t/T tape, s/S/L steel (dark, mid, light), n nut.
ART = [
    "................",
    "..........LLL...",
    ".........LSSSs..",
    "........LSs.Ss..",
    "..........nLS...",
    ".........Hnss...",
    "........HRs.....",
    ".......HRr......",
    "......HRr.......",
    ".....HRr........",
    "....HRr.........",
    "...TTr..........",
    "..TTt...........",
    ".TTt............",
    ".Tt.............",
    "................",
]
C = {'r': RED[1], 'R': RED[2], 'H': RED[3], 't': TAPE[0], 'T': TAPE[2], 's': STEEL[1], 'S': STEEL[2], 'L': STEEL[4],
     'n': STEEL[3]}


def main():
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    px = img.load()
    fill = {}
    for y, row in enumerate(ART):
        for x, ch in enumerate(row):
            if ch in C:
                fill[(x, y)] = ch
    for (x, y), ch in fill.items():
        px[x, y] = C[ch] + (255,)
    for y in range(16):
        for x in range(16):
            if (x, y) in fill:
                continue
            near = [fill.get((x + dx, y + dy)) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))]
            near = [c for c in near if c]
            if near:
                steel = any(c in 'sSLn' for c in near)
                px[x, y] = (OUT_STEEL if steel else OUT_RED) + (255,)
    img.save(os.path.join(ROOT, 'textures/item/plumbers_wrench.png'))
    with open(os.path.join(ROOT, 'models/item/plumbers_wrench.json'), 'w') as f:
        json.dump({"parent": "minecraft:item/handheld", "textures": {"layer0": "backrooms:item/plumbers_wrench"}}, f, indent=2)
    with open(os.path.join(ROOT, 'items/plumbers_wrench.json'), 'w') as f:
        json.dump({"model": {"type": "minecraft:model", "model": "backrooms:item/plumbers_wrench"}}, f, indent=2)


if __name__ == '__main__':
    main()
