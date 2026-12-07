"""Textures for Level 0's storage props: wooden crate, cardboard box, filing cabinet, office desk, office chair.

Every texture is 16x16 at 16 px per block, drawn from small hand-picked ramps (see cube style). Sub-block parts
use their own regions of a sheet. Deterministic: rerun to regenerate.

    python3 tools/level0props/storage/gen_textures.py
"""
import os
import random
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '../../../src/main/resources/assets/backrooms/textures/block')


def hexc(h):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


class Tex:
    """A 16x16 grid of palette keys (None = transparent)."""

    def __init__(self, pal, fill=None, w=16, h=16):
        self.pal = {k: hexc(v) for k, v in pal.items()}
        self.w, self.h = w, h
        self.g = [[fill] * w for _ in range(h)]

    def set(self, x, y, k):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.g[y][x] = k

    def get(self, x, y):
        return self.g[y][x]

    def rect(self, x0, y0, x1, y1, k):
        """Inclusive rectangle."""
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.set(x, y, k)

    def hline(self, x0, x1, y, k):
        self.rect(x0, y, x1, y, k)

    def vline(self, x, y0, y1, k):
        self.rect(x, y0, x, y1, k)

    def draw(self, x0, y0, rows, keys):
        """Stamp a small picture: rows of chars, each char mapped through keys ('.' = leave)."""
        for dy, row in enumerate(rows):
            for dx, c in enumerate(row):
                if c != '.' and c != ' ':
                    self.set(x0 + dx, y0 + dy, keys[c])

    def copy(self):
        t = Tex({}, w=self.w, h=self.h)
        t.pal = dict(self.pal)
        t.g = [r[:] for r in self.g]
        return t

    def save(self, name):
        img = Image.new('RGBA', (self.w, self.h), (0, 0, 0, 0))
        for y in range(self.h):
            for x in range(self.w):
                k = self.g[y][x]
                if k is not None:
                    img.putpixel((x, y), self.pal[k])
        img.save(os.path.join(OUT, name + '.png'))


def streaks(t, rng, region, base, keys, n, length=(2, 4), vertical=False):
    """Sparse grain: n short 1 px streaks of keys inside region (x0,y0,x1,y1), only over pixels equal to base."""
    x0, y0, x1, y1 = region
    for _ in range(n):
        k = rng.choice(keys)
        L = rng.randint(*length)
        if vertical:
            x, y = rng.randint(x0, x1), rng.randint(y0, max(y0, y1 - L + 1))
            pts = [(x, y + i) for i in range(L)]
        else:
            x, y = rng.randint(x0, max(x0, x1 - L + 1)), rng.randint(y0, y1)
            pts = [(x + i, y) for i in range(L)]
        for px, py in pts:
            if x0 <= px <= x1 and y0 <= py <= y1 and t.get(px, py) == base:
                t.set(px, py, k)


def mottle(t, rng, region, base, keys, n):
    """Break a flat colour the vanilla way: n small clumps (1-3 px: dots, pairs, short Ls) of keys over base pixels."""
    x0, y0, x1, y1 = region
    shapes = [((0, 0),), ((0, 0), (1, 0)), ((0, 0), (0, 1)), ((0, 0), (1, 0), (0, 1)), ((0, 0), (1, 0), (1, 1)), ((0, 0), (1, 0), (2, 0))]
    for _ in range(n):
        k = rng.choice(keys)
        x, y = rng.randint(x0, x1), rng.randint(y0, y1)
        for dx, dy in rng.choice(shapes):
            px, py = x + dx, y + dy
            if x0 <= px <= x1 and y0 <= py <= y1 and t.get(px, py) == base:
                t.set(px, py, k)


# ---------------------------------------------------------------- wooden crate (pine boards, plywood-light)
CRATE = {
    'n': '#5b4326',  # nail heads, deepest gaps
    'd': '#7a5d36',  # seams between boards
    's': '#977849',  # shadow edge, grain
    'g': '#aa8a55',  # grain / recessed panel
    'b': '#b8975f',  # board
    'l': '#c6a56b',  # light edge
    'h': '#d0b277',  # rare highlight
    'k': '#4f3f2b',  # stencil ink
}


