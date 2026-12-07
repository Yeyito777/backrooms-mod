"""Textures for Level 0's fridges: the 2-tall office fridge and the under-desk mini fridge.

Aged almond enamel (a cream between quartz and smooth sandstone, yellowed to sit in Level 0's light), a cool
off-white plastic liner, chrome handles, wire shelves. 16 px per block everywhere. The office fridge's front,
sides, back, body rim, liner and door inside are painted as 16x32 pictures of the whole fridge and cut into
`_upper` / `_lower` 16x16 textures for the two blocks. Deterministic: rerun to regenerate.

    python3 tools/level0props/fridge/gen_textures.py
"""
import importlib.util
import os
import random

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '../../../src/main/resources/assets/backrooms/textures/block')

# the storage lane's palette grid and clump helpers
_spec = importlib.util.spec_from_file_location('storage_tex', os.path.join(HERE, '../storage/gen_textures.py'))
_st = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(_st)
Tex, mottle, streaks = _st.Tex, _st.mottle, _st.streaks

ENAMEL = {
    'x': '#5e594a',  # grille slots, deepest gaps
    'd': '#8f8567',  # dark edge, floor contact
    's': '#aea383',  # shadow bevel
    'A': '#c6bb98',  # clump dark
    'p': '#cbc19e',  # enamel
    'C': '#cfc6a3',  # clump light
    'b': '#d8d0b0',  # light bevel
    'l': '#e0d9bc',  # top lip
    'g': '#56534c',  # door gasket
    'G': '#6c6961',  # gasket light
    'c': '#6f7275',  # chrome dark
    'm': '#9da0a3',  # chrome
    'h': '#c9cbcd',  # chrome light
    'r': '#94704a',  # rust
    'R': '#74573a',  # rust dark
    'n': '#ebe6d4',  # note paper
    'N': '#d9d2bb',  # note paper shade
    'k': '#4a5574',  # ballpoint ink
    'q': '#9e4a3c',  # magnet
}

LINER = {
    'k': '#aaa797',  # rib groove
    's': '#bfbcad',  # liner shadow
    'I': '#cdcabc',  # clump
    'i': '#d3d0c3',  # liner plastic
    'j': '#dddbd0',  # light / frost
    'J': '#e6e4da',  # frost light
    'g': '#7c796f',  # gasket
    'G': '#939086',  # gasket light
    'w': '#a3a49f',  # wire
    'W': '#83847f',  # wire dark
    'v': '#c4ccc8',  # clear crisper plastic
    'V': '#aeb7b3',  # crisper plastic shade
    'e': '#9ea7a3',  # crisper rim
    'K': '#5f625f',  # bin contents shadow
    'R': '#9a3328',  # ketchup
    'Y': '#c8a238',  # mustard
    'B': '#5c7a3e',  # pickle jar
    'M': '#e2dfd2',  # milk carton
    'o': '#b7b9b6',  # aluminium (ice box)
    'O': '#9c9e9b',
    'P': '#d0d2cf',
}


def save(t, name):
    t.save(name)
    return name


def save_tall(t, name, halves=('upper', 'lower')):
    """A 16x32 picture -> name_upper (rows 0-15) and name_lower (rows 16-31)."""
    for half, y0 in (('upper', 0), ('lower', 16)):
        if half not in halves:
            continue
        h = Tex({}, w=16, h=16)
        h.pal = t.pal
        h.g = [r[:] for r in t.g[y0:y0 + 16]]
        h.save(f'{name}_{half}')
    return name


def door_panel(t, rng, x0, x1, y0, y1, clumps):
    """An enamel door face (inclusive pixel box): 1 px light bevel top/left, shadow bottom/right, clumps."""
    t.rect(x0, y0, x1, y1, 'p')
    t.hline(x0, x1, y0, 'l')
    t.vline(x0, y0 + 1, y1, 'b')
    t.vline(x1, y0 + 1, y1, 's')
    t.hline(x0 + 1, x1, y1, 's')
    mottle(t, rng, (x0 + 1, y0 + 1, x1 - 1, y1 - 1), 'p', ['C', 'C', 'A'], clumps)


