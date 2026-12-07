"""Key to the Exit: dark iron key; trefoil ring bow bottom-left with a warm glow inside; bit top right."""
from sprite import Sprite, outline

KI = ['#1a1415', '#2e2627', '#3f3536', '#544849', '#6a5e5e', '#867a77', '#a89c95']   # dark iron, faintly warm
EMB = ['#6b2e12', '#a8501c', '#e07a1f', '#ffb347', '#ffe29a']                        # ember glow

BOW = [
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "...kkk..........",
    "..k655..........",
    ".kk544..........",
    "k65bcb43o.......",
    "k65cdc43o.......",
    "k54bcb33o.......",
    ".oo433oo........",
    "..o433o.........",
    "...ooo..........",
]

def exit_key():
    s = Sprite({'K': KI, 'E': EMB})
    leg = {c: KI[i] for i, c in enumerate('ok23456')}
    leg.update({c: EMB[i] for i, c in enumerate('abcde')})
    s.grid(BOW, leg)
    for y in range(16):
        for x in range(16):
            if (x, y) in s.px: continue
            t, d = x - y, x + y - 15
            if -3 <= t <= 13 and -1 <= d <= 1:               # shaft
                s.set(x, y, 'K', {-1: 5, 0: 5, 1: 3}[d])
            if 6 <= t <= 12 and 2 <= d <= 4:                 # bit with a ward cut
                if d >= 3 and t in (8, 9): continue
                s.set(x, y, 'K', 4 if d == 2 else 3)
            if t in (1, 2) and -2 <= d <= 2:                # collar
                s.set(x, y, 'K', 5 if d < 0 else 4)
    outline(s)
    return s
