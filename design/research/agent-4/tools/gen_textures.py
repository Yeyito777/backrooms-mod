#!/usr/bin/env python3
"""Paints every backrooms texture as 16x16 vanilla-style pixel art: small hand-picked palette ramps,
clustered per-pixel noise, no gradients wider than a few shades. Deterministic (seeded)."""
import json, os, sys
import numpy as np
from PIL import Image

OUT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(__file__),
      '../mod/src/main/resources/assets/backrooms/textures/block')
os.makedirs(OUT, exist_ok=True)
N = 16


def rng(seed):
    return np.random.default_rng(seed)


def blur_wrap(a, k=1, w=0.5):
    """Mixes each pixel with its wrapped neighbours: makes noise clump into 2-3 px blobs (vanilla look)."""
    out = a.copy()
    for dy, dx in ((0, 1), (0, -1), (1, 0), (-1, 0)):
        out = out + w * np.roll(np.roll(a, dy, 0), dx, 1)
    return out / (1 + 4 * w)


def field(seed, clump=0.6, stretch=(1, 1)):
    """Tileable noise in [0,1]: per-pixel random, clumped; stretch>1 elongates blobs along that axis."""
    r = rng(seed)
    a = r.random((N, N))
    sy, sx = stretch
    if sx > 1:
        a = sum(np.roll(a, i, 1) for i in range(sx)) / sx
    if sy > 1:
        a = sum(np.roll(a, i, 0) for i in range(sy)) / sy
    a = blur_wrap(a, w=clump)
    a = (a - a.min()) / (a.max() - a.min() + 1e-9)
    return a


def quant(v, ramp, weights=None):
    """Maps a [0,1] field to palette indices by rank, so each colour covers a set share of pixels."""
    k = len(ramp)
    if weights is None:
        weights = [1] * k
    cw = np.cumsum(weights) / np.sum(weights)
    flat = v.flatten()
    order = flat.argsort().argsort() / (flat.size - 1)
    idx = np.searchsorted(cw, order, side='left').clip(0, k - 1)
    return idx.reshape(v.shape)


def img(idx, ramp):
    pal = np.array(ramp, dtype=np.uint8)
    return pal[idx]


def save(name, rgb, alpha=None):
    a = np.asarray(rgb, dtype=np.uint8)
    if a.shape[-1] == 3:
        al = np.full(a.shape[:2] + (1,), 255, np.uint8) if alpha is None else np.asarray(alpha, np.uint8)[..., None]
        a = np.concatenate([a, al], -1)
    Image.fromarray(a, 'RGBA').save(os.path.join(OUT, name + '.png'))


def save_anim(name, frames, frametime=None, frame_list=None, interpolate=False):
    strip = np.concatenate([np.asarray(f, np.uint8) for f in frames], 0)
    if strip.shape[-1] == 3:
        strip = np.concatenate([strip, np.full(strip.shape[:2] + (1,), 255, np.uint8)], -1)
    Image.fromarray(strip, 'RGBA').save(os.path.join(OUT, name + '.png'))
    anim = {}
    if frametime is not None:
        anim['frametime'] = frametime
    if frame_list is not None:
        anim['frames'] = frame_list
    if interpolate:
        anim['interpolate'] = True
    with open(os.path.join(OUT, name + '.png.mcmeta'), 'w') as f:
        json.dump({'animation': anim}, f, indent=2)


def shift(c, d):
    return tuple(int(max(0, min(255, x + d))) for x in c)


# ----------------------------------------------------------------------------------------------- Level 0 wallpaper
# Narrow value range like vanilla sandstone (most pixels within ~10 levels), the pattern carries the look.
WALL = [(224, 209, 139), (217, 201, 130), (211, 195, 123), (205, 188, 116), (197, 180, 109), (187, 169, 100),
        (172, 154, 89), (154, 136, 77)]


