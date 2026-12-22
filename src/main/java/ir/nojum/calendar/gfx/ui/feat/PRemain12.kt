package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.cal.Jalali
import ir.nojum.calendar.gfx.ui.*
import kotlin.math.*

/**
 * v12 (bugs 14, 15, 36): «مانده‌ی زمان» — live, animated progress of the day, week, month, season and year in 12 styles.
 * Every value is exact (period start/end instants in the user's zone, ticking per second). Each period has its own colour and each
 * season its own (spring green, summer amber, autumn rust, winter ice). Text never sits on a graphic: graphics live in their own
 * column/box and every label is fitted to its column (no «…»).
 */
object RemainingPage : FPage() {
    val SHAPES = listOf("حلقه", "ساعت شنی", "موج مایع", "باتری", "نوار درخشان", "کیک", "مربع پرشونده", "گیج عقربه‌ای", "نقطه‌ها", "شمع", "قرص ماه", "حلقه‌های تودرتو")
    val PERIODS = listOf("روز", "هفته", "ماه", "فصل", "سال")
    val SEASON_COL = intArrayOf(0xFF5FD37A.toInt(), 0xFFFFA726.toInt(), 0xFFFF7043.toInt(), 0xFF7FD3FF.toInt())
    fun colors(seasonIdx: Int) = intArrayOf(0xFFFFC24A.toInt(), 0xFF4FA8FF.toInt(), 0xFFB388FF.toInt(), SEASON_COL[seasonIdx.coerceIn(0, 3)], 0xFFFF6E9C.toInt())

    /** One period: title, start/end instants, unit count (for the dot grid) and index of the current unit. */
    class Span(val title: String, val start: Long, val end: Long, val units: Int, val unit: Int, val unitName: String) {
        fun frac(now: Long) = ((now - start).toDouble() / (end - start)).toFloat().coerceIn(0f, 1f)
        fun left(now: Long) = (end - now).coerceAtLeast(0L)
    }
    fun spans(now: Long = Feat.now): List<Span> {
        val z = FT.zone(); val jdn = FT.jdnOf(now, z); val j = Jalali.fromJdn(jdn); val t = FT.zdt(now, z)
        val wd = CalMath.weekdaySat0(jdn); val d0 = FT.midnight(jdn, z); val d1 = FT.midnight(jdn + 1, z)
        // review 3-L14: the week starts on the user's chosen day (cal.weekStart: 0 Saturday, 1 Sunday, 2 Monday), as the calendar views
        val wOff = Math.floorMod(wd - when (Settings.last?.weekStart ?: 0) { 1 -> 1; 2 -> 2; else -> 0 }, 7)
        val w0 = FT.midnight(jdn - wOff, z); val w1 = FT.midnight(jdn - wOff + 7, z)
        val ml = Jalali.monthLength(j.year, j.month); val m0j = Jalali.toJdn(j.year, j.month, 1)
        val sm = (j.month - 1) / 3 * 3 + 1; val s0j = Jalali.toJdn(j.year, sm, 1); val sLen = (0..2).sumOf { Jalali.monthLength(j.year, sm + it) }
        val y0j = Jalali.toJdn(j.year, 1, 1); val yl = Jalali.yearLength(j.year)
        return listOf(
            Span("روز ${Fa.weekdays[wd]}", d0, d1, 24, t.hour, "ساعت"),
            Span("هفته", w0, w1, 7, wOff, "روز"),
            Span("ماه ${Fa.months[j.month - 1]}", FT.midnight(m0j, z), FT.midnight(m0j + ml, z), ml, j.day - 1, "روز"),
            Span("فصل ${seasonOf(j.month)}", FT.midnight(s0j, z), FT.midnight(s0j + sLen, z), sLen, jdn - s0j, "روز"),
            Span("سال ${Fa.d(j.year)}", FT.midnight(y0j, z), FT.midnight(y0j + yl, z), 12, j.month - 1, "ماه"))
    }
    fun seasonIdx(now: Long = Feat.now): Int { val j = Jalali.fromJdn(FT.jdnOf(now, FT.zone())); return (j.month - 1) / 3 }
    /** «۳ روز و ۰۷:۱۲:۴۵» */
    fun leftText(ms: Long): String { val s = ms / 1000; val d = s / 86400; val hms = "${Fa.two(((s % 86400) / 3600).toInt())}:${Fa.two(((s % 3600) / 60).toInt())}:${Fa.two((s % 60).toInt())}"
        return if (d > 0) "${Fa.d(d)} روز و $hms" else hms }
    private fun track() = C.a(Theme.TEXT, .10f)
    private fun ink() = Theme.TEXT

