"""Status effects as moodles (Casualties: Unknown style) instead of vanilla's effect boxes.
Bad: circle, light ring, fill goes black -> dark red -> red -> bright red with severity.
Good: rounded square, fill dark green -> green. Same pictogram at every level; text only on hover / when new."""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import hud
from hud import *
from assets import OUT

D = f'{OUT}/effects'
BAD_FILL = [(0x1E, 0x1B, 0x1D), (0x5E, 0x1C, 0x20), (0xA4, 0x20, 0x24), (0xE0, 0x2C, 0x2C)]
GOOD_FILL = [(0x1E, 0x45, 0x24), (0x3C, 0x96, 0x44)]
RING = (0xD6, 0xD4, 0xD0); RING_LO = (0x8C, 0x8A, 0x88)

# ---------- pictograms, 11x11 ----------
P = {'k': (0, 0, 0), 'w': (240, 238, 232), 'g': (160, 158, 152), 'r': (214, 36, 30), 'R': (120, 14, 14),
     'b': (70, 150, 235), 'B': (34, 84, 170), 'c': (190, 230, 250), 'y': (250, 210, 60), 'o': (238, 128, 30),
     'n': (150, 106, 70), 'N': (96, 66, 44), 'p': (232, 150, 160), 'P': (170, 90, 104), 'v': (170, 130, 255),
     'V': (100, 70, 190), 'e': (140, 200, 70), 'E': (70, 120, 40), 'a': (236, 222, 170), 'A': (180, 160, 110),
     'h': (255, 255, 255)}
