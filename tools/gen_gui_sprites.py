"""Generates the mod's own GUI sprites (original pixel art; nothing copied from Minecraft).
python3 tools/gen_gui_sprites.py"""
import math, os
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src/main/resources/assets/backrooms/textures/gui')
SPR = os.path.join(ROOT, 'sprites')

# Empty gear-slot icons, drawn like vanilla's empty armor slots: a 1 px outline in (85, 85, 85).
ICONS = {
 'light': [
  "................",
  ".......##.......",
  "......#..#......",
  "......####......",
  ".....#....#.....",
  "....########....",
  "....#......#....",
  "....#.#..#.#....",
  "....#.#..#.#....",
  "....#.#..#.#....",
  "....#......#....",
  "....########....",
  ".....#....#.....",
  ".....######.....",
  "................",
  "................"],
 'backpack': [
  "................",
  "......####......",
  ".....#....#.....",
  "....########....",
  "...#........#...",
  "...#.######.#...",
  "...#.#....#.#...",
  "...#.######.#...",
  "...#........#...",
  "...#........#...",
  "...#........#...",
  "...#........#...",
  "....########....",
  "................",
  "................",
  "................"],
 'charm': [
  "................",
  "...#........#...",
  "....#......#....",
  ".....#....#.....",
  "......#..#......",
  ".......##.......",
  "......####......",
  ".....#....#.....",
  "....#......#....",
  "....#..##..#....",
  "....#......#....",
  ".....#....#.....",
  "......####......",
  "................",
  "................",
  "................"],
}

def icons():
    d = os.path.join(SPR, 'container/slot'); os.makedirs(d, exist_ok=True)
    for name, rows in ICONS.items():
        im = Image.new('RGBA', (16, 16))
        for y, row in enumerate(rows):
            for x, ch in enumerate(row):
                if ch == '#': im.putpixel((x, y), (85, 85, 85, 255))
        im.save(os.path.join(d, name + '.png'))

def glow():
    """Soft round falloff, stretched and tinted at runtime (doll light, floor shadow)."""
    n = 64; im = Image.new('RGBA', (n, n))
    for y in range(n):
        for x in range(n):
            r = math.hypot((x + 0.5 - n / 2) / (n / 2), (y + 0.5 - n / 2) / (n / 2))
            a = math.exp(-r * r * 3.2) if r < 1 else 0
            a *= max(0.0, min(1.0, (1 - r) * 6))
            im.putpixel((x, y), (255, 255, 255, int(255 * a)))
    im.save(os.path.join(ROOT, 'doll_glow.png'))

def orb():
    """Orb glass for the Health tab, r = 21, centre at (24, 24): gold + black rings, darker rim, highlight.
    The liquid itself is drawn at runtime underneath."""
    r = 21; cx = cy = 24; im = Image.new('RGBA', (48, 48))
    gold_d = (0x4A, 0x40, 0x2C)
    for yy in range(48):
        for xx in range(48):
            d = math.hypot(xx - cx + 0.5, yy - cy + 0.5)
            if d <= r:
                if d > r - 3: im.putpixel((xx, yy), (0, 0, 0, 77))
            elif d <= r + 1.2: im.putpixel((xx, yy), gold_d + (255,))
            elif d <= r + 2.3: im.putpixel((xx, yy), (0, 0, 0, 255))
    for a in range(200, 260, 4):
        ang = math.radians(a)
        im.putpixel((int(cx + math.cos(ang) * (r - 4)), int(cy + math.sin(ang) * (r - 4))), (255, 255, 255, 110))
    im.putpixel((cx - r // 2 + 1, cy - r // 2), (255, 255, 255, 160))
    d = os.path.join(SPR, 'doll'); os.makedirs(d, exist_ok=True)
    im.save(os.path.join(d, 'orb.png'))

def dark():
    """Low-light darkness around the doll (pdoll.py dim_world): the world sits at 0.42 x light, where light is one
    soft overhead source above the head. Covers +-2 radii (90 x 165 GUI px); outside it the alpha is constant."""
    w, h = 64, 128; im = Image.new('RGBA', (w, h))
    for y in range(h):
        for x in range(w):
            u = ((x + 0.5) / w * 2 - 1) * 2; v = ((y + 0.5) / h * 2 - 1) * 2
            light = 0.05 + 0.70 * math.exp(-(u * u + v * v) * 1.7)
            im.putpixel((x, y), (0, 0, 0, round(255 * (1 - 0.42 * light))))
    im.save(os.path.join(ROOT, 'doll_dark.png'))

DROP = ['....#....',
        '...#o#...',
        '...#o#...',
        '..#ooo#..',
        '.#ooooo#.',
        '.#ooooo#.',
        '.#ooooo#.',
        '..#ooo#..',
        '...###...']
def thirst():
    """HUD thirst drops (design/tools/hud.py icon(DROP, WATER)): full, half (left half), empty container."""
    water = (0x3C, 0x8C, 0xE6); empty = (0x26, 0x24, 0x24)
    hi = tuple(int(c + (255 - c) * 0.45) for c in water); lo = tuple(int(c * 0.62) for c in water)
    d = os.path.join(SPR, 'hud'); os.makedirs(d, exist_ok=True)
    for name, part in [('thirst_full', 1.0), ('thirst_half', 0.5), ('thirst_empty', 0.0)]:
        im = Image.new('RGBA', (9, 9))
        for y, r in enumerate(DROP):
            for x, ch in enumerate(r):
                if ch == '#': im.putpixel((x, y), (0, 0, 0, 255))
                elif ch == 'o':
                    on = part >= 1 or (part > 0 and x <= 4)
                    c = (hi if (x, y) in [(3, 4), (3, 5)] else lo if y >= 6 or x >= 6 else water) if on else empty
                    im.putpixel((x, y), c + (255,))
        im.save(os.path.join(d, name + '.png'))

if __name__ == '__main__':
    icons(); glow(); orb(); dark(); thirst(); print('ok')
