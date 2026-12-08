"""Level 1's distant sounds and region loops, made from scratch (no samples).

Distant sounds (client/sound/Level1Ambience plays one about a minute apart, 20-48 blocks off, out of sight or in the
dark): a roll-up shutter rattling or coming down, a forklift reversing far off, pallets falling, a breaker clunking,
chains swinging or running through a hoist, water dripping, something moving on the racks, and steps on concrete.

Region loops (seamless, played under the hum where the region is): Cold Storage's refrigeration plant, Drainage's
running water, Machine Hall's generators.

Usage: python3 tools/level1ambience/gen.py [--png DIR]
    writes src/main/resources/assets/backrooms/sounds/ambient/level_1/<kind><n>.ogg and .../level_1/loop_<region>.ogg
    (mono); --png DIR renders a waveform + spectrogram of each into DIR.

Distance is baked in like Level 0's (tools/level0ambience): walls and racks low-pass the sound, and a concrete
warehouse's reverb (long, brighter than the carpeted office, a late first reflection off the far wall) swallows most of
it. Every file is normalised to the same peak; sounds.json sets how loud each kind plays. Shares Level 0's building
blocks (noise bursts, struck modes, the ogg writer and the checks). Needs numpy, scipy, ffmpeg with libvorbis.
"""
import importlib.util
import os
import sys

import numpy as np
from scipy.signal import fftconvolve

HERE = os.path.dirname(os.path.abspath(__file__))
_spec = importlib.util.spec_from_file_location('level0ambience', os.path.join(HERE, '..', 'level0ambience', 'gen.py'))
l0 = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(l0)

RATE = l0.RATE
band, t_of, env, noise_burst, modes, at, norm, fade = l0.band, l0.t_of, l0.env, l0.noise_burst, l0.modes, l0.at, l0.norm, l0.fade
OUT = os.path.join(l0.ROOT, 'src/main/resources/assets/backrooms/sounds/ambient/level_1')
rng = np.random.default_rng(1111)
l0.rng = rng  # the shared building blocks draw from this file's generator, so the output only depends on this seed


# ---------------------------------------------------------------- the warehouse

def hall_ir(rt60, bright, predelay=0.035):
    """A concrete warehouse's tail: long, a little brighter than Level 0's office, the first reflection late."""
    n = int(RATE * rt60 * 1.15)
    t = t_of(n)
    early = band(rng.normal(size=n), 60, bright, 2) * np.exp(-t * 6.9 / rt60)
    late = band(rng.normal(size=n), 70, bright * 0.5, 2) * np.exp(-t * 6.9 / (rt60 * 1.25))
    mix = 1 - np.exp(-t / (rt60 * 0.3))
    ir = early * (1 - mix) + late * mix
    # a few discrete slaps off pillars and the dock walls, then the wash
    for d, g in [(predelay, 0.9), (predelay * 1.7, 0.55), (predelay * 2.6, 0.35)]:
        i = int(d * RATE)
        ir[i:i + 40] += g * np.hanning(40) * ir[:40].std() * 8
    ir[:int(predelay * RATE)] = 0
    return ir / np.sqrt(np.sum(ir ** 2))


def far(x, cutoff, wet, rt60=2.2, tail=None, predelay=0.035):
    """Push a dry sound across the warehouse: low-passed, mostly reverb."""
    dry = band(band(x, hi=cutoff, order=2), lo=45, order=2)
    ir = hall_ir(rt60, min(cutoff * 1.6, 7000), predelay)
    rev = fftconvolve(dry, ir)[:len(dry) + int(RATE * (tail if tail is not None else rt60 * 0.8))]
    lead = int(0.015 * RATE)
    out = np.zeros(lead + len(rev))
    out[lead:lead + len(dry)] += dry * (1 - wet) / (np.abs(dry).max() + 1e-12)
    out[lead:] += rev * wet / (np.abs(rev).max() + 1e-12)
    return out


def add(*xs):
    """Sum signals of different lengths."""
    out = np.zeros(max(len(x) for x in xs))
    for x in xs:
        out[:len(x)] += x
    return out


def finish(x, a=0.003, b=0.25):
    x = x - np.mean(x)
    return fade(norm(x), a, b)


