#!/usr/bin/env python3
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
"""Patch a nojum-places/1 SQLite (places_lite.sqlite or places.sqlite) IN PLACE with the sourced Persian names:
  country.name_fa  <- country_fa.tsv          admin1.name_fa <- admin1_fa.tsv
  IR place.name_fa <- final ir.bin name of the same GeoNames id (out/ir.bin: SCI 1404 / OSM / fa.wikipedia-checked)
  place.name_fa    <- display normalization (harakat, Arabic ي/ك) everywhere
  empty name_fa    <- Wikidata fa label of the GeoNames id (tools/places/wd/wd_<CC>.tsv; disambiguation removed)
Every new/changed Persian name gets a `name` key (kind fa=4; name_top too when the place is in name_top); old keys stay.
  python3 apply_sqlite.py out/places_lite.sqlite [out/ir.bin]"""
import sys, os, csv, re, glob, json, sqlite3, collections
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, HERE)
sys.path.insert(0, NJ_ROOT + '/assets_v12/tools')
from nj_norm import norm
from fanorm import disp
from njpl_rw import Njpl
db_path = sys.argv[1]; irb = sys.argv[2] if len(sys.argv) > 2 and not sys.argv[2].startswith('--') else os.path.join(HERE, 'out/ir.bin')
s0 = os.path.getsize(db_path)
db = sqlite3.connect(db_path); n = collections.Counter()
for r in csv.DictReader(open(os.path.join(HERE, 'country_fa.tsv'), encoding='utf-8'), delimiter='\t'):
    n['country'] += db.execute('UPDATE country SET name_fa=? WHERE cc=? AND IFNULL(name_fa,"")<>?', (r['new_fa'], r['cc'], r['new_fa'])).rowcount
for r in csv.DictReader(open(os.path.join(HERE, 'admin1_fa.tsv'), encoding='utf-8'), delimiter='\t'):
    if r['new_fa']: n['admin1'] += db.execute('UPDATE admin1 SET name_fa=? WHERE code=? AND IFNULL(name_fa,"")<>?', (r['new_fa'], r['code'], r['new_fa'])).rowcount
irn = {}
for x in Njpl(irb).recs:
    if x['id'] < 10**10 and not x['flags'] & 2: irn[x['id']] = x['fa']
wd = {}
for f in glob.glob(NJ_ROOT + '/tools/places/wd/wd_*.tsv'):
    for l in open(f, encoding='utf-8').read().split('\n')[1:]:
        c = l.split('\t')
        if len(c) > 1:
            m = re.match(r'"(.*)"@fa', c[1]); v = disp(re.split(r'[،,(]', m.group(1) if m else c[1])[0])
            if v and re.search('[\u0600-\u06ff]', v) and not re.search('[A-Za-z]', v): wd[int(c[0].strip('"'))] = v
top = set(r[0] for r in db.execute('SELECT DISTINCT pid FROM name_top'))
upd = []; keys = []
for pid, cc, fa, pop in db.execute('SELECT id,cc,name_fa,pop FROM place'):
    new = fa; why = None
    if cc == 'IR' and pid in irn and irn[pid] and irn[pid] != fa: new = irn[pid]; why = 'ir'
    elif fa and disp(fa) != fa: new = disp(fa); why = 'norm'
    elif not fa and pid in wd: new = wd[pid]; why = 'wd_fill'
    if why:
        upd.append((new, pid)); n['place_' + why] += 1
        k = norm(new)
        if k: keys.append((k, pid, 4, pop or 0))
db.executemany('UPDATE place SET name_fa=? WHERE id=?', upd)
db.executemany('INSERT OR IGNORE INTO name(key,pid,kind,pop) VALUES (?,?,?,?)', keys)
db.executemany('INSERT OR IGNORE INTO name_top(key,pid,kind,pop) VALUES (?,?,?,?)', [k for k in keys if k[1] in top])
db.execute("INSERT OR REPLACE INTO meta(k,v) VALUES('fa_names_v1213', ?)", (json.dumps(dict(n), ensure_ascii=False),))
db.execute("INSERT OR REPLACE INTO meta(k,v) VALUES('attribution_fa_names', 'Persian names: Statistical Centre of Iran (1404 divisions via Hameds/IranCountryDivisions, MIT; census 1395), OpenStreetMap contributors (ODbL), Wikidata (CC0), fa.wikipedia (CC BY-SA 4.0), GeoNames (CC BY 4.0)')")
db.commit()
if '--vacuum' in sys.argv: db.execute('VACUUM')
db.close()
n['size_before'] = s0; n['size_after'] = os.path.getsize(db_path)
print(json.dumps(dict(n)))
