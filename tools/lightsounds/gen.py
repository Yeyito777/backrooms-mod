"""Sounds for the carried lights, made from scratch (no samples): the flashlight's tail switch on and off and its
battery dying, a battery going in, a glowstick snapped, the lighter's lid and wheel, and a new fluorescent tube
twisted into its fixture and striking.

Usage: python3 tools/lightsounds/gen.py   writes the .ogg files into src/main/resources/assets/backrooms/sounds/item/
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
OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds/item')
rng = np.random.default_rng(4242)


def t_of(n):
    return np.arange(n) / RATE


def band(x, lo=None, hi=None, order=4):
    if lo and hi:
        sos = butter(order, [lo, hi], 'bandpass', fs=RATE, output='sos')
    elif lo:
        sos = butter(order, lo, 'highpass', fs=RATE, output='sos')
    else:
        sos = butter(order, hi, 'lowpass', fs=RATE, output='sos')
    return sosfilt(sos, x)


def burst(sec, tau, lo=None, hi=None, attack=0.0004):
    n = int(RATE * sec)
    t = t_of(n)
    env = np.minimum(1, t / attack) * np.exp(-np.maximum(0, t - attack) / tau)
    return band(rng.normal(size=n), lo, hi) * env


def modes(sec, parts, attack=0.0003):
    n = int(RATE * sec)
    t = t_of(n)
    out = np.zeros(n)
    for f, a, tau in parts:
        out += a * np.sin(2 * np.pi * f * t + rng.uniform(0, 2 * np.pi)) * np.exp(-t / tau)
    return out * np.minimum(1, t / attack)


def at(total, *events):
    out = np.zeros(int(RATE * total))
    for off, sig in events:
        i = int(off * RATE)
        sig = sig[:len(out) - i]
        out[i:i + len(sig)] += sig
    return out


def norm(x, peak=0.6):
    return x / (np.abs(x).max() + 1e-12) * peak


def fade(x, a=0.001, b=0.02):
    x = x.copy()
    na, nb = max(1, int(a * RATE)), max(1, int(b * RATE))
    x[:na] *= np.linspace(0, 1, na)
    x[-nb:] *= np.linspace(1, 0, nb)
    return x


def click(pitch=1.0, body=1.0):
    """A rubber-booted tail switch: a muffled detent click with a low plastic thump."""
    return (burst(0.07, 0.002, 1200 * pitch, 6500 * pitch)
            + 0.8 * modes(0.07, [(1700 * pitch, 1, 0.006), (2900 * pitch, 0.5, 0.004)])
            + body * modes(0.07, [(190 * pitch, 1, 0.015), (420 * pitch, 0.5, 0.01)]))


def flashlight_on():
    return fade(norm(at(0.12, (0, 0.3 * click(1.15, 0.4)), (0.018, click(1.05)))))


def flashlight_off():
    return fade(norm(at(0.12, (0, 0.3 * click(0.95, 0.4)), (0.02, click(0.88))), 0.5))


def flashlight_die():
    """The bulb's filament sagging out: a faint electrical whine sliding down and fading, then nothing."""
    total = 0.7
    n = int(total * RATE)
    t = t_of(n)
    f = 2400 * np.exp(-t / 0.35) + 300
    phase = 2 * np.pi * np.cumsum(f) / RATE
    env = np.exp(-t / 0.22) * (1 + 0.6 * np.sign(np.sin(2 * np.pi * 23 * t)))   # stuttering as it goes
    whine = (np.sin(phase) + 0.3 * np.sin(2 * phase)) * env * 0.25
    tick = 0.5 * click(1.3, 0.2)
    return fade(norm(at(total, (0, whine), (0.0, tick), (0.16, 0.3 * tick)), 0.45), 0.001, 0.1)


def battery_insert():
    """Cap off, a cell slid in against the spring, cap screwed on: thread scrape, a hollow clunk, a twist."""
    thread = band(rng.normal(size=int(0.12 * RATE)), 1500, 7000) * (0.5 + 0.5 * np.sign(np.sin(2 * np.pi * 38 * t_of(int(0.12 * RATE)))))
    thread *= np.hanning(len(thread)) * 0.35
    slide = band(rng.normal(size=int(0.08 * RATE)), 800, 4000) * np.hanning(int(0.08 * RATE)) * 0.3
    clunk = burst(0.1, 0.006, 150, 2500) + modes(0.1, [(330, 1, 0.025), (980, 0.5, 0.012), (2300, 0.3, 0.006)])
    spring = modes(0.15, [(1850, 0.25, 0.04), (2620, 0.15, 0.03)])
    return fade(norm(at(0.55, (0, thread), (0.13, slide), (0.2, clunk), (0.2, spring), (0.34, thread * 0.8))), 0.002, 0.03)