ICONS = {
 'bleeding': ['.....k.....',
              '....krk....',
              '....krk....',
              '...krrrk...',
              '..krrrrrk..',
              '..krhrrrk..',
              '.krhrrrrrk.',
              '.krrrrrrRk.',
              '.krrrrrRRk.',
              '..kRRRRRk..',
              '...kkkkk...'],
 'fracture': ['...........',
              '...........',
              '.kk.....kk.',
              'kwwk.r.kwwk',
              'kwwwkkkwwwk',
              '.kwwwrwwwk.',
              'kwwwkkkwwwk',
              'kwwk.r.kwwk',
              '.kk.....kk.',
              '...........',
              '...........'],
 'pain':     ['.....k.....',
              '....kyk....',
              '.k..kyk..k.',
              '.kykkokkyk.',
              '..kyoooyk..',
              'kkkoohookkk',
              'kyyooooyyyk',
              '.kkkooookk.',
              '..kyokoyk..',
              '.kyk.k.kyk.',
              '.kk.....kk.'],
 'hungry':   ['...........',
              '....kkkk...',
              '..kknnnnkk.',
              '.knnhnnnnNk',
              '.knnnnnnnNk',
              'knnnnnnnnNk',
              'knnnnnnnNNk',
              'kNnnnnnNNk.',
              '.kNNNNNNk..',
              '..kkkkkk...',
              '...........'],
 'thirsty':  ['...........',
              '.kkkkkkkkk.',
              '.kccccccck.',
              '.kc.....ck.',
              '.kc.....ck.',
              '..kc...ck..',
              '..kcbbbck..',
              '..kbbhbbk..',
              '...kbbbk...',
              '...kBBBk...',
              '...kkkkk...'],
 'tired':    ['...........',
              '.....kkkkk.',
              '.....kwwwk.',
              '.....kkkwk.',
              '..kkkkkwkk.',
              '..kwwwkwwwk',
              '..kkkwkkkkk',
              '...kwkk....',
              '..kwkkk....',
              '..kwwwk....',
              '..kkkkk....'],
 'cold':     ['.....k.....',
              '..k.kck.k..',
              '.kck.c.kck.',
              '..kckckck..',
              'k...kck...k',
              'kccccwcccck',
              'k...kck...k',
              '..kckckck..',
              '.kck.c.kck.',
              '..k.kck.k..',
              '.....k.....'],
 'wet':      ['..k........',
              '.kbk....k..',
              '.kbk...kbk.',
              'kbbbk..kbk.',
              'kbhbk.kbbbk',
              'kbbBk.kbhbk',
              '.kkk..kbbBk',
              '...k...kkk.',
              '..kbk......',
              '..kbBk.....',
              '...kk......'],
 'nauseous': ['...kkkkk...',
              '..keeeeek..',
              '.keeeeeeek.',
              'keekeeekeek',
              'keekeeekeek',
              'keeeeeeeeek',
              'keekekekeek',
              'kekekekekek',
              '.keeeeeeEk.',
              '..kEEEEEk..',
              '...kkkkk...'],
 'paranoid': ['...........',
              '...........',
              '...kkkkk...',
              '.kkwwwwwkk.',
              'kwwwvvvwwwk',
              'kwwvVkVvwwk',
              'kwwvVkVvwwk',
              '.kkwvvvwkk.',
              '...kkkkk...',
              '...........',
              '...........'],
 'infected': ['....k.k....',
              '.k.kekek.k.',
              'kek.kek.kek',
              '.keeeeeeek.',
              '..kekeeek..',
              'kkeeeekeekk',
              'keeekeeeeek',
              '.keeeeekek.',
              'kek.keek.k.',
              '.k..kek....',
              '.....k.....'],
 'dark':     ['....kkk....',
              '...kgggk...',
              '..kgk.kgk..',
              '..kg...gk..',
              '..kg...gk..',
              '..kgk.kgk..',
              '...kgkgk...',
              '....kgk....',
              '...kwwwk...',
              '...kgggk...',
              '....kkk....'],
 # good
 'calm':     ['....kkk....',
              '....kak....',
              '....kak....',
              '...kaaak...',
              '..kaaaaak..',
              '.kahaaaaak.',
              '.kahaaaaAk.',
              '.kaaaaaaAk.',
              '.kaaaaaAAk.',
              '..kAAAAAk..',
              '...kkkkk...'],
 'adrenaline': ['...........',
              '.kkk...kkk.',
              'krrrk.krrrk',
              'krhrrkrryrk',
              'krrrrrrykRk',
              'krrrrrykRRk',
              '.krrrykykk.',
              '..krrkyRk..',
              '...krykk...',
              '....kyk....',
              '.....k.....'],
 'fed':      ['...........',
              '....kkkk...',
              '..kknnnnkk.',
              '.knnhnnnnNk',
              '.knnnnnnnNk',
              'knnnnnnnnNk',
              'knnnnnnnNNk',
              'kNnnnnnNNk.',
              '.kNNNNNNk..',
              '..kkkkkk...',
              '...........'],
 'warm':     ['.....k.....',
              '....kok....',
              '...kook....',
              '...kooyk...',
              '..kooyyok..',
              '.kooyyyook.',
              '.koyyhyyok.',
              '.koyyhhyok.',
              '..koyyyok..',
              '...kooook..',
              '....kkkk...'],
 'dislocated': ['...........',
              '.kk........',
              'kwwk.......',
              'kwwwk......',
              '.kwwwk.kk..',
              '..kwwk.kwk.',
              '...kk.kwwwk',
              '......kwwwk',
              '.......kwwk',
              '........kk.',
              '...........'],
 'concussed': ['.k.......k.',
              'kyk..k..kyk',
              '.k..kyk..k.',
              '.....k.....',
              '...kkkkk...',
              '..kaaaaak..',
              '.kaakkkaak.',
              '.kakaaakak.',
              '.kakakkaak.',
              '..kaaaaak..',
              '...kkkkk...'],
 'faint':    ['...........',
              '...........',
              '...kkkkk...',
              '.kkwwwwwkk.',
              'kwwwwwwwwwk',
              'kkkkkkkkkkk',
              'kgkgkgkgkgk',
              '.k.k.k.k.k.',
              '...........',
              '..k..k..k..',
              '...........'],
 'tourniquet': ['...kwwwk...',
              '...kwwwk...',
              '...kwwwk...',
              'kkkkkkkkkkk',
              'krrrrrrRkgk',
              'kRRRRRRRkgk',
              'kkkkkkkkkkk',
              '...kwwwk...',
              '...kwwwk...',
              '...kwwwk...',
              '...kkkkk...'],
}
NAMES = {  # name per level (low -> high), and the line shown on hover / when new
 'bleeding': (['Grazed', 'Bleeding', 'Bleeding Heavily', 'Hemorrhaging'], "It won't stop on its own."),
 'fracture': (['Sprained', 'Cracked Bone', 'Broken Bone', 'Shattered'], 'Something in there moves when it should not.'),
 'pain':     (['Sore', 'Hurting', 'In Agony', 'Blinding Pain'], 'Every step is a decision.'),
 'hungry':   (['Peckish', 'Hungry', 'Very Hungry', 'Starving'], 'You keep thinking about bread.'),
 'thirsty':  (['Parched', 'Thirsty', 'Dehydrated', 'Dying of Thirst'], 'Your tongue sticks to your teeth.'),
 'tired':    (['Drowsy', 'Tired', 'Exhausted', 'Collapsing'], 'The hum is almost a lullaby.'),
 'cold':     (['Chilly', 'Cold', 'Freezing', 'Hypothermic'], 'You stopped feeling your fingers.'),
 'wet':      (['Damp', 'Wet', 'Soaked', 'Drenched'], 'The carpet squelches. So do you.'),
 'nauseous': (['Queasy', 'Nauseous', 'Retching', 'Vomiting'], 'The floor tilts when you do not.'),
 'paranoid': (['Uneasy', 'Paranoid', 'Hearing Things', 'Unraveling'], 'Was that door open before?'),
 'infected': (['Feverish', 'Infected', 'Septic', 'Rotting'], 'The wound is warm and smells sweet.'),
 'dark':     (['Dim', 'In the Dark', 'Pitch Black', 'Swallowed'], 'Something else can see better than you.'),
 'dislocated': (['Stiff', 'Dislocated', 'Out of Joint', 'Wrenched'], 'It sits wrong. Set it.'),
 'concussed': (['Dazed', 'Concussed', 'Seeing Stars', 'Fading Out'], 'Your head rings like the lights.'),
 'faint':    (['Lightheaded', 'Faint', 'Fading', 'Passing Out'], 'The edges of the room go grey.'),
 'tourniquet': (['Tied Off', 'Tied Off', 'Tied Too Long', 'Dying Below'], 'Loosen it before the limb below it dies.'),
 'calm':     (['Calm', 'At Ease'], 'Almond water. The hum goes quiet for a while.'),
 'adrenaline': (['Alert', 'Adrenaline'], 'Run. Think later.'),
 'fed':      (['Satiated', 'Full'], 'For once your stomach is quiet.'),
 'warm':     (['Warm', 'Cozy'], 'The cold is somewhere else for now.'),
}
GOOD_KINDS = {'calm', 'adrenaline', 'fed', 'warm'}

