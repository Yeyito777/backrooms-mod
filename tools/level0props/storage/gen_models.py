"""Models, blockstates and item definitions for Level 0's storage props. Pairs with gen_textures.py.

Models are drawn facing north (front at low z); blockstates rotate them with y = 0/90/180/270 for
north/east/south/west, like vanilla's furnace. Run:

    python3 tools/level0props/storage/gen_models.py
"""
import json
import math
import os

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, '../../../src/main/resources/assets/backrooms')
NS = 'backrooms'
FACINGS = (('north', 0), ('east', 90), ('south', 180), ('west', 270))


def T(name):
    return f'{NS}:block/{name}'


def auto_uv(face, f, t):
    """Minecraft's default uv for a face of an element from f to t (model units)."""
    x1, y1, z1 = f
    x2, y2, z2 = t
    return {
        'north': [16 - x2, 16 - y2, 16 - x1, 16 - y1],
        'south': [x1, 16 - y2, x2, 16 - y1],
        'west': [z1, 16 - y2, z2, 16 - y1],
        'east': [16 - z2, 16 - y2, 16 - z1, 16 - y1],
        'up': [x1, z1, x2, z2],
        'down': [x1, 16 - z2, x2, 16 - z1],
    }[face]


def el(f, t, faces, rotation=None, light=None):
    """faces: {face: tex} or {face: (tex, uv)} or {face: (tex, uv, extra-dict)}; uv None = auto."""
    out = {}
    for face, spec in faces.items():
        if isinstance(spec, str):
            spec = (spec, None)
        tex, uv = spec[0], spec[1]
        d = {'uv': [round(v, 4) for v in (uv or auto_uv(face, f, t))], 'texture': '#' + tex}
        if len(spec) > 2:
            d.update(spec[2])
        out[face] = d
    e = {'from': list(f), 'to': list(t), 'faces': out}
    if rotation:
        e['rotation'] = rotation
    return e


def write(rel, obj):
    p = os.path.join(RES, rel)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w') as fh:
        json.dump(obj, fh, indent=2)
        fh.write('\n')


def model(name, textures, elements=None, parent='minecraft:block/block', ao=None):
    m = {'parent': parent, 'textures': textures}
    if ao is not None:
        m['ambientocclusion'] = ao
    if elements is not None:
        m['elements'] = elements
    write(f'models/block/{name}.json', m)


def item(name, model_name):
    write(f'items/{name}.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:block/{model_name}'}})


def spun(models):
    """Weighted random variants, each also in all four y rotations: [(model, weight), ...]."""
    out = []
    for m, w in models:
        for y in (0, 90, 180, 270):
            v = {'model': f'{NS}:block/{m}', 'weight': w}
            if y:
                v['y'] = y
            out.append(v)
    return out


def faced(models, y):
    out = []
    for m, w in models:
        v = {'model': f'{NS}:block/{m}'}
        if w != 1 or len(models) > 1:
            v['weight'] = w
        if y:
            v['y'] = y
        out.append(v)
    return out


# ---------------------------------------------------------------- wooden crate
def wooden_crate():
    sides = {
        'wooden_crate': ('wooden_crate_side', 'wooden_crate_side', 'wooden_crate_side', 'wooden_crate_side', 'wooden_crate_top'),
        'wooden_crate_braced': ('wooden_crate_side_brace', 'wooden_crate_side', 'wooden_crate_side_brace', 'wooden_crate_side', 'wooden_crate_top'),
        'wooden_crate_stencil': ('wooden_crate_side_stencil', 'wooden_crate_side', 'wooden_crate_side', 'wooden_crate_side', 'wooden_crate_top_knot'),
        'wooden_crate_patched': ('wooden_crate_side', 'wooden_crate_side_patched', 'wooden_crate_side', 'wooden_crate_side', 'wooden_crate_top'),
    }
    for name, (n, e, s, w, top) in sides.items():
        model(name, {'particle': T('wooden_crate_side'), 'north': T(n), 'east': T(e), 'south': T(s),
                     'west': T(w), 'up': T(top), 'down': T('wooden_crate_top')}, parent='minecraft:block/cube')
    write('blockstates/wooden_crate.json', {'variants': {'': spun(
        [('wooden_crate', 6), ('wooden_crate_braced', 3), ('wooden_crate_stencil', 2), ('wooden_crate_patched', 2)])}})
    item('wooden_crate', 'wooden_crate')


