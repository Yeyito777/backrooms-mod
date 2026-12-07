"""Chosen title style (Last Light, no title) carried into Singleplayer / Multiplayer / Options.
Menus drill down to the right as columns; the one lit room stays on the right with its flicker."""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from titles import *

DIM = (58, 56, 52); MID = (176, 172, 158)
_src = Image.open(L0).resize((W, H), Image.LANCZOS)
_sh = 380; _s = Image.new('RGB', (W, H)); _s.paste(_src, (_sh, 0)); _s = arr(_s)
_LX, _LY = 1000 + _sh, 140
_rev = radial(_LX, _LY + 330, 640, 2.6)[..., None]; _bl = radial(_LX, _LY, 140, 2.2, 1.8, 0.6)[..., None]
FR = 48
PAT = [1.0] * FR
for i, v in [(27, 0.1), (28, 0.0), (29, 0.6), (30, 0.05)]: PAT[i] = v
def scene(i, dim=1.0):
    L = PAT[i] * dim
    return img((_s * _rev * 0.9 + np.array([255, 252, 230]) * _bl * 0.6) * L).convert('RGBA')

def col(ui, x, y, items, hover, active=True, gap=14):
    """items: list of str or (str, sub, right). Returns y after list."""
    for k, it in enumerate(items):
        if it is None: y += gap // 2; continue
        name, sub, right = (it, None, None) if isinstance(it, str) else it
        hov = k == hover
        if active:
            c = LIT if hov else GRAY
            xx = x
            if hov: mcrect(ui, x, y + 3, x + 4, y + 5, LIT + (255,)); xx += 8
        else:
            c = MID if hov else DIM; xx = x
        mctext(ui, xx, y, name, c)
        if right and active: right(ui, x, y, hov)
        y += gap
        if hov and sub and active:
            mctext(ui, xx, y - 3, sub, FOOT); y += 9
    return y
def mainmenu(ui, sel=None):
    col(ui, 40, 150, MENU, HOVER if sel is None else sel, active=sel is None)
def footer_ui(ui):
    mctext(ui, 8, 350, 'Backrooms 0.1', FOOT)
    s_ = 'Copyright Mojang AB. Do not distribute!'; mctext(ui, 632 - mctw(s_), 350, s_, FOOT)

def render(name, build, dim=1.0):
    ui = Image.new('RGBA', (640, 360)); build(ui); up = ui.resize((W, H), Image.NEAREST)
    out = []
    for i in range(FR):
        im = scene(i, dim); im.alpha_composite(up); out.append(im.convert('RGB'))
    write(out, name, sub='menus')

def b_main(ui): mainmenu(ui); footer_ui(ui)

def b_single(ui):
    mainmenu(ui, 0)
    worlds = [('Lobby Run', 'Level 0   yesterday', None), ('Pipe Dreams', 'Level 2   3 days ago', None),
              ('Hardcore 2', 'Level 1   last week', None), ('Test World', 'Level 0   last month', None)]
    y = col(ui, 136, 150, worlds, 0)
    col(ui, 136, y + 10, ['New World', 'Back'], -1)

def ping(ui, x, y, bars, col_):
    for b in range(4):
        h = 2 + b * 2; c = col_ if b < bars else DIM
        mcrect(ui, x + b * 3, y + 8 - h, x + b * 3 + 2, y + 8, c + (255,))
def b_multi(ui):
    mainmenu(ui, 1)
    def srv(bars, players):
        def f(ui, x, y, hov):
            mctext(ui, x + 118 - mctw(players), y, players, LIT if hov else FOOT)
            ping(ui, x + 124, y, bars, (150, 190, 120) if bars > 1 else (190, 120, 90))
        return f
    servers = [('Survivors', 'Almond water at spawn', srv(4, '7/20')), ('Level Fun', None, srv(3, '2/10')),
               ('Night Shift', None, srv(1, '0/16')), ('Old Office', None, srv(0, ''))]
    y = col(ui, 136, 150, servers, 0)
    col(ui, 136, y + 10, ['Add Server', 'Direct Connect', 'Back'], -1)

def b_options(ui):
    mainmenu(ui, 2); options_cols(ui)
