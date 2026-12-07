#!/usr/bin/env python3
"""Writes every blockstate, block model, item definition, lang entry and loot table of the backrooms mod.
All geometry is on the 1/16 grid and every face's UV rectangle has the same size as the face (1 texel = 1 pixel)."""
import json, os

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../mod/src/main/resources')
A = os.path.join(ROOT, 'assets/backrooms')
NS = 'backrooms'


def w(path, obj):
    path = os.path.join(A if not path.startswith('data/') else ROOT, path)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f:
        json.dump(obj, f, indent=2)


def model(name, obj):
    w(f'models/block/{name}.json', obj)
    return f'{NS}:block/{name}'


FACES = ('down', 'up', 'north', 'south', 'west', 'east')


def auto_uv(face, f, t):
    x1, y1, z1 = f
    x2, y2, z2 = t
    return {
        'down': [x1, 16 - z2, x2, 16 - z1],
        'up': [x1, z1, x2, z2],
        'north': [16 - x2, 16 - y2, 16 - x1, 16 - y1],
        'south': [x1, 16 - y2, x2, 16 - y1],
        'west': [z1, 16 - y2, z2, 16 - y1],
        'east': [16 - z2, 16 - y2, 16 - z1, 16 - y1],
    }[face]


def wrap_uv(uv):
    """Keeps a UV rect inside 0..16 by shifting it whole texels (textures here tile, so the look is the same)."""
    u1, v1, u2, v2 = uv
    for i, (a, b) in enumerate(((u1, u2), (v1, v2))):
        lo = min(a, b)
        hi = max(a, b)
        s = 0
        while lo + s < 0:
            s += 16
        while hi + s > 16:
            s -= 16
        if i == 0:
            u1, u2 = a + s, b + s
        else:
            v1, v2 = a + s, b + s
    return [u1, v1, u2, v2]


def box(f, t, tex, faces=FACES, uv=None, uvrot=None, emission=None, rotation=None, shade=True, cull=None):
    """tex: '#name' or {face: '#name'}. uv/uvrot: optional {face: value}. Default UVs are vanilla's auto UVs."""
    el = {'from': list(f), 'to': list(t), 'faces': {}}
    for face in faces:
        fd = {'texture': tex[face] if isinstance(tex, dict) else tex}
        fd['uv'] = wrap_uv((uv or {}).get(face) or auto_uv(face, f, t))
        r = (uvrot or {}).get(face)
        if r:
            fd['rotation'] = r
        if cull and face in cull:
            fd['cullface'] = cull[face]
        el['faces'][face] = fd
    if emission:
        el['light_emission'] = emission
    if rotation:
        el['rotation'] = rotation
    if not shade:
        el['shade'] = False
    return el


AXIS_I = {'x': 0, 'y': 1, 'z': 2}
SIDE_FACES = {'x': ('north', 'south', 'up', 'down'), 'y': ('north', 'south', 'west', 'east'),
              'z': ('west', 'east', 'up', 'down')}


def span(axis, lo, hi, c0=5, c1=11):
    f = [c0, c0, c0]; t = [c1, c1, c1]
    f[AXIS_I[axis]] = lo; t[AXIS_I[axis]] = hi
    return f, t


def tube(axis, lo, hi, tex='#pipe', c0=5, c1=11, emission=None):
    """A square tube along `axis`. The texture's columns c0..c1 (the rounded profile) always run across the tube and
    its rows run along it, whatever the orientation: faces whose v axis is not the tube axis get a 90 degree UV turn."""
    f, t = span(axis, lo, hi, c0, c1)
    uv = {}; rot = {}
    for face in SIDE_FACES[axis]:
        if axis == 'y':
            L = (16 - hi, 16 - lo)
        else:
            L = (lo, hi)
        uv[face] = [c0, L[0], c1, L[1]]
        v_axis = 'z' if face in ('up', 'down') else 'y'
        if v_axis != axis:
            rot[face] = 90
    return box(f, t, tex, SIDE_FACES[axis], uv=uv, uvrot=rot, emission=emission)


DIRS = {'down': ('y', -1), 'up': ('y', 1), 'north': ('z', -1), 'south': ('z', 1), 'west': ('x', -1), 'east': ('x', 1)}
OPP = {'down': 'up', 'up': 'down', 'north': 'south', 'south': 'north', 'west': 'east', 'east': 'west'}


