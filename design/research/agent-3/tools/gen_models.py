#!/usr/bin/env python3
"""Writes blockstates, block models, item models and lang for the backrooms mod.

Usage: gen_models.py RESOURCES_DIR   (.../src/main/resources)
"""
import json
import os
import sys
from itertools import combinations

RES = sys.argv[1]
A = os.path.join(RES, "assets", "backrooms")
NS = "backrooms"
for d in ("blockstates", "models/block", "models/item", "items", "lang"):
    os.makedirs(os.path.join(A, d), exist_ok=True)


def write(rel, obj):
    with open(os.path.join(A, rel), "w") as fh:
        json.dump(obj, fh, indent=1)


def model(name, obj):
    write(f"models/block/{name}.json", obj)


def blockstate(name, obj):
    write(f"blockstates/{name}.json", obj)


def item(name, model_id=None):
    write(f"items/{name}.json", {"model": {"type": "minecraft:model", "model": model_id or f"{NS}:block/{name}"}})


def tex(t):
    return f"{NS}:block/{t}"


LANG = {"itemGroup.backrooms.blocks": "Backrooms"}

# ------------------------------------------------------------------ simple full blocks with random variants
SIMPLE = {
    "wallpaper": ("Level 0 Wallpaper", [("wallpaper", 6), ("wallpaper_faded", 2), ("wallpaper_stained", 1)]),
    "wallpaper_baseboard": ("Level 0 Wallpaper Baseboard",
                            [("wallpaper_baseboard", 4), ("wallpaper_baseboard_stained", 1)]),
    "moist_carpet": ("Moist Carpet", [("moist_carpet", 5), ("moist_carpet_dry", 3), ("moist_carpet_damp", 2)]),
    "moist_carpet_puddle": ("Moist Carpet Puddle", [("moist_carpet_puddle", 1)]),
    "soaked_carpet": ("Soaked Carpet", [("soaked_carpet", 2), ("soaked_carpet_b", 2), ("soaked_carpet_c", 2)]),
    "ceiling_tile": ("Ceiling Tile", [("ceiling_tile", 5), ("ceiling_tile_b", 4), ("ceiling_tile_stained", 1)]),
    "level2_concrete": ("Level 2 Concrete",
                        [("level2_concrete", 5), ("level2_concrete_ties", 2), ("level2_concrete_streak", 2)]),
}
# floors may spin freely; walls keep their vertical pattern upright
SPIN = {"moist_carpet", "moist_carpet_puddle", "soaked_carpet", "ceiling_tile"}
for block, (label, variants) in SIMPLE.items():
    LANG[f"block.{NS}.{block}"] = label
    entries = []
    for t, w in variants:
        if block.startswith("wallpaper"):
            # the pattern runs vertically on the sides; top/bottom get plain paper edge
            model(t, {"parent": "minecraft:block/cube_column",
                      "textures": {"side": tex(t), "end": tex("wallpaper")}})
        elif block == "ceiling_tile":
            model(t, {"parent": "minecraft:block/cube_all", "textures": {"all": tex(t)}})
        else:
            model(t, {"parent": "minecraft:block/cube_all", "textures": {"all": tex(t)}})
        if block in SPIN and block != "ceiling_tile":
            for y in (0, 90, 180, 270):
                e = {"model": f"{NS}:block/{t}", "weight": w}
                if y:
                    e["y"] = y
                entries.append(e)
        else:
            entries.append({"model": f"{NS}:block/{t}", "weight": w})
    blockstate(block, {"variants": {"": entries if len(entries) > 1 else entries[0]}})
    item(block, f"{NS}:block/{variants[0][0]}")


# ------------------------------------------------------------------ fluorescent troffer
def face(uv, t, rot=0, cull=None):
    f = {"uv": uv, "texture": "#" + t}
    if rot:
        f["rotation"] = rot
    if cull:
        f["cullface"] = cull
    return f


