"""Shared sprite helpers: char maps -> 16x16 RGBA with an automatic two-tone outline.

pal: char -> (hex, material). mats: material -> (outline_lit, outline_shadow).
Outline goes on outside transparent pixels (connected to the sheet edge) that touch
the shape: on the top/left side the lit tone, on the bottom/right the shadow tone.
Holes (transparent pockets not reaching the edge) stay clear; paint their rims in the map.
"""
import os
from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), '..', 'assets', 'backrooms', 'textures', 'item')

def hx(h):
    h = h.lstrip('#'); return tuple(int(h[i:i+2], 16) for i in (0, 2, 4)) + (255,)

def render(rows, pal, mats, outline=True):
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), [len(r) for r in rows]
    op = [[c != '.' for c in r] for r in rows]
    # outside = transparent connected to the edge
    out = [[False]*16 for _ in range(16)]
    st = [(x, y) for y in range(16) for x in range(16) if (x in (0, 15) or y in (0, 15)) and not op[y][x]]
    for x, y in st: out[y][x] = True
    while st:
        x, y = st.pop()
        for dx, dy in ((1,0),(-1,0),(0,1),(0,-1)):
            a, b = x+dx, y+dy
            if 0 <= a < 16 and 0 <= b < 16 and not op[b][a] and not out[b][a]:
                out[b][a] = True; st.append((a, b))
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            c = rows[y][x]
            if c != '.':
                im.putpixel((x, y), hx(pal[c][0]))
            elif outline and out[y][x]:
                lit = shade = 0; votes = {}
                for dx, dy in ((1,0),(-1,0),(0,1),(0,-1)):
                    a, b = x+dx, y+dy
                    if 0 <= a < 16 and 0 <= b < 16 and op[b][a]:
                        m = pal[rows[b][a]][1]
                        if mats.get(m) is None: continue
                        votes[m] = votes.get(m, 0) + 1
                        if dx > 0 or dy > 0: lit += 1
                        else: shade += 1
                if votes:
                    m = max(votes, key=votes.get)
                    im.putpixel((x, y), hx(mats[m][0] if lit > shade else mats[m][1]))
    return im

def save(name, im):
    os.makedirs(ROOT, exist_ok=True)
    im.save(os.path.join(ROOT, name + '.png'))

# ramps
STEEL = dict(o1='#5e5e5e', o2='#353535', d='#727272', m='#828282', l='#a8a8a8', L='#d8d8d8', w='#ffffff')
