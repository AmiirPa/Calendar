import sys,collections
P=['fajr','sunrise','dhuhr','sunset','maghrib','midnight']
def hm(s): h,m=s.split(':'); return int(h)*60+int(m)
off={}
for l in open('official_ut_1404_1405.tsv'):
    if l.startswith('#'): continue
    p=l.rstrip('\n').split('\t'); off[tuple(p[:4])]=[hm(x) for x in p[6:12]]
pi=P.index(sys.argv[2]); eng=sys.argv[1]
iv=collections.defaultdict(lambda:[-9,9])
for l in open(eng):
    p=l.rstrip('\n').split('\t'); k=tuple(p[:4]); x=float(p[4+pi]); o=off[k][pi]
    if pi==5 and o<600: x-=1440
    d=(k[1],int(k[2]),int(k[3]))
    a=x-o-0.5; b=x-o+0.5   # delta = engine - official_exact  in [a,b]
    I=iv[d]; I[0]=max(I[0],a); I[1]=min(I[1],b)
bad=0
for d in sorted(iv):
    lo,hi=iv[d]
    if lo>hi: bad+=1
    if len(sys.argv)>3 or lo>hi: print(d, f"{lo*60:+.1f}s .. {hi*60:+.1f}s", 'INFEASIBLE' if lo>hi else '')
print('dates',len(iv),'infeasible',bad)
