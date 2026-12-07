#!/usr/bin/env python3
"""wet_floor_sign: a yellow plastic A-frame "caution wet floor" sign. Two 8 px panels hinged under a handle; the
front panel (facing) and the back one both carry the slipping-figure pictogram between two lines of 'text'."""
import numpy as np

from common import *

Y = [(150, 112, 10), (196, 150, 14), (226, 184, 26), (243, 206, 52), (250, 224, 104)]   # safety yellow ramp
K = [(30, 28, 26), (58, 52, 40)]                                                         # print black
TEX = 'backrooms:block/wet_floor_sign'

# pictogram, 7 wide x 8 tall: a figure slipping backwards, one leg kicked up, arms flung out, on a floor line
FIG = [
    ".##....",
    ".##..#.",
    "##.##..",
    "...#..#",
    "...###.",
    "..#....",
    ".#.....",
    "#######",
]


def sheet():
    """0..8 x 0..12: panel face (8 x 12); 8..16 x 0..12: the panel's back (plain, a moulded rib); rows 12..15:
    edges and the handle."""
    t = np.zeros((N, N, 3), dtype=np.uint8)
    # face: 8 x 12, rows: 0 moulded lip, 1 'CAUTION' band, 2 gap, 3..10 the pictogram (floor line at 10), 11 margin
    t[0:12, 0:8] = Y[3]
    t[0, 0:8] = Y[4]
    for x in range(1, 7):
        t[1, x] = K[0]
    t[1, 4] = Y[3]                 # gap between the words' blocks
    for j, row in enumerate(FIG):
        for i, ch in enumerate(row):
            if ch == '#':
                t[3 + j, i] = K[0]
    t[11, 0:8] = Y[2]              # bottom edge
    t[0:12, 7] = np.minimum(t[0:12, 7], Y[2])   # right rim a shade down (moulded edge)
    # back face (inside of the A): plain yellow with a darker moulded rib across the middle
    t[0:12, 8:16] = Y[2]
    t[6, 8:16] = Y[1]
    t[0, 8:16] = Y[3]
    # edges strip (rows 12..13): plastic edge, lighter top, for the 1 px sides of the panels
    t[12, :] = Y[3]
    t[13, :] = Y[2]
    # handle (rows 14..15): darker yellow, with the hand-hole slot
    t[14, :] = Y[2]
    t[15, :] = Y[1]
    t[15, 2:5] = Y[0]               # hand-hole slot
    return t


def model_():
    els = []
    # panels: 8 wide (x 4..12), 12 tall, 1 px thick, hinged at y 12 and leaning out to the front and back
    for ang, z0, front in ((14, 7, 'north'), (-14, 8, 'south')):
        back = 'south' if front == 'north' else 'north'
        els.append(box([4, 0, z0], [12, 12, z0 + 1], {
            front: face([0, 0, 8, 12], '#t'),
            back: face([8, 0, 16, 12], '#t'),
            'west': face([8, 0, 9, 12], '#t'),
            'east': face([15, 0, 16, 12], '#t'),
            'down': face([0, 13, 8, 14], '#t')},
            rotation={'angle': ang, 'axis': 'x', 'origin': [8, 12, 8]}))
    # handle on top: a 2 px block bridging the hinge, slot drawn on its faces
    els.append(box([4.5, 11.5, 6.5], [11.5, 13.5, 9.5], {
        'north': face([0, 14, 7, 16], '#t'), 'south': face([7, 14, 0, 16], '#t'),
        'up': face([0, 12, 7, 15], '#t'),
        'west': face([0, 12, 3, 14], '#t'), 'east': face([0, 12, 3, 14], '#t')}))
    model('wet_floor_sign', {'textures': {'particle': TEX, 't': TEX}, 'elements': els})


def states():
    v = {}
    for d, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
        e = {'model': 'backrooms:block/wet_floor_sign'}
        if y:
            e['y'] = y
        v['facing=' + d] = e
    blockstate('wet_floor_sign', {'variants': v})


def item_sprite():
    """The sign seen from the front: handle on top, the panel with the 'CAUTION' band and the pictogram."""
    s = blank()
    o = rgba(Y[0])
    # handle rows 1..2 (x 5..10) with its hand hole, outlined
    s[0, 5:11] = o
    s[1:3, 4] = o; s[1:3, 11] = o
    s[1, 5:11] = rgba(Y[2]); s[2, 5:11] = rgba(Y[2]); s[1, 6:10] = o
    # panel rows 3..15, x 3..12, outline on the sides and the bottom
    s[3:16, 3:13] = rgba(Y[3])
    s[3:16, 2] = o; s[3:16, 13] = o; s[15, 3:13] = o
    s[3, 2:14] = o
    s[4, 3:13] = rgba(Y[4])                       # moulded lip catches light
    s[5, 4:12] = rgba(K[0]); s[5, 8] = rgba(Y[3])  # 'CAUTION'
    s[4:15, 12] = rgba(Y[2])                      # right edge a shade down
    for j, row in enumerate(FIG):
        for i, ch in enumerate(row):
            if ch == '#':
                s[7 + j, 4 + i] = rgba(K[0])
    save_tex('wet_floor_sign', s, 'item')
    flat_item_model('wet_floor_sign', 'backrooms:item/wet_floor_sign')
    item('wet_floor_sign', 'backrooms:item/wet_floor_sign')


def main():
    save_tex('wet_floor_sign', sheet())
    model_()
    states()
    item_sprite()
    loot_self('wet_floor_sign')


if __name__ == '__main__':
    main()