def slab(d, depth0, depth1, c0, c1):
    """Box hugging the face of direction d, depth0..depth1 px in from that face, c0..c1 across."""
    axis, s = DIRS[d]
    lo, hi = (16 - depth1, 16 - depth0) if s > 0 else (depth0, depth1)
    return span(axis, lo, hi, c0, c1)


def flange(d, c0, c1, depth=1, tex='#flange', inset=0):
    f, t = slab(d, inset, inset + depth, c0, c1)
    faces = [x for x in FACES if x != d] if inset == 0 else list(FACES)
    return box(f, t, tex, faces)


def bolts(d, pos, depth0=1, depth1=2, tex='#bolt'):
    axis, s = DIRS[d]
    out = []
    others = [a for a in 'xyz' if a != axis]
    for p in pos:
        for q in pos:
            f = [0, 0, 0]; t = [0, 0, 0]
            lo, hi = (16 - depth1, 16 - depth0) if s > 0 else (depth0, depth1)
            f[AXIS_I[axis]] = lo; t[AXIS_I[axis]] = hi
            f[AXIS_I[others[0]]] = p; t[AXIS_I[others[0]]] = p + 1
            f[AXIS_I[others[1]]] = q; t[AXIS_I[others[1]]] = q + 1
            out.append(box(f, t, tex, [x for x in FACES if x != d], uv={x: [6, 6, 7, 7] for x in FACES}))
    return out


PIPE_TEX = {'pipe': f'{NS}:block/pipe', 'flange': f'{NS}:block/pipe_flange', 'bolt': f'{NS}:block/pipe_bolt',
            'fitting': f'{NS}:block/pipe_fitting', 'particle': f'{NS}:block/pipe'}


def arm(d, wall=False, joint=True):
    axis, s = DIRS[d]
    lo, hi = (11, 16) if s > 0 else (0, 5)
    els = [tube(axis, lo, hi)]
    if not joint and not wall:
        return els
    if wall:
        els.append(flange(d, 2, 14))
        els += bolts(d, (3, 12))
    else:
        els.append(flange(d, 3, 13))
        els += bolts(d, (4, 11))
    return els


def drip(d):
    """Two crossed planes hanging under the joint at the d side (horizontal d), or beside the top joint (d=up)."""
    tex = '#drip'
    uv = [7, 0, 9, 4]
    if d == 'up':
        return [box([7, 11, 12], [9, 15, 12], tex, ['north', 'south'], uv={'north': uv, 'south': uv}, shade=False),
                box([8, 11, 11], [8, 15, 13], tex, ['west', 'east'], uv={'west': uv, 'east': uv}, shade=False)]
    axis, s = DIRS[d]
    c = 16 if s > 0 else 0
    if axis == 'x':
        return [box([c - 1, -1, 8], [c + 1, 3, 8], tex, ['north', 'south'], uv={'north': uv, 'south': uv}, shade=False),
                box([c, -1, 7], [c, 3, 9], tex, ['west', 'east'], uv={'west': uv, 'east': uv}, shade=False)]
    return [box([7, -1, c], [9, 3, c], tex, ['north', 'south'], uv={'north': uv, 'south': uv}, shade=False),
            box([8, -1, c - 1], [8, 3, c + 1], tex, ['west', 'east'], uv={'west': uv, 'east': uv}, shade=False)]