def sheet(f0=180, gain=1.0, sec=0.9, tau=0.35):
    """A big sheet of corrugated steel struck: inharmonic, slow-dying, a little clangy."""
    ratios = [1, 1.59, 2.14, 2.65, 3.37, 4.12, 5.3]
    parts = [(f0 * r, 1 / (1 + 0.6 * i), tau / (1 + 0.5 * i)) for i, r in enumerate(ratios)]
    return gain * (modes(sec, parts, attack=0.001) + 0.4 * noise_burst(sec, 0.01, 400, 4000))


def slat(gain=1.0):
    """One steel slat knocking its neighbour in the shutter's guide: a short tinny tick with a body under it."""
    f = rng.uniform(600, 1500)
    return gain * (modes(0.12, [(f, 1.0, 0.02), (f * 2.3, 0.4, 0.01), (rng.uniform(150, 260), 0.6, 0.03)])
                   + 0.5 * noise_burst(0.12, 0.004, 800, 5000))


# ---------------------------------------------------------------- shutters

def shutter_rattle(bursts, total, cutoff=1500):
    """A draft through the doorway shakes the shutter in its guides: bursts of slat chatter."""
    events = []
    for start, length, density, gain in bursts:
        k = int(length * density)
        for s in np.sort(rng.uniform(start, start + length, k)):
            shape = np.sin(np.pi * (s - start) / length) ** 0.6
            events.append((s, gain * shape * rng.uniform(0.4, 1.0) * slat()))
        events.append((start + length * 0.5, 0.35 * gain * sheet(rng.uniform(120, 170), sec=1.0, tau=0.3)))
    return finish(far(at(total, *events), cutoff, 0.6))


def shutter_down(cutoff=1300):
    """Someone hauling a shutter down: the hand chain ratcheting, slats rolling out of the coil, the bottom bar slamming."""
    total = 4.2
    events = []
    t = 0.0
    while t < 2.6:  # chain over the sprocket, the slats unrolling: a ticking that speeds up
        rate = 9 + 9 * t / 2.6
        events.append((t, 0.5 * slat(rng.uniform(0.5, 0.9))))
        t += 1 / rate * rng.uniform(0.8, 1.2)
    roll = band(rng.normal(size=int(RATE * 2.6)), 150, 900, 2) * np.linspace(0.2, 0.5, int(RATE * 2.6))
    events.append((0.0, 0.35 * roll))
    events.append((2.7, 1.6 * sheet(110, sec=1.4, tau=0.45)))  # the bottom bar hits the floor
    events.append((2.7, 1.2 * modes(0.5, [(52, 1.0, 0.15), (88, 0.6, 0.1)], attack=0.002)))
    for k in range(4):
        events.append((2.82 + k * 0.07, (0.4 / (k + 1)) * slat()))
    return finish(far(at(total, *events), cutoff, 0.55, rt60=2.4))


def shutter_bang(cutoff=1100):
    """Something hit a shutter: one boom, the whole curtain shivering after it."""
    total = 3.0
    events = [(0.0, 1.5 * sheet(95, sec=1.8, tau=0.6)), (0.0, modes(0.4, [(48, 1.0, 0.14)], attack=0.002))]
    for s in np.sort(rng.uniform(0.05, 1.1, 18)):
        events.append((s, 0.25 * np.exp(-s / 0.4) * slat()))
    return finish(far(at(total, *events), cutoff, 0.6, rt60=2.5))


# ---------------------------------------------------------------- a forklift reversing

def engine(sec, rpm_curve, gain_curve):
    """An LPG forklift engine: a four-cylinder's firing rate and its harmonics, rough, through a muffler."""
    n = int(sec * RATE)
    t = t_of(n)
    rpm = np.interp(t, np.linspace(0, sec, len(rpm_curve)), rpm_curve)
    fire = rpm / 60 * 2  # 4 cylinders, 4-stroke: 2 firings per turn
    ph = 2 * np.pi * np.cumsum(fire) / RATE
    x = sum(a * np.sin(k * ph + rng.uniform(0, 6)) for k, a in [(1, 1.0), (2, 0.55), (3, 0.3), (4, 0.18), (6, 0.08)])
    rough = band(rng.normal(size=n), 2, 18, 1)
    x *= 1 + 0.15 * rough / (rough.std() + 1e-12)  # uneven combustion
    x += 0.3 * band(rng.normal(size=n), 60, 400, 2)
    g = np.interp(t, np.linspace(0, sec, len(gain_curve)), gain_curve)
    return x * g


