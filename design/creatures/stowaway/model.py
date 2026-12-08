#!/usr/bin/env python3
"""The Stowaway's model and animations: prints the cube entity JSON (pipe into `cube entity set backrooms:stowaway`).

Model space is the game's: pixels, y down, ground at y 24, front -z, +x = the creature's left.

A small pale thing living in a cardboard box like a hermit crab: a 10 x 7 x 10 box (Level 1's own cardboard), its
front flap pushed up a little, two eye-beads in the gap and two small pincers under it. Six jointed legs carry the box
6 px off the floor when it runs; when it nests the box sits flat on the floor and the legs fold under, only the
knuckles showing.
"""
import json

LIFT = 6  # how far the legs raise the box off the floor


def k(t, v, cr=False):
    return [round(t, 3), v, "catmullrom"] if cr else [round(t, 3), v]


LEGS = [('front', -3.0, 35), ('middle', 0.0, 0), ('hind', 3.0, -35)]
FEMUR, SHIN = -32, 22   # standing: thigh raised 30, shin 20 back down from it (10 out from vertical)
N_FEMUR, N_SHIN = 10, 75  # nested: thigh out level at the floor, shin folded in under the box


def leg(side, name, z, yaw):
    s = 1 if side == 'left' else -1
    m = {"mirror": True} if side == 'left' else {}
    return {
        # hip on the box's side near its bottom edge; the thigh reaches out and up, the shin down to the floor
        "pivot": [4.5 * s, -1.5, z], "rotation": [0, yaw * s, FEMUR * s],
        "cubes": [{"uv": [0, 0], "from": ([0, -0.5, -0.5] if s > 0 else [-4, -0.5, -0.5]), "size": [4, 1, 1], **m}],
        "children": {
            f"{side}_{name}_shin": {
                "pivot": [4 * s, 0, 0], "rotation": [0, 0, SHIN * s],
                "cubes": [{"uv": [0, 0], "from": [-0.5, 0, -0.5], "size": [1, 10, 1], "inflate": 0.03, **m}],  # inflate: no flicker at the knee
            }
        },
    }


def pincer(side):
    s = 1 if side == 'left' else -1
    m = {"mirror": True} if side == 'left' else {}
    return {
        "pivot": [2.5 * s, -1.5, -5], "rotation": [-10, -20 * s, 0],
        "cubes": [{"uv": [0, 0], "from": [-1, -0.5, -3], "size": [2, 1, 3], **m}],
    }


body = {
    "pivot": [0, 24 - LIFT, 0],
    "cubes": [
        {"uv": [0, 0], "from": [-5, -7, -5], "size": [10, 7, 10]},   # the box
    ],
    "children": {
        # the front flap, hinged on the top front edge, pushed up and out
        "flap": {"pivot": [0, -7, -5], "rotation": [-35, 0, 0],
                 "cubes": [{"uv": [0, 0], "from": [-5, 0, -4], "size": [10, 0, 4]}]},
        "eyes": {"pivot": [0, -5.5, -5],
                 "cubes": [{"uv": [0, 0], "from": [-3, -0.5, -0.75], "size": [1, 1, 1]},
                           {"uv": [0, 0], "from": [2, -0.5, -0.75], "size": [1, 1, 1]}]},
        "left_pincer": pincer('left'),
        "right_pincer": pincer('right'),
    },
}
for side in ('left', 'right'):
    for name, z, yaw in LEGS:
        body["children"][f"{side}_{name}_leg"] = leg(side, name, z, yaw)


def legs_anim(fn):
    """Bones for every leg from fn(side, name, index) -> {bone: channels}."""
    out = {}
    for side in ('left', 'right'):
        for i, (name, z, yaw) in enumerate(LEGS):
            out.update(fn(side, name, i))
    return out


# Keyframes add to the rest pose (the standing one above).
DF, DS = N_FEMUR - FEMUR, N_SHIN - SHIN   # nested pose as a change from standing


# ---- nest: box on the floor, legs folded in under it, only the knuckles at its edges; it breathes now and then
def nest_legs(side, name, i):
    s = 1 if side == 'left' else -1
    return {f"{side}_{name}_leg": {"rotation": [k(0, [0, 0, DF * s])]},
            f"{side}_{name}_shin": {"rotation": [k(0, [0, 0, DS * s])]}}


nest = {"length": 4.0, "loop": True, "bones": {
    "body": {"position": [k(0, [0, -LIFT, 0]), k(2.6, [0, -LIFT, 0]), k(2.9, [0, -LIFT + 0.4, 0], True),
                          k(3.3, [0, -LIFT, 0], True), k(4.0, [0, -LIFT, 0])]},
    "flap": {"rotation": [k(0, [25, 0, 0]), k(2.6, [25, 0, 0]), k(3.0, [12, 0, 0], True), k(3.5, [25, 0, 0], True), k(4.0, [25, 0, 0])]},
    "left_pincer": {"rotation": [k(0, [10, 20, 0])], "position": [k(0, [0, 0, 1.5])]},
    "right_pincer": {"rotation": [k(0, [10, -20, 0])], "position": [k(0, [0, 0, 1.5])]},
    "eyes": {"position": [k(0, [0, 0, 0.5]), k(1.2, [0, 0, 0.5]), k(1.3, [0, 0, 0]), k(2.2, [0, 0, 0]), k(2.3, [0, 0, 0.5])]},
    **legs_anim(nest_legs),
}}

