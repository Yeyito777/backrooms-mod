#!/usr/bin/env python3
"""Pose backrooms:sop at every half tick of every animation (like the game's keyframe sampler: linear or
Catmull-Rom by the later keyframe, rotation offsets added to the rest pose, position +y up) and report the
whole model's extent: x span and z span in blocks (the 2.75-block corridor rule), the lowest point (feet must
not go under the floor) and the highest point.

  sweep.py                 summary per animation (maximum spans and where they happen)
  sweep.py ANIM            one line per tick
  sweep.py ANIM TIME -v    every cube's world box at TIME (seconds)
"""
import json, math, os, sys

ENTITY = os.path.join(os.path.dirname(os.path.abspath(__file__)),
                      '../../../src/main/resources/assets/backrooms/cube/entity/sop.json')
M = json.load(open(ENTITY))
LIMIT = 2.75 * 16   # px


def catmull(t, p0, p1, p2, p3):
    return 0.5 * (2 * p1 + (-p0 + p2) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t * t + (-p0 + 3 * p1 - 3 * p2 + p3) * t ** 3)


def sample(keys, t):
    if t <= keys[0][0]:
        return list(keys[0][1])
    if t >= keys[-1][0]:
        return list(keys[-1][1])
    for j in range(1, len(keys)):
        if keys[j][0] >= t:
            i = j - 1
            g = (t - keys[i][0]) / (keys[j][0] - keys[i][0]) if keys[j][0] > keys[i][0] else 1.0
            if len(keys[j]) > 2 and keys[j][2] == 'catmullrom':
                a, b = keys[max(0, i - 1)][1], keys[min(len(keys) - 1, j + 1)][1]
                return [catmull(g, a[k], keys[i][1][k], keys[j][1][k], b[k]) for k in range(3)]
            return [keys[i][1][k] + (keys[j][1][k] - keys[i][1][k]) * g for k in range(3)]
    return list(keys[-1][1])


def rot(r):
    x, y, z = (math.radians(a) for a in r)
    Rx = [[1, 0, 0], [0, math.cos(x), -math.sin(x)], [0, math.sin(x), math.cos(x)]]
    Ry = [[math.cos(y), 0, math.sin(y)], [0, 1, 0], [-math.sin(y), 0, math.cos(y)]]
    Rz = [[math.cos(z), -math.sin(z), 0], [math.sin(z), math.cos(z), 0], [0, 0, 1]]
    return mul(mul(Rz, Ry), Rx)


def mul(A, B):
    return [[sum(A[i][k] * B[k][j] for k in range(3)) for j in range(3)] for i in range(3)]


def app(A, v):
    return [sum(A[i][k] * v[k] for k in range(3)) for i in range(3)]


def pose(anim, t):
    bones = M['animations'][anim]['bones'] if anim else {}
    boxes = []

    def walk(parts, T, R):
        for name, p in parts.items():
            piv = list(p['pivot'])
            r = list(p.get('rotation', [0, 0, 0]))
            b = bones.get(name, {})
            if 'position' in b:
                d = sample(b['position'], t)
                piv = [piv[0] + d[0], piv[1] - d[1], piv[2] + d[2]]
            if 'rotation' in b:
                r = [a + c for a, c in zip(r, sample(b['rotation'], t))]
            o = [T[k] + app(R, piv)[k] for k in range(3)]
            RR = mul(R, rot(r))
            for c in p.get('cubes', []):
                pts = [[o[k] + app(RR, [c['from'][0] + c['size'][0] * i, c['from'][1] + c['size'][1] * j,
                                        c['from'][2] + c['size'][2] * kk])[k] for k in range(3)]
                       for i in (0, 1) for j in (0, 1) for kk in (0, 1)]
                boxes.append((name, [min(q[k] for q in pts) for k in range(3)], [max(q[k] for q in pts) for k in range(3)]))
            walk(p.get('children', {}), o, RR)
    walk(M['parts'], [0, 0, 0], [[1, 0, 0], [0, 1, 0], [0, 0, 1]])
    return boxes


def extent(boxes):
    lo = [min(b[1][k] for b in boxes) for k in range(3)]
    hi = [max(b[2][k] for b in boxes) for k in range(3)]
    return {'x': hi[0] - lo[0], 'z': hi[2] - lo[2], 'low': 24 - hi[1], 'top': 24 - lo[1], 'lo': lo, 'hi': hi}


def ticks(anim):
    n = int(round(M['animations'][anim]['length'] * 40))
    return [i / 40 for i in range(n + 1)]      # every half tick


if __name__ == '__main__':
    args = [a for a in sys.argv[1:] if a != '-v']
    if len(args) == 2:
        for name, lo, hi in pose(args[0], float(args[1])):
            print(f'{name:22s} x {lo[0]:6.1f}..{hi[0]:6.1f}  height {24 - hi[1]:5.1f}..{24 - lo[1]:5.1f}  z {lo[2]:6.1f}..{hi[2]:6.1f}')
        e = extent(pose(args[0], float(args[1])))
        print(f"x {e['x'] / 16:.3f}  z {e['z'] / 16:.3f} blocks  lowest {e['low']:+.2f} px  top {e['top']:.1f} px")
    elif len(args) == 1:
        for t in ticks(args[0]):
            e = extent(pose(args[0], t))
            print(f"t {t:5.3f} s (tick {t * 20:4.1f})  x {e['x'] / 16:.3f}  z {e['z'] / 16:.3f} blocks"
                  f"  lowest {e['low']:+.2f} px  top {e['top']:5.1f} px")
    else:
        ok = True
        print(f'limit {LIMIT / 16} blocks on x and z, sampled every half tick')
        for anim in M['animations']:
            es = [(t, extent(pose(anim, t))) for t in ticks(anim)]
            tx, ex = max(es, key=lambda a: a[1]['x'])
            tz, ez = max(es, key=lambda a: a[1]['z'])
            tl, el = min(es, key=lambda a: a[1]['low'])
            tt, et = max(es, key=lambda a: a[1]['top'])
            bad = ex['x'] > LIMIT or ez['z'] > LIMIT
            ok &= not bad
            print(f"{anim:8s} max x {ex['x'] / 16:.3f} (t {tx:.3f})  max z {ez['z'] / 16:.3f} (t {tz:.3f})"
                  f"  lowest {el['low']:+.2f} px (t {tl:.3f})  top {et['top'] / 16:.3f} blocks (t {tt:.3f})"
                  f"{'  OVER' if bad else ''}")
        sys.exit(0 if ok else 1)
