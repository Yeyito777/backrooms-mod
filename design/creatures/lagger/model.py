#!/usr/bin/env python3
"""The Lagger's model and animations: prints the cube entity JSON (pipe into `cube entity set backrooms:lagger`).

Model space is the game's: pixels, y down, ground at y 24, front -z, +x = the creature's left.

A fat pale slug that hangs upside down under a warm steam pipe, its sole flat against the pipe's underside (model
y 19, 5 px over the entity's origin) and two side lappets cupping the pipe. Wrapped round a line it passes for the
canvas lagging the service mains wear. Its body hangs 4 px under the pipe: the head end with two eye horns and two
short feelers, a middle with the breathing pore, a tapered tail. On the floor (it lets go of a cold line) the
renderer turns it sole down.
"""
import json

SOLE = 19


def k(t, v, cr=False):
    return [round(t, 3), v, "catmullrom"] if cr else [round(t, 3), v]


def horn(side):
    s = 1 if side == 'left' else -1
    return {"pivot": [1.5 * s, 2.5, -3], "rotation": [-50, 0, 12 * s],
            "cubes": [{"uv": [0, 0], "from": [-0.5, 0, -0.5], "size": [1, 3, 1]}]}


def feeler(side):
    s = 1 if side == 'left' else -1
    return {"pivot": [1.5 * s, 3, -4], "rotation": [-20, 0, 25 * s],
            "cubes": [{"uv": [0, 0], "from": [-0.5, 0, -1], "size": [1, 1, 2]}]}


def lappet(side):
    s = 1 if side == 'left' else -1
    return {"pivot": [3.5 * s, 0, 0], "rotation": [0, 0, -8 * s],
            "cubes": [{"uv": [0, 0], "from": [0, -3, -3], "size": [0, 3, 6]}]}


body = {
    "pivot": [0, SOLE, 0],
    "cubes": [{"uv": [0, 0], "from": [-3, 0, -3], "size": [6, 4, 6]}],   # the middle: mantle and pore
    "children": {
        "head": {"pivot": [0, 0, -3],
                 "cubes": [{"uv": [0, 0], "from": [-2.5, 0, -4], "size": [5, 3, 4]}],
                 "children": {"left_horn": horn('left'), "right_horn": horn('right'),
                              "left_feeler": feeler('left'), "right_feeler": feeler('right')}},
        "tail": {"pivot": [0, 0, 3],
                 "cubes": [{"uv": [0, 0], "from": [-2, 0, 0], "size": [4, 3, 4]}],
                 "children": {"tail_tip": {"pivot": [0, 0, 4],
                                           "cubes": [{"uv": [0, 0], "from": [-1, 0, 0], "size": [2, 2, 3]}]}}},
        "left_lappet": lappet('left'),
        "right_lappet": lappet('right'),
    },
}

# ---- cling: hanging still; it breathes slowly and the horns drift
cling = {"length": 4.0, "loop": True, "bones": {
    "body": {"scale": [k(0, [1, 1, 1]), k(1.6, [1.04, 1.1, 1], True), k(3.2, [1, 1, 1], True), k(4.0, [1, 1, 1])]},
    "left_horn": {"rotation": [k(0, [0, 0, 0]), k(1.3, [8, 0, 6], True), k(2.9, [-4, 0, -3], True), k(4.0, [0, 0, 0], True)]},
    "right_horn": {"rotation": [k(0, [0, 0, 0]), k(1.7, [-5, 0, -5], True), k(3.1, [6, 0, 4], True), k(4.0, [0, 0, 0], True)]},
    "tail_tip": {"rotation": [k(0, [0, 0, 0]), k(2.0, [0, 6, 0], True), k(4.0, [0, 0, 0], True)]},
}}

