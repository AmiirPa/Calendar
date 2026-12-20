package ir.nojum.calendar.astro

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.floor

/** Calendar date with fractional day (proleptic Julian before 1582-10-15, Gregorian after). */
data class CalDate(val year: Int, val month: Int, val day: Double)

/**
 * Time scales. Conventions used everywhere in this package:
 *  - "ms" = epoch milliseconds UTC (java/Android time),
 *  - "jd" = Julian Day in UT (≈UT1 = UTC within 0.9 s),
 *  - "jde" = Julian Ephemeris Day (TT ≈ TDB), jde = jd + ΔT/86400.
 */
object AstroTime {
    const val J2000 = 2451545.0
    const val JD_UNIX_EPOCH = 2440587.5
    /** B1875.0 (epoch of the IAU constellation boundaries). */
    const val B1875 = 2405889.258550475

    fun jdFromMillis(ms: Long): Double = ms / 86400000.0 + JD_UNIX_EPOCH
    fun jdFromMillis(ms: Double): Double = ms / 86400000.0 + JD_UNIX_EPOCH
    fun millisFromJd(jd: Double): Long = Math.round((jd - JD_UNIX_EPOCH) * 86400000.0)
    fun millisFromJdD(jd: Double): Double = (jd - JD_UNIX_EPOCH) * 86400000.0

    /** Meeus 7.1. Gregorian calendar from 1582-10-15, Julian before. */
    fun jdFromCalendar(year: Int, month: Int, day: Double): Double {
        var y = year; var m = month
        if (m <= 2) { y -= 1; m += 12 }
        val gregorian = year > 1582 || (year == 1582 && (month > 10 || (month == 10 && day >= 15)))
        val b = if (gregorian) { val a = floor(y / 100.0); 2 - a + floor(a / 4) } else 0.0
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    /** Meeus ch.7 inverse. */
    fun calendarFromJd(jd: Double): CalDate {
        val j = jd + 0.5
        val z = floor(j); val f = j - z
        val a = if (z < 2299161) z else { val al = floor((z - 1867216.25) / 36524.25); z + 1 + al - floor(al / 4) }
        val b = a + 1524; val c = floor((b - 122.1) / 365.25); val d = floor(365.25 * c); val e = floor((b - d) / 30.6001)
        val day = b - d - floor(30.6001 * e) + f
        val month = if (e < 14) e - 1 else e - 13
        val year = if (month > 2) c - 4716 else c - 4715
        return CalDate(year.toInt(), month.toInt(), day)
    }

    fun jdFromLocal(dt: LocalDateTime, zone: ZoneId): Double = jdFromMillis(dt.atZone(zone).toInstant().toEpochMilli())
    fun localFromJd(jd: Double, zone: ZoneId): LocalDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(millisFromJd(jd)), zone)
    fun utcString(jd: Double): String = LocalDateTime.ofInstant(Instant.ofEpochMilli(millisFromJd(jd)), ZoneOffset.UTC).toString()

    /** Decimal year of a JD (good enough for ΔT). */
    fun decimalYear(jd: Double): Double = 2000.0 + (jd - J2000) / 365.2425

    /**
     * ΔT = TT − UT in seconds.
     *  - before 1657: Espenak & Meeus (2006) polynomials;
     *  - 1657–1973: half-yearly historic table (Stephenson & Morrison / Astronomical Almanac);
     *  - 1973.08–2026.75: monthly observed values, USNO (maia.usno.navy.mil/ser7/deltat.data);
     *  - after: linear 0.1 s/yr drift (IERS trend 2023–2026) blended quadratically into the long-term
     *    Morrison–Stephenson parabola −20+32u² at 2150. Uncertainty grows ≈±1 s by 2030, ±10 s by 2050.
     */
    fun deltaT(jd: Double): Double {
        val y = decimalYear(jd)
        val mFirst = AstroTables.DT_MONTH_FIRST
        val mt = AstroTables.DT_MONTH
        val mLast = mFirst + (mt.size - 1) / 12.0
        return when {
            y < -500 -> { val u = (y - 1820) / 100; -20 + 32 * u * u }
            y < 500 -> AMath.horner(y / 100, 10583.6, -1014.41, 33.78311, -5.952053, -0.1798452, 0.022174192, 0.0090316521)
            y < 1600 -> AMath.horner((y - 1000) / 100, 1574.2, -556.01, 71.23472, 0.319781, -0.8503463, -0.005050998, 0.0083572073)
            y < AstroTables.DT_HIST_FIRST -> AMath.horner(y - 1600, 120.0, -0.9808, -0.01532, 1.0 / 7129)
            y < mFirst -> interp(AstroTables.DT_HIST, AstroTables.DT_HIST_FIRST, AstroTables.DT_HIST_STEP, y)
            y <= mLast -> interp(mt, mFirst, 1.0 / 12.0, y)
            y < 2150 -> {
                val d0 = mt[mt.size - 1]; val dy = y - mLast; val span = 2150.0 - mLast
                val target = -20 + 32 * ((2150.0 - 1820) / 100).let { it * it }
                val k = (target - d0 - 0.1 * span) / (span * span)
                d0 + 0.1 * dy + k * dy * dy
            }
            else -> { val u = (y - 1820) / 100; -20 + 32 * u * u }
        }
    }

    private fun interp(t: DoubleArray, first: Double, step: Double, y: Double): Double {
        val x = (y - first) / step
        val i = floor(x).toInt().coerceIn(0, t.size - 2)
        val f = x - i
        return t[i] + (t[i + 1] - t[i]) * f
    }

    /** UT Julian Day → TT Julian Ephemeris Day. */
    fun jdeFromJd(jd: Double): Double = jd + deltaT(jd) / 86400.0
    /** TT → UT (one fixed-point step is exact to µs since ΔT varies slowly). */
    fun jdFromJde(jde: Double): Double { var jd = jde - deltaT(jde) / 86400.0; jd = jde - deltaT(jd) / 86400.0; return jd }

    /** Julian centuries TT since J2000. */
    fun centuries(jde: Double) = (jde - J2000) / 36525.0
}
