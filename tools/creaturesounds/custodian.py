"""The Custodian's sounds, made from scratch (no samples): a night janitor pushing a mop bucket.

  squeak1-4  a dry caster wheel catching and slipping as the bucket rolls: the first thing a player hears, from far off
             (played at volume 3, so it carries about 48 blocks)
  slosh1-3   the water in the bucket rocking
  notice     it smells blood: the wringer's lever creaks and water squeezes out of the mop, then a long breath out
  swab1-3    a wet mop dragged across carpet
  gulp       something dropped goes into the bucket: a plop and a little splash
  windup     the mop comes up out of the bucket, dripping, with a strained low groan (1.0 s, Custodian.WINDUP)
  strike     the mop head coming down: a heavy wet thwack
  hurt1-3    a low grunt and the bucket's handle rattling
  death      it goes down and the bucket goes over: a clatter, a long spill, one last squeak of a wheel

Usage:
  python3 tools/creaturesounds/custodian.py   writes src/main/resources/assets/backrooms/sounds/entity/custodian/*.ogg
                                              and prints the sounds.json entries

Levels are set against vanilla mob sounds as they play in the game, the same way burnout.py and tenant.py do (its
helpers are reused from burnout.py). Needs numpy, scipy and ffmpeg with libvorbis.
"""
import json
import os

import numpy as np

from burnout import RATE, ROOT, at, band, db, decode, fades, norm, noise, punch_db, thump, tt, vanilla, write_ogg

OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds/entity/custodian')
rng = np.random.default_rng(4471)


def wnoise(sec):
    return rng.standard_normal(int(sec * RATE))


def chirp_squeal(sec, f0, f1, jitter=0.04, rate=55):
    """Stick-slip squeal: a tone sweeping f0 -> f1 whose pitch catches and slips (fast random FM) with a few harmonics."""
    t = tt(sec)
    base = f0 * (f1 / f0) ** (t / sec)
    steps = int(sec * rate) + 2
    wob = np.interp(t, np.linspace(0, sec, steps), rng.standard_normal(steps)) * jitter
    f = base * (1 + wob)
    ph = 2 * np.pi * np.cumsum(f) / RATE
    return np.sin(ph) + 0.35 * np.sin(2 * ph) + 0.12 * np.sin(3 * ph)


def voice(sec, f0, f1, formants=((480, 140), (950, 200), (2400, 400)), breath=0.25):
    """A low groan: a buzzy source gliding f0 -> f1 through a few vowel formants, with some breath noise."""
    t = tt(sec)
    f = f0 * (f1 / f0) ** (t / sec) * (1 + 0.01 * np.sin(2 * np.pi * 5.5 * t))
    ph = np.cumsum(f) / RATE
    saw = 2 * (ph % 1) - 1
    src = saw + breath * wnoise(sec)
    return sum(band(src, fc - bw, fc + bw, 2) * (1 / (i + 1)) for i, (fc, bw) in enumerate(formants))


def bubbles(sec, n, lo=500, hi=1400):
    """Rising sine blips: water gulping."""
    out = np.zeros(int(sec * RATE))
    for _ in range(n):
        d = 0.02 + 0.04 * rng.random()
        t = tt(d)
        f0 = lo + (hi - lo) * rng.random()
        b = np.sin(2 * np.pi * np.cumsum(f0 * (1 + 1.5 * t / d)) / RATE) * np.exp(-t / (d / 3))
        i = int(rng.random() * (len(out) - len(b)))
        out[i:i + len(b)] += b * (0.4 + 0.6 * rng.random())
    return out


def clank(sec, f, tau, partials=(1, 2.32, 3.87, 5.1)):
    """Thin metal (the bucket's handle, the wringer): inharmonic partials."""
    t = tt(sec)
    return sum(np.sin(2 * np.pi * f * p * t + rng.random() * 6) * np.exp(-t * p ** 0.7 / tau) / (i + 1)
               for i, p in enumerate(partials))


def water(sec, lo=200, hi=2200):
    """Slosh: noise through a moving band, swelling and settling."""
    t = tt(sec)
    x = wnoise(sec)
    a = band(x, lo, hi * 0.6, 2)
    b = band(x, lo * 1.8, hi, 2)
    mix = 0.5 + 0.5 * np.sin(2 * np.pi * 2.3 * t)
    return a * mix + b * (1 - mix)


