package ir.nojum.calendar.gfx.ui

import ir.nojum.calendar.core.AppTime
import ir.nojum.calendar.core.IranZone
import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.cal.Hijri
import ir.nojum.calendar.cal.HijriMode
import ir.nojum.calendar.cal.Jalali
import ir.nojum.calendar.gfx.data.Occasion
import ir.nojum.calendar.gfx.data.ExtraOccasions
import ir.nojum.calendar.gfx.data.Providers
import ir.nojum.calendar.gfx.data.TodayInfo
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.min

/** Day data cache: TodayInfo for any local day, computed off the UI thread. */
object DayCache {
    private val m = ConcurrentHashMap<Int, TodayInfo>()
    private val pending = ConcurrentHashMap.newKeySet<String>()
    @Volatile var key = ""
    fun zone(s: Settings): java.time.ZoneId = WLegacy.zone(s)
    fun noonMs(s: Settings, jdn: Int): Long { val g = CalMath.jdnToGregorian(jdn); return java.time.LocalDate.of(g[0], g[1], g[2]).atTime(12, 0).atZone(zone(s)).toInstant().toEpochMilli() }
    /** A place in Iran: country IR, or zone Asia/Tehran with no other zone override; no place yet = the default place, Tehran. */
    fun inIran(s: Settings): Boolean { val ov = s.kv.str("tz.override", ""); if (ov.isNotEmpty() && ov != IranZone.ID) return false
        val tz = s.kv.str("place.tz", ""); val cc = s.kv.str("place.cc", "")
        return tz == IranZone.ID || ov == IranZone.ID || (cc == "IR" && (tz.isEmpty() || tz == IranZone.ID)) || (tz.isEmpty() && cc.isEmpty()) }
    /** «Today» in the place's zone. A place in Iran uses core IranZone (Iran Standard Time, fixed +03:30 since 2022-09-22 even on
     *  phones with stale tz data, which would roll the day over an hour early in summer); others go through AppTime with the
     *  place's zone (an empty place zone no longer falls back to the DEVICE zone for Iran). */
    fun todayJdn(s: Settings, now: Long): Int = if (inIran(s)) IranZone.localJdn(now) else AppTime.localJdn(now, WLegacy.zone(s))
    /** Cached day info, or null while it is computed on a worker thread (the UI redraws when it lands). */
    fun get(s: Settings, jdn: Int): TodayInfo? {
        // review N-M7: the key covers every input of the day data (place, zone, all prayer preferences, hijri method)
        val k = key(s)
        if (k != key) { key = k; m.clear() }
        m[jdn]?.let { return it }
        return request(s, k, jdn)
    }
    /** perf: the key string (place, zone, prayer settings, Hijri method…) was rebuilt for every call — several per drawn frame from the
     *  home tiles. It is now built at most once per frame (Ui.now) per Settings object; a settings change shows up on the next frame. */
    @Volatile private var keyAt = -1L; @Volatile private var keyFor: Settings? = null; @Volatile private var keyMemo = ""; @Volatile private var keyGen = -1
    private fun key(s: Settings): String {
        val now = Ui.now
        // reused only within the same drawn frame, with no touch (= possible settings change) and no cache bump since it was built
        if (now != 0L && now == keyAt && keyFor === s && Ui.lastTouch < now && keyGen == Ui.cacheGen) return keyMemo
        val k = keyRaw(s); keyMemo = k; keyFor = s; keyAt = now; keyGen = Ui.cacheGen; return k
    }
    private fun keyRaw(s: Settings): String = "${s.lat},${s.lon},${zone(s).id},${s.kv.int("prayer.method", 0)},${ir.nojum.calendar.gfx.data.Real.prayerSettings.hashCode()},${s.kv.float("place.elev", 0f)},${s.hijriMethod},${ir.nojum.calendar.gfx.data.Terms.on},${ir.nojum.calendar.cal.Hijri.userAdjustDays}"
    private fun request(s: Settings, k: String, jdn: Int): TodayInfo? {
        // review 1-M4/2-M4: inputs captured with the key; a worker started for an older key never writes into the new cache;
        // a bounded pool instead of one thread per day
        val pk = "$k#$jdn"
        if (pending.add(pk)) { val lat = s.lat.toDouble(); val lon = s.lon.toDouble(); val z = zone(s).id; val ms = noonMs(s, jdn)
            exec.execute {
                try { val r = Providers.today.today(ms, lat, lon, z); if (key == k) m[jdn] = r } catch (_: Throwable) {}
                finally { pending.remove(pk); Ui.dataChanged() } } }
        return null
    }
    private val exec = java.util.concurrent.Executors.newFixedThreadPool(2) { r -> Thread(r, "day").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 1 } }
    fun now(s: Settings, jdn: Int): TodayInfo? = m[jdn]
}

/** Calendar maths for the triple calendar (Shamsi / Qamari / Miladi), all keyed by JDN. */
object Tri {
    fun hmode(s: Settings) = when (s.hijriMethod) { 1 -> HijriMode.UMM_AL_QURA; 2 -> HijriMode.TABULAR; 3 -> HijriMode.ASTRONOMICAL; else -> HijriMode.IRAN }
    /** (year, month, day) of [jdn] in calendar [c] (0 shamsi, 1 qamari, 2 miladi). */
    fun ymd(s: Settings, c: Int, jdn: Int): IntArray = when (c) {
        0 -> Jalali.fromJdn(jdn).let { intArrayOf(it.year, it.month, it.day) }
        1 -> try { Hijri.fromJdn(jdn, hmode(s)).let { intArrayOf(it.year, it.month, it.day) } } catch (_: Throwable) { Hijri.fromJdn(jdn, HijriMode.TABULAR).let { intArrayOf(it.year, it.month, it.day) } }
        else -> CalMath.jdnToGregorian(jdn)
    }
    fun monthStart(s: Settings, c: Int, y: Int, m: Int): Int = when (c) {
        0 -> Jalali.toJdn(y, m, 1)
        1 -> try { Hijri.monthStart(y, m, hmode(s)) } catch (_: Throwable) { Hijri.monthStart(y, m, HijriMode.TABULAR) }
        else -> CalMath.gregorianToJdn(y, m, 1)
    }
    fun monthLen(s: Settings, c: Int, y: Int, m: Int): Int = when (c) {
        0 -> Jalali.monthLength(y, m)
        1 -> try { Hijri.monthLength(y, m, hmode(s)) } catch (_: Throwable) { Hijri.monthLength(y, m, HijriMode.TABULAR) }
        else -> CalMath.gregorianMonthLength(y, m)
    }
    fun monthName(c: Int, m: Int) = when (c) { 0 -> Fa.months[m - 1]; 1 -> Fa.hMonths[m - 1]; else -> Fa.gMonths[m - 1] }
    val calName = listOf("شمسی", "قمری", "میلادی")
    /** Occasions of a day (from the cached Jalali month of the events engine). */
    fun events(jdn: Int): List<Occasion> = try { val j = Jalali.fromJdn(jdn); Providers.today.month(j.year, j.month).events[j.day] ?: emptyList() } catch (_: Throwable) { emptyList() }
    /** v12.0.3: weekend days per calendar as a bit mask over weekdaySat0 (bit 0 = شنبه … bit 6 = جمعه). Loaded from Settings
     *  (cal.wk.0/1/2); defaults: شمسی = جمعه, قمری = جمعه (Islamic-world convention), میلادی = شنبه + یکشنبه (Western convention). */
    val WK_DEF = intArrayOf(1 shl 6, 1 shl 6, (1 shl 0) or (1 shl 1))
    @Volatile var wk = WK_DEF.copyOf()
    fun loadWeekend(s: Settings) { for (c in 0..2) wk[c] = s.kv.int("cal.wk.$c", WK_DEF[c]).let { if (it and 0x7F == 0) WK_DEF[c] else it and 0x7F } }
    /** Choices offered in Settings for each calendar (label, mask). */
    val WK_CHOICES: List<List<Pair<String, Int>>> = listOf(
        listOf("جمعه" to (1 shl 6), "پنجشنبه و جمعه" to ((1 shl 5) or (1 shl 6)), "جمعه و شنبه" to ((1 shl 6) or 1)),
        listOf("جمعه" to (1 shl 6), "جمعه و شنبه" to ((1 shl 6) or 1), "پنجشنبه و جمعه" to ((1 shl 5) or (1 shl 6))),
        listOf("شنبه و یکشنبه" to 3, "یکشنبه" to 2, "جمعه و شنبه" to ((1 shl 6) or 1)))
    /** Iranian (Jalali-calendar) day off: weekend of the شمسی tab or an official Iranian holiday. */
    fun holiday(jdn: Int): Boolean = holidayIn(0, jdn)
    /** Fixed Gregorian / Christian-world public holidays (the only red days of the میلادی tab besides its weekend). */
    fun gregHoliday(jdn: Int): String? { val g = CalMath.jdnToGregorian(jdn); return when { g[1] == 1 && g[2] == 1 -> "آغاز سال نو میلادی"; g[1] == 12 && g[2] == 25 -> "کریسمس (میلاد مسیح)"; else -> null } }
    /** v12.0.3: occasions that belong to calendar [c], with the holiday flag of THAT calendar's culture:
     *  شمسی → Iranian solar + astronomical + every Iranian official holiday; قمری → Islamic occasions, red only for Islamic religious
     *  holidays; میلادی → world days, red only for 1 Jan / 25 Dec (Iranian holidays are never red there). */
    fun eventsFor(c: Int, jdn: Int): List<Occasion> {
        val ev = events(jdn)
        return when (c) {
            0 -> ev.filter { it.kind == 0 || it.kind == 3 || it.holiday }
            1 -> ev.filter { it.kind == 1 }
            else -> { val gh = gregHoliday(jdn)
                val base = ev.filter { it.kind == 2 }.map { if (it.holiday) it.copy(holiday = false) else it }
                if (gh == null) base else listOf(Occasion(gh, true, 2)) + base.filter { o -> !(gh.startsWith("کریسمس") && o.title.contains("کریسمس")) && !(gh.startsWith("آغاز سال نو") && o.title.contains("سال نو")) } }
        }
    }
    /** v12.3 (#135): extra occasions of [jdn] that belong to calendar [c] (weekly a'mal count for every calendar). */
    fun extraFor(c: Int, jdn: Int): List<Occasion> = extraDay(jdn)
    /** extra-occasion rows of the day without the ones whose title already appears among the official occasions. */
    fun extraDay(jdn: Int): List<Occasion> { val r = ExtraOccasions.of(jdn); if (r.isEmpty()) return r; val t = events(jdn).map { it.title.trim() }.toHashSet(); return r.filter { it.title.trim() !in t } }
    fun weekendCol(c: Int, wd: Int) = (wk[c.coerceIn(0, 2)] shr wd) and 1 == 1
    fun weekend(c: Int, jdn: Int): Boolean = weekendCol(c, CalMath.weekdaySat0(jdn))
    /** Day off in calendar [c]: its own weekend, or a holiday of that calendar's culture. */
    fun holidayIn(c: Int, jdn: Int): Boolean = weekend(c, jdn) || eventsFor(c, jdn).any { it.holiday }
    /** «تعطیل» when a holiday occasion falls on the day, «آخر هفته» for a plain weekend day. */
    fun offLabel(c: Int, jdn: Int): String = if (eventsFor(c, jdn).any { it.holiday }) "تعطیل" else "آخر هفته"
    fun fmt(s: Settings, c: Int, jdn: Int): String { val d = ymd(s, c, jdn); return "${Fa.d(d[2])} ${monthName(c, d[1])} ${Fa.d(d[0])}" }
    fun kindColor(o: Occasion): Int = if (Theme.clean) Holi.color(o) else (if (o.kind != 3) try { Holi.kwColor?.invoke(o.title) } catch (_: Throwable) { null } else null) ?: when { o.holiday -> Theme.RED; o.kind == 1 -> 0xFF0F8F8A.toInt(); o.kind == 2 -> 0xFF2F7DE1.toInt(); o.kind == 3 -> 0xFFB7791F.toInt(); o.kind == 4 -> 0xFF2F9E62.toInt(); else -> Theme.accent }
    val kindName = listOf("مناسبت شمسی", "مناسبت قمری", "مناسبت میلادی", "نجومی", "تکمیلی")
}