def troffer(v):
    els = []
    # body above the recess: closed top, ceiling-grid sides, enamel reflector facing down into the recess
    els.append({"from": [0, 4, 0], "to": [16, 16, 16], "faces": {
        "up": face([0, 0, 16, 16], "trim", cull="up"),
        "north": face([0, 0, 16, 12], "trim", cull="north"), "south": face([0, 0, 16, 12], "trim", cull="south"),
        "west": face([0, 0, 16, 12], "trim", cull="west"), "east": face([0, 0, 16, 12], "trim", cull="east"),
        "down": face([0, 0, 16, 16], "housing")}})
    # trim frame (2 px) around the recess, 4 px deep: inner faces are the housing walls
    bars = [([0, 0, 0], [16, 4, 2], "south", "north", ("west", "east")),
            ([0, 0, 14], [16, 4, 16], "north", "south", ("west", "east")),
            ([0, 0, 2], [2, 4, 14], "east", "west", ()),
            ([14, 0, 2], [16, 4, 14], "west", "east", ())]
    for fr, to, inner, outer, ends in bars:
        long = (to[0] - fr[0]) if inner in ("north", "south") else (to[2] - fr[2])
        u0 = (16 - long) // 2
        fs = {"down": face([fr[0], 16 - to[2], to[0], 16 - fr[2]], "trim", cull="down"),
              inner: face([u0, 12, u0 + long, 16], "housing"),
              outer: face([u0, 12, u0 + long, 16], "trim", cull=outer)}
        for e in ends:
            fs[e] = face([0, 12, 2, 16], "trim", cull=e)
        els.append({"from": fr, "to": to, "faces": fs})
    # lamp holders at both ends of each tube
    for x0 in (3, 10):
        for z0, z1 in ((2, 3), (13, 14)):
            els.append({"from": [x0, 2, z0], "to": [x0 + 3, 4, z1], "faces": {
                "down": face([x0, z0, x0 + 3, z1], "socket"),
                "north": face([x0, 0, x0 + 3, 2], "socket"), "south": face([x0, 0, x0 + 3, 2], "socket"),
                "west": face([z0, 0, z1, 2], "socket"), "east": face([z0, 0, z1, 2], "socket")}})
    # two tubes along z, 2x2, glowing
    for x0 in (4, 10):
        els.append({"from": [x0, 2, 3], "to": [x0 + 2, 4, 13], "light_emission": 15,
                    "shade_direction_override": "up", "faces": {
                        "down": face([0, 3, 2, 13], "tube"),
                        "west": face([0, 3, 2, 13], "tube", rot=90), "east": face([0, 3, 2, 13], "tube", rot=90)}})
    # prismatic diffuser lens just above the trim line (translucent, lit)
    els.append({"from": [2, 1, 2], "to": [14, 1, 14], "light_emission": 15, "shade_direction_override": "up", "faces": {
        "down": face([2, 2, 14, 14], "diffuser"), "up": face([2, 2, 14, 14], "diffuser")}})
    return {"parent": "minecraft:block/block", "ambientocclusion": False,
            "textures": {"particle": tex("fluorescent_trim"), "trim": tex("fluorescent_trim"),
                         "housing": tex("fluorescent_housing"), "socket": tex("fluorescent_socket"),
                         "tube": tex("fluorescent_tube_" + v), "diffuser": tex("fluorescent_diffuser_" + v)},
            "elements": els}


for v in "abc":
    model("fluorescent_light_" + v, troffer(v))
blockstate("fluorescent_light", {"variants": {"": [
    {"model": f"{NS}:block/fluorescent_light_a", "weight": 3},
    {"model": f"{NS}:block/fluorescent_light_b", "weight": 2},
    {"model": f"{NS}:block/fluorescent_light_c", "weight": 2},
    {"model": f"{NS}:block/fluorescent_light_a", "y": 90, "weight": 1},
    {"model": f"{NS}:block/fluorescent_light_b", "y": 90, "weight": 1}]}})
write("models/item/fluorescent_light.json", {"parent": f"{NS}:block/fluorescent_light_a", "display": {
    "gui": {"rotation": [-30, 225, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]}}})
item("fluorescent_light", f"{NS}:item/fluorescent_light")
LANG[f"block.{NS}.fluorescent_light"] = "Fluorescent Light"

