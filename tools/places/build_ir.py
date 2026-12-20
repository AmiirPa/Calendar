"""Build the merged Iran place list -> work/ir_places.pkl (+ stats in work/ir_stats.json)

Sources
  SCI  : Statistical Centre of Iran geographic file 1404 (via github.com/Hameds/IranCountryDivisions, MIT) - official
         names + hierarchy of all 31 provinces / 484 counties / 1481 cities / 99317 abadis (no coordinates)
  CN95 : Census 1395 abadi population files (amar.org.ir via web.archive.org)
  OSM  : Geofabrik iran-latest.osm.pbf  (place nodes/ways + admin boundary polygons)       (ODbL)
  GN   : GeoNames IR.txt feature class P + IR alternate names (fa)                         (CC-BY 4.0)
Coordinates come from OSM (preferred) or GeoNames. SCI entries with no located match get the median position of
located siblings in the same dehestan (flag APPROX).
"""
import re, csv, pickle, math, collections, json, statistics, sys
import numpy as np
from shapely import wkb as swkb, STRtree, points as spoints
from shapely.geometry import Point
from norm import faKey, fixFa, skelFa, skelLat, latKey, hasFa, translit, faNorm

R = 'raw/'
st = collections.OrderedDict()

def km(lat1, lon1, lat2, lon2):
    x = math.radians(lon2 - lon1) * math.cos(math.radians((lat1 + lat2) / 2)); y = math.radians(lat2 - lat1)
    return 6371 * math.hypot(x, y)

# ---------------- SCI hierarchy ----------------
rows = list(csv.DictReader(open(R + 'icd/data/1404/iran.csv', encoding='utf-8-sig')))
byid = {r['Id']: r for r in rows}
prov, county, district, rural = {}, {}, {}, {}
sci = []   # cities + villages
for r in rows:
    t = r['DivisionType']; i = r['Id']; nm = fixFa(r['Name']); par = r['ParentCountryDivisionId']
    if t == '1': prov[i] = dict(code=r['Code'], name=nm)
    elif t == '2': county[i] = dict(code=r['Code'], name=nm, prov=par)
    elif t == '3': district[i] = dict(name=nm, county=par)
    elif t == '4': rural[i] = dict(name=nm, district=par)
for r in rows:
    t = r['DivisionType']
    if t == '5' and (re.search(r'[0-9۰-۹_]', r['Name']) or fixFa(r['Name']) == 'مشهد ثامن'):
        continue   # municipal zones of big cities (سبزوار1, یزد_منطقه تاریخی ...), not separate settlements
    if t in ('5', '6'):
        par = r['ParentCountryDivisionId']
        if t == '6': d = rural[par]['district']; ru = par
        else: d = par; ru = None
        c = district[d]['county']; p = county[c]['prov']
        sci.append(dict(sid=int(r['Id']), code=r['Code'], name=fixFa(r['Name']), city=(t == '5'), rural=ru, district=d,
                        county=c, prov=p))
st['sci_provinces'] = len(prov); st['sci_counties'] = len(county); st['sci_cities'] = sum(e['city'] for e in sci)
st['sci_villages'] = sum(not e['city'] for e in sci)

# ---------------- census 1395 population ----------------
popByCode = {}; popByName = collections.defaultdict(list); cityPop = {}
for l in open('work/cn95.tsv', encoding='utf-8'):
    pc, cc, bc, dc, ac, rec, cname, dname, name, hh, pop = l.rstrip('\n').split('\t')
    pop = int(pop)
    if rec == '5':
        k = (pc, faKey(name)); cityPop[k] = max(cityPop.get(k, -1), pop)
    else:
        popByCode[(pc, ac)] = (pop, faKey(name))
        popByName[(pc, faKey(cname), faKey(name))].append(pop)
