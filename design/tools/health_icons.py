"""Health system icons (Casualties: Unknown style): injuries that sit on the doll's limbs, treatments, organs, vitals.

Every icon is a small pixel grid with an automatic dark outline (like the approved bone / drop / rot icons in pdoll.py),
drawn at 2 GUI px per icon px on the doll and in the Health tab. Severity runs one way everywhere:
pale (minor or healing) -> amber -> red -> deep red (critical); infection runs green -> purple.
"""
import math, random
from PIL import Image

OUTLINE = (10, 6, 6)
P = {
    'w': (236, 228, 205), 's': (176, 164, 138), 'S': (120, 110, 92),          # bone
    'r': (196, 18, 20), 'R': (110, 6, 8), 'p': (255, 140, 130), 'd': (62, 4, 6),  # blood
    'g': (205, 232, 240), 'G': (122, 168, 188), 'W': (255, 255, 255),          # glass
    'e': (128, 150, 52), 'E': (94, 112, 38), 'y': (232, 220, 120),              # rot / pus
    'o': (240, 140, 40), 'O': (176, 66, 22), 'c': (44, 30, 26), 'b': (252, 214, 160),  # burn
    'i': (196, 228, 250), 'I': (112, 160, 208),                                 # frost
    'n': (236, 230, 214), 'N': (178, 170, 148),                                 # bandage
    't': (176, 124, 72), 'T': (112, 76, 42),                                    # splint wood
    'q': (44, 44, 48), 'Q': (210, 44, 40), 'm': (90, 90, 96),                   # tourniquet strap / buckle
    'k': (16, 14, 14), 'K': (210, 192, 150),                                    # thread / needle
    'a': (232, 214, 140), 'A': (255, 250, 200),                                 # stars
    'x': (214, 160, 150), 'X': (160, 110, 100),                                 # skin (stump)
}

def grid(rows, pal=None, outline=True):
    pal = dict(P, **(pal or {}))
    h = len(rows); w = max(len(r) for r in rows)
    im = Image.new('RGBA', (w + 2, h + 2)); px = im.load()
    F = set()
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in pal:
                px[x + 1, y + 1] = tuple(pal[ch][:3]) + (255,); F.add((x, y))
    if outline:
        for y in range(-1, h + 1):
            for x in range(-1, w + 1):
                if (x, y) in F: continue
                if any((x + dx, y + dy) in F for dx, dy in [(-1, 0), (1, 0), (0, -1), (0, 1)]):
                    px[x + 1, y + 1] = OUTLINE + (255,)
    return im

def shape(w, h, inside, col):
    rows = []
    for y in range(h):
        rows.append(''.join('#' if inside(x, y) else '.' for x in range(w)))
    im = Image.new('RGBA', (w + 2, h + 2)); px = im.load(); F = set()
    for y in range(h):
        for x in range(w):
            if rows[y][x] == '#':
                c = col(x, y); px[x + 1, y + 1] = tuple(c[:3]) + (255,); F.add((x, y))
    for y in range(-1, h + 1):
        for x in range(-1, w + 1):
            if (x, y) not in F and any((x + dx, y + dy) in F for dx, dy in [(-1, 0), (1, 0), (0, -1), (0, 1)]):
                px[x + 1, y + 1] = OUTLINE + (255,)
    return im

def lerpc(a, b, t): return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))
def mul(c, k): return tuple(max(0, min(255, int(v * k))) for v in c[:3])

# ---------------- injuries (on the doll) ----------------
def bleeding(stage=3, dressed=False):
    """stage 1 minor .. 4 catastrophic; size, saturation and a second drop grow with it. dressed: a strip across."""
    r = [0, 2.6, 3.3, 4.2, 4.6][stage]
    base = [None, (214, 96, 86), (204, 40, 36), (196, 18, 20), (150, 8, 10)][stage]
    dark = mul(base, 0.55)
    W, H = 9 + (5 if stage == 4 else 0), int(r * 2 + 5)
    cx, cy = 4.5, H - r - 0.6
    def drop(x, y, cx, cy, r):
        return math.hypot(x - cx, y - cy) < r or (cy - r * 1.9 <= y <= cy and abs(x - cx) <= (y - (cy - r * 1.9)) * 0.55)
    def inside(x, y):
        return drop(x, y, cx, cy, r) or (stage == 4 and drop(x, y, 11, H - 3.2, 2.2))
    def col(x, y):
        if dressed and int(cy) - 1 <= y <= int(cy) + 1 and x < 10: return P['n'] if y != int(cy) + 1 else P['N']
        hx, hy = cx - r * 0.45, cy - r * 0.35
        if math.hypot(x - hx, y - hy) < 1.1 and x < 9: return lerpc(base, (255, 255, 255), 0.55)
        if x + y > H + 3: return dark
        return base
    return shape(W, H, inside, col)

