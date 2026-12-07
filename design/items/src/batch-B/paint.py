#!/usr/bin/env python3
"""Batch B (medical) item sprites. Regenerate: python3 src/paint.py
Each sprite is a 16x16 character grid; '.' is transparent, other characters map to
the item's palette (ramps borrowed from vanilla items, see NOTES.md)."""
import os, sys
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "assets/backrooms/textures/item")

# vanilla ramps
PAPER = dict(P="#878787", p="#aeaeae", q="#c1c1c1", r="#d6d6d6", s="#e9eaeb", w="#fcfcf2")
STICK = dict(A="#20180a", B="#372910", C="#594319", D="#755821", E="#896727")  # wooden_sword
LEATHER = dict(K="#3d1c10", k="#542716", l="#9e492a", m="#c65c35", n="#d76b43")
IRON = dict(I="#353535", i="#5e5e5e", j="#727272", g="#a8a8a8", h="#d8d8d8", W="#ffffff")
NETH = dict(N="#111111", n="#1c1c1e", o="#2e2e2e", u="#3b393b", v="#4d494d", x="#5a575a", y="#737173")
GLASS = dict(G="#5d8fc2", b="#8badd0", c="#b3cfec", d="#d4e5f7")
HONEY = dict(Y="#ba5f1b", Z="#d76f18", z="#ff9116", t="#ffd32d")


def pal(*ds, **extra):
    out = {}
    for d in ds:
        out.update(d)
    out.update(extra)
    return out


ITEMS = {}


def item(name, palette, rows):
    assert len(rows) == 16, (name, len(rows))
    for r in rows:
        assert len(r) == 16, (name, r)
    ITEMS[name] = (palette, rows)


def outline_of(mask, x, y):
    """True when (x, y) is in mask and touches the outside (4-neighbours)."""
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        nx, ny = x + dx, y + dy
        if not (0 <= nx < 16 and 0 <= ny < 16) or (nx, ny) not in mask:
            return True
    return False


def grid_from(fn):
    """fn(x, y, p, t) -> char; p = x + y - 15 (across the diagonal, <0 top-left side),
    t = x - y (along it, >0 toward the top right)."""
    return ["".join(fn(x, y, x + y - 15, x - y) for x in range(16)) for y in range(16)]


# --- bandage: gauze roll seen end on (layer line + core), the loose end trailing to the right
item("bandage", pal(PAPER, P="#737373"), [
    "................",
    "................",
    "...PPPPPP.......",
    "..PwwwwwsP......",
    ".PwwqqqqssP.....",
    ".PwqwwwsqsP.....",
    ".PwqwppsqsP.....",
    ".PwqsppsqrP.....",
    ".PsqsssrqrP.....",
    ".PssqqqqrrP..PP.",
    "..PssrrrrrPPPwsP",
    "...PPrrrrwwwssrP",
    ".....PrssssssrP.",
    "......PPPPPPPP..",
    "................",
    "................",
])



# --- splint: two wooden slats side by side, bound by two leather straps
def _splint_rows():
    def strap(t):
        return t in (-7, -6, -5) or t in (3, 4, 5)
    mask = set()
    for y in range(16):
        for x in range(16):
            p, t = x + y - 15, x - y
            if abs(t) <= 10 and (abs(p) <= 4 or (strap(t) and abs(p) <= 5)):
                mask.add((x, y))
    g = [["."] * 16 for _ in range(16)]
    for (x, y) in mask:
        p, t = x + y - 15, x - y
        edge = outline_of(mask, x, y)
        if strap(t) and abs(p) <= 5:
            if edge or t in (-5, 5):
                g[y][x] = "K"
            elif t in (-7, 3):
                g[y][x] = "n" if p < 0 else "m"
            else:
                g[y][x] = "l" if p < 0 else "k"
        elif edge:
            g[y][x] = "A"
        elif p == 0:
            g[y][x] = "B"
        else:
            g[y][x] = {-3: "F", -2: "G", -1: "H", 1: "F", 2: "G", 3: "H"}[p]
    return ["".join(r) for r in g]


