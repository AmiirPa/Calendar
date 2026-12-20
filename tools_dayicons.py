# v6: 31 launcher icons with today's day number (activity-alias per day). Adaptive (bg + fg + mono) + legacy PNG.
from PIL import Image, ImageDraw, ImageFont
import os
FA='۰۱۲۳۴۵۶۷۸۹'
def fa(n): return ''.join(FA[int(c)] for c in str(n))
D={'mdpi':1,'hdpi':1.5,'xhdpi':2,'xxhdpi':3,'xxxhdpi':4}
font='assets/fonts/Vazirmatn-FD-Black.ttf' if os.path.exists('assets/fonts/Vazirmatn-FD-Black.ttf') else 'assets/fonts/Vazirmatn-Black.ttf'
def fg(n,size,col,glow=True):
    im=Image.new('RGBA',(size,size),(0,0,0,0)); d=ImageDraw.Draw(im)
    t=fa(n); fs=int(size*(0.34 if n>9 else 0.40))
    f=ImageFont.truetype(font,fs)
    bb=d.textbbox((0,0),t,font=f); w=bb[2]-bb[0]; h=bb[3]-bb[1]
    x=(size-w)/2-bb[0]; y=(size-h)/2-bb[1]+size*0.02
    # small crescent above
    r=size*0.06; cx=size/2; cy=size*0.27
    d.ellipse([cx-r,cy-r,cx+r,cy+r],fill=col)
    d.ellipse([cx-r+r*0.55,cy-r-r*0.15,cx+r+r*0.55,cy+r-r*0.15],fill=(0,0,0,0))
    d.text((x,y),t,font=f,fill=col)
    return im
for dn,k in D.items():
    os.makedirs(f'res/mipmap-{dn}',exist_ok=True)
    bg=Image.open(f'res/mipmap-{dn}/ic_launcher_bg.png').convert('RGBA')
    S=bg.size[0]; L=int(48*k)
    for n in range(1,32):
        fg(n,S,(255,214,110,255)).save(f'res/mipmap-{dn}/ic_dfg_{n}.png')
        fg(n,S,(255,255,255,255)).save(f'res/mipmap-{dn}/ic_dmono_{n}.png')
        comp=Image.alpha_composite(bg,fg(n,S,(255,214,110,255))).resize((L,L),Image.LANCZOS)
        m=Image.new('L',(L,L),0); ImageDraw.Draw(m).ellipse([0,0,L-1,L-1],fill=255)
        out=Image.new('RGBA',(L,L),(0,0,0,0)); out.paste(comp,(0,0),m); out.save(f'res/mipmap-{dn}/ic_d_{n}.png')
for n in range(1,32):
    open(f'res/mipmap-anydpi-v26/ic_d_{n}.xml','w').write(f'''<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@mipmap/ic_launcher_bg"/>
    <foreground android:drawable="@mipmap/ic_dfg_{n}"/>
    <monochrome android:drawable="@mipmap/ic_dmono_{n}"/>
</adaptive-icon>
''')
Image.alpha_composite(Image.open('res/mipmap-xxxhdpi/ic_launcher_bg.png').convert('RGBA'),fg(25,Image.open('res/mipmap-xxxhdpi/ic_launcher_bg.png').size[0],(255,214,110,255))).save('/tmp/icon25.png')
