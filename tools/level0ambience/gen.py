"""Level 0's distant sounds, made from scratch (no samples): footsteps on carpet, a door shutting, a light dying,
knocking on a wall, water dripping, the building creaking and the ventilation rumbling. The client plays them
16-40 blocks away, behind walls (client/sound/Level0Ambience).

Usage: python3 tools/level0ambience/gen.py [--png DIR]
    writes src/main/resources/assets/backrooms/sounds/ambient/level_0/<kind><n>.ogg (mono, so Minecraft positions them);
    --png DIR also renders a waveform + spectrogram of each one into DIR, for checking clicks, clipping and harshness.

Distance is baked in: each sound is low-passed (walls eat the highs) and sent through a large, carpeted, damp room's
reverb, more of it the farther the sound means to be. Every file is normalised to the same peak; how loud each kind
plays is set in sounds.json. Needs numpy, scipy and ffmpeg with libvorbis (PIL for --png).
"""
import os
import subprocess
import sys
import tempfile
import wave

import numpy as np
from scipy.signal import butter, fftconvolve, sosfilt

RATE = 44100
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds/ambient/level_0')
rng = np.random.default_rng(1996)


# ---------------------------------------------------------------- building blocks

def band(x, lo=None, hi=None, order=4):
    if lo and hi:
        sos = butter(order, [lo, hi], 'bandpass', fs=RATE, output='sos')
    elif lo:
        sos = butter(order, lo, 'highpass', fs=RATE, output='sos')
    else:
        sos = butter(order, hi, 'lowpass', fs=RATE, output='sos')
    return sosfilt(sos, x)


def t_of(n):
    return np.arange(n) / RATE


def env(n, attack, tau):
    t = t_of(n)
    return np.minimum(1, t / max(attack, 1e-5)) * np.exp(-np.maximum(0, t - attack) / tau)


def noise_burst(sec, tau, lo=None, hi=None, attack=0.0005, order=2):
    n = int(RATE * sec)
    return band(rng.normal(size=n), lo, hi, order) * env(n, attack, tau)


def modes(sec, parts, attack=0.0008):
    """Decaying sines [(freq, amp, tau)], each with a tiny random detune: a struck body."""
    n = int(RATE * sec)
    t = t_of(n)
    out = np.zeros(n)
    for f, a, tau in parts:
        f *= 1 + rng.uniform(-0.02, 0.02)
        out += a * np.sin(2 * np.pi * f * t + rng.uniform(0, 6.28)) * np.exp(-t / tau)
    return out * np.minimum(1, t / attack)


def at(total, *events):
    out = np.zeros(int(RATE * total))
    for off, sig in events:
        i = int(off * RATE)
        sig = sig[:max(0, len(out) - i)]
        out[i:i + len(sig)] += sig
    return out


def room_ir(rt60, bright, sec=None):
    """A big office's tail: decaying noise, darker as it goes (carpet and ceiling tiles soak up the highs)."""
    sec = sec or rt60 * 1.1
    n = int(RATE * sec)
    t = t_of(n)
    early = band(rng.normal(size=n), 80, bright, 2) * np.exp(-t * 6.9 / rt60)
    late = band(rng.normal(size=n), 90, bright * 0.4, 2) * np.exp(-t * 6.9 / (rt60 * 1.3))
    ir = early * np.exp(-t / (rt60 * 0.35)) + late * (1 - np.exp(-t / (rt60 * 0.35)))
    ir[:int(0.012 * RATE)] = 0  # predelay: the first reflection comes off a far wall
    return ir / np.sqrt(np.sum(ir ** 2))


def distant(x, cutoff, wet, rt60=0.9, tail=None):
    """Push a dry sound away: walls low-pass it, the room's reverb swallows most of it."""
    dry = band(x, hi=cutoff, order=2)
    dry = band(dry, lo=50, order=2)
    ir = room_ir(rt60, min(cutoff * 1.4, 6000))
    rev = fftconvolve(dry, ir)[:len(dry) + int(RATE * (tail if tail is not None else rt60))]
    lead = int(0.015 * RATE)  # a little silence first, so the fade-in never touches the attack
    out = np.zeros(lead + len(rev))
    out[lead:lead + len(dry)] += dry * (1 - wet) / (np.abs(dry).max() + 1e-12)
    out[lead:] += rev * wet / (np.abs(rev).max() + 1e-12)
    return out


def norm(x, peak=0.6):
    return x / (np.abs(x).max() + 1e-12) * peak


