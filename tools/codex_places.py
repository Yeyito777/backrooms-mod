#!/usr/bin/env python3
"""Bakes the Codex's place pictures from the in-game shots (scripts/qa places -> build/qa/NNNN_places-<id>.png).

For each shot: textures/gui/codex/places/<id>.png, the entry's picture (5:3 from the middle, 240 x 144, drawn at
80 x 48 GUI pixels), and <id>_icon.png, the grid's (a square from the middle, 48 x 48, drawn at 16 x 16).
A few places look better in another mode's set-up shot (scripts/qa landmarks, level1shapes): those win when present (LANDMARK).
Usage: python3 tools/codex_places.py [QA_DIR...]   (default build/qa); only places with a shot are written.
"""
import glob
import os
import re
import sys

from PIL import Image, ImageEnhance

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "src/main/resources/assets/backrooms/textures/gui/codex/places")
PIC = (240, 144)
ICON = 48
ICON_SIDE = 0.55   # of the shot's height: the icon's square
# place id -> the LandmarksQa shot that shows it best
LANDMARK = {
    "camp": "landmarks-camp-1-inside",
    "hall_of_doors": "landmarks-doors-0-down-the-hall",
    "reception": "landmarks-reception-0-from-the-back",
    "container_yard": "level1world-shape-yard",   # scripts/qa level1shapes
}


def bake(path, pid):
    im = Image.open(path).convert("RGB")
    w, h = im.size
    cw = min(w, h * PIC[0] // PIC[1])
    pic = im.crop(((w - cw) // 2, 0, (w + cw) // 2, h)).resize(PIC, Image.LANCZOS)
    side = int(h * ICON_SIDE)
    cx, cy = w // 2, h // 2
    icon = im.crop((cx - side // 2, cy - side // 2, cx + side // 2, cy + side // 2)).resize((ICON, ICON), Image.LANCZOS)
    # Small and dark reads as mud next to item icons: a little more contrast.
    icon = ImageEnhance.Contrast(icon).enhance(1.25)
    os.makedirs(OUT, exist_ok=True)
    pic.save(os.path.join(OUT, pid + ".png"), optimize=True)
    icon.save(os.path.join(OUT, pid + "_icon.png"), optimize=True)


def main():
    dirs = sys.argv[1:] or [os.path.join(ROOT, "build/qa")]
    shots, best = {}, {}
    for qa in dirs:
        for f in sorted(glob.glob(os.path.join(qa, "*.png"))):
            m = re.search(r"places-([a-z_]+)\.png$", f)
            if m:
                shots[m.group(1)] = f   # the latest of a name wins
            for pid, name in LANDMARK.items():
                if f.endswith("_" + name + ".png"):
                    best[pid] = f
    shots.update(best)
    if not shots:
        sys.exit("no places-*.png in " + " ".join(dirs) + " (run scripts/qa places)")
    for pid, f in shots.items():
        bake(f, pid)
        print(pid, "<-", f)


if __name__ == "__main__":
    main()
