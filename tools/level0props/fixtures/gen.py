#!/usr/bin/env python3
"""Level 0 fixtures (crt_computer, electrical_outlet, air_vent, exit_sign, locked_door): writes every texture, model,
blockstate and item file of the lane into src/main/resources. Pixel art is drawn from the char maps below, one char
per texel, so each face can be read and edited here. python3 tools/level0props/fixtures/gen.py"""
import json, os
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..', '..', 'src', 'main', 'resources', 'assets'))
NS = 'backrooms'
TEX = os.path.join(ROOT, NS, 'textures')
MOD = os.path.join(ROOT, NS, 'models')


def hexc(h):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def sheet(w=16, h=16):
    return Image.new('RGBA', (w, h), (0, 0, 0, 0))


def paint(img, x0, y0, rows, pal):
    """Paints a char map at (x0, y0); ' ' leaves the texel as it is."""
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != ' ':
                img.putpixel((x0 + x, y0 + y), hexc(pal[c]) if pal[c] else (0, 0, 0, 0))


def save(img, name, kind='block', mcmeta=None):
    p = os.path.join(TEX, kind, name + '.png')
    os.makedirs(os.path.dirname(p), exist_ok=True)
    img.save(p)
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


def item(name, model_id):
    write(os.path.join(ROOT, NS, 'items', name + '.json'), {'model': {'type': 'minecraft:model', 'model': model_id}})


def flat_item(name, texture):
    write(os.path.join(MOD, 'item', name + '.json'), {'parent': 'minecraft:item/generated', 'textures': {'layer0': texture}})
    item(name, f'{NS}:item/{name}')


def T(n):
    return f'{NS}:block/{n}'


def el(frm, to, faces, **kw):
    e = {'from': list(frm), 'to': list(to), 'faces': faces}
    e.update(kw)
    return e


def f(tex, uv, **kw):
    d = {'texture': '#' + tex, 'uv': list(uv)}
    d.update(kw)
    return d


def box_faces(tex, frm, to, origin, skip=(), cull=None, over=None):
    """All six faces of a box, each mapped to the region of the sheet starting at origin (u0, v0), sized like the face
    (16 px per block). over = {dir: (tex, uv)} replaces single faces."""
    x0, y0, z0 = frm
    x1, y1, z1 = to
    w, h, d = x1 - x0, y1 - y0, z1 - z0
    u, v = origin
    size = {'north': (w, h), 'south': (w, h), 'east': (d, h), 'west': (d, h), 'up': (w, d), 'down': (w, d)}
    out = {}
    for k, (a, b) in size.items():
        if k in skip:
            continue
        if over and k in over:
            t, uv = over[k]
            out[k] = f(t, uv)
        else:
            out[k] = f(tex, (u, v, u + a, v + b))
        if cull and k in cull:
            out[k]['cullface'] = k
    return out


# ---------------------------------------------------------------- crt_computer
# Yellowed 90s beige plastic: one ramp for the whole machine.
BEIGE = {'0': '#4d4536', '1': '#7b715a', '2': '#9c9175', '3': '#b4a888', '4': '#c4b897', '5': '#d0c5a5', '6': '#dbd1b2',
         'g': '#4f9a49', 'G': '#2e3b2c', 'r': '#a64a3a', '.': None}


