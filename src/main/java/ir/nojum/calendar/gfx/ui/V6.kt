package ir.nojum.calendar.gfx.ui

import ir.nojum.calendar.cal.AsrRule
import ir.nojum.calendar.cal.HighLatRule
import ir.nojum.calendar.cal.Jalali
import ir.nojum.calendar.cal.PrayerMethod
import ir.nojum.calendar.cal.PrayerSettings
import kotlin.math.*

// =====================================================================================================================
//  v6 shared pieces of the ui module: date formats, prayer preferences, notification artwork,
//  host hooks (device calendar, backup). Pure Kotlin.
// =====================================================================================================================

object DateFmt {
    val FORMATS = listOf("۲۵ آبان ۱۴۰۵", "۱۴۰۵/۰۸/۲۵", "۱۴۰۵-۰۸-۲۵", "۲۵/۰۸/۱۴۰۵", "۲۵ آبان", "آبان ۲۵، ۱۴۰۵", "۱۴۰۵ آبان ۲۵", "۲۵ء۰۸ء۱۴۰۵")
    val WD_STYLES = listOf("کامل (شنبه)", "کوتاه (ش)", "بدون نام روز")
    val G_NAMES = listOf("ژانویه، فوریه، … ژوئیه، اوت (فرانسوی‌تبار، رسمی)", "ژانویه، فوریه، … جولای، آگوست (انگلیسی‌تبار)")
    private val G_FR = arrayOf("ژانویه", "فوریه", "مارس", "آوریل", "مه", "ژوئن", "ژوئیه", "اوت", "سپتامبر", "اکتبر", "نوامبر", "دسامبر")
    private val G_EN = arrayOf("ژانویه", "فوریه", "مارس", "آوریل", "می", "ژوئن", "جولای", "آگوست", "سپتامبر", "اکتبر", "نوامبر", "دسامبر")
    val WD_SHORT = arrayOf("ش", "ی", "د", "س", "چ", "پ", "ج")
    @JvmStatic var jFmt = 0; @JvmStatic var gFmt = 0; @JvmStatic var hFmt = 0; @JvmStatic var wd = 0; @JvmStatic var gNames = 0
    @JvmStatic var h12 = false
    /** v12.0.4 «نمایش ثانیه» › in-app clocks (sec.app). Off by default: no second hand / «:ss» and no per-second redraw need. */
    @JvmStatic var sec = false
    /** Digits in widgets & notifications: 0 = follow app, 1 Persian, 2 Latin. */
    @JvmStatic var widgetDigits = 0
    fun load(kv: KV) {
        jFmt = kv.int("fmt.j", 0); gFmt = kv.int("fmt.g", 0); hFmt = kv.int("fmt.h", 0); wd = kv.int("fmt.wd", 0); gNames = kv.int("fmt.gnames", 0)
        h12 = kv.bool("fmt.h12", false); sec = kv.bool("sec.app", false); widgetDigits = kv.int("fmt.wdigits", 0)
        val src = if (gNames == 1) G_EN else G_FR; for (i in 0 until 12) Fa.gMonths[i] = src[i]
    }
    fun weekday(i: Int) = when (wd) { 1 -> WD_SHORT[i]; 2 -> ""; else -> Fa.weekdays[i] }
    fun fmt(style: Int, y: Int, m: Int, d: Int, names: Array<String>): String = Fa.d(when (style) {
        1 -> "$y/${pad(m)}/${pad(d)}"; 2 -> "$y-${pad(m)}-${pad(d)}"; 3 -> "${pad(d)}/${pad(m)}/$y"; 4 -> "$d ${names[m - 1]}"
        5 -> "${names[m - 1]} $d، $y"; 6 -> "$y ${names[m - 1]} $d"; 7 -> "${pad(d)}.${pad(m)}.$y"; else -> "$d ${names[m - 1]} $y" })
    private fun pad(n: Int) = n.toString().padStart(2, '0')
    fun j(y: Int, m: Int, d: Int) = fmt(jFmt, y, m, d, Fa.months)
    fun g(y: Int, m: Int, d: Int) = fmt(gFmt, y, m, d, Fa.gMonths)
    fun h(y: Int, m: Int, d: Int) = fmt(hFmt, y, m, d, Fa.hMonths)
    /** «۵:۳۰ ب‌ظ» in 12 h mode, «۱۷:۳۰» otherwise. */
    fun time(h: Int, m: Int): String = if (!h12) Fa.time(h, m) else { val hh = if (h % 12 == 0) 12 else h % 12; Fa.d(hh) + ":" + Fa.two(m) + (if (h < 12) " ق‌ظ" else " ب‌ظ") }
    fun digits(s: String): String = when (widgetDigits) { 1 -> { val o = Fa.persian; Fa.persian = true; val r = Fa.norm(s); Fa.persian = o; r }; 2 -> { val o = Fa.persian; Fa.persian = false; val r = Fa.norm(s); Fa.persian = o; r }; else -> s }
}

