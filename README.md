# تقویم نجومی — Nojum Calendar

**فارسی.** تقویم نجومی یک اپ اندروید (Kotlin، بدون Gradle) است: تقویم جلالی/قمری/میلادی با مناسبت‌های رسمی و تکمیلی،
اوقات شرعی و اذان، نجوم (آسمان شب، سیارات، ماه، خسوف و کسوف، صورت‌های فلکی)، ابزارک‌ها (ویجت‌ها)، اعلان‌ها و ابزارهای
جانبی (مبدل تاریخ و واحد، فال حافظ، قرآن و …). همه‌چیز آفلاین کار می‌کند و داده‌ها داخل APK هستند. بسته: `ir.nojum.calendar`،
minSdk 26، targetSdk 36.

**English.** Nojum Calendar is an offline Android app written in plain Kotlin with a custom, Gradle-free build:
Jalali / Hijri / Gregorian calendar with official and extra occasions, prayer times and adhan, astronomy (sky view, planets,
Moon, eclipses, constellations), home-screen widgets, notifications and tools (date/unit converters, Hafez, Quran, …).
Package `ir.nojum.calendar`, minSdk 26, targetSdk 36.

## Changelog — تغییرات

### 13.2.0 (versionCode 1320)
- **FA:** رفع ایرادهای بازبینی کامل (هسته، تقویم، رابط کاربری، برنامه): زمان رسمی ایران ‎+03:30 در همه‌ی محاسبه‌های «امروز» (AppTime/IranZone)،
  جدول آماده‌ی قمر در عقرب ۱۳۰۰–۱۵۰۰ (scorpio_table.bin)، درخواست اجازه‌ی اعلان فقط هنگام روشن کردن اعلان/اذان (بدون پنجره هنگام باز شدن برنامه؛
  کارت راهنما به‌جای پنجره)، احترام به اندازه‌ی قلم گوشی در جاگیری متن، توضیح صوتی واقعی برای ویجت‌ها (TalkBack)، انتخاب زبان برنامه در اندروید ۱۳+،
  ارقام فارسی/لاتین جدا برای اعلان و ویجت بدون تغییر رابط، پنهان شدن نقشه‌ی تاریخی (داده همراه برنامه نیست).
- **EN:** Full review fix pass (core, cal, UI, app): Iran Standard Time +03:30 for every "today" computation (AppTime/IranZone); shipped
  Moon-in-Scorpio table 1921–2123; POST_NOTIFICATIONS asked only when the user turns a notification/adhan feature on (no popup on
  launch; a non-modal hint card instead); text fit respects the phone font scale; widgets expose their rendered text to TalkBack;
  per-app language (localeConfig fa/en); per-thread digit style for notifications/widgets; historical map hidden (data not shipped);
  kc.sh cache key includes compiler version/flags and is checkout-path independent.

## Repository layout

| path | what |
|---|---|
| `src/main/java/ir/nojum/calendar/` | sources, one directory per build module (see below) |
| `res/`, `assets/`, `android/AndroidManifest.xml` | Android resources, offline data, manifest; `android/r8-rules.pro` = R8 rules |
| `build.sh`, `kc.sh` | the build (staged, cached, each stage < 120 s) |
| `test/` | JVM tests, gates and preview harnesses (`test/v10/gate.sh`, `test/cal/prayer_gate.sh`, …) |
| `tools*/` | data generators and audits (not needed to build) |
| `docs/` | specs, audits, [signing](docs/SIGNING.md) |

## Build — ساخت

```bash
export NJ_TOOLS=/path/to/tools          # toolchain, layout below (default /workspace/work/tools)
export NJ_BUILD=/tmp/njbuild            # optional; default <repo>/build (git-ignored)
./build.sh                              # all stages: mods data gl ui feat feat9 res app r8 pkg
./build.sh ui feat app                  # only some stages (cached stages are skipped)
```

Stages, in order:

| stage | output | notes |
|---|---|---|
| `mods` | `core astro cal places ikh conv` jars | pure Kotlin, no Android |
| `data` `gl` `ui` `feat` `feat9` | UI/graphics jars | `ui` excludes `gfx/ui/feat*` |
| `res` | `base.apk` (resources+assets) and `r.jar` | aapt2 compile/link, `javac` of `R.java` |
| `app` | `app.jar` | Android activities, services, widgets |
| `r8` (or `dex`) | `dexout/classes*.dex` | R8 shrinking; refuses to run if any module jar is missing or stale |
| `pkg` | `out/nojum.apk` | runs the gates, Zopfli, zipalign, signs (see [docs/SIGNING.md](docs/SIGNING.md)) |

Every stage fails with a non-zero exit on error. `kc.sh` caches each module by an md5 of its sources and dependency jars;
a failed compile deletes that module's jar, and `r8`/`dex`/`pkg` check every jar against the current sources
(`NJ_KC_CHECK=1 kc.sh …`), so a stale jar can never be packaged.

`pkg` gates: Quran checksum, prayer-time golden gate (`test/cal/prayer_gate.sh`), widget/battery/notification gates and the
overlap/ellipsis gate (`test/v10/gate.sh`, which stamps `test/v10/gate.ok` with the md5 of the ui/feat/feat9 jars it passed on).
`SKIP_GATE=1` skips only the overlap gate; `NJ_NO_ZOPFLI=1` skips the Zopfli pass (`pip install zopfli`).
Version: `VC=1320 VN=13.2.0 ./build.sh` (defaults are in `build.sh`).

## Toolchain layout — ابزارها (`$NJ_TOOLS`)

```
$NJ_TOOLS/
  jdk-17.0.21+9/                     Temurin JDK 17 (adoptium.net), for the host's CPU
  kotlinc/kotlinc/                   Kotlin compiler zip from github.com/JetBrains/kotlin/releases (tested: 2.4.21)
  platform/android-36/android.jar    dl.google.com/android/repository/platform-36_r02.zip
  bt/android-16/                     build-tools 36.0.0 (build-tools_r36_linux.zip unpacks as android-16):
                                     lib/d8.jar (D8 + R8), lib/apksigner.jar, aapt2, zipalign
  sdk-tools/build-tools -> …         directory with aapt2 + zipalign for the host (x86_64: ../bt/android-16)
```

Google's aapt2/zipalign are x86_64-only. On an aarch64 host `sdk-tools/build-tools` points to small wrappers that run the
build-tools 36 binaries through a static `qemu-x86_64` with a minimal Debian amd64 sysroot (`sdk-tools/qemu/`,
`sdk-tools/x86_64-sysroot/`). Debian's native `aapt2` (2.19, Android 14) cannot read the android-36 resource table, so it
does not work here. `bt/android-14` may be kept as a symlink to `android-16` for older checkouts.

Tests and gates under `test/` find the repo from their own location (or `$NJ_ROOT`) and the toolchain from `$NJ_TOOLS`;
some JVM harnesses also expect `$NJ_TOOLS/sqlite-jdbc.jar`.

## Signing — امضا

Release APKs are signed with the app's existing key; an APK signed with any other key cannot update installed copies.
The keystore and passwords are never committed. See [docs/SIGNING.md](docs/SIGNING.md).
