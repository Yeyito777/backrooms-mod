#!/usr/bin/env python3
"""Level 2 region and shape blocks (block/level2/Level2WorldBlocks): textures, models, blockstates, item definitions.
Regenerate: python3 tools/level2world/gen.py

Written from scratch with PIL. References (palette structure only): bricks / mud bricks for the old brick, tuff and
cobbled deepslate for the setts, stone / andesite for the concretes (the tunnel_concrete ramp from tools/level2blocks
is the base), iron bars / iron block for the ladder and vent, lantern for the gas lamp.
"""
import json, os, random
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../src/main/resources/assets/backrooms")
TEX = os.path.join(ROOT, "textures/block/level2")
MOD = os.path.join(ROOT, "models/block/level2")
BS = os.path.join(ROOT, "blockstates")
ITEMS = os.path.join(ROOT, "items")
VANILLA = os.path.expanduser("~/.cache/cube/vanilla/current/assets/minecraft")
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


def cube_all(name, tex=None):
    model(name, {"parent": "minecraft:block/cube_all", "textures": {"all": NS + (tex or name)}})


def variants(block, names, weights):
    blockstate(block, {"variants": {"": [{"model": NS + n, "weight": w} for n, w in zip(names, weights)]}})
    item(block, NS + names[0])


def blotches(rng, ramp, weights, size=16, blob=0.55):
    """Clustered shade pattern: each pixel takes a ramp index, smoothed toward its neighbours (stone-like)."""
    idx = [[rng.choices(range(len(ramp)), weights)[0] for _ in range(size)] for _ in range(size)]
    for _ in range(2):
        nxt = [[0] * size for _ in range(size)]
        for y in range(size):
            for x in range(size):
                if rng.random() < blob:
                    nxt[y][x] = idx[(y + rng.choice((-1, 0, 1))) % size][(x + rng.choice((-1, 0, 1))) % size]
                else:
                    nxt[y][x] = idx[y][x]
        idx = nxt
    img = Image.new("RGBA", (size, size))
    for y in range(size):
        for x in range(size):
            img.putpixel((x, y), hexc(ramp[idx[y][x]]))
    return img


# ---------------------------------------------------------------- Old brick
BRICK = ["#4f2419", "#5c2b1e", "#6a3223", "#783a28", "#84432e"]
MORTAR = ["#3d3833", "#48423c", "#524c45"]
SOOT = ["#3b2b24", "#46322a"]


def old_brick(seed, soot=0.0, salt=False, damp=False):
    """Four courses of stretcher bond: bricks 7 x 3 with a 1 px mortar joint, each brick its own shade, worn edges."""
    rng = random.Random(seed)
    img = Image.new("RGBA", (16, 16))
    for row in range(4):
        y0 = row * 4
        off = 0 if row % 2 == 0 else 4
        for y in range(y0, y0 + 4):
            for x in range(16):
                img.putpixel((x, y), hexc(MORTAR[1] if rng.random() < 0.75 else MORTAR[rng.choice((0, 2))]))
        for b in range(-1, 3):
            bx = b * 8 + off
            base = rng.choices(range(1, 5), [2, 4, 4, 2])[0]
            sooty = rng.random() < soot
            for y in range(y0, y0 + 3):
                for x in range(bx, bx + 7):
                    if not 0 <= x < 16:
                        continue
                    k = base + rng.choice((-1, 0, 0, 0, 1))
                    k = max(0, min(4, k))
                    c = BRICK[k]
                    if sooty:
                        c = SOOT[1] if rng.random() < 0.7 else SOOT[0]
                    if y == y0 and rng.random() < 0.35:  # the top edge catches a little light
                        c = BRICK[min(4, k + 1)] if not sooty else SOOT[1]
                    if (x == bx or x == bx + 6) and y == y0 + 2 and rng.random() < 0.5:  # chipped corner
                        c = MORTAR[1]
                    img.putpixel((x, y), hexc(c))
    if salt:  # white salt bloom along a joint, low down
        y = rng.choice((11, 15))
        for x in range(rng.randrange(0, 6), rng.randrange(9, 16)):
            if rng.random() < 0.6:
                img.putpixel((x, y), hexc("#9a948a" if rng.random() < 0.6 else "#b3ada2"))
    if damp:  # a dark wet streak down the wall
        sx = rng.randrange(2, 13)
        for y in range(rng.randrange(0, 5), 16):
            for dx in (0, 1):
                if rng.random() < 0.7:
                    r, g, b, a = img.getpixel((sx + dx, y))
                    img.putpixel((sx + dx, y), (int(r * 0.72), int(g * 0.72), int(b * 0.72), 255))
    return img


