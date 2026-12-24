#!/usr/bin/env python3
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '..'))
"""v12.0.4 patch of assets/places/ir.bin (NJPL v1) — keeps every section and record order, only:
  1. for rows of docs/places_fa_review.tsv whose record has no Persian name: sets nameFa ONLY when GeoNames has exactly one
     distinct Arabic-script alternate name tagged isolanguage=fa AND its consonant skeleton equals the romanized name's
     skeleton. Everything else is written to docs/places_fa_review_v1204.tsv as «needs review».
Run: cd tools/places && python3 ../../tools12/irbin_patch.py
"""
import struct, sys, collections, os, re
sys.path.insert(0, NJ_ROOT + '/tools/places')
from norm import faKey, latKey, skelFa, skelLat, fixFa, FA_LETTERS, hasFa
N = NJ_ROOT
P = N + '/assets/places/ir.bin'
d = open(P, 'rb').read()
assert d[:4] == b'NJPL'
ver, cnt, ns = struct.unpack_from('<iii', d, 4)
offs = [struct.unpack_from('<ii', d, 16 + 8 * i) for i in range(ns)]
secs = [bytearray(d[o:o + l]) for o, l in offs]
pool = secs[0]
def gs(off):
    if off == 0: return ''
    n = struct.unpack_from('<H', pool, off)[0]; return pool[off + 2:off + 2 + n].decode('utf-8')
pm = {}
def add(s):
    if s in pm: return pm[s]
    e = s.encode('utf-8'); off = len(pool); pool.extend(struct.pack('<H', len(e)) + e); pm[s] = off; return off
FA_CODE = {c: 0x80 + i for i, c in enumerate(FA_LETTERS)}
def encFa(k):
    b = bytearray()
    for ch in k:
        if ch in FA_CODE: b.append(FA_CODE[ch])
        elif ch.isascii() and ch.isalnum(): b.append(ord(ch))
    return bytes(b)
# key blobs → per-record lists
def split(blob, st):
    starts = struct.unpack('<%di' % (cnt + 1), st)
    out = []
    for i in range(cnt):
        e = bytes(blob[starts[i]:starts[i + 1]]); assert e[:1] == b'\x00'
        out.append([k for k in e[1:].split(b'\x01') if k])
    return out
kfa = split(secs[7], secs[8]); klat = split(secs[9], secs[10]); ksk = split(secs[11], secs[12])
REC = 40
ids = {}
for i in range(cnt):
    rid = struct.unpack_from('<q', secs[1], REC * i)[0]; ids[rid] = i
def rec(i):
    return struct.unpack_from('<qiiii', secs[1], REC * i)
def addKeys(i, fa=(), lat=()):
    for n in fa:
        k = encFa(faKey(n))
        if k and k not in kfa[i]: kfa[i].append(k)
        s = skelFa(n).encode('ascii', 'ignore')
        if s and s not in ksk[i]: ksk[i].append(s)
    for n in lat:
        k = latKey(n).encode()
        if k and k not in klat[i]: klat[i].append(k)
        s = skelLat(n).encode('ascii', 'ignore')
        if s and s not in ksk[i]: ksk[i].append(s)
log = []
# review list
alt = collections.defaultdict(list)
want = set()
rows = [l.rstrip('\n').split('\t') for l in open(N + '/docs/places_fa_review.tsv', encoding='utf-8')][1:]
for r in rows: want.add(r[0])
with open(N + '/tools/places/raw/altIR/IR.txt', encoding='utf-8') as f:
    for l in f:
        c = l.rstrip('\n').split('\t')
        if c[1] in want: alt[c[1]].append(c)
applied = []; review = []
for r in rows:
    gid, lat_name = r[0], r[1]
    i = ids.get(int(gid))
    if i is None: review.append(r + ['record not in ir.bin']); continue
    if hasFa(gs(rec(i)[3])): review.append(r + ['record already has a Persian name: ' + gs(rec(i)[3])]); continue
    fa = sorted(set(fixFa(c[3]) for c in alt[gid] if c[2] == 'fa' and hasFa(c[3]) and not re.search('[A-Za-z]', c[3])
                    and not (len(c) > 7 and (c[6] == '1' or c[7] == '1'))))   # skip colloquial/historic
    if len(fa) != 1: review.append(r + ['GeoNames fa names: %d %s' % (len(fa), ' / '.join(fa))]); continue
    if skelFa(fa[0]) != skelLat(lat_name): review.append(r + ['fa name %s does not match romanized %s (skeleton %s≠%s)' % (fa[0], lat_name, skelFa(fa[0]), skelLat(lat_name))]); continue
    o = REC * i
    struct.pack_into('<i', secs[1], o + 16, add(fa[0]))
    fl = secs[1][o + 33]; secs[1][o + 33] = fl & ~2          # no longer a transliteration
    addKeys(i, fa=[fa[0]])
    applied.append((gid, lat_name, fa[0]))
# rebuild key sections
def join(lists):
    blob = bytearray(); st = []
    for ks in lists: st.append(len(blob)); blob += b'\x00' + b'\x01'.join(ks)
    st.append(len(blob)); blob += b'\x00'
    return blob, struct.pack('<%di' % len(st), *st)
secs[7], secs[8] = join(kfa); secs[9], secs[10] = join(klat); secs[11], secs[12] = join(ksk)
secs[0] = pool
head = 16 + 8 * ns; pos = (head + 3) & ~3; no = []
for s in secs: no.append((pos, len(s))); pos = (pos + len(s) + 3) & ~3
tmp = P + '.new'
with open(tmp, 'wb') as f:
    f.write(b'NJPL' + struct.pack('<iii', ver, cnt, ns))
    for o, l in no: f.write(struct.pack('<ii', o, l))
    for (o, l), s in zip(no, secs): f.write(b'\x00' * (o - f.tell())); f.write(bytes(s))
os.replace(tmp, P)
with open(N + '/docs/places_fa_applied_v1204.tsv', 'w', encoding='utf-8') as f:
    f.write('geonameid\tname_latin\tname_fa_applied (GeoNames isolanguage=fa, skeleton-matched)\n')
    for a in applied: f.write('\t'.join(a) + '\n')
with open(N + '/docs/places_fa_review_v1204.tsv', 'w', encoding='utf-8') as f:
    f.write('\t'.join(['geonameid', 'name_latin', 'lat', 'lon', 'admin', 'geonames_keys', 'status', 'needs_review_reason']) + '\n')
    for r in review: f.write('\t'.join(r) + '\n')
print('\n'.join(log)); print('applied', len(applied), 'needs review', len(review), 'size', os.path.getsize(P))
