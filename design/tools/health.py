"""Health system mockups: icon sheet + Health tab states. python3 health.py [icons|tab|all]"""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from base import text, tw, rect, paste, lerpc, mul, WHITE
from assets import OUT
from PIL import Image
import health_icons as H

D = f'{OUT}/health'
BG = (22, 22, 25, 255); LAB = (0xE8, 0xE2, 0xD4); SUB = (0x8A, 0x84, 0x78)

def sheet():
    W, Hh, k = 620, 500, 3
    cv = Image.new('RGBA', (W, Hh), BG)
    def cell(x, y, icons, name, sub=None):
        xx = x
        for im in icons:
            big = im.resize((im.width * k, im.height * k), Image.NEAREST)
            paste(cv, big, xx, y + (54 - big.height) // 2); xx += big.width + 6
        text(cv, x, y + 58, name, LAB)
        if sub: text(cv, x + tw(name) + 6, y + 58, sub, SUB)
    def head(y, s): text(cv, 10, y, s, SUB)
    head(8, 'Injuries: big icons over the hurt limb on the doll. Pale = minor or healing, red = bad.')
    C = [10, 210, 410]; y = 24
    cell(C[0], y, [H.bleeding(s) for s in (1, 2, 3, 4)] + [H.bleeding(3, dressed=True)], 'Bleeding', '4 stages, dressed')
    cell(C[1] + 60, y, [H.fracture(h) for h in (0, .5, 1)], 'Broken bone', 'crack whitens as it knits')
    y += 74
    cell(C[0], y, [H.dislocation(0), H.dislocation(1)], 'Dislocated', 'until set')
    cell(C[1], y, [H.shard()], 'Shard', 'glass, metal')
    cell(C[2] - 70, y, [H.infection(.0), H.infection(.4, 1), H.infection(1, 1), H.infection(.6, -1)], 'Infected', 'spreads purple, trend')
    y += 74
    cell(C[0], y, [H.bruise(.3), H.bruise(.9)], 'Bruised', 'muscle')
    cell(C[1], y, [H.burn(.2), H.burn(.9)], 'Burned')
    cell(C[2], y, [H.frostbite()], 'Frostbite')
    cell(C[2] + 90, y, [H.rot()], 'Rot')
    y += 74
    cell(C[0], y, [H.bite()], 'Bitten', 'can carry rot')
    cell(C[1], y, [H.concussion()], 'Concussed', 'head')
    cell(C[2], y, [H.internal()], 'Internal', 'torso')
    cell(C[2] + 90, y, [H.stump()], 'Lost')
    y += 80
    head(y, 'Treatments: also drawn on the doll and the player model while they are on.'); y += 14
    cell(C[0], y, [H.dressed()], 'Dressed')
    cell(C[0] + 90, y, [H.splinted()], 'Splinted')
    cell(C[1] + 20, y, [H.tourniquet(1), H.tourniquet(.25)], 'Tourniquet', 'dial = time left')
    cell(C[2] + 20, y, [H.sutured()], 'Stitched')
    cell(C[2] + 100, y, [H.disinfected()], 'Disinfected')
    y += 80
    head(y, 'Organs: in the head and torso cards. ok / strained / failing / stopped.'); y += 12
    x = 10
    for o in ['brain', 'heart', 'lungs', 'stomach']:
        xx = x
        for st in ['ok', 'strained', 'failing', 'stopped']:
            im = H.organ(o, st); big = im.resize((im.width * 2, im.height * 2), Image.NEAREST)
            paste(cv, big, xx, y + (36 - big.height) // 2); xx += big.width + 1
        text(cv, x, y + 38, o.capitalize(), LAB); x = xx + 8
    y += 56
    head(y, 'Vitals'); x = 50
    for v in H.VITALS:
        im = H.vital(v); paste(cv, im.resize((im.width * 2, im.height * 2), Image.NEAREST), x, y - 4)
        text(cv, x + im.width * 2 + 4, y, v, LAB); x += im.width * 2 + tw(v) + 18
    os.makedirs(D, exist_ok=True)
    cv.resize((W * 3, Hh * 3), Image.NEAREST).convert('RGB').save(f'{D}/icons.png')


# ======================= Health tab =======================
import math, random
import numpy as np
from PIL import ImageDraw, ImageFilter
import pdoll as PD
import player
from base import item as vitem, load

S = 3
MODI = os.path.join(os.path.dirname(OUT), 'src/main/resources/assets/backrooms/textures/item')
def mitem(name):
    p = os.path.join(MODI, name + '.png')
    return Image.open(p).convert('RGBA') if os.path.exists(p) else vitem(name)

SKIN = os.path.join(os.path.dirname(player.SKIN), 'kai.png')   # stands in for the player's own skin
PARTS = {0: 'Head', 1: 'Torso', 2: 'Right Arm', 3: 'Left Arm', 4: 'Right Leg', 5: 'Left Leg'}

# ---- texture effects drawn onto the doll (texel space) ----
def fx_wrap(t0=0.30, t1=0.78, blood=0.35, seed=3):
    """Dressing wound diagonally round a limb between t0..t1 of its length; blood seeps through the middle."""
    def f(tu, tv, u0, v0, uw, vh, c):
        if vh < 8: return c                       # caps (top / bottom faces)
        t = (tv - v0 + 0.5) / vh
        band = (t >= t0) & (t <= t1)
        stripe = ((tv - v0) * 2 + (tu - u0)) % 4
        h = ((tu * 7919) ^ (tv * 104729) ^ seed) % 97 / 97.0
        col = np.where((stripe == 0)[..., None], np.array([178, 170, 148], np.float32), np.array([232, 226, 210], np.float32))
        mid = np.abs(t - (t0 + t1) / 2) / ((t1 - t0) / 2)
        red = (h < blood * (1 - mid) * 1.6)
        col = np.where(red[..., None], np.array([150, 22, 20], np.float32) * (0.8 + 0.4 * h[..., None]), col)
        c = c.copy(); c[..., :3] = np.where(band[..., None], col, c[..., :3]); c[..., 3] = np.where(band, 255, c[..., 3])
        return c
    return f
def fx_splint(t0=0.12, t1=0.92):
    """Two boards along the limb's sides (front face edges) tied with strips."""
    def f(tu, tv, u0, v0, uw, vh, c):
        if vh < 8: return c
        t = (tv - v0 + 0.5) / vh
        on = (t >= t0) & (t <= t1)
        edge = ((tu == u0) | (tu == u0 + uw - 1))
        tie = np.isin(((t - t0) / (t1 - t0) * 10).astype(int), [1, 5, 9])
        c = c.copy()
        wood = np.array([176, 124, 72], np.float32) * (0.85 + 0.15 * ((tv % 2)[..., None]))
        c[..., :3] = np.where((on & edge)[..., None], wood, c[..., :3])
        c[..., :3] = np.where((on & tie)[..., None], np.array([228, 222, 204], np.float32), c[..., :3])
        c[..., 3] = np.where(on & (edge | tie), 255, c[..., 3])
        return c
    return f
def chain(*fs):
    def f(*a):
        tu, tv, u0, v0, uw, vh, c = a
        for g in fs: c = g(tu, tv, u0, v0, uw, vh, c)
        return c
    return f

def big_icon(img, icon, cx, cy, k=6):
    b = icon.resize((icon.width * k, icon.height * k), Image.NEAREST)
    img.alpha_composite(b, (int(cx - b.width / 2), int(cy - b.height / 2)))

def make_doll(cfg):
    """cfg: pose/offs/stains/texfx/icons {pid: [(icon, fx, fy, dx)]}, selected pid, hover pid, pool True, drips True."""
    def post(img, ph):
        if ph != 'mid': return
        MX, FEET, MH = PD.MX, PD.FEET, PD.MH
        m, ids = player.render(MH * S, yaw=-0.35, pitch=0.12, skin=SKIN, pose=cfg.get('pose'), stains=cfg.get('stains'),
                               offsets=cfg.get('offs'), texfx=cfg.get('texfx'), return_ids=True)
        X = int(MX * S - m.width / 2); Y = int(FEET * S - m.height * 0.97); floor = FEET * S
        sh = Image.new('RGBA', (int(MH * S * 0.55), int(MH * S * 0.09)))
        ImageDraw.Draw(sh).ellipse((0, 0, sh.width - 1, sh.height - 1), fill=(0, 0, 0, 150))
        sh = sh.filter(ImageFilter.GaussianBlur(MH * S * 0.02)); img.alpha_composite(sh, (int(MX * S - sh.width / 2), int(floor - sh.height / 2)))
        if cfg.get('pool'):
            ys, xs = np.where(ids == 2); hy = int(ys.max()); hx = int(xs[ys > hy - 12].mean()); sx, sy = X + hx, Y + hy
            pool = Image.new('RGBA', img.size); d = ImageDraw.Draw(pool)
            for (cx, w, hgt, c) in [(sx - 4, 58, 13, (62, 4, 6, 235)), (sx + 10, 30, 8, (92, 8, 10, 235))]:
                for yy in range(-hgt, hgt + 1, S):
                    hw = int(w * math.sqrt(max(0, 1 - (yy / hgt) ** 2)) / S) * S
                    d.rectangle((cx - hw, floor + 6 + yy, cx + hw, floor + 6 + yy + S - 1), fill=c)
            img.alpha_composite(pool)
        # selection: a gold rim round the chosen body part, a faint one round the hovered part
        for pid, col in [(cfg.get('hover'), (200, 170, 110, 120)), (cfg.get('selected'), (232, 200, 120, 255))]:
            if pid is None: continue
            mask = Image.fromarray(((ids == pid) * 255).astype(np.uint8), 'L')
            grow = mask.filter(ImageFilter.MaxFilter(7))
            rim = np.asarray(grow).astype(bool) & ~np.asarray(mask).astype(bool)
            # only where the rim is not over another body part
            rim &= (ids == -1) | (ids == pid)
            layer = np.zeros(rim.shape + (4,), np.uint8); layer[rim] = col
            img.alpha_composite(Image.fromarray(layer, 'RGBA'), (X, Y))
        paste(img, m, X, Y)
        if cfg.get('pool'):
            dr = ImageDraw.Draw(img)
            for (ox, y0, y1, w) in [(0, 0, 5, 2), (S, 0, 2, 1), (0, 9, 12, 2), (-S, 17, 20, 2), (S, 25, 27, 1)]:
                for yy in range(y0, y1):
                    c = (120, 8, 10, 255) if yy % 3 else (150, 14, 16, 255)
                    dr.rectangle((sx + ox - S, sy + yy * S, sx + ox - S + w * S - 1, sy + yy * S + S - 1), fill=c)
        for pid, lst in cfg.get('icons', {}).items():
            ys, xs = np.where(ids == pid)
            for (icon, fy, dx) in lst:
                big_icon(img, icon, X + xs.mean() + dx, Y + ys.min() + (ys.max() - ys.min()) * fy)
        if cfg.get('held'):
            tex, hx, hy = cfg['held']
            it = mitem(tex); b = it.resize((it.width * 2 * S, it.height * 2 * S), Image.NEAREST)
            img.alpha_composite(b, (int(hx * S), int(hy * S)))
    return post

# arm hanging broken and bleeding, left leg infected: the approved Health tab injuries
ARM_POSE = {2: player.rot_z(-0.16) @ player.rot_x(-0.12)}
ARM_OFFS = {2: (-0.6, -2.2, 0)}
BLOOD_ARM = [((95, 8, 8), 0.5, 1, 0.8), ((38, 3, 3), 0.2, 2, 0.9)]
INF_LEG = [((92, 62, 104), 0.45, 3, 0.5), ((86, 98, 44), 0.25, 4, 0.5)]

TW = 40
def tile(cv, x, y, icon, sel=False, w=TW):
    rect(cv, x, y, x + w, y + w, PD.SLOT_BG); PD.ring(cv, x, y, w, w, (PD.GOLD if sel else PD.EDGE) + (255,))
    b = icon.resize((icon.width * 2, icon.height * 2), Image.NEAREST) if icon.width * 2 <= w else icon
    paste(cv, b, x + (w - b.width) // 2, y + (w - b.height) // 2)

def tile_line(cv, y, name, ncol, hint):
    text(cv, PD.IX, y, name, ncol); text(cv, PD.IX + tw(name) + 6, y, hint, PD.TAN)

def small_tip(cv, x, y, lines):
    w = max(tw(s) for s, _ in lines) + 8; h = 8 + 10 * len(lines)
    rect(cv, x, y, x + w, y + h, (6, 6, 7, 245)); PD.ring(cv, x, y, w, h, PD.GOLD_D + (255,))
    for i, (s, c) in enumerate(lines): text(cv, x + 4, y + 4 + i * 10, s, c)

KIT = [('bandage', 3), ('splint', 1), ('tourniquet', 1), ('suture_kit', 1), ('antiseptic', 1), ('cloth_scrap', 4),
       ('duct_tape', 1), ('painkillers', 2), ('first_aid_kit', 1)]
def kit_row(cv, y, lit=None, held=None):
    n = len(KIT); x0 = PD.IX + (PD.IW - n * 18) // 2 + 1
    for i, (tex, c) in enumerate(KIT):
        x = x0 + i * 18; PD.pslot(cv, x, y)
        if tex == held: continue
        im = mitem(tex)
        if lit is not None and tex not in lit:
            g = im.copy(); g.putalpha(im.getchannel('A').point(lambda v: v * 70 // 255)); im = g
        paste(cv, im, x, y)
        if c > 1: from base import count; count(cv, x, y, c)
    return x0

def vitals_block(cv, blood, sanity, rows, bars):
    IX, IY, IW = PD.IX, PD.IY, PD.IW
    oy = IY + 24
    PD.orb(cv, IX + 24, oy, 21, blood / 5.0, (0xC8, 0x1E, 0x1E))
    PD.orb(cv, IX + IW - 24, oy, 21, sanity, PD.SAN)
    PD.ctext(cv, IX + 24, oy + 26, 'Blood', PD.TAN); PD.ctext(cv, IX + 24, oy + 36, f'{blood:.1f} L', PD.BAD if blood < 3.3 else PD.VAL)
    PD.ctext(cv, IX + IW - 24, oy + 26, 'Sanity', PD.TAN); PD.ctext(cv, IX + IW - 24, oy + 36, f'{int(sanity * 100)}%', PD.SAN)
    cx0, cw = IX + 54, IW - 108
    for j, (l, v, c) in enumerate(rows): PD.stat(cv, cx0, oy - 20 + j * 11, cw, l, v, c)
    y = oy + 50; PD.divider(cv, IX, IX + IW, y); y += 7; hw = (IW - 14) // 2
    for j, (l, f, v, c) in enumerate(bars):
        x = IX + (j % 2) * (hw + 14); yy = y + (j // 2) * 18
        PD.stat(cv, x, yy, hw, l, v, PD.VAL); PD.bar(cv, x, yy + 10, hw, f, c, 3)
    return y + 42

ROWS_OK = [('Heart', '112 bpm', PD.WARN), ('Pressure', '98/61', PD.WARN), ('Oxygen', '96%', PD.VAL), ('Conscious', '100%', PD.VAL)]
BARS = [('Hunger', 0.54, '54%', PD.WARN), ('Thirst', 0.71, '71%', (0x5A, 0xA8, 0xE8)), ('Fatigue', 0.30, '30%', PD.TAN), ('Warmth', 0.80, '36.1 C', PD.GOOD)]

def card_head(cv, y, name, applied=()):
    PD.header(cv, PD.IX, y, name)
    x = PD.IX + PD.IW
    for ic in applied:
        x -= ic.width + 2; paste(cv, ic, x, y - (ic.height - 9) // 2)

def limb_bars(cv, y, skin, muscle):
    hw = (PD.IW - 14) // 2
    for j, (l, f) in enumerate([('Skin', skin), ('Muscle', muscle)]):
        x = PD.IX + j * (hw + 14)
        c = PD.BAD if f < 0.35 else PD.WARN if f < 0.7 else PD.GOOD
        text(cv, x, y, l, PD.TAN); PD.bar(cv, x, y + 10, hw, f, c, 3)

def compose_h(sc, title, sub, out):
    os.makedirs(D, exist_ok=True)
    sc.compose(title, sub, '__tmp')
    os.replace(f'{OUT}/inventory/inv-__tmp.png', f'{D}/{out}.png')

def screen_limb():
    """Right arm selected: its card fills the free space; dragging a splint onto it."""
    sc, cv = PD.doll_screen('health'); sc.models.clear()
    held = ('splint', PD.MX - 62, 196)
    sc.post.append(make_doll(dict(pose=ARM_POSE, offs=ARM_OFFS, stains={2: BLOOD_ARM, 5: INF_LEG}, pool=True, selected=2,
        icons={2: [(H.fracture(0), 0.35, 0), (H.bleeding(3), 0.78, 26)], 5: [(H.infection(.6, 1), 0.55, 6)],
               0: [(H.concussion(), -0.25, 0)]}, held=held)))
    y = vitals_block(cv, 3.9, 0.62, ROWS_OK, BARS)
    y += 4
    card_head(cv, y, 'Right Arm')
    limb_bars(cv, y + 14, 0.28, 0.55)
    ty = y + 36
    tile(cv, PD.IX, ty, H.fracture(0), sel=True); tile(cv, PD.IX + TW + 4, ty, H.bleeding(3))
    tile_line(cv, ty + TW + 4, 'Broken', PD.VAL, 'Splint it, or it sets crooked.')
    kit_row(cv, PD.PY + PD.PH - 25, lit={'bandage', 'splint', 'tourniquet', 'suture_kit', 'antiseptic', 'cloth_scrap', 'duct_tape', 'first_aid_kit'}, held='splint')
    compose_h(sc, 'Health / Right Arm', 'pick a body part on the doll; its card takes the free space; drag a treatment onto it', '1-limb')

def screen_wrap():
    """Dressing the arm: the card becomes a close-up of the limb; drag the roll round and round."""
    sc, cv = PD.doll_screen('health'); sc.models.clear()
    sc.post.append(make_doll(dict(pose=ARM_POSE, offs=ARM_OFFS, stains={2: BLOOD_ARM, 5: INF_LEG}, selected=2,
        texfx={2: chain(fx_splint(), fx_wrap(0.55, 0.85, 0.45))},
        icons={2: [(H.bleeding(2, dressed=True), 0.78, 26)], 5: [(H.infection(.6, 1), 0.55, 6)], 0: [(H.concussion(), -0.25, 0)]})))
    y = vitals_block(cv, 3.8, 0.61, ROWS_OK, BARS) + 4
    card_head(cv, y, 'Right Arm', applied=[H.splinted()])
    # close-up: the forearm lying across the free space, texel = 8 GUI px
    skin = Image.open(SKIN).convert('RGBA')
    arm = skin.crop((44, 23, 48, 32)).rotate(90, expand=True)     # forearm (front face of the right arm), lying down
    k = 12; aw, ah = arm.width * k, arm.height * k
    ax = PD.IX + (PD.IW - aw) // 2; ay = y + 22
    a = arm.resize((aw, ah), Image.NEAREST)
    # wound: a cut across the middle with blood
    d = ImageDraw.Draw(a); r = random.Random(4)
    for i in range(26):
        X = r.randrange(2 * k, 7 * k); Y = r.randrange(0, ah)
        d.rectangle((X // 3 * 3, Y // 3 * 3, X // 3 * 3 + 2, Y // 3 * 3 + 2), fill=(120 + r.randrange(60), 10, 12, 255))
    d.rectangle((4 * k, ah // 2 - 2, 6 * k, ah // 2 + 1), fill=(70, 4, 6, 255))
    paste(cv, a, ax, ay); PD.ring(cv, ax - 1, ay - 1, aw + 2, ah + 2, (0, 0, 0, 255))
    # three wraps done (diagonal bands), the fourth being pulled to the roll
    band = Image.new('RGBA', (aw, ah)); bd = ImageDraw.Draw(band)
    for i, x0 in enumerate([2 * k + 6, 3 * k + 10, 4 * k + 14]):
        bd.polygon([(x0, 0), (x0 + 11, 0), (x0 + 11 + 14, ah), (x0 + 14, ah)], fill=(232, 226, 210, 255))
        bd.line([(x0 + 11, 0), (x0 + 11 + 14, ah)], fill=(178, 170, 148, 255), width=2)
        if i == 1:
            for _ in range(10):
                X = r.randrange(x0 + 4, x0 + 20); Y = r.randrange(8, ah - 8); bd.rectangle((X, Y, X + 1, Y + 1), fill=(160, 30, 26, 255))
    paste(cv, band, ax, ay)
    for by in (ay - 5, ay + ah + 1):                                  # the splint's boards along both sides
        rect(cv, ax - 6, by, ax + aw + 6, by + 4, (176, 124, 72, 255)); rect(cv, ax - 6, by + 3, ax + aw + 6, by + 4, (112, 76, 42, 255))
        PD.ring(cv, ax - 7, by - 1, aw + 14, 6, (10, 6, 6, 255))
    for tx in (ax + 4, ax + aw - 10):
        rect(cv, tx, ay - 6, tx + 6, ay + ah + 6, (228, 222, 204, 255)); rect(cv, tx + 5, ay - 6, tx + 6, ay + ah + 6, (178, 170, 148, 255))
    # the strip running from the last wrap out to the roll on the cursor
    rx, ry = ax + aw + 14, ay + ah + 8
    sx0, sy0 = ax + 4 * k + 14 + 25, ay + ah
    for t in [i / 20 for i in range(21)]:
        X = int(sx0 + (rx + 4 - sx0) * t); Y = int(sy0 + (ry + 4 - sy0) * t)
        rect(cv, X, Y, X + 3, Y + 3, (232, 226, 210, 255))
    paste(sc.top, mitem('bandage'), rx - 4, ry - 4)
    kit_row(cv, PD.PY + PD.PH - 25, lit={'bandage'}, held='bandage')
    compose_h(sc, 'Health / Dressing', 'drop a dressing on the arm: the card turns into the limb; drag the roll round it, each pass slows the bleeding', '2-wrap')

def screen_torso():
    """Critical: torso picked, shards from a blast, bleeding inside; vitals red; the room drains of colour."""
    sc, cv = PD.doll_screen('health'); sc.models.clear()
    def drain(img, ph):
        if ph != 'pre': return
        a = np.asarray(img).astype(np.float32); g = a[..., :3].mean(-1, keepdims=True)
        a[..., :3] = a[..., :3] * 0.35 + g * 0.65; a[..., :3] *= 0.8
        img.paste(Image.fromarray(np.clip(a, 0, 255).astype(np.uint8)))
    sc.post.insert(0, drain)
    tors = [((110, 10, 10), 0.55, 6, 0.3), ((40, 3, 3), 0.25, 7, 0.5)]
    sc.post.append(make_doll(dict(stains={1: tors, 2: [((95, 8, 8), 0.25, 1, 0.5)], 4: [((95, 8, 8), 0.3, 9, 0.2)]}, selected=1,
        texfx={2: fx_wrap(0.4, 0.75, 0.15)},
        icons={1: [(H.shard(), 0.22, -14), (H.internal(), 0.70, 10)]})))
    rows = [('Heart', '141 bpm', PD.BAD), ('Pressure', '78/44', PD.BAD), ('Oxygen', '88%', PD.WARN), ('Conscious', '61%', PD.WARN)]
    y = vitals_block(cv, 2.9, 0.48, rows, BARS) + 4
    card_head(cv, y, 'Torso')
    limb_bars(cv, y + 14, 0.22, 0.40)
    ty = y + 36; x = PD.IX
    for ic, sel in [(H.shard(), False), (H.internal(), True)]:
        tile(cv, x, ty, ic, sel); x += TW + 4
    x += 8
    for o, st in [('heart', 'strained'), ('lungs', 'failing'), ('stomach', 'ok')]:
        tile(cv, x, ty, H.organ(o, st)); x += TW + 4
    tile_line(cv, ty + TW + 4, 'Bleeding inside', PD.BAD, 'A dressing will not reach it.')
    kit_row(cv, PD.PY + PD.PH - 25, lit={'bandage', 'suture_kit', 'antiseptic', 'cloth_scrap', 'first_aid_kit'})
    compose_h(sc, 'Health / Torso', 'critical: shards, bleeding inside, lungs failing; organs sit in the torso card; the world drains of colour', '3-torso')


# front faces of each limb in the skin: (base u, v), (outer layer u, v). Wide arms are 4 px; slim arms (3 px) crop 3.
LIMB_UV = {'right_arm': ((44, 20), (44, 36)), 'left_arm': ((36, 52), (52, 52)),
           'right_leg': ((4, 20), (4, 36)), 'left_leg': ((20, 52), (4, 52))}
def limb_tex(part='right_arm', rows=(0, 12), slim=False):
    """The limb as the game draws it on the player: base skin with the outer layer (sleeve / trouser) on top."""
    skin = Image.open(SKIN).convert('RGBA')
    (bu, bv), (ou, ov) = LIMB_UV[part]; w = 3 if slim and 'arm' in part else 4
    im = skin.crop((bu, bv + rows[0], bu + w, bv + rows[1]))
    im.alpha_composite(skin.crop((ou, ov + rows[0], ou + w, ov + rows[1])))
    return im
def closeup(rows=(23, 32), k=12, part='right_arm'):
    """A stretch of the player's limb lying down, shoulder/hip on the left; rows are skin rows 20..32 like vanilla's arm."""
    arm = limb_tex(part, (rows[0] - 20, rows[1] - 20)).rotate(90, expand=True)
    return arm.resize((arm.width * k, arm.height * k), Image.NEAREST)

def screen_minigames():
    """The three hand treatments, each one in the card's space: set a joint, pull a shard, stitch a cut."""
    W, Hh = 3 * 252 + 8, 140
    cv = Image.new('RGBA', (W, Hh), (8, 8, 9, 255))
    r = random.Random(2)
    def box(i, title, sub):
        x = 8 + i * 252
        PD.frame(cv, x - 4, 6, 248, 128)
        text(cv, x + 6, 116, title, PD.GOLD); text(cv, x + 6 + tw(title) + 6, 116, sub, PD.TAN)
        return x + 4, 20
    # --- set the joint: forearm knocked out of line, dashed outline where it belongs, the last strike's streaks
    x, y = box(0, 'Set the joint', 'strike it home; each hit hurts')
    up = closeup((20, 26), 9); fo = closeup((26, 32), 9)
    paste(cv, up, x + 10, y + 16)
    hx, hy = x + 10 + up.width, y + 16
    for X in range(hx, hx + fo.width):                       # outline of the joint's right place
        if (X // 3) % 2 == 0: PD.px(cv, X, hy - 1, PD.GOLD + (255,)); PD.px(cv, X, hy + fo.height, PD.GOLD + (255,))
    for Y in range(hy, hy + fo.height):
        if (Y // 3) % 2 == 0: PD.px(cv, hx + fo.width, Y, PD.GOLD + (255,))
    g = fo.copy(); g.putalpha(fo.getchannel('A').point(lambda v: v * 90 // 255))
    paste(cv, g, hx + 4, hy + 24); paste(cv, fo.rotate(-8, expand=True, resample=Image.NEAREST), hx + 2, hy + 18)
    for i in range(3):
        rect(cv, hx + 24 + i * 14, hy + 60 + i % 2 * 3, hx + 26 + i * 14, hy + 70 + i % 2 * 3, (240, 230, 200, 255))
    # --- pull the shard: glass standing in the forearm, drawn slowly out (too fast and it tears)
    x, y = box(1, 'Pull the shard', 'slowly, or it tears')
    a = closeup((23, 32), 12); ax, ay = x + 14, y + 36
    d = ImageDraw.Draw(a)
    for i in range(16):
        X = r.randrange(40, 70); Y = r.randrange(6, 42); d.rectangle((X // 3 * 3, Y // 3 * 3, X // 3 * 3 + 2, Y // 3 * 3 + 2), fill=(140 + r.randrange(60), 12, 14, 255))
    paste(cv, a, ax, ay)
    sx, sy = ax + 54, ay + 20
    sh = Image.new('RGBA', (30, 60)); sd = ImageDraw.Draw(sh)
    sd.polygon([(4, 58), (24, 58), (18, 4), (12, 0)], fill=(205, 232, 240, 230)); sd.polygon([(18, 58), (24, 58), (18, 4)], fill=(122, 168, 188, 240))
    sd.line([(12, 2), (6, 56)], fill=(255, 255, 255, 255), width=1)
    sh = sh.rotate(-14, expand=True, resample=Image.NEAREST)
    paste(cv, sh, sx - 8, sy - 48)
    for t in range(0, 10, 2): PD.px(cv, sx + 14 + t, sy - 52 - t * 2, (240, 230, 200, 200))
    # --- stitch: a cut with two stitches in, the needle at the third; gold dots for the rest
    x, y = box(2, 'Stitch', 'click along the cut')
    a = closeup((23, 32), 12); ax, ay = x + 14, y + 36
    d = ImageDraw.Draw(a); cy = a.height // 2
    d.rectangle((6, cy - 2, a.width - 8, cy + 1), fill=(90, 6, 8, 255)); d.rectangle((6, cy - 3, a.width - 8, cy - 3), fill=(170, 40, 34, 255))
    paste(cv, a, ax, ay)
    pts = [ax + 18 + i * 17 for i in range(6)]
    for i, X in enumerate(pts):
        if i < 2:
            for t in range(-6, 7): PD.px(cv, X + t // 2, ay + cy + t, (20, 18, 18, 255))
            for t in range(-6, 7): PD.px(cv, X - t // 2, ay + cy + t, (20, 18, 18, 255))
        elif i > 2:
            rect(cv, X - 1, ay + cy - 9, X + 1, ay + cy - 7, PD.GOLD + (255,)); rect(cv, X - 1, ay + cy + 7, X + 1, ay + cy + 9, PD.GOLD + (255,))
    nx, ny = pts[2], ay + cy - 9
    for t in range(14): PD.px(cv, nx + int(6 * math.sin(t / 13 * math.pi)), ny - t, (210, 210, 220, 255))
    for t in range(18): PD.px(cv, pts[1] + 3 + t, ay + cy - 6 - int(4 * math.sin(t / 17 * math.pi)), (30, 26, 26, 255))
    os.makedirs(D, exist_ok=True)
    cv.resize((W * 3, Hh * 3), Image.NEAREST).convert('RGB').save(f'{D}/4-minigames.png')

def screen_hud():
    """In the world: hearts are blood, moodles in the corner, the view drains as blood runs low."""
    import hud as HU
    try:
        import effects as EF
        moodle = EF.moodle
    except Exception:
        moodle = None
    def lowblood(im):
        HU.sanity_fx(0.5)(im)
        im.paste(im.filter(ImageFilter.GaussianBlur(2.2)))
        a = np.asarray(im).astype(np.float32); g = a[..., :3].mean(-1, keepdims=True)
        a[..., :3] = (a[..., :3] * 0.25 + g * 0.75) * 0.72
        im.paste(Image.fromarray(np.clip(a, 0, 255).astype(np.uint8)))
    ui = Image.new('RGBA', (HU.GW, HU.GH)); HU.crosshair(ui)
    HU.hotbar_dark(ui); HU.sanity_bar(ui, 0.48)
    # 2.9 L of blood: (2.9 - 2.5) / 0.25 = 1.6 hearts -> 3 halves; the row shakes like vanilla's low health
    HU.row(ui, HU.HX, HU.GH - 39, 10, 3, HU.hearts, shake=[1, -1, 0, 1, 0, 0, 0, 0, 0, 0])
    HU.row(ui, HU.HX + 182 - 9, HU.GH - 39, 10, 12, HU.food, right=True)
    HU.row(ui, HU.HX + 182 - 9, HU.GH - 49, 10, 9, HU.thirst, right=True)
    if moodle:
        for i, (kd, lv) in enumerate([('bleeding', 3), ('pain', 2), ('fracture', 2), ('tired', 1)]):
            try: paste(ui, moodle(kd, lv), 6 + i * 20, HU.GH - 21)
            except Exception: pass
    bg = HU.world(fx=lowblood)
    img = bg.copy(); img.alpha_composite(ui.resize((HU.GW * S, HU.GH * S), Image.NEAREST))
    band = Image.new('RGBA', (HU.GW, 16), (0x1A, 0x1A, 0x1E, 255)); t = 'HUD / low blood'
    text(band, 6, 4, t, WHITE, bold=True); text(band, 6 + tw(t, True) + 8, 4, 'hearts = blood above the lethal line (1 heart = 0.25 L); 2.9 L left: the whole view greys, dims and softens', (0x9A, 0x9A, 0xA2))
    full = Image.new('RGB', (HU.GW * S, (HU.GH + 16) * S))
    full.paste(band.resize((HU.GW * S, 16 * S), Image.NEAREST), (0, 0)); full.paste(img.convert('RGB'), (0, 16 * S))
    full.save(f'{D}/5-hud-low-blood.png')


# ---- minigames on screen (Casualties: Unknown): a window over the dimmed screen, the limb big inside it ----
OW, OH = 300, 176
OX, OY = (640 - OW) // 2, (360 - OH) // 2 - 6
def overlay_base(blood=3.8):
    """The Health tab underneath (arm card), dimmed like the pause overlay; returns sc and the top canvas."""
    sc, cv = PD.doll_screen('health'); sc.models.clear()
    sc.post.append(make_doll(dict(pose=ARM_POSE, offs=ARM_OFFS, stains={2: BLOOD_ARM, 5: INF_LEG}, selected=2,
        icons={2: [(H.bleeding(3), 0.78, 26)], 5: [(H.infection(.6, 1), 0.55, 6)]})))
    vitals_block(cv, blood, 0.6, ROWS_OK, BARS)
    top = sc.top
    rect(top, 0, 0, 640, 360, (0, 0, 0, 170))
    PD.frame(top, OX, OY, OW, OH, (5, 5, 6, 252))
    return sc, top
def guide(top, s):
    PD.ctext(top, OX + OW // 2, OY + OH - 16, s, PD.TAN)
def shake_ghost(top, im, x, y, dx=2, a=80):
    g = im.copy(); g.putalpha(im.getchannel('A').point(lambda v: v * a // 255)); paste(top, g, x + dx, y)

def screen_overlay_wrap():
    sc, top = overlay_base()
    arm = closeup((23, 32), 20)
    ax, ay = OX + (OW - arm.width) // 2, OY + 34
    a = arm.copy(); d = ImageDraw.Draw(a); r = random.Random(4)
    for i in range(40):
        X = r.randrange(40, 120); Y = r.randrange(0, a.height); d.rectangle((X // 4 * 4, Y // 4 * 4, X // 4 * 4 + 3, Y // 4 * 4 + 3), fill=(120 + r.randrange(70), 10, 12, 255))
    d.rectangle((56, a.height // 2 - 3, 104, a.height // 2 + 2), fill=(70, 4, 6, 255))
    shake_ghost(top, a, ax, ay, 3, 60)
    paste(top, a, ax, ay); PD.ring(top, ax - 1, ay - 1, a.width + 2, a.height + 2, (0, 0, 0, 255))
    band = Image.new('RGBA', a.size); bd = ImageDraw.Draw(band)
    for i, x0 in enumerate([34, 56, 78]):
        bd.polygon([(x0, 0), (x0 + 18, 0), (x0 + 18 + 22, a.height), (x0 + 22, a.height)], fill=(232, 226, 210, 255))
        bd.line([(x0 + 18, 0), (x0 + 18 + 22, a.height)], fill=(178, 170, 148, 255), width=2)
        if i == 2:
            for _ in range(14):
                X = r.randrange(x0 + 6, x0 + 30); Y = r.randrange(10, a.height - 10); bd.rectangle((X, Y, X + 1, Y + 1), fill=(160, 30, 26, 255))
    paste(top, band, ax, ay)
    # the strip from the last wrap round under the arm to the roll in the hand
    rx, ry = ax + a.width - 18, ay + a.height + 22
    sx0, sy0 = ax + 78 + 40, ay + a.height
    for t in [i / 30 for i in range(31)]:
        X = int(sx0 + (rx + 6 - sx0) * t); Y = int(sy0 + (ry + 6 - sy0) * t)
        rect(top, X, Y, X + 4, Y + 3, (232, 226, 210, 255))
    b = mitem('bandage'); paste(top, b.resize((32, 32), Image.NEAREST), rx - 8, ry - 10)
    guide(top, 'Drag the dressing round and round the limb.')
    compose_h(sc, 'Health / Dressing (on screen)', 'like Casualties: Unknown: the minigame opens in a window over the dimmed screen; hands shake with pain', '2-wrap')

def screen_overlay_amputate():
    sc, top = overlay_base(3.4)
    arm = limb_tex('right_arm').rotate(90, expand=True)             # whole right arm lying down, shoulder left
    k = 18; a = arm.resize((arm.width * k, arm.height * k), Image.NEAREST)
    d = ImageDraw.Draw(a); r = random.Random(9)
    for i in range(90):                                              # rot over the forearm (why it has to go)
        X = r.randrange(7 * k, 12 * k); Y = r.randrange(0, a.height)
        c = [(96, 118, 36), (128, 150, 52), (92, 38, 116), (58, 74, 22)][r.randrange(4)]
        d.rectangle((X // 6 * 6, Y // 6 * 6, X // 6 * 6 + 5, Y // 6 * 6 + 5), fill=c + (255,))
    ax, ay = OX + (OW - a.width) // 2, OY + 40
    paste(top, a, ax, ay); PD.ring(top, ax - 1, ay - 1, a.width + 2, a.height + 2, (0, 0, 0, 255))
    # the saw line: dashed where it still has to go, a ragged cut where it has gone (60%)
    cx = ax + 6 * k; depth = int(a.height * 0.6)
    for Y in range(ay + depth, ay + a.height):
        if (Y // 3) % 2 == 0: PD.px(top, cx, Y, PD.GOLD + (255,))
    for Y in range(ay, ay + depth):
        w = 2 + (Y * 7 % 3 == 0)
        rect(top, cx - w, Y, cx + w, Y + 1, (40, 2, 4, 255))
        PD.px(top, cx - w - 1, Y, (150, 14, 16, 255)); PD.px(top, cx + w, Y, (150, 14, 16, 255))
    rect(top, cx - 1, ay + depth - 3, cx + 1, ay + depth - 1, (236, 228, 205, 255))   # bone showing at the bottom of the cut
    for i in range(14):                                              # spatter from the strokes
        X = cx + r.randrange(-26, 26); Y = ay - r.randrange(2, 14)
        rect(top, X, Y, X + 2, Y + 2, (170 + r.randrange(60), 12, 14, 255))
    for i in range(10):                                              # running down the arm and dripping
        X = cx + r.randrange(-10, 10); Y = ay + depth + r.randrange(0, a.height - depth + 26)
        rect(top, X, Y, X + 2, Y + 3, (120, 8, 10, 255))
    # the held sword: just the item on the cursor, like any held stack in an inventory screen
    paste(top, vitem('iron_sword'), cx - 2, ay + depth - 14)
    guide(top, 'Saw through the limb.')
    compose_h(sc, 'Health / Amputate (on screen)', 'hold any sword and drag it back and forth along the line; heavy bleeding and pain, the rot goes with the limb', '6-amputate')

if __name__ == '__main__':
    a = sys.argv[1:] or ['all']
    if 'icons' in a or 'all' in a: sheet(); print('icons')
    for n in ['limb', 'overlay_wrap', 'torso', 'minigames', 'hud', 'overlay_amputate']:
        if n in a or 'all' in a: globals()['screen_' + n](); print(n)
