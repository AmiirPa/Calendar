#!/usr/bin/env python3
"""30 random sourced changes re-verified LIVE against the cited source (fa.wikipedia/Wikidata via API, OSM API v0.6).
-> spotcheck_30.tsv  (id, new_fa, rule, source, live_value, verdict)"""
import csv, random, re, json, os, sys, urllib.request, urllib.parse, time
os.chdir(os.path.dirname(os.path.abspath(__file__))); sys.path.insert(0, '.')
from fanorm import disp, letters
UA = {'User-Agent': 'Nojum/1.0 (offline data build)'}
def get(u):
    for a in range(4):
        try: return json.load(urllib.request.urlopen(urllib.request.Request(u, headers=UA), timeout=40))
        except Exception: time.sleep(3 + 4 * a)
    return None
rows = [r for r in csv.DictReader(open('decisions_ir.tsv', encoding='utf-8'), delimiter='\t') if r['rule'] in ('W', 'M', 'G', 'T')]
random.seed(20261122)
pick = random.sample(rows, 29) + [r for r in rows if r['id'] == '142555']
out = []
for r in pick:
    src = r['source']; ev = r['evidence']; live = ''; ok = False
    m = re.search(r'(Q\d+)', src)
    o = re.search(r'OSM (node|way)/(\d+)', ev) or (re.search(r'OSM id', ev) and None)
    if m:
        q = m.group(1)
        e = get('https://www.wikidata.org/w/api.php?' + urllib.parse.urlencode(dict(action='wbgetentities', ids=q, props='labels|sitelinks', languages='fa', sitefilter='fawiki', format='json')))
        ent = (e or {}).get('entities', {}).get(q, {})
        t = ent.get('sitelinks', {}).get('fawiki', {}).get('title', ''); lab = ent.get('labels', {}).get('fa', {}).get('value', '')
        txt = ''
        if t:
            d = get('https://fa.wikipedia.org/w/api.php?' + urllib.parse.urlencode(dict(action='query', prop='revisions', rvprop='content', rvslots='main', rvsection=0, titles=t, format='json', formatversion=2)))
            try: txt = d['query']['pages'][0]['revisions'][0]['slots']['main']['content'][:3000]
            except Exception: txt = ''
        hay = disp(re.sub(r"'''|\[\[|\]\]", '', txt)) + ' | ' + disp(t) + ' | ' + disp(lab)
        ok = ''.join(letters(r['new_fa'])) in ''.join(letters(hay).__iter__()) if False else (''.join(letters(r['new_fa'])) in hay.replace(' ', '').replace('\u200c', ''))
        live = 'fawiki «%s»; label «%s»; lead/infobox contains new spelling: %s' % (t, lab, ok)
    elif 'OSM' in src:
        mm = re.search(r'OSM (node|way)/(\d+)', ev)
        if mm: kind, oid = mm.group(1), mm.group(2)
        else:
            i = int(r['id']); kind = 'node' if i < 2 * 10**11 else 'way'; oid = str(i % 10**10)
        d = get('https://api.openstreetmap.org/api/0.6/%s/%s.json' % (kind, oid))
        tags = (d or {}).get('elements', [{}])[0].get('tags', {}) if d else {}
        vals = [tags.get(k, '') for k in ('name', 'name:fa', 'alt_name', 'old_name')]
        ok = any(''.join(letters(v)) == ''.join(letters(r['new_fa'])) for v in vals if v)
        live = 'OSM %s/%s name=«%s» name:fa=«%s»' % (kind, oid, tags.get('name', ''), tags.get('name:fa', ''))
    out.append((r['id'], r['old_fa'], r['new_fa'], r['rule'], src, live, 'OK' if ok else 'CHECK'))
    time.sleep(0.5)
with open('spotcheck_30.tsv', 'w', encoding='utf-8') as f:
    f.write('id\told_fa\tnew_fa\trule\tsource\tlive_value\tverdict\n')
    for x in out: f.write('\t'.join(x) + '\n')
print(sum(1 for x in out if x[-1] == 'OK'), '/', len(out))
