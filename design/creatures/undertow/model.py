#!/usr/bin/env python3
"""The Undertow's model and animations: prints the cube entity JSON (pipe into `cube entity set backrooms:undertow`).

Model space is the game's: pixels, y down, ground at y 24, front -z, +x = the creature's left.

Something drowned and grown long that lies face down on the floor of the flooded sumps, under a block of water: a
sodden grey-white torso 10 wide and 4 thick, a heavy hairless head with a slack jaw, two long arms laid out ahead of it
on the floor with wide flat hands, the legs trailing behind like weed. All of it under 6 px tall, so it lies fully
under waist-deep water. It pulls itself along hand over hand. When it grabs, the shoulders and head come up, the arms
swing up and the hands close round the shins of whoever stands in front of it, then pull.
"""
import json


def k(t, v, cr=False):
    return [round(t, 3), v, "catmullrom"] if cr else [round(t, 3), v]


def arm(side):
    s = 1 if side == 'left' else -1
    m = {"mirror": True} if side == 'left' else {}
    return {
        # shoulder on the torso's front corner; the arm lies forward along the floor, a little splayed
        "pivot": [5 * s, -2, -4], "rotation": [0, -14 * s, 0],
        "cubes": [{"uv": [0, 0], "from": [-1, -1, -9], "size": [2, 2, 9], **m}],
        "children": {
            f"{side}_forearm": {
                "pivot": [0, 0, -9], "rotation": [0, 10 * s, 0],
                "cubes": [{"uv": [0, 0], "from": [-1, -1, -9], "size": [2, 2, 9], "inflate": 0.02, **m}],
                "children": {
                    f"{side}_hand": {
                        "pivot": [0, 0.5, -9], "rotation": [0, 0, 0],
                        "cubes": [{"uv": [0, 0], "from": [-2, -0.5, -5], "size": [4, 1, 5], **m}],
                    }
                },
            }
        },
    }


def leg(side):
    s = 1 if side == 'left' else -1
    m = {"mirror": True} if side == 'left' else {}
    return {"pivot": [2.5 * s, -1.55, 6], "rotation": [0, 6 * s, 0],
            "cubes": [{"uv": [0, 0], "from": [-2, -1.5, 0], "size": [4, 3, 11], **m}]}


body = {
    "pivot": [0, 24, 0],
    "cubes": [{"uv": [0, 0], "from": [-5, -4, -6], "size": [10, 4, 13]}],   # the torso, lying flat
    "children": {
        "head": {"pivot": [0, -2.5, -6],
                 "cubes": [{"uv": [0, 0], "from": [-3.5, -3, -6], "size": [7, 5, 6]}],
                 "children": {"jaw": {"pivot": [0, 2, -1],
                                      "cubes": [{"uv": [0, 0], "from": [-3, 0, -5], "size": [6, 1, 5]}]}}},
        "left_arm": arm('left'),
        "right_arm": arm('right'),
        "left_leg": leg('left'),
        "right_leg": leg('right'),
    },
}

# ---- lurk: lying still; the fingers curl and spread, the body lifts a hair with the water
lurk = {"length": 5.0, "loop": True, "bones": {
    "body": {"position": [k(0, [0, 0, 0]), k(2.5, [0, 0.4, 0], True), k(5.0, [0, 0, 0], True)]},
    "left_hand": {"rotation": [k(0, [0, 0, 0]), k(1.4, [14, 0, 0], True), k(2.2, [0, 0, 0], True), k(5.0, [0, 0, 0])]},
    "right_hand": {"rotation": [k(0, [0, 0, 0]), k(3.0, [0, 0, 0]), k(3.8, [16, 0, 0], True), k(4.6, [0, 0, 0], True), k(5.0, [0, 0, 0])]},
    "jaw": {"rotation": [k(0, [6, 0, 0]), k(2.5, [14, 0, 0], True), k(5.0, [6, 0, 0], True)]},
    "left_leg": {"rotation": [k(0, [0, 0, 0]), k(2.5, [0, 5, 0], True), k(5.0, [0, 0, 0], True)]},
    "right_leg": {"rotation": [k(0, [0, 0, 0]), k(2.5, [0, -4, 0], True), k(5.0, [0, 0, 0], True)]},
}}

# ---- walk: hand over hand; one arm reaches ahead and drags, then the other; the body slides, the legs trail
T = 1.0


def reach(phase):
    """Shoulder yaw/pitch and forearm bend over one cycle for an arm that reaches at `phase`."""
    sh, fa = [], []
    for n in range(9):
        t = n / 8
        u = (t + phase) % 1.0
        if u < 0.35:      # reaching forward: lifted a little, swung out
            a = u / 0.35
            sh.append(k(t * T, [-12 * (1 - abs(2 * a - 1)), 0, 0], True))
            fa.append(k(t * T, [0, 0, 0], True))
        else:             # dragging back along the floor
            a = (u - 0.35) / 0.65
            sh.append(k(t * T, [0, 18 * a, 0], True))
            fa.append(k(t * T, [0, -20 * a, 0], True))
    return sh, fa


