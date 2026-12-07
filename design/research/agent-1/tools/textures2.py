#!/usr/bin/env python3
"""Round 2 textures: wet carpets, 3D fluorescent fixture, Level 2 pipes/valve/gauge/drip, concrete."""
import json, sys, math, numpy as np
from PIL import Image
sys.path.insert(0, sys.argv[2])
from textures import pnoise  # tileable value noise from round 1

OUT = sys.argv[1]
rng = np.random.default_rng(2026)

def img(a, alpha=None):
    a = np.clip(np.rint(a), 0, 255).astype(np.uint8)
    if alpha is None:
        return Image.fromarray(a, 'RGB')
    return Image.fromarray(np.dstack([a, np.clip(alpha, 0, 255).astype(np.uint8)]), 'RGBA')

def save(name, frames, anim=None, alpha=None):
    """frames: list of HxWx3 arrays (alpha: list of HxW or None). Vertical strip + .mcmeta when animated."""
    if not isinstance(frames, list):
        frames = [frames]; alpha = [alpha] if alpha is not None else None
    h, w = frames[0].shape[:2]
    mode = 'RGBA' if alpha is not None else 'RGB'
    sheet = Image.new(mode, (w, h * len(frames)))
    for i, f in enumerate(frames):
        sheet.paste(img(f, alpha[i] if alpha is not None else None), (0, i * h))
    sheet.save(f"{OUT}/{name}.png")
    if anim is not None:
        json.dump({"animation": anim}, open(f"{OUT}/{name}.png.mcmeta", "w"), indent=1)

N = 32
# ------------------------------------------------------------------ carpets
carpet = np.asarray(Image.open(f"{OUT}/carpet.png").convert('RGB'), float)

def blob_mask(centers, n=N, seed=0):
    yy, xx = np.mgrid[0:n, 0:n].astype(float)
    m = np.zeros((n, n))
    wob = pnoise(n, n, (4, 4), 1.0, seed)
    for cx, cy, rx, ry in centers:
        d = ((xx - cx) / rx) ** 2 + ((yy - cy) / ry) ** 2 + wob * 0.9
        m = np.maximum(m, np.clip((1.0 - d) * 3, 0, 1))
    return m

def carpet_frames(wet, puddle, nframes, seed):
    """wet: 0..1 dampness map (darkens/saturates the pile); puddle: 0..1 standing water."""
    base = carpet * (1 - 0.38 * wet[..., None]) + np.array([-4, -6, -10]) * wet[..., None]
    water = np.array([96, 84, 50], float)            # carpet seen through brown water
    frames, glints, galpha = [], [], []
    yy, xx = np.mgrid[0:N, 0:N].astype(float)
    for f in range(nframes):
        t = f / nframes * 2 * math.pi
        ripple = (np.sin(xx * 0.9 + yy * 0.55 + t) + np.sin(yy * 1.1 - xx * 0.4 - 2 * t)) * 0.5
        fr = base * (1 - 0.6 * puddle[..., None]) + water * 0.6 * puddle[..., None]
        fr += (ripple * 7 * puddle)[..., None] * np.array([1, 1, 0.9])
        # soft sheen on the wet pile, drifting
        sheen = np.clip(np.sin(xx * 0.35 - yy * 0.2 + t) * 0.5 + 0.2, 0, 1) * wet * 8
        frames.append(fr + sheen[..., None])
        # sparkle overlay: bright specks only on water, a fresh random set each frame + a slow travelling highlight
        r = np.random.default_rng(seed + f)
        sp = (r.random((N, N)) < 0.010) & (puddle > 0.55)
        sp |= (r.random((N, N)) < 0.0025) & (wet > 0.6)
        band = (np.abs(((xx + yy) - (f * 64 / nframes)) % 64 - 8) < 0.75) & (puddle > 0.7)
        band &= r.random((N, N)) < 0.6
        g = np.zeros((N, N, 3)); a = np.zeros((N, N))
        g[band] = [196, 190, 160]; a[band] = 255
        g[sp] = [236, 232, 205]; a[sp] = 255
        glints.append(g); galpha.append(a)
    return frames, glints, galpha

wet_d = np.clip(blob_mask([(10, 9, 10, 7), (23, 22, 8, 10), (26, 6, 5, 4)], seed=70) * 0.85, 0, 1)
pud_d = blob_mask([(10, 9, 4.5, 3.2), (24, 23, 3.8, 4.4), (17, 27, 2.0, 1.6)], seed=71)
fr, gl, ga = carpet_frames(wet_d, pud_d, 12, 100)
save("damp_carpet", fr, {"frametime": 4, "interpolate": True})
save("damp_carpet_glint", gl, {"frametime": 4}, alpha=ga)