# ------------------------------------------------------------------ pipes
DIRS = ["north", "south", "west", "east", "down", "up"]
OPP = {"north": "south", "south": "north", "west": "east", "east": "west", "down": "up", "up": "down"}
AXIS = {"north": "z", "south": "z", "west": "x", "east": "x", "down": "y", "up": "y"}
POSITIVE = {"south", "east", "up"}
LO, HI = 5, 11          # pipe cross-section (6 px)


def box(axis, a0, a1, lo, hi):
    """Box spanning [a0,a1] along axis, [lo,hi] on the other two axes."""
    f = [lo, lo, lo]
    t = [hi, hi, hi]
    i = "xyz".index(axis)
    f[i], t[i] = a0, a1
    return f, t


def side_faces(axis, f, t, texname, vofs=0, skip=()):
    """Faces of a box running along `axis`; lengthwise texture direction always along texture v."""
    i = "xyz".index(axis)
    length = t[i] - f[i]
    out = {}
    for d in DIRS:
        if AXIS[d] == axis or d in skip:
            continue
        # cross width of this face (the other non-normal axis)
        other = [a for a in "xyz" if a != axis and a != AXIS[d]][0]
        j = "xyz".index(other)
        w0, w1 = f[j], t[j]
        uv = [w0, vofs, w1, vofs + length]
        # does the face's u axis run along the pipe? (u = x on N/S/up/down, z on E/W)
        u_axis = "z" if d in ("east", "west") else "x"
        rot = 90 if u_axis == axis else 0
        out[d] = face(uv, texname, rot=rot)
    return out


def arm(d):
    axis = AXIS[d]
    a0, a1 = (8, 16) if d in POSITIVE else (0, 8)
    f, t = box(axis, a0, a1, LO, HI)
    return {"from": f, "to": t, "faces": side_faces(axis, f, t, "pipe", vofs=0 if d in POSITIVE else 8)}


def slab(d, depth0, depth1, lo, hi, texname, ring_uv, rim_v, inner_face=True, outer_face=False):
    """A plate perpendicular to d's axis, between depth0..depth1 measured from d's block face."""
    axis = AXIS[d]
    if d in POSITIVE:
        a0, a1 = 16 - depth1, 16 - depth0
    else:
        a0, a1 = depth0, depth1
    f, t = box(axis, a0, a1, lo, hi)
    thick = a1 - a0
    fs = {}
    for s in DIRS:
        if AXIS[s] == axis:
            towards_face = (s == d)
            if (towards_face and outer_face) or (not towards_face and inner_face):
                fs[s] = face(ring_uv, texname)
        else:
            other = [a for a in "xyz" if a != axis and a != AXIS[s]][0]
            j = "xyz".index(other)
            uv = [f[j], rim_v, t[j], rim_v + thick]
            u_axis = "z" if s in ("east", "west") else "x"
            # keep the rim strip's long side along u
            if u_axis == axis:
                fs[s] = face([rim_v, f[j], rim_v + thick, t[j]], texname)
                fs[s] = face(uv, texname, rot=90)
            else:
                fs[s] = face(uv, texname)
    return {"from": f, "to": t, "faces": fs}


def bolts(d, depth, positions, size=1):
    """1 px bolt heads/nuts standing `depth`..`depth+1` in from d's face."""
    axis = AXIS[d]
    i = "xyz".index(axis)
    out = []
    for (p, q) in positions:
        f, t = [0, 0, 0], [0, 0, 0]
        others = [k for k in range(3) if k != i]
        f[others[0]], t[others[0]] = p, p + size
        f[others[1]], t[others[1]] = q, q + size
        if d in POSITIVE:
            f[i], t[i] = 16 - depth - 1, 16 - depth
        else:
            f[i], t[i] = depth, depth + 1
        fs = {}
        for s in DIRS:
            if AXIS[s] == axis and s == d:
                continue  # sits against the flange
            fs[s] = face([14, 14, 15, 15], "flange")
        out.append({"from": f, "to": t, "faces": fs})
    return out


