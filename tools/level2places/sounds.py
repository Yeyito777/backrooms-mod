#!/usr/bin/env python3
"""Sounds of Level 2's places, made from scratch (no samples), with tools/level1sounds/gen.py's helpers: the pump
room's station pumps (a 3 s loop: motor hum, vane whine, water knocking in the casing), the storm drain (a 6 s loop of
water pouring out into the open and a draught in the culvert), the surface hatch (an 8 s loop of wind across a
shaft's mouth far up, a bird once), and the master valve turned (a long iron groan, the header filling with steam).

Usage: python3 tools/level2places/sounds.py   (volumes and ranges in sounds.json)
"""
import os, sys
import numpy as np

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'level1sounds'))
from gen import RATE, filt, t_of, noise, env, at, fade, save, periodic_noise, rng


def loop_xfade(sig, x=0.25):
    """Make a clip loop: its last x seconds faded into its start."""
    k = int(x * RATE)
    head, tail = sig[:k].copy(), sig[-k:].copy()
    w = np.linspace(0, 1, k)
    out = sig[:-k].copy()
    out[:k] = head * w + tail * (1 - w)
    return out


def pump():
    sec = 3.25
    t = t_of(sec)
    f = 50.0  # mains hum and the motor's slot whine, steady
    hum = 0.5 * np.sin(2 * np.pi * f * t) + 0.3 * np.sin(2 * np.pi * 2 * f * t) + 0.12 * np.sin(2 * np.pi * 6 * f * t)
    whine = 0.06 * np.sin(2 * np.pi * 1450 * t + 0.4 * np.sin(2 * np.pi * 0.7 * t))
    churn = filt(noise(sec), 90, 700) * (0.55 + 0.45 * np.sin(2 * np.pi * 24.5 * t) ** 2) * 0.5
    knock = np.zeros(len(t))
    for s in (0.4, 1.55, 2.6):
        knock += at(filt(noise(0.15), 60, 400) * env(t_of(0.15), 0.002, 0.04) * 0.6, s, len(t))
    save('block/station_pump/hum', loop_xfade(hum + whine + churn + knock), peak=0.6)


def outfall():
    sec = 6.25
    t = t_of(sec)
    pour = filt(noise(sec), 200, 4000) * (0.7 + 0.3 * filt(noise(sec), None, 3) * 8)
    low = filt(noise(sec), 40, 250) * 0.8
    draught = filt(noise(sec), 400, 1500) * (0.5 + 0.5 * np.sin(2 * np.pi * 0.17 * t)) * 0.25
    drips = np.zeros(len(t))
    r = np.random.default_rng(510)
    for _ in range(10):
        s = r.uniform(0, sec - 0.2)
        tt = t_of(0.06)
        drips += at(np.sin(2 * np.pi * r.uniform(900, 1600) * tt) * env(tt, 0.001, 0.015) * 0.3, s, len(t))
    save('block/outfall/rush', loop_xfade(pour * 0.6 + low + draught + drips), peak=0.7)


def wind():
    sec = 8.25
    t = t_of(sec)
    gust = 0.55 + 0.45 * np.sin(2 * np.pi * 0.12 * t) * np.sin(2 * np.pi * 0.31 * t + 1)
    air = filt(noise(sec), 150, 1200) * gust
    whistle = 0.05 * np.sin(2 * np.pi * (520 + 30 * np.sin(2 * np.pi * 0.2 * t)) * t) * gust ** 2
    sig = air + whistle
    # one bird, far off, about halfway
    tt = t_of(0.5)
    chirp = np.zeros(len(tt))
    for k, s in enumerate((0.0, 0.16, 0.3)):
        d = 0.09
        ct = t_of(d)
        c = np.sin(2 * np.pi * (3200 + 1400 * ct / d) * ct) * env(ct, 0.005, 0.03)
        chirp += at(c * (0.8 - 0.15 * k), s, len(tt))
    sig += at(chirp * 0.12, 3.7, len(t))
    sig = filt(sig, None, 5000)  # heard from far below, down the shaft
    save('block/surface_hatch/wind', loop_xfade(sig), peak=0.6)


def master():
    sec = 3.2
    t = t_of(sec)
    n = len(t)
    f = 70 + 40 * np.clip(t / 1.4, 0, 1)
    ph = 2 * np.pi * np.cumsum(f) / RATE
    groan = (np.sin(ph) + 0.6 * np.sin(2.02 * ph) + 0.3 * np.sin(3.1 * ph)) * (0.6 + 0.4 * np.abs(np.sin(2 * np.pi * 11 * t)))
    groan *= np.clip(t / 0.08, 0, 1) * (t < 1.5) * 0.5
    clank = at((filt(noise(0.4), 80, 2000) + 0.6 * np.sin(2 * np.pi * 140 * t_of(0.4))) * env(t_of(0.4), 0.001, 0.08), 1.5, n)
    rush = filt(noise(sec), 300, 6000) * np.clip((t - 1.6) / 0.6, 0, 1) * env(t, 0.0, 99) * 0.6
    rush *= np.clip((sec - t) / 0.8, 0, 1)
    save('block/master_valve/turn', fade(groan + clank + rush, 0.003, 0.3))


pump()
outfall()
wind()
master()
print('level 2 place sounds written')