# ---------------------------------------------------------------- cardboard box
def cardboard_box():
    f, t = (1, 0, 1), (15, 16, 15)

    def box(name, n, e, s, w, top, bottom='cardboard_box_bottom'):
        tex = {'particle': T('cardboard_box_side'), 'n': T(n), 'e': T(e), 's': T(s), 'w': T(w),
               'up': T(top), 'down': T(bottom)}
        model(name, tex, [el(f, t, {'north': 'n', 'east': 'e', 'south': 's', 'west': 'w', 'up': 'up',
                                    'down': ('down', None, {'cullface': 'down'})})])

    # the seam tape runs along x: it laps onto the east and west faces
    box('cardboard_box', 'cardboard_box_side', 'cardboard_box_side_taped', 'cardboard_box_side', 'cardboard_box_side_taped', 'cardboard_box_top')
    box('cardboard_box_arrows', 'cardboard_box_side_arrows', 'cardboard_box_side_taped', 'cardboard_box_side', 'cardboard_box_side_taped', 'cardboard_box_top')
    box('cardboard_box_handles', 'cardboard_box_side_handle', 'cardboard_box_side_taped', 'cardboard_box_side_handle', 'cardboard_box_side_taped', 'cardboard_box_top')
    box('cardboard_box_h', 'cardboard_box_side_hband', 'cardboard_box_side_taped', 'cardboard_box_side_hband', 'cardboard_box_side_taped', 'cardboard_box_top_h')
    box('cardboard_box_damp', 'cardboard_box_side_damp', 'cardboard_box_side_taped_damp', 'cardboard_box_side_damp', 'cardboard_box_side_taped_damp', 'cardboard_box_top')
    box('cardboard_box_marked', 'cardboard_box_side', 'cardboard_box_side_taped', 'cardboard_box_side_arrows', 'cardboard_box_side_taped', 'cardboard_box_top_marked')
    write('blockstates/cardboard_box.json', {'variants': {'': spun(
        [('cardboard_box', 5), ('cardboard_box_arrows', 3), ('cardboard_box_handles', 2), ('cardboard_box_h', 1),
         ('cardboard_box_damp', 1), ('cardboard_box_marked', 2)])}})
    item('cardboard_box', 'cardboard_box')


# ---------------------------------------------------------------- filing cabinet
def handle(x0, y, z0):
    """A 4 px chrome drawer pull, 1 px proud of the face at z0."""
    return el((x0, y, z0 - 1), (x0 + 4, y + 1, z0), {
        'north': ('parts', [0, 0, 4, 1]), 'up': ('parts', [0, 1, 4, 2]), 'down': ('parts', [0, 2, 4, 3]),
        'east': ('parts', [4, 0, 5, 1]), 'west': ('parts', [5, 0, 6, 1])})


def filing_cabinet():
    body_f, body_t = (1, 0, 1), (15, 16, 16)
    for worn in (False, True):
        suf = '_worn' if worn else ''
        tex = {'particle': T('filing_cabinet_side'), 'front': T('filing_cabinet_front' + suf),
               'side': T('filing_cabinet_side' + suf), 'top': T('filing_cabinet_top'),
               'back': T('filing_cabinet_side'), 'parts': T('filing_cabinet_parts')}
        body = el(body_f, body_t, {'north': 'front', 'east': 'side', 'west': 'side', 'south': ('back', None, {'cullface': 'south'}),
                                   'up': 'top', 'down': ('top', None, {'cullface': 'down'})})
        pulls = [handle(6, 13 - 4 * i, 1) for i in range(4)]
        model('filing_cabinet' + suf, tex, [body] + pulls)
        # open: the top drawer slides out 6 px, hanging folders inside
        drawer = el((2, 12, -5), (14, 15, 1), {
            'north': ('front', [2, 1, 14, 4]), 'up': ('parts', [0, 8, 12, 14]),
            'east': ('parts', [0, 4, 6, 7]), 'west': ('parts', [0, 4, 6, 7]), 'down': ('side', [2, 2, 14, 8])})
        model('filing_cabinet_open' + suf, tex, [body, drawer, handle(6, 13, -5)] + pulls[1:])
    variants = {}
    for fname, y in FACINGS:
        for op in ('false', 'true'):
            base = 'filing_cabinet_open' if op == 'true' else 'filing_cabinet'
            variants[f'facing={fname},open={op}'] = faced([(base, 3), (base + '_worn', 1)], y)
    write('blockstates/filing_cabinet.json', {'variants': variants})
    item('filing_cabinet', 'filing_cabinet')


