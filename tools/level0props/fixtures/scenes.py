#!/usr/bin/env python3
"""Scenes the fixtures were judged in, rendered with the lane's cube server ($CUBE_SOCKET, default /tmp/cube-fixtures.sock).
python3 tools/level0props/fixtures/scenes.py OUTDIR [room|lineup|close|all]"""
import os, subprocess, sys

CUBE = os.environ.get('CUBE') or os.path.expanduser('~/Workspace/exocortex/helper-tools/cube/cube')
ENV = dict(os.environ, CUBE_SOCKET=os.environ.get('CUBE_SOCKET', '/tmp/cube-fixtures.sock'))
B = 'backrooms:'
DESK = 'minecraft:stripped_birch_wood'   # stand-in for the storage lane's desk (top flush with the block top)


def cube(*a, stdin=None):
    r = subprocess.run([CUBE, *map(str, a)], input=stdin, text=True, capture_output=True, env=ENV)
    if r.returncode:
        sys.exit(f'cube {" ".join(map(str, a))}: {r.stderr.strip()}')
    return r.stdout


def room():
    """A Level 0 room 9 x 9: wallpaper walls 3 high on a baseboard, ceiling tiles with lights every 4 blocks, no sky."""
    L = []
    fill = lambda a, b, c, d, e, f_, blk: L.append(f'fill {a} {b} {c} {d} {e} {f_} block {blk}')
    add = lambda x, y, z, blk, light=None: L.append(f'add {x} {y} {z} block {blk}' + (f' --light {light}' if light else ''))
    X0, X1, Z0, Z1 = -5, 5, -8, 3
    fill(X0, 0, Z0, X1, 0, Z1, B + 'moist_carpet')
    fill(X0, 4, Z0, X1, 4, Z1, B + 'ceiling_tile')
    for (a, c, b, d) in ((X0, Z0, X1, Z0), (X0, Z0, X0, Z1), (X1, Z0, X1, Z1)):
        fill(a, 1, c, b, 1, d, B + 'wallpaper_baseboard')
        fill(a, 2, c, b, 3, d, B + 'wallpaper')
    for x, z in ((-2, -6), (2, -6), (-2, -2), (2, -2), (-2, 2), (2, 2)):
        add(x, 4, z, B + 'fluorescent_light axis=x', 15)
    # back wall: the locked door with the exit sign over it; outlets low on the walls
    add(0, 1, Z0, B + 'locked_door facing=north,half=lower,hinge=left,open=false,powered=false')
    add(0, 2, Z0, B + 'locked_door facing=north,half=upper,hinge=left,open=false,powered=false')
    add(0, 3, Z0 + 1, B + 'exit_sign facing=south,hanging=false', 7)
    add(3, 1, Z0 + 1, B + 'electrical_outlet facing=south')
    add(X0 + 1, 1, -1, B + 'electrical_outlet facing=east')
    # desks with computers along the west wall, one switched on
    for z, lit in ((-5, 'true'), (-4, 'false'), (-3, 'false')):
        add(X0 + 1, 1, z, DESK)
        add(X0 + 1, 2, z, B + f'crt_computer facing=east,lit={lit}', 6 if lit == 'true' else None)
    # vents: a ceiling grille in the tile grid, a wall register high on the east wall, a floor register
    add(0, 3, -4, B + 'air_vent facing=down')
    add(X1 - 1, 3, -3, B + 'air_vent facing=west')
    add(2, 1, -1, B + 'air_vent facing=up')
    # a hanging exit sign down the room
    add(0, 3, 0, B + 'exit_sign facing=south,hanging=true', 7)
    return '\n'.join(L) + '\n'


