# Persian place names, missing settlements, relative position — v12.0.13 items #55 / #61 / #62

Status: **data + tooling DONE and tested; NOT yet installed into the app assets.** I did not write into assets/ while nojum-1212
was building. To install, run `tools12/fa_names/install.sh` once that build is finished (see "How to apply").

## 1. What was wrong (#55) — root causes, reproduced

The app gets Iranian names from `assets/places/ir.bin`. GeoNames search results come from `assets_v12/places/places_lite.sqlite`.
World places, countries and regions come from `world.bin` + the `country`/`admin1` tables. There is no runtime Latin→Persian
transliteration; every wrong name was baked in at build time:

1. **Machine-made Persian for 5,089 Iranian places.** `tools/places/build_bin.py` (`irFa()` / `latfa.py`) generated a Persian
   spelling from the romanized GeoNames name whenever no source had one, e.g. «زیارت هزرت عباس», «آفشرن», «جلرن».
   These records carry flag bit 2. But `Place.displayName` shows Iranian names Persian-only, so the guess appears as the real name.
2. **Census/SCI typing conventions.** SCI 1404 and census 1395 often drop the madda («اباد», «اق», «اب…») and spell some names
   with a different homophone letter than the local/official form.
   **Azaran (Kashan):** SCI/census/OSM/fa.wikipedia title all have «ازران». GeoNames has «آزران».
   The fa.wikipedia article's infobox `نام رسمی`, `نام بومی` and its lead all say **«آذران»** (the village site azeran.ir uses the same).
   The app showed «ازران» from ir.bin and «آزران» from places_lite. Both are now **«آذران»**, and the old spellings are kept as search keys.
   **Azaran (Karaj, OSM node 5848402687)** was already «آذران» in ir.bin.
3. **GeoNames `fa` alternate names** (NGA back-transliterations with harakat, Arabic ي/ك, final ئ — «مُرغدارئ حَشَم دار»,
   «قَلعِۀ قُلیج خَن کَندی») were used as display names for 33k GeoNames-only records. places_lite also showed them for
   Iranian rows, even where ir.bin had the official SCI name.
4. **Countries/regions:** `countries.tsv`, the sqlite `country` table and the world.bin CTRY section had real errors:
   **PL = «اتریش» (Austria!)**, ID «اندوزی», MN «مغلستان», TL «تیمر شرق», TT «ترینیداد و تباکو», MM «مایانمار», BA «بسنی»,
   MK «مکدونیا», AI «آنگیل», LI «لیکتنستین», ZA «افریقای جنوبی»… Admin1 names had stray LRM marks («قزوین‎») and harakat
   («آذَربايجان غَربی»), plus outdated or wrong exonyms («تورینژیا», «گرانت است», «ولایت کندوز»).

## 2. What was fixed — counts per source

### Iran (ir.bin, 99,849 original records): 5,232 names changed (`decisions_ir.tsv`, one row each with source + evidence)
| rule | changed | source |
|---|---:|---|
| W  spelling fix from fa.wikipedia: infobox «نام رسمی» = lead bold name, it is a pure spelling variant (homophone letters ز/ذ/ض/ظ, س/ص/ث, ت/ط, ه/ح, ا/آ/ع, ق/غ) and it either only adds madda or is a deliberate correction away from the census-derived title (if not, the newer SCI 1404 spelling is kept) | 573 | fa.wikipedia (item matched by **census statistical code**, GeoNames id, or same skeleton ≤2 km) |
| M  madda restored, otherwise identical | 352 / 170 | OSM name / fa.wikipedia title |
| G  GeoNames-only record: GeoNames fa name replaced | 120 / 8 | fa.wikipedia / OSM (same skeleton ≤2 km) |
| T  machine transliteration replaced by a sourced name (skeleton must match the romanized name) | 63 / 9 / 3 | fa.wikipedia / OSM / Wikidata label |
| A  standalone word «اباد» → «آباد» | 19 | orthography |
| N  display cleanup only (harakat, Arabic ي/ك, final ئ, «/» spacing) | 3,915 | — |
| **T0 still transliterated (no source has a Persian name)** | **5,014** | flag bit 2 kept → «آوانگاری» |

