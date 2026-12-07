"""Models, blockstates and item definitions for Level 0's fridges. Pairs with gen_textures.py.

Models are drawn facing north (door at low z); blockstates turn them with y = 0/90/180/270 for
north/east/south/west. The office fridge is built once in a 32-tall space and cut at y 16 into its
lower and upper block models; its tall textures (`front`, `side`, ...) come as `_lower` / `_upper` halves
and faces take their v from the height (v = 32 - y), so the cut keeps every texel in place.

Doors hinge on the low-x edge (on the viewer's right) and swing 90 degrees out toward the viewer:
a door point (x, z) relative to the hinge (dx, dz) moves to (hinge_x + dz, hinge_z - dx).

    python3 tools/level0props/fridge/gen_models.py
"""
import json
import os

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, '../../../src/main/resources/assets/backrooms')
NS = 'backrooms'
FACINGS = (('north', 0), ('east', 90), ('south', 180), ('west', 270))
INSIDE_GLOW = 6       # light_emission of the lit liner while the office fridge is open
VERT = ('north', 'south', 'east', 'west')


def T(name):
    return f'{NS}:block/{name}'


def write(rel, obj):
    p = os.path.join(RES, rel)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w') as fh:
        json.dump(obj, fh, indent=2)
        fh.write('\n')


def auto_u(face, f, t):
    x1, _, z1 = f
    x2, _, z2 = t
    return {'north': (16 - x2, 16 - x1), 'south': (x1, x2), 'west': (z1, z2), 'east': (16 - z2, 16 - z1)}[face]


def auto_flat(face, f, t):
    x1, _, z1 = f
    x2, _, z2 = t
    return [x1, z1, x2, z2] if face == 'up' else [x1, 16 - z2, x2, 16 - z1]


class E:
    """An element in model space of height H (32 for the office fridge, 16 for the mini).

    faces: {face: spec}; spec = tex | (tex, uv) | (tex, uv, extra). For vertical faces uv may be a (u1, u2) pair
    (or None = auto u): v always follows the height, v = H - y, on the texture's own H-tall picture. A full
    [u1, v1, u2, v2] fixes the uv (small parts on 16x16 sheets; such faces must not straddle a cut).
    Up/down faces: None = auto from x/z, or a full uv."""

    def __init__(self, f, t, faces, glow=0):
        self.f, self.t, self.faces, self.glow = f, t, faces, glow


def norm(spec):
    if isinstance(spec, str):
        return spec, None, {}
    if len(spec) == 2:
        return spec[0], spec[1], {}
    return spec[0], spec[1], spec[2]


def emit(e, H, y_lo, y_hi, suffix):
    """The part of element e between model heights y_lo..y_hi, shifted down by y_lo, as model JSON (or None)."""
    y1, y2 = max(e.f[1], y_lo), min(e.t[1], y_hi)
    if y2 < y1 or (y2 == y1 and e.f[1] != e.t[1]):
        return None
    f = (e.f[0], y1 - y_lo, e.f[2])
    t = (e.t[0], y2 - y_lo, e.t[2])
    out = {}
    for face, spec in e.faces.items():
        tex, uv, extra = norm(spec)
        if face == 'up' and e.t[1] > y_hi:
            continue
        if face == 'down' and e.f[1] < y_lo:
            continue
        if face in VERT:
            if uv is not None and len(uv) == 4:
                assert e.f[1] >= y_lo and e.t[1] <= y_hi, f'fixed uv straddles a cut: {e.f} {e.t} {face}'
                full = list(uv)
            else:
                u1, u2 = uv if uv is not None else auto_u(face, e.f, e.t)
                # v on the H-tall picture, then into this half's 16-tall slice
                v1, v2 = H - y2, H - y1
                off = H - y_hi
                full = [u1, v1 - off, u2, v2 - off]
            name = tex + suffix if tex in TALL else tex
        else:
            full = list(uv) if uv is not None else auto_flat(face, e.f, e.t)
            name = tex + suffix if tex in TALL else tex
        d = {'uv': [round(v, 4) for v in full], 'texture': '#' + name}
        d.update(extra)
        out[face] = d
    if not out:
        return None
    j = {'from': list(f), 'to': list(t), 'faces': out}
    if e.glow:
        j['light_emission'] = e.glow
    return j


TALL = set()


def model(name, textures, elements, parent='minecraft:block/block', display=None):
    m = {'parent': parent, 'textures': textures, 'elements': elements}
    if display:
        m['display'] = display
    write(f'models/block/{name}.json', m)


def faced(models, y):
    out = []
    for m, w in models:
        v = {'model': f'{NS}:block/{m}'}
        if len(models) > 1:
            v['weight'] = w
        if y:
            v['y'] = y
        out.append(v)
    return out