provCode = {i: p['code'] for i, p in prov.items()}
npop = 0
for e in sci:
    pc = provCode[e['prov']]; pop = None
    if e['city']:
        pop = cityPop.get((pc, faKey(e['name'])))
    else:
        v = popByCode.get((pc, e['code']))
        if v and v[1] == faKey(e['name']): pop = v[0]
        else:
            l = popByName.get((pc, faKey(county[e['county']]['name']), faKey(e['name'])))
            if l and len(l) == 1: pop = l[0]
            elif v: pop = v[0]   # same statistical code, spelling changed
    e['pop'] = pop
    if pop is not None: npop += 1
st['sci_with_census_pop'] = npop

# ---------------- OSM admin polygons ----------------
admin = pickle.load(open('work/osm_admin.pkl', 'rb'))
for a in admin: a['geom'] = swkb.loads(a['wkb'])
oprov = [a for a in admin if a['level'] == 4 and a['iso'].startswith('IR-')]
code2prov = {p['code']: i for i, p in prov.items()}
for a in oprov: a['sci'] = code2prov.get(a['iso'][3:])
provTree = STRtree([a['geom'] for a in oprov])

def stripPrefix(n, pfx):
    n = fixFa(n)
    for p in pfx:
        if n.startswith(p + ' '): return n[len(p) + 1:]
    return n

def provOf(pt):
    for j in provTree.query(pt, predicate='intersects'): return oprov[j]['sci']
    return None

ocounty = [a for a in admin if a['level'] == 5]
sciCountyByProvKey = collections.defaultdict(list)
for i, c in county.items(): sciCountyByProvKey[(c['prov'], faKey(c['name']))].append(i); sciCountyByProvKey[(None, faKey(c['name']))].append(i)
matchedC = 0; ocounty2 = []
for a in ocounty:
    nm = stripPrefix(stripPrefix(a['name_fa'] or a['name'], ['شهرستان']), ['ویژه'])
    rp = a['geom'].representative_point(); pv = provOf(rp)
    cand = sciCountyByProvKey.get((pv, faKey(nm))) or sciCountyByProvKey.get((None, faKey(nm)))
    if not cand:  # skeleton fallback inside province
        sk = skelFa(nm)
        cand = [i for i, c in county.items() if (pv is None or c['prov'] == pv) and skelFa(c['name']) == sk]
    if cand and len(cand) == 1:
        a['sci'] = cand[0]; matchedC += 1; ocounty2.append(a)
    elif cand:
        # pick the one whose province contains it
        a['sci'] = cand[0]; matchedC += 1; ocounty2.append(a)
    else:
        a['sci'] = None; a['prov'] = pv; ocounty2.append(a)
        print('unmatched OSM county', nm, file=sys.stderr)
st['osm_counties'] = len(ocounty); st['osm_counties_matched_sci'] = matchedC
countyTree = STRtree([a['geom'] for a in ocounty2])
odeh = [a for a in admin if a['level'] in (6, 7)]
dehTree = STRtree([a['geom'] for a in odeh])

# ---------------- points ----------------
pts = []   # dict(src, id, lat, lon, faNames[], latNames[], place, pop, ele, gnfcode)
for l in open('work/osm_places.tsv', encoding='utf-8'):
    f = l.rstrip('\n').split('\t')
    kind, oid, lat, lon, place, name, nfa, nen, intn, pop, ele, cap, al, old, alt = f
    fa = []; la = []
    for n in (nfa, name, old, alt):
        for part in n.split(';'):
            part = part.strip()
            if not part: continue
            if hasFa(part): fa.append(fixFa(part))
            elif n is name and part: la.append(part)
    for n in (nen, intn):
        if n.strip(): la.append(n.strip())
    try: pop = int(float(pop.replace(',', ''))) if pop else None
    except: pop = None
    try: ele = float(ele.split()[0].replace(',', '.')) if ele else None
    except: ele = None
    if not fa and not la: continue
    pts.append(dict(src='osm', id=(10 if kind == 'n' else 20) * 10**10 + int(oid), lat=float(lat), lon=float(lon), fa=list(dict.fromkeys(fa)),
                    la=list(dict.fromkeys(la)), place=place, pop=pop, ele=ele, cap=cap))
