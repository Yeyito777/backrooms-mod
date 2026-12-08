"""Body sounds for the health system, made from scratch (no samples): bone cracking, a joint popping, ears ringing,
a heartbeat, a gasp, retching, a stomach growling, teeth chattering, blood dripping, a wet hit, a
dressing unrolling and pulled snug.

Usage: python3 tools/bodysounds/gen.py   writes the .ogg files into src/main/resources/assets/backrooms/sounds/player/body/

Each file is normalised to the same peak; how loud it plays is set in sounds.json and by the code that plays it.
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
OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds/player/body')
rng = np.random.default_rng(1208)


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
    na, nb = max(1, int(a * RATE)), max(1, int(b * RATE))
    x[:na] *= np.linspace(0, 1, na)
    x[-nb:] *= np.linspace(1, 0, nb)
    return x


def thump(f0, f1, sec, tau):
    """A low body thump: a sine sliding down in pitch with a soft attack."""
    n = int(sec * RATE)
    t = t_of(n)
    f = f1 + (f0 - f1) * np.exp(-t / 0.03)
    ph = 2 * np.pi * np.cumsum(f) / RATE
    env = np.minimum(1, t / 0.004) * np.exp(-t / tau)
    return np.sin(ph) * env


# ---------- the sounds ----------

def crack(seed):
    """A bone giving way: a dry splintering crunch (several sharp ticks) on a dull thud inside the body."""
    r = np.random.default_rng(seed)
    total = 0.45
    ev = [(0.0, 0.9 * thump(140, 70, 0.3, 0.06))]
    s = 0.004
    for i in range(r.integers(5, 9)):
        a = 1.0 if i == 0 else r.uniform(0.25, 0.8)
        ev.append((s, a * burst(0.04, r.uniform(0.0015, 0.004), 900, 7000)))
        ev.append((s, a * 0.5 * burst(0.03, 0.006, 250, 1200)))
        s += r.uniform(0.006, 0.028)
    x = at(total, *ev)
    return fade(norm(x), 0.0005, 0.08)


def pop():
    """A joint slipping back or out: a muffled wet click with a deep knock."""
    x = at(0.3, (0.0, burst(0.05, 0.005, 300, 2600) * 1.0), (0.002, 0.8 * thump(220, 90, 0.2, 0.035)),
           (0.012, 0.35 * burst(0.06, 0.012, 150, 700)))
    return fade(norm(x), 0.0005, 0.05)


def ring():
    """Ears ringing after a blow to the head: a high thin tone with a slow beat, swelling in then fading away."""
    sec = 3.6
    n = int(sec * RATE)
    t = t_of(n)
    tone = np.sin(2 * np.pi * 5200 * t) + 0.6 * np.sin(2 * np.pi * 5207 * t) + 0.15 * np.sin(2 * np.pi * 3900 * t)
    env = np.minimum(1, t / 0.25) * np.exp(-np.maximum(0, t - 0.4) / 1.1)
    hiss = 0.04 * band(rng.normal(size=n), 6000, 9000)
    return fade(norm((tone + hiss) * env), 0.01, 0.3)


def heartbeat():
    """One heartbeat, lub-dub, felt more than heard."""
    x = at(0.7, (0.0, thump(75, 42, 0.22, 0.05)), (0.24, 0.7 * thump(85, 48, 0.2, 0.04)))
    x = band(x, None, 300, order=2)
    return fade(norm(x), 0.002, 0.05)


def gasp():
    """A sharp breath in: breathy noise rising fast, a voiced edge, cut off."""
    sec = 0.55
    n = int(sec * RATE)
    t = t_of(n)
    env = np.clip(t / 0.08, 0, 1) ** 0.7 * np.where(t < 0.38, 1, np.exp(-(t - 0.38) / 0.04))
    breath = band(rng.normal(size=n), 700, 4500, order=2)
    breath = breath + 0.6 * band(rng.normal(size=n), 1800, 2600, order=2)
    voice = 0.12 * np.sin(2 * np.pi * np.cumsum(180 + 120 * t / sec) / RATE) * np.clip(t / 0.15, 0, 1)
    return fade(norm((breath + voice) * env), 0.005, 0.03)


def retch():
    """Retching: two heaving, gurgling pushes, then a wet splash below."""
    total = 1.6
    ev = []
    for s, a in [(0.0, 0.7), (0.5, 1.0)]:
        n = int(0.42 * RATE)
        t = t_of(n)
        f = 110 + 40 * np.sin(2 * np.pi * 6 * t)
        growl = np.sign(np.sin(2 * np.pi * np.cumsum(f) / RATE)) * 0.3 + band(rng.normal(size=n), 150, 900, order=2)
        am = 0.6 + 0.4 * np.abs(np.sin(2 * np.pi * 9 * t))
        env = np.sin(np.pi * t / t[-1]) ** 0.8
        ev.append((s, a * band(growl, 80, 1400, order=2) * am * env))
    splash = sum(burst(0.35, 0.05 + 0.03 * k, 300, 3500) * 0.5 for k in range(3))
    ev.append((1.0, splash + 0.6 * burst(0.35, 0.09, 80, 400)))
    return fade(norm(at(total, *ev)), 0.01, 0.1)


def growl(seed):
    """An empty stomach: a low bubbling gurgle that rises and squeaks."""
    r = np.random.default_rng(seed)
    sec = r.uniform(1.3, 1.9)
    n = int(sec * RATE)
    t = t_of(n)
    f = 70 + 90 * (t / sec) ** 2 + 25 * np.sin(2 * np.pi * r.uniform(3, 5) * t)
    tone = np.sin(2 * np.pi * np.cumsum(f) / RATE)
    bubbles = np.zeros(n)
    for _ in range(14):
        i = r.integers(0, n - 4000)
        bubbles[i:i + 4000] += burst(4000 / RATE, 0.01, 200, 900)[:4000] * r.uniform(0.3, 1)
    env = np.sin(np.pi * t / sec) ** 1.2
    return fade(norm(band(tone + 0.6 * bubbles, 40, 700, order=2) * env), 0.05, 0.2)


def chatter():
    """Teeth chattering from cold: fast dry clicks, uneven."""
    total = 1.1
    ev = []
    s = 0.0
    while s < 1.0:
        ev.append((s, rng.uniform(0.5, 1) * burst(0.02, 0.0012, 1800, 9000)))
        s += rng.uniform(0.035, 0.065)
    return fade(norm(at(total, *ev)), 0.002, 0.05)


def drip(seed):
    """A drop of blood hitting the floor: a tiny wet plip."""
    r = np.random.default_rng(seed)
    n = int(0.12 * RATE)
    t = t_of(n)
    f = r.uniform(900, 1400) * (1 + 0.8 * np.exp(-t / 0.01))
    tone = np.sin(2 * np.pi * np.cumsum(f) / RATE) * np.exp(-t / 0.02)
    return fade(norm(tone + 0.5 * burst(0.12, 0.003, 1500, 6000)), 0.0005, 0.02)


def flesh(seed):
    """A blade or teeth going in: a short wet slap with a squelch."""
    r = np.random.default_rng(seed)
    x = at(0.35, (0.0, burst(0.08, 0.008, 400, 4000)), (0.003, 0.7 * thump(160, 80, 0.15, 0.03)),
           (0.02, 0.6 * band(burst(0.25, 0.05, 200, 1500) * (1 + 0.6 * np.sin(2 * np.pi * r.uniform(25, 40) * t_of(int(0.25 * RATE)))), 150, 2000)))
    return fade(norm(x), 0.0005, 0.05)


def unroll(seed):
    """A dressing pulled off its roll: fibres letting go in a dry run of tiny ticks over a cloth hiss."""
    r = np.random.default_rng(seed)
    sec = 0.24
    n = int(RATE * sec)
    t = t_of(n)
    env = np.sin(np.pi * np.minimum(1, t / sec)) ** 0.7
    ticks = np.zeros(n)
    for _ in range(int(r.uniform(70, 110))):
        i = int(r.uniform(0, n - 400))
        ticks[i:i + 200] += r.uniform(0.3, 1) * burst(200 / RATE, 0.0006, 1800, 9000)
    hiss = band(r.normal(size=n), 900, 6000) * 0.25
    return fade(norm((ticks + hiss) * env), 0.004, 0.04)


def snug(seed):
    """The pass drawn tight round the limb: a soft cloth pat on skin and a short creak of stretched weave."""
    r = np.random.default_rng(seed)
    pat = burst(0.14, 0.025, 120, 1100)
    swish = burst(0.09, 0.03, 1500, 6000) * 0.35
    creak_t = t_of(int(0.07 * RATE))
    creak = band(np.sign(np.sin(2 * np.pi * r.uniform(170, 220) * creak_t)) * np.exp(-creak_t / 0.025), 600, 3000) * 0.18
    return fade(norm(at(0.25, (0.0, swish), (0.012, pat), (0.03, creak))), 0.001, 0.05)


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
    'crack1': lambda: crack(1), 'crack2': lambda: crack(2), 'crack3': lambda: crack(3),
    'pop': pop,
    'ring': ring,
    'heartbeat': heartbeat,
    'gasp': gasp,
    'retch': retch,
    'growl1': lambda: growl(1), 'growl2': lambda: growl(2),
    'chatter': chatter,
    'drip1': lambda: drip(1), 'drip2': lambda: drip(2), 'drip3': lambda: drip(3),
    'flesh1': lambda: flesh(1), 'flesh2': lambda: flesh(2),
    'unroll1': lambda: unroll(1), 'unroll2': lambda: unroll(2), 'unroll3': lambda: unroll(3),
    'snug1': lambda: snug(1), 'snug2': lambda: snug(2),
}

if __name__ == '__main__':
    for name, gen in SOUNDS.items():
        write_ogg(gen(), os.path.join(OUT, name + '.ogg'))
        print('wrote', name)
