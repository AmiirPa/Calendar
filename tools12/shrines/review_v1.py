"""v1 rows that are still Wikidata-only: nearest OSM religious-tomb candidate within 3 km (manual review list)."""
import csv, math, re, sys
sys.argv = ['x']
R = list(csv.DictReader(open('../../assets_v12/shrines/shrines.tsv'), delimiter='\t'))
osm = [r for r in R if r['coord_src'].startswith('osm')]
def hav(a1,o1,a2,o2):
    p1,p2=math.radians(a1),math.radians(a2);h=math.sin((p2-p1)/2)**2+math.cos(p1)*math.cos(p2)*math.sin(math.radians(o2-o1)/2)**2;return 2*6371008.8*math.asin(math.sqrt(h))
out = []
for r in R:
    if not r['sources'].startswith('v1') or r['coord_src'] != 'wd': continue
    a, o = float(r['lat']), float(r['lon'])
    c = sorted(((hav(a, o, float(x['lat']), float(x['lon'])), x) for x in osm if abs(float(x['lat'])-a) < 0.03 and abs(float(x['lon'])-o) < 0.04), key=lambda t: t[0])
    n = c[0] if c else None
    out.append([r['qid'], r['name_fa'], r['lat'], r['lon'], r['coord_q'], round(n[0]) if n else '', n[1]['name_fa'] if n else '', n[1]['osm_type'] + '/' + n[1]['osm_id'] if n else ''])
with open('out/v1_wd_only_review.tsv', 'w') as f:
    f.write('qid\tname_fa\tlat\tlon\tcoord_q\tnearest_osm_m\tnearest_osm_name\tnearest_osm\n')
    for x in out: f.write('\t'.join(map(str, x)) + '\n')
print(len(out), 'v1 rows still WD-only;', sum(1 for x in out if x[5] != '' and x[5] < 3000), 'have an OSM tomb within 3 km')
