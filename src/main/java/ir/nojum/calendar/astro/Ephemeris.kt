package ir.nojum.calendar.astro

import ir.nojum.calendar.astro.AMath.ARCSEC
import ir.nojum.calendar.astro.AMath.DEG
import ir.nojum.calendar.astro.AMath.RAD
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

/** Bodies supported by [Ephemeris]. Persian names use the traditional astronomical names (ی/ک Persian). */
enum class Body(val fa: String, val faAlt: String, val en: String, val symbol: String, internal val vsop: Int) {
    SUN("خورشید", "شمس", "Sun", "☉", -1),
    MOON("ماه", "قمر", "Moon", "☽", -1),
    MERCURY("عطارد", "تیر", "Mercury", "☿", 0),
    VENUS("زهره", "ناهید", "Venus", "♀", 1),
    MARS("مریخ", "بهرام", "Mars", "♂", 3),
    JUPITER("مشتری", "برجیس", "Jupiter", "♃", 4),
    SATURN("زحل", "کیوان", "Saturn", "♄", 5),
    URANUS("اورانوس", "اورانوس", "Uranus", "♅", 6),
    NEPTUNE("نپتون", "نپتون", "Neptune", "♆", 7),
    PLUTO("پلوتو", "پلوتو", "Pluto", "♇", -1),
    /** Mean ascending lunar node (Rahu). */
    MEAN_NODE("رأس (میانگین)", "جوزهر شمالی", "Mean Node (Rahu)", "☊", -1),
    /** True (osculating) ascending lunar node. */
    TRUE_NODE("رأس", "جوزهر شمالی", "True Node (Rahu)", "☊", -1),
    /** Mean descending node (Ketu) = mean node + 180°. */
    MEAN_SOUTH_NODE("ذنب (میانگین)", "جوزهر جنوبی", "Mean South Node (Ketu)", "☋", -1),
    /** True descending node (Ketu). */
    TRUE_SOUTH_NODE("ذنب", "جوزهر جنوبی", "True South Node (Ketu)", "☋", -1),
    /** Black Moon Lilith = mean lunar apogee. */
    LILITH("لیلیت", "ماه سیاه", "Black Moon Lilith (mean apogee)", "⚸", -1);

    val isPlanet get() = vsop >= 0 || this == PLUTO
    val isPoint get() = ordinal >= MEAN_NODE.ordinal

    companion object {
        /** Classical seven + modern outer planets. */
        val PLANETS = listOf(SUN, MOON, MERCURY, VENUS, MARS, JUPITER, SATURN, URANUS, NEPTUNE, PLUTO)
        val CLASSICAL = listOf(SUN, MOON, MERCURY, VENUS, MARS, JUPITER, SATURN)
    }
}

/**
 * Apparent geocentric position of a body at an instant.
 * Angles in degrees; [lonDeg]/[latDeg] apparent ecliptic of date (tropical, includes light-time, aberration,
 * nutation); [raDeg]/[decDeg] apparent equatorial of date (true equator & equinox).
 * Speeds per day. For lunar points ([Body.isPoint]) distance is 0.
 */
data class BodyPosition(
    val body: Body,
    val jd: Double,
    val jde: Double,
    val lonDeg: Double,
    val latDeg: Double,
    val raDeg: Double,
    val decDeg: Double,
    val distanceAU: Double,
    val lonSpeedDegPerDay: Double,
    val latSpeedDegPerDay: Double,
    val distSpeedAUPerDay: Double,
    /** heliocentric distance (AU), NaN for Sun/Moon/points */
    val helioDistanceAU: Double = Double.NaN,
) {
    val distanceKm get() = distanceAU * AMath.AU_KM
    val retrograde get() = lonSpeedDegPerDay < 0
    val epochMillis get() = AstroTime.millisFromJd(jd)
    /** Phase angle Sun–body–Earth (degrees), NaN when undefined. */
    val phaseAngleDeg: Double get() {
        if (helioDistanceAU.isNaN() || distanceAU <= 0) return Double.NaN
        val r = helioDistanceAU; val d = distanceAU
        val sunR = Ephemeris.sunDistanceAU(jde)
        return AMath.acosD((r * r + d * d - sunR * sunR) / (2 * r * d))
    }
    /** Illuminated fraction of a planet's disk. */
    val illuminatedFraction: Double get() = phaseAngleDeg.let { if (it.isNaN()) Double.NaN else (1 + AMath.cosD(it)) / 2 }
}

