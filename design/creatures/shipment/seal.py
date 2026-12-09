#!/usr/bin/env python3
"""The bolt seal on the Shipment's container doors (block backrooms:bolt_seal): a steel bolt through the lock rod's
handle, capped with a yellow plastic barrel, and a yellow numbered tag hanging off it. Model faces north (hanging on
the south face of its cell, i.e. on the doors), the blockstate turns it. Writes the texture, model and blockstate.

  python3 seal.py
"""
import json
import os
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../src/main/resources/assets/backrooms')
STEEL = [(70, 72, 74), (112, 115, 117), (160, 163, 164)]
YEL = [(150, 112, 18), (212, 166, 30), (240, 200, 64), (252, 226, 120)]
INK = (40, 36, 30)


def texture():
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    px = img.load()
    for y in range(16):                         # steel: columns 0-3
        for x in range(4):
            px[x, y] = STEEL[2] if x == 1 else STEEL[1] if x in (0, 2) else STEEL[0]
    for y in range(8):                          # barrel: 4-9, top rows
        for x in range(4, 10):
            px[x, y] = YEL[3] if y == 0 else YEL[2] if x < 7 else YEL[1]
    for y in range(8, 16):                      # barrel sides darker band (ribs)
        for x in range(4, 10):
            px[x, y] = YEL[1] if y % 2 else YEL[2]
    for y in range(16):                         # tag: 10-15, print on it
        for x in range(10, 16):
            c = YEL[2] if x < 13 else YEL[1]
            if y in (4, 6) and 11 <= x <= 13 and (x + y) % 2:
                c = (120, 92, 30)
            if y == 0 or x == 15:
                c = YEL[0]
            px[x, y] = c
    os.makedirs(os.path.join(ROOT, 'textures/block'), exist_ok=True)
    img.save(os.path.join(ROOT, 'textures/block/bolt_seal.png'))


def faces(uv, tex='#seal'):
    return {d: {"uv": uv, "texture": tex} for d in ("north", "south", "east", "west", "up", "down")}


def model():
    m = {
        "parent": "minecraft:block/block",
        "ambientocclusion": False,
        "textures": {"seal": "backrooms:block/bolt_seal", "particle": "backrooms:block/bolt_seal"},
        "elements": [
            # the bolt, through the handle, standing out from the doors
            {"from": [7.5, 6, 13], "to": [8.5, 11, 16], "faces": faces([0, 0, 1, 5])},
            # the barrel on its end
            {"from": [6.5, 10, 12], "to": [9.5, 13, 15.5], "faces": {
                "north": {"uv": [4, 8, 7, 11], "texture": "#seal"}, "south": {"uv": [4, 8, 7, 11], "texture": "#seal"},
                "east": {"uv": [4, 8, 7.5, 11], "texture": "#seal"}, "west": {"uv": [4, 8, 7.5, 11], "texture": "#seal"},
                "up": {"uv": [4, 0, 7, 3.5], "texture": "#seal"}, "down": {"uv": [7, 8, 10, 11.5], "texture": "#seal"}}},
            # the tag, a flat yellow tab hanging off the bolt
            {"from": [6, 3, 14.5], "to": [10, 9, 15], "faces": {
                "north": {"uv": [10, 2, 14, 8], "texture": "#seal"}, "south": {"uv": [10, 2, 14, 8], "texture": "#seal"},
                "east": {"uv": [10, 2, 10.5, 8], "texture": "#seal"}, "west": {"uv": [10, 2, 10.5, 8], "texture": "#seal"},
                "up": {"uv": [10, 0, 14, 0.5], "texture": "#seal"}, "down": {"uv": [10, 0, 14, 0.5], "texture": "#seal"}}},
        ],
    }
    with open(os.path.join(ROOT, 'models/block/bolt_seal.json'), 'w') as f:
        json.dump(m, f, indent=2)
        f.write('\n')
    bs = {"variants": {f"facing={d}": ({"model": "backrooms:block/bolt_seal"} | ({"y": y} if y else {}))
                       for d, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}}
    with open(os.path.join(ROOT, 'blockstates/bolt_seal.json'), 'w') as f:
        json.dump(bs, f, indent=2)
        f.write('\n')


if __name__ == '__main__':
    texture()
    model()
