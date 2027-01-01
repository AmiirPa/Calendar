/*
 * ═══════════════════════════════════════════════════════════════════════════════════════════
 *  SaadCalendar.kt — تقویم سعد و نحس، یک فایل، بی اینترنت، بی اندروید          (version 1, 2026-12)
 *  package ir.saad.calendar · Kotlin/JVM · فقط kotlin-stdlib · هیچ import اندرویدی ندارد
 * ═══════════════════════════════════════════════════════════════════════════════════════════
 *
 *  ───────────────────────────────  فارسی  ───────────────────────────────
 *
 *  این فایل چه می‌کند؟
 *  این فایل فقط دو نوع چیز دارد و هیچ چیز سومی ندارد:
 *   (الف) حساب نجومی روی خود دستگاه: جای خورشید، ماه و پنج سیاره، طالع (درجه‌ی در حال طلوع)،
 *         طلوع و غروب خورشید، ساعت‌های سیاره‌ای (ترتیب کلدانی)، برج ماه و لحظه‌ی ورودش، ماه نو
 *         و ماه کامل، «ماه بی‌نظر» (خالی‌السیر)، رجعت عطارد، تبدیل تاریخ شمسی/میلادی، و برآورد
 *         تاریخ قمری (±۱ روز؛ برنامه‌ی میزبان می‌تواند تاریخ قمری رسمی را بدهد و جایگزین کند).
 *   (ب) متن عینِ کتاب، با جلد و صفحه:
 *         • مکارم الأخلاق، طبرسی، ج۱ ص۴۷۴–۴۷۵: حکم سی روز ماه قمری از امام صادق (ع) — عربی عین متن
 *           + ترجمه‌ی فارسی همین فایل.
 *         • بحار الأنوار، مجلسی، ج۵۹ ص۵۴ (https://lib.eshia.ir/11008/59/54): دوازده روز نحس سال
 *           (۲۲ محرم، ۱۰ صفر، ۴ ربیع‌الاول، ۲۸ ربیع‌الثانی، ۲۸ جمادی‌الاول، ۱۲ جمادی‌الثانی، ۱۲ رجب،
 *           ۲۶ شعبان، ۲۴ رمضان، ۲ شوال، ۲۸ ذی‌القعده، ۸ ذی‌الحجه)، حدیث ۲ (سفر در روزهای ۳، ۴، ۲۱، ۲۵)
 *           و سخن امیرالمؤمنین (ع) درباره‌ی سفر و ازدواج «والقمر في المحاق».
 *         • الکافی، کلینی، ج۸ ص۲۷۵ ح۴۱۶ (https://lib.eshia.ir/11005/8/275): سفر یا ازدواج «والقمر في العقرب».
 *         • المیزان، طباطبایی، ج۱۹ ص۷۱ (https://lib.eshia.ir/12016/19/71): برهان عقلی نه بر اثبات
 *           سعد و نحس هست و نه بر نفی آن.
 *  هیچ امتیاز، وزن، رنگ، یا «خلاصه‌ی قاعده»ی بی‌منبع در این فایل نیست.
 *
 *  یادداشت صادقانه: این‌ها باورهای سنتی‌اند، نه چیزی که ثابت شده باشد. سند بسیاری از این روایت‌ها
 *  ضعیف است یا اصلاً ذکر نشده: خود مجلسی روایت روزهای نحس سال را با «روي في بعض الكتب» می‌آورد،
 *  و مکارم الأخلاق متن سی روز را بی‌سند «عن الصادق» نقل می‌کند. علامه طباطبایی در المیزان (ج۱۹ ص۷۱)
 *  می‌نویسد: «ولا سبيل لنا إلى إقامة البرهان على سعادة يوم من الأيام … ولا نحوسته»؛ و نفی آن را هم
 *  نمی‌شود با برهان ثابت کرد. پس این فایل خبر می‌دهد کتاب چه گفته و آسمان کجاست؛ پیش‌گویی نمی‌کند.
 *
 *  API عمومی (همه در object SaadCalendar، مگر جایی که گفته شده):
 *   SaadCalendar.tzHours = 3.5                     منطقه‌ی زمانی ساعت‌ها (ایران، بی ساعت تابستانی)
 *   SaadCalendar.refraction = false                طلوع با شکست نور یا بدون آن (پیش‌فرض بدون، مثل مقایسه با pyephem)
 *   SaadCalendar.officialHijri = { jdn -> intArrayOf(y, m, d) or null }   تاریخ قمری رسمی (m = ۱…۱۲) برای جایگزینی برآورد
 *   Cal.jalaliToJdn(y, m, d) · Cal.gregorianToJdn(y, m, d) · Cal.jdnToJalali(jdn) · Cal.jdnToGregorian(jdn)
 *   SaadCalendar.hijri(jdn, place): Hijri         (estimated = true یعنی برآورد ±۱ روز)
 *   SaadCalendar.day(jdn, place): Day             همه‌ی واقعیت‌های یک روز: حکم مکارم، روز نحس سال، برج‌ها،
 *                                                 بی‌نظری، فاز ماه، ساعت‌ها، طلوع/غروب، و فهرست facts
 *   SaadCalendar.hours(jdn, place): List<Hour>     ۲۴ ساعت سیاره‌ای از طلوع تا طلوع بعد
 *   SaadCalendar.moments(jdn, place, filter)       لحظه‌هایی که شرط‌های نجومیِ خودِ میزبان (MomentFilter) را دارند
 *   SaadCalendar.find(purpose, startJdn, days, place, filter, limit, mohaqHours)  «بهترین زمان برای…»
 *   SaadCalendar.purposeNotes(purpose, hijriDay)    متن‌های کتاب که این روز را برای این کار نام برده‌اند (له/علیه)
 *   Sources.MAKARIM_DAYS · Sources.YEARLY_NAHS · Sources.KAFI · Sources.BIHAR_TRAVEL · Sources.BIHAR_MOHAQ · Sources.MIZAN
 *   Sky.*                                          موتور نجومی خام (Julian Day به UT)
 *
 *  مثال کمینه:
 *      val place = Place("تهران", 35.689, 51.389)
 *      val jdn = Cal.jalaliToJdn(1405, 9, 30)
 *      val d = SaadCalendar.day(jdn, place)
 *      println(d.makarim.verdict)                   // GOOD_WITH_EXCEPTION (روز ۱۱: «ما خلا الدخول على السلطان»)
 *      println(d.makarim.ar)                        // متن عربی همان روز
 *      d.facts.forEach { println(it.kind.toString() + " " + it.textFa) }
 *      val best = SaadCalendar.find(Purpose.TRADE, jdn, 90, place, MomentFilter.NONE, 5)
 *      best.forEach { println(SaadCalendar.whenText(it.moment.jd) + " " + it.reasons.joinToString { r -> r.textFa }) }
 *
 *  «بهترین زمان» چطور مرتب می‌شود (همه‌اش آشکار، بی امتیاز پنهان):
 *   ۱) روزهایی کنار می‌روند که کتاب درباره‌شان منع گفته: حکم «بد» در مکارم، روز نحس سال در بحار،
 *      و برای سفر/ازدواج: استثناهای همان روز در مکارم و بحار، و لحظه‌ای که ماه در برج عقرب است (کافی).
 *      محاق فقط وقتی اعمال می‌شود که میزبان تعریفش را با mohaqHours بدهد، چون متن تعریف ساعتی ندارد.
 *   ۲) شرط‌های نجومی را فقط میزبان انتخاب می‌کند (MomentFilter). این فایل نمی‌گوید کدام ساعت «سعد» است.
 *   ۳) ترتیب: اول روزهایی که مکارم آن روز را صریحاً برای همین کار نام برده، بعد بقیه؛ در هر گروه به ترتیب
 *      زمان. از هر روز یک لحظه: اگر شرط فاصله‌ی طالع تا ماه داده شده، کمترین فاصله؛ وگرنه اولین لحظه.
 *
 *  دقت (اندازه‌گیری با pyephem روی ۲۰۲۶-۱۲ تا ۲۰۲۷-۱۲، یک شهر آزمون؛ ref.json، ۱۲۹۷ نمونه):
 *   خورشید بیشینه ۰٫۰۰۶۱° · ماه ۰٫۰۰۲۸° · عطارد ۰٫۰۱۱۷° · زهره ۰٫۰۱۰۰° · مریخ ۰٫۰۱۴۵° · مشتری ۰٫۰۰۸۰° ·
 *   زحل ۰٫۰۲۶۴° · طالع ۰٫۰۰۰۱° · روشنی ماه ۰٫۲۰٪ · ورود ماه به برج (۱۷۳ مورد) بیشینه ۰٫۲۸ دقیقه ·
 *   ماه نو ۰٫۴۳ دقیقه · ماه کامل ۰٫۵۳ دقیقه · طلوع و غروب ۰٫۰۳ دقیقه (۱۳۲ روز).
 *   (اعداد دقیق همین فایل را SaadSelfCheck با ref.json دوباره چاپ می‌کند.) بیرون از ۲۰۲۰ تا ۲۰۳۵ ΔT ثابت
 *   ۶۹٫۵ ثانیه کمی خطا می‌سازد (در حد چند ثانیه‌ی زمانی).
 *
 *  چه چیزهایی حذف شد و چرا (نسبت به نسخه‌ی ۵٫۱ برنامه‌ی اصلی):
 *   ۱. «امتیاز روز» (شروع از ۶۰، +۱۵/+۱۰/−۵/−۳۵ برای حکم مکارم، −۴۰ روز نحس سال، −۲۵ محاق، +۵ ماه رو به پر،
 *      −۱۰ قمر در عقرب، −۵ ماه بی‌نظر، −۵ رجعت عطارد، محدود به ۰ تا ۱۰۰): وزن‌ها ساخته‌ی برنامه بود، نه کتاب.
 *   ۲. رنگ سبز/زرد/قرمز با آستانه‌ی ۷۰ و ۴۵: از همان امتیاز ساختگی می‌آمد. به‌جایش combinedVerdict فقط از
 *      دو حکم منبع‌دار ساخته می‌شود (روز نحس سال ← BAD، وگرنه حکم مکارم).
 *   ۳. امتیاز «بهترین زمان»: وزن برج ماه (ثور +۴، سرطان +۳، جدی −۲ …)، +۱ اسد/دلو برای «پیج یا کسب‌وکار»،
 *      +۲ ساعت مشتری/زهره، +۲ ماه پرنور (۴۰ تا ۱۷۰ درجه)، امتیاز نظر بعدی ماه (+۴ تثلیث، −۴ مقابله …)،
 *      ±۱ برای برج زهره و مشتری، +۱ روز خوب، −۲ ماه بی‌نظر. همه بی‌منبع.
 *   ۴. هدف «راه‌اندازی پیج یا کسب‌وکار»: کتاب چنین چیزی نگفته؛ فهرست روزهای خوبش ساخته‌ی برنامه بود.
 *      هدف‌های باقی‌مانده فقط آن‌هایی‌اند که متن مکارم صریحاً نام برده: سفر، ازدواج، خرید و فروش، و «هر حاجت».
 *   ۵. حذف روزهای ۲۷ تا ۳۰ قمری از جست‌وجو و شرط «سن ماه بین ۲۵ و ۱۷۵ درجه»: ساختگی؛ مکارم روزهای ۲۷، ۲۹ و ۳۰
 *      را خوب گفته است.
 *   ۶. تعریف «محاق = سه روز مانده به ماه نو» و حذف خودکارش: متن بحار تعریف ساعتی ندارد. حالا فقط ساعت‌های
 *      مانده به ماه نو گزارش می‌شود و میزبان اگر بخواهد تعریف را می‌دهد (mohaqHours).
 *   ۷. حذف لحظه‌های «قمر در عقرب» برای همه‌ی کارها: روایت کافی فقط سفر و ازدواج را می‌گوید؛ حالا فقط برای همین دو.
 *   ۸. منبع «التفهیم بیرونی، بند ۳۹۰» (ساعت‌های سیاره‌ای) و «بند ۴۴۳» (شرف ماه در ثور): «خلاصه‌ی قاعده» بود
 *      نه عین متن (exact=false) و متن کتاب در دست نبود. ترتیب کلدانی ساعت‌ها به‌عنوان حساب نجومی ماند، بی انتساب.
 *   ۹. برچسب «سعد / نیمه / نحس» برای ساعت‌ها (مشتری و زهره سعد، زحل و مریخ نحس): منبع عین‌متن نداشت.
 *      ساعت‌ها فقط با نام سیاره گزارش می‌شوند.
 *  ۱۰. توضیح‌های اصطلاح‌ها که ادعای بی‌منبع داشتند («منجم‌های قدیم شروع کار در این وقت را بی‌نتیجه می‌دانستند»،
 *      «قدیمی‌ها طالعِ روی ماه را لحظه‌ی قوی می‌دانستند»، «بهترین جای ماه، به گفته‌ی بیرونی»).
 *  ۱۱. ادعای «مجلسی در مرآة العقول ج۲۶ ص۲۸۷ سند را مجهول گفته» و «علامه در ص۷۵ همین را درباره‌ی ستاره‌ها می‌گوید»:
 *      این بار دوباره خوانده نشد، پس برداشته شد. به‌جایش پاورقی خودِ صفحه‌ی کافی (که خوانده شد) آمده است.
 *  ۱۲. جمله‌ی «فقیهان معمولاً از آن‌ها کراهت می‌فهمند» و توصیه‌ی کلی «صدقه، دعا، توکل»: بی‌منبع. (توصیه‌ی صدقه
 *      فقط در متن روز ۲۶ مکارم هست و همان‌جا مانده.)
 *  ۱۳. همه‌ی وابستگی به برنامه‌ی قبلی: نام بسته‌ی قدیمی (حالا ir.saad.calendar)، کلاس‌های مشترک آن برنامه، زبانه‌های دیگر، کلید امضا، رمز، out/ و gen/.
 *      سحر، تسخیر و جن در این فایل نیست و نبود.
 *
 *  ───────────────────────────────  English  ───────────────────────────────
 *
 *  What it is: a self-contained, offline, Android-free engine for a traditional "auspicious / inauspicious
 *  days" calendar. It contains ONLY (a) computed astronomy — Sun/Moon/planet longitudes, ascendant,
 *  sunrise/sunset, Chaldean planetary hours, Moon sign and ingress, new/full Moon, void-of-course Moon,
 *  Mercury retrograde, Shamsi/Gregorian conversion and an ESTIMATED Hijri date (±1 day; the host may pass
 *  the official Hijri date through SaadCalendar.officialHijri) — and (b) text quoted exactly from books,
 *  with volume and page: Makarim al-Akhlaq 1/474–475 (the 30 lunar days), Bihar al-Anwar 59/54 (the 12
 *  yearly nahs days, hadith 2 on travel, and the Commander of the Faithful on travel/marriage in al-mihaq),
 *  al-Kafi 8/275 h.416 (travel/marriage with the Moon in Scorpio), al-Mizan 19/71 (no rational proof either
 *  way). There are no scores, weights, colour thresholds or unquoted "rule summaries".
 *  These are traditional beliefs, not proven facts; many of the narrations have weak or no chains.
 *
 *  Public API: see the Persian list above (same names). Times are Julian Days (UT); local clock = UT + tzHours.
 *  Finder ordering (open, no hidden points): drop days/moments the quoted texts forbid for that purpose;
 *  apply only the astronomical conditions the host chose in MomentFilter; then order: days that Makarim
 *  names explicitly for that purpose first, the rest after, each group chronologically; one moment per day
 *  (smallest ascendant–Moon distance if that condition is set, else the earliest).
 *  (The old app's unsourced hour/ascendant conditions were removed from the public API; the self-check
 *  keeps a private copy only as a test fixture to confirm the astronomy matches earlier results.)
 *  Accuracy vs pyephem 2026-12…2027-12: see the numbers above (max errors in degrees / minutes).
 *  Removed and why: items 1–13 above. Self-test: run ir.saad.calendar.SaadSelfCheck [path/to/ref.json].
 *  Licence: the code is offered by its author for free use in your own app; the quoted Arabic texts are
 *  centuries-old public-domain works (the digital editions they were read from belong to their sites).
 * ═══════════════════════════════════════════════════════════════════════════════════════════
 */