def fracture(heal=0.0):
    """Broken bone; the crack fades from red to bone white as it heals (heal 0..1)."""
    crack = lerpc((150, 20, 18), (236, 228, 205), heal)
    def inside(x, y):
        left = (math.hypot(x - 1.5, y - 3) < 1.7 or math.hypot(x - 1.5, y - 7) < 1.7 or (1 <= x <= 6 and 4 <= y <= 6)) and x <= 6
        right = (math.hypot(x - 13.5, y - 2) < 1.7 or math.hypot(x - 13.5, y - 6) < 1.7 or (9 <= x <= 14 and 3 <= y <= 5)) and x >= 9
        return left or right or (x == 7 and y == 4) or (x == 8 and y == 5)
    def col(x, y):
        low = (y >= 6 and x <= 7) or (y >= 5 and x >= 8)
        if x in (6, 7, 8, 9) and (x + y) % 2 == 0: return crack
        return P['s'] if low else P['w']
    return shape(16, 10, inside, col)

def dislocation(heal=0.0):
    """Same bone as the fracture icon but whole: the two ends knocked out of line, with shake marks
    (red -> white as the joint settles)."""
    sh = lerpc((222, 48, 40), (236, 228, 205), heal)
    def inside(x, y):
        left = (math.hypot(x - 1.5, y - 4) < 1.7 or math.hypot(x - 1.5, y - 8) < 1.7 or (1 <= x <= 7 and 5 <= y <= 7)) and x <= 7
        right = (math.hypot(x - 15.5, y - 7) < 1.7 or math.hypot(x - 15.5, y - 11) < 1.7 or (9 <= x <= 16 and 8 <= y <= 10)) and x >= 8
        knobl = math.hypot(x - 7, y - 6) < 1.6
        knobr = math.hypot(x - 8.6, y - 9) < 1.6
        marks = (x, y) in [(5, 2), (6, 2), (9, 1), (10, 1), (6, 14), (7, 14), (10, 13), (11, 13)]
        return left or right or knobl or knobr or marks
    def col(x, y):
        if (x, y) in [(5, 2), (6, 2), (9, 1), (10, 1), (6, 14), (7, 14), (10, 13), (11, 13)]: return sh
        low = (y >= 7 and x <= 8) or (y >= 10 and x >= 8)
        return P['s'] if low else P['w']
    return shape(18, 15, inside, col)

def shard():
    """Two pieces of broken glass standing in the wound."""
    rows = [
        "......W.........",
        ".....Wg.........",
        ".....gG.........",
        "....ggG.....W...",
        "....gGG....Wg...",
        "...ggGG....gG...",
        "...gGGG...ggG...",
        "..ggGGG...gGG...",
        "..gGGGG..ggGG...",
        ".rrrrrrrrrrrrrr.",
        "..RRrRRRRRrRRR..",
        "....R.....R.....",
    ]
    return grid(rows)

def infection(level=0.5, trend=0):
    """Cysts that turn purple one by one as it worsens (level 0..1); trend +1 worsening / -1 improving adds an arrow."""
    gr = ((150, 180, 62), (96, 122, 36), (226, 232, 140)); pu = ((168, 80, 192), (96, 40, 120), (238, 176, 244))
    bumps = [(6.2, 7, 3.6), (3.2, 3.5, 2.7), (10.6, 7.4, 2.5), (8.2, 2.8, 2.4), (2.6, 9, 2.3)]
    n_pu = int(round(level * 5))
    def owner(x, y):
        best = None
        for i, (bx, by, br) in enumerate(bumps):
            d = math.hypot(x - bx, y - by) / br
            if d < 1 and (best is None or d < best[1]): best = (i, d)
        return best
    def inside(x, y): return owner(x, y) is not None
    def col(x, y):
        i, d = owner(x, y); bx, by, br = bumps[i]
        a, b, hi = pu if i < n_pu else gr
        if math.hypot(x - (bx - br * 0.35), y - (by - br * 0.4)) < 0.9: return hi
        return b if y > by + br * 0.3 else a
    im = shape(13, 12, inside, col)
    if trend:
        arr = grid(["..u..", ".uuu.", "uuuuu", ".uuu.", ".uuu."] if trend > 0 else [".uuu.", ".uuu.", "uuuuu", ".uuu.", "..u.."],
                   {'u': (226, 60, 50) if trend > 0 else (120, 200, 90)})
        out = Image.new('RGBA', (im.width + 6, im.height)); out.alpha_composite(im, (0, 0))
        out.alpha_composite(arr, (im.width - 1, 0)); return out
    return im

