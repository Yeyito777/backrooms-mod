#!/usr/bin/env python3
"""Level 1's details, furnishings and items (the things lane): every texture, model, blockstate and item file.
python3 tools/level1things/gen.py   (then `cube check`, and the renders in scenes.py)

Reuses tools/level1blocks/gen.py's helpers and palettes, so the new things share the warehouse's look. Item sprites
are 16x16, drawn from character grids with a same-hue dark outline and light from the top left.
"""
import importlib.util
import json
import os
import random
import shutil

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location('l1b', os.path.join(HERE, '..', 'level1blocks', 'gen.py'))
L = importlib.util.module_from_spec(spec)
spec.loader.exec_module(L)

Tex, box, el, fc, model, blockstate, item, T, NS, ROOT = L.Tex, L.box, L.el, L.fc, L.model, L.blockstate, L.item, L.T, L.NS, L.ROOT
CON, STEEL, YEL, BLK, WOOD, CARD, ORNG = L.CON, L.STEEL, L.YEL, L.BLK, L.WOOD, L.CARD, L.ORNG
ITEMTEX = os.path.join(ROOT, NS, 'textures', 'item')

RED = ['#6e1612', '#8c1f18', '#a82a1f', '#c43a2a', '#d9553f']
WHITE = ['#a9aba6', '#bfc1bb', '#d2d3ce', '#e2e3de', '#eeefea']
SIDING = ['#9fa29c', '#b3b5ae', '#c4c6bf', '#d1d3cc']
RUBBER = ['#1b1c1d', '#242527', '#2d2f31', '#37393b']
COPPER = ['#6b3a1c', '#8a4d25', '#a8622f', '#c27a3c', '#d9964e']
TAN = ['#6e4c2a', '#8a6236', '#a47a45', '#bb9157', '#cfa76b']


def facing_state(name, mdl_of, props=()):
    """variants over facing (models face north) and the extra props: mdl_of(dict of prop values) -> model name."""
    import itertools
    rot = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    keys = [p for p, _ in props]
    out = {}
    for d, r in rot.items():
        for combo in itertools.product(*[v for _, v in props]):
            vals = dict(zip(keys, combo))
            k = ','.join([f'facing={d}'] + [f'{a}={b}' for a, b in vals.items()])
            v = {'model': f'{NS}:block/{mdl_of(vals)}'}
            if r:
                v['y'] = r
            out[k] = v
    blockstate(name, {'variants': out})


def blk(name, tex, els, parent='minecraft:block/block', **kw):
    d = {'parent': parent, 'textures': dict(tex, particle=tex.get('particle', list(tex.values())[0])), 'elements': els}
    d.update(kw)
    model(name, d)


def noisy(pal, seed, w=16, h=16, weights=(0.15, 0.7, 0.15), mid=1):
    r = random.Random(seed)
    t = Tex(w, h)
    for y in range(h):
        for x in range(w):
            v = r.random()
            t.set(x, y, pal[mid - 1] if v < weights[0] else pal[mid] if v < weights[0] + weights[1] else pal[mid + 1])
    return t


# ---------------------------------------------------------------- item sprites

def sprite(name, rows, pal):
    t = Tex()
    t.rows(0, 0, rows, pal)
    p = os.path.join(ITEMTEX, name + '.png')
    os.makedirs(os.path.dirname(p), exist_ok=True)
    t.img.save(p)


