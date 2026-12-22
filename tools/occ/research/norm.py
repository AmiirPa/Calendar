import re
STOP=['خورشیدی','هجریشمسی','هجریقمری','شمسی','قمری','میلادی','سالروز','روز','علیهالسلام','علیهاالسلام','ع','س','ص']
def norm(s):
    s=s.replace('ي','ی').replace('ك','ک').replace('ة','ه').replace('أ','ا').replace('إ','ا').replace('آ','ا').replace('ؤ','و').replace('ۀ','ه')
    s=re.sub(r'\([^)]*\)|\[[^\]]*\]','',s)
    s=re.sub(r'[\u064B-\u065F\u0670\u200d\u200f\u200e]','',s)
    s=s.replace('\u200c','')
    s=re.sub(r'\d|[۰-۹]','',s)
    s=re.sub(r'[^\w\s]',' ',s)
    toks=[t for t in s.split() if t not in STOP]
    return ''.join(toks)
def bigr(s): return {s[i:i+2] for i in range(len(s)-1)}
import difflib
def sim(a,b):
    A,B=bigr(a),bigr(b)
    if not A or not B: return 0
    if min(len(a),len(b))>=5 and (a in b or b in a):
        sh,lo=sorted([a,b],key=len)
        if len(sh)/len(lo)>=0.35: return 0.95
    j=len(A&B)/len(A|B)
    r=difflib.SequenceMatcher(None,a,b).ratio()
    return max(j,r)
_ex=None
def load():
    global _ex
    if _ex is None:
        _ex={}
        for l in open(__import__('os').environ.get('NJ_OCC_EXISTING','/tmp/nj_occ_existing.tsv')):
            t,m,d,ti,src=l.rstrip('\n').split('\t')
            _ex.setdefault((t,int(m),int(d)),[]).append((norm(ti),ti,src))
    return _ex
def dup(t,m,d,title,thr=0.6,win=0):
    ex=load(); n=norm(title)
    best=(0,None)
    for dd in range(d-win,d+win+1):
        for en,et,src in ex.get((t,m,dd),[]):
            s=1.0 if en==n else sim(n,en)
            if s>best[0]: best=(s,et+' |'+src)
    return best