def rot():
    r = random.Random(5)
    bumps = [(3, 3, 2.6), (8, 2.5, 2.4), (10.5, 7, 2.4), (6, 6.5, 4.2), (2.5, 8.5, 2.3)]
    spots = {(r.randrange(1, 12), r.randrange(1, 10)) for _ in range(9)}
    def inside(x, y): return any(math.hypot(x - bx, y - by) < br for bx, by, br in bumps)
    def col(x, y):
        if (x, y) in [(3, 2), (8, 1), (10, 6)]: return P['y']
        if (x, y) in spots: return (58, 74, 22)
        return (128, 150, 52) if y < 7 else (94, 112, 38)
    return shape(13, 11, inside, col)

def bruise(level=0.6):
    """Muscle damage: a bruise blotch, yellow edge, purple core darkening with damage."""
    core = lerpc((150, 80, 150), (70, 24, 70), level); mid = lerpc((176, 120, 170), (120, 50, 110), level)
    edge = (178, 170, 92)
    def inside(x, y): return ((x - 6) / 6.2) ** 2 + ((y - 5) / 4.9) ** 2 < 1 and not (x, y) in [(0, 1), (12, 8), (1, 9)]
    def col(x, y):
        d = ((x - 6.5) / 6.2) ** 2 + ((y - 5) / 4.9) ** 2 + 0.25 * math.sin(x * 1.7 + y)
        return core if d < 0.3 else mid if d < 0.7 else edge
    return shape(13, 10, inside, col)

def burn(level=0.6):
    def inside(x, y):
        d = math.hypot((x - 6) / 6.4, (y - 5.5) / 5.4) + 0.12 * math.sin(x * 2.1 + y * 1.3)
        return d < 1
    def col(x, y):
        d = math.hypot((x - 6) / 6.4, (y - 5.5) / 5.4) + 0.12 * math.sin(x * 2.1 + y * 1.3)
        if (x, y) in [(3, 3), (9, 4), (4, 8), (8, 8)]: return P['b']
        if d < 0.38 + 0.25 * level: return P['c']
        if d < 0.7: return P['O']
        return P['o']
    return shape(13, 11, inside, col)

def frostbite():
    rows = [
        "....i.i....",
        ".i..iii..i.",
        "..iiiIiii..",
        "..iIIIIIi..",
        "iiiIIWIIiii",
        "..iIIIIIi..",
        "..iiiIiii..",
        ".i..iii..i.",
        "....i.i....",
    ]
    return grid(rows)

def bite():
    """A jaw's worth of punctures: two arcs facing each other."""
    im = Image.new('RGBA', (18, 14)); out = []
    for i in range(5):
        x = 1 + i * 3.5
        out.append((x, 1 + abs(i - 2) * 1.2)); out.append((x + 0.6, 11 - abs(i - 2) * 1.2))
    F = {}
    for (x, y) in out:
        x, y = int(x), int(y)
        F[(x, y)] = P['r']; F[(x + 1, y)] = P['R']; F[(x, y + 1)] = P['R']; F[(x + 1, y + 1)] = P['d']
    p = im.load()
    for (x, y), c in F.items(): p[x + 1, y + 1] = c + (255,)
    for y in range(14):
        for x in range(18):
            if (x - 1, y - 1) not in F and any((x - 1 + dx, y - 1 + dy) in F for dx, dy in [(-1, 0), (1, 0), (0, -1), (0, 1)]):
                p[x, y] = OUTLINE + (255,)
    return im


