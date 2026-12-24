#!/usr/bin/env python3
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
"""Apply decisions_ir.tsv (+ positions_ir.tsv and additions_ir.tsv from add_missing_ir.py, if present) to ir.bin.
  python3 apply_ir.py [SRC_BIN] [OUT_BIN]      default: assets/places/ir.bin -> tools12/fa_names/out/ir.bin
Every changed record keeps its old spelling as a Persian search key (faKey + skeleton), so old spellings still match.
Flag bit 2 (transliterated, shown as «آوانگاری») is cleared only where a sourced name replaced the transliteration."""
import sys, os, csv, collections, json
os.chdir(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, '.')
from njpl_rw import Njpl, keysFor
N = NJ_ROOT
src = sys.argv[1] if len(sys.argv) > 1 else N + '/assets/places/ir.bin'
dst = sys.argv[2] if len(sys.argv) > 2 else 'out/ir.bin'
os.makedirs(os.path.dirname(os.path.abspath(dst)), exist_ok=True)
f = Njpl(src); size0 = os.path.getsize(src)
byid = {r['id']: r for r in f.recs}
n = collections.Counter()
for row in csv.DictReader(open('decisions_ir.tsv', encoding='utf-8'), delimiter='\t'):
    r = byid.get(int(row['id']))
    if r is None: n['missing'] += 1; continue
    if r['fa'] != row['old_fa']: n['stale'] += 1; continue      # source file changed since decisions were made
    new = row['new_fa']
    fk, lk, sk = keysFor(fa=[new, row['old_fa']])
    r['kfa'] = fk + [k for k in r['kfa'] if k not in fk]        # new name's key first, old keys kept as aliases
    r['ksk'] = sk + [k for k in r['ksk'] if k not in sk]
    r['fa'] = new; r['flags'] = int(row['flags_new'])
    n['applied'] += 1
if os.path.exists('positions_ir.tsv'):
    for row in csv.DictReader(open('positions_ir.tsv', encoding='utf-8'), delimiter='\t'):
        r = byid.get(int(row['id']))
        if r is None or not r['flags'] & 1: continue
        r['lat'] = round(float(row['lat']) * 1e6); r['lon'] = round(float(row['lon']) * 1e6); r['flags'] &= ~1
        if row['osm_name'] and row['osm_name'] != r['fa']:
            fk, lk, sk = keysFor(fa=[row['osm_name']]); r['kfa'] += [k for k in fk if k not in r['kfa']]; r['ksk'] += [k for k in sk if k not in r['ksk']]
        n['position_upgraded'] += 1
added = 0
if os.path.exists('additions_ir.tsv'):
    admByKey = {}
    for row in csv.DictReader(open('additions_ir.tsv', encoding='utf-8'), delimiter='\t'):
        rid = int(row['id'])
        if rid in byid: n['add_dup'] += 1; continue
        fa = row['name_fa']; alts = [a for a in row['alt_fa'].split('|') if a]; en = row['name_en']
        fk, lk, sk = keysFor(fa=[fa] + alts, lat=[en] if en else [])
        r = dict(id=rid, lat=round(float(row['lat']) * 1e6), lon=round(float(row['lon']) * 1e6), fa=fa, en=en,
                 pop=int(row['pop']), ele=int(row['ele']) if row['ele'] else -32768, adm=int(row['adm']), kind=int(row['kind']),
                 flags=int(row['flags']), tz=0, ctry=0, kfa=fk, klat=lk, ksk=sk, _new=1)
        f.recs.append(r); byid[rid] = r; added += 1
n['added'] = added
size1 = f.write(dst)
st = dict(n); st.update(size_before=size0, size_after=size1, records=len(f.recs))
json.dump(st, open('apply_ir_stats.json', 'w'), indent=1)
print(json.dumps(st))
