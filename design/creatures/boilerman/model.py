#!/usr/bin/env python3
"""The Boilerman's model and animations: prints the cube entity JSON (pipe into `cube entity set backrooms:boilerman`).
Run `cube entity uvpack backrooms:boilerman --size 256x128` after, then paint.py.
Model space is the game's: pixels, y down, ground at y 24, front -z, +x = the creature's left.

A hunched giant of riveted boiler plate, rooted in a boiler's firebox: no legs, its base a skirt of slag and plate
and a flexible flue that runs back from its spine into the firebox behind it. A barrel chest with a little furnace
door where a heart would be, its grate glowing; a domed head with one round glass port, glowing; long plated arms
that rest on their knuckles. About 3.4 blocks tall in a boiler room ten high.
"""
import json


def k(t, v, cr=True):
    return [round(t, 3), v, "catmullrom"] if cr else [round(t, 3), v]


BASE = 12       # the skirt's height (ground 24 up to 12)
TORSO = 28      # chest height above the skirt
UA = 16         # upper arm
FA = 16         # forearm with the fist

parts = {
    "base": {
        # the skirt of slag and plate it rises out of; the flue runs back from it into the firebox
        "pivot": [0, 24, 2],
        "cubes": [
            {"uv": [0, 0], "from": [-10, -BASE, -7], "size": [20, BASE, 16]},
            {"uv": [0, 0], "from": [-12, -4, -9], "size": [24, 4, 20]},           # the slag heap's spread
        ],
        "children": {
            "flue": {
                "pivot": [0, -7, 9],
                "cubes": [
                    {"uv": [0, 0], "from": [-4, -4, 0], "size": [8, 8, 8]},
                    {"uv": [0, 0], "from": [-4.5, -4.5, 8], "size": [9, 9, 2]},   # a collar where it goes in
                ],
            },
            "body": {
                "pivot": [0, -BASE, 0], "rotation": [16, 0, 0],
                "cubes": [
                    {"uv": [0, 0], "from": [-12, -TORSO, -8], "size": [24, TORSO, 16]},      # barrel chest
                    {"uv": [0, 0], "from": [-13, -TORSO + 2, -9], "size": [26, 4, 18]},     # riveted band
                    {"uv": [0, 0], "from": [-13, -12, -9], "size": [26, 3, 18]},            # riveted band
                    {"uv": [0, 0], "from": [-4, -TORSO + 8, -10], "size": [8, 8, 2]},       # the heart's furnace door
                    {"uv": [0, 0], "from": [-3, -TORSO + 4, 8], "size": [6, 18, 3]},        # spine plate
                ],
                "children": {
                    "head": {
                        "pivot": [0, -TORSO, -3], "rotation": [-10, 0, 0],
                        "cubes": [
                            {"uv": [0, 0], "from": [-7, -12, -7], "size": [14, 12, 14]},    # dome
                            {"uv": [0, 0], "from": [-5, -15, -5], "size": [10, 3, 10]},     # its crown
                            {"uv": [0, 0], "from": [-1.5, -18, -1.5], "size": [3, 3, 3]},   # safety valve
                            {"uv": [0, 0], "from": [-4, -10, -9], "size": [8, 8, 2]},       # the port's rim and glass
                        ],
                    },
                    "right_arm": {
                        "pivot": [-14, -TORSO + 6, 0], "rotation": [-10, 0, 10],
                        "cubes": [{"uv": [0, 0], "from": [-4, -2, -4], "size": [7, UA, 8]}],
                        "children": {
                            "right_forearm": {
                                "pivot": [-0.5, UA - 2, 0], "rotation": [-30, 0, 0],
                                "cubes": [{"uv": [0, 0], "from": [-3.5, 0, -3.5], "size": [7, FA - 4, 7]},
                                          {"uv": [0, 0], "from": [-4.5, FA - 4, -4.5], "size": [9, 6, 9]}],   # fist
                            },
                        },
                    },
                    "left_arm": {
                        "pivot": [14, -TORSO + 6, 0], "rotation": [-10, 0, -10],
                        "cubes": [{"uv": [0, 0], "from": [-3, -2, -4], "size": [7, UA, 8], "mirror": True}],
                        "children": {
                            "left_forearm": {
                                "pivot": [0.5, UA - 2, 0], "rotation": [-30, 0, 0],
                                "cubes": [{"uv": [0, 0], "from": [-3.5, 0, -3.5], "size": [7, FA - 4, 7], "mirror": True},
                                          {"uv": [0, 0], "from": [-4.5, FA - 4, -4.5], "size": [9, 6, 9], "mirror": True}],
                            },
                        },
                    },
                },
            },
        },
    },
}

Z = [0, 0, 0]

