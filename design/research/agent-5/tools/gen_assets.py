#!/usr/bin/env python3
"""Writes backrooms_l1 models, blockstates, item definitions, lang, loot tables and tags.
Re-run after any change: python3 tools/gen_assets.py
"""
import json
import os

NS = "backrooms_l1"
RES = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src/main/resources"))
ASSETS = os.path.join(RES, "assets", NS)
DATA = os.path.join(RES, "data")


def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as fh:
        json.dump(obj, fh, indent=2)
        fh.write("\n")


def model(name, obj):
    write(os.path.join(ASSETS, "models/block", name + ".json"), obj)


def blockstate(name, obj):
    write(os.path.join(ASSETS, "blockstates", name + ".json"), obj)


def item(name, model_id):
    write(os.path.join(ASSETS, "items", name + ".json"),
          {"model": {"type": "minecraft:model", "model": model_id}})


def tex(name):
    return f"{NS}:block/{name}"


def mid(name):
    return f"{NS}:block/{name}"


def box(frm, to, faces, **extra):
    e = {"from": frm, "to": to, "faces": faces}
    e.update(extra)
    return e


# ------------------------------------------------------------------ concrete
def concrete():
    floors = [("concrete_floor", 6), ("concrete_floor_2", 6),
              ("concrete_floor_cracked", 1), ("concrete_floor_stained", 1)]
    walls = [("concrete_wall", 6), ("concrete_wall_2", 6),
             ("concrete_wall_ties", 1), ("concrete_wall_streaked", 1)]
    for block, variants in (("concrete_floor", floors), ("concrete_wall", walls)):
        entries = []
        for name, weight in variants:
            model(name, {"parent": "minecraft:block/cube_all", "textures": {"all": tex(name)}})
            for y in (0, 90, 180, 270):
                v = {"model": mid(name), "weight": weight}
                if y:
                    v["y"] = y
                entries.append(v)
        blockstate(block, {"variants": {"": entries}})
        item(block, mid(block))


# ------------------------------------------------------------------ crate
def crate():
    model("supply_crate", {
        "parent": "minecraft:block/orientable_with_bottom",
        "textures": {
            "front": tex("supply_crate_front"),
            "side": tex("supply_crate_side"),
            "top": tex("supply_crate_top"),
            "bottom": tex("supply_crate_top"),
        },
    })
    ys = {"north": 0, "east": 90, "south": 180, "west": 270}
    blockstate("supply_crate", {"variants": {
        f"facing={f}": ({"model": mid("supply_crate"), "y": y} if y else {"model": mid("supply_crate")})
        for f, y in ys.items()}})
    item("supply_crate", mid("supply_crate"))