def fade(x, a=0.003, b=0.08):
    x = x.copy()
    na, nb = int(a * RATE), int(b * RATE)
    x[:na] *= np.linspace(0, 1, na)
    x[-nb:] *= np.linspace(1, 0, nb) ** 2
    return x


def finish(x, a=0.003, b=0.12):
    x = x - np.mean(x)
    return fade(norm(x), a, b)


# ---------------------------------------------------------------- footsteps on carpet

def carpet_step(weight=1.0):
    """A shoe on carpet over concrete: a dull heel thud, the roll onto the toe, a soft scuff of fibres."""
    heel = modes(0.18, [(92, 0.8, 0.03), (148, 0.8, 0.022), (255, 0.4, 0.012), (420, 0.15, 0.008)], attack=0.002)
    heel += 0.8 * noise_burst(0.18, 0.018, 90, 600, attack=0.002)
    toe = 0.45 * (modes(0.12, [(110, 1.0, 0.02), (300, 0.3, 0.01)], attack=0.003) + noise_burst(0.12, 0.012, 80, 600))
    scuff = 0.18 * noise_burst(0.2, 0.045, 500, 2400, attack=0.015)
    roll = rng.uniform(0.04, 0.07)
    return weight * at(0.3, (0, heel), (roll, toe), (0.01, scuff))


def footsteps(count, gap, gains, stop_abrupt=False, cutoff=1100, wet=0.5):
    total = gap * count + 0.3
    events, t = [], 0.0
    for i in range(count):
        side = 1.0 if i % 2 == 0 else 0.86  # one foot lands a little heavier
        events.append((t, gains[i] * side * carpet_step()))
        t += gap * rng.uniform(0.93, 1.07)
    x = distant(at(total, *events), cutoff, wet, rt60=0.8, tail=0.25 if stop_abrupt else 0.8)
    return finish(x, b=0.05 if stop_abrupt else 0.2)


# ---------------------------------------------------------------- a door shutting

def latch(bright=1.0):
    """The latch bolt riding the strike plate and snapping home: two short metal clicks."""
    click = lambda: modes(0.04, [(2300, 1.0, 0.004), (3700, 0.5, 0.003), (1250, 0.5, 0.006)]) + noise_burst(0.04, 0.002, 1200, 7000)
    return bright * at(0.1, (0, click()), (rng.uniform(0.035, 0.06), 0.7 * click()))


def door_slab(force):
    """A hollow-core door meeting its frame: a boomy low thump with the frame's wood knock on top."""
    body = modes(0.8, [(68, 0.8, 0.14), (112, 0.9, 0.1), (168, 0.7, 0.07), (262, 0.45, 0.04), (430, 0.2, 0.02)], attack=0.003)
    body += 0.7 * noise_burst(0.8, 0.05, 60, 500, attack=0.002)
    frame = 0.35 * noise_burst(0.2, 0.012, 300, 1500)
    return force * (body + at(0.8, (0, frame)))


def door(force=1.0, latch_gain=0.35, rattle=False, cutoff=900, wet=0.6):
    x = at(2.0, (0.0, latch_gain * latch()), (0.008, door_slab(force)))
    if rattle:  # the frame and the handle chattering after a hard shut
        for k in range(5):
            x += at(2.0, (0.09 + k * rng.uniform(0.035, 0.05), (0.18 / (k + 1)) * latch()))
    return finish(distant(x, cutoff, wet, rt60=1.1))


# ---------------------------------------------------------------- a light dying

def mains_buzz(sec, gain_curve, sag=0.0):
    """A 120 Hz magnetic buzz with odd harmonics; gain_curve (per sample) shapes it, sag bends the pitch down."""
    n = int(RATE * sec)
    t = t_of(n)
    freq = 120 * (1 - sag * t / sec)
    phase = 2 * np.pi * np.cumsum(freq) / RATE
    buzz = sum(a * np.sin(k * phase) for k, a in [(1, 1.0), (2, 0.3), (3, 0.55), (5, 0.35), (7, 0.2), (9, 0.12)])
    return buzz * gain_curve[:n]


def gates(n, spans, edge=0.004):
    g = np.zeros(n)
    for s, e in spans:
        g[int(s * RATE):int(e * RATE)] = 1
    k = max(1, int(edge * RATE))
    return np.convolve(g, np.ones(k) / k, mode='same')


def pop(strength=1.0):
    """The ballast or the tube failing: a sharp crack with a low thump inside it."""
    return strength * (noise_burst(0.12, 0.006, 900, 9000) + 0.8 * modes(0.12, [(95, 1.0, 0.025), (190, 0.4, 0.015)]))