BOLT4 = [(4, 4), (4, 11), (11, 4), (11, 11)]
BOLT_WALL = [(3, 3), (3, 12), (12, 3), (12, 12)]


def flange_parts(d, texname="flange"):
    """Symmetric 2 px flange at d's block face with four bolt heads standing in from it."""
    els = [slab(d, 0, 2, 3, 13, texname, [3, 3, 13, 13], 0, inner_face=True, outer_face=True)]
    els += bolts(d, 2, BOLT4)
    return els


def wall_parts(d):
    els = [slab(d, 0, 1, 2, 14, "plate", [2, 2, 14, 14], 14)]
    els += bolts(d, 1, BOLT_WALL)
    return els


def collar(axis, texname):
    """Coupling band at the middle of a straight length: 8x8, 2 long."""
    f, t = box(axis, 7, 9, 4, 12)
    fs = {}
    for s in DIRS:
        if AXIS[s] == axis:
            fs[s] = face([4, 4, 12, 12], texname)
        else:
            other = [a for a in "xyz" if a != axis and a != AXIS[s]][0]
            j = "xyz".index(other)
            u_axis = "z" if s in ("east", "west") else "x"
            if u_axis == axis:
                fs[s] = face([f[j], 0, t[j], 2], texname, rot=90)
            else:
                fs[s] = face([f[j], 0, t[j], 2], texname)
    return {"from": f, "to": t, "faces": fs}


PIPE_TEX = {"particle": tex("pipe"), "pipe": tex("pipe"), "fitting": tex("pipe_fitting"),
            "fitting_wet": tex("pipe_fitting_wet"), "plate": tex("pipe_plate"),
            "flange": tex("pipe_flange"), "flange_wet": tex("pipe_flange_wet"), "drip": tex("pipe_drip"),
            "valve": tex("pipe_valve"), "gauge": tex("pipe_gauge")}


def pmodel(name, els):
    model(name, {"parent": "minecraft:block/block", "textures": PIPE_TEX, "elements": els})


for d in DIRS:
    pmodel(f"pipe_arm_{d}", [arm(d)])
    pmodel(f"pipe_flange_{d}", flange_parts(d))
    pmodel(f"pipe_wall_{d}", wall_parts(d))


def core(texname):
    return {"from": [4, 4, 4], "to": [12, 12, 12], "faces": {s: face([4, 4, 12, 12], texname) for s in DIRS}}


pmodel("pipe_core", [core("fitting")])
pmodel("pipe_core_wet", [core("fitting_wet")])
for ax in "xyz":
    pmodel(f"pipe_collar_{ax}", [collar(ax, "fitting")])
    pmodel(f"pipe_collar_{ax}_wet", [collar(ax, "fitting_wet")])


def drip(x, y0, y1, z):
    # two crossed 2 px planes; texture cols 7-8, rows 0..(y1-y0)
    h = y1 - y0
    return [
        {"from": [x - 1, y0, z], "to": [x + 1, y1, z], "shade_direction_override": "up",
         "rotation": {"origin": [x, y0, z], "axis": "y", "angle": 45},
         "faces": {"north": face([7, 0, 9, h], "drip"), "south": face([7, 0, 9, h], "drip")}},
        {"from": [x, y0, z - 1], "to": [x, y1, z + 1], "shade_direction_override": "up",
         "rotation": {"origin": [x, y0, z], "axis": "y", "angle": 45},
         "faces": {"west": face([7, 0, 9, h], "drip"), "east": face([7, 0, 9, h], "drip")}},
    ]


pmodel("pipe_drip_low", drip(8, -2, 4, 8))      # under a collar / fitting (bottom at y=4)
pmodel("pipe_drip_side", drip(8, 0, 6, 3.5))    # beside a vertical pipe's collar (collar bottom y=7)

CON = "pipe|wall"
AXIS_KEY = {"x": "east", "y": "up", "z": "south"}


def pipe_parts(fittings=True):
    parts = []
    for d in DIRS:
        parts.append({"when": {d: CON}, "apply": {"model": f"{NS}:block/pipe_arm_{d}"}})
        parts.append({"when": {d: "wall"}, "apply": {"model": f"{NS}:block/pipe_wall_{d}"}})
    return parts


