import os
import sys, math, random
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from base import *

def ring(cv, x, y, w, h, col):
    rect(cv, x, y, x + w, y + 1, col); rect(cv, x, y + h - 1, x + w, y + h, col)
    rect(cv, x, y + 1, x + 1, y + h - 1, col); rect(cv, x + w - 1, y + 1, x + w, y + h - 1, col)
def perim(x, y, w, h):
    pts = [(x + i, y) for i in range(w)] + [(x + w - 1, y + i) for i in range(1, h)] + \
          [(x + w - 1 - i, y + h - 1) for i in range(1, w)] + [(x, y + h - 1 - i) for i in range(1, h - 1)]
    return pts

# ===================== A: Loot Tint (Diablo IV / WoW) =====================
class A(Base):
    title = 'A  Loot Tint'; sub = 'slot fills from below, tooltip frame + type line (Diablo IV, WoW)'
    AMAX = [0, 70, 90, 105, 125, 140]
    def col(self, k, t): return RAR[k][1]
    def slot(self, cv, x, y, k, t, seed):
        if k == 0: return
        c = self.col(k, t); a = self.AMAX[k]
        for i in range(16):
            f = (i / 15) ** 1.6
            rect(cv, x, y + i, x + 16, y + i + 1, wa(c, a * f))
        if k >= 3: rect(cv, x, y + 15, x + 16, y + 16, wa(c, 170 + 20 * (k - 3)))
    def lines(self, k, name, lore):
        if k == 0: return [(name, WHITE)] + [(l, GRAY) for l in lore]
        c = RAR[k][1]
        return [(name, c), (RAR[k][0] + ' Item', mul(c, 0.62))] + [(l, GRAY) for l in lore]
    def tooltip(self, cv, x, y, k, name, lore, t):
        L = self.lines(k, name, lore); w = max(tw(s) for s, c in L); h = lines_h(len(L)) + (3 if k else 0)
        if k == 0:
            vanilla_tooltip_box(cv, x, y, w, h)
        else:
            c = RAR[k][1]
            vanilla_tooltip_box(cv, x, y, w, h, bg=(14, 12, 12, 242), top=wa(c, 230), bot=wa(mul(c, 0.35), 230))
            if k >= 4:  # corner studs
                for (cx, cy) in [(x - 3, y - 3), (x + w + 2, y - 3), (x - 3, y + h + 2), (x + w + 2, y + h + 2)]:
                    px(cv, cx, cy, wa(mul(c, 1.25), 255))
        yy = y
        for i, (s, c) in enumerate(L):
            text(cv, x, yy, s, c)
            yy += 12 if i == 0 else 10
            if k and i == 1:
                rect(cv, x, yy + 1, x + w, yy + 2, wa(RAR[k][1], 70)); yy += 3

