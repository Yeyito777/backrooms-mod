import os
import sys, math, random
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from base import *
from designs import A as RarA
from assets import RESEARCH
import player
from PIL import ImageDraw

S = 3; GW, GH = 640, 360
RA = RarA()
BGSRC = os.path.join(RESEARCH, 'agent-2/final2/') + 'L0_wide.png'
def world(blur=2.2, dark=0.5):
    im = Image.open(BGSRC).convert('RGB').resize((GW * S, GH * S), Image.LANCZOS)
    if blur: im = im.filter(ImageFilter.GaussianBlur(blur * S))
    im = Image.eval(im, lambda v: int(v * dark))
    return im.convert('RGBA')

G = G54
def panel(cv, x, y, w, h):
    c = (0xC6, 0xC6, 0xC6, 255)
    src = G.crop((0, 0, 176, 222))
    rect(cv, x + 4, y + 4, x + w - 4, y + h - 4, c)
    paste(cv, src.crop((0, 0, 4, 4)), x, y); paste(cv, src.crop((172, 0, 176, 4)), x + w - 4, y)
    paste(cv, src.crop((0, 218, 4, 222)), x, y + h - 4); paste(cv, src.crop((172, 218, 176, 222)), x + w - 4, y + h - 4)
    paste(cv, src.crop((4, 0, 5, 4)).resize((w - 8, 4)), x + 4, y)
    paste(cv, src.crop((4, 218, 5, 222)).resize((w - 8, 4)), x + 4, y + h - 4)
    paste(cv, src.crop((0, 4, 4, 5)).resize((4, h - 8)), x, y + 4)
    paste(cv, src.crop((172, 4, 176, 5)).resize((4, h - 8)), x + w - 4, y + 4)
def inset(cv, x0, y0, x1, y1, fill=(0, 0, 0, 255)):
    rect(cv, x0, y0, x1, y1, fill)
    rect(cv, x0 - 1, y0 - 1, x1, y0, (0x37, 0x37, 0x37)); rect(cv, x0 - 1, y0, x0, y1, (0x37, 0x37, 0x37))
    rect(cv, x0, y1, x1 + 1, y1 + 1, WHITE); rect(cv, x1, y0, x1 + 1, y1, WHITE)
def dark_panel(cv, x, y, w, h, a=215):
    rect(cv, x + 1, y, x + w - 1, y + h, (14, 13, 16, a)); rect(cv, x, y + 1, x + w, y + h - 1, (14, 13, 16, a))
    ring(cv, x + 1, y + 1, w - 2, h - 2, (255, 255, 255, 22))
def ring(cv, x, y, w, h, col):
    rect(cv, x, y, x + w, y + 1, col); rect(cv, x, y + h - 1, x + w, y + h, col)
    rect(cv, x, y + 1, x + 1, y + h - 1, col); rect(cv, x + w - 1, y + 1, x + w, y + h - 1, col)
def dashed(cv, x0, y0, x1, y1, col=(255, 255, 255, 70), on=2, off=2):
    for x in range(x0, x1):
        if (x - x0) % (on + off) < on: px(cv, x, y0, col); px(cv, x, y1 - 1, col)
    for y in range(y0, y1):
        if (y - y0) % (on + off) < on: px(cv, x0, y, col); px(cv, x1 - 1, y, col)

