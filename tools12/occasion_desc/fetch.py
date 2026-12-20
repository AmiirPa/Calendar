#!/usr/bin/env python3
"""Step 3: fetch every picked article (full plain text, TextExtracts explaintext + wiki-style section headings) -> articles.json
 Resumable (API responses cached in cache/). Pass 'info' to only resolve titles, 'text' to fetch texts."""
import json, os, sys, time
from concurrent.futures import ThreadPoolExecutor
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, HERE)
from mw import get

M = json.load(open(HERE + '/matches.json', encoding='utf-8'))
want = sorted({(s, p['title']) for o in M for s in ('wp', 'ws') for p in o['pick'][s]})
info = {}
for site in ('wp', 'ws'):
    ts = [t for s, t in want if s == site]
    for i in range(0, len(ts), 50):
        ch = ts[i:i + 50]
        d = get(site, dict(action='query', titles='|'.join(ch), redirects=1, prop='info|pageprops|revisions', inprop='url',
                           ppprop='disambiguation|wikibase_item', rvprop='ids|timestamp'))
        q = d['query']
        al = {r['from']: r['to'] for r in q.get('normalized', []) + q.get('redirects', [])}
        pages = {p['title']: p for p in q['pages']}
        for t in ch:
            x = t
            for _ in range(5):
                if x in al: x = al[x]
            p = pages.get(x)
            if not p or p.get('missing') or p.get('invalid'):
                info[(site, t)] = None; continue
            pp = p.get('pageprops') or {}
            rv = (p.get('revisions') or [{}])[0]
            info[(site, t)] = dict(site=site, title=p['title'], pageid=p['pageid'], revid=rv.get('revid', p.get('lastrevid')),
                                   rev_ts=rv.get('timestamp'), url=p.get('canonicalurl') or p.get('fullurl'), wikidata=pp.get('wikibase_item'),
                                   disambig='disambiguation' in pp, length=p.get('length'))
canon = {}
for k, v in info.items():
    if v and not v['disambig']:
        canon[(v['site'], v['title'])] = v
print('wanted', len(want), 'missing', [k for k, v in info.items() if v is None], 'disambig', [k for k, v in info.items() if v and v['disambig']])
print('canonical articles', len(canon), 'wp', sum(1 for k in canon if k[0] == 'wp'), 'ws', sum(1 for k in canon if k[0] == 'ws'), flush=True)
if len(sys.argv) > 1 and sys.argv[1] == 'info':
    sys.exit()

def text(k):
    site, title = k
    try:
        d = get(site, dict(action='query', titles=title, prop='extracts', explaintext=1, exsectionformat='wiki', redirects=1))
        pg = d['query']['pages'][0]
        canon[k]['extract'] = pg.get('extract', '')
    except Exception as e:
        print('ERR', k, e, flush=True)
deadline = time.time() + float(os.environ.get('BUDGET', '100'))
import itertools
_a=[k for k in canon if k[0]=='ws']; _b=[k for k in canon if k[0]=='wp']
todo = [k for pair in itertools.zip_longest(_a, _b) for k in pair if k]
def run(k):
    if time.time() < deadline: text(k)
with ThreadPoolExecutor(5) as ex:
    list(ex.map(run, todo))
done = sum(1 for v in canon.values() if 'extract' in v)
print('texts', done, '/', len(canon))
json.dump({'%s|%s' % k: v for k, v in canon.items()}, open(HERE + '/articles.json', 'w', encoding='utf-8'), ensure_ascii=False)
json.dump({'%s|%s' % k: (v and '%s|%s' % (v['site'], v['title']) if v and not v['disambig'] else None) for k, v in info.items()},
          open(HERE + '/title_map.json', 'w', encoding='utf-8'), ensure_ascii=False)
