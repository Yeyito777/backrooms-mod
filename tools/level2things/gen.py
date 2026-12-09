#!/usr/bin/env python3
"""Level 2 things (the things lane): textures, models, blockstates, item definitions and the two wearables' equipment
layers. python3 tools/level2things/gen.py   (then `cube check`; renders with cube scenes, see THINGS.md).

Palettes come from tools/level2blocks/gen.py (concrete floor, iron, rust, the line paints) so the new things share the
tunnels' look. Item sprites are 16x16 from character grids with a same-hue dark outline and light from the top left.
"""
import json, os, random
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../src/main/resources/assets/backrooms")
TEX = os.path.join(ROOT, "textures/block/level2")
ITEMTEX = os.path.join(ROOT, "textures/item")
EQTEX = os.path.join(ROOT, "textures/entity/equipment/humanoid")
MOD = os.path.join(ROOT, "models/block/level2")
IMOD = os.path.join(ROOT, "models/item")
BS = os.path.join(ROOT, "blockstates")
ITEMS = os.path.join(ROOT, "items")
EQ = os.path.join(ROOT, "equipment")
for d in (TEX, ITEMTEX, EQTEX, MOD, IMOD, BS, ITEMS, EQ):
    os.makedirs(d, exist_ok=True)
NS = "backrooms:block/level2/"
SIDES = ["north", "south", "east", "west", "up", "down"]
LINES = ["red", "yellow", "blue"]

FLOOR = ["#575753", "#5f5f5b", "#686864", "#71716c"]
IRON = ["#2b2c2e", "#333437", "#3c3d40", "#45474a", "#505256"]
RUST = ["#4a3326", "#5b3f2c", "#6d4b33"]
PAINTS = {
    "red": ["#5e211b", "#73291f", "#8a3326", "#a03f2e", "#b45040"],
    "yellow": ["#6e5518", "#87691e", "#a08025", "#b8962d", "#cdab3e"],
    "blue": ["#1f344f", "#28425f", "#315272", "#3b6287", "#4a759c"],
}