def concussion():
    """Head: a ring of stars."""
    rows = [
        "......A.......",
        ".....aAa......",
        "..A...a....A..",
        ".aAa......aAa.",
        "..a........a..",
        "..............",
        "....a.....a...",
        "...aAa...aAa..",
        "....a.....a...",
    ]
    return grid(rows)

def internal():
    """Bleeding inside: a dark drop behind a dashed body line."""
    base = (140, 10, 12)
    def inside(x, y):
        cx, cy, r = 7, 8.5, 3.4
        drop = math.hypot(x - cx, y - cy) < r or (cy - r * 1.9 <= y <= cy and abs(x - cx) <= (y - (cy - r * 1.9)) * 0.55)
        ring = (x in (0, 14) and 2 <= y <= 11 and y % 3 != 0) or (y in (0, 13) and 2 <= x <= 12 and x % 3 != 0)
        return drop or ring
    def col(x, y):
        if x in (0, 14) or y in (0, 13): return (176, 164, 138)
        if (x, y) in [(6, 7), (5, 8)]: return (230, 110, 100)
        return base if x + y < 17 else (80, 4, 6)
    return shape(15, 14, inside, col)

def stump():
    """Lost limb: the end of a limb, bone showing in the cut."""
    rows = [
        "xxxxxxxxRrr.",
        "xxxxxxxxRrrr",
        "xxxxxxxXRrwwr",
        "xxxxxxxXRrwwr",
        "XXXXXXXXRrrr",
        "XXXXXXXXRrr.",
    ]
    return grid(rows)

# ---------------- treatments (on the doll and in the limb card) ----------------
def dressed():
    """A length of limb wrapped in dressing."""
    rows = [
        ".xxxxxxx.",
        ".nnxxxxx.",
        ".NnnnXxx.",
        ".xXNnnnx.",
        ".nnxXNnn.",
        ".NnnnXNn.",
        ".xXNnnnx.",
        ".nnxXNnn.",
        ".NnnnXNn.",
        ".xXNnnnx.",
        ".xxxXNnn.",
        ".xxxxxXN.",
        ".xxxxxxx.",
    ]
    return grid(rows)

def dressed_soiled():
    """The same dressing gone bad: yellowed, stained brown with old blood and pus."""
    rows = [
        ".xxxxxxx.",
        ".nnxxxxx.",
        ".NnunXxx.",
        ".xXNnunx.",
        ".nnxXNun.",
        ".NuunXNn.",
        ".xXNnuux.",
        ".nnxXNyn.",
        ".NnnyXNn.",
        ".xXNnnnx.",
        ".xxxXNnn.",
        ".xxxxxXN.",
        ".xxxxxxx.",
    ]
    return grid(rows, {'n': (198, 180, 124), 'N': (138, 116, 78), 'u': (112, 52, 30), 'y': (214, 200, 96)})

def crooked():
    """A bone that knit out of line: whole again but kinked, with a knot of callus at the bend."""
    rows = [
        "ww..............",
        "wws.............",
        ".wwws...........",
        "..swwws.........",
        "....swwSS.......",
        "......SSwwwws...",
        "........swwwwww.",
        "...........ssww.",
        ".............ww.",
    ]
    return grid(rows)

def splinted():
    """A limb between two boards, tied at three points."""
    rows = [
        "TtxxxxxtT",
        "TtxxxxxtT",
        "nnnnnnnnn",
        "NNNNNNNNN",
        "TtxxxxxtT",
        "TtxxxxxtT",
        "TtxxxxxtT",
        "nnnnnnnnn",
        "NNNNNNNNN",
        "TtxxxxxtT",
        "TtxxxxxtT",
        "nnnnnnnnn",
        "NNNNNNNNN",
        "TtxxxxxtT",
    ]
    return grid(rows)

def peg():
    """A peg leg: the cup round the stump (cloth-padded mouth, a band of tape), a turned post, a taped foot."""
    rows = [
        "ccCCCCcc",
        "uuuUUUuU",
        "uhuuuUuU",
        "qqqqqqqq",
        "uhuuuuUU",
        ".uhuuuU.",
        "..ThhT..",
        "...hT...",
        "...hT...",
        "...hT...",
        "...hT...",
        "...hT...",
        "...mm...",
    ]
    return grid(rows, {'c': (228, 224, 212), 'C': (185, 180, 166), 'u': (103, 80, 44), 'U': (73, 54, 21), 'h': (194, 157, 98),
                       'T': (122, 95, 52), 'q': (138, 138, 138), 'm': (110, 110, 110)})

