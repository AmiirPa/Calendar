"""Parse Institute of Geophysics (Univ. of Tehran) monthly prayer-time PDFs into golden TSV."""
import subprocess,re,unicodedata,glob,os,sys
MONTHS=['فروردین','اردیبهشت','خرداد','تیر','مرداد','شهریور','مهر','آبان','آذر','دی','بهمن','اسفند']
def norm(s):
    s=unicodedata.normalize('NFKC',s)
    s=re.sub('[\u200e\u200f\u202a-\u202e]','',s)
    return s.replace('ي','ی').replace('ك','ک')
rows=[];coords={}
for f in sorted(glob.glob('pdf/*.pdf')):
    base=os.path.basename(f); m=re.match(r'([A-Za-z]+)(\d{4})',base); city,year=m.group(1),int(m.group(2))
    n=int(re.search(r'Pages:\s+(\d+)',subprocess.run(['pdfinfo',f],capture_output=True,text=True).stdout).group(1))
    for p in range(1,n+1):
        t=norm(subprocess.run(['pdftotext','-layout','-f',str(p),'-l',str(p),f,'-'],capture_output=True,text=True).stdout)
        mo=None
        for line in t.splitlines():
            if 'اوقات شرعی' in line and 'سال' in line:
                mm=re.search(r' در (\S+) سال',line); mo=MONTHS.index(mm.group(1))+1
                assert str(year) in line,(f,p,line)
            c=re.search(r'عرض جغرافیایی:?\s*([\d/]+)\s*:?',line)
            if 'عرض' in line:
                nums=re.findall(r'(\d+)/(\d+)',line)
                if len(nums)>=2:
                    lat=float(nums[0][0]+'.'+nums[0][1]); lon=float(nums[1][0]+'.'+nums[1][1])
                    coords.setdefault((city,year),set()).add((lat,lon,'جنوبی' in line,'غربی' in line))
            tm=re.findall(r'\b(\d{1,2}:\d{2})\b',line)
            if len(tm)==6:
                d=re.findall(r'\b(\d{1,2})\s*$',line.strip())
                if not d: print('noday',f,p,line); continue
                # columns right-to-left in source: day, weekday, fajr, sunrise, dhuhr, sunset, maghrib, midnight; layout prints LTR reversed
                mid,magh,sset,dhuhr,srise,fajr=tm
                rows.append((city,year,mo,int(d[0]),fajr,srise,dhuhr,sset,magh,mid))
        assert mo,(f,p)
# sanity: days per month
from collections import Counter
cnt=Counter((r[0],r[1],r[2]) for r in rows)
bad=[(k,v) for k,v in cnt.items() if v not in (29,30,31)]
print('rows',len(rows),'city-years',len(set((r[0],r[1]) for r in rows)),'bad months',bad[:10])
for k,v in sorted(coords.items()): print(k,v)
with open('official_ut_1404_1405.tsv','w') as o:
    o.write('# Official prayer times, Institute of Geophysics, University of Tehran (calendar.ut.ac.ir), parsed from the monthly PDFs listed in sources.tsv\n')
    o.write('# city\tyear\tmonth\tday\tlat\tlon\tfajr\tsunrise\tdhuhr\tsunset\tmaghrib\tmidnight   (local civil time of the city)\n')
    for r in rows:
        c=sorted(coords[(r[0],r[1])])[0]
        o.write('\t'.join(map(str,[r[0],r[1],r[2],r[3],c[0],c[1]]+list(r[4:])))+'\n')
