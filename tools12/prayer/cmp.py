import sys,math,collections
P=['fajr','sunrise','dhuhr','sunset','maghrib','midnight']
def hm(s): h,m=s.split(':'); return int(h)*60+int(m)
off={}
for l in open('official_ut_1404_1405.tsv'):
    if l.startswith('#'): continue
    p=l.rstrip('\n').split('\t'); off[tuple(p[:4])]=[hm(x) for x in p[6:12]]
f=sys.argv[1]; n=0;cells=0;mism=[];per=collections.Counter(); bins=collections.defaultdict(lambda:[0,0])
for l in open(f):
    p=l.rstrip('\n').split('\t'); k=tuple(p[:4]); o=off[k]
    for i,x in enumerate(map(float,p[4:10])):
        if i==5 and o[i]<600: x-=1440
        d=math.floor(x+0.5)-o[i]; cells+=1
        if d: n+=1; per[P[i]]+=1; mism.append((k,P[i],round((x-math.floor(x))*60,3)))
        s=(x-math.floor(x))*60
        if 29.9<=s<30.1: bins[int((s-29.9)//0.02)][0 if o[i]==math.floor(x) else 1]+=1
print(f,'cells',cells,'mismatch',n,'(%.4f%%)'%(100*n/cells),dict(per))
print(' '.join('%.2f:%d/%d'%(29.9+b*0.02,*bins[b]) for b in sorted(bins)))
if '-v' in sys.argv: print(mism)
