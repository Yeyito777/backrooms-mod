#!/usr/bin/env python3
"""Level 2 things' data: recipes (recipe/level_2/, on the workbench's current-level side) and the rag pile's block loot.
python3 tools/level2things/data.py   (idempotent; the valve key and pipe patch recipes predate this and are kept)."""
import json, os

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources', 'data', 'backrooms')
B = lambda s: 'backrooms:' + s


def shaped(name, pattern, key, result, count=1, category='equipment'):
    return name, {'type': 'minecraft:crafting_shaped', 'category': category, 'pattern': pattern,
                  'key': {k: B(v) if ':' not in v else v for k, v in key.items()}, 'result': {'id': B(result), 'count': count}}


def shapeless(name, ingredients, result, count=1, category='misc'):
    return name, {'type': 'minecraft:crafting_shapeless', 'category': category,
                  'ingredients': [B(i) if ':' not in i else i for i in ingredients], 'result': {'id': B(result), 'count': count}}


RECIPES = [
    shapeless('rag', ['cloth_scrap'], 'rag'),   # (two scraps make a bandage)
    shapeless('wet_rag', ['rag', 'dirty_water'], 'wet_rag'),
    shapeless('plumbers_tape', ['duct_tape', 'cloth_scrap'], 'plumbers_tape', 2),
    shapeless('pipe_patch_from_tape', ['plumbers_tape', 'scrap_metal'], 'pipe_patch'),
    shaped('pipe_wrench', [' MM', ' SM', 'S  '], {'M': 'scrap_metal', 'S': 'minecraft:stick'}, 'pipe_wrench'),
    shaped('pressure_gauge', [' M ', 'MBM', ' T '], {'M': 'scrap_metal', 'B': 'empty_bottle', 'T': 'plumbers_tape'}, 'pressure_gauge'),
    shaped('heat_suit', ['C C', 'CTC', 'CCC'], {'C': 'cloth_scrap', 'T': 'plumbers_tape'}, 'heat_suit'),
    shaped('steam_mask', ['MBM', 'RTR'], {'M': 'scrap_metal', 'B': 'empty_bottle', 'R': 'rag', 'T': 'plumbers_tape'}, 'steam_mask'),
    shaped('portable_valve_handle', [' M ', 'MKM', ' M '], {'M': 'scrap_metal', 'K': 'valve_key'}, 'portable_valve_handle'),
]

out = os.path.join(ROOT, 'recipe', 'level_2')
os.makedirs(out, exist_ok=True)
for name, r in RECIPES:
    with open(os.path.join(out, name + '.json'), 'w') as f:
        json.dump(r, f, indent=2)
        f.write('\n')

blocks = os.path.join(ROOT, 'loot_table', 'blocks')
os.makedirs(blocks, exist_ok=True)
with open(os.path.join(blocks, 'rag_pile.json'), 'w') as f:
    json.dump({'type': 'minecraft:block', 'random_sequence': 'backrooms:blocks/rag_pile', 'pools': [{'rolls': 1, 'entries': [
        {'type': 'minecraft:item', 'name': B('rag'), 'functions': [
            {'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': 1, 'max': 2}}]}]}]}, f, indent=2)
    f.write('\n')
print(len(RECIPES), 'recipes, rag pile loot')
