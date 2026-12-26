package ir.nojum.calendar.gfx.ui

import kotlin.math.*

/**
 * v13.1.4 crisp weather art (replaces the blurred radial-puff clouds). Everything is hard-edged vector geometry:
 *  - a cumulus is a union of circles plus a flat rounded base, each piece filled with the SAME absolute linear gradient (light top →
 *    shaded base) so the union reads as one body, with a sharp offset shadow underneath (no blur, no feathered alpha);
 *  - sun = gradient disc + rounded rays; moon = true crescent path (two circle arcs);
 *  - precipitation, hail, bolt, fog bars, wind streaks and haze are plain strokes / discs.
 * One drawing for every WMO condition, day and night ([key] maps the WMO code / conv icon keys).
 */
object WxArt {
    // ---------------------------------------------------------------- condition keys
    const val CLEAR = "clear"; const val PARTLY = "partly"; const val MOSTLY_CLEAR = "mostly_clear"; const val CLOUDY = "cloudy"; const val OVERCAST = "overcast"
    const val FOG = "fog"; const val DRIZZLE = "drizzle"; const val RAIN = "rain"; const val HEAVY_RAIN = "heavy_rain"; const val SHOWERS = "showers"
    const val SNOW = "snow"; const val SLEET = "sleet"; const val THUNDER = "thunder"; const val HAIL = "hail"; const val WIND = "wind"; const val HAZE = "haze"
    val ALL = listOf(CLEAR, MOSTLY_CLEAR, PARTLY, CLOUDY, OVERCAST, FOG, DRIZZLE, RAIN, HEAVY_RAIN, SHOWERS, SNOW, SLEET, THUNDER, HAIL, WIND, HAZE)

    /** WMO 4677 code (as used by Open-Meteo) → art key. v13.1.7: −1 / unknown → the neutral cloud (was clear sky — a sun for no data). */
    fun key(code: Int): String = when (code) {
        0 -> CLEAR; 1 -> MOSTLY_CLEAR; 2 -> PARTLY; 3 -> OVERCAST; 45, 48 -> FOG
        51, 53 -> DRIZZLE; 55 -> RAIN; 56, 57, 66, 67 -> SLEET; 61, 63 -> RAIN; 65 -> HEAVY_RAIN
        71, 73, 75, 77, 85, 86 -> SNOW; 80, 81 -> SHOWERS; 82 -> HEAVY_RAIN; 95, 97 -> THUNDER; 96, 99 -> HAIL
        in 4..9 -> HAZE   // WMO 4..9: smoke / haze / dust (Open-Meteo does not emit these, kept for completeness)
        else -> CLOUDY }
    /** conv.WeatherCodes icon key («partly_cloudy_day», «rain_heavy», «thunder_hail» …) → art key. */
    fun keyOfIcon(icon: String): String { val k = icon.removeSuffix("_day").removeSuffix("_night"); return when {
        k == "clear" -> CLEAR; k == "mostly_clear" -> MOSTLY_CLEAR; k == "partly_cloudy" -> PARTLY; k == "overcast" -> OVERCAST; k == "cloudy" -> CLOUDY
        k.startsWith("fog") -> FOG; k.contains("hail") -> HAIL; k.startsWith("thunder") -> THUNDER; k.startsWith("freezing") -> SLEET
        k.startsWith("snow") -> SNOW; k == "showers_heavy" || k == "rain_heavy" -> HEAVY_RAIN; k.startsWith("showers") -> SHOWERS
        k == "drizzle_heavy" || k.startsWith("rain") -> RAIN; k.startsWith("drizzle") -> DRIZZLE; k == "wind" -> WIND; k == "haze" || k == "dust" -> HAZE
        else -> CLOUDY } }
    /** 0 = open sky … 1 = sky fully covered (drives the scene: no sun disc above .8). */
    fun cover(k: String): Float = when (k) { CLEAR, WIND, HAZE -> 0f; MOSTLY_CLEAR -> .2f; PARTLY -> .45f; SHOWERS -> .6f; CLOUDY -> .75f; else -> 1f }
    fun showsSun(k: String) = k == CLEAR || k == MOSTLY_CLEAR || k == PARTLY || k == SHOWERS || k == WIND || k == HAZE

