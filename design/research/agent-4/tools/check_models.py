#!/usr/bin/env python3
"""Checks every backrooms model: each face's UV rectangle must match the face's size in pixels (1 texel = 1/16 block,
same as vanilla), UVs must stay inside 0..16, texture refs must resolve to existing files, every blockstate must cover
every state of its block, and items must point at real models."""
import json, os, itertools, glob, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from render import Assets, resolve_tex, split_id, state_models

A = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../mod/src/main/resources/assets/backrooms')
assets = Assets()
bad = 0
SIZE = {'down': (0, 2), 'up': (0, 2), 'north': (0, 1), 'south': (0, 1), 'west': (2, 1), 'east': (2, 1)}
for path in sorted(glob.glob(A + '/models/block/*.json')):
    name = 'backrooms:block/' + os.path.basename(path)[:-5]
    m = assets.model(name)
    for i, el in enumerate(m['elements']):
        f, t = el['from'], el['to']
        for face, fd in el['faces'].items():
            a, b = SIZE[face]
            gw, gh = abs(t[a] - f[a]), abs(t[b] - f[b])
            uv = fd.get('uv')
            if uv is None:
                continue
            uw, uh = abs(uv[2] - uv[0]), abs(uv[3] - uv[1])
            if fd.get('rotation', 0) in (90, 270):
                uw, uh = uh, uw
            if abs(uw - gw) > 1e-6 or abs(uh - gh) > 1e-6:
                print(f'SCALE {name} el{i} {face}: geom {gw}x{gh} uv {uw}x{uh}'); bad += 1
            if min(uv) < 0 or max(uv) > 16:
                print(f'UVRANGE {name} el{i} {face}: {uv}'); bad += 1
            tid = resolve_tex(m['textures'], fd['texture'])
            if not os.path.exists(split_id(tid, 'textures') + '.png'):
                print(f'TEX {name} el{i} {face}: {tid}'); bad += 1
    for k, v in m['textures'].items():
        if not v.startswith('#') and not os.path.exists(split_id(v if ':' in v else 'minecraft:' + v, 'textures') + '.png'):
            print(f'TEX {name} {k}: {v}'); bad += 1

PROPS = {
    'pipe': dict([(d, ['none', 'pipe', 'joint', 'wall']) for d in ('north', 'south', 'east', 'west', 'up', 'down')],
                 fitting=['true', 'false'], leaking=['true', 'false']),
    'pipe_valve': {'axis': ['x', 'y', 'z'], 'facing': ['north', 'south', 'east', 'west', 'up', 'down']},
    'pressure_gauge': {'axis': ['x', 'y', 'z'], 'facing': ['north', 'south', 'east', 'west', 'up', 'down']},
    'fluorescent_light': {'axis': ['x', 'z']},
}
for path in sorted(glob.glob(A + '/blockstates/*.json')):
    blk = os.path.basename(path)[:-5]
    props = PROPS.get(blk, {})
    keys = list(props)
    n = 0
    for combo in itertools.product(*[props[k] for k in keys]):
        st = dict(zip(keys, combo))
        ms = state_models(assets, 'backrooms:' + blk, st, (0, 0, 0))
        if not ms:
            print(f'NOSTATE {blk} {st}'); bad += 1
        for v in ms:
            try:
                assets.model(v['model'])
            except FileNotFoundError:
                print(f'NOMODEL {blk} {v}'); bad += 1
        n += 1
    item = json.load(open(f'{A}/items/{blk}.json'))['model']['model']
    try:
        assets.model(item)
    except FileNotFoundError:
        print(f'NOITEMMODEL {blk} {item}'); bad += 1
    print(f'ok {blk}: {n} states')
print('problems:', bad)