def hexc(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def write(path, d):
    with open(path, "w") as f:
        json.dump(d, f, indent=1)
        f.write("\n")


def save(img, name):
    img.save(os.path.join(TEX, name + ".png"))


def model(name, m):
    write(os.path.join(MOD, name + ".json"), m)


def blockstate(name, bs):
    write(os.path.join(BS, name + ".json"), bs)


def block_item(name, model_id):
    write(os.path.join(ITEMS, name + ".json"), {"model": {"type": "minecraft:model", "model": model_id}})


def blotches(rng, ramp, weights, size=16, blob=0.55):
    idx = [[rng.choices(range(len(ramp)), weights)[0] for _ in range(size)] for _ in range(size)]
    for _ in range(2):
        nxt = [[0] * size for _ in range(size)]
        for y in range(size):
            for x in range(size):
                nxt[y][x] = idx[(y + rng.choice((-1, 0, 1))) % size][(x + rng.choice((-1, 0, 1))) % size] if rng.random() < blob else idx[y][x]
        idx = nxt
    img = Image.new("RGBA", (size, size))
    for y in range(size):
        for x in range(size):
            img.putpixel((x, y), hexc(ramp[idx[y][x]]))
    return img


def el(f, t, tex, faces=SIDES, **kw):
    """An element with every face on texture #tex (uv from position, the game's default)."""
    e = {"from": f, "to": t, "faces": {k: {"texture": "#" + tex} for k in faces}}
    e.update(kw)
    return e


def blk(name, textures, elements, parent="minecraft:block/block"):
    t = dict(textures)
    t.setdefault("particle", list(textures.values())[0])
    model(name, {"parent": parent, "textures": t, "elements": elements})


def facing_variants(name, model_of, props=()):
    """Variants over facing (models face north) x extra props: model_of(dict) -> model name."""
    import itertools
    rot = {"north": 0, "east": 90, "south": 180, "west": 270}
    out = {}
    keys = [p for p, _ in props]
    for d, r in rot.items():
        for combo in itertools.product(*[v for _, v in props]):
            vals = dict(zip(keys, combo))
            k = ",".join([f"facing={d}"] + [f"{a}={b}" for a, b in vals.items()])
            v = {"model": NS + model_of(vals)}
            if r:
                v["y"] = r
            out[k] = v
    blockstate(name, {"variants": out})


# ---------------------------------------------------------------- textures
def floor_base(seed):
    return blotches(random.Random(seed), FLOOR, [2, 5, 4, 1])


def puddle_tex(seed):
    """Concrete darkened where it's wet, one or two pixels of glint, no spray of highlights."""
    rng = random.Random(seed)
    img = floor_base(seed)
    cx, cy = rng.uniform(6, 10), rng.uniform(6, 10)
    rx, ry = rng.uniform(4.5, 6.5), rng.uniform(3.5, 5.5)
    wet = ["#3d3f3f", "#434545", "#494b4b"]
    for y in range(16):
        for x in range(16):
            d = ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2
            if d < 1 + rng.uniform(-0.15, 0.15):
                img.putpixel((x, y), hexc(wet[0] if d < 0.45 else wet[1] if d < 0.8 else wet[2]))
    img.putpixel((int(cx) - 1, int(cy) - 1), hexc("#6f7575"))
    if rng.random() < 0.6:
        img.putpixel((int(cx) + 1, int(cy) - 2), hexc("#5d6262"))
    return img


def soot_tex(seed):
    """A smudge of soot fallen from a vent: dark in the middle, thinning out unevenly, the concrete showing through."""
    rng = random.Random(seed)
    img = floor_base(seed)
    soot = ["#2c2c2b", "#353533", "#3f3f3d", "#4a4a48"]
    cx, cy = rng.uniform(6.5, 9.5), rng.uniform(6.5, 9.5)
    # low-frequency lumps so the edge wanders: a few offset circles summed
    lumps = [(rng.uniform(3, 13), rng.uniform(3, 13), rng.uniform(2.5, 4.5)) for _ in range(4)]
    for y in range(16):
        for x in range(16):
            d = (((x - cx) ** 2 + (y - cy) ** 2) ** 0.5) / 6.5
            d -= 0.35 * max(0.0, max(1 - (((x - lx) ** 2 + (y - ly) ** 2) ** 0.5) / lr for lx, ly, lr in lumps))
            d += rng.uniform(-0.12, 0.12)
            if d < 1:
                img.putpixel((x, y), hexc(soot[0 if d < 0.35 else 1 if d < 0.6 else 2 if d < 0.82 else 3]))
    return img


def drain_tex():
    img = floor_base(60)
    ring = ["#2f3133", "#3a3c3f", "#46484b"]
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if 5.2 <= d < 6.4:
                img.putpixel((x, y), hexc(ring[2] if (x + y) % 5 else ring[1]))
            elif d < 5.2:
                slot = (x % 3 == 1) and 2 <= y <= 13
                img.putpixel((x, y), hexc("#121314" if slot else ring[1] if d < 4.5 else ring[0]))
    return img


def plate_tex(bolted, seed=61):
    """The hatch: a chequer-plate square with a lifting slot, four bolts at the corners while bolted."""
    rng = random.Random(seed)
    img = blotches(rng, IRON[2:], [3, 5, 2], blob=0.7)
    for y in range(16):
        for x in range(16):
            if x in (0, 15) or y in (0, 15):
                img.putpixel((x, y), hexc(IRON[1]))
            elif (x + y * 3) % 6 == 0 and 2 <= x <= 13 and 2 <= y <= 13:
                img.putpixel((x, y), hexc("#5c5f63"))
    for x in range(6, 10):
        img.putpixel((x, 7), hexc("#16171a"))
        img.putpixel((x, 8), hexc("#1d1e21"))
    if bolted:
        for bx, by in ((2, 2), (13, 2), (2, 13), (13, 13)):
            img.putpixel((bx, by), hexc("#6e7175"))
            img.putpixel((bx - 1, by), hexc("#3a3b3e"))
            img.putpixel((bx, by + 1), hexc("#3a3b3e"))
    else:
        for bx, by in ((2, 2), (13, 2), (2, 13), (13, 13)):
            img.putpixel((bx, by), hexc("#141516"))
    return img


def frame_tex():
    rng = random.Random(62)
    img = blotches(rng, IRON[1:4], [3, 5, 2], blob=0.7)
    for i in range(16):
        img.putpixel((i, 0), hexc(IRON[4]))
    return img


def mesh_tex():
    """Steel mesh over a dark crib with tools hanging on a board behind it."""
    img = Image.new("RGBA", (16, 16), hexc("#1c1c1d"))
    tools = [((3, 3), (3, 10), "#8c3a2c"), ((7, 2), (7, 9), "#6f7276"), ((11, 4), (11, 11), "#a08025")]
    for (x0, y0), (x1, y1), c in tools:
        for y in range(y0, y1 + 1):
            img.putpixel((x0, y), hexc(c))
        img.putpixel((x0 - 1, y0), hexc(c))
        img.putpixel((x0 + 1, y0), hexc(c))
    for y in range(16):
        for x in range(16):
            if x % 3 == 0 or y % 3 == 0:
                img.putpixel((x, y), hexc("#5a5d61" if (x + y) % 2 else "#4c4f53"))
            if x in (0, 15) or y in (0, 15):
                img.putpixel((x, y), hexc(IRON[3]))
    return img


def pump_tex():
    rng = random.Random(63)
    img = blotches(rng, ["#7a1f18", "#8f2a1f", "#a53527", "#b9442f"], [2, 5, 4, 1], blob=0.7)
    for _ in range(6):
        img.putpixel((rng.randrange(16), rng.randrange(16)), hexc(rng.choice(RUST)))
    return img


def rubber_tex():
    rng = random.Random(64)
    return blotches(rng, ["#18191a", "#1f2022", "#26282a"], [3, 5, 2], blob=0.6)


def steel_tex(seed, light=False):
    rng = random.Random(seed)
    ramp = ["#6f7276", "#7d8084", "#8c8f93", "#9a9da1"] if light else IRON[1:]
    return blotches(rng, ramp, [2, 5, 4, 1], blob=0.7)


def junction_tex():
    img = steel_tex(65)
    img2 = Image.new("RGBA", (16, 16))
    grey = ["#5a5d5f", "#64676a", "#6e7174", "#787b7e"]
    rng = random.Random(65)
    for y in range(16):
        for x in range(16):
            img2.putpixel((x, y), hexc(grey[rng.choices(range(4), [1, 5, 4, 1])[0]]))
    for y in range(16):  # door seam, hinges, a small yellow warning plate
        img2.putpixel((1, y), hexc("#47494b"))
    for y in (3, 4, 11, 12):
        img2.putpixel((0, y), hexc("#2f3133"))
    for y in range(5, 8):
        for x in range(6, 11):
            img2.putpixel((x, y), hexc("#c9a42f" if (x + y) % 4 else "#1d1e20"))
    img2.putpixel((13, 9), hexc("#2a2b2d"))
    return img2


def rag_tex():
    rng = random.Random(66)
    img = blotches(rng, ["#6f6656", "#7f7563", "#8f8571", "#a09682"], [2, 5, 4, 2], blob=0.6)
    for _ in range(10):
        img.putpixel((rng.randrange(16), rng.randrange(16)), hexc(rng.choice(["#3f3a32", "#4d4439"])))
    return img


def chrome_tex():
    rng = random.Random(67)
    return blotches(rng, ["#8d9194", "#9da1a4", "#aeb2b5", "#bfc3c6"], [2, 5, 4, 1], blob=0.7)


def nozzle_tex():
    img = chrome_tex()
    for y in range(4, 12):
        for x in range(4, 12):
            if (x + y) % 2 == 0:
                img.putpixel((x, y), hexc("#3d4042"))
    return img


def oldpipe_tex():
    rng = random.Random(68)
    img = blotches(rng, ["#4a3a30", "#584436", "#5b5e62", "#676a6e"], [3, 3, 4, 2], blob=0.75)
    return img


save(puddle_tex(70), "puddle_a")
save(puddle_tex(71), "puddle_b")
save(soot_tex(72), "soot_a")
save(soot_tex(73), "soot_b")
save(drain_tex(), "drain_grate")
save(plate_tex(True), "hatch_bolted")
save(plate_tex(False), "hatch_loose")
save(frame_tex(), "hatch_frame")
save(mesh_tex(), "crib_mesh")
save(steel_tex(74), "crib_frame")
save(pump_tex(), "pump_red")
save(rubber_tex(), "rubber")
save(steel_tex(75, True), "steel_light")
save(junction_tex(), "junction_front")
save(rag_tex(), "rag")
save(chrome_tex(), "chrome")
save(nozzle_tex(), "shower_nozzle")
save(oldpipe_tex(), "old_pipe")

# ---------------------------------------------------------------- floor blocks (full cubes; top is the detail)
for name, tops in (("tunnel_puddle", ["puddle_a", "puddle_b"]), ("tunnel_soot", ["soot_a", "soot_b"]), ("drain_grate", ["drain_grate"])):
    vs = []
    for t in tops:
        blk(name + "_" + t if len(tops) > 1 else name, {"particle": NS + "tunnel_floor", "top": NS + t, "side": NS + "tunnel_floor"},
            [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": {
                "up": {"texture": "#top", "cullface": "up"}, "down": {"texture": "#side", "cullface": "down"},
                **{d: {"texture": "#side", "cullface": d} for d in ("north", "south", "east", "west")}}}])
        mname = name + "_" + t if len(tops) > 1 else name
        for r in (0, 90, 180, 270) if name != "drain_grate" else (0,):
            v = {"model": NS + mname}
            if r:
                v["y"] = r
            vs.append(v)
    blockstate(name, {"variants": {"": vs}})
    block_item(name, NS + (name + "_" + tops[0] if len(tops) > 1 else name))

