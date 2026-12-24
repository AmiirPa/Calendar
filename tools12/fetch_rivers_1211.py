# 12.0.11 item 31: fetch real river centre-lines from OpenStreetMap (ODbL) via Overpass for Iranian rivers missing from Natural Earth 10m.
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '..'))
import urllib.request, urllib.parse, json, time, sys, os
OUT = NJ_ROOT + '/assets_v12/_src/osm_rivers'
EPS = ['https://overpass.kumi.systems/api/interpreter', 'https://overpass-api.de/api/interpreter', 'https://overpass.private.coffee/api/interpreter', 'https://maps.mail.ru/osm/tools/overpass/api/interpreter']
RX = "^(Karun|Dez|Sefid ?[Rr]ud|Sefidrud|Qezel ?O[wz]+an|Ghezel ?Ozan|Zayandeh ?[Rr]ud|Zayanderud|Zayandeh|Jarrahi|Gorgan(rud| River)?|Haraz|Mond|Zohreh|Hendijan|Kashkan|Seymareh|Talkheh ?[Rr]ud|Aji ?Chay|Zarrineh ?[Rr]ud|Zarrinehrud|Simineh ?[Rr]ud|Kor|Kor River|Halil ?[Rr]ud|Halilrud|Tajan|Babol ?[Rr]ud|Chalus|Gamasiab|Gamasab|Mashkid|Bampur|Shapur|Little Zab|Sirvan|Diyala|Marun|Ab-e Diz|Zard|Kal-?e? ?Shur|Kashaf ?[Rr]ud|Atrak|Karkheh)( River)?$"
def q(kind):
    return f'[out:json][timeout:180];{kind}["waterway"="river"]["name:en"~"{RX}",i](24.5,44,40.5,63.5);out tags geom;'
for kind in ['relation', 'way']:
    fn = f'{OUT}/{kind}.json'
    if os.path.exists(fn) and os.path.getsize(fn) > 1000: continue
    for attempt in range(8):
        ep = EPS[attempt % len(EPS)]
        try:
            data = urllib.parse.urlencode({'data': q(kind)}).encode()
            r = urllib.request.urlopen(urllib.request.Request(ep, data, headers={'User-Agent': 'nojum-calendar-build/12.0.11'}), timeout=200).read()
            j = json.loads(r); open(fn, 'wb').write(r); print(kind, ep, len(j['elements']), 'elements', len(r), 'B', flush=True); break
        except Exception as e:
            print(kind, ep, 'fail', repr(e)[:120], flush=True); time.sleep(10)
