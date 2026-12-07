#!/usr/bin/env python3
"""Generates every backrooms texture (16x16, vanilla-style ramps, clumps, no baked lighting).

Usage: gen_textures.py OUT_DIR   (OUT_DIR = .../assets/backrooms/textures/block)
"""
import json
import os
import sys

import numpy as np
from PIL import Image

OUT = sys.argv[1]
os.makedirs(OUT, exist_ok=True)


def rgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def clumps(seed, n=16, passes=1, w=None):
    """Tileable value field with 1-3 px clumps (box blur with wraparound)."""
    r = np.random.default_rng(seed)
    f = r.random((n, w or n))
    for _ in range(passes):
        f = (f + np.roll(f, 1, 0) + np.roll(f, -1, 0) + np.roll(f, 1, 1) + np.roll(f, -1, 1)) / 5.0
    f = (f - f.min()) / (f.max() - f.min() + 1e-9)
    return f


def quant(field, cuts):
    """Field 0..1 -> ramp index via quantile cuts (fractions of pixels below each step)."""
    qs = np.quantile(field, cuts)
    return np.searchsorted(qs, field)


def paint(idx, ramp):
    ramp = np.array([rgb(c) if isinstance(c, str) else c for c in ramp], dtype=np.uint8)
    img = ramp[np.clip(idx, 0, len(ramp) - 1)]
    a = np.full(idx.shape + (1,), 255, np.uint8)
    return np.concatenate([img, a], axis=2)


def save(name, frames, mcmeta=None):
    """frames: list of HxWx4 uint8 arrays (stacked vertically when > 1)."""
    arr = np.concatenate(frames, axis=0) if len(frames) > 1 else frames[0]
    Image.fromarray(arr.astype(np.uint8), "RGBA").save(os.path.join(OUT, name + ".png"))
    meta = os.path.join(OUT, name + ".png.mcmeta")
    if mcmeta is not None:
        with open(meta, "w") as fh:
            json.dump(mcmeta, fh, indent=2)
    elif os.path.exists(meta):
        os.remove(meta)


def px(img, x, y, c, a=255):
    c = rgb(c) if isinstance(c, str) else c
    img[y % img.shape[0], x % img.shape[1]] = (*c, a)


# --------------------------------------------------------------------------------------------
# Level 0 wallpaper: pale mono-yellow, faint vertical stripes every 4 px, soft discoloration.
WALL = ["#a48f4f", "#b29d5a", "#bfaa65", "#c9b56e", "#d3c07a", "#dccb86"]  # 0 darkest .. 5 lightest


