#!/usr/bin/env python3
"""Round 2 assets: animated carpets, 3D fluorescent troffer, Level 2 pipes/valve/gauge, concrete.

Usage: gen_round2.py ASSETS_DIR   (…/assets/backrooms)
Writes textures (+ .mcmeta), block models, blockstates, item definitions and lang entries.
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image

A = sys.argv[1]
TEX = f"{A}/textures/block"
MOD = f"{A}/models/block"
BS = f"{A}/blockstates"
ITEMS = f"{A}/items"
for d in (TEX, MOD, f"{MOD}/pipe", BS, ITEMS):
    os.makedirs(d, exist_ok=True)


# ----------------------------------------------------------------------------------------------------- helpers
def periodic_noise(n, octaves, seed, amp_falloff=0.5):
    r = np.random.default_rng(seed)
    total = np.zeros((n, n)); amp = 1.0; norm = 0.0
    for cells in octaves:
        g = r.random((cells, cells))
        ys = np.arange(n) * cells / n
        y0 = np.floor(ys).astype(int); fy = ys - y0
        fy = fy * fy * (3 - 2 * fy)
        y1 = (y0 + 1) % cells
        a = g[y0][:, y0] * (1 - fy)[None, :] + g[y0][:, y1] * fy[None, :]
        b = g[y1][:, y0] * (1 - fy)[None, :] + g[y1][:, y1] * fy[None, :]
        total += amp * (a * (1 - fy)[:, None] + b * fy[:, None])
        norm += amp; amp *= amp_falloff
    return total / norm


def save(arr, name, alpha=None):
    arr = np.clip(arr, 0, 255).astype(np.uint8)
    if alpha is not None:
        arr = np.dstack([arr, np.clip(alpha, 0, 255).astype(np.uint8)])
        Image.fromarray(arr, "RGBA").save(f"{TEX}/{name}.png")
    else:
        Image.fromarray(arr, "RGB").save(f"{TEX}/{name}.png")


def save_anim(frames, name, meta, alphas=None):
    img = np.concatenate(frames, axis=0)
    al = np.concatenate(alphas, axis=0) if alphas is not None else None
    save(img, name, al)
    with open(f"{TEX}/{name}.png.mcmeta", "w") as f:
        json.dump({"animation": meta}, f, indent=1)


def jdump(obj, path):
    with open(path, "w") as f:
        json.dump(obj, f, indent=1)


# ----------------------------------------------------------------------------------------------------- carpets
F = 16  # glisten frames


def blob(N, cx, cy, rx, ry, seed, wob=0.45):
    yy, xx = np.mgrid[0:N, 0:N].astype(float)
    n = periodic_noise(N, [4, 8], seed, 0.6)
    d = np.sqrt(((xx - cx) / rx) ** 2 + ((yy - cy) / ry) ** 2)
    return 1 - d + (n - 0.5) * wob


def glisten_frames(base, puddle, wet_halo, seed, sparkles, film=(226, 214, 168), film_amt=0.38, darken=0.74):
    """base: carpet RGB; puddle: 0..1 coverage of standing water; wet_halo: 0..1 damp darkening."""
    N = base.shape[0]
    r = np.random.default_rng(seed)
    yy, xx = np.mgrid[0:N, 0:N].astype(float)
    img = base * (1 - 0.30 * wet_halo[..., None])
    p = puddle[..., None]
    water = img * darken
    refl = periodic_noise(N, [2, 4], seed + 3, 0.6)
    water = water * (1 - film_amt) + np.array(film, float) * film_amt * (0.75 + 0.5 * refl[..., None])
    still = img * (1 - p) + water * p
    # meniscus: bright 1px rim on the far (top) edge of each puddle
    edge = (puddle > 0.5) & (np.roll(puddle, 1, axis=0) <= 0.5)
    still[edge] = still[edge] * 0.75 + np.array([215, 205, 170]) * 0.25
    pts = []
    ys, xs = np.nonzero(puddle > 0.6)
    for _ in range(sparkles):
        if len(xs) == 0:
            break
        k = r.integers(len(xs))
        pts.append((ys[k], xs[k], r.random(), 0.6 + 0.4 * r.random()))
    frames = []
    for f in range(F):
        t = f / F
        im = still.copy()
        # slow sweeping highlight band (light from the ceiling panel sliding across the film)
        b = ((xx + 0.6 * yy) / N - t) % 1.0
        band = np.exp(-((b - 0.5) / 0.07) ** 2) * 0.22
        ripple = np.sin(np.sqrt((xx - N / 2) ** 2 + (yy - N / 2) ** 2) * 0.9 - t * 2 * math.pi) * 0.012
        gain = (band + ripple)[..., None] * p
        im = im * (1 - gain) + np.array([255, 248, 222]) * gain
        for (y, x, ph, s) in pts:
            v = max(0.0, math.cos(2 * math.pi * (t + ph))) ** 8 * s
            if v <= 0.02:
                continue
            im[y, x] = im[y, x] * (1 - v) + np.array([255, 252, 236]) * v
            for dy, dx in ((0, 1), (0, -1), (1, 0), (-1, 0)):
                yy2, xx2 = (y + dy) % N, (x + dx) % N
                w = v * 0.35 * puddle[yy2, xx2]
                im[yy2, xx2] = im[yy2, xx2] * (1 - w) + np.array([250, 244, 220]) * w
        frames.append(im)
    return frames


carpet = np.asarray(Image.open(f"{TEX}/moist_carpet.png").convert("RGB")).astype(float)
N = carpet.shape[0]

for name, blobs, seed in (
    ("moist_carpet_puddle_a", [(30, 33, 17, 11, 51)], 101),
    ("moist_carpet_puddle_b", [(20, 22, 9, 7, 52), (44, 41, 11, 8, 53), (47, 15, 5, 4, 54)], 202),
):
    f = np.full((N, N), -9.0)
    for (cx, cy, rx, ry, s) in blobs:
        f = np.maximum(f, blob(N, cx, cy, rx, ry, s))
    puddle = np.clip(f / 0.08, 0, 1)
    halo = np.clip((f + 0.55) / 0.55, 0, 1) ** 1.5
    frames = glisten_frames(carpet, puddle, halo, seed, sparkles=22)
    save_anim(frames, name, {"frametime": 3, "interpolate": True})

# soaked "wet floor": whole block saturated, glossy, a few standing spots
wet_base = carpet * np.array([0.76, 0.7, 0.6])
gloss = periodic_noise(N, [2, 4, 8], 61, 0.6)
wet_base = wet_base * (0.9 + 0.2 * gloss[..., None])
f = np.full((N, N), -9.0)
for (cx, cy, rx, ry, s) in [(14, 16, 6, 4, 71), (40, 12, 4, 3, 72), (50, 44, 7, 5, 73), (22, 48, 5, 4, 74), (34, 30, 3, 3, 75)]:
    f = np.maximum(f, blob(N, cx, cy, rx, ry, s, 0.6))
spots = np.clip(f / 0.08, 0, 1)
film = np.clip(0.30 + 0.5 * (gloss - 0.5), 0.1, 0.5)  # thin water film everywhere
cover = np.maximum(spots, film)
frames = glisten_frames(wet_base, cover, np.zeros((N, N)), 303, sparkles=70, film=(150, 146, 128), film_amt=0.22, darken=0.85)
save_anim(frames, "wet_carpet", {"frametime": 3, "interpolate": True})

# ----------------------------------------------------------------------------------------------------- concrete
rng = np.random.default_rng(9)


def concrete(base, seed, ties=True, wet=False):
    img = np.tile(np.array(base, float), (N, N, 1))
    mott = periodic_noise(N, [2, 4, 8, 16], seed, 0.6)
    img += ((mott - 0.5) * (34 if ties else 20))[..., None]
    speck = rng.random((N, N))
    img[speck > 0.93] *= 0.82
    img[speck < 0.05] *= 1.12
    img += ((rng.random((N, N)) - 0.5) * 10)[..., None]
    yy, xx = np.mgrid[0:N, 0:N].astype(float)
    if ties:
        # formwork seam along the top edge and a vertical one; slightly proud lip below it
        img[0] *= 0.86; img[1] *= 1.04
        # vertical water/grime streaks running down from the seam (tileable: periodic along y)
        cols = rng.choice(N, 5, replace=False)
        for c in cols:
            w = 1 + rng.integers(0, 3)
            strength = 0.05 + 0.10 * rng.random()
            prof = periodic_noise(N, [4, 8], int(c) + 5, 0.6)[:, 0]
            for x in range(c, c + w):
                img[:, x % N] *= (1 - strength * (0.5 + prof))[:, None]
        # form-tie holes with rust bleed below
        for (tx, ty) in ((16, 20),):
            d = np.sqrt((xx - tx) ** 2 + (yy - ty) ** 2)
            img[d < 2.2] = img[d < 2.2] * 0.35 + np.array([40, 36, 32]) * 0.65
            ring = (d >= 2.2) & (d < 3.0)
            img[ring] *= 0.8
            run = (np.abs(xx - tx - (yy - ty) * 0.05) < 1.2) & (yy > ty + 2) & (yy < ty + 13)
            fade = np.clip(1 - (yy - ty - 2) / 11, 0, 1)
            amt = (run * fade * 0.45)[..., None]
            img = img * (1 - amt) + np.array([120, 72, 40]) * amt
    if wet:
        damp = periodic_noise(N, [2, 3, 6], seed + 7, 0.6)
        dm = np.clip((damp - 0.45) * 2.5, 0, 1)[..., None]
        img = img * (1 - 0.35 * dm)
        # oil stain + hairline crack
        d = np.sqrt((xx - 40) ** 2 + ((yy - 22) * 1.3) ** 2)
        oil = np.clip(1 - d / 10, 0, 1)[..., None] ** 0.7 * 0.35
        img = img * (1 - oil) + np.array([38, 36, 34]) * oil
    return img


save(concrete([122, 119, 112], 81), "level2_concrete")
save(concrete([104, 101, 95], 82, ties=False, wet=True), "level2_concrete_floor")

# ----------------------------------------------------------------------------------------------------- pipe metal
S = 32


def rusty(base, seed, rust_amt=0.5, streak=True):
    r = np.random.default_rng(seed)
    img = np.tile(np.array(base, float), (S, S, 1))
    if streak:  # streaks along u (rows vary)
        rows = periodic_noise(S, [4, 8, 16], seed, 0.7)[:, 0]
        img *= (0.86 + 0.28 * rows)[:, None, None]
    img += ((r.random((S, S)) - 0.5) * 14)[..., None]
    rn = periodic_noise(S, [2, 4, 8, 16], seed + 1, 0.6)
    rust = np.clip((rn - (0.62 - 0.25 * rust_amt)) * 5, 0, 1)[..., None]
    rcol = np.array([128, 70, 36], float) * (0.8 + 0.4 * r.random((S, S, 1)))
    img = img * (1 - rust) + rcol * rust
    gn = periodic_noise(S, [4, 8], seed + 2, 0.6)
    grime = np.clip((gn - 0.55) * 3, 0, 1)[..., None] * 0.45
    img = img * (1 - grime) + np.array([40, 36, 30]) * grime
    pits = r.random((S, S)) > 0.965
    img[pits] *= 0.6
    return img


pipe = rusty([94, 90, 80], 400)
save(pipe, "pipe_h")
save(np.transpose(pipe, (1, 0, 2)), "pipe_v")
save(rusty([78, 74, 68], 410, 0.3, streak=False), "pipe_fitting")
save(rusty([100, 92, 80], 420, 0.8, streak=False), "pipe_flange")
save(rusty([152, 150, 142], 430, 0.3, streak=False), "pipe_bolt")
save(rusty([138, 140, 136], 440, 0.2, streak=False), "pipe_bracket")
# valve handwheel: chipped red paint
wheel = rusty([70, 62, 56], 450, 0.6, streak=False)
paint = periodic_noise(S, [4, 8, 16], 451, 0.6)
pm = (paint > 0.33)[..., None]
red = np.array([168, 30, 24], float) * (0.85 + 0.3 * np.random.default_rng(452).random((S, S, 1)))
save(np.where(pm, red, wheel), "valve_wheel")
save(rusty([150, 118, 62], 460, 0.35, streak=False), "valve_body")
save(rusty([166, 134, 70], 470, 0.15, streak=False), "gauge_brass")
save(np.tile(np.array([24, 20, 18], float), (4, 4, 1)) + np.array([150, 0, 0]) * 0, "gauge_needle_black")
save(np.tile(np.array([190, 24, 20], float), (4, 4, 1)), "gauge_needle")

# gauge dial dialimg 32x32: brass bezel, cream dialimg, 270 degree scale with ticks, red zone
G = 32
yy, xx = np.mgrid[0:G, 0:G].astype(float) + 0.5
c = G / 2
d = np.sqrt((xx - c) ** 2 + (yy - c) ** 2)
ang = np.degrees(np.arctan2(-(yy - c), xx - c))  # 0 = right, 90 = up
dialimg = np.tile(np.array([226, 220, 198], float), (G, G, 1))
dialimg += ((np.random.default_rng(5).random((G, G)) - 0.5) * 8)[..., None]
dialimg *= (1 - 0.12 * (d / c))[..., None]  # slight yellowed vignette
brass = np.asarray(Image.open(f"{TEX}/gauge_brass.png").convert("RGB")).astype(float)
dialimg[d > 13.2] = brass[d > 13.2]
dialimg[(d > 12.4) & (d <= 13.2)] *= 0.55
# scale sweeps from 225 deg (lower left) clockwise to -45 deg (lower right)
sweep = (225 - ang) % 360  # 0 at start, 270 at end
on_scale = sweep <= 270
for k in range(0, 28):
    s = k * 10
    a = math.radians(225 - s)
    major = k % 5 == 0
    r0 = 8.2 if major else 9.6
    for t in np.linspace(r0, 11.4, 12):
        px, py = int(c + t * math.cos(a)), int(c - t * math.sin(a))
        dialimg[py, px] = [40, 36, 32]
red_zone = on_scale & (sweep >= 210) & (d > 10.2) & (d < 11.8)
dialimg[red_zone] = [180, 34, 28]
dialimg[(d < 1.8)] = [50, 44, 40]
save(dialimg, "gauge_face")

# leak drip: 16x16 cutout frames, a bead swells under the joint, stretches and falls
D = 16
drip_frames, drip_alpha = [], []
water = np.array([150, 176, 192], float)
for k in range(12):
    im = np.zeros((D, D, 3)); al = np.zeros((D, D))
    def dot(x, y, r, col=water):
        for yy_ in range(D):
            for xx_ in range(D):
                if (xx_ + 0.5 - x) ** 2 + ((yy_ + 0.5 - y) * 0.8) ** 2 <= r * r:
                    im[yy_, xx_] = col; al[yy_, xx_] = 255
    if k <= 5:
        r = 0.9 + k * 0.42
        dot(8, r * 0.9, r)
    elif k == 6:
        dot(8, 2.4, 2.4); dot(8, 5.4, 1.9)
    elif k in (7, 8, 9):
        y = {7: 6.0, 8: 10.0, 9: 14.0}[k]
        dot(8, y, 1.8); dot(8, 0.7, 0.9)
    else:
        dot(8, 0.7, 0.9)
    # specular glint on the bead
    ys, xs = np.nonzero(al)
    if len(xs):
        im[ys.min(), xs.min()] = [235, 244, 250]
    drip_frames.append(im); drip_alpha.append(al)
drip_times = [8, 8, 8, 8, 8, 8, 3, 1, 1, 1, 30, 18]
save_anim(drip_frames, "pipe_drip",
          {"frametime": 1, "frames": [{"index": i, "time": t} for i, t in enumerate(drip_times)]}, drip_alpha)

# ----------------------------------------------------------------------------------------------------- troffer
T = 16
trim = np.tile(np.array([236, 234, 226], float), (T, T, 1)) + ((np.random.default_rng(6).random((T, T)) - 0.5) * 6)[..., None]
trim[0] *= 0.92; trim[-1] *= 0.92
save(trim, "fixture_trim")
ref = np.tile(np.array([246, 246, 240], float), (T, T, 1))
ref *= (0.93 + 0.07 * np.sin(np.linspace(0, math.pi, T)))[None, :, None]
save(ref, "fixture_reflector")
save(np.tile(np.array([196, 196, 190], float), (T, T, 1)) + ((np.random.default_rng(8).random((T, T)) - 0.5) * 8)[..., None], "fixture_socket")

# flicker frames: 0 on, 1 dim, 2 off, 3 striking (banded)
FLICKER = [(0, 57), (2, 2), (0, 3), (2, 1), (1, 4), (0, 38), (3, 2), (0, 9), (2, 3), (1, 2), (2, 1), (0, 71),
           (1, 6), (0, 14), (2, 2), (0, 4), (2, 5), (3, 1), (0, 22), (1, 3), (0, 46), (2, 1), (0, 2), (2, 1), (0, 31)]
flick_meta = {"frametime": 1, "frames": [{"index": i, "time": t} for i, t in FLICKER]}
tube_frames = []
for state in range(4):
    yyv = np.arange(T)[:, None]
    if state == 0:
        im = np.tile(np.array([255, 255, 250], float), (T, T, 1))
    elif state == 1:
        im = np.tile(np.array([212, 216, 210], float), (T, T, 1))
    elif state == 2:
        im = np.tile(np.array([128, 130, 128], float), (T, T, 1))
    else:
        band = (np.sin(yyv * 1.3) > 0).astype(float)
        im = np.tile(np.array([150, 150, 148], float), (T, T, 1)) + band[..., None] * np.array([95, 92, 90])
    tube_frames.append(im)
save_anim(tube_frames, "fixture_tube", flick_meta)

P = 64
dif_frames, dif_alpha = [], []
yy, xx = np.mgrid[0:P, 0:P]
cx, cy = xx % 3, yy % 3
prism = np.zeros((P, P))
prism[(cx == 0) | (cy == 0)] = 0.16          # lit facet edges
prism[(cx == 2) | (cy == 2)] = -0.12         # shaded facet edges
prism[(cx == 1) & (cy == 1)] = 0.24          # pyramid apex glint
for state in range(4):
    lvl = {0: 250, 1: 214, 2: 150, 3: 190}[state]
    im = np.tile(np.array([lvl, lvl, lvl - 4], float), (P, P, 1))
    im *= (1 + prism)[..., None]
    if state == 3:
        im *= (0.85 + 0.15 * (np.sin(yy * 0.8) > 0))[..., None]
    dif_frames.append(im)
    dif_alpha.append(np.full((P, P), 150.0))
save_anim(dif_frames, "fixture_diffuser", flick_meta, dif_alpha)


# ----------------------------------------------------------------------------------------------------- models
def face(tex, uv=None, cull=None, rot=None):
    f = {"texture": tex}
    if uv is not None: f["uv"] = [round(v, 4) for v in uv]
    if cull: f["cullface"] = cull
    if rot: f["rotation"] = rot
    return f


def el(frm, to, faces, rot=None, light=None, shade=None):
    e = {"from": [round(v, 4) for v in frm], "to": [round(v, 4) for v in to], "faces": faces}
    if rot: e["rotation"] = rot
    if light is not None: e["light_emission"] = light
    if shade: e["shade_direction_override"] = shade
    return e


def all_faces(tex, skip=(), cull=None):
    return {d: face(tex, cull=(cull or {}).get(d)) for d in ("north", "south", "east", "west", "up", "down") if d not in skip}


AX = {"x": 0, "y": 1, "z": 2}
DIR = {"north": ("z", -1), "south": ("z", 1), "west": ("x", -1), "east": ("x", 1), "down": ("y", -1), "up": ("y", 1)}
OPP = {"north": "south", "south": "north", "east": "west", "west": "east", "up": "down", "down": "up"}
END_FACES = {"x": ("east", "west"), "y": ("up", "down"), "z": ("north", "south")}


def pipe_tex_for(axis, facedir):
    """Pick the texture whose streaks follow the pipe in this face's automatic UV frame."""
    if axis == "x":
        return "#pipe_h"
    if axis == "y":
        return "#pipe_v"
    return "#pipe_v" if facedir in ("up", "down") else "#pipe_h"


