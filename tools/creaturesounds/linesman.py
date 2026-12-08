"""The Linesman's sounds, made from scratch (no samples): a thing that crawls the warehouse's power cables.

  hum         its long-range tell, every 2.5 s while it is on the lines: the cables themselves thrumming at mains
              pitch, a slow swell, the overhead line singing
  pop1-3      a lamp blowing as it passes: a sharp pop, a spit of arcing, glass tinkling down
  crawl1-3    a climbing gaff knocking and scraping along the cable tray overhead
  buzz        it lowers itself over you: a buzz climbing for 1.1 s (Linesman.LOWER), time to step out from under it
  zap         the discharge: a cracking arc and a thump
  fry1        the current back through it: a locked, rising arc-scream with crackle, 1.5 s
  hurt1-2     a porcelain knock, a buzz hiccup
  death       the glass bell breaking on the concrete, the hum dying away

Usage:
  python3 tools/creaturesounds/linesman.py   writes src/main/resources/assets/backrooms/sounds/entity/linesman/*.ogg and
                                             prints the sounds.json entries

Levels are set against vanilla mob sounds the way burnout.py does (its helpers are imported from there).
"""
import json
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from burnout import (RATE, ROOT, at, band, buzz, clicks, db, decode, fades, noise, norm, punch_db, ring, thump, tt,  # noqa: E402
                     vanilla, write_ogg)

OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds/entity/linesman')
rng = np.random.default_rng(6061)


def hum():
    sec = 2.4
    t = tt(sec)
    env = np.sin(np.pi * t / sec) ** 1.2
    mains = band(buzz(sec, 60, harmonics=12, rough=0.15), 40, 1800) * 0.7
    sing = np.sin(2 * np.pi * 120 * t + 0.4 * np.sin(2 * np.pi * 0.7 * t)) * 0.4 + np.sin(2 * np.pi * 180 * t) * 0.2
    shimmer = band(noise(sec), 2000, 6000, 2) * 0.05 * (0.5 + 0.5 * np.sin(2 * np.pi * 6 * t))
    return fades((mains + sing + shimmer) * env, 0.2, 0.4)


def pop(i):
    sec = 1.0
    crack = band(noise(0.03), 500, 12000, 2) * np.exp(-tt(0.03) / 0.005) * 2.5
    spit = clicks(0.25, 260 - 60 * i) * np.exp(-tt(0.25) / 0.08) * 1.2
    glass = sum(ring(0.5, f, 0.1, (1, 2.4)) * a for f, a in ((3000 + 300 * i, 0.3), (4400, 0.2)))
    tinkle = at(0.8, (0.0, glass), (0.2 + 0.05 * i, 0.4 * ring(0.3, 3700, 0.08)), (0.45, 0.25 * ring(0.25, 4800, 0.06)))
    thud = band(thump(0.2, 90, 0.04), None, 500, 2) * 0.6
    return fades(at(sec, (0, crack), (0, thud), (0.01, spit), (0.04, tinkle)), 0.001, 0.15)


def crawl(i):
    sec = 0.35
    knock = at(0.2, (0, ring(0.2, 520 + 80 * i, 0.04, (1, 1.6, 2.7)) * 0.6), (0, band(thump(0.15, 140, 0.03), None, 900, 2)))
    scrape = band(noise(0.2), 1500, 6000, 2) * np.exp(-tt(0.2) / 0.06) * 0.3
    return fades(at(sec, (0, knock), (0.03, scrape)), 0.001, 0.06)


def buzz_up():
    sec = 1.15
    t = tt(sec)
    b = band(buzz(sec, 100, 360, stutter=0.15, rough=0.35), 80, 6000) * (0.3 + 0.7 * (t / sec) ** 1.3)
    arc = clicks(sec, 10 + 200 * (t / sec) ** 2) * (0.4 + t / sec)
    return fades(b + arc, 0.02, 0.04)


def zap():
    sec = 0.7
    crack = band(noise(0.06), 800, 14000, 2) * np.exp(-tt(0.06) / 0.012) * 2.2
    arc = band(buzz(0.35, 420, 120, rough=0.6), 150, 8000) * np.exp(-tt(0.35) / 0.1)
    hit = band(thump(0.4, 60, 0.09), None, 600, 2) * 1.3
    return fades(at(sec, (0, crack), (0.005, 0.9 * arc), (0.01, hit), (0.02, 0.6 * clicks(0.4, 200))), 0.001, 0.1)