Every changed record keeps its old spelling as a Persian search key (faKey + skeleton). The Kotlin test checks this for every golden row.

### World
* Countries: 57 corrected in countries.tsv/sqlite, 62 in world.bin (`country_fa.tsv`). Source: fa.wikipedia article title of the
  ISO-3166 item. The Wikidata label is used when the title is a long formal or compound one. One override: NL keeps «هلند».
  Still without Persian: CS (Serbia and Montenegro, a defunct code).
* Admin1 (3,865): 1,950 confirmed, 743 corrected, 283 filled (all fa.wikipedia/Wikidata via the GeoNames id); 498 have no
  Wikidata item (kept as before); 391 still have no Persian name. The leading type word («استان/ایالت/…») is stripped to match the app's style.
* world.bin places: 12 spelling variants corrected to the Wikidata label (e.g. «دریسدن» → «درسدن») and 15 normalized.
  179,132 world places remain transliterations; they were already flagged and shown as «fa | en» with «آوانگاری».
* places_lite.sqlite: 32,658 Iranian rows now show the ir.bin (SCI/OSM/fawiki-checked) name instead of the GeoNames fa name;
  23,738 empty name_fa filled from Wikidata labels; 6,488 normalized.

### Verification
* `spotcheck_30.tsv`: 30 random sourced changes (incl. Azaran) re-fetched **live** from the cited source (fa.wikipedia /
  Wikidata API, OSM API v0.6): **30/30 match**.
* `tools12/fa_names/test_kt.sh` compiles the real `places/*.kt` reader with `api/PlaceRelPos.kt` and runs
  `test/places/FaNamesRelPosTest.kt` against `out/*`: **ALL PASS**. That covers the golden names, old spellings still found,
  Azaran = «آذران», PL = «لهستان», and Kotlin relpos matching the Python reference byte for byte.
* The existing `test/places/PlacesTest.kt` (62 checks, including the extended `golden_norm.tsv` parity) passes on the new files.

## 3. Missing settlements (#62)

Iran, added to ir.bin (`additions_ir.tsv`, each row with its source): **+24,889 records** (99,849 → 124,738).
* **SCI 1404 abadis/cities that no record represented: 22,547 added.** The v11 build had dropped 28,630 of them because they
  were uninhabited in census 1395 and matched no map point. Names and county membership come straight from the SCI hierarchy.
  Position: 557 from the Wikidata item with the same census code, 25 from an OSM point with the same name in the same county,
  and **21,965 approximate** (median of located siblings in the dehestan; flag bit 1, so GPS nearest-place never uses them and
  the UI shows «موقعیت تقریبی»). Population is census 1395 (mostly 0 = uninhabited).
* **6,083 SCI rows excluded as not settlements** (company/factory/station/mine/livestock-farm/mosque… names;
  `additions_ir_excluded.tsv`). Say so if you want them added anyway.
* **OSM city/town/village/hamlet points with a Persian name and no record within 3 km: 2,843 added.** The county comes from the
  OSM county polygon. 7 points lie outside every polygon, so their county is unknown (0xFFFF), not guessed.
* **77 existing approximate records upgraded to a real OSM position.** These include **Bushehr city (provincial capital, 223k),
  which was approximate before.** Its county has no OSM polygon, so v11 had dropped its OSM/GeoNames points.
* Not done: census 1395 names that are not in SCI 1404 (renamed or merged since then) were not added.