package ir.nojum.calendar.saad

import kotlin.math.*

/** یک مکان روی زمین / a place: latitude north +, longitude east + (degrees) */
class Place(val name: String, val lat: Double, val lon: Double)

/* ======================================= astronomy ======================================= */

/** موتور نجومی خام. زمان همه‌جا Julian Day به UT است. / Raw astronomy; all times are Julian Day (UT). */
object Sky {
    private const val R = PI / 180
    /** ΔT for 2026–2027 (≈69.5 s), in days */
    const val DT = 69.5 / 86400.0
    fun n360(x: Double) = ((x % 360) + 360) % 360
    fun w180(x: Double) = n360(x + 180) - 180
    private fun sd(x: Double) = sin(x * R)
    private fun cd(x: Double) = cos(x * R)
    fun tt(jd: Double) = (jd + DT - 2451545.0) / 36525.0
    fun obliquity(T: Double) = 23.4392911 - 0.0130042 * T - 1.64e-7 * T * T
    fun nutLon(T: Double): Double {
        val om = 125.04452 - 1934.136261 * T; val L = 280.4665 + 36000.7698 * T; val Lm = 218.3165 + 481267.8813 * T
        return (-17.20 * sd(om) - 1.32 * sd(2 * L) - 0.23 * sd(2 * Lm) + 0.21 * sd(2 * om)) / 3600
    }

    /** خورشید: طول دایره‌البروجی (درجه) و فاصله (AU) — Meeus ch.25 / Sun longitude of date and distance */
    fun sun(jd: Double): DoubleArray {
        val T = tt(jd)
        val L0 = 280.46646 + 36000.76983 * T + 0.0003032 * T * T
        val M = 357.52911 + 35999.05029 * T - 0.0001537 * T * T
        val e = 0.016708634 - 0.000042037 * T - 0.0000001267 * T * T
        val C = (1.914602 - 0.004817 * T - 0.000014 * T * T) * sd(M) + (0.019993 - 0.000101 * T) * sd(2 * M) + 0.000289 * sd(3 * M)
        val v = M + C; val r = 1.000001018 * (1 - e * e) / (1 + e * cd(v))
        return doubleArrayOf(n360(L0 + C - 0.0056916 / r), r)
    }
    fun sunLon(jd: Double) = sun(jd)[0]

    // Meeus table 47.A: D, M, M', F, Σl (1e-6 deg)
    private val ML = intArrayOf(
        0, 0, 1, 0, 6288774, 2, 0, -1, 0, 1274027, 2, 0, 0, 0, 658314, 0, 0, 2, 0, 213618, 0, 1, 0, 0, -185116, 0, 0, 0, 2, -114332,
        2, 0, -2, 0, 58793, 2, -1, -1, 0, 57066, 2, 0, 1, 0, 53322, 2, -1, 0, 0, 45758, 0, 1, -1, 0, -40923, 1, 0, 0, 0, -34720,
        0, 1, 1, 0, -30383, 2, 0, 0, -2, 15327, 0, 0, 1, 2, -12528, 0, 0, 1, -2, 10980, 4, 0, -1, 0, 10675, 0, 0, 3, 0, 10034,
        4, 0, -2, 0, 8548, 2, 1, -1, 0, -7888, 2, 1, 0, 0, -6766, 1, 0, -1, 0, -5163, 1, 1, 0, 0, 4987, 2, -1, 1, 0, 4036,
        2, 0, 2, 0, 3994, 4, 0, 0, 0, 3861, 2, 0, -3, 0, 3665, 0, 1, -2, 0, -2689, 2, 0, -1, 2, -2602, 2, -1, -2, 0, 2390,
        1, 0, 1, 0, -2348, 2, -2, 0, 0, 2236, 0, 1, 2, 0, -2120, 0, 2, 0, 0, -2069, 2, -2, -1, 0, 2048, 2, 0, 1, -2, -1773,
        2, 0, 0, 2, -1595, 4, -1, -1, 0, 1215, 0, 0, 2, 2, -1110, 3, 0, -1, 0, -892, 2, 1, 1, 0, -810, 4, -1, -2, 0, 759,
        0, 2, -1, 0, -713, 2, 2, -1, 0, -700, 2, 1, -2, 0, 691, 2, -1, 0, -2, 596, 4, 0, 1, 0, 549, 0, 0, 4, 0, 537,
        4, -1, 0, 0, 520, 1, 0, -2, 0, -487, 2, 1, 0, -2, -399, 0, 0, 2, -2, -381, 1, 1, 1, 0, 351, 3, 0, -2, 0, -340,
        4, 0, -3, 0, 330, 2, -1, 2, 0, 327, 0, 2, 1, 0, -323, 1, 1, -1, 0, 299, 2, 0, 3, 0, 294)

    /** ماه: طول دایره‌البروجی زمین‌مرکز (درجه) — Meeus ch.47, 59 terms + A1/A2 / Moon longitude */
    fun moonLon(jd: Double): Double {
        val T = tt(jd); val T2 = T * T; val T3 = T2 * T; val T4 = T3 * T
        val Lp = 218.3164477 + 481267.88123421 * T - 0.0015786 * T2 + T3 / 538841 - T4 / 65194000
        val D = 297.8501921 + 445267.1114034 * T - 0.0018819 * T2 + T3 / 545868 - T4 / 113065000
        val M = 357.5291092 + 35999.0502909 * T - 0.0001536 * T2 + T3 / 24490000
        val Mp = 134.9633964 + 477198.8675055 * T + 0.0087414 * T2 + T3 / 69699 - T4 / 14712000
        val F = 93.2720950 + 483202.0175233 * T - 0.0036539 * T2 - T3 / 3526000 + T4 / 863310000
        val E = 1 - 0.002516 * T - 0.0000074 * T2
        val A1 = 119.75 + 131.849 * T; val A2 = 53.09 + 479264.290 * T
        var s = 0.0; var i = 0
        while (i < ML.size) {
            val m = ML[i + 1]; var c = ML[i + 4].toDouble()
            if (m == 1 || m == -1) c *= E else if (m == 2 || m == -2) c *= E * E
            s += c * sd(ML[i] * D + m * M + ML[i + 2] * Mp + ML[i + 3] * F); i += 5
        }
        s += 3958 * sd(A1) + 1962 * sd(Lp - F) + 318 * sd(A2)
        return n360(Lp + s / 1e6)
    }

