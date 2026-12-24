import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
import json,re
ids=json.load(open('hafez_ids.json'));faals=json.load(open('Faals.json'))
def fix(s): return (s or '').replace('ي','ی').replace('ك','ک').replace('\r','').strip()
def norm(s):
    s=fix(s); s=re.sub(r'[\u064B-\u065F\u0670\u200c\u200f\u200e\s‌،؟!.:«»ـ]','',s)
    return s.replace('آ','ا').replace('أ','ا').replace('إ','ا').replace('ة','ه').replace('ؤ','و').replace('ئ','ی')
import difflib
fkeys=[norm(' '.join(f['poem'].split('\n')[:2])) for f in faals]
used=set()
def match(cs):
    k=norm(' '.join(cs[0]))
    best=max(range(len(faals)),key=lambda j: difflib.SequenceMatcher(None,k,fkeys[j]).ratio() if fkeys[j][:3]==k[:3] or True else 0)
    return best, difflib.SequenceMatcher(None,k,fkeys[best]).ratio()
out=[];mism=0;nofaal=0
for n,i in enumerate(ids,1):
    d=json.load(open(f'hafez_raw/{i}.json'))
    vs=sorted(d['verses'],key=lambda v:v['vOrder'])
    coup={}
    summ={}
    for v in vs:
        coup.setdefault(v['coupletIndex'],[]).append(fix(v['text']))
        if v.get('coupletSummary'): summ[v['coupletIndex']]=fix(v['coupletSummary']).replace('\xa0',' ').strip()
    cs=[coup[k] for k in sorted(coup)]
    k=norm(' '.join(cs[0])); j=n-1
    if difflib.SequenceMatcher(None,k,fkeys[j]).ratio()<0.8:
        j,r=match(cs)
        if r<0.7: j=None; print('nomatch',n,cs[0][0])
    if j is not None and j in used: print('dup',n,j)
    if j is not None: used.add(j)
    tabir=fix(faals[j].get('interpretation')) if j is not None else ''
    if not tabir: nofaal+=1
    out.append({"n":n,"gid":i,"url":"https://ganjoor.net"+d['fullUrl'],"c":cs,
      "sum":re.sub(r'\s+',' ',fix(d.get('poemSummary'))),"bs":[summ.get(k,"") for k in sorted(coup)],"tabir":tabir})
json.dump({"source":"متن: دیوان حافظ، تصحیح قزوینی-غنی، از ganjoor.net (مالکیت عمومی). خلاصه و شرح ابیات: گنجور. تعبیر فال: HafezFaalDatabase (Mahmoud Eskandari, GPL-3.0).","ghazals":out},open(NJ_ROOT + '/assets/ikh/hafez.json','w'),ensure_ascii=False,separators=(',',':'))
print('mism',mism,'nofaal',nofaal)
