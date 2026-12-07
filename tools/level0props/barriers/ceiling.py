#!/usr/bin/env python3
"""broken_ceiling_tile (shell): ceiling_tile with a cracked, chipped, holed or missing tile showing the dark plenum.
fallen_ceiling_tile: the pieces of one lying on the carpet (thin floor layer, random y rotation).

The broken variants start from the shell's own ceiling_tile.png (same palette and T-bar grid, so they sit in a
ceiling seamlessly) and only change the tile inside the grid. The 'missing' variants are geometry: the grid's
flanges stay, the tile is gone and you look up into a dark cavity."""
import os

import numpy as np

from common import *

TILE = [(236, 232, 215), (226, 221, 203), (217, 212, 193), (205, 199, 179), (186, 179, 158), (160, 152, 131)]
CRACK = [(122, 114, 97), (144, 136, 117)]
CORE = (244, 241, 230)                                    # the broken edge's exposed core
PLEN = [(24, 22, 19), (33, 30, 26), (44, 40, 35), (60, 56, 49), (78, 75, 68)]
BASE = 'backrooms:block/ceiling_tile'


def jag(r, n, amp=1):
    """A jagged 1-D offset sequence (whole pixels)."""
    v = np.cumsum(r.integers(-amp, amp + 1, n))
    return np.clip(v, -2, 2)


def plenum_px(x, y, r):
    """Dark cavity colour, mostly the two darkest shades in clumps, plus a duct edge running across at y 5."""
    if y == 5:
        return PLEN[3]
    if y == 6:
        return PLEN[2]
    return PLEN[0] if (x * 3 + y * 5) % 7 < 4 else PLEN[1]


def cut(t, mask, r):
    """Replace mask with plenum, give the tile a 1 px exposed-core edge where it broke."""
    h, w = mask.shape
    out = t.copy()
    for y in range(h):
        for x in range(w):
            if mask[y, x]:
                out[y, x] = plenum_px(x, y, r)
    for y in range(1, 15):
        for x in range(1, 15):
            if mask[y, x]:
                continue
            nb = [mask[yy, xx] for yy, xx in ((y - 1, x), (y + 1, x), (y, x - 1), (y, x + 1)) if 0 <= yy < h and 0 <= xx < w]
            if any(nb):
                # edge facing down-right of the hole reads as the lit core, the rest as a shadowed lip
                out[y, x] = CORE if (mask[y - 1, x] or mask[y, x - 1]) else TILE[4]
    return out