def fry():
    sec = 1.6
    t = tt(sec)
    scream = band(buzz(sec, 180, 900, harmonics=9, stutter=0.2, rough=0.55), 150, 8000) * np.sin(np.pi * t / sec) ** 0.4
    sizzle = band(noise(sec), 3000, 12000, 2) * (0.3 + 0.7 * np.abs(np.sin(2 * np.pi * 9 * t))) * 0.3
    arcs = clicks(sec, 300 + 200 * np.sin(np.pi * t / sec)) * 1.3
    return fades(0.8 * scream + sizzle + arcs, 0.005, 0.2)


def hurt(i):
    sec = 0.45
    knock = ring(0.3, 1300 + 300 * i, 0.05, (1, 2.1, 3.7)) * 0.6
    hic = band(buzz(0.25, 110 + 20 * i, 60, stutter=0.4), 60, 3000) * np.exp(-tt(0.25) / 0.09)
    return fades(at(sec, (0, knock), (0.02, 0.9 * hic)), 0.001, 0.06)


def death():
    sec = 2.0
    smash = band(noise(0.05), 600, 12000, 2) * np.exp(-tt(0.05) / 0.01) * 2.0
    thud = band(thump(0.4, 55, 0.1), None, 500, 2) * 1.4
    shards = [(0.02 + 0.6 * rng.random() ** 1.5, (0.2 + 0.4 * rng.random()) * ring(0.4, 2500 + 2500 * rng.random(), 0.08, (1, 2.4)))
              for _ in range(10)]
    t = tt(1.8)
    dying = band(buzz(1.8, 60, 25, stutter=0.1), 30, 1500) * np.exp(-t / 0.6) * 0.9
    return fades(at(sec, (0, smash), (0, thud), (0.05, dying), *shards), 0.001, 0.2)


ENDER_IDLE = [f'mob/endermen/idle{i}.ogg' for i in range(1, 6)]
ENDER_HIT = [f'mob/endermen/hit{i}.ogg' for i in range(1, 5)]
CREAK_STEP = [f'mob/creaking/creaking_step{i}.ogg' for i in range(1, 6)]
CREAK_ATTACK = [f'mob/creaking/creaking_attack{i}.ogg' for i in range(1, 5)]
SOUNDS = {
    'hum': ([hum], ENDER_IDLE, 1.0, -6.0, 3.0),
    'pop': ([lambda i=i: pop(i) for i in range(3)], CREAK_ATTACK, 1.0, 0.0, 2.0),
    'crawl': ([lambda i=i: crawl(i) for i in range(3)], CREAK_STEP, 0.15, +10.0, 0.7),
    'buzz': ([buzz_up], CREAK_ATTACK, 1.0, -1.0, 1.6),
    'zap': ([zap], CREAK_ATTACK, 1.0, +1.0, 1.8),
    'fry': ([fry], ['mob/endermen/scream1.ogg', 'mob/endermen/scream2.ogg'], 1.0, -2.0, 2.0),
    'hurt': ([lambda i=i: hurt(i) for i in range(2)], ENDER_HIT, 1.0, -3.0, 1.0),
    'death': ([death], ['mob/endermen/death.ogg'], 1.0, -8.0, 1.0),
}
SUBTITLES = {
    'hum': 'Cables thrum',
    'pop': 'Lamp pops',
    'crawl': 'Something crawls overhead',
    'buzz': 'Buzzing overhead',
    'zap': 'Linesman discharges',
    'fry': 'Linesman fries',
    'hurt': 'Linesman hurts',
    'death': 'Glass shatters',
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
            files.append('backrooms:entity/linesman/' + fname)
            print(f'{fname:9s} {len(x) / RATE:4.2f} s  peak {db(np.abs(x * gain).max()):6.1f} dBFS  '
                  f'played {punch_db(x * gain) + db(our_vol):6.1f} dB  vs ref {ref:6.1f} ({offset:+.0f})')
        entries['entity.linesman.' + name] = {'sounds': files, 'subtitle': 'subtitles.backrooms.entity.linesman.' + name}
    print(json.dumps(entries, indent=2))
    print(json.dumps({'subtitles.backrooms.entity.linesman.' + k: v for k, v in SUBTITLES.items()}, indent=2))
    return entries


if __name__ == '__main__':
    build()
