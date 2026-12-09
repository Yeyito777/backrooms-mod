#!/usr/bin/env python3
"""Paints the Shipment from `cube entity faces backrooms:shipment` (needs a cube server on $CUBE_SOCKET).

Skin: milky grey stretch film wound round and round it (diagonal winding lines, a sheen, darker where the layers
are thin and something shows through), yellow polyester strapping round the chest, the waist and over the shoulders
with steel seals, kraft card corner boards on the shoulders, brown packing tape round the jaw, and a white shipping
label on its chest (a red band, a barcode, lines of print too small to read). The face is film pulled tight over a
brow and a nose: shadows where the eyes and mouth would be. Torn film at the wrists and down its back is ragged.

  python3 paint.py
"""
import os
import subprocess
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../src/main/resources/assets/backrooms')
TEX = os.path.join(ROOT, 'textures/entity/shipment')
CUBE = os.path.expanduser('~/Workspace/exocortex/helper-tools/cube/cube')
ID = 'backrooms:shipment'

FL = '#7d8287 #92979b #a7abae #b9bdbf #cacdce #dcdedf'.split()   # stretch film, dark to light
SH = '#55595e #63676c'.split()                                   # where something shows through
ST = '#8a6c1c #b38f2b #d1ad3e #e3c55e'.split()                   # yellow strapping
SE = '#6a6c6d #8f9192 #b3b5b5'.split()                           # steel seals
KR = '#6e5232 #87663f #9f7b4c #b38f5c'.split()                   # kraft card
TP = '#7c5a2a #96713a #ad8749'.split()                           # packing tape
LB = '#d9d5c8 #ebe8de'.split()                                   # label paper
DT = '#4e5052 #5e6163'.split()                                   # dirt at the feet


def faces():
    out = subprocess.run([CUBE, 'entity', 'faces', ID], capture_output=True, text=True, check=True).stdout
    F = {}
    for line in out.splitlines():
        p = line.split()
        if len(p) >= 7 and not line.startswith('#'):
            F[(p[0], int(p[1]), p[2])] = tuple(map(int, p[3:7]))
    return F


def rgb(c, a=255):
    return tuple(int(c[i:i + 2], 16) for i in (1, 3, 5)) + (a,)


def h(i, j, s=0):
    return (i * 73 + j * 151 + s * 37 + (i * j) % 7 * 11) % 100


SIDES = ('front', 'back', 'left', 'right')
ALL = SIDES + ('top', 'bottom')


def film(seed, slope=1):
    """Film wound round and round: soft winding lines on the diagonal, a sheen down the middle, a thin patch now and
    then where something shows through."""
    def fn(i, j, w, hh):
        d = (j * 2 + i * slope + seed) % 9
        r = h(i, j, seed)
        if r < 2:
            return SH[1]
        if d == 0:
            return FL[4]
        if d == 5 and r < 70:
            return FL[1]
        mid = w / 2 - 0.5
        return FL[3] if abs(i - mid) < max(1.0, w / 6) else FL[2]
    return fn


def strapped(base, rows=(), cols=()):
    def fn(i, j, w, hh):
        if j in rows:
            k = rows.index(j)
            return ST[2] if k % 2 == 0 else ST[1]
        if i in cols:
            k = cols.index(i)
            return ST[3] if k % 2 == 0 else ST[1]
        return base(i, j, w, hh)
    return fn


