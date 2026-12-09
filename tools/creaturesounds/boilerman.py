"""The Boilerman's sounds, made from scratch (no samples): a giant of boiler plate rooted in a firebox.

  heartbeat1-2  the tell: a double beat, low, like a fist on the inside of a great iron drum, with the drum's short
                ring after. Sent from its boiler's direction to anyone within 200 blocks, under the boiler's rumble
  wake          it heaves up out of the fire: plate groaning against plate, rivets pinging, the fire behind it
                drawing up into a roar
  inhale        it draws the boiler's breath: a long suck rising in pitch, the flue rattling, the fire pulled in
  breath        the breath: a roar of steam and fire, cracking, for two seconds
  spent         emptied: the roar falling away to a hiss, the plate ticking as it cools
  hurt1-2       a blow on boiler plate: a dull clang and a spit of steam
  death         it goes out: a groan of metal sinking, a long hiss running down, the plates settling, the fire guttering
  rush          its heart ridden through a line: steam roaring down a pipe, the pipe ringing

Usage:
  python3 tools/creaturesounds/boilerman.py   writes src/main/resources/assets/backrooms/sounds/entity/boilerman/*.ogg
                                              and prints the sounds.json entries

Levels are set against vanilla mob sounds the way plumber.py does. Needs numpy, scipy and ffmpeg with libvorbis.
"""
import json
import os

import numpy as np

from burnout import RATE, ROOT, at, band, db, decode, fades, norm, punch_db, thump, tt, vanilla, write_ogg
from custodian import chirp_squeal

OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds/entity/boilerman')
rng = np.random.default_rng(4411)
DRUM = (1, 1.59, 2.14, 2.65, 3.16)      # a big riveted drum's partials (a membrane-ish shell)
PLATE = (1, 2.31, 3.93, 5.6)


def wnoise(sec):
    return rng.standard_normal(int(sec * RATE))


def room(x, delays=(0.06, 0.13, 0.23, 0.37, 0.55), gain=0.35):
    """A brick boiler room, ten high: a few heavy reflections."""
    n = int((max(delays) + 0.05) * RATE)
    out = np.concatenate([x, np.zeros(n)])
    for k, d in enumerate(delays):
        i = int(d * RATE)
        out[i:i + len(x)] += band(x, None, 1800 - 250 * k, 2) * gain * (0.72 ** k)
    return out


def shell(sec, f, tau, partials=DRUM):
    t = tt(sec)
    return sum(np.sin(2 * np.pi * f * p * t + rng.random()) / (1 + 0.8 * k) * np.exp(-t / (tau / (1 + 0.5 * k)))
               for k, p in enumerate(partials))


def beat(f, hard):
    """One beat: a soft low blow inside the drum, the shell answering briefly."""
    sec = 0.7
    body = band(thump(sec, f, 0.09), None, 260, 2) * 1.3 * hard
    ring = band(shell(sec, 2.1 * f, 0.18), 60, 900, 2) * 0.35 * hard
    muffle = band(wnoise(sec), 40, 300, 2) * np.exp(-tt(sec) / 0.05) * 0.4 * hard
    return at(sec, (0, body), (0.004, ring), (0, muffle))


def heartbeat(i):
    f = [46, 43][i]
    sec = 1.4
    return fades(room(at(sec, (0, beat(f, 1.0)), (0.27 + 0.02 * i, beat(f * 0.92, 0.75)))), 0.002, 0.2)


def groan(sec, f0, f1, rough=0.35):
    """Plate grinding on plate: a slow, rough, falling or rising tone."""
    g = band(chirp_squeal(sec, f0, f1, jitter=rough, rate=11), 50, 1300, 2)
    return g * np.sin(np.pi * tt(sec) / sec) ** 0.6


def ping(f, tau=0.12):
    return band(shell(0.5, f, tau, PLATE), 600, 8000, 2) * 0.4


