#!/usr/bin/env python3
"""Renders the preview set into ../previews/<tag>_*.png from the same scene the SCENE.md commands build."""
import os, sys, time
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from render import Camera, render, save, Assets
from scene import build
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../previews')
os.makedirs(OUT, exist_ok=True)
tag = sys.argv[1] if len(sys.argv) > 1 else 'iter'
only = sys.argv[2:] if len(sys.argv) > 2 else None

VIEWS = {
    'lineup': dict(cam=((6.0, 2.6, -5.5), 0, 18), sky=True),
    'lineup_close': dict(cam=((5.5, 1.6, -2.6), 0, 12), sky=True),
    'room': dict(cam=((5.9, 1.62, 5.6), 20, 8), sky=False),
    'room_up': dict(cam=((6.5, 1.6, 8.5), 0, -55), sky=False),
    'room_back': dict(cam=((10.5, 1.62, 14.5), 145, 10), sky=False),
    'corridor_a': dict(cam=((18.0, 1.62, 0.6), 8, 4), sky=False),
    'corridor_b': dict(cam=((18.3, 1.62, 13.2), 270, 3), sky=False),
    'corner_close': dict(at=((19.6, 1.5, 11.6), (17.5, 3.5, 14.5)), sky=False),
    'tee_close': dict(at=((17.6, 1.9, 6.4), (19.5, 1.7, 8.5)), sky=False),
    'leak_close': dict(at=((18.9, 1.5, 4.6), (17.5, 3.0, 7.0)), sky=False),
    'gauge_close': dict(at=((23.3, 1.5, 14.0), (24.5, 1.5, 12.5)), sky=False),
    'valve_close': dict(at=((17.5, 1.5, 3.6), (19.5, 1.5, 5.5)), sky=False),
    'ceiling_gauge': dict(at=((18.3, 1.2, 1.4), (19.5, 3.5, 3.5)), sky=False),
    'riser_close': dict(at=((23.0, 1.6, 12.6), (25.5, 1.8, 14.5)), sky=False),
}

assets = Assets()
b = build()
w = b.done()
for name, v in VIEWS.items():
    if only and name not in only:
        continue
    t = time.time()
    if 'at' in v:
        cam = Camera.look_at(*v['at'])
    else:
        (pos, yaw, pitch) = v['cam']
        cam = Camera(pos, yaw, pitch)
    img = render(w, cam, assets, tick=v.get('tick', 0), sky=v['sky'], bg=(120, 167, 255) if v['sky'] else (8, 8, 10))
    save(img, os.path.join(OUT, f'{tag}_{name}.png'))
    print(name, round(time.time() - t, 1), 's')
