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
ICE = ["#c4d6e2", "#dfeaf2", "#f7fbfe"]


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


CHILL = ["#5b666d", "#606b72", "#657077", "#6a757c"]
RIME = (222, 233, 240)


def mix(c, t, k):
    return tuple(int(c[i] + (t[i] - c[i]) * k) for i in range(3)) + (255,)


def rimed(seed, top, bottom, edge=0):
    """Chilled concrete, low contrast, under a rime that is TOP thick (0..1 cover) at the block's top and thins smoothly
    to BOTTOM at its foot; EDGE rows at the top are a solid crust with a soft, uneven lower edge. Two or three glints."""
    rng = random.Random(seed)
    img = blotches(rng, CHILL, [2, 4, 4, 2], blob=0.7)
    lip = [edge + (rng.random() < 0.5) if edge else 0 for _ in range(16)]
    for y in range(16):
        k = top + (bottom - top) * (y / 15)
        for x in range(16):
            c = img.getpixel((x, y))
            if y < lip[x]:
                img.putpixel((x, y), mix(c, RIME, 0.92))
                continue
            kk = max(0.0, min(1.0, k + (rng.random() - 0.5) * 0.18))
            img.putpixel((x, y), mix(c, RIME, kk * 0.8))
    if edge:  # a glint or two in the crust
        for _ in range(rng.randrange(1, 3)):
            img.putpixel((rng.randrange(16), rng.randrange(edge + 1)), hexc("#f4f9fc"))
    return img


# the wall's upper row: crust along the top, thinning down; the row under it: what's left of the rime, fading out
for i, seed in enumerate((221, 222, 223)):
    save(rimed(seed, 0.85, 0.35, edge=3), "frosted_tunnel_concrete" + ("", "_heavy", "_bare")[i])
for n in ("frosted_tunnel_concrete", "frosted_tunnel_concrete_heavy", "frosted_tunnel_concrete_bare"):
    cube_all(n)
variants("frosted_tunnel_concrete", ["frosted_tunnel_concrete", "frosted_tunnel_concrete_heavy", "frosted_tunnel_concrete_bare"], [1, 1, 1])
for i, seed in enumerate((224, 225)):
    save(rimed(seed, 0.33, 0.02), "frosted_tunnel_concrete_low" + ("", "_b")[i])
    cube_all("frosted_tunnel_concrete_low" + ("", "_b")[i])
variants("frosted_tunnel_concrete_low", ["frosted_tunnel_concrete_low", "frosted_tunnel_concrete_low_b"], [1, 1])
# the ceiling: an even pale rime all over
for i, seed in enumerate((226, 227)):
    save(rimed(seed, 0.72, 0.72), "frosted_tunnel_ceiling" + ("", "_b")[i])
    cube_all("frosted_tunnel_ceiling" + ("", "_b")[i])
variants("frosted_tunnel_ceiling", ["frosted_tunnel_ceiling", "frosted_tunnel_ceiling_b"], [1, 1])


def frosted_floor(seed, n):
    """Chilled floor with a few soft rime patches (feathered, never stark)."""
    rng = random.Random(seed)
    img = blotches(rng, CHILL, [3, 4, 3, 1], blob=0.7)
    for _ in range(n):
        cx, cy, rx, ry = rng.randrange(16), rng.randrange(16), rng.uniform(2.5, 4.5), rng.uniform(1.8, 3)
        for y in range(16):
            for x in range(16):
                dx, dy = min(abs(x - cx), 16 - abs(x - cx)), min(abs(y - cy), 16 - abs(y - cy))
                d = (dx / rx) ** 2 + (dy / ry) ** 2
                if d < 1:
                    img.putpixel((x, y), mix(img.getpixel((x, y)), RIME, (1 - d) * 0.35))
    return img


save(frosted_floor(231, 2), "frosted_tunnel_floor")
save(frosted_floor(232, 4), "frosted_tunnel_floor_rime")
for n in ("frosted_tunnel_floor", "frosted_tunnel_floor_rime"):
    cube_all(n)
blockstate("frosted_tunnel_floor", {"variants": {"": [
    {"model": NS + "frosted_tunnel_floor", "weight": 4}, {"model": NS + "frosted_tunnel_floor", "y": 90, "weight": 3},
    {"model": NS + "frosted_tunnel_floor_rime", "weight": 2}, {"model": NS + "frosted_tunnel_floor_rime", "y": 180, "weight": 1}]}})
