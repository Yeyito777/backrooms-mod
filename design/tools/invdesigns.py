import os
import sys; sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from inv import *

# ---------- 1: Split (vanilla+) ----------
def d1():
    sc = Screen()
    cv = sc.fg
    T = 97; L = 158; LW = 132; R = L + LW + 4; RW = 176; H = 166
    panel(cv, L, T, LW, H)
    # viewport
    vx0, vy0, vx1, vy1 = L + 28, T + 7, L + LW - 7, T + H - 7
    inset(cv, vx0, vy0, vx1, vy1, (0, 0, 0, 0)); sc.holes.append((vx0, vy0, vx1, vy1))
    for i, a in enumerate(ARMOR): gear(cv, L + 8, T + 8 + i * 18, a, worn=None)
    gear(cv, L + 8, T + H - 25, 'slot/shield')
    sc.model((vx0 + vx1) / 2, vy1 - 6, 128, clip=(vx0, vy0, vx1, vy1), shadow=True)
    sc.post.append(lambda img, ph: ph == 'pre' and img.alpha_composite(Image.new('RGBA', ((vx1 - vx0) * S, (vy1 - vy0) * S), (0, 0, 0, 120)), (vx0 * S, vy0 * S)))
    panel(cv, R, T, RW, H)
    dashed(cv, R + 7, T + 7, R + RW - 7, T + 66, (0x37, 0x37, 0x37, 160))
    text(cv, R + 8, T + 72, 'Inventory', (0x40, 0x40, 0x40), shadow=False)
    grid(cv, R + 8, T + 84, hover=31)
    tooltip_at(sc.top, R + 8 + 4 * 18 + 16, T + 84 + 58 - 14, 2)
    sc.compose('1  Split', 'vanilla look: model in its own panel with armor, inventory panel with the freed space on top', '1-split')

# ---------- 2: Paper doll ----------
def d2():
    sc = Screen(blur=2.6, dark=0.42)
    cv = sc.fg
    mx, feet = 196, 306
    # spotlight
    def spot(img, ph):
        if ph != 'pre': return
        g = Image.new('RGBA', img.size)
        ImageDraw.Draw(g).ellipse(((mx - 70) * S, (feet - 190) * S, (mx + 70) * S, (feet + 16) * S), fill=(255, 236, 170, 46))
        img.alpha_composite(g.filter(ImageFilter.GaussianBlur(30 * S)))
    sc.post.append(spot)
    sc.model(mx, feet, 176, yaw=-0.35, shadow=True)
    lx, rx = mx - 86, mx + 70
    for i, a in enumerate(ARMOR): gear(cv, lx, 104 + i * 24, a, dslot, worn=None)
    right = [('slot/shield', None), ('lantern', None), ('bundle', ('bundle', 2)), ('name_tag', None)]
    for i, (a, w) in enumerate(right): gear(cv, rx, 104 + i * 24, a, dslot, worn=w)
    # stat rows under doll (future space)
    dashed(cv, mx - 86, feet + 12, mx + 88, feet + 40, (255, 255, 255, 60))
    px0 = 330; py0 = 84; pw = 182; ph = 196
    dark_panel(cv, px0, py0, pw, ph)
    text(cv, px0 + 9, py0 + 7, 'Inventory', WHITE)
    rect(cv, px0 + 8, py0 + 18, px0 + pw - 8, py0 + 19, (255, 255, 255, 30))
    dashed(cv, px0 + 8, py0 + 24, px0 + pw - 8, py0 + 96, (255, 255, 255, 60))
    grid(cv, px0 + 11, py0 + 104, dslot, hover=15)
    tooltip_at(sc.top, px0 + 11 + 6 * 18 + 16, py0 + 104 + 18 - 12, 4)
    sc.compose('2  Paper Doll', 'model stands in the world, gear slots around it, dark modern panels (Diablo, Path of Exile)', '2-paper-doll')

