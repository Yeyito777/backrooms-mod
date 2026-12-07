#!/usr/bin/env python3
"""Paint the Dangler texture from `cube entity faces backrooms:dangler` (run with CUBE_SOCKET set).

Writes src/main/resources/assets/backrooms/textures/entity/dangler/dangler.png.
Skin: one pale grey-cream ramp (a little cooler than the ceiling tiles, so the arms separate from them);
body: a near-black brown ramp a step lighter than the plenum, so it reads as a shape in the hole.
"""
import json
import os
import subprocess
from collections import defaultdict

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
MODEL = os.path.normpath(os.path.join(HERE, '../../../src/main/resources/assets/backrooms/cube/entity/dangler.json'))
OUT = os.path.normpath(os.path.join(HERE, '../../../src/main/resources/assets/backrooms/textures/entity/dangler/dangler.png'))


def hx(s):
    s = s.lstrip('#')
    return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), 255)


# skin ramp, light -> dark
S_HI, S_BASE, S_MID, S_SHADE, S_DARK, S_TIP = map(hx, ['#e2ddd2', '#cbc5b7', '#b3ac9d', '#978f80', '#776f62', '#5a544b'])
# body ramp
B_HI, B_BASE, B_MID, B_DARK, B_DEEP = map(hx, ['#4a443c', '#38332d', '#2b2723', '#201d1a', '#141210'])
HOLE = hx('#0b0a09')


def faces():
    out = subprocess.run(['cube', 'entity', 'faces', 'backrooms:dangler'], capture_output=True, text=True,
                         check=True).stdout
    f = defaultdict(dict)
    for line in out.splitlines():
        p = line.split()
        if len(p) != 7 or line.startswith('#'):
            continue
        part, cube, face, x, y, w, h = p
        if part.startswith('left_'):
            continue  # mirrored twins share the right side's region
        f[(part, int(cube))][face] = tuple(map(int, (x, y, w, h)))
    return f