def pict(kind):
    rows = ICONS[kind]; im = Image.new('RGBA', (11, 11)); p = im.load()
    for y, r in enumerate(rows):
        for x, ch in enumerate(r):
            if ch != '.': p[x, y] = P[ch] + (255,)
    return im

CIRCLE = ['......kkkkkk......',
          '....kkwwwwwwkk....',
          '...kwwffffffwwk...',
          '..kwffffffffffwk..',
          '.kwffffffffffffwk.',
          '.kwffffffffffffwk.',
          'kwffffffffffffffwk',
          'kwffffffffffffffwk',
          'kwffffffffffffffwk',
          'kwffffffffffffffwk',
          'kwffffffffffffffwk',
          'kwffffffffffffffwk',
          '.kwffffffffffffwk.',
          '.kwffffffffffffwk.',
          '..kwffffffffffwk..',
          '...kwwffffffwwk...',
          '....kkwwwwwwkk....',
          '......kkkkkk......']
SQUARE = ['..kkkkkkkkkkkkkk..',
          '.kwwwwwwwwwwwwwwk.',
          'kwffffffffffffffwk'] + ['kwffffffffffffffwk'] * 12 + [
          'kwffffffffffffffwk',
          '.kwwwwwwwwwwwwwwk.',
          '..kkkkkkkkkkkkkk..']
