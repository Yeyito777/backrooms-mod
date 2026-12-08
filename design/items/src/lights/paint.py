"""Lights lane sprites: the flashlight off/on, the glowstick before/after cracking, the lighter shut/lit.
Built on batch-C's hand-placed grids (same palette and outline rules).
Usage: python3 design/items/src/lights/paint.py   (writes into src/main/resources/assets/backrooms/textures/item)"""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, '..', 'batch-C'))
import sprite
sprite.OUT = os.path.join(HERE, '..', '..', '..', '..', 'src/main/resources/assets/backrooms/textures/item')
import hand, tubes
from hand import from_grid, D, I, RED
from sprite import Sprite, outline

FLASH = [
    "................",
    "..........qQQ...",
    ".........qURRQ..",
    "........qRLWlrQ.",
    ".......kRLlllrQ.",
    "......k4RlyyrQo.",
    "......k43rrrQo..",
    ".....k5432QQo...",
    "...QR5432o......",
    "...k5432o.......",
    "..k5432o........",
    ".qU432o.........",
    ".qRr2o..........",
    ".Qrqo...........",
    "..QQ............",
    "................"]

def flashlight_off():
    # the lens as cold glass: no glow behind it
    return from_grid(FLASH, {**D, **I, 'y': '#59626a', 'l': '#7d8890', 'L': '#a9b3ba', 'W': '#c8d0d4'})

def flashlight_on():
    s = from_grid(FLASH, {**D, **I, 'y': '#e9c94c', 'l': '#fff09a', 'L': '#fffbe0', 'W': '#ffffff'})
    return s

def glowstick(lit):
    if lit:
        G = ['#1f5a12', '#2e8a1c', '#4fbf2a', '#7ee83a', '#b4ff63', '#e4ffb8']
    else:   # uncracked: the dye still dull inside the plastic
        G = ['#1e3a17', '#2c4f22', '#3f6a30', '#55843f', '#6f9b55', '#94b87a']
    C = ['#1c2619', '#2c3a27', '#3e4f37', '#55684b', '#6f8463', '#8ea283']
    s = Sprite({'G': G, 'C': C})
    def m(t, d, rr):
        if t <= -9 or t >= 9: return tubes.cyl('C', d, rr, 4, 3, 2, 2)
        return tubes.cyl('G', d, rr, 5, 4, 3, 2)
    tubes.tube(s, 15, -11, 11, lambda t: 2, m)
    outline(s)
    return s

def lighter_lit():
    s = hand.lighter()
    flame = {(10, 0): '#ffe9a0', (9, 1): '#ff9a3c', (10, 1): '#fff6d0', (11, 1): '#ff9a3c',
             (9, 2): '#f06a1f', (10, 2): '#ffd36b', (11, 2): '#f06a1f'}
    for (x, y), c in flame.items(): s.set(x, y, c)
    return s

flashlight_off().save('flashlight')
flashlight_on().save('flashlight_on')
glowstick(False).save('glowstick')
glowstick(True).save('glowstick_lit')
lighter_lit().save('lighter_lit')
print('painted')

def glowstick_rod():
    """The texture of the lit glowstick's in-world rod model (glowstick_lit_glow): a 2 px column, caps top and bottom."""
    from PIL import Image
    G = ['#2e8a1c', '#4fbf2a', '#7ee83a', '#b4ff63', '#e4ffb8']
    C = ['#3e4f37', '#55684b', '#6f8463']
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y in range(16):
        cap = y <= 1 or y >= 14
        left = sprite.hx(C[2] if cap else G[3])
        right = sprite.hx(C[0] if cap else G[2])
        im.putpixel((7, y), left)
        im.putpixel((8, y), right)
    im.save(os.path.join(sprite.OUT, 'glowstick_rod.png'))

glowstick_rod()