/** Prayer preferences shared by the app, notifications and widgets (method, Asr school, Isha/shafaq angle, high latitude). */
object PrayerPrefs {
    val ASR = listOf("جعفری (شیعه)", "شافعی", "مالکی", "حنبلی", "حنفی")
    val ISHA = listOf("پیش‌فرض روش", "شفق احمر · ۱۴°", "۱۵°", "۱۶°", "شفق ابیض · ۱۷°", "۱۸°", "۱۲°")
    private val ISHA_DEG = doubleArrayOf(Double.NaN, 14.0, 15.0, 16.0, 17.0, 18.0, 12.0)
    val FAJR = listOf("پیش‌فرض روش", "۱۶°", "۱۷٫۷° (ژئوفیزیک)", "۱۸°", "۱۹٫۵°", "۱۵°")
    private val FAJR_DEG = doubleArrayOf(Double.NaN, 16.0, 17.7, 18.0, 19.5, 15.0)
    val HIGHLAT = listOf("زاویه‌ای (پیش‌فرض)", "نیمه‌ی شب", "یک‌هفتم شب", "بدون اصلاح")
    fun settings(kv: KV): PrayerSettings {
        val pm = PrayerMethod.values().let { it[kv.int("prayer.method", 0).coerceIn(0, it.size - 1)] }
        val asr = if (kv.int("prayer.asr", if (kv.bool("prayer.hanafi", false)) 4 else 0) == 4) AsrRule.HANAFI else AsrRule.STANDARD
        val hl = when (kv.int("prayer.highlat", 0)) { 1 -> HighLatRule.MIDDLE_OF_NIGHT; 2 -> HighLatRule.ONE_SEVENTH; 3 -> HighLatRule.NONE; else -> HighLatRule.ANGLE_BASED }
        val mid = when (kv.int("prayer.midnight", 0)) { 1 -> ir.nojum.calendar.cal.MidnightRule.MAGHRIB_FAJR; 2 -> ir.nojum.calendar.cal.MidnightRule.STANDARD; 3 -> ir.nojum.calendar.cal.MidnightRule.JAFARI; else -> null }
        return PrayerSettings(method = pm, asr = asr, highLat = hl, imsakMinutes = kv.int("prayer.imsak", 10), midnightRule = mid,
            rounding = if (kv.int("prayer.rounding", 0) == 1)   /* #133: default NEAREST = the official Institute tables and the prayer gate (was SAFE here only → 1-min Classic/Minimal split) */ ir.nojum.calendar.cal.PrayerRounding.SAFE else ir.nojum.calendar.cal.PrayerRounding.NEAREST,
            fajrAngle = FAJR_DEG.getOrElse(kv.int("prayer.fajrA", 0)) { Double.NaN }, ishaAngle = ISHA_DEG.getOrElse(kv.int("prayer.ishaA", 0)) { Double.NaN })
    }
}