# ---------------------------------------------------------------- office fridge (rows: v = 32 - y)
# Closed: main door y 1..19 (rows 13-30), freezer door y 20..30 (rows 2-11), seam y 19..20 (row 12),
# kick grille y 0..1 (row 31); body x 1..15 (cols 1-14; col u = 16 - x, so the handle side x 15 is col 1).
def office_front(seed=61, note=False, worn=False):
    rng = random.Random(seed)
    t = Tex(ENAMEL, None, 16, 32)
    door_panel(t, rng, 1, 14, 2, 11, 34)     # freezer
    door_panel(t, rng, 1, 14, 13, 30, 64)    # main
    # a little chrome badge on the freezer door, by the hinge
    t.hline(10, 12, 4, 'm')
    t.set(10, 4, 'h')
    if note:
        # a curled note under a magnet on the freezer door: "LABEL YOUR FOOD"
        t.rect(6, 5, 10, 9, 'n')
        t.hline(6, 10, 9, 'N')
        t.set(10, 5, 'N')
        for y in (6, 8):
            t.hline(7, 9 if y == 6 else 8, y, 'k')
        t.set(8, 5, 'q')
    if worn:
        # a rust bloom where the main door meets the floor, and a scuff at kick height
        for (x, y, k) in ((12, 30, 'r'), (13, 30, 'R'), (13, 29, 'r'), (11, 30, 'r'), (4, 27, 's'), (5, 27, 's')):
            t.set(x, y, k)
    return t


def office_body_front(seed=62):
    """The body's front at z 2: the gaps around the closed doors, and the rim of the open cabinet."""
    rng = random.Random(seed)
    t = Tex(ENAMEL, 'p', 16, 32)
    mottle(t, rng, (1, 2, 14, 31), 'p', ['C', 'A'], 100)
    # rim edges toward the inside: the liner meets the enamel at x 3/13, y 3/18/21/28
    t.vline(2, 4, 28, 's')      # x 13..14 rim (cols 2-3); inner edge col 3
    t.vline(13, 4, 28, 'b')
    t.hline(1, 14, 2, 'l')      # top edge
    t.hline(1, 14, 12, 'A')     # seam groove across the divider
    for x in range(1, 15):      # kick grille: slots
        t.set(x, 31, 'x' if x % 2 else 'd')
    return t


def office_side(seed=63):
    """West side, u = z: col 0 door shell, col 1 gasket, cols 2-15 the body (front at the left)."""
    rng = random.Random(seed)
    t = Tex(ENAMEL, 'p', 16, 32)
    t.hline(0, 15, 2, 'l')
    t.hline(0, 15, 31, 'd')
    t.vline(15, 3, 30, 's')
    mottle(t, rng, (2, 3, 14, 30), 'p', ['C', 'C', 'A'], 130)
    streaks(t, rng, (3, 4, 13, 29), 'p', ['b'], 5, (2, 3), vertical=True)
    for (y0, y1) in ((2, 11), (13, 30)):    # door edges
        t.vline(0, y0, y1, 'b')
        t.vline(1, y0, y1, 'g')
        t.set(1, y0, 'G')
    for y in (12, 31):
        t.set(0, y, 'x')
        t.set(1, y, 'x')
    t.g[0] = [None] * 16
    t.g[1] = [None] * 16
    return t


def office_back(seed=64):
    """The back: enamel round a black condenser coil."""
    rng = random.Random(seed)
    t = Tex(ENAMEL, 'p', 16, 32)
    mottle(t, rng, (1, 2, 14, 31), 'p', ['C', 'A'], 70)
    t.hline(1, 14, 2, 'l')
    t.hline(1, 14, 31, 'd')
    for y in range(7, 28, 2):
        t.hline(3, 12, y, 'g')
    t.vline(4, 6, 28, 'x')
    t.vline(11, 6, 28, 'x')
    t.set(7, 29, 'x')   # drain tube
    t.set(7, 30, 'x')
    t.g[0] = [None] * 16
    t.g[1] = [None] * 16
    return t


def office_top(seed=65):
    """Seen from above, rows = z: rows 0-1 the door tops (shell, gasket), rows 2-15 the cabinet top."""
    rng = random.Random(seed)
    t = Tex(ENAMEL, 'p')
    t.hline(0, 15, 0, 'b')
    t.hline(0, 15, 1, 'g')
    t.vline(1, 2, 15, 'b')
    t.vline(14, 2, 15, 's')
    t.hline(1, 14, 15, 's')
    mottle(t, rng, (2, 2, 13, 14), 'p', ['C', 'C', 'A'], 75)
    return t


