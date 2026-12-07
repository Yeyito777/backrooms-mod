#!/usr/bin/env python3
import json, sys, os
A = sys.argv[1]  # .../assets/backrooms
def w(path, obj):
    os.makedirs(os.path.dirname(f"{A}/{path}"), exist_ok=True)
    json.dump(obj, open(f"{A}/{path}", "w"), indent=2)

def simple(name, tex=None):
    w(f"models/block/{name}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": f"backrooms:block/{tex or name}"}})

def baseboard(name):
    t = f"backrooms:block/{name}"
    # full cube wallpapered on the sides; bottom 3/16 of the texture is the painted baseboard
    els = [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": {
        d: {"uv": [0, 0, 16, 16], "texture": "#side", "cullface": d} for d in ("north", "south", "east", "west")} |
        {"up": {"uv": [0, 0, 16, 16], "texture": "#top", "cullface": "up"},
         "down": {"uv": [0, 0, 16, 16], "texture": "#top", "cullface": "down"}}}]
    # 1px-deep trim strips standing proud of each face (culled when that side is covered)
    lip = [0, 13, 16, 13.5]
    front = [0, 13, 16, 16]
    end = [0, 13, 1, 16]
    strips = {
        "north": ([0, 0, -1], [16, 3, 0]),
        "south": ([0, 0, 16], [16, 3, 17]),
        "west": ([-1, 0, 0], [0, 3, 16]),
        "east": ([16, 0, 0], [17, 3, 16]),
    }
    for d, (f, to) in strips.items():
        faces = {"up": {"uv": lip, "texture": "#side", "cullface": d}}
        faces[d] = {"uv": front, "texture": "#side", "cullface": d}
        sides = ("east", "west") if d in ("north", "south") else ("north", "south")
        for s in sides:
            faces[s] = {"uv": end, "texture": "#side", "cullface": d}
        els.append({"from": f, "to": to, "faces": faces})
    w(f"models/block/{name}.json", {"parent": "minecraft:block/block",
        "textures": {"particle": t, "side": t, "top": "backrooms:block/wallpaper"}, "elements": els})

simple("wallpaper"); simple("wallpaper_stained"); simple("carpet"); simple("ceiling_tile")
baseboard("wallpaper_baseboard"); baseboard("wallpaper_baseboard_stained")
# light panel: emissive bottom face
w("models/block/fluorescent_light.json", {"parent": "minecraft:block/block",
    "textures": {"particle": "backrooms:block/fluorescent_light", "panel": "backrooms:block/fluorescent_light", "tile": "backrooms:block/ceiling_tile"},
    "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "light_emission": 15, "shade": False, "faces": {
        "down": {"uv": [0, 0, 16, 16], "texture": "#panel", "cullface": "down"},
        "up": {"uv": [0, 0, 16, 16], "texture": "#tile", "cullface": "up"},
        **{d: {"uv": [0, 0, 16, 16], "texture": "#tile", "cullface": d} for d in ("north", "south", "east", "west")}}}]})

names = ["wallpaper", "wallpaper_stained", "wallpaper_baseboard", "wallpaper_baseboard_stained", "carpet", "ceiling_tile", "fluorescent_light"]
lang = {}
for n in names:
    w(f"blockstates/{n}.json", {"variants": {"": {"model": f"backrooms:block/{n}"}}})
    w(f"items/{n}.json", {"model": {"type": "minecraft:model", "model": f"backrooms:block/{n}"}})
    lang[f"block.backrooms.{n}"] = "Level 0 " + n.replace("_", " ").title()
w("lang/en_us.json", lang)