/** Weekday zikr (Saturday first). Widely published devotional list; shown as «منقول». */
object Zikr {
    val DAYS = listOf("یا رَبَّ العالَمین", "یا ذَا الجَلالِ وَ الاِکرام", "یا قاضِیَ الحاجات", "یا اَرحَمَ الرّاحِمین", "یا حَیُّ یا قَیّوم",
        "لا اِلهَ اِلَّا اللهُ المَلِکُ الحَقُّ المُبین", "اَللّهُمَّ صَلِّ عَلی مُحَمَّدٍ وَ آلِ مُحَمَّد وَ عَجِّل فَرَجَهُم")
    const val SOURCE = "منقول · اذکار ایام هفته (کتب ادعیه)"
}

/** Segmented control (clean): compact pill tabs. */
class Seg(val tabs: List<String>, var selected: Int, val size: Float = 13f, val onSelect: (Int) -> Unit) : Node() {
    private val ind = M3.Motion.fastSpatial(selected.toFloat())
    /** v13.1.7: 0 = one line per segment · 1 = two lines inside the segment · 2 = two rows of segments. Labels never go below
     *  85 % of [size] (they shrank to ~8 sp: «سیاه AMOLED», «مطابق گوشی» at 320 dp × 1.3). */
    private var mode = 0; private var perRow = 0
    override fun measure(width: Float): Float {
        w = width; val g = Measure.g; mode = 0; perRow = tabs.size
        if (g != null && Theme.clean) {
            val minSz = size * .85f
            fun fits1(n: Int) = tabs.all { g.textWidth(it, minSz, 3) <= (width - 2f * (n - 1)) / n - 12f }
            fun fits2(n: Int) = tabs.all { t -> val ws = t.split(' '); val tw = (width - 2f * (n - 1)) / n - 10f
                if (ws.size < 2) g.textWidth(t, minSz, 3) <= tw else NoBreak.wrapUnits(ws, tw) { x -> g.textWidth(x, minSz, 3) }.size <= 2 }
            if (!fits1(tabs.size)) mode = if (fits2(tabs.size)) 1 else 2
            if (mode == 2) perRow = (tabs.size + 1) / 2
        }
        h = when (mode) { 1 -> maxOf(48f, Theme.ts(size) * 2.5f + 8f); 2 -> 40f * 2 + 4f; else -> 40f }; return h
    }
    override fun draw(g: G2) {
        if (Theme.clean) { ind.target = selected.toFloat(); val p = ind.step()
            if (mode == 2) { val r1 = tabs.take(perRow); val r2 = tabs.drop(perRow)
                SegPaint.draw(g, w, 40f, r1, if (selected < perRow) p else -9f, size, size * .85f)
                g.save(); g.translate(0f, 44f); SegPaint.draw(g, w * r2.size / perRow, 40f, r2, if (selected >= perRow) p - perRow else -9f, size, size * .85f); g.restore()
            } else SegPaint.draw(g, w, h, tabs, p, size, size * .85f)
            return }   // v13 M3E connected button group
        g.rrect(0f, 0f, w, h, h / 2, Theme.CHIP)
        val tw = w / tabs.size; ind.target = selected.toFloat(); val p = ind.step(); val ix = w - (p + 1) * tw
        g.shadowRRect(ix + 3f, 3f, tw - 6f, h - 6f, (h - 6f) / 2, 8f, C.a(Theme.accent, .22f), 2f)
        g.rrect(ix + 3f, 3f, tw - 6f, h - 6f, (h - 6f) / 2, Theme.accent)
        val on = Theme.ON_ACCENT
        for ((i, t) in tabs.withIndex()) { val cx = w - (i + .5f) * tw; val d = (1f - abs(p - i)).coerceIn(0f, 1f)
            var sz = size; while (sz > 9f && g.textWidth(t, sz, 2) > tw - 10f) sz -= .5f
            val sp = t.indexOf(' ')
            if (sp > 0 && g.textWidth(t, sz, 2) > tw - 10f) {   // v13.1.6 gate: too long even at 9 → two lines inside the segment
                val a = t.substring(0, sp); val b = t.substring(sp + 1); var s2 = sz; while (s2 > 8f && maxOf(g.textWidth(a, s2, 2), g.textWidth(b, s2, 2)) > tw - 8f) s2 -= .5f
                val lh = minOf(h * .42f, Theme.ts(s2) * 1.15f); g.text(a, cx, h / 2 - lh / 2, s2, C.mix(Theme.TEXT2, on, d), 0, 2); g.text(b, cx, h / 2 + lh / 2, s2, C.mix(Theme.TEXT2, on, d), 0, 2)
            } else g.text(t, cx, h / 2, sz, C.mix(Theme.TEXT2, on, d), 0, 2) }
    }
    override fun onTouch(e: TouchEvent): Boolean {
        if (e.type == Ev.UP) { val i = if (mode == 2) { val row = if (e.y > 42f) 1 else 0; (row * perRow + ((w - e.x) / (w / perRow)).toInt().coerceIn(0, perRow - 1)).coerceIn(0, tabs.size - 1) }
                else ((w - e.x) / (w / tabs.size)).toInt().coerceIn(0, tabs.size - 1)
            if (i != selected) { selected = i; Ui.haptic(); onSelect(i) } }
        Ui.frame(); return true
    }
}

/** Clean card wrapper: rounded white/ink card with soft shadow. */
fun cleanCard(n: Node, pad: Float = 14f, onTap: (() -> Unit)? = null) = GlassCard(n, pad = pad, radius = M3.R.XL, onTap = onTap)   // v13: M3 extra-large corner

