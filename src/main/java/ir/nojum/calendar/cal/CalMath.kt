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
    /** JD of the Unix epoch, 1970-01-01 00:00 UTC (review 4-L8: the old comment said 3:30 AM, UTC+03:30) */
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
     * ΔT = TT − UT in seconds: before 1657 Espenak & Meeus / Morrison–Stephenson expressions (unchanged, the Jalali rule
     * outside the official table depends on them); 1657 onwards the observed tables of [DeltaTData] (same as astro/AstroTime).
     */
    fun deltaT(yearFrac: Double): Double {
        val y = yearFrac
        return when {
            y < 1600 -> { val u = (y - 1820) / 100; -20 + 32 * u * u }
            y < DeltaTData.HIST_FIRST -> { val t = y - 1600; 120 - 0.9808 * t - 0.01532 * t * t + t * t * t / 7129 }
            // review 4-L3: 1657 onwards from the observed tables shared with astro/AstroTime (was: NASA polynomials, ~2.6 s high in 2026)
            y < DeltaTData.MONTH_FIRST -> dtInterp(DeltaTData.HIST, DeltaTData.HIST_FIRST, DeltaTData.HIST_STEP, y)
            y <= DT_MONTH_LAST -> dtInterp(DeltaTData.MONTH, DeltaTData.MONTH_FIRST, 1.0 / 12.0, y)
            y < 2150 -> {
                // after the last observation: +0.1 s/yr (IERS trend) blended quadratically into −20 + 32u² at 2150 (as astro/AstroTime)
                val mt = DeltaTData.MONTH; val d0 = mt[mt.size - 1]; val dy = y - DT_MONTH_LAST; val span = 2150.0 - DT_MONTH_LAST
                val target = -20 + 32 * ((2150.0 - 1820) / 100).let { it * it }
                val k = (target - d0 - 0.1 * span) / (span * span)
                d0 + 0.1 * dy + k * dy * dy
            }
            else -> { val u = (y - 1820) / 100; -20 + 32 * u * u }
        }
    }

    private val DT_MONTH_LAST get() = DeltaTData.MONTH_FIRST + (DeltaTData.MONTH.size - 1) / 12.0
    private fun dtInterp(t: DoubleArray, first: Double, step: Double, y: Double): Double {
        val x = (y - first) / step
        val i = Math.floor(x).toInt().coerceIn(0, t.size - 2)
        return t[i] + (t[i + 1] - t[i]) * (x - i)
    }

    fun yearFracOfJd(jd: Double): Double = 2000.0 + (jd - J2000) / 365.25
}
