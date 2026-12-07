#!/usr/bin/env python3
"""Check scenes for the barriers lane, rendered by cube (needs a running `cube serve` on $CUBE_SOCKET).

  python3 scene.py room OUT.png [cam]     the props in a Level 0 room (no sky light, fluorescent lights --light 15)
  python3 scene.py lineup OUT.png         daylight line-up next to vanilla references
  python3 scene.py close NAME OUT.png     close-ups (fence, barricade, sawhorse, sign, ceiling, fallen, peel)

The chain-link fence's connection/post/top rule is mirrored from ChainLinkFenceBlock so pieces are placed with the
states the game would compute.
"""
import os
import shutil
import subprocess
import sys

CUBE = shutil.which('cube') or os.path.expanduser('~/Workspace/exocortex/helper-tools/cube/cube')
B = 'backrooms:'
SOLID = ('backrooms:wallpaper', 'backrooms:wallpaper_baseboard', 'backrooms:peeling_wallpaper', 'minecraft:stone',
         'minecraft:stone_bricks', 'minecraft:oak_planks', 'minecraft:smooth_sandstone', 'minecraft:grass_block')


def cube(*args, stdin=None):
    r = subprocess.run([CUBE, *args], input=stdin, text=True, capture_output=True)
    if r.returncode:
        sys.exit(f'cube {" ".join(args)}: {r.stdout}{r.stderr}')
    return r.stdout


class Scene:
    def __init__(self):
        self.blocks = {}   # (x,y,z) -> (name, props, light)

    def add(self, x, y, z, name, props='', light=None):
        self.blocks[(x, y, z)] = (name, props, light)

    def fill(self, x1, y1, z1, x2, y2, z2, name, props=''):
        for x in range(min(x1, x2), max(x1, x2) + 1):
            for y in range(min(y1, y2), max(y1, y2) + 1):
                for z in range(min(z1, z2), max(z1, z2) + 1):
                    self.add(x, y, z, name, props)

    def remove(self, x, y, z):
        self.blocks.pop((x, y, z), None)

    def name(self, p):
        b = self.blocks.get(p)
        return b[0] if b else None

    # ---- chain-link fence (mirror of ChainLinkFenceBlock) ----
    def fence(self, x1, y1, z1, x2, y2, z2):
        for x in range(min(x1, x2), max(x1, x2) + 1):
            for y in range(min(y1, y2), max(y1, y2) + 1):
                for z in range(min(z1, z2), max(z1, z2) + 1):
                    self.add(x, y, z, B + 'chain_link_fence')

    def resolve(self):
        panes = ('minecraft:iron_bars', 'minecraft:glass_pane', 'minecraft:oak_fence')
        for p, (n, props, light) in list(self.blocks.items()):
            if n in panes:
                x, y, z = p
                c = []
                for d, (dx, dz) in (('north', (0, -1)), ('east', (1, 0)), ('south', (0, 1)), ('west', (-1, 0))):
                    m = self.name((x + dx, y, z + dz))
                    c.append(f'{d}={str(m == n or m in SOLID).lower()}')
                self.blocks[p] = (n, ','.join(c), light)
                continue
            if n != B + 'chain_link_fence':
                continue
            x, y, z = p
            c = {}
            for d, (dx, dz) in (('north', (0, -1)), ('east', (1, 0)), ('south', (0, 1)), ('west', (-1, 0))):
                m = self.name((x + dx, y, z + dz))
                c[d] = m is not None and (m == n or m in SOLID or m.startswith('minecraft:') and 'pane' in m
                                          or m == 'minecraft:iron_bars')
            straight_ns = c['north'] and c['south'] and not c['east'] and not c['west']
            straight_ew = c['east'] and c['west'] and not c['north'] and not c['south']
            post = not (straight_ns or straight_ew) or (x + z) % 4 == 0
            top = self.name((x, y + 1, z)) != n
            s = ','.join(f'{d}={str(v).lower()}' for d, v in c.items())
            self.blocks[p] = (n, f'{s},post={str(post).lower()},top={str(top).lower()},waterlogged=false', light)

    def lines(self):
        self.resolve()
        out = []
        bs = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../src/main/resources/assets/backrooms/blockstates')
        for (x, y, z), (n, props, light) in self.blocks.items():
            if n.startswith(B) and not os.path.exists(os.path.join(bs, n[len(B):] + '.json')):
                continue
            s = f'add {x} {y} {z} block {n}'
            if props:
                s += ' ' + ' '.join(props.split(','))
            if light:
                s += f' --light {light}'
            out.append(s)
        return '\n'.join(out) + '\n'

    def load(self):
        cube('scene', 'clear')
        cube('scene', 'load', '-', stdin=self.lines())
        cube('show', 'scene')