# ---------------------------------------------------------------- gate valve (in a line's ceiling pipe, along x)
bs = {"variants": {}}
for c in LINES:
    tex = {"particle": NS + "valve_" + c, "p": NS + "pipe_" + c, "v": NS + "valve_" + c, "c": NS + "pipe_collar", "i": NS + "crib_frame"}
    blk(f"gate_valve_{c}", tex, [
        el([0, 5, 5], [16, 11, 11], "p"),
        el([3.5, 4, 4], [4.5, 12, 12], "c"), el([11.5, 4, 4], [12.5, 12, 12], "c"),
        el([4.5, 3, 4.5], [11.5, 12.5, 11.5], "v"),            # the body
        el([5.5, 1.5, 5.5], [10.5, 3, 10.5], "c"),             # bonnet flange
        el([6.5, 0.5, 6.5], [9.5, 1.5, 9.5], "i"),             # gland
        el([7.25, 0, 7.25], [8.75, 0.5, 8.75], "c"),           # the bare square stem
    ])
    for axis, y in (("x", 0), ("z", 90)):
        v = {"model": NS + f"gate_valve_{c}"}
        if y:
            v["y"] = y
        bs["variants"][f"axis={axis},colour={c}"] = v
blockstate("gate_valve", bs)
block_item("gate_valve", NS + "gate_valve_red")

