"""Entering a new level: the noclip moment, loading, arriving. Same language as the approved screens:
pixel font, mostly black, one idea per screen. Each option: MP4 (Discord) + key-frame sheet."""
import os, sys, math
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from death import *
import death as deathmod
import hud

DIR_L = f'{OUT}/level-entry'
L0P = os.path.join(RESEARCH, 'agent-2/final2/') + 'L0_wide.png'
L2P = os.path.join(RESEARCH, 'agent-2/final2/') + 'L2_wide_b.png'
NUM, NAME = 'Level 2', 'Pipe Dreams'

def shot(p): return arr(Image.open(p).convert('RGB').resize((W, H), Image.LANCZOS))
def with_hud(a):
    ui = Image.new('RGBA', (640, 360)); hud.crosshair(ui); hud.hotbar_dark(ui); hud.sanity_bar(ui, 0.55)
    hud.row(ui, hud.HX, 360 - 39, 10, 15, hud.hearts)
    hud.row(ui, hud.HX + 182 - 9, 360 - 39, 10, 12, hud.food, right=True)
    hud.row(ui, hud.HX + 182 - 9, 360 - 49, 10, 9, hud.thirst, right=True)
    im = img(a).convert('RGBA'); im.alpha_composite(ui.resize((W, H), Image.NEAREST)); return arr(im)
def over(a, draw, alpha=1.0):
    ui = Image.new('RGBA', (640, 360)); draw(ui)
    if alpha < 1: ui.putalpha(ui.getchannel('A').point(lambda v: int(v * alpha)))
    im = img(a).convert('RGBA'); im.alpha_composite(ui.resize((W, H), Image.NEAREST)); return im.convert('RGB')
def big_text(ui, x, y, s, col_, k=2, center=False):
    t = Image.new('RGBA', (mctw(s) + 2, 10)); mctext(t, 0, 0, s, col_)
    t = t.resize((t.width * k, t.height * k), Image.NEAREST)
    ui.alpha_composite(t, (x - t.width // 2 if center else x, y))
def ease(t): return t * t * (3 - 2 * t)

L0 = None; L2 = None
def noclip_in():
    """Shared opening: walking in Level 0, then you slip through: the view smears downward for two frames, cut."""
    global L0, L2
    L0 = with_hud(shot(L0P)); L2 = with_hud(shot(L2P))
    f = [img(L0)] * 6
    for k in (1, 2):                                       # one stretch toward the floor, then gone
        im = img(L0).resize((W, int(H * (1 + 0.35 * k))), Image.BILINEAR).crop((0, int(H * 0.30 * k), W, int(H * 0.30 * k) + H))
        f.append(Image.eval(im, lambda v, k=k: int(v * (1 - 0.35 * k))))
    return f
def loading(n=14, bar=True):
    """Black. Optionally the calibration screen's notched blocks, filling as the level loads."""
    f = []
    for i in range(n):
        if bar: f.append(over(BLACK, lambda ui, i=i: notched(ui, 320, 176, min(13, i))))
        else: f.append(img(BLACK))
    return f
def arrive(n=8):
    return [img(L2 * ease((i + 1) / n)) for i in range(n)]

def l1():
    """Corner line: you arrive, and a small line sits at the bottom left for a few seconds, then goes."""
    f = noclip_in() + loading() + arrive()
    def line(ui):
        mctext(ui, 40, 300, NUM, GRAY); mctext(ui, 40 + mctw(NUM) + 8, 300, NAME, LIT)
    for a in [0.3, 0.6, 1] + [1] * 18 + [0.7, 0.4, 0.15]: f.append(over(L2, line, a))
    f += [img(L2)] * 4
    save_l(f, 'L1-corner-line', 'Level entry L1  Corner line',
           'small line at the bottom left for a few seconds',
           keys=(7, 14, 26, 32, -1), still_keys=None)
def l2():
    """Name card: after the fade-in the level's name, large and centred, then the number under it; both fade out."""
    f = noclip_in() + loading() + arrive()
    def card(ui, num_a=1.0):
        big_text(ui, 320, 128, NAME, LIT, k=2, center=True)
        c = tuple(int(v * num_a) for v in GRAY)
        if num_a > 0: mctext(ui, 320 - mctw(NUM) // 2, 154, NUM, c)
    for a in [0.3, 0.6, 1, 1, 1]: f.append(over(L2, lambda ui: card(ui, 0), a))
    for na in [0.4, 0.8] + [1] * 16: f.append(over(L2, lambda ui, na=na: card(ui, na)))
    for a in [0.7, 0.4, 0.15]: f.append(over(L2, card, a))
    f += [img(L2)] * 4
    save_l(f, 'L2-name-card', 'Level entry L2  Name card',
           'name large and centred, number under it, then gone',
           keys=(7, 14, 26, 36, -1))
def l3():
    """Waking: no words. Black without a bar, then your eyes open on the new level (lids part, blur clears).
    The name only lives in the Level tab."""
    f = noclip_in() + loading(16, bar=False)
    src = img(L2)
    ys = np.abs(np.arange(H) - H / 2)[:, None, None] / (H / 2)
    for i, (o, b) in enumerate([(0.05, 14), (0.12, 12), (0.08, 12), (0.25, 9), (0.4, 7), (0.33, 7), (0.6, 4), (0.8, 2.5), (1.0, 1), (1.2, 0)]):
        a = arr(src.filter(ImageFilter.GaussianBlur(b))) if b else L2.copy()
        lid = np.clip((o - ys) / 0.25, 0, 1)                  # soft lids, opening from the middle
        a = a * lid * min(1.0, 0.45 + 0.6 * o)
        f.append(img(a))
    f += [img(L2)] * 20
    save_l(f, 'L3-waking', 'Level entry L3  Waking',
           'no words: plain black, then your eyes open',
           keys=(7, 20, 28, 30, -1))

def save_l(frames, name, title, sub, keys, fps=10, still_keys=None):
    deathmod.DIR = DIR_L
    save(frames, name, title, sub, fps=fps, keys=keys)

if __name__ == '__main__':
    l1(); l2(); l3(); print('ok')