def crate_frame(seed):
    rng = random.Random(seed)
    t = Tex(CRATE, 'b')
    # corner posts run the full height (cols 0-2, 13-15); rails between them at top and bottom
    for x0 in (0, 13):
        t.rect(x0, 0, x0 + 2, 15, 'b')
        t.vline(x0, 0, 15, 'l')
        t.vline(x0 + 2, 0, 15, 's')
        streaks(t, rng, (x0, 0, x0 + 2, 15), 'b', ['g'], 2, (2, 4), vertical=True)
    for y0 in (0, 13):
        t.rect(3, y0, 12, y0 + 2, 'b')
        t.hline(3, 12, y0, 'l')
        t.hline(3, 12, y0 + 2, 's')
        streaks(t, rng, (3, y0, 12, y0 + 2), 'b', ['g'], 2, (2, 4))
    # nails: two per rail end
    for x in (1, 14):
        for y in (1, 14):
            t.set(x, y, 'n')
    return t


def crate_slats(t, rng, rows=((3, 5), (7, 8), (10, 12))):
    """Horizontal slats in the 10x10 panel, recessed: a seam under each rail and between slats."""
    t.rect(3, 3, 12, 12, 'd')
    for (a, b) in rows:
        t.rect(3, a, 12, b, 'g')
        t.hline(3, 12, a, 'b')
        streaks(t, rng, (3, a + 1, 12, b), 'g', ['s', 'b'], 3, (2, 4))
    return t


def crate_side(seed=1):
    t = crate_frame(seed)
    rng = random.Random(seed + 100)
    crate_slats(t, rng)
    return t


def crate_brace(seed=2):
    """A diagonal brace from bottom left to top right across the slats."""
    t = crate_side(seed)
    for i in range(10):
        x = 3 + i
        y = 12 - i
        t.set(x, y, 'b')
        t.set(x + 1, y, 'l') if x + 1 <= 12 else None
        if y + 1 <= 12:
            t.set(x, y + 1, 's') if x > 3 else None
    # keep the brace a solid 2 px band: fill the pixel left of each step
    for i in range(10):
        x, y = 3 + i, 12 - i
        if x - 1 >= 3:
            t.set(x - 1, y, 'b')
    return t


def crate_stencil(seed=3):
    """Two 'this way up' arrows over a bar, stencilled in dark ink on the slats."""
    t = crate_side(seed)
    k = {'#': 'k'}
    t.draw(4, 4, [
        '...##...',
        '..####..',
        '.######.',
        '...##...',
        '...##...',
        '........',
        '.######.',
    ], k)
    return t


def crate_patched(seed=4):
    """One slat replaced with a darker board, nailed on with fresh nails."""
    t = crate_side(seed)
    rng = random.Random(seed)
    t.rect(3, 7, 12, 8, 's')
    t.hline(3, 12, 7, 'g')
    streaks(t, rng, (3, 8, 12, 8), 's', ['d'], 2, (2, 3))
    t.set(4, 8, 'n')
    t.set(11, 8, 'n')
    return t


def crate_top(seed=5):
    """The lid: the same frame, boards running the other way."""
    t = crate_frame(seed)
    rng = random.Random(seed + 7)
    t.rect(3, 3, 12, 12, 'd')
    for (a, b) in ((3, 5), (7, 8), (10, 12)):
        t.rect(a, 3, b, 12, 'g')
        t.vline(a, 3, 12, 'b')
        streaks(t, rng, (a + 1, 3, b, 12), 'g', ['s', 'b'], 3, (2, 4), vertical=True)
    return t


def crate_top_knot(seed=6):
    t = crate_top(seed)
    t.draw(7, 5, ['ss', 'sd'], {'s': 's', 'd': 'd'})
    return t