/** Platform services the v6 pages need beyond [UiHost] (set by the Android host; null in the JVM preview). */
object V6Hooks {
    /** Device calendars (CalendarContract): events between two epoch ms → (start ms, title, calendar name, all-day). */
    @JvmStatic var deviceEvents: ((Long, Long) -> List<DevEvent>)? = null
    /** v12.4 (review C2-feat): device-calendar events of one local day, served from a cache; a miss (or an entry older than 5 min)
     *  is fetched on a worker and the UI redraws when it lands — the content-provider query never runs on the UI / draw thread. */
    private val devCache = java.util.concurrent.ConcurrentHashMap<Long, Pair<Long, List<DevEvent>>>()
    private val devPending = java.util.concurrent.ConcurrentHashMap.newKeySet<Long>()
    fun deviceEventsCached(from: Long, to: Long): List<DevEvent> {
        val f = deviceEvents ?: return emptyList()
        val c = devCache[from]; val now = System.currentTimeMillis()
        if ((c == null || now - c.first > 300_000L) && devPending.add(from)) Thread({
            try { val l = f(from, to); if (devCache.size > 400) devCache.clear(); devCache[from] = System.currentTimeMillis() to l } catch (_: Throwable) { devCache[from] = System.currentTimeMillis() to emptyList() }
            finally { devPending.remove(from); Ui.cacheGen++; Ui.frame(); Ui.poke?.invoke() } }, "devcal").apply { isDaemon = true; start() }
        return c?.second ?: emptyList()
    }
    /** true when READ_CALENDAR is granted. */
    @JvmStatic var calendarAllowed: (() -> Boolean)? = null
    /** Compass heading (deg) and device tilt (pitch, roll deg) from sensors; null when unavailable. */
    @JvmStatic var heading: (() -> Float?)? = null
    @JvmStatic var tilt: (() -> FloatArray?)? = null
    @JvmStatic var sensorsOn: ((Boolean) -> Unit)? = null
    /** Notification data provided by the feature module (events, qamar & sa'd/nahs rows, prayer columns, place init). */
    @JvmStatic var events: ((KV, Int) -> List<Pair<String, Int>>)? = null
    @JvmStatic var qamar: ((KV) -> List<Pair<String, Int>>)? = null
    @JvmStatic var prayers: ((KV) -> Pair<List<Pair<String, String>>, Int>)? = null
    @JvmStatic var prepare: ((Settings) -> Unit)? = null
    /** Next moment (epoch ms) the v6 notifications should be redrawn (next prayer / planetary hour). */
    @JvmStatic var nextChange: ((KV) -> Long)? = null
    class DevEvent(val start: Long, val end: Long, val title: String, val calendar: String, val allDay: Boolean, val color: Int)

    /** JSON backup of every preference (pure; the host writes / reads the file). */
    fun backup(kv: KV): String {
        val sb = StringBuilder("{\n  \"app\": \"nojum\", \"v\": 6,\n  \"prefs\": {")
        var first = true
        for (k in kv.keys().sorted()) { val v = kv.raw(k) ?: continue
            if (!first) sb.append(','); first = false
            sb.append("\n    \"").append(esc(k)).append("\": ")
            when (v) { is Boolean -> sb.append("{\"b\":").append(v).append('}'); is Int -> sb.append("{\"i\":").append(v).append('}'); is Long -> sb.append("{\"l\":").append(v).append('}')
                is Float -> sb.append("{\"f\":").append(v).append('}'); is Double -> sb.append("{\"f\":").append(v).append('}'); else -> sb.append("{\"s\":\"").append(esc(v.toString())).append("\"}") } }
        sb.append("\n  }\n}\n"); return sb.toString()
    }
    private fun esc(s: String) = s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\t", "\\t")
    /** Restores a [backup]; returns the number of keys restored. */
    @Suppress("UNCHECKED_CAST")
    fun restore(kv: KV, json: String): Int {
        val root = ir.nojum.calendar.conv.Json.parse(json) as? Map<String, Any?> ?: return 0
        val prefs = root["prefs"] as? Map<String, Any?> ?: return 0
        var n = 0
        for ((k, v) in prefs) { val m = v as? Map<String, Any?> ?: continue
            when { "b" in m -> kv.put(k, m["b"] as Boolean); "i" in m -> kv.put(k, (m["i"] as Number).toInt()); "l" in m -> kv.put(k, (m["l"] as Number).toLong())
                "f" in m -> kv.put(k, (m["f"] as Number).toFloat()); "s" in m -> kv.put(k, m["s"].toString()); else -> continue }
            n++ }
        return n
    }
    /** Clears every preference except the place and personal data (notes, events, accounting…) unless [all]. */
    fun reset(kv: KV, all: Boolean) {
        val keep = listOf("place.", "personal", "notes", "acc.", "inst.", "shift.", "tt.", "pcal.", "cd.", "p2.")
        for (k in kv.keys()) if (all || keep.none { k.startsWith(it) }) kv.put(k, null)
    }
}

