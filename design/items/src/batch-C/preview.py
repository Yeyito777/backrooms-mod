import sys, os
from PIL import Image, ImageDraw
D = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), 'assets/backrooms/textures/item')
V = '/home/yeyito/.cache/cube/vanilla/current/assets/minecraft/textures/item/'
names = sys.argv[2:]; S = 16
out = Image.new('RGBA', (len(names) * (16 * S + 10), 16 * S + 40), (139, 139, 139, 255))
dr = ImageDraw.Draw(out)
for i, n in enumerate(names):
    p = V + n[2:] + '.png' if n.startswith('v:') else os.path.join(D, n + '.png')
    im = Image.open(p).convert('RGBA').crop((0, 0, 16, 16))
    big = im.resize((16 * S, 16 * S), Image.NEAREST)
    ox = i * (16 * S + 10)
    out.alpha_composite(big, (ox, 0))
    for k in range(17):
        dr.line([(ox + k * S, 0), (ox + k * S, 16 * S)], fill=(120, 120, 120, 90))
        dr.line([(ox, k * S), (ox + 16 * S, k * S)], fill=(120, 120, 120, 90))
    # 1x and 2x
    out.alpha_composite(im, (ox + 2, 16 * S + 4)); out.alpha_composite(im.resize((32, 32), Image.NEAREST), (ox + 24, 16 * S + 4))
out.save(sys.argv[1])
