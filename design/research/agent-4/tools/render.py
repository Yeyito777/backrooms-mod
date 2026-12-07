#!/usr/bin/env python3
"""Tiny offline Minecraft-style block renderer for checking looks without the game.

Reads blockstates/models/textures straight from the mod's resources and from the vanilla 26.3 assets, follows
vanilla's model rules (parents, #texture refs, auto UVs, face UV rotation, element rotation, blockstate x/y rotation,
multipart, weighted random variants, cullface), and lights faces the way the game does: fixed directional face shade
(up 1.0, N/S 0.8, E/W 0.6, down 0.5), smooth per-vertex light with ambient occlusion, block light + sky light through
a vanilla-like lightmap, and element light_emission. Textures are sampled nearest-neighbour; animated textures pick
the frame active at a given game tick. Cutout pixels (alpha 0) are discarded, translucent ones blended back-to-front.
"""
import json, math, os, hashlib
from collections import deque
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
MOD = os.path.join(HERE, '../mod/src/main/resources/assets')
VANILLA = os.path.expanduser('~/.cache/cube/vanilla/current/assets')

DIR_VEC = {'down': (0, -1, 0), 'up': (0, 1, 0), 'north': (0, 0, -1), 'south': (0, 0, 1), 'west': (-1, 0, 0),
           'east': (1, 0, 0)}
SHADE = {'down': 0.5, 'up': 1.0, 'north': 0.8, 'south': 0.8, 'west': 0.6, 'east': 0.6}
TINTS = {'grass': (145 / 255, 189 / 255, 89 / 255)}

# Blocks that are full opaque cubes (cull neighbours, block light, occlude for AO, sturdy for pipe walls).
FULL = {'backrooms:wallpaper', 'backrooms:wallpaper_baseboard', 'backrooms:moist_carpet',
        'backrooms:moist_carpet_puddle', 'backrooms:wet_carpet', 'backrooms:ceiling_tile',
        'backrooms:level2_concrete', 'minecraft:grass_block', 'minecraft:dirt', 'minecraft:stone_bricks',
        'minecraft:smooth_sandstone', 'minecraft:iron_block', 'minecraft:stone', 'minecraft:sandstone',
        'minecraft:cut_sandstone', 'minecraft:yellow_wool', 'minecraft:white_wool', 'minecraft:bricks',
        'minecraft:smooth_stone', 'minecraft:oak_planks', 'minecraft:birch_planks', 'minecraft:gray_concrete',
        'minecraft:polished_andesite', 'minecraft:andesite', 'minecraft:mud_bricks', 'minecraft:tuff',
        'minecraft:packed_mud', 'minecraft:bedrock', 'minecraft:yellow_terracotta', 'minecraft:terracotta',
        'minecraft:glowstone', 'minecraft:sea_lantern', 'minecraft:copper_block', 'minecraft:end_stone',
        'minecraft:hay_block', 'minecraft:deepslate_tiles', 'minecraft:polished_deepslate',
        'minecraft:cobblestone', 'minecraft:stone_bricks'}
STURDY_EXTRA = {'backrooms:fluorescent_light'}
EMIT = {'backrooms:fluorescent_light': 15, 'minecraft:glowstone': 15, 'minecraft:sea_lantern': 15,
        'minecraft:lantern': 15}


def split_id(i, kind):
    ns, p = i.split(':', 1) if ':' in i else ('minecraft', i)
    base = MOD if ns == 'backrooms' else VANILLA
    return os.path.join(base, ns, kind, p)