# ---------------------------------------------------------------- relief valve (on a wall, facing north: wall at z 16)
for c in LINES:
    tex = {"particle": NS + "valve_" + c, "p": NS + "pipe_" + c, "v": NS + "valve_" + c, "c": NS + "pipe_collar", "i": NS + "crib_frame",
           "s": NS + "steel_light"}
    blk(f"relief_valve_{c}", tex, [
        el([6.5, 9, 12], [9.5, 12, 16], "p"),                  # the tee into the wall
        el([5.5, 4, 9], [10.5, 13, 14], "v"),                  # the valve body
        el([6, 13, 9.5], [10, 15.5, 13.5], "i"),               # spring bonnet
        el([7.5, 15.5, 11], [8.5, 16, 12], "s"),               # spindle cap
        el([7.5, 14.5, 4], [8.5, 15.5, 11], "s"),              # the lever
        el([7, 13.5, 3.5], [9, 15.5, 4.5], "i"),               # its grip
        el([6, 0, 9.5], [10, 4, 13.5], "i"),                   # discharge horn, down
        el([5.5, 0, 9], [10.5, 1, 14], "c"),
    ])
facing_variants("relief_valve", lambda v: f"relief_valve_{v['colour']}", [("colour", LINES), ("weeping", ["true", "false"])])
block_item("relief_valve", NS + "relief_valve_red")

# ---------------------------------------------------------------- sump pump (facing north: hose out the back, south)
tex = {"particle": NS + "pump_red", "r": NS + "pump_red", "i": NS + "crib_frame", "b": NS + "rubber", "s": NS + "steel_light"}
blk("sump_pump", tex, [
    el([2, 0, 3], [14, 1.5, 4.5], "i"), el([2, 0, 11.5], [14, 1.5, 13], "i"),      # skid rails
    el([2, 1.5, 4], [9, 8, 12], "r"),                                               # engine
    el([3, 8, 5], [8, 11, 11], "r"),                                                # fuel tank
    el([5, 11, 7], [6.5, 12, 8.5], "i"),                                            # filler cap
    el([9, 1.5, 5], [14, 7, 11], "i"),                                              # pump housing
    el([10.5, 7, 6.5], [12.5, 8, 9.5], "s"),
    el([1, 5, 6.5], [2, 6.5, 9.5], "b"),                                            # the cord's grip
    el([10.5, 2, 11], [12.5, 4, 16], "b"),                                          # suction hose
    el([12.5, 4.5, 2], [14, 6, 5], "b"),                                            # outlet hose stub
])
facing_variants("sump_pump", lambda v: "sump_pump", [("powered", ["true", "false"])])
block_item("sump_pump", NS + "sump_pump")

