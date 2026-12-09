"""Level 2's distant sounds and region loops, made from scratch (no samples).

Distant sounds (client/sound/Level2Ambience plays one about a minute apart, 20-48 blocks off down the tunnels, out of
sight or in the dark): someone tapping a pipe in a pattern, a clank (a hanger letting go, a wrench on a grating, a hatch
lid), water hammer (a valve slammed somewhere and the line shuddering), a steam burst (a relief valve lifting), a
shovel biting into coal and a firebox door, dripping, the pipes groaning under pressure, water gurgling away down a
drain, and steps on a grating somewhere, passing.

Region loops (seamless, played under the rumble where the region is): Steam Galleries' hiss, Old Brick's trickle,
Flooded Sumps' lapping water and a pump, Furnace Works' fires, Cold Mains' chiller.

Usage: python3 tools/level2ambience/gen.py [NAME_PREFIX...] [--png DIR]
    writes src/main/resources/assets/backrooms/sounds/ambient/level_2/<kind><n>.ogg and .../level_2/loop_<region>.ogg
    (mono); --png DIR renders a waveform + spectrogram of each into DIR.

Distance is baked in: a long narrow concrete tunnel carries sound a long way but smears it, so the reverb here is a
flutter of evenly spaced echoes off the tunnel's turns over a dark, long tail (Level 1's warehouse is a wash instead).
Shares Level 0's and Level 1's building blocks. Needs numpy, scipy, ffmpeg with libvorbis.
"""
import importlib.util
import os
import sys

import numpy as np
from scipy.signal import fftconvolve

HERE = os.path.dirname(os.path.abspath(__file__))


def _load(name):
    spec = importlib.util.spec_from_file_location(name, os.path.join(HERE, '..', name, 'gen.py'))
    m = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(m)
    return m


l0 = _load('level0ambience')
l1 = _load('level1ambience')

RATE = l0.RATE
band, t_of, env, noise_burst, modes, at, norm, fade = l0.band, l0.t_of, l0.env, l0.noise_burst, l0.modes, l0.at, l0.norm, l0.fade
add, periodic, cycles, plink, tink = l1.add, l1.periodic, l1.cycles, l1.plink, l1.tink
OUT = os.path.join(l0.ROOT, 'src/main/resources/assets/backrooms/sounds/ambient/level_2')
rng = np.random.default_rng(2222)
l0.rng = rng  # every shared building block draws from this file's generator, so the output only depends on this seed
l1.rng = rng


# ---------------------------------------------------------------- the tunnels

def tunnel_ir(rt60, bright, spacing=0.045, predelay=0.03):
    """A long concrete tunnel's tail: a flutter of echoes `spacing` apart (the turns and the far end) over a dark wash."""
    n = int(RATE * rt60 * 1.2)
    t = t_of(n)
    wash = band(rng.normal(size=n), 50, bright, 2) * np.exp(-t * 6.9 / rt60)
    dark = band(rng.normal(size=n), 40, bright * 0.35, 2) * np.exp(-t * 6.9 / (rt60 * 1.3))
    ir = 0.6 * wash + 0.8 * dark
    level = ir[:400].std() * 10
    k = 1
    while predelay + k * spacing < rt60:
        d = predelay + k * spacing * rng.uniform(0.9, 1.1)
        i = int(d * RATE)
        if i + 60 >= n:
            break
        ir[i:i + 60] += level * np.exp(-d * 6.9 / (rt60 * 0.7)) * np.hanning(60) * (1 if k % 2 else -0.7)
        k += 1
    ir[:int(predelay * RATE)] = 0
    return ir / np.sqrt(np.sum(ir ** 2))


def far(x, cutoff, wet, rt60=2.4, tail=None, spacing=0.045):
    """Push a dry sound down the tunnels: low-passed, mostly echo."""
    dry = band(band(x, hi=cutoff, order=2), lo=40, order=2)
    ir = tunnel_ir(rt60, min(cutoff * 1.5, 6000), spacing)
    rev = fftconvolve(dry, ir)[:len(dry) + int(RATE * (tail if tail is not None else rt60 * 0.8))]
    lead = int(0.015 * RATE)
    out = np.zeros(lead + len(rev))
    out[lead:lead + len(dry)] += dry * (1 - wet) / (np.abs(dry).max() + 1e-12)
    out[lead:] += rev * wet / (np.abs(rev).max() + 1e-12)
    return out