class Assets:
    def __init__(self):
        self.models = {}
        self.states = {}
        self.textures = {}

    def blockstate(self, block):
        if block not in self.states:
            with open(split_id(block, 'blockstates') + '.json') as f:
                self.states[block] = json.load(f)
        return self.states[block]

    def model(self, mid):
        if mid in self.models:
            return self.models[mid]
        with open(split_id(mid, 'models') + '.json') as f:
            m = json.load(f)
        tex = {}
        elements = m.get('elements')
        if 'parent' in m and not m['parent'].endswith('builtin/generated'):
            p = self.model(m['parent'] if ':' in m['parent'] else 'minecraft:' + m['parent'])
            tex.update(p['textures'])
            if elements is None:
                elements = p['elements']
        tex.update(m.get('textures', {}))
        out = {'textures': tex, 'elements': elements or [], 'ao': m.get('ambientocclusion', True)}
        self.models[mid] = out
        return out

    def texture(self, tid):
        if tid in self.textures:
            return self.textures[tid]
        path = split_id(tid, 'textures') + '.png'
        im = np.asarray(Image.open(path).convert('RGBA')).astype(np.float32) / 255.0
        w = im.shape[1]
        nfr = im.shape[0] // w
        frames = [im[i * w:(i + 1) * w] for i in range(nfr)]
        sched = None
        if os.path.exists(path + '.mcmeta'):
            with open(path + '.mcmeta') as f:
                a = json.load(f).get('animation', {})
            ft = a.get('frametime', 1)
            lst = a.get('frames')
            if lst is None:
                lst = list(range(nfr))
            sched = [(e, ft) if isinstance(e, int) else (e['index'], e.get('time', ft)) for e in lst]
        self.textures[tid] = (frames, sched)
        return self.textures[tid]

    def frame(self, tid, tick):
        frames, sched = self.texture(tid)
        if not sched:
            return frames[0]
        total = sum(t for _, t in sched)
        t = tick % total
        for idx, dur in sched:
            if t < dur:
                return frames[idx]
            t -= dur
        return frames[0]


def resolve_tex(textures, ref, depth=0):
    while ref.startswith('#') and depth < 10:
        ref = textures.get(ref[1:], 'minecraft:missingno')
        depth += 1
    return ref if ':' in ref else 'minecraft:' + ref


def matches(when, props):
    if 'OR' in when:
        return any(matches(c, props) for c in when['OR'])
    if 'AND' in when:
        return all(matches(c, props) for c in when['AND'])
    for k, v in when.items():
        if str(props.get(k)) not in str(v).split('|'):
            return False
    return True


def pick(lst, pos):
    if isinstance(lst, dict):
        return lst
    h = int(hashlib.md5(repr(pos).encode()).hexdigest()[:8], 16)
    tot = sum(v.get('weight', 1) for v in lst)
    r = h % tot
    for v in lst:
        r -= v.get('weight', 1)
        if r < 0:
            return v
    return lst[-1]


def state_models(assets, block, props, pos):
    bs = assets.blockstate(block)
    out = []
    if 'variants' in bs:
        for key, val in bs['variants'].items():
            conds = [kv.split('=') for kv in key.split(',') if kv]
            if all(str(props.get(k)) == v for k, v in conds):
                out.append(pick(val, pos))
                break
    else:
        for part in bs['multipart']:
            if 'when' not in part or matches(part['when'], props):
                out.append(pick(part['apply'], pos))
    return out


def rot_matrix(axis, deg):
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    if axis == 'x':
        return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])
    if axis == 'y':
        return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def face_verts(face, f, t):
    x1, y1, z1 = f
    x2, y2, z2 = t
    return {
        'down': [(x1, y1, z2), (x1, y1, z1), (x2, y1, z1), (x2, y1, z2)],
        'up': [(x1, y2, z1), (x1, y2, z2), (x2, y2, z2), (x2, y2, z1)],
        'north': [(x2, y2, z1), (x2, y1, z1), (x1, y1, z1), (x1, y2, z1)],
        'south': [(x1, y2, z2), (x1, y1, z2), (x2, y1, z2), (x2, y2, z2)],
        'west': [(x1, y2, z1), (x1, y1, z1), (x1, y1, z2), (x1, y2, z2)],
        'east': [(x2, y2, z2), (x2, y1, z2), (x2, y1, z1), (x2, y2, z1)],
    }[face]


def auto_uv(face, f, t):
    x1, y1, z1 = f
    x2, y2, z2 = t
    return {'down': [x1, 16 - z2, x2, 16 - z1], 'up': [x1, z1, x2, z2], 'north': [16 - x2, 16 - y2, 16 - x1, 16 - y1],
            'south': [x1, 16 - y2, x2, 16 - y1], 'west': [z1, 16 - y2, z2, 16 - y1],
            'east': [16 - z2, 16 - y2, 16 - z1, 16 - y1]}[face]