T = 0.3  # one scuttle cycle


# ---- walk: a fast scuttle, legs in two alternating triples (front+hind of one side with the middle of the other)
def walk_legs(side, name, i):
    s = 1 if side == 'left' else -1
    phase = 0.5 * ((i + (0 if side == 'left' else 1)) % 2)
    r, sh = [], []
    for n in range(9):
        t = n / 8
        u = (t + phase) % 1.0
        swing = 20 * (1 - 4 * abs(u - 0.5)) if True else 0      # sweeps forward and back
        lift = 15 if u < 0.5 else 0                            # raised on the forward sweep
        r.append(k(t * T, [0, swing * s, -lift * s]))
        sh.append(k(t * T, [0, 0, lift * 0.6 * s]))
    return {f"{side}_{name}_leg": {"rotation": r}, f"{side}_{name}_shin": {"rotation": sh}}


walk = {"length": T, "loop": True, "bones": {
    "body": {"position": [k(0, [0, 0, 0]), k(T / 4, [0, 0.5, 0]), k(T / 2, [0, 0, 0]), k(3 * T / 4, [0, 0.5, 0]), k(T, [0, 0, 0])],
             "rotation": [k(0, [0, 0, -2]), k(T / 2, [0, 0, 2]), k(T, [0, 0, -2])]},
    "flap": {"rotation": [k(0, [0, 0, 0]), k(T / 2, [-8, 0, 0]), k(T, [0, 0, 0])]},
    **legs_anim(walk_legs),
}}


# ---- rise (0.3 s): legs unfold and push the box up; settle (0.4 s): the reverse
def unfold(t0, t1, up):
    def fn(side, name, i):
        s = 1 if side == 'left' else -1
        nf, ns, z = [0, 0, DF * s], [0, 0, DS * s], [0, 0, 0]
        return {f"{side}_{name}_leg": {"rotation": [k(t0, nf if up else z), k(t1, z if up else nf, True)]},
                f"{side}_{name}_shin": {"rotation": [k(t0, ns if up else z), k(t1, z if up else ns, True)]}}
    return fn


rise = {"length": 0.3, "bones": {
    "body": {"position": [k(0, [0, -LIFT, 0]), k(0.2, [0, 1, 0], True), k(0.3, [0, 0, 0], True)]},
    "flap": {"rotation": [k(0, [25, 0, 0]), k(0.15, [-15, 0, 0], True), k(0.3, [0, 0, 0], True)]},
    "left_pincer": {"rotation": [k(0, [10, 20, 0]), k(0.3, [0, 0, 0])], "position": [k(0, [0, 0, 1.5]), k(0.3, [0, 0, 0])]},
    "right_pincer": {"rotation": [k(0, [10, -20, 0]), k(0.3, [0, 0, 0])], "position": [k(0, [0, 0, 1.5]), k(0.3, [0, 0, 0])]},
    "eyes": {"position": [k(0, [0, 0, 0.5]), k(0.3, [0, 0, 0])]},
    **legs_anim(unfold(0, 0.2, True)),
}}
settle = {"length": 0.4, "bones": {
    "body": {"position": [k(0, [0, 0, 0]), k(0.1, [0, 0.5, 0], True), k(0.35, [0, -LIFT, 0], True), k(0.4, [0, -LIFT, 0])]},
    "flap": {"rotation": [k(0, [0, 0, 0]), k(0.4, [25, 0, 0], True)]},
    "left_pincer": {"rotation": [k(0, [0, 0, 0]), k(0.3, [10, 20, 0])], "position": [k(0, [0, 0, 0]), k(0.3, [0, 0, 1.5])]},
    "right_pincer": {"rotation": [k(0, [0, 0, 0]), k(0.3, [10, -20, 0])], "position": [k(0, [0, 0, 0]), k(0.3, [0, 0, 1.5])]},
    "eyes": {"position": [k(0, [0, 0, 0]), k(0.4, [0, 0, 0.5])]},
    **legs_anim(unfold(0.05, 0.35, False)),
}}

print(json.dumps({
    "texture": "backrooms:entity/stowaway/stowaway",
    "glow": "backrooms:entity/stowaway/stowaway_eyes",
    "texture_size": [64, 32],
    "hitbox": [0.625, 0.5],
    "shadow": 0.35,
    "parts": {"body": body},
    "animations": {"nest": nest, "walk": walk, "rise": rise, "settle": settle},
}, indent=1))