def handle(x, y0, y1, z):
    """A 1x1 chrome bar standing 1 px proud of a door front at z."""
    return E((x, y0, z - 1), (x + 1, y1, z), {
        'north': ('parts', [0, 0, 1, y1 - y0]), 'east': ('parts', [2, 0, 3, y1 - y0]), 'west': ('parts', [1, 0, 2, y1 - y0]),
        'up': ('parts', [3, 0, 4, 1]), 'down': ('parts', [3, 1, 4, 2])})


def handle_open(hx, hz, x, y0, y1, z):
    """The same bar on the swung-open door: it sticks out of the door's outer (west) face."""
    dx = x - hx
    zz = hz - dx
    return E((hx - 1, y0, zz - 1), (hx, y1, zz), {
        'west': ('parts', [0, 0, 1, y1 - y0]), 'north': ('parts', [1, 0, 2, y1 - y0]), 'south': ('parts', [2, 0, 3, y1 - y0]),
        'up': ('parts', [3, 0, 4, 1]), 'down': ('parts', [3, 1, 4, 2])})


def door_closed(x0, x1, y0, y1, z0, z1, front='front', side='side', top='top'):
    return E((x0, y0, z0), (x1, y1, z1), {
        'north': front, 'west': side, 'east': (side, (z1, z0)),   # east: the side picture mirrored, front to the right
        'up': top, 'down': top})


def door_open(x0, x1, y0, y1, z0, z1, top_uv, front='front', side='side', inside='door_inside', glow=0):
    """The door turned 90 degrees about its hinge (x0, z0): outer face to the west, inside face to the east."""
    w, th = x1 - x0, z1 - z0
    f, t = (x0, y0, z0 - w), (x0 + th, y1, z0)
    u = (16 - x1, 16 - x0)       # the front picture's columns, free edge first
    return E(f, t, {
        'west': (front, u), 'east': (inside, u),
        'north': (side, (z1, z0)), 'south': (side, (z0, z1)),
        'up': ('top', top_uv, {'rotation': 90}), 'down': ('top', top_uv, {'rotation': 90})}, glow=glow)


def bin_open(hx, hz, th, x_from, x_to, y, glow=0):
    """A door bin on the inside face of an open door (door plane x = hx + th), along the door from x_from..x_to."""
    z_a, z_b = hz - (x_to - hx), hz - (x_from - hx)
    L = z_b - z_a
    return E((hx + th, y, z_a), (hx + th + 2, y + 2, z_b), {
        'east': ('shelf', [0, 12, L, 14]), 'up': ('shelf', [0, 14, L, 16], {'rotation': 90}),
        'north': ('shelf', [12, 12, 14, 14]), 'south': ('shelf', [12, 12, 14, 14]),
        'down': ('shelf', [0, 12, L, 14], {'rotation': 90})}, glow=glow)


def wire_shelf(x0, x1, z0, z1, y, glow=0):
    return E((x0, y, z0), (x1, y + 1, z1), {
        'up': ('shelf', [0, 0, x1 - x0, z1 - z0]), 'down': ('shelf', [0, 0, x1 - x0, z1 - z0]),
        'north': ('shelf', [0, 0, x1 - x0, 1])}, glow=glow)


# ---------------------------------------------------------------- office fridge (32 tall)
# body x 1..15, y 0..30, z 2..16; main door y 1..19, freezer door y 20..30, both z 0..2; hinge at x 1.
OFFICE_TALL = ('front', 'body', 'side', 'back', 'liner', 'door_inside')


def office_closed():
    E_ = [E((1, 0, 2), (15, 30, 16), {
        'north': 'body', 'west': 'side', 'east': ('side', (16, 2)),
        'south': ('back', None, {'cullface': 'south'}), 'up': 'top', 'down': ('top', None, {'cullface': 'down'})})]
    E_.append(door_closed(1, 15, 1, 19, 0, 2))
    E_.append(door_closed(1, 15, 20, 30, 0, 2))
    E_.append(handle(12, 10, 16, 0))
    E_.append(handle(12, 21, 26, 0))
    return E_


