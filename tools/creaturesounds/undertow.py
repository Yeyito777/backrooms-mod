"""The Undertow's sounds, made from scratch (no samples): something drowned lying under the sumps' water.

  gurgle1-3  the tell, every second or so while it comes: a drain swallowing, low bubbles, a sucking slide
  grab1-2    it comes up: the water breaks, hands slap shut
  haul1-2    holding someone under: a muffled churn, a slow heavy pull, bubbles
  let_go1-2  a splash and a sinking suck
  hurt1-2, death

Usage:
  python3 tools/creaturesounds/undertow.py   writes src/main/resources/assets/backrooms/sounds/entity/undertow/*.ogg and
                                             prints the sounds.json entries

Levels are set against vanilla's drowned (in water) and the splash, the way lagger.py does.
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
OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds/entity/undertow')
rng = np.random.default_rng(4141)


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



def noise(sec):
    return rng.standard_normal(int(RATE * sec))


def thump(sec, f, tau):
    t = tt(sec)
    return np.sin(2 * np.pi * f * t * (1 - 0.3 * t / sec)) * np.exp(-t / tau)


def suck(sec, f0=900, f1=300, q=0.35):
    """A wet suck: a narrow band of noise sliding down in pitch under a soft swell (a foot pulling off a surface)."""
    n = int(sec * RATE)
    t = np.arange(n) / RATE
    out = np.zeros(n)
    seg = int(0.01 * RATE)
    x = noise(sec)
    for i in range(0, n, seg):
        f = f0 + (f1 - f0) * (i / n)
        y = band(x[max(0, i - 4 * seg):i + seg], f * (1 - q), f * (1 + q), 2)[-min(seg, n - i):]
        out[i:i + len(y)] = y
    env = np.sin(np.pi * np.clip(t / sec, 0, 1)) ** 0.8
    return out * env


def bubble(f=600, tau=0.02, sec=0.05):
    """One small wet pop: a sine rising in pitch, quickly damped."""
    t = tt(sec)
    return np.sin(2 * np.pi * np.cumsum(f * (1 + 2.5 * t / sec)) / RATE) * np.exp(-t / tau)


def splash(sec=0.3, lo=500, hi=7000, tau=0.06):
    """Water broken hard: a burst of bright noise over a low thump, falling off quickly."""
    x = band(noise(sec), lo, hi) * np.exp(-tt(sec) / tau)
    return x + thump(sec, 70, 0.05) * 0.6


def gurgle(i):
    """The tell: a drain swallowing: a train of low bubbles, a sucking slide down in pitch, gulps."""
    sec = 1.0 + 0.2 * i
    pops = []
    t = 0.0
    k = 0
    while t < sec - 0.12:
        pops.append((t, bubble(180 + 90 * ((k * 7 + i) % 5), 0.03, 0.08) * (0.5 + 0.4 * ((k * 3 + i) % 3) / 2)))
        t += 0.05 + 0.06 * (((k * 5 + i) % 4) / 3)
        k += 1
    suck_ = suck(sec * 0.8, 520, 140, 0.45) * 0.9
    body = band(at(sec, *pops), 90, 1400, 2)
    return fades(at(sec, (0, body), (0.1, suck_)), 0.02, 0.15)


def grab(i):
    """It comes up: the water breaks, a wet slap of hands closing."""
    sec = 0.7
    up = splash(0.35, 400, 6000, 0.08)
    slap = band(noise(0.05), 250, 3000) * np.exp(-tt(0.05) / 0.01)
    return fades(at(sec, (0, up), (0.22, slap * 0.9), (0.24, slap * 0.7)), 0.002, 0.15)


def haul(i):
    """Under the water while held: a muffled churn and a slow heavy pull."""
    sec = 1.0
    churn = band(noise(sec), 60, 500, 2) * (0.6 + 0.4 * np.sin(2 * np.pi * 1.5 * tt(sec)))
    pull = suck(0.8, 300, 90, 0.5)
    pops = [(0.1 + 0.2 * k, bubble(220 + 60 * k, 0.03, 0.06) * 0.4) for k in range(4)]
    return fades(at(sec, (0, churn * 0.7), (0.1, pull), *pops), 0.05, 0.2)


def let_go(i):
    sec = 0.9
    s = splash(0.5, 300, 5000, 0.12) * 0.8
    sink = suck(0.6, 400, 120, 0.4) * 0.6
    return fades(at(sec, (0, s), (0.2, sink)), 0.002, 0.2)


def hurt(i):
    sec = 0.5
    s = splash(0.2, 500, 6000, 0.04) * 0.7
    g = band(at(0.3, *[(0.03 * k, bubble(300 + 80 * k + 40 * i, 0.02, 0.05)) for k in range(5)]), 120, 2000, 2)
    return fades(at(sec, (0, s), (0.05, g)), 0.002, 0.1)


def death():
    sec = 1.6
    g = gurgle(2)[:int(1.2 * RATE)] * np.linspace(1, 0.2, int(1.2 * RATE))
    return fades(at(sec, (0, splash(0.4, 300, 5000, 0.1) * 0.8), (0.15, g)), 0.002, 0.3)


# name -> (generator, reference vanilla files, reference played volume, our offset dB, our played volume in Undertow.java)
DR = [f'mob/drowned/water/idle{i}.ogg' for i in range(1, 5)]
SPLASH = ['liquid/splash.ogg', 'liquid/splash2.ogg']
DR_HURT = [f'mob/drowned/water/hurt{i}.ogg' for i in range(1, 4)]
SOUNDS = {
    'gurgle': ([lambda i=i: gurgle(i) for i in range(3)], DR, 1.0, -4.0, 1.1),
    'grab': ([lambda i=i: grab(i) for i in range(2)], SPLASH, 1.0, 0.0, 1.3),
    'haul': ([lambda i=i: haul(i) for i in range(2)], DR, 1.0, -4.0, 1.0),
    'let_go': ([lambda i=i: let_go(i) for i in range(2)], SPLASH, 1.0, -3.0, 1.0),
    'hurt': ([lambda i=i: hurt(i) for i in range(2)], DR_HURT, 1.0, -3.0, 1.0),
    'death': ([death], ['mob/drowned/water/death1.ogg'], 1.0, -3.0, 1.0),
}
SUBTITLES = {
    'gurgle': 'Water gurgles',
    'grab': 'Something lunges from the water',
    'haul': 'Water churns',
    'let_go': 'Something lets go',
    'hurt': 'Undertow hurts',
    'death': 'Undertow dies',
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
            files.append('backrooms:entity/undertow/' + fname)
            print(f'{fname:9s} {len(x) / RATE:4.2f} s  peak {db(np.abs(x * gain).max()):6.1f} dBFS  '
                  f'played {punch_db(x * gain) + db(our_vol):6.1f} dB  vs ref {ref:6.1f} ({offset:+.0f})')
        entries['entity.undertow.' + name] = {'sounds': files, 'subtitle': 'subtitles.backrooms.entity.undertow.' + name}
    print(json.dumps(entries, indent=2))
    print(json.dumps({'subtitles.backrooms.entity.undertow.' + k: v for k, v in SUBTITLES.items()}, indent=2))
    return entries


if __name__ == '__main__':
    build()
