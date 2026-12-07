#!/usr/bin/env python3
"""Generates the Level 0 textures (32x32) into the mod's assets."""
import sys, numpy as np
from PIL import Image

OUT = sys.argv[1]
N = 32
rng = np.random.default_rng(1977)

def pnoise(h, w, cells, amp, seed):
    """Tileable value noise: random grid of cells, bicubic-ish (smoothstep) periodic interpolation."""
    r = np.random.default_rng(seed)
    cy, cx = cells
    g = r.uniform(-1, 1, (cy, cx))
    ys = np.arange(h) * cy / h
    xs = np.arange(w) * cx / w
    y0 = np.floor(ys).astype(int); x0 = np.floor(xs).astype(int)
    fy = ys - y0; fx = xs - x0
    fy = fy * fy * (3 - 2 * fy); fx = fx * fx * (3 - 2 * fx)
    y1 = (y0 + 1) % cy; x1 = (x0 + 1) % cx
    a = g[np.ix_(y0, x0)]; b = g[np.ix_(y0, x1)]; c = g[np.ix_(y1, x0)]; d = g[np.ix_(y1, x1)]
    fx2 = fx[None, :]; fy2 = fy[:, None]
    top = a + (b - a) * fx2; bot = c + (d - c) * fx2
    return (top + (bot - top) * fy2) * amp

def save(name, rgb):
    img = np.clip(np.rint(rgb), 0, 255).astype(np.uint8)
    Image.fromarray(img, 'RGB').save(f"{OUT}/{name}.png")

# ---------------------------------------------------------------- wallpaper
BASE = np.array([212, 195, 118], float)      # the manila / mono-yellow
INK = np.array([-14, -14, -4], float)         # pattern lines: a touch darker, more olive (less blue removed)