p = pipe_parts()
for d in DIRS:
    p.append({"when": {d: "pipe", "joint": "fitting"}, "apply": {"model": f"{NS}:block/pipe_flange_{d}"}})
p.append({"when": {"joint": "fitting", "leaking": "false"}, "apply": {"model": f"{NS}:block/pipe_core"}})
p.append({"when": {"joint": "fitting", "leaking": "true"}, "apply": {"model": f"{NS}:block/pipe_core_wet"}})
for ax, key in AXIS_KEY.items():
    p.append({"when": {"joint": "collar", key: CON, "leaking": "false"}, "apply": {"model": f"{NS}:block/pipe_collar_{ax}"}})
    p.append({"when": {"joint": "collar", key: CON, "leaking": "true"}, "apply": {"model": f"{NS}:block/pipe_collar_{ax}_wet"}})
p.append({"when": {"leaking": "true", "up": "none"}, "apply": {"model": f"{NS}:block/pipe_drip_low"}})
p.append({"when": {"leaking": "true", "joint": "fitting", "up": CON}, "apply": {"model": f"{NS}:block/pipe_drip_low"}})
p.append({"when": {"leaking": "true", "joint": "collar", "up": CON}, "apply": {"model": f"{NS}:block/pipe_drip_side"}})
blockstate("pipe", {"multipart": p})
LANG[f"block.{NS}.pipe"] = "Pipe"

# item: a straight east-west length with a collar
pmodel("pipe_item", [arm("west"), arm("east"), collar("x", "fitting")])
item("pipe", f"{NS}:block/pipe_item")

# ---- valve (native: stem points up)
FACING_ROT = {"up": {}, "down": {"x": 180}, "north": {"x": 90}, "south": {"x": 90, "y": 180},
              "east": {"x": 90, "y": 90}, "west": {"x": 90, "y": 270}}


def cube_faces(f, t, texname, uvbase=(0, 0), skip=()):
    """Faces with uvs taken from (uvbase + the face's own extents)."""
    bx, by = uvbase
    out = {}
    dx, dy, dz = t[0] - f[0], t[1] - f[1], t[2] - f[2]
    for s in DIRS:
        if s in skip:
            continue
        if s in ("north", "south"):
            w, h = dx, dy
        elif s in ("east", "west"):
            w, h = dz, dy
        else:
            w, h = dx, dz
        out[s] = face([bx, by, bx + w, by + h], texname)
    return out


valve_els = []
# gate body (iron, 8 wide x 7 tall)
valve_els.append({"from": [4, 4, 4], "to": [12, 11, 12], "faces": cube_faces([4, 4, 4], [12, 11, 12], "valve", (4, 8))})
valve_els.append({"from": [5, 11, 5], "to": [11, 13, 11], "faces": cube_faces([5, 11, 5], [11, 13, 11], "valve", (5, 8))})
# brass stem
valve_els.append({"from": [7, 13, 7], "to": [9, 16, 9], "faces": cube_faces([7, 13, 7], [9, 16, 9], "valve", (0, 4), skip=("down",))})
# handwheel: octagonal rim from 8 bars, spokes, hub, all turned on the stem
RIM = []
for ang in (22.5, -22.5):
    for (f, t) in (([5.5, 14, 3], [10.5, 15, 4]), ([5.5, 14, 12], [10.5, 15, 13]),
                   ([3, 14, 5.5], [4, 15, 10.5]), ([12, 14, 5.5], [13, 15, 10.5])):
        valve_els.append({"from": f, "to": t, "rotation": {"origin": [8, 14, 8], "axis": "y", "angle": ang},
                          "faces": cube_faces(f, t, "valve", (1, 0))})
for (f, t) in (([4, 14.25, 7.5], [12, 14.75, 8.5]), ([7.5, 14.25, 4], [8.5, 14.75, 12])):
    valve_els.append({"from": f, "to": t, "rotation": {"origin": [8, 14, 8], "axis": "y", "angle": 22.5},
                      "faces": cube_faces(f, t, "valve", (2, 2))})