/** v12.2 (review H1): animation clock for the home scene — seconds since the first frame, wrapped every 2 h. */
object HomeClock {
    private var t0 = Long.MIN_VALUE
    fun sec(): Float { val n = Ui.now; if (t0 == Long.MIN_VALUE || n < t0) t0 = n; return (((n - t0) % 7_200_000L) / 1000.0).toFloat() }
}

object CleanHome {
    /** 0 monthly, 1 weekly, 2 daily. */
    var view = 0
    /** Primary calendar of the calendar card (0 shamsi, 1 qamari, 2 miladi); -1 = from Settings. */
    var cal = -1
    var selJdn = 0
    /** Shown month (year, month) in [cal]. */
    var shownY = 0; var shownM = 0

    fun nextPrayerIndex(t: TodayInfo, nowMin: Int): Int {
        val rows = t.prayer.take(6)
        for ((i, r) in rows.withIndex()) { val m = if (i == 5 && r.minutesOfDay < 12 * 60) r.minutesOfDay + 1440 else r.minutesOfDay; if (m > nowMin) return i }
        return 0
    }
    fun nowMinutes(app: NojumApp): Int { val z = DayCache.zone(app.s); val t = java.time.Instant.ofEpochMilli(app.nowMs()).atZone(z); return t.hour * 60 + t.minute }
    val shortPrayer = listOf("صبح", "طلوع", "ظهر", "غروب", "مغرب", "نیمه‌شب شرعی")

    /** v12.4 (review N-H1): the local day this screen was last built for; the host rebuilds when it changes. */
    @Volatile var builtJdn = 0
    fun build(app: NojumApp): MutableList<Node> {
        val s = app.s
        // review N-M2 (v12.4): the occasion scene follows the user's Hijri method, like the day cards
        try { ir.nojum.calendar.gfx.ui.occasion.OccMap.hijriMode = Tri.hmode(s) } catch (_: Throwable) {}
        val t = app.today
        val today = DayCache.todayJdn(s, app.nowMs())
        if (cal < 0) cal = s.calPrimary.coerceIn(0, 2)
        Tri.loadWeekend(s)
        // midnight rollover: a selection that followed "today" moves on with it
        if (builtJdn != 0 && builtJdn != today && selJdn == builtJdn) { selJdn = today; val d = Tri.ymd(s, cal, today); shownY = d[0]; shownM = d[1] }
        builtJdn = today
        if (selJdn == 0) selJdn = today
        DayCache.get(s, today + 1)   // review N-H2: tomorrow's times are requested at build, not first at the evening switch
        if (shownY == 0) { val d = Tri.ymd(s, cal, selJdn); shownY = d[0]; shownM = d[1] }
        val out = ArrayList<Node>()
        out += topBar(app)
        // #64/#66: occasion / daily scene banner (HANDOFF_OCCASIONS.md); scenes carry their own palettes → g.exact bypasses Light/DarkAdapt
        if (false) {   // 13.2.1: decorative occasion scene removed
            val OM = ir.nojum.calendar.gfx.ui.occasion.OccMap
            OM.lat = s.lat.toDouble(); OM.lon = s.lon.toDouble()
            // v12.2 (#134): the scene uses the last REAL weather reading only (unknown → no weather particles)
            OM.realWeather = OM.weatherOf(s.kv.int("n8.wxcode", -1)); OM.realWeatherAt = s.kv.str("n8.wxat", "0").toLongOrNull() ?: 0L
            val zoneNow = DayCache.zone(s)
            SeasonFx.zoneOffMin = ir.nojum.calendar.core.AppTime.offsetMin(zoneNow, app.nowMs())
            out += Custom(200f, null) { g, w, h ->
                val O = ir.nojum.calendar.gfx.ui.occasion.OccasionFx
                val nowE = app.nowMs(); O.tick(nowE, ir.nojum.calendar.core.AppTime.offsetSec(zoneNow, nowE) / 60, !Theme.isLight)
                // review H1 (v12.2): animation time = seconds since this process started drawing (a small Float, so sin(t·k) moves
                // smoothly; Ui.now/1000 ≈ 1.8e9 only changed every 128 s). Frames are requested through Ui.ambient(), which the host
                // caps at 30 fps, slows to 1 fps after 25 s without touch and stops after 2 min / in battery saver — never Ui.frame().
                // v12.4 lite: the scene is painted ONCE into a cached layer (per day, size, palette, hour) and blitted afterwards — no
                // per-frame particle work and no ambient frames. Full mode keeps the animated scene.
                if (Ui.lite) { val key = "occlite|${DayCache.todayJdn(s, nowE)}|${w.toInt()}x${h.toInt()}|${Theme.paletteKey}|${Theme.isLight}|${java.time.Instant.ofEpochMilli(nowE).atZone(zoneNow).hour}"
                    g.exact { e -> e.cached(key, 0f, 0f, w, h) { c -> O.draw(c, 0f, 0f, w, h, 12f, 20f) } } }
                else g.exact { e -> if (O.draw(e, 0f, 0f, w, h, HomeClock.sec(), 20f)) { if (O.animating) Ui.ambient() } } }
        }
        out += zikrPill(app, CalMath.weekdaySat0(today))
        out += prayerCard(app, t)
        out += Row(listOf(dateCard(app, 0, today), dateCard(app, 1, today), dateCard(app, 2, today)), gap = 10f)
        out += calendarCard(app, today)
        out += Row(listOf(pillButton("برو به تاریخ", "calendar", Theme.RED) { goTo(app) }, pillButton("امروز", "today", Theme.accent) { selJdn = today; val d = Tri.ymd(s, cal, today); shownY = d[0]; shownM = d[1]; app.rebuild() }), floatArrayOf(1.3f, 1f), gap = 10f)
        out += skyStrip(app, t)
        // optional cards from the classic home (Settings › چیدمان)
        val extra = s.kv.str("home.v9extra", "").split(',').filter { it.isNotEmpty() }
        for (id in extra) HomeHooks.extra[id]?.let { f -> try { out += f(app) } catch (_: Throwable) {} }
        if ("livesky" in extra) HomeHooks.liveSky?.let { out += it(app) }
        return out
    }

    // ---------------------------------------------------------------- top row
    private fun topBar(app: NojumApp) = object : Node() {
        override fun measure(width: Float): Float { w = width; h = 62f; return h }
        override fun draw(g: G2) {
            val s = app.s
            val country = s.kv.str("place.countryFa", "").ifEmpty { if (s.kv.str("place.cc", "IR").let { it == "IR" || it.isEmpty() }) "ایران" else s.kv.str("place.sub", "") }
            Icons.draw(g, "pin", w - 12f, h / 2, 24f, Theme.accent, 2.2f)
            // v12: measured three-zone header — place (right), weather (left), app mark only where it fits between them
            val wx0 = s.kv.str("n8.wx", ""); val af0 = wx0.substringAfter(':', wx0).trim(); val tp0 = Regex("[-−]?[0-9۰-۹]+°").find(af0)?.value ?: ""
            val leftW = 42f + (if (wx0.isEmpty()) maxOf(g.textWidth("آب‌وهوا", 13f, 1), g.textWidth("دریافت‌نشده · لمس کنید", 10.5f, 0)) else maxOf(g.textWidth(tp0.ifEmpty { "—" }, 16f, 2), minOf(110f, g.textWidth(af0.replace(tp0, "").trim(), 11.5f, 0))))
            val placeMax = w - 30f - leftW - 10f
            val psz = g.fitSize(s.placeName, placeMax, 18f, 2, .7f)
            g.textFit(country, w - 30f, 18f, placeMax, 11.5f, Theme.TEXT3, 1, 1)
            g.textFit(s.placeName, w - 30f, 40f, placeMax, psz, Theme.TEXT, 1, 2)
            val placeW = maxOf(g.textWidth(s.placeName, psz, 2), g.textWidth(country, 11.5f, 1)) + 30f
            val mark = "تقویم نجومی"; val mw = g.textWidth(mark, 19f, 2)
            if (w / 2 + mw / 2 + 12f < w - placeW && w / 2 - mw / 2 - 12f > leftW) g.text(mark, w / 2, h / 2, 19f, Theme.accent, 0, 2)
            // weather (opt-in online; shows the last value fetched)
            val wx = s.kv.str("n8.wx", "")
            val after = wx.substringAfter(':', wx).trim()
            val temp = Regex("[-−]?[0-9۰-۹]+°").find(after)?.value ?: ""
            val desc = after.replace(temp, "").trim()
            Icons.draw(g, "cloud", 20f, h / 2, 28f, Theme.TEXT3, 2f)
            if (wx.isEmpty()) { g.text("آب‌وهوا", 42f, 22f, 13f, Theme.TEXT2, -1, 1); g.text("دریافت‌نشده · لمس کنید", 42f, 42f, 10.5f, Theme.TEXT3, -1, 0) }
            else { g.text(temp.ifEmpty { "—" }, 42f, 20f, 16f, Theme.TEXT, -1, 2); g.textFit(desc, 42f, 42f, 110f, 11.5f, Theme.TEXT2, -1, 0) }
        }
        override fun onTouch(e: TouchEvent): Boolean { if (e.type == Ev.UP) { if (e.x > w * .6f) openOr(app, "places", "مکان") else if (e.x < w * .38f) openOr(app, "weather", "آب‌وهوا") }; return true }
    }

