#!/usr/bin/env python3
"""sawhorse_barricade: an orange-and-white striped rail on two A-frame legs (galvanised, the chain-link fence's
steel). Facing = the side the rail faces."""
import numpy as np

from common import *
from chain_link import G

OR = [(150, 58, 14), (186, 76, 18), (214, 96, 26), (232, 118, 40)]     # orange paint (vanilla orange: 224,97,1)
WH = [(170, 170, 164), (200, 200, 194), (222, 222, 216), (238, 238, 233)]
TEX = 'backrooms:block/sawhorse_barricade'


def sheet():
    """Rows 0..3: the rail's face (16x4, diagonal stripes, 4 px bands at 45 degrees); rows 4..5: rail top/bottom
    edges; 0..2 x 6..10: rail ends. Legs and brackets use the fence's pipe texture."""
    t = np.zeros((N, N, 3), dtype=np.uint8)
    # unused area: the rail's stripes continued (keeps the sheet's colour stats honest; nothing samples it)
    for y in range(N):
        for x in range(N):
            t[y, x] = (OR if ((x + y) // 4) % 2 == 0 else WH)[2]
    r = rng(5)
    for y in range(4):
        for x in range(N):
            orange = ((x + y) // 4) % 2 == 0
            ramp = OR if orange else WH
            c = 2
            if y == 0:
                c = 3       # top bevel
            if y == 3:
                c = 1       # bottom edge
            t[y, x] = ramp[c]
    # scuffs and chips, a few, low on the rail (boots, cart wheels)
    for (x, y) in ((3, 3), (4, 3), (10, 2), (13, 3)):
        t[y, x] = OR[0] if ((x + y) // 4) % 2 == 0 else WH[0]
    # edges: the stripe colour carried over the top (row 4) and the underside (row 5)
    for x in range(N):
        orange = (x // 4) % 2 == 0
        t[4, x] = (OR if orange else WH)[3]
        t[5, x] = (OR if orange else WH)[1]
    # end caps (2 px wide x 4 tall) at 0..2 x 6..10: white with a darker lower half
    t[6:8, 0:2] = WH[2]
    t[8:10, 0:2] = WH[1]
    return t


def model_():
    els = []
    # the rail: a 2 px thick board across the block, top at y 14
    els.append(box([0, 10, 7], [16, 14, 9], {
        'north': face([0, 0, 16, 4], '#t'),
        'south': face([16, 0, 0, 4], '#t'),
        'up': face([0, 4, 16, 6], '#t'),
        'down': face([0, 4, 16, 6], '#t'),
        'west': face([0, 6, 2, 10], '#t'),
        'east': face([0, 6, 2, 10], '#t')}))
    for x0 in (2, 12):
        # A-frame: two legs leaning out to the front and back, meeting under the rail (fence pipe texture)
        for ang in (-22.5, 22.5):
            els.append(box([x0, -1, 7], [x0 + 2, 13, 9], {
                'north': face([0, 2, 2, 16], '#pipe'), 'south': face([0, 2, 2, 16], '#pipe'),
                'west': face([2, 2, 4, 16], '#pipe'), 'east': face([2, 2, 4, 16], '#pipe'),
                'down': face([8, 0, 10, 2], '#pipe')},
                rotation={'angle': ang, 'axis': 'x', 'origin': [8, 13, 8]}))
        # bracket that holds the rail on the legs
        els.append(box([x0 - 0.5, 9, 6.5], [x0 + 2.5, 11, 9.5], {
            'north': face([8, 4, 11, 6], '#pipe'), 'south': face([8, 4, 11, 6], '#pipe'),
            'west': face([11, 4, 14, 6], '#pipe'), 'east': face([11, 4, 14, 6], '#pipe'),
            'down': face([8, 0, 11, 3], '#pipe')}))
        # spreader bar between the two legs, low
        els.append(box([x0, 2, 4], [x0 + 2, 3, 12], {
            'up': face([0, 0, 2, 8], '#pipe'), 'down': face([0, 8, 2, 16], '#pipe'),
            'west': face([0, 0, 1, 8], '#pipe', rot=90), 'east': face([0, 0, 1, 8], '#pipe', rot=90)}))
    model('sawhorse_barricade', {'parent': 'minecraft:block/block', 'textures': {'particle': TEX, 't': TEX, 'pipe': 'backrooms:block/chain_link_pipe'}, 'elements': els})


def states():
    v = {}
    for d, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
        e = {'model': 'backrooms:block/sawhorse_barricade'}
        if y:
            e['y'] = y
        v['facing=' + d] = e
    blockstate('sawhorse_barricade', {'variants': v})


def main():
    save_tex('sawhorse_barricade', sheet())
    model_()
    states()
    item('sawhorse_barricade', 'backrooms:block/sawhorse_barricade')
    loot_self('sawhorse_barricade')


if __name__ == '__main__':
    main()