item("splint", pal(LEATHER, A="#493615", B="#67502c", F="#c29d62", G="#af8f55", H="#967441"),
     _splint_rows())


# --- adrenaline: syringe, needle to the top right, yellow fluid
def _syringe(x, y, p, t):
    if p == 0 and 8 <= t <= 13:
        return "h" if t >= 10 else "g"              # needle
    if p == 1 and 9 <= t <= 12:
        return "j"                                   # needle's shaded side
    if abs(p) <= 1 and 6 <= t <= 7:
        return "i" if p == 1 else "g"                # hub
    if abs(p) <= 2 and -5 <= t <= 5:                 # barrel
        if abs(p) == 2 or t == 5:
            return "G"
        if t == -5:
            return "o"                               # rubber stopper
        if t >= 3:
            return "d" if p == -1 else "c"           # empty glass near the tip
        if p == -1:
            return "d" if t % 4 == 1 else "t"
        return "z" if p == 0 else "Z"
    if abs(p) <= 3 and -7 <= t <= -6:                # finger flange
        return "I" if (abs(p) == 3 or t == -7) else ("h" if p < 0 else "g")
    if p == 0 and -11 <= t <= -8:
        return "g"                                   # plunger rod
    if p == 1 and -10 <= t <= -8:
        return "I"
    if p == -1 and -10 <= t <= -8:
        return "I"
    if abs(p) <= 2 and -13 <= t <= -12:              # thumb pad
        return "I" if (abs(p) == 2 or t == -13) else "h"
    return "."


item("adrenaline", pal(IRON, GLASS, o="#2e2e2e", Z="#e9b115", z="#fad64a", t="#fdf55f"), grid_from(_syringe))

# --- tourniquet: black strap loop, steel windlass rod across it, buckle, red tip
item("tourniquet", pal(NETH, IRON, R="#5c0700", S="#aa0f01", T="#d8281a"), [
    "................",
    "....NNNNNNN.....",
    "..NNxyyyyxuNN...",
    ".NxyuuNNNNuuoN..",
    ".NyuNN....NNuoN.",
    "IIIIN.......NoN.",
    "IhgI........NoN.",
    "IgoI........NoN.",
    "IIII.......NooN.",
    "..IIIIIIIIIIII..",
    ".IWhhhhhhgggggI.",
    ".IggggggjjjjjiI.",
    "..IIIIIIIIIIII..",
    ".........NuoN...",
    "..........NSTR..",
    "...........RRR..",
])

# --- antiseptic: small brown iodine bottle, white label, dark cap
item("antiseptic", pal(PAPER, NETH, N="#271c1d", O="#3a1a08", D="#5e2e10", M="#7e4219",
                       b="#9c5a26", H="#c47c3c", X="#e0a868"), [
    "................",
    "......NNNN......",
    ".....NyxvuN.....",
    ".....NxvuoN.....",
    ".....NNNNNN.....",
    "......OHMO......",
    ".....OHbMDO.....",
    "....OHbMMMDO....",
    "...OXbMMMMMDO...",
    "...OsssssrrqO...",
    "...OsrrrrrrqO...",
    "...OsrrrrqqqO...",
    "...OHbMMMMMDO...",
    "...OHbMMMMDDO...",
    "....OOOOOOOO....",
    "................",
])

# --- painkillers: orange pharmacy bottle, white child-proof cap
item("painkillers", pal(PAPER, O="#7a3404", D="#b4550c", M="#dc7414", L="#f39a2c",
                        H="#ffd08a"), [
    "................",
    "..PPPPPPPPPPPP..",
    "..PwwwwwwwwssP..",
    "..PsqssqssqrqP..",
    "..PPPPPPPPPPPP..",
    "...OLMMMMMMDO...",
    "...OHLMMMMMDO...",
    "...OwwssssrqO...",
    "...OwssssssqO...",
    "...OwssssssqO...",
    "...OwssssrrqO...",
    "...OHLMMMMMDO...",
    "...OHLMMMMDDO...",
    "...OLMMMMMDDO...",
    "....OOOOOOOO....",
    "................",
])