def box(axis, lo, hi, p1, p2):
    """Box with [lo,hi] along axis and (p1, p2) ranges on the two other axes in x,y,z order."""
    others = [a for a in "xyz" if a != axis]
    rng_ = {axis: (lo, hi), others[0]: p1, others[1]: p2}
    return [rng_["x"][0], rng_["y"][0], rng_["z"][0]], [rng_["x"][1], rng_["y"][1], rng_["z"][1]]


def tube(axis, lo, hi, r_out=3.5, r_in=2.5, ends=False, tex=None):
    out = []
    for p1, p2 in (((8 - r_out, 8 + r_out), (8 - r_in, 8 + r_in)), ((8 - r_in, 8 + r_in), (8 - r_out, 8 + r_out))):
        frm, to = box(axis, lo, hi, p1, p2)
        faces = {}
        for d in ("north", "south", "east", "west", "up", "down"):
            if d in END_FACES[axis] and not ends:
                continue
            faces[d] = face(tex or pipe_tex_for(axis, d))
        out.append(el(frm, to, faces))
    return out


def rot_about(axis, angle, origin):
    return {"origin": [round(v, 4) for v in origin], "axis": axis, "angle": round(angle, 4)}


def flange(axis, lo, hi, bolt_side):
    """Octagonal flange [lo,hi] along axis with 4 diamond-set bolt heads on the bolt_side (+1/-1) face."""
    out = []
    for p1, p2 in (((3, 13), (4, 12)), ((4, 12), (3, 13))):
        frm, to = box(axis, lo, hi, p1, p2)
        out.append(el(frm, to, all_faces("#flange")))
    r = 4.3 / math.sqrt(2) * math.sqrt(2)
    for k in range(4):
        a = math.radians(45 + 90 * k)
        c1, c2 = 8 + r * math.cos(a), 8 + r * math.sin(a)
        b_lo, b_hi = (hi, hi + 0.7) if bolt_side > 0 else (lo - 0.7, lo)
        frm, to = box(axis, b_lo, b_hi, (c1 - 0.6, c1 + 0.6), (c2 - 0.6, c2 + 0.6))
        origin = [(frm[i] + to[i]) / 2 for i in range(3)]
        out.append(el(frm, to, all_faces("#bolt"), rot=rot_about(axis, 45, origin)))
    return out


