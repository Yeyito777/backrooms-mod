"""The Hummer's sounds, made from scratch (no samples): a dusty moth at the fluorescent lights.

  flutter1-3  soft papery wingbeats (~20 beats/s) for about a second, played every 1.5-3.5 s while it flies
  tick1-3     its back tapping the tube: a tiny dry click with a faint glassy ring
  hurt1-2     a short startled flurry
  death       a flurry that slows, thins and settles

Usage:
  python3 tools/creaturesounds/hummer.py            writes src/main/resources/assets/backrooms/sounds/entity/hummer/*.ogg
                                                    and prints the sounds.json entries
  python3 tools/creaturesounds/hummer.py check DIR  also prints how loud each plays in the game next to the Level 0 hum
                                                    and vanilla's parrot flap, bat and silverfish, and writes
                                                    DIR/hummer-sheet.png (waveforms + spectrograms)

Levels: "as played" = the loudest 100 ms RMS (A-weighted) of the file, plus the in-game volume (the
entity's playSound volume x sounds.json volume) and 3 blocks of distance falloff (1 - 3/16). The flutter should sit
well under the hum (about 12 dB), a near moth's tick just under it, and hurt/death about a parrot's flap.
Needs numpy, scipy and ffmpeg with libvorbis.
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
SOUNDS_DIR = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds')
OUT = os.path.join(SOUNDS_DIR, 'entity/hummer')
rng = np.random.default_rng(4242)

# in-game volumes: Hummer.playSound volume for flutter/tick, getSoundVolume() for hurt/death (sounds.json adds none)
GAME_VOLUME = {'flutter': 0.35, 'tick': 1.0, 'hurt': 1.0, 'death': 1.0}
# target "as played" level relative to the Level 0 hum as played (dB)
TARGET_VS_HUM = {'flutter': -14.0, 'tick': -10.0, 'hurt': -6.0, 'death': -8.0}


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


def fade(x, a=0.005, b=0.02):
    x = x.copy()
    na, nb = int(a * RATE), int(b * RATE)
    if na:
        x[:na] *= np.linspace(0, 1, na)
    if nb:
        x[-nb:] *= np.linspace(1, 0, nb)
    return x


def wingbeats(sec, rate_hz, rate_end=None, bright=1.0, jitter=0.12):
    """Soft papery wingbeats: each downstroke a short puff of band noise (dust on scales), the upstroke a weaker one."""
    n = int(RATE * sec)
    t = np.arange(n) / RATE
    rate_end = rate_end or rate_hz
    # beat phase with slowly varying rate (a moth's flight is uneven)
    r = np.linspace(rate_hz, rate_end, n) * (1 + jitter * band(rng.normal(size=n), None, 3, 2) * 8)
    phase = np.cumsum(r) / RATE
    frac = phase % 1.0
    down = np.exp(-frac / 0.10) * (1 - np.exp(-frac / 0.01))
    up = 0.35 * np.exp(-((frac - 0.55) % 1.0) / 0.08) * (1 - np.exp(-((frac - 0.55) % 1.0) / 0.01))
    env = down + up
    noise = rng.normal(size=n)
    air = band(noise, 150, 900 * bright, 2)            # the soft whoomph of air
    scales = band(noise, 1200, 4500 * bright, 2) * 0.35  # the dry papery edge
    return (air + scales) * env


def flutter(i):
    sec = 0.9 + 0.15 * i
    x = wingbeats(sec, 19 + 2 * i, 17 + 2 * i)
    t = np.arange(len(x)) / RATE
    swell = np.sin(np.pi * np.clip(t / sec, 0, 1)) ** 1.5      # passes by and away
    return fade(x * swell, 0.01, 0.08)


def tick(i):
    """A tiny dry tap of a chitin back on the plastic diffuser: click + faint glassy modes."""
    sec = 0.09
    t = tt(sec)
    click = band(rng.normal(size=len(t)), 2500, 9000, 2) * np.exp(-t / 0.0015)
    ring = np.zeros_like(t)
    for f, a, tau in [(2900 + 140 * i, 0.30, 0.012), (4650 + 90 * i, 0.18, 0.008), (7100, 0.08, 0.005)]:
        ring += a * np.sin(2 * np.pi * f * t + rng.uniform(0, 6.28)) * np.exp(-t / tau)
    x = click + ring * np.minimum(1, t / 0.0003)
    # some ticks are a quick double tap
    if i == 2:
        x = x + np.concatenate([np.zeros(int(0.028 * RATE)), 0.6 * x[:len(x) - int(0.028 * RATE)]])
    return fade(x, 0, 0.01)


def hurt(i):
    sec = 0.32
    x = wingbeats(sec, 34 + 4 * i, 26, bright=1.25, jitter=0.2)
    t = np.arange(len(x)) / RATE
    env = np.minimum(1, t / 0.008) * np.exp(-t / 0.11)
    # a soft dusty puff at the hit
    puff = band(rng.normal(size=len(x)), 400, 3000, 2) * np.exp(-t / 0.03) * 0.8
    return fade(x * env + puff, 0, 0.03)


def death():
    sec = 0.85
    x = wingbeats(sec, 30, 8, bright=1.1, jitter=0.25)
    t = np.arange(len(x)) / RATE
    env = np.minimum(1, t / 0.01) * np.exp(-t / 0.32)
    settle = np.zeros_like(t)
    i0 = int(0.7 * RATE)
    tail = np.arange(len(t) - i0) / RATE
    settle[i0:] = band(rng.normal(size=len(tail)), 800, 5000, 2) * np.exp(-tail / 0.01) * 0.25
    return fade(x * env + settle, 0, 0.04)


def made():
    out = {}
    for i in range(3):
        out[f'flutter{i + 1}'] = flutter(i)
        out[f'tick{i + 1}'] = tick(i)
    for i in range(2):
        out[f'hurt{i + 1}'] = hurt(i)
    out['death'] = death()
    return out


# ---------- levels ----------
def a_weight(x):
    """IEC 61672 A-weighting, so the hum's 120 Hz counts as little as the ear hears it."""
    from scipy.signal import bilinear, lfilter
    f1, f2, f3, f4 = 20.598997, 107.65265, 737.86223, 12194.217
    num = [(2 * np.pi * f4) ** 2 * 10 ** (1.9997 / 20), 0, 0, 0, 0]
    den = np.polymul([1, 4 * np.pi * f4, (2 * np.pi * f4) ** 2], [1, 4 * np.pi * f1, (2 * np.pi * f1) ** 2])
    den = np.polymul(np.polymul(den, [1, 2 * np.pi * f3]), [1, 2 * np.pi * f2])
    b, a = bilinear(num, den, RATE)
    return lfilter(b, a, x)


