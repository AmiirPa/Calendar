#!/usr/bin/env python3
"""admin_level 4 (province) and 6 (county) polygons from a pbf -> json (lon,lat rings, simplified)."""
import sys, json, time, osmium
from osmium.filter import EmptyTagFilter, IdFilter, TagFilter
from shapely.geometry import LineString, mapping
from shapely.ops import linemerge, polygonize, unary_union
pbf, out, levels = sys.argv[1], sys.argv[2], sys.argv[3].split(',')
rels = {}; need_w = set()
for o in osmium.FileProcessor(pbf, osmium.osm.RELATION).with_filter(TagFilter(('boundary','administrative'))):
    if o.tags.get('admin_level') not in levels: continue
    ws = [m.ref for m in o.members if m.type=='w' and m.role in ('outer','')]
    rels[o.id] = dict(level=int(o.tags['admin_level']), name=o.tags.get('name',''), fa=o.tags.get('name:fa',''), en=o.tags.get('name:en',''), ws=ws)
    need_w.update(ws)
wn = {}; need_n = set()
for o in osmium.FileProcessor(pbf, osmium.osm.WAY).with_filter(IdFilter(need_w)):
    wn[o.id] = [n.ref for n in o.nodes]; need_n.update(wn[o.id])
loc = {}
for o in osmium.FileProcessor(pbf, osmium.osm.NODE).with_filter(IdFilter(need_n)):
    loc[o.id] = (o.location.lon, o.location.lat)
res = []
for rid, r in rels.items():
    lines = [LineString([loc[n] for n in wn[w] if n in loc]) for w in r['ws'] if w in wn and len(wn[w]) > 1]
    polys = list(polygonize(linemerge(lines))) if lines else []
    if not polys: print('nopoly', r['name'], file=sys.stderr); continue
    g = unary_union(polys).simplify(0.0005)
    res.append(dict(id=rid, level=r['level'], name=r['name'], fa=r['fa'], en=r['en'], geom=mapping(g)))
json.dump(res, open(out, 'w'), ensure_ascii=False)
print(len(rels), len(res), file=sys.stderr)
