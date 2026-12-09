#!/usr/bin/env python3
"""The Plumber's model and animations: prints the cube entity JSON (pipe into `cube entity set backrooms:plumber`).
Run `cube entity uvpack backrooms:plumber --size 128x64` after, then paint.py.
Model space is the game's: pixels, y down, ground at y 24, front -z, +x = the creature's left.

A long, gaunt figure in a sweat-dark canvas boiler suit and a leather tool apron, stooped under Level 2's pipes
(the line's pipe hangs about 36 px over the floor). Its left hand is raised flat to the pipe overhead: it walks the
line by touch. The right hand drags a pipe wrench nearly as long as its leg. Under the peak of its cap, where a face
should be, is a round pressure dial with a red needle; the needle climbs when it hears something.
"""
import json

LEG = 14          # hip to sole
HIP = 24 - LEG    # y of the hip pivot (10)
TORSO = 12        # hip to shoulder
ARM = 13
WR = 8            # the wrench's handle
LEAN = 14         # the body's stoop (rotation x, positive = forward)
UP = -152         # the left arm raised to the pipe overhead (rotation x)


def k(t, v, cr=True):
    return [round(t, 3), v, "catmullrom"] if cr else [round(t, 3), v]


def leg(side):
    s = -1 if side == 'right' else 1
    m = {"mirror": True} if side == 'left' else {}
    return {"pivot": [2.0 * s, HIP, 0.5],
            "cubes": [{"uv": [0, 0], "from": [-1.5, 0, -1.5], "size": [3, LEG - 2, 3], **m},
                      {"uv": [0, 0], "from": [-1.5, LEG - 2, -3.5], "size": [3, 2, 5], **m}]}   # work boot


parts = {
    "body": {
        "pivot": [0, HIP, 0.5], "rotation": [LEAN, 0, 0],
        "cubes": [
            {"uv": [0, 0], "from": [-4, -TORSO, -2], "size": [8, TORSO, 4]},              # boiler suit
            {"uv": [0, 0], "from": [-3.5, -TORSO + 3, -2.6], "size": [7, 10, 0]},          # leather apron
            {"uv": [0, 0], "from": [-4.5, -1.5, -2.5], "size": [9, 2, 5], "inflate": 0.05},   # tool belt
        ],
        "children": {
            "head": {
                # pushed forward on a long neck, under the pipe
                "pivot": [0, -TORSO, -1], "rotation": [-LEAN + 4, 0, 0],
                "cubes": [
                    {"uv": [0, 0], "from": [-1, -2, -1], "size": [2, 2, 2]},             # neck
                    {"uv": [0, 0], "from": [-3, -8, -3.5], "size": [6, 6, 6]},          # head
                    {"uv": [0, 0], "from": [-3.5, -9, -4], "size": [7, 2, 7]},          # flat cap
                    {"uv": [0, 0], "from": [-3, -7.5, -6], "size": [6, 1, 2]},          # its peak
                    {"uv": [0, 0], "from": [-2.5, -7, -4.5], "size": [5, 5, 1]},        # the dial's brass bezel
                ],
                "children": {
                    "needle": {
                        # from the dial's middle; rotation z swings it (0 = resting at the left stop)
                        "pivot": [0, -4.5, -4.6], "rotation": [0, 0, -60],
                        "cubes": [{"uv": [0, 0], "from": [-0.5, -2, 0], "size": [1, 2, 0]}],
                    },
                },
            },
            "left_arm": {
                # raised flat to the pipe overhead
                "pivot": [5, -TORSO + 1.5, 0], "rotation": [UP - LEAN, 0, -8],
                "cubes": [{"uv": [0, 0], "from": [-1, -1, -1.5], "size": [3, ARM, 3], "mirror": True}],
                "children": {
                    "left_hand": {
                        # the palm, opened flat against the iron
                        "pivot": [0.5, ARM - 1, 0],
                        "cubes": [{"uv": [0, 0], "from": [-1.5, 0, -2], "size": [4, 1, 4], "mirror": True}],
                    },
                },
            },
            "right_arm": {
                "pivot": [-5, -TORSO + 1.5, 0], "rotation": [-LEAN + 6, 0, 6],
                "cubes": [{"uv": [0, 0], "from": [-2, -1, -1.5], "size": [3, ARM, 3]}],
                "children": {
                    "wrench": {
                        # gripped at the handle's end, the jaw hanging at the floor behind the hand
                        "pivot": [-0.5, ARM - 1, 0], "rotation": [16, 0, -6],
                        "cubes": [
                            {"uv": [0, 0], "from": [-0.5, -1, -0.5], "size": [1, WR, 1]},      # handle
                            {"uv": [0, 0], "from": [-1, 2, -1], "size": [2, 3, 2], "inflate": 0.05},  # grip wrap
                            {"uv": [0, 0], "from": [-1, WR - 1, -2], "size": [2, 3, 4]},       # the jaw's body
                            {"uv": [0, 0], "from": [-1, WR + 2, -4.5], "size": [2, 2, 3]},     # hook jaw
                            {"uv": [0, 0], "from": [-1, WR - 2, -4.5], "size": [2, 3, 2]},     # heel jaw
                            {"uv": [0, 0], "from": [-0.5, WR - 4, -0.5], "size": [1, 3, 1], "inflate": 0.25},  # knurled nut
                        ],
                    },
                },
            },
        },
    },
    "right_leg": leg('right'),
    "left_leg": leg('left'),
}