    /** Draws [style] inside the box (x, y, s × s). [f] = fraction elapsed. [span] gives the unit grid for style 8. */
    fun draw(g: G2, style: Int, x: Float, y: Float, s: Float, f: Float, col: Int, span: Span? = null, all: List<Pair<Float, Int>>? = null) {
        val cx = x + s / 2; val cy = y + s / 2; val r = s / 2 * .9f; val tt = Ui.sec()
        when (style) {
            0 -> { val sw = r * .16f; g.strokeCircle(cx, cy, r - sw / 2, sw, track())
                if (f > .002f) { g.strokeArc(cx, cy, r - sw / 2, -90f, 360f * f, sw, C.a(col, .55f)); g.strokeArc(cx, cy, r - sw / 2, -90f + 360f * f * .35f, 360f * f * .65f, sw, col) }
                val a = Math.toRadians(-90.0 + 360.0 * f); val hx = cx + ((r - sw / 2) * cos(a)).toFloat(); val hy = cy + ((r - sw / 2) * sin(a)).toFloat()
                if (!Ui.lite) g.radial(hx, hy, sw * 1.8f, intArrayOf(C.a(col, .7f), C.a(col, 0f))); g.circle(hx, hy, sw * .55f, -1)
                // seconds orbit: one revolution per minute
                val sa = Math.toRadians(-90.0 + (Ui.now % 60_000L) / 60_000.0 * 360.0); val ir = r - sw * 1.9f
                g.circle(cx + (ir * cos(sa)).toFloat(), cy + (ir * sin(sa)).toFloat(), max(1.5f, sw * .22f), C.a(col, .8f)) }
            1 -> hourglass(g, cx, cy, r, f, col)
            2 -> { g.save(); g.clipRRect(cx - r, cy - r, 2 * r, 2 * r, r); g.circle(cx, cy, r, track())
                waves(g, cx - r, cy - r, 2 * r, 2 * r, f, col, tt); g.restore(); g.strokeCircle(cx, cy, r, max(1.5f, r * .04f), C.a(col, .7f)) }
            3 -> { val bw = r * 1.9f; val bh = r * 1.05f; val bx = cx - bw / 2; val by = cy - bh / 2; val rem = 1f - f
                g.strokeRRect(bx, by, bw - r * .14f, bh, bh * .18f, max(1.6f, r * .05f), C.a(ink(), .55f)); g.rrect(bx + bw - r * .12f, cy - bh * .2f, r * .12f, bh * .4f, 3f, C.a(ink(), .55f))
                val c2 = when { rem < .15f -> Theme.RED; rem < .35f -> 0xFFFFA726.toInt(); else -> col }; val iw = (bw - r * .14f - 8f) * rem
                if (iw > 1f) { g.gradRRect(bx + 4f, by + 4f, iw, bh - 8f, bh * .12f, bx, by, bx, by + bh, intArrayOf(C.mix(c2, -1, .25f), c2))
                    // rising bubbles inside the charge
                    if (!Ui.lite) for (k in 0 until 5) { val ph = ((tt * .6f + k * .21f) % 1f); val bxk = bx + 4f + iw * ((k * 37 % 100) / 100f); val byk = by + bh - 6f - ph * (bh - 12f)
                        if (bxk < bx + 4f + iw - 3f) g.circle(bxk, byk, 1.6f + k % 2, C.a(-1, .35f * (1 - ph))) } } }
            4 -> { val bh = r * .42f; val by = cy - bh / 2; g.rrect(cx - r, by, 2 * r, bh, bh / 2, track())
                val fw = 2 * r * f; if (fw > 1f) { g.gradRRect(cx + r - fw, by, fw, bh, bh / 2, cx + r - fw, by, cx + r, by, intArrayOf(C.mix(col, -1, .2f), col))
                    if (!Ui.lite) { g.save(); g.clipRRect(cx + r - fw, by, fw, bh, bh / 2); val sx = cx + r - fw + ((tt * .5f) % 1f) * (fw + bh * 2) - bh
                        g.gradRRect(sx - bh, by, bh * 2, bh, 0f, sx - bh, by, sx + bh, by, intArrayOf(C.a(-1, 0f), C.a(-1, .45f), C.a(-1, 0f))); g.restore() } }
                // RTL: fills from the right; ticks every 10 %
                for (k in 1..9) { val tx = cx + r - 2 * r * k / 10f; g.line(tx, by + bh + 4f, tx, by + bh + (if (k == 5) 10f else 7f), 1f, C.a(ink(), .3f)) } }
            5 -> { g.circle(cx, cy, r, track()); if (f > .002f) { val p = Path2().moveTo(cx, cy); val n = max(2, (60 * f).toInt())
                    for (k in 0..n) { val a = Math.toRadians(-90.0 + 360.0 * f * k / n); p.lineTo(cx + r * cos(a).toFloat(), cy + r * sin(a).toFloat()) }; p.close(); g.fillPath(p, C.a(col, .9f)) }
                g.circle(cx, cy, r * .18f, C.a(Theme.CARD, 1f)) }
            6 -> { val rr = r * .22f; g.save(); g.clipRRect(cx - r, cy - r, 2 * r, 2 * r, rr); g.rect(cx - r, cy - r, 2 * r, 2 * r, track())
                waves(g, cx - r, cy - r, 2 * r, 2 * r, f, col, tt); g.restore(); g.strokeRRect(cx - r, cy - r, 2 * r, 2 * r, rr, max(1.5f, r * .04f), C.a(col, .6f)) }
            7 -> { val sw = r * .14f; val gy = cy + r * .35f; g.strokeArc(cx, gy, r - sw, 180f, 180f, sw, track())
                if (f > .002f) g.strokeArc(cx, gy, r - sw, 180f, 180f * f, sw, col)
                for (k in 0..10) { val a = Math.toRadians(180.0 + 18.0 * k); val r0 = r - sw * 2.2f; val r1 = r - sw * (if (k % 5 == 0) 3.4f else 2.8f)
                    g.line(cx + (r0 * cos(a)).toFloat(), gy + (r0 * sin(a)).toFloat(), cx + (r1 * cos(a)).toFloat(), gy + (r1 * sin(a)).toFloat(), 1.2f, C.a(ink(), .45f)) }
                val wob = if (Ui.lite) 0.0 else sin(tt * 6.0) * .4   // needle settles with a hair of life
                val a = Math.toRadians(180.0 + 180.0 * f + wob); val nl = r - sw * 2.4f
                g.line(cx, gy, cx + (nl * cos(a)).toFloat(), gy + (nl * sin(a)).toFloat(), max(2f, r * .05f), ink()); g.circle(cx, gy, r * .09f, col); g.circle(cx, gy, r * .04f, Theme.CARD) }
            8 -> { val sp = span; val n = sp?.units ?: 24; val cur = sp?.unit ?: (f * n).toInt(); val cols = when { n <= 7 -> n; n <= 12 -> 4; n <= 24 -> 6; n <= 31 -> 7; else -> 10 }
                val rows = (n + cols - 1) / cols; val cell = min(2 * r / cols, 2 * r / rows); val dr = cell * .34f
                val ox = cx + cols * cell / 2; val oy = cy - rows * cell / 2
                for (i in 0 until n) { val px = ox - (i % cols + .5f) * cell; val py = oy + (i / cols + .5f) * cell   // RTL order
                    when { i < cur -> g.circle(px, py, dr, col)
                        i == cur -> { val pu = .5f + .5f * sin(tt * 3.2f); g.circle(px, py, dr, C.a(col, .35f)); val part = ((f * n) - cur).coerceIn(0f, 1f)
                            g.strokeArc(px, py, dr, -90f, 360f * part, max(1.5f, dr * .45f), col); if (!Ui.lite) g.radial(px, py, dr * 2.2f, intArrayOf(C.a(col, .3f * pu), C.a(col, 0f))) }
                        else -> g.circle(px, py, dr, track()) } } }
            9 -> candle(g, cx, cy, r, f, col, tt)
            10 -> { g.circle(cx, cy, r, C.a(0xFF2B3046.toInt(), 1f)); val p = Path2(); val k = 1f - 2f * f
                for (i in 0..24) { val a = -PI / 2 + PI * i / 24; val xx = cx + r * cos(a).toFloat(); val yy = cy + r * sin(a).toFloat(); if (i == 0) p.moveTo(xx, yy) else p.lineTo(xx, yy) }
                for (i in 24 downTo 0) { val a = -PI / 2 + PI * i / 24; p.lineTo(cx + r * k * cos(a).toFloat(), cy + r * sin(a).toFloat()) }
                p.close(); if (f > .003f) g.fillPath(p, C.mix(col, -1, .55f)); g.strokeCircle(cx, cy, r, 1.2f, C.a(col, .5f)) }
            else -> { val list = all ?: listOf(f to col); val sw = r / (list.size * 1.55f)
                for ((i, pr) in list.withIndex()) { val rr = r - sw / 2 - i * sw * 1.3f; if (rr <= sw) break
                    g.strokeCircle(cx, cy, rr, sw, C.a(pr.second, .16f)); if (pr.first > .002f) g.strokeArc(cx, cy, rr, -90f, 360f * pr.first, sw, pr.second) } }
        }
    }
    private fun waves(g: G2, x: Float, y: Float, w: Float, h: Float, f: Float, col: Int, tt: Float) {
        val level = y + h * (1f - f)
        for ((li, a) in listOf(.45f, .9f).withIndex()) { val p = Path2(); val amp = h * (if (li == 0) .035f else .025f); val ph = tt * (if (li == 0) 1.6f else -2.2f) + li * 1.3f
            p.moveTo(x, y + h); for (k in 0..32) { val xx = x + w * k / 32f; p.lineTo(xx, level + amp * sin(ph + k / 32f * 2f * PI.toFloat() * 1.4f)) }
            p.lineTo(x + w, y + h); p.close(); g.fillPath(p, C.a(col, a)) }
    }
    /** A real-looking hourglass: two curved glass bulbs, sand clipped to the glass, a falling stream with grains, a growing cone. */
    private fun hourglass(g: G2, cx: Float, cy: Float, r: Float, f: Float, col: Int) {
        val H = r * 1.9f; val top = cy - H / 2; val bot = cy + H / 2; val capH = r * .13f; val gTop = top + capH; val gBot = bot - capH
        val bw = r * .62f; val neck = max(1.6f, r * .05f)
        val wood = 0xFF8D5A34.toInt(); val woodHi = 0xFFC4895A.toInt()
        // half-width of the glass at height yy (bulb profile: round shoulders, smooth taper to the neck)
        fun hw(yy: Float): Float { val half = (gBot - gTop) / 2; val d = abs(yy - cy) / half; val s = sin((d.coerceIn(0f, 1f) * PI / 2).toDouble()).toFloat()
            val shoulder = if (d > .86f) sqrt(max(0f, 1f - ((d - .86f) / .14f).pow(2))) else 1f
            return neck + (bw - neck) * s.pow(1.6f) * (.35f + .65f * shoulder) }
        fun bulb(upper: Boolean): Path2 { val p = Path2(); val y0 = if (upper) gTop else cy; val y1 = if (upper) cy else gBot; val n = 28
            for (k in 0..n) { val yy = y0 + (y1 - y0) * k / n; val xx = cx + hw(yy); if (k == 0) p.moveTo(xx, yy) else p.lineTo(xx, yy) }
            for (k in n downTo 0) { val yy = y0 + (y1 - y0) * k / n; p.lineTo(cx - hw(yy), yy) }; p.close(); return p }
        val up = bulb(true); val dn = bulb(false)
        g.fillPath(up, C.a(0xFFBFD8FF.toInt(), .10f)); g.fillPath(dn, C.a(0xFFBFD8FF.toInt(), .10f))
        val sand = C.mix(col, 0xFFF3D9A4.toInt(), .45f); val sandDk = C.mix(sand, 0xFF000000.toInt(), .22f)
        val rem = 1f - f; val upH = cy - gTop; val dnH = gBot - cy
        // upper sand: level falls with a central funnel dip
        if (rem > .003f) { val lvl = cy - upH * .82f * rem.pow(.75f); val p = Path2(); val dip = min(upH * .10f, (cy - lvl) * .5f)
            p.moveTo(cx - bw - 2f, lvl); for (k in 0..20) { val xx = cx - bw + 2 * bw * k / 20f; val c = 1f - abs(xx - cx) / bw; p.lineTo(xx, lvl + dip * c * c) }
            p.lineTo(cx + bw + 2f, cy + 2f); p.lineTo(cx - bw - 2f, cy + 2f); p.close()
            g.save(); g.clipPathOr(up); g.fillPath(p, sand); g.restore() }
        // lower cone grows
        if (f > .003f) { val ch = dnH * .78f * f.pow(.8f); val base = gBot; val p = Path2(); p.moveTo(cx - bw - 2f, base); p.lineTo(cx - bw - 2f, base - ch * .35f)
            p.quadTo(cx - bw * .45f, base - ch * .55f, cx, base - ch); p.quadTo(cx + bw * .45f, base - ch * .55f, cx + bw + 2f, base - ch * .35f); p.lineTo(cx + bw + 2f, base); p.close()
            g.save(); g.clipPathOr(dn); g.fillPath(p, sand); g.line(cx, base - ch, cx - bw * .5f, base - ch * .45f, 1f, sandDk); g.restore()
            // falling stream + grains
            if (rem > .003f) { val sy = base - ch; g.line(cx, cy - 1f, cx, sy, max(1f, neck * .7f), sand)
                if (!Ui.lite) { val t = Ui.sec(); for (k in 0 until 6) { val ph = (t * 1.8f + k / 6f) % 1f; g.circle(cx + (if (k % 2 == 0) .6f else -.6f), cy + (sy - cy) * ph, .9f, sandDk) } } } }
        // glass outline + highlight
        g.strokePath(up, max(1.2f, r * .03f), C.a(0xFFE8F1FF.toInt(), .55f)); g.strokePath(dn, max(1.2f, r * .03f), C.a(0xFFE8F1FF.toInt(), .55f))
        g.line(cx - bw * .55f, gTop + upH * .22f, cx - bw * .6f, gTop + upH * .62f, max(1.2f, r * .035f), C.a(-1, .35f))
        g.line(cx - bw * .55f, cy + dnH * .38f, cx - bw * .6f, cy + dnH * .78f, max(1.2f, r * .035f), C.a(-1, .25f))
        // wooden caps and posts
        for (yy in listOf(top, bot - capH)) g.gradRRect(cx - bw - r * .2f, yy, 2 * (bw + r * .2f), capH, capH * .35f, cx, yy, cx, yy + capH, intArrayOf(woodHi, wood))
        for (sx in listOf(-1f, 1f)) g.gradRRect(cx + sx * (bw + r * .1f) - r * .045f, gTop, r * .09f, gBot - gTop, r * .045f, cx, gTop, cx + r * .09f, gTop, intArrayOf(woodHi, wood))
    }
    private fun G2.clipPathOr(p: Path2) { clipPath(p) }
    private fun candle(g: G2, cx: Float, cy: Float, r: Float, f: Float, col: Int, tt: Float) {
        val rem = 1f - f; val cw = r * .55f; val baseY = cy + r * .92f; val maxH = r * 1.35f; val ch = max(r * .08f, maxH * rem); val topY = baseY - ch
        g.gradRRect(cx - r * .8f, baseY - r * .06f, r * 1.6f, r * .12f, r * .06f, cx, baseY, cx, baseY + r * .1f, intArrayOf(0xFFB0B6C8.toInt(), 0xFF6F7690.toInt()))
        g.gradRRect(cx - cw / 2, topY, cw, ch, cw * .18f, cx - cw / 2, topY, cx + cw / 2, topY, intArrayOf(C.mix(col, -1, .55f), C.mix(col, -1, .25f), C.mix(col, 0xFF000000.toInt(), .1f)))
        g.rrect(cx - cw * .32f, topY + ch * .05f, cw * .12f, min(ch * .35f, r * .4f), cw * .06f, C.a(-1, .35f))   // wax drip highlight
        if (rem > .003f) { val fl = if (Ui.lite) 1f else 1f + .08f * sin(tt * 13f) + .05f * sin(tt * 7.3f); val fh = r * .42f * fl; val fx = cx + (if (Ui.lite) 0f else r * .02f * sin(tt * 5f))
            g.line(cx, topY, cx, topY - r * .07f, 1.4f, 0xFF3A2A20.toInt())
            if (!Ui.lite) g.radial(fx, topY - fh * .45f, r * .75f, intArrayOf(0x55FFC870, 0x00FFC870))
            val p = Path2().moveTo(fx, topY - fh); p.quadTo(fx + r * .16f, topY - fh * .35f, fx, topY - r * .04f); p.quadTo(fx - r * .16f, topY - fh * .35f, fx, topY - fh); p.close()
            g.fillPath(p, 0xFFFFB347.toInt()); val q = Path2().moveTo(fx, topY - fh * .62f); q.quadTo(fx + r * .07f, topY - fh * .25f, fx, topY - r * .06f); q.quadTo(fx - r * .07f, topY - fh * .25f, fx, topY - fh * .62f); q.close(); g.fillPath(q, 0xFFFFF4D6.toInt()) }
    }

