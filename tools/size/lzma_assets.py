#!/usr/bin/env python3
"""v13.1.7 size: store the largest offline assets LZMA-compressed (`<name>.lzma`, LZMA-alone container with the real
uncompressed size in the header) instead of deflated in the APK. The app decodes them once on first use with its own
pure-Kotlin decoder (core/Lzma.kt, via core/Res.kt — the list there, Res.LZ, must match ASSETS below); nothing moves online.

Usage: lzma_assets.py pack            — assets/<f> → assets/<f>.lzma (original removed), for every name in ASSETS
       lzma_assets.py unpack <f.lzma> <out>   — decode (used by tests)
Importable: unpack(bytes) -> bytes, read_asset(root, rel) -> bytes (plain file or its .lzma).
"""
import lzma, os, struct, sys

ASSETS = ["places/ir.bin", "v12/ne_geo.bin", "geo/world50.bin", "feat/coast.bin",
          "quran/ar.txt", "quran/quran-uthmani.txt", "quran/fa_ansarian.txt", "quran/fa_fooladvand.txt",
          "quran/fa_ghomshei.txt", "quran/fa_makarem.txt",
          "v121/occ_extra.tsv", "v12/tzdb.bin", "astro/elpmpp02.bin", "astro/vsop87d.bin", "v121/hip_ext.tsv", "feat/world_holidays.txt",
          "feat/world_holidays_fa.tsv", "astro/stars.bin", "v12/shrines.bin"]
TRIALS = [(3, 0, 2), (0, 0, 0), (1, 0, 0), (3, 0, 0), (4, 0, 0), (0, 2, 2)]


def pack(data: bytes) -> bytes:
    best = None
    for lc, lp, pb in TRIALS:
        f = [{"id": lzma.FILTER_LZMA1, "preset": 9 | lzma.PRESET_EXTREME, "lc": lc, "lp": lp, "pb": pb,
              "dict_size": max(1 << 16, min(1 << 25, 1 << (len(data) - 1).bit_length()))}]
        c = lzma.compress(data, format=lzma.FORMAT_ALONE, filters=f)
        if best is None or len(c) < len(best):
            best = c
    out = best[:5] + struct.pack("<Q", len(data)) + best[13:]   # the real size instead of "unknown"
    assert unpack(out) == data
    return out


def unpack(blob: bytes) -> bytes:
    props = blob[0]; lc = props % 9; props //= 9; lp = props % 5; pb = props // 5
    dict_size, size = struct.unpack("<IQ", blob[1:13])
    d = lzma.LZMADecompressor(format=lzma.FORMAT_RAW, filters=[{"id": lzma.FILTER_LZMA1, "lc": lc, "lp": lp, "pb": pb, "dict_size": dict_size}])
    return d.decompress(blob[13:], max_length=size)


def read_asset(root: str, rel: str) -> bytes:
    p = os.path.join(root, rel)
    if os.path.exists(p):
        return open(p, "rb").read()
    return unpack(open(p + ".lzma", "rb").read())


if __name__ == "__main__":
    if sys.argv[1:2] == ["pack"]:
        root = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "assets")
        for rel in ASSETS:
            p = os.path.join(root, rel)
            if not os.path.exists(p) and os.path.exists(p + ".gz"):   # occ_extra.tsv.gz → plain → .lzma
                import gzip; open(p, "wb").write(gzip.decompress(open(p + ".gz", "rb").read())); os.remove(p + ".gz")
            if not os.path.exists(p):
                continue
            d = open(p, "rb").read(); c = pack(d)
            open(p + ".lzma", "wb").write(c); os.remove(p)
            print(f"{rel}: {len(d)} → {len(c)} B")
    elif sys.argv[1:2] == ["unpack"]:
        open(sys.argv[3], "wb").write(unpack(open(sys.argv[2], "rb").read()))
    else:
        sys.exit(__doc__)