def pipe_models():
    tex = dict(PIPE_TEX)
    for d in DIRS:
        model(f'pipe_{d}', {'textures': tex, 'elements': arm(d, joint=False)})
        model(f'pipe_{d}_joint', {'textures': tex, 'elements': arm(d)})
        model(f'pipe_{d}_wall', {'textures': tex, 'elements': arm(d, wall=True)})
    for a in 'xyz':
        model(f'pipe_core_{a}', {'textures': tex, 'elements': [tube(a, 5, 11)]})
    model('pipe_fitting', {'textures': tex, 'elements': [box([4, 4, 4], [12, 12, 12], '#fitting')]})
    dt = {'drip': f'{NS}:block/pipe_drip', 'particle': f'{NS}:block/pipe'}
    for d in ('east', 'south', 'west', 'north', 'up'):
        model(f'pipe_drip_{d}', {'textures': dt, 'elements': drip(d)})
    model('pipe_item', {'parent': 'minecraft:block/block', 'textures': tex,
                        'elements': arm('down') + [tube('y', 5, 11)] + arm('up')})

    mp = [{'when': {'fitting': 'true'}, 'apply': {'model': f'{NS}:block/pipe_fitting'}},
          {'when': {'fitting': 'false', 'north': 'none', 'south': 'none', 'east': 'none', 'west': 'none',
                    'up': 'none', 'down': 'none'}, 'apply': {'model': f'{NS}:block/pipe_fitting'}},
          {'when': {'fitting': 'false', 'up': 'pipe|joint|wall'}, 'apply': {'model': f'{NS}:block/pipe_core_y'}},
          {'when': {'fitting': 'false', 'north': 'pipe|joint|wall'}, 'apply': {'model': f'{NS}:block/pipe_core_z'}},
          {'when': {'fitting': 'false', 'east': 'pipe|joint|wall'}, 'apply': {'model': f'{NS}:block/pipe_core_x'}}]
    for d in DIRS:
        mp.append({'when': {d: 'pipe'}, 'apply': {'model': f'{NS}:block/pipe_{d}'}})
        mp.append({'when': {d: 'joint'}, 'apply': {'model': f'{NS}:block/pipe_{d}_joint'}})
        mp.append({'when': {d: 'wall'}, 'apply': {'model': f'{NS}:block/pipe_{d}_wall'}})
    # leak sits on the first pipe-to-pipe joint in the order east, south, west, north; else beside the top joint
    order = ['east', 'south', 'west', 'north']
    for i, d in enumerate(order):
        cond = {'leaking': 'true', d: 'joint'}
        for e in order[:i]:
            cond[e] = 'none|wall'
        mp.append({'when': cond, 'apply': {'model': f'{NS}:block/pipe_drip_{d}'}})
    cond = {'leaking': 'true', 'up': 'joint'}
    for e in order:
        cond[e] = 'none|wall'
    mp.append({'when': cond, 'apply': {'model': f'{NS}:block/pipe_drip_up'}})
    w('blockstates/pipe.json', {'multipart': mp})
    w('items/pipe.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:block/pipe_item'}})


def inline_pipe(axis, body):
    """Straight pipe through the block along axis with joint flanges at both ends, plus a body box."""
    els = [tube(axis, 0, 16)]
    for d, (a, s) in DIRS.items():
        if a == axis:
            els.append(flange(d, 3, 13))
            els += bolts(d, (4, 11))
    els.append(body)
    return els


def r45(axis, angle, origin=(8, 8, 8)):
    return {'axis': axis, 'angle': angle, 'origin': list(origin)}


def valve_feature():
    """Gate-valve bonnet, stem and handwheel pointing north (-z). The wheel is an octagonal rim (4 straight bars + 4
    bars turned 45 degrees) with two crossed spokes turned +-45 degrees."""
    els = [box([5, 5, 3], [11, 11, 4], '#body', ['down', 'up', 'north', 'west', 'east']),  # bonnet plate
           box([7, 7, 2], [9, 9, 3], '#stem', ['down', 'up', 'west', 'east'])]                # stem
    z0, z1 = 1, 2
    o = (8, 8, 1.5)
    rim = [([6, 12, z0], [10, 13, z1]), ([6, 3, z0], [10, 4, z1]), ([3, 6, z0], [4, 10, z1]), ([12, 6, z0], [13, 10, z1])]
    for f, t in rim:
        els.append(box(f, t, '#wheel'))
    for f, t in rim[:2]:
        for ang in (45, -45):
            els.append(box(f, t, '#wheel', rotation=r45('z', ang, o)))
    for ang in (45, -45):
        els.append(box([4, 7.5, z0], [12, 8.5, z1], '#wheel', ['north', 'south', 'up', 'down'], rotation=r45('z', ang, o)))
    els.append(box([7, 7, 0], [9, 9, 1], '#stem', ['north', 'west', 'east', 'up', 'down']))  # hub nut
    return els