def beeper(sec, on=0.45, off=0.45, f=1150, stop=None):
    """The reversing alarm: a square-ish tone, on and off."""
    n = int(sec * RATE)
    t = t_of(n)
    tone = np.sign(np.sin(2 * np.pi * f * t)) * 0.5 + np.sin(2 * np.pi * f * t) * 0.5
    period = on + off
    gate = ((t % period) < on).astype(float)
    if stop is not None:
        gate[t > stop] = 0
    gate = np.convolve(gate, np.hanning(int(0.006 * RATE)) / (0.003 * RATE), mode='same')
    return tone * gate


def forklift(kind, cutoff=1400):
    if kind == 1:  # reversing past, a long way off
        sec = 6.0
        x = 1.0 * beeper(sec, stop=5.4) + 0.22 * engine(sec, [1400, 1500, 1550, 1500], [0.6, 1.0, 1.0, 0.7])
    elif kind == 2:  # reversing, then stopping dead: the beeps cut, the engine drops to idle and dies
        sec = 5.0
        x = 1.0 * beeper(sec, stop=3.1) + 0.3 * engine(sec, [1500, 1500, 900, 700, 0], [1, 1, 0.8, 0.4, 0])
    elif kind == 3:  # the forks lowering: a hydraulic whine, a clank of steel on concrete, beeps starting up
        sec = 5.5
        n = int(sec * RATE)
        t = t_of(n)
        whine = np.sin(2 * np.pi * np.cumsum(np.interp(t, [0, 1.6, 2.0], [620, 560, 540])) / RATE)
        whine *= np.interp(t, [0, 0.2, 1.7, 1.9, sec], [0, 0.35, 0.35, 0, 0])
        clank = at(sec, (1.9, 1.2 * sheet(240, sec=0.9, tau=0.2)))
        x = whine + clank + 0.8 * at(sec, (2.6, beeper(2.9, stop=2.8))) + 0.22 * engine(sec, [1000, 1000, 1400, 1400], [0.7, 0.7, 1, 1])
    else:  # very far: just the beeps coming through two walls
        sec = 4.5
        x = beeper(sec, on=0.4, off=0.5, f=1050, stop=4.0) + 0.12 * engine(sec, [1450], [1])
        cutoff = 1250
    return finish(far(x, cutoff, 0.65, rt60=2.4), a=0.05, b=0.4)


# ---------------------------------------------------------------- pallets falling

def wood(gain=1.0, f0=None):
    """A pallet's boards hitting concrete: a hollow, dry knock."""
    f0 = f0 or rng.uniform(140, 260)
    return gain * (modes(0.25, [(f0, 1.0, 0.03), (f0 * 2.4, 0.6, 0.018), (f0 * 4.1, 0.25, 0.01)], attack=0.0015)
                   + 0.6 * noise_burst(0.25, 0.012, 250, 2500, attack=0.001))


def box(gain=1.0):
    """A cardboard box landing: a dull papery thump."""
    return gain * (noise_burst(0.3, 0.03, 70, 700, attack=0.003) + 0.5 * modes(0.3, [(85, 1.0, 0.05)], attack=0.004))


def pallets(kind, cutoff=1500):
    if kind == 1:  # a stack topples: one, then the rest coming down after it
        hits = [(0.0, 1.0)] + [(0.35 + 0.11 * k + rng.uniform(-0.03, 0.03), rng.uniform(0.5, 1.0)) for k in range(7)]
        events = [(s, wood(g)) for s, g in hits]
        events += [(s + 0.03, 0.5 * wood(g * 0.6)) for s, g in hits[2:]]  # each bounces once
        x = at(2.2, *events)
    elif kind == 2:  # one dropped flat: a slap with the boards chattering
        x = at(1.6, (0.0, 1.4 * wood(1.0, 120)), (0.0, modes(0.4, [(60, 1.0, 0.1)], attack=0.002)),
               *[(0.05 + 0.04 * k, wood(0.4 / (k + 1))) for k in range(4)])
    elif kind == 3:  # boxes sliding off a stack: a scrape, three thumps
        scrape = band(rng.normal(size=int(RATE * 0.8)), 300, 1800, 2) * np.hanning(int(RATE * 0.8)) * 0.3
        x = at(2.4, (0.0, scrape), (0.75, box()), (1.05, box(0.8)), (1.5, box(0.7)), (1.52, 0.4 * wood(0.5)))
    else:  # something heavy pulled off a stack and dragged a little way
        n = int(RATE * 1.6)
        t = t_of(n)
        drag = band(rng.normal(size=n), 120, 1200, 2) * (0.6 + 0.4 * np.sin(2 * np.pi * 7 * t)) * np.interp(t, [0, 0.2, 1.4, 1.6], [0, 1, 1, 0])
        x = at(2.6, (0.0, wood(1.0)), (0.15, 0.4 * drag), (1.95, wood(0.7)))
    return finish(far(x, cutoff, 0.55, rt60=2.2))


