#!/usr/bin/env python3
"""Level 1 landmark blocks (block/level1/Level1PlaceBlocks): textures, models, blockstates and items, written into
src/main/resources. python3 tools/level1places/gen.py   (then `cube check`, `cube lint project`, scenes.py renders)

Same method and palettes as tools/level1blocks/gen.py (imported): textures drawn by rule from small palettes with
per-texel rolls from fixed seeds.
"""
import os, random, sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'level1blocks'))
from gen import (Tex, NS, T, model, blockstate, item, el, fc, box, facing_state, rot_y, hazard, concrete, block_wall,
                 CON, WALL, YEL, BLK, STEEL, BLUE, ORNG, WOOD)


def gen_hazard_floor():
    # Painted stripes on the floor slab, worn through to concrete where feet go: rare, in small clusters.
    t = Tex()
    hazard(t, 0, 15, seed=400, diag=1)
    r = random.Random(401)
    for _ in range(3):
        cx, cy = r.randrange(16), r.randrange(16)
        for dx, dy in ((0, 0), (1, 0), (0, 1)):
            if r.random() < 0.8:
                t.set((cx + dx) % 16, (cy + dy) % 16, CON[2] if r.random() < 0.6 else CON[3])
    t.save('hazard_floor')
    model('hazard_floor', {'parent': 'minecraft:block/cube_all', 'textures': {'all': T('hazard_floor')}})
    blockstate('hazard_floor', {'variants': {'': [{'model': f'{NS}:block/hazard_floor'}, {'model': f'{NS}:block/hazard_floor', 'y': 180}]}})
    item('hazard_floor')


def gen_sump():
    # The grate: galvanised bars 2 px wide with 2 px gaps (cutout), a solid rim round the edge, a stain of rust.
    G = ['#3b4044', '#4a5055', '#5a6065', '#6a7075', '#7a8085']
    RUST = ['#5c3a22', '#71472a']
    t = Tex()
    r = random.Random(410)
    for y in range(16):
        for x in range(16):
            bar = (x % 4) in (0, 1)
            cross = y in (0, 15, 7, 8)
            if bar or cross:
                v = r.random()
                c = G[2] if v < 0.5 else G[3] if v < 0.8 else G[1] if v < 0.95 else G[4]
                if (x % 4) == 1 and not cross:
                    c = G[1]
                if r.random() < 0.06:
                    c = RUST[r.randrange(2)]
                t.set(x, y, c)
    t.save('sump_grate')
    # the grate plate: 3 px thick at the top of the floor block, open beneath (you look through into the pit)
    model('sump_grate', {'parent': 'minecraft:block/block', 'textures': {'particle': T('sump_grate'), 'g': T('sump_grate')},
                         'elements': [box((0, 13, 0), (16, 16, 16), 'g',
                                          uvs={'north': (0, 0, 16, 3), 'south': (0, 0, 16, 3), 'east': (0, 0, 16, 3), 'west': (0, 0, 16, 3)})]})
    blockstate('sump_grate', {'variants': {'': [{'model': f'{NS}:block/sump_grate'}, {'model': f'{NS}:block/sump_grate', 'y': 90}]}})
    item('sump_grate')

    # the drain at the bottom: a round iron grid over black
    t = Tex(fill='#0e0f10')
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if 6.2 <= d < 7.6:
                t.set(x, y, G[1] if r.random() < 0.7 else G[0])
            elif d < 6.2 and (x % 3 == 0 or y % 3 == 0):
                t.set(x, y, G[0] if r.random() < 0.7 else '#2c3033')
            elif d >= 7.6:
                t.set(x, y, '#2a2b2a' if r.random() < 0.7 else '#33342f')
    t.save('sump_drain')
    model('sump_drain', {'parent': 'minecraft:block/cube_all', 'textures': {'all': T('sump_drain')}})
    blockstate('sump_drain', {'variants': {'': {'model': f'{NS}:block/sump_drain'}}})
    item('sump_drain')

    # the shaft: wet concrete, darker, a green-brown tide line and streaks
    WET = ['#3f3e3a', '#47463f', '#4f4d46', '#57554d', '#605e55']
    for name, seed, line in (('sump_wall', 420, True), ('sump_wall_b', 421, False)):
        t = concrete(WET[2], WET, pits=0.05, flecks=0.03, seed=seed)
        rr = random.Random(seed + 7)
        for x in range(16):
            if rr.random() < 0.3:
                for y in range(rr.randrange(4), rr.randrange(8, 16)):
                    t.set(x, y, WET[1] if rr.random() < 0.7 else '#3d4535')
        if line:
            for x in range(16):
                t.set(x, 4, '#4a4d38' if rr.random() < 0.7 else '#3f4232')
        t.save(name)
        model(name, {'parent': 'minecraft:block/cube_all', 'textures': {'all': T(name)}})
    blockstate('sump_wall', {'variants': {'': [{'model': f'{NS}:block/sump_wall', 'weight': 2}, {'model': f'{NS}:block/sump_wall_b'}]}})
    item('sump_wall')


