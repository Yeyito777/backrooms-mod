"""The Shipment's sounds, made from scratch (no samples): something wrapped in stretch film, sealed in a steel
shipping container.

  knock1-2     from inside the sealed container: three dull blows on the steel, the box booming round them
  shift1-2     up close: something inside shifting its weight, film crackling, feet dragging on the steel floor
  seal_tug     pulling at the bolt seal: its plastic creaks, the bolt rattles in the lock rod's handle
  seal_snap    the seal gives: a sharp crack, the bolt pinging off the concrete
  doors        the container's doors: lock rods turned (clunks), a long hinge groan, the door banging on its stop
  tear         it tears free: film stretching and splitting, a strap snapping
  step1-4      its shuffle: wrapped feet dragging on concrete, a soft weight set down
  crinkle1-3   the film crackling as it moves
  windup       both arms up: the film stretching, creaking
  strike       both arms down: a heavy dull blow
  hurt1-3      a crunch of plastic and a muffled sound under it
  death        it folds over: a long crackle settling, a heavy weight on the concrete
  delivered    redelivered: a pallet jack's valve let go and something heavy set down (played loud: heard ~48 blocks)
  and the Waybill item's unfold (sounds/item/waybill/unfold): stiff paper unfolded

Usage:
  python3 tools/creaturesounds/shipment.py   writes src/main/resources/assets/backrooms/sounds/entity/shipment/*.ogg
                                             and prints the sounds.json entries

Levels are set against vanilla mob sounds the way night_watchman.py does. Needs numpy, scipy and ffmpeg with libvorbis.
"""
import json
import os

import numpy as np

from burnout import RATE, ROOT, at, band, clicks, db, decode, fades, norm, punch_db, thump, tt, vanilla, write_ogg
from custodian import chirp_squeal, clank, voice

OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds/entity/shipment')
ITEM_OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/sounds/item/waybill')
rng = np.random.default_rng(7741)


def wnoise(sec):
    return rng.standard_normal(int(sec * RATE))


def boom(sec, f=62):
    """The container's steel box ringing low round a blow: a few low inharmonic modes, slow decay."""
    t = tt(sec)
    modes = ((f, 0.35, 1.0), (f * 1.61, 0.22, 0.6), (f * 2.37, 0.15, 0.45), (f * 3.9, 0.08, 0.25))
    return sum(a * np.sin(2 * np.pi * fm * t + rng.random() * 6) * np.exp(-t / tau) for fm, tau, a in modes)


def blow(f=58):
    """One fist (or worse) on the steel from inside: a dull thud and the box's boom."""
    hit = band(thump(0.18, 90 + 15 * rng.random(), 0.03), None, 500, 2) * 1.3
    box = band(boom(0.7, f + 6 * rng.random()), None, 900, 2) * 0.9
    slap = band(wnoise(0.04), 250, 3000, 2) * np.exp(-tt(0.04) / 0.008) * 0.9
    return at(0.75, (0, slap), (0, hit), (0.004, box))


def knock(i):
    gaps = [(0, 0.34, 0.66), (0, 0.42, 0.7)][i]
    return fades(at(1.6, *[(g, blow() * (1.0 if k < 2 else 1.15)) for k, g in enumerate(gaps)]), 0.002, 0.2)


def crinkle_noise(sec, rate=260, amp=None):
    """Stretch film crackling: dense sharp clicks, bright."""
    return clicks(sec, rate, 1800, 10000, 0.0009, amp)


def shift(i):
    sec = 1.3
    t = tt(sec)
    env = np.sin(np.pi * t / sec) ** 1.4
    drag = band(wnoise(sec), 150, 1400, 2) * env * 0.6
    cr = crinkle_noise(sec, 180 + 60 * i) * env
    creak = band(boom(1.0, 70), None, 600, 2) * 0.35
    return band(fades(at(sec, (0, drag), (0, cr * 0.8), (0.3 + 0.2 * i, creak)), 0.05, 0.2), None, 2500, 2)


