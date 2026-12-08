#!/usr/bin/env python3
"""Workbench and toolbox: textures, models, blockstates, items. Regenerate: python3 tools/workshop/paint.py

Models are drawn facing north (front at z 0) and turned by the blockstate. Faces leave out uv, so the game maps each
face 1:1 onto its 16x16 texture (16 px per block everywhere)."""
import json, os, random
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../src/main/resources/assets/backrooms")
TEX = os.path.join(ROOT, "textures/block")
H = lambda s: tuple(int(s[i:i + 2], 16) for i in (1, 3, 5)) + (255,)

def save(name, px):
    img = Image.new("RGBA", (16, 16))
    img.putdata([px[y][x] for y in range(16) for x in range(16)])
    img.save(os.path.join(TEX, name + ".png"))

def grid(c):
    return [[c for _ in range(16)] for _ in range(16)]

# ---- workbench top: two thick boards running along x, scuffed, an oil stain and saw nicks ----
WOOD = [H("#5e4429"), H("#6f5232"), H("#7e5f39"), H("#8a6a40"), H("#967548"), H("#a3814f")]
def top():
    r = random.Random(3)
    px = grid(WOOD[3])
    for y in range(16):
        board = y // 8
        for x in range(16):
            v = 3 if board == 0 else 2
            if r.random() < 0.06: v += r.choice((-1, 1))
            px[y][x] = WOOD[max(0, min(5, v))]
        # grain: short darker streaks along the board
    for _ in range(14):
        y = r.randrange(16); x0 = r.randrange(14); n = r.randint(3, 7)
        for x in range(x0, min(16, x0 + n)): px[y][x] = WOOD[1 if y // 8 else 2]
    for x in range(16):
        px[7][x] = WOOD[0]   # the seam between boards
        px[0][x] = WOOD[4] if x % 5 else WOOD[3]
    # oil / coffee stain
    for (x, y) in [(4, 10), (5, 10), (4, 11), (5, 11), (6, 11), (3, 11), (4, 12), (5, 12)]:
        px[y][x] = WOOD[1]
    px[11][4] = WOOD[0]
    # saw nicks along the front edge, a gouge
    for (x, y) in [(9, 14), (10, 15), (13, 15), (2, 3), (3, 3), (11, 4), (12, 4), (13, 5)]:
        px[y][x] = WOOD[0]
    for (x, y) in [(2, 2), (11, 3), (12, 3)]:
        px[y][x] = WOOD[5]
    save("workbench_top", px)

def edge():
    # the top's sides: end grain of the boards in rows 0-2 (y 13-16 maps to v 0-3), the rest unused
    px = grid(WOOD[2])
    r = random.Random(5)
    for y in range(16):
        for x in range(16):
            v = 2 if y % 3 else 1
            if r.random() < 0.15: v += 1
            px[y][x] = WOOD[v]
    for x in range(16):
        px[0][x] = WOOD[4]
        px[2][x] = WOOD[1]
    for x in (7, 8):
        for y in range(3): px[y][x] = WOOD[0]
    save("workbench_edge", px)

# ---- angle-iron legs and rails: green-grey enamel, chipped, rust at the feet ----
STEEL = [H("#33372f"), H("#3e433a"), H("#4a5045"), H("#555c50"), H("#646b5e")]
RUST = [H("#5c3b25"), H("#77492b"), H("#8e5a33")]
def steel():
    r = random.Random(7)
    px = grid(STEEL[2])
    for y in range(16):
        for x in range(16):
            v = 2 + (1 if x % 2 == 0 else 0)
            if r.random() < 0.12: v = 1
            px[y][x] = STEEL[v]
    for y in range(13, 16):
        for x in range(16):
            if r.random() < 0.2 + (y - 13) * 0.25: px[y][x] = RUST[r.randrange(3)]
    for (x, y) in [(3, 4), (4, 4), (9, 8), (12, 2), (1, 10), (14, 6)]:
        px[y][x] = STEEL[4]
        px[y + 1][x] = RUST[1]
    save("workbench_steel", px)

# ---- shelf: lighter plywood, a few rings ----
PLY = [H("#7d6440"), H("#8c714a"), H("#9b7f54"), H("#a98c5e")]
def shelf():
    r = random.Random(11)
    px = grid(PLY[2])
    for y in range(16):
        for x in range(16):
            v = 2
            if (x + y * 3) % 11 == 0: v = 1
            if r.random() < 0.12: v = r.choice((1, 3))
            px[y][x] = PLY[v]
    for x in range(16):
        px[15][x] = PLY[0]
    save("workbench_shelf", px)

# ---- vise: cast iron painted dark blue, steel jaws and screw ----
IRON = [H("#252c33"), H("#323b44"), H("#3f4a55"), H("#4c5966"), H("#5c6a78")]
JAW = [H("#6d6d6a"), H("#8a8a86"), H("#a5a5a0"), H("#c2c2bc")]
def vise():
    r = random.Random(13)
    px = grid(IRON[2])
    for y in range(16):
        for x in range(16):
            v = 2
            if y % 4 == 0: v = 3
            if r.random() < 0.12: v = r.choice((1, 3))
            px[y][x] = IRON[v]
    for (x, y) in [(2, 5), (9, 2), (12, 9), (5, 12)]:
        px[y][x] = JAW[1]   # paint chips showing bare iron
    save("workbench_vise", px)
    px = grid(JAW[1])
    for y in range(16):
        for x in range(16):
            px[y][x] = JAW[2] if (x + y) % 2 else JAW[1]   # knurled jaw face
            if y % 4 == 0: px[y][x] = JAW[0]
    for x in range(16): px[1][x] = JAW[3]
    save("workbench_jaw", px)

# ---- toolbox: red enamel, dented, black latch, steel handle ----
RED = [H("#5a1714"), H("#78211b"), H("#922b22"), H("#a8382b"), H("#bb4a37")]
def toolbox():
    r = random.Random(17)
    side = grid(RED[2])
    for y in range(16):
        for x in range(16):
            v = 2
            if r.random() < 0.1: v = r.choice((1, 3))
            side[y][x] = RED[v]
    # lid seam two rows under the top (the box is y 0-6: v 10-16 on a side), latch, dents
    for x in range(16):
        side[11][x] = RED[0]
        side[10][x] = RED[4]
    for (x, y) in [(7, 11), (8, 11), (7, 12), (8, 12)]:
        side[y][x] = H("#24201e")
    side[12][8] = H("#6d6d6a")
    for (x, y) in [(4, 13), (5, 14), (11, 14), (12, 13)]:
        side[y][x] = RED[1]
    for (x, y) in [(5, 13), (12, 14)]:
        side[y][x] = H("#8a8a86")   # chipped to the steel
    save("toolbox_side", side)
    topp = grid(RED[3])
    for y in range(16):
        for x in range(16):
            topp[y][x] = RED[3] if r.random() > 0.1 else RED[2]
    for (x, y) in [(4, 6), (11, 9), (6, 9)]:
        topp[y][x] = RED[1]
    save("toolbox_top", topp)
    h = grid(JAW[1])
    for y in range(16):
        for x in range(16):
            h[y][x] = JAW[2] if y % 2 else JAW[1]
    save("toolbox_handle", h)

def el(fr, to, tex, faces=("north", "south", "east", "west", "up", "down"), per=None):
    per = per or {}
    return {"from": fr, "to": to, "faces": {f: {"texture": "#" + per.get(f, tex)} for f in faces}}

def write(path, obj):
    full = os.path.join(ROOT, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")

def models():
    S = ("north", "south", "east", "west")
    bench = [
        el([0, 13, 0], [16, 16, 16], "edge", per={"up": "top", "down": "shelf"}),
        el([1, 0, 1], [3, 13, 3], "steel", S + ("down",)),
        el([13, 0, 1], [15, 13, 3], "steel", S + ("down",)),
        el([1, 0, 13], [3, 13, 15], "steel", S + ("down",)),
        el([13, 0, 13], [15, 13, 15], "steel", S + ("down",)),
        el([1, 3, 1], [15, 4, 15], "shelf"),
        el([3, 10, 14], [13, 11, 15], "steel", ("north", "south", "up", "down")),   # back rail
        el([1, 10, 3], [2, 11, 13], "steel", ("east", "west", "up", "down")),       # side rails
        el([14, 10, 3], [15, 11, 13], "steel", ("east", "west", "up", "down")),
        # the vise on the front right corner, jaws to the front
        el([11, 16, 3], [15, 20, 7], "vise", per={"north": "jaw"}),
        el([11, 16, 0], [15, 20, 1], "vise", per={"south": "jaw"}),
        el([12, 17, 1], [14, 18, 3], "jaw", ("east", "west", "up", "down")),
        el([12, 18, -2], [13, 19, 0], "jaw", ("east", "west", "up", "down", "north")),
        el([10, 18, -2], [16, 19, -1], "jaw"),
    ]
    write("models/block/workbench.json", {"parent": "minecraft:block/block", "textures": {
        "particle": "backrooms:block/workbench_top", "top": "backrooms:block/workbench_top", "edge": "backrooms:block/workbench_edge",
        "steel": "backrooms:block/workbench_steel", "shelf": "backrooms:block/workbench_shelf", "vise": "backrooms:block/workbench_vise",
        "jaw": "backrooms:block/workbench_jaw"}, "elements": bench})
    box = [
        el([1, 0, 5], [10, 6, 11], "side", per={"up": "top", "down": "side"}),
        el([3, 6, 7], [4, 8, 9], "handle"),
        el([7, 6, 7], [8, 8, 9], "handle"),
        el([3, 8, 7], [8, 9, 9], "handle"),
    ]
    write("models/block/toolbox.json", {"parent": "minecraft:block/block", "textures": {
        "particle": "backrooms:block/toolbox_side", "side": "backrooms:block/toolbox_side", "top": "backrooms:block/toolbox_top",
        "handle": "backrooms:block/toolbox_handle"}, "elements": box})
    for name in ("workbench", "toolbox"):
        write(f"blockstates/{name}.json", {"variants": {f"facing={f}": ({"model": f"backrooms:block/{name}", "y": y} if y else {"model": f"backrooms:block/{name}"})
                                                       for f, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}})
        write(f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"backrooms:block/{name}"}})

top(); edge(); steel(); shelf(); vise(); toolbox(); models()
print("ok")
