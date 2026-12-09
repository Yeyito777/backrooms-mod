#!/usr/bin/env python3
"""The Bellows' model and animations: prints the cube entity JSON (pipe into `cube entity set backrooms:bellows`).

Run `cube entity uvpack backrooms:bellows` after setting it (keeps painted pixels), then paint.py.
Model space is the game's: pixels, y down, ground at y 24, front -z, +x = the creature's left.

A thing that plugs the end of a dead-end tunnel: a pleated sack of grey-pink hide as wide as the tunnel, its back
against the end wall, folded like the leather of a smith's bellows, with a snout of ringed cartilage at the front.
It breathes the tunnels: the pleats open as it draws a breath down the run, close as it blows it back out scalding.
2.75 blocks wide, 2.25 tall (under the ceiling pipes), about 2.5 deep at rest.
"""
import json


def k(t, v, cr=True):
    return [round(t, 3), v, "catmullrom"] if cr else [round(t, 3), v]


W, H = 44, 36           # the big pleats (the tunnel is 48 wide; ceiling pipes start 37 px up)
w, h = 38, 30           # the folds between them
FLOOR = 24


def pleat(z, big):
    """One fold of hide, centred on the tunnel, standing on the floor; z is its back face, depth toward -z."""
    ww, hh, d = (W, H, 4) if big else (w, h, 3)
    return {"uv": [0, 0], "from": [-ww / 2, FLOOR - hh - (0 if big else 3), z - d], "size": [ww, hh, d]}


# pleats from the back (against the end wall) forward; each fold is its own part so the breath can open them.
# Written in absolute model coordinates, then made relative (cubes to their part's pivot, pivots to the parent's).
ABS = [
    # name, parent, pivot, cubes
    ("body", None, [0, FLOOR, 24], [pleat(24, True)]),                  # the back fold, against the wall
    ("fold1", "body", [0, FLOOR, 20], [pleat(20, False)]),
    ("fold2", "fold1", [0, FLOOR, 17], [pleat(17, True)]),
    ("fold3", "fold2", [0, FLOOR, 13], [pleat(13, False)]),
    ("fold4", "fold3", [0, FLOOR, 10], [pleat(10, True)]),
    ("fold5", "fold4", [0, FLOOR, 6], [pleat(6, False)]),
    # the front board of hide, a little smaller, the snout's root in its middle
    ("face", "fold5", [0, FLOOR, 3], [{"uv": [0, 0], "from": [-20, FLOOR - 34, -1], "size": [40, 32, 4]}]),
    # rings of cartilage narrowing to the mouth, at chest height (18 px up)
    ("snout", "face", [0, 6, -1], [
        {"uv": [0, 0], "from": [-7, -1, -5], "size": [14, 14, 4]},
        {"uv": [0, 0], "from": [-6, 0, -8], "size": [12, 12, 3]},
        {"uv": [0, 0], "from": [-5, 1, -11], "size": [10, 10, 3]},
    ]),
    # the puckered mouth ring: it opens and shuts by scale
    ("lip", "snout", [0, 6, -11], [{"uv": [0, 0], "from": [-4, 2, -13], "size": [8, 8, 2]}]),
]


def build():
    piv = {n: p for n, _, p, _ in ABS}
    out = {}
    nodes = {}
    for name, parent, p, cubes in ABS:
        rel = [{**c, "from": [c["from"][i] - p[i] for i in range(3)]} for c in cubes]
        pp = piv[parent] if parent else [0, 0, 0]
        node = {"pivot": [p[i] - pp[i] for i in range(3)] if parent else p, "cubes": rel}
        nodes[name] = node
        if parent:
            nodes[parent].setdefault("children", {})[name] = node
        else:
            out[name] = node
    return out


parts = build()

FOLDS = ["fold1", "fold2", "fold3", "fold4", "fold5", "face"]


def spread(per, t=None):
    """Every fold eased forward by `per` px (they compound down the chain), so the whole sack lengthens."""
    return {f: {"position": [k(0, [0, 0, 0]), k(t, [0, 0, per])] if t else None} for f in FOLDS}


