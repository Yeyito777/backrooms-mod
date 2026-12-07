"""duct_tape, rope, valve_key: round things, built from distance fields then hand-touched."""
import math
from common import render, save

def grid():
    return [['.']*16 for _ in range(16)]

def rows_of(g):
    return [''.join(r) for r in g]

def lit(x, y, cx, cy):
    """-1..1: how much this pixel faces the top-left light."""
    dx, dy = x - cx, y - cy
    r = math.hypot(dx, dy) or 1
    return (-dx - dy) / (r * math.sqrt(2))

def duct_tape():
    """3/4 view: front face ring, the roll's side to the bottom right, a strip hanging off it."""
    pal = {
        'w': ('#e4e4e4', 'tape'), 'L': ('#c0c0c0', 'tape'), 'l': ('#a4a4a4', 'tape'), 'm': ('#8a8a8a', 'tape'),
        'd': ('#6e6e6e', 'tape'), 'D': ('#555555', 'tape'),
        'c': ('#b08c58', 'core'), 'C': ('#8a6a3c', 'core'), 'k': ('#5a4424', 'core'),
    }
    mats = {'tape': ('#4a4a4a', '#2c2c2c'), 'core': ('#5a4424', '#3c2c16')}
    g = grid(); fx, fy = 6.0, 6.0; R = 5.4; depth = 2.6
    for y in range(16):
        for x in range(16):
            rf = math.hypot(x - fx, y - fy)
            if rf <= R:
                t = lit(x, y, fx, fy)
                if rf < 1.7:
                    # the hole: inner core wall shows on its top-left, the rest is see-through
                    if (x - fx) + (y - fy) < -0.5:
                        g[y][x] = 'k'
                    continue
                if rf < 2.7:
                    g[y][x] = 'c' if t > -0.3 else 'C'
                    continue
                if rf > 4.6: g[y][x] = 'w' if t > 0.6 else 'L'
                else: g[y][x] = 'L' if t > 0.2 else 'l'
                if 3.7 < rf < 4.3 and -0.9 < t < 0.4: g[y][x] = 'l' if t > -0.4 else 'm'
                continue
            # side of the roll: the front circle swept toward the bottom right
            for s in (0.6, 1.2, 1.8, depth):
                if math.hypot(x - fx - s, y - fy - s) <= R:
                    g[y][x] = 'm' if (x - fx) - (y - fy) < -2.5 or (x - fx) - (y - fy) > 2.5 else 'd'
                    if (x + y) % 4 == 0 and g[y][x] == 'd': g[y][x] = 'D'
                    break
    # the loose strip, peeled off the side and hanging down, torn end
    strip = {11: '..lm', 12: '.lmd', 13: '.lmd', 14: 'lmd.', 15: 'l.d.'}
    for y, s in strip.items():
        for i, c in enumerate(s):
            if c != '.': g[y][10 + i] = c
    save('duct_tape', render(rows_of(g), pal, mats))

def rope():
    """a coil: two loops of 2 px cord, shaded as tubes, a groove between them, the end tucked out."""
    pal = {
        'H': ('#e6cc96', 'rope'), 'h': ('#c9a66c', 'rope'), 'm': ('#a8844e', 'rope'), 'd': ('#86663a', 'rope'),
        'D': ('#5e4424', 'rope'),
    }
    mats = {'rope': ('#5a3e1e', '#3a2810')}
    g = grid(); cx, cy = 7.0, 7.0; rx, ry = 6.7, 6.2
    for y in range(16):
        for x in range(16):
            dx, dy = x - cx, y - cy
            ang = math.atan2(dy, dx); ca, sa = math.cos(ang), math.sin(ang)
            reff = 1 / math.sqrt((ca / rx) ** 2 + (sa / ry) ** 2)
            depth = reff - math.hypot(dx, dy)      # px in from the outer edge
            if depth < -0.35: continue
            radial = -(ca + sa) / math.sqrt(2)      # >0: this side of the loop faces the light
            if depth < 2.0: k, half = 0, depth < 0.85
            elif depth < 2.9: g[y][x] = 'D'; continue
            elif depth < 4.9: k, half = 1, depth < 3.85
            else: continue
            facing = radial if half else -radial
            arc = ang * (reff - depth) + depth
            twist = int(math.floor(arc / 1.7)) % 2 == 0
            c = 'h' if facing > 0.3 else 'm' if facing > -0.3 else 'd'
            if twist and c != 'd': c = {'h': 'm', 'm': 'd'}[c]
            if facing > 0.75 and not twist: c = 'H'
            g[y][x] = c
    for (x, y, c) in [(12, 12, 'h'), (13, 12, 'm'), (13, 13, 'h'), (14, 13, 'm'), (14, 14, 'd')]:
        g[y][x] = c
    save('rope', render(rows_of(g), pal, mats))

def valve_key():
    pal = {
        'H': ('#e2604a', 'red'), 'h': ('#c83c2c', 'red'), 'R': ('#a8281e', 'red'), 'r': ('#7e1c16', 'red'),
        'q': ('#5e140f', 'red'),
        'k': ('#353535', 'steel'), 'K': ('#5e5e5e', 'steel'),
    }
    mats = {'red': ('#6a1812', '#3e0e0a'), 'steel': ('#5e5e5e', '#353535')}
    g = grid(); cx, cy = 7.5, 7.5
    for y in range(16):
        for x in range(16):
            r = math.hypot(x - cx, y - cy); t = lit(x, y, cx, cy)
            spoke = x in (7, 8) or y in (7, 8)
            if 4.6 <= r <= 6.6:  # rim
                if r > 5.6: g[y][x] = 'H' if t > 0.6 else 'h' if t > 0 else 'R' if t > -0.6 else 'r'
                else: g[y][x] = 'R' if t > 0.3 else 'r' if t > -0.3 else 'q'
            elif r < 4.6 and (spoke or r < 2.2):
                g[y][x] = 'h' if (x == 7 or y == 7) else 'R'
    for (x, y) in [(7, 7), (8, 8)]: g[y][x] = 'k'
    for (x, y) in [(8, 7), (7, 8)]: g[y][x] = 'K'
    save('valve_key', render(rows_of(g), pal, mats))

if __name__ == '__main__':
    duct_tape(); rope(); valve_key()
