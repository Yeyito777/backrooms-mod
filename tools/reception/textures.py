"""Textures for the reception (Level 0's mythical place): lobby floor tile, glass front door, the daylight outside.

python3 tools/reception/textures.py  (writes into src/main/resources/assets/backrooms/textures/block/)
"""
import os
import random
from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), "../../src/main/resources/assets/backrooms/textures/block")


def lobby_tile():
    r = random.Random(7)
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            v = r.randint(-6, 6)
            c = (214 + v, 204 + v, 182 + v)
            if r.random() < 0.08:   # terrazzo chips
                c = r.choice([(170, 158, 136), (236, 230, 214), (186, 172, 150), (150, 140, 128)])
            if x == 15 or y == 15:
                c = (168, 156, 134)
            elif x == 0 or y == 0:
                c = (226, 218, 198)
            im.putpixel((x, y), c + (255,))
    im.save(os.path.join(OUT, "lobby_tile.png"))


def door(top):
    im = Image.new("RGBA", (16, 16))
    frame, edge, glass = (92, 86, 78), (120, 114, 104), (226, 236, 236)
    for y in range(16):
        for x in range(16):
            if x < 2 or x > 13 or (top and y < 2) or (not top and y > 13):
                c = frame if (x in (0, 15) or y in (0, 15)) else edge
            else:
                # pale glass with a soft diagonal sheen
                d = (x + (y if top else y + 16)) % 11
                c = (242, 248, 248) if d in (0, 1) else glass
            im.putpixel((x, y), c + (255,))
    if not top:   # push bar
        for x in range(3, 13):
            im.putpixel((x, 2), (150, 144, 134, 255))
            im.putpixel((x, 3), (110, 104, 96, 255))
    im.save(os.path.join(OUT, "front_door_top.png" if top else "front_door_bottom.png"))


def daylight():
    r = random.Random(3)
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            v = r.randint(0, 3)
            im.putpixel((x, y), (255 - v, 255 - v, 250 - v, 255))
    im.save(os.path.join(OUT, "outside_light.png"))


if __name__ == "__main__":
    lobby_tile()
    door(True)
    door(False)
    daylight()
