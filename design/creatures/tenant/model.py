#!/usr/bin/env python3
"""The Tenant's model and animations: prints the cube entity JSON (pipe into `cube entity set backrooms:tenant`).

Run `cube entity uvpack backrooms:tenant` after setting it (keeps the painted pixels), then paint.py.
Model space is the game's: pixels, y down, ground at y 24, front -z, +x = the creature's left.
"""
import json

STOOP = 9          # forward lean of the torso at the hip, degrees
ARM_HANG = -STOOP  # arms hang plumb despite the stoop


def finger(pivot, length, rot):
    return {"pivot": pivot, "rotation": rot,
            "cubes": [{"uv": [0, 0], "from": [-0.5, 0, -0.5], "size": [1, length, 1]}]}


def arm(side):
    s = -1 if side == 'right' else 1          # right = -x
    m = {"mirror": True} if side == 'left' else {}
    return {
        "pivot": [4.5 * s, -15, 0], "rotation": [ARM_HANG, 0, -1.5 * s],
        "cubes": [{"uv": [0, 0], "from": [-1, -1, -1], "size": [2, 20, 2], **m}],
        "children": {
            # two long fingers splayed a little apart and a short one behind: long hands that hang to the knees
            f"{side}_finger_outer": finger([0.5 * s, 19, -0.5], 8, [0, 0, 9 * s]),
            f"{side}_finger_inner": finger([-0.5 * s, 19, -0.5], 7, [-5, 0, -8 * s]),
            f"{side}_finger_back": finger([0, 19, 0.5], 5, [14, 0, 0]),
        },
    }


def leg(side):
    s = -1 if side == 'right' else 1
    m = {"mirror": True} if side == 'left' else {}
    return {"pivot": [2 * s, 5, 0],
            "cubes": [{"uv": [0, 0], "from": [-1.5, 0, -1], "size": [3, 19, 2], **m}]}


parts = {
            "body": {
                "pivot": [0, 5, 0], "rotation": [STOOP, 0, 0],
                "cubes": [{"uv": [0, 0], "from": [-3.5, -16, -1], "size": [7, 16, 2]}],
                "children": {
                    "head": {
                        "pivot": [0, -16, 0], "rotation": [-STOOP + 3, 0, 0],
                        "cubes": [
                            {"uv": [0, 0], "from": [-1, -2, -1], "size": [2, 2, 2]},        # neck
                            {"uv": [0, 0], "from": [-2.5, -9, -2.5], "size": [5, 7, 4]},     # head
                        ],
                    },
                    "right_arm": arm('right'),
                    "left_arm": arm('left'),
                },
            },
            "right_leg": leg('right'),
            "left_leg": leg('left'),
}


def k(t, v, cr=True):
    return [round(t, 3), v, "catmullrom"] if cr else [round(t, 3), v]


# idle: almost still. A slow head tilt that holds too long, a faint sway from the ankles.
idle = {"length": 8.0, "loop": True, "bones": {
    "head": {"rotation": [k(0, [0, 0, 0]), k(2.0, [0, 0, 0]), k(3.6, [2, 0, 9]), k(5.8, [2, 0, 9]),
                          k(7.2, [0, 0, 0]), k(8.0, [0, 0, 0])]},
    "root": {"rotation": [k(0, [0, 0, 0]), k(2.0, [0, 0, 0.8]), k(4.0, [0.4, 0, 0]), k(6.0, [0, 0, -0.8]),
                          k(8.0, [0, 0, 0])]},
    "right_arm": {"rotation": [k(0, [0, 0, 0]), k(2.0, [0, 0, -0.8]), k(4.0, [-0.4, 0, 0]), k(6.0, [0, 0, 0.8]),
                               k(8.0, [0, 0, 0])]},
    "left_arm": {"rotation": [k(0, [0, 0, 0]), k(2.0, [0, 0, -0.8]), k(4.0, [-0.4, 0, 0]), k(6.0, [0, 0, 0.8]),
                              k(8.0, [0, 0, 0])]},
}}

