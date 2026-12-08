"""The Burnout's sounds, made from scratch (no samples): a dead lamp that walks, and burns out in the light.

  crackle1-3  ambient while it stalks: a dead filament trying to strike, sparse arcing clicks and a stuttering mains
              buzz; the first thing a player hears in the dark
  step1-4     cable dragged over concrete, a soft rubber knock
  windup      before it strikes: a bulb trying to come on, the buzz climbing in pitch and the arcing getting faster
              (0.8 s, the same as Burnout.WINDUP), so a player who hears it has time to back off
  strike      the hit: a snapping arc and a dull thump
  hurt1-3     a glass knock and a buzz that hiccups
  burn        caught in the light: a sizzling arc, the whine climbing to a shriek and stuttering (1.5 s, Burnout.BURN)
  death       the bulb pops, glass tinkles, the hum dies away

Usage:
  python3 tools/creaturesounds/burnout.py   writes src/main/resources/assets/backrooms/sounds/entity/burnout/*.ogg and
                                            prints the sounds.json entries

Levels are set against vanilla mob sounds as they play in the game (file loudness x the volume the game plays them at),
the same way tenant.py does. Needs numpy, scipy and ffmpeg with libvorbis.
"""
import json
import os
import subprocess
import tempfile
import wave

import numpy as np
from scipy.signal import butter, sosfilt

RATE = 44100
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds/entity/burnout')
rng = np.random.default_rng(9113)


# ---------- building blocks ----------
def band(x, lo=None, hi=None, order=4):
    if lo and hi:
        sos = butter(order, [lo, hi], 'bandpass', fs=RATE, output='sos')
    elif lo:
        sos = butter(order, lo, 'highpass', fs=RATE, output='sos')
    else:
        sos = butter(order, hi, 'lowpass', fs=RATE, output='sos')
    return sosfilt(sos, x)


def tt(sec):
    return np.arange(int(RATE * sec)) / RATE


def at(total, *events):
    out = np.zeros(int(RATE * total))
    for off, sig in events:
        i = int(off * RATE)
        sig = sig[:len(out) - i]
        out[i:i + len(sig)] += sig
    return out


def norm(x):
    return x / (np.abs(x).max() + 1e-12)


def fades(x, a=0.004, b=0.03):
    n, m = int(a * RATE), int(b * RATE)
    x = x.copy()
    x[:n] *= np.linspace(0, 1, n)
    x[len(x) - m:] *= np.linspace(1, 0, m)
    return x


def clicks(sec, rate, lo=1500, hi=9000, size=0.0006, amp=None):
    """Arcing: sharp clicks at a rate (per second, may be an array over time), each a tiny burst of bright noise."""
    n = int(sec * RATE)
    out = np.zeros(n)
    r = np.broadcast_to(np.asarray(rate, float), (n,)) if np.ndim(rate) else np.full(n, float(rate))
    p = r / RATE
    hits = np.nonzero(rng.random(n) < p)[0]
    w = int(size * RATE) + 1
    env = np.exp(-np.arange(w) / (w / 4))
    for h in hits:
        seg = rng.standard_normal(w) * env * (0.4 + 0.6 * rng.random()) * (1 if amp is None else amp[h])
        out[h:h + w] += seg[:n - h]
    return band(out, lo, hi, 2)


def buzz(sec, f0, f1=None, harmonics=9, stutter=0.0, rough=0.3):
    """Mains buzz: a stack of odd-heavy harmonics, pitch gliding f0 -> f1, chopped on and off when stutter > 0."""
    t = tt(sec)
    f = np.full_like(t, f0) if f1 is None else f0 * (f1 / f0) ** (t / sec)
    ph = 2 * np.pi * np.cumsum(f) / RATE
    x = sum((1.0 if k % 2 else 0.55) / k ** 0.8 * np.sin(k * ph) for k in range(1, harmonics + 1))
    x = np.sign(x) * np.abs(x) ** (1 - rough)  # a little clipping: the hard edge of a failing ballast
    if stutter:
        blocks = int(sec / 0.03) + 1
        gate = (rng.random(blocks) > stutter).astype(float)
        gate = np.repeat(gate, int(0.03 * RATE))[:len(t)]
        gate = np.convolve(gate, np.ones(80) / 80, 'same')
        x = x * gate
    return x


def thump(sec, f, tau):
    t = tt(sec)
    return np.sin(2 * np.pi * f * t * (1 - 0.3 * t / sec)) * np.exp(-t / tau)