PIPE_TEX = {"pipe_h": "backrooms:block/pipe_h", "pipe_v": "backrooms:block/pipe_v", "flange": "backrooms:block/pipe_flange",
            "bolt": "backrooms:block/pipe_bolt", "fitting": "backrooms:block/pipe_fitting", "bracket": "backrooms:block/pipe_bracket",
            "particle": "backrooms:block/pipe_h"}


def model(elements, textures, ao=True):
    return {"parent": "minecraft:block/block", "ambientocclusion": ao, "textures": textures, "elements": elements}


for dname, (axis, sign) in DIR.items():
    lo, hi = (0, 8) if sign < 0 else (8, 16)
    jdump(model(tube(axis, lo, hi), PIPE_TEX), f"{MOD}/pipe/arm_{dname}.json")
    # flanged arm: pipe from the fitting body to the block face, flange at the face, bolts facing inward
    plo, phi = (0, 4) if sign < 0 else (12, 16)
    flo, fhi = (0, 1.5) if sign < 0 else (14.5, 16)
    els = tube(axis, plo, phi) + flange(axis, flo, fhi, -sign)
    # boundary face of the flange: cull against full walls
    for e in els[2:4]:
        e["faces"][dname]["cullface"] = dname
    jdump(model(els, PIPE_TEX), f"{MOD}/pipe/flange_{dname}.json")

