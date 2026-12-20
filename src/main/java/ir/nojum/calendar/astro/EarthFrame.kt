package ir.nojum.calendar.astro

import ir.nojum.calendar.astro.AMath.ARCSEC
import ir.nojum.calendar.astro.AMath.DEG
import ir.nojum.calendar.astro.AMath.RAD
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** Nutation in longitude/obliquity (radians). */
data class Nutation(val dPsi: Double, val dEps: Double)

/** Observer on the Earth. lat/lon in degrees (east positive), elevation in metres above sea level. */
data class Observer(val latDeg: Double, val lonDeg: Double, val elevationM: Double = 0.0) {
    /** ρ·sinφ' and ρ·cosφ' (Earth radii), Meeus ch.11. */
    val rhoSinPhi: Double
    val rhoCosPhi: Double
    init {
        val f = 0.99664719
        val u = atan(f * tan(latDeg * DEG))
        rhoSinPhi = f * sin(u) + elevationM / 6378140.0 * sin(latDeg * DEG)
        rhoCosPhi = cos(u) + elevationM / 6378140.0 * cos(latDeg * DEG)
    }
}

/** Horizontal coordinates: azimuth from North through East, altitude; degrees. */
data class Horizontal(val azimuthDeg: Double, val altitudeDeg: Double)

/** Nutation, obliquity, sidereal time, precession and coordinate transforms (Meeus chs. 12, 13, 21, 22, 40). */
object EarthFrame {
    /** IAU 1980 nutation, 63 terms (Meeus Table 22.A). Accuracy ≈0.0003" vs. series, ≈0.05" vs IAU2000A. */
    fun nutation(jde: Double): Nutation {
        // v12.4 perf (astro review #7/#8): one ephemeris call computes nutation 2–4× for the same instant (positionJd, gast,
        // obliquity, light-time passes); a last-value cache makes the repeats free. Nutation is immutable → safe to share.
        val c = lastNut; if (c != null && c.first == jde) return c.second
        return nutation0(jde).also { lastNut = jde to it }
    }
    @Volatile private var lastNut: Pair<Double, Nutation>? = null
    private fun nutation0(jde: Double): Nutation {
        val t = AstroTime.centuries(jde)
        val d = AMath.horner(t, 297.85036, 445267.111480, -0.0019142, 1.0 / 189474) * DEG
        val m = AMath.horner(t, 357.52772, 35999.050340, -0.0001603, -1.0 / 300000) * DEG
        val mp = AMath.horner(t, 134.96298, 477198.867398, 0.0086972, 1.0 / 56250) * DEG
        val f = AMath.horner(t, 93.27191, 483202.017538, -0.0036825, 1.0 / 327270) * DEG
        val om = AMath.horner(t, 125.04452, -1934.136261, 0.0020708, 1.0 / 450000) * DEG
        val tab = AstroTables.NUTATION
        var dp = 0.0; var de = 0.0
        var i = tab.size - 9
        while (i >= 0) {
            val arg = tab[i] * d + tab[i + 1] * m + tab[i + 2] * mp + tab[i + 3] * f + tab[i + 4] * om
            dp += sin(arg) * (tab[i + 5] + tab[i + 6] * t)
            de += cos(arg) * (tab[i + 7] + tab[i + 8] * t)
            i -= 9
        }
        return Nutation(dp * 0.0001 * ARCSEC, de * 0.0001 * ARCSEC)
    }

    /** Mean obliquity, Laskar (Meeus 22.3), radians. Valid ±10000 yr. */
    fun meanObliquity(jde: Double): Double {
        val u = AstroTime.centuries(jde) / 100.0
        val sec = AMath.horner(u, 84381.448, -4680.93, -1.55, 1999.25, -51.38, -249.67, -39.05, 7.12, 27.87, 5.79, 2.45)
        return sec * ARCSEC
    }

    fun trueObliquity(jde: Double, nut: Nutation = nutation(jde)): Double = meanObliquity(jde) + nut.dEps