def pegged():
    """The peg's icon by the part's name (click it to take the peg off)."""
    return peg()


def tourniquet(left=0.6):
    """A strap cinched round the limb with its windlass rod; the dial beside it drains while it is on."""
    rows = [
        ".xxxxxxx.",
        ".xxxxxxx.",
        ".xxxxxxQ.",
        "qqqqqqQqq",
        "qmqqqQqqq",
        "qqqqQqqqq",
        ".xxQxxxx.",
        ".xxxxxxx.",
        ".xxxxxxx.",
    ]
    im = grid(rows)
    dial = Image.new('RGBA', (11, 11)); d = dial.load()
    for y in range(11):
        for x in range(11):
            dx, dy = x - 5, y - 5; r = math.hypot(dx, dy)
            if r <= 4.2:
                ang = (math.atan2(dx, -dy) / (2 * math.pi)) % 1
                d[x, y] = ((214, 44, 40, 255) if ang < left else (40, 36, 36, 255)) if r > 1.6 else (10, 6, 6, 255)
            elif r <= 5.3: d[x, y] = OUTLINE + (255,)
    out = Image.new('RGBA', (im.width + 8, max(im.height, 11))); out.alpha_composite(im, (0, 0))
    out.alpha_composite(dial, (im.width - 3, 0))
    return out


def sutured():
    """A closed cut with cross stitches."""
    rows = [
        ".xxxxxxxxxxxxx.",
        "xxkxxxkxxxkxxxx",
        "xxxkxxxkxxxkxxx",
        "xrrrrrrrrrrrrrx",
        "xxxkxxxkxxxkxxx",
        "xxkxxxkxxxkxxxx",
        ".XXXXXXXXXXXXX.",
    ]
    return grid(rows)

def disinfected():
    rows = [
        "....h....",
        "...hhh...",
        "..hhhhh..",
        ".hhhHhhh.",
        ".hhHHHhh.",
        ".hhhHhhh.",
        "..hhhhh..",
        "...hhh...",
    ]
    return grid(rows, {'h': (130, 214, 160), 'H': (245, 255, 245)})

# ---------------- organs (live inside the head and torso cards) ----------------
ORGAN_STATE = {'ok': ((210, 198, 170), (150, 140, 118)), 'strained': ((236, 168, 64), (160, 104, 30)),
               'failing': ((230, 60, 50), (140, 24, 22)), 'stopped': ((70, 64, 60), (44, 40, 38))}
ORGANS = {
 'brain': [
    "....aaaaaa......",
    "..aaaaaaaaaaa...",
    ".aabaaabaaaaaa..",
    "aaaabaaabaabaaa.",
    "aabaaabaaaabaaaa",
    "aaabaaaabaaabaaa",
    ".aaaabaaaaabaaaa",
    "..aaaaaaaaaaaaa.",
    "....aaaaaaaaab..",
    ".........aaab...",
    "..........aa....",
 ],
 'heart': [
    ".....c..c.......",
    "....cc.cc..cc...",
    "....cc.cc.cc....",
    "...aaaaaaacc....",
    "..aaaaaaaaaa....",
    ".aaaaaaaaaaaa...",
    ".aaaaaaaaaaaaa..",
    ".aaaaaaaaaaaab..",
    ".aaaaaaaaaaabb..",
    "..aaaaaaaaaabb..",
    "..aaaaaaaaabb...",
    "...aaaaaaabbb...",
    "....aaaaabbb....",
    ".....aaabbb.....",
    "......abbb......",
    ".......bb.......",
 ],
 'lungs': [
    ".......cc.......",
    ".......cc.......",
    "....aa.cc.aa....",
    "...aaacccc.aaa..",
    "..aaaac..caaaa..",
    ".aaaaa....aaaaa.",
    ".aaaab....baaaa.",
    ".aaaaa....aaaaa.",
    ".aaaab....baaaa.",
    ".aaaaaa..aaaaaa.",
    ".aaaaab..baaaaa.",
    "..aaaaa..aaaaa..",
    "...aaa....aaa...",
 ],
 'stomach': [
    "...cc...........",
    "...cc...........",
    "....aaa.........",
    "....aaaa........",
    ".....aaaa.......",
    ".....aaaaaaa....",
    "....aaaaaaaaa...",
    "...aaaaaaaaaaa..",
    "..aaaaaaaaaaaa..",
    "..aaaaaaaaaaab..",
    "..baaaaaaaaabb..",
    "...bbaaaaabbb...",
    ".....bbbbbb.cc..",
    "...........cc...",
 ],
}
def organ(name, state='ok'):
    hi, lo = ORGAN_STATE[state]
    return grid(ORGANS[name], {'a': hi, 'b': lo, 'c': lerpc(hi, (255, 255, 255), 0.25) if state != 'stopped' else lo})