def crt_textures():
    # body: generic sides, tops and backs. A 1 px light rim on top-left edges, a dark one at the bottom-right of each
    # panel, otherwise flat plastic with a couple of faint mould lines.
    body = sheet()
    rows = []
    for y in range(16):
        r = ''
        for x in range(16):
            c = '4'
            if y in (5, 11) and 2 <= x <= 13:
                c = '3'      # faint panel seams
            if (x * 7 + y * 3) % 23 == 0:
                c = '5'
            r += c
        rows.append(r)
    paint(body, 0, 0, rows, BEIGE)
    # vent slots for the monitor's tube housing top (region 8,6 8x4) and the case back 14x4 at (0,12): a fan grille,
    # the power socket and the card slots
    paint(body, 8, 6, ['44444444', '42424244', '42424244', '44444444'], BEIGE)
    paint(body, 0, 12, ['44444444444444', '41414144212124', '41414144212124', '43333333333333'], BEIGE)
    save(body, 'crt_computer_body')

    front = sheet()
    # case front 14x4 at (0,0): 5.25" bay with its latch, 3.5" floppy slot + eject button, power switch, LEDs
    paint(front, 0, 0, [
        '66666666666666',
        '53333354222556',
        '52000254311g54',
        '22222222222222',
    ], BEIGE)
    # keyboard top 12x4 at (0,4): key rows, darker gaps; spacebar on the front row
    paint(front, 0, 4, [
        '322222222223',
        '565656565653',
        '656565656563',
        '355666666553',
    ], BEIGE)
    # keyboard front/back/sides 12x1 at (0,8)
    paint(front, 0, 8, ['333333333333'], BEIGE)
    # monitor bezel 12x10 at (0,9)-(12,19) does not fit; it lives on its own sheet
    paint(front, 0, 9, ['2222222222222222'], BEIGE)
    # swivel base 8x5 (top) and its sides at (0,10)
    paint(front, 0, 10, ['33333333', '32222223', '32222223', '32222223', '33333333'], BEIGE)
    save(front, 'crt_computer_front')

    for lit, led in ((False, 'G'), (True, 'g')):
        bez = sheet()
        # 12x10 bezel at (0,0): screen opening (x1..10, y1..7) left as '.' (covered by the glass element), chin with
        # a brand badge, power button and the LED
        paint(bez, 0, 0, [
            '666666666665',
            '6..........3',
            '6..........3',
            '6..........3',
            '6..........3',
            '6..........3',
            '6..........3',
            '6..........3',
            '5422444443' + led + '3',
            '533333333332',
        ], {**BEIGE, '.': '#2a2f2b'})
        # inner reveal around the glass, 1 px strips at (0,11): top/left lighter, bottom/right darker
        paint(bez, 0, 11, ['3333333333', '2222222222'], BEIGE)
        paint(bez, 15, 0, ['2'] * 7, BEIGE)
        save(bez, 'crt_computer_bezel' + ('_on' if lit else ''))


SCREEN_OFF = {'k': '#1b211d', 'd': '#232a25', 'm': '#2c342e', 'h': '#3e4740', 'e': '#151916'}
PHOSPHOR = {'b': '#0b1f10', 'B': '#1a5229', 'd': '#22703a', 't': '#3fbf56', 'T': '#93f28c'}


def screen_off():
    img = sheet()
    paint(img, 0, 0, [
        'edddddddde',
        'dhhmddddkd',
        'dhmddddddk',
        'dmdddddddk',
        'ddddddddkk',
        'dddddddkkk',
        'ekkkkkkkke',
    ], SCREEN_OFF)
    save(img, 'crt_screen_off')


def screen_frames(base_rows, cursors):
    """base 10x7 rows; cursors: list of (x, y, on) -> one frame each"""
    frames = []
    for c in cursors:
        rows = [list(r) for r in base_rows[c[3] if len(c) > 3 else 0]]
        x, y, on = c[0], c[1], c[2]
        if on:
            rows[y][x] = 'T'
        frames.append([''.join(r) for r in rows])
    return frames


def anim_sheet(name, frames, schedule):
    img = sheet(16, 16 * len(frames))
    for i, rows in enumerate(frames):
        # fill the unused part of each 16x16 frame with the background so the sheet is uniform
        paint(img, 0, 16 * i, ['b' * 16] * 16, PHOSPHOR)
        paint(img, 0, 16 * i, rows, PHOSPHOR)
    save(img, name, mcmeta={'animation': {'frametime': 1, 'frames': [{'index': i, 'time': t} for i, t in schedule]}})


