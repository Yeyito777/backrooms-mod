#!/usr/bin/env python3
"""Writes ../SCENE.md from the same scene definition the previews render."""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from scene import build

HEAD = """# Showcase scene

Superflat creative world with the `backrooms` mod installed. Stand on the grass where you want the build,
**facing south (+Z)**, and run the commands below in order without moving (all coordinates are relative to your
feet; the grass surface is `~-1`). Nothing is placed on your own block.

Layout, relative to you: a comparison line-up of vanilla and backrooms blocks 3-4 blocks ahead of you; behind it the
Level 0 room (doorway in its north wall, facing you); on your left (+X) the L-shaped Level 2 concrete corridor
(doorway in its west wall, between an iron block and a stone brick block).

Optional, for steady light outside: `/time set noon` and `/gamerule advance_time false`.

Notes:
- Pipes need no blockstate properties: each pipe works out its own straight runs, elbows, tees, crosses, flanged
  joints (wherever a fitting, valve, gauge or leak is involved) and wall plates from its six neighbours, also when
  placed by hand. Plain straight sections join without flanges.
- Valves and gauges take `axis=` (the pipe they sit in) and `facing=` (where the wheel / dial points, across the
  pipe). Placed by hand they take the axis of the clicked face and face the player.
- `leaking=true` on a pipe section makes it drip (animated drop + vanilla water drip particles) from its joint.
- Fluorescent lights take `axis=x|z` (tube direction); three flicker schedules are picked at random per fixture so
  they never flicker in sync.
- Wallpaper, ceiling tiles, carpet and concrete pick one of several printings per block at random, like vanilla
  variants, so exact stains will differ from the preview images.
"""

b = build()
out = [HEAD]
block = []


def flush():
    if block:
        out.append('```')
        out.extend(block)
        out.append('```')
        out.append('')
        block.clear()


for c in b.cmds:
    if c.startswith('# '):
        flush()
        out.append('## ' + c[2:])
        out.append('')
    else:
        block.append(c)
flush()
path = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../SCENE.md')
open(path, 'w').write('\n'.join(out))
print(open(path).read())