# ---------- the sounds ----------
def squeak(i):
    sec = 0.62
    t = tt(sec)
    f = [(1900, 2300), (2500, 2100), (1700, 2600), (2200, 1800)][i]
    a = chirp_squeal(0.16 + 0.03 * i, *f) * np.sin(np.pi * tt(0.16 + 0.03 * i) / (0.16 + 0.03 * i)) ** 0.7
    b = chirp_squeal(0.11, f[1], f[0] * 1.05) * np.sin(np.pi * tt(0.11) / 0.11) ** 0.7
    roll = band(wnoise(sec), 60, 400, 2) * 0.25 * np.sin(np.pi * t / sec)
    return fades(at(sec, (0.0, roll), (0.04, 0.8 * band(a, 900, 9000, 2)), (0.31 + 0.02 * i, 0.55 * band(b, 900, 9000, 2))), 0.01, 0.05)


def slosh(i):
    sec = 0.8 + 0.1 * i
    t = tt(sec)
    env = (1 - np.exp(-t / 0.05)) * np.exp(-t / (0.25 + 0.05 * i))
    return fades(water(sec) * env + 0.25 * bubbles(sec, 5 + 2 * i) * env, 0.005, 0.1)


def notice():
    sec = 1.8
    creak = band(chirp_squeal(0.35, 210, 160, jitter=0.12, rate=30), 120, 3000, 2) * np.sin(np.pi * tt(0.35) / 0.35)
    t = tt(0.7)
    squeeze = band(wnoise(0.7), 600, 5000, 2) * np.exp(-t / 0.25) * (1 - np.exp(-t / 0.02))
    trickle = bubbles(0.9, 14, 700, 1800) * np.exp(-tt(0.9) / 0.35)
    t2 = tt(1.0)
    breath = band(wnoise(1.0), 250, 1400, 2) * np.sin(np.pi * t2 / 1.0) ** 1.5
    return fades(at(sec, (0, 0.6 * creak), (0.15, 0.9 * squeeze), (0.25, 0.5 * trickle), (0.75, 0.55 * breath)), 0.005, 0.15)


def swab(i):
    sec = 0.45
    t = tt(sec)
    slap = band(wnoise(0.05), 300, 3000, 2) * np.exp(-tt(0.05) / 0.012) * 1.5
    drag = band(wnoise(sec), 350 + 60 * i, 2400, 2) * np.exp(-t / 0.18) * (1 - np.exp(-t / 0.03))
    return fades(at(sec, (0, slap), (0.01, drag), (0.05, 0.2 * bubbles(0.3, 3))), 0.002, 0.08)


def gulp():
    sec = 0.4
    t = tt(0.12)
    plop = np.sin(2 * np.pi * np.cumsum(320 * (1 + 2.0 * t / 0.12)) / RATE) * np.exp(-t / 0.04)
    splash = band(wnoise(0.25), 800, 6000, 2) * np.exp(-tt(0.25) / 0.06)
    return fades(at(sec, (0, plop), (0.01, 0.4 * splash), (0.06, 0.3 * bubbles(0.3, 4, 600, 1500))), 0.001, 0.08)


def windup():
    sec = 1.05
    t = tt(0.4)
    lift = band(wnoise(0.4), 300, 2500, 2) * np.sin(np.pi * t / 0.4)
    drips = at(1.0, *[(0.3 + 0.13 * k + 0.03 * rng.random(), np.sin(2 * np.pi * (900 + 400 * rng.random()) * tt(0.05))
                       * np.exp(-tt(0.05) / 0.012) * 0.6) for k in range(5)])
    t2 = tt(0.9)
    groan = voice(0.9, 82, 96) * np.sin(np.pi * t2 / 0.9) ** 0.8 * (0.4 + 0.6 * t2 / 0.9)
    return fades(at(sec, (0, 0.7 * lift), (0, drips), (0.12, 0.9 * groan)), 0.01, 0.08)


def strike():
    sec = 0.6
    hit = band(thump(0.35, 62, 0.08), None, 500, 2) * 1.4
    slap = band(wnoise(0.12), 250, 4000, 2) * np.exp(-tt(0.12) / 0.03) * 1.2
    spray = band(wnoise(0.4), 1500, 8000, 2) * np.exp(-tt(0.4) / 0.1) * 0.3
    return fades(at(sec, (0, slap), (0.003, hit), (0.02, spray)), 0.001, 0.1)


