#!/usr/bin/env python3
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
"""v12.0.13 #62 — settlements missing from ir.bin -> additions_ir.tsv (consumed by apply_ir.py).
A. SCI 1404 cities/abadis (Statistical Centre of Iran divisions file 1404, via Hameds/IranCountryDivisions) that no ir.bin record
   represents (the v11 build dropped 28,630 that were uninhabited in census 1395 AND matched no map point).
   Name = official SCI name (+ display normalization, «اباد»->«آباد»); county = SCI hierarchy (exact admin membership).
   Position: the Wikidata/fa.wikipedia item with the same census statistical code within 40 km of located siblings
   (flag 0, source wikidata); otherwise median of located siblings in the same dehestan/bakhsh (flag 1 = approximate; never
   used for GPS nearest-place).  Population: census 1395 (0 = uninhabited in 1395) or -1 unknown.
   Excluded (not settlements; listed in additions_ir_excluded.tsv): companies, factories, stations, mines, military, farms of
   livestock/poultry etc. (name begins with شرکت/کارخانه/ایستگاه/معدن/…).
B. OSM place=city/town/village/hamlet/isolated_dwelling points (Geofabrik iran-latest, ODbL) with a Persian name that have no
   ir.bin record with the same name key/skeleton within 3 km. County = the OSM county polygon containing the point, mapped to the
   ir.bin county that the majority of located records inside that polygon use; unknown (0xFFFF -> province only) when none."""
import sys, os, csv, re, pickle, math, collections, statistics, json
os.chdir(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, '.')
from njpl_rw import Njpl
from fanorm import disp, fix_abad, faKey, skelFa
from shapely import wkb as swkb, STRtree
from shapely.geometry import Point
N = NJ_ROOT
ir = Njpl(N + '/assets/places/ir.bin')
pk = pickle.load(open(N + '/tools/places/work/ir_places.pkl', 'rb'))
prov, county = pk['prov'], pk['county']
order = [('p', i) for i, p in sorted(prov.items(), key=lambda x: x[1]['code'])] + \
        [('c', i) for i, c in sorted(county.items(), key=lambda x: (prov[x[1]['prov']]['code'], x[1]['code']))]
ADM = {k: j for j, k in enumerate(order)}
P = {p['id']: p for p in pk['places']}
present = set(P[r['id']]['sci'] for r in ir.recs if r['id'] in P and P[r['id']].get('sci'))
def km(a, b, c, d):
    x = math.radians(d - b) * math.cos(math.radians((a + c) / 2)); y = math.radians(c - a); return 6371 * math.hypot(x, y)
rows = list(csv.DictReader(open(N + '/tools/places/raw/icd/data/1404/iran.csv', encoding='utf-8-sig')))
byid = {r['Id']: r for r in rows}
# census 1395 population by (province code, abadi code)
pop95 = {}
for l in open(N + '/tools/places/work/cn95.tsv', encoding='utf-8'):
    f = l.rstrip('\n').split('\t')
    if f[5] != '5': pop95[(f[0], f[4].lstrip('0'))] = (int(f[10]), faKey(f[8]))
# located siblings
sibR = collections.defaultdict(list); sibD = collections.defaultdict(list); sibC = collections.defaultdict(list)
for r in ir.recs:
    p = P.get(r['id'])
    if not p or not p.get('sci') or r['flags'] & 1: continue
    s = byid.get(str(p['sci']))
    if not s: continue
    if s['DivisionType'] == '6': sibR[s['ParentCountryDivisionId']].append((r['lat'] / 1e6, r['lon'] / 1e6))
WD = collections.defaultdict(list)
for l in open('work_wd_ir.tsv', encoding='utf-8').read().split('\n')[1:]:
    c = l.split('\t')
    if len(c) > 9 and c[9]:
        try: WD[c[9].lstrip('0')].append((float(c[1]), float(c[2]), c[0], disp(c[6] or c[7] or c[5])))
        except ValueError: pass
