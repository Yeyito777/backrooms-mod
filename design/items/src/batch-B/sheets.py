#!/usr/bin/env python3
"""sheet.png (inventory slots at GUI 3x, batch B next to vanilla) and hotbar.png
(vanilla hotbar sprite at GUI 2x and 3x over a cube first-person render).
Run after paint.py. Optional arg: a background PNG for the hotbar (default: none = grey)."""
import os, sys
from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MINE = os.path.join(ROOT, "assets/backrooms/textures/item")
VAN = os.path.expanduser("~/.cache/cube/vanilla/current/assets/minecraft/textures")
OURS = ["bandage", "splint", "tourniquet", "antiseptic", "painkillers", "sedatives",
        "adrenaline", "suture_kit", "first_aid_kit"]
VANILLA = ["paper", "stick", "lead", "potion", "honey_bottle", "shears", "glass_bottle"]


def sprite(name):
    p = os.path.join(MINE, name + ".png")
    if not os.path.exists(p):
        p = os.path.join(VAN, "item", name + ".png")
    return Image.open(p).convert("RGBA")


def slot(s):
    """an 18x18 inventory slot at scale s"""
    im = Image.new("RGBA", (18, 18), (0x8b, 0x8b, 0x8b, 255))
    d = ImageDraw.Draw(im)
    d.line([(0, 0), (16, 0)], fill=(0x37, 0x37, 0x37, 255))
    d.line([(0, 0), (0, 16)], fill=(0x37, 0x37, 0x37, 255))
    d.line([(1, 17), (17, 17)], fill=(255, 255, 255, 255))
    d.line([(17, 1), (17, 17)], fill=(255, 255, 255, 255))
    return im.resize((18 * s, 18 * s), Image.NEAREST)


def sheet():
    s = 3
    rows = [OURS, VANILLA]
    cw, ch = 18 * s + 30, 18 * s + 26
    W = 16 + cw * max(len(r) for r in rows)
    H = 16 + ch * len(rows)
    out = Image.new("RGBA", (W, H), (0xc6, 0xc6, 0xc6, 255))
    d = ImageDraw.Draw(out)
    for j, row in enumerate(rows):
        for i, n in enumerate(row):
            x, y = 8 + i * cw + 15, 8 + j * ch
            out.alpha_composite(slot(s), (x, y))
            out.alpha_composite(sprite(n).resize((16 * s, 16 * s), Image.NEAREST), (x + s, y + s))
            label = n if j == 0 else "mc:" + n
            tw = d.textlength(label)
            d.text((x + 9 * s - tw / 2, y + 18 * s + 4), label, fill=(0x3f, 0x3f, 0x3f, 255))
    out.save(os.path.join(ROOT, "sheet.png"))


def hotbar(bg=None):
    bar = Image.open(os.path.join(VAN, "gui/sprites/hud/hotbar.png")).convert("RGBA")  # 182x22
    sel = Image.open(os.path.join(VAN, "gui/sprites/hud/hotbar_selection.png")).convert("RGBA")
    bars = [
        OURS,
        ["bandage", "paper", "painkillers", "potion", "splint", "stick", "adrenaline", "shears",
         "first_aid_kit"],
        ["antiseptic", "honey_bottle", "sedatives", "map", "tourniquet", "lead", "suture_kit",
         "string", "bread"],
    ]
    panels = []
    for s in (2, 3):
        H = (len(bars) * 26 + 6) * s
        W = (182 + 12) * 3
        if bg:
            b = Image.open(bg).convert("RGBA")
            panel = b.resize((W, int(b.size[1] * W / b.size[0])), Image.LANCZOS).crop((0, 0, W, H))
            if panel.size[1] < H:
                panel = panel.resize((W, H))
        else:
            panel = Image.new("RGBA", (W, H), (0x6d, 0x8a, 0x4f, 255))
        for j, items in enumerate(bars):
            ox, oy = 6 * s, (6 + j * 26) * s
            panel.alpha_composite(bar.resize((182 * s, 22 * s), Image.NEAREST), (ox, oy))
            for i, n in enumerate(items):
                panel.alpha_composite(sprite(n).resize((16 * s, 16 * s), Image.NEAREST),
                                      (ox + (3 + i * 20) * s, oy + 3 * s))
            if j == 0:
                panel.alpha_composite(sel.resize((24 * s, 23 * s), Image.NEAREST),
                                      (ox - s, oy - s))
        panels.append(panel)
    W = max(p.size[0] for p in panels)
    out = Image.new("RGBA", (W, sum(p.size[1] for p in panels)), (0, 0, 0, 255))
    y = 0
    for p in panels:
        out.alpha_composite(p, (0, y))
        y += p.size[1]
    out.save(os.path.join(ROOT, "hotbar.png"))


if __name__ == "__main__":
    sheet()
    hotbar(sys.argv[1] if len(sys.argv) > 1 else None)
