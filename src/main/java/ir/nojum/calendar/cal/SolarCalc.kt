package ir.nojum.calendar.cal

import ir.nojum.calendar.cal.CalMath.DEG
import ir.nojum.calendar.cal.CalMath.RAD
import kotlin.math.*

/**
 * Compact solar position (Meeus "Astronomical Algorithms" ch. 25 low-precision / NOAA solar calculator).
 * Accuracy ≈ 0.01° in longitude & declination, ≈ 2–3 s in equation of time for 1800–2200.
 * Also: equinox / solstice instants (Meeus ch. 27, tables 27.B + 27.C, 1000–3000 CE, error < 1 min).
 */
object SolarCalc {

    class SunPos(
        val jdUT: Double,
        /** apparent geocentric ecliptic longitude, degrees */
        val lambda: Double,
        /** apparent right ascension, degrees */
        val ra: Double,
        /** apparent declination, degrees */
        val dec: Double,
        /** equation of time in minutes (apparent − mean solar time) */
        val eqTimeMin: Double,
        /** distance in AU */
        val distAU: Double,
        /** true obliquity, degrees */
        val obliquity: Double,
    ) {
        /** apparent angular semi-diameter, degrees */
        val semiDiameter get() = 0.266563 / distAU
    }

    fun position(jdUT: Double): SunPos {
        val jde = jdUT + CalMath.deltaT(CalMath.yearFracOfJd(jdUT)) / 86400.0
        val t = (jde - CalMath.J2000) / 36525.0
        val l0 = CalMath.norm360(280.46646 + t * (36000.76983 + t * 0.0003032))
        val m = CalMath.norm360(357.52911 + t * (35999.05029 - 0.0001537 * t))
        val e = 0.016708634 - t * (0.000042037 + 0.0000001267 * t)
        val mr = m * DEG
        val c = (1.914602 - t * (0.004817 + 0.000014 * t)) * sin(mr) +
            (0.019993 - 0.000101 * t) * sin(2 * mr) + 0.000289 * sin(3 * mr)
        val trueLong = l0 + c
        val nu = (m + c) * DEG
        val r = 1.000001018 * (1 - e * e) / (1 + e * cos(nu))
        val omega = (125.04 - 1934.136 * t) * DEG
        val lambda = CalMath.norm360(trueLong - 0.00569 - 0.00478 * sin(omega))
        val eps0 = 23.0 + (26.0 + (21.448 - t * (46.8150 + t * (0.00059 - t * 0.001813))) / 60.0) / 60.0
        val eps = eps0 + 0.00256 * cos(omega)
        val lr = lambda * DEG
        val er = eps * DEG
        val ra = CalMath.norm360(atan2(cos(er) * sin(lr), cos(lr)) * RAD)
        val dec = asin(sin(er) * sin(lr)) * RAD
        // Equation of time (Meeus 28.3 / NOAA), uses mean obliquity term y = tan²(ε/2)
        val y = tan(er / 2).pow(2)
        val l0r = l0 * DEG
        val eqt = y * sin(2 * l0r) - 2 * e * sin(mr) + 4 * e * y * sin(mr) * cos(2 * l0r) -
            0.5 * y * y * sin(4 * l0r) - 1.25 * e * e * sin(2 * mr)
        return SunPos(jdUT, lambda, ra, dec, eqt * RAD * 4.0, r, eps)
    }

    // ---------------- Equinoxes & solstices ----------------
    /** kind: 0 = March equinox, 1 = June solstice, 2 = September equinox, 3 = December solstice. Returns JDE (TT). */
    fun seasonJde(year: Int, kind: Int): Double {
        val y = (year - 2000) / 1000.0
        val jde0 = when (kind) {
            0 -> 2451623.80984 + y * (365242.37404 + y * (0.05169 + y * (-0.00411 + y * -0.00057)))
            1 -> 2451716.56767 + y * (365241.62603 + y * (0.00325 + y * (0.00888 + y * -0.00030)))
            2 -> 2451810.21715 + y * (365242.01767 + y * (-0.11575 + y * (0.00337 + y * 0.00078)))
            else -> 2451900.05952 + y * (365242.74049 + y * (-0.06223 + y * (-0.00823 + y * 0.00032)))
        }
        val t = (jde0 - CalMath.J2000) / 36525.0
        val w = (35999.373 * t - 2.47) * DEG
        val dl = 1 + 0.0334 * cos(w) + 0.0007 * cos(2 * w)
        var s = 0.0
        for (i in PA.indices) s += PA[i] * cos((PB[i] + PC[i] * t) * DEG)
        return jde0 + 0.00001 * s / dl
    }

    /** Season instant in UT (JD). */
    fun seasonJdUT(year: Int, kind: Int): Double {
        val jde = seasonJde(year, kind)
        return jde - CalMath.deltaT(CalMath.yearFracOfJd(jde)) / 86400.0
    }

    private val PA = doubleArrayOf(485.0, 203.0, 199.0, 182.0, 156.0, 136.0, 77.0, 74.0, 70.0, 58.0, 52.0, 50.0,
        45.0, 44.0, 29.0, 18.0, 17.0, 16.0, 14.0, 12.0, 12.0, 12.0, 9.0, 8.0)
    private val PB = doubleArrayOf(324.96, 337.23, 342.08, 27.85, 73.14, 171.52, 222.54, 296.72, 243.58, 119.81, 297.17, 21.02,
        247.54, 325.15, 60.93, 155.12, 288.79, 198.04, 199.76, 95.39, 287.11, 320.81, 227.73, 15.45)
    private val PC = doubleArrayOf(1934.136, 32964.467, 20.186, 445267.112, 45036.886, 22518.443, 65928.934, 3034.906,
        9037.513, 33718.147, 150.678, 2281.232, 29929.562, 31555.956, 4443.417, 67555.328, 4562.452, 62894.029,
        31436.921, 14577.848, 31931.756, 34777.259, 1222.114, 16859.074)

    /** Altitude (deg) of the sun center for an observer, at jdUT (geometric, no refraction). */
    fun altitude(jdUT: Double, latDeg: Double, lonDeg: Double): Double {
        val p = position(jdUT)
        val h = localHourAngle(jdUT, lonDeg, p.ra)
        val lat = latDeg * DEG
        return asin(sin(lat) * sin(p.dec * DEG) + cos(lat) * cos(p.dec * DEG) * cos(h * DEG)) * RAD
    }

    /** Greenwich mean sidereal time in degrees (Meeus 12.4). */
    fun gmst(jdUT: Double): Double {
        val t = (jdUT - CalMath.J2000) / 36525.0
        return CalMath.norm360(280.46061837 + 360.98564736629 * (jdUT - CalMath.J2000) + t * t * (0.000387933 - t / 38710000.0))
    }

    fun localHourAngle(jdUT: Double, lonDeg: Double, raDeg: Double) = CalMath.norm180(gmst(jdUT) + lonDeg - raDeg)
}