def crt_screens():
    # Text is one row of 1 px "words" every other row (adjacent lines melt into blobs at this size).
    # a: DOS prompt, cursor blinking at the prompt with an irregular rhythm
    a = ['bbbbbbbbbb',
         'btdtbttdtb',
         'bbbbbbbbbb',
         'bttbtdtbbb',
         'bbbbbbbbbb',
         'bdtdbbbbbb',
         'bbbbbbbbbb']
    fa = screen_frames([a], [(5, 5, True), (5, 5, False)])
    anim_sheet('crt_screen_a', fa, [(0, 11), (1, 9), (0, 12), (1, 8), (0, 10), (1, 11), (0, 30), (1, 9)])
    # b: a listing that scrolls a line now and then, cursor on the last line
    lines = ['btdttbtdbb', 'bttdbttttb', 'bdtbtttbbb', 'btttdbtdtb', 'bttbtdbbbb']
    blank = 'bbbbbbbbbb'

    def page(k):
        return [blank, lines[k % 5], blank, lines[(k + 1) % 5], blank, 'bdtdbbbbbb', blank]
    fb = screen_frames([page(0), page(1), page(2)], [(5, 5, True, 0), (5, 5, False, 0), (5, 5, True, 1), (5, 5, False, 1),
                                                    (5, 5, True, 2), (5, 5, False, 2)])
    anim_sheet('crt_screen_b', fb, [(0, 10), (1, 10), (0, 10), (1, 13), (2, 3), (3, 9), (2, 10), (3, 10), (4, 2),
                                    (5, 11), (4, 10), (5, 12), (4, 10), (5, 9)])

    # c: a menu: title bar, three items, the highlight bar steps down and back
    def menu(sel):
        rows = ['dddddddddd', blank, 'bttdtbbbbb', blank, 'btdttbbbbb', blank, 'bttbtdbbbb']
        r = rows[sel]
        rows[sel] = ''.join('B' if ch == 'b' and i < 9 else ('T' if ch in 'td' else ch) for i, ch in enumerate(r))
        return rows
    fc = screen_frames([menu(2), menu(4), menu(6)], [(0, 0, False, 0), (0, 0, False, 1), (0, 0, False, 2)])
    anim_sheet('crt_screen_c', fc, [(0, 47), (1, 23), (2, 61), (1, 17), (0, 83), (1, 31)])


def crt_models():
    bez = 'bezel'
    # the monitor: bezel box (front face drawn on the bezel sheet), glass, tube housing, swivel base
    elements = [
        # keyboard
        el((2, 0, 0), (14, 1, 4), {
            'up': f('front', (0, 4, 12, 8)), 'north': f('front', (0, 8, 12, 9)), 'south': f('front', (0, 8, 12, 9)),
            'west': f('front', (0, 8, 4, 9)), 'east': f('front', (0, 8, 4, 9)), 'down': f('body', (0, 0, 12, 4), cullface='down')}),
        # case
        el((1, 0, 5), (15, 4, 15), {
            'north': f('front', (0, 0, 14, 4)), 'up': f('body', (1, 1, 15, 11)), 'south': f('body', (0, 12, 14, 16)),
            'west': f('body', (0, 0, 10, 4)), 'east': f('body', (2, 1, 12, 5)), 'down': f('body', (1, 1, 15, 11), cullface='down')}),
        # swivel base
        el((4, 4, 6), (12, 5, 11), {
            'up': f('front', (0, 10, 8, 15)), 'north': f('front', (0, 9, 8, 10)), 'south': f('front', (0, 9, 8, 10)),
            'west': f('front', (0, 9, 5, 10)), 'east': f('front', (0, 9, 5, 10))}),
        # bezel box: its front is the bezel frame; the opening is covered by the glass element
        el((2, 5, 6), (14, 15, 11), {
            'north': f(bez, (0, 0, 12, 10)), 'up': f('body', (2, 0, 14, 5)), 'west': f('body', (5, 2, 10, 12)),
            'east': f('body', (1, 1, 6, 11)), 'down': f('body', (0, 0, 12, 5)), 'south': f('body', (2, 2, 14, 12))}),
        # tube housing (the deep back of the CRT)
        el((4, 6, 11), (12, 14, 15), {
            'up': f('body', (8, 6, 16, 10)), 'west': f('body', (0, 1, 4, 9)), 'east': f('body', (12, 2, 16, 10)),
            'south': f('body', (4, 2, 12, 10)), 'down': f('body', (0, 6, 8, 10))}),
    ]
    # glass, bulging half a pixel out of the opening; the screen sheet holds the 10x7 picture at (0,0)
    glass_box = ((3, 7, 5.5), (13, 14, 6))
    reveal = {'up': f(bez, (0, 11, 10, 11.5)), 'down': f(bez, (0, 12, 10, 12.5)),
              'west': f(bez, (15, 0, 15.5, 7)), 'east': f(bez, (15, 0, 15.5, 7))}
    base = {'parent': 'minecraft:block/block', 'ambientocclusion': True}

    def full(name, screen_tex, lit):
        glass = el(*glass_box, {'north': f('screen', (0, 0, 10, 7)), **reveal})
        if lit:
            glass['light_emission'] = 15
        model(name, {**base, 'textures': {
            'particle': T('crt_computer_body'), 'body': T('crt_computer_body'), 'front': T('crt_computer_front'),
            'bezel': T('crt_computer_bezel_on' if lit else 'crt_computer_bezel'), 'screen': T(screen_tex)},
            'elements': elements + [glass]})

    full('crt_computer', 'crt_screen_off', False)
    for v in 'abc':
        full(f'crt_computer_on_{v}', f'crt_screen_{v}', True)
    rot = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    variants = {}
    for d, y in rot.items():
        variants[f'facing={d},lit=false'] = {'model': T('crt_computer'), **({'y': y} if y else {})}
        variants[f'facing={d},lit=true'] = [{'model': T(f'crt_computer_on_{v}'), **({'y': y} if y else {}), 'weight': w}
                                            for v, w in (('a', 3), ('b', 2), ('c', 2))]
    blockstate('crt_computer', {'variants': variants})
    item('crt_computer', T('crt_computer'))


