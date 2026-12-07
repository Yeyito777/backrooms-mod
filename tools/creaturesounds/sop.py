"""The Sop's sounds, made from scratch (no samples): a soaked carpet getting up on six thin legs.

Every sound is built from two things: wet (low band noise that opens and closes like a sponge, with small bubble
pops: short damped sines that glide up) and fibre (bright noise with a rough grain, the carpet's pile). It is silent
while dormant.

  rise   1.3 s   a long squelch as the patch peels off the floor, rustle as the legs swing out, two soft taps
  step   x4      a soft wet patter (played per step at volume 0.35)
  bite   x2      a wet snap
  hurt   x2      a short squelch with a fibre scrape
  death  1.5 s   a sinking squelch, a gurgle, then the pile settling

Usage:
  python3 tools/creaturesounds/sop.py            writes src/main/resources/assets/backrooms/sounds/entity/sop/*.ogg
                                                 and prints the sounds.json entries
  python3 tools/creaturesounds/sop.py check DIR  also writes DIR/sop-sheet.png and DIR/sop-preview.ogg (each next to
                                                 its vanilla reference) and prints levels against vanilla

Levels: each sound's loudness as heard (loudest 100 ms RMS after a 100 Hz high-pass, plus the volume it plays at)
is set against a vanilla mob sound of a similar size and role, by the offset in SOUNDS. Needs numpy, scipy, ffmpeg.
"""
import json
import os
import subprocess
import sys
import tempfile
import wave

import numpy as np
from scipy.signal import butter, sosfilt

RATE = 44100
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds/entity/sop')
rng = np.random.default_rng(7031)


# ---------- building blocks ----------
def silence(sec):
    return np.zeros(int(RATE * sec))


def band(x, lo=None, hi=None, order=4):
    if lo and hi:
        sos = butter(order, [lo, hi], 'bandpass', fs=RATE, output='sos')
    elif lo:
        sos = butter(order, lo, 'highpass', fs=RATE, output='sos')
    else:
        sos = butter(order, hi, 'lowpass', fs=RATE, output='sos')
    return sosfilt(sos, x)


def at(total, *events):
    out = silence(total)
    for off, sig in events:
        i = int(off * RATE)
        sig = sig[:len(out) - i]
        out[i:i + len(sig)] += sig
    return out


def norm(x):
    return x / (np.abs(x).max() + 1e-12)


def fade(x, a=0.004, b=0.03):
    x = x.copy()
    na, nb = int(a * RATE), int(b * RATE)
    x[:na] *= np.linspace(0, 1, na)
    x[-nb:] *= np.linspace(1, 0, nb)
    return x


def env(sec, points):
    """Piecewise-linear envelope over sec from [(t 0..1, level)]."""
    n = int(RATE * sec)
    t = np.linspace(0, 1, n)
    ts, ls = zip(*points)
    return np.interp(t, ts, ls)


def bubble(f0, f1, tau, amp=1.0):
    """A bubble pop: a damped sine gliding f0 -> f1."""
    sec = tau * 6
    n = int(RATE * sec)
    t = np.arange(n) / RATE
    f = f0 + (f1 - f0) * (1 - np.exp(-t / (tau * 0.8)))
    ph = 2 * np.pi * np.cumsum(f) / RATE
    return amp * np.sin(ph) * np.exp(-t / tau) * np.minimum(1, t / 0.0008)


def squelch(sec, lo, hi, shape, pops=0, pop_lo=300, pop_hi=1400):
    """Wet: low band noise through a resonance that opens and closes with shape (0..1), with bubble pops."""
    n = int(RATE * sec)
    t = np.arange(n) / RATE
    x = rng.normal(size=n)
    s = shape(t / sec)
    # a resonance swept by the shape: mix of a low and a higher band, cross-faded
    lowb = band(x, lo, lo * 2.2, 4)
    highb = band(x, hi * 0.5, hi, 4)
    # slow wobble, the sponge sucking
    wob = 1 + 0.5 * band(rng.normal(size=n), 6, 30, 2) / 0.05
    wob = np.clip(wob, 0.2, 2.5)
    out = (lowb * (1 - s) + highb * s) * s * wob
    out = norm(out)
    events = []
    for _ in range(pops):
        p = rng.uniform(0.05, 0.9) * sec
        f0 = rng.uniform(pop_lo, pop_hi)
        events.append((p, bubble(f0, f0 * rng.uniform(1.3, 2.0), rng.uniform(0.006, 0.02), rng.uniform(0.2, 0.55))))
    return out + at(sec, *events)


def fibre(sec, lo, hi, shape, grain=0.7):
    """Carpet pile: bright noise with a rough grain, following shape."""
    n = int(RATE * sec)
    t = np.arange(n) / RATE
    g = band(rng.normal(size=n), 30, 160, 2)
    g = np.clip(1 + grain * g / (np.abs(g).max() + 1e-12) * 2.5, 0, None)
    return norm(band(rng.normal(size=n), lo, hi)) * g * shape(t / sec)