def fire(sec, lo=60, hi=1800, crackle=0.3):
    x = band(wnoise(sec), lo, hi, 2)
    pops = np.zeros(int(sec * RATE))
    for _ in range(int(sec * 25)):
        i = rng.integers(0, len(pops) - 200)
        pops[i:i + 200] += band(wnoise(200 / RATE), 1500, 7000, 2) * np.exp(-tt(200 / RATE) / 0.002) * rng.random()
    return x + pops * crackle * 6


def sat(x, k=3.0):
    """Drive it into the iron: a soft clip, for a denser roar."""
    x = x / np.abs(x).max()
    return np.tanh(k * x) / np.tanh(k)


def wake():
    sec = 2.8
    up = groan(2.2, 62, 96) * 0.9
    up2 = groan(1.6, 88, 70) * 0.5
    t = tt(2.4)
    roar = fire(2.4, 50, 1400) * (t / 2.4) ** 1.5 * 0.55
    pings = [(0.35, ping(1900)), (0.8, ping(2300)), (1.2, ping(1700)), (1.6, ping(2600))]
    slam = band(thump(0.5, 50, 0.12), None, 400, 2) * 0.9
    return fades(sat(room(at(sec, (0, up), (0.5, up2), (0.3, roar), (1.95, slam), *pings)), 2.5), 0.01, 0.35)


def inhale():
    sec = 1.6
    t = tt(sec)
    # a long suck: low noise whose band opens and rises
    x = wnoise(sec)
    lo = band(x, 60, 500, 2) * (t / sec)
    mid = band(x, 300, 2400, 2) * (t / sec) ** 2.2
    suck = (lo * 0.8 + mid * 0.6) * np.minimum(1, (sec - t) / 0.04)
    rattle = band(wnoise(sec), 120, 900, 2) * (0.5 + 0.5 * np.sign(np.sin(2 * np.pi * (9 + 14 * t / sec) * t))) * 0.25 * (t / sec)
    hum = np.sin(2 * np.pi * (38 + 30 * (t / sec) ** 2) * t) * 0.5 * (t / sec)
    return fades(room(suck + rattle + band(hum, None, 300, 2)), 0.05, 0.03)


def breath():
    sec = 2.2
    t = tt(sec)
    env = np.minimum(1, t / 0.04) * np.minimum(1, (sec - t) / 0.35)
    steam = band(wnoise(sec), 900, 9000, 2) * 0.55
    roar = fire(sec, 45, 1600, crackle=0.4) * 0.9
    throb = 1 + 0.25 * np.sin(2 * np.pi * 7 * t)
    low = band(thump(sec, 34, 1.2), None, 200, 2) * 0.6
    return fades(sat(room((steam + roar) * throb * env + low * env), 3.5), 0.004, 0.3)


def spent():
    sec = 2.6
    t = tt(sec)
    hiss = band(wnoise(sec), 1500, 9000, 2) * np.exp(-t / 0.5) * 0.6
    roar = fire(sec, 40, 700, crackle=0.15) * np.exp(-t / 0.3) * 0.6
    sag = groan(1.2, 80, 52, rough=0.5) * 0.6
    ticks = [(0.9 + 0.35 * k + 0.1 * rng.random(), ping(2800 + 400 * rng.random(), 0.04) * (0.6 - 0.07 * k)) for k in range(5)]
    return fades(room(at(sec, (0, hiss + roar), (0.15, sag), *ticks)), 0.003, 0.3)


def hurt(i):
    sec = 0.9
    clang = band(shell(0.8, [118, 131][i], 0.22, PLATE), 60, 4000, 2) * 0.8
    hit = band(wnoise(0.03), 300, 5000, 2) * np.exp(-tt(0.03) / 0.005) * 0.9
    spit = band(wnoise(0.4), 2500, 10000, 2) * np.exp(-tt(0.4) / 0.12) * 0.45
    return fades(room(at(sec, (0, clang), (0, hit), (0.04, spit))), 0.001, 0.15)


