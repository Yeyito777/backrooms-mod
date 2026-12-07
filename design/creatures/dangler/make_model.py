#!/usr/bin/env python3
"""Dangler model + animations -> JSON on stdout (pipe into `cube entity set backrooms:dangler`).

Model space: pixels, y down, ground y 24, ceiling (tile line) y -40 (Level 0 rooms are 4 blocks tall), front -z,
+x = its left. Everything hangs from a body tucked in the 10 px recess of
backrooms:block/broken_ceiling_tile_missing (y -40..-50).
"""
import json
import math
import sys

TEX = 'backrooms:entity/dangler/dangler'

# arm chain lengths (px): upper, mid, lower, palm, fingers -> -42 .. 17 (half a block above the carpet)
UP, MID, LOW, PALM, FING = 18, 18, 13, 3, 6
# shoulders and body, 2 px above the tile line
TOP = -42
SHOULDER_X = 5


def arm(side):
    """side -1 = right (creature's right, -x), +1 = left."""
    m = side > 0
    inner = -side  # direction toward the middle

    def c(frm, size):
        d = {'uv': [0, 0], 'from': frm, 'size': size}
        if m:
            d['mirror'] = True
        return d

    fingers = {'pivot': [0, PALM, 0], 'cubes': [
        c([-2.5, 0, -0.5], [1, FING, 1]),
        c([-0.5, 0, -0.5], [1, FING + 1, 1]),
        c([1.5, 0, -0.5], [1, FING, 1]),
    ]}
    thumb = {'pivot': [inner * 2.5, 1, 0], 'rotation': [0, 0, inner * -25],
             'cubes': [c([-0.5 + inner * 0.5, 0, -0.5], [1, 4, 1])]}
    n = 'left' if m else 'right'
    hand = {'pivot': [0, LOW, 0], 'cubes': [c([-2.5, 0, -0.5], [5, PALM, 1])],
            'children': {f'{n}_fingers': fingers, f'{n}_thumb': thumb}}
    # rest pose: a slack hang, not a straight pole: elbows bowed out a little, hands bent back at the wrist
    hand['rotation'] = [10, 0, 0]
    fingers['rotation'] = [-12, 0, 0]
    lower = {'pivot': [0, MID, 0], 'rotation': [5, 0, inner * 2], 'cubes': [c([-1, 0, -1], [2, LOW, 2])],
             'children': {f'{n}_hand': hand}}
    mid = {'pivot': [0, UP, 0], 'rotation': [-7, 0, inner * 5], 'cubes': [c([-1, 0, -1], [2, MID, 2])],
           'children': {f'{n}_arm_lower': lower}}
    upper = {'pivot': [side * SHOULDER_X, TOP, 0], 'rotation': [3, 0, inner * -3], 'cubes': [c([-1, 0, -1], [2, UP, 2])],
             'children': {f'{n}_arm_mid': mid}}
    return n, upper


def parts():
    body = {'pivot': [0, TOP, 1], 'cubes': [
        {'uv': [0, 0], 'from': [-6, -7, -4], 'size': [12, 6, 9]},      # hunched back, abs y -49..-43
    ], 'children': {
        'head': {'pivot': [0, -1, -2], 'cubes': [
            {'uv': [0, 0], 'from': [-3, -2, -3], 'size': [6, 4, 6]},  # face points down, abs y -44..-40.5
        ]},
    }}
    # no root part: a bone named root in an animation moves the whole model (retract uses it)
    out = {'body': body}
    for s in (-1, 1):
        n, a = arm(s)
        out[f'{n}_arm_upper'] = a
    return out


# ---------- animations ----------

def r(v):
    return [round(x, 2) for x in v]


def wave(t, period, lag, amp):
    return amp * math.sin(2 * math.pi * (t - lag) / period)


def idle():
    L, P, step = 4.0, 4.0, 0.25
    bones = {}
    chain = ['arm_upper', 'arm_mid', 'arm_lower', 'hand']
    # absolute swing (deg) and lag (s) per segment: lower segments swing further and later
    ax = [3.0, 5.0, 7.0, 8.0]
    az = [1.5, 2.5, 3.5, 4.0]
    lag = [0.0, 0.35, 0.7, 1.0]
    for side, phase in (('right', 0.0), ('left', 1.3)):
        for i, seg in enumerate(chain):
            keys = []
            t = 0.0
            while t <= L + 1e-6:
                absx = wave(t, P, phase + lag[i], ax[i])
                absz = wave(t, P, phase + lag[i] + 1.0, az[i])
                prevx = wave(t, P, phase + lag[i - 1], ax[i - 1]) if i else 0
                prevz = wave(t, P, phase + lag[i - 1] + 1.0, az[i - 1]) if i else 0
                keys.append([round(t, 3), r([absx - prevx, 0, absz - prevz]), 'catmullrom'])
                t += step
            # subtract the t=0 pose: idle starts and ends exactly on the rest hang (all channels 0), the pose
            # lower ends on and reach/retract start from; this only shifts each channel's mean by a few degrees
            k0 = keys[0][1]
            for kk in keys:
                kk[1] = r([a - b for a, b in zip(kk[1], k0)])
            bones[f'{side}_{seg}'] = {'rotation': keys}
        # fingers flex a little, slowly
        bones[f'{side}_fingers'] = {'rotation': [
            [0, [0, 0, 0], 'catmullrom'], [2.0, r([-8 if side == 'right' else -4, 0, 0]), 'catmullrom'],
            [4.0, [0, 0, 0], 'catmullrom']]}
    return {'length': L, 'loop': True, 'bones': bones}