    override fun content(app: NojumApp): List<Node> {
        val kv = app.s.kv; val shape = kv.int("remain.shape", 0).coerceIn(0, SHAPES.size - 1); var per = kv.int("remain.period", 0).coerceIn(0, 4)
        val out = ArrayList<Node>()
        // hero: big live graphic for the chosen period + ticking remainder
        out += SelChips(PERIODS, per) { kv.put("remain.period", it); refresh() }
        out += GlassCard(object : Custom(300f, null, { g, w, h ->
            val now = Feat.now; val sp = spans(now); val si = seasonIdx(now); val cols = colors(si); val s = sp[per]; val f = s.frac(now)
            val gs = min(w * .62f, 210f); val gy = 6f
            draw(g, shape, w / 2 - gs / 2, gy, gs, f, cols[per], s, sp.mapIndexed { i, x -> x.frac(now) to cols[i] })
            var y = gy + gs + 14f + Theme.ts(22f) * .6f
            g.textFit(leftText(s.left(now)), w / 2, y, w - 16f, 22f, cols[per], 0, 2); y += Theme.ts(22f) * .6f + 8f + Theme.ts(13f) * .65f
            g.textFit("مانده تا پایان ${s.title}", w / 2, y, w - 16f, 13f, Theme.TEXT2, 0, 1); y += Theme.ts(13f) * 1.3f
            g.textFit("${FT.num(f * 100.0, 3)}٪ گذشته · ${Fa.d(s.unit + 1)} از ${Fa.d(s.units)} ${s.unitName}", w / 2, y, w - 16f, 11.5f, Theme.TEXT3, 0, 0)
            Ui.ambient()
        }) { override fun measure(width: Float): Float { fixedH = min(width * .62f, 210f) + 30f + Theme.ts(22f) * 1.2f + Theme.ts(13f) * 1.3f + Theme.ts(11.5f) * 1.3f + 8f; return super.measure(width) } }, pad = 14f, glow = colors(seasonIdx())[per])
        // style picker: live thumbnails (3 per row), selected one outlined
        out += FW.card(FW.title("شکل نمایش", "${Fa.d(SHAPES.size)} طرح زنده؛ روی هر طرح بزنید"), object : Custom(300f, null, { g, w, h ->
            val cols = 3; val cw = w / cols; val th = cw * .62f; val lh = Theme.ts(11.5f) * 1.35f + 6f; val rowH = th + lh + 10f
            val now = Feat.now; val sp = spans(now); val cl = colors(seasonIdx(now))
            for ((i, nm) in SHAPES.withIndex()) { val cx0 = w - (i % cols + 1) * cw; val y0 = (i / cols) * rowH
                val sel = i == shape; g.rrect(cx0 + 3f, y0, cw - 6f, rowH - 6f, 14f, if (sel) C.a(cl[per], .16f) else C.a(Theme.TEXT, .04f))
                if (sel) g.strokeRRect(cx0 + 3.5f, y0 + .5f, cw - 7f, rowH - 7f, 14f, 1.5f, cl[per])
                draw(g, i, cx0 + cw / 2 - th / 2, y0 + 5f, th - 4f, sp[per].frac(now), cl[per], sp[per], sp.mapIndexed { k, x -> x.frac(now) to cl[k] })
                g.textFit(nm, cx0 + cw / 2, y0 + th + 4f + lh / 2, cw - 14f, 11.5f, if (sel) Theme.TEXT else Theme.TEXT2, 0, if (sel) 1 else 0) }
            Ui.ambient()
        }) { override fun measure(width: Float): Float { val cw = width / 3; fixedH = ((SHAPES.size + 2) / 3) * (cw * .62f + Theme.ts(11.5f) * 1.35f + 16f); return super.measure(width) } }
            .also { n -> n.onTapAt = { tx, ty -> val cw = n.w / 3; val rowH = cw * .62f + Theme.ts(11.5f) * 1.35f + 16f; val i = (ty / rowH).toInt() * 3 + ((n.w - tx) / cw).toInt()
                if (i in SHAPES.indices) { kv.put("remain.shape", i); Ui.haptic(); refresh() } } })
        // every period at once: graphic box on the left, text column on the right (never overlapping)
        out += FW.card(FW.title("همه‌ی بازه‌ها", "رنگ هر بازه ثابت است؛ رنگ فصل با فصل عوض می‌شود"), object : Custom(500f, null, { g, w, _ ->
            val now = Feat.now; val sp = spans(now); val cl = colors(seasonIdx(now)); val box = 76f; val rowH = rowH()
            for ((i, s) in sp.withIndex()) { val y0 = i * rowH; val f = s.frac(now)
                draw(g, if (shape == 11) 0 else shape, 0f, y0 + (rowH - box) / 2, box, f, cl[i], s)
                val tw = w - box - 14f; var y = y0 + (rowH - Theme.ts(15f) * 1.3f - Theme.ts(12.5f) * 1.3f - Theme.ts(11.5f) * 1.3f) / 2 + Theme.ts(15f) * .65f
                g.textFit(s.title, w, y, tw, 15f, Theme.TEXT, 1, 2); y += Theme.ts(15f) * .65f + Theme.ts(12.5f) * .65f
                g.textFit("${FT.num(f * 100.0, 2)}٪ گذشته", w, y, tw, 12.5f, cl[i], 1, 1); y += Theme.ts(12.5f) * .65f + Theme.ts(11.5f) * .65f
                g.textFit("مانده: ${leftText(s.left(now))}", w, y, tw, 11.5f, Theme.TEXT3, 1, 0)
                if (i < sp.size - 1) g.line(0f, y0 + rowH - .5f, w, y0 + rowH - .5f, 1f, Theme.HAIRLINE) }
            Ui.ambient()
        }) { override fun measure(width: Float): Float { fixedH = 5 * rowH(); return super.measure(width) } })
        out += FW.note("زمان‌ها با منطقه‌ی زمانی ${FT.zone().id} و تقویم رسمی هجری شمسی حساب می‌شود؛ هفته از شنبه شروع می‌شود.", 1)
        return out
    }
    private fun rowH() = max(92f, Theme.ts(15f) * 1.3f + Theme.ts(12.5f) * 1.3f + Theme.ts(11.5f) * 1.3f + 22f)

