"""Level 0's fluorescent hum: a seamless 8 s mono loop (mains hum at 120 Hz + harmonics, ballast buzz, faint whine).

Every component repeats a whole number of times in the loop, so it plays without a seam.
Usage: python3 tools/level0hum/hum.py OUT.wav   (then ffmpeg -i OUT.wav -c:a libvorbis -q:a 4 OUT.ogg)
"""
import sys
import numpy as np

RATE, SECONDS = 44100, 8
n = RATE * SECONDS
t = np.arange(n) / RATE
rng = np.random.default_rng(7)

# Mains hum: 120 Hz (lamp flicker frequency) with a soft harmonic stack, slight 60 Hz under it.
sig = np.zeros(n)
for k, amp in [(1, 1.0), (2, 0.55), (3, 0.42), (4, 0.2), (5, 0.16), (6, 0.08), (7, 0.07), (9, 0.04), (11, 0.025)]:
    sig += amp * np.sin(2 * np.pi * 120 * k * t + rng.uniform(0, 2 * np.pi))
sig += 0.25 * np.sin(2 * np.pi * 60 * t)

# Ballast buzz: band-limited noise (1.5-5 kHz), made periodic in the frequency domain, gated at 120 Hz.
spec = np.zeros(n // 2 + 1, complex)
f = np.fft.rfftfreq(n, 1 / RATE)
band = (f > 1500) & (f < 5000)
spec[band] = rng.normal(size=band.sum()) + 1j * rng.normal(size=band.sum())
buzz = np.fft.irfft(spec, n)
buzz /= np.abs(buzz).max()
gate = np.clip(np.sin(2 * np.pi * 120 * t), 0, None) ** 6
sig += 0.32 * buzz * gate

# Faint high whine and a slow wobble (0.25 Hz and 0.625 Hz, both whole cycles in 8 s).
sig += 0.012 * np.sin(2 * np.pi * 7800 * t)
sig *= 1 + 0.08 * np.sin(2 * np.pi * 0.25 * t) + 0.04 * np.sin(2 * np.pi * 0.625 * t + 1.3)

sig = sig / np.abs(sig).max() * 0.6
pcm = (sig * 32767).astype('<i2')

import wave
with wave.open(sys.argv[1], 'wb') as w:
    w.setnchannels(1)
    w.setsampwidth(2)
    w.setframerate(RATE)
    w.writeframes(pcm.tobytes())
