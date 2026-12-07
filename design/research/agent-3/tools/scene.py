#!/usr/bin/env python3
"""The showcase, defined once: emits cube scene lines (with pipe connections resolved exactly like
BasePipeBlock.connect) and the in-game command list for SCENE.md.

Usage: scene.py cube > scene.txt | scene.py mc > commands.txt
Coordinates are relative to the owner's origin (~ ~ ~); y=0 is the first layer above the superflat ground.
"""
import sys

OPS = []  # (x1,y1,z1,x2,y2,z2, block, props)


def fill(x1, y1, z1, x2, y2, z2, block, **props):
    OPS.append((x1, y1, z1, x2, y2, z2, block, props))


def put(x, y, z, block, **props):
    fill(x, y, z, x, y, z, block, **props)


B = "backrooms:"
# ---------------------------------------------------------------- Level 0 room (x 0..10, z 0..10)
fill(0, 0, 0, 10, 0, 10, B + "moist_carpet")                 # floor
fill(0, 1, 0, 10, 1, 10, B + "wallpaper_baseboard")          # wall ring, bottom course
fill(0, 2, 0, 10, 4, 10, B + "wallpaper")                    # wall ring, upper courses
fill(1, 1, 1, 9, 4, 9, "minecraft:air")                       # hollow it out
fill(0, 5, 0, 10, 5, 10, B + "ceiling_tile")                 # ceiling
fill(4, 1, 0, 6, 3, 0, "minecraft:air")                       # wide opening on the north wall
# an inner partition wall (Level 0 is a maze) with a gap
fill(6, 1, 4, 6, 1, 9, B + "wallpaper_baseboard")
fill(6, 2, 4, 6, 4, 9, B + "wallpaper")
fill(6, 1, 6, 6, 3, 6, "minecraft:air")
# wet patches: puddles and a soaked corner
for (x, z) in ((2, 3), (3, 7), (8, 2), (4, 5)):
    put(x, 0, z, B + "moist_carpet_puddle")
fill(7, 0, 7, 9, 0, 9, B + "soaked_carpet")
put(7, 0, 6, B + "moist_carpet_puddle")
# fixtures set into the ceiling grid
for (x, z) in ((2, 2), (2, 5), (2, 8), (5, 2), (5, 5), (5, 8), (8, 2), (8, 5), (8, 8)):
    put(x, 5, z, B + "fluorescent_light")
# vanilla comparison blocks along the outside of the north wall
put(1, 1, -2, "minecraft:smooth_sandstone")
put(2, 1, -2, "minecraft:sandstone")
put(3, 1, -2, "minecraft:yellow_wool")
put(7, 1, -2, "minecraft:stone_bricks")
put(8, 1, -2, "minecraft:iron_block")
put(9, 1, -2, "minecraft:white_concrete")

# ---------------------------------------------------------------- Level 2 corridor (x 14..18, z 0..14)
C = B + "level2_concrete"
fill(14, 0, 0, 18, 0, 14, C)                                  # floor
fill(14, 1, 0, 14, 5, 14, C)                                  # west wall
fill(18, 1, 0, 18, 5, 14, C)                                  # east wall
fill(14, 6, 0, 18, 6, 14, C)                                  # ceiling
fill(15, 1, 14, 17, 5, 14, C)                                 # dead end at the south
put(16, 6, 3, B + "fluorescent_light")
put(16, 6, 10, B + "fluorescent_light")
# a side passage through the east wall at the end (pipes turn into it)
fill(18, 1, 11, 18, 3, 12, "minecraft:air")
fill(19, 0, 10, 22, 0, 13, C)
fill(19, 4, 10, 22, 6, 13, C)
fill(19, 1, 10, 22, 3, 10, C)
fill(19, 1, 13, 22, 3, 13, C)
fill(23, 0, 10, 23, 6, 13, C)