nosm = len(pts)
gnFa = collections.defaultdict(list)
for l in open(R + 'altIR/IR.txt', encoding='utf-8'):
    f = l.rstrip('\n').split('\t')
    if f[2] == 'fa' and f[3]:
        gnFa[int(f[1])].append((f[4] == '1', fixFa(f[3])))
gnDem = []   # all IR features for elevation lookup
SKIP = {'PPLQ', 'PPLH', 'PPLW', 'PPLX', 'PPLCH'}
gnAdm = {}
for l in open(R + 'IR.txt', encoding='utf-8'):
    f = l.rstrip('\n').split('\t')
    lat, lon = float(f[4]), float(f[5])
    elev = f[15]; dem = f[16]
    e = float(elev) if elev else (float(dem) if dem and dem != '-9999' else None)
    if e is not None: gnDem.append((lat, lon, e))
    if f[6] != 'P' or f[7] in SKIP: continue
    gid = int(f[0])
    fa = [n for _, n in sorted(gnFa.get(gid, []), key=lambda x: not x[0])]
    la = [f[2]] + ([f[1]] if f[1] != f[2] else [])
    lalt = []
    for n in f[3].split(','):
        n = n.strip()
        if n and not hasFa(n) and any(ch.isalpha() for ch in n) and latKey(n) not in {latKey(x) for x in la + lalt}: lalt.append(n)
    pts.append(dict(src='gn', id=gid, lat=lat, lon=lon, fa=list(dict.fromkeys(fa)), la=la, lalt=lalt[:8], place=f[7],
                    pop=int(f[14]) if f[14] and f[14] != '0' else None, ele=e, cap='', a1=f[10]))
st['osm_points'] = nosm; st['gn_points'] = len(pts) - nosm

P = spoints([(p['lon'], p['lat']) for p in pts])
inp, idx = countyTree.query(P, predicate='intersects')
cnt = {}
for i, j in zip(inp, idx):
    if i not in cnt: cnt[i] = j
outside = 0
for i, p in enumerate(pts):
    j = cnt.get(i)
    if j is None:
        # nearest county polygon within ~5 km (border / coastline points)
        j = countyTree.nearest(P[i])
        if ocounty2[j]['geom'].distance(P[i]) > 0.05: p['county'] = None; p['prov'] = provOf(P[i]); outside += 1; continue
    a = ocounty2[j]
    p['county'] = a['sci']; p['prov'] = county[a['sci']]['prov'] if a['sci'] else a.get('prov')
inp, idx = dehTree.query(P, predicate='intersects')
for i, j in zip(inp, idx):
    if odeh[j]['level'] == 7: pts[i].setdefault('deh', set()).add(faKey(stripPrefix(odeh[j]['name_fa'] or odeh[j]['name'], ['دهستان', 'شهر'])))
    else: pts[i].setdefault('bakh', set()).add(faKey(stripPrefix(odeh[j]['name_fa'] or odeh[j]['name'], ['بخش'])))
pts = [p for p in pts if p['county'] is not None or p['prov'] is not None]
st['points_outside_iran_dropped'] = outside
for p in pts:
    fparts = set(p['fa'])
    for n in p['fa']: fparts.update(x for x in re.split(r'[/()\-،,]', n) if x.strip())
    p['fk'] = set(faKey(n) for n in fparts)
    p['sk'] = set(skelFa(n) for n in fparts) | set(skelLat(n) for n in p['la'])
    p['fk'].discard(''); p['sk'].discard('')

# ---------------- dedupe OSM vs GN ----------------
def grid(items, cell=0.1):
    g = collections.defaultdict(list)
    for it in items: g[(int(it['lat'] / cell), int(it['lon'] / cell))].append(it)
    return g
