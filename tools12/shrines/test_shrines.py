#!/usr/bin/env python3
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
NJ_TOOLS = _os.environ.get('NJ_TOOLS') or next((d for d in (_os.path.join(NJ_ROOT, x) for x in ('toolchain', '../tools', '../../tools')) if _os.path.isdir(_os.path.join(d, 'jdk-17.0.21+9'))), _os.path.join(NJ_ROOT, 'toolchain'))
"""Tests for assets_v12/shrines (NJSH v2). Writes out/test_report.md. Compiles kt/ (reader + geodesic) against src NjReaders.kt (read-only)."""
import csv, json, random, struct, subprocess, os, collections, sys
from geographiclib.geodesic import Geodesic
H = os.path.dirname(os.path.abspath(__file__)); NJ = os.path.abspath(H + '/../..'); D = NJ + '/assets_v12/shrines'
R = list(csv.DictReader(open(D + '/shrines.tsv'), delimiter='\t'))
rep = ['# Shrine DB tests', '']
ok = True
def check(c, msg):
    global ok; ok &= bool(c); rep.append(('PASS ' if c else 'FAIL ') + msg)
# 1 python decode of the bin == tsv
b = open(D + '/shrines.bin', 'rb').read()
assert b[:4] == b'NJSH'; ver, n = struct.unpack_from('<HH', b, 4); p = 8; recs = []
def s16(p): l = struct.unpack_from('<H', b, p)[0]; return b[p + 2:p + 2 + l].decode(), p + 2 + l
for i in range(n):
    la, lo, q, tier, src, ot, _, oid = struct.unpack_from('<iiIbbbbq', b, p); p += 24; cc = b[p:p + 2].decode(); p += 2
    k, p = s16(p); fa, p = s16(p); en, p = s16(p); ar, p = s16(p); recs.append((k, la / 1e6, lo / 1e6, fa))
check(n == len(R), f'bin count {n} == tsv rows {len(R)} (ver {ver}); bin size {len(b)} bytes')
check(all(abs(a[1] - float(r['lat'])) < 1.5e-6 and a[0] == r['key'] for a, r in zip(recs, R)), 'bin records == tsv (key, lat)')
check(len({r['key'] for r in R}) == len(R), 'keys unique')
check(len(b) < 1_500_000, 'bin < 1.5 MB')
# 2 Kotlin: old reader + v2 reader + search + geodesic
random.seed(20261122)
pick = [r for r in R if r['tier'] in '12'][:6] + random.sample([r for r in R if r['tier'] in '34' and r['coord_q'] in '01'], 14)
open('/tmp/shr_keys.txt', 'w').write('\n'.join(r['key'] for r in pick))
T = NJ_TOOLS + ''; env = dict(os.environ, JAVA_HOME=T + '/jdk-17.0.21+9', PATH=T + '/jdk-17.0.21+9/bin:' + os.environ['PATH'])
o = '/tmp/shr_kt'; os.makedirs(o, exist_ok=True)
cp = subprocess.run([T + '/kotlinc/kotlinc/bin/kotlinc', '-nowarn', '-jvm-target', '17', NJ + '/src/main/java/ir/nojum/calendar/places/NjReaders.kt',
                     H + '/kt/ShrinesV2.kt', H + '/kt/ShrineTest.kt', '-d', o], env=env, capture_output=True, text=True)
if cp.returncode: print(cp.stderr[-3000:]); sys.exit(1)
rn = subprocess.run(['java', '-cp', o + ':' + T + '/kotlinc/kotlinc/lib/kotlin-stdlib.jar', 'ShrineTestKt', D + '/shrines.bin', '/tmp/shr_keys.txt', H + '/out/geo_test.tsv'],
                    env=env, capture_output=True, text=True)
