"""The mod's own UI sounds and the title-menu ambience, made from scratch (no samples).

Office things heard in a quiet room: a plastic switch, a rocker light switch, a sheet of paper slid across a desk, a
keyboard key, a page flip, and the fluorescent tubes humming over the menus.

Usage:
  python3 tools/uisounds/gen.py            writes the .ogg files into src/main/resources/assets/backrooms/sounds/
  python3 tools/uisounds/gen.py check DIR  also writes DIR/sheet.png + ambience.png (waveforms + spectrograms) and
                                           DIR/preview.ogg (vanilla's click, then each sound, then the hum), and prints
                                           loudness next to vanilla's button click (needs the Loom asset cache)

Levels are set against vanilla's ui.button.click (random/click_stereo): every UI sound here plays with the same
instance volume vanilla uses (0.25, SimpleSoundInstance.forUI), so the dB offsets in SOUNDS are what you hear.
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
OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds')
rng = np.random.default_rng(1977)


# ---------- building blocks ----------
def silence(sec):
    return np.zeros(int(RATE * sec))


def t_of(x):
    return np.arange(len(x)) / RATE


def band(x, lo=None, hi=None, order=4):
    if lo and hi:
        sos = butter(order, [lo, hi], 'bandpass', fs=RATE, output='sos')
    elif lo:
        sos = butter(order, lo, 'highpass', fs=RATE, output='sos')
    else:
        sos = butter(order, hi, 'lowpass', fs=RATE, output='sos')
    return sosfilt(sos, x)


def burst(sec, tau, lo=None, hi=None, attack=0.0004):
    """Filtered noise with a fast attack and an exponential tail."""
    n = int(RATE * sec)
    t = np.arange(n) / RATE
    env = np.minimum(1, t / attack) * np.exp(-np.maximum(0, t - attack) / tau)
    return band(rng.normal(size=n), lo, hi) * env


def modes(sec, parts, attack=0.0003):
    """Damped sines: [(freq Hz, amplitude, decay tau s)], the ringing body of a small hard object."""
    n = int(RATE * sec)
    t = np.arange(n) / RATE
    out = np.zeros(n)
    for f, a, tau in parts:
        out += a * np.sin(2 * np.pi * f * t + rng.uniform(0, 2 * np.pi)) * np.exp(-t / tau)
    return out * np.minimum(1, t / attack)


def at(total, *events):
    """Mixes (offset s, signal) events into a buffer total s long."""
    out = silence(total)
    for off, sig in events:
        i = int(off * RATE)
        sig = sig[:len(out) - i]
        out[i:i + len(sig)] += sig
    return out


def norm(x):
    return x / (np.abs(x).max() + 1e-12)


def fade_out(x, sec=0.01):
    n = int(sec * RATE)
    x = x.copy()
    x[-n:] *= np.linspace(1, 0, n)
    return x


def paper(sec, lo, hi, shape, grain=0.6):
    """A sheet of paper sliding: band noise with a rough, fibrous amplitude and a brightness that follows shape."""
    n = int(RATE * sec)
    t = np.arange(n) / RATE
    x = rng.normal(size=n)
    # fibre grain: noise amplitude jittered at 40-200 Hz
    g = band(rng.normal(size=n), 40, 200, 2)
    g = 1 + grain * g / (np.abs(g).max() + 1e-12)
    bright = band(x, lo, hi)
    dark = band(x, lo * 0.6, hi * 0.45)
    s = shape(t / sec)
    return (bright * s + dark * (1 - s) * 0.8) * g


# ---------- the sounds ----------
def hover():
    # the faintest tick: a fingernail on a plastic switch plate
    return fade_out(at(0.04, (0, burst(0.03, 0.0012, 2500, 9000)), (0, 0.6 * modes(0.03, [(3900, 1, 0.003), (6100, 0.5, 0.0018)]))), 0.005)


def select():
    # a small plastic push switch: snap down, then the light bounce of the cap
    def snap(scale):
        return (burst(0.06, 0.0025, 1500, 9000)
                + 0.9 * modes(0.06, [(2150, 1, 0.008), (3350, 0.7, 0.006), (5600, 0.4, 0.003)])
                + 0.5 * modes(0.06, [(240, 1, 0.012)])) * scale
    return fade_out(at(0.12, (0, snap(1)), (0.024, snap(0.3))))


def toggle():
    # a rocker light switch: a pre-click as it tips, then the heavier clack as it lands
    pre = burst(0.04, 0.0015, 2500, 8000) * 0.35 + 0.25 * modes(0.04, [(3100, 1, 0.004)])
    clack = (burst(0.1, 0.003, 900, 7000)
             + modes(0.1, [(1480, 0.9, 0.012), (2620, 0.6, 0.008), (4300, 0.3, 0.004)])
             + 0.9 * modes(0.1, [(165, 1, 0.022), (410, 0.6, 0.015)]))
    return fade_out(at(0.15, (0, pre), (0.014, clack)))


def drill():
    # a sheet slid forward across a desk, brightening as it goes, after a soft touch
    touch = 0.35 * (burst(0.03, 0.002, 1500, 7000) + modes(0.03, [(2100, 0.6, 0.004)]))
    slide = paper(0.2, 1000, 5200, lambda u: np.clip(u * 1.6, 0, 1))
    env = np.minimum(1, t_of(slide) / 0.03) * np.exp(-np.maximum(0, t_of(slide) - 0.04) / 0.045)
    return fade_out(at(0.24, (0, touch), (0.006, 0.5 * slide * env)), 0.02)


def back():
    # the sheet drawn back, darker and shorter, and set down
    slide = paper(0.12, 700, 4000, lambda u: np.clip(1 - u * 1.4, 0, 1))
    env = np.minimum(1, t_of(slide) / 0.02) * np.exp(-np.maximum(0, t_of(slide) - 0.03) / 0.035)
    tap = burst(0.06, 0.004, 120, 1800) + 0.8 * modes(0.06, [(185, 1, 0.016), (520, 0.4, 0.008)])
    return fade_out(at(0.18, (0, 0.5 * slide * env), (0.085, 0.45 * tap)), 0.02)


def key(i):
    # one keyboard key: the cap hits bottom, then a faint return; three keys with different bodies
    bodies = [[(720, 1, 0.007), (1180, 0.6, 0.005), (2350, 0.3, 0.003)],
              [(640, 1, 0.008), (1320, 0.5, 0.005), (2600, 0.3, 0.003)],
              [(800, 1, 0.006), (1050, 0.5, 0.006), (2150, 0.35, 0.003)]][i]
    down = burst(0.05, 0.0025, 300, 5000) + 0.9 * modes(0.05, bodies) + 0.7 * modes(0.05, [(300 + 25 * i, 1, 0.01)])
    up = 0.18 * (burst(0.03, 0.0015, 1500, 6000) + modes(0.03, bodies[1:]))
    return fade_out(at(0.11, (0, down), (0.055 + 0.006 * i, up)))


def pickup():
    # lifting a small thing off cloth: a short rustle with a light tick
    r = paper(0.05, 1200, 6000, lambda u: np.ones_like(u), 0.4)
    env = np.minimum(1, t_of(r) / 0.006) * np.exp(-t_of(r) / 0.014)
    return fade_out(at(0.07, (0, 0.6 * r * env), (0.004, 0.25 * modes(0.03, [(2700, 1, 0.003)]))))


def place():
    # setting it down: a soft thud on cloth
    thud = burst(0.08, 0.006, 80, 1500) + 0.8 * modes(0.08, [(140, 1, 0.018), (390, 0.35, 0.008)])
    r = paper(0.03, 900, 4000, lambda u: np.ones_like(u), 0.3) * np.exp(-np.arange(int(0.03 * RATE)) / RATE / 0.006)
    return fade_out(at(0.1, (0, thud), (0, 0.3 * r)))


def tab():
    # a page turned in a binder: a quick flutter of paper, then it settles
    n = int(0.16 * RATE)
    t = np.arange(n) / RATE
    x = band(rng.normal(size=n), 800, 5500)
    flutter = np.zeros(n)
    for k, off in enumerate([0.0, 0.018, 0.033, 0.047, 0.06, 0.075]):
        flutter += (0.8 ** k) * np.exp(-np.maximum(0, t - off) / 0.006) * (t >= off)
    body = np.exp(-t / 0.05) * np.minimum(1, t / 0.01)
    return fade_out(x * (0.7 * flutter + 0.35 * body), 0.02)


# ---------- the menu ambience ----------
LOOP = 24  # seconds; every periodic part repeats a whole number of times in it


def periodic_noise(n, lo, hi, slope=0.0):
    """Noise that loops seamlessly (built in the frequency domain), band-limited, with an optional 1/f^slope tilt."""
    f = np.fft.rfftfreq(n, 1 / RATE)
    spec = np.zeros(len(f), complex)
    m = (f >= lo) & (f <= hi)
    spec[m] = (rng.normal(size=m.sum()) + 1j * rng.normal(size=m.sum())) / np.maximum(f[m], 1) ** slope
    x = np.fft.irfft(spec, n)
    return x / np.abs(x).max()


def ambience():
    """The room behind the title menu: fluorescent tubes overhead, a ballast buzzing further off, air in the vents."""
    n = RATE * LOOP
    t = np.arange(n) / RATE
    sig = np.zeros(n)
    # the tubes: 120 Hz and harmonics, softer and rounder than Level 0's hum (heard from the menu, not under them)
    for k, a in [(1, 1.0), (2, 0.5), (3, 0.3), (4, 0.12), (5, 0.08), (6, 0.04), (8, 0.02)]:
        sig += 0.5 * a * np.sin(2 * np.pi * 120 * k * t + rng.uniform(0, 2 * np.pi))
    sig += 0.12 * np.sin(2 * np.pi * 60 * t)
    # slow swell of the hum (whole cycles in 24 s: 1/24, 1/8, 5/24 Hz)
    sig *= 1 + 0.10 * np.sin(2 * np.pi * t / 24) + 0.05 * np.sin(2 * np.pi * t / 8 + 0.7) + 0.03 * np.sin(2 * np.pi * 5 * t / 24 + 2.1)
    # a distant ballast buzz: 120 Hz-gated band noise, low-passed by the walls, swelling in and out
    buzz = periodic_noise(n, 900, 3200)
    gate = np.clip(np.sin(2 * np.pi * 120 * t), 0, None) ** 5
    swell = periodic_noise(n, 1 / 24, 0.3)
    swell = np.clip(0.55 + 0.6 * swell, 0, 1) ** 2
    sig += 0.22 * buzz * gate * swell
    # air in the vents and the room itself: tilted noise, very low
    sig += 0.16 * periodic_noise(n, 30, 900, 0.9)
    # a far starter flickering twice in the loop: a few faint ticks
    for start in (7.3, 17.9):
        for j, dt in enumerate((0, 0.09, 0.13, 0.31)):
            i = int((start + dt) * RATE)
            tick = burst(0.03, 0.002, 1200, 5000) * (0.07 if j else 0.1)
            sig[i:i + len(tick)] += band(tick, None, 4000, 2)
    return sig / np.abs(sig).max() * 0.5


# name -> (generator, offset vs vanilla's ui.button.click in dB); variants are generated per index
SOUNDS = {
    'ui/hover': (hover, -18),
    'ui/select': (select, -3),
    'ui/toggle': (toggle, -3),
    'ui/drill': (drill, -7),
    'ui/back': (back, -6),
    'ui/key1': (lambda: key(0), -13),
    'ui/key2': (lambda: key(1), -13),
    'ui/key3': (lambda: key(2), -13),
    'ui/pickup': (pickup, -12),
    'ui/place': (place, -11),
    'ui/tab': (tab, -9),
}
# integrated loudness of the menu ambience file (it plays at volume 0.5 in sounds.json, so about 6 dB below this: a
# little under vanilla's menu music as played, which comes and goes where this never stops)
AMBIENCE_LUFS = -30


# ---------- levels ----------
def punch_db(x):
    """Loudness of a click: the loudest 10 ms RMS, after a gentle hearing-weight (high-pass 200 Hz)."""
    y = band(x, 200, None, 2)
    w = int(0.01 * RATE)
    p = np.convolve(y * y, np.ones(w) / w, 'valid')
    return 10 * np.log10(p.max() + 1e-20)


def decode(path):
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', path, '-ac', '1', '-ar', str(RATE), '-f', 's16le', '-'],
                         capture_output=True, check=True).stdout
    return np.frombuffer(raw, '<i2').astype(float) / 32768


def vanilla_click():
    assets = os.path.expanduser('~/.gradle/caches/fabric-loom/assets')
    idx = sorted(os.listdir(os.path.join(assets, 'indexes')))[-1]
    objects = json.load(open(os.path.join(assets, 'indexes', idx)))['objects']

    def obj(name):
        h = objects['minecraft/sounds/' + name]['hash']
        return os.path.join(assets, 'objects', h[:2], h)
    return obj


def lufs(path):
    r = subprocess.run(['ffmpeg', '-hide_banner', '-i', path, '-af', 'ebur128', '-f', 'null', '-'], capture_output=True, text=True)
    lines = [l for l in r.stderr.splitlines() if l.strip().startswith('I:')]
    return float(lines[-1].split()[1])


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
    obj = vanilla_click()
    ref = punch_db(decode(obj('random/click_stereo.ogg')))
    made = {}
    for name, (gen, offset) in SOUNDS.items():
        x = norm(gen())
        gain = 10 ** ((ref + offset - punch_db(x)) / 20)
        if gain > 1:
            raise SystemExit(f'{name}: needs gain {gain:.2f} > 1 to reach its level; raise its peak instead')
        made[name] = x * gain
        write_ogg(made[name], os.path.join(OUT, name + '.ogg'))
    amb = ambience()
    path = os.path.join(OUT, 'ambient/menu_hum.ogg')
    write_ogg(amb, path)
    amb *= 10 ** ((AMBIENCE_LUFS - lufs(path)) / 20)
    write_ogg(amb, path)
    made['ambient/menu_hum'] = amb
    return obj, ref, made


def check(outdir):
    import matplotlib
    matplotlib.use('Agg')
    import matplotlib.pyplot as plt
    obj, ref, made = build()
    os.makedirs(outdir, exist_ok=True)
    print(f'{"sound":22s} {"punch dB":>9s} {"vs click":>9s} {"peak dBFS":>10s} {"length":>7s}')
    van = decode(obj('random/click_stereo.ogg'))
    rows = [('vanilla click', van)] + [(k, decode(os.path.join(OUT, k + '.ogg'))) for k in made]
    for name, x in rows:
        p = punch_db(x)
        print(f'{name:22s} {p:9.1f} {p - ref:+9.1f} {20 * np.log10(np.abs(x).max() + 1e-12):10.1f} {len(x) / RATE:6.2f}s')
    amb_path = os.path.join(OUT, 'ambient/menu_hum.ogg')
    music = obj('music/menu/moog_city_2.ogg')
    print(f'menu ambience {lufs(amb_path):.1f} LUFS in the file, {lufs(amb_path) - 6:.1f} as played (volume 0.5); '
          f'vanilla menu music {lufs(music):.1f} LUFS in the file, {lufs(music) - 8:.1f} as played (volume 0.4)')
    # sheet: waveform over spectrogram for each short sound, one shared scale; the ambience gets the bottom row
    short = rows[:-1]
    fig, axes = plt.subplots(2, len(short), figsize=(2.1 * len(short), 4.6), gridspec_kw={'height_ratios': [1, 2]})
    for i, (name, x) in enumerate(short):
        x = x[:int(0.25 * RATE)]
        tt = np.arange(len(x)) / RATE * 1000
        axes[0, i].plot(tt, x, lw=0.6, color='#1f3a5f')
        axes[0, i].set_ylim(-1, 1)
        axes[0, i].set_xlim(0, 250)
        axes[0, i].set_title(name.replace('ui/', ''), fontsize=9)
        axes[0, i].axis('off')
        axes[1, i].specgram(x + 1e-9, NFFT=256, Fs=RATE, noverlap=192, cmap='Greys', vmin=-120, vmax=-40)
        axes[1, i].set_ylim(0, 12000)
        axes[1, i].set_xlim(0, 0.25)
        axes[1, i].tick_params(labelsize=6)
        if i:
            axes[1, i].set_yticklabels([])
    fig.tight_layout()
    fig.savefig(os.path.join(outdir, 'sheet.png'), dpi=130)
    # one file to listen through: vanilla's click, then each sound twice, then 12 s of the hum, all at played level
    seq = []
    for name, x in rows[:-1]:
        seq += [x, silence(0.45), x, silence(0.9)]
    seq += [rows[-1][1][:12 * RATE] * 0.5]
    write_ogg(np.concatenate(seq), os.path.join(outdir, 'preview.ogg'))
    amb = rows[-1][1]
    fig, ax = plt.subplots(2, 1, figsize=(12, 4.5), gridspec_kw={'height_ratios': [1, 2]})
    tt = np.arange(len(amb)) / RATE
    ax[0].plot(tt[::20], amb[::20], lw=0.4, color='#1f3a5f')
    ax[0].set_xlim(0, tt[-1])
    ax[0].set_title('menu ambience (24 s loop)', fontsize=9)
    ax[0].axis('off')
    ax[1].specgram(amb + 1e-9, NFFT=4096, Fs=RATE, noverlap=2048, cmap='Greys', vmin=-140, vmax=-50)
    ax[1].set_ylim(0, 6000)
    fig.tight_layout()
    fig.savefig(os.path.join(outdir, 'ambience.png'), dpi=110)


if __name__ == '__main__':
    if len(sys.argv) > 2 and sys.argv[1] == 'check':
        check(sys.argv[2])
    else:
        build()
