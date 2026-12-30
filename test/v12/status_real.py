#!/usr/bin/env python3
import os as _os
NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
"""v12.0.3 REAL status-bar icons: same algorithm as app/StatusBmp.kt bitmap()/textBitmap() (12.0.3 source):
white on transparent, Vazirmatn Black (style 0/1, default) or Bold (style 2), ink box fitted to <= 98% width x 94% height of a
24 dp square, centred on the ink box. Density 2.8125 (test phone, 450 dpi) -> 67 px. Weekday = one letter ش ی د س چ پ ج.
The system tints only the alpha channel; here: white on a dark bar, near-black on a light bar.
Output: v12shots/v1204/status_real_<w>.png (360/412 dp bars) + status_real_alpha.png (raw alpha sheet) + check text."""
from PIL import Image, ImageDraw, ImageFont
N=NJ_ROOT + ''; D=2.8125; px=int(24*D)
def fa(n): return ''.join(chr(0x6F0+int(c)) for c in str(n))
FONT={0:'Vazirmatn-Black.ttf',1:'Vazirmatn-Black.ttf',2:'Vazirmatn-Bold.ttf'}
def glyph(t, style=1):
    im=Image.new('L',(px,px),0); d=ImageDraw.Draw(im)
    f=ImageFont.truetype(f'{N}/assets/fonts/{FONT[style]}',100); l,tp,r,b=f.getbbox(t)
    k=min(px*.98/max(1,r-l),px*.94/max(1,b-tp)); f=ImageFont.truetype(f'{N}/assets/fonts/{FONT[style]}',max(4,int(100*k))); l,tp,r,b=f.getbbox(t)
    d.text(((px-(r-l))/2-l,(px-(b-tp))/2-tp),t,font=f,fill=255); return im
WEEK=['ش','ی','د','س','چ','پ','ج']
log=[]
def ink(a):
    bb=a.getbbox(); return (bb[2]-bb[0])/px, (bb[3]-bb[1])/px
# sample day: jalali 30, hijri 10, gregorian 21, weekday شنبه (2026-11-21 = 30 Aban 1405 / Sat)
items=[('j',fa(30)),('h',fa(10)),('g',fa(21)),('w','ش')]
for W in (360,412):
    w=int(W*D); h=int(2*42*D)+int(10*D)
    img=Image.new('RGB',(w,h),(255,255,255)); dr=ImageDraw.Draw(img)
    tf=ImageFont.truetype(f'{N}/assets/fonts/Vazirmatn-Bold.ttf',int(13*D))
    for row,(bg,fg) in enumerate([((16,16,20),(255,255,255)),((242,242,245),(26,26,26))]):
        y0=int(row*(42*D+10*D)); dr.rectangle([0,y0,w,y0+int(42*D)],fill=bg)
        # clock on the left (One UI LTR status bar), then our icons in post order, then system icons on the right
        dr.text((int(14*D),y0+int(21*D)),'23:20',font=tf,fill=fg,anchor='lm')
        x=int(70*D)
        for k,t in items:
            a=glyph(t); col=Image.new('RGB',(px,px),fg); img.paste(col,(x,y0+int((42*D-px)/2)),a); x+=px+int(4*D)
        dr.text((w-int(14*D),y0+int(21*D)),'VPN  5G  69%',font=tf,fill=fg,anchor='rm')
    img.save(f'{N}/v12shots/v1204/status_real_{W}.png')
# alpha sheet: days 1..31 Persian + Latin, weekday letters; check ink coverage
sheet=Image.new('L',(32*(px+4),4*(px+4)),40)
for i in range(1,32):
    for r,t in enumerate([fa(i),str(i)]):
        a=glyph(t); sheet.paste(a,((i-1)*(px+4),r*(px+4))); iw,ih=ink(a)
        if iw<.5 and ih<.6: log.append(f'SMALL {t} ink {iw:.2f}x{ih:.2f}')
for i,t in enumerate(WEEK):
    a=glyph(t); sheet.paste(a,(i*(px+4),2*(px+4))); iw,ih=ink(a); log.append(f'week {t}: ink {iw:.2f}w x {ih:.2f}h of the 24dp box')
for i,t in enumerate([fa(30),fa(10),fa(21),fa(8),fa(1)]):
    a=glyph(t); iw,ih=ink(a); log.append(f'day {t}: ink {iw:.2f}w x {ih:.2f}h')
sheet.save(f'{N}/v12shots/v1204/status_real_alpha.png')
open(f'{N}/v12shots/v1204/status_real.txt','w').write('\n'.join(log)+'\n'); print('\n'.join(log))