    /* ---- planets: Schlyter orbital elements, with Jupiter/Saturn perturbations (d = days from J2000.0 − 1.5 d, i.e. Schlyter's day-0 epoch, 0h TT) ---- */
    private class El(val N: Double, val i: Double, val w: Double, val a: Double, val e: Double, val M: Double)
    private fun el(name: Int, d: Double): El = when (name) {
        0 -> El(0.0, 0.0, 282.9404 + 4.70935e-5 * d, 1.0, 0.016709 - 1.151e-9 * d, 356.0470 + 0.9856002585 * d)
        1 -> El(48.3313 + 3.24587e-5 * d, 7.0047 + 5.00e-8 * d, 29.1241 + 1.01444e-5 * d, 0.387098, 0.205635 + 5.59e-10 * d, 168.6562 + 4.0923344368 * d)
        2 -> El(76.6799 + 2.46590e-5 * d, 3.3946 + 2.75e-8 * d, 54.8910 + 1.38374e-5 * d, 0.723330, 0.006773 - 1.302e-9 * d, 48.0052 + 1.6021302244 * d)
        3 -> El(49.5574 + 2.11081e-5 * d, 1.8497 - 1.78e-8 * d, 286.5016 + 2.92961e-5 * d, 1.523688, 0.093405 + 2.516e-9 * d, 18.6021 + 0.5240207766 * d)
        4 -> El(100.4542 + 2.76854e-5 * d, 1.3030 - 1.557e-7 * d, 273.8777 + 1.64505e-5 * d, 5.20256, 0.048498 + 4.469e-9 * d, 19.8950 + 0.0830853001 * d)
        else -> El(113.6634 + 2.38980e-5 * d, 2.4886 - 1.081e-7 * d, 339.3939 + 2.97661e-5 * d, 9.55475, 0.055546 - 9.499e-9 * d, 316.9670 + 0.0334442282 * d)
    }
    private fun kepler(M: Double, e: Double): Double {
        var E = M + e / R * sd(M) * (1 + e * cd(M))
        for (k in 0 until 20) { val E1 = E - (E - e / R * sd(E) - M) / (1 - e * cd(E)); if (abs(E1 - E) < 1e-6) { E = E1; break }; E = E1 }
        return E
    }
    private fun atan2d(y: Double, x: Double) = atan2(y, x) / R
    private fun orbit(e: El): DoubleArray {
        val M = n360(e.M); val E = kepler(M, e.e)
        val xv = e.a * (cd(E) - e.e); val yv = e.a * sqrt(1 - e.e * e.e) * sd(E)
        val v = atan2d(yv, xv); val r = hypot(xv, yv); val N = n360(e.N); val w = n360(e.w); val i = e.i
        return doubleArrayOf(r * (cd(N) * cd(v + w) - sd(N) * sd(v + w) * cd(i)), r * (sd(N) * cd(v + w) + cd(N) * sd(v + w) * cd(i)), r * sd(v + w) * sd(i), r)
    }
    private fun sunSchlyter(d: Double): DoubleArray {
        val e = el(0, d); val M = n360(e.M); val E = kepler(M, e.e)
        val xv = cd(E) - e.e; val yv = sqrt(1 - e.e * e.e) * sd(E)
        return doubleArrayOf(n360(atan2d(yv, xv) + e.w), hypot(xv, yv))
    }
    private fun planetSchlyter(p: Int, d: Double): Double {
        val o = orbit(el(p, d)); var lonh = atan2d(o[1], o[0])
        val Mj = n360(el(4, d).M); val Ms = n360(el(5, d).M)
        if (p == 4) lonh += -0.332 * sd(2 * Mj - 5 * Ms - 67.6) - 0.056 * sd(2 * Mj - 2 * Ms + 21) + 0.042 * sd(3 * Mj - 5 * Ms + 21) - 0.036 * sd(Mj - 2 * Ms) + 0.022 * cd(Mj - Ms) + 0.023 * sd(2 * Mj - 3 * Ms + 52) - 0.016 * sd(Mj - 5 * Ms - 69)
        if (p == 5) lonh += 0.812 * sd(2 * Mj - 5 * Ms - 67.6) - 0.229 * cd(2 * Mj - 4 * Ms - 2) + 0.119 * sd(Mj - 2 * Ms - 3) + 0.046 * sd(2 * Mj - 6 * Ms - 69) + 0.014 * sd(Mj - 3 * Ms + 32)
        val latr = atan2(o[2], hypot(o[0], o[1])) / R
        val xh = o[3] * cd(lonh) * cd(latr); val yh = o[3] * sd(lonh) * cd(latr); val s = sunSchlyter(d)
        return n360(atan2d(yh + s[1] * sd(s[0]), xh + s[1] * cd(s[0])))
    }

    /** اندیس سیاره‌ها / planet indices (used everywhere in this file) */
    const val SUN = 0; const val MERCURY = 1; const val VENUS = 2; const val MARS = 3; const val JUPITER = 4; const val SATURN = 5; const val MOON = 6
    /** طول دایره‌البروجی سیاره (۰ خورشید … ۵ زحل، ۶ ماه) / ecliptic longitude of body p */
    fun planetLon(p: Int, jd: Double): Double = when (p) { SUN -> sunLon(jd); MOON -> moonLon(jd); else -> planetSchlyter(p, jd + DT - 2451543.5) }
    /** عطارد برگشتی است؟ / is Mercury retrograde (geocentric longitude decreasing) */
    fun mercuryRetro(jd: Double) = w180(planetLon(MERCURY, jd + 0.25) - planetLon(MERCURY, jd - 0.25)) < 0

    /** کشیدگی ماه از خورشید ۰…۳۶۰ / Moon–Sun elongation, 0..360 */
    fun elong(jd: Double) = n360(moonLon(jd) - sunLon(jd))
    /** کسر روشن ماه ۰…۱ / illuminated fraction (Meeus 48, simplified) */
    fun illum(jd: Double): Double {
        val T = tt(jd)
        val D = 297.8501921 + 445267.1114034 * T; val M = 357.5291092 + 35999.0502909 * T; val Mp = 134.9633964 + 477198.8675055 * T
        val i = 180 - D - 6.289 * sd(Mp) + 2.100 * sd(M) - 1.274 * sd(2 * D - Mp) - 0.658 * sd(2 * D) - 0.214 * sd(2 * Mp) - 0.110 * sd(D)
        return (1 + cd(i)) / 2
    }
    /** زمان نجومی محلی ظاهری (درجه) / apparent local sidereal time */
    fun lst(jd: Double, lonEast: Double): Double {
        val T = (jd - 2451545.0) / 36525
        val g = 280.46061837 + 360.98564736629 * (jd - 2451545.0) + 0.000387933 * T * T - T * T * T / 38710000
        return n360(g + nutLon(T) * cd(obliquity(T)) + lonEast)
    }
    /** طالع (درجه‌ی دایره‌البروج در افق شرقی) / ascendant longitude */
    fun ascendant(jd: Double, lat: Double, lonEast: Double): Double {
        val th = lst(jd, lonEast); val e = obliquity(tt(jd))
        return n360(atan2(cd(th), -(sd(th) * cd(e) + tan(lat * R) * sd(e))) / R)
    }
    fun sunAlt(jd: Double, lat: Double, lonEast: Double): Double {
        val s = sun(jd); val e = obliquity(tt(jd))
        val ra = atan2(cd(e) * sd(s[0]), cd(s[0])) / R; val dec = asin(sd(e) * sd(s[0])) / R
        val H = lst(jd, lonEast) - ra
        return asin(sd(lat) * sd(dec) + cd(lat) * cd(dec) * cd(H)) / R
    }
    /** طلوع و غروب (JD) روزی که نیمه‌شبش jd0 است؛ null در روز/شب قطبی / sunrise & sunset, upper limb */
    fun riseSet(jd0: Double, lat: Double, lonEast: Double, tzH: Double, refr: Boolean): DoubleArray? {
        val noon = jd0 + 0.5 + (tzH * 15 - lonEast) / 360
        fun h0(t: Double) = -(0.2666 / sun(t)[1]) - (if (refr) 0.5667 else 0.0)
        fun f(t: Double) = sunAlt(t, lat, lonEast) - h0(t)
        if (f(noon) < 0 || f(noon - 0.5) > 0) return null
        fun bis(a0: Double, b0: Double, rising: Boolean): Double {
            var a = a0; var b = b0
            repeat(32) { val m = (a + b) / 2; val v = f(m); if ((v > 0) == rising) b = m else a = m }
            return (a + b) / 2
        }
        return doubleArrayOf(bis(noon - 0.5, noon, true), bis(noon, noon + 0.5, false))
    }
    /** لحظه‌ای که طول g(t) به target می‌رسد / time when a longitude-like g(t) reaches target */
    fun solveLon(g: (Double) -> Double, target: Double, t0: Double, speed: Double, forward: Boolean): Double {
        var t = t0 + (if (forward) n360(target - g(t0)) else -n360(g(t0) - target)) / speed
        repeat(8) { val d = w180(target - g(t)); t += d / speed; if (abs(d) < 1e-6) return t }
        return t
    }
    /** [ورود، خروج] ماه در برج فعلی‌اش / Moon's current sign: [entry, exit] */
    fun moonSignSpan(jd: Double): DoubleArray {
        val s = floor(moonLon(jd) / 30)
        return doubleArrayOf(solveLon(::moonLon, s * 30, jd, 13.176, false), solveLon(::moonLon, (s + 1) * 30 % 360, jd, 13.176, true))
    }
    /** برج ماه ۰ حمل … ۱۱ حوت / Moon sign 0 Aries … 11 Pisces (tropical) */
    fun moonSign(jd: Double) = (moonLon(jd) / 30).toInt() % 12
    fun nextPhase(jd: Double, target: Double) = solveLon(::elong, target, jd, 12.19, true)
    fun prevPhase(jd: Double, target: Double) = solveLon(::elong, target, jd, 12.19, false)

