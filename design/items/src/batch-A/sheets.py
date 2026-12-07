#!/usr/bin/env python3
"""sheet.png (inventory slots at GUI scale 3, ours beside vanilla) and hotbar.png (real hotbar sprite, GUI 3x)."""
import os
from PIL import Image
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
VA = os.path.expanduser('~/.cache/cube/vanilla/current/assets/minecraft/textures')
OURS = ['almond_water', 'bottled_water', 'dirty_water', 'empty_bottle', 'canned_food',
        'energy_bar', 'energy_drink', 'moth_jelly', 'thermos']
def spr(n):
    p = os.path.join(VA, 'item', n[3:] + '.png') if n.startswith('mc:') else os.path.join(ROOT, 'assets/backrooms/textures/item', n + '.png')
    return Image.open(p).convert('RGBA').crop((0, 0, 16, 16))
S = 3
# inventory rows: 9 slots each, vanilla container background colour + slot sprite
rows = [OURS,
        ['mc:potion', 'mc:honey_bottle', 'mc:milk_bucket', 'mc:glass_bottle', 'mc:bread', 'mc:cookie', 'mc:experience_bottle', 'mc:bucket', 'mc:spyglass'],
        ['almond_water', 'mc:potion', 'canned_food', 'mc:bread', 'energy_drink', 'mc:cooked_beef', 'moth_jelly', 'mc:honey_bottle', 'thermos'],
        ['mc:iron_sword', 'energy_bar', 'mc:golden_apple', 'bottled_water', 'mc:water_bucket', 'dirty_water', 'mc:rotten_flesh', 'empty_bottle', 'mc:apple']]
slot = Image.open(os.path.join(VA, 'gui/sprites/container/slot.png')).convert('RGBA')   # 18x18
W, H = 7 + 9 * 18 + 7, 7 + len(rows) * 18 + 7
inv = Image.new('RGBA', (W, H), (198, 198, 198, 255))
for r, names in enumerate(rows):
    for c, n in enumerate(names):
        x, y = 7 + c * 18, 7 + r * 18
        inv.alpha_composite(slot, (x, y))
        inv.alpha_composite(spr(n), (x + 1, y + 1))
inv.resize((W * S, H * S), Image.NEAREST).save(os.path.join(ROOT, 'sheet.png'))
# hotbar: ours, then a mixed bar
hb = Image.open(os.path.join(VA, 'gui/sprites/hud/hotbar.png')).convert('RGBA')
sel = Image.open(os.path.join(VA, 'gui/sprites/hud/hotbar_selection.png')).convert('RGBA')
bars = [OURS, rows[2], rows[3]]
out = Image.new('RGBA', (182 + 8, len(bars) * 26 + 4), (122, 152, 90, 255))   # grass-ish backdrop
for i, names in enumerate(bars):
    y = 4 + i * 26
    out.alpha_composite(hb, (4, y))
    for c, n in enumerate(names):
        out.alpha_composite(spr(n), (4 + 3 + c * 20, y + 3))
    out.alpha_composite(sel, (4 - 1, y - 1))
out.resize((out.width * S, out.height * S), Image.NEAREST).save(os.path.join(ROOT, 'hotbar.png'))
