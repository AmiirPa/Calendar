import os as _os
NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
"""World cities (GeoNames cities500, CC-BY 4.0) minus Iran -> work/world_places.pkl

Persian names, in order of trust:
  1. GeoNames alternateNamesV2 'fa' marked preferred                      (src 'gn*')
  2. Wikidata Persian label of the item carrying this GeoNames id (P1566) (src 'wd')   tools/places/wd/wd_<CC>.tsv, CC0
  3. other GeoNames 'fa' alternate names                                    (src 'gn')
  4. transliteration (tools/places/latfa.py): learned word dictionary + per-language rules   (src 'tr', flag bit 2)
Every foreign place therefore has a Persian name; the app shows «فارسی | Latin».
Reports: docs/places_coverage.md, docs/places_translit.tsv (every transliterated name, for review).
"""
import pickle, collections, json, glob, re, os
from norm import fixFa, hasFa
import latfa

R = 'raw/'
DOC = NJ_ROOT + '/docs/'; os.makedirs(DOC, exist_ok=True)

def clean(lab):
    lab = fixFa(lab)
    lab = re.sub(r'\s*\([^)]*\)\s*', ' ', lab)
    lab = lab.split('،')[0].split('/')[0]
    lab = re.sub(r'[A-Za-z]', '', lab) if hasFa(lab) else lab
    lab = re.sub(r'\s+', ' ', lab).strip(' -–,.')
    return lab if hasFa(lab) else ''

gnpref = collections.defaultdict(list); gnoth = collections.defaultdict(list)
for l in open(R + 'alt_fa.txt', encoding='utf-8'):
    f = l.rstrip('\n').split('\t')
    if len(f) < 8 or not f[3]: continue
    if f[7] == '1' or (len(f) > 8 and f[8] == '1'): continue   # historic / colloquial
    n = clean(f[3])
    if not n: continue
    (gnpref if f[4] == '1' else gnoth)[int(f[1])].append((2 if f[5] == '1' else 1, n))   # short names last
wd = collections.defaultdict(list)
for fn in glob.glob('wd/wd_*.tsv'):
    for l in open(fn, encoding='utf-8'):
        if l.startswith('?'): continue
        p = l.rstrip('\n').split('\t')
        if len(p) < 2: continue
        try: gid = int(p[0].strip('"'))
        except ValueError: continue
        m = re.match(r'^"(.*)"@fa$', p[1])
        if not m: continue
        n = clean(m.group(1))
        if n and n not in wd[gid]: wd[gid].append(n)

def faNames(gid):
    """[(name, src)] best first"""
    out = []
    for _, n in sorted(gnpref.get(gid, [])): out.append((n, 'gn*'))
    for n in wd.get(gid, []): out.append((n, 'wd'))
    for _, n in sorted(gnoth.get(gid, [])): out.append((n, 'gn'))
    seen = set(); res = []
    for n, s in out:
        if n in seen: continue
        seen.add(n); res.append((n, s))
    return res

countries = {}
for l in open(R + 'countryInfo.txt', encoding='utf-8'):
    if l.startswith('#'): continue
    f = l.rstrip('\n').split('\t')
    countries[f[0]] = dict(iso=f[0], en=f[4], gid=int(f[16]) if f[16] else 0)
admin1 = {}
for l in open(R + 'admin1CodesASCII.txt', encoding='utf-8'):
    code, name, ascii_, gid = l.rstrip('\n').split('\t')
    admin1[code] = dict(en=name, ascii=ascii_, gid=int(gid), cc=code.split('.')[0])

KIND = {'PPLC': 'CAPITAL', 'PPLA': 'PROVINCE_CAPITAL', 'PPLA2': 'COUNTY_SEAT'}
rows = []
for l in open(R + 'cities500.txt', encoding='utf-8'):
    f = l.rstrip('\n').split('\t')
    if f[8] == 'IR': continue
    rows.append(f)

# learn the word dictionary from every real pair
D = latfa.Dict()
for f in rows:
    fn = faNames(int(f[0]))
    if fn: D.learn(f[2] or f[1], fn[0][0])
for a in admin1.values():
    fn = faNames(a['gid'])
    if fn: D.learn(a['ascii'] or a['en'], fn[0][0])