# ---------------------------------------------------------------- a breaker clunking

def clunk(low=62, gain=1.0):
    """A big contactor or a breaker handle slamming: a low thump, a steel snap, the cabinet ringing."""
    return gain * (modes(0.6, [(low, 1.0, 0.12), (low * 1.9, 0.5, 0.08), (410, 0.3, 0.07), (977, 0.18, 0.04)], attack=0.0015)
                   + 0.5 * noise_burst(0.6, 0.015, 600, 5000))


def mains(sec, curve, f=60.0, sag=0.0):
    n = int(sec * RATE)
    t = t_of(n)
    ph = 2 * np.pi * np.cumsum(f * (1 - sag * t / sec)) / RATE
    x = sum(a * np.sin(k * ph) for k, a in [(1, 1.0), (2, 0.6), (3, 0.4), (5, 0.2)])
    return x * np.interp(t, np.linspace(0, sec, len(curve)), curve)


def breaker(kind, cutoff=1300):
    if kind == 1:  # thrown on somewhere: the clunk and a far district's power swelling up
        x = at(3.6, (0.0, clunk()), (0.3, 0.6 * clunk(48)), (0.3, 0.3 * mains(3.0, [0, 0.6, 1, 1, 0.7, 0])))
    elif kind == 2:  # thrown off: the clunk and the hum winding down
        x = at(3.0, (0.0, clunk(66)), (0.0, 0.5 * mains(2.6, [1, 0.6, 0.25, 0.05, 0], sag=0.35)))
    elif kind == 3:  # a contactor chattering, trying to pull in, then giving up
        events = [(max(0.0, 0.12 * k + rng.uniform(-0.02, 0.02)), clunk(rng.uniform(80, 110), 0.35)) for k in range(6)]
        x = at(2.4, *events, (0.95, 1.0 * clunk(58)))
    else:  # two clunks, a while apart, nothing after
        x = at(2.8, (0.0, clunk(64)), (1.9, 0.8 * clunk(70)))
    return finish(far(x, cutoff, 0.55, rt60=2.3))


# ---------------------------------------------------------------- chains

def link(gain=1.0):
    """A chain link knocking another: a bright little metal tink."""
    f = rng.uniform(1800, 3600)
    return gain * (modes(0.15, [(f, 1.0, 0.02), (f * 1.47, 0.5, 0.012), (f * 2.3, 0.2, 0.008)]) + 0.3 * noise_burst(0.15, 0.002, 2000, 8000))


def chains(kind, cutoff=2400):
    if kind == 1:  # a hanging chain set swinging: clinks at the ends of each swing, dying down
        events = []
        for swing in range(5):
            s0 = 0.2 + swing * 0.85
            for k in range(rng.integers(2, 5)):
                events.append((s0 + rng.uniform(0, 0.12), link(0.9 * 0.75 ** swing * rng.uniform(0.5, 1))))
        x = at(5.0, *events)
    elif kind == 2:  # a hoist chain running through its block: a fast ratchet, a jolt
        events, t = [], 0.0
        while t < 1.8:
            events.append((t, link(rng.uniform(0.5, 0.8))))
            events.append((t + 0.004, 0.3 * slat(0.6)))
            t += 1 / 22 * rng.uniform(0.85, 1.15)
        events.append((1.85, clunk(90, 0.7)))
        x = at(3.0, *events)
    elif kind == 3:  # a length of chain dropped on concrete: a heavy pour of links
        events = [(s, add(link(rng.uniform(0.6, 1.0)), 0.4 * modes(0.1, [(rng.uniform(300, 500), 1.0, 0.015)])))
                  for s in np.sort(rng.exponential(0.12, 40))]
        events.append((0.0, 0.6 * modes(0.3, [(140, 1.0, 0.05)], attack=0.002)))
        x = at(2.4, *events)
    else:  # one slow clink, a long silence, one more
        x = at(3.2, (0.0, add(link(1.0), 0.6 * link(0.7))), (2.1, link(0.8)))
    return finish(far(x, cutoff, 0.6, rt60=2.4))