# ---------- 3: Portrait ----------
def d3():
    sc = Screen(blur=3, dark=0.45)
    cv = sc.fg
    sc.model(170, 470, 420, yaw=-0.62, pitch=0.06)
    def grad(img, ph):
        if ph != 'mid': return
        g = Image.new('RGBA', (GW * S, GH * S))
        d = ImageDraw.Draw(g)
        for yy in range(0, GH * S, 3):
            a = int(200 * max(0, (yy / (GH * S) - 0.55) / 0.45) ** 1.4)
            d.rectangle((0, yy, 330 * S, yy + 2), fill=(10, 9, 8, a))
        img.alpha_composite(g)
    sc.post.append(grad)
    px0, py0, pw, ph = 300, 30, 190, 296
    # tabs
    tabs = ['bundle', 'compass_16', 'written_book', 'clock_00']
    for i, t in enumerate(tabs):
        tx = px0 + 4 + i * 29
        sel = i == 0
        panel(cv, tx, py0 - (2 if sel else 0), 27, 30 if sel else 24)
        if not sel: rect(cv, tx + 2, py0 + 2, tx + 25, py0 + 22, (0xA0, 0xA0, 0xA0, 255))
        paste(cv, item(t), tx + 5, py0 + 4)
    panel(cv, px0, py0 + 24, pw, ph - 24)
    rect(cv, px0 + 5, py0 + 24, px0 + 30, py0 + 28, (0xC6, 0xC6, 0xC6, 255))
    y = py0 + 34
    text(cv, px0 + 8, y, 'Equipment', (0x40, 0x40, 0x40), shadow=False)
    for i, a in enumerate(ARMOR + ['slot/shield']):
        gear(cv, px0 + 8 + i * 18 + (6 if i == 4 else 0), y + 11, a, worn=None)
    dashed(cv, px0 + 7, y + 34, px0 + pw - 7, y + 150, (0x37, 0x37, 0x37, 160))
    text(cv, px0 + 8, y + 156, 'Inventory', (0x40, 0x40, 0x40), shadow=False)
    grid(cv, px0 + 15, y + 168)
    sc.compose('3  Portrait', 'huge model fills the left half, tabbed inventory with lots of room (fighting-game select screens)', '3-portrait')