# ---------------------------------------------------------------- electrical_outlet
IVORY = {'0': '#5e5646', '1': '#8d8572', '2': '#b1a88f', '3': '#cdc4aa', '4': '#dbd3bb', '5': '#e8e1cb', 's': '#9b968a',
         'S': '#c4bfb2', '.': None}


def outlet():
    img = sheet()
    # 5x9 plate face at (0,0): two receptacles (two slots over a ground hole) and the centre screw
    paint(img, 0, 0, [
        '55554',
        '50504',
        '50503',
        '54143',
        '44S43',
        '50504',
        '50503',
        '54143',
        '43332',
    ], IVORY)
    # plate edges at (8,0): 1 px strips
    paint(img, 8, 0, ['33333', '22222'], IVORY)
    paint(img, 14, 0, ['3', '3', '3', '3', '3', '3', '3', '3', '3'], IVORY)
    save(img, 'electrical_outlet')
    model('electrical_outlet', {'parent': 'minecraft:block/block', 'textures': {'particle': T('electrical_outlet'), 'p': T('electrical_outlet')},
        'elements': [el((5.5, 4, 15), (10.5, 13, 16), {
            'north': f('p', (0, 0, 5, 9)), 'up': f('p', (8, 0, 13, 1)), 'down': f('p', (8, 1, 13, 2)),
            'west': f('p', (14, 0, 15, 9)), 'east': f('p', (14, 0, 15, 9)), 'south': f('p', (0, 0, 5, 9), cullface='south')})]})
    rot = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    blockstate('electrical_outlet', {'variants': {f'facing={d}': {'model': T('electrical_outlet'), **({'y': y} if y else {})}
                                                  for d, y in rot.items()}})
    spr = sheet()
    paint(spr, 4, 1, [
        '12222221',
        '25555542',
        '25055042',
        '25055042',
        '25411442',
        '24444442',
        '244Ss442',
        '24444442',
        '25055042',
        '25055042',
        '25411442',
        '24444432',
        '12222221',
    ], IVORY)
    save(spr, 'electrical_outlet', 'item')
    flat_item('electrical_outlet', f'{NS}:item/electrical_outlet')


# ---------------------------------------------------------------- air_vent
VENT = {'0': '#4a463c', '1': '#6c675a', '2': '#a8a28f', '3': '#c4bea9', '4': '#d6d1bf', '5': '#e2ddcb', '6': '#ece8d7',
        't': '#bab39e', 'T': '#a09883', '.': None}