World: the shipped DBs are `places_lite.sqlite` (279,701 GeoNames P rows: pop ≥1000, admin seats, all of Iran, or anything with a
Persian name) and `world.bin` (234,112). GeoNames has 5,235,025 P rows; the full `places.sqlite` is 695 MB and is not shipped.
**About 4.95 M small foreign places (pop <1000, no Persian name) are therefore not in the APK.** Shipping them conflicts with the
APK-size item #38 (estimate ≥120 MB even compact). Options: (a) download the full DB on demand, or (b) accept lite.
**This needs the user's decision.** `apply_sqlite.py` patches the full DB too (`install.sh --full`).

## 4. Relative position + coordinates (#61)

* Data: `out/ir_admgeo.tsv` (68 KB). One row per province/county plus Iran: polygon centroid, half extents (km), county seat.
  * Boundaries: OSM (Geofabrik). The extract has no closed relation for Bushehr province, so it is the union of its 9 county polygons.
    6 units fall back to their located records; ابوموسی has no geometry.
  * Seats: 466 from **Wikidata P36** matched to an ir.bin city ≤10 km. The rest come from ir.bin kind (GeoNames PPLA/PPLA2, or a
    city with the same name as the county). 7 counties have no seat → text says «مرکز شهرستان نامعلوم».
* Runtime: `api/PlaceRelPos.kt` (package `ir.nojum.calendar.places`, not yet in src). Neighbours use the existing
  `PlaceFile.nearest()` grid, about 5 ms on the JVM. I chose a runtime function plus 68 KB of data over precomputed per-place
  neighbour fields, which would cost about 2.5 MB. The reference implementation is `relpos.py`.
* **API**: `PlaceRelPos.describe(place: Place): PlaceRelPos.RelPos?` (null outside Iran) →
  `decimal`, `dms`, `position`, `neighbours: List<Neighbour(sector, dirFa, place, km)>`, `neighboursText`, `approximate`.
* Definitions:
  * 8-point compass from the initial great-circle bearing.
  * Country/province: direction of the place's offset from the polygon centroid, scaled by the half extents. «مرکز» when both
    |dx|/half_ew and |dy|/half_ns are under 0.15.
  * County: «N کیلومتری <جهت> شهر S (مرکز شهرستان)» (bearing from seat to place).
  * Neighbours: per 45° sector, the minimum of (rank gap, transliterated?, distance), within 25 km (40 km for cities).
* Golden test (`test/places/golden_relpos.tsv`, 10 places), each checked against the map / fa.wikipedia:

| place | decimal | position |
|---|---|---|
| آذران (142555, Kashan) | ۳۳٫۷۱۱۶۶، ۵۱٫۱۳۰۴۳ | در شمال‌غربی ایران، شمال‌غربی استان اصفهان، ۴۲ کیلومتری جنوب‌غربی شهر کاشان (مرکز شهرستان کاشان) |
| آذران (105848402687, Karaj) | ۳۵٫۸۶۸۲۷، ۵۱٫۰۰۷۲۹ | در شمال‌غربی ایران، جنوب‌شرقی استان البرز، ۵٫۳ کیلومتری شمال شهر کرج (مرکز شهرستان کرج) |
| تهران (112931) | ۳۵٫۶۸۹۲۵، ۵۱٫۳۸۹۶۰ | در شمال‌غربی ایران، شمال‌غربی استان تهران، مرکز شهرستان تهران |
| بوشهر (300000005565) | ۲۸٫۹۳۱۰۸، ۵۰٫۸۴۵۸۴ | در جنوب‌غربی ایران، شمال‌غربی استان بوشهر، مرکز شهرستان بوشهر |
| ابیانه (144798) | ۳۳٫۵۸۶۵۱، ۵۱٫۵۹۰۸۶ | … ۳۱ کیلومتری غرب شهر نطنز |
| ماسوله (124588) | ۳۷٫۱۵۵۱۳، ۴۸٫۹۸۹۹۷ | … جنوب‌غربی استان گیلان، ۳۰ کیلومتری غرب شهر فومن |
| کندوان (17916) | ۳۷٫۷۹۴۹۵، ۴۶٫۲۴۹۳۰ | … ۱۷ کیلومتری جنوب‌شرقی شهر اسکو |
| میمند (124145) | ۳۰٫۲۲۹۵۰، ۵۵٫۳۷۵۶۰ | در جنوب ایران، غرب استان کرمان، ۲۷ کیلومتری شمال‌شرقی شهر شهربابک |
| زاهدان (1159301) | ۲۹٫۴۹۰۶۹، ۶۰٫۸۶۳۵۴ | در جنوب‌شرقی ایران، شمال استان سیستان و بلوچستان، مرکز شهرستان زاهدان |