def moodle(kind, level, timer=None):
    """18x18. level 0-3 for bad, 0-1 for good. timer: 0..1 left (ring drains clockwise from 12), None = no timer."""
    good = kind in GOOD_KINDS
    fill = (GOOD_FILL if good else BAD_FILL)[level]
    im = Image.new('RGBA', (18, 18)); p = im.load()
    for y, r in enumerate(SQUARE if good else CIRCLE):
        for x, ch in enumerate(r):
            if ch == 'k': p[x, y] = (0, 0, 0, 255)
            elif ch == 'f':
                p[x, y] = lerpc(lerpc(fill, (255, 255, 255), 0.10), mul(fill, 0.78), y / 17) + (255,)
            elif ch == 'w':
                on = True
                if timer is not None:
                    ang = (math.degrees(math.atan2(x - 8.5, -(y - 8.5))) + 360) % 360
                    on = ang <= timer * 360
                p[x, y] = (lerpc(RING, RING_LO, y / 17) if on else (0x34, 0x32, 0x30)) + (255,)
    im.alpha_composite(pict(kind), (4, 4))
    return im

def moodle_text(cv, x, y, kind, level, right=False):
    names, line = NAMES[kind]
    n = names[level]; col = WHITE
    if right:
        rt = lambda s: x - tw(s)
        text(cv, rt(n), y, n, col); text(cv, rt(line), y + 10, line, GRAY)
    else:
        text(cv, x, y, n, col); text(cv, x + 0, y + 10, line, GRAY)

# ---------- the set ----------
def sheet_set():
    W, H = 470, 340
    cv = Image.new('RGBA', (W, H), (0x16, 0x16, 0x19, 255))
    text(cv, 8, 6, 'Bad: circle, gets redder as it gets worse', WHITE)
    bad = [k for k in ICONS if k not in GOOD_KINDS]
    for j, k in enumerate(bad):
        col, rowi = j // 6, j % 6
        x0 = 8 + col * 232; y0 = 22 + rowi * 34
        for lv in range(4):
            paste(cv, moodle(k, lv), x0 + lv * 21, y0)
        names, line = NAMES[k]
        text(cv, x0 + 88, y0 + 1, ' / '.join(names[1:3]), (0xDA, 0xD8, 0xD2))
        text(cv, x0 + 88, y0 + 11, k, (0x70, 0x70, 0x78))
    y = 22 + 6 * 34 + 4
    text(cv, 8, y, 'Good: rounded square, greener when stronger', WHITE)
    for j, k in enumerate(sorted(GOOD_KINDS)):
        x0 = 8 + j * 116; y0 = y + 16
        for lv in range(2): paste(cv, moodle(k, lv), x0 + lv * 21, y0)
        text(cv, x0 + 46, y0 + 5, NAMES[k][0][0], (0xDA, 0xD8, 0xD2))
    y += 44
    text(cv, 8, y, 'Timed (from a drink or pill): the ring drains', WHITE)
    for j, t in enumerate([1.0, 0.75, 0.5, 0.25, 0.08]):
        paste(cv, moodle('calm', 1, timer=t), 8 + j * 21, y + 14)
    for j, t in enumerate([1.0, 0.6, 0.2]):
        paste(cv, moodle('adrenaline', 1, timer=t), 130 + j * 21, y + 14)
    H2 = y + 40
    cv = cv.crop((0, 0, W, H2))
    os.makedirs(D, exist_ok=True)
    cv.convert('RGB').resize((W * 3, H2 * 3), Image.NEAREST).save(f'{D}/moodles.png')

# ---------- in game ----------
# What the player has in every mockup, worst first. Level-0 bad moodles are low importance: hidden in game,
# shown while the inventory is open (Casualties: Unknown's rule).
ACTIVE = [('bleeding', 2, None), ('fracture', 2, None), ('paranoid', 1, None), ('thirsty', 1, None),
          ('wet', 0, None), ('calm', 1, 0.6)]
