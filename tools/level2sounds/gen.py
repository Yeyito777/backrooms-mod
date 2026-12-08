#!/usr/bin/env python3
"""Level 2's sounds, made from scratch (numpy/scipy -> wav -> ogg via ffmpeg). Regenerate: python3 tools/level2sounds/gen.py

ambient/level_2_rumble: a seamless 12 s loop (boiler drone, a pump's slow beat, pipe hum); every component repeats a
whole number of times. ambient/level_2/clank1-4: pipes knocking somewhere. block/cracked_joint: hiss (the 1 s warning)
and jet (3 s of steam); patch. block/valve_wheel: turn (squeal and clunk), stuck. block/pressure_door: move, thud.
block/boiler: rumble (the directional signpost), roar (the cage's latch blows).
"""
import os, subprocess, tempfile, wave
import numpy as np
from scipy import signal

RATE = 44100
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../src/main/resources/assets/backrooms/sounds")
rng = np.random.default_rng(22)


def write(path, sig, peak=0.8):
    sig = np.asarray(sig, float)
    sig = sig / max(1e-9, np.abs(sig).max()) * peak
    full = os.path.join(OUT, path + ".ogg")
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as tmp:
        with wave.open(tmp.name, "wb") as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(RATE)
            w.writeframes((sig * 32767).astype("<i2").tobytes())
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", tmp.name, "-c:a", "libvorbis", "-q:a", "4", full], check=True)
    os.unlink(tmp.name)


def t_of(sec):
    return np.arange(int(RATE * sec)) / RATE


def noise(sec):
    return rng.normal(size=int(RATE * sec))


def band(x, lo, hi, order=4):
    sos = signal.butter(order, [lo, hi], btype="band", fs=RATE, output="sos")
    return signal.sosfilt(sos, x)


def low(x, f, order=4):
    return signal.sosfilt(signal.butter(order, f, btype="low", fs=RATE, output="sos"), x)


def high(x, f, order=4):
    return signal.sosfilt(signal.butter(order, f, btype="high", fs=RATE, output="sos"), x)


def env(n, attack, release, sustain_shape=None):
    e = np.ones(n)
    a, r = int(attack * RATE), int(release * RATE)
    if a:
        e[:a] = np.linspace(0, 1, a)
    if r:
        e[-r:] *= np.linspace(1, 0, r) ** 2
    return e


def periodic_noise(n, lo, hi):
    f = np.fft.rfftfreq(n, 1 / RATE)
    spec = np.zeros(len(f), complex)
    b = (f > lo) & (f < hi)
    spec[b] = rng.normal(size=b.sum()) + 1j * rng.normal(size=b.sum())
    x = np.fft.irfft(spec, n)
    return x / np.abs(x).max()


# ---- ambient loop: 12 s
n = RATE * 12
t = np.arange(n) / RATE
drone = sum(a * np.sin(2 * np.pi * f * t + rng.uniform(0, 6)) for f, a in [(36.5, 1.0), (73, 0.5), (109.5, 0.25), (55, 0.35), (146, 0.08)])
rumble = periodic_noise(n, 20, 160) * 0.9
beat = np.clip(np.sin(2 * np.pi * (9 / 12) * t), 0, None) ** 8  # a pump stroke, 9 per loop
thump = periodic_noise(n, 40, 220) * beat * 0.9
hiss = periodic_noise(n, 2500, 7000) * 0.05 * (1 + 0.5 * np.sin(2 * np.pi * (2 / 12) * t))
hum = 0.06 * np.sin(2 * np.pi * 240 * t) * (1 + 0.3 * np.sin(2 * np.pi * (3 / 12) * t))
loop = 0.55 * drone / np.abs(drone).max() + rumble + thump + hiss + hum
write("ambient/level_2_rumble", loop, 0.7)


# ---- clanks: inharmonic pipe ring + click
def clank(seed, base, dur, knocks):
    r = np.random.default_rng(seed)
    tt = t_of(dur)
    out = np.zeros(len(tt))
    for k in range(knocks):
        start = int(r.uniform(0, 0.25) * RATE) if k else 0
        tk = tt[: len(tt) - start]
        ring = sum(np.sin(2 * np.pi * base * m * r.uniform(0.98, 1.02) * tk) * np.exp(-tk * r.uniform(5, 14)) * a
                   for m, a in [(1, 1.0), (2.76, 0.6), (5.4, 0.35), (8.93, 0.2)])
        click = high(r.normal(size=len(tk)), 1500) * np.exp(-tk * 120)
        out[start:] += (ring + 0.6 * click) * r.uniform(0.5, 1)
    return low(out, 5000)


for i, (seed, base, knocks) in enumerate([(1, 180, 1), (2, 240, 2), (3, 130, 3), (4, 310, 1)], 1):
    write(f"ambient/level_2/clank{i}", clank(seed, base, 1.6, knocks), 0.7)


# ---- cracked joint
def hiss_sound(seed):
    r = np.random.default_rng(seed)
    tt = t_of(1.0)
    x = high(r.normal(size=len(tt)), 2200)
    x = band(x, 2200, 9000)
    e = (tt / 1.0) ** 1.5 * (1 + 0.25 * np.sin(2 * np.pi * 23 * tt) * tt)
    sputter = 1 + 0.5 * (r.random(len(tt)) < 0.004).astype(float).cumsum() % 2
    return x * e * sputter


write("block/cracked_joint/hiss1", hiss_sound(10), 0.6)
write("block/cracked_joint/hiss2", hiss_sound(11), 0.6)