def options_cols(ui):
    """Options categories + Video settings columns (shared by the title screen and the pause menu)."""
    cats = ['Video', 'Sound', 'Controls', 'Language', 'Chat', 'Skin', 'Resource Packs', 'Accessibility', None, 'Back']
    col(ui, 136, 150, cats, 0, active=False)
    x0, w = 236, 190
    def slider(y, frac, val):
        a0, a1 = x0 + 96, x0 + w - 28
        mcrect(ui, a0, y + 4, a1, y + 5, DIM + (255,))
        kx = a0 + int((a1 - a0) * frac)
        mcrect(ui, a0, y + 4, kx, y + 5, GRAY + (255,)); mcrect(ui, kx - 1, y + 2, kx + 2, y + 7, LIT + (255,))
        mctext(ui, x0 + w - mctw(val), y, val, GRAY)
    rows = [('Brightness', 0.35, '35%'), ('Render Distance', 0.5, '12'), ('Max Framerate', 0.6, '120'),
            ('FOV', 0.45, '80'), ('Graphics', None, 'Fancy'), ('View Bobbing', None, 'On'), ('Fullscreen', None, 'On')]
    y = 150
    for k, (lab, f, v) in enumerate(rows):
        hov = k == 0
        xx = x0
        if hov: mcrect(ui, x0, y + 3, x0 + 4, y + 5, LIT + (255,)); xx += 8
        mctext(ui, xx, y, lab, LIT if hov else GRAY)
        if f is not None: slider(y, f, v)
        else: mctext(ui, x0 + w - mctw(v), y, v, GRAY)
        y += 14

if __name__ == '__main__':
    render('1-main', b_main); render('2-singleplayer', b_single); render('3-multiplayer', b_multi); render('4-options', b_options, dim=0.55)
    print('ok')