# ---------------------------------------------------------------- floor hatch (a full floor block; open = frame only)
for name, top in (("floor_hatch_bolted", "hatch_bolted"), ("floor_hatch_loose", "hatch_loose")):
    blk(name, {"particle": NS + "tunnel_floor", "top": NS + top, "side": NS + "tunnel_floor"},
        [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": {"up": {"texture": "#top", "cullface": "up"}, "down": {"texture": "#side", "cullface": "down"},
                                                          **{d: {"texture": "#side", "cullface": d} for d in ("north", "south", "east", "west")}}}])
f = {"particle": NS + "hatch_frame", "f": NS + "hatch_frame", "side": NS + "tunnel_floor"}
blk("floor_hatch_open", f, [
    el([0, 0, 0], [16, 16, 2], "f"), el([0, 0, 14], [16, 16, 16], "f"),
    el([0, 0, 2], [2, 16, 14], "f"), el([14, 0, 2], [16, 16, 14], "f"),
])
facing_variants("floor_hatch", lambda v: "floor_hatch_open" if v["open"] == "true" else "floor_hatch_bolted" if v["bolted"] == "true" else "floor_hatch_loose",
                [("bolted", ["true", "false"]), ("open", ["true", "false"])])
block_item("floor_hatch", NS + "floor_hatch_bolted")

# ---------------------------------------------------------------- tool crib (facing north: back at z 16)
tex = {"particle": NS + "crib_frame", "m": NS + "crib_mesh", "f": NS + "crib_frame", "s": NS + "steel_light"}
crib = [
    {"from": [1, 0, 3], "to": [15, 16, 16], "faces": {"north": {"texture": "#m"}, "south": {"texture": "#f"}, "east": {"texture": "#f"},
                                                     "west": {"texture": "#f"}, "up": {"texture": "#f"}, "down": {"texture": "#f"}}},
    el([0.5, 0, 2.5], [1.5, 16, 4], "f"), el([14.5, 0, 2.5], [15.5, 16, 4], "f"),
]
blk("tool_crib_bolted", tex, crib + [el([12, 7, 1.5], [15, 9, 3], "s"), el([12.5, 6.5, 1], [13.5, 9.5, 1.5], "f")])
blk("tool_crib_open", tex, crib + [el([14, 7, 2], [15, 9, 3], "f")])
facing_variants("tool_crib", lambda v: "tool_crib_bolted" if v["bolted"] == "true" else "tool_crib_open", [("bolted", ["true", "false"])])
block_item("tool_crib", NS + "tool_crib_bolted")

# ---------------------------------------------------------------- shower (on the wall at z 16, head out to the north)
tex = {"particle": NS + "chrome", "c": NS + "chrome", "n": NS + "shower_nozzle", "i": NS + "crib_frame"}
blk("shower", tex, [
    el([6.5, 10, 14], [9.5, 13, 16], "i"),                  # wall flange
    el([7.25, 11, 6], [8.75, 12.5, 14], "c"),               # arm
    el([7.25, 9.5, 5.5], [8.75, 12.5, 7], "c"),             # elbow down
    {"from": [5, 8, 3], "to": [11, 9.5, 9], "faces": {"down": {"texture": "#n"}, "up": {"texture": "#c"}, "north": {"texture": "#c"},
                                                     "south": {"texture": "#c"}, "east": {"texture": "#c"}, "west": {"texture": "#c"}}},
    el([10.25, 4, 12], [10.75, 11, 12.5], "i"),             # the pull chain
    el([9.75, 3, 11.5], [11.25, 4, 13], "c"),
])
facing_variants("shower", lambda v: "shower", [("running", [str(i) for i in range(41)])])
block_item("shower", NS + "shower")

# ---------------------------------------------------------------- junction box (back at z 16)
tex = {"particle": NS + "junction_front", "j": NS + "junction_front", "s": NS + "crib_frame"}
blk("junction_box", tex, [
    {"from": [3, 3, 12], "to": [13, 14, 16], "faces": {"north": {"texture": "#j"}, **{d: {"texture": "#s"} for d in ("south", "east", "west", "up", "down")}}},
    el([7, 14, 13], [9, 16, 15], "s"),
    el([7, 1, 13], [9, 3, 15], "s"),
])
facing_variants("junction_box", lambda v: "junction_box")
block_item("junction_box", NS + "junction_box")

