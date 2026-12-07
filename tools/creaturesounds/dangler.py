"""The Dangler's sounds, made from scratch (no samples): it lies on the drop ceiling, so most of what you hear is the
ceiling itself.

  creak     the T-bar grid and a loose tile taking its weight as it sways (idle, rare and faint)
  reach     a quick dry rush of long arms swinging down through the air, after a tick of the grid as it pulls back
  grab      the claws snapping shut: a dry slap and a fistful of cloth
  retract   a scrape back up through the hole, ending in a knock as it settles on the grid
  hurt      a dry, sharp hiss through the nose (it has no mouth) and the grid jolting
  death     a long falling hiss, then the body slumping over the tiles

Usage:
  python3 tools/creaturesounds/dangler.py            writes src/main/resources/assets/backrooms/sounds/entity/dangler/*.ogg
                                                     and prints the sounds.json entries
  python3 tools/creaturesounds/dangler.py check DIR  also writes DIR/dangler-sheet.png (waveform + spectrogram each),
                                                     DIR/dangler-preview.ogg, and prints loudness next to the vanilla
                                                     reference each one is levelled against (needs the Loom asset cache)

Levels: each sound is scaled so its loudest 400 ms (high-passed at 100 Hz) sits at a set offset from a vanilla
sound of a similar job: creak 9 dB under the creaking's idle (faint: you notice it in a quiet room), reach level with
the creaking's attack, grab 4.5 dB and hurt 3 dB under the enderman's hit (both are mostly attack, so a 400 ms RMS
reads them low), retract 2 dB under the creaking's deactivate, death 4 dB under the enderman's death.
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
OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds/entity/dangler')
rng = np.random.default_rng(7051)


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
def grid_tick(strength=1.0):
    """The aluminium T-bar grid: a small bright tick with a short metallic ring."""
    f0 = rng.uniform(900, 1300)
    ring = modes(0.12, [(f0, 1, 0.025), (f0 * 2.31, 0.5, 0.015), (f0 * 3.9, 0.25, 0.008)])
    return strength * (0.6 * ring + 0.5 * burst(0.12, 0.004, 1500, 7000))


def stick_slip(sec, rate_lo, rate_hi, lo, hi, grain=0.004):
    """Friction: a train of tiny irregular impulses whose rate drifts from rate_lo to rate_hi, through a resonance."""
    n = n_of(sec)
    out = np.zeros(n)
    t = 0.0
    while t < sec:
        f = rate_lo + (rate_hi - rate_lo) * (t / sec)
        i = n_of(t)
        g = burst(grain * 3, grain, attack=0.0002)
        out[i:i + len(g)] += rng.uniform(0.4, 1.0) * g[:n - i]
        t += rng.uniform(0.6, 1.4) / f
    return band(out, lo, hi, order=2)


def tile_rub(sec):
    """Mineral-fibre tile shifting in its frame: soft, papery, dull."""
    return band(noise(sec), 300, 2400, order=2) * env(n_of(sec), [(0, 0), (sec * 0.3, 1), (sec, 0)])


# ---------- sounds ----------
def creak():
    sec = rng.uniform(1.3, 1.8)
    n = n_of(sec)
    # the grid groans under a slow shift of weight: stick-slip at a slowly rising then falling rate
    groan = stick_slip(sec, rng.uniform(18, 26), rng.uniform(40, 60), rng.uniform(380, 520), rng.uniform(1300, 1700))
    groan *= env(n, [(0, 0), (0.15, 0.8), (sec * 0.55, 1), (sec, 0)])
    rub = 0.25 * tile_rub(sec)
    ticks = [(rng.uniform(0.1, sec - 0.2), grid_tick(rng.uniform(0.2, 0.5))) for _ in range(2)]
    return fade(at(sec, (0, groan), (0, rub), *ticks))


def reach():
    sec = 0.7
    # 0.25 s pulling back: a light grid tick and a breath of tile; then the lurch, a dry rush that swells and stops dead
    pre = at(0.25, (0.02, grid_tick(0.35)), (0, 0.25 * tile_rub(0.25)))
    rn = n_of(0.42)
    t = t_of(rn)
    centre = 500 + 2200 * np.clip(t / 0.3, 0, 1)
    rush = np.zeros(rn)
    src = rng.normal(size=rn)
    # a moving band: sum of three fixed bands crossfaded by the rising centre
    for c in (600, 1400, 2800):
        w = np.exp(-((np.log(centre) - np.log(c)) ** 2) / 0.35)
        rush += band(src, c * 0.6, c * 1.6, order=2) * w
    rush *= env(rn, [(0, 0), (0.22, 1), (0.30, 0.9), (0.36, 0.15), (0.42, 0)])
    return fade(at(sec, (0, pre), (0.2, rush)), b=0.02)


def grab():
    sec = 0.4
    slap = burst(0.08, 0.012, 150, 3000) + 0.6 * modes(0.08, [(180, 1, 0.02), (260, 0.5, 0.015)])
    cloth = band(noise(0.25), 700, 5000, order=2) * env(n_of(0.25), [(0, 0), (0.01, 1), (0.05, 0.5), (0.25, 0)])
    crunch = stick_slip(0.2, 120, 60, 1500, 6000, grain=0.0015) * env(n_of(0.2), [(0, 1), (0.2, 0)])
    return fade(at(sec, (0, slap), (0.01, 0.5 * cloth), (0.03, 0.4 * crunch)), a=0.0005)


def retract():
    sec = 1.05
    n = n_of(0.8)
    # skin and knuckles dragged up over the tile edge: rough friction, rate falling as it slows, pitch rising
    scrape = stick_slip(0.8, 90, 35, 600, 3200, grain=0.0025)
    scrape += 0.35 * band(noise(0.8), 1200, 5000, order=2)
    scrape *= env(n, [(0, 0), (0.05, 1), (0.5, 0.8), (0.8, 0)])
    knock = modes(0.25, [(140, 1, 0.05), (310, 0.4, 0.03)]) + 0.5 * burst(0.25, 0.02, 100, 1200)
    return fade(at(sec, (0, scrape), (0.72, 0.7 * knock), (0.75, grid_tick(0.6)), (0.86, grid_tick(0.3))))


def hiss(sec, lo, hi, shape):
    x = band(noise(sec), lo, hi, order=2)
    # a narrow nasal resonance on top
    f = rng.uniform(2600, 3400)
    x += 0.7 * band(noise(sec), f * 0.9, f * 1.1, order=2)
    return x * env(n_of(sec), shape)


def hurt():
    sec = 0.45
    h = hiss(0.35, 900, 7000, [(0, 0), (0.015, 1), (0.08, 0.7), (0.35, 0)])
    jolt = at(0.2, (0, grid_tick(0.8)), (0.04, grid_tick(0.4)))
    return fade(at(sec, (0, h), (0.005, 0.6 * jolt)))


def death():
    sec = 1.9
    h = hiss(1.1, 600, 6000, [(0, 0), (0.03, 1), (0.4, 0.6), (1.1, 0)])
    # pitch of the hiss falls: low-pass closing over it
    k = np.clip(t_of(len(h)) / 0.9, 0, 1)
    h = (1 - k) * band(h, hi=7000) + k * band(h, hi=2000)
    thump = modes(0.6, [(70, 1, 0.12), (115, 0.6, 0.08), (190, 0.3, 0.05)]) + 0.7 * burst(0.6, 0.05, 60, 900)
    rattle = at(0.6, *[(rng.uniform(0, 0.4), grid_tick(rng.uniform(0.2, 0.6))) for _ in range(5)])
    settle = 0.35 * tile_rub(0.6)
    return fade(at(sec, (0, h), (0.9, thump), (0.92, 0.6 * rattle), (1.1, settle)))


# name -> (generator, variants, vanilla reference, offset dB, sounds.json volume)
SOUNDS = {
    'creak': (creak, 3, 'mob/creaking/creaking_idle1.ogg', -9.0, 1.0),
    'reach': (reach, 2, 'mob/creaking/creaking_attack1.ogg', 0.0, 1.0),
    'grab': (grab, 2, 'mob/endermen/hit1.ogg', -4.5, 1.0),
    'retract': (retract, 2, 'mob/creaking/creaking_deactivate.ogg', -2.0, 1.0),
    'hurt': (hurt, 2, 'mob/endermen/hit2.ogg', -3.0, 1.0),
    'death': (death, 1, 'mob/endermen/death.ogg', -4.0, 1.0),
}
SUBTITLES = {
    'creak': 'Ceiling creaks', 'reach': 'Dangler reaches', 'grab': 'Dangler grabs', 'retract': 'Dangler retracts',
    'hurt': 'Dangler hurts', 'death': 'Dangler dies',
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
        entries = [f'backrooms:entity/dangler/{name}{i}' if volume == 1.0 else {'name': f'backrooms:entity/dangler/{name}{i}', 'volume': volume}
                   for i in range(1, variants + 1)]
        out[f'entity.dangler.{name}'] = {'sounds': entries, 'subtitle': f'subtitles.backrooms.entity.dangler.{name}'}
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
    fig.savefig(os.path.join(outdir, 'dangler-sheet.png'), dpi=110)
    # listen-through: each vanilla reference then ours, with gaps
    seq = []
    for name, (x, ref) in made.items():
        seq += [decode(obj(ref)), np.zeros(n_of(0.4)), decode(os.path.join(OUT, name + '.ogg')), np.zeros(n_of(0.8))]
    write_ogg(np.concatenate(seq), os.path.join(outdir, 'dangler-preview.ogg'))


if __name__ == '__main__':
    if len(sys.argv) > 2 and sys.argv[1] == 'check':
        check(sys.argv[2])
    else:
        build()
    print(json.dumps(sounds_json(), indent=2))
    print(json.dumps({f'subtitles.backrooms.entity.dangler.{k}': v for k, v in SUBTITLES.items()}, indent=2))
