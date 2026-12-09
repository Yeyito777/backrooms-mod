#!/usr/bin/env python3
"""The Shipment's model and animations: prints the cube entity JSON (pipe into `cube entity set backrooms:shipment`).
Run `cube entity uvpack backrooms:shipment --size 128x64` after, then paint.py.
Model space is the game's: pixels, y down, ground at y 24, front -z, +x = the creature's left.

A figure about a man's height, stooped, wrapped head to foot in milky stretch film many layers thick, strapped round
with yellow polyester banding, card corner boards at the shoulders and a shipping label on its chest. The film is pulled
tight over its face: a brow and a nose press out through it. Its legs are wrapped together at the shins, so it moves in
short shuffling steps, rocking side to side. Packed, its arms are bound to its sides; once it has torn itself free they
hang long and loose, trailing torn film.
"""
import json

LEG = 10          # hip to sole
HIP = 24 - LEG    # y of the hip pivot
TORSO = 13        # hip to shoulder
ARM = 13


def k(t, v, cr=True):
    return [round(t, 3), v, "catmullrom"] if cr else [round(t, 3), v]


def leg(side):
    s = -1 if side == 'right' else 1
    m = {"mirror": True} if side == 'left' else {}
    return {"pivot": [1.9 * s, HIP, 0],
            "cubes": [{"uv": [0, 0], "from": [-2, 0, -2], "size": [4, LEG, 4], **m}]}


def arm(side):
    s = -1 if side == 'right' else 1
    m = {"mirror": True} if side == 'left' else {}
    return {"pivot": [5.5 * s, -TORSO + 2, 0], "rotation": [-12, 0, -9 * s],
            "cubes": [{"uv": [0, 0], "from": [-1.5, -1.5, -1.5], "size": [3, ARM, 3], **m}],
            "children": {
                side.split('_')[0] + "_shred": {
                    # a strip of torn film hanging from the wrist
                    "pivot": [0.5 * s, ARM - 3, 1.5], "rotation": [10, 0, 6 * s],
                    "cubes": [{"uv": [0, 0], "from": [-1, 0, 0], "size": [2, 6, 0], **m}],
                },
            }}


parts = {
    "body": {
        "pivot": [0, HIP, 0], "rotation": [14, 0, 0],   # stooped
        "cubes": [
            {"uv": [0, 0], "from": [-4.5, -TORSO, -3], "size": [9, TORSO, 6]},          # wrapped torso
            {"uv": [0, 0], "from": [-5, -TORSO - 0.5, -3.5], "size": [3, 3, 7]},       # corner board, right shoulder
            {"uv": [0, 0], "from": [2, -TORSO - 0.5, -3.5], "size": [3, 3, 7], "mirror": True},   # and left
            {"uv": [0, 0], "from": [0.5, -TORSO + 6, -3.5], "size": [3, 2, 1]},        # the shipping label, its left breast
        ],
        "children": {
            "tail": {
                # a loose end of film hanging off its back
                "pivot": [1, -4, 3], "rotation": [8, 0, 0],
                "cubes": [{"uv": [0, 0], "from": [-2, 0, 0], "size": [4, 9, 0]}],
            },
            "head": {
                "pivot": [0, -TORSO, -0.5], "rotation": [-10, 0, 0],
                "cubes": [
                    {"uv": [0, 0], "from": [-3.5, -7, -4], "size": [7, 7, 7]},       # wrapped head
                    {"uv": [0, 0], "from": [-2.5, -5, -4.5], "size": [5, 1, 1]},     # brow pressing out through the film
                    {"uv": [0, 0], "from": [-0.5, -4, -5], "size": [1, 2, 1]},       # nose
                    {"uv": [0, 0], "from": [-3.5, -2, -4.3], "size": [7, 1, 7], "inflate": 0.15},   # a band of tape round the jaw
                ],
            },
            "right_arm": arm('right'),
            "left_arm": arm('left'),
        },
    },
    "right_leg": leg('right'),
    "left_leg": leg('left'),
}

# bound: packed, the arms strapped to its sides, standing very still; now and then a slow shift of its weight.
B = 6.0
bound = {"length": B, "loop": True, "bones": {
    "right_arm": {"rotation": [k(0, [12, 0, -9]), k(B, [12, 0, -9])]},
    "left_arm": {"rotation": [k(0, [12, 0, 9]), k(B, [12, 0, 9])]},
    "right_shred": {"scale": [k(0, [0, 0, 0], False), k(B, [0, 0, 0], False)]},
    "left_shred": {"scale": [k(0, [0, 0, 0], False), k(B, [0, 0, 0], False)]},
    "body": {"rotation": [k(0, [-14, 0, 0]), k(2.5, [-14, 0, 0]), k(3.2, [-13, 0, 2.5]), k(5.2, [-13, 0, 2.5]), k(B, [-14, 0, 0])]},
    "head": {"rotation": [k(0, [10, 0, 0]), k(3.4, [10, 0, 0]), k(3.7, [12, 0, 9]), k(5.0, [12, 0, 9]), k(B, [10, 0, 0])]},
}}