def seal_tug():
    sec = 0.45
    plastic = band(chirp_squeal(0.18, 1500, 1200, jitter=0.1, rate=60), 800, 6000, 2) * np.sin(np.pi * tt(0.18) / 0.18) * 0.35
    rattle = at(0.3, *[(0.05 * k + 0.02 * rng.random(), clank(0.08, 2100 + 200 * rng.random(), 0.012) * 0.5) for k in range(4)])
    return fades(at(sec, (0, plastic), (0.05, rattle)), 0.003, 0.06)


def seal_snap():
    sec = 1.1
    crack = band(wnoise(0.012), 1200, 12000, 2) * np.exp(-tt(0.012) / 0.003) * 1.4
    snap = clank(0.25, 1700, 0.05) * 0.5
    ping = at(0.6, (0, clank(0.3, 2900, 0.06) * 0.35), (0.16, clank(0.2, 2950, 0.04) * 0.2), (0.27, clank(0.12, 3000, 0.025) * 0.1))
    return fades(at(sec, (0, crack), (0.002, snap), (0.35, ping)), 0.001, 0.1)


def doors():
    sec = 3.0
    rods = at(0.8, (0, band(thump(0.2, 120, 0.04), None, 900, 2)), (0, clank(0.3, 520, 0.06) * 0.6),
              (0.42, band(thump(0.2, 110, 0.04), None, 900, 2)), (0.42, clank(0.3, 480, 0.06) * 0.6))
    groan = band(chirp_squeal(1.5, 190, 125, jitter=0.12, rate=18), 80, 2500, 2) * np.sin(np.pi * tt(1.5) / 1.5) ** 0.7 * 0.55
    stop = at(1.2, (0, band(thump(0.25, 70, 0.05), None, 600, 2) * 1.2), (0, band(boom(1.1, 64), None, 1000, 2) * 0.7))
    return fades(at(sec, (0, rods), (0.85, groan), (2.15, stop)), 0.002, 0.25)


def tear():
    sec = 1.7
    t = tt(0.6)
    stretch = band(chirp_squeal(0.6, 900, 1400, jitter=0.15, rate=70), 500, 6000, 2) * (t / 0.6) ** 1.5 * 0.35
    rip = crinkle_noise(0.5, 1400) * np.exp(-tt(0.5) / 0.2) * 1.2
    twang_t = tt(0.4)
    twang = np.sin(2 * np.pi * np.cumsum(310 * (1 - 0.3 * twang_t / 0.4)) / RATE) * np.exp(-twang_t / 0.07) * 0.7
    crack = band(wnoise(0.01), 1000, 9000, 2) * np.exp(-tt(0.01) / 0.002) * 1.2
    rip2 = crinkle_noise(0.4, 1000) * np.exp(-tt(0.4) / 0.15)
    return fades(at(sec, (0, stretch), (0.55, rip), (0.62, crack), (0.62, twang), (1.0, rip2), (1.05, crack * 0.8),
                    (1.05, twang * 0.6)), 0.01, 0.15)


def step(i):
    sec = 0.5
    t = tt(0.36)
    drag = band(wnoise(0.36), 250, 3000, 2) * np.sin(np.pi * t / 0.36) ** 2 * 0.5
    cr = crinkle_noise(0.36, 120 + 30 * i) * np.sin(np.pi * t / 0.36) * 0.5
    set_down = band(thump(0.15, 80 + 7 * i, 0.03), None, 400, 2) * 0.9
    return fades(at(sec, (0, drag), (0, cr), (0.26, set_down)), 0.01, 0.05)


def crinkle(i):
    sec = 0.6 + 0.15 * i
    t = tt(sec)
    amp = (0.3 + 0.7 * np.abs(np.sin(np.pi * t / sec * (2 + i)))) * np.sin(np.pi * t / sec)
    return fades(crinkle_noise(sec, 500 + 150 * i, amp), 0.01, 0.06)