lsh, lfa = reach(0.0)
rsh, rfa = reach(0.5)
rsh = [[t, [v[0], -v[1], v[2]], *rest] for t, v, *rest in rsh]
rfa = [[t, [v[0], -v[1], v[2]], *rest] for t, v, *rest in rfa]
walk = {"length": T, "loop": True, "bones": {
    "left_arm": {"rotation": lsh}, "left_forearm": {"rotation": lfa},
    "right_arm": {"rotation": rsh}, "right_forearm": {"rotation": rfa},
    "body": {"rotation": [k(0, [0, 3, 0]), k(0.5 * T, [0, -3, 0], True), k(T, [0, 3, 0], True)]},
    "head": {"rotation": [k(0, [0, -4, 0]), k(0.5 * T, [0, 4, 0], True), k(T, [0, -4, 0], True)]},
    "left_leg": {"rotation": [k(0, [0, 8, 0]), k(0.5 * T, [0, -4, 0], True), k(T, [0, 8, 0], True)]},
    "right_leg": {"rotation": [k(0, [0, 4, 0]), k(0.5 * T, [0, -8, 0], True), k(T, [0, 4, 0], True)]},
}}

# ---- grab: the shoulders and head come up out of the silt, the arms swing up in front and the hands close on the
# shins of someone standing ~1 block ahead (hands about 5 px up, 14 px ahead), then it holds
G = 0.6
grab = {"length": G, "loop": False, "bones": {
    "body": {"rotation": [k(0, [0, 0, 0]), k(0.25, [-14, 0, 0], True), k(G, [-10, 0, 0], True)],
             "position": [k(0, [0, 0, 0]), k(0.25, [0, 1, 0], True), k(G, [0, 0.5, 0])]},
    "head": {"rotation": [k(0, [0, 0, 0]), k(0.25, [-25, 0, 0], True), k(G, [-20, 0, 0])]},
    "jaw": {"rotation": [k(0, [0, 0, 0]), k(0.2, [35, 0, 0], True), k(G, [30, 0, 0])]},
    "left_arm": {"rotation": [k(0, [0, 0, 0]), k(0.25, [-50, 30, 0], True), k(0.45, [-14, 8, 0], True), k(G, [-10, 8, 0])]},
    "left_forearm": {"rotation": [k(0, [0, 0, 0]), k(0.25, [-30, -10, 0], True), k(0.45, [10, 0, 0], True), k(G, [4, 0, 0])]},
    "left_hand": {"rotation": [k(0, [0, 0, 0]), k(0.3, [-20, 0, 0], True), k(0.45, [40, 0, -60], True), k(G, [45, 0, -70])]},
    "right_arm": {"rotation": [k(0, [0, 0, 0]), k(0.25, [-50, -30, 0], True), k(0.45, [-14, -8, 0], True), k(G, [-10, -8, 0])]},
    "right_forearm": {"rotation": [k(0, [0, 0, 0]), k(0.25, [-30, 10, 0], True), k(0.45, [10, 0, 0], True), k(G, [4, 0, 0])]},
    "right_hand": {"rotation": [k(0, [0, 0, 0]), k(0.3, [-20, 0, 0], True), k(0.45, [40, 0, 60], True), k(G, [45, 0, 70])]},
}}

# ---- hold: from the grab's end pose (keyframes repeat it), the arms haul down in slow pulls, the jaw works
H = 1.2


def held(base, wob):
    return [k(0, base), k(0.4 * H, [base[0] + wob[0], base[1] + wob[1], base[2] + wob[2]], True), k(H, base, True)]


hold = {"length": H, "loop": True, "bones": {
    "body": {"rotation": held([-10, 0, 0], [3, 0, 0]), "position": [k(0, [0, 0.5, 0])]},
    "head": {"rotation": held([-20, 0, 0], [-6, 0, 0])},
    "jaw": {"rotation": held([30, 0, 0], [10, 0, 0])},
    "left_arm": {"rotation": held([-10, 8, 0], [12, 0, 0])},
    "left_forearm": {"rotation": held([4, 0, 0], [8, 0, 0])},
    "left_hand": {"rotation": [k(0, [45, 0, -70])]},
    "right_arm": {"rotation": held([-10, -8, 0], [12, 0, 0])},
    "right_forearm": {"rotation": held([4, 0, 0], [8, 0, 0])},
    "right_hand": {"rotation": [k(0, [45, 0, 70])]},
}}

# ---- release: the hands open, the arms fall back flat, the body settles
release = {"length": 0.6, "loop": False, "bones": {
    "body": {"rotation": [k(0, [-10, 0, 0]), k(0.6, [0, 0, 0], True)], "position": [k(0, [0, 0.5, 0]), k(0.6, [0, 0, 0], True)]},
    "head": {"rotation": [k(0, [-20, 0, 0]), k(0.6, [0, 0, 0], True)]},
    "jaw": {"rotation": [k(0, [30, 0, 0]), k(0.6, [6, 0, 0], True)]},
    "left_arm": {"rotation": [k(0, [-10, 8, 0]), k(0.6, [0, 0, 0], True)]},
    "left_forearm": {"rotation": [k(0, [4, 0, 0]), k(0.6, [0, 0, 0], True)]},
    "left_hand": {"rotation": [k(0, [45, 0, -70]), k(0.2, [0, 0, -20], True), k(0.6, [0, 0, 0], True)]},
    "right_arm": {"rotation": [k(0, [-10, -8, 0]), k(0.6, [0, 0, 0], True)]},
    "right_forearm": {"rotation": [k(0, [4, 0, 0]), k(0.6, [0, 0, 0], True)]},
    "right_hand": {"rotation": [k(0, [45, 0, 70]), k(0.2, [0, 0, 20], True), k(0.6, [0, 0, 0], True)]},
}}

print(json.dumps({
    "texture": "backrooms:entity/undertow/undertow",
    "texture_size": [64, 64],
    "hitbox": [1.25, 0.5],
    "shadow": 0.0,
    "parts": {"body": body},
    "animations": {"lurk": lurk, "walk": walk, "grab": grab, "hold": hold, "release": release},
}, indent=1))
