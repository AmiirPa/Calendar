package ir.nojum.calendar.cal

import kotlin.math.*

/**
 * Small self-contained time / Julian Day helpers for Module B (no dependency on astro/).
 * JDN = integer Julian Day Number of a civil day (noon-based). JD = continuous Julian Date (UT unless noted).
 */
object CalMath {
    const val DEG = PI / 180.0
    const val RAD = 180.0 / PI
    const val J2000 = 2451545.0
    /** JD of Unix epoch 1970-01-01T00:00Z */
    const val JD_UNIX = 2440587.5

    fun floorDiv(a: Long, b: Long): Long = Math.floorDiv(a, b)
    fun floorDiv(a: Int, b: Int): Int = Math.floorDiv(a, b)
    fun mod(a: Double, m: Double): Double { val r = a % m; return if (r < 0) r + m else r }
    fun norm360(a: Double) = mod(a, 360.0)
    /** normalize to (-180, 180] */
    fun norm180(a: Double): Double { val x = norm360(a); return if (x > 180) x - 360 else x }

    // ---------- Gregorian (proleptic) <-> JDN ----------
    fun gregorianToJdn(y: Int, m: Int, d: Int): Int {
        val a = (14 - m) / 12
        val yy = y + 4800 - a
        val mm = m + 12 * a - 3
        return d + (153 * mm + 2) / 5 + 365 * yy + floorDiv(yy, 4) - floorDiv(yy, 100) + floorDiv(yy, 400) - 32045
    }

    /** returns intArrayOf(y, m, d) */
    fun jdnToGregorian(jdn: Int): IntArray {
        val a = jdn + 32044
        val b = (4 * a + 3) / 146097
        val c = a - 146097 * b / 4
        val d = (4 * c + 3) / 1461
        val e = c - 1461 * d / 4
        val m = (5 * e + 2) / 153
        val day = e - (153 * m + 2) / 5 + 1
        val month = m + 3 - 12 * (m / 10)
        val year = 100 * b + d - 4800 + m / 10
        return intArrayOf(year, month, day)
    }

    fun isGregorianLeap(y: Int) = (y % 4 == 0 && y % 100 != 0) || y % 400 == 0
    fun gregorianMonthLength(y: Int, m: Int) = when (m) {
        1, 3, 5, 7, 8, 10, 12 -> 31; 4, 6, 9, 11 -> 30; else -> if (isGregorianLeap(y)) 29 else 28
    }

    /** 0 = Saturday ... 6 = Friday (Iranian week). */
    fun weekdaySat0(jdn: Int): Int = Math.floorMod(jdn + 2, 7)
    /** ISO: 1 = Monday ... 7 = Sunday */
    fun weekdayIso(jdn: Int): Int = Math.floorMod(jdn, 7) + 1

    /** JD (UT) at 00:00 UT of the civil day [jdn]. */
    fun jdAtMidnight(jdn: Int) = jdn - 0.5

    fun millisToJd(ms: Long) = ms / 86400000.0 + JD_UNIX
    fun jdToMillis(jd: Double): Long = Math.round((jd - JD_UNIX) * 86400000.0)

    /** JDN of the local civil date that contains epoch millis [ms] at a fixed UTC offset (minutes). */
    fun jdnOfMillis(ms: Long, offsetMinutes: Int): Int =
        (Math.floorDiv(ms + offsetMinutes * 60000L, 86400000L) + 2440588L).toInt()

    /** Epoch millis of local midnight of [jdn] at UTC offset (minutes). */
    fun millisOfJdnMidnight(jdn: Int, offsetMinutes: Int): Long =
        (jdn - 2440588L) * 86400000L - offsetMinutes * 60000L

    /**
     * ΔT = TT − UT in seconds. L5: ONE model app-wide — [deltaTModel] (JD → s) is wired by the host to astro.AstroTime.deltaT
     * (IERS/USNO monthly table, ≈ 69 s in 2026, smooth extrapolation to 2150; gfx/data/Real.install does it — the cal module cannot
     * depend on astro/). Unwired (plain JVM tests) or failing, the Espenak & Meeus polynomials ([deltaTPoly], ≈ 71.7 s for 2026) apply.
     */
    @JvmStatic @Volatile var deltaTModel: ((Double) -> Double)? = null
    fun deltaT(yearFrac: Double): Double =
        deltaTModel?.let { m -> try { m(J2000 + (yearFrac - 2000.0) * 365.25) } catch (_: Throwable) { null } } ?: deltaTPoly(yearFrac)

    /** Espenak & Meeus (NASA, 2006) polynomial expressions; adequate (few s) 1600–2150. */
    fun deltaTPoly(yearFrac: Double): Double {
        val y = yearFrac
        return when {
            y < 1600 -> { val u = (y - 1820) / 100; -20 + 32 * u * u }
            y < 1700 -> { val t = y - 1600; 120 - 0.9808 * t - 0.01532 * t * t + t * t * t / 7129 }
            y < 1800 -> { val t = y - 1700; 8.83 + 0.1603 * t - 0.0059285 * t * t + 0.00013336 * t * t * t - t.pow(4) / 1174000 }
            y < 1860 -> { val t = y - 1800
                13.72 - 0.332447 * t + 0.0068612 * t * t + 0.0041116 * t.pow(3) - 0.00037436 * t.pow(4) +
                    0.0000121272 * t.pow(5) - 0.0000001699 * t.pow(6) + 0.000000000875 * t.pow(7) }
            y < 1900 -> { val t = y - 1860
                7.62 + 0.5737 * t - 0.251754 * t * t + 0.01680668 * t.pow(3) - 0.0004473624 * t.pow(4) + t.pow(5) / 233174 }
            y < 1920 -> { val t = y - 1900; -2.79 + 1.494119 * t - 0.0598939 * t * t + 0.0061966 * t.pow(3) - 0.000197 * t.pow(4) }
            y < 1941 -> { val t = y - 1920; 21.20 + 0.84493 * t - 0.076100 * t * t + 0.0020936 * t.pow(3) }
            y < 1961 -> { val t = y - 1950; 29.07 + 0.407 * t - t * t / 233 + t.pow(3) / 2547 }
            y < 1986 -> { val t = y - 1975; 45.45 + 1.067 * t - t * t / 260 - t.pow(3) / 718 }
            y < 2005 -> { val t = y - 2000
                63.86 + 0.3345 * t - 0.060374 * t * t + 0.0017275 * t.pow(3) + 0.000651814 * t.pow(4) + 0.00002373599 * t.pow(5) }
            // 2005–2050: NASA polynomial over-predicts by ~4 s in the 2020s; blended with observed ~69.2 s (2024)
            y < 2050 -> { val t = y - 2000; 62.92 + 0.32217 * t + 0.005589 * t * t - 3.5 * (1 - abs(t - 25) / 25).coerceAtLeast(0.0) }
            y < 2150 -> { val u = (y - 1820) / 100; -20 + 32 * u * u - 0.5628 * (2150 - y) }
            else -> { val u = (y - 1820) / 100; -20 + 32 * u * u }
        }
    }

    fun yearFracOfJd(jd: Double): Double = 2000.0 + (jd - J2000) / 365.25
}