def thump(f, tau, amp=1.0):
    n = int(RATE * tau * 6)
    t = np.arange(n) / RATE
    return amp * np.sin(2 * np.pi * f * t * (1 - 0.3 * t / (tau * 6))) * np.exp(-t / tau) * np.minimum(1, t / 0.002)


# ---------- the sounds ----------
def rise():
    sec = 1.35
    # the patch peeling up off the floor: a long suck that opens slowly
    peel = squelch(0.9, 90, 1100, lambda u: np.sin(np.pi * np.clip(u * 1.1, 0, 1)) ** 1.5 * (0.3 + 0.7 * u), pops=9)
    # the pile rustling as the legs swing out under it and it shakes the rug
    rustle = fibre(0.75, 1800, 7000, lambda u: np.sin(np.pi * u) ** 2 * (0.6 + 0.4 * np.sin(2 * np.pi * 7 * u) ** 2))
    drip = [(rng.uniform(0.5, 1.2), bubble(rng.uniform(700, 1300), 2200, 0.008, 0.35)) for _ in range(3)]
    pad = band(rng.normal(size=1500), 400, 1800) * np.exp(-np.arange(1500) / 200) * 0.25
    taps = [(0.78, thump(140, 0.02, 0.5)), (0.78, pad), (0.92, thump(130, 0.02, 0.45))]
    return fade(at(sec, (0.0, peel * 0.9), (0.35, rustle * 0.32), *drip, *taps))


def step(i):
    # a soft wet patter: two or three tiny pad touches, damp and dull
    sec = 0.16
    out = []
    for k in range(2 + (i % 2)):
        p = 0.012 + k * rng.uniform(0.025, 0.045)
        n = int(0.05 * RATE)
        tt = np.arange(n) / RATE
        pat = band(rng.normal(size=n), 250, 1600, 2) * np.exp(-tt / rng.uniform(0.008, 0.016))
        out.append((p, pat * rng.uniform(0.6, 1.0)))
        if rng.random() < 0.6:
            f0 = rng.uniform(500, 900)
            out.append((p + 0.004, bubble(f0, f0 * 1.5, 0.006, 0.25)))
    return fade(at(sec, *out), 0.001, 0.02)


def bite(i):
    sec = 0.42
    n = int(0.03 * RATE)
    tt = np.arange(n) / RATE
    snap = band(rng.normal(size=n), 900, 5000, 2) * np.exp(-tt / 0.006)
    clamp = thump(95 + 15 * i, 0.03, 0.9)
    wet = squelch(0.32, 120, 1500, lambda u: np.clip(1 - u, 0, 1) ** 2 * np.minimum(1, u * 25), pops=3, pop_lo=500, pop_hi=1200)
    return fade(at(sec, (0.0, snap * 0.8), (0.004, clamp), (0.012, wet * 0.75)), 0.001, 0.04)


def hurt(i):
    sec = 0.4
    wet = squelch(0.32, 110, 1300, lambda u: np.sin(np.pi * np.clip(u * 1.6, 0, 1)) * np.exp(-u * 2), pops=4)
    scrape = fibre(0.18, 2200 + 400 * i, 7500, lambda u: np.exp(-u * 4) * np.minimum(1, u * 30))
    return fade(at(sec, (0.0, thump(110 - 10 * i, 0.025, 0.6)), (0.0, wet * 0.85), (0.01, scrape * 0.45)), 0.001, 0.04)


def death():
    sec = 1.6
    sink = squelch(1.1, 70, 900, lambda u: np.sin(np.pi * np.clip(u * 1.3, 0, 1)) * (1 - 0.6 * u), pops=6, pop_lo=200, pop_hi=900)
    # a gurgle: a run of low bubbles slowing down
    gurgle = []
    p = 0.35
    gap = 0.03
    for _ in range(9):
        f0 = rng.uniform(180, 420)
        gurgle.append((p, bubble(f0, f0 * 1.6, rng.uniform(0.015, 0.03), rng.uniform(0.3, 0.5))))
        p += gap
        gap *= 1.25
    settle = fibre(0.6, 1500, 5500, lambda u: np.sin(np.pi * u) ** 2 * (1 - u))
    flop = [(0.95, thump(85, 0.05, 0.7)), (1.12, thump(75, 0.04, 0.35))]
    return fade(at(sec, (0.0, thump(100, 0.03, 0.6)), (0.0, sink), *gurgle, (0.9, settle * 0.25), *flop))


