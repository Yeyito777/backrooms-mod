"""Title screen concepts (dark): A Elden (Souls/Elden Ring), B Hellgate (Diablo IV), C Last Light (Souls bonfire, pixel font).
Renders a PNG still and an MP4 loop per concept into design/titlescreen/."""
import os, sys, math, random, subprocess, tempfile
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageFilter, ImageOps
from base import text as mctext, tw as mctw, rect as mcrect
from assets import OUT, RESEARCH

W, H = 1920, 1080
BR = RESEARCH
L0 = BR + '/agent-2/final2/L0_wide.png'
L2 = BR + '/agent-2/final2/L2_wide_b.png'
FONT = '/usr/share/fonts/gsfonts/'
def F(name, size): return ImageFont.truetype(FONT + name, size)
MENU = ['Singleplayer', 'Multiplayer', 'Options', 'Quit']
HOVER = 0

def arr(im): return np.asarray(im.convert('RGB')).astype(np.float32)
def img(a): return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), 'RGB')
def radial(cx, cy, r, power=1.5, sx=1.0, sy=1.0):
    ys, xs = np.mgrid[0:H, 0:W].astype(np.float32)
    d = np.sqrt(((xs - cx) / sx) ** 2 + ((ys - cy) / sy) ** 2) / r
    return np.clip(1 - d, 0, 1) ** power
def vignette(strength=0.8):
    ys, xs = np.mgrid[0:H, 0:W].astype(np.float32)
    d = np.sqrt(((xs - W / 2) / (W / 2)) ** 2 + ((ys - H / 2) / (H / 2)) ** 2)
    return np.clip(1 - strength * np.clip(d - 0.35, 0, 1) ** 1.3, 0, 1)
def spaced(draw, xy, s, font, fill, spacing, anchor_center=True):
    widths = [draw.textlength(ch, font=font) for ch in s]
    total = sum(widths) + spacing * (len(s) - 1)
    x, y = xy
    if anchor_center: x -= total / 2
    for ch, w in zip(s, widths):
        draw.text((x, y), ch, font=font, fill=fill); x += w + spacing
    return total
def write(frames, name, fps=12, sub=''):
    d = f'{OUT}/titlescreen' + (f'/{sub}' if sub else ''); os.makedirs(d, exist_ok=True)
    frames[0].save(f'{d}/{name}.png')
    with tempfile.TemporaryDirectory() as td:
        for i, f in enumerate(frames): f.save(f'{td}/f{i:03d}.png')
        subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-framerate', str(fps), '-i', f'{td}/f%03d.png',
                        '-vf', 'scale=1920:1080', '-c:v', 'libx264', '-pix_fmt', 'yuv420p', '-crf', '20', f'{d}/{name}.mp4'], check=True)
def footer(draw, font, col):
    draw.text((24, H - 40), 'Backrooms 0.1', font=font, fill=col)
    s = 'Copyright Mojang AB. Do not distribute!'
    draw.text((W - 24 - draw.textlength(s, font=font), H - 40), s, font=font, fill=col)

class Dust:
    def __init__(self, n, box, seed=1):
        r = random.Random(seed); x0, y0, x1, y1 = box
        self.p = [(r.uniform(x0, x1), r.uniform(y0, y1), r.uniform(0.6, 2.2), r.uniform(0, 6.28), r.uniform(4, 14)) for _ in range(n)]
        self.box = box
    def draw(self, base, t, light, tint=(255, 240, 200)):
        x0, y0, x1, y1 = self.box; layer = Image.new('RGBA', (W, H)); d = ImageDraw.Draw(layer)
        for (x, y, sz, ph, sp) in self.p:
            yy = y0 + ((y - y0) + t * sp * 6) % (y1 - y0)
            xx = x + math.sin(ph + t * 6.28) * 14
            a = light(xx, yy)
            if a > 0.02: d.ellipse((xx - sz, yy - sz, xx + sz, yy + sz), fill=tint + (int(220 * a),))
        base.alpha_composite(layer.filter(ImageFilter.GaussianBlur(0.8)))

