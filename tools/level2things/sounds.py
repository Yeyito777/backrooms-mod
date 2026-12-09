#!/usr/bin/env python3
"""Level 2 things' sounds, from scratch (no samples): pipe wrench, plumber's tape, pressure gauge, rag, valve handle,
master valve key, sump pump, shower. python3 tools/level2things/sounds.py (needs numpy, scipy, ffmpeg).
Volumes and subtitles: lang.py."""
import importlib.util
import os

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location('l1s', os.path.join(HERE, '..', 'level1sounds', 'gen.py'))
S = importlib.util.module_from_spec(spec)
spec.loader.exec_module(S)
filt, t_of, noise, env, at, fade, save, clunk, RATE = S.filt, S.t_of, S.noise, S.env, S.at, S.fade, S.save, S.clunk, S.RATE
rng = np.random.default_rng(2208)


def tone(t, f, harm=((1, 1.0),)):
    return sum(a * np.sin(2 * np.pi * f * k * t) for k, a in harm)


def click(t, t0, f=2500, tau=0.004, amp=1.0):
    tt = np.maximum(0, t - t0)
    return amp * (t >= t0) * filt(noise(len(t) / RATE), f * 0.6, min(f * 2.5, 18000)) * np.exp(-tt / tau)


def wrench():
    # a ratchet: quick metal clicks while the jaw bites, a creak of a bolt giving
    for i in range(2):
        sec = 0.7
        t = t_of(sec)
        sig = np.zeros_like(t)
        for k in range(6 + i * 2):
            sig += click(t, 0.04 + k * (0.055 + 0.01 * i), 3000 + rng.random() * 800, 0.006, 0.8)
        creak = filt(noise(sec), 250, 900) * np.clip((t - 0.35) / 0.05, 0, 1) * np.exp(-np.maximum(0, t - 0.4) / 0.12) * 0.6
        ring = tone(t, 1850 + i * 140, ((1, 1), (2.7, 0.3))) * env(t, 0.001, 0.18) * 0.25
        save(f'item/pipe_wrench/turn_{i + 1}', fade(sig + creak + ring, 0.002, 0.08))


def tape():
    sec = 0.9
    t = t_of(sec)
    # tape peeled off a roll and wound: a sticky crackle in three pulls
    pulls = sum(np.exp(-((t - c) / 0.08) ** 2) for c in (0.15, 0.42, 0.68))
    crackle = filt(noise(sec), 1500, 9000) * (rng.random(len(t)) < 0.08) * 2.0
    hiss = filt(noise(sec), 2500, 8000) * 0.4
    save('item/plumbers_tape/wrap', fade((crackle + hiss) * pulls, 0.01, 0.08))
    sec = 1.0
    t = t_of(sec)
    pop = filt(noise(sec), 200, 4000) * env(t, 0.0005, 0.02)
    burst = filt(noise(sec), 700, 7000) * np.clip((t - 0.01) / 0.02, 0, 1) * np.exp(-np.maximum(0, t - 0.03) / 0.35) * 0.7
    save('item/plumbers_tape/pop', fade(pop * 1.2 + burst, 0.001, 0.2))


def gauge():
    sec = 0.09
    t = t_of(sec)
    save('item/pressure_gauge/tick', fade(tone(t, 3300, ((1, 1), (2.4, 0.4))) * env(t, 0.0005, 0.012) + click(t, 0, 5000, 0.003, 0.5), 0.001, 0.01), 0.5)


def rag():
    sec = 0.8
    t = t_of(sec)
    # wrung: cloth twisting, water running out and spattering
    twist = filt(noise(sec), 300, 2500) * np.sin(np.pi * np.clip(t / 0.5, 0, 1)) * 0.6
    drip = filt(noise(sec), 1500, 7000) * (rng.random(len(t)) < 0.01) * 3 * np.clip((t - 0.15) / 0.1, 0, 1)
    run = filt(noise(sec), 800, 4000) * np.clip((t - 0.2) / 0.1, 0, 1) * np.exp(-np.maximum(0, t - 0.3) / 0.25) * 0.5
    save('item/rag/wring', fade(twist + drip + run, 0.02, 0.1))
    sec = 0.6
    t = t_of(sec)
    soak = filt(noise(sec), 400, 3000) * env(t, 0.02, 0.2) + filt(noise(sec), 2000, 8000) * (rng.random(len(t)) < 0.006) * 2
    save('item/rag/soak', fade(soak, 0.01, 0.1))


def handle():
    sec = 0.5
    t = t_of(sec)
    clank = clunk(sec, 180, 0.06, 0.7) + tone(t, 1200, ((1, 1), (2.76, 0.5), (5.4, 0.2))) * env(t, 0.001, 0.09) * 0.5
    save('item/portable_valve_handle/fit', fade(clank, 0.001, 0.05))