# ---------------------------------------------------------------- cardboard box (kraft board, tan packing tape)
BOX = {
    'x': '#4b3219',  # hand-hole depth
    'e': '#7a5228',  # seam, fold shadow
    'd': '#9a6c38',  # crushed edge, damp
    'm': '#b07c42',  # crease, dark clump
    'b': '#bd894c',  # board
    'l': '#c69355',  # light clump
    't': '#d9b877',  # tape
    'u': '#e4c78a',  # tape light
    'v': '#efd8a2',  # tape gloss
    'k': '#3e2c1e',  # ink
    'w': '#7a5630',  # damp stain
}


def box_board(seed, w0=1, w1=14):
    """Plain kraft board: smooth, so only low-contrast clumps (a narrow ramp, like sandstone); creases along the
    top and bottom folds and darker, crushed vertical corners."""
    rng = random.Random(seed)
    t = Tex(BOX, 'b')
    mottle(t, rng, (0, 0, 15, 15), 'b', ['l', 'l', 'm'], 70)
    for x in range(16):
        if rng.random() < 0.6:
            t.set(x, 0, 'm')
        if rng.random() < 0.6:
            t.set(x, 15, 'm')
    for y in range(16):
        t.set(w0, y, 'm' if rng.random() < 0.6 else 'd')
        t.set(w1, y, 'm' if rng.random() < 0.6 else 'd')
    return t


def tape_band_h(t, y0, y1, x0=0, x1=15, seam=None):
    """A horizontal strip of packing tape (rows y0..y1), gloss on its top row, optional seam showing through."""
    t.rect(x0, y0, x1, y1, 't')
    t.hline(x0, x1, y0, 'u')
    for x in range(x0, x1 + 1, 5):
        t.set(x + 1, y0, 'v')
    if seam is not None:
        t.hline(x0, x1, seam, 'd')


def tape_band_v(t, x0, x1, y0=0, y1=15, seam=None):
    t.rect(x0, y0, x1, y1, 't')
    t.vline(x0, y0, y1, 'u')
    for y in range(y0, y1 + 1, 5):
        t.set(x0, y + 1, 'v')
    if seam is not None:
        t.vline(seam, y0, y1, 'd')


def box_side_plain(seed=11):
    return box_board(seed)


def box_side_taped(seed=12):
    """The face the seam tape laps onto: a tab down from the top edge and up from the bottom edge."""
    t = box_board(seed)
    tape_band_v(t, 6, 9, 0, 3)
    t.set(8, 4, 't')            # the cut end is a little ragged
    tape_band_v(t, 6, 9, 13, 15)
    t.set(7, 12, 't')
    return t


def box_side_arrows(seed=13):
    t = box_board(seed)
    k = {'#': 'k'}
    t.draw(2, 4, [
        '..#......#..',
        '.###....###.',
        '#####..#####',
        '..#......#..',
        '..#......#..',
        '............',
        '############',
    ], k)
    return t


def box_side_handle(seed=14):
    t = box_board(seed)
    t.hline(5, 10, 3, 'e')
    t.hline(5, 10, 4, 'x')
    t.set(5, 4, 'e')
    t.set(10, 4, 'e')
    t.hline(5, 10, 5, 'd')
    return t


def box_side_hband(seed=15):
    """H-taped box: the edge tape runs along the top and bottom of this face."""
    t = box_board(seed)
    tape_band_h(t, 0, 2, 1, 14)
    tape_band_h(t, 13, 15, 1, 14)
    t.hline(1, 14, 13, 't')
    t.hline(1, 14, 12, 'd')
    return t


def box_side_hband_taped(seed=16):
    t = box_side_hband(seed)
    tape_band_v(t, 6, 9, 0, 3)
    return t