def office_liner(seed=66):
    """Inside walls, rows = 32 - y: main compartment y 3..18 (rows 14-29) with shelf ribs, freezer y 21..28
    (rows 4-11) frosted."""
    rng = random.Random(seed)
    t = Tex(LINER, 'i', 16, 32)
    mottle(t, rng, (0, 0, 15, 31), 'i', ['I', 'j'], 150)
    for row in (19, 24):            # shelf ribs (rows 19/24 = y 12/7, where the shelves rest)
        t.hline(0, 15, row, 'k')
        t.hline(0, 15, row - 1, 'j')
    t.rect(0, 4, 15, 11, 'j')       # freezer: frost
    mottle(t, rng, (0, 4, 15, 11), 'j', ['J', 'J', 'i'], 60)
    t.hline(0, 15, 29, 's')         # where the floor meets the walls
    return t


def office_door_inside(seed=67):
    """The door insides, rows = 32 - y, cols 1-14 hinge to free edge: gasket round each door, liner within."""
    rng = random.Random(seed)
    t = Tex(LINER, None, 16, 32)
    for (y0, y1) in ((2, 11), (13, 30)):
        t.rect(1, y0, 14, y1, 'G')
        t.hline(1, 14, y1, 'g')
        t.vline(14, y0, y1, 'g')
        t.rect(2, y0 + 1, 13, y1 - 1, 'i')
        mottle(t, rng, (3, y0 + 2, 12, y1 - 2), 'i', ['I', 'j'], 16 if y1 - y0 < 12 else 32)
    return t


# ---------------------------------------------------------------- parts shared by both fridges
def flat_liner(seed=68):
    rng = random.Random(seed)
    t = Tex(LINER, 'i')
    mottle(t, rng, (0, 0, 15, 15), 'i', ['I', 'j'], 90)
    return t


def frost_liner(seed=69):
    rng = random.Random(seed)
    t = Tex(LINER, 'j')
    mottle(t, rng, (0, 0, 15, 15), 'j', ['J', 'J', 'i'], 90)
    return t


def shelf():
    """Cutout sheet: the wire shelf 10x11 at (0,0), door bins at rows 12-15, the crisper at (10,0)."""
    t = Tex(LINER, None)
    # wire shelf, 10 wide x 11 deep: rims round it, wires front to back every 2 px, one cross wire
    t.hline(0, 9, 0, 'w')
    t.hline(0, 9, 10, 'W')
    t.vline(0, 0, 10, 'w')
    t.vline(9, 0, 10, 'W')
    for x in range(2, 9, 2):
        t.vline(x, 1, 9, 'w')
    t.hline(1, 8, 5, 'W')
    # door bin front, 12 x 2 at (0,12): a clear plastic lip
    t.hline(0, 11, 12, 'e')
    t.hline(0, 11, 13, 'v')
    # door bin top, 12 x 2 at (0,14): bottles standing in it
    t.hline(0, 11, 14, 'K')
    t.hline(0, 11, 15, 'K')
    for (x, k) in ((1, 'R'), (2, 'R'), (5, 'Y'), (8, 'M'), (9, 'M'), (10, 'M')):
        t.set(x, 14, k)
        t.set(x, 15, k)
    t.set(5, 15, 'K')
    # bin ends 2x2 at (12,12)
    t.rect(12, 12, 13, 13, 'v')
    t.set(12, 12, 'e')
    t.set(13, 12, 'e')
    # crisper front 4 tall x 10 wide at (10,0)? no room: it lives in fridge_parts
    return t


