"""Build assets/cal/events.json from:
 (1) time.ir yearly calendar 1405 (official Iranian calendar occasions as published on time.ir, fetched 2026-11-13)
 (2) persian-calendar/events events.json (entries sourced from the official 1405 calendar of the Calendar Center,
     Institute of Geophysics, University of Tehran: https://calendar.ut.ac.ir/documents/2139738/7092644/Calendar-1405.pdf,
     + ancient Iranian festivals (starcal / R. Moradi Ghiasabadi) + UN international days)
"""
import json,re,unicodedata
TYPE_MAP={0:'solar',1:'gregorian',2:'hijri'}
def norm(t):
    t=re.sub(r'\[.*?\]|\(.*?\)','',t)
    t=t.replace('\u200c',' ').replace('ي','ی').replace('ك','ک').replace('أ','ا').replace('إ','ا').replace('ة','ه')
    t=''.join(c for c in unicodedata.normalize('NFD',t) if unicodedata.category(c)!='Mn')
    t=re.sub(r'[^\w\s]',' ',t)
    toks=[w for w in t.split() if w not in ('و','روز','جشن','ع','س','ص','حضرت','امام','از','در','به','ملی','جهانی','سالروز','بزرگداشت')]
    return set(toks)
FA2L=str.maketrans('۰۱۲۳۴۵۶۷۸۹','0123456789')
def similar(a,b):
    a=a.translate(FA2L); b=b.translate(FA2L)
    na=''.join(sorted(norm(a))).replace(' ',''); nb=''.join(sorted(norm(b)))
    sa=re.sub(r'[\s\u200c]','',re.sub(r'\[.*?\]|\(.*?\)','',a)); sb=re.sub(r'[\s\u200c]','',re.sub(r'\[.*?\]|\(.*?\)','',b))
    if sa and sb and (sa in sb or sb in sa): return True
    A,B=norm(a),norm(b)
    if not A or not B: return False
    j=len(A&B)/len(A|B)
    return j>=0.45 or A<=B or B<=A
def fa(t):
    return t.replace('ي','ی').replace('ك','ک').replace('  ',' ').strip()
def ftype(cal,title,src_type=None):
    if src_type=='International': return 'international'
    if cal=='hijri': return 'religious'
    if cal=='gregorian':
        if 'کریسمس' in title or 'میلاد مسیح' in title or 'عیسی' in title: return 'religious'
        return 'international'
    return 'national'
ANCIENT=re.compile(r'(گان|جشن|زرتشت|اَشو|نوروز|یلدا|سده|چله|دیگان|سپندارمذ)')
events=[]
def add(e):
    for x in events:
        if x['calendar']==e['calendar'] and x.get('rule')==e.get('rule') and x.get('month')==e.get('month') and x.get('day')==e.get('day') \
           and x.get('weekday')==e.get('weekday') and x.get('nth')==e.get('nth') and (similar(x['title'],e['title']) or (x['holiday'] and e['holiday'] and x['calendar']=='solar')):
            x['holiday']=x['holiday'] or e['holiday']
            for s in e['src']:
                if s not in x['src']: x['src'].append(s)
            if e.get('wiki') and not x.get('wiki'): x['wiki']=e['wiki']
            if 'ancient' in e.get('tags',[]) and 'ancient' not in x.get('tags',[]): x.setdefault('tags',[]).append('ancient')
            return False
    events.append(e); return True
# ---- (1) time.ir 1405
o=json.load(open('timeir_1405.json'))
seen=set()
for mo in o:
    for e in mo['event_list']:
        if e['id'] in seen: continue
        seen.add(e['id'])
        cal=TYPE_MAP[e['base']]; title=fa(e['title'])
        if cal=='solar': m,d=e['jalali_month'],e['jalali_day']
        elif cal=='gregorian': m,d=e['gregorian_month'],e['gregorian_day']
        else:
            m=e['hijri_month']; ds=e['date_string']; d=e['hijri_day']
        rule='fixed'
        if cal=='hijri' and ((m==2 and 'امام رضا' in title) or (m==11 and 'تقی' in title)): rule='end_of_month'; d=30
        note=None
        mm=re.search(r'\[\s*([0-9۰-۹]+)\s*خورشیدی\s*\]',title)
        if mm: note='سال رویداد: '+mm.group(1)+' خورشیدی'; title=fa(re.sub(r'\[.*?\]','',title))
        x={'calendar':cal,'rule':rule,'month':m,'day':d,'title':title,'holiday':bool(e['is_holiday']),
           'type':ftype(cal,title),'src':['time.ir']}
        if cal=='solar' and ANCIENT.search(title) and 'نوروز' not in title[:3]: x['tags']=['ancient']
        if 'اهل سنت' in title: x.setdefault('tags',[]).append('sunni')
        if note: x['note']=note
        add(x)
n1=len(events)
# ---- (2) persian-calendar (official UT calendar 1405 + ancient + UN)
pc=json.load(open('pc_events.json'))['data']
CAL={'Persian':'solar','Hijri':'hijri','Gregorian':'gregorian'}
RULE={'simple':'fixed','nth weekday of month':'nth_weekday','last weekday of month':'last_weekday','end of month':'end_of_month','nth day from':'nth_day_of_year','single event':'single'}
for e in pc:
    if e['type'] not in ('Iran','AncientIran','International'): continue
    cal=CAL[e['calendar']]; title=fa(e['title'])
    x={'calendar':cal,'rule':RULE[e['rule']],'month':e['month'],'title':title,'holiday':bool(e['holiday']),
       'type':ftype(cal,title,e['type']),'src':['calendar.ut.ac.ir' if e['type']=='Iran' else ('ancient' if e['type']=='AncientIran' else 'un.org')]}
    if 'day' in e: x['day']=e['day']
    if x['rule']=='end_of_month': x['day']=30
    for k in ('nth','weekday','offset','year'):
        if k in e: x[k]=e[k]
    if x['rule']=='nth_day_of_year': x['nth']=e['nth']; x['day']=1
    if e['type']=='AncientIran': x['tags']=['ancient']
    if 'اهل سنت' in title: x.setdefault('tags',[]).append('sunni')
    w=(e.get('metadata') or {}).get('wikipedia')
    if w: x['wiki']=w
    add(x)
