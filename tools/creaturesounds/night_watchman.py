"""The Night Watchman's sounds, made from scratch (no samples): a watchman on his round with a bull's-eye lantern.

  step1-4    a heavy boot set down on concrete, slow (heard a fair way off in the quiet)
  creak1-3   the lantern swinging on its wire bail: a dry metal creak, the first thing a player hears
  whistle    found you: a pea whistle, two short blasts and a long one, the pea trilling (played loud: it carries
             about 100 blocks, and things in the dark come to it)
  clock      at a station: a key pushed into a watchman's clock and turned, a ratchet and a clunk
  windup     the truncheon comes up: coat cloth swishing, a leather creak (0.8 s, NightWatchman.WINDUP)
  strike     a rubber truncheon landing: a short heavy thud
  hurt1-3    a muffled grunt inside the hood, the lantern rattling
  death      it goes down: the coat slumps, the lantern lands on the concrete and rolls, the glass rings
  and the Watchman's Lantern item's shutter (sounds/item/watchmans_lantern/): open, close (a tin shutter sliding round
  the lens and catching)

Usage:
  python3 tools/creaturesounds/night_watchman.py   writes src/main/resources/assets/backrooms/sounds/entity/night_watchman/*.ogg
                                                   and prints the sounds.json entries

Levels are set against vanilla mob sounds the way custodian.py does (helpers from burnout.py and custodian.py).
Needs numpy, scipy and ffmpeg with libvorbis.
"""
import json
import os

import numpy as np

from burnout import RATE, ROOT, at, band, db, decode, fades, norm, punch_db, thump, tt, vanilla, write_ogg
from custodian import chirp_squeal, clank, voice

OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds/entity/night_watchman')
rng = np.random.default_rng(9113)


def wnoise(sec):
    return rng.standard_normal(int(sec * RATE))


def step(i):
    sec = 0.32
    heel = band(thump(0.12, 70 + 6 * i, 0.03), None, 400, 2) * 1.2
    scuff = band(wnoise(0.09), 500, 5000, 2) * np.exp(-tt(0.09) / 0.018) * 0.7
    grit = band(wnoise(0.2), 2500, 9000, 2) * np.exp(-tt(0.2) / 0.05) * 0.12
    return fades(at(sec, (0, scuff), (0.004, heel), (0.02, grit)), 0.001, 0.05)


def creak(i):
    sec = 0.55 + 0.08 * i
    f = [(820, 610), (690, 900), (760, 540)][i]
    c = chirp_squeal(0.3 + 0.06 * i, *f, jitter=0.09, rate=40)
    c = band(c, 300, 6000, 2) * np.sin(np.pi * tt(len(c) / RATE) / (len(c) / RATE)) ** 0.8
    tick = clank(0.15, 1400 + 120 * i, 0.03) * 0.25
    return fades(at(sec, (0, 0.8 * c), (0.28 + 0.05 * i, tick)), 0.01, 0.06)


def blast(sec, f=3050):
    """A pea whistle: a bright tone whose pitch and loudness trill as the pea spins, with breath noise."""
    t = tt(sec)
    trill = np.sin(2 * np.pi * (28 + 3 * np.sin(2 * np.pi * 0.7 * t)) * t)
    fr = f * (1 + 0.035 * trill) * (1 - 0.03 * np.exp(-t / 0.05))
    ph = 2 * np.pi * np.cumsum(fr) / RATE
    tone = (np.sin(ph) + 0.18 * np.sin(2 * ph)) * (0.75 + 0.25 * trill)
    breath = band(wnoise(sec), 2000, 7000, 2) * 0.22
    env = (1 - np.exp(-t / 0.012)) * np.minimum(1, (sec - t) / 0.04)
    return (tone + breath) * env


def whistle():
    sec = 2.4
    return fades(at(sec, (0, blast(0.22)), (0.36, blast(0.22)), (0.72, blast(1.4))), 0.002, 0.15)


def clock():
    sec = 1.3
    insert = band(wnoise(0.12), 1500, 8000, 2) * np.exp(-tt(0.12) / 0.04) * 0.5
    clicks = at(0.4, *[(0.05 * k + 0.01 * rng.random(), clank(0.05, 2600 + 300 * rng.random(), 0.01) * 0.5) for k in range(7)])
    clunk = at(0.4, (0, band(thump(0.25, 140, 0.04), None, 1500, 2)), (0, clank(0.4, 380, 0.09) * 0.5))
    return fades(at(sec, (0, insert), (0.25, clicks), (0.7, clunk)), 0.002, 0.1)


def windup():
    sec = 0.85
    t = tt(0.5)
    swish = band(wnoise(0.5), 250, 3000, 2) * np.sin(np.pi * t / 0.5) ** 1.5
    leather = band(chirp_squeal(0.25, 260, 200, jitter=0.15, rate=25), 150, 2500, 2) * np.sin(np.pi * tt(0.25) / 0.25)
    breath = band(wnoise(0.6), 300, 1500, 2) * np.sin(np.pi * tt(0.6) / 0.6) * 0.35
    return fades(at(sec, (0, 0.8 * swish), (0.2, 0.5 * leather), (0.15, breath)), 0.01, 0.08)


def strike():
    sec = 0.45
    hit = band(thump(0.3, 75, 0.06), None, 600, 2) * 1.5
    smack = band(wnoise(0.06), 200, 2500, 2) * np.exp(-tt(0.06) / 0.015)
    return fades(at(sec, (0, smack), (0.002, hit)), 0.001, 0.08)


