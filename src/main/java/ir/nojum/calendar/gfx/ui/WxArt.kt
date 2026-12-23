package ir.nojum.calendar.gfx.ui

import kotlin.math.*

/**
 * Weather icons, minimal look: one drawing per WMO condition, day and night ([key] maps the WMO code / conv icon keys), drawn as
 * single-colour line icons ([lineCloud], [lineSun], [lineMoon] + strokes for rain, snow, bolt, fog, wind, haze). No fills, no gradients.
 */
object WxArt {
    // ---------------------------------------------------------------- condition keys
    const val CLEAR = "clear"; const val PARTLY = "partly"; const val MOSTLY_CLEAR = "mostly_clear"; const val CLOUDY = "cloudy"; const val OVERCAST = "overcast"
    const val FOG = "fog"; const val DRIZZLE = "drizzle"; const val RAIN = "rain"; const val HEAVY_RAIN = "heavy_rain"; const val SHOWERS = "showers"
    const val SNOW = "snow"; const val SLEET = "sleet"; const val THUNDER = "thunder"; const val HAIL = "hail"; const val WIND = "wind"; const val HAZE = "haze"
    val ALL = listOf(CLEAR, MOSTLY_CLEAR, PARTLY, CLOUDY, OVERCAST, FOG, DRIZZLE, RAIN, HEAVY_RAIN, SHOWERS, SNOW, SLEET, THUNDER, HAIL, WIND, HAZE)

    /** WMO 4677 code (as used by Open-Meteo) → art key. −1 / unknown → clear. */
    fun key(code: Int): String = when (code) {
        0 -> CLEAR; 1 -> MOSTLY_CLEAR; 2 -> PARTLY; 3 -> OVERCAST; 45, 48 -> FOG
        51, 53 -> DRIZZLE; 55 -> RAIN; 56, 57, 66, 67 -> SLEET; 61, 63 -> RAIN; 65 -> HEAVY_RAIN
        71, 73, 75, 77, 85, 86 -> SNOW; 80, 81 -> SHOWERS; 82 -> HEAVY_RAIN; 95, 97 -> THUNDER; 96, 99 -> HAIL
        in 4..9 -> HAZE   // WMO 4..9: smoke / haze / dust (Open-Meteo does not emit these, kept for completeness)
        else -> CLEAR }
    /** conv.WeatherCodes icon key («partly_cloudy_day», «rain_heavy», «thunder_hail» …) → art key. */
    fun keyOfIcon(icon: String): String { val k = icon.removeSuffix("_day").removeSuffix("_night"); return when {
        k == "clear" -> CLEAR; k == "mostly_clear" -> MOSTLY_CLEAR; k == "partly_cloudy" -> PARTLY; k == "overcast" -> OVERCAST; k == "cloudy" -> CLOUDY
        k.startsWith("fog") -> FOG; k.contains("hail") -> HAIL; k.startsWith("thunder") -> THUNDER; k.startsWith("freezing") -> SLEET
        k.startsWith("snow") -> SNOW; k == "showers_heavy" || k == "rain_heavy" -> HEAVY_RAIN; k.startsWith("showers") -> SHOWERS
        k == "drizzle_heavy" || k.startsWith("rain") -> RAIN; k.startsWith("drizzle") -> DRIZZLE; k == "wind" -> WIND; k == "haze" || k == "dust" -> HAZE
        else -> CLOUDY } }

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

    // ---------------------------------------------------------------- minimal line icons (one colour, no fills, no gradients)
    /** Ink for a weather icon on the app / widget surface: secondary text grey of the minimal palette. */
    fun ink(dark: Boolean): Int = if (dark) M3.Min.INK2_D else M3.Min.INK2_L
    /** Outline cloud (Material «cloud» geometry, 24 × 16 grid) of width [w] centred at ([cx],[cy]). */
    fun lineCloud(g: G2, cx: Float, cy: Float, w: Float, sw: Float, c: Int) {
        val k = w / 24f
        fun x(v: Float) = cx + (v - 12f) * k
        fun y(v: Float) = cy + (v - 12f) * k
        val p = Path2().moveTo(x(19.35f), y(10.04f)).cubicTo(x(18.67f), y(6.59f), x(15.64f), y(4f), x(12f), y(4f))
            .cubicTo(x(9.11f), y(4f), x(6.6f), y(5.64f), x(5.35f), y(8.04f)).cubicTo(x(2.34f), y(8.36f), x(0f), y(10.91f), x(0f), y(14f))
            .cubicTo(x(0f), y(17.31f), x(2.69f), y(20f), x(6f), y(20f)).lineTo(x(19f), y(20f))
            .cubicTo(x(21.76f), y(20f), x(24f), y(17.76f), x(24f), y(15f)).cubicTo(x(24f), y(12.36f), x(21.95f), y(10.22f), x(19.35f), y(10.04f)).close()
        g.strokePath(p, sw, c)
    }
    /** Outline sun; [partial] leaves out the lower-left quarter (where a cloud sits in front of it). */
    fun lineSun(g: G2, cx: Float, cy: Float, r: Float, sw: Float, c: Int, partial: Boolean = false) {
        if (partial) g.strokeArc(cx, cy, r, 180f, 270f, sw, c) else g.strokeCircle(cx, cy, r, sw, c)
        for (i in 0 until 8) { if (partial && (i == 2 || i == 3 || i == 4)) continue; val a = (i * PI / 4).toFloat()
            g.line(cx + cos(a) * r * 1.45f, cy + sin(a) * r * 1.45f, cx + cos(a) * r * 1.85f, cy + sin(a) * r * 1.85f, sw, c) }
    }
    /** Outline crescent Moon. */
    fun lineMoon(g: G2, cx: Float, cy: Float, r: Float, sw: Float, c: Int) {
        val ang = -35.0 * PI / 180; val d = r * .52f; val r2 = r * .86f
        val ix = cx + d * cos(ang).toFloat(); val iy = cy + d * sin(ang).toFloat()
        val a = acos(((d * d + r * r - r2 * r2) / (2 * d * r)).toDouble().coerceIn(-1.0, 1.0)); val b = acos(((d * d + r2 * r2 - r * r) / (2 * d * r2)).toDouble().coerceIn(-1.0, 1.0))
        val p = Path2(); val s0 = ang + a
        p.moveTo(cx + r * cos(s0).toFloat(), cy + r * sin(s0).toFloat())
        arc(p, cx, cy, r, s0, ang - a + 2 * PI); arc(p, ix, iy, r2, ang + PI + b, ang + PI - b); p.close()
        g.strokePath(p, sw, c)
    }

