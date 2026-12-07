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
# the folded legs and the face plate sit half a pixel up inside the 2 px rug (abs y 22.5..23.5), so none of their
# faces share a plane with the rug's top (22) or underside (24): no flicker
HIP_Y = -0.5
# folded lower leg's side offset from its upper leg (its lane); the middle leg's lane straddles the rug's internal
# wall at x = 6 instead of ending on it
LOWER_LANE = {'front': 1, 'middle': 0.5, 'back': 1}

# left-side legs (x > 0); right side mirrors x. (name, hip x, hip z, rest yaw, standing yaw)
# rest yaw +90 folds the leg forward (+x -> -z), -90 backward.
LEGS = [('front', 10, -2, 90, 40), ('middle', 7, 1, 90, 5), ('back', 3, 2, -90, -38)]


def leg_parts(side):
    s = 1 if side == 'left' else -1
    out = {}
    for name, hx, hz, ryaw, _ in LEGS:
        # right legs: cube along -x, so the same yaw folds them the other way; flip yaw sign
        out[f'{side}_{name}_hip'] = {
            'pivot': [s * hx, HIP_Y, hz],
            'rotation': [0, s * ryaw, 0],
            'cubes': [],
            'children': {f'{side}_{name}_upper': {
                'pivot': [0, 0, 0],
                'cubes': [{'uv': [0, 0], 'from': [0 if s > 0 else -L1, 0, 0], 'size': [L1, 1, 1]}],
                'children': {f'{side}_{name}_lower': {
                    'pivot': [s * L1, 0, 0],
                    'rotation': [0, 180, 0],
                    'cubes': [{'uv': [0, 0], 'from': [0 if s > 0 else -L2, 0, LOWER_LANE[name]], 'size': [L2, 1, 1]}],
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
    front['children']['face'] = {'pivot': [0, 1 + HIP_Y, -7], 'cubes': [{'uv': [0, 0], 'from': [-3, 0, 0], 'size': [6, 1, 5]}]}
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


def _rz(t):
    c, n = math.cos(math.radians(t)), math.sin(math.radians(t))
    return [[c, -n, 0], [n, c, 0], [0, 0, 1]]


def _mul(A, B):
    return [[sum(A[i][k] * B[k][j] for k in range(3)) for j in range(3)] for i in range(3)]


def _app(A, v):
    return [sum(A[i][k] * v[k] for k in range(3)) for i in range(3)]


RY180 = [[-1, 0, 0], [0, 1, 0], [0, 0, -1]]


def leg_low(u, phi):
    """lowest point (model y, down +) of a left leg relative to its hip pivot, with the knee lifted u degrees
    and the lower leg pointing phi degrees below the outward horizontal (180 = folded back inward, the rest
    pose; 90 = straight down). Hip yaw doesn't change heights."""
    Ru = _rz(-u)
    knee = _app(Ru, [L1, 0, 0])
    Rl = _mul(_mul(Ru, _rz(lower_alpha(phi, u))), RY180)
    ys = [_app(Ru, [x, y, z])[1] for x in (0, L1) for y in (0, 1) for z in (0, 1)]
    ys += [knee[1] + _app(Rl, [x, y, z])[1] for x in (0, L2) for y in (0, 1) for z in (1, 2)]
    return max(ys)


def lower_alpha(phi, u):
    """left lower-leg roll (its rest yaw of 180 kept) for a world direction phi below the outward horizontal,
    with the upper leg (its parent) lifted u degrees"""
    return phi + u - 180


def body_for(u, phi):
    """body lift (px) that puts the feet on the floor; 0 when the feet are in the air"""
    return max(0.0, leg_low(u, phi) + HIP_Y - 1)


def phi_for(body_up, u):
    """outward lower-leg angle that puts the feet on the floor for a given body lift"""
    lo, hi = 1.0, 90.0          # body_for grows with phi on this branch
    for _ in range(50):
        mid = (lo + hi) / 2
        if body_for(u, mid) < body_up:
            lo = mid
        else:
            hi = mid
    return lo


# ---- animations -------------------------------------------------------------------------------------------
# Standing pose as offsets from rest (rotation degrees, position px +y up).
BODY_UP = 8        # standing: about 1 block to the top of the hump
UPPER_LIFT = 50    # knees high, feet in: under 3 blocks wide
MID_UP = 5
PHI_STAND = phi_for(BODY_UP, UPPER_LIFT)
STAND = {
    'body': {'position': [0, BODY_UP, 0]},
    'mid': {'position': [0, MID_UP, 0], 'rotation': [10, 0, 0]},
    'front': {'rotation': [38, 0, 0]},
    'back': {'rotation': [-62, 0, 0]},
    'face': {'rotation': [-135, 0, 0]},
}
# flaps hang unevenly, like a wet rug thrown over something, not a box
FLAPS = {'mid': (62, 74), 'front': (50, 58), 'back': (70, 64)}
for p, (l, r) in FLAPS.items():
    STAND[f'{p}_left'] = {'rotation': [0, 0, l]}
    STAND[f'{p}_right'] = {'rotation': [0, 0, -r]}
# the standing pose is crawl's first frame (mid-stride: one tripod swung forward, the other back), so rise ends
# and flatten starts exactly where crawl begins and ends
SWING = 22
TRIPOD_A = {('left', 'front'), ('right', 'middle'), ('left', 'back')}
def tri(side, name):
    return 1 if (side, name) in TRIPOD_A else -1
for side, s in (('left', 1), ('right', -1)):
    for name, hx, hz, ryaw, syaw in LEGS:
        STAND[f'{side}_{name}_hip'] = {'rotation': [0, s * (syaw - ryaw + tri(side, name) * SWING), 0]}
        STAND[f'{side}_{name}_upper'] = {'rotation': [0, 0, -s * UPPER_LIFT]}
        STAND[f'{side}_{name}_lower'] = {'rotation': [0, 0, s * round(lower_alpha(PHI_STAND, UPPER_LIFT), 2)]}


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

    # rise: 0-0.35 s the middle swells. 0.3-0.75 s the folded lower legs swing down under the body and push it up
    # on near-vertical legs (narrow, inside the rug's footprint) while the hips turn to their standing yaw.
    # 0.75-1.2 s the knees lift and the feet step out to the standing angle as the body settles to its height.
    # The body height is solved at every key so the feet stay on the floor. 1.2-1.5 s the rug and face settle.
    rise = {}
    U1, PHI1 = 12, 84            # the stilt pose at 0.75 s
    def leg_path(t):
        if t <= 0.3:
            return 0.0, 180.0
        if t <= 0.75:
            f = (t - 0.3) / 0.45
            return U1 * f, 180 + (PHI1 - 180) * f
        if t <= 1.2:
            f = (t - 0.75) / 0.45
            return U1 + (UPPER_LIFT - U1) * f, None
        return UPPER_LIFT, None
    times = [round(0.3 + 0.05 * i, 2) for i in range(19)]       # 0.3 .. 1.2
    legkeys = []
    for t in times:
        u, phi = leg_path(t)
        if phi is None:           # second half: the body eases from the stilt height down to standing
            f = (t - 0.75) / 0.45
            b0 = body_for(U1, PHI1)
            body = b0 + (BODY_UP - b0) * (f * f * (3 - 2 * f))
            phi = phi_for(body, u)
        else:
            body = body_for(u, phi)
        legkeys.append((t, u, phi, body))
    rise['body'] = {'position': [kf(0, [0, 0, 0], 'linear')] + [kf(t, [0, b, 0], 'linear') for t, u, p, b in legkeys]}
    for side, s in (('left', 1), ('right', -1)):
        for name, *_ in LEGS:
            hip = f'{side}_{name}_hip'
            rise[hip] = {'rotation': [kf(0, [0, 0, 0], 'linear'), kf(0.3, [0, 0, 0], 'linear'),
                                      kf(0.75, stand(hip, 'rotation'), 'linear')]}
            rise[f'{side}_{name}_upper'] = {'rotation': [kf(0, [0, 0, 0], 'linear')] +
                                            [kf(t, [0, 0, -s * u], 'linear') for t, u, p, b in legkeys]}
            rise[f'{side}_{name}_lower'] = {'rotation': [kf(0, [0, 0, 0], 'linear')] +
                                            [kf(t, [0, 0, s * lower_alpha(p, u)], 'linear') for t, u, p, b in legkeys]}
    for part, chans in STAND.items():
        if part in rise:
            continue
        rise[part] = {}
        for ch, v in chans.items():
            keys = [kf(0, [0, 0, 0])]
            if part == 'mid' and ch == 'position':
                keys += [kf(0.35, [0, 1.5, 0]), kf(0.7, [0, 2.5, 0]), kf(1.2, v)]
            elif part == 'face':
                keys += [kf(1.0, [0, 0, 0]), kf(1.35, [x * 1.1 for x in v]), kf(1.5, v)]
            else:   # rug panels and flaps drape as the body lifts
                keys += [kf(0.5, [x * 0.1 for x in v]), kf(1.1, [x * 1.1 for x in v]), kf(1.5, v)]
            rise[part][ch] = keys
    A['rise'] = {'length': 1.5, 'loop': False, 'bones': rise}

    # crawl: alternating tripods (L front, R middle, L back) vs the other three, 0.5 s cycle
    C = 0.5
    crawl = {}
    for part, chans in STAND.items():
        crawl[part] = {ch: [kf(0, v, 'linear')] for ch, v in chans.items()}
    CRAWL_UP, CRAWL_LIFT = BODY_UP, UPPER_LIFT
    for side, s in (('left', 1), ('right', -1)):
        for name, *_ in LEGS:
            phase = 0 if tri(side, name) > 0 else C / 2
            hip = f'{side}_{name}_hip'
            up = f'{side}_{name}_upper'
            base_h = add(stand(hip, 'rotation'), [0, -s * tri(side, name) * SWING, 0])   # neutral yaw
            base_u = [0, 0, -s * CRAWL_LIFT]
            sw = SWING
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
    crawl['body'] = {'position': bob, 'rotation': [kf(0, [0, 0, 0]), kf(C / 4, [0, 0, 1]), kf(3 * C / 4, [0, 0, -1]),
                                                   kf(C, [0, 0, 0])]}
    for p in ('mid', 'front', 'back'):
        for side, s in (('left', 1), ('right', -1)):
            b = stand(f'{p}_{side}', 'rotation')
            crawl[f'{p}_{side}'] = {'rotation': [kf(0, b), kf(C / 4, add(b, [0, 0, s * 4])), kf(3 * C / 4, add(b, [0, 0, -s * 4])),
                                                 kf(C, b)]}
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