def vent():
    img = sheet()
    # wall/floor register 12x8 at (0,0): a frame and five louvres (each a lit lip over a dark slot)
    paint(img, 0, 0, [
        '666666666665',
        '651111111143',
        '655555555543',
        '611111111113',
        '655555555543',
        '611111111113',
        '644444444443',
        '533333333332',
    ], VENT)
    paint(img, 0, 8, ['555555555555', '333333333333'], VENT)
    save(img, 'air_vent')

    # ceiling: a lay-in return grille the size of one ceiling tile. Column 15 and row 15 carry the ceiling's T-bar
    # exactly as ceiling_tile does, so the grid runs on through the grille. Inside: a flange and an eggcrate core.
    c = sheet()
    rows = []
    for y in range(16):
        r = ''
        for x in range(16):
            if x == 15 or y == 15:
                ch = 'T' if (x == 15 and y == 15) else 't'
            elif x == 0 or y == 0:
                ch = '6'
            elif x == 14 or y == 14:
                ch = '3'
            elif x == 1 or y == 1:
                ch = '4'
            elif x % 2 == 1 or y % 2 == 1:
                ch = '5' if (x % 2 == 1 and y % 2 == 1) else '4'
            else:
                ch = '0'
            r += ch
        rows.append(r)
    paint(c, 0, 0, rows, VENT)
    save(c, 'air_vent_ceiling')

    wall = {'parent': 'minecraft:block/block', 'textures': {'particle': T('air_vent'), 'v': T('air_vent')},
            'elements': [el((2, 4, 15), (14, 12, 16), {
                'north': f('v', (0, 0, 12, 8)), 'up': f('v', (0, 8, 12, 9)), 'down': f('v', (0, 9, 12, 10)),
                'west': f('v', (0, 8, 1, 16)), 'east': f('v', (1, 8, 2, 16)), 'south': f('v', (0, 0, 12, 8), cullface='south')})]}
    model('air_vent', wall)
    model('air_vent_ceiling', {'parent': 'minecraft:block/block', 'textures': {'particle': T('air_vent_ceiling'), 'v': T('air_vent_ceiling')},
        'elements': [el((0, 15, 0), (16, 16, 16), {
            'down': f('v', (0, 0, 16, 16)), 'up': f('v', (0, 0, 16, 16), cullface='up'),
            'north': f('v', (0, 0, 16, 1)), 'south': f('v', (0, 14, 16, 15)), 'west': f('v', (0, 0, 1, 16), rotation=90),
            'east': f('v', (14, 0, 15, 16), rotation=90)})]})
    # wall model faces north; floor: tipped up (x 270 puts the face toward +Y)
    blockstate('air_vent', {'variants': {
        'facing=north': {'model': T('air_vent')}, 'facing=east': {'model': T('air_vent'), 'y': 90},
        'facing=south': {'model': T('air_vent'), 'y': 180}, 'facing=west': {'model': T('air_vent'), 'y': 270},
        'facing=up': {'model': T('air_vent'), 'x': 270}, 'facing=down': {'model': T('air_vent_ceiling')}}})
    spr = sheet()
    paint(spr, 1, 3, [
        '23333333333332',
        '36666666666652',
        '36111111111152',
        '36555555555552',
        '36111111111152',
        '36555555555552',
        '36111111111152',
        '36555555555552',
        '36111111111152',
        '35444444444442',
        '22222222222221',
    ], VENT)
    save(spr, 'air_vent', 'item')
    flat_item('air_vent', f'{NS}:item/air_vent')


# ---------------------------------------------------------------- exit_sign
SIGN = {'w': '#ebe7dc', 'W': '#f5f2ea', 'm': '#d9d4c6', 'r': '#e4362b', 'R': '#ff6a52', 'h': '#c9c3b3', 'H': '#aba493',
        'k': '#8e8a80', 'K': '#b9b5aa', '.': None, 'o': '#f0a49a'}
