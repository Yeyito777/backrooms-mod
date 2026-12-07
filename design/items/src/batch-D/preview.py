import glob, sys, os
from PIL import Image
os.chdir(os.path.join(os.path.dirname(__file__), '..'))
fs = sorted(glob.glob('assets/backrooms/textures/item/*.png'))
s = 10
o = Image.new('RGBA', (len(fs)*(16*s+12)+12, 16*s+24 + 16*2+12), (139, 139, 139, 255))
for i, f in enumerate(fs):
    im = Image.open(f).convert('RGBA')
    big = im.resize((16*s, 16*s), Image.NEAREST); o.paste(big, (12+i*(16*s+12), 12), big)
    sm = im.resize((32, 32), Image.NEAREST); o.paste(sm, (12+i*(16*s+12), 16*s+24), sm)
    o.paste(im, (60+i*(16*s+12), 16*s+24), im)
o.save(sys.argv[1] if len(sys.argv) > 1 else '/tmp/bD/draft.png')
print([os.path.basename(f) for f in fs])