def grating(seed, solid=False):
    # Open steel grating: a 4 px lattice of 1 px flats, holes cut out (cutout render); or diamond plate (solid).
    r = random.Random(seed)
    t = Tex()
    for y in range(16):
        for x in range(16):
            if solid:
                v = r.random()
                c = STEEL[2] if v < 0.6 else STEEL[3] if v < 0.9 else STEEL[1]
                if (x + y) % 4 == 0 and (x - y) % 8 in (0, 4):
                    c = STEEL[4]
                t.set(x, y, c)
            elif x % 4 == 0 or y % 4 == 0:
                v = r.random()
                t.set(x, y, STEEL[2] if v < 0.55 else STEEL[3] if v < 0.85 else STEEL[1])
    return t


def gen_steel():
    grating(430).save('steel_grating')
    model('steel_grating', {'parent': 'minecraft:block/block', 'textures': {'particle': T('steel_grating'), 'g': T('steel_grating')},
                            'elements': [box((0, 14, 0), (16, 16, 16), 'g',
                                             uvs={'north': (0, 0, 16, 2), 'south': (0, 0, 16, 2), 'east': (0, 0, 16, 2), 'west': (0, 0, 16, 2)})]})
    blockstate('steel_grating', {'variants': {'': {'model': f'{NS}:block/steel_grating'}}})
    item('steel_grating')

    grating(431, solid=True).save('steel_tread')
    grating(434, solid=True).save('steel_grating_solid')
    # stairs: vanilla's shapes over diamond-plate treads, steel stringers
    for v in ('', '_inner', '_outer'):
        model('steel_stairs' + v, {'parent': 'minecraft:block/' + {'': 'stairs', '_inner': 'inner_stairs', '_outer': 'outer_stairs'}[v],
                                   'textures': {'bottom': T('steel_tread'), 'top': T('steel_tread'), 'side': T('control_wall')}})
    stairs = {}
    for facing, fy in (('east', 0), ('south', 90), ('west', 180), ('north', 270)):
        for half in ('bottom', 'top'):
            for shape in ('straight', 'inner_left', 'inner_right', 'outer_left', 'outer_right'):
                m = 'steel_stairs' + ('' if shape == 'straight' else '_inner' if 'inner' in shape else '_outer')
                y = fy
                if shape in ('inner_left', 'outer_left'):
                    y = (y + 270) % 360
                x = 180 if half == 'top' else 0
                if half == 'top' and shape != 'straight':
                    y = (y + 90) % 360
                d = {'model': f'{NS}:block/{m}'}
                if x:
                    d['x'] = x
                if y:
                    d['y'] = y
                if x or y:
                    d['uvlock'] = True
                stairs[f'facing={facing},half={half},shape={shape}'] = d
    blockstate('steel_stairs', {'variants': stairs})
    item('steel_stairs')

    # a square leg, safety yellow, scuffed at the foot
    t = Tex()
    r = random.Random(432)
    for y in range(16):
        for x in range(16):
            v = r.random()
            c = YEL[2] if v < 0.65 else YEL[1] if v < 0.9 else YEL[3]
            if x in (0, 5) or (y > 12 and r.random() < 0.4):
                c = YEL[1] if r.random() < 0.6 else YEL[0]
            t.set(x, y, c)
    t.save('steel_post')
    model('steel_post', {'parent': 'minecraft:block/block', 'textures': {'particle': T('steel_post'), 'p': T('steel_post')},
                         'elements': [box((5, 0, 5), (11, 16, 11), 'p', uvs={'up': (0, 0, 6, 6), 'down': (0, 0, 6, 6),
                                                                              'north': (0, 0, 6, 16), 'south': (0, 0, 6, 16),
                                                                              'east': (0, 0, 6, 16), 'west': (0, 0, 6, 16)})]})
    facing_state('steel_post', 'steel_post')
    item('steel_post')

    # the control room's painted steel siding: pale grey, a vertical rib every 4 px, a rivet line top and bottom
    P = ['#8a8d8c', '#979a99', '#a3a6a4', '#aeb1af', '#bbbebc']
    t = Tex()
    r = random.Random(433)
    for y in range(16):
        for x in range(16):
            v = r.random()
            c = P[2] if v < 0.6 else P[3] if v < 0.85 else P[1]
            if x % 4 == 0:
                c = P[4]
            elif x % 4 == 1:
                c = P[1]
            t.set(x, y, c)
    for x in range(2, 16, 4):
        t.set(x, 1, P[0])
        t.set(x, 14, P[0])
    t.save('control_wall')
    model('control_wall', {'parent': 'minecraft:block/cube_all', 'textures': {'all': T('control_wall')}})
    blockstate('control_wall', {'variants': {'': {'model': f'{NS}:block/control_wall'}}})
    item('control_wall')