item("frosted_tunnel_floor", NS + "frosted_tunnel_floor")

# ---------------------------------------------------------------- steam haze: a soft round puff, white, alpha falling off
def haze():
    """64 px so its mip levels stay round. The particle shader drops anything under 10% opacity, so the puff is drawn at
    up to ~30% and its edge lands where it is already faint."""
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    rng = random.Random(281)
    for y in range(64):
        for x in range(64):
            d = ((x - 31.5) ** 2 + (y - 31.5) ** 2) ** 0.5 / 32
            a = max(0.0, 1 - d) ** 1.6 * (0.95 + rng.random() * 0.05)
            img.putpixel((x, y), (255, 255, 255, int(a * 255)))
    return img


os.makedirs(os.path.join(ROOT, "textures/particle"), exist_ok=True)
haze().save(os.path.join(ROOT, "textures/particle/steam_haze.png"))
os.makedirs(os.path.join(ROOT, "particles"), exist_ok=True)
with open(os.path.join(ROOT, "particles/steam_haze.json"), "w") as f:
    json.dump({"textures": ["backrooms:steam_haze"]}, f, indent=1)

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

# ---------------------------------------------------------------- the Old brick crawlspace slab
model("old_brick_slab", {"parent": "minecraft:block/slab",
                         "textures": {"bottom": NS + "old_brick", "top": NS + "old_brick", "side": NS + "old_brick"}})
model("old_brick_slab_top", {"parent": "minecraft:block/slab_top",
                             "textures": {"bottom": NS + "old_brick", "top": NS + "old_brick", "side": NS + "old_brick"}})
blockstate("old_brick_slab", {"variants": {
    "type=bottom": {"model": NS + "old_brick_slab"},
    "type=top": {"model": NS + "old_brick_slab_top"},
    "type=double": {"model": NS + "old_brick"}}})
item("old_brick_slab", NS + "old_brick_slab")

# ---------------------------------------------------------------- the pipe-hop main: a big rusted cast-iron pipe
IRON = ["#2b2724", "#35302b", "#403933", "#4b433b", "#585046"]
RUST = ["#5e321c", "#7a4224", "#94552d", "#a8673a"]


def rusted_main(seed):
    """Length along u. Rows are round the pipe: a lit band on top (rows 3-5), shade below, rust blooming out of the
    seams and running down; a seam with rivets."""
    rng = random.Random(seed)
    img = blotches(rng, IRON, [1, 3, 4, 3, 1])
    for x in range(16):
        for y in (3, 4, 5):
            r, g, b, a = img.getpixel((x, y))
            img.putpixel((x, y), (min(255, r + 22), min(255, g + 18), min(255, b + 14), 255))
        for y in (13, 14, 15):
            r, g, b, a = img.getpixel((x, y))
            img.putpixel((x, y), (int(r * 0.75), int(g * 0.75), int(b * 0.75), 255))
    for _ in range(5):  # rust blooms
        cx, cy = rng.randrange(16), rng.randrange(16)
        for y in range(cy - 1, cy + 2):
            for x in range(cx - 2, cx + 3):
                if rng.random() < 0.65:
                    img.putpixel((x % 16, y % 16), hexc(RUST[rng.randrange(3)]))
    for _ in range(3):  # streaks running down
        x = rng.randrange(16)
        for y in range(rng.randrange(6, 10), 16):
            if rng.random() < 0.75:
                img.putpixel((x, y), hexc(RUST[rng.randrange(2)]))
    for x in range(16):  # a seam along the length with rivets
        img.putpixel((x, 9), hexc(IRON[0]))
    for x in (1, 6, 11):
        img.putpixel((x, 8), hexc(IRON[4]))
        img.putpixel((x, 10), hexc(RUST[1]))
    return img


def flange(seed):
    rng = random.Random(seed)
    img = blotches(rng, IRON, [2, 4, 3, 1, 0])
    for (x, y) in ((2, 2), (13, 2), (2, 13), (13, 13), (7, 1), (8, 14), (1, 7), (14, 8)):
        img.putpixel((x, y), hexc(IRON[4]))
        img.putpixel(((x + 1) % 16, y), hexc(RUST[2]))
    for _ in range(14):
        img.putpixel((rng.randrange(16), rng.randrange(16)), hexc(RUST[rng.randrange(3)]))
    return img


