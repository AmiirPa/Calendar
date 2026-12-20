# Nojum — Persian astronomical calendar (Android, pure Kotlin)

Offline Jalali / Hijri / Gregorian calendar with astronomy (ephemerides, Moon, eclipses, sky), official Iranian prayer
times (University of Tehran Institute of Geophysics method), occasions with sources, widgets and notifications.
Package `ir.nojum.calendar`, minSdk 26, targetSdk 35. Creator: «نامشخص». Default place: Tehran, Iran.

The whole UI is drawn in Kotlin on a Canvas (no WebView, no HTML). Helper scripts are Python.

## Build (no Gradle)

Requirements (paths set at the top of `build.sh`, override with `NJ_TOOLS`):
JDK 17, kotlinc, Android platform `android-34/android.jar`, build-tools (`aapt2`, `zipalign`, `d8`, `apksigner`).

```bash
# compile all modules, resources and dex (each stage is cached by source hash)
VC=1220 VN=12.3.0 ./build.sh mods data gl ui feat feat9 res app dex
# gates + sign: needs keys/nojum.jks and keys/signing.env (NJ_KS_PASS / NJ_KEY_PASS), both NOT in this repository
VC=1220 VN=12.3.0 ./build.sh pkg          # SKIP_GATE=1 skips the overlap gate (test/v10/gate.sh)
```

`build/` is a scratch directory (`build -> /tmp/njbuild` symlink in the original setup; any writable directory works).
Output: `out/nojum.apk`.

## Tests / gates
- `test/v10/gate.sh` — screen overlap / clipping / ellipsis gate (JVM render, 320/360/412 dp × font 1.0/1.3 × light/dark)
- `test/cal/prayer_gate.sh` — prayer times against the official 1404–1405 tables
- `test/quran/checksum.py`, `test/v12/widget_gate.py`, `test/v12/battery_gate.py`
- `test/v9/run.sh <outdir> "<script>"` — JVM screenshots

## Data licences
See `assets/ATTRIBUTIONS.txt` and `assets/licenses12/` (OpenStreetMap ODbL, GeoNames CC BY 4.0, Wikidata CC0, Tanzil, etc.).
Occasions in «مناسبت‌های تکمیلی» is an additional occasions dataset; spelling fixes are listed in `docs/occ_extra_text_fixes.tsv`.
