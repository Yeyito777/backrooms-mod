#!/usr/bin/env python3
"""The Shelf crawler's model and animations: prints the cube entity JSON (pipe into `cube entity set
backrooms:shelf_crawler`).

Model space is the game's: pixels, y down, ground at y 24, front -z, +x = the creature's left.

A gaunt, flat thing that lives on the tops of Level 1's racks: a long low body the grey of shelf dust, a small blind
head with a slack jaw, and four very long jointed limbs whose elbows stand up higher than its back, ending in three
long fingers. On the racks it lies flat with its limbs spread; when it means to drop it presses down and the shelving
shakes; then it falls into the aisle spread wide.
"""
import json

FRONT_UP, FRONT_IN = 30, 20     # standing: upper arm raised 30, forearm 20 back down from it (10 out of vertical)
HIND_UP, HIND_IN = 30, 22


def k(t, v, cr=False):
    return [round(t, 3), v, "catmullrom"] if cr else [round(t, 3), v]


LIMBS = [  # name, shoulder z, yaw (forward +), upper length, forearm length, up, in
    ('front', -6, 25, 14, 18, FRONT_UP, FRONT_IN),
    ('hind', 6, -30, 12, 17, HIND_UP, HIND_IN),
]


def limb(side, name, z, yaw, upper, lower, up, inn):
    s = 1 if side == 'left' else -1
    m = {"mirror": True} if side == 'left' else {}
    fingers = {}
    for i, fy in enumerate((-25, 0, 25)):
        fingers[f"{side}_{name}_finger{i}"] = {
            "pivot": [0, lower - 0.5, -0.5], "rotation": [-10, fy * s + 15 * s, 0],
            "cubes": [{"uv": [0, 0], "from": [-0.5, -0.5, -5], "size": [1, 1, 5], **m}],
        }
    return {
        "pivot": [3 * s, -1, z], "rotation": [0, yaw * s, -up * s],
        "cubes": [{"uv": [0, 0], "from": ([0, -1, -1] if s > 0 else [-upper, -1, -1]), "size": [upper, 2, 2], **m}],
        "children": {
            f"{side}_{name}_forearm": {
                "pivot": [upper * s, 0, 0], "rotation": [0, 0, inn * s],
                "cubes": [{"uv": [0, 0], "from": [-1, 0, -1], "size": [2, lower, 2], "inflate": 0.02, **m}],
                "children": fingers,
            }
        },
    }


body = {
    "pivot": [0, 14, 0],
    "cubes": [
        {"uv": [0, 0], "from": [-3, -2, -8], "size": [6, 4, 16]},      # the long flat body
        {"uv": [0, 0], "from": [-2, -3, -6], "size": [4, 1, 9]},       # the spine ridge
    ],
    "children": {
        "head": {
            "pivot": [0, 0, -8], "rotation": [10, 0, 0],
            "cubes": [{"uv": [0, 0], "from": [-2.5, -2, -5], "size": [5, 4, 5]}],
            "children": {
                "jaw": {"pivot": [0, 2, -0.5], "rotation": [20, 0, 0],
                        "cubes": [{"uv": [0, 0], "from": [-2, 0, -4], "size": [4, 1, 4]}]},
            },
        },
    },
}
for side in ('left', 'right'):
    for L in LIMBS:
        body["children"][f"{side}_{L[0]}_upper"] = limb(side, *L)


def limbs(fn):
    out = {}
    for side in ('left', 'right'):
        for i, L in enumerate(LIMBS):
            out.update(fn(side, L[0], i, 1 if side == 'left' else -1))
    return out


# ---- perch (loop): flat on the shelf, limbs splayed with the elbows high; now and then a finger taps
def perch_limbs(side, name, i, s):
    up_d, in_d = -20, -10
    b = {f"{side}_{name}_upper": {"rotation": [k(0, [0, 0, up_d * s])]},
         f"{side}_{name}_forearm": {"rotation": [k(0, [0, 0, in_d * s])]}}
    if side == 'right' and name == 'front':
        b["right_front_finger1"] = {"rotation": [k(0, [0, 0, 0]), k(2.0, [0, 0, 0]), k(2.1, [-25, 0, 0]), k(2.2, [0, 0, 0]),
                                                 k(2.3, [-25, 0, 0]), k(2.4, [0, 0, 0]), k(5.0, [0, 0, 0])]}
    return b


perch = {"length": 5.0, "loop": True, "bones": {
    "body": {"position": [k(0, [0, -7, 0])]},
    "head": {"rotation": [k(0, [5, 0, 0]), k(3.0, [5, 0, 0]), k(3.6, [5, 12, 0], True), k(4.4, [5, 12, 0]), k(5.0, [5, 0, 0], True)]},
    **limbs(perch_limbs),
}}

# ---- walk: a slow, high-stepping crawl, diagonal pairs together, the body swaying low
T = 0.8


def walk_limbs(side, name, i, s):
    diag = (i + (0 if side == 'left' else 1)) % 2
    r, f = [], []
    for n in range(9):
        t = n / 8
        u = (t + 0.5 * diag) % 1.0
        swing = 22 * (1 - 4 * abs(u - 0.5))
        lift = 14 if u < 0.5 else 0
        r.append(k(t * T, [0, swing * s, -lift * s], True))
        f.append(k(t * T, [0, 0, lift * 0.5 * s], True))
    return {f"{side}_{name}_upper": {"rotation": r}, f"{side}_{name}_forearm": {"rotation": f}}


