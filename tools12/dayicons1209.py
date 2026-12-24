#!/usr/bin/env python3
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '..'))
"""v12.0.9 R0868/R1398: date launcher icons in 3 new styles (astrolabe ring + day number from Vazirmatn Bold glyph outlines, fontTools):
 S1 night/Persian digits, S2 day/Persian digits, S3 night/Latin digits. Monochrome layer for Android 13+ themed (wallpaper-colour) icons.
 Writes res/drawable/ic_ds{1,2,3}_{n}.xml, ic_dsm{p,l}_{n}.xml, res/mipmap-anydpi-v26/ic_ds{s}_{n}.xml, manifest alias block (stdout file), previews."""
import math, sys
sys.path.insert(0,NJ_ROOT + '/tools12')
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
import importlib.util
spec=importlib.util.spec_from_file_location('ic',NJ_ROOT + '/tools12/icon1209.py')
N=NJ_ROOT
f=TTFont(f'{N}/assets/fonts/Vazirmatn-Bold.ttf'); gs=f.getGlyphSet(); cmap=f.getBestCmap()
def ring(cx,cy,r,w):
    o,i=r+w/2,r-w/2
    return (f'M{cx-o},{cy} A{o},{o} 0 1,1 {cx+o},{cy} A{o},{o} 0 1,1 {cx-o},{cy} Z M{cx-i},{cy} A{i},{i} 0 1,0 {cx+i},{cy} A{i},{i} 0 1,0 {cx-i},{cy} Z')
def ticks(cx,cy,r1,r2,w):
    out=[]
    for k in range(12):
        a=math.radians(k*30); s,c=math.sin(a),math.cos(a); n=(c*w/2,-s*w/2); x1,y1=cx+r1*s,cy-r1*c; x2,y2=cx+r2*s,cy-r2*c
        out.append(f'M{x1+n[0]:.3f},{y1+n[1]:.3f} L{x2+n[0]:.3f},{y2+n[1]:.3f} L{x2-n[0]:.3f},{y2-n[1]:.3f} L{x1-n[0]:.3f},{y1-n[1]:.3f} Z')
    return ' '.join(out)
def number(n, persian, H=21.0, cx=54, cy=54):
    s=str(n); chars=[chr(0x06F0+int(d)) if persian else d for d in s]
    names=[cmap[ord(ch)] for ch in chars]
    # bounds via a recording of all glyphs
    from fontTools.pens.boundsPen import BoundsPen
    x=0; parts=[]; xmin=ymin=1e9; xmax=ymax=-1e9
    for nm in names:
        bp=BoundsPen(gs); gs[nm].draw(bp)
        if bp.bounds: b=bp.bounds; xmin=min(xmin,x+b[0]); xmax=max(xmax,x+b[2]); ymin=min(ymin,b[1]); ymax=max(ymax,b[3])
        parts.append((nm,x)); x+=gs[nm].width*0.92
    sc=H/(ymax-ymin); w=(xmax-xmin)*sc
    if w>30: sc*=30/w; w=30
    ox=cx-w/2-xmin*sc; oy=cy+((ymax-ymin)*sc)/2+ymin*sc
    sp=SVGPathPen(gs)
    for nm,x0 in parts:
        tp=TransformPen(sp,(sc,0,0,-sc,ox+x0*sc,oy)); gs[nm].draw(tp)
    return sp.getCommands()
STY={1:(True,'#FFE8C46A','#80E8C46A','#FFF6EBD3','ic_nj_bg_night'),2:(True,'#FF9A6A1E','#809A6A1E','#FF1E2A6B','ic_nj_bg_day'),3:(False,'#FFE8C46A','#80E8C46A','#FFF6EBD3','ic_nj_bg_night')}
def vec(paths):
    body='\n'.join(f'    <path android:fillColor="{c}" android:pathData="{d}"/>' for c,d in paths)
    return f'<?xml version="1.0" encoding="utf-8"?>\n<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n{body}\n</vector>\n'
R=ring(54,54,27,2.4); I=ring(54,54,21.5,0.9); T=ticks(54,54,23.2,25.6,1.3)
alias=[]; svgs={}
for n in range(1,32):
    for k,(pers,c1,c2,cn,bg) in STY.items():
        num=number(n,pers); open(f'{N}/res/drawable/ic_ds{k}_{n}.xml','w').write(vec([(c1,R),(c2,I),(c1,T),(cn,num)]))
        m='p' if pers else 'l'
        open(f'{N}/res/mipmap-anydpi-v26/ic_ds{k}_{n}.xml','w').write(f'<?xml version="1.0" encoding="utf-8"?>\n<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n    <background android:drawable="@drawable/{bg}"/>\n    <foreground android:drawable="@drawable/ic_ds{k}_{n}"/>\n    <monochrome android:drawable="@drawable/ic_dsm{m}_{n}"/>\n</adaptive-icon>\n')
        alias.append(f'        <activity-alias android:name=".LauncherS{k}D{n}" android:targetActivity=".app.MainActivity" android:exported="true" android:enabled="false"\n            android:icon="@mipmap/ic_ds{k}_{n}" android:roundIcon="@mipmap/ic_ds{k}_{n}" android:label="@string/app_name">\n            <intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter>\n        </activity-alias>')
        if n in (7,28): svgs[(k,n)]=(c1,c2,cn,num,bg)
    for pers in (True,False):
        open(f'{N}/res/drawable/ic_dsm{"p" if pers else "l"}_{n}.xml','w').write(vec([('#FF000000',R),('#FF000000',I),('#FF000000',T),('#FF000000',number(n,pers))]))
open('/tmp/alias1209.xml','w').write('\n'.join(alias)+'\n')
import cairosvg
from PIL import Image
ims=[]
for (k,n),(c1,c2,cn,num,bg) in sorted(svgs.items()):
    g1,g2=(('#141A4A','#34217A') if 'night' in bg else ('#FFF6E0','#F0D28E'))
    hx=lambda c:'#'+c[3:]; op=lambda c:int(c[1:3],16)/255
    sv=f'<svg xmlns="http://www.w3.org/2000/svg" width="216" height="216" viewBox="0 0 108 108"><defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="{g1}"/><stop offset="1" stop-color="{g2}"/></linearGradient><clipPath id="c"><circle cx="54" cy="54" r="54"/></clipPath></defs><g clip-path="url(#c)"><rect width="108" height="108" fill="url(#g)"/>'+''.join(f'<path fill="{hx(c)}" fill-opacity="{op(c)}" d="{d}"/>' for c,d in ((c1,R),(c2,I),(c1,T),(cn,num)))+'</g></svg>'
    p=f'/tmp/di_{k}_{n}.png'; cairosvg.svg2png(bytestring=sv.encode(),write_to=p); ims.append(Image.open(p))
o=Image.new('RGBA',(226*len(ims),216),(255,255,255,255))
for i,im in enumerate(ims): o.paste(im,(i*226,0),im)
o.save(f'{N}/v12shots/v1209/dayicons.png'); print(len(alias),'aliases')
