#!/usr/bin/env python3
"""v12.4 size: lossless "NJPZ" packing of an NJPL places file (assets/places/ir.bin) so the APK's deflate compresses it better.
Each NJPL section is byte-shuffled by its element width (and offset tables are delta-coded first); the app restores the exact
original bytes at load (places/NjPack.kt). Usage: pack_njpz.py in.njpl out.bin   |   pack_njpz.py -d in.bin out.njpl"""
import struct, sys, zlib

def shuf(seg, w):
    n = len(seg) // w; body = seg[:n * w]
    return b''.join(body[j::w] for j in range(w)) + seg[n * w:]

def unshuf(seg, w, ln):
    n = ln // w; out = bytearray(ln)
    for j in range(w): out[j:n * w:w] = seg[j * n:(j + 1) * n]
    out[n * w:] = seg[n * w:]
    return bytes(out)

def delta(seg):
    a = struct.unpack(f'<{len(seg)//4}i', seg); p = 0; o = []
    for v in a: o.append((v - p) & 0xffffffff); p = v
    return struct.pack(f'<{len(o)}I', *o)

def undelta(seg):
    a = struct.unpack(f'<{len(seg)//4}I', seg); p = 0; o = []
    for v in a: p = (p + v) & 0xffffffff; o.append(p)
    return struct.pack(f'<{len(o)}I', *o)

def enc(seg):
    """best of raw / shuffle(w) / delta+shuffle4 by deflate size"""
    best = (len(zlib.compress(seg, 9)), 0, 0, seg)
    for w in (4, 8, 12, 40):
        if len(seg) % w == 0 and len(seg) >= 4 * w:
            d = shuf(seg, w); c = len(zlib.compress(d, 9))
            if c < best[0]: best = (c, 1, w, d)
    if len(seg) % 4 == 0 and len(seg) >= 16:
        d = shuf(delta(seg), 4); c = len(zlib.compress(d, 9))
        if c < best[0]: best = (c, 2, 4, d)
    return best[1:]

def pack(b):
    assert b[:4] == b'NJPL'
    ns = struct.unpack_from('<i', b, 12)[0]
    secs = sorted(struct.unpack_from('<ii', b, 16 + 8 * i) for i in range(ns))
    regions = []; pos = 0
    for o, l in secs:
        if o > pos: regions.append((pos, o - pos, False))
        regions.append((o, l, True)); pos = o + l
    if pos < len(b): regions.append((pos, len(b) - pos, False))
    out = bytearray(b'NJPZ' + struct.pack('<iii', 1, len(b), len(regions)))
    for o, l, sec in regions:
        seg = b[o:o + l]
        codec, w, data = enc(seg) if sec else (0, 0, seg)
        out += struct.pack('<BBii', codec, w, l, len(data)) + data
    return bytes(out)

def unpack(p):
    assert p[:4] == b'NJPZ'; ver, total, n = struct.unpack_from('<iii', p, 4); q = 16; out = bytearray()
    for _ in range(n):
        codec, w, l, el = struct.unpack_from('<BBii', p, q); q += 10; d = p[q:q + el]; q += el
        if codec == 0: seg = d
        elif codec == 1: seg = unshuf(d, w, l)
        else: seg = undelta(unshuf(d, 4, l))
        out += seg
    assert len(out) == total
    return bytes(out)

if __name__ == '__main__':
    if sys.argv[1] == '-d': open(sys.argv[3], 'wb').write(unpack(open(sys.argv[2], 'rb').read()))
    else:
        src = open(sys.argv[1], 'rb').read(); p = pack(src); assert unpack(p) == src
        open(sys.argv[2], 'wb').write(p); print(len(src), len(zlib.compress(src, 9)), '->', len(p), len(zlib.compress(p, 9)))
