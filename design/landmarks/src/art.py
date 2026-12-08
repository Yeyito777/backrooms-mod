"""Textures, models and blockstates for Level 0's landmark blocks (world/Level0Landmarks). Regenerate with
    python3 design/landmarks/src/art.py
from the repo root. Writes into src/main/resources/assets/backrooms.

Blocks: stairwell_wall (painted cinder block), stairwell_concrete (bare concrete), stairwell_stairs,
stairwell_rail (a steel handrail on a step's or landing's edge), stairwell_lamp (a caged bulb), stairwell_dark
(nothing to see: the bottom of the stairwell, where you leave), cracked_wall (wallpaper with a slit through it),
floating_papers (sodden sheets on standing water)."""
import json
import os
import random

from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), "../../../src/main/resources/assets/backrooms")
TEX = os.path.join(ROOT, "textures/block")
MODELS = os.path.join(ROOT, "models/block")
STATES = os.path.join(ROOT, "blockstates")
ITEMS = os.path.join(ROOT, "items")


def hexc(s):
    s = s.lstrip("#")
    return tuple(int(s[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def save(img, name):
    img.save(os.path.join(TEX, name + ".png"))


def write(path, obj):
    with open(path, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def clumps(img, rng, colour, count, sizes=(1, 1, 2, 2, 3), avoid=None):
    """Sprinkles small 1-3 px clumps of a colour."""
    w, h = img.size
    for _ in range(count):
        x, y = rng.randrange(w), rng.randrange(h)
        n = rng.choice(sizes)
        for _ in range(n):
            if avoid is None or not avoid(x, y):
                img.putpixel((x % w, y % h), colour)
            if rng.random() < 0.5:
                x += rng.choice((-1, 1))
            else:
                y += rng.choice((-1, 1))


# ---- palettes ----
PAINT = [hexc(c) for c in ("8f948b", "989d94", "a1a69c", "a9aea4", "b1b6ab")]       # pale institutional grey-green
MORTAR = hexc("80857c")
CONC = [hexc(c) for c in ("7b7a76", "83827d", "8a8984", "918f8a", "98968f")]        # bare concrete
STEEL = [hexc(c) for c in ("232425", "2e2f31", "3a3b3d", "47494b", "56585a")]       # black-painted steel
GYPSUM = [hexc(c) for c in ("8d8778", "a8a292", "c2bcab", "d3cdbb", "ddd7c6")]      # broken drywall
PAPER = [hexc(c) for c in ("a9a48f", "bdb8a2", "cdc8b1", "d9d4bd", "e2ddc6")]       # soaked paper


def cinder_block(seed):
    rng = random.Random(seed)
    img = Image.new("RGBA", (16, 16), PAINT[2])
    clumps(img, rng, PAINT[1], 16)
    clumps(img, rng, PAINT[3], 14)
    clumps(img, rng, PAINT[0], 5, sizes=(1,))
    clumps(img, rng, PAINT[4], 4, sizes=(1,))
    # two courses of 16 x 8 blocks; the joints are painted over but still sit back a little
    for x in range(16):
        img.putpixel((x, 7), MORTAR)
        img.putpixel((x, 15), MORTAR)
        img.putpixel((x, 6), PAINT[1] if rng.random() < 0.7 else PAINT[2])
        img.putpixel((x, 14), PAINT[1] if rng.random() < 0.7 else PAINT[2])
        img.putpixel((x, 0), PAINT[3])
        img.putpixel((x, 8), PAINT[3])
    for y in range(0, 7):
        img.putpixel((8, y), MORTAR)
        img.putpixel((9, y), PAINT[3])
    for y in range(8, 15):
        img.putpixel((0, y), MORTAR)
        img.putpixel((1, y), PAINT[3])
    return img


def concrete(seed, pores=6):
    rng = random.Random(seed)
    img = Image.new("RGBA", (16, 16), CONC[2])
    clumps(img, rng, CONC[1], 22)
    clumps(img, rng, CONC[3], 18)
    clumps(img, rng, CONC[4], 5, sizes=(1, 2))
    clumps(img, rng, CONC[0], pores, sizes=(1,))
    return img


def textures():
    save(cinder_block(1), "stairwell_wall")
    save(cinder_block(2), "stairwell_wall_alt")
    save(concrete(3), "stairwell_concrete")
    save(concrete(4, pores=10), "stairwell_concrete_alt")

    # steel: one 16x16 sheet; the rail and posts take small regions of it
    rng = random.Random(5)
    steel = Image.new("RGBA", (16, 16), STEEL[2])
    clumps(steel, rng, STEEL[1], 14)
    clumps(steel, rng, STEEL[3], 10)
    for x in range(16):
        steel.putpixel((x, 0), STEEL[4])
        steel.putpixel((x, 1), STEEL[3])
    save(steel, "stairwell_rail")

    # lamp: base plate, wire cage, bulb (lit and dead)
    lamp = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    plate = [hexc(c) for c in ("6d6e6a", "7d7e79", "8c8d88")]
    for x in range(0, 8):
        for y in range(0, 8):
            lamp.putpixel((x, y), plate[1])
    for i in range(8):
        lamp.putpixel((i, 0), plate[2]); lamp.putpixel((0, i), plate[2])
        lamp.putpixel((i, 7), plate[0]); lamp.putpixel((7, i), plate[0])
    # cage bars on a side face: wires every 2 px, 1 px thick, on transparency (cutout)
    for y in range(8, 16):
        for x in range(0, 8):
            if x in (0, 3, 4, 7) or y in (8, 12, 15):
                lamp.putpixel((x, y), STEEL[3] if y != 8 else STEEL[4])
    save(lamp, "stairwell_lamp")
    for name, cols in (("stairwell_lamp_bulb", ("e9d79a", "f7e9b4", "fff6d6")), ("stairwell_lamp_bulb_off", ("6b675a", "7c786a", "8e8a7b"))):
        bulb = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        c = [hexc(v) for v in cols]
        for x in range(4):
            for y in range(4):
                bulb.putpixel((x, y), c[1])
        bulb.putpixel((1, 1), c[2]); bulb.putpixel((1, 2), c[2]); bulb.putpixel((3, 3), c[0]); bulb.putpixel((0, 3), c[0])
        save(bulb, name)

    # drywall broken open: the faces inside the crack
    rng = random.Random(6)
    gyp = Image.new("RGBA", (16, 16), GYPSUM[3])
    clumps(gyp, rng, GYPSUM[2], 26)
    clumps(gyp, rng, GYPSUM[4], 10)
    clumps(gyp, rng, GYPSUM[1], 10, sizes=(1, 2))
    # the middle of the wall's thickness is in shadow-dark paper backing and the stud cavity: a darker band
    for y in range(16):
        for x in (6, 7, 8, 9):
            gyp.putpixel((x, y), GYPSUM[1] if x in (6, 9) else GYPSUM[0])
    save(gyp, "cracked_wall_inside")

    # the wallpaper around the crack: the wall's own paper, scuffed and lifted at the edges of the slit
    wp = Image.open(os.path.join(TEX, "wallpaper.png")).convert("RGBA")
    dark = hexc("a7965a")
    torn = hexc("e4d9a6")
    for half, rows in (("lower", range(16)), ("upper", range(16))):
        img = wp.copy()
        for y in rows:
            g = crack_gap(half, y)
            if g is None:
                continue
            a, b = g
            for x in (a - 1, b):
                if 0 <= x < 16:
                    img.putpixel((x, y), dark)
            if (y * 7 + a) % 5 == 0 and a - 2 >= 0:
                img.putpixel((a - 2, y), torn)
            if (y * 3 + b) % 4 == 0 and b + 1 < 16:
                img.putpixel((b + 1, y), torn)
        save(img, "cracked_wall_" + half)

    # floating papers: three sheets, ruled, edges curling, on transparency
    rng = random.Random(7)
    pap = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    sheets = [(1, 1, 7, 9), (8, 3, 14, 11), (4, 9, 11, 15)]
    for i, (x0, y0, x1, y1) in enumerate(sheets):
        for x in range(x0, x1):
            for y in range(y0, y1):
                c = PAPER[3] if rng.random() < 0.75 else PAPER[2]
                if (y - y0) % 2 == 1 and x0 < x < x1 - 1 and i != 1:
                    c = PAPER[1]
                if x in (x0, x1 - 1) or y in (y0, y1 - 1):
                    c = PAPER[2] if c != PAPER[1] else PAPER[1]
                pap.putpixel((x, y), c)
        pap.putpixel((x1 - 1, y0), (0, 0, 0, 0))
        pap.putpixel((x0, y1 - 1), PAPER[0])
    clumps(pap, rng, PAPER[0], 6, avoid=lambda x, y: pap.getpixel((x % 16, y % 16))[3] == 0)
    save(pap, "floating_papers")


# The crack through a cracked_wall, per row of each half (texture y, 0 = top): the open columns [a, b), or None.
# It runs from low in the lower block (a little under eye height) to near the top of the upper one, jagging as it goes.
CRACK = {
    "lower": {0: (6, 10), 1: (6, 10), 2: (7, 11), 3: (7, 11), 4: (7, 11), 5: (6, 10), 6: (6, 10), 7: (6, 10),
              8: (6, 9), 9: (6, 9), 10: (7, 10), 11: (7, 10), 12: (7, 9), 13: (8, 10), 14: (8, 10), 15: (8, 9)},
    "upper": {5: (8, 9), 6: (8, 10), 7: (7, 10), 8: (7, 11), 9: (6, 10), 10: (6, 10), 11: (6, 10), 12: (7, 11),
              13: (7, 11), 14: (6, 10), 15: (6, 10)},
}


def crack_gap(half, y):
    return CRACK[half].get(y)


def cracked_model(half):
    """The wall block as horizontal bands, each solid but for the gap; the slit runs straight through (z 0..16)."""
    tex = "backrooms:block/cracked_wall_" + half
    els = []
    rows = list(range(16))
    # group consecutive texture rows with the same gap into one band
    bands = []
    for y in rows:
        g = crack_gap(half, y)
        if bands and bands[-1][2] == g:
            bands[-1][1] = y
        else:
            bands.append([y, y, g])
    for y0, y1, g in bands:
        top, bottom = 16 - y0, 15 - y1  # model y
        parts = [(0, 16)] if g is None else [(0, g[0]), (g[1], 16)]
        for a, b in parts:
            if b <= a:
                continue
            faces = {
                "north": {"uv": [16 - b, y0, 16 - a, y1 + 1], "texture": "#paper", "cullface": "north"},
                "south": {"uv": [a, y0, b, y1 + 1], "texture": "#paper", "cullface": "south"},
            }
            if a == 0:
                faces["west"] = {"uv": [0, y0, 16, y1 + 1], "texture": "#paper", "cullface": "west"}
            else:
                faces["west"] = {"uv": [0, y0, 16, y1 + 1], "texture": "#inside"}
            if b == 16:
                faces["east"] = {"uv": [0, y0, 16, y1 + 1], "texture": "#paper", "cullface": "east"}
            else:
                faces["east"] = {"uv": [0, y0, 16, y1 + 1], "texture": "#inside"}
            if y0 == 0:
                faces["up"] = {"uv": [a, 0, b, 16], "texture": "#top", "cullface": "up"}
            else:
                faces["up"] = {"uv": [a, 0, b, 16], "texture": "#inside"}
            if y1 == 15:
                faces["down"] = {"uv": [a, 0, b, 16], "texture": "#top", "cullface": "down"}
            else:
                faces["down"] = {"uv": [a, 0, b, 16], "texture": "#inside"}
            els.append({"from": [a, bottom, 0], "to": [b, top, 16], "faces": faces})
    return {
        "parent": "minecraft:block/block",
        "textures": {"particle": tex, "paper": tex, "inside": "backrooms:block/cracked_wall_inside", "top": "backrooms:block/wall_top"},
        "elements": els,
    }


def rail_models():
    """Facing south = the stairs go down to +z; the rail is on the east edge (the downhill-walker's left)."""
    t = "backrooms:block/stairwell_rail"
    def box(f, to, rot=None):
        e = {"from": f, "to": to, "faces": {}}
        for d in ("north", "south", "east", "west", "up", "down"):
            if d in ("north", "south"):
                w, h = to[0] - f[0], to[1] - f[1]
            elif d in ("east", "west"):
                w, h = to[2] - f[2], to[1] - f[1]
            else:
                w, h = to[0] - f[0], to[2] - f[2]
            w, h = max(1, round(w)), max(1, round(h))
            e["faces"][d] = {"uv": [0, 2, min(16, w), min(16, 2 + h)], "texture": "#rail"}
        if rot:
            e["rotation"] = rot
        return e

    half = 8 * 2 ** 0.5  # half the rail's length across the block at 45 degrees
    slope = {
        "parent": "minecraft:block/block",
        "ambientocclusion": False,
        "textures": {"particle": t, "rail": t},
        "elements": [
            # top rail, 2 x 2, centred 14 px over the step line, tilted down to +z
            box([13.5, 13, 8 - half], [15.5, 15, 8 + half], {"angle": 45, "axis": "x", "origin": [14.5, 14, 8]}),
            # one post per step, from the tread at the block's middle up to the rail
            box([14, 0, 7.5], [15, 14, 8.5]),
        ],
    }
    flat = {
        "parent": "minecraft:block/block",
        "ambientocclusion": False,
        "textures": {"particle": t, "rail": t},
        "elements": [
            box([13.5, 13, 0], [15.5, 15, 16]),
            box([14, 0, 7.5], [15, 13, 8.5]),
        ],
    }
    return slope, flat


def lamp_model(lit):
    t = "backrooms:block/stairwell_lamp"
    b = "backrooms:block/stairwell_lamp_bulb" + ("" if lit else "_off")
    bulb_faces = {}
    for d in ("north", "south", "east", "west", "down"):
        bulb_faces[d] = {"uv": [0, 0, 3, 4] if d != "down" else [0, 0, 3, 3], "texture": "#bulb"}
    bulb = {"from": [6.5, 11, 6.5], "to": [9.5, 15, 9.5], "faces": bulb_faces}
    if lit:
        bulb["light_emission"] = 15
        bulb["shade_direction_override"] = "up"
    cage = {}
    for d in ("north", "south", "east", "west"):
        cage[d] = {"uv": [0, 9, 6, 15], "texture": "#lamp"}
    cage["down"] = {"uv": [1, 1, 7, 7], "texture": "#lamp"}
    return {
        "parent": "minecraft:block/block",
        "ambientocclusion": False,
        "textures": {"particle": t, "lamp": t, "bulb": b},
        "elements": [
            {"from": [4.5, 15, 4.5], "to": [11.5, 16, 11.5], "faces": {
                "down": {"uv": [0, 0, 7, 7], "texture": "#lamp"},
                "north": {"uv": [0, 0, 7, 1], "texture": "#lamp"}, "south": {"uv": [0, 0, 7, 1], "texture": "#lamp"},
                "east": {"uv": [0, 0, 7, 1], "texture": "#lamp"}, "west": {"uv": [0, 0, 7, 1], "texture": "#lamp"},
                "up": {"uv": [0, 0, 7, 7], "texture": "#lamp", "cullface": "up"}}},
            bulb,
            {"from": [5, 9, 5], "to": [11, 15, 11], "faces": cage},
        ],
    }


def models():
    write(os.path.join(MODELS, "stairwell_wall.json"), {"parent": "minecraft:block/cube_all", "textures": {"all": "backrooms:block/stairwell_wall"}})
    write(os.path.join(MODELS, "stairwell_wall_alt.json"), {"parent": "minecraft:block/cube_all", "textures": {"all": "backrooms:block/stairwell_wall_alt"}})
    write(os.path.join(MODELS, "stairwell_concrete.json"), {"parent": "minecraft:block/cube_all", "textures": {"all": "backrooms:block/stairwell_concrete"}})
    write(os.path.join(MODELS, "stairwell_concrete_alt.json"), {"parent": "minecraft:block/cube_all", "textures": {"all": "backrooms:block/stairwell_concrete_alt"}})
    write(os.path.join(STATES, "stairwell_wall.json"), {"variants": {"": [
        {"model": "backrooms:block/stairwell_wall", "weight": 3}, {"model": "backrooms:block/stairwell_wall_alt", "weight": 2}]}})
    write(os.path.join(STATES, "stairwell_concrete.json"), {"variants": {"": [
        {"model": "backrooms:block/stairwell_concrete", "weight": 3}, {"model": "backrooms:block/stairwell_concrete", "y": 90, "weight": 3},
        {"model": "backrooms:block/stairwell_concrete_alt", "weight": 2}, {"model": "backrooms:block/stairwell_concrete_alt", "y": 180, "weight": 2}]}})

    # stairs: vanilla's stair models with our concrete
    for name, parent in (("stairwell_stairs", "stairs"), ("stairwell_stairs_inner", "inner_stairs"), ("stairwell_stairs_outer", "outer_stairs")):
        c = "backrooms:block/stairwell_concrete"
        write(os.path.join(MODELS, name + ".json"), {"parent": "minecraft:block/" + parent, "textures": {"bottom": c, "top": c, "side": c}})
    with open(os.path.join(os.path.dirname(__file__), "stone_stairs_blockstate.json")) as f:
        stairs = json.load(f)
    text = json.dumps(stairs).replace("minecraft:block/stone_stairs", "backrooms:block/stairwell_stairs")
    write(os.path.join(STATES, "stairwell_stairs.json"), json.loads(text))

    slope, flat = rail_models()
    write(os.path.join(MODELS, "stairwell_rail_slope.json"), slope)
    write(os.path.join(MODELS, "stairwell_rail_flat.json"), flat)
    variants = {}
    for facing, y in (("south", 0), ("west", 90), ("north", 180), ("east", 270)):
        for sloped in ("true", "false"):
            v = {"model": "backrooms:block/stairwell_rail_" + ("slope" if sloped == "true" else "flat")}
            if y:
                v["y"] = y
            variants["facing=%s,sloped=%s" % (facing, sloped)] = v
    write(os.path.join(STATES, "stairwell_rail.json"), {"variants": variants})

    write(os.path.join(MODELS, "stairwell_lamp.json"), lamp_model(True))
    write(os.path.join(MODELS, "stairwell_lamp_off.json"), lamp_model(False))
    write(os.path.join(STATES, "stairwell_lamp.json"), {"variants": {
        "lit=true": {"model": "backrooms:block/stairwell_lamp"}, "lit=false": {"model": "backrooms:block/stairwell_lamp_off"}}})

    write(os.path.join(MODELS, "stairwell_dark.json"), {"textures": {"particle": "backrooms:block/stairwell_concrete"}})
    write(os.path.join(STATES, "stairwell_dark.json"), {"variants": {"": {"model": "backrooms:block/stairwell_dark"}}})

    for half in ("lower", "upper"):
        write(os.path.join(MODELS, "cracked_wall_" + half + ".json"), cracked_model(half))
    cv = {}
    for half in ("lower", "upper"):
        for axis, y in (("x", 0), ("z", 90)):
            v = {"model": "backrooms:block/cracked_wall_" + half}
            if y:
                v["y"] = y
            cv["axis=%s,half=%s" % (axis, half)] = v
    write(os.path.join(STATES, "cracked_wall.json"), {"variants": cv})

    write(os.path.join(MODELS, "floating_papers.json"), {
        "parent": "minecraft:block/block", "ambientocclusion": False,
        "textures": {"particle": "backrooms:block/floating_papers", "papers": "backrooms:block/floating_papers"},
        "elements": [{"from": [0, 0.25, 0], "to": [16, 0.25, 16], "faces": {
            "up": {"uv": [0, 0, 16, 16], "texture": "#papers"},
            "down": {"uv": [0, 16, 16, 0], "texture": "#papers"}}}]})
    write(os.path.join(STATES, "floating_papers.json"), {"variants": {"": [
        {"model": "backrooms:block/floating_papers"}, {"model": "backrooms:block/floating_papers", "y": 90},
        {"model": "backrooms:block/floating_papers", "y": 180}, {"model": "backrooms:block/floating_papers", "y": 270}]}})

    for name in ("stairwell_wall", "stairwell_concrete", "stairwell_stairs", "cracked_wall"):
        model = {"stairwell_stairs": "stairwell_stairs", "cracked_wall": "cracked_wall_lower"}.get(name, name)
        write(os.path.join(ITEMS, name + ".json"), {"model": {"type": "minecraft:model", "model": "backrooms:block/" + model}})
    write(os.path.join(ITEMS, "stairwell_rail.json"), {"model": {"type": "minecraft:model", "model": "backrooms:block/stairwell_rail_flat"}})
    write(os.path.join(ITEMS, "stairwell_lamp.json"), {"model": {"type": "minecraft:model", "model": "backrooms:block/stairwell_lamp"}})


BRASS = [hexc(c) for c in ("6e5222", "8c6a2c", "a9843c", "c49d4e", "dbb868")]
SHADE = [hexc(c) for c in ("cdb57c", "dcc48a", "e8d39b", "f2e1ad", "fbedc4")]


def desk_lamp():
    """A table lamp: brass base and stem, a fabric drum shade lit from inside. One sheet: rows 0-3 brass, 4-15 shade."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    rng = random.Random(8)
    for x in range(16):
        for y in range(0, 4):
            img.putpixel((x, y), BRASS[2] if rng.random() < 0.7 else BRASS[1])
        img.putpixel((x, 0), BRASS[3])
        img.putpixel((x, 3), BRASS[0])
    for x in range(1, 16, 4):
        img.putpixel((x, 1), BRASS[4])
    # the shade: fabric with faint vertical weave, a seam, darker rims top and bottom
    for x in range(16):
        for y in range(4, 16):
            c = SHADE[2] if rng.random() < 0.7 else (SHADE[3] if x % 2 else SHADE[1])
            if y in (4, 15):
                c = SHADE[0]
            elif y in (5, 14):
                c = SHADE[1]
            img.putpixel((x, y), c)
    for y in range(6, 14):
        img.putpixel((11, y), SHADE[1])
    # the hot middle seen from below (bulb glare through the opening)
    for x in range(5, 11):
        for y in range(8, 12):
            img.putpixel((x, y), SHADE[4])
    save(img, "desk_lamp")


def desk_lamp_model():
    t = "backrooms:block/desk_lamp"

    def brass(f, to):
        e = {"from": f, "to": to, "faces": {}}
        for d in ("north", "south", "east", "west", "up", "down"):
            w = (to[0] - f[0]) if d in ("north", "south", "up", "down") else (to[2] - f[2])
            h = (to[1] - f[1]) if d in ("north", "south", "east", "west") else (to[2] - f[2])
            e["faces"][d] = {"uv": [0, 0, w, min(4, h)], "texture": "#lamp"}
        return e
    shade_faces = {d: {"uv": [0, 4, 8, 10], "texture": "#lamp"} for d in ("north", "south", "east", "west")}
    shade_faces["down"] = {"uv": [4, 6, 12, 14], "texture": "#lamp"}
    shade_faces["up"] = {"uv": [0, 6, 8, 14], "texture": "#lamp"}
    return {"parent": "minecraft:block/block", "ambientocclusion": False, "textures": {"particle": t, "lamp": t}, "elements": [
        brass([5.5, 0, 5.5], [10.5, 1, 10.5]),       # base
        brass([7.5, 1, 7.5], [8.5, 8, 8.5]),         # stem
        {"from": [4, 7, 4], "to": [12, 13, 12], "faces": shade_faces, "light_emission": 12, "shade_direction_override": "up"},
    ]}


def desk_lamp_files():
    desk_lamp()
    write(os.path.join(MODELS, "desk_lamp.json"), desk_lamp_model())
    v = {}
    for facing, y in (("south", 0), ("west", 90), ("north", 180), ("east", 270)):
        e = {"model": "backrooms:block/desk_lamp"}
        if y:
            e["y"] = y
        v["facing=" + facing] = e
    write(os.path.join(STATES, "desk_lamp.json"), {"variants": v})
    write(os.path.join(ITEMS, "desk_lamp.json"), {"model": {"type": "minecraft:model", "model": "backrooms:block/desk_lamp"}})


if __name__ == "__main__":
    textures()
    models()
    desk_lamp_files()