def tink():
    """A bit of glass or the tube end shifting in its holder."""
    return modes(0.4, [(3100, 1.0, 0.06), (4870, 0.5, 0.04), (7020, 0.2, 0.02)])


def light_dies(kind):
    if kind == 1:  # pop, then the buzz sags and fades out
        n = int(1.6 * RATE)
        curve = np.exp(-t_of(n) / 0.35) * gates(n, [(0.03, 1.6)])
        x = at(1.8, (0.0, pop()), (0.03, 0.3 * mains_buzz(1.6, curve, sag=0.12)))
    elif kind == 2:  # stutters, a pop, nothing
        n = int(1.0 * RATE)
        curve = gates(n, [(0.0, 0.08), (0.16, 0.2), (0.31, 0.5)])
        x = at(1.4, (0.0, 0.3 * mains_buzz(1.0, curve)), (0.5, pop(0.9)))
    elif kind == 3:  # the starter thunks a few times and gives up with a hiss
        x = at(1.6, *[(s, 0.6 * modes(0.1, [(160, 1.0, 0.02), (900, 0.3, 0.006)]) + 0.4 * noise_burst(0.1, 0.004, 600, 4000))
                      for s in (0.0, 0.42, 0.8)])
        x += at(1.6, (0.82, 0.15 * noise_burst(0.7, 0.25, 2000, 6000, attack=0.01)))
    else:  # a pop and the tube settling with a glassy tink
        x = at(1.4, (0.0, pop()), (0.09, 0.25 * tink()))
    return finish(distant(x, 1800, 0.55, rt60=0.9))


# ---------------------------------------------------------------- knocking on a wall

def knock(weight=1.0):
    """A knuckle on drywall over studs: a hollow low knock, the board's mid ring, the knuckle's tap."""
    body = modes(0.25, [(128, 1.0, 0.05), (205, 0.7, 0.035), (330, 0.5, 0.025), (560, 0.25, 0.012)], attack=0.0012)
    tap = 0.4 * noise_burst(0.25, 0.004, 700, 3500)
    return weight * (body + tap)


def knocking(times, cutoff=950, wet=0.5):
    total = times[-1][0] + 0.4
    x = at(total, *[(s, knock(w)) for s, w in times])
    return finish(distant(x, cutoff, wet, rt60=0.9))


# ---------------------------------------------------------------- water dripping

def plink(f0=1100, gain=1.0):
    """A drop into a puddle: the bubble it traps rings and rises in pitch, with a soft splat under it."""
    n = int(0.12 * RATE)
    t = t_of(n)
    f = f0 * (1 + 0.7 * (1 - np.exp(-t / 0.012)))
    ring = np.sin(2 * np.pi * np.cumsum(f) / RATE) * env(n, 0.001, 0.018)
    splat = 0.25 * noise_burst(0.12, 0.004, 200, 2500)
    return gain * (ring + splat)


def tup(gain=1.0):
    """A drop onto soaked carpet: no ring, just a dull wet tap."""
    return gain * (noise_burst(0.1, 0.008, 150, 1400) + 0.5 * modes(0.1, [(260, 1.0, 0.012)]))


def drips(events, cutoff=4000, wet=0.3):
    total = events[-1][0] + 0.6
    return finish(distant(at(total, *events), cutoff, wet, rt60=0.55), b=0.2)


# ---------------------------------------------------------------- the building creaking

def creak(sec, rate_curve, freqs, grit=0.08):
    """Stick-slip: a train of tiny slips at a wandering rate, ringing the structure's low resonances."""
    n = int(sec * RATE)
    t = t_of(n)
    rate = np.interp(t, np.linspace(0, sec, len(rate_curve)), rate_curve)
    phase = np.cumsum(rate) / RATE
    idx = np.nonzero(np.diff(np.floor(phase)) > 0)[0]
    imp = np.zeros(n)
    imp[idx] = rng.uniform(0.6, 1.0, len(idx))
    imp = np.convolve(imp, np.hanning(9), mode='same')  # each slip a tiny smooth pulse, not a one-sample spike
    out = np.zeros(n)
    for f, a, bw in freqs:
        out += a * band(imp, f * (1 - bw), f * (1 + bw), 2)
    out += grit * band(imp, 900, 2200, 2)
    shape = np.sin(np.pi * np.clip(t / sec, 0, 1)) ** 0.7
    return out * shape


