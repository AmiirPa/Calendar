import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
"""Full decode / re-encode of NJPL v1 place files (assets/places/ir.bin, world.bin). Layout: tools/places/build_bin.py.
Decoded records keep their raw key lists, so a round trip without edits is byte-identical in content (string pool order
may differ). Used by apply_ir.py (v12.0.13 #55/#62)."""
import struct, math, os, sys
sys.path.insert(0, NJ_ROOT + '/tools/places')
from norm import faKey, latKey, skelFa, skelLat, FA_LETTERS
FA_CODE = {c: 0x80 + i for i, c in enumerate(FA_LETTERS)}
def encFa(k):
    b = bytearray()
    for ch in k:
        if ch in FA_CODE: b.append(FA_CODE[ch])
        elif ch.isascii() and ch.isalnum(): b.append(ord(ch))
    return bytes(b)
def keysFor(fa=(), lat=()):
    fk, lk, sk = [], [], []
    for n in fa:
        k = encFa(faKey(n)); s = skelFa(n).encode('ascii', 'ignore')
        if k and k not in fk: fk.append(k)
        if s and s not in sk: sk.append(s)
    for n in lat:
        k = latKey(n).encode(); s = skelLat(n).encode('ascii', 'ignore')
        if k and k not in lk: lk.append(k)
        if s and s not in sk: sk.append(s)
    return fk, lk, sk
class Njpl:
    def __init__(self, path):
        d = open(path, 'rb').read()
        if d[:4] == b'NJPZ':   # v12.4: assets/places/ir.bin is NJPZ-packed (tools/places/pack_njpz.py)
            import importlib.util, os
            _s = importlib.util.spec_from_file_location('pack_njpz', os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../tools/places/pack_njpz.py'))
            _m = importlib.util.module_from_spec(_s); _s.loader.exec_module(_m); d = _m.unpack(d)
        assert d[:4] == b'NJPL'
        ver, cnt, ns = struct.unpack_from('<iii', d, 4); assert ver == 1 and ns == 13
        offs = [struct.unpack_from('<ii', d, 16 + 8 * i) for i in range(ns)]
        S = [d[o:o + l] for o, l in offs]
        def gs(off):
            if off == 0: return ''
            n = struct.unpack_from('<H', S[0], off)[0]; return S[0][off + 2:off + 2 + n].decode('utf-8')
        def split(blob, st):
            starts = struct.unpack('<%di' % (cnt + 1), st)
            return [[k for k in blob[starts[i] + 1:starts[i + 1]].split(b'\x01') if k] for i in range(cnt)]
        kfa, klat, ksk = split(S[7], S[8]), split(S[9], S[10]), split(S[11], S[12])
        self.recs = []
        for i in range(cnt):
            rid, lat, lon, nf, ne, pop, ele, adm, kind, flags, tz, ct = struct.unpack_from('<qiiiiihHBBHH', S[1], 40 * i)
            self.recs.append(dict(id=rid, lat=lat, lon=lon, fa=gs(nf), en=gs(ne), pop=pop, ele=ele, adm=adm, kind=kind, flags=flags,
                                  tz=tz, ctry=ct, kfa=kfa[i], klat=klat[i], ksk=ksk[i]))
        self.adm = []
        for j in range(len(S[2]) // 16):
            nf, ne, par, lev, ct = struct.unpack_from('<iiHBxH', S[2], 16 * j)
            self.adm.append(dict(fa=gs(nf), en=gs(ne), par=par, lev=lev, ctry=ct))
        self.ctry = [dict(fa=gs(a), en=gs(b), iso=gs(c)) for a, b, c in struct.iter_unpack('<iii', S[3])]
        self.tz = [gs(a) for (a,) in struct.iter_unpack('<i', S[4])]
        self.grid = struct.unpack_from('<fffii', S[5], 0)
    def write(self, path):
        pool = bytearray(b'\x00\x00'); pm = {'': 0}
        def add(s):
            if s in pm: return pm[s]
            e = s.encode('utf-8'); o = len(pool); pool.extend(struct.pack('<H', len(e)) + e); pm[s] = o; return o
        minLat, minLon, cell, rows, cols = self.grid; cell = round(cell, 6)
        def cellOf(r):
            a = min(rows - 1, max(0, int((r['lat'] / 1e6 - minLat) / cell))); b = min(cols - 1, max(0, int((r['lon'] / 1e6 - minLon) / cell)))
            return a * cols + b
        # stable: keep existing order inside a cell (records are pre-sorted by cell, -pop); new records go by -pop
        order = sorted(range(len(self.recs)), key=lambda i: (cellOf(self.recs[i]), self.recs[i].get('_new', 0), -(self.recs[i]['pop'] if self.recs[i].get('_new') else 0), i))
        recs = [self.recs[i] for i in order]
        rec = bytearray(); counts = [0] * (rows * cols)
        blobs = [bytearray(), bytearray(), bytearray()]; sts = [[], [], []]
        for r in recs:
            counts[cellOf(r)] += 1
            rec += struct.pack('<qiiiiihHBBHHxx', r['id'], r['lat'], r['lon'], add(r['fa']), add(r['en']), r['pop'], r['ele'], r['adm'],
                               r['kind'], r['flags'], r['tz'], r['ctry'])
            for j, ks in enumerate((r['kfa'], r['klat'], r['ksk'])):
                sts[j].append(len(blobs[j])); blobs[j] += b'\x00' + b'\x01'.join(ks)
        for j in range(3): sts[j].append(len(blobs[j])); blobs[j] += b'\x00'
        starts = []; acc = 0
        for c in counts: starts.append(acc); acc += c
        starts.append(acc)
        admb = b''.join(struct.pack('<iiHBxHxx', add(a['fa']), add(a['en']), a['par'], a['lev'], a['ctry']) for a in self.adm)
        ctb = b''.join(struct.pack('<iii', add(c['fa']), add(c['en']), add(c['iso'])) for c in self.ctry)
        tzb = b''.join(struct.pack('<i', add(t)) for t in self.tz)
        grid = struct.pack('<fffii', *self.grid) + struct.pack('<%di' % len(starts), *starts)
        ids = sorted((r['id'], i) for i, r in enumerate(recs))
        assert len(set(a for a, _ in ids)) == len(ids), 'duplicate ids'
        idb = b''.join(struct.pack('<qi', a, b) for a, b in ids)
        secs = [bytes(pool), bytes(rec), admb, ctb, tzb, grid, idb, bytes(blobs[0]), struct.pack('<%di' % len(sts[0]), *sts[0]),
                bytes(blobs[1]), struct.pack('<%di' % len(sts[1]), *sts[1]), bytes(blobs[2]), struct.pack('<%di' % len(sts[2]), *sts[2])]
        head = 16 + 8 * len(secs); pos = (head + 3) & ~3; offs = []
        for s in secs: offs.append((pos, len(s))); pos = (pos + len(s) + 3) & ~3
        tmp = path + '.tmp'
        with open(tmp, 'wb') as f:
            f.write(b'NJPL' + struct.pack('<iii', 1, len(recs), len(secs)))
            for o, l in offs: f.write(struct.pack('<ii', o, l))
            for (o, l), s in zip(offs, secs): f.write(b'\x00' * (o - f.tell())); f.write(s)
        os.replace(tmp, path)
        self.recs = recs
        return os.path.getsize(path)
