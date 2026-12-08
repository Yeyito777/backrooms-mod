#!/usr/bin/env python3
"""Level 1 blocks ("Habitable Zone"): every texture, model, blockstate and item file of the level, written into
src/main/resources. python3 tools/level1blocks/gen.py   (then `cube check` and the renders in scenes.py)

Textures are drawn by rule from small hand-picked palettes (3-6 shades of one hue plus an accent), with per-texel
rolls from a fixed seed, so the output is the same every run.
"""
import json, os, random
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..', 'src', 'main', 'resources', 'assets'))
NS = 'backrooms'
TEX = os.path.join(ROOT, NS, 'textures', 'block')
MOD = os.path.join(ROOT, NS, 'models')


def hexc(h, a=255):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (a,)


class Tex:
    def __init__(self, w=16, h=16, fill=None):
        self.w, self.h = w, h
        self.img = Image.new('RGBA', (w, h), hexc(fill) if fill else (0, 0, 0, 0))

    def set(self, x, y, c):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.img.putpixel((x, y), hexc(c) if isinstance(c, str) else c)

    def get(self, x, y):
        return self.img.getpixel((x, y))

    def rect(self, x0, y0, x1, y1, c):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.set(x, y, c)

    def rows(self, x0, y0, rows, pal):
        for y, row in enumerate(rows):
            for x, ch in enumerate(row):
                if ch != ' ':
                    self.set(x0 + x, y0 + y, pal[ch] if pal[ch] else (0, 0, 0, 0))

    def save(self, name, mcmeta=None):
        p = os.path.join(TEX, name + '.png')
        os.makedirs(os.path.dirname(p), exist_ok=True)
        self.img.save(p)
        m = p + '.mcmeta'
        if mcmeta:
            with open(m, 'w') as f:
                json.dump(mcmeta, f, indent=2)
        elif os.path.exists(m):
            os.remove(m)


def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f:
        json.dump(obj, f, indent=2)
        f.write('\n')


def model(name, obj):
    write(os.path.join(MOD, 'block', name + '.json'), obj)


def blockstate(name, obj):
    write(os.path.join(ROOT, NS, 'blockstates', name + '.json'), obj)


def item(name, model_id=None):
    write(os.path.join(ROOT, NS, 'items', name + '.json'),
          {'model': {'type': 'minecraft:model', 'model': model_id or f'{NS}:block/{name}'}})


def T(n):
    return f'{NS}:block/{n}'


def el(frm, to, faces, **kw):
    e = {'from': list(frm), 'to': list(to), 'faces': faces}
    e.update(kw)
    return e


def fc(tex, uv, **kw):
    d = {'texture': '#' + tex, 'uv': list(uv)}
    d.update(kw)
    return d


def box(frm, to, tex, uvs=None, skip=(), glow=False, **kw):
    """A box whose every face maps its own size from the top-left of texture variable tex (or uvs[dir])."""
    x0, y0, z0 = frm
    x1, y1, z1 = to
    size = {'north': (x1 - x0, y1 - y0), 'south': (x1 - x0, y1 - y0), 'east': (z1 - z0, y1 - y0),
            'west': (z1 - z0, y1 - y0), 'up': (x1 - x0, z1 - z0), 'down': (x1 - x0, z1 - z0)}
    faces = {}
    for d, (w, h) in size.items():
        if d in skip:
            continue
        if uvs and d in uvs:
            u = uvs[d]
            t = u[0] if isinstance(u[0], str) else tex
            uv = u[1:] if isinstance(u[0], str) else u
        else:
            # default: the region of the face's own position on a 16 px sheet (like vanilla's automatic uv)
            t = tex
            if d in ('north', 'south'):
                uv = (x0 if d == 'south' else 16 - x1, 16 - y1, x1 if d == 'south' else 16 - x0, 16 - y0)
            elif d in ('east', 'west'):
                uv = (z0 if d == 'west' else 16 - z1, 16 - y1, z1 if d == 'west' else 16 - z0, 16 - y0)
            else:
                uv = (x0, z0, x1, z1) if d == 'up' else (x0, 16 - z1, x1, 16 - z0)
        faces[d] = fc(t, uv)
    e = el(frm, to, faces, **kw)
    if glow:
        e['light_emission'] = 15
        e['shade_direction_override'] = 'up'
    return e


rng = random.Random(1)


def roll():
    return rng.random()


# ---------------------------------------------------------------- palettes

CON = ['#5f5e5a', '#6b6964', '#75736d', '#7d7b75', '#86837c', '#8f8c85']  # floor concrete, dark -> light
WALL = ['#7b7b76', '#86857f', '#8f8e88', '#979690', '#a09f98']             # painted block wall
BAND = ['#3e4640', '#454e47', '#4c554e', '#535c55']                        # wall base paint
PIL = ['#6d6c67', '#77766f', '#807e77', '#898780', '#93908a']              # cast pillar
YEL = ['#9c7a14', '#c09a22', '#d8b12c', '#e6c13a']                         # safety yellow
BLK = ['#1d1d1d', '#262626', '#303030']
DECK = ['#2a2c2e', '#323436', '#3a3c3f', '#43464a']                        # ceiling deck
STEEL = ['#4a5055', '#565c61', '#62686d', '#6e7479', '#7c8287', '#8b9196']
BLUE = ['#1f3f63', '#28507a', '#31608f', '#3b6fa1']                        # rack uprights
ORNG = ['#9a4f16', '#b8611c', '#d27426', '#e08a38']                        # rack beams
WOOD = ['#7a5a35', '#8d6a40', '#a07a4b', '#b28b58', '#c09a66']             # pallet pine
CARD = ['#8a6a40', '#9b7849', '#ab8753', '#b9955e']
WRAP = ['#c7ccd0', '#dfe3e6']
GRN = ['#2c3d33', '#36493d', '#405547', '#4b6152']                         # lamp enamel


def concrete(base, shades, pits=0.05, flecks=0.04, seed=0):
    r = random.Random(seed)
    t = Tex(fill=base)
    for y in range(16):
        for x in range(16):
            v = r.random()
            if v < pits:
                t.set(x, y, shades[0])
            elif v < pits + flecks:
                t.set(x, y, shades[-1])
            elif v < pits + flecks + 0.18:
                t.set(x, y, shades[1] if r.random() < 0.5 else shades[-2])
    return t


