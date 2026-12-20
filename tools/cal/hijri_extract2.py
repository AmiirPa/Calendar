import sqlite3,re,json,datetime
from collections import defaultdict,Counter
alias={'ربیع الاول':3,'ربيع الاول':3,'ربیع الثانی':4,'جمادی الاولی':5,'جمادی الاول':5,'جمادی الثانیه':6,'جمادی الثانی':6,'ذوالقعده':11,'ذوالحجه':12,'محرم':1,'صفر':2,'رجب':7,'شعبان':8,'رمضان':9,'شوال':10}
fa='۰۱۲۳۴۵۶۷۸۹'
def num(s): return int(''.join(str(fa.index(c)) if c in fa else c for c in s))
def jd(d): return d.toordinal()+1721425
def tab_from_jdn(j):  # tabular civil
    l=j-1948440+10632; n=(l-1)//10631; l=l-10631*n+354
    jj=((10985-l)//5316)*((50*l)//17719)+(l//5670)*((43*l)//15238)
    l=l-((30-jj)//15)*((17719*jj)//50)-(jj//16)*((15238*jj)//43)+29
    m=(24*l)//709; d=l-(709*m)//24; y=30*n+jj-30
    return y,m,d
c=sqlite3.connect('persian_holiday.db')
votes=defaultdict(Counter); src=defaultdict(set)
months='فروردین|اردیبهشت|خرداد|تیر|مرداد|شهریور|مهر|آبان|آذر|دی|بهمن|اسفند'
unk=Counter()
for y,m,dd,ev,date in c.execute('select year,month,day,event,date from events'):
    base=datetime.date.fromisoformat(date)-datetime.timedelta(days=dd-1)  # jalali day 1 of that month
    for mm in re.finditer(r'\[\s*([۰-۹0-9]+)\s+([^\]\d۰-۹]+?)\s*\]',ev):
        hd=num(mm.group(1)); name=mm.group(2).strip()
        if name not in alias: unk[name]+=1; continue
        if hd>=30: continue
        k=re.findall(r'([0-9]+) (?:اَ)?(?:'+months+')',ev[:mm.start()])
        if not k: continue
        g=base+datetime.timedelta(days=int(k[-1])-1)
        s=jd(g)-hd+1
        hy,hm,_=tab_from_jdn(s+14)
        if hm!=alias[name]:
            # tabular may be off by a month at edges; assign by name
            if (hm%12)+1==alias[name]: hy = hy+1 if hm==12 else hy
            elif ((alias[name])%12)+1==hm: hy = hy-1 if hm==1 else hy
        votes[(hy,alias[name])][s]+=1; src[(hy,alias[name])].add(y)
o=json.load(open('timeir_1405.json'))
for mo in o:
    for e in mo['event_list']:
        if e['hijri_day']>=30: continue
        g=datetime.date(e['gregorian_year'],e['gregorian_month'],e['gregorian_day'])
        s=jd(g)-e['hijri_day']+1
        votes[(e['hijri_year'],e['hijri_month'])][s]+=5; src[(e['hijri_year'],e['hijri_month'])].add(1405)
print('unknown month names',unk.most_common(8))
out={}; conf=[]
keys=sorted(votes)
for k in keys:
    v=votes[k]
    if len(v)>1: conf.append((k,dict(v)))
    out['%d-%02d'%k]={'jdn':v.most_common(1)[0][0],'jyears':sorted(src[k])}
print('conflicts',len(conf)); [print(x) for x in conf[:30]]
# continuity check
ks=sorted(votes); prev=None; gaps=[]
for k in ks:
    s=out['%d-%02d'%k]['jdn']
    if prev:
        pk,ps=prev; exp=(pk[0]*12+pk[1]+1)
        if exp!=k[0]*12+k[1]: gaps.append((pk,k))
        elif s-ps not in (29,30): print('BAD length',pk,k,s-ps)
    prev=(k,s)
print('first',ks[0],'last',ks[-1],'gaps',gaps)
json.dump(out,open('iran_hijri_starts.json','w'),indent=0)
