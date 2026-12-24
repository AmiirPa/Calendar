import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
"""Write assets/places/ir.bin and assets/places/world.bin (format NJPL v1, little-endian). See api/C.md for the layout.

Sections (all offsets absolute, 4-byte aligned):
  0 STR      UTF-8 string pool; string at off = u16 length + bytes. off 0 = "".
  1 REC      N records x 40 bytes, sorted by grid cell:
             i64 id | i32 lat*1e6 | i32 lon*1e6 | i32 nameFa | i32 nameEn | i32 pop (-1 unknown, -2 '<=3 households')
             | i16 ele (-32768 unknown) | u16 admin (index into ADM, 0xFFFF none) | u8 kind | u8 flags(1=approx)
             | u16 tz (index into TZ) | u16 country (index into CTRY) | 2 pad
  2 ADM      M x 16: i32 nameFa | i32 nameEn | u16 parent (0xFFFF none) | u8 level (1 province/admin1, 2 county) | u8 pad | u16 country | 2 pad
  3 CTRY     K x 12: i32 nameFa | i32 nameEn | i32 iso2
  4 TZ       T x 4 : i32 str
  5 GRID     f32 minLat f32 minLon f32 cell i32 rows i32 cols, then i32[rows*cols+1] record start per cell
  6 IDS      N x 12: i64 id | i32 rec   (sorted by id)
  7 KFA      blob  : per record  0x00 key (0x01 key)*   Persian keys, letters coded 0x80+index in FA_LETTERS
  8 KFA_S    i32[N+1] start of each record's entry in KFA
  9 KLAT     blob latin keys (ascii a-z0-9), same framing     10 KLAT_S
 11 KSK      blob skeleton keys                               12 KSK_S
"""
import pickle, struct, math, os, sys, collections, json, re
from norm import faKey, latKey, skelFa, skelLat, translit, fixFa, FA_LETTERS, hasFa

KINDS = ['CAPITAL', 'PROVINCE_CAPITAL', 'COUNTY_SEAT', 'CITY', 'VILLAGE', 'HAMLET', 'LOCALITY']
FA_CODE = {c: 0x80 + i for i, c in enumerate(FA_LETTERS)}
OUT = NJ_ROOT + '/assets/places/'
os.makedirs(OUT, exist_ok=True)

def encFa(k):
    b = bytearray()
    for ch in k:
        if ch in FA_CODE: b.append(FA_CODE[ch])
        elif ch.isascii() and ch.isalnum(): b.append(ord(ch))
    return bytes(b)

class Pool:
    def __init__(self):
        self.b = bytearray(b'\x00\x00'); self.m = {'': 0}
    def add(self, s):
        s = s or ''
        if s in self.m: return self.m[s]
        e = s.encode('utf-8')[:65535]
        off = len(self.b); self.b += struct.pack('<H', len(e)) + e; self.m[s] = off
        return off

