"""The Vacancy's sounds, made from scratch (no samples): a room that is alive.

  seal      the doorways grow shut: wallboard stretching like skin, a wet closing, a soft thud as it meets
  beat      its heart: a low, wet lub-dub (played on every beat; it races as the room closes in)
  inhale    the walls drawing in a breath: a slow, enormous airy swell over a stretching creak (3 s)
  exhale    letting it out: a falling breath with a wet flutter in it (2 s)
  close     a wall sliding in a block: a deep wallboard groan and a dragging scrape (1.5 s, Vacancy.SLIDE)
  squeeze   the room crushing in on you: creaks, breaking fibres, a dull crush
  swallow   it keeps what you carry: one deep gulp
  hurt1-3   the heart struck: a wet squelch and the room flinching
  death     a long deflating breath, the groan falling away, the walls settling

Usage:
  python3 tools/creaturesounds/vacancy.py            writes src/main/resources/assets/backrooms/sounds/entity/vacancy/*.ogg
                                                     and prints the sounds.json entries
  python3 tools/creaturesounds/vacancy.py check DIR  also writes DIR/vacancy-sounds.png and DIR/vacancy-preview.ogg

Levels are set against vanilla sounds as they play in the game (file loudness x played volume): the warden's
heartbeat, listening, hurt and death, the creaking's attack, eating. Needs numpy, scipy and ffmpeg with libvorbis.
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
OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds/entity/vacancy')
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
def wet(sec, lo, hi, env, rate=18.0):
    """Wet tissue: band noise chopped by a fast uneven flutter."""
    n = int(RATE * sec)
    t = np.arange(n) / RATE
    flut = 0.5 + 0.5 * np.sin(2 * np.pi * rate * t + 3 * band(rng.normal(size=n), None, 6, 2))
    return band(rng.normal(size=n), lo, hi) * flut ** 2 * env(t / sec)


def breath(sec, lo, hi, env):
    n = int(RATE * sec)
    t = np.arange(n) / RATE / sec
    x = band(rng.normal(size=n), lo, hi, 2)
    return x * (1 + 0.3 * band(rng.normal(size=n), None, 4, 2) / 0.05) * env(t)


def beat():
    lub = norm(band(thump(0.22, 52, 0.06), None, 400, 2)) + 0.6 * norm(thump(0.22, 118, 0.04)) + 0.6 * norm(wet(0.22, 150, 900, lambda t: np.exp(-t * 8)))
    dub = norm(band(thump(0.2, 46, 0.05), None, 350, 2)) + 0.5 * norm(thump(0.2, 104, 0.035)) + 0.5 * norm(wet(0.2, 120, 800, lambda t: np.exp(-t * 9)))
    return fades(at(0.5, (0, lub), (0.17, 0.75 * dub)), 0.002, 0.08)


def inhale():
    sec = 3.0
    air = breath(sec, 70, 700, lambda t: np.sin(np.pi * np.clip(t * 1.15, 0, 1)) ** 1.5)
    stretch = creak(sec, 9, 16, [(110, 4), (240, 5), (520, 6)], lambda t: 0.5 * np.sin(np.pi * t) ** 2)
    return fades(air + 0.35 * norm(stretch) * np.abs(air).max(), 0.2, 0.4)


def exhale():
    sec = 2.2
    air = breath(sec, 50, 450, lambda t: (1 - t) ** 1.4 * np.minimum(1, t * 12))
    flutter = wet(sec, 80, 400, lambda t: (1 - t) ** 2 * 0.6, rate=11)
    return fades(air + 0.5 * flutter * np.abs(air).max() / (np.abs(flutter).max() + 1e-9), 0.05, 0.4)


def seal():
    sec = 1.1
    stretch = creak(sec, 14, 40, [(90, 3), (200, 4), (460, 5)], lambda t: np.sin(np.pi * np.clip(t * 1.1, 0, 1)))
    squelch = wet(sec, 250, 1800, lambda t: np.clip((t - 0.35) * 4, 0, 1) * np.exp(-np.clip(t - 0.6, 0, None) * 6), rate=24)
    thud = band(thump(0.3, 60, 0.07), None, 500, 2)
    x = at(sec, (0, norm(stretch)), (0, 0.6 * norm(squelch)), (0.82, 0.9 * norm(thud)))
    return fades(x, 0.02, 0.1)


def close():
    sec = 1.6
    groan = creak(sec, 30, 17, [(70, 3), (150, 4), (330, 5)], lambda t: np.sin(np.pi * t) ** 0.7)
    scrape = paper(sec, 150, 1400, lambda t: 0.5 * np.sin(np.pi * t) ** 2, grain=0.8)
    return fades(norm(groan) + 0.4 * norm(scrape), 0.05, 0.2)


def squeeze():
    sec = 1.0
    cr = creak(sec, 40, 70, [(120, 3), (300, 4), (700, 6)], lambda t: np.sin(np.pi * np.clip(t * 1.3, 0, 1)))
    fib = crackle(sec, lambda t: 40 + 300 * t, 500, 5000, lambda t: np.sin(np.pi * t))
    crush = band(thump(0.4, 45, 0.12), None, 400, 2)
    x = at(sec, (0, norm(cr)), (0.1, 0.5 * norm(fib)), (0.45, norm(crush)))
    return fades(x, 0.01, 0.12)


def swallow():
    sec = 1.2
    t = tt(0.7)
    f = 220 * np.exp(-t * 2.6) + 50
    gulp = np.sin(2 * np.pi * np.cumsum(f) / RATE) * np.exp(-t * 3) * np.minimum(1, t * 40)
    body = wet(0.7, 100, 900, lambda u: np.exp(-u * 4), rate=14)
    x = at(sec, (0.05, norm(gulp)), (0.05, 0.5 * norm(body)), (0.55, 0.6 * norm(band(thump(0.4, 40, 0.1), None, 300, 2))))
    return fades(x, 0.01, 0.15)


def hurt(i):
    sec = 0.6
    sq = wet(sec, 200 + 60 * i, 1600, lambda t: np.exp(-t * (5 + i)), rate=20 + 4 * i)
    fl = creak(sec, 30 + 6 * i, 20, [(90, 3), (210, 4)], lambda t: np.exp(-t * 4))
    return fades(norm(sq) + 0.6 * norm(fl), 0.003, 0.1)


def death():
    sec = 3.2
    air = breath(sec, 40, 500, lambda t: np.minimum(1, t * 8) * (1 - t) ** 1.2)
    groan = creak(sec, 26, 6, [(60, 3), (130, 4), (280, 5)], lambda t: (1 - t) ** 0.8 * np.minimum(1, t * 6))
    settle = crackle(1.0, lambda t: 30 * (1 - t), 300, 3000, lambda t: 1 - t)
    x = at(sec, (0, norm(air)), (0.1, 0.7 * norm(groan)), (2.0, 0.3 * norm(settle)))
    return fades(x, 0.03, 0.3)


# name -> (generator, reference vanilla files, reference played volume, our offset dB, our played volume in Vacancy.java)
WARDEN_BEAT = [f'mob/warden/heartbeat_{i}.ogg' for i in range(1, 5)]
WARDEN_LISTEN = [f'mob/warden/listening_{i}.ogg' for i in range(1, 6)]
WARDEN_HURT = [f'mob/warden/hurt_{i}.ogg' for i in range(1, 5)]
CREAK_ATTACK = [f'mob/creaking/creaking_attack{i}.ogg' for i in range(1, 5)]
SOUNDS = {
    'seal': ([seal], CREAK_ATTACK, 1.0, -2.0, 1.0),
    'beat': ([beat], WARDEN_BEAT, 1.0, -1.0, 1.0),
    'inhale': ([inhale], WARDEN_LISTEN, 1.0, -4.0, 1.0),
    'exhale': ([exhale], WARDEN_LISTEN, 1.0, -4.0, 1.0),
    'close': ([close], CREAK_ATTACK, 1.0, -2.0, 1.0),
    'squeeze': ([squeeze], CREAK_ATTACK, 1.0, +1.0, 1.2),
    'swallow': ([swallow], [f'random/eat{i}.ogg' for i in range(1, 4)], 1.0, +2.0, 1.2),
    'hurt': ([lambda i=i: hurt(i) for i in range(3)], WARDEN_HURT, 1.0, -3.0, 1.0),
    'death': ([death], ['mob/warden/death_1.ogg', 'mob/warden/death_2.ogg'], 1.0, -4.0, 1.0),
}
SUBTITLES = {
    'seal': 'Doorway grows shut',
    'beat': 'Heart beats',
    'inhale': 'Walls breathe in',
    'exhale': 'Walls breathe out',
    'close': 'Wall closes in',
    'squeeze': 'Room squeezes',
    'swallow': 'Room swallows',
    'hurt': 'Heart hurts',
    'death': 'Room dies',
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
            files.append('backrooms:entity/vacancy/' + fname)
            if report:
                print(f'{fname:8s} {len(x) / RATE:4.2f} s  peak {db(np.abs(x * gain).max()):6.1f} dBFS  '
                      f'played {punch_db(x * gain) + db(our_vol):6.1f} dB  vs {refs[0].split("/")[-1].rstrip("0123456789.ogg")} {ref:6.1f} ({offset:+.0f})')
        entries['entity.vacancy.' + name] = {'sounds': files, 'subtitle': 'subtitles.backrooms.entity.vacancy.' + name}
    if report:
        print(json.dumps(entries, indent=2))
        print(json.dumps({'subtitles.backrooms.entity.vacancy.' + k: v for k, v in SUBTITLES.items()}, indent=2))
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
    fig.savefig(os.path.join(outdir, 'vacancy-sounds.png'), dpi=100)
    write_ogg(np.concatenate(seq), os.path.join(outdir, 'vacancy-preview.ogg'))


if __name__ == '__main__':
    if len(sys.argv) > 2 and sys.argv[1] == 'check':
        check(sys.argv[2])
    else:
        build()