def jet_sound(seed):
    r = np.random.default_rng(seed)
    tt = t_of(3.0)
    x = r.normal(size=len(tt))
    roar = band(x, 300, 9000, 2) + 0.6 * band(x, 1800, 5000)
    flutter = 1 + 0.18 * np.sin(2 * np.pi * r.uniform(9, 14) * tt) + 0.1 * low(r.normal(size=len(tt)), 8) * 20
    e = np.minimum(1, tt / 0.04) * np.where(tt > 2.6, np.clip((3.0 - tt) / 0.4, 0, 1), 1)
    return roar * flutter * e


write("block/cracked_joint/jet1", jet_sound(20), 0.85)
write("block/cracked_joint/jet2", jet_sound(21), 0.85)
tt = t_of(0.9)
rip = band(rng.normal(size=len(tt)), 800, 6000) * (np.sin(2 * np.pi * 38 * tt) > 0.2) * np.where(tt < 0.5, 1, 0)
tap = np.zeros(len(tt))
s0 = int(0.55 * RATE)
c = clank(30, 420, 0.9 - 0.55, 1)
tap[s0:s0 + len(c)] = c[: len(tap) - s0]
write("block/cracked_joint/patch1", rip * 0.6 + tap, 0.7)


# ---- valve
def squeal(seed, dur):
    r = np.random.default_rng(seed)
    tt = t_of(dur)
    f = 620 + 160 * np.sin(2 * np.pi * 0.7 * tt) + 40 * low(r.normal(size=len(tt)), 6) * 30
    ph = 2 * np.pi * np.cumsum(f) / RATE
    stick = (np.sin(2 * np.pi * 17 * tt + 3 * np.sin(2 * np.pi * 3 * tt)) > 0.1).astype(float)
    stick = low(stick, 60)
    tone = (np.sin(ph) + 0.4 * np.sin(2 * ph) + 0.2 * np.sin(3.1 * ph)) * stick
    grind = band(r.normal(size=len(tt)), 200, 1800) * 0.4 * stick
    out = (tone * 0.5 + grind) * env(len(tt), 0.05, 0.2)
    clunk = clank(seed + 5, 150, 0.8, 1)
    whoosh = band(r.normal(size=int(0.8 * RATE)), 600, 6000) * np.linspace(1, 0, int(0.8 * RATE)) ** 2 * 0.5
    total = np.zeros(len(tt) + int(0.8 * RATE))
    total[: len(tt)] += out
    total[len(tt) - 1000: len(tt) - 1000 + len(clunk)] += clunk[: len(total) - len(tt) + 1000] * 1.2
    total[len(tt):] += whoosh
    return total


write("block/valve_wheel/turn1", squeal(40, 1.1), 0.75)
write("block/valve_wheel/turn2", squeal(41, 0.9), 0.75)
write("block/valve_wheel/stuck1", clank(42, 160, 0.5, 2) + 0.4 * band(rng.normal(size=int(0.5 * RATE)), 150, 900) * np.exp(-t_of(0.5) * 8), 0.6)


# ---- pressure door
def door_move(seed):
    r = np.random.default_rng(seed)
    tt = t_of(0.55)
    motor = np.sin(2 * np.pi * 82 * tt) + 0.5 * np.sin(2 * np.pi * 164 * tt)
    grind = band(r.normal(size=len(tt)), 120, 1400) * (1 + 0.6 * np.sin(2 * np.pi * 31 * tt))
    hissp = band(r.normal(size=len(tt)), 2500, 8000) * 0.3
    return (0.5 * motor + grind + hissp) * env(len(tt), 0.03, 0.15)


write("block/pressure_door/move1", door_move(50), 0.7)
write("block/pressure_door/move2", door_move(51), 0.7)
tt = t_of(1.2)
thud = low(rng.normal(size=len(tt)), 180) * np.exp(-tt * 7) * 3 + np.sin(2 * np.pi * 48 * tt) * np.exp(-tt * 5)
thud += clank(52, 95, 1.2, 1) * 0.4 + band(rng.normal(size=len(tt)), 2000, 7000) * np.exp(-tt * 3) * 0.25
write("block/pressure_door/thud1", thud, 0.85)


# ---- boiler
def boiler_rumble(seed):
    r = np.random.default_rng(seed)
    tt = t_of(4.0)
    x = low(r.normal(size=len(tt)), 140) * 3
    drone = np.sin(2 * np.pi * 31 * tt) + 0.6 * np.sin(2 * np.pi * 62 * tt) + 0.3 * np.sin(2 * np.pi * 93 * tt)
    whump = np.clip(np.sin(2 * np.pi * 0.5 * tt - 1.2), 0, None) ** 6
    roarish = band(r.normal(size=len(tt)), 150, 900) * whump
    e = np.minimum(1, tt / 0.6) * np.minimum(1, (4.0 - tt) / 0.8)
    return (x + drone * 0.8 + roarish * 1.2) * e


write("block/boiler/rumble1", boiler_rumble(60), 0.8)
write("block/boiler/rumble2", boiler_rumble(61), 0.8)
tt = t_of(3.5)
blast = band(rng.normal(size=len(tt)), 250, 9000, 2) * np.minimum(1, tt / 0.02) * np.exp(-tt * 0.9)
deep = low(rng.normal(size=len(tt)), 120) * 3 * np.exp(-tt * 0.6)
ck = clank(62, 220, 1.0, 2)
roar = blast + deep + np.concatenate([ck, np.zeros(len(tt) - len(ck))]) * 0.8
write("block/boiler/roar1", roar, 0.9)
print("level 2 sounds written")