EXIT = [
    'mmmmmmmmmmmmmmm',
    'mrrrwrwrwrwrrrm',
    'mrwwwrwrwrwwrwm',
    'mrrwwwrwwrwwrwm',
    'mrwwwrwrwrwwrwm',
    'mrrrwrwrwrwwrwm',
    'mmmmmmmmmmmmmmm',
]


def exit_sign():
    img = sheet()
    paint(img, 0, 0, EXIT, SIGN)
    # the face's glowing acrylic edge: a row at (0,7) and a column at (15,0)
    paint(img, 0, 7, ['o' * 15], SIGN)
    paint(img, 15, 0, ['o'] * 7, SIGN)
    save(img, 'exit_sign')
    hs = sheet()
    # housing: enamelled white box, a seam 1 px in; stem and canopy metal in rows 10..15
    paint(hs, 0, 0, ['wwwwwwwwwwwwwwww'] * 2 + ['mmmmmmmmmmmmmmmm'] + ['wwwwwwwwwwwwwwww'] * 6 + ['hhhhhhhhhhhhhhhh'], SIGN)
    paint(hs, 0, 10, ['KKKKKKKKKKKKKKKK', 'KkkkkkKKkkkkkkkK', 'KkkkkkKKkkkkkkkK', 'KkkkkkKKkkkkkkkK', 'KkkkkkKKkkkkkkkK', 'kkkkkkkkkkkkkkkk'], SIGN)
    save(hs, 'exit_sign_housing')
    tex = {'particle': T('exit_sign_housing'), 's': T('exit_sign'), 'h': T('exit_sign_housing')}

    def face_el(y0, y1, z0, z1, front):
        d = {'up': f('s', (0, 7, 15, 7.5)), 'down': f('s', (0, 7, 15, 7.5)),
             'west': f('s', (15, 0, 15.5, 7)), 'east': f('s', (15, 0, 15.5, 7))}
        d[front] = f('s', (0, 0, 15, 7))
        return el((0.5, y0, z0), (15.5, y1, z1), d, light_emission=15)

    wall = [
        el((0.5, 5, 13.5), (15.5, 12, 16), {
            'up': f('h', (0, 0, 15, 2.5)), 'down': f('h', (0, 3, 15, 5.5)), 'west': f('h', (0, 2, 2.5, 9)),
            'east': f('h', (13.5, 2, 16, 9)), 'south': f('h', (0, 2, 15, 9), cullface='south')}),
        face_el(5, 12, 13, 13.5, 'north'),
    ]
    model('exit_sign', {'parent': 'minecraft:block/block', 'textures': tex, 'elements': wall})
    hung = [
        el((0.5, 4, 7), (15.5, 11, 9), {
            'up': f('h', (0, 0, 15, 2)), 'down': f('h', (0, 3, 15, 5)), 'west': f('h', (0, 2, 2, 9)),
            'east': f('h', (14, 2, 16, 9))}),
        face_el(4, 11, 6.5, 7, 'north'),
        face_el(4, 11, 9, 9.5, 'south'),
        el((7, 11, 7), (9, 15, 9), {k: f('h', (6, 11, 8, 15)) for k in ('north', 'south', 'east', 'west')}),
        el((5, 15, 5), (11, 16, 11), {'down': f('h', (0, 10, 6, 16)), 'up': f('h', (0, 10, 6, 16), cullface='up'),
                                      **{k: f('h', (0, 10, 6, 11)) for k in ('north', 'south', 'east', 'west')}}),
    ]
    model('exit_sign_hanging', {'parent': 'minecraft:block/block', 'textures': tex, 'elements': hung})
    rot = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    v = {}
    for d, y in rot.items():
        for hang, m in ((False, 'exit_sign'), (True, 'exit_sign_hanging')):
            v[f'facing={d},hanging={str(hang).lower()}'] = {'model': T(m), **({'y': y} if y else {})}
    blockstate('exit_sign', {'variants': v})
    spr = sheet()
    paint(spr, 0, 4, [
        'HhhhhhhhhhhhhhhH',
        'hmmmmmmmmmmmmmmh',
        'hmrrrwrwrwrwrrrh',
        'hmrwwwrwrwrwwrwh',
        'hmrrwwwrwwrwwrwh',
        'hmrwwwrwrwrwwrwh',
        'hmrrrwrwrwrwwrwh',
        'hmmmmmmmmmmmmmmh',
        'HHHHHHHHHHHHHHHH',
    ], SIGN)
    save(spr, 'exit_sign', 'item')
    flat_item('exit_sign', f'{NS}:item/exit_sign')