    class Asp(val jd: Double, val planet: Int, val angle: Int)
    private val ANG = intArrayOf(0, 60, 90, 120, 180, 240, 270, 300)
    /** نظرهای دقیق ماه (۰، ۶۰، ۹۰، ۱۲۰، ۱۸۰) با شش جرم دیگر در [t0,t1] / exact Moon aspects */
    fun aspects(t0: Double, t1: Double): List<Asp> {
        val out = ArrayList<Asp>()
        for (p in 0..5) {
            fun g(t: Double) = n360(moonLon(t) - planetLon(p, t))
            val a = g(t0); val span = n360(g(t1) - a)
            for (an in ANG) if (n360(an - a) <= span) {
                val t = solveLon(::g, an.toDouble(), t0, 12.2, true)
                if (t >= t0 - 1e-6 && t <= t1 + 1e-6) out.add(Asp(t, p, if (an > 180) 360 - an else an))
            }
        }
        out.sortBy { it.jd }; return out
    }
    /** ماه بی‌نظر: از آخرین نظر دقیق (یا ورود به برج) تا خروج از برج / void-of-course span containing jd's sign */
    fun voidSpan(jd: Double): DoubleArray {
        val sp = moonSignSpan(jd); val a = aspects(sp[0], sp[1])
        return doubleArrayOf(if (a.isEmpty()) sp[0] else a.last().jd, sp[1])
    }
}

/* ======================================= calendars ======================================= */

/** تبدیل تاریخ شمسی (الگوریتم Borkowski / jalaali-js) و میلادی، روی شماره‌ی روز ژولینی (JDN) */
object Cal {
    private val BREAKS = intArrayOf(-61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181, 1210, 1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178)
    private fun div(a: Int, b: Int) = a / b
    private fun mod(a: Int, b: Int) = a - (a / b) * b
    private fun jalCal(jy: Int): IntArray {
        val gy = jy + 621; var leapJ = -14; var jp = BREAKS[0]; var jump = 0; var i = 1
        while (i < BREAKS.size) { val jm = BREAKS[i]; jump = jm - jp; if (jy < jm) break; leapJ += div(jump, 33) * 8 + div(mod(jump, 33), 4); jp = jm; i++ }
        var n = jy - jp; leapJ += div(n, 33) * 8 + div(mod(n, 33) + 3, 4); if (mod(jump, 33) == 4 && jump - n == 4) leapJ += 1
        val leapG = div(gy, 4) - div((div(gy, 100) + 1) * 3, 4) - 150; val march = 20 + leapJ - leapG
        if (jump - n < 6) n = n - jump + div(jump + 4, 33) * 33
        var leap = mod(mod(n + 1, 33) - 1, 4); if (leap == -1) leap = 4
        return intArrayOf(leap, gy, march)
    }
    /** میلادی ← JDN */
    fun gregorianToJdn(gy: Int, gm: Int, gd: Int): Int { val d = div((gy + div(gm - 8, 6) + 100100) * 1461, 4) + div(153 * mod(gm + 9, 12) + 2, 5) + gd - 34840408; return d - div(div(gy + 100100 + div(gm - 8, 6), 100) * 3, 4) + 752 }
    /** JDN ← میلادی [y, m, d] */
    fun jdnToGregorian(jdn: Int): IntArray { var j = 4 * jdn + 139361631; j = j + div(div(4 * jdn + 183187720, 146097) * 3, 4) * 4 - 3908; val i = div(mod(j, 1461), 4) * 5 + 308
        val gd = div(mod(i, 153), 5) + 1; val gm = mod(div(i, 153), 12) + 1; val gy = div(j, 1461) - 100100 + div(8 - gm, 6); return intArrayOf(gy, gm, gd) }
    /** شمسی ← JDN */
    fun jalaliToJdn(jy: Int, jm: Int, jd: Int): Int { val r = jalCal(jy); return gregorianToJdn(r[1], 3, r[2]) + (jm - 1) * 31 - div(jm, 7) * (jm - 7) + jd - 1 }
    /** JDN ← شمسی [y, m, d] */
    fun jdnToJalali(jdn: Int): IntArray {
        val g = jdnToGregorian(jdn); var jy = g[0] - 621; val r = jalCal(jy); val f = gregorianToJdn(g[0], 3, r[2]); var k = jdn - f
        if (k >= 0) { if (k <= 185) return intArrayOf(jy, 1 + div(k, 31), mod(k, 31) + 1); k -= 186 } else { jy -= 1; k += 179; if (r[0] == 1) k += 1 }
        return intArrayOf(jy, 7 + div(k, 30), mod(k, 30) + 1)
    }
    /** ۰ یکشنبه … ۶ شنبه / 0 Sunday … 6 Saturday */
    fun weekday(jdn: Int) = (jdn + 1) % 7
    val JALALI_MONTHS = listOf("فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور", "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند")
    val HIJRI_MONTHS = listOf("محرم", "صفر", "ربیع‌الاول", "ربیع‌الثانی", "جمادی‌الاول", "جمادی‌الثانی", "رجب", "شعبان", "رمضان", "شوال", "ذی‌القعده", "ذی‌الحجه")
    val GREG_MONTHS = listOf("ژانویه", "فوریه", "مارس", "آوریل", "مه", "ژوئن", "ژوئیه", "اوت", "سپتامبر", "اکتبر", "نوامبر", "دسامبر")
    val WEEKDAYS = listOf("یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه", "شنبه")
    private const val FD = "۰۱۲۳۴۵۶۷۸۹"
    /** رقم لاتین ← فارسی */
    fun fa(x: Any?): String = (x?.toString() ?: "").map { if (it in '0'..'9') FD[it - '0'] else it }.joinToString("")
}

/* ======================================= sources (exact text) ======================================= */

/** حکم روز در مکارم، خوانده از کلمه‌ی خودِ متن / Makarim day verdict, read off the text's own words */
enum class Verdict { GOOD, GOOD_WITH_EXCEPTION, MIXED, BAD }
/** 13.2.3: the Persian word of a verdict for user-visible text (the enum name «GOOD» was printed in results). */
fun verdictShortFa(v: Verdict) = when (v) { Verdict.GOOD -> "سعد"; Verdict.GOOD_WITH_EXCEPTION -> "سعد با استثنا"; Verdict.MIXED -> "ممزوج"; Verdict.BAD -> "نحس" }

/** یک روز از سی روز: عربی عین متن، ترجمه‌ی فارسی همین فایل، کلمه‌ی متن که حکم از آن خوانده شده */
class MakarimDay(val day: Int, val ar: String, val fa: String, val verdict: Verdict, val keyword: String) {
    val ref get() = Sources.MAKARIM_REF
}

/** یک نقل عین‌متن با جلد و صفحه / one exactly quoted passage with volume & page */
class Quote(val id: String, val book: String, val ref: String, val url: String, val ar: String, val fa: String, val note: String = "")

object Sources {
    const val MAKARIM_REF = "مکارم الأخلاق، رضی‌الدین حسن بن فضل طبرسی، ج۱ ص۴۷۴–۴۷۵، فصل «في اختيارات الأيام»، عن الصادق علیه‌السلام (بی‌سند نقل شده)"
    const val MAKARIM_READ = "متن عربی سی روز در نسخه‌ی ۵٫۱ از najafdesertlibrary.com (مکارم الأخلاق ج۱ ص۴۷۴ و ۴۷۵) خوانده شد؛ ترجمه‌ی فارسی از همین فایل است، نه از کتاب."

