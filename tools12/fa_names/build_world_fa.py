#!/usr/bin/env python3
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
"""v12.0.13 #55 — sourced Persian names for countries and first-level regions (admin1).
Source: Wikidata (fa label) + fa.wikipedia article title of the item (wbgetentities, ZWNJ preserved; raw/wb_*.json),
items found by ISO 3166-1 alpha-2 (P297) for countries and GeoNames id (P1566) for admin1.
Countries: fa.wikipedia title (disambiguation in parentheses dropped); the Wikidata label when the title is a long formal or
  compound title ('پادشاهی …', 'قلمرو پیشکاری …', '… ، …'); kept as is when equal. Override: NL keeps «هلند» (fa.wikipedia article
  «هلند» is the article on the European Netherlands; «پادشاهی هلند» is the four-country kingdom).
Admin1: fa.wikipedia title (else label) with its leading type word removed (استان/ایالت/ناحیه/منطقه/…), matching the existing
  bare style («تهران», «بایرن»); empty names filled; unchanged when only spacing differs.
-> country_fa.tsv, admin1_fa.tsv (code, old, new, source)"""
import json, re, os, sys, sqlite3, collections
os.chdir(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, '.')
from fanorm import disp, letters
def lit(s):
    m = re.match(r'"(.*)"(@[\w-]+)?$', s); return m.group(1) if m else s.strip('"')
def nodis(s): return re.sub(r'\s*\(.*?\)\s*$', '', s or '').strip()
wbc = json.load(open('raw/wb_countries.json')); wba = json.load(open('raw/wb_admin1.json'))
cc2q = collections.defaultdict(list)
for l in open('raw/wd_countries.tsv', encoding='utf-8').read().split('\n')[1:]:
    c = l.split('\t')
    if len(c) > 1: cc2q[lit(c[0])].append(c[1].rsplit('/', 1)[-1].rstrip('>'))
db = sqlite3.connect(NJ_ROOT + '/assets_v12/places/places_lite.sqlite')
OVR = {'NL': ('هلند', 'override: fa.wikipedia article «هلند» (European Netherlands)')}
out = []
for cc, fa, en in db.execute('SELECT cc,name_fa,name_en FROM country ORDER BY cc'):
    old = fa or ''
    if cc in OVR: new, src = OVR[cc]
    else:
        ws = [wbc[q] for q in cc2q.get(cc, []) if q in wbc]
        # prefer the item whose fawiki title exists; several QIDs share P297 rarely (historic)
        ws.sort(key=lambda w: (not w['fawiki'], not w['fa_label']))
        if not ws or not (ws[0]['fawiki'] or ws[0]['fa_label']): new, src = disp(old), 'unchanged (no Wikidata/fa.wikipedia item)'
        else:
            w = ws[0]; t = nodis(w['fawiki'])
            if t and not re.match(r'(پادشاهی|قلمرو پیشکاری|ایالات فدرال) ', t) and '،' not in t and '(' not in (w['fawiki'] or ''):
                new, src = t, 'fa.wikipedia title «%s»' % w['fawiki']
            elif w['fa_label'] and '(' not in w['fa_label']: new, src = w['fa_label'], 'Wikidata fa label'
            else: new, src = t or disp(old), 'fa.wikipedia title «%s»' % w['fawiki']
    if letters(new) == letters(old) and old: new = disp(old) if disp(old) else new   # spacing/ZWNJ only: keep current
    out.append((cc, en, old, disp(new), src))
with open('country_fa.tsv', 'w', encoding='utf-8') as f:
    f.write('cc\tname_en\told_fa\tnew_fa\tsource\n')
    for r in out: f.write('\t'.join(r) + '\n')
print('countries changed', sum(1 for r in out if r[2] != r[3]))
gn2q = collections.defaultdict(list)
for l in open('raw/wd_admin1_q.tsv', encoding='utf-8').read().split('\n')[1:]:
    c = l.split('\t')
    if len(c) > 1: gn2q[c[1].strip('"')].append(c[0].rsplit('/', 1)[-1].rstrip('>'))
TYPE = r'^(ولایت خود مختار|ولایت خودمختار|استان خود مختار|استان خودمختار|منطقه خودمختار|جمهوری خودمختار|شهرداری شهر|شهرداری|استان|ایالت|ناحیه|منطقه|شهرستان|ولایت|بخش|پریش|کانتون|شهرستان|دپارتمان|فرمانداری|امیرنشین|اوبلاست|کرای|ولسوالی|محافظه|استانداری|حوزه|کمون|ایالت آزاد) '
out2 = []; n = collections.Counter()
for code, cc, en, fa, gid in db.execute('SELECT code,cc,name_en,name_fa,geonameid FROM admin1 ORDER BY code'):
    old = fa or ''
    ws = [wba[q] for q in gn2q.get(str(gid), []) if q in wba]
    ws.sort(key=lambda w: (not w['fawiki'], not w['fa_label']))
    cand = ''; src = ''
    if ws:
        w = ws[0]
        if w['fawiki']: cand, src = nodis(w['fawiki']), 'fa.wikipedia title «%s»' % w['fawiki']
        elif w['fa_label']: cand, src = nodis(w['fa_label']), 'Wikidata fa label'
    bare = re.sub(TYPE, '', cand) if cand else ''
    if not bare: new = disp(old); src = 'unchanged (no Wikidata/fa.wikipedia name)' if not old else 'unchanged'; n['none' if not old else 'nowd'] += 1
    elif old and (letters(bare) == letters(old) or letters(cand) == letters(old)): new = disp(old); src = 'confirmed by ' + src; n['same'] += 1
    else: new = disp(bare); n['filled' if not old else 'changed'] += 1
    out2.append((code, en, old, new, src))
with open('admin1_fa.tsv', 'w', encoding='utf-8') as f:
    f.write('code\tname_en\told_fa\tnew_fa\tsource\n')
    for r in out2: f.write('\t'.join(r) + '\n')
print('admin1', dict(n))
