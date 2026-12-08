"""Level 0 exit sounds, made from scratch: the thin wall's warble, falling through it, and a keycard unlocking a door.

Usage: python3 tools/exitsounds/gen.py   (writes src/main/resources/assets/backrooms/sounds/block/{thin_wall,locked_door}/*.ogg,
prints each file's integrated loudness). Needs numpy, scipy and ffmpeg with libvorbis.
"""
import os, subprocess, tempfile, wave
import numpy as np
from scipy.signal import butter, sosfilt

RATE = 44100
OUT = os.path.join(os.path.dirname(__file__), '../../src/main/resources/assets/backrooms/sounds/block')
rng = np.random.default_rng(11)


def t_(sec):
    return np.arange(int(RATE * sec)) / RATE


def band(x, lo, hi, order=4):
    return sosfilt(butter(order, [lo, hi], 'band', fs=RATE, output='sos'), x)


def low(x, hi, order=4):
    return sosfilt(butter(order, hi, 'low', fs=RATE, output='sos'), x)


def env(n, attack, release):
    e = np.ones(n)
    a, r = int(attack * RATE), int(release * RATE)
    e[:a] = np.linspace(0, 1, a) ** 2
    e[n - r:] *= np.linspace(1, 0, r) ** 2
    return e


def warble(seed):
    """The Lobby's hum gone wrong: the 120 Hz stack bent by a slow wow, beating against itself, under a breathy hiss."""
    r = np.random.default_rng(seed)
    t = t_(2.6)
    wow = 0.06 * np.sin(2 * np.pi * (0.9 + r.uniform(0, 0.4)) * t) + 0.02 * np.sin(2 * np.pi * 5.5 * t)
    phase = 2 * np.pi * np.cumsum(120 * (1 + wow)) / RATE
    sig = sum(a * np.sin(k * phase + r.uniform(0, 6)) for k, a in [(1, 1), (2, 0.6), (3, 0.45), (5, 0.2), (7, 0.1)])
    sig += 0.7 * np.sin(2 * np.pi * np.cumsum(np.full(len(t), 117.0 + r.uniform(-1, 1))) / RATE)  # the beat
    sig += 0.35 * band(r.normal(size=len(t)), 300, 1400) * (0.5 + 0.5 * np.sin(2 * np.pi * 0.7 * t))
    return sig * env(len(t), 0.6, 1.0)


def noclip():
    """Through the wall: a pressure drop (falling sub tone), a reversed paper swell, a soft hollow thump."""
    t = t_(1.6)
    sub = np.sin(2 * np.pi * np.cumsum(np.linspace(90, 30, len(t))) / RATE) * np.exp(-t * 1.6)
    swell = band(rng.normal(size=len(t)), 500, 4000) * np.clip(t / 0.5, 0, 1) ** 3 * (t < 0.55)
    thump_t = np.clip(t - 0.55, 0, None)
    thump = low(rng.normal(size=len(t)), 200) * np.exp(-thump_t * 18) * (t >= 0.55) * 4
    sig = 0.9 * sub + 0.5 * swell + thump
    return sig * env(len(t), 0.01, 0.4)


def unlock():
    """A card reader's two-tone chirp, then the bolt drawing back with a metallic clack."""
    t = t_(0.9)
    beep = np.zeros(len(t))
    for start, f in [(0.0, 1760), (0.09, 2350)]:
        m = (t >= start) & (t < start + 0.08)
        beep[m] = np.sign(np.sin(2 * np.pi * f * t[m])) * 0.25
    beep = low(beep, 6000)
    bt = np.clip(t - 0.3, 0, None)
    clack = band(rng.normal(size=len(t)), 1200, 6000) * np.exp(-bt * 60) * (t >= 0.3)
    ring = np.sin(2 * np.pi * 820 * bt) * np.exp(-bt * 22) * (t >= 0.3) * 0.4
    slide = band(rng.normal(size=len(t)), 400, 2500) * ((t > 0.33) & (t < 0.5)) * 0.25
    return beep + clack + ring + slide


def write_ogg(x, path, peak=0.7):
    x = x / np.abs(x).max() * peak
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with tempfile.NamedTemporaryFile(suffix='.wav') as f:
        with wave.open(f.name, 'wb') as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(RATE)
            w.writeframes((x * 32767).astype('<i2').tobytes())
        subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', f.name, '-c:a', 'libvorbis', '-q:a', '5', '-fflags', '+bitexact',
                        '-flags:a', '+bitexact', path], check=True)
    r = subprocess.run(['ffmpeg', '-hide_banner', '-i', path, '-af', 'ebur128', '-f', 'null', '-'], capture_output=True, text=True)
    lufs = [l for l in r.stderr.splitlines() if l.strip().startswith('I:')]
    print(os.path.relpath(path), lufs[-1].strip() if lufs else '')


for i in range(3):
    write_ogg(warble(100 + i), f'{OUT}/thin_wall/warble{i + 1}.ogg', 0.55)
write_ogg(noclip(), f'{OUT}/thin_wall/noclip.ogg', 0.8)
write_ogg(unlock(), f'{OUT}/locked_door/unlock.ogg', 0.6)
