#!/usr/bin/env python3
"""Level 2 place blocks (block/level2/Level2PlaceBlocks): textures, models, blockstates and items, written into
src/main/resources. python3 tools/level2places/gen.py   (then `cube check`, `cube lint project`)

Same method as tools/level2blocks/gen.py: textures drawn by rule from small palettes (borrowed from vanilla: white
glazed terracotta / quartz for the tile, bricks and terracotta for the firebrick and the cistern, stone / tuff for the
rubble, coal block, iron block for the steel), per-texel rolls from fixed seeds. Lands in textures/block/level2/places/.
"""
import json, os, random
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../src/main/resources/assets/backrooms")
TEX = os.path.join(ROOT, "textures/block/level2/places")
MOD = os.path.join(ROOT, "models/block/level2/places")
BS = os.path.join(ROOT, "blockstates")
ITEMS = os.path.join(ROOT, "items")
for d in (TEX, MOD, BS, ITEMS):
    os.makedirs(d, exist_ok=True)

NS = "backrooms:block/level2/places/"
L2 = "backrooms:block/level2/"
SIDES = ["north", "south", "east", "west", "up", "down"]
FACINGS = (("north", 0), ("east", 90), ("south", 180), ("west", 270))


def hexc(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def save(img, name):
    img.save(os.path.join(TEX, name + ".png"))


def fit_uvs(m):
    """Every explicit face uv sized to its face (16 px per block): keep the uv's corner, move it in if it runs off the sheet."""
    for e in m.get("elements", []):
        fr, to = e["from"], e["to"]
        dx, dy, dz = abs(to[0] - fr[0]), abs(to[1] - fr[1]), abs(to[2] - fr[2])
        size = {"north": (dx, dy), "south": (dx, dy), "east": (dz, dy), "west": (dz, dy), "up": (dx, dz), "down": (dx, dz)}
        for k, f in e.get("faces", {}).items():
            if "uv" not in f:
                continue
            w, h = size[k]
            u0, v0 = min(f["uv"][0], f["uv"][2]), min(f["uv"][1], f["uv"][3])
            u0 = max(0, min(u0, 16 - w))
            v0 = max(0, min(v0, 16 - h))
            f["uv"] = [u0, v0, u0 + w, v0 + h]
    return m


def model(name, m):
    with open(os.path.join(MOD, name + ".json"), "w") as f:
        json.dump(fit_uvs(m), f, indent=1)


def blockstate(name, bs):
    with open(os.path.join(BS, name + ".json"), "w") as f:
        json.dump(bs, f, indent=1)


def item(name, model_id):
    with open(os.path.join(ITEMS, name + ".json"), "w") as f:
        json.dump({"model": {"type": "minecraft:model", "model": model_id}}, f, indent=2)


def blotches(rng, ramp, weights, size=16, blob=0.55, w=None, h=None):
    w = w or size
    h = h or size
    idx = [[rng.choices(range(len(ramp)), weights)[0] for _ in range(w)] for _ in range(h)]
    for _ in range(2):
        nxt = [[0] * w for _ in range(h)]
        for y in range(h):
            for x in range(w):
                if rng.random() < blob:
                    nxt[y][x] = idx[(y + rng.choice((-1, 0, 1))) % h][(x + rng.choice((-1, 0, 1))) % w]
                else:
                    nxt[y][x] = idx[y][x]
        idx = nxt
    img = Image.new("RGBA", (w, h))
    for y in range(h):
        for x in range(w):
            img.putpixel((x, y), hexc(ramp[idx[y][x]]))
    return img


def faces(tex, sides=SIDES, uv=None):
    out = {}
    for k in sides:
        f = {"texture": tex}
        if uv:
            f["uv"] = uv
        out[k] = f
    return out


def el(fr, to, tex, sides=SIDES, **kw):
    e = {"from": fr, "to": to, "faces": faces(tex, sides)}
    e.update(kw)
    return e


def facing_variants(model_id, extra="", base=None):
    v = {}
    for f, y in FACINGS:
        m = {"model": model_id}
        if y:
            m["y"] = y
        v[(extra + "," if extra else "") + f"facing={f}"] = m
    return v


# ---------------------------------------------------------------- tile (locker room)
TILE = ["#b9bab2", "#c8c9c1", "#d3d4cc", "#dcddd6"]
GROUT = ["#7e7f78", "#8d8e86"]
GREEN = ["#3f5a48", "#476552", "#50705b", "#5a7a64"]
GRIME = ["#9c9a8a", "#a8a695"]


def tile(seed, band=False, crack=False, grime=0):
    """4x4 glazed tiles 4 px each, 1 px grout on their right/bottom; a soft glint pixel on some; grime near the grout."""
    rng = random.Random(seed)
    img = Image.new("RGBA", (16, 16))
    for ty in range(4):
        for tx in range(4):
            ramp = GREEN if band and ty in (1, 2) else TILE
            base = rng.choice((1, 2, 2, 3)) if ramp is TILE else rng.choice((1, 2, 2))
            for y in range(4):
                for x in range(4):
                    px, py = tx * 4 + x, ty * 4 + y
                    if x == 3 or y == 3:
                        c = GROUT[rng.random() < 0.3]
                    else:
                        c = ramp[base]
                        if x == 0 and y == 0 and rng.random() < 0.35:
                            c = ramp[min(base + 1, len(ramp) - 1)]
                        elif (x == 2 or y == 2) and rng.random() < 0.18:
                            c = ramp[base - 1]
                        if grime and y == 2 and rng.random() < grime:
                            c = GRIME[rng.random() < 0.5]
                    img.putpixel((px, py), hexc(c))
    if crack:
        x, y = rng.randrange(3, 8), 0
        while y < 16 and 0 <= x < 16:
            img.putpixel((x, y), hexc("#6d6e68"))
            y += 1
            x += rng.choice((-1, 0, 0, 1))
    return img


save(tile(300), "wall_tile")
save(tile(301, grime=0.25), "wall_tile_grime")
save(tile(302, crack=True), "wall_tile_cracked")
save(tile(303, band=True), "wall_tile_band")
for n in ("wall_tile", "wall_tile_grime", "wall_tile_cracked", "wall_tile_band"):
    model(n, {"parent": "minecraft:block/cube_all", "textures": {"all": NS + n}})
blockstate("wall_tile", {"variants": {"": [{"model": NS + "wall_tile", "weight": 6}, {"model": NS + "wall_tile_grime", "weight": 3},
                                           {"model": NS + "wall_tile_cracked", "weight": 1}]}})
item("wall_tile", NS + "wall_tile")
blockstate("wall_tile_band", {"variants": {"": {"model": NS + "wall_tile_band"}}})
item("wall_tile_band", NS + "wall_tile_band")


def floor_tile(seed):
    """Small 2 px quarry tiles in two greys with dark grout every other row, worn darker toward the middle."""
    rng = random.Random(seed)
    Q = ["#5d5e5a", "#686965", "#73746f", "#7d7e79"]
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            if x % 4 == 3 or y % 4 == 3:
                c = "#4a4b47" if rng.random() < 0.8 else "#53544f"
            else:
                cell = (x // 4 + y // 4 * 4)
                c = Q[1 + (cell * 7 + seed) % 3]
                if rng.random() < 0.12:
                    c = Q[0]
            img.putpixel((x, y), hexc(c))
    return img


save(floor_tile(310), "floor_tile")
model("floor_tile", {"parent": "minecraft:block/cube_all", "textures": {"all": NS + "floor_tile"}})
blockstate("floor_tile", {"variants": {"": [{"model": NS + "floor_tile"}, {"model": NS + "floor_tile", "y": 90}]}})
item("floor_tile", NS + "floor_tile")


# ---------------------------------------------------------------- bricks
def bricks(seed, ramp, mortar, soot=None, salts=None, wet=0.0):
    """Stretcher bond, bricks 8 x 4 (with 1 px mortar), each brick one shade with a lighter top-left texel or two."""
    rng = random.Random(seed)
    img = Image.new("RGBA", (16, 16))
    for row in range(4):
        off = 4 if row % 2 else 0
        for bx in range(-1, 3):
            shade = rng.choice((1, 1, 2, 2, 3)) if rng.random() > wet else 0
            for y in range(4):
                for x in range(8):
                    px = (bx * 8 + x + off) % 16
                    py = row * 4 + y
                    if y == 3 or x == 7:
                        c = mortar[rng.random() < 0.25]
                    else:
                        c = ramp[shade]
                        if y == 0 and x < 3 and rng.random() < 0.4:
                            c = ramp[min(shade + 1, len(ramp) - 1)]
                        elif rng.random() < 0.12:
                            c = ramp[max(shade - 1, 0)]
                    img.putpixel((px, py), hexc(c))
    if soot:
        for _ in range(14):
            x, y = rng.randrange(16), rng.randrange(8)
            img.putpixel((x, y), hexc(soot[rng.random() < 0.5]))
    if salts:
        for _ in range(9):
            x, y = rng.randrange(16), rng.randrange(10, 16)
            img.putpixel((x, y), hexc(salts))
    return img


FIRE = ["#6a5640", "#786248", "#846c4f", "#8e7656"]
FIRE_MORTAR = ["#4e463b", "#433c33"]
save(bricks(320, FIRE, FIRE_MORTAR), "firebrick")
save(bricks(321, FIRE, FIRE_MORTAR, soot=["#4b4236", "#3e372e"]), "firebrick_soot")
for n in ("firebrick", "firebrick_soot"):
    model(n, {"parent": "minecraft:block/cube_all", "textures": {"all": NS + n}})
blockstate("firebrick", {"variants": {"": [{"model": NS + "firebrick", "weight": 1}, {"model": NS + "firebrick_soot", "weight": 1}]}})
item("firebrick", NS + "firebrick")

CIST = ["#4a2a22", "#5a3228", "#673a2e", "#744335"]
CIST_MORTAR = ["#3a3a35", "#45443e"]
save(bricks(330, CIST, CIST_MORTAR), "cistern_brick")
save(bricks(331, CIST, CIST_MORTAR, salts="#a9a596"), "cistern_brick_salts")
save(bricks(332, CIST, CIST_MORTAR, wet=0.6), "cistern_brick_wet")
for n in ("cistern_brick", "cistern_brick_salts", "cistern_brick_wet"):
    model(n, {"parent": "minecraft:block/cube_all", "textures": {"all": NS + n}})
blockstate("cistern_brick", {"variants": {"": [{"model": NS + "cistern_brick", "weight": 5}, {"model": NS + "cistern_brick_salts", "weight": 2},
                                               {"model": NS + "cistern_brick_wet", "weight": 2}]}})
item("cistern_brick", NS + "cistern_brick")


# ---------------------------------------------------------------- culvert (outfall)
def culvert(seed, ring=False, moss=False):
    """Precast concrete pipe segment, greener and darker than the tunnels; a ring joint every block on one variant."""
    rng = random.Random(seed)
    ramp = ["#4f524b", "#585b53", "#61645b", "#6a6d63"]
    img = blotches(rng, ramp, [2, 4, 4, 2], blob=0.6)
    if ring:
        for y in range(16):
            img.putpixel((0, y), hexc("#3d3f39"))
            if rng.random() < 0.7:
                img.putpixel((1, y), hexc(ramp[3]))
    if moss:
        M = ["#3e5232", "#4a6139"]
        for _ in range(26):
            x, y = rng.randrange(16), rng.randrange(9, 16)
            img.putpixel((x, y), hexc(M[rng.random() < 0.5]))
    return img


save(culvert(340), "culvert")
save(culvert(341, ring=True), "culvert_joint")
save(culvert(342, moss=True), "culvert_moss")
for n in ("culvert", "culvert_joint", "culvert_moss"):
    model(n, {"parent": "minecraft:block/cube_all", "textures": {"all": NS + n}})
blockstate("culvert", {"variants": {"": [{"model": NS + "culvert", "weight": 4}, {"model": NS + "culvert_joint", "weight": 2},
                                         {"model": NS + "culvert_moss", "weight": 2}]}})
item("culvert", NS + "culvert")


# ---------------------------------------------------------------- rubble, ash, coal
RUB = ["#69695f", "#717168", "#797970", "#818177", "#89887e"]


def rubble(seed):
    """Broken concrete under dust: chunks 4-7 px a shade or two apart, soft edges (a step lighter on top, a step darker
    below), dusty grey gaps rather than black ones, a single rusty rebar texel."""
    rng = random.Random(seed)
    img = Image.new("RGBA", (16, 16), hexc("#5f5e56"))
    for _ in range(14):
        w, h = rng.randrange(4, 8), rng.randrange(3, 6)
        x0, y0 = rng.randrange(16), rng.randrange(16)
        shade = rng.randrange(1, 4)
        for y in range(h):
            for x in range(w):
                if (x == w - 1 and y == 0) or (x == 0 and y == h - 1) or (x == w - 1 and y == h - 1):
                    continue
                c = RUB[shade]
                if y == 0:
                    c = RUB[shade + 1]
                elif y == h - 1:
                    c = RUB[shade - 1]
                img.putpixel(((x0 + x) % 16, (y0 + y) % 16), hexc(c))
    for _ in range(10):  # settled dust
        x, y = rng.randrange(16), rng.randrange(16)
        img.putpixel((x, y), hexc("#8a877b"))
    x, y = rng.randrange(16), rng.randrange(16)
    img.putpixel((x, y), hexc("#6b5040"))
    return img


save(rubble(350), "rubble")
save(rubble(351), "rubble_b")
model("rubble", {"parent": "minecraft:block/cube_all", "textures": {"all": NS + "rubble"}})
model("rubble_b", {"parent": "minecraft:block/cube_all", "textures": {"all": NS + "rubble_b"}})
blockstate("rubble", {"variants": {"": [{"model": NS + "rubble"}, {"model": NS + "rubble_b"}, {"model": NS + "rubble", "y": 90},
                                        {"model": NS + "rubble_b", "y": 180}]}})
item("rubble", NS + "rubble")


def layers(name, tex, tex_b=None, n=4, step=4):
    bs = {"variants": {}}
    for k in range(1, n + 1):
        h = k * step
        for t, suffix in ((tex, ""), (tex_b, "_b")):
            if t is None:
                continue
            model(f"{name}_{k}{suffix}", {"parent": "minecraft:block/block", "textures": {"particle": NS + t, "t": NS + t}, "elements": [
                {"from": [0, 0, 0], "to": [16, h, 16], "faces": {
                    "up": {"texture": "#t", "uv": [0, 0, 16, 16]}, "down": {"texture": "#t", "uv": [0, 0, 16, 16], "cullface": "down"},
                    "north": {"texture": "#t", "uv": [0, 16 - h, 16, 16]}, "south": {"texture": "#t", "uv": [0, 16 - h, 16, 16]},
                    "east": {"texture": "#t", "uv": [0, 16 - h, 16, 16]}, "west": {"texture": "#t", "uv": [0, 16 - h, 16, 16]}}}]})
        vs = [{"model": NS + f"{name}_{k}"}, {"model": NS + f"{name}_{k}", "y": 90}]
        if tex_b:
            vs += [{"model": NS + f"{name}_{k}_b"}, {"model": NS + f"{name}_{k}_b", "y": 270}]
        bs["variants"][f"layers={k}"] = vs
    blockstate(name, bs)
    item(name, NS + f"{name}_1")


layers("rubble_pile", "rubble", "rubble_b", n=4)


def coal(seed):
    rng = random.Random(seed)
    C = ["#101012", "#17171a", "#202024", "#2b2b30", "#3a3a40"]
    img = Image.new("RGBA", (16, 16), hexc(C[0]))
    for _ in range(30):
        w, h = rng.randrange(2, 4), rng.randrange(2, 4)
        x0, y0 = rng.randrange(16), rng.randrange(16)
        s = rng.randrange(1, 3)
        for y in range(h):
            for x in range(w):
                c = C[s + 1] if (x == 0 and y == 0) else C[s]
                img.putpixel(((x0 + x) % 16, (y0 + y) % 16), hexc(c))
        if rng.random() < 0.25:
            img.putpixel((x0 % 16, y0 % 16), hexc(C[4]))
    return img


save(coal(360), "coal_heap")
save(coal(361), "coal_heap_b")
layers("coal_heap", "coal_heap", "coal_heap_b", n=4)


def ash(seed):
    rng = random.Random(seed)
    A = ["#4a4846", "#565452", "#62605d", "#6e6b68"]
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            d = abs(x - 7.5) + abs(y - 7.5)
            if rng.random() < 1.05 - d / 14:
                img.putpixel((x, y), hexc(A[rng.choices(range(4), [2, 4, 3, 1])[0]]))
    for _ in range(3):
        img.putpixel((rng.randrange(4, 12), rng.randrange(4, 12)), hexc("#1f1d1c"))
    return img


save(ash(370), "ash")
model("ash", {"parent": "minecraft:block/block", "textures": {"particle": NS + "ash", "t": NS + "ash"}, "elements": [
    {"from": [0, 0, 0], "to": [16, 0.25, 16], "faces": {"up": {"texture": "#t"}, "down": {"texture": "#t", "cullface": "down"}}}]})
blockstate("ash", {"variants": {"": [{"model": NS + "ash"}, {"model": NS + "ash", "y": 90}, {"model": NS + "ash", "y": 180}, {"model": NS + "ash", "y": 270}]}})
item("ash", NS + "ash")


# ---------------------------------------------------------------- locker
LOCK = ["#2f3d38", "#384842", "#40524b", "#4a5d55", "#56695f"]


def locker_tex():
    """16x16 sheet. Door 0..13 x 0..15 (lower half: plain with a handle; the top has louvres), side strip, top."""
    rng = random.Random(380)
    img = blotches(rng, LOCK[1:4], [2, 5, 2], blob=0.85)
    # door frame: 1 px dark seam all round the door face (rows 0..15, cols 0..15 are the door at 16 wide)
    return img


def locker_door(upper):
    rng = random.Random(381 + upper)
    img = blotches(rng, LOCK[2:4], [5, 2], blob=0.9)
    for y in range(16):
        img.putpixel((0, y), hexc(LOCK[0]))
        img.putpixel((15, y), hexc(LOCK[0]))
        img.putpixel((1, y), hexc(LOCK[4]))
        img.putpixel((14, y), hexc(LOCK[1]))
    if upper:
        for x in range(16):
            img.putpixel((x, 0), hexc(LOCK[0]))
            img.putpixel((x, 1), hexc(LOCK[4]) if 0 < x < 15 else hexc(LOCK[0]))
        for row in (3, 5, 7):  # louvres
            for x in range(4, 12):
                img.putpixel((x, row), hexc(LOCK[0]))
                img.putpixel((x, row + 1), hexc(LOCK[4]))
        for x in range(6, 10):  # a number plate
            for y in (11, 12):
                img.putpixel((x, y), hexc("#a89f84" if y == 11 else "#8d8670"))
        img.putpixel((7, 11), hexc("#3a3a36"))
        img.putpixel((8, 12), hexc("#3a3a36"))
    else:
        for x in range(16):
            img.putpixel((x, 15), hexc(LOCK[0]))
        for y in range(1, 5):  # the handle and the hasp
            img.putpixel((12, y), hexc("#9a9c98"))
            img.putpixel((11, y), hexc("#6f716d"))
        img.putpixel((12, 2), hexc("#c2c4c0"))
        for _ in range(5):  # kicked dents low down
            x, y = rng.randrange(3, 13), rng.randrange(9, 15)
            img.putpixel((x, y), hexc(LOCK[1]))
    return img


save(locker_door(False), "locker_door")
save(locker_door(True), "locker_door_top")
side = blotches(random.Random(383), LOCK[1:4], [3, 5, 2], blob=0.85)
for y in range(16):
    side.putpixel((0, y), hexc(LOCK[0]))
    side.putpixel((15, y), hexc(LOCK[0]))
save(side, "locker_side")
for part, door in (("locker", "locker_door"), ("locker_top", "locker_door_top")):
    model(part, {"parent": "minecraft:block/block", "textures": {"particle": NS + "locker_side", "d": NS + door, "s": NS + "locker_side"}, "elements": [
        {"from": [0, 0, 2], "to": [16, 16, 16], "faces": {
            "north": {"texture": "#d"}, "south": {"texture": "#s", "cullface": "south"}, "east": {"texture": "#s", "uv": [2, 0, 16, 16]},
            "west": {"texture": "#s", "uv": [0, 0, 14, 16]}, "up": {"texture": "#s", "uv": [0, 2, 16, 16]}, "down": {"texture": "#s", "uv": [0, 2, 16, 16]}}}]})
bs = {"variants": {}}
for f, y in FACINGS:
    for o in ("false", "true"):
        m = {"model": NS + "locker"}
        if y:
            m["y"] = y
        bs["variants"][f"facing={f},open={o}"] = m
blockstate("locker", bs)
item("locker", NS + "locker")
blockstate("locker_top", {"variants": facing_variants(NS + "locker_top")})
item("locker_top", NS + "locker_top")


# ---------------------------------------------------------------- bench
def bench_tex():
    """Sheet: slats (rows 0..7, three planks of worn varnished pine), steel legs (rows 8..15)."""
    rng = random.Random(390)
    W = ["#6b4c2c", "#7a5833", "#87633a", "#946f42"]
    img = Image.new("RGBA", (16, 16))
    for y in range(8):
        for x in range(16):
            c = W[1 + (y // 2 + x // 5) % 2]
            if y % 2 == 1 and rng.random() < 0.3:
                c = W[0]
            if rng.random() < 0.08:
                c = W[3]
            img.putpixel((x, y), hexc(c))
    S = ["#3a3c3f", "#46494c", "#53565a"]
    for y in range(8, 16):
        for x in range(16):
            img.putpixel((x, y), hexc(S[(x + y) % 3 if rng.random() < 0.3 else 1]))
    return img


save(bench_tex(), "bench")
slats = []
for i, (z0, z1) in enumerate(((4, 6.5), (7, 9.5), (10, 12.5))):
    slats.append({"from": [0, 7, z0], "to": [16, 8.5, z1], "faces": {
        "up": {"texture": "#t", "uv": [0, 0, 16, z1 - z0]}, "down": {"texture": "#t", "uv": [0, 2, 16, 2 + z1 - z0]},
        "north": {"texture": "#t", "uv": [0, 4, 16, 5.5]}, "south": {"texture": "#t", "uv": [0, 4, 16, 5.5]},
        "east": {"texture": "#t", "uv": [0, 6, z1 - z0, 7.5]}, "west": {"texture": "#t", "uv": [0, 6, z1 - z0, 7.5]}}})
legs = []
for x0 in (1.5, 13):
    legs.append({"from": [x0, 0, 4.5], "to": [x0 + 1.5, 7, 6], "faces": {k: {"texture": "#t", "uv": [0, 8, 1.5, 15]} for k in SIDES}})
    legs.append({"from": [x0, 0, 10.5], "to": [x0 + 1.5, 7, 12], "faces": {k: {"texture": "#t", "uv": [2, 8, 3.5, 15]} for k in SIDES}})
    legs.append({"from": [x0, 5.5, 6], "to": [x0 + 1.5, 7, 10.5], "faces": {k: {"texture": "#t", "uv": [4, 8, 8.5, 9.5]} for k in SIDES}})
model("bench", {"parent": "minecraft:block/block", "textures": {"particle": NS + "bench", "t": NS + "bench"}, "elements": slats + legs})
blockstate("bench", {"variants": {"axis=x": {"model": NS + "bench"}, "axis=z": {"model": NS + "bench", "y": 90}}})
item("bench", NS + "bench")


# ---------------------------------------------------------------- line gauge (gauge hall)
PAINTS = {"red": ["#5c1a16", "#7a231d", "#952c24", "#a8362c"], "yellow": ["#7a5a12", "#9a7416", "#b48a1c", "#c79d26"],
          "blue": ["#1b2f52", "#233c68", "#2c4a7c", "#36578c"], "grey": ["#3a3c3f", "#46494c", "#53565a", "#606367"]}


def big_dial():
    """16x16 sheet: the dial face 0..9 x 0..9 (cream, ticks, a red arc at the top end), the bezel strip 10..15, plate rows 10..15, needle."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    face = ["#d8d2bf", "#cdc6b1", "#bfb8a2"]
    cx, cy = 4.5, 4.5
    for y in range(10):
        for x in range(10):
            d = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
            if d <= 5.2:
                c = face[0] if d < 3.6 else face[1]
                img.putpixel((x, y), hexc(c))
    ticks = [(1, 6), (1, 3), (2, 1), (4, 0), (5, 0), (7, 1), (8, 3), (8, 6)]
    for t in ticks:
        img.putpixel(t, hexc("#3a3833"))
    for t in ((7, 1), (8, 3), (8, 2)):
        img.putpixel(t, hexc("#a2342a"))
    img.putpixel((4, 4), hexc("#2a2a2a"))
    img.putpixel((5, 5), hexc("#2a2a2a"))
    brass = ["#6b5420", "#8a6d2a", "#a8883a", "#c4a44e"]
    for y in range(10):
        for x in range(10, 16):
            img.putpixel((x, y), hexc(brass[(x + 2 * y) % 4]))
    plate = ["#2f3133", "#383a3d", "#414447"]
    rng = random.Random(400)
    for y in range(10, 16):
        for x in range(16):
            img.putpixel((x, y), hexc(plate[rng.choices((0, 1, 2), (1, 4, 2))[0]]))
    for y in range(10, 16):
        img.putpixel((15, y), hexc("#111111"))
    return img


save(big_dial(), "line_gauge")
for c in ("red", "yellow", "blue", "grey"):
    img = Image.new("RGBA", (16, 16))
    r = random.Random(410 + len(c))
    for y in range(16):
        for x in range(16):
            img.putpixel((x, y), hexc(PAINTS[c][2 if (x + y) % 3 else 1] if r.random() < 0.85 else PAINTS[c][3]))
    save(img, "line_band_" + c)
GT = lambda c: {"particle": NS + "line_gauge", "g": NS + "line_gauge", "b": NS + "line_band_" + c}
for c in ("red", "yellow", "blue", "grey"):
    model(f"line_gauge_{c}", {"parent": "minecraft:block/block", "textures": GT(c), "elements": [
        # backing plate on the wall
        {"from": [1, 1, 15], "to": [15, 15, 16], "faces": {"north": {"texture": "#g", "uv": [0, 10, 14, 16]}, "south": {"texture": "#g", "uv": [0, 10, 14, 16], "cullface": "south"},
                                                          "up": {"texture": "#g", "uv": [0, 10, 14, 11]}, "down": {"texture": "#g", "uv": [0, 10, 14, 11]},
                                                          "east": {"texture": "#g", "uv": [0, 10, 1, 16]}, "west": {"texture": "#g", "uv": [0, 10, 1, 16]}}},
        # the colour band under the dial (which line it reads)
        {"from": [4, 2, 14.5], "to": [12, 4, 15], "faces": {"north": {"texture": "#b", "uv": [0, 0, 8, 2]}, "up": {"texture": "#b", "uv": [0, 0, 8, 0.5]},
                                                            "down": {"texture": "#b", "uv": [0, 0, 8, 0.5]}, "east": {"texture": "#b", "uv": [0, 0, 0.5, 2]},
                                                            "west": {"texture": "#b", "uv": [0, 0, 0.5, 2]}}},
        # bezel
        {"from": [3, 5, 13.5], "to": [13, 15, 15], "faces": {"north": {"texture": "#g", "uv": [0, 0, 10, 10]}, "up": {"texture": "#g", "uv": [10, 0, 16, 1.5]},
                                                             "down": {"texture": "#g", "uv": [10, 1, 16, 2.5]}, "east": {"texture": "#g", "uv": [10, 2, 11.5, 12]},
                                                             "west": {"texture": "#g", "uv": [11, 2, 12.5, 12]}}},
    ]})
NEEDLE = [67.5, 33.75, 0, -33.75, -67.5]
for lvl, angle in enumerate(NEEDLE):
    model(f"line_gauge_needle_{lvl}", {"parent": "minecraft:block/block", "textures": {"particle": NS + "line_gauge", "g": NS + "line_gauge"}, "elements": [
        {"from": [7.75, 10, 13.25], "to": [8.25, 14, 13.5], "rotation": {"origin": [8, 10, 13.4], "axis": "z", "angle": angle},
         "faces": {"north": {"texture": "#g", "uv": [15, 10, 15.5, 14]}, "south": {"texture": "#g", "uv": [15, 10, 15.5, 14]}}}]})
parts = []
for f, y in FACINGS:
    for c in ("red", "yellow", "blue", "grey"):
        a = {"model": NS + f"line_gauge_{c}"}
        if y:
            a["y"] = y
        parts.append({"when": {"facing": f, "colour": c}, "apply": a})
    for lvl in range(5):
        a = {"model": NS + f"line_gauge_needle_{lvl}"}
        if y:
            a["y"] = y
        parts.append({"when": {"facing": f, "needle": str(lvl)}, "apply": a})
blockstate("line_gauge", {"multipart": parts})
item("line_gauge", NS + "line_gauge_red")


# ---------------------------------------------------------------- station pump
PUMP = ["#24392f", "#2d4639", "#365343", "#41604e", "#4d6d59"]


def pump_tex():
    """Sheet: casing paint (0..7 x 0..7), motor fins (8..15 x 0..7), plinth concrete (0..15 x 8..11), steel (12..15)."""
    rng = random.Random(420)
    img = Image.new("RGBA", (16, 16))
    cas = blotches(rng, PUMP[1:4], [2, 5, 2], blob=0.8, w=8, h=8)
    img.paste(cas, (0, 0))
    for y in range(8):
        for x in range(8, 16):
            img.putpixel((x, y), hexc(PUMP[0] if y % 2 == 0 else PUMP[3]))
    con = ["#6a6b66", "#73746f", "#7c7d78"]
    for y in range(8, 12):
        for x in range(16):
            img.putpixel((x, y), hexc(con[rng.choices((0, 1, 2), (1, 4, 2))[0]]))
    st = ["#4a4c4f", "#57595c", "#646669"]
    for y in range(12, 16):
        for x in range(16):
            img.putpixel((x, y), hexc(st[(x * 3 + y) % 3]))
    for x in (1, 6):  # a couple of chipped spots on the paint
        img.putpixel((x, 5), hexc("#5c5e5f"))
    img.putpixel((3, 1), hexc(PUMP[4]))
    return img


save(pump_tex(), "pump")
P = lambda u0, v0, u1, v1: {"texture": "#p", "uv": [u0, v0, u1, v1]}


def box(fr, to, region):
    """An element whose six faces all sample one sheet region, sized to the face (u0, v0 origin)."""
    u0, v0 = region
    w, h, d = to[0] - fr[0], to[1] - fr[1], to[2] - fr[2]
    return {"from": fr, "to": to, "faces": {
        "north": P(u0, v0, u0 + w, v0 + h), "south": P(u0, v0, u0 + w, v0 + h),
        "east": P(u0, v0, u0 + d, v0 + h), "west": P(u0, v0, u0 + d, v0 + h),
        "up": P(u0, v0, u0 + w, v0 + d), "down": P(u0, v0, u0 + w, v0 + d)}}


def clip(region, w, h):
    u0, v0 = region
    return min(w, 16 - u0), min(h, 16 - v0)


def safe_box(fr, to, region):
    e = box(fr, to, region)
    for k, f in e["faces"].items():
        u0, v0, u1, v1 = f["uv"]
        f["uv"] = [u0, v0, min(u1, 16), min(v1, 16)]
    return e


pump_els = [
    safe_box([0.5, 0, 2], [15.5, 3, 14], (0, 8)),           # plinth
    safe_box([1, 3, 3], [8, 11, 13], (0, 0)),               # volute casing
    safe_box([2, 4, 1.5], [7, 10, 3], (0, 0)),              # suction flange front
    safe_box([8, 4, 4], [15, 10, 12], (8, 0)),              # motor, finned
    safe_box([7.5, 5.5, 5.5], [8.5, 8.5, 10.5], (12, 12)),  # coupling
    safe_box([3, 11, 6], [7, 16, 10], (0, 0)),              # discharge pipe up
    safe_box([2.5, 13, 5.5], [7.5, 14, 10.5], (12, 12)),    # its flange
    safe_box([15, 5, 6], [15.5, 9, 10], (12, 12)),          # motor end cap
]
model("pump", {"parent": "minecraft:block/block", "textures": {"particle": NS + "pump", "p": NS + "pump"}, "elements": pump_els})
blockstate("station_pump", {"variants": facing_variants(NS + "pump")})
item("station_pump", NS + "pump")


# ---------------------------------------------------------------- master valve (overseer's office)
def master_tex():
    """Sheet: red wheel paint (0..7 x 0..7), brass plate (8..15 x 0..7), header pipe grey (0..15 x 8..11), bands (12..15)."""
    rng = random.Random(430)
    img = Image.new("RGBA", (16, 16))
    wheel = blotches(rng, ["#7a1f19", "#8f261e", "#a32e24"], [2, 5, 2], blob=0.8, w=8, h=8)
    img.paste(wheel, (0, 0))
    brass = ["#6b5420", "#8a6d2a", "#a8883a", "#c4a44e"]
    for y in range(8):
        for x in range(8, 16):
            img.putpixel((x, y), hexc(brass[1 if (x in (8, 15) or y in (0, 7)) else 2 + ((x + y) % 2 if rng.random() < 0.2 else 0)]))
    for x, y in ((10, 3), (11, 3), (12, 3), (13, 3), (10, 5), (11, 5), (12, 5)):
        img.putpixel((x, y), hexc(brass[0]))
    grey = ["#46494c", "#53565a", "#606367"]
    for y in range(8, 12):
        for x in range(16):
            img.putpixel((x, y), hexc(grey[rng.choices((0, 1, 2), (1, 4, 2))[0]]))
    for i, c in enumerate(("red", "yellow", "blue")):
        for y in range(12, 16):
            for x in range(i * 5, i * 5 + 5):
                if x < 16:
                    img.putpixel((x, y), hexc(PAINTS[c][2 if (x + y) % 2 else 1]))
    return img


save(master_tex(), "master_valve")
M = lambda u0, v0, u1, v1: {"texture": "#m", "uv": [u0, v0, u1, v1]}
for state, angle in (("shut", 0), ("open", 45)):
    els = [
        # the header across the wall, three coloured bands where the lines leave it, stem out to the wheel
        {"from": [0, 6, 11], "to": [16, 10, 15], "faces": {"north": M(0, 8, 16, 12), "south": M(0, 8, 16, 12), "up": M(0, 8, 16, 12), "down": M(0, 8, 16, 12),
                                                           "east": M(0, 8, 4, 12), "west": M(0, 8, 4, 12)}},
    ]
    for i, x0 in enumerate((1.5, 6.5, 11.5)):
        els.append({"from": [x0, 5.5, 10.5], "to": [x0 + 3, 10.5, 15.5], "faces": {
            "north": M(i * 5, 12, i * 5 + 3, 15.5 if False else 16), "south": M(i * 5, 12, i * 5 + 3, 16), "up": M(i * 5, 12, i * 5 + 3, 16),
            "down": M(i * 5, 12, i * 5 + 3, 16), "east": M(i * 5, 12, i * 5 + 4, 16), "west": M(i * 5, 12, i * 5 + 4, 16)}})
        els[-1]["faces"]["north"] = M(i * 5, 11, i * 5 + 3, 16)
        els[-1]["faces"]["south"] = M(i * 5, 11, i * 5 + 3, 16)
    els.append({"from": [7, 7, 3], "to": [9, 9, 11], "faces": {k: M(0, 8, 2, 10) for k in SIDES}})
    els.append({"from": [6.5, 6.5, 2], "to": [9.5, 9.5, 3.5], "faces": {k: M(8, 0, 11, 3) for k in SIDES}})
    # brass plate under the header
    els.append({"from": [5, 1.5, 15], "to": [11, 4.5, 16], "faces": {"north": M(8, 0, 14, 3), "up": M(8, 0, 14, 1), "down": M(8, 0, 14, 1),
                                                                    "east": M(8, 0, 9, 3), "west": M(8, 0, 9, 3), "south": M(8, 0, 14, 3)}})
    rot = lambda a: (a % 360) - (360 if a % 360 > 180 else 0)
    for k in range(8):  # rim: eight bars about the hub, radius 7
        els.append({"from": [5, 14, 2], "to": [11, 15.5, 3.5], "rotation": {"origin": [8, 8, 2.75], "axis": "z", "angle": rot(k * 45 + angle)},
                    "faces": {k2: M(0, 0, 6, 1.5) for k2 in SIDES}})
    for s_ in (0, 90):  # two spokes across
        els.append({"from": [7.25, 2, 2.25], "to": [8.75, 14, 3.25], "rotation": {"origin": [8, 8, 2.75], "axis": "z", "angle": rot(s_ + angle) if abs(rot(s_ + angle)) <= 90 else rot(s_ + angle - 180)},
                    "faces": {k2: M(1, 0, 2.5, 7) for k2 in SIDES}})
    model(f"master_valve_{state}", {"parent": "minecraft:block/block", "textures": {"particle": NS + "master_valve", "m": NS + "master_valve"}, "elements": els})
bs = {"variants": {}}
for f, y in FACINGS:
    for o in ("false", "true"):
        m = {"model": NS + ("master_valve_open" if o == "true" else "master_valve_shut")}
        if y:
            m["y"] = y
        bs["variants"][f"facing={f},open={o}"] = m
blockstate("master_valve", bs)
item("master_valve", NS + "master_valve_shut")


# ---------------------------------------------------------------- steel ladder (surface hatch shaft)
def ladder_tex():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    S = ["#3d4043", "#4b4e52", "#595d61", "#686c70"]
    R = ["#5b3f2c", "#6d4b33"]
    rng = random.Random(440)
    for y in range(16):
        for x in (2, 3, 12, 13):  # rails
            c = S[2] if x in (2, 12) else S[1]
            if rng.random() < 0.1:
                c = R[rng.random() < 0.5]
            img.putpixel((x, y), hexc(c))
    for y0 in (2, 6, 10, 14):  # rungs every 4 px, a lighter top edge
        for x in range(4, 12):
            img.putpixel((x, y0), hexc(S[3] if rng.random() < 0.8 else S[2]))
            img.putpixel((x, y0 + 1), hexc(S[1]))
            if rng.random() < 0.08:
                img.putpixel((x, y0 + 1), hexc(R[0]))
    return img


save(ladder_tex(), "steel_ladder")
model("steel_ladder", {"parent": "minecraft:block/ladder", "textures": {"particle": NS + "steel_ladder", "texture": NS + "steel_ladder"}})
blockstate("steel_ladder", {"variants": facing_variants(NS + "steel_ladder")})
with open(os.path.join(ITEMS, "steel_ladder.json"), "w") as f:
    json.dump({"model": {"type": "minecraft:model", "model": "backrooms:item/steel_ladder"}}, f, indent=2)
os.makedirs(os.path.join(ROOT, "models/item"), exist_ok=True)
with open(os.path.join(ROOT, "models/item/steel_ladder.json"), "w") as f:
    json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": NS + "steel_ladder"}}, f, indent=1)


# ---------------------------------------------------------------- surface hatch (its lid, thrown back open)
def hatch_tex():
    """Sheet: chequer plate 0..15 x 0..11 (raised diamonds every 4 px), hinge steel rows 12..15."""
    rng = random.Random(450)
    G = ["#45484b", "#505357", "#5c5f63", "#696c70"]
    img = Image.new("RGBA", (16, 16))
    for y in range(12):
        for x in range(16):
            c = G[1] if rng.random() < 0.8 else G[0]
            if (x + 2 * (y // 4)) % 4 == 1 and y % 4 == 1:
                c = G[3]
            if (x + 2 * (y // 4)) % 4 == 2 and y % 4 == 2:
                c = G[0]
            img.putpixel((x, y), hexc(c))
    for y in range(12, 16):
        for x in range(16):
            img.putpixel((x, y), hexc(G[(x + y) % 3]))
    for _ in range(10):  # rust where rain has run
        img.putpixel((rng.randrange(16), rng.randrange(6, 12)), hexc("#6d4b33"))
    return img


save(hatch_tex(), "surface_hatch")
H = lambda u0, v0, u1, v1: {"texture": "#h", "uv": [u0, v0, u1, v1]}
model("surface_hatch", {"parent": "minecraft:block/block", "textures": {"particle": NS + "surface_hatch", "h": NS + "surface_hatch"}, "elements": [
    # the lid standing open against the shaft's far edge, its underside toward the shaft
    {"from": [1, 0, 14], "to": [15, 12, 15.5], "faces": {"north": H(1, 0, 15, 12), "south": H(1, 0, 15, 12), "up": H(1, 12, 15, 13.5), "down": H(1, 12, 15, 13.5),
                                                         "east": H(0, 0, 1.5, 12), "west": H(0, 0, 1.5, 12)}},
    # the stiffening rim on its underside
    {"from": [2, 1, 13], "to": [14, 2, 14], "faces": {k: H(0, 13, 12, 14) for k in SIDES}},
    {"from": [2, 10, 13], "to": [14, 11, 14], "faces": {k: H(0, 13, 12, 14) for k in SIDES}},
    # hinge knuckles at its foot
    {"from": [3, 0, 15], "to": [6, 2, 16], "faces": {k: H(0, 14, 3, 16) for k in SIDES}},
    {"from": [10, 0, 15], "to": [13, 2, 16], "faces": {k: H(4, 14, 7, 16) for k in SIDES}},
    # the locking wheel's stub
    {"from": [7, 5, 13], "to": [9, 7, 14], "faces": {k: H(8, 12, 10, 14) for k in SIDES}},
]})
blockstate("surface_hatch", {"variants": facing_variants(NS + "surface_hatch")})
item("surface_hatch", NS + "surface_hatch")


# ---------------------------------------------------------------- outfall bars (rusted, one bent out)
def bars_tex():
    rng = random.Random(460)
    R = ["#3e2a1e", "#4f3526", "#5f402c", "#704c34", "#7d5a40"]
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            img.putpixel((x, y), hexc(R[rng.choices(range(5), [1, 3, 4, 2, 1])[0]]))
    return img


save(bars_tex(), "outfall_bars")
B = lambda u0, v0, u1, v1: {"texture": "#b", "uv": [u0, v0, u1, v1]}


def bar(x0, top=16, lean=None):
    e = {"from": [x0, 0, 7], "to": [x0 + 2, top, 9], "faces": {"north": B(x0, 16 - top, x0 + 2, 16), "south": B(x0, 16 - top, x0 + 2, 16),
                                                              "east": B(7, 16 - top, 9, 16), "west": B(7, 16 - top, 9, 16), "up": B(x0, 7, x0 + 2, 9), "down": B(x0, 7, x0 + 2, 9)}}
    if lean:
        e["rotation"] = {"origin": [x0 + 1, 0, 8], "axis": "x", "angle": lean}
    return e


model("outfall_bars", {"parent": "minecraft:block/block", "textures": {"particle": NS + "outfall_bars", "b": NS + "outfall_bars"},
                       "elements": [bar(1.5), bar(7), bar(12.5)]})
model("outfall_bars_broken", {"parent": "minecraft:block/block", "textures": {"particle": NS + "outfall_bars", "b": NS + "outfall_bars"},
                              "elements": [bar(1.5), bar(7, 6), bar(12.5, 16, 22.5)]})
bs = {"variants": {}}
for axis, y in (("x", 0), ("z", 90)):
    for broken in ("false", "true"):
        m = {"model": NS + ("outfall_bars_broken" if broken == "true" else "outfall_bars")}
        if y:
            m["y"] = y
        bs["variants"][f"axis={axis},broken={broken}"] = m
blockstate("outfall_bars", bs)
item("outfall_bars", NS + "outfall_bars")

# ---------------------------------------------------------------- the furnace's cast-iron front
IRON = ["#2b2926", "#33302c", "#3a3732", "#423e38"]


def iron_plate(seed, rivets=True):
    """Cast iron, sooty and dull: blotched dark greys, a rivet every 4 px round the edge (lit top-left, shadow below)."""
    rng = random.Random(seed)
    img = blotches(rng, IRON, [2, 4, 3, 1])
    if rivets:
        for k in range(2, 16, 4):
            for (x, y) in ((k, 1), (k, 14), (1, k), (14, k)):
                img.putpixel((x, y), hexc("#5a554c"))
                img.putpixel((x, min(15, y + 1)), hexc("#1f1d1a"))
    return img


save(iron_plate(380), "furnace_iron")
front = iron_plate(381)
for x in range(16):  # a seam across the middle, soot streaks rising from it
    front.putpixel((x, 8), hexc("#1d1b18"))
rng = random.Random(382)
for _ in range(6):
    x, y = rng.randrange(2, 14), rng.randrange(2, 7)
    front.putpixel((x, y), hexc("#24221f"))
save(front, "furnace_front")
ash = iron_plate(383)
for y in range(3, 14):  # the ash door: a frame, louvres, the coals' dull red showing under it
    for x in range(3, 13):
        edge = x in (3, 12) or y in (3, 13)
        ash.putpixel((x, y), hexc("#4c4740" if edge else "#35322d"))
for y in (6, 8, 10):
    for x in range(5, 11):
        ash.putpixel((x, y), hexc("#141210"))
for x in range(4, 12):
    ash.putpixel((x, 12), hexc("#6e2a14" if x % 3 else "#9a3a18"))
for (x, y) in ((11, 7), (11, 8)):
    ash.putpixel((x, y), hexc("#6a645a"))  # the latch
save(ash, "furnace_ash_door")
for name, fr in (("furnace_front", "furnace_front"), ("furnace_ash_door", "furnace_ash_door")):
    model(name, {"parent": "minecraft:block/orientable", "textures": {"front": NS + fr, "side": NS + "furnace_iron", "top": NS + "furnace_iron"}})
    blockstate(name, {"variants": facing_variants(NS + name)})
    item(name, NS + name)

print("level 2 place blocks written")
