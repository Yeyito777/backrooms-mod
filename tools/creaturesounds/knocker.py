"""The Knocker's sounds, made from scratch (no samples): a scalded eel that lives inside the live steam lines, so
most of what you hear is the pipe.

  knock     something heavy striking the inside of a steam pipe: a dull thud and the iron's ring (it follows you)
  emerge    a wet, rasping hiss as it squeezes out of a cracked joint, with a gurgle under it (the warning)
  bite      jaws snapping shut: a wet crack
  retract   a quick slither back into the pipe ending in a clank
  hurt      a short gurgling squeal
  death     a long squeal sinking into a gurgle, then the pipe ringing as it slides away

Usage:
  python3 tools/creaturesounds/knocker.py            writes src/main/resources/assets/backrooms/sounds/entity/knocker/*.ogg
                                                     and prints the sounds.json entries
  python3 tools/creaturesounds/knocker.py check DIR  also writes DIR/knocker-sheet.png and DIR/knocker-preview.ogg and
                                                     prints loudness next to the vanilla reference (Loom asset cache)

Levels: loudest 400 ms (high-passed at 100 Hz) set against a vanilla sound of a similar job: knock 6 dB under the
zombie's attack on a wooden door (it must carry down a tunnel), emerge level with the creaking's attack, bite
4 dB under the enderman's hit, retract 3 dB under the creaking's deactivate, hurt and death 3-4 dB under the
enderman's. Needs numpy, scipy and ffmpeg with libvorbis.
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
OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds/entity/knocker')
rng = np.random.default_rng(7052)


# ---------- building blocks ----------
def n_of(sec):
    return int(RATE * sec)


def t_of(n):
    return np.arange(n) / RATE


def band(x, lo=None, hi=None, order=4):
    if not lo and not hi:
        return x
    if lo and hi:
        sos = butter(order, [lo, hi], 'bandpass', fs=RATE, output='sos')
    elif lo:
        sos = butter(order, lo, 'highpass', fs=RATE, output='sos')
    else:
        sos = butter(order, hi, 'lowpass', fs=RATE, output='sos')
    return sosfilt(sos, x)


def noise(sec):
    return rng.normal(size=n_of(sec))


def burst(sec, tau, lo=None, hi=None, attack=0.0005):
    n = n_of(sec)
    t = t_of(n)
    env = np.minimum(1, t / attack) * np.exp(-np.maximum(0, t - attack) / tau)
    return band(rng.normal(size=n), lo, hi) * env


def modes(sec, parts, attack=0.0003):
    """Damped sines [(Hz, amplitude, tau s)]: the ring of a struck thing."""
    n = n_of(sec)
    t = t_of(n)
    out = np.zeros(n)
    for f, a, tau in parts:
        out += a * np.sin(2 * np.pi * f * t + rng.uniform(0, 2 * np.pi)) * np.exp(-t / tau)
    return out * np.minimum(1, t / attack)


def at(total, *events):
    out = np.zeros(n_of(total))
    for off, sig in events:
        i = n_of(off)
        sig = sig[:len(out) - i]
        out[i:i + len(sig)] += sig
    return out


def norm(x):
    return x / (np.abs(x).max() + 1e-12)


def fade(x, a=0.004, b=0.03):
    x = x.copy()
    na, nb = n_of(a), n_of(b)
    x[:na] *= np.linspace(0, 1, na)
    x[-nb:] *= np.linspace(1, 0, nb)
    return x


def env(n, points):
    """Piecewise-linear envelope through [(t s, level)]."""
    t = t_of(n)
    ts, vs = zip(*points)
    return np.interp(t, ts, vs)


# ---------- parts ----------
def pipe_ring(sec, base, strength=1.0):
    """A struck iron pipe: a low tube mode and a few inharmonic upper ones, the highs dying first."""
    f = base * rng.uniform(0.97, 1.03)
    return strength * modes(sec, [(f, 1.0, 0.22), (f * 2.76, 0.55, 0.11), (f * 5.40, 0.30, 0.05),
                                  (f * 8.93, 0.14, 0.025), (f * 0.5, 0.35, 0.12)])


def thud(sec=0.25, strength=1.0):
    """A soft heavy body hitting the inside wall: a low bump with a dull knock on top."""
    n = n_of(sec)
    t = t_of(n)
    low = np.sin(2 * np.pi * (70 + 40 * np.exp(-t / 0.02)) * t) * np.exp(-t / 0.05)
    return strength * (low + 0.6 * burst(sec, 0.012, 150, 1200))


def knock():
    base = rng.uniform(260, 340)
    hit = at(0.9, (0, thud(0.5)), (0, 0.55 * pipe_ring(0.9, base)))
    if rng.random() < 0.5:  # a second, smaller knock right after
        return fade(np.tanh(2.5 * norm(at(1.1, (0, hit), (rng.uniform(0.16, 0.22), 0.6 * at(0.8, (0, thud(0.4)), (0, 0.5 * pipe_ring(0.8, base))))))))
    return fade(np.tanh(2.5 * norm(at(1.0, (0, hit)))))


def gurgle(sec, rate=18, lo=150, hi=900):
    """Wet bubbling: short resonant blips at random times."""
    out = np.zeros(n_of(sec))
    t = 0.0
    while t < sec - 0.05:
        f = rng.uniform(lo, hi)
        blip = modes(0.05, [(f, 1.0, 0.012), (f * 1.6, 0.3, 0.008)])
        blip *= np.linspace(1, 1.4, len(blip))
        out = out + at(sec, (t, blip * rng.uniform(0.4, 1.0)))
        t += rng.exponential(1.0 / rate)
    return out


def hiss(sec, lo, hi, shape):
    n = n_of(sec)
    return band(rng.normal(size=n), lo, hi) * env(n, shape)


def rasp(sec, f0, f1, shape):
    """A throaty rasp: a sawtooth-ish buzz sliding f0 -> f1, chopped by noise, through a hollow formant."""
    n = n_of(sec)
    t = t_of(n)
    f = np.linspace(f0, f1, n) * (1 + 0.03 * np.sin(2 * np.pi * 7 * t))
    ph = np.cumsum(f) / RATE
    saw = 2 * (ph % 1) - 1
    x = saw * (0.6 + 0.4 * band(rng.normal(size=n), 20, 120)) * env(n, shape)
    return band(x, 300, 3200)


def emerge():
    sec = 0.9
    return fade(norm(hiss(sec, 1800, 9000, [(0, 0), (0.05, 1), (0.6, 0.8), (0.9, 0)]) * 0.8
                     + rasp(sec, 95, 70, [(0, 0), (0.1, 0.9), (0.7, 0.7), (0.9, 0)])
                     + 0.6 * gurgle(sec, 24)))


def bite():
    snap = at(0.2, (0, burst(0.12, 0.01, 800, 6000)), (0, 0.8 * burst(0.2, 0.03, 120, 900)))
    return fade(np.tanh(3.0 * norm(at(0.45, (0, snap), (0.01, 0.4 * gurgle(0.3, 30, 200, 1200))))))


def retract():
    sec = 0.7
    slither = hiss(sec, 300, 2500, [(0, 0.2), (0.1, 1), (0.45, 0.6), (0.6, 0)]) * 0.5 + 0.4 * gurgle(sec, 14)
    return fade(at(sec + 0.6, (0, slither), (0.52, 0.5 * at(0.6, (0, thud(0.3, 0.6)), (0, 0.5 * pipe_ring(0.6, rng.uniform(260, 340)))))))


def squeal(sec, f0, f1, shape):
    n = n_of(sec)
    t = t_of(n)
    f = np.linspace(f0, f1, n) * (1 + 0.04 * np.sin(2 * np.pi * 11 * t))
    ph = 2 * np.pi * np.cumsum(f) / RATE
    x = (np.sin(ph) + 0.5 * np.sin(2 * ph) + 0.3 * np.sin(3.1 * ph)) * env(n, shape)
    return band(x * (0.7 + 0.3 * rng.normal(size=n)), 250, 5000)


def hurt():
    return fade(norm(squeal(0.35, rng.uniform(900, 1100), 600, [(0, 0), (0.02, 1), (0.25, 0.6), (0.35, 0)])
                     + 0.5 * gurgle(0.35, 30)))


def death():
    sec = 1.8
    x = squeal(1.1, 1000, 380, [(0, 0), (0.03, 1), (0.7, 0.5), (1.1, 0)])
    return fade(norm(at(sec, (0, x), (0.3, 0.8 * gurgle(1.2, 20, 100, 600)),
                        (1.15, 0.4 * pipe_ring(0.65, 280)))))


# name -> (generator, variants, vanilla reference, offset dB, sounds.json volume)
SOUNDS = {
    'knock': (knock, 4, 'mob/zombie/wood1.ogg', -6.0, 1.0),
    'emerge': (emerge, 2, 'mob/creaking/creaking_attack1.ogg', 0.0, 1.0),
    'bite': (bite, 2, 'mob/endermen/hit1.ogg', -4.0, 1.0),
    'retract': (retract, 2, 'mob/creaking/creaking_deactivate.ogg', -3.0, 1.0),
    'hurt': (hurt, 2, 'mob/endermen/hit2.ogg', -3.0, 1.0),
    'death': (death, 1, 'mob/endermen/death.ogg', -4.0, 1.0),
}
SUBTITLES = {
    'knock': 'Knocking in the pipes', 'emerge': 'Knocker hisses', 'bite': 'Knocker bites', 'retract': 'Knocker slithers',
    'hurt': 'Knocker hurts', 'death': 'Knocker dies',
}


# ---------- levels and files ----------
def loud_db(x):
    """Loudness of a short sound: the loudest 400 ms RMS after a gentle high-pass at 100 Hz."""
    y = band(x, lo=100, order=2)
    w = n_of(0.4)
    if len(y) <= w:
        return 10 * np.log10(np.mean(y ** 2) + 1e-12)
    c = np.cumsum(np.concatenate([[0], y ** 2]))
    return 10 * np.log10(((c[w:] - c[:-w]) / w).max() + 1e-12)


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
    for name, (gen, variants, ref, offset, _) in SOUNDS.items():
        target = loud_db(decode(obj(ref))) + offset
        for i in range(1, variants + 1):
            x = norm(gen())
            gain = 10 ** ((target - loud_db(x)) / 20)
            if gain > 1:
                raise SystemExit(f'{name}{i}: needs gain {gain:.2f} > 1 to reach its level')
            made[f'{name}{i}'] = (x * gain, ref)
            write_ogg(x * gain, os.path.join(OUT, f'{name}{i}.ogg'))
    return obj, made


def sounds_json():
    out = {}
    for name, (_, variants, _, _, volume) in SOUNDS.items():
        entries = [f'backrooms:entity/knocker/{name}{i}' if volume == 1.0 else {'name': f'backrooms:entity/knocker/{name}{i}', 'volume': volume}
                   for i in range(1, variants + 1)]
        out[f'entity.knocker.{name}'] = {'sounds': entries, 'subtitle': f'subtitles.backrooms.entity.knocker.{name}'}
    return out


def check(outdir):
    import matplotlib
    matplotlib.use('Agg')
    import matplotlib.pyplot as plt
    obj, made = build()
    os.makedirs(outdir, exist_ok=True)
    print(f'{"sound":10s} {"loud dB":>8s} {"vs ref":>7s} {"peak dBFS":>10s} {"length":>7s}  reference')
    for name, (x, ref) in made.items():
        x = decode(os.path.join(OUT, name + '.ogg'))
        r = loud_db(decode(obj(ref)))
        print(f'{name:10s} {loud_db(x):8.1f} {loud_db(x) - r:+7.1f} {20 * np.log10(np.abs(x).max() + 1e-12):10.1f} {len(x) / RATE:6.2f}s  {ref} ({r:.1f})')
    names = list(made)
    fig, axes = plt.subplots(2, len(names), figsize=(2.0 * len(names), 4.6), gridspec_kw={'height_ratios': [1, 2]})
    for i, name in enumerate(names):
        x = decode(os.path.join(OUT, name + '.ogg'))
        axes[0, i].plot(np.arange(len(x)) / RATE, x, lw=0.5, color='#1f3a5f')
        axes[0, i].set_ylim(-1, 1)
        axes[0, i].set_title(name, fontsize=8)
        axes[1, i].specgram(x + 1e-9, NFFT=512, Fs=RATE, noverlap=384, cmap='magma', vmin=-120)
        axes[1, i].set_ylim(0, 10000)
        for a in axes[:, i]:
            a.tick_params(labelsize=6)
    fig.tight_layout()
    fig.savefig(os.path.join(outdir, 'knocker-sheet.png'), dpi=110)
    # listen-through: each vanilla reference then ours, with gaps
    seq = []
    for name, (x, ref) in made.items():
        seq += [decode(obj(ref)), np.zeros(n_of(0.4)), decode(os.path.join(OUT, name + '.ogg')), np.zeros(n_of(0.8))]
    write_ogg(np.concatenate(seq), os.path.join(outdir, 'knocker-preview.ogg'))


if __name__ == '__main__':
    if len(sys.argv) > 2 and sys.argv[1] == 'check':
        check(sys.argv[2])
    else:
        build()
    print(json.dumps(sounds_json(), indent=2))
    print(json.dumps({f'subtitles.backrooms.entity.knocker.{k}': v for k, v in SUBTITLES.items()}, indent=2))