def hurt(i):
    sec = 0.6
    t = tt(0.32)
    grunt = band(voice(0.32, 105 + 10 * i, 82 + 6 * i), None, 1800, 2) * np.sin(np.pi * t / 0.32) ** 0.5
    rattle = at(0.45, (0, clank(0.45, 900 + 110 * i, 0.1) * 0.3), (0, clank(0.3, 1350 + 80 * i, 0.06) * 0.2))
    return fades(at(sec, (0, grunt), (0.04, rattle)), 0.003, 0.08)


def death():
    sec = 2.8
    t = tt(0.9)
    groan = band(voice(0.9, 92, 50), None, 1600, 2) * np.exp(-t / 0.45) * 0.8
    slump = at(0.4, (0, band(thump(0.4, 55, 0.1), None, 500, 2) * 1.2), (0, band(wnoise(0.4), 200, 2500, 2) * np.exp(-tt(0.4) / 0.1) * 0.5))
    land = at(1.2, (0, clank(1.2, 640, 0.35) * 0.7), (0, band(wnoise(0.05), 1000, 8000, 2) * np.exp(-tt(0.05) / 0.01)))
    roll = band(wnoise(1.0), 400, 4000, 2) * np.exp(-tt(1.0) / 0.4) * 0.25 * (1 + 0.6 * np.sin(2 * np.pi * 9 * tt(1.0)))
    glass = np.sin(2 * np.pi * 4200 * tt(0.8)) * np.exp(-tt(0.8) / 0.25) * 0.12
    return fades(at(sec, (0, groan), (0.4, slump), (0.75, land), (0.8, glass), (0.9, roll)), 0.005, 0.25)


ENDER_IDLE = [f'mob/endermen/idle{i}.ogg' for i in range(1, 6)]
ENDER_HIT = [f'mob/endermen/hit{i}.ogg' for i in range(1, 5)]
CREAK_ATTACK = [f'mob/creaking/creaking_attack{i}.ogg' for i in range(1, 5)]
CREAK_STEP = [f'mob/creaking/creaking_step{i}.ogg' for i in range(1, 6)]
# name -> (generators, reference vanilla files, reference played volume, our offset dB, our played volume in NightWatchman.java)
SOUNDS = {
    'step': ([lambda i=i: step(i) for i in range(4)], CREAK_STEP, 0.15, +2.0, 1.0),
    'creak': ([lambda i=i: creak(i) for i in range(3)], ENDER_IDLE, 1.0, -7.0, 1.0),
    'whistle': ([whistle], ENDER_IDLE, 1.0, +2.0, 1.0),
    'clock': ([clock], CREAK_STEP, 0.15, +5.0, 1.0),
    'windup': ([windup], CREAK_ATTACK, 1.0, -3.0, 1.0),
    'strike': ([strike], CREAK_ATTACK, 1.0, -3.0, 1.0),
    'hurt': ([lambda i=i: hurt(i) for i in range(3)], ENDER_HIT, 1.0, -3.0, 1.0),
    'death': ([death], ['mob/endermen/death.ogg'], 1.0, -5.0, 1.0),
}
SUBTITLES = {
    'step': 'Heavy footsteps',
    'creak': 'Lantern creaks',
    'whistle': 'Whistle blows',
    'clock': 'Key turns',
    'windup': 'Truncheon raised',
    'strike': 'Night Watchman strikes',
    'hurt': 'Night Watchman hurts',
    'death': 'Lantern falls',
}


def shutter(opening):
    sec = 0.35
    t = tt(0.16)
    slide = band(wnoise(0.16), 1800, 7000, 2) * np.sin(np.pi * t / 0.16) ** 0.6 * 0.5
    catch = clank(0.2, 1900 if opening else 1500, 0.035) * 0.8
    return fades(at(sec, (0, slide), (0.15, catch)), 0.002, 0.05)


ITEM_OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds/item/watchmans_lantern')


def build_item(obj):
    entries = {}
    ref = np.mean([punch_db(decode(obj(r))) for r in CREAK_STEP]) + db(0.15)
    for name, opening in (('open', True), ('close', False)):
        x = norm(shutter(opening))
        gain = 10 ** ((ref + 6.0 - db(0.7) - punch_db(x)) / 20)
        write_ogg(x * min(gain, 1.0), os.path.join(ITEM_OUT, name + '.ogg'))
        entries['item.watchmans_lantern.' + name] = {'sounds': ['backrooms:item/watchmans_lantern/' + name],
                                                     'subtitle': 'subtitles.backrooms.item.watchmans_lantern.' + name}
    return entries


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
            files.append('backrooms:entity/night_watchman/' + fname)
            print(f'{fname:9s} {len(x) / RATE:4.2f} s  peak {db(np.abs(x * gain).max()):6.1f} dBFS  '
                  f'played {punch_db(x * gain) + db(our_vol):6.1f} dB  vs ref {ref:6.1f} ({offset:+.0f})')
        entries['entity.night_watchman.' + name] = {'sounds': files, 'subtitle': 'subtitles.backrooms.entity.night_watchman.' + name}
    entries.update(build_item(obj))
    return entries


if __name__ == '__main__':
    e = build()
    print(json.dumps(e, indent=2))
