#!/usr/bin/env python3
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
"""Apply country_fa.tsv / admin1_fa.tsv to world.bin (CTRY + ADM sections) and fix world place names that are a spelling
variant of their Wikidata fa label (same consonant skeleton; label disambiguation «، …»/«(…)» removed). Old names stay search keys.
  python3 apply_world.py [SRC] [OUT]   default assets/places/world.bin -> out/world.bin"""
import sys, os, csv, re, glob, json, collections
os.chdir(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, '.')
from njpl_rw import Njpl, keysFor
from fanorm import disp, letters
from norm import skelFa
N = NJ_ROOT
src = sys.argv[1] if len(sys.argv) > 1 else N + '/assets/places/world.bin'
dst = sys.argv[2] if len(sys.argv) > 2 else 'out/world.bin'
w = Njpl(src); s0 = os.path.getsize(src); n = collections.Counter()
C = {r['cc']: r for r in csv.DictReader(open('country_fa.tsv', encoding='utf-8'), delimiter='\t')}
for c in w.ctry:
    r = C.get(c['iso'])
    if r and r['new_fa'] and r['new_fa'] != c['fa']: c['fa'] = r['new_fa']; n['country'] += 1
A = {}
for r in csv.DictReader(open('admin1_fa.tsv', encoding='utf-8'), delimiter='\t'): A[(r['code'].split('.')[0], r['name_en'])] = r
for a in w.adm:
    r = A.get((w.ctry[a['ctry']]['iso'], a['en']))
    if r is None: n['admin1_unmatched'] += 1; continue
    if r['new_fa'] and r['new_fa'] != a['fa']: a['fa'] = r['new_fa']; n['admin1'] += 1
wd = {}
for f in glob.glob(N + '/tools/places/wd/wd_*.tsv'):
    for l in open(f, encoding='utf-8').read().split('\n')[1:]:
        c = l.split('\t')
        if len(c) > 1:
            m = re.match(r'"(.*)"@fa', c[1]); wd[c[0].strip('"')] = m.group(1) if m else c[1]
log = []
for r in w.recs:
    if r['flags'] & 2: continue
    lab = wd.get(str(r['id']))
    if not lab: continue
    lab = disp(re.split(r'[،,(]', lab)[0])
    if lab and letters(lab) != letters(r['fa']) and skelFa(lab) == skelFa(r['fa']) and not re.search('[A-Za-z]', lab):
        fk, lk, sk = keysFor(fa=[lab, r['fa']])
        r['kfa'] = fk + [k for k in r['kfa'] if k not in fk]; r['ksk'] = sk + [k for k in r['ksk'] if k not in sk]
        log.append((r['id'], r['en'], r['fa'], lab)); r['fa'] = lab; n['place_variant'] += 1
    elif disp(r['fa']) != r['fa']:
        r['fa'] = disp(r['fa']); n['place_normalized'] += 1
s1 = w.write(dst)
with open('decisions_world_places.tsv', 'w', encoding='utf-8') as f:
    f.write('geonameid\tname_en\told_fa\tnew_fa (Wikidata fa label)\n')
    for x in log: f.write('\t'.join(map(str, x)) + '\n')
st = dict(n); st.update(size_before=s0, size_after=s1); json.dump(st, open('apply_world_stats.json', 'w'), indent=1); print(st)