def finish(x, a=0.003, b=0.3):
    x = x - np.mean(x)
    return fade(norm(x), a, b)


def pipe_ring(f0, sec=1.2, tau=0.5, gain=1.0):
    """A steel pipe struck: a few bending modes (ratios of a free bar), long ringing."""
    ratios = [1, 2.76, 5.40, 8.93]
    parts = [(f0 * r, 1 / (1 + 0.8 * i), tau / (1 + 0.9 * i)) for i, r in enumerate(ratios)]
    return gain * modes(sec, parts, attack=0.0008)


# ---------------------------------------------------------------- someone tapping a pipe

def tap(f0, gain=1.0):
    """A wrench rapping a pipe: a hard steel tick and the pipe's ring."""
    return gain * (pipe_ring(f0, 0.9, 0.35) + 0.6 * noise_burst(0.9, 0.003, 1500, 7000))


def knock(pattern, f0, cutoff=2200, wet=0.65):
    """Taps in quick clusters, the way people signal along a line: three, four or six close together, far off, and
    then they stop. Kept clear of the creatures that tap: never the Knocker's knocks coming on along the pipe, never a
    pair (the Plumber taps twice every few seconds), never a slow even beat (the Stoker's key on the line)."""
    events = [(s, tap(f0 * rng.uniform(0.99, 1.01), g)) for s, g in pattern]
    return finish(far(at(pattern[-1][0] + 1.0, *events), cutoff, wet, rt60=2.6))


# ---------------------------------------------------------------- clanks

def clank(kind, cutoff=1800, wet=0.6):
    """Something metal: 1 a pipe hanger letting go and the pipe dropping onto the next bracket, 2 a wrench dropped on
    a grating (bounces), 3 a hatch lid let fall, 4 a loose bracket swinging and knocking twice."""
    if kind == 1:
        x = at(2.0, (0, 0.5 * tap(900)), (0.18, pipe_ring(110, 1.8, 0.7, 1.0) + 0.5 * noise_burst(1.8, 0.04, 80, 900)))
    elif kind == 2:
        bounce = [(0, 1.0), (0.22, 0.6), (0.36, 0.4), (0.45, 0.25), (0.51, 0.15)]
        x = at(1.6, *[(s, g * (modes(0.6, [(1700, 1, 0.05), (2900, 0.5, 0.03), (420, 0.6, 0.06)])
                               + 0.5 * noise_burst(0.6, 0.004, 600, 6000))) for s, g in bounce])
    elif kind == 3:
        lid = l1.sheet(95, 1.0, 1.6, 0.45) + 0.8 * noise_burst(1.6, 0.03, 50, 700)
        x = at(2.2, (0, 0.25 * tap(1300)), (0.12, lid), (0.31, 0.25 * l1.sheet(95, 1.0, 0.8, 0.2)))
    else:
        x = at(2.0, (0, pipe_ring(240, 1.0, 0.3, 0.8)), (0.7, pipe_ring(240, 1.0, 0.3, 0.55)))
    return finish(far(x, cutoff, wet))


# ---------------------------------------------------------------- water hammer

def thud_ring(f0, gain=1.0, sec=1.6):
    """The slug of water slamming a closed valve: a heavy low thud, the whole line ringing after."""
    body = modes(sec, [(48, 1.0, 0.12), (72, 0.8, 0.09), (f0, 0.6, 0.6), (f0 * 2.76, 0.3, 0.3), (f0 * 5.4, 0.12, 0.15)],
                 attack=0.002)
    return gain * (body + 0.6 * noise_burst(sec, 0.02, 40, 500, attack=0.001))


def hammer(kind, cutoff=1300, wet=0.6):
    """1 one bang, 2 a bang and the line shuddering (a rattle of smaller knocks dying away), 3 three uneven bangs,
    4 a far bang at the edge of hearing."""
    if kind == 1:
        x = at(2.0, (0, thud_ring(160)))
    elif kind == 2:
        ev = [(0, thud_ring(150))]
        s = 0.25
        for i in range(9):
            ev.append((s, thud_ring(150, 0.45 * 0.8 ** i, 0.6)))
            s += rng.uniform(0.06, 0.1)
        x = at(2.8, *ev)
    elif kind == 3:  # three uneven bangs, never a steady double thump (the Boilerman's heartbeat is that)
        x = at(3.0, (0, thud_ring(170)), (0.3, thud_ring(170, 0.55)), (1.25, thud_ring(170, 0.4)))
    else:
        return finish(far(at(2.0, (0, thud_ring(140))), 700, 0.8, rt60=3.0))
    return finish(far(x, cutoff, wet))


