package ir.nojum.calendar.gfx.ui

import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.gfx.data.Occasion
import kotlin.math.*

/**
 * v13.1 calendar colours (Settings › تقویم › «رنگ تعطیلات و نقطه‌ها», applied live): official holidays and the weekend in a strong
 * red that stays AA on the card in light and dark (the M3 error tone, or the user's pick lifted to 4.5:1), an optional soft tinted
 * cell shape, and occasion dots coloured by type.
 */
object Holi {
    val PALETTE = intArrayOf(0, 0xFFD32F2F.toInt(), 0xFFE53935.toInt(), 0xFFC2185B.toInt(), 0xFFEF6C00.toInt(), 0xFF8E24AA.toInt(), 0xFF1565C0.toInt())
    val PALETTE_NAMES = listOf("قرمز (پیش‌فرض)", "قرمز", "قرمز روشن", "زرشکی", "نارنجی", "بنفش", "آبی")
    /** Dot types: holiday, solar/national, lunar/religious, gregorian/international, astronomical, extra, personal. */
    val TYPES = listOf("تعطیل رسمی", "ملی و شمسی", "مذهبی (قمری)", "میلادی و جهانی", "نجومی", "تکمیلی", "شخصی")
    private fun kv() = Settings.last?.kv
    fun aa(c: Int, bg: Int): Int { var x = c or 0xFF000000.toInt(); var i = 0
        while (M3.contrast(x, bg) < 4.5 && i < 14) { x = C.mix(x, if (Theme.isLight) 0xFF000000.toInt() else -1, .12f); i++ }; return x }
    /** Holiday numerals / labels. */
    fun holiday(): Int { val m = M3.c; val pick = kv()?.int("hol.color", 0) ?: 0; return if (pick == 0) m.holiday else aa(pick, m.tile) }
    /** Weekend numerals (default = the holiday colour). */
    fun weekend(): Int { val m = M3.c; val pick = kv()?.int("hol.wkColor", 0) ?: 0; return if (pick == 0) holiday() else aa(pick, m.tile) }
    fun tint(): Boolean = kv()?.bool("hol.tint", false) ?: false   // minimal: off by default (red numeral only)
    /** review 2-H3: the HCT solves are cached per colour scheme (they cost ~60 µs each and ran for every cell on every frame). */
    //  Only the HCT-solved types are cached (0 follows the user's holiday colour and 4 is a scheme role, both cheap and live).
    private val dotCache = java.util.concurrent.ConcurrentHashMap<Int, Int>(); @Volatile private var dotScheme: Any? = null
    private fun defDot(t: Int): Int { if (t == 0 || t == 4 || t !in 0..5) return defDot0(t)
        val sc = M3.c; if (sc !== dotScheme) { dotCache.clear(); dotScheme = sc }
        return dotCache.getOrPut(t * 2 + (if (Theme.isLight) 1 else 0)) { defDot0(t) } }
    private fun defDot0(t: Int): Int { val dk = !Theme.isLight; return when (t) {
        0 -> holiday(); 1 -> M3.hct(255.0, 50.0, if (dk) 75.0 else 45.0); 2 -> M3.hct(150.0, 48.0, if (dk) 75.0 else 42.0)
        3 -> M3.hct(305.0, 44.0, if (dk) 75.0 else 45.0); 4 -> M3.c.sun; 5 -> M3.hct(195.0, 40.0, if (dk) 75.0 else 42.0); else -> M3.c.tertiary } }
    private val DOTK = Array(8) { "dot.k$it" }   // no key string per dot per frame
    fun dot(t: Int): Int { val pick = kv()?.int(DOTK[t.coerceIn(0, 7)], 0) ?: 0; return if (pick == 0) defDot(t) else pick or 0xFF000000.toInt() }
    fun typeOf(o: Occasion): Int = when { o.holiday -> 0; o.kind == 0 -> 1; o.kind == 1 -> 2; o.kind == 2 -> 3; o.kind == 3 -> 4; o.kind == 4 -> 5; else -> 6 }
    /** review 1-H1 (kw.on / kw.list, Settings › رنگ واژه‌ها): a keyword colour («شهادت» red, «ولادت» green …) wins over the type colour. */
    fun color(o: Occasion): Int = (if (o.kind != 3) try { kwColor?.invoke(o.title) } catch (_: Throwable) { null } else null)?.let { aa(it, M3.c.tile) } ?: dot(typeOf(o))
    @JvmStatic @Volatile var kwColor: ((String) -> Int?)? = null
}

