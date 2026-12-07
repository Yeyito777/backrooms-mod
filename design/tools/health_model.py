"""Treatments and blood drawn on the player model (HEALTH.md: "Treatments show on the body").

One 64x64 overlay per (part, kind), in the player skin's UV layout, painted on both the base layer and the outer layer
(sleeve / trousers / jacket / hat) so it sits on top of clothes. The game draws the player model again with each
overlay that applies (client HealthLayer). Usage: python3 design/tools/health_model.py OUT_DIR
"""
import os, random, sys
from PIL import Image

# box UV origins (u, v) and box size (w, h, d) per part: base layer, outer layer
PARTS = {
    'head': ((0, 0), (32, 0), (8, 8, 8)),
    'torso': ((16, 16), (16, 32), (8, 12, 4)),
    'right_arm': ((40, 16), (40, 32), (4, 12, 4)),
    'left_arm': ((32, 48), (48, 48), (4, 12, 4)),
    'right_leg': ((0, 16), (0, 32), (4, 12, 4)),
    'left_leg': ((16, 48), (0, 48), (4, 12, 4)),
}
CREAM, CREAM_D, CREAM_L = (230, 224, 204), (176, 168, 146), (246, 242, 230)
WOOD, WOOD_D = (160, 112, 64), (104, 70, 38)
STRAP, STRAP_D, BUCKLE = (44, 44, 48), (24, 24, 26), (210, 44, 40)
BLOOD, BLOOD_D = (150, 14, 16), (96, 6, 8)

def side(u, v, w, h, d, x, y):
    """Pixel of the box's side band: x runs round the box (0..2w+2d), y down the part (0..h)."""
    return u + x, v + d + y

def faces(w, d):
    """(start, width) of right, front, left, back faces along the side band."""
    return {'right': (0, d), 'front': (d, w), 'left': (d + w, d), 'back': (2 * d + w, w)}

def paint(im, part, kind):
    (bu, bv), (ou, ov), (w, h, d) = PARTS[part]
    px = im.load()
    rnd = random.Random(sum(map(ord, part + kind)))
    for (u, v) in ((bu, bv), (ou, ov)):
        around = 2 * (w + d)
        if kind == 'dressing':
            rows = {'head': range(1, 4), 'torso': range(4, 9)}.get(part, range(4, 10) if 'arm' in part else range(3, 9))
            for y in rows:
                for x in range(around):
                    c = CREAM_D if (x + y) % 4 == 0 else CREAM_L if y == rows[0] else CREAM
                    px[side(u, v, w, h, d, x, y)] = c + (255,)
        elif kind == 'splint':
            f = faces(w, d)
            for name in ('front', 'back'):
                s, fw = f[name]
                for y in range(1, h - 1):
                    for x in (s, s + fw - 1):
                        px[side(u, v, w, h, d, x, y)] = (WOOD_D if x == s else WOOD) + (255,)
            for y in (3, h - 4):
                for x in range(around):
                    px[side(u, v, w, h, d, x, y)] = CREAM_D + (255,)
        elif kind == 'tourniquet':
            for y in (1, 2):
                for x in range(around):
                    px[side(u, v, w, h, d, x, y)] = (STRAP if y == 1 else STRAP_D) + (255,)
            s, fw = faces(w, d)['front']
            px[side(u, v, w, h, d, s + fw // 2, 1)] = BUCKLE + (255,)
            px[side(u, v, w, h, d, s + fw // 2, 2)] = BUCKLE + (255,)
            px[side(u, v, w, h, d, s + fw // 2, 0)] = (90, 90, 96, 255)
        elif kind == 'blood':
            n = 22 if part in ('torso', 'head') else 14
            for _ in range(n):
                x, y = rnd.randrange(around), rnd.randrange(h // 3, h)
                if part == 'head': x, y = rnd.randrange(d, d + w + 2), rnd.randrange(0, h)
                px[side(u, v, w, h, d, x, y)] = (BLOOD if rnd.random() < 0.7 else BLOOD_D) + (255,)
                if y + 1 < h and rnd.random() < 0.6: px[side(u, v, w, h, d, x, y + 1)] = BLOOD_D + (255,)
            if kind == 'blood' and (u, v) == (ou, ov): break

def main(out):
    os.makedirs(out, exist_ok=True)
    for part in PARTS:
        for kind in ('dressing', 'splint', 'tourniquet', 'blood'):
            if kind in ('splint', 'tourniquet') and part in ('head', 'torso'): continue
            im = Image.new('RGBA', (64, 64)); paint(im, part, kind)
            im.save(f'{out}/{part}_{kind}.png')

if __name__ == '__main__':
    main(sys.argv[1] if len(sys.argv) > 1 else 'src/main/resources/assets/backrooms/textures/entity/health')
    print('ok')
