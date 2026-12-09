#!/usr/bin/env python3
"""Level 2 blocks: textures, models, blockstates and item definitions. Regenerate: python3 tools/level2blocks/gen.py

Everything here is written from scratch (PIL), palette structure borrowed from vanilla: smooth stone / andesite for
the concrete, polished deepslate for the painted band, iron block / iron bars for the steel, copper grate for the
grating. Textures land in assets/backrooms/textures/block/level2/, models in models/block/level2/.
"""
import json, os, random
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../src/main/resources/assets/backrooms")
TEX = os.path.join(ROOT, "textures/block/level2")
MOD = os.path.join(ROOT, "models/block/level2")
BS = os.path.join(ROOT, "blockstates")
ITEMS = os.path.join(ROOT, "items")
for d in (TEX, MOD, BS, ITEMS):
    os.makedirs(d, exist_ok=True)

NS = "backrooms:block/level2/"


def hexc(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def save(img, name):
    img.save(os.path.join(TEX, name + ".png"))


def model(name, m):
    with open(os.path.join(MOD, name + ".json"), "w") as f:
        json.dump(m, f, indent=1)


def blockstate(name, bs):
    with open(os.path.join(BS, name + ".json"), "w") as f:
        json.dump(bs, f, indent=1)


def item(name, model_id):
    with open(os.path.join(ITEMS, name + ".json"), "w") as f:
        json.dump({"model": {"type": "minecraft:model", "model": model_id}}, f, indent=2)


def blotches(rng, ramp, weights, size=16, blob=0.55):
    """Clustered shade pattern: each pixel takes a ramp index, smoothed toward its neighbours (stone-like)."""
    idx = [[rng.choices(range(len(ramp)), weights)[0] for _ in range(size)] for _ in range(size)]
    for _ in range(2):
        nxt = [[0] * size for _ in range(size)]
        for y in range(size):
            for x in range(size):
                if rng.random() < blob:
                    nb = idx[(y + rng.choice((-1, 0, 1))) % size][(x + rng.choice((-1, 0, 1))) % size]
                    nxt[y][x] = nb
                else:
                    nxt[y][x] = idx[y][x]
        idx = nxt
    img = Image.new("RGBA", (size, size))
    for y in range(size):
        for x in range(size):
            img.putpixel((x, y), hexc(ramp[idx[y][x]]))
    return img


# ---------------------------------------------------------------- shell
CONCRETE = ["#6f706c", "#7a7b77", "#848581", "#8d8e8a", "#979894"]
PAINT = ["#323538", "#393c3f", "#404346", "#474a4d"]
FLOOR = ["#575753", "#5f5f5b", "#686864", "#71716c"]
CEIL = ["#646561", "#6d6e6a", "#767773", "#7f807c"]
SUB = ["#1f2021", "#26272a", "#2d2e31"]


def concrete(seed, ramp, weights, seam=None, tie=False, stain=False):
    rng = random.Random(seed)
    img = blotches(rng, ramp, weights)
    if seam is not None:  # a formwork joint: a faint darker line with a lighter lip under it
        for x in range(16):
            if rng.random() < 0.85:
                img.putpixel((x, seam), hexc(ramp[0]))
            if rng.random() < 0.4:
                img.putpixel((x, (seam + 1) % 16), hexc(ramp[-1]))
    if tie:  # a form-tie hole
        tx, ty = rng.randrange(3, 12), rng.randrange(3, 12)
        for dx, dy in ((0, 0), (1, 0), (0, 1), (1, 1)):
            img.putpixel((tx + dx, ty + dy), hexc("#4c4d4a"))
        img.putpixel((tx + 1, ty + 2), hexc(ramp[1]))
    if stain:  # a damp streak running down
        sx = rng.randrange(2, 14)
        for y in range(rng.randrange(0, 4), 16):
            if rng.random() < 0.8:
                img.putpixel((sx, y), hexc(ramp[0]))
            if rng.random() < 0.3:
                img.putpixel((sx + 1, y), hexc(ramp[1]))
    return img


save(concrete(1, CONCRETE, [1, 3, 5, 4, 1]), "tunnel_concrete")
save(concrete(2, CONCRETE, [1, 3, 5, 4, 1], seam=9), "tunnel_concrete_seam")
save(concrete(3, CONCRETE, [1, 3, 5, 4, 1], tie=True), "tunnel_concrete_tie")
save(concrete(4, CONCRETE, [2, 4, 5, 3, 1], stain=True), "tunnel_concrete_stain")


def paint(seed, scuffs):
    rng = random.Random(seed)
    img = blotches(rng, PAINT, [1, 4, 6, 2], blob=0.7)
    for x in range(16):  # the paint line along the top edge: a hard lighter edge
        img.putpixel((x, 0), hexc("#5a5d60" if rng.random() < 0.8 else "#4f5255"))
    for _ in range(scuffs):  # bare concrete showing where things scraped past, low down
        x, y = rng.randrange(0, 15), rng.randrange(10, 15)
        for k in range(rng.randrange(1, 4)):
            if x + k < 16:
                img.putpixel((x + k, y), hexc(CONCRETE[1] if rng.random() < 0.6 else CONCRETE[2]))
    return img


save(paint(10, 2), "tunnel_paint")
save(paint(11, 5), "tunnel_paint_scuffed")
save(concrete(20, FLOOR, [2, 5, 4, 1]), "tunnel_floor")
save(concrete(21, FLOOR, [3, 5, 3, 1], stain=False, tie=False, seam=None), "tunnel_floor_b")


def floor_oil(seed):
    img = concrete(seed, FLOOR, [2, 5, 4, 1])
    rng = random.Random(seed)
    cx, cy = rng.randrange(5, 11), rng.randrange(5, 11)
    for y in range(16):
        for x in range(16):
            d = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
            if d < 3.2 + rng.random() * 0.9:
                img.putpixel((x, y), hexc("#3e3d3a" if d < 2 else "#4a4946"))
    return img


save(floor_oil(22), "tunnel_floor_oil")


def ceiling():
    img = concrete(30, CEIL, [1, 4, 5, 2])
    for i in range(16):  # slab joint along one edge
        img.putpixel((i, 15), hexc("#55564f"))
        img.putpixel((15, i), hexc("#55564f"))
    return img


save(ceiling(), "tunnel_ceiling")
save(concrete(31, CEIL, [2, 4, 4, 2], stain=True), "tunnel_ceiling_stain")


def subfloor():
    rng = random.Random(40)
    img = blotches(rng, SUB, [3, 5, 2])
    for _ in range(4):
        img.putpixel((rng.randrange(16), rng.randrange(16)), hexc("#3c4044"))
    return img


save(subfloor(), "subfloor")


def grate():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    rng = random.Random(50)
    bar = ["#3d3f41", "#4a4c4f", "#56595c", "#63666a"]
    for y in range(16):
        for x in range(16):
            edge = x in (0, 15) or y in (0, 15)
            barx = x % 5 == 0 or x == 15
            bary = y % 5 == 0 or y == 15
            if edge or barx or bary:
                c = bar[2]
                if edge:
                    c = bar[1] if (x == 15 or y == 15) else bar[3]
                elif barx and bary:
                    c = bar[3]
                elif rng.random() < 0.18:
                    c = bar[1]
                if rng.random() < 0.06:
                    c = "#5b4535"  # rust
                img.putpixel((x, y), hexc(c))
    return img


save(grate(), "floor_grate")

# ---------------------------------------------------------------- steel
IRON = ["#2b2c2e", "#333437", "#3c3d40", "#45474a", "#505256"]
RUST = ["#4a3326", "#5b3f2c", "#6d4b33"]


def shell(seed, seams):
    rng = random.Random(seed)
    img = blotches(rng, IRON[1:4], [3, 5, 2], blob=0.7)
    for s in seams:  # plate edges with rivets
        for x in range(16):
            img.putpixel((x, s), hexc(IRON[0]))
            img.putpixel((x, (s + 1) % 16), hexc(IRON[4] if x % 4 == 1 else IRON[3]))
        for x in range(1, 16, 4):
            img.putpixel((x, (s + 2) % 16), hexc("#5f6266"))
            img.putpixel((x, (s + 3) % 16), hexc(IRON[0]))
    for _ in range(2):  # rust runs from the rivets
        x = rng.randrange(16)
        for y in range(rng.randrange(16), 16):
            if rng.random() < 0.7:
                img.putpixel((x, y), hexc(rng.choice(RUST)))
    return img


save(shell(60, [0]), "boiler_shell")
save(shell(61, [7]), "boiler_shell_b")


def firebox():
    base = shell(62, [0])
    for y in range(16):  # heavy frame
        for x in range(16):
            if x in (1, 14) or y in (2, 13):
                if 1 <= x <= 14 and 2 <= y <= 13:
                    base.putpixel((x, y), hexc(IRON[4]))
    glow = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    hot = ["#b9380e", "#e2621a", "#ff9a2c", "#ffd25e"]
    rng = random.Random(63)
    for row in (4, 7, 10):
        for y in (row, row + 1):
            for x in range(3, 13):
                t = 1 - abs(x - 7.5) / 6
                k = min(3, int(t * 3.2 + rng.random() * 0.8))
                if y == row + 1:
                    k = max(0, k - 1)
                glow.putpixel((x, y), hexc(hot[k]))
    return base, glow


fb, fg = firebox()
save(fb, "firebox")
save(fg, "firebox_glow")

# pipe paint: (ramp dark..light), per line colour
PAINTS = {
    "red": ["#5e211b", "#73291f", "#8a3326", "#a03f2e", "#b45040"],
    "yellow": ["#6e5518", "#87691e", "#a08025", "#b8962d", "#cdab3e"],
    "blue": ["#1f344f", "#28425f", "#315272", "#3b6287", "#4a759c"],
    "grey": ["#45474a", "#505256", "#5b5e62", "#676a6e", "#74777b"],
}


def pipe_tex(colour, seed):
    rng = random.Random(seed)
    ramp = PAINTS[colour]
    img = blotches(rng, ramp[1:4], [2, 6, 2], blob=0.8)
    for _ in range(5):  # chipped paint
        x, y = rng.randrange(16), rng.randrange(16)
        img.putpixel((x, y), hexc(rng.choice(RUST if colour != "grey" else ["#3a3b3d", "#6d4b33"])))
    for x in range(16):
        if rng.random() < 0.5:
            img.putpixel((x, rng.choice((5, 10))), hexc(ramp[4]))
    return img


for i, c in enumerate(PAINTS):
    save(pipe_tex(c, 70 + i), "pipe_" + c)


def collar_tex():
    rng = random.Random(80)
    img = blotches(rng, IRON[2:], [2, 5, 2], blob=0.7)
    for x in range(1, 16, 4):
        img.putpixel((x, 1), hexc("#6a6d71"))
        img.putpixel((x, 14), hexc("#6a6d71"))
    return img


save(collar_tex(), "pipe_collar")


def cracked_tex():
    rng = random.Random(81)
    img = blotches(rng, RUST + ["#3a3b3d"], [3, 4, 2, 2], blob=0.7)
    # a dark split running across, with brighter rust lips
    y = 7
    for x in range(16):
        y = max(4, min(11, y + rng.choice((-1, 0, 0, 1))))
        img.putpixel((x, y), hexc("#141210"))
        if rng.random() < 0.5:
            img.putpixel((x, y - 1), hexc("#8a5a38"))
    return img


save(cracked_tex(), "pipe_cracked")


def patch_tex():
    rng = random.Random(82)
    img = blotches(rng, ["#6e7173", "#7b7e80", "#888b8d"], [2, 5, 2], blob=0.7)
    for y in range(16):  # tape wraps
        if y % 5 in (0, 1):
            for x in range(16):
                img.putpixel((x, y), hexc("#9a9c9a" if (x + y) % 3 else "#8c8e8c"))
    return img


save(patch_tex(), "pipe_patch_wrap")


def tape_tex():
    """Plumber's thread tape: white, wound in overlapping turns, a faint grey where turns cross (things lane)."""
    rng = random.Random(83)
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            v = (x + y * 2) % 6
            c = "#d9dad6" if v in (0, 1, 2) else "#e6e7e3" if v in (3, 4) else "#c4c5c1"
            if rng.random() < 0.06:
                c = "#b2b3af"
            img.putpixel((x, y), hexc(c))
    return img


save(tape_tex(), "pipe_tape_wrap")

# ---------------------------------------------------------------- pipes (multipart)
SIDES = ["north", "south", "east", "west", "up", "down"]


def pipe_parts(prefix, r, colour):
    lo, hi = 8 - r, 8 + r
    tex = {"particle": NS + "pipe_" + colour, "p": NS + "pipe_" + colour, "c": NS + "pipe_collar"}
    face = lambda: {d: {"texture": "#p"} for d in SIDES}
    model(f"{prefix}_{colour}_core", {"parent": "minecraft:block/block", "textures": tex,
                                     "elements": [{"from": [lo, lo, lo], "to": [hi, hi, hi], "faces": face()}]})
    arms = {
        "north": ([lo, lo, 0], [hi, hi, lo]), "south": ([lo, lo, hi], [hi, hi, 16]),
        "west": ([0, lo, lo], [lo, hi, hi]), "east": ([hi, lo, lo], [16, hi, hi]),
        "down": ([lo, 0, lo], [hi, lo, hi]), "up": ([lo, hi, lo], [hi, 16, hi]),
    }
    for d, (f, t) in arms.items():
        faces = {k: {"texture": "#p"} for k in SIDES}
        model(f"{prefix}_{colour}_{d}", {"parent": "minecraft:block/block", "textures": tex,
                                        "elements": [{"from": f, "to": t, "faces": faces}]})
    # a collar on straight runs, now and then (bolted fitting, 1 px proud, 2 px long)
    for axis in "xyz":
        a, b = lo - 1, hi + 1
        if axis == "x":
            f, t = [7, a, a], [9, b, b]
        elif axis == "y":
            f, t = [a, 7, a], [b, 9, b]
        else:
            f, t = [a, a, 7], [b, b, 9]
        model(f"{prefix}_{colour}_collar_{axis}", {"parent": "minecraft:block/block", "textures": tex,
                                                 "elements": [{"from": f, "to": t, "faces": {k: {"texture": "#c"} for k in SIDES}}]})


def straight(axis):
    on = {"x": ("east", "west"), "y": ("up", "down"), "z": ("north", "south")}[axis]
    return {s: ("true" if s in on else "false") for s in SIDES}


def pipe_block(name, prefix, r):
    parts = []
    for c in PAINTS:
        pipe_parts(prefix, r, c)
        parts.append({"when": {"colour": c}, "apply": {"model": NS + f"{prefix}_{c}_core"}})
        for d in SIDES:
            parts.append({"when": {"colour": c, d: "true"}, "apply": {"model": NS + f"{prefix}_{c}_{d}"}})
        for axis in "xyz":
            w = dict(straight(axis))
            w["colour"] = c
            parts.append({"when": w, "apply": [{"model": NS + "pipe_none", "weight": 3},
                                                {"model": NS + f"{prefix}_{c}_collar_{axis}", "weight": 1}]})
    blockstate(name, {"multipart": parts})
    # item: a straight grey run
    lo, hi = 8 - r, 8 + r
    model(f"{prefix}_item", {"parent": "minecraft:block/block", "textures": {"particle": NS + "pipe_grey", "p": NS + "pipe_grey", "c": NS + "pipe_collar"},
                             "elements": [{"from": [0, lo, lo], "to": [16, hi, hi], "faces": {k: {"texture": "#p"} for k in SIDES}},
                                          {"from": [7, lo - 1, lo - 1], "to": [9, hi + 1, hi + 1], "faces": {k: {"texture": "#c"} for k in SIDES}}]})
    item(name, NS + f"{prefix}_item")


model("pipe_none", {"textures": {"particle": NS + "pipe_grey"}, "elements": []})
pipe_block("steam_pipe", "pipe", 3)
pipe_block("large_steam_pipe", "large_pipe", 5)

# ---------------------------------------------------------------- cracked joint
LINES = ["red", "yellow", "blue"]
bs = {"variants": {}}
for c in LINES:
    tex = {"particle": NS + "pipe_" + c, "p": NS + "pipe_" + c, "k": NS + "pipe_cracked", "w": NS + "pipe_patch_wrap", "c": NS + "pipe_collar",
           "t": NS + "pipe_tape_wrap"}
    run = {"from": [0, 5, 5], "to": [16, 11, 11], "faces": {k: {"texture": "#p"} for k in SIDES}}
    model(f"joint_{c}", {"parent": "minecraft:block/block", "textures": tex, "elements": [
        run,
        {"from": [5, 4, 4], "to": [11, 12, 12], "faces": {k: {"texture": "#k"} for k in SIDES}},
        {"from": [4, 3.5, 3.5], "to": [5, 12.5, 12.5], "faces": {k: {"texture": "#c"} for k in SIDES}},
        {"from": [11, 3.5, 3.5], "to": [12, 12.5, 12.5], "faces": {k: {"texture": "#c"} for k in SIDES}},
    ]})
    model(f"joint_{c}_patched", {"parent": "minecraft:block/block", "textures": tex, "elements": [
        run,
        {"from": [3, 3.5, 3.5], "to": [13, 12.5, 12.5], "faces": {k: {"texture": "#w"} for k in SIDES}},
    ]})
    # plumber's tape (things lane): white thread tape wound over the crack, collars still showing
    model(f"joint_{c}_taped", {"parent": "minecraft:block/block", "textures": tex, "elements": [
        run,
        {"from": [5, 4, 4], "to": [11, 12, 12], "faces": {k: {"texture": "#k"} for k in SIDES}},
        {"from": [4, 3.5, 3.5], "to": [5, 12.5, 12.5], "faces": {k: {"texture": "#c"} for k in SIDES}},
        {"from": [11, 3.5, 3.5], "to": [12, 12.5, 12.5], "faces": {k: {"texture": "#c"} for k in SIDES}},
        {"from": [5.5, 3.75, 3.75], "to": [10.5, 12.25, 12.25], "faces": {k: {"texture": "#t"} for k in SIDES}},
    ]})
    for axis, y in (("x", 0), ("z", 90)):
        for live in ("true", "false"):
            for patched in ("true", "false"):
                for taped in ("true", "false"):
                    v = {"model": NS + f"joint_{c}" + ("_patched" if patched == "true" else "_taped" if taped == "true" else "")}
                    if y:
                        v["y"] = y
                    bs["variants"][f"axis={axis},colour={c},live={live},patched={patched},taped={taped}"] = v
blockstate("cracked_joint", bs)
item("cracked_joint", NS + "joint_red")


# ---------------------------------------------------------------- valve wheel
def valve_tex(c):
    rng = random.Random(90 + LINES.index(c))
    ramp = PAINTS[c]
    img = blotches(rng, ramp[2:], [3, 5, 2], blob=0.8)
    for _ in range(4):
        img.putpixel((rng.randrange(16), rng.randrange(16)), hexc(ramp[0]))
    return img


for c in LINES:
    save(valve_tex(c), "valve_" + c)

ROT = lambda angle: {"origin": [8, 8, 2], "axis": "z", "angle": angle}
bs = {"variants": {}}
for c in LINES:
    tex = {"particle": NS + "valve_" + c, "p": NS + "pipe_" + c, "v": NS + "valve_" + c, "c": NS + "pipe_collar"}
    for state, angle in (("closed", 0), ("open", 45)):
        rim = []
        # an octagonal rim from 8 bars around the hub, plus 4 spokes; all turned together by the valve's state
        for k in range(8):
            a = k * 45
            rim.append({"from": [4, 13, 1], "to": [12, 14.5, 3], "rotation": {"origin": [8, 8, 2], "axis": "z", "angle": (a + angle) % 360 - (360 if (a + angle) % 360 > 180 else 0)},
                        "faces": {k2: {"texture": "#v"} for k2 in SIDES}})
        spokes = [{"from": [7.25, 3, 1.5], "to": [8.75, 13, 2.5], "rotation": {"origin": [8, 8, 2], "axis": "z", "angle": ((s + angle) % 180) - (180 if (s + angle) % 180 > 90 else 0)},
                   "faces": {k2: {"texture": "#v"} for k2 in SIDES}} for s in (0, 90)]
        model(f"valve_{c}_{state}", {"parent": "minecraft:block/block", "textures": tex, "elements": [
            {"from": [5, 0, 5], "to": [11, 16, 11], "faces": {k2: {"texture": "#p"} for k2 in SIDES}},
            {"from": [4.5, 6, 4.5], "to": [11.5, 10, 11.5], "faces": {k2: {"texture": "#c"} for k2 in SIDES}},
            {"from": [7, 7, 2.5], "to": [9, 9, 4.5], "faces": {k2: {"texture": "#c"} for k2 in SIDES}},
            {"from": [6.5, 6.5, 0.5], "to": [9.5, 9.5, 3], "faces": {k2: {"texture": "#c"} for k2 in SIDES}},
        ] + rim + spokes})
    for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for open_ in ("true", "false"):
            v = {"model": NS + f"valve_{c}_{'open' if open_ == 'true' else 'closed'}"}
            if y:
                v["y"] = y
            bs["variants"][f"colour={c},facing={facing},open={open_}"] = v


# the valve chain (the Stoker's drop): a chain crossed over the wheel, round the standpipe, and a padlock at the hub
def padlock_tex():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    body = ["#2a2c2e", "#3a3d40", "#4b4f53", "#5d6267"]
    for x in range(16):
        for y in range(16):
            img.putpixel((x, y), hexc(body[1 + (x + y * 3) % 3 // 2] if 0 < x < 15 and 0 < y < 15 else body[0]))
    for x in range(16):
        img.putpixel((x, 0), hexc(body[3]))
    img.putpixel((7, 6), hexc("#a8873a"))
    img.putpixel((8, 6), hexc("#c9a44c"))
    img.putpixel((7, 7), hexc("#7a5f25"))
    img.putpixel((7, 8), hexc("#7a5f25"))
    return img


save(padlock_tex(), "valve_padlock")
CH = "minecraft:block/iron_chain"
plane = lambda frm, to, faces, rot=None: dict({"from": frm, "to": to, "faces": faces}, **({"rotation": rot} if rot else {}))
NS_FACES = {"north": {"uv": [0, 1, 3, 15], "texture": "#chain"}, "south": {"uv": [0, 1, 3, 15], "texture": "#chain"}}
EW_FACES = {"east": {"uv": [0, 1, 3, 15], "texture": "#chain", "rotation": 90}, "west": {"uv": [0, 1, 3, 15], "texture": "#chain", "rotation": 90}}
model("valve_chain", {"textures": {"particle": CH, "chain": CH, "lock": NS + "valve_padlock"}, "elements": [
    plane([6.5, 1, 0.9], [9.5, 15, 0.9], NS_FACES, {"origin": [8, 8, 0.9], "axis": "z", "angle": 45}),
    plane([6.5, 1, 0.8], [9.5, 15, 0.8], NS_FACES, {"origin": [8, 8, 0.8], "axis": "z", "angle": -45}),
    plane([4.4, 9.5, 1], [4.4, 12.5, 12], EW_FACES),
    plane([11.6, 9.5, 1], [11.6, 12.5, 12], EW_FACES),
    plane([4.4, 9.5, 11.6], [11.6, 12.5, 11.6], {"north": {"uv": [0, 1, 3, 15], "texture": "#chain", "rotation": 90},
                                                 "south": {"uv": [0, 1, 3, 15], "texture": "#chain", "rotation": 90}}),
    {"from": [6.5, 3, 0], "to": [9.5, 6.5, 1.5], "faces": {k2: {"texture": "#lock", "uv": [4, 4, 7, 7.5]} for k2 in SIDES}},
    {"from": [7, 6.5, 0.5], "to": [9, 8, 1], "faces": {k2: {"texture": "#lock", "uv": [0, 0, 2, 1.5]} for k2 in SIDES}},
]})
bs = {"multipart": [{"when": dict(zip(("colour", "facing", "open"), k.replace("colour=", "").replace("facing=", "").replace("open=", "").split(","))),
                     "apply": v} for k, v in bs["variants"].items()]}
for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
    bs["multipart"].append({"when": {"facing": facing, "chained": "true"}, "apply": dict({"model": NS + "valve_chain"}, **({"y": y} if y else {}))})
blockstate("valve_wheel", bs)
item("valve_wheel", NS + "valve_red_closed")


# ---------------------------------------------------------------- gauge panel
def gauge_tex():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    plate = blotches(random.Random(100), IRON[2:], [2, 5, 2], blob=0.7)
    img.paste(plate, (0, 0))
    for x in (0, 15):
        for y in range(16):
            img.putpixel((x, y), hexc(IRON[1]))
    for x in (1, 14):  # screws
        img.putpixel((x, 1), hexc("#6a6d71"))
        img.putpixel((x, 14), hexc("#6a6d71"))
    return img


def dial_tex():
    """16x16 sheet: dial face (0..7, 0..7), brass bezel (8..15, 0..7), needle black (0..1, 8..15), colour chips (row 12+)."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    face = ["#d9d4c4", "#cfc9b6", "#c4bea9"]
    for y in range(4):
        for x in range(4):
            edge = x in (0, 3) or y in (0, 3)
            img.putpixel((x, y), hexc("#8a7a50" if edge and (x, y) in ((0, 0), (3, 0), (0, 3), (3, 3)) else face[1] if edge else face[0]))
    img.putpixel((0, 1), hexc("#3a3a3a"))
    img.putpixel((1, 0), hexc("#3a3a3a"))
    img.putpixel((3, 1), hexc("#a83228"))
    brass = ["#6b5420", "#8a6d2a", "#a8883a", "#c4a44e"]
    for y in range(8):
        for x in range(8, 16):
            img.putpixel((x, y), hexc(brass[(x + 2 * y) % 4]))
    for y in range(8, 16):
        img.putpixel((0, y), hexc("#161616"))
        img.putpixel((1, y), hexc("#262626"))
    for i, c in enumerate(LINES):
        for y in range(12, 16):
            for x in range(4 + i * 4, 8 + i * 4):
                img.putpixel((x, y), hexc(PAINTS[c][3 if (x + y) % 2 else 2]))
    return img


save(gauge_tex(), "gauge_plate")
save(dial_tex(), "gauge_dial")
DIAL_X = {"red": 3, "yellow": 8, "blue": 13}
gtex = {"particle": NS + "gauge_plate", "g": NS + "gauge_plate", "d": NS + "gauge_dial"}
els = [{"from": [0, 2, 14], "to": [16, 14, 16], "faces": {k: {"texture": "#g"} for k in SIDES}}]
for i, c in enumerate(LINES):
    cx = DIAL_X[c]
    els.append({"from": [cx - 2, 6.5, 13], "to": [cx + 2, 10.5, 14], "faces": {
        "north": {"texture": "#d", "uv": [0, 0, 4, 4]}, "up": {"texture": "#d", "uv": [8, 0, 12, 1]},
        "down": {"texture": "#d", "uv": [8, 1, 12, 2]}, "east": {"texture": "#d", "uv": [8, 2, 9, 6]},
        "west": {"texture": "#d", "uv": [9, 2, 10, 6]}}})
    els.append({"from": [cx - 2, 3.5, 13.5], "to": [cx + 2, 5, 14], "faces": {
        "north": {"texture": "#d", "uv": [4 + i * 4, 12, 8 + i * 4, 13.5]}, "up": {"texture": "#d", "uv": [4 + i * 4, 12, 8 + i * 4, 12.5]},
        "down": {"texture": "#d", "uv": [4 + i * 4, 13, 8 + i * 4, 13.5]}, "east": {"texture": "#d", "uv": [4 + i * 4, 12, 4.5 + i * 4, 13.5]},
        "west": {"texture": "#d", "uv": [4 + i * 4, 12, 4.5 + i * 4, 13.5]}}})
model("gauge_panel", {"parent": "minecraft:block/block", "textures": gtex, "elements": els})
NEEDLE = [67.5, 33.75, 0, -33.75, -67.5]
for c in LINES:
    cx = DIAL_X[c]
    for lvl, angle in enumerate(NEEDLE):
        model(f"gauge_needle_{c}_{lvl}", {"parent": "minecraft:block/block", "textures": gtex, "elements": [
            {"from": [cx - 0.25, 8.5, 12.75], "to": [cx + 0.25, 10, 13], "rotation": {"origin": [cx, 8.5, 12.9], "axis": "z", "angle": angle},
             "faces": {"north": {"texture": "#d", "uv": [0, 8, 0.5, 9.5]}, "south": {"texture": "#d", "uv": [0, 8, 0.5, 9.5]}}}]})
parts = []
for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
    a = {"model": NS + "gauge_panel"}
    if y:
        a["y"] = y
    parts.append({"when": {"facing": facing}, "apply": a})
    for c in LINES:
        for lvl in range(5):
            a = {"model": NS + f"gauge_needle_{c}_{lvl}"}
            if y:
                a["y"] = y
            parts.append({"when": {"facing": facing, c: str(lvl)}, "apply": a})
blockstate("gauge_panel", {"multipart": parts})
item("gauge_panel", NS + "gauge_panel")


# ---------------------------------------------------------------- pressure door
def door_sheet(colour):
    rng = random.Random(110)
    img = Image.new("RGBA", (48, 48))
    steel = ["#3b3e42", "#43464a", "#4b4f53", "#555a5e", "#61666b"]
    base = [blotches(rng, steel[1:4], [2, 5, 2], blob=0.75) for _ in range(9)]
    for r in range(3):
        for c in range(3):
            img.paste(base[r * 3 + c], (c * 16, r * 16))
    for y in range(48):
        for x in range(48):
            edge = min(x, y, 47 - x, 47 - y)
            if edge == 0:
                img.putpixel((x, y), hexc(steel[0]))
            elif edge == 1:
                img.putpixel((x, y), hexc(steel[4]))
            elif edge == 2:
                img.putpixel((x, y), hexc(steel[3]))
            elif edge == 3 and (x + y) % 4 == 0:
                img.putpixel((x, y), hexc("#71767b"))  # rivets
    # plate seams on the cell borders that read as one heavy door: vertical ribs at 16 and 32
    for x in (16, 31):
        for y in range(4, 44):
            img.putpixel((x, y), hexc(steel[0] if x == 16 else steel[4]))
    # hazard stripes along the bottom
    for y in range(40, 45):
        for x in range(3, 45):
            img.putpixel((x, y), hexc("#c9a22a" if ((x + y) // 3) % 2 == 0 else "#1e1e1e"))
    # the line's paint band along the top; the boiler's door has all three
    for y in range(4, 9):
        for x in range(3, 45):
            if colour == "grey":
                cc = LINES[min(2, (x - 3) // 14)]
            else:
                cc = colour
            img.putpixel((x, y), hexc(PAINTS[cc][3 if (x + y) % 5 else 2]))
    # a dogged hatch wheel in the middle
    cx, cy = 23.5, 23.5
    for y in range(14, 34):
        for x in range(14, 34):
            d = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
            if 7.2 <= d <= 8.6:
                img.putpixel((x, y), hexc("#7a7f84" if (x + y) % 3 else "#6a6f74"))
            elif d < 1.6:
                img.putpixel((x, y), hexc("#7a7f84"))
            elif d < 7.2 and (abs(x - cx) < 0.6 or abs(y - cy) < 0.6):
                img.putpixel((x, y), hexc("#5f6469"))
    for _ in range(14):  # rust and grime
        x, y = rng.randrange(3, 45), rng.randrange(10, 40)
        img.putpixel((x, y), hexc(rng.choice(RUST)))
    return img


bs = {"variants": {}}
for colour in PAINTS:
    sheet = door_sheet(colour)
    for row in range(3):
        for col in range(3):
            # row 0 is the bottom cell: the sheet's bottom third
            cell = sheet.crop((col * 16, (2 - row) * 16, col * 16 + 16, (2 - row) * 16 + 16))
            save(cell, f"door_{colour}_{col}_{row}")
            t = NS + f"door_{colour}_{col}_{row}"
            model(f"door_{colour}_{col}_{row}", {"parent": "minecraft:block/block", "textures": {"particle": t, "d": t, "e": NS + "door_edge"},
                                                  "elements": [{"from": [0, 0, 6], "to": [16, 16, 10], "faces": {
                                                      "north": {"texture": "#d"}, "south": {"texture": "#d", "uv": [16, 0, 0, 16]},
                                                      "east": {"texture": "#e", "uv": [0, 0, 4, 16]}, "west": {"texture": "#e", "uv": [0, 0, 4, 16]},
                                                      "up": {"texture": "#e", "uv": [0, 0, 16, 4]}, "down": {"texture": "#e", "uv": [0, 0, 16, 4]}}}]})
    for axis, y in (("z", 0), ("x", 90)):
        for col in range(3):
            for row in range(3):
                for lift in range(4):
                    shown = row - lift
                    v = {"model": NS + (f"door_{colour}_{col}_{shown}" if shown >= 0 else "door_none")}
                    if y and shown >= 0:
                        v["y"] = y
                    bs["variants"][f"axis={axis},col={col},colour={colour},lift={lift},row={row}"] = v
edge = Image.new("RGBA", (16, 16), hexc("#3b3e42"))
for x in range(16):
    for y in range(16):
        if (x + y) % 7 == 0:
            edge.putpixel((x, y), hexc("#4b4f53"))
save(edge, "door_edge")
model("door_none", {"textures": {"particle": NS + "door_edge"}, "elements": []})
blockstate("pressure_door", bs)
item("pressure_door", NS + "door_grey_1_1")


# ---------------------------------------------------------------- caged bulb / red lamp
def cage_tex():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    wire = ["#2a2b2d", "#3a3c3f", "#4c4f53"]
    for y in range(16):
        for x in range(16):
            if x % 3 == 0 or y in (0, 15) or y % 5 == 0:
                img.putpixel((x, y), hexc(wire[1 if (x + y) % 2 else 2]))
    return img


def bulb_tex(lit, red):
    img = Image.new("RGBA", (16, 16))
    if red:
        ramp = ["#7a0e0a", "#b81c12", "#e8402a", "#ff7a5a"] if lit else ["#3a1a18", "#4a2220", "#582a28", "#663230"]
    else:
        ramp = ["#c98a3a", "#e9b45a", "#f8d987", "#fff2c4"] if lit else ["#4c4a44", "#5a5850", "#68665e", "#76746a"]
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 6.5) ** 2) ** 0.5
            img.putpixel((x, y), hexc(ramp[3 if d < 2.5 else 2 if d < 4.5 else 1 if d < 6.5 else 0]))
    return img


save(cage_tex(), "lamp_cage")
save(bulb_tex(True, False), "bulb_lit")
save(bulb_tex(False, False), "bulb_dead")
save(bulb_tex(True, True), "red_bulb_lit")
save(bulb_tex(False, True), "red_bulb_dead")
bracket = blotches(random.Random(120), IRON[1:4], [2, 5, 2], blob=0.7)
save(bracket, "lamp_bracket")


def lamp_model(name, bulb, glow):
    b = {"texture": "#b"}
    bulbface = dict(b)
    els = [
        {"from": [6, 7, 15], "to": [10, 11, 16], "faces": {k: {"texture": "#k"} for k in SIDES}},
        {"from": [7, 8, 11], "to": [9, 10, 15], "faces": {k: {"texture": "#k"} for k in SIDES}},
        {"from": [6.5, 4.5, 8.5], "to": [9.5, 8.5, 11.5], "faces": {k: dict(b) for k in SIDES}},
        {"from": [5, 3, 7], "to": [11, 11, 13], "faces": {k: {"texture": "#c"} for k in SIDES}},
    ]
    if glow:
        els[2]["light_emission"] = 15
        els[2]["shade_direction_override"] = "up"
    model(name, {"parent": "minecraft:block/block", "textures": {"particle": NS + bulb, "b": NS + bulb, "c": NS + "lamp_cage", "k": NS + "lamp_bracket"},
                 "elements": els})


lamp_model("caged_bulb_lit", "bulb_lit", True)
lamp_model("caged_bulb_dead", "bulb_dead", False)
lamp_model("red_lamp_lit", "red_bulb_lit", True)
lamp_model("red_lamp_dead", "red_bulb_dead", False)
for name, pre in (("caged_bulb", "caged_bulb"), ("red_lamp", "red_lamp")):
    bs = {"variants": {}}
    for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for lit in ("true", "false"):
            v = {"model": NS + f"{pre}_{'lit' if lit == 'true' else 'dead'}"}
            if y:
                v["y"] = y
            bs["variants"][f"facing={facing},lit={lit}"] = v
    blockstate(name, bs)
    item(name, NS + f"{pre}_lit")

# ---------------------------------------------------------------- full blocks
model("tunnel_concrete", {"parent": "minecraft:block/cube_all", "textures": {"all": NS + "tunnel_concrete"}})
for v in ("seam", "tie", "stain"):
    model("tunnel_concrete_" + v, {"parent": "minecraft:block/cube_all", "textures": {"all": NS + "tunnel_concrete_" + v}})
blockstate("tunnel_concrete", {"variants": {"": [
    {"model": NS + "tunnel_concrete", "weight": 8}, {"model": NS + "tunnel_concrete_seam", "weight": 3},
    {"model": NS + "tunnel_concrete_tie", "weight": 1}, {"model": NS + "tunnel_concrete_stain", "weight": 1}]}})
item("tunnel_concrete", NS + "tunnel_concrete")
for name, variants in (("tunnel_paint", [("tunnel_paint", 4), ("tunnel_paint_scuffed", 1)]),
                       ("tunnel_ceiling", [("tunnel_ceiling", 5), ("tunnel_ceiling_stain", 1)]),
                       ("subfloor", [("subfloor", 1)])):
    for t, _ in variants:
        model(t, {"parent": "minecraft:block/cube_all", "textures": {"all": NS + t}})
    blockstate(name, {"variants": {"": [{"model": NS + t, "weight": w} for t, w in variants]}})
    item(name, NS + variants[0][0])
# the painted band: concrete on top and bottom faces
model("tunnel_paint", {"parent": "minecraft:block/cube_bottom_top", "textures": {"side": NS + "tunnel_paint", "top": NS + "tunnel_concrete", "bottom": NS + "tunnel_concrete"}})
model("tunnel_paint_scuffed", {"parent": "minecraft:block/cube_bottom_top", "textures": {"side": NS + "tunnel_paint_scuffed", "top": NS + "tunnel_concrete", "bottom": NS + "tunnel_concrete"}})
for t in ("tunnel_floor", "tunnel_floor_b", "tunnel_floor_oil"):
    model(t, {"parent": "minecraft:block/cube_all", "textures": {"all": NS + t}})
blockstate("tunnel_floor", {"variants": {"": [
    {"model": NS + "tunnel_floor", "weight": 4}, {"model": NS + "tunnel_floor", "y": 90, "weight": 4},
    {"model": NS + "tunnel_floor_b", "weight": 4}, {"model": NS + "tunnel_floor_b", "y": 180, "weight": 4},
    {"model": NS + "tunnel_floor_oil", "weight": 1}]}})
item("tunnel_floor", NS + "tunnel_floor")
model("floor_grate", {"parent": "minecraft:block/cube_all", "textures": {"all": NS + "floor_grate"}})
blockstate("floor_grate", {"variants": {"": [{"model": NS + "floor_grate"}, {"model": NS + "floor_grate", "y": 90}]}})
item("floor_grate", NS + "floor_grate")
model("boiler_shell", {"parent": "minecraft:block/cube_all", "textures": {"all": NS + "boiler_shell"}})
model("boiler_shell_b", {"parent": "minecraft:block/cube_all", "textures": {"all": NS + "boiler_shell_b"}})
blockstate("boiler_shell", {"variants": {"": [{"model": NS + "boiler_shell", "weight": 3}, {"model": NS + "boiler_shell_b", "weight": 2}]}})
item("boiler_shell", NS + "boiler_shell")
model("firebox", {"parent": "minecraft:block/block", "textures": {"particle": NS + "firebox", "s": NS + "boiler_shell", "f": NS + "firebox", "g": NS + "firebox_glow"},
                  "elements": [
                      {"from": [0, 0, 0], "to": [16, 16, 16], "faces": {"north": {"texture": "#f", "cullface": "north"}, "south": {"texture": "#s", "cullface": "south"},
                                                                       "east": {"texture": "#s", "cullface": "east"}, "west": {"texture": "#s", "cullface": "west"},
                                                                       "up": {"texture": "#s", "cullface": "up"}, "down": {"texture": "#s", "cullface": "down"}}},
                      {"from": [0, 0, -0.01], "to": [16, 16, -0.01], "light_emission": 15, "faces": {"north": {"texture": "#g"}}}]})
bs = {"variants": {}}
for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
    v = {"model": NS + "firebox"}
    if y:
        v["y"] = y
    bs["variants"][f"facing={facing}"] = v
blockstate("firebox", bs)
item("firebox", NS + "firebox")


# ---------------------------------------------------------------- key cage
def bars_tex():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            if x % 4 == 1 or y in (0, 1, 14, 15):
                img.putpixel((x, y), hexc("#55595e" if x % 4 == 1 and y % 3 else "#464a4f" if y > 1 else "#61666b"))
    return img


def key_tex():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    gold = ["#7a4f12", "#b07a1e", "#e0aa34", "#ffe07a"]
    for y in range(16):
        for x in range(16):
            img.putpixel((x, y), hexc(gold[(x * 3 + y * 5) % 4 if (x + y) % 4 else 2]))
    return img


save(bars_tex(), "cage_bars")
save(key_tex(), "exit_key_gold")
ctex = {"particle": NS + "cage_bars", "b": NS + "cage_bars", "f": NS + "lamp_bracket", "k": NS + "exit_key_gold"}
frame = [
    {"from": [2, 0, 2], "to": [14, 1, 14], "faces": {k: {"texture": "#f"} for k in SIDES}},
    {"from": [2, 13, 2], "to": [14, 14, 14], "faces": {k: {"texture": "#f"} for k in SIDES}},
]
bars_side = lambda f, t: {"from": f, "to": t, "faces": {k: {"texture": "#b"} for k in SIDES}}
sides = [bars_side([2, 1, 13.5], [14, 13, 13.5]), bars_side([2, 1, 2.5], [14, 13, 2.5]), bars_side([2.5, 1, 2], [2.5, 13, 14]), bars_side([13.5, 1, 2], [13.5, 13, 14])]
for s in sides:  # one plane each: only the outward and inward faces
    s["faces"] = {d: {"texture": "#b"} for d in (("north", "south") if s["from"][2] == s["to"][2] else ("east", "west"))}
key = [
    {"from": [7.5, 3, 7.5], "to": [8.5, 8, 8.5], "light_emission": 6, "faces": {k: {"texture": "#k"} for k in SIDES}},
    {"from": [6.5, 8, 7.5], "to": [9.5, 11, 8.5], "light_emission": 6, "faces": {k: {"texture": "#k"} for k in SIDES}},
    {"from": [8.5, 3, 7.5], "to": [10, 4, 8.5], "light_emission": 6, "faces": {k: {"texture": "#k"} for k in SIDES}},
    {"from": [8.5, 5, 7.5], "to": [9.5, 6, 8.5], "light_emission": 6, "faces": {k: {"texture": "#k"} for k in SIDES}},
    {"from": [7.5, 1, 7.5], "to": [8.5, 3, 8.5], "faces": {k: {"texture": "#f"} for k in SIDES}},
]
# the front (north) side: shut, or swung open to the west against the cage
door_open = bars_side([1.5, 1, 2], [1.5, 13, 14])
door_open["faces"] = {"east": {"texture": "#b"}, "west": {"texture": "#b"}}
model("key_cage_locked", {"parent": "minecraft:block/block", "textures": ctex, "elements": frame + sides + key})
model("key_cage_open", {"parent": "minecraft:block/block", "textures": ctex, "elements": frame + sides[:1] + sides[2:] + [door_open] + key})
model("key_cage_empty", {"parent": "minecraft:block/block", "textures": ctex, "elements": frame + sides[:1] + sides[2:] + [door_open] + key[-1:]})
bs = {"variants": {}}
for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
    for st in ("locked", "open", "empty"):
        v = {"model": NS + f"key_cage_{st}"}
        if y:
            v["y"] = y
        bs["variants"][f"facing={facing},state={st}"] = v
blockstate("key_cage", bs)
item("key_cage", NS + "key_cage_locked")


# ---------------------------------------------------------------- lift gate
def gate_tex(top):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    metal = ["#4a4337", "#665c48", "#857858"]
    for y in range(16):
        for x in range(16):
            if (x - y) % 8 == 0 or (x + y) % 8 == 7:
                img.putpixel((x, y), hexc(metal[1 if (x + y) % 3 else 2]))
            if x in (0, 15):
                img.putpixel((x, y), hexc(metal[0]))
            if top and y in (0, 1, 2):
                img.putpixel((x, y), hexc(metal[2] if y == 0 else metal[1]))
    return img


save(gate_tex(False), "lift_gate")
save(gate_tex(True), "lift_gate_top")
bs = {"variants": {}}
for row in range(3):
    t = NS + ("lift_gate_top" if row == 2 else "lift_gate")
    model(f"lift_gate_{row}", {"parent": "minecraft:block/block", "textures": {"particle": t, "g": t},
                               "elements": [{"from": [0, 0, 7.5], "to": [16, 16, 8.5], "faces": {"north": {"texture": "#g"}, "south": {"texture": "#g"},
                                                                                                "up": {"texture": "#g", "uv": [0, 0, 16, 1]}, "down": {"texture": "#g", "uv": [0, 15, 16, 16]}}}]})
    for axis, y in (("x", 0), ("z", 90)):
        v = {"model": NS + f"lift_gate_{row}"}
        if y:
            v["y"] = y
        bs["variants"][f"axis={axis},row={row}"] = v
blockstate("lift_gate", bs)
item("lift_gate", NS + "lift_gate_0")

# ---------------------------------------------------------------- wall pipes (decorative service runs)
# Never painted like the three lines: blackened iron, canvas lagging, verdigris copper, rust.
def service_tex(kind, seed):
    rng = random.Random(seed)
    if kind == "iron":
        img = blotches(rng, ["#26272a", "#2e3033", "#36383b", "#404246"], [2, 5, 3, 1], blob=0.75)
        for x in range(16):
            if rng.random() < 0.6:
                img.putpixel((x, 4), hexc("#4c4f53"))
        for _ in range(4):
            img.putpixel((rng.randrange(16), rng.randrange(16)), hexc(rng.choice(RUST)))
    elif kind == "lagged":
        img = blotches(rng, ["#8f8776", "#a39a86", "#b3aa94", "#c0b7a0"], [1, 3, 4, 2], blob=0.6)
        for x in range(16):  # wire straps around the canvas
            if x % 8 in (0,):
                for y in range(16):
                    img.putpixel((x, y), hexc("#5e5b55" if y % 2 else "#6c6962"))
        for _ in range(7):  # water stains
            x, y = rng.randrange(16), rng.randrange(16)
            for dx, dy in ((0, 0), (1, 0), (0, 1)):
                img.putpixel(((x + dx) % 16, (y + dy) % 16), hexc(rng.choice(["#7b6f58", "#857a62"])))
    elif kind == "copper":
        img = blotches(rng, ["#4f7563", "#5f8a76", "#6f9c84", "#7f6046", "#93694a"], [3, 4, 2, 2, 1], blob=0.7)
    else:  # rust
        img = blotches(rng, RUST + ["#7c5539", "#3e2c22"], [2, 4, 3, 1, 2], blob=0.7)
        for _ in range(6):
            img.putpixel((rng.randrange(16), rng.randrange(16)), hexc("#8f6040"))
    return img


for i, k in enumerate(("iron", "lagged", "copper", "rust")):
    save(service_tex(k, 140 + i), "service_" + k)


def small_dial_tex():
    img = Image.new("RGBA", (16, 16), hexc("#2e3033"))
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if d < 6.2:
                img.putpixel((x, y), hexc("#cfc8b4" if d < 5.2 else "#5a5c60"))
    for t in range(5):  # needle, low-left to the middle
        img.putpixel((5 + t // 2, 10 - t), hexc("#7a1c14"))
    for x, y in ((4, 4), (11, 4), (12, 8), (3, 8)):
        img.putpixel((x, y), hexc("#3a3a38"))
    return img


save(small_dial_tex(), "service_dial")

# kind -> pipes [(y0, y1, z0, z1, texture)] in the north-facing model (wall at z 16, runs along x)
SERVICE = {
    "pair": [(3, 7, 11, 15, "iron"), (9, 13, 11, 15, "iron")],
    "lagged": [(3, 12, 6, 15, "lagged")],
    "bundle": [(3, 5, 13, 15, "copper"), (7, 9, 13, 15, "copper"), (11, 13, 13, 15, "copper")],
    "main": [(4, 10, 9, 15, "rust"), (12, 14, 13, 15, "copper")],
}


def service_models(kind):
    pipes = SERVICE[kind]
    tex = {"particle": NS + "service_" + pipes[0][4], "f": NS + "pipe_collar", "k": NS + "lamp_bracket", "d": NS + "service_dial"}
    for _, _, _, _, t in pipes:
        tex[t] = NS + "service_" + t

    def run(x0, x1, cap_at=None):
        els = []
        for y0, y1, z0, z1, t in pipes:
            faces = {"north": {"texture": "#" + t}, "up": {"texture": "#" + t}, "down": {"texture": "#" + t}}
            if cap_at is not None:
                faces["west" if cap_at < 8 else "east"] = {"texture": "#" + t}
            els.append({"from": [x0, y0, z0], "to": [x1, y1, z1], "faces": faces})
            if cap_at is not None:  # flange, a px proud all round, and the bolt-on plate at the wall
                fx0, fx1 = (cap_at - 1, cap_at) if cap_at < 8 else (cap_at, cap_at + 1)
                els.append({"from": [fx0, y0 - 1, z0 - 1], "to": [fx1, y1 + 1, 16],
                            "faces": {k: {"texture": "#f"} for k in ("north", "up", "down", "east", "west")}})
        return els

    m = lambda name, els: model(f"service_{kind}_{name}", {"parent": "minecraft:block/block", "textures": tex, "elements": els})
    m("a", run(0, 8))
    m("b", run(8, 16))
    m("cap_a", run(3, 8, 3))
    m("cap_b", run(8, 13, 13))
    lo = min(p[0] for p in pipes) - 1
    hi = max(p[1] for p in pipes) + 1
    front = min(p[2] for p in pipes) - 1
    m("bracket", [{"from": [7, lo, front], "to": [9, hi, 16], "faces": {k: {"texture": "#k"} for k in ("north", "up", "down", "east", "west")}}])
    big = max(pipes, key=lambda p: (p[1] - p[0]))
    cy, z0 = (big[0] + big[1]) / 2, big[2]
    m("gauge", [
        {"from": [7.5, cy - 0.5, z0 - 1.5], "to": [8.5, cy + 0.5, z0], "faces": {k: {"texture": "#k"} for k in ("north", "up", "down", "east", "west")}},
        {"from": [6, cy - 2, z0 - 2.5], "to": [10, cy + 2, z0 - 1.5],
         "faces": {"north": {"texture": "#d"}, "south": {"texture": "#k"}, "up": {"texture": "#k"}, "down": {"texture": "#k"},
                   "east": {"texture": "#k"}, "west": {"texture": "#k"}}},
    ])


parts = []
for kind in SERVICE:
    service_models(kind)
    for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        def add(when, name):
            a = {"model": NS + f"service_{kind}_{name}"}
            if y:
                a["y"] = y
            w = {"facing": facing, "kind": kind}
            w.update(when)
            parts.append({"when": w, "apply": a})
        add({"end": "none|b"}, "a")
        add({"end": "a|both"}, "cap_a")
        add({"end": "none|a"}, "b")
        add({"end": "b|both"}, "cap_b")
        add({"decor": "bracket"}, "bracket")
        add({"decor": "gauge"}, "gauge")
blockstate("wall_pipes", {"multipart": parts})
model("service_item", {"parent": "minecraft:block/block", "textures": {"particle": NS + "service_iron", "i": NS + "service_iron", "k": NS + "lamp_bracket"},
                       "elements": [{"from": [0, 3, 11], "to": [16, 7, 15], "faces": {k: {"texture": "#i"} for k in SIDES}},
                                    {"from": [0, 9, 11], "to": [16, 13, 15], "faces": {k: {"texture": "#i"} for k in SIDES}},
                                    {"from": [7, 2, 10], "to": [9, 14, 16], "faces": {k: {"texture": "#k"} for k in SIDES}}]})
item("wall_pipes", NS + "service_item")
print("level 2 blocks written")