    /** سی روز ماه قمری، مکارم الأخلاق ج۱ ص۴۷۴–۴۷۵. ar = عین متن؛ fa = ترجمه‌ی این فایل؛ keyword = کلمه‌ی متن که verdict از آن خوانده شده */
    val MAKARIM_DAYS: List<MakarimDay> = listOf(
        MakarimDay(1, "أول يوم من الشهر سعد يصلح للقاء الامراء وطلب الحوائج والشراء والبيع والزراعة والسفر.",
            "روز خجسته‌ای است؛ برای دیدار با بزرگان و امیران، خواستن حاجت، خرید و فروش، کشاورزی و سفر خوب است.",
            Verdict.GOOD, "سعد"),
        MakarimDay(2, "الثاني منه يصلح للسفر وطلب الحوائج.",
            "برای سفر و خواستن حاجت خوب است.",
            Verdict.GOOD, "يصلح للسفر وطلب الحوائج"),
        MakarimDay(3, "الثالث منه ردئ لا يصلح لشئ جملة.",
            "روز بدی است؛ برای هیچ کاری خوب نیست.",
            Verdict.BAD, "ردئ لا يصلح لشئ جملة"),
        MakarimDay(4, "الرابع منه صالح للتزويج ويكره السفر فيه.",
            "برای ازدواج خوب است، ولی سفر در آن ناپسند است.",
            Verdict.GOOD_WITH_EXCEPTION, "ويكره السفر فيه"),
        MakarimDay(5, "الخامس منه ردئ نحس.",
            "روز بد و نحسی است.",
            Verdict.BAD, "ردئ نحس"),
        MakarimDay(6, "السادس منه مبارك يصلح للتزويج وطلب الحوائج.",
            "مبارک است؛ برای ازدواج و خواستن حاجت خوب است.",
            Verdict.GOOD, "مبارك"),
        MakarimDay(7, "السابع منه مبارك مختار يصلح لكل ما يراد ويسعى فيه.",
            "مبارک و برگزیده است؛ برای هر کاری که بخواهی و دنبالش بروی خوب است.",
            Verdict.GOOD, "مبارك مختار"),
        MakarimDay(8, "الثامن منه يصلح لكل حاجة سوى السفر، فإنه يكره فيه.",
            "برای هر حاجتی خوب است جز سفر، که در آن ناپسند است.",
            Verdict.GOOD_WITH_EXCEPTION, "سوى السفر"),
        MakarimDay(9, "التاسع منه مبارك يصلح لكل ما يريده الانسان، ومن سافر فيه رزق مالا ويرى في سفره كل خير.",
            "مبارک است و برای هر چه آدم بخواهد خوب است. هر که در آن سفر کند مالی روزی‌اش می‌شود و در سفرش همه‌جور خیر می‌بیند.",
            Verdict.GOOD, "مبارك"),
        MakarimDay(10, "العاشر صالح لكل حاجة سوى الدخول على السلطان. ومن فر فيه من السلطان اخذ. ومن ضلت له ضالة وجدها. وهو جيد للشراء والبيع. ومن مرض فيه برئ.",
            "برای هر حاجتی خوب است جز رفتن پیش حاکم. هر که در آن از حاکم فرار کند گرفته می‌شود. هر که چیزی گم کرده پیدایش می‌کند. برای خرید و فروش خوب است و هر که در آن بیمار شود خوب می‌شود.",
            Verdict.GOOD_WITH_EXCEPTION, "سوى الدخول على السلطان"),
        MakarimDay(11, "الحادي عشر يصلح للشراء والبيع ولجميع الحوائج وللسفر ما خلا الدخول على السلطان. وإن التواري فيه يصلح.",
            "برای خرید و فروش، همه‌ی حاجت‌ها و سفر خوب است، جز رفتن پیش حاکم. پنهان ماندن در آن خوب است.",
            Verdict.GOOD_WITH_EXCEPTION, "ما خلا الدخول على السلطان"),
        MakarimDay(12, "الثاني عشر يوم صالح مبارك، فاطلبوا فيه حوائجكم واسعوا لها، فإنها تقضى.",
            "روز خوب و مبارکی است؛ حاجت‌هایتان را در آن بخواهید و برایش تلاش کنید که برآورده می‌شود.",
            Verdict.GOOD, "يوم صالح مبارك"),
        MakarimDay(13, "الثالث عشر يوم نحس مستمر فاتقوا فيه جميع الأعمال.",
            "روز نحسِ پیوسته است؛ در آن از همه‌ی کارها پرهیز کنید.",
            Verdict.BAD, "يوم نحس مستمر"),
        MakarimDay(14, "الرابع عشر جيد للحوائج ولكل عمل.",
            "برای حاجت‌ها و هر کاری خوب است.",
            Verdict.GOOD, "جيد للحوائج ولكل عمل"),
        MakarimDay(15, "الخامس عشر صالح لكل حاجة تريدها، فاطلبوا فيه حوائجكم، فإنها تقضى.",
            "برای هر حاجتی که بخواهی خوب است؛ حاجت‌هایتان را در آن بخواهید که برآورده می‌شود.",
            Verdict.GOOD, "صالح لكل حاجة"),
        MakarimDay(16, "السادس عشر ردئ مذموم لكل شئ.",
            "روز بد و نکوهیده‌ای است برای همه چیز.",
            Verdict.BAD, "ردئ مذموم لكل شئ"),
        MakarimDay(17, "السابع عشر صالح مختار، فاطلبوا فيه ما شئتم، وتزوجوا وبيعوا واشتروا وازرعوا وابنوا وادخلوا على السلطان في حوائجكم فإنها تقضى.",
            "خوب و برگزیده است؛ هر چه خواستید در آن بخواهید: ازدواج کنید، بفروشید و بخرید، بکارید و بسازید، و برای کارهایتان پیش حاکم بروید که برآورده می‌شود.",
            Verdict.GOOD, "صالح مختار"),
        MakarimDay(18, "الثامن عشر مختار صالح للسفر وطلب الحوائج ومن خاصم فيه عدوه خصمه وغلبه وظفر به بقدرة الله.",
            "برگزیده است؛ برای سفر و خواستن حاجت خوب است. هر که در آن با دشمنش دعوا کند، به قدرت خدا بر او پیروز می‌شود.",
            Verdict.GOOD, "مختار"),
        MakarimDay(19, "التاسع عشر مختار صالح لكل عمل، ومن ولد فيه يكون مباركا.",
            "برگزیده و برای هر کاری خوب است؛ هر که در آن به دنیا بیاید مبارک است.",
            Verdict.GOOD, "مختار صالح لكل عمل"),
        MakarimDay(20, "العشرون جيد مختار للحوائج والسفر والبناء والغرس والعرس والدخول على السلطان يوم مبارك بمشية الله.",
            "خوب و برگزیده است برای حاجت‌ها، سفر، ساختمان، درخت کاشتن، عروسی و رفتن پیش حاکم؛ به خواست خدا روز مبارکی است.",
            Verdict.GOOD, "جيد مختار"),
        MakarimDay(21, "الحادي والعشرون يوم نحس مستمر.",
            "روز نحسِ پیوسته است.",
            Verdict.BAD, "يوم نحس مستمر"),
        MakarimDay(22, "الثاني والعشرون مختار صالح للشراء والبيع ولقاء السلطان والسفر والصدقة.",
            "برگزیده است؛ برای خرید و فروش، دیدار با حاکم، سفر و صدقه خوب است.",
            Verdict.GOOD, "مختار صالح"),
        MakarimDay(23, "الثالث والعشرون مختار جيد خاصة للتزويج والتجارات كلها والدخول على السلطان.",
            "برگزیده و خوب است، به‌ویژه برای ازدواج، همه‌ی تجارت‌ها و رفتن پیش حاکم.",
            Verdict.GOOD, "مختار جيد"),
        MakarimDay(24, "الرابع والعشرون يوم نحس مشئوم.",
            "روز نحس و شومی است.",
            Verdict.BAD, "يوم نحس مشئوم"),
        MakarimDay(25, "الخامس والعشرون ردئ مذموم يحذر فيه من كل شئ.",
            "روز بد و نکوهیده‌ای است؛ در آن از هر کاری پرهیز می‌شود.",
            Verdict.BAD, "ردئ مذموم"),
        MakarimDay(26, "السادس والعشرون صالح لكل حاجة سوى التزويج والسفر. وعليكم بالصدقة فيه، فإنكم تنتفعون به",
            "برای هر حاجتی خوب است جز ازدواج و سفر. در آن صدقه بدهید که سودش را می‌برید.",
            Verdict.GOOD_WITH_EXCEPTION, "سوى التزويج والسفر"),
        MakarimDay(27, "السابع والعشرون جيد مختار للحوائج ولكل ما يراد ولقاء السلطان.",
            "خوب و برگزیده است برای حاجت‌ها، هر کار دلخواه و دیدار با حاکم.",
            Verdict.GOOD, "جيد مختار"),
        MakarimDay(28, "الثامن والعشرون ممزوج.",
            "آمیخته است (هم خوب، هم بد).",
            Verdict.MIXED, "ممزوج"),
        MakarimDay(29, "التاسع والعشرون مختار جيد لكل حاجة ما خلا الكاتب، فإنه يكره له ذلك. ولا أرى له أن يسعى في حاجة إن قدر على ذلك. ومن مرض فيه برئ سريعا. ومن سافر فيه أصاب مالا كثيرا. ومن أبق فيه رجع.",
            "برگزیده و برای هر حاجتی خوب است، جز برای نویسنده (کاتب) که برایش ناپسند است؛ و صلاح نمی‌دانم اگر بتواند در آن پی حاجتی برود. هر که در آن بیمار شود زود خوب می‌شود، هر که سفر کند مال زیادی به دست می‌آورد و هر که گریخته باشد برمی‌گردد.",
            Verdict.GOOD_WITH_EXCEPTION, "ما خلا الكاتب"),
        MakarimDay(30, "الثلاثون مختار جيد لكل شئ ولكل حاجة من شراء وبيع وزرع وتزويج. ومن مرض فيه برئ سريعا. ومن ولد فيه يكون حليما مباركا ويرتفع أمره ويكون صادق اللسان صاحب وفاء.",
            "برگزیده و خوب است برای همه چیز و هر حاجتی: خرید و فروش، کشاورزی و ازدواج. هر که در آن بیمار شود زود خوب می‌شود، و هر که در آن به دنیا بیاید بردبار و مبارک می‌شود، کارش بالا می‌گیرد، راستگو و باوفاست.",
            Verdict.GOOD, "مختار جيد لكل شئ"))

    /** بحار الأنوار ۵۹/۵۴: روز نحس هر ماه قمری (کلید: اندیس ماه، ۰ = محرم) / yearly nahs: month index → day */
    val YEARLY_NAHS: Map<Int, Int> = mapOf(0 to 22, 1 to 10, 2 to 4, 3 to 28, 4 to 28, 5 to 12, 6 to 12, 7 to 26, 8 to 24, 9 to 2, 10 to 28, 11 to 8)

    val BIHAR_NAHS = Quote("bihar_nahs", "بحار الأنوار، علامه مجلسی (ط مؤسسة الوفاء)", "ج۵۹ ص۵۴، باب «سعادة أيام الشهور العربية ونحوستها»", "https://lib.eshia.ir/11008/59/54",
        "وروي في بعض الكتب عن الحسن بن علي العسكري عليه السلام أن في كل شهر من الشهور العربية يوم نحس لا يصلح ارتكاب شيء من الأعمال فيه سوى الخلوة والعبادة والصوم وهي الثاني والعشرون من المحرم والعاشر من صفر والرابع من الربيع الأول والثامن والعشرون من الربيع الثاني والثامن والعشرون من جمادى الأولى والثاني عشر من جمادى الثانية والثاني عشر من رجب والسادس والعشرون من شعبان والرابع والعشرون من شهر رمضان والثاني من شوال والثامن والعشرون من ذي القعدة والثامن ذي الحجة.",
        "در بعضی کتاب‌ها از امام حسن عسکری علیه‌السلام روایت شده که در هر ماه قمری یک روز نحس هست که در آن جز خلوت، عبادت و روزه انجام هیچ کاری شایسته نیست: ۲۲ محرم، ۱۰ صفر، ۴ ربیع‌الاول، ۲۸ ربیع‌الثانی، ۲۸ جمادی‌الاول، ۱۲ جمادی‌الثانی، ۱۲ رجب، ۲۶ شعبان، ۲۴ رمضان، ۲ شوال، ۲۸ ذی‌القعده و ۸ ذی‌الحجه.",
        "خود مجلسی می‌گوید «روي في بعض الكتب»؛ سندی ذکر نشده. متن در ۲۰۲۶-۱۲-۲۰ از lib.eshia.ir/11008/59/54 دوباره خوانده و مطابقت داده شد.")
    val BIHAR_TRAVEL = Quote("bihar_travel", "بحار الأنوار، علامه مجلسی", "ج۵۹ ص۵۴، حدیث ۲ (المکارم؛ پاورقی: «المكارم: ج ١، ص ٢٧٦»)", "https://lib.eshia.ir/11008/59/54",
        "المكارم : عن الصادق عليه السلام اتق الخروج إلى السفر يوم الثالث من الشهر والرابع منه والحادي والعشرين منه والخامس والعشرين منه فإنها أيام منحوسة",
        "از امام صادق علیه‌السلام: از بیرون رفتن به سفر در روز ۳، ۴، ۲۱ و ۲۵ ماه پرهیز کن، که روزهای نحسی‌اند.",
        "پاورقی همان صفحه: «في المصدر : فى اليوم الثالث».")
    val TRAVEL_DAYS_BIHAR = setOf(3, 4, 21, 25)
    val BIHAR_MOHAQ = Quote("bihar_mohaq", "بحار الأنوار، علامه مجلسی", "ج۵۹ ص۵۴", "https://lib.eshia.ir/11008/59/54",
        "وكان أمير المؤمنين عليه السلام يكره أن يسافر الرجل أو يتزوج والقمر في المحاق.",
        "امیرالمؤمنین علیه‌السلام خوش نداشت کسی وقتی ماه در محاق است سفر کند یا ازدواج کند.",
        "متن تعریف ساعتیِ «محاق» نمی‌دهد؛ این فایل فقط ساعت‌های مانده به ماه نو و روشنی ماه را گزارش می‌کند و تعریف را به میزبان می‌سپارد (mohaqHours).")
    val KAFI = Quote("kafi", "الکافی، شیخ کلینی (ط الاسلامیة)، ج۸ (الروضة)", "ج۸ ص۲۷۵، حدیث ۴۱۶، عن أبي عبد الله علیه‌السلام", "https://lib.eshia.ir/11005/8/275",
        "مَنْ سَافَرَ أَوْ تَزَوَّجَ وَالْقَمَرُ فِي الْعَقْرَبِ لَمْ يَرَ الْحُسْنَى",
        "هر کس وقتی ماه در عقرب است سفر یا ازدواج کند، نیکی (عاقبت خوش) نمی‌بیند.",
        "پاورقی ۷ همان صفحه از مرآة العقول: «ذلك أي في بروجها أو محاذاة كواكبها» یعنی ممکن است مراد برج عقرب باشد یا مقابل ستاره‌های صورت فلکی عقرب. این فایل برج (منطقه‌البروج حاره‌ای، ۲۱۰ تا ۲۴۰ درجه) را حساب می‌کند. متن در ۲۰۲۶-۱۲-۲۰ از lib.eshia.ir/11005/8/275 خوانده شد.")
    val MIZAN = Quote("mizan", "المیزان فی تفسیر القرآن، علامه طباطبایی", "ج۱۹ ص۷۱، «كلام في سعادة الأيام ونحوستها» ذیل سوره‌ی قمر", "https://lib.eshia.ir/12016/19/71",
        "ولا سبيل لنا إلى إقامة البرهان على سعادة يوم من الأيام أو زمان من الأزمنة ولا نحوسته [...] ولما مر بعينه لم يكن لنا سبيل إلى إقامة البرهان على نفي السعادة والنحوسة كما لم يكن سبيل إلى الإثبات وإن كان الثبوت بعيدا فالبعد غير الاستحالة. هذا بحسب النظر العقلي.",
        "ما راهی نداریم که با برهان عقلی ثابت کنیم روزی یا زمانی سعد یا نحس است؛ و به همان دلیل راهی هم نداریم که نبودنش را ثابت کنیم. هرچند بودنش بعید است، بعید بودن با محال بودن فرق دارد. این از نظر عقل است.",
        "متن در ۲۰۲۶-۱۲-۲۰ از lib.eshia.ir/12016/19/71 خوانده شد (هر دو جمله در همین صفحه است).")
    val ALL: List<Quote> = listOf(BIHAR_NAHS, BIHAR_TRAVEL, BIHAR_MOHAQ, KAFI, MIZAN)
    fun quote(id: String) = ALL.first { it.id == id }

