import re,sys,math,os,glob
def toks(d):
    for m in re.finditer(r'[A-Za-z]|-?(?:\d+\.?\d*|\.\d+)(?:e-?\d+)?',d): yield m.group()
def parse(d):
    t=list(toks(d)); i=0; out=[]; cx=cy=sx=sy=0; cmd=None; lc=None; lq=None
    def num():
        nonlocal i; v=float(t[i]); i+=1; return v
    while i<len(t):
        if t[i].isalpha(): cmd=t[i]; i+=1
        rel=cmd.islower(); C=cmd.upper()
        if C=='Z': out.append(('Z',)); cx,cy=sx,sy; lc=lq=None; continue
        ox,oy=(cx,cy) if rel else (0,0)
        if C=='M':
            x,y=num()+ox,num()+oy; out.append(('M',x,y)); cx,cy=sx,sy=x,y; cmd='l' if rel else 'L'; lc=lq=None
        elif C=='L': x,y=num()+ox,num()+oy; out.append(('L',x,y)); cx,cy=x,y; lc=lq=None
        elif C=='H': x=num()+(cx if rel else 0); out.append(('L',x,cy)); cx=x; lc=lq=None
        elif C=='V': y=num()+(cy if rel else 0); out.append(('L',cx,y)); cy=y; lc=lq=None
        elif C=='Q': x1,y1,x,y=num()+ox,num()+oy,num()+ox,num()+oy; out.append(('Q',x1,y1,x,y)); lq=(x1,y1); cx,cy=x,y; lc=None
        elif C=='T':
            x1,y1=(2*cx-lq[0],2*cy-lq[1]) if lq else (cx,cy); x,y=num()+ox,num()+oy; out.append(('Q',x1,y1,x,y)); lq=(x1,y1); cx,cy=x,y; lc=None
        elif C=='C': a=[num()+(ox if k%2==0 else oy) for k in range(6)]; out.append(('C',*a)); lc=(a[2],a[3]); cx,cy=a[4],a[5]; lq=None
        elif C=='S':
            x1,y1=(2*cx-lc[0],2*cy-lc[1]) if lc else (cx,cy); a=[num()+(ox if k%2==0 else oy) for k in range(4)]
            out.append(('C',x1,y1,*a)); lc=(a[0],a[1]); cx,cy=a[2],a[3]; lq=None
        elif C=='A':
            rx,ry,phi,fa,fs=num(),num(),num(),num(),num(); x,y=num()+ox,num()+oy
            for seg in arc(cx,cy,rx,ry,phi,int(fa),int(fs),x,y): out.append(('C',*seg))
            cx,cy=x,y; lc=lq=None
        else: raise Exception(cmd)
    return out
def arc(x1,y1,rx,ry,phi,fa,fs,x2,y2):
    if rx==0 or ry==0: return [(x1,y1,x2,y2,x2,y2)]
    p=math.radians(phi); c,s=math.cos(p),math.sin(p)
    dx,dy=(x1-x2)/2,(y1-y2)/2; x1p=c*dx+s*dy; y1p=-s*dx+c*dy
    rx,ry=abs(rx),abs(ry); l=x1p**2/rx**2+y1p**2/ry**2
    if l>1: rx*=math.sqrt(l); ry*=math.sqrt(l)
    num_=rx*rx*ry*ry-rx*rx*y1p*y1p-ry*ry*x1p*x1p; den=rx*rx*y1p*y1p+ry*ry*x1p*x1p
    co=math.sqrt(max(0,num_/den))*(-1 if fa==fs else 1)
    cxp=co*rx*y1p/ry; cyp=-co*ry*x1p/rx
    cx=c*cxp-s*cyp+(x1+x2)/2; cy=s*cxp+c*cyp+(y1+y2)/2
    def ang(ux,uy,vx,vy):
        a=math.atan2(ux*vy-uy*vx,ux*vx+uy*vy); return a
    t1=ang(1,0,(x1p-cxp)/rx,(y1p-cyp)/ry); dt=ang((x1p-cxp)/rx,(y1p-cyp)/ry,(-x1p-cxp)/rx,(-y1p-cyp)/ry)
    if not fs and dt>0: dt-=2*math.pi
    if fs and dt<0: dt+=2*math.pi
    n=max(1,int(math.ceil(abs(dt)/(math.pi/2)))); d=dt/n; segs=[]
    k=4/3*math.tan(d/4)
    for i in range(n):
        a1=t1+i*d; a2=a1+d
        def pt(a): return (cx+rx*math.cos(a)*c-ry*math.sin(a)*s, cy+rx*math.cos(a)*s+ry*math.sin(a)*c)
        def dv(a): return (-rx*math.sin(a)*c-ry*math.cos(a)*s, -rx*math.sin(a)*s+ry*math.cos(a)*c)
        p1=pt(a1);p2=pt(a2);d1=dv(a1);d2=dv(a2)
        segs.append((p1[0]+k*d1[0],p1[1]+k*d1[1],p2[0]-k*d2[0],p2[1]-k*d2[1],p2[0],p2[1]))
    return segs
def enc(ops):
    s=[]
    for o in ops:
        if o[0]=='Z': s.append('Z'); continue
        vals=list(o[1:]); 
        # viewBox 0 -960 960 960 -> 24 units
        vv=[]
        for k,v in enumerate(vals): vv.append(v/40.0 if k%2==0 else (v+960)/40.0)
        s.append(o[0]+','.join(('%.2f'%v).rstrip('0').rstrip('.') for v in vv))
    return ''.join(s)
res={}
for f in sorted(glob.glob('*.svg')):
    d=' '.join(re.findall(r' d="([^"]+)"',open(f).read()))
    res[f[:-4]]=enc(parse(d))
names=sorted(set(k.replace('_fill1','') for k in res))
o=['package ir.nojum.calendar.gfx.ui','','/** Material Symbols Rounded (weight 400, opsz 24; outlined + FILL 1), Apache License 2.0 — Google. Path data in a 24×24 box,',' *  absolute M/L/Q/C/Z commands (converted from the official SVGs by tools/sym/conv.py). */','object SymData {','    @JvmField val D: Map<String, Array<String>> = hashMapOf(']
for n in names:
    o.append('        "%s" to arrayOf("%s", "%s"),'%(n,res[n],res.get(n+'_fill1',res[n])))
o.append('    )'); o.append('}')
open(sys.argv[1],'w').write('\n'.join(o)+'\n')