def wallpaper(seed, stain=None):
    v = field(seed, clump=0.5, stretch=(2, 1))
    idx = quant(v, [1, 2, 3], [3, 5, 2]) + 1          # base: shades 1..3
    r = rng(seed + 5)
    x = np.arange(N)[None, :].repeat(N, 0)
    y = np.arange(N)[:, None].repeat(N, 1)
    # printed pattern, 8 px repeat: a darker pinstripe, a light thread beside it, and a column of small chevrons
    for x0 in (1, 9):
        col = np.where(r.random(N) < 0.85, 4, 3)
        idx[:, x0] = np.maximum(idx[:, x0], col)
        idx[:, x0 + 1] = np.minimum(idx[:, x0 + 1], np.where(r.random(N) < 0.7, 0, 1))
    for x0, y0 in ((5, 0), (13, 4)):
        for yy in range(y0, N, 8):
            idx[yy % N, x0] = 4
            idx[(yy + 1) % N, x0 - 1] = 4
            idx[(yy + 1) % N, x0 + 1] = 4
            idx[(yy + 2) % N, x0] = max(idx[(yy + 2) % N, x0], 3)
    if stain == 'water':
        # tea-coloured water stain spreading down from the top edge, darker tide line at its rim
        m = np.zeros((N, N))
        for yy in range(N):
            half = 4.6 - yy * 0.26 + r.normal(0, 0.45)
            m[yy] = np.clip(half - np.abs(x[0] - 7.5 - np.sin(yy * 0.6) * 0.9), 0, None)
        core = m > 1.0
        edge = (m > 0.0) & ~core
        idx = np.where(core, np.minimum(idx + 1, 5), idx)
        idx = np.where(edge, np.minimum(idx + 2, 6), idx)
    if stain == 'faded':
        # sun-bleached / sagging lower half with a dirty rim
        d = (y - 9.5) + 1.2 * np.sin(x * 0.8 + 1) + r.normal(0, 0.4, (N, N))
        idx = np.where(d > 0.8, np.maximum(idx - 1, 0), idx)
        idx = np.where((d > -0.4) & (d <= 0.8), np.minimum(idx + 2, 5), idx)
    return img(idx, WALL)


save('wallpaper', wallpaper(11))
save('wallpaper_alt', wallpaper(23))
save('wallpaper_stained', wallpaper(37, 'water'))
save('wallpaper_faded', wallpaper(41, 'faded'))

# baseboard: wallpaper above, painted wooden board on the bottom 4 rows
BOARD = [(184, 158, 106), (170, 143, 94), (156, 130, 84), (139, 114, 72), (118, 96, 60), (98, 78, 48)]
bb = wallpaper(53)
bv = field(54, clump=0.2, stretch=(1, 3))
board = quant(bv, BOARD[1:4], [2, 3, 1]) + 1
board_rgb = img(board, BOARD)
bb[11] = img(np.minimum(quant(field(55)[11:12], [0, 1, 2], [1, 2, 1]) + 5, 7), WALL)  # shadow under the cap
bb[12] = img(quant(field(56)[12:13], [0, 1], [3, 1]), BOARD)  # rounded top cap catches light
bb[13:15] = board_rgb[13:15]
bb[15] = img(quant(field(57)[15:16], [0, 1], [2, 1]) + 4, BOARD)  # bottom edge in shadow
for (yy, xx) in [(13, 3), (14, 10), (13, 11)]:  # scuffs
    bb[yy, xx] = BOARD[4]
save('wallpaper_baseboard', bb)

# plaster top/bottom of a wall block
PLASTER = [(222, 210, 160), (212, 199, 149), (201, 187, 138), (188, 173, 125)]
save('wall_top', img(quant(field(61, 0.5), PLASTER, [1, 4, 4, 1]), PLASTER))

# ----------------------------------------------------------------------------------------------- Level 0 carpet
CARPET = [(170, 146, 90), (163, 139, 84), (156, 132, 78), (149, 125, 73), (140, 117, 67), (128, 106, 60)]
DAMP = [(141, 118, 69), (132, 109, 63), (122, 100, 57), (110, 90, 51), (96, 78, 44)]


def carpet_idx(seed):
    # low pile: 1-2 px tufts stretched sideways like vanilla wool, most pixels in the middle three shades
    v = field(seed, clump=0.35, stretch=(1, 2))
    return quant(v, CARPET, [1, 3, 5, 4, 2, 1])


