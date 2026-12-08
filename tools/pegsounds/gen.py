"""Peg leg footfalls, made from scratch (no samples): a hollow wooden knock as the peg's iron-shod tip lands, the post
ringing briefly like a short wooden tube, a dull thump into the floor and a faint creak of the leather cuff.

Usage: python3 tools/pegsounds/gen.py   writes step1..4.ogg into src/main/resources/assets/backrooms/sounds/player/peg/

Each file is normalised to the same peak; how loud it plays is set in sounds.json and in PegLeg.
Needs numpy, scipy and ffmpeg with libvorbis.
"""
import os
import subprocess
import tempfile
import wave

import numpy as np
from scipy.signal import butter, sosfilt

RATE = 44100
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds/player/peg')


def band(x, lo=None, hi=None, order=4):
    if lo and hi:
        sos = butter(order, [lo, hi], 'bandpass', fs=RATE, output='sos')
    elif lo:
        sos = butter(order, lo, 'highpass', fs=RATE, output='sos')
    else:
        sos = butter(order, hi, 'lowpass', fs=RATE, output='sos')
    return sosfilt(sos, x)


def t_of(n):
    return np.arange(n) / RATE


def at(total, *events):
    out = np.zeros(int(RATE * total))
    for off, sig in events:
        i = int(off * RATE)
        sig = sig[:len(out) - i]
        out[i:i + len(sig)] += sig
    return out


def knock(r, f0):
    """The post: a few inharmonic modes of a short hollow wooden tube, each dying fast (high ones fastest)."""
    n = int(0.22 * RATE)
    t = t_of(n)
    out = np.zeros(n)
    for ratio, amp, tau in ((1.0, 1.0, 0.045), (2.32, 0.55, 0.028), (3.9, 0.32, 0.016), (5.6, 0.16, 0.010)):
        f = f0 * ratio * (1 + r.uniform(-0.03, 0.03))
        out += amp * np.sin(2 * np.pi * f * t + r.uniform(0, 6.28)) * np.exp(-t / tau)
    return out * np.minimum(1, t / 0.0006)


def tick(r):
    """The tip striking: a dry click, wood on floor."""
    n = int(0.02 * RATE)
    t = t_of(n)
    return band(r.normal(size=n), 1800, 7000) * np.exp(-t / 0.0025)


def thump(r):
    """The weight going down through it: a dull low thud into the floor."""
    n = int(0.16 * RATE)
    t = t_of(n)
    f = 70 + 60 * np.exp(-t / 0.02)
    ph = 2 * np.pi * np.cumsum(f) / RATE
    return np.sin(ph) * np.minimum(1, t / 0.003) * np.exp(-t / 0.05) + 0.3 * band(r.normal(size=n), 80, 400) * np.exp(-t / 0.03)


def creak(r):
    """The leather cuff taking the load: a soft, short stick-slip creak, well under the knock."""
    n = int(0.12 * RATE)
    t = t_of(n)
    rate = r.uniform(140, 190)
    pulses = (np.sin(2 * np.pi * rate * t + 2 * np.sin(2 * np.pi * 9 * t)) > 0.92).astype(float)
    env = np.sin(np.pi * np.clip(t / 0.12, 0, 1)) ** 2
    return band(pulses * env, 500, 2500)


def step(seed):
    r = np.random.default_rng(seed)
    f0 = r.uniform(330, 420)
    x = at(0.3,
           (0.0, 0.55 * tick(r)),
           (0.0005, 0.9 * knock(r, f0)),
           (0.002, 0.8 * thump(r)),
           (0.03 + r.uniform(0, 0.02), 0.12 * creak(r)))
    x = band(x, 45, 9000, 2)
    n = x.size
    x[-int(0.03 * RATE):] *= np.linspace(1, 0, int(0.03 * RATE))
    return x / (np.abs(x).max() + 1e-12) * 0.5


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


if __name__ == '__main__':
    for i in range(1, 5):
        write_ogg(step(400 + i), os.path.join(OUT, f'step{i}.ogg'))
        print(f'step{i}.ogg')