Map checks:
* Kashan Azaran: straight line 42 km SW of Kashan. CGIE gives ~70 km by road and 20 km N of Joshaqan.
* Abyaneh: W of Natanz. Kandovan: SSE of Osku. Meymand: NE of Shahr-e Babak.
* Masuleh: the bearing is 255°, so the 8-point sector is «غرب». fa.wikipedia says loosely «جنوب غربی».
* Tehran neighbours: N Tajrish, S Rey, SW Eslamshahr, W Karaj 39 km.
* Judgment call: under the strict 15 % «مرکز» band, Tehran, Kashan and Abyaneh come out «شمال‌غربی ایران». If the user prefers
  the everyday «مرکز/شمال ایران», widen the country-level band (one constant in both implementations).
* Known gap: Bushehr has no neighbour list, because its county's villages are only approximately placed (no OSM points there in the extract).

## 5. How to apply (after nojum-1212's build has finished)
```
cd tools12/fa_names   # from the repo root
./run_all.sh          # optional: regenerate everything from raw data (~3 min); outputs already in out/
./test_kt.sh          # must print ALL PASS
./install.sh          # copies out/ir.bin, out/world.bin, out/ir_admgeo.tsv -> assets/places/ ;
                      # out/places_lite.sqlite, out/countries.tsv -> assets_v12/places/ (originals kept as out/*.orig.bak)
```
Then in src (nojum-1212):
1. Copy `api/PlaceRelPos.kt` into `src/main/java/ir/nojum/calendar/places/` and call it from the place-detail screen.
2. Apply `api/Place_displayName.patch` (one line): Iranian transliterated names then show «fa | en» + «آوانگاری».

Size change: ir.bin 14.59 → 17.15 MB (+2.56), world.bin −13 KB, places_lite 55.17 → 57.00 MB (+1.83), ir_admgeo +68 KB.
**Total ≈ +4.4 MB.**

## 6. Files
Scripts (all in tools12/fa_names/):
* fetch: `raw/wd_ir_fetch.sh`, `fetch_fawiki.py`, `fetch_wb.py`
* build: `parse_fawiki.py`, `build_fa_names.py`, `build_world_fa.py`, `add_missing_ir.py`, `apply_ir.py`, `apply_world.py`,
  `apply_sqlite.py`, `fix_countries_tsv.py`, `build_admgeo.py`
* test and run: `relpos.py`, `make_golden.py`, `spotcheck.py`, `run_all.sh`, `install.sh`, `test_kt.sh`
* libraries: `njpl_rw.py` (full NJPL read/write, byte-identical round trip), `fanorm.py`

Decision/audit tables: `decisions_ir.tsv`, `additions_ir.tsv`, `additions_ir_excluded.tsv`, `positions_ir.tsv`, `country_fa.tsv`,
`admin1_fa.tsv`, `decisions_world_places.tsv`, `spotcheck_30.tsv`, `*_stats.json`.

Tests: `test/places/FaNamesRelPosTest.kt`, `golden_fa_names.tsv`, `golden_relpos.tsv`, `golden_norm.tsv` (+30 rows).

Licences: `assets_v12/licenses/place-names-LICENSE.md` (SCI/MIT, OSM ODbL, Wikidata CC0, fa.wikipedia CC BY-SA 4.0, GeoNames CC BY 4.0).
Raw downloads (`raw/`): Wikidata Iran items (135,945), fa.wikipedia leads (48,353 articles), countries/admin1 entities, county seats.
