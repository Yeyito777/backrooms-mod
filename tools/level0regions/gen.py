#!/usr/bin/env python3
"""Textures, models, blockstates and items for Level 0's region blocks (world/Level0Regions).

  cubicle_partition      office regions: a fabric partition standing 1.5 blocks, joining like a pane
  office_carpet          office regions: grey loop-pile carpet tiles
  worn_wallpaper         old regions: faded, water-streaked, blotched wallpaper
  leaking_ceiling_tile   flooded regions: a wet-stained tile that drips (LeakingCeilingTileBlock)
  wet_carpet standing=true   flooded regions: a translucent film of standing water over soaked carpet

Run from anywhere: python3 tools/level0regions/gen.py
"""
import json
import os

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.abspath(os.path.join(HERE, '..', '..'))
RES = os.path.join(REPO, 'src', 'main', 'resources')
ASSETS = os.path.join(RES, 'assets', 'backrooms')
DATA = os.path.join(RES, 'data')
B = 'backrooms:block/'


def rng(seed):
    return np.random.default_rng(seed)


def hexc(h):
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], dtype=np.int32)


def load(name):
    return np.array(Image.open(os.path.join(ASSETS, 'textures', 'block', name + '.png')).convert('RGBA')).astype(np.int32)


def save(name, arr, kind='block'):
    arr = np.clip(np.asarray(arr), 0, 255).astype(np.uint8)
    if arr.shape[2] == 3:
        arr = np.concatenate([arr, np.full(arr.shape[:2] + (1,), 255, np.uint8)], axis=2)
    path = os.path.join(ASSETS, 'textures', kind, name + '.png')
    os.makedirs(os.path.dirname(path), exist_ok=True)
    Image.fromarray(arr, 'RGBA').save(path)


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f:
        json.dump(obj, f, indent=2)
        f.write('\n')


def model(name, obj):
    write_json(os.path.join(ASSETS, 'models', 'block', name + '.json'), obj)


def blockstate(name, obj):
    write_json(os.path.join(ASSETS, 'blockstates', name + '.json'), obj)


def item(name, model_id):
    write_json(os.path.join(ASSETS, 'items', name + '.json'), {'model': {'type': 'minecraft:model', 'model': model_id}})


def box(frm, to, faces):
    return {'from': list(frm), 'to': list(to), 'faces': faces}


def face(uv, tex, cull=None, rot=None):
    f = {'uv': list(uv), 'texture': tex}
    if cull:
        f['cullface'] = cull
    if rot:
        f['rotation'] = rot
    return f


def pick(palette, idx):
    """palette: list of hex; idx: int array -> (h,w,3)."""
    pal = np.stack([hexc(h) for h in palette])
    return pal[np.clip(idx, 0, len(palette) - 1)]


# ---------------------------------------------------------------- cubicle partition

FABRIC = ['6e7c96', '7684a0', '7e8ca9', '8694b1', '8e9cb9']   # grey-blue, light enough to stay blue under Level 0's warm light
ALU = ['7f8587', '989e9f', 'b2b7b7', 'c4c8c7', 'd6d9d7']       # the chain-link pipe's ramp, a touch brighter
KICK = ['33373f', '3b4049', '444a54']


