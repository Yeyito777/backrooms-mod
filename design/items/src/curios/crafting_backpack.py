"""Crafting Backpack: batch-D's backpack with a crafting table's top strapped over the front pocket.
Writes src/main/resources/assets/backrooms/textures/item/crafting_backpack.png.

Usage: python3 design/items/src/curios/crafting_backpack.py
"""
import os
import sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'batch-D'))
from common import render  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))))
OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/textures/item/crafting_backpack.png')

pal = {
    'h': ('#9aa45c', 'canvas'), 'l': ('#808a46', 'canvas'), 'm': ('#68713a', 'canvas'), 'd': ('#525a2e', 'canvas'),
    'D': ('#3e4422', 'canvas'),
    'w': ('#5a4a2c', 'strap'), 'W': ('#76603a', 'strap'),
    'k': ('#828282', 'steel'),
    'C': ('#5c4327', 'wood'), 'A': ('#c4a066', 'wood'), 'B': ('#a6834c', 'wood'), 'E': ('#87673b', 'wood'),
    'e': ('#6f5430', 'wood'),
}
mats = {m: ('#30361a', '#20240f') for m in ('canvas', 'strap', 'steel', 'wood')}
rows = [
    '................',
    '......WWww......',
    '......w..w......',
    '....hhWllwhh....',
    '...hlllllllmd...',
    '..hllWlllWlmmd..',
    '..hllWlllWmmmd..',
    '..lCCCCCCCmmmd..',
    '..lCABCABCmmmd..',
    '..lCBACBACmmmd..',
    '..lCCCCCCCmmdd..',
    '..lEEEEEEEmldd..',
    '..lkeEEEekmldd..',
    '..lmddddddddDd..',
    '...mmmmmmmddd...',
    '................',
]

if __name__ == '__main__':
    render(rows, pal, mats).save(OUT)
    print(OUT)
