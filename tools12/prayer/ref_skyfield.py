"""Reference prayer times from JPL DE421 (Skyfield) for every golden row, refining the engine's own times by Newton iteration.
Output same format as engine_exact.tsv. Variant via argv: sd=fixed|var  (sunrise/set altitude -0.8333 fixed, or -(34'+SD(t)))."""
import sys,numpy as np, datetime as dt
from skyfield.api import load, wgs84
from zoneinfo import ZoneInfo
ts=load.timescale(); eph=load('de421.bsp'); sun=eph['sun']; earth=eph['earth']
mode=sys.argv[1] if len(sys.argv)>1 else 'fixed'
GEOMODE=mode.startswith('geo'); mode=mode.replace('geo','') or 'fixed'
out=sys.argv[2] if len(sys.argv)>2 else 'ref_exact.tsv'
ZONE={'Najaf':'Asia/Baghdad','Karbala':'Asia/Baghdad','Kadhimain':'Asia/Baghdad','Samarra':'Asia/Baghdad','Makkah':'Asia/Riyadh','Madinah':'Asia/Riyadh','Damascus':'Asia/Damascus'}
coords={}
for l in open('official_ut_1404_1405.tsv'):
    if l.startswith('#'): continue
    p=l.split('\t'); coords[p[0]]=(float(p[4]),float(p[5]))
eng=[l.rstrip('\n').split('\t') for l in open('engine_exact.tsv')]
import jdatetime
bycity={}
for p in eng: bycity.setdefault(p[0],[]).append(p)
res=[]
only=sys.argv[3].split(',') if len(sys.argv)>3 else None
for city,rows in bycity.items():
    if only and city not in only: continue
    lat,lon=coords[city]; tz=ZoneInfo(ZONE.get(city,'Asia/Tehran'))
    obs=earth+wgs84.latlon(lat,lon,0)
    mid0=[]
    for p in rows:
        g=jdatetime.date(int(p[1]),int(p[2]),int(p[3])).togregorian()
        mid0.append(dt.datetime(g.year,g.month,g.day,tzinfo=tz).timestamp())
    mid0=np.array(mid0)
    X=np.array([[float(v) for v in p[4:10]] for p in rows])  # minutes after local midnight
    def T(sec):
        sec=np.asarray(sec,dtype=float); d=np.floor(sec/86400); return ts.utc(1970,1,1+d,0,0,sec-d*86400)
    GEO=('geo' in sys.argv[0:2]) or GEOMODE
    def alt(sec):
        t=T(sec)
        if GEO:
            a=earth.at(t).observe(sun).apparent(); ra,dec,d=a.radec(epoch='date')
            H=np.radians((t.gast-ra.hours)*15+lon); f=np.radians(lat); de=dec.radians
            return np.degrees(np.arcsin(np.sin(f)*np.sin(de)+np.cos(f)*np.cos(de)*np.cos(H))), d.au
        a=obs.at(t).observe(sun).apparent()
        al,az,d=a.altaz(); return al.degrees, d.au
    def ha(sec):
        a=obs.at(T(sec)).observe(sun).apparent(); h,dec,d=a.hadec(); return (h.hours+12)%24-12
    outm=np.zeros_like(X)
    for j,(kind,target) in enumerate([('alt',-17.7),('alt','rs'),('ha',0),('alt','rs'),('alt',-4.5)]):
        s=mid0+X[:,j]*60
        for it in range(4):
            if kind=='ha':
                f=ha(s)*3600.0; f2=ha(s+10)*3600.0; s=s-f*10/(f2-f)
            else:
                a,d=alt(s); a2,_=alt(s+10)
                tgt=target if target!='rs' else (-0.8333 if mode=='fixed' else -(34/60+0.266563/d))
                s=s-(a-tgt)*10/(a2-a)
        outm[:,j]=(s-mid0)/60
    # midnight = (sunset + next-day fajr)/2 ; next fajr from following row (same city consecutive days) else engine estimate shifted
    nf=np.empty(len(rows))
    for i in range(len(rows)):
        if i+1<len(rows) and int(rows[i+1][3])!=0:
            nf[i]=mid0[i+1]+outm[i+1,0]*60
        else: nf[i]=np.nan
    # last row: refine next fajr explicitly
    for i in np.where(np.isnan(nf))[0]:
        s=np.array([mid0[i]+86400+X[i,0]*60])
        for it in range(4):
            a,_=alt(s); a2,_=alt(s+10); s=s-(a+17.7)*10/(a2-a)
        nf[i]=s[0]
    # rows are consecutive days within a city-year; across year boundary handled since 1404 last day followed by 1405/1/1
    ss=mid0+outm[:,3]*60
    outm[:,5]=((ss+nf)/2-mid0)/60
    for i,p in enumerate(rows): res.append('\t'.join(p[:4])+''.join(f'\t{v:.4f}' for v in outm[i]))
    print(city,flush=True,end=' ')
open(out,'w').write('\n'.join(res)+'\n')