# walk: long stiff strides from the hip (no knees), arms barely swinging, the head held level and still.
W = 1.6
LEG = 24
walk = {"length": W, "loop": True, "bones": {
    "right_leg": {"rotation": [k(0, [LEG, 0, 0], False), k(W / 2, [-LEG, 0, 0], False), k(W, [LEG, 0, 0], False)]},
    "left_leg": {"rotation": [k(0, [-LEG, 0, 0], False), k(W / 2, [LEG, 0, 0], False), k(W, [-LEG, 0, 0], False)]},
    "right_arm": {"rotation": [k(0, [-4, 0, 0]), k(W / 2, [4, 0, 0]), k(W, [-4, 0, 0])]},
    "left_arm": {"rotation": [k(0, [4, 0, 0]), k(W / 2, [-4, 0, 0]), k(W, [4, 0, 0])]},
    # a stiff stride lowers the hips when the legs are apart: drop the whole model by the leg's lost height
    "root": {"position": [k(0, [0, -1.7, 0]), k(W / 4, [0, 0, 0]), k(W / 2, [0, -1.7, 0]),
                          k(3 * W / 4, [0, 0, 0]), k(W, [0, -1.7, 0])],
             "rotation": [k(0, [0, 3, 0]), k(W / 2, [0, -3, 0]), k(W, [0, 3, 0])]},
    "body": {"rotation": [k(0, [0, -2, 0]), k(W / 2, [0, 2, 0]), k(W, [0, -2, 0])]},
    "head": {"rotation": [k(0, [0, -1, 0]), k(W / 2, [0, 1, 0]), k(W, [0, -1, 0])]},
}}

# turn_head (once, holds the last pose): it stands facing the wall with the player behind it. Still for a beat,
# then the head turns over its right shoulder in stiff steps, the body not moving at all, round to face straight
# back, and keeps going 20 degrees too far with a small roll. It stays there.
turn = {"length": 3.0, "loop": False, "bones": {
    "head": {"rotation": [k(0, [0, 0, 0], False), k(0.6, [0, 0, 0], False),
                          k(1.0, [0, 70, 0], False), k(1.4, [0, 78, 1], False),
                          k(1.9, [0, 160, 3], False), k(2.2, [0, 170, 4], False),
                          k(3.0, [0, 200, 9], False)]},
}}


def mirror(anim):
    """The animation mirrored left/right (across the model's x = 0 plane): rotations keep x and negate y and z,
    positions negate x, and bones named left_/right_ swap sides. Same timing and interpolation."""
    def side(name):
        return ('left_' + name[6:] if name.startswith('right_') else
                'right_' + name[5:] if name.startswith('left_') else name)

    bones = {}
    for bone, chans in anim["bones"].items():
        out = {}
        for ch, keys in chans.items():
            sx, sy, sz = (1, -1, -1) if ch == "rotation" else (-1, 1, 1) if ch == "position" else (1, 1, 1)
            out[ch] = [[kf[0], [kf[1][0] * sx, kf[1][1] * sy, kf[1][2] * sz]] + kf[2:] for kf in keys]
        bones[side(bone)] = out
    return {**anim, "bones": bones}


# turn_head_left: the exact mirror, over its left shoulder. The game picks the side the player is on.
turn_left = mirror(turn)

model = {
    "texture": "backrooms:entity/tenant/tenant",
    "glow": "backrooms:entity/tenant/tenant_eyes",
    "texture_size": [64, 64],
    "hitbox": [0.6, 2.75],
    "shadow": 0.4,
    "parts": parts,
    "animations": {"idle": idle, "walk": walk, "turn_head": turn, "turn_head_left": turn_left},
}

if __name__ == '__main__':
    print(json.dumps(model, indent=1))