# ---------------------------------------------------------------- fallen pipe (two parts along facing; north = along z)
tex = {"particle": NS + "old_pipe", "p": NS + "old_pipe", "c": NS + "pipe_collar"}
blk("fallen_pipe_0", tex, [el([4.5, 0, 0], [11.5, 6, 16], "p"), el([3.5, 0, 0.5], [12.5, 7, 2], "c")])
blk("fallen_pipe_1", tex, [el([4.5, 0, 0], [11.5, 6, 16], "p"), el([4, 0, 7], [12, 6.5, 8.5], "c")])
facing_variants("fallen_pipe", lambda v: "fallen_pipe_" + str(int(v["part"]) % 2), [("part", ["0", "1", "2", "3"])])
block_item("fallen_pipe", NS + "fallen_pipe_0")

# ---------------------------------------------------------------- rag pile
tex = {"particle": NS + "rag", "r": NS + "rag"}
blk("rag_pile", tex, [el([2, 0, 3], [13, 1.5, 13], "r"), el([4, 1.5, 5], [10, 3, 10], "r"), el([9, 0, 2], [14, 2, 6], "r")])
facing_variants("rag_pile", lambda v: "rag_pile", [("part", ["0", "1", "2", "3"])])
block_item("rag_pile", NS + "rag_pile")


# ---------------------------------------------------------------- item sprites
def sprite(name, rows, pal):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != "." and ch != " ":
                img.putpixel((x, y), hexc(pal[ch]))
    img.save(os.path.join(ITEMTEX, name + ".png"))


def flat_item(name, tex=None, handheld=False):
    write(os.path.join(IMOD, (tex or name) + ".json"), {"parent": "minecraft:item/handheld" if handheld else "minecraft:item/generated",
                                                       "textures": {"layer0": f"backrooms:item/{tex or name}"}})


def item_def(name, model_id):
    write(os.path.join(ITEMS, name + ".json"), {"model": {"type": "minecraft:model", "model": model_id}})


IRONPAL = {"o": "#1d1e20", "d": "#3c3e41", "m": "#5d6064", "l": "#8a8d91", "h": "#b9bcbf"}
sprite("pipe_wrench", [
    "................",
    ".........ooo....",
    "........omhlo...",
    ".......omllmo...",
    "......omldooo...",
    "......omdo......",
    ".....omdmo......",
    "....omdmlo......",
    "...orrmo.o......",
    "..orRro.........",
    ".orRro..........",
    "orRro...........",
    "oRro............",
    "oro.............",
    ".o..............",
    "................"], {**IRONPAL, "r": "#44464a", "R": "#74777b"})   # all iron, the handle too (the plumber's wrench is the red one)
flat_item("pipe_wrench", handheld=True)
item_def("pipe_wrench", "backrooms:item/pipe_wrench")

RAGPAL = {"o": "#3f392f", "d": "#6f6656", "m": "#8f8571", "l": "#a89e89", "s": "#4d4439"}
sprite("rag", [
    "................",
    "................",
    "....oooo........",
    "...ollmmoo......",
    "..olmmmmmmoo....",
    "..olmmsmmmmmo...",
    ".olmmmmmdmmmmo..",
    ".ommmmmmmmsmmo..",
    ".odmmdmmmmmmdo..",
    "..odmmmmsmmmdo..",
    "..oddmmmmmmdo...",
    "...oodddmmdo....",
    ".....ooodddo....",
    "........ooo.....",
    "................",
    "................"], RAGPAL)
flat_item("rag")
item_def("rag", "backrooms:item/rag")
WETPAL = {"o": "#2a2d2e", "d": "#4a4d4a", "m": "#5e615c", "l": "#757a74", "s": "#3b3e3c", "w": "#8fa3ad", "b": "#5f7884"}
sprite("wet_rag", [
    "................",
    "................",
    "....oooo........",
    "...ollmmoo......",
    "..olmwmmmmoo....",
    "..olmmsmmmmmo...",
    ".olmmmmmdmmmmo..",
    ".ommmmmmmmsmmo..",
    ".odmmdmmmmmmdo..",
    "..odmmmmsmmmdo..",
    "..oddmmmmmmdo...",
    "...oodddmmdo....",
    ".....ooodddo....",
    "........ob......",
    "........b.......",
    "................"], WETPAL)
