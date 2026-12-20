package ir.nojum.calendar.astro

import kotlin.math.abs

/**
 * v12.1 (G043, G046, G264, R13, A12, A13): Moon node crossings and apsides, found from the same apparent geocentric ephemeris
 * (ELP/MPP02) by scanning + bisection / golden-section refinement. Reference for tests: astronomy-engine searchMoonNode /
 * searchLunarApsis (test/v121/Ref121.kt).
 */
object MoonEvents {
    class NodeCrossing(val ms: Long, val ascending: Boolean, val lonDeg: Double)
    class Apsis(val ms: Long, val perigee: Boolean, val distKm: Double)

    private fun lat(t: Double) = Ephemeris.positionJd(Body.MOON, AstroTime.jdFromMillis(t), false).latDeg
    private fun dist(t: Double) = Ephemeris.positionJd(Body.MOON, AstroTime.jdFromMillis(t), false).distanceKm

    /** Moments the Moon's apparent ecliptic latitude crosses 0 in [fromMs, toMs) (≈ every 13.6 d). Precision < 1 s. */
    fun nodeCrossings(fromMs: Long, toMs: Long): List<NodeCrossing> {
        val out = ArrayList<NodeCrossing>(); val step = 6 * 3_600_000.0
        var t0 = fromMs.toDouble(); var b0 = lat(t0)
        while (t0 < toMs) {
            val t1 = t0 + step; val b1 = lat(t1)
            if (b0 == 0.0 || b0 * b1 < 0) {
                var a = t0; var b = t1; var fa = b0
                while (b - a > 500) { val m = (a + b) / 2; val fm = lat(m); if (fa * fm <= 0) b = m else { a = m; fa = fm } }
                val ms = ((a + b) / 2).toLong()
                out += NodeCrossing(ms, b1 > b0, Ephemeris.position(Body.MOON, ms, false).lonDeg)
            }
            t0 = t1; b0 = b1
        }
        return out
    }

    /** Perigees and apogees (geocentric distance extrema) in [fromMs, toMs). Precision ≈ 1 min (the extremum is flat). */
    fun apsides(fromMs: Long, toMs: Long): List<Apsis> {
        val out = ArrayList<Apsis>(); val step = 12 * 3_600_000.0
        var t = fromMs - step; var d0 = dist(t); var d1 = dist(t + step)
        while (t + step < toMs) {
            val d2 = dist(t + 2 * step)
            val isMin = d1 < d0 && d1 <= d2; val isMax = d1 > d0 && d1 >= d2
            if (isMin || isMax) {
                var a = t; var b = t + 2 * step; val g = 0.3819660112501051
                var c = a + g * (b - a); var d = b - g * (b - a)
                fun f(x: Double) = if (isMin) dist(x) else -dist(x)
                var fc = f(c); var fd = f(d)
                while (b - a > 20_000) { if (fc < fd) { b = d; d = c; fd = fc; c = a + g * (b - a); fc = f(c) } else { a = c; c = d; fc = fd; d = b - g * (b - a); fd = f(d) } }
                val ms = ((a + b) / 2).toLong()
                if (ms in fromMs until toMs) out += Apsis(ms, isMin, dist(ms.toDouble()))
            }
            t += step; d0 = d1; d1 = d2
        }
        return out
    }

    /** True (osculating) and mean ascending node longitudes (deg, of date) and the Moon's angular distance from the nearest node. */
    class NodeState(val trueNodeDeg: Double, val meanNodeDeg: Double, val moonLonDeg: Double, val moonLatDeg: Double, val fromAscDeg: Double, val nearest: String, val nearestDeg: Double)
    fun nodeState(ms: Long): NodeState {
        val tn = Ephemeris.position(Body.TRUE_NODE, ms, false).lonDeg
        val mn = Ephemeris.position(Body.MEAN_NODE, ms, false).lonDeg
        val m = Ephemeris.position(Body.MOON, ms, false)
        val fromAsc = AMath.norm360(m.lonDeg - tn)
        val dA = abs(AMath.norm180(m.lonDeg - tn)); val dD = abs(AMath.norm180(m.lonDeg - tn - 180))
        return NodeState(tn, mn, m.lonDeg, m.latDeg, fromAsc, if (dA <= dD) "رأس (گره‌ی صعودی)" else "ذنب (گره‌ی نزولی)", minOf(dA, dD))
    }

    /** Optical libration in longitude / latitude (deg), Meeus ch. 53 via [Lunar.libration]. */
    fun libration(ms: Long): Pair<Double, Double> { val p = Ephemeris.position(Body.MOON, ms, false); return Lunar.libration(p.jde, p.lonDeg, p.latDeg) }
}
