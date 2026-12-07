import sys
from PIL import Image
T=sys.argv[1]; o=sys.argv[2]
w=Image.open(f'{T}/wallpaper.png'); s=Image.open(f'{T}/wallpaper_stained.png'); b=Image.open(f'{T}/wallpaper_baseboard.png')
c=Image.open(f'{T}/moist_carpet.png'); ce=Image.open(f'{T}/ceiling_tile.png'); l=Image.open(f'{T}/fluorescent_light.png')
sheet=Image.new('RGB',(64*5,64*5))
cols=[[ce,l,ce,ce,l],[w,w,s,w,w],[w,s,w,w,w],[b,b,b,b,b],[c,c,c,c,c]]
for r,row in enumerate(cols):
  for k,im in enumerate(row): sheet.paste(im,(k*64,r*64))
sheet.resize((960,960),Image.NEAREST).save(o)
