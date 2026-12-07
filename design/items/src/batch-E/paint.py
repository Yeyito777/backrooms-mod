#!/usr/bin/env python3
"""Batch E (health system additions): tweezers, blood bag. Same grid painter and vanilla ramps as batch B.
Regenerate: python3 design/items/src/batch-E/paint.py  (writes into the mod's textures)."""
import os, sys
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'batch-B'))
import paint as B
from PIL import Image

REPO = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../..'))
OUT = os.path.join(REPO, 'src/main/resources/assets/backrooms/textures/item')
B.ITEMS.clear()

# --- tweezers: two steel arms joined at the back (bottom left), tips meeting at the top right
def _arms():
    """Pixels of the two arms by (p, t) (p across the diagonal, t along it): each arm a 2-px band, spread in the
    middle, joined at the back (bottom left), tips together (top right)."""
    cells = {}
    for t in range(-12, 12):
        a = 0 if (t <= -10 or t >= 9) else 1 if (t <= -8 or t >= 6) else 2
        if a == 2: a = 2
        if a == 0:
            for p in (-1, 0): cells[(p, t)] = 'h' if p < 0 else 'g'
        else:
            for p in (-a - 1, -a): cells[(p, t)] = 'W' if (p == -a - 1 and t > 0) else 'h'
            for p in (a - 1, a): cells[(p, t)] = 'g' if p == a - 1 else 'i'
    for t in (-4, -2, 0): cells[(-2, t)] = 'j'; cells[(1, t)] = 'j'     # grip ridges
    return cells
ARMS = _arms()
def _tweezers(x, y, p, t):
    if (p, t) in ARMS: return ARMS[(p, t)]
    if -6 <= t <= 4 and p in (-1, 0): return '.'                      # open between the arms
    for dp, dt in ((1, 1), (-1, -1), (1, -1), (-1, 1)):
        if (p + dp, t + dt) in ARMS: return 'I'
    return '.'
B.item('tweezers', B.pal(B.IRON), B.grid_from(_tweezers))

# --- blood bag: clear IV bag of dark blood, white label, hanger tab, line and injector below
B.item('blood_bag', B.pal(B.PAPER, B.IRON, C='#9aa7b0', c='#d4e0e8', R='#4a0500', S='#8a0d02', T='#c11d10', U='#e04030'), [
    "................",
    "......CCCC......",
    ".....Cc..cC.....",
    "..CCCCCCCCCCCC..",
    "..CccccccccccC..",
    "..CcRSSSSSSRcC..",
    "..CcSSTUSSSScC..",
    "..CcSwiiiwwScC..",
    "..CcSwwwwwwScC..",
    "..CcSwiiwwwScC..",
    "..CcSSSSTSSRcC..",
    "..CcRSSSSSRRcC..",
    "...CcRRRRRRcC...",
    "....CCCSSCCC....",
    ".......IS.......",
    ".......Ig.......",
])

if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    s = 12; prev = Image.new('RGBA', (2 * (16 * s + 8) + 8, 16 * s + 16), (139, 139, 139, 255))
    for i, n in enumerate(B.ITEMS):
        im = B.paint(n); im.save(os.path.join(OUT, n + '.png'))
        prev.alpha_composite(im.resize((16 * s, 16 * s), Image.NEAREST), (8 + i * (16 * s + 8), 8))
    prev.save('/tmp/batchE_preview.png'); print('ok', list(B.ITEMS))
