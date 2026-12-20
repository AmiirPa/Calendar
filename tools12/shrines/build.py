#!/usr/bin/env python3
"""Build assets_v12/shrines/{shrines.tsv,shrines.json,shrines.bin} (NJSH v2) from
   - the previous v1 set (343 rows; tiers 1-2 kept as curated),
   - OSM Geofabrik extracts (raw/osm_<cc>.json, made by extract_osm.py),
   - Wikidata (raw/wd.json, made by wd_fetch.py) and fawiki categories (raw/fawiki.json),
   - OSM admin polygons (raw/admin_iran.json, raw/admin_iraq.json) and OSM place nodes (raw/osm_places.json).
Run: python3 build.py   (writes into ../../assets_v12/shrines/ and ./out/)"""
import json, re, math, csv, os, sys, struct, sqlite3, collections, unicodedata
from shapely.geometry import Polygon, Point, shape, MultiPolygon
from shapely.strtree import STRtree
HERE = os.path.dirname(os.path.abspath(__file__)); NJ = os.path.abspath(os.path.join(HERE, '..', '..'))
RAW = os.path.join(HERE, 'raw'); OUT = os.path.join(HERE, 'out'); os.makedirs(OUT, exist_ok=True)
DEST = os.path.join(NJ, 'assets_v12', 'shrines')
FILES = {'iran': 'IR', 'iraq': 'IQ', 'syria': 'SY', 'lebanon': 'LB', 'jordan': 'JO', 'azerbaijan': 'AZ',
         'afghanistan': 'AF', 'pakistan': 'PK', 'gcc': None, 'egypt': 'EG'}

# ------------------------------------------------------------------ text helpers
ZW = '\u200c\u200d\u200e\u200f\u064b\u064c\u064d\u064e\u064f\u0650\u0651\u0652\u0670\u0640'
def fa_norm(s):
    """orthographic normalisation only (Arabic Yeh/Kaf -> Persian), never transliteration."""
    if not s: return ''
    s = s.replace('ي', 'ی').replace('ى', 'ی').replace('ك', 'ک').replace('\u00a0', ' ')
    return re.sub(r'\s+', ' ', s).strip()
def key_norm(s):
    """search key: lower, no diacritics/ZWNJ, unified letters, single spaces."""
    s = fa_norm(s or '').lower()
    for c in ZW: s = s.replace(c, '')
    s = s.replace('ة', 'ه').replace('ۀ', 'ه').replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ؤ', 'و').replace('ئ', 'ی')
    s = unicodedata.normalize('NFKD', s); s = ''.join(c for c in s if not unicodedata.combining(c))
    s = re.sub(r'[()\[\]{}«»"\'.,،:;!?\-_/]', ' ', s)
    return re.sub(r'\s+', ' ', s).strip()
GENERIC = set(key_norm(w) for w in '''امامزاده امامزادگان امام زاده زادگان بقعه بقعهٔ آرامگاه مقبره مقبرة حضرت سید سیده سيد سيدة ع عج علیه علیها علیهم السلام
 بن ابن بنت شاهزاده شازده آستان آستانه مقدس مطهر مزار زیارتگاه متبرکه شریف و حرم مرقد قدمگاه بارگاه مقام ضريح الامام الإمام الشيخ شیخ
 imamzadeh emamzadeh imamzade emamzade imam zadeh shrine tomb of mausoleum the al holy mazar maqam sayyid seyyed syed seyed bibi
 imamzadə i̇mamzadə türbəsi'''.split())
def strict(a, b):
    A = set(skeleton(re.sub(r'\(.*?\)', ' ', a or ''))); B = set(skeleton(re.sub(r'\(.*?\)', ' ', b or '')))
    return bool(A) and A == B
def skeleton(s):
    t = [w for w in key_norm(s).split() if w not in GENERIC and not w.isdigit()]
    return t
def sim(a, b):
    A, B = set(skeleton(a)), set(skeleton(b))
    ja, jb = ''.join(skeleton(a)), ''.join(skeleton(b))
    if ja and jb and len(min(ja, jb, key=len)) >= 3 and (ja in jb or jb in ja): return 1.0
    if not A or not B: return 0.0
    return len(A & B) / min(len(A), len(B))
PERS = re.compile(r'[\u0600-\u06FF]')