# ---- walk: a creep; a wave of contraction runs from the tail to the head, the head reaches and the tail follows
T = 1.2
walk = {"length": T, "loop": True, "bones": {
    "head": {"position": [k(0, [0, 0, 0]), k(0.4 * T, [0, 0, 0], True), k(0.7 * T, [0, 0, -1], True), k(T, [0, 0, 0], True)],
             "rotation": [k(0, [0, 0, 0]), k(0.25 * T, [0, 4, 0], True), k(0.75 * T, [0, -4, 0], True), k(T, [0, 0, 0], True)]},
    "body": {"scale": [k(0, [1, 1, 1]), k(0.3 * T, [1, 1, 1], True), k(0.5 * T, [1.05, 1.12, 0.88], True), k(0.8 * T, [1, 1, 1], True), k(T, [1, 1, 1])]},
    "tail": {"position": [k(0, [0, 0, 0]), k(0.25 * T, [0, 0, -1], True), k(0.55 * T, [0, 0, 0], True), k(T, [0, 0, 0])],
             "scale": [k(0, [1, 1, 1]), k(0.2 * T, [1.05, 1.1, 0.85], True), k(0.45 * T, [1, 1, 1], True), k(T, [1, 1, 1])]},
    "left_horn": {"rotation": [k(0, [6, 0, 0]), k(0.5 * T, [-6, 0, 0], True), k(T, [6, 0, 0], True)]},
    "right_horn": {"rotation": [k(0, [-6, 0, 0]), k(0.5 * T, [6, 0, 0], True), k(T, [-6, 0, 0], True)]},
}}

# ---- flinch: something passed under it; the horns pull in, the head draws back, the body bunches, then it relaxes
flinch = {"length": 1.6, "loop": False, "bones": {
    "left_horn": {"scale": [k(0, [1, 1, 1]), k(0.1, [1, 0.25, 1]), k(1.1, [1, 0.25, 1]), k(1.6, [1, 1, 1], True)],
                  "rotation": [k(0, [0, 0, 0]), k(0.1, [40, 0, 0]), k(1.1, [40, 0, 0]), k(1.6, [0, 0, 0], True)]},
    "right_horn": {"scale": [k(0, [1, 1, 1]), k(0.1, [1, 0.25, 1]), k(1.1, [1, 0.25, 1]), k(1.6, [1, 1, 1], True)],
                   "rotation": [k(0, [0, 0, 0]), k(0.1, [40, 0, 0]), k(1.1, [40, 0, 0]), k(1.6, [0, 0, 0], True)]},
    "left_feeler": {"scale": [k(0, [1, 1, 1]), k(0.1, [1, 1, 0.3]), k(1.1, [1, 1, 0.3]), k(1.6, [1, 1, 1], True)]},
    "right_feeler": {"scale": [k(0, [1, 1, 1]), k(0.1, [1, 1, 0.3]), k(1.1, [1, 1, 0.3]), k(1.6, [1, 1, 1], True)]},
    "head": {"position": [k(0, [0, 0, 0]), k(0.15, [0, 0, 1.5]), k(1.1, [0, 0, 1.5]), k(1.6, [0, 0, 0], True)]},
    "body": {"scale": [k(0, [1, 1, 1]), k(0.15, [1.08, 1.15, 0.9]), k(1.1, [1.08, 1.15, 0.9]), k(1.6, [1, 1, 1], True)]},
}}

# ---- let_go: the line has gone cold; the head end peels off the pipe and droops, then it drops (the code drops it)
let_go = {"length": 0.8, "loop": False, "bones": {
    "head": {"rotation": [k(0, [0, 0, 0]), k(0.5, [35, 0, 0], True), k(0.8, [45, 0, 0], True)]},
    "body": {"rotation": [k(0, [0, 0, 0]), k(0.5, [0, 0, 0]), k(0.8, [12, 0, 0], True)]},
    "left_lappet": {"rotation": [k(0, [0, 0, 0]), k(0.4, [0, 0, -40], True), k(0.8, [0, 0, -55], True)]},
    "right_lappet": {"rotation": [k(0, [0, 0, 0]), k(0.4, [0, 0, 40], True), k(0.8, [0, 0, 55], True)]},
    "left_horn": {"rotation": [k(0, [0, 0, 0]), k(0.3, [30, 0, 15], True), k(0.8, [30, 0, 15])]},
    "right_horn": {"rotation": [k(0, [0, 0, 0]), k(0.3, [30, 0, -15], True), k(0.8, [30, 0, -15])]},
}}

print(json.dumps({
    "texture": "backrooms:entity/lagger/lagger",
    "texture_size": [64, 32],
    "hitbox": [0.5, 0.3125],
    "shadow": 0.0,
    "parts": {"body": body},
    "animations": {"cling": cling, "walk": walk, "flinch": flinch, "let_go": let_go},
}, indent=1))
