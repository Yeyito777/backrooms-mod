#!/usr/bin/env python3
"""Level 1's region and space-shape blocks (block/level1/Level1WorldBlocks): textures, models, blockstates and items,
written into src/main/resources. python3 tools/level1world/gen.py   (then `cube check`)

Reuses tools/level1blocks/gen.py's helpers and palettes so the two sets match.
"""
import json, os, random, sys

sys.path.insert(0, os.path.join(os.path.dirname(__file__), '..', 'level1blocks'))
from gen import (Tex, hexc, model, blockstate, item, T, NS, ROOT, box, concrete, CON, STEEL, YEL, GRN, write)  # noqa: E402

V = os.path.expanduser('~/.cache/cube/vanilla/current/assets/minecraft')
ITEM_TEX = os.path.join(ROOT, NS, 'textures', 'item')


def axis_state(name, mdl, rot_x=90):
    """axis=z: the model as authored (running along z); axis=x: turned a quarter."""
    blockstate(name, {'variants': {'axis=z': {'model': f'{NS}:block/{mdl}'}, 'axis=x': {'model': f'{NS}:block/{mdl}', 'y': rot_x}}})


def shade(c, k):
    r, g, b, a = hexc(c) if isinstance(c, str) else c
    return (max(0, min(255, int(r * k))), max(0, min(255, int(g * k))), max(0, min(255, int(b * k))), a)


# ---------------------------------------------------------------- Cold Storage

FROST = ['#9aa6ad', '#aab6bd', '#bcc7cd', '#cdd7dc', '#dde5e9']


def gen_cold():
    # Frosted concrete: the floor concrete gone cold grey-blue, rime in soft patches, a few ice crystals.
    cold = ['#5d6265', '#676c6f', '#717679', '#7a7f82', '#84898c']
    for i, name in enumerate(['frosted_concrete', 'frosted_concrete_b']):
        r = random.Random(400 + i)
        t = concrete(cold[2], cold, pits=0.04, flecks=0.02, seed=410 + i)
        # rime: a few soft clusters
        for _ in range(3 + i):
            cx, cy = r.randrange(16), r.randrange(16)
            for _ in range(14):
                x, y = (cx + r.randrange(-3, 4)) % 16, (cy + r.randrange(-2, 3)) % 16
                t.set(x, y, FROST[r.randrange(0, 2)])
        for _ in range(2):
            t.set(r.randrange(16), r.randrange(16), FROST[3])
        t.save(name)
        model(name, {'parent': 'minecraft:block/cube_all', 'textures': {'all': T(name)}})
    blockstate('frosted_concrete', {'variants': {'': [{'model': f'{NS}:block/{n}', 'y': rot} if rot else {'model': f'{NS}:block/{n}'}
                                                      for n in ('frosted_concrete', 'frosted_concrete_b') for rot in (0, 90, 180, 270)]}})
    item('frosted_concrete')

    # Strip curtain: overlapping clear PVC strips, 4 px wide, faintly blue, their edges a little denser.
    t = Tex()
    r = random.Random(420)
    for x in range(16):
        edge = x % 4 in (0, 3)
        for y in range(16):
            a = 150 if edge else 95
            c = (170, 190, 200, a) if not edge else (140, 160, 172, a)
            if x % 4 == 0 and r.random() < 0.15:
                c = (120, 136, 146, 170)
            t.set(x, y, c)
    for x in range(16):   # grime band low down where carts push through
        for y in (12, 13):
            if r.random() < 0.5:
                t.set(x, y, (120, 128, 130, 160))
    t.save('strip_curtain')
    model('strip_curtain', {'textures': {'particle': T('strip_curtain'), 'c': T('strip_curtain')},
                            'elements': [box((7.5, 0, 0), (8.5, 16, 16), 'c', uvs={'east': (0, 0, 16, 16), 'west': (0, 0, 16, 16),
                                                                                    'up': (0, 0, 1, 16), 'down': (0, 0, 1, 16),
                                                                                    'north': (0, 0, 1, 16), 'south': (0, 0, 1, 16)})]})
    axis_state('strip_curtain', 'strip_curtain')
    item('strip_curtain')

    # Freezer panel: white insulated sandwich panel, fine ribs, a joint at the panel edge, a faint bolt line.
    wh = ['#b9bebd', '#c6cac9', '#d1d5d3', '#dcdfdd', '#e5e8e6']
    for i, name in enumerate(['freezer_panel', 'freezer_panel_b']):
        r = random.Random(430 + i)
        t = Tex(fill=wh[3])
        for y in range(16):
            for x in range(16):
                if y % 4 == 3:
                    t.set(x, y, wh[2])
                elif r.random() < 0.06:
                    t.set(x, y, wh[2] if r.random() < 0.7 else wh[4])
        for y in range(16):
            t.set(0, y, wh[0])
            t.set(1, y, wh[1])
        if i == 1:   # frost creeping up from the floor edge and a scuff
            for x in range(2, 16):
                for y in range(13, 16):
                    if r.random() < 0.45:
                        t.set(x, y, FROST[3])
            for x in range(6, 10):
                t.set(x, 9, wh[1])
        t.save(name)
        model(name, {'parent': 'minecraft:block/cube_all', 'textures': {'all': T(name)}})
    blockstate('freezer_panel', {'variants': {'': [{'model': f'{NS}:block/freezer_panel', 'weight': 3},
                                                   {'model': f'{NS}:block/freezer_panel_b', 'weight': 1}]}})
    item('freezer_panel')


