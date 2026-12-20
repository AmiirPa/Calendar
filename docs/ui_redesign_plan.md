# Nojum UI redesign plan (v12.3 → v13)

Goal: one consistent, modern, calm design across every screen, without dropping any feature, with every visual choice
user-adjustable, correct Persian RTL and digits, no overlap, and no lag.

## 1. Principles
- Content first: one primary action per card, secondary data in a fold or the day-details sheet.
- One design system (tokens below) used by every page; no per-page magic numbers for spacing, type or radius.
- Material-3-like tonal surfaces: background → surface → surface-container (cards) → chips; accent only for state and
  primary actions. Light and dark derive from the same roles (Theme.BG / CARD / CHIP / TEXT / TEXT2 / TEXT3 / HAIRLINE).
- RTL: start = right. Numbers follow the «ارقام فارسی» setting everywhere (UI, notifications, widgets).
- Everything visual stays adjustable: theme preset, accent, card radius (Theme.radiusK), spacing (Theme.gapK), font,
  font scale, style (minimal / classic astral), light/dark/system, seasonal FX level, reduce motion.

## 2. Tokens (implemented in v12.3: `object DS` in gfx/ui/Theme.kt)
| token | values |
|---|---|
| spacing (4-pt grid) | S1 4 · S2 8 · S3 12 · S4 16 · S5 24 · S6 32 dp (× Theme.gapK) |
| type scale | caption 11 · label 12.5 · body 14 · title 16 · headline 19 · display 24 sp (× font scale) |
| radius | chip 12 · control 18 · card 24 · sheet 28 dp (× Theme.radiusK) |
| touch target | ≥ 44 dp |
| elevation | soft shadow on cards in light, hairline border in dark; no glow in Lite / reduce motion |

## 3. Screens
- **Home**: header (place · app mark · weather), hero scene (season-correct, no particles when weather unknown),
  prayer card (6 tiles + next-prayer line), tri-calendar cards, calendar card (month / week / day × solar / lunar /
  gregorian), selected-day summary → day details. Bottom inset padding so the nav never covers content.
- **Bottom nav**: 4 destinations (خانه، ابزارها، یادآوری، تنظیمات), floating pill, label always visible, 44 dp targets.
- **Hub / tools**: grouped 3-column tiles with icon container, title, one-line subtitle; search at top.
- **Day details**: date header with prev/next, official occasions as chips, extra occasions as a list (category ›
  source), prayer times, sun/moon, traditional items labelled «تفسیر سنتی».
- **Settings**: grouped cards (ظاهر، تقویم و مناسبت‌ها، اعلان‌ها، مکان، عملکرد) with one-line descriptions.
- **Location picker**: map card, search field (phone keyboard by default, results above the keyboard), nearby places.

## 4. Performance (lag)
- Ambient (decorative) motion capped at 30 fps, stops after 10 s idle, off in battery saver / Lite / reduce motion
  (implemented). Interactive animations run at vsync only while a spring is moving.
- Backdrop render thread paused when the activity is not visible (implemented, BackdropView.onPause).
- No data work on the draw thread: extra-occasions index, place search, month data built on background threads and cached.
- Static cards cached as layers (Ui.renderCache).
- Measure: `test/v9/run.sh … "perf N name"` reports JVM frame times (avg / p50 / p95); on device the Perf recorder
  (Settings › گزارش کندی) logs main-thread blocks > 100 ms.

## 5. Accessibility / motion
- Reduce motion (Settings › حالت سبک و اعداد › «کاهش حرکت», also follows the phone's «remove animations»):
  springs and fades jump to their end state; ambient motion off (implemented v12.3).
- Contrast: all text on tinted fills uses TEXT / ON_ACCENT roles; dialogs and keyboards are theme-aware (v12.3 #136).

## 6. Rollout status
- v12.3: tokens, reduce motion, theme-aware dialogs/keyboard, phone keyboard + IME insets, extra-occasions day list.
- Not yet: migrating every page's literals to DS tokens, new hub search, settings regrouping, home hero rework (#134).
  Each step must pass test/v10/gate.sh and be checked on rendered light + dark screenshots.