# ---------------------------------------------------------------- steam bursts

def hiss(sec, curve, lo=900, hi=9000):
    n = int(RATE * sec)
    return band(rng.normal(size=n), lo, hi, 2) * curve(t_of(n))


def steam(kind, cutoff=3500, wet=0.55):
    """A relief valve lifting: 1 a burst that roars up and cuts off with a clack, 2 a long blow that dies, 3 three
    short chuffs, 4 a valve simmering then lifting."""
    if kind == 1:
        x = hiss(2.2, lambda t: np.minimum(1, t / 0.08) * (t < 1.6)) + 0.5 * hiss(2.2, lambda t: np.minimum(1, t / 0.08) * (t < 1.6), 150, 900)
        x = add(x, at(2.2, (1.6, 0.6 * tap(1100))))
    elif kind == 2:
        x = hiss(3.4, lambda t: np.minimum(1, t / 0.2) * np.exp(-t / 1.6)) + 0.6 * hiss(3.4, lambda t: np.minimum(1, t / 0.2) * np.exp(-t / 1.6), 120, 800)
    elif kind == 3:
        x = at(2.0, *[(s, hiss(0.45, lambda t: np.minimum(1, t / 0.02) * np.exp(-t / 0.12)) * g) for s, g in ((0, 1), (0.55, 0.85), (1.05, 0.7))])
    else:
        x = hiss(3.4, lambda t: 0.15 * (1 + 0.5 * np.sin(2 * np.pi * 7 * t)) * (t < 1.4) + (t >= 1.4) * np.minimum(1, (t - 1.4) / 0.05) * np.exp(-np.maximum(0, t - 1.4) / 1.0))
    return finish(far(x, cutoff, wet, rt60=2.2), b=0.4)


# ---------------------------------------------------------------- a far shovel

def scrape(sec=0.45, gain=1.0):
    """A shovel's blade driven into a coal heap: a grinding gritty scrape."""
    n = int(RATE * sec)
    grit = band(rng.normal(size=n), 700, 5000, 2) * (rng.random(n) < 0.08) * 3
    body = band(rng.normal(size=n), 200, 1800, 2)
    return gain * (grit + body) * env(n, 0.05, sec * 0.5)


def throw(gain=1.0):
    """The coal thrown into the firebox: a scattered rattle of lumps on iron."""
    lumps = [(rng.uniform(0, 0.25), rng.uniform(0.3, 1.0) * modes(0.15, [(rng.uniform(900, 2200), 1, 0.02), (rng.uniform(300, 600), 0.6, 0.03)]))
             for _ in range(18)]
    return gain * at(0.5, *lumps)


def shovel(kind, cutoff=1600, wet=0.65):
    """Somebody stoking: scrape, throw, scrape, throw... and sometimes the firebox door clanking shut."""
    beats = {1: 2, 2: 3, 3: 1, 4: 2}[kind]
    ev, s = [], 0.0
    for i in range(beats):
        ev += [(s, scrape()), (s + 0.55, throw())]
        s += rng.uniform(1.25, 1.5)
    if kind in (2, 3):
        ev.append((s, l1.sheet(130, 0.9, 1.2, 0.3) + 0.5 * noise_burst(1.2, 0.02, 60, 600)))
        s += 0.4
    return finish(far(at(s + 1.2, *ev), cutoff, wet))


# ---------------------------------------------------------------- dripping

def drips(events, cutoff=4000, wet=0.5):
    return finish(far(at(events[-1][0] + 0.5, *events), cutoff, wet, rt60=2.8, spacing=0.05), b=0.4)


# ---------------------------------------------------------------- pipes groaning