# ---------------------------------------------------------------- office desk
# Facing north: you sit on the north side. Your right is -x (west), your left +x (east).
# left/right = joined to another desk on that side. Ends: a steel end panel on the left end, the drawer
# pedestal on the right end; a modesty panel along the back (south) of every piece.
DESK_TEX = {'particle': T('office_desk_top'), 'edge': T('office_desk_edge'), 'steel': T('office_desk_steel'),
            'ped': T('office_desk_pedestal'), 'parts': T('filing_cabinet_parts')}


def desk_top_elements():
    return [el((0, 14, 0), (16, 16, 16), {'up': ('top', [0, 0, 16, 16]), 'down': ('steel', [0, 0, 16, 16]),
                                         'north': ('edge', [0, 0, 16, 2]), 'south': ('edge', [0, 0, 16, 2])})]


def small_pull(x0, y, z0):
    return el((x0, y, z0 - 1), (x0 + 2, y + 1, z0), {
        'north': ('parts', [0, 0, 2, 1]), 'up': ('parts', [0, 1, 2, 2]), 'down': ('parts', [0, 2, 2, 3]),
        'east': ('parts', [4, 0, 5, 1]), 'west': ('parts', [5, 0, 6, 1])})


def desk_body_elements(left, right):
    E = []
    x0 = 0 if right else 6
    x1 = 16 if left else 14
    # modesty panel at the back, y 4..14
    faces = {'north': 'steel', 'south': 'steel', 'down': 'steel'}
    E.append(el((x0, 4, 13), (x1, 14, 14), faces))
    if not left:
        E.append(el((14, 0, 1), (16, 14, 15), {
            'east': 'steel', 'west': 'steel', 'north': 'steel', 'south': 'steel',
            'down': ('steel', None, {'cullface': 'down'})}))
        E.append(el((16, 14, 0), (16, 16, 16), {'east': ('edge', [0, 0, 16, 2])}))
    if not right:
        E.append(el((0, 0, 1), (6, 14, 15), {
            'north': ('ped', [0, 2, 6, 16]), 'south': 'steel', 'west': 'steel', 'east': 'steel',
            'down': ('steel', None, {'cullface': 'down'})}))
        E.append(small_pull(2, 11, 1))
        E.append(small_pull(2, 6, 1))
        # pencil drawer under the top, over the knee hole
        E.append(el((6, 12, 1), (14 if not left else 16, 14, 13), {
            'north': ('ped', [6, 2, 14, 4] if not left else [6, 2, 14, 4]), 'down': 'steel', 'east': 'steel'}))
        E.append(small_pull(9, 12, 1))
        E.append(el((0, 14, 0), (0, 16, 16), {'west': ('edge', [0, 0, 16, 2])}))
    return E


DESK_BODIES = {(False, False): 'office_desk_body', (True, False): 'office_desk_body_left',
               (False, True): 'office_desk_body_right', (True, True): 'office_desk_body_middle'}
DESK_TOPS = (('office_desk_top', 6), ('office_desk_top_ring', 1), ('office_desk_top_worn', 2))


def office_desk():
    for name, _ in DESK_TOPS:
        model(name, dict(DESK_TEX, top=T(name)), desk_top_elements())
    for (left, right), name in DESK_BODIES.items():
        model(name, dict(DESK_TEX), desk_body_elements(left, right))
    # the item: a single desk
    model('office_desk', dict(DESK_TEX, top=T('office_desk_top')), desk_top_elements() + desk_body_elements(False, False))
    parts = []
    for fname, y in FACINGS:
        parts.append({'when': {'facing': fname}, 'apply': faced(list(DESK_TOPS), y)})
        for (left, right), name in DESK_BODIES.items():
            parts.append({'when': {'facing': fname, 'left': str(left).lower(), 'right': str(right).lower()},
                          'apply': faced([(name, 1)], y)[0]})
    write('blockstates/office_desk.json', {'multipart': parts})
    item('office_desk', 'office_desk')