def write(path, places, adm, ctry, tzs, bbox, cell):
    pool = Pool()
    minLat, minLon, maxLat, maxLon = bbox
    rows = int(math.ceil((maxLat - minLat) / cell)); cols = int(math.ceil((maxLon - minLon) / cell))
    def cellOf(p):
        r = min(rows - 1, max(0, int((p['lat'] - minLat) / cell))); c = min(cols - 1, max(0, int((p['lon'] - minLon) / cell)))
        return r * cols + c
    places.sort(key=lambda p: (cellOf(p), -(p['pop'] or 0)))
    tzIdx = {t: i for i, t in enumerate(tzs)}
    rec = bytearray(); starts = [0] * (rows * cols + 1); counts = collections.Counter()
    kfa = bytearray(); kfs = []; klat = bytearray(); kls = []; ksk = bytearray(); kss = []
    for i, p in enumerate(places):
        counts[cellOf(p)] += 1
        pop = p['pop'] if p['pop'] is not None else -1
        if pop < 0 and p['pop'] is not None: pop = -2
        ele = -32768 if p['ele'] is None else max(-32767, min(32767, int(p['ele'])))
        rec += struct.pack('<qiiiiihHBBHHxx', p['id'], round(p['lat'] * 1e6), round(p['lon'] * 1e6), pool.add(p['nameFa']),
                           pool.add(p['nameEn']), pop, ele, 0xFFFF if p['adm'] is None else p['adm'], KINDS.index(p['kind']),
                           (1 if p['approx'] else 0) | (2 if p.get('translit') else 0), tzIdx[p['tz']], p['ctry'])
        # keys: main name first
        fks = []
        for n in [p['nameFa']] + p['altFa']:
            k = encFa(faKey(n))
            if k and k not in fks: fks.append(k)
        lks = []
        for n in [p['nameEn']] + p['altLat']:
            k = latKey(n).encode()
            if k and k not in lks: lks.append(k)
        sks = []
        for s in [skelFa(n) for n in [p['nameFa']] + p['altFa']] + [skelLat(n) for n in [p['nameEn']] + p['altLat']]:
            k = s.encode('ascii', 'ignore')
            if k and k not in sks: sks.append(k)
        for blob, st, ks in ((kfa, kfs, fks), (klat, kls, lks), (ksk, kss, sks)):
            st.append(len(blob)); blob += b'\x00' + b'\x01'.join(ks)
    for blob, st in ((kfa, kfs), (klat, kls), (ksk, kss)):
        st.append(len(blob)); blob += b'\x00'
    acc = 0
    for c in range(rows * cols):
        starts[c] = acc; acc += counts[c]
    starts[-1] = acc
    admb = bytearray()
    for a in adm:
        admb += struct.pack('<iiHBxHxx', pool.add(a['fa']), pool.add(a['en']), 0xFFFF if a['parent'] is None else a['parent'], a['level'], a['ctry'])
    ctb = bytearray()
    for c in ctry: ctb += struct.pack('<iii', pool.add(c['fa']), pool.add(c['en']), pool.add(c['iso']))
    tzb = bytearray()
    for t in tzs: tzb += struct.pack('<i', pool.add(t))
    grid = struct.pack('<fffii', minLat, minLon, cell, rows, cols) + struct.pack('<%di' % len(starts), *starts)
    ids = sorted((p['id'], i) for i, p in enumerate(places))
    idb = b''.join(struct.pack('<qi', a, b) for a, b in ids)
    secs = [bytes(pool.b), bytes(rec), bytes(admb), bytes(ctb), bytes(tzb), grid, idb,
            bytes(kfa), struct.pack('<%di' % len(kfs), *kfs), bytes(klat), struct.pack('<%di' % len(kls), *kls),
            bytes(ksk), struct.pack('<%di' % len(kss), *kss)]
    head = 4 + 4 + 4 + 4 + 8 * len(secs)
    offs = []; pos = (head + 3) & ~3
    for s in secs:
        offs.append((pos, len(s))); pos = (pos + len(s) + 3) & ~3
    with open(path, 'wb') as f:
        f.write(b'NJPL' + struct.pack('<iii', 1, len(places), len(secs)))
        for o, l in offs: f.write(struct.pack('<ii', o, l))
        for (o, l), s in zip(offs, secs):
            f.write(b'\x00' * (o - f.tell())); f.write(s)
    sizes = dict(zip(['STR', 'REC', 'ADM', 'CTRY', 'TZ', 'GRID', 'IDS', 'KFA', 'KFA_S', 'KLAT', 'KLAT_S', 'KSK', 'KSK_S'], [l for _, l in offs]))
    print(path, os.path.getsize(path), sizes)
    return places

# ---------------- Iran ----------------
d = pickle.load(open('work/ir_places.pkl', 'rb'))
prov, county = d['prov'], d['county']
admin = pickle.load(open('work/osm_admin.pkl', 'rb'))
from norm import faKey as FK
provEn = {}; countyEn = {}
for a in admin:
    if a['level'] == 4 and a['iso'].startswith('IR-'):
        provEn[a['iso'][3:]] = re.sub(r' Province$', '', a['name_en'] or '')
cByKey = collections.defaultdict(list)
for i, c in county.items(): cByKey[FK(c['name'])].append(i)
for a in admin:
    if a['level'] == 5 and a['name_en']:
        nm = re.sub(r'^(شهرستان|ویژه)\s*', '', fixFa(a['name_fa'] or a['name'])); nm = re.sub(r'^ویژه\s*', '', nm)
        for i in cByKey.get(FK(nm), []): countyEn.setdefault(i, re.sub(r' County$', '', a['name_en']))
