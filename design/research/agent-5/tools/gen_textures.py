#!/usr/bin/env python3
"""Generates every backrooms_l1 block texture. Re-run after any change: python3 tools/gen_textures.py

All textures are 16x16 (animations: 16x16 frames stacked vertically), built from small
hand-picked ramps with whole-pixel clumps, per `cube style`.
"""
import json
import os
import random

from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..",
                    "src/main/resources/assets/backrooms_l1/textures/block")
os.makedirs(ROOT, exist_ok=True)
T = None  # transparent


def hexc(s):
    s = s.lstrip("#")
    return tuple(int(s[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def grid(w=16, h=16, v=0):
    return [[v] * w for _ in range(h)]


def save(name, frames, mcmeta=None):
    """frames: list of 2D lists of RGBA tuples or None (transparent)."""
    h = len(frames[0])
    w = len(frames[0][0])
    img = Image.new("RGBA", (w, h * len(frames)), (0, 0, 0, 0))
    for f, fr in enumerate(frames):
        for y in range(h):
            for x in range(w):
                c = fr[y][x]
                if c is not None:
                    img.putpixel((x, f * h + y), c)
    img.save(os.path.join(ROOT, name + ".png"))
    meta = os.path.join(ROOT, name + ".png.mcmeta")
    if mcmeta is not None:
        with open(meta, "w") as fh:
            json.dump(mcmeta, fh, indent=2)
            fh.write("\n")
    elif os.path.exists(meta):
        os.remove(meta)


def paint(idx, ramp):
    return [[None if v is None else hexc(ramp[v]) for v in row] for row in idx]


def blob(g, rng, cx, cy, size, val, wrap=True, w=16, h=16, guard=None):
    """A 1..size pixel clump grown by random steps (wraps for seamless tiling)."""
    x, y = cx, cy
    for _ in range(size):
        xx, yy = (x % w, y % h) if wrap else (x, y)
        if 0 <= xx < w and 0 <= yy < h and (guard is None or guard(xx, yy)):
            g[yy][xx] = val
        dx, dy = rng.choice([(1, 0), (-1, 0), (0, 1), (0, -1), (1, 0), (-1, 0)])
        x, y = x + dx, y + dy


# ---------------------------------------------------------------- concrete
# Floor: warm mid grey, trowelled warehouse slab. Ramp dark -> light.
FLOOR = ["#5f5e5a", "#6b6a66", "#757470", "#7e7d79", "#878682", "#91908b"]
# Wall: a touch lighter and cooler, board-formed cast concrete.
WALL = ["#66696a", "#727576", "#7c7f80", "#858889", "#8e9192", "#999c9c"]


def mottled(rng, weights, copy=0.5, w=16, h=16):
    """Random shade per pixel, then about half the pixels copy a neighbour (wrapping):
    gives vanilla-like 1-3 px clumps instead of static or flat fields."""
    vals = [v for v, n in weights for _ in range(n)]
    g = [[rng.choice(vals) for _ in range(w)] for _ in range(h)]
    for _ in range(2):
        src = [row[:] for row in g]
        for y in range(h):
            for x in range(w):
                if rng.random() < copy:
                    dx, dy = rng.choice([(1, 0), (-1, 0), (0, 1), (0, -1)])
                    g[y][x] = src[(y + dy) % h][(x + dx) % w]
    return g


def concrete_base(seed, base=3):
    rng = random.Random(seed)
    g = mottled(rng, [(base - 2, 1), (base - 1, 5), (base, 14), (base + 1, 5), (base + 2, 1)], copy=0.45)
    return g, rng


def floor_textures():
    a, _ = concrete_base(11)
    b, _ = concrete_base(23)
    # Hairline crack: a meandering 1 px line kept inside the tile so seams stay clean.
    c, rng = concrete_base(37)
    x, y = 3, 4
    for step in range(11):
        c[y][x] = 0
        if step % 3 == 2 and 0 < y < 15:
            c[y + 1][x] = 1
        x += 1
        y += rng.choice([0, 0, 1, -1]) if 2 < y < 13 else 0
    c[y][x] = 1
    # Damp/oil stain: an irregular patch one-two shades darker.
    d, rng = concrete_base(41)
    patch = [(x, y) for y in range(16) for x in range(16)
             if ((x - 8.5) ** 2) / 22 + ((y - 7.5) ** 2) / 14 < 1.0 + 0.35 * rng.random()]
    for (x, y) in patch:
        d[y][x] = max(0, d[y][x] - 2)
    # Oil stain core
    for _ in range(4):
        blob(d, rng, 8 + rng.randrange(-2, 3), 7 + rng.randrange(-1, 2), 3, 0, wrap=False)
    for name, g in (("concrete_floor", a), ("concrete_floor_2", b),
                    ("concrete_floor_cracked", c), ("concrete_floor_stained", d)):
        save(name, [paint(g, FLOOR)])


def wall_textures():
    def formed(seed):
        g, rng = concrete_base(seed)
        # Faint board-form grain: short horizontal dashes, one shade down.
        for _ in range(7):
            x, y, n = rng.randrange(16), rng.randrange(16), rng.choice([2, 3, 4])
            for i in range(n):
                g[y][(x + i) % 16] = 2
        return g, rng

    a, _ = formed(101)
    b, _ = formed(131)
    # Form-tie holes: two small dark sockets with a lighter lip, on the form's grid.
    c, _ = formed(151)
    for (hx, hy) in ((4, 7), (11, 7)):
        c[hy][hx] = 0
        c[hy][hx + 1] = 1
        c[hy + 1][hx] = 1
        c[hy + 1][hx + 1] = 1
        c[hy - 1][hx] = 4
        c[hy - 1][hx + 1] = 4
    # Water streak: a dark run from a seep point, narrowing as it falls.
    d, rng = formed(171)
    x = 7
    for y in range(1, 15):
        w = 3 if y < 6 else 2 if y < 11 else 1
        for i in range(w):
            if 0 <= x + i < 16:
                d[y][x + i] = max(0, min(d[y][x + i], 3) - 2 + (1 if (y + i) % 5 == 0 else 0))
        if y % 4 == 3:
            x += rng.choice([0, 1, -1]) if w > 1 else 0
    d[1][7] = 0
    d[1][8] = 0
    for name, g in (("concrete_wall", a), ("concrete_wall_2", b),
                    ("concrete_wall_ties", c), ("concrete_wall_streaked", d)):
        save(name, [paint(g, WALL)])


# ---------------------------------------------------------------- crate
# Pine crate: seam, dark, mid, light, highlight; frame boards are one step darker.
WOOD = ["#3f2f1c", "#6f5432", "#84663d", "#977747", "#a88752", "#b8975e"]
STENCIL = "#2e2b26"


def grain(g, rng, x0, y0, x1, y1, base, n, horizontal=True):
    for _ in range(n):
        if horizontal:
            x, y = rng.randrange(x0, x1), rng.randrange(y0, y1)
            ln = rng.choice([2, 3, 4])
            v = base + rng.choice([-1, -1, 1])
            for i in range(ln):
                if x + i < x1:
                    g[y][x + i] = v
        else:
            x, y = rng.randrange(x0, x1), rng.randrange(y0, y1)
            ln = rng.choice([2, 3, 4])
            v = base + rng.choice([-1, -1, 1])
            for i in range(ln):
                if y + i < y1:
                    g[y + i][x] = v


def crate_frame(g, rng):
    # Frame boards: top/bottom rails full width, posts between them.
    for y in range(16):
        for x in range(16):
            if y < 2 or y > 13 or x < 2 or x > 13:
                g[y][x] = 2
    grain(g, rng, 2, 0, 14, 2, 2, 3)
    grain(g, rng, 2, 14, 14, 16, 2, 3)
    grain(g, rng, 0, 2, 2, 14, 2, 3, horizontal=False)
    grain(g, rng, 14, 2, 16, 14, 2, 3, horizontal=False)
    # 1 px bevels: light top/left, dark bottom/right of each rail and post.
    for x in range(16):
        g[0][x] = 3
        g[15][x] = 1
    for y in range(1, 15):
        g[y][0] = 3
        g[y][15] = 1
    for x in range(2, 14):
        g[2][x] = 1  # shadow line under the top rail
        g[13][x] = 1  # seam above the bottom rail
    for y in range(2, 14):
        g[y][2] = 1
        g[y][13] = 1
    # Nails in the corners.
    for (x, y) in ((1, 1), (14, 1), (1, 14), (14, 14)):
        g[y][x] = 0


def crate_side(seed, brace=True, stencil=None):
    rng = random.Random(seed)
    g = grid(v=3)
    # Three inner boards, 4 rows each, seam on their bottom row.
    for top in (2, 6, 10):
        grain(g, rng, 3, top, 13, top + 3, 3, 3)
        for x in range(3, 13):
            g[top + 3][x] = 1
    if brace:
        # Diagonal brace, 2 px wide, bottom-left to top-right.
        for i in range(12):
            x, y = 2 + i, 13 - i
            for dx in (0, 1):
                if 3 <= x + dx <= 12 and 3 <= y <= 12:
                    g[y][x + dx] = 4
            if 3 <= x + 2 <= 12 and 3 <= y <= 12:
                g[y][x + 2] = 1
    crate_frame(g, rng)
    out = paint(g, WOOD)
    if stencil:
        for (x, y) in stencil:
            out[y][x] = hexc(STENCIL)
    return out


# Two "this way up" arrows over a base line, stencilled (the line keeps a stencil bridge).
ARROW = ["..X..",
         ".XXX.",
         "X.X.X",
         "..X..",
         "..X..",
         "..X..",
         "..X.."]
ARROWS = [(ax + dx, 3 + dy) for ax in (3, 9) for dy, row in enumerate(ARROW)
          for dx, c in enumerate(row) if c == "X"]
ARROWS += [(x, 11) for x in range(3, 14) if x != 8]  # 1 px bridge


def crate_top(seed):
    rng = random.Random(seed)
    g = grid(v=3)
    # Four lid planks running north-south, 3 px each with a 1 px seam.
    for left in (2, 5, 8, 11):
        grain(g, rng, left, 2, left + 2, 14, 3, 3, horizontal=False)
        if left + 2 < 14:
            for y in range(2, 14):
                g[y][left + 2] = 1
        if left == 11:
            pass
    crate_frame(g, rng)
    return paint(g, WOOD)


def crate_textures():
    save("supply_crate_side", [crate_side(5)])
    save("supply_crate_front", [crate_side(7, brace=False, stencil=ARROWS)])
    save("supply_crate_top", [crate_top(9)])


# ---------------------------------------------------------------- shelf
STEEL = ["#353c40", "#414a4f", "#4c565c", "#566168", "#616d74", "#6e7b82"]
RUST = ["#5a3e2b", "#734f33"]


def steel(seed, rust=3):
    rng = random.Random(seed)
    g = mottled(rng, [(1, 1), (2, 6), (3, 10), (4, 5)], copy=0.55)
    # Scratches: short light lines.
    for _ in range(3):
        x, y = rng.randrange(16), rng.randrange(16)
        for i in range(rng.choice([2, 3])):
            g[y][(x + i) % 16] = 5
    out = paint(g, STEEL)
    for _ in range(rust):
        x, y = rng.randrange(16), rng.randrange(16)
        out[y][x] = hexc(RUST[0])
        out[y][(x + 1) % 16] = hexc(RUST[1])
    return out


def shelf_crate_sheet():
    """Small crates on the shelf. Regions (x, y, w, h):
    c1 front (0,0,6,6)  c1 side (6,0,7,6)  c1 top (0,6,6,7)
    c2 front (6,6,5,5)  c2 side (11,6,5,5) c2 top (6,11,5,5) (c2 is a 5 px cube)  spare filled with wood."""
    rng = random.Random(77)
    g = grid(v=3)
    grain(g, rng, 0, 0, 16, 16, 3, 30)

    def face(x0, y0, w, h, boards_horizontal=True):
        for y in range(y0, y0 + h):
            for x in range(x0, x0 + w):
                edge = x in (x0, x0 + w - 1) or y in (y0, y0 + h - 1)
                g[y][x] = 2 if edge else 3
        for x in range(x0, x0 + w):
            g[y0][x] = 3 if x < x0 + w - 1 else 2
            g[y0 + h - 1][x] = 1
        for y in range(y0, y0 + h):
            g[y][x0 + w - 1] = 1
        if boards_horizontal:
            mid = y0 + h // 2
            for x in range(x0 + 1, x0 + w - 1):
                g[mid][x] = 1
            gx = x0 + 1 + rng.randrange(max(1, w - 3))
            g[y0 + 1][gx] = 4
        else:
            mid = x0 + w // 2
            for y in range(y0 + 1, y0 + h - 1):
                g[y][mid] = 1
        g[y0][x0] = 0  # nail

    face(0, 0, 6, 6)
    face(6, 0, 7, 6)
    face(0, 6, 6, 7, boards_horizontal=False)
    face(6, 6, 5, 5)
    face(11, 6, 5, 5)
    face(6, 11, 5, 5, boards_horizontal=False)
    save("shelf_crate", [paint(g, WOOD)])


# ---------------------------------------------------------------- lamp
ENAMEL = ["#26332a", "#2e3d32", "#36473a", "#3f5243", "#495d4c"]
CHIP = "#7b7f78"
INNER = ["#b9b4a1", "#c9c4b0", "#d7d2bf", "#e2ddcb"]
WIRE = ["#2a2a2a", "#454545", "#5e5e5e"]


def lamp_metal():
    rng = random.Random(201)
    g = mottled(rng, [(1, 3), (2, 12), (3, 4)], copy=0.6)
    out = paint(g, ENAMEL)
    for _ in range(3):  # chipped enamel showing bare steel
        out[rng.randrange(16)][rng.randrange(16)] = hexc(CHIP)
    save("caged_lamp_metal", [out])


def lamp_inner():
    rng = random.Random(211)
    g = mottled(rng, [(0, 1), (1, 6), (2, 10), (3, 5)])
    save("caged_lamp_reflector", [paint(g, INNER)])


def lamp_cage():
    """Wire guard. Side panels are 7x6 at (0,0); the bottom is 7x7 at (0,8)."""
    g: list = [[None] * 16 for _ in range(16)]
    # Side: rings at top/bottom rows, uprights at x = 0, 3, 6.
    for x in range(7):
        g[0][x] = 2
        g[5][x] = 1
    for y in range(6):
        for x in (0, 6):
            g[y][x] = 1
        g[y][3] = 2 if y % 2 == 0 else 1
    # Bottom: outer ring + cross.
    for i in range(7):
        g[8][i] = 1
        g[14][i] = 1
        g[8 + i][0] = 1
        g[8 + i][6] = 1
        g[11][i] = 2
        g[8 + i][3] = 2
    g[11][3] = 0
    save("caged_lamp_cage", [[[None if v is None else hexc(WIRE[v]) for v in row] for row in g]])


BULB_ON = ["#d98f2e", "#f0b84a", "#fcd97c", "#fff1bd", "#fffbe8"]
BULB_DIM = ["#8a5a24", "#a8712f", "#bf8a3e", "#cfa055", "#d8b06a"]
BULB_OFF = ["#4a3d2c", "#5b4b35", "#6b5a40", "#7a6a4f", "#8a7a5e"]


def bulb_frame(ramp):
    # Bulb faces use 4x4 regions: (0,0) sides, (4,0) bottom. Hot filament centre.
    side = [[1, 2, 2, 1],
            [2, 3, 4, 2],
            [2, 4, 3, 2],
            [1, 2, 2, 0]]
    bottom = [[1, 2, 2, 1],
              [2, 3, 4, 2],
              [2, 4, 4, 2],
              [1, 2, 2, 1]]
    g = grid(v=2)
    for y in range(16):
        for x in range(16):
            g[y][x] = side[y % 4][x % 4]
    for y in range(4):
        for x in range(4):
            g[y][4 + x] = bottom[y][x]
    return paint(g, ramp)


def lamp_bulbs():
    on, dim, off = bulb_frame(BULB_ON), bulb_frame(BULB_DIM), bulb_frame(BULB_OFF)
    # Three irregular schedules (frame 0 = on, 1 = dim, 2 = off), picked per position.
    schedules = {
        "caged_lamp_bulb": [(0, 97), (1, 2), (0, 3), (2, 2), (0, 61), (1, 1), (0, 140), (2, 4), (1, 2), (0, 2), (2, 1), (0, 88)],
        "caged_lamp_bulb_2": [(0, 153), (1, 3), (0, 44), (2, 1), (1, 1), (0, 211), (1, 2), (0, 1), (1, 2), (0, 37)],
        "caged_lamp_bulb_3": [(0, 41), (2, 3), (0, 2), (2, 6), (1, 2), (0, 119), (1, 1), (0, 76), (2, 2), (0, 3), (1, 4), (0, 160)],
    }
    for name, sched in schedules.items():
        save(name, [on, dim, off], {"animation": {
            "frames": [{"index": i, "time": t} for (i, t) in sched]}})
    save("caged_lamp_bulb_off", [off])


def main():
    floor_textures()
    wall_textures()
    crate_textures()
    save("metal_shelf", [steel(301)])
    shelf_crate_sheet()
    lamp_metal()
    lamp_inner()
    lamp_cage()
    lamp_bulbs()
    print("textures written to", os.path.normpath(ROOT))


if __name__ == "__main__":
    main()
