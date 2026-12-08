"""Noclip Compass needle frames: the batch-C sprite's face with the needle taken out, then 32 needle angles drawn the
way vanilla's compass frames run (frame 16 points ahead/up, 24 right, 0 down, 8 left). Writes
textures/item/noclip_compass_NN.png, models/item/noclip_compass_NN.json and items/noclip_compass.json.

Usage: python3 design/items/src/curios/compass.py [sheet.png]
"""
import json
import math
import os
import sys

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))))
ASSETS = os.path.join(ROOT, 'src/main/resources/assets/backrooms')
BASE = os.path.join(ASSETS, 'textures/item/noclip_compass.png')

RED, RED_DARK = (0xff, 0x14, 0x14, 255), (0xb8, 0x0f, 0x0f, 255)
TAIL, TAIL_DARK = (0xe8, 0xe0, 0xf0, 255), (0xb8, 0xa8, 0xd0, 255)
PIN = (0xb8, 0xa8, 0xd0, 255)
P_DARK, GLOW, GLOW_HI = (0x2a, 0x1d, 0x40, 255), (0x56, 0x3b, 0x86, 255), (0x76, 0x56, 0xb0, 255)
PIVOT = (8, 7)
FACE = {(0x2a, 0x1d, 0x40), (0x3b, 0x29, 0x59), (0x56, 0x3b, 0x86), (0x76, 0x56, 0xb0), (0xa8, 0x8a, 0xde)}


def face():
    """The sprite with the needle painted out, and the set of glass pixels a needle may cover."""
    im = Image.open(BASE).convert('RGBA')
    # the batch-C needle: red up from the pivot, pale tail down-left
    fill = {(8, 5): P_DARK, (8, 6): GLOW_HI, (7, 8): GLOW, (6, 9): P_DARK}
    for p, c in fill.items():
        im.putpixel(p, c)
    glass = {(x, y) for y in range(16) for x in range(16) if im.getpixel((x, y))[:3] in FACE}
    glass |= {PIVOT}
    return im, glass


def line(angle, length):
    """Pixels along a ray from the pivot: the face is seen at a tilt, so up/down runs shorter than left/right."""
    dx, dy = math.sin(angle), -math.cos(angle)
    cx, cy = PIVOT[0] + 0.5, PIVOT[1] + 0.5
    out = []
    for i in range(1, 40):
        t = i / 40 * length
        p = (math.floor(cx + dx * t * 1.25), math.floor(cy + dy * t * 0.8))
        if p != PIVOT and p not in out:
            out.append(p)
    return out


def frame(k, base, glass):
    im = base.copy()
    angle = 2 * math.pi * (k - 16) / 32
    tail = line(angle + math.pi, 2.2)
    for i, p in enumerate(tail):
        if p in glass:
            im.putpixel(p, TAIL_DARK if i else TAIL)
    red = line(angle, 3.3)
    for i, p in enumerate(red):
        if p in glass:
            im.putpixel(p, RED if i == len(red) - 1 else RED_DARK)
    im.putpixel(PIVOT, PIN)
    return im


def main():
    base, glass = face()
    frames = [frame(k, base, glass) for k in range(32)]
    for k, im in enumerate(frames):
        name = 'noclip_compass_%02d' % k
        im.save(os.path.join(ASSETS, 'textures/item', name + '.png'))
        with open(os.path.join(ASSETS, 'models/item', name + '.json'), 'w') as f:
            json.dump({'parent': 'minecraft:item/generated', 'textures': {'layer0': 'backrooms:item/' + name}}, f, indent=2)
            f.write('\n')

    def dial(target):
        entries = [{'model': {'type': 'minecraft:model', 'model': 'backrooms:item/noclip_compass_16'}, 'threshold': 0.0}]
        for i in range(1, 32):
            entries.append({'model': {'type': 'minecraft:model', 'model': 'backrooms:item/noclip_compass_%02d' % ((16 + i) % 32)},
                            'threshold': i - 0.5})
        entries.append({'model': {'type': 'minecraft:model', 'model': 'backrooms:item/noclip_compass_16'}, 'threshold': 31.5})
        return {'type': 'minecraft:range_dispatch', 'property': 'minecraft:compass', 'scale': 32.0, 'target': target, 'entries': entries}

    # a target (the nearest way out) -> point at it; none (no known exit on this level) -> the needle spins
    item = {'model': {'type': 'minecraft:condition', 'property': 'minecraft:has_component', 'component': 'minecraft:lodestone_tracker',
                      'on_true': dial('lodestone'), 'on_false': dial('none')}}
    with open(os.path.join(ASSETS, 'items/noclip_compass.json'), 'w') as f:
        json.dump(item, f, indent=2)
        f.write('\n')
    if len(sys.argv) > 1:
        sheet = Image.new('RGBA', (8 * 17 * 6, 4 * 17 * 6), (40, 40, 40, 255))
        for k, im in enumerate(frames):
            sheet.paste(im.resize((96, 96), Image.NEAREST), ((k % 8) * 102, (k // 8) * 102))
        sheet.save(sys.argv[1])


if __name__ == '__main__':
    main()