def main():
    F = faces()
    img = Image.new('RGBA', (128, 64), (0, 0, 0, 0))
    px = img.load()

    def paint(part, cube, name, fn):
        if (part, cube, name) not in F:
            return
        x0, y0, w, hh = F[(part, cube, name)]
        for j in range(hh):
            for i in range(w):
                c = fn(i, j, w, hh)
                if c is not None:
                    px[x0 + i, y0 + j] = c if isinstance(c, tuple) else rgb(c)

    def flat(c):
        return lambda i, j, w, hh: c

    # torso: film, a strap round the chest and one round the waist, two over the shoulders down front and back
    chest, waist = (3, 4), (10, 11)
    paint('body', 0, 'front', strapped(film(1), rows=chest + waist, cols=(1, 2, 6, 7)))
    paint('body', 0, 'back', strapped(film(2, -1), rows=chest + waist, cols=(1, 2, 6, 7)))
    paint('body', 0, 'left', strapped(film(3), rows=chest + waist))
    paint('body', 0, 'right', strapped(film(4, -1), rows=chest + waist))
    paint('body', 0, 'top', strapped(film(5), cols=(1, 2, 6, 7)))
    paint('body', 0, 'bottom', flat(FL[1]))
    x0, y0, w, hh = F[('body', 0, 'front')]
    for (i, j) in ((4, 3), (4, 4), (4, 10), (4, 11)):     # the strap seals, steel, where the bands cross the middle
        px[x0 + i, y0 + j] = rgb(SE[2] if j in (3, 10) else SE[0])
    # card corner boards on the shoulders: kraft, a darker fold line, straps over them
    for c in (1, 2):
        for s in ALL:
            paint('body', c, s, lambda i, j, w, hh, s=s: KR[0] if (s in ('front', 'back') and (i == 0 or j == hh - 1))
                  else KR[3] if j == 0 and s != 'bottom' else KR[1] if h(i, j, 50 + c) < 25 else KR[2])
        if ('body', c, 'top') not in F:
            continue
        x0, y0, w, hh = F[('body', c, 'top')]
        for j in range(hh):
            for i in (1, 2) if c == 1 else (0, 1):
                px[x0 + i, y0 + j] = rgb(ST[2] if i % 2 else ST[1])
    # the shipping label: white, a red band, a barcode, small print
    def label(i, j, w, hh):
        if j == 0:
            return '#a3282a' if i < 2 else LB[1]
        return '#3c3c3c' if i % 2 == 0 else LB[0]
    paint('body', 3, 'front', label)
    for s in ('top', 'bottom', 'left', 'right', 'back'):
        paint('body', 3, s, flat(LB[0]))

    # torn film tail down its back: ragged bottom, see-through holes
    def tatter(seed):
        def fn(i, j, w, hh):
            if j >= hh - 3 and h(i, j, seed) < 30 + (j - (hh - 3)) * 25:
                return None
            if h(i, j, seed + 1) < 7:
                return None
            return film(seed)(i, j, w, hh)
        return fn
    for s in ALL:
        paint('tail', 0, s, tatter(60))
    for side in ('right_shred', 'left_shred'):
        for s in ALL:
            paint(side, 0, s, tatter(70))

    # head: wrapped; the front pulled tight over a face: hollows for the eyes, the mouth's shadow under the tape
    for s in ('back', 'left', 'right'):
        paint('head', 0, s, film(20 + len(s), 1 if s != 'back' else -1))
    paint('head', 0, 'top', film(30))
    paint('head', 0, 'bottom', flat(FL[0]))

    def face(i, j, w, hh):
        if j in (2, 3) and i in (1, 2, 4, 5):          # eye hollows, under the brow
            return SH[0] if j == 3 else SH[1]
        if j == 4 and i in (2, 4):
            return FL[1]
        if j == 5 and 2 <= i <= 4:
            return SH[1]
        return (FL[4] if (i + j) % 4 == 0 else FL[3]) if j < 2 else film(33)(i, j, w, hh)
    paint('head', 0, 'front', face)
    for s in ALL:
        paint('head', 1, s, lambda i, j, w, hh, s=s: FL[5] if s == 'top' else FL[4])     # brow: film stretched thin, bright
        paint('head', 2, s, lambda i, j, w, hh, s=s: FL[5] if s in ('front', 'top') else FL[3])   # nose
        paint('head', 3, s, lambda i, j, w, hh, s=s: TP[2] if (i + j * 3) % 5 == 0 else TP[1] if s != 'bottom' else TP[0])

    # arms: film; a strap ring above the elbow; the hand end a lump wrapped thicker
    for side in ('right_arm', 'left_arm'):
        for s in SIDES:
            paint(side, 0, s, lambda i, j, w, hh, s=s: (ST[2] if j == 4 else ST[1]) if j in (4, 5)
                  else (FL[2] if h(i, j, 81) < 60 else FL[1]) if j >= hh - 3 else film(80 + len(s))(i, j, w, hh))
        paint(side, 0, 'top', flat(FL[3]))
        paint(side, 0, 'bottom', flat(FL[1]))

    # legs: wrapped together at the shins in the same film, dirty at the feet
    for leg in ('right_leg', 'left_leg'):
        for s in SIDES:
            paint(leg, 0, s, lambda i, j, w, hh, s=s: (DT[0] if j == hh - 1 else DT[1]) if j >= hh - 2
                  else (ST[2] if j == 5 else ST[1]) if j in (5, 6) else film(90 + len(s), -1)(i, j, w, hh))
        paint(leg, 0, 'top', flat(FL[2]))
        paint(leg, 0, 'bottom', flat(DT[0]))

    os.makedirs(TEX, exist_ok=True)
    img.save(os.path.join(TEX, 'shipment.png'))
    egg()


def egg():
    """Spawn egg: film grey with a yellow strap and a red label spot."""
    base = Image.open(os.path.join(ROOT, 'textures/item/night_watchman_spawn_egg.png')).convert('RGBA')
    out = Image.new('RGBA', base.size, (0, 0, 0, 0))
    a, o = base.load(), out.load()
    for y in range(base.size[1]):
        for x in range(base.size[0]):
            if a[x, y][3] == 0:
                continue
            lum = sum(a[x, y][:3]) / 3
            if y in (7, 8):
                c = ST[2] if lum > 40 else ST[0]
            elif (x, y) in ((6, 10), (7, 10), (6, 11)):
                c = '#a3282a'
            else:
                c = FL[4] if lum > 120 else FL[3] if lum > 60 else FL[1] if lum > 25 else FL[0]
            o[x, y] = rgb(c)
    out.save(os.path.join(ROOT, 'textures/item/shipment_spawn_egg.png'))


if __name__ == '__main__':
    main()