def cracked(seed):
    t = load_rgb('ceiling_tile')
    r = rng(seed)
    # a crack from the left grid edge wandering to the right, with a short branch
    y = 6 + r.integers(-1, 2)
    pts = []
    for x in range(1, 13):
        if r.random() < 0.35:
            y += r.choice([-1, 1])
        y = int(np.clip(y, 3, 12))
        pts.append((x, y))
    for (x, y) in pts:
        t[y, x] = CRACK[0]
        if t[y + 1, x].tolist() != list(CRACK[0]):
            t[y + 1, x] = TILE[4]          # the lower lip sags a little: shadow under the crack
    bx, by = pts[7]
    for k in range(1, 4):
        t[by - k, bx + k // 2] = CRACK[1]
    return t


def corner(seed):
    t = load_rgb('ceiling_tile')
    r = rng(seed)
    m = np.zeros((N, N), bool)
    # a triangular chunk broken off along a ragged diagonal: the break wanders by a pixel every few steps
    off = r.integers(-1, 2, 32) + (np.arange(32) % 7 == 3) * 2
    for y in range(1, 15):
        for x in range(1, 15):
            if x + y + np.clip(off[x - y + 16], -1, 2) < 11:
                m[y, x] = True
    return cut(t, m, r)


def hole(seed):
    t = load_rgb('ceiling_tile')
    r = rng(seed)
    m = np.zeros((N, N), bool)
    j = jag(r, 32)
    for y in range(1, 15):
        for x in range(1, 15):
            ang = np.arctan2(y - 7.5, (x - 8) * 0.9)
            rad = 3.2 + 0.7 * j[int((ang + np.pi) / (2 * np.pi) * 31)]
            if np.hypot((x - 8) * 0.9, y - 7.5) < rad:
                m[y, x] = True
    out = cut(t, m, r)
    # two short cracks running out of it
    for (x, y) in ((12, 11), (13, 12), (3, 4), (2, 3)):
        if not m[y, x]:
            out[y, x] = CRACK[0]
    return out


def plenum_tex():
    """The cavity's ceiling (16x16) and walls: dark, a galvanised duct's edge across, a cable."""
    t = np.zeros((N, N, 3), dtype=np.uint8)
    r = rng(3)
    for y in range(N):
        for x in range(N):
            t[y, x] = plenum_px(x, y, r)
    # cable (in the corner region 12..16 x 12..16 used by the dangling wire's faces)
    t[12:16, 12:16] = (52, 50, 48)
    t[12:16, 12] = (70, 67, 63)
    return t


def models():
    for k in ('cracked', 'corner', 'hole'):
        model('broken_ceiling_tile_' + k, {
            'parent': 'minecraft:block/cube',
            'textures': {'particle': BASE, 'down': 'backrooms:block/broken_ceiling_tile_' + k, 'up': BASE,
                         'north': BASE, 'south': BASE, 'east': BASE, 'west': BASE}})
    # missing tile: the T-bar flanges (1 px, sampling the ceiling texture's own grid edge so it lines up), dark walls
    # 1 px in from the edges, and the cavity's ceiling 10 px up.
    D = 10
    P = 'backrooms:block/broken_ceiling_tile_plenum'
    els = [
        # top slab with the cavity ceiling on its underside; its outer faces are the plain tile (hidden in a ceiling)
        box([0, D, 0], [16, 16, 16], {
            'down': face([0, 0, 16, 16], '#plenum'),
            'up': face([0, 0, 16, 16], '#tile', cull='up'),
            'north': face([0, 0, 16, 16 - D], '#tile', cull='north'), 'south': face([0, 0, 16, 16 - D], '#tile', cull='south'),
            'west': face([0, 0, 16, 16 - D], '#tile', cull='west'), 'east': face([0, 0, 16, 16 - D], '#tile', cull='east')}),
    ]
    # flanges: down faces without uv sample the ceiling texture where a full tile would (the grid matches)
    fl = [([0, 0, 0], [16, 1, 1], 'south'), ([0, 0, 15], [16, 1, 16], 'north'),
          ([0, 0, 1], [1, 1, 15], 'east'), ([15, 0, 1], [16, 1, 15], 'west')]
    for frm, to, inner in fl:
        els.append(box(frm, to, {'down': {'texture': '#tile', 'cullface': 'down'},
                                 inner: face([0, 15, to[0] - frm[0] if inner in ('north', 'south') else to[2] - frm[2], 16], '#tile')}))
    # cavity walls from the flange up to the slab, dark on the inside
    walls = [([0, 1, 0], [16, D, 1], 'south'), ([0, 1, 15], [16, D, 16], 'north'),
             ([0, 1, 1], [1, D, 15], 'east'), ([15, 1, 1], [16, D, 15], 'west')]
    for frm, to, inner in walls:
        wdt = to[0] - frm[0] if inner in ('north', 'south') else to[2] - frm[2]
        els.append(box(frm, to, {inner: face([0, 1, wdt, D], '#plenum')}))
        # outer faces of the walls are hidden by the neighbouring tiles (cullface)
        cf = {'south': 'north', 'north': 'south', 'east': 'west', 'west': 'east'}[inner]
        els[-1]['faces'][cf] = face([0, 16 - D, wdt, 15], '#tile', cull=cf)
    model('broken_ceiling_tile_missing', {
        'textures': {'particle': BASE, 'tile': BASE, 'plenum': P}, 'elements': els})
    # the same with a cable hanging out of the cavity
    wire = box([10, -4, 6], [11, D, 7], {
        'north': face([12, 0, 13, 14], '#plenum'), 'south': face([13, 0, 14, 14], '#plenum'),
        'west': face([14, 0, 15, 14], '#plenum'), 'east': face([15, 0, 16, 14], '#plenum'),
        'down': face([12, 12, 13, 13], '#plenum')},
        rotation={'angle': 12.0, 'axis': 'x', 'origin': [10.5, D, 6.5]})
    model('broken_ceiling_tile_missing_wire', {
        'textures': {'particle': BASE, 'tile': BASE, 'plenum': P}, 'elements': els + [wire]})


def states():
    vs = [('cracked', 4), ('corner', 3), ('hole', 2), ('missing', 2), ('missing_wire', 1)]
    blockstate('broken_ceiling_tile', {'variants': {'': [
        {'model': 'backrooms:block/broken_ceiling_tile_' + k, 'weight': w} for k, w in vs]}})


def main():
    save_tex('broken_ceiling_tile_cracked', cracked(5))
    save_tex('broken_ceiling_tile_corner', corner(9))
    save_tex('broken_ceiling_tile_hole', hole(13))
    save_tex('broken_ceiling_tile_plenum', plenum_tex())
    models()
    states()
    # the item shows the damage on its top (in the inventory you see the top and two sides, never the underside)
    write_json(os.path.join(ASSETS, 'models', 'item', 'broken_ceiling_tile.json'), {
        'parent': 'minecraft:block/cube',
        'textures': {'particle': BASE, 'up': 'backrooms:block/broken_ceiling_tile_hole', 'down': BASE,
                     'north': BASE, 'south': BASE, 'east': BASE, 'west': BASE}})
    item('broken_ceiling_tile', 'backrooms:item/broken_ceiling_tile')


if __name__ == '__main__':
    main()
