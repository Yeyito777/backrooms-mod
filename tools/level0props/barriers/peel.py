#!/usr/bin/env python3
"""peeling_wallpaper (shell): the shell's yellow wallpaper with strips torn and hanging down, showing an older
crimson layer underneath (the red rooms' lore). Built on wallpaper.png's own pixels, so the stripes run on
unbroken into the neighbouring wallpaper. Weighted variants: a small tear, one strip, two strips."""
import numpy as np

from common import *

CR = [(84, 16, 22), (108, 24, 30), (128, 32, 36), (146, 44, 44)]     # the crimson layer, dark -> light
BACKP = [(176, 166, 136), (198, 189, 160), (216, 208, 182)]           # back of the paper (unprinted, glue-stained)
EDGE = (176, 158, 94)                                                 # the torn paper edge lifting off the wall
SHADOW = (112, 92, 52)                                                # under the hanging roll, on the yellow
SHADOW_R = CR[0]


def crimson(x, y, seed):
    """Old red wallpaper: clumpy mid shades and its own faint pattern (a dot lattice every 4 px)."""
    h = (x * 7 + y * 13 + seed * 5) % 11
    c = CR[2] if h < 6 else CR[1]
    if (x % 4 == 2 and y % 4 == 1) or (x % 4 == 0 and y % 4 == 3):
        c = CR[0]
    if h == 10:
        c = CR[3]
    return c


def inside(p, tri):
    """Point-in-triangle (pixel centre p) by sign of the three edge cross products."""
    (x, y) = p
    sg = []
    for i in range(3):
        (x1, y1), (x2, y2) = tri[i], tri[(i + 1) % 3]
        sg.append((x2 - x1) * (y - y1) - (y2 - y1) * (x - x1))
    return all(v >= -0.01 for v in sg) or all(v <= 0.01 for v in sg)


def mirror(c, a, b):
    ax, ay = a
    dx, dy = b[0] - ax, b[1] - ay
    l2 = dx * dx + dy * dy
    vx, vy = c[0] - ax, c[1] - ay
    k = (vx * dx + vy * dy) / l2
    return (ax + 2 * k * dx - vx, ay + 2 * k * dy - vy)


def dog_ear(t, a, b, c, seed, curl=0.8, jagged=True):
    """Paper torn away over triangle (a, b, c) and folded back along a-b: the crimson layer shows where it was,
    the paper's back hangs as the mirrored triangle (shortened by `curl`: its tip rolls away from the wall)."""
    r = rng(seed)
    cm = mirror(c, a, b)
    mid = ((a[0] + b[0]) / 2, (a[1] + b[1]) / 2)
    cm = (mid[0] + (cm[0] - mid[0]) * curl, mid[1] + (cm[1] - mid[1]) * curl)
    gone = np.zeros((N, N), bool)
    flap = np.zeros((N, N), int)
    for y in range(N):
        for x in range(N):
            p = (x + 0.5, y + 0.5)
            if inside(p, (a, b, c)):
                gone[y, x] = True
            if inside(p, (a, b, cm)):
                # 2 = crease (next to the fold line), 1 = flap, 3 = tip turning away
                fx, fy = b[0] - a[0], b[1] - a[1]
                dist = abs(fx * (p[1] - a[1]) - fy * (p[0] - a[0])) / np.hypot(fx, fy)
                full = abs(fx * (cm[1] - a[1]) - fy * (cm[0] - a[0])) / np.hypot(fx, fy)
                flap[y, x] = 2 if dist < 1.0 else (3 if dist > full - 1.2 else 1)
    if jagged:    # tear edges: knock out or add single pixels along the boundary of the exposed area
        for y in range(1, N - 1):
            for x in range(1, N - 1):
                edge = gone[y, x] != gone[y - 1, x] or gone[y, x] != gone[y, x - 1]
                # only bite into the paper (never leave crimson islands), and only now and then
                if edge and not gone[y, x] and not flap[y, x] and r.random() < 0.18:
                    gone[y, x] = True
    for y in range(N):
        for x in range(N):
            if gone[y, x] and not flap[y, x]:
                t[y, x] = crimson(x, y, seed)
    # the attached paper's torn edge sits a hair off the wall: a darker line just outside the exposed area
    for y in range(N):
        for x in range(N):
            if gone[y, x] or flap[y, x]:
                continue
            if (y + 1 < N and gone[y + 1, x] and not flap[y + 1, x]) or (x + 1 < N and gone[y, x + 1] and not flap[y, x + 1]):
                t[y, x] = EDGE
    for y in range(N):
        for x in range(N):
            if flap[y, x]:
                t[y, x] = {1: BACKP[1], 2: BACKP[2], 3: BACKP[0]}[flap[y, x]]
    # shadow the flap casts below and to its right
    for y in range(N):
        for x in range(N):
            if flap[y, x]:
                continue
            if (y > 0 and flap[y - 1, x]) or (x > 0 and flap[y, x - 1] and r.random() < 0.6):
                t[y, x] = SHADOW_R if gone[y, x] else SHADOW
    return gone


def models_states():
    for k in ('light', 'strip', 'heavy'):
        model('peeling_wallpaper_' + k, {
            'parent': 'minecraft:block/cube_column',
            'textures': {'side': 'backrooms:block/peeling_wallpaper_' + k, 'end': 'backrooms:block/wall_top'}})
    blockstate('peeling_wallpaper', {'variants': {'': [
        {'model': 'backrooms:block/peeling_wallpaper_light', 'weight': 4},
        {'model': 'backrooms:block/peeling_wallpaper_strip', 'weight': 3},
        {'model': 'backrooms:block/peeling_wallpaper_heavy', 'weight': 2}]}})
    item('peeling_wallpaper', 'backrooms:block/peeling_wallpaper_strip')


def main():
    base = load_rgb('wallpaper')
    alt = load_rgb('wallpaper_alt')
    t = base.copy()
    dog_ear(t, (9.0, 2.0), (2.0, 10.0), (2.0, 2.0), 1)   # mirrored: this one folds down to the right
    save_tex('peeling_wallpaper_light', t)
    t = alt.copy()
    dog_ear(t, (3.0, 1.0), (9.0, 15.0), (9.0, 1.0), 2)
    save_tex('peeling_wallpaper_strip', t)
    t = base.copy()
    dog_ear(t, (1.0, 1.0), (9.0, 15.0), (9.0, 1.0), 3, curl=0.75)
    dog_ear(t, (9.0, 3.0), (15.0, 11.0), (15.0, 1.0), 4, curl=0.85)
    save_tex('peeling_wallpaper_heavy', t)
    models_states()


if __name__ == '__main__':
    main()