def carpet_rgb(seed, damp_spots=0, dseed=0):
    idx = carpet_idx(seed)
    rgb = img(idx, CARPET)
    if damp_spots:
        r = rng(dseed)
        y = np.arange(N)[:, None]; x = np.arange(N)[None, :]
        for _ in range(damp_spots):
            cy, cx = r.integers(0, N, 2)
            rad = r.uniform(2.0, 3.0)
            dy = np.minimum(np.abs(y - cy), N - np.abs(y - cy))
            dx = np.minimum(np.abs(x - cx), N - np.abs(x - cx))
            d = np.sqrt(dy ** 2 + (dx * 0.8) ** 2) + r.normal(0, 0.5, (N, N))
            m = d < rad
            didx = np.clip(idx - 1, 0, 3)
            rgb = np.where(m[..., None], img(didx, DAMP), rgb)
    return rgb


save('moist_carpet', carpet_rgb(71, damp_spots=1, dseed=72))
save('moist_carpet_plain', carpet_rgb(73))

# puddle: dark soaked blob in the middle with a film of water whose glints crawl across it
y = np.arange(N)[:, None]; x = np.arange(N)[None, :]
r = rng(81)
pd = np.sqrt(((y - 8.5) / 3.6) ** 2 + ((x - 7.5) / 5.8) ** 2) + 0.18 * np.sin(x * 1.3 + y * 0.7) + r.normal(0, 0.08, (N, N))
puddle_core = pd < 0.78
puddle_wet = (pd < 1.12) & ~puddle_core
base_idx = carpet_idx(83)
pud = img(base_idx, CARPET)
pud = np.where(puddle_wet[..., None], img(np.clip(base_idx - 1, 0, 4), DAMP), pud)
WATER = [(112, 102, 70), (100, 91, 62), (89, 80, 54), (78, 70, 47)]
wv = field(84, clump=0.8, stretch=(1, 3))
water_idx = quant(wv, WATER, [1, 2, 2, 1])
pud = np.where(puddle_core[..., None], img(water_idx, WATER), pud)
core_pts = np.argwhere(puddle_core)
GLINT = [(214, 210, 178), (172, 166, 130), (138, 131, 98)]


def glint_frame(base, pts, t, n_frames, seed):
    f = base.copy()
    rr = rng(seed)
    # a soft band of reflected light sweeps diagonally across the water
    band = (pts[:, 1] - pts[:, 0] * 0.6)
    pos = (t / n_frames) * 22 - 8
    for (py, px), b in zip(pts, band):
        d = abs(b - pos)
        if d < 0.6:
            f[py, px] = GLINT[0]
        elif d < 1.6:
            f[py, px] = GLINT[1]
        elif d < 2.6:
            f[py, px] = GLINT[2]
    # plus a couple of tiny twinkles that pop independently
    for _ in range(2):
        py, px = pts[rr.integers(len(pts))]
        f[py, px] = GLINT[0] if rr.random() < 0.5 else GLINT[1]
    return f


frames = [glint_frame(pud, core_pts, t, 16, 900 + t) for t in range(16)]
save_anim('moist_carpet_puddle', frames,
          frame_list=[{'index': i, 'time': (3 if i < 14 else 6)} for i in range(16)] + [{'index': 0, 'time': 20}])

# soaked carpet: everything dark and saturated, water standing between tufts, glints twinkling all over
widx = quant(field(91, clump=0.3, stretch=(1, 2)), DAMP, [1, 3, 5, 4, 2])
wet = img(widx, DAMP)
film = field(92, clump=0.9, stretch=(1, 2)) > 0.62
wet = np.where(film[..., None], img(np.clip(quant(field(93), WATER, [1, 2, 2, 1]), 0, 3), WATER), wet)
film_pts = np.argwhere(film)
wet_frames = []
for t in range(12):
    f = wet.copy()
    rr = rng(950 + t)
    for k in range(3):
        py, px = film_pts[rr.integers(len(film_pts))]
        f[py, px] = GLINT[1] if k == 0 else GLINT[2]
    wet_frames.append(f)
save_anim('wet_carpet', wet_frames, frametime=6)
save('wet_carpet_side', wet)