/**
 * Apparent geocentric ephemeris (Meeus chs. 25, 32, 33, 37, 47 with VSOP87D / ELP-MPP02 series).
 * Accuracy (vs JPL Horizons DE441, 2024–2026; see api/A.md): Sun ≲1", Moon ≲2", planets ≲2", Pluto ≲1".
 */
object Ephemeris {
    private const val C_LIGHT = AMath.LIGHT_DAY_PER_AU

    /** Position at epoch millis UTC. */
    fun position(body: Body, epochMillis: Long, withSpeed: Boolean = true): BodyPosition =
        positionJd(body, AstroTime.jdFromMillis(epochMillis), withSpeed)

    /** Position at Julian Day (UT). */
    fun positionJd(body: Body, jd: Double, withSpeed: Boolean = true): BodyPosition {
        val jde = AstroTime.jdeFromJd(jd)
        val nut = EarthFrame.nutation(jde)
        val eps = EarthFrame.trueObliquity(jde, nut)
        val p = apparentEcliptic(body, jde, nut)
        var ls = 0.0; var bs = 0.0; var ds = 0.0
        if (withSpeed) {
            val h = if (body == Body.MOON || body == Body.TRUE_NODE || body == Body.TRUE_SOUTH_NODE) 0.05 else 0.25
            val a = apparentEcliptic(body, jde - h, null)
            val b = apparentEcliptic(body, jde + h, null)
            ls = AMath.normPi(b.lon - a.lon) * RAD / (2 * h)
            bs = (b.lat - a.lat) * RAD / (2 * h)
            ds = (b.r - a.r) / (2 * h)
        }
        val (ra, dec) = EarthFrame.eclToEq(p.lon, p.lat, eps)
        return BodyPosition(body, jd, jde, p.lon * RAD, p.lat * RAD, ra * RAD, dec * RAD, p.r, ls, bs, ds, p.helioR)
    }

    /** All of [bodies] at one instant. */
    fun positions(epochMillis: Long, bodies: List<Body> = Body.values().toList(), withSpeed: Boolean = true): List<BodyPosition> =
        bodies.map { position(it, epochMillis, withSpeed) }

    internal class Ecl(val lon: Double, val lat: Double, val r: Double, val helioR: Double = Double.NaN)

    /** Apparent ecliptic of date lon/lat (rad) and distance (AU) at TT. Pass null nut to compute it. */
    internal fun apparentEcliptic(body: Body, jde: Double, nut0: Nutation?): Ecl {
        val nut = nut0 ?: EarthFrame.nutation(jde)
        return when (body) {
            Body.SUN -> sun(jde, nut)
            Body.MOON -> moon(jde, nut)
            Body.PLUTO -> pluto(jde, nut)
            Body.MEAN_NODE -> Ecl(AMath.norm2Pi(meanNodeDeg(jde) * DEG + nut.dPsi), 0.0, 0.0)
            Body.MEAN_SOUTH_NODE -> Ecl(AMath.norm2Pi(meanNodeDeg(jde) * DEG + Math.PI + nut.dPsi), 0.0, 0.0)
            Body.TRUE_NODE -> Ecl(AMath.norm2Pi(trueNode(jde) + nut.dPsi), 0.0, 0.0)
            Body.TRUE_SOUTH_NODE -> Ecl(AMath.norm2Pi(trueNode(jde) + Math.PI + nut.dPsi), 0.0, 0.0)
            Body.LILITH -> Ecl(AMath.norm2Pi(meanApogeeDeg(jde) * DEG + nut.dPsi), 0.0, 0.0)
            else -> planet(body.vsop, jde, nut)
        }
    }