    // ---------------------------------------------------------------- geometry helpers
    private const val KAPPA = .5522848f
    fun circlePath(p: Path2, cx: Float, cy: Float, r: Float): Path2 { val k = r * KAPPA
        p.moveTo(cx + r, cy); p.cubicTo(cx + r, cy + k, cx + k, cy + r, cx, cy + r); p.cubicTo(cx - k, cy + r, cx - r, cy + k, cx - r, cy)
        p.cubicTo(cx - r, cy - k, cx - k, cy - r, cx, cy - r); p.cubicTo(cx + k, cy - r, cx + r, cy - k, cx + r, cy); return p.close() }
    /** Arc from a0 to a1 (radians, either direction), split into ≤ 90° cubic segments; the path must already be at the start point. */
    fun arc(p: Path2, cx: Float, cy: Float, r: Float, a0: Double, a1: Double) {
        val n = max(1, ceil(abs(a1 - a0) / (PI / 2)).toInt()); val da = (a1 - a0) / n
        for (i in 0 until n) { val s = a0 + i * da; val e = s + da; val t = (4.0 / 3.0 * tan(da / 4)).toFloat()
            val x0 = cx + r * cos(s).toFloat(); val y0 = cy + r * sin(s).toFloat(); val x3 = cx + r * cos(e).toFloat(); val y3 = cy + r * sin(e).toFloat()
            p.cubicTo(x0 - t * r * sin(s).toFloat(), y0 + t * r * cos(s).toFloat(), x3 + t * r * sin(e).toFloat(), y3 - t * r * cos(e).toFloat(), x3, y3) }
    }

    /** Cumulus pieces for a cloud of width [w] centred at ([cx],[cy]): (cx, cy, r) circles + the base pill. */
    private fun pieces(cx: Float, cy: Float, w: Float): FloatArray = floatArrayOf(
        cx - w * .26f, cy + w * .02f, w * .19f,
        cx - w * .02f, cy - w * .10f, w * .26f,
        cx + w * .25f, cy + w * .03f, w * .18f,
        cx + w * .10f, cy - w * .02f, w * .20f)
    /** One crisp cumulus. [top]/[base] are the lit and shaded colours; [shadow] draws a hard offset shadow under it. */
    fun cloud(g: G2, cx: Float, cy: Float, w: Float, top: Int, base: Int, shadow: Boolean = true, alpha: Float = 1f) {
        if (w < 4f) return
        val pc = pieces(cx, cy, w); val y0 = cy - w * .36f; val y1 = cy + w * .22f
        val bx = cx - w * .45f; val bw = w * .9f; val by = cy + w * .0f; val bh = w * .22f
        if (alpha < .999f) { g.save(); g.alphaLayer(alpha) }
        if (shadow) { val sc = C.a(0xFF0B1230.toInt(), .16f); val dy = w * .05f
            val sp = Path2(); var i = 0; while (i < pc.size) { circlePath(sp, pc[i], pc[i + 1] + dy, pc[i + 2]); i += 3 }
            g.fillPath(sp, sc); g.rrect(bx, by + dy, bw, bh, bh / 2, sc) }
        val cols = intArrayOf(top, C.mix(top, base, .45f), base); val st = floatArrayOf(0f, .55f, 1f)
        var i = 0; while (i < pc.size) { val x = pc[i]; val y = pc[i + 1]; val r = pc[i + 2]
            g.gradRRect(x - r, y - r, r * 2, r * 2, r, 0f, y0, 0f, y1, cols, st); i += 3 }
        g.gradRRect(bx, by, bw, bh, bh / 2, 0f, y0, 0f, y1, cols, st)
        if (alpha < .999f) g.restore()
    }