    /** Compact home card: five periods side by side in the chosen style. */
    fun homeCard(app: NojumApp): Node = GlassCard(object : Custom(118f, { Feat.openFeature(app, "remaining") }, { g, w, h ->
        val shape = app.s.kv.int("remain.shape", 0).let { if (it == 11) 0 else it }; val now = Feat.now; val sp = spans(now); val cl = colors(seasonIdx(now))
        val cw = w / 5; val gs = min(cw - 8f, 54f)
        for ((i, s) in sp.withIndex()) { val cx = w - cw * i - cw / 2; val f = s.frac(now)
            draw(g, shape, cx - gs / 2, 4f, gs, f, cl[i], s)
            g.textFit(FT.num(f * 100.0, 0) + "٪", cx, gs + 8f + Theme.ts(11f) * .65f, cw - 4f, 11f, Theme.TEXT, 0, 2)
            g.textFit(PERIODS[i], cx, gs + 10f + Theme.ts(11f) * 1.3f + Theme.ts(10.5f) * .65f, cw - 4f, 10.5f, Theme.TEXT2, 0, 1) }
        Ui.ambient()
    }) { override fun measure(width: Float): Float { fixedH = min(width / 5 - 8f, 54f) + 14f + Theme.ts(11f) * 1.3f + Theme.ts(10.5f) * 1.3f; return super.measure(width) } }, pad = 10f)
}