EXCL = re.compile(r'^(شرکت|کارخانه|کارخانجات|ایستگاه|پاسگاه|معدن|معادن|پمپ بنزین|جایگاه|مجتمع صنعتی|مجتمع|کارگاه|دامداری|مرغداری|گاوداری|گوسفنداری|پادگان|پایگاه|اداره|شیلات|سد |تلمبه|تصفیه|نیروگاه|پالایشگاه|انبار|آسایشگاه|اردوگاه|زندان|کشت و صنعت|شهرک صنعتی|ناحیه صنعتی|منطقه صنعتی|پرورش|کوره|آجرپزی|کشتارگاه|سیلو|پست |قرارگاه|بیمارستان|دانشگاه|فرودگاه|راه آهن|گمرک|پاسگاه|مرکز|کمپ|تاسیسات|پروژه|واحد|سردخانه|کارواش|رستوران|هتل|متل|مسجد|امامزاده|زیارتگاه|بقعه|حسینیه|قهوه خانه)')
def sciChain(s):
    t = s['DivisionType']; par = s['ParentCountryDivisionId']
    if t == '6':
        rural = par; d = byid[par]['ParentCountryDivisionId']
    else: rural = None; d = par
    c = byid[d]['ParentCountryDivisionId']; p = byid[c]['ParentCountryDivisionId']
    return rural, d, c, p
add = []; excl = []; cA = collections.Counter(sci_osm_position=0, osm_outside_iran_skipped=0, osm_added_county_unknown=0)
sibD = collections.defaultdict(list); sibC = collections.defaultdict(list)
for r in ir.recs:
    p = P.get(r['id'])
    if p and p.get('sci') and not r['flags'] & 1:
        s = byid.get(str(p['sci']))
        if s:
            ru, d, c, pv = sciChain(s); sibD[d].append((r['lat'] / 1e6, r['lon'] / 1e6)); sibC[c].append((r['lat'] / 1e6, r['lon'] / 1e6))
for s in rows:
    if s['DivisionType'] not in ('5', '6'): continue
    if s['DivisionType'] == '5' and (re.search(r'[0-9۰-۹_]', s['Name']) or disp(s['Name']) == 'مشهد ثامن'): continue
    sid = int(s['Id'])
    if sid in present: continue
    nm = fix_abad(disp(s['Name']))
    ru, d, c, pv = sciChain(s)
    if EXCL.search(nm): excl.append((sid, nm, 'not a settlement (name class)')); cA['excluded'] += 1; continue
    pcode = byid[pv]['Code']
    pp = pop95.get((pcode, s['Code'].lstrip('0')))
    pop = pp[0] if pp else -1
    sib = sibR.get(ru) or sibD.get(d) or sibC.get(c)
    if not sib: excl.append((sid, nm, 'no located sibling to anchor a position')); cA['no_anchor'] += 1; continue
    la = statistics.median(x[0] for x in sib); lo = statistics.median(x[1] for x in sib)
    pos = None
    for (wl, wo, q, wn) in WD.get(s['Code'].lstrip('0'), ()):
        if km(la, lo, wl, wo) < 40 and (faKey(wn) == faKey(nm) or skelFa(wn) == skelFa(nm)): pos = (wl, wo, 'Wikidata ' + q + ' (census code ' + s['Code'] + ')'); break
    adm = ADM.get(('c', c), ADM.get(('p', pv)))
    kind = 3 if s['DivisionType'] == '5' else (5 if nm.startswith('مزرعه') else 4)
    if pos: flags = 0; lat, lon, src = pos; cA['sci_wikidata_position'] += 1
    else: flags = 1; lat, lon = la, lo; src = 'approximate: median of %d located siblings' % len(sib); cA['sci_approx_position'] += 1
    add.append(dict(id=30 * 10**10 + sid, name_fa=nm, alt_fa='|'.join(x for x in {disp(s['Name'])} if x != nm), name_en='',
                    lat='%.5f' % lat, lon='%.5f' % lon, pop=pop, ele='', adm=adm, kind=kind, flags=flags,
                    source='SCI 1404 id %d code %s; position %s' % (sid, s['Code'], src)))
# B. OSM
keys = collections.defaultdict(list)
for r in ir.recs:
    keys[(int(r['lat'] / 5e4), int(r['lon'] / 5e4))].append(r)
