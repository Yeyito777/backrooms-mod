#!/usr/bin/env python3
"""Regenerates every barriers-lane asset: textures, models, blockstates, items, loot tables, tool tags and lang names.
python3 tools/level0props/barriers/gen_all.py"""
import json
import os

import barricade
import ceiling
import chain_link
import fallen
import peel
import sawhorse
import wet_sign
from common import ASSETS, DATA, write_json

NAMES = {
    'chain_link_fence': 'Chain-Link Fence',
    'wooden_barricade': 'Wooden Barricade',
    'sawhorse_barricade': 'Sawhorse Barricade',
    'wet_floor_sign': 'Wet Floor Sign',
    'broken_ceiling_tile': 'Broken Ceiling Tile',
    'fallen_ceiling_tile': 'Fallen Ceiling Tile',
    'peeling_wallpaper': 'Peeling Yellow Wallpaper',
}
TOOLS = {'pickaxe': ['chain_link_fence'], 'axe': ['wooden_barricade', 'sawhorse_barricade']}


def lang():
    path = os.path.join(ASSETS, 'lang', 'en_us.json')
    with open(path) as f:
        d = json.load(f)
    for k, v in NAMES.items():
        d['block.backrooms.' + k] = v
    write_json(path, d)


def tags():
    for tool, blocks in TOOLS.items():
        path = os.path.join(DATA, 'minecraft', 'tags', 'block', 'mineable', tool + '.json')
        vals = []
        if os.path.exists(path):
            with open(path) as f:
                vals = json.load(f).get('values', [])
        for b in blocks:
            if 'backrooms:' + b not in vals:
                vals.append('backrooms:' + b)
        write_json(path, {'replace': False, 'values': vals})


def main():
    for m in (chain_link, barricade, sawhorse, wet_sign, ceiling, fallen, peel):
        m.main()
    lang()
    tags()


if __name__ == '__main__':
    main()