save(rusted_main(261), "rusted_main")
save(rusted_main(262), "rusted_main_b")
save(flange(263), "rusted_main_flange")


def main_body(tex):
    """An octagon 12 across running along z, sitting 1 px off the bottom: three boxes."""
    out = []
    for fr, to in (([2, 3, 0], [14, 12, 16]), ([4, 1, 0], [12, 14, 16]), ([3, 2, 0], [13, 13, 16])):
        faces = {}
        for d in ("east", "west"):
            faces[d] = {"texture": tex, "uv": [0, 0, 16, 16]}
        for d in ("up", "down"):
            faces[d] = {"texture": tex, "uv": [0, 0, 16, 16], "rotation": 90}
        faces["north"] = {"texture": "#f", "cullface": "north"}
        faces["south"] = {"texture": "#f", "cullface": "south"}
        out.append({"from": fr, "to": to, "faces": faces})
    return out


for name, tex in (("rusted_main", "rusted_main"), ("rusted_main_b", "rusted_main_b")):
    model(name, {"parent": "minecraft:block/block",
                 "textures": {"particle": NS + "rusted_main", "p": NS + tex, "f": NS + "rusted_main_flange"},
                 "elements": main_body("#p")})
model("rusted_main_flanged", {"parent": "minecraft:block/block",
                              "textures": {"particle": NS + "rusted_main", "p": NS + "rusted_main", "f": NS + "rusted_main_flange"},
                              "elements": main_body("#p") + [box([1, 0, 0], [15, 15, 2], "#f")]})
blockstate("rusted_main", {"variants": {
    f"axis={a}": [{"model": NS + m, "weight": w} | ({"y": 90} if a == "x" else {}) | ({"y": 270 if a == "x" else 180} if m == "rusted_main_flanged" and flip else {})
                  for m, w, flip in (("rusted_main", 4, False), ("rusted_main_b", 3, False), ("rusted_main_flanged", 1, False), ("rusted_main_flanged", 1, True))]
    for a in ("x", "z")}})
item("rusted_main", NS + "rusted_main_flanged")

# ---------------------------------------------------------------- icicles under the Cold mains' ceilings
def icicle_tex():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            k = 2 if x % 4 == 1 else 1 if x % 4 == 2 else 0
            img.putpixel((x, y), hexc(ICE[k]))
    return img


save(icicle_tex(), "icicles")
ICICLES = [((3, 4), 7), ((7, 9), 11), ((11, 5), 6), ((5, 11), 4), ((10, 12), 9), ((13, 8), 3)]


def icicles(sel):
    els = []
    for i in sel:
        (x, z), ln = ICICLES[i]
        els.append({"from": [x, 16 - ln, z], "to": [x + 1, 16, z + 1],
                    "faces": {d: {"texture": "#i", "uv": [x % 16, 0, x % 16 + 1, ln]} for d in ("north", "south", "east", "west")}
                    | {"down": {"texture": "#i", "uv": [0, 0, 1, 1]}}})
        if ln >= 6:  # a fatter root
            els.append({"from": [x - 0.5, 16 - min(3, ln), z - 0.5], "to": [x + 1.5, 16, z + 1.5],
                        "faces": {d: {"texture": "#i", "uv": [0, 0, 2, 3]} for d in ("north", "south", "east", "west", "down")}})
    return els


model("icicles", {"parent": "minecraft:block/block", "textures": {"particle": NS + "icicles", "i": NS + "icicles"},
                  "ambientocclusion": False, "elements": icicles(range(6))})
model("icicles_few", {"parent": "minecraft:block/block", "textures": {"particle": NS + "icicles", "i": NS + "icicles"},
                      "ambientocclusion": False, "elements": icicles([1, 2, 4])})
blockstate("icicles", {"variants": {"": [{"model": NS + "icicles"}, {"model": NS + "icicles", "y": 90},
                                         {"model": NS + "icicles_few"}, {"model": NS + "icicles_few", "y": 180}]}})
item("icicles", NS + "icicles")
print("ok")
