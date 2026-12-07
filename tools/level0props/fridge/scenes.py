"""cube scenes for judging the fridges: a Level 0 break room under its fluorescent lights, a daylight line-up next
to vanilla references, and open/closed close-ups. Renders go to /tmp/fridge-r (or argv[1]).

    CUBE_SOCKET=/tmp/cube-fridge.sock python3 tools/level0props/fridge/scenes.py [OUTDIR] [room|lineup|states|all]
"""
import os
import subprocess
import sys

CUBE = os.environ.get('CUBE', os.path.expanduser('~/Workspace/exocortex/helper-tools/cube/cube'))
B = 'backrooms:'
OUT = sys.argv[1] if len(sys.argv) > 1 else '/tmp/fridge-r'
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


def add(x, y, z, name, props='', light=0):
    s = f'scene add {x} {y} {z} block {B}{name} {props}'.rstrip()
    return s + (f' --light {light}' if light else '')


def office_fridge(x, y, z, facing, open_=False):
    """Both halves, as the game places them; the lower casts 7 while open (FridgeBlock.Office.light)."""
    o = 'true' if open_ else 'false'
    return [add(x, y, z, 'office_fridge', f'facing={facing},half=lower,open={o}', 7 if open_ else 0),
            add(x, y + 1, z, 'office_fridge', f'facing={facing},half=upper,open={o}')]


def mini_fridge(x, y, z, facing, open_=False):
    o = 'true' if open_ else 'false'
    return [add(x, y, z, 'mini_fridge', f'facing={facing},open={o}', 5 if open_ else 0)]


def break_room():
    L = room()
    # back wall (z -6): two office fridges side by side (one open), a counter of desks, a mini fridge beside them
    L += office_fridge(-5, 1, -6, 'south')
    L += office_fridge(-4, 1, -6, 'south', True)
    for x in (-2, -1, 0):
        L.append(add(x, 1, -6, 'office_desk', f'facing=south,left={str(x > -2).lower()},right={str(x < 0).lower()}'))
    L += mini_fridge(1, 1, -6, 'south')
    L += mini_fridge(2, 1, -6, 'south', True)
    L += [add(4, 1, -6, 'filing_cabinet', 'facing=south,open=false'), add(5, 1, -6, 'filing_cabinet', 'facing=south,open=false')]
    # a fridge against the west wall, a mini fridge alone, chairs
    L += office_fridge(-6, 1, -2, 'east')
    L += mini_fridge(-6, 1, 1, 'east', True)
    L += [add(-1, 1, -4, 'office_chair', 'facing=north'), add(3, 1, 0, 'cardboard_box')]
    # a dark corner: the open fridge's own light
    return L


def render_views(prefix, views, size=(960, 540)):
    for name, (pos, look) in views.items():
        batch([f'camera pos {pos[0]} {pos[1]} {pos[2]}', f'camera lookat {look[0]} {look[1]} {look[2]}', 'camera fov 70',
               f'render {OUT}/{prefix}_{name}.png {size[0]} {size[1]}'])
        print(f'{OUT}/{prefix}_{name}.png')


def do_room():
    batch(break_room())
    render_views('room', {
        'back': ((-1, 2.6, 2), (-1.5, 1.6, -6)),
        'fridges': ((-2.5, 2.6, -1.5), (-4.5, 1.8, -6)),
        'minis': ((1.5, 2.6, -2.5), (1.8, 1.0, -6)),
        'west': ((-1.5, 2.6, 0), (-6, 1.6, -1)),
    })
    # the same room in the dark: only an open office fridge's light (a power cut in Level 0)
    L = room(dark=[(x, z) for x in range(-7, 8) for z in range(-7, 8)])
    L += office_fridge(-4, 1, -6, 'south', True)
    L += office_fridge(-5, 1, -6, 'south')
    L += mini_fridge(-2, 1, -6, 'south', True)
    batch(L)
    render_views('dark', {'fridge': ((-3, 2.6, -2), (-4, 1.6, -6))})


def do_lineup():
    """Daylight: each fridge beside vanilla blocks of its material (white concrete, quartz, smooth sandstone, iron
    block) and the filing cabinet."""
    L = ['scene clear', 'light on', 'light sky 15']
    L.append('scene fill -7 0 -5 7 0 4 block minecraft:grass_block')
    row = [('minecraft:white_concrete', ''), ('minecraft:quartz_block', ''), ('minecraft:smooth_sandstone', ''),
           ('minecraft:iron_block', ''), (B + 'filing_cabinet', 'facing=south,open=false'), (B + 'mini_fridge', 'facing=south,open=false'),
           (B + 'mini_fridge', 'facing=south,open=true'), ('minecraft:barrel', 'facing=up'), ('minecraft:chest', 'facing=south')]
    xs = list(range(-5, -5 + len(row)))
    for x, (name, props) in zip(xs, row):
        L.append(f'scene add {x} 1 0 block {name} {props}'.rstrip())
    L += [f'scene add {x} 2 0 block minecraft:{b}' for x, b in ((-5, 'white_concrete'), (-4, 'quartz_block'), (-3, 'smooth_sandstone'), (-2, 'iron_block'))]
    L += office_fridge(5, 1, 0, 'south')
    L += office_fridge(6, 1, 0, 'south', True)
    # behind: a fridge beside a vanilla iron door and a white wall
    L += [f'scene fill -4 1 -3 4 2 -3 block minecraft:white_terracotta']
    L += office_fridge(-1, 1, -2, 'south')
    L += ['scene add 1 1 -2 block minecraft:iron_door facing=south,half=lower,hinge=left,open=false',
          'scene add 1 2 -2 block minecraft:iron_door facing=south,half=upper,hinge=left,open=false']
    batch(L)
    render_views('lineup', {
        'left': ((-2.5, 2.1, 4.2), (-2, 1.2, -1)),
        'right': ((4, 2.1, 4.2), (4.5, 1.5, -1)),
        'wide': ((0.5, 2.6, 7.5), (0.5, 1.2, -1)),
    })


def do_states():
    """Close-ups: every fridge closed and open, front three-quarter and from the side, in daylight."""
    L = ['scene clear', 'light on', 'light sky 15', 'scene fill -4 0 -3 4 0 3 block minecraft:stone']
    L += office_fridge(-3, 1, 0, 'south') + office_fridge(-1, 1, 0, 'south', True)
    L += mini_fridge(1, 1, 0, 'south') + mini_fridge(3, 1, 0, 'south', True)
    batch(L)
    render_views('states', {
        'office': ((-1.2, 2.2, 3.2), (-2, 1.6, 0.5)),
        'mini': ((2.8, 1.9, 2.6), (2.0, 1.2, 0.5)),
        'open_side': ((1.0, 2.6, 1.8), (-0.8, 1.5, 0.2)),
        'low': ((-1.5, 1.2, 2.2), (-1.5, 1.6, 0.5)),
    })


if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    if WHAT in ('room', 'all'):
        do_room()
    if WHAT in ('lineup', 'all'):
        do_lineup()
    if WHAT in ('states', 'all'):
        do_states()