# ---------------------------------------------------------------- Parking

def gen_parking():
    # Bay line: white paint stripe along x, worn.
    t = concrete(CON[3], CON[1:], pits=0.04, flecks=0.03, seed=500)
    r = random.Random(501)
    for x in range(16):
        for y in (7, 8):
            v = r.random()
            c = '#d6d4cc' if v < 0.6 else '#c3c1b9' if v < 0.85 else None
            if c:
                t.set(x, y, c)
    t.save('bay_line')
    model('bay_line', {'parent': 'minecraft:block/cube_bottom_top',
                       'textures': {'top': T('bay_line'), 'side': T('concrete_floor'), 'bottom': T('concrete_floor')}})
    blockstate('bay_line', {'variants': {'axis=x': {'model': f'{NS}:block/bay_line'}, 'axis=z': {'model': f'{NS}:block/bay_line', 'y': 90}}})
    item('bay_line')

    # Deck ceiling: poured concrete soffit, board-form lines every 4 px, darker than the floor.
    dk = ['#4f4e4a', '#585753', '#61605b', '#6a6964', '#73726c']
    t = concrete(dk[2], dk, pits=0.05, flecks=0.02, seed=510)
    for x in range(16):
        t.set(x, 0, dk[1])
        if x % 5 != 2:
            t.set(x, 8, dk[1])
    for y in (3, 12):
        t.set(5, y, dk[0])
        t.set(13, y, dk[0])   # form-tie holes
    t.save('deck_ceiling')
    model('deck_ceiling', {'parent': 'minecraft:block/cube_all', 'textures': {'all': T('deck_ceiling')}})
    blockstate('deck_ceiling', {'variants': {'': [{'model': f'{NS}:block/deck_ceiling'}, {'model': f'{NS}:block/deck_ceiling', 'y': 180}]}})
    item('deck_ceiling')

    # Concrete ramp: stairs of the floor's concrete, the nosing painted yellow.
    t = concrete(CON[3], CON[1:], pits=0.04, flecks=0.03, seed=520)
    r = random.Random(521)
    for x in range(16):
        for y in (0, 1):
            if r.random() < 0.75:
                t.set(x, y, YEL[2] if r.random() < 0.7 else YEL[1])
    t.save('concrete_ramp_top')
    stairs('concrete_ramp', T('concrete_ramp_top'), T('concrete_floor'), T('concrete_floor'))


def stairs(name, top, side, bottom):
    """Vanilla stairs: three models and vanilla's 40-variant blockstate with our model names."""
    for suf, parent in (('', 'stairs'), ('_inner', 'inner_stairs'), ('_outer', 'outer_stairs')):
        model(name + suf, {'parent': f'minecraft:block/{parent}', 'textures': {'top': top, 'side': side, 'bottom': bottom}})
    vs = json.load(open(os.path.join(V, 'blockstates', 'stone_stairs.json')))
    for v in vs['variants'].values():
        v['model'] = v['model'].replace('minecraft:block/stone_stairs', f'{NS}:block/{name}')
    blockstate(name, vs)
    item(name)