def crank():
    # a long crank: a heavy ratchet, slow, under a groan of the plate starting to lift
    sec = 2.2
    t = t_of(sec)
    sig = np.zeros_like(t)
    for k in range(9):
        sig += click(t, 0.05 + k * 0.22, 1400, 0.02, 1.0)
    groan = filt(noise(sec), 60, 300) * (0.5 + 0.5 * np.sin(2 * np.pi * 0.9 * t)) * np.clip(t / 0.5, 0, 1) * 0.8
    save('item/master_valve_key/crank', fade(sig + groan, 0.01, 0.3))


def pump():
    for i in range(2):
        sec = 0.7
        t = t_of(sec)
        rope = filt(noise(sec), 500, 4000) * np.sin(np.pi * np.clip(t / 0.35, 0, 1)) ** 2 * 0.6
        cough = filt(noise(sec), 80, 600) * env(t - 0.3, 0.005, 0.06) * (t > 0.3) * (1.0 + i * 0.4)
        save(f'block/sump_pump/pull_{i + 1}', fade(rope + cough, 0.005, 0.1))
    sec = 1.2
    t = t_of(sec)
    eng = filt(np.sign(np.sin(2 * np.pi * 26 * t)) + filt(noise(sec), 60, 400) * 0.8, 40, 900) * np.clip(t / 0.4, 0, 1)
    save('block/sump_pump/start', fade(eng + filt(noise(sec), 80, 500) * env(t, 0.005, 0.1) * 2, 0.005, 0.2))
    for i in range(2):
        sec = 1.0
        t = t_of(sec)
        f = 24 + i * 2
        thump = filt(np.sign(np.sin(2 * np.pi * f * t)) * 0.7 + filt(noise(sec), 50, 350) * 0.6, 35, 800)
        slurp = filt(noise(sec), 300, 1800) * (0.5 + 0.5 * np.sin(2 * np.pi * 1.0 * t + i)) * 0.35
        save(f'block/sump_pump/run_{i + 1}', fade(thump + slurp, 0.05, 0.05))
    sec = 1.0
    t = t_of(sec)
    f = 26 * np.exp(-t / 0.35)
    ph = 2 * np.pi * np.cumsum(f) / RATE
    save('block/sump_pump/stop', fade(filt(np.sign(np.sin(ph)), 35, 700) * np.exp(-t / 0.4), 0.002, 0.2))


def shower():
    sec = 0.6
    t = t_of(sec)
    chain = sum(click(t, 0.03 + k * 0.04, 4200, 0.01, 0.7) for k in range(5))
    pipe = tone(t, 520, ((1, 1), (2.2, 0.4))) * env(t - 0.25, 0.01, 0.2) * (t > 0.25) * 0.3
    save('block/shower/chain', fade(chain + pipe, 0.002, 0.08))
    for i in range(2):
        sec = 2.2
        t = t_of(sec)
        spray = filt(noise(sec), 900, 9000) * 0.6 + filt(noise(sec), 200, 900) * 0.3
        spatter = filt(noise(sec), 2000, 9000) * (rng.random(len(t)) < 0.01) * 2
        save(f'block/shower/run_{i + 1}', fade(spray + spatter, 0.2, 0.3))


def breathe():
    # a respirator: a long rubbery inhale through the filter (a hiss with a valve flutter), a pause, a damp exhale
    for i in range(3):
        sec = 2.6
        t = t_of(sec)
        n = len(t)
        lin = 0.95 + 0.1 * i
        inhale = filt(noise(sec), 500, 3200) * np.sin(np.pi * np.clip(t / lin, 0, 1)) ** 1.5 * (t < lin)
        flutter = (0.75 + 0.25 * np.sign(np.sin(2 * np.pi * (31 + 3 * i) * t))) * (t > 0.08) * (t < lin)
        ex0 = lin + 0.25
        exl = 1.0
        ex = np.clip((t - ex0) / exl, 0, 1)
        exhale = filt(noise(sec), 180, 1400) * np.sin(np.pi * ex) ** 1.2 * (t > ex0) * 0.9
        valve = filt(noise(sec), 1500, 5000) * env(t - ex0, 0.003, 0.03) * (t > ex0) * 0.5
        save(f'item/steam_mask/breathe_{i + 1}', fade(inhale * flutter * 0.8 + exhale + valve, 0.05, 0.2))


def suit():
    # the heat suit's step: heavy coated canvas rubbing at the knees, a crinkle of foil lining in it
    for i in range(4):
        sec = 0.42 + 0.04 * i
        t = t_of(sec)
        swell = np.sin(np.pi * np.clip(t / (sec * 0.85), 0, 1)) ** 2
        rub = filt(noise(sec), 180 + 30 * i, 1400 + 200 * i) * swell
        crinkle = filt(noise(sec), 2500, 7000) * (rng.random(len(t)) < 0.004) * 2.2 * swell
        save(f'item/heat_suit/rustle_{i + 1}', fade(rub * 0.9 + crinkle, 0.01, 0.06))


wrench(); suit(); breathe(); tape(); gauge(); rag(); handle(); crank(); pump(); shower()