/**
 * Month shown by one month grid and its pager state. Two pagers: the calendar tab ([cal], backed by CleanHome.shownY/M) and the
 * Home «امروز» card ([home], its own month, back on today's month when the day changes) — so paging on Home never moves the
 * calendar tab and the two springs never fight.
 */
class MonthPager(private val yGet: () -> Int, private val mGet: () -> Int, private val set: (Int, Int) -> Unit, private val goToday: (NojumApp, Int) -> Unit) {
    /** Pager offset (dp, + = dragged right = the NEXT month comes in from the left, RTL) and its settle spring. */
    internal var off = 0f; internal val snap = M3.Motion.stdSpatial(0f); internal var settling = false; internal var target = 0f
    internal var dragAny = false
    /** A finger caught the page mid-settle and has not decided a direction yet: the spring must not fight it. */
    internal var held = false
    /** Selection glide (survives the rebuild after a tap). */
    internal var selFrom = 0; internal var selTo = 0; internal val selK = M3.Motion.spatial(1f)
    val y: Int get() = yGet(); val m: Int get() = mGet()
    val isMoving: Boolean get() = off != 0f || settling
    /** Year / month [k] months away from the shown one, written into [out] (no allocation). */
    fun month(k: Int, out: IntArray): IntArray { var mm = m + k; var yy = y; while (mm < 1) { mm += 12; yy-- }; while (mm > 12) { mm -= 12; yy++ }; out[0] = yy; out[1] = mm; return out }
    fun shift(app: NojumApp, k: Int) { val o = month(k, IntArray(2)); set(o[0], o[1]); app.rebuild() }
    fun today(app: NojumApp, today: Int) = goToday(app, today)
    companion object {
        @JvmStatic val cal = MonthPager({ CleanHome.shownY }, { CleanHome.shownM }, { y, m -> CleanHome.shownY = y; CleanHome.shownM = m }) { app, today ->
            CleanHome.selJdn = today; val d = Tri.ymd(app.s, CleanHome.cal, today); CleanHome.shownY = d[0]; CleanHome.shownM = d[1]; app.rebuild() }
        @JvmStatic var homeY = 0; @JvmStatic var homeM = 0; @JvmStatic var homeCal = -1; @JvmStatic var homeDay = 0
        @JvmStatic val home = MonthPager({ homeY }, { homeM }, { y, m -> homeY = y; homeM = m }) { app, today ->
            CleanHome.selJdn = today; val d = Tri.ymd(app.s, homeCal.coerceAtLeast(0), today); homeY = d[0]; homeM = d[1]; app.rebuild() }
        /** Home card: on today's month at first use, after a calendar switch and when the day changes. */
        fun syncHome(s: Settings, c: Int, today: Int) { if (homeY == 0 || homeCal != c || homeDay != today) { val d = Tri.ymd(s, c, today); homeY = d[0]; homeM = d[1]; homeCal = c; homeDay = today } }
    }
}

/**
 * v13.1 month grid: a real pager — a horizontal drag inside the grid moves the month (RTL: dragging right shows the NEXT month
 * coming from the left), the neighbour month peeks, release snaps with a spring (velocity or 25 % of the width decides), the
 * gesture is direction-locked (vertical drags still scroll the page; section swipes never start inside the grid). The selected
 * day glides between cells as a soft tonal disc; today is a soft accent circle; holidays carry a red numeral (tinted disc optional).
 * v13.1.3: used by the calendar tab and the Home card ([pager]); header = title + «امروز» + both arrows (outer ‹ next, inner › previous)
 * and a second line with the month span in the other two calendars; weekend columns carry a faint band; a tap on a day calls
 * [onDay]. Everything drawn per frame comes from a per-month model (strings, flags, dots, shapes) — no per-frame string building.
 */
