"""Level 1 sounds, made from scratch (no samples): the warehouse's air-handler drone, pendant lamps striking, the
breaker box (fuses seated and pulled, the handle thrown on and off, a dead clack, a powered hum) and the freight lift
(its cables humming, the call bell, a denied buzz, the scissor gate, the descent and a stall).

Usage: python3 tools/level1sounds/gen.py   writes .ogg files into src/main/resources/assets/backrooms/sounds/
Needs numpy, scipy and ffmpeg with libvorbis. Volumes are set in sounds.json.
"""
import os
import subprocess
import tempfile
import wave

import numpy as np
from scipy.signal import butter, sosfilt

RATE = 44100
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds')
rng = np.random.default_rng(1101)


def filt(x, lo=None, hi=None, order=4):
    if lo and hi:
        sos = butter(order, [lo, hi], 'bandpass', fs=RATE, output='sos')
    elif lo:
        sos = butter(order, lo, 'highpass', fs=RATE, output='sos')
    else:
        sos = butter(order, hi, 'lowpass', fs=RATE, output='sos')
    return sosfilt(sos, x)


def t_of(sec):
    return np.arange(int(RATE * sec)) / RATE


def noise(sec):
    return rng.normal(size=int(RATE * sec))


def env(t, attack, tau):
    return np.minimum(1, t / max(attack, 1e-5)) * np.exp(-np.maximum(0, t - attack) / tau)


def at(sig, start, length):
    out = np.zeros(length)
    i = int(start * RATE)
    n = min(len(sig), length - i)
    if n > 0:
        out[i:i + n] += sig[:n]
    return out


def fade(sig, fin=0.01, fout=0.05):
    n = len(sig)
    a, b = int(fin * RATE), int(fout * RATE)
    e = np.ones(n)
    if a:
        e[:a] = np.linspace(0, 1, a)
    if b:
        e[-b:] = np.linspace(1, 0, b)
    return sig * e


def save(path, sig, peak=0.8):
    sig = sig / (np.abs(sig).max() + 1e-9) * peak
    full = os.path.join(OUT, path + '.ogg')
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with tempfile.NamedTemporaryFile(suffix='.wav', delete=False) as tmp:
        with wave.open(tmp.name, 'wb') as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(RATE)
            w.writeframes((sig * 32767).astype('<i2').tobytes())
        subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', tmp.name, '-c:a', 'libvorbis', '-q:a', '4', full], check=True)
        os.unlink(tmp.name)
    print('wrote', path)


def periodic_noise(n, lo, hi):
    """Band-limited noise that loops seamlessly over n samples (built in the frequency domain)."""
    f = np.fft.rfftfreq(n, 1 / RATE)
    spec = np.zeros(len(f), complex)
    m = (f > lo) & (f < hi)
    spec[m] = (rng.normal(size=m.sum()) + 1j * rng.normal(size=m.sum())) / np.sqrt(np.maximum(f[m], 1))
    x = np.fft.irfft(spec, n)
    return x / np.abs(x).max()


def hum():
    """Level 1's drone: an 8 s seamless loop. A big air handler far off (rumble and moving air), a transformer's 60 Hz
    under it, and a slow metallic resonance of the roof deck. Every part repeats a whole number of times in 8 s."""
    sec = 8
    n = RATE * sec
    t = np.arange(n) / RATE
    rumble = periodic_noise(n, 25, 140)
    air = periodic_noise(n, 200, 1400) * 0.22
    sig = rumble * (1 + 0.25 * np.sin(2 * np.pi * 0.25 * t)) + air * (1 + 0.4 * np.sin(2 * np.pi * 0.125 * t + 1))
    for k, a in [(1, 0.18), (2, 0.08), (3, 0.05), (4, 0.02)]:
        sig += a * np.sin(2 * np.pi * 60 * k * t)
    for fr, a, wob in [(87.0, 0.05, 0.375), (131.25, 0.035, 0.25), (203.125, 0.02, 0.625)]:
        sig += a * np.sin(2 * np.pi * fr * t) * (0.5 + 0.5 * np.sin(2 * np.pi * wob * t))
    save('ambient/level_1_hum', sig, 0.6)


def strike(i):
    """A pendant lamp coming on: the starter's tink, a buzz rising as the arc settles."""
    sec = 0.9
    t = t_of(sec)
    n = len(t)
    tink = np.sin(2 * np.pi * (2900 + 300 * i) * t) * env(t, 0.001, 0.03) * 0.6
    tink += filt(noise(sec), 2000, 7000) * env(t, 0.0005, 0.008) * 0.5
    rise = np.clip((t - 0.05) / 0.4, 0, 1)
    buzz = np.zeros(n)
    for k, a in [(1, 1), (2, 0.6), (3, 0.4), (5, 0.2)]:
        buzz += a * np.sin(2 * np.pi * 120 * k * t)
    buzz += filt(noise(sec), 1500, 4000) * 0.3 * np.clip(np.sin(2 * np.pi * 120 * t), 0, None) ** 4
    buzz *= rise * np.exp(-np.maximum(0, t - 0.5) / 0.15) * 0.35
    save(f'block/industrial_lamp/strike{i + 1}', fade(tink + buzz, 0.001, 0.08))


