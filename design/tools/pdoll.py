"""Paper-doll inventory screen with tabs: Inventory, Health, Level (compass), Codex (book). Diablo / PoE styling."""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from inv import *
from assets import OUT
import numpy as np

# ---------- palette ----------
GOOD = (0x7F, 0xC8, 0x5F); WARN = (0xE0, 0xA0, 0x3A); BAD = (0xE0, 0x4B, 0x3B)
MAGIC = (0x88, 0x88, 0xFF); SAN = (0x8E, 0x6C, 0xE8)
# One design, two lighting states: the palette follows the light level where the player stands.
LIGHTS = {
    'regular': dict(GOLD=(0xC8, 0xAA, 0x6E), GOLD_D=(0x4A, 0x40, 0x2C), EDGE=(0x22, 0x21, 0x20),
                    TAN=(0x9A, 0x8F, 0x7A), TAN_D=(0x6E, 0x66, 0x58), VAL=(0xE8, 0xE2, 0xD4),
                    PANEL_BG=(7, 7, 8, 244), RING_IN=(0x14, 0x13, 0x12), SLOT_BG=(4, 4, 5, 236), TAB_BG=(5, 5, 6, 225)),
    'low':     dict(GOLD=(0xB0, 0x95, 0x60), GOLD_D=(0x36, 0x2E, 0x20), EDGE=(0x16, 0x15, 0x14),
                    TAN=(0x84, 0x7B, 0x69), TAN_D=(0x5A, 0x53, 0x47), VAL=(0xCF, 0xC9, 0xBC),
                    PANEL_BG=(3, 3, 3, 250), RING_IN=(0x0C, 0x0B, 0x0A), SLOT_BG=(2, 2, 2, 245), TAB_BG=(2, 2, 2, 235)),
}
LIGHT = 'regular'
def set_light(mode):
    global LIGHT; LIGHT = mode; globals().update(LIGHTS[mode])
set_light('regular')

def frame(cv, x, y, w, h, bg=None):
    rect(cv, x, y, x + w, y + h, bg or PANEL_BG)
    ring(cv, x, y, w, h, (0, 0, 0, 255)); ring(cv, x + 1, y + 1, w - 2, h - 2, GOLD_D + (255,))
    ring(cv, x + 2, y + 2, w - 4, h - 4, RING_IN + (255,))
    for cx, cy in [(x + 1, y + 1), (x + w - 2, y + 1), (x + 1, y + h - 2), (x + w - 2, y + h - 2)]:
        for dx, dy in [(0, 0), (-1, 0), (1, 0), (0, -1), (0, 1)]: px(cv, cx + dx, cy + dy, GOLD + (255,))
def divider(cv, x0, x1, y):
    rect(cv, x0, y, x1, y + 1, EDGE + (255,))
    m = (x0 + x1) // 2
    for dx, dy in [(0, -1), (-1, 0), (0, 0), (1, 0), (0, 1)]: px(cv, m + dx, y + dy, GOLD_D + (255,))
