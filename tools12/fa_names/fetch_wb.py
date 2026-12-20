#!/usr/bin/env python3
"""Wikidata wbgetentities (keeps ZWNJ, unlike the SPARQL TSV) for country (P297) and admin1 (GeoNames-linked) items.
-> raw/wb_countries.json, raw/wb_admin1.json : {qid: {fa_label, fawiki}}"""
import json, re, os, urllib.request, urllib.parse, time
os.chdir(os.path.dirname(os.path.abspath(__file__)))
def qids(path, col):
    out = []
    for l in open(path, encoding='utf-8').read().split('\n')[1:]:
        c = l.split('\t')
        if len(c) > col and 'entity/Q' in c[col]: out.append(c[col].rsplit('/', 1)[-1].rstrip('>'))
    return sorted(set(out))
def fetch(ids, outp):
    res = json.load(open(outp)) if os.path.exists(outp) else {}
    todo = [q for q in ids if q not in res]
    for i in range(0, len(todo), 50):
        b = todo[i:i + 50]
        u = 'https://www.wikidata.org/w/api.php?' + urllib.parse.urlencode(dict(action='wbgetentities', ids='|'.join(b), props='labels|sitelinks',
                                                                              languages='fa', sitefilter='fawiki', format='json'))
        d = None
        for a in range(5):
            try:
                d = json.load(urllib.request.urlopen(urllib.request.Request(u, headers={'User-Agent': 'Nojum/1.0 (offline data build)'}), timeout=60)); break
            except Exception as ex:
                time.sleep(5 * (a + 1))
        if d is None: break
        time.sleep(1.0)
        for q, e in d.get('entities', {}).items():
            res[q] = dict(fa_label=e.get('labels', {}).get('fa', {}).get('value', ''), fawiki=e.get('sitelinks', {}).get('fawiki', {}).get('title', ''))
        json.dump(res, open(outp, 'w'), ensure_ascii=False)
    json.dump(res, open(outp, 'w'), ensure_ascii=False)
    return res
c = fetch(qids('raw/wd_countries.tsv', 1), 'raw/wb_countries.json')
a = fetch(qids('raw/wd_admin1_q.tsv', 0), 'raw/wb_admin1.json')
print(len(c), len(a))
