package ir.nojum.calendar.gfx.ui.feat9

import ir.nojum.calendar.astro.*
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.feat.*
import kotlin.math.*

/**
 * v12.1 shared pieces:
 *  - [tag]: the three-way category badge + method/source/accuracy line required on every item (A21, G303, G304, A35, M17, R34).
 *  - global settings read by every v12.1 page (traditional rulings on/off G120/G029, refraction G140/G141, Bortle, night-red G214/G278).
 *  - [install]: registers every v12.1 page and the «نجوم ۱۲.۱» hub.
 */
object V121 {
    enum class Kind(val fa: String, val color: () -> Int) {
        COMPUTED("محاسبه‌ی علمی", { if (Theme.isLight) 0xFF1E6FD9.toInt() else 0xFF7FB2FF.toInt() }),
        FORECAST("پیش‌بینی وابسته به هوا یا رصد", { if (Theme.isLight) 0xFFB26A00.toInt() else 0xFFFFC145.toInt() }),
        ONLINE("داده‌ی آنلاین", { if (Theme.isLight) 0xFF6A3FC0.toInt() else 0xFFC3A6FF.toInt() }),
        REFERENCE("داده‌ی مرجع (کاتالوگ)", { if (Theme.isLight) 0xFF1E8A6E.toInt() else 0xFF66E0BD.toInt() }),
        TRADITIONAL("باور سنتی — نه پیش‌بینی علمی", { Theme.RED }),
    }
    const val VERSION = "12.1.0"
    var kv: KV? = null
    fun s(): KV = kv ?: MemKV().also { kv = it }
    val showTrad get() = s().bool("trad.show", true)
    val refraction get() = s().int("refr.model", 1) // 0 none, 1 standard (Bennett/Saemundsson, 1010 hPa 10°C), 2 custom P/T
    val pressure get() = if (refraction == 2) s().float("refr.p", 1010f).toDouble() else 1010.0
    val temperature get() = if (refraction == 2) s().float("refr.t", 10f).toDouble() else 10.0
    val bortle get() = s().int("sky.bortle", 6)

    /** Category badge + method line. */
    fun tag(kind: Kind, method: String, source: String = "", accuracy: String = "", extra: String = ""): Node {
        val t = buildString {
            // 13.2.3: no file / class / library names and no addresses in the text; each part on its own line; readable contrast
            val m0 = UiText.clean(method); val s0 = UiText.clean(source); val a0 = UiText.clean(accuracy); val e0 = UiText.clean(extra)
            if (m0.isNotEmpty()) append("روش: ").append(m0)
            if (s0.isNotEmpty()) { if (isNotEmpty()) append('\n'); append("منبع: ").append(s0) }
            if (a0.isNotEmpty()) { if (isNotEmpty()) append('\n'); append("دقت: ").append(a0) }
            if (e0.isNotEmpty()) { if (isNotEmpty()) append('\n'); append(e0) }
        }
        return Column(arrayListOf(Badge(kind), Label(t, 11.5f, M3.c.onSurfaceVariant, 0, 1, 1.55f)), gap = 4f)
    }
    class Badge(val kind: Kind) : Node() {
        override fun measure(width: Float): Float { w = width; h = 20f; return h }
        override fun draw(g: G2) {
            val c = kind.color(); val tw = g.textWidth(kind.fa, 10.5f, 1) + 18f
            g.rrect(w - tw, 0f, tw, h, 10f, C.a(c, .16f)); g.circle(w - 8f, h / 2, 3f, c)
            g.text(kind.fa, w - 14f, h / 2 + 3.8f, 10.5f, c, 1, 1)
        }
    }
    /** Traditional content gate: when «نمایش احکام سنتی» is off, returns a one-line notice instead of [body]. */
    fun trad(body: () -> List<Node>): List<Node> = if (showTrad) body() else listOf(FW.card(FW.note("نمایش احکام سنتی در «تنظیمات ۱۲.۱» خاموش است؛ این بخش پنهان شد.", 1)))

