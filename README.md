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

### 13.2.2 (versionCode 1322)
- **FA (رنگ اعلان‌ها در حالت روز و شب):** ریشه‌ی خرابی رنگ اعلان‌ها هنگام عوض شدن حالت روز/شب گوشی برطرف شد. علت: متن اعلان‌های تصویری
  (اعلان تاریخ، ساعت سیاره‌ای، اذان، یادآورها، نمادهای نوار وضعیت) هنگام ارسال با رنگ همان لحظه در تصویر «پخته» می‌شد و تنها وقتی برنامه باز بود
  دوباره ارسال می‌شد؛ رنگ تأکید هم از حالت روز/شبِ خودِ برنامه گرفته می‌شد. اکنون: در اندروید ۱۲ به بالا هر تصویر برای هر دو حالت ساخته و به
  سیستم داده می‌شود تا خودش حالت درست را انتخاب کند (بی‌نیاز به ارسال دوباره)؛ رنگ‌های چیدمان از منابع روز/شب (values / values-night) خوانده
  می‌شوند؛ با هر تغییر حالت شب سیستم (حتی وقتی برنامه در پس‌زمینه است)، هنگام روشن شدن گوشی و آغاز برنامه و در هر تازه‌سازی زمان‌بندی‌شده، همه‌ی
  اعلان‌های زنده و ویجت‌ها دوباره رسم می‌شوند. یک طرح رنگ هماهنگ متریال ۳ برای همه‌ی اعلان‌ها از رنگ تأکید برنامه (یا رنگ پویای کاغذدیواری):
  متن اصلی و فرعی با کنتراست دست‌کم ۴٫۵ به ۱ روی همه‌ی پس‌زمینه‌های مرجع روشن و تیره، یک رنگ تأکید برای عدد روز، نوار و نماد، کپسول وقت شرعی
  جاری با رنگ «ظرف اصلی» (روشن: تُن ۹۰، تیره: تُن ۳۰) و قرمز فقط برای تاریخ تعطیل. حذف تکرارها: سطر بالای «ساعت | تاریخ | … » به‌طور پیش‌فرض
  حذف شد؛ متن اذان فقط «به افق …»؛ اعلان ساعت سیاره‌ای یک سطر «از … تا … (روز/شب)» بدون توضیح ثابت روش محاسبه؛ سطر طلوع/ظهر/غروب فقط
  وقت‌هایی را نشان می‌دهد که در ردیف اوقات نیست؛ «بعدی: …» وقتی کپسول همان وقت را نشان می‌دهد حذف می‌شود؛ زمان ارسال به عنوان افزوده نمی‌شود اگر
  در متن آمده باشد. آزمون JVM تازه `test/notif/daynight_gate.sh` (کنتراست همه‌ی متن‌ها در هر دو حالت، استقلال از حالت برنامه، بی‌تکراری). روی گوشی آزموده نشده است.
- **EN (notification colours in light and dark mode):** root-cause fix for broken notification colours after a system light/dark switch.
  Cause: the picture bodies (date card, planetary hour, adhan, reminders, status items) baked their ink at post time and were re-posted
  only while the app was on screen; the accent came from the app's own light/dark setting. Now: on Android 12+ every picture is rendered
  for both modes and attached with `RemoteViews.setIcon(…, light, dark)` / `setColorInt(…, light, dark)`, so SystemUI picks the right one at
  every inflation; layout colours are `values` / `values-night` resources; a system night-mode change (also with the app in the background:
  `Application.onConfigurationChanged` + a runtime `ACTION_CONFIGURATION_CHANGED` receiver), boot / process start and every scheduled refresh
  re-post all live notifications and re-render the widgets when the stored render token differs. One harmonious Material 3 tonal scheme
  (`NotifInk`) from the app accent or wallpaper dynamic colour: on-surface / on-surface-variant text ≥ 4.5:1 on every reference light/dark
  shade, one primary accent for the day number, bars and icons, the current-prayer pill in primaryContainer (tone 90 light / 30 dark) with
  onPrimaryContainer text, error red only for the holiday date. Repetition removed: the «time | date | …» header row is off by default
  (old choices cleared once), the adhan body is only the horizon, the planetary-hour alert is one line «from … to … (day/night)» without the
  constant method text, the sunrise/noon/sunset line keeps only times not already in the prayer row, «next: …» is dropped when the pill
  shows it, and the post time is not appended to a title/body that already says it. New JVM gate `test/notif/daynight_gate.sh`
  (contrast of every text in both modes, independence from the app theme, no repeated phrase). Not device-tested.