def office_open():
    g = INSIDE_GLOW
    E_ = []
    # shell: back wall, side walls, floor, divider, top; outer faces as closed, rims on the front, no inner faces
    E_.append(E((1, 0, 14), (15, 30, 16), {'south': ('back', None, {'cullface': 'south'}), 'west': 'side',
                                           'east': ('side', (16, 14)), 'up': 'top', 'down': ('top', None, {'cullface': 'down'})}))
    for x0 in (1, 13):
        E_.append(E((x0, 0, 2), (x0 + 2, 30, 14), {
            'north': 'body', ('west' if x0 == 1 else 'east'): ('side' if x0 == 1 else ('side', (14, 2))),
            'up': 'top', 'down': ('top', None, {'cullface': 'down'})}))
    E_.append(E((3, 0, 2), (13, 3, 14), {'north': 'body', 'down': ('top', None, {'cullface': 'down'})}))
    E_.append(E((3, 18, 2), (13, 21, 14), {'north': 'body'}))
    E_.append(E((3, 28, 2), (13, 30, 14), {'north': 'body', 'up': 'top'}))
    # the liner, lit while open: main compartment y 3..18, freezer y 21..28 (thin skins over the shell)
    for (y0, y1, flat, glow) in ((3, 18, 'flat', g), (21, 28, 'frost', 0)):
        E_.append(E((3, y0, 14), (13, y1, 14), {'north': 'liner'}, glow=glow))
        E_.append(E((3, y0, 2), (3, y1, 14), {'east': 'liner'}, glow=glow))
        E_.append(E((13, y0, 2), (13, y1, 14), {'west': 'liner'}, glow=glow))
        E_.append(E((3, y0, 2), (13, y0, 14), {'up': flat}, glow=glow))
        E_.append(E((3, y1, 2), (13, y1, 14), {'down': flat}, glow=glow))
    # shelves, the crisper drawer, a freezer shelf
    E_.append(wire_shelf(3, 13, 3, 14, 12, glow=g))
    E_.append(wire_shelf(3, 13, 3, 14, 7, glow=g))
    E_.append(E((3, 3, 3), (13, 6, 13), {'north': ('parts', [4, 0, 14, 3]), 'up': ('parts', [4, 5, 14, 15])}, glow=g))
    E_.append(wire_shelf(3, 13, 3, 14, 24))
    # the doors, swung open, with their bins and handles
    E_.append(door_open(1, 15, 1, 19, 0, 2, [1, 0, 15, 2]))
    E_.append(door_open(1, 15, 20, 30, 0, 2, [1, 0, 15, 2]))
    for y in (5, 13):
        E_.append(bin_open(1, 0, 2, 2, 14, y, glow=g))
    E_.append(bin_open(1, 0, 2, 2, 14, 24))
    E_.append(handle_open(1, 0, 12, 10, 16, 0))
    E_.append(handle_open(1, 0, 12, 21, 26, 0))
    return E_


def office_textures(front):
    tex = {}
    for half in ('lower', 'upper'):
        d = {'particle': T('office_fridge_side_lower'), 'top': T('office_fridge_top'), 'parts': T('fridge_parts'),
             'shelf': T('fridge_shelf'), 'flat': T('fridge_liner'), 'frost': T('fridge_frost')}
        for k in OFFICE_TALL:
            src = front if k == 'front' else f'office_fridge_{k}'
            d[f'{k}_{half}'] = T(f'{src}_{half}')
        tex[half] = d
    return tex


def office_fridge():
    TALL.clear()
    TALL.update(OFFICE_TALL)
    fronts = {'lower': (('', 'office_fridge_front', 3), ('_worn', 'office_fridge_front_worn', 1)),
              'upper': (('', 'office_fridge_front', 3), ('_note', 'office_fridge_front_note', 1))}
    shapes = {'': office_closed(), '_open': office_open()}
    for half, (y_lo, y_hi) in (('lower', (0, 16)), ('upper', (16, 32))):
        for suf, front, _ in fronts[half]:
            tex = office_textures(front)[half]
            for state, els in shapes.items():
                parts = [p for p in (emit(e, 32, y_lo, y_hi, '_' + half) for e in els) if p]
                used = {f['texture'][1:] for p in parts for f in p['faces'].values()}
                model(f'office_fridge_{half}{state}{suf}', {k: v for k, v in tex.items() if k in used or k == 'particle'}, parts)
    variants = {}
    for fname, y in FACINGS:
        for half in ('lower', 'upper'):
            for op in ('false', 'true'):
                state = '_open' if op == 'true' else ''
                variants[f'facing={fname},half={half},open={op}'] = faced(
                    [(f'office_fridge_{half}{state}{suf}', w) for suf, _, w in fronts[half]], y)
    write('blockstates/office_fridge.json', {'variants': variants})
    # the item: the whole closed fridge, drawn at half size so it fits a slot like a block
    tex = dict(office_textures('office_fridge_front')['lower'])
    tex.update({k: v for k, v in office_textures('office_fridge_front')['upper'].items() if k != 'particle'})
    lower = [p for p in (emit(e, 32, 0, 16, '_lower') for e in office_closed()) if p]
    upper = [p for p in (emit(e, 32, 16, 32, '_upper') for e in office_closed()) if p]
    for p in upper:
        p['from'][1] += 16
        p['to'][1] += 16
    display = {
        'gui': {'rotation': [30, 225, 0], 'translation': [0, -2.5, 0], 'scale': [0.42, 0.42, 0.42]},
        'ground': {'rotation': [0, 0, 0], 'translation': [0, 1, 0], 'scale': [0.18, 0.18, 0.18]},
        'fixed': {'rotation': [0, 0, 0], 'translation': [0, -2.5, 0], 'scale': [0.4, 0.4, 0.4]},
        'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 0.5, 0], 'scale': [0.25, 0.25, 0.25]},
        'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, -1, 0], 'scale': [0.3, 0.3, 0.3]},
        'firstperson_lefthand': {'rotation': [0, 225, 0], 'translation': [0, -1, 0], 'scale': [0.3, 0.3, 0.3]},
        'head': {'rotation': [0, 0, 0], 'translation': [0, 2.75, 0], 'scale': [0.5, 0.5, 0.5]},
    }
    used = {f['texture'][1:] for p in lower + upper for f in p['faces'].values()}
    model('office_fridge_item', {k: v for k, v in tex.items() if k in used or k == 'particle'}, lower + upper, display=display)
    write('items/office_fridge.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:block/office_fridge_item'}})


