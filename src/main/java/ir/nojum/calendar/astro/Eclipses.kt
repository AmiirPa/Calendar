package ir.nojum.calendar.astro

import ir.nojum.calendar.astro.AMath.DEG
import ir.nojum.calendar.astro.AMath.RAD
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

enum class SolarEclipseType(val fa: String, val en: String) {
    PARTIAL("خورشیدگرفتگی جزئی", "Partial"), ANNULAR("خورشیدگرفتگی حلقوی", "Annular"),
    TOTAL("خورشیدگرفتگی کامل", "Total"), HYBRID("خورشیدگرفتگی ترکیبی (حلقوی–کامل)", "Hybrid"),
}

enum class LunarEclipseType(val fa: String, val en: String) {
    PENUMBRAL("ماه‌گرفتگی نیم‌سایه‌ای", "Penumbral"), PARTIAL("ماه‌گرفتگی جزئی", "Partial"), TOTAL("ماه‌گرفتگی کامل", "Total"),
}

/** Global solar eclipse. [magnitude]: for central eclipses the Moon/Sun apparent diameter ratio on the axis; for partial the Meeus 54 magnitude. */
data class SolarEclipse(val maxMs: Long, val type: SolarEclipseType, val magnitude: Double, val gamma: Double, val central: Boolean)

/** Global lunar eclipse with contact times (epoch ms; null when that contact does not occur). */
data class LunarEclipse(
    val maxMs: Long, val type: LunarEclipseType, val umbralMagnitude: Double, val penumbralMagnitude: Double, val gamma: Double,
    val p1: Long?, val u1: Long?, val u2: Long?, val u3: Long?, val u4: Long?, val p4: Long?,
)

/** Local circumstances. For solar eclipses, magnitude is the local fraction of the Sun's diameter covered. */
data class LocalEclipse(
    val visible: Boolean,
    val startMs: Long?, val maxMs: Long?, val endMs: Long?,
    val magnitude: Double,
    /** altitude (deg) of the eclipsed body at local maximum */
    val altitudeAtMaxDeg: Double,
    /** for solar: fraction of the Sun's disk area hidden */
    val obscuration: Double = Double.NaN,
)

/**
 * Eclipses: candidates and classification from Meeus ch.54, then refined with the full ephemeris:
 *  - solar: time of greatest eclipse = minimum distance of the Moon's shadow axis from the Earth's centre;
 *    γ, umbral radius u and (for central eclipses) magnitude computed geometrically;
 *  - lunar: shadow radii with Danjon's enlargement (1.01·πₘ + πₛ ± sₛ, as used by NASA/Espenak since 2014's
 *    EclipseWise), contacts P1…P4 by root finding.
 */
object Eclipses {
    private const val RE = AMath.EARTH_RADIUS_KM

    private class Cand(val jde: Double, val gamma: Double, val u: Double)