print(rn.stdout, rn.stderr[-2000:])
kv = dict(l.split('\t', 1) for l in rn.stdout.splitlines() if '\t' in l)
check(kv.get('old_reader_count') == str(n), f"shipped readShrines() (src NjReaders.kt, unchanged) reads v2 file: {kv.get('old_reader_count')} rows")
check(kv.get('v2_reader_count') == str(n), f"readShrinesV2() reads extension: {kv.get('v2_reader_count')} rows")
# 3 geodesic vs GeographicLib
G = Geodesic.WGS84; rows = list(csv.DictReader(open(H + '/out/geo_test.tsv'), delimiter='\t'))
rep += ['', '## Bearing / distance vs GeographicLib (WGS-84)', '', '| from | shrine | GeographicLib km | azimuth ° | Vincenty (kt) Δaz ° | Δdist m | current app (sphere) Δaz ° | Δdist km |', '|---|---|---|---|---|---|---|---|']
name = {r['key']: r['name_fa'] or r['name_en'] for r in R}
mx_v = mx_s = mx_vd = mx_sd = 0
for g in rows:
    gg = G.Inverse(35.6892 if g['origin'] == 'tehran' else 38.0800, 51.3890 if g['origin'] == 'tehran' else 46.2919, float(g['lat']), float(g['lon']))
    az = gg['azi1'] % 360
    dv = abs((float(g['vin_az']) - az + 180) % 360 - 180); ds = abs((float(g['sph_az']) - az + 180) % 360 - 180)
    dvd = abs(float(g['vin_m']) - gg['s12']); dsd = abs(float(g['sph_km']) * 1000 - gg['s12']) / 1000
    mx_v, mx_s, mx_vd, mx_sd = max(mx_v, dv), max(mx_s, ds), max(mx_vd, dvd), max(mx_sd, dsd)
    rep.append(f"| {g['origin']} | {name[g['key']]} | {gg['s12'] / 1000:.3f} | {az:.4f} | {dv:.2e} | {dvd:.3f} | {ds:.3f} | {dsd:.2f} |")
check(len(rows) >= 40 and mx_v < 0.01, f'ShrineGeo.inverse (kt) azimuth error max {mx_v:.2e}° (< 0.01°), distance error max {mx_vd:.3f} m over {len(rows)} pairs')
rep.append(f'INFO current app formula (Data12.bearing on a sphere): azimuth error max {mx_s:.3f}°, distance error max {mx_sd:.2f} km  -> {"FAILS" if mx_s >= 0.01 else "meets"} the 0.01° requirement')
# 4 counts
rep += ['', '## Counts', '']
v1 = list(csv.DictReader(open(H + '/v1/shrines.tsv'), delimiter='\t'))
c0 = collections.Counter(r['cc'] for r in v1); c1 = collections.Counter(r['cc'] for r in R)
rep += ['| country | v1 | v2 | v2 tier3 | v2 tier4 |', '|---|---|---|---|---|']
for cc, _ in c1.most_common():
    rep.append(f"| {cc} | {c0.get(cc, 0)} | {c1[cc]} | {sum(1 for r in R if r['cc'] == cc and r['tier'] == '3')} | {sum(1 for r in R if r['cc'] == cc and r['tier'] == '4')} |")
rep.append(f'| total | {len(v1)} | {len(R)} | | |')
rep += ['', '| Iran province | count |', '|---|---|'] + [f'| {k or "(unknown)"} | {v} |' for k, v in collections.Counter(r['province'] for r in R if r['cc'] == 'IR').most_common()]
rep += ['', 'coord quality: ' + json.dumps(collections.Counter(r['coord_q'] for r in R), ensure_ascii=False) + '  (0 OSM building/area, 1 node snapped to building / v1 OSM, 2 bare OSM node, 3 Wikidata only, 4 Wikidata on a settlement centre)']
# 5 spot checks with links
rep += ['', '## 20 random spot checks (source links)', '']
random.seed(57)
for r in random.sample(R, 20):
    link = f"https://www.openstreetmap.org/{r['osm_type']}/{r['osm_id']}" if r['osm_id'] else f"https://www.wikidata.org/wiki/{r['qid']}"
    extra = f" · https://www.wikidata.org/wiki/{r['qid']}" if r['qid'] and r['osm_id'] else ''
    rep.append(f"- {r['name_fa'] or r['name_ar'] or r['name_en']} — {r['near']}، {r['county']}، {r['province']} ({r['cc']}) — {r['lat']},{r['lon']} — q{r['coord_q']} {r['coord_src']} — {link}{extra}")
rep.insert(1, 'RESULT: ' + ('ALL PASS' if ok else 'SOME FAIL'))
open(H + '/out/test_report.md', 'w').write('\n'.join(rep) + '\n'); print('\n'.join(rep[:14])); print('ok' if ok else 'FAIL')
