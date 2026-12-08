#!/usr/bin/env python3
"""The Burnout's model and animations: prints the cube entity JSON (pipe into `cube entity set backrooms:burnout`).

Run `cube entity uvpack backrooms:burnout` after setting it (keeps painted pixels), then paint.py.
Model space is the game's: pixels, y down, ground at y 24, front -z, +x = the creature's left.

A thin figure wrapped in black rubber cable whose head is one of Level 1's industrial lamps, dead: the green enamel
shade tipped forward like a face, a grey bulb where a face would be. Long arms end in frayed copper wire.
"""
import json

STOOP = 16  # forward lean of the torso at the hip, degrees


def k(t, v, cr=True):
    return [round(t, 3), v, "catmullrom"] if cr else [round(t, 3), v]


def wire(pivot, length, rot):
    return {"pivot": pivot, "rotation": rot,
            "cubes": [{"uv": [0, 0], "from": [-0.5, 0, -0.5], "size": [1, length, 1]}]}


def arm(side):
    s = -1 if side == 'right' else 1
    m = {"mirror": True} if side == 'left' else {}
    return {
        "pivot": [4.5 * s, -10, 0], "rotation": [-STOOP + 4, 0, -3 * s],
        "cubes": [{"uv": [0, 0], "from": [-1, -1, -1], "size": [2, 19, 2], **m}],
        "children": {
            # three frayed strands where a hand would be, splayed a little
            f"{side}_wire_outer": wire([0.5 * s, 17.5, 0], 6, [0, 0, 12 * s]),
            f"{side}_wire_inner": wire([-0.5 * s, 17.5, -0.5], 5, [-8, 0, -10 * s]),
            f"{side}_wire_front": wire([0, 17.5, -0.5], 7, [-14, 0, 2 * s]),
        },
    }


def leg(side):
    s = -1 if side == 'right' else 1
    m = {"mirror": True} if side == 'left' else {}
    return {"pivot": [1.5 * s, 2, 0],
            "cubes": [{"uv": [0, 0], "from": [-1, 0, -1], "size": [2, 22, 2], **m}]}


parts = {
    "body": {
        "pivot": [0, 2, 0], "rotation": [STOOP, 0, 0],
        "cubes": [
            {"uv": [0, 0], "from": [-3.5, -12, -1.5], "size": [7, 12, 3]},     # torso
            {"uv": [0, 0], "from": [-4, -4, -2], "size": [8, 2, 4]},         # a coil of cable round the waist
        ],
        "children": {
            "head": {
                # the lamp hangs from a short stem; its shade is tipped forward so the bulb looks ahead
                "pivot": [0, -12, 0], "rotation": [-STOOP + 6, 0, 0],
                "cubes": [
                    {"uv": [0, 0], "from": [-0.5, -3, -0.5], "size": [1, 3, 1]},      # stem
                    {"uv": [0, 0], "from": [-1.5, -6, -0.5], "size": [3, 3, 2]},      # cap
                    {"uv": [0, 0], "from": [-3, -7.5, -2.5], "size": [6, 6, 2]},      # dome
                    {"uv": [0, 0], "from": [-4.5, -9, -4.5], "size": [9, 9, 2]},      # rim (front face: the shade's inside)
                    {"uv": [0, 0], "from": [-1.5, -6, -6], "size": [3, 3, 2]},        # bulb
                ],
                "children": {
                    # its own power cord, pulled out of the wall: from the cap down its back to a plug at the knees
                    "cord": {
                        "pivot": [0, -4.5, 1.5], "rotation": [-6 + STOOP, 0, 0],
                        "cubes": [{"uv": [0, 0], "from": [-0.5, 0, -0.5], "size": [1, 20, 1]}],
                        "children": {"plug": {"pivot": [0, 20, 0], "rotation": [10, 0, 0],
                                              "cubes": [{"uv": [0, 0], "from": [-1, 0, -1], "size": [2, 3, 2]},
                                                        {"uv": [0, 0], "from": [-0.5, 3, -0.5], "size": [1, 1, 1]}]}},
                    },
                },
            },
            "right_arm": arm('right'),
            "left_arm": arm('left'),
        },
    },
    "right_leg": leg('right'),
    "left_leg": leg('left'),
}

# idle: it stands like a lamp on a chain. The head swings slowly side to side and the arms drift.
idle = {"length": 6.0, "loop": True, "bones": {
    "head": {"rotation": [k(0, [0, 0, 0]), k(1.5, [1, 4, 6]), k(3.0, [0, 0, 0]), k(4.5, [1, -4, -6]), k(6.0, [0, 0, 0])]},
    "body": {"rotation": [k(0, [0, 0, 0]), k(3.0, [1.5, 0, 0]), k(6.0, [0, 0, 0])]},
    "cord": {"rotation": [k(0, [0, 0, -3]), k(1.5, [0, 0, -4]), k(3.0, [0, 0, 3]), k(4.5, [0, 0, 4]), k(6.0, [0, 0, -3])]},
    "right_arm": {"rotation": [k(0, [0, 0, 0]), k(1.5, [-2, 0, -1]), k(3.0, [0, 0, 0]), k(4.5, [2, 0, 1]), k(6.0, [0, 0, 0])]},
    "left_arm": {"rotation": [k(0, [0, 0, 0]), k(1.5, [2, 0, 1]), k(3.0, [0, 0, 0]), k(4.5, [-2, 0, -1]), k(6.0, [0, 0, 0])]},
}}

