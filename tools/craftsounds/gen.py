"""Sounds for Level 0's crafted things, made from scratch (no samples): chalk scraping a mark on a wall, and the
can alarm going off (empty tin cans knocking together on a line).

Usage: python3 tools/craftsounds/gen.py   writes .ogg files into src/main/resources/assets/backrooms/sounds/
Needs numpy, scipy and ffmpeg with libvorbis. Each file is normalised; how loud it plays is in sounds.json / code.
"""
import os
import subprocess
import tempfile
import wave

import numpy as np
from scipy.signal import butter, sosfilt

RATE = 44100
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds')


def band(x, lo=None, hi=None, order=4):
    if lo and hi:
        sos = butter(order, [lo, hi], 'bandpass', fs=RATE, output='sos')
    elif lo:
        sos = butter(order, lo, 'highpass', fs=RATE, output='sos')
    else:
        sos = butter(order, hi, 'lowpass', fs=RATE, output='sos')
    return sosfilt(sos, x)


def norm(x, peak=0.8):
    return x / (np.max(np.abs(x)) + 1e-9) * peak


def fade(x, a, b):
    n = len(x)
    env = np.ones(n)
    na, nb = int(a * RATE), int(b * RATE)
    if na: env[:na] = np.linspace(0, 1, na)
    if nb: env[-nb:] = np.linspace(1, 0, nb)
    return x * env


def chalk(seed):
    """Two or three strokes: rough broadband scraping with a squeaky band, each a short swell."""
    rng = np.random.default_rng(seed)
    out = np.zeros(int(0.55 * RATE))
    t0 = 0.0
    for k in range(rng.integers(2, 4)):
        d = rng.uniform(0.09, 0.16)
        n = int(d * RATE)
        noise = rng.normal(size=n)
        grit = band(noise, 1800, 7000) * (0.6 + 0.4 * (rng.random(n) < 0.3))   # grainy, uneven contact
        squeak_f = rng.uniform(2300, 3200)
        t = np.arange(n) / RATE
        squeak = np.sin(2 * np.pi * (squeak_f + 300 * np.sin(2 * np.pi * 9 * t)) * t) * 0.12
        env = np.sin(np.pi * np.linspace(0, 1, n)) ** 0.7
        s = (grit + squeak) * env
        i = int(t0 * RATE)
        out[i:i + n] += s[:len(out) - i]
        t0 += d + rng.uniform(0.03, 0.07)
    return fade(norm(out, 0.7), 0.002, 0.03)


def clank(rng, n):
    """One tin can knock: a few inharmonic thin-metal partials, fast decay, plus a tick."""
    t = np.arange(n) / RATE
    x = np.zeros(n)
    base = rng.uniform(900, 1500)
    for ratio, amp, tau in ((1.0, 1.0, 0.05), (2.31, 0.7, 0.035), (3.7, 0.5, 0.025), (5.2, 0.35, 0.018), (0.53, 0.4, 0.07)):
        f = base * ratio * rng.uniform(0.97, 1.03)
        x += amp * np.sin(2 * np.pi * f * t + rng.uniform(0, 6.28)) * np.exp(-t / tau)
    tick = band(rng.normal(size=n), 3000, 9000) * np.exp(-t / 0.004)
    return x + tick * 0.8


def rattle(seed):
    """The cans knock against each other and the floor: a burst of clanks that thins out over ~1.2 s."""
    rng = np.random.default_rng(seed)
    out = np.zeros(int(1.4 * RATE))
    t = 0.0
    while t < 1.15:
        n = int(0.12 * RATE)
        i = int(t * RATE)
        amp = rng.uniform(0.4, 1.0) * np.exp(-t / 0.6)
        c = clank(rng, n) * amp
        out[i:i + n] += c[:len(out) - i]
        t += rng.exponential(0.035 + t * 0.08)
    scrape = band(rng.normal(size=len(out)), 400, 2500) * np.exp(-np.arange(len(out)) / RATE / 0.35) * 0.08
    return fade(norm(out + scrape, 0.85), 0.001, 0.15)


def write_ogg(x, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    pcm = (np.clip(x, -1, 1) * 32767).astype('<i2')
    with tempfile.NamedTemporaryFile(suffix='.wav') as f:
        with wave.open(f.name, 'wb') as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(RATE)
            w.writeframes(pcm.tobytes())
        subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', f.name, '-c:a', 'libvorbis', '-q:a', '4', '-fflags', '+bitexact',
                        '-flags:a', '+bitexact', '-map_metadata', '-1', path], check=True)


SOUNDS = {
    'item/chalk/draw1': lambda: chalk(1), 'item/chalk/draw2': lambda: chalk(2), 'item/chalk/draw3': lambda: chalk(3),
    'block/can_alarm/rattle1': lambda: rattle(11), 'block/can_alarm/rattle2': lambda: rattle(12), 'block/can_alarm/rattle3': lambda: rattle(13),
}

if __name__ == '__main__':
    for name, make in SOUNDS.items():
        write_ogg(make(), os.path.join(OUT, name + '.ogg'))
        print('wrote', name)
