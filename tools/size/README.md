# APK size tools (v13.2)

Nothing in the repo is changed by these tools; they only change how the APK stores it. Every APK entry is byte-identical to
its source (gate: `test/size/njlz_gate.sh`, also run by `./build.sh pkg`).

| tool | what | runtime effect |
|---|---|---|
| `stage_assets.py` + `njlz_list.txt` | copies `assets/` to `$NJ_BUILD/assets_apk`, the listed files as NJLZ `name.lz` (raw LZMA1 + CRC-32, `njlz.py`) | `Res.open(name)` decodes `name.lz` (core/Lzma.kt); slower than inflate, so only text-like data read off the UI thread or once per install is listed |
| `repack.py` | re-deflates the zip entries with Zopfli | none (same DEFLATE stream format, same bytes) |
| `not_shipped.txt` | repo assets deliberately left out of the APK (empty) | — |

Requirements: Python 3 with `lzma` (standard) and, for Zopfli, `pip install zopfli` (optional: zlib -9 is used without it).
Measure: `NJ_BUILD=/tmp/b ./build.sh zop && python3 test/size/breakdown.py /tmp/b/aligned.apk`.
Add a file to NJLZ: list it in `njlz_list.txt`, make sure every reader goes through `Res.open/bytes/text` (or decodes like
`Sql12Android`), rebuild `res`, run `test/size/njlz_gate.sh` (NJ_BENCH=1 prints decode times).