def wallpaper(h=N, seed=0):
    img = np.tile(BASE, (h, N, 1))
    pat = np.zeros((h, N))
    # vertical stripe structure, period 16: |motif band| plain band
    for x in range(N):
        p = x % 16
        if p == 0:
            pat[:, x] += 0.85                       # strong thin line
        elif p == 7:
            pat[:, x] += 0.55                       # weaker thin line
        elif 8 <= p <= 15:
            pat[:, x] -= 0.18                       # plain band: slightly lighter
    # motif inside band x%16 in 1..6: small up-pointing chevrons + a dot, every 8px
    chev = ["..##..",
            ".#..#.",
            "#....#",
            "......",
            "..##..",
            "......",
            "......",
            "......"]
    for y in range(h):
        row = chev[y % 8]
        for x in range(N):
            p = x % 16
            if 1 <= p <= 6 and row[p - 1] == '#':
                pat[y, x] += 0.8
    # faint print misregistration: alternate stripes slightly different strength
    img += pat[..., None] * INK
    # yellowing / mottling (low frequency) and paper grain (per pixel)
    mott = np.tile(pnoise(N, N, (2, 2), 1.0, 11) + 0.5 * pnoise(N, N, (4, 4), 1.0, 12), (h // N, 1))
    img += mott[..., None] * np.array([7, 7, 9])
    img += rng.normal(0, 2.2, (h, N))[..., None] * np.array([1, 1, 1.2])
    return img

def stain_field(h, w, seed):
    """Rising-damp + streak stain mask for a 2-block-tall (h=64) wall column, 0..1."""
    yy, xx = np.mgrid[0:h, 0:w].astype(float)
    n1 = pnoise(h, w, (8, 4), 1.0, seed) + 0.5 * pnoise(h, w, (16, 8), 1.0, seed + 1)
    # damp line height from floor, wobbly: around 22..34 px above bottom
    edge = 33 + 5 * pnoise(1, w, (1, 4), 1.0, seed + 2)[0] + 2 * pnoise(1, w, (1, 16), 1.0, seed + 5)[0]
    height = (h - 1 - yy)                   # px above floor
    m = np.clip((edge[None, :] - height) / 12 + n1 * 0.3, 0, 0.85)
    # streak running down from a point in the upper block
    sx = 19
    streak = np.exp(-((xx - sx - 1.2 * np.sin(yy / 9)) ** 2) / (1.5 + yy / 10)) * np.clip((yy - 3) / 30, 0, 1)
    # fade to 0 at left/right borders so neighbours stay clean
    cx = 16 + 2.5 * pnoise(h, 1, (8, 1), 1.0, seed + 3)[:, 0]
    half = 13 + 3 * pnoise(h, 1, (8, 1), 1.0, seed + 4)[:, 0]
    env = np.clip(1 - (np.abs(xx - cx[:, None]) / half[:, None]) ** 2, 0, 1)
    side = np.clip(np.minimum(xx, w - 1 - xx) / 3.0, 0, 1)
    m = np.maximum(m * env, streak * 0.6) * side
    # tide mark: darker rim at the outer edge of the stain
    rim = np.clip(1 - np.abs(m - 0.3) / 0.08, 0, 1) * 0.7
    return m, rim

def apply_stain(img, m, rim):
    stain = np.array([150, 118, 58], float)
    out = img * (1 - 0.55 * m[..., None]) + stain * 0.55 * m[..., None]
    out += rim[..., None] * np.array([-14, -16, -12])
    return out

# baseboard rows (bottom 6 px)
BB = np.array([178, 152, 96], float)
def add_baseboard(img, seed):
    h = img.shape[0]
    grain = pnoise(6, N, (2, 8), 1.0, seed) * 4 + rng.normal(0, 1.6, (6, N))
    rows = np.tile(BB, (6, N, 1)) + grain[..., None]
    rows[0] += np.array([26, 24, 18])        # rounded top lip catching light
    rows[1] += np.array([-26, -24, -18])     # groove under the lip
    rows[2] += np.array([6, 5, 4])
    rows[5] += np.array([-14, -14, -10])     # floor grime
    img[h - 6:] = rows
    img[h - 7] += np.array([-10, -10, -6])   # wall just above the baseboard is a bit dirty
    return img

def main():
    wp = wallpaper()
    save("wallpaper", wp)
    two = wallpaper(64, seed=5)               # a two-block column for the stained pair
    m, rim = stain_field(64, N, 41)
    st = apply_stain(two, m, rim)
    upper = st[:32].copy(); lower = st[32:].copy()
    save("wallpaper_stained", upper)
    save("wallpaper_baseboard_stained", add_baseboard(lower, 7))
    save("wallpaper_baseboard", add_baseboard(wallpaper(seed=3), 8))

    # ------------------------------------------------------------ carpet
    c = np.tile(np.array([158, 136, 82], float), (N, N, 1))
    c += (pnoise(N, N, (4, 4), 1, 50) + 0.5 * pnoise(N, N, (8, 8), 1, 51))[..., None] * np.array([10, 9, 6])
    c += rng.normal(0, 6, (N, N))[..., None] * np.array([1, 1, 0.8])
    loops = rng.random((N, N)) < 0.12
    c[loops] += np.array([14, 12, 8])
    damp = np.clip(pnoise(N, N, (2, 2), 1, 52) * 1.6 - 0.3, 0, 1)
    c = c * (1 - 0.25 * damp[..., None])
    save("carpet", c)

    # ------------------------------------------------------------ ceiling tile
    t = np.tile(np.array([214, 208, 184], float), (N, N, 1))
    t += pnoise(N, N, (4, 4), 1, 60)[..., None] * 4 + rng.normal(0, 2.5, (N, N))[..., None]
    pits = rng.random((N, N)) < 0.10
    t[pits] -= np.array([26, 26, 24])
    wurm = rng.random((N, N)) < 0.05
    t[wurm] -= np.array([12, 12, 12])
    grid = np.array([196, 190, 166], float)
    t[0, :] = grid + 14; t[:, 0] = grid + 14          # T-bar, light side
    t[N - 1, :] = grid - 22; t[:, N - 1] = grid - 22  # T-bar, shadow side
    t[1, 1:N - 1] -= 10; t[1:N - 1, 1] -= 10          # tile bevel
    save("ceiling_tile", t)

    # ------------------------------------------------------------ fluorescent light (2 tubes behind a prismatic lens)
    f = np.tile(np.array([226, 222, 204], float), (N, N, 1))
    f[0, :] = grid + 14; f[:, 0] = grid + 14
    f[N - 1, :] = grid - 22; f[:, N - 1] = grid - 22
    f[2:30, 3:29] = np.array([236, 234, 220])                # metal frame
    lens = np.tile(np.array([250, 250, 238], float), (24, 22, 1))
    yy, xx = np.mgrid[0:24, 0:22]
    lens -= ((yy % 3 == 0) | (xx % 3 == 0))[..., None] * np.array([5, 5, 7])   # prismatic grid
    tube = np.exp(-((xx - 6.5) ** 2) / 6) + np.exp(-((xx - 14.5) ** 2) / 6)
    lens += tube[..., None] * np.array([5, 5, 16])
    f[4:28, 5:27] = lens
    save("fluorescent_light", f)

main()
