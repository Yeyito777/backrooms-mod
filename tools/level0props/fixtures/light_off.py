"""The fluorescent light's unlit look (lit=false): each tube and lens texture's dimmest animation frame, darkened and
a touch cooler, as a still 16x16 texture. Run from the repo root after changing the lit textures."""
from PIL import Image

T = 'src/main/resources/assets/backrooms/textures/block/'
for v in 'abc':
    for part, k in (('tube', 0.62), ('lens', 0.55)):
        f = Image.open(f'{T}fluorescent_{part}_{v}.png').convert('RGBA').crop((0, 32, 16, 48))
        px = f.load()
        for y in range(16):
            for x in range(16):
                r, g, b, a = px[x, y]
                px[x, y] = (int(r * k), int(g * k), int(b * k * 1.04), a)
        f.save(f'{T}fluorescent_{part}_{v}_off.png')
