#!/usr/bin/env python3
"""fallen_ceiling_tile: a ceiling tile that came down and broke on the carpet. 1 px thick pieces (their tops are
the ceiling tile's own face, uv taken from inside its grid) at odd angles, one lying face down, and a scatter of
crumbs as a flat cutout layer. Three layouts x four y rotations."""
import numpy as np

from common import *
from ceiling import TILE, CORE

BACK = [(171, 162, 139), (186, 178, 154), (199, 191, 168)]      # raw fibreboard on the tile's back
TEX = 'backrooms:block/fallen_ceiling_tile'
CEIL = 'backrooms:block/ceiling_tile'

# (centre x, centre z, width, depth, angle, face) ; face 'tile' = finished side up, 'back' = fallen face down
LAYOUTS = {
    # broken in four, the quarters slid apart; one landed face down
    'a': [(4.5, 4.5, 7, 7, 8.0, 'tile'), (11.5, 4.0, 7, 6, -14.0, 'tile'), (4.0, 11.5, 6, 7, -6.0, 'back'),
          (11.5, 11.5, 7, 7, 18.0, 'tile'), (8.0, 8.5, 2, 2, 40.0, 'tile')],
    # a long half still in one piece, the rest in bits
    'b': [(8.0, 5.0, 14, 6, 4.0, 'tile'), (5.0, 11.5, 6, 5, -20.0, 'tile'), (11.5, 12.0, 5, 4, 25.0, 'back'),
          (14.0, 9.0, 2, 2, 0.0, 'tile')],
    # scattered
    'c': [(4.5, 5.0, 6, 5, 15.0, 'tile'), (11.0, 6.0, 5, 5, -25.0, 'back'), (6.0, 12.0, 6, 4, 40.0, 'tile'),
          (12.5, 12.0, 4, 3, -10.0, 'tile'), (2.0, 9.0, 2, 2, -20.0, 'tile')],
}


def sheet():
    """Rows 0..7: the back of a tile (raw fibreboard); rows 8..9: broken edges (exposed core, a shadowed lip)."""
    t = np.zeros((N, N, 3), dtype=np.uint8)
    r = rng(17)
    for y in range(8):
        for x in range(N):
            t[y, x] = BACK[1]
    for _ in range(14):     # fibre clumps along the board
        x, y = r.integers(0, N - 2), r.integers(0, 8)
        t[y, x:x + 2] = BACK[0] if r.random() < 0.6 else BACK[2]
    t[8, :] = CORE
    t[9, :] = TILE[3]
    t[10:, :] = t[0:6, :]     # unused: more fibreboard (nothing samples it)
    for x in range(0, N, 3):
        t[8, x] = TILE[1]
    return t


def crumbs(seed):
    t = blank()
    r = rng(seed)
    for _ in range(9):
        x, y = r.integers(1, 15, 2)
        c = TILE[r.integers(1, 4)]
        t[y, x] = rgba(c)
        if r.random() < 0.3:
            t[y, x + 1] = rgba(TILE[3])
    return t


def edge(u, ln):
    """A 1 px broken-edge strip of length ln from the sheet's core row, starting near u but never past the edge."""
    u = min(u, 16 - ln)
    return face([u, 8, u + ln, 9], '#t')


def piece(cx, cz, w, d, ang, side, k):
    """One broken piece: a w x d slab 1 px thick, rotated about y. Bigger pieces lose a corner (an L of two boxes
    whose tops sample one continuous patch of texture), so the outlines aren't all rectangles."""
    x0, z0 = cx - w / 2, cz - d / 2
    y0 = 0.02 * k       # pieces that overlap don't share a plane
    rot = {'angle': ang, 'axis': 'y', 'origin': [cx, 0, cz]} if ang else None
    if side == 'tile':
        # a different patch of the tile's face for each piece (inside the grid: 1..15)
        u = 1 + (k * 5) % (14 - w + 1)
        v = 1 + (k * 3) % (14 - d + 1)
        tex = '#ceil'
    else:
        u, v = (k * 4) % (16 - w + 1), 0
        d = min(d, 8)
        tex = '#t'
    rects = [(0, 0, w, d)]
    if w >= 4 and d >= 3:
        nd, nw = d // 2, max(1, w // 3)
        rects = [(0, 0, w, d - nd), (nw, d - nd, w, d) if k % 2 else (0, d - nd, w - nw, d)]
    els = []
    for (a0, b0, a1, b1) in rects:
        els.append(box([x0 + a0, y0, z0 + b0], [x0 + a1, y0 + 1, z0 + b1], {
            'up': face([u + a0, v + b0, u + a1, v + b1], tex),
            'north': face([0, 8, a1 - a0, 9], '#t'), 'south': edge(3, a1 - a0),
            'west': edge(5, b1 - b0), 'east': edge(1, b1 - b0)}, rotation=rot))
    return els


def models():
    for i, (k, lay) in enumerate(LAYOUTS.items()):
        els = [e for j, p in enumerate(lay) for e in piece(*p, j)]
        els.append(box([0, 0.25, 0], [16, 0.25, 16], {'up': face([0, 0, 16, 16], '#crumbs')}))
        model('fallen_ceiling_tile_' + k, {
            'ambientocclusion': False,
            'textures': {'particle': CEIL, 'ceil': CEIL, 't': TEX,
                         'crumbs': 'backrooms:block/fallen_ceiling_tile_crumbs_' + 'abc'[i % 2]},
            'elements': els})


def states():
    lst = []
    for k in LAYOUTS:
        for y in (0, 90, 180, 270):
            e = {'model': 'backrooms:block/fallen_ceiling_tile_' + k}
            if y:
                e['y'] = y
            lst.append(e)
    blockstate('fallen_ceiling_tile', {'variants': {'': lst}})


def item_sprite():
    """Three broken pieces of tile, edges outlined a shade down."""
    s = blank()
    shapes = [  # (rows of x ranges) for each piece, top-left origin
        (1, 2, ["######..", "#######.", "#######", "######", "#####", "###"]),
        (9, 4, ["..####", ".#####", "######", "#####.", "###..."]),
        (3, 10, ["####.", "#####", ".####", "..##"]),
    ]
    for x0, y0, rows in shapes:
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch == '#':
                    s[y0 + j, x0 + i] = rgba(TILE[1] if (i + j) % 5 else TILE[3])
        # outline: opaque pixels next to transparent ones on the right/bottom get the dark edge, top/left the core
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch != '#':
                    continue
                y, x = y0 + j, x0 + i
                if y + 1 >= N or s[y + 1, x, 3] == 0 or x + 1 >= N or s[y, x + 1, 3] == 0:
                    s[y, x] = rgba(TILE[5])
                elif s[y - 1, x, 3] == 0 or s[y, x - 1, 3] == 0:
                    s[y, x] = rgba(TILE[4])
    # pinholes
    for (x, y) in ((3, 4), (5, 5), (11, 6), (12, 7), (5, 11)):
        if s[y, x, 3]:
            s[y, x] = rgba(TILE[4])
    save_tex('fallen_ceiling_tile', s, 'item')
    flat_item_model('fallen_ceiling_tile', 'backrooms:item/fallen_ceiling_tile')
    item('fallen_ceiling_tile', 'backrooms:item/fallen_ceiling_tile')


def main():
    save_tex('fallen_ceiling_tile', sheet())
    save_tex('fallen_ceiling_tile_crumbs_a', crumbs(3))
    save_tex('fallen_ceiling_tile_crumbs_b', crumbs(8))
    models()
    states()
    item_sprite()
    loot_self('fallen_ceiling_tile')


if __name__ == '__main__':
    main()
