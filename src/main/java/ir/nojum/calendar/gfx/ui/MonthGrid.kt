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
    val PALETTE_NAMES = listOf("قرمز M3 (پیش‌فرض)", "قرمز", "قرمز روشن", "زرشکی", "نارنجی", "بنفش", "آبی")
    /** Dot types: holiday, solar/national, lunar/religious, gregorian/international, astronomical, extra, personal. */
    val TYPES = listOf("تعطیل رسمی", "ملی و شمسی", "مذهبی (قمری)", "میلادی و جهانی", "نجومی", "تکمیلی", "شخصی")
    private fun kv() = Settings.last?.kv
    private fun aa(c: Int, bg: Int): Int { var x = c or 0xFF000000.toInt(); var i = 0
        while (M3.contrast(x, bg) < 4.5 && i < 14) { x = C.mix(x, if (Theme.isLight) 0xFF000000.toInt() else -1, .12f); i++ }; return x }
    /** Holiday numerals / labels. */
    fun holiday(): Int { val m = M3.c; val pick = kv()?.int("hol.color", 0) ?: 0; return if (pick == 0) m.holiday else aa(pick, m.tile) }
    /** Weekend numerals (default = the holiday colour). */
    fun weekend(): Int { val m = M3.c; val pick = kv()?.int("hol.wkColor", 0) ?: 0; return if (pick == 0) holiday() else aa(pick, m.tile) }
    fun tint(): Boolean = kv()?.bool("hol.tint", true) ?: true
    /** review 2-H3: the HCT solves are cached per colour scheme (they cost ~60 µs each and ran for every cell on every frame). */
    private val dotCache = HashMap<Int, Int>(); private var dotScheme: Any? = null
    private fun defDot(t: Int): Int { val sc = M3.c; if (sc !== dotScheme) { dotCache.clear(); dotScheme = sc }
        return dotCache.getOrPut(t * 2 + (if (Theme.isLight) 1 else 0)) { defDot0(t) } }
    private fun defDot0(t: Int): Int { val dk = !Theme.isLight; return when (t) {
        0 -> holiday(); 1 -> M3.hct(255.0, 50.0, if (dk) 75.0 else 45.0); 2 -> M3.hct(150.0, 48.0, if (dk) 75.0 else 42.0)
        3 -> M3.hct(305.0, 44.0, if (dk) 75.0 else 45.0); 4 -> M3.c.sun; 5 -> M3.hct(195.0, 40.0, if (dk) 75.0 else 42.0); else -> M3.c.tertiary } }
    fun dot(t: Int): Int { val pick = kv()?.int("dot.k$t", 0) ?: 0; return if (pick == 0) defDot(t) else pick or 0xFF000000.toInt() }
    fun typeOf(o: Occasion): Int = when { o.holiday -> 0; o.kind == 0 -> 1; o.kind == 1 -> 2; o.kind == 2 -> 3; o.kind == 3 -> 4; o.kind == 4 -> 5; else -> 6 }
    /** review 1-H1 (kw.on / kw.list, Settings › رنگ واژه‌ها): a keyword colour («شهادت» red, «ولادت» green …) wins over the type colour. */
    fun color(o: Occasion): Int = (if (o.kind != 3) try { kwColor?.invoke(o.title) } catch (_: Throwable) { null } else null)?.let { aa(it, M3.c.tile) } ?: dot(typeOf(o))
    @JvmStatic @Volatile var kwColor: ((String) -> Int?)? = null
}

/**
 * v13.1 month grid: a real pager — a horizontal drag inside the grid moves the month (RTL: dragging right shows the NEXT month
 * coming from the left), the neighbour month peeks, release snaps with a spring (velocity or 25 % of the width decides), the
 * gesture is direction-locked (vertical drags still scroll the page; section swipes never start inside the grid). The selected
 * day glides between cells and its shape morphs circle → cookie with a colour fade; holidays carry a red numeral + tinted shape.
 */
