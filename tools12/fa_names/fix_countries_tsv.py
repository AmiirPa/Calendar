#!/usr/bin/env python3
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
"""assets_v12/places/countries.tsv with name_fa from country_fa.tsv -> out/countries.tsv"""
import csv, os
os.chdir(os.path.dirname(os.path.abspath(__file__)))
new = {r['cc']: r['new_fa'] for r in csv.DictReader(open('country_fa.tsv', encoding='utf-8'), delimiter='\t')}
lines = open(NJ_ROOT + '/assets_v12/places/countries.tsv', encoding='utf-8').read().split('\n')
h = lines[0].split('\t'); i = h.index('name_fa'); n = 0
out = [lines[0]]
for l in lines[1:]:
    if not l: continue
    c = l.split('\t')
    if c[0] in new and new[c[0]] and c[i] != new[c[0]]: c[i] = new[c[0]]; n += 1
    out.append('\t'.join(c))
open('out/countries.tsv', 'w', encoding='utf-8').write('\n'.join(out) + '\n'); print('countries.tsv changed', n)
