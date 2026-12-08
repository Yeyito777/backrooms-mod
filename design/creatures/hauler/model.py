#!/usr/bin/env python3
"""The Hauler's model and animations: prints the cube entity JSON (pipe into `cube entity set backrooms:hauler`).

Run `cube entity uvpack backrooms:hauler` after setting it (keeps painted pixels), then paint.py.
Model space is the game's: pixels, y down, ground at y 24, front -z, +x = the creature's left.

A gaunt grey scavenger bent almost double under a canvas sack, walking on its knuckles. Its arms are long and its
fingers longer, for reaching into breaker boxes; the sack on its back is full of the fuses it has pulled, and up
to three of them poke out of the sack's mouth (fuse_1..3: the renderer shows as many as it carries).
"""
import json

LEAN = 62  # the torso's forward bend at the hip, degrees


def k(t, v, cr=True):
    return [round(t, 3), v, "catmullrom"] if cr else [round(t, 3), v]


def finger(pivot, rot, length=5):
    return {"pivot": pivot, "rotation": rot,
            "cubes": [{"uv": [0, 0], "from": [-0.5, 0, -0.5], "size": [1, length, 1]}]}


def arm(side):
    s = -1 if side == 'right' else 1
    m = {"mirror": True} if side == 'left' else {}
    return {
        # at the shoulder, the top of the bent torso; turned back so the arm hangs straight down to the floor
        "pivot": [4 * s, -10.5, -0.5], "rotation": [-LEAN - 4, 0, -4 * s],
        "cubes": [{"uv": [0, 0], "from": [-1, -1, -1], "size": [2, 7, 2], **m}],
        "children": {
            f"{side}_forearm": {
                "pivot": [0, 6, 0], "rotation": [-12, 0, 0],
                "cubes": [{"uv": [0, 0], "from": [-1, 0, -1], "size": [2, 6, 2], **m}],
                "children": {
                    # long fingers splayed on the floor like a crutch
                    f"{side}_finger_out": finger([0.5 * s, 6, -0.5], [-30, 0, 18 * s], 4),
                    f"{side}_finger_mid": finger([0, 6, -0.5], [-40, 0, 0], 4),
                    f"{side}_finger_in": finger([-0.5 * s, 6, -0.5], [-30, 0, -14 * s], 4),
                },
            },
        },
    }


def leg(side):
    s = -1 if side == 'right' else 1
    m = {"mirror": True} if side == 'left' else {}
    return {"pivot": [2.5 * s, 14, 1.5], "rotation": [-8, 0, 4 * s],
            "cubes": [{"uv": [0, 0], "from": [-1, 0, -1], "size": [2, 10, 2], **m}]}


def fuse(name, pivot, rot):
    # a cartridge fuse: a glass tube with metal caps, standing out of the sack's mouth
    return {"pivot": pivot, "rotation": rot,
            "cubes": [{"uv": [0, 0], "from": [-0.5, -4, -0.5], "size": [1, 4, 1]}]}


parts = {
    "body": {
        "pivot": [0, 14, 1.5], "rotation": [LEAN, 0, 0],
        "cubes": [
            {"uv": [0, 0], "from": [-3.5, -12, -2], "size": [7, 12, 4]},      # torso
            {"uv": [0, 0], "from": [-4, -6, -2.5], "size": [8, 1, 5]},        # the sack's strap round the chest
        ],
        "children": {
            "head": {
                # small, low and thrust forward on a short neck, the face down toward whatever it is reaching for
                "pivot": [0, -12, -0.5], "rotation": [-LEAN + 8, 0, 0],
                "cubes": [
                    {"uv": [0, 0], "from": [-1, -2, -0.5], "size": [2, 2, 2]},      # neck
                    {"uv": [0, 0], "from": [-2.5, -6, -4], "size": [5, 5, 5]},      # skull
                    {"uv": [0, 0], "from": [-1.5, -2.5, -5], "size": [3, 2, 2]},    # muzzle
                ],
            },
            "sack": {
                # rides high on the back, its mouth at the shoulders
                "pivot": [0, -7, 2], "rotation": [0, 0, 0],
                "cubes": [
                    {"uv": [0, 0], "from": [-4.5, -5, 0], "size": [9, 11, 7]},      # the sack
                    {"uv": [0, 0], "from": [-3, -7, 1], "size": [6, 2, 4]},         # its gathered mouth
                ],
                "children": {
                    "fuse_1": fuse("fuse_1", [-1.5, -6.5, 2.5], [0, 0, -14]),
                    "fuse_2": fuse("fuse_2", [1, -6.5, 3.5], [10, 0, 12]),
                    "fuse_3": fuse("fuse_3", [0, -6.5, 1.8], [-16, 0, 4]),
                },
            },
            "right_arm": arm('right'),
            "left_arm": arm('left'),
        },
    },
    "right_leg": leg('right'),
    "left_leg": leg('left'),
}

