"""The Lookalike's sounds, made from scratch (no samples): someone in your clothes, and the glass it isn't behind.

  step1-4   its footsteps behind you on the carpet, in step with yours: a soft heel, a scuff of sole on pile, a
            little louder than a player's own steps so a second set is heard
  breath    one slow breath in at your ear before its hands close over your eyes (1 s, the same as
            Lookalike.WINDUP), so a player who hears it has time to turn round
  grab      cloth gripped hard and a soft knock against the shoulders
  hurt1-3   a hit on it: glass cracking, a short ring
  death     a mirror breaking: the crack, the pane falling out in pieces, small shards settling

Usage:
  python3 tools/creaturesounds/lookalike.py            writes src/main/resources/assets/backrooms/sounds/entity/lookalike/*.ogg
                                                       and prints the sounds.json entries
  python3 tools/creaturesounds/lookalike.py check DIR  also writes DIR/lookalike-sounds.png and DIR/lookalike-preview.ogg

Levels are set against vanilla as played (file loudness x the volume the game plays it at): the wool steps a player
makes (0.15) for step, the creaking's attack for breath, a player being hit for grab, the enderman's hurt for hurt and
breaking glass for death. SOUNDS holds each sound's offset in dB from its reference and the volume Lookalike.java
plays it at. Needs numpy, scipy and ffmpeg with libvorbis (matplotlib for check).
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
OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds/entity/lookalike')
rng = np.random.default_rng(5317)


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
    x = x.copy()
    na, nb = int(a * RATE), int(b * RATE)
    x[:na] *= np.linspace(0, 1, na)
    x[-nb:] *= np.linspace(1, 0, nb)
    return x


def paper(sec, lo, hi, env, grain=0.7):
    """Paper on a surface: band noise with fibrous amplitude grain, shaped by env(t in 0..1)."""
    n = int(RATE * sec)
    t = np.arange(n) / RATE / sec
    g = band(rng.normal(size=n), 30, 220, 2)
    g = 1 + grain * g / (np.abs(g).max() + 1e-12)
    return band(rng.normal(size=n), lo, hi) * g * env(t)


def crackle(sec, rate, lo, hi, env, size=0.0008):
    """Sparse clicks (fibres breaking): a Poisson train at rate(t) clicks/s through a band, amplitude env(t)."""
    n = int(RATE * sec)
    t = np.arange(n) / RATE / sec
    p = rate(t) / RATE
    hits = (rng.random(n) < p) * rng.uniform(0.3, 1.0, n) * np.sign(rng.normal(size=n))
    k = np.exp(-np.arange(int(size * 6 * RATE)) / (size * RATE))
    return band(np.convolve(hits, k)[:n], lo, hi, 2) * env(t)


def creak(sec, f0, f1, res, env, jitter=0.25):
    """Stick-slip creak of wallboard: an uneven pulse train sweeping f0->f1 Hz, rung through resonances res [(Hz, Q)]."""
    n = int(RATE * sec)
    t = np.arange(n) / RATE
    f = f0 + (f1 - f0) * (t / sec) ** 1.2
    f = f * (1 + jitter * band(rng.normal(size=n), None, 12, 2) / 0.3)
    ph = np.cumsum(np.clip(f, 5, None)) / RATE
    pulses = np.diff(np.floor(ph), prepend=0) * rng.uniform(0.5, 1.0, n)
    out = np.zeros(n)
    for fr, q in res:
        out += band(pulses, fr * (1 - 0.5 / q), fr * (1 + 0.5 / q), 2)
    return out * env(t / sec)


def thump(sec, f, tau):
    t = tt(sec)
    return fades(np.sin(2 * np.pi * f * t * (1 - 0.25 * t / sec)) * np.exp(-t / tau), 0.002, sec * 0.3)


# ---------- the sounds ----------
def ring(sec, partials, tau, env=None):
    """Inharmonic glassy partials [(Hz, amp)] each decaying with its own time, struck at t=0."""
    t = tt(sec)
    out = np.zeros(len(t))
    for k, (f, a) in enumerate(partials):
        out += a * np.sin(2 * np.pi * f * t + rng.uniform(0, 6.28)) * np.exp(-t / (tau * (1.0 - 0.12 * k)))
    return out * (env(t / sec) if env else 1)


def step(i):
    sec = [0.26, 0.24, 0.28, 0.25][i]
    heel = band(thump(0.16, 70 + 8 * i, 0.03) + 0.4 * thump(0.16, 140 + 10 * i, 0.02), None, 900, 2)
    scuff = band(rng.normal(size=int(RATE * sec)), 300, 2600 - 200 * i, 2) * np.exp(-tt(sec) / 0.05)
    pile = crackle(sec, lambda t: 300 * np.exp(-t * 4), 400, 3000, lambda t: np.exp(-t * 5), size=0.0006)
    return fades(at(sec, (0, heel), (0.01, 0.35 * scuff), (0.012, 0.4 * pile)), 0.002, 0.06)


def breath():
    sec = 1.0
    t = tt(sec)
    env = np.clip(t / 0.75, 0, 1) ** 1.4 * (1 - np.clip((t - 0.85) / 0.15, 0, 1))
    n = rng.normal(size=len(t))
    # a breath in through the nose and mouth: two soft noise formants, drifting up a little as it fills
    air = band(n, 500, 1700, 2) * 0.8 + band(n, 1800, 4200, 2) * 0.45 + band(n, 4200, 8000, 2) * 0.12
    flutter = 1 + 0.15 * band(rng.normal(size=len(t)), 8, 30, 2) / 0.05
    return fades(air * env * np.clip(flutter, 0.6, 1.4), 0.05, 0.05)


def grab():
    sec = 0.5
    grip = band(rng.normal(size=int(RATE * 0.18)), 500, 5000, 2) * np.exp(-tt(0.18) / 0.04)
    fib = crackle(0.2, lambda t: 1200 * np.exp(-t * 3), 800, 6000, lambda t: np.exp(-t * 4), size=0.0007)
    knock = band(thump(0.35, 85, 0.06) + 0.5 * thump(0.35, 160, 0.03), None, 1200, 2)
    return fades(at(sec, (0, grip), (0, 0.8 * fib), (0.015, 0.6 * knock)), 0.001, 0.08)


def crack(sec, base):
    click = band(rng.normal(size=int(RATE * 0.006)), 2000, 12000, 2)
    lines = crackle(0.12, lambda t: 2500 * np.exp(-t * 6), 2500, 11000, lambda t: np.exp(-t * 4), size=0.0004)
    partials = [(base * r, a) for r, a in ((1.0, 1.0), (1.47, 0.7), (2.09, 0.55), (2.83, 0.4), (3.61, 0.3))]
    tone = ring(sec, partials, 0.09)
    return at(sec, (0, 0.6 * click), (0, lines), (0.002, 0.6 * tone))


def hurt(i):
    sec = [0.38, 0.34, 0.42][i]
    return fades(crack(sec, [2300, 2650, 2050][i]), 0.001, 0.06)


def death():
    sec = 2.0
    first = crack(0.6, 1900)
    # the pane comes out in pieces: shards striking the carpet, thinning out
    shards = np.zeros(int(RATE * 1.5))
    for k in range(34):
        when = rng.uniform(0.0, 1.0) ** 1.8 * 1.3
        f = rng.uniform(2400, 6500)
        s = ring(0.12, [(f, 1.0), (f * 1.53, 0.6), (f * 2.21, 0.35)], 0.025) * rng.uniform(0.2, 0.8) * (1 - when / 1.6)
        i = int(when * RATE)
        s = s[:len(shards) - i]
        shards[i:i + len(s)] += s
    tinkle = crackle(1.5, lambda t: 220 * np.exp(-t * 2.5), 3000, 11000, lambda t: np.exp(-t * 2), size=0.0005)
    body = band(thump(0.4, 60, 0.08), None, 600, 2)
    return fades(at(sec, (0, first), (0.08, 0.7 * shards), (0.1, 0.5 * tinkle), (0.12, 0.5 * body)), 0.001, 0.2)


# name -> (generators, reference vanilla files, reference played volume, our offset dB, our played volume in Lookalike.java)
WOOL_STEP = [f'step/cloth{i}.ogg' for i in range(1, 5)]
CREAK_ATTACK = [f'mob/creaking/creaking_attack{i}.ogg' for i in range(1, 5)]
PLAYER_HIT = [f'damage/hit{i}.ogg' for i in range(1, 4)]
ENDER_HIT = [f'mob/endermen/hit{i}.ogg' for i in range(1, 5)]
GLASS = [f'random/glass{i}.ogg' for i in range(1, 4)]
SOUNDS = {
    'step': ([lambda i=i: step(i) for i in range(4)], WOOL_STEP, 0.15, +4.0, 0.55),
    'breath': ([breath], CREAK_ATTACK, 1.0, -6.0, 0.8),
    'grab': ([grab], PLAYER_HIT, 1.0, -2.0, 1.0),
    'hurt': ([lambda i=i: hurt(i) for i in range(3)], ENDER_HIT, 1.0, -4.0, 1.0),
    'death': ([death], GLASS, 1.0, -2.0, 1.0),
}
SUBTITLES = {
    'step': 'Footsteps behind you',
    'breath': 'Breathing at your ear',
    'grab': 'Hands close over your eyes',
    'hurt': 'Lookalike hurts',
    'death': 'Lookalike shatters',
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


def build(report=True):
    obj = vanilla()
    made = {}
    entries = {}
    for name, (gens, refs, ref_vol, offset, our_vol) in SOUNDS.items():
        ref = np.mean([punch_db(decode(obj(r))) for r in refs]) + db(ref_vol)
        files = []
        for i, gen in enumerate(gens):
            x = norm(gen())
            # file level so that file + our played volume = reference as played + offset
            gain = 10 ** ((ref + offset - db(our_vol) - punch_db(x)) / 20)
            if gain > 1:
                raise SystemExit(f'{name}: needs gain {gain:.2f} > 1 to reach its level')
            fname = name + (str(i + 1) if len(gens) > 1 else '')
            made[fname] = (x * gain, refs, ref_vol, our_vol)
            write_ogg(x * gain, os.path.join(OUT, fname + '.ogg'))
            files.append('backrooms:entity/lookalike/' + fname)
            if report:
                print(f'{fname:8s} {len(x) / RATE:4.2f} s  peak {db(np.abs(x * gain).max()):6.1f} dBFS  '
                      f'played {punch_db(x * gain) + db(our_vol):6.1f} dB  vs {refs[0].split("/")[-1].rstrip("0123456789.ogg")} {ref:6.1f} ({offset:+.0f})')
        entries['entity.lookalike.' + name] = {'sounds': files, 'subtitle': 'subtitles.backrooms.entity.lookalike.' + name}
    if report:
        print(json.dumps(entries, indent=2))
        print(json.dumps({'subtitles.backrooms.entity.lookalike.' + k: v for k, v in SUBTITLES.items()}, indent=2))
    return made


def check(outdir):
    import matplotlib
    matplotlib.use('Agg')
    import matplotlib.pyplot as plt
    made = build(report=True)
    obj = vanilla()
    os.makedirs(outdir, exist_ok=True)
    names = list(made)
    fig, ax = plt.subplots(len(names), 2, figsize=(13, 1.6 * len(names)), gridspec_kw={'width_ratios': [1, 2]})
    seq = []
    seen = set()
    for r, name in enumerate(names):
        x, refs, ref_vol, our_vol = made[name]
        t = np.arange(len(x)) / RATE
        ax[r, 0].plot(t, x, lw=0.4, color='#5a4a1f')
        ax[r, 0].set_ylim(-1, 1)
        ax[r, 0].set_title(f'{name} {len(x) / RATE:.2f}s', fontsize=8)
        ax[r, 0].axis('off')
        ax[r, 1].specgram(x + 1e-9, NFFT=1024, Fs=RATE, noverlap=768, cmap='Greys', vmin=-130, vmax=-40)
        ax[r, 1].set_ylim(0, 12000)
        ax[r, 1].tick_params(labelsize=6)
        if refs[0] not in seen:
            seen.add(refs[0])
            seq += [decode(obj(refs[0])) * ref_vol, np.zeros(RATE // 3)]
        seq += [x * our_vol, np.zeros(RATE // 3)]
    fig.tight_layout()
    fig.savefig(os.path.join(outdir, 'lookalike-sounds.png'), dpi=100)
    write_ogg(np.concatenate(seq), os.path.join(outdir, 'lookalike-preview.ogg'))


if __name__ == '__main__':
    if len(sys.argv) > 2 and sys.argv[1] == 'check':
        check(sys.argv[2])
    else:
        build()