    // ---------------- Sun ----------------
    /**
     * Earth heliocentric (VSOP87D) with the empirical DE441 alignment of [AstroTables.EARTH_CORR] applied
     * (≈0.1" in 2025; held constant outside 1900–2100).
     */
    internal fun earth(jde: Double): Spherical {
        val e = Vsop87.heliocentric(2, jde)
        val t = AstroTables.EARTH_CORR
        val x = ((AstroTime.decimalYear(jde) - AstroTables.EARTH_CORR_FIRST) / AstroTables.EARTH_CORR_STEP).coerceIn(0.0, (t.size - 1).toDouble())
        val i = kotlin.math.min(x.toInt(), t.size - 2); val f = x - i
        val c = (t[i] + (t[i + 1] - t[i]) * f) * ARCSEC
        return Spherical(e.lon - c, e.lat, e.r)
    }

    private fun sun(jde: Double, nut: Nutation): Ecl {
        val e = earth(jde)
        var lon = e.lon + Math.PI; var lat = -e.lat
        val fk5 = fk5(lon, lat, jde); lon += fk5.first; lat += fk5.second
        lon += -20.4898 * ARCSEC / e.r + nut.dPsi
        return Ecl(AMath.norm2Pi(lon), lat, e.r)
    }

    /** Geometric Sun–Earth distance (AU). */
    fun sunDistanceAU(jde: Double) = Vsop87.heliocentric(2, jde).r

    // ---------------- Planets ----------------
    private fun planet(idx: Int, jde: Double, nut: Nutation): Ecl {
        val e = earth(jde)
        val e0 = rect(e)
        var tau = 0.0; var v = Vec3(0.0, 0.0, 0.0); var helio = 0.0
        for (i in 0 until 3) {
            val p = Vsop87.heliocentric(idx, jde - tau)
            helio = p.r
            v = rect(p) - e0
            val t2 = C_LIGHT * v.norm()
            // v12.4 perf (astro review #8): the third pass only refined an unused τ; stop once τ is converged (< 0.1 ms)
            if (i > 0 && kotlin.math.abs(t2 - tau) < 1e-9) break
            tau = t2
        }
        var lon = v.lon(); var lat = v.lat()
        val fk5 = fk5(lon, lat, jde); lon += fk5.first; lat += fk5.second
        val ab = aberration(lon, lat, jde, e.lon + Math.PI)
        lon += ab.first + nut.dPsi; lat += ab.second
        return Ecl(AMath.norm2Pi(lon), lat, v.norm(), helio)
    }

    private fun pluto(jde: Double, nut: Nutation): Ecl {
        val e = earth(jde)
        val e0 = rect(e)
        var tau = 0.0; var v = Vec3(0.0, 0.0, 0.0); var helio = 0.0
        for (i in 0 until 3) {
            val p = PlutoTheory.heliocentricJ2000(jde - tau)
            val (l, b) = EarthFrame.precessEcliptic(p.lon, p.lat, AstroTime.J2000, jde)
            helio = p.r
            v = Vec3.fromSpherical(l, b, p.r) - e0
            val t2 = C_LIGHT * v.norm()
            if (i > 0 && kotlin.math.abs(t2 - tau) < 1e-9) break
            tau = t2
        }
        var lon = v.lon(); var lat = v.lat()
        val ab = aberration(lon, lat, jde, e.lon + Math.PI)
        lon += ab.first + nut.dPsi; lat += ab.second
        return Ecl(AMath.norm2Pi(lon), lat, v.norm(), helio)
    }

    private fun rect(s: Spherical) = Vec3.fromSpherical(s.lon, s.lat, s.r)