def damp(t, seed, top=11):
    """Damp carpet wicked up into the bottom of the board: an uneven darker band."""
    rng = random.Random(seed)
    edge = [top + rng.choice((0, 1, 1, 2)) for _ in range(16)]
    for x in range(16):
        for y in range(edge[x], 16):
            k = t.get(x, y)
            t.set(x, y, {'b': 'd', 'l': 'd', 'm': 'w', 'd': 'w', 't': 'm', 'u': 'b'}.get(k, k))
        t.set(x, edge[x], 'w' if t.get(x, edge[x]) in ('d',) else t.get(x, edge[x]))
    return t


def box_top(seed=21, scribble=False):
    """Two flaps meet along the middle row seam under a strip of tape (tape runs along x)."""
    t = box_board(seed)
    # flap fold edges around the rim
    t.hline(1, 14, 1, 'd')
    t.hline(1, 14, 14, 'd')
    tape_band_h(t, 6, 9, 1, 14, seam=8)
    if scribble:
        t.draw(3, 11, ['k.k.kk..', '.k.k..kk'], {'k': 'k'})
    return t


def box_top_h(seed=22):
    t = box_top(seed)
    tape_band_v(t, 1, 2, 1, 14)
    tape_band_v(t, 13, 14, 1, 14)
    tape_band_h(t, 6, 9, 1, 14, seam=8)
    return t


def box_bottom(seed=23):
    t = box_board(seed)
    t.hline(1, 14, 1, 'd')
    t.hline(1, 14, 14, 'd')
    tape_band_h(t, 6, 9, 1, 14, seam=8)
    return t


# ---------------------------------------------------------------- filing cabinet (putty painted steel)
STEEL = {
    'x': '#4f4b42',  # drawer gaps
    'd': '#6e6a5d',  # dark edge
    's': '#8b8676',  # shadow
    'p': '#a29d8b',  # paint
    'A': '#9b9684',  # paint clump dark
    'C': '#a8a391',  # paint clump light
    'b': '#aea997',  # paint light
    'l': '#bdb8a5',  # bevel
    'c': '#6f7275',  # chrome dark
    'm': '#9da0a3',  # chrome
    'h': '#c9cbcd',  # chrome light
    'w': '#ddd8c4',  # label card
    'r': '#8a6d4c',  # rust, scuffs
    'f': '#c7b27c',  # manila folders
    'g': '#a8925f',  # folder shadow
    'n': '#2c2a25',  # drawer inside
}


def cab_front(seed=31, labels=(1, 1, 1, 1), scuff=False):
    """Four drawers, 3 px each, gaps between; frame cols 1 and 14 (used region x 1..14)."""
    rng = random.Random(seed)
    t = Tex(STEEL, 'p')
    t.hline(0, 15, 0, 'b')              # top lip of the case
    for x in (0, 1, 14, 15):
        t.vline(x, 0, 15, 'p')
    t.vline(1, 0, 15, 'b')
    t.vline(14, 0, 15, 's')
    for i in range(4):
        y0 = 1 + 4 * i
        if i:
            t.hline(1, 14, y0 - 1, 'x')    # gap above each lower drawer
        # drawer face cols 2..13, rows y0..y0+2
        t.rect(2, y0, 13, y0 + 2, 'p')
        t.hline(2, 13, y0, 'b')
        t.hline(2, 13, y0 + 2, 's')
        t.vline(2, y0, y0 + 2, 'b')
        t.vline(13, y0, y0 + 2, 's')
        if labels[i]:
            # label holder: chrome frame ends, card in the middle
            t.set(6, y0, 'c')
            t.set(9, y0, 'c')
            t.hline(7, 8, y0, 'w')
        else:
            t.hline(6, 9, y0, 'c')
        # the pull itself is a 3D element; leave its shadow on the face
        t.hline(6, 9, y0 + 2, 'd')
    t.hline(1, 14, 15, 'd')             # kick shadow at the floor
    mottle(t, rng, (2, 0, 13, 15), 'p', ['C', 'A'], 24)
    if scuff:
        for (x, y) in ((3, 14), (4, 14), (11, 10), (3, 6)):
            t.set(x, y, 'r')
    return t


