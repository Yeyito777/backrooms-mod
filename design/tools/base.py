import math, random
from PIL import Image, ImageFilter, ImageChops
from assets import ASSETS, OUT
T = ASSETS + '/textures/'
def load(p): return Image.open(T+p).convert('RGBA')

# ---------- font ----------
FONT = load('font/ascii.png')
GLY = {}; ADV = {}
for c in range(256):
    g = FONT.crop(((c % 16) * 8, (c // 16) * 8, (c % 16) * 8 + 8, (c // 16) * 8 + 8))
    a = g.getchannel('A'); bb = a.getbbox()
    w = bb[2] if bb else 0
    GLY[c] = a; ADV[c] = w + 1
ADV[32] = 4
def tw(s, bold=False):
    return sum(ADV.get(ord(ch), 6) + (1 if bold else 0) for ch in s) - 1 if s else 0
def solid(size, col):
    return Image.new('RGBA', size, tuple(col[:3]) + (255,))
def glyph_img(ch, col):
    m = GLY.get(ord(ch), GLY[63]); a = col[3] if len(col) > 3 else 255
    im = solid((8, 8), col)
    im.putalpha(m.point(lambda v: v * a // 255))
    return im
def text(cv, x, y, s, col, shadow=True, bold=False, shcol=None):
    def run(x0, y0, c):
        xx = x0
        for ch in s:
            if ch != ' ':
                g = glyph_img(ch, c)
                paste(cv, g, xx, y0)
                if bold: paste(cv, g, xx + 1, y0)
            xx += ADV.get(ord(ch), 6) + (1 if bold else 0)
    if shadow:
        sc = shcol or (col[0] // 4, col[1] // 4, col[2] // 4, col[3] if len(col) > 3 else 255)
        run(x + 1, y + 1, sc)
    run(x, y, col)

# ---------- drawing helpers ----------
def paste(cv, im, x, y):
    # alpha composite allowing negative / clipped coords
    W, H = cv.size; w, h = im.size
    sx, sy = max(0, -x), max(0, -y)
    ex, ey = min(w, W - x), min(h, H - y)
    if ex <= sx or ey <= sy: return
    cv.alpha_composite(im.crop((sx, sy, ex, ey)), (x + sx, y + sy))
def rect(cv, x0, y0, x1, y1, col):  # x1,y1 exclusive
    if x1 <= x0 or y1 <= y0: return
    c = tuple(col) if len(col) == 4 else tuple(col) + (255,)
    paste(cv, Image.new('RGBA', (x1 - x0, y1 - y0), c), x0, y0)
def px(cv, x, y, col): rect(cv, x, y, x + 1, y + 1, col)
def lerp(a, b, t): return a + (b - a) * t
def lerpc(c1, c2, t): return tuple(int(round(lerp(c1[i], c2[i], t))) for i in range(len(c1)))
def mul(c, k, a=None):
    r = tuple(max(0, min(255, int(v * k))) for v in c[:3])
    return r + ((a,) if a is not None else ())
def wa(c, a): return tuple(c[:3]) + (int(a),)
def vgrad(cv, x0, y0, x1, y1, ctop, cbot):
    h = y1 - y0
    for i in range(h):
        rect(cv, x0, y0 + i, x1, y0 + i + 1, lerpc(ctop, cbot, i / max(1, h - 1)))

# ---------- rarity ----------
RAR = [
    ('Common',    (0xFF, 0xFF, 0xFF)),
    ('Uncommon',  (0x5E, 0xD8, 0x4E)),
    ('Rare',      (0x45, 0x9C, 0xFF)),
    ('Epic',      (0xB2, 0x5B, 0xFF)),
    ('Legendary', (0xFF, 0x9B, 0x1C)),
    ('Mythical',  (0xFF, 0x36, 0x6A)),
]
GRAY = (0xAA, 0xAA, 0xAA); DGRAY = (0x55, 0x55, 0x55); WHITE = (255, 255, 255)
def myth_col(t):  # crimson <-> magenta shimmer for mythical in animated designs
    k = 0.5 + 0.5 * math.sin(t * 2 * math.pi)
    return lerpc((0xFF, 0x2E, 0x5A), (0xFF, 0x4F, 0xC8), k)

# ---------- items ----------
def item(name):
    if name == 'potion':
        b = load('item/potion.png'); o = load('item/potion_overlay.png')
        tint = solid(o.size, (0xE6, 0xD3, 0x9C)); o2 = ImageChops.multiply(o, tint); o2.putalpha(o.getchannel('A'))
        b.alpha_composite(o2); return b
    return load('item/' + name + '.png')
# ladder: (texture, display name, lore lines)
LADDER = [
    ('paper', 'Wallpaper Scrap', ['Damp. Smells like old carpet.']),
    ('potion', 'Almond Water', ['Restores 4 Sanity']),
    ('trial_key', 'Level 1 Keycard', ['Opens: Maintenance doors']),
    ('compass_16', 'Noclip Compass', ['Points toward the nearest', 'weak spot in reality']),
    ('clock_00', 'Stopped Clock', ['It is always 3:33 here.']),
    ('ominous_trial_key', 'Key to the Exit', ['It fits a door you', 'have not found yet.']),
]
# inventory contents: slot index -> (texture, count, rarity tier index into LADDER or -1 common filler)
INV = {
    0: ('paper', 23, 0), 1: ('stick', 8, -1), 2: ('flint', 4, -1), 3: ('leather', 5, -1),
    5: ('glass_bottle', 6, -1), 6: ('compass_16', 1, 3), 7: ('map', 1, -1),
    9: ('iron_ingot', 2, -1), 10: ('bread', 14, -1), 12: ('potion', 2, 1),
    15: ('clock_00', 1, 4), 17: ('ominous_trial_key', 1, 5),
    19: ('stick', 3, -1), 20: ('paper', 9, 0),
    27: ('iron_sword', 1, -1), 28: ('bread', 6, -1), 29: ('potion', 3, 1), 31: ('trial_key', 1, 2),
    34: ('flint', 1, -1),
}
def inv_tier(t): return 0 if t < 0 else t
HOVER = 17  # mythical key

G54 = load('gui/container/generic_54.png')
PANEL = Image.new('RGBA', (176, 98)); PANEL.alpha_composite(G54.crop((0, 0, 176, 4)), (0, 0)); PANEL.alpha_composite(G54.crop((0, 128, 176, 222)), (0, 4))
def slot_pos(i):  # item top-left inside PANEL
    if i < 27: return 8 + (i % 9) * 18, 16 + (i // 9) * 18
    return 8 + (i - 27) * 18, 74
SLOT = load('gui/sprites/container/slot.png')
HL_BACK = load('gui/sprites/container/slot_highlight_back.png')
HL_FRONT = load('gui/sprites/container/slot_highlight_front.png')

def count(cv, x, y, n):
    if n > 1:
        s = str(n); text(cv, x + 17 - tw(s), y + 9, s, WHITE)

def vanilla_tooltip_box(cv, x, y, w, h, bg=(16, 0, 16, 240), top=(80, 0, 255, 80), bot=(40, 0, 127, 80)):
    rect(cv, x - 3, y - 4, x + w + 3, y - 3, bg)
    rect(cv, x - 4, y - 3, x + w + 4, y + h + 3, bg)
    rect(cv, x - 3, y + h + 3, x + w + 3, y + h + 4, bg)
    # frame
    rect(cv, x - 3, y - 3, x + w + 3, y - 2, top)
    rect(cv, x - 3, y + h + 2, x + w + 3, y + h + 3, bot)
    for i in range(h + 4):
        yy = y - 2 + i
        if yy >= y + h + 2: break
        c = lerpc(top, bot, i / max(1, h + 3))
        px(cv, x - 3, yy, c); px(cv, x + w + 2, yy, c)

def lines_h(n): return 8 + (n - 1) * 10 + (2 if n > 1 else 0)

def build_sheet(design, frames=1, scale=3, out='x'):
    """design: object with .title, .sub, .slot(cv,x,y,tier,t,seed), .tooltip(cv,x,y,tier,name,lore,t) -> (w,h) ,
       .measure(tier,name,lore) -> (w,h)"""
    W = 474
    imgs = []
    for f in range(frames):
        t = f / frames
        cv = Image.new('RGBA', (W + 80, 400), (0x26, 0x26, 0x2C, 255))
        text(cv, 8, 6, design.title, WHITE, bold=True)
        text(cv, 8 + tw(design.title, True) + 8, 6, design.sub, (0x9A, 0x9A, 0xA2))
        # inventory panel
        ox, oy = 8, 24
        paste(cv, PANEL, ox, oy)
        text(cv, ox + 8, oy + 6, 'Inventory', (0x40, 0x40, 0x40), shadow=False)
        for i, (tex, n, tr) in INV.items():
            x, y = slot_pos(i); x += ox; y += oy
            design.slot(cv, x, y, inv_tier(tr), t, i)
            if i == HOVER: paste(cv, HL_BACK, x - 4, y - 4)
            design.icon(cv, item(tex), x, y, inv_tier(tr), t, i)
            count(cv, x, y, n)
            if i == HOVER: paste(cv, HL_FRONT, x - 4, y - 4)
        # hovered tooltip
        hx, hy = slot_pos(HOVER); hx += ox; hy += oy
        tex, name, lore = LADDER[5]
        design.tooltip(cv, hx + 18, hy - 10, 5, name, lore, t)
        # tier ladder
        ly = 136
        text(cv, 8, ly, 'Tiers', (0x9A, 0x9A, 0xA2))
        for k, (tex, name, lore) in enumerate(LADDER):
            sx = 8 + k * 77; sy = ly + 14
            paste(cv, SLOT, sx - 1, sy - 1)
            design.slot(cv, sx, sy, k, t, 100 + k)
            design.icon(cv, item(tex), sx, sy, k, t, 100 + k)
            lab = RAR[k][0]
            text(cv, sx + 22, sy + 4, lab, design.label_col(k, t))
        # tooltips grid 3x2
        ty = ly + 44
        ws = [design.measure(k, LADDER[k][1], LADDER[k][2])[0] for k in range(6)]
        cols = [10]; cols.append(cols[0] + max(ws[0], ws[3]) + 22); cols.append(cols[1] + max(ws[1], ws[4]) + 22)
        hs = [design.measure(k, LADDER[k][1], LADDER[k][2])[1] for k in range(6)]
        rowh = [max(hs[0:3]), max(hs[3:6])]
        for k in range(6):
            tex, name, lore = LADDER[k]
            cx = cols[k % 3]; cy = ty + (0 if k < 3 else rowh[0] + 18)
            design.tooltip(cv, cx, cy, k, name, lore, t)
        Hh = ty + rowh[0] + rowh[1] + 30
        Wc = max(W, cols[2] + max(ws[2], ws[5]) + 12, 8 + tw(design.title, True) + 8 + tw(design.sub) + 10)
        cv = cv.crop((0, 0, Wc, Hh)).convert('RGB'); W2 = Wc
        imgs.append(cv.resize((W2 * scale, Hh * scale), Image.NEAREST))
    imgs[0].save(f'{OUT}/rarity/{out}.png')
    if frames > 1:
        pal = [im.quantize(colors=255, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE) for im in imgs]
        pal[0].save(f'{OUT}/rarity/{out}.gif', save_all=True, append_images=pal[1:], duration=70, loop=0, disposal=1)
    return imgs[0]

class Base:
    title = ''; sub = ''
    def slot(self, cv, x, y, tier, t, seed): pass
    def icon(self, cv, im, x, y, tier, t, seed): paste(cv, im, x, y)
    def label_col(self, k, t): return RAR[k][1] if k else GRAY
    def lines(self, tier, name, lore): return [(name, RAR[tier][1])] + [(l, GRAY) for l in lore]
    def measure(self, tier, name, lore):
        L = self.lines(tier, name, lore)
        return max(tw(s) for s, c in L), lines_h(len(L))
    def tooltip(self, cv, x, y, tier, name, lore, t):
        L = self.lines(tier, name, lore); w, h = self.measure(tier, name, lore)
        vanilla_tooltip_box(cv, x, y, w, h)
        yy = y
        for i, (s, c) in enumerate(L):
            text(cv, x, yy, s, c); yy += 12 if i == 0 else 10
