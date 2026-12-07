#!/usr/bin/env python3
"""Paint backrooms:entity/sop/sop from `cube entity faces backrooms:sop` (needs CUBE_SOCKET's server).

The rug's 9 panels share one 24x24 top picture (world x -12..12, z -12..12 in the rest pose), so the patch
reads as one piece of soaked carpet: wet_carpet's dark browns in the middle, moist_carpet's tans at the rim,
a ragged outline (cutout) like a soak's edge. Underside, limbs and face: a pale wet grey ramp, dark drips.
"""
import os, random, subprocess, sys
from PIL import Image

ROOT = '/home/yeyito/Workspace/active-development/backrooms-creatures/src/main/resources/assets/backrooms/textures/entity/sop'
W, H = 128, 64
random.seed(31)


def hexc(s, a=255):
    return (int(s[1:3], 16), int(s[3:5], 16), int(s[5:7], 16), a)


# carpet ramp, wettest first (wet_carpet + moist_carpet colours)
CARPET = [hexc(c) for c in ('#4e462f', '#595036', '#604e2c', '#645b3e', '#6e5a33', '#706646', '#7a6439', '#846d3f',
                            '#8c7543', '#957d49', '#9c844e')]
GREY = [hexc(c) for c in ('#5d5f59', '#7b7d75', '#93958c', '#a8a99f', '#babbb1')]
DRIP = hexc('#3a3b35')
MOUTH = hexc('#1d1d1a')
CLEAR = (0, 0, 0, 0)
BACKING = hexc('#45402c')    # wet backing at the cut edge

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_model import RUG as PANELS  # noqa: E402


def faces():
    out = subprocess.run(['cube', 'entity', 'faces', 'backrooms:sop'], capture_output=True, text=True, check=True).stdout
    F = {}
    for line in out.splitlines():
        p = line.split()
        if len(p) == 7 and p[1].isdigit():
            F[(p[0], p[2])] = tuple(int(v) for v in p[3:])
    return F


