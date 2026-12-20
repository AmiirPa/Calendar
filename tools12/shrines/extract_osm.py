#!/usr/bin/env python3
"""Pass over a Geofabrik .pbf and extract candidate religious tombs + snap buildings.
usage: extract_osm.py <pbf> <out.json>
3 passes (relations, ways, nodes) so no full node-location index is needed (low RAM)."""
import sys, json, re, time, osmium
from osmium.filter import KeyFilter, EmptyTagFilter
pbf, out = sys.argv[1], sys.argv[2]
import pickle, os
STAGE = sys.argv[3] if len(sys.argv)>3 else 'all'
PK = out+'.stage.pkl'
NAMEKEYS = ('name','name:fa','name:ar','name:en','name:az','name:ur','name:ps','alt_name','old_name','official_name')
RX = re.compile(r'(امام\s?\u200c?\s?زاد|بقعه|زیارتگاه|آستانه|مرقد|مزار|شاه\s?\u200c?\s?زاده|شاهزاده|سید|سیده|بی\s?\u200c?\s?بی|پیر|مقبره|آرامگاه|حرم|قدمگاه|مقام|ضريح|العتبة|مشهد|قبر|حضرت|امام|imam|emam|shrine|mausoleum|tomb|mazar|maqam|ziyarat|ziarat|darbar|dargah|sayyid|seyyed|syed|bibi|türbə|turbe|pir\b|ovliya|ocaq|məqbərə|piri|haram)', re.I)
BLDG = {'shrine','mosque','religious','mausoleum','tomb','temple'}
def cand(tags):
    if 'highway' in tags or 'waterway' in tags or 'railway' in tags or 'power' in tags: return None, None
    g = tags.get
    hs = g('historic'); 
    if not (hs or 'tomb' in tags or RX.search(g('name','')+' '+g('name:fa','')+' '+g('name:en','')+' '+g('name:ar','')+' '+g('name:az','')+' '+g('alt_name',''))):
        return None, None
    t = dict(tags)
    if t.get('historic') in ('tomb','shrine','mausoleum','wayside_shrine') or 'tomb' in t or t.get('building') in ('shrine','mausoleum','tomb') or t.get('amenity')=='grave_yard' and False:
        return t, 'tag'
    nm = ' '.join(t.get(k,'') for k in NAMEKEYS)
    if nm and RX.search(nm):
        rel = t.get('religion'); am = t.get('amenity')
        if am=='place_of_worship' or rel=='muslim' or t.get('historic') or t.get('tourism') in ('attraction','yes') or t.get('building') in BLDG or t.get('landuse')=='religious':
            return t, 'name'
    return None, None
def bldg(tags):
    t = dict(tags)
    return t.get('building') in BLDG or t.get('amenity')=='place_of_worship' or t.get('historic') in ('tomb','shrine','mausoleum') or 'tomb' in t
T0 = time.time()
from osmium.filter import TagFilter, IdFilter
KF = lambda: KeyFilter(*NAMEKEYS, 'historic', 'tomb')
BF = lambda: TagFilter(*[('building',v) for v in BLDG], ('amenity','place_of_worship'), ('historic','tomb'))
def stageA():
    rels = {}; need_ways = set()
    for o in osmium.FileProcessor(pbf, osmium.osm.RELATION).with_filter(EmptyTagFilter()):
        if o.tags.get('type') not in ('multipolygon','building'): continue
        c, why = cand(o.tags)
        if c is None and not bldg(o.tags): continue
        outer = [m.ref for m in o.members if m.type=='w' and m.role in ('outer','','outline')]
        rels[o.id] = dict(tags=dict(o.tags), why=why, ways=outer, cand=c is not None); need_ways.update(outer)
    print('rels', len(rels), round(time.time()-T0), file=sys.stderr)
    ways = {}; need_nodes = set(); memb = {}
    def addway(o):
        if o.id in ways: return
        c, why = cand(o.tags)
        if c is None and not bldg(o.tags): return
        refs = [n.ref for n in o.nodes]
        if len(refs) < 2: return
        ways[o.id] = dict(tags=dict(o.tags), why=why, refs=refs, cand=c is not None); need_nodes.update(refs)
    for o in osmium.FileProcessor(pbf, osmium.osm.WAY).with_filter(KF()): addway(o)
    print('ways1', len(ways), round(time.time()-T0), file=sys.stderr)
    for o in osmium.FileProcessor(pbf, osmium.osm.WAY).with_filter(BF()): addway(o)
    if need_ways:
        for o in osmium.FileProcessor(pbf, osmium.osm.WAY).with_filter(IdFilter(need_ways)):
            memb[o.id] = [n.ref for n in o.nodes]; need_nodes.update(memb[o.id])
    print('ways', len(ways), round(time.time()-T0), file=sys.stderr)
    pickle.dump((rels, ways, memb, need_nodes), open(PK,'wb'))
def stageB():
    rels, ways, memb, need_nodes = pickle.load(open(PK,'rb'))
    loc = {}; nodes = {}
    for o in osmium.FileProcessor(pbf, osmium.osm.NODE).with_filter(IdFilter(need_nodes)):
        loc[o.id] = (o.location.lat, o.location.lon)
    for o in osmium.FileProcessor(pbf, osmium.osm.NODE).with_filter(KF()):
        c, why = cand(o.tags)
        if c is not None: nodes[o.id] = dict(tags=c, why=why, lat=o.location.lat, lon=o.location.lon)
    print('nodes', len(nodes), round(time.time()-T0), file=sys.stderr)
    ring = lambda refs: [loc[r] for r in refs if r in loc]
    res = dict(nodes=nodes, ways={}, rels={})
    for i, w in ways.items():
        w['coords'] = ring(w.pop('refs')); res['ways'][i] = w
    for i, r in rels.items():
        r['rings'] = [ring(memb[w]) for w in r.pop('ways') if w in memb]; res['rels'][i] = r
    json.dump(res, open(out,'w'), ensure_ascii=False)
    print('done', round(time.time()-T0), file=sys.stderr)
if STAGE in ('A','all'): stageA()
if STAGE in ('B','all'): stageB()
