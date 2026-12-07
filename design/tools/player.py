import os
import math
import numpy as np
from PIL import Image
from assets import ASSETS
SKIN = os.path.join(ASSETS, 'textures/entity/player/wide/steve.png')

def rot_y(a):
    c, s = math.cos(a), math.sin(a); return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])
def rot_x(a):
    c, s = math.cos(a), math.sin(a); return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])
def rot_z(a):
    c, s = math.cos(a), math.sin(a); return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])

def box_faces(x0, y0, z0, w, h, d, u, v, inflate=0.0):
    """Model faces viewer at -z. Returns list of (corner origin P, edge U(along tex u), edge V(along tex v, downward), uv rect)."""
    x0 -= inflate; y0 -= inflate; z0 -= inflate
    W, H, D = w + 2 * inflate, h + 2 * inflate, d + 2 * inflate
    x1, y1, z1 = x0 + W, y0 + H, z0 + D
    F = []
    # front (z0): u along +x, v down (-y)
    F.append(((x0, y1, z0), (W, 0, 0), (0, -H, 0), (u + d, v + d, w, h)))
    # entity right side (x0): u from back(z1) to front(z0)
    F.append(((x0, y1, z1), (0, 0, -D), (0, -H, 0), (u, v + d, d, h)))
    # entity left side (x1): u from front(z0) to back(z1)
    F.append(((x1, y1, z0), (0, 0, D), (0, -H, 0), (u + d + w, v + d, d, h)))
    # back (z1): u from x1 to x0
    F.append(((x1, y1, z1), (-W, 0, 0), (0, -H, 0), (u + 2 * d + w, v + d, w, h)))
    # top (y1): u along +x, v from back(z1) to front(z0)
    F.append(((x0, y1, z1), (W, 0, 0), (0, 0, -D), (u + d, v, w, d)))
    # bottom (y0)
    F.append(((x0, y0, z0), (W, 0, 0), (0, 0, D), (u + d + w, v, w, d)))
    return F

def steve_parts(arm_out=0.07, swing=0.0):
    # (faces, pivot, rotation matrix)
    P = []
    def part(box_args, layers, pivot=(0, 0, 0), R=np.eye(3)):
        pid = len({p[3] for p in P})
        P.append((box_faces(*box_args[:6], *box_args[6:8]), pivot, R, pid))
        for (u, v, inf) in layers:
            P.append((box_faces(*box_args[:6], u, v, inf), pivot, R, pid))
    part((-4, 24, -4, 8, 8, 8, 0, 0), [(32, 0, 0.5)])
    part((-4, 12, -2, 8, 12, 4, 16, 16), [(16, 32, 0.25)])
    part((-8, 12, -2, 4, 12, 4, 40, 16), [(40, 32, 0.25)], (-6, 22, 0), rot_z(-arm_out) @ rot_x(swing))
    part((4, 12, -2, 4, 12, 4, 32, 48), [(48, 48, 0.25)], (6, 22, 0), rot_z(arm_out) @ rot_x(-swing))
    part((-4, 0, -2, 4, 12, 4, 0, 16), [(0, 32, 0.25)], (-2, 12, 0), rot_x(-swing * 0.6))
    part((0, 0, -2, 4, 12, 4, 16, 48), [(0, 48, 0.25)], (2, 12, 0), rot_x(swing * 0.6))
    return P

