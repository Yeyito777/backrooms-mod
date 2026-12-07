#!/usr/bin/env python3
"""Close-up 'studio' arrangements for checking geometry and texture scale: python3 studio.py TAG [names...]"""
import os, sys, time
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from render import Camera, render, save, Assets
from scene import Builder

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../previews')
B = 'backrooms:'


def pipes():
    b = Builder(extent=(-4, 12, -4, 10))
    b.fill((0, -1, 0), (8, 5, 0), B + 'level2_concrete')        # back wall
    b.fill((0, -1, 1), (8, -1, 5), B + 'level2_concrete')       # floor
    b.fill((0, 4, 1), (8, 4, 1), B + 'pipe')                    # run along the wall top, into nothing at ends
    b.fill((4, 0, 1), (4, 3, 1), B + 'pipe')                    # drop to the floor (tee above)
    b.set((2, 4, 1), B + 'pipe_valve', axis='x', facing='south')
    b.set((6, 4, 1), B + 'pressure_gauge', axis='x', facing='south')
    b.set((7, 4, 1), B + 'pipe', leaking='true')
    b.fill((1, 1, 1), (1, 1, 3), B + 'pipe')                    # stub out of the wall, elbow, up
    b.fill((1, 2, 3), (1, 3, 3), B + 'pipe')
    b.set((6, 1, 1), B + 'pipe_valve', axis='y', facing='south')
    b.fill((6, 0, 1), (6, 0, 1), B + 'pipe')
    b.fill((6, 2, 1), (6, 2, 1), B + 'pipe')
    return b.done(), [('pipes_wall', (4.5, 2.6, 7.2), 180, 8), ('pipes_tee', (5.6, 3.3, 3.2), 160, 18),
                      ('pipes_elbow', (2.9, 2.0, 4.6), 140, 10)]


def fixture():
    b = Builder(superflat=False)
    b.fill((0, 3, 0), (6, 3, 6), B + 'ceiling_tile')
    b.set((3, 3, 3), B + 'fluorescent_light', axis='x')
    b.set((1, 3, 3), B + 'fluorescent_light', axis='z')
    b.fill((0, -1, 0), (6, -1, 6), B + 'moist_carpet')
    return b.done(), [('fixture_up', (3.5, 1.0, 5.6), 180, -50), ('fixture_under', (3.0, 2.1, 3.9), 200, -75)]


def blocks():
    b = Builder(extent=(-6, 10, -6, 8))
    row = [B + 'wallpaper', 'smooth_sandstone', B + 'wallpaper_baseboard', 'cut_sandstone', B + 'level2_concrete',
           'stone', B + 'ceiling_tile', 'iron_block']
    for i, blk in enumerate(row):
        b.set((i, 0, 0), blk)
    row2 = [B + 'moist_carpet', 'yellow_wool', B + 'moist_carpet_puddle', 'packed_mud', B + 'wet_carpet', 'brown_wool']
    for i, blk in enumerate(row2):
        b.set((i, 0, 2), blk)
    return b.done(), [('blocks_close', (3.5, 2.4, 5.8), 180, 22)]


SETS = {'pipes': pipes, 'fixture': fixture, 'blocks': blocks}
if __name__ == '__main__':
    tag = sys.argv[1]
    names = sys.argv[2:] or list(SETS)
    assets = Assets()
    for n in names:
        w, views = SETS[n]()
        for (vn, pos, yaw, pitch) in views:
            t = time.time()
            sky = n != 'fixture'
            img = render(w, Camera(pos, yaw, pitch), assets, sky=sky, bg=(120, 167, 255) if sky else (10, 10, 12))
            save(img, os.path.join(OUT, f'{tag}_{vn}.png'))
            print(vn, round(time.time() - t, 1))