    fun obs(): Observer { val c = PlaceStore.current; return Observer(c.lat, c.lon, c.elev) }
    fun deg(x: Double, d: Int = 2) = FT.num(x, d) + "°"
    fun km(x: Double) = FT.group(x.roundToLong()) + " کیلومتر"
    fun dt(ms: Long) = Pages1207.dateTime(ms)
    fun dts(ms: Long) = "${FT.jShort(FT.jdnOf(ms))} · ${FT.hms(ms)}"
    fun lat(x: Double) = (if (x >= 0) "شمالی " else "جنوبی ") + FT.num(abs(x), 2) + "°"
    fun lon(x: Double) = (if (x >= 0) "شرقی " else "غربی ") + FT.num(abs(x), 2) + "°"
    fun ltr(s: String) = "\u2066" + s + "\u2069"
    fun refrNote() = when (refraction) { 0 -> "بدون شکست نور (ارتفاع هندسی)"; 2 -> "شکست نور با فشار ${FT.num(pressure, 0)} hPa و دمای ${FT.num(temperature, 0)}°C"; else -> "شکست نور استاندارد (۱۰۱۰ hPa، ۱۰°C)" }
    fun horizontal(b: Body, ms: Long, o: Observer): Horizontal {
        val h = RiseSet.horizontal(b, ms.toDouble(), o, false)
        return if (refraction == 0 || h.altitudeDeg < -2) h else Horizontal(h.azimuthDeg, h.altitudeDeg + EarthFrame.refractionDeg(h.altitudeDeg, pressure, temperature))
    }

