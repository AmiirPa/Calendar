import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '.'))
from PIL import Image, ImageDraw, ImageFilter, ImageChops
import math, random, os
S=432
R=NJ_ROOT + '/res'
# background: deep space gradient + nebula
bg=Image.new('RGB',(S,S),(0,0,0)); px=bg.load()
for y in range(S):
    for x in range(S):
        dx=(x-S*0.3)/S; dy=(y-S*0.25)/S; d1=math.sqrt(dx*dx+dy*dy)
        ex=(x-S*0.8)/S; ey=(y-S*0.85)/S; d2=math.sqrt(ex*ex+ey*ey)
        r=12+90*max(0,1-d1*1.9)**2+30*max(0,1-d2*2.2)**2
        g=8+30*max(0,1-d1*1.9)**2+70*max(0,1-d2*2.2)**2
        b=28+140*max(0,1-d1*1.9)**2+120*max(0,1-d2*2.2)**2
        px[x,y]=(int(min(255,r)),int(min(255,g)),int(min(255,b)))
d=ImageDraw.Draw(bg); random.seed(7)
for i in range(140):
    x=random.random()*S; y=random.random()*S; s=random.random()**3*2.2+0.4; a=int(120+random.random()*135)
    d.ellipse([x-s,y-s,x+s,y+s],fill=(a,a,min(255,a+20)))
# foreground: textured crescent moon + gold ring + star, centred inside 66/108 safe zone
fg=Image.new('RGBA',(S,S),(0,0,0,0))
tex=Image.open(NJ_ROOT + '/assets/tex/moon.jpg').convert('L')
cx=cy=S/2; rad=S*0.24
tw,th=tex.size
moon=Image.new('RGBA',(S,S),(0,0,0,0)); mp=moon.load(); tp=tex.load()
L=(-0.75,-0.35,0.56); ln=math.sqrt(sum(c*c for c in L)); L=tuple(c/ln for c in L)
for y in range(int(cy-rad)-1,int(cy+rad)+2):
    for x in range(int(cx-rad)-1,int(cx+rad)+2):
        nx=(x-cx)/rad; ny=(y-cy)/rad; q=nx*nx+ny*ny
        if q>1: continue
        nz=math.sqrt(1-q)
        lon=math.atan2(nx,nz); lat=math.asin(-ny)
        u=int((lon/(2*math.pi)+0.5)*tw)%tw; v=int((0.5-lat/math.pi)*th)%th
        t=tp[u,v]/255
        lam=max(0,nx*L[0]+ny*L[1]+nz*L[2])
        sh=max(0.0,min(1,(lam*1.4)))
        c=0.05+0.95*sh
        edge=max(0,min(1,(1-math.sqrt(q))*rad))
        col=(int(min(255,(80+175*t)*c+10)),int(min(255,(78+170*t)*c+12)),int(min(255,(90+160*t)*c+30)))
        mp[x,y]=col+(int(255*edge),)
glow=Image.new('RGBA',(S,S),(0,0,0,0)); gd=ImageDraw.Draw(glow)
gd.ellipse([cx-rad*1.25,cy-rad*1.25,cx+rad*1.25,cy+rad*1.25],fill=(160,150,255,90)); glow=glow.filter(ImageFilter.GaussianBlur(18))
fg=Image.alpha_composite(fg,glow); fg=Image.alpha_composite(fg,moon)
rd=ImageDraw.Draw(fg)
rr=rad*1.32
rd.arc([cx-rr,cy-rr,cx+rr,cy+rr],start=200,end=340,fill=(245,196,81,255),width=6)
rd.arc([cx-rr,cy-rr,cx+rr,cy+rr],start=20,end=160,fill=(245,196,81,130),width=3)
def star(x,y,r,col):
    pts=[]
    for i in range(8):
        a=math.pi/4*i-math.pi/2; rr2=r if i%2==0 else r*0.32
        pts.append((x+rr2*math.cos(a),y+rr2*math.sin(a)))
    rd.polygon(pts,fill=col)
star(cx+rr*math.cos(math.radians(340)),cy+rr*math.sin(math.radians(340)),18,(255,236,170,255))
star(cx-rad*0.95,cy+rad*1.05,9,(220,210,255,230))
os.makedirs(R+'/mipmap-anydpi-v26',exist_ok=True)
dens={'mdpi':1,'hdpi':1.5,'xhdpi':2,'xxhdpi':3,'xxxhdpi':4}
mono=Image.new('RGBA',(S,S),(0,0,0,0)); mono.putalpha(fg.split()[3])
mono=Image.merge('RGBA',(Image.new('L',(S,S),255),)*3+(fg.split()[3],))
for k,f in dens.items():
    os.makedirs(R+'/mipmap-'+k,exist_ok=True); n=int(108*f)
    bg.resize((n,n),Image.LANCZOS).save(R+f'/mipmap-{k}/ic_launcher_bg.png')
    fg.resize((n,n),Image.LANCZOS).save(R+f'/mipmap-{k}/ic_launcher_fg.png')
    mono.resize((n,n),Image.LANCZOS).save(R+f'/mipmap-{k}/ic_launcher_mono.png')
    # legacy square/round composite (48dp)
    m=int(48*f); comp=bg.convert('RGBA'); comp=Image.alpha_composite(comp,fg)
    crop=comp.crop((int(S*18/108),int(S*18/108),int(S*90/108),int(S*90/108))).resize((m,m),Image.LANCZOS)
    mask=Image.new('L',(m,m),0); ImageDraw.Draw(mask).rounded_rectangle([0,0,m-1,m-1],radius=int(m*0.22),fill=255)
    out=Image.new('RGBA',(m,m),(0,0,0,0)); out.paste(crop,(0,0),mask); out.save(R+f'/mipmap-{k}/ic_launcher.png')
    maskr=Image.new('L',(m,m),0); ImageDraw.Draw(maskr).ellipse([0,0,m-1,m-1],fill=255)
    out=Image.new('RGBA',(m,m),(0,0,0,0)); out.paste(crop,(0,0),maskr); out.save(R+f'/mipmap-{k}/ic_launcher_round.png')
# preview
prev=Image.alpha_composite(bg.convert('RGBA'),fg); m2=Image.new('L',(S,S),0); ImageDraw.Draw(m2).ellipse([0,0,S-1,S-1],fill=255)
o=Image.new('RGBA',(S,S),(255,255,255,255)); o.paste(prev,(0,0),m2); o.save(NJ_ROOT + '/test/app_icon_preview.png')
print('ok')