    /** Greenwich mean sidereal time, degrees (Meeus 12.4); jd is UT. */
    fun gmstDeg(jd: Double): Double {
        val t = (jd - AstroTime.J2000) / 36525.0
        return AMath.norm360(280.46061837 + 360.98564736629 * (jd - AstroTime.J2000) + t * t * (0.000387933 - t / 38710000.0))
    }

    /** Greenwich apparent sidereal time, degrees. */
    fun gastDeg(jd: Double, jde: Double = AstroTime.jdeFromJd(jd)): Double {
        val n = nutation(jde)
        return AMath.norm360(gmstDeg(jd) + n.dPsi * cos(trueObliquity(jde, n)) * RAD)
    }

    /** Local apparent sidereal time, degrees. */
    fun lastDeg(jd: Double, lonDeg: Double) = AMath.norm360(gastDeg(jd) + lonDeg)

    /**
     * Rigorous IAU 1976 equatorial precession matrix (Meeus 21.2–21.4) from mean equator/equinox of jde0 to jde.
     * Apply to a unit vector of mean RA/Dec at epoch jde0.
     */
    fun precessionMatrix(jde0: Double, jde: Double): Mat3 {
        val tt = AstroTime.centuries(jde0); val t = (jde - jde0) / 36525.0
        val zeta = ((2306.2181 + 1.39656 * tt - 0.000139 * tt * tt) * t + (0.30188 - 0.000344 * tt) * t * t + 0.017998 * t * t * t) * ARCSEC
        val z = ((2306.2181 + 1.39656 * tt - 0.000139 * tt * tt) * t + (1.09468 + 0.000066 * tt) * t * t + 0.018203 * t * t * t) * ARCSEC
        val th = ((2004.3109 - 0.85330 * tt - 0.000217 * tt * tt) * t - (0.42665 + 0.000217 * tt) * t * t - 0.041833 * t * t * t) * ARCSEC
        return Mat3.rotZ(-z) * Mat3.rotY(th) * Mat3.rotZ(-zeta)
    }

    /** Precess mean RA/Dec (degrees) between epochs. */
    fun precessEquatorial(raDeg: Double, decDeg: Double, jde0: Double, jde: Double): Pair<Double, Double> {
        val v = precessionMatrix(jde0, jde) * Vec3.fromSpherical(raDeg * DEG, decDeg * DEG)
        return Pair(v.lon() * RAD, v.lat() * RAD)
    }

    /** Precess ecliptic lon/lat (radians) from ecliptic/equinox of jde0 to jde (Meeus 21.5–21.7). */
    fun precessEcliptic(lon: Double, lat: Double, jde0: Double, jde: Double): Pair<Double, Double> {
        val tt = AstroTime.centuries(jde0); val t = (jde - jde0) / 36525.0
        val eta = ((47.0029 - 0.06603 * tt + 0.000598 * tt * tt) * t + (-0.03302 + 0.000598 * tt) * t * t + 0.000060 * t * t * t) * ARCSEC
        val pi = 174.876384 * DEG + (3289.4789 * tt + 0.60622 * tt * tt - (869.8089 + 0.50491 * tt) * t + 0.03536 * t * t) * ARCSEC
        val p = ((5029.0966 + 2.22226 * tt - 0.000042 * tt * tt) * t + (1.11113 - 0.000042 * tt) * t * t - 0.000006 * t * t * t) * ARCSEC
        val a = cos(eta) * cos(lat) * sin(pi - lon) - sin(eta) * sin(lat)
        val b = cos(lat) * cos(pi - lon)
        val c = cos(eta) * sin(lat) + sin(eta) * cos(lat) * sin(pi - lon)
        return Pair(AMath.norm2Pi(p + pi - atan2(a, b)), asin(c.coerceIn(-1.0, 1.0)))
    }

