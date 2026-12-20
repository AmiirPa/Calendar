#!/bin/bash
# v12.0.13 #55/#61/#62 — regenerate every output from the local raw data (no network). ~3 min.
# Network refresh (optional, before this): raw/wd_ir_fetch.sh ; python3 fetch_fawiki.py 100 (repeat until todo 0) ; python3 fetch_wb.py
set -e
cd "$(dirname "$0")"
python3 parse_fawiki.py                 # Wikidata+fa.wikipedia lead -> work_wd_ir.tsv
python3 build_fa_names.py               # Iran name decisions -> decisions_ir.tsv
python3 build_world_fa.py               # countries/admin1 -> country_fa.tsv, admin1_fa.tsv
python3 add_missing_ir.py               # #62 additions_ir.tsv, positions_ir.tsv
python3 apply_ir.py                     # -> out/ir.bin
python3 apply_world.py                  # -> out/world.bin
python3 build_admgeo.py out/ir.bin      # #61 -> out/ir_admgeo.tsv
cp ../../assets_v12/places/places_lite.sqlite /tmp/pl.sqlite && python3 apply_sqlite.py /tmp/pl.sqlite out/ir.bin --vacuum && cp /tmp/pl.sqlite out/places_lite.sqlite
python3 fix_countries_tsv.py            # -> out/countries.tsv
python3 make_golden.py                  # test/places/golden_*.tsv
echo "outputs in $(pwd)/out — install with ./install.sh (after the running APK build has finished)"
