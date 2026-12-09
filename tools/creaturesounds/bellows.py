"""The Bellows' sounds, made from scratch (no samples): the great sack of hide at the end of a dead-end tunnel.

  breath1-2  its tell, heard far down the tunnels: one slow, huge breath through a narrow throat, in and out, the
             hide creaking as the folds open and shut (3.6 s; Bellows.BREATH_EVERY, played loud)
  draw       a player in its line: a long rising inhale, the air of the tunnel whistling into the snout, the folds
             groaning open, cut off at the top (3 s, Bellows.DRAW)
  blast      the breath let go: a roaring hiss of steam that comes out hard and runs on down the tunnel (2.4 s)
  slack      after the blast: the sack sagging, a last wheeze and the hide flapping shut
  choke      its mouth stopped: muffled heaves against the patch, wet gulps, a squeak of air past it (2 s, Bellows.CHOKE)
  hurt1-2    a wet slap on hide and a short wheeze
  death      the breath going out of it for good: a long, falling, fluttering groan
  bladder    the air bladder squeezed: a wheezy rush of warm air, breathed in

Usage:
  python3 tools/creaturesounds/bellows.py   writes src/main/resources/assets/backrooms/sounds/entity/bellows/*.ogg and
                                            prints the sounds.json entries
Levels are set against vanilla mob sounds the same way burnout.py does (its helpers are imported from there).
"""
import json
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from burnout import RATE, ROOT, at, band, db, decode, fades, noise, norm, punch_db, thump, tt, vanilla, write_ogg  # noqa: E402

OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds/entity/bellows')
rng = np.random.default_rng(5521)


def sweep_band(x, f0, f1, q=0.25):
    """A band-pass whose centre glides from f0 to f1 over the clip (done in short overlapping blocks)."""
    n = len(x)
    out = np.zeros(n)
    blk = int(0.05 * RATE)
    win = np.hanning(2 * blk)
    for s in range(0, n - blk, blk):
        seg = x[s:s + 2 * blk]
        if len(seg) < 2 * blk:
            seg = np.pad(seg, (0, 2 * blk - len(seg)))
        f = f0 + (f1 - f0) * s / n
        y = band(seg, f * (1 - q), f * (1 + q), 2) * win
        e = min(n, s + 2 * blk)
        out[s:e] += y[:e - s]
    return out


def creak(sec, rate0, rate1, lo=150, hi=1400):
    """Hide stretching: a slow, irregular stick-slip of soft ticks (leather creak)."""
    t = tt(sec)
    r = rate0 + (rate1 - rate0) * t / sec
    ph = np.cumsum(r * (1 + 0.35 * rng.standard_normal(len(t)).cumsum() / np.sqrt(RATE) * 8)) / RATE
    ticks = np.diff(np.floor(ph), prepend=0) > 0
    x = ticks * (0.6 + 0.4 * rng.random(len(t)))
    k = np.exp(-tt(0.012) / 0.003)
    return band(np.convolve(x, k)[:len(t)], lo, hi, 2)


def breath(i):
    sec = 3.6 + 0.3 * i
    t = tt(sec)
    mid = sec * (0.46 + 0.03 * i)
    # in (a rising throat), a beat held, out (lower, rougher)
    env_in = np.clip(np.sin(np.pi * t / mid), 0, None) ** 1.3 * (t < mid)
    env_out = np.clip(np.sin(np.pi * (t - mid - 0.25) / (sec - mid - 0.25)), 0, None) ** 1.1 * (t > mid + 0.25)
    air = noise(sec)
    inhale = sweep_band(air, 260, 520, 0.4) * env_in * 0.8
    exhale = band(air, 70, 420, 2) * env_out * 1.0
    flutter = 1 + 0.35 * np.sin(2 * np.pi * (11 + 2 * i) * t)        # the throat's wet flutter on the way out
    hide = creak(sec, 6, 14) * (env_in + env_out) * 0.35
    rumble = band(noise(sec), 30, 110, 2) * (env_in + env_out) * 0.7
    return fades(inhale + exhale * flutter + hide + rumble, 0.1, 0.4)


def draw():
    sec = 3.0
    t = tt(sec)
    env = (t / sec) ** 1.4
    air = noise(sec)
    whistle = sweep_band(air, 320, 1900, 0.08) * env * 0.9            # through the narrowing snout
    rush = band(air, 150, 2600, 2) * env * 0.5
    groan = creak(sec, 4, 26, 90, 900) * (0.3 + 0.7 * t / sec) * 0.6   # the folds hauled open
    low = band(noise(sec), 30, 120, 2) * env * 0.8
    x = whistle + rush + groan + low
    cut = int((sec - 0.04) * RATE)
    x[cut:] *= np.linspace(1, 0, len(x) - cut)                         # cut off at the top: held
    return fades(x, 0.3, 0.001)


def blast():
    sec = 2.4
    t = tt(sec)
    env = np.minimum(1, t / 0.03) * np.exp(-np.maximum(0, t - 0.25) / 0.9)
    hiss = band(noise(sec), 600, 9000, 2) * env
    roar = band(noise(sec), 40, 300, 2) * env * 1.4
    chug = 1 + 0.25 * np.sin(2 * np.pi * 7 * t) * np.exp(-t / 0.8)     # the folds slamming shut behind it
    slap = band(thump(0.25, 55, 0.06), None, 400, 2) * 1.5
    return fades(at(sec, (0, slap), (0.01, (hiss + roar) * chug)), 0.002, 0.4)