def windup():
    sec = 1.2
    t = tt(1.0)
    creak = band(chirp_squeal(1.0, 420, 640, jitter=0.2, rate=30), 250, 4000, 2) * (t / 1.0) * 0.3
    cr = crinkle_noise(1.0, 400) * np.sin(np.pi * t / 1.0) * 0.6
    return fades(at(sec, (0, creak), (0, cr)), 0.02, 0.1)


def strike():
    sec = 0.6
    hit = band(thump(0.4, 58, 0.08), None, 500, 2) * 1.6
    smack = band(wnoise(0.05), 200, 3000, 2) * np.exp(-tt(0.05) / 0.012) * 0.8
    cr = crinkle_noise(0.25, 900) * np.exp(-tt(0.25) / 0.08) * 0.4
    return fades(at(sec, (0, smack), (0.002, hit), (0.01, cr)), 0.001, 0.1)


def hurt(i):
    sec = 0.6
    crunch = crinkle_noise(0.25, 1600) * np.exp(-tt(0.25) / 0.07) * 0.9
    t = tt(0.35)
    under = band(voice(0.35, 95 + 12 * i, 78 + 5 * i), None, 600, 3) * np.sin(np.pi * t / 0.35) ** 0.6 * 0.9
    return fades(at(sec, (0, crunch), (0.03, under)), 0.002, 0.08)


def death():
    sec = 3.2
    t = tt(1.6)
    settle = crinkle_noise(1.6, 900, np.exp(-t / 0.6)) * 0.9
    t2 = tt(1.2)
    out = band(voice(1.2, 88, 46), None, 500, 3) * np.exp(-t2 / 0.5) * 0.7
    fold = at(1.5, (0, band(thump(0.5, 52, 0.12), None, 400, 2) * 1.4), (0, band(wnoise(0.3), 150, 2000, 2) * np.exp(-tt(0.3) / 0.08) * 0.5))
    tail = crinkle_noise(1.2, 300, np.exp(-tt(1.2) / 0.4)) * 0.4
    return fades(at(sec, (0, out), (0.1, settle), (1.1, fold), (1.4, tail)), 0.01, 0.3)


def delivered():
    sec = 2.0
    hiss = band(wnoise(0.45), 1800, 7000, 2) * np.exp(-tt(0.45) / 0.18) * 0.35
    valve = clank(0.15, 900, 0.03) * 0.3
    t = tt(0.6)
    wood = sum(np.sin(2 * np.pi * f * t + rng.random() * 6) * np.exp(-t / tau) * a for f, tau, a in ((180, 0.08, 1.0), (410, 0.05, 0.6), (760, 0.03, 0.3)))
    thud = band(thump(0.6, 48, 0.12), None, 300, 2) * 1.6
    rattle = at(0.5, *[(0.04 * k + 0.02 * rng.random(), band(wnoise(0.03), 400, 3000, 2) * np.exp(-tt(0.03) / 0.008) * 0.3) for k in range(5)])
    return fades(at(sec, (0, valve), (0.01, hiss), (0.42, thud), (0.42, band(wood, None, 2000, 2) * 0.6), (0.46, rattle)), 0.002, 0.3)


def unfold():
    sec = 0.6
    t = tt(0.45)
    rustle = band(wnoise(0.45), 1200, 9000, 2) * (0.3 + 0.7 * np.abs(np.sin(np.pi * t / 0.45 * 3))) * np.sin(np.pi * t / 0.45) * 0.5
    snaps = at(0.5, (0.12, clicks(0.02, 2000, 2000, 10000) * 2), (0.34, clicks(0.02, 2000, 2000, 10000) * 2.5))
    return fades(at(sec, (0, rustle), (0, snaps)), 0.005, 0.05)