# name -> (generator, variants, vanilla reference, reference's play volume, our play volume, offset dB vs reference)
SOUNDS = {
    'rise': (lambda i: rise(), 1, 'mob/spider/say1.ogg', 1.0, 1.0, -2),
    'step': (step, 4, 'mob/spider/step1.ogg', 0.15, 0.35, -3),
    'bite': (bite, 2, 'mob/slime/attack1.ogg', 1.0, 1.0, -1),
    'hurt': (hurt, 2, 'mob/spider/say2.ogg', 1.0, 1.0, -2),
    'death': (lambda i: death(), 1, 'mob/spider/death.ogg', 1.0, 1.0, -2),
}
SUBTITLES = {
    'rise': 'Sop rises',
    'step': 'Sop patters',
    'bite': 'Sop bites',
    'hurt': 'Sop hurts',
    'death': 'Sop dies',
}


# ---------- levels ----------
def loud_db(x):
    """Loudest 100 ms RMS after a 100 Hz high-pass."""
    y = band(x, 100, None, 2)
    w = int(0.1 * RATE)
    if len(y) < w:
        y = np.concatenate([y, np.zeros(w - len(y))])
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


def build():
    obj = vanilla()
    made = {}
    for name, (gen, variants, ref, ref_vol, vol, offset) in SOUNDS.items():
        target = loud_db(decode(obj(ref))) + 20 * np.log10(ref_vol) - 20 * np.log10(vol) + offset
        for i in range(variants):
            x = norm(gen(i))
            gain = 10 ** ((target - loud_db(x)) / 20)
            if gain > 1:
                print(f'{name}{i + 1}: needs gain {gain:.2f} > 1; capped at full scale', file=sys.stderr)
                gain = 1
            key = name if variants == 1 else f'{name}{i + 1}'
            made[key] = x * gain
            write_ogg(made[key], os.path.join(OUT, key + '.ogg'))
    entries = {}
    for name, (gen, variants, *_rest) in SOUNDS.items():
        files = [f'backrooms:entity/sop/{name}' if variants == 1 else f'backrooms:entity/sop/{name}{i + 1}' for i in range(variants)]
        entries[f'entity.sop.{name}'] = {'sounds': files, 'subtitle': f'subtitles.backrooms.entity.sop.{name}'}
    print(json.dumps(entries, indent=2))
    print(json.dumps({f'subtitles.backrooms.entity.sop.{k}': v for k, v in SUBTITLES.items()}, indent=2))
    return obj, made


def check(outdir):
    import matplotlib
    matplotlib.use('Agg')
    import matplotlib.pyplot as plt
    obj, made = build()
    os.makedirs(outdir, exist_ok=True)
    print(f'{"sound":10s} {"heard dB":>9s} {"ref":>22s} {"ref heard":>10s} {"diff":>6s} {"peak dBFS":>10s} {"length":>7s}')
    rows = []
    for key, x in made.items():
        name = key.rstrip('0123456789')
        _, _, ref, ref_vol, vol, _ = SOUNDS[name]
        r = decode(obj(ref))
        mine = loud_db(decode(os.path.join(OUT, key + '.ogg'))) + 20 * np.log10(vol)
        theirs = loud_db(r) + 20 * np.log10(ref_vol)
        print(f'{key:10s} {mine:9.1f} {ref:>22s} {theirs:10.1f} {mine - theirs:+6.1f} {20 * np.log10(np.abs(x).max()):10.1f} {len(x) / RATE:6.2f}s')
        rows.append((key, x * vol, ref, r * ref_vol))
    fig, axes = plt.subplots(2, len(rows), figsize=(2.3 * len(rows), 4.6), gridspec_kw={'height_ratios': [1, 2]})
    for i, (key, x, ref, r) in enumerate(rows):
        tt = np.arange(len(x)) / RATE
        axes[0, i].plot(np.arange(len(r)) / RATE, r, lw=0.4, color='#bbbbbb')
        axes[0, i].plot(tt, x, lw=0.5, color='#1f3a5f')
        axes[0, i].set_ylim(-1, 1)
        axes[0, i].set_title(key, fontsize=9)
        axes[0, i].axis('off')
        axes[1, i].specgram(x + 1e-9, NFFT=1024, Fs=RATE, noverlap=768, cmap='Greys', vmin=-130, vmax=-40)
        axes[1, i].set_ylim(0, 9000)
        axes[1, i].tick_params(labelsize=6)
    fig.tight_layout()
    fig.savefig(os.path.join(outdir, 'sop-sheet.png'), dpi=110)
    gap = silence(0.4)
    seq = []
    for key, x, ref, r in rows:
        seq += [r, gap, x, gap, gap]
    write_ogg(np.concatenate(seq), os.path.join(outdir, 'sop-preview.ogg'))


if __name__ == '__main__':
    if len(sys.argv) > 2 and sys.argv[1] == 'check':
        check(sys.argv[2])
    else:
        build()