- **FA (مناسبت‌ها کامل):** مناسبت‌ها دیگر ناقص یا تکه‌تکه نمایش داده نمی‌شوند: همه‌ی مناسبت‌های روز (نه فقط اولی یا سه‌تای اول)، هر کدام در سطر(های)
  خودش و جدا از سطر طلوع/ظهر/غروب، شکستن سطر فقط میان واژه‌ها (هیچ واژه یا نیم‌فاصله‌ای نصف نمی‌شود)، هر سطر یک متن یکپارچه با پیوستگی درست
  حروف و جهت درست اعداد؛ اگر جا کم باشد اول اندازه‌ی قلم کمی کوچک می‌شود و فقط در آخرین چاره «… و n مناسبت دیگر» نوشته می‌شود؛ «…» فقط در نمای
  بسته. اعلان (تصویری و متن سیستمی با سطرهای جداگانه‌ی مناسبت)، ابزارک مناسبت‌ها، ابزارک‌های تاریخ/سه‌تقویم/اوقات و کارت روز برنامه. تعطیل‌ها به
  رنگ تعطیل، بقیه به رنگ متن فرعی. آزمون: بلندترین عنوان‌های داده (تا ۱۴۶ نویسه) و روزهای ۲ تا ۳ مناسبتی در اندازه‌ی اعلان، ابزارک و کارت روز کامل رسم می‌شوند.
- **EN (complete occasions):** occasions are no longer cut or fragmented: every occasion of the day (not only the first / first three), each on its own
  line(s), separate from the sunrise/noon/sunset line, wrapped only between words (never inside a word or at a ZWNJ), each line one shaped RTL
  run; when room is short the type steps down first and only then the rest is named («… و n مناسبت دیگر»); «…» only in collapsed views. Applies to the
  notification (picture body, and own resource-coloured rows in the system-text body), the occasions widget, the date/triple/prayer widgets and the
  in-app day card. Holidays in the holiday colour, others in the secondary ink. Gate: the longest titles in the data (up to 146 characters) and
  busy days with 2–3 occasions render complete at notification, widget and day-card sizes.

### 13.2.1 (versionCode 1321)
- **FA:** رفع چشمک‌زدن تقویم هنگام پیمایش و پرش هنگام اعمال تنظیمات: کارت‌ها هر قاب مستقیم رسم می‌شوند (بی‌جابه‌جایی میان رسم زنده و تصویر ذخیره)،
  لایه‌های تصویری روی پیکسل‌های کامل، بازرسم یک‌باره پس از رسیدن داده، تنظیمات در همان قاب بعدی و فقط یک بار اعمال می‌شوند (بی‌تأخیر ۱۲۰ میلی‌ثانیه
  و بی‌بازسازی دوم، با حفظ جای پیمایش)، بارگذاری دوباره‌ی پوسته در رشته‌های پس‌زمینه (ویجت/اعلان) حذف شد و حافظه‌ی متن و رسم پس‌زمینه از رابط جدا شد؛
  حذف همه‌ی پویانمایی‌های غیرنجومی (گذار صفحه و زبانه، محوشدن، فنر، درخشش، چشمک، چرخش بارگذاری، صفحه‌ی اذان)؛ ورق زدن ماه با رها کردن فوری؛
  صفحه‌ها کامل در نخستین قاب (بی‌اسکلت)؛ صحنه‌ها و پویانمایی‌های نجومی دست‌نخورده‌اند. حذف کامل قرآن (صفحه، جست‌وجو، متن و ترجمه‌ها، قلم امیری) و
  شاخص توده‌ی بدنی؛ حذف تزئینات غیرنجومی (صحنه‌ی مناسبت/منظره‌ی بالای صفحه، تصویرسازی‌ها، کارت منظره‌ی فصل، صفحه‌ی «گرافیک و فصل‌ها»، سبک
  نجومی کلاسیک). تنظیمات در شش گروه (تقویم، اعلان و اذان، اوقات شرعی، ظاهر، ویجت، پشتیبان) بی‌تکرار. رنگ تأکید پیشرفته: پویا (کاغذدیواری)،
  ۱۶ رنگ آماده، رنگ دلخواه با فام/پرمایگی/روشنی و کد هگز، ۹ طرح رنگ متریال (تونال، پرجنب‌وجوش، اکسپرسیو، وفادار، محتوا، تک‌رنگ، خنثی،
  رنگین‌کمان، سالاد میوه)، سه سطح کنتراست و پیش‌نمایش زنده. روی گوشی آزموده نشده است.
