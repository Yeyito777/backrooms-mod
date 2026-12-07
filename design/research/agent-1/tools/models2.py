#!/usr/bin/env python3
"""Round 2 models + blockstates. Coordinates are model units (0..16)."""
import json, sys, os, itertools
A = sys.argv[1]
NS = "backrooms"
def w(path, obj):
    os.makedirs(os.path.dirname(f"{A}/{path}"), exist_ok=True)
    json.dump(obj, open(f"{A}/{path}", "w"), indent=1)
def tex(n): return f"{NS}:block/{n}"
ALL = ("north", "south", "east", "west", "up", "down")

def box(f, t, texvar, faces=ALL, rot=None, emit=None, cull=None, shade=True, uv=None):
    e = {"from": list(f), "to": list(t), "faces": {}}
    for d in faces:
        fc = {"texture": texvar}
        if uv and d in uv: fc["uv"] = uv[d]
        if cull: fc["cullface"] = cull
        e["faces"][d] = fc
    if rot: e["rotation"] = rot
    if emit: e["light_emission"] = emit
    if not shade: e["shade"] = False
    return e

def rbox(f, t, texvar, n=0.75, faces=ALL, **kw):
    """Box with its four edges along the longest axis bevelled: two overlapping boxes (plus-shaped section)."""
    (x1, y1, z1), (x2, y2, z2) = f, t
    sx, sy, sz = x2 - x1, y2 - y1, z2 - z1
    ax = max(range(3), key=lambda i: (sx, sy, sz)[i])
    lo, hi = list(f), list(t)
    a, b = [i for i in range(3) if i != ax]
    l1, h1 = lo[:], hi[:]; l1[a] += n; h1[a] -= n
    l2, h2 = lo[:], hi[:]; l2[b] += n; h2[b] -= n
    return [box(l1, h1, texvar, faces, **kw), box(l2, h2, texvar, faces, **kw)]

def rcube(lo, hi, texvar, n=0.75, **kw):
    """Cube with all edges bevelled: three boxes."""
    out = []
    for ax in range(3):
        l, h = list(lo), list(hi)
        for o in range(3):
            if o != ax: l[o] += n; h[o] -= n
        out.append(box(l, h, texvar, **kw))
    return out

def turn_y(elements):
    """Copy of elements turned 90 degrees about the block's vertical axis: (x,y,z) -> (16-z, y, x)."""
    import copy
    ren = {"north": "east", "east": "south", "south": "west", "west": "north", "up": "up", "down": "down"}
    out = []
    for e in elements:
        e = copy.deepcopy(e)
        (x1, y1, z1), (x2, y2, z2) = e["from"], e["to"]
        e["from"], e["to"] = [16 - z2, y1, x1], [16 - z1, y2, x2]
        e["faces"] = {ren[k]: v for k, v in e["faces"].items()}
        r = e.get("rotation")
        if r:
            ox, oy, oz = r["origin"]; r["origin"] = [16 - oz, oy, ox]
            r["axis"] = {"x": "z", "y": "y", "z": "x"}[r["axis"]]
            if r["axis"] == "x": r["angle"] = -r["angle"]     # old z axis maps to -x
        out.append(e)
    return out

def model(name, textures, elements, parent="minecraft:block/block", ao=True):
    m = {"parent": parent, "textures": textures, "elements": elements}
    if not ao: m["ambientocclusion"] = False
    w(f"models/block/{name}.json", m)

def rot_y(e, origin, angle, axis="y"):
    e["rotation"] = {"origin": list(origin), "axis": axis, "angle": angle}
    return e

# ================================================================== carpets (random rotations)
def rand_rot(name, models):
    w(f"blockstates/{name}.json", {"variants": {"": [{"model": m, "y": y} for m in models for y in (0, 90, 180, 270)]}})