# ---------------------------------------------------------------- office chair
def chair_elements(fabric):
    E = []
    plastic, chrome = 'plastic', 'chrome'
    ALL = ('north', 'south', 'east', 'west', 'up', 'down')
    # 5-star base: one leg points back, the others every 72 degrees; each leg is placed in its nearest
    # quarter direction and turned the rest of the way about the hub axis. A caster under each leg end.
    for i in range(5):
        ang = i * 72.0
        q = round(ang / 90)
        base, resid = q * 90 % 360, ang - q * 90
        for (f, t) in (((7, 1, 8), (9, 2, 14)), ((7, 0, 12), (9, 1, 14))):
            f2, t2 = rot_box(f, t, base)
            E.append(el(f2, t2, {d: plastic for d in ALL},
                        rotation={'angle': resid, 'axis': 'y', 'origin': [8, 0, 8]} if resid else None))
    E.append(el((6.5, 1, 6.5), (9.5, 3, 9.5), {d: plastic for d in ALL}))                         # hub
    E.append(el((7, 3, 7), (9, 4, 9), {d: plastic for d in ALL}))                                 # shroud
    E.append(el((7.5, 4, 7.5), (8.5, 6, 8.5), {d: (chrome, [1, 0, 2, 2]) for d in ('north', 'south', 'east', 'west')}))  # gas lift
    E.append(el((5, 6, 5), (11, 7, 11), {d: plastic for d in ALL}))                               # tilt plate
    # seat: a 2 px cushion with a 1 px softer rim on top
    E.append(el((2, 7, 2), (14, 9, 14), {'down': plastic, 'north': ('edge', [2, 0, 14, 2]), 'south': ('edge', [2, 0, 14, 2]),
                                         'east': ('edge', [2, 0, 14, 2]), 'west': ('edge', [2, 0, 14, 2]), 'up': fabric}))
    E.append(el((3, 9, 3), (13, 9.5, 12), {'up': fabric, 'north': ('edge', [3, 1, 13, 1.5]), 'east': ('edge', [3, 1, 12, 1.5]),
                                           'west': ('edge', [3, 1, 12, 1.5])}))
    # spine from the tilt plate up the back, then the back rest with rounded (stepped) top corners
    E.append(el((7, 6, 11), (9, 7, 15), {d: plastic for d in ALL}))
    E.append(el((7, 7, 14), (9, 11, 15), {d: plastic for d in ('north', 'south', 'east', 'west')}))
    E.append(el((3, 10, 12.5), (13, 15, 14.5), {'north': fabric, 'south': plastic, 'down': ('edge', [3, 0, 13, 2]),
                                                'east': ('edge', [0, 1, 2, 6]), 'west': ('edge', [0, 1, 2, 6]),
                                                'up': ('edge', [3, 0, 13, 2])}))
    E.append(el((4, 15, 12.5), (12, 16, 14.5), {'north': fabric, 'south': plastic, 'up': ('edge', [4, 0, 12, 2]),
                                                'east': ('edge', [0, 0, 2, 1]), 'west': ('edge', [0, 0, 2, 1])}))
    # arm rests: an L from under the seat, out and up, with a pad
    for x in (0.5, 14.5):
        E.append(el((x, 6, 8), (x + 1, 11, 9), {d: plastic for d in ('north', 'south', 'east', 'west')}))
        E.append(el((min(x, 13.5), 6, 8), (max(x + 1, 2.5), 7, 9), {d: plastic for d in ALL}) if x < 8 else
                 el((13.5, 6, 8), (15.5, 7, 9), {d: plastic for d in ALL}))
        E.append(el((x - 0.5 if x < 8 else x - 0.5, 11, 5), (x + 1.5, 12, 11), {d: plastic for d in ALL}))
    return E


def rot_box(f, t, deg):
    """Rotate an axis-aligned box about (8, *, 8) by a multiple of 90 degrees (+z towards +x at 90)."""
    def r(x, z):
        for _ in range(deg // 90):
            x, z = 16 - z, x
        return x, z
    ax, az = r(f[0], f[2])
    bx, bz = r(t[0], t[2])
    return (min(ax, bx), f[1], min(az, bz)), (max(ax, bx), t[1], max(az, bz))


def office_chair():
    tex = {'particle': T('office_chair_fabric'), 'plastic': T('office_chair_plastic'), 'chrome': T('office_chair_chrome'),
           'edge': T('office_chair_cushion_edge')}
    model('office_chair', dict(tex, fabric=T('office_chair_fabric')), chair_elements('fabric'))
    model('office_chair_torn', dict(tex, fabric=T('office_chair_fabric_torn')), chair_elements('fabric'))
    variants = {f'facing={f}': faced([('office_chair', 5), ('office_chair_torn', 1)], y) for f, y in FACINGS}
    write('blockstates/office_chair.json', {'variants': variants})
    item('office_chair', 'office_chair')


def main():
    wooden_crate()
    cardboard_box()
    filing_cabinet()
    office_desk()
    office_chair()
    print('models, blockstates, items written')


if __name__ == '__main__':
    main()
