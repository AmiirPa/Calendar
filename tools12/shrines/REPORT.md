# #57 Imamzadeh / shrine database: NJSH v2 (2026-11-22)

**Result:** `assets_v12/shrines/{shrines.bin, shrines.tsv, shrines.json}` regenerated. **343 → 2,192 sites.** The bin is 303 KB, and the existing reader still reads it unchanged. The previous files are kept in `tools12/shrines/v1/`.
Tests: `python3 tools12/shrines/test_shrines.py` → **ALL PASS** (`out/test_report.md`).

## Totals per country (v1 → v2)

| cc | v1 | v2 | v2 tier 3 (imamzadeh / buq'a / maqam) | v2 tier 4 (other religious tomb: pir, sheikh, mazar) |
|---|---|---|---|---|
| IR Iran | 307 | **1,808** | 1653 (+14 tier 1–2) | 141 |
| IQ Iraq | 10 | 186 | 161 (+10 tier 1–2) | 15 |
| SY Syria | 5 | 77 | 11 (+5 tier 1–2) | 61 |
| AZ Azerbaijan | 0 | 36 | 8 (+0 tier 1–2) | 28 |
| PK Pakistan | 1 | 27 | 5 (+1 tier 1–2) | 21 |
| UZ Uzbekistan | 0 | 15 | 0 (+0 tier 1–2) | 15 |
| LB Lebanon | 0 | 11 | 9 (+0 tier 1–2) | 2 |
| EG Egypt | 4 | 9 | 3 (+4 tier 1–2) | 2 |
| SA Saudi Arabia | 6 | 6 | 0 (+6 tier 1–2) | 0 |
| AF Afghanistan | 0 | 4 | 1 (+0 tier 1–2) | 3 |
| KZ/TM/TJ/OM/BH/KW/JO | 0 | 1–3 each | | |
| (no cc in v1) | 10 | 0 (assigned) | | |

All Iranian sites have a province. All but 9 have a county (شهرستان), from OSM admin_level 4/5 polygons. Every site has a nearby settlement name (`near`, from OSM place nodes), so search by city works. The full per-province table is in `out/test_report.md`.
Tiers: 1 = 16, 2 = 24 (curated v1 rows, unchanged), 3 = 1,855, 4 = 297.


## Sources and method (`build.py`)
1. **OSM** (Geofabrik extracts of 10 Nov–22 Nov 2026, ODbL). Objects in nodes, ways and relations were selected by tag (historic=tomb/shrine, tomb=*, building=shrine, amenity=place_of_worship) and by name regex (امامزاده/امام‌زاده/امامزادگان/بقعه/شاهزاده/آستان مقدس/مرقد/زیارتگاه/قدمگاه/بارگاه/ضریح/Imamzadeh/İmamzadə …).
   * **Dropped:** mosques, hosseiniehs, cemeteries, martyrs' graves (شهید/شهدا/گمنام), «مرحوم» graves, poets, kings, and Christian sites.
   * **Pakistan, Afghanistan, Egypt, Syria, Jordan, Saudi:** limited to names with Ahl al-Bayt, sayyid or imamzadeh markers, so thousands of Sunni/Sufi darbars are not included.
   * **Modern ayatollahs' graves and Syrian «مقام الشيخ…»:** demoted to tier 4.
2. **Coordinates = the tomb building:** the polygon centroid of a way or relation when the shrine itself is mapped as an area (q0). A bare node is snapped to the shrine/mosque/religious building polygon that contains it or lies within 25 m (q1). Otherwise the node is kept (q2).
3. **Wikidata** (CC0): 313 instance-of/subclass items of imamzadeh **Q136868** (the QID was verified; Q1194470 is a novel), plus tombs, mausolea and shrines in 18 countries with religious names. Labels, P119 burial links and fawiki sitelinks were taken from each item.
4. **fawiki:** the category tree under رده:امامزاده‌ها / بقعه‌ها / زیارتگاه‌های شیعه gave 787 pages, used for titles and QIDs (`raw/fawiki.json`).
5. **Merge / dedupe:**
   * OSM↔OSM: under 150 m with a similar name skeleton, or under 40 m.
   * WD↔OSM: the same OSM `wikidata` tag; or ≤150 m with a similar name; or ≤60 m with any name; or ≤1 km with an **identical** name skeleton.
   * A looser match (2 km with partial names) produced wrong pairs, such as «امامزاده حسین شاهزاده» ↔ «سید علاءالدین حسین» 1.7 km away. It was rejected.
6. **Persian names** come from OSM name:fa / name, the Wikidata fa label, or the fawiki title. The only change made is ي→ی and ك→ک. Nothing is transliterated, and Arabic names stay unchanged in name_ar.
7. **burial_of:** only from Wikidata P119, labelled «مدفون (ویکی‌داده)». No genealogy was invented.

## Coordinate quality (`coord_q`): honest status
| q | meaning | count |
|---|---|---|
| 0 | OSM tomb building/area centroid | 887 |
| 1 | OSM node snapped to its building, or v1 OSM point outside the extracts (Baqi, Haram) | 69 |
| 2 | OSM node, no building mapped (usually on the site, but not verified to the metre) | 921 |
| 3 | Wikidata coordinate only, **unverified** | 305 |
| 4 | Wikidata coordinate within 100 m of a village or town centre, **probably not the tomb** | 10 |

**The UI should show «مختصات تقریبی» for q ≥ 3** (`ShrineX.approximate`).

## Verification of the 343 v1 rows
* 341 were kept; 2 were merged as duplicates.
* 183 now carry OSM geometry. Of those, 34 moved >20 m, 4 moved >50 m (max 66 m), and **0 moved >100 m**: the matching rules never accepted a different shrine farther away.
* 142 v1 rows are still Wikidata-only. `out/v1_wd_only_review.tsv` lists each with the nearest OSM tomb, for manual review. 68 have an OSM religious tomb within 3 km, but the names differ, so they were not auto-moved.
* Tier 1: Sayyida Zaynab now uses OSM node 12989783743. Imam Reza moved 31 m to the OSM building and Kadhimiya 22 m; the others are within 0–27 m.

## Bearing / distance (#56)
* `kt/ShrinesV2.kt` `ShrineGeo.inverse()` (WGS-84 Vincenty with azimuths) vs GeographicLib, 40 pairs (Tehran and Tabriz → 20 shrines): **max azimuth error 1.4e-10°, distance error 0.000 m**. PASS.
* The app's current `Data12.bearing`/`haversine` (sphere) is off by **up to 0.130° and 2.66 km**, which FAILS the 0.01° requirement. The shrine page must switch to `ShrineGeo.inverse` (see below).

## Size
2,192 rows, bin 303 KB (limit 1.5 MB), JSON 1.4 MB, TSV ~0.6 MB. Only the bin needs to ship.

## How nojum-1212 / the next build picks it up
1. **Data (required):** `cp /workspace/work/nj/assets_v12/shrines/shrines.bin /workspace/work/nj/assets/v12/shrines.bin`. The APK reads `assets/v12/shrines.bin`, which is still the v1 file. I did not copy it while the build runs.
2. **Compatibility:** v2 = header `'NJSH' u16 ver=2 u16 count` + the identical v1 record list + a tail block `'NJSX' u16 1, u32 count, u32 nStrings, str16[nStrings], then per record {u8 kind, u8 coordQ, u16 province, u16 county, u16 near, u16 fawiki (string-table indices), str16 note}`. The shipped `readShrines()` ignores the tail. Without code changes the app works and shows 2,192 sites.
3. **Recommended code (needs the UI owner):**
   * Copy `tools12/shrines/kt/ShrinesV2.kt` → `src/main/java/ir/nojum/calendar/places/ShrinesV2.kt` (package already matches).
   * In `Data12`, add `val shrinesX: List<ShrineX> by lazy { try { readShrinesV2(bytes("shrines.bin")) } catch (_: Throwable) { emptyList() } }`.
   * In `Pages12b.ShrinePage`:
     * (a) replace `Data12.haversine/bearing` with `ShrineGeo.inverse(c.lat, c.lon, s.lat, s.lon)` (`.meters/1000`, `.azi1`);
     * (b) filter tab «امامزاده‌ها» → `tier >= 3` (tier 4 is new);
     * (c) add a search field using `shrinesX.search(query)` (name, city, county or province; normalised Persian/Arabic);
     * (d) show `near، county، province` as the subtitle, «مختصات تقریبی (ویکی‌داده)» when `approximate`, and `note`;
     * (e) the subtitle «جهت و فاصله‌ی ۳۴۳ زیارتگاه» in `Index9.reg` is hard-coded and should use the count;
     * (f) attribution: add «عنوان مقاله‌های ویکی‌پدیای فارسی (CC BY-SA 4.0)».
4. **Licenses:** `assets_v12/licenses/shrines-LICENSE.md` (ODbL / CC0 / CC BY-SA). The About screen should list it.

## Limits (not hidden)
* **"Complete" is not reachable from open data.** Iran has roughly 8,000–11,000 registered بقاع per Awqaf statements; OSM and Wikidata hold about 1,800 of them with coordinates. There is no open, licence-clean Awqaf list with coordinates. Neshan, Balad and Google are proprietary, and Wikimapia needs an API key with CC BY-SA terms.
* **More coverage** would need OSM mapping, or a licensed Awqaf export.
* **Classification is regex-based.** Spot checks show a few borderline entries in tier 4 (e.g. Samanid mausoleum, sheikh tombs). Tier 3 Iran entries checked at random were all real imamzadehs or buq'as.
* **Iraq extract** has only 19 of 36 governorate polygons; the province falls back to the nearest GeoNames place.

## Files
`extract_osm.py` (3-pass low-RAM pbf extractor, stage A/B), `extract_admin.py`, `extract_places.py`, `wd.py`, `wd_fetch.py`, `fawiki_fetch.py`, `build.py`, `traditional.tsv`, `test_shrines.py`, `review_v1.py`, `run_all.sh`, `kt/ShrinesV2.kt`, `kt/ShrineTest.kt`, `raw/` (extracts: osm_*.json, wd.json, fawiki.json, admin_iraq.json, osm_places.json, wd_burial_labels.json), `out/` (test_report.md, geo_test.tsv, v1_wd_only_review.tsv, coord_fixes_v1.json, counts.json), `v1/` (previous files).
