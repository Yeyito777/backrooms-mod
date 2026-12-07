#!/usr/bin/env python3
"""peeling_wallpaper (shell): the shell's yellow wallpaper coming away in vertical strips, showing an older, darker
crimson paper underneath (the red rooms' lore). Built on wallpaper.png's own pixels, so the stripes run on unbroken
into the neighbouring wallpaper; only the torn areas change.

How real peeling reads: a strip lets go at the top edge and hangs down, its free end curled into a roll (the dull
back of the paper, lit on top, shaded under, a shadow beneath); or a seam lifts and
its edge curls outward. Torn edges are ragged, by whole pixels.

Weighted variants: 'light' (a lifting seam + a small curl from the top), 'strip' (one strip down to two-thirds),
'heavy' (two strips, one hanging almost to the bottom)."""
import numpy as np

from common import *

# old patterned crimson paper: dark, low saturation, a few shades
CR = [(60, 25, 26), (74, 32, 32), (88, 40, 38), (101, 49, 44), (114, 60, 52)]
# back of the yellow paper: dull aged manila, darker and greyer than the printed face
BACK = [(136, 122, 86), (152, 138, 98), (167, 153, 110)]
LIFT = (180, 163, 98)              # attached paper along a tear, standing a hair off the wall
SHADOW = (126, 110, 66)            # cast on the yellow
SHADOW_R = (42, 16, 18)            # cast on the crimson


def crimson(x, y):
    """Old striped crimson paper (its own 4 px stripe, offset from the yellow's): clumped mid shades, a dark
    pinstripe, a faint lighter thread now and then."""
    h = (x * 5 + y * 3 + (x // 3) * 7 + (y // 2) * 11) % 13
    c = CR[2] if h < 7 else CR[1]
    if x % 4 == 3:
        c = CR[0]
    elif x % 4 == 1 and h < 5:
        c = CR[3]
    if h == 12 and x % 4 != 3:
        c = CR[4] if y % 3 == 0 else CR[3]
    return c


def walk(r, n, lo=-1, hi=1):
    """Ragged offsets: a random walk by whole pixels, clipped to [lo, hi]."""
    v, out = 0, []
    for _ in range(n):
        if r.random() < 0.4:      # edges hold for a few rows, then jog by a pixel
            v = int(np.clip(v + r.choice([-1, 1]), lo, hi))
        out.append(v)
    return out


class Peel:
    def __init__(self, base, seed):
        self.t = base.copy()
        self.r = rng(seed)
        self.gone = np.zeros((N, N), bool)
        self.paper = {}     # (y, x) -> colour drawn over everything (rolls, lifted edges)
        self.shade = set()  # (y, x) shadows, applied last

    def strip(self, x0, x1, bottom, roll=3, drift=1):
        """Paper gone from the top edge down to a ragged `bottom` between ragged sides x0..x1, the free end hanging
        as a roll just below it, `drift` px longer on the right (it hangs off the wall, so it isn't cut square)."""
        r = self.r
        left, right = walk(r, N), walk(r, N)
        bot = {x: bottom + int(r.integers(-1, 2)) for x in range(x0 - 2, x1 + 3)}
        for y in range(N):
            for x in range(x0 + left[y], x1 + right[y] + 1):
                if 0 <= x < N and y <= bot[x]:
                    self.gone[y, x] = True
        # the roll: the dull back of the paper, lit on top and shaded underneath, ends rounded off (one row
        # shorter), one row of shadow under it on the wall
        rows = [BACK[2]] + [BACK[1]] * (roll - 2) + [BACK[0]]
        start = x0 - 1 + int(r.random() < 0.5)
        end = x1 + 1 + drift
        for x in range(start, end + 1):
            if not 0 <= x < N:
                continue
            y0 = max(bot[min(x, x1 + 2)], bot[max(x - 1, x0 - 2)]) + 1
            n = len(rows) - (1 if x in (start, end) else 0)
            col = rows[:n - 1] + [rows[-1]] if n >= 2 else rows[:1]
            for k, c in enumerate(col):
                if y0 + k < N:
                    self.paper[(y0 + k, x)] = c
            self.shade.add((y0 + len(col), x))
        return self

    def seam(self, x, y0, y1, width=2, side=1):
        """A seam letting go between y0 and y1: the strip's edge curls out from the wall, opening a long ragged
        lens of crimson (widest in the middle) with the curled edge (paper back) beside it and a shadow past that."""
        r = self.r
        for y in range(y0, y1 + 1):
            f = np.sin(np.pi * (y - y0 + 0.5) / (y1 - y0 + 1))
            w = int(round(width * f + r.choice([-0.4, 0, 0.4])))
            for k in range(0, max(w, 1)):
                self.gone[y, x + k * side] = True
            if w >= 1:
                ex = x + w * side
                self.paper[(y, ex)] = BACK[2] if f > 0.8 else BACK[1]
                if f > 0.5:
                    self.paper[(y, ex + side)] = BACK[0]
                    self.shade.add((y, ex + 2 * side))
                else:
                    self.shade.add((y, ex + side))
        return self

    def done(self, residue=3):
        t, r = self.t, self.r
        for y in range(N):
            for x in range(N):
                if self.gone[y, x]:
                    t[y, x] = crimson(x, y)
        # the attached paper's torn edge, standing a hair off the wall
        for y in range(N):
            for x in range(N):
                if self.gone[y, x] or (y, x) in self.paper:
                    continue
                nb = [(y + 1, x), (y, x - 1), (y, x + 1)]
                if any(0 <= yy < N and 0 <= xx < N and self.gone[yy, xx] for yy, xx in nb) and r.random() < 0.7:
                    t[y, x] = LIFT
        # scraps of the yellow paper's backing still glued to the crimson
        ys, xs = np.nonzero(self.gone)
        for i in r.choice(len(ys), min(residue, len(ys)), replace=False):
            t[ys[i], xs[i]] = BACK[0]
        for (y, x), c in self.paper.items():
            t[y, x] = c
        for (y, x) in self.shade:
            if (y, x) in self.paper or not (0 <= x < N and 0 <= y < N):
                continue
            t[y, x] = SHADOW_R if self.gone[y, x] else SHADOW
        return t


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
    save_tex('peeling_wallpaper_light', Peel(base, 1).seam(3, 4, 14, width=2).strip(9, 12, 9, roll=2, drift=1).done(2))
    save_tex('peeling_wallpaper_strip', Peel(alt, 2).strip(3, 8, 11, roll=3).done(3))
    save_tex('peeling_wallpaper_heavy', Peel(base, 3).strip(1, 6, 12, roll=3).strip(10, 14, 7, roll=2, drift=0)
             .done(5))
    models_states()


if __name__ == '__main__':
    main()