def header(cv, x, y, s, col=GOLD): text(cv, x, y, s, col, bold=True, shcol=(0, 0, 0))
def rtext(cv, xr, y, s, col, **k): text(cv, xr - tw(s, k.get('bold', False)), y, s, col, **k)
def ctext(cv, xc, y, s, col, **k): text(cv, xc - tw(s, k.get('bold', False)) // 2, y, s, col, **k)
def big(cv, x, y, s, col, k=2):
    t = Image.new('RGBA', (tw(s, True) + 2, 10)); text(t, 0, 0, s, col, bold=True, shcol=(0, 0, 0))
    paste(cv, t.resize((t.width * k, t.height * k), Image.NEAREST), x, y)
def bar(cv, x, y, w, frac, col, h=4):
    rect(cv, x - 1, y - 1, x + w + 1, y + h + 1, (0, 0, 0, 255)); ring(cv, x - 1, y - 1, w + 2, h + 2, EDGE + (255,))
    rect(cv, x, y, x + w, y + h, (0x12, 0x11, 0x10, 255))
    f = int(w * frac)
    vgrad(cv, x, y, x + f, y + h, mul(col, 1.15) + (255,), mul(col, 0.6) + (255,))
    if f > 0: rect(cv, x, y, x + f, y + 1, wa(lerpc(col, (255, 255, 255), 0.4), 200))
def stat(cv, x, y, w, label, value, vcol=VAL):
    text(cv, x, y, label, TAN); rtext(cv, x + w, y, value, vcol)
def chip(cv, x, y, s, col):
    w = tw(s) + 12
    rect(cv, x, y, x + w, y + 11, mul(col, 0.18) + (255,)); ring(cv, x, y, w, 11, mul(col, 0.7) + (255,))
    rect(cv, x + 3, y + 4, x + 6, y + 7, col + (255,))
    text(cv, x + 9, y + 2, s, lerpc(col, (255, 255, 255), 0.35))
    return w
def pslot(cv, x, y):  # PoE-ish dark slot
    rect(cv, x - 1, y - 1, x + 17, y + 17, SLOT_BG); ring(cv, x - 1, y - 1, 18, 18, EDGE + (255,))

def orb(cv, cx, cy, r, frac, col, t=0.0):
    hi = lerpc(col, (255, 255, 255), 0.35); lo = mul(col, 0.35)
    level = cy + r - int(2 * r * frac)
    for yy in range(cy - r - 2, cy + r + 3):
        for xx in range(cx - r - 2, cx + r + 3):
            d = math.hypot(xx - cx + 0.5, yy - cy + 0.5)
            if d <= r:
                wave = int(round(math.sin((xx + t * 20) * 0.5)))
                if yy >= level + wave:
                    k = (yy - (cy - r)) / (2 * r)
                    c = lerpc(hi, lo, k * 0.9)
                    if d > r - 3: c = mul(c, 0.7)
                    if yy == level + wave: c = lerpc(c, (255, 255, 255), 0.35)
                    px(cv, xx, yy, c + (255,))
                else:
                    px(cv, xx, yy, (10, 8, 8, 255))
            elif d <= r + 1.2: px(cv, xx, yy, GOLD_D + (255,))
            elif d <= r + 2.3: px(cv, xx, yy, (0, 0, 0, 255))
    # glass highlight
    for a in range(200, 260, 4):
        ang = math.radians(a)
        px(cv, int(cx + math.cos(ang) * (r - 4)), int(cy + math.sin(ang) * (r - 4)), (255, 255, 255, 110))
    px(cv, cx - r // 2 + 1, cy - r // 2, (255, 255, 255, 160))

# ---------- the doll + tabs (shared) ----------
TABS = [('bundle', 'inventory'), ('clock_00', 'health'), ('compass_16', 'level'), ('written_book', 'codex')]
PX, PY, PW, PH = 300, 62, 268, 256
MX, FEET, MH = 168, 296, 176
def doll_screen(tab, injured=False):
    sc = Screen(blur=2.6, dark=0.42); cv = sc.fg
    mx, feet = MX, FEET
    def spot(img, ph):
        if ph != 'pre': return
        g = Image.new('RGBA', img.size)
        if LIGHT == 'low':   # faint pool of light on the floor under the doll
            ImageDraw.Draw(g).ellipse(((mx - 60) * S, (feet - 14) * S, (mx + 60) * S, (feet + 14) * S), fill=(255, 240, 200, 26))
            img.alpha_composite(g.filter(ImageFilter.GaussianBlur(14 * S)))
        else:
            ImageDraw.Draw(g).ellipse(((mx - 70) * S, (feet - 190) * S, (mx + 70) * S, (feet + 16) * S), fill=(255, 236, 170, 46))
            img.alpha_composite(g.filter(ImageFilter.GaussianBlur(30 * S)))
    sc.post.append(spot)
    if injured: sc.post.append(injured_doll)
    else: sc.models.append((mx, feet, MH, -0.35, 0.12, None, True, None))
    if LIGHT == 'low': sc.post.append(dim_world)
    lx, rx = mx - 86, mx + 70
    for i, a in enumerate(ARMOR): gear(cv, lx, 104 + i * 24, a, pslot)
    right = [('slot/shield', None), ('lantern', None), ('bundle', ('bundle', 2)), ('name_tag', None)]
    for i, (a, w) in enumerate(right): gear(cv, rx, 104 + i * 24, a, pslot, worn=w)
    for i, (icon, name) in enumerate(TABS):
        tx = PX + 6 + i * 28; sel = name == tab
        ty = PY - 22
        rect(cv, tx, ty, tx + 26, PY + (2 if sel else 0), PANEL_BG[:3] + (250,) if sel else TAB_BG)
        ring(cv, tx, ty, 26, 23 + (2 if sel else 0), (GOLD_D if sel else EDGE) + (255,))
        im = item(icon); g = im.copy()
        if not sel: g.putalpha(im.getchannel('A').point(lambda v: v * 120 // 255))
        paste(cv, g, tx + 5, ty + 4)
    frame(cv, PX, PY, PW, PH)
    sel_i = [n for _, n in TABS].index(tab); tx = PX + 6 + sel_i * 28
    rect(cv, tx + 1, PY, tx + 25, PY + 3, PANEL_BG[:3] + (255,))
    return sc, cv
def dim_world(img, ph):
    """Title-screen darkness: world and doll sit in black, one soft overhead light falls on the doll."""
    if ph != 'mid': return
    w, h = img.size
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32) / S
    d = ((xx - MX) / 90.0) ** 2 + ((yy - (FEET - 175)) / 165.0) ** 2   # light source above the head
    light = 0.05 + 0.70 * np.exp(-d * 1.7)
    a = np.asarray(img).astype(np.float32)
    a[..., :3] *= light[..., None]
    img.paste(Image.fromarray(np.clip(a, 0, 255).astype(np.uint8)))
def compose(sc, title, sub, out):
    d = f'{OUT}/inventory/paper-doll' + ('/low-light' if LIGHT == 'low' else '')
    os.makedirs(d, exist_ok=True)
    title = title.replace('Paper Doll v3', 'Paper Doll' + (' (low light)' if LIGHT == 'low' else ''))
    sc.compose(title, sub, '__tmp')
    os.replace(f'{OUT}/inventory/inv-__tmp.png', f'{d}/{out}.png')

IX, IY, IW = PX + 12, PY + 10, PW - 24   # inner content box

# ---------- injuries on the doll (Casualties: Unknown style) ----------
def _shape(w, h, fill_fn, color_fn):
    im = Image.new('RGBA', (w + 2, h + 2)); p = im.load()
    F = {(x, y) for y in range(h) for x in range(w) if fill_fn(x, y)}
    for (x, y) in F: p[x + 1, y + 1] = color_fn(x, y) + (255,)
    for y in range(-1, h + 1):
        for x in range(-1, w + 1):
            if (x, y) in F: continue
            if any((x + dx, y + dy) in F for dx, dy in [(-1, 0), (1, 0), (0, -1), (0, 1)]): p[x + 1, y + 1] = (10, 6, 6, 255)
    return im
def icon_bone():
    def inside(x, y):
        left = (math.hypot(x - 1.5, y - 3) < 1.7 or math.hypot(x - 1.5, y - 7) < 1.7 or (1 <= x <= 6 and 4 <= y <= 6)) and x <= 6
        jag_l = (x == 7 and y == 4)
        right = (math.hypot(x - 13.5, y - 2) < 1.7 or math.hypot(x - 13.5, y - 6) < 1.7 or (9 <= x <= 14 and 3 <= y <= 5)) and x >= 9
        jag_r = (x == 8 and y == 5)
        return left or right or jag_l or jag_r
    def col(x, y):
        bone = (236, 228, 205); shade = (176, 164, 138)
        low = (y >= 6 and x <= 7) or (y >= 5 and x >= 8)
        if x in (6, 7, 8, 9) and ((x + y) % 2 == 0): return (150, 20, 18)
        return shade if low else bone
    return _shape(16, 10, inside, col)
def icon_drop():
    def inside(x, y):
        if math.hypot(x - 4.5, y - 8.5) < 4.3: return True
        return 1 <= y <= 8 and abs(x - 4.5) <= (y - 1) * 0.55
    def col(x, y):
        if (x, y) in [(3, 7), (2, 8), (2, 9), (3, 6)]: return (255, 140, 130)
        if x + y > 14: return (110, 6, 8)
        return (196, 18, 20)
    return _shape(9, 13, inside, col)
def icon_rot():
    r = random.Random(5)
    bumps = [(3, 3, 2.6), (8, 2.5, 2.4), (10.5, 7, 2.4), (6, 6.5, 4.2), (2.5, 8.5, 2.3)]
    spots = {(r.randrange(1, 12), r.randrange(1, 10)) for _ in range(9)}
    def inside(x, y): return any(math.hypot(x - bx, y - by) < br for bx, by, br in bumps)
    def col(x, y):
        if (x, y) in [(3, 2), (8, 1), (10, 6)]: return (232, 220, 120)
        if (x, y) in spots: return (58, 74, 22)
        return (128, 150, 52) if y < 7 else (94, 112, 38)
    return _shape(13, 11, inside, col)

def injured_doll(img, ph):
    if ph != 'mid': return
    k = 6  # screen px per icon pixel (2 GUI px)
    pose = {2: player.rot_z(-0.16) @ player.rot_x(-0.12)}
    offs = {2: (-0.6, -2.2, 0)}
    stains = {2: [((95, 8, 8), 0.5, 1, 0.8), ((38, 3, 3), 0.2, 2, 0.9)],
              5: [((86, 98, 44), 0.5, 3, 0.5), ((36, 46, 22), 0.2, 4, 0.5)]}
    m, ids = player.render(MH * S, yaw=-0.35, pitch=0.12, pose=pose, stains=stains, offsets=offs, return_ids=True)
    X = int(MX * S - m.width / 2); Y = int(FEET * S - m.height * 0.97); floor = FEET * S
    sh = Image.new('RGBA', (int(MH * S * 0.55), int(MH * S * 0.09)))
    ImageDraw.Draw(sh).ellipse((0, 0, sh.width - 1, sh.height - 1), fill=(0, 0, 0, 150))
    sh = sh.filter(ImageFilter.GaussianBlur(MH * S * 0.02)); img.alpha_composite(sh, (int(MX * S - sh.width / 2), int(floor - sh.height / 2)))
    ys, xs = np.where(ids == 2)
    hy = int(ys.max()); hx = int(xs[ys > hy - 12].mean())
    sx, sy = X + hx, Y + hy
    # pool under the hand (drawn in 3px blocks to stay on the GUI pixel grid)
    pool = Image.new('RGBA', img.size); d = ImageDraw.Draw(pool)
    for (cx, w, hgt, c) in [(sx - 4, 58, 13, (62, 4, 6, 235)), (sx + 10, 30, 8, (92, 8, 10, 235))]:
        for yy in range(-hgt, hgt + 1, S):
            hw = int(w * math.sqrt(max(0, 1 - (yy / hgt) ** 2)) / S) * S
            d.rectangle((cx - hw, floor + 6 + yy, cx + hw, floor + 6 + yy + S - 1), fill=c)
    img.alpha_composite(pool)
    paste(img, m, X, Y)
    # drips from the hand to the floor
    dr = ImageDraw.Draw(img)
    for (ox, y0, y1, w) in [(0, 0, 5, 2), (S, 0, 2, 1), (0, 9, 12, 2), (-S, 17, 20, 2), (S, 25, 27, 1)]:
        for yy in range(y0, y1):
            c = (120, 8, 10, 255) if yy % 3 else (150, 14, 16, 255)
            dr.rectangle((sx + ox - S, sy + yy * S, sx + ox - S + w * S - 1, sy + yy * S + S - 1), fill=c)
    # big condition icons over the limbs
    def put(icon, cx, cy):
        big = icon.resize((icon.width * k, icon.height * k), Image.NEAREST)
        img.alpha_composite(big, (int(cx - big.width / 2), int(cy - big.height / 2)))
    ys, xs = np.where(ids == 2)
    put(icon_bone(), X + xs.mean(), Y + ys.min() + (ys.max() - ys.min()) * 0.35)
    put(icon_drop(), X + xs.mean() + 26, Y + ys.min() + (ys.max() - ys.min()) * 0.78)
    ys, xs = np.where(ids == 5)
    put(icon_rot(), X + xs.mean() + 6, Y + ys.min() + (ys.max() - ys.min()) * 0.55)

# ---------- tab 1: inventory (13-wide) ----------
INV13 = {}
for i, v in INV2.items():
    if i < 27: INV13[(i // 9) * 13 + i % 9] = v
INV13.update({10: ('bread', 3, -1), 24: ('flint', 2, -1), 35: ('glass_bottle', 1, -1), 38: ('stick', 5, -1)})
HOT = {i - 27: v for i, v in INV2.items() if i >= 27}
def grid13(cv, x, y, hover=None):
    cells = [((x + (i % 13) * 18, y + (i // 13) * 18), INV13.get(i), ('m', i)) for i in range(39)]
    hx0 = x + (13 - 9) * 9
    cells += [((hx0 + j * 18, y + 58), HOT.get(j), ('h', j)) for j in range(9)]
    for (sx, sy), it, key in cells:
        pslot(cv, sx, sy)
        if it:
            tex, n, tr = it; k = inv_tier(tr)
            RA.slot(cv, sx, sy, k, 0, 0)
            if key == hover: paste(cv, HL_BACK, sx - 4, sy - 4)
            paste(cv, item(tex), sx, sy); count(cv, sx, sy, n)
            if key == hover: paste(cv, HL_FRONT, sx - 4, sy - 4)
    return x, y
def tab_inventory():
    sc, cv = doll_screen('inventory')
    gx = PX + (PW - 234) // 2; gy = PY + PH - 12 - 76
    dashed(cv, IX, IY, IX + IW, gy - 8, (0x4A, 0x40, 0x2C, 140))
    grid13(cv, gx, gy, hover=('m', 19))
    tooltip_at(sc.top, gx + 7 * 18 + 16, gy + 18 - 12, 4)
    compose(sc, 'Paper Doll v3 / Inventory', '13 x 3 inventory, hotbar stays 9', '1-inventory')

# ---------- tab 2: health ----------
def tab_health():
    sc, cv = doll_screen('health', injured=True)
    oy = IY + 24
    orb(cv, IX + 24, oy, 21, 3.9 / 5.0, (0xC8, 0x1E, 0x1E))
    orb(cv, IX + IW - 24, oy, 21, 0.62, SAN)
    ctext(cv, IX + 24, oy + 26, 'Blood', TAN); ctext(cv, IX + 24, oy + 36, '3.9 L', VAL)
    ctext(cv, IX + IW - 24, oy + 26, 'Sanity', TAN); ctext(cv, IX + IW - 24, oy + 36, '62%', SAN)
    cx0, cw = IX + 54, IW - 108
    for j, (l, v, c) in enumerate([('Heart', '112 bpm', WARN), ('Pressure', '98/61', WARN), ('Oxygen', '96%', VAL), ('Conscious', '100%', VAL)]):
        stat(cv, cx0, oy - 20 + j * 11, cw, l, v, c)
    y = oy + 50
    divider(cv, IX, IX + IW, y)
    y += 7; hw = (IW - 14) // 2
    rows = [('Hunger', 0.54, '54%', WARN), ('Thirst', 0.71, '71%', (0x5A, 0xA8, 0xE8)),
            ('Fatigue', 0.30, '30%', TAN), ('Warmth', 0.80, '36.1 C', GOOD)]
    for j, (l, f, v, c) in enumerate(rows):
        x = IX + (j % 2) * (hw + 14); yy = y + (j // 2) * 18
        stat(cv, x, yy, hw, l, v, VAL); bar(cv, x, yy + 10, hw, f, c, 3)
    y += 42
    dashed(cv, IX, y, IX + IW, PY + PH - 10, (0x4A, 0x40, 0x2C, 140))
    compose(sc, 'Paper Doll v3 / Health', 'injuries live on the doll: big icons over the limb, blood, a sagging arm, rot', '2-health')

# ---------- tab 3: level (compass) ----------
def minimap(cv, x, y, w, h, seed=7):
    rect(cv, x, y, x + w, y + h, (3, 3, 3, 255)); ring(cv, x - 1, y - 1, w + 2, h + 2, EDGE + (255,))
    r = random.Random(seed); cs = 8
    cols, rows = w // cs, h // cs
    pcx, pcy = cols // 2 + 1, rows // 2
    for j in range(rows):
        for i in range(cols):
            d = math.hypot(i - pcx, (j - pcy) * 1.2)
            vis = max(0.0, 1 - d / 9.5)
            if vis <= 0.02 and r.random() > 0.15: continue
            a = int(40 + 200 * vis)
            X, Y = x + i * cs, y + j * cs
            rect(cv, X, Y, X + cs, Y + cs, (0x3A, 0x31, 0x18, int(a * 0.45)))
            if r.random() < 0.35: rect(cv, X, Y, X + cs + 1, Y + 1, GOLD + (a,))
            if r.random() < 0.35: rect(cv, X, Y, X + 1, Y + cs + 1, GOLD + (a,))
            if r.random() < 0.12: rect(cv, X + 3, Y + 3, X + 5, Y + 5, GOLD + (a,))
    # explored path
    pts = [(pcx, pcy), (pcx - 2, pcy), (pcx - 2, pcy + 2), (pcx - 6, pcy + 2), (pcx - 6, pcy - 1), (pcx - 9, pcy - 1)]
    for (a1, b1), (a2, b2) in zip(pts, pts[1:]):
        for s in range(0, 41):
            t = s / 40; X = x + int((a1 + (a2 - a1) * t) * cs) + 4; Y = y + int((b1 + (b2 - b1) * t) * cs) + 4
            if s % 3 == 0: px(cv, X, Y, (0xE8, 0xD8, 0xA8, 170))
    # exit marker
    ex, ey = x + (pcx + 7) * cs + 2, y + (pcy - 3) * cs + 1
    rect(cv, ex, ey, ex + 5, ey + 7, GOOD + (255,)); rect(cv, ex + 1, ey + 1, ex + 4, ey + 7, (0x20, 0x40, 0x18, 255))
    # unknown marker
    text(cv, x + (pcx - 10) * cs + 2, y + (pcy + 3) * cs, '?', WARN)
    # player arrow
    PX0, PY0 = x + pcx * cs + 4, y + pcy * cs + 4
    for j, row in enumerate(["..o..", ".ooo.", "ooooo", "oo.oo"]):
        for i, ch in enumerate(row):
            if ch == 'o': px(cv, PX0 - 2 + i, PY0 - 2 + j, (255, 255, 255, 255))
    # north tick
    ctext(cv, x + w - 7, y + 3, 'N', GOLD)
def tab_level():
    sc, cv = doll_screen('level')
    big(cv, IX, IY - 1, 'LEVEL 0', GOLD)
    text(cv, IX + tw('LEVEL 0', True) * 2 + 10, IY + 7, 'The Lobby', TAN)
    minimap(cv, IX, IY + 26, IW, 160)
    y = IY + 196
    for name, st, c in [('Level 1', '340 m NE', GOOD), ('Level 2', 'Rumoured', WARN), ('? ? ?', '', TAN_D)]:
        rect(cv, IX, y + 2, IX + 4, y + 6, c + (255,))
        text(cv, IX + 8, y, name, VAL if c != TAN_D else TAN_D)
        if st: rtext(cv, IX + IW, y, st, c)
        y += 11
    compose(sc, 'Paper Doll v3 / Level', 'name, map, exits', '3-level')

# ---------- tab 4: codex (book) ----------
ICONS = {
 'smiler': ["................",
            "................",
            "...ww......ww...",
            "...ww......ww...",
            "................",
            "................",
            "..w..........w..",
            "..ww........ww..",
            "...wwwwwwwwww...",
            "...w.w.w.w.w.w..",
            "....wwwwwwww....",
            "................"],
 'hound': ["................",
           "...........dd...",
           "..........dddd..",
           "..........drdd..",
           "..ddddddddddd...",
           ".ddddddddddd....",
           ".dddddddddd.....",
           ".dd.dd..dd.d....",
           ".d..d...d..d....",
           ".d..d...d..d....",
           "................"],
 'partygoer': ["................",
               ".....yyyyyy.....",
               "...yyyyyyyyyy...",
               "..yyykyyyykyyy..",
               "..yyykyyyykyyy..",
               ".yyyyyyyyyyyyyy.",
               ".ykyyyyyyyyyyky.",
               ".yykkyyyyyykkyy.",
               "..yyykkkkkkyyy..",
               "...yyyyyyyyyy...",
               ".....yyyyyy.....",
               "................"],
}
PAL = {'w': (240, 240, 235), 'd': (60, 58, 62), 'r': (220, 40, 30), 'y': (240, 205, 40), 'k': (30, 25, 20)}
def icon_img(name, scale=1):
    rows = ICONS[name]; im = Image.new('RGBA', (16, 16))
    off = (16 - len(rows)) // 2
    for j, row in enumerate(rows):
        for i, ch in enumerate(row):
            if ch in PAL: im.putpixel((i, j + off), PAL[ch] + (255,))
    return im.resize((16 * scale, 16 * scale), Image.NEAREST)
def skull(cv, x, y, on):
    c = BAD if on else (0x2C, 0x2A, 0x28)
    for j, row in enumerate([".ooo.", "ooooo", "o.o.o", "ooooo", ".o.o."]):
        for i, ch in enumerate(row):
            if ch == 'o': px(cv, x + i, y + j, c + (255,))
def tab_codex():
    sc, cv = doll_screen('codex')
    cats = ['Items', 'Entities', 'Levels', 'Notes']; x = IX
    for c in cats:
        sel = c == 'Entities'
        text(cv, x, IY, c, GOLD if sel else TAN_D, bold=sel)
        if sel: rect(cv, x, IY + 10, x + tw(c, True), IY + 11, GOLD + (255,))
        x += tw(c, sel) + 12
    gy = IY + 20; n = 13
    gx0 = IX + (IW - n * 18) // 2 + 1
    seen = ['smiler', 'hound', 'partygoer']
    for k in range(26):
        x, y = gx0 + (k % n) * 18, gy + (k // n) * 18
        pslot(cv, x, y)
        if k < 3:
            paste(cv, icon_img(seen[k]), x, y)
            if k == 0: ring(cv, x - 1, y - 1, 18, 18, GOLD + (255,))
        else:
            ctext(cv, x + 8, y + 4, '?', (0x2C, 0x2A, 0x28))
    y = gy + 46
    frame(cv, IX, y, 52, 52, (3, 3, 3, 255))
    g = Image.new('RGBA', (52, 52)); ImageDraw.Draw(g).ellipse((8, 10, 44, 42), fill=(255, 255, 230, 40))
    paste(cv, g.filter(ImageFilter.GaussianBlur(4)), IX, y)
    paste(cv, icon_img('smiler', 3).crop((0, 0, 48, 48)), IX + 2, y + 4)
    tx = IX + 60
    big(cv, tx, y + 6, 'Smiler', VAL)
    for i in range(5): skull(cv, tx + 1 + i * 7, y + 31, i < 4)
    y += 62
    for ln in ['A grin and two eyes in the dark. You', 'never see a body, only the smile.']:
        text(cv, IX, y, ln, (0xB8, 0xB0, 0xA0)); y += 10
    compose(sc, 'Paper Doll v3 / Codex', 'categories, found grid, one entry', '4-codex')

if __name__ == '__main__':
    # python3 pdoll.py [regular|low] [inventory|health|level|codex ...]
    args = sys.argv[1:]
    modes = [a for a in args if a in LIGHTS] or list(LIGHTS)
    tabs = [a for a in args if a not in LIGHTS] or ['inventory', 'health', 'level', 'codex']
    for m in modes:
        set_light(m)
        for n in tabs: globals()['tab_' + n](); print('ok', m, n)
