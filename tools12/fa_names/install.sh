#!/bin/bash
# Copy the regenerated place data into the app's asset trees (run only when no APK build is in progress).
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
set -e
H="$(cd "$(dirname "$0")" && pwd)"; N=$NJ_ROOT
for f in ir.bin world.bin; do cp "$N/assets/places/$f" "$H/out/$f.orig.bak" 2>/dev/null || true; cp "$H/out/$f" "$N/assets/places/$f"; done
cp "$H/out/ir_admgeo.tsv" "$N/assets/places/ir_admgeo.tsv"
cp "$N/assets_v12/places/places_lite.sqlite" "$H/out/places_lite.sqlite.orig.bak"; cp "$H/out/places_lite.sqlite" "$N/assets_v12/places/places_lite.sqlite"
cp "$N/assets_v12/places/countries.tsv" "$H/out/countries.tsv.orig.bak"; cp "$H/out/countries.tsv" "$N/assets_v12/places/countries.tsv"
# full GeoNames DB (695 MB, optional, not shipped): patch in place only if present
[ "$1" = "--full" ] && python3 "$H/apply_sqlite.py" "$N/assets_v12/places/places.sqlite" "$H/out/ir.bin" --vacuum
echo installed; ls -la $N/assets/places/ $N/assets_v12/places/