def partition_textures():
    r = rng(11)
    # Woven fabric: a faint 2 px basket weave, darker vertical seams nowhere (the panel edges are trim).
    y, x = np.mgrid[0:16, 0:16]
    weave = ((x // 2 + y // 2) % 2)
    idx = 2 + weave - (((x + y * 3) % 5) == 0)
    idx = idx + (r.random((16, 16)) < 0.08) - (r.random((16, 16)) < 0.08)
    save('cubicle_partition_fabric', pick(FABRIC, idx))
    # Trim sheet: rows 0-3 the top rail (lit on top), rows 4-7 the kick base, columns of rows 8-15 the post.
    t = np.zeros((16, 16, 3), np.int32)
    t[0:4] = pick(ALU, np.array([[4] * 16, [3] * 16, [2] * 16, [1] * 16]))
    kick = np.array([[2] * 16, [1] * 16, [1] * 16, [0] * 16])
    kick[1:3, ::5] = 0
    t[4:8] = pick(KICK, kick)
    post = np.tile(np.array([1, 3, 2]), (8, 6))[:, :16]
    post[r.random((8, 16)) < 0.05] = 2
    t[8:16] = pick(ALU, post)
    save('cubicle_partition_trim', t)
    # Item sprite: the panel face on, trimmed on top and both ends, kick base below.
    s = np.zeros((16, 16, 4), np.int32)
    for yy in range(2, 15):
        for xx in range(1, 15):
            if yy == 2:
                c = hexc(ALU[3])
            elif yy == 14:
                c = hexc(KICK[1])
            elif xx in (1, 14):
                c = hexc(ALU[2] if xx == 1 else ALU[0])
            else:
                c = hexc(FABRIC[2 + ((xx // 2 + yy // 2) % 2) - (1 if yy > 11 else 0)])
            s[yy, xx, :3] = c
            s[yy, xx, 3] = 255
    s[2, 1, :3] = hexc(ALU[4])
    save('cubicle_partition', s, 'item')


def partition_models():
    f, t = '#fabric', '#trim'
    tex = {'particle': B + 'cubicle_partition_fabric', 'fabric': B + 'cubicle_partition_fabric', 'trim': B + 'cubicle_partition_trim'}
    # Drawn for the north side (z 0..8); the blockstate turns it. Fabric 0..23, kick base 0..1, top rail 23..24.
    side = [
        box([7, 1, 0], [9, 16, 8], {'west': face([0, 1, 8, 16], f), 'east': face([8, 1, 16, 16], f)}),
        box([7, 16, 0], [9, 23, 8], {'west': face([0, 9, 8, 16], f), 'east': face([8, 9, 16, 16], f)}),
        box([7, 0, 0], [9, 1, 8], {'west': face([0, 5, 8, 6], t), 'east': face([8, 5, 16, 6], t)}),
        box([7, 23, 0], [9, 24, 8], {'up': face([0, 0, 2, 8], t, rot=0), 'west': face([0, 0, 8, 1], t),
                                     'east': face([8, 0, 16, 1], t)}),
    ]
    model('cubicle_partition_side', {'textures': tex, 'elements': side})
    # The post: 3 px square, to 24 (flush with the rail), its sides from the trim sheet's post rows (8-15).
    sides = ['north', 'east', 'south', 'west']
    post = [box([6.5, y0, 6.5], [9.5, y0 + 8, 9.5], {d: face([i * 4, 8, i * 4 + 3, 16], t) for i, d in enumerate(sides)})
            for y0 in (0, 8, 16)]
    post[2]['faces']['up'] = face([0, 0, 3, 3], t)
    model('cubicle_partition_post', {'textures': tex, 'elements': post})
    parts = [{'when': {'post': 'true'}, 'apply': {'model': B + 'cubicle_partition_post'}}]
    for d, rot in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
        a = {'model': B + 'cubicle_partition_side'}
        if rot:
            a['y'] = rot
        parts.append({'when': {d: 'true'}, 'apply': a})
    blockstate('cubicle_partition', {'multipart': parts})
    write_json(os.path.join(ASSETS, 'models', 'item', 'cubicle_partition.json'),
               {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'backrooms:item/cubicle_partition'}})
    item('cubicle_partition', 'backrooms:item/cubicle_partition')
    write_json(os.path.join(DATA, 'backrooms', 'loot_table', 'blocks', 'cubicle_partition.json'), {
        'type': 'minecraft:block',
        'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': 'backrooms:cubicle_partition'}],
                   'conditions': [{'condition': 'minecraft:survives_explosion'}]}],
        'random_sequence': 'backrooms:blocks/cubicle_partition',
    })


# ---------------------------------------------------------------- office carpet

CARPET = ['6c6656', '746e5e', '7c7665', '847e6d', '8c8675', '948e7d']   # taupe loop pile: Level 0's carpet gone grey


def office_carpet():
    y, x = np.mgrid[0:16, 0:16]
    for n, seed in (('office_carpet', 21), ('office_carpet_b', 22), ('office_carpet_stain', 23)):
        r = rng(seed)
        # Rows of loops: every other row a shade apart, broken up so it reads as pile, not stripes.
        idx = 3 - (y % 2) + (r.random((16, 16)) < 0.18) - (r.random((16, 16)) < 0.18)
        # flecks of a darker and a bluish yarn, typical of contract carpet
        fleck = r.random((16, 16))
        img = pick(CARPET, idx)
        img[fleck < 0.02] = hexc('5c594f')
        img[(fleck > 0.02) & (fleck < 0.03)] = hexc('6a6e72')
        if n == 'office_carpet_b':
            img = img - 4
        if n == 'office_carpet_stain':
            cy, cx = 9, 6
            d = np.hypot(y - cy, (x - cx) * 0.7) + 0.9 * np.sin(x * 1.9 + y * 0.7)
            img[d <= 3.0] = img[d <= 3.0] - np.array([8, 10, 14])
        save(n, img)
        model(n, {'parent': 'minecraft:block/cube_all', 'textures': {'all': B + n}})
    variants = []
    for n, w in (('office_carpet', 10), ('office_carpet_b', 8), ('office_carpet_stain', 1)):
        for rot in (0, 90, 180, 270):
            v = {'model': B + n, 'weight': w}
            if rot:
                v['y'] = rot
            variants.append(v)
    blockstate('office_carpet', {'variants': {'': variants}})
    item('office_carpet', B + 'office_carpet')


# ---------------------------------------------------------------- worn wallpaper

def worn_wallpaper():
    base = load('wallpaper')[:, :, :3].astype(float)
    alt = load('wallpaper_alt')[:, :, :3].astype(float)
    y, x = np.mgrid[0:16, 0:16]

    def fade(img, amount=0.45, dim=10):
        # sun-bleached and aged: half the colour gone, a little paler, yellowed toward parchment
        g = img.mean(axis=2, keepdims=True)
        out = img * (1 - amount) + g * amount
        return out + 6 - dim * 0.3 + np.array([4, 1, -9])

    out = {}
    out['worn_wallpaper'] = fade(base, 0.32)
    out['worn_wallpaper_alt'] = fade(alt, 0.36, 14)
    # water streaks running down from the top edge: 1-2 px wide runs ending at different heights, a tide edge
    s = fade(base, 0.34, 12)
    r = rng(31)
    for cx, length in ((3, 11), (9, 7), (12, 14)):
        for yy in range(length):
            w = 2 if yy < length - 3 else 1
            for xx in range(cx, cx + w):
                s[yy, xx] -= np.array([22, 24, 26]) * (1 - yy / (length + 4))
        s[length - 1, cx] -= np.array([30, 30, 28])   # the darker tide mark where the run stopped
    out['worn_wallpaper_streaked'] = s
    # a big brown blotch with a tide line, as from a leak behind the wall
    b = fade(alt, 0.36, 12)
    d = np.hypot((y - 5) * 1.0, (x - 8) * 1.25) + 0.9 * np.sin(x * 1.7 + y)
    b[d < 4.5] -= np.array([26, 30, 34])
    b[(d >= 4.5) & (d < 5.5)] -= np.array([38, 40, 40])
    out['worn_wallpaper_blotched'] = b
    # mildew: a few small round spots low on the wall
    m = fade(base, 0.38, 16)
    for cy, cx, rr in ((11, 4, 1.2), (13, 9, 1.6), (12, 13, 1.0), (14, 2, 0.8)):
        d = np.hypot(y - cy, x - cx)
        m[d <= rr] = m[d <= rr] * 0.55 + np.array([96, 92, 60]) * 0.45
        m[(d > rr) & (d <= rr + 0.9)] -= np.array([10, 10, 14])
    out['worn_wallpaper_mildew'] = m
    for n, img in out.items():
        save(n, img)
        model(n, {'parent': 'minecraft:block/cube_column', 'textures': {'side': B + n, 'end': B + 'wall_top'}})
    # rising damp: the row above the baseboard browned from the bottom up to a wavering tide line
    damp = {}
    for k, (src, seed) in enumerate(((out['worn_wallpaper'], 51), (out['worn_wallpaper_alt'], 52), (out['worn_wallpaper_mildew'], 53))):
        dmp = src.copy()
        r = rng(seed)
        edge = 7.5 + 1.6 * np.sin(x * 0.9 + seed) + 0.8 * np.sin(x * 2.3 + seed * 2)   # tide line height from the top
        below = y > edge
        depth = np.clip((y - edge) / 8, 0, 1)
        dmp[below] = dmp[below] * (0.78 - 0.18 * depth[below, None]) + np.array([70, 52, 28]) * (0.22 + 0.18 * depth[below, None])
        line = (y > edge - 1) & (y <= edge)
        dmp[line] = dmp[line] * 0.7 + np.array([92, 70, 40]) * 0.3
        # back to a small palette: the blend above leaves dozens of near-identical shades
        q = Image.fromarray(np.clip(dmp, 0, 255).astype(np.uint8), 'RGB').quantize(9, method=Image.Quantize.MEDIANCUT)
        dmp = np.array(q.convert('RGB')).astype(float)
        name = 'worn_wallpaper_damp' + ('' if k == 0 else '_' + 'abc'[k])
        damp[name] = 1
        save(name, dmp)
        model(name, {'parent': 'minecraft:block/cube_column', 'textures': {'side': B + name, 'end': B + 'wall_top'}})
    weights = {'worn_wallpaper': 6, 'worn_wallpaper_alt': 4, 'worn_wallpaper_streaked': 2, 'worn_wallpaper_blotched': 1,
               'worn_wallpaper_mildew': 2}
    blockstate('worn_wallpaper', {'variants': {
        'damp=false': [{'model': B + n, 'weight': w} for n, w in weights.items()],
        'damp=true': [{'model': B + n} for n in damp],
    }})
    item('worn_wallpaper', B + 'worn_wallpaper')


# ---------------------------------------------------------------- leaking ceiling tile

def leaking_tile():
    t = load('ceiling_tile')[:, :, :3].astype(float)
    y, x = np.mgrid[0:16, 0:16]
    d = np.hypot(y - 7.5, x - 7.5) + 0.8 * np.sin(x * 1.3) * np.cos(y * 1.1)
    inner = d < 3.2
    tide = (d >= 3.2) & (d < 4.3)
    halo = (d >= 4.3) & (d < 5.6)
    t[halo] = t[halo] * 0.8 + np.array([190, 160, 110]) * 0.2
    t[tide] = t[tide] * 0.45 + np.array([125, 88, 48]) * 0.55
    t[inner] = t[inner] * 0.55 + np.array([160, 125, 78]) * 0.45 - 6
    # the drip points: the darkest, wettest pixels
    for py, px in ((7, 8), (6, 6), (9, 9), (8, 7)):
        t[py, px] -= 18
    save('leaking_ceiling_tile', t)
    model('leaking_ceiling_tile', {'parent': 'minecraft:block/cube_all', 'textures': {'all': B + 'leaking_ceiling_tile'}})
    blockstate('leaking_ceiling_tile', {'variants': {'': [{'model': B + 'leaking_ceiling_tile', 'y': rot} if rot else
                                                          {'model': B + 'leaking_ceiling_tile'} for rot in (0, 90, 180, 270)]}})
    item('leaking_ceiling_tile', B + 'leaking_ceiling_tile')


# ---------------------------------------------------------------- standing water

def standing_water():
    """A translucent film: darkens the carpet a little, with broken ripple lines drifting across it (16 frames,
    seamless on every axis and in time), the way light from the ceiling wavers on shallow water."""
    frames = []
    y, x = np.mgrid[0:16, 0:16]
    tau = 2 * np.pi
    for f in range(16):
        ph = tau * f / 16
        wave = np.sin(tau * (2 * x + y) / 16 + 0.9 * np.sin(tau * 2 * y / 16 + ph) + ph)
        wave2 = np.sin(tau * (x - 3 * y) / 16 - ph + 1.3)
        img = np.zeros((16, 16, 4), np.int32)
        img[:, :] = [48, 50, 42, 92]                       # murky, darkening
        mid = (wave > 0.55) | (wave2 > 0.88)
        top = (wave > 0.86) & (wave2 > -0.3)
        img[mid] = [158, 158, 140, 116]
        img[top] = [212, 211, 192, 160]
        frames.append(img)
    save('standing_water', np.concatenate(frames, axis=0))
    with open(os.path.join(ASSETS, 'textures', 'block', 'standing_water.png.mcmeta'), 'w') as fh:
        json.dump({'animation': {'frametime': 5, 'interpolate': True}}, fh, indent=2)
        fh.write('\n')
    wc = B + 'wet_carpet'
    model('wet_carpet_standing', {
        'parent': 'minecraft:block/block',
        'textures': {'particle': wc, 'top': wc, 'side': B + 'wet_carpet_side', 'water': B + 'standing_water'},
        'elements': [
            box([0, 0, 0], [16, 16, 16], {
                'down': face([0, 0, 16, 16], '#side', 'down'), 'up': face([0, 0, 16, 16], '#top', 'up'),
                'north': face([0, 0, 16, 16], '#side', 'north'), 'south': face([0, 0, 16, 16], '#side', 'south'),
                'west': face([0, 0, 16, 16], '#side', 'west'), 'east': face([0, 0, 16, 16], '#side', 'east')}),
            box([0, 16.2, 0], [16, 16.2, 16], {'up': face([0, 0, 16, 16], '#water')}),
        ],
    })
    plain = [{'model': wc}, {'model': wc, 'y': 90}, {'model': wc, 'y': 180}, {'model': wc, 'y': 270}]
    standing = [{'model': B + 'wet_carpet_standing'}, {'model': B + 'wet_carpet_standing', 'y': 90},
                {'model': B + 'wet_carpet_standing', 'y': 180}, {'model': B + 'wet_carpet_standing', 'y': 270}]
    blockstate('wet_carpet', {'variants': {'standing=false': plain, 'standing=true': standing}})


if __name__ == '__main__':
    partition_textures()
    partition_models()
    office_carpet()
    worn_wallpaper()
    leaking_tile()
    standing_water()
    print('ok')