wet_s = np.clip(0.75 + pnoise(N, N, (3, 3), 0.25, 72), 0, 1)
pud_s = np.clip(pnoise(N, N, (3, 3), 1.0, 73) * 1.8 + 0.25, 0, 1)
fr, gl, ga = carpet_frames(wet_s, pud_s, 12, 200)
save("soaked_carpet", fr, {"frametime": 4, "interpolate": True})
save("soaked_carpet_glint", gl, {"frametime": 4}, alpha=ga)

# ------------------------------------------------------------------ fluorescent fixture (16px textures)
def flat(c, n=16, noise=2.0, seed=0):
    r = np.random.default_rng(seed)
    return np.tile(np.array(c, float), (n, n, 1)) + r.normal(0, noise, (n, n))[..., None]

save("fixture_housing", flat([226, 222, 205], noise=3, seed=1) - np.linspace(0, 10, 16)[:, None, None])
refl = flat([238, 236, 226], noise=2, seed=2)
refl[::4, :] -= 10                                   # pressed ribs in the reflector
save("fixture_reflector", refl)
# prismatic diffuser: translucent, tiny pyramids
pr = np.zeros((16, 16, 3)); pa = np.zeros((16, 16))
for y in range(16):
    for x in range(16):
        u, v = x % 4, y % 4
        light = 246 - 10 * (u == 0 or v == 0) + 6 * (u == 1 and v == 1)
        pr[y, x] = [light, light, light - 6]
        pa[y, x] = 120 if (u == 0 or v == 0) else 92
save("fixture_diffuser", pr, alpha=pa)
# tubes: frame 0 full, 1 slightly dim, 2 dim w/ glowing ends, 3 nearly off
def tube(level, ends=False):
    t = np.tile(np.array([255, 255, 248], float) * level + np.array([0, 0, 0]), (16, 16, 1))
    t[:, :] += np.array([-4, -2, 6]) * level
    if ends:
        t[:, :2] = [190, 140, 150]; t[:, 14:] = [190, 140, 150]
    t[:, 0] = t[:, 0] * 0.7; t[:, 15] = t[:, 15] * 0.7    # electrodes
    return t
tubes = [tube(1.0), tube(0.86), tube(0.42, ends=True), tube(0.25, ends=True)]
save("fixture_tube", [tube(1.0), tube(0.97)], {"frametime": 2, "interpolate": True})
# irregular flicker: long steady stretches, a stutter, a double dip, a near-dropout, uneven gaps
seq = [(0, 140), (1, 2), (0, 3), (2, 2), (0, 37), (1, 1), (0, 210), (3, 3), (2, 2), (3, 1), (1, 2), (0, 65),
       (2, 1), (0, 4), (2, 1), (0, 300), (1, 3), (0, 18), (3, 6), (2, 3), (0, 90)]
save("fixture_tube_flicker", tubes, {"frames": [{"index": i, "time": t} for i, t in seq]})

# ------------------------------------------------------------------ Level 2 metals (16px)
def rusty(base, rust_amt, seed, grime=0.0):
    r = np.random.default_rng(seed)
    a = np.tile(np.array(base, float), (16, 16, 1))
    n = 0.7 * pnoise(16, 16, (4, 4), 1.0, seed) + 0.7 * pnoise(16, 16, (8, 8), 1.0, seed + 1)
    rust = np.clip((n + rust_amt - 0.1) * 1.4, 0, 1)
    a = a * (1 - rust[..., None]) + np.array([132, 66, 30]) * rust[..., None]
    deep = np.clip((n + rust_amt - 0.55) * 3, 0, 1)
    a = a * (1 - deep[..., None]) + np.array([88, 42, 22]) * deep[..., None]
    a += r.normal(0, 5, (16, 16))[..., None]
    pits = r.random((16, 16)) < 0.06
    a[pits] *= 0.65
    if grime:
        a *= 1 - grime * np.clip(pnoise(16, 16, (2, 2), 1.0, seed + 2) + 0.4, 0, 1)[..., None]
    return a
pipe = rusty([92, 96, 98], -0.02, 10, grime=0.25)
save("pipe", pipe)
wetp = rusty([70, 74, 78], 0.05, 11, grime=0.2) * 0.85
wetp[10:, :] *= 0.8
wetp += (np.random.default_rng(5).random((16, 16)) < 0.05)[..., None] * 70   # wet highlights
save("pipe_wet", wetp)
save("flange", rusty([64, 66, 68], -0.05, 12, grime=0.3))
bolt = rusty([150, 150, 142], -0.45, 13)
bolt[::5, :] *= 0.8
save("bolt", bolt)
wheel = rusty([168, 34, 28], -0.55, 14)
chips = pnoise(16, 16, (8, 8), 1.0, 15) > 0.55
wheel[chips] = rusty([80, 80, 82], 0.0, 16)[chips]
save("valve_wheel", wheel)
brass = rusty([176, 140, 70], -0.6, 17, grime=0.35)
save("brass", brass)
# gauge dial: brass bezel corners, white face, ticks, red needle at ~ 2 o'clock, small black hub
g = np.tile(brass.mean(axis=(0, 1)), (16, 16, 1)) + np.random.default_rng(3).normal(0, 6, (16, 16))[..., None]
yy, xx = np.mgrid[0:16, 0:16] + 0.5
d = np.hypot(xx - 8, yy - 8)
face = d < 6.6
g[face] = [228, 224, 206]
g[(d >= 6.6) & (d < 7.4)] = [120, 96, 50]
ang = np.degrees(np.arctan2(xx - 8, 8 - yy))      # 0 = up, clockwise
for k in range(11):
    ta = math.radians(-135 + 27 * k)
    for s_ in (5.2, 5.9):
        g[int(8 - s_ * math.cos(ta)), int(8 + s_ * math.sin(ta))] = [40, 40, 40]