def render(height_px, yaw=-0.45, pitch=0.18, skin=SKIN, ss=2, arm_out=0.07, swing=0.0, light=True, tints=None,
           pose=None, stains=None, return_ids=False, offsets=None, texfx=None):
    """pose: {part_id: extra rotation matrix about the part pivot}.
    stains: {part_id: [(rgb, density, seed, lower_bias), ...]} texel-level grime/blood, denser toward the limb's end."""
    pose = pose or {}; stains = stains or {}; offsets = offsets or {}
    """tints: {part_id: (r, g, b, strength)}; parts 0 head, 1 body, 2 right arm, 3 left arm, 4 right leg, 5 left leg."""
    tints = tints or {}
    tex = np.asarray(Image.open(skin).convert('RGBA')).astype(np.float32)
    TH, TW = tex.shape[:2]
    scale = height_px * ss / 34.0
    Wpx = int(height_px * ss * 0.75); Hpx = int(height_px * ss * 1.05)
    img = np.zeros((Hpx, Wpx, 4), np.float32); zb = np.full((Hpx, Wpx), 1e9, np.float32); ids = np.full((Hpx, Wpx), -1, np.int8)
    Rv = rot_x(pitch) @ rot_y(yaw)
    cx, cy = Wpx / 2, Hpx * 0.97
    Ld = np.array([-0.35, 0.8, -0.5]); Ld /= np.linalg.norm(Ld)
    ys, xs = np.mgrid[0:Hpx, 0:Wpx].astype(np.float32) + 0.5
    for faces, pivot, R, pid in steve_parts(arm_out, swing):
        pv = np.array(pivot, np.float32)
        if pid in pose: R = R @ pose[pid]
        M = Rv @ R
        for (O, U, V, (u0, v0, uw, vh)) in faces:
            O = np.array(O, np.float32); U = np.array(U, np.float32); V = np.array(V, np.float32)
            Ow = M @ (O - pv) + Rv @ (pv + np.array(offsets.get(pid, (0, 0, 0)), np.float32)); Uw = M @ U; Vw = M @ V
            n = np.cross(Uw, Vw)
            # face normal should point outward; front face: U=+x, V=-y -> cross = (+x)x(-y) = -z  (toward viewer) ok
            if n[2] >= 0: continue
            nn = n / (np.linalg.norm(n) + 1e-9)
            shade = 1.0
            if light: shade = 0.62 + 0.38 * max(0.0, float(np.dot(nn * np.array([1, 1, 1]), -Ld * np.array([-1, 1, 1]))))
            # screen: sx = cx + x*scale, sy = cy - y*scale
            A = np.array([[Uw[0], Vw[0]], [-Uw[1], -Vw[1]]], np.float32) * scale
            det = np.linalg.det(A)
            if abs(det) < 1e-6: continue
            Ai = np.linalg.inv(A)
            o2 = np.array([cx + Ow[0] * scale, cy - Ow[1] * scale])
            corners = [o2, o2 + A[:, 0], o2 + A[:, 1], o2 + A[:, 0] + A[:, 1]]
            xmn = int(max(0, min(c[0] for c in corners))); xmx = int(min(Wpx, max(c[0] for c in corners) + 1))
            ymn = int(max(0, min(c[1] for c in corners))); ymx = int(min(Hpx, max(c[1] for c in corners) + 1))
            if xmx <= xmn or ymx <= ymn: continue
            dx = xs[ymn:ymx, xmn:xmx] - o2[0]; dy = ys[ymn:ymx, xmn:xmx] - o2[1]
            s = Ai[0, 0] * dx + Ai[0, 1] * dy; t = Ai[1, 0] * dx + Ai[1, 1] * dy
            inside = (s >= 0) & (s < 1) & (t >= 0) & (t < 1)
            if not inside.any(): continue
            tu = np.clip((u0 + s * uw).astype(int), 0, TW - 1); tv = np.clip((v0 + t * vh).astype(int), 0, TH - 1)
            col = tex[tv, tu]
            z = Ow[2] + s * Uw[2] + t * Vw[2]
            m = inside & (col[..., 3] > 10) & (z < zb[ymn:ymx, xmn:xmx])
            sub = img[ymn:ymx, xmn:xmx]; zs = zb[ymn:ymx, xmn:xmx]
            c2 = col.copy()
            for (srgb, dens, seed, bias) in stains.get(pid, []):
                hsh = ((tu * 73856093) ^ (tv * 19349663) ^ (seed * 83492791)) % 1009 / 1009.0
                hsh2 = (((tu // 2) * 2654435761) ^ ((tv // 2) * 40503) ^ seed) % 997 / 997.0
                tt = (tv - v0) / max(1, vh) if vh > 0 else 0.5
                d_eff = dens * ((1 - bias) + bias * 1.8 * tt)
                sm = (hsh * 0.6 + hsh2 * 0.4) < d_eff
                k = np.where(sm, 0.88, 0.0)[..., None]
                c2[..., :3] = c2[..., :3] * (1 - k) + np.array(srgb, np.float32) * (0.7 + 0.6 * hsh[..., None]) * k
            if texfx and pid in texfx: c2 = texfx[pid](tu, tv, u0, v0, uw, vh, c2)
            c2[..., :3] *= shade
            if pid in tints:
                tr, tg, tb, k = tints[pid]
                lum = c2[..., :3].mean(axis=-1, keepdims=True) / 255.0
                c2[..., :3] = c2[..., :3] * (1 - k) + np.array([tr, tg, tb], np.float32) * (0.35 + 0.9 * lum) * k
            sub[m] = c2[m]; zs[m] = z[m]; ids[ymn:ymx, xmn:xmx][m] = pid
    im = Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), 'RGBA')
    im = im.resize((Wpx // ss, Hpx // ss), Image.LANCZOS)
    if return_ids:
        return im, ids[::ss, ::ss]
    return im

if __name__ == '__main__':
    render(400).save('steve-test.png')
