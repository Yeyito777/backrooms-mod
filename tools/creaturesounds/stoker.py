"""The Stoker's sounds, made from scratch (no samples): the thing that keeps Level 2's lines the way they were.

  tap1-3     its tell: an iron key rapping the steam line overhead, a hard tick and the pipe ringing on for a moment
  turn       a valve wheel forced round by a key: a long, grinding iron squeal in three heaves (2.5 s, Stoker.TURN_TICKS)
  breath1-2  ambient: a slow, hollow breath inside the iron mask
  heave      struck, the key coming up overhead: a strained grunt in the mask rising over 0.65 s (Stoker.WINDUP)
  swing      the key coming down: a whoosh and a heavy iron thud
  step1-3    heavy boots on concrete
  hurt1-2    a grunt in the mask and the key's ring
  death      a long breath out of the mask, the key dropping and ringing on the floor

Usage:
  python3 tools/creaturesounds/stoker.py    writes src/main/resources/assets/backrooms/sounds/entity/stoker/*.ogg and
                                            prints the sounds.json entries
Levels are set against vanilla mob sounds the same way burnout.py does (its helpers are imported from there).
"""
import json
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from burnout import RATE, ROOT, at, band, db, decode, fades, noise, norm, punch_db, ring, thump, tt, vanilla, write_ogg  # noqa: E402

OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds/entity/stoker')
rng = np.random.default_rng(9127)


def pipe_ring(sec, f, tau):
    """A steel pipe struck: inharmonic bending-wave partials, the high ones dying fast."""
    return ring(sec, f, tau, (1, 2.92, 5.41, 8.93))


def tap(i):
    sec = 0.9
    tick = band(noise(0.015), 2500, 11000, 2) * np.exp(-tt(0.015) / 0.003)
    body = pipe_ring(sec, 470 + 35 * i, 0.32) * 0.55
    knock = band(thump(0.08, 160, 0.02), None, 900, 2) * 0.5
    return fades(at(sec, (0, 0.9 * tick), (0, body), (0, knock)), 0.001, 0.15)


def grind(sec, f0, f1):
    """Iron forced over iron: a stick-slip squeal (a rough pulse train at a wandering pitch) through a rusty band."""
    t = tt(sec)
    f = f0 + (f1 - f0) * t / sec + 25 * np.sin(2 * np.pi * 3.1 * t) + 12 * rng.standard_normal(len(t)).cumsum() / np.sqrt(RATE) * 30
    ph = 2 * np.pi * np.cumsum(f) / RATE
    pulses = (np.sin(ph) > 0.85).astype(float) + 0.25 * np.sin(ph * 2.01)
    return band(pulses + 0.3 * noise(sec), 300, 5000, 2)


def turn():
    sec = 2.6
    events = []
    for k, (s, d) in enumerate(((0.0, 0.75), (0.85, 0.8), (1.75, 0.8))):
        t = tt(d)
        env = np.sin(np.pi * t / d) ** 0.6
        events.append((s, grind(d, 420 + 60 * k, 520 + 70 * k) * env * 0.7))
        events.append((s + d - 0.05, 0.5 * band(thump(0.2, 90, 0.05), None, 600, 2)))       # the wheel catches
    events.append((0, 0.2 * band(noise(sec), 60, 300, 2) * np.exp(-tt(sec) / 2.0)))         # pipe groan under it
    return fades(at(sec, *events), 0.01, 0.2)


def breath(i):
    sec = 2.2 + 0.3 * i
    t = tt(sec)
    env = np.sin(np.pi * t / sec) ** 1.5
    hollow = band(noise(sec), 180, 900, 2)
    # through the mask: a comb (a short echo inside the iron) gives it a hollow, tinny body
    d = int(0.0042 * RATE)
    hollow[d:] += 0.7 * hollow[:-d]
    return fades(hollow * env * 0.6, 0.05, 0.3)


def heave():
    sec = 0.7
    t = tt(sec)
    f = 95 + 60 * (t / sec) ** 1.4
    ph = 2 * np.pi * np.cumsum(f) / RATE
    voice = band(np.sign(np.sin(ph)) * 0.4 + noise(sec) * 0.6, 120, 1400, 2) * (0.3 + 0.7 * t / sec)
    d = int(0.0042 * RATE)
    voice[d:] += 0.6 * voice[:-d]
    return fades(voice, 0.03, 0.05)