    /** General precession in longitude since J2000 (degrees), used for sidereal ayanamsa. */
    fun generalPrecessionDeg(jde: Double): Double {
        val t = AstroTime.centuries(jde)
        return (5029.0966 * t + 1.11113 * t * t - 0.000006 * t * t * t) / 3600.0
    }

    // ---- coordinate transforms (radians) ----
    /** ecliptic (λ,β) → equatorial (α,δ), radians. */
    fun eclToEq(lon: Double, lat: Double, eps: Double): Pair<Double, Double> {
        val ra = atan2(sin(lon) * cos(eps) - tan(lat) * sin(eps), cos(lon))
        val dec = asin((sin(lat) * cos(eps) + cos(lat) * sin(eps) * sin(lon)).coerceIn(-1.0, 1.0))
        return Pair(AMath.norm2Pi(ra), dec)
    }

    /** equatorial (α,δ) → ecliptic (λ,β), radians. */
    fun eqToEcl(ra: Double, dec: Double, eps: Double): Pair<Double, Double> {
        val lon = atan2(sin(ra) * cos(eps) + tan(dec) * sin(eps), cos(ra))
        val lat = asin((sin(dec) * cos(eps) - cos(dec) * sin(eps) * sin(ra)).coerceIn(-1.0, 1.0))
        return Pair(AMath.norm2Pi(lon), lat)
    }

    /** Hour angle & declination → horizontal; all degrees; azimuth from North, eastward. */
    fun horizontal(hourAngleDeg: Double, decDeg: Double, latDeg: Double): Horizontal {
        val h = hourAngleDeg * DEG; val d = decDeg * DEG; val p = latDeg * DEG
        val alt = asin((sin(p) * sin(d) + cos(p) * cos(d) * cos(h)).coerceIn(-1.0, 1.0))
        val az = atan2(-cos(d) * sin(h), sin(d) * cos(p) - cos(d) * sin(p) * cos(h))
        return Horizontal(AMath.norm360(az * RAD), alt * RAD)
    }

    /**
     * Atmospheric refraction (degrees) to add to a true altitude (Sæmundsson 1986, Meeus 16.4) at
     * pressure [pressureMbar] and temperature [tempC]. Returns 0 below −5°.
     */
    fun refractionDeg(trueAltDeg: Double, pressureMbar: Double = 1010.0, tempC: Double = 10.0): Double {
        if (trueAltDeg < -5.0) return 0.0
        val h = trueAltDeg.coerceAtLeast(-1.9)
        val r = 1.02 / tan((h + 10.3 / (h + 5.11)) * DEG) // arcmin
        return (r * pressureMbar / 1010.0 * 283.0 / (273.0 + tempC)) / 60.0
    }

    /**
     * Topocentric place: shift geocentric apparent RA/Dec (degrees) with distance [distKm] to the observer.
     * Returns (ra°, dec°, distanceKm). Exact vector method (equivalent to Meeus 40.2–40.3).
     */
    fun topocentric(raDeg: Double, decDeg: Double, distKm: Double, jd: Double, obs: Observer): Triple<Double, Double, Double> {
        val lst = lastDeg(jd, obs.lonDeg) * DEG
        val g = Vec3.fromSpherical(raDeg * DEG, decDeg * DEG, distKm)
        val re = AMath.EARTH_RADIUS_KM
        val o = Vec3(re * obs.rhoCosPhi * cos(lst), re * obs.rhoCosPhi * sin(lst), re * obs.rhoSinPhi)
        val t = g - o
        return Triple(t.lon() * RAD, t.lat() * RAD, t.norm())
    }

    /** Angular distance on the sky of two points given in degrees (any spherical system). */
    fun separation(lon1: Double, lat1: Double, lon2: Double, lat2: Double) = AMath.separationDeg(lon1, lat1, lon2, lat2)

    internal fun sqr(x: Double) = x * x
    internal fun hypot3(a: Double, b: Double, c: Double) = sqrt(a * a + b * b + c * c)
}