def main():
    # the texture size uvpack chose (64x64 since the arms grew for 4-block rooms)
    tw, th = json.load(open(MODEL))['texture_size']
    img = np.zeros((th, tw, 4), np.uint8)
    F = faces()

    def rect(r, col):
        x, y, w, h = r
        img[y:y + h, x:x + w] = col

    def px(r, dx, dy, col):
        x, y, w, h = r
        if 0 <= dx < w and 0 <= dy < h:
            img[y + dy, x + dx] = col

    # ---- arm segments: two columns per face (lit / shaded), a one-pixel knobbly crease at each joint
    # (not a full band, which read as pipe fittings), the back and outer side a step darker
    cols = {'front': (S_HI, S_BASE), 'left': (S_BASE, S_MID), 'right': (S_MID, S_SHADE), 'back': (S_MID, S_SHADE)}
    for seg in ('right_arm_upper', 'right_arm_mid', 'right_arm_lower'):
        fc = F[(seg, 0)]
        for name, (c0, c1) in cols.items():
            x, y, w, h = fc[name]
            img[y:y + h, x] = c0
            img[y:y + h, x + 1] = c1
            img[y + h - 1, x + 1] = S_SHADE if name in ('front', 'left') else S_DARK   # crease
            if seg == 'right_arm_upper':
                img[y:y + 2, x:x + 2] = S_SHADE if name in ('front', 'left') else S_DARK  # shoulder in the dark
        rect(fc['top'], S_BASE)
        rect(fc['bottom'], S_SHADE)
    # a bony knuckle of the wrist-end of the forearm
    x, y, w, h = F[('right_arm_lower', 0)]['front']
    img[y + h - 2, x] = S_BASE

    # ---- palm: front (palm side) lighter in the middle, a dark crease; back of the hand mid with knuckle row
    fc = F[('right_hand', 0)]
    rect(fc['front'], S_BASE)
    x, y, w, h = fc['front']
    img[y, x:x + w] = S_HI
    img[y + 1, x + 1:x + 4] = S_MID           # palm crease
    img[y + h - 1, x:x + w] = S_BASE
    rect(fc['back'], S_MID)
    x, y, w, h = fc['back']
    img[y + h - 1, x:x + w] = S_SHADE         # knuckle row
    img[y + h - 1, x + 1] = S_MID
    img[y + h - 1, x + 3] = S_MID
    for n in ('left', 'right'):
        rect(fc[n], S_MID)
    rect(fc['top'], S_SHADE)
    rect(fc['bottom'], S_SHADE)

    # ---- fingers: long, a joint crease part way, the last two pixels darkening to grey-brown tips
    for i in range(3):
        fc = F[('right_fingers', i)]
        for n in ('front', 'back', 'left', 'right'):
            x, y, w, h = fc[n]
            base = S_BASE if n == 'front' else (S_MID if n in ('left', 'back') else S_SHADE)
            img[y:y + h, x:x + w] = base
            img[y + 2, x] = S_SHADE if n == 'front' else S_DARK     # first knuckle
            img[y + h - 2, x] = S_SHADE
            img[y + h - 1, x] = S_TIP
        rect(fc['top'], S_MID)
        rect(fc['bottom'], S_TIP)
    fc = F[('right_thumb', 0)]
    for n in ('front', 'back', 'left', 'right'):
        x, y, w, h = fc[n]
        img[y:y + h, x:x + w] = S_BASE if n == 'front' else S_MID
        img[y + h - 1, x] = S_TIP
    rect(fc['top'], S_MID)
    rect(fc['bottom'], S_TIP)

    # ---- body: hunched back seen only through the hole; rounded by a lighter top ridge, darker sides
    fc = F[('body', 0)]
    rect(fc['top'], B_MID)
    x, y, w, h = fc['top']
    img[y + 2:y + h - 2, x + 3:x + w - 3] = B_BASE      # spine ridge
    img[y + 3:y + h - 3, x + 5:x + 7] = B_HI
    for n in ('front', 'back', 'left', 'right'):
        rect(fc[n], B_DARK)
        x, y, w, h = fc[n]
        img[y, x:x + w] = B_MID                      # top edge catches what light there is
        img[y + 1, x + 1:x + w - 1] = B_BASE
        img[y + h - 1, x:x + w] = B_DEEP
    # shoulder blades on the front/back
    for n in ('front',):
        x, y, w, h = fc[n]
        img[y + 1, x + 1:x + 3] = B_HI
        img[y + 1, x + w - 3:x + w - 1] = B_HI
    # underside: dark, with the pale shoulder skin where the arms come out at its edges
    rect(fc['bottom'], B_DEEP)
    x, y, w, h = fc['bottom']
    img[y + 2:y + 6, x + 1:x + w - 1] = B_DARK
    for sx in (0, w - 1):
        img[y + 3:y + 6, x + sx] = S_DARK

    # ---- head: hair on top and sides, the face on its underside, looking down through the hole.
    # bottom rect: viewed from above through the head, front (crown) edge at the bottom row.
    fc = F[('head', 0)]
    rect(fc['top'], B_DARK)
    for n in ('front', 'back', 'left', 'right'):
        rect(fc[n], B_MID)
        x, y, w, h = fc[n]
        img[y, x:x + w] = B_BASE
        img[y + h - 1, x:x + w] = B_DARK
    x, y, w, h = fc['back']                          # chin side: a strip of skin at the bottom
    img[y + h - 1, x + 1:x + w - 1] = S_DARK
    x, y, w, h = fc['bottom']
    face = [
        # row 0 = back edge (chin) ... row 5 = front edge (crown)
        'DDSSDD',   # no mouth: a vacant face
        'SSSSSS',
        'SHSSHS',   # tall eye sockets (H) under the brow
        'SHBBHS',
        'DBBBBD',   # brow
        'xxxxxx',   # hairline
    ]
    pal = {'S': S_SHADE, 'B': S_MID, 'D': S_DARK, 'M': S_TIP, 'H': HOLE, 'x': B_MID}
    for j, row in enumerate(face):
        for i, ch in enumerate(row):
            img[y + j, x + i] = pal[ch]

    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    Image.fromarray(img, 'RGBA').save(OUT)
    print(OUT)


if __name__ == '__main__':
    main()
