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
    private fun defDot(t: Int): Int { val dk = !Theme.isLight; return when (t) {
        0 -> holiday(); 1 -> M3.hct(255.0, 50.0, if (dk) 75.0 else 45.0); 2 -> M3.hct(150.0, 48.0, if (dk) 75.0 else 42.0)
        3 -> M3.hct(305.0, 44.0, if (dk) 75.0 else 45.0); 4 -> M3.c.sun; 5 -> M3.hct(195.0, 40.0, if (dk) 75.0 else 42.0); else -> M3.c.tertiary } }
    fun dot(t: Int): Int { val pick = kv()?.int("dot.k$t", 0) ?: 0; return if (pick == 0) defDot(t) else pick or 0xFF000000.toInt() }
    fun typeOf(o: Occasion): Int = when { o.holiday -> 0; o.kind == 0 -> 1; o.kind == 1 -> 2; o.kind == 2 -> 3; o.kind == 3 -> 4; o.kind == 4 -> 5; else -> 6 }
    fun color(o: Occasion) = dot(typeOf(o))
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
        private var off = 0f; private val snap = M3.Motion.stdSpatial(0f); private var settling = false; private var target = 0f
        private var selFrom = 0; private var selTo = 0; private val selK = M3.Motion.spatial(1f)
        private var phaseCache = HashMap<Long, Map<Int, Int>>()
    }
    private fun phases(start: Int, len: Int): Map<Int, Int> = phaseCache.getOrPut(start.toLong() * 100 + len) {
        if (phaseCache.size > 12) phaseCache.clear()
        val z = DayCache.zone(s); val g = CalMath.jdnToGregorian(start)
        val t0 = java.time.LocalDate.of(g[0], g[1], g[2]).atStartOfDay(z).toInstant().toEpochMilli()
        try { ir.nojum.calendar.astro.Lunar.phases(t0, t0 + len * 86_400_000L).associate { p ->
            val o = z.rules.getOffset(java.time.Instant.ofEpochMilli(p.epochMs)).totalSeconds / 60; CalMath.jdnOfMillis(p.epochMs, o) to p.type.ordinal } } catch (_: Throwable) { emptyMap() }
    }

    override fun draw(g: G2) {
        if (settling) { snap.target = target; off = snap.step()
            if (abs(off - target) < .6f && abs(snap.vel) < 5f) { settling = false
                if (target != 0f) { val k = if (target > 0f) 1 else -1; off = 0f; snap.snap(0f); CleanHome.shiftMonth(app, k); return } else off = 0f } }
        val m = M3.c
        g.exact { e ->
            // header row (title + «today» + prev / next) stays put
            val ym = months(0)
            e.textFit("${Tri.monthName(c, ym[1])} ${Fa.d(ym[0])}", w - 6f, 26f, w - 190f, M3.T.TITLE_L, m.onSurface, 1, 3)
            val tw = e.textWidth("امروز", M3.T.LABEL_L, 3) + 52f
            e.rrect(0f, 8f, tw, 40f, 20f, m.primary); Icons.draw(e, "today2", tw - 22f, 28f, 20f, m.onPrimary); e.text("امروز", tw - 36f, 28f, M3.T.LABEL_L, m.onPrimary, 1, 3)
            for ((k, cx) in listOf(tw + 26f, tw + 70f).withIndex()) { e.circle(cx, 28f, 20f, m.surfaceContainerHigh)
                if (k == 1) { e.save(); e.translate(cx, 28f); e.rotate(180f); Icons.draw(e, "chevron", 0f, 0f, 24f, m.onSurface); e.restore() } else Icons.draw(e, "chevron", cx, 28f, 24f, m.onSurface) }
            val cw = w / 7f; val ws = s.weekStart.coerceIn(0, 2)
            for (k in 0 until 7) { val wd = (ws + k) % 7; val x = w - (k + 1) * cw; val we = Tri.weekendCol(c, wd)
                e.text(Fa.weekdays[wd].take(1), x + cw / 2, top - 14f, M3.T.LABEL_L, if (we) Holi.weekend() else m.onSurfaceVariant, 0, 3) }
            e.save(); e.clipRect(0f, top - 4f, w, h - top + 4f)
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
        // selection: glides from the previously selected cell and morphs circle → cookie9 while its colour fades in
        if (main && CleanHome.selJdn in start until start + len && CleanHome.selJdn != today) {
            if (CleanHome.selJdn != selTo) { selFrom = if (selTo in start until start + len) selTo else CleanHome.selJdn; selTo = CleanHome.selJdn; selK.snap(0f); selK.target = 1f }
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
            e.text(Fa.d(i + 1), cx, cy, M3.T.TITLE_M + 1f, nc, 0, if (offHol || isT) 1 else 3)
            val sd = Tri.ymd(s, sec, jdn); val sl = if (sd[2] == 1 || i == 0) "${Fa.d(sd[2])} ${Tri.monthName(sec, sd[1])}" else Fa.d(sd[2])
            e.textFit(sl, cx, cy + 25f, cw - 4f, M3.T.LABEL_S, if (offHol || wk) C.a(hc, .8f) else Theme.TEXT3, 0, 0)
            // occasion dots by type (≤ 3, centred under the secondary date)
            val types = (ev.map { Holi.typeOf(it) } + (if (Tri.extraFor(c, jdn).isNotEmpty()) listOf(5) else emptyList())).distinct().take(3)
            val dx0 = cx + (types.size - 1) * 3.5f
            for ((k, t) in types.withIndex()) e.circle(dx0 - k * 7f, cy + 37f, 2.4f, Holi.dot(t))
            ph[jdn]?.let { q -> PhaseIcon.draw(e, cx + cw * .36f, cy - 15f, 4.5f, q, m.onSurfaceVariant) }
        }
    }

    // ---- gestures: tap (cells / header) and the direction-locked horizontal pager
    private var dx0 = 0f; private var dy0 = 0f; private var paging = false; private var decided = false; private var lastX = 0f; private var lastT = 0L; private var vx = 0f
    override fun intercept(e: TouchEvent): Boolean = false
    override fun onTouch(e: TouchEvent): Boolean {
        when (e.type) {
            Ev.DOWN -> { dx0 = e.x; dy0 = e.y; paging = false; decided = false; lastX = e.x; lastT = e.time; vx = 0f; if (settling) { settling = false } }
            Ev.MOVE -> {
                val dx = e.x - dx0; val dy = e.y - dy0
                if (!decided && e.y > top - 30f && (abs(dx) > 8f || abs(dy) > 8f)) { decided = true; paging = abs(dx) > abs(dy); if (paging) Ui.holdScroll = true else return false }
                if (paging) { val dt = max(1L, e.time - lastT); vx = .7f * vx + .3f * ((e.x - lastX) / dt * 1000f); lastX = e.x; lastT = e.time; off = dx; Ui.frame() }
                else if (decided) return false
            }
            Ev.UP, Ev.CANCEL -> {
                if (paging) { Ui.holdScroll = false; paging = false
                    target = if (off > w * .25f || vx > 600f) w else if (off < -w * .25f || vx < -600f) -w else 0f
                    snap.snap(off); snap.vel = vx; settling = true; if (target != 0f) Ui.haptic(); Ui.frame() }
                else if (!decided && e.type == Ev.UP) onHeaderTap(e.x, e.y)
                decided = false
            }
        }
        return true
    }
}