adm = []; admIdx = {}
for i, p in sorted(prov.items(), key=lambda x: x[1]['code']):
    admIdx[i] = len(adm); adm.append(dict(fa=p['name'], en=provEn.get(p['code']) or translit(p['name']), parent=None, level=1, ctry=0))
for i, c in sorted(county.items(), key=lambda x: (prov[x[1]['prov']]['code'], x[1]['code'])):
    admIdx[i] = len(adm); adm.append(dict(fa=c['name'], en=countyEn.get(i) or translit(c['name']), parent=admIdx[c['prov']], level=2, ctry=0))
EXTRA = []   # no extra hand-added settlements
import latfa
DI = latfa.Dict()
for p in d['places']:
    if p['nameFa'] and p['nameEn']: DI.learn(p['nameEn'], p['nameFa'])
def irFa(en):
    en = re.sub(r'-e\b', ' ', latfa.fold(en.replace('`', '').replace("'", ''), 'fa'))
    out = []
    for w in re.findall(r'[a-z0-9]+', en):
        lw = w
        if lw == 'e': continue
        g = DI.get(lw)
        if not g and lw.endswith('abad') and len(lw) > 5:
            st = lw[:-4]; g = (DI.get(st) or latfa.word(st, 'fa')) + ' آباد'
        out.append(g or latfa.word(lw, 'fa'))
    return ' '.join(x for x in out if x)
nIrTr = 0
_n0 = len(d['places'])
d['places'] = [p for p in d['places'] if p['nameFa'] or not (re.search(r'\(\d|\d{4,}', p['nameEn'] or (p['altLat'] or [''])[0]) or len(p['nameEn'] or (p['altLat'] or [''])[0]) <= 2)]
print('Iran: dropped', _n0 - len(d['places']), 'unnamed/survey-point records')
for p in d['places']:
    if not p['nameEn'] and p['altLat']: p['nameEn'] = p['altLat'][0]
    if not p['nameFa'] and hasFa(p['nameEn']): p['nameFa'] = fixFa(p['nameEn']); p['nameEn'] = translit(p['nameFa']); continue
    if not p['nameFa'] and p['nameEn']:
        p['nameFa'] = irFa(p['nameEn']); p['translit'] = True; nIrTr += 1
print('Iran: Persian name transliterated from the romanized name for', nIrTr, 'places')
with open(NJ_ROOT + '/docs/places_translit_iran.tsv', 'w', encoding='utf-8') as fo:
    fo.write('id\tromanized\tpersian_transliteration\n')
    for p in d['places']:
        if p.get('translit'): fo.write('%s\t%s\t%s\n' % (p['id'], p['nameEn'], p['nameFa']))
irp = []
for p in d['places'] + EXTRA:
    a = admIdx.get(p['county']) if p['county'] else admIdx.get(p['prov'])
    q = dict(p); q['adm'] = a; q['tz'] = 'Asia/Tehran'; q['ctry'] = 0
    irp.append(q)
write(OUT + 'ir.bin', irp, adm, [dict(fa='ایران', en='Iran', iso='IR')], ['Asia/Tehran'], (24.0, 43.0, 40.5, 64.0), 0.1)
json.dump(dict(provinces_en=sum(1 for a in adm if a['level'] == 1 and a['en']), counties_en_from_osm=len(countyEn)), open('work/ir_admin_stats.json', 'w'))

# ---------------- World ----------------
w = pickle.load(open('work/world_places.pkl', 'rb'))
cl = sorted(w['countries'].values(), key=lambda c: c['iso'])
cIdx = {c['iso']: i for i, c in enumerate(cl)}
adm = []; aIdx = {}
for code, a in sorted(w['admin1'].items()):
    if a['cc'] not in cIdx: continue
    aIdx[code] = len(adm); adm.append(dict(fa=a['fa'], en=a['en'], parent=None, level=1, ctry=cIdx[a['cc']]))
tzs = sorted(set(p['tz'] for p in w['places']))
wp = []
for p in w['places']:
    if p['cc'] not in cIdx: continue
    q = dict(p); q['adm'] = aIdx.get(p['admin1']); q['ctry'] = cIdx[p['cc']]
    wp.append(q)
write(OUT + 'world.bin', wp, adm, cl, tzs, (-90.0, -180.0, 90.0, 180.0), 1.0)