def death():
    sec = 4.6
    t = tt(3.6)
    sink = groan(2.6, 70, 34, rough=0.5) * 1.0
    hiss = band(wnoise(3.6), 1800, 10000, 2) * np.exp(-t / 1.4) * 0.6
    gutter = fire(3.6, 40, 900, crackle=0.25) * np.exp(-t / 0.9) * (0.6 + 0.4 * np.sin(2 * np.pi * 3 * t) ** 2) * 0.7
    settle = [(1.9, band(thump(0.6, 42, 0.18), None, 300, 2) * 1.1), (2.05, ping(900, 0.4) * 1.2),
              (2.6, band(thump(0.5, 50, 0.12), None, 300, 2) * 0.7), (2.7, ping(1250, 0.3) * 0.8),
              (3.3, ping(2500, 0.06) * 0.5), (3.8, ping(2900, 0.05) * 0.35)]
    last = beat(40, 0.6)
    return fades(room(at(sec, (0, sink), (0, hiss), (0, gutter), *settle, (3.95, last))), 0.01, 0.4)


def rush():
    sec = 1.5
    t = tt(sec)
    env = np.minimum(1, t / 0.15) * np.exp(-np.maximum(0, t - 0.5) / 0.35)
    steam = band(wnoise(sec), 400, 7000, 2)
    sweep = sum(np.sin(2 * np.pi * f * (1 + 0.4 * t) * t) * 0.15 for f in (310, 747, 1277))
    thud = beat(48, 0.8)
    return fades(at(sec, (0, (steam * 0.7 + sweep) * env), (0, thud)), 0.002, 0.2)


WARDEN_HEART = [f'mob/warden/heartbeat_{i}.ogg' for i in range(1, 5)]
RAVAGER_ROAR = [f'mob/ravager/roar{i}.ogg' for i in range(1, 5)]
RAVAGER_HURT = ['mob/ravager/hurt1.ogg']
RAVAGER_DEATH = [f'mob/ravager/death{i}.ogg' for i in range(1, 4)]
# name -> (generators, reference vanilla files, reference played volume, our offset dB, our played volume in Java)
SOUNDS = {
    'heartbeat': ([lambda i=i: heartbeat(i) for i in range(2)], WARDEN_HEART, 1.0, -6.0, 1.0),
    'wake': ([wake], RAVAGER_ROAR, 1.0, -6.0, 1.0),
    'inhale': ([inhale], RAVAGER_ROAR, 1.0, -5.0, 1.0),
    'breath': ([breath], RAVAGER_ROAR, 1.0, -3.0, 1.0),
    'spent': ([spent], RAVAGER_ROAR, 1.0, -6.0, 1.0),
    'hurt': ([lambda i=i: hurt(i) for i in range(2)], RAVAGER_HURT, 1.0, -4.0, 1.0),
    'death': ([death], RAVAGER_DEATH, 1.0, -6.0, 1.0),
    'rush': ([rush], RAVAGER_ROAR, 1.0, -5.0, 1.0),
}
SUBTITLES = {
    'heartbeat': 'Something beats in the boiler',
    'wake': 'Iron groans awake',
    'inhale': 'Something draws breath',
    'breath': 'Steam roars',
    'spent': 'Steam dies away',
    'hurt': 'Boiler plate clangs',
    'death': 'The fire goes out',
    'rush': 'Steam rushes through a pipe',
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
            files.append('backrooms:entity/boilerman/' + fname)
            print(f'{fname:10s} {len(x) / RATE:4.2f} s  peak {db(np.abs(x * gain).max()):6.1f} dBFS  '
                  f'played {punch_db(x * gain) + db(our_vol):6.1f} dB  vs ref {ref:6.1f} ({offset:+.0f})')
        entries['entity.boilerman.' + name] = {'sounds': files, 'subtitle': 'subtitles.backrooms.entity.boilerman.' + name}
    return entries


if __name__ == '__main__':
    e = build()
    print(json.dumps(e, indent=2))
