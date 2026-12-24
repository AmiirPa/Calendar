#!/usr/bin/env python3
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
"""v12.0.13 #61 — reference geometry for relative-position descriptions -> out/ir_admgeo.tsv (ships as assets/places/ir_admgeo.tsv).
One row per ir.bin admin unit (index = ADM index in ir.bin; -1 = Iran):
  adm  level  name_fa  c_lat  c_lon  half_ew_km  half_ns_km  seat_id  seat_name  geom_source
centroid = area centroid of the OSM boundary polygon(s) (Geofabrik iran-latest, ODbL); half_ew/half_ns = half the polygon's bbox
extent in km measured through the centroid. Iran = union of the province polygons + county polygons (OSM lacks a closed
Bushehr-province relation in this extract). County polygons are tied to ir.bin counties by majority vote of located records
inside them; units without a polygon fall back to their located records (centroid = mean, extent = 5–95 % spread) and say so.
seat = the county's COUNTY_SEAT/PROVINCE_CAPITAL/CAPITAL record (ir.bin kind 0–2), or for provinces the PROVINCE_CAPITAL."""
import sys, os, pickle, math, collections, statistics
os.chdir(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, '.')
from njpl_rw import Njpl
from shapely import wkb as swkb, STRtree, points as spoints
from shapely.ops import unary_union
from shapely.geometry import box
N = NJ_ROOT
ir = Njpl(sys.argv[1] if len(sys.argv) > 1 else 'out/ir.bin')
admin = pickle.load(open(N + '/tools/places/work/osm_admin.pkl', 'rb'))
for a in admin: a['g'] = swkb.loads(a['wkb'])
pk = pickle.load(open(N + '/tools/places/work/ir_places.pkl', 'rb'))
prov = pk['prov']
provByCode = {p['code']: p['name'] for p in prov.values()}
admIdxByName1 = {a['fa']: j for j, a in enumerate(ir.adm) if a['lev'] == 1}
loc = [r for r in ir.recs if not r['flags'] & 1 and r['adm'] != 0xFFFF]
def kmx(lat): return 111.32 * math.cos(math.radians(lat))
def extent(g):
    c = g.centroid; minx, miny, maxx, maxy = g.bounds
    return c.y, c.x, (maxx - minx) / 2 * kmx(c.y), (maxy - miny) / 2 * 110.57
rows = {}
# provinces
P4 = [a for a in admin if a['level'] == 4 and a['iso'].startswith('IR-')]
for a in P4:
    nm = provByCode.get(a['iso'][3:]); j = admIdxByName1.get(nm)
    if j is not None: rows[j] = list(extent(a['g'])) + ['OSM relation %d (province boundary)' % a['osm']]
# counties by vote
C5 = [a for a in admin if a['level'] == 5]
tree = STRtree([a['g'] for a in C5])
cl = [r for r in loc if ir.adm[r['adm']]['lev'] == 2]
pi, ti = tree.query(spoints([(r['lon'] / 1e6, r['lat'] / 1e6) for r in cl]), predicate='intersects')
votes = collections.defaultdict(collections.Counter)
for i, t in zip(pi, ti): votes[t][cl[i]['adm']] += 1
best = {}
for t, v in votes.items():
    j, nv = v.most_common(1)[0]
    if nv >= 3 and nv > 0.6 * sum(v.values()) and (j not in best or nv > best[j][1]): best[j] = (t, nv)
for j, (t, nv) in best.items(): rows[j] = list(extent(C5[t]['g'])) + ['OSM relation %d (county boundary)' % C5[t]['osm']]
# provinces without polygon: union of their counties' polygons
for j, a in enumerate(ir.adm):
    if a['lev'] == 1 and j not in rows:
        gs = [C5[best[k][0]]['g'] for k in best if ir.adm[k]['par'] == j]
        if gs: rows[j] = list(extent(unary_union(gs))) + ['union of %d OSM county boundaries (no province relation in extract)' % len(gs)]
# fallback from records
byAdm = collections.defaultdict(list)
for r in loc:
    byAdm[r['adm']].append(r)
    if ir.adm[r['adm']]['lev'] == 2: byAdm[ir.adm[r['adm']]['par']].append(r)
def q(v, p): v = sorted(v); return v[min(len(v) - 1, int(p * len(v)))]
for j, a in enumerate(ir.adm):
    if j in rows: continue
    rs = byAdm.get(j, [])
    if len(rs) < 3: rows[j] = [None, None, None, None, 'unknown (no polygon, <3 located records)']; continue
    la = [r['lat'] / 1e6 for r in rs]; lo = [r['lon'] / 1e6 for r in rs]
    cy, cx = statistics.mean(la), statistics.mean(lo)
    rows[j] = [cy, cx, (q(lo, .95) - q(lo, .05)) / 2 * kmx(cy), (q(la, .95) - q(la, .05)) / 2 * 110.57, 'located records (%d), no OSM polygon' % len(rs)]
