#!/usr/bin/env python3
"""wooden_barricade: 2-3 rough boards nailed across an opening, centred in the block (a doorway is boarded up by
stacking them). Facing = the side the boards are nailed on (front, with the nail heads). Weighted layouts so a
boarded-up doorway doesn't repeat."""
import numpy as np

from common import *

# weathered pine: unpainted boards gone a little grey, darker than the wallpaper so they stand out against it
W = [(122, 98, 70), (148, 121, 87), (170, 142, 104), (188, 160, 119), (203, 176, 133), (216, 191, 147)]
NAIL = [(84, 80, 78), (112, 108, 104), (150, 146, 140)]
TEX = 'backrooms:block/wooden_barricade'


def boards(nails=True):
    """Four 16x4 boards stacked in one sheet. Grain runs along u; light top edge, dark bottom edge (1 px bevels)."""
    t = np.zeros((N, N, 3), dtype=np.uint8)
    r = rng(31)
    for b in range(4):
        y0 = b * 4
        base = [3, 2, 3, 2][b]
        idx = np.full((4, N), base)
        # grain: short darker and lighter streaks along the board, whole-pixel runs
        for _ in range(5):
            row = r.integers(1, 3)
            x = r.integers(0, N - 3)
            ln = r.integers(3, 7)
            idx[row, x:x + ln] = base - 1
        for _ in range(2):
            row = r.integers(1, 3)
            x = r.integers(0, N - 2)
            idx[row, x:x + r.integers(2, 4)] = base + 1
        idx[0] = np.maximum(idx[0], base + 1)        # top edge catches light
        idx[0, r.integers(0, N, 3)] = base
        idx[3] = np.minimum(idx[3], base - 1)        # bottom edge
        idx[3, r.integers(0, N, 2)] = base - 2
        # ends: a 1 px darker end-grain column (saw cut, dirt) on both ends
        idx[:, 0] = np.minimum(idx[:, 0], base - 1)
        idx[:, 15] = np.minimum(idx[:, 15], base - 1)
        if b == 1:   # a knot
            idx[1:3, 9] = 0
            idx[1, 10] = base - 1
            idx[2, 8] = base - 1
        if b == 3:   # a split running in from one end
            idx[2, 11:16] = 0
            idx[1, 13:16] = base - 1
        t[y0:y0 + 4] = np.array(W)[np.clip(idx, 0, 5)]
        if nails:   # nail heads near both ends: a dark pixel with a lit one above-left
            for x in (1, 14):
                t[y0 + 1, x] = NAIL[0]   # every board is at least 3 px tall: one nail per end, row 1
    return t


def nail_tex():
    t = np.zeros((N, N, 3), dtype=np.uint8)
    return t


# Layouts: (y centre, height, angle, layer z0, board row in the sheet, x0, x1). Layer 0 = z 7..8 (against the
# opening), layer 1 = z 8..9 in front. Angles in degrees around z (positive tips the right end up).
LAYOUTS = {
    'a': [(4.0, 4, 3.0, 0, 0, 0, 16), (11.5, 3, -6.0, 1, 1, 0, 16)],
    'b': [(2.5, 3, 0.0, 0, 2, 0, 16), (8.0, 4, -11.0, 1, 0, 0, 16), (13.5, 3, 4.0, 0, 3, 0, 16)],
    'c': [(5.5, 4, 14.0, 0, 1, 0, 16), (10.0, 4, -13.0, 1, 2, 0, 16)],
    'd': [(3.5, 4, -2.0, 1, 3, 0, 16), (9.0, 3, 7.0, 0, 0, 1, 16), (14.0, 3, -3.0, 1, 1, 0, 14)],
}
WEIGHTS = {'a': 3, 'b': 3, 'c': 2, 'd': 2}


def board_elements(yc, h, ang, layer, row, x0, x1):
    z0 = 7 + layer
    z1 = z0 + 1
    y0 = yc - h / 2
    y1 = yc + h / 2
    v0 = row * 4
    ln = x1 - x0
    rot = {'angle': ang, 'axis': 'z', 'origin': [8, yc, 8]} if ang else None
    u0 = 0 if ln >= 16 else 16 - ln
    body = box([x0, y0, z0], [x1, y1, z1], {
        'north': face([u0, v0, u0 + ln, v0 + h], '#boards'),
        'south': face([u0 + ln, v0, u0, v0 + h], '#back'),
        'up': face([u0, v0, u0 + ln, v0 + 1], '#boards'),
        'down': face([u0, v0 + h - 1, u0 + ln, v0 + h], '#boards'),
        'west': face([0, v0, 1, v0 + h], '#boards'),
        'east': face([15, v0, 16, v0 + h], '#boards'),
    }, rotation=rot)
    els = [body]
    return els


def models():
    for k, lay in LAYOUTS.items():
        els = []
        for b in lay:
            els += board_elements(*b)
        model('wooden_barricade_' + k, {
            'textures': {'particle': TEX, 'boards': TEX, 'back': 'backrooms:block/wooden_barricade_back'},
            'elements': els})


def states():
    v = {}
    for d, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
        lst = []
        for k, w in WEIGHTS.items():
            e = {'model': 'backrooms:block/wooden_barricade_' + k, 'weight': w}
            if y:
                e['y'] = y
            lst.append(e)
        v['facing=' + d] = lst
    blockstate('wooden_barricade', {'variants': v})


def item_sprite():
    """Three boards across the sprite at different tilts, with nail heads; dark same-hue outline."""
    s = blank()
    pal = W
    rows = [(3, 1), (8, -1), (12, 0)]  # (top row, slope sign: +1 = rises to the right)
    for i, (top, slope) in enumerate(rows):
        for x in range(1, 15):
            dy = 0 if slope == 0 else (-(x - 7) // 6 if slope > 0 else (x - 7) // 6)
            y = top + dy
            for k in range(3):
                yy = y + k
                if 0 <= yy < N:
                    c = pal[4] if k == 0 else pal[3] if k == 1 else pal[2]
                    if (x * 7 + i * 3 + k) % 11 == 0:
                        c = pal[2]
                    s[yy, x] = rgba(c)
            for yy in (y - 1, y + 3):
                if 0 <= yy < N and s[yy, x, 3] == 0:
                    s[yy, x] = rgba(pal[0])
        # ends outlined
        for x in (0, 15):
            dy = 0 if slope == 0 else (-(x - 7) // 6 if slope > 0 else (x - 7) // 6)
            for k in range(3):
                yy = top + dy + k
                if 0 <= yy < N:
                    s[yy, x] = rgba(pal[0])
        # nails
        for x in (2, 13):
            dy = 0 if slope == 0 else (-(x - 7) // 6 if slope > 0 else (x - 7) // 6)
            s[top + dy + 1, x] = rgba(NAIL[0])
    save_tex('wooden_barricade', s, 'item')
    flat_item_model('wooden_barricade', 'backrooms:item/wooden_barricade')
    item('wooden_barricade', 'backrooms:item/wooden_barricade')


def main():
    save_tex('wooden_barricade', boards())
    save_tex('wooden_barricade_back', boards(False))
    models()
    states()
    item_sprite()
    loot_self('wooden_barricade')


if __name__ == '__main__':
    main()
