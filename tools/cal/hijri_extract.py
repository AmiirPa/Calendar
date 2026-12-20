import sqlite3,re,json,datetime
from collections import defaultdict
HM=['محرم','صفر','ربیع الاول','ربیع الثانی','جمادی الاولی','جمادی الثانیه','رجب','شعبان','رمضان','شوال','ذوالقعده','ذوالحجه']
alias={'ربیع الاول':3,'ربيع الاول':3,'ربیع‌الاول':3,'ربیع الثانی':4,'ربیع الثانى':4,'ربیع الآخر':4,'جمادی الاولی':5,'جمادی الاول':5,'جمادی الأولی':5,'جمادی الثانیه':6,'جمادی الثانی':6,'جمادی الآخره':6,'ذوالقعده':11,'ذی القعده':11,'ذوالحجه':12,'ذی الحجه':12,'محرم':1,'صفر':2,'رجب':7,'شعبان':8,'رمضان':9,'شوال':10}
fa='۰۱۲۳۴۵۶۷۸۹'
def num(s): return int(''.join(str(fa.index(c)) if c in fa else c for c in s))
def jd(d): return d.toordinal()+1721425
c=sqlite3.connect('persian_holiday.db')
obs=defaultdict(set); src=[]  # (approx hijri month index) -> set(start jdn)
for day_id,y,m,dd,ev,date in c.execute('select day_id,year,month,day,event,date from events where year between 1401 and 1407'):
    # only rows that are single-day (event begins with that day number)
    for mm in re.finditer(r'\[\s*([۰-۹0-9]+)\s+([^\]\d۰-۹]+?)\s*\]',ev):
        hd=num(mm.group(1)); name=mm.group(2).strip()
        if name not in alias or hd==30: continue
        # find the jalali day of this snippet: text immediately preceding
        pre=ev[:mm.start()]
        k=re.findall(r'([0-9]+) (?:اَ)?(?:فروردین|اردیبهشت|خرداد|تیر|مرداد|شهریور|مهر|آبان|آذر|دی|بهمن|اسفند)',pre)
        if not k: continue
        jday=int(k[-1])
        g=datetime.date.fromisoformat(date)-datetime.timedelta(days=dd-jday)
        start=jd(g)-hd+1
        obs[(alias[name],start//29)].add((start,y)); src.append((alias[name],start,y,m,jday,hd,name))
# time.ir 1405 full-day list
o=json.load(open('timeir_1405.json'))
for mo in o:
    for e in mo['event_list']:
        pass
# group by month & nearest start
res=defaultdict(set)
for (hm,_),v in obs.items():
    for s,y in v: res[hm].add((s,y))
# from 1405 json events with hijri dates
for mo in o:
    for e in mo['event_list']:
        g=datetime.date(e['gregorian_year'],e['gregorian_month'],e['gregorian_day'])
        s=jd(g)-e['hijri_day']+1
        if e['hijri_day']<30: res[e['hijri_month']].add((s,1405))
        # store with year
starts={}
def tab_year(j):  # rough hijri year from jdn
    return int((j-1948439.5)/354.36667)+1
for hm,v in res.items():
    for s,y in v:
        hy=tab_year(s+3) if hm>1 else tab_year(s+3)
        starts.setdefault((hy,hm),set()).add(s)
out={}
for k in sorted(starts):
    if 1444<=k[0]<=1449:
        out[f'{k[0]}-{k[1]:02d}']=sorted(starts[k])
for k,v in out.items():
    print(k,[ (s,str(datetime.date.fromordinal(s-1721425))) for s in v])
json.dump(out,open('iran_hijri_starts_raw.json','w'))

for x in src:
    if x[1] in (2460880,2461265,2460440,2460794,2461149,2461504): print(x)