# ------------------------------------------------------------------ lamp
def lamp():
    """Hangs from the block above: ceiling plate, conduit stem, enamelled shade,
    a bulb under the shade inside a wire guard."""
    glow = {"light_emission": 15}
    down_up = {"shade_direction_override": "up"}

    def metal_box(frm, to, uv_x=0, uv_y=0):
        w, h, d = to[0] - frm[0], to[1] - frm[1], to[2] - frm[2]
        side = lambda a: [uv_x, uv_y, uv_x + a, uv_y + h]
        return box(frm, to, {
            "north": {"uv": side(w), "texture": "#metal"},
            "south": {"uv": side(w), "texture": "#metal"},
            "west": {"uv": side(d), "texture": "#metal"},
            "east": {"uv": side(d), "texture": "#metal"},
            "up": {"uv": [uv_x, uv_y, uv_x + w, uv_y + d], "texture": "#metal"},
            "down": {"uv": [uv_x, uv_y, uv_x + w, uv_y + d], "texture": "#metal"},
        })

    plate = metal_box([5, 15, 5], [11, 16, 11], 0, 0)
    plate["faces"]["up"]["cullface"] = "up"
    stem = metal_box([7, 12, 7], [9, 15, 9], 10, 0)
    cap = metal_box([6, 11, 6], [10, 12, 10], 0, 6)
    upper = metal_box([4, 10, 4], [12, 11, 12], 6, 6)
    body = metal_box([3, 9, 3], [13, 10, 13], 3, 3)
    del body["faces"]["down"]
    del upper["faces"]["down"]
    rim = box([2, 8, 2], [14, 9, 14], {
        "north": {"uv": [0, 14, 12, 15], "texture": "#metal"},
        "south": {"uv": [0, 14, 12, 15], "texture": "#metal"},
        "west": {"uv": [0, 15, 12, 16], "texture": "#metal"},
        "east": {"uv": [0, 15, 12, 16], "texture": "#metal"},
        "up": {"uv": [2, 2, 14, 14], "texture": "#metal"},
        "down": {"uv": [2, 2, 14, 14], "texture": "#reflector"},
    })
    socket = metal_box([7, 7, 7], [9, 8, 9], 12, 0)
    bulb_faces = {f: {"uv": [0, 0, 4, 4], "texture": "#bulb"} for f in ("north", "south", "west", "east")}
    bulb_faces["down"] = {"uv": [4, 0, 8, 4], "texture": "#bulb"}
    bulb = box([6, 3, 6], [10, 7, 10], bulb_faces)

    # Wire guard: zero-thickness planes with both faces so the far side shows through.
    cage = []
    lo, hi, y0, y1 = 4.5, 11.5, 2, 8
    side_uv = [0, 0, 7, 6]
    cage.append(box([lo, y0, lo], [hi, y1, lo], {"north": {"uv": side_uv, "texture": "#cage"},
                                                  "south": {"uv": side_uv, "texture": "#cage"}}))
    cage.append(box([lo, y0, hi], [hi, y1, hi], {"north": {"uv": side_uv, "texture": "#cage"},
                                                  "south": {"uv": side_uv, "texture": "#cage"}}))
    cage.append(box([lo, y0, lo], [lo, y1, hi], {"west": {"uv": side_uv, "texture": "#cage"},
                                                  "east": {"uv": side_uv, "texture": "#cage"}}))
    cage.append(box([hi, y0, lo], [hi, y1, hi], {"west": {"uv": side_uv, "texture": "#cage"},
                                                  "east": {"uv": side_uv, "texture": "#cage"}}))
    cage.append(box([lo, y0, lo], [hi, y0, hi], {"up": {"uv": [0, 8, 7, 15], "texture": "#cage"},
                                                  "down": {"uv": [0, 8, 7, 15], "texture": "#cage"}}))

    def lamp_model(bulb_tex, lit):
        b = json.loads(json.dumps(bulb))
        r = json.loads(json.dumps(rim))
        if lit:
            b.update(glow)
            b.update(down_up)
            r.update(down_up)
        return {
            "parent": "minecraft:block/block",
            "ambientocclusion": False,
            "textures": {
                "particle": tex("caged_lamp_metal"),
                "metal": tex("caged_lamp_metal"),
                "reflector": tex("caged_lamp_reflector"),
                "cage": tex("caged_lamp_cage"),
                "bulb": tex(bulb_tex),
            },
            "elements": [plate, stem, cap, upper, body, r, socket, b] + cage,
        }

    model("caged_lamp", lamp_model("caged_lamp_bulb", True))
    model("caged_lamp_2", lamp_model("caged_lamp_bulb_2", True))
    model("caged_lamp_3", lamp_model("caged_lamp_bulb_3", True))
    model("caged_lamp_off", lamp_model("caged_lamp_bulb_off", False))
    blockstate("caged_lamp", {"variants": {
        "lit=true": [{"model": mid("caged_lamp")}, {"model": mid("caged_lamp_2")},
                     {"model": mid("caged_lamp_3")}],
        "lit=false": {"model": mid("caged_lamp_off")},
    }})
    item("caged_lamp", mid("caged_lamp"))


