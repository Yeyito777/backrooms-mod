"""In-game HUD mockups. Vanilla layout and sizes (GUI scale 3, 640x360), restyled to the mod."""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from base import *
from designs import A as RarA
from assets import OUT, RESEARCH
import numpy as np

S = 3; GW, GH = 640, 360
RA = RarA()
GOLD = (0xC8, 0xAA, 0x6E); GOLD_D = (0x4A, 0x40, 0x2C); EDGE = (0x22, 0x21, 0x20)
SAN = (0x8E, 0x6C, 0xE8); BLOOD = (0xB8, 0x16, 0x1C); WATER = (0x3C, 0x8C, 0xE6)
BG = os.path.join(RESEARCH, 'agent-2/final2/') + 'L0_wide.png'
HX, HY = GW // 2 - 91, GH - 22          # vanilla hotbar origin
def spr(p): return load('gui/sprites/hud/' + p + '.png')

# hotbar contents: (texture, count, rarity tier 0-5)
HOTBAR = [('iron_sword', 1, 0), ('bread', 6, 0), ('potion', 3, 1), None, ('trial_key', 1, 2),
          ('compass_16', 1, 3), None, ('flint', 4, 0), ('paper', 9, 0)]
SEL = 0

def ring(cv, x, y, w, h, col):
    rect(cv, x, y, x + w, y + 1, col); rect(cv, x, y + h - 1, x + w, y + h, col)
    rect(cv, x, y + 1, x + 1, y + h - 1, col); rect(cv, x + w - 1, y + 1, x + w, y + h - 1, col)

# ---------- 9x9 icons, same grid as vanilla hearts ----------
DROP = ['....#....',
        '...#o#...',
        '...#o#...',
        '..#ooo#..',
        '.#ooooo#.',
        '.#ooooo#.',
        '.#ooooo#.',
        '..#ooo#..',
        '...###...']
def icon(rows, fill, part=1.0, empty=(0x26, 0x24, 0x24), keep_right=False):
    """part = 1 full, 0.5 half (left half, or right half for rows that fill from the right), 0 empty container."""
    im = Image.new('RGBA', (9, 9)); p = im.load()
    hi = lerpc(fill, (255, 255, 255), 0.45); lo = mul(fill, 0.62)
    for y, r in enumerate(rows):
        for x, ch in enumerate(r):
            if ch == '#': p[x, y] = (0, 0, 0, 255)
            elif ch == 'o':
                on = part >= 1 or (part > 0 and (x >= 4 if keep_right else x <= 4))
                if not on: p[x, y] = empty + (255,)
                else: p[x, y] = (hi if (x, y) in [(3, 4), (3, 5)] else lo if y >= 6 or x >= 6 else fill) + (255,)
    return im
def row(cv, x, y, n, val, mk, right=False, shake=None):
    """Vanilla stat row: n icons, 8 px stride, val in halves. right=True fills from the right (like food)."""
    for i in range(n):
        part = 1.0 if val >= (i + 1) * 2 else 0.5 if val == i * 2 + 1 else 0.0
        xx = x - i * 8 if right else x + i * 8
        yy = y + (shake[i] if shake else 0)
        paste(cv, mk(part), xx, yy)
def hearts(part):   # always the hardcore look (owner, Dec 7): one life, no respawning
    c = spr('heart/container_hardcore'); im = c.copy()
    if part >= 1: im.alpha_composite(spr('heart/hardcore_full'))
    elif part > 0: im.alpha_composite(spr('heart/hardcore_half'))
    return im
def food(part):
    im = spr('food_empty').copy()
    if part >= 1: im.alpha_composite(spr('food_full'))
    elif part > 0: im.alpha_composite(spr('food_half'))
    return im
def thirst(part): return icon(DROP, WATER, part, keep_right=True)   # row fills from the right, like food
def blood(part): return icon(DROP, BLOOD, part, empty=(0x2A, 0x14, 0x14))

# ---------- hotbars ----------
def items(cv, tint=True):
    for i, s in enumerate(HOTBAR):
        if not s: continue
        tex, n, k = s; x, y = HX + 3 + i * 20, HY + 3
        if tint: RA.slot(cv, x, y, k, 0, 0)
        paste(cv, item(tex), x, y)
        if n > 1: count(cv, x, y, n)
def hotbar_vanilla(cv, tint=True):
    paste(cv, spr('hotbar'), HX, HY)
    items(cv, tint)
    paste(cv, spr('hotbar_selection'), HX - 1 + SEL * 20, HY - 1)
def hotbar_dark(cv, tint=True):
    rect(cv, HX, HY, HX + 182, HY + 22, (6, 6, 7, 205))
    ring(cv, HX, HY, 182, 22, (0, 0, 0, 255)); ring(cv, HX + 1, HY + 1, 180, 20, GOLD_D + (255,))
    for i in range(1, 9): rect(cv, HX + 1 + i * 20, HY + 2, HX + 2 + i * 20, HY + 20, EDGE + (255,))
    items(cv, tint)
    sx = HX - 1 + SEL * 20
    ring(cv, sx, HY - 1, 24, 24, (0, 0, 0, 255)); ring(cv, sx + 1, HY, 22, 22, GOLD + (255,))
    for cx, cy in [(sx + 1, HY), (sx + 22, HY), (sx + 1, HY + 21), (sx + 22, HY + 21)]:
        px(cv, cx, cy, lerpc(GOLD, (255, 255, 255), 0.4) + (255,))