def groan(kind, cutoff=1400, wet=0.55):
    """A line taking the strain: stick-slip in its brackets through the pipe's low modes, a long bending moan."""
    sec = {1: 2.6, 2: 3.2, 3: 2.2, 4: 3.6}[kind]
    n = int(RATE * sec)
    t = t_of(n)
    f0 = {1: 85, 2: 62, 3: 110, 4: 70}[kind]
    bend = f0 * (1 + 0.18 * np.sin(np.pi * t / sec) + 0.03 * np.sin(2 * np.pi * 0.9 * t))
    ph = 2 * np.pi * np.cumsum(bend) / RATE
    rough = 1 + 0.6 * band(rng.normal(size=n), 8, 40, 2) / 3
    x = sum(a * np.sin(k * ph) for k, a in [(1, 1.0), (2, 0.55), (3, 0.35), (5, 0.15)]) * rough
    x *= np.sin(np.pi * np.minimum(1, t / sec)) ** 1.5
    if kind == 3:  # ends in a pop as the bracket slips
        x = add(x, at(sec + 0.2, (sec * 0.85, pipe_ring(200, 0.8, 0.25, 0.8))))
    return finish(far(x, cutoff, wet), a=0.2, b=0.5)


# ---------------------------------------------------------------- gurgling

def gurgle(sec, rate, cutoff=1500, wet=0.5, hollow=True):
    """Water going down a drain or through an emptying pipe: glugs, falling bubbles, a hollow pipe's resonance."""
    n = int(RATE * sec)
    x = np.zeros(n)
    s = 0.0
    while s < sec - 0.2:
        k = int(rng.uniform(0.05, 0.12) * RATE)
        tt = t_of(k)
        f0 = rng.uniform(140, 420)
        b = np.sin(2 * np.pi * np.cumsum(f0 * (1 + 1.2 * tt / tt[-1])) / RATE) * env(k, 0.004, 0.03)
        i = int(s * RATE)
        x[i:i + k] += b[:max(0, min(k, n - i))] * rng.uniform(0.4, 1.0) * np.sin(np.pi * s / sec) ** 0.5
        s += rng.exponential(1 / rate)
    x += 0.15 * band(rng.normal(size=n), 200, 1200, 2) * np.sin(np.pi * t_of(n) / sec)
    if hollow:  # through a pipe: its air column rings along
        x = x + 0.6 * band(x, 230, 290, 2)
    return finish(far(x, cutoff, wet), a=0.05, b=0.4)


# ---------------------------------------------------------------- steps

def grate_step(weight=1.0):
    """A boot on a steel floor grate: the heel's clank, the grate rattling in its frame, a splash of the wet under it."""
    heel = modes(0.3, [(310, 0.7, 0.03), (740, 0.8, 0.02), (1650, 0.45, 0.012), (2900, 0.2, 0.006)], attack=0.0008)
    rattle = at(0.3, *[(rng.uniform(0.01, 0.09), rng.uniform(0.1, 0.3) * modes(0.08, [(rng.uniform(1800, 3200), 1, 0.01)])) for _ in range(4)])
    return weight * (heel + 0.6 * noise_burst(0.3, 0.005, 500, 5000) + rattle)


def wet_step(weight=1.0):
    """A boot on wet concrete: the heel's click with a slap of water."""
    return weight * add(l1.step(), 0.5 * noise_burst(0.2, 0.03, 300, 2500, attack=0.004))


def steps(count, gap, gains, kinds, stop=False, cutoff=1500, wet=0.65):
    """Somebody walking a tunnel, out of sight: on grates (g) and wet concrete (w), crossing and moving off, or
    stopping dead."""
    events, t = [], 0.0
    for i in range(count):
        f = grate_step if kinds[i % len(kinds)] == 'g' else wet_step
        events.append((t, gains[i] * (1.0 if i % 2 == 0 else 0.85) * f()))
        t += gap * rng.uniform(0.94, 1.06)
    x = far(at(t + 0.3, *events), cutoff, wet, rt60=2.4, tail=0.5 if stop else None)
    return finish(x, b=0.1 if stop else 0.4)


# ---------------------------------------------------------------- region loops (seamless)

def loop_steam():
    """Steam Galleries: live lines everywhere, joints weeping; a broad, steady hiss with a few whistling leaks. 10 s.
    Kept nearly flat: a hiss that swells and falls every few seconds would sound like the Bellows breathing."""
    n = RATE * 10
    t = t_of(n)
    x = 0.8 * periodic(n, 1200, 9000, tilt=0.2) * (1 + 0.06 * np.sin(2 * np.pi * cycles(n, 0.7) * t) + 0.04 * np.sin(2 * np.pi * cycles(n, 1.9) * t))
    x += 0.4 * periodic(n, 300, 1200, tilt=0.3) * (1 + 0.05 * np.sin(2 * np.pi * cycles(n, 1.1) * t + 1))
    for f in (cycles(n, 2370), cycles(n, 3110)):  # whistles through a crack
        x += 0.05 * np.sin(2 * np.pi * f * t) * (0.6 + 0.4 * np.sin(2 * np.pi * cycles(n, 0.1) * t + f))
    x += 0.4 * periodic(n, 30, 120)
    return x


