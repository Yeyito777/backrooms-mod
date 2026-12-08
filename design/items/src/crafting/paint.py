"""Crafting lane sprites (Level 0 recipes): pipe club, shiv, water filter, padded vest, chalk, can alarm, bedroll.
Built on batch-C's toolkit (same ramps and outline rules).
Usage: python3 design/items/src/crafting/paint.py   (writes into src/main/resources/assets/backrooms/textures/item)"""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, '..', 'batch-C'))
import sprite
sprite.OUT = os.path.join(HERE, '..', '..', '..', '..', 'src/main/resources/assets/backrooms/textures/item')
import tubes
from tubes import tube, cyl
from ramps import IRON, DARK, PAPER
from sprite import Sprite, outline

CLOTH = ['#55514a', '#7a7468', '#a09a8c', '#b9b4a6', '#cfcabc', '#e4e0d4']
TAPE = ['#2c2c2c', '#4a4a4a', '#6e6e6e', '#8a8a8a', '#a4a4a4', '#c0c0c0', '#e4e4e4']
CARD = ['#4e3418', '#6e4c26', '#8f6636', '#a87c45', '#c09458', '#d4ab70']
GLASS = ['#2f4a3c', '#3f6450', '#5a8a6c', '#7fb08f', '#b5dbc0', '#e6f7ea']
STRING = ['#4f4a40', '#7d776b', '#b3ada0', '#d8d4c8']
RUST = ['#4a2412', '#6e3a1c', '#8e522a', '#a8683a']
RED = ['#5e1512', '#8c1f1a', '#b02a22', '#d1402f']

def ramps():
    return {'I': IRON, 'D': DARK, 'C': CLOTH, 'T': TAPE, 'B': CARD, 'G': GLASS, 'S': STRING, 'R': RUST, 'P': PAPER, 'E': RED}

def grid(rows, legend):
    s = Sprite(ramps())
    s.grid(rows, legend)
    return s

def pipe_club():
    """A length of steel pipe with a T fitting on the end, the grip wound in duct tape."""
    s = Sprite(ramps())
    def r(t):
        return 4 if t >= 8 else 2
    def m(t, d, rr):
        if t >= 8:                                                # the T fitting across the end, cast and dark
            return cyl('D', d, rr, 6, 5, 4, 3)
        if t <= -5:                                               # tape wrap, banded
            return cyl('T', d, rr, 6 if t % 3 else 5, 5 if t % 3 else 4, 3, 2)
        if t in (1, 2) and d >= 0: return ('R', 2)                # a rust bloom
        return cyl('I', d, rr, 5, 4, 3, 2)
    tube(s, 15, -12, 10, r, m)
    outline(s)
    return s

def shiv():
    """A strip of scrap ground to a point, the handle wrapped in cloth and tied with string."""
    s = Sprite(ramps())
    def r(t):
        if t >= 8: return 1
        return 2
    def m(t, d, rr):
        if t >= 0:
            if d <= -rr + 1 or t >= 8: return ('I', 6)            # the ground edge catches the light
            return ('I', 4) if d <= 0 else ('I', 3)
        if t in (-2, -7): return ('S', 1)                         # string ties
        return cyl('C', d, rr, 3, 2, 1, 1)
    tube(s, 15, -9, 9, r, m)
    outline(s)
    return s

def chalk():
    """A stub of white chalk: crushed ceiling tile pressed back into a stick."""
    s = Sprite(ramps())
    def m(t, d, rr):
        if t >= 4: return cyl('P', d, rr, 5, 4, 3, 2) if t < 6 else ('P', 3)
        return cyl('P', d, rr, 5, 5, 4, 3)
    tube(s, 15, -5, 6, lambda t: 1, m)
    outline(s)
    for x, y in ((11, 3), (12, 3)): s.set(x, y, 'P', 1)          # worn tip
    return s

