"""batch-D/sheet.png (GUI 3x slots: ours, vanilla references, mixed) and batch-D/hotbar.png
(two vanilla hotbars mixing ours and vanilla at GUI scale 1, 2 and 3). Flat items in the GUI are
the sprite drawn as is (generated/handheld gui transform is identity), so compositing is exact."""
import os
from PIL import Image, ImageDraw
HERE = os.path.dirname(os.path.abspath(__file__)); BATCH = os.path.dirname(HERE)
VAN = '/home/yeyito/.cache/cube/vanilla/26.3/assets/minecraft/textures'
OURS = ['crowbar', 'box_cutter', 'duct_tape', 'rope', 'valve_key', 'pipe_patch', 'cloth_scrap',
        'wallpaper_scrap', 'scrap_metal', 'note', 'backpack']
REFS = ['iron_sword', 'shears', 'lead', 'string', 'paper', 'iron_ingot', 'leather', 'bundle', 'map']

def sprite(n):
    if n.startswith('mc:'):
        return Image.open(f'{VAN}/item/{n[3:]}.png').convert('RGBA')
    return Image.open(f'{BATCH}/assets/backrooms/textures/item/{n}.png').convert('RGBA')

def slot_row(names, s):
    w = 18 * s
    im = Image.new('RGBA', (w * len(names), w), (198, 198, 198, 255))
    d = ImageDraw.Draw(im)
    for i, n in enumerate(names):
        x = i * w
        d.rectangle([x, 0, x + w - 1, w - 1], fill=(139, 139, 139, 255))
        d.rectangle([x, 0, x + w - 1, s - 1], fill=(55, 55, 55, 255))
        d.rectangle([x, 0, x + s - 1, w - 1], fill=(55, 55, 55, 255))
        d.rectangle([x, w - s, x + w - 1, w - 1], fill=(255, 255, 255, 255))
        d.rectangle([x + w - s, 0, x + w - 1, w - 1], fill=(255, 255, 255, 255))
        sp = sprite(n).resize((16 * s, 16 * s), Image.NEAREST)
        im.paste(sp, (x + s, s), sp)
    return im

def stack(ims, pad=12, bg=(198, 198, 198, 255)):
    W = max(i.width for i in ims) + 2 * pad; H = sum(i.height for i in ims) + pad * (len(ims) + 1)
    o = Image.new('RGBA', (W, H), bg); y = pad
    for i in ims: o.paste(i, (pad, y), i); y += i.height + pad
    return o

def sheet():
    mixed = ['crowbar', 'mc:iron_sword', 'box_cutter', 'mc:shears', 'rope', 'mc:lead', 'cloth_scrap', 'mc:string',
             'note', 'mc:paper', 'scrap_metal', 'mc:iron_ingot', 'backpack', 'mc:bundle']
    rows = [slot_row(OURS, 3), slot_row(['mc:' + r for r in REFS], 3), slot_row(mixed, 3), slot_row(OURS + ['mc:' + r for r in REFS], 1)]
    stack(rows).save(f'{BATCH}/sheet.png')

def hotbar():
    hb = Image.open(f'{VAN}/gui/sprites/hud/hotbar.png').convert('RGBA')
    bars = [['crowbar', 'mc:iron_sword', 'box_cutter', 'mc:shears', 'duct_tape', 'rope', 'mc:lead', 'valve_key', 'pipe_patch'],
            ['cloth_scrap', 'mc:paper', 'wallpaper_scrap', 'scrap_metal', 'mc:iron_ingot', 'note', 'backpack', 'mc:bundle', 'mc:string']]
    out = []
    for s in (1, 2, 3):
        for names in bars:
            b = hb.copy()
            for i, n in enumerate(names):
                sp = sprite(n); b.paste(sp, (3 + 20 * i, 3), sp)
            out.append(b.resize((b.width * s, b.height * s), Image.NEAREST))
    # a dim yellow office backdrop, like Level 0, behind the HUD
    stack(out, pad=10, bg=(92, 84, 52, 255)).save(f'{BATCH}/hotbar.png')

if __name__ == '__main__':
    sheet(); hotbar()