# walk: long stiff strides, arms trailing and barely swinging, the lamp head bobbing a beat behind.
W = 1.4
LEG = 22
walk = {"length": W, "loop": True, "bones": {
    "right_leg": {"rotation": [k(0, [LEG, 0, 0], False), k(W / 2, [-LEG, 0, 0], False), k(W, [LEG, 0, 0], False)]},
    "left_leg": {"rotation": [k(0, [-LEG, 0, 0], False), k(W / 2, [LEG, 0, 0], False), k(W, [-LEG, 0, 0], False)]},
    "right_arm": {"rotation": [k(0, [6, 0, 0]), k(W / 2, [12, 0, 0]), k(W, [6, 0, 0])]},
    "left_arm": {"rotation": [k(0, [12, 0, 0]), k(W / 2, [6, 0, 0]), k(W, [12, 0, 0])]},
    "root": {"position": [k(0, [0, -1.4, 0]), k(W / 4, [0, 0, 0]), k(W / 2, [0, -1.4, 0]),
                          k(3 * W / 4, [0, 0, 0]), k(W, [0, -1.4, 0])]},
    "cord": {"rotation": [k(0, [6, 0, -4]), k(W / 2, [10, 0, 4]), k(W, [6, 0, -4])]},
    "head": {"rotation": [k(0, [3, 0, 2]), k(W / 4, [-2, 0, 0]), k(W / 2, [3, 0, -2]), k(3 * W / 4, [-2, 0, 0]),
                          k(W, [3, 0, 2])]},
}}

# windup (0.8 s, holds): it rears up, both arms come up over the head, the lamp tips back to show the bulb.
WU = 0.8
RAISED = [-165, 0, 0]
windup = {"length": WU, "loop": False, "bones": {
    "body": {"rotation": [k(0, [0, 0, 0]), k(0.35, [-14, 0, 0]), k(WU, [-18, 0, 0])]},
    "head": {"rotation": [k(0, [0, 0, 0]), k(0.35, [-18, 0, 0]), k(WU, [-24, 0, 0])]},
    "right_arm": {"rotation": [k(0, [0, 0, 0]), k(0.4, [-150, 0, -8]), k(WU, [RAISED[0], 0, -10])]},
    "left_arm": {"rotation": [k(0, [0, 0, 0]), k(0.4, [-150, 0, 8]), k(WU, [RAISED[0], 0, 10])]},
}}

# strike (0.6 s): from the windup pose both arms whip down and forward with the body, then it settles back.
ST = 0.6
strike = {"length": ST, "loop": False, "bones": {
    "body": {"rotation": [k(0, [-18, 0, 0], False), k(0.12, [22, 0, 0], False), k(0.3, [20, 0, 0]), k(ST, [0, 0, 0])]},
    "head": {"rotation": [k(0, [-24, 0, 0], False), k(0.12, [12, 0, 0], False), k(0.3, [10, 0, 0]), k(ST, [0, 0, 0])]},
    "right_arm": {"rotation": [k(0, [RAISED[0], 0, -10], False), k(0.12, [-40, 0, 6], False), k(0.3, [-30, 0, 4]),
                               k(ST, [0, 0, 0])]},
    "left_arm": {"rotation": [k(0, [RAISED[0], 0, 10], False), k(0.12, [-40, 0, -6], False), k(0.3, [-30, 0, -4]),
                              k(ST, [0, 0, 0])]},
}}

# burn (1.5 s, holds): caught in the light it jerks back, flails, the head snaps side to side, and it sinks to
# its knees bent over with the arms hanging (the game then lets it fall over as it dies).
B = 1.5
burn = {"length": B, "loop": False, "bones": {
    "body": {"rotation": [k(0, [0, 0, 0], False), k(0.1, [-20, 0, 6], False), k(0.3, [-8, 0, -10], False),
                          k(0.5, [-16, 0, 8], False), k(0.8, [10, 0, -4], False), k(1.1, [28, 0, 4]), k(B, [40, 0, 2])]},
    "head": {"rotation": [k(0, [0, 0, 0], False), k(0.1, [-30, 20, 10], False), k(0.25, [-20, -25, -12], False),
                          k(0.45, [-28, 18, 14], False), k(0.7, [10, -10, -6], False), k(1.1, [30, 0, 10]),
                          k(B, [38, 0, 16])]},
    "right_arm": {"rotation": [k(0, [0, 0, 0], False), k(0.1, [-110, 0, -30], False), k(0.3, [-60, 0, -10], False),
                               k(0.5, [-120, 0, -25], False), k(0.8, [-30, 0, 0], False), k(B, [-34, 0, -4])]},
    "left_arm": {"rotation": [k(0, [0, 0, 0], False), k(0.15, [-90, 0, 25], False), k(0.35, [-130, 0, 30], False),
                              k(0.55, [-50, 0, 10], False), k(0.85, [-20, 0, 0], False), k(B, [-34, 0, 4])]},
    "right_leg": {"rotation": [k(0, [0, 0, 0], False), k(0.8, [0, 0, 0]), k(B, [-50, 0, 4])]},
    "left_leg": {"rotation": [k(0, [0, 0, 0], False), k(0.8, [0, 0, 0]), k(B, [-50, 0, -4])]},
    "root": {"position": [k(0, [0, 0, 0], False), k(0.8, [0, 0, 0]), k(B, [0, -8, 0])]},
}}

model = {
    "texture": "backrooms:entity/burnout/burnout",
    "glow": "backrooms:entity/burnout/burnout_filament",
    "texture_size": [64, 64],
    "hitbox": [0.7, 2.55],
    "shadow": 0.45,
    "parts": parts,
    "animations": {"idle": idle, "walk": walk, "windup": windup, "strike": strike, "burn": burn},
}

if __name__ == '__main__':
    print(json.dumps(model, indent=1))
