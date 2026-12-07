#!/usr/bin/env python3
"""Check that every allowed animation sequence meets without a jump: the end pose of A == start pose of B.
Reads src/main/resources/assets/backrooms/cube/entity/dangler.json. Channels an animation lacks are 0."""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
d = json.load(open(os.path.join(HERE, '../../../src/main/resources/assets/backrooms/cube/entity/dangler.json')))
A = d['animations']
SEQ = [('lower', 'idle'), ('idle', 'idle'), ('idle', 'reach'), ('idle', 'retract'), ('lower', 'reach'),
       ('lower', 'retract'), ('reach', 'retract_grab'), ('retract_grab', 'lower'), ('retract', 'lower')]


def pose(name, end):
    out = {}
    for bone, ch in A[name]['bones'].items():
        for kind, keys in ch.items():
            out[(bone, kind)] = keys[-1][1] if end else keys[0][1]
    return out


bad = 0
for a, b in SEQ:
    pa, pb = pose(a, True), pose(b, False)
    worst = 0.0
    for key in set(pa) | set(pb):
        va, vb = pa.get(key, [0, 0, 0]), pb.get(key, [0, 0, 0])
        worst = max(worst, max(abs(x - y) for x, y in zip(va, vb)))
    ok = worst < 0.01
    bad += not ok
    print(f'{a:>13} -> {b:<13} max jump {worst:.2f}  {"ok" if ok else "JUMP"}')
sys.exit(1 if bad else 0)