# fitting body (elbows, tees, crosses, dead-end caps): chamfered cube
core = [el([4, 4.5, 4.5], [12, 11.5, 11.5], all_faces("#fitting")),
        el([4.5, 4, 4.5], [11.5, 12, 11.5], all_faces("#fitting")),
        el([4.5, 4.5, 4], [11.5, 11.5, 12], all_faces("#fitting"))]
jdump(model(core, PIPE_TEX), f"{MOD}/pipe/core.json")

# clamp: a strap around the run and a rod + base plate to the surface it hangs from
for m, (maxis, msign) in DIR.items():
    for run in "xyz":
        if run == maxis:
            continue
        third = [a for a in "xyz" if a not in (run, maxis)][0]
        els = []
        # strap: 1.5 wide along the run, square collar around the pipe
        rng_ = {run: (7.25, 8.75), maxis: (4, 12), third: (4, 12)}
        els.append(el([rng_["x"][0], rng_["y"][0], rng_["z"][0]], [rng_["x"][1], rng_["y"][1], rng_["z"][1]], all_faces("#bracket")))
        rlo, rhi = (12, 16) if msign > 0 else (0, 4)
        rng_ = {run: (7.4, 8.6), maxis: (rlo, rhi), third: (7.4, 8.6)}
        els.append(el([rng_["x"][0], rng_["y"][0], rng_["z"][0]], [rng_["x"][1], rng_["y"][1], rng_["z"][1]], all_faces("#bracket")))
        plo, phi = (15.25, 16) if msign > 0 else (0, 0.75)
        rng_ = {run: (5, 11), maxis: (plo, phi), third: (5, 11)}
        e = el([rng_["x"][0], rng_["y"][0], rng_["z"][0]], [rng_["x"][1], rng_["y"][1], rng_["z"][1]], all_faces("#bracket"))
        e["faces"][m]["cullface"] = m
        els.append(e)
        jdump(model(els, PIPE_TEX), f"{MOD}/pipe/mount_{m}_{run}.json")

