"""The Stowaway's sounds, made from scratch (no samples): a small chitinous thing living in a cardboard box.

  rustle1-3   ambient while it nests: the box shifting against the heap, a soft cardboard scrape and a tick of a leg
  startle1-2  it bolts: the flap slaps up, a dry chitter, the first scrabble of legs (the nest's other ones follow)
  scuttle1-4  running: a patter of small hard feet on concrete under a box that rattles
  hurt1-2     a crunch of cardboard and a thin squeak
  death       the box crumples, the chitter runs down

Usage:
  python3 tools/creaturesounds/stowaway.py   writes src/main/resources/assets/backrooms/sounds/entity/stowaway/*.ogg and
                                             prints the sounds.json entries

Levels are set against vanilla's silverfish as it plays in the game (file loudness x the volume the game plays them
at), the way burnout.py does. Needs numpy, scipy and ffmpeg with libvorbis.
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
OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds/entity/stowaway')
rng = np.random.default_rng(5150)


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


def noise(sec):
    return rng.standard_normal(int(RATE * sec))


def thump(sec, f, tau):
    t = tt(sec)
    return np.sin(2 * np.pi * f * t * (1 - 0.3 * t / sec)) * np.exp(-t / tau)


def tick(f=4200, tau=0.0012, sec=0.012):
    """One hard little foot or claw: a damped ring over a click of noise."""
    t = tt(sec)
    return (np.sin(2 * np.pi * f * t) * 0.6 + band(noise(sec), 2000, 12000) * 0.5) * np.exp(-t / tau)


def cardboard(sec, lo=400, hi=3500, grain=0.35):
    """Cardboard rubbing: band-passed noise broken into crinkly grains."""
    x = band(noise(sec), lo, hi)
    g = band(np.abs(noise(sec)), None, 60, 2)
    g = np.clip(g / (np.abs(g).max() + 1e-9), 0, 1) ** 1.5
    crinkle = (rng.random(len(x)) < grain * 0.004) * rng.random(len(x))
    crinkle = np.convolve(crinkle, np.exp(-np.arange(80) / 12), 'same')
    return x * (0.5 * g + 0.2) + band(crinkle, 1500, 8000) * 0.8


def chitter(sec, rate, f=3600):
    out = np.zeros(int(RATE * sec))
    t = 0.0
    while t < sec - 0.02:
        s = tick(f * (0.85 + 0.3 * rng.random()), 0.0015)
        i = int(t * RATE)
        out[i:i + len(s)] += s[:len(out) - i] * (0.6 + 0.4 * rng.random())
        t += (1.0 / rate) * (0.6 + 0.8 * rng.random())
    return out


def rustle(i):
    sec = 0.55 + 0.15 * i
    t = tt(sec)
    env = np.sin(np.pi * np.clip(t / sec, 0, 1)) ** 1.2
    x = cardboard(sec, 300, 2800 + 400 * i) * env * 0.7
    return fades(at(sec, (0, x), (0.15 + 0.1 * i, tick(3000, 0.001) * 0.5)), 0.01, 0.08)


def startle(i):
    sec = 0.5
    slap = at(0.08, (0, band(noise(0.04), 200, 3000) * np.exp(-tt(0.04) / 0.008)), (0, thump(0.08, 140, 0.02) * 0.8))
    ch = chitter(0.22, 38 + 8 * i, 3300 + 500 * i)
    scr = cardboard(0.3, 600, 4000) * np.exp(-tt(0.3) / 0.12) * 0.6
    feet = chitter(0.25, 22, 2500) * 0.7
    return fades(at(sec, (0, slap), (0.03, ch), (0.05, scr), (0.2, feet)), 0.001, 0.06)


def scuttle(i):
    sec = 0.16
    feet = chitter(0.13, 30 + 4 * i, 2400 + 300 * i)
    rattle = cardboard(0.14, 250, 1800) * np.exp(-tt(0.14) / 0.06) * 0.35
    return fades(at(sec, (0, feet), (0.005, rattle)), 0.001, 0.02)


def hurt(i):
    sec = 0.35
    t = tt(0.18)
    f = 2600 - 900 * t / 0.18 + 200 * i
    squeak = np.sin(2 * np.pi * np.cumsum(f) / RATE) * np.exp(-t / 0.07) * 0.5
    crunch = cardboard(0.2, 300, 5000, grain=1.0) * np.exp(-tt(0.2) / 0.05)
    return fades(at(sec, (0, crunch), (0.02, squeak)), 0.001, 0.05)


def death():
    sec = 0.9
    crumple = cardboard(0.6, 250, 5000, grain=1.4) * np.exp(-tt(0.6) / 0.25)
    t = tt(0.6)
    ch = chitter(0.6, 30, 3000) * np.exp(-t / 0.2)
    thud = thump(0.12, 110, 0.03) * 0.7
    return fades(at(sec, (0, thud), (0.0, crumple), (0.05, ch)), 0.001, 0.15)


# name -> (generator, reference vanilla files, reference played volume, our offset dB, our played volume in Stowaway.java)
SF_SAY = [f'mob/silverfish/say{i}.ogg' for i in range(1, 5)]
SF_STEP = [f'mob/silverfish/step{i}.ogg' for i in range(1, 5)]
SF_HIT = [f'mob/silverfish/hit{i}.ogg' for i in range(1, 4)]
SOUNDS = {
    'rustle': ([lambda i=i: rustle(i) for i in range(3)], SF_SAY, 1.0, -8.0, 0.5),
    'startle': ([lambda i=i: startle(i) for i in range(2)], SF_SAY, 1.0, -2.0, 0.8),
    'scuttle': ([lambda i=i: scuttle(i) for i in range(4)], SF_STEP, 0.35, -2.0, 0.35),
    'hurt': ([lambda i=i: hurt(i) for i in range(2)], SF_HIT, 1.0, -3.0, 0.5),
    'death': ([death], ['mob/silverfish/kill.ogg'], 1.0, -7.0, 0.5),
}
SUBTITLES = {
    'rustle': 'Cardboard shifts',
    'startle': 'Something scuttles off',
    'scuttle': 'Small feet patter',
    'hurt': 'Stowaway hurts',
    'death': 'Stowaway dies',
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
            files.append('backrooms:entity/stowaway/' + fname)
            print(f'{fname:9s} {len(x) / RATE:4.2f} s  peak {db(np.abs(x * gain).max()):6.1f} dBFS  '
                  f'played {punch_db(x * gain) + db(our_vol):6.1f} dB  vs ref {ref:6.1f} ({offset:+.0f})')
        entries['entity.stowaway.' + name] = {'sounds': files, 'subtitle': 'subtitles.backrooms.entity.stowaway.' + name}
    print(json.dumps(entries, indent=2))
    print(json.dumps({'subtitles.backrooms.entity.stowaway.' + k: v for k, v in SUBTITLES.items()}, indent=2))
    return entries


if __name__ == '__main__':
    build()
