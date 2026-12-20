import urllib.request, urllib.parse, json, sys, re
ids={'SUN':'10','MOON':'301','MERCURY':'199','VENUS':'299','MARS':'499','JUPITER':'599','SATURN':'699','URANUS':'799','NEPTUNE':'899','PLUTO':'999'}
jds=[2451545.0, 2455000.25, 2458849.5, 2460390.1, 2460755.0, 2460995.7, 2461357.3, 2461700.9, 2462500.0, 2466000.5]
out=[]
for b,i in ids.items():
    q={'format':'json','COMMAND':"'%s'"%i,'MAKE_EPHEM':'YES','EPHEM_TYPE':'OBSERVER','CENTER':"'500@399'",
       'TLIST':"'"+' '.join(str(j) for j in jds)+"'",'TLIST_TYPE':'JD','TIME_TYPE':'UT','QUANTITIES':"'2,20,31'",'ANG_FORMAT':'DEG','CSV_FORMAT':'YES','EXTRA_PREC':'YES'}
    u='https://ssd.jpl.nasa.gov/api/horizons.api?'+urllib.parse.urlencode(q)
    r=json.load(urllib.request.urlopen(u,timeout=60))['result']
    s=r[r.index('$$SOE')+5:r.index('$$EOE')]
    for line in s.strip().splitlines():
        f=[x.strip() for x in line.split(',')]
        # date, sol, lun, ra, dec, delta, deldot, ObsEcLon, ObsEcLat
        nums=[x for x in f[1:] if re.match(r'^-?[0-9.]+$',x)]
        out.append((b,f[0],nums))
for o in out: print(o[0], o[1], ' '.join(o[2]))
