"""Extract from Geofabrik iran-latest.osm.pbf:
 - place points (nodes + way centroids) -> work/osm_places.tsv
 - administrative boundary polygons (levels 4..7) as WKB -> work/osm_admin.pkl
"""
import osmium, pickle, sys, os
from shapely import wkb as swkb
os.makedirs('work', exist_ok=True)
PLACES = {'city','town','village','hamlet','isolated_dwelling','locality','farm'}
fab = osmium.geom.WKBFactory()
out = open('work/osm_places.tsv','w',encoding='utf-8')
admin = []
def t(tags,k): 
    v = tags.get(k); return (v or '').replace('\t',' ').replace('\n',' ')
def emit(kind, oid, lat, lon, tags):
    out.write('\t'.join([kind, str(oid), '%.6f'%lat, '%.6f'%lon, t(tags,'place'), t(tags,'name'), t(tags,'name:fa'),
        t(tags,'name:en'), t(tags,'int_name'), t(tags,'population'), t(tags,'ele'), t(tags,'capital'), t(tags,'admin_level'), t(tags,'old_name'), t(tags,'alt_name')])+'\n')
class H(osmium.SimpleHandler):
    def node(self, n):
        if n.tags.get('place') in PLACES and n.location.valid():
            emit('n', n.id, n.location.lat, n.location.lon, n.tags)
    def way(self, w):
        if w.tags.get('place') in PLACES:
            try:
                pts=[(nd.lat,nd.lon) for nd in w.nodes if nd.location.valid()]
                if pts:
                    emit('w', w.id, sum(p[0] for p in pts)/len(pts), sum(p[1] for p in pts)/len(pts), w.tags)
            except Exception as e: pass
    def area(self, a):
        tg=a.tags
        if tg.get('boundary')!='administrative' or not a.from_way() and False: pass
        if tg.get('boundary')=='administrative' and tg.get('admin_level') in ('2','4','5','6','7','8'):
            try:
                g = fab.create_multipolygon(a)
                admin.append(dict(level=int(tg.get('admin_level')), name=tg.get('name',''), name_fa=tg.get('name:fa',''),
                    name_en=tg.get('name:en',''), ref=tg.get('ref',''), iso=tg.get('ISO3166-2',''), wkb=g, osm=a.orig_id(), rel=not a.from_way()))
            except Exception as e:
                pass
H().apply_file('raw/iran-latest.osm.pbf', locations=True, idx='flex_mem')
out.close()
pickle.dump(admin, open('work/osm_admin.pkl','wb'))
import collections
print('admin', collections.Counter(a['level'] for a in admin))