# sleep: slumped forward over its knees, head hung, a slow breath. Loops.
SL = 6.0
SLUMP = [34, 0, 0]
sleep = {"length": SL, "loop": True, "bones": {
    "body": {"rotation": [k(0, SLUMP), k(3.0, [37, 0, 0]), k(SL, SLUMP)]},
    "head": {"rotation": [k(0, [30, 0, 0]), k(SL, [30, 0, 0])]},
    "right_arm": {"rotation": [k(0, [-26, 0, 2]), k(SL, [-26, 0, 2])]},
    "left_arm": {"rotation": [k(0, [-26, 0, -2]), k(SL, [-26, 0, -2])]},
}}

# wake: it heaves itself up out of the slump, arms planted, and the head comes up to look. Holds the last pose.
WK = 2.5
wake = {"length": WK, "loop": False, "bones": {
    "body": {"rotation": [k(0, SLUMP), k(0.8, [40, 0, 0]), k(1.8, [-6, 0, 0]), k(WK, Z)]},
    "head": {"rotation": [k(0, [30, 0, 0]), k(1.4, [20, 0, 0]), k(2.1, [-14, 0, 0]), k(WK, Z)]},
    "right_arm": {"rotation": [k(0, [-26, 0, 2]), k(1.0, [-8, 0, 0]), k(WK, Z)]},
    "left_arm": {"rotation": [k(0, [-26, 0, -2]), k(1.0, [-8, 0, 0]), k(WK, Z)]},
    "flue": {"scale": [k(0, [1, 1, 1]), k(1.2, [1.15, 1.15, 1]), k(WK, [1, 1, 1])]},
}}

# idle: awake, a heavy breath, the shoulders rolling a little. Loops.
I = 4.0
idle = {"length": I, "loop": True, "bones": {
    "body": {"rotation": [k(0, Z), k(2.0, [-3, 2, 0]), k(I, Z)], "scale": [k(0, [1, 1, 1]), k(2.0, [1.03, 1.02, 1.03]), k(I, [1, 1, 1])]},
    "right_arm": {"rotation": [k(0, Z), k(2.0, [-4, 0, 3]), k(I, Z)]},
    "left_arm": {"rotation": [k(0, Z), k(2.0, [-4, 0, -3]), k(I, Z)]},
}}

# inhale: it draws the boiler's breath: the flue swells, the chest fills, the head goes back. 1.5 s, holds.
IN = 1.5
inhale = {"length": IN, "loop": False, "bones": {
    "body": {"rotation": [k(0, Z), k(IN, [-14, 0, 0])], "scale": [k(0, [1, 1, 1]), k(IN, [1.08, 1.04, 1.08])]},
    "head": {"rotation": [k(0, Z), k(IN, [-22, 0, 0])]},
    "flue": {"scale": [k(0, [1, 1, 1]), k(0.6, [1.25, 1.25, 1]), k(IN, [1.1, 1.1, 1])]},
    "right_arm": {"rotation": [k(0, Z), k(IN, [10, 0, 14])]},
    "left_arm": {"rotation": [k(0, Z), k(IN, [10, 0, -14])]},
}}

# breath: thrown forward, the head out at you, braced on its fists. Loops while it breathes.
B = 0.5
breath = {"length": B, "loop": True, "bones": {
    "body": {"rotation": [k(0, [10, 0, 0]), k(B / 2, [11, 0, 0]), k(B, [10, 0, 0])]},
    "head": {"rotation": [k(0, [-6, 0, 0]), k(B / 2, [-4, 1, 0]), k(B, [-6, 0, 0])]},
    "right_arm": {"rotation": [k(0, [-24, 0, 6]), k(B, [-24, 0, 6])]},
    "left_arm": {"rotation": [k(0, [-24, 0, -6]), k(B, [-24, 0, -6])]},
}}

# spent: emptied, it sags forward, head low, the port near the floor: the time to strike it. 2.5 s, holds.
SP = 2.5
spent = {"length": SP, "loop": False, "bones": {
    "body": {"rotation": [k(0, [10, 0, 0]), k(0.5, [30, 0, 0]), k(2.0, [28, 0, 0]), k(SP, [24, 0, 0])]},
    "head": {"rotation": [k(0, [-6, 0, 0]), k(0.5, [24, 0, 0]), k(SP, [22, 0, 0])]},
    "right_arm": {"rotation": [k(0, [-24, 0, 6]), k(0.5, [-20, 0, 2]), k(SP, [-20, 0, 2])]},
    "left_arm": {"rotation": [k(0, [-24, 0, -6]), k(0.5, [-20, 0, -2]), k(SP, [-20, 0, -2])]},
    "flue": {"scale": [k(0, [1, 1, 1]), k(0.5, [0.9, 0.9, 1]), k(SP, [0.92, 0.92, 1])]},
}}

model = {
    "texture": "backrooms:entity/boilerman/boilerman",
    "texture_size": [256, 128],
    "glow": "backrooms:entity/boilerman/boilerman_glow",
    "hitbox": [2.4, 3.4],
    "shadow": 1.2,
    "parts": parts,
    "animations": {"sleep": sleep, "wake": wake, "idle": idle, "inhale": inhale, "breath": breath, "spent": spent},
}
print(json.dumps(model, indent=1))
