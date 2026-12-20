# #63 Prayer times (اوقات شرعی) vs the official Iranian tables (v12.12)

## Result
I compared the engine against **every day of 1404 and 1405** for **38 cities**: the 31 provincial centres, plus Najaf, Karbala, Kadhimain, Samarra, Makkah, Madinah and Damascus. That is 27,740 days and 6 times per day, or **166,440 official cells**. The official values come from the University of Tehran Institute of Geophysics PDFs.

| | cells ≠ official | max |Δ| | per time (Fajr / Sunrise / Dhuhr / Sunset / Maghrib / Midnight) |
|---|---|---|---|
| before (v12.11 engine) | **3,067 (1.84 %)** | 1 min | 491 / 489 / 474 / 553 / 538 / 522 |
| after (v12.12) | **20 (0.012 %)** | 1 min | 2 / 6 / 2 / 5 / 5 / 0 |

- Every one of the 20 remaining cells is a genuine rounding tie. The engine's exact time falls within **0.06 s of hh:mm:30**, and the official program rounded the other way. At ±20 ms the difference is between two ephemerides, not between methods. It cannot be removed honestly: the only way would be to copy the tables. The gate verifies that every remaining difference is such a tie.
- **Ramadan imsak/iftar:** Fajr and Maghrib match exactly for every Ramadan day in the data (last 10 days of Ramadan 1446, all of 1447 and 1448) in Tehran, Mashhad and Qom (140/140 cells each).
- Before the fix, every city had ±1-minute errors on about 2 % of days. After the fix, no city has any non-tie difference.
- The two ">1 min outliers" in the old test file were transcription errors in that file, not engine errors. The PDFs show Mashhad 1405/10/1 sunrise as 6:39 (the file had 6:29) and Tabriz 1405/8/1 sunset as 17:37 (the file had 17:27). Both are now fixed in `test/cal/official_prayer_1405.txt`.

## Sources
- The provincial-centre and pilgrimage-city sheets for 1404 and 1405 come from calendar.ut.ac.ir:
  - «اوقات شرعی مراکز استان‌ها» (provincial centres)
  - «اوقات شرعی شهرهای زیارتی» (pilgrimage cities)
  - The pages link 76 PDFs. Every URL is in `test/fixtures/prayer/ut_official_sources.tsv`, and the PDFs are saved in `tools12/prayer/pdf/`.
- The PDFs sit behind an ArvanCloud JS-cookie challenge. `tools12/prayer/solve.sh` solves it the way a browser does: it evaluates the page's own cookie expression with node.
- The «اذان صبح در شب‌های سفید» notice (Fajr on white nights) is from the same site and saved as `white_nights.pdf`.
- Parser: `parse_pdfs.py` produces `official_ut_1404_1405.tsv`. It contains 76 city-years × 365 days, and every month has a valid length.
- Cross-check: JPL DE421 via Skyfield (`ref_skyfield.py`).
  - Geocentric apparent Sun with the same conventions: 99.85–99.93 % per time, with ties only.
  - Topocentric Sun: worse, about 1 s bias. This confirms the official tables are geocentric.

## Conventions the official tables use (established from the data, not assumed)
| item | official convention | evidence | engine |
|---|---|---|---|
| Fajr | Sun centre 17.7° below the horizon | 0 non-tie misses | 17.7° |
| Sunrise/sunset | centre at −0.8333° (34′ refraction + 16′ semi-diameter), fixed | fits to ≤0.02 s, so no extra term exists | −0.8333° |
| Maghrib | 4.5° depression | 0 non-tie misses | 4.5° |
| Midnight (Shia) | midpoint of sunset and next day's Fajr | 99.99 % | `MidnightRule.JAFARI` |
| Observer | geocentric, sea level: no dip, no elevation, no diurnal parallax | topocentric adds a 1 s bias | `useElevation=false` (default) |
| Coordinates | those printed on each sheet («مختصات در نظر گرفته شده», 0.01°) | — | see `official_city_coords.tsv` |
| Rounding | nearest minute, half-up. No precautionary (احتیاط) rounding: floor and ceil each fit only about 50 % | the cut is sharp at :30.00 ± 0.02 s | `PrayerRounding.NEAREST` (default). `SAFE` stays available as an opt-in |
| Ephemeris | high precision: agrees with DE421 to about 0.02 s | — | VSOP87D + FK5 + IAU-1980 nutation + aberration + GAST |
| Clock | Iran Standard Time +03:30 all year (no DST since 1401). Najaf/Karbala/Kadhimain/Samarra on Baghdad time, Makkah/Madinah on Riyadh time, Damascus on Damascus time | — | the zone's tz database. Iran is pinned to +03:30 (below) |
| Imsak | **not printed** on the sheets | — | Fajr − 10 min (Iranian custom, `imsakMinutes`) |
| White nights (sky never fully dark) | Imsak = Dhuhr + 12 h, Fajr = Imsak + 30 min (UT Institute of Geophysics notice) | `white_nights.pdf` | implemented (`utWhiteNights`, TEHRAN method) |
| Isha (14°), Asr | not on the official sheets | not validated against an official table | unchanged formulas, now on the precise Sun |

