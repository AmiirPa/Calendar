package ir.nojum.calendar.astro

import kotlin.math.*

/**
 * v12.1 (G138, M06): central line of a solar eclipse — where the axis of the Moon's shadow (line Sun→Moon) meets the WGS-84
 * ellipsoid — plus the limits of the partial phase (penumbral cone touches the Earth's limb) at each minute.
 * Uses the apparent geocentric Sun and Moon of [Ephemeris] (≲2″) and Earth rotation from GAST(UT). Geometric method after
 * Meeus ch. 54 / Explanatory Supplement §8.3 without Besselian elements; validated against NASA (Espenak) greatest-eclipse points.
 */
object EclipsePath121 {
    class Pt(val ms: Long, val latDeg: Double, val lonDeg: Double, val sunAltDeg: Double, val umbraWidthKm: Double)
    private const val A = 6378.137; private const val F = 1 / 298.257223563

    private fun rect(raDeg: Double, decDeg: Double, r: Double) = Vec3.fromSpherical(Math.toRadians(raDeg), Math.toRadians(decDeg), r)

    /** Central-line point at [ms] or null when the shadow axis misses the Earth. */
    fun centralAt(ms: Long): Pt? {
        val s = Ephemeris.position(Body.SUN, ms, false); val m = Ephemeris.position(Body.MOON, ms, false)
        val sv = rect(s.raDeg, s.decDeg, s.distanceKm); val mv = rect(m.raDeg, m.decDeg, m.distanceKm)
        val u = (mv - sv).unit()
        // scale z so the ellipsoid becomes a sphere of radius A
        val k = 1 / (1 - F)
        val p0 = Vec3(mv.x, mv.y, mv.z * k); val d = Vec3(u.x, u.y, u.z * k)
        val aa = d.dot(d); val bb = 2 * p0.dot(d); val cc = p0.dot(p0) - A * A
        val disc = bb * bb - 4 * aa * cc; if (disc < 0) return null
        val t = (-bb - sqrt(disc)) / (2 * aa); if (t < 0) return null
        val hit = p0 + d * t; val pt = Vec3(hit.x, hit.y, hit.z / k)
        val jd = AstroTime.jdFromMillis(ms)
        val lonCel = Math.toDegrees(atan2(pt.y, pt.x))
        val lon = AMath.norm180(lonCel - EarthFrame.gastDeg(jd))
        val geocLat = atan2(pt.z, sqrt(pt.x * pt.x + pt.y * pt.y))
        val lat = Math.toDegrees(atan(tan(geocLat) / (1 - F).pow(2)))
        val sunAlt = RiseSet.horizontal(Body.SUN, ms.toDouble(), Observer(lat, lon)).altitudeDeg
        // umbral cone radius at the hit point (negative = antumbra/annular); width ≈ 2|r|/sin(alt)
        val rs = AMath.SUN_RADIUS_KM; val rm = AMath.MOON_RADIUS_KM; val dsm = (mv - sv).norm()
        val distFromMoon = (pt - mv).norm()
        val rUmbra = rm - (rs - rm) * distFromMoon / dsm
        val w = 2 * abs(rUmbra) / max(sin(Math.toRadians(max(sunAlt, 1.0))), 0.05)
        return Pt(ms, lat, lon, sunAlt, w)
    }

    /** Central line every [stepS] seconds over ±3 h around the eclipse maximum. Empty for a partial eclipse. */
    fun centralLine(e: SolarEclipse, stepS: Int = 60): List<Pt> {
        val out = ArrayList<Pt>(); var t = e.maxMs - 3 * 3_600_000L
        while (t <= e.maxMs + 3 * 3_600_000L) { centralAt(t)?.let { out += it }; t += stepS * 1000L }
        return out
    }
    /** Point of greatest eclipse: minimum distance of the shadow axis from the Earth's centre (gamma). */
    fun greatest(e: SolarEclipse): Pt? {
        fun gamma(ms: Long): Double { val s = Ephemeris.position(Body.SUN, ms, false); val m = Ephemeris.position(Body.MOON, ms, false)
            val sv = rect(s.raDeg, s.decDeg, s.distanceKm); val mv = rect(m.raDeg, m.decDeg, m.distanceKm); val u = (mv - sv).unit()
            return (mv - u * mv.dot(u)).norm() }
        var a = e.maxMs - 2 * 3_600_000L; var b = e.maxMs + 2 * 3_600_000L
        while (b - a > 1000) { val m1 = a + (b - a) / 3; val m2 = b - (b - a) / 3; if (gamma(m1) < gamma(m2)) b = m2 else a = m1 }
        return centralAt((a + b) / 2)
    }
}
