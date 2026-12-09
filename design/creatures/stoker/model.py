#!/usr/bin/env python3
"""The Stoker's model and animations: prints the cube entity JSON (pipe into `cube entity set backrooms:stoker`).

Run `cube entity uvpack backrooms:stoker` after setting it (keeps painted pixels), then paint.py.
Model space is the game's: pixels, y down, ground at y 24, front -z, +x = the creature's left.

A gaunt, soot-black thing that keeps Level 2's lines the way they were. Stooped under the ceiling pipes (2.2 blocks
at rest, the pipes hang at 2.3), long arms in heavy gauntlets, a scorched leather apron to the shins, and for a head
a riveted iron furnace mask with one narrow slit, lit orange from inside. It carries a long valve key, the same
T-handled socket key the player turns wheels with, and raps the line overhead with it as it walks.
"""
import json

LEAN = 20  # the torso's stoop at the hip, degrees


def k(t, v, cr=True):
    return [round(t, 3), v, "catmullrom"] if cr else [round(t, 3), v]


def leg(side):
    s = -1 if side == 'right' else 1
    m = {"mirror": True} if side == 'left' else {}
    return {"pivot": [2.2 * s, 9, 0.5], "rotation": [0, 0, 0],
            "cubes": [{"uv": [0, 0], "from": [-1.5, 0, -1.5], "size": [3, 12, 3], **m},      # leg
                      {"uv": [0, 0], "from": [-2, 12, -3], "size": [4, 3, 5], **m}]}          # boot


def arm(side, children=None):
    s = -1 if side == 'right' else 1
    m = {"mirror": True} if side == 'left' else {}
    fore = {
        "pivot": [0, 8.5, 0], "rotation": [-14, 0, 0],
        "cubes": [{"uv": [0, 0], "from": [-1, 0, -1], "size": [2, 7, 2], **m},              # forearm
                  {"uv": [0, 0], "from": [-1.5, 5, -1.5], "size": [3, 5, 3], **m}],          # gauntlet
    }
    if children:
        fore["children"] = children
    return {
        "pivot": [5 * s, -12.5, 0], "rotation": [-LEAN + 6, 0, -5 * s],
        "cubes": [{"uv": [0, 0], "from": [-1.5, -1.5, -1.5], "size": [3, 10, 3], **m}],
        "children": {f"{side}_forearm": fore},
    }


key = {
    # gripped in the right gauntlet, hanging point down beside the leg; the T at the top, the socket at the bottom
    "pivot": [0, 8, -0.5], "rotation": [22, 0, 0],
    "cubes": [
        {"uv": [0, 0], "from": [-0.5, -9, -0.5], "size": [1, 17, 1]},      # shaft
        {"uv": [0, 0], "from": [-3.5, -10, -0.5], "size": [7, 1, 1]},      # T-handle, over the fist
        {"uv": [0, 0], "from": [-1, 8, -1], "size": [2, 2, 2]},            # socket
    ],
}

parts = {
    "body": {
        "pivot": [0, 9, 0.5], "rotation": [LEAN, 0, 0],
        "cubes": [
            {"uv": [0, 0], "from": [-4, -14, -2.5], "size": [8, 14, 5]},       # torso
            {"uv": [0, 0], "from": [-4.5, -14.5, -3], "size": [9, 3, 6]},      # shoulders' hump
        ],
        "children": {
            "apron": {
                # hangs from the chest to the shins, swings as it walks
                "pivot": [0, -11, -2.5], "rotation": [-LEAN + 4, 0, 0],
                "cubes": [{"uv": [0, 0], "from": [-4, 0, -1], "size": [8, 19, 1]}],
            },
            "head": {
                # thrust forward under the ceiling on a short neck
                "pivot": [0, -14, -0.5], "rotation": [-LEAN + 12, 0, 0],
                "cubes": [
                    {"uv": [0, 0], "from": [-1.5, -2, -1.5], "size": [3, 2, 3]},      # neck
                    {"uv": [0, 0], "from": [-3, -9, -3.5], "size": [6, 7, 6]},        # the iron mask
                    {"uv": [0, 0], "from": [-3.5, -7, -4], "size": [7, 1, 1]},        # the brow plate over the slit
                ],
            },
            "right_arm": arm('right', {"key": key}),
            "left_arm": arm('left'),
        },
    },
    "right_leg": leg('right'),
    "left_leg": leg('left'),
}

# idle: a slow heave of breath, the mask turning to listen along the line, the key ticking against its boot.
I = 3.2
idle = {"length": I, "loop": True, "bones": {
    "body": {"rotation": [k(0, [0, 0, 0]), k(1.6, [3, 0, 0]), k(I, [0, 0, 0])]},
    "head": {"rotation": [k(0, [0, 0, 0]), k(0.6, [-6, 18, 0]), k(1.4, [-6, 18, 0]), k(1.9, [2, -10, 0]),
                          k(2.7, [2, -10, 0]), k(I, [0, 0, 0])]},
    "key": {"rotation": [k(0, [0, 0, 0]), k(2.2, [0, 0, 0]), k(2.35, [-6, 0, 0]), k(2.5, [0, 0, 0]), k(I, [0, 0, 0])]},
    "left_arm": {"rotation": [k(0, [0, 0, 0]), k(1.6, [-3, 0, 0]), k(I, [0, 0, 0])]},
}}

