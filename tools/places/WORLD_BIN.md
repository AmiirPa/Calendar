# assets/places/world.bin.lzma (rebuilt v13.1.7 fix-core)

Inputs (all in git history at 02c821e, removed from the tree in v12.4 — `git archive 02c821e tools/places/raw tools/places/wd | tar -x`):
GeoNames cities500.zip, alt_fa.txt, countryInfo.txt, admin1CodesASCII.txt (CC BY 4.0) and Wikidata Persian labels wd/wd_*.tsv (CC0).

    cd tools/places && (cd raw && unzip -o cities500.zip) && mkdir -p work
    MIN_POP=15000 python3 build_world.py          # 234 112 rows → 51 272 kept (pop ≥ 15 000 or capital / admin seat)
    OUT=/tmp/ python3 build_world_bin.py          # NJPL v1, 6.5 MB
    python3 pack_njpz.py /tmp/world.bin /tmp/world.njpz
    python3 - <<'P'                               # LZMA1 alone, lc=4 lp=0 pb=0 (smallest of the tried settings) → 2.05 MB
    import lzma; d=open('/tmp/world.njpz','rb').read()
    f=[{"id":lzma.FILTER_LZMA1,"preset":9|lzma.PRESET_EXTREME,"lc":4,"lp":0,"pb":0,"dict_size":min(1<<25,1<<(len(d)-1).bit_length())}]
    open('../../assets/places/world.bin.lzma','wb').write(lzma.compress(d,format=lzma.FORMAT_ALONE,filters=f))
    P

Then update assets/lzma.crc32 (decoded size + CRC-32 of the NJPZ bytes). The full cities500 set (MIN_POP=0) is 28.2 MB raw /
≈ 7 MB LZMA; the threshold keeps the APK small while every foreign city, capital and admin seat still resolves (GPS fix abroad,
time zone, World search).