osm = [p for p in pts if p['src'] == 'osm']; gn = [p for p in pts if p['src'] == 'gn']
og = grid(osm)
pairs = []
for g in gn:
    ci, cj = int(g['lat'] / 0.1), int(g['lon'] / 0.1)
    for di in (-1, 0, 1):
        for dj in (-1, 0, 1):
            for o in og.get((ci + di, cj + dj), ()):
                d = km(g['lat'], g['lon'], o['lat'], o['lon'])
                if d > 6: continue
                if g['fk'] & o['fk']: pairs.append((d, 0, id(g), g, o))
                elif d < 4 and g['sk'] & o['sk']: pairs.append((d + 0.5, 1, id(g), g, o))
pairs.sort(key=lambda x: x[0])
used = set(); clusters = []
for d, how, _, g, o in pairs:
    if id(g) in used or id(o) in used: continue
    used.add(id(g)); used.add(id(o)); clusters.append(dict(o=o, g=g))
st['osm_gn_merged'] = len(clusters)
for p in pts:
    if id(p) not in used: clusters.append(dict(o=p if p['src'] == 'osm' else None, g=p if p['src'] == 'gn' else None))
for c in clusters:
    o, g = c['o'], c['g']; b = o or g
    c['lat'], c['lon'] = b['lat'], b['lon']
    c['county'] = b['county'] if b['county'] else (g or {}).get('county')
    c['prov'] = b['prov']
    c['fk'] = (o['fk'] if o else set()) | (g['fk'] if g else set())
    c['sk'] = (o['sk'] if o else set()) | (g['sk'] if g else set())
    c['deh'] = (o or {}).get('deh', set()) | (g or {}).get('deh', set())
    c['bakh'] = (o or {}).get('bakh', set()) | (g or {}).get('bakh', set())
    c['sci'] = None
    rank = {'city': 0, 'town': 1, 'village': 2, 'hamlet': 3, 'isolated_dwelling': 4, 'farm': 4, 'locality': 5}
    c['rank'] = rank.get(o['place'], 6) if o else 7

# ---------------- match clusters to SCI ----------------
sciByCounty = collections.defaultdict(list)
for e in sci:
    parts = [x for x in re.split(r'[/()\-،,]', e['name']) if faKey(x)]
    e['fk'] = faKey(e['name']); e['sk'] = skelFa(e['name']); e['cl'] = None
    e['fks'] = {faKey(x) for x in parts} | {e['fk']}; e['sks'] = {skelFa(x) for x in parts} | {e['sk']}
    e['fks'].discard(''); e['sks'].discard('')
    e['dehk'] = faKey(rural[e['rural']]['name']) if e['rural'] else None
    e['bakhk'] = faKey(district[e['district']]['name'])
    sciByCounty[e['county']].append(e)
clByCounty = collections.defaultdict(list)
for c in clusters: clByCounty[c['county']].append(c)

def score(c, e):
    s = 0
    if e['dehk'] and e['dehk'] in c['deh']: s += 4
    if e['bakhk'] in c['bakh']: s += 2
    if e['city'] and c['rank'] <= 1: s += 3
    if e['city'] and c['g'] and c['g']['place'].startswith('PPLA'): s += 3
    return s - c['rank'] * 0.1

def matchRound(keyname, cands_fn):
    n = 0
    for cty, ents in sciByCounty.items():
        idx = collections.defaultdict(list)
        for e in ents:
            if e['cl'] is None:
                for k in e[keyname + 's']: idx[k].append(e)
        prs = []
        for c in cands_fn(cty):
            if c['sci'] is not None: continue
            keys = c['fk'] if keyname == 'fk' else c['sk']
            for k in keys:
                for e in idx.get(k, ()): prs.append((-score(c, e), id(c), id(e), c, e))
        prs.sort(key=lambda x: x[:3])
        for _, _, _, c, e in prs:
            if c['sci'] is not None or e['cl'] is not None: continue
            c['sci'] = e; e['cl'] = c; n += 1
    return n
polyCounties = set(a['sci'] for a in ocounty2 if a['sci'])
clByProv = collections.defaultdict(list)
for c in clusters: clByProv[c['prov']].append(c)
def cands(cty):
    # SCI counties with no OSM polygon (new counties, broken relations): search the whole province
    return clByCounty.get(cty, ()) if cty in polyCounties else clByProv.get(county[cty]['prov'], ())
