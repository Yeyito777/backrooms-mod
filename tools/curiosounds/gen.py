"""Sounds for the curios, made from scratch (no samples): the Stopped Clock's ticking that stops and resumes, the
Walkie-Talkie's static (a faint loop and a broken, crackling one for when something is near), faint hiss bursts,
garbled radio "voices", and the press-to-talk key chirp.

Usage: python3 tools/curiosounds/gen.py   writes .ogg files into src/main/resources/assets/backrooms/sounds/item/
Needs numpy, scipy and ffmpeg with libvorbis. Each file is normalised; how loud it plays is in sounds.json / code.
"""
import os
import subprocess
import tempfile
import wave

import numpy as np
from scipy.signal import butter, sosfilt, lfilter

RATE = 44100
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds/item')
rng = np.random.default_rng(333)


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


def norm(x, peak=0.6):
    return x / (np.abs(x).max() + 1e-12) * peak


def fade(x, a=0.003, b=0.03):
    x = x.copy()
    na, nb = max(1, int(a * RATE)), max(1, int(b * RATE))
    x[:na] *= np.linspace(0, 1, na)
    x[-nb:] *= np.linspace(1, 0, nb)
    return x


def loopable(x, cross=0.25):
    """Crossfade the tail into the head so the file loops without a seam."""
    n = int(cross * RATE)
    head, body, tail = x[:n], x[n:-n], x[-n:]
    w = np.linspace(0, 1, n)
    return np.concatenate([tail * (1 - w) + head * w, body])


# ---------- the clock ----------

def tick(strength=1.0, tone=1.0):
    """A small escapement tick: a hard click and a short brass ring."""
    n = int(0.09 * RATE)
    t = t_of(n)
    click = band(rng.normal(size=n), 2500 * tone, 7000) * np.exp(-t / 0.0025)
    ring = (np.sin(2 * np.pi * 1850 * tone * t) + 0.5 * np.sin(2 * np.pi * 3120 * tone * t)) * np.exp(-t / 0.012) * 0.35
    body = np.sin(2 * np.pi * 420 * t) * np.exp(-t / 0.02) * 0.25
    return (click + ring + body) * strength


def swell(sec, f0=42):
    n = int(sec * RATE)
    t = t_of(n)
    env = np.sin(np.pi * np.clip(t / sec, 0, 1)) ** 1.5
    sub = np.sin(2 * np.pi * (f0 + 3 * np.sin(2 * np.pi * 0.3 * t)) * t)
    air = band(rng.normal(size=n), 80, 400) * 0.35
    return (sub + air) * env


def stop():
    """Ticks slow and stop; a low pressure swells in and drops away into silence."""
    ticks, t = [], 0.0
    for gap, s in [(0.0, 1.0), (0.5, 0.95), (0.56, 0.9), (0.68, 0.85), (0.9, 0.8), (1.3, 0.45)]:
        t += gap
        ticks.append((t, tick(s, 1.0 - 0.02 * len(ticks))))
    n = int(2.6 * RATE)
    tt = t_of(n)
    inhale = band(rng.normal(size=n), 300, 2500) * (tt / 2.6) ** 3 * 0.25
    inhale[int(2.5 * RATE):] *= np.linspace(1, 0, n - int(2.5 * RATE))
    boom_n = int(2.4 * RATE)
    bt = t_of(boom_n)
    boom = (np.sin(2 * np.pi * (55 - 18 * np.minimum(1, bt / 0.6)) * bt) * np.exp(-bt / 0.7)
            + band(rng.normal(size=boom_n), 30, 160) * np.exp(-bt / 0.35) * 0.6)
    x = at(6.0, *ticks, (0.6, inhale), (t + 0.12, boom * 1.3), (1.2, swell(2.8) * 0.35))
    return fade(norm(x, 0.8), 0.002, 0.5)


def resume():
    """A low breath out as the pressure lets go, then the ticking picks up again."""
    n = int(0.9 * RATE)
    t = t_of(n)
    exhale = band(rng.normal(size=n), 200, 1800) * np.exp(-t / 0.25) * np.minimum(1, t / 0.05) * 0.5
    drop = np.sin(2 * np.pi * (35 + 25 * np.exp(-t / 0.2)) * t) * np.exp(-t / 0.4) * 0.7
    ticks = [(0.55 + 0.5 * i, tick(0.7 + 0.08 * i)) for i in range(5)]
    x = at(3.2, (0.0, exhale + drop), *ticks)
    return fade(norm(x, 0.7), 0.002, 0.2)


# ---------- the radio ----------

def radio(x):
    """A cheap speaker: band-limited, a little clipped."""
    y = band(x, 320, 3400)
    return np.tanh(y * 2.2) / 2.2


def static(sec=4.0):
    n = int(sec * RATE)
    t = t_of(n)
    hiss = radio(rng.normal(size=n))
    drift = lfilter([0.0004], [1, -0.9996], rng.normal(size=n))   # slow, irregular swell, no motorboat
    flutter = 0.85 + 0.15 * drift / (np.abs(drift).max() + 1e-12)
    pops = np.zeros(n)
    for _ in range(int(sec * 9)):
        i = rng.integers(0, n - 400)
        pops[i:i + 300] += rng.normal(size=300) * np.exp(-np.arange(300) / 40) * rng.uniform(0.5, 2.5)
    x = hiss * flutter + band(pops, 800, 5000) * 0.6
    return norm(loopable(x), 0.5)