def flat_item(name, tex=None):
    L.write(os.path.join(ROOT, NS, 'models', 'item', name + '.json'),
            {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{tex or name}'}})


def handheld_item(name, tex=None):
    L.write(os.path.join(ROOT, NS, 'models', 'item', name + '.json'),
            {'parent': 'minecraft:item/handheld', 'textures': {'layer0': f'{NS}:item/{tex or name}'}})


def item_def(name, model_obj):
    L.write(os.path.join(ROOT, NS, 'items', name + '.json'), {'model': model_obj})


def M(m):
    return {'type': 'minecraft:model', 'model': m}


def gen_items():
    # Wire spool: a copper coil wound on a dark plastic reel, side on.
    sprite('wire_spool', [
        '                ',
        '   oooooooooo   ',
        '   oKKKKKKKKo   ',
        '   ooooooooooo  ',
        '    oCcCcCcCo   ',
        '    ocLcLcLco   ',
        '    oCcCcCcCo   ',
        '    ocCcCcCco   ',
        '    oCcCcCcCo   ',
        '    ocLcLcLco   ',
        '    oCcCcCcCo   ',
        '   ooooooooooo  ',
        '   oKKKKKKKKo   ',
        '   oooooooooo c ',
        '             cc ',
        '                '], {'o': RUBBER[0], 'K': RUBBER[2], 'C': COPPER[2], 'c': COPPER[1], 'L': COPPER[4], ' ': None})
    flat_item('wire_spool'); item_def('wire_spool', M(f'{NS}:item/wire_spool'))
    # Work gloves: two tan leather gloves, a yellow knit cuff on each, overlapping.
    sprite('work_gloves', [
        '      o o       ',
        '     oLoLo o    ',
        '     oLoLooLo   ',
        '   o oMoMoMMo   ',
        '  oLooMMMMMMo   ',
        '  oMMoMMMMMMoo o',
        '   oMMMMMMMoLoLo',
        '    oMMMMMDoMoMo',
        '    oYYYYYoMMMo ',
        '    oYyYyYooMMo ',
        '    oooooooMMDo ',
        '       oMMMMDo  ',
        '       oYYYYYo  ',
        '       oYyYyYo  ',
        '       ooooooo  ',
        '                '], {'o': TAN[0], 'L': TAN[4], 'M': TAN[3], 'D': TAN[1], 'Y': YEL[2], 'y': YEL[1], ' ': None})
    flat_item('work_gloves'); item_def('work_gloves', M(f'{NS}:item/work_gloves'))
    # Road flare: a red paper tube with a black striker cap; lit, the end burns white-hot.
    for lit in (False, True):
        tip = {'W': '#fff3d6', 'F': '#ffb347', 'R': '#ff5a2a'} if lit else {'W': BLK[2], 'F': BLK[1], 'R': BLK[0]}
        sprite('road_flare' + ('_lit' if lit else ''), [
            '            WF  ' if lit else '                ',
            '           FWWF ' if lit else '                ',
            '          oRWFo ' if lit else '          ooo   ',
            '         oRRFo  ' if lit else '         oRRRo  ',
            '        oLHHo   ' if lit else '        oRRRo   ',
            '       oLHHo    ',
            '      oLHHo     ',
            '     oLHHo      ',
            '    oLHHo       ',
            '   oLHHo        ',
            '  oLHHo         ',
            '  oHHo          ',
            '  ooo           ',
            '                ',
            '                ',
            '                '], dict({'o': RED[0], 'L': RED[4], 'H': RED[2], ' ': None}, **tip))
        flat_item('road_flare' + ('_lit' if lit else ''))
    item_def('road_flare', {'type': 'minecraft:condition', 'property': 'minecraft:has_component', 'component': f'{NS}:lit',
                            'on_true': M(f'{NS}:item/road_flare_lit'), 'on_false': M(f'{NS}:item/road_flare')})
    # Multimeter: a yellow-cased meter, grey readout, a dial, red and black leads.
    sprite('multimeter', [
        '   oooooooooo   ',
        '   oYYYYYYYYo   ',
        '   oYgggggGYo   ',
        '   oYgdgdgGYo   ',
        '   oYgggggGYo   ',
        '   oYYYYYYYYo   ',
        '   oYYkkkkYYo   ',
        '   oYkKKKKkYo   ',
        '   oYkKwKKkYo   ',
        '   oYYkkkkYYo   ',
        '   oYrYYYYbYo   ',
        '   oooRoooBoo   ',
        '      R   B     ',
        '     R     B    ',
        '    RR     BB   ',
        '                '], {'o': YEL[0], 'Y': YEL[2], 'g': '#8d9a86', 'G': '#a8b5a0', 'd': '#3a4236', 'k': BLK[0], 'K': BLK[2],
                              'w': WHITE[3], 'r': RED[3], 'b': BLK[1], 'R': RED[2], 'B': BLK[1], ' ': None})
    flat_item('multimeter'); item_def('multimeter', M(f'{NS}:item/multimeter'))
    # Jumper cables: a red and a black lead in loops, copper jaw clamps.
    sprite('jumper_cables', [
        '                ',
        ' cc          kk ',
        ' cRc        kBk ',
        '  RR       BB   ',
        '   RRRR  BBBB   ',
        '  R   RRBB   B  ',
        ' R    BRR     B ',
        ' R   B  RR    B ',
        ' R   B   R    B ',
        '  R   B  R   B  ',
        '   RR  BB RRB   ',
        '     RR  BBRR   ',
        '       RRBB  R  ',
        '            cRc ',
        '             cc ',
        '                '], {'R': RED[2], 'B': BLK[1], 'c': COPPER[3], 'k': COPPER[2], ' ': None})
    flat_item('jumper_cables'); item_def('jumper_cables', M(f'{NS}:item/jumper_cables'))
    # Bolt cutters: long steel arms, red grips, short heavy jaws at the top right.
    sprite('bolt_cutters', [
        '            oo  ',
        '           oSSo ',
        '          oSLSo ',
        '          oSSo  ',
        '         oSoSo  ',
        '        oSo oo  ',
        '       oSo oSo  ',
        '      oSo oSo   ',
        '     oSo oSo    ',
        '    oRo oSo     ',
        '   oRRooRo      ',
        '  oRRo oRRo     ',
        ' oRRo oRRo      ',
        ' oRo  oRo       ',
        ' oo   oo        ',
        '                '], {'o': STEEL[0], 'S': STEEL[3], 'L': STEEL[5], 'R': RED[2], ' ': None})
    handheld_item('bolt_cutters'); item_def('bolt_cutters', M(f'{NS}:item/bolt_cutters'))
    # Master fuse: a big ceramic cartridge with brass knife-blade ends and a red band.
    sprite('master_fuse', [
        '                ',
        '       bb       ',
        '      bBBb      ',
        '      bBBb      ',
        '     oooooo     ',
        '     oWWWHo     ',
        '     oWWWHo     ',
        '     oRRRro     ',
        '     oRRRro     ',
        '     oWWWHo     ',
        '     oWWWHo     ',
        '     oooooo     ',
        '      bBBb      ',
        '      bBBb      ',
        '       bb       ',
        '                '], {'o': WHITE[0], 'W': WHITE[4], 'H': WHITE[2], 'R': RED[3], 'r': RED[1], 'b': '#8a6a1c', 'B': '#c9a43a', ' ': None})
    flat_item('master_fuse'); item_def('master_fuse', M(f'{NS}:item/master_fuse'))
    # Work light: a yellow lamp head on a black tripod.
    sprite('work_light', [
        '                ',
        '   oooooooooo   ',
        '   oYYYYYYYYo   ',
        '   oYwwwwwwYo   ',
        '   oYwWWWWwYo   ',
        '   oYwWWWWwYo   ',
        '   oYwwwwwwYo   ',
        '   oooooooooo   ',
        '       kk       ',
        '       kk       ',
        '      kkkk      ',
        '     k kk k     ',
        '    k  kk  k    ',
        '   k   kk   k   ',
        '  kk   kk   kk  ',
        '                '], {'o': YEL[0], 'Y': YEL[2], 'w': '#c9c3a8', 'W': '#f3efd8', 'k': BLK[1], ' ': None})
    flat_item('work_light'); item_def('work_light', M(f'{NS}:item/work_light'))


# ---------------------------------------------------------------- blocks

def gen_work_light():
    t = noisy(YEL, 300, mid=2, weights=(0.15, 0.8, 0.05)); t.rect(0, 0, 15, 0, YEL[3]); t.rect(0, 15, 15, 15, YEL[0]); t.save('work_light_case')
    t = Tex(fill='#d6d0b4'); t.rect(1, 1, 14, 14, '#ece7cf'); t.rect(3, 3, 12, 12, '#f8f5e6')
    for x in range(1, 15, 3):
        t.rect(x, 1, x, 14, '#c9c3a8')
    t.save('work_light_lens_on')
    t = Tex(fill='#5d5a4c'); t.rect(1, 1, 14, 14, '#6c6957')
    for x in range(1, 15, 3):
        t.rect(x, 1, x, 14, '#54513f')
    t.save('work_light_lens_off')
    t = Tex(fill=BLK[1]); t.rect(0, 0, 0, 15, BLK[2]); t.save('work_light_leg')
    tex = {'case': T('work_light_case'), 'leg': T('work_light_leg'), 'on': T('work_light_lens_on'), 'off': T('work_light_lens_off')}
    for lit in (False, True):
        lens = 'on' if lit else 'off'
        blk(f'work_light_{"on" if lit else "off"}', tex, [
            # tripod: a centre post and three splayed feet
            box((7.5, 0, 7.5), (8.5, 7, 8.5), 'leg'),
            box((4, 0, 7.5), (12, 1, 8.5), 'leg'), box((7.5, 0, 9), (8.5, 1, 13), 'leg'),
            box((7, 6, 7), (9, 7, 9), 'leg'),
            # lamp head: a box, lens on the north face
            box((4, 7, 6), (12, 12, 10), 'case', uvs={'north': (lens, 2, 2, 10, 7)}, glow=False),
        ] + ([el((4.5, 7.5, 5.99), (11.5, 11.5, 5.99), {'north': fc('on', (3, 3, 10, 7))}, light_emission=15)] if lit else []))
    facing_state('work_light', lambda v: 'work_light_on' if v['lit'] == 'true' else 'work_light_off',
                 [('lit', ['false', 'true']), ('charge', [str(i) for i in range(9)])])


def mesh(t, x0, y0, x1, y1, c, step=3):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            if (x - x0) % step == 0 or (y - y0) % step == 0:
                t.set(x, y, c)


def gen_tool_cage():
    # A steel locker: frame and back panel, mesh door and sides you can see tools through, a brass padlock.
    t = noisy(STEEL, 310, mid=2); t.rect(0, 0, 15, 0, STEEL[4]); t.rect(0, 0, 0, 15, STEEL[3]); t.rect(15, 0, 15, 15, STEEL[1]); t.rect(0, 15, 15, 15, STEEL[0])
    t.save('tool_cage_frame')
    t = Tex(); mesh(t, 0, 0, 15, 15, STEEL[2]); t.rect(0, 0, 15, 0, STEEL[4]); t.rect(0, 15, 15, 15, STEEL[1]); t.rect(0, 0, 0, 15, STEEL[3]); t.rect(15, 0, 15, 15, STEEL[1])
    t.save('tool_cage_mesh')
    t = noisy(STEEL, 311, mid=1); t.save('tool_cage_back')
    t = Tex(fill='#c9a43a'); t.rect(0, 0, 3, 0, '#e0bf5a'); t.rect(0, 3, 3, 3, '#8a6a1c'); t.rect(1, 4, 2, 5, STEEL[4]); t.save('tool_cage_lock')
    # what's inside: a red toolbox and a coil
    t = Tex(fill=RED[2]); t.rect(0, 0, 15, 1, RED[3]); t.rect(0, 6, 15, 6, RED[0]); t.rect(6, 2, 9, 3, BLK[1]); t.save('tool_cage_toolbox')
    tex = {'frame': T('tool_cage_frame'), 'mesh': T('tool_cage_mesh'), 'back': T('tool_cage_back'), 'lock': T('tool_cage_lock'),
           'box': T('tool_cage_toolbox'), 'coil': T('work_light_leg')}
    shell = [
        box((1, 0, 4), (15, 1, 16), 'frame'),
        box((1, 15, 4), (15, 16, 16), 'frame'),
        box((1, 1, 15), (15, 15, 16), 'back', skip=('south',)),
        box((1, 1, 4), (2, 15, 5), 'frame'), box((14, 1, 4), (15, 15, 5), 'frame'),
        el((1, 1, 5), (1, 15, 15), {'west': fc('mesh', (1, 1, 11, 15)), 'east': fc('mesh', (1, 1, 11, 15))}),
        el((15, 1, 5), (15, 15, 15), {'west': fc('mesh', (1, 1, 11, 15)), 'east': fc('mesh', (1, 1, 11, 15))}),
        el((2, 1, 4.5), (14, 15, 4.5), {'north': fc('mesh', (2, 1, 14, 15)), 'south': fc('mesh', (2, 1, 14, 15))}),
        # contents: a toolbox on the shelf floor, a box on top
        box((3, 1, 8), (11, 5, 13), 'box', uvs={d: (0, 0, 8, 4) for d in ('north', 'south', 'east', 'west', 'up', 'down')}),
        box((5, 8, 9), (13, 9, 14), 'frame'),
        box((6, 9, 10), (11, 12, 13), 'box', uvs={d: (0, 0, 5, 3) for d in ('north', 'south', 'east', 'west', 'up', 'down')}),
    ]
    blk('tool_cage', tex, shell)
    blk('tool_cage_locked', tex, shell + [
        box((12, 7, 3), (14, 10, 4), 'lock', uvs={d: (0, 0, 2, 3) for d in ('north', 'south', 'east', 'west', 'up', 'down')}),
        box((12.5, 10, 3.25), (13.5, 11, 3.75), 'frame'),
    ])
    facing_state('tool_cage', lambda v: 'tool_cage_locked' if v['locked'] == 'true' else 'tool_cage', [('locked', ['false', 'true'])])
    L.item('tool_cage', f'{NS}:block/tool_cage_locked')


def gen_cabinets():
    # Extinguisher cabinet: red steel box, a glass door over a red extinguisher.
    t = noisy(RED, 320, mid=2); t.rect(0, 0, 15, 0, RED[4]); t.rect(0, 15, 15, 15, RED[0]); t.save('extinguisher_cabinet_side')
    t = Tex(fill=RED[2])
    t.rect(1, 1, 14, 14, RED[1])
    t.rect(2, 2, 13, 13, '#3c4447')  # glass, dark
    t.rect(6, 3, 9, 3, BLK[1]); t.rect(5, 4, 10, 12, RED[3]); t.rect(5, 4, 5, 12, RED[4]); t.rect(10, 4, 10, 12, RED[1])
    t.rect(6, 6, 9, 8, '#e6e2d6'); t.set(3, 3, '#8c979b'); t.set(4, 4, '#8c979b'); t.set(12, 10, '#6f7a7e')
    t.save('extinguisher_cabinet_front')
    tex = {'side': T('extinguisher_cabinet_side'), 'front': T('extinguisher_cabinet_front')}
    blk('extinguisher_cabinet', tex, [box((3, 1, 11), (13, 15, 16), 'side', uvs={'north': ('front', 3, 1, 13, 15)})])
    facing_state('extinguisher_cabinet', lambda v: 'extinguisher_cabinet')
    L.item('extinguisher_cabinet')
    # First-aid station: white enamel box, a green cross.
    t = noisy(WHITE, 330, mid=3); t.rect(0, 0, 15, 0, WHITE[4]); t.rect(0, 15, 15, 15, WHITE[1]); t.save('first_aid_station_side')
    t = noisy(WHITE, 331, mid=3)
    t.rect(1, 1, 14, 1, WHITE[4]); t.rect(1, 14, 14, 14, WHITE[1])
    g = ['#1f6b3a', '#2a8a4b']
    t.rect(6, 3, 9, 12, g[1]); t.rect(3, 6, 12, 9, g[1]); t.rect(6, 12, 9, 12, g[0]); t.rect(12, 6, 12, 9, g[0])
    t.rect(11, 13, 13, 13, STEEL[2])
    t.save('first_aid_station_front')
    tex = {'side': T('first_aid_station_side'), 'front': T('first_aid_station_front')}
    blk('first_aid_station', tex, [box((2, 2, 12), (14, 14, 16), 'side', uvs={'north': ('front', 2, 2, 14, 14)})])
    facing_state('first_aid_station', lambda v: 'first_aid_station')
    L.item('first_aid_station')


def gen_vending():
    # A red drinks machine: the upper half a lit window of bottles in rows, the lower half the buttons and the tray.
    t = noisy(RED, 340, mid=2); t.rect(0, 0, 0, 15, RED[3]); t.rect(15, 0, 15, 15, RED[1]); t.save('vending_machine_side')
    t = noisy(RED, 341, mid=2); t.save('vending_machine_top')
    for lit in (False, True):
        sfx = '_lit' if lit else ''
        w = ['#cfe3e6', '#e8f4f2'] if lit else ['#2b3336', '#353f42']
        b = [('#3a8fd0', '#62b0ea'), ('#d24b3a', '#ee7a5e'), ('#e0c13a', '#f4dc6a'), ('#4aa860', '#78cf8c')] if lit else \
            [('#1e3343', '#27445a'), ('#432420', '#563028'), ('#4a4220', '#5a5128'), ('#22392a', '#2c4a36')]
        t = Tex(fill=RED[2])
        t.rect(1, 1, 11, 15, w[0])
        for row in range(4):
            y = 2 + row * 4
            t.rect(1, y + 2, 11, y + 2, '#9aa4a6' if lit else '#1c2224')
            for col in range(5):
                x = 2 + col * 2
                c = b[(row + col) % 4]
                t.rect(x, y, x, y + 1, c[0]); t.set(x, y, c[1])
        t.rect(13, 2, 14, 15, RED[1]); t.rect(12, 0, 12, 15, RED[3])
        t.save('vending_machine_upper' + sfx)
        t = Tex(fill=RED[2])
        t.rect(13, 0, 14, 7, RED[1]); t.rect(12, 0, 12, 15, RED[3])
        for i in range(4):
            t.rect(13, 1 + i * 2, 14, 1 + i * 2, '#f4dc6a' if lit else '#4a4220')
        t.rect(13, 9, 14, 10, '#1d1d1d')  # coin slot
        t.rect(1, 0, 11, 1, w[0] if lit else w[1])
        t.rect(2, 10, 10, 13, BLK[0]); t.rect(2, 10, 10, 10, BLK[2])  # tray
        t.rect(1, 3, 11, 7, RED[3]); t.rect(2, 4, 10, 6, RED[4])  # brand panel
        t.save('vending_machine_lower' + sfx)
    tex = {'side': T('vending_machine_side'), 'top': T('vending_machine_top')}
    for half in ('lower', 'upper'):
        for lit in (False, True):
            sfx = '_lit' if lit else ''
            tx = dict(tex, front=T(f'vending_machine_{half}{sfx}'))
            els = [box((0, 0, 2), (16, 16, 16), 'side', uvs={'north': ('front', 0, 0, 16, 16), 'up': ('top', 0, 2, 16, 16),
                                                              'down': ('top', 0, 0, 16, 14)},
                       skip=('up',) if half == 'lower' else ('down',))]
            if lit:
                # the window's face glows, the rest doesn't
                els.append(el((1, 0 if half == 'lower' else 0, 1.99), (12, 2 if half == 'lower' else 15, 1.99),
                              {'north': fc('front', (4, 14 if half == 'lower' else 1, 15, 16))}, light_emission=12))
            blk(f'vending_machine_{half}{sfx}', tx, els)
    facing_state('vending_machine', lambda v: f'vending_machine_{v["half"]}{"_lit" if v["lit"] == "true" else ""}',
                 [('half', ['lower', 'upper']), ('lit', ['false', 'true']), ('stock', [str(i) for i in range(5)])])
    model('vending_machine_item', {'parent': 'minecraft:block/block', 'textures': {'particle': T('vending_machine_side'),
          'side': T('vending_machine_side'), 'top': T('vending_machine_top'), 'front': T('vending_machine_upper_lit')},
          'elements': [box((0, 0, 2), (16, 16, 16), 'side', uvs={'north': ('front', 0, 0, 16, 16), 'up': ('top', 0, 2, 16, 16)})],
          'display': {'gui': {'rotation': [30, 225, 0], 'scale': [0.625, 0.625, 0.625]}}})
    L.item('vending_machine', f'{NS}:block/vending_machine_item')


def gen_conveyor():
    # Steel side rails, a black rubber belt on rollers; running, the belt's cleats slide along (animated texture).
    t = noisy(STEEL, 350, mid=2); t.rect(0, 0, 15, 0, STEEL[4]); t.rect(0, 15, 15, 15, STEEL[0])
    for x in (2, 13):
        t.set(x, 3, STEEL[0])
    t.save('conveyor_rail')
    for running in (False, True):
        frames = 4 if running else 1
        t = Tex(16, 16 * frames)
        for f in range(frames):
            for y in range(16):
                for x in range(16):
                    yy = (y + f * 4) % 16
                    c = RUBBER[2] if yy % 8 in (0,) else RUBBER[1] if (x + yy * 3) % 7 == 0 else RUBBER[3] if yy % 8 == 1 else RUBBER[2] if x % 5 == 0 else RUBBER[1]
                    t.set(x, y + f * 16, c)
        name = 'conveyor_belt' + ('_running' if running else '')
        p = os.path.join(L.TEX, name + '.png')
        t.img.save(p)
        if running:
            with open(p + '.mcmeta', 'w') as fh:
                json.dump({'animation': {'frametime': 2}}, fh)
        elif os.path.exists(p + '.mcmeta'):
            os.remove(p + '.mcmeta')
    t = Tex(fill=STEEL[1]); t.rect(0, 0, 15, 0, STEEL[3]); t.save('conveyor_leg')
    for running in (False, True):
        tex = {'rail': T('conveyor_rail'), 'belt': T('conveyor_belt' + ('_running' if running else '')), 'leg': T('conveyor_leg')}
        blk('conveyor' + ('_running' if running else ''), tex, [
            box((0, 6, 0), (2, 10, 16), 'rail'), box((14, 6, 0), (16, 10, 16), 'rail'),
            el((2, 8.5, 0), (14, 8.5, 16), {'up': fc('belt', (2, 0, 14, 16)), 'down': fc('leg', (2, 0, 14, 16))}),
            box((0.5, 0, 1), (1.5, 6, 2), 'leg'), box((14.5, 0, 1), (15.5, 6, 2), 'leg'),
            box((0.5, 0, 14), (1.5, 6, 15), 'leg'), box((14.5, 0, 14), (15.5, 6, 15), 'leg'),
            box((1.5, 1, 1.25), (14.5, 2, 1.75), 'leg'), box((1.5, 1, 14.25), (14.5, 2, 14.75), 'leg'),
        ])
    # belt models run along z (north is 'facing north'): the belt moves toward the facing.
    facing_state('conveyor', lambda v: 'conveyor_running' if v['running'] == 'true' else 'conveyor', [('running', ['false', 'true'])])
    L.item('conveyor')


def gen_generator():
    # An orange tube frame round a black engine and a red fuel tank, two small wheels, a pull-cord handle.
    t = noisy(ORNG, 360, mid=2); t.rect(0, 0, 15, 0, ORNG[3]); t.save('generator_frame')
    t = noisy(RUBBER, 361, mid=1); t.rect(0, 0, 15, 0, RUBBER[3])
    for y in range(2, 16, 3):
        t.rect(0, y, 15, y, RUBBER[0])  # cooling fins
    t.save('generator_engine')
    t = noisy(RED, 362, mid=2); t.rect(0, 0, 15, 0, RED[4]); t.rect(5, 1, 9, 2, BLK[1]); t.save('generator_tank')
    t = Tex(fill=RUBBER[1]); t.rect(1, 1, 2, 2, STEEL[3]); t.save('generator_wheel')
    t = Tex(fill='#1d2a1d'); t.rect(1, 1, 2, 2, '#6fe07a'); t.save('generator_lamp_on')
    t = Tex(fill='#1d2a1d'); t.rect(1, 1, 2, 2, '#2c4a2c'); t.save('generator_lamp_off')
    for running in (False, True):
        tex = {'frame': T('generator_frame'), 'engine': T('generator_engine'), 'tank': T('generator_tank'), 'wheel': T('generator_wheel'),
               'lamp': T('generator_lamp_on' if running else 'generator_lamp_off')}
        lamp = box((10, 6, 3.5), (12, 8, 4), 'lamp', uvs={d: (0, 0, 2, 2) for d in ('north', 'south', 'east', 'west', 'up', 'down')})
        if running:
            lamp['light_emission'] = 15
        blk('portable_generator' + ('_running' if running else ''), tex, [
            box((2, 2, 4), (14, 8, 12), 'engine'),
            box((3, 8, 5), (13, 11, 11), 'tank'),
            box((1, 1, 3), (2, 12, 4), 'frame'), box((14, 1, 3), (15, 12, 4), 'frame'),
            box((1, 1, 12), (2, 12, 13), 'frame'), box((14, 1, 12), (15, 12, 13), 'frame'),
            box((1, 11, 3), (15, 12, 4), 'frame'), box((1, 11, 12), (15, 12, 13), 'frame'),
            box((1, 1, 4), (2, 2, 12), 'frame'), box((14, 1, 4), (15, 2, 12), 'frame'),
            box((0, 0, 9), (1, 3, 12), 'wheel', uvs={d: (0, 0, 3, 3) for d in ('north', 'south', 'east', 'west', 'up', 'down')}),
            box((15, 0, 9), (16, 3, 12), 'wheel', uvs={d: (0, 0, 3, 3) for d in ('north', 'south', 'east', 'west', 'up', 'down')}),
            box((3, 4, 3.5), (5, 6, 4), 'frame'), lamp,
        ])
    facing_state('portable_generator', lambda v: 'portable_generator_running' if v['running'] == 'true' else 'portable_generator',
                 [('running', ['false', 'true']), ('fuel', [str(i) for i in range(5)])])
    L.item('portable_generator')


def part_state(name, models):
    facing_state(name, lambda v: models[int(v['part'])], [('part', [str(i) for i in range(4)])])


def gen_forklift():
    # A dead yellow forklift, 1 wide x 2 long x 2 high. part 0: forks and the mast's foot (front, facing north);
    # 1: the mast's top; 2: the body (seat, engine cover, wheels) behind; 3: the overhead guard over the seat.
    t = noisy(YEL, 370, mid=2); t.rect(0, 0, 15, 0, YEL[3]); t.rect(0, 15, 15, 15, YEL[0])
    r = random.Random(371)
    for _ in range(6):
        t.set(r.randrange(16), r.randrange(16), '#7a5a1a')  # chipped paint
    t.save('forklift_body')
    t = noisy(BLK, 372, mid=1); t.save('forklift_dark')
    t = noisy(STEEL, 373, mid=1); t.rect(0, 0, 15, 0, STEEL[3]); t.save('forklift_steel')
    t = Tex(fill=RUBBER[1]); t.rect(0, 0, 15, 0, RUBBER[3]); t.rect(5, 5, 10, 10, STEEL[2]); t.rect(6, 6, 9, 9, STEEL[3]); t.save('forklift_wheel')
    t = Tex(fill='#2a2a2a'); t.rect(0, 0, 15, 2, '#3a3a3a'); t.save('forklift_seat')
    tex = {'body': T('forklift_body'), 'dark': T('forklift_dark'), 'steel': T('forklift_steel'), 'wheel': T('forklift_wheel'),
           'seat': T('forklift_seat')}
    W = {d: (0, 0, 16, 16) for d in ('north', 'south', 'up', 'down')}
    wheel = lambda x0, z0, s: box((x0, 0, z0), (x0 + 2, s, z0 + s), 'wheel', uvs=dict(W, east=(0, 0, 16, 16), west=(0, 0, 16, 16)))
    blk('forklift_forks', tex, [
        box((3, 0.5, 0), (5, 1.5, 12), 'steel'), box((11, 0.5, 0), (13, 1.5, 12), 'steel'),
        box((2, 0, 12), (14, 6, 13), 'steel'),
        box((2, 0, 13), (4, 16, 15), 'dark'), box((12, 0, 13), (14, 16, 15), 'dark'),
        box((4, 2, 13.5), (12, 3, 14.5), 'steel'), box((4, 10, 13.5), (12, 11, 14.5), 'steel'),
        wheel(0.5, 11, 5), wheel(13.5, 11, 5),
    ])
    blk('forklift_mast', tex, [
        box((2, 0, 13), (4, 14, 15), 'dark'), box((12, 0, 13), (14, 14, 15), 'dark'),
        box((2, 13, 13), (14, 14, 15), 'dark'), box((7, 4, 14), (9, 13, 15), 'steel'),
    ])
    blk('forklift_body', tex, [
        box((1, 2, 0), (15, 9, 16), 'body'),
        box((4, 9, 3), (12, 10, 9), 'seat'), box((4, 10, 8), (12, 15, 9), 'seat'),
        box((2, 9, 10), (14, 14, 16), 'body'),  # counterweight hood
        box((6, 9, 0), (10, 12, 2), 'dark'), box((7.5, 12, 1), (8.5, 14, 2), 'dark'),  # dash, steering column
        wheel(0, 1, 5), wheel(14, 1, 5), wheel(0, 10, 5), wheel(14, 10, 5),
        box((1, 0.5, 0), (15, 2, 16), 'dark'),
    ])
    blk('forklift_guard', tex, [
        box((1, 0, 0), (2, 3, 1), 'dark'), box((14, 0, 0), (15, 3, 1), 'dark'),
        box((1, 0, 15), (2, 3, 16), 'dark'), box((14, 0, 15), (15, 3, 16), 'dark'),
        box((1, 3, 0), (15, 4, 1), 'dark'), box((1, 3, 15), (15, 4, 16), 'dark'),
        box((1, 3, 1), (2, 4, 15), 'dark'), box((14, 3, 1), (15, 4, 15), 'dark'),
        box((2, 3.5, 4), (14, 4, 5), 'dark'), box((2, 3.5, 8), (14, 4, 9), 'dark'), box((2, 3.5, 12), (14, 4, 13), 'dark'),
    ])
    part_state('forklift', ['forklift_forks', 'forklift_mast', 'forklift_body', 'forklift_guard'])
    L.item('forklift', f'{NS}:block/forklift_body')


def gen_scissor_lift():
    # part 0: the yellow chassis on wheels; 1: a scissor stage (crossed arms, climbable); 2: the deck with its rails.
    t = noisy(ORNG, 380, mid=2); t.rect(0, 0, 15, 0, ORNG[3]); t.save('scissor_lift_chassis')
    L.hazard(t, 12, 15, seed=381); t.save('scissor_lift_chassis_side')
    # two crossed arms, 3 px thick: dark steel with a lit top edge, a pin where they cross
    t = Tex()
    for i in range(16):
        for w in range(3):
            y1, y2 = i + w - 1, 15 - i + w - 1
            if 0 <= y1 < 16: t.set(i, y1, STEEL[4] if w == 0 else STEEL[1])
            if 0 <= y2 < 16: t.set(i, y2, STEEL[3] if w == 0 else STEEL[0])
    t.rect(7, 7, 8, 8, BLK[2])
    t.save('scissor_lift_arms')
    t = Tex()
    for x in range(16):
        for y in range(16):
            if x % 4 == 0 or y % 4 == 0:
                t.set(x, y, STEEL[3] if y % 4 == 0 else STEEL[2])
    t.save('scissor_lift_deck')
    tex = {'chassis': T('scissor_lift_chassis'), 'side': T('scissor_lift_chassis_side'), 'arms': T('scissor_lift_arms'),
           'deck': T('scissor_lift_deck'), 'rail': T('generator_frame'), 'wheel': T('forklift_wheel')}
    blk('scissor_lift_base', tex, [
        box((0, 2, 0), (16, 8, 16), 'chassis', uvs={'north': ('side', 0, 8, 16, 14), 'south': ('side', 0, 8, 16, 14),
                                                     'east': ('side', 0, 8, 16, 14), 'west': ('side', 0, 8, 16, 14)}),
        box((-0.5, 0, 2), (1, 4, 6), 'wheel', uvs={d: (0, 0, 4, 4) for d in ('north', 'south', 'east', 'west', 'up', 'down')}),
        box((15, 0, 2), (16.5, 4, 6), 'wheel', uvs={d: (0, 0, 4, 4) for d in ('north', 'south', 'east', 'west', 'up', 'down')}),
        box((-0.5, 0, 10), (1, 4, 14), 'wheel', uvs={d: (0, 0, 4, 4) for d in ('north', 'south', 'east', 'west', 'up', 'down')}),
        box((15, 0, 10), (16.5, 4, 14), 'wheel', uvs={d: (0, 0, 4, 4) for d in ('north', 'south', 'east', 'west', 'up', 'down')}),
    ])
    blk('scissor_lift_arms', tex, [
        el((1.5, 0, 0), (1.5, 16, 16), {'east': fc('arms', (0, 0, 16, 16)), 'west': fc('arms', (0, 0, 16, 16))}),
        el((14.5, 0, 0), (14.5, 16, 16), {'east': fc('arms', (0, 0, 16, 16)), 'west': fc('arms', (0, 0, 16, 16))}),
        box((1.5, 7.5, 7.5), (14.5, 8.5, 8.5), 'rail'),
    ])
    blk('scissor_lift_deck', tex, [
        box((0, 0, 0), (16, 2, 16), 'rail', uvs={'up': ('deck', 0, 0, 16, 16), 'down': ('deck', 0, 0, 16, 16)}),
        box((0, 2, 0), (1, 14, 1), 'rail'), box((15, 2, 0), (16, 14, 1), 'rail'), box((0, 2, 15), (1, 14, 16), 'rail'),
        box((15, 2, 15), (16, 14, 16), 'rail'),
        box((0, 13, 0), (16, 14, 1), 'rail'), box((0, 13, 15), (16, 14, 16), 'rail'), box((0, 13, 1), (1, 14, 15), 'rail'),
        box((15, 13, 1), (16, 14, 15), 'rail'),
        box((0, 7, 0), (16, 8, 1), 'rail'), box((0, 7, 15), (16, 8, 16), 'rail'), box((0, 7, 1), (1, 8, 15), 'rail'),
        box((15, 7, 1), (16, 8, 15), 'rail'),
    ])
    part_state('scissor_lift', ['scissor_lift_base', 'scissor_lift_arms', 'scissor_lift_deck', 'scissor_lift_deck'])
    L.item('scissor_lift', f'{NS}:block/scissor_lift_base')


def gen_small_props():
    # Pallet jack: two low forks, a red pump body and a T-handle leaning back.
    tex = {'red': T('extinguisher_cabinet_side'), 'steel': T('forklift_steel'), 'wheel': T('forklift_wheel'), 'dark': T('forklift_dark')}
    blk('pallet_jack', tex, [
        box((2, 0.5, 0), (5, 2.5, 12), 'steel'), box((11, 0.5, 0), (14, 2.5, 12), 'steel'),
        box((2, 0.5, 12), (14, 3, 14), 'steel'),
        box((5, 1, 12.5), (11, 6, 15.5), 'red'),
        box((7.5, 6, 14), (8.5, 15, 15), 'dark', rotation={'angle': -22.5, 'axis': 'x', 'origin': [8, 6, 14.5]}),
        box((5, 14, 14), (11, 15, 15), 'dark', rotation={'angle': -22.5, 'axis': 'x', 'origin': [8, 6, 14.5]}),
    ])
    part_state('pallet_jack', ['pallet_jack'] * 4)
    L.item('pallet_jack')
    # Cardboard heap: flattened boxes slumped in a low pile.
    cards = []
    for i, name in enumerate(['cardboard_flat_a', 'cardboard_flat_b']):
        t = noisy(L.CARD, 390 + i, mid=2, weights=(0.2, 0.7, 0.1))
        for y in range(0, 16, 5):
            t.rect(0, y, 15, y, L.CARD[0])  # fold creases
        t.rect(6 + i, 0, 7 + i, 15, '#c8b899')  # tape
        t.save(name)
        cards.append(name)
    tex = {'a': T('cardboard_flat_a'), 'b': T('cardboard_flat_b')}
    blk('cardboard_heap', tex, [
        box((0, 0, 1), (14, 2, 15), 'a'),
        box((2, 2, 0), (16, 4, 12), 'b', rotation={'angle': 22.5, 'axis': 'y', 'origin': [8, 2, 8]}),
        box((1, 4, 3), (12, 6, 14), 'a', rotation={'angle': -22.5, 'axis': 'y', 'origin': [8, 4, 8]}),
        box((5, 6, 5), (13, 7, 11), 'b'),
    ])
    rot = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    blockstate('cardboard_heap', {'variants': {f'facing={d},part={p}': ({'model': f'{NS}:block/cardboard_heap', 'y': r} if r else
                                                                         {'model': f'{NS}:block/cardboard_heap'})
                                               for d, r in rot.items() for p in range(4)}})
    L.item('cardboard_heap')


def gen_floor_things():
    # Oil stain: a black slick on the warehouse concrete, a faint dull sheen, drips leading off.
    t = L.concrete(CON[3], CON[1:], pits=0.04, flecks=0.02, seed=400)
    slick = ['      aaaa      ', '    aabbbbaa    ', '   abbccccbba   ', '  abcccddcccba  ', '  abccdddddcba  ',
             ' abccddeddccba  ', ' abccdddddccba  ', '  abccddddcbba  ', '  aabcccccbba   ', '   aabbbbbaa  a ',
             '     aaaaa   aa ', '              a ']
    t.rows(0, 2, slick, {'a': '#55534d', 'b': '#3f3e3a', 'c': '#2e2d2a', 'd': '#252422', 'e': '#3c3d40', ' ': None})
    t.save('oil_stain')
    t2 = L.concrete(CON[3], CON[1:], pits=0.04, flecks=0.02, seed=401)
    t2.rows(2, 3, ['  aaa      ', ' abbba  aa ', 'abcccba abba', 'abcdcba  aa ', ' abcba     ', '  aba      ', '   a       '],
            {'a': '#55534d', 'b': '#3f3e3a', 'c': '#2e2d2a', 'd': '#252422', ' ': None})
    t2.save('oil_stain_small')
    for n in ('oil_stain', 'oil_stain_small'):
        model(n, {'parent': 'minecraft:block/cube_all', 'textures': {'all': T('concrete_floor')}, 'elements': None} if False else
              {'parent': 'minecraft:block/cube_bottom_top', 'textures': {'top': T(n), 'side': T('concrete_floor'), 'bottom': T('concrete_floor')}})
    blockstate('oil_stain', {'variants': {'': [{'model': f'{NS}:block/{n}', 'y': y} for n in ('oil_stain', 'oil_stain_small')
                                               for y in (0, 90, 180, 270)]}})
    L.item('oil_stain')
    # Floor drain: a round cast-iron grate sunk in the concrete, a dark ring of damp round it.
    t = L.concrete(CON[3], CON[1:], pits=0.04, flecks=0.02, seed=410)
    ring = ['    aaaaaaaa    ', '   abbbbbbbba   ', '  abcccccccccba ', ' abcdcdcdcdcdcba', ' abccccccccccba ', ' abcdcdcdcdcdcba',
            ' abccccccccccba ', ' abcdcdcdcdcdcba', ' abccccccccccba ', ' abcdcdcdcdcdcba', '  abcccccccccba ', '   abbbbbbbba   ',
            '    aaaaaaaa    ']
    t.rows(0, 1, ring, {'a': CON[1], 'b': '#4a4c4e', 'c': '#35373a', 'd': '#121314', ' ': None})
    t.save('floor_drain')
    model('floor_drain', {'parent': 'minecraft:block/cube_bottom_top', 'textures': {'top': T('floor_drain'), 'side': T('concrete_floor'),
                                                                                       'bottom': T('concrete_floor')}})
    blockstate('floor_drain', {'variants': {'': {'model': f'{NS}:block/floor_drain'}}})
    L.item('floor_drain')


def gen_trailer():
    # A site office trailer: white ribbed steel siding, a window with blinds, a flat roof, a steel door.
    t = Tex()
    r = random.Random(420)
    for y in range(16):
        for x in range(16):
            k = x % 4
            c = SIDING[3] if k == 0 else SIDING[2] if k in (1, 2) else SIDING[1]
            if r.random() < 0.05:
                c = SIDING[1]
            t.set(x, y, c)
    for x, y in [(3, 12), (4, 13), (11, 4)]:
        t.set(x, y, '#8a7a5a')  # rust specks
    t.save('trailer_siding')
    t = Tex()
    for y in range(16):
        for x in range(16):
            t.set(x, y, SIDING[2])
    t.rect(1, 2, 14, 13, WHITE[0]); t.rect(2, 3, 13, 12, '#2c3134')
    for y in range(3, 13, 2):
        t.rect(2, y, 13, y, '#9a9c94')  # blinds behind the glass
    t.set(3, 4, '#c5d0d4'); t.set(4, 5, '#c5d0d4')
    t.save('trailer_window')
    t = noisy(WHITE, 421, mid=1)
    t.save('trailer_roof')
    tex = {'all': T('trailer_siding')}
    for n in ('trailer_siding', 'trailer_window'):
        # siding ribs run up; the model's north/south faces carry them, side faces show plain edge
        model(n, {'parent': 'minecraft:block/cube', 'textures': {'particle': T('trailer_siding'), 'north': T(n), 'south': T(n),
                                                                 'east': T(n), 'west': T(n), 'up': T('trailer_roof'), 'down': T('trailer_roof')}})
        blockstate(n, {'variants': {'axis=x': {'model': f'{NS}:block/{n}'}, 'axis=z': {'model': f'{NS}:block/{n}', 'y': 90}}})
        L.item(n)
    model('trailer_roof', {'parent': 'minecraft:block/cube_all', 'textures': {'all': T('trailer_roof')}})
    blockstate('trailer_roof', {'variants': {'': {'model': f'{NS}:block/trailer_roof'}}})
    L.item('trailer_roof')
    # Door: white steel, a small wired window up top, a lever handle.
    t = Tex(fill=WHITE[2]); t.rect(0, 0, 0, 15, WHITE[3]); t.rect(15, 0, 15, 15, WHITE[0]); t.rect(0, 15, 15, 15, WHITE[0])
    t.rect(12, 1, 13, 2, STEEL[1]); t.rect(11, 1, 11, 1, STEEL[2])
    t.save('trailer_door_bottom')
    t = Tex(fill=WHITE[2]); t.rect(0, 0, 0, 15, WHITE[3]); t.rect(15, 0, 15, 15, WHITE[0]); t.rect(0, 0, 15, 0, WHITE[3])
    t.rect(4, 3, 11, 10, '#2c3134'); mesh(t, 4, 3, 11, 10, '#5a6266', step=3); t.rect(3, 2, 12, 2, WHITE[0]); t.rect(3, 11, 12, 11, WHITE[4])
    t.save('trailer_door_top')
    src = os.path.join(ROOT, NS, 'blockstates', 'locked_door.json')
    with open(src) as f:
        bs = json.load(f)
    blockstate('trailer_door', json.loads(json.dumps(bs).replace('locked_door', 'trailer_door')))
    for half in ('bottom', 'top'):
        for hinge in ('left', 'right'):
            for op in ('', '_open'):
                model(f'trailer_door_{half}_{hinge}{op}', {'parent': f'minecraft:block/door_{half}_{hinge}{op}',
                                                           'textures': {'bottom': T('trailer_door_bottom'), 'top': T('trailer_door_top')}})
    t = Tex()
    t.rows(0, 0, [
        '    oooooooo    ', '    oWWWWWWo    ', '    oWgggWWo    ', '    oWgmgWWo    ', '    oWgggWWo    ', '    oWWWWWWo    ',
        '    oWWWWWWo    ', '    oWWWWWWo    ', '    oWWWWhWo    ', '    oWWWWWWo    ', '    oWWWWWWo    ', '    oWWWWWWo    ',
        '    oWWWWWWo    ', '    oWWWWWWo    ', '    oWWWWWWo    ', '    oooooooo    '],
        {'o': WHITE[0], 'W': WHITE[2], 'g': '#2c3134', 'm': '#5a6266', 'h': STEEL[1], ' ': None})
    t.img.save(os.path.join(ITEMTEX, 'trailer_door.png'))
    flat_item('trailer_door'); item_def('trailer_door', M(f'{NS}:item/trailer_door'))


if __name__ == '__main__':
    gen_items()
    gen_work_light()
    gen_tool_cage()
    gen_cabinets()
    gen_vending()
    gen_conveyor()
    gen_generator()
    gen_forklift()
    gen_scissor_lift()
    gen_small_props()
    gen_floor_things()
    gen_trailer()
    print('level1 things written')
