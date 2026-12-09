"""The Plumber's sounds, made from scratch (no samples): a blind tradesman walking a steam line with a pipe wrench.

  tap1-3     one knock of the wrench's jaw on the iron pipe overhead: a bright ring with the pipe's long tail. It
             knocks twice, a beat apart (Plumber.TAP_TICKS), every few blocks: the first thing a player hears
  clang      it has heard you: one hard blow on the pipe, ringing down the tunnels (played loud, heard ~80 blocks)
  step1-4    a heavy work boot on wet concrete
  scrape1-2  the wrench's jaw dragging on the concrete for a step
  wrap       wrapping a cracked joint: tape torn off a roll and wound round, pulled tight with a squeak
  windup     the wrench drawn back: canvas, the jaw ticking against the wall
  strike     the wrench landing: a heavy blunt blow with a little iron in it
  hurt1-3    a sharp hiss of steam from its collar and a dull metal groan
  death      it goes down: a long hiss running out, the wrench landing on the concrete and the dial's glass cracking

Usage:
  python3 tools/creaturesounds/plumber.py   writes src/main/resources/assets/backrooms/sounds/entity/plumber/*.ogg
                                            and prints the sounds.json entries

Levels are set against vanilla mob sounds the way night_watchman.py does. Needs numpy, scipy and ffmpeg with libvorbis.
"""
import json
import os

import numpy as np

from burnout import RATE, ROOT, at, band, db, decode, fades, norm, punch_db, thump, tt, vanilla, write_ogg
from custodian import chirp_squeal, clank, voice

OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds/entity/plumber')
rng = np.random.default_rng(2207)
PIPE = (1, 2.41, 4.12, 6.05, 8.3)       # a hollow steel pipe's partials


def wnoise(sec):
    return rng.standard_normal(int(sec * RATE))


def echo(x, delays=(0.09, 0.17, 0.31, 0.47), gain=0.32):
    """A tunnel: a few dull reflections."""
    n = int((max(delays) + 0.05) * RATE)
    out = np.concatenate([x, np.zeros(n)])
    for k, d in enumerate(delays):
        i = int(d * RATE)
        out[i:i + len(x)] += band(x, None, 2500 - 400 * k, 2) * gain * (0.7 ** k)
    return out


def pipe_ring(sec, f, tau, hard=1.0):
    t = tt(sec)
    s = sum(np.sin(2 * np.pi * f * p * t + rng.random()) / (1 + 0.6 * k) * np.exp(-t / (tau / (1 + 0.35 * k)))
            for k, p in enumerate(PIPE))
    hit = band(wnoise(0.02), 1500, 9000, 2) * np.exp(-tt(0.02) / 0.003) * 0.8 * hard
    return at(sec, (0, s), (0, hit))


def tap(i):
    f = [612, 655, 588][i]
    knock = at(0.6, (0, pipe_ring(0.6, f, 0.22) * 0.9), (0, band(thump(0.08, 180, 0.015), None, 900, 2) * 0.5))
    return fades(echo(knock), 0.001, 0.12)


def clang():
    blow = at(2.2, (0, pipe_ring(2.2, 410, 0.7, hard=1.6)), (0, band(thump(0.2, 95, 0.05), None, 700, 2) * 1.2))
    shudder = pipe_ring(2.2, 205, 1.1) * 0.35
    return fades(echo(blow + shudder, delays=(0.12, 0.26, 0.45, 0.7), gain=0.45), 0.001, 0.4)


def step(i):
    sec = 0.34
    heel = band(thump(0.13, 66 + 5 * i, 0.035), None, 380, 2) * 1.2
    scuff = band(wnoise(0.1), 400, 4500, 2) * np.exp(-tt(0.1) / 0.02) * 0.6
    wet = band(wnoise(0.16), 900, 5000, 2) * np.exp(-tt(0.16) / 0.04) * 0.18 * (1 + np.sin(2 * np.pi * 37 * tt(0.16)))
    return fades(at(sec, (0, scuff), (0.004, heel), (0.03, wet)), 0.001, 0.05)


def scrape(i):
    sec = 0.7
    t = tt(0.55)
    grind = band(wnoise(0.55), 700 + 150 * i, 6000, 2) * np.sin(np.pi * t / 0.55) ** 0.7
    grind *= 1 + 0.5 * np.sign(np.sin(2 * np.pi * (23 + 5 * i) * t)) * (rng.random(len(t)) < 0.4)
    ting = clank(0.3, 1700 + 200 * i, 0.05) * 0.15
    return fades(at(sec, (0, 0.5 * grind), (0.42, ting)), 0.02, 0.08)


def wrap():
    sec = 2.3
    out = np.zeros(int(sec * RATE))
    rip = band(wnoise(0.22), 1500, 9000, 2) * np.exp(-tt(0.22) / 0.08) * (1 + 0.8 * np.sin(2 * np.pi * 140 * tt(0.22)))
    out = out + at(sec, (0.05, 0.6 * rip))
    for k in range(4):
        t0 = 0.4 + 0.4 * k
        wind = band(wnoise(0.3), 600, 4000, 2) * np.sin(np.pi * tt(0.3) / 0.3) ** 1.2 * 0.35
        out = out + at(sec, (t0, wind))
    squeak = band(chirp_squeal(0.25, 900, 1300, jitter=0.1, rate=30), 500, 5000, 2) * np.sin(np.pi * tt(0.25) / 0.25) * 0.45
    tug = band(thump(0.1, 160, 0.03), None, 1200, 2) * 0.4
    return fades(out + at(sec, (2.0, squeak), (2.12, tug)), 0.005, 0.1)


