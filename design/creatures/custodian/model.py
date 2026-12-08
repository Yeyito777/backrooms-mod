#!/usr/bin/env python3
"""The Custodian's model and animations: prints the cube entity JSON (pipe into `cube entity set backrooms:custodian`).

Run `cube entity uvpack backrooms:custodian` after setting it (keeps painted pixels), then paint.py.
Model space is the game's: pixels, y down, ground at y 24, front -z, +x = the creature's left.

A night janitor far too tall for the building: long legs in faded coveralls, the back bent so the head (a peaked
cap pulled low over a long pale face) hangs forward under the ceiling. Its long arms reach down to the push bar of
a yellow mop bucket on casters that it pushes in front of it; its right hand also holds the mop, whose head sits in
the wringer. A ring of keys hangs from its belt.
"""
import json

STOOP = 30  # forward lean of the torso at the hip, degrees
ARM = -STOOP - 6  # arms hang a few degrees forward of straight down in the world
LEG = 26  # leg length: it stands tall


def k(t, v, cr=True):
    return [round(t, 3), v, "catmullrom"] if cr else [round(t, 3), v]


def arm(side):
    s = -1 if side == 'right' else 1
    m = {"mirror": True} if side == 'left' else {}
    part = {
        "pivot": [6.5 * s, -18, 0], "rotation": [ARM, 0, 2 * s],
        "cubes": [{"uv": [0, 0], "from": [-1.5, -1, -1.5], "size": [3, 22, 3], **m}],
    }
    if side == 'right':
        # the mop, gripped near the middle: the head down in the bucket's wringer, the handle up past its shoulder
        part["children"] = {"mop": {
            "pivot": [0, 20, 0], "rotation": [-14, 0, -14],
            "cubes": [
                {"uv": [0, 0], "from": [-0.5, -22, -0.5], "size": [1, 36, 1]},   # handle
                {"uv": [0, 0], "from": [-1.5, 14, -1.5], "size": [3, 1, 3]},     # clamp
                {"uv": [0, 0], "from": [-2.5, 15, -2.5], "size": [5, 5, 5]},     # wet strands
            ],
        }}
    return part


def leg(side):
    s = -1 if side == 'right' else 1
    m = {"mirror": True} if side == 'left' else {}
    return {"pivot": [2.5 * s, 24 - LEG, 2],
            "cubes": [{"uv": [0, 0], "from": [-1.5, 0, -1.5], "size": [3, LEG - 2, 3], **m},
                      {"uv": [0, 0], "from": [-1.5, LEG - 2, -3.5], "size": [3, 2, 5], **m}]}   # work boot


HIP = 24 - LEG