def gen_panel():
    # The master panel: a grey steel wall cabinet hung at eye height; a 4x4 field of district lamps and a big throw
    # handle in a slot on the right. Three looks: dead (lamps dark, handle down), ready (one amber lamp, handle down),
    # thrown (all sixteen green, handle up).
    body = ['#4b5153', '#565c5e', '#616769', '#6c7274', '#787e80']
    t = Tex()
    r = random.Random(440)
    for y in range(16):
        for x in range(16):
            v = r.random()
            t.set(x, y, body[2] if v < 0.65 else body[3] if v < 0.9 else body[1])
    t.rect(0, 0, 15, 0, body[4])
    t.rect(0, 15, 15, 15, body[0])
    t.rect(0, 0, 0, 15, body[3])
    t.rect(15, 0, 15, 15, body[1])
    t.rect(1, 1, 12, 12, '#25292a')            # the lamp field's bezel (lamps are elements on it)
    t.rect(1, 13, 12, 14, '#c8c2a8')           # a paper label strip, typed lines
    for x in range(2, 12, 2):
        t.set(x, 14, '#5a5544')
    t.rect(14, 2, 14, 13, '#1a1d1e')           # the handle's slot
    t.save('master_panel')
    for name, col in (('master_lamp_off', ['#3a4640', '#44504a']), ('master_lamp_green', ['#86e47e', '#c2f7b2']),
                      ('master_lamp_amber', ['#e6a83c', '#f7d68a']), ('master_handle', ['#a8302a', '#c4433a'])):
        t = Tex()
        for y in range(16):
            for x in range(16):
                t.set(x, y, col[1] if (x + y) % 5 == 0 else col[0])
        t.save(name)
    tex = {'particle': T('master_panel'), 'b': T('master_panel'), 'off': T('master_lamp_off'), 'on': T('master_lamp_green'),
           'amber': T('master_lamp_amber'), 'h': T('master_handle'), 's': T('steel_post')}

    def panel(lamps, handle_up):
        els = [box((0, 0, 10), (16, 16, 16), 'b', uvs={'north': (0, 0, 16, 16), 'south': (0, 0, 16, 16),
                                                         'east': (0, 0, 6, 16), 'west': (0, 0, 6, 16), 'up': (0, 0, 16, 6), 'down': (0, 0, 16, 6)})]
        # 4x4 lamps, 2 px with 1 px gaps on the bezel (texture x 2.., y 2..); the front is north (-z), so texture x
        # maps to model x = 16 - x
        for i in range(4):
            for j in range(4):
                k = lamps[i * 4 + j]
                x1 = 14 - 3 * j
                y1 = 14 - 3 * i
                els.append(box((x1 - 2, y1 - 2, 9.5), (x1, y1, 10), {'0': 'off', 'g': 'on', 'a': 'amber'}[k], skip=('south',), glow=k != '0'))
        # the handle: a pivot in the slot (texture x 14 -> model x 1..2), an arm down or up, a red grip
        els.append(box((0.5, 7, 8.5), (2.5, 9, 10), 's'))
        y0, y1 = (3.5, 8) if not handle_up else (8, 12.5)
        els.append(box((1, y0, 8), (2, y1, 9), 'h'))
        gy = 2 if not handle_up else 12.5
        els.append(box((0.5, gy, 7), (2.5, gy + 1.5, 9), 'h'))
        return {'parent': 'minecraft:block/block', 'textures': tex, 'elements': els}

    model('master_panel_dead', panel('0' * 16, False))
    model('master_panel_ready', panel('a' + '0' * 15, False))
    model('master_panel_thrown', panel('g' * 16, True))
    rot = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    v = {}
    for d, ry in rot.items():
        for lit in ('false', 'true'):
            for thrown in ('false', 'true'):
                m = 'master_panel_thrown' if thrown == 'true' else 'master_panel_ready' if lit == 'true' else 'master_panel_dead'
                e = {'model': f'{NS}:block/{m}'}
                if ry:
                    e['y'] = ry
                v[f'facing={d},lit={lit},thrown={thrown}'] = e
    blockstate('master_panel', {'variants': v})
    item('master_panel', f'{NS}:block/master_panel_ready')