def slack():
    sec = 1.8
    t = tt(sec)
    env = np.exp(-t / 0.6) * np.minimum(1, t / 0.05)
    wheeze = sweep_band(noise(sec), 700, 260, 0.3) * env * 0.6
    flap = creak(sec, 18, 3, 80, 600) * np.exp(-t / 0.9) * 0.8
    return fades(wheeze + flap, 0.01, 0.3)


def choke():
    sec = 2.1
    events = []
    for k in range(6):
        s = 0.05 + k * 0.32 + 0.04 * rng.standard_normal()
        heave = band(thump(0.3, 48 + 6 * k, 0.08), None, 260, 2) * (0.7 + 0.06 * k)
        gulp = band(noise(0.18), 150, 700, 2) * np.exp(-tt(0.18) / 0.05) * 0.5
        events += [(max(0, s), heave), (max(0, s) + 0.08, gulp)]
    squeak = sweep_band(noise(0.5), 1300, 2100, 0.05) * np.sin(np.pi * tt(0.5) / 0.5) * 0.35
    events.append((1.4, squeak))
    return fades(at(sec, *events), 0.005, 0.2)


def hurt(i):
    sec = 0.6
    slap = band(noise(0.06), 200, 3000, 2) * np.exp(-tt(0.06) / 0.012)
    thud = band(thump(0.25, 70 + 12 * i, 0.05), None, 500, 2) * 0.4
    wheeze = sweep_band(noise(0.4), 600 + 100 * i, 350, 0.3) * np.sin(np.pi * tt(0.4) / 0.4) * 0.9
    return fades(at(sec, (0, slap), (0, thud), (0.08, wheeze)), 0.001, 0.08)


def death():
    sec = 3.0
    t = tt(2.6)
    env = np.exp(-t / 1.1) * np.minimum(1, t / 0.1)
    flutter = 1 + 0.5 * np.sin(2 * np.pi * (14 - 3 * t) * t)
    groan = sweep_band(noise(2.6), 420, 90, 0.35) * env * flutter
    low = band(noise(2.6), 30, 120, 2) * env
    return fades(at(sec, (0, hurt(0) * 0.8), (0.2, groan + low), (0.3, creak(2.4, 10, 2, 80, 700) * 0.5)), 0.002, 0.5)


def bladder():
    sec = 1.1
    t = tt(sec)
    env = np.sin(np.pi * t / sec) ** 0.8
    rush = sweep_band(noise(sec), 900, 400, 0.35) * env * 0.7
    squeeze = creak(sec, 30, 8, 200, 1200) * env * 0.5
    return fades(rush + squeeze, 0.02, 0.15)


RAV_IDLE = [f'mob/ravager/idle{i}.ogg' for i in range(1, 4)]
RAV_HURT = [f'mob/ravager/hurt{i}.ogg' for i in range(1, 4)]
# name -> (generators, reference vanilla files, reference played volume, our offset dB, our played volume in Bellows.java)
SOUNDS = {
    'breath': ([lambda i=i: breath(i) for i in range(2)], RAV_IDLE, 1.0, -3.0, 1.0),
    'draw': ([draw], ['mob/breeze/inhale1.ogg'], 1.0, +2.0, 1.0),
    'blast': ([blast], ['mob/ravager/roar1.ogg'], 1.0, -5.0, 1.0),
    'slack': ([slack], RAV_IDLE, 1.0, -6.0, 1.0),
    'choke': ([choke], RAV_HURT, 1.0, -13.0, 1.0),
    'hurt': ([lambda i=i: hurt(i) for i in range(2)], RAV_HURT, 1.0, -9.5, 1.0),
    'death': ([death], ['mob/ravager/death1.ogg'], 1.0, -8.0, 1.0),
    'bladder': ([bladder], ['random/breath.ogg'], 1.0, -4.0, 1.0),
}
SUBTITLES = {
    'breath': 'Something huge breathes',
    'draw': 'Air rushes in',
    'blast': 'Steam roars',
    'slack': 'Hide sags',
    'choke': 'Bellows chokes',
    'hurt': 'Bellows hurts',
    'death': 'Bellows dies',
    'bladder': 'Bladder wheezes',
}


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
            files.append('backrooms:entity/bellows/' + fname)
            print(f'{fname:9s} {len(x) / RATE:4.2f} s  peak {db(np.abs(x * gain).max()):6.1f} dBFS  '
                  f'played {punch_db(x * gain) + db(our_vol):6.1f} dB  vs ref {ref:6.1f} ({offset:+.0f})')
        entries['entity.bellows.' + name] = {'sounds': files, 'subtitle': 'subtitles.backrooms.entity.bellows.' + name}
    print(json.dumps(entries, indent=2))
    print(json.dumps({'subtitles.backrooms.entity.bellows.' + k: v for k, v in SUBTITLES.items()}, indent=2))
    return entries


if __name__ == '__main__':
    build()
