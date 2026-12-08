#!/usr/bin/env python3
"""The Linesman's model and animations: prints the cube entity JSON (pipe into `cube entity set backrooms:linesman`).

Model space is the game's: pixels, y down, ground at y 24, front -z, +x = the creature's left. The Linesman hangs
upside down from the ceiling: the entity's box is 3 blocks tall and its TOP is at the ceiling, so in model space the
ceiling is y -24 and the model hangs down from there.

A thing that lives on the warehouse's power cables. Four long limbs of black cable reach up and out to the ceiling,
each ending in a lineman's climbing gaff hooked over the line. From where they meet hangs a spine of stacked brown
porcelain insulators, and at its bottom, head down, a bell of old aqua glass: a cable insulator, with a dim arc
burning in it (the glow layer: the only part of it you see in the dark). Two leads hang from the bell, bare copper
clamps on their ends: what it lowers onto you.
"""
import json

HIP = -16          # where the limbs meet, just under the ceiling
CEIL = -24


def k(t, v, cr=True):
    return [round(t, 3), v, "catmullrom"] if cr else [round(t, 3), v]


def limb(name, fx, fz):
    """A limb from the hip: the upper part reaches out (fx, fz: which corner), the lower part turns up to the ceiling,
    the gaff hooks over it."""
    m = {"mirror": True} if fx > 0 else {}
    rx = 66 * (1 if fz < 0 else -1)          # out to the front (-z) or the back
    rz = 40 * (-1 if fx < 0 else 1)          # and out to the side
    return {
        "pivot": [1.5 * fx, 0, 1.5 * fz], "rotation": [rx, 0, rz],
        "cubes": [{"uv": [0, 0], "from": [-1, -15, -1], "size": [2, 15, 2], **m}],
        "children": {
            f"{name}_lower": {
                "pivot": [0, -15, 0], "rotation": [-rx * 0.95, 0, -rz * 0.6],
                "cubes": [{"uv": [0, 0], "from": [-0.5, -4, -0.5], "size": [1, 4, 1], **m}],
                "children": {
                    f"{name}_gaff": {
                        "pivot": [0, -4, 0], "rotation": [0, 0, 0],
                        "cubes": [{"uv": [0, 0], "from": [-0.5, -1, -1.5], "size": [1, 1, 3], **m},      # the hook's bar
                                  {"uv": [0, 0], "from": [-0.5, -1, 1.5], "size": [1, 2, 1], **m}],     # its point
                    },
                },
            },
        },
    }


def lead(side):
    s = -1 if side == 'right' else 1
    return {
        "pivot": [2.5 * s, 7, 0], "rotation": [0, 0, 6 * s],
        "cubes": [{"uv": [0, 0], "from": [-0.5, 0, -0.5], "size": [1, 9, 1]}],
        "children": {f"{side}_clamp": {"pivot": [0, 9, 0], "rotation": [0, 0, 0],
                                       "cubes": [{"uv": [0, 0], "from": [-1, 0, -1], "size": [2, 3, 2]}]}},
    }


parts = {
    "body": {
        "pivot": [0, HIP, 0],
        "cubes": [
            {"uv": [0, 0], "from": [-2, -3, -2], "size": [4, 23, 4]},         # the cable core
            {"uv": [0, 0], "from": [-4, 2, -4], "size": [8, 2, 8]},           # insulators, stacked down it
            {"uv": [0, 0], "from": [-5, 7, -5], "size": [10, 2, 10]},
            {"uv": [0, 0], "from": [-4.5, 12, -4.5], "size": [9, 2, 9]},
            {"uv": [0, 0], "from": [-3.5, 17, -3.5], "size": [7, 2, 7]},
        ],
        "children": {
            "head": {
                # the glass bell, hanging mouth down; a dim arc burns inside it
                "pivot": [0, 22, 0],
                "cubes": [
                    {"uv": [0, 0], "from": [-2.5, -2, -2.5], "size": [5, 2, 5]},     # the crown
                    {"uv": [0, 0], "from": [-4, 0, -4], "size": [8, 3, 8]},          # the shoulder
                    {"uv": [0, 0], "from": [-5.5, 3, -5.5], "size": [11, 4, 11]},    # the skirt (its underside: the mouth)
                ],
                "children": {"right_lead": lead('right'), "left_lead": lead('left')},
            },
            "front_right": limb("front_right", -1, -1),
            "front_left": limb("front_left", 1, -1),
            "back_right": limb("back_right", -1, 1),
            "back_left": limb("back_left", 1, 1),
        },
    },
}

