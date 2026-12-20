import urllib.request, urllib.parse, json, re, sys
body,start,stop,step,out=sys.argv[1:6]
q={'format':'json','COMMAND':"'%s'"%body,'MAKE_EPHEM':'YES','EPHEM_TYPE':'OBSERVER','CENTER':"'500@399'",
   'START_TIME':"'%s'"%start,'STOP_TIME':"'%s'"%stop,'STEP_SIZE':"'%s'"%step,'TIME_TYPE':'TT','QUANTITIES':"'2,20,31'",'ANG_FORMAT':'DEG','CSV_FORMAT':'YES','EXTRA_PREC':'YES','CAL_FORMAT':'JD'}
r=json.load(urllib.request.urlopen('https://ssd.jpl.nasa.gov/api/horizons.api?'+urllib.parse.urlencode(q),timeout=120))['result']
s=r[r.index('$$SOE')+5:r.index('$$EOE')]
with open(out,'w') as f:
    for line in s.strip().splitlines():
        p=[x.strip() for x in line.split(',')]; nums=[x for x in p if re.match(r'^-?[0-9.]+$',x)]
        f.write(' '.join(nums)+'\n')
print(out, len(s.strip().splitlines()))