    /** The icon for [key] (an art key, a conv icon key or a «…_night» key) in a box of size [s] centred at ([cx],[cy]).
     *  Minimal look: a single-colour line drawing ([color], default the secondary ink for [dark]). */
    fun icon(g: G2, key0: String, cx: Float, cy: Float, s: Float, night: Boolean = key0.endsWith("_night"), dark: Boolean = true, color: Int = 0) {
        val k = if (key0 in ALL) key0 else keyOfIcon(key0)
        val c = if (color != 0) color else ink(dark); val sw = max(1.4f, s * .05f)
        fun body(x: Float, y: Float, r: Float, partial: Boolean) = if (night) lineMoon(g, x, y, r, sw, c) else lineSun(g, x, y, r, sw, c, partial)
        fun cl(x: Float, y: Float, w: Float) = lineCloud(g, x, y, w, sw, c)
        fun drops(x0: Float, y: Float, w: Float, n: Int) { for (i in 0 until n) { val x = x0 - w / 2 + i * (w / max(1, n - 1)); val yy = y + (i % 2) * s * .06f
            g.line(x + s * .03f, yy, x - s * .03f, yy + s * .13f, sw, c) } }
        fun flakes(x0: Float, y: Float, w: Float, n: Int) { for (i in 0 until n) { val x = x0 - w / 2 + i * (w / max(1, n - 1)); val yy = y + s * .05f + (i % 2) * s * .08f; val r = s * .05f
            for (q in 0 until 3) { val a = (q * PI / 3).toFloat(); g.line(x - cos(a) * r, yy - sin(a) * r, x + cos(a) * r, yy + sin(a) * r, sw * .8f, c) } } }
        fun bolt(x: Float, y: Float, z: Float) { g.strokePath(Path2().moveTo(x + z * .06f, y).lineTo(x - z * .08f, y + z * .18f).lineTo(x + z * .03f, y + z * .18f).lineTo(x - z * .05f, y + z * .34f), sw, c) }
        when (k) {
            CLEAR -> body(cx, cy, s * .2f, false)
            MOSTLY_CLEAR -> { body(cx + s * .1f, cy - s * .1f, s * .17f, true); cl(cx - s * .08f, cy + s * .14f, s * .5f) }
            PARTLY -> { body(cx + s * .14f, cy - s * .14f, s * .15f, true); cl(cx - s * .04f, cy + s * .08f, s * .68f) }
            CLOUDY, OVERCAST -> cl(cx, cy, s * .78f)
            FOG -> { cl(cx, cy - s * .12f, s * .62f); for (i in 0..1) { val y = cy + s * (.2f + i * .12f); g.line(cx - s * .32f + i * s * .08f, y, cx + s * .32f - i * s * .04f, y, sw, c) } }
            DRIZZLE -> { cl(cx, cy - s * .1f, s * .72f); drops(cx, cy + s * .22f, s * .3f, 2) }
            RAIN, SHOWERS -> { if (k == SHOWERS) body(cx + s * .2f, cy - s * .24f, s * .11f, true); cl(cx, cy - s * .1f, s * .72f); drops(cx, cy + s * .22f, s * .4f, 3) }
            HEAVY_RAIN -> { cl(cx, cy - s * .1f, s * .74f); drops(cx, cy + s * .2f, s * .52f, 4) }
            SNOW -> { cl(cx, cy - s * .1f, s * .72f); flakes(cx, cy + s * .18f, s * .4f, 3) }
            SLEET -> { cl(cx, cy - s * .1f, s * .72f); drops(cx - s * .1f, cy + s * .22f, s * .14f, 2); flakes(cx + s * .16f, cy + s * .18f, s * .1f, 1) }
            THUNDER -> { cl(cx, cy - s * .12f, s * .74f); bolt(cx, cy + s * .14f, s) }
            HAIL -> { cl(cx, cy - s * .12f, s * .74f); bolt(cx + s * .1f, cy + s * .14f, s * .8f)
                for (i in 0..1) g.strokeCircle(cx - s * .16f + i * s * .1f, cy + s * (.24f + (i % 2) * .08f), s * .035f, sw * .8f, c) }
            WIND -> for ((i, len) in listOf(.58f, .72f, .46f).withIndex()) { val y = cy - s * .18f + i * s * .18f; val x0 = cx - s * .34f; val x1 = x0 + s * len
                g.line(x0, y, x1, y, sw, c); g.strokeArc(x1, y - s * .07f, s * .07f, 90f, -250f, sw, c) }
            HAZE -> { body(cx, cy - s * .12f, s * .15f, false)
                for (i in 0..1) { val y = cy + s * (.18f + i * .1f); g.line(cx - s * .34f + i * s * .05f, y, cx + s * .34f - i * s * .06f, y, sw, c) } }
            else -> cl(cx, cy, s * .78f)
        }
    }
}