def folds(keys):
    """keys: [(time, px per fold, scale of the big folds)]"""
    out = {}
    for f in FOLDS:
        out[f] = {"position": [k(t, [0, 0, -p]) for t, p, _ in keys]}
    for f in ("body", "fold2", "fold4"):
        out.setdefault(f, {})["scale"] = [k(t, [s, s, 1]) for t, _, s in keys]
    return out


# idle (6 s loop): slow shallow breathing, the folds easing in and out a pixel, the mouth twitching
I = 6.0
idle = {"length": I, "loop": True, "bones": dict(folds([(0, 0, 1.0), (2.6, 0.6, 1.02), (3.2, 0.6, 1.02), (I, 0, 1.0)]))}
idle["bones"]["lip"] = {"scale": [k(0, [1, 1, 1]), k(2.6, [0.8, 0.8, 1]), k(3.4, [1, 1, 1]), k(I, [1, 1, 1])]}

# draw (3 s, holds): the breath in: every fold opens (the snout comes 9 px nearer), the big folds swell, the mouth gapes
D = 3.0
draw = {"length": D, "loop": False, "bones": dict(folds([(0, 0, 1.0), (D * 0.8, 1.5, 1.05), (D, 1.6, 1.06)]))}
draw["bones"]["lip"] = {"scale": [k(0, [1, 1, 1]), k(0.4, [1.35, 1.35, 1]), k(D, [1.45, 1.45, 1])]}
draw["bones"]["snout"] = {"rotation": [k(0, [0, 0, 0]), k(D, [-3, 0, 0])]}

# blast (1.4 s, holds): the folds slam shut in a quarter second and the snout kicks, then shudders still
B = 1.4
blast = {"length": B, "loop": False, "bones": dict(folds([(0, 1.6, 1.06), (0.2, -0.4, 0.97), (0.35, 0.1, 1.0), (0.6, -0.2, 0.99), (B, 0, 1.0)]))}
blast["bones"]["lip"] = {"scale": [k(0, [1.45, 1.45, 1]), k(0.1, [1.7, 1.7, 1]), k(0.9, [1.2, 1.2, 1]), k(B, [0.9, 0.9, 1])]}
blast["bones"]["snout"] = {"rotation": [k(0, [-3, 0, 0]), k(0.15, [6, 0, 0]), k(0.3, [-2, 2, 0]), k(0.5, [2, -2, 0]), k(B, [0, 0, 0])]}

# choke (2.0 s, holds): its mouth stopped with a patch: it heaves against it, swelling and shuddering
C = 2.0
choke_keys = [(0, 0, 1.0)]
for i in range(1, 9):
    t = C * i / 9
    choke_keys.append((t, 0.6 + 0.12 * i + (0.25 if i % 2 else -0.25), 1.0 + 0.012 * i + (0.01 if i % 2 else -0.01)))
choke_keys.append((C, 1.5, 1.1))
choke = {"length": C, "loop": False, "bones": dict(folds(choke_keys))}
choke["bones"]["lip"] = {"scale": [k(0, [1, 1, 1]), k(0.2, [0.55, 0.55, 1]), k(C, [0.5, 0.5, 1])]}
choke["bones"]["snout"] = {"rotation": [k(t, [(-4 if i % 2 else 4), (3 if i % 3 else -3), 0]) for i, t in enumerate([0.2 * j for j in range(11)])]}

# death (1.6 s, holds): the breath goes out of it for good: the folds sag shut and down, the snout droops to the floor
X = 1.6
death = {"length": X, "loop": False, "bones": dict(folds([(0, 1.5, 1.1), (0.5, -0.5, 0.96), (X, -0.6, 0.9)]))}
death["bones"]["snout"] = {"rotation": [k(0, [0, 0, 0]), k(X, [28, 0, 0])], "position": [k(0, [0, 0, 0]), k(X, [0, -5, 0])]}
death["bones"]["lip"] = {"scale": [k(0, [0.5, 0.5, 1]), k(X, [0.8, 0.6, 1])]}

model = {
    "texture": "backrooms:entity/bellows/bellows",
    "texture_size": [256, 256],
    "hitbox": [2.6, 2.25],
    "eye_height": 1.1,
    "shadow": 0.0,
    "parts": parts,
    "animations": {"idle": idle, "draw": draw, "blast": blast, "choke": choke, "death": death},
}

if __name__ == '__main__':
    print(json.dumps(model, indent=1))