# ---------------------------------------------------------------- dripping

def plink(f0, gain=1.0):
    n = int(0.14 * RATE)
    t = t_of(n)
    f = f0 * (1 + 0.6 * (1 - np.exp(-t / 0.012)))
    ring = np.sin(2 * np.pi * np.cumsum(f) / RATE) * env(n, 0.001, 0.02)
    return gain * (ring + 0.25 * noise_burst(0.14, 0.004, 200, 2500))


def tink(f0, gain=1.0):
    """A drop on sheet metal (a duct, a rack's top shelf)."""
    return gain * (modes(0.3, [(f0, 1.0, 0.05), (f0 * 1.6, 0.4, 0.03)]) + 0.3 * noise_burst(0.3, 0.002, 1500, 6000))


def drips(events, cutoff=4000, wet=0.5):
    total = events[-1][0] + 0.5
    return finish(far(at(total, *events), cutoff, wet, rt60=2.6, predelay=0.05), b=0.4)


# ---------------------------------------------------------------- something on the racks

def creak_metal(sec, rate_curve, freqs):
    """A loaded steel upright flexing: stick-slip through the rack's low resonances (Level 0's creak, heavier)."""
    x = l0.creak(sec, rate_curve, freqs, grit=0.05)
    return x


def racks(kind, cutoff=1500):
    if kind == 1:  # an upright groaning under a load that shifted
        x = creak_metal(2.2, [10, 18, 26, 20, 12], [(95, 1.0, 0.03), (210, 0.8, 0.025), (390, 0.4, 0.02)])
        x = at(2.6, (0.0, x), (1.9, 0.5 * slat(0.6)))
    elif kind == 2:  # something quick and light crossing a top shelf: taps running along, a pause, one more
        events, t = [], 0.0
        for k in range(11):
            events.append((t, 0.5 * tink(rng.uniform(500, 800), rng.uniform(0.3, 0.6)) + 0.4 * box(0.25)))
            t += rng.uniform(0.05, 0.09)
        events.append((t + 1.1, 0.4 * tink(600, 0.5)))
        x = at(t + 1.6, *events)
    elif kind == 3:  # a box shoved off a shelf: a scrape, the fall, the thump
        scrape = band(rng.normal(size=int(RATE * 0.5)), 400, 2200, 2) * np.hanning(int(RATE * 0.5)) * 0.35
        x = at(2.2, (0.0, scrape), (0.85, box(1.2)), (0.86, 0.3 * wood(0.5)))
    else:  # the whole run of racking shivering, bolts rattling in their holes
        events = [(s, add(0.5 * slat(rng.uniform(0.3, 1.0)), 0.3 * link(0.4))) for s in np.sort(rng.uniform(0, 1.4, 30))]
        x = at(2.4, *events, (0.0, 0.5 * creak_metal(1.4, [30, 50, 40], [(120, 1.0, 0.03), (260, 0.6, 0.02)])))
    return finish(far(x, cutoff, 0.55, rt60=2.2))


# ---------------------------------------------------------------- steps on concrete

def step(weight=1.0):
    """A boot on bare concrete: a hard heel click with a grit scuff, a lighter toe."""
    heel = modes(0.15, [(180, 0.6, 0.012), (420, 0.8, 0.008), (1100, 0.4, 0.004)], attack=0.0008) + 0.7 * noise_burst(0.15, 0.006, 400, 4000)
    toe = 0.4 * noise_burst(0.1, 0.005, 300, 3000)
    grit = 0.15 * noise_burst(0.15, 0.03, 2000, 6000, attack=0.01)
    return weight * at(0.25, (0, heel), (rng.uniform(0.05, 0.08), toe), (0.01, grit))