def ghost(tex):
    im = item(tex) if not tex.startswith('slot/') else load('gui/sprites/container/' + tex + '.png')
    if not tex.startswith('slot/'):
        g = im.convert('LA').convert('RGBA'); g.putalpha(im.getchannel('A').point(lambda v: v * 70 // 255)); return g
    return im
def vslot(cv, x, y): paste(cv, SLOT, x - 1, y - 1)
def dslot(cv, x, y, style='dark'):
    rect(cv, x - 1, y - 1, x + 17, y + 17, (0, 0, 0, 110)); ring(cv, x - 1, y - 1, 18, 18, (255, 255, 255, 30))
INV2 = dict(INV); INV2.update({4: ('iron_ingot', 7, -1), 13: ('glass_bottle', 2, -1), 22: ('leather', 1, -1), 24: ('map', 1, -1), 33: ('brush', 1, -1)})
def grid(cv, x, y, slotfn=vslot, hover=None, gap=4):
    pos = {}
    for i in range(36):
        if i < 27: sx, sy = x + (i % 9) * 18, y + (i // 9) * 18
        else: sx, sy = x + (i - 27) * 18, y + 54 + gap
        slotfn(cv, sx, sy); pos[i] = (sx, sy)
        if i in INV2:
            tex, n, tr = INV2[i]; k = inv_tier(tr)
            RA.slot(cv, sx, sy, k, 0, i)
            if i == hover: paste(cv, HL_BACK, sx - 4, sy - 4)
            paste(cv, item(tex), sx, sy); count(cv, sx, sy, n)
            if i == hover: paste(cv, HL_FRONT, sx - 4, sy - 4)
    return pos
ARMOR = ['slot/helmet', 'slot/chestplate', 'slot/leggings', 'slot/boots']
def gear(cv, x, y, tex, slotfn=vslot, worn=None):
    slotfn(cv, x, y)
    if worn: RA.slot(cv, x, y, worn[1], 0, 0); paste(cv, item(worn[0]), x, y)
    else: paste(cv, ghost(tex), x, y)

class Screen:
    def __init__(self, blur=2.2, dark=0.5):
        self.bg = world(blur, dark); self.fg = Image.new('RGBA', (GW, GH)); self.models = []; self.post = []; self.top = Image.new('RGBA', (GW, GH)); self.holes = []
    def model(self, cx, feet, h, yaw=-0.42, pitch=0.12, clip=None, shadow=False):
        self.models.append((cx, feet, h, yaw, pitch, clip, shadow, None))
    def compose(self, title, sub, out):
        img = self.bg.copy()
        for f in self.post: f(img, 'pre')
        for (cx, feet, h, yaw, pitch, clip, shadow, tints) in self.models:
            m = player.render(h * S, yaw=yaw, pitch=pitch, tints=tints)
            X = int(cx * S - m.width / 2); Y = int(feet * S - m.height * 0.97)
            if shadow:
                sh = Image.new('RGBA', (int(h * S * 0.55), int(h * S * 0.09)))
                ImageDraw.Draw(sh).ellipse((0, 0, sh.width - 1, sh.height - 1), fill=(0, 0, 0, 150))
                sh = sh.filter(ImageFilter.GaussianBlur(h * S * 0.02))
                img.alpha_composite(sh, (int(cx * S - sh.width / 2), int(feet * S - sh.height / 2)))
            if clip:
                layer = Image.new('RGBA', img.size); paste(layer, m, X, Y)
                mask = Image.new('L', img.size, 0); ImageDraw.Draw(mask).rectangle([c * S for c in clip], fill=255)
                layer.putalpha(ImageChops.multiply(layer.getchannel('A'), mask)); img.alpha_composite(layer)
            else:
                paste(img, m, X, Y)
        for f in self.post: f(img, 'mid')
        fgu = self.fg.resize((GW * S, GH * S), Image.NEAREST)
        for (a, b, c, d) in self.holes:
            fgu.paste((0, 0, 0, 0), (a * S, b * S, c * S, d * S))
        img.alpha_composite(fgu)
        img.alpha_composite(self.top.resize((GW * S, GH * S), Image.NEAREST))
        band = Image.new('RGBA', (GW, 16), (0x1A, 0x1A, 0x1E, 255))
        text(band, 6, 4, title, WHITE, bold=True); text(band, 6 + tw(title, True) + 8, 4, sub, (0x9A, 0x9A, 0xA2))
        full = Image.new('RGB', (GW * S, (GH + 16) * S))
        full.paste(band.resize((GW * S, 16 * S), Image.NEAREST), (0, 0)); full.paste(img.convert('RGB'), (0, 16 * S))
        full.save(f'{OUT}/inventory/inv-{out}.png'); return full

def tooltip_at(cv, x, y, k):
    tex, name, lore = LADDER[k]; RA.tooltip(cv, x, y, k, name, lore, 0)