# wake: it tears free: shudders, wrenches its arms out from the straps, the head comes up, then sags into its stoop.
A = 1.6
wake = {"length": A, "loop": False, "bones": {
    "body": {"rotation": [k(0, [-14, 0, 0]), k(0.15, [-13, 0, 3]), k(0.3, [-14, 0, -3]), k(0.45, [-13, 0, 3]),
                          k(0.75, [-20, 0, 0]), k(1.1, [-8, 0, 0]), k(A, [0, 0, 0])]},
    "right_arm": {"rotation": [k(0, [12, 0, -9]), k(0.6, [12, 0, -9]), k(0.8, [-20, 0, 55]), k(1.1, [-25, 0, 40]), k(A, [0, 0, 0])]},
    "left_arm": {"rotation": [k(0, [12, 0, 9]), k(0.6, [12, 0, 9]), k(0.8, [-20, 0, -55]), k(1.1, [-25, 0, -40]), k(A, [0, 0, 0])]},
    "head": {"rotation": [k(0, [10, 0, 0]), k(0.6, [10, 0, 0]), k(0.85, [-25, 0, 0]), k(1.2, [-20, 0, -6]), k(A, [0, 0, 0])]},
    "right_shred": {"scale": [k(0, [0, 0, 0], False), k(0.79, [0, 0, 0], False), k(0.8, [1, 1, 1], False)]},
    "left_shred": {"scale": [k(0, [0, 0, 0], False), k(0.79, [0, 0, 0], False), k(0.8, [1, 1, 1], False)]},
}}

# walk: legs wrapped together: short shuffled steps, the whole body rocking side to side, arms swinging dead.
W = 1.3
L = 9
walk = {"length": W, "loop": True, "bones": {
    "right_leg": {"rotation": [k(0, [L, 0, 0]), k(W / 2, [-L, 0, 0]), k(W, [L, 0, 0])]},
    "left_leg": {"rotation": [k(0, [-L, 0, 0]), k(W / 2, [L, 0, 0]), k(W, [-L, 0, 0])]},
    "body": {"rotation": [k(0, [0, 0, 7]), k(W / 2, [0, 0, -7]), k(W, [0, 0, 7])]},
    "head": {"rotation": [k(0, [0, 0, -5]), k(W / 2, [0, 0, 5]), k(W, [0, 0, -5])]},
    "root": {"position": [k(0, [0, -0.4, 0]), k(W / 4, [0, 0, 0]), k(W / 2, [0, -0.4, 0]), k(3 * W / 4, [0, 0, 0]), k(W, [0, -0.4, 0])]},
    "right_arm": {"rotation": [k(0, [-6, 0, 4]), k(W / 2, [8, 0, -3]), k(W, [-6, 0, 4])]},
    "left_arm": {"rotation": [k(0, [8, 0, 3]), k(W / 2, [-6, 0, -4]), k(W, [8, 0, 3])]},
    "tail": {"rotation": [k(0, [6, 0, 4]), k(W / 2, [10, 0, -4]), k(W, [6, 0, 4])]},
}}

# idle (awake, standing): its head tilts as if listening through the film.
I = 4.0
idle = {"length": I, "loop": True, "bones": {
    "head": {"rotation": [k(0, [0, 0, 0]), k(1.4, [0, 0, 0]), k(1.8, [4, 12, 14]), k(3.2, [4, 12, 14]), k(I, [0, 0, 0])]},
    "body": {"rotation": [k(0, [0, 0, 0]), k(2.0, [-2, 0, 0]), k(I, [0, 0, 0])]},
}}

# windup: both arms go up over its head together, the body leans back (holds: the time to step back).
U = 1.2
windup = {"length": U, "loop": False, "bones": {
    "right_arm": {"rotation": [k(0, [0, 0, 0]), k(0.7, [-168, 0, 14]), k(U, [-172, 0, 14])]},
    "left_arm": {"rotation": [k(0, [0, 0, 0]), k(0.7, [-168, 0, -14]), k(U, [-172, 0, -14])]},
    "body": {"rotation": [k(0, [0, 0, 0]), k(0.7, [-22, 0, 0]), k(U, [-24, 0, 0])]},
    "head": {"rotation": [k(0, [0, 0, 0]), k(0.7, [-10, 0, 0]), k(U, [-12, 0, 0])]},
}}

# strike: both arms brought down in front of it like a weight dropped, the body pitching after them.
T = 0.7
strike = {"length": T, "loop": False, "bones": {
    "right_arm": {"rotation": [k(0, [-172, 0, 14], False), k(0.12, [-30, 0, 6], False), k(T, [0, 0, 0])]},
    "left_arm": {"rotation": [k(0, [-172, 0, -14], False), k(0.12, [-30, 0, -6], False), k(T, [0, 0, 0])]},
    "body": {"rotation": [k(0, [-24, 0, 0], False), k(0.12, [22, 0, 0], False), k(T, [0, 0, 0])]},
}}

model = {
    "texture": "backrooms:entity/shipment/shipment",
    "texture_size": [128, 64],
    "hitbox": [0.8, 1.9],
    "shadow": 0.5,
    "parts": parts,
    "animations": {"bound": bound, "wake": wake, "walk": walk, "idle": idle, "windup": windup, "strike": strike},
}
print(json.dumps(model, indent=1))