def has_near(lat, lon, fk, sk):
    for i in (-1, 0, 1):
        for j in (-1, 0, 1):
            for r in keys.get((int(lat * 20) + i, int(lon * 20) + j), ()):
                if km(lat, lon, r['lat'] / 1e6, r['lon'] / 1e6) < 3 and (faKey(r['fa']) == fk or skelFa(r['fa']) == sk or
                        (fk and any(k == fk.encode() for k in ()))): return True
    return False
admin = pickle.load(open(N + '/tools/places/work/osm_admin.pkl', 'rb'))
cty = [a for a in admin if a['level'] == 5]
for a in cty: a['g'] = swkb.loads(a['wkb'])
tree = STRtree([a['g'] for a in cty])
votes = collections.defaultdict(collections.Counter)
import numpy as np
from shapely import points as spoints
loc = [r for r in ir.recs if not r['flags'] & 1 and r['adm'] != 0xFFFF and ir.adm[r['adm']]['lev'] == 2]
pi, ti = tree.query(spoints([(r['lon'] / 1e6, r['lat'] / 1e6) for r in loc]), predicate='intersects')
for i, t in zip(pi, ti): votes[t][loc[i]['adm']] += 1
osmadd = 0
for l in open(N + '/tools/places/work/osm_places.tsv', encoding='utf-8'):
    f = l.rstrip('\n').split('\t')
    if f[4] not in ('city', 'town', 'village', 'hamlet', 'isolated_dwelling'): continue
    oid = (10 if f[0] == 'n' else 20) * 10**10 + int(f[1])
    if any(r for r in ()): pass
    nm = disp(f[6]) if re.search('[\u0600-\u06ff]', f[6]) else (disp(f[5]) if re.search('[\u0600-\u06ff]', f[5]) else '')
    if not nm or re.search('[A-Za-z]', nm): continue
    lat, lon = float(f[2]), float(f[3])
    alts = [disp(x) for x in (f[5], f[13], f[14]) if x and re.search('[\u0600-\u06ff]', x) and disp(x) != nm]
    if has_near(lat, lon, faKey(nm), skelFa(nm)) or any(has_near(lat, lon, faKey(a), skelFa(a)) for a in alts): continue
    ts = tree.query(Point(lon, lat), predicate='intersects')
    adm = 0xFFFF
    for t in ts:
        if votes[t]: adm = votes[t].most_common(1)[0][0]; break
    nopoly = adm == 0xFFFF                          # outside every OSM county polygon (e.g. Bushehr county has none in the extract)
    kind = {'city': 3, 'town': 3, 'village': 4, 'hamlet': 5, 'isolated_dwelling': 5}[f[4]]
    try: pop = int(float(f[9].replace(',', ''))) if f[9] else -1
    except ValueError: pop = -1
    add.append(dict(id=oid, name_fa=nm, alt_fa='|'.join(alts), name_en=f[7] or '', lat='%.6f' % lat, lon='%.6f' % lon, pop=pop, ele='',
                    adm=adm, kind=kind, flags=0, source='OSM %s %s place=%s' % ('node' if f[0] == 'n' else 'way', f[1], f[4]), nopoly=nopoly))
    osmadd += 1
cA['osm_added'] = osmadd
# C. reconcile: an OSM point (B) with the same name (faKey, else skeleton) as an approximately placed SCI entry of the same county
#    (a new one from A, or an existing ir.bin record with flag 1) and unique on both sides gives that entry its OSM position.
osmB = [a for a in add if not str(a['id']).startswith('3')]
apxA = [a for a in add if a['flags'] == 1]
apxE = [r for r in ir.recs if r['flags'] & 1]
def idx(items, key):
    d = collections.defaultdict(list)
    for it in items: d[key(it)].append(it)
    return d
pos_upd = []; used = set()
for kf in (lambda n: faKey(n), lambda n: skelFa(n)):
    ob = idx([o for o in osmB if o['id'] not in used], lambda o: (o['adm'], kf(o['name_fa'])))
    targets = [('A', a, a['adm'], a['name_fa']) for a in apxA if a['flags'] == 1] + [('E', r, r['adm'], r['fa']) for r in apxE if r['id'] not in {u[0] for u in pos_upd}]
    tk = collections.Counter((t[2], kf(t[3])) for t in targets)
    for kind_, t, adm, nm in targets:
        k = (adm, kf(nm)); os_ = [o for o in ob.get(k, ()) if o['id'] not in used]
        if len(os_) != 1 or tk[k] != 1: continue
        o = os_[0]; used.add(o['id'])
        if kind_ == 'A':
            t['lat'], t['lon'], t['flags'] = o['lat'], o['lon'], 0
            t['source'] = t['source'].split('; position')[0] + '; position ' + o['source']
            if o['name_fa'] != t['name_fa']: t['alt_fa'] = '|'.join(x for x in [t['alt_fa'], o['name_fa']] if x)
            cA['sci_osm_position'] += 1; cA['sci_approx_position'] -= 1
        else:
            pos_upd.append((t['id'], t['fa'], o['lat'], o['lon'], o['source'], o['name_fa']))
