#!/usr/bin/env python3
"""Level 1 things' sounds, made from scratch (no samples): the road flare, multimeter, bolt cutters, jumper cables and a
faulty breaker's shock and crackle, the tool cage, vending machine, conveyor, portable generator, forklift horn and the
floor drain. python3 tools/level1things/sounds.py  (needs numpy, scipy, ffmpeg). Volumes and subtitles: lang.py."""
import importlib.util
import os

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location('l1s', os.path.join(HERE, '..', 'level1sounds', 'gen.py'))
S = importlib.util.module_from_spec(spec)
spec.loader.exec_module(S)
filt, t_of, noise, env, at, fade, save, clunk, RATE = S.filt, S.t_of, S.noise, S.env, S.at, S.fade, S.save, S.clunk, S.RATE
rng = np.random.default_rng(2207)


def tone(t, f, harm=((1, 1.0),)):
    return sum(a * np.sin(2 * np.pi * f * k * t) for k, a in harm)


def flare():
    # strike: a scrape across the cap, then the composition catching with a rushing whoosh
    sec = 1.2
    t = t_of(sec)
    scrape = filt(noise(sec), 1500, 7000) * np.clip(t / 0.02, 0, 1) * np.exp(-t / 0.08)
    catch = filt(noise(sec), 300, 4000) * np.clip((t - 0.12) / 0.15, 0, 1) * np.exp(-np.maximum(0, t - 0.3) / 0.5)
    crackle = filt(noise(sec), 2000, 8000) * (rng.random(len(t)) < 0.002) * 3
    save('item/road_flare/strike', fade(scrape * 0.8 + catch * 0.6 + crackle * np.clip((t - 0.1) * 5, 0, 1), 0.002, 0.2))
    # hiss: a steady sputtering burn, two takes
    for i in range(2):
        sec = 1.6
        t = t_of(sec)
        base = filt(noise(sec), 600, 6000) * (0.7 + 0.3 * np.sin(2 * np.pi * (5 + i * 2) * t))
        pops = filt(noise(sec) * (rng.random(len(t)) < 0.0015) * 6, 1000, 8000)
        save(f'item/road_flare/hiss_{i + 1}', fade(base * 0.5 + pops, 0.15, 0.3), 0.5)
    sec = 0.5
    t = t_of(sec)
    save('item/road_flare/throw', fade(filt(noise(sec), 300, 3000) * np.sin(np.pi * t / sec) ** 2, 0.01, 0.05), 0.5)


def meter():
    sec = 0.12
    t = t_of(sec)
    save('item/multimeter/beep', fade(tone(t, 2400, ((1, 1), (3, 0.15))), 0.003, 0.01), 0.5)
    sec = 0.5
    t = t_of(sec)
    buzz = np.sign(np.sin(2 * np.pi * 180 * t)) * 0.5 + filt(noise(sec), 2000, 6000) * 0.3
    save('item/multimeter/buzz', fade(filt(buzz, 100, 3000), 0.005, 0.05), 0.5)


def cutters():
    sec = 0.6
    t = t_of(sec)
    n = len(t)
    squeeze = filt(noise(sec), 200, 1500) * np.clip(t / 0.15, 0, 1) * (t < 0.18) * 0.3
    snap = filt(noise(sec), 1500, 9000) * env(t, 0.0003, 0.01)
    ring = tone(t, 3100, ((1, 1), (1.47, 0.5))) * env(t, 0.001, 0.12) * 0.4
    save('item/bolt_cutters/snap', fade(squeeze + at(snap + ring, 0.18, n), 0.002, 0.08))


def breaker_things():
    # clamp: a spring jaw biting copper, a spark
    sec = 0.35
    t = t_of(sec)
    n = len(t)
    jaw = filt(noise(sec), 1200, 6000) * env(t, 0.0003, 0.015) + tone(t, 1300) * env(t, 0.001, 0.05) * 0.4
    spark = filt(noise(sec), 3000, 10000) * env(t, 0.0003, 0.03) * 0.8
    save('block/breaker_box/clamp', fade(jaw + at(spark, 0.03, n), 0.001, 0.05))
    # shock: a sharp crack and a 60 Hz buzz through the arm
    sec = 0.7
    t = t_of(sec)
    crack = filt(noise(sec), 800, 10000) * env(t, 0.0002, 0.02) * 1.2
    buzz = (np.sign(np.sin(2 * np.pi * 120 * t)) * 0.4 + filt(noise(sec), 1500, 5000) * 0.4) * env(t, 0.005, 0.18)
    save('block/breaker_box/shock', fade(crack + buzz, 0.001, 0.1))
    for i in range(3):
        sec = 0.4
        t = t_of(sec)
        sig = np.zeros(len(t))
        for _ in range(3 + i * 2):
            s = rng.random() * 0.3
            sig += at(filt(noise(0.03), 2000, 9000) * env(t_of(0.03), 0.0002, 0.006), s, len(t)) * (0.5 + rng.random())
        save(f'block/breaker_box/crackle_{i + 1}', fade(sig, 0.001, 0.03), 0.5)