    private fun candidates(year: Int, full: Boolean): List<Cand> {
        val out = ArrayList<Cand>()
        val k0 = floor((year - 2000) * 12.3685) - 2
        for (i in 0..16) {
            val k = k0 + i + (if (full) 0.5 else 0.0)
            val t = k / 1236.85
            val f = AMath.norm360(160.7108 + 390.67050284 * k - 0.0016118 * t * t - 0.00000227 * t * t * t + 0.000000011 * t * t * t * t) * DEG
            if (abs(sin(f)) > 0.36) continue
            val jde0 = 2451550.09766 + 29.530588861 * k + 0.00015437 * t * t - 0.000000150 * t * t * t + 0.00000000073 * t * t * t * t
            val m = (2.5534 + 29.10535670 * k - 0.0000014 * t * t - 0.00000011 * t * t * t) * DEG
            val mp = (201.5643 + 385.81693528 * k + 0.0107582 * t * t + 0.00001238 * t * t * t - 0.000000058 * t * t * t * t) * DEG
            val om = (124.7746 - 1.56375588 * k + 0.0020672 * t * t + 0.00000215 * t * t * t) * DEG
            val e = 1 - 0.002516 * t - 0.0000074 * t * t
            val f1 = f - 0.02665 * DEG * sin(om)
            val a1 = (299.77 + 0.107408 * k - 0.009173 * t * t) * DEG
            var jde = jde0 + (if (full) -0.4065 * sin(mp) + 0.1727 * e * sin(m) else -0.4075 * sin(mp) + 0.1721 * e * sin(m)) +
                0.0161 * sin(2 * mp) - 0.0097 * sin(2 * f1) + 0.0073 * e * sin(mp - m) - 0.0050 * e * sin(mp + m) -
                0.0023 * sin(mp - 2 * f1) + 0.0021 * e * sin(2 * m) + 0.0012 * sin(mp + 2 * f1) + 0.0006 * e * sin(2 * mp + m) -
                0.0004 * sin(3 * mp) - 0.0003 * e * sin(m + 2 * f1) + 0.0003 * sin(a1) - 0.0002 * e * sin(m - 2 * f1) -
                0.0002 * e * sin(2 * mp - m) - 0.0002 * sin(om)
            val p = 0.2070 * e * sin(m) + 0.0024 * e * sin(2 * m) - 0.0392 * sin(mp) + 0.0116 * sin(2 * mp) -
                0.0073 * e * sin(mp + m) + 0.0067 * e * sin(mp - m) + 0.0118 * sin(2 * f1)
            val q = 5.2207 - 0.0048 * e * cos(m) + 0.0020 * e * cos(2 * m) - 0.3299 * cos(mp) - 0.0060 * e * cos(mp + m) + 0.0041 * e * cos(mp - m)
            val w = abs(cos(f1))
            val gamma = (p * cos(f1) + q * sin(f1)) * (1 - 0.0048 * w)
            val u = 0.0059 + 0.0046 * e * cos(m) - 0.0182 * cos(mp) + 0.0004 * cos(2 * mp) - 0.0005 * cos(m + mp)
            out.add(Cand(jde, gamma, u))
        }
        return out
    }

    // ---------------- solar ----------------
    private fun eqVec(body: Body, jde: Double): Vec3 {
        val nut = EarthFrame.nutation(jde); val eps = EarthFrame.trueObliquity(jde, nut)
        val e = Ephemeris.apparentEcliptic(body, jde, nut)
        val (ra, dec) = EarthFrame.eclToEq(e.lon, e.lat, eps)
        return Vec3.fromSpherical(ra, dec, e.r * AMath.AU_KM)
    }

    private class Axis(val gammaSigned: Double, val uEarthRadii: Double, val axisMag: Double)

    private fun axis(jde: Double): Axis {
        val s = eqVec(Body.SUN, jde); val m = eqVec(Body.MOON, jde)
        val dsm = m - s; val dist = dsm.norm(); val d = dsm * (1.0 / dist)
        val q = m - d * m.dot(d) // closest point of axis to Earth centre
        val g = q.norm() / RE * (if (q.z >= 0) 1.0 else -1.0)
        val zMoon = -m.dot(d) // distance Moon → fundamental plane along the axis
        val rs = AMath.SUN_RADIUS_KM; val rm = AMath.MOON_RADIUS_KM
        val l = dist * rm / (rs - rm) // Moon → umbra vertex
        val u = rm * (zMoon / l - 1.0) / RE // >0 annular (antumbra), <0 total
        var mag = Double.NaN
        val qn = q.norm()
        if (qn < RE) {
            val p = q - d * sqrt(RE * RE - qn * qn)
            mag = (rm / (m - p).norm()) / (rs / (s - p).norm())
        }
        return Axis(g, u, mag)
    }

