import struct,zlib,sys
src,dst=sys.argv[1],sys.argv[2]
b=open(src,'rb').read()
assert b[:4]==b'NJGE'; ver,nl=struct.unpack_from('<HH',b,4); assert ver==1,ver
p=8; layers=[]
for i in range(nl):
    n=b[p]; name=b[p+1:p+1+n]; p+=1+n
    off,ln,cnt=struct.unpack_from('<iii',b,p); p+=12; layers.append((name,off,ln,cnt))
def zz(v): return (v<<1)^(v>>31)
def varint(u,out):
    while u>=0x80: out.append((u&0x7f)|0x80); u>>=7
    out.append(u)
bodies=[]
for name,off,ln,cnt in layers:
    q=off; out=bytearray()
    for _ in range(cnt):
        out+=b[q:q+16]; q+=16
        for _k in range(3):
            l=struct.unpack_from('<H',b,q)[0]; out+=b[q:q+2+l]; q+=2+l
        np_=struct.unpack_from('<i',b,q)[0]; out+=b[q:q+4]; q+=4
        for _p in range(np_):
            role=b[q]; m=struct.unpack_from('<i',b,q+1)[0]; out+=b[q:q+5]; q+=5
            a=struct.unpack_from(f'<{2*m}i',b,q); q+=8*m
            px=py=0
            for j in range(m):
                x,y=a[2*j],a[2*j+1]; varint(zz(x-px)&0xffffffff,out); varint(zz(y-py)&0xffffffff,out); px,py=x,y
    assert q==off+ln,(name,q,off+ln)
    bodies.append((name,cnt,bytes(out)))
hdr=bytearray(b'NJGE'+struct.pack('<HH',2,nl))
hl=len(hdr)+sum(1+len(n)+12 for n,_,_ in bodies)
off=hl; ents=bytearray()
for name,cnt,body in bodies:
    ents+=bytes([len(name)])+name+struct.pack('<iii',off,len(body),cnt); off+=len(body)
data=bytes(hdr+ents)+b''.join(x[2] for x in bodies)
open(dst,'wb').write(data)
print(len(b),len(zlib.compress(b,9)),'->',len(data),len(zlib.compress(data,9)))