    fun sun(g: G2, cx: Float, cy: Float, r: Float, rot: Float = 0f, rays: Boolean = true) {
        if (rays) for (i in 0 until 8) { val a = (i * PI / 4 + rot * PI / 180).toFloat()
            g.line(cx + cos(a) * r * 1.38f, cy + sin(a) * r * 1.38f, cx + cos(a) * r * 1.78f, cy + sin(a) * r * 1.78f, max(1.4f, r * .2f), 0xFFFFB31A.toInt()) }
        g.gradRRect(cx - r, cy - r, r * 2, r * 2, r, cx - r * .6f, cy - r, cx + r * .6f, cy + r, intArrayOf(0xFFFFE27A.toInt(), 0xFFFFC233.toInt(), 0xFFFF9E1B.toInt()), floatArrayOf(0f, .5f, 1f))
    }
    /** Waxing-crescent style Moon as a true crescent path (no dark disc pasted on the sky). */
    fun moon(g: G2, cx: Float, cy: Float, r: Float) {
        // inner circle (centre offset d at angle −35°, radius r2) cut out of the disc
        val ang = -35.0 * PI / 180; val d = r * .52f; val r2 = r * .86f
        val ix = cx + d * cos(ang).toFloat(); val iy = cy + d * sin(ang).toFloat()
        // intersection angles of the two circles, seen from each centre
        val a = acos(((d * d + r * r - r2 * r2) / (2 * d * r)).toDouble().coerceIn(-1.0, 1.0)); val b = acos(((d * d + r2 * r2 - r * r) / (2 * d * r2)).toDouble().coerceIn(-1.0, 1.0))
        val p = Path2(); val s0 = ang + a
        p.moveTo(cx + r * cos(s0).toFloat(), cy + r * sin(s0).toFloat())
        arc(p, cx, cy, r, s0, ang - a + 2 * PI)                       // outer rim, the long way round
        arc(p, ix, iy, r2, ang + PI + b, ang + PI - b)   // inner rim back through the side facing the disc centre
        p.close()
        g.fillPath(p, 0xFFF3EBC6.toInt())
        // crisp craters on the lit limb
        g.circle(cx - r * .45f, cy + r * .25f, r * .11f, 0x22806A30); g.circle(cx - r * .2f, cy + r * .58f, r * .08f, 0x22806A30)
    }
    private fun star(g: G2, x: Float, y: Float, r: Float, c: Int) { val p = Path2().moveTo(x, y - r).quadTo(x, y, x + r, y).quadTo(x, y, x, y + r).quadTo(x, y, x - r, y).quadTo(x, y, x, y - r).close(); g.fillPath(p, c) }

    private fun drops(g: G2, cx: Float, y: Float, s: Float, n: Int, c: Int) { for (i in 0 until n) { val x = cx - s * .24f + i * (s * .48f / max(1, n - 1)); val yy = y + (i % 2) * s * .07f
        g.line(x + s * .035f, yy, x - s * .035f, yy + s * .15f, max(1.6f, s * .045f), c) } }
    private fun flakes(g: G2, cx: Float, y: Float, s: Float, n: Int, c: Int) { for (i in 0 until n) { val x = cx - s * .22f + i * (s * .44f / max(1, n - 1)); val yy = y + s * .05f + (i % 2) * s * .1f; val r = s * .055f
        for (k in 0 until 3) { val a = (k * PI / 3).toFloat(); g.line(x - cos(a) * r, yy - sin(a) * r, x + cos(a) * r, yy + sin(a) * r, max(1.1f, s * .022f), c) } } }
    private fun bolt(g: G2, cx: Float, y: Float, s: Float) {
        val p = Path2().moveTo(cx + s * .06f, y).lineTo(cx - s * .1f, y + s * .2f).lineTo(cx + s * .01f, y + s * .2f).lineTo(cx - s * .07f, y + s * .38f).lineTo(cx + s * .14f, y + s * .13f).lineTo(cx + s * .02f, y + s * .13f).lineTo(cx + s * .1f, y).close()
        g.fillPath(p, 0xFFFFC21A.toInt()) }

