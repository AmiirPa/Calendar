import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '.'))
from PIL import Image, ImageDraw, ImageFilter
import math, random
SS=1728; R=NJ_ROOT + '/res'
def bg_img(day):
    im=Image.new('RGB',(SS,SS)); px=im.load()
    for y in range(0,SS,2):
        for x in range(0,SS,2):
            t=y/SS
            if day: c=(int(40+150*t**1.4),int(30+60*t**1.6),int(110-40*t))
            else: c=(int(8+14*t),int(10+18*t),int(40+50*t))
            dx=(x-SS*.28)/SS; dy=(y-SS*.3)/SS; n=max(0,1-math.hypot(dx,dy)*2.2)**2
            ex=(x-SS*.78)/SS; ey=(y-SS*.8)/SS; m=max(0,1-math.hypot(ex,ey)*2.4)**2
            if day: c=(c[0]+int(90*m),c[1]+int(50*m),c[2]+int(60*n))
            else: c=(c[0]+int(70*n),c[1]+int(20*n+60*m),c[2]+int(120*n+90*m))
            c=tuple(min(255,v) for v in c)
            for a in (0,1):
                for b in (0,1): px[min(SS-1,x+a),min(SS-1,y+b)]=c
    d=ImageDraw.Draw(im); random.seed(11)
    for i in range(260 if not day else 90):
        x=random.random()*SS; y=random.random()*SS*(1 if not day else .6); s=random.random()**3*7+1.2; a=int(130+random.random()*125)
        d.ellipse([x-s,y-s,x+s,y+s],fill=(a,a,min(255,a+25)))
    return im.filter(ImageFilter.GaussianBlur(1.2))
def fg_img(day):
    fg=Image.new('RGBA',(SS,SS),(0,0,0,0)); d=ImageDraw.Draw(fg); c=SS/2
    gold=(255,205,96,255); gold2=(205,150,60,255)
    # glow
    gl=Image.new('RGBA',(SS,SS),(0,0,0,0)); gd=ImageDraw.Draw(gl)
    gd.ellipse([c-430,c-430,c+430,c+430],fill=(255,190,90,90) if day else (150,180,255,80)); gl=gl.filter(ImageFilter.GaussianBlur(90)); fg.alpha_composite(gl)
    # astrolabe ring
    r1,r2=560,500
    d.ellipse([c-r1,c-r1,c+r1,c+r1],outline=gold,width=26); d.ellipse([c-r2,c-r2,c+r2,c+r2],outline=gold2,width=8)
    for i in range(72):
        a=math.radians(i*5); L=40 if i%6==0 else 20
        d.line([(c+(r1-14)*math.sin(a),c-(r1-14)*math.cos(a)),(c+(r1-14-L)*math.sin(a),c-(r1-14-L)*math.cos(a))],fill=gold,width=7 if i%6==0 else 4)
    # 8-point shamseh star at top of ring
    def star(x,y,R,r,n,fill):
        pts=[]
        for k in range(2*n):
            a=math.pi*k/n-math.pi/2; rr=R if k%2==0 else r; pts.append((x+rr*math.cos(a),y+rr*math.sin(a)))
        d.polygon(pts,fill=fill)
    star(c,c-r1,95,40,8,(255,232,160,255)); d.ellipse([c-22,c-r1-22,c+22,c-r1+22],fill=(255,255,240,255))
    # center body
    if day:
        sg=Image.new('RGBA',(SS,SS),(0,0,0,0)); sd=ImageDraw.Draw(sg)
        for k in range(16):
            a=math.radians(k*22.5); sd.polygon([(c+150*math.cos(a-0.12),c+150*math.sin(a-0.12)),(c+400*math.cos(a),c+400*math.sin(a)),(c+150*math.cos(a+0.12),c+150*math.sin(a+0.12))],fill=(255,190,70,230))
        fg.alpha_composite(sg)
        b=Image.new('RGBA',(SS,SS),(0,0,0,0)); bp=b.load()
        for y in range(int(c-300),int(c+300)):
            for x in range(int(c-300),int(c+300)):
                q=((x-c)**2+(y-c)**2)/300**2
                if q<=1:
                    t=math.sqrt(q); bp[x,y]=(255,int(240-90*t),int(150-120*t),255)
        fg.alpha_composite(b)
    else:
        tex=Image.open(NJ_ROOT + '/assets/tex/moon.jpg').convert('L'); tw,th=tex.size; tp=tex.load()
        m=Image.new('RGBA',(SS,SS),(0,0,0,0)); mp=m.load(); rad=330
        L=(-0.8,-0.4,0.45); ln=math.sqrt(sum(v*v for v in L)); L=tuple(v/ln for v in L)
        for y in range(int(c-rad),int(c+rad)):
            for x in range(int(c-rad),int(c+rad)):
                nx=(x-c)/rad; ny=(y-c)/rad; q=nx*nx+ny*ny
                if q>1: continue
                nz=math.sqrt(1-q); lam=math.atan2(nx,nz); phi=math.asin(-ny)
                u=int((lam/(2*math.pi)+.5)*tw)%tw; v=int((.5-phi/math.pi)*th)%th
                lum=max(0,nx*L[0]+ny*L[1]+nz*L[2]); lum=lum**0.8*1.15+0.04
                base=tp[u,v]/255*0.8+0.25; val=min(255,int(255*base*lum))
                mp[x,y]=(val,int(val*1.0),min(255,int(val*1.08)),255)
        fg.alpha_composite(m)
        d=ImageDraw.Draw(fg); star(c+250,c+330,60,22,4,(255,240,200,255))
    return fg
for day,pre in ((False,'ic_launcher'),(True,'ic_day')):
    bg=bg_img(day); fg=fg_img(day)
    for dn,s in (('mdpi',108),('hdpi',162),('xhdpi',216),('xxhdpi',324),('xxxhdpi',432)):
        bg.resize((s,s),Image.LANCZOS).save(f'{R}/mipmap-{dn}/{pre}_bg.png'); fg.resize((s,s),Image.LANCZOS).save(f'{R}/mipmap-{dn}/{pre}_fg.png')
        full=bg.convert('RGBA'); full.alpha_composite(fg); ls={'mdpi':48,'hdpi':72,'xhdpi':96,'xxhdpi':144,'xxxhdpi':192}[dn]
        crop=full.crop((int(SS*.09),int(SS*.09),int(SS*.91),int(SS*.91))).resize((ls,ls),Image.LANCZOS)
        mask=Image.new('L',(ls,ls),0); ImageDraw.Draw(mask).rounded_rectangle([0,0,ls-1,ls-1],radius=ls*.22,fill=255); crop.putalpha(mask); crop.save(f'{R}/mipmap-{dn}/{pre}.png')
        rm=Image.new('L',(ls,ls),0); ImageDraw.Draw(rm).ellipse([0,0,ls-1,ls-1],fill=255); c2=crop.copy(); c2.putalpha(rm); c2.save(f'{R}/mipmap-{dn}/{pre}_round.png')
    if day:
        for dn in ('mdpi','hdpi','xhdpi','xxhdpi','xxxhdpi'):
            import shutil; shutil.copy(f'{R}/mipmap-{dn}/ic_launcher_mono.png',f'{R}/mipmap-{dn}/ic_day_mono.png')
    full=bg.convert('RGBA'); full.alpha_composite(fg); full.resize((512,512),Image.LANCZOS).save(fNJ_ROOT + '/out/icon_{pre}.png')
print('ok')