ENDER_IDLE = [f'mob/endermen/idle{i}.ogg' for i in range(1, 6)]
ENDER_HIT = [f'mob/endermen/hit{i}.ogg' for i in range(1, 5)]
CREAK_ATTACK = [f'mob/creaking/creaking_attack{i}.ogg' for i in range(1, 5)]
CREAK_STEP = [f'mob/creaking/creaking_step{i}.ogg' for i in range(1, 6)]
# name -> (generators, reference vanilla files, reference played volume, our offset dB, our played volume in Java (capped
# at 1: a volume over 1 only carries the sound further, it is no louder))
SOUNDS = {
    'knock': ([lambda i=i: knock(i) for i in range(2)], ENDER_IDLE, 1.0, -8.0, 1.0),
    'shift': ([lambda i=i: shift(i) for i in range(2)], ENDER_IDLE, 1.0, -8.0, 1.0),
    'seal_tug': ([seal_tug], CREAK_STEP, 0.15, +4.0, 0.9),
    'seal_snap': ([seal_snap], CREAK_STEP, 0.15, +8.0, 1.0),
    'doors': ([doors], ENDER_IDLE, 1.0, -4.0, 1.0),
    'tear': ([tear], ENDER_IDLE, 1.0, -3.0, 1.0),
    'step': ([lambda i=i: step(i) for i in range(4)], CREAK_STEP, 0.15, +2.0, 1.0),
    'crinkle': ([lambda i=i: crinkle(i) for i in range(3)], ENDER_IDLE, 1.0, -10.0, 1.0),
    'windup': ([windup], CREAK_ATTACK, 1.0, -3.0, 1.0),
    'strike': ([strike], CREAK_ATTACK, 1.0, -5.0, 1.0),
    'hurt': ([lambda i=i: hurt(i) for i in range(3)], ENDER_HIT, 1.0, -7.0, 1.0),
    'death': ([death], ['mob/endermen/death.ogg'], 1.0, -12.0, 1.0),
    'delivered': ([delivered], ENDER_IDLE, 1.0, -5.0, 1.0),
}
SUBTITLES = {
    'knock': 'Knocking from inside',
    'shift': 'Something shifts inside',
    'seal_tug': 'Seal rattles',
    'seal_snap': 'Seal snaps',
    'doors': 'Container doors open',
    'tear': 'Plastic tears',
    'step': 'Shuffling',
    'crinkle': 'Plastic crackles',
    'windup': 'Plastic stretches',
    'strike': 'Shipment strikes',
    'hurt': 'Shipment hurts',
    'death': 'Shipment collapses',
    'delivered': 'Something heavy set down',
}


def build_item(obj):
    ref = np.mean([punch_db(decode(obj(r))) for r in CREAK_STEP]) + db(0.15)
    x = norm(unfold())
    gain = 10 ** ((ref + 4.0 - db(0.8) - punch_db(x)) / 20)
    write_ogg(x * min(gain, 1.0), os.path.join(ITEM_OUT, 'unfold.ogg'))
    return {'item.waybill.unfold': {'sounds': ['backrooms:item/waybill/unfold'], 'subtitle': 'subtitles.backrooms.item.waybill.unfold'}}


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
                raise SystemExit(f'{name}: needs gain {gain:.2f} > 1 ({db(gain):+.1f} dB) to reach its level')
            fname = name + (str(i + 1) if len(gens) > 1 else '')
            write_ogg(x * gain, os.path.join(OUT, fname + '.ogg'))
            files.append('backrooms:entity/shipment/' + fname)
            print(f'{fname:10s} {len(x) / RATE:4.2f} s  peak {db(np.abs(x * gain).max()):6.1f} dBFS  '
                  f'played {punch_db(x * gain) + db(our_vol):6.1f} dB  vs ref {ref:6.1f} ({offset:+.0f})')
        entries['entity.shipment.' + name] = {'sounds': files, 'subtitle': 'subtitles.backrooms.entity.shipment.' + name}
    entries.update(build_item(obj))
    return entries


if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    os.makedirs(ITEM_OUT, exist_ok=True)
    e = build()
    print(json.dumps(e, indent=2))
