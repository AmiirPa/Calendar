package ir.nojum.calendar.gfx.ui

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
    fun todayJdn(s: Settings, now: Long): Int { val z = zone(s); val off = z.rules.getOffset(java.time.Instant.ofEpochMilli(now)).totalSeconds / 60; return CalMath.jdnOfMillis(now, off) }
    /** Cached day info, or null while it is computed on a worker thread (the UI redraws when it lands). */
    fun get(s: Settings, jdn: Int): TodayInfo? {
        // review N-M7: the key covers every input of the day data (place, zone, all prayer preferences, hijri method)
        val k = "${s.lat},${s.lon},${zone(s).id},${s.kv.int("prayer.method", 0)},${ir.nojum.calendar.gfx.data.Real.prayerSettings.hashCode()},${s.kv.float("place.elev", 0f)},${s.hijriMethod},${ir.nojum.calendar.gfx.data.Terms.on},${ir.nojum.calendar.cal.Hijri.userAdjustDays}"
        if (k != key) { key = k; m.clear() }
        m[jdn]?.let { return it }
        // review 1-M4/2-M4: inputs captured with the key; a worker started for an older key never writes into the new cache;
        // a bounded pool instead of one thread per day
        val pk = "$k#$jdn"
        if (pending.add(pk)) { val lat = s.lat.toDouble(); val lon = s.lon.toDouble(); val z = zone(s).id; val ms = noonMs(s, jdn)
            exec.execute {
                try { val r = Providers.today.today(ms, lat, lon, z); if (key == k) m[jdn] = r } catch (_: Throwable) {}
                finally { pending.remove(pk); Ui.cacheGen++; Ui.frame(); Ui.poke?.invoke() } } }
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
    /** extra-occasion rows of the day without the ones that already appear among the official occasions — v13.1.4: compared by
     *  meaning (OccNorm.key: «تولد امام جواد (ع)» = «ولادت حضرت امام جواد(ع)», «عاشورای حسینی (تعطیل)» = «عاشورای حسینی»), not by exact title. */
    fun extraDay(jdn: Int): List<Occasion> { val r = ExtraOccasions.of(jdn); if (r.isEmpty()) return r; val t = events(jdn).map { ir.nojum.calendar.cal.OccNorm.key(it.title) }.toHashSet(); return r.filter { ir.nojum.calendar.cal.OccNorm.key(it.title) !in t } }
    fun weekendCol(c: Int, wd: Int) = (wk[c.coerceIn(0, 2)] shr wd) and 1 == 1
    fun weekend(c: Int, jdn: Int): Boolean = weekendCol(c, CalMath.weekdaySat0(jdn))
    /** Day off in calendar [c]: its own weekend, or a holiday of that calendar's culture. */
    fun holidayIn(c: Int, jdn: Int): Boolean = weekend(c, jdn) || eventsFor(c, jdn).any { it.holiday }
    /** «تعطیل» when a holiday occasion falls on the day, «آخر هفته» for a plain weekend day. */
    fun offLabel(c: Int, jdn: Int): String = if (eventsFor(c, jdn).any { it.holiday }) "تعطیل" else "آخر هفته"
    fun fmt(s: Settings, c: Int, jdn: Int): String { val d = ymd(s, c, jdn); return "${Fa.d(d[2])} ${monthName(c, d[1])} ${Fa.d(d[0])}" }
    fun kindColor(o: Occasion): Int = Holi.color(o)
    val kindName = listOf("مناسبت شمسی", "مناسبت قمری", "مناسبت میلادی", "نجومی", "تکمیلی")
}

/** Weekday zikr (Saturday first). Widely published devotional list; shown as «منقول». */
object Zikr {
    val DAYS = listOf("یا رَبَّ العالَمین", "یا ذَا الجَلالِ وَ الاِکرام", "یا قاضِیَ الحاجات", "یا اَرحَمَ الرّاحِمین", "یا حَیُّ یا قَیّوم",
        "لا اِلهَ اِلَّا اللهُ المَلِکُ الحَقُّ المُبین", "اَللّهُمَّ صَلِّ عَلی مُحَمَّدٍ وَ آلِ مُحَمَّد وَ عَجِّل فَرَجَهُم")
    const val SOURCE = "منقول · اذکار ایام هفته (کتب ادعیه)"
}

