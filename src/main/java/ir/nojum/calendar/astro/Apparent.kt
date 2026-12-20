package ir.nojum.calendar.astro

import ir.nojum.calendar.astro.AMath.DEG
import ir.nojum.calendar.astro.AMath.RAD
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * v12.0.6 (NEXT_BATCH item 1): apparent place of a star / fixed direction, completing the chain used by the planets:
 *   catalogue J2000 + proper motion → precession IAU 1976 (EarthFrame.precessionMatrix) → nutation IAU 1980 (rotation
 *   R1(−ε)·R3(−Δψ)·R1(ε₀), Meeus 23) → annual aberration (vector form u' = norm(u + v⊕/c), v⊕ = Earth's heliocentric velocity of
 *   date from VSOP87 by central difference) → [refraction is applied in the horizontal frame: EarthFrame.refractionDeg].
 * Light deflection by the Sun (< 0.02″ except near the Sun) and annual parallax (< 0.8″) are not applied.
 */
object Apparent {
    const val C_AU_PER_DAY = 173.1446326846693
    class Frame(val jde: Double, val n: DoubleArray /* mean-of-date eq → true-of-date eq */, val vx: Double, val vy: Double, val vz: Double /* v/c, true eq of date */)

    /** v12.4 perf (astro review #2): one frame per instant — star lists call this once per star for the same jde (2 VSOP Earths + nutation each). */
    fun frame(jde: Double): Frame { val c = last; if (c != null && c.jde == jde) return c; return frame0(jde).also { last = it } }
    @Volatile private var last: Frame? = null
    private fun frame0(jde: Double): Frame {
        val nut = EarthFrame.nutation(jde); val e0 = EarthFrame.meanObliquity(jde); val e = e0 + nut.dEps; val dp = nut.dPsi
        // N = R1(−ε) · R3(−Δψ) · R1(ε₀)   (column-vector convention, R1(a) = rotation about x by a)
        fun r1(a: Double) = doubleArrayOf(1.0, 0.0, 0.0, 0.0, cos(a), sin(a), 0.0, -sin(a), cos(a))
        fun r3(a: Double) = doubleArrayOf(cos(a), sin(a), 0.0, -sin(a), cos(a), 0.0, 0.0, 0.0, 1.0)
        fun mul(a: DoubleArray, b: DoubleArray) = DoubleArray(9) { i -> val r = i / 3; val c = i % 3; a[r * 3] * b[c] + a[r * 3 + 1] * b[3 + c] + a[r * 3 + 2] * b[6 + c] }
        val n = mul(r1(-e), mul(r3(-dp), r1(e0)))
        // Earth velocity (heliocentric, ecliptic of date) by central difference of VSOP87D, AU/day → equatorial of date
        val h = 0.05
        fun rect(s: Spherical) = doubleArrayOf(s.r * cos(s.lat) * cos(s.lon), s.r * cos(s.lat) * sin(s.lon), s.r * sin(s.lat))
        val a = rect(Vsop87.heliocentric(2, jde + h)); val b = rect(Vsop87.heliocentric(2, jde - h))
        val vx = (a[0] - b[0]) / (2 * h); val vy = (a[1] - b[1]) / (2 * h); val vz = (a[2] - b[2]) / (2 * h)
        val ex = vx; val ey = vy * cos(e) - vz * sin(e); val ez = vy * sin(e) + vz * cos(e)
        return Frame(jde, n, ex / C_AU_PER_DAY, ey / C_AU_PER_DAY, ez / C_AU_PER_DAY)
    }
    /** Mean-of-date equatorial unit vector → apparent (true equator & equinox of date, aberrated) unit vector, in place. */
    fun apply(f: Frame, v: DoubleArray) {
        val n = f.n; val x = n[0] * v[0] + n[1] * v[1] + n[2] * v[2]; val y = n[3] * v[0] + n[4] * v[1] + n[5] * v[2]; val z = n[6] * v[0] + n[7] * v[1] + n[8] * v[2]
        val ax = x + f.vx; val ay = y + f.vy; val az = z + f.vz; val l = sqrt(ax * ax + ay * ay + az * az)
        v[0] = ax / l; v[1] = ay / l; v[2] = az / l
    }
    /** Apparent RA/Dec (degrees) from mean-of-date RA/Dec (degrees). */
    fun raDec(f: Frame, raDeg: Double, decDeg: Double): Pair<Double, Double> {
        val r = raDeg * DEG; val d = decDeg * DEG; val v = doubleArrayOf(cos(d) * cos(r), cos(d) * sin(r), sin(d)); apply(f, v)
        var ra = atan2(v[1], v[0]) * RAD; if (ra < 0) ra += 360.0
        return ra to asin(v[2].coerceIn(-1.0, 1.0)) * RAD
    }
}