/**
 * v6 notification artwork. Every notification is drawn by the app's own toolkit into a bitmap so columns, separators
 * and the chosen font line up exactly (system text cannot align «│» columns). Styles imitate the system shades.
 */
object NotifArt6 {
    /** v8: brand-inspired shade styles (shapes/colours imitate each system's notification card; marks are simple original glyphs, not logo files). */
    val STYLES = listOf("سامسونگ One UI", "شیائومی HyperOS", "پیکسل (Material You)", "شیشه‌ای نجومی", "مینیمال شفاف", "کلاسیک تیره",
        "وان‌پلاس OxygenOS", "اوپو ColorOS", "ویوو OriginOS", "هوآوی HarmonyOS", "آنر MagicOS", "ریلمی realme UI", "ناتینگ Nothing OS", "موتورولا", "سبک iOS", "گرادیان شفق")
    val BRAND_MARK = listOf("One UI", "HyperOS", "Pixel", "نجوم", "", "", "OxygenOS", "ColorOS", "OriginOS", "HarmonyOS", "MagicOS", "realme UI", "NOTHING", "moto", "iOS", "")
    /** Set by the Android layer: true when the system (and so the notification shade) is in dark mode. */
    @JvmField var sysNight: () -> Boolean = { true }
    /** n6.dark: 0 light, 1 dark, 2 follow the phone (default, v8). */
    fun darkOf(mode: Int) = when (mode) { 0 -> false; 1 -> true; else -> sysNight() }
    class St(val style: Int, val align: Int /*0 right 1 centre 2 left*/, val size: Float, val accent: Int, val dark: Boolean, val holiday: Boolean = false, val mark: Boolean = false)
    val SIZES = listOf("خیلی کوچک", "کوچک", "معمولی", "بزرگ", "خیلی بزرگ", "درشت")
    /** notif.size: legacy 0..3 (small, normal, large, x-large) kept; v8 adds 4 (xx-large) and 5 (huge). */
    fun sizeOf(i: Int) = when (i) { 0 -> .9f; 2 -> 1.12f; 3 -> 1.25f; 4 -> 1.38f; 5 -> 1.5f; 6 -> .8f; else -> 1f }
    private fun alwaysDark(s: St) = s.style == 3 || s.style == 5 || s.style == 15
    fun fg(s: St) = if (s.dark || alwaysDark(s)) 0xFFF6F3FF.toInt() else 0xFF1B1726.toInt()
    fun fg2(s: St) = if (s.dark || alwaysDark(s)) 0xD0E9E4F7.toInt() else 0xCC2A2438.toInt()
    /** Brand accent used for the small mark and highlights when the style has its own colour. */
    fun brandColor(s: St): Int = when (s.style) { 0 -> 0xFF3E91FF.toInt(); 1 -> 0xFFFF6900.toInt(); 6 -> 0xFFEB0029.toInt(); 7 -> 0xFF2AA866.toInt(); 8 -> 0xFF415FFF.toInt()
        9 -> 0xFFCF0A2C.toInt(); 10 -> 0xFF00A3E0.toInt(); 11 -> 0xFFFFC915.toInt(); 12 -> 0xFFD71921.toInt(); 13 -> 0xFF5C92FA.toInt(); 14 -> 0xFF0A84FF.toInt(); else -> s.accent }
    fun radius(s: St) = when (s.style) { 0 -> 26f; 1 -> 26f; 2 -> 24f; 3 -> 24f; 4 -> 0f; 5 -> 14f; 6 -> 20f; 7 -> 22f; 8 -> 28f; 9 -> 24f; 10 -> 24f; 11 -> 18f; 12 -> 20f; 13 -> 18f; else -> 22f }
    fun bg(g: G2, w: Float, h: Float, s: St) {
        val r = radius(s); val d = s.dark
        when (s.style) {
            0 -> g.rrect(0f, 0f, w, h, r, if (d) 0xFF242424.toInt() else 0xFFFCFCFC.toInt())    // One UI: plain, opaque, large radius, no accent bar
            1 -> g.gradRRect(0f, 0f, w, h, r, 0f, 0f, w, h, if (d) intArrayOf(0xFF26282E.toInt(), 0xFF1A1B20.toInt()) else intArrayOf(0xFFFFFFFF.toInt(), 0xFFF1F3F7.toInt()))
            2 -> g.rrect(0f, 0f, w, h, r, C.mix(if (d) 0xFF1E1B26.toInt() else 0xFFF3EEFA.toInt(), s.accent, .12f))
            3 -> { g.gradRRect(0f, 0f, w, h, r, 0f, 0f, w, h, intArrayOf(0xFF1A1236.toInt(), 0xFF0B0A1C.toInt(), 0xFF0F1A33.toInt()))
                g.radial(w * .85f, 0f, w * .5f, intArrayOf(C.a(s.accent, .25f), C.a(s.accent, 0f))); g.strokeRRect(.5f, .5f, w - 1, h - 1, r, 1f, C.a(s.accent, .4f)) }
            4 -> {}
            5 -> g.rrect(0f, 0f, w, h, r, 0xFF0E0E12.toInt())
            6 -> { g.rrect(0f, 0f, w, h, r, if (d) 0xFF1C1C1E.toInt() else 0xFFFFFFFF.toInt()); g.rrect(w - 4f, 14f, 3f, h - 28f, 1.5f, brandColor(s)) }
            7 -> g.gradRRect(0f, 0f, w, h, r, 0f, 0f, 0f, h, if (d) intArrayOf(0xFF22262A.toInt(), 0xFF1B1E21.toInt()) else intArrayOf(0xFFFFFFFF.toInt(), 0xFFF2F6F4.toInt()))
            8 -> { g.gradRRect(0f, 0f, w, h, r, 0f, 0f, w, h, if (d) intArrayOf(0xFF20223A.toInt(), 0xFF181A28.toInt()) else intArrayOf(0xFFF7F8FF.toInt(), 0xFFEDEFFD.toInt())) }
            9 -> { g.rrect(0f, 0f, w, h, r, if (d) 0xEE202022.toInt() else 0xF2F7F7F9.toInt()); g.strokeRRect(.5f, .5f, w - 1, h - 1, r, .8f, if (d) 0x22FFFFFF else 0x14000000) }
            10 -> g.gradRRect(0f, 0f, w, h, r, 0f, 0f, w, 0f, if (d) intArrayOf(0xFF1E2228.toInt(), 0xFF22262E.toInt()) else intArrayOf(0xFFFFFFFF.toInt(), 0xFFF0F6FA.toInt()))
            11 -> { g.rrect(0f, 0f, w, h, r, if (d) 0xFF1D1D1D.toInt() else 0xFFFFFFFF.toInt()); g.rrect(0f, 0f, w, 3f, 1.5f, brandColor(s)) }
            12 -> { g.rrect(0f, 0f, w, h, r, if (d) 0xFF000000.toInt() else 0xFFF2F2F2.toInt())   // Nothing: monochrome + dot-matrix texture
                val dc = if (d) 0x16FFFFFF else 0x14000000; var yy = 6f; while (yy < h - 4f) { var xx = 6f; while (xx < w - 4f) { g.circle(xx, yy, .9f, dc); xx += 7f }; yy += 7f }
                g.circle(w - 12f, 12f, 3f, brandColor(s)) }
            13 -> g.gradRRect(0f, 0f, w, h, r, 0f, 0f, w, h, if (d) intArrayOf(0xFF1B2030.toInt(), 0xFF141824.toInt()) else intArrayOf(0xFFF6F8FF.toInt(), 0xFFFFFFFF.toInt()))
            15 -> { g.gradRRect(0f, 0f, w, h, r, 0f, 0f, w, h, intArrayOf(C.mix(s.accent, 0xFF000000.toInt(), .3f), 0xFF1B1446.toInt(), 0xFF0D3B4A.toInt()))
                g.radial(w * .15f, 0f, w * .6f, intArrayOf(0x3350FFC8, 0x0050FFC8)); g.radial(w * .9f, h, w * .5f, intArrayOf(C.a(s.accent, .3f), C.a(s.accent, 0f))) }
            else -> g.rrect(0f, 0f, w, h, r, if (d) 0xE62C2C2E.toInt() else 0xEBF2F2F7.toInt())
        }
        if (s.mark) mark(g, w, h, s)
    }
    /** Small original brand glyph + name in the top-left corner (no copied logo artwork). */
    fun mark(g: G2, w: Float, h: Float, s: St) {
        val name = BRAND_MARK.getOrElse(s.style) { "" }; if (name.isEmpty()) return
        val c = brandColor(s); val x = 10f; val y = h - 15f
        when (s.style) {
            12 -> { for (i in 0 until 3) for (j in 0 until 3) if ((i + j) % 2 == 0) g.circle(x + 2f + i * 3.4f, y + 2f + j * 3.4f, 1.1f, fg(s)) }
            0 -> { g.circle(x + 5f, y + 5f, 4.6f, C.a(c, .25f)); g.circle(x + 5f, y + 5f, 2.4f, c) }
            1, 6, 11 -> g.rrect(x, y, 10f, 10f, 3f, c)
            9, 10 -> { g.circle(x + 5f, y + 5f, 4.8f, c); g.circle(x + 5f, y + 5f, 2.4f, if (s.dark) 0xFF202022.toInt() else -1) }
            else -> g.circle(x + 5f, y + 5f, 4.5f, c)
        }
        g.text(name, x + 14f, y + 5f, 8.5f, C.a(fg2(s), .9f), -1, 1)
    }
    private fun ax(w: Float, s: St, pad: Float = 14f) = when (s.align) { 1 -> w / 2; 2 -> pad; else -> w - pad }
    private fun al(s: St) = when (s.align) { 1 -> 0; 2 -> -1; else -> 1 }