def needle(at):
    """Needle swing from its rest at the left stop: 120 is the red."""
    return [0, 0, at]


# Keyframes add to the rest pose above (body leaning LEAN, the left arm raised to the pipe, the right arm hanging).
Z = [0, 0, 0]

# idle: hand on the pipe, a slow breath, the head tipped to the iron; the needle trembles near its stop.
idle = {"length": 5.0, "loop": True, "bones": {
    "body": {"rotation": [k(0, Z), k(2.5, [2, 0, 0]), k(5.0, Z)]},
    "head": {"rotation": [k(0, Z), k(1.5, [0, 8, 6]), k(3.5, [-2, -6, 4]), k(5.0, Z)]},
    "needle": {"rotation": [k(0, needle(4)), k(1.2, needle(9)), k(2.0, needle(5)), k(3.4, needle(11)), k(5.0, needle(4))]},
}}

# walk: slow long strides, the hand sliding along the pipe; the wrench swings a little behind the hand.
W = 2.4
L = 18
walk = {"length": W, "loop": True, "bones": {
    "right_leg": {"rotation": [k(0, [L, 0, 0]), k(W / 2, [-L, 0, 0]), k(W, [L, 0, 0])]},
    "left_leg": {"rotation": [k(0, [-L, 0, 0]), k(W / 2, [L, 0, 0]), k(W, [-L, 0, 0])]},
    "root": {"position": [k(0, [0, -0.5, 0]), k(W / 4, [0, 0, 0]), k(W / 2, [0, -0.5, 0]), k(3 * W / 4, [0, 0, 0]), k(W, [0, -0.5, 0])]},
    "body": {"rotation": [k(0, [0, 3, 1]), k(W / 2, [0, -3, -1]), k(W, [0, 3, 1])]},
    "left_arm": {"rotation": [k(0, [3, 0, 0]), k(W / 2, [-3, 0, 2]), k(W, [3, 0, 0])]},
    "right_arm": {"rotation": [k(0, [8, 0, 0]), k(W / 2, [-6, 0, 0]), k(W, [8, 0, 0])]},
    "wrench": {"rotation": [k(0, [-6, 0, 0]), k(W / 2, [6, 0, 0]), k(W, [-6, 0, 0])]},
    "needle": {"rotation": [k(0, needle(5)), k(W / 2, needle(8)), k(W, needle(5))]},
}}

# tap: the wrench comes up to the pipe, two knocks on the iron, and down again. The knocks land at 0.45 and 0.7 s.
T = 1.3
UPR = [-150, 0, 4]          # the right arm up from hanging: the wrench's jaw at the pipe
UPK = [-138, 0, 4]          # drawn back a little between knocks
WUP = [-86, 0, 6]           # the wrench turned to lie along the pipe
tap = {"length": T, "loop": False, "bones": {
    "right_arm": {"rotation": [k(0, Z), k(0.3, UPR), k(0.42, UPK, False), k(0.45, UPR, False),
                               k(0.67, UPK, False), k(0.7, UPR, False), k(0.95, UPR), k(T, Z)]},
    "wrench": {"rotation": [k(0, Z), k(0.3, WUP), k(0.95, WUP), k(T, Z)]},
    "head": {"rotation": [k(0, Z), k(0.35, [-2, 0, 12]), k(1.0, [-2, 0, 12]), k(T, Z)]},
}}

