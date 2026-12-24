#!/usr/bin/env python3
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
"""v12.0.13 #55 — decide a SOURCED Persian display name for every record of assets/places/ir.bin.
Inputs (all local, see REPORT.md for provenance/licences):
  ir.bin (current), tools/places/work/ir_places.pkl (record -> SCI id / source), SCI 1404 iran.csv (official names + census codes),
  tools/places/work/osm_places.tsv (OSM Geofabrik), work_wd_ir.tsv (Wikidata + fa.wikipedia infobox/lead, parse_fawiki.py),
  GeoNames IR alternate names (raw/altIR/IR.txt).
Output: decisions_ir.tsv  id  old_fa  new_fa  source  rule  evidence  flags_old  flags_new
Rules (first that applies):
  T  translit record (flag 2, name machine-generated from Latin): replace with fawiki official/title, Wikidata label (by GeoNames id),
     OSM name within 2 km, or an unlocated SCI 1404 village in the same county — each only if its consonant skeleton equals the
     romanized name's; else keep and stay flagged 'آوانگاری'.
  W  fa.wikipedia infobox «نام رسمی» == lead bold name, and it is a pure spelling variant (homophone letters / madda) of the
     current name, and either only adds madda, or the editors changed it away from the census-derived article title (deliberate
     correction), or the record has no SCI 1404 name -> adopt (e.g. ازران -> آذران, Kashan). When title==infobox and only the
     older census spelling differs from SCI 1404, the newer official SCI 1404 spelling is kept.
  G  GeoNames-only record (no SCI match): GeoNames fa name (often NGA vocalized back-transliteration) replaced by the fa.wikipedia
     name of the same item (GeoNames id / same skeleton <=2 km) or by OSM (same skeleton <=2 km).
  M  madda only: OSM name / fawiki title has آ where the current name has ا, otherwise identical -> adopt.
  A  word-final «اباد» -> «آباد».
  N  display cleanup only (harakat, Arabic ي/ك, final ئ).
Old spellings are kept as search aliases."""
import sys, os, re, csv, pickle, collections, math, json
os.chdir(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, '.')
from njpl_rw import Njpl
from fanorm import disp, variant, fix_abad, spacing_only, faKey, skelFa, skelLat, transfer, madda_count
N = NJ_ROOT
ir = Njpl(N + '/assets/places/ir.bin')
pk = pickle.load(open(N + '/tools/places/work/ir_places.pkl', 'rb'))
P = {p['id']: p for p in pk['places']}
county = pk['county']
def km(a, b, c, d):
    x = math.radians(d - b) * math.cos(math.radians((a + c) / 2)); y = math.radians(c - a); return 6371 * math.hypot(x, y)
def grid(items, cell=0.05):
    g = collections.defaultdict(list)
    for it in items: g[(int(it['lat'] / cell), int(it['lon'] / cell))].append(it)
    return g
def near(g, lat, lon, r, cell=0.05):
    n = int(r / (111 * cell)) + 1
    for i in range(-n, n + 1):
        for j in range(-n, n + 1):
            for it in g.get((int(lat / cell) + i, int(lon / cell) + j), ()):
                d = km(lat, lon, it['lat'], it['lon'])
                if d <= r: yield d, it
# SCI
rows = list(csv.DictReader(open(N + '/tools/places/raw/icd/data/1404/iran.csv', encoding='utf-8-sig')))
SCI = {int(r['Id']): r for r in rows}
# Wikidata / fawiki
WD = []
for l in open('work_wd_ir.tsv', encoding='utf-8').read().split('\n')[1:]:
    if not l: continue
    c = l.split('\t')
    try: lat, lon = float(c[1]), float(c[2])
    except: continue
    WD.append(dict(qid=c[0], lat=lat, lon=lon, gn=c[3], label=disp(c[4]), title=disp(re.sub(r'\s*\(.*?\)\s*$', '', c[5])),
                   off=disp(c[6]), bold=disp(c[7]), local=disp(c[8]), code=c[9], en=c[10]))