# ---------- first launch: brightness calibration (Lethal Company style) ----------
def calibration(frames=72):
    from pdoll import icon_img
    ICON_V, BG_V = 6, 2                      # raw icon / background levels before gamma
    icon = icon_img('smiler')                # 16x16 pixel smile
    mask = icon.getchannel('A').resize((16 * 5 * 3, 16 * 5 * 3), Image.NEAREST)
    base = Image.new('L', (W, H), BG_V)
    base.paste(ICON_V, (W // 2 - mask.width // 2, 330 - mask.height // 2), mask)
    base = np.asarray(base).astype(np.float32) / 255.0
    def slider_at(i):                         # sweep right, overshoot, settle on "barely visible"
        k = i / (frames - 1)
        if k < 0.45: return 0.12 + (0.9 - 0.12) * (k / 0.45) ** 1.2
        if k < 0.75: return 0.9 - (0.9 - 0.42) * ((k - 0.45) / 0.30)
        return 0.42
    out = []
    for i in range(frames):
        s = slider_at(i); g = 0.6 + s * 2.6
        im = Image.fromarray((255 * base ** (1 / g)).astype(np.uint8)).convert('RGBA')
        ui = Image.new('RGBA', (640, 360))
        msg = 'Adjust until the icon is barely visible'
        mctext(ui, 320 - mctw(msg) // 2, 214, msg, GRAY)
        a0, a1, y = 250, 390, 236
        mcrect(ui, a0, y + 4, a1, y + 5, DIM + (255,))
        kx = a0 + int((a1 - a0) * s)
        mcrect(ui, a0, y + 4, kx, y + 5, GRAY + (255,)); mcrect(ui, kx - 1, y + 1, kx + 2, y + 8, LIT + (255,))
        c = 'Continue'; cx = 320 - mctw(c) // 2
        mctext(ui, cx, 262, c, LIT if i >= int(frames * 0.8) else GRAY)
        if i >= int(frames * 0.8): mcrect(ui, cx - 8, 265, cx - 4, 267, LIT + (255,))
        im.alpha_composite(ui.resize((W, H), Image.NEAREST)); out.append(im.convert('RGB'))
    # still = settled state
    write([out[-1]] + out, '0-brightness', sub='menus')

# ---------- calibration v2: notched slider + abstract icons ----------
N = 21
def _grid(fn):
    m = Image.new('L', (N, N), 0); p = m.load()
    for y in range(N):
        for x in range(N):
            if fn(x - 10, y - 10): p[x, y] = 255
    return m
def ic_labyrinth():
    m = Image.new('L', (N, N), 0); d = ImageDraw.Draw(m)
    x0, y0, x1, y1 = 0, 0, 20, 20; pts = [(x0, y1)]
    while x1 - x0 >= 2 and y1 - y0 >= 2:
        pts += [(x0, y0), (x1, y0), (x1, y1), (x0 + 2, y1)]
        x0 += 2; y0 += 2; x1 -= 2; y1 -= 2
        pts += [(x0, y1)]
    d.line(pts, fill=255, width=1); return m
def ic_recursion():
    def f(x, y):
        r = max(abs(x), abs(y))
        if r % 3 != 0 or r == 0: return r == 0
        return not (y == r and abs(x) <= 0)       # a doorway gap at the bottom of every square
    return _grid(f)
def ic_sigil():
    def f(x, y):
        d = math.hypot(x, y)
        if 9.3 <= d <= 10.3: return True
        # inscribed triangle, point up
        if y == 5 and abs(x) <= 8: return True
        if -9 <= y <= 5 and abs(abs(x) - (y + 9) * 0.57) < 0.55: return True
        return (x == 0 and -2 <= y <= 0)
    return _grid(f)
def ic_eye():
    def f(x, y):
        top = -6 * (1 - (x / 10) ** 2); bot = -top
        on_lid = abs(x) <= 10 and (abs(y - round(top)) == 0 or abs(y - round(bot)) == 0)
        return on_lid or math.hypot(x, y) <= 2.6 or (abs(x) <= 0 and y <= -8)
    return _grid(f)
def ic_octagram():
    def f(x, y):
        a = max(abs(x), abs(y)) == 7
        b = abs(abs(x) + abs(y) - 10) < 0.6 and max(abs(x), abs(y)) <= 10
        return a or b or (x == 0 and y == 0)
    return _grid(f)
def ic_vesica():
    def f(x, y):
        a = abs(math.hypot(x + 3.5, y) - 6.5) < 0.6
        b = abs(math.hypot(x - 3.5, y) - 6.5) < 0.6
        return a or b or (x == 0 and abs(y) <= 1)
    return _grid(f)
ICONS2 = [('labyrinth', ic_labyrinth), ('recursion', ic_recursion), ('sigil', ic_sigil),
          ('eye', ic_eye), ('octagram', ic_octagram), ('vesica', ic_vesica)]

NOTCHES = 14
def notched(ui, cx, y, idx, n=NOTCHES):
    w, gap = 5, 3; total = n * w + (n - 1) * gap; x = cx - total // 2
    for k in range(n):
        if k == idx: c, top, bot = LIT, y, y + 9
        elif k < idx: c, top, bot = GRAY, y + 2, y + 7
        else: c, top, bot = DIM, y + 2, y + 7
        mcrect(ui, x, top, x + w, bot, c + (255,)); x += w + gap
def cal_frame(mask, idx, cont_lit, n=NOTCHES):
    ICON_V, BG_V = 6, 2
    big = mask.resize((N * 4 * 3, N * 4 * 3), Image.NEAREST)
    base = Image.new('L', (W, H), BG_V); base.paste(ICON_V, (W // 2 - big.width // 2, 320 - big.height // 2), big)
    s = idx / (n - 1); g = 0.6 + s * 2.6
    im = Image.fromarray((255 * (np.asarray(base).astype(np.float32) / 255) ** (1 / g)).astype(np.uint8)).convert('RGBA')
    ui = Image.new('RGBA', (640, 360))
    msg = 'Adjust until the icon is barely visible'; mctext(ui, 320 - mctw(msg) // 2, 214, msg, GRAY)
    notched(ui, 320, 234, idx)
    c = 'Continue'; cx = 320 - mctw(c) // 2
    mctext(ui, cx, 262, c, LIT if cont_lit else GRAY)
    if cont_lit: mcrect(ui, cx - 8, 265, cx - 4, 267, LIT + (255,))
    im.alpha_composite(ui.resize((W, H), Image.NEAREST)); return im.convert('RGB')
def calibration_v2():
    d = f'{OUT}/titlescreen/menus/brightness'; os.makedirs(d, exist_ok=True)
    stills = []
    for name, fn in ICONS2:
        im = cal_frame(fn(), 6, True); im.save(f'{d}/{name}.png'); stills.append(im)
    # contact sheet, brightened 2.2x so the icons read in a thumbnail (real screens stay as rendered)
    sheet = Image.new('RGB', (1920, 1080))
    for k, im in enumerate(stills):
        t = Image.eval(im.crop((600, 160, 1320, 830)), lambda v: min(255, int(v * 2.2))).resize((560, 521))
        sheet.paste(t, ((k % 3) * 640 + 40, (k // 3) * 540 + 10))
    sheet.save(f'{d}/sheet.png')
    # stepping animation for the first icon
    seq = list(range(0, 12)) + list(range(12, 5, -1)) + [6] * 8
    frames = [cal_frame(ICONS2[0][1](), i, k >= len(seq) - 6) for k, i in enumerate(seq)]
    write(frames, 'brightness/labyrinth', fps=6, sub='menus')

# ---------- calibration v3: pixelated Burning Ship ----------
def burning_ship(gw=64, gh=42, cx=-1.755, cy=-0.035, w=0.1, it=90, ss=3):
    """Escape-time field on a coarse grid (each cell = ss x ss samples averaged). 1.0 = inside the set."""
    h = w * gh / gw
    xs = np.linspace(cx - w / 2, cx + w / 2, gw * ss); ys = np.linspace(cy - h / 2, cy + h / 2, gh * ss)
    C = xs[None, :] + 1j * ys[:, None]
    Z = np.zeros_like(C); n = np.full(C.shape, float(it))
    for k in range(it):
        Z = (np.abs(Z.real) + 1j * np.abs(Z.imag)) ** 2 + C
        esc = (np.abs(Z) > 4) & (n == it); n[esc] = k; Z[np.abs(Z) > 4] = 4
    f = (n / it).reshape(gh, ss, gw, ss).mean(axis=(1, 3))
    return f
SHIP_CORRECT = 2          # notch 3: the hull first shows, barely
SHIP_CELL = 3             # GUI px per fractal cell
def ship_bands(gw=214, gh=120):
    # whole screen is the fractal (no frame edge); hull sits on the message line so the full detail runs into it
    f = burning_ship(gw, gh, cx=-1.749, cy=-0.013, w=0.22, it=200, ss=4)
    band = np.full(f.shape, 99, np.int32)
    band[f >= 0.999] = 0
    esc = f[f < 0.999]
    edges = np.percentile(esc, [99, 97, 94.5, 91, 87, 82, 76, 69, 61, 52, 42])
    for b, e in enumerate(edges, start=1):
        band[(f < 0.999) & (f >= e) & (band == 99)] = b
    return band
_BANDS = None
def ship_frame(idx, cont_lit, n=NOTCHES):
    global _BANDS
    if _BANDS is None: _BANDS = ship_bands()
    band = _BANDS
    s = idx / (n - 1); g = 0.6 + s * 2.6
    bg = 255 * (2 / 255) ** (1 / g)
    shown = idx - SHIP_CORRECT                             # one more band per notch above notch 3
    amp = 6.0 + 1.5 * max(0, idx - SHIP_CORRECT)
    delta = np.where(band <= shown, amp * (1 - 0.055 * np.minimum(band, 11)), 0.0)
    gh, gw = band.shape
    yy, xx = np.mgrid[0:gh, 0:gw].astype(np.float32)
    k = SHIP_CELL * 3
    field = np.kron(bg + delta, np.ones((k, k), np.float32))
    x0 = (field.shape[1] - W) // 2
    base = field[:H, x0:x0 + W]
    im = Image.fromarray(np.clip(base, 0, 255).astype(np.uint8)).convert('RGBA')
    ui = Image.new('RGBA', (640, 360))
    msg = 'Adjust until the icon is barely visible'; mctext(ui, 320 - mctw(msg) // 2, 214, msg, GRAY)
    notched(ui, 320, 234, idx)
    c = 'Continue'; cx = 320 - mctw(c) // 2
    mctext(ui, cx, 262, c, LIT if cont_lit else GRAY)
    if cont_lit: mcrect(ui, cx - 8, 265, cx - 4, 267, LIT + (255,))
    im.alpha_composite(ui.resize((W, H), Image.NEAREST)); return im.convert('RGB')
def calibration_ship():
    seq = list(range(0, 14)) + list(range(13, SHIP_CORRECT - 1, -1)) + [SHIP_CORRECT] * 10
    frames = [ship_frame(i, k >= len(seq) - 7) for k, i in enumerate(seq)]
    write([ship_frame(SHIP_CORRECT, True)] + frames, '0-brightness', fps=5, sub='menus')
    row = Image.new('RGB', (1920, 600))
    for j, i in enumerate([2, 5, 9, 13]):
        im = ship_frame(i, i == SHIP_CORRECT).crop((300, 0, 1620, 1080))
        row.paste(Image.eval(im, lambda v: min(255, int(v * 3))).resize((440, 360)), (24 + j * 474, 120))
    row.save(f'{OUT}/titlescreen/menus/brightness/ship-steps-brightened.png')