def gauge_feature():
    """Tee boss, short neck and a round-cornered gauge case facing north (-z): brass rim, cream dial, needle at 45."""
    els = [box([6, 6, 3], [10, 10, 4], '#body', ['down', 'up', 'north', 'west', 'east']),  # boss on the tee
           box([7, 7, 2], [9, 9, 3], '#stem', ['down', 'up', 'west', 'east']),                # neck
           box([5, 3, 0], [11, 13, 2], {'north': '#face', 'south': '#bezel', 'up': '#bezel', 'down': '#bezel',
                                        'west': '#bezel', 'east': '#bezel'}),
           box([3, 5, 0], [5, 11, 2], {'north': '#face', 'south': '#bezel', 'up': '#bezel', 'down': '#bezel',
                                       'west': '#bezel', 'east': '#bezel'}, ['north', 'south', 'up', 'down', 'west']),
           box([11, 5, 0], [13, 11, 2], {'north': '#face', 'south': '#bezel', 'up': '#bezel', 'down': '#bezel',
                                         'west': '#bezel', 'east': '#bezel'}, ['north', 'south', 'up', 'down', 'east']),
           # needle: 1 x 4 px sliver in front of the glass line, turned 45 degrees to point at the red zone
           box([7.5, 8, -0.25], [8.5, 12, -0.25], '#needle', ['north'], uv={'north': [0, 0, 1, 4]},
               rotation=r45('z', -45, (8, 8, -0.25))),
           box([7.5, 7.5, -0.5], [8.5, 8.5, 0], '#needle', ['north', 'west', 'east', 'up', 'down'])]
    return els


def inline_models(name, feature, tex, body):
    model(f'{name}_y', {'parent': 'minecraft:block/block', 'textures': tex,
                        'elements': inline_pipe('y', body) + feature()})
    model(f'{name}_x', {'parent': 'minecraft:block/block', 'textures': tex,
                        'elements': inline_pipe('x', body) + feature()})
    # Base _y: pipe along y, feature north. Base _x: pipe along x, feature north. Blockstate x then y rotations.
    table = {('north', 'y'): ('y', 0, 0), ('east', 'y'): ('y', 0, 90), ('south', 'y'): ('y', 0, 180),
             ('west', 'y'): ('y', 0, 270), ('down', 'z'): ('y', 90, 0), ('down', 'x'): ('y', 90, 90),
             ('up', 'z'): ('y', 270, 0), ('up', 'x'): ('y', 270, 90),
             ('north', 'x'): ('x', 0, 0), ('east', 'z'): ('x', 0, 90), ('south', 'x'): ('x', 0, 180),
             ('west', 'z'): ('x', 0, 270)}
    fallback = {'north': 'x', 'south': 'x', 'east': 'z', 'west': 'z', 'up': 'x', 'down': 'x'}
    variants = {}
    for facing in ('north', 'south', 'east', 'west', 'up', 'down'):
        for axis in 'xyz':
            key = (facing, axis) if (facing, axis) in table else (facing, fallback[facing])
            base, rx, ry = table[key]
            v = {'model': f'{NS}:block/{name}_{base}'}
            if rx:
                v['x'] = rx
            if ry:
                v['y'] = ry
            variants[f'axis={axis},facing={facing}'] = v
    w(f'blockstates/{name}.json', {'variants': variants})
    w(f'items/{name}.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:block/{name}_x'}})


