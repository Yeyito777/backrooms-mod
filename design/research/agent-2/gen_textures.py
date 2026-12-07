#!/usr/bin/env python3
"""Procedural Level 0 textures (64x64, tileable) for the backrooms mod."""
import sys
import numpy as np
from PIL import Image

OUT = sys.argv[1]
N = 64
rng = np.random.default_rng(7)


def periodic_noise(n, octaves, seed, amp_falloff=0.5):
    """Tileable value noise: sum of random fields upsampled with wraparound (bilinear)."""
    r = np.random.default_rng(seed)
    total = np.zeros((n, n))
    amp = 1.0
    norm = 0.0
    for cells in octaves:
        g = r.random((cells, cells))
        ys = np.arange(n) * cells / n
        y0 = np.floor(ys).astype(int); fy = ys - y0
        fy = fy * fy * (3 - 2 * fy)
        y1 = (y0 + 1) % cells
        a = g[y0][:, y0] * (1 - fy)[None, :] + g[y0][:, y1] * fy[None, :]
        b = g[y1][:, y0] * (1 - fy)[None, :] + g[y1][:, y1] * fy[None, :]
        total += amp * (a * (1 - fy)[:, None] + b * fy[:, None])
        norm += amp
        amp *= amp_falloff
    return total / norm


