"""Pause menu (Esc in game) mockups, in the approved title-screen style: pixel font text list, dash on hover."""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from menus import *
from base import text, tw, WHITE

PAUSE = ['Back to Game', 'Options', 'Open to LAN', None, 'Save and Quit']
GAME = os.path.join(RESEARCH, 'agent-2/final2/') + 'L0_wide.png'
DIR = f'{OUT}/pause'

def frozen():
    """The frame the player paused on (the HUD is hidden while paused)."""
    return arr(Image.open(GAME).convert('RGB').resize((W, H), Image.LANCZOS))
def ui_list(x=40, y=150, hover=0):
    ui = Image.new('RGBA', (640, 360)); col(ui, x, y, PAUSE, hover); return ui
def out(bg, ui, name, title, sub):
    im = img(bg).convert('RGBA'); im.alpha_composite(ui.resize((W, H), Image.NEAREST))
    band = Image.new('RGBA', (640, 16), (0x1A, 0x1A, 0x1E, 255))
    text(band, 6, 4, title, WHITE, bold=True); text(band, 6 + tw(title, True) + 8, 4, sub, (0x9A, 0x9A, 0xA2))
    full = Image.new('RGB', (W, H + 48)); full.paste(band.resize((W, 48), Image.NEAREST), (0, 0)); full.paste(im.convert('RGB'), (0, 48))
    os.makedirs(f'{DIR}/alternatives', exist_ok=True); full.save(f'{DIR}/alternatives/{name}.png')

def p1():
    """Dim: the frozen game stays where it is, pushed down to the title screen's darkness; the list sits where the main menu's does."""
    g = frozen(); grey = g.mean(axis=2, keepdims=True)
    bg = (g * 0.6 + grey * 0.4) * 0.22
    left = np.clip(1 - np.arange(W) / (W * 0.45), 0, 1)[None, :, None]   # extra dark behind the text
    bg = bg * (1 - 0.6 * left)
    out(bg, ui_list(), 'P1-dim', 'Pause P1  Dim', 'frozen game darkened and drained, list where the main menu list is')
def p2():
    """Last light: everything goes black except the pool under the nearest light, like the title screen's room."""
    g = frozen()
    pool = radial(1000, 470, 620, 2.4)[..., None]          # soft pool around the ceiling light / view centre
    bg = g * pool * 0.55
    out(bg, ui_list(), 'P2-last-light', 'Pause P2  Last light',
        'the room you are in becomes the title screen: black except under the nearest light')
def p3():
    """Photograph: no darkening; the frozen view turns grey and grainy like a still, list on a soft black edge."""
    g = frozen(); grey = g.mean(axis=2, keepdims=True).repeat(3, axis=2)
    rng = np.random.default_rng(7)
    grain = rng.normal(0, 7, (H // 3, W // 3, 1)).repeat(3, axis=0).repeat(3, axis=1)
    bg = (grey * 0.62 + grain)
    left = np.clip(1 - np.arange(W) / (W * 0.4), 0, 1)[None, :, None] ** 1.4
    bg = bg * (1 - 0.85 * left)
    out(bg, ui_list(), 'P3-still', 'Pause P3  Still', 'frozen view goes grey and grainy like a photo; list over a black edge on the left')


# ---------- chosen direction: P1 as a vanilla-style overlay on the live game ----------
import hud
def live(i):
    """Live game frame i with the approved HUD (B). The world keeps going under the pause overlay
    (multiplayer, or anything animated): here the ceiling light flickers."""
    g = frozen()
    k = PAT[i % FR]
    light = radial(995, 190, 900, 1.3)[..., None]
    g = g * (1 - (1 - k) * (0.25 + 0.65 * light))
    ui = Image.new('RGBA', (640, 360)); hud.crosshair(ui); hud.hotbar_dark(ui); hud.sanity_bar(ui, 0.62)
    hud.row(ui, hud.HX, 360 - 39, 10, 15, hud.hearts)
    hud.row(ui, hud.HX + 182 - 9, 360 - 39, 10, 12, hud.food, right=True)
    hud.row(ui, hud.HX + 182 - 9, 360 - 49, 10, 9, hud.thirst, right=True)
    im = img(g).convert('RGBA'); im.alpha_composite(ui.resize((W, H), Image.NEAREST))
    return arr(im)
def overlay(a, t=1.0, deep=False):
    """The pause overlay: a screen-space layer over everything already drawn (world + HUD), like vanilla's.
    Drains colour, darkens to the title screen's level, a bit more behind the list. t = fade-in 0..1."""
    grey = a.mean(axis=2, keepdims=True)
    left = np.clip(1 - np.arange(W) / (W * 0.45), 0, 1)[None, :, None]
    o = (a * 0.6 + grey * 0.4) * (0.12 if deep else 0.22) * (1 - 0.6 * left)   # deeper behind Options, like the title screen
    return a * (1 - t) + o * t
def frame(i, build=None, t=1.0, deep=False):
    a = live(i)
    if build is None: return img(a)
    a = overlay(a, t, deep)
    ui = Image.new('RGBA', (640, 360)); build(ui)
    im = img(a).convert('RGBA'); im.alpha_composite(ui.resize((W, H), Image.NEAREST)); return im.convert('RGB')
def b_pause(hover):
    return lambda ui: col(ui, 40, 150, PAUSE, hover)
def b_pause_options(ui):
    col(ui, 40, 150, PAUSE, 1, active=False); options_cols(ui)
def p1_final():
    d = f'{OUT}/pause'
    frame(3, b_pause(0)).save(f'{d}/1-pause.png')
    frame(3, b_pause_options, deep=True).save(f'{d}/2-options.png')
    seq = [frame(i) for i in range(0, 8)]                                   # playing
    seq += [frame(8 + j, b_pause(0), t=(j + 1) / 3) for j in range(3)]      # Esc: overlay fades in fast
    seq += [frame(i, b_pause(0)) for i in range(11, 36)]                    # world keeps going underneath (flicker)
    seq += [frame(i, b_pause(1)) for i in range(36, 42)]                    # hover Options
    seq += [frame(i % FR, b_pause_options, deep=True) for i in range(42, 62)]          # Options opens to the right
    with tempfile.TemporaryDirectory() as td:
        for i, f in enumerate(seq): f.save(f'{td}/f{i:03d}.png')
        subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-framerate', '8', '-i', f'{td}/f%03d.png', '-c:v', 'libx264',
                        '-pix_fmt', 'yuv420p', '-crf', '20', f'{d}/pause.mp4'], check=True)

if __name__ == '__main__':
    if 'alts' in sys.argv: p1(); p2(); p3()
    p1_final(); print('ok')