class MonthGrid(val app: NojumApp, val today: Int, val top: Float, val rowH: Float, val onHeaderTap: (Float, Float) -> Unit) : Node() {
    private val s = app.s; private val c = CleanHome.cal
    private fun months(k: Int): IntArray { var m = CleanHome.shownM + k; var y = CleanHome.shownY; while (m < 1) { m += 12; y-- }; while (m > 12) { m -= 12; y++ }; return intArrayOf(y, m) }
    private fun rowsOf(y: Int, m: Int): Int { val st = Tri.monthStart(s, c, y, m); val len = Tri.monthLen(s, c, y, m); val lead = Math.floorMod(CalMath.weekdaySat0(st) - s.weekStart.coerceIn(0, 2), 7); return (lead + len + 6) / 7 }
    override fun measure(width: Float): Float { w = width; val ym = months(0); h = top + rowsOf(ym[0], ym[1]) * rowH + 8f; return h }

    companion object {
        /** Pager offset (dp, + = dragged right) and its settle spring; selection glide state survives the rebuild after a tap. */
        private var off = 0f; private val snap = Spring(0f, 450f, 2f * .9f * kotlin.math.sqrt(450f));   /* v13.1.6: velocity spring, ζ .9, settles in ~220 ms */ private var settling = false; private var target = 0f
        private var selFrom = 0; private var selTo = 0; private val selK = M3.Motion.spatial(1f)
        private val phaseCache = java.util.concurrent.ConcurrentHashMap<String, Map<Int, Int>>()
        private val phasePending = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        /** review 2-H2: true while the pager is off-centre or settling — a tap then must not map to a cell. */
        private var dragAny = false
        @JvmStatic val isMoving: Boolean get() = off != 0f || settling
        /** review 2-H2: a pager left off-centre (e.g. after a rebuild mid-gesture) is reset instead of drawing forever. */
        @JvmStatic fun resetPager() { dragAny = false; off = 0f; settling = false; target = 0f; snap.snap(0f) }
    }
    /** review 2-L3: Moon quarters are computed on a worker (not inside draw), keyed by zone + month, then the grid redraws. */
    private fun phases(start: Int, len: Int): Map<Int, Int> {
        val z = DayCache.zone(s); val key = "${z.id}|$start|$len"
        phaseCache[key]?.let { return it }
        if (phasePending.add(key)) Thread({
            try { if (phaseCache.size > 24) phaseCache.clear()
                val g = CalMath.jdnToGregorian(start)
                val t0 = java.time.LocalDate.of(g[0], g[1], g[2]).atStartOfDay(z).toInstant().toEpochMilli()
                phaseCache[key] = try { ir.nojum.calendar.astro.Lunar.phases(t0, t0 + len * 86_400_000L).associate { p ->
                    val o = ir.nojum.calendar.core.AppTime.offsetSec(z, p.epochMs) / 60; CalMath.jdnOfMillis(p.epochMs, o) to p.type.ordinal } } catch (_: Throwable) { emptyMap() }
            } finally { phasePending.remove(key); Ui.dataChanged() }
        }, "phases").apply { isDaemon = true; priority = Thread.MIN_PRIORITY; start() }
        return emptyMap()
    }

    /** perf: the header title string was rebuilt (month name + Persian digits) on every frame of a swipe */
    private var titleKey = 0L; private var titleStr = ""
    private fun title(y: Int, mo: Int): String {
        val k = ((y.toLong() * 13 + mo) * 3 + c) * 2 + (if (Fa.persian) 1 else 0)
        if (k != titleKey || titleStr.isEmpty()) { titleStr = "${Tri.monthName(c, mo)} ${Fa.d(y)}"; titleKey = k }
        return titleStr
    }