def loud_db(x):
    y = a_weight(x)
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


def db(v):
    return 20 * np.log10(v)


DIST = db(1 - 3 / 16)


def hum_played():
    # the dimension's loop plays at sounds.json volume 0.35, not positional
    return loud_db(decode(os.path.join(SOUNDS_DIR, 'ambient/level_0_hum.ogg'))) + db(0.35)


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


def kind(name):
    return name.rstrip('0123456789')


def build():
    hum = hum_played()
    sounds = made()
    for name, x in sounds.items():
        k = kind(name)
        x = x / (np.abs(x).max() + 1e-12)
        want = hum + TARGET_VS_HUM[k] - db(GAME_VOLUME[k]) - DIST   # file level that plays at the target
        gain = 10 ** ((want - loud_db(x)) / 20)
        if gain > 1:
            raise SystemExit(f'{name}: needs gain {gain:.2f} > 1; raise its game volume instead')
        sounds[name] = x * gain
        write_ogg(sounds[name], os.path.join(OUT, name + '.ogg'))
    entries = {}
    for k in ['flutter', 'tick', 'hurt', 'death']:
        entries[f'entity.hummer.{k}'] = {
            'sounds': [f'backrooms:entity/hummer/{n}' for n in sorted(sounds) if kind(n) == k],
            'subtitle': f'subtitles.backrooms.entity.hummer.{k}',
        }
    print(json.dumps(entries, indent=2))
    return hum, sounds


def check(outdir):
    import matplotlib
    matplotlib.use('Agg')
    import matplotlib.pyplot as plt
    hum, sounds = build()
    obj = vanilla()
    print(f'\n{"sound":14s} {"as played dB":>12s} {"vs hum":>7s} {"peak dBFS":>9s} {"length":>7s}')
    print(f'{"level 0 hum":14s} {hum:12.1f} {0:+7.1f}')
    rows = []
    for name in sounds:
        x = decode(os.path.join(OUT, name + '.ogg'))
        p = loud_db(x) + db(GAME_VOLUME[kind(name)]) + DIST
        rows.append((name, x))
        print(f'{name:14s} {p:12.1f} {p - hum:+7.1f} {db(np.abs(x).max() + 1e-12):9.1f} {len(x) / RATE:6.2f}s')
    # vanilla references at their in-game volumes, same 3-block distance
    for label, path, vol in [('parrot fly', 'mob/parrot/fly1.ogg', 0.15), ('bat hurt', 'mob/bat/hurt1.ogg', 0.1 * 0.8),
                             ('bat takeoff', 'mob/bat/takeoff.ogg', 0.05), ('silverfish hit', 'mob/silverfish/hit1.ogg', 1.0)]:
        x = decode(obj(path))
        p = loud_db(x) + db(vol) + DIST
        print(f'{label:14s} {p:12.1f} {p - hum:+7.1f}   (vanilla, volume {vol})')
    os.makedirs(outdir, exist_ok=True)
    fig, axes = plt.subplots(2, len(rows), figsize=(1.9 * len(rows), 4.4), gridspec_kw={'height_ratios': [1, 2]})
    for i, (name, x) in enumerate(rows):
        t = np.arange(len(x)) / RATE
        axes[0, i].plot(t, x, lw=0.5, color='#1f3a5f')
        axes[0, i].set_ylim(-1, 1)
        axes[0, i].set_title(name, fontsize=8)
        axes[0, i].axis('off')
        axes[1, i].specgram(x + 1e-9, NFFT=512, Fs=RATE, noverlap=384, cmap='Greys', vmin=-130, vmax=-40)
        axes[1, i].set_ylim(0, 10000)
        axes[1, i].tick_params(labelsize=6)
    fig.tight_layout()
    fig.savefig(os.path.join(outdir, 'hummer-sheet.png'), dpi=120)


if __name__ == '__main__':
    if len(sys.argv) > 2 and sys.argv[1] == 'check':
        check(sys.argv[2])
    else:
        build()