# listen: it goes still, the side of its head to the pipe; the needle climbs into the red. Holds.
LI = 1.5
listen = {"length": LI, "loop": False, "bones": {
    "head": {"rotation": [k(0, Z), k(0.4, [-14, 0, 26]), k(LI, [-16, 0, 28])]},
    "body": {"rotation": [k(0, Z), k(0.4, [-4, 0, 4]), k(LI, [-4, 0, 4])]},
    "needle": {"rotation": [k(0, needle(6)), k(0.3, needle(30)), k(0.8, needle(70)), k(1.1, needle(110)), k(1.3, needle(104)),
                            k(LI, needle(116))]},
}}

# found: one hard blow of the wrench on the pipe (lands at 0.35 s); the head comes round to you. Holds.
F = 0.9
found = {"length": F, "loop": False, "bones": {
    "right_arm": {"rotation": [k(0, Z), k(0.25, [-140, 0, 14]), k(0.35, UPR, False), k(F, [-150, 0, 8])]},
    "wrench": {"rotation": [k(0, Z), k(0.25, [-46, 0, 6]), k(0.35, WUP, False), k(F, [-76, 0, 6])]},
    "head": {"rotation": [k(0, [-16, 0, 28]), k(0.4, [2, 0, 0]), k(F, [2, 0, 0])]},
    "needle": {"rotation": [k(0, needle(116)), k(F, needle(120))]},
}}

# windup: the wrench drawn back low across its right side (the ceiling is too low to raise it). Holds.
U = 0.9
windup = {"length": U, "loop": False, "bones": {
    "right_arm": {"rotation": [k(0, Z), k(0.6, [-62, 60, 34]), k(U, [-64, 64, 36])]},
    "wrench": {"rotation": [k(0, Z), k(0.6, [-56, 0, -14]), k(U, [-58, 0, -16])]},
    "body": {"rotation": [k(0, Z), k(0.6, [0, 34, 0]), k(U, [0, 38, 0])]},
    "needle": {"rotation": [k(0, needle(116)), k(U, needle(120))]},
}}

# strike: the wrench swept across in front of it, from the windup's pose.
S = 0.6
strike = {"length": S, "loop": False, "bones": {
    "right_arm": {"rotation": [k(0, [-64, 64, 36], False), k(0.14, [-72, -50, -16], False), k(S, Z)]},
    "wrench": {"rotation": [k(0, [-58, 0, -16], False), k(0.14, [-56, 0, 16], False), k(S, Z)]},
    "body": {"rotation": [k(0, [0, 38, 0], False), k(0.14, [4, -26, 0], False), k(S, Z)]},
    "needle": {"rotation": [k(0, needle(120)), k(S, needle(60))]},
}}

# patch: both hands up at a joint over it: the left holds, the right winds a wrap round and round, then a tug.
P = 2.4
wind = [k(0, Z)]
for n in range(4):
    t0 = 0.4 + n * 0.4
    wind += [k(t0, [-158, 0, 18]), k(t0 + 0.2, [-148, 0, -8])]
wind += [k(2.1, [-158, 0, 8]), k(P, Z)]
patch = {"length": P, "loop": False, "bones": {
    "left_arm": {"rotation": [k(0, Z), k(0.3, [4, 0, -16]), k(2.1, [4, 0, -16]), k(P, Z)]},
    "right_arm": {"rotation": wind},
    "wrench": {"rotation": [k(0, Z), k(0.3, [54, 0, 6]), k(2.1, [54, 0, 6]), k(P, Z)]},
    "head": {"rotation": [k(0, Z), k(0.3, [-20, 0, 0]), k(2.1, [-20, 0, 0]), k(P, Z)]},
}}

model = {
    "texture": "backrooms:entity/plumber/plumber",
    "texture_size": [128, 64],
    "hitbox": [0.8, 2.1],
    "shadow": 0.5,
    "parts": parts,
    "animations": {"idle": idle, "walk": walk, "tap": tap, "listen": listen, "found": found,
                   "windup": windup, "strike": strike, "patch": patch},
}
print(json.dumps(model, indent=1))
