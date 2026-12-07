"""Tiny sprite toolkit for batch C: pixels are (material, level); ramps dark->light.
level 0 = darkest outline (bottom/right edges), level 1 = top/left outline, higher = lighter."""
from PIL import Image
import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, 'assets/backrooms/textures/item')

def hx(h):
    h = h.lstrip('#'); return tuple(int(h[i:i+2], 16) for i in (0, 2, 4)) + (255,)

class Sprite:
    def __init__(self, ramps):
        self.ramps = ramps          # name -> [hex dark..light]
        self.px = {}                # (x,y) -> (mat, level)  or raw hex via mat=None
    def set(self, x, y, mat, lvl=None):
        if not (0 <= x < 16 and 0 <= y < 16): return
        if lvl is None: self.px[(x, y)] = (None, mat)
        else: self.px[(x, y)] = (mat, lvl)
    def clear(self, x, y): self.px.pop((x, y), None)
    def rect(self, x0, y0, x1, y1, mat, lvl):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1): self.set(x, y, mat, lvl)
    def grid(self, rows, legend):
        """rows: 16 strings; legend: char -> (mat,lvl) or hex; '.' / ' ' leaves untouched."""
        for y, r in enumerate(rows):
            for x, c in enumerate(r):
                if c in '. ': continue
                if c == '_': self.clear(x, y); continue
                v = legend[c]
                if isinstance(v, str): self.set(x, y, v)
                else: self.set(x, y, *v)
    def color(self, x, y):
        m, l = self.px[(x, y)]
        if m is None: return hx(l)
        r = self.ramps[m]; return hx(r[max(0, min(len(r) - 1, l))])
    def image(self):
        im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        for (x, y) in self.px: im.putpixel((x, y), self.color(x, y))
        return im
    def save(self, name):
        os.makedirs(OUT, exist_ok=True)
        p = os.path.join(OUT, name + '.png'); self.image().save(p); return p

def diag(t, n):
    """pixel for along-axis t=x-y and across n=x+y (same parity)"""
    return (t + n) // 2, (n - t) // 2

def outline(s, keep=()):
    """edge pixels (an empty 4-neighbour) -> outline level of their material:
    0 if open below/right, else 1 (open above/left). Materials in keep are left alone."""
    opaque = set(s.px)
    new = {}
    for (x, y), (m, l) in s.px.items():
        if m is None or m in keep: continue
        dn = (x, y + 1) not in opaque; rt = (x + 1, y) not in opaque
        up = (x, y - 1) not in opaque; lf = (x - 1, y) not in opaque
        if dn or rt: new[(x, y)] = (m, 0)
        elif up or lf: new[(x, y)] = (m, 1)
    s.px.update(new)