    private fun zikrPill(app: NojumApp, wd: Int) = Custom(58f, { openOr(app, "tasbih", "ذکر") }) { g, w, h ->
        GlassCard.clean(g, 2f, 4f, w - 4f, h - 8f, (h - 8f) / 2)
        g.strokeRRect(2.5f, 4.5f, w - 5f, h - 9f, (h - 8f) / 2, 1.3f, C.a(Theme.accent, .35f))
        Icons.draw(g, "zikr", w - 30f, h / 2, 20f, Theme.accent, 1.6f)
        val label = "ذکر روز ${Fa.weekdays[wd]}: "
        val z = Zikr.DAYS[wd]
        val lw0 = g.textWidth(label, 13f, 2)
        val showLabel = g.textWidth(z, 11f, 2) <= w - 48f - 46f - lw0
        val lw = if (showLabel) lw0 else 0f
        if (showLabel) g.text(label, w - 48f, h / 2, 13f, Theme.TEXT2, 1, 2)
        // v12: if the zikr does not fit beside the label at ≥ 11 sp, the label is dropped (the zikr itself is never squeezed under «منقول»)
        val full = w - 48f - 46f
        if (g.fitSize(z, full - lw, 15f, 2, .73f).let { g.textWidth(z, it, 2) <= full - lw }) g.textFit(z, w - 48f - lw, h / 2, full - lw, 15f, Theme.TEXT, 1, 2)
        else g.textFit(z, w - 48f, h / 2, full, 15f, Theme.TEXT, 1, 2, .66f)
        g.text("منقول", 26f, h / 2, 9.5f, Theme.TEXT3, 0, 1)
    }

    // ---------------------------------------------------------------- prayer card
    /** review UI-C2 (v12.2): short method names in the SAME order as cal.PrayerMethod (TEHRAN, JAFARI, MWL, ISNA, EGYPT, MAKKAH, KARACHI). */
    val METHOD_SHORT = listOf("ژئوفیزیک تهران", "لوا (قم)", "رابطه‌ی جهان اسلام", "ISNA", "مصر", "ام‌القری", "کراچی")
    val shortPrayer7 = listOf("صبح", "طلوع", "ظهر", "غروب", "مغرب", "عشا", "نیمه‌شب شرعی")
    /** The 7 home cells (minutes of day) of [t]: صبح طلوع ظهر غروب مغرب عشا نیمه‌شب. */
    fun cells7(t: TodayInfo): IntArray { val p = t.prayer; fun m(i: Int) = p.getOrNull(i)?.minutesOfDay ?: -1
        return intArrayOf(m(0), m(1), m(2), m(3), m(4), t.isha, m(5)) }
    /** #132 (v12.2): the home card follows the same «اوقات فردا» rule as the notification (notif.tmrw: 0 off, 1 after shar'i
     *  midnight, 2 after Isha, 3 after Maghrib, 4 after a chosen hour). Only an evening trigger (≥ 12:00) can switch to tomorrow:
     *  a midnight after 00:00 already belongs to the next civil day, which is «today» by then. */
    fun showTomorrow(app: NojumApp, t: TodayInfo, nowMin: Int): Boolean {
        val c = cells7(t)
        val trig = when (app.s.kv.int("notif.tmrw", 1)) { 1 -> c[6]; 2 -> c[5]; 3 -> c[4]; 4 -> app.s.kv.int("notif.tmrwHour", 22).coerceIn(0, 23) * 60; else -> -1 }
        return trig >= 720 && nowMin >= trig
    }
    private fun prayerCard(app: NojumApp, t: TodayInfo): Node {
        val c = Custom(130f, { openOr(app, "prayer", "اوقات شرعی") }) { g, w, h ->
            val today = DayCache.todayJdn(app.s, app.nowMs())
            val nowMin = nowMinutes(app)
            // review N-H2: «اوقات فردا» only when tomorrow's data is really there; otherwise today's row keeps its own label
            val tomorrow = if (showTomorrow(app, t, nowMin)) DayCache.get(app.s, today + 1) else null
            val tmrw = tomorrow != null
            val tt = tomorrow ?: t
            val cells = cells7(tt)
            // next: first cell later than now (tomorrow mode: the first cell of tomorrow); a midnight before 12:00 is after 24:00
            var ni = -1
            if (tmrw) ni = 0 else for (i in 0 until 7) { val m0 = cells[i]; if (m0 < 0) continue; val m = if (i == 6 && m0 < 720) m0 + 1440 else m0; if (m > nowMin) { ni = i; break } }
            val place = app.s.placeName
            val l1 = (if (tmrw) "اوقات فردا (" else "اوقات شرعی (") + place + ")"; val l1w = min(w * .58f, g.textWidth(l1, 12.5f, 2) + 24f)
            g.rrect(w - l1w, 0f, l1w, 30f, 15f, if (tmrw) C.a(Theme.accent2, .22f) else Theme.CHIP); g.textFit(l1, w - l1w / 2, 15f, l1w - 16f, 12.5f, Theme.TEXT, 0, 2)
            val mname = METHOD_SHORT.getOrElse(app.s.kv.int("prayer.method", 0)) { METHOD_SHORT[0] }
            val l2 = "روش: $mname"; val l2w = min(w * .38f, g.textWidth(l2, 11.5f, 1) + 22f)
            g.rrect(0f, 2f, l2w, 26f, 13f, C.a(Theme.accent, .09f)); g.textFit(l2, l2w / 2, 15f, l2w - 14f, 11.5f, Theme.accent, 0, 1)
            val gap = 4f; val n = 7; val cw = (w - gap * (n - 1)) / n; val cy = 42f; val ch = 62f
            for (i in 0 until n) {
                val x = w - (i + 1) * cw - i * gap; val nxt = i == ni
                g.rrect(x, cy, cw, ch, 14f, if (nxt) C.a(Theme.accent, if (Theme.isLight) .10f else .22f) else Theme.CHIP)
                if (nxt) g.strokeRRect(x + .8f, cy + .8f, cw - 1.6f, ch - 1.6f, 13f, 1.6f, Theme.accent)
                g.textFit(shortPrayer7[i], x + cw / 2, cy + 20f, cw - 6f, 11.5f, if (nxt) Theme.accent else Theme.TEXT2, 0, 1, .5f)
                val ts = minToFa(cells[i]); var sz = 15.5f; while (sz > 10f && g.textWidth(ts, sz, 2) > cw - 4f) sz -= .5f
                g.text(ts, x + cw / 2, cy + 43f, sz, Theme.TEXT, 0, 2)
            }
            // countdown (computed in the painter; the card re-draws at each minute — #133 stale countdowns)
            if (ni >= 0 && cells[ni] >= 0) { var d = cells[ni] + (if (tmrw || (ni == 6 && cells[ni] < 720)) 1440 else 0) - nowMin; if (d < 0) d += 1440
                val txt = "${if (d >= 60) "${Fa.d(d / 60)} ساعت و " else ""}${Fa.d(d % 60)} دقیقه تا ${if (ni == 1 || ni == 3) "" else "اذان "}${shortPrayer7[ni]}".replace("اذان نیمه‌شب", "نیمه‌شب شرعی").replace("اذان عشا", "عشا")
                g.text(if (tmrw) "$txt (فردا)" else txt, w / 2, h - 10f, 11.5f, Theme.TEXT3, 0, 0) }
        }
        return cleanCard(c, 14f)
    }