# idle: hangs and sways from its gaffs like a weight on a line, the leads swinging a beat behind
I = 4.0
idle = {"length": I, "loop": True, "bones": {
    "body": {"rotation": [k(0, [0, 0, 0]), k(1.0, [3, 0, 2]), k(2.0, [0, 0, 0]), k(3.0, [-3, 0, -2]), k(I, [0, 0, 0])]},
    "head": {"rotation": [k(0, [0, 0, 0]), k(1.2, [3, 8, 2]), k(2.2, [0, 0, 0]), k(3.2, [-3, -8, -2]), k(I, [0, 0, 0])]},
    "right_lead": {"rotation": [k(0, [0, 0, 0]), k(1.4, [5, 0, 3]), k(2.4, [0, 0, 0]), k(3.4, [-5, 0, -3]), k(I, [0, 0, 0])]},
    "left_lead": {"rotation": [k(0, [0, 0, 0]), k(1.4, [-5, 0, -3]), k(2.4, [0, 0, 0]), k(3.4, [5, 0, 3]), k(I, [0, 0, 0])]},
}}

# walk: hand over hand along the line: diagonal pairs of gaffs lift and reach forward in turn, the body swinging.
W = 1.2
def reach(phase):
    a, b = (0, W / 2) if phase == 0 else (W / 2, W)
    keys = []
    for t in (0, W / 4, W / 2, 3 * W / 4, W):
        lifted = (a <= t < b) and t in (a + W / 4,)
        keys.append(k(t, [14 if lifted else (-10 if t == a else 0 if t != b else -10), 0, 0], False))
    return keys
walk = {"length": W, "loop": True, "bones": {
    "front_right": {"rotation": [k(0, [-12, 0, 0], False), k(W / 4, [10, 0, -6], False), k(W / 2, [12, 0, 0], False), k(W, [-12, 0, 0], False)]},
    "back_left": {"rotation": [k(0, [-12, 0, 0], False), k(W / 4, [10, 0, 6], False), k(W / 2, [12, 0, 0], False), k(W, [-12, 0, 0], False)]},
    "front_left": {"rotation": [k(0, [12, 0, 0], False), k(W / 2, [-12, 0, 0], False), k(3 * W / 4, [10, 0, 6], False), k(W, [12, 0, 0], False)]},
    "back_right": {"rotation": [k(0, [12, 0, 0], False), k(W / 2, [-12, 0, 0], False), k(3 * W / 4, [10, 0, -6], False), k(W, [12, 0, 0], False)]},
    "body": {"rotation": [k(0, [4, 0, 2]), k(W / 4, [-2, 0, 0]), k(W / 2, [4, 0, -2]), k(3 * W / 4, [-2, 0, 0]), k(W, [4, 0, 2])]},
    "head": {"rotation": [k(0, [-5, 0, 0]), k(W / 2, [5, 0, 0]), k(W, [-5, 0, 0])]},
    "right_lead": {"rotation": [k(0, [8, 0, 0]), k(W / 2, [16, 0, 0]), k(W, [8, 0, 0])]},
    "left_lead": {"rotation": [k(0, [16, 0, 0]), k(W / 2, [8, 0, 0]), k(W, [16, 0, 0])]},
}}

