import sys
from PIL import Image, ImageDraw
# usage: montage.py out.png scale path...
out=sys.argv[1]; s=int(sys.argv[2]); paths=sys.argv[3:]
ims=[Image.open(p).convert('RGBA') for p in paths]
ims=[i.crop((0,0,i.width,i.width)) for i in ims]
W=sum(i.width*s+8 for i in ims); H=max(i.height*s for i in ims)+20
o=Image.new('RGBA',(W,H),(40,40,40,255)); d=ImageDraw.Draw(o); x=0
for p,i in zip(paths,ims):
    o.paste(i.resize((i.width*s,i.height*s),Image.NEAREST),(x,0),i.resize((i.width*s,i.height*s),Image.NEAREST))
    d.text((x,H-16),p.split('/')[-1][:18],fill=(255,255,255,255)); x+=i.width*s+8
o.save(out)