# ---------------------------------------------------------------- mini fridge (16 tall)
# body x 2..14, y 0..13, z 3..15; door x 2..14, y 1..13, z 1..3; hinge at x 2. Inside: x 3..13, y 1..12, z 3..14.
def mini_closed():
    return [
        E((2, 0, 3), (14, 13, 15), {'north': 'body', 'west': 'side', 'east': ('side', (15, 3)),
                                    'south': 'back', 'up': 'top', 'down': ('top', None, {'cullface': 'down'})}),
        door_closed(2, 14, 1, 13, 1, 3),
        handle(11, 6, 11, 1),
    ]


def mini_open():
    E_ = [
        E((2, 0, 14), (14, 13, 15), {'south': 'back', 'west': 'side', 'east': ('side', (15, 14)), 'up': 'top',
                                     'down': ('top', None, {'cullface': 'down'})}),
        E((2, 0, 3), (3, 13, 14), {'north': 'body', 'west': 'side', 'up': 'top', 'down': ('top', None, {'cullface': 'down'})}),
        E((13, 0, 3), (14, 13, 14), {'north': 'body', 'east': ('side', (14, 3)), 'up': 'top', 'down': ('top', None, {'cullface': 'down'})}),
        E((3, 0, 3), (13, 1, 14), {'north': 'body', 'up': 'flat', 'down': ('top', None, {'cullface': 'down'})}),
        E((3, 12, 3), (13, 13, 14), {'north': 'body', 'up': 'top', 'down': 'flat'}),
        E((3, 1, 14), (13, 12, 14), {'north': 'liner'}),
        E((3, 1, 3), (3, 12, 14), {'east': 'liner'}),
        E((13, 1, 3), (13, 12, 14), {'west': 'liner'}),
        wire_shelf(3, 13, 3, 14, 5),
        # the aluminium ice box across the top, its flap shut
        E((3, 9, 4), (13, 12, 13), {'north': ('icebox', [0, 0, 10, 3]), 'down': ('icebox', [0, 4, 10, 13])}),
        door_open(2, 14, 1, 13, 1, 3, [2, 1, 14, 3]),
        bin_open(2, 1, 2, 3, 13, 3),
        bin_open(2, 1, 2, 3, 13, 8),
        handle_open(2, 1, 11, 6, 11, 1),
    ]
    return E_


def mini_fridge():
    TALL.clear()
    for suf, front in (('', 'mini_fridge_front'), ('_worn', 'mini_fridge_front_worn')):
        tex = {'particle': T('mini_fridge_side'), 'front': T(front), 'body': T('mini_fridge_body'), 'side': T('mini_fridge_side'),
               'back': T('mini_fridge_back'), 'top': T('mini_fridge_top'), 'liner': T('mini_fridge_liner'),
               'door_inside': T('mini_fridge_door_inside'), 'flat': T('fridge_liner'), 'parts': T('fridge_parts'),
               'shelf': T('fridge_shelf'), 'icebox': T('mini_fridge_icebox')}
        for state, els in (('', mini_closed()), ('_open', mini_open())):
            parts = [p for p in (emit(e, 16, 0, 16, '') for e in els) if p]
            used = {f['texture'][1:] for p in parts for f in p['faces'].values()}
            model(f'mini_fridge{state}{suf}', {k: v for k, v in tex.items() if k in used or k == 'particle'}, parts)
    variants = {}
    for fname, y in FACINGS:
        for op in ('false', 'true'):
            state = '_open' if op == 'true' else ''
            variants[f'facing={fname},open={op}'] = faced([(f'mini_fridge{state}', 3), (f'mini_fridge{state}_worn', 1)], y)
    write('blockstates/mini_fridge.json', {'variants': variants})
    write('items/mini_fridge.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:block/mini_fridge'}})


if __name__ == '__main__':
    office_fridge()
    mini_fridge()
    print('office_fridge, mini_fridge: models, blockstates, items written')