rand_rot("carpet", [f"{NS}:block/carpet"])
for kind in ("damp", "soaked"):
    n = f"{kind}_carpet"
    model(n, {"particle": tex(n), "top": tex(n), "side": tex("carpet"), "glint": tex(f"{n}_glint")}, [
        box([0, 0, 0], [16, 16, 16], "#side", ("north", "south", "east", "west", "down"))
        | {"faces": {d: {"texture": "#side", "cullface": d} for d in ("north", "south", "east", "west", "down")}
                    | {"up": {"texture": "#top", "cullface": "up"}}},
        box([0, 16.02, 0], [16, 16.02, 16], "#glint", ("up",), emit=5, cull="up"),
    ])
    rand_rot(n, [f"{NS}:block/{n}"])
    w(f"items/{n}.json", {"model": {"type": "minecraft:model", "model": f"{NS}:block/{n}"}})

# ================================================================== concrete
for n in ("concrete", "concrete_floor"):
    model(n, {"all": tex(n)}, [], parent="minecraft:block/cube_all")
    os.remove(f"{A}/models/block/{n}.json")
    w(f"models/block/{n}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": tex(n)}})
    w(f"blockstates/{n}.json", {"variants": {"": [{"model": f"{NS}:block/{n}", "y": y} for y in (0, 90, 180, 270)]}})
    w(f"items/{n}.json", {"model": {"type": "minecraft:model", "model": f"{NS}:block/{n}"}})

# ================================================================== fluorescent troffer (ceiling block; bottom face flush)
els = []
H = "#housing"
# trim + recess walls (outer faces culled against the ceiling around it)
els.append(box([0, 0, 0], [16, 7, 1], H, ("down", "south")) )
els.append(box([0, 0, 15], [16, 7, 16], H, ("down", "north")))
els.append(box([0, 0, 1], [1, 7, 15], H, ("down", "east")))
els.append(box([15, 0, 1], [16, 7, 15], H, ("down", "west")))
for d, e in zip(("north", "south", "west", "east"), els[:4]):
    e["faces"][d] = {"texture": "#tile", "cullface": d}
els.append(box([0, 7, 0], [16, 16, 16], "#tile", ("up", "north", "south", "east", "west"), cull=None))
for d in ("up", "north", "south", "east", "west"):
    els[-1]["faces"][d]["cullface"] = d
els.append(box([1, 6.9, 1], [15, 7, 15], "#reflector", ("down",)))                       # back of the recess
# angled reflector wings along the long sides and a V ridge between the tubes
els.append(rot_y(box([1, 4.5, 1], [4, 5, 15], "#reflector", ("down", "up")), [1, 4.75, 8], 45, "z"))
els.append(rot_y(box([12, 4.5, 1], [15, 5, 15], "#reflector", ("down", "up")), [15, 4.75, 8], -45, "z"))
els.append(rot_y(box([6.4, 5.4, 1], [8.1, 5.8, 15], "#reflector", ("down",)), [8, 5.6, 8], -45, "z"))
els.append(rot_y(box([7.9, 5.4, 1], [9.6, 5.8, 15], "#reflector", ("down",)), [8, 5.6, 8], 45, "z"))
# lamp holders ("tombstones")
for cx in (5, 11):
    for z1, z2 in ((1, 2.2), (13.8, 15)):
        els.append(box([cx - 1.5, 2, z1], [cx + 1.5, 6.9, z2], H, ("down", "north", "south", "east", "west")))
# tubes: bevelled 2x2 rods, left steady, right one flickers
for cx, tv in ((5, "#tube"), (11, "#tube_flicker")):
    els += rbox([cx - 1, 2.6, 2.2], [cx + 1, 4.6, 13.8], tv, n=0.45, faces=("down", "east", "west", "up"), emit=15, shade=False)
# prismatic lens just inside the trim
els.append(box([1, 0.6, 1], [15, 0.6, 15], "#diffuser", ("down",), emit=6))
model("fluorescent_light", {"particle": tex("fixture_housing"), "housing": tex("fixture_housing"), "tile": tex("ceiling_tile"),
      "reflector": tex("fixture_reflector"), "tube": tex("fixture_tube"), "tube_flicker": tex("fixture_tube_flicker"),
      "diffuser": tex("fixture_diffuser")}, els)

