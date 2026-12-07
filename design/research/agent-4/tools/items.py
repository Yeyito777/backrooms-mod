#!/usr/bin/env python3
"""Inventory-style item icons: each block's item model seen through its 'gui' display rotation, like the hotbar."""
import os, sys, json, math
import numpy as np
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from render import Camera, render, Assets, World, rot_matrix
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../previews')
NAMES = ['wallpaper', 'wallpaper_baseboard', 'moist_carpet', 'moist_carpet_puddle', 'wet_carpet', 'ceiling_tile',
         'fluorescent_light', 'level2_concrete', 'pipe', 'pipe_valve', 'pressure_gauge']
assets = Assets()
tiles = []
for n in NAMES:
    w = World()
    if n == 'pipe':
        w.set((0, 0, 0), 'backrooms:pipe', up='joint', down='joint', north='none', south='none', east='none',
              west='none', fitting='false', leaking='false')
    elif n in ('pipe_valve', 'pressure_gauge'):
        w.set((0, 0, 0), 'backrooms:' + n, axis='x', facing='north')
    elif n == 'fluorescent_light':
        w.set((0, 0, 0), 'backrooms:' + n, axis='x')
    else:
        w.set((0, 0, 0), 'backrooms:' + n)
    rx = -30 if n == 'fluorescent_light' else 30
    # gui transform rotates the model by x=rx then y=225 and looks from +z; move the camera the inverse way
    M = rot_matrix('x', rx) @ rot_matrix('y', 225)
    d = M.T @ np.array([0, 0, 1.0])
    d = np.array([d[0], d[1], d[2]])
    pos = np.array([0.5, 0.5, 0.5]) + d * 6
    cam = Camera.look_at(pos, (0.5, 0.5, 0.5), fov=14, w=200, h=200)
    img = render(w, cam, assets, sky=True, bg=(139, 139, 139))
    tiles.append(Image.fromarray(img))
sheet = Image.new('RGB', (200 * 6, 200 * 2), (139, 139, 139))
for i, t in enumerate(tiles):
    sheet.paste(t, ((i % 6) * 200, (i // 6) * 200))
sheet.save(os.path.join(OUT, sys.argv[1] + '_items.png'))