save(old_brick(101), "old_brick")
save(old_brick(102, soot=0.18), "old_brick_sooty")
save(old_brick(103, salt=True), "old_brick_salt")
save(old_brick(104, damp=True), "old_brick_damp")
for n in ("old_brick", "old_brick_sooty", "old_brick_salt", "old_brick_damp"):
    cube_all(n)
variants("old_brick", ["old_brick", "old_brick_sooty", "old_brick_salt", "old_brick_damp"], [6, 3, 1, 2])

# stairs: vanilla brick_stairs' blockstate with our models
for kind, parent in (("", "stairs"), ("_inner", "inner_stairs"), ("_outer", "outer_stairs")):
    model("old_brick_stairs" + kind, {"parent": "minecraft:block/" + parent,
                                      "textures": {"bottom": NS + "old_brick", "top": NS + "old_brick", "side": NS + "old_brick"}})
with open(os.path.join(VANILLA, "blockstates/brick_stairs.json")) as f:
    stairs = f.read().replace("minecraft:block/brick_stairs", NS + "old_brick_stairs")
with open(os.path.join(BS, "old_brick_stairs.json"), "w") as f:
    f.write(stairs)
item("old_brick_stairs", NS + "old_brick_stairs")

# setts: squared stone blocks in rows, dark grime in the joints
SETT = ["#45403a", "#4f4942", "#59534b", "#625c53", "#6b645a"]
JOINT = ["#26231f", "#2e2a26"]


def setts(seed, puddle=False):
    rng = random.Random(seed)
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            img.putpixel((x, y), hexc(JOINT[rng.randrange(2)]))
    for row in range(4):
        y0 = row * 4
        x = -rng.randrange(0, 4)
        while x < 16:
            w = rng.choice((4, 5, 5, 6))
            base = rng.choices(range(1, 4), [3, 4, 2])[0]
            for yy in range(y0, y0 + 3):
                for xx in range(x, x + w - 1):
                    if 0 <= xx < 16:
                        k = max(0, min(4, base + rng.choice((-1, 0, 0, 1))))
                        if yy == y0 and rng.random() < 0.4:
                            k = min(4, k + 1)  # worn tops catch the light
                        img.putpixel((xx, yy), hexc(SETT[k]))
            x += w
    if puddle:
        cx, cy = rng.randrange(4, 12), rng.randrange(4, 12)
        for y in range(16):
            for x in range(16):
                if ((x - cx) ** 2 + (y - cy) ** 2 * 1.6) ** 0.5 < 3.4:
                    r, g, b, a = img.getpixel((x, y))
                    img.putpixel((x, y), (int(r * 0.7), int(g * 0.72), int(b * 0.78), 255))
        img.putpixel((cx - 1, cy - 1), hexc("#7d7b78"))
    return img


save(setts(111), "brick_setts")
save(setts(112), "brick_setts_b")
save(setts(113, puddle=True), "brick_setts_wet")
for n in ("brick_setts", "brick_setts_b", "brick_setts_wet"):
    cube_all(n)
blockstate("brick_setts", {"variants": {"": [
    {"model": NS + "brick_setts", "weight": 5}, {"model": NS + "brick_setts", "y": 180, "weight": 3},
    {"model": NS + "brick_setts_b", "weight": 4}, {"model": NS + "brick_setts_b", "y": 180, "weight": 3},
    {"model": NS + "brick_setts_wet", "weight": 1}]}})
item("brick_setts", NS + "brick_setts")

# ---------------------------------------------------------------- the gas lamp
BRASS = ["#3b2c18", "#4d3a1f", "#624a27", "#7a5e32"]


def gas_parts():
    frame = Image.new("RGBA", (16, 16))
    rng = random.Random(120)
    for y in range(16):
        for x in range(16):
            frame.putpixel((x, y), hexc(BRASS[1 + (rng.random() < 0.3)] if (x + y) % 5 else BRASS[0]))
    save(frame, "gas_lamp_frame")

    def glass(lit):
        img = Image.new("RGBA", (16, 16))
        for y in range(16):
            for x in range(16):
                edge = x in (0, 15) or y in (0, 15)
                mull = x == 8
                if edge or mull:
                    img.putpixel((x, y), hexc(BRASS[2] if not (x == 0 or y == 0) else BRASS[3]))
                elif lit:
                    d = abs(x - 8) + abs(y - 9) * 0.7
                    c = "#ffd890" if d < 3 else "#f0b057" if d < 6 else "#d08a3a"
                    img.putpixel((x, y), hexc(c))
                else:
                    img.putpixel((x, y), hexc("#3a3a33" if (x * 3 + y) % 7 else "#4a4a40"))
        return img

    save(glass(True), "gas_lamp_glass_lit")
    save(glass(False), "gas_lamp_glass_dead")


