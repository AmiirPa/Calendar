#!/usr/bin/env python3
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '..'))
"""v12.0.9 launcher icon (R0107/R0937): vector adaptive icon — astrolabe ring with 12 zodiac ticks, crescent and a 4-point star.
Writes res/drawable/ic_nj_{fg_night,fg_day,mono,bg_night,bg_day}.xml + previews v12shots/v1209/icon_*.png (cairosvg)."""
import math, cairosvg
N=NJ_ROOT
def crescent(cx,cy,R,ox,oy,r):
    # intersection of circle(cx,cy,R) and circle(ox,oy,r)
    dx,dy=ox-cx,oy-cy; d=math.hypot(dx,dy); a=(R*R-r*r+d*d)/(2*d); h=math.sqrt(R*R-a*a)
    px,py=cx+a*dx/d,cy+a*dy/d; p1=(px+h*dy/d,py-h*dx/d); p2=(px-h*dy/d,py+h*dx/d)
    f=lambda p:f'{p[0]:.3f},{p[1]:.3f}'
    return f'M{f(p1)} A{R},{R} 0 1,0 {f(p2)} A{r},{r} 0 1,1 {f(p1)} Z'
def ring(cx,cy,r,w):  # annulus as a single filled path (even-odd not needed: outer CW + inner CCW)
    o,i=r+w/2,r-w/2
    return (f'M{cx-o},{cy} A{o},{o} 0 1,1 {cx+o},{cy} A{o},{o} 0 1,1 {cx-o},{cy} Z '
            f'M{cx-i},{cy} A{i},{i} 0 1,0 {cx+i},{cy} A{i},{i} 0 1,0 {cx-i},{cy} Z')
def ticks(cx,cy,r1,r2,w):
    out=[]
    for k in range(12):
        a=math.radians(k*30); s,c=math.sin(a),math.cos(a); n=(c*w/2,-s*w/2)
        x1,y1=cx+r1*s,cy-r1*c; x2,y2=cx+r2*s,cy-r2*c
        out.append(f'M{x1+n[0]:.3f},{y1+n[1]:.3f} L{x2+n[0]:.3f},{y2+n[1]:.3f} L{x2-n[0]:.3f},{y2-n[1]:.3f} L{x1-n[0]:.3f},{y1-n[1]:.3f} Z')
    return ' '.join(out)
def star(cx,cy,R,r):
    pts=[]
    for k in range(8):
        a=math.radians(k*45); rr=R if k%2==0 else r; pts.append((cx+rr*math.sin(a),cy-rr*math.cos(a)))
    return 'M'+' L'.join(f'{x:.3f},{y:.3f}' for x,y in pts)+' Z'
C=54
P={'ring':ring(C,C,27,2.4),'inner':ring(C,C,21.5,0.9),'ticks':ticks(C,C,23.2,25.6,1.3),'moon':crescent(C-2,C+1.5,14,C+4.5,C-3.5,12),'star':star(C+12.5,C-12.5,5.2,1.5),'star2':star(C-14,C-13,2.4,0.7)}
def vec(fill, parts):
    paths='\n'.join(f'    <path android:fillColor="{fill[k] if isinstance(fill,dict) else fill}" android:pathData="{P[k]}"/>' for k in parts)
    return f'<?xml version="1.0" encoding="utf-8"?>\n<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n{paths}\n</vector>\n'
def bg(c1,c2):
    return ('<?xml version="1.0" encoding="utf-8"?>\n<vector xmlns:android="http://schemas.android.com/apk/res/android" xmlns:aapt="http://schemas.android.com/aapt" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n'
            f'    <path android:pathData="M0,0 L108,0 L108,108 L0,108 Z">\n        <aapt:attr name="android:fillColor">\n            <gradient android:type="linear" android:startX="0" android:startY="0" android:endX="108" android:endY="108" android:startColor="{c1}" android:endColor="{c2}"/>\n        </aapt:attr>\n    </path>\n</vector>\n')
ALL=['ring','inner','ticks','moon','star','star2']
NIGHT={'ring':'#FFE8C46A','inner':'#80E8C46A','ticks':'#FFE8C46A','moon':'#FFF6EBD3','star':'#FFFFE6A8','star2':'#CCFFFFFF'}
DAY={'ring':'#FF9A6A1E','inner':'#809A6A1E','ticks':'#FF9A6A1E','moon':'#FF1E2A6B','star':'#FFC9831A','star2':'#CC1E2A6B'}
open(f'{N}/res/drawable/ic_nj_fg_night.xml','w').write(vec(NIGHT,ALL))
open(f'{N}/res/drawable/ic_nj_fg_day.xml','w').write(vec(DAY,ALL))
open(f'{N}/res/drawable/ic_nj_mono.xml','w').write(vec('#FF000000',ALL))
open(f'{N}/res/drawable/ic_nj_bg_night.xml','w').write(bg('#FF141A4A','#FF34217A'))
open(f'{N}/res/drawable/ic_nj_bg_day.xml','w').write(bg('#FFFFF6E0','#FFF0D28E'))
def svg(fill,c1,c2,mono=False):
    g=f'<defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="{c1}"/><stop offset="1" stop-color="{c2}"/></linearGradient><clipPath id="c"><circle cx="54" cy="54" r="54"/></clipPath></defs>'
    body=''.join(f'<path fill="{("#"+fill[k][3:]) if isinstance(fill,dict) else fill}" fill-opacity="{(int(fill[k][1:3],16)/255) if isinstance(fill,dict) else 1}" d="{P[k]}"/>' for k in ALL)
    return f'<svg xmlns="http://www.w3.org/2000/svg" width="432" height="432" viewBox="0 0 108 108">{g}<g clip-path="url(#c)"><rect width="108" height="108" fill="url(#g)"/>{body}</g></svg>'
import os; os.makedirs(f'{N}/v12shots/v1209',exist_ok=True)
cairosvg.svg2png(bytestring=svg(NIGHT,'#141A4A','#34217A').encode(),write_to=f'{N}/v12shots/v1209/icon_night.png')
cairosvg.svg2png(bytestring=svg(DAY,'#FFF6E0','#F0D28E').encode(),write_to=f'{N}/v12shots/v1209/icon_day.png')
cairosvg.svg2png(bytestring=svg('#FFFFFF','#5A5F7A','#5A5F7A').encode(),write_to=f'{N}/v12shots/v1209/icon_mono.png')
print('ok')