# ---------------------------------------------------------------- steel: grating, railings, stairs, posts

GRATE = ['#3a3e42', '#464b50', '#53585d', '#61666b', '#70757a']


def gen_steel():
    # Grating, steel stairs and posts are places' (Level1PlaceBlocks, tools/level1places/gen.py).

    # Railing: safety-yellow top rail and knee rail on a post in the middle, paint chipped to grey.
    t = Tex(fill=YEL[2])
    r = random.Random(610)
    for y in range(16):
        for x in range(16):
            v = r.random()
            if v < 0.08:
                t.set(x, y, YEL[1])
            elif v < 0.11:
                t.set(x, y, STEEL[2])
            elif v < 0.16:
                t.set(x, y, YEL[3])
    t.save('steel_railing')
    els = [box((7, 13, 0), (9, 16, 16), 'r', uvs={'up': (0, 0, 2, 16), 'down': (2, 0, 4, 16), 'east': (0, 0, 16, 3),
                                                  'west': (0, 3, 16, 6), 'north': (4, 0, 6, 3), 'south': (4, 3, 6, 6)}),
           box((7.5, 7, 0), (8.5, 8.5, 16), 'r', uvs={'up': (6, 0, 7, 16), 'down': (7, 0, 8, 16), 'east': (0, 6, 16, 7.5),
                                                      'west': (0, 8, 16, 9.5), 'north': (8, 0, 9, 1.5), 'south': (9, 0, 10, 1.5)}),
           box((7, 0, 7), (9, 13, 9), 'r', uvs={'north': (10, 0, 12, 13), 'south': (12, 0, 14, 13), 'east': (14, 0, 16, 13),
                                               'west': (10, 3, 12, 16), 'down': (12, 14, 14, 16)}, skip=('up',))]
    model('steel_railing', {'textures': {'particle': T('steel_railing'), 'r': T('steel_railing')}, 'elements': els})
    axis_state('steel_railing', 'steel_railing')
    item('steel_railing')



# ---------------------------------------------------------------- Machine Hall

MAC = ['#33433a', '#3c4d43', '#46584d', '#506357', '#5b6f62']