# ----------------------------------------------------------------------------------------------- ceiling tile
TILE = [(236, 232, 215), (226, 221, 203), (217, 212, 193), (205, 199, 179), (186, 179, 158), (160, 152, 131)]


def ceiling(seed, stain=False):
    v = field(seed, clump=0.5)
    idx = quant(v, TILE[:4], [1, 4, 5, 2])
    r = rng(seed + 1)
    # acoustic pinholes and short fissures
    for _ in range(16):
        py, px = r.integers(2, 14, 2)
        idx[py, px] = 4 if r.random() < 0.7 else 5
        if r.random() < 0.3:
            idx[py, min(px + 1, 13)] = 4
    # T-bar grid: light lip on top/left, shadowed lip on bottom/right
    idx[0, :] = 0; idx[:, 0] = 0
    idx[15, :] = 4; idx[:, 15] = 4
    idx[1, 1:15] = np.minimum(idx[1, 1:15], 1)
    idx[14, 1:15] = np.maximum(idx[14, 1:15], 3)
    idx[1:15, 14] = np.maximum(idx[1:15, 14], 3)
    rgb = img(idx, TILE)
    if stain:
        STN = [(214, 196, 150), (199, 178, 128), (180, 156, 106), (160, 136, 92)]
        yy = np.arange(N)[:, None]; xx = np.arange(N)[None, :]
        d = np.sqrt((yy - 7.0) ** 2 + ((xx - 8.5) * 0.9) ** 2) + r.normal(0, 0.55, (N, N))
        inner = (d < 3.4) & (idx < 4)
        ring = (d >= 3.4) & (d < 4.6) & (idx < 4)
        sidx = quant(field(seed + 5), STN[:3], [2, 3, 1])
        rgb = np.where(inner[..., None], img(sidx, STN), rgb)
        rgb = np.where(ring[..., None], img(np.full((N, N), 3), STN), rgb)
    return rgb


save('ceiling_tile', ceiling(101))
save('ceiling_tile_alt', ceiling(107)[:, :])
save('ceiling_tile_stained', ceiling(103, stain=True))

# ----------------------------------------------------------------------------------------------- fluorescent fixture
ENAMEL = [(240, 240, 233), (229, 229, 222), (216, 216, 209), (199, 199, 192), (176, 176, 169), (146, 146, 140)]
fv = field(111, clump=0.6)
frame = img(quant(fv, ENAMEL[:4], [1, 5, 4, 1]), ENAMEL)
frame[0, :] = ENAMEL[0]; frame[15, :] = ENAMEL[4]; frame[:, 0] = ENAMEL[1]; frame[:, 15] = ENAMEL[3]
save('fluorescent_housing', frame)
# reflector inside the recess: bright, smooth, with a faint fold line down the middle
refl = img(quant(field(113, 0.8), ENAMEL[:3], [3, 4, 1]), ENAMEL)
refl[:, 7] = ENAMEL[2]; refl[:, 8] = ENAMEL[0]
save('fluorescent_reflector', refl)
# tube sockets (lamp holders)
SOCK = [(222, 222, 214), (196, 196, 188), (164, 164, 156), (120, 120, 114), (84, 84, 80)]
sock = img(quant(field(115), SOCK[:3], [1, 2, 1]), SOCK)
sock[6:10, 6:10] = SOCK[3]; sock[7:9, 7:9] = SOCK[4]
save('fluorescent_socket', sock)

# tubes: 16 px long along u; v rows 0..3 hold the cross-section look (bright core, cooler edges)
TUBE_ON = [(255, 255, 250), (246, 248, 240), (232, 236, 228)]
TUBE_DIM = [(198, 200, 190), (184, 187, 178), (170, 174, 166)]
TUBE_OFF = [(132, 134, 129), (120, 123, 118), (108, 111, 107)]


def tube(pal, ends=True):
    t = np.zeros((N, N, 3), np.uint8)
    rowpal = [pal[2], pal[0], pal[0], pal[1]] * 4
    for yy in range(N):
        t[yy, :] = rowpal[yy]
    # aluminium end caps where the tube meets the socket (first/last 1 px of every 16)
    t[:, 0] = (176, 176, 168); t[:, 15] = (176, 176, 168)
    return t