def building_creak(sec, rate_curve, freqs, cutoff=1100):
    x = creak(sec, rate_curve, freqs)
    return finish(distant(x, cutoff, 0.45, rt60=1.3), a=0.02, b=0.3)


# ---------------------------------------------------------------- the ventilation rumbling

def rumble(sec, swell_at, ping_at=None, cutoff=600):
    """Air moving in a big duct: low rumbly noise swelling up and back, maybe a duct wall ticking as it flexes."""
    n = int(sec * RATE)
    t = t_of(n)
    low = band(rng.normal(size=n), 30, 140, 2) + 0.35 * band(rng.normal(size=n), 140, 420, 2)
    swell = np.exp(-((t - swell_at) / (sec * 0.28)) ** 2)
    flutter = 1 + 0.15 * np.sin(2 * np.pi * 5.3 * t + rng.uniform(0, 6.28)) * swell
    x = low * swell * flutter
    if ping_at is not None:  # sheet metal ticking as it expands: an inharmonic, quickly dying ring
        bong = modes(1.0, [(212, 1.0, 0.25), (338, 0.6, 0.18), (517, 0.35, 0.1), (803, 0.15, 0.05)], attack=0.002)
        x += at(sec, (ping_at, 0.9 * np.abs(x).max() * bong / (np.abs(bong).max() + 1e-12)))
    return finish(distant(x, cutoff, 0.45, rt60=1.3), a=0.3, b=0.6)


# ---------------------------------------------------------------- the list

SOUNDS = {
    # fading off, walking away
    'footsteps1': lambda: footsteps(6, 0.56, [0.8 ** i for i in range(6)]),
    # a few even steps, then they stop dead
    'footsteps2': lambda: footsteps(4, 0.58, [1, 0.95, 1, 0.97], stop_abrupt=True),
    # coming closer, then stop dead
    'footsteps3': lambda: footsteps(5, 0.55, [0.45, 0.58, 0.72, 0.86, 1.0], stop_abrupt=True),
    # hurrying off
    'footsteps4': lambda: footsteps(5, 0.4, [1, 0.8, 0.62, 0.46, 0.33], cutoff=1000),
    # slow, heavy, fading
    'footsteps5': lambda: footsteps(7, 0.68, [0.9 * 0.85 ** i for i in range(7)], cutoff=900, wet=0.55),
    'door1': lambda: door(1.0, 0.35),
    'door2': lambda: door(0.55, 0.6, cutoff=1200),  # pulled to: the latch louder than the slab
    'door3': lambda: door(1.0, 0.3, rattle=True, cutoff=850),
    'door4': lambda: door(0.8, 0.4, cutoff=700, wet=0.7),  # farther
    'light1': lambda: light_dies(1),
    'light2': lambda: light_dies(2),
    'light3': lambda: light_dies(3),
    'light4': lambda: light_dies(4),
    'knock1': lambda: knocking([(0, 1.0), (0.3, 0.9)]),
    'knock2': lambda: knocking([(0, 1.0), (0.28, 0.85), (0.57, 0.95)]),
    'knock3': lambda: knocking([(0, 1.0), (0.45, 1.0), (0.9, 0.9)], cutoff=800, wet=0.55),  # slow, heavy
    'knock4': lambda: knocking([(0, 0.9), (0.24, 0.85), (0.48, 0.9), (1.35, 1.0)]),  # three, a wait, one more
    'drip1': lambda: drips([(0, plink(1050))]),
    'drip2': lambda: drips([(0, plink(1300)), (1.1, plink(1280, 0.8))]),
    'drip3': lambda: drips([(0, plink(880)), (0.7, plink(900, 0.9)), (1.45, plink(870, 0.85))]),
    'drip4': lambda: drips([(0, tup()), (0.9, tup(0.8))], cutoff=3000),
    'drip5': lambda: drips([(0, plink(1500, 0.8))], cutoff=3500, wet=0.5),
    'drip6': lambda: drips([(0, tup(0.9)), (0.55, plink(1150, 0.7))]),
    'creak1': lambda: building_creak(1.6, [22, 38, 55, 44, 26], [(190, 1.0, 0.03), (410, 0.7, 0.025), (760, 0.35, 0.02)]),
    'creak2': lambda: building_creak(2.4, [14, 24, 20, 34, 48, 30, 16], [(150, 1.0, 0.03), (330, 0.8, 0.025), (620, 0.35, 0.02)]),
    'creak3': lambda: building_creak(1.1, [45, 70, 62, 30], [(240, 0.8, 0.03), (520, 1.0, 0.02), (930, 0.3, 0.02)], cutoff=1400),
    'rumble1': lambda: rumble(5.0, 2.2),
    'rumble2': lambda: rumble(6.5, 3.0, ping_at=4.1),
    'rumble3': lambda: rumble(4.0, 1.6, ping_at=1.2, cutoff=700),
}


