"""The Tenant's sounds, made from scratch (no samples): wallpaper that stood up.

  move1-4   it moves unseen: a sheet of paper dragged along a wall with a dry wallboard creak under it, faint
  windup    adjacent and unseen, before it strikes: wallpaper peeling off, tearing faster and brighter (0.7 s, the
            same as Tenant.WINDUP), so a player who hears it has time to turn round
  strike    the hit: a stiff sheet snapping and a dull body thump
  hurt1-3   paper crushed in a fist, a short creak
  death     a long tear down a wall, a crumple, and the sheet settling on the carpet

Usage:
  python3 tools/creaturesounds/tenant.py            writes src/main/resources/assets/backrooms/sounds/entity/tenant/*.ogg
                                                    and prints the sounds.json entries
  python3 tools/creaturesounds/tenant.py check DIR  also writes DIR/tenant-sounds.png (waveforms + spectrograms) and
                                                    DIR/tenant-preview.ogg (each vanilla reference then ours, at played level)

Levels are set against vanilla mob sounds as they play in the game (file loudness x the volume the game plays them
at): the creaking's steps (0.15) for move, its attack for windup and strike, the enderman's hurt and death for ours.
LEVELS holds each sound's offset in dB from its reference and the volume Tenant.java plays it at.
Needs numpy, scipy and ffmpeg with libvorbis (matplotlib for check).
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
OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds/entity/tenant')
rng = np.random.default_rng(2741)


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
def move(i):
    sec = [0.55, 0.48, 0.62, 0.5][i]
    swell = lambda t: np.sin(np.pi * np.clip(t, 0, 1)) ** 1.5
    drag = paper(sec, 900 + 150 * i, 5200 - 300 * i, swell, grain=0.8)
    fib = crackle(sec, lambda t: 90 + 160 * np.sin(np.pi * t), 1500, 7000, swell)
    cr = creak(sec * 0.7, 38 + 9 * i, 55 + 6 * i, [(520 + 60 * i, 6), (1150, 8)], lambda t: np.sin(np.pi * t) ** 2)
    return fades(at(sec, (0, drag), (0, 0.6 * fib), (sec * 0.15, 0.9 * cr)))


def windup():
    sec = 0.70
    rise = lambda t: 0.25 + 0.75 * t ** 1.6
    tear = paper(sec, 700, 6500, rise, grain=1.0)
    tear_hi = paper(sec, 2500, 9000, lambda t: t ** 2.5, grain=1.0)
    fib = crackle(sec, lambda t: 60 + 900 * t ** 2, 1200, 8000, rise)
    cr = creak(sec, 22, 70, [(380, 5), (900, 7)], lambda t: 0.6 + 0.4 * t)
    x = at(sec, (0, tear), (0, 0.6 * tear_hi), (0, 0.9 * fib), (0, 0.45 * cr))
    return fades(x, 0.03, 0.012)


def strike():
    sec = 0.4
    snap = paper(0.05, 1200, 9000, lambda t: np.exp(-t * 5), grain=0.3)
    crack = crackle(0.08, lambda t: 3000 * np.exp(-t * 4), 1500, 9000, lambda t: np.exp(-t * 3))
    body = band(thump(0.3, 95, 0.06) + 0.5 * thump(0.3, 170, 0.035), None, 1500, 2)
    flap = fades(paper(0.25, 500, 3500, lambda t: np.exp(-t * 6), grain=0.9), 0.002, 0.08)
    return fades(at(sec, (0, snap), (0, 0.8 * crack), (0.004, 0.9 * body), (0.02, 0.35 * flap)), 0.001, 0.05)


def hurt(i):
    sec = [0.42, 0.36, 0.46][i]
    env = lambda t: np.exp(-t * 3.5) * np.minimum(1, t * 30)
    crush = crackle(sec, lambda t: 2500 * np.exp(-t * 3), 900, 7000, env, size=0.0012)
    rustle = paper(sec, 600, 4500, env, grain=1.0)
    cr = creak(sec * 0.6, 60 + 10 * i, 32, [(430 + 50 * i, 5), (980, 7)], lambda t: np.sin(np.pi * t) ** 0.7)
    return fades(at(sec, (0, crush), (0, 0.55 * rustle), (0.04, 0.6 * cr)), 0.002, 0.04)


def death():
    sec = 1.9
    # one long tear down the wall
    tear_env = lambda t: np.clip(t * 6, 0, 1) * (1 - np.clip((t - 0.75) * 4, 0, 1))
    tear = paper(1.1, 600, 6000, tear_env, grain=1.0)
    fib = crackle(1.1, lambda t: 400 + 500 * np.sin(np.pi * t), 1000, 8000, tear_env)
    cr = creak(1.0, 45, 18, [(300, 5), (720, 6), (1300, 8)], lambda t: np.sin(np.pi * t) ** 0.8)
    # crumple
    crump = crackle(0.45, lambda t: 2200 * np.exp(-t * 2), 800, 6000, lambda t: np.exp(-t * 3), size=0.0015)
    # the sheet settles on the carpet
    settle = paper(0.5, 200, 1800, lambda t: np.sin(np.pi * t) ** 2 * (1 - t), grain=0.5)
    flop = band(thump(0.3, 70, 0.07), None, 800, 2)
    x = at(sec, (0, tear), (0, 0.7 * fib), (0.05, 0.6 * cr), (1.0, crump), (1.25, 0.5 * settle), (1.3, 0.7 * flop))
    return fades(x, 0.01, 0.12)


# name -> (generator, reference vanilla files, reference played volume, our offset dB, our played volume in Tenant.java)
CREAK_STEP = [f'mob/creaking/creaking_step{i}.ogg' for i in range(1, 6)]
CREAK_ATTACK = [f'mob/creaking/creaking_attack{i}.ogg' for i in range(1, 5)]
ENDER_HIT = [f'mob/endermen/hit{i}.ogg' for i in range(1, 5)]
SOUNDS = {
    'move': ([lambda i=i: move(i) for i in range(4)], CREAK_STEP, 0.15, +2.0, 0.45),
    'windup': ([windup], CREAK_ATTACK, 1.0, -4.0, 0.9),
    'strike': ([strike], CREAK_ATTACK, 1.0, 0.0, 1.0),
    'hurt': ([lambda i=i: hurt(i) for i in range(3)], ENDER_HIT, 1.0, -2.0, 1.0),
    'death': ([death], ['mob/endermen/death.ogg'], 1.0, -4.0, 1.0),
}
SUBTITLES = {
    'move': 'Paper rustles',
    'windup': 'Wallpaper tears',
    'strike': 'Tenant strikes',
    'hurt': 'Tenant hurts',
    'death': 'Tenant dies',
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
            files.append('backrooms:entity/tenant/' + fname)
            if report:
                print(f'{fname:8s} {len(x) / RATE:4.2f} s  peak {db(np.abs(x * gain).max()):6.1f} dBFS  '
                      f'played {punch_db(x * gain) + db(our_vol):6.1f} dB  vs {refs[0].split("/")[-1].rstrip("0123456789.ogg")} {ref:6.1f} ({offset:+.0f})')
        entries['entity.tenant.' + name] = {'sounds': files, 'subtitle': 'subtitles.backrooms.entity.tenant.' + name}
    if report:
        print(json.dumps(entries, indent=2))
        print(json.dumps({'subtitles.backrooms.entity.tenant.' + k: v for k, v in SUBTITLES.items()}, indent=2))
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
    fig.savefig(os.path.join(outdir, 'tenant-sounds.png'), dpi=100)
    write_ogg(np.concatenate(seq), os.path.join(outdir, 'tenant-preview.ogg'))


if __name__ == '__main__':
    if len(sys.argv) > 2 and sys.argv[1] == 'check':
        check(sys.argv[2])
    else:
        build()