    val PAGES = ArrayList<Triple<String, String, String>>()
    private fun reg(id: String, title: String, sub: String, icon: String, p: FPage) { PAGES += Triple(id, title, sub); Index9.reg(Index9.F(id, title, sub, icon) { p.page(it) }) }
    fun install() {
        reg("v121-today", "امروز نجومی", "منزل، گره‌ها، سیارات، امشب، شهاب‌ها، رصد", "star", Today121)
        reg("v121-events", "تقویم رویدادهای نجومی", "ماهانه با فیلتر دسته‌ها و درجه‌ی اطمینان", "calendar", EventsCal121)
        reg("v121-sentinel", "رصدبان رویدادهای نادر", "اختفا، گرفت، مقارنه‌ی نزدیک، بارش پرشدت", "bell", Sentinel121)
        reg("v121-crescent", "رؤیت هلال", "یالوپ و عوده، پارامترها، شهرها، نقشه", "moon", Crescent121)
        reg("v121-moon", "ماه با جزئیات", "گره‌ها، حضیض و اوج، لیبراسیون، مختصات، دو تاریخ", "moon", MoonDetail121)
        reg("v121-planets", "سیارات یک‌به‌یک", "مختصات، فاز، کشیدگی، قمرها و حلقه‌ها", "planet", Planets121Page)
        reg("v121-minor", "کوتوله‌ها و اجرام فرانپتونی", "سرس، وستا، اریس، سدنا و دیگران", "planet", Minor121)
        reg("v121-lagrange", "نقاط لاگرانژ", "خورشید-زمین و زمین-ماه", "planet", Lagrange121)
        reg("v121-mansions", "منازل ماه (کامل)", "ستاره‌ی شاخص، روش مرزبندی، ورود و خروج", "moon", Mansions121Page)
        reg("v121-scorpio", "قمر در عقرب: چهار روش", "جدول اختلاف، آرشیو سال‌ها، ثانیه", "moon", Scorpio121)
        reg("v121-meteors", "بارش‌های شهابی (محاسباتی)", "فهرست IMO، رادیان، ماه، نرخ قابل دید", "star", Meteors121Page)
        reg("v121-eclipse-map", "مسیر سایه‌ی کسوف", "خط مرکزی روی نقشه‌ی زمین", "sun", EclipseMap121)
        reg("v121-catalog", "ستارگان و اجرام عمقی", "جست‌وجو، فاصله، طیف، مسیه و NGC", "star", Catalog121)
        reg("v121-iss", "گذر ایستگاه فضایی و ماهواره‌ها", "TLE و SGP4", "eye", Iss121)
        reg("v121-observe", "کیفیت رصد امشب", "ابر سه لایه، seeing، آلودگی نوری، امتیاز", "eye", Observe121)
        reg("v121-planner", "برنامه‌ریز رصد", "بهترین زمان هر جرم امشب", "clock", Planner121)
        reg("v121-spaceweather", "آب‌وهوای فضایی", "شاخص Kp، باد خورشیدی (NOAA، آنلاین)", "sun", SpaceWeather121)
        reg("v121-time", "مقیاس‌های زمان", "UTC، TAI، TT، UT1، TDB، GPS، JD/MJD", "clock", TimeScales121)
        reg("v121-coords", "مبدل مختصات", "استوایی، دایرةالبروجی، کهکشانی، افقی", "compass", Coords121Page)
        reg("v121-calc", "ماشین‌حساب‌های رصدی", "فاصله‌ی زاویه‌ای، قدر، چشمی، آسمان تاریک", "convert", Calc121)
        reg("v121-log", "دفترچه‌ی رصد", "ثبت مشاهده، تجهیزات، شرایط", "book", ObsLog121)
        reg("v121-compare", "مقایسه با مرجع", "این برنامه در برابر JPL Horizons", "book", Compare121)
        reg("v121-ask", "پرسش نجومی (آفلاین)", "پاسخ از محاسبه‌ی همین برنامه با منبع", "abjad", Ask121)
        Index9.reg(Index9.F("occextra-filter", "مناسبت‌های تکمیلی در تقویم", "دسته‌ها روشن/خاموش", "calendar") { ExtraOccFilter121.page(it) })   // v12.3 #135
        ir.nojum.calendar.gfx.data.ExtraOccasions.source = { ExtraOccMain.of(it) }
        reg("v121-occextra", "مناسبت‌های تکمیلی", "۲۲ هزار مناسبت با منبع، روزی در تاریخ، اعمال", "calendar", ExtraOcc121)
        reg("v121-conception", "از اقدام تا تولد", "تاریخ احتمالی زایمان و عکس آن", "calendar", Conception121)
        reg("v121-settings", "تنظیمات ۱۲.۱", "احکام سنتی، شب قرمز، کنتراست، شکست نور، صفحه‌ی شروع", "sensor", Settings121)
        Index9.reg(Index9.F("saad122", "سعد و نحس", "", "book") { Saad122.page(it) })   // v12.2
        Index9.reg(Index9.F("hub-121", "نجوم علمی و ابزارهای ۱۲.۱", "${Fa.d(PAGES.size)} صفحه‌ی تازه", "planet") { Hub121.page(it) })
    }
    object Hub121 : P121() {
        override fun content(app: NojumApp): List<Node> {
            val out = ArrayList<Node>()
            out += FW.hero("هر عدد با روش، منبع و دقت", "احکام سنتی جدا، برچسب‌دار و قابل خاموش · محاسبه‌ها آفلاین", "planet", Theme.accent)   // #133: no repeat of the page title
            for ((id, t, sub) in PAGES) if (id !in ToolsScreen.placed) out += GlassCard(ListItem(t, sub, "star", Theme.accent, chevron = true) { app.openFeature(id) }, pad = 8f)
            return out
        }
    }
}

/** Base for every v12.1 page: binds the settings store and the current place before the first build. */
abstract class P121 : FPage() {
    final override fun onOpen(app: NojumApp) { V121.kv = app.s.kv; PlaceStore.init(app.s); opened(app) }
    open fun opened(app: NojumApp) {}
}