def nearest_dir(n):
    best = None
    for k, v in DIR_VEC.items():
        d = n[0] * v[0] + n[1] * v[1] + n[2] * v[2]
        if best is None or d > best[0]:
            best = (d, k)
    return best[1]


class World:
    def __init__(self):
        self.blocks = {}

    def set(self, pos, block, **props):
        if ':' not in block:
            block = 'minecraft:' + block
        self.blocks[tuple(pos)] = (block, {k: str(v).lower() for k, v in props.items()})

    def get(self, pos):
        return self.blocks.get(tuple(pos))

    def full(self, pos):
        b = self.blocks.get(tuple(pos))
        return b is not None and b[0] in FULL

    def sturdy(self, pos):
        b = self.blocks.get(tuple(pos))
        return b is not None and (b[0] in FULL or b[0] in STURDY_EXTRA)


# ---------------------------------------------------------------- pipe connection logic (mirror of PipeBlock.java)
PDIRS = [('down', (0, -1, 0)), ('up', (0, 1, 0)), ('north', (0, 0, -1)), ('south', (0, 0, 1)),
         ('west', (-1, 0, 0)), ('east', (1, 0, 0))]
OPPOSITE = {'down': 'up', 'up': 'down', 'north': 'south', 'south': 'north', 'west': 'east', 'east': 'west'}
AXIS_OF = {'down': 'y', 'up': 'y', 'north': 'z', 'south': 'z', 'west': 'x', 'east': 'x'}


def carries_pipe(world, pos, d):
    b = world.get(pos)
    if b is None:
        return False
    if b[0] == 'backrooms:pipe':
        return True
    return b[0] in ('backrooms:pipe_valve', 'backrooms:pressure_gauge') and b[1].get('axis') == AXIS_OF[d]


def add(p, v):
    return (p[0] + v[0], p[1] + v[1], p[2] + v[2])


def connect_pipes(world):
    """Same rules as PipeBlock.connect, iterated to a fixpoint like the game's neighbour shape updates."""
    vec = dict(PDIRS)

    def flanged(b):
        if b is None:
            return False
        if b[0] in ('backrooms:pipe_valve', 'backrooms:pressure_gauge'):
            return True
        return b[0] == 'backrooms:pipe' and (b[1].get('fitting', 'true') == 'true' or b[1].get('leaking') == 'true')

    for _ in range(50):
        changed = False
        for pos, (block, props) in list(world.blocks.items()):
            if block != 'backrooms:pipe':
                continue

            def is_wall(d):
                q = add(pos, vec[d])
                return not carries_pipe(world, q, d) and world.sturdy(q)

            sides = {}
            pipes = []
            for d, v in PDIRS:
                p = carries_pipe(world, add(pos, v), d)
                sides[d] = 'pipe' if p else 'none'
                if p:
                    pipes.append(d)
            if len(pipes) == 1 and is_wall(OPPOSITE[pipes[0]]):
                sides[OPPOSITE[pipes[0]]] = 'wall'
            elif not pipes:
                for neg, posd in (('down', 'up'), ('west', 'east'), ('north', 'south')):
                    a, b = is_wall(neg), is_wall(posd)
                    if a:
                        sides[neg] = 'wall'
                    if b:
                        sides[posd] = 'wall'
                    if a or b:
                        break
            con = [d for d, _ in PDIRS if sides[d] != 'none']
            straight = len(con) == 2 and sides[OPPOSITE[con[0]]] != 'none'
            self_fl = (not straight) or props.get('leaking') == 'true'
            for d, v in PDIRS:
                if sides[d] == 'pipe' and (self_fl or flanged(world.get(add(pos, v)))):
                    sides[d] = 'joint'
            newp = dict(props)
            newp.setdefault('leaking', 'false')
            newp.update(sides)
            newp['fitting'] = 'false' if straight else 'true'
            if newp != props:
                changed = True
                world.blocks[pos] = (block, newp)
        if not changed:
            break