# ---- (3) astronomical (computed at runtime)
astro=[
 {'calendar':'astronomical','rule':'season','kind':0,'title':'اعتدال بهاری — لحظهٔ تحویل سال','holiday':False,'type':'astronomical','src':['computed']},
 {'calendar':'astronomical','rule':'season','kind':1,'title':'انقلاب تابستانی — بلندترین روز سال','holiday':False,'type':'astronomical','src':['computed']},
 {'calendar':'astronomical','rule':'season','kind':2,'title':'اعتدال پاییزی','holiday':False,'type':'astronomical','src':['computed']},
 {'calendar':'astronomical','rule':'season','kind':3,'title':'انقلاب زمستانی — بلندترین شب سال','holiday':False,'type':'astronomical','src':['computed']},
 {'calendar':'astronomical','rule':'moon_phase','kind':0,'title':'ماه نو (مقارنه)','holiday':False,'type':'astronomical','src':['computed']},
 {'calendar':'astronomical','rule':'moon_phase','kind':1,'title':'تربیع اول ماه','holiday':False,'type':'astronomical','src':['computed']},
 {'calendar':'astronomical','rule':'moon_phase','kind':2,'title':'ماه کامل (بدر)','holiday':False,'type':'astronomical','src':['computed']},
 {'calendar':'astronomical','rule':'moon_phase','kind':3,'title':'تربیع آخر ماه','holiday':False,'type':'astronomical','src':['computed']},
 {'calendar':'astronomical','rule':'qibla_sun','title':'عبور خورشید از سمت‌الرأس کعبه (تعیین دقیق قبله)','holiday':False,'type':'astronomical','src':['computed']},
]
events+=astro
order={'solar':0,'hijri':1,'gregorian':2,'astronomical':3}
events.sort(key=lambda e:(order[e['calendar']],e.get('month',0),e.get('day',0),e['title']))
for i,e in enumerate(events): e['id']=i+1
# fixups after the ids are assigned (a changed title must not reorder the ids)
# review 4-M2: Black Friday is the day after the 4th Thursday of November (not the last Friday: wrong when Nov 1 is a Thursday)
for e in events:
    if e['calendar']=='gregorian' and e['rule']=='last_weekday' and e.get('month')==11 and e.get('weekday')==6 and 'بلک فرایدی' in e['title']:
        e.update(rule='nth_weekday',nth=4,weekday=5,offset=1,title='جمعهٔ سیاه یا بلک فرایدی (روز پس از چهارمین پنجشنبهٔ نوامبر)')
# review 4-M5: one holiday row per lunar date — the descriptive duplicates of 17 Rabi' I and 15 Sha'ban stay listed, not as holidays
for (m,d,keep) in ((3,17,'میلاد رسول اکرم و امام جعفر صادق (ع)'),(8,15,'ولادت حضرت قائم (عج) (۲۵۵ ه\u200d.ق) و روز جهانی مستضعفان')):
    for e in events:
        if e['calendar']=='hijri' and e['rule']=='fixed' and e.get('month')==m and e.get('day')==d and e['holiday'] and e['title']!=keep: e['holiday']=False
# key order
keys=['id','calendar','rule','month','day','nth','weekday','offset','year','kind','title','holiday','type','tags','note','wiki','src']
events=[{k:e[k] for k in keys if k in e} for e in events]
meta={'version':'1405-11','generated':'2026-11-13','sources':{
 'time.ir':'https://www.time.ir/event-year (official calendar 1405 as published by time.ir)',
 'calendar.ut.ac.ir':'Official calendar 1405, Calendar Center, Institute of Geophysics, University of Tehran (https://calendar.ut.ac.ir/documents/2139738/7092644/Calendar-1405.pdf) via persian-calendar/events',
 'ancient':'Ancient Iranian festivals (starcal iran-ancient-data; R. Moradi Ghiasabadi) via persian-calendar/events',
 'un.org':'UN international days (https://www.un.org/en/observances/list-days-weeks) via persian-calendar/events',
 'computed':'computed at runtime by Module B (SolarCalc / MoonCalc)'},
 'schema':{'calendar':'solar|hijri|gregorian|astronomical','rule':'fixed|end_of_month|nth_weekday|last_weekday|nth_day_of_year|single|season|moon_phase|qibla_sun',
   'weekday':'0=Saturday..6=Friday','offset':'days added after rule resolution','type':'religious|national|international|astronomical','tags':'ancient|sunni'}}
json.dump({'meta':meta,'events':events},open('../../assets/cal/events.json','w'),ensure_ascii=False,indent=1)
from collections import Counter
print('timeir',n1,'total',len(events),Counter(e['type'] for e in events),Counter(e['calendar'] for e in events))
print('holidays:'); [print(' ',e['calendar'],e.get('month'),e.get('day'),e['rule'],e['title'],e['src']) for e in events if e['holiday']]
