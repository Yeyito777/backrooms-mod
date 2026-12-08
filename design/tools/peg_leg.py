"""Peg leg art (HEALTH.md "Lost limbs"): the item sprite, the 3D held model's sheet and the texture of the peg drawn on
the player model in place of a lost leg. It is what the recipe makes it from: a stick post, a cloth-padded cuff for the
stump wrapped in duct tape, and a tape-bound foot. Ramps are vanilla's oak planks and the mod's cloth scrap and duct tape.

Usage: python3 design/tools/peg_leg.py   writes into src/main/resources/assets/backrooms/textures/
"""
import math, os
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
TEX = os.path.join(ROOT, 'src/main/resources/assets/backrooms/textures')

def hx(s): return tuple(int(s[i:i + 2], 16) for i in (1, 3, 5))
WOOD = [hx(c) for c in ('#3a2a10', '#584220', '#7a5f34', '#967441', '#af8f55', '#c29d62')]   # outline .. highlight
DARKWOOD = [hx(c) for c in ('#2e2008', '#493615', '#67502c', '#7e6237')]
CLOTH = [hx(c) for c in ('#55514a', '#7a7468', '#a09a8c', '#b9b4a6', '#cfcabc', '#e4e0d4')]
DARKWOOD2 = [hx(c) for c in ('#2e2008', '#3d2c10', '#493615', '#5d4622', '#67502c', '#7e6237')]
TAPE = [hx(c) for c in ('#2c2c2c', '#4a4a4a', '#6e6e6e', '#8a8a8a', '#a4a4a4', '#c0c0c0')]

HOLE = [hx('#1f1c18'), hx('#332e28')]
RAMPS = {'wood': WOOD, 'cloth': CLOTH, 'tape': TAPE, 'band': TAPE, 'hole': HOLE, 'cup': DARKWOOD2}


# ---------- the item sprite ----------
def sprite():
    """Diagonal like a tool: the taped foot at the bottom left, the cup for the stump at the top right, its padded mouth
    open toward the viewer; lit from the top left. a runs along the peg (x - y), b across it (x + y - 15, + = shadow)."""
    im = Image.new('RGBA', (16, 16))
    px = im.load()
    mat = {}
    for y in range(16):
        for x in range(16):
            a, b = x - y, x + y - 15
            ab = abs(b)
            m = None
            if -13 <= a <= -11 and ab <= 1: m = 'tape'
            elif -10 <= a <= 0 and ab <= 1: m = 'wood'
            elif 1 <= a <= 2 and ab <= 2: m = 'cup'
            elif 3 <= a <= 7 and ab <= 3: m = 'band' if a == 5 else 'cup'
            elif 8 <= a <= 11 and ab <= 4 - (a == 11) * 2:
                # the mouth seen end-on: a padded cloth rim round a dark socket
                m = 'hole' if (a in (9, 10) and ab <= 2) else 'cloth'
            if m: mat[x, y] = (m, b, a)
    for (x, y), (m, b, a) in mat.items():
        ramp = RAMPS[m]
        if m == 'wood':
            i = 5 if b < 0 else 3 if b == 0 else 2
            if b == 0 and a % 4 == 0: i = 4          # grain
        elif m == 'cup':
            i = 5 if b <= -2 else 4 if b < 0 else 3 if b <= 1 else 2
            if b in (-1, 0, 1) and a % 3 == 1: i -= 1
        elif m == 'band':
            i = 4 if b < 0 else 3 if b <= 1 else 2
        elif m == 'hole':
            i = 0 if b >= -1 else 1
        elif m == 'cloth':
            i = 5 if b < 0 else 4 if b <= 2 else 3
        else:
            i = 5 if b < 0 else 4 if b == 0 else 3
        px[x, y] = ramp[i] + (255,)
    # outline: same-hue dark around the silhouette
    for y in range(16):
        for x in range(16):
            if (x, y) in mat: continue
            n = [mat[q] for q in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)) if q in mat]
            if n:
                m = n[0][0]
                px[x, y] = RAMPS[m][0] + (255,)
    return im


# ---------- the peg on the player model (box UV, 32x32; HealthLayer.peg) ----------
def box(px, u, v, w, h, d, side, top, bottom=None):
    """Fill a box-UV cube's faces: side(face, x, y, fw, fh) and top(x, y) give colours."""
    for y in range(d):
        for x in range(w):
            px[u + d + x, v + y] = top(x, y) + (255,)
            px[u + d + w + x, v + y] = (bottom or top)(x, y) + (255,)
    faces = [('w', u, d), ('n', u + d, w), ('e', u + d + w, d), ('s', u + 2 * d + w, w)]
    for f, fu, fw in faces:
        for y in range(h):
            for x in range(fw):
                px[fu + x, v + d + y] = side(f, x, y, fw, h) + (255,)


def cup_side(x, y, fw):
    """A side of the cup: a cloth rim at the mouth (y 0), dark wood, a band of duct tape (y 2), the shaded edge column."""
    if y == 0: return CLOTH[4 if x < fw - 1 else 3]
    if y == 2: return TAPE[3 if x < fw - 1 else 2]
    i = 4 if x == 0 else 2 if x == fw - 1 else 3
    if (x + y) % 3 == 1 and x < fw - 1: i -= 1
    return DARKWOOD2[i]