def steps(count, gap, gains, stop=False, cutoff=1500, wet=0.6):
    events, t = [], 0.0
    for i in range(count):
        events.append((t, gains[i] * (1.0 if i % 2 == 0 else 0.85) * step()))
        t += gap * rng.uniform(0.94, 1.06)
    x = far(at(t + 0.3, *events), cutoff, wet, rt60=2.3, tail=0.5 if stop else None)
    return finish(x, b=0.1 if stop else 0.4)


# ---------------------------------------------------------------- region loops (seamless)

def periodic(n, lo, hi, tilt=0.5):
    """Band-limited noise that loops over exactly n samples."""
    f = np.fft.rfftfreq(n, 1 / RATE)
    spec = np.zeros(len(f), complex)
    m = (f > lo) & (f < hi)
    spec[m] = (rng.normal(size=m.sum()) + 1j * rng.normal(size=m.sum())) / np.maximum(f[m], 1) ** tilt
    x = np.fft.irfft(spec, n)
    return x / np.abs(x).max()


def cycles(n, freq):
    """The nearest frequency to freq that fits a whole number of cycles in n samples, so the loop stays seamless."""
    sec = n / RATE
    return max(1, round(freq * sec)) / sec


def loop_cold():
    """Cold Storage: the refrigeration plant behind the walls. A compressor's low pulse, evaporator fans' blade hum,
    a hiss of air through the coils. 12 s."""
    n = RATE * 12
    t = t_of(n)
    comp = cycles(n, 29.0)  # the compressor's crank
    ph = 2 * np.pi * comp * t
    x = sum(a * np.sin(k * ph + k) for k, a in [(1, 1.0), (2, 0.6), (3, 0.25), (4, 0.12)]) * 0.5
    fan = cycles(n, 147.0)
    x += 0.18 * np.sin(2 * np.pi * fan * t) * (1 + 0.3 * np.sin(2 * np.pi * cycles(n, 0.25) * t))
    x += 0.1 * np.sin(2 * np.pi * cycles(n, 2 * 147.0 + 3) * t)
    x += 0.5 * periodic(n, 400, 3500, tilt=0.3) * (1 + 0.2 * np.sin(2 * np.pi * cycles(n, 1 / 6) * t))
    x += 0.6 * periodic(n, 25, 120)
    return x


def loop_drainage():
    """Drainage: water running in the drains under the grates and along a channel somewhere: a broad wash with
    babbling bubbles and drops in it. 10 s."""
    n = RATE * 10
    t = t_of(n)
    x = 0.8 * periodic(n, 150, 2500, tilt=0.4) * (1 + 0.25 * np.sin(2 * np.pi * cycles(n, 0.3) * t))
    x += 0.5 * periodic(n, 40, 200)
    bub = np.zeros(n)
    for s in rng.uniform(0, 10, 140):  # little bubbles, wrapped around the end so the loop has no seam
        f0 = rng.uniform(500, 1400)
        k = int(0.04 * RATE)
        tt = t_of(k)
        b = np.sin(2 * np.pi * np.cumsum(f0 * (1 + 0.5 * tt / 0.04)) / RATE) * env(k, 0.001, 0.01) * rng.uniform(0.05, 0.2)
        i = int(s * RATE)
        idx = (np.arange(k) + i) % n
        bub[idx] += b
    for s in rng.uniform(0, 10, 7):  # a few clear drops into the channel
        p = plink(rng.uniform(900, 1400), 0.5)
        idx = (np.arange(len(p)) + int(s * RATE)) % n
        bub[idx] += p
    x += bub
    return x