def wallpaper_base():
    """Returns float RGB array (N,N,3) of the plain wallpaper."""
    base = np.array([214, 200, 122], float)       # pale mustard paper
    dark = np.array([176, 166, 104], float)       # greyish pattern ink
    light = np.array([228, 220, 160], float)      # pale highlight next to ink
    img = np.tile(base, (N, N, 1))
    ink = np.zeros((N, N))
    hi = np.zeros((N, N))
    col = 16  # 4 stripe columns per block
    for c in range(N // col):
        x0 = c * col
        # dashed "chain" stripe: short dashes with tiny diamonds, 1px wide
        for y in range(N):
            ph = y % 8
            if ph in (0, 1, 2, 4, 5, 6):
                ink[y, x0] = 1.0 if ph in (1, 5) else 0.7
            if ph in (3, 7):
                hi[y, x0] = 0.8
                ink[y, (x0 + 1) % N] = 0.45
                ink[y, (x0 - 1) % N] = 0.45
        # stacked double chevrons pointing up, centred in the column; staggered per column
        cx = x0 + 8
        stagger = 8 if c % 2 else 0
        for m in range(N // 16):
            top = (m * 16 + stagger) % N
            for k in range(2):  # two chevrons stacked
                ty = top + k * 3
                for d in range(0, 5):
                    for sx in (cx - d, cx + d):
                        y = (ty + d) % N
                        ink[y, sx % N] = max(ink[y, sx % N], 0.85)
                        y2 = (ty + d + 1) % N
                        hi[y2, sx % N] = max(hi[y2, sx % N], 0.5)
    hi = np.where(ink > 0, 0, hi)
    img = img * (1 - ink[..., None] * 0.66) + dark * (ink[..., None] * 0.66)
    img = img * (1 - hi[..., None] * 0.35) + light * (hi[..., None] * 0.35)
    # paper fibre noise
    img += (rng.random((N, N, 1)) - 0.5) * 6
    # low-frequency yellowing / uneven discolouration (tileable)
    blot = periodic_noise(N, [2, 3, 6], 11, 0.4)
    blot = (blot - blot.mean()) / (blot.std() + 1e-9)
    tint = np.array([-10, -13, -20], float)  # towards brown-yellow
    img += np.clip(blot, -1.5, 2.0)[..., None] * tint[None, None, :] * 0.12
    return img


def stain(img, seed):
    """Old water damage: soft brown blotch with a darker ragged tide line and drip runs."""
    r = np.random.default_rng(seed)
    yy, xx = np.mgrid[0:N, 0:N].astype(float)
    wob = periodic_noise(N, [4, 8, 16], seed + 1, 0.55)
    dist = np.sqrt(((xx - 31) / 23) ** 2 + ((yy - 24) / 17) ** 2)
    f = 1 - dist + (wob - 0.5) * 1.0
    # drip runs below the blotch
    for x0, length in ((20, 24), (33, 32), (43, 18)):
        run = (np.abs(xx - x0 - (wob[:, x0:x0 + 1] - .5) * 3) < 1.6) & (yy > 26) & (yy < 26 + length)
        f = np.where(run, np.maximum(f, 0.05 + 0.12 * (1 - (yy - 26) / length)), f)
    inside = np.clip(f / 0.06, 0, 1)
    brown = np.array([160, 128, 64], float)
    amt = (0.16 + 0.12 * np.clip(1 - f * 2.2, 0, 1)) * inside
    img = img * (1 - amt[..., None]) + brown * amt[..., None]
    tide = np.exp(-((f - 0.03) / 0.035) ** 2) * 0.42
    ringc = np.array([118, 86, 38], float)
    img = img * (1 - tide[..., None]) + ringc * tide[..., None]
    for _ in range(18):
        y, x = r.integers(8, 52), r.integers(10, 54)
        if f[y, x] > 0:
            img[y, x] = img[y, x] * 0.7 + np.array([100, 86, 48]) * 0.3
    return img


def baseboard(wall):
    img = wall.copy()
    yy = np.arange(N)[:, None, None].astype(float)
    # grime gradient on the paper towards the floor
    g = np.clip((yy - 24) / 24, 0, 1) ** 1.6
    img = img * (1 - g * 0.16) + np.array([150, 128, 70]) * g * 0.16
    # wooden baseboard on the bottom 16 rows (4/16 of the block)
    wood = np.array([176, 144, 86], float)
    grain = periodic_noise(N, [1, 2, 32], 23, 0.7)
    for y in range(48, 64):
        for x in range(N):
            v = (grain[y, x] - 0.5) * 22 + np.sin(x * 0.21 + y * 1.7) * 3
            img[y, x] = wood + v
    img[48] = np.array([196, 168, 112]) + (rng.random((N, 1)) - .5) * 6  # lit top bevel
    img[49] = np.array([178, 148, 92]) + (rng.random((N, 1)) - .5) * 6
    img[50] = img[50] * 0.86                                              # shadow groove
    img[63] = img[63] * 0.75                                              # floor contact
    img[47] = img[47] * 0.82                                              # paper shadow above trim
    return img


def carpet():
    base = np.array([166, 140, 82], float)
    n1 = periodic_noise(N, [8, 16, 32], 31, 0.8)
    fibre = rng.random((N, N))
    img = np.tile(base, (N, N, 1))
    img += ((fibre - 0.5) * 26)[..., None] * np.array([1, 0.9, 0.7])
    img += ((n1 - 0.5) * 30)[..., None]
    # damp darker patches
    damp = periodic_noise(N, [2, 3], 37)
    damp = np.clip((damp - 0.55) * 3, 0, 1)
    img = img * (1 - damp[..., None] * 0.22) + np.array([110, 88, 48]) * damp[..., None] * 0.22
    return img


def ceiling_tile():
    base = np.array([236, 230, 200], float)
    img = np.tile(base, (N, N, 1))
    img += ((periodic_noise(N, [16, 32], 41, 0.8) - 0.5) * 14)[..., None]
    # acoustic fissures/pinholes
    for _ in range(420):
        y, x = rng.integers(3, 61), rng.integers(3, 61)
        img[y, x] -= 10 + rng.random() * 12
        if rng.random() < 0.3:
            img[y, (x + 1) % N] -= 7
    # yellowed tint patches
    tint = periodic_noise(N, [2, 4], 43)
    img += np.clip((tint - 0.5) * 2, 0, 1)[..., None] * np.array([-6, -10, -26])
    # T-bar grid border (2 px), with shadow line inside
    grid = np.array([212, 206, 182], float)
    img[:2, :] = grid; img[-2:, :] = grid; img[:, :2] = grid; img[:, -2:] = grid
    img[2, 2:-2] *= 0.85; img[2:-2, 2] *= 0.85
    img[-3, 2:-2] *= 0.93; img[2:-2, -3] *= 0.93
    return img


def light_panel():
    img = np.tile(np.array([250, 252, 246], float), (N, N, 1))
    yy, xx = np.mgrid[0:N, 0:N]
    # glowing diffuser with two brighter tube bands running the panel's length
    for tx in (20, 43):
        d = np.abs(xx - tx)
        img += (np.clip(1 - d / 9, 0, 1) ** 1.5 * 17)[..., None]
    # faint prismatic diffuser grid
    img -= (((xx % 8) == 0) | ((yy % 8) == 0))[..., None] * 3
    # metal frame
    frame = np.array([214, 210, 192], float)
    for w in range(3):
        img[w, :] = frame - w * 4; img[-1 - w, :] = frame - w * 4
        img[:, w] = frame - w * 4; img[:, -1 - w] = frame - w * 4
    return img


def save(arr, name):
    Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), 'RGB').save(f"{OUT}/{name}.png")


wall = wallpaper_base()
save(wall, "wallpaper")
save(stain(wall.copy(), 5), "wallpaper_stained")
save(baseboard(wall), "wallpaper_baseboard")
save(carpet(), "moist_carpet")
save(ceiling_tile(), "ceiling_tile")
save(light_panel(), "fluorescent_light")
print("ok")