# leak: two crossed planes under the pipe carrying the animated drip
drip = []
for ang in (45, -45):
    drip.append(el([6.5, 0, 8], [9.5, 4.2, 8], {"north": face("#drip", [0, 0, 16, 16]), "south": face("#drip", [0, 0, 16, 16])},
                   rot=rot_about("y", ang, [8, 0, 8])))
jdump(model(drip, {"drip": "backrooms:block/pipe_drip", "particle": "backrooms:block/pipe_drip"}, ao=False), f"{MOD}/pipe/drip.json")

# item: a short straight run with a flange
jdump(model(tube("x", 0, 16, ends=True) + flange("x", 14.5, 16, -1), PIPE_TEX), f"{MOD}/pipe/item.json")

# pipe blockstate
mp = []
for dname in DIR:
    mp.append({"when": {dname: "pipe"}, "apply": {"model": f"backrooms:block/pipe/arm_{dname}"}})
    mp.append({"when": {dname: "flange"}, "apply": {"model": f"backrooms:block/pipe/flange_{dname}"}})
mp.append({"when": {"OR": [{d: "flange"} for d in DIR]}, "apply": {"model": "backrooms:block/pipe/core"}})
mp.append({"when": {d: "none" for d in DIR}, "apply": {"model": "backrooms:block/pipe/core"}})
first_side = {"x": "east", "y": "up", "z": "south"}
for m, (maxis, _) in DIR.items():
    for run in "xyz":
        if run != maxis:
            mp.append({"when": {"mount": m, first_side[run]: "pipe"}, "apply": {"model": f"backrooms:block/pipe/mount_{m}_{run}"}})