# walk: a long, heavy stride; the key arm swings little, the apron flaps a beat late.
W = 1.1
LEG = 24
walk = {"length": W, "loop": True, "bones": {
    "right_leg": {"rotation": [k(0, [LEG, 0, 0], False), k(W / 2, [-LEG, 0, 0], False), k(W, [LEG, 0, 0], False)]},
    "left_leg": {"rotation": [k(0, [-LEG, 0, 0], False), k(W / 2, [LEG, 0, 0], False), k(W, [-LEG, 0, 0], False)]},
    "left_arm": {"rotation": [k(0, [LEG * 0.7, 0, 0], False), k(W / 2, [-LEG * 0.7, 0, 0], False), k(W, [LEG * 0.7, 0, 0], False)]},
    "right_arm": {"rotation": [k(0, [-6, 0, 0], False), k(W / 2, [6, 0, 0], False), k(W, [-6, 0, 0], False)]},
    "apron": {"rotation": [k(0, [-6, 0, 0]), k(W / 4, [4, 0, 0]), k(W / 2, [-6, 0, 0]), k(3 * W / 4, [4, 0, 0]), k(W, [-6, 0, 0])]},
    "root": {"position": [k(0, [0, -0.6, 0]), k(W / 4, [0, 0.3, 0]), k(W / 2, [0, -0.6, 0]), k(3 * W / 4, [0, 0.3, 0]),
                          k(W, [0, -0.6, 0])]},
    "head": {"rotation": [k(0, [-2, 0, 0]), k(W / 4, [1, 0, 0]), k(W / 2, [-2, 0, 0]), k(3 * W / 4, [1, 0, 0]), k(W, [-2, 0, 0])]},
}}

# tap (0.6 s): the key comes up overhand and raps the line overhead at 0.3 s, then drops back.
T = 0.6
tap = {"length": T, "loop": False, "bones": {
    "right_arm": {"rotation": [k(0, [0, 0, 0], False), k(0.24, [-150, 0, 10]), k(0.3, [-160, 0, 10], False),
                               k(0.36, [-148, 0, 10]), k(T, [0, 0, 0])]},
    "right_forearm": {"rotation": [k(0, [0, 0, 0], False), k(0.24, [-10, 0, 0]), k(0.3, [0, 0, 0], False), k(T, [0, 0, 0])]},
    "head": {"rotation": [k(0, [0, 0, 0], False), k(0.24, [-14, 0, 0]), k(0.45, [-14, 0, 0]), k(T, [0, 0, 0])]},
}}

# turn (1.2 s loop): both gauntlets on the key, its socket on the wheel at chest height, cranking hand over hand.
U = 1.2
turn = {"length": U, "loop": True, "bones": {
    "body": {"rotation": [k(0, [6, 0, 0]), k(U / 2, [10, 0, 0]), k(U, [6, 0, 0])]},
    "right_arm": {"rotation": [k(0, [-58, 0, -8]), k(U / 4, [-72, 0, -2]), k(U / 2, [-58, 0, 6]), k(3 * U / 4, [-44, 0, -2]),
                               k(U, [-58, 0, -8])]},
    "left_arm": {"rotation": [k(0, [-58, 0, 8]), k(U / 4, [-44, 0, 2]), k(U / 2, [-58, 0, -6]), k(3 * U / 4, [-72, 0, 2]),
                              k(U, [-58, 0, 8])]},
    "right_forearm": {"rotation": [k(0, [-20, 0, 0]), k(U, [-20, 0, 0])]},
    "left_forearm": {"rotation": [k(0, [-20, 0, 0]), k(U, [-20, 0, 0])]},
    "key": {"rotation": [k(0, [-70, 0, 0]), k(U / 4, [-70, 0, 30]), k(U / 2, [-70, 0, 0]), k(3 * U / 4, [-70, 0, -30]),
                         k(U, [-70, 0, 0])]},
    "head": {"rotation": [k(0, [8, 0, 0]), k(U, [8, 0, 0])]},
}}

# swing (1.0 s): struck, it heaves the key up overhead (0.65 s: the time to step back), brings it down at 0.75.
S = 1.0
swing = {"length": S, "loop": False, "bones": {
    "body": {"rotation": [k(0, [0, 0, 0], False), k(0.65, [-16, 0, 0]), k(0.75, [18, 0, 0], False), k(S, [0, 0, 0])]},
    "right_arm": {"rotation": [k(0, [0, 0, 0], False), k(0.65, [-170, 0, 6]), k(0.75, [-40, 0, 0], False), k(S, [0, 0, 0])]},
    "left_arm": {"rotation": [k(0, [0, 0, 0], False), k(0.65, [-150, 0, -14]), k(0.75, [-40, 0, 0], False), k(S, [0, 0, 0])]},
    "head": {"rotation": [k(0, [0, 0, 0], False), k(0.65, [-16, 0, 0]), k(0.75, [8, 0, 0], False), k(S, [0, 0, 0])]},
}}

model = {
    "texture": "backrooms:entity/stoker/stoker",
    "glow": "backrooms:entity/stoker/stoker_glow",
    "texture_size": [64, 64],
    "hitbox": [0.8, 1.95],
    "eye_height": 1.75,
    "shadow": 0.55,
    "parts": parts,
    "animations": {"idle": idle, "walk": walk, "tap": tap, "turn": turn, "swing": swing},
}

if __name__ == '__main__':
    print(json.dumps(model, indent=1))