def swing():
    sec = 0.6
    t = tt(0.25)
    whoosh = band(noise(0.25), 400, 3000, 2) * np.sin(np.pi * t / 0.25) ** 2 * 0.5
    hit = band(thump(0.35, 70, 0.07), None, 600, 2) * 1.2
    return fades(at(sec, (0, whoosh), (0.2, hit), (0.2, 0.25 * pipe_ring(0.4, 610, 0.2))), 0.002, 0.1)


def step(i):
    sec = 0.25
    scuff = band(noise(0.08), 300, 3000, 2) * np.exp(-tt(0.08) / 0.02) * 0.4
    heel = band(thump(0.15, 85 + 10 * i, 0.03), None, 500, 2)
    return fades(at(sec, (0, heel), (0.01, scuff)), 0.001, 0.05)


def hurt(i):
    sec = 0.5
    t = tt(0.35)
    f = (170 - 20 * i) * (0.8 + 0.2 * np.exp(-t / 0.1))
    ph = 2 * np.pi * np.cumsum(f) / RATE
    grunt = band(np.sign(np.sin(ph)) * 0.5 + 0.5 * noise(0.35), 120, 1800, 2) * np.exp(-t / 0.12)
    d = int(0.0042 * RATE)
    grunt[d:] += 0.6 * grunt[:-d]
    return fades(at(sec, (0, grunt), (0.03, 0.3 * pipe_ring(0.45, 560 + 40 * i, 0.2))), 0.002, 0.08)


def death():
    sec = 2.4
    t = tt(1.4)
    out = band(noise(1.4), 150, 800, 2) * np.exp(-t / 0.6) * 0.7
    d = int(0.0042 * RATE)
    out[d:] += 0.6 * out[:-d]
    events = [(0, 0.9 * hurt(0)), (0.25, out), (1.1, 0.6 * pipe_ring(1.2, 520, 0.5)), (1.1, 0.5 * band(thump(0.2, 110, 0.03), None, 800, 2)),
              (1.35, 0.3 * pipe_ring(0.9, 540, 0.35))]
    return fades(at(sec, *events), 0.002, 0.3)


CREAK_STEP = [f'mob/creaking/creaking_step{i}.ogg' for i in range(1, 6)]
CREAK_ATTACK = [f'mob/creaking/creaking_attack{i}.ogg' for i in range(1, 5)]
GOLEM_HIT = [f'mob/irongolem/hit{i}.ogg' for i in range(1, 5)]
# name -> (generators, reference vanilla files, reference played volume, our offset dB, our played volume in Stoker.java)
SOUNDS = {
    'tap': ([lambda i=i: tap(i) for i in range(3)], ['mob/zombie/wood1.ogg'], 1.0, -8.0, 1.0),
    'turn': ([turn], CREAK_ATTACK, 1.0, 0.0, 1.0),
    'breath': ([lambda i=i: breath(i) for i in range(2)], CREAK_STEP, 0.15, +4.0, 1.0),
    'heave': ([heave], CREAK_ATTACK, 1.0, -2.0, 1.0),
    'swing': ([swing], CREAK_ATTACK, 1.0, 0.0, 1.0),
    'step': ([lambda i=i: step(i) for i in range(3)], CREAK_STEP, 0.15, +2.0, 1.0),
    'hurt': ([lambda i=i: hurt(i) for i in range(2)], GOLEM_HIT, 1.0, -2.0, 1.0),
    'death': ([death], ['mob/irongolem/death.ogg'], 1.0, -2.0, 1.0),
}
SUBTITLES = {
    'tap': 'Key raps a pipe',
    'turn': 'Valve wheel squeals',
    'breath': 'Stoker breathes',
    'heave': 'Stoker heaves',
    'swing': 'Stoker swings',
    'step': 'Heavy footsteps',
    'hurt': 'Stoker hurts',
    'death': 'Stoker dies',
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
            files.append('backrooms:entity/stoker/' + fname)
            print(f'{fname:9s} {len(x) / RATE:4.2f} s  peak {db(np.abs(x * gain).max()):6.1f} dBFS  '
                  f'played {punch_db(x * gain) + db(our_vol):6.1f} dB  vs ref {ref:6.1f} ({offset:+.0f})')
        entries['entity.stoker.' + name] = {'sounds': files, 'subtitle': 'subtitles.backrooms.entity.stoker.' + name}
    print(json.dumps(entries, indent=2))
    print(json.dumps({'subtitles.backrooms.entity.stoker.' + k: v for k, v in SUBTITLES.items()}, indent=2))
    return entries


if __name__ == '__main__':
    build()
