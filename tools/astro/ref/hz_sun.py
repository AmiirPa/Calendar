import urllib.request, urllib.parse, json, re, sys
body=sys.argv[1]; jds=sys.argv[2].split(',')
q={'format':'json','COMMAND':"'%s'"%body,'MAKE_EPHEM':'YES','EPHEM_TYPE':'OBSERVER','CENTER':"'500@399'",
   'TLIST':"'"+' '.join(jds)+"'",'TLIST_TYPE':'JD','TIME_TYPE':'TT','QUANTITIES':"'2,20,31'",'ANG_FORMAT':'DEG','CSV_FORMAT':'YES','EXTRA_PREC':'YES'}
r=json.load(urllib.request.urlopen('https://ssd.jpl.nasa.gov/api/horizons.api?'+urllib.parse.urlencode(q),timeout=60))['result']
s=r[r.index('$$SOE')+5:r.index('$$EOE')]
for j,line in zip(jds,s.strip().splitlines()):
    f=[x.strip() for x in line.split(',')]; nums=[x for x in f[1:] if re.match(r'^-?[0-9.]+$',x)]
    print(j,' '.join(nums))