    /** VSOP87 dynamical frame → FK5 (Meeus 32.3). Returns (Δλ, Δβ) rad. */
    private fun fk5(lon: Double, lat: Double, jde: Double): Pair<Double, Double> {
        val t = AstroTime.centuries(jde)
        val lp = lon - (1.397 * t + 0.00031 * t * t) * DEG
        val dl = -0.09033 + 0.03916 * (cos(lp) + sin(lp)) * kotlin.math.tan(lat)
        val db = 0.03916 * (cos(lp) - sin(lp))
        return Pair(dl * ARCSEC, db * ARCSEC)
    }

    /** Annual aberration in ecliptic coordinates (Meeus 23.2), sunLon = geometric Sun longitude (rad). */
    private fun aberration(lon: Double, lat: Double, jde: Double, sunLon: Double): Pair<Double, Double> {
        val t = AstroTime.centuries(jde)
        val k = 20.49552 * ARCSEC
        val e = 0.016708634 - 0.000042037 * t - 0.0000001267 * t * t
        val pi = (102.93735 + 1.71946 * t + 0.00046 * t * t) * DEG
        val dl = (-k * cos(sunLon - lon) + e * k * cos(pi - lon)) / cos(lat)
        val db = -k * sin(lat) * (sin(sunLon - lon) - e * sin(pi - lon))
        return Pair(dl, db)
    }

    // ---------------- Moon ----------------
    private fun moon(jde: Double, nut: Nutation): Ecl {
        var p = ElpMpp02.position(jde)
        val tau = p.r / AMath.AU_KM * C_LIGHT
        p = ElpMpp02.position(jde - tau)
        return Ecl(AMath.norm2Pi(p.lon + nut.dPsi), p.lat, p.r / AMath.AU_KM)
    }

    /** Mean longitude of the ascending node, degrees, mean equinox of date (Meeus 47.7). */
    fun meanNodeDeg(jde: Double): Double {
        val t = AstroTime.centuries(jde)
        return AMath.norm360(AMath.horner(t, 125.0445479, -1934.1362891, 0.0020754, 1.0 / 467441, -1.0 / 60616000))
    }

    /** Mean lunar perigee + 180° = mean apogee (Black Moon Lilith), degrees, mean equinox of date. */
    fun meanApogeeDeg(jde: Double): Double {
        val t = AstroTime.centuries(jde)
        return AMath.norm360(AMath.horner(t, 83.3532465, 4069.0137287, -0.0103200, -1.0 / 80053, 1.0 / 18999000) + 180.0)
    }

    /** Osculating (true) ascending node, rad, mean ecliptic of date, from ELP position & velocity. */
    private fun trueNode(jde: Double): Double {
        val h = 0.01
        val a = ElpMpp02.position(jde - h); val b = ElpMpp02.position(jde + h); val c = ElpMpp02.position(jde)
        val ra = Vec3.fromSpherical(a.lon, a.lat, a.r); val rb = Vec3.fromSpherical(b.lon, b.lat, b.r)
        val r = Vec3.fromSpherical(c.lon, c.lat, c.r)
        val v = (rb - ra) * (1.0 / (2 * h))
        val n = r.cross(v)
        return AMath.norm2Pi(atan2(n.x, -n.y))
    }

    // ---------------- extras ----------------
    /** Geocentric elongation from the Sun (degrees, 0..180). */
    fun elongationDeg(body: Body, epochMillis: Long): Double {
        val s = position(Body.SUN, epochMillis, false); val b = position(body, epochMillis, false)
        return AMath.separationDeg(s.lonDeg, s.latDeg, b.lonDeg, b.latDeg)
    }