# ---------------------------------------------------------------- lighting
def light_curve(level):
    f = level / 15.0
    return f / (4.0 - 3.0 * f)


def lightmap(block_level, sky_level, daylight=1.0, gamma=0.5):
    b = light_curve(block_level) * 1.5
    col = np.array([b, b * ((b * 0.6 + 0.4) * 0.6 + 0.4), b * (b * b * 0.6 + 0.4)])
    s = light_curve(sky_level) * daylight
    col = col + np.array([s, s, s]) * 0.95
    col = col * 0.96 + 0.75 * 0.04
    col = np.clip(col, 0, 1)
    ng = 1 - (1 - col) ** 4
    col = col + (ng - col) * gamma
    col = col * 0.96 + 0.75 * 0.04
    return np.clip(col, 0, 1)


def compute_light(world, sky=True, bounds=None):
    """Block light and sky light flood fills (15 at emitters / open sky, -1 per step, stopped by full blocks)."""
    xs = [p[0] for p in world.blocks]; ys = [p[1] for p in world.blocks]; zs = [p[2] for p in world.blocks]
    x0, x1 = min(xs) - 2, max(xs) + 2
    y0, y1 = min(ys) - 2, max(ys) + 2
    z0, z1 = min(zs) - 2, max(zs) + 2
    blk = {}
    sk = {}
    q = deque()
    for p, (b, _) in world.blocks.items():
        if b in EMIT:
            blk[p] = EMIT[b]
            q.append(p)

    def spread(levels, q):
        while q:
            p = q.popleft()
            l = levels[p] - 1
            if l <= 0:
                continue
            for _, v in PDIRS:
                n = add(p, v)
                if not (x0 <= n[0] <= x1 and y0 <= n[1] <= y1 and z0 <= n[2] <= z1):
                    continue
                if world.full(n):
                    continue
                if levels.get(n, 0) < l:
                    levels[n] = l
                    q.append(n)

    spread(blk, q)
    if sky:
        q = deque()
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                for y in range(y1, y0 - 1, -1):
                    if world.full((x, y, z)):
                        break
                    sk[(x, y, z)] = 15
                    q.append((x, y, z))
        spread(sk, q)
    return blk, sk