mp.append({"when": {"leaking": "true"}, "apply": {"model": "backrooms:block/pipe/drip"}})
jdump({"multipart": mp}, f"{BS}/pipe.json")


# ---- valve (base: facing south = wheel toward +z, pipe along x)
def inline_ends():
    return tube("x", 0, 16) + flange("x", 0, 1.5, 1) + flange("x", 14.5, 16, -1)


V = []
V += inline_ends()
V += [el([4, 3.5, 4.5], [12, 12.5, 11.5], all_faces("#body")), el([4, 4.5, 3.5], [12, 11.5, 12.5], all_faces("#body"))]
V.append(el([5.75, 5.75, 12.5], [10.25, 10.25, 13.75], all_faces("#body")))                     # bonnet
V.append(el([6.5, 6.5, 13.75], [9.5, 9.5, 14.5], all_faces("#bolt"), rot=rot_about("z", 45, [8, 8, 14.1])))  # packing nut
V.append(el([7.5, 7.5, 14.5], [8.5, 8.5, 15.2], all_faces("#bolt")))                             # stem
R = 4.6
L = 2 * (R + 0.5) * math.tan(math.radians(22.5)) + 0.25
for k in range(8):
    th = math.radians(45 * k)
    cx_, cy_ = 8 + R * math.cos(th), 8 + R * math.sin(th)
    e = el([cx_ - L / 2, cy_ - 0.55, 15.0], [cx_ + L / 2, cy_ + 0.55, 16.0], all_faces("#wheel"))
    ang = 45 * k - 90
    ang = ((ang + 180) % 180)  # bar orientation modulo 180
    if ang > 90: ang -= 180
    if abs(ang) > 1e-6:
        e["rotation"] = rot_about("z", ang, [cx_, cy_, 15.5])
    V.append(e)
