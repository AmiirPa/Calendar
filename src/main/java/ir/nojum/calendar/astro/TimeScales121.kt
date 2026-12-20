package ir.nojum.calendar.astro

import kotlin.math.floor
import kotlin.math.sin

/**
 * v12.1 (R01–R03, A22): civil and astronomical time scales.
 *  TAI−UTC from the IERS Bulletin C leap-second table (1972-01-01 … 2017-01-01, 37 s; no leap second announced since — Bulletin C 70, 2025).
 *  TT = TAI + 32.184 s (IAU 1991). GPS = TAI − 19 s (GPS epoch 1980-01-06). UT1 = TT − ΔT with ΔT from [AstroTime.deltaT]
 *  (model: Espenak–Meeus polynomials + recent observed values; the official UT1−UTC (DUT1) is published weekly in IERS Bulletin A,
 *  so the UT1 here is a model value, accurate to ~0.1 s for the current decade).
 *  TDB − TT: USNO Circular 179 eq. 2.6 (two-term series, error < 10 µs).
 */
object TimeScales {
    /** (UTC epoch ms at 00:00 UTC of the effective date, TAI−UTC seconds). */
    val LEAP: List<Pair<Long, Int>> = listOf(
        "1972-01-01" to 10, "1972-07-01" to 11, "1973-01-01" to 12, "1974-01-01" to 13, "1975-01-01" to 14, "1976-01-01" to 15,
        "1977-01-01" to 16, "1978-01-01" to 17, "1979-01-01" to 18, "1980-01-01" to 19, "1981-07-01" to 20, "1982-07-01" to 21,
        "1983-07-01" to 22, "1985-07-01" to 23, "1988-01-01" to 24, "1990-01-01" to 25, "1991-01-01" to 26, "1992-07-01" to 27,
        "1993-07-01" to 28, "1994-07-01" to 29, "1996-01-01" to 30, "1997-07-01" to 31, "1999-01-01" to 32, "2006-01-01" to 33,
        "2009-01-01" to 34, "2012-07-01" to 35, "2015-07-01" to 36, "2017-01-01" to 37,
    ).map { (d, s) -> java.time.LocalDate.parse(d).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli() to s }

    const val TT_MINUS_TAI = 32.184
    const val TAI_MINUS_GPS = 19.0
    const val SOURCE = "IERS Bulletin C (ثانیه‌های کبیسه)، IAU 1991 (TT)، USNO Circular 179 (TDB)، مدل ΔT همین برنامه (UT1)"

    /** TAI−UTC in seconds; NaN before 1972 (UTC then used fractional «rubber» seconds — not modelled). */
    fun taiMinusUtc(utcMs: Long): Double {
        if (utcMs < LEAP[0].first) return Double.NaN
        var v = 10
        for ((t, s) in LEAP) if (utcMs >= t) v = s else break
        return v.toDouble()
    }
    fun ttMinusUtc(utcMs: Long): Double { val l = taiMinusUtc(utcMs); return if (l.isNaN()) AstroTime.deltaT(AstroTime.jdFromMillis(utcMs)) else l + TT_MINUS_TAI }
    /** ΔT = TT − UT1 (model). */
    fun deltaT(utcMs: Long) = AstroTime.deltaT(AstroTime.jdFromMillis(utcMs))
    /** UT1 − UTC (model; official DUT1 in IERS Bulletin A is kept within ±0.9 s). */
    fun dut1(utcMs: Long): Double { val l = taiMinusUtc(utcMs); return if (l.isNaN()) Double.NaN else l + TT_MINUS_TAI - deltaT(utcMs) }
    fun gpsMinusUtc(utcMs: Long): Double { val l = taiMinusUtc(utcMs); return if (l.isNaN() || utcMs < 315964800000L) Double.NaN else l - TAI_MINUS_GPS }
    /** TDB − TT (seconds), USNO Circular 179 eq. 2.6. */
    fun tdbMinusTt(utcMs: Long): Double {
        val jd = AstroTime.jdFromMillis(utcMs)
        val g = Math.toRadians(357.53 + 0.98560028 * (jd - 2451545.0))
        return 0.001657 * sin(g) + 0.000014 * sin(2 * g)
    }
    fun jd(utcMs: Long) = AstroTime.jdFromMillis(utcMs)
    fun mjd(utcMs: Long) = jd(utcMs) - 2400000.5
    fun jdTT(utcMs: Long) = jd(utcMs) + ttMinusUtc(utcMs) / 86400.0
    fun msFromJd(jd: Double) = AstroTime.millisFromJd(jd)
    fun msFromMjd(mjd: Double) = AstroTime.millisFromJd(mjd + 2400000.5)
    /** GPS week and seconds of week. */
    fun gpsWeek(utcMs: Long): Pair<Int, Double> {
        val g = (utcMs - 315964800000L) / 1000.0 + gpsMinusUtc(utcMs)
        val w = floor(g / 604800.0).toInt(); return w to (g - w * 604800.0)
    }
    /** Greenwich / local mean and apparent sidereal time (degrees). */
    fun gmstDeg(utcMs: Long) = EarthFrame.gmstDeg(jd(utcMs))
    fun gastDeg(utcMs: Long) = EarthFrame.gastDeg(jd(utcMs))
    /** Leap seconds announced after [utcMs] (none known after 2017). */
    val lastLeap get() = LEAP.last()
}