    /** Solar eclipses whose greatest eclipse falls in Gregorian [year]. */
    fun solarEclipses(year: Int): List<SolarEclipse> {
        val out = ArrayList<SolarEclipse>()
        for (c in candidates(year, false)) {
            if (abs(c.gamma) > 1.5433 + c.u + 0.01) continue
            val jde = Solve.minimize(c.jde - 0.1, c.jde + 0.1, 1e-6) { abs(axis(it).gammaSigned) }
            val ax = axis(jde); val g = ax.gammaSigned; val u = ax.uEarthRadii; val ag = abs(g)
            if (ag > 1.5433 + u) continue
            val ms = AstroTime.millisFromJd(AstroTime.jdFromJde(jde))
            if (AstroTime.calendarFromJd(AstroTime.jdFromMillis(ms)).year != year) continue
            val ecl = if (ag < 0.9972) {
                val type = when {
                    u < 0 -> SolarEclipseType.TOTAL
                    u > 0.0047 -> SolarEclipseType.ANNULAR
                    u < 0.00464 * sqrt(1 - g * g) -> SolarEclipseType.HYBRID
                    else -> SolarEclipseType.ANNULAR
                }
                SolarEclipse(ms, type, ax.axisMag, g, true)
            } else {
                val mag = (1.5433 + u - ag) / (0.5461 + 2 * u)
                val type = if (ag < 0.9972 + abs(u)) (if (u < 0) SolarEclipseType.TOTAL else SolarEclipseType.ANNULAR) else SolarEclipseType.PARTIAL
                SolarEclipse(ms, type, if (type == SolarEclipseType.PARTIAL) mag else ax.axisMag.takeIf { !it.isNaN() } ?: mag, g, false)
            }
            out.add(ecl)
        }
        return out
    }

    /** Local circumstances of a solar eclipse for an observer (topocentric; Sun above the horizon required). */
    fun solarLocal(e: SolarEclipse, obs: Observer): LocalEclipse {
        fun sep(t: Double): Triple<Double, Double, Double> { // separation, sS+sM, sS
            val jd = AstroTime.jdFromMillis(t)
            val s = Ephemeris.positionJd(Body.SUN, jd, false); val m = Ephemeris.positionJd(Body.MOON, jd, false)
            val ts = EarthFrame.topocentric(s.raDeg, s.decDeg, s.distanceKm, jd, obs)
            val tm = EarthFrame.topocentric(m.raDeg, m.decDeg, m.distanceKm, jd, obs)
            val ss = asin(AMath.SUN_RADIUS_KM / ts.third) * RAD; val sm = asin(AMath.MOON_RADIUS_KM / tm.third) * RAD
            return Triple(AMath.separationDeg(ts.first, ts.second, tm.first, tm.second), ss + sm, ss)
        }
        val c = e.maxMs.toDouble(); val w = 4 * 3600000.0
        val tmax = Solve.minimize(c - w, c + w, 1000.0) { sep(it).first }
        val (d, sum, ss) = sep(tmax)
        if (d >= sum) return LocalEclipse(false, null, null, null, 0.0, Double.NaN)
        val f = { t: Double -> val r = sep(t); r.first - r.second }
        val start = Solve.bisect(tmax - w, tmax, 500.0, f); val end = Solve.bisect(tmax, tmax + w, 500.0) { -f(it) }
        val mag = (sum - d) / (2 * ss)
        val sm = sum - ss
        val obsc = obscuration(ss, sm, d)
        val alt = RiseSet.horizontal(Body.SUN, tmax, obs).altitudeDeg
        // visible if the Sun is up at any time during the local eclipse
        var visible = false; var t = start
        while (t <= end) { if (RiseSet.horizontal(Body.SUN, t, obs, true).altitudeDeg > -0.27) { visible = true; break }; t += 5 * 60000.0 }
        return LocalEclipse(visible, Math.round(start), Math.round(tmax), Math.round(end), mag, alt, obsc)
    }

    private fun obscuration(rs: Double, rm: Double, d: Double): Double {
        if (d >= rs + rm) return 0.0
        if (d <= abs(rm - rs)) return if (rm >= rs) 1.0 else (rm * rm) / (rs * rs)
        val a1 = rs * rs * kotlin.math.acos(((d * d + rs * rs - rm * rm) / (2 * d * rs)).coerceIn(-1.0, 1.0))
        val a2 = rm * rm * kotlin.math.acos(((d * d + rm * rm - rs * rs) / (2 * d * rm)).coerceIn(-1.0, 1.0))
        val a3 = 0.5 * sqrt(((-d + rs + rm) * (d + rs - rm) * (d - rs + rm) * (d + rs + rm)).coerceAtLeast(0.0))
        return (a1 + a2 - a3) / (Math.PI * rs * rs)
    }

