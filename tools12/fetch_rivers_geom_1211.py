# 12.0.11 item 31: member-way geometry (OSM, ODbL) for the river relations found by fetch_rivers_1211.py
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '..'))
import urllib.request, urllib.parse, json, time
OUT = NJ_ROOT + '/assets_v12/_src/osm_rivers'
rel = json.load(open(f'{OUT}/relation.json'))['elements']
ids = ','.join(str(e['id']) for e in rel)
EPS = ['https://overpass.private.coffee/api/interpreter', 'https://overpass.kumi.systems/api/interpreter', 'https://maps.mail.ru/osm/tools/overpass/api/interpreter']
q = f'[out:json][timeout:240];relation(id:{ids});way(r)["waterway"~"river|canal|stream"];out geom qt;'
q2 = f'[out:json][timeout:240];relation(id:{ids});out ids;way(r);out ids;'
for name, qq in [('relgeom', q), ('relmembers', q2)]:
    for attempt in range(8):
        ep = EPS[attempt % len(EPS)]
        try:
            r = urllib.request.urlopen(urllib.request.Request(ep, urllib.parse.urlencode({'data': qq}).encode(), headers={'User-Agent': 'nojum-calendar-build/12.0.11'}), timeout=280).read()
            j = json.loads(r); open(f'{OUT}/{name}.json', 'wb').write(r); print(name, ep, len(j['elements']), len(r), flush=True); break
        except Exception as e: print(name, ep, 'fail', repr(e)[:100], flush=True); time.sleep(8)
