#!/usr/bin/env python3
"""Review scenes for Level 1's landmark blocks (cube serving the project): python3 scenes.py OUTDIR"""
import os, subprocess, sys
CUBE = os.path.expanduser('~/Workspace/exocortex/helper-tools/cube/cube')
OUT = sys.argv[1] if len(sys.argv) > 1 else '/tmp/l1p'
os.makedirs(OUT, exist_ok=True)


def cube(*a, stdin=None):
    r = subprocess.run([CUBE, *a], input=stdin, capture_output=True, text=True)
    if r.returncode:
        print(r.stdout, r.stderr)
    return r.stdout


def shot(name, cam, lines, daylight=False):
    cube('scene', 'load', '-', stdin='clear\n' + '\n'.join(lines) + '\n')
    cube('show', 'scene')
    cube('light', 'on')
    if daylight:
        cube('light', 'sky', '15')
        cube('light', 'fog', 'off')
    else:
        cube('light', 'sky', '0')
        cube('light', 'fog', '#1c1d1f', '12', '64')
    cube('camera', 'fov', '70')
    cube('camera', 'pos', *cam[:3])
    cube('camera', 'lookat', *cam[3:])
    print(cube('render', f'{OUT}/{name}.png', '960', '540'))


B = 'backrooms:'
lineup = ['fill -6 0 -2 10 0 4 block backrooms:concrete_floor']
x = -5
for b in ['hazard_floor', 'sump_grate', 'sump_drain', 'sump_wall', 'steel_grating', 'control_wall', 'trailer_wall', 'trailer_floor']:
    lineup.append(f'add {x} 1 0 block {B}{b}')
    x += 2
lineup += [f'add -5 1 3 block {B}master_panel facing=north lit=false thrown=false',
           f'add -3 1 3 block {B}master_panel facing=north lit=true thrown=false --light 4',
           f'add -1 1 3 block {B}master_panel facing=north lit=true thrown=true --light 4',
           f'add 1 1 3 block {B}express_door facing=north part=2 top=false open=false',
           f'add 2 1 3 block {B}express_door facing=north part=1 top=false open=false',
           f'add 3 1 3 block {B}express_door facing=north part=0 top=false open=false',
           f'add 1 2 3 block {B}express_door facing=north part=2 top=true open=false',
           f'add 2 2 3 block {B}express_door facing=north part=1 top=true open=false',
           f'add 3 2 3 block {B}express_door facing=north part=0 top=true open=false',
           f'add 5 1 3 block {B}radio facing=north', f'add 6 1 3 block {B}dock_bumper facing=north',
           f'add 7 1 3 block {B}steel_post facing=north', f'add 8 1 3 block {B}steel_stairs facing=east',
           f'add 9 1 3 block {B}fallen_rack facing=north', 'add -7 1 0 block stone', 'add -7 1 2 block iron_block']
shot('lineup', ['2', '3.2', '-6', '2', '1', '2'], lineup, daylight=True)

# a sump: 7x7, grates over the 3x3, shaft below with water
s = ['fill -6 0 -6 6 0 6 block backrooms:concrete_floor', 'fill -6 -7 -6 6 -1 6 block backrooms:concrete_floor',
     'fill -3 0 -3 3 0 3 block backrooms:concrete_puddle', 'fill -2 0 -2 2 0 2 block backrooms:hazard_floor',
     'fill -2 -6 -2 2 -1 2 block backrooms:sump_wall', 'fill -1 -3 -1 1 -1 1 block air', 'fill -1 -5 -1 1 -4 1 block water',
     'fill -1 -6 -1 1 -6 1 block backrooms:sump_drain', 'fill -1 0 -1 1 0 1 block backrooms:sump_grate',
     'add 4 5 0 block backrooms:industrial_lamp lit=true --light 15', 'fill 4 6 0 4 8 0 block iron_chain axis=y']
shot('sump', ['-4', '1.6', '-4', '0', '0', '0'], s)
s[-3] = 'add 0 0 0 block air'
s.append('fill -1 0 -1 1 0 1 block air')
shot('sump-open', ['-2.5', '1.6', '-2.5', '0.5', '-3', '0.5'], s)

# fallen racks: three pairs going over onto a standing pair, along x
f = ['fill -2 0 -2 14 0 22 block backrooms:concrete_floor', 'add 6 5 10 block backrooms:industrial_lamp lit=true --light 15']
for x in range(0, 13):
    for a in (5, 11, 17):
        for d in range(1, 5):
            f.append(f'add {x} {d} {a + 1 + d} block backrooms:fallen_rack facing=south')
        if (x * 7 + a) % 5 == 0:
            f.append(f'add {x} 1 {a} block backrooms:cardboard_box')
    for y in range(1, 5):
        f.append(f'add {x} {y} 23 block backrooms:metal_shelf axis=x goods={(x + y) % 4} posts=none')
shot('fallen', ['-3', '1.6', '4', '6', '2', '12'], f)
shot('fallen-under', ['-1', '1.6', '10.5', '8', '1.5', '10.5'], f)

# the dock: a trailer backed in, its door half down, daylight inside
d = ['fill -6 0 -8 10 0 12 block backrooms:concrete_floor', 'fill -6 1 0 10 8 0 block backrooms:warehouse_wall',
     'fill 0 1 0 3 4 0 block air', 'fill 0 5 0 3 5 0 block backrooms:shutter_housing axis=x',
     'fill -1 1 1 4 4 9 block backrooms:trailer_wall', 'fill 0 1 1 3 3 8 block air', 'fill 0 0 1 3 0 8 block backrooms:trailer_floor',
     'fill 0 3 1 3 3 1 block backrooms:roll_up_door axis=x', 'fill 4 1 6 4 3 8 block backrooms:outside_light --light 15',
     'fill 0 0 -1 3 0 -1 block backrooms:hazard_floor', 'add -1 1 -1 block backrooms:dock_bumper facing=north',
     'add 4 1 -1 block backrooms:dock_bumper facing=north', 'fill -6 1 -8 10 8 -8 block air']
shot('dock', ['2', '1.6', '-7', '2', '1.5', '4'], d)

# the control room panel, close
c = ['fill -3 0 -3 3 0 3 block backrooms:steel_grating', 'fill -3 1 2 3 4 2 block backrooms:control_wall',
     'add 0 2 1 block backrooms:master_panel facing=north lit=true thrown=false --light 4',
     'add -1 1 1 block backrooms:filing_cabinet facing=north', 'add 1 1 1 block backrooms:filing_cabinet facing=north',
     'add 0 4 -1 block backrooms:industrial_lamp lit=true --light 12']
shot('panel', ['0.5', '2.6', '-1.5', '0.5', '2.5', '1.5'], c)
c[2] = 'add 0 2 1 block backrooms:master_panel facing=north lit=true thrown=true --light 4'
shot('panel-thrown', ['0.5', '2.6', '-1.5', '0.5', '2.5', '1.5'], c)