st['sci_counties_without_osm_polygon'] = [county[c]['name'] for c in county if c not in polyCounties]
st['match_exact_name_in_county'] = matchRound('fk', cands)
st['match_skeleton_in_county'] = matchRound('sk', cands)
# round 3: cross-county (polygon / boundary changes): unmatched SCI near located siblings
sib = collections.defaultdict(list)
for e in sci:
    if e['cl']: sib[e['rural'] or e['district']].append((e['cl']['lat'], e['cl']['lon']))
cg = grid([c for c in clusters if c['sci'] is None], 0.2)
n3 = 0
for keyname in ('fk', 'sk'):
    for e in sci:
        if e['cl'] is not None: continue
        s = sib.get(e['rural'] or e['district'])
        if not s: continue
        la = statistics.median(x[0] for x in s); lo = statistics.median(x[1] for x in s)
        best = None
        for di in (-1, 0, 1):
            for dj in (-1, 0, 1):
                for c in cg.get((int(la / 0.2) + di, int(lo / 0.2) + dj), ()):
                    if c['sci'] is not None: continue
                    if e[keyname + 's'] & (c['fk'] if keyname == 'fk' else c['sk']):
                        d = km(la, lo, c['lat'], c['lon'])
                        if d < 25 and (best is None or d < best[0]): best = (d, c)
        if best: best[1]['sci'] = e; e['cl'] = best[1]; n3 += 1
st['match_cross_county_near_siblings'] = n3

# round 4: skeleton edit distance <= 1 (len>=4) inside county, unique candidate both ways
def ed1(a, b):
    if a == b: return True
    la, lb = len(a), len(b)
    if abs(la - lb) > 1: return False
    if la == lb:
        diff = [i for i in range(la) if a[i] != b[i]]
        return len(diff) == 1 or (len(diff) == 2 and diff[1] == diff[0] + 1 and a[diff[0]] == b[diff[1]] and a[diff[1]] == b[diff[0]])
    if la > lb: a, b = b, a
    for i in range(len(b)):
        if b[:i] + b[i + 1:] == a: return True
    return False
n4 = 0
for cty, ents in sciByCounty.items():
    cl = [c for c in clByCounty.get(cty, ()) if c['sci'] is None and c['sk']]
    if not cl: continue
    byLen = collections.defaultdict(list)
    for c in cl:
        for k in c['sk']:
            if len(k) >= 4: byLen[len(k)].append((k, c))
    cand = collections.defaultdict(set)
    for e in ents:
        if e['cl'] is not None: continue
        for k in e['sks']:
            if len(k) < 4: continue
            for L in (len(k) - 1, len(k), len(k) + 1):
                for kk, c in byLen.get(L, ()):
                    if ed1(k, kk): cand[id(e)].add(id(c))
    inv = collections.defaultdict(set)
    for ei, cs in cand.items():
        for ci in cs: inv[ci].add(ei)
    emap = {id(e): e for e in ents}; cmap = {id(c): c for c in cl}
    for ei, cs in cand.items():
        if len(cs) == 1:
            ci = next(iter(cs))
            if len(inv[ci]) == 1 and cmap[ci]['sci'] is None:
                cmap[ci]['sci'] = emap[ei]; emap[ei]['cl'] = cmap[ci]; n4 += 1
st['match_fuzzy_skeleton_in_county'] = n4
# round 5 (cities only): unmatched cluster within 30 km of the district's located siblings whose name contains the
# city name as a token sequence or is 1 edit away
dsib0 = collections.defaultdict(list)
for e in sci:
    if e['cl']: dsib0[e['district']].append((e['cl']['lat'], e['cl']['lon']))
