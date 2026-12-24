#!/usr/bin/env python3
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '..'))
"""Audit assets/places/ir.bin (NJPL v1): records whose Persian name is missing/Latin, and look up given names."""
import struct, sys, re
P=NJ_ROOT + '/assets/places/ir.bin'
d=open(P,'rb').read()
assert d[:4]==b'NJPL'
cnt=struct.unpack_from('<i',d,8)[0]; ns=struct.unpack_from('<i',d,12)[0]
so=[];sl=[]
for i in range(ns): o,l=struct.unpack_from('<ii',d,16+8*i); so.append(o); sl.append(l)
def s(off):
    if off==0: return ''
    p=so[0]+off; n=struct.unpack_from('<H',d,p)[0]; return d[p+2:p+2+n].decode('utf-8','replace')
recs=[]
for i in range(cnt):
    o=so[1]+40*i
    rid,lat,lon,nf,ne,pop,ele,adm,kind,flags=struct.unpack_from('<qiiiiihHBB',d,o)
    recs.append((i,rid,lat/1e6,lon/1e6,s(nf),s(ne),pop,adm,kind,nf,ne))
def adm(a):
    if a==0xFFFF: return ''
    o=so[2]+16*a; nf,ne,par,lev=struct.unpack_from('<iiHB',d,o); return s(nf)
if __name__=='__main__':
    q=sys.argv[1:] 
    for r in recs:
        if any(x in (r[4],r[5]) for x in q): print(r[:9], adm(r[7]))
    fa=re.compile('[\u0600-\u06FF]')
    nofa=[r for r in recs if not fa.search(r[4] or '')]
    print('records',cnt,'without Persian name',len(nofa))
