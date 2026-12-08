#!/usr/bin/env python3
"""Writes the Vacancy's entity JSON (parts + animations) to stdout: python3 model.py | cube entity set backrooms:vacancy
The Vacancy is a room; this model is the one part of it you can hit: its heart, pushing out through a tear in the
wallpaper. The entity stands with its back (+z) in the wall and its front (-z) to the room; model y 24 is its
feet, half a block over the carpet, so the tear runs from knee to head height (2 blocks tall, 1.5 wide).
UVs come from `cube entity uvpack` (kept across sets: this script reads the current file's uvs)."""
import json, os

HERE = os.path.dirname(os.path.abspath(__file__))
FILE = os.path.join(HERE, '../../../src/main/resources/assets/backrooms/cube/entity/vacancy.json')

parts = {
  "root": {"pivot": [0, 24, 0], "cubes": [], "children": {
    # the dark wound behind the flaps, flush with the wall
    "wound": {"pivot": [0, -16, 0],
      "cubes": [{"uv": [0, 0], "from": [-8, -14, -1.25], "size": [16, 28, 1]}]},
    # the heart: a red mass with a knot of vessels on top, pushing out of the wall
    "heart": {"pivot": [0, -16, 0],
      "cubes": [{"uv": [0, 0], "from": [-6, -8, -4.5], "size": [12, 12, 4]},
                {"uv": [0, 0], "from": [-4, -10, -4], "size": [8, 2, 3]},
                {"uv": [0, 0], "from": [-4, 4, -4.2], "size": [8, 4, 3]}],
      "children": {
        "vessel_left": {"pivot": [2.5, -10, -2.5], "rotation": [0, 0, -15],
          "cubes": [{"uv": [0, 0], "from": [-1, -4, -1], "size": [2, 4, 2]}]},
        "vessel_right": {"pivot": [-2.5, -10, -2.5], "rotation": [0, 0, 20],
          "cubes": [{"uv": [0, 0], "from": [-1, -3, -1], "size": [2, 3, 2]}]},
      }},
    # a blister of wallpaper pushed out of the wall, split down the middle: a low step by the hinge, a thick lip by the split
    # at rest the split stands a little open, so the heart shows through it
    "flap_right": {"pivot": [-12, -16, 0], "rotation": [0, -10, 0],
      "cubes": [{"uv": [0, 0], "from": [0, -16, -2], "size": [5, 32, 2]},
                {"uv": [0, 0], "from": [5, -15, -5], "size": [6, 30, 5]}]},
    "flap_left": {"pivot": [12, -16, 0], "rotation": [0, 10, 0],
      "cubes": [{"uv": [0, 0], "from": [-5, -16, -2], "size": [5, 32, 2], "mirror": True},
                {"uv": [0, 0], "from": [-11, -15, -5], "size": [6, 30, 5], "mirror": True}]},
  }},
}

def kf(*pts, interp=None):
    out = []
    for t, v in pts:
        out.append([t, v, interp] if interp else [t, v])
    return out

def anims():
    A = {}
    # beat: a lub-dub, then the flaps settle; restarted on every heartbeat the server sends (it races as the room closes)
    A["beat"] = {"length": 1.0, "loop": False, "bones": {
        "heart": {"scale": kf((0, [1, 1, 1]), (0.08, [1.08, 1.05, 1.15]), (0.16, [1.02, 1.0, 1.03]),
                              (0.26, [1.12, 1.08, 1.25]), (0.42, [0.98, 0.98, 0.95]), (1.0, [1, 1, 1]), interp="catmullrom"),
                  "position": kf((0, [0, 0, 0]), (0.26, [0, 0, -1.2]), (0.5, [0, 0, 0]), (1.0, [0, 0, 0]), interp="catmullrom")},
        "flap_right": {"rotation": kf((0, [0, 0, 0]), (0.1, [0, -6, 0]), (0.28, [0, -12, 0]), (0.6, [0, -2, 0]), (1.0, [0, 0, 0]), interp="catmullrom")},
        "flap_left": {"rotation": kf((0, [0, 0, 0]), (0.1, [0, 6, 0]), (0.28, [0, 12, 0]), (0.6, [0, 2, 0]), (1.0, [0, 0, 0]), interp="catmullrom")},
    }}
    # flinch: struck, the flaps clamp shut over it and the heart pulls back into the wall
    A["flinch"] = {"length": 0.5, "loop": False, "bones": {
        "heart": {"position": kf((0, [0, 0, 0]), (0.06, [0, 0, 2]), (0.5, [0, 0, 0]), interp="catmullrom"),
                  "scale": kf((0, [1, 1, 1]), (0.06, [0.85, 0.9, 0.6]), (0.5, [1, 1, 1]), interp="catmullrom")},
        "flap_right": {"rotation": kf((0, [0, 0, 0]), (0.06, [0, 9, 0]), (0.5, [0, 0, 0]), interp="catmullrom")},
        "flap_left": {"rotation": kf((0, [0, 0, 0]), (0.06, [0, -9, 0]), (0.5, [0, 0, 0]), interp="catmullrom")},
    }}
    # die: it stops, the flaps hang open and the heart sags out of the wound, shrunken; held
    A["die"] = {"length": 1.6, "loop": False, "bones": {
        "heart": {"position": kf((0, [0, 0, 0]), (0.3, [0, 0, -1.5]), (1.6, [0, -2, -0.5]), interp="catmullrom"),
                  "scale": kf((0, [1, 1, 1]), (0.3, [1.15, 1.1, 1.4]), (1.6, [0.8, 0.85, 0.55]), interp="catmullrom"),
                  "rotation": kf((0, [0, 0, 0]), (1.6, [12, 0, 4]), interp="catmullrom")},
        "flap_right": {"rotation": kf((0, [0, 0, 0]), (0.3, [0, -20, 0]), (1.6, [0, -28, -4]), interp="catmullrom")},
        "flap_left": {"rotation": kf((0, [0, 0, 0]), (0.3, [0, 20, 0]), (1.6, [0, 26, 3]), interp="catmullrom")},
    }}
    return A

def uvs_from_file():
    try:
        old = json.load(open(FILE))
    except Exception:
        return {}, None
    out = {}
    def walk(ps):
        for n, p in ps.items():
            out[n] = [c["uv"] for c in p.get("cubes", [])]
            walk(p.get("children", {}))
    walk(old["parts"])
    return out, old.get("texture_size")

def main():
    uv, size = uvs_from_file()
    def walk(ps):
        for n, p in ps.items():
            for i, c in enumerate(p.get("cubes", [])):
                if n in uv and i < len(uv[n]):
                    c["uv"] = uv[n][i]
            walk(p.get("children", {}))
    walk(parts)
    doc = {"texture": "backrooms:entity/vacancy/vacancy", "glow": "backrooms:entity/vacancy/vacancy_glow", "texture_size": size or [64, 64],
           "hitbox": [1.0, 2.0], "shadow": 0.0, "parts": parts, "animations": anims()}
    print(json.dumps(doc, indent=2))

main()