    /** Date notification: big day number badge + main date + other calendars + one detail line. */
    fun date(g: G2, w: Float, h: Float, s: St, day: String, title: String, line2: String, line3: String, extra: List<String> = emptyList()) {
        bg(g, w, h, s); val k = s.size
        val badge = 40f * k; val bx = if (s.align == 2) w - badge - 12f else 12f
        val dateCol = if (s.holiday) 0xFFE53935.toInt() else s.accent
        g.rrect(bx, 10f, badge, badge, badge * .3f, C.a(dateCol, .16f)); g.strokeRRect(bx + .5f, 10.5f, badge - 1, badge - 1, badge * .3f, 1.2f, C.a(dateCol, .6f))
        g.text(day, bx + badge / 2, 10f + badge / 2, 21f * k, dateCol, 0, 2)
        val l = if (s.align == 2) 14f else bx + badge + 10f; val r = if (s.align == 2) bx - 10f else w - 14f
        val x = when (s.align) { 1 -> (l + r) / 2; 2 -> l; else -> r }
        g.setFit(l, r)
        g.text(title, x, 21f * k, 15.5f * k, if (s.holiday) 0xFFE53935.toInt() else fg(s), al(s), 2)
        if (line2.isNotEmpty()) g.text(line2, x, 43f * k, 12.5f * k, fg2(s), al(s), 0)
        var y = 10f + badge + 16f * k
        if (line3.isNotEmpty()) { g.setFit(14f, w - 14f); g.text(line3, ax(w, s), y, 12f * k, fg2(s), al(s), 0); y += 20f * k }
        for (e in extra) { g.setFit(14f, w - 14f); g.text(e, ax(w, s), y, 12f * k, fg2(s), al(s), 0); y += 20f * k }
    }
    fun dateHeight(k: Float, lines: Int) = 10f + 40f * k + 8f + lines * 20f * k + 6f