def lineup():
    """Daylight: each fixture beside the vanilla blocks it should sit with."""
    L = ['fill -6 -1 -3 7 -1 2 block minecraft:grass_block', 'fill -6 0 -2 7 3 -2 block minecraft:stone_bricks']
    add = lambda x, y, z, blk: L.append(f'add {x} {y} {z} block {blk}')
    add(-5, 0, -1, DESK); add(-5, 1, -1, B + 'crt_computer facing=south,lit=false')
    add(-4, 0, -1, DESK); add(-4, 1, -1, B + 'crt_computer facing=south,lit=true')
    add(-3, 0, -1, 'minecraft:crafting_table'); add(-3, 1, -1, 'minecraft:lectern facing=south')
    add(-2, 0, -1, 'minecraft:stone_button face=wall,facing=south')
    add(-1, 0, -1, B + 'electrical_outlet facing=south')
    add(0, 1, -1, 'minecraft:oak_wall_sign facing=south')
    add(1, 1, -1, B + 'exit_sign facing=south,hanging=false')
    add(1, 2, -1, B + 'air_vent facing=south')
    add(0, 2, -1, 'minecraft:iron_bars')
    add(2, 0, -2, B + 'locked_door facing=north,half=lower,hinge=left,open=false,powered=false')
    add(2, 1, -2, B + 'locked_door facing=north,half=upper,hinge=left,open=false,powered=false')
    add(3, 0, -2, 'minecraft:birch_door facing=south,half=lower,hinge=right,open=false,powered=false')
    add(3, 1, -2, 'minecraft:birch_door facing=south,half=upper,hinge=right,open=false,powered=false')
    add(4, 0, -2, 'minecraft:iron_door facing=south,half=lower,hinge=right,open=false,powered=false')
    add(4, 1, -2, 'minecraft:iron_door facing=south,half=upper,hinge=right,open=false,powered=false')
    L.append('fill 5 3 -1 7 3 1 block minecraft:smooth_stone')
    add(5, 2, 0, B + 'exit_sign facing=south,hanging=true')
    add(6, 2, 0, 'minecraft:lantern hanging=true')
    add(7, 2, 0, B + 'air_vent facing=down')
    return '\n'.join(L) + '\n'


def shot(out, pos, look, w=960, h=540, fov=70):
    cube('camera', 'fov', fov)
    cube('camera', 'pos', *pos)
    cube('camera', 'lookat', *look)
    cube('render', out, w, h)


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else '/tmp/fx'
    which = sys.argv[2] if len(sys.argv) > 2 else 'all'
    os.makedirs(out, exist_ok=True)
    if which in ('room', 'close', 'all'):
        cube('scene', 'clear'); cube('scene', 'load', '-', stdin=room()); cube('show', 'scene')
        cube('light', 'on'); cube('light', 'sky', 0); cube('light', 'gamma', 0.5)
        if which in ('room', 'all'):
            shot(f'{out}/room_wide.png', (3.5, 2.1, 2), (-1, 1.6, -6))
            shot(f'{out}/room_door.png', (0, 2.1, -2), (0, 2.0, -8))
            shot(f'{out}/room_desks.png', (-1, 2.1, -1.5), (-4, 1.6, -4.5))
            shot(f'{out}/room_up.png', (1, 2.1, -1), (0.5, 3.6, -4.5))
        if which in ('close', 'all'):
            shot(f'{out}/close_crt_on.png', (-2.6, 2.4, -5), (-4, 2.0, -5), 640, 480, 50)
            shot(f'{out}/close_crt_off.png', (-2.6, 2.4, -3.2), (-4, 2.0, -3.4), 640, 480, 50)
            shot(f'{out}/close_door.png', (0.3, 2.0, -5.5), (0, 2.0, -8), 640, 480, 60)
            shot(f'{out}/close_outlet.png', (-3.2, 1.2, -0.4), (-4.6, 0.85, -1), 640, 480, 50)
            shot(f'{out}/close_vent_ceiling.png', (0.6, 2.0, -2.5), (0, 3.5, -4), 640, 480, 60)
            shot(f'{out}/close_vent_wall.png', (2.4, 2.6, -2.6), (4.5, 3.0, -3), 640, 480, 50)
            shot(f'{out}/close_vent_floor.png', (2.6, 2.0, 0), (2, 0.5, -1), 640, 480, 50)
            shot(f'{out}/close_ceiling_grid.png', (0, 2.0, -4), (0.01, 3.5, -4.01), 640, 480, 80)
            shot(f'{out}/close_sign_hang.png', (1.2, 2.2, 2), (0, 3.1, 0), 640, 480, 50)
    if which in ('lineup', 'all'):
        cube('scene', 'clear'); cube('scene', 'load', '-', stdin=lineup()); cube('show', 'scene')
        cube('light', 'on'); cube('light', 'sky', 15); cube('light', 'gamma', 0.5)
        shot(f'{out}/lineup.png', (1, 2.1, 5.5), (1, 1.0, -1.5), 1200, 540)


if __name__ == '__main__':
    main()