for ang in (45, -45):
    V.append(el([8 - R, 7.6, 15.15], [8 + R, 8.4, 15.85], all_faces("#wheel"), rot=rot_about("z", ang, [8, 8, 15.5])))
V.append(el([7, 7, 14.8], [9, 9, 16], all_faces("#wheel")))
VT = dict(PIPE_TEX, body="backrooms:block/valve_body", wheel="backrooms:block/valve_wheel", particle="backrooms:block/valve_wheel")
jdump(model(V, VT), f"{MOD}/pipe_valve.json")


# ---- gauge (base: dial faces south, pipe along x)
def euler_zyx_for(rx_deg, rz_deg):
    """Euler (x,y,z) for MC's EulerXYZ rotation (matrix rotationZYX: Rz*Ry*Rx) equal to Rx(rx)*Rz(rz)."""
    def Rx(a):
        c, s = math.cos(a), math.sin(a); return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])
    def Rz(a):
        c, s = math.cos(a), math.sin(a); return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])
    M = Rx(math.radians(rx_deg)) @ Rz(math.radians(rz_deg))
    b = -math.asin(M[2, 0]); a = math.atan2(M[1, 0], M[0, 0]); c = math.atan2(M[2, 1], M[2, 2])
    return {"x": round(math.degrees(c), 4), "y": round(math.degrees(b), 4), "z": round(math.degrees(a), 4)}


Gm = []
Gm += inline_ends()
Gm += [el([5.5, 4, 5], [10.5, 12, 11], all_faces("#fitting")), el([5.5, 5, 4], [10.5, 11, 12], all_faces("#fitting"))]
Gm.append(el([7.3, 11.5, 7.3], [8.7, 14.3, 8.7], all_faces("#brass"), rot=rot_about("x", 35, [8, 11.5, 8])))
TILT = -20
DC = [8, 13.0, 10.9]  # dial centre (back plane)
R2 = 3.4
dx0, dx1, dy0, dy1 = 8 - R2, 8 + R2, DC[1] - R2, DC[1] + R2


def dial_uv(x0, y0, x1, y1):
    return [(x0 - dx0) / (2 * R2) * 16, (dy1 - y1) / (2 * R2) * 16, (x1 - dx0) / (2 * R2) * 16, (dy1 - y0) / (2 * R2) * 16]


for (x0, y0, x1, y1) in ((dx0, dy0 + 1.0, dx1, dy1 - 1.0), (dx0 + 1.0, dy0, dx1 - 1.0, dy1), (dx0 + 0.45, dy0 + 0.45, dx1 - 0.45, dy1 - 0.45)):
    fc = all_faces("#brass")
    fc["south"] = face("#face", dial_uv(x0, y0, x1, y1))
    Gm.append(el([x0, y0, 9.8], [x1, y1, 11.4], fc, rot=rot_about("x", TILT, DC)))
eul = euler_zyx_for(TILT, -55)
Gm.append(el([7.8, DC[1] - 0.5, 11.4], [8.2, DC[1] + 2.7, 11.65], all_faces("#needle"), rot=dict(eul, origin=DC)))
Gm.append(el([7.6, DC[1] - 0.4, 11.4], [8.4, DC[1] + 0.4, 11.8], all_faces("#needle_black"), rot=rot_about("x", TILT, DC)))
GT = dict(PIPE_TEX, brass="backrooms:block/gauge_brass", face="backrooms:block/gauge_face", needle="backrooms:block/gauge_needle",
          needle_black="backrooms:block/gauge_needle_black", particle="backrooms:block/gauge_brass")
jdump(model(Gm, GT), f"{MOD}/pipe_gauge.json")

for name in ("pipe_valve", "pipe_gauge"):
    jdump({"variants": {f"facing={f}": {"model": f"backrooms:block/{name}", "y": y}
                        for f, y in (("south", 0), ("west", 90), ("north", 180), ("east", 270))}}, f"{BS}/{name}.json")