def clunk(sec, low=70, tau=0.12, bright=0.4):
    t = t_of(sec)
    thump = np.sin(2 * np.pi * low * t * (1 - 0.3 * t)) * env(t, 0.002, tau)
    snap = filt(noise(sec), 800, 5000) * env(t, 0.0005, 0.02) * bright
    ring = np.sin(2 * np.pi * 410 * t) * env(t, 0.001, 0.09) * 0.2 + np.sin(2 * np.pi * 977 * t) * env(t, 0.001, 0.05) * 0.12
    return thump + snap + ring


def breaker():
    # fuse in: two clicks, a ceramic tick then the clip snapping shut
    sec = 0.35
    t = t_of(sec)
    c1 = filt(noise(sec), 2500, 9000) * env(t, 0.0003, 0.006)
    c2 = (filt(noise(sec), 1200, 6000) * env(t, 0.0003, 0.012) + np.sin(2 * np.pi * 1850 * t) * env(t, 0.001, 0.04) * 0.5)
    save('block/breaker_box/fuse_in', fade(at(c1 * 0.6, 0.0, len(t)) + at(c2, 0.045, len(t)), 0.001, 0.05))
    # fuse out: the clip unsnapping and the fuse scraping free
    scrape = filt(noise(0.18), 1500, 6000) * np.linspace(0.5, 0, int(RATE * 0.18)) * 0.4
    save('block/breaker_box/fuse_out', fade(at(c2, 0.0, len(t)) + at(scrape, 0.04, len(t)), 0.001, 0.05))
    # on: a heavy clunk, then the district's power coming up: a contactor thump and a hum swelling
    sec = 2.4
    t = t_of(sec)
    n = len(t)
    sig = at(clunk(0.6, 70, 0.15), 0, n)
    sig += at(clunk(0.5, 48, 0.25, 0.2) * 0.8, 0.32, n)
    swell = np.clip((t - 0.3) / 1.2, 0, 1) ** 1.5 * np.exp(-np.maximum(0, t - 1.6) / 0.35)
    h = np.zeros(n)
    for k, a in [(1, 1), (2, 0.5), (3, 0.35), (4, 0.15)]:
        h += a * np.sin(2 * np.pi * 60 * k * t + k)
    sig += h * swell * 0.35 + filt(noise(sec), 60, 300) * swell * 0.2
    save('block/breaker_box/on', fade(sig, 0.001, 0.2))
    # off: the clunk, and the hum winding down in pitch
    sec = 1.8
    t = t_of(sec)
    n = len(t)
    sig = at(clunk(0.6, 66, 0.15), 0, n)
    drop = np.exp(-t / 0.5)
    ph = 2 * np.pi * np.cumsum(60 * (0.6 + 0.4 * drop)) / RATE
    h = np.sin(ph) + 0.5 * np.sin(2 * ph) + 0.3 * np.sin(3 * ph)
    sig += h * drop * 0.35
    save('block/breaker_box/off', fade(sig, 0.001, 0.2))
    # dead: a thin clack with nothing behind it, a crackle
    sec = 0.5
    t = t_of(sec)
    n = len(t)
    sig = at(clunk(0.3, 140, 0.04, 0.6) * 0.6, 0, n)
    crackle = np.zeros(n)
    for _ in range(14):
        s = rng.uniform(0.03, 0.22)
        crackle += at(filt(noise(0.01), 3000, 10000) * rng.uniform(0.2, 0.6), s, n)
    save('block/breaker_box/dead', fade(sig + crackle, 0.001, 0.05))
    # hum: a powered box's 60 Hz buzz, swelling and fading
    sec = 2.0
    t = t_of(sec)
    h = sum(a * np.sin(2 * np.pi * 60 * k * t) for k, a in [(1, 1), (2, 0.7), (3, 0.5), (5, 0.25), (7, 0.12)])
    h += filt(noise(sec), 2000, 5000) * 0.15 * np.clip(np.sin(2 * np.pi * 120 * t), 0, None) ** 6
    save('block/breaker_box/hum', h * np.sin(np.pi * t / sec) ** 2)


