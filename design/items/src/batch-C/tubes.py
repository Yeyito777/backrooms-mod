from sprite import Sprite, diag, outline
from ramps import *

def tube(s, c, t0, t1, rfun, mat):
    """diagonal region, tip top right: t = x-y along, d = x+y-c across (d<0 = top-left side)"""
    for y in range(16):
        for x in range(16):
            t, d = x - y, x + y - c
            if not (t0 <= t <= t1): continue
            r = rfun(t)
            if r is None or abs(d) > r: continue
            v = mat(t, d, r)
            if v is not None: s.set(x, y, *v)

def cyl(m, d, r, hi, mid, lo, dk):
    """across-shading of a lit cylinder: highlight just inside the top-left edge"""
    if d <= -r + 1: return (m, hi)
    if d >= r - 1: return (m, dk)
    return (m, mid) if d <= 0 else (m, lo)

def flashlight():
    s = Sprite({'D': DARK, 'I': IRON, 'L': ['#8a7a3a', '#c9b45a', '#efe08a', '#fff6c4', '#ffffff']})
    c = 14
    def r(t):
        if t >= 6: return 3
        if t == 5: return 3
        return 2
    def m(t, d, rr):
        if 3 <= t <= 4: return cyl('I', d, rr, 5, 4, 3, 2)          # steel collar
        if t >= 6: return cyl('D', d, rr, 6, 5, 4, 3)              # head
        if t <= -10: return cyl('I', d, rr, 4, 3, 2, 2)            # steel tail
        return cyl('D', d, rr, 6, 5, 4, 3)
    tube(s, c, -12, 12, r, m)
    outline(s)
    # lens: the end face, seen slightly from the front
    for (x, y), lv in {(12, 1): 3, (13, 2): 4, (11, 2): 3, (12, 2): 4, (12, 3): 3, (13, 3): 2, (11, 3): 2}.items():
        pass
    return s

def glowstick():
    G = ['#1f5a12', '#2e8a1c', '#4fbf2a', '#7ee83a', '#b4ff63', '#e4ffb8']
    C = ['#1c2619', '#2c3a27', '#3e4f37', '#55684b', '#6f8463', '#8ea283']   # cloudy end plastic
    s = Sprite({'G': G, 'C': C})
    def m(t, d, rr):
        if t <= -9 or t >= 9: return cyl('C', d, rr, 4, 3, 2, 2)
        return cyl('G', d, rr, 5, 4, 3, 2)
    tube(s, 15, -11, 11, lambda t: 2, m)
    outline(s)
    return s

def fluorescent_tube():
    W = ['#6f716e', '#a6a8a3', '#c9ccc6', '#e3e6df', '#f4f6f0', '#ffffff']
    s = Sprite({'W': W, 'I': IRON})
    def m(t, d, rr):
        if t <= -10 or t >= 10: return cyl('I', d, rr, 4, 3, 2, 1)
        return cyl('W', d, rr, 5, 4, 3, 2)
    tube(s, 15, -12, 12, lambda t: 2, m)
    outline(s)
    for x, y in ((14, 1), (1, 14)): s.set(x, y, 'I', 0)       # contact pins
    return s

def fuse():
    s = Sprite({'G': GLASS, 'I': IRON})
    def m(t, d, rr):
        if t <= -5 or t >= 5: return cyl('I', d, rr, 5, 4, 3, 2)
        if d == 0: return ('I', 2)
        if d <= -2: return ('G', 4)
        if d >= 2: return ('G', 2)
        return ('G', 3)
    tube(s, 15, -9, 9, lambda t: 3, m)
    outline(s)
    return s