def gen_express():
    # Brushed steel doors: fine horizontal grain, a frame edge on the outer leaves, the meeting seam in the middle part.
    S = ['#7d8386', '#888e91', '#93999c', '#9ea4a7', '#aab0b3']
    for part in range(3):
        for top in (False, True):
            t = Tex()
            r = random.Random(450 + part * 2 + top)
            for y in range(16):
                row = r.random()
                for x in range(16):
                    v = r.random()
                    c = S[2] if v < 0.6 else S[3] if v < 0.85 else S[1]
                    if row < 0.15:
                        c = S[3]
                    t.set(x, y, c)
            if part == 0:
                t.rect(0, 0, 1, 15, S[0])
            if part == 2:
                t.rect(14, 0, 15, 15, S[0])
            if part == 1:
                t.rect(7, 0, 8, 15, '#3f4447')
                t.rect(6, 0, 6, 15, S[4])
            if top:
                t.rect(0, 0, 15, 0, S[0])
            else:
                t.rect(0, 15, 15, 15, '#4e5457')
            name = f'express_door_{part}{"_top" if top else ""}'
            t.save(name)
            model(name, {'parent': 'minecraft:block/block', 'textures': {'particle': T(name), 'd': T(name), 'e': T('control_wall')},
                         'elements': [box((0, 0, 13), (16, 16, 16), 'd', uvs={'east': ('e', 0, 0, 3, 16), 'west': ('e', 0, 0, 3, 16),
                                                                               'up': ('e', 0, 0, 16, 3), 'down': ('e', 0, 0, 16, 3)})]})
    model('express_door_open', {'parent': 'minecraft:block/block', 'textures': {'particle': T('express_door_1')}, 'elements': []})
    rot = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    v = {}
    for d, ry in rot.items():
        for part in range(3):
            for top in ('false', 'true'):
                for op in ('false', 'true'):
                    m = 'express_door_open' if op == 'true' else f'express_door_{part}{"_top" if top == "true" else ""}'
                    e = {'model': f'{NS}:block/{m}'}
                    if ry:
                        e['y'] = ry
                    v[f'facing={d},open={op},part={part},top={top}'] = e
    blockstate('express_door', {'variants': v})
    item('express_door', f'{NS}:block/express_door_1')
    # the call button: the freight lift's, on a brushed plate
    v = {}
    for d, ry in rot.items():
        for p in ('true', 'false'):
            e = {'model': f'{NS}:block/lift_call_{"on" if p == "true" else "off"}'}
            if ry:
                e['y'] = ry
            v[f'facing={d},powered={p}'] = e
    blockstate('express_call', {'variants': v})
    item('express_call', f'{NS}:block/lift_call_off')


