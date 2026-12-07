"""Bakes the title screen's backdrop into the mod's textures: a Level 0 maze chunk built from the cube-made
blocks in design/research/agent-3 (wallpaper, baseboard, moist carpet, ceiling tile, fluorescent light), rendered
by cube with in-game lighting (no sky, block light from the fixtures). The lit room is on the right; the corner the
menu sits over is darker, with a light left-edge falloff for the text. The flicker is applied at runtime by tinting.

Needs the cube helper tool on PATH (or $CUBE). python3 tools/gen_title_room.py"""
import os, shutil, subprocess, tempfile, time
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, '..')
BLOCKS = os.path.join(ROOT, 'design/research/agent-3/mod/src/main/resources')
OUT = os.path.join(ROOT, 'src/main/resources/assets/backrooms/textures/gui/title/room.png')
CUBE = os.environ.get('CUBE') or shutil.which('cube') or os.path.expanduser('~/Workspace/exocortex/helper-tools/cube/cube')
W, H = 1920, 1080
B = 'backrooms:'


def scene():
    L = []

    def fill(a, b, c, d, e, f, blk):
        L.append(f'fill {a} {b} {c} {d} {e} {f} block {blk}')

    def add(x, y, z, blk, light=None):
        L.append(f'add {x} {y} {z} block {blk}' + (f' --light {light}' if light else ''))

    def wall(x1, z1, x2, z2):
        fill(x1, 1, z1, x2, 1, z2, B + 'wallpaper_baseboard')
        fill(x1, 2, z1, x2, 4, z2, B + 'wallpaper')

    X0, X1, Z0, Z1 = -26, 22, -34, 6
    fill(X0, 0, Z0, X1, 0, Z1, B + 'moist_carpet')
    fill(X0, 5, Z0, X1, 5, Z1, B + 'ceiling_tile')
    wall(X0, Z0, X1, Z0); wall(X0, Z1, X1, Z1); wall(X0, Z0, X0, Z1); wall(X1, Z0, X1, Z1)
    wall(-4, -6, -4, -1)        # the near corner the menu sits over
    wall(-12, -6, -5, -6)
    wall(-14, -16, -14, -7)
    wall(3, -9, 3, -7)
    wall(9, -4, 10, -3)
    wall(5, -20, 14, -20)       # back wall of the lit room, with a doorway
    fill(9, 1, -20, 10, 3, -20, 'minecraft:air')
    wall(-2, -18, -2, -12)
    wall(15, -14, 15, -6)
    wall(-8, -26, 2, -26)
    wall(-20, -24, -20, -10)
    for x, z in ((6, -8), (2, -12), (11, -10), (7, -15), (-1, -6), (12, -16)):
        add(x, 0, z, B + 'moist_carpet_puddle')
    fill(12, 0, -7, 14, 0, -5, B + 'soaked_carpet')
    lights = ((6, -6), (6, -11), (11, -8), (11, -13), (6, -16), (11, -17),  # the lit room
              (9, -24), (-10, -21),                                       # far ones, for depth
              (1, -4), (-9, 2))                                           # spill into the menu corner
    for x, z in lights:
        add(x, 5, z, B + 'fluorescent_light', 15)
    return '\n'.join(L) + '\n'


def main():
    tmp = tempfile.mkdtemp(prefix='brtitle')
    env = dict(os.environ, CUBE_SOCKET=os.path.join(tmp, 'cube.sock'))
    srv = subprocess.Popen([CUBE, 'serve', '--headless', '--size', f'{W}x{H}', '--project', BLOCKS], env=env,
                           stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    try:
        def cube(*args, stdin=None):
            subprocess.run([CUBE, *args], env=env, input=stdin, text=True, check=True, stdout=subprocess.DEVNULL)
        for _ in range(50):
            if subprocess.run([CUBE, 'ping'], env=env, capture_output=True).returncode == 0:
                break
            time.sleep(0.1)
        cube('scene', 'load', '-', stdin=scene())
        cube('show', 'scene')
        cube('light', 'on'); cube('light', 'sky', '0'); cube('light', 'gamma', '1.0')
        cube('camera', 'fov', '70')
        cube('camera', 'pos', '-6.5', '2.62', '3')
        cube('camera', 'lookat', '4', '2.7', '-14')
        raw = os.path.join(tmp, 'raw.png')
        cube('render', raw, str(W), str(H))
        im = Image.open(raw).convert('RGB')
    finally:
        subprocess.run([CUBE, 'quit'], env=env, capture_output=True)
        srv.wait(timeout=10)
        shutil.rmtree(tmp, ignore_errors=True)
    # light falloff toward the left edge only, so the menu text reads; no vignette
    mask = Image.linear_gradient('L').rotate(-90, expand=True).resize((W, H))  # 255 left .. 0 right
    mask = mask.point([int(150 * max(0.0, (v / 255 - 0.5) / 0.5) ** 1.4) for v in range(256)])
    im = Image.composite(Image.new('RGB', (W, H)), im, mask)
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    im.save(OUT, optimize=True)
    print(im.size, os.path.getsize(OUT))


if __name__ == '__main__':
    main()
