#!/usr/bin/env python3
"""Step 2a: candidate articles for each occasion: full-text search on fa.wikipedia + fa.wikishia for every title part and its
entity -> candidates.json (cached API)."""
import json, re, os, sys
from concurrent.futures import ThreadPoolExecutor
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from mw import get
from enumerate import entity, norm
HERE = os.path.dirname(os.path.abspath(__file__))
O = json.load(open(HERE + '/occasions.json', encoding='utf-8'))

def parts(c):
    c = re.sub(r'\s*[—–]\s*', '، ', c)
    ps = re.split(r'\s*[،؛/,]\s*|\s+و\s+(?=روز|هفته|جشن|ولادت|شهادت|میلاد|وفات|سالروز|بزرگداشت)', c)
    return [p.strip() for p in ps if len(p.strip()) > 1]

def queries(o):
    q = []
    for p in parts(o['clean']):
        for x in (p, entity(p)):
            x = re.sub(r'\([^)]*\)', '', x).strip()
            if x and x not in q: q.append(x)
    return q[:6]

def search(site, q):
    d = get(site, dict(action='query', list='search', srsearch=q, srlimit=6, srnamespace=0, srprop='snippet|redirecttitle'))
    return [dict(title=h['title'], redirect=h.get('redirecttitle'), snip=re.sub('<[^>]+>', '', h.get('snippet', ''))[:160])
            for h in d.get('query', {}).get('search', [])]

jobs = []
for o in O:
    o['queries'] = queries(o)
    for q in o['queries']:
        for s in ('wp', 'ws'):
            jobs.append((s, q))
jobs = sorted(set(jobs), key=lambda j: (hash(j[1]) % 97, j[0]))
print('search jobs', len(jobs), flush=True)
res = {}
def run(j):
    try: res[j] = search(*j)
    except Exception as e: res[j] = []; print('ERR', j, e, flush=True)
with ThreadPoolExecutor(5) as ex:
    list(ex.map(run, jobs))
for o in O:
    o['cand'] = {s: {q: res.get((s, q), []) for q in o['queries']} for s in ('wp', 'ws')}
json.dump(O, open(HERE + '/candidates.json', 'w', encoding='utf-8'), ensure_ascii=False, indent=0)
print('done')
