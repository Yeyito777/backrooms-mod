#!/usr/bin/env python3
"""The Lookalike's model and animations: prints the cube entity JSON (pipe into `cube entity set backrooms:lookalike`).

It is a player: the same boxes on the same 64x64 skin layout as the game's player model (wide and slim arms both,
the renderer shows the pair the skin asks for), so it can wear whichever player's skin it copies. Never uvpack it:
the uvs ARE the skin layout. Model space is the game's: pixels, y down, ground at y 24, front -z, +x = its left.
"""
import json
import math


def limb(pivot, uv, over, frm, size, name):
    return {"pivot": pivot,
            "cubes": [{"uv": uv, "from": frm, "size": size}],
            "children": {name: {"pivot": [0, 0, 0],
                                "cubes": [{"uv": over, "from": frm, "size": size, "inflate": 0.25}]}}}


parts = {
    "head": {"pivot": [0, 0, 0],
             "cubes": [{"uv": [0, 0], "from": [-4, -8, -4], "size": [8, 8, 8]}],
             "children": {"hat": {"pivot": [0, 0, 0],
                                  "cubes": [{"uv": [32, 0], "from": [-4, -8, -4], "size": [8, 8, 8], "inflate": 0.5}]}}},
    "body": limb([0, 0, 0], [16, 16], [16, 32], [-4, 0, -2], [8, 12, 4], "jacket"),
    "right_arm": limb([-5, 2, 0], [40, 16], [40, 32], [-3, -2, -2], [4, 12, 4], "right_sleeve"),
    "left_arm": limb([5, 2, 0], [32, 48], [48, 48], [-1, -2, -2], [4, 12, 4], "left_sleeve"),
    "right_arm_slim": limb([-5, 2.5, 0], [40, 16], [40, 32], [-2, -2, -2], [3, 12, 4], "right_sleeve_slim"),
    "left_arm_slim": limb([5, 2.5, 0], [32, 48], [48, 48], [-1, -2, -2], [3, 12, 4], "left_sleeve_slim"),
    "right_leg": limb([-1.9, 12, 0], [0, 16], [0, 32], [-2, 0, -2], [4, 12, 4], "right_pants"),
    "left_leg": limb([1.9, 12, 0], [16, 48], [0, 48], [-2, 0, -2], [4, 12, 4], "left_pants"),
}

ARMS = ["right_arm", "right_arm_slim"], ["left_arm", "left_arm_slim"]


def rot(*keys, smooth=True):
    return [[t, v, "catmullrom"] if smooth else [t, v] for t, v in keys]


def both(names, channel, keys, smooth=True):
    return {n: {channel: rot(*keys, smooth=smooth)} for n in names}


# walk: the player's own stride (HumanoidModel: legs cos(pos * 0.6662) * 1.4 * 0.5 rad, arms 2.0 * 0.5 rad,
# opposite), so it walks exactly like the one it copies. applyWalk reads walk position as ticks.
CYCLE = 2 * math.pi / 0.6662 / 20     # seconds
LEG, ARM = math.degrees(0.7), math.degrees(1.0)


def swing(amp, phase):
    n = 8
    return [[round(CYCLE * i / n, 4), [round(amp * math.cos(2 * math.pi * i / n + phase), 2), 0, 0], "catmullrom"]
            for i in range(n + 1)]


walk = {"right_leg": {"rotation": swing(LEG, 0)}, "left_leg": {"rotation": swing(LEG, math.pi)}}
for n in ARMS[0]:
    walk[n] = {"rotation": swing(ARM, math.pi)}
for n in ARMS[1]:
    walk[n] = {"rotation": swing(ARM, 0)}

# idle: the player's arm sway (bobArms), slow and small
idle = {}
for n in ARMS[0]:
    idle[n] = {"rotation": rot([0, [0, 0, 3]], [2, [2, 0, 6]], [4, [0, 0, 3]])}
for n in ARMS[1]:
    idle[n] = {"rotation": rot([0, [0, 0, -3]], [2, [-2, 0, -6]], [4, [0, 0, -3]])}

# crouch: HumanoidModel's sneak pose, held
C = lambda v: [[0, v], [1, v]]
crouch = {"body": {"rotation": C([28.6, 0, 0]), "position": C([0, -3.2, 0])},
          "head": {"position": C([0, -4.2, 0])},
          "right_leg": {"position": C([0, 0.2, 4])}, "left_leg": {"position": C([0, 0.2, 4])}}
for n in ARMS[0] + ARMS[1]:
    crouch[n] = {"rotation": C([22.9, 0, 0]), "position": C([0, -3.2, 0])}

# swing: the right hand's punch, like a player's attack swing (the renderer mirrors it into the left hand)
punch = {n: {"rotation": rot([0, [0, 0, 0]], [0.1, [-70, 12, 0]], [0.3, [0, 0, 0]])} for n in ARMS[0]}
punch["body"] = {"rotation": rot([0, [0, 0, 0]], [0.1, [0, 14, 0]], [0.3, [0, 0, 0]])}

# grab: both hands come up and forward to your shoulders, and stay there
grab = {}
for n in ARMS[0]:
    grab[n] = {"rotation": rot([0, [0, 0, 0]], [0.25, [-95, -10, 0]], [0.5, [-88, -14, 0]])}
for n in ARMS[1]:
    grab[n] = {"rotation": rot([0, [0, 0, 0]], [0.25, [-95, 10, 0]], [0.5, [-88, 14, 0]])}
grab["head"] = {"rotation": rot([0, [0, 0, 0]], [0.5, [12, 0, 0]])}

model = {
    "texture": "backrooms:entity/lookalike/lookalike",
    "texture_size": [64, 64],
    "hitbox": [0.6, 1.8],
    "shadow": 0.5,
    "translucent": True,
    "parts": parts,
    "animations": {
        "idle": {"length": 4, "loop": True, "bones": idle},
        "walk": {"length": round(CYCLE, 4), "loop": True, "bones": walk},
        "crouch": {"length": 1, "loop": True, "bones": crouch},
        "swing": {"length": 0.3, "loop": False, "bones": punch},
        "grab": {"length": 0.5, "loop": False, "bones": grab},
    },
}
print(json.dumps(model, indent=1))