def gen_fallen_rack():
    # A rack section gone over at 45 degrees: the wire deck, an orange beam across it, blue uprights on one variant.
    # Built rising toward north (-z) and rotated about the block's middle on x.
    tex = {'particle': T('rack_upright'), 'up': T('rack_upright'), 'beam': T('rack_beam'), 'deck': T('rack_deck')}
    rot = {'angle': 45, 'axis': 'x', 'origin': [8, 8, 8], 'rescale': True}

    def flat(e):
        e['rotation'] = rot
        return e
    deck = flat(box((0, 7.5, 0), (16, 8, 16), 'deck', uvs={'north': (0, 0, 16, 0.5), 'south': (0, 0, 16, 0.5),
                                                          'east': (0, 0, 16, 0.5), 'west': (0, 0, 16, 0.5)}))
    beam1 = flat(box((0, 8, 6.5), (16, 9.5, 8), 'beam', uvs={'north': (0, 0, 16, 1.5), 'south': (0, 0, 16, 1.5), 'up': (0, 0, 16, 1.5),
                                                             'down': (0, 0, 16, 1.5), 'east': (0, 0, 1.5, 1.5), 'west': (0, 0, 1.5, 1.5)}))
    ups = [flat(box((x0, 8, 0), (x0 + 1.5, 9.5, 16), 'up', uvs={'up': (0, 0, 1.5, 16), 'down': (0, 0, 1.5, 16), 'east': (0, 0, 16, 1.5),
                                                               'west': (0, 0, 16, 1.5), 'north': (0, 0, 1.5, 1.5), 'south': (0, 0, 1.5, 1.5)}))
           for x0 in (0, 14.5)]
    model('fallen_rack', {'parent': 'minecraft:block/block', 'textures': tex, 'elements': [deck, beam1]})
    model('fallen_rack_post', {'parent': 'minecraft:block/block', 'textures': tex, 'elements': [deck, beam1] + ups})
    rotf = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    v = {}
    for d, ry in rotf.items():
        a = {'model': f'{NS}:block/fallen_rack', 'weight': 2}
        b = {'model': f'{NS}:block/fallen_rack_post'}
        if ry:
            a['y'] = ry
            b['y'] = ry
        v[f'facing={d}'] = [a, b]
    blockstate('fallen_rack', {'variants': v})
    item('fallen_rack', f'{NS}:block/fallen_rack_post')


def gen_radio():
    # A portable radio: black plastic case, a round speaker grille, a tuning strip with a red needle, a chrome handle.
    t = Tex()
    r = random.Random(460)
    K = ['#16171a', '#1e2024', '#272a2f', '#30343a']
    for y in range(16):
        for x in range(16):
            v = r.random()
            t.set(x, y, K[1] if v < 0.7 else K[2] if v < 0.95 else K[0])
    # front (u 0..10, v 0..7): grille left, dial right
    for y in range(1, 6):
        for x in range(1, 6):
            if ((x - 3) ** 2 + (y - 3) ** 2) <= 5.5:
                t.set(x, y, K[3] if (x + y) % 2 == 0 else K[0])
    t.rect(6, 2, 9, 3, '#c9c0a0')
    t.set(8, 2, '#b83a2a')
    t.set(8, 3, '#b83a2a')
    t.set(7, 5, '#9a9ea3')
    t.set(9, 5, '#9a9ea3')
    t.rect(0, 10, 15, 10, '#a3a8ad')   # chrome for the handle
    t.rect(0, 11, 15, 11, '#7b8085')
    t.save('radio')
    els = [box((3, 0, 6), (13, 7, 10), 'r', uvs={'north': (0, 0, 10, 7), 'south': (0, 8, 10, 15), 'east': (11, 0, 15, 7),
                                                  'west': (11, 0, 15, 7), 'up': (0, 8, 10, 12), 'down': (0, 8, 10, 12)}),
           box((4, 7, 7.5), (5, 9, 8.5), 'c'),
           box((11, 7, 7.5), (12, 9, 8.5), 'c'),
           box((4, 9, 7.5), (12, 10, 8.5), 'c'),
           box((12, 7, 9), (12.5, 13, 9.5), 'c')]
    model('radio', {'parent': 'minecraft:block/block', 'textures': {'particle': T('radio'), 'r': T('radio'), 'c': T('steel_grating_solid')},
                    'elements': els})
    facing_state('radio', 'radio')
    item('radio')