iran = unary_union([a['g'] for a in P4] + [a['g'] for a in C5])
rows[-1] = list(extent(iran)) + ['union of OSM province+county boundaries']
# seats
seat = {}
for r in ir.recs:
    if r['adm'] == 0xFFFF or r['kind'] > 2 or r['flags'] & 1: continue
    j = r['adm']
    if j not in seat or r['kind'] < seat[j]['kind'] or (r['kind'] == seat[j]['kind'] and r['pop'] > seat[j]['pop']): seat[j] = r
    if r['kind'] <= 1:
        pj = ir.adm[j]['par'] if ir.adm[j]['lev'] == 2 else j
        if pj not in seat or r['kind'] < seat[pj]['kind'] or (r['kind'] == seat[pj]['kind'] and r['pop'] > seat[pj]['pop']): seat[pj] = r
# Wikidata P36 (capital) of «county of Iran» items (raw/wd_county_seats.tsv): the ir.bin city record within 10 km of the
# capital's coordinates with the same name key/skeleton becomes the seat (overrides the kind-based guess).
from norm import faKey as _fk, skelFa as _sk
import re as _re2
seatSrc = {}
wdSeat = {}
for l in open('raw/wd_county_seats.tsv', encoding='utf-8').read().split('\n')[1:]:
    c = l.split('\t')
    if len(c) < 6 or not c[4]: continue
    cl = _re2.sub(r'^"|"@fa$', '', c[1]); capl = _re2.sub(r'^"|"@fa$', '', c[3])
    cl = _re2.sub(r'^شهرستان\s*', '', cl); capl = _re2.sub(r'^(بندر|شهر)\s+', '', _re2.sub(r'\s*\(.*\)$', '', capl))
    wdSeat.setdefault(_fk(cl), []).append((capl, float(c[4]), float(c[5]), c[2].rsplit('/', 1)[-1].rstrip('>')))
cityRecs = [r for r in ir.recs if r['kind'] <= 3 and not r['flags'] & 1]
cg = collections.defaultdict(list)
for r in cityRecs: cg[(int(r['lat'] / 2e5), int(r['lon'] / 2e5))].append(r)
for j, a in enumerate(ir.adm):
    if a['lev'] != 2: continue
    for capl, la, lo, q in wdSeat.get(_fk(a['fa']), []):
        cand = []
        for di in (-1, 0, 1):
            for dj in (-1, 0, 1):
                for r in cg.get((int(la * 5) + di, int(lo * 5) + dj), ()):
                    d = math.hypot((r['lat'] / 1e6 - la) * 110.6, (r['lon'] / 1e6 - lo) * kmx(la))
                    if d < 10 and (_fk(r['fa']).endswith(_fk(capl)) or _sk(r['fa']) == _sk(capl)): cand.append((d, r))
        if cand: seat[j] = min(cand, key=lambda x: x[0])[1]; seatSrc[j] = 'Wikidata P36 ' + q; break
# fallback: a city record whose name equals the unit's name (new counties whose seat is still tagged CITY)
import re as _re
sys.path.insert(0, N + '/tools/places')
from norm import faKey
cityByKey = collections.defaultdict(list)
for r in ir.recs:
    if r['kind'] <= 3 and not r['flags'] & 1: cityByKey[faKey(r['fa'])].append(r)
for j, a in enumerate(ir.adm):
    if j in seat: continue
    cs = [r for r in cityByKey.get(faKey(a['fa']), []) if r['adm'] == j or (r['adm'] != 0xFFFF and ir.adm[r['adm']]['par'] == j) or
          (a['lev'] == 2 and r['adm'] == a['par']) or (a['lev'] == 1 and r['adm'] != 0xFFFF and ir.adm[r['adm']]['par'] == j)]
    if not cs and rows.get(j) and rows[j][0] is not None:   # same-name city near the unit's centroid
        cs = [r for r in cityByKey.get(faKey(a['fa']), []) if abs(r['lat'] / 1e6 - rows[j][0]) < 2 and abs(r['lon'] / 1e6 - rows[j][1]) < 2]
    if cs: seat[j] = max(cs, key=lambda r: r['pop'])
os.makedirs('out', exist_ok=True)
with open('out/ir_admgeo.tsv', 'w', encoding='utf-8') as f:
    f.write('# Nojum ir_admgeo v1 — see tools12/fa_names/build_admgeo.py; boundaries © OpenStreetMap contributors (ODbL)\n')
    f.write('adm\tlevel\tname_fa\tc_lat\tc_lon\thalf_ew_km\thalf_ns_km\tseat_id\tseat_name\tgeom_source\tseat_source\n')
    for j in [-1] + list(range(len(ir.adm))):
        cy, cx, hx, hy, src = rows[j]
        nm = 'ایران' if j == -1 else ir.adm[j]['fa']; lev = 0 if j == -1 else ir.adm[j]['lev']
        s = seat.get(j)
        if j == -1: s = next((r for r in ir.recs if r['kind'] == 0), None)
        f.write('\t'.join([str(j), str(lev), nm] + (['%.5f' % cy, '%.5f' % cx, '%.1f' % hx, '%.1f' % hy] if cy is not None else ['', '', '', '']) +
                          [str(s['id']) if s else '', s['fa'] if s else '', src, (seatSrc.get(j) or ('ir.bin kind (GeoNames PPLA/PPLA2 or SCI name = county name)' if s else 'unknown'))]) + '\n')
print('rows', len(rows), 'no geometry', sum(1 for v in rows.values() if v[0] is None),
      'from records', sum(1 for v in rows.values() if 'records' in v[4]), 'size', os.path.getsize('out/ir_admgeo.tsv'))