    // ---------------- lunar ----------------
    private class Shadow(val sep: Double, val rU: Double, val rP: Double, val sM: Double)

    private fun shadow(jde: Double): Shadow {
        val nut = EarthFrame.nutation(jde)
        val s = Ephemeris.apparentEcliptic(Body.SUN, jde, nut); val m = Ephemeris.apparentEcliptic(Body.MOON, jde, nut)
        val dKm = m.r * AMath.AU_KM
        val piM = asin(RE / dKm) * RAD; val piS = 8.794 / 3600 / s.r; val sS = 959.63 / 3600 / s.r
        val sM = asin(AMath.MOON_RADIUS_KM / dKm) * RAD
        val sep = AMath.separationDeg(s.lon * RAD + 180.0, -s.lat * RAD, m.lon * RAD, m.lat * RAD)
        return Shadow(sep, 1.01 * piM + piS - sS, 1.01 * piM + piS + sS, sM)
    }

    /** Lunar eclipses whose greatest eclipse falls in Gregorian [year] (penumbral included). */
    fun lunarEclipses(year: Int): List<LunarEclipse> {
        val out = ArrayList<LunarEclipse>()
        for (c in candidates(year, true)) {
            if (abs(c.gamma) > 1.6) continue
            val jde = Solve.minimize(c.jde - 0.1, c.jde + 0.1, 1e-6) { shadow(it).sep }
            val sh = shadow(jde)
            val pen = (sh.rP + sh.sM - sh.sep) / (2 * sh.sM)
            if (pen <= 0) continue
            val umb = (sh.rU + sh.sM - sh.sep) / (2 * sh.sM)
            val ms = AstroTime.millisFromJd(AstroTime.jdFromJde(jde))
            if (AstroTime.calendarFromJd(AstroTime.jdFromMillis(ms)).year != year) continue
            fun contact(sign: Int, which: (Shadow) -> Double): Long? {
                val f = { t: Double -> val x = shadow(t); x.sep - which(x) }
                if (f(jde) >= 0) return null
                val r = if (sign < 0) Solve.bisect(jde - 0.25, jde, 1e-6, f) else Solve.bisect(jde, jde + 0.25) { -f(it) }
                return AstroTime.millisFromJd(AstroTime.jdFromJde(r))
            }
            val type = when { umb >= 1.0 -> LunarEclipseType.TOTAL; umb > 0 -> LunarEclipseType.PARTIAL; else -> LunarEclipseType.PENUMBRAL }
            val gamma = sh.sep / (asin(RE / (ElpMpp02.position(jde).r)) * RAD) * (if (Ephemeris.apparentEcliptic(Body.MOON, jde, null).lat >= 0) 1 else -1)
            out.add(LunarEclipse(ms, type, umb, pen, gamma,
                contact(-1) { it.rP + it.sM }, contact(-1) { it.rU + it.sM }, contact(-1) { it.rU - it.sM },
                contact(1) { it.rU - it.sM }, contact(1) { it.rU + it.sM }, contact(1) { it.rP + it.sM }))
        }
        return out
    }

    private inline fun Solve.bisect(a: Double, b: Double, f: (Double) -> Double) = bisect(a, b, 1e-6, f)

    /** Local visibility of a lunar eclipse: Moon above the horizon at greatest eclipse, and the visible span. */
    fun lunarLocal(e: LunarEclipse, obs: Observer): LocalEclipse {
        val start = e.p1 ?: e.maxMs; val end = e.p4 ?: e.maxMs
        val alt = RiseSet.horizontal(Body.MOON, e.maxMs, obs, true).altitudeDeg
        var any = false; var vs: Long? = null; var ve: Long? = null; var t = start
        while (t <= end) {
            if (RiseSet.horizontal(Body.MOON, t, obs, true).altitudeDeg > 0) { any = true; if (vs == null) vs = t; ve = t }
            t += 5 * 60000L
        }
        return LocalEclipse(any, vs, e.maxMs, ve, if (e.umbralMagnitude > 0) e.umbralMagnitude else e.penumbralMagnitude, alt)
    }
}
