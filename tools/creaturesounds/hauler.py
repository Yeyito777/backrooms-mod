"""The Hauler's sounds, made from scratch (no samples): a scavenger that steals the fuses out of breaker boxes.

  chitter1-3  ambient while it works or leaves: dry tongue clicks over a low wet purr; startled, the same higher
  jingle1-4   fuses clinking in its sack as it moves (the game plays it louder the fuller the sack), and the clink
              of one dropping out
  rummage1-2  at a breaker box: fingers scrabbling in sheet metal, a fuse tick against its clip
  hiss        cornered, before it shoves: a throaty hiss rising over 0.55 s (Hauler.WINDUP), time to step back
  shove       the push: a grunt and a thump
  hurt1-3     a yelp, the sack rattling
  death       a long rattling breath out and the sack spilling its fuses on the concrete

Usage:
  python3 tools/creaturesounds/hauler.py    writes src/main/resources/assets/backrooms/sounds/entity/hauler/*.ogg and
                                            prints the sounds.json entries

Levels are set against vanilla mob sounds the same way burnout.py does (its helpers are imported from there).
"""
import json
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from burnout import RATE, ROOT, at, band, db, decode, fades, noise, norm, punch_db, ring, thump, tt, vanilla, write_ogg  # noqa: E402

OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds/entity/hauler')
rng = np.random.default_rng(4471)


def tick(f, tau=0.012):
    """A dry click with a little body: a tongue click, a fingernail on metal."""
    return band(rng.standard_normal(int(0.03 * RATE)) * np.exp(-tt(0.03) / tau * 6), f * 0.6, f * 1.6, 2) \
        + 0.4 * np.sin(2 * np.pi * f * 0.5 * tt(0.03)) * np.exp(-tt(0.03) / tau)


def purr(sec, rate, lo=60, hi=420):
    """A wet throat purr: low noise chopped at a few tens of pulses a second."""
    t = tt(sec)
    gate = 0.5 + 0.5 * np.sign(np.sin(2 * np.pi * rate * t + 0.6 * np.sin(2 * np.pi * 3 * t)))
    gate = np.convolve(gate, np.ones(60) / 60, 'same')
    return band(noise(sec), lo, hi, 2) * gate


def clink(f):
    """A fuse knocking another: glass tube and its metal cap, a short bright ring."""
    return at(0.22, (0, ring(0.22, f, 0.05, (1, 2.32, 3.9)) * 0.6), (0, 0.3 * band(noise(0.01), 3000, 12000, 2)))


def chitter(i, pitch=1.0):
    sec = 0.7 + 0.12 * i
    t = tt(sec)
    env = np.sin(np.pi * t / sec) ** 0.7
    events = [(0, 0.5 * purr(sec, 22 + 3 * i) * env)]
    n = 6 + 3 * i
    for k in range(n):
        off = 0.05 + (sec - 0.15) * (k + rng.random() * 0.6) / n
        events.append((off, 0.7 * tick((900 + 500 * rng.random()) * pitch)))
    return fades(at(sec, *events), 0.01, 0.08)


def jingle(i):
    sec = 0.32
    n = 3 + i % 3
    events = [(0, 0.12 * band(noise(0.2), 900, 4000, 2) * np.exp(-tt(0.2) / 0.06))]   # the canvas shifting
    for k in range(n):
        events.append((0.02 + 0.2 * rng.random(), (0.5 + 0.5 * rng.random()) * clink(2600 + 1900 * rng.random())))
    return fades(at(sec, *events), 0.001, 0.06)


def rummage(i):
    sec = 0.55
    t = tt(sec)
    scrabble = band(noise(sec), 1200, 7000, 2) * (0.4 + 0.6 * (np.sin(2 * np.pi * (11 + 3 * i) * t) > 0.3)) * 0.35
    plate = ring(0.4, 640 + 90 * i, 0.09, (1, 1.47, 2.09, 2.9)) * 0.35          # sheet metal box knocked
    events = [(0, scrabble * np.sin(np.pi * t / sec) ** 0.5), (0.08 + 0.1 * i, plate)]
    for k in range(4):
        events.append((0.05 + 0.4 * rng.random(), 0.5 * tick(2500 + 1500 * rng.random(), 0.006)))
    events.append((0.38, 0.6 * clink(3400)))
    return fades(at(sec, *events), 0.004, 0.06)


