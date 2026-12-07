"""Shared helpers for the barriers lane generators: paths, PNG/JSON writers, small pixel tools."""
import json
import os

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.abspath(os.path.join(HERE, '..', '..', '..'))
RES = os.path.join(REPO, 'src', 'main', 'resources')
ASSETS = os.path.join(RES, 'assets', 'backrooms')
DATA = os.path.join(RES, 'data')
N = 16


def rng(seed):
    return np.random.default_rng(seed)


def load_rgb(name):
    """An existing backrooms block texture as an (16,16,3) uint8 array."""
    return np.array(Image.open(os.path.join(ASSETS, 'textures', 'block', name + '.png')).convert('RGB'))


def save_tex(name, arr, kind='block'):
    arr = np.asarray(arr, dtype=np.uint8)
    mode = 'RGBA' if arr.shape[2] == 4 else 'RGB'
    path = os.path.join(ASSETS, 'textures', kind, name + '.png')
    os.makedirs(os.path.dirname(path), exist_ok=True)
    Image.fromarray(arr, mode).save(path)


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


def flat_item_model(name, texture):
    write_json(os.path.join(ASSETS, 'models', 'item', name + '.json'),
               {'parent': 'minecraft:item/generated', 'textures': {'layer0': texture}})


def loot_self(name):
    write_json(os.path.join(DATA, 'backrooms', 'loot_table', 'blocks', name + '.json'), {
        'type': 'minecraft:block',
        'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': 'backrooms:' + name}],
                   'conditions': [{'condition': 'minecraft:survives_explosion'}]}],
        'random_sequence': 'backrooms:blocks/' + name,
    })


def rgba(c, a=255):
    return (c[0], c[1], c[2], a)


def blank(w=N, h=N):
    return np.zeros((h, w, 4), dtype=np.uint8)


def box(frm, to, faces, rotation=None, **kw):
    e = {'from': list(frm), 'to': list(to), 'faces': faces}
    if rotation:
        e['rotation'] = rotation
    e.update(kw)
    return e


def face(uv, tex, cull=None, rot=None, **kw):
    f = {'uv': list(uv), 'texture': tex}
    if cull:
        f['cullface'] = cull
    if rot:
        f['rotation'] = rot
    f.update(kw)
    return f