# idle: crouched, the head twitches round, the sack settles, the long fingers flex against the floor.
I = 3.0
idle = {"length": I, "loop": True, "bones": {
    "head": {"rotation": [k(0, [0, 0, 0]), k(0.4, [0, 22, 4]), k(1.0, [0, 22, 4]), k(1.3, [4, -14, -2]),
                          k(2.2, [4, -14, -2]), k(2.5, [0, 0, 0]), k(I, [0, 0, 0])]},
    "body": {"rotation": [k(0, [0, 0, 0]), k(1.5, [2, 0, 0]), k(I, [0, 0, 0])]},
    "sack": {"rotation": [k(0, [0, 0, 0]), k(1.6, [-2, 0, 1]), k(I, [0, 0, 0])]},
    "right_finger_mid": {"rotation": [k(0, [0, 0, 0]), k(0.8, [-12, 0, 0]), k(1.2, [0, 0, 0]), k(I, [0, 0, 0])]},
    "left_finger_mid": {"rotation": [k(0, [0, 0, 0]), k(1.8, [0, 0, 0]), k(2.2, [-12, 0, 0]), k(2.6, [0, 0, 0]), k(I, [0, 0, 0])]},
}}

# walk: a knuckle lope, arms and legs crossed (right arm with left leg), the sack bouncing a beat late.
W = 0.8
LEG = 26
ARM = 18
walk = {"length": W, "loop": True, "bones": {
    "right_leg": {"rotation": [k(0, [LEG, 0, 0], False), k(W / 2, [-LEG, 0, 0], False), k(W, [LEG, 0, 0], False)]},
    "left_leg": {"rotation": [k(0, [-LEG, 0, 0], False), k(W / 2, [LEG, 0, 0], False), k(W, [-LEG, 0, 0], False)]},
    "right_arm": {"rotation": [k(0, [-ARM, 0, 0], False), k(W / 2, [ARM, 0, 0], False), k(W, [-ARM, 0, 0], False)]},
    "left_arm": {"rotation": [k(0, [ARM, 0, 0], False), k(W / 2, [-ARM, 0, 0], False), k(W, [ARM, 0, 0], False)]},
    "root": {"position": [k(0, [0, -0.8, 0]), k(W / 4, [0, 0.4, 0]), k(W / 2, [0, -0.8, 0]),
                          k(3 * W / 4, [0, 0.4, 0]), k(W, [0, -0.8, 0])]},
    "sack": {"rotation": [k(0, [4, 0, 2]), k(W / 4, [-3, 0, 0]), k(W / 2, [4, 0, -2]), k(3 * W / 4, [-3, 0, 0]),
                          k(W, [4, 0, 2])]},
    "head": {"rotation": [k(0, [-4, 0, 0]), k(W / 4, [2, 0, 0]), k(W / 2, [-4, 0, 0]), k(3 * W / 4, [2, 0, 0]),
                          k(W, [-4, 0, 0])]},
}}

# pull: at a breaker box (about a block over its head), it rears up and works both hands in, yanking in turn.
P = 1.0
REAR = -34
pull = {"length": P, "loop": True, "bones": {
    "body": {"rotation": [k(0, [REAR, 0, 0]), k(P / 2, [REAR - 3, 0, 0]), k(P, [REAR, 0, 0])]},
    "head": {"rotation": [k(0, [-10, 0, 0]), k(P / 2, [-14, 6, 0]), k(P, [-10, 0, 0])]},
    "right_arm": {"rotation": [k(0, [-60, 0, 6]), k(0.25, [-88, 0, 4]), k(0.5, [-60, 0, 6]), k(P, [-60, 0, 6])]},
    "left_arm": {"rotation": [k(0, [-62, 0, -6]), k(0.5, [-62, 0, -6]), k(0.75, [-90, 0, -4]), k(P, [-62, 0, -6])]},
    "right_forearm": {"rotation": [k(0, [-30, 0, 0]), k(0.25, [-10, 0, 0]), k(0.5, [-30, 0, 0]), k(P, [-30, 0, 0])]},
    "left_forearm": {"rotation": [k(0, [-30, 0, 0]), k(0.5, [-30, 0, 0]), k(0.75, [-10, 0, 0]), k(P, [-30, 0, 0])]},
}}

# shove (1.0 s): caught, it rears back with both arms drawn (0.55 s), then throws them forward into you and drops.
S = 1.0
shove = {"length": S, "loop": False, "bones": {
    "body": {"rotation": [k(0, [0, 0, 0], False), k(0.55, [-26, 0, 0]), k(0.65, [12, 0, 0], False), k(S, [0, 0, 0])]},
    "head": {"rotation": [k(0, [0, 0, 0], False), k(0.55, [-20, 0, 0]), k(0.65, [6, 0, 0], False), k(S, [0, 0, 0])]},
    "right_arm": {"rotation": [k(0, [0, 0, 0], False), k(0.55, [40, 0, 10]), k(0.65, [-70, 0, -4], False), k(S, [0, 0, 0])]},
    "left_arm": {"rotation": [k(0, [0, 0, 0], False), k(0.55, [40, 0, -10]), k(0.65, [-70, 0, 4], False), k(S, [0, 0, 0])]},
    "root": {"position": [k(0, [0, 0, 0], False), k(0.55, [0, 1.5, 1.5]), k(0.65, [0, 0, -1], False), k(S, [0, 0, 0])]},
}}

model = {
    "texture": "backrooms:entity/hauler/hauler",
    "glow": "backrooms:entity/hauler/hauler_eyes",
    "texture_size": [64, 64],
    "hitbox": [0.8, 1.6],
    "shadow": 0.5,
    "parts": parts,
    "animations": {"idle": idle, "walk": walk, "pull": pull, "shove": shove},
}

if __name__ == '__main__':
    print(json.dumps(model, indent=1))
