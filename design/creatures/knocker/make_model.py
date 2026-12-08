#!/usr/bin/env python3
"""Knocker model + animations -> JSON on stdout (pipe into `cube entity set backrooms:knocker`).

Model space: pixels, y down, ground y 24 (the tunnel floor under the joint), front -z. The cracked joint is 2.5
blocks up, at y -16, z 0; the pipe runs along z there, 6 px across. Inside the pipe the eel lies straight along
it; out of the joint its front bends down out of the crack. root's z position slides it along the pipe.
"""
import json

TEX = 'backrooms:entity/knocker/knocker'
JOINT_Y = -16
SEG = 7          # body segment length (px), 4 x 4 across: fits the 6 px pipe
BODY = 3         # segments that stay in the pipe behind the joint when it is out
OUT = BODY * SEG  # root z when out: seg4's pivot sits on the joint
HIDDEN = 50      # body z when it is all in the pipe behind the joint


def seg(n, children=None, length=SEG, fin=True):
    cubes = [{'uv': [0, 0], 'from': [-2, -2, -length], 'size': [4, 4, length]}]
    if fin:
        cubes.append({'uv': [0, 0], 'from': [0, -3, -length + 1], 'size': [0, 1, length - 1]})
    p = {'pivot': [0, 0, -SEG] if n > 1 else [0, 0, 0], 'cubes': cubes}
    if children:
        p['children'] = children
    return p


head = {
    'pivot': [0, 0, -SEG],
    'cubes': [{'uv': [0, 0], 'from': [-2.5, -2.5, -6], 'size': [5, 3, 6]}],
    'children': {
        'jaw': {'pivot': [0, 0.5, -1], 'cubes': [{'uv': [0, 0], 'from': [-2.5, 0, -5], 'size': [5, 2, 5]}]},
    },
}
neck = seg(6, {'head': head})
model = {
    'texture': TEX,
    'texture_size': [64, 32],
    'glow': 'backrooms:entity/knocker/knocker_eyes',
    'hitbox': [0.9, 2.4],
    'shadow': 0,
    'parts': {
        'body': {'pivot': [0, JOINT_Y, 0], 'children': {
            'seg1': seg(1, {'seg2': seg(2, {'seg3': seg(3, {'seg4': seg(4, {'seg5': seg(5, {'seg6': neck})})})})}),
        }},
    },
}

# x rotation: positive bends a part's front end down (checked in renders)
D = 1


def k(t, v, smooth=True):
    return [t, v, 'catmullrom'] if smooth else [t, v]


def rot(x):
    return [D * x, 0, 0]


hid = [0, 0, HIDDEN]
out = [0, 0, OUT]
ONE = [1, 1, 1]
FAT = [1.3, 1.3, 1.08]
HEAD = [1.15, 1.15, 1.1]
# poses: (seg4, seg5, seg6, head, jaw) x rotations
POISE = (72, -22, -26, -26, 30)
REAR = (96, -36, -38, -40, 48)
STRIKE = (30, -6, -2, -4, 0)
END = (36, -10, -8, -8, 4)
T = [0, 0.3, 0.45, 0.6, 0.75, 0.9, 1.0, 1.1, 1.3]
POSES = [(0, 0, 0, 0, 0), (0, 0, 0, 0, 0), POISE, (78, -18, -22, -20, 22), (74, -28, -30, -32, 38), REAR, STRIKE,
         (28, -4, 0, -2, 0), END]


def chan(i):
    return [k(t, rot(p[i])) for t, p in zip(T, POSES)]


jaw = [k(0, rot(0), False), k(0.35, rot(0)), k(0.5, rot(30)), k(0.65, rot(22)), k(0.8, rot(38)), k(0.97, rot(48)),
       k(1.05, rot(0), False), k(1.3, rot(4))]
grow = lambda big: [k(0, ONE), k(0.3, ONE), k(0.5, big), k(1.3, big)]
lunge = {
    'length': 1.3, 'loop': False, 'bones': {
        'body': {'position': [k(0, hid, False), k(0.3, [0, 0, OUT + 2]), k(0.4, out), k(1.3, out)]},
        'seg4': {'rotation': chan(0), 'scale': grow(FAT)},
        'seg5': {'rotation': chan(1)},
        'seg6': {'rotation': chan(2)},
        'head': {'rotation': chan(3), 'scale': grow(HEAD)},
        'jaw': {'rotation': jaw},
    },
}
shrink = lambda big: [k(0, big), k(0.2, ONE), k(0.6, ONE)]
back = lambda i: [k(0, rot(END[i])), k(0.25, rot(0)), k(0.6, rot(0))]
retract = {
    'length': 0.6, 'loop': False, 'bones': {
        'body': {'position': [k(0, out), k(0.25, out), k(0.6, hid)]},
        'seg4': {'rotation': back(0), 'scale': shrink(FAT)},
        'seg5': {'rotation': back(1)},
        'seg6': {'rotation': back(2)},
        'head': {'rotation': back(3), 'scale': shrink(HEAD)},
        'jaw': {'rotation': [k(0, rot(END[4])), k(0.15, rot(0)), k(0.6, rot(0))]},
    },
}
model['animations'] = {'lunge': lunge, 'retract': retract}
json.dump(model, __import__('sys').stdout, indent=1)
