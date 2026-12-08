"""The Shelf crawler's sounds, made from scratch (no samples): a long-limbed thing living on top of steel racking.

  creak1-3    moving along the rack tops: the shelving flexing under it, a stick-slip groan of steel and a knock
  tap1-3      long fingertips on a steel shelf: ticks, now and then while it lies still, and its steps on the floor
  rattle      the tell, 1.5 s (ShelfCrawler.RATTLE): the whole run of shelving shaking hard, bolts and goods
              chattering, louder toward the end
  drop        throwing itself off: a rush of air and a last bang of the shelf
  land        hitting the aisle floor: a heavy thud and long bones clattering on concrete
  swipe       a rake of long fingers: a fast hiss of air ending in a scrape
  recoil      light on it: a dry hiss and a click-chatter
  hurt1-2     a rasp and a click
  death       it folds up: bones clatter down, a last rasp

Usage:
  python3 tools/creaturesounds/shelf_crawler.py   writes src/main/resources/assets/backrooms/sounds/entity/shelf_crawler/*.ogg
                                                  and prints the sounds.json entries

Levels are set against vanilla mob sounds as they play in the game, the way burnout.py does.
Needs numpy, scipy and ffmpeg with libvorbis.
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
OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds/entity/shelf_crawler')
rng = np.random.default_rng(4410)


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


STEEL = (212, 547, 893, 1371, 2210, 3120)   # a steel shelf deck's modes (inharmonic)


def clang(sec=0.25, scale=1.0, bright=1.0, tau=0.06):
    """One knock on steel shelving: a few inharmonic modes ringing down."""
    t = tt(sec)
    out = np.zeros(len(t))
    for i, f in enumerate(STEEL):
        f = f * scale * (0.97 + 0.06 * rng.random())
        out += np.sin(2 * np.pi * f * t + rng.random() * 6) * np.exp(-t / (tau / (1 + 0.5 * i))) * (bright ** i) / (1 + i * 0.6)
    hit = band(noise(sec), 1500, 9000) * np.exp(-t / 0.004) * 0.4
    return out + hit


def thump(sec, f, tau):
    t = tt(sec)
    return np.sin(2 * np.pi * f * t * (1 - 0.3 * t / sec)) * np.exp(-t / tau)


def place(total, events):
    out = np.zeros(int(RATE * total))
    for off, sig in events:
        i = int(off * RATE)
        if i >= len(out):
            continue
        sig = sig[:len(out) - i]
        out[i:i + len(sig)] += sig
    return out


def groan(sec, f0=55, f1=80):
    """Stick-slip steel: a buzzy pulse train wandering in pitch, through the deck's modes."""
    t = tt(sec)
    f = np.linspace(f0, f1, len(t)) * (1 + 0.08 * np.sin(2 * np.pi * 3.3 * t))
    ph = np.cumsum(f) / RATE
    pulses = (np.mod(ph, 1.0) < 0.08).astype(float) * (0.6 + 0.4 * rng.random(len(t)))
    x = np.zeros(len(t))
    for m in STEEL[:4]:
        x += band(pulses, m * 0.92, m * 1.08, 2)
    return x * np.sin(np.pi * np.clip(t / sec, 0, 1)) ** 0.7


def creak(i):
    sec = 0.6 + 0.1 * i
    return fades(place(sec, [(0, groan(sec - 0.1, 50 + 10 * i, 75 + 8 * i)), (0.05 + 0.2 * i, clang(0.3, 0.9, 0.6) * 0.5)]), 0.01, 0.08)


def tap(i):
    sec = 0.35
    ev = []
    t = 0.0
    for n in range(2 + i % 2):
        ev.append((t, clang(0.12, 1.6 + 0.1 * n, 0.5, 0.02) * (0.8 - 0.15 * n)))
        t += 0.07 + 0.05 * rng.random()
    return fades(place(sec, ev), 0.001, 0.05)


def rattle():
    sec = 1.55
    ev = []
    t = 0.0
    while t < 1.45:
        g = 0.35 + 0.65 * (t / 1.45) ** 1.3
        ev.append((t, clang(0.2, 0.9 + 0.25 * rng.random(), 0.8, 0.04) * g * (0.6 + 0.4 * rng.random())))
        t += (0.035 + 0.03 * rng.random()) * (1.2 - 0.5 * t / 1.45)
    shake = place(sec, ev)
    tt_ = tt(sec)
    flex = groan(sec, 38, 60) * 0.6
    boom = np.sin(2 * np.pi * 72 * tt_) * (0.5 + 0.5 * np.sin(2 * np.pi * 9 * tt_)) * 0.25 * (tt_ / sec)
    goods = band(noise(sec), 600, 5000) * (np.abs(np.sin(2 * np.pi * 11 * tt_)) ** 4) * 0.25 * (0.4 + tt_ / sec)
    return fades(shake + flex + boom + goods, 0.005, 0.06)


def drop():
    sec = 0.6
    t = tt(0.5)
    rush = band(noise(0.5), 300, 3000) * np.sin(np.pi * t / 0.5) ** 2 * 0.6
    return fades(place(sec, [(0, clang(0.35, 0.8, 0.8, 0.05)), (0.05, rush)]), 0.001, 0.08)


