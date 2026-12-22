#!/usr/bin/env python3
"""v13.1.2 vector-art gate: every res/drawable/art_*.xml is a valid VectorDrawable (vector root, viewport, theme-attr tint),
≤ 8 paths and ≤ 4 KB, uses only the path commands the in-app renderer reads, is listed in VecArt.NAMES, is referenced from Kotlin
outside that list, has a licence row in assets/licenses12/vector_art.tsv, and directional art (notes, search) is autoMirrored.
The generator must reproduce the files byte for byte."""
import os, re, sys, subprocess, glob
N = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
fails = []
before = {f: open(f, 'rb').read() for f in glob.glob(f'{N}/res/drawable/art_*.xml')}
subprocess.run([sys.executable, f'{N}/tools/art/build_vectors.py'], check=True, capture_output=True)
for f, b in before.items():
    if open(f, 'rb').read() != b: fails.append(f'{os.path.basename(f)} not reproducible from tools/art/build_vectors.py')
va = open(f'{N}/src/main/java/ir/nojum/calendar/gfx/ui/VecArt.kt').read()
names = re.findall(r'"(art_\w+)"', va[va.index('val NAMES'):va.index('\n', va.index('val NAMES'))])
lic = {l.split('\t')[0] for l in open(f'{N}/assets/licenses12/vector_art.tsv') if not l.startswith('#')}
src = ''
for root, _, fs in os.walk(f'{N}/src/main/java'):
    for x in fs:
        if x.endswith('.kt'): src += open(os.path.join(root, x)).read() + '\n'
src_wo = src.replace(va[va.index('val NAMES'):va.index('\n', va.index('val NAMES'))], '')
files = sorted(os.path.basename(f)[:-4] for f in glob.glob(f'{N}/res/drawable/art_*.xml'))
for n in files:
    s = open(f'{N}/res/drawable/{n}.xml').read(); paths = re.findall(r'android:pathData="([^"]*)"', s)
    ok = ('<vector' in s and 'android:viewportWidth' in s and 'android:tint="?android:attr/' in s)
    if not ok: fails.append(f'{n}: not a themed VectorDrawable')
    if not 1 <= len(paths) <= 8: fails.append(f'{n}: {len(paths)} paths (1..8)')
    if len(s.encode()) > 4096: fails.append(f'{n}: {len(s.encode())} bytes > 4096')
    if any(re.search(r'[^MLQCZHVmlqczhv0-9.,\- ]', d) for d in paths): fails.append(f'{n}: unsupported path command')
    if n not in names: fails.append(f'{n}: not in VecArt.NAMES')
    if src_wo.count(f'"{n}"') < 1: fails.append(f'{n}: never referenced')
    if n not in lic: fails.append(f'{n}: no licence row')
    if (n in ('art_notes', 'art_search')) != ('autoMirrored="true"' in s): fails.append(f'{n}: autoMirrored wrong')
    print(f'  {n}: {len(paths)} paths, {len(s.encode())} B')
for n in names:
    if n not in files: fails.append(f'{n}: listed but missing')
for f in fails: print('FAIL', f)
print(f'ART GATE: {len(files)} drawables, failures={len(fails)}'); sys.exit(1 if fails else 0)