# ---------------------------------------------------------------- geometry
def build_quads(world, assets, tick=0, light=None, smooth=True, ambient_sky=15):
    blk, sk = light if light else ({}, {})
    quads = []
    for pos, (block, props) in world.blocks.items():
        for v in state_models(assets, block, props, pos):
            m = assets.model(v['model'] if ':' in v['model'] else 'minecraft:' + v['model'])
            rx, ry = v.get('x', 0), v.get('y', 0)
            R = rot_matrix('y', -ry) @ rot_matrix('x', -rx)
            for el in m['elements']:
                f = np.array(el['from'], float); t = np.array(el['to'], float)
                er = el.get('rotation')
                emission = el.get('light_emission', 0)
                shade = el.get('shade', True)
                for face, fd in el['faces'].items():
                    cull = fd.get('cullface')
                    if cull:
                        cv = R @ np.array(DIR_VEC[cull], float)
                        cd = nearest_dir(cv)
                        if world.full(add(pos, DIR_VEC[cd])):
                            continue
                    verts = np.array(face_verts(face, f, t), float)
                    normal = np.array(DIR_VEC[face], float)
                    if er:
                        if 'axis' in er:
                            M = rot_matrix(er['axis'], er['angle'])
                        else:
                            M = rot_matrix('z', er.get('z', 0)) @ rot_matrix('y', er.get('y', 0)) @ rot_matrix('x', er.get('x', 0))
                        o = np.array(er.get('origin', [8, 8, 8]), float)
                        verts = (verts - o) @ M.T + o
                        normal = M @ normal
                    verts = (verts - 8) @ R.T + 8
                    normal = R @ normal
                    uv = fd.get('uv') or auto_uv(face, f, t)
                    r = fd.get('rotation', 0) // 90
                    corners = [(uv[0], uv[1]), (uv[0], uv[3]), (uv[2], uv[3]), (uv[2], uv[1])]
                    uvs = np.array([corners[(i + r) % 4] for i in range(4)], float)
                    tid = resolve_tex(m['textures'], fd['texture'])
                    tex = assets.frame(tid, tick)
                    tint = None
                    if 'tintindex' in fd and block in ('minecraft:grass_block', 'minecraft:short_grass'):
                        tint = TINTS['grass']
                    wv = verts / 16.0 + np.array(pos, float)
                    ndir = nearest_dir(normal)
                    sh = SHADE[ndir] if shade else 1.0
                    # per-vertex light: average the 4 cells around the vertex in front of the face
                    cols = []
                    for vv in wv:
                        p = vv + normal * 0.01
                        ax = [i for i in range(3) if abs(DIR_VEC[ndir][i]) < 0.5]
                        lb = []; ls = []; occ = 0; n = 0
                        for da in (-0.5, 0.5):
                            for db in (-0.5, 0.5):
                                c = p.copy()
                                c[ax[0]] += da * (1 if smooth else 0)
                                c[ax[1]] += db * (1 if smooth else 0)
                                cell = tuple(int(math.floor(x)) for x in c)
                                if world.full(cell):
                                    occ += 1
                                    continue
                                lb.append(blk.get(cell, 0)); ls.append(sk.get(cell, 0) if sk else ambient_sky)
                                n += 1
                        if n == 0:
                            lb, ls = [0], [0]
                        bl = max(sum(lb) / len(lb), emission)
                        sl = sum(ls) / len(ls)
                        ao = (4 - occ + occ * 0.2) / 4.0 if (smooth and m['ao']) else 1.0
                        if emission > 0:
                            ao = 1.0  # emissive quads skip ambient occlusion
                        c = lightmap(bl, sl) * ao * sh
                        cols.append(c)
                    quads.append((wv, uvs, tex, np.array(cols), tint))
    return quads


# ---------------------------------------------------------------- rasterizer
class Camera:
    def __init__(self, pos, yaw, pitch, fov=70.0, w=960, h=540):
        """yaw/pitch in Minecraft convention: yaw 0 looks south (+z), 90 west (-x), 180 north, 270 east; pitch +
        looks down."""
        self.pos = np.array(pos, float)
        self.w, self.h = w, h
        y, p = math.radians(yaw), math.radians(pitch)
        fwd = np.array([-math.sin(y) * math.cos(p), -math.sin(p), math.cos(y) * math.cos(p)])
        right = np.cross(fwd, [0, 1, 0]); right /= np.linalg.norm(right)
        up = np.cross(right, fwd)
        self.fwd, self.right, self.up = fwd, right, up
        self.f = (h / 2) / math.tan(math.radians(fov) / 2)

    @staticmethod
    def look_at(pos, target, fov=70.0, w=960, h=540):
        d = np.array(target, float) - np.array(pos, float)
        yaw = math.degrees(math.atan2(-d[0], d[2]))
        pitch = -math.degrees(math.atan2(d[1], math.hypot(d[0], d[2])))
        return Camera(pos, yaw, pitch, fov, w, h)

    def project(self, pts):
        d = pts - self.pos
        z = d @ self.fwd
        x = d @ self.right
        y = d @ self.up
        return np.stack([self.w / 2 + x * self.f / z, self.h / 2 - y * self.f / z, z], -1)


