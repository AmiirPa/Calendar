# HANDOFF — occasion & daily scenes (items #64 / #64b / #66) — 2026-11-22

Author: occasion-animation subagent. **No edits to existing source files, build/, out/.** Only new files (below).
The new package lives under `gfx/ui/`, so **the next `ui` module build (kc.sh ui $S/gfx/ui) compiles it automatically**.
Dry-compiled exactly like kc.sh (android.jar + stdlib, deps core astro cal places ikh conv data gl, all of gfx/ui minus feat) → 0 errors.

## Files (new)
| file | what |
|---|---|
| `src/main/java/ir/nojum/calendar/gfx/ui/occasion/OccasionFx.kt` | host object: settings keys, device tier, visibility/power-save pause, `tick()`, `draw()` |
| `…/occasion/OccMap.kt` | `Occ` enum, `DayCtx`, `OccMap.occasionOf(jdn)` + **mapping table to events.json ids** (KDoc), daily biome/motif tables, real sun/moon fill |
| `…/occasion/OccArt.kt` | shared vector toolkit `OA` (unit Path2 shapes built once, flame/candle, waving cloth, moon with real phase, ridges, stars, glows) |
| `…/occasion/SceneBase.kt` | cached static layer + live layer base class |
| `…/occasion/SceneNowruz.kt` | Nowruz haft-sin (sabzeh, samanu, senjed, sib, sir, serkeh, sekkeh, painted eggs, goldfish bowl, hyacinth, candle, almond branch + petals) |
| `…/occasion/SceneMourning.kt` | Muharram / Tasua / Ashura / generic martyrdom days / national mourning (shrine, alam flags «یا حسین», candles, tulips, drops) + `Arch` silhouettes |
| `…/occasion/SceneArbaeen.kt` | Arbaeen (road to Karbala, pilgrims, mawkib lanterns), Safar (empty road, swinging lanterns, black drape), Fatemiyeh |
| `…/occasion/SceneYalda.kt` | Yalda (arched girih window, moon, snow, korsi, pomegranate, watermelon, Hafez, ajil, tea steam, oil lamp) |
| `…/occasion/SceneFestive.kt` | Sizdah Bedar (knotted sabzeh, stream, kite, picnic, grass gusts), Chaharshanbe Suri (fires, sparks, leap), Mehregan, Sepandarmazgan + `Nature` helpers |
| `…/occasion/SceneIslamic.kt` | Ramadan, Qadr (verse 97:3), Eid Fitr, Eid Adha (Ka'ba + tawaf) / Arafa, Ghadir, Mab'ath, Nimeh Sha'ban, Mawlid (+ Imam Ali / Fatemeh / Imam Reza variants) |
| `…/occasion/SceneNational.kt` | 22 Bahman (flag of Iran + Azadi tower), Oil nationalisation (flag + pump-jack + refinery flare) |
| `…/occasion/SceneDaily.kt` | **#66** every ordinary day: 12 biomes × 35 motifs × real sky (sun alt / moon phase) × weather × per-day terrain seed |
| `test/occasion/OccShots.kt`, `test/occasion/occ.sh`, `test/occasion/montage.py` | JVM harness (renders, contact sheets, scene map, frame bench). Compiles only this package + AwtG2 against a jar snapshot in /tmp — never touches build/ |

Outputs: `v12shots/occasion/` — `<scene>_{light,dark}.png` (25 scenes × 2, 360 dp @3x), `occasions_sheet_{dark,light}.png`,
`days30_{noon,dusk,night}_sheet.png` (30 consecutive days from today, real sun/moon for Tehran), `months12_sheet.png`
(the 7th of each month at morning/dusk/night), `scene_map_1405.txt` (scene of every day of 1405), `bench_frametime.txt`, `anim_ashura_*.png`.

## Settings keys (KV)
- `fx.occasion` Boolean, default **true** — master toggle. Suggested row in Settings › ظاهر: «پویانمایی مناسبت‌ها و روزها».
- `fx.occasion.daily` Boolean, default **true** — also animate ordinary days (#66). Off → only occasion days.
- `fx.occasion.q` Int, default **−1** (auto by device class) · 0 low · 1 medium · 2 high.
Call `OccasionFx.configure(kv)` wherever `SeasonFx.configure(kv)` is called.

## Hook (NOT applied — V6.kt / Starfield.kt / CleanHome.kt / BackdropView.kt are hot files in the nojum-1212 build; please add)
Recommended host = a **banner card at the top of the home page** (the scenes are compositions with a foreground; behind
glass cards they would be hidden). ~3 lines in the home column (CleanHome / Screens home builder):
```kotlin
// 1) once per frame before drawing (cheap; recomputes only once a minute):
ir.nojum.calendar.gfx.ui.occasion.OccasionFx.tick(Ui.now, 210 /* or the zone offset in minutes */, !Theme.isLight)
// 2) a Custom row 360×200 dp (height 180–240 works; width any — the scene scales to w/360):
col += Custom(200f, null) { g, w, h -> g.exact { e -> if (OccasionFx.draw(e, 0f, 0f, w, h, Ui.now / 1000f, 20f)) { if (OccasionFx.animating) Ui.frame() } } }
// 3) settings: OccasionFx.configure(s.kv) next to SeasonFx.configure(s.kv); a Switch for fx.occasion (+ fx.occasion.daily)
```
- `g.exact {}` is required: scenes carry their own light/dark palettes and must bypass LightAdapt/DarkAdapt colour mapping.
- Visibility/perf (#59): set `OccasionFx.visible = false` when the banner scrolls out of view / activity paused / screen off
  (MainActivity.onPause → false, onResume → true); `OccasionFx.powerSave = PowerManager.isPowerSaveMode` (BackdropView already polls it every 5 s).
  `frameIntervalMs` = 16 (tier 2), 33 (tier 1), 0 (tier 0, battery saver, hidden, Lite, off → one still frame, no loop). Throttle `Ui.frame()` with it
  (e.g. `postInvalidateDelayed(OccasionFx.frameIntervalMs)` instead of a 120 Hz loop).
- Device tier once at startup (Android): `OccasionFx.deviceTier = OccasionFx.tierFor(am.isLowRamDevice, am.memoryClass, display.refreshRate, Runtime.getRuntime().availableProcessors())`.
- Place for sun/moon: `OccMap.lat/lon` = the saved city (default Tehran); `OccMap.hijriMode` = the user's Hijri mode setting.
- Optional backdrop variant: the same `OccasionFx.draw(...)` can run inside `BackdropView.render` (render thread) at reduced alpha, but the banner is the intended host.

## Mapping (full table in OccMap.kt KDoc)
NOWRUZ 1/1–1/12 (ids 1,2,4,6,7,11,15) · SIZDAH 1/13 (16) · CHAHARSHANBE_SURI last Tue of Esfand (400) · YALDA 9/30 (+10/1) (325,327,652) ·
MEHREGAN 7/10,7/16 (238,243) · SEPANDARMAZGAN 11/29 (395) · BAHMAN22 11/22 (392) · OIL 12/29 (428) · NATIONAL_MOURNING 3/14–15 (85) ·
MUHARRAM H1/* (429,430,433–436) · TASUA H1/9 (431) · ASHURA H1/10 (432) · SAFAR H2/* · ARBAEEN H2/20 (440; walk variant 2/13–19) ·
MOURNING H2/28 (441), H2/end (442), H3/8 (444), H7/25 (470), H10/25 (493), H1/25, H7/3 · FATEMIYEH H5/13–15 (456), H6/1–3 (457) ·
RAMADAN H9/* (480,482) · QADR H9/19–21 (483,485,486,488) · EID_FITR H10/1–2 (489,490) · ARAFA_ADHA H12/9–10 (504,506) · GHADIR H12/18 (508) ·
MABATH H7/27 (471) · NIMEH_SHABAN H8/15 (478,479; lights variant 8/3–5: 472,473,475) · MAWLID H3/12–17 (446,449–451), H7/13 (466), H6/20 (461), H11/11 (499) · DAILY otherwise.
Priority: mourning day > dedicated festive day > month theme. 1405 check (`scene_map_1405.txt`): 138 occasion-scene days, 227 daily.
Known coincidences in 1405: 1/1 = Eid al-Fitr 1447 → Nowruz scene wins; 3/14 = Ghadir 1447 → national mourning wins (respectful default). Change in `OccMap.occasionOf` if the user prefers otherwise.

## Performance (bench_frametime.txt, JVM java2d software raster at 1080×720 px — relative numbers only)
Mean 1.6–17 ms/frame (heaviest: Nowruz 17 ms, Suri 14 ms, Qadr 14 ms; daily 1.6 ms). Android hardware canvas is typically 5–15× faster.
Scene code allocates nothing per frame (paths built once; colour ramps memoised; analytic motion, no per-frame state); the bytes/frame in the bench are java.awt's own Shape/Paint objects.
Static parts (sky, landscape, architecture) are one `g.cached` layer per scene (DAILY: re-rendered only when the quantised sky level changes).

## Not done / limits
- The home-banner hook itself (above) — left to nojum-1212 to avoid colliding with the running build.
- Ramadan feature set of #64 (du'as, sahar/iftar countdown, tracker, widget) is NOT part of this module (animation only).
- Daily scenes (#66) are simpler than the occasion scenes (flat-vector landscapes + one animated motif); 35 motifs, 12 biomes.
- Emblem of Iran on the flag is a stylised approximation (four crescents + sword), takbir bands simplified.
