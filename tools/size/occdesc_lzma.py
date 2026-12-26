#!/usr/bin/env python3
"""v13.1.7 size: re-store the article bodies of assets/v12db/occasions_desc.sqlite as LZMA chunks.

Before: each article.body was raw DEFLATE against a shared 32 KB dictionary (≈5.4 MB of blobs that the APK cannot compress further).
After: the plain UTF-8 bodies, in article-id order, are concatenated into ~1 MB chunks, each LZMA-compressed (tools/size/lzma_assets.pack,
decoded in the app by core/Lzma.kt) into table lzchunk(id, data); article.body becomes a 16-byte reference
b"NJLZ" + <chunk id, byte offset, byte length> (little-endian int32). The text is byte-identical (checked here for every article).
The reader (places/OccasionDesc.text) accepts both forms, so the step is idempotent: a DB already converted is left as is.

Usage: occdesc_lzma.py [path]   (default assets/v12db/occasions_desc.sqlite, converted in place)
"""
import os, sqlite3, struct, sys, zlib
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from lzma_assets import pack, unpack

CHUNK = 1 << 20


def main(path):
    c = sqlite3.connect(path)
    if c.execute("SELECT count(*) FROM sqlite_master WHERE name='lzchunk'").fetchone()[0]:
        print("already converted"); return
    d = c.execute("SELECT data FROM dict WHERE id=1").fetchone()[0]
    rows = c.execute("SELECT id, body FROM article ORDER BY id").fetchall()
    texts = [(i, zlib.decompressobj(-15, zdict=d).decompress(b)) for i, b in rows]
    chunks, refs, cur = [], {}, bytearray()
    for i, t in texts:
        if cur and len(cur) + len(t) > CHUNK:
            chunks.append(bytes(cur)); cur = bytearray()
        refs[i] = (len(chunks), len(cur), len(t)); cur += t
    chunks.append(bytes(cur))
    c.execute("CREATE TABLE lzchunk(id INTEGER PRIMARY KEY, data BLOB)")
    packed = []
    for k, ch in enumerate(chunks):
        p = pack(ch); packed.append(p); c.execute("INSERT INTO lzchunk VALUES(?,?)", (k, p))
    for i, (k, off, n) in refs.items():
        c.execute("UPDATE article SET body=? WHERE id=?", (b"NJLZ" + struct.pack("<iii", k, off, n), i))
    c.execute("UPDATE dict SET data=x'' WHERE id=1")   # the DEFLATE dictionary is no longer needed
    c.commit()
    # verify every body round-trips byte for byte
    dec = [unpack(p) for p in packed]
    for i, t in texts:
        k, off, n = refs[i]
        assert dec[k][off:off + n] == t, i
    c.execute("VACUUM"); c.close()
    print(f"{len(texts)} articles → {len(chunks)} chunks, {sum(map(len, packed))} B of LZMA; file {os.path.getsize(path)} B")


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "assets", "v12db", "occasions_desc.sqlite"))
