#!/usr/bin/env python3
"""The Night Watchman's model and animations: prints the cube entity JSON (pipe into `cube entity set
backrooms:night_watchman`). Run `cube entity uvpack backrooms:night_watchman --size 128x64` after, then paint.py.
Model space is the game's: pixels, y down, ground at y 24, front -z, +x = the creature's left.

A tall, narrow figure in a long dark oilskin watch coat, its face lost in a deep hood. Its right arm is held out
in front of it, a tin bull's-eye lantern hanging from the fist with its round lens forward; the left hand carries a
short truncheon. It never hurries.
"""
import json

LEG = 19          # hip to sole
HIP = 24 - LEG    # y of the hip pivot
TORSO = 16        # hip to shoulder
SH = HIP - TORSO  # shoulder line
REACH = -62       # the lantern arm's forward lift (rotation x, negative = forward/up)
ARM = 14


def k(t, v, cr=True):
    return [round(t, 3), v, "catmullrom"] if cr else [round(t, 3), v]


def leg(side):
    s = -1 if side == 'right' else 1
    m = {"mirror": True} if side == 'left' else {}
    return {"pivot": [2.2 * s, HIP, 0.5],
            "cubes": [{"uv": [0, 0], "from": [-1.5, 0, -1.5], "size": [3, LEG - 2, 3], **m},
                      {"uv": [0, 0], "from": [-1.5, LEG - 2, -3.5], "size": [3, 2, 5], **m}]}   # boot


parts = {
    "body": {
        "pivot": [0, HIP, 0.5],
        "cubes": [
            {"uv": [0, 0], "from": [-4.5, -TORSO, -3], "size": [9, TORSO, 6]},     # coat, chest to hip
            {"uv": [0, 0], "from": [-5, -TORSO, -3.5], "size": [10, 3, 7], "inflate": 0.1},   # shoulder cape
        ],
        "children": {
            "skirt": {
                # the coat's long skirt, hip to shin; the legs swing inside it
                "pivot": [0, 0, 0],
                "cubes": [{"uv": [0, 0], "from": [-5, 0, -3.5], "size": [10, 13, 7], "inflate": 0.1}],
            },
            "head": {
                "pivot": [0, -TORSO, -0.5],
                "cubes": [
                    {"uv": [0, 0], "from": [-3.5, -8, -4], "size": [7, 8, 7]},      # hood
                    {"uv": [0, 0], "from": [-3.5, -8, -5], "size": [7, 1, 1]},      # hood's peak over the face
                    {"uv": [0, 0], "from": [-2.5, -3, 3.5], "size": [5, 4, 1]},     # hood's fall down the back
                ],
            },
            "right_arm": {
                # held out in front, the lantern hanging from the fist
                "pivot": [-6, -TORSO + 2, 0], "rotation": [REACH, 0, 4],
                "cubes": [{"uv": [0, 0], "from": [-1.5, -1, -1.5], "size": [3, ARM, 3]}],
                "children": {
                    "lantern": {
                        # hangs straight down from the hand whatever the arm does (the walk sways it a little)
                        "pivot": [0, ARM - 0.5, 0], "rotation": [-REACH, 0, -4],
                        "cubes": [
                            {"uv": [0, 0], "from": [-0.5, 0, -0.5], "size": [1, 2, 1]},       # bail
                            {"uv": [0, 0], "from": [-1.5, 2, -1.5], "size": [3, 1, 3]},       # chimney cap
                            {"uv": [0, 0], "from": [-1, 3, -1], "size": [2, 1, 2]},           # chimney
                            {"uv": [0, 0], "from": [-2.5, 4, -2.5], "size": [5, 7, 5]},       # tin body
                            {"uv": [0, 0], "from": [-1.5, 5, -3.5], "size": [3, 4, 1]},       # lens
                            {"uv": [0, 0], "from": [-2, 11, -2], "size": [4, 1, 4]},          # base
                        ],
                    },
                },
            },
            "left_arm": {
                "pivot": [6, -TORSO + 2, 0], "rotation": [4, 0, -3],
                "cubes": [{"uv": [0, 0], "from": [-1.5, -1, -1.5], "size": [3, ARM, 3], "mirror": True}],
                "children": {
                    "truncheon": {
                        # gripped near one end, hanging down and a little forward
                        "pivot": [0, ARM - 1, 0], "rotation": [-12, 0, 0],
                        "cubes": [{"uv": [0, 0], "from": [-0.5, -2, -0.5], "size": [1, 10, 1]}],
                    },
                },
            },
        },
    },
    "right_leg": leg('right'),
    "left_leg": leg('left'),
}

# idle: it stands with the lantern out. A slow breath; the hood turns a little; the lantern settles on its bail.
idle = {"length": 6.0, "loop": True, "bones": {
    "body": {"rotation": [k(0, [0, 0, 0]), k(3.0, [-1.5, 0, 0]), k(6.0, [0, 0, 0])]},
    "head": {"rotation": [k(0, [0, 0, 0]), k(2.0, [0, 10, 0]), k(3.5, [2, 0, 0]), k(5.0, [0, -9, 0]), k(6.0, [0, 0, 0])]},
    "lantern": {"rotation": [k(0, [0, 0, 1]), k(1.5, [1.5, 0, -1]), k(3.0, [0, 0, 1]), k(4.5, [-1.5, 0, -1]), k(6.0, [0, 0, 1])]},
}}