# reach end pose (also retract_grab's start): the arms angled ~45 deg toward the player, forearms hooking back
# down so the hands close at about chest height 2 blocks out, fingers curled shut
REACH_END = {'arm_upper': [-38, 0, 4], 'arm_mid': [-4, 0, 0], 'arm_lower': [22, 0, 0], 'hand': [-10, 0, 0],
             'fingers': [-95, 0, 0], 'thumb': [-60, 0, 0]}


def k(*pts):
    return [[t, r(v), 'catmullrom'] for t, v in pts]


def inward(v, side):
    """z rotations are given as 'toward the middle'; the left arm's sign is the mirror of the right's."""
    s = 1 if side == 'left' else -1
    return [v[0], v[1], v[2] * s]


def reach():
    L = 1.0
    bones = {}
    for side in ('right', 'left'):
        e = {n: inward(v, side) for n, v in REACH_END.items()}
        i = lambda v: inward(v, side)
        bones[f'{side}_arm_upper'] = {'rotation': k(
            (0, [0, 0, 0]), (0.25, i([10, 0, -3])), (0.5, i([-36, 0, 2])), (0.7, i([-44, 0, 5])), (1.0, e['arm_upper']))}
        bones[f'{side}_arm_mid'] = {'rotation': k(
            (0, [0, 0, 0]), (0.25, [-4, 0, 0]), (0.5, [-10, 0, 0]), (0.7, [-4, 0, 0]), (1.0, e['arm_mid']))}
        bones[f'{side}_arm_lower'] = {'rotation': k(
            (0, [0, 0, 0]), (0.25, [-6, 0, 0]), (0.5, [8, 0, 0]), (0.7, [24, 0, 0]), (1.0, e['arm_lower']))}
        bones[f'{side}_hand'] = {'rotation': k(
            (0, [0, 0, 0]), (0.25, [-4, 0, 0]), (0.5, [14, 0, 0]), (0.7, [-4, 0, 0]), (1.0, e['hand']))}
        bones[f'{side}_fingers'] = {'rotation': k(
            (0, [0, 0, 0]), (0.25, [20, 0, 0]), (0.55, [24, 0, 0]), (0.75, [-75, 0, 0]), (1.0, e['fingers']))}
        bones[f'{side}_thumb'] = {'rotation': k(
            (0, [0, 0, 0]), (0.25, i([0, 0, 12])), (0.55, i([0, 0, 14])), (0.75, [-45, 0, 0]), (1.0, e['thumb']))}
    # the shape in the hole pulls up, then drops toward the tile line as it lunges
    bones['body'] = {'position': k((0, [0, 0, 0]), (0.25, [0, 1, 0]), (0.5, [0, -2, -1]), (1.0, [0, -2, -1]))}
    return {'length': L, 'loop': False, 'bones': bones}


# hidden pose: where both retracts end and lower starts. The model is lifted 70 px, behind the plenum.
HIDDEN = {'arm_upper': [0, 0, 6], 'arm_mid': [0, 0, 0], 'arm_lower': [0, 0, 0], 'hand': [0, 0, 0],
          'fingers': [-60, 0, 0], 'thumb': [-40, 0, 0]}
HIDDEN_ROOT = [0, 70, 0]


def retract_grab():
    """From reach's end pose (claws shut) up into the hole."""
    L = 1.2
    bones = {}
    for side in ('right', 'left'):
        e = {n: inward(v, side) for n, v in REACH_END.items()}
        h = {n: inward(v, side) for n, v in HIDDEN.items()}
        i = lambda v: inward(v, side)
        # snap back to hanging, then lean in (z) so both hands rise through the middle of the hole
        bones[f'{side}_arm_upper'] = {'rotation': k(
            (0, e['arm_upper']), (0.25, i([6, 0, 5])), (0.6, h['arm_upper']), (1.2, h['arm_upper']))}
        bones[f'{side}_arm_mid'] = {'rotation': k(
            (0, e['arm_mid']), (0.25, [6, 0, 0]), (0.6, [-3, 0, 0]), (1.2, h['arm_mid']))}
        bones[f'{side}_arm_lower'] = {'rotation': k(
            (0, e['arm_lower']), (0.25, [-8, 0, 0]), (0.6, [4, 0, 0]), (1.2, h['arm_lower']))}
        bones[f'{side}_hand'] = {'rotation': k(
            (0, e['hand']), (0.25, [-12, 0, 0]), (0.6, [6, 0, 0]), (1.2, h['hand']))}
        bones[f'{side}_fingers'] = {'rotation': k((0, e['fingers']), (0.6, [-80, 0, 0]), (1.2, h['fingers']))}
        bones[f'{side}_thumb'] = {'rotation': k((0, e['thumb']), (1.2, h['thumb']))}
    bones['body'] = {'position': k((0, [0, -2, -1]), (0.25, [0, 0, 0]), (1.2, [0, 0, 0]))}
    # the whole thing is hauled up through the hole, behind the plenum (y -50 and above)
    bones['root'] = {'position': k((0, [0, 0, 0]), (0.25, [0, -1, 0]), (0.5, [0, 13, 0]), (0.9, [0, 58, 0]),
                                   (1.2, HIDDEN_ROOT))}
    return {'length': L, 'loop': False, 'bones': bones}


