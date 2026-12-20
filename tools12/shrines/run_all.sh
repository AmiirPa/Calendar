#!/bin/bash
# Full rebuild of assets_v12/shrines (NJSH v2). Each step fits in < 2 min except big extracts (run A then B).
set -e; cd "$(dirname "$0")"; P=/tmp/pbf; mkdir -p $P raw
for c in asia/iran asia/iraq asia/syria asia/lebanon asia/jordan asia/azerbaijan asia/afghanistan asia/pakistan asia/gcc-states africa/egypt; do
  [ -s $P/$(basename $c).pbf ] || curl -sL -o $P/$(basename $c).pbf https://download.geofabrik.de/$c-latest.osm.pbf; done
for c in iran iraq syria lebanon jordan azerbaijan afghanistan pakistan egypt; do python3 extract_osm.py $P/$c.pbf raw/osm_$c.json A; python3 extract_osm.py $P/$c.pbf raw/osm_$c.json B; done
python3 extract_osm.py $P/gcc-states.pbf raw/osm_gcc.json A; python3 extract_osm.py $P/gcc-states.pbf raw/osm_gcc.json B
python3 extract_admin.py $P/iraq.pbf raw/admin_iraq.json 4          # Iran provinces/counties come from tools/places/work/osm_admin.pkl (OSM, same extract family)
python3 extract_places.py raw/osm_places.json $P/iran.pbf $P/iraq.pbf $P/syria.pbf $P/afghanistan.pbf $P/azerbaijan.pbf $P/lebanon.pbf
python3 wd_fetch.py; python3 fawiki_fetch.py
python3 build.py && python3 test_shrines.py && python3 review_v1.py