    override fun draw(g: G2) {
        if (settling && Motion.effective() == Motion.OFF) snap.snap(target)   // v13.1.6: no settle animation with motion off / reduce motion / saver
        if (settling) { snap.target = target; off = snap.step()
            if (abs(off - target) < .6f && abs(snap.vel) < 5f) { settling = false
                // review 2-L1: draw this frame normally (no blank frame) and switch the month right after it
                if (target != 0f) { val k = if (target > 0f) 1 else -1; target = 0f; off = 0f; snap.snap(0f); CleanHome.shiftMonth(app, k) } else off = 0f } }   // rebuild only clears the screens; this frame goes on with the new month at off = 0
        else if (!dragAny && off != 0f) { target = 0f; snap.snap(off); settling = true }   // review 2-H2: never stay half-dragged
        val m = M3.c
        g.exact { e ->
            // header row (title + «today» + prev / next) stays put
            val ym = months(0)
            e.textFit(title(ym[0], ym[1]), w - 6f, 26f, w - 190f, M3.T.TITLE_L, m.onSurface, 1, 3)
            val tw = e.textWidth("امروز", M3.T.LABEL_L, 3) + 52f
            // v13.1.7: Hijri month sub-line — «ماه حرام» badge (Quran 9:36) and the month's length (29 / 30 days)
            if (c == 1) HijriMarks.header(s, ym[0], ym[1]).let { sub -> if (sub.isNotEmpty()) { var x = w - 6f
                for ((txt, hot) in sub) { val sz = M3.T.LABEL_M; val pw = e.textWidth(txt, sz, 3) + 18f
                    e.rrect(x - pw, 50f, pw, 24f, 12f, if (hot) m.tertiaryContainer else m.surfaceContainerHigh)
                    e.text(txt, x - pw / 2, 62f, sz, if (hot) m.onTertiaryContainer else m.onSurfaceVariant, 0, 3); x -= pw + 6f } } }
            e.rrect(0f, 8f, tw, 40f, 20f, m.primary); Icons.draw(e, "today2", tw - 22f, 28f, 20f, m.onPrimary); e.text("امروز", tw - 36f, 28f, M3.T.LABEL_L, m.onPrimary, 1, 3)
            for (k in 0..1) { val cx = if (k == 0) tw + 26f else tw + 70f; e.circle(cx, 28f, 20f, m.surfaceContainerHigh)
                if (k == 1) { e.save(); e.translate(cx, 28f); e.rotate(180f); Icons.draw(e, "chevron", 0f, 0f, 24f, m.onSurface); e.restore() } else Icons.draw(e, "chevron", cx, 28f, 24f, m.onSurface) }
            val cw = w / 7f; val ws = s.weekStart.coerceIn(0, 2)
            for (k in 0 until 7) { val wd = (ws + k) % 7; val x = w - (k + 1) * cw; val we = Tri.weekendCol(c, wd)
                e.text(Fa.weekdays[wd].take(1), x + cw / 2, top - 14f, M3.T.LABEL_L, if (we) Holi.weekend() else m.onSurfaceVariant, 0, 3) }
            // review 2-L1: while paging, clip to the taller of the two months so a 6th row does not pop in at the end
            val nbRows = if (off != 0f) months(if (off > 0f) 1 else -1).let { rowsOf(it[0], it[1]) } else 0
            val clipH = max(h - top + 4f, top + max(rowsOf(ym[0], ym[1]), nbRows) * rowH + 8f - top + 4f)
            e.save(); e.clipRect(0f, top - 4f, w, clipH)
            if (off != 0f) { val nb = if (off > 0f) 1 else -1; e.save(); e.translate(off - nb * w, 0f); grid(e, months(nb), cw, false); e.restore() }
            e.save(); e.translate(off, 0f); grid(e, ym, cw, true); e.restore()
            e.restore()
        }
        if (settling || off != 0f) Ui.frame()
    }

