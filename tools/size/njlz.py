#!/usr/bin/env python3
"""NJLZ packer (v13.2 size). Format: see src/main/java/ir/nojum/calendar/core/Lzma.kt.
  njlz.py pack <in> <out>      raw LZMA1 (liblzma preset 9e, the best of a few lc/lp/pb choices), verified by decoding
  njlz.py unpack <in> <out>    reference decoder (liblzma) for tests
Deterministic: the same input always gives the same output (liblzma is deterministic; candidates tried in a fixed order)."""
import sys, lzma, struct, zlib

CANDIDATES = [(3, 0, 2), (0, 2, 2), (1, 0, 0), (0, 0, 0), (2, 0, 0), (4, 0, 0), (0, 1, 1), (3, 0, 0)]

def pack(data: bytes) -> bytes:
    dict_size = max(1 << 16, min(1 << 26, 1 << max(16, (len(data) - 1).bit_length())))
    best = None
    sample = data if len(data) <= (1 << 21) else data[:1 << 21]   # choose lc/lp/pb on the first 2 MiB (speed), then pack all
    if sample is not data:
        sz = {}
        for lc, lp, pb in CANDIDATES:
            f = [{'id': lzma.FILTER_LZMA1, 'preset': 9 | lzma.PRESET_EXTREME, 'dict_size': dict_size, 'lc': lc, 'lp': lp, 'pb': pb}]
            sz[(lc, lp, pb)] = len(lzma.compress(sample, format=lzma.FORMAT_RAW, filters=f))
        cands = [min(CANDIDATES, key=lambda k: (sz[k], CANDIDATES.index(k)))]
    else:
        cands = CANDIDATES
    for lc, lp, pb in cands:
        f = [{'id': lzma.FILTER_LZMA1, 'preset': 9 | lzma.PRESET_EXTREME, 'dict_size': dict_size, 'lc': lc, 'lp': lp, 'pb': pb}]
        c = lzma.compress(data, format=lzma.FORMAT_RAW, filters=f)
        if best is None or len(c) < len(best[0]): best = (c, lc, lp, pb)
    c, lc, lp, pb = best
    props = (pb * 5 + lp) * 9 + lc
    hdr = b'NJLZ' + struct.pack('<BBIQI', 1, props, dict_size, len(data), zlib.crc32(data) & 0xFFFFFFFF)
    out = hdr + c
    assert unpack(out) == data
    return out

def unpack(b: bytes) -> bytes:
    assert b[:4] == b'NJLZ' and b[4] == 1
    props, dict_size, n, crc = struct.unpack_from('<BIQI', b, 5)
    lc, lp, pb = props % 9, props // 9 % 5, props // 45
    f = [{'id': lzma.FILTER_LZMA1, 'dict_size': dict_size, 'lc': lc, 'lp': lp, 'pb': pb}]
    d = lzma.LZMADecompressor(format=lzma.FORMAT_RAW, filters=f).decompress(b[22:], max_length=n)
    assert len(d) == n and zlib.crc32(d) & 0xFFFFFFFF == crc
    return d

if __name__ == '__main__':
    op, a, b = sys.argv[1:4]
    src = open(a, 'rb').read()
    open(b, 'wb').write(pack(src) if op == 'pack' else unpack(src))