def gen_machines():
    def casing(seed, plate=True):
        r = random.Random(seed)
        t = Tex(fill=MAC[2])
        for y in range(16):
            for x in range(16):
                v = r.random()
                if v < 0.07:
                    t.set(x, y, MAC[1])
                elif v < 0.11:
                    t.set(x, y, MAC[3])
        if plate:   # panel seams and rivets
            for i in range(16):
                t.set(i, 0, MAC[0]); t.set(0, i, MAC[0]); t.set(i, 15, MAC[1]); t.set(15, i, MAC[1])
            for x, y in [(2, 2), (13, 2), (2, 13), (13, 13)]:
                t.set(x, y, MAC[4]); t.set(x + 1, y + 1, MAC[0])
        return t
    t = casing(700)
    t.save('machine_casing')
    t = casing(701)
    for y in range(4, 12):   # louvred vent
        if y % 2 == 0:
            for x in range(4, 12):
                t.set(x, y, '#1c2420')
            for x in range(4, 12):
                t.set(x, y + 1, MAC[3])
    t.save('machine_casing_vent')
    t = casing(702, plate=False)
    for x in range(16):
        t.set(x, 7, MAC[1]); t.set(x, 8, MAC[0])
    t.save('machine_casing_top')
    model('machine_casing', {'parent': 'minecraft:block/cube_bottom_top',
                             'textures': {'top': T('machine_casing_top'), 'bottom': T('machine_casing_top'), 'side': T('machine_casing')}})
    model('machine_casing_vent', {'parent': 'minecraft:block/cube_bottom_top',
                                  'textures': {'top': T('machine_casing_top'), 'bottom': T('machine_casing_top'), 'side': T('machine_casing_vent')}})
    blockstate('machine_casing', {'variants': {'': [{'model': f'{NS}:block/machine_casing', 'weight': 3},
                                                    {'model': f'{NS}:block/machine_casing_vent', 'weight': 1},
                                                    {'model': f'{NS}:block/machine_casing_vent', 'y': 90, 'weight': 1}]}})
    item('machine_casing')

    # Control panel: two round gauges, a row of indicator lamps (amber, green, one red), a stencilled number plate.
    t = casing(703)
    for x in range(1, 15):
        for y in range(1, 15):
            t.set(x, y, '#2a3530' if (x in (1, 14) or y in (1, 14)) else '#36443c')
    for cx in (4, 11):
        ring = [(cx - 1, 3), (cx, 3), (cx + 1, 3), (cx - 2, 4), (cx + 2, 4), (cx - 2, 5), (cx + 2, 5), (cx - 2, 6), (cx + 2, 6),
                (cx - 1, 7), (cx, 7), (cx + 1, 7)]
        for x, y in ring:
            t.set(x, y, '#9aa29c')
        for x in range(cx - 1, cx + 2):
            for y in range(4, 7):
                t.set(x, y, '#d9d4c2')
        t.set(cx, 5, '#2a2a2a'); t.set(cx + 1, 4, '#a02020')
    for i, c in enumerate(['#e0a030', '#50c050', '#50c050', '#c03020']):
        t.set(3 + i * 3, 10, c); t.set(4 + i * 3, 10, shade(c, 0.7))
    for x in range(4, 12):
        t.set(x, 12, '#c9c2a4')
    t.save('machine_panel')
    # the lamps and gauge faces glow a little: an emissive overlay of just those pixels
    g = Tex()
    for x, y in [(3, 10), (6, 10), (9, 10), (12, 10)]:
        g.set(x, y, t.get(x, y))
    g.save('machine_panel_glow')
    side = T('machine_casing')
    model('machine_panel', {'textures': {'particle': T('machine_panel'), 'f': T('machine_panel'), 'g': T('machine_panel_glow'),
                                         's': side, 't': T('machine_casing_top')},
                            'elements': [box((0, 0, 0), (16, 16, 16), 's', uvs={'north': ('f', 0, 0, 16, 16), 'up': ('t', 0, 0, 16, 16),
                                                                                'down': ('t', 0, 0, 16, 16)}),
                                         box((0, 0, -0.01), (16, 16, 16), 'g', uvs={'north': (0, 0, 16, 16)},
                                             skip=('south', 'east', 'west', 'up', 'down'), glow=True)]})
    facing_state('machine_panel', 'machine_panel')
    item('machine_panel')


def facing_state(name, mdl, extra_vars=None):
    rot = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    blockstate(name, {'variants': {f'facing={d}': ({'model': f'{NS}:block/{mdl}', 'y': r} if r else {'model': f'{NS}:block/{mdl}'})
                                   for d, r in rot.items()}})


# ---------------------------------------------------------------- site offices

CAB = ['#8c8676', '#989282', '#a49e8d', '#afa998', '#bab4a3']