    /** Prayer times as exactly aligned columns separated by «│»: names on top, times below, next prayer highlighted. */
    fun prayers(g: G2, w: Float, h: Float, s: St, cols: List<Pair<String, String>>, next: Int, header: String) {
        bg(g, w, h, s); val k = s.size
        var top = 6f
        if (header.isNotEmpty()) { g.setFit(14f, w - 14f); g.text(header, ax(w, s), 16f * k, 12f * k, fg2(s), al(s), 1); top = 28f * k }
        // v8: never squeeze more than 5 columns into one row (names were ellipsized) → wrap to a second row
        val perRow = if (cols.size > 5) (cols.size + 1) / 2 else cols.size.coerceAtLeast(1)
        val rows = (cols.size + perRow - 1) / perRow
        val rh = (h - top - 4f) / rows.coerceAtLeast(1)
        val pad = 10f; val cw = (w - pad * 2) / perRow
        for ((i, c) in cols.withIndex()) {
            val r = i / perRow; val ci = i % perRow; val y0 = top + r * rh
            val cx = w - pad - cw * ci - cw / 2      // RTL: first column on the right
            val hot = i == next
            if (hot) g.rrect(cx - cw / 2 + 3f, y0 + 2f, cw - 6f, rh - 4f, 12f, C.a(s.accent, .2f))
            g.setFit(cx - cw / 2 + 2f, cx + cw / 2 - 2f)
            g.text(c.first, cx, y0 + rh * .32f, 11.5f * k, if (hot) s.accent else fg2(s), 0, if (hot) 2 else 0)
            g.text(c.second, cx, y0 + rh * .7f, 15f * k, if (hot) s.accent else fg(s), 0, 2)
            if (ci > 0) { val sx = cx + cw / 2; g.line(sx, y0 + rh * .14f, sx, y0 + rh * .86f, 1.2f, C.a(fg2(s), .5f), true) }
        }
    }
    fun prayerHeight(k: Float, n: Int, header: Boolean) = (if (header) 28f * k else 6f) + (if (n > 5) 2 else 1) * 50f * k + 6f

