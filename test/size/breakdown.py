#!/usr/bin/env python3
"""APK size breakdown: compressed (in-APK) and raw size per category / asset folder / file. Usage: breakdown.py <apk> [top_n]"""
import sys, zipfile, os, collections
apk = sys.argv[1]; top = int(sys.argv[2]) if len(sys.argv) > 2 else 60
z = zipfile.ZipFile(apk); tot = os.path.getsize(apk)
def cat(n):
    if n.endswith('.dex'): return 'dex'
    if n.startswith('assets/fonts/'): return 'fonts'
    if n.startswith('assets/tex/'): return 'textures (assets/tex)'
    if n.startswith('assets/'): return 'assets/' + n.split('/')[1] if n.count('/') > 1 else 'assets/(root)'
    if n.startswith('lib/'): return 'native libs'
    if n.startswith('res/') or n == 'resources.arsc': return 'resources (res/ + arsc)'
    if n.startswith('META-INF'): return 'META-INF'
    return 'other (' + n + ')'
c = collections.defaultdict(lambda: [0, 0, 0])
for i in z.infolist():
    k = cat(i.filename); c[k][0] += i.compress_size; c[k][1] += i.file_size; c[k][2] += 1
print(f"APK {apk}: {tot} bytes = {tot/1048576:.2f} MiB, {len(z.infolist())} entries")
print(f"{'category':40s} {'in-APK':>11s} {'raw':>11s} {'files':>6s}")
for k, (a, b, n) in sorted(c.items(), key=lambda x: -x[1][0]):
    print(f"{k:40s} {a:11d} {b:11d} {n:6d}")
print(f"\nTop {top} entries (in-APK bytes, raw bytes, method):")
for i in sorted(z.infolist(), key=lambda i: -i.compress_size)[:top]:
    print(f"{i.compress_size:11d} {i.file_size:11d} {'DEFL' if i.compress_type == 8 else 'STOR'}  {i.filename}")