parts = {
    "body": {
        "pivot": [0, HIP, 2], "rotation": [STOOP, 0, 0],
        "cubes": [
            {"uv": [0, 0], "from": [-5, -20, -3], "size": [10, 20, 6]},    # coveralls
        ],
        "children": {
            "head": {
                # the neck pushes forward out of the shoulders; the face looks ahead from under the cap's brim
                "pivot": [0, -20, -1], "rotation": [-STOOP + 12, 0, 0],
                "cubes": [
                    {"uv": [0, 0], "from": [-1.5, -3, -2], "size": [3, 3, 3]},       # neck
                    {"uv": [0, 0], "from": [-3, -12, -4], "size": [6, 10, 6]},       # long head
                    {"uv": [0, 0], "from": [-3.5, -13, -4.5], "size": [7, 3, 7]},    # cap
                    {"uv": [0, 0], "from": [-3.5, -11, -7.5], "size": [7, 1, 3]},    # brim
                ],
            },
            "keys": {
                # a ring of keys on its belt, right hip: a plane that swings as it walks
                "pivot": [-4.5, -1, -1], "rotation": [0, 0, 6],
                "cubes": [{"uv": [0, 0], "from": [0, 0, -1.5], "size": [0, 5, 3]}],
            },
            "right_arm": arm('right'),
            "left_arm": arm('left'),
        },
    },
    "right_leg": leg('right'),
    "left_leg": leg('left'),
    "bucket": {
        # a yellow mop bucket on four casters with the wringer on top and the push bar at the back
        "pivot": [0, 24, -16],
        "cubes": [
            {"uv": [0, 0], "from": [-7, -13, -7], "size": [14, 11, 13]},    # tub
            {"uv": [0, 0], "from": [-6, -17, -6], "size": [12, 4, 6]},      # wringer
            {"uv": [0, 0], "from": [-6.5, -22, 5.5], "size": [1, 9, 1]},    # push bar, right post
            {"uv": [0, 0], "from": [5.5, -22, 5.5], "size": [1, 9, 1]},     # push bar, left post
            {"uv": [0, 0], "from": [-6.5, -23, 5.5], "size": [13, 1, 1]},   # push bar
            {"uv": [0, 0], "from": [-6, -2, -6], "size": [2, 2, 2]},        # casters
            {"uv": [0, 0], "from": [4, -2, -6], "size": [2, 2, 2]},
            {"uv": [0, 0], "from": [-6, -2, 3], "size": [2, 2, 2]},
            {"uv": [0, 0], "from": [4, -2, 3], "size": [2, 2, 2]},
        ],
    },
}

# idle: it rests on the push bar. A slow breath through the bent back; the head turns a little, listening.
idle = {"length": 8.0, "loop": True, "bones": {
    "body": {"rotation": [k(0, [0, 0, 0]), k(4.0, [-2, 0, 0]), k(8.0, [0, 0, 0])]},
    "head": {"rotation": [k(0, [0, 0, 0]), k(2.0, [2, 8, 0]), k(4.0, [0, 0, 0]), k(6.0, [3, -10, 2]), k(8.0, [0, 0, 0])]},
    "right_arm": {"rotation": [k(0, [0, 0, 0]), k(4.0, [2, 0, 0]), k(8.0, [0, 0, 0])]},
    "left_arm": {"rotation": [k(0, [0, 0, 0]), k(4.0, [2, 0, 0]), k(8.0, [0, 0, 0])]},
    "keys": {"rotation": [k(0, [0, 0, 0]), k(4.0, [0, 0, 2]), k(8.0, [0, 0, 0])]},
}}

# walk: long slow strides, the bucket rolling ahead under its hands, a dip on each step, the keys swinging.
W = 2.0
L = 18
walk = {"length": W, "loop": True, "bones": {
    "right_leg": {"rotation": [k(0, [L, 0, 0]), k(W / 2, [-L, 0, 0]), k(W, [L, 0, 0])]},
    "left_leg": {"rotation": [k(0, [-L, 0, 0]), k(W / 2, [L, 0, 0]), k(W, [-L, 0, 0])]},
    "root": {"position": [k(0, [0, -0.8, 0]), k(W / 4, [0, 0, 0]), k(W / 2, [0, -0.8, 0]), k(3 * W / 4, [0, 0, 0]),
                          k(W, [0, -0.8, 0])]},
    "body": {"rotation": [k(0, [0, 0, 1.5]), k(W / 2, [0, 0, -1.5]), k(W, [0, 0, 1.5])]},
    "head": {"rotation": [k(0, [1.5, 0, -1]), k(W / 4, [-1, 0, 0]), k(W / 2, [1.5, 0, 1]), k(3 * W / 4, [-1, 0, 0]),
                          k(W, [1.5, 0, -1])]},
    "keys": {"rotation": [k(0, [8, 0, 0]), k(W / 2, [-8, 0, 0]), k(W, [8, 0, 0])]},
}}

