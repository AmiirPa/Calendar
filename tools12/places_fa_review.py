#!/usr/bin/env python3
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '..'))
"""Item 8 (place names): list Iranian places in assets/places/ir.bin whose Persian name is missing (Latin only), and look for any
Arabic-script name key GeoNames has for the same geonameid (fa / azb / ar / unspecified). Nothing is invented: rows without a
GeoNames Arabic-script key are left for human review. Output: docs/places_fa_review.tsv"""
import sys,re,sqlite3,collections; sys.path.insert(0,NJ_ROOT + '/tools12')
import irbin_audit as A
fa=re.compile('[\u0600-\u06FF]')
nofa={r[1]:r for r in A.recs if not fa.search(r[4] or '')}
c=sqlite3.connect(NJ_ROOT + '/assets_v12/places/places.sqlite')
found=collections.defaultdict(list)
for k,pid,kind in c.execute("select key,pid,kind from name where key >= '\u0600' and key < '\u0700'"):
    if pid in nofa: found[pid].append((k,kind))
KB={1:'main',2:'ascii',4:'fa',8:'en',16:'ar',32:'historic',64:'other',128:'preferred'}
with open(NJ_ROOT + '/docs/places_fa_review.tsv','w') as f:
    f.write('geonameid\tname_latin\tlat\tlon\tadmin\tgeonames_arabic_script_keys(kind)\tstatus\n')
    for pid,r in sorted(nofa.items(), key=lambda x: x[1][5]):
        ks=found.get(pid,[]); st='has GeoNames Arabic-script key (normalized; review)' if ks else 'NO Persian name in GeoNames — needs human transliteration'
        f.write(f"{pid}\t{r[5]}\t{r[2]:.5f}\t{r[3]:.5f}\t{A.adm(r[7])}\t{'; '.join(k+'('+'|'.join(v for b,v in KB.items() if kd&b)+')' for k,kd in ks)}\t{st}\n")
print('latin-only records', len(nofa), 'with an Arabic-script GeoNames key', len(found))
