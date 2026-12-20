# Build-only data moved out of the tracked tree (v12.4)

The app build (`build.sh`: src/, res/, assets/, android/AndroidManifest.xml, kc.sh) never reads these paths. They were the raw
inputs of the offline data builders (places, shrines, occasion descriptions, Persian names, prayer validation) plus old screenshots
and retired assets. They were removed with a normal commit (`git rm`); every file is still in the repository history
(any commit before v12.4 phase 4), so `git checkout <older-commit> -- <path>` restores one. They are git-ignored now.

| path | what it was |
|---|---|
| tools/places/raw/ | GeoNames / Iran census (ICD) source dumps for assets/places/ir.bin |
| tools/places/work/ | intermediate pickles / TSVs of the places builder |
| tools/places/wd/ | Wikidata query results for place names |
| tools12/occasion_desc/cache/ | Wikipedia / WikiShia / Wikidata API response cache for occasions_desc.sqlite |
| tools12/shrines/raw/ | OSM extracts for shrines.bin |
| tools12/fa_names/raw/ | Wikidata / OSM name sources for the Persian place names |
| tools/astro/astronomia-master/ | third-party JS astronomy library used only as a cross-check reference |
| tools/ikh/hafez_raw/ | sources of the removed Hafez feature |
| tools12/prayer/pdf/, tools12/prayer/de421.bsp | reference timetables and JPL kernel for the prayer-time validation |
| test/app/out2/, test/app/out3/ | old generated screenshots |
| removed_assets/ | assets retired before v12.4 (old audio/texture versions, natal.json) |

Packed asset formats introduced in v12.4 (lossless; builders in the tree):
- assets/places/ir.bin is NJPZ-packed — `tools/places/pack_njpz.py in.njpl out.bin` / `-d` to unpack; read by places/NjPack.kt.
- assets/v12/ne_geo.bin is NJGE version 2 (zigzag-varint coordinate deltas) — `tools12/ne_geo_v2.py v1.bin v2.bin`.