    /** یادداشت صادقانه برای نشان دادن به کاربر / honest note to show users */
    const val ABOUT = "این تقویم دو چیز را کنار هم می‌گذارد: متن عین چند کتاب حدیث و تفسیر (مکارم الأخلاق، بحار الأنوار، الکافی، المیزان) با جلد و صفحه، و حساب نجومی روی خود دستگاه، بی اینترنت. این‌ها باورهای سنتی‌اند، نه چیزی که ثابت شده باشد؛ سند بسیاری از این روایت‌ها ضعیف است یا ذکر نشده (مثلاً مجلسی روایت روزهای نحس سال را با «روي في بعض الكتب» آورده). علامه طباطبایی در المیزان (ج۱۹ ص۷۱) نوشته برهان عقلی نه بر اثبات سعد و نحس زمان داریم و نه بر نفی آن. هیچ امتیاز یا رنگ ساختگی در این تقویم نیست."
}

/** کارهایی که متن مکارم صریحاً نام برده / purposes named explicitly in the Makarim text */
enum class Purpose { GENERAL, TRAVEL, MARRIAGE, TRADE }

/** یک واقعیت گزارش‌شده: یا منبع‌دار (sourceRef) یا حساب نجومی / one reported fact */
class Fact(val kind: Kind, val code: String, val textFa: String, val sourceRef: String? = null) {
    enum class Kind { SOURCED, ASTRONOMY }
}

/** متن کتاب درباره‌ی یک روز برای یک کار: for = له، against = علیه */
class PurposeNote(val against: Boolean, val textFa: String, val arQuote: String, val sourceRef: String)

/**
 * شرط‌های نجومی که میزبان برای «لحظه» انتخاب می‌کند. هیچ‌کدام در این فایل «سعد» شمرده نمی‌شود.
 * Astronomical conditions chosen by the host. None of them is declared auspicious by this file.
 */
data class MomentFilter(
    /** فقط ساعت‌های این سیاره‌ها (Sky.JUPITER …)؛ null = همه / only planetary hours of these planets */
    val hourPlanets: Set<Int>? = null,
    /** فقط ساعت‌های روز (طلوع تا غروب) / only daytime hours */
    val dayHoursOnly: Boolean = false,
    /** بیشینه‌ی فاصله‌ی طالع تا ماه (درجه)؛ null = بی شرط / max |ascendant − Moon| */
    val ascMoonMaxDeg: Double? = null,
    /** فقط ماه رو به پر شدن (کشیدگی ۰ تا ۱۸۰) / waxing Moon only */
    val waxingOnly: Boolean = false,
    /** ماه بی‌نظر نباشد / Moon not void of course */
    val notVoid: Boolean = false,
    /** عطارد برگشتی نباشد / Mercury not retrograde */
    val mercuryDirect: Boolean = false,
    /** برج‌هایی از ماه که کنار گذاشته می‌شوند (۰ حمل … ۱۱ حوت) / excluded Moon signs */
    val excludeMoonSigns: Set<Int> = emptySet()
) {
    companion object {
        /** بی شرط نجومی / no astronomical condition */
        val NONE = MomentFilter()
    }
}

/* ======================================= the calendar ======================================= */

object SaadCalendar {
    /** ساعت محلی = UT + tzHours (ایران ۳٫۵، بی ساعت تابستانی) / local clock offset */
    @Volatile var tzHours = 3.5
    /** طلوع با شکست نور (مثل تقویم رسمی) یا بدون آن (پیش‌فرض) / sunrise with or without refraction */
    @Volatile var refraction = false
    /**
     * تاریخ قمری رسمی که میزبان می‌دهد: jdn → [سال، ماه ۱…۱۲، روز] یا null. اگر داده شود برآورد را جایگزین می‌کند.
     * Official Hijri date supplied by the host: jdn → [y, m 1..12, d] or null; overrides the estimate.
     */
    @Volatile var officialHijri: ((Int) -> IntArray?)? = null

    val SIGNS = listOf("حمل", "ثور", "جوزا", "سرطان", "اسد", "سنبله", "میزان", "عقرب", "قوس", "جدی", "دلو", "حوت")
    val SIGNS_PLAIN = listOf("بره", "گاو", "دوپیکر", "خرچنگ", "شیر", "خوشه", "ترازو", "کژدم", "کمان", "بزغاله", "آب‌ریز", "ماهی")
    val PLANETS = listOf("شمس", "عطارد", "زهره", "مریخ", "مشتری", "زحل", "قمر")
    val PLANETS_PLAIN = listOf("خورشید", "تیر", "ناهید", "بهرام", "برجیس", "کیوان", "ماه")
    /** ترتیب کلدانی (زحل، مشتری، مریخ، خورشید، زهره، عطارد، ماه) / Chaldean order */
    val CHALDEAN = intArrayOf(Sky.SATURN, Sky.JUPITER, Sky.MARS, Sky.SUN, Sky.VENUS, Sky.MERCURY, Sky.MOON)
    /** خداوند ساعت اول هر روز هفته (۰ یکشنبه = خورشید …) به‌صورت اندیس در CHALDEAN */
    private val DAY_LORD = intArrayOf(3, 6, 2, 5, 1, 4, 0)

    fun midnight(jdn: Int) = jdn - 0.5 - tzHours / 24
    fun jdnOf(jd: Double) = floor(jd + 0.5 + tzHours / 24).toInt()
    fun nowJd() = System.currentTimeMillis() / 86400000.0 + 2440587.5
    /** "HH:MM" ساعت محلی با رقم لاتین (برای فارسی: Cal.fa) / local clock, floor to the minute */
    fun hm(jd: Double): String { val x = jd + 0.5 + tzHours / 24 + 1e-7; val m = floor((x - floor(x)) * 1440).toInt(); return String.format(java.util.Locale.US, "%02d:%02d", m / 60, m % 60) }
    /** نزدیک‌ترین دقیقه، برای لحظه‌های دقیق / rounded to the nearest minute */
    fun hmR(jd: Double) = hm(jd + 0.5 / 1440)
    fun jalaliText(jdn: Int): String { val j = Cal.jdnToJalali(jdn); return Cal.fa(j[2]) + " " + Cal.JALALI_MONTHS[j[1] - 1] + " " + Cal.fa(j[0]) }
    fun gregorianText(jdn: Int): String { val g = Cal.jdnToGregorian(jdn); return Cal.fa(g[2]) + " " + Cal.GREG_MONTHS[g[1] - 1] + " " + Cal.fa(g[0]) }
    /** «دوشنبه ۳۰ آذر، ساعت ۱۴:۴۵» */
    fun whenText(jd: Double): String { val n = jdnOf(jd); val j = Cal.jdnToJalali(n); return Cal.WEEKDAYS[Cal.weekday(n)] + " " + Cal.fa(j[2]) + " " + Cal.JALALI_MONTHS[j[1] - 1] + "، ساعت " + Cal.fa(hmR(jd)) }
    fun signName(i: Int) = SIGNS_PLAIN[i] + " (" + SIGNS[i] + ")"

    private val rsCache = HashMap<String, DoubleArray>()
    /** [طلوع، غروب] (JD) / sunrise, sunset of local civil day jdn (fallback 06:00/18:00 in polar day/night) */
    fun riseSet(jdn: Int, pl: Place): DoubleArray {
        val k = "$jdn|${pl.lat}|${pl.lon}|$refraction|$tzHours"
        synchronized(rsCache) { rsCache[k]?.let { return it } }
        val m = midnight(jdn)
        val r = Sky.riseSet(m, pl.lat, pl.lon, tzHours, refraction) ?: doubleArrayOf(m + 0.25, m + 0.75)
        synchronized(rsCache) { if (rsCache.size > 4000) rsCache.clear(); rsCache[k] = r }
        return r
    }

    /* ---------------------------------- Hijri ---------------------------------- */
    /** تاریخ قمری. m: ۰ = محرم … ۱۱ = ذی‌الحجه. estimated = برآورد (±۱ روز) / Hijri date, m 0-based */
    class Hijri(val y: Int, val m: Int, val d: Int, val start: Int, val length: Int, val estimated: Boolean) {
        val monthName get() = Cal.HIJRI_MONTHS[m]
    }
    private const val SYN = 29.530588853
    private const val ANCHOR_NM = 2461384.0 // conjunction of 2026-12-09, which began Rajab 1448
    @Volatile private var anchor = 0.0
    private fun anchorNm(): Double { if (anchor == 0.0) anchor = Sky.prevPhase(ANCHOR_NM + 1.0, 0.0); return anchor }
    /**
     * قاعده‌ی برآورد (حسابی، نه رؤیت): روز اول ماه = فردای اولین غروبی که دست‌کم ۲۰ ساعت بعد از مقارنه است.
     * Estimate rule: day 1 = the day after the first sunset at least 20 h after conjunction. Not a sighting.
     */
    fun monthStart(nm: Double, pl: Place): Int {
        val day = jdnOf(nm)
        for (k in 0..3) { val ss = riseSet(day + k, pl)[1]; if ((ss - nm) * 24 >= 20) return day + k + 1 }
        return day + 2
    }
    private val hjCache = HashMap<String, Hijri>()
    /** برآورد تاریخ قمری (بی جایگزینی رسمی) / pure estimate */
    fun hijriEstimate(jdn: Int, pl: Place): Hijri {
        val ck = "$jdn|${pl.lat}|${pl.lon}|$tzHours"
        synchronized(hjCache) { hjCache[ck]?.let { return it } }
        var nm = Sky.prevPhase(midnight(jdn) + 1.0, 0.0)
        var st = monthStart(nm, pl)
        if (st > jdn) { nm = Sky.prevPhase(nm - 2, 0.0); st = monthStart(nm, pl) }
        val st2 = monthStart(Sky.nextPhase(nm + 2, 0.0), pl)
        val k = Math.round((nm - anchorNm()) / SYN).toInt()
        val idx = 6 + k
        val h = Hijri(1448 + Math.floorDiv(idx, 12), Math.floorMod(idx, 12), jdn - st + 1, st, st2 - st, true)
        synchronized(hjCache) { if (hjCache.size > 4000) hjCache.clear(); hjCache[ck] = h }
        return h
    }
    /** تاریخ قمری: رسمی اگر میزبان داده باشد، وگرنه برآورد / official if supplied, else estimate */
    fun hijri(jdn: Int, pl: Place): Hijri {
        val o = officialHijri?.invoke(jdn)
        if (o != null && o.size >= 3 && o[1] in 1..12 && o[2] in 1..30) {
            val start = jdn - o[2] + 1
            val end = officialHijri?.invoke(start + 29)
            val len = if (end != null && end.size >= 3 && end[2] == 30) 30 else if (end != null && end.size >= 3 && end[2] == 1) 29 else hijriEstimate(jdn, pl).length
            return Hijri(o[0], o[1] - 1, o[2], start, len, false)
        }
        return hijriEstimate(jdn, pl)
    }

