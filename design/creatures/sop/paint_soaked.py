#!/usr/bin/env python3
"""Paint backrooms:entity/sop/sop_soaked, the Sop's look while it lies on soaked carpet.

The same sheet as sop.png (underside, legs, face unchanged), but the rug's top is wet_carpet's own top texture at
the floor's scale (1 texel = 1 px), and the rug's 2 px edges take wet_carpet_side's colours: on a soaked patch it
is the floor, slightly raised. The renderer picks this sheet when the block under the Sop is wet_carpet and sop.png
(a wet patch with moist tan rim) elsewhere. The floor block has random 90° turns, so the pattern can't line up
texel for texel; matching its colours and grain is what hides it.

Needs a cube server on $CUBE_SOCKET (`cube entity faces`). Run from anywhere:  python3 paint_soaked.py [GAIN]
GAIN (default 1.0) scales the colours, to make up for entity vs block shading if the game shows a difference.
"""
import os
import subprocess
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(os.path.dirname(os.path.dirname(HERE)))
TEX = os.path.join(REPO, 'src/main/resources/assets/backrooms/textures')
sys.path.insert(0, HERE)
from gen_model import RUG as PANELS  # noqa: E402

EDGE_LIFT = 1.4
CUBE = os.environ.get('CUBE', os.path.expanduser('~/Workspace/exocortex/helper-tools/cube/cube'))


def faces():
    out = subprocess.run([CUBE, 'entity', 'faces', 'backrooms:sop'], capture_output=True, text=True, check=True).stdout
    F = {}
    for line in out.splitlines():
        p = line.split()
        if len(p) == 7 and p[1].isdigit():
            F[(p[0], p[2])] = tuple(int(v) for v in p[3:])
    return F


def main():
    gain = float(sys.argv[1]) if len(sys.argv) > 1 else 1.0
    F = faces()
    img = Image.open(os.path.join(TEX, 'entity/sop/sop.png')).convert('RGBA')
    top = Image.open(os.path.join(TEX, 'block/wet_carpet.png')).convert('RGBA').crop((0, 0, 16, 16))
    side = Image.open(os.path.join(TEX, 'block/wet_carpet_side.png')).convert('RGBA')

    def g(c, k=1.0):
        return tuple(min(255, round(v * gain * k)) for v in c[:3]) + (255,)

    def floor_px(x, z):
        # model x -> world x, model z -> world -z at yaw 0
        return g(top.getpixel((x % 16, (-z - 1) % 16)))

    for name, (x0, x1, z0, z1) in PANELS.items():
        fx, fy, w, h = F[(name, 'top')]
        for j in range(h):
            for i in range(w):
                img.putpixel((fx + i, fy + j), floor_px(x0 + i, z1 - 1 - j))
        # edges: the top row is pile (the floor's own colour at that spot), below it the side's wet backing
        for s in ('front', 'back', 'left', 'right'):
            ex, ey, w, h = F[(name, s)]
            for j in range(h):
                for i in range(w):
                    if j == 0:
                        c = side.getpixel(((ex + i) % 16, 0))
                    else:
                        c = side.getpixel(((ex + i) % 16, 1 + (ey + i) % 3))
                    # the game shades an entity's sides darker than the floor's top: lift them so the rim doesn't outline it
                    img.putpixel((ex + i, ey + j), g(c, EDGE_LIFT))
    out = os.path.join(TEX, 'entity/sop/sop_soaked.png')
    img.save(out)
    print('wrote', out)


if __name__ == '__main__':
    main()
