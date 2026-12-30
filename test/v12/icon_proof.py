#!/usr/bin/env python3
import os as _os
NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
"""Proof render of the v12 status-bar icon (same fit algorithm as app/StatusBmp.kt): white digits on TRANSPARENT,
ink box ≤ 94% width / 80% height, centred on the ink box. 24 dp × 2.8125 (test phone xxhdpi≈450dpi) = 67 px.
Output: v12shots/status_icons.png (alpha on dark + light bars + raw alpha channel), and a check that every icon has
transparent pixels (i.e. it is NOT a filled disc) and opaque ink."""
from PIL import Image, ImageDraw, ImageFont
N=NJ_ROOT + ''; px=67
fonts={0:'Vazirmatn-Black.ttf',1:'Vazirmatn-Bold.ttf',2:'Vazirmatn-Regular.ttf'}
def fa(n): return ''.join(chr(0x6F0+int(c)) for c in str(n))
def icon(day, style, persian=True):
    w=fonts[{0:0,1:1,2:2}.get(style,0)]
    t=fa(day) if persian else str(day)
    im=Image.new('RGBA',(px,px),(0,0,0,0)); d=ImageDraw.Draw(im)
    bw,bh={3:(.60,.50),4:(.66,.52),5:(.66,.52)}.get(style,(.96,.80))
    if style==3: sw=px*.085; d.ellipse([sw/2+1,sw/2+1,px-sw/2-1,px-sw/2-1],outline=(255,255,255,255),width=int(round(sw)))
    if style==4: d.ellipse([1,1,px-1,px-1],fill=(255,255,255,255))
    if style==5: d.rounded_rectangle([1,1,px-1,px-1],radius=px*.26,fill=(255,255,255,255))
    f=ImageFont.truetype(f'{N}/assets/fonts/{w}',100); l,tp,r,b=f.getbbox(t)
    k=min(px*bw/(r-l),px*bh/(b-tp)); f=ImageFont.truetype(f'{N}/assets/fonts/{w}',max(4,int(100*k))); l,tp,r,b=f.getbbox(t)
    x=(px-(r-l))/2-l; y=(px-(b-tp))/2-tp
    if style in (4,5):
        m=Image.new('L',(px,px),0); ImageDraw.Draw(m).text((x,y),t,font=f,fill=255)
        a=im.split()[3]; from PIL import ImageChops; a=ImageChops.subtract(a,m); im.putalpha(a)
    else: d.text((x,y),t,font=f,fill=(255,255,255,255))
    return im
styles=[1,0,2,3,4,5]; names=['Bold (default)','Black','Regular','Ring','Disc cut-out','Square cut-out']
sheet=Image.new('RGB',(31*(px+6)+10,len(styles)*3*(px+6)+10),(255,255,255)); bad=[]
for si,st in enumerate(styles):
    for day in range(1,32):
        ic=icon(day,st); a=ic.split()[3]; h=a.histogram(); clear=h[0]; ink=sum(h[200:])
        if clear < px*px*0.08 or ink < 20: bad.append((names[si],day,clear,ink))
        x=5+(day-1)*(px+6); y=5+si*3*(px+6)
        dark=Image.new('RGB',(px,px),(20,20,24)); dark.paste(ic,(0,0),ic); sheet.paste(dark,(x,y))
        light=Image.new('RGB',(px,px),(235,235,240)); light.paste(Image.new('RGB',(px,px),(30,30,30)),(0,0),ic); sheet.paste(light,(x,y+px+6))
        sheet.paste(a.convert('RGB'),(x,y+2*(px+6)))
sheet.save(f'{N}/v12shots/status_icons.png')
print('icons:',31*len(styles),'problems:',bad if bad else 'none (every icon has transparent background + opaque digit ink)')