## Root cause and fixes (all in `src/main/java/ir/nojum/calendar/cal/`)
1. **Root cause of the 3,067 misses: the low-precision Sun.** The old Sun was the Meeus ch. 25 "low accuracy" model, about 0.01° (~2–4 s of time). Transit also used an approximate equation of time and GMST instead of GAST. A few seconds of error flips the rounding whenever the exact time is near :30, which happens on about 2 % of days.
   - New `SunPrecise.kt`:
     - Earth series: VSOP87D, 385 terms (≤0.08″ truncation), from the app's own `assets/astro/vsop87d.bin`
     - FK5 correction and the same DE441 alignment table as `astro/`
     - Nutation: IAU-1980, all 63 terms
     - Aberration: −20.4898″/R
     - Sidereal time: GAST
   - It is self-contained, so `cal/` still has no asset dependency.
   - `PrayerTimes.kt`: transit iterates the apparent hour angle to 0. Rise/set/Fajr/Maghrib/Asr iterate against `SunPrecise`.
   - Cost: about 0.25 ms per day on the JVM (27,740 days take ~7 s).
2. **Iran DST guard.** Phones whose tzdata predates 2022b still apply +04:30 in summer. That would shift every displayed time by 1 h. `PrayerCalc.utcOffsetSec()` pins Asia/Tehran (and Iran) to +03:30 from 2022-09-21 20:30 UTC onward. Other zones keep their tz-database DST.
3. **DST-change days elsewhere.** Local minutes now use the zone offset at each event's own instant, not the noon offset.
4. **Validity flags (new, defaulted fields on `PrayerDay`).**
   - `highLatAdjusted`: the set of times that are not the plain astronomical definition.
   - `polar`: the Sun does not rise or set that day. Sunrise/sunset/Maghrib/Midnight are then `Long.MIN_VALUE` and absent from `minutes`, never garbage.
   - `fullyValid`: true when neither of the above applies.
   - The **UI should show** «تقریبی (عرض جغرافیایی بالا)» (approximate, high latitude) for adjusted times and «خارج از محدوده اعتبار» (outside the valid range) when `polar`. I did not touch the UI.
5. **Official white-night rule** (TEHRAN method only, default on).
   - When Fajr at 17.7° does not exist: Imsak = previous Dhuhr + 12 h, Fajr = Imsak + 30 min.
   - For this method, a Fajr that *does* exist is never moved by the high-latitude rule. The official tables never adjust it.
   - Isha still follows the user's high-latitude rule.
   - Examples:
     - Oslo, 21 June: Imsak 01:19, Fajr 01:49 (flagged).
     - Tromsø, 21 June: `polar=true`, all twilight times "—".
6. Qibla bearing is untouched (Tehran 218.476°, asserted in the gate). `Qibla.sunOverKaabaJdUT` uses `transitJd`, so it is now seconds more accurate.

## Remaining item outside the engine (recommendation for the places owner)
- The app's place coordinates for the provincial centres differ slightly from the official sheet points. For example, Tehran is 35.6961/51.4231 in the app and 35.70/51.42 on the sheet.
- With app coordinates, about 2–3 % of days can show ±1 min against the printed table. The engine is right for the app's point: it is a different place by a few hundred metres.
- If the goal is for the 31 centres, when picked from the list (not GPS), to show exactly the official table, use `tools12/prayer/official_city_coords.tsv` for those entries.

## Regression gate
- `test/cal/prayer_gate.sh` compiles `cal/*.kt` and `test/cal/PrayerGolden.kt`, then checks all 166,440 cells plus the checks below. Exit 0 means PASS. Current result: `PRAYER GOLDEN: pass=27756 fail=0`.
  - Ramadan days
  - Imsak = Fajr − 10
  - Iran offset pins (2026 → +03:30, 2021 → +04:30)
  - London BST
  - Oslo white night
  - Tromsø polar day and night
  - Qibla unchanged
- Golden data: `test/fixtures/prayer/ut_official_1404_1405.tsv` and `ut_official_sources.tsv`.
- The existing `test/cal/run_tests.sh` (CalTest) still passes: 337 pass, 0 fail.

## Files
- **new:**
  - `src/main/java/ir/nojum/calendar/cal/SunPrecise.kt`
  - `test/cal/PrayerGolden.kt`
  - `test/cal/prayer_gate.sh`
  - `test/fixtures/prayer/ut_official_1404_1405.tsv`
  - `test/fixtures/prayer/ut_official_sources.tsv`
  - `tools12/prayer/*`: parser, harness, DE421 reference, PDFs, this report
- **changed:**
  - `src/main/java/ir/nojum/calendar/cal/PrayerTimes.kt`. The original is kept as `tools12/prayer/PrayerTimes.kt.orig`.
  - `test/cal/official_prayer_1405.txt`: 2 transcription fixes.
- **untouched:** UI, build scripts, `build/`, `out/`, and Qibla bearing code.