def ring(sec, f, tau, partials=(1, 2.76, 5.4)):
    """Glass: a few inharmonic partials ringing down."""
    t = tt(sec)
    return sum(np.sin(2 * np.pi * f * p * t) * np.exp(-t * p / tau) / (i + 1) for i, p in enumerate(partials))


def noise(sec):
    return rng.standard_normal(int(sec * RATE))


# ---------- the sounds ----------
def crackle(i):
    sec = 0.9 + 0.2 * i
    t = tt(sec)
    env = np.sin(np.pi * t / sec) ** 0.6
    hum = band(buzz(sec, 118 + 4 * i, stutter=0.55), 80, 2500) * env * 0.5
    arc = clicks(sec, 18 + 10 * i) * 1.4
    return fades(hum + arc, 0.01, 0.08)


def step(i):
    sec = 0.32
    t = tt(sec)
    scrape = band(noise(sec), 180 + 40 * i, 1400, 2) * np.exp(-t / 0.12) * (1 - np.exp(-t / 0.01))
    knock = band(thump(0.12, 90 + 12 * i, 0.03), None, 600, 2)
    return fades(at(sec, (0, 0.6 * scrape), (0.01, 1.0 * knock)), 0.002, 0.05)


def windup():
    sec = 0.8
    t = tt(sec)
    whine = band(buzz(sec, 110, 330, stutter=0.25, rough=0.4), 90, 5000) * (0.25 + 0.75 * (t / sec) ** 1.5)
    arc = clicks(sec, 20 + 260 * (t / sec) ** 2) * (0.5 + t / sec)
    tink = ring(0.25, 2400, 0.08) * 0.4
    return fades(at(sec + 0.15, (0, whine), (0, arc), (sec - 0.05, tink)), 0.01, 0.06)


def strike():
    sec = 0.5
    t = tt(sec)
    snap = band(noise(0.04), 1200, 12000, 2) * np.exp(-tt(0.04) / 0.008) * 2.0
    zap = band(buzz(0.18, 240, 90, rough=0.6), 100, 6000) * np.exp(-tt(0.18) / 0.06)
    hit = band(thump(0.3, 70, 0.07), None, 700, 2) * 1.3
    return fades(at(sec, (0, snap), (0.005, 0.8 * zap), (0.01, hit)), 0.001, 0.08)


def hurt(i):
    sec = 0.45
    knock = ring(0.3, 1700 + 260 * i, 0.06, (1, 2.3, 4.1)) * 0.5
    hic = band(buzz(0.25, 130 + 15 * i, 70, stutter=0.4), 80, 3000) * np.exp(-tt(0.25) / 0.09)
    return fades(at(sec, (0, knock), (0.02, 0.9 * hic), (0, 0.3 * clicks(0.2, 120))), 0.001, 0.06)


def burn():
    sec = 1.5
    t = tt(sec)
    sizzle = band(noise(sec), 2500, 11000, 2) * (0.3 + 0.7 * np.abs(np.sin(2 * np.pi * 7 * t))) * 0.35
    arcs = clicks(sec, 150 + 250 * np.sin(np.pi * t / sec)) * 1.2
    shriek = band(buzz(sec, 220, 1400, harmonics=7, stutter=0.3, rough=0.5), 200, 7000) * np.sin(np.pi * t / sec) ** 0.5
    return fades(sizzle + arcs + 0.8 * shriek, 0.005, 0.2)


def death():
    sec = 1.6
    pop = band(noise(0.03), 600, 12000, 2) * np.exp(-tt(0.03) / 0.006) * 2.5
    glass = sum(ring(0.6, f, 0.12, (1, 2.4)) * a for f, a in ((3100, 0.3), (4300, 0.2), (2600, 0.25)))
    tinkle = at(0.9, (0.0, glass), (0.18, 0.5 * ring(0.4, 3800, 0.1)), (0.37, 0.3 * ring(0.3, 4600, 0.08)))
    t = tt(1.4)
    hum = band(buzz(1.4, 120, 30, stutter=0.15), 40, 2000) * np.exp(-t / 0.5) * 1.2
    return fades(at(sec, (0, pop), (0.01, tinkle), (0.02, hum)), 0.001, 0.15)


