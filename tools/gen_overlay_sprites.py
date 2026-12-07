"""Dark-panel overlay sprites (original pixel art, drawn here; nothing copied from Minecraft): the plain tooltip, the
toasts and the boss bars, in the inventory panel style (near-black fill, black + dark-gold rings, gold corner studs).
They replace vanilla's sprites of the same names, so every plain tooltip / toast / boss bar picks them up.
Colours = DollPalette.REGULAR. Rarity tooltips keep their own tier frames (tools/gen_rarity_tooltips.py).
python3 tools/gen_overlay_sprites.py"""
import json, os
from PIL import Image

DST = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..',
                   'src/main/resources/assets/minecraft/textures/gui/sprites')
GOLD, GOLD_DARK, RING_IN, EDGE = (0xC8, 0xAA, 0x6E), (0x4A, 0x40, 0x2C), (0x14, 0x13, 0x12), (0x22, 0x21, 0x20)
PANEL = (7, 7, 8, 244)
SLOT = (4, 4, 5, 236)
BLACK = (0, 0, 0, 255)


def save(img, rel, scaling=None):
    path = os.path.join(DST, rel + '.png')
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)
    meta = path + '.mcmeta'
    if scaling:
        with open(meta, 'w') as f:
            json.dump({'gui': {'scaling': scaling}}, f, indent=4)
            f.write('\n')
    elif os.path.exists(meta):
        os.remove(meta)


def ring(p, x0, y0, x1, y1, col):  # inclusive box
    for x in range(x0, x1 + 1):
        p[x, y0] = col; p[x, y1] = col
    for y in range(y0, y1 + 1):
        p[x0, y] = col; p[x1, y] = col


def fill(p, x0, y0, x1, y1, col):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            p[x, y] = col


def studs(p, x0, y0, x1, y1):  # gold plus on each corner of the dark-gold ring
    for cx, cy in [(x0, y0), (x1, y0), (x0, y1), (x1, y1)]:
        for dx, dy in [(0, 0), (-1, 0), (1, 0), (0, -1), (0, 1)]:
            p[cx + dx, cy + dy] = GOLD + (255,)


def panel(w, h, inset=0):
    """Panel box: fill, black ring, dark-gold ring, inner ring, gold studs (as Draw.frame)."""
    im = Image.new('RGBA', (w, h), (0, 0, 0, 0)); p = im.load()
    a, b, c, d = inset, inset, w - 1 - inset, h - 1 - inset
    fill(p, a, b, c, d, PANEL)
    ring(p, a, b, c, d, BLACK)
    ring(p, a + 1, b + 1, c - 1, d - 1, GOLD_DARK + (255,))
    ring(p, a + 2, b + 2, c - 2, d - 2, RING_IN + (255,))
    studs(p, a + 1, b + 1, c - 1, d - 1)
    return im


def slot(im, x, y):  # dark slot behind a 16x16 item drawn at (x, y)
    p = im.load()
    fill(p, x - 1, y - 1, x + 16, y + 16, SLOT)
    ring(p, x - 1, y - 1, x + 16, y + 16, EDGE + (255,))


# --- tooltip: vanilla geometry (100x100, box from 8 to 91; text starts 12 in) ---
bg = Image.new('RGBA', (100, 100), (0, 0, 0, 0))
fill(bg.load(), 8, 8, 91, 91, PANEL)
save(bg, 'tooltip/background', {'type': 'nine_slice', 'width': 100, 'height': 100, 'border': 9})
fr = Image.new('RGBA', (100, 100), (0, 0, 0, 0)); q = fr.load()
ring(q, 8, 8, 91, 91, BLACK)
ring(q, 9, 9, 90, 90, GOLD_DARK + (255,))
ring(q, 10, 10, 89, 89, RING_IN + (255,))
studs(q, 9, 9, 90, 90)
save(fr, 'tooltip/frame', {'type': 'nine_slice', 'width': 100, 'height': 100, 'border': 11, 'stretch_inner': True})

# --- toasts ---
NINE = lambda w, h: {'type': 'nine_slice', 'width': w, 'height': h, 'border': 4}
for name in ('advancement', 'recipe'):  # fixed 160x32, item icon at (8, 8)
    im = panel(160, 32); slot(im, 8, 8)
    save(im, 'toast/' + name)
save(panel(160, 32), 'toast/tutorial', NINE(160, 32))
save(panel(160, 32), 'toast/now_playing', NINE(160, 32))
save(panel(160, 64), 'toast/system', NINE(160, 64))

# --- boss bars: 182x5; black ring, the colour's dark track inside; progress fills the inner 3 rows ---
COLOURS = {'pink': (0xD9, 0x60, 0x9E), 'blue': (0x4F, 0x8F, 0xE0), 'red': (0xE0, 0x4B, 0x3B),
           'green': (0x7F, 0xC8, 0x5F), 'yellow': (0xE0, 0xB4, 0x3A), 'purple': (0x8E, 0x6C, 0xE8),
           'white': (0xE8, 0xE2, 0xD4)}
mul = lambda c, k: tuple(min(255, int(v * k)) for v in c)
lerp = lambda a, b, t: tuple(int(round(x + (y - x) * t)) for x, y in zip(a, b))
for name, c in COLOURS.items():
    im = Image.new('RGBA', (182, 5), (0, 0, 0, 0)); p = im.load()
    ring(p, 0, 0, 181, 4, BLACK)
    fill(p, 1, 1, 180, 3, lerp(RING_IN, c, 0.12) + (255,))
    save(im, f'boss_bar/{name}_background')
    im = Image.new('RGBA', (182, 5), (0, 0, 0, 0)); p = im.load()
    for x in range(1, 181):
        p[x, 1] = lerp(c, (255, 255, 255), 0.25) + (255,)
        p[x, 2] = c + (255,)
        p[x, 3] = mul(c, 0.68) + (255,)
    save(im, f'boss_bar/{name}_progress')
for n in (6, 10, 12, 20):
    for part, alpha in (('background', 255), ('progress', 150)):
        im = Image.new('RGBA', (182, 5), (0, 0, 0, 0)); p = im.load()
        for i in range(1, n):
            x = 1 + round(i * 180 / n)
            for y in (1, 2, 3): p[x, y] = (0, 0, 0, alpha)
        save(im, f'boss_bar/notched_{n}_{part}')
print('ok')