# ======================= A: ELDEN =======================
def concept_a(frames=36):
    src = arr(Image.open(L0).resize((W, H), Image.LANCZOS))
    lum = src.mean(axis=2, keepdims=True)
    cold = lum * np.array([0.85, 0.9, 1.0]) * 0.55 + src * 0.45      # drained of colour
    LX, LY = 1000, 150
    reveal = radial(LX, LY + 260, 820, 2.2, 1.25, 1.0)[..., None]
    bloom = radial(LX, LY, 170, 2.0, 1.6, 0.7)[..., None]
    vg = vignette(1.0)[..., None]
    dust = Dust(70, (LX - 380, LY + 20, LX + 380, LY + 760), 3)
    tf = F('P052-Roman.otf', 150); tsmall = F('P052-Roman.otf', 34); mf = F('P052-Roman.otf', 34); ff = F('P052-Roman.otf', 20)
    out = []
    for i in range(frames):
        t = i / frames
        L = 0.94 + 0.06 * math.sin(t * 6.28 * 7)
        if i in (20, 21): L = 0.35
        if i == 22: L = 0.8
        a = cold * reveal * L * 0.85 + np.array([255, 250, 235]) * bloom * 0.55 * L
        a = a * vg
        im = img(a).convert('RGBA')
        dust.draw(im, t, lambda x, y: float(radial_pt(x, y, LX, LY + 260, 700)) * L)
        d = ImageDraw.Draw(im)
        # title
        spaced(d, (W / 2, 250), 'THE', tsmall, (190, 182, 160, 255), 18)
        spaced(d, (W / 2, 290), 'BACKROOMS', tf, (222, 214, 192, 255), 22)
        cy = 475; d.line((W / 2 - 360, cy, W / 2 - 14, cy), fill=(150, 130, 90, 200), width=2); d.line((W / 2 + 14, cy, W / 2 + 360, cy), fill=(150, 130, 90, 200), width=2)
        d.polygon([(W / 2, cy - 8), (W / 2 + 8, cy), (W / 2, cy + 8), (W / 2 - 8, cy)], outline=(190, 165, 110, 255), width=2)
        # menu
        y = 640
        for k, m in enumerate(MENU):
            if k == HOVER:
                bar = Image.new('RGBA', (900, 52))
                bp = bar.load()
                for x in range(900):
                    al = int(42 * math.sin(math.pi * x / 899) ** 1.5)
                    for yy in range(52):
                        e = 1 - abs(yy - 26) / 26
                        bp[x, yy] = (255, 245, 220, int(al * min(1, e * 3)))
                im.alpha_composite(bar, (W // 2 - 450, y - 9))
                d.line((W / 2 - 300, y - 9, W / 2 + 300, y - 9), fill=(200, 180, 130, 60)); d.line((W / 2 - 300, y + 42, W / 2 + 300, y + 42), fill=(200, 180, 130, 60))
            col = (236, 228, 208, 255) if k == HOVER else (140, 134, 122, 255)
            w = d.textlength(m, font=mf); d.text((W / 2 - w / 2, y), m, font=mf, fill=col)
            y += 62
        footer(d, ff, (90, 86, 80, 255))
        out.append(im.convert('RGB'))
    write(out, 'A-elden')
def radial_pt(x, y, cx, cy, r): return max(0.0, 1 - math.hypot(x - cx, y - cy) / r) ** 1.6

# ======================= B: HELLGATE =======================
def concept_b(frames=36):
    src = Image.open(L2).resize((W, H), Image.LANCZOS)
    g = ImageOps.colorize(ImageOps.autocontrast(src.convert('L'), cutoff=1), black=(0, 0, 0), mid=(58, 14, 10), white=(225, 140, 80))
    base = arr(g) * 0.62 + arr(src) * 0.12
    base = 255 * (base / 255) ** 1.45
    VX, VY = 1107, 520
    vg = vignette(1.25)[..., None]
    glow = radial(VX, VY, 520, 2.0, 1.3, 1.0)[..., None]
    r = random.Random(9)
    embers = [(r.uniform(0, W), r.uniform(0, H), r.uniform(1.2, 3.2), r.uniform(20, 60), r.uniform(0, 6.28)) for _ in range(90)]
    tf = F('C059-Bold.otf', 168); mf = F('P052-Bold.otf', 30); ff = F('P052-Roman.otf', 20)
    # metallic title, pre-rendered
    tw_ = 1760; th = 380
    mask = Image.new('L', (tw_, th)); md = ImageDraw.Draw(mask)
    spaced(md, (tw_ / 2, 90), 'BACKROOMS', tf, 255, 14)
    grad = np.zeros((th, tw_, 3), np.float32)
    for y in range(th):
        k = max(0.0, min(1.0, (y - 90) / 220))
        c = np.array([236, 230, 220]) * (1 - k * 1.4) + np.array([120, 108, 96]) * k * 1.4 if k < 0.55 else np.array([150, 132, 112]) * (1 - (k - 0.55) * 1.6)
        grad[y] = np.clip(c, 30, 255)
    metal = img(grad).convert('RGBA'); metal.putalpha(mask)
    outline = mask.filter(ImageFilter.MaxFilter(7))
    ol = Image.new('RGBA', (tw_, th), (12, 6, 6, 255)); ol.putalpha(outline)
    redglow = Image.new('RGBA', (tw_, th), (200, 20, 10, 255)); redglow.putalpha(mask.filter(ImageFilter.MaxFilter(9)).filter(ImageFilter.GaussianBlur(22)).point(lambda v: int(v * 0.85)))
    out = []
    for i in range(frames):
        t = i / frames
        pulse = 0.55 + 0.45 * (0.5 + 0.5 * math.sin(t * 6.28 * 2))
        a = base * vg + np.array([255, 40, 20]) * glow * 0.35 * pulse
        im = img(a).convert('RGBA')
        lay = Image.new('RGBA', (W, H)); d = ImageDraw.Draw(lay)
        for (x, y, sz, sp, ph) in embers:
            yy = (y - t * sp * 9) % H; xx = x + math.sin(ph + t * 6.28 * 2) * 18
            al = int(200 * (0.5 + 0.5 * math.sin(ph + t * 12.56)))
            d.ellipse((xx - sz, yy - sz, xx + sz, yy + sz), fill=(255, 120, 50, al))
        im.alpha_composite(lay.filter(ImageFilter.GaussianBlur(1.2)))
        tx, ty = (W - tw_) // 2, 60
        im.alpha_composite(redglow, (tx, ty)); im.alpha_composite(ol, (tx, ty)); im.alpha_composite(metal, (tx, ty))
        d = ImageDraw.Draw(im)
        # plates
        pw, ph_ = 520, 64; y = 520
        for k, m in enumerate(MENU):
            x0 = W // 2 - pw // 2
            hov = k == HOVER
            d.rectangle((x0, y, x0 + pw, y + ph_), fill=(9, 7, 7, 232), outline=(0, 0, 0, 255), width=2)
            d.rectangle((x0 + 3, y + 3, x0 + pw - 3, y + ph_ - 3), outline=(150, 110, 60, 255) if hov else (58, 50, 44, 255), width=2)
            if hov:
                gl = Image.new('RGBA', (pw, ph_)); gd = ImageDraw.Draw(gl)
                gd.rectangle((6, 6, pw - 6, ph_ - 6), outline=(220, 40, 20, 160), width=6)
                im.alpha_composite(gl.filter(ImageFilter.GaussianBlur(6)), (x0, y)); d = ImageDraw.Draw(im)
            for cx, cy in [(x0 + 4, y + 4), (x0 + pw - 4, y + 4), (x0 + 4, y + ph_ - 4), (x0 + pw - 4, y + ph_ - 4)]:
                d.polygon([(cx, cy - 6), (cx + 6, cy), (cx, cy + 6), (cx - 6, cy)], fill=(190, 150, 90, 255) if hov else (90, 78, 64, 255))
            s = m.upper(); col = (240, 200, 130, 255) if hov else (176, 166, 150, 255)
            spaced(d, (W / 2, y + 15), s, mf, col, 5)
            y += ph_ + 16
        footer(d, ff, (110, 80, 70, 255))
        out.append(im.convert('RGB'))
    write(out, 'B-hellgate')

# ======================= C: LAST LIGHT =======================
def concept_c(frames=48):
    src = Image.open(L0).resize((W, H), Image.LANCZOS)
    sh = 330
    shifted = Image.new('RGB', (W, H)); shifted.paste(src, (sh, 0))
    s = arr(shifted)
    LX, LY = 1000 + sh, 140
    reveal = radial(LX, LY + 330, 700, 2.4, 1.0, 1.0)[..., None]
    bloom = radial(LX, LY, 150, 2.2, 1.8, 0.6)[..., None]
    vg = vignette(0.9)[..., None]
    rnd = random.Random(4)
    pattern = [1.0] * frames
    for i in [9, 10, 26, 27, 28, 30, 41]: pattern[i] = rnd.choice([0.05, 0.12, 0.3])
    pattern[29] = 0.9
    dust = Dust(50, (LX - 320, LY + 30, LX + 320, LY + 700), 8)
    out = []
    for i in range(frames):
        t = i / frames; L = pattern[i] * (0.97 + 0.03 * math.sin(i * 2.1))
        a = (s * reveal * 0.95 + np.array([255, 252, 230]) * bloom * 0.7) * L * vg
        im = img(a).convert('RGBA')
        dust.draw(im, t, lambda x, y: radial_pt(x, y, LX, LY + 300, 600) * L)
        # pixel UI at GUI scale 3
        ui = Image.new('RGBA', (640, 360))
        big = Image.new('RGBA', (mctw('BACKROOMS', True) + 2, 10)); mctext(big, 0, 0, 'BACKROOMS', (226, 220, 200), bold=True)
        ui.alpha_composite(big.resize((big.width * 4, big.height * 4), Image.NEAREST), (36, 84))
        mcrect(ui, 37, 128, 37 + big.width * 4 - 6, 129, (226, 220, 200, 90))
        y = 176
        for k, m in enumerate(MENU):
            hov = k == HOVER
            if hov: mcrect(ui, 37, y + 3, 43, y + 5, (245, 245, 225, 255))
            mctext(ui, 49 if hov else 37, y, m, (236, 232, 214) if hov else (122, 118, 108))
            y += 16
        mctext(ui, 8, 350, 'Backrooms 0.1', (80, 78, 72))
        s_ = 'Copyright Mojang AB. Do not distribute!'; mctext(ui, 632 - mctw(s_), 350, s_, (80, 78, 72))
        im.alpha_composite(ui.resize((W, H), Image.NEAREST))
        out.append(im.convert('RGB'))
    write(out, 'C-last-light')

# ======================= round 2: restrained =======================
GRAY = (118, 114, 106); LIT = (236, 232, 214); FOOT = (70, 68, 64)
def pixel_ui(title_xy, title_scale, menu_xy, center=False, title_alpha=1.0, gap=14, marker=True):
    ui = Image.new('RGBA', (640, 360))
    tcol = tuple(int(c * title_alpha) for c in (226, 220, 200))
    big = Image.new('RGBA', (mctw('BACKROOMS', True) + 2, 10)); mctext(big, 0, 0, 'BACKROOMS', tcol, bold=True)
    big = big.resize((big.width * title_scale, big.height * title_scale), Image.NEAREST)
    tx, ty = title_xy
    if center: tx -= big.width // 2
    ui.alpha_composite(big, (tx, ty))
    mx, y = menu_xy
    for k, m in enumerate(MENU):
        hov = k == HOVER
        x = mx - (mctw(m) // 2 if center else 0)
        if hov and marker and not center: mcrect(ui, x, y + 3, x + 4, y + 5, LIT + (255,)); x += 8
        mctext(ui, x, y, m, LIT if hov else GRAY)
        y += gap
    mctext(ui, 8, 350, 'Backrooms 0.1', FOOT)
    s_ = 'Copyright Mojang AB. Do not distribute!'; mctext(ui, 632 - mctw(s_), 350, s_, FOOT)
    return ui.resize((W, H), Image.NEAREST)

# ---- D: Last Light, cleaned ----
def concept_d(frames=48):
    src = Image.open(L0).resize((W, H), Image.LANCZOS)
    sh = 380; shifted = Image.new('RGB', (W, H)); shifted.paste(src, (sh, 0)); s = arr(shifted)
    LX, LY = 1000 + sh, 140
    reveal = radial(LX, LY + 330, 640, 2.6)[..., None]; bloom = radial(LX, LY, 140, 2.2, 1.8, 0.6)[..., None]
    pattern = [1.0] * frames
    for i, v in [(27, 0.1), (28, 0.0), (29, 0.6), (30, 0.05)]: pattern[i] = v
    ui = pixel_ui((40, 120), 3, (40, 168))
    out = []
    for i in range(frames):
        L = pattern[i]
        im = img((s * reveal * 0.9 + np.array([255, 252, 230]) * bloom * 0.6) * L).convert('RGBA')
        im.alpha_composite(ui); out.append(im.convert('RGB'))
    write(out, 'D-last-light')

# ---- E: Hum (nothing but the name, flickering like a tube) ----
def concept_e(frames=48):
    pattern = [1.0] * frames
    for i, v in [(7, 0.55), (8, 1.0), (31, 0.2), (32, 0.0), (33, 0.0), (34, 0.7), (35, 0.15), (36, 1.0)]: pattern[i] = v
    out = []
    for i in range(frames):
        L = pattern[i] * (0.97 + 0.03 * math.sin(i * 1.7))
        im = Image.new('RGBA', (W, H), (4, 4, 5, 255))
        if L > 0.05:
            glow = pixel_ui((320, 138), 4, (320, 200), center=True, title_alpha=1.0)
            a = np.asarray(glow)[..., 3].copy(); a[int(H * 0.5):] = 0
            gm = Image.fromarray(a).filter(ImageFilter.GaussianBlur(26)).point(lambda v: int(v * 0.35 * L))
            g = Image.new('RGBA', (W, H), (255, 246, 210, 255)); g.putalpha(gm); im.alpha_composite(g)
        ui = pixel_ui((320, 138), 4, (320, 200), center=True, title_alpha=max(0.08, L))
        im.alpha_composite(ui); out.append(im.convert('RGB'))
    write(out, 'E-hum')

# ---- F: Doorway (one lit opening far away; something crosses it once) ----
def concept_f(frames=48):
    src = Image.open(BR + '/agent-1/final/level0_wide.png').convert('RGB')
    dw, dh = 84, 150; DX, DY = 1180, 470
    door = src.crop((900, 330, 900 + 260, 330 + 465)).resize((dw, dh), Image.LANCZOS)
    door = Image.eval(door, lambda v: int(v * 0.9))
    out = []
    for i in range(frames):
        im = Image.new('RGBA', (W, H), (3, 3, 4, 255))
        # spill on the floor and a faint halo
        sp = Image.new('RGBA', (W, H)); d = ImageDraw.Draw(sp)
        d.polygon([(DX, DY + dh), (DX + dw, DY + dh), (DX + dw + 170, H), (DX - 170, H)], fill=(200, 170, 90, 34))
        d.rectangle((DX - 10, DY - 10, DX + dw + 10, DY + dh + 4), fill=(220, 190, 110, 40))
        im.alpha_composite(sp.filter(ImageFilter.GaussianBlur(28)))
        dd = door.copy()
        if 30 <= i <= 34:  # a figure crosses the doorway
            fx = int((i - 30) / 4 * (dw + 30)) - 20
            fd = ImageDraw.Draw(dd); fd.rectangle((fx, 34, fx + 18, dh), fill=(6, 5, 4)); fd.rectangle((fx + 3, 20, fx + 15, 34), fill=(6, 5, 4))
        im.paste(dd, (DX, DY))
        im.alpha_composite(pixel_ui((40, 120), 3, (40, 168)))
        out.append(im.convert('RGB'))
    write(out, 'F-doorway')

# ---- G: Peripheral (Level 0 in the dark; a smile shows up once, barely) ----
def concept_g(frames=48):
    src = arr(Image.open(BR + '/agent-1/final/level0_wide.png').resize((W, H), Image.LANCZOS))
    lum = src.mean(axis=2, keepdims=True)
    base = (lum * 0.6 + src * 0.4) * 0.16 * vignette(1.1)[..., None]
    SX, SY, k = 1450, 470, 6
    out = []
    for i in range(frames):
        im = img(base).convert('RGBA')
        a = 0
        if 20 <= i <= 31: a = int(150 * math.sin(math.pi * (i - 20) / 11))
        if a:
            sm = Image.new('RGBA', (16 * k, 10 * k)); d = ImageDraw.Draw(sm); c = (235, 235, 225, a)
            for (x, y) in [(3, 1), (4, 1), (11, 1), (12, 1), (3, 2), (4, 2), (11, 2), (12, 2)]: d.rectangle((x * k, y * k, x * k + k - 1, y * k + k - 1), fill=c)
            for x in range(3, 13): d.rectangle((x * k, 6 * k, x * k + k - 1, 6 * k + k - 1), fill=c)
            for x in (2, 13): d.rectangle((x * k, 5 * k, x * k + k - 1, 5 * k + k - 1), fill=c)
            for x in range(4, 12, 2): d.rectangle((x * k, 7 * k, x * k + k - 1, 7 * k + k - 1), fill=c)
            im.alpha_composite(sm, (SX, SY))
        im.alpha_composite(pixel_ui((40, 248), 3, (40, 290), gap=12))
        out.append(im.convert('RGB'))
    write(out, 'G-peripheral')

if __name__ == '__main__':
    for n in (sys.argv[1:] or ['d', 'e', 'f', 'g']):
        globals()['concept_' + n](); print('ok', n)