P = B + "pipe"
# main run along the west wall, 4 high, from the open north end to z=12, then it turns east
fill(15, 4, 0, 15, 4, 12, P)
put(15, 4, 5, B + "pipe_valve", facing="east")               # inline valve, wheel faces the corridor
put(15, 4, 10, P, leaking="true")                            # leaking joint (wet collar + drip)
fill(16, 4, 12, 17, 4, 12, P)                                 # elbow at (15,4,12) turning east
put(17, 4, 11, P)                                             # elbow at (17,4,12) turning north
put(17, 3, 11, P)                                             # ...and down
fill(18, 3, 11, 21, 3, 11, P)                                 # out through the side passage
# a second, lower run on the west wall with a riser up into the main run (tee)
fill(15, 2, 0, 15, 2, 7, P)
put(15, 3, 7, P)
put(15, 2, 3, B + "pipe_gauge", facing="east")               # pressure gauge facing the corridor
# ceiling run down the middle, dropping into the main run, with a branch into the east wall
fill(16, 5, 0, 16, 5, 8, P)
put(16, 4, 8, P)                                              # drop: tee into the main run at (15,4,8)
put(17, 5, 8, P)                                              # branch east -> wall flange
# vanilla comparison: iron block, stone bricks, smooth stone set into the east wall at eye height
put(18, 2, 2, "minecraft:iron_block")
put(18, 2, 4, "minecraft:stone_bricks")
put(18, 2, 6, "minecraft:smooth_stone")
put(18, 2, 8, "minecraft:polished_andesite")

PIPES = {B + "pipe", B + "pipe_valve", B + "pipe_gauge"}


def world():
    w = {}
    for (x1, y1, z1, x2, y2, z2, b, props) in OPS:
        for x in range(min(x1, x2), max(x1, x2) + 1):
            for y in range(min(y1, y2), max(y1, y2) + 1):
                for z in range(min(z1, z2), max(z1, z2) + 1):
                    if b == "minecraft:air":
                        w.pop((x, y, z), None)
                    else:
                        w[(x, y, z)] = (b, dict(props))
    return w


DIRS = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0),
        "up": (0, 1, 0), "down": (0, -1, 0)}
OPP = {"north": "south", "south": "north", "west": "east", "east": "west", "up": "down", "down": "up"}
FULL = lambda b: b is not None and b[0] not in PIPES and "fluorescent" not in b[0]
ORDER = ["north", "south", "west", "east", "up", "down"]
VALUES_ORDER = ["down", "up", "north", "south", "west", "east"]  # Direction.values() order


def connect(w, pos):
    props = {}
    pipes = []
    for d in VALUES_ORDER:
        dx, dy, dz = DIRS[d]
        n = w.get((pos[0] + dx, pos[1] + dy, pos[2] + dz))
        isp = n is not None and n[0] in PIPES
        props[d] = "pipe" if isp else "none"
        if isp:
            pipes.append(d)
    if len(pipes) >= 2:
        return props

    def wall(d):
        dx, dy, dz = DIRS[d]
        return FULL(w.get((pos[0] + dx, pos[1] + dy, pos[2] + dz)))
    only = pipes[0] if pipes else None
    choice = None
    if only and wall(OPP[only]):
        choice = OPP[only]
    if choice is None:
        for d in ORDER:
            if d != only and wall(d):
                choice = d
                break
    if choice:
        props[choice] = "wall"
    return props


def joint(props, pos):
    on = [d for d in ORDER if props[d] != "none"]
    axes = {"north": 2, "south": 2, "west": 0, "east": 0, "up": 1, "down": 1}
    if len(on) != 2 or axes[on[0]] != axes[on[1]]:
        return "fitting"
    if props.get("leaking") == "true" or pos[axes[on[0]]] % 4 == 0:
        return "collar"
    return "straight"


def main():
    mode = sys.argv[1]
    w = world()
    if mode == "cube":
        for (x, y, z), (b, props) in sorted(w.items()):
            if b in PIPES:
                props = dict(props, **connect(w, (x, y, z)))
            if b == B + "pipe":
                props.setdefault("leaking", "false")
                props["joint"] = joint(props, (x, y, z))
            ps = " ".join(f"{k}={v}" for k, v in props.items())
            light = " --light 15" if b.endswith("fluorescent_light") else ""
            print(f"add {x} {y} {z} block {b} {ps}{light}".rstrip())
    else:
        for (x1, y1, z1, x2, y2, z2, b, props) in OPS:
            st = ("[" + ",".join(f"{k}={v}" for k, v in props.items()) + "]") if props else ""
            if (x1, y1, z1) == (x2, y2, z2):
                print(f"/setblock ~{x1} ~{y1} ~{z1} {b}{st}")
            else:
                print(f"/fill ~{x1} ~{y1} ~{z1} ~{x2} ~{y2} ~{z2} {b}{st}")


if __name__ == "__main__":
    main()
