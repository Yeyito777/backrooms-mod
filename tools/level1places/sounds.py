#!/usr/bin/env python3
"""Sounds of Level 1's landmarks, made from scratch (no samples), with tools/level1sounds/gen.py's helpers: the sump
grate pried up, rattled, water gurgling under it; the break room's radio (a 10 s loop of a thin far-off tune in
static); the master panel thrown (a heavy clunk and a contactor bank closing down the line) and dead; the dispatch
bay's truck idling (a 4 s loop of a diesel at tickover).

Usage: python3 tools/level1places/sounds.py   (volumes and ranges in sounds.json)
"""
import os, sys
import numpy as np

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'level1sounds'))
from gen import RATE, filt, t_of, noise, env, at, fade, save, periodic_noise, rng


def pry():
    sec = 1.6
    t = t_of(sec)
    n = len(t)
    # steel on steel: a creak rising in pitch as the bar levers, a bolt snapping, the grate dragged and dropped
    f = 180 + 260 * np.clip(t / 0.7, 0, 1)
    ph = 2 * np.cumsum(f) * np.pi / RATE
    creak = (np.sin(ph) + 0.5 * np.sin(2.01 * ph) + 0.3 * np.sin(3.03 * ph)) * (0.6 + 0.4 * np.abs(np.sin(2 * np.pi * 23 * t)))
    creak *= np.clip(t / 0.05, 0, 1) * (t < 0.72) * 0.35
    snap = at(filt(noise(0.08), 1500, 8000) * env(t_of(0.08), 0.0005, 0.012), 0.72, n) * 1.3
    ring = at(np.sin(2 * np.pi * 1730 * t_of(0.6)) * env(t_of(0.6), 0.001, 0.12) * 0.25, 0.72, n)
    drag = at(filt(noise(0.5), 300, 3000) * env(t_of(0.5), 0.05, 0.25) * 0.5, 0.85, n)
    drop = at((filt(noise(0.3), 60, 900) + np.sin(2 * np.pi * 95 * t_of(0.3))) * env(t_of(0.3), 0.001, 0.07), 1.3, n)
    save('block/sump_grate/pry', fade(creak + snap + ring + drag + drop, 0.002, 0.08))


def rattle(i):
    sec = 0.5
    t = t_of(sec)
    n = len(t)
    sig = np.zeros(n)
    for k, s in enumerate([0.0, 0.07 + 0.02 * i, 0.15 + 0.03 * i]):
        hit = filt(noise(0.12), 400, 5000) * env(t_of(0.12), 0.0005, 0.02) * (1 - 0.25 * k)
        hit += np.sin(2 * np.pi * (620 + 90 * i) * t_of(0.12)) * env(t_of(0.12), 0.0005, 0.03) * 0.3
        sig += at(hit, s, n)
    save(f'block/sump_grate/rattle{i + 1}', fade(sig, 0.001, 0.05))


def gurgle(i):
    sec = 1.4
    t = t_of(sec)
    n = len(t)
    sig = np.zeros(n)
    r = np.random.default_rng(300 + i)
    for _ in range(9):
        s = r.uniform(0, 1.0)
        d = r.uniform(0.03, 0.09)
        tt = t_of(d)
        f0 = r.uniform(180, 420)
        bub = np.sin(2 * np.pi * (f0 + 900 * tt / d) * tt) * env(tt, 0.002, d / 3)
        sig += at(bub * r.uniform(0.4, 1.0), s, n)
    sig += filt(noise(sec), 80, 600) * env(t, 0.2, 0.6) * 0.3
    sig = filt(sig, 60, 1800)  # heard through the grate, down the shaft
    save(f'block/sump_grate/gurgle{i + 1}', fade(sig, 0.05, 0.3))