# ---- the rug's top picture: rug[(x, z)] for x, z in -12..11 -------------------------------------------------
def rug_picture():
    solid = {(x, z): any(x0 <= x < x1 and z0 <= z < z1 for x0, x1, z0, z1 in PANELS.values())
             for x in range(-12, 12) for z in range(-12, 12)}
    # wetness: a field of clumps; darkest in the middle, rim towards moist tans
    blobs = [(random.uniform(-10, 10), random.uniform(-10, 10), random.uniform(2.0, 4.5), random.uniform(-1.4, 1.4))
             for _ in range(22)]
    pic = {}
    for x in range(-12, 12):
        for z in range(-12, 12):
            if not solid[(x, z)]:
                pic[(x, z)] = CLEAR
                continue
            r = max(abs(x + 0.5), abs(z + 0.5)) / 12.0
            v = 3.4 + 6.5 * r ** 2.0
            for bx, bz, br, bs in blobs:
                d2 = ((x + 0.5 - bx) ** 2 + (z + 0.5 - bz) ** 2) / (br * br)
                if d2 < 1:
                    v += 2.2 * bs * (1 - d2)
            # rim: any clear neighbour -> lighter (the soak fading out)
            if any(not solid.get((x + dx, z + dz), False) for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                v += 1.5
            k = max(0, min(len(CARPET) - 1, int(round(v))))
            pic[(x, z)] = CARPET[k]
    # two sparse wet glints, nothing more
    for g in ((-3, 1),):
        if pic[g][3]:
            pic[g] = hexc('#8a8362')
    return pic, solid


def put(img, rect, fn):
    x0, y0, w, h = rect
    for j in range(h):
        for i in range(w):
            img.putpixel((x0 + i, y0 + j), fn(i, j, w, h))


def main():
    F = faces()
    img = Image.new('RGBA', (W, H), CLEAR)
    pic, solid = rug_picture()

    # top + bottom: rect column i -> x (creature's left at the rect's right), row j -> z (back edge on top)
    for name, (x0, x1, z0, z1) in PANELS.items():
        def at(i, j, w, h, x0=x0, z1=z1):
            return x0 + i, z1 - 1 - j
        put(img, F[(name, 'top')], lambda i, j, w, h: pic[at(i, j, w, h)])

        def under(i, j, w, h):
            x, z = at(i, j, w, h)
            if not solid[(x, z)]:
                return CLEAR
            # near the outline the backing is wet brown, so a bite's inside reads as a crevice in the pile
            if any(not solid.get((x + dx, z + dz), False) for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                return BACKING
            # pale wet grey; darker towards the rim and in seams, dark drips
            r = max(abs(x + 0.5), abs(z + 0.5)) / 12.0
            k = 4 if r < 0.35 else 3 if r < 0.7 else 2
            if (x * 7 + z * 13) % 23 == 0:
                k -= 1
            if (x, z) in ((-4, -2), (-4, -1), (5, 3), (2, -8), (2, -7), (-9, 6), (8, -3), (8, -2), (8, -1)):
                return DRIP
            return GREY[max(0, k)]
        put(img, F[(name, 'bottom')], under)

        # 1 px edges: dark pile edge; clear where the outline is bitten
        for side in ('front', 'back', 'left', 'right'):
            def edge(i, j, w, h, side=side, x0=x0, x1=x1, z0=z0, z1=z1):
                # seen from outside, upright: front face runs right->left in x as seen, etc.
                if side == 'front':         # seen from the front: creature's left (+x) on the right
                    p = (x0 + i, z0)
                elif side == 'back':
                    p = (x1 - 1 - i, z1 - 1)
                elif side == 'left':        # seen from its left: its front on the viewer's left
                    p = (x1 - 1, z0 + i)
                else:
                    p = (x0, z1 - 1 - i)
                if not solid.get(p, False):
                    return CLEAR
                c = pic[p]
                k = CARPET.index(c) if c in CARPET else 4
                return CARPET[k] if j == 0 else CARPET[max(0, k - 1)]   # pile, then the wetter backing
            put(img, F[(name, side)], edge)

    # face plate: pale, a low dark mouth. Hanging, its bottom face points forward with the hinge on top;
    # in the rect the hinge is the last row.
    def face_px(i, j, w, h):
        jj = h - 1 - j            # 0 = hinge (top when hanging)
        if jj == 0:
            return GREY[0]
        if (jj == 3 and 1 <= i <= 4) or (jj == 4 and i in (1, 3, 4)):
            return MOUTH          # a low, uneven slit of a mouth at the bottom edge; no eyes
        if jj == 2 and 1 <= i <= 4:
            return GREY[2]
        return GREY[2] if i in (0, w - 1) else GREY[3]
    put(img, F[('face', 'bottom')], face_px)
    for side in ('top', 'front', 'back', 'left', 'right'):
        put(img, F[('face', side)], lambda i, j, w, h: GREY[1])

    # limbs: pale grey, darker at the knee and the wet foot, a drip or two
    for side in ('left', 'right'):
        for leg in ('front', 'middle', 'back'):
            for seg in ('upper', 'lower'):
                part = f'{side}_{leg}_{seg}'
                for fn in ('top', 'bottom', 'front', 'back', 'left', 'right'):
                    rect = F[(part, fn)]
                    x0, y0, w, h = rect
                    # d = distance from the joint nearest the body (hip for upper, knee for lower). Left legs
                    # run along +x from that joint, right legs along -x; the back face reads reversed in x.
                    def limb(i, j, w, h, seg=seg, fn=fn, side=side, part=part, leg=leg):
                        n = max(w, h)
                        if n == 1:
                            return GREY[2] if seg == 'upper' else GREY[0]   # the hip end / the foot sole
                        t = i if w >= h else j
                        along_x = t if fn != 'back' else n - 1 - t
                        d = along_x if side == 'left' else n - 1 - along_x
                        lit = GREY[4] if fn == 'top' else GREY[3]
                        if seg == 'upper':
                            return GREY[2] if d == n - 1 else lit           # knee joint a shade darker
                        if d == 0:
                            return GREY[2]                                  # knee
                        if d >= n - 3:
                            return GREY[1] if d < n - 1 else GREY[0]        # the wet foot
                        if fn == 'front' and leg != 'middle' and d == 5 + len(part) % 4:
                            return DRIP
                        return lit
                    put(img, rect, limb)

    os.makedirs(ROOT, exist_ok=True)
    img.save(os.path.join(ROOT, 'sop.png'))
    print('wrote', os.path.join(ROOT, 'sop.png'))


if __name__ == '__main__':
    main()