# walk: slow measured strides. The lantern swings a little on its bail with each step; the truncheon too.
W = 2.2
L = 16
walk = {"length": W, "loop": True, "bones": {
    "right_leg": {"rotation": [k(0, [L, 0, 0]), k(W / 2, [-L, 0, 0]), k(W, [L, 0, 0])]},
    "left_leg": {"rotation": [k(0, [-L, 0, 0]), k(W / 2, [L, 0, 0]), k(W, [-L, 0, 0])]},
    "skirt": {"rotation": [k(0, [3, 0, 0]), k(W / 4, [-2, 0, 0]), k(W / 2, [3, 0, 0]), k(3 * W / 4, [-2, 0, 0]), k(W, [3, 0, 0])]},
    "root": {"position": [k(0, [0, -0.6, 0]), k(W / 4, [0, 0, 0]), k(W / 2, [0, -0.6, 0]), k(3 * W / 4, [0, 0, 0]), k(W, [0, -0.6, 0])]},
    "body": {"rotation": [k(0, [0, 2, 1]), k(W / 2, [0, -2, -1]), k(W, [0, 2, 1])]},
    "lantern": {"rotation": [k(0, [6, 0, 3]), k(W / 4, [0, 0, 0]), k(W / 2, [6, 0, -3]), k(3 * W / 4, [0, 0, 0]), k(W, [6, 0, 3])]},
    "left_arm": {"rotation": [k(0, [-10, 0, 0]), k(W / 2, [12, 0, 0]), k(W, [-10, 0, 0])]},
    "truncheon": {"rotation": [k(0, [8, 0, 0]), k(W / 2, [-8, 0, 0]), k(W, [8, 0, 0])]},
}}

# sweep: searching, standing: the lantern arm swings slowly left and right, the hood following it.
S = 4.0
sweep = {"length": S, "loop": True, "bones": {
    "right_arm": {"rotation": [k(0, [0, 0, 0]), k(S / 4, [0, -30, 0]), k(3 * S / 4, [0, 30, 0]), k(S, [0, 0, 0])]},
    "lantern": {"rotation": [k(0, [0, 0, 0]), k(S / 4, [0, 30, 0]), k(3 * S / 4, [0, -30, 0]), k(S, [0, 0, 0])]},
    "head": {"rotation": [k(0, [0, 0, 0]), k(S / 4, [0, 28, 0]), k(3 * S / 4, [0, -28, 0]), k(S, [0, 0, 0])]},
}}

# found: the lantern comes up toward you, held high, and the other arm points at you, the truncheon along it. Holds.
F = 1.6
found = {"length": F, "loop": False, "bones": {
    "right_arm": {"rotation": [k(0, [0, 0, 0]), k(0.4, [-40, 0, 8]), k(F, [-40, 0, 8])]},
    "lantern": {"rotation": [k(0, [0, 0, 0]), k(0.4, [40, 0, -8]), k(0.9, [46, 0, -8]), k(F, [40, 0, -8])]},
    "head": {"rotation": [k(0, [0, 0, 0]), k(0.3, [-8, 0, 0]), k(F, [-8, 0, 0])]},
    "left_arm": {"rotation": [k(0, [0, 0, 0]), k(0.55, [-88, 0, 0]), k(F, [-88, 0, 0])]},
    "truncheon": {"rotation": [k(0, [0, 0, 0]), k(0.55, [10, 0, 0]), k(F, [10, 0, 0])]},
}}

# clock: at a station it stops, lifts the lantern to look at something on the pillar, the left hand turns a key.
C = 2.4
clock = {"length": C, "loop": False, "bones": {
    "right_arm": {"rotation": [k(0, [0, 0, 0]), k(0.4, [-14, 0, 0]), k(2.0, [-14, 0, 0]), k(C, [0, 0, 0])]},
    "lantern": {"rotation": [k(0, [0, 0, 0]), k(0.4, [14, 0, 0]), k(2.0, [14, 0, 0]), k(C, [0, 0, 0])]},
    "head": {"rotation": [k(0, [0, 0, 0]), k(0.4, [10, 0, 0]), k(2.0, [10, 0, 0]), k(C, [0, 0, 0])]},
    "left_arm": {"rotation": [k(0, [0, 0, 0]), k(0.6, [-70, 0, 8]), k(1.0, [-70, 25, 8]), k(1.4, [-70, -5, 8]),
                              k(1.9, [-70, 0, 8]), k(C, [0, 0, 0])]},
}}

# windup: the truncheon comes up over its shoulder (holds, the time to step back).
U = 0.8
windup = {"length": U, "loop": False, "bones": {
    "left_arm": {"rotation": [k(0, [0, 0, 0]), k(0.5, [-160, 0, -10]), k(U, [-165, 0, -10])]},
    "truncheon": {"rotation": [k(0, [0, 0, 0]), k(0.5, [20, 0, 0]), k(U, [24, 0, 0])]},
    "body": {"rotation": [k(0, [0, 0, 0]), k(0.5, [0, -14, 0]), k(U, [0, -16, 0])]},
}}

# strike: from the windup, down in front of it, then back.
T = 0.6
strike = {"length": T, "loop": False, "bones": {
    "left_arm": {"rotation": [k(0, [-165, 0, -10], False), k(0.12, [-40, 0, 10], False), k(T, [0, 0, 0])]},
    "truncheon": {"rotation": [k(0, [24, 0, 0], False), k(0.12, [-20, 0, 0], False), k(T, [0, 0, 0])]},
    "body": {"rotation": [k(0, [0, -16, 0], False), k(0.12, [6, 12, 0], False), k(T, [0, 0, 0])]},
}}

model = {
    "texture": "backrooms:entity/night_watchman/night_watchman",
    "texture_size": [128, 64],
    "glow": "backrooms:entity/night_watchman/night_watchman_glow",
    "hitbox": [0.7, 2.6],
    "shadow": 0.5,
    "parts": parts,
    "animations": {"idle": idle, "walk": walk, "sweep": sweep, "found": found, "clock": clock,
                   "windup": windup, "strike": strike},
}
print(json.dumps(model, indent=1))