NEW = 'bleeding'          # alternatives E2/E3 only: a new moodle announced its name for a few seconds
def in_game(): return [m for m in ACTIVE if m[0] in GOOD_KINDS or m[1] > 0]

def base_hud():
    ui = Image.new('RGBA', (GW, GH)); crosshair(ui)
    hotbar_dark(ui); sanity_bar(ui, 0.62)
    row(ui, HX, GH - 39, 10, 11, hearts)
    row(ui, HX + 182 - 9, GH - 39, 10, 12, food, right=True)
    row(ui, HX + 182 - 9, GH - 49, 10, 9, thirst, right=True)
    return ui
def save_e(ui, title, sub, out):
    img = world(); img.alpha_composite(ui.resize((GW * S, GH * S), Image.NEAREST))
    band = Image.new('RGBA', (GW, 16), (0x1A, 0x1A, 0x1E, 255))
    text(band, 6, 4, title, WHITE, bold=True); text(band, 6 + tw(title, True) + 8, 4, sub, (0x9A, 0x9A, 0xA2))
    full = Image.new('RGB', (GW * S, (GH + 16) * S))
    full.paste(band.resize((GW * S, 16 * S), Image.NEAREST), (0, 0)); full.paste(img.convert('RGB'), (0, 16 * S))
    d = D if out.startswith('E1') else D + '/alternatives'
    os.makedirs(d, exist_ok=True); full.save(f'{d}/{out}.png'); return full

def e1():
    """Casualties: Unknown's spot: a row in the bottom-left corner, level with the hotbar."""
    ui = base_hud(); x0, y0 = 6, GH - 21
    for i, (k, lv, t) in enumerate(in_game()):
        paste(ui, moodle(k, lv, t), x0 + i * 20, y0)
    return save_e(ui, 'E1  Corner row', 'bottom-left like Casualties: Unknown; icons only, no text in game', 'E1-corner-row')
def e2():
    """Next to the hotbar, worst one nearest it, growing outward."""
    ui = base_hud(); xr, y0 = HX - 6, GH - 21
    for i, (k, lv, t) in enumerate(in_game()):
        x = xr - 18 - i * 20
        paste(ui, moodle(k, lv, t), x, y0)
        if k == NEW: moodle_text(ui, x + 18, y0 - 23, k, lv, right=True)
    return save_e(ui, 'E2  By the hotbar', 'row left of the hotbar, worst nearest it, so everything sits in one place', 'E2-by-hotbar')
def e3():
    """Where vanilla effects were: a column down the top-right edge (Project Zomboid's side)."""
    ui = base_hud(); x0, y0 = GW - 24, 6
    for i, (k, lv, t) in enumerate(in_game()):
        y = y0 + i * 20
        paste(ui, moodle(k, lv, t), x0, y)
        if k == NEW: moodle_text(ui, x0 - 5, y - 1, k, lv, right=True)
    return save_e(ui, 'E3  Right column', "in vanilla's top-right spot, a column down the edge, text to its left", 'E3-right-column')