def wallpaper_idx(seed, stain=None):
    f = clumps(seed, passes=1)
    idx = 2 + (f > 0.5).astype(int)            # base 2/3 clumps
    idx[f > 0.86] = 4                           # light flecks
    # vertical pattern: thin darker line every 4 px, and a dotted lighter thread beside it
    for x in range(0, 16, 4):
        col = idx[:, x]
        idx[:, x] = np.where(col >= 3, 2, 1)
        for y in range(16):
            if (y + x // 4 * 2) % 4 == 0:
                idx[y, x + 2] = 4
    if stain is not None:
        cx, cy, rx, ry, sseed = stain
        g = clumps(sseed, passes=2)
        yy, xx = np.mgrid[0:16, 0:16]
        d = ((xx - cx) / rx) ** 2 + ((yy - cy) / ry) ** 2 + (g - 0.5) * 0.9
        idx[d < 1.0] -= 1
        idx[d < 0.35] -= 1
    return np.clip(idx, 0, 5)


save("wallpaper", [paint(wallpaper_idx(11), WALL)])
save("wallpaper_stained", [paint(wallpaper_idx(12, stain=(9, 11, 5.5, 4.5, 5)), WALL)])
save("wallpaper_faded", [paint(wallpaper_idx(13, stain=(4, 3, 4.5, 3.5, 9)), WALL)])

# Baseboard: same paper above, a 4 px painted wooden board along the bottom.
BOARD = ["#6e5a32", "#806a3c", "#8f7845", "#9c854f"]
for name, seed in (("wallpaper_baseboard", 21), ("wallpaper_baseboard_stained", 22)):
    stain = (10, 10, 5, 3.5, 3) if name.endswith("stained") else None
    img = paint(wallpaper_idx(seed, stain), WALL)
    b = clumps(seed + 100, passes=1)
    bi = quant(b, [0.25, 0.7]) + 1   # 1..3
    for y in range(12, 16):
        for x in range(16):
            if y == 12:
                c = BOARD[3]                      # top lip catches light
            elif y == 15:
                c = BOARD[0]                      # bottom edge
            else:
                c = BOARD[min(3, int(bi[y, x]))] if (x + y) % 7 else BOARD[1]
            px(img, x, y, c)
    for x in range(16):  # shadow line between paper and lip
        px(img, x, 11, WALL[1] if x % 5 else WALL[0])
    save(name, [img])

# --------------------------------------------------------------------------------------------
# Moist carpet: brownish yellow loop pile, damp dark blotches.
CARPET = ["#7a6630", "#877236", "#937e3d", "#9e8843", "#a8924a", "#b29c52"]
WET = ["#4f4322", "#5a4c27", "#66572d"]


def carpet_idx(seed, damp=0.0, dseed=0):
    f = clumps(seed, passes=2)
    idx = quant(f, [0.2, 0.5, 0.8]) + 2   # 2..5
    # loop pile: short 2 px strokes, alternating rows lean left/right (like wool, finer)
    r = np.random.default_rng(seed + 7)
    for _ in range(22):
        x, y = r.integers(0, 16, 2)
        step = 1 if y % 2 else -1
        v = max(1, idx[y, x] - 1) if r.random() < 0.65 else min(5, idx[y, x] + 1)
        idx[y, x] = v
        idx[y, (x + step) % 16] = v
    if damp > 0:
        g = clumps(dseed, passes=2)
        idx = np.where(g > 1 - damp, idx - 2, idx)
    return idx


def carpet_img(idx):
    full = CARPET
    img = paint(np.clip(idx, 0, 5), full)
    low = idx < 0
    wet = paint(np.clip(idx + 3, 0, 2), WET)
    img[low] = wet[low]
    return img


save("moist_carpet", [carpet_img(carpet_idx(31, damp=0.12, dseed=4))])
save("moist_carpet_damp", [carpet_img(carpet_idx(32, damp=0.22, dseed=8))])
save("moist_carpet_dry", [carpet_img(carpet_idx(33))])

# Puddles: water sits on the pile; a few glints wander over it (irregular timing).
POOL = ["#4f4424", "#5e522c", "#6b5f36", "#7d7146"]
GLINT = ["#a59d74", "#cfc9a6", "#f1eed9"]


def puddle_mask(cx, cy, rx, ry, seed):
    g = clumps(seed, passes=2)
    yy, xx = np.mgrid[0:16, 0:16]
    return ((xx - cx) / rx) ** 2 + ((yy - cy) / ry) ** 2 + (g - 0.5) * 0.8


def puddle_frames(base, puddles, glints, nframes):
    """puddles: list of (cx,cy,rx,ry,seed). glints: per frame list of (x,y,level)."""
    frames = []
    pool = np.zeros((16, 16), bool)
    rim = np.zeros((16, 16), bool)
    for p in puddles:
        d = puddle_mask(*p)
        pool |= d < 1.0
        rim |= (d >= 1.0) & (d < 1.55)
    g = clumps(sum(p[4] for p in puddles) + 3, passes=1)
    deep = quant(g, [0.3, 0.75])
    edge = np.zeros((16, 16), bool)
    for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        edge |= ~np.roll(np.roll(pool, dy, 0), dx, 1)
    deep = np.where(pool & edge, 0, np.minimum(deep + 1, 3))   # dark wet lip at the waterline, reflective inside
    for k in range(nframes):
        img = base.copy()
        wetrim = img.copy()
        wetrim[..., :3] = (wetrim[..., :3].astype(int) * 0.8).astype(np.uint8)
        img[rim] = wetrim[rim]
        pimg = paint(deep, POOL)
        img[pool] = pimg[pool]
        for (x, y, lvl) in glints[k]:
            if pool[y, x]:
                px(img, x, y, GLINT[lvl])
        frames.append(img)
    return frames


puddle_base = carpet_img(carpet_idx(41, damp=0.25, dseed=12))
P1 = [(7.0, 8.5, 5.8, 4.6, 2), (12.0, 3.0, 2.6, 1.9, 6)]
gl = [
    [(6, 7, 2), (7, 7, 1), (9, 9, 0)],
    [(6, 7, 1), (9, 9, 1)],
    [(5, 8, 1), (9, 9, 2), (10, 9, 0)],
    [(4, 8, 0), (8, 10, 1), (12, 3, 1)],
    [(8, 6, 1), (12, 3, 2), (13, 3, 0)],
    [(7, 7, 2), (8, 7, 0), (10, 8, 1)],
]
save("moist_carpet_puddle", puddle_frames(puddle_base, P1, gl, 6), {
    "animation": {"frames": [{"index": 0, "time": 22}, {"index": 1, "time": 6}, {"index": 2, "time": 14},
                             {"index": 3, "time": 4}, {"index": 4, "time": 18}, {"index": 5, "time": 9},
                             {"index": 1, "time": 5}, {"index": 3, "time": 11}]}})

# Soaked "wet floor": the whole pile is dark and wet (same weave, darker ramp), shallow pools, few glints.
SOAK = ["#493d1e", "#544624", "#5f5029", "#6a5a2f", "#756435", "#7f6d3b"]


def soaked_variant(name, seed, pools, glints, sched):
    idx = carpet_idx(seed)
    base = paint(np.clip(idx, 0, 5), SOAK)
    save(name, puddle_frames(base, pools, glints, len(glints)),
         {"animation": {"frames": [{"index": i, "time": t} for i, t in sched]}})


soaked_variant("soaked_carpet", 51, [(5.0, 6.0, 3.4, 2.4, 22), (12.0, 12.0, 2.2, 1.6, 24)],
               [[(4, 6, 2)], [(5, 6, 1), (12, 12, 0)], [(6, 5, 0), (11, 12, 2)], [], [(4, 7, 1)]],
               [(0, 11), (1, 7), (2, 15), (3, 23), (4, 6), (1, 9)])
soaked_variant("soaked_carpet_b", 52, [(10.0, 4.0, 3.0, 2.2, 31)],
               [[], [(10, 4, 2)], [(9, 4, 1), (11, 3, 0)], [(10, 5, 1)]],
               [(0, 19), (1, 5), (2, 9), (3, 14), (0, 8), (2, 4)])
soaked_variant("soaked_carpet_c", 53, [(4.0, 11.0, 2.4, 1.8, 41), (11.5, 6.5, 1.8, 1.4, 42)],
               [[(4, 11, 1)], [], [(3, 11, 2), (11, 6, 0)], [(11, 7, 2)]],
               [(0, 13), (1, 21), (2, 6), (3, 10), (1, 7)])

# --------------------------------------------------------------------------------------------
# Drop-ceiling tile: dingy off-white acoustic tile with pinhole fissures; 1 px grid on top/left.
CEIL = ["#aaa483", "#c2bd9c", "#d3cfb0", "#dcd9bc", "#e4e1c7"]
GRID = ["#b4af90", "#c6c1a3"]


def ceiling_img(seed, stain=None):
    f = clumps(seed, passes=2)
    idx = quant(f, [0.3, 0.8]) + 2          # 2..4, soft
    r = np.random.default_rng(seed + 3)
    for _ in range(16):                     # pinholes and short fissures: 1-2 px dents
        x, y = r.integers(1, 16, 2)
        idx[y, x] = 1
        if r.random() < 0.35:
            idx[y, min(15, x + 1)] = 1
        elif r.random() < 0.3:
            idx[min(15, y + 1), x] = 2
    if stain is not None:
        cx, cy, rx, ry, s = stain
        d = puddle_mask(cx, cy, rx, ry, s)
        ring = (d > 0.62) & (d < 1.0) & (clumps(s + 1, passes=1) > 0.25)
        idx = np.where(d < 1.0, np.maximum(idx - 1, 0), idx)
    img = paint(idx, CEIL)
    if stain is not None:
        tea = paint(np.zeros((16, 16), int), ["#9c8655"])
        img[ring] = tea[ring]
        inner = paint(np.zeros((16, 16), int), ["#bcac7c"])
        m = (d <= 0.55)
        img[m & (idx <= 2)] = inner[m & (idx <= 2)]
    for i in range(16):
        px(img, i, 0, GRID[1] if i % 6 else GRID[0])
        px(img, 0, i, GRID[0] if i % 6 else GRID[1])
    return img


save("ceiling_tile", [ceiling_img(61)])
save("ceiling_tile_b", [ceiling_img(62)])
save("ceiling_tile_stained", [ceiling_img(63, stain=(9, 8, 5.0, 3.6, 34))])

# --------------------------------------------------------------------------------------------
# Fluorescent troffer parts.
# trim: painted steel frame (same family as the ceiling grid); housing: white enamel reflector.
trim = paint(quant(clumps(71), [0.3, 0.8]), ["#b9b59b", "#c9c6ad", "#d5d2ba"])
for i in range(16):
    px(trim, i, 0, "#dedbc4")
    px(trim, 0, i, "#dedbc4")
save("fluorescent_trim", [trim])
house = paint(quant(clumps(72), [0.25, 0.75]), ["#cfcfc3", "#dcdcd1", "#e6e6dc"])
save("fluorescent_housing", [house])

# Tubes: 16x16 sheet, a 2 px wide tube lengthwise (cols 0-1 used), with dark end caps rows.
# Frames: 0 on, 1 flicker-dim, 2 nearly off (blue-grey glass), 3 half-lit (one end glowing).
TUBE_ON = ["#f4f6ea", "#ffffff"]
TUBE_DIM = ["#b9bdb2", "#c9cdc2"]
TUBE_OFF = ["#5e6561", "#6b726d"]


def tube_frame(kind):
    img = np.zeros((16, 16, 4), np.uint8)
    for y in range(16):
        for x in range(16):
            if kind == "on":
                c = TUBE_ON[(x % 2)]
            elif kind == "dim":
                c = TUBE_DIM[(x % 2)]
            elif kind == "off":
                c = TUBE_OFF[(x % 2)]
            else:  # half: glowing near the ends, grey in the middle
                c = TUBE_ON[x % 2] if (y < 4 or y > 11) else TUBE_DIM[x % 2] if (y < 6 or y > 9) else TUBE_OFF[x % 2]
            px(img, x, y, c)
    return img


def diffuser_frame(kind):
    """Prismatic acrylic: a lattice of small pyramids (diamond grid), translucent."""
    base = {"on": ("#eef0e4", "#ffffff", "#d8dbcd"), "dim": ("#b2b5a9", "#c3c6ba", "#9da095"),
            "off": ("#5a5f58", "#676c64", "#4e534c"), "half": ("#d7dacf", "#eef0e4", "#c2c5b9")}[kind]
    img = np.zeros((16, 16, 4), np.uint8)
    for y in range(16):
        for x in range(16):
            u, v = x % 4, (y + (2 if (x // 4) % 2 else 0)) % 4
            if u in (1, 2) and v in (1, 2):
                c, a = base[1], 205     # prism (2x2, bright)
            elif u == 0 or v == 0:
                c, a = base[2], 150     # lattice lines between prisms
            else:
                c, a = base[0], 125
            px(img, x, y, c, a)
    return img


KINDS = ["on", "dim", "off", "half"]
# Irregular flicker schedules (ticks); each fixture variant gets its own so a room never blinks in sync.
SCHED = {
    "a": [(0, 160), (1, 2), (0, 3), (2, 2), (0, 90), (1, 3), (0, 46), (2, 1), (1, 2), (0, 2), (2, 3), (0, 120)],
    "b": [(0, 70), (3, 4), (0, 2), (2, 2), (3, 3), (0, 210), (1, 1), (0, 1), (1, 2), (0, 64)],
    "c": [(0, 260), (2, 4), (1, 2), (2, 7), (0, 3), (2, 2), (0, 140), (1, 3), (0, 30)],
}
for v, sched in SCHED.items():
    meta = {"animation": {"frames": [{"index": i, "time": t} for i, t in sched]}}
    save("fluorescent_tube_" + v, [tube_frame(k) for k in KINDS], meta)
    save("fluorescent_diffuser_" + v, [diffuser_frame(k) for k in KINDS], meta)

# Lamp holders (socket) + ballast cover strip: plastic white/grey
sock = paint(quant(clumps(73), [0.5]), ["#a8a89e", "#b9b9ae"])
for i in range(16):
    px(sock, i, 0, "#cacabf")
save("fluorescent_socket", [sock])

# --------------------------------------------------------------------------------------------
# Level 2 concrete: dim grey, a little warm, damp blotches, form-tie pits.
CON = ["#4d4b45", "#58564f", "#615e57", "#69675f", "#716f66", "#7b796f"]


def concrete_img(seed, ties=False, streak=None):
    f = clumps(seed, passes=2) * 0.85 + clumps(seed + 50, passes=0) * 0.15
    idx = quant(f, [0.12, 0.45, 0.85]) + 2   # 2..5
    r = np.random.default_rng(seed + 5)
    for _ in range(5):
        x, y = r.integers(0, 16, 2)
        idx[y, x] = 1
    if ties:
        for (x, y) in ((3, 4), (12, 4), (3, 12), (12, 12)):
            idx[y, x] = 0
            idx[y, x + 1] = 1
            idx[y - 1, x] = 4
    if streak is not None:
        x0, s = streak
        g = clumps(s, passes=1)
        for y in range(16):
            for x in range(x0, x0 + 3):
                if g[y, x] > 0.35:
                    idx[y, x] = max(0, idx[y, x] - 1)
    return paint(np.clip(idx, 0, 5), CON)


save("level2_concrete", [concrete_img(81)])
save("level2_concrete_ties", [concrete_img(82, ties=True)])
save("level2_concrete_streak", [concrete_img(83, streak=(6, 44))])

# --------------------------------------------------------------------------------------------
# Pipes: rusty, grimy steel. Lengthwise along v; cols 5..10 hold one 6 px face (light/dark bevel).
IRON = ["#2f2a26", "#3d3631", "#4a423b", "#574d44", "#655a4f", "#73685b"]
RUST = ["#4f3324", "#62402b", "#764d31", "#8a5a38"]


def pipe_img(seed):
    f = clumps(seed, passes=1)
    idx = quant(f, [0.15, 0.45, 0.8]) + 2           # 2..5
    img = paint(idx, IRON)
    g = clumps(seed + 1, passes=2)
    rust = quant(g, [0.8, 0.92])                    # 0..2, high = rustier
    rimg = paint(np.clip(rust, 0, 3), RUST)
    m = rust >= 1
    img[m] = rimg[m]
    # 1 px bevel on the 6 px face strip the pipe arms use (cols 5..10)
    for y in range(16):
        if not m[y, 5]:
            px(img, 5, y, IRON[5])
        px(img, 10, y, IRON[1])
    return img


save("pipe", [pipe_img(91)])

# Fitting (elbow/tee/cross body): darker cast iron, 8x8 face at 4..12 with bevel; rust at edges.
fit = paint(quant(clumps(92), [0.3, 0.75]) + 1, IRON)
g = clumps(93, passes=2)
fr = paint(np.clip(quant(g, [0.7, 0.88]) , 0, 3), RUST)
fm = quant(g, [0.7]) >= 1
fit[fm] = fr[fm]
for i in range(4, 12):
    px(fit, i, 4, IRON[5])
    px(fit, 4, i, IRON[5])
    px(fit, i, 11, IRON[0])
    px(fit, 11, i, IRON[0])
for x in range(16):
    px(fit, x, 0, IRON[4] if not fm[0, x] else RUST[2])
    px(fit, x, 1, IRON[2] if not fm[1, x] else RUST[1])
save("pipe_fitting", [fit])


def wet_frames(base, path, seed):
    frames = []
    wetmask = clumps(seed, passes=2) > 0.4
    darker = base.copy()
    darker[..., :3] = (darker[..., :3].astype(int) * 0.74).astype(np.uint8)
    darker[wetmask, :3] = (darker[wetmask, :3].astype(int) * 0.88).astype(np.uint8)
    for k, pts in enumerate(path):
        img = darker.copy()
        for (gx, gy, c) in pts:
            px(img, gx, gy, c)
        frames.append(img)
    return frames


BEAD = ["#7f9894", "#a9c0bc", "#d3e2de"]
fit_path = [
    [(7, 4, BEAD[0]), (5, 0, BEAD[1])],
    [(7, 6, BEAD[1]), (6, 1, BEAD[0])],
    [(8, 8, BEAD[1]), (11, 0, BEAD[2])],
    [(8, 10, BEAD[2]), (12, 1, BEAD[0])],
    [(8, 11, BEAD[2]), (9, 11, BEAD[0])],
    [(9, 6, BEAD[0]), (3, 1, BEAD[1])],
]
save("pipe_fitting_wet", wet_frames(fit, fit_path, 96), {"animation": {"frames": [
    {"index": 0, "time": 14}, {"index": 1, "time": 9}, {"index": 2, "time": 7}, {"index": 3, "time": 6},
    {"index": 4, "time": 18}, {"index": 5, "time": 11}]}})

# Flange sheet: face ring 10x10 at 3..13 (bolts at 4/11), rim strips rows 0-1 (2 px) and row 14 (1 px).
def flange_img(seed, wet=False):
    img = paint(quant(clumps(seed), [0.35, 0.8]) + 2, IRON)
    g = clumps(seed + 2, passes=2)
    rr = paint(np.clip(quant(g, [0.55, 0.8, 0.93]), 0, 3), RUST)
    m = quant(g, [0.55]) >= 1
    img[m] = rr[m]
    for i in range(3, 13):
        px(img, i, 3, IRON[5]); px(img, 3, i, IRON[5])
        px(img, i, 12, IRON[1]); px(img, 12, i, IRON[1])
    for (x, y) in ((4, 4), (11, 4), (4, 11), (11, 11)):
        px(img, x, y, IRON[0])
    # rim strip rows 0..1: two plates bolted together, seam between them
    for x in range(16):
        px(img, x, 0, IRON[4] if not m[0, x] else RUST[2])
        px(img, x, 1, IRON[2] if not m[1, x] else RUST[1])
        px(img, x, 14, IRON[3] if not m[14, x] else RUST[2])
    # bolt sheet (8 px square region at 14..15 x 14..15 is plenty): bolt head colours
    px(img, 14, 14, "#6f6a62"); px(img, 15, 14, "#57524b"); px(img, 14, 15, "#4a453f"); px(img, 15, 15, "#3a3530")
    return img


save("pipe_flange", [flange_img(94)])

# Wall plate (escutcheon where a pipe enters masonry): 12x12 at 2..14, bevelled, four anchor bolts.
plate = paint(quant(clumps(97, passes=2), [0.4, 0.85]) + 2, IRON)
gp = clumps(98, passes=2)
pr = paint(np.clip(quant(gp, [0.75, 0.9]), 0, 3), RUST)
pm = quant(gp, [0.75]) >= 1
plate[pm] = pr[pm]
for i in range(2, 14):
    px(plate, i, 2, IRON[5]); px(plate, 2, i, IRON[5])
    px(plate, i, 13, IRON[1]); px(plate, 13, i, IRON[1])
for (x, y) in ((3, 3), (12, 3), (3, 12), (12, 12)):
    px(plate, x, y, IRON[0])
for x in range(16):
    px(plate, x, 14, IRON[3] if not pm[14, x] else RUST[2])
px(plate, 14, 14, "#6f6a62"); px(plate, 15, 14, "#57524b"); px(plate, 14, 15, "#4a453f"); px(plate, 15, 15, "#3a3530")
save("pipe_plate", [plate])


# Wet flange (leaking joint): darker soaked rust, a bead of water running round the rim, glints.
def wet_flange_frames():
    base = flange_img(94)
    frames = []
    wetmask = clumps(95, passes=2) > 0.45
    darker = base.copy()
    darker[..., :3] = (darker[..., :3].astype(int) * 0.72).astype(np.uint8)
    darker[wetmask, :3] = (darker[wetmask, :3].astype(int) * 0.9).astype(np.uint8)
    path = [(7, 12), (8, 12), (8, 13), (9, 12), (7, 13), (8, 12)]
    for k in range(6):
        img = darker.copy()
        gx, gy = path[k]
        px(img, gx, gy, "#9fb4b0")
        if k % 2 == 0:
            px(img, (gx + 5) % 16, 0, "#8ea39f")
            px(img, (gx + 2) % 16, 14, "#8ea39f")
        frames.append(img)
    return frames


save("pipe_flange_wet", wet_flange_frames(), {"animation": {"frames": [
    {"index": 0, "time": 12}, {"index": 1, "time": 8}, {"index": 2, "time": 15}, {"index": 3, "time": 7},
    {"index": 4, "time": 10}, {"index": 5, "time": 14}]}})

# Drip: cols 7-8 of a 16x16 sheet, rows 0-5 used by the drip plane (2 px wide, 6 px tall).
DROP = ["#6f8f99", "#9cb8bf", "#d4e4e6"]


def drip_frames():
    seq = [
        [],
        [(0, 0)],
        [(0, 0), (0, 1)],
        [(0, 0), (0, 1), (0, 2)],
        [(0, 0), (0, 2), (0, 3)],
        [(0, 4), (0, 5)],
        [],
    ]
    frames = []
    for pts in seq:
        img = np.zeros((16, 16, 4), np.uint8)
        for (dx, y) in pts:
            px(img, 7, y, DROP[1])
            px(img, 8, y, DROP[0])
        if pts:
            y = max(p[1] for p in pts)
            px(img, 7, y, DROP[2])
        frames.append(img)
    return frames


save("pipe_drip", drip_frames(), {"animation": {"frames": [
    {"index": 0, "time": 40}, {"index": 1, "time": 18}, {"index": 2, "time": 14}, {"index": 3, "time": 10},
    {"index": 4, "time": 3}, {"index": 5, "time": 2}, {"index": 6, "time": 25}]}})

# Valve: red handwheel paint (worn), iron body/bonnet, brass stem.
valve = paint(quant(clumps(101), [0.35, 0.8]) + 2, IRON)
RED = ["#5a1d17", "#74261c", "#8e3123", "#a33d2a"]
rd = paint(quant(clumps(102), [0.3, 0.7, 0.92]), RED)
valve[0:4, :] = rd[0:4, :]          # rows 0-3: wheel rim/spokes paint
for (x, y) in ((2, 1), (9, 2), (13, 0), (5, 3)):
    px(valve, x, y, RUST[1])         # chipped paint
BRASS = ["#6b5524", "#8a6f30", "#a88a3e"]
for y in range(4, 8):
    for x in range(0, 4):
        px(valve, x, y, BRASS[(x + y) % 3 if (x + y) % 5 else 0])
for i in range(4, 12):   # body face bevel (8x8 at 4..12 rows 8..15 region uses rows 8-15)
    pass
save("pipe_valve", [valve])

# Gauge: 8x8 dial at 4..12 (octagon), white face, black rim, tick marks, red zone, brass case strip rows 0-1.
gauge = paint(quant(clumps(111), [0.4, 0.8]) + 2, IRON)
FACE = ["#c8c5b4", "#dad7c6"]
for y in range(4, 12):
    for x in range(4, 12):
        corner = (x in (4, 11)) and (y in (4, 11))
        if corner:
            continue
        edge = x in (4, 11) or y in (4, 11) or ((x in (5, 10)) and (y in (5, 10)))
        px(gauge, x, y, "#26231f" if edge else FACE[(x * 3 + y) % 7 == 0])
for (x, y) in ((6, 9), (5, 7), (6, 5), (8, 5), (10, 6)):
    px(gauge, x, y, "#4b4740")       # tick marks
px(gauge, 9, 5, "#a33d2a"); px(gauge, 10, 5, "#a33d2a"); px(gauge, 10, 6, "#8e3123")  # red zone
px(gauge, 8, 8, "#26231f")           # needle hub
for x in range(16):
    px(gauge, x, 0, BRASS[2] if x % 3 else BRASS[1])
    px(gauge, x, 1, BRASS[1] if x % 4 else BRASS[0])
for y in range(2, 16):               # brass case rim, cols 0-1
    px(gauge, 0, y, BRASS[2] if y % 3 else BRASS[1])
    px(gauge, 1, y, BRASS[1] if y % 4 else BRASS[0])
for x in range(14, 16):              # needle colour cells
    for y in range(13, 16):
        px(gauge, x, y, "#8e2a1e" if x == 14 else "#6e1f16")
save("pipe_gauge", [gauge])
print("ok")
