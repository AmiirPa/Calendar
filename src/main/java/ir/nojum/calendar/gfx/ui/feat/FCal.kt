package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.astro.Lunar
import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.cal.Events
import ir.nojum.calendar.cal.HijriMode
import ir.nojum.calendar.cal.Jalali
import ir.nojum.calendar.gfx.ui.*
import kotlin.math.*

/** Everything one month-calendar cell can show. quality: -1 none, 0 nahs, 1 mixed, 2 sa'd. score: 0..100 or -1. */
class DayInfo(val jdn: Int, val holiday: Boolean, val friday: Boolean, val quality: Int = -1, val illum: Double = -1.0, val waxing: Boolean = true,
              val events: Int = 0, val score: Int = -1, val mark: Int = 0)

/** Moon illumination per civil day (local noon), cached. */
object MoonDays {
    private val cache = HashMap<Int, Pair<Double, Boolean>>()
    fun of(jdn: Int): Pair<Double, Boolean> {
        synchronized(cache) { cache[jdn]?.let { return it } }
        val i = try { Lunar.info(FT.midnight(jdn) + 12 * 3_600_000L) } catch (_: Exception) { null }
        val r = (i?.illumination ?: 0.0) to (i?.waxing ?: true)
        synchronized(cache) { if (cache.size > 3000) cache.clear(); cache[jdn] = r }
        return r
    }
}

/**
 * Glass month calendar (Jalali grid, RTL, Saturday first) with animated month transitions, per-day moon phase,
 * sa'd/nahs ring, holidays in red, event dots and Gregorian + Hijri sub-dates.
 */
