#!/usr/bin/env python3
"""Sop model + animations (backrooms:sop). Prints the entity JSON; pipe into `cube entity set backrooms:sop`.

Rest pose = dormant: a 24x24 rug 2 px thick (abs y 22..24) with the limbs and face folded flat inside it.
The rug is 9 panels (back/mid/front along z, each with a left and right flap) so it can drape. Six legs, each
hip (yaw) -> upper (roll) -> lower (roll), fold flat under the side flaps with the lower leg folded back
alongside the upper one like an insect's. A pale face plate lies flat under the front panel and hangs down
when risen. Animations hold the standing pose as offsets from that flat rest pose.
"""
import json, math, sys

L1, L2 = 7, 16

# left-side legs (x > 0); right side mirrors x. (name, hip x, hip z, rest yaw, standing yaw)
# rest yaw +90 folds the leg forward (+x -> -z), -90 backward.
LEGS = [('front', 10, -2, 90, 40), ('middle', 7, 1, 90, 5), ('back', 3, 2, -90, -38)]


def leg_parts(side):
    s = 1 if side == 'left' else -1
    out = {}
    for name, hx, hz, ryaw, _ in LEGS:
        # right legs: cube along -x, so the same yaw folds them the other way; flip yaw sign
        out[f'{side}_{name}_hip'] = {
            'pivot': [s * hx, 0, hz],
            'rotation': [0, s * ryaw, 0],
            'cubes': [],
            'children': {f'{side}_{name}_upper': {
                'pivot': [0, 0, 0],
                'cubes': [{'uv': [0, 0], 'from': [0 if s > 0 else -L1, 0, 0], 'size': [L1, 1, 1]}],
                'children': {f'{side}_{name}_lower': {
                    'pivot': [s * L1, 0, 0],
                    'rotation': [0, 180, 0],
                    'cubes': [{'uv': [0, 0], 'from': [0 if s > 0 else -L2, 0, 1], 'size': [L2, 1, 1]}],
                }},
            }},
        }
    return out


# rug panels in the rest pose: name -> (x0, x1, z0, z1), world px (x = creature's left, -z = front).
# Different panel sizes step the outline irregularly; every edge keeps its wall (no cutout bites, which
# would open the slab and show the folded limbs inside).
RUG = {
    'mid': (-6, 6, -4, 4), 'mid_left': (6, 12, -4, 4), 'mid_right': (-12, -6, -4, 4),
    'front': (-6, 6, -12, -4), 'front_left': (6, 12, -10, -4), 'front_right': (-12, -6, -11, -4),
    'back': (-6, 6, 4, 11), 'back_left': (6, 11, 4, 11), 'back_right': (-12, -6, 4, 10),
}


def panel(name, oz):
    """a centre panel and its two flaps; oz = the panel frame's z origin (its hinge)"""
    def cube(n, ox):
        x0, x1, z0, z1 = RUG[n]
        return [{'uv': [0, 0], 'from': [x0 - ox, 0, z0 - oz], 'size': [x1 - x0, 2, z1 - z0]}]
    return {
        'cubes': cube(name, 0),
        'children': {
            f'{name}_left': {'pivot': [6, 0, 0], 'cubes': cube(f'{name}_left', 6)},
            f'{name}_right': {'pivot': [-6, 0, 0], 'cubes': cube(f'{name}_right', -6)},
        },
    }


def model():
    mid = panel('mid', 0)
    mid['pivot'] = [0, -1, 0]
    front = panel('front', -4)
    front['pivot'] = [0, 0, -4]
    front['children']['face'] = {'pivot': [0, 1, -7], 'cubes': [{'uv': [0, 0], 'from': [-3, 0, 0], 'size': [6, 1, 5]}]}
    back = panel('back', 4)
    back['pivot'] = [0, 0, 4]
    mid['children']['front'] = front
    mid['children']['back'] = back
    body = {'pivot': [0, 23, 0], 'cubes': [], 'children': {'mid': mid}}
    body['children'].update(leg_parts('left'))
    body['children'].update(leg_parts('right'))
    return {
        'texture': 'backrooms:entity/sop/sop',
        'texture_size': [64, 64],
        'hitbox': [1.5, 0.25],
        'shadow': 0.0,
        'parts': {'body': body},
        'animations': animations(),
    }


