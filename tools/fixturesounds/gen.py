"""Level 0 fixture sounds, made from scratch (no samples): a fluorescent tube's ballast stuttering, an outlet arcing,
and a ceiling vent breathing.

Usage: python3 tools/fixturesounds/gen.py   writes the .ogg files into src/main/resources/assets/backrooms/sounds/block/

Each file is normalised to the same peak; how loud it plays is set in sounds.json and by the block that plays it.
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
OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds/block')
rng = np.random.default_rng(2026)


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


def burst(sec, tau, lo=None, hi=None, attack=0.0004):
    n = int(RATE * sec)
    t = t_of(n)
    env = np.minimum(1, t / attack) * np.exp(-np.maximum(0, t - attack) / tau)
    return band(rng.normal(size=n), lo, hi) * env


def at(total, *events):
    out = np.zeros(int(RATE * total))
    for off, sig in events:
        i = int(off * RATE)
        sig = sig[:len(out) - i]
        out[i:i + len(sig)] += sig
    return out


def norm(x, peak=0.5):
    return x / (np.abs(x).max() + 1e-12) * peak


def fade(x, a=0.002, b=0.02):
    x = x.copy()
    na, nb = int(a * RATE), int(b * RATE)
    x[:na] *= np.linspace(0, 1, na)
    x[-nb:] *= np.linspace(1, 0, nb)
    return x


def mains_buzz(sec, gates):
    """A 120 Hz magnetic buzz rich in odd harmonics, switched by gates [(start, end)] with soft 3 ms edges."""
    n = int(RATE * sec)
    t = t_of(n)
    wobble = 1 + 0.004 * np.sin(2 * np.pi * 3.1 * t)
    phase = 2 * np.pi * 120 * np.cumsum(wobble) / RATE
    buzz = sum(a * np.sin(k * phase) for k, a in [(1, 1.0), (2, 0.35), (3, 0.6), (5, 0.4), (7, 0.25), (9, 0.18), (13, 0.1)])
    buzz += 0.15 * band(rng.normal(size=n), 2000, 6000)  # the hiss of the arc in the tube
    gate = np.zeros(n)
    edge = int(0.003 * RATE)
    for s, e in gates:
        i, j = int(s * RATE), min(n, int(e * RATE))
        gate[i:j] = 1
    gate = np.convolve(gate, np.ones(edge) / edge, mode='same')
    return buzz * gate


def ballast_tick():
    """The starter's tick: a short bright click with a little metal ring."""
    n = int(0.03 * RATE)
    t = t_of(n)
    ring = sum(a * np.sin(2 * np.pi * f * t) * np.exp(-t / tau) for f, a, tau in [(2900, 1.0, 0.004), (5200, 0.6, 0.002), (1450, 0.4, 0.006)])
    return ring + burst(0.03, 0.0015, 1500, 9000) * 0.8


def flicker(gates, ticks):
    total = max(e for _, e in gates) + 0.08
    x = 0.55 * mains_buzz(total, gates)
    x += at(total, *[(s, 0.9 * ballast_tick()) for s in ticks])
    return fade(norm(x), 0.001, 0.03)


def zap(pops):
    """An outlet arcing: a few crackling pops, each a burst of bright noise with a sizzle."""
    total = max(s for s, _ in pops) + 0.12
    events = []
    for s, a in pops:
        events.append((s, a * burst(0.08, 0.006, 1800, 11000)))
        events.append((s, a * 0.5 * burst(0.05, 0.002, 400, 2000)))
    sizzle = band(rng.normal(size=int(total * RATE)), 4000, 12000) * np.exp(-t_of(int(total * RATE)) / 0.05) * 0.25
    return fade(norm(at(total, *events) + sizzle), 0.0005, 0.02)


def draft(sec, flutter):
    """Air pushed through a grille: low rumbly noise swelling in and out, with a faint flutter from the louvres."""
    n = int(sec * RATE)
    t = t_of(n)
    noise = band(rng.normal(size=n), 60, 700, order=2) + 0.25 * band(rng.normal(size=n), 700, 2500, order=2)
    env = np.sin(np.pi * np.clip(t / sec, 0, 1)) ** 1.6
    am = 1 + 0.12 * np.sin(2 * np.pi * flutter * t + rng.uniform(0, 6.28))
    return fade(norm(noise * env * am), 0.05, 0.2)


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
    'fluorescent_light/flicker1': lambda: flicker([(0.0, 0.05), (0.09, 0.14), (0.19, 0.42)], [0.0, 0.09, 0.19]),
    'fluorescent_light/flicker2': lambda: flicker([(0.0, 0.03), (0.06, 0.08), (0.15, 0.3)], [0.0, 0.06, 0.15]),
    'fluorescent_light/flicker3': lambda: flicker([(0.0, 0.12), (0.2, 0.24)], [0.0, 0.2]),
    'electrical_outlet/zap1': lambda: zap([(0.0, 1.0), (0.04, 0.5), (0.07, 0.8)]),
    'electrical_outlet/zap2': lambda: zap([(0.0, 0.7), (0.05, 1.0)]),
    'air_vent/draft1': lambda: draft(2.4, 9.0),
    'air_vent/draft2': lambda: draft(3.0, 11.5),
}

if __name__ == '__main__':
    for name, gen in SOUNDS.items():
        write_ogg(gen(), os.path.join(OUT, name + '.ogg'))
        print('wrote', name)
