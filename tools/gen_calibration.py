"""Bakes the brightness-calibration fractal (design/tools/menus.py ship_bands: pixelated Burning Ship, 214 x 120
cells) as band indices: grey value = band (0 = inside the set, 1-11 escape bands outward, 255 = never shown).
python3 tools/gen_calibration.py"""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, '..', 'design', 'tools'))
import numpy as np
from PIL import Image
import menus
band = menus.ship_bands()
band = np.where(band == 99, 255, band).astype(np.uint8)
out = os.path.join(HERE, '..', 'src/main/resources/assets/backrooms/textures/gui/calibration')
os.makedirs(out, exist_ok=True)
Image.fromarray(band, 'L').save(os.path.join(out, 'ship_bands.png'))
print(band.shape, sorted(set(band.flatten().tolist())))
