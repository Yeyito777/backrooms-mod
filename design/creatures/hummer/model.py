#!/usr/bin/env python3
"""Writes the Hummer's entity JSON (parts + animations) to stdout: python3 model.py | cube entity set backrooms:hummer
UVs are filled in afterwards by `cube entity uvpack` (it keeps them on later sets only if we pass them back), so this
script reads the current file's uvs when present."""
import json, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
FILE = os.path.join(HERE, '../../../src/main/resources/assets/backrooms/cube/entity/hummer.json')

parts = {
  "body": {"pivot": [0, 20.5, 0],                       # thorax centre, 3.5 px above the ground
    "cubes": [{"uv": [0, 0], "from": [-1.5, -1.5, -1.5], "size": [3, 3, 3]}],
    "children": {
      "head": {"pivot": [0, 0, -1.5],
        "cubes": [{"uv": [0, 0], "from": [-1, -0.5, -2], "size": [2, 2, 2]}],
        "children": {
          "right_antenna": {"pivot": [-0.5, -0.5, -1.5], "rotation": [-25, 25, 0],
            "cubes": [{"uv": [0, 0], "from": [-2, 0, -4], "size": [3, 0, 4]}]},
          "left_antenna": {"pivot": [0.5, -0.5, -1.5], "rotation": [-25, -25, 0],
            "cubes": [{"uv": [0, 0], "from": [-1, 0, -4], "size": [3, 0, 4], "mirror": True}]},
        }},
      "abdomen": {"pivot": [0, 0, 1.5], "rotation": [-8, 0, 0],
        "cubes": [{"uv": [0, 0], "from": [-1, -1, 0], "size": [2, 2, 4]}]},
      "right_wing": {"pivot": [-1, -1, 0],
        "cubes": [{"uv": [0, 0], "from": [-6, 0, -3], "size": [6, 0, 8]}]},
      "left_wing": {"pivot": [1, -1, 0],
        "cubes": [{"uv": [0, 0], "from": [0, 0, -3], "size": [6, 0, 8], "mirror": True}]},
    }},
}

def anims():
    A = {}
    # rotation z of the left wing: + raises it? (checked in renders; sign noted in NOTES.md)
    def flap(t_len, up, down, n=None):
        return [[0, [0, 0, up]], [t_len / 2, [0, 0, down]], [t_len, [0, 0, up]]]
    return A

def uvs_from_file():
    try:
        old = json.load(open(FILE))
    except Exception:
        return {}
    out = {}
    def walk(ps):
        for n, p in ps.items():
            out[n] = [c["uv"] for c in p.get("cubes", [])]
            walk(p.get("children", {}))
    walk(old["parts"])
    return out, old.get("texture_size")

def main():
    got = uvs_from_file()
    uv, size = got if got else ({}, None)
    def walk(ps):
        for n, p in ps.items():
            for i, c in enumerate(p.get("cubes", [])):
                if n in uv and i < len(uv[n]):
                    c["uv"] = uv[n][i]
            walk(p.get("children", {}))
    walk(parts)
    from anims import animations
    m = {"texture": "backrooms:entity/hummer/hummer", "texture_size": size or [32, 32],
         "hitbox": [0.5, 0.3125], "shadow": 0.2, "parts": parts, "animations": animations()}
    json.dump(m, sys.stdout, indent=1)

if __name__ == '__main__':
    sys.path.insert(0, HERE)
    main()