def health_tab():
    """Inventory open: every moodle shows (low importance too); hover one for its name and line."""
    import pdoll
    pdoll.set_light('regular')
    sc, cv = pdoll.doll_screen('health', injured=True)
    IX, IY, IW, PY, PH = pdoll.IX, pdoll.IY, pdoll.IW, pdoll.PY, pdoll.PH
    oy = IY + 24
    pdoll.orb(cv, IX + 24, oy, 21, 3.9 / 5.0, (0xC8, 0x1E, 0x1E)); pdoll.orb(cv, IX + IW - 24, oy, 21, 0.62, pdoll.SAN)
    pdoll.ctext(cv, IX + 24, oy + 26, 'Blood', pdoll.TAN); pdoll.ctext(cv, IX + 24, oy + 36, '3.9 L', pdoll.VAL)
    pdoll.ctext(cv, IX + IW - 24, oy + 26, 'Sanity', pdoll.TAN); pdoll.ctext(cv, IX + IW - 24, oy + 36, '62%', pdoll.SAN)
    cx0, cw = IX + 54, IW - 108
    for j, (l, v, c) in enumerate([('Heart', '112 bpm', pdoll.WARN), ('Pressure', '98/61', pdoll.WARN), ('Oxygen', '96%', pdoll.VAL), ('Conscious', '100%', pdoll.VAL)]):
        pdoll.stat(cv, cx0, oy - 20 + j * 11, cw, l, v, c)
    y = oy + 50; pdoll.divider(cv, IX, IX + IW, y); y += 7; hw = (IW - 14) // 2
    rows = [('Hunger', 0.54, '54%', pdoll.WARN), ('Thirst', 0.71, '71%', (0x5A, 0xA8, 0xE8)),
            ('Fatigue', 0.30, '30%', pdoll.TAN), ('Warmth', 0.80, '36.1 C', pdoll.GOOD)]
    for j, (l, f, v, c) in enumerate(rows):
        x = IX + (j % 2) * (hw + 14); yy = y + (j // 2) * 18
        pdoll.stat(cv, x, yy, hw, l, v, pdoll.VAL); pdoll.bar(cv, x, yy + 10, hw, f, c, 3)
    y += 42; pdoll.divider(cv, IX, IX + IW, y); y += 8
    hov = 1
    for i, (k, lv, t) in enumerate(ACTIVE):
        x = IX + i * 21
        paste(cv, moodle(k, lv, t), x, y + (-1 if i == hov else 0))
    k, lv, t = ACTIVE[hov]
    moodle_text(cv, IX, y + 24, k, lv)
    sc.compose('Health tab', 'inventory open: all moodles show, low-importance ones too; hover one to read it', '__tmp')
    os.makedirs(D + '/alternatives', exist_ok=True)
    os.replace(f'{OUT}/inventory/inv-__tmp.png', f'{D}/alternatives/health-tab.png')

def e1_hover():
    """E1 with the inventory open: the corner row stays where it is, low-importance moodles join it, and hovering
    one shows its name and line to the right of the row (no box), like Casualties: Unknown."""
    import pdoll
    pdoll.set_light('regular')
    sc, cv = pdoll.doll_screen('inventory')
    gx = pdoll.PX + (pdoll.PW - 234) // 2; gy = pdoll.PY + pdoll.PH - 12 - 76
    pdoll.dashed(cv, pdoll.IX, pdoll.IY, pdoll.IX + pdoll.IW, gy - 8, (0x4A, 0x40, 0x2C, 140))
    pdoll.grid13(cv, gx, gy)
    x0, y0 = 6, GH - 21; hov = 1
    for i, (k, lv, t) in enumerate(ACTIVE):
        paste(sc.top, moodle(k, lv, t), x0 + i * 20, y0 - (1 if i == hov else 0))
    k, lv, t = ACTIVE[hov]
    moodle_text(sc.top, x0 + len(ACTIVE) * 20 + 4, y0, k, lv)
    sc.compose('E1  Corner row / inventory open', 'all moodles show, low-importance ones too; hover one to read it', '__tmp')
    os.replace(f'{OUT}/inventory/inv-__tmp.png', f'{D}/E1-inventory-hover.png')

def export_sprites(res):
    """Game textures: gui/sprites/moodle/<id>.png (11x11 pictogram; the shape is drawn in code) and
    mob_effect/<id>.png (18x18 moodle) for the mod's own effects."""
    for sub in ('gui/sprites/moodle', 'mob_effect'): os.makedirs(f'{res}/{sub}', exist_ok=True)
    for k in ICONS:
        pict(k).save(f'{res}/gui/sprites/moodle/{k}.png')
        moodle(k, 1 if k in GOOD_KINDS else 2).save(f'{res}/mob_effect/{k}.png')

if __name__ == '__main__':
    if sys.argv[1:2] == ['export']: export_sprites(sys.argv[2]); print('ok'); sys.exit()
    sheet_set(); e1(); e1_hover(); e2(); e3(); health_tab(); print('ok')
