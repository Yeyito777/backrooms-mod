#!/usr/bin/env python3
"""The fallback skin (64x64, the player skin layout) for when no player's skin is at hand: cube's design renders.
In the game the Lookalike wears the skin of the player it copies; this is a plain grey stand-in, overlay empty."""
import os
import random
from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), "../../../src/main/resources/assets/backrooms/textures/entity/lookalike/lookalike.png")
random.seed(7)
img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
px = img.load()


def box(u, v, w, h, d, col):
    """Fills a box's six faces at (u, v) in the skin layout (d deep, w wide, h tall)."""
    for x in range(u, u + 2 * (d + w)):
        for y in range(v + d, v + d + h):
            px[x, y] = col()
    for x in range(u + d, u + d + 2 * w):
        for y in range(v, v + d):
            px[x, y] = col()


def shade(base, spread=6):
    def f():
        k = random.randint(-spread, spread)
        return tuple(max(0, min(255, c + k)) for c in base) + (255,)
    return f


skin, shirt, trousers, shoe = (176, 168, 156), (118, 116, 112), (74, 74, 78), (46, 44, 44)
box(0, 0, 8, 8, 8, shade(skin))
box(16, 16, 8, 12, 4, shade(shirt))
box(40, 16, 4, 12, 4, shade(shirt))
box(32, 48, 4, 12, 4, shade(shirt))
box(0, 16, 4, 12, 4, shade(trousers))
box(16, 48, 4, 12, 4, shade(trousers))
# hands and shoes: the bottom rows of the arm and leg sides
for (u, v) in ((40, 16), (32, 48)):
    for x in range(u, u + 16):
        for y in range(v + 4 + 9, v + 16):
            px[x, y] = shade(skin)()
for (u, v) in ((0, 16), (16, 48)):
    for x in range(u, u + 16):
        for y in range(v + 4 + 10, v + 16):
            px[x, y] = shade(shoe, 3)()
# face (front of the head: u 8..15, v 8..15): short dark hair, two dark eyes, nothing else
for x in range(8, 16):
    for y in range(8, 10):
        px[x, y] = shade((60, 52, 46), 4)()
for x in range(0, 32):
    for y in range(8, 9):
        px[x, y] = shade((60, 52, 46), 4)()
for x in range(8, 24):
    for y in range(0, 8):
        if (x < 16):
            px[x, y] = shade((60, 52, 46), 4)()
for (x, y) in ((9, 12), (10, 12), (13, 12), (14, 12)):
    px[x, y] = (34, 30, 30, 255)
os.makedirs(os.path.dirname(OUT), exist_ok=True)
img.save(OUT)
print(os.path.abspath(OUT))