def glowstick_crack():
    """The inner glass ampoule snapping inside the plastic: one sharp crack, a crunchy aftershock, a soft bend creak."""
    snap = burst(0.06, 0.0018, 2000, 12000) + 0.6 * modes(0.06, [(3800, 1, 0.003), (6200, 0.6, 0.002)])
    crunch = at(0.1, *[(rng.uniform(0, 0.07), 0.35 * rng.uniform(0.4, 1) * burst(0.02, 0.0009, 3000, 12000)) for _ in range(7)])
    creak = band(rng.normal(size=int(0.18 * RATE)), 300, 1400) * np.hanning(int(0.18 * RATE)) * 0.18
    return fade(norm(at(0.3, (0, creak), (0.05, snap), (0.06, crunch))), 0.003, 0.04)


def lid(pitch=1.0):
    """A metal lid: a bright clink with a short ring."""
    return at(0.12, (0, burst(0.05, 0.0015, 2500, 12000) * 0.7)) + modes(0.12, [(3150 * pitch, 1, 0.03), (4870 * pitch, 0.6, 0.02), (7400 * pitch, 0.3, 0.01)])


def wheel(sec=0.09):
    """The flint wheel dragged under a thumb: a fast ratchet of tiny scrapes, with sparks."""
    n = int(sec * RATE)
    t = t_of(n)
    teeth = (np.sin(2 * np.pi * 180 * t) > 0.6).astype(float)
    scrape = band(rng.normal(size=n), 2500, 10000) * (0.3 + teeth) * np.hanning(n)
    sparks = at(sec, *[(rng.uniform(0, sec - 0.01), burst(0.008, 0.0006, 5000, 14000)) for _ in range(5)])[:n]
    return scrape * 0.5 + sparks * 0.4


def whoosh():
    """The wick catching: a soft low rush that settles."""
    n = int(0.25 * RATE)
    t = t_of(n)
    env = np.minimum(1, t / 0.02) * np.exp(-t / 0.08)
    return band(rng.normal(size=n), 150, 1200, 2) * env * 0.8


def lighter_open():
    return fade(norm(at(0.4, (0, lid(1.0)), (0.11, wheel()), (0.17, whoosh()))), 0.001, 0.04)


def lighter_close():
    return fade(norm(at(0.15, (0, 0.5 * lid(0.85)), (0.008, burst(0.05, 0.004, 400, 3000)))), 0.001, 0.03)


def lighter_spark():
    return fade(norm(at(0.2, (0, wheel(0.11))), 0.45), 0.001, 0.03)


def tube_fit():
    """A tube seated and twisted a quarter turn, the starter ticking, then the tube striking into its hum."""
    turn = band(rng.normal(size=int(0.1 * RATE)), 1000, 5000) * np.hanning(int(0.1 * RATE)) * 0.3
    seat = burst(0.05, 0.002, 1500, 9000) + 0.8 * modes(0.05, [(2300, 1, 0.006), (3900, 0.4, 0.003)])
    tick = modes(0.03, [(2900, 1.0, 0.004), (5200, 0.6, 0.002), (1450, 0.4, 0.006)]) + burst(0.03, 0.0015, 1500, 9000) * 0.8
    n = int(0.6 * RATE)
    t = t_of(n)
    phase = 2 * np.pi * 120 * t
    hum = sum(a * np.sin(k * phase) for k, a in [(1, 1.0), (2, 0.35), (3, 0.6), (5, 0.4), (7, 0.25)])
    hum = (hum + 0.2 * band(rng.normal(size=n), 2000, 6000)) * np.minimum(1, t / 0.01) * np.exp(-t / 0.25) * 0.35
    return fade(norm(at(1.0, (0, turn), (0.1, seat), (0.3, 0.7 * tick), (0.38, 0.7 * tick), (0.44, hum))), 0.002, 0.08)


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
    'flashlight/on': flashlight_on,
    'flashlight/off': flashlight_off,
    'flashlight/die': flashlight_die,
    'battery/insert': battery_insert,
    'glowstick/crack': glowstick_crack,
    'lighter/open': lighter_open,
    'lighter/close': lighter_close,
    'lighter/spark': lighter_spark,
    'fluorescent_tube/fit': tube_fit,
}

if __name__ == '__main__':
    for name, make in SOUNDS.items():
        write_ogg(make(), os.path.join(OUT, name + '.ogg'))
        print('wrote', name)