def lower_roll_on_floor(body_up, upper_roll):
    """lower-leg roll (left side, degrees) that puts the foot's lowest corner on the floor (model y 24),
    for a hip lifted body_up px with the upper leg rolled upper_roll; hip yaw doesn't change heights"""
    def foot_y(roll):
        u, l = math.radians(upper_roll), math.radians(upper_roll + roll)
        kx, ky = L1 * math.cos(u), L1 * math.sin(u)
        ys = [23 - body_up + ky + px * math.sin(l) + py * math.cos(l) for px in (0, L2) for py in (0, 1)]
        return max(ys)
    lo, hi = 0.0, 140.0
    for _ in range(40):
        mid = (lo + hi) / 2
        if foot_y(mid) < 24:
            lo = mid
        else:
            hi = mid
    return lo


# ---- animations -------------------------------------------------------------------------------------------
# Standing pose as offsets from rest (rotation degrees, position px +y up).
BODY_UP = 8        # standing: about 1 block to the top of the hump
UPPER_LIFT = 50    # knees high, feet in: under 3 blocks wide
MID_UP = 5
STAND = {
    'body': {'position': [0, BODY_UP, 0]},
    'mid': {'position': [0, MID_UP, 0], 'rotation': [6, 0, 0]},
    'front': {'rotation': [38, 0, 0]},
    'back': {'rotation': [-62, 0, 0]},
    'face': {'rotation': [-135, 0, 0]},
}
# flaps hang unevenly, like a wet rug thrown over something, not a box
FLAPS = {'mid': (62, 74), 'front': (50, 58), 'back': (70, 64)}
for p, (l, r) in FLAPS.items():
    STAND[f'{p}_left'] = {'rotation': [0, 0, l]}
    STAND[f'{p}_right'] = {'rotation': [0, 0, -r]}
for side, s in (('left', 1), ('right', -1)):
    for name, hx, hz, ryaw, syaw in LEGS:
        STAND[f'{side}_{name}_hip'] = {'rotation': [0, s * (syaw - ryaw), 0]}
        STAND[f'{side}_{name}_upper'] = {'rotation': [0, 0, -s * UPPER_LIFT]}
        STAND[f'{side}_{name}_lower'] = {'rotation': [0, -180, s * round(lower_roll_on_floor(BODY_UP, -UPPER_LIFT), 1)]}


def kf(t, v, interp='catmullrom'):
    return [round(t, 4), [round(x, 3) for x in v], interp]


def add(vec, d):
    return [a + b for a, b in zip(vec, d)]


def stand(part, ch):
    return STAND.get(part, {}).get(ch, [0, 0, 0])