    // ---------------------------------------------------------------- triple date cards
    private fun dateCard(app: NojumApp, c: Int, jdn: Int): Node = cleanCard(Custom(132f) { g, w, h ->
        // v12.2 (#134): the three cards show ONE day — its day-off status is the Iranian one (Friday / official holiday). The میلادی
        // card is red only for its own fixed holidays (1 Jan, 25 Dec), never for a Western «weekend» Saturday.
        val d = Tri.ymd(app.s, c, jdn); val hol = if (c == 2) Tri.gregHoliday(jdn) != null else Tri.holidayIn(0, jdn)
        if (hol) {   // v12: per-calendar day-off tint + «تعطیل» corner ribbon (clipped to the card's rounded corner)
            g.save(); g.clipRRect(-10f, -10f, w + 20f, h + 20f, 26f)
            g.rect(-10f, -10f, w + 20f, h + 20f, C.a(Theme.RED, if (Theme.isLight) .09f else .16f))
            g.save(); g.translate(w + 10f - 21f, -10f + 21f); g.rotate(45f); g.rect(-50f, -10f, 100f, 20f, Theme.RED); g.text(if (c == 2) "تعطیل" else Tri.offLabel(0, jdn), 0f, 0f, 10f, Theme.ON_WHITE, 0, 2); g.restore()
            g.restore() }
        g.text(Tri.calName[c], w / 2, 12f, 12.5f, if (hol) Theme.RED else Theme.accent, 0, 2)
        g.text(Fa.d(d[2]), w / 2, 52f, 40f, if (hol) Theme.RED else Theme.accent, 0, 2)
        val mn = Tri.monthName(c, d[1]); val sz = g.fitSize(mn, w - 6f, 17f, 2, .64f)
        g.text(mn, w / 2, 92f, sz, Theme.TEXT, 0, 2)
        g.text(Fa.d(d[0]), w / 2, 118f, 16f, Theme.TEXT2, 0, 2)
    }, 10f) { selJdn = jdn; view = 2; cal = c; val dd = Tri.ymd(app.s, c, jdn); shownY = dd[0]; shownM = dd[1]; app.rebuild() }

    // ---------------------------------------------------------------- calendar card
    /** v12.0.11 (bug 37a / 24): the same month calendar (grid, week, day views) on the Classic Astro home, under the date card. */
    fun monthCalendar(app: NojumApp): Node {
        val s = app.s; val today = DayCache.todayJdn(s, app.nowMs())
        if (cal < 0) cal = s.calPrimary.coerceIn(0, 2)
        Tri.loadWeekend(s)
        if (selJdn == 0) selJdn = today
        if (shownY == 0) { val d = Tri.ymd(s, cal, selJdn); shownY = d[0]; shownM = d[1] }
        return calendarCard(app, today)
    }
    private fun calendarCard(app: NojumApp, today: Int): Node {
        val s = app.s
        val items = ArrayList<Node>()
        items += Row(listOf(Seg(listOf("ماهانه", "هفتگی", "روزانه"), view) { view = it; app.rebuild() },
            Seg(Tri.calName, cal) { cal = it; val d = Tri.ymd(s, cal, selJdn); shownY = d[0]; shownM = d[1]; app.rebuild() }), gap = 10f)
        when (view) {
            0 -> { items += monthGrid(app, today); items += legend(app) ; items += selectedDay(app, today) }
            1 -> { items += weekHeader(app); items += weekCards(app, today) }
            else -> { items += dayHeader(app, today); items += dayBody(app, selJdn, compact = false) }
        }
        return cleanCard(Column(items, gap = 14f), 14f)
    }

    fun shiftMonth(app: NojumApp, k: Int) { var m = shownM + k; var y = shownY; if (m < 1) { m = 12; y-- }; if (m > 12) { m = 1; y++ }; shownY = y; shownM = m; app.rebuild() }

    /** Month grid in the chosen primary calendar with secondary numerals, red Fridays/holidays and event dots. */
    private fun monthGrid(app: NojumApp, today: Int): Node {
        val s = app.s; val c = cal
        val start = Tri.monthStart(s, c, shownY, shownM); val len = Tri.monthLen(s, c, shownY, shownM)
        val ws = s.weekStart.coerceIn(0, 2)
        val first = Math.floorMod(CalMath.weekdaySat0(start) - ws, 7)
        val rows = ceil((first + len) / 7.0).toInt()
        val secMode = s.kv.int("cal.secCells", 2)   // 0 none, 1 both secondaries, 2 first secondary only
        val secs = listOf(0, 1, 2).filter { it != c }.let { if (secMode == 2) it.take(1) else if (secMode == 0) emptyList() else it }
        val cellH = 54f; val headH = 92f
        val node = Custom(headH + rows * cellH + 8f) { g, w, h ->
            g.rrect(0f, 0f, w, h, 22f, Theme.CHIP)
            // v12.0.3: chevrons are placed in the space the measured month name and year leave (a long name such as
            // «جمادی‌الثانی» covered the right chevron); the name shrinks only if even that space is too small
            val mName = Tri.monthName(c, shownM); val yw = g.textWidth(Fa.d(shownY), 20f, 2)
            var msz = 22f; while (msz > 15f && w - 16f - g.textWidth(mName, msz, 2) - 16f - 9f < 16f + yw + 16f + 9f + 34f) msz -= .5f
            val tw = g.textWidth(mName, msz, 2)
            g.text(mName, w - 16f, 26f, msz, Theme.accent, 1, 2)
            g.text(Fa.d(shownY), 16f, 26f, 20f, Theme.accent, -1, 2)
            val rx = minOf(w * .5f + 54f, w - 16f - tw - 16f); val lx = maxOf(w * .5f - 54f, 16f + yw + 16f)
            Icons.draw(g, "chevron", rx, 26f, 18f, Theme.TEXT2, 2f)
            g.save(); g.translate(lx, 26f); g.rotate(180f); Icons.draw(g, "chevron", 0f, 0f, 18f, Theme.TEXT2, 2f); g.restore()
            // both months of every other calendar in the header (secondary ranges)
            val end = start + len - 1
            val sub = listOf(0, 1, 2).filter { it != c }.joinToString(" · ") { k -> val a = Tri.ymd(s, k, start); val b = Tri.ymd(s, k, end)
                if (a[1] == b[1]) "${Tri.monthName(k, a[1])} ${Fa.d(a[0])}" else "${Tri.monthName(k, a[1])}–${Tri.monthName(k, b[1])} ${Fa.d(b[0])}" }
            g.textFit(sub, w / 2, 52f, w - 24f, 11f, Theme.TEXT3, 0, 1)
            val cw = (w - 8f) / 7f
            for (i in 0 until 7) { val wd = (i + ws) % 7; val name = Fa.weekdays[wd]; val x = w - 4f - (i + .5f) * cw
                var sz = 11f; while (sz > 8f && g.textWidth(name, sz, 1) > cw - 2f) sz -= .5f
                g.text(name, x, 76f, sz, if (Tri.weekendCol(c, wd)) Theme.RED else Theme.TEXT2, 0, 1) }
            for (d in 1..len) {
                val idx = first + d - 1; val col = idx % 7; val row = idx / 7; val jdn = start + d - 1
                val cx = w - 4f - (col + .5f) * cw; val cy = headH + row * cellH + 20f
                val sel = jdn == selJdn; val isToday = jdn == today
                val hol = Tri.holidayIn(c, jdn)
                val rr = min(cw * .46f, maxOf(min(19f, cw * .31f), Theme.ts(17f) * .78f)); if (sel) { g.circle(cx, cy, rr, Theme.accent) } else if (isToday) g.strokeCircle(cx, cy, rr - 1f, 1.6f, Theme.accent)
                g.text(Fa.d(d), cx, cy, 17f, if (sel) (Theme.ON_ACCENT) else if (hol) Theme.RED else Theme.TEXT, 0, 2)
                // secondary numerals (small, under the corners)
                if (cw * .39f - rr >= Theme.ts(8.5f) * .5f) for ((k, sc) in secs.withIndex()) { val sd = Tri.ymd(s, sc, jdn)[2]
                    g.text(Fa.d(sd), if (k == 0) cx - cw * .39f else cx + cw * .39f, cy - 15f, 8.5f, if (sc == 1) C.a(Theme.accent2, .8f) else Theme.TEXT3, 0, 1) }
                val ev = Tri.eventsFor(c, jdn) + Tri.extraFor(c, jdn).take(1)
                if (ev.isNotEmpty()) { val cols = ev.map { Tri.kindColor(it) }.distinct().take(3); val n = cols.size; for (k in 0 until n) g.circle(cx + (k - (n - 1) / 2f) * 6.5f, cy + 25f, 2.2f, cols[k]) }
            }
        }
        node.onTapAt = { x, y ->
            val w = node.w; val cw = (w - 8f) / 7f
            if (y < 42f) { if (x > w * .5f) shiftMonth(app, -1) else shiftMonth(app, 1) }
            else if (y > headH) {
                val col = ((w - 4f - x) / cw).toInt().coerceIn(0, 6); val row = ((y - headH) / cellH).toInt()
                val d = row * 7 + col - first + 1
                if (d in 1..len) { val j = start + d - 1; if (j == selJdn) { view = 2 }; selJdn = j; app.rebuild() }
            }
        }
        return node
    }