    /* ---------------------------------- sourced day rules ---------------------------------- */
    fun makarim(hijriDay: Int): MakarimDay = Sources.MAKARIM_DAYS[hijriDay.coerceIn(1, 30) - 1]
    fun isYearlyNahs(h: Hijri) = Sources.YEARLY_NAHS[h.m] == h.d

    /** هر چه متن‌ها درباره‌ی این روز ماه برای این کار گفته‌اند (بی قمر در عقرب و محاق که به لحظه بسته است) */
    fun purposeNotes(purpose: Purpose, hijriDay: Int): List<PurposeNote> {
        val out = ArrayList<PurposeNote>(); val md = makarim(hijriDay)
        fun mk(against: Boolean, kw: String, fa: String) = out.add(PurposeNote(against, fa, kw, Sources.MAKARIM_REF + "، روز " + Cal.fa(hijriDay)))
        when (purpose) {
            Purpose.TRAVEL -> {
                when (hijriDay) {
                    4 -> mk(true, "ويكره السفر فيه", "مکارم: سفر در این روز ناپسند است")
                    8 -> mk(true, "سوى السفر، فإنه يكره فيه", "مکارم: برای هر حاجتی جز سفر")
                    26 -> mk(true, "سوى التزويج والسفر", "مکارم: برای هر حاجتی جز ازدواج و سفر")
                    1, 2, 11, 18, 20, 22 -> mk(false, "والسفر / للسفر", "مکارم: سفر را برای این روز نام برده")
                    9 -> mk(false, "ومن سافر فيه رزق مالا", "مکارم: هر که در آن سفر کند مالی روزی‌اش می‌شود")
                    29 -> mk(false, "ومن سافر فيه أصاب مالا كثيرا", "مکارم: هر که در آن سفر کند مال زیادی به دست می‌آورد")
                }
                if (hijriDay in Sources.TRAVEL_DAYS_BIHAR) out.add(PurposeNote(true, "بحار، حدیث ۲: از شروع سفر در این روز پرهیز کن", "اتق الخروج إلى السفر …", Sources.BIHAR_TRAVEL.book + "، " + Sources.BIHAR_TRAVEL.ref))
            }
            Purpose.MARRIAGE -> when (hijriDay) {
                26 -> mk(true, "سوى التزويج والسفر", "مکارم: برای هر حاجتی جز ازدواج و سفر")
                4, 6 -> mk(false, "يصلح للتزويج", "مکارم: برای ازدواج خوب است")
                17 -> mk(false, "وتزوجوا", "مکارم: «ازدواج کنید»")
                20 -> mk(false, "والعرس", "مکارم: عروسی را نام برده")
                23 -> mk(false, "خاصة للتزويج", "مکارم: به‌ویژه برای ازدواج")
                30 -> mk(false, "وتزويج", "مکارم: ازدواج را نام برده")
            }
            Purpose.TRADE -> when (hijriDay) {
                1 -> mk(false, "والشراء والبيع", "مکارم: خرید و فروش را نام برده")
                10 -> mk(false, "وهو جيد للشراء والبيع", "مکارم: برای خرید و فروش خوب است")
                11 -> mk(false, "يصلح للشراء والبيع", "مکارم: برای خرید و فروش خوب است")
                17 -> mk(false, "وبيعوا واشتروا", "مکارم: «بفروشید و بخرید»")
                22 -> mk(false, "صالح للشراء والبيع", "مکارم: برای خرید و فروش خوب است")
                23 -> mk(false, "والتجارات كلها", "مکارم: همه‌ی تجارت‌ها")
                30 -> mk(false, "من شراء وبيع", "مکارم: خرید و فروش را نام برده")
            }
            Purpose.GENERAL -> {}
        }
        if (md.verdict == Verdict.BAD) out.add(0, PurposeNote(true, "مکارم: حکم این روز «" + md.keyword + "» است", md.keyword, Sources.MAKARIM_REF + "، روز " + Cal.fa(hijriDay)))
        return out
    }

    /* ---------------------------------- planetary hours ---------------------------------- */
    /** یک ساعت سیاره‌ای (۱…۲۴). planet اندیس Sky.* است. / one planetary hour */
    class Hour(val n: Int, val day: Boolean, val planet: Int, val start: Double, val end: Double)
    /** ۲۴ ساعت نابرابر از طلوع تا طلوع بعد، ترتیب کلدانی / 24 unequal hours, Chaldean order */
    fun hours(jdn: Int, pl: Place): List<Hour> {
        val a = riseSet(jdn, pl); val b = riseSet(jdn + 1, pl)
        val dl = (a[1] - a[0]) / 12; val nl = (b[0] - a[1]) / 12; val i0 = DAY_LORD[Cal.weekday(jdn)]
        return (0 until 24).map { h -> val st = if (h < 12) a[0] + h * dl else a[1] + (h - 12) * nl
            Hour(h + 1, h < 12, CHALDEAN[(i0 + h) % 7], st, st + if (h < 12) dl else nl) }
    }

    /* ---------------------------------- moments ---------------------------------- */
    /** لحظه: jd لحظه‌ی برگزیده در پنجره‌ی [from, to] / a moment inside a window that passes the filter */
    class Moment(val jd: Double, val from: Double, val to: Double, val hour: Hour, val ascMoonDist: Double, val moonSign: Int)
    private class VoidC { var span: DoubleArray? = null
        fun at(t: Double): Boolean { val s = span; if (s == null || t < s[0] - 3 || t >= s[1]) span = Sky.voidSpan(t); return t >= span!![0] && t < span!![1] } }
    fun isVoid(t: Double) = Sky.voidSpan(t).let { t >= it[0] && t < it[1] }
    /** لحظه‌ی دقیقی که طالع روی ماه می‌افتد، نزدیک t / exact ascendant = Moon instant near t */
    fun ascMoonExact(t: Double, pl: Place): Double {
        fun g(x: Double) = Sky.w180(Sky.ascendant(x, pl.lat, pl.lon) - Sky.moonLon(x))
        var a = t - 1.0 / 1440; var b = t + 1.0 / 1440; var fa = g(a); var fb = g(b)
        repeat(6) { if (fb == fa) return b; val c = b - fb * (b - a) / (fb - fa); a = b; fa = fb; b = c; fb = g(b) }
        return if (abs(b - t) < 10.0 / 1440 && abs(fb) < 0.05) b else t
    }
    private fun ascDist(t: Double, pl: Place) = abs(Sky.w180(Sky.ascendant(t, pl.lat, pl.lon) - Sky.moonLon(t)))

    /**
     * همه‌ی پنجره‌های یک روز (از طلوع تا طلوع بعد) که شرط‌های filter را دارند، دقیقه به دقیقه.
     * All windows of the day (sunrise to next sunrise) that pass the host's filter, minute by minute.
     * extra: شرط اضافه روی لحظه (مثلاً حذف قمر در عقرب برای سفر) / an extra per-instant test.
     */
    fun moments(jdn: Int, pl: Place, filter: MomentFilter, hrs: List<Hour> = hours(jdn, pl), extra: ((Double) -> Boolean)? = null): List<Moment> {
        val out = ArrayList<Moment>(); val vc = VoidC(); val maxA = filter.ascMoonMaxDeg
        for (h in hrs) {
            if (filter.hourPlanets != null && h.planet !in filter.hourPlanets) continue
            if (filter.dayHoursOnly && !h.day) continue
            if (filter.mercuryDirect && Sky.mercuryRetro((h.start + h.end) / 2)) continue
            var t = h.start; var run: ArrayList<Pair<Double, Double>>? = null
            fun flush() { val r = run ?: return; run = null; if (r.isEmpty()) return
                var bt: Double; var bd: Double
                if (maxA != null) { val b = r.minByOrNull { it.second }!!
                    val ex = ascMoonExact(b.first, pl); val dx = ascDist(ex, pl)
                    if (dx < b.second && ex >= h.start && ex < h.end) { bt = ex; bd = dx } else { bt = b.first; bd = b.second } }
                else { bt = r.first().first; bd = r.first().second }
                out.add(Moment(bt, r.first().first, r.last().first, h, bd, Sky.moonSign(bt))) }
            while (t < h.end) {
                val ml = Sky.moonLon(t); val dA = ascDist(t, pl)
                if (maxA != null && dA > maxA + 4) { flush(); t += 4.0 / 1440; continue }
                val e = Sky.n360(ml - Sky.sunLon(t))
                val ok = (maxA == null || dA <= maxA) && (!filter.waxingOnly || (e > 0 && e < 180)) &&
                    ((ml / 30).toInt() % 12 !in filter.excludeMoonSigns) && (!filter.notVoid || !vc.at(t)) && (extra == null || extra(t))
                if (ok) { if (run == null) run = ArrayList(); run!!.add(t to dA) } else flush()
                t += 1.0 / 1440
            }
            flush()
        }
        return out
    }