    private fun grid(e: G2, ym: IntArray, cw: Float, main: Boolean) {
        val m = M3.c; val y = ym[0]; val mo = ym[1]
        val start = Tri.monthStart(s, c, y, mo); val len = Tri.monthLen(s, c, y, mo); val ws = s.weekStart.coerceIn(0, 2)
        val lead = Math.floorMod(CalMath.weekdaySat0(start) - ws, 7); val rows = (lead + len + 6) / 7
        val ph = phases(start, len); val sec = if (c == 0) 2 else 0
        for (r in 1 until rows) e.rect(4f, top + r * rowH, w - 8f, 1f, C.a(m.outlineVariant, .5f))
        fun pos(j: Int): FloatArray { val p = lead + (j - start); return floatArrayOf(w - (p % 7 + .5f) * cw, top + (p / 7) * rowH + 22f) }
        val tint = Holi.tint(); val hc = Holi.holiday(); val shR = minOf(cw * .42f, 19f)
        // selection: M3E tonal cookie9 (secondaryContainer) on the selected day; today is the filled primary cookie12
        if (main && CleanHome.selJdn in start until start + len && CleanHome.selJdn != today) {
            if (CleanHome.selJdn != selTo) { selFrom = CleanHome.selJdn; selTo = CleanHome.selJdn; selK.snap(1f); selK.target = 1f }   // 13.2.1: no glide/morph (non-astro motion removed): the tonal cookie appears at once
            val k = selK.step().coerceIn(-.1f, 1.1f); val a = pos(selFrom); val b = pos(selTo)
            val sx = a[0] + (b[0] - a[0]) * k; val sy = a[1] + (b[1] - a[1]) * k
            e.fillPath(Shapes.morph("circle", "cookie9", k, sx, sy, shR), C.a(m.secondaryContainer, (.35f + .65f * k).coerceIn(0f, 1f)))
            if (abs(selK.vel) > .01f || k < .999f) Ui.frame()
        }
        for (i in 0 until len) {
            val jdn = start + i; val pp = pos(jdn); val cx = pp[0]; val cy = pp[1]
            val isT = jdn == today; val isS = main && jdn == CleanHome.selJdn
            val ev = Tri.eventsFor(c, jdn); val offHol = ev.any { it.holiday }; val wk = Tri.weekend(c, jdn)
            if (isT) e.fillPath(Shapes.cached("cookie12", cx, cy, shR), m.primary)
            else if (offHol && tint && !isS) e.fillPath(Shapes.cached("circle", cx, cy, shR), C.a(hc, if (Theme.isLight) .14f else .22f))
            val nc = if (isT) m.onPrimary else if (isS) m.onSecondaryContainer else if (offHol) hc else if (wk) Holi.weekend() else m.onSurface
            // v13.1.7: the today number stays inside its cookie shape at large font scales (it touched the edge at 1.3×)
            val nsz = if (isT) e.fitSize(Fa.d(i + 1), shR * 1.5f, M3.T.TITLE_M + 1f, 1, .7f) else M3.T.TITLE_M + 1f
            e.text(Fa.d(i + 1), cx, cy, nsz, nc, 0, if (offHol || isT) 1 else 3)
            val sd = Tri.ymd(s, sec, jdn); val sl = if (sd[2] == 1 || i == 0) "${Fa.d(sd[2])} ${Tri.monthName(sec, sd[1])}" else Fa.d(sd[2])
            e.textFit(sl, cx, cy + 25f, cw - 4f, M3.T.LABEL_S, if (offHol || wk) C.a(hc, .8f) else Theme.TEXT3, 0, 0)
            // occasion dots by type (≤ 3, centred under the secondary date)
            val types = (ev.map { Holi.typeOf(it) } + (if (Tri.extraFor(c, jdn).isNotEmpty()) listOf(5) else emptyList())).distinct().take(3)
            val dx0 = cx + (types.size - 1) * 3.5f
            for ((k, t) in types.withIndex()) e.circle(dx0 - k * 7f, cy + 37f, 2.4f, Holi.dot(t))
            ph[jdn]?.let { q -> PhaseIcon.draw(e, cx + cw * .36f, cy - 15f, 4.5f, q, m.onSurfaceVariant) }
        }
    }