def cab_side(seed=32, scuff=False):
    rng = random.Random(seed)
    t = Tex(STEEL, 'p')
    t.hline(0, 15, 0, 'b')
    t.hline(0, 15, 15, 'd')
    # a pressed panel: a 1 px groove ring inset 2 px
    t.hline(2, 13, 2, 's')
    t.vline(2, 2, 13, 's')
    t.hline(3, 13, 13, 'b')
    t.vline(13, 3, 13, 'b')
    streaks(t, rng, (3, 3, 12, 12), 'p', ['b'], 4, (2, 3))
    mottle(t, rng, (0, 0, 15, 15), 'p', ['C', 'C', 'A'], 55)
    if scuff:
        t.set(4, 12, 'r')
        t.set(5, 12, 'r')
        t.set(10, 6, 's')
    return t


def cab_top(seed=33):
    rng = random.Random(seed)
    t = Tex(STEEL, 'p')
    t.hline(0, 15, 0, 'b')
    t.hline(0, 15, 15, 's')
    t.vline(0, 0, 15, 'b')
    t.vline(15, 0, 15, 's')
    streaks(t, rng, (2, 2, 13, 13), 'p', ['b', 's'], 5, (2, 3))
    mottle(t, rng, (1, 1, 14, 14), 'p', ['C', 'C', 'A'], 60)
    return t


def cab_parts():
    """Sheet for small parts: pulls (chrome), the open drawer (sides, folder tops, inside)."""
    t = Tex(STEEL, None)
    # pull: 4x1 front at (0,0), its top/bottom/ends nearby
    t.hline(0, 3, 0, 'm')
    t.set(0, 0, 'h')
    t.hline(0, 3, 1, 'h')   # top
    t.hline(0, 3, 2, 'c')   # bottom
    t.set(4, 0, 'm')        # ends
    t.set(5, 0, 'c')
    # drawer side (6 deep x 3 tall) at (0,4)
    t.rect(0, 4, 5, 6, 'p')
    t.hline(0, 5, 4, 'b')
    t.hline(0, 5, 6, 's')
    # drawer top seen from above (12 wide x 6 deep) at (0,8): rim, hanging folders
    t.rect(0, 8, 11, 13, 'n')
    t.hline(0, 11, 8, 'b')       # front rim (the drawer face's top edge)
    t.vline(0, 8, 13, 'b')
    t.vline(11, 8, 13, 's')
    for i, y in enumerate((9, 11, 13)):
        t.hline(1, 10, y, 'f')
        if y + 1 <= 13:
            t.hline(1, 10, y + 1, 'g')
    t.set(3, 9, 'w')  # folder tabs
    t.set(7, 11, 'w')
    t.set(5, 13, 'w')
    # drawer bottom (12 x 6) at (0,14) -> plain dark paint, 2 rows used as 12x2 region tiles
    t.rect(0, 14, 11, 15, 's')
    # open slot inside the case (12 x 3) at (12,0)..(15,...) is hidden by the drawer box; no region needed
    return t


# ---------------------------------------------------------------- office desk (walnut laminate on putty steel)
DESK = {
    'e': '#2b2926',  # T-mould edge
    'f': '#3b3833',  # edge light
    'a': '#5e4029',  # laminate dark grain
    'c': '#6e4c30',  # laminate grain
    'w': '#7b5737',  # laminate
    'j': '#86603d',  # laminate light
    'q': '#916a44',  # laminate highlight
    'o': '#4e3523',  # coffee ring
    'z': '#a07a52',  # worn spot
}
DESK.update({k: v for k, v in STEEL.items() if k not in DESK})