def fluorescent():
    """Recessed troffer filling one ceiling block, tubes along x. From below: 2 px enamel rim flush with the ceiling,
    a prismatic lens 1 px up, two lamps 2 px thick in sockets, a white reflector 5 px up."""
    els = [
        box([0, 5, 0], [16, 16, 16], '#housing', ['up', 'north', 'south', 'west', 'east'],
            cull={'up': 'up', 'north': 'north', 'south': 'south', 'west': 'west', 'east': 'east'}),
        box([2, 5, 2], [14, 5, 14], '#reflector', ['down']),
        box([0, 0, 0], [16, 5, 2], '#housing', ['down', 'north', 'south', 'west', 'east'],
            cull={'north': 'north', 'west': 'west', 'east': 'east'}),
        box([0, 0, 14], [16, 5, 16], '#housing', ['down', 'north', 'south', 'west', 'east'],
            cull={'south': 'south', 'west': 'west', 'east': 'east'}),
        box([0, 0, 2], [2, 5, 14], '#housing', ['down', 'west', 'east'], cull={'west': 'west'}),
        box([14, 0, 2], [16, 5, 14], '#housing', ['down', 'west', 'east'], cull={'east': 'east'}),
        box([2, 2, 3], [3, 5, 13], '#socket', ['down', 'east', 'north', 'south']),
        box([13, 2, 3], [14, 5, 13], '#socket', ['down', 'west', 'north', 'south']),
    ]
    for z0 in (5, 9):
        els.append(box([3, 3, z0], [13, 5, z0 + 2], '#tube', ['down', 'north', 'south'],
                       uv={'down': [3, 1, 13, 3], 'north': [3, 0, 13, 2], 'south': [3, 0, 13, 2]}, emission=15,
                       shade=False))
    els.append(box([2, 1, 2], [14, 1, 14], '#lens', ['down'], uv={'down': [2, 2, 14, 14]}, emission=15, shade=False))
    disp = {'gui': {'rotation': [-30, 225, 0], 'translation': [0, 0, 0], 'scale': [0.625, 0.625, 0.625]}}
    base_tex = {'housing': f'{NS}:block/fluorescent_housing', 'reflector': f'{NS}:block/fluorescent_reflector',
                'socket': f'{NS}:block/fluorescent_socket', 'tube': f'{NS}:block/fluorescent_tube_a',
                'lens': f'{NS}:block/fluorescent_lens_a', 'particle': f'{NS}:block/fluorescent_housing'}
    model('fluorescent_light', {'parent': 'minecraft:block/block', 'display': disp, 'textures': base_tex,
                                'elements': els})
    names = []
    for k in 'abc':
        names.append(model(f'fluorescent_light_{k}', {
            'parent': f'{NS}:block/fluorescent_light',
            'textures': {'housing': f'{NS}:block/fluorescent_housing', 'reflector': f'{NS}:block/fluorescent_reflector',
                         'socket': f'{NS}:block/fluorescent_socket', 'tube': f'{NS}:block/fluorescent_tube_{k}',
                         'lens': f'{NS}:block/fluorescent_lens_{k}',
                         'particle': f'{NS}:block/fluorescent_housing'}}))
    weights = {'a': 2, 'b': 3, 'c': 1}
    variants = {}
    for axis, y in (('x', 0), ('z', 90)):
        lst = []
        for k, n in zip('abc', names):
            v = {'model': n, 'weight': weights[k]}
            if y:
                v['y'] = y
            lst.append(v)
        variants[f'axis={axis}'] = lst
    w('blockstates/fluorescent_light.json', {'variants': variants})
    w('items/fluorescent_light.json', {'model': {'type': 'minecraft:model', 'model': names[0]}})


def simple(name, variants, item_model):
    w(f'blockstates/{name}.json', {'variants': {'': variants}})
    w(f'items/{name}.json', {'model': {'type': 'minecraft:model', 'model': item_model}})


def T(n):
    return f'{NS}:block/{n}'