def water_filter():
    """A plastic bottle cut open and turned neck-down, packed with crushed tile and cloth; cloth tied over the neck."""
    L = {'g': ('G', 1), 'G': ('G', 3), 'h': ('G', 4), 'w': ('P', 4), 'W': ('P', 5), 'v': ('P', 3), 'c': ('C', 3), 'C': ('C', 4),
         'k': ('C', 2), 's': ('S', 1), 'o': ('G', 0)}
    s = grid([
        "................",
        "...gGGGGGGGGg...",
        "...ghWWwWWWGg...",
        "...gwWwWWWvGg...",
        "...gwvwWwvvGg...",
        "...gCCCCCcckg...",
        "...gcCCcccckg...",
        "...ghWwWWwvGg...",
        "...gwWWwvwvGg...",
        "....gCCccckg....",
        ".....gCcckg.....",
        "......sCks......",
        "......CCck......",
        ".....Cc..ck.....",
        "................",
        "................"], L)
    outline(s, keep=('P', 'C'))
    return s

def padded_vest():
    """Flattened cardboard taped into a vest over a cloth lining."""
    L = {'B': ('B', 3), 'b': ('B', 2), 'h': ('B', 4), 'T': ('T', 5), 't': ('T', 4), 'c': ('C', 3), 'C': ('C', 4)}
    s = grid([
        "................",
        "...cC......Cc...",
        "...cC......Cc...",
        "..hBBc....cBBB..",
        ".hBBBBc..cBBBBB.",
        ".hBbBBBccBBBbBB.",
        ".hBBTTtBBTTtBBB.",
        ".hBbBBBBBBBBbBB.",
        ".hBBBBBBBBBBBBB.",
        ".hBbBBBBBBBBbBB.",
        ".hBBTTtBBTTtBBB.",
        ".hBbBBBBBBBBbBB.",
        ".hBBBBBBBBBBBBB.",
        ".cCCCCCCCCCCCCc.",
        "................",
        "................"], L)
    outline(s)
    return s

def can_alarm():
    """Three empty cans strung on a line: they rattle when something walks into it."""
    L = {'s': ('S', 2), 'S': ('S', 3), 'Q': ('I', 2), 'm': ('I', 3), 'M': ('I', 5), 'e': ('E', 2), 'E': ('E', 3)}
    s = grid([
        "................",
        "................",
        "sS..............",
        "..sS........sSs.",
        "....sSsSsSsS....",
        "...s....s...s...",
        "...s....s...s...",
        "..QmM..QmM..QmM.",
        "..eEe..eEe..eEe.",
        "..eEe..eEe..eEe.",
        "..QmM..QmM..QmM.",
        "..QmM..QmM..QmM.",
        "..QQm..QQm..QQm.",
        "................",
        "................",
        "................"], L)
    outline(s, keep=('S',))
    return s

def bedroll():
    """A cardboard sleeping mat rolled up with a blanket, tied with string."""
    L = {'B': ('B', 3), 'b': ('B', 2), 'h': ('B', 4), 'c': ('C', 3), 'C': ('C', 4), 'k': ('C', 2), 's': ('S', 1), 'S': ('S', 2)}
    s = grid([
        "................",
        "................",
        "................",
        "................",
        "...hhhShhhhShh..",
        "..hBBBSBBBBSBkC.",
        "..BBBBSBBBBSkCCc",
        "..BbBBSBBBBSCkcC",
        "..BBBBSBBBBSCckC",
        "..BbBBSBBBBSkCCc",
        "..bBBBSBBBBSBkC.",
        "...bbbsbbbbsbb..",
        "................",
        "................",
        "................",
        "................"], L)
    outline(s, keep=('S',))
    return s

if __name__ == '__main__':
    for name, f in (('pipe_club', pipe_club), ('shiv', shiv), ('chalk', chalk), ('water_filter', water_filter),
                    ('padded_vest', padded_vest), ('can_alarm', can_alarm), ('bedroll', bedroll)):
        print(f().save(name))