def loop_machine():
    """Machine Hall: generators running somewhere in the dark. A diesel's firing pulse beating against a second set,
    the alternator's whine, belts slapping. 8 s."""
    n = RATE * 8
    t = t_of(n)
    a, b = cycles(n, 30.0), cycles(n, 30.5)  # two sets a little out of step: a slow beat
    x = np.zeros(n)
    for f, g in ((a, 1.0), (b, 0.7)):
        ph = 2 * np.pi * f * t
        pulse = np.maximum(0, np.sin(ph)) ** 3  # firing knocks
        x += g * (0.6 * pulse + sum(c * np.sin(k * ph + k) for k, c in [(1, 0.5), (2, 0.4), (3, 0.2), (6, 0.08)]))
    x += 0.12 * np.sin(2 * np.pi * cycles(n, 400) * t) + 0.06 * np.sin(2 * np.pi * cycles(n, 800) * t)
    x += 0.2 * periodic(n, 250, 900, tilt=0.2) * (0.6 + 0.4 * np.maximum(0, np.sin(2 * np.pi * a * t)) ** 2)  # exhaust
    belt = cycles(n, 4.0)
    x += 0.25 * periodic(n, 200, 1500, tilt=0.3) * (0.5 + 0.5 * np.maximum(0, np.sin(2 * np.pi * belt * t)) ** 8)
    x += 0.4 * periodic(n, 20, 90)
    return x


def loop(x, cutoff, wet):
    """Distance on a loop: low-pass it and add a reverb that wraps around (circular convolution), so it stays seamless."""
    n = len(x)
    dry = band(band(np.concatenate([x, x, x]), hi=cutoff, order=2), lo=30, order=2)[n:2 * n]  # filters settled: the middle copy
    ir = hall_ir(2.4, min(cutoff * 1.6, 7000))
    ir = np.pad(ir, (0, max(0, n - len(ir))))[:n]
    rev = np.real(np.fft.ifft(np.fft.fft(dry) * np.fft.fft(ir)))
    out = dry * (1 - wet) / np.abs(dry).max() + rev * wet / np.abs(rev).max()
    return norm(out - np.mean(out))


# ---------------------------------------------------------------- the list

SOUNDS = {
    'shutter1': lambda: shutter_rattle([(0.1, 0.9, 30, 1.0), (1.6, 0.6, 26, 0.7)], 3.4),
    'shutter2': lambda: shutter_down(),
    'shutter3': lambda: shutter_bang(),
    'shutter4': lambda: shutter_rattle([(0.1, 1.6, 22, 0.8)], 3.0, cutoff=1200),
    'forklift1': lambda: forklift(1),
    'forklift2': lambda: forklift(2),
    'forklift3': lambda: forklift(3),
    'forklift4': lambda: forklift(4),
    'pallet1': lambda: pallets(1),
    'pallet2': lambda: pallets(2),
    'pallet3': lambda: pallets(3),
    'pallet4': lambda: pallets(4),
    'breaker1': lambda: breaker(1),
    'breaker2': lambda: breaker(2),
    'breaker3': lambda: breaker(3),
    'breaker4': lambda: breaker(4),
    'chains1': lambda: chains(1),
    'chains2': lambda: chains(2),
    'chains3': lambda: chains(3),
    'chains4': lambda: chains(4),
    'drip1': lambda: drips([(0, plink(950))]),
    'drip2': lambda: drips([(0, plink(1200)), (1.3, plink(1180, 0.8))]),
    'drip3': lambda: drips([(0, tink(1700)), (0.9, tink(1720, 0.8)), (1.8, tink(1690, 0.85))], cutoff=5000),
    'drip4': lambda: drips([(0, plink(820)), (0.6, plink(840, 0.9)), (1.2, plink(830, 0.85)), (1.8, plink(825, 0.8))]),
    'drip5': lambda: drips([(0, tink(1400, 0.9)), (0.7, plink(1050, 0.7))], cutoff=4500),
    'racks1': lambda: racks(1),
    'racks2': lambda: racks(2),
    'racks3': lambda: racks(3),
    'racks4': lambda: racks(4),
    'steps1': lambda: steps(6, 0.55, [0.8 ** i for i in range(6)]),
    'steps2': lambda: steps(4, 0.6, [1, 0.95, 1, 0.97], stop=True),
    'steps3': lambda: steps(5, 0.5, [0.45, 0.6, 0.74, 0.88, 1.0], stop=True),
    'steps4': lambda: steps(6, 0.36, [1, 0.85, 0.7, 0.56, 0.44, 0.34], cutoff=1300),
}

LOOPS = {
    'loop_cold': lambda: loop(loop_cold(), 2500, 0.45),
    'loop_drainage': lambda: loop(loop_drainage(), 3500, 0.4),
    'loop_machine': lambda: loop(loop_machine(), 1800, 0.5),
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