def level0_room(s, x0, z0, x1, z1, lights=True):
    """Carpet at y=0, wallpaper walls y=1..3 (baseboard at the bottom), ceiling tiles at y=4, lights every 4."""
    s.fill(x0, 0, z0, x1, 0, z1, B + 'moist_carpet')
    s.fill(x0, 4, z0, x1, 4, z1, B + 'ceiling_tile')
    for (a, b, c, d) in ((x0, z0, x1, z0), (x0, z1, x1, z1), (x0, z0, x0, z1), (x1, z0, x1, z1)):
        wall(s, a, b, c, d)
    if lights:
        for x in range(x0 + 1, x1):
            for z in range(z0 + 1, z1):
                if x % 4 == 1 and z % 4 == 1:
                    s.add(x, 4, z, B + 'fluorescent_light', 'axis=x', 15)


def wall(s, x1, z1, x2, z2):
    s.fill(x1, 1, z1, x2, 1, z2, B + 'wallpaper_baseboard')
    s.fill(x1, 2, z1, x2, 3, z2, B + 'wallpaper')


def room_scene():
    s = Scene()
    level0_room(s, -8, -12, 8, 4)
    # back wall (z=-12) has peeling patches at eye height
    # peeling runs along the top row under the ceiling (strips let go at the top), in clusters
    for x in (-6, -5, -4, 1, 2, 3, 6):
        s.add(x, 3, -12, B + 'peeling_wallpaper')
    s.add(-5, 2, -12, B + 'peeling_wallpaper')
    s.add(8, 3, -7, B + 'peeling_wallpaper'); s.add(8, 3, -6, B + 'peeling_wallpaper')
    # side wall x=-8 : a doorway boarded up
    for z in (-6, -5):
        for y in (1, 2, 3):
            s.remove(-8, y, z)
            s.add(-8, y, z, B + 'wooden_barricade', 'facing=east')
    # a chain-link cage in the right back corner
    s.fence(4, 1, -8, 4, 3, -11)
    s.fence(5, 1, -8, 7, 3, -8)
    s.remove(5, 1, -8); s.remove(5, 2, -8)  # gate gap
    # sawhorse and wet-floor sign
    s.add(-2, 1, -7, B + 'sawhorse_barricade', 'facing=south')
    s.add(-1, 1, -7, B + 'sawhorse_barricade', 'facing=south')
    s.add(1, 1, -4, B + 'wet_floor_sign', 'facing=south')
    s.add(1, 0, -5, B + 'moist_carpet_puddle')
    # ceiling damage + fallen tile under it
    for (x, z) in ((-3, -3), (-1, -9), (3, -2), (-5, -9)):
        s.add(x, 4, z, B + 'broken_ceiling_tile')
    for (x, z) in ((-3, -3), (-1, -9), (-2, -9)):
        s.add(x, 1, z, B + 'fallen_ceiling_tile')
    return s


def shoot(out, pos, look, w=1280, h=720, fov=70, sky=0):
    cube('light', 'on')
    cube('light', 'sky', str(sky))
    cube('camera', 'fov', str(fov))
    cube('camera', 'pos', *map(str, pos))
    cube('camera', 'lookat', *map(str, look))
    cube('render', out, str(w), str(h))
    print(out)