def desk_top(seed=41, ring=False, worn=False):
    """Laminate grain runs along x (the long axis, so joined desks continue); dark edge mould on front/back rows."""
    rng = random.Random(seed)
    t = Tex(DESK, 'w')
    # long grain lines, broken, continuing across the x edges (wrap) so neighbours join
    for y in range(1, 15):
        r = rng.random()
        if r < 0.35:
            x = rng.randint(0, 15)
            L = rng.randint(4, 9)
            k = rng.choice(['c', 'c', 'a'])
            for i in range(L):
                t.set((x + i) % 16, y, k)
        elif r < 0.55:
            x = rng.randint(0, 15)
            for i in range(rng.randint(2, 5)):
                t.set((x + i) % 16, y, 'j')
    mottle(t, rng, (0, 1, 15, 14), 'w', ['j', 'c'], 34)
    for _ in range(3):
        x, y = rng.randint(0, 15), rng.randint(2, 13)
        t.set(x, y, 'q')
        t.set((x + 1) % 16, y, 'q')
    t.hline(0, 15, 0, 'e')
    t.hline(0, 15, 15, 'e')
    if ring:
        t.draw(9, 4, [
            '.oo.',
            'o..o',
            'o..o',
            '.oo.',
        ], {'o': 'o'})
    if worn:
        t.draw(5, 11, ['zzz.', '.zzz'], {'z': 'z'})
    return t


def desk_edge():
    """The top's 2 px thick edge: black vinyl T-mould, a 1 px light line."""
    rng = random.Random(46)
    t = Tex(DESK, 'e')
    mottle(t, rng, (0, 0, 15, 15), 'e', ['f'], 60)
    t.hline(0, 15, 0, 'f')
    return t


def desk_pedestal_front(seed=42):
    """Pedestal front, 6 px wide (used region x 0..5), 14 tall (rows 2..15): box drawer over a file drawer."""
    t = Tex(DESK, 'p')
    # rows 2..15 are the pedestal (y 0..14); rows 0..1 unused (under the top)
    t.vline(0, 2, 15, 'b')
    t.vline(5, 2, 15, 's')
    # box drawer rows 2..6
    t.rect(1, 2, 4, 5, 'p')
    t.hline(1, 4, 2, 'b')
    t.hline(1, 4, 5, 's')
    t.hline(0, 5, 6, 'x')
    # file drawer rows 7..13
    t.rect(1, 7, 4, 13, 'p')
    t.hline(1, 4, 7, 'b')
    t.hline(1, 4, 13, 's')
    t.set(2, 7, 'c')
    t.set(3, 7, 'w')
    t.hline(0, 5, 14, 'x')
    t.hline(0, 5, 15, 'd')     # kick
    # pencil drawer face, 8 wide x 2 tall at (6..13, 2..3)
    t.rect(6, 2, 13, 3, 'p')
    t.hline(6, 13, 2, 'b')
    t.hline(6, 13, 3, 's')
    mottle(t, random.Random(seed), (0, 0, 15, 15), 'p', ['C', 'A'], 50)
    return t


def desk_steel(seed=43):
    """Plain painted steel for end panels, modesty panel, pedestal sides."""
    rng = random.Random(seed)
    t = Tex(DESK, 'p')
    streaks(t, rng, (0, 0, 15, 15), 'p', ['C'], 6, (2, 4), vertical=True)
    streaks(t, rng, (0, 0, 15, 15), 'p', ['A'], 3, (1, 2), vertical=True)
    mottle(t, rng, (0, 0, 15, 15), 'p', ['C', 'C', 'A'], 60)
    t.hline(0, 15, 15, 'd')
    return t


# ---------------------------------------------------------------- office chair (navy-grey fabric, black nylon)
CHAIR = {
    'k': '#1c1c1f',  # nylon dark
    'n': '#29292d',  # nylon
    'i': '#36363b',  # nylon light
    'c': '#6f7276',  # chrome dark
    'm': '#a4a7ab',  # chrome
    'h': '#cfd2d5',  # chrome light
    'F': '#2d3340',  # fabric seam
    'D': '#3b4354',  # fabric dark
    'B': '#424b5d',  # fabric
    'L': '#4a5367',  # fabric light
    'y': '#c9b27a',  # foam
    'Y': '#b39c66',  # foam shadow
}


