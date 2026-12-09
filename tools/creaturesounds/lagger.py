"""The Lagger's sounds, made from scratch (no samples): a soft pale slug hanging under the warm steam lines.

  squelch1-3  ambient while it clings, and when someone passes under it: a small wet suck
  peel1-2     its line went cold: the sole tears off the pipe, wet, with a few pops
  plop1-2     it lands on the floor: a soft heavy slap
  hurt1-2     a slap and a quick suck
  death       a long suck running down, a few last pops

Usage:
  python3 tools/creaturesounds/lagger.py   writes src/main/resources/assets/backrooms/sounds/entity/lagger/*.ogg and
                                           prints the sounds.json entries

Levels are set against vanilla's small slime and silverfish as they play in the game, the way stowaway.py does.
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
OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds/entity/lagger')
rng = np.random.default_rng(2027)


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


def squelch(i):
    sec = 0.45 + 0.1 * i
    a = suck(0.3 + 0.05 * i, 700 + 150 * i, 260)
    return fades(at(sec, (0, a), (0.18 + 0.05 * i, bubble(500 + 120 * i) * 0.5)), 0.01, 0.08)


def peel(i):
    """Letting go: a long wet tearing suck, a few pops along it as the sole comes off."""
    sec = 0.8
    tear = suck(0.65, 1600 + 200 * i, 500, 0.5) * 0.9
    tear += band(noise(0.65), 2000, 6000) * np.exp(-((tt(0.65) - 0.3) / 0.15) ** 2) * 0.15
    pops = [(0.1 + 0.15 * k + 0.03 * i, bubble(700 + 200 * k) * 0.6) for k in range(3)]
    return fades(at(sec, (0, tear), *pops), 0.01, 0.1)


def plop(i):
    """On the floor: a soft heavy wet slap."""
    sec = 0.4
    slap = band(noise(0.06), 300, 3500) * np.exp(-tt(0.06) / 0.012)
    body = thump(0.2, 95 + 15 * i, 0.04)
    wet = suck(0.2, 500, 200) * 0.5
    return fades(at(sec, (0, slap), (0, body * 0.9), (0.02, wet)), 0.001, 0.08)


def hurt(i):
    sec = 0.35
    a = suck(0.18, 1200 + 300 * i, 600, 0.3)
    return fades(at(sec, (0, plop(i)[:int(0.12 * RATE)] * 0.6), (0.02, a)), 0.001, 0.06)


def death():
    sec = 1.0
    a = suck(0.7, 900, 180, 0.4) * np.exp(-tt(0.7) / 0.35)
    pops = [(0.15 + 0.12 * k, bubble(450 - 60 * k) * (0.5 - 0.1 * k)) for k in range(4)]
    return fades(at(sec, (0, plop(0)[:int(0.15 * RATE)] * 0.6), (0.05, a), *pops), 0.001, 0.2)


# name -> (generator, reference vanilla files, reference played volume, our offset dB, our played volume in Lagger.java)
SL = [f'mob/slime/small{i}.ogg' for i in range(1, 6)]
SF_HIT = [f'mob/silverfish/hit{i}.ogg' for i in range(1, 4)]
SOUNDS = {
    'squelch': ([lambda i=i: squelch(i) for i in range(3)], SL, 1.0, -10.0, 0.4),
    'peel': ([lambda i=i: peel(i) for i in range(2)], SL, 1.0, -4.0, 0.7),
    'plop': ([lambda i=i: plop(i) for i in range(2)], SL, 1.0, -4.0, 0.8),
    'hurt': ([lambda i=i: hurt(i) for i in range(2)], SF_HIT, 1.0, -9.0, 0.4),
    'death': ([death], ['mob/silverfish/kill.ogg'], 1.0, -10.0, 0.4),
}
SUBTITLES = {
    'squelch': 'Something squelches overhead',
    'peel': 'Something peels off a pipe',
    'plop': 'Something drops wetly',
    'hurt': 'Lagger hurts',
    'death': 'Lagger dies',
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
            files.append('backrooms:entity/lagger/' + fname)
            print(f'{fname:9s} {len(x) / RATE:4.2f} s  peak {db(np.abs(x * gain).max()):6.1f} dBFS  '
                  f'played {punch_db(x * gain) + db(our_vol):6.1f} dB  vs ref {ref:6.1f} ({offset:+.0f})')
        entries['entity.lagger.' + name] = {'sounds': files, 'subtitle': 'subtitles.backrooms.entity.lagger.' + name}
    print(json.dumps(entries, indent=2))
    print(json.dumps({'subtitles.backrooms.entity.lagger.' + k: v for k, v in SUBTITLES.items()}, indent=2))
    return entries


if __name__ == '__main__':
    build()
