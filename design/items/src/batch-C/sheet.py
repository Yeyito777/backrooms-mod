"""sheet.png: batch C items (top row) over vanilla references, inventory slots at GUI 3x.
hotbar.png: the vanilla hotbar at 1x, 2x and 3x, our items mixed with vanilla ones."""
import os
from PIL import Image
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
V = '/home/yeyito/.cache/cube/vanilla/current/assets/minecraft/textures/'
OURS = ['flashlight', 'battery', 'glowstick', 'lighter', 'fluorescent_tube', 'fuse', 'walkie_talkie',
        'keycard', 'noclip_compass', 'stopped_clock', 'exit_key']
REFS = ['spyglass', 'gold_nugget', 'blaze_rod', 'flint_and_steel', 'iron_sword', 'glass_bottle', 'iron_ingot',
        'paper', 'compass_16', 'clock_00', 'trial_key']

def sprite(n):
    p = os.path.join(ROOT, 'assets/backrooms/textures/item', n + '.png') if n in OURS else V + 'item/' + n + '.png'
    return Image.open(p).convert('RGBA').crop((0, 0, 16, 16))

def slot(S):
    im = Image.new('RGBA', (18 * S, 18 * S), (0x8b, 0x8b, 0x8b, 255))
    px = Image.new('RGBA', (18, 18), (0x8b, 0x8b, 0x8b, 255))
    for i in range(18):
        px.putpixel((i, 0), (0x37, 0x37, 0x37, 255)); px.putpixel((0, i), (0x37, 0x37, 0x37, 255))
        px.putpixel((i, 17), (255, 255, 255, 255)); px.putpixel((17, i), (255, 255, 255, 255))
    return px.resize((18 * S, 18 * S), Image.NEAREST)

def sheet(S=3):
    cols = len(OURS); pad = 7 * S
    W = cols * 18 * S + 2 * pad; H = 2 * 18 * S + 2 * pad + 4 * S
    out = Image.new('RGBA', (W, H), (0xc6, 0xc6, 0xc6, 255))
    for row, names in enumerate((OURS, REFS)):
        for i, n in enumerate(names):
            x = pad + i * 18 * S; y = pad + row * (18 * S + 4 * S)
            out.alpha_composite(slot(S), (x, y))
            out.alpha_composite(sprite(n).resize((16 * S, 16 * S), Image.NEAREST), (x + S, y + S))
    out.save(os.path.join(ROOT, 'sheet.png'))

def hotbar():
    hb = Image.open(V + 'gui/sprites/hud/hotbar.png').convert('RGBA')     # 182x22
    bars = [OURS[:9], ['compass_16', 'noclip_compass', 'clock_00', 'stopped_clock', 'lantern', 'flashlight',
                       'trial_key', 'exit_key', 'fluorescent_tube'],
            ['iron_ingot', 'battery', 'spyglass', 'walkie_talkie', 'flint_and_steel', 'lighter', 'paper', 'keycard', 'glowstick']]
    rows = []
    for S in (1, 2, 3):
        for names in bars:
            b = hb.resize((182 * S, 22 * S), Image.NEAREST)
            for i, n in enumerate(names):
                b.alpha_composite(sprite(n).resize((16 * S, 16 * S), Image.NEAREST), ((3 + 20 * i) * S, 3 * S))
            rows.append(b)
    W = max(r.width for r in rows) + 20; H = sum(r.height + 8 for r in rows) + 12
    out = Image.new('RGBA', (W, H), (92, 120, 60, 255))     # grass-ish backdrop
    y = 10
    for r in rows:
        out.alpha_composite(r, (10, y)); y += r.height + 8
    out.save(os.path.join(ROOT, 'hotbar.png'))

sheet(); hotbar(); print('ok')