def crackle(sec=3.0):
    """Static breaking up: gated dropouts, heavy crackle, a squelch whine sliding underneath."""
    n = int(sec * RATE)
    t = t_of(n)
    base = radio(rng.normal(size=n)) * 1.4
    gate = np.ones(n)
    i = 0
    while i < n:
        seg = int(rng.uniform(0.02, 0.18) * RATE)
        gate[i:i + seg] = rng.choice([1.0, 0.15, 0.0, 1.3], p=[0.5, 0.2, 0.15, 0.15])
        i += seg
    gate = lfilter([0.02], [1, -0.98], gate)
    pops = np.zeros(n)
    for _ in range(int(sec * 40)):
        j = rng.integers(0, n - 600)
        pops[j:j + 500] += rng.normal(size=500) * np.exp(-np.arange(500) / 60) * rng.uniform(1, 4)
    whine = np.sin(2 * np.pi * np.cumsum(1400 + 500 * np.sin(2 * np.pi * 0.7 * t) + 200 * rng.normal(size=n) * 0) / RATE) * 0.12
    x = base * gate + band(pops, 600, 6000) + whine * (0.5 + 0.5 * np.sin(2 * np.pi * 1.1 * t))
    q = 0.08                                         # bit-crush: a cheap radio's grit
    x = np.round(np.tanh(x) / q) * q
    return norm(loopable(x), 0.6)


def hiss_burst(seed):
    r = np.random.default_rng(seed)
    sec = r.uniform(0.7, 1.4)
    n = int(sec * RATE)
    t = t_of(n)
    env = np.sin(np.pi * t / sec) ** 0.6
    x = radio(r.normal(size=n)) * env * (0.8 + 0.2 * np.sin(2 * np.pi * r.uniform(4, 9) * t))
    return fade(norm(x, 0.4), 0.02, 0.1)


FORMANTS = {  # vowel -> (F1, F2, F3)
    'a': (730, 1090, 2440), 'e': (530, 1840, 2480), 'i': (270, 2290, 3010),
    'o': (570, 840, 2410), 'u': (300, 870, 2240), 'ə': (500, 1500, 2500),
}


def resonator(x, f, bw):
    r = np.exp(-np.pi * bw / RATE)
    c = 2 * r * np.cos(2 * np.pi * f / RATE)
    return lfilter([1 - r], [1, -c, r * r], x)


def voice(seed):
    """Not words: a glottal buzz through moving vowel formants, chopped into syllables and drowned in the radio."""
    r = np.random.default_rng(seed)
    sec = r.uniform(1.6, 2.8)
    n = int(sec * RATE)
    t = t_of(n)
    f0 = r.uniform(95, 150) * (1 + 0.08 * np.sin(2 * np.pi * r.uniform(0.5, 1.5) * t)) * (1 + 0.01 * r.normal(size=n))
    phase = np.cumsum(f0) / RATE
    buzz = (phase % 1.0) * 2 - 1
    buzz = buzz - lfilter([1], [1, -0.97], buzz) * 0.03
    out = np.zeros(n)
    i = 0
    while i < n:
        seg = int(r.uniform(0.08, 0.2) * RATE)
        v = FORMANTS[r.choice(list(FORMANTS))]
        piece = buzz[i:i + seg]
        y = sum(resonator(piece, f * r.uniform(0.9, 1.1), 90 + 40 * k) * (1.0 / (k + 1)) for k, f in enumerate(v))
        env = np.sin(np.pi * np.arange(len(piece)) / len(piece)) ** 0.5
        if r.random() < 0.2:
            env *= 0.1                                # a gap between "words"
        out[i:i + seg] = y * env
        i += seg
    out = out / (np.abs(out).max() + 1e-12)
    ring = np.sin(2 * np.pi * r.uniform(30, 60) * t)  # ring-mod warble: the voice is wrong
    x = radio(out * (0.7 + 0.3 * ring)) * 1.0 + radio(r.normal(size=n)) * 0.35
    drop = np.ones(n)
    for _ in range(int(sec * 3)):
        j = r.integers(0, n - 4000)
        drop[j:j + r.integers(800, 4000)] = 0.1
    x = x * lfilter([0.05], [1, -0.95], drop)
    q = 0.1
    x = np.round(x / q) * q
    return fade(norm(x, 0.55), 0.01, 0.15)


def key():
    """Press to talk: the button's click, a squelch tail and a two-tone chirp."""
    click = at(0.05, (0, band(rng.normal(size=600), 1500, 8000) * np.exp(-np.arange(600) / 60)))
    n1, n2 = int(0.07 * RATE), int(0.09 * RATE)
    c1 = np.sin(2 * np.pi * 1250 * t_of(n1)) * 0.5
    c2 = np.sin(2 * np.pi * 1650 * t_of(n2)) * 0.5
    sq = radio(rng.normal(size=int(0.25 * RATE))) * np.exp(-t_of(int(0.25 * RATE)) / 0.06) * 0.6
    x = at(0.6, (0, click), (0.04, sq), (0.12, fade(c1, 0.004, 0.01)), (0.2, fade(c2, 0.004, 0.02)))
    return fade(norm(radio(x) + click[:1] * 0, 0.6), 0.001, 0.05)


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
    'stopped_clock/stop': stop, 'stopped_clock/resume': resume,
    'walkie_talkie/static': static, 'walkie_talkie/crackle': crackle, 'walkie_talkie/key': key,
    'walkie_talkie/hiss1': lambda: hiss_burst(1), 'walkie_talkie/hiss2': lambda: hiss_burst(2), 'walkie_talkie/hiss3': lambda: hiss_burst(3),
    'walkie_talkie/voice1': lambda: voice(11), 'walkie_talkie/voice2': lambda: voice(12),
    'walkie_talkie/voice3': lambda: voice(13), 'walkie_talkie/voice4': lambda: voice(14),
}

if __name__ == '__main__':
    for name, make in SOUNDS.items():
        write_ogg(make(), os.path.join(OUT, name + '.ogg'))
        print('wrote', name)