def windup():
    sec = 0.9
    t = tt(0.6)
    swish = band(wnoise(0.6), 250, 2500, 2) * np.sin(np.pi * t / 0.6) ** 1.5
    tick = clank(0.25, 1300, 0.04) * 0.25
    breath = band(wnoise(0.7), 300, 1400, 2) * np.sin(np.pi * tt(0.7) / 0.7) * 0.3
    return fades(at(sec, (0, 0.8 * swish), (0.45, tick), (0.1, breath)), 0.01, 0.08)


def strike():
    sec = 0.6
    hit = band(thump(0.32, 70, 0.07), None, 650, 2) * 1.5
    smack = band(wnoise(0.06), 200, 3000, 2) * np.exp(-tt(0.06) / 0.015)
    iron = pipe_ring(0.4, 330, 0.08, hard=0.2) * 0.25
    return fades(at(sec, (0, smack), (0.002, hit), (0.004, iron)), 0.001, 0.1)


def hiss(sec, lo=2500, hi=11000, tau=None):
    t = tt(sec)
    x = band(wnoise(sec), lo, hi, 2)
    env = (1 - np.exp(-t / 0.01)) * (np.exp(-t / tau) if tau else np.minimum(1, (sec - t) / 0.05))
    return x * env


def hurt(i):
    sec = 0.7
    groan = band(chirp_squeal(0.35, 160 + 20 * i, 120 + 10 * i, jitter=0.2, rate=18), None, 1500, 2) * np.sin(np.pi * tt(0.35) / 0.35)
    return fades(at(sec, (0, hiss(0.45 + 0.05 * i, tau=0.18) * 0.8), (0.03, 0.6 * groan)), 0.002, 0.1)


def death():
    sec = 3.2
    long_hiss = hiss(2.2, 2000, 10000, tau=0.9) * 0.7
    groan = band(voice(1.0, 85, 48), None, 1400, 2) * np.exp(-tt(1.0) / 0.5) * 0.6
    slump = at(0.4, (0, band(thump(0.4, 55, 0.1), None, 500, 2) * 1.2), (0, band(wnoise(0.4), 200, 2500, 2) * np.exp(-tt(0.4) / 0.1) * 0.5))
    land = at(1.4, (0, pipe_ring(1.4, 520, 0.3, hard=1.0) * 0.6), (0.18, pipe_ring(1.0, 560, 0.2, hard=0.5) * 0.3))
    glass = at(0.3, (0, band(wnoise(0.04), 3000, 11000, 2) * np.exp(-tt(0.04) / 0.006) * 0.6),
               (0.03, np.sin(2 * np.pi * 5100 * tt(0.25)) * np.exp(-tt(0.25) / 0.06) * 0.15))
    return fades(at(sec, (0, long_hiss), (0.05, groan), (0.5, slump), (0.85, land), (0.95, glass)), 0.005, 0.3)


ENDER_IDLE = [f'mob/endermen/idle{i}.ogg' for i in range(1, 6)]
ENDER_HIT = [f'mob/endermen/hit{i}.ogg' for i in range(1, 5)]
CREAK_ATTACK = [f'mob/creaking/creaking_attack{i}.ogg' for i in range(1, 5)]
CREAK_STEP = [f'mob/creaking/creaking_step{i}.ogg' for i in range(1, 6)]
# name -> (generators, reference vanilla files, reference played volume, our offset dB, our played volume in Plumber.java)
SOUNDS = {
    'tap': ([lambda i=i: tap(i) for i in range(3)], ENDER_IDLE, 1.0, -4.0, 1.0),
    'clang': ([clang], ENDER_IDLE, 1.0, +1.0, 1.0),
    'step': ([lambda i=i: step(i) for i in range(4)], CREAK_STEP, 0.15, +2.0, 1.0),
    'scrape': ([lambda i=i: scrape(i) for i in range(2)], CREAK_STEP, 0.15, +3.0, 1.0),
    'wrap': ([wrap], CREAK_STEP, 0.15, +4.0, 1.0),
    'windup': ([windup], CREAK_ATTACK, 1.0, -3.0, 1.0),
    'strike': ([strike], CREAK_ATTACK, 1.0, -2.0, 1.0),
    'hurt': ([lambda i=i: hurt(i) for i in range(3)], ENDER_HIT, 1.0, -3.0, 1.0),
    'death': ([death], ['mob/endermen/death.ogg'], 1.0, -5.0, 1.0),
}
SUBTITLES = {
    'tap': 'Wrench taps a pipe',
    'clang': 'Wrench bangs a pipe',
    'step': 'Heavy footsteps',
    'scrape': 'Wrench scrapes',
    'wrap': 'Joint wrapped',
    'windup': 'Wrench drawn back',
    'strike': 'Plumber strikes',
    'hurt': 'Plumber hisses',
    'death': 'Plumber falls',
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
            files.append('backrooms:entity/plumber/' + fname)
            print(f'{fname:9s} {len(x) / RATE:4.2f} s  peak {db(np.abs(x * gain).max()):6.1f} dBFS  '
                  f'played {punch_db(x * gain) + db(our_vol):6.1f} dB  vs ref {ref:6.1f} ({offset:+.0f})')
        entries['entity.plumber.' + name] = {'sounds': files, 'subtitle': 'subtitles.backrooms.entity.plumber.' + name}
    return entries


if __name__ == '__main__':
    e = build()
    print(json.dumps(e, indent=2))
