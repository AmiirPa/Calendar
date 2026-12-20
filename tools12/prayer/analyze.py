import sys,math,collections
P=['fajr','sunrise','dhuhr','sunset','maghrib','midnight']
def hm(s):
    h,m=s.split(':'); return int(h)*60+int(m)
off={}
for l in open('official_ut_1404_1405.tsv'):
    if l.startswith('#'): continue
    p=l.rstrip('\n').split('\t'); off[tuple(p[:4])]=[hm(x) for x in p[6:12]]
eng=sys.argv[1] if len(sys.argv)>1 else 'engine_exact.tsv'
st={k:collections.Counter() for k in P}; res={k:[] for k in P}; percity=collections.defaultdict(lambda:collections.defaultdict(list))
for l in open(eng):
    p=l.rstrip('\n').split('\t'); k=tuple(p[:4]); x=[float(v) for v in p[4:10]]; o=off[k]
    for i,n in enumerate(P):
        xi=x[i]
        if n=='midnight' and o[i]<600: xi-=1440  # midnight after 24:00 printed as 0:xx
        r=xi-o[i]   # exact - official minute start
        res[n].append(r)
        for mode,f in (('nearest',round),('ceil',math.ceil),('floor',math.floor)):
            st[n][mode]+= (f(xi)==o[i])
        percity[k[0]][n].append(round(xi)-o[i])
N=len(res['fajr'])
print('rows',N)
for n in P:
    r=sorted(res[n]); 
    print(f"{n:9s} nearest {st[n]['nearest']/N*100:6.2f}%  ceil {st[n]['ceil']/N*100:6.2f}%  floor {st[n]['floor']/N*100:6.2f}%   (exact-official) min {r[0]:+.3f} p1 {r[N//100]:+.3f} med {r[N//2]:+.3f} p99 {r[-N//100]:+.3f} max {r[-1]:+.3f}")
if '-c' in sys.argv:
    for c,d in sorted(percity.items()):
        print(c,' '.join(f"{n}:{max(abs(v) for v in d[n])}/{sum(v!=0 for v in d[n])}" for n in P))
