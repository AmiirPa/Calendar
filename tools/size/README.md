# v13.1.6 size tools

- `apk_zopfli.py` (in `tools/`): re-deflates the APK's compressed entries with Zopfli (standard DEFLATE; every reader unchanged), and
  deflates `assets/v12/ne_geo.bin`. Called by `build.sh pkg` before zipalign. Needs `pip install zopfli` (copies through without it).
- `charscan.py`: every character the app can show (sources, text assets, SQLite text and dictionary-deflated bodies, binary string runs).
- `res/font/nj_naskh_r.ttf` (Scheherazade New) was subset with pyftsubset to: the scanned characters ∪ Basic Latin, Latin-1, Latin
  Extended-A/B, Arabic (U+0600–06FF, incl. harakat and Quranic marks), General Punctuation (spaces, ZWNJ/ZWJ, bidi controls),
  Arabic Presentation Forms A/B, variation selectors, U+25CC/U+25CA; all OpenType layout features kept. Dropped: Arabic Extended-A/B
  (U+0870–08FF, African/Quranic-annotation letters no text uses), Arabic Mathematical Alphabetic Symbols, a few unused symbols, and
  the Graphite `Silt` / `JSTF` tables (not used by Android). 331 504 → 275 068 bytes.
- `texq.py`: re-encodes a texture at the lowest WebP quality whose SSIM (luma) vs the shipped file is ≥ the threshold (0.98).
  Applied in 13.1.6 to earth_day, earth_clouds, earth_labels, sun, mars. Not applied to moon / moon_normal (hero object; a normal map's
  error shows as shading artefacts) nor where the gain was < 30 KB.
- R8 (`android/r8-rules.pro`): optimisation on, library classes renamed, app classes kept whole by name. Validation recipe: compile the
  JVM tests against the normal jars, then run R8 with `--classfile` over app jars + tests jar + kotlin-stdlib (libs: JDK, android.jar,
  sqlite-jdbc) and run `SettingsEffect` and `Shots … layoutfeat` from that single output jar (13.1.6: both PASS).