class MonthGrid(val app: NojumApp, val today: Int, top0: Float, rowH0: Float, val pager: MonthPager = MonthPager.cal,
                private val c: Int = CleanHome.cal.coerceIn(0, 2), val onDay: (Int) -> Unit) : Node() {
    private val s = app.s
    private val ym0 = IntArray(2); private val ymN = IntArray(2)

    /** Everything one month needs to be drawn, built once per (calendar, month, week start, digits, content generation). */
    private class MonthModel(val c: Int, val y: Int, val m: Int, val ws: Int, val gen: Int, val wk: Int, val persian: Boolean,
                             val start: Int, val len: Int, val lead: Int, val rows: Int, val types: Array<IntArray>, val offHol: BooleanArray,
                             val wkDay: BooleanArray, val num: Array<String>, val secShort: Array<String>, val secFull: Array<String?>, val secMon: Array<String?>,
                             val titleFull: String, val titleMonth: String, val spans: List<Pair<Int, String>>) { var ph: Map<Int, Int>? = null }

    companion object {
        private val phaseCache = java.util.concurrent.ConcurrentHashMap<String, Map<Int, Int>>()
        private val phasePending = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        private val models = ArrayList<MonthModel>()
        private val WD1 by lazy { Array(7) { Fa.weekdays[it].take(1) } }
        /** True while either pager is off-centre or settling (harness / taps). */
        @JvmStatic val isMoving: Boolean get() = MonthPager.cal.isMoving || MonthPager.home.isMoving
    }
    private fun wkMask(): Int = Tri.wk[c.coerceIn(0, 2)]
    private fun model(y: Int, mo: Int): MonthModel {
        val ws = s.weekStart.coerceIn(0, 2); val gen = Ui.cacheGen; val wk = wkMask(); val p = Fa.persian
        for (k in models) if (k.c == c && k.y == y && k.m == mo && k.ws == ws && k.gen == gen && k.wk == wk && k.persian == p) return k
        if (models.size > 8) models.clear()
        val start = Tri.monthStart(s, c, y, mo); val len = Tri.monthLen(s, c, y, mo)
        val lead = Math.floorMod(CalMath.weekdaySat0(start) - ws, 7); val rows = (lead + len + 6) / 7
        val sec = if (c == 0) 2 else 0
        val types = Array(len) { IntArray(0) }; val offHol = BooleanArray(len); val wkDay = BooleanArray(len)
        val secShort = Array(len) { "" }; val secFull = arrayOfNulls<String>(len); val secMon = arrayOfNulls<String>(len)
        for (i in 0 until len) { val jdn = start + i; val ev = Tri.eventsFor(c, jdn)
            types[i] = (ev.map { Holi.typeOf(it) } + (if (Tri.extraFor(c, jdn).isNotEmpty()) listOf(5) else emptyList())).distinct().take(3).toIntArray()
            offHol[i] = ev.any { it.holiday }; wkDay[i] = Tri.weekend(c, jdn)
            val sd = Tri.ymd(s, sec, jdn); secShort[i] = Fa.d(sd[2])
            if (sd[2] == 1 || i == 0) { secFull[i] = "${Fa.d(sd[2])} ${Tri.monthName(sec, sd[1])}"; if (sd[2] == 1) secMon[i] = Tri.monthName(sec, sd[1]) } }
        // header span: the month range of the other two calendars («رجب – شعبان ۱۴۴۸ · دسامبر ۲۰۲۶ – ژانویه ۲۰۲۷»)
        // responsive pass (owner): one chip per calendar, a spaced en dash (thin spaces) between the month names
        val D = "\u2009–\u2009"
        fun span(k: Int): String { val a = Tri.ymd(s, k, start); val b = Tri.ymd(s, k, start + len - 1)
            return when { a[0] == b[0] && a[1] == b[1] -> "${Tri.monthName(k, a[1])} ${Fa.d(a[0])}"
                a[0] == b[0] -> "${Tri.monthName(k, a[1])}$D${Tri.monthName(k, b[1])} ${Fa.d(a[0])}"
                else -> "${Tri.monthName(k, a[1])} ${Fa.d(a[0])}$D${Tri.monthName(k, b[1])} ${Fa.d(b[0])}" } }
        val others = (0..2).filter { it != c }
        val md = MonthModel(c, y, mo, ws, gen, wk, p, start, len, lead, rows, types, offHol, wkDay, Array(len) { Fa.d(it + 1) }, secShort, secFull, secMon,
            "${Tri.monthName(c, mo)} ${Fa.d(y)}", Tri.monthName(c, mo), others.map { it to span(it) })
        models += md; return md
    }
    /** Responsive header and rows: [top] / [rowH] follow the type and spacing scale ([Rs]); rows never below a 48 dp touch target. */
    private val rowH0 = rowH0; var top = top0; private set; var rowH = rowH0; private set
    // month-span chips (one row, side by side; never wrapped): y, height, padding, text scale, natural width, horizontal scroll
    private var chipY = 56f; private var chipH = 24f; private var chipPad = 10f; private var chipK = 1f; private var chipGap = 8f
    private var chipsW = 0f; private var chipScroll = 0f; private var chipMax = 0f
    private fun chipFs() = M3.T.LABEL_M * chipK
    private fun chipW(e: G2, t: String) = e.textWidth(t, chipFs(), 0) + 2 * chipPad + 12f
    private fun layoutChips(md: MonthModel) {
        val g = Measure.g; val avail = w - 6f; chipK = 1f; chipPad = 10f; chipGap = 8f
        fun total() = if (g == null) 0f else md.spans.sumOf { chipW(g, it.second).toDouble() }.toFloat() + chipGap * (md.spans.size - 1)
        if (total() > avail) { chipPad = 6f; chipGap = 5f }
        while (total() > avail && chipK > .80f) chipK -= .02f
        chipsW = total(); chipMax = max(0f, chipsW - avail); chipScroll = chipScroll.coerceIn(0f, chipMax)
        chipH = max(22f, Theme.ts(chipFs()) * 1.45f + 6f)
    }
    override fun measure(width: Float): Float { w = width; pager.month(0, ym0); val md = model(ym0[0], ym0[1])
        rowH = Rs.touch(rowH0 * Rs.spaceK); layoutChips(md)
        top = chipY + chipH + 8f + Theme.ts(M3.T.LABEL_L) * 1.4f + 6f
        h = top + md.rows * rowH + 8f; return h }

    /** review 2-L3: Moon quarters are computed on a worker (not inside draw), keyed by zone + month; null while pending. */
    private fun phases(start: Int, len: Int): Map<Int, Int>? {
        val z = DayCache.zone(s); val key = "${z.id}|$start|$len"
        phaseCache[key]?.let { return it }
        if (phasePending.add(key)) Thread({
            try { if (phaseCache.size > 24) phaseCache.clear()
                val g = CalMath.jdnToGregorian(start)
                val t0 = java.time.LocalDate.of(g[0], g[1], g[2]).atStartOfDay(z).toInstant().toEpochMilli()
                phaseCache[key] = try { ir.nojum.calendar.astro.Lunar.phases(t0, t0 + len * 86_400_000L).associate { p ->
                    val o = z.rules.getOffset(java.time.Instant.ofEpochMilli(p.epochMs)).totalSeconds / 60; CalMath.jdnOfMillis(p.epochMs, o) to p.type.ordinal } } catch (_: Throwable) { emptyMap() }
            } finally { phasePending.remove(key); Ui.cacheGen++; Ui.frame(); Ui.poke?.invoke() }
        }, "phases").apply { isDaemon = true; start() }
        return null
    }

    // cell geometry (scaled with the row height so the compact Home card keeps the same proportions)
    private val numY get() = rowH * .38f
    private val shR0 get() = rowH * .36f
    // origin-centred shapes, built once per radius (the backend keeps the native path)
    private var pathR = -1f; private var todayPath: Path2? = null; private var holPath: Path2? = null
    private fun paths(r: Float) { if (r != pathR) { pathR = r; todayPath = Shapes.path("circle", 0f, 0f, r * .9f);   /* a plain disc covers more than the old scalloped shape → 10 % smaller so the secondary date under it stays clear */ holPath = Shapes.path("circle", 0f, 0f, r) } }

    private fun headerTodayW(e: G2) = e.textWidth("امروز", M3.T.LABEL_L, 3) + 52f
    override fun draw(g: G2) {
        val pg = pager
        if (pg.settling) { pg.snap.target = pg.target; pg.off = pg.snap.step()
            if (abs(pg.off - pg.target) < .6f && abs(pg.snap.vel) < 5f) { pg.settling = false
                // review 2-L1: draw this frame normally (no blank frame) and switch the month right after it
                if (pg.target != 0f) { val k = if (pg.target > 0f) 1 else -1; pg.target = 0f; pg.off = 0f; pg.snap.snap(0f); pg.shift(app, k) } else pg.off = 0f } }
        else if (pg.off != 0f && (!(pg.dragAny || pg.held) || !Ui.pointerDown)) {   // review 2-H2: never stay half-dragged (nor after a lost UP)
            pg.dragAny = false; pg.held = false; pg.target = 0f; pg.snap.snap(pg.off); pg.settling = true }
        val m = M3.c
        pg.month(0, ym0); val md = model(ym0[0], ym0[1]); val off = pg.off
        g.exact { e ->
            // header: title (start edge) + «امروز» + previous / next (end edge); month span of the other calendars under it
            val tw = headerTodayW(e)
            val room = w - 6f - (tw + 98f)
            val title = if (e.textWidth(md.titleFull, M3.T.TITLE_L * .74f, 3) <= room) md.titleFull else md.titleMonth
            e.save(); e.clipRect(tw + 98f, 0f, max(0f, room + 6f), 56f); e.textFit(title, w - 6f, 26f, room, M3.T.TITLE_L, m.onSurface, 1, 3); e.restore()
            // modern minimal: «امروز» is a soft pill — accent tint while another month (or day) is shown, tonal when already on today
            val atToday = today in md.start until md.start + md.len && CleanHome.selJdn == today
            val tb = if (atToday) m.surfaceContainerHigh else m.primaryContainer; val tf = if (atToday) m.onSurfaceVariant else m.onPrimaryContainer
            e.rrect(0f, 8f, tw, 40f, 20f, tb); Icons.draw(e, "today2", tw - 22f, 28f, 20f, tf); e.text("امروز", tw - 36f, 28f, M3.T.LABEL_L, tf, 1, 3)
            // review 2-L10: outer ‹ = next, inner › = previous (soft tonal discs)
            e.circle(tw + 26f, 28f, 20f, m.surfaceContainerHigh); Icons.draw(e, "chevron", tw + 26f, 28f, 22f, m.onSurface)
            e.circle(tw + 70f, 28f, 20f, m.surfaceContainerHigh); e.save(); e.translate(tw + 70f, 28f); e.rotate(180f); Icons.draw(e, "chevron", 0f, 0f, 22f, m.onSurface); e.restore()
            // month span of the other two calendars: two small tonal chips on ONE row (a tinted dot marks the calendar)
            e.save(); e.clipRect(0f, chipY - 1f, w, chipH + 2f); var cxr = w - 3f + chipScroll
            for ((k, t) in md.spans) { val cwp = chipW(e, t); val x0 = cxr - cwp
                e.rrect(x0, chipY, cwp, chipH, chipH / 2, m.surfaceContainerHigh)
                e.circle(cxr - chipPad - 3f, chipY + chipH / 2, 3f, Holi.dot(if (k == 1) 2 else if (k == 2) 3 else 1))
                e.text(t, cxr - chipPad - 12f, chipY + chipH / 2, chipFs(), m.onSurfaceVariant, 1, 0)
                cxr = x0 - chipGap }
            e.restore()
            val cw = w / 7f; val ws = md.ws
            for (k in 0 until 7) { val wd = (ws + k) % 7; val x = w - (k + 1) * cw; val we = Tri.weekendCol(c, wd)
                e.text(WD1[wd], x + cw / 2, top - 6f - Theme.ts(M3.T.LABEL_L) * .7f, M3.T.LABEL_L, if (we) Holi.weekend() else m.onSurfaceVariant, 0, 3) }
            // review 2-L1: while paging, clip to the taller of the two months so a 6th row does not pop in at the end
            val nb = if (off > 0f) 1 else -1
            val nm = if (off != 0f) pg.month(nb, ymN).let { model(it[0], it[1]) } else null
            val clipH = max(h - top + 4f, max(md.rows, nm?.rows ?: 0) * rowH + 12f)
            e.save(); e.clipRect(0f, top - 4f, w, clipH)
            if (nm != null) { e.save(); e.translate(off - nb * w, 0f); grid(e, nm, cw, false); e.restore() }
            e.save(); e.translate(off, 0f); grid(e, md, cw, true); e.restore()
            e.restore()
        }
        if (pg.settling || pg.off != 0f) Ui.frame()
    }

    private fun cx(md: MonthModel, i: Int, cw: Float) = w - ((md.lead + i) % 7 + .5f) * cw
    private fun cy(md: MonthModel, i: Int) = top + ((md.lead + i) / 7) * rowH + numY
    private fun grid(e: G2, md: MonthModel, cw: Float, main: Boolean) {
        val m = M3.c; val start = md.start; val len = md.len
        if (md.ph == null) md.ph = phases(start, len)
        val ph = md.ph
        // minimal: no weekend band — the weekday letter and the numerals carry the weekend colour
        // modern minimal: no row dividers — the spacing separates the weeks
        val tint = Holi.tint(); val hc = Holi.holiday(); val shR = minOf(cw * .42f, shR0, 19f); paths(shR)
        // review 2-L11: the holiday numeral is checked against the tinted shape it sits on (not the plain tile)
        val tintA = if (Theme.isLight) .14f else .22f; val hcOnTint = if (tint) Holi.aa(hc, C.mix(m.tile, hc or 0xFF000000.toInt(), tintA)) else hc
        val sel = CleanHome.selJdn; val pg = pager
        // selection: a soft tonal disc that glides from the previously selected cell
        if (main && sel in start until start + len && sel != today) {
            if (sel != pg.selTo) { pg.selFrom = if (pg.selTo in start until start + len) pg.selTo else sel; pg.selTo = sel; pg.selK.snap(0f); pg.selK.target = 1f }
            val k = pg.selK.step().coerceIn(-.1f, 1.1f); val a = pg.selFrom - start; val b = pg.selTo - start
            val sx = cx(md, a, cw) + (cx(md, b, cw) - cx(md, a, cw)) * k; val sy = cy(md, a) + (cy(md, b) - cy(md, a)) * k
            val bh = maxOf(shR * 1.8f, Theme.ts(M3.T.TITLE_M + 1f) * 1.3f + 4f); val bw = cw - 4f
            e.rrect(sx - bw / 2, sy - bh / 2, bw, bh, minOf(bh / 2, 14f), m.surfaceContainerHigh)
            if (k < .999f || abs(pg.selK.vel) > .01f) Ui.frame()
        }
        val dotY = rowH * .40f; val dotR = 2.2f; val dotGap = 6.5f
        for (i in 0 until len) {
            val jdn = start + i; val cx = cx(md, i, cw); val cy = cy(md, i)
            val isT = jdn == today; val isS = main && jdn == sel
            val offHol = md.offHol[i]; val wk = md.wkDay[i]
            // today / holiday tint: a soft rounded block around the number row (number + secondary numeral side by side)
            val bh = maxOf(shR * 1.8f, Theme.ts(M3.T.TITLE_M + 1f) * 1.3f + 4f); val bw = cw - 4f
            if (isT) e.rrect(cx - bw / 2, cy - bh / 2, bw, bh, minOf(bh / 2, 14f), m.primaryContainer)
            else if (offHol && tint && !isS) e.rrect(cx - bw / 2, cy - bh / 2, bw, bh, minOf(bh / 2, 14f), C.a(hc, tintA))
            val nc = if (isT) m.onPrimaryContainer else if (isS) m.onSurface else if (offHol) (if (tint) hcOnTint else hc) else if (wk) Holi.weekend() else m.onSurface
            // responsive pass (owner): no stacking — the day number and the small secondary date share ONE row
            // (number at the start side, the secondary numeral at the opposite corner; its month's first day in the accent)
            val nfs = M3.T.TITLE_M + 1f; val sfs = M3.T.LABEL_S * .92f
            e.text(md.num[i], cx + cw * .13f, cy, nfs, nc, 0, if (offHol || isT) 1 else 3)
            val sc = if (isT) m.onPrimaryContainer else if (offHol) hc else if (wk) Holi.weekend() else if (md.secMon[i] != null) m.primary else Theme.TEXT3
            e.textFit(md.secShort[i], cx - cw * .24f, cy + (Theme.ts(nfs) - Theme.ts(sfs)) * .28f, cw * .3f, sfs, sc, 0, if (md.secMon[i] != null) 3 else 0)
            // occasion dots by type (≤ 3, centred under the cell; category colours as the occasion tags)
            val types = md.types[i]; val dx0 = cx + (types.size - 1) * dotGap / 2
            for (k in types.indices) e.circle(dx0 - k * dotGap, cy + dotY, dotR, Holi.dot(types[k]))
            if (ph != null) ph[jdn]?.let { q -> PhaseIcon.draw(e, cx + cw * .34f, cy + dotY, 4f, q, m.onSurfaceVariant) }   // moon quarter: bottom corner, on the dots row
        }
    }

    /** Tap: «امروز», next (outer ‹), previous (inner ›), or a day cell → [onDay]. */
    private fun tap(x: Float, y: Float) {
        if (pager.isMoving) return   // review 2-H2: no taps while the pager moves
        val tw = Measure.g?.let { headerTodayW(it) } ?: 110f
        if (y < 56f) { when { x < tw -> pager.today(app, today); x < tw + 48f -> pager.shift(app, 1); x < tw + 96f -> pager.shift(app, -1) }; return }
        if (y <= top - 6f) return
        pager.month(0, ym0); val md = model(ym0[0], ym0[1])
        val cw = w / 7f; val col = ((w - x) / cw).toInt().coerceIn(0, 6); val row = ((y - top) / rowH).toInt()   // review 2-M7
        val i = row * 7 + col - md.lead
        if (i in 0 until md.len) onDay(md.start + i)
    }

    // ---- gestures: tap (cells / header) and the direction-locked horizontal pager
    private var dx0 = 0f; private var dy0 = 0f; private var paging = false; private var decided = false; private var lastX = 0f; private var lastT = 0L; private var vx = 0f
    private var off0 = 0f; private var moved = false; private var wasMoving = false
    private var chipDrag = false; private var chipS0 = 0f
    override fun intercept(e: TouchEvent): Boolean = false
    override fun onTouch(e: TouchEvent): Boolean {
        val pg = pager
        when (e.type) {
            // review 2-H2: a touch during the settle spring catches the page where it is (off0) instead of freezing it half-way
            Ev.DOWN -> { dx0 = e.x; dy0 = e.y; paging = false; decided = false; moved = false; lastX = e.x; lastT = e.time; vx = 0f
                wasMoving = pg.isMoving; if (pg.settling) { pg.settling = false; pg.snap.snap(pg.off) }; off0 = pg.off; pg.held = pg.off != 0f }
            Ev.MOVE -> {
                val dx = e.x - dx0; val dy = e.y - dy0
                if (abs(dx) > 8f || abs(dy) > 8f) moved = true
                // review 2-M5: direction is decided from where the finger went DOWN (dy0), and a moved finger is never a header tap
                // a chip row wider than the card (320 dp × font 1.3) scrolls sideways under the finger (never wraps)
                if (chipDrag || (!decided && moved && chipMax > 0f && dy0 in chipY..(chipY + chipH) && abs(dx) > abs(dy))) {
                    if (!chipDrag) { chipDrag = true; decided = true; chipS0 = chipScroll; Ui.holdScroll = true }
                    chipScroll = (chipS0 + dx).coerceIn(0f, chipMax); Ui.frame(); return true }
                if (!decided && dy0 > top - 30f && moved) { decided = true; paging = abs(dx) > abs(dy) || off0 != 0f; pg.held = false; if (paging) { Ui.holdScroll = true; pg.dragAny = true } else return false }
                if (paging) { val dt = max(1L, e.time - lastT); vx = .7f * vx + .3f * ((e.x - lastX) / dt * 1000f); lastX = e.x; lastT = e.time; pg.off = off0 + dx; Ui.frame() }
                else if (decided) return false
            }
            Ev.UP, Ev.CANCEL -> { pg.held = false
                if (chipDrag) { chipDrag = false; decided = false; Ui.holdScroll = false; return true }
                if (paging) { Ui.holdScroll = false; paging = false; pg.dragAny = false
                    // review 2-L2: a clear fling decides first (a quick flick back cancels the page turn)
                    val off = pg.off
                    pg.target = when { vx > 600f -> if (off >= 0f) w else 0f; vx < -600f -> if (off <= 0f) -w else 0f
                        off > w * .25f -> w; off < -w * .25f -> -w; else -> 0f }
                    pg.snap.snap(off); pg.snap.vel = vx; pg.settling = true; if (pg.target != 0f) Ui.haptic(); Ui.frame() }
                else if (pg.off != 0f) { pg.target = if (abs(pg.off) > w / 2) sign(pg.off) * w else 0f; pg.snap.snap(pg.off); pg.settling = true; Ui.frame() }   // review 2-H2
                else if (!decided && !moved && !wasMoving && e.type == Ev.UP) tap(e.x, e.y)
                decided = false
            }
        }
        return true
    }
}