# ================================================================== pipes
SIDE = ("north", "south", "east", "west", "up", "down")
def pipe_models(prefix, ptex):
    T = {"particle": tex(ptex), "pipe": tex(ptex), "flange": tex("flange"), "bolt": tex("bolt")}
    # arm pointing north: from the block face to the centre (two opposite arms make a seamless straight run)
    model(f"{prefix}_arm", T, rbox([5, 5, 0], [11, 11, 8], "#pipe", faces=("east", "west", "up", "down")))
    # cast junction body
    model(f"{prefix}_body", T, rcube([4.4, 4.4, 4.4], [11.6, 11.6, 11.6], "#flange", n=1.3))
    # bolted flange where an arm leaves the body
    # flange pair (one on the run, one on the fitting) with a seam between, bolted through
    fl = rbox([3.4, 3.4, 1.9], [12.6, 12.6, 2.6], "#flange", n=1.4)
    fl += rbox([3.4, 3.4, 2.75], [12.6, 12.6, 3.45], "#flange", n=1.4)
    for bx, by in ((4.0, 7.5), (11.0, 7.5), (7.5, 4.0), (7.5, 11.0)):
        fl.append(box([bx, by, 1.3], [bx + 1.0, by + 1.0, 1.9], "#bolt", ("north", "east", "west", "up", "down")))
        fl.append(box([bx + 0.2, by + 0.2, 1.9], [bx + 0.8, by + 0.8, 4.2], "#bolt", ("south", "east", "west", "up", "down")))
    model(f"{prefix}_flange", T, fl)
    # wall plate where a pipe end runs into a wall
    wp = rbox([2, 2, 0], [14, 14, 1.2], "#flange", n=1.2, faces=("south", "east", "west", "up", "down"))
    for bx, by in itertools.product((2.8, 12.0), (2.8, 12.0)):
        wp.append(box([bx, by, 1.2], [bx + 1.2, by + 1.2, 2.0], "#bolt", ("south", "east", "west", "up", "down")))
    wp += rbox([4, 4, 1.2], [12, 12, 2.4], "#flange", n=0.9, faces=("south", "east", "west", "up", "down"))
    model(f"{prefix}_wall", T, wp)

pipe_models("pipe", "pipe")
pipe_models("leaking_pipe", "pipe_wet")
# drip: crossed planes hanging under the joint body
model("leaking_pipe_drip", {"particle": tex("drip"), "drip": tex("drip")}, [
    rot_y(box([6, -16, 8], [10, 4, 8], "#drip", ("north", "south"), uv={"north": [6, 0, 10, 16], "south": [6, 0, 10, 16]}, shade=False), [8, 0, 8], 45),
    rot_y(box([8, -16, 6], [8, 4, 10], "#drip", ("east", "west"), uv={"east": [6, 0, 10, 16], "west": [6, 0, 10, 16]}, shade=False), [8, 0, 8], 45),
], ao=False)

ROT = {"north": {}, "east": {"y": 90}, "south": {"y": 180}, "west": {"y": 270}, "down": {"x": 90}, "up": {"x": 270}}
def pipe_state(name, prefix, leak=False):
    parts = []
    for d in SIDE:
        parts.append({"when": {d: "pipe|wall"}, "apply": {"model": f"{NS}:block/{prefix}_arm", **ROT[d]}})
    parts.append({"when": {"fitting": "true"}, "apply": {"model": f"{NS}:block/{prefix}_body"}})
    for d in SIDE:
        parts.append({"when": {"fitting": "true", d: "pipe|wall"}, "apply": {"model": f"{NS}:block/{prefix}_flange", **ROT[d]}})
        parts.append({"when": {d: "wall"}, "apply": {"model": f"{NS}:block/{prefix}_wall", **ROT[d]}})
    if leak:
        parts.append({"when": {"down": "none"}, "apply": {"model": f"{NS}:block/leaking_pipe_drip"}})
    w(f"blockstates/{name}.json", {"multipart": parts})
pipe_state("pipe", "pipe")
pipe_state("leaking_pipe", "leaking_pipe", leak=True)