def simple_blocks():
    # wallpaper: four printings picked at random, plaster on top/bottom
    ws = []
    for n, wt in (('wallpaper', 6), ('wallpaper_alt', 4), ('wallpaper_stained', 1), ('wallpaper_faded', 1)):
        ws.append({'model': model(n, {'parent': 'minecraft:block/cube_column',
                                      'textures': {'side': T(n), 'end': T('wall_top')}}), 'weight': wt})
    simple('wallpaper', ws, T('wallpaper'))
    m = model('wallpaper_baseboard', {'parent': 'minecraft:block/cube_column',
                                      'textures': {'side': T('wallpaper_baseboard'), 'end': T('wall_top')}})
    simple('wallpaper_baseboard', {'model': m}, m)
    # carpet: like wool, rotated at random so the pile never tiles visibly
    cs = []
    for n, wt in (('moist_carpet', 1), ('moist_carpet_plain', 2)):
        mm = model(n, {'parent': 'minecraft:block/cube_all', 'textures': {'all': T(n)}})
        for y in (0, 90, 180, 270):
            v = {'model': mm, 'weight': wt}
            if y:
                v['y'] = y
            cs.append(v)
    simple('moist_carpet', cs, T('moist_carpet'))
    m = model('moist_carpet_puddle', {'parent': 'minecraft:block/cube_bottom_top',
                                      'textures': {'top': T('moist_carpet_puddle'), 'side': T('moist_carpet_plain'),
                                                   'bottom': T('moist_carpet_plain')}})
    simple('moist_carpet_puddle', [{'model': m}, {'model': m, 'y': 90}, {'model': m, 'y': 180}, {'model': m, 'y': 270}], m)
    m = model('wet_carpet', {'parent': 'minecraft:block/cube_bottom_top',
                             'textures': {'top': T('wet_carpet'), 'side': T('wet_carpet_side'),
                                          'bottom': T('wet_carpet_side')}})
    simple('wet_carpet', [{'model': m}, {'model': m, 'y': 90}, {'model': m, 'y': 180}, {'model': m, 'y': 270}], m)
    ts = []
    for n, wt in (('ceiling_tile', 8), ('ceiling_tile_alt', 5), ('ceiling_tile_stained', 1)):
        ts.append({'model': model(n, {'parent': 'minecraft:block/cube_all', 'textures': {'all': T(n)}}), 'weight': wt})
    simple('ceiling_tile', ts, T('ceiling_tile'))
    ks = [{'model': model('level2_concrete', {'parent': 'minecraft:block/cube_all',
                                              'textures': {'all': T('level2_concrete')}}), 'weight': 7},
          {'model': model('level2_concrete_alt', {'parent': 'minecraft:block/cube_all',
                                                  'textures': {'all': T('level2_concrete_alt')}}), 'weight': 6},
          {'model': model('level2_concrete_streaked', {'parent': 'minecraft:block/cube_column',
                                                       'textures': {'side': T('level2_concrete_streaked'),
                                                                    'end': T('level2_concrete')}}), 'weight': 1},
          {'model': model('level2_concrete_tie', {'parent': 'minecraft:block/cube_column',
                                                  'textures': {'side': T('level2_concrete_tie'),
                                                               'end': T('level2_concrete_alt')}}), 'weight': 2}]
    simple('level2_concrete', ks, T('level2_concrete'))


NAMES = {
    'wallpaper': 'Yellow Wallpaper', 'wallpaper_baseboard': 'Yellow Wallpaper Baseboard',
    'moist_carpet': 'Moist Carpet', 'moist_carpet_puddle': 'Moist Carpet Puddle', 'wet_carpet': 'Soaked Carpet',
    'ceiling_tile': 'Ceiling Tile', 'fluorescent_light': 'Fluorescent Light', 'level2_concrete': 'Level 2 Concrete',
    'pipe': 'Pipe', 'pipe_valve': 'Pipe Valve', 'pressure_gauge': 'Pressure Gauge',
}


def main():
    simple_blocks()
    fluorescent()
    pipe_models()
    inline_models('pipe_valve', valve_feature,
                  dict(PIPE_TEX, body=f'{NS}:block/pipe_fitting', stem=f'{NS}:block/valve_stem',
                       wheel=f'{NS}:block/valve_wheel', particle=f'{NS}:block/valve_wheel'),
                  box([4, 4, 4], [12, 12, 12], '#body'))
    inline_models('pressure_gauge', gauge_feature,
                  dict(PIPE_TEX, body=f'{NS}:block/pipe_fitting', stem=f'{NS}:block/valve_stem',
                       face=f'{NS}:block/gauge_face', bezel=f'{NS}:block/gauge_bezel',
                       needle=f'{NS}:block/gauge_needle', particle=f'{NS}:block/gauge_bezel'),
                  box([4, 4, 4], [12, 12, 12], '#body'))
    w('lang/en_us.json', {f'block.{NS}.{k}': v for k, v in NAMES.items()})
    for k in NAMES:
        w(f'data/{NS}/loot_table/blocks/{k}.json', {
            'type': 'minecraft:block', 'random_sequence': f'{NS}:blocks/{k}',
            'pools': [{'rolls': 1, 'bonus_rolls': 0, 'entries': [{'type': 'minecraft:item', 'name': f'{NS}:{k}'}],
                       'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
    print('models written')


main()