# --- sedatives: blister pack, silver foil, blue pills, one popped
item("sedatives", pal(IRON, a="#1f3870", B="#2f56a0", C="#4a7bd0", E="#8ab2ec"), [
    "................",
    ".IIIIIIIIIIIIII.",
    ".IWhhhhhhhhhhhI.",
    ".IhECCBhhECCBgI.",
    ".IhCCBagjhCCBagI",
    ".IhBBaagjhBBaagI",
    ".IhhggggjhhgggjI",
    ".IhECCBhhjiijhgI",
    ".IhCCBagjiIIijgI",
    ".IhBBaagjjiijjgI",
    ".IhhggggjhhgggjI",
    ".IhECCBhhECCBhgI",
    ".IhCCBagjhCCBagI",
    ".IhBBaagjhBBaagI",
    ".IIIIIIIIIIIIIII",
    "................",
])

# --- suture_kit: paper packet, curved steel needle, dark thread
item("suture_kit", pal(PAPER, IRON, P="#737373", F="#3d2e5e", f="#5e4488", V="#7a5aa8", U="#5e4488"), [
    "................",
    ".........IIII...",
    "........IhhhgI..",
    ".......Ih....gI.",
    "......Ii.....gI.",
    ".....F.......gI.",
    "....F.......gI..",
    "PPPPFPPPPPPhI...",
    "PwwwFwwwwsP.....",
    "PVVVVFVVVUP.....",
    "PwsssFsssrP.....",
    "PwsssFsssrP.....",
    "PwssssFssrP.....",
    "PqrrrrrFrqP.....",
    "PPPPPPPPPPP.....",
    "................",
])

# --- first_aid_kit: red case, white cross, handle
item("first_aid_kit", pal(PAPER, NETH, R="#5c1010", r1="#8a1a18", S="#8a1a18", T="#b42a24",
                          U="#d43e34", V="#ef6a5c"), [
    "................",
    ".....NNNNNN.....",
    "....NxuuuuoN....",
    "....Nu....oN....",
    ".RRRNNRRRRNNRRR.",
    "RVVVVVVVVVVVVVTR",
    "RVUUUUUwwUUUUTSR",
    "RVUUUUUwrUUUUTSR",
    "RVUUUwwwwrrUUTSR",
    "RVUUUsrssqqUUTSR",
    "RVUUUUUwqUUUUTSR",
    "RVUUUUUsqUUUUTSR",
    "RUTTTTTTTTTTTTSR",
    "RSSSSSSSSSSSSSSR",
    ".RRRRRRRRRRRRRR.",
    "................",
])

def hexrgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def paint(name):
    palette, rows = ITEMS[name]
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, r in enumerate(rows):
        for x, ch in enumerate(r):
            if ch == ".":
                continue
            im.putpixel((x, y), hexrgb(palette[ch]))
    return im


def main():
    os.makedirs(OUT, exist_ok=True)
    names = sys.argv[1:] or list(ITEMS)
    for n in names:
        paint(n).save(os.path.join(OUT, n + ".png"))
    # preview: all sprites at 12x on a mid grey
    s = 12
    prev = Image.new("RGBA", (len(ITEMS) * (16 * s + 8) + 8, 16 * s + 16), (139, 139, 139, 255))
    for i, n in enumerate(ITEMS):
        im = paint(n).resize((16 * s, 16 * s), Image.NEAREST)
        prev.alpha_composite(im, (8 + i * (16 * s + 8), 8))
    prev.save("/tmp/batchB_preview.png")


if __name__ == "__main__":
    main()