# item models: a straight east-west run with a junction body, built as a dedicated model
for prefix in ("pipe", "leaking_pipe"):
    ptex = "pipe" if prefix == "pipe" else "pipe_wet"
    T = {"particle": tex(ptex), "pipe": tex(ptex), "flange": tex("flange"), "bolt": tex("bolt")}
    model(f"{prefix}_item", T, rbox([0, 5, 5], [16, 11, 11], "#pipe") + rcube([4, 4, 4], [12, 12, 12], "#flange", n=0.9))
    w(f"items/{prefix}.json", {"model": {"type": "minecraft:model", "model": f"{NS}:block/{prefix}_item"}})

# ================================================================== inline fittings: base = pipe along Z, stem toward +Y
def run_and_flanges(T):
    e = rbox([5, 5, 0], [11, 11, 16], "#pipe", faces=("east", "west", "up", "down"))
    for z in (2, 13):
        e += rbox([3, 3, z], [13, 13, z + 1], "#flange", n=0.9)
        for bx, by in itertools.product((3.6, 11.2), (3.6, 11.2)):
            zz = (z - 0.7, z) if z == 2 else (z + 1, z + 1.7)
            e.append(box([bx, by, zz[0]], [bx + 1.2, by + 1.2, zz[1]], "#bolt"))
    return e

# valve: globe body, bonnet, stem, red handwheel (octagonal rim with 45-degree segments, spokes at 22.5 degrees)
T = {"particle": tex("valve_wheel"), "pipe": tex("pipe"), "flange": tex("flange"), "bolt": tex("bolt"), "wheel": tex("valve_wheel"), "brass": tex("brass")}
e = run_and_flanges(T)
e += rcube([4, 4, 3], [12, 12, 13], "#flange", n=1.2)
e += rcube([5.5, 11.5, 5.5], [10.5, 13.5, 10.5], "#flange", n=0.6)          # bonnet
e += rbox([6.5, 13.5, 6.5], [9.5, 14.5, 9.5], "#bolt", n=0.5)                 # packing nut
e.append(rot_y(box([6.5, 13.5, 6.5], [9.5, 14.5, 9.5], "#bolt"), [8, 14, 8], 45))  # hex look
e.append(box([7.5, 14.5, 7.5], [8.5, 17.6, 8.5], "#brass"))                    # stem
e.append(box([6.8, 16, 6.8], [9.2, 17.1, 9.2], "#wheel"))                      # hub
Y0, Y1, R_IN, R_OUT, HALF = 16.1, 17.1, 5.0, 6.0, 2.45
seg = ([8 - HALF, Y0, 8 + R_IN], [8 + HALF, Y1, 8 + R_OUT])
def rot90(lo, hi, k):
    """rotate an axis-aligned box about the vertical centre line by k*90 degrees"""
    pts = [lo, hi]
    for _ in range(k):
        pts = [[16 - p[2], p[1], p[0]] for p in pts]
    return [min(a, b) for a, b in zip(*pts)], [max(a, b) for a, b in zip(*pts)]
for k in range(4):
    lo, hi = rot90(*seg, k)
    e.append(box(lo, hi, "#wheel"))
    e.append(rot_y(box(lo, hi, "#wheel"), [8, Y0, 8], 45))
for ang in (22.5, -67.5):
    e.append(rot_y(box([2.6, 16.3, 7.6], [13.4, 16.9, 8.4], "#wheel"), [8, 16.6, 8], ang))
e.append(box([7.4, Y1, 12.3], [8.6, 18.8, 13.5], "#bolt"))                      # spinner knob on the rim
model("valve", T, e); model("valve_x", T, turn_y(e))