# ---------------------------------------------------------------- locked_door
DOOR = {'0': '#6f6048', '1': '#9b8865', '2': '#b39f7a', '3': '#c2ae89', '4': '#cdba95', '5': '#d6c4a0', '6': '#dfcfac',
        'a': '#5d5a55', 'b': '#8f8c86', 'c': '#bcb9b2', 'd': '#e1ded7', '.': None}


def door_rows(top):
    rows = []
    for y in range(16):
        r = ''
        for x in range(16):
            if x == 0:
                ch = '3'                         # latch edge
            elif x == 15:
                ch = '1'                         # hinge edge
            elif x == 14:
                ch = '2'
            else:
                # flush painted face: faint long vertical streaks of the paint roller, a few px long
                k = (x * 5 + (y // 5) * 3 + (7 if top else 0)) % 11
                ch = '5' if k in (0, 6) else ('4' if k == 3 else '5' if k else '5')
                if k == 9 and (y + x) % 4 == 0:
                    ch = '6'
                if k == 3 and (y * 3 + x) % 5 == 0:
                    ch = '5'
            r += ch
        rows.append(r)
    return rows


def door():
    top, bot = sheet(), sheet()
    tr, br = door_rows(True), door_rows(False)
    paint(top, 0, 0, tr, DOOR)
    paint(bot, 0, 0, br, DOOR)
    # top edge of the door (the top texture's first row is its top face strip)
    paint(top, 0, 0, ['3' * 15 + '1'], DOOR)
    # hinges on the hinge edge: knuckles near the top and bottom
    paint(top, 15, 2, ['b', 'c', 'a'], DOOR)
    paint(bot, 15, 11, ['b', 'c', 'a'], DOOR)
    # lever handle at hand height near the top of the lower half: rose, lever toward the hinge, key cylinder below
    paint(bot, 1, 1, [
        'cd   ',
        'bcddd',
        'abbbb',
        'ba   ',
    ], DOOR)
    # kick: the bottom two rows a touch darker (scuffs), and the door's bottom edge
    paint(bot, 1, 14, ['4545454445454', '3333333333333'], DOOR)
    # drawn latch-left for reading; vanilla's door models put texture column 15 on the latch side, so mirror
    save(top.transpose(Image.FLIP_LEFT_RIGHT), 'locked_door_top')
    save(bot.transpose(Image.FLIP_LEFT_RIGHT), 'locked_door_bottom')
    for half in ('bottom', 'top'):
        for side in ('left', 'right'):
            for op in ('', '_open'):
                model(f'locked_door_{half}_{side}{op}', {'parent': f'minecraft:block/door_{half}_{side}{op}',
                      'textures': {'bottom': T('locked_door_bottom'), 'top': T('locked_door_top')}})
    vanilla = os.path.expanduser('~/.cache/cube/vanilla/26.3/assets/minecraft/blockstates/oak_door.json')
    s = open(vanilla).read().replace('minecraft:block/oak_door', T('locked_door'))
    blockstate('locked_door', json.loads(s))
    spr = sheet()
    paint(spr, 4, 0, [
        '01111110',
        '13444531',
        '14555541',
        '14555541',
        '14555541',
        '14555541',
        '14555541',
        '1cd55541',
        '1ab55541',
        '14555541',
        '14555541',
        '14555541',
        '14555541',
        '14555541',
        '13444431',
        '01111110',
    ], DOOR)
    save(spr, 'locked_door', 'item')
    flat_item('locked_door', f'{NS}:item/locked_door')


if __name__ == '__main__':
    crt_textures()
    screen_off()
    crt_screens()
    crt_models()
    outlet()
    vent()
    exit_sign()
    door()
    print('ok')