flat_item("wet_rag")
item_def("wet_rag", "backrooms:item/wet_rag")
TAPEPAL = {"o": "#6e706c", "d": "#b2b3af", "m": "#d2d3cf", "l": "#ecede9", "h": "#ffffff", "c": "#3a3b3d"}
sprite("plumbers_tape", [
    "................",
    "................",
    "................",
    ".....oooooo.....",
    "....olllmmmo....",
    "...olhllmmmdo...",
    "...olloooomdo...",
    "...olocccomdo...",
    "...omocccomdo...",
    "...ommoooomdo...",
    "...ommmmmmddo...",
    "....odmmmddoooo.",
    ".....oooooolmmo.",
    "...........oooo.",
    "................",
    "................"], TAPEPAL)
flat_item("plumbers_tape")
item_def("plumbers_tape", "backrooms:item/plumbers_tape")

# pressure gauge: a brass-rimmed dial on a hose; the needle at five angles (0 empty .. 4 full)
GAUGE = [
    "................",
    "....oooooo......",
    "...obbbbbbo.....",
    "..obwwwwwwbo....",
    ".obwwwwwwwwbo...",
    ".obwwwwwwwwbo...",
    ".obwwwwwwwwbo...",
    ".obwwwkwwwwbo...",
    ".obwwwwwwwwbo...",
    ".obwrwwwwwwbo...",
    "..obwwwwwwbo....",
    "...obbbbbbo.....",
    "....oooddo......",
    "......oddo.ooo..",
    ".......oddoggo..",
    "........oooooo.."]
NEEDLES = [[(4, 9), (5, 8)], [(4, 7), (5, 7)], [(6, 4), (6, 5)], [(8, 4), (7, 5)], [(9, 8), (8, 7)]]
GPAL = {"o": "#2b2416", "b": "#a8822e", "w": "#e4e0d2", "k": "#1d1e20", "r": "#b33a2a", "d": "#3c3e41", "g": "#222324", "n": "#1d1e20"}
for i, pts in enumerate(NEEDLES):
    rows = [list(r) for r in GAUGE]
    for x, y in pts:
        rows[y][x] = "n"
    sprite(f"pressure_gauge_{i}", ["".join(r) for r in rows], GPAL)
    flat_item(f"pressure_gauge_{i}")
item_def_g = {"model": {"type": "minecraft:range_dispatch", "property": "minecraft:custom_model_data", "index": 0,
                        "fallback": {"type": "minecraft:model", "model": "backrooms:item/pressure_gauge_0"},
                        "entries": [{"threshold": i - 0.5, "model": {"type": "minecraft:model", "model": f"backrooms:item/pressure_gauge_{i}"}}
                                    for i in range(1, 5)]}}
write(os.path.join(ITEMS, "pressure_gauge.json"), item_def_g)

SUITPAL = {"o": "#4d5054", "d": "#8a8e92", "m": "#aeb2b6", "l": "#cfd3d6", "h": "#eef1f3", "k": "#2e3033"}
sprite("heat_suit", [
    "................",
    "....oo....oo....",
    "...ollo..oddo...",
    "..olllooooddmo..",
    ".ollhllkklmmmdo.",
    ".olhllmkkmmmddo.",
    ".ollllmkkmmmddo.",
    "..oolllmkmmddo..",
    "....ollmkmmdo...",
    "....ollmkmmdo...",
    "....olllmmmdo...",
    "....ollmmmmdo...",
    "....olmmmmddo...",
    "....olmmmmddo...",
    "....oooooooo....",
    "................"], SUITPAL)
flat_item("heat_suit")
item_def("heat_suit", "backrooms:item/heat_suit")
MASKPAL = {"o": "#0f1011", "d": "#1f2022", "m": "#2c2e31", "l": "#3e4144", "g": "#6f8f8a", "h": "#b5d0cb", "s": "#7d8084", "y": "#a08025"}
sprite("steam_mask", [
    "................",
    ".....oooooo.....",
    "....ollmmmdo....",
    "...olmmmmmmdo...",
    "..olmoooooomdo..",
    "..olohhgggomdo..",
    "..omoghggggodo..",
    "..omogggggodo...",
    "..omooooooomdo..",
    "..odmmmssmmmdo..",
    "...odmsyysmdo...",
    "....odsyysdo....",
    ".....ossssoo....",
    "......oooo......",
    "................",
    "................"], MASKPAL)