src = collections.Counter(); bycc = collections.defaultdict(lambda: collections.Counter())
trl = []
out = []
for f in rows:
    cc = f[8]; gid = int(f[0])
    elev = f[15]; dem = f[16]
    e = float(elev) if elev else (float(dem) if dem and dem != '-9999' else None)
    fn = faNames(gid)
    if fn:
        nameFa, s = fn[0]; alt = [n for n, _ in fn[1:]]; tr = False
    else:
        src_n = f[1] if re.search(r'[A-Za-z]', f[1]) else (f[2] or f[1])
        nameFa, learned = D.render(src_n, cc)
        if not nameFa: nameFa, learned = D.render(src_n, 'US')
        s = 'tr'; alt = []; tr = True
        trl.append((gid, cc, f[1], nameFa, learned))
    src[s] += 1; bycc[cc]['all'] += 1; bycc[cc][s] += 1
    a1 = (cc + '.' + f[10]) if (cc + '.' + f[10]) in admin1 else None
    out.append(dict(id=gid, nameFa=nameFa, nameEn=f[1], altFa=alt, altLat=[f[2]] if f[2] != f[1] else [],
                    lat=float(f[4]), lon=float(f[5]), ele=None if e is None else round(e), pop=int(f[14]) if f[14] else None,
                    kind=KIND.get(f[7], 'CITY'), admin1=a1, cc=cc, tz=f[17], approx=False, translit=tr))
for c in countries.values():
    fn = faNames(c['gid']); c['fa'] = fn[0][0] if fn else D.render(c['en'], c['iso'])[0]; c['translit'] = not fn
for code, a in admin1.items():
    fn = faNames(a['gid']); a['fa'] = fn[0][0] if fn else D.render(a['en'], a['cc'])[0]; a['translit'] = not fn

st = dict(world_places=len(out), persian_total=sum(1 for x in out if x['nameFa']),
          from_geonames_preferred=src['gn*'], from_wikidata=src['wd'], from_geonames_other=src['gn'], transliterated=src['tr'],
          countries=len(countries), countries_translit=sum(1 for c in countries.values() if c['translit']),
          admin1=len(admin1), admin1_translit=sum(1 for a in admin1.values() if a['translit']),
          wikidata_countries_fetched=len(glob.glob('wd/wd_*.tsv')), dictionary_words=sum(1 for w in D.v if D.get(w)))
MIN_POP = int(os.environ.get('MIN_POP', '0'))   # size: keep capitals / admin seats and places with population >= MIN_POP (shipped: 15000)
if MIN_POP > 0: out = [p for p in out if (p['pop'] or 0) >= MIN_POP or p['kind'] != 'CITY']
st['world_places_kept'] = len(out); st['min_pop'] = MIN_POP
pickle.dump(dict(places=out, countries=countries, admin1=admin1), open('work/world_places.pkl', 'wb'))
json.dump(st, open('work/world_stats.json', 'w'), indent=1, ensure_ascii=False)

with open(DOC + 'places_translit.tsv', 'w', encoding='utf-8') as w:
    w.write('geonames_id\tcountry\tname\tpersian_transliteration\twords_from_learned_dictionary\n')
    for r in sorted(trl, key=lambda r: (r[1], r[2])): w.write('\t'.join(map(str, r)) + '\n')
with open(DOC + 'places_coverage.md', 'w', encoding='utf-8') as w:
    w.write('# Places DB — Persian name coverage (foreign places)\n\n')
    w.write('Source rows: GeoNames cities500 (CC-BY 4.0), Iran excluded (Iran uses the national DB).\n\n')
    w.write('| metric | value |\n|---|---|\n')
    for k, v in st.items(): w.write('| %s | %s |\n' % (k, v))
    pct = lambda a: '%.1f %%' % (100.0 * a / max(1, len(out)))
    w.write('\nAll %d foreign places have a Persian display name (100 %%): real exonyms %d (%s), transliterated %d (%s).\n'
            % (len(out), len(out) - src['tr'], pct(len(out) - src['tr']), src['tr'], pct(src['tr'])))
    w.write('Transliterated names are flagged in the DB (flag bit 2) and the app labels them «آوانگاری». Full list: docs/places_translit.tsv\n\n')
    w.write('## Per country (places · real Persian · transliterated)\n\n| cc | places | real | translit |\n|---|---|---|---|\n')
    for cc, c in sorted(bycc.items(), key=lambda x: -x[1]['all']):
        w.write('| %s | %d | %d | %d |\n' % (cc, c['all'], c['all'] - c['tr'], c['tr']))
print(st)