    /** Short list notification (events / qamar & sa'd-nahs): title + rows with colour dots. */
    fun list(g: G2, w: Float, h: Float, s: St, title: String, rows: List<Pair<String, Int>>, icon: String = "star") {
        bg(g, w, h, s); val k = s.size
        g.setFit(14f, w - 14f)
        val ix = if (s.align == 2) 22f else w - 22f
        Icons.draw(g, icon, ix, 19f * k, 16f * k, s.accent, 1.8f)
        val tx = when (s.align) { 1 -> w / 2; 2 -> 40f; else -> w - 40f }
        g.text(title, tx, 19f * k, 14.5f * k, fg(s), al(s), 2)
        var y = 44f * k
        for ((t0, c) in rows) {
            // #69: long lines («امروز: ممتزج · روز نحس …») ellipsize inside the card padding instead of spilling past both edges
            val t = ell6(g, t0, if (s.align == 1) w - 52f else w - 46f, 12.5f * k)
            val dx = when (s.align) { 1 -> w / 2 + g.textWidth(t, 12.5f * k) / 2 + 9f; 2 -> 18f; else -> w - 18f }
            g.circle(dx, y, 3.2f, if (c == 0) s.accent else c)
            val x = when (s.align) { 1 -> w / 2; 2 -> 28f; else -> w - 28f }
            g.setFit(14f, w - 14f); g.text(t, x, y, 12.5f * k, fg(s), al(s), 0); y += 21f * k
        }
    }
    fun listHeight(k: Float, rows: Int) = 32f * k + rows * 21f * k + 8f
}

/** #69: real ellipsis (trims words, then characters) so a line never leaves its card. */
internal fun ell6(g: G2, s: String, maxW: Float, size: Float): String {
    if (maxW <= 0f || g.textWidth(s, size) <= maxW) return s
    var t = s
    while (t.length > 1 && g.textWidth("$t…", size) > maxW) { val sp = t.lastIndexOf(' '); t = if (sp > t.length / 2) t.substring(0, sp) else t.substring(0, t.length - 1) }
    return t.trimEnd(' ', '·', '،') + "…"
}