# ---------------- vitals (small, for the panel) ----------------
VITALS = {
 'blood': (["..r..", ".rrr.", "rrprr", "rprrr", "rrrrR", ".rRR."], {}),
 'pulse': (["rr.rr", "rrrrr", "rrrrr", ".rrr.", "..r.."], {'r': (226, 70, 60)}),
 'oxygen': (["..hh.", ".h..h", ".h..h", "..hh.", "h....", ".h...", "h.h.."], {'h': (150, 200, 240)}),
 'conscious': ([".eeeee.", "ee.k.ee", "e.kkk.e", "ee.k.ee", ".eeeee."], {'e': (230, 222, 200), 'k': (40, 40, 44)}),
 'pain': (["...aa", "..aa.", ".aaaa", "aaaa.", "..aa.", ".aa..", "aa..."], {'a': (240, 200, 70)}),
 'temp': ([".i.", "i.i", "i.i", "iri", "iri", "rrr", ".r."], {'i': (210, 210, 220)}),
}
def vital(name):
    rows, pal = VITALS[name]; return grid(rows, pal)


# ---------------- game export ----------------
def sprites():
    """Every icon the game draws, by sprite name (textures/gui/sprites/health/<name>.png)."""
    out = {}
    for s in range(1, 5):
        out[f'bleed_{s}'] = bleeding(s)
        out[f'bleed_{s}_dressed'] = bleeding(s, True)
    out['fracture'] = fracture(0.0); out['fracture_healing'] = fracture(0.6)
    out['dislocation'] = dislocation(0.0)
    out['shard'] = shard()
    for i, lv in enumerate((0.3, 0.6, 0.95)): out[f'infection_{i + 1}'] = infection(lv)
    out['rot'] = rot(); out['bruise'] = bruise(0.6); out['burn'] = burn(0.6); out['frostbite'] = frostbite()
    out['bite'] = bite(); out['concussion'] = concussion(); out['internal'] = internal(); out['stump'] = stump()
    out['dressed'] = dressed(); out['dressed_soiled'] = dressed_soiled(); out['crooked'] = crooked(); out['splinted'] = splinted(); out['sutured'] = sutured(); out['disinfected'] = disinfected()
    out['peg'] = peg(); out['pegged'] = pegged()
    for i in range(5): out[f'tourniquet_{i}'] = tourniquet(i / 4)
    for n in ORGANS:
        for st in ORGAN_STATE: out[f'organ_{n}_{st}'] = organ(n, st)
    return out

def export(res, java):
    import os
    d = f'{res}/gui/sprites/health'; os.makedirs(d, exist_ok=True)
    sizes = []
    for name, im in sprites().items():
        im.save(f'{d}/{name}.png'); sizes.append((name, im.width, im.height))
    with open(java, 'w') as f:
        f.write('package com.yeyito.backrooms.client.inventory;\n\nimport java.util.Map;\n\n')
        f.write('/** Generated by design/tools/health_icons.py export: icon sizes in icon pixels (drawn at 2 GUI px each). */\n')
        f.write('final class HealthSprites {\n\tprivate HealthSprites() {}\n\n\tstatic final Map<String, int[]> SIZE = Map.ofEntries(\n')
        f.write(',\n'.join(f'\t\t\tMap.entry("{n}", new int[]{{{w}, {h}}})' for n, w, h in sizes))
        f.write(');\n}\n')

if __name__ == '__main__':
    import sys
    if sys.argv[1:2] == ['export']: export(sys.argv[2], sys.argv[3]); print('ok')