# notice (1.2 s, holds): a mess somewhere. It straightens a little and lifts its head, the face turning to find it.
N = 1.2
notice = {"length": N, "loop": False, "bones": {
    "body": {"rotation": [k(0, [0, 0, 0]), k(0.5, [-7, 0, 0]), k(N, [-8, 0, 0])]},
    "head": {"rotation": [k(0, [0, 0, 0]), k(0.4, [-14, 10, 0]), k(0.8, [-16, -6, 0]), k(N, [-14, 0, 0])]},
    "right_arm": {"rotation": [k(0, [0, 0, 0]), k(0.5, [6, 0, 0]), k(N, [7, 0, 0])]},
    "left_arm": {"rotation": [k(0, [0, 0, 0]), k(0.5, [6, 0, 0]), k(N, [7, 0, 0])]},
}}

# mop (1.6 s loop): it lifts the mop out of the bucket and swabs the floor beside it, side to side.
M = 1.6
MOP_DOWN = [-30, 0, 0]
mop = {"length": M, "loop": True, "bones": {
    "body": {"rotation": [k(0, [6, 0, 0]), k(M / 2, [6, -6, 0]), k(M, [6, 0, 0])]},
    "right_arm": {"rotation": [k(0, [-24, 14, -22]), k(M / 2, [-24, -14, 4]), k(M, [-24, 14, -22])]},
    "mop": {"rotation": [k(0, [-20, 0, 22]), k(M / 2, [-20, 0, 0]), k(M, [-20, 0, 22])]},
    "head": {"rotation": [k(0, [10, -6, 0]), k(M / 2, [10, 6, 0]), k(M, [10, -6, 0])]},
}}

# windup (1.0 s, holds): the mop comes up out of the bucket and back over its shoulder, dripping.
WU = 1.0
UP = [-150, 0, -10]
windup = {"length": WU, "loop": False, "bones": {
    "body": {"rotation": [k(0, [0, 0, 0]), k(0.5, [-10, 0, 0]), k(WU, [-14, 0, 0])]},
    "head": {"rotation": [k(0, [0, 0, 0]), k(0.5, [-6, 0, 0]), k(WU, [-8, 0, 0])]},
    "right_arm": {"rotation": [k(0, [0, 0, 0]), k(0.5, [-110, 0, -6]), k(WU, UP)]},
    "mop": {"rotation": [k(0, [0, 0, 0]), k(0.5, [20, 0, 16]), k(WU, [30, 0, 16])]},
    "left_arm": {"rotation": [k(0, [0, 0, 0]), k(0.5, [-20, 0, 0]), k(WU, [-24, 0, 0])]},
}}

# strike (0.6 s): from the windup pose the mop comes down hard in front of it, then it settles back to the bar.
ST = 0.6
strike = {"length": ST, "loop": False, "bones": {
    "body": {"rotation": [k(0, [-14, 0, 0], False), k(0.12, [14, 0, 0], False), k(0.3, [12, 0, 0]), k(ST, [0, 0, 0])]},
    "head": {"rotation": [k(0, [-8, 0, 0], False), k(0.12, [6, 0, 0], False), k(0.3, [5, 0, 0]), k(ST, [0, 0, 0])]},
    "right_arm": {"rotation": [k(0, UP, False), k(0.12, [-40, 0, 4], False), k(0.3, [-36, 0, 2]), k(ST, [0, 0, 0])]},
    "mop": {"rotation": [k(0, [30, 0, 16], False), k(0.12, [-10, 0, 10], False), k(0.3, [-8, 0, 8]), k(ST, [0, 0, 0])]},
    "left_arm": {"rotation": [k(0, [-24, 0, 0], False), k(0.12, [-10, 0, 0], False), k(ST, [0, 0, 0])]},
}}

model = {
    "texture": "backrooms:entity/custodian/custodian",
    "texture_size": [64, 64],
    "hitbox": [0.9, 2.9],
    "shadow": 0.6,
    "parts": parts,
    "animations": {"idle": idle, "walk": walk, "notice": notice, "mop": mop, "windup": windup, "strike": strike},
}

if __name__ == '__main__':
    print(json.dumps(model, indent=1))