# lower (1.0 s, holds): over a player it lets its body down on its limbs, the bell tips toward them, the leads spread:
# the clamps hang about a block lower, buzzing. Then discharge (0.5 s): the leads snap down and back.
L = 1.0
lower = {"length": L, "loop": False, "bones": {
    "body": {"position": [k(0, [0, 0, 0]), k(L, [0, -10, 0])], "rotation": [k(0, [0, 0, 0]), k(L, [-8, 0, 0])]},
    "front_right": {"rotation": [k(0, [0, 0, 0]), k(L, [-22, 0, -10])]},
    "front_left": {"rotation": [k(0, [0, 0, 0]), k(L, [-22, 0, 10])]},
    "back_right": {"rotation": [k(0, [0, 0, 0]), k(L, [22, 0, -10])]},
    "back_left": {"rotation": [k(0, [0, 0, 0]), k(L, [22, 0, 10])]},
    "head": {"rotation": [k(0, [0, 0, 0]), k(L, [-14, 0, 0])]},
    "right_lead": {"rotation": [k(0, [0, 0, 0]), k(L, [-30, 0, -24])]},
    "left_lead": {"rotation": [k(0, [0, 0, 0]), k(L, [-30, 0, 24])]},
}}
D = 0.5
discharge = {"length": D, "loop": False, "bones": {
    "body": {"position": [k(0, [0, -10, 0], False), k(0.08, [0, -13, 0], False), k(D, [0, 0, 0])],
             "rotation": [k(0, [-8, 0, 0], False), k(D, [0, 0, 0])]},
    "front_right": {"rotation": [k(0, [-22, 0, -10], False), k(D, [0, 0, 0])]},
    "front_left": {"rotation": [k(0, [-22, 0, 10], False), k(D, [0, 0, 0])]},
    "back_right": {"rotation": [k(0, [22, 0, -10], False), k(D, [0, 0, 0])]},
    "back_left": {"rotation": [k(0, [22, 0, 10], False), k(D, [0, 0, 0])]},
    "head": {"rotation": [k(0, [-14, 0, 0], False), k(0.08, [-24, 0, 0], False), k(D, [0, 0, 0])]},
    "right_lead": {"rotation": [k(0, [-30, 0, -24], False), k(0.06, [-60, 0, -10], False), k(D, [0, 0, 0])]},
    "left_lead": {"rotation": [k(0, [-30, 0, 24], False), k(0.06, [-60, 0, 10], False), k(D, [0, 0, 0])]},
}}

# fry (1.5 s, holds): the current comes back through the line while it is on it: it locks rigid and shakes, its
# limbs jerking off the cable one by one, and it ends hanging by nothing (the game lets it fall).
F = 1.5
def jitter(a, n=10):
    out = []
    for i in range(n + 1):
        t = 0.9 * i / n
        out.append(k(t, [a * (1 if i % 2 else -1), a * 0.5 * (1 if i % 3 else -1), a * 0.7 * (1 if i % 2 else -1)], False))
    return out
fry = {"length": F, "loop": False, "bones": {
    "body": {"rotation": jitter(5) + [k(1.2, [10, 0, 6]), k(F, [24, 0, 10])]},
    "head": {"rotation": jitter(9) + [k(1.2, [18, 0, -8]), k(F, [30, 0, -14])]},
    "front_right": {"rotation": jitter(6) + [k(1.0, [60, 0, -30], False), k(F, [70, 0, -40])]},
    "front_left": {"rotation": jitter(6) + [k(1.1, [60, 0, 30], False), k(F, [70, 0, 40])]},
    "back_right": {"rotation": jitter(6) + [k(1.2, [-60, 0, -30], False), k(F, [-70, 0, -40])]},
    "back_left": {"rotation": jitter(6) + [k(1.3, [-60, 0, 30], False), k(F, [-70, 0, 40])]},
    "right_lead": {"rotation": jitter(12) + [k(F, [-40, 0, -30])]},
    "left_lead": {"rotation": jitter(12) + [k(F, [-40, 0, 30])]},
}}

model = {
    "texture": "backrooms:entity/linesman/linesman",
    "glow": "backrooms:entity/linesman/linesman_glow",
    "texture_size": [128, 64],
    "hitbox": [1.0, 3.0],
    "shadow": 0.0,
    "parts": parts,
    "animations": {"idle": idle, "walk": walk, "lower": lower, "discharge": discharge, "fry": fry},
}

if __name__ == '__main__':
    print(json.dumps(model, indent=1))