walk = {"length": T, "loop": True, "bones": {
    "body": {"position": [k(0, [0, -2, 0]), k(T / 4, [0, -1.5, 0], True), k(T / 2, [0, -2, 0], True), k(3 * T / 4, [0, -1.5, 0], True), k(T, [0, -2, 0])],
             "rotation": [k(0, [0, -3, 0], True), k(T / 2, [0, 3, 0], True), k(T, [0, -3, 0], True)]},
    "head": {"rotation": [k(0, [0, 4, 0], True), k(T / 2, [0, -4, 0], True), k(T, [0, 4, 0], True)]},
    **limbs(walk_limbs),
}}

# ---- rattle (loop, the telegraph): pressed down at the edge, gripping, the whole body shaking; head down at the aisle
R = 0.2


def rattle_limbs(side, name, i, s):
    return {f"{side}_{name}_upper": {"rotation": [k(0, [0, 0, 12 * s]), k(R / 2, [0, 0, 16 * s]), k(R, [0, 0, 12 * s])]},
            f"{side}_{name}_forearm": {"rotation": [k(0, [0, 0, -14 * s]), k(R / 2, [0, 0, -18 * s]), k(R, [0, 0, -14 * s])]}}


rattle = {"length": R, "loop": True, "bones": {
    "body": {"position": [k(0, [0, -5, 0]), k(R / 4, [0.4, -5.4, 0]), k(R / 2, [0, -5, 0]), k(3 * R / 4, [-0.4, -5.4, 0]), k(R, [0, -5, 0])],
             "rotation": [k(0, [8, 0, -2]), k(R / 2, [8, 0, 2]), k(R, [8, 0, -2])]},
    "head": {"rotation": [k(0, [35, 0, 0]), k(R / 2, [38, 0, 0]), k(R, [35, 0, 0])]},
    "jaw": {"rotation": [k(0, [15, 0, 0]), k(R / 2, [25, 0, 0]), k(R, [15, 0, 0])]},
    **limbs(rattle_limbs),
}}

# ---- drop (held while it falls): nose down, limbs thrown forward and wide
def drop_limbs(side, name, i, s):
    fwd = 35 if name == 'front' else -10
    return {f"{side}_{name}_upper": {"rotation": [k(0, [0, fwd * s, -25 * s])]},
            f"{side}_{name}_forearm": {"rotation": [k(0, [-30 if name == 'front' else 20, 0, -25 * s])]}}


drop = {"length": 0.5, "loop": True, "bones": {
    "body": {"rotation": [k(0, [-35, 0, 0])], "position": [k(0, [0, 2, 0])]},
    "head": {"rotation": [k(0, [-10, 0, 0])]},
    "jaw": {"rotation": [k(0, [35, 0, 0])]},
    **limbs(drop_limbs),
}}

# ---- swipe (0.6 s): rears on the hind limbs and rakes down with the right front
swipe = {"length": 0.6, "bones": {
    "body": {"rotation": [k(0, [0, 0, 0]), k(0.25, [-25, 0, 0], True), k(0.4, [10, 0, 0], True), k(0.6, [0, 0, 0], True)],
             "position": [k(0, [0, 0, 0]), k(0.25, [0, 3, 0], True), k(0.4, [0, -1, 0], True), k(0.6, [0, 0, 0], True)]},
    "right_front_upper": {"rotation": [k(0, [0, 0, 0]), k(0.25, [0, 30, 40], True), k(0.4, [0, -20, -30], True), k(0.6, [0, 0, 0], True)]},
    "right_front_forearm": {"rotation": [k(0, [0, 0, 0]), k(0.25, [-60, 0, 0], True), k(0.4, [30, 0, 0], True), k(0.6, [0, 0, 0], True)]},
    "jaw": {"rotation": [k(0, [0, 0, 0]), k(0.3, [30, 0, 0], True), k(0.6, [0, 0, 0], True)]},
}}

# ---- recoil (0.6 s): light on it: it jerks back and away, head turned, a forearm up
recoil = {"length": 0.6, "bones": {
    "body": {"position": [k(0, [0, 0, 0]), k(0.12, [0, 1, 3], True), k(0.6, [0, 0, 0], True)],
             "rotation": [k(0, [0, 0, 0]), k(0.12, [-15, 0, 0], True), k(0.6, [0, 0, 0], True)]},
    "head": {"rotation": [k(0, [0, 0, 0]), k(0.12, [-20, 35, 0], True), k(0.6, [0, 0, 0], True)]},
    "left_front_upper": {"rotation": [k(0, [0, 0, 0]), k(0.12, [0, 40, -35], True), k(0.6, [0, 0, 0], True)]},
    "left_front_forearm": {"rotation": [k(0, [0, 0, 0]), k(0.12, [-50, 0, 0], True), k(0.6, [0, 0, 0], True)]},
}}

print(json.dumps({
    "texture": "backrooms:entity/shelf_crawler/shelf_crawler",
    "texture_size": [64, 64],
    "hitbox": [1.0, 0.9],
    "shadow": 0.6,
    "parts": {"body": body},
    "animations": {"perch": perch, "walk": walk, "rattle": rattle, "drop": drop, "swipe": swipe, "recoil": recoil},
}, indent=1))