def parts(seed=70):
    """Opaque parts: chrome handles (cols 0-3, rows 0-6), crisper front (4,0) 10x4 and lid (4,5) 10x10,
    ice box front (0,8) 4 cols are not enough, so the ice box is at (4,15)? see below."""
    rng = random.Random(seed)
    t = Tex(LINER, None)
    t.pal.update({k: v for k, v in Tex(ENAMEL).pal.items() if k in 'cmh'})
    # handle bar: front col 0, sides col 1 (lit) / col 2 (shade), ends at col 3 rows 0/1
    t.vline(0, 0, 6, 'm')
    t.set(0, 0, 'h')
    t.vline(1, 0, 6, 'h')
    t.vline(2, 0, 6, 'c')
    t.set(3, 0, 'h')
    t.set(3, 1, 'c')
    # crisper drawer front, 10 x 4 at (4,0): clear plastic, a pull lip along the top, greens behind
    t.rect(4, 0, 13, 3, 'v')
    t.hline(4, 13, 0, 'e')
    t.hline(7, 10, 1, 'V')
    t.set(5, 3, 'B')
    t.set(6, 3, 'B')
    t.set(11, 2, 'V')
    t.set(12, 3, 'B')
    # crisper lid, 10 x 10 at (4,5): a glass plate (rim, faint streak)
    t.rect(4, 5, 13, 14, 'v')
    t.hline(4, 13, 5, 'e')
    t.vline(4, 5, 14, 'e')
    t.vline(13, 5, 14, 'V')
    t.hline(4, 13, 14, 'V')
    t.set(7, 8, 'P')
    t.set(8, 9, 'P')
    # crisper sides, 10 deep x 4 at (4,... ) reuse the front; ice box (mini fridge), aluminium:
    # front 10 x 3 at (0,8)? cols 0-3 rows 8-15 are a 4 x 8 strip: the ice box flap's side/edge
    t.rect(0, 8, 3, 15, 'o')
    t.vline(0, 8, 15, 'P')
    t.vline(3, 8, 15, 'O')
    return t


def icebox(seed=71):
    """The mini fridge's aluminium ice box: front 10x3 at (0,0) with its flap, underside 10x9 at (0,4)."""
    rng = random.Random(seed)
    t = Tex(LINER, None)
    t.rect(0, 0, 9, 2, 'o')
    t.hline(0, 9, 0, 'P')
    t.hline(0, 9, 2, 'O')
    t.set(4, 1, 'W')
    t.set(5, 1, 'W')
    t.rect(0, 4, 9, 12, 'o')
    mottle(t, rng, (0, 4, 9, 12), 'o', ['O', 'P'], 10)
    # frost on its top, 10 x 9 at (0,13)? rows 13-15 only: the ice box sides, 9 deep x 3 at (10,0)
    t.rect(10, 0, 15, 2, 'o')
    t.hline(10, 15, 0, 'P')
    t.rect(10, 4, 15, 12, 'J')
    return t


# ---------------------------------------------------------------- mini fridge (16 tall, one block)
# body x 2..14 (cols 2-13), y 0..13 (rows 3-15), z 3..15; door x 2..14, y 1..13 (rows 3-14), z 1..3
def mini_front(seed=81, worn=False):
    rng = random.Random(seed)
    t = Tex(ENAMEL, None)
    door_panel(t, rng, 2, 13, 3, 14, 44)
    t.hline(9, 11, 5, 'm')   # badge by the hinge
    t.set(9, 5, 'h')
    if worn:
        for (x, y, k) in ((3, 14, 'r'), (4, 14, 'R'), (3, 13, 'r'), (10, 11, 's')):
            t.set(x, y, k)
    return t


def mini_body_front(seed=82):
    rng = random.Random(seed)
    t = Tex(ENAMEL, 'p')
    mottle(t, rng, (2, 3, 13, 15), 'p', ['C', 'A'], 45)
    t.hline(2, 13, 3, 'l')
    t.vline(3, 4, 14, 's')
    t.vline(12, 4, 14, 'b')
    for x in range(2, 14):
        t.set(x, 15, 'x' if x % 2 else 'd')
    for y in (0, 1, 2):
        t.g[y] = [None] * 16
    return t


def mini_side(seed=83):
    """West side, u = z: col 1 door shell, col 2 gasket, cols 3-14 the body."""
    rng = random.Random(seed)
    t = Tex(ENAMEL, 'p')
    t.hline(1, 14, 3, 'l')
    t.hline(1, 14, 15, 'd')
    t.vline(14, 4, 14, 's')
    mottle(t, rng, (3, 4, 13, 14), 'p', ['C', 'C', 'A'], 50)
    t.vline(1, 3, 14, 'b')
    t.vline(2, 3, 14, 'g')
    t.set(2, 3, 'G')
    t.set(1, 15, 'x')
    t.set(2, 15, 'x')
    for y in (0, 1, 2):
        t.g[y] = [None] * 16
    t.vline(0, 3, 15, None)
    t.vline(15, 3, 15, None)
    return t