    /** The icon for [key] (an art key, a conv icon key or a «…_night» key) in a box of size [s] centred at ([cx],[cy]). */
    fun icon(g: G2, key0: String, cx: Float, cy: Float, s: Float, night: Boolean = key0.endsWith("_night"), dark: Boolean = true) {
        val k = if (key0 in ALL) key0 else keyOfIcon(key0)
        val wTop = if (dark) 0xFFFFFFFF.toInt() else 0xFFEEF2F8.toInt(); val wBase = if (dark) 0xFFC9D2E3.toInt() else 0xFF94A1BA.toInt()
        val gTop = 0xFFB7BFCF.toInt(); val gBase = 0xFF6E778C.toInt(); val dTop = 0xFF8E97AB.toInt(); val dBase = 0xFF4A5164.toInt()
        val rain = 0xFF3D9BFF.toInt(); val snowC = if (dark) 0xFFFFFFFF.toInt() else 0xFF7FA7D9.toInt()
        fun body(x: Float, y: Float, w: Float) = if (night) moon(g, x, y, w) else sun(g, x, y, w)
        when (k) {
            CLEAR -> if (night) { moon(g, cx, cy, s * .3f); star(g, cx + s * .3f, cy - s * .26f, s * .06f, 0xFFF3EBC6.toInt()); star(g, cx + s * .2f, cy + s * .28f, s * .04f, 0xFFF3EBC6.toInt()) } else sun(g, cx, cy, s * .24f)
            MOSTLY_CLEAR -> { body(cx + s * .1f, cy - s * .08f, s * .22f); cloud(g, cx - s * .12f, cy + s * .18f, s * .48f, wTop, wBase) }
            PARTLY -> { body(cx + s * .14f, cy - s * .14f, s * .2f); cloud(g, cx - s * .04f, cy + s * .1f, s * .74f, wTop, wBase) }
            CLOUDY -> { cloud(g, cx + s * .14f, cy - s * .12f, s * .5f, gTop, gBase, false); cloud(g, cx - s * .04f, cy + s * .06f, s * .78f, wTop, wBase) }
            OVERCAST -> { cloud(g, cx + s * .16f, cy - s * .14f, s * .56f, dTop, dBase, false); cloud(g, cx - s * .05f, cy + s * .06f, s * .82f, gTop, gBase) }
            FOG -> { cloud(g, cx, cy - s * .12f, s * .66f, gTop, gBase); for (i in 0..2) { val y = cy + s * (.16f + i * .11f); val inset = s * (.06f + (i % 2) * .08f)
                g.line(cx - s * .38f + inset, y, cx + s * .38f - inset * .5f, y, max(1.6f, s * .05f), if (dark) 0xFFD5DBE6.toInt() else 0xFF8F9AAE.toInt()) } }
            DRIZZLE -> { cloud(g, cx, cy - s * .1f, s * .78f, wTop, wBase); drops(g, cx, cy + s * .2f, s * .8f, 3, rain) }
            RAIN -> { cloud(g, cx, cy - s * .1f, s * .8f, gTop, gBase); drops(g, cx, cy + s * .2f, s, 3, rain) }
            HEAVY_RAIN -> { cloud(g, cx, cy - s * .1f, s * .82f, dTop, dBase); drops(g, cx, cy + s * .18f, s * 1.1f, 5, rain) }
            SHOWERS -> { body(cx + s * .18f, cy - s * .2f, s * .15f); cloud(g, cx - s * .02f, cy - s * .06f, s * .76f, wTop, wBase); drops(g, cx, cy + s * .22f, s * .9f, 3, rain) }
            SNOW -> { cloud(g, cx, cy - s * .1f, s * .8f, wTop, wBase); flakes(g, cx, cy + s * .18f, s, 3, snowC) }
            SLEET -> { cloud(g, cx, cy - s * .1f, s * .8f, gTop, gBase); drops(g, cx - s * .2f, cy + s * .2f, s * .45f, 2, rain); flakes(g, cx + s * .18f, cy + s * .2f, s * .4f, 2, snowC) }
            THUNDER -> { cloud(g, cx, cy - s * .12f, s * .82f, dTop, dBase); bolt(g, cx, cy + s * .08f, s) }
            HAIL -> { cloud(g, cx, cy - s * .12f, s * .82f, dTop, dBase); bolt(g, cx + s * .08f, cy + s * .08f, s * .85f)
                for (i in 0..2) g.circle(cx - s * .24f + i * s * .1f, cy + s * (.24f + (i % 2) * .1f), s * .045f, if (dark) 0xFFE8F1FF.toInt() else 0xFF8FB3E0.toInt()) }
            WIND -> { val c = if (dark) 0xFFD5DBE6.toInt() else 0xFF7E8AA0.toInt(); val sw = max(1.6f, s * .055f)
                for ((i, len) in listOf(.62f, .78f, .5f).withIndex()) { val y = cy - s * .18f + i * s * .18f; val x0 = cx - s * .36f; val x1 = x0 + s * len
                    g.line(x0, y, x1, y, sw, c); g.strokeArc(x1, y - s * .07f, s * .07f, 90f, -250f, sw, c) } }
            HAZE -> { if (night) moon(g, cx, cy - s * .1f, s * .22f) else sun(g, cx, cy - s * .1f, s * .2f, rays = false); val c = if (dark) 0xFFE2C79A.toInt() else 0xFFB49364.toInt()
                for (i in 0..2) { val y = cy + s * (.12f + i * .1f); g.line(cx - s * .36f + i * s * .04f, y, cx + s * .36f - i * s * .06f, y, max(1.6f, s * .05f), c) } }
            else -> cloud(g, cx, cy, s * .8f, wTop, wBase)
        }
    }
}