def render(world, cam, assets=None, tick=0, sky=True, bg=(120, 167, 255), smooth=True, ambient_sky=15,
           extra_quads=None):
    assets = assets or Assets()
    light = compute_light(world, sky=sky)
    if not sky:
        light = (light[0], {})
    quads = build_quads(world, assets, tick, light, smooth, ambient_sky if sky else 0)
    if extra_quads:
        quads += extra_quads
    W, H = cam.w, cam.h
    color = np.zeros((H, W, 3), np.float32); color[:] = np.array(bg, np.float32) / 255
    depth = np.full((H, W), np.inf, np.float32)
    translucent = []
    near = 0.05
    for (wv, uvs, tex, cols, tint) in quads:
        P = cam.project(wv)
        if np.all(P[:, 2] < near):
            continue
        if np.any(P[:, 2] < near):
            continue  # skip quads crossing the near plane (camera is kept out of geometry)
        # back-face cull
        e1 = P[1, :2] - P[0, :2]; e2 = P[2, :2] - P[0, :2]
        e3 = P[3, :2] - P[0, :2]
        area = (e1[0] * e2[1] - e1[1] * e2[0]) + (e2[0] * e3[1] - e2[1] * e3[0])
        if area >= 0:
            continue
        has_tr = np.any((tex[..., 3] > 0.02) & (tex[..., 3] < 0.98))
        for tri in ((0, 1, 2), (0, 2, 3)):
            item = (P[list(tri)], uvs[list(tri)], tex, cols[list(tri)], tint)
            if has_tr:
                translucent.append((P[list(tri), 2].mean(), item))
            else:
                raster(item, color, depth, False)
    translucent.sort(key=lambda x: -x[0])
    for _, item in translucent:
        raster(item, color, depth, True)
    return (np.clip(color, 0, 1) * 255).astype(np.uint8)


def raster(item, color, depth, blend):
    P, uv, tex, cols, tint = item
    H, W = depth.shape
    xs, ys = P[:, 0], P[:, 1]
    x0 = max(int(math.floor(xs.min())), 0); x1 = min(int(math.ceil(xs.max())), W - 1)
    y0 = max(int(math.floor(ys.min())), 0); y1 = min(int(math.ceil(ys.max())), H - 1)
    if x0 > x1 or y0 > y1:
        return
    gx, gy = np.meshgrid(np.arange(x0, x1 + 1) + 0.5, np.arange(y0, y1 + 1) + 0.5)
    (ax, ay), (bx, by), (cx, cy) = P[0, :2], P[1, :2], P[2, :2]
    den = (by - cy) * (ax - cx) + (cx - bx) * (ay - cy)
    if abs(den) < 1e-9:
        return
    w0 = ((by - cy) * (gx - cx) + (cx - bx) * (gy - cy)) / den
    w1 = ((cy - ay) * (gx - cx) + (ax - cx) * (gy - cy)) / den
    w2 = 1 - w0 - w1
    eps = -1e-6
    inside = (w0 >= eps) & (w1 >= eps) & (w2 >= eps)
    if not inside.any():
        return
    iz = 1.0 / P[:, 2]
    zi = w0 * iz[0] + w1 * iz[1] + w2 * iz[2]
    z = 1.0 / zi
    u = (w0 * uv[0, 0] * iz[0] + w1 * uv[1, 0] * iz[1] + w2 * uv[2, 0] * iz[2]) * z
    v = (w0 * uv[0, 1] * iz[0] + w1 * uv[1, 1] * iz[1] + w2 * uv[2, 1] * iz[2]) * z
    th, tw = tex.shape[:2]
    tj = np.clip(np.floor(v / 16.0 * th), 0, th - 1).astype(int)
    ti = np.clip(np.floor(u / 16.0 * tw), 0, tw - 1).astype(int)
    # sample at texel centres: nudge exact borders inward
    texel = tex[tj, ti]
    alpha = texel[..., 3]
    c = (w0[..., None] * cols[0] + w1[..., None] * cols[1] + w2[..., None] * cols[2])
    rgb = texel[..., :3] * c
    if tint is not None:
        rgb = rgb * np.array(tint)
    region = depth[y0:y1 + 1, x0:x1 + 1]
    m = inside & (z < region) & (alpha > 0.1 if not blend else alpha > 0.01)
    if not blend:
        region[m] = z[m]
        color[y0:y1 + 1, x0:x1 + 1][m] = rgb[m]
    else:
        dst = color[y0:y1 + 1, x0:x1 + 1]
        a = alpha[..., None]
        dst[m] = (rgb * a + dst * (1 - a))[m]


def save(img, path, scale=1):
    im = Image.fromarray(img)
    if scale != 1:
        im = im.resize((im.width * scale, im.height * scale), Image.NEAREST)
    im.save(path)