def gen_trailer():
    # A trailer's white aluminium side: vertical ribs, a rivet row, road grime toward the bottom.
    A = ['#a9aca9', '#b7bab6', '#c4c7c3', '#cfd2ce', '#dadcd8']
    t = Tex()
    r = random.Random(470)
    for y in range(16):
        for x in range(16):
            v = r.random()
            c = A[2] if v < 0.6 else A[3] if v < 0.88 else A[1]
            if x % 8 == 0:
                c = A[4]
            elif x % 8 == 1:
                c = A[1]
            if y > 11 and r.random() < (y - 11) * 0.12:
                c = '#9c9a90' if r.random() < 0.6 else '#8e8b80'
            t.set(x, y, c)
    for x in range(3, 16, 4):
        t.set(x, 2, A[0])
    t.save('trailer_wall')
    model('trailer_wall', {'parent': 'minecraft:block/cube_all', 'textures': {'all': T('trailer_wall')}})
    blockstate('trailer_wall', {'variants': {'': {'model': f'{NS}:block/trailer_wall'}}})
    item('trailer_wall')
    # the trailer floor: dark oiled hardwood boards with a steel strip every other board
    t = Tex()
    r = random.Random(471)
    H = ['#4a3420', '#553c25', '#61452b', '#6d4e31']
    for y in range(16):
        for x in range(16):
            v = r.random()
            c = H[1] if v < 0.5 else H[2] if v < 0.85 else H[0]
            if x % 4 == 3:
                c = H[0]
            t.set(x, y, c)
    for x in (7, 15):
        for y in range(16):
            t.set(x, y, STEEL[2] if y % 4 else STEEL[4])
    t.save('trailer_floor')
    model('trailer_floor', {'parent': 'minecraft:block/cube_all', 'textures': {'all': T('trailer_floor')}})
    blockstate('trailer_floor', {'variants': {'': {'model': f'{NS}:block/trailer_floor'}}})
    item('trailer_floor')
    # dock bumper: black rubber, a bolt each corner, scuffed face
    t = Tex()
    r = random.Random(472)
    R = ['#141414', '#1b1b1b', '#232323', '#2c2c2c']
    for y in range(16):
        for x in range(16):
            v = r.random()
            t.set(x, y, R[1] if v < 0.65 else R[2] if v < 0.9 else R[3])
    for x, y in ((1, 1), (10, 1), (1, 10), (10, 10)):
        t.set(x, y, '#5a5e60')
    t.save('dock_bumper')
    model('dock_bumper', {'parent': 'minecraft:block/block', 'textures': {'particle': T('dock_bumper'), 'r': T('dock_bumper')},
                          'elements': [box((2, 0, 10), (14, 12, 16), 'r', uvs={'north': (0, 0, 12, 12), 'south': (0, 0, 12, 12),
                                                                                'east': (0, 0, 6, 12), 'west': (0, 0, 6, 12),
                                                                                'up': (0, 0, 12, 6), 'down': (0, 0, 12, 6)})]})
    facing_state('dock_bumper', 'dock_bumper')
    item('dock_bumper')
    # the engine under the trailer floor: never seen; looks like the slab it sits in
    blockstate('truck_engine', {'variants': {'': {'model': f'{NS}:block/concrete_floor'}}})


if __name__ == '__main__':
    gen_hazard_floor()
    gen_sump()
    gen_steel()
    gen_panel()
    gen_express()
    gen_fallen_rack()
    gen_radio()
    gen_trailer()
    print('level1 landmark blocks written')