valve_els.append({"from": [6.5, 13.5, 6.5], "to": [9.5, 15.5, 9.5], "rotation": {"origin": [8, 14, 8], "axis": "y", "angle": 22.5},
                  "faces": cube_faces([6.5, 13.5, 6.5], [9.5, 15.5, 9.5], "valve", (8, 0))})
pmodel("pipe_valve_body", valve_els)

vp = pipe_parts()
for d in DIRS:
    vp.append({"when": {d: "pipe"}, "apply": {"model": f"{NS}:block/pipe_flange_{d}"}})
for fdir, rot in FACING_ROT.items():
    vp.append({"when": {"facing": fdir}, "apply": dict({"model": f"{NS}:block/pipe_valve_body"}, **rot)})
blockstate("pipe_valve", {"multipart": vp})
pmodel("pipe_valve_item", [arm("west"), arm("east")] + flange_parts("east") + flange_parts("west") + valve_els)
item("pipe_valve", f"{NS}:block/pipe_valve_item")
LANG[f"block.{NS}.pipe_valve"] = "Pipe Valve"

# ---- gauge (native: dial faces north, stem toward -z)
gauge_els = []
gauge_els.append({"from": [7, 7, 3], "to": [9, 9, 5], "faces": cube_faces([7, 7, 3], [9, 9, 5], "gauge", (0, 0), skip=("south",))})
gauge_els.append({"from": [6, 6, 3], "to": [10, 10, 4], "rotation": {"origin": [8, 8, 3.5], "axis": "z", "angle": 45},
                  "faces": cube_faces([6, 6, 3], [10, 10, 4], "gauge", (0, 2))})
# octagonal brass case: two crossed boxes; dial on the north face (uv follows position, so overlaps agree)
for (f, t) in (([5, 4, 1], [11, 12, 3]), ([4, 5, 1], [12, 11, 3])):
    fs = {"north": face([16 - t[0], 16 - t[1], 16 - f[0], 16 - f[1]], "gauge"),
          "south": face([f[0], 16 - t[1], t[0], 16 - f[1]], "gauge"),
          "east": face([0, 16 - t[1], 2, 16 - f[1]], "gauge"), "west": face([0, 16 - t[1], 2, 16 - f[1]], "gauge"),
          "up": face([f[0], 0, t[0], 2], "gauge"), "down": face([f[0], 0, t[0], 2], "gauge")}
    gauge_els.append({"from": f, "to": t, "faces": fs})
# needle: a 1 px sliver in front of the dial, swung to the angle it reads
gauge_els.append({"from": [7.5, 8, 0.6], "to": [8.5, 11, 0.6], "rotation": {"origin": [8, 8, 0.6], "axis": "z", "angle": -45},
                  "shade_direction_override": "up", "faces": {"north": face([14, 13, 15, 16], "gauge"), "south": face([14, 13, 15, 16], "gauge")}})
gauge_els.append({"from": [7.5, 7.5, 0.4], "to": [8.5, 8.5, 1], "faces": cube_faces([7.5, 7.5, 0.4], [8.5, 8.5, 1], "gauge", (15, 13))})
pmodel("pipe_gauge_body", gauge_els)
GAUGE_ROT = {"north": {}, "south": {"y": 180}, "east": {"y": 90}, "west": {"y": 270}, "up": {"x": 270}, "down": {"x": 90}}
gp = pipe_parts()
for fdir, rot in GAUGE_ROT.items():
    gp.append({"when": {"facing": fdir}, "apply": dict({"model": f"{NS}:block/pipe_gauge_body"}, **rot)})
blockstate("pipe_gauge", {"multipart": gp})
pmodel("pipe_gauge_item", [arm("west"), arm("east")] + gauge_els)
item("pipe_gauge", f"{NS}:block/pipe_gauge_item")
LANG[f"block.{NS}.pipe_gauge"] = "Pipe Pressure Gauge"

write("lang/en_us.json", LANG)
print("ok")