def gen_floor():
    # Four floors, random rotation in the blockstate: plain x2, a hairline crack, an old oil stain.
    for i, name in enumerate(['concrete_floor', 'concrete_floor_b']):
        t = concrete(CON[3], CON[1:], pits=0.04, flecks=0.03, seed=10 + i)
        # faint trowel arcs: a short run of one shade lighter
        r = random.Random(20 + i)
        for _ in range(2):
            x, y = r.randrange(2, 12), r.randrange(1, 15)
            for k in range(r.randrange(3, 6)):
                t.set(x + k, y + (k // 3), CON[4])
        t.save(name)
    t = concrete(CON[3], CON[1:], pits=0.04, flecks=0.03, seed=13)
    path = [(0, 9), (1, 9), (2, 8), (3, 8), (4, 8), (5, 7), (6, 7), (7, 7), (8, 8), (9, 8), (10, 9), (11, 9), (12, 9),
            (13, 10), (14, 10), (15, 10)]
    for x, y in path:
        t.set(x, y, CON[0])
    t.set(6, 6, CON[0]); t.set(7, 5, CON[1]); t.set(11, 10, CON[1])
    t.save('concrete_floor_cracked')
    t = concrete(CON[3], CON[1:], pits=0.04, flecks=0.02, seed=14)
    stain = ['     aa     ', '   aabbaa   ', '  abbccbba  ', '  abccccba  ', ' aabcccbbaa ', '  abbcbba   ', '   aabaa    ',
             '     a      ']
    t.rows(3, 4, stain, {'a': CON[2], 'b': CON[1], 'c': '#57554f', ' ': None})
    for y in range(16):
        for x in range(16):
            pass
    # don't overwrite with transparency: rows() treats ' ' as skip
    t.save('concrete_floor_stain')
    # Puddle: darkened wet concrete, a flat dark pool, three glints.
    t = concrete(CON[3], CON[1:], pits=0.04, flecks=0.02, seed=15)
    pool = ['    aaaaaa      ', '  aabbbbbbaa    ', ' abbcccccccbba  ', ' abcccccccccbba ', 'abccccccccccccba',
            'abcccccccccccba ', ' abccccccccccba ', ' aabcccccccccba ', '  abbcccccccbba ', '   aabbbbbbbaa  ',
            '     aaaaaaa    ']
    t.rows(0, 3, pool, {'a': '#68665f', 'b': '#5a5953', 'c': '#4b4b47', ' ': None})
    for x, y in [(5, 6), (6, 6), (10, 9)]:
        t.set(x, y, '#7d8186')
    t.save('concrete_puddle')
    # Floor line: a 4 px safety-yellow stripe across the middle (along x), paint worn through in places.
    t = concrete(CON[3], CON[1:], pits=0.04, flecks=0.03, seed=16)
    r = random.Random(17)
    for x in range(16):
        for y in range(6, 10):
            v = r.random()
            c = YEL[2] if v < 0.55 else YEL[1] if v < 0.8 else YEL[3] if v < 0.88 else None
            if c:
                t.set(x, y, c)
    t.save('floor_line')
    model('concrete_floor', {'parent': 'minecraft:block/cube_all', 'textures': {'all': T('concrete_floor')}})
    for n in ['concrete_floor_b', 'concrete_floor_cracked', 'concrete_floor_stain']:
        model(n, {'parent': 'minecraft:block/cube_all', 'textures': {'all': T(n)}})
    vs = []
    for n, w in [('concrete_floor', 6), ('concrete_floor_b', 6), ('concrete_floor_cracked', 1), ('concrete_floor_stain', 1)]:
        for rot in (0, 90, 180, 270):
            v = {'model': f'{NS}:block/{n}', 'weight': w}
            if rot:
                v['y'] = rot
            vs.append(v)
    blockstate('concrete_floor', {'variants': {'': vs}})
    item('concrete_floor')
    model('concrete_puddle', {'parent': 'minecraft:block/cube_bottom_top',
                              'textures': {'top': T('concrete_puddle'), 'side': T('concrete_floor'), 'bottom': T('concrete_floor')}})
    blockstate('concrete_puddle', {'variants': {'': [{'model': f'{NS}:block/concrete_puddle', 'y': r} for r in (0, 90, 180, 270)]}})
    item('concrete_puddle')
    model('floor_line', {'parent': 'minecraft:block/cube_bottom_top',
                         'textures': {'top': T('floor_line'), 'side': T('concrete_floor'), 'bottom': T('concrete_floor')}})
    blockstate('floor_line', {'variants': {'axis=x': {'model': f'{NS}:block/floor_line'},
                                           'axis=z': {'model': f'{NS}:block/floor_line', 'y': 90}}})
    item('floor_line')


def block_wall(t, pal, rows=(0, 8), offset=True, seed=0):
    """Painted concrete-block coursing: 8 px courses, 16 px blocks staggered by 8, 1 px mortar a shade darker."""
    r = random.Random(seed)
    for y in range(16):
        for x in range(16):
            v = r.random()
            t.set(x, y, pal[2] if v < 0.62 else pal[3] if v < 0.82 else pal[1] if v < 0.95 else pal[4])
    for y0 in rows:
        t.rect(0, y0 + 7, 15, y0 + 7, pal[0])
        joint = 15 if (y0 // 8) % 2 == 0 else 7
        t.rect(joint, y0, joint, y0 + 6, pal[0])
    return t


def gen_walls():
    t = block_wall(Tex(), WALL, seed=30)
    t.save('warehouse_wall')
    t = block_wall(Tex(), WALL, seed=31)
    r = random.Random(32)
    for y in range(7, 16):
        for x in range(16):
            v = r.random()
            t.set(x, y, BAND[2] if v < 0.6 else BAND[1] if v < 0.85 else BAND[3])
    t.rect(0, 7, 15, 7, BAND[3])
    for x in range(0, 16, 1):
        if r.random() < 0.12:
            t.set(x, 15, BAND[0])
    t.save('warehouse_wall_base')
    model('warehouse_wall', {'parent': 'minecraft:block/cube_all', 'textures': {'all': T('warehouse_wall')}})
    model('warehouse_wall_base', {'parent': 'minecraft:block/cube_column',
                                  'textures': {'side': T('warehouse_wall_base'), 'end': T('warehouse_wall')}})
    blockstate('warehouse_wall', {'variants': {'': {'model': f'{NS}:block/warehouse_wall'}}})
    blockstate('warehouse_wall_base', {'variants': {'': {'model': f'{NS}:block/warehouse_wall_base'}}})
    item('warehouse_wall'); item('warehouse_wall_base')

    # Cast pillar: formwork seams (a vertical seam and a tie-hole now and then), cool grey.
    t = concrete(PIL[2], PIL, pits=0.03, flecks=0.03, seed=40)
    t.rect(7, 0, 7, 15, PIL[1])
    t.set(3, 4, PIL[0]); t.set(12, 11, PIL[0])
    t.save('concrete_pillar')
    t = concrete(PIL[2], PIL, pits=0.03, flecks=0.03, seed=41)
    t.save('concrete_pillar_top')
    # Base: hazard stripes over the lower 11 px, scuffed at the floor.
    t = concrete(PIL[2], PIL, pits=0.03, flecks=0.03, seed=42)
    t.rect(7, 0, 7, 4, PIL[1])
    hazard(t, 5, 15, seed=43)
    t.rect(0, 4, 15, 4, PIL[0])
    t.save('concrete_pillar_base')
    model('concrete_pillar', {'parent': 'minecraft:block/cube_column',
                              'textures': {'side': T('concrete_pillar'), 'end': T('concrete_pillar_top')}})
    model('concrete_pillar_base', {'parent': 'minecraft:block/cube_column',
                                   'textures': {'side': T('concrete_pillar_base'), 'end': T('concrete_pillar_top')}})
    blockstate('concrete_pillar', {'variants': {'': {'model': f'{NS}:block/concrete_pillar'}}})
    blockstate('concrete_pillar_base', {'variants': {'': {'model': f'{NS}:block/concrete_pillar_base'}}})
    item('concrete_pillar'); item('concrete_pillar_base')

    # Ceiling deck: corrugated steel ribs (4 px pitch), a seam every block.
    t = Tex()
    r = random.Random(50)
    for y in range(16):
        for x in range(16):
            band = x % 4
            c = DECK[3] if band == 0 else DECK[2] if band == 1 else DECK[1] if band == 2 else DECK[0]
            if r.random() < 0.06:
                c = DECK[max(0, DECK.index(c) - 1)]
            t.set(x, y, c)
    t.rect(0, 0, 15, 0, DECK[0])
    t.save('warehouse_ceiling')
    model('warehouse_ceiling', {'parent': 'minecraft:block/cube_all', 'textures': {'all': T('warehouse_ceiling')}})
    blockstate('warehouse_ceiling', {'variants': {'': [{'model': f'{NS}:block/warehouse_ceiling'},
                                                       {'model': f'{NS}:block/warehouse_ceiling', 'y': 180}]}})
    item('warehouse_ceiling')


def hazard(t, y0, y1, x0=0, x1=15, seed=0, diag=1):
    """Black and yellow diagonal stripes, 4 px wide, worn: a few yellow texels scuffed dark and vice versa."""
    r = random.Random(seed)
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            k = ((x + diag * y) // 4) % 2
            v = r.random()
            if k == 0:
                c = YEL[2] if v < 0.7 else YEL[1] if v < 0.92 else YEL[3]
            else:
                c = BLK[1] if v < 0.75 else BLK[2] if v < 0.92 else BLK[0]
            t.set(x, y, c)


def gen_doors():
    # Roll-up shutter: 2 px slats (light top edge, dark groove), galvanised blue-grey, a dent or rust spot here and there.
    t = Tex()
    r = random.Random(60)
    for y in range(16):
        for x in range(16):
            row = y % 3
            c = STEEL[4] if row == 0 else STEEL[3] if row == 1 else STEEL[1]
            v = r.random()
            if v < 0.05:
                c = STEEL[2]
            t.set(x, y, c)
    t.set(4, 7, '#7a5a3c'); t.set(5, 7, '#6a4c33'); t.set(11, 13, '#7a5a3c')
    t.save('roll_up_door')
    t = Tex()
    for y in range(16):
        for x in range(16):
            t.set(x, y, STEEL[1] if x in (0, 15) else STEEL[2] if x in (1, 14) else STEEL[3])
    t.save('roll_up_door_edge')
    model('roll_up_door', {'parent': 'minecraft:block/block', 'textures': {'particle': T('roll_up_door'), 'face': T('roll_up_door'), 'edge': T('roll_up_door_edge')},
                           'elements': [el((0, 0, 4), (16, 16, 12), {
                               'north': fc('face', (0, 0, 16, 16)), 'south': fc('face', (0, 0, 16, 16)),
                               'east': fc('edge', (4, 0, 12, 16)), 'west': fc('edge', (4, 0, 12, 16)),
                               'up': fc('edge', (0, 4, 16, 12)), 'down': fc('edge', (0, 4, 16, 12))})]})
    blockstate('roll_up_door', {'variants': {'axis=x': {'model': f'{NS}:block/roll_up_door'},
                                             'axis=z': {'model': f'{NS}:block/roll_up_door', 'y': 90}}})
    item('roll_up_door')
    # Housing: a steel drum box over the doorway, with a bolted seam and a hazard strip along its bottom edge.
    t = Tex()
    for y in range(16):
        for x in range(16):
            t.set(x, y, STEEL[2] if y < 4 else STEEL[3] if y < 11 else STEEL[2])
    t.rect(0, 4, 15, 4, STEEL[0])
    for x in (2, 13):
        t.set(x, 7, STEEL[5]); t.set(x, 8, STEEL[1])
    hazard(t, 12, 15, seed=61)
    t.save('shutter_housing')
    model('shutter_housing', {'parent': 'minecraft:block/block',
                              'textures': {'particle': T('shutter_housing'), 'face': T('shutter_housing'), 'edge': T('roll_up_door_edge')},
                              'elements': [el((0, 0, 0), (16, 16, 16), {
                                  'north': fc('face', (0, 0, 16, 16)), 'south': fc('face', (0, 0, 16, 16)),
                                  'east': fc('edge', (0, 0, 16, 16)), 'west': fc('edge', (0, 0, 16, 16)),
                                  'up': fc('edge', (0, 0, 16, 16)), 'down': fc('edge', (0, 0, 16, 16))})]})
    blockstate('shutter_housing', {'variants': {'axis=x': {'model': f'{NS}:block/shutter_housing'},
                                                'axis=z': {'model': f'{NS}:block/shutter_housing', 'y': 90}}})
    item('shutter_housing')


def gen_lamp():
    # Industrial pendant: green enamel dome, white inside, a bulb under it. Lit: bulb and the shade's inside glow.
    t = Tex()
    r = random.Random(70)
    for y in range(16):
        for x in range(16):
            v = r.random()
            t.set(x, y, GRN[2] if v < 0.65 else GRN[1] if v < 0.85 else GRN[3])
    t.rect(0, 0, 15, 0, GRN[3])
    t.rect(0, 15, 15, 15, GRN[0])
    t.set(3, 9, '#6d5a3e'); t.set(11, 6, '#6d5a3e')  # chipped enamel
    t.save('industrial_lamp_shade')
    for lit in (True, False):
        t = Tex()
        pal = ['#d9d2bf', '#e8e2d0', '#f2eee2'] if lit else ['#5c5a55', '#66645e', '#6f6d67']
        for y in range(16):
            for x in range(16):
                d = abs(x - 7.5) + abs(y - 7.5)
                t.set(x, y, pal[2] if d < 6 else pal[1] if d < 11 else pal[0])
        t.save('industrial_lamp_inner' + ('' if lit else '_off'))
        t = Tex()
        pal = ['#ffe9b8', '#fff4d6', '#fffbee'] if lit else ['#57554f', '#68655e', '#7b7870']
        for y in range(16):
            for x in range(16):
                d = abs(x - 7.5) + abs(y - 7.5)
                t.set(x, y, pal[2] if d < 4 else pal[1] if d < 8 else pal[0])
        if not lit:
            t.set(6, 6, '#8d8a82')
        t.save('industrial_lamp_bulb' + ('' if lit else '_off'))
    t = Tex(fill=STEEL[1])
    t.rect(0, 0, 15, 1, STEEL[3])
    t.save('industrial_lamp_cap')
    for lit in (True, False):
        suf = '' if lit else '_off'
        els = [
            box((6, 14, 6), (10, 16, 10), 'cap'),
            box((5, 12, 5), (11, 14, 11), 'shade', skip=('down',)),
            box((3, 10, 3), (13, 12, 13), 'shade', skip=('down',)),
            box((1, 8, 1), (15, 10, 15), 'shade', skip=('down',)),
            # the white inside of the dome, seen from below
            el((1.5, 8.01, 1.5), (14.5, 8.01, 14.5), {'down': fc('inner', (1, 1, 14, 14))}, shade_direction_override='up',
               **({'light_emission': 12} if lit else {})),
            box((6, 6, 6), (10, 8.5, 10), 'bulb', glow=lit),
        ]
        model('industrial_lamp' + suf, {'parent': 'minecraft:block/block', 'ambientocclusion': False,
                                        'textures': {'particle': T('industrial_lamp_shade'), 'shade': T('industrial_lamp_shade'),
                                                     'cap': T('industrial_lamp_cap'), 'inner': T('industrial_lamp_inner' + suf),
                                                     'bulb': T('industrial_lamp_bulb' + suf)},
                                        'elements': els})
    blockstate('industrial_lamp', {'variants': {'lit=true': {'model': f'{NS}:block/industrial_lamp'},
                                                'lit=false': {'model': f'{NS}:block/industrial_lamp_off'}}})
    item('industrial_lamp')


def gen_emergency():
    # A small battery emergency light: grey box on the wall, red lens across its front.
    t = Tex(fill=STEEL[3])
    t.rect(0, 0, 15, 0, STEEL[4]); t.rect(0, 15, 15, 15, STEEL[1])
    t.save('emergency_light_box')
    t = Tex()
    red = ['#7a1410', '#a61c14', '#d0301e', '#f05a3a']
    for y in range(16):
        for x in range(16):
            t.set(x, y, red[3] if (y == 1 and 2 < x < 12) else red[2] if y < 3 else red[1] if y < 5 else red[0])
    t.save('emergency_light_lens')
    els = [
        box((3, 4, 13), (13, 9, 16), 'box'),
        box((4, 5, 12), (12, 8, 13), 'lens', glow=True, skip=('south',)),
    ]
    model('emergency_light', {'parent': 'minecraft:block/block', 'ambientocclusion': False,
                              'textures': {'particle': T('emergency_light_box'), 'box': T('emergency_light_box'), 'lens': T('emergency_light_lens')},
                              'elements': els})
    facing_state('emergency_light', 'emergency_light')
    item('emergency_light')


def facing_state(name, mdl, extra=''):
    rot = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    # models face north (front toward -z, back against +z) like vanilla wall fixtures
    blockstate(name, {'variants': {f'facing={d}{extra}': ({'model': f'{NS}:block/{mdl}', 'y': r} if r else {'model': f'{NS}:block/{mdl}'})
                                   for d, r in rot.items()}})


def rot_y(d):
    return {'north': 0, 'east': 90, 'south': 180, 'west': 270}[d]


def gen_breaker():
    # A grey-green steel breaker cabinet with its door hinged open: three fuse sockets (unused ones plated over),
    # a heavy throw handle on the right, a status lamp over the sockets (red dark, green powered).
    body = ['#3e4a44', '#48554e', '#526058', '#5d6b62', '#6a786f']
    t = Tex()
    r = random.Random(80)
    for y in range(16):
        for x in range(16):
            v = r.random()
            t.set(x, y, body[2] if v < 0.7 else body[1] if v < 0.88 else body[3])
    t.rect(0, 0, 15, 0, body[4]); t.rect(0, 15, 15, 15, body[0]); t.rect(0, 0, 0, 15, body[3]); t.rect(15, 0, 15, 15, body[1])
    t.save('breaker_box_body')
    # Front panel: dark recess frame and a small hazard/bolt label strip at the top.
    t = Tex()
    for y in range(16):
        for x in range(16):
            t.set(x, y, body[1])
    t.rect(1, 1, 14, 14, '#2a302c')
    hazard(t, 1, 2, 1, 14, seed=81)
    t.save('breaker_box_front')
    t = Tex(fill='#1b1e1c')
    t.rect(0, 0, 15, 0, '#2d322f')
    t.save('breaker_box_socket')
    t = Tex(fill=body[3])
    t.rect(0, 0, 15, 0, body[4]); t.set(1, 2, body[0]); t.set(1, 9, body[0])
    t.save('breaker_box_blank')
    # Fuse: white ceramic body with copper end caps (the fuse item's look).
    t = Tex()
    for y in range(16):
        for x in range(16):
            t.set(x, y, '#b87333' if y < 3 or y > 12 else ('#e9e4d8' if x % 4 != 3 else '#cfc8b8'))
    t.save('breaker_box_fuse')
    t = Tex(fill='#2b2b2b'); t.rect(0, 0, 15, 1, '#3a3a3a')
    t.save('breaker_box_handle')
    t = Tex(fill='#b01e1e'); t.rect(0, 0, 15, 3, '#d63b2f')
    t.save('breaker_box_grip')
    for name, col in [('breaker_box_led_off', ['#5a1210', '#e0402c']), ('breaker_box_led_on', ['#1f6a2a', '#7cf06a'])]:
        t = Tex(fill=col[0]); t.rect(4, 4, 11, 11, col[1]); t.save(name)
    tex = {'particle': T('breaker_box_body'), 'body': T('breaker_box_body'), 'front': T('breaker_box_front'),
           'socket': T('breaker_box_socket'), 'blank': T('breaker_box_blank'), 'fuse': T('breaker_box_fuse'),
           'handle': T('breaker_box_handle'), 'grip': T('breaker_box_grip'), 'led_off': T('breaker_box_led_off'),
           'led_on': T('breaker_box_led_on')}
    # Body: 14 wide, 14 high, 4 deep against the wall (+z is the wall, the front looks north).
    model('breaker_box_body', {'parent': 'minecraft:block/block', 'textures': tex, 'elements': [
        box((1, 1, 12), (15, 15, 16), 'body', uvs={'north': ('front', 1, 1, 15, 15)}),
    ]})
    sx = [2.5, 5.5, 8.5]  # socket x
    for i, x in enumerate(sx):
        model(f'breaker_box_socket_{i}', {'parent': 'minecraft:block/block', 'textures': tex, 'elements': [
            el((x, 4, 11.99), (x + 2, 11, 11.99), {'north': fc('socket', (0, 0, 2, 7))}),
        ]})
        if i > 0: model(f'breaker_box_blank_{i}', {'parent': 'minecraft:block/block', 'textures': tex, 'elements': [
            box((x - 0.5, 3.5, 11.5), (x + 2.5, 11.5, 12), 'blank', skip=('south',)),
        ]})
        model(f'breaker_box_fuse_{i}', {'parent': 'minecraft:block/block', 'textures': tex, 'elements': [
            box((x + 0.5, 4.5, 10.5), (x + 1.5, 10.5, 12), 'fuse', uvs={d: (0, 2, 1, 14) if d not in ('up', 'down') else (0, 0, 1, 1)
                                                                          for d in ('north', 'south', 'east', 'west', 'up', 'down')}),
        ]})
    # Handle: a pivot block on the right with an arm and a red grip; up = on.
    for on in (True, False):
        arm = (box((12, 9, 9), (13, 13, 12), 'handle') if on else box((12, 3, 9), (13, 7, 12), 'handle'))
        grip = (box((11, 12, 8), (14, 14, 10), 'grip') if on else box((11, 2, 8), (14, 4, 10), 'grip'))
        model('breaker_box_handle_' + ('on' if on else 'off'), {'parent': 'minecraft:block/block', 'textures': tex, 'elements': [
            box((11.5, 7, 11), (13.5, 9, 12), 'handle'), arm, grip,
        ]})
        model('breaker_box_led_' + ('on' if on else 'off'), {'parent': 'minecraft:block/block', 'textures': tex, 'elements': [
            box((5, 12, 11), (7, 14, 12), 'led_on' if on else 'led_off', glow=True, skip=('south',)),
        ]})
    # The master fuse (Level1Items): one long red-banded cartridge across all three sockets.
    t = Tex()
    for y in range(16):
        for x in range(16):
            t.set(x, y, '#c9a43a' if y < 2 or y > 13 else ('#c43a2a' if 6 <= y <= 9 else ('#e9e4d8' if x % 4 != 3 else '#cfc8b8')))
    t.save('breaker_box_master')
    tex['master'] = T('breaker_box_master')
    model('breaker_box_master', {'parent': 'minecraft:block/block', 'textures': tex, 'elements': [
        box((2.5, 6, 10), (10.5, 9, 12), 'master', uvs={d: (0, 2, 8, 14) if d in ('north', 'south') else (0, 6, 2, 9)
                                                          for d in ('north', 'south', 'east', 'west', 'up', 'down')}),
        box((3, 5, 10.5), (4, 10, 11.5), 'master', uvs={d: (0, 0, 1, 2) for d in ('north', 'south', 'east', 'west', 'up', 'down')}),
        box((9, 5, 10.5), (10, 10, 11.5), 'master', uvs={d: (0, 0, 1, 2) for d in ('north', 'south', 'east', 'west', 'up', 'down')}),
    ]})
    # Jumper cables clipped on: a red and a black lead from copper clamps on the cabinet's lip, hanging out of sight.
    t = Tex(fill='#a82a1f'); t.rect(0, 0, 15, 0, '#c43a2a'); t.save('breaker_box_cable_red')
    t = Tex(fill='#242527'); t.rect(0, 0, 15, 0, '#37393b'); t.save('breaker_box_cable_black')
    t = Tex(fill='#a8622f'); t.rect(0, 0, 15, 0, '#d9964e'); t.save('breaker_box_clamp')
    tex.update({'cred': T('breaker_box_cable_red'), 'cblack': T('breaker_box_cable_black'), 'clamp': T('breaker_box_clamp')})
    U = lambda w, h: {d: (0, 0, w, h) for d in ('north', 'south', 'east', 'west', 'up', 'down')}
    model('breaker_box_cables', {'parent': 'minecraft:block/block', 'textures': tex, 'elements': [
        box((3, 13, 10.5), (5, 15.5, 12.5), 'clamp', uvs=U(2, 2)), box((7, 13, 10.5), (9, 15.5, 12.5), 'clamp', uvs=U(2, 2)),
        box((3.5, -4, 10), (4.5, 13, 11), 'cred', uvs=U(1, 16)), box((7.5, -4, 10), (8.5, 13, 11), 'cblack', uvs=U(1, 16)),
    ]})
    # A faulty box: soot blown up the cabinet's face round a burnt socket.
    t = Tex()
    for x, y in [(0, 0), (1, 0), (0, 1), (2, 1), (1, 2), (3, 0), (2, 3)]:
        t.set(x, y, '#141414')
    for x, y in [(4, 1), (3, 2), (1, 4), (5, 0)]:
        t.set(x, y, '#2a2a2a')
    t.save('breaker_box_soot')
    tex['soot'] = T('breaker_box_soot')
    model('breaker_box_soot', {'parent': 'minecraft:block/block', 'textures': tex, 'elements': [
        el((1, 10, 11.98), (7, 15, 11.98), {'north': fc('soot', (0, 0, 6, 5))}),
    ]})
    parts = []
    for d in ('north', 'east', 'south', 'west'):
        y = rot_y(d)

        def P(m, when):
            v = {'model': f'{NS}:block/{m}'}
            if y:
                v['y'] = y
            w = {'facing': d}
            w.update(when)
            parts.append({'when': w, 'apply': v})

        P('breaker_box_body', {})
        for i in range(3):
            P(f'breaker_box_socket_{i}', {'need': '|'.join(str(n) for n in range(i + 1, 4))})
            if i > 0:
                P(f'breaker_box_blank_{i}', {'need': '|'.join(str(n) for n in range(1, i + 1))})
            P(f'breaker_box_fuse_{i}', {'fuses': '|'.join(str(n) for n in range(i + 1, 4))})
        P('breaker_box_handle_on', {'powered': 'true'})
        P('breaker_box_handle_off', {'powered': 'false'})
        P('breaker_box_led_on', {'powered': 'true'})
        P('breaker_box_led_off', {'powered': 'false'})
        P('breaker_box_master', {'master': 'true'})
        P('breaker_box_cables', {'jumped': 'true'})
        P('breaker_box_soot', {'faulty': 'true'})
    blockstate('breaker_box', {'multipart': parts})
    # Item: the body with three sockets, handle down.
    model('breaker_box_item', {'parent': 'minecraft:block/block', 'textures': tex, 'elements': [
        box((1, 1, 12), (15, 15, 16), 'body', uvs={'north': ('front', 1, 1, 15, 15)}),
    ] + [el((x, 4, 11.99), (x + 2, 11, 11.99), {'north': fc('socket', (0, 0, 2, 7))}) for x in sx] + [
        box((11.5, 7, 11), (13.5, 9, 12), 'handle'), box((12, 3, 9), (13, 7, 12), 'handle'), box((11, 2, 8), (14, 4, 10), 'grip'),
        box((5, 12, 11), (7, 14, 12), 'led_off', glow=True, skip=('south',))],
        'display': {'gui': {'rotation': [30, 180, 0], 'translation': [0, 0, 0], 'scale': [0.625, 0.625, 0.625]},
                    'fixed': {'rotation': [0, 180, 0], 'scale': [0.5, 0.5, 0.5]}}})
    item('breaker_box', f'{NS}:block/breaker_box_item')


def gen_sign():
    # FREIGHT arrow: a yellow stencilled plate, the lift pictogram (a cage with a down arrow) and a big arrow.
    t = Tex()
    pal = {'Y': YEL[2], 'y': YEL[1], 'K': BLK[1], 'k': BLK[2], ' ': None}
    rows = [
        'KKKKKKKKKKKKKKKK',
        'KYYYYYYYYYYYYYYK',
        'KYYYKYYYYYYYYYYK',
        'KYYYKYYYYYKYYYYK',
        'KYYYKYYYYYKKYYYK',
        'KYKKKKKYKKKKKKYK',
        'KYYKKKYYKKKKKKKK',
        'KYYYKYYYYYKKYYYK',
        'KYKKKKKYYYKYYYYK',
        'KYYYYYYYYYYYYYYK',
        'KYYYYYYYYYYYYYYK',
        'KKKKKKKKKKKKKKKK',
    ]
    t.rows(0, 2, rows, pal)
    r = random.Random(90)
    for y in range(3, 13):
        for x in range(1, 15):
            c = t.get(x, y)
            if c[3] and r.random() < 0.08:
                t.set(x, y, YEL[1] if c[:3] == hexc(YEL[2])[:3] else BLK[2])
    t.save('freight_sign')
    t = Tex(fill=STEEL[2])
    t.save('freight_sign_back')
    for arrow, mirror in (('right', False), ('left', True)):
        uv = (16, 2, 0, 14) if mirror else (0, 2, 16, 14)
        model('freight_sign_' + arrow, {'parent': 'minecraft:block/block', 'textures': {'particle': T('freight_sign'), 'sign': T('freight_sign'), 'back': T('freight_sign_back')},
                                        'elements': [el((0, 2, 15), (16, 14, 16), {
                                            'north': fc('sign', uv), 'south': fc('back', (0, 2, 16, 14)),
                                            'east': fc('back', (0, 2, 1, 14)), 'west': fc('back', (0, 2, 1, 14)),
                                            'up': fc('back', (0, 0, 16, 1)), 'down': fc('back', (0, 0, 16, 1))})]})
    vs = {}
    for d in ('north', 'east', 'south', 'west'):
        for a in ('left', 'right'):
            v = {'model': f'{NS}:block/freight_sign_{a}'}
            if rot_y(d):
                v['y'] = rot_y(d)
            vs[f'arrow={a},facing={d}'] = v
    blockstate('freight_sign', {'variants': vs})
    item('freight_sign', f'{NS}:block/freight_sign_right')


def gen_lift():
    # Hazard beam: the lift's posts and top band, stripes running diagonally.
    t = Tex()
    hazard(t, 0, 15, seed=100)
    t.save('hazard_beam')
    model('hazard_beam', {'parent': 'minecraft:block/cube_all', 'textures': {'all': T('hazard_beam')}})
    blockstate('hazard_beam', {'variants': {'': {'model': f'{NS}:block/hazard_beam'}}})
    item('hazard_beam')
    # Cage: expanded-metal mesh (diamond holes), dark steel, cut out.
    t = Tex()
    for y in range(16):
        for x in range(16):
            u, v = x % 8, y % 4
            # diamond strands: |u - 4| / 2 + ... holes where far from the strands
            d = abs((u - 3.5)) / 2.0 - abs(v - 1.5)
            strand = abs(d) < 0.8 or v == 0
            if strand:
                t.set(x, y, STEEL[1] if v == 0 else STEEL[2] if (x + y) % 3 else STEEL[3])
    t.rect(0, 0, 15, 0, STEEL[3]); t.rect(0, 15, 15, 15, STEEL[0])
    t.save('lift_cage')
    model('lift_cage', {'parent': 'minecraft:block/block', 'textures': {'particle': T('lift_cage'), 'mesh': T('lift_cage')},
                        'elements': [el((0, 0, 7.5), (16, 16, 8.5), {
                            'north': fc('mesh', (0, 0, 16, 16)), 'south': fc('mesh', (16, 0, 0, 16)),
                            'up': fc('mesh', (0, 0, 16, 1)), 'down': fc('mesh', (0, 15, 16, 16))})]})
    blockstate('lift_cage', {'variants': {'axis=x': {'model': f'{NS}:block/lift_cage'},
                                          'axis=z': {'model': f'{NS}:block/lift_cage', 'y': 90}}})
    item('lift_cage')
    # Car floor plate: diamond tread.
    t = Tex()
    for y in range(16):
        for x in range(16):
            t.set(x, y, STEEL[3])
    for y in range(0, 16, 4):
        for x in range(0, 16, 4):
            o = 2 if (y // 4) % 2 else 0
            t.set((x + o) % 16, y + 1, STEEL[5]); t.set((x + o + 1) % 16, y + 1, STEEL[4]); t.set((x + o + 1) % 16, y + 2, STEEL[1])
    t.save('lift_floor')
    model('lift_floor', {'parent': 'minecraft:block/cube_all', 'textures': {'all': T('lift_floor')}})
    blockstate('lift_floor', {'variants': {'': {'model': f'{NS}:block/lift_floor'}}})
    item('lift_floor')
    # Gate: a collapsible scissor gate, an X lattice in a 2 px plane on the cage's line; open, it bunches left.
    t = Tex()
    for y in range(16):
        for x in range(16):
            if (x - y) % 8 == 0 or (x + y) % 8 == 7:
                t.set(x, y, STEEL[4])
            if x % 8 == 0 or x % 8 == 7:
                t.set(x, y, STEEL[2] if x % 8 == 0 else STEEL[1])
    t.save('freight_gate')
    t = Tex()
    for y in range(16):
        for x in range(16):
            t.set(x, y, STEEL[4] if x % 2 == 0 else STEEL[1])
    t.save('freight_gate_bunched')
    model('freight_gate', {'parent': 'minecraft:block/block', 'textures': {'particle': T('freight_gate'), 'gate': T('freight_gate')},
                        'elements': [el((0, 0, 7), (16, 16, 9), {
                            'north': fc('gate', (0, 0, 16, 16)), 'south': fc('gate', (16, 0, 0, 16))})]})
    model('freight_gate_bunched', {'parent': 'minecraft:block/block', 'textures': {'particle': T('freight_gate'), 'b': T('freight_gate_bunched')},
                                'elements': [box((0, 0, 6.5), (4, 16, 9.5), 'b')]})
    model('freight_gate_open', {'parent': 'minecraft:block/block', 'textures': {'particle': T('freight_gate')}, 'elements': []})
    vs = {}
    for d in ('north', 'east', 'south', 'west'):
        for part in ('left', 'middle', 'right'):
            for op in ('true', 'false'):
                m = 'freight_gate' if op == 'false' else ('freight_gate_bunched' if part == 'left' else 'freight_gate_open')
                v = {'model': f'{NS}:block/{m}'}
                if rot_y(d):
                    v['y'] = rot_y(d)
                vs[f'facing={d},open={op},part={part}'] = v
    blockstate('freight_gate', {'variants': vs})
    item('freight_gate')
    # Beacon: a hazard-band block with an amber rotating lamp sticking out of its front; the lens flashes as the
    # reflector turns (uneven frame times so neighbouring beacons drift apart).
    amb = ['#7a3e08', '#b8620e', '#e88a18', '#ffb43a', '#ffe08a']
    frames = []
    for k in range(8):
        frames.append(k)
    t = Tex(16, 16 * 8)
    for k in range(8):
        sweep = k * 2
        for y in range(16):
            for x in range(16):
                d = abs(x - sweep)
                d = min(d, 16 - d)
                c = amb[4] if d < 1.5 else amb[3] if d < 3.5 else amb[2] if d < 6 else amb[1]
                if y in (0, 15):
                    c = amb[0]
                t.set(x, 16 * k + y, c)
    t.save('warning_beacon', mcmeta={'animation': {'frametime': 2, 'interpolate': False}})
    t = Tex(fill=BLK[1]); t.rect(0, 0, 15, 0, BLK[2])
    t.save('warning_beacon_base')
    model('warning_beacon', {'parent': 'minecraft:block/block', 'ambientocclusion': False,
                             'textures': {'particle': T('hazard_beam'), 'band': T('hazard_beam'), 'lens': T('warning_beacon'), 'base': T('warning_beacon_base')},
                             'elements': [
                                 box((0, 0, 0), (16, 16, 16), 'band'),
                                 el((6, 4, -2), (10, 5, 0), {d: fc('base', (0, 0, 4, 1) if d in ('north', 'south') else (0, 0, 2, 1) if d in ('east', 'west') else (0, 0, 4, 2)) for d in ('north', 'south', 'east', 'west', 'up', 'down')}),
                                 el((5, 5, -3), (11, 11, 0), {d: fc('lens', (0, 0, 6, 6) if d in ('north', 'south') else (0, 0, 3, 6) if d in ('east', 'west') else (0, 0, 6, 3)) for d in ('north', 'east', 'west', 'up', 'down')}, light_emission=15, shade_direction_override='up'),
                             ]})
    facing_state('warning_beacon', 'warning_beacon')
    item('warning_beacon')
    # Call button: a steel panel by the gate with a big push button and a power lamp (amber when the district has power).
    t = Tex(fill=STEEL[3]); t.rect(0, 0, 15, 0, STEEL[4]); t.rect(0, 15, 15, 15, STEEL[1])
    t.rows(3, 3, ['kkkkkkkkkk', 'k        k'], {'k': BLK[1], ' ': None})
    t.save('lift_call_panel')
    t = Tex(fill='#2a2a2a'); t.save('lift_call_rim')
    for name, col in [('lift_call_button', ['#a81c14', '#d63b2f']), ('lift_call_lamp_on', ['#c06a0a', '#ffc04a']),
                      ('lift_call_lamp_off', ['#3a2a14', '#4a3a20'])]:
        t = Tex(fill=col[0]); t.rect(0, 0, 15, 3, col[1]); t.save(name)
    tex = {'particle': T('lift_call_panel'), 'panel': T('lift_call_panel'), 'rim': T('lift_call_rim'), 'button': T('lift_call_button')}
    for on in (True, False):
        tex2 = dict(tex, lamp=T('lift_call_lamp_on' if on else 'lift_call_lamp_off'))
        model('lift_call_' + ('on' if on else 'off'), {'parent': 'minecraft:block/block', 'textures': tex2, 'elements': [
            box((4, 2, 14), (12, 14, 16), 'panel'),
            box((5.5, 4, 13), (10.5, 9, 14), 'rim'),
            box((6.5, 5, 12), (9.5, 8, 13), 'button'),
            box((7, 10.5, 13), (9, 12.5, 14), 'lamp', glow=on),
        ]})
    facing_state('lift_call', 'lift_call_on', ',powered=true')
    bs = json.load(open(os.path.join(ROOT, NS, 'blockstates', 'lift_call.json')))
    for d in ('north', 'east', 'south', 'west'):
        v = {'model': f'{NS}:block/lift_call_off'}
        if rot_y(d):
            v['y'] = rot_y(d)
        bs['variants'][f'facing={d},powered=false'] = v
    blockstate('lift_call', bs)
    item('lift_call', f'{NS}:block/lift_call_on')
    # Car panel: floor indicator and two buttons, inside on the back wall (decorative).
    t = Tex(fill=STEEL[4]); t.rect(0, 0, 15, 0, STEEL[5]); t.rect(0, 15, 15, 15, STEEL[2])
    t.rows(4, 2, ['kkkkkkkk', 'kAAAAAAk', 'kkkkkkkk'], {'k': BLK[0], 'A': '#d8701a'})
    t.rows(6, 7, ['WW', 'WW', '  ', 'WW', 'WW'], {'W': '#d9d6cc', ' ': None})
    t.save('lift_panel')
    model('lift_panel', {'parent': 'minecraft:block/block', 'textures': {'particle': T('lift_panel'), 'p': T('lift_panel')},
                         'elements': [box((4, 1, 15), (12, 14, 16), 'p', uvs={'north': (4, 1, 12, 14)})]})
    facing_state('lift_panel', 'lift_panel')
    item('lift_panel')


def gen_storage():
    # Pallet: three top deck boards, three stringers.
    t = Tex()
    r = random.Random(110)
    for y in range(16):
        for x in range(16):
            v = r.random()
            t.set(x, y, WOOD[2] if v < 0.55 else WOOD[3] if v < 0.8 else WOOD[1])
    for y in range(16):
        t.set(0, y, WOOD[1]) if y % 5 == 0 else None
    t.save('pallet_wood')
    deck = []
    for z0, z1 in ((0, 4), (6, 10), (12, 16)):
        deck.append(box((0, 3, z0), (16, 4, z1), 'w'))
    for x0 in (0, 7, 14):
        deck.append(box((x0, 0, 0), (x0 + 2, 3, 16), 'w'))
    model('pallet', {'parent': 'minecraft:block/block', 'textures': {'particle': T('pallet_wood'), 'w': T('pallet_wood')}, 'elements': deck})
    facing_state('pallet', 'pallet')
    item('pallet')
    # Palletised crate: a pallet with a low pine crate (the Level 0 crate's planks) on it.
    model('pallet_crate', {'parent': 'minecraft:block/block', 'textures': {
        'particle': T('wooden_crate_side'), 'w': T('pallet_wood'), 'side': T('wooden_crate_side_stencil'), 'side2': T('wooden_crate_side'),
        'top': T('wooden_crate_top')}, 'elements': deck + [
        box((0.5, 4, 0.5), (15.5, 16, 15.5), 'side2', uvs={'north': ('side', 0.5, 0, 15.5, 12), 'south': ('side2', 0.5, 0, 15.5, 12),
                                                            'east': ('side2', 0.5, 0, 15.5, 12), 'west': ('side2', 0.5, 0, 15.5, 12),
                                                            'up': ('top', 0.5, 0.5, 15.5, 15.5), 'down': ('top', 0.5, 0.5, 15.5, 15.5)})]})
    facing_state('pallet_crate', 'pallet_crate')
    item('pallet_crate')
    # Wrapped goods: cardboard cases stacked on a pallet under stretch wrap.
    t = Tex()
    r = random.Random(111)
    for y in range(16):
        for x in range(16):
            v = r.random()
            t.set(x, y, CARD[2] if v < 0.6 else CARD[1] if v < 0.85 else CARD[3])
    t.rect(0, 5, 15, 5, CARD[0]); t.rect(7, 0, 7, 4, CARD[0]); t.rect(3, 6, 3, 11, CARD[0]); t.rect(11, 6, 11, 11, CARD[0])
    for y in range(16):
        for x in range(16):
            if (x + 2 * y) % 13 == 0 or (x + 2 * y) % 13 == 1:
                c = t.get(x, y)
                t.set(x, y, tuple(min(255, int(c[i] * 0.55 + int(WRAP[0][1 + 2 * i:3 + 2 * i], 16) * 0.45)) for i in range(3)) + (255,))
    t.rect(0, 13, 15, 13, '#d8d2c2')
    t.save('wrapped_goods_side')
    t = Tex()
    for y in range(16):
        for x in range(16):
            v = r.random()
            t.set(x, y, CARD[3] if v < 0.6 else CARD[2])
    t.rect(7, 0, 8, 15, '#c8b48a')
    for y in range(16):
        for x in range(16):
            if (x + y) % 9 == 0:
                c = t.get(x, y)
                t.set(x, y, tuple(min(255, int(c[i] * 0.6 + 0xdf * 0.4)) for i in range(3)) + (255,))
    t.save('wrapped_goods_top')
    model('pallet_goods', {'parent': 'minecraft:block/block', 'textures': {
        'particle': T('wrapped_goods_side'), 'w': T('pallet_wood'), 'side': T('wrapped_goods_side'), 'top': T('wrapped_goods_top')},
        'elements': deck + [box((0.5, 4, 0.5), (15.5, 16, 15.5), 'side', uvs={
            'north': (0.5, 0, 15.5, 12), 'south': (0.5, 0, 15.5, 12), 'east': (0.5, 0, 15.5, 12), 'west': (0.5, 0, 15.5, 12),
            'up': ('top', 0.5, 0.5, 15.5, 15.5), 'down': ('top', 0.5, 0.5, 15.5, 15.5)})]})
    facing_state('pallet_goods', 'pallet_goods')
    item('pallet_goods')

    # Shelving: blue uprights, orange step beams, a wire deck; goods variants on the deck.
    t = Tex(fill=BLUE[2]); t.rect(0, 0, 0, 15, BLUE[3]); t.rect(15, 0, 15, 15, BLUE[0])
    for y in range(1, 16, 3):
        t.set(7, y, BLUE[0]); t.set(8, y, BLUE[0])  # punched slots
    t.save('rack_upright')
    t = Tex(fill=ORNG[2]); t.rect(0, 0, 15, 0, ORNG[3]); t.rect(0, 15, 15, 15, ORNG[0])
    t.save('rack_beam')
    t = Tex()
    for y in range(16):
        for x in range(16):
            if x % 4 == 0 or y % 4 == 0:
                t.set(x, y, STEEL[3] if y % 4 == 0 else STEEL[2])
    t.save('rack_deck')
    tex = {'particle': T('rack_upright'), 'up': T('rack_upright'), 'beam': T('rack_beam'), 'deck': T('rack_deck'),
           'box': T('wrapped_goods_side'), 'boxtop': T('wrapped_goods_top'), 'card': T('cardboard_box_side_taped'),
           'cardtop': T('cardboard_box_top'), 'drum': T('rack_drum'), 'drumtop': T('rack_drum_top'), 'label': T('rack_label')}
    t = Tex()
    dr = ['#1d3f6e', '#24508a', '#2c60a2', '#3a72b8']
    for y in range(16):
        for x in range(16):
            t.set(x, y, dr[3] if x % 8 == 1 else dr[2] if x % 8 < 5 else dr[1])
    t.rect(0, 2, 15, 2, dr[0]); t.rect(0, 12, 15, 12, dr[0])
    t.save('rack_drum')
    t = Tex(fill=dr[2]); t.rect(2, 2, 4, 4, dr[0]); t.rect(0, 0, 15, 0, dr[3])
    t.save('rack_drum_top')
    t = Tex(fill='#e6e2d6'); t.rect(1, 1, 14, 1, BLK[1]); t.rect(1, 3, 9, 3, BLK[2]); t.save('rack_label')
    frame = [
        box((0, 0, 0), (16, 1.5, 1), 'beam'), box((0, 0, 15), (16, 1.5, 16), 'beam'),
        el((0, 1, 1), (16, 1, 15), {'up': fc('deck', (0, 1, 16, 15)), 'down': fc('deck', (0, 1, 16, 15))}),
    ]
    posts = {'low': [box((0, 0, 0), (1.5, 16, 1.5), 'up'), box((0, 0, 14.5), (1.5, 16, 16), 'up')],
             'high': [box((14.5, 0, 0), (16, 16, 1.5), 'up'), box((14.5, 0, 14.5), (16, 16, 16), 'up')]}
    for side, els in posts.items():
        model(f'metal_shelf_post_{side}', {'parent': 'minecraft:block/block', 'textures': tex, 'elements': els})
    goods = {
        0: [],
        1: [box((2, 1, 2), (8, 9, 14), 'card', uvs={'up': ('cardtop', 2, 2, 8, 14)}),
            box((8.5, 1, 3), (14, 7, 13), 'card', uvs={'up': ('cardtop', 3, 3, 9, 13)})],
        2: [box((2, 1, 2), (7.5, 12, 7.5), 'drum', uvs={'up': ('drumtop', 2, 2, 7.5, 7.5)}),
            box((8.5, 1, 2), (14, 12, 7.5), 'drum', uvs={'up': ('drumtop', 2, 2, 7.5, 7.5)}),
            box((2, 1, 8.5), (7.5, 12, 14), 'drum', uvs={'up': ('drumtop', 2, 2, 7.5, 7.5)})],
        3: [box((2, 1, 2), (14, 13, 14), 'box', uvs={'up': ('boxtop', 2, 2, 14, 14)})],
    }
    for g, extra in goods.items():
        model(f'metal_shelf_{g}', {'parent': 'minecraft:block/block', 'textures': tex, 'elements': frame + extra})
    model('stocked_shelf', {'parent': 'minecraft:block/block', 'textures': tex, 'elements': frame + [
        box((2, 1, 2), (14, 10, 14), 'card', uvs={'up': ('cardtop', 2, 2, 14, 14)}),
        el((5, 3, 1.95), (11, 7, 1.95), {'north': fc('label', (0, 0, 6, 4))}),
        el((5, 3, 14.05), (11, 7, 14.05), {'south': fc('label', (0, 0, 6, 4))}),
    ]})
    for name in ('metal_shelf', 'stocked_shelf'):
        parts = []
        for a in ('x', 'z'):
            def P(m, when):
                v = {'model': f'{NS}:block/{m}'}
                if a == 'z':
                    v['y'] = 90
                w = {'axis': a}
                w.update(when)
                parts.append({'when': w, 'apply': v})
            if name == 'metal_shelf':
                for g in range(4):
                    P(f'metal_shelf_{g}', {'goods': str(g)})
            else:
                P('stocked_shelf', {})
            P('metal_shelf_post_low', {'posts': 'low|both'})
            P('metal_shelf_post_high', {'posts': 'high|both'})
        blockstate(name, {'multipart': parts})
    model('metal_shelf_item', {'parent': f'{NS}:block/metal_shelf_1', 'elements': frame + goods[1] + posts['low'] + posts['high']})
    item('metal_shelf', f'{NS}:block/metal_shelf_item')
    item('stocked_shelf')


if __name__ == '__main__':
    gen_floor()
    gen_walls()
    gen_doors()
    gen_lamp()
    gen_emergency()
    gen_breaker()
    gen_sign()
    gen_lift()
    gen_storage()
    print('level1 blocks written to', os.path.normpath(os.path.join(ROOT, NS)))