def gen_offices():
    # Wall: site-cabin cladding, horizontal profiled sheet (a groove every 4 px), a little dirt toward the bottom.
    for i, name in enumerate(['site_office_wall', 'site_office_wall_b']):
        r = random.Random(800 + i)
        t = Tex(fill=CAB[3])
        for y in range(16):
            for x in range(16):
                if y % 4 == 0:
                    t.set(x, y, CAB[1])
                elif y % 4 == 1:
                    t.set(x, y, CAB[4])
                elif r.random() < 0.06:
                    t.set(x, y, CAB[2])
        if i == 1:
            for x in range(16):
                for y in range(12, 16):
                    if r.random() < 0.3:
                        t.set(x, y, CAB[1])
        t.save(name)
        model(name, {'parent': 'minecraft:block/cube_all', 'textures': {'all': T(name)}})
    blockstate('site_office_wall', {'variants': {'': [{'model': f'{NS}:block/site_office_wall', 'weight': 3},
                                                      {'model': f'{NS}:block/site_office_wall_b', 'weight': 1}]}})
    item('site_office_wall')

    # Window: a cabin frame round dusty glass with venetian blinds half down (slats on the top half).
    t = Tex()
    for y in range(16):
        for x in range(16):
            if x < 2 or x > 13 or y < 2 or y > 13:
                t.set(x, y, CAB[2] if (x in (0, 15) or y in (0, 15)) else CAB[3])
            elif y < 8:
                t.set(x, y, (196, 192, 176, 255) if y % 2 == 0 else (150, 148, 136, 200))
            else:
                t.set(x, y, (120, 140, 150, 90))
    for y in range(2, 14):
        t.set(2, y, CAB[1])
    t.set(9, 11, (200, 214, 220, 150)); t.set(10, 10, (200, 214, 220, 150))
    t.save('site_office_window')
    model('site_office_window', {'textures': {'particle': T('site_office_window'), 'w': T('site_office_window'), 'c': T('site_office_wall')},
                                 'elements': [box((6, 0, 0), (10, 16, 16), 'w', uvs={'east': (0, 0, 16, 16), 'west': (0, 0, 16, 16),
                                                                                     'up': ('c', 0, 0, 4, 16), 'down': ('c', 4, 0, 8, 16),
                                                                                     'north': ('c', 0, 0, 4, 16), 'south': ('c', 4, 0, 8, 16)})]})
    axis_state('site_office_window', 'site_office_window')
    item('site_office_window')

    # Door: a pressed-steel cabin door, cream, a small wired-glass light at the top, a lever handle.
    bot, top = Tex(fill=CAB[3]), Tex(fill=CAB[3])
    for t in (bot, top):
        for y in range(16):
            t.set(0, y, CAB[1]); t.set(15, y, CAB[1]); t.set(1, y, CAB[4])
            for x in range(3, 13):
                if y % 8 == 3:
                    t.set(x, y, CAB[2])
    for x in range(16):
        top.set(x, 0, CAB[1]); bot.set(x, 15, CAB[1])
    for x in range(5, 11):
        for y in range(3, 10):
            top.set(x, y, (110, 128, 136, 255) if (x + y) % 3 else (90, 100, 104, 255))
    for x in range(11, 14):
        bot.set(x, 1, '#3a3a3a')
    bot.set(11, 2, '#2a2a2a')
    bot.save('site_office_door_bottom')
    top.save('site_office_door_top')
    for part in ('bottom_left', 'bottom_left_open', 'bottom_right', 'bottom_right_open',
                 'top_left', 'top_left_open', 'top_right', 'top_right_open'):
        model(f'site_office_door_{part}', {'parent': f'minecraft:block/door_{part}',
                                           'textures': {'bottom': T('site_office_door_bottom'), 'top': T('site_office_door_top')}})
    vs = json.load(open(os.path.join(V, 'blockstates', 'copper_door.json')))
    for v in vs['variants'].values():
        v['model'] = v['model'].replace('minecraft:block/copper_door', f'{NS}:block/site_office_door')
    blockstate('site_office_door', vs)
    # item sprite: the door small, outlined
    s = Tex()
    for y in range(16):
        for x in range(4, 12):
            edge = x in (4, 11) or y in (0, 15)
            s.set(x, y, CAB[0] if edge else CAB[3])
    for x in range(6, 10):
        for y in range(2, 6):
            s.set(x, y, (110, 128, 136, 255))
    s.set(9, 9, '#2a2a2a'); s.set(10, 9, '#3a3a3a')
    os.makedirs(ITEM_TEX, exist_ok=True)
    s.img.save(os.path.join(ITEM_TEX, 'site_office_door.png'))
    write(os.path.join(ROOT, NS, 'models', 'item', 'site_office_door.json'),
          {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/site_office_door'}})
    item('site_office_door', f'{NS}:item/site_office_door')


# ---------------------------------------------------------------- Drainage

PIPE = ['#3c3f40', '#474a4b', '#535657', '#5f6263', '#6c6f70']


def gen_pipes():
    # Drain pipe: cast iron, dark grey, rust bleeding from a joint ring, a wet streak underneath.
    t = Tex(fill=PIPE[2])
    r = random.Random(900)
    for y in range(16):
        for x in range(16):
            if r.random() < 0.1:
                t.set(x, y, PIPE[1] if r.random() < 0.6 else PIPE[3])
    for y in range(16):
        t.set(0, y, PIPE[4]); t.set(1, y, PIPE[3])
        for x in (6, 7):
            t.set(x, y, '#6a4a30' if r.random() < 0.6 else '#5a3c26')   # rust ring at the joint
    for x in range(16):
        t.set(x, 15, PIPE[0])
    t.save('drain_pipe')
    els = [box((5, 9, 0), (11, 15, 16), 'p'), box((4.5, 8.5, 6), (11.5, 15.5, 8), 'p'), box((7.5, 15, 3), (8.5, 16, 4), 'p')]
    model('drain_pipe', {'textures': {'particle': T('drain_pipe'), 'p': T('drain_pipe')}, 'elements': els})
    axis_state('drain_pipe', 'drain_pipe')
    item('drain_pipe')


# ---------------------------------------------------------------- the container yard

COLORS = {0: ['#5e1c16', '#74241c', '#8a2e24', '#9e3a2e', '#b04a3a'],    # red
          1: ['#16304f', '#1d3d63', '#254b77', '#2e5a8a', '#3a6a9c'],    # blue
          2: ['#1f3f26', '#285030', '#31613a', '#3b7245', '#478252'],    # green
          3: ['#5a3416', '#70421c', '#874f22', '#9c5e2c', '#b06e36']}    # rust orange


def rib(x):
    """Corrugation profile: 0 shadow .. 4 crest, period 8."""
    return [1, 3, 4, 4, 3, 1, 0, 0][x % 8]


def side_tex(color, level, seed):
    p = COLORS[color]
    r = random.Random(seed)
    t = Tex()
    for y in range(16):
        for x in range(16):
            c = p[rib(x)]
            v = r.random()
            if v < 0.05:
                c = p[max(0, rib(x) - 1)]
            elif v < 0.058 and x % 8 in (6, 7):
                c = '#4a3020'   # rust in the valleys
            t.set(x, y, c)
    if level == 0:   # bottom rail
        for x in range(16):
            t.set(x, 15, '#1e1e1e'); t.set(x, 14, '#2c2c2c'); t.set(x, 13, p[0])
        for x in range(16):   # rust bleeding up from the rail
            if r.random() < 0.3:
                t.set(x, 12, '#5a3a24')
    if level == 2:   # top rail
        for x in range(16):
            t.set(x, 0, '#2c2c2c'); t.set(x, 1, p[1])
    return t


def gen_containers():
    for color in range(4):
        for level in range(3):
            n = f'shipping_container_{color}_{level}'
            side_tex(color, level, 1000 + color * 10 + level).save(n)
        # roof: flat with a few dents and the ribs' ends showing as stripes
        p = COLORS[color]
        r = random.Random(1100 + color)
        t = Tex(fill=p[2])
        for y in range(16):
            for x in range(16):
                if y % 4 == 0:
                    t.set(x, y, p[1])
                elif r.random() < 0.06:
                    t.set(x, y, p[3] if r.random() < 0.5 else '#4a3020')
        t.save(f'shipping_container_{color}_roof')
        for level in range(3):
            model(f'shipping_container_{color}_{level}', {'parent': 'minecraft:block/cube_bottom_top', 'textures': {
                'side': T(f'shipping_container_{color}_{level}'), 'top': T(f'shipping_container_{color}_roof'),
                'bottom': T(f'shipping_container_{color}_roof')}})
    vs = {}
    for color in range(4):
        for level in range(3):
            for ax, rot in (('z', 0), ('x', 90)):
                v = {'model': f'{NS}:block/shipping_container_{color}_{level}'}
                if rot:
                    v['y'] = rot
                vs[f'axis={ax},color={color},level={level}'] = v
    blockstate('shipping_container', {'variants': vs})
    item('shipping_container', f'{NS}:block/shipping_container_0_1')

    # Door end: drawn 48 x 48 (three blocks square) then cut into nine tiles per colour: two doors, four lock rods with
    # their handles and cam keepers, the header and sill, a plate on the right door.
    for color in range(4):
        p = COLORS[color]
        from PIL import Image
        big = Image.new('RGBA', (48, 48))
        r = random.Random(1200 + color)
        for y in range(48):
            for x in range(48):
                c = p[2] if (y // 4) % 2 else p[3]   # horizontal pressings on the doors
                if r.random() < 0.05:
                    c = p[1]
                big.putpixel((x, y), hexc(c))
        for x in range(48):
            for y in (0, 1):
                big.putpixel((x, y), hexc('#2c2c2c'))
            for y in (45, 46, 47):
                big.putpixel((x, y), hexc('#1e1e1e'))
        for y in range(48):
            for x in (0, 1, 46, 47):
                big.putpixel((x, y), hexc('#2c2c2c'))
            big.putpixel((23, y), hexc(p[0]))   # the doors meet
            big.putpixel((24, y), hexc(p[1]))
        for rx in (7, 18, 29, 40):   # lock rods
            for y in range(2, 45):
                big.putpixel((rx, y), hexc('#8a8a86'))
                big.putpixel((rx + 1, y), hexc('#5a5a56'))
            for y in (3, 43):   # cam keepers
                for dx in (-1, 0, 1, 2):
                    big.putpixel((rx + dx, y), hexc('#3a3a38'))
            for y in (24, 25):   # handles
                for dx in range(2, 6):
                    big.putpixel((rx + dx, y), hexc('#9a9a96'))
        for x in range(31, 38):   # data plate
            for y in range(8, 13):
                big.putpixel((x, y), hexc('#c9c3a8' if (x + y) % 4 else '#a29c82'))
        for slot in range(3):
            for level in range(3):
                tile = big.crop((slot * 16, (2 - level) * 16, slot * 16 + 16, (2 - level) * 16 + 16))
                n = f'container_doors_{color}_{level}_{slot}'
                tile.save(os.path.join(ROOT, NS, 'textures', 'block', n + '.png'))
                model(n, {'textures': {'particle': T(n), 'f': T(n), 's': T(f'shipping_container_{color}_{level}'),
                                       't': T(f'shipping_container_{color}_roof')},
                          'elements': [box((0, 0, 0), (16, 16, 16), 's', uvs={'north': ('f', 0, 0, 16, 16), 'up': ('t', 0, 0, 16, 16),
                                                                              'down': ('t', 0, 0, 16, 16)})]})
    rot = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    vs = {}
    for color in range(4):
        for level in range(3):
            for slot in range(3):
                for d, rr in rot.items():
                    v = {'model': f'{NS}:block/container_doors_{color}_{level}_{slot}'}
                    if rr:
                        v['y'] = rr
                    vs[f'color={color},facing={d},level={level},slot={slot}'] = v
    blockstate('container_doors', {'variants': vs})
    item('container_doors', f'{NS}:block/container_doors_0_1_1')


def lang():
    p = os.path.join(ROOT, NS, 'lang', 'en_us.json')
    d = json.load(open(p))
    names = {'frosted_concrete': 'Frosted Concrete', 'strip_curtain': 'Strip Curtain', 'freezer_panel': 'Freezer Panel',
             'bay_line': 'Parking Bay Line', 'deck_ceiling': 'Deck Ceiling', 'concrete_ramp': 'Concrete Ramp',
             'steel_railing': 'Steel Railing',
             'machine_casing': 'Machine Casing', 'machine_panel': 'Machine Panel',
             'site_office_wall': 'Site Office Wall', 'site_office_window': 'Site Office Window',
             'site_office_door': 'Site Office Door', 'drain_pipe': 'Drain Pipe', 'shipping_container': 'Shipping Container',
             'container_doors': 'Container Doors'}
    added = [k for k in names if f'block.{NS}.{k}' not in d]
    if not added:
        return
    # insert right after Level 1's floor line, so lanes appending at the end don't collide
    lines = open(p).read().split('\n')
    at = next(i for i, ln in enumerate(lines) if ln.strip().startswith(f'"block.{NS}.floor_line"'))
    new = [f'  "block.{NS}.{k}": {json.dumps(names[k])},' for k in added]
    lines[at + 1:at + 1] = new
    open(p, 'w').write('\n'.join(lines))


if __name__ == '__main__':
    gen_cold()
    gen_parking()
    gen_steel()
    gen_machines()
    gen_offices()
    gen_pipes()
    gen_containers()
    lang()
    print('level1 world blocks written')