def retract():
    """From the rest hang (after idle or lower) up into the hole: a startled, quick haul."""
    L = 1.2
    bones = {}
    for side in ('right', 'left'):
        h = {n: inward(v, side) for n, v in HIDDEN.items()}
        i = lambda v: inward(v, side)
        z = [0, 0, 0]
        bones[f'{side}_arm_upper'] = {'rotation': k(
            (0, z), (0.2, i([-4, 0, 4])), (0.5, h['arm_upper']), (1.2, h['arm_upper']))}
        bones[f'{side}_arm_mid'] = {'rotation': k((0, z), (0.2, [5, 0, 0]), (0.6, [-2, 0, 0]), (1.2, h['arm_mid']))}
        bones[f'{side}_arm_lower'] = {'rotation': k((0, z), (0.2, [6, 0, 0]), (0.6, [3, 0, 0]), (1.2, h['arm_lower']))}
        bones[f'{side}_hand'] = {'rotation': k((0, z), (0.2, [8, 0, 0]), (0.6, [4, 0, 0]), (1.2, h['hand']))}
        bones[f'{side}_fingers'] = {'rotation': k((0, z), (0.2, [-35, 0, 0]), (1.2, h['fingers']))}
        bones[f'{side}_thumb'] = {'rotation': k((0, z), (0.2, [-20, 0, 0]), (1.2, h['thumb']))}
    bones['body'] = {'position': k((0, [0, 0, 0]), (0.2, [0, 1, 0]), (0.5, [0, 0, 0]), (1.2, [0, 0, 0]))}
    bones['root'] = {'position': k((0, [0, 0, 0]), (0.2, [0, -1, 0]), (0.5, [0, 13, 0]), (0.9, [0, 58, 0]),
                                   (1.2, HIDDEN_ROOT))}
    return {'length': L, 'loop': False, 'bones': bones}


def lower():
    """From hidden down to the rest hang, slow and quiet: straight down the middle of the hole, then settle."""
    L = 1.5
    bones = {}
    for side in ('right', 'left'):
        h = {n: inward(v, side) for n, v in HIDDEN.items()}
        i = lambda v: inward(v, side)
        z = [0, 0, 0]
        bones[f'{side}_arm_upper'] = {'rotation': k(
            (0, h['arm_upper']), (0.6, h['arm_upper']), (1.0, i([0, 0, 4])), (1.3, i([1, 0, -1])), (1.5, z))}
        bones[f'{side}_arm_mid'] = {'rotation': k((0, z), (1.0, z), (1.3, [-2, 0, 0]), (1.5, z))}
        bones[f'{side}_arm_lower'] = {'rotation': k((0, z), (1.0, [2, 0, 0]), (1.3, [-3, 0, 0]), (1.5, z))}
        bones[f'{side}_hand'] = {'rotation': k((0, z), (1.0, [4, 0, 0]), (1.3, [-3, 0, 0]), (1.5, z))}
        # fingers uncurl as they come out of the hole
        bones[f'{side}_fingers'] = {'rotation': k((0, h['fingers']), (0.6, h['fingers']), (1.1, [-15, 0, 0]),
                                                  (1.5, z))}
        bones[f'{side}_thumb'] = {'rotation': k((0, h['thumb']), (0.6, h['thumb']), (1.2, [-5, 0, 0]), (1.5, z))}
    bones['body'] = {'position': k((0, [0, 0, 0]), (1.5, [0, 0, 0]))}
    # eases down: hidden until ~0.4 s (root above ~57 px), a slight sag past the rest at 1.25 s, then rest
    bones['root'] = {'position': k((0, HIDDEN_ROOT), (0.35, [0, 60, 0]), (0.9, [0, 13, 0]), (1.25, [0, -1, 0]),
                                   (1.5, [0, 0, 0]))}
    return {'length': L, 'loop': False, 'bones': bones}


def main():
    d = {
        'texture': TEX,
        'texture_size': [64, 32],
        'hitbox': [0.75, 3.9],
        'shadow': 0.0,
        'parts': parts(),
        'animations': {'idle': idle(), 'reach': reach(), 'retract_grab': retract_grab(), 'retract': retract(),
                       'lower': lower()},
    }
    json.dump(d, sys.stdout, indent=1)


if __name__ == '__main__':
    main()