def post_side(x, y, fw):
    i = 4 if x == 0 else 3
    if (y * 2 + x) % 5 == 0: i -= 1
    return WOOD[i]


def model_texture():
    im = Image.new('RGBA', (32, 32))
    px = im.load()
    # cup 4x4x4 at (0,0); its mouth is under the body, its bottom a dark end
    box(px, 0, 0, 4, 4, 4, lambda f, x, y, fw, fh: cup_side(x, y, fw), lambda x, y: HOLE[0] if 0 < x < 3 and 0 < y < 3 else CLOTH[3],
        lambda x, y: DARKWOOD2[2 + (x + y) % 2])
    # collar 3x2x3 at (0,8): the post's shoulder
    box(px, 0, 8, 3, 2, 3, lambda f, x, y, fw, fh: DARKWOOD[3 if y == 0 else 2] if x != fw - 1 else DARKWOOD[1],
        lambda x, y: DARKWOOD[2] if (x + y) % 2 else DARKWOOD[3])
    # post 2x5x2 at (16,0)
    box(px, 16, 0, 2, 5, 2, lambda f, x, y, fw, fh: post_side(x, y + (f == 'n'), fw), lambda x, y: WOOD[2])
    # foot 2x1x2 at (16,8): bound in tape
    box(px, 16, 8, 2, 1, 2, lambda f, x, y, fw, fh: TAPE[3 + (x == 0)], lambda x, y: TAPE[2], lambda x, y: TAPE[1])
    return im


# ---------- the held model's sheet (models/item/peg_leg_held.json, 16 px per block) ----------
HELD_REGIONS = {
    'post_side': (0, 0, 2, 8), 'post_end': (2, 0, 2, 2), 'collar_side': (4, 0, 3, 2), 'collar_end': (4, 2, 3, 3),
    'cup_side': (8, 0, 5, 5), 'cup_mouth': (8, 5, 5, 5), 'cup_bottom': (0, 11, 5, 5), 'foot_side': (0, 9, 2, 1),
    'foot_end': (2, 9, 2, 2),
}


def held_texture():
    im = Image.new('RGBA', (16, 16))
    px = im.load()
    R = HELD_REGIONS
    def fill(name, f):
        u, v, w, h = R[name]
        for y in range(h):
            for x in range(w): px[u + x, v + y] = f(x, y, w, h) + (255,)
    fill('post_side', lambda x, y, w, h: post_side(x, y, w))
    fill('post_end', lambda x, y, w, h: WOOD[2 + (x + y) % 2])
    fill('collar_side', lambda x, y, w, h: DARKWOOD[3 if y == 0 else 2] if x < w - 1 else DARKWOOD[1])
    fill('collar_end', lambda x, y, w, h: DARKWOOD[2 + (x + y) % 2])
    fill('cup_side', lambda x, y, w, h: cup_side(x, y, w))
    fill('cup_mouth', lambda x, y, w, h: HOLE[0] if 1 < x < 3 and 1 < y < 3 else HOLE[1] if 0 < x < 4 and 0 < y < 4 else CLOTH[4 if x + y < 5 else 3])
    fill('cup_bottom', lambda x, y, w, h: DARKWOOD2[2 + (x * 2 + y) % 3 // 2])
    fill('foot_side', lambda x, y, w, h: TAPE[3 + (x == 0)])
    fill('foot_end', lambda x, y, w, h: TAPE[1])
    return im


def held_model():
    """Upright, centred on x 8 z 8 (cube's spyglass preset): taped foot, post, collar, the cup on top."""
    R = HELD_REGIONS
    def uv(name):
        u, v, w, h = R[name]
        return [u, v, u + w, v + h]
    def el(fr, to, side, end_top, end_bottom):
        faces = {d: {'uv': uv(side), 'texture': '#0'} for d in ('north', 'south', 'east', 'west')}
        faces['up'] = {'uv': uv(end_top), 'texture': '#0'}
        faces['down'] = {'uv': uv(end_bottom), 'texture': '#0'}
        return {'from': fr, 'to': to, 'faces': faces}
    return {
        'textures': {'0': 'backrooms:item/peg_leg_held', 'particle': 'backrooms:item/peg_leg_held'},
        'elements': [
            el([7, 0, 7], [9, 1, 9], 'foot_side', 'foot_end', 'foot_end'),
            el([7, 1, 7], [9, 9, 9], 'post_side', 'post_end', 'post_end'),
            el([6.5, 9, 6.5], [9.5, 11, 9.5], 'collar_side', 'collar_end', 'collar_end'),
            el([5.5, 11, 5.5], [10.5, 16, 10.5], 'cup_side', 'cup_mouth', 'cup_bottom'),
        ],
    }


if __name__ == '__main__':
    os.makedirs(f'{TEX}/item', exist_ok=True)
    os.makedirs(f'{TEX}/entity/health', exist_ok=True)
    sprite().save(f'{TEX}/item/peg_leg.png')
    held_texture().save(f'{TEX}/item/peg_leg_held.png')
    model_texture().save(f'{TEX}/entity/health/peg_leg.png')
    import json
    with open(os.path.join(ROOT, 'src/main/resources/assets/backrooms/models/item/peg_leg_held.json'), 'w') as f:
        json.dump(held_model(), f, indent=2)
        f.write('\n')
    print('ok')
