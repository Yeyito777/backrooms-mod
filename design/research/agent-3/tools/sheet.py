import sys
from PIL import Image, ImageDraw
# usage: sheet.py out.png scale tex1.png tex2.png ... (first frame only of animated)
out, scale, files = sys.argv[1], int(sys.argv[2]), sys.argv[3:]
ims = []
for f in files:
    im = Image.open(f).convert("RGBA")
    w = im.width
    im = im.crop((0, 0, w, w)) if im.height > w else im
    ims.append(im.resize((im.width * scale, im.height * scale), Image.NEAREST))
W = sum(i.width for i in ims) + 8 * (len(ims) + 1)
H = max(i.height for i in ims) + 16
sheet = Image.new("RGBA", (W, H), (40, 40, 40, 255))
x = 8
for i in ims:
    sheet.alpha_composite(i, (x, 8)); x += i.width + 8
sheet.save(out)
