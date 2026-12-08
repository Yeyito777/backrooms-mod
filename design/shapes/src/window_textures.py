"""Textures for backrooms:interior_window (frame ring, frame depth faces, glass). Run from the repo root."""
from PIL import Image

OUT = "src/main/resources/assets/backrooms/textures/block/"
# Warm off-white painted metal (iron block's ramp, nudged toward the wallpaper's yellow).
M = ["#8f8a7c", "#a8a395", "#bdb8a9", "#cbc6b7", "#d6d1c2", "#dfdacb"]


def rgb(h, a=255):
    return (int(h[1:3], 16), int(h[3:5], 16), int(h[5:7], 16), a)


def frame():
    """Front of the frame bars: flat painted metal, a few worn pixels (bars are cut from it anywhere, so no edges)."""
    im = Image.new("RGBA", (16, 16), rgb(M[3]))
    for p, c in (((6, 0), M[4]), ((0, 9), M[2]), ((11, 15), M[2]), ((3, 6), M[4]), ((14, 2), M[2]), ((9, 12), M[4]),
                 ((1, 14), M[2]), ((12, 8), M[4]), ((7, 4), M[2]), ((15, 11), M[4])):
        im.putpixel(p, rgb(c))
    im.save(OUT + "interior_window_frame.png")


def inner():
    """The frame's depth (the faces lining the opening): plain metal, a channel down the middle holding the pane."""
    im = Image.new("RGBA", (16, 16), rgb(M[3]))
    for x in range(16):
        im.putpixel((x, 0), rgb(M[4]))
        im.putpixel((x, 15), rgb(M[2]))
        im.putpixel((x, 7), rgb(M[1]))
        im.putpixel((x, 8), rgb(M[0]))
    for p in ((3, 4), (12, 11), (9, 2), (5, 13), (14, 5), (1, 10)):
        im.putpixel(p, rgb(M[2]))
    im.save(OUT + "interior_window_inner.png")


def glass():
    """Clear, slightly grey-green pane; two variants carry a short diagonal glint (a window is several blocks wide)."""
    base = (200, 214, 208, 46)
    glints = {
        "": [],
        "_a": [(3, 13), (4, 12), (5, 11), (6, 10), (7, 9)],
        "_b": [(10, 6), (11, 5), (12, 4), (13, 3)],
    }
    for suffix, pts in glints.items():
        im = Image.new("RGBA", (16, 16), base)
        for p in pts:
            im.putpixel(p, (226, 234, 230, 72))
        im.save(OUT + "interior_window_glass" + suffix + ".png")


frame()
inner()
glass()