def mini_top(seed=84):
    """Rows = z: row 1 door shell, row 2 gasket, rows 3-14 the top."""
    rng = random.Random(seed)
    t = Tex(ENAMEL, 'p')
    t.hline(2, 13, 1, 'b')
    t.hline(2, 13, 2, 'g')
    t.vline(2, 3, 14, 'b')
    t.vline(13, 3, 14, 's')
    t.hline(2, 13, 14, 's')
    mottle(t, rng, (3, 3, 12, 13), 'p', ['C', 'C', 'A'], 50)
    t.g[0] = [None] * 16
    t.g[15] = [None] * 16
    for y in range(16):
        t.set(0, y, None)
        t.set(1, y, None)
        t.set(14, y, None)
        t.set(15, y, None)
    return t


def mini_back(seed=85):
    rng = random.Random(seed)
    t = Tex(ENAMEL, 'p')
    mottle(t, rng, (2, 3, 13, 15), 'p', ['C', 'A'], 30)
    t.hline(2, 13, 3, 'l')
    t.hline(2, 13, 15, 'd')
    for y in range(6, 13, 2):
        t.hline(4, 11, y, 'g')
    t.vline(5, 5, 13, 'x')
    t.vline(10, 5, 13, 'x')
    for y in (0, 1, 2):
        t.g[y] = [None] * 16
    return t


def mini_door_inside(seed=86):
    """Door inside, cols 2-13 hinge to free edge, rows 3-14."""
    rng = random.Random(seed)
    t = Tex(LINER, None)
    t.rect(2, 3, 13, 14, 'G')
    t.hline(2, 13, 14, 'g')
    t.vline(13, 3, 14, 'g')
    t.rect(3, 4, 12, 13, 'i')
    mottle(t, rng, (4, 5, 11, 12), 'i', ['I', 'j'], 16)
    return t


def mini_liner(seed=87):
    """Inside walls, rows 3-15 (y 13..0): ribs for the shelf at y 5, the ice box shelf at y 9."""
    rng = random.Random(seed)
    t = Tex(LINER, 'i')
    mottle(t, rng, (0, 0, 15, 15), 'i', ['I', 'j'], 70)
    t.hline(0, 15, 11, 'k')
    t.hline(0, 15, 10, 'j')
    t.hline(0, 15, 14, 's')
    return t


def main():
    os.makedirs(OUT, exist_ok=True)
    names = []
    names.append(save_tall(office_front(), 'office_fridge_front'))
    names.append(save_tall(office_front(71, note=True), 'office_fridge_front_note', ('upper',)))
    names.append(save_tall(office_front(72, worn=True), 'office_fridge_front_worn', ('lower',)))
    names.append(save_tall(office_body_front(), 'office_fridge_body'))
    names.append(save_tall(office_side(), 'office_fridge_side'))
    names.append(save_tall(office_back(), 'office_fridge_back'))
    names.append(save_tall(office_liner(), 'office_fridge_liner'))
    names.append(save_tall(office_door_inside(), 'office_fridge_door_inside'))
    names.append(save(office_top(), 'office_fridge_top'))
    names.append(save(flat_liner(), 'fridge_liner'))
    names.append(save(frost_liner(), 'fridge_frost'))
    names.append(save(shelf(), 'fridge_shelf'))
    names.append(save(parts(), 'fridge_parts'))
    names.append(save(icebox(), 'mini_fridge_icebox'))
    names.append(save(mini_front(), 'mini_fridge_front'))
    names.append(save(mini_front(88, worn=True), 'mini_fridge_front_worn'))
    names.append(save(mini_body_front(), 'mini_fridge_body'))
    names.append(save(mini_side(), 'mini_fridge_side'))
    names.append(save(mini_top(), 'mini_fridge_top'))
    names.append(save(mini_back(), 'mini_fridge_back'))
    names.append(save(mini_door_inside(), 'mini_fridge_door_inside'))
    names.append(save(mini_liner(), 'mini_fridge_liner'))
    print(f'{len(names)} textures -> {os.path.normpath(OUT)}')


if __name__ == '__main__':
    main()