def hurt(i):
    sec = 0.55
    t = tt(0.35)
    grunt = voice(0.35, 95 + 8 * i, 70 + 5 * i) * np.sin(np.pi * t / 0.35) ** 0.5
    rattle = clank(0.4, 520 + 70 * i, 0.12) * 0.35
    return fades(at(sec, (0, grunt), (0.03, rattle), (0.12, 0.2 * clank(0.3, 610 + 50 * i, 0.08))), 0.003, 0.08)


def death():
    sec = 2.6
    t = tt(1.0)
    groan = voice(1.0, 90, 48) * np.exp(-t / 0.5) * 0.9
    crash = at(0.9, (0, clank(0.9, 430, 0.3) * 0.6), (0, band(wnoise(0.08), 400, 6000, 2) * np.exp(-tt(0.08) / 0.02)))
    t2 = tt(1.8)
    spill = band(wnoise(1.8), 180, 3000, 2) * (1 - np.exp(-t2 / 0.05)) * np.exp(-t2 / 0.6) + 0.3 * bubbles(1.8, 18) * np.exp(-t2 / 0.6)
    wheel = band(chirp_squeal(0.25, 2000, 1500), 900, 9000, 2) * np.sin(np.pi * tt(0.25) / 0.25) * 0.35
    return fades(at(sec, (0, groan), (0.35, crash), (0.38, spill), (2.1, wheel)), 0.005, 0.2)


# name -> (generators, reference vanilla files, reference played volume, our offset dB, our played volume in Custodian.java
# (the game clamps a sound's loudness at volume 1; more only carries it farther))
ENDER_IDLE = [f'mob/endermen/idle{i}.ogg' for i in range(1, 6)]
ENDER_HIT = [f'mob/endermen/hit{i}.ogg' for i in range(1, 5)]
CREAK_ATTACK = [f'mob/creaking/creaking_attack{i}.ogg' for i in range(1, 5)]
CREAK_STEP = [f'mob/creaking/creaking_step{i}.ogg' for i in range(1, 6)]
SOUNDS = {
    'squeak': ([lambda i=i: squeak(i) for i in range(4)], ENDER_IDLE, 1.0, -5.0, 1.0),
    'slosh': ([lambda i=i: slosh(i) for i in range(3)], ENDER_IDLE, 1.0, -9.0, 1.0),
    'notice': ([notice], ENDER_IDLE, 1.0, -2.0, 1.0),
    'swab': ([lambda i=i: swab(i) for i in range(3)], CREAK_STEP, 0.15, +4.0, 1.0),
    'gulp': ([gulp], CREAK_STEP, 0.15, +4.0, 0.9),
    'windup': ([windup], CREAK_ATTACK, 1.0, -2.0, 1.0),
    'strike': ([strike], CREAK_ATTACK, 1.0, +1.0, 1.0),
    'hurt': ([lambda i=i: hurt(i) for i in range(3)], ENDER_HIT, 1.0, -3.0, 1.0),
    'death': ([death], ['mob/endermen/death.ogg'], 1.0, -5.0, 1.0),
}
SUBTITLES = {
    'squeak': 'Bucket wheels squeak',
    'slosh': 'Water sloshes',
    'notice': 'Mop wrung out',
    'swab': 'Mop swabs',
    'gulp': 'Something drops in a bucket',
    'windup': 'Mop lifted dripping',
    'strike': 'Custodian strikes',
    'hurt': 'Custodian hurts',
    'death': 'Bucket tips over',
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
            files.append('backrooms:entity/custodian/' + fname)
            print(f'{fname:9s} {len(x) / RATE:4.2f} s  peak {db(np.abs(x * gain).max()):6.1f} dBFS  '
                  f'played {punch_db(x * gain) + db(our_vol):6.1f} dB  vs ref {ref:6.1f} ({offset:+.0f})')
        entries['entity.custodian.' + name] = {'sounds': files, 'subtitle': 'subtitles.backrooms.entity.custodian.' + name}
    return entries


if __name__ == '__main__':
    e = build()
    print(json.dumps(e, indent=2))