def cage():
    sec = 0.7
    t = t_of(sec)
    n = len(t)
    sig = np.zeros(n)
    for k in range(4):
        s = 0.04 + k * 0.13 + rng.random() * 0.03
        hit = filt(noise(0.2), 900, 5000) * env(t_of(0.2), 0.0005, 0.02) + tone(t_of(0.2), 1900 + rng.random() * 400) * env(t_of(0.2), 0.001, 0.06) * 0.3
        sig += at(hit * (1 - k * 0.15), s, n)
    save('block/tool_cage/rattle', fade(sig, 0.001, 0.05))


def vending():
    sec = 1.1
    t = t_of(sec)
    n = len(t)
    motor = filt(noise(sec), 150, 900) * (t < 0.5) * 0.4 + tone(t, 95, ((1, 1), (2, 0.5))) * (t < 0.5) * 0.15
    drop = clunk(0.5, 85, 0.1, 0.5)
    rattle = filt(noise(0.3), 600, 3000) * env(t_of(0.3), 0.001, 0.05) * 0.3
    save('block/vending_machine/dispense', fade(motor + at(drop, 0.55, n) + at(rattle, 0.65, n), 0.01, 0.1))
    save('block/vending_machine/thump', fade(clunk(0.4, 60, 0.08, 0.2), 0.001, 0.05))
    sec = 0.8
    t = t_of(sec)
    save('block/vending_machine/empty', fade(filt(noise(sec), 150, 900) * 0.5 + tone(t, 110, ((1, 1), (2, 0.4))) * 0.2, 0.05, 0.2))
    sec = 2.0
    t = t_of(sec)
    hum = tone(t, 120, ((1, 0.6), (2, 0.3), (3, 0.15))) + filt(noise(sec), 300, 1200) * 0.15
    save('block/vending_machine/hum', fade(hum * (0.8 + 0.2 * np.sin(2 * np.pi * 0.7 * t)), 0.3, 0.5), 0.4)


def conveyor():
    for i in range(2):
        sec = 1.5
        t = t_of(sec)
        n = len(t)
        sig = filt(noise(sec), 100, 700) * 0.3
        k = 0.0
        while k < sec:
            sig += at(filt(noise(0.05), 500, 3000) * env(t_of(0.05), 0.0005, 0.01), k, n) * 0.5
            k += 0.11 + rng.random() * 0.02 + i * 0.02
        save(f'block/conveyor/run_{i + 1}', fade(sig, 0.2, 0.3), 0.5)


def engine(sec, rpm_hz, rough=0.3):
    t = t_of(sec)
    ph = 2 * np.pi * np.cumsum(rpm_hz if np.ndim(rpm_hz) else np.full(len(t), rpm_hz)) / RATE
    pulses = np.maximum(0, np.sin(ph)) ** 6
    body = filt(pulses + filt(noise(sec), 80, 600) * rough * pulses, 40, 1500)
    return body + filt(noise(sec), 1500, 4000) * 0.05


def generator():
    for i in range(2):
        sec = 0.8
        t = t_of(sec)
        pull = filt(noise(sec), 300, 2500) * np.sin(np.pi * np.clip(t / 0.4, 0, 1)) * 0.6
        cough = engine(sec, 9 + i * 2) * np.clip((t - 0.35) / 0.05, 0, 1) * np.exp(-np.maximum(0, t - 0.4) / 0.12)
        save(f'block/portable_generator/pull_{i + 1}', fade(pull + cough * 0.8, 0.005, 0.1))
    sec = 2.0
    t = t_of(sec)
    rpm = 8 + 22 * np.clip(t / 0.8, 0, 1)
    pull = filt(noise(sec), 300, 2500) * np.sin(np.pi * np.clip(t / 0.4, 0, 1)) * 0.5 * (t < 0.4)
    save('block/portable_generator/start', fade(pull + engine(sec, rpm) * np.clip((t - 0.3) / 0.1, 0, 1), 0.005, 0.2))
    for i in range(2):
        sec = 2.0
        save(f'block/portable_generator/run_{i + 1}', fade(engine(sec, 30 + i * 1.5, 0.35), 0.05, 0.05), 0.7)
    sec = 1.5
    t = t_of(sec)
    rpm = 30 * np.exp(-t / 0.4) + 2
    save('block/portable_generator/stop', fade(engine(sec, rpm) * np.exp(-t / 0.6), 0.005, 0.2))


def horn():
    sec = 0.9
    t = t_of(sec)
    sig = tone(t, 415, ((1, 1), (2, 0.6), (3, 0.4), (4, 0.25))) + tone(t, 523, ((1, 0.7), (2, 0.3)))
    sig = np.tanh(sig * 1.5) * np.clip(t / 0.02, 0, 1) * np.where(t > 0.7, np.exp(-(t - 0.7) / 0.05), 1)
    save('block/forklift/horn', fade(filt(sig, 200, 4000), 0.005, 0.05))


def drain():
    for i in range(3):
        sec = 1.0
        t = t_of(sec)
        n = len(t)
        f0 = 900 + i * 250
        drop = np.sin(2 * np.pi * np.cumsum(f0 * (1 + 0.8 * np.exp(-t / 0.02))) / RATE) * env(t, 0.001, 0.05)
        echo = at(drop * 0.35, 0.09, n) + at(drop * 0.15, 0.19, n)
        save(f'block/floor_drain/drip_{i + 1}', fade(filt(drop + echo, 300, 5000), 0.001, 0.2), 0.5)


if __name__ == '__main__':
    flare()
    meter()
    cutters()
    breaker_things()
    cage()
    vending()
    conveyor()
    generator()
    horn()
    drain()