    fun legend(app: NojumApp): Node {
        val s = app.s; val start = Tri.monthStart(s, cal, shownY, shownM); val len = Tri.monthLen(s, cal, shownY, shownM)
        var hol = 0; val kinds = IntArray(5)
        for (j in start until start + len) { val ev = Tri.eventsFor(cal, j); if (ev.any { it.holiday }) hol++; for (o in ev) if (!o.holiday) kinds[o.kind.coerceIn(0, 3)]++; kinds[4] += Tri.extraFor(cal, j).size }
        val items = ArrayList<Pair<String, Int>>()
        if (Theme.clean) { items += "تعطیل رسمی (${Fa.d(hol)})" to Holi.holiday(); items += "آخر هفته" to Holi.weekend()
            for (k in 0..4) if (kinds[k] > 0) items += "${Tri.kindName[k]} (${Fa.d(kinds[k])})" to Holi.dot(if (k == 4) 5 else k + 1)
            return Chips(items) }
        if (hol > 0) items += "تعطیل (${Fa.d(hol)})" to Theme.RED
        for (k in 0..4) if (kinds[k] > 0) items += "${Tri.kindName[k]} (${Fa.d(kinds[k])})" to Tri.kindColor(Occasion("", false, k))
        return Chips(items)
    }

    private fun selectedDay(app: NojumApp, today: Int): Node {
        val s = app.s; val ev = Tri.eventsFor(cal, selJdn)
        val l = ArrayList<Node>()
        val title = (if (selJdn == today) "امروز · " else "") + Fa.weekdays[CalMath.weekdaySat0(selJdn)] + " " + Tri.fmt(s, cal, selJdn)
        l += Custom(46f, { view = 2; app.rebuild() }) { g, w, h ->
            val dw = g.textWidth("جزئیات روز ›", 12f, 1)
            g.textFit(title, w, 14f, w - dw - 12f, 15f, Theme.TEXT, 1, 2, .7f)
            g.textFit(listOf(0, 1, 2).filter { it != cal }.joinToString(" · ") { Tri.fmt(s, it, selJdn) }, w, 36f, w, 11.5f, Theme.TEXT3, 1, 0)
            g.text("جزئیات روز ›", 0f, 14f, 12f, Theme.accent, -1, 1)
        }
        val rz = Tri.extraFor(cal, selJdn)
        if (ev.isNotEmpty()) l += Chips(ev.map { it.title to Tri.kindColor(it) })
        else if (rz.isEmpty()) l += Label("مناسبتی در این روز ثبت نشده است.", 12f, Theme.TEXT3, 0, 1)
        if (rz.isNotEmpty()) l += ListItem("تکمیلی: ${Fa.d(rz.size)} مناسبت", rz.take(2).joinToString(" · ") { it.title }, "calendar", Tri.kindColor(rz[0]), chevron = true) { view = 2; app.rebuild() }
        return Column(l, gap = 8f)
    }

    // ---------------------------------------------------------------- weekly
    private fun weekStrip(app: NojumApp, today: Int): Node {
        val s = app.s; val ws = s.weekStart.coerceIn(0, 2)
        val off = Math.floorMod(CalMath.weekdaySat0(selJdn) - ws, 7); val w0 = selJdn - off
        val node = Custom(150f) { g, w, h ->
            val r = Tri.ymd(s, cal, w0); val r2 = Tri.ymd(s, cal, w0 + 6)
            g.text("${Fa.d(r[2])} ${Tri.monthName(cal, r[1])} تا ${Fa.d(r2[2])} ${Tri.monthName(cal, r2[1])} ${Fa.d(r2[0])}", w / 2, 14f, 13.5f, Theme.TEXT, 0, 2)
            Icons.draw(g, "chevron", w - 10f, 14f, 18f, Theme.TEXT2, 2f)
            g.save(); g.translate(10f, 14f); g.rotate(180f); Icons.draw(g, "chevron", 0f, 0f, 18f, Theme.TEXT2, 2f); g.restore()
            val cw = (w - 6f * 5f) / 7f
            for (i in 0 until 7) {
                val j = w0 + i; val x = w - (i + 1) * cw - i * 5f; val y = 34f; val ch = 112f
                val sel = j == selJdn; val hol = Tri.holidayIn(cal, j); val d = Tri.ymd(s, cal, j)
                g.rrect(x, y, cw, ch, 16f, if (sel) Theme.accent else Theme.CHIP)
                if (j == today && !sel) g.strokeRRect(x + .8f, y + .8f, cw - 1.6f, ch - 1.6f, 15f, 1.5f, Theme.accent)
                val on = Theme.ON_ACCENT
                val nm = Fa.weekdays[CalMath.weekdaySat0(j)]; var sz = 10.5f; while (sz > 7.5f && g.textWidth(nm, sz, 1) > cw - 4f) sz -= .5f
                g.text(nm, x + cw / 2, y + 16f, sz, if (sel) on else if (hol) Theme.RED else Theme.TEXT2, 0, 1)
                g.text(Fa.d(d[2]), x + cw / 2, y + 44f, 21f, if (sel) on else if (hol) Theme.RED else Theme.TEXT, 0, 2)
                val secs = listOf(0, 1, 2).filter { it != cal }
                for ((k, sc) in secs.withIndex()) g.text(Fa.d(Tri.ymd(s, sc, j)[2]), x + cw / 2, y + 68f + k * 14f, 9.5f, if (sel) C.a(on, .8f) else Theme.TEXT3, 0, 0)
                val ev = Tri.eventsFor(cal, j); val n = min(3, ev.size)
                for (k in 0 until n) g.circle(x + cw / 2 + (k - (n - 1) / 2f) * 7f, y + ch - 12f, 2.4f, if (sel) on else Tri.kindColor(ev[k]))
            }
        }
        node.onTapAt = { x, y ->
            val w = node.w; val cw = (w - 30f) / 7f
            if (y < 30f) { if (x > w / 2) selJdn -= 7 else selJdn += 7; app.rebuild() }
            else { val i = ((w - x) / (cw + 5f)).toInt().coerceIn(0, 6); val j = w0 + i; if (j == selJdn) view = 2; selJdn = j; app.rebuild() }
        }
        return node
    }

    // ---------------------------------------------------------------- weekly (v12: day cards, like a planner)
    private fun weekStart(app: NojumApp): Int { val ws = app.s.weekStart.coerceIn(0, 2); return selJdn - Math.floorMod(CalMath.weekdaySat0(selJdn) - ws, 7) }
    fun weekHeader(app: NojumApp): Node {
        val s = app.s; val w0 = weekStart(app)
        val n = Custom(64f) { g, w, h ->
            g.rrect(0f, 0f, w, h, 22f, Theme.CHIP)
            val a = Tri.ymd(s, cal, w0); val b = Tri.ymd(s, cal, w0 + 6)
            val range = if (a[1] == b[1]) "${Fa.d(a[2])} تا ${Fa.d(b[2])} ${Tri.monthName(cal, b[1])}" else "${Fa.d(a[2])} ${Tri.monthName(cal, a[1])} تا ${Fa.d(b[2])} ${Tri.monthName(cal, b[1])}"
            val yw = g.textWidth(Fa.d(b[0]), 18f, 2)
            g.textFit(range, w - 44f, h / 2, w - 44f - 52f - yw - 16f, 19f, Theme.accent, 1, 2)
            g.text(Fa.d(b[0]), 44f, h / 2, 18f, Theme.accent, -1, 2)
            Icons.draw(g, "chevron", w - 20f, h / 2, 18f, Theme.TEXT2, 2f)
            g.save(); g.translate(20f, h / 2); g.rotate(180f); Icons.draw(g, "chevron", 0f, 0f, 18f, Theme.TEXT2, 2f); g.restore()
        }
        n.onTapAt = { x, _ -> if (x > n.w - 50f) { selJdn -= 7; app.rebuild() } else if (x < 50f) { selJdn += 7; app.rebuild() } }
        return n
    }
    fun weekCards(app: NojumApp, today: Int): Node {
        val s = app.s; val w0 = weekStart(app); val cards = ArrayList<Node>()
        for (i in 0 until 7) {
            val j = w0 + i; val isToday = j == today; val hol = Tri.holidayIn(cal, j); val ev = Tri.eventsFor(cal, j)
            val col = ArrayList<Node>()
            // v12.0.7: weekday + badge on one row; the main-calendar date shares it only if it fits at ≥ 88 % size,
            // otherwise it gets its own row (at 1.3× text the Hijri date used to run under «امروز»/«آخر هفته»)
            val wdN = Fa.weekdays[CalMath.weekdaySat0(j)]; val badge = if (isToday) "امروز" else if (hol) Tri.offLabel(cal, j) else ""; val dTxt = Tri.fmt(s, cal, j)
            val rowH = maxOf(30f, Theme.ts(17f) * 1.6f); val dRowH = maxOf(22f, Theme.ts(14f) * 1.55f)
            fun split(g: G2, w: Float): Boolean { val ww = g.textWidth(wdN, 17f, 2); val bw = if (badge.isEmpty()) 0f else g.textWidth(badge, 11.5f, 2) + 22f
                return g.textWidth(dTxt, 14f * .88f, 1) > w - ww - 10f - bw - 8f }
            col += object : Custom(rowH, null, { g, w, h ->
                val ww = g.textWidth(wdN, 17f, 2); val bw = if (badge.isEmpty()) 0f else g.textWidth(badge, 11.5f, 2) + 22f
                val two = split(g, w); val y1 = rowH / 2
                g.text(wdN, w, y1, 17f, if (hol) Theme.RED else Theme.accent, 1, 2)
                if (two) g.textFit(dTxt, w, rowH + dRowH / 2, w, 14f, Theme.TEXT, 1, 1)
                else g.textFit(dTxt, w - ww - 10f, y1, w - ww - 10f - bw - 8f, 14f, Theme.TEXT, 1, 1)
                if (bw > 0f) { val bc = if (isToday) Theme.accent else Theme.RED; val bh = maxOf(24f, Theme.ts(11.5f) * 2f)
                    g.rrect(0f, y1 - bh / 2, bw, bh, bh / 2, bc); g.text(badge, bw / 2, y1, 11.5f, Theme.ON_WHITE, 0, 2) }
            }) { override fun measure(width: Float): Float { w = width; val g = Measure.g; fixedH = if (g != null && split(g, width)) rowH + dRowH else rowH; h = fixedH; return h } }
            col += Label(listOf(0, 1, 2).filter { it != cal }.joinToString(" · ") { Tri.fmt(s, it, j) }, 11.5f, Theme.TEXT3, 0, 1, 1.5f)
            if (ev.isEmpty()) col += Label("رویداد خاصی ثبت نشده است.", 12.5f, Theme.TEXT3, 0, 1, 1.5f)
            else { col += Label("رویدادها:", 12.5f, Theme.accent, 2, 1, 1.5f); for (o in ev) col += Label("• " + o.title + (if (o.holiday) " (تعطیل)" else ""), 13.5f, if (o.holiday) Theme.RED else Theme.TEXT, 1, 1, 1.55f) }
            val card = object : GlassCard(Column(col, gap = 4f), pad = 14f, radius = 20f, onTap = { selJdn = j; view = 2; app.rebuild() }) {
                override fun draw(g: G2) { super.draw(g); if (isToday) g.strokeRRect(1f, 1f, w - 2f, h - 2f, 20f, 1.8f, Theme.accent) else g.strokeRRect(.5f, .5f, w - 1f, h - 1f, 20f, 1f, Theme.HAIRLINE) }
            }
            cards += card
        }
        return Column(cards, gap = 10f)
    }