    /* ---------------------------------- one day ---------------------------------- */
    class Span(val from: Double, val to: Double, val sign: Int = -1)
    /** همه‌ی واقعیت‌های یک روز محلی / all facts of one local civil day */
    class Day(val jdn: Int, val pl: Place) {
        val hijri = hijri(jdn, pl)
        val rs = riseSet(jdn, pl)
        val hours = hours(jdn, pl)
        val m0 = midnight(jdn); val m1 = m0 + 1
        val noon = (rs[0] + rs[1]) / 2
        /** برج‌های ماه در این روز (از نیمه‌شب تا نیمه‌شب) / Moon signs during the day */
        val signs = ArrayList<Span>().also { l -> var t = m0; while (t < m1) { val sp = Sky.moonSignSpan(t + 1e-6); l.add(Span(sp[0], sp[1], Sky.moonSign(t + 1e-6))); t = sp[1] + 1e-5 } }
        /** بازه‌های ماه بی‌نظر که با این روز هم‌پوشانی دارند / void-of-course spans overlapping the day */
        val voids = ArrayList<Span>().also { l -> var t = m0; while (t < m1) { val v = Sky.voidSpan(t + 1e-6); if (v[1] > m0 && v[0] < m1) l.add(Span(v[0], v[1])); t = v[1] + 1e-5 } }
        val scorpio = signs.firstOrNull { it.sign == 7 }
        val elongNoon = Sky.elong(noon)
        val waxingAtNoon = elongNoon < 180
        val illumNoon = Sky.illum(noon)
        val nextNew = Sky.nextPhase(noon, 0.0); val nextFull = Sky.nextPhase(noon, 180.0)
        /** ساعت‌های مانده از ظهر تا ماه نو بعدی (برای تعریف محاق به دست میزبان) */
        val hoursToNewMoonAtNoon = (nextNew - noon) * 24
        val mercuryRetro = Sky.mercuryRetro(noon)
        val makarim = makarim(hijri.d)
        val yearlyNahs = isYearlyNahs(hijri)
        /** حکم ترکیبی، فقط از دو حکم منبع‌دار: روز نحس سال ← BAD، وگرنه حکم مکارم */
        val combinedVerdict: Verdict get() = if (yearlyNahs) Verdict.BAD else makarim.verdict
        /** فهرست شفاف واقعیت‌ها / transparent list of facts */
        val facts = ArrayList<Fact>()
        init {
            val hd = Cal.fa(hijri.d) + " " + hijri.monthName + " " + Cal.fa(hijri.y) + (if (hijri.estimated) " (برآورد، ممکن است یک روز جابه‌جا باشد)" else " (رسمی)")
            facts.add(Fact(Fact.Kind.ASTRONOMY, "hijri", "تاریخ قمری: " + hd))
            facts.add(Fact(Fact.Kind.SOURCED, "makarim", "روز " + Cal.fa(hijri.d) + " ماه قمری: «" + makarim.ar + "» — " + makarim.fa, Sources.MAKARIM_REF))
            if (hijri.d in Sources.TRAVEL_DAYS_BIHAR) facts.add(Fact(Fact.Kind.SOURCED, "bihar_travel", "«" + Sources.BIHAR_TRAVEL.ar.substringAfter(": ") + "»", Sources.BIHAR_TRAVEL.book + "، " + Sources.BIHAR_TRAVEL.ref))
            if (yearlyNahs) facts.add(Fact(Fact.Kind.SOURCED, "yearly_nahs", Cal.fa(hijri.d) + " " + hijri.monthName + " از روزهای نحس سال است: «لا يصلح ارتكاب شيء من الأعمال فيه سوى الخلوة والعبادة والصوم»", Sources.BIHAR_NAHS.book + "، " + Sources.BIHAR_NAHS.ref))
            facts.add(Fact(Fact.Kind.ASTRONOMY, "sun", "طلوع " + Cal.fa(hm(rs[0])) + " · غروب " + Cal.fa(hm(rs[1])) + " · " + pl.name))
            facts.add(Fact(Fact.Kind.ASTRONOMY, "moon_signs", "ماه: " + signs.joinToString("، سپس ") { "در " + signName(it.sign) + (if (it.to < m1) " تا " + Cal.fa(hm(it.to)) else "") }))
            scorpio?.let { facts.add(Fact(Fact.Kind.ASTRONOMY, "scorpio", "ماه در برج عقرب: از " + whenText(it.from) + " تا " + whenText(it.to)))
                facts.add(Fact(Fact.Kind.SOURCED, "kafi", "«" + Sources.KAFI.ar + "» (درباره‌ی سفر و ازدواج)", Sources.KAFI.book + "، " + Sources.KAFI.ref)) }
            voids.forEach { facts.add(Fact(Fact.Kind.ASTRONOMY, "void", "ماه بی‌نظر (خالی‌السیر، از آخرین نظر دقیق تا خروج از برج): از " + whenText(it.from) + " تا " + whenText(it.to))) }
            facts.add(Fact(Fact.Kind.ASTRONOMY, "phase", "ظهر: روشنی ماه " + Cal.fa(Math.round(illumNoon * 100)) + "٪، " + (if (waxingAtNoon) "رو به پر شدن" else "رو به کاستن") + "؛ ماه نو بعدی " + whenText(nextNew) + "، ماه کامل بعدی " + whenText(nextFull)))
            if (hoursToNewMoonAtNoon < 72) facts.add(Fact(Fact.Kind.SOURCED, "mohaq_text", "تا ماه نو " + Cal.fa(Math.round(hoursToNewMoonAtNoon)) + " ساعت مانده. متن: «" + Sources.BIHAR_MOHAQ.ar + "» (متن تعریف ساعتیِ محاق ندارد)", Sources.BIHAR_MOHAQ.book + "، " + Sources.BIHAR_MOHAQ.ref))
            if (mercuryRetro) facts.add(Fact(Fact.Kind.ASTRONOMY, "mercury_retro", "عطارد (تیر) برگشتی است"))
        }
        /** لحظه‌های این روز با شرط‌های میزبان / moments of this day under the host's filter */
        fun moments(filter: MomentFilter) = moments(jdn, pl, filter, hours)
    }
    fun day(jdn: Int, pl: Place) = Day(jdn, pl)

    /** بازه‌ی بعدی ماه در عقرب [ورود، خروج] / next Moon-in-Scorpio span */
    fun nextScorpio(jd: Double): DoubleArray { val a = Sky.solveLon(Sky::moonLon, 210.0, jd, 13.176, true); val b = Sky.solveLon(Sky::moonLon, 240.0, a + 0.01, 13.176, true); return doubleArrayOf(a, b) }
    /** دوره‌ی رجعت عطارد که jd در آن است / Mercury retrograde period containing jd */
    fun mercuryRetroSpan(jd: Double): DoubleArray? {
        if (!Sky.mercuryRetro(jd)) return null
        fun edge(dir: Int): Double { var t = jd; while (Sky.mercuryRetro(t + dir)) t += dir; var a = t; var b = t + dir
            repeat(20) { val m = (a + b) / 2; if (Sky.mercuryRetro(m)) a = m else b = m }; return (a + b) / 2 }
        return doubleArrayOf(edge(-1), edge(1))
    }

    /* ---------------------------------- «بهترین زمان برای…» ---------------------------------- */
    /** یک نتیجه: لحظه، تاریخ قمری، متن‌های له، و دلیل‌های آشکار / one result with its open reasons */
    class Hit(val moment: Moment, val hijri: Hijri, val namedForPurpose: List<PurposeNote>, val reasons: List<Fact>)
    /**
     * جست‌وجوی «بهترین زمان». قاعده‌ها همه آشکارند (سرِ فایل را ببینید). / Finder; all rules are stated in the header.
     * @param mohaqHours اگر داده شود: لحظه‌ای که کمتر از این تعداد ساعت به ماه نو مانده، برای سفر و ازدواج حذف می‌شود
     *        (تعریف محاق با میزبان؛ متن بحار تعریف ساعتی ندارد). null = اعمال نمی‌شود.
     */
    fun find(purpose: Purpose, startJdn: Int, days: Int, pl: Place, filter: MomentFilter, limit: Int = 10, mohaqHours: Double? = null,
             progress: (Int) -> Unit = {}, cancelled: () -> Boolean = { false }): List<Hit> {
        val all = ArrayList<Hit>()
        val tm = purpose == Purpose.TRAVEL || purpose == Purpose.MARRIAGE
        for (i in 0 until days) {
            if (cancelled()) break
            if (i % 3 == 0) progress(i * 100 / days)
            val jdn = startJdn + i; val h = hijri(jdn, pl)
            if (isYearlyNahs(h)) continue                                   // Bihar 59/54
            val notes = purposeNotes(purpose, h.d)
            if (notes.any { it.against }) continue                          // Makarim / Bihar text against this day for this purpose
            val extra: ((Double) -> Boolean)? = if (!tm) null else { t ->
                Sky.moonSign(t) != 7 && (mohaqHours == null || (Sky.nextPhase(t, 0.0) - t) * 24 >= mohaqHours) }
            val ms = moments(jdn, pl, filter, hours(jdn, pl), extra)
            if (ms.isEmpty()) continue
            val m = if (filter.ascMoonMaxDeg != null) ms.minByOrNull { it.ascMoonDist }!! else ms.minByOrNull { it.jd }!!
            val forNotes = notes.filter { !it.against }
            val md = makarim(h.d)
            val rs = ArrayList<Fact>()
            rs.add(Fact(Fact.Kind.SOURCED, "makarim", "روز " + Cal.fa(h.d) + " قمری، " + verdictShortFa(md.verdict) + ": «" + md.ar + "»", Sources.MAKARIM_REF))
            forNotes.forEach { rs.add(Fact(Fact.Kind.SOURCED, "named", it.textFa + " «" + it.arQuote + "»", it.sourceRef)) }
            if (tm) rs.add(Fact(Fact.Kind.SOURCED, "kafi", "ماه در عقرب نیست (روایت کافی درباره‌ی سفر و ازدواج)", Sources.KAFI.book + "، " + Sources.KAFI.ref))
            if (tm && mohaqHours != null) rs.add(Fact(Fact.Kind.SOURCED, "mohaq", "دست‌کم " + Cal.fa(mohaqHours) + " ساعت تا ماه نو (تعریف محاق از میزبان)", Sources.BIHAR_MOHAQ.book + "، " + Sources.BIHAR_MOHAQ.ref))
            rs.add(Fact(Fact.Kind.ASTRONOMY, "hour", "ساعت " + Cal.fa(m.hour.n) + " روز، ساعت " + PLANETS_PLAIN[m.hour.planet]))
            rs.add(Fact(Fact.Kind.ASTRONOMY, "moon", "ماه در " + signName(m.moonSign) + "، فاصله‌ی طالع تا ماه " + String.format(java.util.Locale.US, "%.2f", m.ascMoonDist) + "°، روشنی " + Cal.fa(Math.round(Sky.illum(m.jd) * 100)) + "٪"))
            all.add(Hit(m, h, forNotes, rs))
        }
        progress(100)
        return all.sortedWith(compareByDescending<Hit> { it.namedForPurpose.isNotEmpty() }.thenBy { it.moment.jd }).take(limit)
    }

    /** چند شهر نمونه (مختصات جغرافیایی) / sample places */
    val PLACES = listOf(Place("تبریز", 38.080, 46.292), Place("تهران", 35.689, 51.389), Place("مشهد", 36.297, 59.606),
        Place("اصفهان", 32.654, 51.668), Place("شیراز", 29.592, 52.584), Place("قم", 34.640, 50.876), Place("اردبیل", 38.249, 48.297), Place("ارومیه", 37.553, 45.076), Place("زنجان", 36.674, 48.485))
}