CAMS = {
    'main': ((0.5, 1.6, 2.5), (-0.5, 1.5, -8)),
    'left': ((3, 1.6, 0), (-8, 1.4, -5.5)),
    'right': ((-4, 1.6, -1), (5, 1.6, -9)),
    'up': ((-1, 1.6, -1), (-2, 4, -7)),
    'floor': ((0, 1.6, -4), (-2, 0.8, -9)),
    'door': ((-4.2, 1.6, -3.2), (-8, 1.9, -5.5)),
    'door_close': ((-6.4, 1.7, -4.3), (-8, 1.7, -5.6)),
    'wall': ((-1.0, 1.6, -7.5), (0.5, 2.0, -12)),
    'peel': ((-1.5, 1.6, -5.0), (-1.0, 2.6, -12)),
    'peel_close': ((-4.5, 1.7, -9.5), (-4.8, 2.9, -12)),
    'hole': ((-1.5, 1.6, -6.5), (-1.2, 4.0, -8.8)),
    'debris': ((-1.0, 1.7, -6.8), (-1.5, 1.0, -9.0)),
    'props': ((0.5, 1.6, -2.0), (-0.5, 1.0, -6.0)),
    'cage': ((1.5, 1.6, -4.5), (5, 1.8, -9)),
    'cage_close': ((3.2, 1.6, -6.8), (4.5, 2.6, -8.2)),
}


def lineup_scene(which):
    """Daylight line-ups on grass, one gap between pieces. 'a': fences and barricades; 'b': small props, walls."""
    s = Scene()
    s.fill(-10, 0, -6, 10, 0, 6, 'minecraft:grass_block')
    if which == 'a':
        x = -8
        for n in ('minecraft:iron_bars', B + 'chain_link_fence', 'minecraft:glass_pane'):
            if n == B + 'chain_link_fence':
                s.fence(x, 1, 0, x + 2, 2, 0)
                x += 4
            else:
                s.fill(x, 1, 0, x + 1, 1, 0, n)
                x += 3
        s.fill(x, 1, 0, x + 1, 1, 0, 'minecraft:oak_fence')
        x += 3
        s.fill(x, 1, 0, x + 1, 2, 0, B + 'wooden_barricade', 'facing=south')
        x += 3
        s.add(x, 1, 0, 'minecraft:oak_trapdoor', 'facing=south,half=bottom,open=true')
        return s
    row = [(B + 'sawhorse_barricade', 'facing=south'), ('minecraft:oak_sign', 'rotation=0'),
           (B + 'wet_floor_sign', 'facing=south'), ('minecraft:lantern', ''), (B + 'fallen_ceiling_tile', ''),
           ('minecraft:white_carpet', ''), ('minecraft:scaffolding', '')]
    x = -6
    for n, p in row:
        s.add(x, 1, 0, n, p)
        x += 2
    for i, n in enumerate(['minecraft:smooth_sandstone', B + 'wallpaper', B + 'peeling_wallpaper', B + 'peeling_wallpaper',
                           B + 'peeling_wallpaper', B + 'wallpaper', 'minecraft:birch_planks']):
        s.add(-4 + i, 1, -3, n)
        s.add(-4 + i, 2, -3, n if 'peeling' not in n else B + 'wallpaper')
    return s


def main():
    what = sys.argv[1]
    if what == 'room':
        s = room_scene()
        s.load()
        cam = sys.argv[3] if len(sys.argv) > 3 else 'main'
        shoot(sys.argv[2], *CAMS[cam])
    elif what in ('lineup', 'lineup_b'):
        s = lineup_scene('a' if what == 'lineup' else 'b')
        s.load()
        if what == 'lineup':
            shoot(sys.argv[2], (1.0, 2.4, 7.5), (1.0, 1.4, 0), w=1600, h=640, sky=15, fov=70)
        else:
            shoot(sys.argv[2], (0.5, 2.3, 5.0), (0.5, 1.2, -1), w=1600, h=640, sky=15, fov=70)
    else:
        sys.exit(__doc__)


if __name__ == '__main__':
    main()