class MonthCal(val yr: Int, val m: Int, val days: Map<Int, DayInfo>, var sel: Int, val accent: Int = Theme.accent,
               val onSel: (Int) -> Unit, val onStep: (Int) -> Unit) : Node() {
    companion object { var pendingDir = 0f }
    private val slide = Spring(pendingDir, 170f, 22f).also { it.target = 0f; pendingDir = 0f }
    private val pulse = Spring(0f, 260f, 18f)
    private val first = Jalali.toJdn(yr, m, 1); private val len = Jalali.monthLength(yr, m); private val lead = CalMath.weekdaySat0(first)
    private val rows = (lead + len + 6) / 7
    // responsive pass: rows follow the spacing scale (≥ 48 dp), the header from the type scale
    private var cellH = 66f; private var top = 96f
    override fun measure(width: Float): Float { w = width; cellH = Rs.touch(Rs.sp(60f)); top = 60f + Theme.ts(11f) * 1.45f + 26f; h = top + rows * cellH + 6f; return h }
    override fun draw(g: G2) {
        val sx = slide.step(); val pl = pulse.step()
        val today = FT.todayJdn()
        // header
        val g1 = CalMath.jdnToGregorian(first); val g2 = CalMath.jdnToGregorian(first + len - 1)
        val h1 = HijriCache.of(first); val h2 = HijriCache.of(first + len - 1)
        g.save(); g.alphaLayer(1f - abs(sx).coerceIn(0f, 1f) * .7f); g.translate(sx * 60f, 0f)
        g.glowText("${Fa.months[m - 1]} ${Fa.d(yr)}", w / 2, 20f, 21f, Theme.TEXT, C.a(accent, .5f), 10f, 0, 2)
        val D = "\u2009–\u2009"   // owner: Hijri and Gregorian spans as two chips on ONE row, spaced en dash
        val gs = if (g1[1] == g2[1]) "${Fa.gMonths[g1[1] - 1]} ${Fa.d(g1[0])}" else "${Fa.gMonths[g1[1] - 1]}$D${Fa.gMonths[g2[1] - 1]} ${Fa.d(g2[0])}"
        val hs = if (h1.month == h2.month) "${Fa.hMonths[h1.month - 1]} ${Fa.d(h1.year)}" else "${Fa.hMonths[h1.month - 1]}$D${Fa.hMonths[h2.month - 1]} ${Fa.d(h2.year)}"
        spanChips(g, listOf(hs to Holi.dot(2), gs to Holi.dot(3)), w / 2, 48f, w - 8f)
        g.restore()
        g.circle(22f, 22f, 18f, 0x14FFFFFF); Icons.draw(g, "chevron", 22f, 22f, 20f, accent, 2f)
        g.circle(w - 22f, 22f, 18f, 0x14FFFFFF); g.save(); g.translate(w - 22f, 22f); g.rotate(180f); Icons.draw(g, "chevron", 0f, 0f, 20f, accent, 2f); g.restore()
        val cw = w / 7
        val wd = arrayOf("ش", "ی", "د", "س", "چ", "پ", "ج")
        for (i in 0 until 7) g.text(wd[i], w - (i + .5f) * cw, top - 16f, 12f, if (i == 6) Theme.RED else Theme.TEXT3, 0, 1)
        g.save(); g.alphaLayer(1f - abs(sx).coerceIn(0f, 1f) * .8f); g.translate(sx * 120f, 0f)
        for (d in 1..len) {
            val jdn = first + d - 1; val idx = lead + d - 1; val col = idx % 7; val row = idx / 7
            val x = w - (col + 1) * cw; val yy = top + row * cellH
            val info = days[jdn]
            val isT = jdn == today; val isS = jdn == sel
            val red = info?.holiday == true || col == 6
            // stagger-in per cell
            val st = (abs(sx) * (1f + (row * 7 + col) / 40f)).coerceIn(0f, 1f)
            if (st > .98f) continue
            g.save(); if (st > 0f) { g.alphaLayer(1f - st) }
            if (isS) {
                val k = 1f + .06f * pl
                g.save(); g.translate(x + cw / 2, yy + cellH / 2); g.scale(k, k); g.translate(-(x + cw / 2), -(yy + cellH / 2))
                g.shadowRRect(x + 3f, yy + 3f, cw - 6f, cellH - 6f, 14f, 12f, C.a(accent, .55f))
                g.gradRRect(x + 3f, yy + 3f, cw - 6f, cellH - 6f, 14f, x, yy, x, yy + cellH, intArrayOf(C.a(accent, .45f), C.a(Theme.accent2, .18f)))
                g.restore()
            } else if (info?.score != null && info.score >= 0) {
                val sc = info.score; val c = if (sc >= 65) Theme.GREEN else if (sc <= 35) Theme.RED else FW.AMBER
                g.rrect(x + 3f, yy + 3f, cw - 6f, cellH - 6f, 14f, C.a(c, .08f + .14f * abs(sc - 50) / 50f))
            } else if (red) g.rrect(x + 3f, yy + 3f, cw - 6f, cellH - 6f, 14f, C.a(Theme.RED, .07f))
            if (isT) g.strokeRRect(x + 3.5f, yy + 3.5f, cw - 7f, cellH - 7f, 14f, 1.6f, accent)
            // quality ring
            info?.quality?.let { q -> if (q >= 0) { val qc = when (q) { 2 -> Theme.GREEN; 0 -> Theme.RED; else -> FW.AMBER }
                g.rrect(x + cw / 2 - 9f, yy + cellH - 6f, 18f, 3f, 1.5f, qc) } }
            // owner: no stacking — the Hijri / Gregorian day numerals share the Persian number's row (Hijri at the start corner)
            val ny = yy + cellH * .40f
            g.text(Fa.d(d), x + cw / 2, ny, 17f, if (red) Theme.RED else Theme.TEXT, 0, if (isS || isT) 2 else 1)
            val gd = CalMath.jdnToGregorian(jdn); val hd = HijriCache.of(jdn); val sy = ny + (Theme.ts(17f) - Theme.ts(9f)) * .28f
            g.text(Fa.d(gd[2]), x + 6f, sy, 9f, Theme.TEXT3, -1, 0)
            g.text(Fa.d(hd.day), x + cw - 6f, sy, 9f, C.a(FW.VIOLET, .9f), 1, 0)
            info?.let { if (it.illum >= 0) moonGlyph(g, x + cw / 2, yy + cellH * .78f, 4.6f, it.illum, it.waxing) }
            if ((info?.events ?: 0) > 0) g.circle(x + cw - 9f, yy + 10f, 2.6f, if (red) Theme.RED else Theme.accent2)
            if ((info?.mark ?: 0) > 0) g.circle(x + 9f, yy + 10f, 2.6f, FW.VIOLET)
            g.restore()
        }
        g.restore()
    }
    override fun onTouch(e: TouchEvent): Boolean {
        if (e.type != Ev.UP) return true
        if (e.y < 46f) { if (e.x < 56f) { pendingDir = -1f; onStep(1) } else if (e.x > w - 56f) { pendingDir = 1f; onStep(-1) }; return true }
        if (e.y < top) return true
        val cw = w / 7; val col = ((w - e.x) / cw).toInt().coerceIn(0, 6); val row = ((e.y - top) / cellH).toInt()
        val d = row * 7 + col - lead + 1
        if (d in 1..len) { sel = first + d - 1; pulse.snap(1f); pulse.target = 0f; Ui.haptic(); onSel(sel) }
        Ui.frame(); return true
    }

}

    /** Vector moon phase glyph: lit fraction [illum], waxing lit on the right. */