# C2. OSM points outside every county polygon: match an approximately placed SCI entry by name within 80 km (unique both ways)
np_ = [o for o in osmB if o.get('nopoly') and o['id'] not in used]
done_e = {u[0] for u in pos_upd}
for o in np_:
    fk = faKey(o['name_fa']); la, lo = float(o['lat']), float(o['lon'])
    ts = [('A', a) for a in apxA if a['flags'] == 1 and faKey(a['name_fa']) == fk and km(la, lo, float(a['lat']), float(a['lon'])) < 80] + \
         [('E', r) for r in apxE if r['id'] not in done_e and faKey(r['fa']) == fk and km(la, lo, r['lat'] / 1e6, r['lon'] / 1e6) < 80]
    if len(ts) != 1: continue
    k_, t = ts[0]; used.add(o['id'])
    if k_ == 'A':
        t['lat'], t['lon'], t['flags'] = o['lat'], o['lon'], 0
        t['source'] = t['source'].split('; position')[0] + '; position ' + o['source']; cA['sci_osm_position'] += 1; cA['sci_approx_position'] -= 1
    else:
        pos_upd.append((t['id'], t['fa'], o['lat'], o['lon'], o['source'], o['name_fa'])); done_e.add(t['id'])
# remaining no-polygon OSM points: keep only when a located ir.bin record lies within 25 km (inside Iran); county unknown
locr = [r for r in ir.recs if not r['flags'] & 1]
lg = collections.defaultdict(list)
for r in locr: lg[(int(r['lat'] / 2e5), int(r['lon'] / 2e5))].append(r)
def nearrec(la, lo):
    for i in (-1, 0, 1):
        for j in (-1, 0, 1):
            for r in lg.get((int(la * 5) + i, int(lo * 5) + j), ()):
                if km(la, lo, r['lat'] / 1e6, r['lon'] / 1e6) < 25: return True
    return False
for o in osmB:
    if o.get('nopoly') and o['id'] not in used and not nearrec(float(o['lat']), float(o['lon'])): used.add(o['id']); cA['osm_outside_iran_skipped'] += 1
    elif o.get('nopoly') and o['id'] not in used: cA['osm_added_county_unknown'] += 1
add = [a for a in add if a['id'] not in used]
cA['osm_added'] = sum(1 for a in add if not str(a['id']).startswith('3'))
cA['existing_approx_upgraded_to_osm_position'] = len(pos_upd)
with open('positions_ir.tsv', 'w', encoding='utf-8') as fo:
    fo.write('id	name_fa	lat	lon	source	osm_name\n')
    for u in pos_upd: fo.write('\t'.join(map(str, u)) + '\n')
ids = set(r['id'] for r in ir.recs)
add = [a for a in add if a['id'] not in ids]
cols = ['id', 'name_fa', 'alt_fa', 'name_en', 'lat', 'lon', 'pop', 'ele', 'adm', 'kind', 'flags', 'source']
with open('additions_ir.tsv', 'w', encoding='utf-8') as fo:
    fo.write('\t'.join(cols) + '\n')
    for a in add: fo.write('\t'.join(str(a[c]).replace('\t', ' ') for c in cols) + '\n')
with open('additions_ir_excluded.tsv', 'w', encoding='utf-8') as fo:
    fo.write('sci_id\tname\treason\n')
    for e in excl: fo.write('\t'.join(map(str, e)) + '\n')
cA['total_added'] = len(add)
json.dump(dict(cA), open('additions_ir_stats.json', 'w'), indent=1, ensure_ascii=False); print(dict(cA))