gas_parts()


def box(fr, to, tex, emit=False, uv=None):
    faces = {}
    for d in ("north", "south", "east", "west", "up", "down"):
        f = {"texture": tex}
        if uv:
            f["uv"] = uv
        faces[d] = f
    e = {"from": fr, "to": to, "faces": faces}
    if emit:
        e["light_emission"] = 15
        e["shade_direction_override"] = "up"
    return e


for state in ("lit", "dead"):
    model("gas_lamp_" + state, {
        "parent": "minecraft:block/block",
        "textures": {"particle": NS + "gas_lamp_frame", "f": NS + "gas_lamp_frame", "g": NS + "gas_lamp_glass_" + state},
        "elements": [
            box([6, 9, 15], [10, 12, 16], "#f", uv=[0, 0, 4, 3]),        # wall plate
            box([7.5, 10, 11], [8.5, 11, 15], "#f", uv=[0, 0, 1, 4]),     # arm
            box([7.5, 9, 10.5], [8.5, 11, 11.5], "#f", uv=[0, 0, 1, 2]),  # drop
            box([5.5, 8, 7.5], [10.5, 9, 12.5], "#f", uv=[0, 0, 5, 5]),   # cap
            box([6, 3, 8], [10, 8, 12], "#g", emit=state == "lit", uv=[4, 4, 12, 14]),  # glass
            box([6.5, 2, 8.5], [9.5, 3, 11.5], "#f", uv=[0, 0, 3, 3]),    # base
        ]})
blockstate("gas_lamp", {"variants": {
    f"facing={f},lit={l}": ({"model": NS + "gas_lamp_" + ("lit" if l == "true" else "dead")} | ({"y": r} if r else {}))
    for f, r in (("north", 0), ("east", 90), ("south", 180), ("west", 270)) for l in ("true", "false")}})
item("gas_lamp", NS + "gas_lamp_lit")

# ---------------------------------------------------------------- concretes
SUMP = ["#474a46", "#4f524d", "#575a54", "#5f625b", "#686b63"]
MOULD = ["#2f3a2c", "#384630"]
SOOTED = ["#262422", "#2e2b28", "#363330", "#3f3b37", "#4a4641"]
FROST = ["#7b8387", "#858d91", "#8f979b", "#99a1a5", "#a3abaf"]
ICE = ["#bccad2", "#d7e2e8", "#eef4f7"]
FLOOR_COLD = ["#5f666a", "#687074", "#71797d", "#7a8286"]


def stains(img, rng, n, ramp, run=(0, 16), width=1):
    for _ in range(n):
        sx = rng.randrange(1, 15)
        for y in range(rng.randrange(*run), 16):
            for dx in range(width):
                if rng.random() < 0.75 and sx + dx < 16:
                    img.putpixel((sx + dx, y), hexc(ramp[rng.randrange(len(ramp))]))


def sump(seed, mould=0, drips=1):
    rng = random.Random(seed)
    img = blotches(rng, SUMP, [1, 3, 5, 3, 1])
    stains(img, rng, drips, SUMP[:2], run=(0, 6))
    for _ in range(mould):  # a patch of black-green mould
        cx, cy = rng.randrange(2, 14), rng.randrange(2, 14)
        for y in range(cy - 2, cy + 3):
            for x in range(cx - 3, cx + 4):
                if 0 <= x < 16 and 0 <= y < 16 and rng.random() < 0.55 - 0.08 * (abs(x - cx) + abs(y - cy)):
                    img.putpixel((x, y), hexc(MOULD[rng.randrange(2)]))
    return img


save(sump(201), "sump_concrete")
save(sump(202, mould=1), "sump_concrete_mould")
save(sump(203, drips=3), "sump_concrete_drips")
for n in ("sump_concrete", "sump_concrete_mould", "sump_concrete_drips"):
    cube_all(n)
variants("sump_concrete", ["sump_concrete", "sump_concrete_mould", "sump_concrete_drips"], [6, 2, 3])