def sanity_bar(cv, frac, y=GH - 29):
    x = HX; w = 182
    rect(cv, x, y, x + w, y + 5, (0, 0, 0, 230)); ring(cv, x, y, w, 5, GOLD_D + (255,))
    f = int((w - 2) * frac)
    vgrad(cv, x + 1, y + 1, x + 1 + f, y + 4, mul(SAN, 1.15) + (255,), mul(SAN, 0.55) + (255,))
    for t in range(1, 10): px(cv, x + t * w // 10, y + 1, (0, 0, 0, 160))

# ---------- frame ----------
def crosshair(cv):
    c = (235, 235, 235, 200)
    rect(cv, 319, 175, 320, 184, c); rect(cv, 315, 179, 324, 180, c)
def world(dark=1.0, fx=None):
    im = Image.open(BG).convert('RGB').resize((GW * S, GH * S), Image.LANCZOS)
    if dark != 1.0: im = Image.eval(im, lambda v: int(v * dark))
    im = im.convert('RGBA')
    if fx: fx(im)
    return im
def sanity_fx(amount):
    """Low sanity with no HUD element: the edges of the view close in and drain of colour."""
    def f(im):
        a = np.asarray(im).astype(np.float32)
        h, w = a.shape[:2]
        yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
        r = np.hypot((xx - w / 2) / (w / 2), (yy - h / 2) / (h / 2))
        m = np.clip((r - 0.35) / 0.75, 0, 1) ** 1.2 * amount
        g = a[..., :3].mean(axis=2, keepdims=True)
        a[..., :3] = (a[..., :3] * (1 - m[..., None] * 0.7) + g * m[..., None] * 0.7) * (1 - 0.75 * m[..., None])
        im.paste(Image.fromarray(np.clip(a, 0, 255).astype(np.uint8)))
    return f
def save(ui, bg, title, sub, out):
    img = bg.copy(); img.alpha_composite(ui.resize((GW * S, GH * S), Image.NEAREST))
    band = Image.new('RGBA', (GW, 16), (0x1A, 0x1A, 0x1E, 255))
    text(band, 6, 4, title, WHITE, bold=True); text(band, 6 + tw(title, True) + 8, 4, sub, (0x9A, 0x9A, 0xA2))
    full = Image.new('RGB', (GW * S, (GH + 16) * S))
    full.paste(band.resize((GW * S, 16 * S), Image.NEAREST), (0, 0)); full.paste(img.convert('RGB'), (0, 16 * S))
    d = f'{OUT}/hud' + ('' if out.startswith('B-') else '/alternatives')
    os.makedirs(d, exist_ok=True); full.save(f'{d}/{out}.png'); return full

# ---------- designs ----------
def hud_A():
    """Vanilla, plus one row. Untouched hotbar, hearts, hunger; thirst row over hunger; no XP bar; sanity only as an effect."""
    ui = Image.new('RGBA', (GW, GH)); crosshair(ui)
    hotbar_vanilla(ui)
    row(ui, HX, GH - 39, 10, 15, hearts)
    row(ui, HX + 182 - 9, GH - 39, 10, 12, food, right=True)
    row(ui, HX + 182 - 9, GH - 49, 10, 9, thirst, right=True)
    return save(ui, world(fx=sanity_fx(0.9)), 'HUD A  Vanilla + thirst',
                'vanilla sprites, thirst row over hunger, no XP; sanity is only the view closing in', 'A-vanilla-thirst')
def hud_B():
    """Same layout, restyled: dark hotbar with gold selection (inventory panel), sanity in the XP bar's place."""
    ui = Image.new('RGBA', (GW, GH)); crosshair(ui)
    hotbar_dark(ui)
    sanity_bar(ui, 0.62)
    row(ui, HX, GH - 39, 10, 15, hearts)
    row(ui, HX + 182 - 9, GH - 39, 10, 12, food, right=True)
    row(ui, HX + 182 - 9, GH - 49, 10, 9, thirst, right=True)
    return save(ui, world(), 'HUD B  Dark hotbar',
                'inventory panel style on the hotbar, sanity in the XP bar slot, vanilla hearts + hunger, thirst row', 'B-dark-hotbar')
def hud_C():
    """B's style, but hearts become blood and every row hides while full. Shown: bleeding + thirsty."""
    ui = Image.new('RGBA', (GW, GH)); crosshair(ui)
    hotbar_dark(ui)
    sanity_bar(ui, 0.62)
    row(ui, HX, GH - 39, 10, 11, blood, shake=[0, 1, 0, 0, -1, 0, 1, 0, 0, 0])
    # hunger is full -> hidden; thirst is low -> shown in hunger's place
    row(ui, HX + 182 - 9, GH - 39, 10, 7, thirst, right=True)
    return save(ui, world(), 'HUD C  Only what is wrong',
                'blood drops replace hearts; rows hide while full (hunger full here, so thirst takes its spot)', 'C-only-whats-wrong')

def sheet():
    ims = [hud_A(), hud_B(), hud_C()]
    # crops of the bottom-centre so the three can be compared side by side at real size
    crops = [im.crop((HX * S - 60, (GH + 16 - 62) * S, (HX + 182) * S + 60, (GH + 16) * S)) for im in ims]
    w = crops[0].width; h = crops[0].height
    out = Image.new('RGB', (w, h * 3 + 40), (10, 10, 11))
    for i, c in enumerate(crops): out.paste(c, (0, i * (h + 20)))
    out.save(f'{OUT}/hud/alternatives/compare-bottom.png')

if __name__ == '__main__':
    sheet(); print('ok')