red = face & (d > 4.6) & (ang > 80) & (ang < 136)       # red zone
g[red & (d > 5.4)] = [190, 40, 30]
na = math.radians(52)
for s in np.linspace(0, 5.6, 40):
    px, py = 8 + s * math.sin(na), 8 - s * math.cos(na)
    g[int(py), int(px)] = [200, 30, 25]
g[7:9, 7:9] = [30, 30, 30]
g *= 1 - 0.18 * np.clip(pnoise(16, 16, (2, 2), 1.0, 30) + 0.3, 0, 1)[..., None] * face[..., None]   # grimy glass
save("gauge_face", g)

# drip: droplet swells under the joint, lets go, falls and stretches, gone; then a pause
frames, alphas = [], []
def drip_frame(y0, size, stretch):
    f = np.zeros((16, 16, 3)); a = np.zeros((16, 16))
    if size <= 0: return f, a
    for y in range(16):
        for x in range(16):
            dx, dy = (x + 0.5 - 8) / max(size, 0.3), (y + 0.5 - y0) / max(size * stretch, 0.3)
            if dx * dx + dy * dy <= 1:
                f[y, x] = [150, 175, 190]; a[y, x] = 255
                if dx < -0.2 and dy < 0: f[y, x] = [225, 240, 245]
    return f, a
plan = [(0.6, 0.6, 1), (0.9, 0.8, 1), (1.2, 1.0, 1.1), (1.4, 1.2, 1.25), (1.7, 1.3, 1.4), (2.6, 1.2, 1.6),
        (4.5, 1.1, 1.9), (7.5, 1.0, 2.3), (11.5, 1.0, 2.6), (15.5, 0.9, 2.6), (0, 0, 1)]
for y0, s, st in plan:
    f, a = drip_frame(y0, s, st); frames.append(f); alphas.append(a)
times = [8, 8, 8, 8, 6, 2, 1, 1, 1, 1, 22]
save("drip", frames, {"frames": [{"index": i, "time": t} for i, t in enumerate(times)]}, alpha=alphas)

# ------------------------------------------------------------------ Level 2 concrete (32px)
def concrete(base, seed, floor=False):
    r = np.random.default_rng(seed)
    c = np.tile(np.array(base, float), (N, N, 1))
    c += (pnoise(N, N, (4, 4), 1, seed) * 9 + pnoise(N, N, (8, 8), 1, seed + 1) * 5)[..., None]
    c += r.normal(0, 4.5, (N, N))[..., None]
    pores = r.random((N, N)) < 0.018
    c[pores] -= 12
    if not floor:
        # water/rust streaks running down, tileable vertically
        for sx in r.integers(0, N, 5):
            w = r.uniform(0.8, 2.0); strength = r.uniform(8, 20)
            xs = np.arange(N)
            prof = np.exp(-((xs - sx) ** 2) / w)
            c -= (prof[None, :] * strength * (0.6 + 0.4 * pnoise(N, 1, (4, 1), 1, int(sx))[:, :1]))[..., None] * np.array([0.9, 1.0, 1.1])
        # form-tie holes (4 per block face, like poured walls)
        for hx, hy in [(8, 8), (24, 8), (8, 24), (24, 24)]:
            c[hy - 1:hy + 1, hx - 1:hx + 1] = [58, 58, 56]
            c[hy - 2, hx - 1:hx + 1] -= 18
        # board-form seam
        c[15, :] -= 12; c[16, :] += 6
    else:
        oil = np.clip(pnoise(N, N, (3, 3), 1, seed + 5) * 2 - 0.4, 0, 1)
        c = c * (1 - 0.35 * oil[..., None])
        crack = np.zeros((N, N), bool)
        x = 3.0
        for y in range(N):
            x += r.normal(0, 0.8); crack[y, int(x) % N] = True
        c[crack] -= 30
    return c
save("concrete", concrete([128, 126, 118], 40))
save("concrete_floor", concrete([104, 102, 96], 41, floor=True))