# ---- troffer (ceiling block, room below)
X = []
X.append(el([0, 4, 0], [16, 16, 16], {"up": face("#ceiling", cull="up"), "north": face("#ceiling", cull="north"),
                                      "south": face("#ceiling", cull="south"), "east": face("#ceiling", cull="east"),
                                      "west": face("#ceiling", cull="west"), "down": face("#reflector")}))
for frm, to, inner in (([0, 0, 0], [16, 4, 1.5], "south"), ([0, 0, 14.5], [16, 4, 16], "north"),
                       ([0, 0, 1.5], [1.5, 4, 14.5], "east"), ([14.5, 0, 1.5], [16, 4, 14.5], "west")):
    fc = {"down": face("#trim", cull="down"), inner: face("#reflector")}
    X.append(el(frm, to, fc))
for tx in (5.2, 10.8):
    X.append(el([tx - 0.85, 2.0, 2.5], [tx + 0.85, 3.2, 13.5], all_faces("#tube", skip=("north", "south")), light=15, shade="up"))
    X.append(el([tx - 0.6, 1.75, 2.5], [tx + 0.6, 3.45, 13.5], all_faces("#tube", skip=("north", "south")), light=15, shade="up"))
    for z0, z1 in ((1.5, 2.5), (13.5, 14.5)):
        X.append(el([tx - 1.3, 1.4, z0], [tx + 1.3, 4, z1], all_faces("#socket", skip=("up",))))
X.append(el([1.5, 0.6, 1.5], [14.5, 0.6, 14.5], {"down": face("#diffuser", [0, 0, 16, 16])}, light=15, shade="up"))
XT = {"ceiling": "backrooms:block/ceiling_tile", "reflector": "backrooms:block/fixture_reflector", "trim": "backrooms:block/fixture_trim",
      "tube": "backrooms:block/fixture_tube", "socket": "backrooms:block/fixture_socket", "diffuser": "backrooms:block/fixture_diffuser",
      "particle": "backrooms:block/fixture_trim"}
jdump(model(X, XT), f"{MOD}/fluorescent_light.json")

# ceiling tile: down face lit like an up face so the ceiling reads bright
jdump(model([el([0, 0, 0], [16, 16, 16], {d: face("#all", cull=d) for d in ("north", "south", "east", "west", "up", "down")},
                shade="up")], {"all": "backrooms:block/ceiling_tile", "particle": "backrooms:block/ceiling_tile"}),
      f"{MOD}/ceiling_tile.json")

# ---- simple cubes + random-rotation blockstates
for name in ("moist_carpet_puddle_a", "moist_carpet_puddle_b", "wet_carpet", "level2_concrete", "level2_concrete_floor"):
    jdump({"parent": "minecraft:block/cube_all", "textures": {"all": f"backrooms:block/{name}"}}, f"{MOD}/{name}.json")
carpet_v = []
for y in (0, 90, 180, 270):
    carpet_v.append({"model": "backrooms:block/moist_carpet", "y": y, "weight": 16})
    carpet_v.append({"model": "backrooms:block/moist_carpet_puddle_a", "y": y, "weight": 1})
    carpet_v.append({"model": "backrooms:block/moist_carpet_puddle_b", "y": y, "weight": 1})
jdump({"variants": {"": carpet_v}}, f"{BS}/moist_carpet.json")
for name in ("wet_carpet", "level2_concrete", "level2_concrete_floor"):
    jdump({"variants": {"": [{"model": f"backrooms:block/{name}", "y": y} for y in (0, 90, 180, 270)]}}, f"{BS}/{name}.json")
jdump({"variants": {"": {"model": "backrooms:block/fluorescent_light"}}}, f"{BS}/fluorescent_light.json")

items = {"wet_carpet": "wet_carpet", "level2_concrete": "level2_concrete", "level2_concrete_floor": "level2_concrete_floor",
         "pipe": "pipe/item", "pipe_valve": "pipe_valve", "pipe_gauge": "pipe_gauge", "fluorescent_light": "fluorescent_light"}
for item, m in items.items():
    jdump({"model": {"type": "minecraft:model", "model": f"backrooms:block/{m}"}}, f"{ITEMS}/{item}.json")

lang_path = f"{A}/lang/en_us.json"
lang = json.load(open(lang_path))
lang.update({"block.backrooms.wet_carpet": "Soaked Carpet", "block.backrooms.level2_concrete": "Level 2 Concrete",
             "block.backrooms.level2_concrete_floor": "Level 2 Concrete Floor", "block.backrooms.pipe": "Pipe",
             "block.backrooms.pipe_valve": "Pipe Valve", "block.backrooms.pipe_gauge": "Pressure Gauge",
             "block.backrooms.fluorescent_light": "Fluorescent Troffer"})
jdump(lang, lang_path)
jdump({"fluorescent_buzz": {"sounds": [{"name": "backrooms:fluorescent_buzz", "attenuation_distance": 10}]}}, f"{A}/sounds.json")
print("ok")