def flicker_list(seed, pattern):
    return pattern


# Frame 0 = on, 1 = dim, 2 = off. Irregular schedules (ticks): long steady stretches, then stutters.
TUBE_FRAMES = [tube(TUBE_ON), tube(TUBE_DIM), tube(TUBE_OFF)]
SCHED = {
    'a': [(0, 140), (1, 2), (0, 3), (2, 1), (0, 2), (1, 1), (0, 90), (2, 2), (0, 60), (1, 1), (2, 3), (1, 1),
          (0, 4), (2, 1), (0, 180), (1, 2), (0, 1), (1, 1), (0, 70)],
    'b': [(0, 260), (1, 1), (0, 2), (1, 1), (0, 120), (2, 1), (1, 2), (0, 210), (1, 3), (0, 90)],
    'c': [(0, 60), (2, 4), (0, 2), (2, 7), (1, 1), (0, 1), (2, 3), (0, 150), (1, 1), (0, 3), (1, 2), (0, 240),
          (2, 2), (0, 30)],
}
for k, s in SCHED.items():
    save_anim('fluorescent_tube_' + k, TUBE_FRAMES, frame_list=[{'index': i, 'time': t} for i, t in s])

# prismatic diffuser lens: translucent, a grid of tiny pyramids (2x2 cells) catching light
LENS_ON = [(255, 255, 251), (240, 242, 236), (226, 229, 222)]
LENS_DIM = [(206, 208, 199), (192, 195, 186), (178, 181, 173)]
LENS_OFF = [(150, 152, 147), (138, 141, 136), (126, 129, 125)]