# pressure gauge: tee collar, stem with octagonal nut, round case tilted 22.5 degrees toward the viewer (+Z)
T = {"particle": tex("gauge_face"), "pipe": tex("pipe"), "flange": tex("flange"), "bolt": tex("bolt"), "brass": tex("brass"), "face": tex("gauge_face")}
e = rbox([5, 5, 0], [11, 11, 16], "#pipe", faces=("east", "west", "up", "down"))
e += rcube([4.3, 4.3, 5], [11.7, 11.7, 11], "#flange", n=0.9)                  # tee
e.append(box([7.1, 11.7, 7.1], [8.9, 14, 8.9], "#brass"))                      # stem
e.append(box([6.2, 12.2, 6.2], [9.8, 13.2, 9.8], "#bolt"))                     # nut
e.append(rot_y(box([6.2, 12.2, 6.2], [9.8, 13.2, 9.8], "#bolt"), [8, 12.7, 8], 45))
TILT = {"origin": [8, 13.8, 8], "axis": "x", "angle": 22.5}
case = rbox([3.6, 14.3, 6.4], [12.4, 22.7, 9.2], "#brass", n=1.3)              # R ~ 4.4 around (8, 18.5)
case.append(box([4.9, 13.6, 6.4], [11.1, 14.3, 9.2], "#brass"))
case.append(box([4.9, 22.7, 6.4], [11.1, 23.4, 9.2], "#brass"))
case.append(box([2.9, 15.6, 6.4], [3.6, 21.4, 9.2], "#brass"))
case.append(box([12.4, 15.6, 6.4], [13.1, 21.4, 9.2], "#brass"))
case.append(box([3.6, 14.3, 9.2], [12.4, 22.7, 9.35], "#face", ("south",), uv={"south": [0, 0, 16, 16]}))
case.append(box([7.5, 18.0, 9.35], [8.5, 19.0, 9.8], "#bolt"))                 # needle hub cap
for el in case:
    el["rotation"] = dict(TILT)
e += case
model("pressure_gauge", T, e); model("pressure_gauge_x", T, turn_y(e))

# blockstates for fittings: rotation (x, y) taking base pipe axis Z -> AXIS and base stem +Y -> FACING
def rx(v): x, y, z = v; return (x, z, -y)        # blockstate x=90 step (north -> down)
def ry(v): x, y, z = v; return (-z, y, x)        # blockstate y=90 step (north -> east)
def apply(v, xr, yr):
    for _ in range(xr // 90): v = rx(v)
    for _ in range(yr // 90): v = ry(v)
    return v
DIRS = {"north": (0, 0, -1), "south": (0, 0, 1), "east": (1, 0, 0), "west": (-1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0)}
AXES = {"x": (1, 0, 0), "y": (0, 1, 0), "z": (0, 0, 1)}
def fitting_state(name):
    variants = {}
    for fname, fv in DIRS.items():
        for aname, av in AXES.items():
            best = None
            for suffix, base_axis in (("", (0, 0, 1)), ("_x", (1, 0, 0))):
                for xr, yr in itertools.product((0, 90, 180, 270), repeat=2):
                    stem_ok = apply((0, 1, 0), xr, yr) == fv
                    a = apply(base_axis, xr, yr)
                    axis_ok = tuple(abs(c) for c in a) == av
                    if stem_ok and axis_ok and best is None:
                        best = (xr, yr, suffix)
            if best is None:   # axis parallel to the stem: not a real placement, show the default orientation
                best = (0, 0, "")
            v = {"model": f"{NS}:block/{name}{best[2]}"}
            if best[0]: v["x"] = best[0]
            if best[1]: v["y"] = best[1]
            variants[f"axis={aname},facing={fname}"] = v
    w(f"blockstates/{name}.json", {"variants": variants})
    w(f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"{NS}:block/{name}"}})
fitting_state("valve"); fitting_state("pressure_gauge")

lang = json.load(open(f"{A}/lang/en_us.json"))
lang.update({f"block.{NS}.damp_carpet": "Damp Carpet", f"block.{NS}.soaked_carpet": "Soaked Carpet (Wet Floor)",
             f"block.{NS}.concrete": "Level 2 Concrete", f"block.{NS}.concrete_floor": "Level 2 Concrete Floor",
             f"block.{NS}.pipe": "Rusty Pipe", f"block.{NS}.leaking_pipe": "Leaking Pipe Joint",
             f"block.{NS}.valve": "Valve", f"block.{NS}.pressure_gauge": "Pressure Gauge",
             f"block.{NS}.fluorescent_light": "Fluorescent Troffer"})
w("lang/en_us.json", lang)
