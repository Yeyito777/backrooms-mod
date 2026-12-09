#!/usr/bin/env python3
"""The Boilerman's Heart item sprite (16x16, its drop): a heart of riveted boiler iron, two pipe stubs out of its top
for vessels, and a little furnace door in its middle with the fire showing through the grate. Outlined in near-black,
lit from the top left. Writes textures/item/boilermans_heart.png, its item model and item definition.

  python3 heart.py
"""
import json
import os
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../src/main/resources/assets/backrooms')
COL = {
    'o': (22, 19, 18),        # outline
    'L': (120, 112, 104),     # iron, lit
    'M': (82, 76, 71),        # iron
    'D': (52, 48, 45),        # iron, shade
    'r': (150, 140, 128),     # rivet
    'u': (112, 62, 36),       # rust
    'p': (138, 132, 126),     # pipe stub, lit
    'P': (92, 88, 84),        # pipe stub
    'd': (34, 30, 28),        # door frame
    'g': (150, 52, 14),       # fire, dim
    'G': (236, 120, 30),      # fire
    'Y': (255, 214, 92),      # fire, hot
}
ART = [
    "................",
    "....op...op.....",
    "...opPo.opPo....",
    "...oPPo.oPPo....",
    "..oLLLLooLLLLo..",
    ".oLrLMMLLMMMrMo.",
    ".oLMMMMMMMMMMDo.",
    ".oLMMdddddMMMDo.",
    ".oMMMdgGgdMMDDo.",
    ".oMrMdGYGdMuDo..",
    "..oMMdgGgdMDDo..",
    "..oMMdddddDDo...",
    "...oMMMMMDDo....",
    "....oMuMDDo.....",
    ".....oMDDo......",
    "......ooo.......",
]


def main():
    assert all(len(r) == 16 for r in ART), [len(r) for r in ART]
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(ART):
        for x, ch in enumerate(row):
            if ch != '.':
                img.putpixel((x, y), COL[ch] + (255,))
    img.save(os.path.join(ROOT, 'textures/item/boilermans_heart.png'))
    with open(os.path.join(ROOT, 'models/item/boilermans_heart.json'), 'w') as f:
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "backrooms:item/boilermans_heart"}}, f, indent=2)
    with open(os.path.join(ROOT, 'items/boilermans_heart.json'), 'w') as f:
        json.dump({"model": {"type": "minecraft:model", "model": "backrooms:item/boilermans_heart"}}, f, indent=2)


if __name__ == '__main__':
    main()
