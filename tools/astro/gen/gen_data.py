import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../../..'))
import re, struct, json, os
A=NJ_ROOT + '/tools/astro/astronomia-master/data/'
OUT=NJ_ROOT + '/assets/astro/'
def jsobj(path):
    s=open(path).read()
    s=s[s.index('{'):s.rindex('}')+1]
    s=re.sub(r'^\s*//.*$','',s,flags=re.M)
    s=re.sub(r'([{,]\s*)([A-Za-z_][A-Za-z0-9_]*)\s*:',r'\1"\2":',s)
    s=re.sub(r',(\s*[}\]])',r'\1',s)
    return json.loads(s)
TH=float(os.environ.get('TH','1e-8'))
planets=['mercury','venus','earth','mars','jupiter','saturn','uranus','neptune']
b=bytearray(b'VSOP'); b+=struct.pack('>i',len(planets)); tot=0; kept=0
for p in planets:
    d=jsobj(A+'vsop87D%s.js'%p)
    for c in 'LBR':
        ser=d[c]; keys=sorted(ser.keys(),key=int)
        b+=struct.pack('>i',len(keys))
        for k in keys:
            rows=[r for r in ser[k] if len(r)>=3]
            tot+=len(rows)
            rows=[r for r in rows if abs(r[0])>=TH or (k=='0' and r[2]==0)]
            kept+=len(rows)
            b+=struct.pack('>i',len(rows))
            for r in rows: b+=struct.pack('>3d',*r[:3])
open(OUT+'vsop87d.bin','wb').write(b); print('vsop terms',tot,'kept',kept,len(b))
d=jsobj(A+'elpMppDe.js')
b=bytearray(b'ELPM'); b+=struct.pack('>5d',*d['W1']); n=0
for c in 'LBR':
    ser=d[c]; keys=sorted(ser.keys(),key=int)
    b+=struct.pack('>i',len(keys))
    for k in keys:
        rows=ser[k]; b+=struct.pack('>i',len(rows)); n+=len(rows)
        for r in rows:
            r=list(r)+[0.0]*(6-len(r)); b+=struct.pack('>6d',*r[:6])
open(OUT+'elpmpp02.bin','wb').write(b); print('elp rows',n,len(b))