WDgn = {w['gn']: w for w in WD if w['gn']}
WDcode = collections.defaultdict(list)
for w in WD:
    if w['code']: WDcode[w['code'].lstrip('0')].append(w)
WDg = grid([w for w in WD if w['title'] or w['label']])
# OSM
OSM = {}
for l in open(N + '/tools/places/work/osm_places.tsv', encoding='utf-8'):
    f = l.rstrip('\n').split('\t')
    oid = (10 if f[0] == 'n' else 20) * 10**10 + int(f[1])
    OSM[oid] = dict(oid=oid, lat=float(f[2]), lon=float(f[3]), place=f[4], name=disp(f[5]), fa=disp(f[6]), en=f[7])
OSMg = grid(list(OSM.values()))
def wdFor(r, pp, cur):
    """the Wikidata/fawiki item describing record r: SCI census code (+<=25 km), GeoNames id, or nearby same-skeleton item."""
    lat, lon = r['lat'] / 1e6, r['lon'] / 1e6
    sid = pp.get('sci') if pp else None
    if sid and SCI.get(sid):
        for w in WDcode.get(SCI[sid]['Code'].lstrip('0'), ()):
            if km(lat, lon, w['lat'], w['lon']) < 25: return w, 'census code ' + SCI[sid]['Code']
    if r['id'] < 10**10 and str(r['id']) in WDgn: return WDgn[str(r['id'])], 'GeoNames id'
    sk = skelFa(cur) if cur else ''
    best = None
    for d, w in near(WDg, lat, lon, 2.0):
        if sk and any(skelFa(x) == sk for x in (w['title'], w['label'], w['off']) if x) and (best is None or d < best[0]): best = (d, w)
    return (best[1], 'same-skeleton item %.1f km' % best[0]) if best else (None, '')
def osmFor(r, cur, latname=''):
    lat, lon = r['lat'] / 1e6, r['lon'] / 1e6
    if r['id'] in OSM: return OSM[r['id']], 'OSM id'
    sk = skelFa(cur) if cur else skelLat(latname)
    best = None
    for d, o in near(OSMg, lat, lon, 2.0):
        for x in (o['fa'], o['name']):
            if x and re.search('[\u0600-\u06ff]', x) and sk and skelFa(x) == sk and (best is None or d < best[0]): best = (d, o)
    return (best[1], 'OSM %s/%d %.1f km' % ('node' if best[1]['oid'] < 2 * 10**11 else 'way', best[1]['oid'] % 10**10, best[0])) if best else (None, '')
# unlocated SCI villages (approx records) by county index, for translit rule
ADMIDX = {}
for p in pk['places']: pass
approxByAdm = collections.defaultdict(list)
for r in ir.recs:
    if r['flags'] & 1: approxByAdm[r['adm']].append(r)
