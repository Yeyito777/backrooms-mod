"""Hand-placed sprites (char grids). Ramps from ramps.py; one char per pixel, '.' = empty."""
from sprite import Sprite, outline
from ramps import *

def from_grid(rows, legend):
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), [len(r) for r in rows]
    s = Sprite({}); s.grid(rows, legend); return s

D = {'o': DARK[0], 'k': DARK[1], '1': DARK[2], '2': DARK[3], '3': DARK[4], '4': DARK[5], '5': DARK[6]}
I = {'Q': IRON[0], 'q': IRON[1], 'm': IRON[2], 'r': IRON[3], 'R': IRON[4], 'U': IRON[5], 'W': IRON[6]}

def flashlight():
    L = dict(D, **I, y='#c9b45a', l='#efe08a', L='#fff6c4')
    return from_grid([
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
        "................"], L)

def battery():
    L = dict(D, **I, a=COPPER[0], b=COPPER[1], c=COPPER[2], d=COPPER[3], e=COPPER[4], f=COPPER[5])
    return from_grid([
        "................",
        ".......qQ.......",
        "......aURa......",
        ".....adfcba.....",
        ".....adecba.....",
        ".....adecba.....",
        ".....adecba.....",
        ".....k4532o.....",
        ".....k4532o.....",
        ".....k4532o.....",
        ".....k4532o.....",
        ".....k4532o.....",
        ".....k4532o.....",
        ".....k3322o.....",
        "......oooo......",
        "................"], L)

# coloured plastic: 4 fill shades spaced like iron_ingot's, outline ~0.6x the fill
RED = {'A': '#5e1512', 'B': '#8c1f1a', 'C': '#b02a22', 'E': '#d1402f', 'F': '#ec6a52', 'G': '#f7a08a'}

def lighter():
    L = dict(D, **I, **RED)
    return from_grid([
        "................",
        "................",
        "....kkk.........",
        "...k535oqQQQQ...",
        "...k535oqURrQ...",
        "...k424oqRQmQ...",
        "....ooBBqrmmQ...",
        "....AFECCCCBA...",
        "....AFECCCCBA...",
        "....AFECCCCBA...",
        "....AGECCCCBA...",
        "....AFECCCCBA...",
        "....AFECCCCBA...",
        "....AEECCCBBA...",
        ".....AAAAAAA....",
        "................"], L)

def walkie_talkie():
    L = dict(D, **I, g='#5c6b4a', G='#7d8f63', h='#a3b583', x='#d6362a')
    return from_grid([
        ".....ko.........",
        ".....4o.........",
        ".....3o...ko....",
        ".....3o..k4o....",
        "....k32kkk3ko...",
        "....k5444443o...",
        "....k4hGGGg2o...",
        "...kk4GgggQ2o...",
        "...k34333332o...",
        "...ok4o1o1o2o...",
        "....k4333332o...",
        "....k4o1o1o2o...",
        "....k4333332o...",
        "....k3222222o...",
        ".....oooooooo...",
        "................"], L)

def keycard():
    W = {'o': '#6e7176', 'k': '#8f9298', '2': '#b4b7bc', '3': '#cfd2d6', '4': '#e4e6e9', '5': '#f6f7f8',
         'b': '#1e3a6b', 'B': '#2c5596', 'c': '#3e72bf', 'C': '#5b8fd8',
         'g': GOLD[1], 'G': GOLD[3], 'H': GOLD[4]}
    return from_grid([
        "................",
        "................",
        "................",
        "..kkkkkkkkkkkk..",
        ".k555555555555o.",
        ".kCCCCCCCCCCCcb.",
        ".kccccccccccBBb.",
        ".k444444444443o.",
        ".k4HGG44444443o.",
        ".k4Ggg44222443o.",
        ".k444444444433o.",
        ".k333333333333o.",
        "..oooooooooooo..",
        "................",
        "................",
        "................"], W)

# purple glass glow for the compass face
PUR = {'p': '#2a1d40', 'P': '#3b2959', 'v': '#563b86', 'V': '#7656b0', 'l': '#a88ade'}
GLD = {'O': '#5a1f02', 'Q': GOLD[0], 's': GOLD[1], 'r': GOLD[2], 'R': GOLD[3], 'U': GOLD[4], 'W': GOLD[5], 'X': GOLD[6]}

def noclip_compass():
    L = dict(PUR, **GLD, x='#ff1414', y='#b80f0f', w='#e8e0f0', z='#b8a8d0')
    return from_grid([
        "................",
        "................",
        ".....QQQQQQ.....",
        "...QQRRrsrsQQ...",
        "..OsrQlPpPQssO..",
        ".OsQlPpPxpPpQsO.",
        ".OQPpPpvxvpPpQO.",
        ".OQpPpvVzVvpPQO.",
        ".ORQpPpwvpPpQrO.",
        ".OrWWpwpPpprrsO.",
        ".OrUUWWRUUrsssO.",
        "..ORUUUrRRsssO..",
        "...OORUrRRsOO...",
        ".....OOOOOO.....",
        "................",
        "................"], L)

def stopped_clock():
    import math
    F = ['#8a8270', '#c9c2a8', '#e6dfc4', '#f6f1dc', '#fffbea']
    s = Sprite({'G': GOLD, 'F': F})
    cx, cy = 7, 10
    for y in range(16):
        for x in range(16):
            dx, dy = x - cx, y - cy
            r = math.hypot(dx, dy)
            if r > 5.6: continue
            lit = dx + dy                       # < 0 towards the light (top left)
            if r <= 3.7:
                s.set(x, y, 'F', 3 if lit < 3 else 2)
            elif r <= 4.7:                      # bezel: lit bottom-right inside the rim
                s.set(x, y, 'G', 2 if lit < 0 else 3)
            else:                               # case rim
                s.set(x, y, 'G', 5 if lit < -3 else (4 if lit < 2 else 2))
    # crown and bow
    for (x, y), l in {(6, 4): 3, (7, 4): 5, (8, 4): 3, (7, 3): 4, (6, 3): 2, (8, 3): 2,
                      (5, 1): 4, (6, 0): 4, (7, 0): 4, (8, 0): 3, (9, 1): 2, (5, 2): 3, (9, 2): 2}.items():
        s.set(x, y, 'G', l)
    outline(s, keep=('F',))
    s.set(6, 0, 'G', 1); s.set(7, 0, 'G', 1); s.set(8, 0, 'G', 1)
    # hands at 3:33: hour to the 3, minute just past the 6
    hand = '#3a2a18'
    for p in [(7, 10), (8, 10), (9, 10), (7, 11), (7, 12), (6, 13)]: s.set(*p, hand)
    s.set(7, 10, '#1e150c')
    # crack across the glass, top left quarter
    for p in [(9, 7), (8, 8), (7, 8), (6, 9), (5, 9)]: s.set(*p, '#6f6a5c')
    s.set(8, 7, '#ffffff')
    return s