# ------------------------------------------------------------------ classification of OSM candidates
EXCL_FIRST = set(key_norm(w) for w in '''مسجد مسجدامام مسجدحضرت مسچد جامع حسینیه حسینه حسينية تکیه هیئت هيئت نمازخانه مصلی مصلای دبیرستان دبستان مدرسه دفتر حوزه
 مجتمع مسیر کلیسا کلیسای قلعه خانه حمام آب‌انبار آبانبار کاروانسرا کاروانسرای باغ برج تپه سنگ محوطه شبستان صحن گلزار بهشت قبرستان گورستان آرامستان
 کتابخانه پارک میدان خیابان کوچه بازار هتل زائرسرا مهمانسرا پارکینگ ایستگاه بیمارستان درمانگاه فروشگاه مقبره‌الشعرا جامع
 مسجد جامع مقبرة مقبره مسجد جامع masjid mosque jame school hospital street hotel parking cemetery graveyard church
 جامع مسجد مصلى حسينيه حسينية مدرسة شارع فندق مكتبة مقبرة'''.split())
EXCL_ANY = re.compile(r'مرحوم|المرحوم|المرحومة|متوفی|our lady|church|cathedral|monastery|\bsaint\b|\bst\.|کلیسا|حریری|الحريري|نظامی گنجوی|شهید|شهدا|شهداء|شهدای|گمنام|الشهید|الشهيد|شهيد|شهداء|martyr|war_grave|جانباز|سربازان|unknown soldier', re.I)
IMZ = re.compile(r'امام\s*\u200c?\s*زاد|بقعه|شاه\s*\u200c?\s*زاده|شازده|آستان(ه)?\s*(مقدس|مبارک)|حرم\s*(مطهر|امام|حضرت|بی)|مرقد|زیارتگاه|قدمگاه|بارگاه|ضريح|ضریح|مقام\s*(ال|سید|امام|حضرت|بی)|'
                 r'imam\s?zad|emam\s?zad|i̇mamzad|imamzad|imamzada|holy shrine|العتبة|مرقد|المرقد|مزار\s*(امامزاده|السيد|السيدة|الامام|الإمام)', re.I)
SAINT_START = re.compile(r'^\s*(سید|سیده|سيد|سيدة|بی\s*\u200c?\s*بی|بيبي|بی‌بی|شاهزاده|شازده|آقا\s*سید|سلطان\s*سید|میر\s*سید)\b')
SAINT_TOK = set(key_norm(w) for w in 'سید سیده سيد سيدة السيد السيدة شیخ شيخ الشيخ پیر پير بی‌بی بیبی بی بابا خواجه حضرت درویش قطب امام الامام الإمام امامزاده نبی النبي ولی ولي sayyid seyyed seyed syed sheikh shaikh pir bibi baba imam hazrat piri ovliya övliya ocaq'.split())
class _S:
    def search(self, s): return bool(SAINT_TOK & set(key_norm(s).split()))
SAINT_ANY = _S()
AHLBAYT = re.compile(r'امام|علی|حسین|حسن|عباس|زینب|فاطمه|رقیه|سکینه|نفیسه|علي|حسين|الحسن|زينب|فاطمة|رقية|سكينة|نفيسة|آل البيت|اهل البيت|'
                     r'imam|ali\b|hussain|husain|hussein|hasan|abbas|zainab|zaynab|fatima|ruqayya|sakina|nafisa|bibi pak|syed|sayyid|imamzad', re.I)
def classify(t, cc):
    """-> (tier, kind) or None. tier 3 = imamzadeh/buq'a-type, 4 = other religious tomb (pir, sheikh, mazar)."""
    if t.get('religion') in ('christian', 'jewish', 'zoroastrian', 'bahai', 'buddhist', 'hindu', 'sikh'): return None
    nm = t.get('name:fa') or t.get('name') or t.get('name:ar') or t.get('name:en') or ''
    allnm = ' '.join(t.get(k, '') for k in ('name', 'name:fa', 'name:ar', 'name:en', 'name:az', 'alt_name', 'official_name'))
    if not nm.strip(): return None
    if EXCL_ANY.search(allnm) or t.get('tomb') == 'war_grave' or t.get('historic') == 'memorial' and not IMZ.search(allnm): return None
    w = key_norm(nm).split()
    first = w[0] if w else ''
    if first in EXCL_FIRST and not (first in (key_norm('مقبره'), key_norm('مقبرة')) and (IMZ.search(allnm) or SAINT_ANY.search(allnm))): return None
    if t.get('amenity') == 'grave_yard' or t.get('landuse') == 'cemetery':
        return None
    tombish = t.get('historic') in ('tomb', 'shrine', 'mausoleum') or 'tomb' in t or t.get('building') in ('shrine', 'mausoleum', 'tomb')
    pow_ = t.get('amenity') == 'place_of_worship'
    strong = IMZ.search(allnm)
    restrict = cc in ('PK', 'AF', 'EG', 'SY', 'JO', 'SA', 'OM', 'AE', 'QA')       # many Sunni/Sufi tombs: keep only Ahl al-Bayt / sayyid / imamzadeh markers
    if restrict and not AHLBAYT.search(allnm): return None
    if strong and (pow_ or tombish or t.get('religion') == 'muslim' or t.get('historic') or t.get('tourism') or t.get('building')):
        return 3, 'imamzadeh' if re.search(r'امام\s*\u200c?\s*زاد|imam\s?zad|emam\s?zad|imamzad', allnm, re.I) else 'shrine'
    if SAINT_START.search(fa_norm(nm)) and (pow_ or tombish) and not re.search(r'الشهدا|سیدالشهدا|سید الشهدا', nm):
        return 3, 'sayyid'
    if tombish and SAINT_ANY.search(allnm):
        return 4, 'tomb'
    if pow_ and re.match(r'^\s*(پیر|پير|Pir)\b', nm):
        return 4, 'pir'
    if cc in ('IQ', 'SY', 'LB', 'JO', 'SA', 'BH', 'KW') and False and re.search(r'^\s*(مقام|مزار|قبر|ضريح|مرقد)\b', nm) and (pow_ or tombish or t.get('religion') == 'muslim'):
        return 3, 'shrine'
    return None