    // ---------------------------------------------------------------- daily
    fun dayHeader(app: NojumApp, today: Int): Node {
        val s = app.s
        val n = Custom(118f) { g, w, h ->
            val d = Tri.ymd(s, cal, selJdn); val hol = Tri.holidayIn(cal, selJdn)
            g.rrect(0f, 0f, w, h, 22f, Theme.CHIP)
            g.text((if (selJdn == today) "امروز · " else "") + Fa.weekdays[CalMath.weekdaySat0(selJdn)], w / 2, 18f, 13f, if (hol) Theme.RED else Theme.TEXT2, 0, 1)
            g.textFit("${Fa.d(d[2])} ${Tri.monthName(cal, d[1])} ${Fa.d(d[0])}", w / 2, 50f, w - 80f, 24f, if (hol) Theme.RED else Theme.accent, 0, 2)
            val others = listOf(0, 1, 2).filter { it != cal }
            for ((k, o) in others.withIndex()) g.textFit("${Tri.calName[o]}: ${Tri.fmt(s, o, selJdn)}", if (k == 0) w * .74f else w * .26f, 92f, w * .48f - 6f, 12.5f, Theme.TEXT2, 0, 1, .7f)
            Icons.draw(g, "chevron", w - 16f, 50f, 20f, Theme.TEXT2, 2f)
            g.save(); g.translate(16f, 50f); g.rotate(180f); Icons.draw(g, "chevron", 0f, 0f, 20f, Theme.TEXT2, 2f); g.restore()
        }
        n.onTapAt = { x, _ -> if (x > n.w - 50f) { selJdn--; app.rebuild() } else if (x < 50f) { selJdn++; app.rebuild() } }
        return n
    }

    /** Events, prayer times, sun/moon, sa'd/nahs (traditional, labelled) and the day's zikr for [jdn]. */
    fun dayBody(app: NojumApp, jdn: Int, compact: Boolean): Node {
        val s = app.s
        val items = ArrayList<Node>()
        val ev = Tri.events(jdn).sortedBy { if (it.kind == cal) 0 else 1 }
        items += SectionTitle("مناسبت‌ها")
        val rz = Tri.extraDay(jdn)
        if (ev.isEmpty() && rz.isEmpty()) items += Label("مناسبتی ثبت نشده است.", 12f, Theme.TEXT3, 0, 1)
        // 13.2.3: one merged, grouped list (main + supplementary entries of the same event are one row; titles + a short meta line)
        else items.addAll(OccUi.dayList(app, ev, rz, "day$jdn"))
        // v12.0.4: two views of the day — «کارت» (prayer tiles + summary rows) and «فهرست» (every value on its own labelled line)
        val dv = if (compact) 0 else s.kv.int("day.view", 0).coerceIn(0, 1)
        if (!compact) items += Seg(listOf("کارت", "فهرست"), dv) { s.kv.put("day.view", it); app.rebuild() }
        if (dv == 1) { val t0 = DayCache.get(s, jdn); val pr = t0?.prayer ?: emptyList(); val rh = 36f
            val rows = ArrayList<Pair<String, String>>()
            for (p in pr) rows += p.name to minToFa(p.minutesOfDay)
            if (t0 != null) { val dl = t0.sunset - t0.sunrise
                rows += "طول روز" to "${Fa.d(dl / 60)} ساعت و ${Fa.d(dl % 60)} دقیقه"
                rows += "ماه" to "${t0.moonPhaseName} · ${Fa.d((t0.moonIllum * 100).toInt())}٪ روشن"
                rows += "ماه در" to t0.moonSignFa
                if (s.kv.bool("trad.show", true)) rows += "سعد و نحس (مکارم، سنتی)" to t0.saadNahsFa.ifEmpty { "—" }
                if (t0.qamarDarAqrab) rows += "قمر در عقرب (تفسیر سنتی)" to "امروز" }
            items += Custom(maxOf(1, rows.size) * rh + 26f) { g, w, h ->
                if (rows.isEmpty()) { g.text("در حال محاسبه…", w / 2, 18f, 12.5f, Theme.TEXT3, 0, 0); return@Custom }
                for ((i, r) in rows.withIndex()) { val y = i * rh + rh / 2
                    if (i % 2 == 0) g.rrect(0f, y - rh / 2 + 2f, w, rh - 4f, 10f, Theme.CHIP)
                    val vw = g.textWidth(r.second, 13.5f, 2)
                    g.textFit(r.first, w - 12f, y, w - vw - 40f, 13f, Theme.TEXT2, 1, 1, .75f)
                    g.text(r.second, 12f, y, 13.5f, Theme.TEXT, -1, 2) }
                if (Sources.on("home")) g.textFit("سعد و نحس: مکارم الأخلاق ج۱ ص۴۷۴ و بحار ج۵۹ ص۵۴ — تفسیر سنتی، نه پیش‌بینی علمی.", w / 2, h - 9f, w, 10f, Theme.TEXT3, 0, 0, .8f) }
            return Column(items, gap = 10f) }
        items += Custom(if (compact) 84f else 300f) { g, w, h ->
            val t = DayCache.get(s, jdn)
            if (t == null) { g.text("در حال محاسبه…", w / 2, 30f, 12.5f, Theme.TEXT3, 0, 0); return@Custom }
            g.text("اوقات شرعی", w, 10f, 14f, Theme.TEXT, 1, 2)
            val cw = (w - 25f) / 6f
            for (i in 0 until 6) { val x = w - (i + 1) * cw - i * 5f
                g.rrect(x, 24f, cw, 52f, 14f, Theme.CHIP)
                g.text(shortPrayer[i], x + cw / 2, 40f, 11f, Theme.TEXT2, 0, 1)
                g.text(minToFa(t.prayer.getOrNull(i)?.minutesOfDay ?: -1), x + cw / 2, 61f, 14.5f, Theme.TEXT, 0, 2) }
            if (compact) return@Custom
            var y = 104f
            fun row(icon: String, title: String, value: String, col: Int = Theme.TEXT) {
                g.rrect(0f, y - 18f, w, 40f, 14f, Theme.CHIP); Icons.draw(g, icon, w - 20f, y + 2f, 18f, Theme.accent, 1.8f)
                g.text(title, w - 38f, y + 2f, 12.5f, Theme.TEXT2, 1, 1); g.textFit(value, 12f, y + 2f, w - 46f - g.textWidth(title, 12.5f, 1) - 16f, 12.5f, col, -1, 2); y += 46f }
            val dl = t.sunset - t.sunrise
            row("sun", "خورشید", "طلوع ${minToFa(t.sunrise)} · غروب ${minToFa(t.sunset)} · روز ${Fa.d(dl / 60)}:${Fa.two(dl % 60)}")
            row("moon", "ماه", "${t.moonPhaseName} · ${Fa.d((t.moonIllum * 100).toInt())}٪ روشن · در ${t.moonSignFa}")
            if (s.kv.bool("trad.show", true)) row("book", "سعد و نحس (مکارم)", t.saadNahsFa.ifEmpty { "—" }, Theme.TEXT)
            row("zikr", "ذکر روز (منقول)", Zikr.DAYS[CalMath.weekdaySat0(jdn)])
            if (t.qamarDarAqrab) row("moon", "قمر در عقرب", "ماه امروز در برج عقرب است (محاسبه)", Theme.RED)
            if (Sources.on("home")) g.textFit("سعد و نحس: مکارم الأخلاق ج۱ ص۴۷۴ و بحار ج۵۹ ص۵۴ — تفسیر سنتی، نه پیش‌بینی علمی.", w / 2, h - 8f, w, 10f, Theme.TEXT3, 0, 0, .8f)
        }
        return Column(items, gap = 10f)
    }