# ------------------------------------------------------------------ shelf
def shelf():
    """Facing north = mounted on the wall to its south (like a ladder). A pressed-steel
    board with a turned-down front lip on an angle bracket, holding 0-2 small crates."""
    s = "#steel"

    def faces(w, h, d, uv=(0, 0), skip=(), cull=None):
        u, v = uv
        out = {
            "north": {"uv": [u, v, u + w, v + h]},
            "south": {"uv": [u, v, u + w, v + h]},
            "west": {"uv": [u, v, u + d, v + h]},
            "east": {"uv": [u, v, u + d, v + h]},
            "up": {"uv": [u, v, u + w, v + d]},
            "down": {"uv": [u, v, u + w, v + d]},
        }
        for k in skip:
            del out[k]
        for f in out.values():
            f["texture"] = s
        for k, c in (cull or {}).items():
            out[k]["cullface"] = c
        return out

    els = []
    # Board 16 x 1 x 9 and its front lip 16 x 3 x 1.
    els.append(box([0, 7, 7], [16, 8, 16], faces(16, 1, 9, (0, 0), skip=("north",),
                                                  cull={"south": "south", "west": "west", "east": "east"})))
    els.append(box([0, 6, 6], [16, 8, 7], faces(16, 2, 1, (0, 9), cull={"west": "west", "east": "east"})))
    # Two angle brackets: wall leg, arm under the board, 45-degree brace.
    # One 2 px angle bracket per block, centred: wall leg, arm under the board, 45-degree
    # brace. (Two per block made a run of shelves read as a ladder of brackets.)
    x = 7
    els.append(box([x, 0, 15], [x + 2, 7, 16], faces(2, 7, 1, (x, 4), skip=("up",), cull={"south": "south"})))
    els.append(box([x, 6, 8], [x + 2, 7, 15], faces(2, 1, 7, (x, 12), skip=("up", "south"))))
    L = 8.5
    els.append(box([x + 0.01, 3.0, 11.75 - L / 2], [x + 1.99, 4.0, 11.75 + L / 2],
                   {"west": {"uv": [0, 13, 8.5, 14], "texture": s},
                    "east": {"uv": [0, 13, 8.5, 14], "texture": s},
                    "down": {"uv": [14, 0, 16, 8.5], "texture": s},
                    "up": {"uv": [14, 0, 16, 8.5], "texture": s}},
                   rotation={"origin": [x + 1, 3.5, 11.75], "axis": "x", "angle": 45}))

    def crate_el(frm, to, front, side, top):
        return box(frm, to, {
            "north": {"uv": front, "texture": "#crate"},
            "west": {"uv": side, "texture": "#crate"},
            "east": {"uv": side, "texture": "#crate"},
            "up": {"uv": top, "texture": "#crate"},
            "down": {"uv": top, "texture": "#crate"},
        })

    c1 = crate_el([1, 8, 8], [7, 14, 15], [0, 0, 6, 6], [6, 0, 13, 6], [0, 6, 6, 13])
    c2 = crate_el([9, 8, 10], [14, 13, 15], [6, 6, 11, 11], [11, 6, 16, 11], [6, 11, 11, 16])
    textures = {"particle": tex("metal_shelf"), "steel": tex("metal_shelf"), "crate": tex("shelf_crate")}
    model("metal_shelf", {"parent": "minecraft:block/block", "textures": textures, "elements": els})
    model("metal_shelf_1", {"parent": "minecraft:block/block", "textures": textures, "elements": els + [c1]})
    model("metal_shelf_2", {"parent": "minecraft:block/block", "textures": textures, "elements": els + [c1, c2]})
    ys = {"north": 0, "east": 90, "south": 180, "west": 270}
    names = {0: "metal_shelf", 1: "metal_shelf_1", 2: "metal_shelf_2"}
    variants = {}
    for f, y in ys.items():
        for n, m in names.items():
            v = {"model": mid(m)}
            if y:
                v["y"] = y
            variants[f"crates={n},facing={f}"] = v
    blockstate("metal_shelf", {"variants": variants})
    item("metal_shelf", mid("metal_shelf_2"))


# ------------------------------------------------------------------ data
def data():
    blocks = ["concrete_floor", "concrete_wall", "supply_crate", "caged_lamp", "metal_shelf"]
    lang = {
        "block.backrooms_l1.concrete_floor": "Warehouse Concrete Floor",
        "block.backrooms_l1.concrete_wall": "Warehouse Concrete Wall",
        "block.backrooms_l1.supply_crate": "Supply Crate",
        "block.backrooms_l1.caged_lamp": "Caged Industrial Lamp",
        "block.backrooms_l1.metal_shelf": "Metal Wall Shelf",
        "itemGroup.backrooms_l1.main": "Backrooms: Level 1",
    }
    write(os.path.join(ASSETS, "lang/en_us.json"), lang)

    def self_drop(b):
        return {"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{NS}:{b}"}],
                "conditions": [{"condition": "minecraft:survives_explosion"}]}

    for b in blocks:
        pools = [self_drop(b)]
        if b == "metal_shelf":
            for at_least in (1, 2):
                pools.append({
                    "rolls": 1,
                    "entries": [{"type": "minecraft:item", "name": f"{NS}:supply_crate"}],
                    "conditions": [{
                        "condition": "minecraft:block_state_property",
                        "block": f"{NS}:metal_shelf",
                        "properties": {"crates": {"min": str(at_least)}},
                    }],
                })
        write(os.path.join(DATA, NS, "loot_table/blocks", b + ".json"),
              {"type": "minecraft:block", "pools": pools, "random_sequence": f"{NS}:blocks/{b}"})
    write(os.path.join(DATA, "minecraft/tags/block/mineable/pickaxe.json"),
          {"values": [f"{NS}:{b}" for b in ("concrete_floor", "concrete_wall", "caged_lamp", "metal_shelf")]})
    write(os.path.join(DATA, "minecraft/tags/block/mineable/axe.json"), {"values": [f"{NS}:supply_crate"]})


if __name__ == "__main__":
    concrete()
    crate()
    lamp()
    shelf()
    data()
    print("assets written under", RES)