- **EN:** Fixes the calendar flicker while scrolling and the jump when applying a setting: cards are drawn live every frame (no switching
  between a live card and its bitmap copy), remaining layer blits land on whole device pixels, worker results invalidate once per frame,
  settings are applied once at the start of the next frame (no 120 ms debounce, no second rebuild, scroll position kept), background
  renders (widgets/notification) no longer reload the theme on their thread and use their own text-layout/shader/layer caches, and a
  width change rebuilds once instead of twice. All non-astronomy animation removed (page/tab transitions, fades, springs, shimmer, loading
  spin, adhan screen); the month pager switches instantly on release; pages are complete on their first frame. Astronomy scenes keep their
  motion. Removed: Quran (pages, search, texts, translations, Amiri Quran font, checksum gate), BMI tool, non-astronomy decoration (home
  occasion/landscape scene, vector illustrations, season card, «graphics & seasons» page, classic astral style). Settings: one screen with
  six groups (calendar, notifications & adhan, prayer times, appearance, widgets, backup) without repeated rows. Advanced accent colour:
  dynamic (wallpaper), 16 curated seeds, custom hue/chroma/tone + hex, 9 M3 scheme variants, 3 contrast levels, live preview; old accent /
  preset / dynamic / high-contrast prefs migrated. New JVM gate `test/v13/flicker_gate.sh`. Not device-tested.
- **FA (سعد و نحس):** برچسب «سعد / نحس / عادی» برای هر روز فقط از متن‌های منبع‌دار برنامه: مکارم الأخلاق ج۱ ص۴۷۴–۴۷۵ (سی روز ماه قمری) و
  روزهای نحس سال در بحار الأنوار ج۵۹ ص۵۴، با نام منبع کنار هر قاعده؛ روی تاریخ قمری رسمی ایران (همراه تصحیح ± کاربر، قابل تغییر در خود صفحه).
  قاعده‌ی روز هفته افزوده نشد، چون متن منبع‌داری برای آن در برنامه نیست. مرز روز: روز قمری از غروب آغاز می‌شود (برچسب‌گذاری شده) و پس از غروب، حکم
  روز قمری بعد نشان داده می‌شود. کارت حکم امروز با دلیل و منبع، زمان شروع و پایان قمر در عقرب (برجی و صورت فلکی، از جدول همراه برنامه) به وقت محلی،
  نمای ماه با نشانگر رنگی و راهنما و لمس هر روز برای جزئیات؛ برچسب یکسان در کارت روز، ویجت و اعلان. آزمون‌های JVM با تاریخ‌های تقویم رسمی ۱۴۰۶.
- **FA (ویجت‌ها، متریال ۳ اکسپرسیو):** RemoteViews جدا برای هر اندازه‌ی گزارش‌شده در اندروید ۱۲+، شعاع گوشه‌ی سیستم (بیرونی و درونی) و ۲۸dp در
  نسخه‌های قدیم‌تر، نشان تاریخ با شکل «کلوچه‌ای» و «انفجار نرم» (تعطیل)، فاصله‌گذاری ۱۶/۸dp، رنگ برچسب سعد/نحس، maxResize و previewLayout برای همه‌ی
  ویجت‌ها؛ دکمه‌ی ۴۸dp نوسازی حفظ شد. سلول‌های تقویم: امروز با شکل پر، روز انتخاب‌شده تونال، بی‌انیمیشن.
- **FA (ادغام صفحه‌های تکراری):** «قمر در عقرب (فهرست)» در «قمر در عقرب» (گرافیکی) و «ساعت‌ها» در «گالری ساعت‌ها» ادغام شد (شناسه‌های قدیمی همان
  صفحه را باز می‌کنند؛ انتخاب عقربه‌ای/دیجیتال یک بار منتقل می‌شود)؛ ثبت تکراری «فاصله تا دریا» و «مدیریت اعلان‌ها» (که هرگز باز نمی‌شد) حذف شد.
- **EN (sa'd / nahs):** Each day gets a سعد / نحس / عادی label built only from the sourced texts already in the app — Makarim al-Akhlaq
  1/474–475 (the 30 lunar days) and the yearly nahs days of Bihar al-Anwar 59/54 — with the source named beside every rule, on the official
  Iranian Hijri date (with the user's ± correction, adjustable on the page). No weekday rule was added: the app quotes no sourced weekday text.
  Day boundary: the lunar day starts at sunset (labelled); after sunset the next lunar day's label is shown. Today card with reason and
  source, Moon-in-Scorpio start/end in local time (sign and constellation, shipped table), month view with coloured markers + legend and
  tap-for-day; the same label in the day card, widgets and notifications. JVM tests on dates from the official 1406 calendar.
- **EN (widgets, M3 Expressive):** size-mapped RemoteViews on Android 12+, system widget radius (outer and inner) with a 28 dp fallback,
  M3E cookie / soft-burst date badges, 16/8 dp padding, sourced sa'd/nahs colour, maxResize + previewLayout for every widget; the 48 dp
  refresh button stays. Calendar cells: today filled shape, selected tonal, no animation.
- **EN (duplicate pages merged):** «Moon in Scorpio (list)» → «Moon in Scorpio» (graphic) and «Clocks» → «Clock gallery» (old ids open the
  kept page; analog/digital choice migrated once at startup); the never-reachable classic «distance to sea» and «notification manager»
  registrations were removed. Not device-tested; v12 / cliopatria data cannot be restored.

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
Version: `VC=1322 VN=13.2.2 ./build.sh` (defaults are in `build.sh`).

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