# name -> (generator, reference vanilla files, reference played volume, our offset dB, our played volume in Burnout.java)
CREAK_STEP = [f'mob/creaking/creaking_step{i}.ogg' for i in range(1, 6)]
CREAK_ATTACK = [f'mob/creaking/creaking_attack{i}.ogg' for i in range(1, 5)]
ENDER_IDLE = [f'mob/endermen/idle{i}.ogg' for i in range(1, 6)]
ENDER_HIT = [f'mob/endermen/hit{i}.ogg' for i in range(1, 5)]
ENDER_SCREAM = [f'mob/endermen/scream{i}.ogg' for i in range(1, 5)]
SOUNDS = {
    'crackle': ([lambda i=i: crackle(i) for i in range(3)], ENDER_IDLE, 1.0, -4.0, 1.0),
    'step': ([lambda i=i: step(i) for i in range(4)], CREAK_STEP, 0.15, +2.0, 0.5),
    'windup': ([windup], CREAK_ATTACK, 1.0, -2.0, 1.0),
    'strike': ([strike], CREAK_ATTACK, 1.0, 0.0, 1.0),
    'hurt': ([lambda i=i: hurt(i) for i in range(3)], ENDER_HIT, 1.0, -3.5, 1.0),
    'burn': ([burn], ENDER_SCREAM, 1.0, -3.0, 1.2),
    'death': ([death], ['mob/endermen/death.ogg'], 1.0, -6.0, 1.0),
}
SUBTITLES = {
    'crackle': 'Dead bulb crackles',
    'step': 'Cable drags',
    'windup': 'Bulb whines',
    'strike': 'Burnout strikes',
    'hurt': 'Burnout hurts',
    'burn': 'Burnout burns',
    'death': 'Bulb pops',
}


# ---------- levels ----------
def punch_db(x):
    """Loudness: the loudest 50 ms RMS after a gentle hearing weight (high-pass 200 Hz)."""
    y = band(x, 200, None, 2)
    w = int(0.05 * RATE)
    p = np.convolve(y * y, np.ones(w) / w, 'valid')
    return 10 * np.log10(p.max() + 1e-20)


def decode(path):
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', path, '-ac', '1', '-ar', str(RATE), '-f', 's16le', '-'],
                         capture_output=True, check=True).stdout
    return np.frombuffer(raw, '<i2').astype(float) / 32768


def vanilla():
    assets = os.path.expanduser('~/.gradle/caches/fabric-loom/assets')
    idx = sorted(os.listdir(os.path.join(assets, 'indexes')))[-1]
    objects = json.load(open(os.path.join(assets, 'indexes', idx)))['objects']

    def obj(name):
        h = objects['minecraft/sounds/' + name]['hash']
        return os.path.join(assets, 'objects', h[:2], h)
    return obj


def write_ogg(x, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    pcm = (np.clip(x, -1, 1) * 32767).astype('<i2')
    with tempfile.NamedTemporaryFile(suffix='.wav') as f:
        with wave.open(f.name, 'wb') as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(RATE)
            w.writeframes(pcm.tobytes())
        subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', f.name, '-c:a', 'libvorbis', '-q:a', '5', '-fflags', '+bitexact',
                        '-flags:a', '+bitexact', '-map_metadata', '-1', path], check=True)


def db(v):
    return 20 * np.log10(v)


def build():
    obj = vanilla()
    entries = {}
    for name, (gens, refs, ref_vol, offset, our_vol) in SOUNDS.items():
        ref = np.mean([punch_db(decode(obj(r))) for r in refs]) + db(ref_vol)
        files = []
        for i, gen in enumerate(gens):
            x = norm(gen())
            gain = 10 ** ((ref + offset - db(our_vol) - punch_db(x)) / 20)
            if gain > 1:
                raise SystemExit(f'{name}: needs gain {gain:.2f} > 1 to reach its level')
            fname = name + (str(i + 1) if len(gens) > 1 else '')
            write_ogg(x * gain, os.path.join(OUT, fname + '.ogg'))
            files.append('backrooms:entity/burnout/' + fname)
            print(f'{fname:9s} {len(x) / RATE:4.2f} s  peak {db(np.abs(x * gain).max()):6.1f} dBFS  '
                  f'played {punch_db(x * gain) + db(our_vol):6.1f} dB  vs ref {ref:6.1f} ({offset:+.0f})')
        entries['entity.burnout.' + name] = {'sounds': files, 'subtitle': 'subtitles.backrooms.entity.burnout.' + name}
    print(json.dumps(entries, indent=2))
    print(json.dumps({'subtitles.backrooms.entity.burnout.' + k: v for k, v in SUBTITLES.items()}, indent=2))
    return entries


if __name__ == '__main__':
    build()