def fabric(seed, torn=False):
    """Woven fabric: a faint 2 px basket pattern, a few darker clumps; piping round the edge."""
    rng = random.Random(seed)
    t = Tex(CHAIR, 'B')
    for y in range(0, 16, 2):
        for x in range((y // 2) % 2 * 2, 16, 4):
            if rng.random() < 0.7:
                t.set(x, y, 'L')
                t.set(x + 1, y, 'L')
    streaks(t, rng, (0, 0, 15, 15), 'B', ['D'], 7, (1, 2))
    mottle(t, rng, (0, 0, 15, 15), 'B', ['D', 'L'], 45)
    if torn:
        t.draw(6, 5, [
            '.FF..',
            'FyyF.',
            'FyYyF',
            '.FyF.',
            '..F..',
        ], {'F': 'F', 'y': 'y', 'Y': 'Y'})
    return t


def chair_seat_edge():
    """Cushion sides: fabric with a seam (piping) line."""
    t = fabric(52)
    t.hline(0, 15, 0, 'F')
    t.hline(0, 15, 15, 'D')
    return t


def chair_plastic(seed=53):
    rng = random.Random(seed)
    t = Tex(CHAIR, 'n')
    streaks(t, rng, (0, 0, 15, 15), 'n', ['i'], 6, (2, 4))
    streaks(t, rng, (0, 0, 15, 15), 'n', ['k'], 4, (1, 3))
    mottle(t, rng, (0, 0, 15, 15), 'n', ['i', 'k'], 60)
    return t


def chair_chrome():
    rng = random.Random(54)
    t = Tex(CHAIR, 'm')
    for x in range(16):
        t.vline(x, 0, 15, ['h', 'm', 'c', 'm'][x % 4])
    mottle(t, rng, (0, 0, 15, 15), 'm', ['h', 'c'], 25)
    return t


def main():
    os.makedirs(OUT, exist_ok=True)
    out = {
        'wooden_crate_side': crate_side(),
        'wooden_crate_side_brace': crate_brace(),
        'wooden_crate_side_stencil': crate_stencil(),
        'wooden_crate_side_patched': crate_patched(),
        'wooden_crate_top': crate_top(),
        'wooden_crate_top_knot': crate_top_knot(),
        'cardboard_box_side': box_side_plain(),
        'cardboard_box_side_taped': box_side_taped(),
        'cardboard_box_side_arrows': box_side_arrows(),
        'cardboard_box_side_handle': box_side_handle(),
        'cardboard_box_side_hband': box_side_hband(),
        'cardboard_box_side_hband_taped': box_side_hband_taped(),
        'cardboard_box_side_damp': damp(box_side_plain(17), 61),
        'cardboard_box_side_taped_damp': damp(box_side_taped(18), 62),
        'cardboard_box_top': box_top(),
        'cardboard_box_top_marked': box_top(24, scribble=True),
        'cardboard_box_top_h': box_top_h(),
        'cardboard_box_bottom': box_bottom(),
        'filing_cabinet_front': cab_front(),
        'filing_cabinet_front_worn': cab_front(34, labels=(1, 0, 1, 0), scuff=True),
        'filing_cabinet_side': cab_side(),
        'filing_cabinet_side_worn': cab_side(35, scuff=True),
        'filing_cabinet_top': cab_top(),
        'filing_cabinet_parts': cab_parts(),
        'office_desk_top': desk_top(),
        'office_desk_top_ring': desk_top(44, ring=True),
        'office_desk_top_worn': desk_top(45, worn=True),
        'office_desk_edge': desk_edge(),
        'office_desk_pedestal': desk_pedestal_front(),
        'office_desk_steel': desk_steel(),
        'office_chair_fabric': fabric(51),
        'office_chair_fabric_torn': fabric(51, torn=True),
        'office_chair_cushion_edge': chair_seat_edge(),
        'office_chair_plastic': chair_plastic(),
        'office_chair_chrome': chair_chrome(),
    }
    for name, t in out.items():
        t.save(name)
    print(f'{len(out)} textures -> {os.path.normpath(OUT)}')


if __name__ == '__main__':
    main()