def radio():
    """10 s seamless loop: a slow tune on a reedy organ voice through a tiny speaker, AM static over it."""
    sec = 10
    n = RATE * sec
    t = np.arange(n) / RATE
    # a slow four-bar tune in D minor, 2.5 s a bar, each note a whole number of cycles off the loop's start
    notes = [(0, 62, 1.0), (1.0, 65, 0.5), (1.5, 69, 1.0), (2.5, 67, 1.25), (3.75, 65, 1.25),
             (5.0, 62, 1.0), (6.0, 64, 0.5), (6.5, 65, 1.0), (7.5, 64, 1.25), (8.75, 62, 1.25)]
    tune = np.zeros(n)
    for start, midi, dur in notes:
        f = 440 * 2 ** ((midi - 69) / 12)
        tt = t_of(dur)
        tone = sum(a * np.sin(2 * np.pi * f * k * tt) for k, a in ((1, 1), (2, 0.45), (3, 0.3), (4, 0.12)))
        tone *= np.minimum(1, tt / 0.04) * np.minimum(1, (dur - tt) / 0.15) * (1 + 0.05 * np.sin(2 * np.pi * 5.5 * tt))
        tune += at(tone, start, n)
    bass = np.zeros(n)
    for b, midi in enumerate([50, 46, 50, 45]):
        f = 440 * 2 ** ((midi - 69) / 12)
        tt = t_of(2.5)
        bass += at(np.sin(2 * np.pi * f * tt) * np.minimum(1, tt / 0.05) * np.minimum(1, (2.5 - tt) / 0.2) * 0.5, b * 2.5, n)
    music = filt(tune * 0.6 + bass, 350, 2800)  # a small speaker
    fading = 0.7 + 0.3 * np.sin(2 * np.pi * 0.1 * t) ** 2  # the station drifting
    static = periodic_noise(n, 1500, 7000) * 0.22 * (1.2 - fading)
    crackle = np.zeros(n)
    for s in rng.uniform(0, sec - 0.01, 40):
        crackle += at(rng.normal(size=60) * np.exp(-np.arange(60) / 12), s, n)
    save('block/radio/play', music * fading + static + filt(crackle, 1000, 6000) * 0.4, 0.55)


def panel_throw():
    sec = 3.2
    t = t_of(sec)
    n = len(t)
    # the handle: a heavy spring-loaded clunk
    clunk = (filt(noise(0.25), 60, 1200) + 0.8 * np.sin(2 * np.pi * 70 * t_of(0.25))) * env(t_of(0.25), 0.001, 0.05)
    # contactors closing one after another, further each time, and a hum swelling under them
    sig = at(clunk * 1.4, 0.0, n)
    for k in range(8):
        s = 0.35 + k * 0.28
        c = filt(noise(0.06), 800, 6000) * env(t_of(0.06), 0.0005, 0.01) * (0.8 - 0.07 * k)
        c += np.sin(2 * np.pi * 120 * t_of(0.06)) * env(t_of(0.06), 0.001, 0.02) * 0.4 * (0.8 - 0.07 * k)
        sig += at(filt(c, 100, 6000 - 500 * k), s, n)
    hum = sum(a * np.sin(2 * np.pi * 60 * k * t) for k, a in ((1, 1), (2, 0.5), (3, 0.3), (5, 0.1)))
    sig += hum * np.clip((t - 0.3) / 2.0, 0, 1) * np.exp(-np.maximum(0, t - 2.6) / 0.25) * 0.25
    save('block/master_panel/throw', fade(sig, 0.001, 0.2))


def panel_dead():
    sec = 0.5
    t = t_of(sec)
    sig = (filt(noise(sec), 80, 1500) + 0.6 * np.sin(2 * np.pi * 85 * t)) * env(t, 0.001, 0.04)
    sig += at(filt(noise(0.1), 300, 2500) * env(t_of(0.1), 0.001, 0.02) * 0.5, 0.09, len(t))
    save('block/master_panel/dead', fade(sig, 0.001, 0.05))


def idle():
    """4 s seamless loop: a diesel at tickover, firing pulses at 12.5 Hz (50 per loop) with a lope, rattle and exhaust."""
    sec = 4
    n = RATE * sec
    t = np.arange(n) / RATE
    fire = 12.5
    ph = (t * fire) % 1
    pulse = np.exp(-ph / 0.18) * (1 + 0.15 * np.sin(2 * np.pi * 0.5 * t))  # 2 lopes per loop
    body = periodic_noise(n, 30, 220) * 0.6 + np.sin(2 * np.pi * fire * t) * 0.6 + np.sin(2 * np.pi * 2 * fire * t) * 0.3
    sig = body * pulse
    clatter = periodic_noise(n, 1200, 4500) * np.exp(-ph / 0.05) * 0.25
    exhaust = periodic_noise(n, 80, 600) * 0.3
    save('block/truck/idle', filt(sig + clatter + exhaust, 25, 5000), 0.7)


if __name__ == '__main__':
    pry()
    for i in range(3):
        rattle(i)
        gurgle(i)
    radio()
    panel_throw()
    panel_dead()
    idle()