out = []; cnt = collections.Counter()
def ok(x): return bool(x) and bool(re.search('[\u0600-\u06ff]', x)) and not re.search('[A-Za-z]', x)
for r in ir.recs:
    old = r['fa']; pp = P.get(r['id']); fl = r['flags']; new = old; src = ''; rule = ''; ev = ''
    if fl & 2:
        sk = skelLat(r['en']); w, how = wdFor(r, pp, '')
        cands = []
        if w:
            for x, s in ((w['off'] if w['off'] == w['bold'] else '', 'fa.wikipedia infobox'), (w['title'], 'fa.wikipedia title'), (w['label'], 'Wikidata label')):
                if ok(x): cands.append((x, s + ' ' + w['qid'], how))
        o, ohow = osmFor(r, '', r['en'])
        if o:
            for x in (o['fa'], o['name']):
                if ok(x): cands.append((x, 'OSM', ohow))
        for a in approxByAdm.get(r['adm'], ()):
            if skelFa(a['fa']) == sk and km(r['lat'] / 1e6, r['lon'] / 1e6, a['lat'] / 1e6, a['lon'] / 1e6) < 30:
                cands.append((a['fa'], 'SCI 1404', 'same-county unlocated village %d (skeleton match)' % a['id']))
        hit = next((c for c in cands if skelFa(c[0]) == sk), None)
        if hit:
            nm = disp(hit[0])
            if hit[1].startswith('Wikidata label') and len(r['en'].replace('-', ' ').split()) > len(nm.split()):
                # WDQS drops ZWNJ: restore it after a word-internal «ه» when the romanized name has more words (درچهپیاز -> درچه‌پیاز)
                nm = re.sub('ه(?=[\u0600-\u06ff])', 'ه\u200c', nm)
            new = nm; src = hit[1]; rule = 'T'; ev = hit[2]; fl &= ~2
        else:
            src = 'transliteration (unsourced)'; rule = 'T0'
    else:
        cur = disp(old)
        w, how = wdFor(r, pp, cur)
        gnOnly = pp is not None and pp['src'] == 'gn' and not pp.get('sci')
        wn = w['off'] if (w and w['off'] and w['off'] == w['bold']) else ''
        wt = (w['off'] or w['title']) if w else ''
        if wn and variant(cur, wn) and madda_count(wn) >= madda_count(cur) and (variant(cur, wn, madda_only=True) or faKey(w['title']) != faKey(wn) or not (pp and pp.get('sci'))):
            new = transfer(cur, wn); src = 'fa.wikipedia infobox+lead ' + w['qid']; rule = 'W'; ev = how
        else:
            o, ohow = osmFor(r, cur)
            m = None
            for x, s, h in ((o['fa'] if o else '', 'OSM name:fa', ohow), (o['name'] if o else '', 'OSM name', ohow),
                            (w['title'] if w else '', 'fa.wikipedia title ' + (w['qid'] if w else ''), how)):
                if ok(x) and variant(cur, x, madda_only=True) and x.count('آ') > cur.count('آ'):
                    m = (transfer(cur, x), s, h); break
            if m: new, src, rule, ev = m[0], m[1], 'M', m[2]
            elif gnOnly and ok(wt) and skelFa(wt) == skelFa(cur) and disp(wt) != cur and not spacing_only(wt, cur) and madda_count(wt) >= madda_count(cur) and not re.search('دهستان|بخش|شهرستان', wt):
                new, src, rule, ev = disp(wt), 'fa.wikipedia ' + w['qid'], 'G', how + ' (GeoNames-only record; GeoNames fa name replaced by fa.wikipedia)'
            elif gnOnly and o and ohow and ok(o['fa'] or o['name']) and skelFa(o['fa'] or o['name']) == skelFa(cur) and disp(o['fa'] or o['name']) != cur and not spacing_only(o['fa'] or o['name'], cur) and madda_count(o['fa'] or o['name']) >= madda_count(cur):
                new, src, rule, ev = disp(o['fa'] or o['name']), 'OSM', 'G', ohow + ' (GeoNames-only record; GeoNames fa name replaced by OSM)'
            else:
                new = cur
        if rule == '':
            a = fix_abad(new)
            if a != new: new = a; rule = 'A'; src = 'orthography (آباد)'
            elif new != old: rule = 'N'; src = 'display normalization'
        elif fix_abad(new) != new: new = fix_abad(new)
    if new != old or (fl != r['flags']):
        out.append((r['id'], old, new, src, rule, ev, r['flags'], fl))
    cnt[rule or '-'] += 1
with open('decisions_ir.tsv', 'w', encoding='utf-8') as fo:
    fo.write('id\told_fa\tnew_fa\tsource\trule\tevidence\tflags_old\tflags_new\n')
    for x in out: fo.write('\t'.join(map(str, x)) + '\n')
st = dict(records=len(ir.recs), rules=dict(cnt), changed=len(out))
json.dump(st, open('decisions_ir_stats.json', 'w'), ensure_ascii=False, indent=1)
print(json.dumps(st, ensure_ascii=False))