fun moonGlyph(g: G2, cx: Float, cy: Float, r: Float, illum: Double, waxing: Boolean) {
    g.circle(cx, cy, r, 0x33FFFFFF)
    val k = (1 - 2 * illum).toFloat() // terminator x-scale: 1 new .. -1 full
    val p = Path2(); val n = 16; val side = if (waxing) 1f else -1f
    for (i in 0..n) { val a = -PI / 2 + PI * i / n; p.lineTo(cx + side * (cos(a) * r).toFloat(), cy + (sin(a) * r).toFloat()) }
    for (i in 0..n) { val a = PI / 2 - PI * i / n; p.lineTo(cx + side * k * (cos(a) * r).toFloat(), cy + (sin(a) * r).toFloat()) }
    p.ops[0] = 0f; p.close()
    g.fillPath(p, 0xFFF2EBD6.toInt())
}

/** Holidays / Fridays / events of a Jalali month (cheap; used by calendar-like pages). */
fun basicMonth(y: Int, m: Int, mode: HijriMode = HijriMode.IRAN): Map<Int, DayInfo> {
    val first = Jalali.toJdn(y, m, 1); val out = HashMap<Int, DayInfo>()
    for (d in 0 until Jalali.monthLength(y, m)) { val j = first + d
        val ev = try { Events.forJdn(j, mode, false) } catch (_: Exception) { emptyList() }
        val (il, wx) = MoonDays.of(j)
        out[j] = DayInfo(j, ev.any { it.holiday }, CalMath.weekdaySat0(j) == 6, -1, il, wx, ev.size) }
    return out
}

/** Month-span chips (owner): small tonal pills side by side on ONE row, centred on [cx], each with its calendar's tinted dot; the
 *  text shrinks (≤ 20 %) before anything is cut — never wrapped, never abbreviated. */
fun spanChips(g: G2, items: List<Pair<String, Int>>, cx: Float, cy: Float, maxW: Float) {
    var fs = 11f; var pad = 10f; val gap = 6f
    fun cw(t: String) = g.textWidth(t, fs, 0) + 2 * pad + 10f
    fun tot() = items.sumOf { cw(it.first).toDouble() }.toFloat() + gap * (items.size - 1)
    if (tot() > maxW) pad = 6f
    while (tot() > maxW && fs > 8.8f) fs -= .2f
    val ch = Theme.ts(fs) * 1.45f + 6f; var x = cx + tot() / 2; val m = M3.c
    g.exact { e -> for ((t, dot) in items) { val w = cw(t); e.rrect(x - w, cy - ch / 2, w, ch, ch / 2, m.surfaceContainerHigh)
        e.circle(x - pad - 2f, cy, 2.6f, dot); e.text(t, x - pad - 9f, cy, fs, m.onSurfaceVariant, 1, 0); x -= w + gap } }
}
