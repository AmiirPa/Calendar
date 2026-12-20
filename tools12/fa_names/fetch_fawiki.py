#!/usr/bin/env python3
"""Harvest the lead section (infobox + first paragraph) of every fa.wikipedia article linked from a Wikidata item located
in Iran (raw/wd_ir_*.tsv). Output raw/fawiki_lead.jsonl: {title, text(<=2500 chars)}. Resumable; run repeatedly.
Source: fa.wikipedia.org (CC BY-SA 4.0), MediaWiki API."""
import glob, re, json, os, sys, time, urllib.request, urllib.parse, concurrent.futures as cf
os.chdir(os.path.dirname(os.path.abspath(__file__)))
titles = set()
for f in glob.glob('raw/wd_ir_*.tsv'):
    for l in open(f, encoding='utf-8').read().split('\n')[1:]:
        c = l.split('\t')
        if len(c) > 2 and c[2]:
            m = re.match(r'"(.*)"@fa', c[2]); titles.add(m.group(1) if m else c[2])
done = set()
OUT = 'raw/fawiki_lead.jsonl'
if os.path.exists(OUT):
    for l in open(OUT, encoding='utf-8'):
        try:
            j = json.loads(l)
            if j['text'] or j.get('missing'): done.add(j['q'])
        except Exception: pass
todo = sorted(titles - done)
print('titles', len(titles), 'todo', len(todo), flush=True)
UA = 'Nojum/1.0 (offline data build)'
def get(batch):
    q = urllib.parse.urlencode(dict(action='query', prop='revisions', rvprop='content', rvslots='main', rvsection='0', format='json',
                                    formatversion='2', redirects='1', titles='|'.join(batch)))
    for a in range(3):
        try:
            r = urllib.request.urlopen(urllib.request.Request('https://fa.wikipedia.org/w/api.php?' + q, headers={'User-Agent': UA}), timeout=40)
            d = json.load(r); break
        except Exception as e:
            time.sleep(2 + 3 * a); d = None
    if d is None: return []
    norm = {x['from']: x['to'] for x in d['query'].get('normalized', [])}
    red = {x['from']: x['to'] for x in d['query'].get('redirects', [])}
    pages = {p['title']: p for p in d['query']['pages']}
    out = []
    for t in batch:
        tt = red.get(norm.get(t, t), norm.get(t, t)); p = pages.get(tt)
        txt = ''
        if p and p.get('revisions'): txt = p['revisions'][0]['slots']['main'].get('content', '')[:2500]
        out.append(dict(q=t, title=tt, text=txt, missing=bool(p and p.get('missing'))))
    return out
deadline = time.time() + float(sys.argv[1] if len(sys.argv) > 1 else 100)
batches = [todo[i:i + 50] for i in range(0, len(todo), 50)]
with open(OUT, 'a', encoding='utf-8') as fo, cf.ThreadPoolExecutor(4) as ex:
    i = 0
    while i < len(batches) and time.time() < deadline:
        for res in ex.map(get, batches[i:i + 8]):
            for r in res: fo.write(json.dumps(r, ensure_ascii=False) + '\n')
        fo.flush(); i += 8
print('wrote batches', i, 'remaining', max(0, len(batches) - i))