# ===================== B: Banner (Destiny 2) =====================
class B(Base):
    title = 'B  Banner'; sub = 'colored header bar on the tooltip, thin ring on the slot (Destiny 2)'
    def slot(self, cv, x, y, k, t, seed):
        if k == 0: return
        c = RAR[k][1] if k < 5 else myth_col(t)
        ring(cv, x, y, 16, 16, wa(c, [0, 110, 150, 190, 235, 255][k]))
        if k >= 4:  # bright corner brackets
            cc = wa(mul(c, 1.3), 255)
            for (cx, cy, dx, dy) in [(x, y, 1, 1), (x + 15, y, -1, 1), (x, y + 15, 1, -1), (x + 15, y + 15, -1, -1)]:
                px(cv, cx, cy, cc); px(cv, cx + dx, cy, cc); px(cv, cx, cy + dy, cc)
        if k == 5:  # travelling highlight
            P = perim(x, y, 16, 16); n = len(P); head = int(t * n)
            for j in range(8):
                px(cv, *P[(head - j) % n], wa((255, 230, 240), 255 - j * 30))
                px(cv, *P[(head - j + n // 2) % n], wa((255, 230, 240), 255 - j * 30))
    def label_col(self, k, t): return GRAY if k == 0 else (RAR[k][1] if k < 5 else myth_col(t))
    def measure(self, k, name, lore):
        w = max([tw(name, True) + 10 + tw(RAR[k][0].upper())] + [tw(l) for l in lore])
        return w, 14 + 4 + len(lore) * 10
    def tooltip(self, cv, x, y, k, name, lore, t):
        w, h = self.measure(k, name, lore)
        bx0, by0, bx1, by1 = x - 4, y - 4, x + w + 4, y + h + 2
        rect(cv, bx0, by0, bx1, by1, (18, 18, 20, 238))
        hc = (0x55, 0x55, 0x58) if k == 0 else mul(RAR[k][1] if k < 5 else myth_col(t), 0.78)
        vgrad(cv, bx0, by0, bx1, by0 + 16, mul(hc, 1.12) + (255,), mul(hc, 0.86) + (255,))
        if k >= 4:  # top accent line
            rect(cv, bx0, by0, bx1, by0 + 1, wa(mul(hc, 1.5), 255))
        if k == 5:  # diagonal sheen
            sx = int(lerp(-40, (bx1 - bx0) + 40, (t * 1.6) % 1.0))
            for yy in range(16):
                for d in range(6):
                    xx = bx0 + sx + d - yy // 2
                    if bx0 <= xx < bx1: px(cv, xx, by0 + yy, (255, 255, 255, 70 - d * 10))
        text(cv, x, y + 1, name, WHITE, bold=True, shcol=mul(hc, 0.35) + (255,))
        lab = RAR[k][0].upper()
        text(cv, x + w - tw(lab), y + 1, lab, (255, 255, 255, 170), shadow=False)
        rect(cv, bx0, by0 + 16, bx1, by0 + 17, (0, 0, 0, 120))
        yy = y + 18
        for l in lore:
            text(cv, x, yy, l, (0xC8, 0xC8, 0xC8)); yy += 10

# ===================== C: Gem + Footer (Monster Hunter / Hypixel SkyBlock) =====================
GEMS = {
    1: ["oo",
        "oo"],
    2: [".o.",
        "ooo",
        ".o."],
    3: ["..o..",
        ".ooo.",
        "ooHoo",
        ".ooo.",
        "..o.."],
    4: ["..o..",
        ".oHo.",
        "oHHHo",
        ".oHo.",
        "..o.."],
    5: ["...o...",
        "...o...",
        "..oHo..",
        "ooHHHoo",
        "..oHo..",
        "...o...",
        "...o..."],
}
def draw_gem(cv, x, y, k, c, outline=True):
    g = GEMS[k]
    if outline:
        for j, row in enumerate(g):
            for i, ch in enumerate(row):
                if ch != '.':
                    for dx, dy in [(-1, 0), (1, 0), (0, -1), (0, 1)]:
                        ii, jj = i + dx, j + dy
                        if not (0 <= jj < len(g) and 0 <= ii < len(row)) or g[jj][ii] == '.':
                            px(cv, x + ii, y + jj, (20, 14, 18, 220))
    for j, row in enumerate(g):
        for i, ch in enumerate(row):
            if ch == 'o': px(cv, x + i, y + j, c + (255,))
            elif ch == 'H': px(cv, x + i, y + j, mul(c, 1.0, 255) if False else lerpc(c, (255, 255, 255), 0.55) + (255,))
class C(Base):
    title = 'C  Gem + Footer'; sub = 'tiny corner gem, tier ladder and caps footer (Monster Hunter, SkyBlock)'
    def icon(self, cv, im, x, y, k, t, seed):
        paste(cv, im, x, y)
        if k == 0: return
        c = RAR[k][1]
        draw_gem(cv, x, y, k, c)
        if k == 5:  # sparkle pulse
            a = int(255 * max(0, math.sin(t * 2 * math.pi * 2)))
            if a: px(cv, x + 3, y + 3, (255, 255, 255, a))
    def lines(self, k, name, lore): pass
    def measure(self, k, name, lore):
        foot = RAR[k][0].upper()
        w = max([tw(name), tw(foot, True) + 6 + 6 * 6] + [tw(l) for l in lore])
        return w, lines_h(1 + len(lore) + 1) + 2
    def tooltip(self, cv, x, y, k, name, lore, t):
        w, h = self.measure(k, name, lore)
        vanilla_tooltip_box(cv, x, y, w, h)
        c = RAR[k][1]
        text(cv, x, y, name, WHITE if k == 0 else c)
        yy = y + 12
        for l in lore: text(cv, x, yy, l, GRAY); yy += 10
        yy += 2
        fc = DGRAY if k == 0 else c
        foot = RAR[k][0].upper()
        text(cv, x, yy, foot, fc, bold=True)
        # pip ladder: 6 pips, filled up to tier
        px0 = x + w - 6 * 6 + 1
        for i in range(6):
            cx = px0 + i * 6; cy = yy + 1
            pc = fc if i <= k else (0x3A, 0x30, 0x40)
            for j, row in enumerate(["..o..", ".ooo.", "ooooo", ".ooo.", "..o.."]):
                for ii, ch in enumerate(row):
                    if ch == 'o': px(cv, cx + ii, cy + j + 1, pc + (255,))

# ===================== D: Aura (ARPG loot glow / gacha) =====================
def radial(r, col, amax, size=16):
    im = Image.new('RGBA', (size, size))
    p = im.load()
    for j in range(size):
        for i in range(size):
            d = math.hypot(i - 7.5, j - 7.5) / r
            a = max(0.0, 1 - d) ** 0.9
            cc = lerpc(col[:3], (255, 255, 255), 0.45 * a * a)
            p[i, j] = tuple(cc) + (int(amax * a),)
    return im
class D(Base):
    title = 'D  Aura'; sub = 'item-shaped halo, sparkles and tooltip bloom at the top end (ARPG loot, Hades)'
    AM = [0, 120, 170, 210, 240, 255]
    def col(self, k, t): return RAR[k][1] if k < 5 else myth_col(t)
    def halo(self, im, c, k, pulse):
        a = im.getchannel('A').point(lambda v: 255 if v > 30 else 0)
        big = Image.new('L', (24, 24)); big.paste(a, (4, 4))
        soft = big.filter(ImageFilter.MaxFilter(3 if k < 3 else 5)).filter(ImageFilter.GaussianBlur(1.2 + 0.3 * k))
        g = Image.new('RGBA', (24, 24), tuple(c[:3]) + (0,))
        g.putalpha(soft.point(lambda v: min(255, int(v * 1.6 * self.AM[k] / 255 * pulse))))
        out = g
        if k >= 3:  # crisp 1px outline
            ol = big.filter(ImageFilter.MaxFilter(3))
            ol = ImageChops.subtract(ol, big)
            o = Image.new('RGBA', (24, 24), lerpc(c, (255, 255, 255), 0.3)[:3] + (0,))
            o.putalpha(ol.point(lambda v: int(v * (0.55 + 0.45 * pulse))))
            out = out.copy(); out.alpha_composite(o)
        return out
    def icon(self, cv, im, x, y, k, t, seed):
        if k:
            c = self.col(k, t)
            pulse = 1.0 if k < 3 else 0.7 + 0.3 * math.sin(t * 2 * math.pi + seed)
            h = self.halo(im, c, k, pulse)
            # keep halo inside the slot
            h = h.crop((3, 3, 21, 21)); paste(cv, h.crop((0, 0, 18, 18)), x - 1, y - 1)
            if k == 5:
                ang = t * math.pi
                for r in range(4):
                    a0 = ang + r * math.pi / 2
                    for s in range(5, 9):
                        xx = int(round(7.5 + math.cos(a0) * s)); yy = int(round(7.5 + math.sin(a0) * s))
                        px(cv, x + xx, y + yy, lerpc(c, (255, 255, 255), 0.6)[:3] + (int(255 * (1 - (s - 5) / 4)),))
        paste(cv, im, x, y)
        if k >= 4:
            rnd = random.Random(seed * 7)
            n = 3 if k == 4 else 5
            for s in range(n):
                ph = rnd.random(); sx, sy = rnd.randrange(1, 15), rnd.randrange(1, 15)
                a = max(0, math.sin((t + ph) * 2 * math.pi * 2))
                if a > 0.4:
                    px(cv, x + sx, y + sy, (255, 255, 255, int(255 * a)))
                    if a > 0.85:
                        for dx, dy in [(-1, 0), (1, 0), (0, -1), (0, 1)]:
                            px(cv, x + sx + dx, y + sy + dy, lerpc(self.col(k, t), (255, 255, 255), .4)[:3] + (170,))
    def label_col(self, k, t): return GRAY if k == 0 else self.col(k, t)
    def lines(self, k, name, lore):
        if k == 0: return [(name, WHITE)] + [(l, GRAY) for l in lore]
        return [(name, RAR[k][1]), (RAR[k][0], mul(RAR[k][1], 0.7))] + [(l, GRAY) for l in lore]
    def tooltip(self, cv, x, y, k, name, lore, t):
        L = self.lines(k, name, lore); w = max(tw(s) for s, c in L); h = lines_h(len(L))
        if k == 0:
            vanilla_tooltip_box(cv, x, y, w, h)
        else:
            c = self.col(k, t)
            if k >= 3:  # bloom
                pulse = 0.75 + 0.25 * math.sin(t * 2 * math.pi)
                g = Image.new('RGBA', (w + 30, h + 30))
                rect(g, 10, 10, w + 20, h + 20, wa(c, 255))
                g = g.filter(ImageFilter.GaussianBlur(3 + (k - 3)))
                a = g.getchannel('A').point(lambda v: int(v * [0, 0, 0, .55, .8, 1][k] * pulse))
                g.putalpha(a)
                paste(cv, g, x - 15, y - 15)
            vanilla_tooltip_box(cv, x, y, w, h, bg=(12, 10, 14, 245), top=wa(lerpc(c, (255, 255, 255), .25), 255), bot=wa(mul(c, .6), 255))
            # name glow
            if k >= 2:
                gm = Image.new('RGBA', (tw(name) + 12, 18)); text(gm, 6, 5, name, wa(c, 255), shadow=False)
                gm = gm.filter(ImageFilter.GaussianBlur(1.6))
                gm.putalpha(gm.getchannel('A').point(lambda v: min(255, int(v * (0.6 + 0.25 * (k - 2))))))
                paste(cv, gm, x - 6, y - 5)
        yy = y
        for i, (s, cc) in enumerate(L):
            if i == 0 and k == 5: cc = lerpc(self.col(k, t), (255, 255, 255), 0.15)
            text(cv, x, yy, s, cc); yy += 12 if i == 0 else 10

# ===================== E: Anomaly / Archive (Backrooms-native) =====================
PAPER = (0xE9, 0xE0, 0xC4); INK = (0x2A, 0x24, 0x1E); INK2 = (0x6B, 0x60, 0x50)
GLITCH = '#%&@$?!/\\<>*'
class E(Base):
    title = 'E  Anomaly File'; sub = 'rarity = how wrong the item is; tooltip is an archive file (Backrooms-native)'
    def slot(self, cv, x, y, k, t, seed):
        rnd = random.Random(seed * 1000 + int(t * 24))
        if k == 3:  # fluorescent flicker: slot occasionally lights up pale yellow
            f = int(t * 24)
            if f in (3, 4, 11, 19):
                rect(cv, x, y, x + 16, y + 16, (0xFF, 0xF2, 0xA8, 70 if f != 4 else 40))
        if k >= 2:  # static speckle, denser with tier
            n = [0, 0, 6, 10, 16, 34][k]
            for _ in range(n):
                v = rnd.choice([40, 200, 230])
                px(cv, x + rnd.randrange(16), y + rnd.randrange(16), (v, v, v, 90))
        if k == 4:  # VHS tracking band rolling down
            by = int((t * 2 % 1) * 22) - 3
            for j in range(3):
                if 0 <= by + j < 16: rect(cv, x, y + by + j, x + 16, y + by + j + 1, (255, 255, 255, [40, 70, 40][j]))
        if k == 5:
            rect(cv, x, y, x + 16, y + 16, (60, 0, 10, 60))
    def icon(self, cv, im, x, y, k, t, seed):
        f = int(t * 24)
        if k == 4 and f % 8 in (0, 1):  # momentary chroma split
            split(cv, im, x, y, 1); return
        if k == 5:
            rnd = random.Random(f * 31 + seed)
            jitter = rnd.choice([0, 0, 0, 1, -1])
            split(cv, im, x + jitter, y, 1 + (f % 6 == 0))
            if f % 5 == 0:  # torn slice
                yy = rnd.randrange(2, 13); sl = im.crop((0, yy, 16, yy + 2))
                paste(cv, sl, x + rnd.choice([-2, 2]), y + yy)
            return
        paste(cv, im, x, y)
    def label_col(self, k, t): return GRAY if k == 0 else RAR[k][1]
    def body(self, k, name, lore):
        lines = [('FILE ' + ['#0412', '#1180', '#2207', '#3315', '#4471', '#????'][k], INK2)]
        return lines
    def measure(self, k, name, lore):
        stamp = 'CLASS ' + RAR[k][0].upper()
        w = max([tw(name, True), tw('FILE #0000') + 8 + tw(stamp) + 4] + [tw(l) for l in lore])
        return w, 10 + 12 + len(lore) * 10
    def tooltip(self, cv, x, y, k, name, lore, t):
        w, h = self.measure(k, name, lore)
        f = int(t * 24); rnd = random.Random(f * 13 + k)
        bx0, by0, bx1, by1 = x - 4, y - 4, x + w + 4, y + h + 3
        paper = PAPER
        if k == 5 and f in (6, 7, 17): paper = (0x2A, 0x06, 0x0E)
        rect(cv, bx0 + 2, by0 + 2, bx1 + 2, by1 + 2, (0, 0, 0, 90))  # drop shadow
        rect(cv, bx0, by0, bx1, by1, paper + (255,))
        # paper grain + folded corner
        gr = random.Random(k)
        for _ in range((bx1 - bx0) * (by1 - by0) // 14):
            px(cv, gr.randrange(bx0, bx1), gr.randrange(by0, by1), (0x9A, 0x8C, 0x6A, 40))
        rect(cv, bx1 - 4, by0, bx1, by0 + 1, (0x26, 0x26, 0x2C)); rect(cv, bx1 - 3, by0 + 1, bx1, by0 + 2, (0x26, 0x26, 0x2C))
        rect(cv, bx1 - 2, by0 + 2, bx1, by0 + 3, (0x26, 0x26, 0x2C)); px(cv, bx1 - 1, by0 + 3, (0x26, 0x26, 0x2C))
        ring(cv, bx0, by0, bx1 - bx0, by1 - by0, (0x8A, 0x7E, 0x62, 255))
        # header line: file id + class stamp
        fid = 'FILE ' + ['#0412', '#1180', '#2207', '#3315', '#4471', '#' + ''.join(rnd.choice('0123456789?') for _ in range(4))][k]
        text(cv, x, y, fid, INK2, shadow=False)
        stamp = 'CLASS ' + RAR[k][0].upper(); sw = tw(stamp)
        sx = x + w - sw - 2
        if k == 0:
            text(cv, sx, y, stamp, INK2, shadow=False)
        else:
            sc = RAR[k][1]
            rect(cv, sx - 2, y - 2, sx + sw + 2, y + 9, mul(sc, 0.8) + (255,))
            ring(cv, sx - 2, y - 2, sw + 4, 11, mul(sc, 0.5) + (255,))
            text(cv, sx, y, stamp, (255, 255, 255), shadow=False)
        # name
        nm = name
        if k == 5:
            nm = ''.join(ch if (ch == ' ' or rnd.random() > 0.18) else rnd.choice(GLITCH) for ch in name)
            off = rnd.choice([0, 0, 1])
            text(cv, x - off, y + 11, nm, (0xD0, 0x20, 0x40, 200), shadow=False, bold=True)
            text(cv, x + off, y + 11, nm, (0x10, 0x90, 0xA0, 120), shadow=False, bold=True)
        text(cv, x, y + 11, nm, INK if paper == PAPER else (0xFF, 0x50, 0x70), shadow=False, bold=True)
        yy = y + 22
        for li, l in enumerate(lore):
            text(cv, x, yy, l, INK2 if paper == PAPER else (0xC0, 0x80, 0x88), shadow=False)
            if k == 5 and li == 1:  # redaction bar
                rx = x + tw('have not ')
                rect(cv, rx - 1, yy - 1, rx + tw('found') + 1, yy + 8, INK + (255,))
            yy += 10

def split(cv, im, x, y, d):
    r = im.copy(); c = im.copy()
    R, G, B, A = im.split()
    z = Image.new('L', im.size, 0)
    red = Image.merge('RGBA', (R, z, z, A.point(lambda v: v * 160 // 255)))
    cyan = Image.merge('RGBA', (z, G, B, A.point(lambda v: v * 160 // 255)))
    paste(cv, red, x - d, y); paste(cv, cyan, x + d, y); paste(cv, im, x, y)

if __name__ == '__main__':
    which = sys.argv[1:] or ['A', 'B', 'C', 'D', 'E']
    for n in which:
        d = globals()[n]()
        fr = 1 if n in ('A',) else 24
        names = {'A': 'rarity-A-loot-tint', 'B': 'alternatives/rarity-B-banner', 'C': 'alternatives/rarity-C-gem-footer', 'D': 'alternatives/rarity-D-aura', 'E': 'alternatives/rarity-E-anomaly-file'}
        build_sheet(d, frames=fr, out=names[n])
        print('ok', n)