def loop_brick():
    """Old Brick: water trickling down a brick channel, the odd drop into a pool, air moving in the arches. 10 s."""
    n = RATE * 10
    t = t_of(n)
    x = 0.45 * periodic(n, 300, 2200, tilt=0.5) * (1 + 0.3 * np.sin(2 * np.pi * cycles(n, 0.4) * t))
    x += 0.35 * periodic(n, 40, 180)
    drops = np.zeros(n)
    for s in rng.uniform(0, 10, 9):
        p = plink(rng.uniform(700, 1300), rng.uniform(0.3, 0.6))
        idx = (np.arange(len(p)) + int(s * RATE)) % n
        drops[idx] += p
    return x + drops


def loop_sumps():
    """Flooded Sumps: still water lapping the walls, a submerged pump thudding somewhere. 8 s."""
    n = RATE * 8
    t = t_of(n)
    lap = periodic(n, 150, 1500, tilt=0.5) * (0.5 + 0.5 * np.maximum(0, np.sin(2 * np.pi * cycles(n, 0.5) * t)) ** 2)
    pump = cycles(n, 1.25)
    ph = 2 * np.pi * pump * t
    stroke = np.maximum(0, np.sin(ph)) ** 6
    thud = stroke * (np.sin(2 * np.pi * cycles(n, 55) * t) + 0.5 * np.sin(2 * np.pi * cycles(n, 110) * t))
    return 0.7 * lap + 0.6 * thud + 0.4 * periodic(n, 25, 100)


def loop_furnace():
    """Furnace Works: fires roaring in their boxes behind the walls, a draught pulling, a coal shifting. 8 s."""
    n = RATE * 8
    t = t_of(n)
    roar = periodic(n, 40, 600, tilt=0.6) * (1 + 0.35 * np.sin(2 * np.pi * cycles(n, 0.5) * t) + 0.2 * np.sin(2 * np.pi * cycles(n, 1.75) * t))
    crackle = np.zeros(n)
    for s in rng.uniform(0, 8, 90):
        c = noise_burst(0.03, 0.003, 1500, 7000) * rng.uniform(0.1, 0.5)
        idx = (np.arange(len(c)) + int(s * RATE)) % n
        crackle[idx] += c
    return 0.9 * roar + crackle + 0.3 * periodic(n, 900, 3000, tilt=0.3)


def loop_cold():
    """Cold Mains: a chiller plant humming, cold water rushing in the big mains, condensation ticking. 12 s."""
    n = RATE * 12
    t = t_of(n)
    hum = cycles(n, 50)
    x = 0.35 * sum(a * np.sin(k * 2 * np.pi * hum * t + k) for k, a in [(1, 1.0), (2, 0.5), (4, 0.15)])
    x += 0.6 * periodic(n, 80, 900, tilt=0.4) * (1 + 0.15 * np.sin(2 * np.pi * cycles(n, 1 / 6) * t))
    ticks = np.zeros(n)
    for s in rng.uniform(0, 12, 10):
        p = tink(rng.uniform(2400, 3400), rng.uniform(0.15, 0.35))
        idx = (np.arange(len(p)) + int(s * RATE)) % n
        ticks[idx] += p
    return x + ticks + 0.3 * periodic(n, 25, 90)


def loop(x, cutoff, wet):
    """Distance on a loop: low-pass it and add the tunnels' echo wrapped around (circular convolution), so it stays seamless."""
    n = len(x)
    dry = band(band(np.concatenate([x, x, x]), hi=cutoff, order=2), lo=30, order=2)[n:2 * n]
    ir = tunnel_ir(2.4, min(cutoff * 1.5, 6000))
    ir = np.pad(ir, (0, max(0, n - len(ir))))[:n]
    rev = np.real(np.fft.ifft(np.fft.fft(dry) * np.fft.fft(ir)))
    out = dry * (1 - wet) / np.abs(dry).max() + rev * wet / np.abs(rev).max()
    return norm(out - np.mean(out))