free = [c for c in clusters if c['sci'] is None]
n5 = 0
for e in sci:
    if not e['city'] or e['cl'] is not None: continue
    s = dsib0.get(e['district'])
    if not s: continue
    la = statistics.median(x[0] for x in s); lo = statistics.median(x[1] for x in s)
    best = None
    for c in free:
        if c['sci'] is not None or abs(c['lat'] - la) > 0.3 or abs(c['lon'] - lo) > 0.35: continue
        ok = any(ed1(k, e['sk']) for k in c['sk'] if len(e['sk']) >= 3) or any(k.startswith(e['fk']) or e['fk'] in k for k in c['fk'] if len(e['fk']) >= 3)
        if ok:
            d = km(la, lo, c['lat'], c['lon']) + c['rank']
            if d < 30 and (best is None or d < best[0]): best = (d, c)
    if best: best[1]['sci'] = e; e['cl'] = best[1]; n5 += 1
st['match_city_near_district'] = n5

# duplicates: unmatched cluster with same key within 2 km of a matched one -> drop
mg = grid([c for c in clusters if c['sci'] is not None], 0.05)
dup = 0
for c in clusters:
    if c['sci'] is not None: continue
    ci, cj = int(c['lat'] / 0.05), int(c['lon'] / 0.05)
    for di in (-1, 0, 1):
        for dj in (-1, 0, 1):
            for m in mg.get((ci + di, cj + dj), ()):
                if (c['fk'] & m['fk'] or c['sk'] & m['sk']) and km(c['lat'], c['lon'], m['lat'], m['lon']) < 2.5:
                    c['dup'] = True
    if c.get('dup'): dup += 1
st['duplicate_points_dropped'] = dup

# ---------------- elevation lookup ----------------
dg = collections.defaultdict(list)
for la, lo, e in gnDem: dg[(int(la / 0.05), int(lo / 0.05))].append((la, lo, e))
def elevAt(lat, lon, maxkm=3.0):
    best = None
    for di in (-1, 0, 1):
        for dj in (-1, 0, 1):
            for la, lo, e in dg.get((int(lat / 0.05) + di, int(lon / 0.05) + dj), ()):
                d = km(lat, lon, la, lo)
                if d <= maxkm and (best is None or d < best[0]): best = (d, e)
    return None if best is None else best[1]

# ---------------- assemble ----------------
KIND = dict(CAPITAL=0, PROVINCE_CAPITAL=1, COUNTY_SEAT=2, CITY=3, VILLAGE=4, HAMLET=5, LOCALITY=6)
out = []
def latinName(c, fa):
    g, o = c.get('g'), c.get('o')
    if g: return g['la'][0]
    if o:
        for n in o['la']:
            if n and n.isascii(): return n
    return translit(fa) if fa else ''

provCapGid = set(); seatGid = set()
for c in clusters:
    g = c['g']
    if g and g['place'] in ('PPLA', 'PPLC'): provCapGid.add(id(c))
    if g and g['place'] == 'PPLA2': seatGid.add(id(c))