# ------------------------------------------------------------------ geometry
def ring_poly(coords):
    if len(coords) < 4 or coords[0] != coords[-1]: return None
    try:
        p = Polygon([(lon, lat) for lat, lon in coords])
        if not p.is_valid: p = p.buffer(0)
        return p if p.area > 0 else None
    except Exception: return None
def area_m2(p, lat):
    return p.area * (111320.0 ** 2) * math.cos(math.radians(lat))
def hav(a1, o1, a2, o2):
    R = 6371008.8; p1, p2 = math.radians(a1), math.radians(a2); dp = p2 - p1; dl = math.radians(o2 - o1)
    h = math.sin(dp / 2) ** 2 + math.cos(p1) * math.cos(p2) * math.sin(dl / 2) ** 2
    return 2 * R * math.asin(math.sqrt(h))
def centre(p):
    c = p.centroid
    if not p.contains(c): c = p.representative_point()
    return c.y, c.x

class Grid:
    def __init__(self, items, cell=0.02):
        self.c = cell; self.g = collections.defaultdict(list)
        for it in items: self.g[(int(it['lat'] // cell), int(it['lon'] // cell))].append(it)
    def near(self, lat, lon, m):
        r = int(m / 111000 / self.c) + 1; i0, j0 = int(lat // self.c), int(lon // self.c); out = []
        for i in range(i0 - r, i0 + r + 1):
            for j in range(j0 - r, j0 + r + 1):
                for it in self.g.get((i, j), ()):
                    d = hav(lat, lon, it['lat'], it['lon'])
                    if d <= m: out.append((d, it))
        out.sort(key=lambda x: x[0]); return out

# ------------------------------------------------------------------ load OSM
cands = []; bldgs = []
OT = {'nodes': 1, 'ways': 2, 'rels': 3}
for f, cc0 in FILES.items():
    p = os.path.join(RAW, f'osm_{f}.json')
    if not os.path.exists(p): print('missing', p); continue
    d = json.load(open(p))
    for kind in ('nodes', 'ways', 'rels'):
        for oid, o in d[kind].items():
            t = o['tags']; poly = None
            if kind == 'nodes': lat, lon = o['lat'], o['lon']
            elif kind == 'ways':
                if not o['coords']: continue
                poly = ring_poly(o['coords'])
                if poly is not None: lat, lon = centre(poly)
                else: lat, lon = o['coords'][len(o['coords']) // 2]
            else:
                ps = [ring_poly(r) for r in o['rings']]; ps = [x for x in ps if x is not None]
                if not ps: continue
                from shapely.ops import unary_union
                poly = unary_union(ps); lat, lon = centre(poly)
            rec = dict(ot=OT[kind], oid=int(oid), tags=t, lat=lat, lon=lon, poly=poly, file=f, cc=cc0)
            if poly is not None and o.get('cand', True) is not None:
                a = area_m2(poly, lat)
                if a < 30000 and (t.get('building') or t.get('historic') or t.get('amenity') == 'place_of_worship'):
                    bldgs.append(dict(rec, area=a))
            if o.get('cand', True):
                cands.append(rec)
print('osm candidates', len(cands), 'buildings for snapping', len(bldgs))

# country for gcc file and sanity: from admin / bbox
def cc_of(lat, lon, hint):
    if hint: return hint
    # GCC extract: Saudi / Bahrain / Kuwait / UAE / Qatar / Oman by rough boxes (only SA/BH/KW kept anyway)
    if 25.5 < lat < 26.4 and 50.3 < lon < 50.9: return 'BH'
    if 28.5 < lat < 30.2 and 46.5 < lon < 48.6: return 'KW'
    if 24.4 < lat < 26.2 and 50.7 < lon < 51.7: return 'QA'
    if lon > 55.9 or (lat < 24 and lon > 52): return 'OM'
    if 22.5 < lat < 26.3 and 51.5 < lon < 56.5: return 'AE'
    return 'SA'

osm = []
for r in cands:
    r['cc'] = cc_of(r['lat'], r['lon'], r['cc'])
    c = classify(r['tags'], r['cc'])
    if c is None: continue
    r['tier'], r['kind'] = c
    nm_ = ' '.join(r['tags'].get(k, '') for k in ('name', 'name:fa', 'name:ar'))
    if re.search(r'آیت\s*\u200c?\s*الله|آية الله|حجت\s*الاسلام', nm_): r['tier'], r['kind'] = 4, 'tomb'      # modern clerics' graves
    if r['cc'] in ('SY', 'LB', 'JO') and r['kind'] == 'shrine' and re.search(r'الشيخ|الشیخ|الامير|الأمير|الامیر', nm_) and not re.search(r'السيدة|السيده|الإمام|الامام|آل البيت|بنت|ابن علي|ابن علی', nm_):
        r['tier'], r['kind'] = 4, 'tomb'
    osm.append(r)
print('classified religious tombs', len(osm), collections.Counter(r['cc'] for r in osm))

# ------------------------------------------------------------------ snap nodes to the tomb building
btree = STRtree([b['poly'] for b in bldgs])
def snap(r):
    """returns (lat, lon, src, quality). quality 0 = tomb building/area geometry, 1 = node inside/at building, 2 = bare node."""
    if r['poly'] is not None:
        a = area_m2(r['poly'], r['lat'])
        return r['lat'], r['lon'], 'osm_area', 0 if a < 30000 else 1
    pt = Point(r['lon'], r['lat']); best = None
    for i in btree.query(pt.buffer(0.0004)):
        b = bldgs[int(i)]
        d = b['poly'].distance(pt) * 111000 * math.cos(math.radians(r['lat'])) ** 0.5
        if d <= 25 and (best is None or (d, b['area']) < (best[0], best[1]['area'])): best = (d, b)
    if best:
        b = best[1]; r['snap_osm'] = (b['ot'], b['oid'])
        return b['lat'], b['lon'], 'osm_bldg', 1
    return r['lat'], r['lon'], 'osm_node', 2
for r in osm:
    r['lat'], r['lon'], r['src'], r['q'] = snap(r)

def name_of(t):
    fa = t.get('name:fa') or (t.get('name') if PERS.search(t.get('name', '')) else '')
    return fa_norm(fa)

# merge OSM duplicates (node + building of the same shrine; <150 m and similar name, or <40 m same tier)
osm.sort(key=lambda r: (r['q'], -r['ot']))
g = Grid([]); merged = []
for r in osm:
    nm = r['tags'].get('name:fa') or r['tags'].get('name', '')
    dup = None
    for d, m in g.near(r['lat'], r['lon'], 150):
        mn = m['tags'].get('name:fa') or m['tags'].get('name', '')
        if sim(nm, mn) >= 0.5 or (d < 40 and (not skeleton(nm) or not skeleton(mn) or sim(nm, mn) > 0)) or key_norm(nm) == key_norm(mn):
            dup = m; break
    if dup:
        dup.setdefault('also', []).append((r['ot'], r['oid'])); dup['tier'] = min(dup['tier'], r['tier'])
        for k, v in r['tags'].items(): dup['tags'].setdefault(k, v)
        continue
    g.g[(int(r['lat'] // g.c), int(r['lon'] // g.c))].append(r); merged.append(r)
print('after OSM dedupe', len(merged))

# ------------------------------------------------------------------ Wikidata + fawiki
wd = json.load(open(os.path.join(RAW, 'wd.json')))
fw = json.load(open(os.path.join(RAW, 'fawiki.json')))['pages']
fw_by_q = {v['qid']: k for k, v in fw.items() if v.get('qid')}
REL_WD = re.compile(r'امام\s*\u200c?\s*زاد|بقعه|سید|سیده|پیر|شاهزاده|شازده|بی\s*\u200c?\s*بی|مرقد|زیارتگاه|حرم|مقام|مزار|ضریح|قدمگاه|آستانه|شیخ|imamzad|shrine|mausoleum of (imam|sayyid|seyyed|sheikh)|مرقد|مقام|ضريح|العتبة', re.I)
def coord(s):
    m = re.match(r'Point\(([-\d.eE]+) ([-\d.eE]+)\)', s); return (float(m.group(2)), float(m.group(1))) if m else None
wdi = []
for q, r in wd.items():
    c = coord(r.get('coord', ''))
    if not c: continue
    fa = fa_norm(r.get('fa', '')); en = r.get('en', ''); ar = r.get('ar', '').strip()
    isimz = r.get('inst') == 'imamzadeh'
    if not isimz and not (IMZ.search(fa + ' ' + en + ' ' + ar) or SAINT_ANY.search(fa or en)): continue
    if not isimz and EXCL_ANY.search(fa + ' ' + en): continue
    cc = r.get('cc', '')
    if cc in ('PK', 'AF', 'EG', 'SY', 'JO') and not AHLBAYT.search(fa + ' ' + en + ' ' + ar): continue
    fwt = r.get('fawiki', '').rsplit('/', 1)[-1]
    import urllib.parse
    fwt = urllib.parse.unquote(fwt).replace('_', ' ') if fwt else fw_by_q.get(q, '')
    wdi.append(dict(qid=q, lat=c[0], lon=c[1], fa=fa or fa_norm(fwt), en=en, ar=ar, cc=cc, fawiki=fwt, burial=[b.rsplit('/', 1)[1] for b in r.get('burial', '').split(',') if b],
                    osm_wd=r.get('osm', ''), imz=isimz, adm=fa_norm(r.get('admfa', ''))))
print('wikidata religious tombs with coords', len(wdi))

# ------------------------------------------------------------------ previous v1 set
old = list(csv.DictReader(open(os.path.join(HERE, 'v1', 'shrines.tsv')), delimiter='\t'))
print('v1 rows', len(old))

# ------------------------------------------------------------------ assemble final records
gm = Grid(merged); by_osm = {}
for r in merged:
    by_osm[(r['ot'], r['oid'])] = r
    for a in r.get('also', []): by_osm[a] = r
    wq = r['tags'].get('wikidata')
    if wq: r['wq'] = wq
by_wq = {}
for r in merged:
    if r.get('wq'): by_wq.setdefault(r['wq'], r)
final = []; used = set(); fixes = []
TYP = {'node': 1, 'way': 2, 'relation': 3, '': 0}
def from_osm(r):
    t = r['tags']
    return dict(osm=(r['ot'], r['oid']), lat=r['lat'], lon=r['lon'], src=r['src'], q=r['q'], name_fa=name_of(t),
                name_ar=(t.get('name:ar') or (t.get('name') if r['cc'] not in ('IR', 'AF') and PERS.search(t.get('name') or '') else '') or '').strip(),
                name_en=(t.get('name:en') or (t.get('name') if not PERS.search(t.get('name') or '') else '') or '').strip(),
                also=r.get('also', []), snap=r.get('snap_osm'))
osm_ot = {1: 'node', 2: 'way', 3: 'relation'}
# 1) v1 rows (keep tier/key/names; re-verify coords)
for o in old:
    rec = dict(qid=o['qid'], tier=int(o['tier']), key=o['key'], name_fa=o['name_fa'], name_en=o['name_en'], name_ar=o['name_ar'], cc=o['cc'],
               lat=float(o['lat']), lon=float(o['lon']), src={'wikidata': 'wd'}.get(o['coord_src'], o['coord_src']), q=3, osm=(TYP[o['osm_type']], int(o['osm_id'] or 0)),
               burial=[b for b in o['burial_of'].split(',') if b], kind='major' if int(o['tier']) <= 2 else 'imamzadeh', fawiki='', srcs=['v1'])
    m = by_osm.get(rec['osm']) if rec['osm'][1] else None
    if m is None and o['qid'] in by_wq: m = by_wq[o['qid']]
    if m is None:
        best = None
        for d, c in gm.near(rec['lat'], rec['lon'], 1000):
            if id(c) in used: continue
            cn = c['tags'].get('name:fa') or c['tags'].get('name', ''); cn2 = c['tags'].get('name:ar') or c['tags'].get('name', '')
            ok = any(strict(x, y) for x in (rec['name_fa'], rec['name_ar'], rec['name_en']) if x for y in (cn, cn2))
            if d <= 150: ok = ok or any(sim(x, y) >= 0.5 for x in (rec['name_fa'], rec['name_ar'], rec['name_en']) if x for y in (cn, cn2))
            if d <= 60: ok = True   # two religious tombs within 60 m = the same site
            if ok: best = (d, c); break
        if best: m = best[1]
    if m is not None and id(m) not in used:
        used.add(id(m)); f = from_osm(m); dm = hav(rec['lat'], rec['lon'], f['lat'], f['lon'])
        if dm > 100: fixes.append((rec['key'], rec['name_fa'], round(dm), rec['lat'], rec['lon'], f['lat'], f['lon'], f['src'], f['osm']))
        rec.update(lat=f['lat'], lon=f['lon'], src=f['src'], q=f['q'], osm=f['osm'], also=f['also'])
        rec['delta_v1_m'] = round(dm)
        rec['srcs'].append('osm')
    elif rec['src'] == 'osm' and rec['osm'][1]:
        rec['q'] = 1   # v1 OSM coordinate, element outside the extracts (e.g. Saudi/Egypt): kept as is
    final.append(rec)
# 2) Wikidata items not in v1
v1q = {o['qid'] for o in old}
for w in wdi:
    if w['qid'] in v1q: continue
    m = by_wq.get(w['qid'])
    if m is None:
        best = None
        for d, c in gm.near(w['lat'], w['lon'], 1000):
            if id(c) in used: continue
            cn = c['tags'].get('name:fa') or c['tags'].get('name', '')
            ok = strict(w['fa'] or w['en'], cn) or strict(w['ar'], c['tags'].get('name:ar') or c['tags'].get('name', '')) if (w['fa'] or w['en'] or w['ar']) else False
            if d <= 150: ok = ok or sim(w['fa'] or w['en'], cn) >= 0.5 or d <= 60
            if ok: best = (1, d, c); break
        if best: m = best[2]
    rec = dict(qid=w['qid'], tier=3 if (w['imz'] or IMZ.search(w['fa'] + ' ' + w['en'])) else 4, key='', name_fa=w['fa'], name_en=w['en'], name_ar=r_ar if False else w['ar'], cc=w['cc'],
               lat=w['lat'], lon=w['lon'], src='wd', q=3, osm=(0, 0), burial=w['burial'], kind='imamzadeh' if w['imz'] else 'tomb', fawiki=w['fawiki'], srcs=['wd'])
    if m is not None:
        used.add(id(m)); f = from_osm(m)
        rec['wd_lat'], rec['wd_lon'] = w['lat'], w['lon']; rec['delta_wd_m'] = round(hav(w['lat'], w['lon'], f['lat'], f['lon']))
        rec.update(lat=f['lat'], lon=f['lon'], src=f['src'], q=f['q'], osm=f['osm'], also=f['also'])
        if not rec['name_fa'] and f['name_fa']: rec['name_fa'] = f['name_fa']
        rec['srcs'].append('osm'); rec['tier'] = min(rec['tier'], m['tier'])
    final.append(rec)
# 3) OSM-only
for r in merged:
    if id(r) in used: continue
    f = from_osm(r)
    rec = dict(qid=r.get('wq', ''), tier=r['tier'], key='', name_fa=f['name_fa'], name_en=f['name_en'], name_ar=f['name_ar'], cc=r['cc'], lat=f['lat'], lon=f['lon'],
               src=f['src'], q=f['q'], osm=f['osm'], also=f['also'], burial=[], kind=r['kind'], fawiki='', srcs=['osm'])
    final.append(rec)
print('final before geo', len(final))

# ------------------------------------------------------------------ dedupe across sources once more (e.g. two WD items on the same building)
final.sort(key=lambda r: (r['tier'], r['q'], 0 if r['qid'] else 1))
gf = Grid([]); keep = []
for r in final:
    dup = None
    for d, m in gf.near(r['lat'], r['lon'], 150):
        if (r['osm'][1] and r['osm'] == m['osm']) or (sim(r['name_fa'] or r['name_en'], m['name_fa'] or m['name_en']) >= 0.8 and d < 150) or d < 5:
            dup = m; break
    if dup is not None and r['tier'] >= 3:
        dup.setdefault('dups', []).append(r.get('qid') or r['osm']); continue
    gf.g[(int(r['lat'] // gf.c), int(r['lon'] // gf.c))].append(r); keep.append(r)
final = keep
print('final after cross dedupe', len(final))

# ------------------------------------------------------------------ admin areas + nearest settlement
adm = []
import pickle
from shapely import wkb as swkb
for a in pickle.load(open(os.path.join(NJ, 'tools', 'places', 'work', 'osm_admin.pkl'), 'rb')):   # OSM admin polygons (Iran, ODbL), levels 4 province, 5 county
    if a['level'] in (4, 5):
        adm.append(dict(level=a['level'], fa=a.get('name_fa') or '', name=a.get('name') or '', en=a.get('name_en') or '', shp=swkb.loads(a['wkb'])))
for a in json.load(open(os.path.join(RAW, 'admin_iraq.json'))): a['shp'] = shape(a['geom']); adm.append(a)
atree = STRtree([a['shp'] for a in adm])
def admin_of(lat, lon):
    pt = Point(lon, lat); prov = cnty = ''
    for i in atree.query(pt):
        a = adm[int(i)]
        if not a['shp'].contains(pt): continue
        nm = fa_norm(a['fa'] or (a['name'] if PERS.search(a['name']) else a['en'] or a['name']))
        if a['level'] == 4: prov = nm
        elif a['level'] == 5: cnty = nm
    return prov, cnty
pl = [dict(lat=p[0], lon=p[1], kind=p[2], fa=fa_norm(p[3]), name=p[4]) for p in json.load(open(os.path.join(RAW, 'osm_places.json')))]
gp = Grid(pl, 0.05)
lite = sqlite3.connect('file:' + os.path.join(NJ, 'assets_v12', 'places', 'places_lite.sqlite') + '?mode=ro', uri=True)
a1 = {r[0]: fa_norm(r[1] or r[2]) for r in lite.execute('select code, name_fa, name_en from admin1')}
litepl = [dict(lat=r[0] / 1e5, lon=r[1] / 1e5, fa=fa_norm(r[2] or r[3] or ''), cc=r[4], a1=r[5]) for r in
          lite.execute("select lat_e5, lon_e5, name_fa, name, cc, admin1 from place where fcode like 'PPL%' and lat_e5 between 1000000 and 4500000 and lon_e5 between 2400000 and 8000000")]
gl = Grid(litepl, 0.1)
CC_FA = {}
for r in lite.execute('select cc, name_fa from country'): CC_FA[r[0]] = r[1] or ''
for r in final:
    if r['cc'] in ('', 'SU'):
        nl0 = gl.near(r['lat'], r['lon'], 60000)
        if nl0: r['cc'] = nl0[0][1]['cc']
    prov, cnty = admin_of(r['lat'], r['lon']) if r['cc'] in ('IR', 'IQ') else ('', '')
    near = ''
    n = gp.near(r['lat'], r['lon'], 4000)
    if n: near = n[0][1]['fa']
    nl = gl.near(r['lat'], r['lon'], 30000)
    if nl:
        if not prov: prov = a1.get(f"{nl[0][1]['cc']}.{nl[0][1]['a1']}", '')
        if not near and nl[0][0] < 15000: near = nl[0][1]['fa']
    r['province'] = prov; r['county'] = cnty; r['near'] = near
    if r['src'] == 'wd':   # Wikidata-only: is it sitting on a settlement centroid?
        c = [x for x in gp.near(r['lat'], r['lon'], 100) if x[1]['kind'] in ('city', 'town', 'village', 'hamlet')]
        if c: r['q'] = 4; r['centroid_of'] = c[0][1]['fa']

# ------------------------------------------------------------------ burial_of labels (Wikidata P119, CC0)
bq = sorted({b for r in final for b in r['burial']})
blab = {}
lab_cache = os.path.join(RAW, 'wd_burial_labels.json')
if os.path.exists(lab_cache): blab = json.load(open(lab_cache))
missing = [q for q in bq if q not in blab]
if missing:
    sys.path.insert(0, HERE); import wd as wdq
    for i in range(0, len(missing), 200):
        vals = ' '.join('wd:' + q for q in missing[i:i + 200])
        for b in wdq.q('SELECT ?i ?l WHERE { VALUES ?i {%s} OPTIONAL{?i rdfs:label ?l FILTER(lang(?l)="fa")} }' % vals):
            blab[b['i']['value'].rsplit('/', 1)[1]] = b.get('l', {}).get('value', '')
    json.dump(blab, open(lab_cache, 'w'), ensure_ascii=False)

# ------------------------------------------------------------------ keys
def slug(s):
    s = unicodedata.normalize('NFKD', s or '').encode('ascii', 'ignore').decode().lower()
    return re.sub(r'[^a-z0-9]+', '_', s).strip('_')[:40]
seen = set(r['key'] for r in final if r['key'])
for r in final:
    if r['key']: continue
    base = (r['qid'].lower() if r['qid'] else '') or f"osm_{'nwr'[r['osm'][0] - 1]}{r['osm'][1]}"
    k = base; i = 2
    while k in seen: k = f'{base}_{i}'; i += 1
    r['key'] = k; seen.add(k)

TRAD = {r['osm']: r for r in csv.DictReader(open(os.path.join(HERE, 'traditional.tsv')), delimiter='\t')}
def note_of(r):
    parts = []
    bl = [blab.get(b, '') for b in r['burial'] if blab.get(b)]
    if bl: parts.append('مدفون (ویکی‌داده): ' + '، '.join(bl))
    t = TRAD.get(f"{osm_ot.get(r['osm'][0], '')}/{r['osm'][1]}")
    if t: parts.append(t['note'] + ' — منبع: ' + t['source'])
    return ' · '.join(parts)
KIND = {'major': 1, 'imamzadeh': 2, 'shrine': 3, 'sayyid': 4, 'tomb': 5, 'pir': 6}
final.sort(key=lambda r: (r['tier'], r['cc'] != 'IR', r['cc'], r['province'], r['name_fa'] or r['name_en']))
json.dump(fixes, open(os.path.join(OUT, 'coord_fixes_v1.json'), 'w'), ensure_ascii=False, indent=0)

# ------------------------------------------------------------------ write TSV / JSON
COLS = ['qid', 'tier', 'kind', 'key', 'name_fa', 'name_en', 'name_ar', 'cc', 'province', 'county', 'near', 'lat', 'lon', 'coord_src', 'coord_q',
        'osm_type', 'osm_id', 'osm_also', 'wd_lat', 'wd_lon', 'delta_wd_m', 'delta_v1_m', 'burial_of', 'burial_of_fa', 'note', 'fawiki', 'sources']
rows = []
for r in final:
    rows.append(dict(qid=r['qid'], tier=r['tier'], kind=r['kind'], key=r['key'], name_fa=r['name_fa'], name_en=r['name_en'], name_ar=r['name_ar'], cc=r['cc'],
                     province=r['province'], county=r['county'], near=r['near'], lat=f"{r['lat']:.6f}", lon=f"{r['lon']:.6f}", coord_src=r['src'], coord_q=r['q'],
                     osm_type=osm_ot.get(r['osm'][0], ''), osm_id=r['osm'][1] or '', osm_also=','.join(f"{osm_ot[a]}/{b}" for a, b in r.get('also', [])),
                     wd_lat=r.get('wd_lat', ''), wd_lon=r.get('wd_lon', ''), delta_wd_m=r.get('delta_wd_m', ''), delta_v1_m=r.get('delta_v1_m', ''),
                     burial_of=','.join(r['burial']), burial_of_fa='، '.join(blab.get(b, '') for b in r['burial'] if blab.get(b)), note=note_of(r), fawiki=r['fawiki'],
                     sources='+'.join(dict.fromkeys(r['srcs']))))
with open(os.path.join(DEST, 'shrines.tsv'), 'w', newline='') as fo:
    w = csv.DictWriter(fo, COLS, delimiter='\t', lineterminator='\n'); w.writeheader(); w.writerows(rows)
json.dump(dict(version=2, count=len(rows), attribution='© OpenStreetMap contributors (ODbL 1.0); Wikidata (CC0); Persian Wikipedia article titles (CC BY-SA 4.0)',
               coord_q={'0': 'OSM tomb building/area geometry centroid', '1': 'OSM node inside/at a religious building, snapped to the building centroid, or v1 OSM coordinate',
                        '2': 'OSM node, no building mapped', '3': 'Wikidata coordinate only (unverified)', '4': 'Wikidata coordinate within 150 m of a settlement centre (probably NOT the tomb)'},
               rows=rows), open(os.path.join(DEST, 'shrines.json'), 'w'), ensure_ascii=False, separators=(',', ':'))

# ------------------------------------------------------------------ write NJSH v2 (v1 record layout + extension block)
def s16(s):
    b = (s or '').encode('utf-8'); return struct.pack('<H', len(b)) + b
strs = {'': 0}; stab = ['']
def sid(s):
    if s not in strs: strs[s] = len(stab); stab.append(s)
    return strs[s]
body = bytearray(b'NJSH' + struct.pack('<HH', 2, len(final)))
ext = bytearray()
for r in final:
    q = int(r['qid'][1:]) if r['qid'] else 0
    body += struct.pack('<iiIbbbbq', round(r['lat'] * 1e6), round(r['lon'] * 1e6), q, r['tier'], 1 if r['src'].startswith('osm') else 0, r['osm'][0], 0, r['osm'][1])
    body += (r['cc'] or '--').encode('ascii')[:2].ljust(2, b'-')
    body += s16(r['key']) + s16(r['name_fa']) + s16(r['name_en']) + s16(r['name_ar'])
    burial = note_of(r)
    ext += struct.pack('<BBHHHH', KIND.get(r['kind'], 0), r['q'], sid(r['province']), sid(r['county']), sid(r['near']), sid(r['fawiki']))
    ext += s16(burial)
st = bytearray(struct.pack('<I', len(stab)))
for s in stab: st += s16(s)
blob = bytes(body) + b'NJSX' + struct.pack('<HI', 1, len(final)) + bytes(st) + bytes(ext)
open(os.path.join(DEST, 'shrines.bin'), 'wb').write(blob)
print('wrote', len(final), 'rows; bin', len(blob), 'bytes')
cnt = collections.Counter((r['cc'], r['tier']) for r in final)
json.dump({f'{a}:{b}': c for (a, b), c in sorted(cnt.items())}, open(os.path.join(OUT, 'counts.json'), 'w'), indent=0)
print(sorted(collections.Counter(r['cc'] for r in final).items(), key=lambda x: -x[1]))
print('coord_q', collections.Counter(r['q'] for r in final), 'v1 fixes >100m', len(fixes))