# ---------------------------------------------------------------- the list

SOUNDS = {
    'knock1': lambda: knock([(i * 0.15, 1) for i in range(3)], 820),
    'knock2': lambda: knock([(i * 0.17, 0.9 + 0.1 * (i % 2)) for i in range(6)], 760),
    'knock3': lambda: knock([(i * 0.15, 0.9) for i in range(3)] + [(1.0 + i * 0.15, 1) for i in range(3)], 880, cutoff=1700, wet=0.75),
    'knock4': lambda: knock([(i * 0.13, 1) for i in range(4)] + [(1.3 + i * 0.13, 0.9) for i in range(4)], 700, cutoff=1500, wet=0.75),
    'clank1': lambda: clank(1),
    'clank2': lambda: clank(2),
    'clank3': lambda: clank(3),
    'clank4': lambda: clank(4),
    'hammer1': lambda: hammer(1),
    'hammer2': lambda: hammer(2),
    'hammer3': lambda: hammer(3),
    'hammer4': lambda: hammer(4),
    'steam1': lambda: steam(1),
    'steam2': lambda: steam(2),
    'steam3': lambda: steam(3),
    'steam4': lambda: steam(4),
    'shovel1': lambda: shovel(1),
    'shovel2': lambda: shovel(2),
    'shovel3': lambda: shovel(3),
    'shovel4': lambda: shovel(4, cutoff=1100, wet=0.75),
    'drip1': lambda: drips([(0, plink(900))]),
    'drip2': lambda: drips([(0, plink(1150)), (1.1, plink(1130, 0.8))]),
    'drip3': lambda: drips([(0, tink(1500)), (0.8, tink(1520, 0.8)), (1.6, tink(1490, 0.85))], cutoff=5000),
    'drip4': lambda: drips([(0, plink(780)), (0.5, plink(800, 0.9)), (1.0, plink(790, 0.85)), (1.5, plink(785, 0.8))]),
    'groan1': lambda: groan(1),
    'groan2': lambda: groan(2),
    'groan3': lambda: groan(3),
    'groan4': lambda: groan(4, cutoff=1000, wet=0.7),
    'gurgle1': lambda: gurgle(2.4, 9),
    'gurgle2': lambda: gurgle(3.2, 14),
    'gurgle3': lambda: gurgle(1.8, 6, hollow=False),
    'gurgle4': lambda: gurgle(3.0, 20, cutoff=1100, wet=0.65),
    'steps1': lambda: steps(6, 0.55, [0.8 ** i for i in range(6)], 'wwggww'),
    'steps2': lambda: steps(4, 0.6, [1, 0.95, 1, 0.97], 'gggg', stop=True),
    'steps3': lambda: steps(5, 0.5, [0.45, 0.6, 0.74, 0.88, 1.0], 'wwwgg', stop=True),
    'steps4': lambda: steps(7, 0.38, [1, 0.85, 0.7, 0.56, 0.44, 0.34, 0.26], 'ggwwwww', cutoff=1300),
}

LOOPS = {
    'loop_steam': lambda: loop(loop_steam(), 5000, 0.45),
    'loop_brick': lambda: loop(loop_brick(), 3500, 0.5),
    'loop_sumps': lambda: loop(loop_sumps(), 2500, 0.45),
    'loop_furnace': lambda: loop(loop_furnace(), 2500, 0.4),
    'loop_cold': lambda: loop(loop_cold(), 3000, 0.45),
}


if __name__ == '__main__':
    pngdir = sys.argv[sys.argv.index('--png') + 1] if '--png' in sys.argv else None
    only = [a for a in sys.argv[1:] if not a.startswith('--') and a != pngdir]
    for name, gen in {**SOUNDS, **LOOPS}.items():
        if only and not any(name.startswith(o) for o in only):
            continue
        x = gen()
        l0.write_ogg(x, os.path.join(OUT, name + '.ogg'))
        s = l0.stats(x)
        if name.startswith('loop_'):
            s['seam'] = round(float(abs(x[0] - x[-1]) / (np.percentile(np.abs(np.diff(x)), 99.9) + 1e-9)), 2)
        print(name, s)
        if pngdir:
            os.makedirs(pngdir, exist_ok=True)
            l0.png(x, os.path.join(pngdir, name + '.png'), f'{name}  {s}')