for c in clusters:
    if c.get('dup'): continue
    e = c['sci']; o, g = c['o'], c['g']
    if e:
        nameFa = e['name']; cty = e['county']; pv = e['prov']
        kind = 'CITY' if e['city'] else 'VILLAGE'
    else:
        nameFa = (o['fa'][0] if o and o['fa'] else (g['fa'][0] if g and g['fa'] else ''))
        cty = c['county']; pv = c['prov']
        pl = (o or g)['place']
        kind = {'city': 'CITY', 'town': 'CITY', 'village': 'VILLAGE', 'hamlet': 'HAMLET', 'isolated_dwelling': 'HAMLET',
                'farm': 'HAMLET', 'locality': 'LOCALITY', 'PPLF': 'HAMLET', 'PPLL': 'LOCALITY', 'PPLS': 'VILLAGE'}.get(pl, 'VILLAGE')
        if g and g['place'].startswith('PPLA'): kind = 'CITY'
    if kind == 'CITY':
        if g and g['place'] == 'PPLC': kind = 'CAPITAL'
        elif id(c) in provCapGid: kind = 'PROVINCE_CAPITAL'
        elif id(c) in seatGid or (cty and faKey(county[cty]['name']) == faKey(nameFa)): kind = 'COUNTY_SEAT'
    ele = (g['ele'] if g and g['ele'] is not None else None)
    if ele is None or o is not None:   # coordinates come from OSM -> use DEM at that point
        ele2 = elevAt(c['lat'], c['lon'], 2.0)
        if ele2 is not None: ele = ele2
    if ele is None and o and o['ele'] is not None: ele = o['ele']
    if ele is None: ele = elevAt(c['lat'], c['lon'], 8.0)
    pop = e['pop'] if e and e.get('pop') is not None else ((g or {}).get('pop') or (o or {}).get('pop'))
    alts = set()
    for s in (o, g):
        if s: alts.update(s['fa'])
    alts.discard(nameFa)
    lat_alts = set()
    for s in (o, g):
        if s: lat_alts.update(s['la']); lat_alts.update(s.get('lalt', []))
    pid = g['id'] if g else o['id']
    out.append(dict(id=pid, nameFa=nameFa, nameEn=latinName(c, nameFa), altFa=sorted(alts), altLat=sorted(lat_alts),
                    lat=round(c['lat'], 5), lon=round(c['lon'], 5), ele=None if ele is None else round(ele), pop=pop,
                    kind=kind, county=cty, prov=pv, approx=False, sci=e['sid'] if e else None,
                    src=('osm+gn' if o and g else ('osm' if o else 'gn'))))
# SCI entries never located -> approximate position
apx = 0; noloc = 0; dropped0 = 0
dsib = collections.defaultdict(list); csib = collections.defaultdict(list)
for x in out:
    if x['sci'] is not None:
        pass
for e in sci:
    if e['cl']:
        dsib[e['district']].append((e['cl']['lat'], e['cl']['lon']))
        csib[e['county']].append((e['cl']['lat'], e['cl']['lon']))
for e in sci:
    if e['cl'] is not None: continue
    s = sib.get(e['rural'] or e['district']) or dsib.get(e['district']) or csib.get(e['county'])
    if not s: noloc += 1; continue
    if e['pop'] == 0: dropped0 += 1; continue   # uninhabited in census 1395 and found on no map: farms, factories, stations
    la = statistics.median(x[0] for x in s); lo = statistics.median(x[1] for x in s)
    ele = elevAt(la, lo, 8.0)
    kind = 'CITY' if e['city'] else 'VILLAGE'
    if kind == 'CITY' and faKey(county[e['county']]['name']) == e['fk']: kind = 'COUNTY_SEAT'
    out.append(dict(id=30 * 10**10 + e['sid'], nameFa=e['name'], nameEn=translit(e['name']), altFa=[], altLat=[],
                    lat=round(la, 5), lon=round(lo, 5), ele=None if ele is None else round(ele), pop=e['pop'], kind=kind,
                    county=e['county'], prov=e['prov'], approx=True, sci=e['sid'], src='sci'))
    apx += 1
st['sci_located'] = sum(1 for e in sci if e['cl'])
st['sci_located_cities'] = sum(1 for e in sci if e['cl'] and e['city'])
st['sci_unlocated_uninhabited_dropped'] = dropped0; st['sci_approx_position'] = apx; st['sci_no_position'] = noloc
st['total_places'] = len(out)
st['with_persian_name'] = sum(1 for x in out if x['nameFa'])
st['with_romanized_name_from_source'] = sum(1 for x in out if x['src'] != 'sci' and x['nameEn'] and not (x['src'] == 'osm' and not x['altLat']))
st['with_elevation'] = sum(1 for x in out if x['ele'] is not None)
st['with_population'] = sum(1 for x in out if x['pop'] is not None and x['pop'] >= 0)
st['kinds'] = collections.Counter(x['kind'] for x in out)
st['sources'] = collections.Counter(x['src'] for x in out)
pickle.dump(dict(places=out, prov=prov, county=county), open('work/ir_places.pkl', 'wb'))
json.dump(st, open('work/ir_stats.json', 'w'), ensure_ascii=False, indent=1)
print(json.dumps(st, ensure_ascii=False, indent=1))