def lens(pal):
    """Prismatic diffuser: a lattice of tiny pyramids. Each 4x4 cell has a bright apex, two lit facets and two
    see-through facets, so the lamps behind show as bright bands."""
    rgb = np.zeros((N, N, 3), np.uint8)
    a = np.zeros((N, N), np.uint8)
    cell = [[0, 1, 1, 2], [1, 0, 2, 2], [1, 2, 3, 2], [2, 2, 2, 3]]
    for yy in range(N):
        for xx in range(N):
            k = cell[yy % 4][(xx + (yy // 4) * 2) % 4]
            rgb[yy, xx] = pal[min(k, 2)]
            a[yy, xx] = (215, 165, 110, 90)[k]
    return np.concatenate([rgb, a[..., None]], -1)


LENS_FRAMES = [lens(LENS_ON), lens(LENS_DIM), lens(LENS_OFF)]
for k, s in SCHED.items():
    save_anim('fluorescent_lens_' + k, LENS_FRAMES, frame_list=[{'index': i, 'time': t} for i, t in s])

# ----------------------------------------------------------------------------------------------- Level 2 concrete
CONC = [(140, 137, 130), (133, 130, 123), (126, 123, 116), (119, 116, 109), (111, 108, 102), (96, 93, 88),
        (82, 79, 75)]


def concrete(seed, kind=None):
    v = field(seed, clump=0.55)
    idx = quant(v, CONC[:5], [1, 4, 6, 4, 1])
    r = rng(seed + 3)
    for _ in range(5):  # air pockets
        py, px = r.integers(0, N, 2)
        idx[py, px] = 5
        if r.random() < 0.4:
            idx[(py + 1) % N, px] = 4
            idx[py, (px + 1) % N] = 6
    rgb = img(idx, CONC)
    if kind == 'streak':
        RUST = [(122, 112, 100), (113, 102, 90), (104, 93, 81)]
        for cx, top, length in [(4, 0, 12), (11, 0, 7)]:
            for yy in range(top, top + length):
                k = 0 if yy < top + length // 3 else (1 if yy < top + 2 * length // 3 else 2)
                k = min(2, k + (1 if (yy * 7 + cx) % 5 == 0 else 0))
                rgb[yy, cx] = RUST[2 - k] if r.random() < 0.85 else rgb[yy, cx]
    if kind == 'tie':
        # two formwork tie holes: small dark plugs with a lit lower lip
        for (ty, tx) in ((4, 3), (4, 11)):
            rgb[ty, tx] = CONC[6]; rgb[ty, tx + 1] = CONC[5]
            rgb[ty + 1, tx] = CONC[1]; rgb[ty + 1, tx + 1] = CONC[1]
    return rgb


save('level2_concrete', concrete(121))
save('level2_concrete_alt', concrete(125)[::-1, ::-1])
save('level2_concrete_streaked', concrete(123, 'streak'))
save('level2_concrete_tie', concrete(127, 'tie'))

# ----------------------------------------------------------------------------------------------- Level 2 pipes
IRON = [(124, 110, 98), (110, 97, 86), (97, 85, 75), (85, 74, 66), (73, 63, 57), (61, 53, 48), (48, 42, 39)]
RUST = [(142, 92, 60), (124, 78, 50), (106, 66, 43), (88, 56, 38)]


def pipe_tex(seed):
    """Pipe skin. Columns 5..10 are the 6 px wide pipe face: a rounded profile (lit centre, dark rims), length runs
    down the rows. The rest of the sheet repeats the profile so any 6-wide slice still reads as a pipe."""
    v = field(seed, clump=0.4, stretch=(3, 1))
    base = quant(v, [0, 1, 2], [2, 3, 2])  # 0..2 variation
    prof = np.array([3, 2, 1, 1, 2, 3])  # rounded profile over 6 px
    col_prof = np.array([prof[(xx - 5) % 6] for xx in range(N)])
    idx = np.clip(base + col_prof[None, :] - 1, 0, 6)
    rgb = img(idx, IRON)
    r = rng(seed + 1)
    rv = field(seed + 2, clump=0.7, stretch=(2, 1))
    rust_mask = rv > 0.84
    ridx = quant(rv, RUST, [1, 2, 3, 3])
    ridx = np.clip(ridx + col_prof[None, :] - 1 - 1, 0, 3)
    rgb = np.where(rust_mask[..., None], img(ridx, RUST), rgb)
    # grime collects in the bottom rim column
    for yy in range(N):
        if r.random() < 0.3:
            rgb[yy, 10] = IRON[6]
    return rgb


save('pipe', pipe_tex(131))
# flange / cast fitting: darker, pitted, with a lit bevel on the outer edge rows/cols
fl_v = field(141, clump=0.5)
fl = img(quant(fl_v, IRON[1:6], [1, 3, 4, 3, 1]) + 1, IRON)
rr = rng(142)
for _ in range(10):
    py, px = rr.integers(0, N, 2)
    fl[py, px] = RUST[rr.integers(1, 4)]
save('pipe_flange', fl)
fit_v = field(151, clump=0.6)
fit = img(quant(fit_v, IRON[0:5], [1, 3, 4, 3, 1]), IRON)
rv = field(152, clump=0.8)
fit = np.where((rv > 0.78)[..., None], img(quant(rv, RUST[:3], [1, 2, 2]), RUST), fit)
fit[0, :] = IRON[0]; fit[:, 0] = IRON[1]; fit[15, :] = IRON[4]; fit[:, 15] = IRON[4]
save('pipe_fitting', fit)
# bolt heads: a lighter hex head on a dark ring, tiled 2x2 so any 1-2 px slice is a head
BOLT = [(128, 114, 101), (110, 98, 87), (92, 82, 73), (66, 58, 52)]
bolt = np.zeros((N, N, 3), np.uint8)
for yy in range(N):
    for xx in range(N):
        bolt[yy, xx] = BOLT[[0, 1, 1, 2][(yy % 2) * 2 + (xx % 2)]]
bolt[1::4, 1::4] = BOLT[3]
save('pipe_bolt', bolt)

# valve: chipped red handwheel, steel stem, iron body
REDP = [(176, 46, 36), (150, 36, 30), (124, 30, 26), (98, 26, 23), (72, 22, 20)]
wv = field(161, clump=0.4, stretch=(1, 2))
wheel = img(quant(wv, REDP[:4], [1, 3, 3, 1]), REDP)
chips = field(162, clump=0.6) > 0.83
wheel = np.where(chips[..., None], img(quant(field(163), RUST[1:4], [1, 2, 1]), RUST), wheel)
save('valve_wheel', wheel)
STEEL = [(170, 170, 166), (146, 146, 142), (122, 122, 118), (98, 98, 95), (74, 74, 72)]
stem = img(quant(field(171, 0.4, (3, 1)), STEEL[:4], [1, 3, 3, 1]), STEEL)
save('valve_stem', stem)

# gauge: brass bezel, cream dial face with ticks and a red zone
BRASS = [(214, 178, 92), (190, 154, 72), (162, 128, 56), (132, 102, 44), (102, 78, 36)]
bz = img(quant(field(181, 0.5), BRASS[:4], [1, 3, 3, 1]), BRASS)
bz[0, :] = BRASS[0]; bz[:, 0] = BRASS[1]; bz[15, :] = BRASS[3]; bz[:, 15] = BRASS[3]
grn = field(182, 0.7) > 0.8
bz = np.where(grn[..., None], np.array([(118, 128, 92)], np.uint8)[None], bz)  # verdigris
save('gauge_bezel', bz)
DIAL = [(234, 230, 214), (224, 219, 201), (210, 204, 185)]
face = img(quant(field(191, 0.6), DIAL, [4, 4, 1]), DIAL)
INK = (46, 42, 38); RED = (168, 40, 32)
for yy in range(N):
    for xx in range(N):
        cy, cx = yy - 7.5, xx - 7.5
        oct_r = max(abs(cy), abs(cx), (abs(cy) + abs(cx)) / 1.414 * 1.0)
        if oct_r > 4.6:
            face[yy, xx] = BRASS[1] if (yy + xx) % 3 else BRASS[2]
        if oct_r > 5.6:
            face[yy, xx] = BRASS[3]
# ticks around the dial (u = 16 - x on the north face, so the red zone lands at the viewer's upper right)
for (yy, xx) in [(5, 10), (5, 8), (6, 5), (8, 4), (10, 5)]:
    face[yy, xx] = INK
face[5, 6] = RED; face[5, 5] = RED; face[6, 4] = RED
save('gauge_face', face)
needle = np.zeros((N, N, 3), np.uint8); needle[:] = (34, 30, 28)
needle[0, :] = (52, 46, 42)
save('gauge_needle', needle)

# ----------------------------------------------------------------------------------------------- leak
# A drop gathers under the flange, stretches and falls; drawn in a 2 px wide, 4 px tall window (cols 7..8, rows 0..3).
def drip_frame(stage):
    a = np.zeros((N, N, 4), np.uint8)
    WET = (122, 150, 168, 200); DROP = (150, 182, 204, 230); HI = (214, 232, 240, 255)
    if stage >= 0:
        a[0, 7:9] = WET  # film of water on the flange edge
    if stage == 1:
        a[1, 7] = DROP
    if stage == 2:
        a[1, 7:9] = DROP; a[1, 8] = HI
    if stage == 3:
        a[1, 7:9] = DROP; a[2, 7:9] = DROP; a[1, 8] = HI
    if stage == 4:
        a[1, 7] = DROP; a[2, 7:9] = DROP; a[3, 7:9] = DROP; a[2, 8] = HI
    if stage == 5:
        a[3, 7] = DROP
    return a


df = [drip_frame(s) for s in range(6)]
save_anim('pipe_drip', df, frame_list=[{'index': 0, 'time': 30}, {'index': 1, 'time': 18}, {'index': 2, 'time': 14},
                                       {'index': 3, 'time': 10}, {'index': 4, 'time': 4}, {'index': 5, 'time': 2},
                                       {'index': 0, 'time': 44}, {'index': 1, 'time': 22}, {'index': 2, 'time': 16},
                                       {'index': 3, 'time': 8}, {'index': 4, 'time': 3}, {'index': 5, 'time': 2}])
# wet streak on the pipe skin under a leaking joint
wetpipe = pipe_tex(131).astype(int)
wetpipe = (wetpipe * 0.78).astype(np.uint8)
save('pipe_wet', wetpipe)
print('textures written to', OUT)
