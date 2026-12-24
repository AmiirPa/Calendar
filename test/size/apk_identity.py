#!/usr/bin/env python3
"""v13.2 size gate, container level. apk_identity.py <apk> <repo> <build dir>
Every entry of the final APK must be byte-identical to its source: assets → the repo file (or, for the NJLZ list, the staged
«.lz» stream), res/ + resources.arsc + AndroidManifest.xml → aapt2's base.apk, classes.dex → R8's output; no entry missing
or added. Entries that the platform opens with openFd()/mmap (audio, resources.arsc) must be STORED and 4-byte aligned."""
import sys, os, zipfile, struct, hashlib
apk, repo, B = sys.argv[1:4]
z = zipfile.ZipFile(apk); base = zipfile.ZipFile(os.path.join(B, 'base.apk'))
man = {l.split('\t')[1]: l.split('\t')[0] for l in open(os.path.join(B, 'njlz_manifest.tsv')).read().splitlines() if l}
fail = []; n = 0
names = [i.filename for i in z.infolist()]
exp = set(base.namelist()) | {'classes.dex'}
if set(names) - {'META-INF/MANIFEST.MF'} - {x for x in names if x.startswith('META-INF/')} != exp: fail.append(f'entry set differs: +{sorted(set(names)-exp)[:5]} -{sorted(exp-set(names))[:5]}')
raw = open(apk, 'rb').read()
for i in z.infolist():
    d = z.read(i); f = i.filename; n += 1
    if f.startswith('META-INF/'): continue
    if f == 'classes.dex': src = open(os.path.join(B, 'dexout', 'classes.dex'), 'rb').read()
    elif f.startswith('assets/'):
        rel = f[7:]
        if rel in man: src = open(os.path.join(B, 'assets_apk', rel), 'rb').read()
        else: src = open(os.path.join(repo, 'assets', rel), 'rb').read()
    else: src = base.read(f)
    if d != src: fail.append('bytes differ: ' + f)
    if f == 'resources.arsc' or f.endswith(('.ogg', '.opus', '.mp3')):
        if i.compress_type != 0: fail.append('must be stored: ' + f)
        nl, el = struct.unpack_from('<HH', raw, i.header_offset + 26)
        if (i.header_offset + 30 + nl + el) % 4: fail.append('not 4-aligned: ' + f)
# every repo asset is shipped (as itself or as a listed .lz), except tools/size/not_shipped.txt
ns = {l.split('#')[0].strip() for l in open(os.path.join(repo, 'tools/size/not_shipped.txt')) if l.split('#')[0].strip()}
inv = {v: k for k, v in man.items()}
for root, _, files in os.walk(os.path.join(repo, 'assets')):
    for x in files:
        rel = os.path.relpath(os.path.join(root, x), os.path.join(repo, 'assets'))
        if rel in ns: continue
        if 'assets/' + rel not in names and rel not in inv: fail.append('repo asset not shipped: ' + rel)
for x in fail[:30]: print('FAIL', x)
print(f'APK identity: {n} entries checked, {len(man)} NJLZ, {len(fail)} failures')
sys.exit(1 if fail else 0)
