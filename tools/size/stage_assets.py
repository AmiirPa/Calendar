#!/usr/bin/env python3
"""v13.2 size: stage the APK's assets. stage_assets.py <repo assets dir> <out dir> <cache dir>
Mirrors <repo assets> into <out> (hard links), except the files in njlz_list.txt, which are written as «name.lz» (NJLZ).
Packed streams are cached by SHA-256 of their input, so only changed files are re-packed. Writes <out>/../njlz_manifest.tsv
(original path, shipped path, raw size, packed size, raw sha256) for test/size/njlz_gate.sh."""
import os, sys, gzip, hashlib, shutil
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import njlz

src, out, cache = sys.argv[1:4]
here = os.path.dirname(os.path.abspath(__file__))
pack = {}
for line in open(os.path.join(here, 'njlz_list.txt'), encoding='utf-8'):
    line = line.split('#', 1)[0].strip()
    if not line: continue
    p = line.split()
    pack[p[0]] = p[2] if len(p) == 3 and p[1] == 'as' else p[0]
for p in pack: assert os.path.isfile(os.path.join(src, p)), 'njlz_list: missing ' + p
os.makedirs(out, exist_ok=True); os.makedirs(cache, exist_ok=True)
ver = hashlib.sha256(open(njlz.__file__, 'rb').read()).hexdigest()[:12]
want = set(); man = []
for root, _, files in os.walk(src):
    for f in files:
        sp = os.path.join(root, f); rel = os.path.relpath(sp, src)
        if rel in pack:
            raw = open(sp, 'rb').read()
            if rel.endswith('.gz') and pack[rel] != rel: raw = gzip.decompress(raw)
            h = hashlib.sha256(raw).hexdigest(); cp = os.path.join(cache, f'{h}.{ver}.lz')
            if not os.path.exists(cp):
                open(cp + '.tmp', 'wb').write(njlz.pack(raw)); os.replace(cp + '.tmp', cp); print('[njlz] packed', rel)
            dst_rel = pack[rel] + '.lz'
            man.append((rel, dst_rel, len(raw), os.path.getsize(cp), h)); sp = cp
        else:
            dst_rel = rel
        dp = os.path.join(out, dst_rel); want.add(dst_rel)
        os.makedirs(os.path.dirname(dp), exist_ok=True)
        if os.path.exists(dp) and (os.path.samefile(dp, sp) or (os.path.getsize(dp) == os.path.getsize(sp) and int(os.path.getmtime(dp)) == int(os.path.getmtime(sp)))): continue
        if os.path.lexists(dp): os.remove(dp)
        try: os.link(sp, dp)
        except OSError: shutil.copy2(sp, dp)
for root, dirs, files in os.walk(out, topdown=False):   # drop anything no longer staged
    for f in files:
        rel = os.path.relpath(os.path.join(root, f), out)
        if rel not in want: os.remove(os.path.join(root, f))
    if root != out and not os.listdir(root): os.rmdir(root)
with open(os.path.join(os.path.dirname(os.path.abspath(out)), 'njlz_manifest.tsv'), 'w') as m:
    for r in sorted(man): m.write('\t'.join(map(str, r)) + '\n')
print(f'[assets] staged {len(want)} files, {len(man)} NJLZ-packed: ' + ', '.join(f'{r[0]} {r[2]}->{r[3]}' for r in sorted(man)))