/** Segmented control (minimal, see [SegPaint]). */
class Seg(val tabs: List<String>, var selected: Int, val size: Float = 13f, val onSelect: (Int) -> Unit) : Node(), FullSpan {
    override fun hit(px: Float, py: Float) = px >= 0f && py >= -4f && px <= w && py <= h + 4f   // 48 dp touch target
    private val ind = M3.Motion.fastSpatial(selected.toFloat())
    override fun measure(width: Float): Float { w = width; h = 40f; return h }
    override fun draw(g: G2) {
        ind.target = selected.toFloat(); SegPaint.draw(g, w, h, tabs, ind.step(), size); if (abs(ind.vel) > .01f) Ui.frame()
    }
    override fun onTouch(e: TouchEvent): Boolean {
        if (e.type == Ev.UP) { val i = ((w - e.x) / (w / tabs.size)).toInt().coerceIn(0, tabs.size - 1); if (i != selected) { selected = i; Ui.haptic(); onSelect(i) } }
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

    fun nowMinutes(app: NojumApp): Int { val z = DayCache.zone(app.s); val t = java.time.Instant.ofEpochMilli(app.nowMs()).atZone(z); return t.hour * 60 + t.minute }
    val shortPrayer = listOf("صبح", "طلوع", "ظهر", "غروب", "مغرب", "نیمه‌شب")

    /** v12.4 (review N-H1): the local day the home was last built for (set by Home13.build); the host rebuilds when it changes. */
    @Volatile var builtJdn = 0



    // ---------------------------------------------------------------- prayer card
    /** review UI-C2 (v12.2): short method names in the SAME order as cal.PrayerMethod (TEHRAN, JAFARI, MWL, ISNA, EGYPT, MAKKAH, KARACHI). */
    val METHOD_SHORT = listOf("ژئوفیزیک تهران", "لوا (قم)", "رابطه‌ی جهان اسلام", "ISNA", "مصر", "ام‌القری", "کراچی")
    val shortPrayer7 = listOf("صبح", "طلوع", "ظهر", "غروب", "مغرب", "عشا", "نیمه‌شب")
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



    fun shiftMonth(app: NojumApp, k: Int) { var m = shownM + k; var y = shownY; if (m < 1) { m = 12; y-- }; if (m > 12) { m = 1; y++ }; shownY = y; shownM = m; app.rebuild() }


    fun legend(app: NojumApp): Node {
        val s = app.s; val start = Tri.monthStart(s, cal, shownY, shownM); val len = Tri.monthLen(s, cal, shownY, shownM)
        var hol = 0; val kinds = IntArray(5)
        for (j in start until start + len) { val ev = Tri.eventsFor(cal, j); if (ev.any { it.holiday }) hol++; for (o in ev) if (!o.holiday) kinds[o.kind.coerceIn(0, 3)]++; kinds[4] += Tri.extraFor(cal, j).size }
        val items = ArrayList<Pair<String, Int>>()
        items += "تعطیل رسمی (${Fa.d(hol)})" to Holi.holiday(); items += "آخر هفته" to Holi.weekend()
        for (k in 0..4) if (kinds[k] > 0) items += "${Tri.kindName[k]} (${Fa.d(kinds[k])})" to Holi.dot(if (k == 4) 5 else k + 1)
        return Chips(items)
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
            // review 2-L10: right = previous (›), left = next (‹)
            g.save(); g.translate(w - 20f, h / 2); g.rotate(180f); Icons.draw(g, "chevron", 0f, 0f, 18f, Theme.TEXT2, 2f); g.restore()
            Icons.draw(g, "chevron", 20f, h / 2, 18f, Theme.TEXT2, 2f)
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
                init { if (isToday) cardFill = { M3.c.primaryContainer } }   // today's week card: soft accent tint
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
            // review 2-L10: right = previous (›), left = next (‹)
            g.save(); g.translate(w - 16f, 50f); g.rotate(180f); Icons.draw(g, "chevron", 0f, 0f, 20f, Theme.TEXT2, 2f); g.restore()
            Icons.draw(g, "chevron", 16f, 50f, 20f, Theme.TEXT2, 2f)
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
        else if (ev.isNotEmpty()) for (o in ev) items += ListItem(ir.nojum.calendar.gfx.data.Terms.plain(o.title), ExtraOccList.detail(o), chevron = true) { ExtraOccList.open(app, o) }.also { it.tag = OccTag.of(o) }   // category tag on the title row
        if (rz.isNotEmpty()) items += ExtraOccList.of(app, rz, if (compact) 3 else 25)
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
        GlassCard.clean(g, 0f, 2f, w, h - 4f, (h - 4f) / 2, M3.c.surfaceContainerHigh)   // soft tonal pill
        val tw = g.textWidth(label, 15f, 2); val total = tw + 30f
        Icons.draw(g, icon, w / 2 + total / 2 - 11f, h / 2, 20f, color, 2f)
        g.text(label, w / 2 + total / 2 - 28f, h / 2, 15f, color, 1, 2)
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
    var t = s
    while (textWidth(t, size, weight) > maxW) { val i = maxOf(t.lastIndexOf(" · "), t.lastIndexOf("، ")); if (i <= 0) break; t = t.substring(0, i).trim() }
    return t
}
/** v12: single line that fits [maxW]: shrinks down to [minK]×size; if still too wide, drops trailing «·»/«،» clauses. Never «…». */
fun G2.textFit(s: String, x: Float, y: Float, maxW: Float, size: Float, color: Int, align: Int = 1, weight: Int = 0, minK: Float = .74f) {
    var sz = size; while (sz > size * minK && textWidth(s, sz, weight) > maxW) sz -= .25f
    val t = if (textWidth(s, sz, weight) > maxW) fitText(s, maxW, sz, weight) else s
    text(t, x, y, sz, color, align, weight)
}
/** v12: font size (≤ size, ≥ minK×size) at which [s] fits [maxW]. */
fun G2.fitSize(s: String, maxW: Float, size: Float, weight: Int = 0, minK: Float = .7f): Float { var sz = size; while (sz > size * minK && textWidth(s, sz, weight) > maxW) sz -= .25f; return sz }