def hiss():
    sec = 0.6
    t = tt(sec)
    air = band(noise(sec), 2200, 9000, 2) * (0.2 + 0.8 * (t / sec) ** 1.2)
    growl = purr(sec, 34, 70, 500) * (0.3 + 0.7 * t / sec) * 0.7
    return fades(air + growl, 0.03, 0.05)


def shove():
    sec = 0.4
    grunt = band(noise(0.2), 150, 900, 2) * np.exp(-tt(0.2) / 0.06) * 0.8
    hit = band(thump(0.3, 75, 0.06), None, 700, 2) * 1.2
    return fades(at(sec, (0, grunt), (0.03, hit), (0.05, 0.4 * clink(3100))), 0.002, 0.08)


def hurt(i):
    sec = 0.45
    t = tt(0.3)
    f = (760 - 90 * i) * (0.55 + 0.45 * np.exp(-t / 0.08))
    ph = 2 * np.pi * np.cumsum(f) / RATE
    yelp = band(np.sign(np.sin(ph)) * 0.5 + 0.5 * noise(0.3), 300, 3500, 2) * np.exp(-t / 0.09)
    return fades(at(sec, (0, 0.8 * yelp), (0.04, 0.5 * clink(2900 + 400 * i)), (0.1, 0.4 * clink(4200))), 0.002, 0.06)


def death():
    sec = 1.6
    t = tt(1.0)
    breath = purr(1.0, 18, 80, 900) * np.exp(-t / 0.45) * 0.9
    events = [(0, 0.8 * hurt(0)), (0.2, breath)]
    for k in range(9):
        events.append((0.45 + 0.9 * rng.random() ** 1.6, (0.3 + 0.7 * rng.random()) * clink(2400 + 2400 * rng.random())))
    return fades(at(sec, *events), 0.002, 0.2)


SILVER = [f'mob/silverfish/say{i}.ogg' for i in range(1, 5)]
SILVER_HIT = [f'mob/silverfish/hit{i}.ogg' for i in range(1, 4)]
CREAK_STEP = [f'mob/creaking/creaking_step{i}.ogg' for i in range(1, 6)]
CREAK_ATTACK = [f'mob/creaking/creaking_attack{i}.ogg' for i in range(1, 5)]
# name -> (generators, reference vanilla files, reference played volume, our offset dB, our played volume in Hauler.java)
SOUNDS = {
    'chitter': ([lambda i=i: chitter(i) for i in range(3)], SILVER, 1.0, -3.0, 1.0),
    'jingle': ([lambda i=i: jingle(i) for i in range(4)], CREAK_STEP, 0.15, +12.0, 0.8),
    'rummage': ([lambda i=i: rummage(i) for i in range(2)], CREAK_STEP, 0.15, +10.0, 0.8),
    'hiss': ([hiss], CREAK_ATTACK, 1.0, -2.0, 1.0),
    'shove': ([shove], CREAK_ATTACK, 1.0, 0.0, 1.0),
    'hurt': ([lambda i=i: hurt(i) for i in range(3)], SILVER_HIT, 1.0, -1.0, 1.0),
    'death': ([death], ['mob/silverfish/kill.ogg'], 1.0, -1.0, 1.0),
}
SUBTITLES = {
    'chitter': 'Hauler chitters',
    'jingle': 'Fuses clink',
    'rummage': 'Breaker box rattles',
    'hiss': 'Hauler hisses',
    'shove': 'Hauler shoves',
    'hurt': 'Hauler hurts',
    'death': 'Hauler dies',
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
            files.append('backrooms:entity/hauler/' + fname)
            print(f'{fname:9s} {len(x) / RATE:4.2f} s  peak {db(np.abs(x * gain).max()):6.1f} dBFS  '
                  f'played {punch_db(x * gain) + db(our_vol):6.1f} dB  vs ref {ref:6.1f} ({offset:+.0f})')
        entries['entity.hauler.' + name] = {'sounds': files, 'subtitle': 'subtitles.backrooms.entity.hauler.' + name}
    print(json.dumps(entries, indent=2))
    print(json.dumps({'subtitles.backrooms.entity.hauler.' + k: v for k, v in SUBTITLES.items()}, indent=2))
    return entries


if __name__ == '__main__':
    build()
