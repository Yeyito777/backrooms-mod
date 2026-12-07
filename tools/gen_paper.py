#!/usr/bin/env python3
"""Aged paper sheet for the book screens (textures/gui/paper.png), one texel per GUI pixel.

Warm off-white with fibre noise, edges a little darker and ragged, one faint damp stain and a fold line:
a page found in the Backrooms. Usage: python3 tools/gen_paper.py
"""
import os
import numpy as np
from PIL import Image

W, H = 148, 180
rng = np.random.default_rng(7)
out = os.path.join(os.path.dirname(__file__), "..", "src/main/resources/assets/backrooms/textures/gui/paper.png")

base = np.array([214, 204, 178], float)
y, x = np.mgrid[0:H, 0:W].astype(float)
# fibre noise: fine grain plus a softer, horizontally stretched layer
grain = rng.normal(0, 3.2, (H, W))
soft = rng.normal(0, 1, (H // 6 + 2, W // 2 + 2))
soft = np.kron(soft, np.ones((6, 2)))[:H, :W] * 2.5
shade = grain + soft
# edges darker (dist to nearest edge)
d = np.minimum(np.minimum(x, W - 1 - x), np.minimum(y, H - 1 - y))
shade -= np.clip(8 - d, 0, 8) ** 1.5 * 0.7
# damp stain, lower right, ring darker than its middle
cx, cy, r = W * 0.72, H * 0.78, 22
rr = np.hypot(x - cx, (y - cy) * 1.2)
stain = np.exp(-((rr - r) / 3.0) ** 2) * 9 + np.clip(1 - rr / r, 0, 1) * 4
shade -= stain
# horizontal fold a third of the way down
shade -= np.exp(-((y - H * 0.36) / 0.8) ** 2) * 7
shade += np.exp(-((y - H * 0.36 - 1.5) / 0.8) ** 2) * 3
img = np.clip(base[None, None, :] + shade[..., None] * np.array([0.95, 1.0, 1.1]), 0, 255)
# warmer (yellowed) towards the edges
img[..., 1] -= np.clip(14 - d, 0, 14) * 0.35
img[..., 2] -= np.clip(14 - d, 0, 14) * 0.8
alpha = np.full((H, W), 255.0)
# ragged edge: knock a few edge texels out
edge = d < 1
alpha[edge & (rng.random((H, W)) < 0.35)] = 0
corner = (np.minimum(x, W - 1 - x) + np.minimum(y, H - 1 - y)) < 2
alpha[corner] = 0
rgba = np.dstack([np.clip(img, 0, 255), alpha]).astype(np.uint8)
Image.fromarray(rgba, "RGBA").save(out)
print(out)