    /** Apparent visual magnitude (Meeus 41.x / Astronomical Almanac 1984); Saturn includes ring tilt. NaN if n/a. */
    fun magnitude(p: BodyPosition): Double {
        val r = p.helioDistanceAU; val d = p.distanceAU; val i = p.phaseAngleDeg
        if (p.body == Body.SUN) return -26.74
        if (p.body == Body.MOON) {
            val s = position(Body.SUN, p.epochMillis, false)
            val ph = 180 - AMath.separationDeg(s.lonDeg, s.latDeg, p.lonDeg, p.latDeg)
            return -12.73 + 0.026 * abs(ph) + 4e-9 * Math.pow(ph, 4.0)
        }
        if (r.isNaN()) return Double.NaN
        val l = 5 * log10(r * d)
        return when (p.body) {
            Body.MERCURY -> -0.42 + l + 0.0380 * i - 0.000273 * i * i + 0.000002 * i * i * i
            Body.VENUS -> -4.40 + l + 0.0009 * i + 0.000239 * i * i - 0.00000065 * i * i * i
            Body.MARS -> -1.52 + l + 0.016 * i
            Body.JUPITER -> -9.40 + l + 0.005 * i
            Body.SATURN -> {
                val t = AstroTime.centuries(p.jde)
                val inc = (28.075216 - 0.012998 * t + 0.000004 * t * t) * DEG
                val om = (169.508470 + 1.394681 * t + 0.000412 * t * t) * DEG
                val lam = p.lonDeg * DEG; val bet = p.latDeg * DEG
                val sb = abs(sin(inc) * cos(bet) * sin(lam - om) - cos(inc) * sin(bet))
                // v12.4 (review astro-11): Meeus 41 ΔU term — difference of the Saturnicentric longitudes (in the ring plane) of the
                // Sun and the Earth. Saturn's heliocentric direction = geocentric vector − the Sun's geocentric vector.
                val du = try {
                    val sun = position(Body.SUN, p.epochMillis, false)
                    fun vec(lo: Double, la: Double, r: Double) = doubleArrayOf(r * cos(la * DEG) * cos(lo * DEG), r * cos(la * DEG) * sin(lo * DEG), r * sin(la * DEG))
                    val g = vec(p.lonDeg, p.latDeg, d); val sv = vec(sun.lonDeg, sun.latDeg, sun.distanceAU)
                    val hx = g[0] - sv[0]; val hy = g[1] - sv[1]; val hz = g[2] - sv[2]
                    val hl = kotlin.math.atan2(hy, hx); val hb = kotlin.math.atan2(hz, kotlin.math.sqrt(hx * hx + hy * hy))
                    fun u(lo: Double, la: Double) = kotlin.math.atan2(sin(inc) * sin(la) + cos(inc) * cos(la) * sin(lo - om), cos(la) * cos(lo - om))
                    val x = Math.toDegrees(u(hl, hb) - u(lam, bet)); abs(((x % 360) + 540) % 360 - 180)
                } catch (_: Throwable) { 0.0 }
                -8.88 + l + 0.044 * du - 2.60 * sb + 1.25 * sb * sb
            }
            Body.URANUS -> -7.19 + l
            Body.NEPTUNE -> -6.87 + l
            Body.PLUTO -> -1.00 + l
            else -> Double.NaN
        }
    }

    /** Apparent angular diameter in arcseconds (planets: equatorial). */
    fun angularDiameterArcsec(p: BodyPosition): Double {
        val km = when (p.body) {
            Body.SUN -> AMath.SUN_RADIUS_KM; Body.MOON -> AMath.MOON_RADIUS_KM
            Body.MERCURY -> 2439.7; Body.VENUS -> 6051.8; Body.MARS -> 3396.2; Body.JUPITER -> 71492.0
            Body.SATURN -> 60268.0; Body.URANUS -> 25559.0; Body.NEPTUNE -> 24764.0; Body.PLUTO -> 1188.3
            else -> return Double.NaN
        }
        return 2 * asin(km / p.distanceKm) * RAD * 3600
    }

    /** Preload the series (call on a worker thread at app start; first call otherwise costs ~100 ms). */
    fun preload() { Vsop87.preload(); ElpMpp02.preload() }

}
