"""Death screen mockups. Same language as the approved title/pause screens: pixel font, left text list with a dash on
hover, mostly black. The cause of death replaces vanilla's "You Died!"."""
import os, sys, math
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from pause import *
import hud

DIR = f'{OUT}/death'
ALT = f'{OUT}/death/alternatives'
CAUSE = 'You bled out.'
FALL = False
LIST = ['Spectate', 'Title Screen']   # no respawning in this mod

def fall(t):
    """No camera move (owner Dec 7: the drop/roll needed a zoom that looked goofy). Kept for the rejected alternatives."""
    if not FALL: return 0.0, 0.0
    e = 1 - (1 - t) ** 2
    return e * -16.0, e * 0.08            # roll degrees, how far the eye sinks (fraction of height)
def world_at(t, light=1.0, ambient=0.02):
    g = frozen()
    if light != 1.0:                       # the ceiling light's share of the frame dims, the rest goes with it
        L = radial(995, 190, 900, 1.3)[..., None]
        g = g * (light * (0.35 + 0.65 * L)) + g * (1 - light) * ambient
    roll, sink = fall(t)
    im = img(g)
    if roll or sink:
        r = math.radians(abs(roll))                            # zoom so the rotated frame still covers the screen
        z = (math.cos(r) + math.sin(r) * W / H) * (1 + 2 * sink) * 1.01
        im = im.resize((int(W * z), int(H * z)), Image.LANCZOS).rotate(roll, Image.BICUBIC)
        cx, cy = im.width // 2, im.height // 2 - int(H * sink)
        im = im.crop((cx - W // 2, cy - H // 2, cx + W // 2, cy + H // 2))
    return arr(im)
def hud_dead(a):
    """HUD stays, as in vanilla: hearts empty, the rest as it was."""
    ui = Image.new('RGBA', (640, 360)); hud.hotbar_dark(ui); hud.sanity_bar(ui, 0.62)
    hud.row(ui, hud.HX, 360 - 39, 10, 0, hud.hearts)
    hud.row(ui, hud.HX + 182 - 9, 360 - 39, 10, 12, hud.food, right=True)
    hud.row(ui, hud.HX + 182 - 9, 360 - 49, 10, 9, hud.thirst, right=True)
    im = img(a).convert('RGBA'); im.alpha_composite(ui.resize((W, H), Image.NEAREST)); return arr(im)
def words(a, hover=0, alpha=1.0, list_alpha=None):
    ui = Image.new('RGBA', (640, 360))
    big = Image.new('RGBA', (mctw(CAUSE) + 2, 10)); mctext(big, 0, 0, CAUSE, LIT)
    big = big.resize((big.width * 2, big.height * 2), Image.NEAREST); ui.alpha_composite(big, (40, 112))
    la = alpha if list_alpha is None else list_alpha
    if la > 0:
        l = Image.new('RGBA', (640, 360)); col(l, 40, 150, LIST, hover)
        l.putalpha(l.getchannel('A').point(lambda v: int(v * la))); ui.alpha_composite(l)
    ui.putalpha(ui.getchannel('A').point(lambda v: int(v * alpha)) if alpha < 1 else ui.getchannel('A'))
    im = img(a).convert('RGBA'); im.alpha_composite(ui.resize((W, H), Image.NEAREST)); return im.convert('RGB')
def save(frames, name, title, sub, fps=8, keys=(2, 5, 9, 14, -1)):
    """MP4 of the sequence + a PNG strip of key frames (two rows) so the stills differ where the endings match."""
    os.makedirs(DIR, exist_ok=True)
    tw_, th = W // 2, H // 2
    sheet = Image.new('RGB', (W, 48 + th * 3), (12, 12, 13))
    band = Image.new('RGBA', (640, 16), (0x1A, 0x1A, 0x1E, 255))
    text(band, 6, 4, title, WHITE, bold=True); text(band, 6 + tw(title, True) + 8, 4, sub, (0x9A, 0x9A, 0xA2))
    sheet.paste(band.resize((W, 48), Image.NEAREST), (0, 0))
    for j, k in enumerate(keys[:4]):
        sheet.paste(frames[k].resize((tw_, th), Image.LANCZOS), ((j % 2) * tw_, 48 + (j // 2) * th))
    last = frames[keys[-1]].resize((tw_, th), Image.LANCZOS); sheet.paste(last, (tw_ // 2, 48 + 2 * th))
    sheet.save(f'{DIR}/{name}.png')
    with tempfile.TemporaryDirectory() as td:
        for i, f in enumerate(frames): f.save(f'{td}/f{i:03d}.png')
        subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-framerate', str(fps), '-i', f'{td}/f%03d.png', '-c:v', 'libx264',
                        '-pix_fmt', 'yuv420p', '-crf', '20', f'{DIR}/{name}.mp4'], check=True)

BLACK = np.zeros((H, W, 3), np.float32)
def d1():
    """Cut: you go down, and the game cuts to black. Only the cause and the list, on nothing."""
    f = [img(hud_dead(world_at(i / 5))) for i in range(6)]
    f += [img(BLACK)] * 6
    f += [words(BLACK, alpha=a, list_alpha=0) for a in (0.35, 0.7, 1, 1, 1, 1)]
    f += [words(BLACK)] * 14
    save(f, 'D1-cut', 'Death D1  Cut', 'you fall, the game cuts to black; the cause, then Respawn / Title Screen')
def d2():
    """Overlay: vanilla's red overlay on the live world (the view lies where you fell), made dark and drained."""
    def ov(a, t):
        grey = a.mean(axis=2, keepdims=True)
        ys = np.linspace(0, 1, H)[:, None, None]
        tint = np.array([0.55, 0.08, 0.07])[None, None, :]
        o = (grey * 0.8 + a * 0.2) * tint * (0.42 - 0.22 * ys)
        left = np.clip(1 - np.arange(W) / (W * 0.45), 0, 1)[None, :, None]
        o = o * (1 - 0.5 * left)
        return a * (1 - t) + o * t
    base = [hud_dead(world_at(i / 5)) for i in range(6)]
    f = [img(b) for b in base]
    end = base[-1]
    f += [img(ov(end, t)) for t in (0.3, 0.6, 0.85)]
    f += [words(ov(end, 1), alpha=a, list_alpha=0) for a in (0.35, 0.7, 1, 1)]
    f += [words(ov(end, 1))] * 14
    save(f, 'D2-overlay', 'Death D2  Overlay', "vanilla's red overlay over where you fell, darkened and drained; HUD stays under it")
def d3():
    """Last light: you go down and the light above you dies (it stutters and goes out), then the words."""
    f = [img(hud_dead(world_at(i / 5))) for i in range(6)]
    for L in [1, 0.2, 1, 1, 0.05, 0.7, 0.3, 0.0, 0.4, 0.0, 0.0, 0.08, 0.0]:
        f.append(img(hud_dead(world_at(1, light=max(L, 0.0001)))))
    dark = hud_dead(world_at(1, light=0.0001)) * 0.0 + BLACK
    f += [words(dark, alpha=a, list_alpha=0) for a in (0.35, 0.7, 1, 1)]
    f += [words(dark)] * 14
    save(f, 'D3-last-light', 'Death D3  Last light', 'you fall and the light above you stutters and dies, then the cause and the list')

def death():
    """Chosen brief (owner): you go down, the view dims while the light flickers, into full black;
    then the cause of death, then Spectate / Title Screen."""
    f = [img(hud_dead(world_at(i / 5))) for i in range(6)]
    # (overall level, ceiling light) per frame: the room dims as the light stutters, until nothing is left
    steps = [(0.9, 1.0), (0.8, 0.15), (0.75, 1.0), (0.62, 0.9), (0.55, 0.05), (0.5, 0.7), (0.38, 0.0),
             (0.33, 0.5), (0.22, 0.0), (0.18, 0.25), (0.1, 0.0), (0.06, 0.08), (0.02, 0.0)]
    for lvl, L in steps:
        f.append(img(hud_dead(world_at(1, light=max(L, 0.0001), ambient=0.18)) * lvl))
    f += [img(BLACK)] * 5
    f += [words(BLACK, alpha=a, list_alpha=0) for a in (0.3, 0.65, 1, 1, 1, 1)]
    f += [words(BLACK, list_alpha=a) for a in (0.35, 0.7)]
    f += [words(BLACK)] * 16
    save(f, 'death', 'Death screen', 'dim and flicker into full black, the cause, then Spectate / Title Screen (no respawning)',
         keys=(5, 9, 10, 13, -1))

if __name__ == '__main__':
    if 'alts' in sys.argv:
        DIR = ALT; FALL = True; d1(); d2(); d3(); DIR = f'{OUT}/death'; FALL = False
    death(); print('ok')
