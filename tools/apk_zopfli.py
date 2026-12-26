#!/usr/bin/env python3
"""v13.1.6 size: re-deflate an unsigned APK's compressed entries with Zopfli (standard DEFLATE, so every reader — AssetManager,
Inflater, the package installer — reads them unchanged; only the encoder is better, ~5-7 % smaller). Entries that are STORED stay
stored (resources.arsc, audio opened with openFd, already-compressed images and fonts), except the names in FORCE, which are
streamed through Res.open() and are safe to deflate. Results are cached by content hash, so a rebuild only re-encodes what changed.

Usage: apk_zopfli.py <in.apk> <out.apk> [cache_dir]   (run before zipalign / apksigner)
"""
import hashlib, os, struct, sys, zlib, zipfile

try:
    import zopfli.zopfli as zz
except Exception as ex:  # v13.1.7: fail loudly — a silent copy-through shipped a larger APK without anyone noticing
    sys.exit(f"!! apk_zopfli: the Python 'zopfli' module is missing ({ex}); install it with `pip install zopfli` "
             "or set NJ_NO_ZOPFLI=1 to package without the Zopfli pass")

# STORED in the APK only because aapt2 does not compress them; read whole through Res.open() (Data12.bytes / PlaceDb), never openFd
# v13.1.7: ne_geo.bin is now stored as .lzma (already compressed → stays stored); occasions_desc.sqlite holds LZMA chunks plus
# compressible metadata pages (4.77 → ~4.35 MB deflated), which aapt2 leaves stored because the ratio is above its threshold.
# Sql12Android copies the DB through AssetManager.open() (a stream), so deflating it is safe.
FORCE = {"assets/v12/ne_geo.bin", "assets/v12db/occasions_desc.sqlite"}
ITER_SMALL, ITER_BIG, BIG = 15, 5, 2_000_000


def zopfli_raw(data: bytes) -> bytes:
    return zz.compress(data, numiterations=ITER_BIG if len(data) > BIG else ITER_SMALL)[2:-4]   # zlib container → raw deflate


def main(src, dst, cache):
    os.makedirs(cache, exist_ok=True)
    zin = zipfile.ZipFile(src)
    out = open(dst, "wb"); central = []; before = after = 0
    for info in zin.infolist():
        data = zin.read(info.filename)
        method = info.compress_type
        comp = None
        if zz is not None and (method == zipfile.ZIP_DEFLATED or info.filename in FORCE) and len(data) > 64:
            key = hashlib.sha1(data).hexdigest()
            cp = os.path.join(cache, key + ".zd")
            if os.path.exists(cp):
                comp = open(cp, "rb").read()
            else:
                comp = zopfli_raw(data)
                assert zlib.decompress(comp, -15) == data, info.filename
                open(cp, "wb").write(comp)
            # keep whichever is smaller: the existing deflate stream (re-read raw) or the zopfli one
            if method == zipfile.ZIP_DEFLATED and info.compress_size <= len(comp):
                comp = None
            elif method == zipfile.ZIP_STORED and len(comp) >= len(data) * .97:
                comp = None   # FORCE entry that does not shrink enough: leave it stored
        if comp is None:
            if method == zipfile.ZIP_DEFLATED:
                comp = raw_entry(zin, info)   # the original deflate stream, unchanged
                if comp is None: z = zlib.compressobj(9, zlib.DEFLATED, -15, 9); comp = z.compress(data) + z.flush()
                m = 8
            else:
                comp = data; m = 0
        else:
            m = 8
        before += info.compress_size; after += len(comp)
        crc = zlib.crc32(data) & 0xFFFFFFFF
        name = info.filename.encode("utf-8")
        off = out.tell()
        dt = (info.date_time[0] - 1980) << 25 | info.date_time[1] << 21 | info.date_time[2] << 16 | info.date_time[3] << 11 | info.date_time[4] << 5 | info.date_time[5] // 2
        dosdate, dostime = (dt >> 16) & 0xFFFF, dt & 0xFFFF
        flags = 0x800 if any(b > 127 for b in name) else 0
        out.write(struct.pack("<IHHHHHIIIHH", 0x04034B50, 20, flags, m, dostime, dosdate, crc, len(comp), len(data), len(name), 0))
        out.write(name); out.write(comp)
        central.append(struct.pack("<IHHHHHHIIIHHHHHII", 0x02014B50, 20, 20, flags, m, dostime, dosdate, crc, len(comp), len(data), len(name), 0, 0, 0, 0, 0, off) + name)
    cd = out.tell()
    for c in central: out.write(c)
    out.write(struct.pack("<IHHHHIIH", 0x06054B50, 0, 0, len(central), len(central), out.tell() - cd, cd, 0))
    out.close()
    print(f"[zopfli] {src} → {dst}: entries {len(central)}, compressed payload {before/1e6:.2f} → {after/1e6:.2f} MB")


def raw_entry(zf, info):
    """The entry's compressed bytes as stored in the source zip."""
    try:
        f = zf.fp; f.seek(info.header_offset)
        h = f.read(30); n, e = struct.unpack("<HH", h[26:30])
        f.seek(info.header_offset + 30 + n + e)
        return f.read(info.compress_size)
    except Exception:
        return None


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2], sys.argv[3] if len(sys.argv) > 3 else "/tmp/apk_zopfli_cache")
