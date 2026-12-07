#!/usr/bin/env python3
"""Renders animated-texture close-ups to GIFs (one frame per game tick range) in ../previews."""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from render import Camera, render, Assets
from scene import Builder
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../previews')
B = 'backrooms:'
assets = Assets()


def gif(name, world, cam, ticks, sky, ms=50, scale=1):
    frames = []
    for t in ticks:
        img = render(world, cam, assets, tick=t, sky=sky, bg=(120, 167, 255) if sky else (10, 10, 12))
        im = Image.fromarray(img)
        if scale != 1:
            im = im.resize((im.width // scale, im.height // scale), Image.NEAREST)
        frames.append(im)
    frames[0].save(os.path.join(OUT, name + '.gif'), save_all=True, append_images=frames[1:], duration=ms, loop=0)
    frames[len(frames) // 2].save(os.path.join(OUT, name + '_mid.png'))
    print(name, len(frames))


which = sys.argv[1:] or ['puddle', 'flicker', 'drip']
if 'puddle' in which:
    b = Builder(superflat=False)
    b.fill((0, -1, 0), (4, -1, 3), B + 'moist_carpet')
    b.set((1, -1, 1), B + 'moist_carpet_puddle')
    b.fill((3, -1, 1), (4, -1, 2), B + 'wet_carpet')
    b.fill((0, 3, 0), (4, 3, 3), B + 'ceiling_tile')
    b.set((2, 3, 1), B + 'fluorescent_light', axis='x')
    w = b.done()
    gif('anim_puddle', w, Camera.look_at((2.5, 1.3, 3.6), (2.4, -0.4, 1.4), w=640, h=360), range(0, 64, 2), False, 100)
if 'flicker' in which:
    b = Builder(superflat=False)
    b.fill((0, 3, 0), (10, 3, 4), B + 'ceiling_tile')
    for x in (2, 4, 8):  # these positions pick variants a, b, c in the preview renderer's variant hash
        b.set((x, 3, 2), B + 'fluorescent_light', axis='x')
    b.fill((0, -1, 0), (10, -1, 4), B + 'moist_carpet')
    b.fill((0, 0, -1), (10, 2, -1), B + 'wallpaper')
    w = b.done()
    gif('anim_flicker', w, Camera.look_at((5.5, 0.6, 5.2), (5.5, 2.8, 1.4), w=640, h=360),
        list(range(56, 82)) + list(range(136, 162)), False, 50)
if 'drip' in which:
    b = Builder(superflat=False)
    b.fill((0, -1, -1), (4, 4, -1), B + 'level2_concrete')
    b.fill((0, -1, 0), (4, -1, 3), B + 'level2_concrete')
    b.fill((0, 2, 0), (4, 2, 0), B + 'pipe')
    b.set((2, 2, 0), B + 'pipe', leaking='true')
    b.set((3, 3, 1), B + 'fluorescent_light', axis='x')
    w = b.done()
    gif('anim_drip', w, Camera.look_at((3.6, 1.9, 1.6), (3.0, 1.95, 0.5), w=640, h=360), range(0, 150, 3), False, 150)
