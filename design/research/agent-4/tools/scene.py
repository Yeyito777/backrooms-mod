#!/usr/bin/env python3
"""The showcase, written once: it fills a render.World for previews and emits the /fill and /setblock commands for
SCENE.md. Coordinates are relative to the owner's feet (~0 ~0 ~0) standing on superflat grass (grass is at ~-1)."""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from render import World, connect_pipes


# Commands are shifted so the line-up starts 4 blocks in front of the owner and the whole build is to their front.
CMD_OFFSET = (-6, 0, 4)


class Builder:
    def __init__(self, superflat=True, extent=(-8, 40, -10, 24)):
        self.w = World()
        self.cmds = []
        if superflat:
            x0, x1, z0, z1 = extent
            for x in range(x0, x1 + 1):
                for z in range(z0, z1 + 1):
                    self.w.set((x, -1, z), 'grass_block', snowy='false')
                    self.w.set((x, -2, z), 'dirt')

    @staticmethod
    def _state(block, props):
        b = block if ':' in block else 'minecraft:' + block
        if props:
            b += '[' + ','.join(f'{k}={str(v).lower()}' for k, v in props.items()) + ']'
        return b

    def comment(self, text):
        self.cmds.append('# ' + text)

    def fill(self, a, b, block, **props):
        (x1, y1, z1), (x2, y2, z2) = a, b
        ox, oy, oz = CMD_OFFSET
        cmd = f'/fill ~{x1 + ox} ~{y1 + oy} ~{z1 + oz} ~{x2 + ox} ~{y2 + oy} ~{z2 + oz} {self._state(block, props)}'
        for x in range(min(x1, x2), max(x1, x2) + 1):
            for y in range(min(y1, y2), max(y1, y2) + 1):
                for z in range(min(z1, z2), max(z1, z2) + 1):
                    if block == 'air':
                        self.w.blocks.pop((x, y, z), None)
                    else:
                        self.w.set((x, y, z), block, **props)
        self.cmds.append(cmd)

    def set(self, p, block, **props):
        x, y, z = p
        if block == 'air':
            self.w.blocks.pop((x, y, z), None)
        else:
            self.w.set((x, y, z), block, **props)
        ox, oy, oz = CMD_OFFSET
        self.cmds.append(f'/setblock ~{x + ox} ~{y + oy} ~{z + oz} {self._state(block, props)}')

    def done(self):
        connect_pipes(self.w)
        return self.w


def build(b=None):
    b = b or Builder()
    B = 'backrooms:'

    b.comment('Comparison line-up in daylight (2 high): vanilla next to backrooms blocks')
    line = ['smooth_sandstone', B + 'wallpaper', 'cut_sandstone', 'stone_bricks', B + 'level2_concrete', 'stone',
            'iron_block', B + 'ceiling_tile', 'white_wool', 'yellow_wool', B + 'moist_carpet', 'packed_mud']
    for i, blk in enumerate(line):
        b.fill((i, 0, 0), (i, 1, 0), blk)
    b.set((1, 0, 0), B + 'wallpaper_baseboard')
    b.set((10, 0, -1), B + 'moist_carpet_puddle')
    b.set((11, 0, -1), B + 'wet_carpet')
    b.set((9, 0, -1), 'yellow_wool')

    b.comment('Level 0 room: carpet floor, baseboard + wallpaper walls, tiled ceiling with fluorescent troffers')
    b.fill((0, -1, 4), (12, -1, 16), B + 'moist_carpet')
    b.fill((0, 0, 4), (12, 0, 16), B + 'wallpaper_baseboard')
    b.fill((0, 1, 4), (12, 2, 16), B + 'wallpaper')
    b.fill((1, 0, 5), (11, 2, 15), 'air')
    b.fill((0, 3, 4), (12, 3, 16), B + 'ceiling_tile')
    b.fill((4, 0, 9), (4, 0, 11), B + 'wallpaper_baseboard')       # a free-standing partition, like Level 0's
    b.fill((4, 1, 9), (4, 2, 11), B + 'wallpaper')
    b.fill((8, 0, 13), (9, 0, 13), B + 'wallpaper_baseboard')
    b.fill((8, 1, 13), (9, 2, 13), B + 'wallpaper')
    for x in (3, 6, 9):
        for z in (7, 10, 13):
            if (x, z) != (9, 13):
                b.set((x, 3, z), B + 'fluorescent_light', axis='x')
    b.set((9, 3, 13), B + 'fluorescent_light', axis='z')
    b.set((2, -1, 12), B + 'moist_carpet_puddle')
    b.set((7, -1, 6), B + 'moist_carpet_puddle')
    b.set((6, -1, 13), B + 'moist_carpet_puddle')
    b.fill((9, -1, 9), (10, -1, 11), B + 'wet_carpet')
    b.set((11, -1, 10), B + 'wet_carpet')
    b.fill((5, 0, 4), (6, 1, 4), 'air')                             # doorway facing the line-up
    b.set((7, 0, 5), 'smooth_sandstone')                            # vanilla references inside the room
    b.set((7, 0, 6), 'stone_bricks')

    b.comment('Level 2 corridor: concrete shell, L-shaped (south then east), pipes on walls and ceiling')
    b.fill((16, -1, -1), (31, 4, 15), B + 'level2_concrete')
    b.fill((17, 0, 0), (19, 3, 14), 'air')
    b.fill((20, 0, 12), (30, 3, 14), 'air')
    b.fill((16, 0, 2), (16, 1, 3), 'air')                           # doorway in the west wall
    b.set((16, 0, 1), 'iron_block')
    b.set((16, 0, 4), 'stone_bricks')
    for p in ((18, 4, 3), (18, 4, 10), (22, 4, 13), (28, 4, 13)):
        b.set(p, B + 'fluorescent_light', axis='z' if p[0] == 18 else 'x')
    b.comment('Pipe 1: high on the west wall out of the north wall, elbow east at the corner, into the far wall')
    b.fill((17, 3, 0), (17, 3, 14), B + 'pipe')
    b.fill((18, 3, 14), (30, 3, 14), B + 'pipe')
    b.comment('Pipe 2: low on the east wall, elbow east into corridor B, into the far wall')
    b.fill((19, 1, 0), (19, 1, 12), B + 'pipe')
    b.fill((20, 1, 12), (30, 1, 12), B + 'pipe')
    b.comment('Pipe 3: along the ceiling, then down into pipe 2 (elbow above, tee below)')
    b.fill((19, 3, 0), (19, 3, 8), B + 'pipe')
    b.set((19, 2, 8), B + 'pipe')
    b.comment('Riser from the floor of corridor B up into pipe 1 (tee at the top, into the floor at the bottom)')
    b.fill((25, 0, 14), (25, 2, 14), B + 'pipe')
    b.comment('Valves, gauges and leaking joints')
    b.set((19, 1, 5), B + 'pipe_valve', axis='z', facing='west')
    b.set((17, 3, 10), B + 'pipe_valve', axis='z', facing='east')
    b.set((24, 1, 12), B + 'pressure_gauge', axis='x', facing='south')
    b.set((19, 3, 3), B + 'pressure_gauge', axis='z', facing='down')
    b.set((17, 3, 6), B + 'pipe', leaking='true')
    b.set((27, 1, 12), B + 'pipe', leaking='true')
    return b


def scene_md(b):
    lines = [l for l in b.cmds]
    return lines


if __name__ == '__main__':
    b = build()
    for l in b.cmds:
        print(l)