def lift():
    # cable hum: steel cables under tension singing low, with a slow beat and a faint twang
    sec = 3.5
    t = t_of(sec)
    n = len(t)
    s = np.zeros(n)
    for fr, a in [(55, 1), (110.7, 0.6), (166, 0.3), (221.5, 0.2), (331, 0.08)]:
        s += a * np.sin(2 * np.pi * fr * t + rng.uniform(0, 6))
    s *= 1 + 0.3 * np.sin(2 * np.pi * 0.9 * t)
    s += filt(noise(sec), 40, 200) * 0.4
    tw = np.sin(2 * np.pi * 196 * t * (1 + 0.02 * np.exp(-t / 0.3))) * env(t, 0.003, 0.6) * 0.25
    s += at(tw, 1.3, n)
    save('block/freight_lift/hum', s * np.sin(np.pi * t / sec) ** 2)
    # call: the freight bell, two strokes
    sec = 1.6
    t = t_of(sec)
    n = len(t)
    bell = sum(a * np.sin(2 * np.pi * fr * t) * env(t, 0.002, tau) for fr, a, tau in
               [(880, 1, 0.5), (1320, 0.5, 0.35), (2212, 0.3, 0.18), (3350, 0.15, 0.08)])
    save('block/freight_lift/call', fade(at(bell, 0, n) + at(bell * 0.8, 0.45, n), 0.001, 0.2))
    # denied: a dull double buzz
    sec = 0.7
    t = t_of(sec)
    n = len(t)
    b = np.sign(np.sin(2 * np.pi * 150 * t)) * 0.5 + np.sin(2 * np.pi * 300 * t) * 0.3
    b = filt(b, None, 1500) * env(t, 0.005, 1.0)
    one = b[:int(RATE * 0.22)] * np.hanning(int(RATE * 0.22)) ** 0.3
    save('block/freight_lift/denied', at(one, 0, n) + at(one, 0.3, n))
    # gate: the scissor gate's links rattling across, then the latch clang
    sec = 1.2
    t = t_of(sec)
    n = len(t)
    sig = np.zeros(n)
    for k in range(40):
        s0 = 0.02 + k * 0.018 + rng.uniform(-0.006, 0.006)
        f0 = rng.uniform(1800, 4200)
        tt = t_of(0.05)
        click = np.sin(2 * np.pi * f0 * tt) * env(tt, 0.0005, 0.012) + filt(rng.normal(size=len(tt)), 1500, 8000) * env(tt, 0.0003, 0.004)
        sig += at(click * rng.uniform(0.3, 0.7), s0, n)
    clang = sum(a * np.sin(2 * np.pi * fr * t) * env(t, 0.001, tau) for fr, a, tau in [(523, 1, 0.25), (1187, 0.6, 0.15), (2311, 0.3, 0.08)])
    sig += at(clang[:int(RATE * 0.4)] + clunk(0.4, 90, 0.08, 0.5), 0.78, n)
    save('block/freight_lift/gate', fade(sig, 0.001, 0.1))
    # descend: a lurch, the motor winding up, cables rattling past, the car dropping away (everything slides down)
    sec = 4.5
    t = t_of(sec)
    n = len(t)
    sig = at(clunk(0.8, 45, 0.3, 0.6), 0, n)
    f = 70 + 50 * np.clip(t / 1.5, 0, 1) - 25 * np.clip((t - 2.5) / 2, 0, 1)
    ph = 2 * np.pi * np.cumsum(f) / RATE
    motor = np.sin(ph) + 0.6 * np.sin(2 * ph) + 0.4 * np.sin(3 * ph) + 0.2 * np.sin(5 * ph)
    whine = np.sin(ph * 9.5) * 0.12
    swell = np.clip(t / 0.8, 0, 1) * np.clip((sec - t) / 1.2, 0, 1)
    sig += (motor * 0.35 + whine) * swell
    rattle = filt(noise(sec), 300, 2500) * (0.5 + 0.5 * np.sign(np.sin(2 * np.pi * 7 * t))) * 0.25 * swell
    sig += rattle
    sig = filt(sig, None, 6000)
    save('block/freight_lift/descend', fade(sig, 0.001, 0.4))
    # stall: the motor groans and dies, a clunk
    sec = 2.0
    t = t_of(sec)
    n = len(t)
    f = 90 * np.exp(-t / 0.6) + 20
    ph = 2 * np.pi * np.cumsum(f) / RATE
    groan = (np.sin(ph) + 0.5 * np.sin(2 * ph)) * np.exp(-t / 0.7) * 0.5
    sig = groan + at(clunk(0.6, 55, 0.2, 0.5), 1.1, n)
    save('block/freight_lift/stall', fade(sig, 0.001, 0.2))


if __name__ == '__main__':
    hum()
    strike(0)
    strike(1)
    breaker()
    lift()
