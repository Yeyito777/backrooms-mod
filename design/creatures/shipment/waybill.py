#!/usr/bin/env python3
"""The Waybill item sprite (16x16, the Shipment's drop): a carbon-set waybill form, the white top sheet over a yellow
and a pink copy whose edges show at the bottom right, a red header band, lines of print, a handwritten consignee
line in blue ink, and a barcode along the bottom. Outlined in a dark shade of its own hue, lit from the top left.
Writes textures/item/waybill.png, its item model, the item definition, and the spawn egg's model and definition.

  python3 waybill.py
"""
import json
import os
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../src/main/resources/assets/backrooms')
PAPER = [(150, 146, 134), (196, 192, 180), (228, 225, 214), (244, 242, 234)]
YELLOW = [(150, 128, 54), (214, 188, 92), (236, 214, 128)]
PINK = [(150, 92, 100), (214, 150, 158), (232, 180, 186)]
RED = [(110, 26, 28), (163, 40, 42)]
INK = [(54, 54, 56), (92, 92, 94)]
BLUE = [(38, 52, 120), (62, 82, 164)]


def draw():
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    px = img.load()
    # the copies under it, offset down and right
    for x in range(4, 15):
        for y in range(4, 15):
            px[x, y] = PINK[0] if x == 14 or y == 14 else PINK[2]
    for x in range(3, 14):
        for y in range(3, 14):
            px[x, y] = YELLOW[0] if x == 13 or y == 13 else YELLOW[2] if (x + y) % 9 else YELLOW[1]
    # the top sheet
    for x in range(1, 13):
        for y in range(1, 13):
            edge = x in (1, 12) or y in (1, 12)
            px[x, y] = PAPER[0] if edge else PAPER[3] if x < 4 and y < 4 else PAPER[2]
    for x in range(2, 12):                  # red header band
        px[x, 2] = RED[1] if x < 9 else RED[0]
    for y, (x0, x1) in ((4, (2, 9)), (6, (2, 7))):     # print
        for x in range(x0, x1 + 1):
            if x % 3 != 1:
                px[x, y] = INK[1]
    for x in range(3, 11):                  # the consignee line, handwritten
        px[x, 8 if x % 4 < 2 else 7] = BLUE[1] if x < 8 else BLUE[0]
    for x in range(2, 12):                  # barcode
        if x % 2 == 0 or x in (5, 9):
            px[x, 10] = INK[0]
            px[x, 11] = INK[0] if x != 9 else PAPER[1]
    px[11, 1] = PAPER[1]                    # a dog-eared corner
    px[12, 2] = PAPER[1]
    px[12, 1] = (0, 0, 0, 0)
    return img


def main():
    os.makedirs(os.path.join(ROOT, 'textures/item'), exist_ok=True)
    draw().save(os.path.join(ROOT, 'textures/item/waybill.png'))
    for name in ('waybill', 'shipment_spawn_egg'):
        with open(os.path.join(ROOT, f'models/item/{name}.json'), 'w') as f:
            json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": f"backrooms:item/{name}"}}, f, indent=2)
            f.write('\n')
        with open(os.path.join(ROOT, f'items/{name}.json'), 'w') as f:
            json.dump({"model": {"type": "minecraft:model", "model": f"backrooms:item/{name}"}}, f, indent=2)
            f.write('\n')


if __name__ == '__main__':
    main()
