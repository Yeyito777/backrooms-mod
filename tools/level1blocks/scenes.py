#!/usr/bin/env python3
"""Review scenes for Level 1's blocks (cube must be serving the project): python3 scenes.py OUTDIR"""
import os, subprocess, sys
CUBE = os.path.expanduser('~/Workspace/exocortex/helper-tools/cube/cube')
OUT = sys.argv[1] if len(sys.argv) > 1 else '/tmp/l1'
os.makedirs(OUT, exist_ok=True)

def cube(*a, stdin=None):
    r = subprocess.run([CUBE, *a], input=stdin, capture_output=True, text=True)
    if r.returncode: print(r.stdout, r.stderr)
    return r.stdout

def room(lit=True):
    L = ['clear']
    L.append('fill -8 0 -8 12 0 12 block backrooms:concrete_floor')
    L.append('fill -8 9 -8 12 9 12 block backrooms:warehouse_ceiling')
    # pillar 2x2 at 0..1
    L.append('fill 0 1 0 1 1 1 block backrooms:concrete_pillar_base')
    L.append('fill 0 2 0 1 8 1 block backrooms:concrete_pillar')
    L.append('add 0 2 2 block backrooms:breaker_box facing=south need=2 fuses=1 powered=false')
    L.append('add 0 4 2 block backrooms:emergency_light facing=south --light 5')
    L.append('add 1 3 2 block backrooms:freight_sign facing=south arrow=right')
    L.append('add -1 3 0 block backrooms:freight_sign facing=west arrow=left')
    # lamps
    for x, z in [(3, 3), (3, 9), (9, 3), (9, 9), (-3, 3), (-3, 9)]:
        L.append(f'add {x} 5 {z} block backrooms:industrial_lamp lit={"true" if lit else "false"}' + (' --light 15' if lit else ''))
        L.append(f'fill {x} 6 {z} {x} 8 {z} block iron_chain axis=y')
    # rack row along x at z=5..6
    for x in range(4, 12):
        for y in range(1, 5):
            g = (x * 7 + y * 3) % 4
            L.append(f'add {x} {y} 5 block backrooms:metal_shelf axis=x goods={g} posts={"low" if x % 3 == 1 else "high" if x == 11 else "none"}')
            L.append(f'add {x} {y} 6 block backrooms:metal_shelf axis=x goods={(g + 1) % 4} posts={"low" if x % 3 == 1 else "high" if x == 11 else "none"}')
    L.append('add 6 1 5 block backrooms:stocked_shelf axis=x posts=none')
    # pallets
    L.append('add -4 1 6 block backrooms:pallet_crate facing=east')
    L.append('add -4 2 6 block backrooms:wooden_crate')
    L.append('add -4 1 7 block backrooms:pallet_goods facing=north')
    L.append('add -5 1 6 block backrooms:pallet_goods facing=south')
    L.append('add -5 2 6 block backrooms:cardboard_box')
    L.append('add -5 1 7 block backrooms:pallet facing=east')
    L.append('add 2 0 8 block backrooms:concrete_puddle')
    L.append('add 3 0 8 block backrooms:concrete_puddle')
    for x in range(-8, 13):
        L.append(f'add {x} 0 11 block backrooms:floor_line axis=x')
    # wall at z=12 with a door up and a shutter down
    for x in range(-8, 13):
        for y in range(1, 9):
            if -6 <= x <= -3 and y <= 4: continue
            if 4 <= x <= 7 and y <= 4: L.append(f'add {x} {y} 12 block backrooms:roll_up_door axis=x'); continue
            if (-6 <= x <= -3 or 4 <= x <= 7) and y == 5: L.append(f'add {x} {y} 12 block backrooms:shutter_housing axis=x'); continue
            L.append(f'add {x} {y} 12 block backrooms:' + ('warehouse_wall_base' if y == 1 else 'warehouse_wall'))
    return '\n'.join(L) + '\n'

def lift():
    L = ['clear', 'fill -8 0 -8 8 0 10 block backrooms:concrete_floor', 'fill -8 9 -8 8 9 10 block backrooms:warehouse_ceiling']
    # facing south: front at z=+2, centre 0,0
    for u in range(-2, 3):
        for v in range(-2, 3):
            x, z = -u, v
            ring = max(abs(u), abs(v)) == 2
            if not ring:
                L.append(f'add {x} 0 {z} block backrooms:lift_floor')
                L.append(f'add {x} 4 {z} block backrooms:lift_floor')
                continue
            for y in range(1, 9):
                corner = abs(u) == 2 and abs(v) == 2
                if corner or (y == 8 and u != 0 and v != 0): L.append(f'add {x} {y} {z} block backrooms:hazard_beam')
                elif v == 2 and y <= 3: L.append(f'add {x} {y} {z} block backrooms:freight_gate facing=south open=false part={["left","middle","right"][u+1]}')
                elif v == 2 and y == 4: L.append(f'add {x} {y} {z} block backrooms:hazard_beam')
                elif y == 8: 
                    f = 'south' if v == 2 else 'north' if v == -2 else ('west' if x < 0 else 'east')
                    L.append(f'add {x} {y} {z} block backrooms:warning_beacon facing={f} --light 10')
                else: L.append(f'add {x} {y} {z} block backrooms:lift_cage axis={"x" if abs(v) == 2 else "z"}')
    for y in range(5, 9): L.append(f'add 0 {y} 0 block iron_chain axis=y')
    L.append('add 0 2 -1 block backrooms:lift_panel facing=south')
    L.append('add 2 2 3 block backrooms:breaker_box facing=south need=3 fuses=2 powered=false')
    L.append('add -2 2 3 block backrooms:lift_call facing=south powered=false')
    return '\n'.join(L) + '\n'

cube('scene', 'load', '-', stdin=room(True))
cube('show', 'scene'); cube('light', 'on'); cube('light', 'sky', '0'); cube('light', 'fog', '#1c1d1f', '12', '64')
for name, cam in [('room-a', ('set', '-6', '1.6', '-6', '225', '-5')), ('room-b', ('set', '10', '1.6', '1', '135', '0')),
                  ('room-c', ('set', '3', '1.6', '-3', '200', '5')), ('room-breaker', ('set', '0.8', '1.8', '5', '0', '-10'))]:
    cube('camera', *cam); cube('camera', 'fov', '70'); print(cube('render', f'{OUT}/{name}.png', '960', '540'))
cube('scene', 'load', '-', stdin=room(False))
cube('camera', 'set', '-6', '1.6', '-6', '225', '-5'); print(cube('render', f'{OUT}/room-dark.png', '960', '540'))
cube('scene', 'load', '-', stdin=lift())
cube('camera', 'set', '1', '1.6', '9', '0', '10'); print(cube('render', f'{OUT}/lift.png', '960', '540'))
cube('camera', 'set', '-6', '2', '12', '-30', '5'); print(cube('render', f'{OUT}/lift-b.png', '960', '540'))