# ---------- 4: CCTV (Backrooms-native) ----------
def wallpaper(cv, x, y, w, h):
    base = (0xC9, 0xB9, 0x7C)
    rect(cv, x, y, x + w, y + h, base + (255,))
    for xx in range(x, x + w):
        if (xx - x) % 6 in (0,): rect(cv, xx, y, xx + 1, y + h, (0xB4, 0xA3, 0x66, 255))
        if (xx - x) % 6 == 3: rect(cv, xx, y, xx + 1, y + h, (0xD3, 0xC4, 0x8A, 255))
    r = random.Random(4)
    for _ in range(w * h // 40):
        px(cv, r.randrange(x, x + w), r.randrange(y, y + h), (0x8A, 0x7A, 0x40, 40))
    # baseboard + top shade
    rect(cv, x, y + h - 5, x + w, y + h, (0x6E, 0x55, 0x33, 255)); rect(cv, x, y + h - 5, x + w, y + h - 4, (0x8E, 0x70, 0x46, 255))
    rect(cv, x, y, x + w, y + 1, (0xE6, 0xDA, 0xA8, 255))
    ring(cv, x - 1, y - 1, w + 2, h + 2, (0x2A, 0x22, 0x14, 255))
def tslot(cv, x, y):
    rect(cv, x - 1, y - 1, x + 17, y + 17, (0x6B, 0x5C, 0x30, 255))
    rect(cv, x - 1, y - 1, x + 17, y, (0x4A, 0x3E, 0x1E, 255)); rect(cv, x - 1, y, x, y + 17, (0x4A, 0x3E, 0x1E, 255))
    rect(cv, x, y + 16, x + 17, y + 17, (0xE0, 0xD2, 0x98, 255)); rect(cv, x + 16, y, x + 17, y + 16, (0xE0, 0xD2, 0x98, 255))
    rect(cv, x, y, x + 16, y + 16, (0x9C, 0x8A, 0x52, 255))
def d4():
    sc = Screen(blur=2.2, dark=0.4)
    cv = sc.fg
    L, T, Wd, H = 154, 82, 332, 200
    wallpaper(cv, L, T, Wd, H)
    # monitor
    mx0, my0, mx1, my1 = L + 10, T + 10, L + 128, T + 150
    rect(cv, mx0 - 5, my0 - 5, mx1 + 5, my1 + 5, (0x1C, 0x1C, 0x1A, 255)); ring(cv, mx0 - 5, my0 - 5, mx1 - mx0 + 10, my1 - my0 + 10, (0x3C, 0x3C, 0x38, 255))
    rect(cv, mx0 + 30, my1 + 5, mx1 - 30, my1 + 8, (0x1C, 0x1C, 0x1A, 255))
    def feed(img, ph):
        if ph == 'pre':
            src = Image.open(BGSRC).convert('RGBA').crop((620, 330, 1260, 1059)).resize(((mx1 - mx0) * S, (my1 - my0) * S), Image.LANCZOS)
            img.alpha_composite(src, (mx0 * S, my0 * S))
        if ph == 'mid':
            reg = img.crop((mx0 * S, my0 * S, mx1 * S, my1 * S)).convert('L')
            reg = ImageOps_colorize(reg)
            d = ImageDraw.Draw(reg)
            for yy in range(0, reg.height, 3): d.line((0, yy, reg.width, yy), fill=(0, 0, 0, 60))
            vig = Image.new('L', reg.size, 0); ImageDraw.Draw(vig).ellipse((-reg.width * 0.3, -reg.height * 0.2, reg.width * 1.3, reg.height * 1.2), fill=255)
            vig = vig.filter(ImageFilter.GaussianBlur(40)); dk = Image.new('RGBA', reg.size, (0, 0, 0, 255)); dk.putalpha(vig.point(lambda v: 200 - v * 200 // 255))
            reg.alpha_composite(dk); img.alpha_composite(reg, (mx0 * S, my0 * S))
    sc.post.append(feed); sc.holes.append((mx0, my0, mx1, my1))
    sc.model((mx0 + mx1) / 2, my1 - 8, 122, yaw=-0.3, pitch=0.2, clip=(mx0, my0, mx1, my1))
    # OSD text on monitor (fg layer, over feed)
    tp = sc.top
    text(tp, mx0 + 4, my0 + 4, 'CAM 03', (0xE8, 0xE8, 0xE0))
    rect(tp, mx1 - 30, my0 + 5, mx1 - 25, my0 + 10, (0xE0, 0x20, 0x20, 255)); text(tp, mx1 - 22, my0 + 4, 'REC', (0xE8, 0xE8, 0xE0))
    text(tp, mx0 + 4, my1 - 12, '03:33:07', (0xE8, 0xE8, 0xE0))
    # gear row under monitor
    for i, a in enumerate(ARMOR + ['slot/shield']): gear(cv, mx0 + 4 + i * 22, my1 + 14 if False else T + 168, a, tslot, worn=None)
    gx = L + 154
    dashed(cv, gx - 1, T + 10, gx + 162 + 1, T + 92, (0x4A, 0x3E, 0x1E, 200))
    grid(cv, gx, T + 116, tslot)
    text(cv, gx, T + 104, 'Inventory', (0x3A, 0x30, 0x18), shadow=False)
    sc.compose('4  CCTV', 'Backrooms-native: wallpaper panel, your character on a security-camera feed', '4-cctv')

def ImageOps_colorize(gray):
    from PIL import ImageOps
    return ImageOps.colorize(gray, black=(8, 14, 10), mid=(70, 110, 80), white=(210, 235, 200)).convert('RGBA')

if __name__ == '__main__':
    for n in (sys.argv[1:] or ['1', '2', '3', '4']):
        globals()['d' + n](); print('ok', n)