def sooty(seed, streak=False, bare=0):
    rng = random.Random(seed)
    img = blotches(rng, SOOTED, [2, 4, 5, 3, 1], blob=0.65)
    for _ in range(bare):  # a scrape back to grey concrete
        x, y = rng.randrange(0, 12), rng.randrange(2, 14)
        for k in range(rng.randrange(2, 5)):
            if x + k < 16:
                img.putpixel((x + k, y), hexc("#6a6b67" if rng.random() < 0.6 else "#5d5e5a"))
    if streak:  # soot licked up from below
        sx = rng.randrange(3, 12)
        for y in range(16):
            for dx in range(-1, 2):
                if rng.random() < 0.3 + y * 0.03 and 0 <= sx + dx < 16:
                    img.putpixel((sx + dx, y), hexc(SOOTED[0]))
    return img


save(sooty(211), "sooty_concrete")
save(sooty(212, bare=2), "sooty_concrete_scraped")
save(sooty(213, streak=True), "sooty_concrete_streak")
for n in ("sooty_concrete", "sooty_concrete_scraped", "sooty_concrete_streak"):
    cube_all(n)
variants("sooty_concrete", ["sooty_concrete", "sooty_concrete_scraped", "sooty_concrete_streak"], [6, 2, 2])


def frost(img, rng, n, ramp=ICE, edge=True):
    """Rime: a pale crust grown in from the top edge (walls) or soft pale patches (floors), a few glints."""
    if edge:
        depth = [max(0, int(n * 0.6 + rng.random() * 2 - (abs(x - 8) > 5))) for x in range(16)]
        for x in range(16):
            for y in range(depth[x]):
                k = 0 if y == depth[x] - 1 else 1 if rng.random() < 0.7 else 0
                img.putpixel((x, y), hexc(ramp[k]))
    else:
        for _ in range(n):
            cx, cy = rng.randrange(16), rng.randrange(16)
            for y in range(cy - 2, cy + 3):
                for x in range(cx - 3, cx + 4):
                    if (x - cx) ** 2 / 9 + (y - cy) ** 2 / 4 <= 1 and rng.random() < 0.75:
                        r, g, b, a = img.getpixel((x % 16, y % 16))
                        img.putpixel((x % 16, y % 16), (min(255, r + 24), min(255, g + 28), min(255, b + 32), 255))
    for _ in range(max(1, n // 2)):
        img.putpixel((rng.randrange(16), rng.randrange(16 if not edge else 6)), hexc(ramp[2]))


def frosted(seed, n):
    rng = random.Random(seed)
    img = blotches(rng, FROST, [1, 3, 5, 3, 1])
    frost(img, rng, n)
    return img


save(frosted(221, 2), "frosted_tunnel_concrete")
save(frosted(222, 5), "frosted_tunnel_concrete_heavy")
save(frosted(223, 0), "frosted_tunnel_concrete_bare")
for n in ("frosted_tunnel_concrete", "frosted_tunnel_concrete_heavy", "frosted_tunnel_concrete_bare"):
    cube_all(n)
variants("frosted_tunnel_concrete", ["frosted_tunnel_concrete", "frosted_tunnel_concrete_heavy", "frosted_tunnel_concrete_bare"], [3, 1, 6])


def frosted_floor(seed, n):
    rng = random.Random(seed)
    img = blotches(rng, FLOOR_COLD, [2, 5, 4, 1])
    frost(img, rng, n, edge=False)
    return img


save(frosted_floor(231, 2), "frosted_tunnel_floor")
save(frosted_floor(232, 6), "frosted_tunnel_floor_rime")
for n in ("frosted_tunnel_floor", "frosted_tunnel_floor_rime"):
    cube_all(n)
blockstate("frosted_tunnel_floor", {"variants": {"": [
    {"model": NS + "frosted_tunnel_floor", "weight": 4}, {"model": NS + "frosted_tunnel_floor", "y": 90, "weight": 3},
    {"model": NS + "frosted_tunnel_floor_rime", "weight": 2}, {"model": NS + "frosted_tunnel_floor_rime", "y": 180, "weight": 1}]}})
item("frosted_tunnel_floor", NS + "frosted_tunnel_floor")

# ---------------------------------------------------------------- the ember vent: louvres with the fire behind
IRON = ["#232325", "#2c2d2f", "#36373a", "#414346", "#4d4f53"]
EMBER = ["#7a1e0c", "#a8320f", "#d45514", "#f08a2a", "#ffc25a"]


def ember_parts():
    rng = random.Random(240)
    louvre = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            frame = x in (0, 1, 14, 15) or y in (0, 1, 14, 15)
            slat = (y - 2) % 3 != 2
            if frame:
                c = IRON[3] if (x in (0, 1) or y in (0, 1)) else IRON[1]
                if (x, y) in ((1, 1), (14, 1), (1, 14), (14, 14)):
                    c = IRON[4]  # bolts
                louvre.putpixel((x, y), hexc(c))
            elif slat:
                c = IRON[2] if (y - 2) % 3 == 0 else IRON[1]
                if rng.random() < 0.08:
                    c = "#4d3125"  # scorched rust
                louvre.putpixel((x, y), hexc(c))
    save(louvre, "ember_vent")
    glow = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            d = abs(x - 7.5) / 8 + abs(y - 9) / 9
            k = 4 if d < 0.35 else 3 if d < 0.65 else 2 if d < 0.95 else 1
            if rng.random() < 0.2:
                k = max(0, k - 1)
            glow.putpixel((x, y), hexc(EMBER[k]))
    save(glow, "ember_vent_glow")


ember_parts()
model("ember_vent", {
    "parent": "minecraft:block/block",
    "textures": {"particle": NS + "ember_vent", "v": NS + "ember_vent", "g": NS + "ember_vent_glow", "s": NS + "sooty_concrete"},
    "elements": [
        {"from": [0.5, 0.5, 0.5], "to": [15.5, 15.5, 15.5], "light_emission": 15,
         "faces": {d: {"texture": "#g", "uv": [0.5, 0.5, 15.5, 15.5]} for d in ("north", "south", "east", "west")}},
        {"from": [0, 0, 0], "to": [16, 16, 16],
         "faces": {**{d: {"texture": "#v", "cullface": d} for d in ("north", "south", "east", "west")},
                   "up": {"texture": "#s", "cullface": "up"}, "down": {"texture": "#s", "cullface": "down"}}},
    ]})
blockstate("ember_vent", {"variants": {"": {"model": NS + "ember_vent"}}})
item("ember_vent", NS + "ember_vent")

# ---------------------------------------------------------------- the crawlspace slab (tunnel concrete)
model("tunnel_concrete_slab", {"parent": "minecraft:block/slab",
                               "textures": {"bottom": NS + "tunnel_concrete", "top": NS + "tunnel_concrete", "side": NS + "tunnel_concrete"}})
model("tunnel_concrete_slab_top", {"parent": "minecraft:block/slab_top",
                                   "textures": {"bottom": NS + "tunnel_concrete", "top": NS + "tunnel_concrete", "side": NS + "tunnel_concrete"}})
blockstate("tunnel_concrete_slab", {"variants": {
    "type=bottom": {"model": NS + "tunnel_concrete_slab"},
    "type=top": {"model": NS + "tunnel_concrete_slab_top"},
    "type=double": {"model": NS + "tunnel_concrete"}}})
item("tunnel_concrete_slab", NS + "tunnel_concrete_slab")

# ---------------------------------------------------------------- the service ladder: two steel rails, square rungs
STEEL = ["#3a3c3f", "#4a4d51", "#5b5f63", "#6d7176"]


def ladder():
    rng = random.Random(250)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in (2, 3, 12, 13):
            c = STEEL[3] if x in (2, 12) else STEEL[1]
            if rng.random() < 0.07:
                c = "#5a3e2c"
            img.putpixel((x, y), hexc(c))
    for ry in (1, 5, 9, 13):
        for x in range(4, 12):
            img.putpixel((x, ry), hexc(STEEL[2] if rng.random() > 0.1 else "#5a3e2c"))
            img.putpixel((x, ry + 1), hexc(STEEL[0]))
    return img


save(ladder(), "service_ladder")
model("service_ladder", {"parent": "minecraft:block/ladder", "textures": {"particle": NS + "service_ladder", "texture": NS + "service_ladder"}})
blockstate("service_ladder", {"variants": {
    f"facing={f}": ({"model": NS + "service_ladder"} | ({"y": r} if r else {}))
    for f, r in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}})
with open(os.path.join(ITEMS, "service_ladder.json"), "w") as f:
    json.dump({"model": {"type": "minecraft:model", "model": "backrooms:item/service_ladder"}}, f, indent=2)
os.makedirs(os.path.join(ROOT, "models/item"), exist_ok=True)
with open(os.path.join(ROOT, "models/item/service_ladder.json"), "w") as f:
    json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": NS + "service_ladder"}}, f, indent=1)
print("ok")
