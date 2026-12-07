"""cube scenes for judging the storage props: a Level 0 room under its fluorescent lights, and a daylight line-up
next to vanilla references. Renders go to /tmp/storage-r (or argv[1]).

    CUBE_SOCKET=/tmp/cube-storage.sock python3 tools/level0props/storage/scenes.py [OUTDIR] [room|lineup|close|all]
"""
import os
import subprocess
import sys

CUBE = os.environ.get('CUBE', os.path.expanduser('~/Workspace/exocortex/helper-tools/cube/cube'))
B = 'backrooms:'
OUT = sys.argv[1] if len(sys.argv) > 1 else '/tmp/storage-r'
WHAT = sys.argv[2] if len(sys.argv) > 2 else 'all'


def cube(*args, stdin=None):
    r = subprocess.run([CUBE, *args], input=stdin, capture_output=True, text=True)
    if r.returncode:
        print(r.stdout, r.stderr)
    return r.stdout.strip()


def batch(lines):
    return cube('batch', stdin='\n'.join(lines) + '\n')


def room(x0=-7, x1=7, z0=-7, z1=7, dark=()):
    """Level 0 shell: carpet at y 0, wallpaper 1..3 (baseboard at 1), ceiling at 4, lights every 4 blocks."""
    L = ['scene clear', 'light on', 'light sky 0']
    L.append(f'scene fill {x0} 0 {z0} {x1} 0 {z1} block {B}moist_carpet')
    L.append(f'scene fill {x0} 4 {z0} {x1} 4 {z1} block {B}ceiling_tile')
    for (a, b, c, d) in ((x0, z0, x1, z0), (x0, z1, x1, z1), (x0, z0, x0, z1), (x1, z0, x1, z1)):
        L.append(f'scene fill {a} 1 {b} {c} 1 {d} block {B}wallpaper_baseboard')
        L.append(f'scene fill {a} 2 {b} {c} 3 {d} block {B}wallpaper')
    for x in range(x0 + 1, x1):
        for z in range(z0 + 1, z1):
            if x % 4 == 1 and z % 4 == 1 and (x, z) not in dark:
                L.append(f'scene add {x} 4 {z} block {B}fluorescent_light axis=x --light 15')
    return L


def add(x, y, z, name, props=''):
    return f'scene add {x} {y} {z} block {B}{name} {props}'.rstrip()


def desk_run(x_from, x_to, z, facing):
    """Desks in a row along x; left/right as the game computes them (right = facing's counter-clockwise)."""
    L = []
    xs = list(range(x_from, x_to + 1))
    for x in xs:
        has_w, has_e = x - 1 in xs, x + 1 in xs
        # facing south: right is east; facing north: right is west
        right, left = (has_e, has_w) if facing == 'south' else (has_w, has_e)
        L.append(add(x, 1, z, 'office_desk', f'facing={facing},left={str(left).lower()},right={str(right).lower()}'))
    return L


def props_room():
    L = room()
    # back wall (z -6): filing cabinets, a crate stack, boxes
    L += [add(-6, 1, -6, 'filing_cabinet', 'facing=south,open=false'),
          add(-5, 1, -6, 'filing_cabinet', 'facing=south,open=true'),
          add(-4, 1, -6, 'filing_cabinet', 'facing=south,open=false'),
          add(-6, 2, -6, 'cardboard_box')]
    for (x, y, z) in ((3, 1, -6), (4, 1, -6), (5, 1, -6), (6, 1, -6), (4, 2, -6), (5, 2, -6), (6, 2, -6), (6, 3, -6),
                      (5, 1, -5), (6, 1, -5), (6, 2, -5), (6, 1, -4)):
        L.append(add(x, y, z, 'wooden_crate'))
    for (x, y, z) in ((2, 1, -6), (2, 1, -5), (2, 2, -6), (3, 1, -5), (4, 1, -4)):
        L.append(add(x, y, z, 'cardboard_box'))
    # a desk row with chairs, a lone desk by the wall
    L += desk_run(-2, 0, -2, 'south')
    L += [add(-2, 1, -1, 'office_chair', 'facing=north'), add(0, 1, -1, 'office_chair', 'facing=east')]
    L += desk_run(-6, -6, 2, 'east')
    L += [add(-5, 1, 2, 'office_chair', 'facing=south')]
    L += [add(5, 1, 3, 'office_chair', 'facing=west'), add(6, 1, 6, 'cardboard_box'), add(5, 1, 6, 'cardboard_box'),
          add(6, 2, 6, 'cardboard_box')]
    return L


def render_views(prefix, views, size=(960, 540)):
    for name, (pos, look) in views.items():
        batch([f'camera pos {pos[0]} {pos[1]} {pos[2]}', f'camera lookat {look[0]} {look[1]} {look[2]}', 'camera fov 70',
               f'render {OUT}/{prefix}_{name}.png {size[0]} {size[1]}'])
        print(f'{OUT}/{prefix}_{name}.png')


def do_room():
    batch(props_room())
    render_views('room', {
        'back': ((0, 2.1, 5), (0, 1.2, -5)),
        'desks': ((-1, 2.1, 3), (-1.5, 1, -2)),
        'crates': ((1, 2.1, -1), (5, 1.5, -6)),
        'cabinets': ((-3, 2.1, -2), (-5, 1.3, -6)),
        'chair': ((2, 2.1, 1), (-1, 1, -1.5)),
    })


def do_lineup():
    """Daylight: each prop beside vanilla blocks of its material (barrel/planks, composter, iron block, lectern,
    crafting table), plus small stacks and a desk run behind."""
    L = ['scene clear', 'light on', 'light sky 15']
    L.append('scene fill -8 0 -5 8 0 4 block minecraft:grass_block')
    row = [('minecraft:barrel', 'facing=up'), (B + 'wooden_crate', ''), ('minecraft:oak_planks', ''), (B + 'cardboard_box', ''),
           ('minecraft:composter', ''), (B + 'filing_cabinet', 'facing=south,open=false'), ('minecraft:iron_block', ''),
           (B + 'filing_cabinet', 'facing=south,open=true'), ('minecraft:lectern', 'facing=south'),
           (B + 'office_desk', 'facing=south,left=false,right=false'), (B + 'office_chair', 'facing=south'),
           ('minecraft:crafting_table', '')]
    for i, (name, props) in enumerate(row):
        L.append(f'scene add {i - 6} 1 0 block {name} {props}'.rstrip())
    for (x, y) in ((-6, 1), (-5, 1), (-4, 1), (-6, 2), (-5, 2), (-6, 3)):
        L.append(add(x, y, -3, 'wooden_crate'))
    L += [add(-3, 1, -3, 'cardboard_box'), add(-2, 1, -3, 'cardboard_box'), add(-3, 2, -3, 'cardboard_box')]
    L += desk_run(0, 2, -3, 'south')
    L += [add(1, 1, -2, 'office_chair', 'facing=north'), add(3, 1, -3, 'filing_cabinet', 'facing=south,open=false'),
          add(4, 1, -3, 'filing_cabinet', 'facing=south,open=false'), add(5, 1, -3, 'minecraft:bookshelf')]
    L[-1] = 'scene add 5 1 -3 block minecraft:bookshelf'
    batch(L)
    render_views('lineup', {
        'left': ((-3.5, 2.1, 3.6), (-3.5, 1, -1)),
        'right': ((2.5, 2.1, 3.6), (2.5, 1, -1)),
        'wide': ((-0.5, 2.6, 6.5), (-0.5, 1, -1)),
    })


if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    if WHAT in ('room', 'all'):
        do_room()
    if WHAT in ('lineup', 'all'):
        do_lineup()
