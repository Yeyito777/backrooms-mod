#!/usr/bin/env python3
"""Level 0 stage for creature renders in cube: a lit office room (floor y 0, walls y 1..3, drop ceiling with
fluorescent lights at y 4, like Level0ChunkGenerator) whose back wall opens on an unlit corridor, plus the
game's Level 0 lighting (no sky, lights at 15, the dimension's fog).

  stage.py setup [ENTITY_LINE ...]     cube commands: load the stage, lighting, fog (pipe into `cube batch`)
  stage.py views PREFIX [NAMES]        cube commands rendering views (default all) to PREFIX-NAME.png

Entity lines are `scene entity X Y Z ID [--yaw D] [--anim A] [--time S]` (Y 1 stands on the carpet; yaw 0
faces the camera). Standard spots: lit 0 1 -5 (5 blocks ahead, under the lights), dim -3 1 -10 (the back of
the room), far 0 1 -20 (the unlit corridor), close 0 1 -2. The player's eye is at 0, 2.12, 0 (feet on the
carpet at y 0.5, eye height 1.62), fov 70, like the game's default view.

Example:
  python3 stage.py setup "scene entity 0 1 -5 backrooms:stalker" | cube batch
  python3 stage.py views /tmp/stalker | cube batch
"""
import sys

B = 'backrooms:'


def scene():
    L = []

    def fill(a, b, c, d, e, f, blk, light=None):
        L.append(f'fill {a} {b} {c} {d} {e} {f} block {blk}' + (f' --light {light}' if light else ''))

    def add(x, y, z, blk, light=None):
        L.append(f'add {x} {y} {z} block {blk}' + (f' --light {light}' if light else ''))

    def wall(x1, z1, x2, z2):
        fill(x1, 1, z1, x2, 1, z2, B + 'wallpaper_baseboard')
        fill(x1, 2, z1, x2, 3, z2, B + 'wallpaper')

    # the room: x -6..6, z -12..2; its back wall opens on a corridor x -1..1, z -14..-27
    fill(-8, 0, -28, 8, 0, 3, B + 'moist_carpet')
    fill(-8, 4, -28, 8, 4, 3, B + 'ceiling_tile')
    wall(-7, -13, -7, 3); wall(7, -13, 7, 3)
    wall(-7, -13, -2, -13); wall(2, -13, 7, -13)
    wall(-2, -28, -2, -14); wall(2, -28, 2, -14); wall(-2, -28, 2, -28)
    wall(-7, 3, 7, 3)
    wall(-4, -9, -4, -9); wall(4, -9, 4, -9)          # pillars
    for x, z in ((3, -4), (-5, -7), (5, -10), (-3, -2)):
        add(x, 0, z, B + 'moist_carpet_puddle')
    fill(-1, 0, -16, 1, 0, -19, B + 'wet_carpet')
    for x, z in ((-3, -1), (3, -1), (-3, -6), (3, -6), (0, 2)):
        add(x, 4, z, B + 'fluorescent_light', 15)
    return L


def setup(entities):
    out = ['scene clear']
    out += ['scene ' + l for l in scene()]
    out += [e if e.startswith('scene ') else 'scene ' + e for e in entities]
    out += ['show scene', 'grid off', 'bg #000000', 'light on', 'light sky 0', 'light gamma 0.5',
            'light fog #6e6438 12 72', 'camera fov 70']
    return out


VIEWS = {
    'lit': ('0 2.12 0', '0 1.6 -5'),        # 5 blocks ahead, under the lights
    'dim': ('0 2.12 0', '-3 1.5 -10'),      # the back of the room
    'far': ('0 2.12 0', '0 1.4 -20'),       # down the unlit corridor
    'close': ('0.6 2.12 0.5', '0 1.7 -2'),
    'side': ('-5 2.12 -3', '0 1.4 -5'),     # the lit spot from the side of the room
}


def views(prefix, names=None):
    out = []
    for name, (pos, look) in VIEWS.items():
        if names and name not in names:
            continue
        out += [f'camera pos {pos}', f'camera lookat {look}', f'render {prefix}-{name}.png 960 540']
    return out


if __name__ == '__main__':
    if len(sys.argv) < 2 or sys.argv[1] not in ('setup', 'views'):
        print(__doc__)
        sys.exit(2)
    if sys.argv[1] == 'setup':
        print('\n'.join(setup(sys.argv[2:])))
    else:
        print('\n'.join(views(sys.argv[2] if len(sys.argv) > 2 else '/tmp/stage', sys.argv[3].split(',') if len(sys.argv) > 3 else None)))