    // ---------------------------------------------------------------- bottom helpers
    fun pillButton(label: String, icon: String, color: Int, onTap: () -> Unit) = Custom(52f, onTap) { g, w, h ->
        GlassCard.clean(g, 0f, 2f, w, h - 4f, (h - 4f) / 2)
        val tw = g.textWidth(label, 15f, 2); val total = tw + 30f
        Icons.draw(g, icon, w / 2 + total / 2 - 11f, h / 2, 20f, color, 2f)
        g.text(label, w / 2 + total / 2 - 28f, h / 2, 15f, color, 1, 2)
    }

    private fun skyStrip(app: NojumApp, t: TodayInfo): Node {
        fun tile(icon: String, title: String, value: String, col: Int, id: String) = cleanCard(Custom(78f) { g, w, h ->
            Icons.draw(g, icon, w - 10f, 14f, 20f, col, 1.8f)
            // v12: on narrow tiles the title moves under the icon instead of being squeezed beside it
            if (g.textWidth(title, 11.5f, 1) <= w - 26f) g.text(title, w - 26f, 14f, 11.5f, Theme.TEXT3, 1, 1)
            else g.textFit(title, w, 34f, w, 11.5f, Theme.TEXT3, 1, 1)
            // v12.0.3: plain-Persian values are longer («ماه رو به کامل شدن») → up to two wrapped lines, never cut
            if (g.textWidth(value, 14f, 2) <= w) g.text(value, w, 58f, 14f, Theme.TEXT, 1, 2)
            else { var sz = 13f; var ls = g.wrap(value, w, sz, 2); while (ls.size > 2 && sz > 9.5f) { sz -= .5f; ls = g.wrap(value, w, sz, 2) }
                val lh = Theme.ts(sz) * 1.3f; val y0 = 60f - lh * (ls.size.coerceAtMost(2) - 1) / 2f
                for ((i, l) in ls.take(2).withIndex()) g.textFit(l, w, y0 + i * lh, w, sz, Theme.TEXT, 1, 2, .8f) }
        }, 12f) { openOr(app, id, title) }
        return Row(listOf(
            tile("moon", "ماه", "${t.moonPhaseName.substringBefore(" (")}، ${Fa.d((t.moonIllum * 100).toInt())}٪", Theme.accent, "moonring"),
            tile("book", "مکارم (سنتی)", t.saadNahsFa.substringAfterLast("مکارم: ").trim().ifEmpty { "—" }, Theme.TEXT2, "saad122"),
            tile("clock", "ساعت کوکب", t.planetaryHourFa.substringBefore('·').trim().ifEmpty { "—" }, Theme.accent2, "hourwheel")), gap = 10f)
    }

    fun goTo(app: NojumApp) {
        val s = app.s; val c = cal; val d0 = Tri.ymd(s, c, selJdn)
        var y = d0[0]; var m = d0[1]; var d = d0[2]
        val base = 1; val span = when (c) { 0 -> 2999; 1 -> 2999; else -> 3999 }   // v12.0.9: was a 300-year window
        val years = (base..base + span).map { Fa.d(it) }
        val names = (1..12).map { Tri.monthName(c, it) }
        val row = Row(listOf(WheelPicker((1..31).map { Fa.d(it) }, d - 1) { d = it + 1 }, WheelPicker(names, m - 1) { m = it + 1 }, WheelPicker(years, (y - base).coerceIn(0, span)) { y = it + base }), floatArrayOf(1f, 1.6f, 1.2f), gap = 6f)
        app.showDialog(Dialog("برو به تاریخ (${Tri.calName[c]})", row, listOf("برو" to {
            val len = Tri.monthLen(s, c, y, m); selJdn = Tri.monthStart(s, c, y, m) + d.coerceIn(1, len) - 1; shownY = y; shownM = m; app.rebuild() }, "انصراف" to {})))
    }
}

/** v12: never ellipsizes. Returns [s] unchanged when it fits; otherwise drops trailing «·»/«،» segments (whole clauses, never mid-word). */
fun G2.fitText(s: String, maxW: Float, size: Float, weight: Int = 0): String {
    var t = if (textWidth(s, size, weight) > maxW) Fa.hShort(s) else s
    while (textWidth(t, size, weight) > maxW) { val i = maxOf(t.lastIndexOf(" · "), t.lastIndexOf("، ")); if (i <= 0) break; t = t.substring(0, i).trim() }
    return t
}
/** v12: single line that fits [maxW]: shrinks down to [minK]×size; if still too wide, drops trailing «·»/«،» clauses. Never «…». */
fun G2.textFit(s0: String, x: Float, y: Float, maxW: Float, size: Float, color: Int, align: Int = 1, weight: Int = 0, minK: Float = .74f) {
    // v13.1.7: a full honorific Hijri month name that does not fit falls back to its short name (محرّم الحرام → محرم) first
    val s = if (textWidth(s0, size * minK, weight) > maxW) Fa.hShort(s0) else s0
    var sz = size; while (sz > size * minK && textWidth(s, sz, weight) > maxW) sz -= .25f
    // v13.1.7: before a clause is dropped the line may shrink a little further (down to 62 %); a word never runs past maxW
    if (textWidth(s, sz, weight) > maxW) { var z = sz; while (z > size * .62f && textWidth(s, z, weight) > maxW) z -= .25f; if (textWidth(s, z, weight) <= maxW) sz = z }
    val t = if (textWidth(s, sz, weight) > maxW) fitText(s, maxW, sz, weight) else s
    if (textWidth(t, sz, weight) > maxW) { var z = sz; while (z > 6f && textWidth(t, z, weight) > maxW) z -= .25f; sz = z }
    text(t, x, y, sz, color, align, weight)
}
/** v13.1.7 «به خط دوم برود، حذف نشود»: lays [s] out in at most [maxLines] lines — one line shrunk down to [minK]×size when that
 *  fits, otherwise wrapped at unit boundaries (NoBreak: dates, times and number+unit never split, no orphan word). Nothing is
 *  dropped unless even [maxLines] lines at [minK] cannot hold it (then the last line is fitted). [draw] false = measure only.
 *  Returns the block height; lines are drawn from [yTop] downwards. */
fun G2.textBlock(s: String, x: Float, yTop: Float, maxW: Float, size: Float, color: Int, align: Int = 1, weight: Int = 0,
                 maxLines: Int = 2, minK: Float = .8f, lh: Float = 1.28f, draw: Boolean = true): Float {
    var sz = size; while (sz > size * minK && textWidth(s, sz, weight) > maxW) sz -= .25f
    val lines: List<String> = if (textWidth(s, sz, weight) <= maxW) listOf(s) else {
        sz = size * minK.coerceAtLeast(.85f).coerceAtMost(1f)
        var ls = NoBreak.wrapUnits(NoBreak.protect(s).split(' '), maxW) { textWidth(it, sz, weight) }
        while (ls.size > maxLines && sz > size * minK) { sz -= .25f; ls = NoBreak.wrapUnits(NoBreak.protect(s).split(' '), maxW) { textWidth(it, sz, weight) } }
        if (ls.size > maxLines) ls.take(maxLines - 1) + ls.drop(maxLines - 1).joinToString(" ") else ls
    }
    val step = Theme.ts(sz) * lh
    if (draw) for ((i, l) in lines.withIndex()) { val y = yTop + step * (i + .5f)
        if (textWidth(l, sz, weight) > maxW) textFit(l, x, y, maxW, sz, color, align, weight, .9f) else text(l, x, y, sz, color, align, weight) }
    return step * lines.size
}
/** v12: font size (≤ size, ≥ minK×size) at which [s] fits [maxW]. */
fun G2.fitSize(s: String, maxW: Float, size: Float, weight: Int = 0, minK: Float = .7f): Float { var sz = size; while (sz > size * minK && textWidth(s, sz, weight) > maxW) sz -= .25f; return sz }