def animations():
    A = {}
    # dormant: the middle swells ~1 px and settles, edges stay down
    dorm = {}
    T = 4.0
    dorm['mid'] = {'position': [kf(0, [0, 0, 0]), kf(1.6, [0, 1.0, 0]), kf(2.4, [0, 1.0, 0]), kf(T, [0, 0, 0])]}
    for p, sgn in (('front', 1), ('back', -1)):
        dorm[p] = {'rotation': [kf(0, [0, 0, 0]), kf(1.6, [sgn * 4, 0, 0]), kf(2.4, [sgn * 4, 0, 0]), kf(T, [0, 0, 0])]}
    for p in ('mid', 'front', 'back'):
        for side, s in (('left', 1), ('right', -1)):
            dorm[f'{p}_{side}'] = {'rotation': [kf(0, [0, 0, 0]), kf(1.6, [0, 0, s * 4]), kf(2.4, [0, 0, s * 4]), kf(T, [0, 0, 0])]}
    A['dormant'] = {'length': T, 'loop': True, 'bones': dorm}

    # rise: 0-0.35 the middle swells; 0.3-0.7 the legs slide out flat from under the edges (yaw only, still in
    # the floor plane); 0.7-1.2 they bend and push the body up (linear, so the feet stay on the floor) while the
    # rug drapes; 1.2-1.5 the rug and the face settle with a little overshoot.
    rise = {}
    for part, chans in STAND.items():
        rise[part] = {}
        for ch, v in chans.items():
            keys = [kf(0, [0, 0, 0])]
            if part == 'mid' and ch == 'position':
                keys += [kf(0.35, [0, 1.5, 0]), kf(0.7, [0, 1.5, 0]), kf(1.2, v)]
            elif part.endswith('_hip'):
                keys += [kf(0.3, [0, 0, 0], 'linear'), kf(0.7, v, 'linear')]
            elif part.endswith('_lower'):
                s = 1 if part.startswith('left') else -1
                keys = [kf(0, [0, 0, 0], 'linear'), kf(0.3, [0, 0, 0], 'linear'), kf(0.7, [v[0], v[1], 0], 'linear')]
                for t in (0.8, 0.9, 1.0, 1.1):     # feet planted while the body lifts
                    f = (t - 0.7) / 0.5
                    roll = lower_roll_on_floor(BODY_UP * f, -UPPER_LIFT * f)
                    keys.append(kf(t, [v[0], v[1], s * roll], 'linear'))
                keys.append(kf(1.2, v, 'linear'))
            elif part.endswith('_upper'):
                keys = [kf(0, [0, 0, 0], 'linear'), kf(0.7, [0, 0, 0], 'linear'), kf(1.2, v, 'linear')]
            elif part == 'body':
                keys = [kf(0, [0, 0, 0], 'linear'), kf(0.7, [0, 0, 0], 'linear'), kf(1.2, v, 'linear')]
            elif part == 'face':
                keys += [kf(1.0, [0, 0, 0]), kf(1.35, [x * 1.1 for x in v]), kf(1.5, v)]
            else:   # rug panels and flaps drape as the body lifts
                keys += [kf(0.7, [x * 0.1 for x in v]), kf(1.25, [x * 1.1 for x in v]), kf(1.5, v)]
            rise[part][ch] = keys
    A['rise'] = {'length': 1.5, 'loop': False, 'bones': rise}

    # crawl: alternating tripods (L front, R middle, L back) vs the other three, 0.5 s cycle
    C = 0.5
    crawl = {}
    for part, chans in STAND.items():
        crawl[part] = {ch: [kf(0, v, 'linear')] for ch, v in chans.items()}
    # the rug leans forward a little
    CRAWL_UP, CRAWL_LIFT = BODY_UP, UPPER_LIFT
    crawl['mid']['rotation'] = [kf(0, add(stand('mid', 'rotation'), [4, 0, 0]), 'linear')]
    tripod_a = {('left', 'front'), ('right', 'middle'), ('left', 'back')}
    for side, s in (('left', 1), ('right', -1)):
        for name, *_ in LEGS:
            phase = 0 if (side, name) in tripod_a else C / 2
            hip = f'{side}_{name}_hip'
            up = f'{side}_{name}_upper'
            base_h = stand(hip, 'rotation')
            base_u = [0, 0, -s * CRAWL_LIFT]
            sw = 22   # swing degrees
            keys_h, keys_u = [], []
            for i in range(9):
                t = i * C / 8
                ph = ((t - phase) / C) % 1.0
                # stance (ph 0..0.5): foot sweeps back; swing (0.5..1): forward and lifted
                if ph < 0.5:
                    yaw = sw * (1 - 4 * ph)       # +sw -> -sw
                    lift = 0
                else:
                    yaw = sw * (-1 + 4 * (ph - 0.5))
                    lift = 18 * (1 - abs((ph - 0.75) * 4))
                # forward = toward -z; for the left leg, +yaw turns +x toward -z
                keys_h.append(kf(t, add(base_h, [0, s * yaw, 0]), 'linear'))
                keys_u.append(kf(t, add(base_u, [0, 0, -s * lift]), 'linear'))
            crawl[hip] = {'rotation': keys_h}
            crawl[up] = {'rotation': keys_u}
    bob = []
    for i in range(5):
        t = i * C / 4
        bob.append(kf(t, [0, CRAWL_UP + (0.5 if i % 2 else 0), 0], 'linear'))
    crawl['body'] = {'position': bob, 'rotation': [kf(0, [0, 0, 1]), kf(C / 2, [0, 0, -1]), kf(C, [0, 0, 1])]}
    for p in ('mid', 'front', 'back'):
        for side, s in (('left', 1), ('right', -1)):
            b = stand(f'{p}_{side}', 'rotation')
            crawl[f'{p}_{side}'] = {'rotation': [kf(0, add(b, [0, 0, s * 4])), kf(C / 2, add(b, [0, 0, -s * 4])), kf(C, add(b, [0, 0, s * 4]))]}
    A['crawl'] = {'length': C, 'loop': True, 'bones': crawl}

    # flatten: the rise run backwards at 2.5x speed (0.6 s): the rug lifts off, the legs bend down and splay flat
    # with the feet on the floor, then slide back in under the edges
    k = 0.6 / 1.5
    fl = {}
    for part, chans in rise.items():
        fl[part] = {ch: [[round((1.5 - key[0]) * k, 4), key[1], key[2]] for key in reversed(keys)]
                    for ch, keys in chans.items()}
    A['flatten'] = {'length': 0.6, 'loop': False, 'bones': fl}
    return A


if __name__ == '__main__':
    json.dump(model(), sys.stdout, indent=1)