flat_item("steam_mask")
item_def("steam_mask", "backrooms:item/steam_mask")
HPAL = {"o": "#2a0f0c", "d": "#5e211b", "m": "#8a3326", "l": "#b45040", "h": "#d06a55", "s": "#5d6064", "k": "#1d1e20"}
sprite("portable_valve_handle", [
    "................",
    ".....oooooo.....",
    "...oolllmmmoo...",
    "..olloooooommo..",
    "..olo..md..omo..",
    ".olo...md...odo.",
    ".olo..oooo..odo.",
    ".ommmmoskommmdo.",
    ".ommmmokkommddo.",
    ".omo..oooo..odo.",
    ".omo...md...odo.",
    "..omo..md..odo..",
    "..ommoooooodo...",
    "...oommmdddo....",
    ".....oooooo.....",
    "................"], HPAL)
flat_item("portable_valve_handle")
item_def("portable_valve_handle", "backrooms:item/portable_valve_handle")
KPAL = {"o": "#3a2a0c", "d": "#7a5a1c", "m": "#a8822e", "l": "#cfa94a", "h": "#ecd27c"}
sprite("master_valve_key", [
    "................",
    "..oooooooo......",
    ".ohllllmmdo.....",
    ".olmoooooddo....",
    "..oo.olmo.oo....",
    ".....olmo.......",
    ".....olmo.......",
    ".....olmo.......",
    ".....olmo.......",
    ".....olmo.......",
    ".....olmo.......",
    "....ollmdo......",
    "....olooddo.....",
    "....olo.odo.....",
    "....ooo.ooo.....",
    "................"], KPAL)
flat_item("master_valve_key", handheld=True)
item_def("master_valve_key", "backrooms:item/master_valve_key")


# ---------------------------------------------------------------- equipment layers (worn on the player)
def humanoid(name, regions, ramp, seed):
    rng = random.Random(seed)
    img = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
    for (x0, y0, x1, y1) in regions:
        for y in range(y0, y1):
            for x in range(x0, x1):
                img.putpixel((x, y), hexc(ramp[rng.choices(range(len(ramp)), [1, 4, 5, 2])[0]]))
    return img


# the heat suit: body (16,16)-(40,32) and arms (40,16)-(56,32), aluminised, a dark zip down the front
suit = humanoid("heat_suit", [(16, 16, 40, 32), (40, 16, 56, 32)], ["#7d8185", "#9a9ea2", "#b4b8bc", "#cdd1d4"], 90)
for y in range(20, 32):
    suit.putpixel((24, y), hexc("#3a3c3f"))
for x in range(20, 28):
    suit.putpixel((x, 26), hexc("#6d7175"))
suit.save(os.path.join(EQTEX, "heat_suit.png"))
# the steam mask: a rubber hood over the head (0,0)-(32,16), the front face (8,8)-(16,16) a visor and filter
mask = humanoid("steam_mask", [(0, 0, 32, 16)], ["#151617", "#1d1e20", "#26282a", "#303235"], 91)
for y in range(9, 12):
    for x in range(9, 15):
        mask.putpixel((x, y), hexc("#6f8f8a" if (x + y) % 3 else "#8fb0aa"))
mask.putpixel((10, 9), hexc("#c6ddd8"))
for y in range(13, 16):
    for x in range(11, 13):
        mask.putpixel((x, y), hexc("#7d8084" if y < 15 else "#a08025"))
mask.save(os.path.join(EQTEX, "steam_mask.png"))
for n in ("heat_suit", "steam_mask"):
    write(os.path.join(EQ, n + ".json"), {"layers": {"humanoid": [{"texture": "backrooms:" + n}]}})
# the steam mask's camera overlay (textures/misc/steam_mask.png, Equippable.cameraOverlay): the world through two
# round lenses, fogging toward their rims, a dark rubber rim, black around
MISC = os.path.join(ROOT, "textures/misc")
os.makedirs(MISC, exist_ok=True)
W, H, R, RIM = 512, 256, 107, 6
over = Image.new("RGBA", (W, H))
px = over.load()
for y in range(H):
    for x in range(W):
        r = min(((x - cx) ** 2 + (y - 128) ** 2) ** 0.5 for cx in (143, 369))
        if r <= R:
            px[x, y] = (190, 205, 205, int(20 + 105 * (r / R) ** 6))
        elif r <= R + RIM:
            f = (r - R) / RIM
            px[x, y] = (int(135 - 110 * f), int(145 - 117 * f), int(146 - 116 * f), int(170 + 70 * f))
        else:
            px[x, y] = (10, 11, 12, 250)
over.save(os.path.join(MISC, "steam_mask.png"))
print("level 2 things written")