def land():
    sec = 0.9
    thud = thump(0.3, 60, 0.07) + band(noise(0.3), 60, 600) * np.exp(-tt(0.3) / 0.04)
    bones = []
    for n in range(7):
        s = tt(0.05)
        b = (np.sin(2 * np.pi * (900 + 600 * rng.random()) * s) * np.exp(-s / 0.008) + band(noise(0.05), 1500, 7000) * np.exp(-s / 0.005) * 0.6)
        bones.append((0.02 + 0.05 * n + 0.03 * rng.random(), b * (0.7 - 0.07 * n)))
    return fades(place(sec, [(0, thud * 1.2)] + bones), 0.001, 0.12)


def swipe():
    sec = 0.5
    t = tt(0.3)
    air = band(noise(0.3), 800, 6000) * np.sin(np.pi * t / 0.3) ** 3
    scrape = band(noise(0.15), 2000, 8000) * np.exp(-tt(0.15) / 0.04) * 0.5
    return fades(place(sec, [(0.1, air), (0.35, scrape)]), 0.002, 0.05)


def chatter(sec, rate, f=2600):
    ev = []
    t = 0.0
    while t < sec - 0.02:
        s = tt(0.01)
        ev.append((t, np.sin(2 * np.pi * f * (0.8 + 0.4 * rng.random()) * s) * np.exp(-s / 0.002)))
        t += 1.0 / rate * (0.5 + rng.random())
    return place(sec, ev)


def recoil():
    sec = 0.55
    t = tt(0.45)
    hiss = band(noise(0.45), 2500, 9000) * np.exp(-t / 0.15) * 0.6
    return fades(place(sec, [(0, hiss), (0.02, chatter(0.3, 45) * 0.8)]), 0.001, 0.08)


def hurt(i):
    sec = 0.35
    t = tt(0.25)
    rasp = band(noise(0.25), 900 + 300 * i, 4000) * (np.abs(np.sin(2 * np.pi * (60 + 15 * i) * t)) ** 3) * np.exp(-t / 0.1)
    return fades(place(sec, [(0, rasp), (0.01, chatter(0.1, 60) * 0.6)]), 0.001, 0.05)


def death():
    sec = 1.3
    ev = [(0, hurt(1) * 0.8)]
    for n in range(12):
        s = tt(0.05)
        b = np.sin(2 * np.pi * (700 + 700 * rng.random()) * s) * np.exp(-s / 0.008) + band(noise(0.05), 1500, 7000) * np.exp(-s / 0.005) * 0.6
        ev.append((0.15 + 0.07 * n + 0.04 * rng.random(), b * (0.8 - 0.05 * n)))
    ev.append((0.5, thump(0.3, 55, 0.08) * 0.7))
    return fades(place(sec, ev), 0.001, 0.15)


# name -> (generator, reference vanilla files, reference played volume, our offset dB, our played volume in ShelfCrawler.java)
SP_SAY = [f'mob/spider/say{i}.ogg' for i in range(1, 5)]
SP_STEP = [f'mob/spider/step{i}.ogg' for i in range(1, 5)]
CREAK_ATTACK = [f'mob/creaking/creaking_attack{i}.ogg' for i in range(1, 5)]
SOUNDS = {
    'creak': ([lambda i=i: creak(i) for i in range(3)], SP_SAY, 1.0, -6.0, 0.45),
    'tap': ([lambda i=i: tap(i) for i in range(3)], SP_STEP, 0.15, 0.0, 0.3),
    'rattle': ([rattle], CREAK_ATTACK, 1.0, 2.0, 1.4),
    'drop': ([drop], SP_SAY, 1.0, -2.0, 1.2),
    'land': ([land], CREAK_ATTACK, 1.0, 0.0, 1.2),
    'swipe': ([swipe], SP_SAY, 1.0, -3.0, 1.0),
    'recoil': ([recoil], SP_SAY, 1.0, -2.0, 1.0),
    'hurt': ([lambda i=i: hurt(i) for i in range(2)], SP_SAY, 1.0, -2.0, 1.0),
    'death': ([death], ['mob/spider/death.ogg'], 1.0, -3.0, 1.0),
}
SUBTITLES = {
    'creak': 'Shelving creaks',
    'tap': 'Fingers tap on steel',
    'rattle': 'Shelves rattle',
    'drop': 'Something drops',
    'land': 'Something lands',
    'swipe': 'Shelf crawler rakes',
    'recoil': 'Shelf crawler hisses',
    'hurt': 'Shelf crawler hurts',
    'death': 'Shelf crawler dies',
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
            files.append('backrooms:entity/shelf_crawler/' + fname)
            print(f'{fname:9s} {len(x) / RATE:4.2f} s  peak {db(np.abs(x * gain).max()):6.1f} dBFS  '
                  f'played {punch_db(x * gain) + db(our_vol):6.1f} dB  vs ref {ref:6.1f} ({offset:+.0f})')
        entries['entity.shelf_crawler.' + name] = {'sounds': files, 'subtitle': 'subtitles.backrooms.entity.shelf_crawler.' + name}
    print(json.dumps(entries, indent=2))
    print(json.dumps({'subtitles.backrooms.entity.shelf_crawler.' + k: v for k, v in SUBTITLES.items()}, indent=2))
    return entries


if __name__ == '__main__':
    build()