# ---------------------------------------------------------------- output

def write_ogg(x, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    pcm = (np.clip(x, -1, 1) * 32767).astype('<i2')
    with tempfile.NamedTemporaryFile(suffix='.wav') as f:
        with wave.open(f.name, 'wb') as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(RATE)
            w.writeframes(pcm.tobytes())
        subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', f.name, '-c:a', 'libvorbis', '-q:a', '4', '-fflags', '+bitexact',
                        '-flags:a', '+bitexact', '-map_metadata', '-1', path], check=True)


def stats(x):
    """Numbers for the checks: peak, clipped samples, edge levels, the worst sample-to-sample jump against the
    signal's typical slope (a click shows up as a big ratio), spectral centroid and the share of energy above 5 kHz."""
    d = np.abs(np.diff(x))
    spec = np.abs(np.fft.rfft(x)) ** 2
    f = np.fft.rfftfreq(len(x), 1 / RATE)
    return {
        'sec': round(len(x) / RATE, 2),
        'peak': round(float(np.abs(x).max()), 3),
        'clip': int(np.sum(np.abs(x) >= 0.999)),
        'edge': round(float(max(abs(x[0]), abs(x[-1]))), 4),
        'jump': round(float(d.max() / (np.percentile(d, 99.9) + 1e-9)), 2),
        'centroid': int(np.sum(f * spec) / np.sum(spec)),
        'hf5k': round(float(spec[f > 5000].sum() / spec.sum()), 4),
    }


def png(x, path, title):
    from PIL import Image, ImageDraw
    W, HW, HS = 1000, 160, 260
    img = Image.new('RGB', (W, HW + HS + 20), (12, 12, 12))
    d = ImageDraw.Draw(img)
    d.text((6, 2), title, fill=(200, 200, 200))
    # waveform: min/max per column, red where it nears full scale
    cols = np.array_split(x, W)
    mid = 20 + HW // 2
    for i, c in enumerate(cols):
        lo, hi = c.min(), c.max()
        col = (230, 70, 60) if max(-lo, hi) > 0.95 else (200, 190, 120)
        d.line([(i, mid - hi * HW / 2), (i, mid - lo * HW / 2)], fill=col)
    d.line([(0, mid), (W, mid)], fill=(50, 50, 50))
    # spectrogram, log frequency 30 Hz - 16 kHz, 80 dB range
    nfft, hop = 2048, 256
    win = np.hanning(nfft)
    xs = np.pad(x, (nfft // 2, nfft))
    frames = np.array([xs[i:i + nfft] * win for i in range(0, len(x), hop)])
    S = 20 * np.log10(np.abs(np.fft.rfft(frames, axis=1)) + 1e-9)
    S -= S.max()
    f = np.fft.rfftfreq(nfft, 1 / RATE)
    rows = np.geomspace(30, 16000, HS)[::-1]
    ri = np.searchsorted(f, rows).clip(0, len(f) - 1)
    ci = np.linspace(0, len(frames) - 1, W).astype(int)
    v = np.clip((S[ci][:, ri].T + 80) / 80, 0, 1)
    rgb = np.stack([v ** 0.8 * 255, v ** 1.6 * 220, v ** 3 * 160], -1).astype(np.uint8)
    img.paste(Image.fromarray(rgb), (0, 20 + HW))
    for hz in (100, 1000, 5000):
        y = 20 + HW + int(np.searchsorted(-rows, -hz))
        d.line([(0, y), (8, y)], fill=(255, 255, 255))
        d.text((10, y - 6), f'{hz}', fill=(255, 255, 255))
    img.save(path)


if __name__ == '__main__':
    pngdir = sys.argv[sys.argv.index('--png') + 1] if '--png' in sys.argv else None
    for name, gen in SOUNDS.items():
        x = gen()
        write_ogg(x, os.path.join(OUT, name + '.ogg'))
        s = stats(x)
        print(name, s)
        if pngdir:
            os.makedirs(pngdir, exist_ok=True)
            png(x, os.path.join(pngdir, name + '.png'), f'{name}  {s}')