    // ---- review H2: accessibility — month title, «امروز», previous / next month and one element per day cell with the full date
    override fun semantics(o: SemOut): Boolean {
        val ym = months(0); o.text("${Tri.monthName(c, ym[1])} ${Fa.d(ym[0])}", 190f, 4f, w - 190f, 44f, heading = true)
        val tw = (Measure.g?.textWidth(Sem.TODAY, M3.T.LABEL_L, 3) ?: 60f) + 52f
        o.button(Sem.TODAY, 0f, 4f, tw, 48f, tapX = tw / 2, tapY = 28f)
        o.button(Sem.PREV_MONTH, tw + 4f, 4f, 44f, 48f, tapX = tw + 26f, tapY = 28f)
        o.button(Sem.NEXT_MONTH, tw + 48f, 4f, 44f, 48f, tapX = tw + 70f, tapY = 28f)
        if (off != 0f || settling) return true
        val y = ym[0]; val mo = ym[1]; val start = Tri.monthStart(s, c, y, mo); val len = Tri.monthLen(s, c, y, mo); val ws = s.weekStart.coerceIn(0, 2)
        val lead = Math.floorMod(CalMath.weekdaySat0(start) - ws, 7); val cw = w / 7f; val sec = if (c == 0) 2 else 0
        for (i in 0 until len) { val jdn = start + i; val p = lead + i; val cx = w - (p % 7 + 1) * cw; val cy = top + (p / 7) * rowH
            val sd = Tri.ymd(s, sec, jdn); val ev = Tri.eventsFor(c, jdn)
            val parts = ArrayList<String>()
            parts += "${Fa.weekdays[CalMath.weekdaySat0(jdn)]} ${Fa.d(i + 1)} ${Tri.monthName(c, mo)} ${Fa.d(y)}"
            parts += "${Fa.d(sd[2])} ${Tri.monthName(sec, sd[1])} ${Fa.d(sd[0])}"
            if (jdn == today) parts += Sem.TODAY
            if (ev.any { it.holiday } || Tri.weekend(c, jdn)) parts += Sem.HOLIDAY
            ev.take(3).forEach { parts += it.title }
            o.button(parts.joinToString(Sem.SEP), cx, cy, cw, rowH, role = Sem.CELL, selected = jdn == CleanHome.selJdn) }
        return true }

    // ---- gestures: tap (cells / header) and the direction-locked horizontal pager
    private var dx0 = 0f; private var dy0 = 0f; private var paging = false; private var decided = false; private var lastX = 0f; private var lastT = 0L; private var vx = 0f
    private var off0 = 0f; private var moved = false; private var wasMoving = false
    override fun intercept(e: TouchEvent): Boolean = false
    override fun onTouch(e: TouchEvent): Boolean {
        when (e.type) {
            // review 2-H2: a touch during the settle spring catches the page where it is (off0) instead of freezing it half-way
            Ev.DOWN -> { dx0 = e.x; dy0 = e.y; paging = false; decided = false; moved = false; lastX = e.x; lastT = e.time; vx = 0f
                wasMoving = off != 0f || settling; if (settling) { settling = false; snap.snap(off) }; off0 = off }
            Ev.MOVE -> {
                val dx = e.x - dx0; val dy = e.y - dy0
                if (abs(dx) > 8f || abs(dy) > 8f) moved = true
                // review 2-M5: direction is decided from where the finger went DOWN (dy0), and a moved finger is never a header tap
                if (!decided && dy0 > top - 30f && moved) { decided = true; paging = abs(dx) > abs(dy) || off0 != 0f; if (paging) { Ui.holdScroll = true; dragAny = true } else return false }
                if (paging) { val dt = max(1L, e.time - lastT); vx = .7f * vx + .3f * ((e.x - lastX) / dt * 1000f); lastX = e.x; lastT = e.time; off = off0 + dx; Ui.frame() }
                else if (decided) return false
            }
            Ev.UP, Ev.CANCEL -> {
                if (paging) { Ui.holdScroll = false; paging = false; dragAny = false
                    // review 2-L2: a clear fling decides first (a quick flick back cancels the page turn)
                    target = when { vx > 600f -> if (off >= 0f) w else 0f; vx < -600f -> if (off <= 0f) -w else 0f
                        off > w * .25f -> w; off < -w * .25f -> -w; else -> 0f }
                    snap.snap(off); snap.vel = vx; settling = true; if (target != 0f) Ui.haptic(); Ui.frame() }
                else if (off != 0f) { target = if (abs(off) > w / 2) sign(off) * w else 0f; snap.snap(off); settling = true; Ui.frame() }   // review 2-H2
                else if (!decided && !moved && !wasMoving && e.type == Ev.UP) onHeaderTap(e.x, e.y)
                decided = false
            }
        }
        return true
    }
}
