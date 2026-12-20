package ir.nojum.calendar.cal

import ir.nojum.calendar.cal.CalMath.DEG
import ir.nojum.calendar.cal.CalMath.RAD
import kotlin.math.*

/**
 * Compact lunar theory for crescent-visibility estimates (Module B only; astro/ has the full engine).
 * Meeus ch. 47 (ELP-2000/82 truncated: the 34 largest longitude/distance terms, 30 latitude terms + additive terms).
 * Typical error ≈ 10–20″ in longitude (≈ 1 min in conjunction time), far below crescent-visibility uncertainty.
 */
object MoonCalc {

    class MoonPos(val lambda: Double, val beta: Double, val distKm: Double, val ra: Double, val dec: Double) {
        /** equatorial horizontal parallax, degrees */
        val parallax get() = asin(6378.14 / distKm) * RAD
        /** geocentric semi-diameter, degrees */
        val semiDiameter get() = 358473400.0 / distKm / 3600.0
    }

    // argument multipliers D, M, M', F and coefficients (Meeus table 47.A)
    private val LR = intArrayOf(
        0, 0, 1, 0, 6288774, -20905355,
        2, 0, -1, 0, 1274027, -3699111,
        2, 0, 0, 0, 658314, -2955968,
        0, 0, 2, 0, 213618, -569925,
        0, 1, 0, 0, -185116, 48888,
        0, 0, 0, 2, -114332, -3149,
        2, 0, -2, 0, 58793, 246158,
        2, -1, -1, 0, 57066, -152138,
        2, 0, 1, 0, 53322, -170733,
        2, -1, 0, 0, 45758, -204586,
        0, 1, -1, 0, -40923, -129620,
        1, 0, 0, 0, -34720, 108743,
        0, 1, 1, 0, -30383, 104755,
        2, 0, 0, -2, 15327, 10321,
        0, 0, 1, 2, -12528, 0,
        0, 0, 1, -2, 10980, 79661,
        4, 0, -1, 0, 10675, -34782,
        0, 0, 3, 0, 10034, -23210,
        4, 0, -2, 0, 8548, -21636,
        2, 1, -1, 0, -7888, 24208,
        2, 1, 0, 0, -6766, 30824,
        1, 0, -1, 0, -5163, -8379,
        1, 1, 0, 0, 4987, -16675,
        2, -1, 1, 0, 4036, -12831,
        2, 0, 2, 0, 3994, -10445,
        4, 0, 0, 0, 3861, -11650,
        2, 0, -3, 0, 3665, 14403,
        0, 1, -2, 0, -2689, -7003,
        2, 0, -1, 2, -2602, 0,
        2, -1, -2, 0, 2390, 10056,
        1, 0, 1, 0, -2348, 6322,
        2, -2, 0, 0, 2236, -9884,
        0, 1, 2, 0, -2120, 5751,
        0, 2, 0, 0, -2069, 0,
    )
    // Meeus table 47.B
    private val B = intArrayOf(
        0, 0, 0, 1, 5128122,
        0, 0, 1, 1, 280602,
        0, 0, 1, -1, 277693,
        2, 0, 0, -1, 173237,
        2, 0, -1, 1, 55413,
        2, 0, -1, -1, 46271,
        2, 0, 0, 1, 32573,
        0, 0, 2, 1, 17198,
        2, 0, 1, -1, 9266,
        0, 0, 2, -1, 8822,
        2, -1, 0, -1, 8216,
        2, 0, -2, -1, 4324,
        2, 0, 1, 1, 4200,
        2, 1, 0, -1, -3359,
        2, -1, -1, 1, 2463,
        2, -1, 0, 1, 2211,
        2, -1, -1, -1, 2065,
        0, 1, -1, -1, -1870,
        4, 0, -1, -1, 1828,
        0, 1, 0, 1, -1794,
        0, 0, 0, 3, -1749,
        0, 1, -1, 1, -1565,
        1, 0, 0, 1, -1491,
        0, 1, 1, 1, -1475,
        0, 1, 1, -1, -1410,
        0, 1, 0, -1, -1344,
        1, 0, 0, -1, -1335,
        0, 0, 3, 1, 1107,
        4, 0, 0, -1, 1021,
        4, 0, -1, 1, 833,
    )

    /** Geocentric apparent position at jdUT. */
    fun position(jdUT: Double): MoonPos {
        val jde = jdUT + CalMath.deltaT(CalMath.yearFracOfJd(jdUT)) / 86400.0
        val t = (jde - CalMath.J2000) / 36525.0
        val t2 = t * t; val t3 = t2 * t; val t4 = t3 * t
        val lp = CalMath.norm360(218.3164477 + 481267.88123421 * t - 0.0015786 * t2 + t3 / 538841 - t4 / 65194000)
        val d = CalMath.norm360(297.8501921 + 445267.1114034 * t - 0.0018819 * t2 + t3 / 545868 - t4 / 113065000)
        val m = CalMath.norm360(357.5291092 + 35999.0502909 * t - 0.0001536 * t2 + t3 / 24490000)
        val mp = CalMath.norm360(134.9633964 + 477198.8675055 * t + 0.0087414 * t2 + t3 / 69699 - t4 / 14712000)
        val f = CalMath.norm360(93.2720950 + 483202.0175233 * t - 0.0036539 * t2 - t3 / 3526000 + t4 / 863310000)
        val a1 = (119.75 + 131.849 * t) * DEG
        val a2 = (53.09 + 479264.290 * t) * DEG
        val a3 = (313.45 + 481266.484 * t) * DEG
        val e = 1 - 0.002516 * t - 0.0000074 * t2
        var sl = 0.0; var sr = 0.0; var sb = 0.0
        var i = 0
        while (i < LR.size) {
            val arg = (LR[i] * d + LR[i + 1] * m + LR[i + 2] * mp + LR[i + 3] * f) * DEG
            val ef = when (abs(LR[i + 1])) { 1 -> e; 2 -> e * e; else -> 1.0 }
            sl += LR[i + 4] * ef * sin(arg)
            sr += LR[i + 5] * ef * cos(arg)
            i += 6
        }
        i = 0
        while (i < B.size) {
            val arg = (B[i] * d + B[i + 1] * m + B[i + 2] * mp + B[i + 3] * f) * DEG
            val ef = when (abs(B[i + 1])) { 1 -> e; 2 -> e * e; else -> 1.0 }
            sb += B[i + 4] * ef * sin(arg)
            i += 5
        }
        val lpr = lp * DEG; val fr = f * DEG; val mpr = mp * DEG
        sl += 3958 * sin(a1) + 1962 * sin(lpr - fr) + 318 * sin(a2)
        sb += -2235 * sin(lpr) + 382 * sin(a3) + 175 * sin(a1 - fr) + 175 * sin(a1 + fr) + 127 * sin(lpr - mpr) - 115 * sin(lpr + mpr)
        // nutation in longitude (main terms) + obliquity
        val omega = (125.04452 - 1934.136261 * t) * DEG
        val ls = (280.4665 + 36000.7698 * t) * DEG
        val dpsi = (-17.20 * sin(omega) - 1.32 * sin(2 * ls) - 0.23 * sin(2 * lpr) + 0.21 * sin(2 * omega)) / 3600.0
        val deps = (9.20 * cos(omega) + 0.57 * cos(2 * ls) + 0.10 * cos(2 * lpr) - 0.09 * cos(2 * omega)) / 3600.0
        val lambda = CalMath.norm360(lp + sl / 1e6 + dpsi)
        val beta = sb / 1e6
        val dist = 385000.56 + sr / 1000.0
        val eps0 = 23.0 + (26.0 + (21.448 - t * (46.8150 + t * (0.00059 - t * 0.001813))) / 60.0) / 60.0
        val eps = (eps0 + deps) * DEG
        val lr = lambda * DEG; val br = beta * DEG
        val ra = CalMath.norm360(atan2(sin(lr) * cos(eps) - tan(br) * sin(eps), cos(lr)) * RAD)
        val dec = asin(sin(br) * cos(eps) + cos(br) * sin(eps) * sin(lr)) * RAD
        return MoonPos(lambda, beta, dist, ra, dec)
    }

    /** Elongation of moon from sun in ecliptic longitude, (-180,180]. */
    fun lonDiff(jdUT: Double): Double = CalMath.norm180(position(jdUT).lambda - SolarCalc.position(jdUT).lambda)

    /** Instant (JD UT) of the new moon (geocentric conjunction in longitude) nearest to [jdUT]. */
    fun newMoonNear(jdUT: Double): Double {
        var jd = jdUT - lonDiff(jdUT) / 12.1907   // mean synodic motion °/day
        repeat(6) {
            val dl = lonDiff(jd)
            jd -= dl / 12.19
            if (abs(dl) < 1e-6) return jd
        }
        return jd
    }

    /** Instant (JD UT) nearest [jdUT] when moon−sun longitude = [phaseDeg] (0 new, 90 first quarter, 180 full, 270 last quarter). */
    fun phaseNear(jdUT: Double, phaseDeg: Double): Double {
        var jd = jdUT - CalMath.norm180(lonDiff(jdUT) - phaseDeg) / 12.1907
        repeat(6) {
            val dl = CalMath.norm180(lonDiff(jd) - phaseDeg)
            jd -= dl / 12.19
            if (abs(dl) < 1e-6) return jd
        }
        return jd
    }

    /** Illuminated fraction of the disk (0–1) at jdUT (geocentric, from elongation). */
    fun illumination(jdUT: Double): Double {
        val m = position(jdUT); val sp = SolarCalc.position(jdUT)
        val cosE = cos(m.beta * DEG) * cos((m.lambda - sp.lambda) * DEG)
        val e = acos(cosE.coerceIn(-1.0, 1.0))
        val i = atan2(sp.distAU * 149597870.7 * sin(e), m.distKm - sp.distAU * 149597870.7 * cosE)
        return (1 + cos(i)) / 2
    }

    /** First new moon strictly after jdUT. */
    fun nextNewMoon(jdUT: Double): Double {
        var nm = newMoonNear(jdUT)
        if (nm <= jdUT) nm = newMoonNear(nm + 29.53)
        return nm
    }

    // ---------- horizontal coordinates ----------
    class Horiz(val alt: Double, val az: Double)

    fun horizontal(raDeg: Double, decDeg: Double, jdUT: Double, lat: Double, lon: Double): Horiz {
        val h = SolarCalc.localHourAngle(jdUT, lon, raDeg) * DEG
        val la = lat * DEG; val de = decDeg * DEG
        val alt = asin(sin(la) * sin(de) + cos(la) * cos(de) * cos(h))
        val az = atan2(sin(h), cos(h) * sin(la) - tan(de) * cos(la)) * RAD + 180.0  // from north, eastward
        return Horiz(alt * RAD, CalMath.norm360(az))
    }

    /** Topocentric (airless) moon altitude/azimuth (parallax in altitude applied). */
    fun moonTopo(jdUT: Double, lat: Double, lon: Double, elevM: Double = 0.0): Pair<Horiz, MoonPos> {
        val p = position(jdUT)
        val g = horizontal(p.ra, p.dec, jdUT, lat, lon)
        val par = asin(6378.14 / p.distKm * cos(g.alt * DEG)) * RAD
        return Pair(Horiz(g.alt - par, g.az), p)
    }

    /**
     * Time (JD UT) when body crosses [h0] altitude going down (set) near/after [jdStart] within 1 day; NaN if none.
     * [altFn] returns altitude in degrees.
     */
    fun findSet(jdStart: Double, h0: Double, altFn: (Double) -> Double): Double {
        val step = 10.0 / 1440
        var t0 = jdStart; var a0 = altFn(t0) - h0
        var t = t0 + step
        while (t <= jdStart + 1.0) {
            val a = altFn(t) - h0
            if (a0 > 0 && a <= 0) {
                var lo = t0; var hi = t
                repeat(30) { val mid = (lo + hi) / 2; if (altFn(mid) - h0 > 0) lo = mid else hi = mid }
                return (lo + hi) / 2
            }
            t0 = t; a0 = a; t += step
        }
        return Double.NaN
    }

    // ---------- crescent visibility ----------
    enum class Zone { A, B, C, D, E, F }

    class Crescent(
        val sunsetJd: Double, val moonsetJd: Double, val bestJd: Double,
        val conjunctionJd: Double, val ageHours: Double, val lagMin: Double,
        val arcl: Double, val arcv: Double, val daz: Double, val widthArcmin: Double,
        /** Yallop q (geocentric ARCV, topocentric W′) */
        val yallopQ: Double,
        /** Odeh V (topocentric ARCV) */
        val odehV: Double,
        val yallop: Zone, val odeh: Zone,
        val moonAltTopo: Double,
    ) {
        /** Odeh A: visible naked eye; B: may be seen naked eye; C: optical aid only; D: not visible. */
        val visibleNakedEye get() = odeh == Zone.A
        val visibleOptical get() = odeh == Zone.A || odeh == Zone.B || odeh == Zone.C
        override fun toString() = "Crescent(age=%.1fh lag=%.0fm ARCL=%.2f ARCV=%.2f W=%.2f' q=%.3f[%s] V=%.2f[%s])"
            .format(ageHours, lagMin, arcl, arcv, widthArcmin, yallopQ, yallop, odehV, odeh)
    }

    /**
     * Evaluate the crescent on the evening of local civil day [jdn] at (lat, lon), using the last conjunction before sunset.
     * Returns null when no sunset/moonset can be found (polar), or moon sets before the sun / conjunction after sunset (zone F).
     */
    fun crescent(jdn: Int, lat: Double, lon: Double, elevM: Double = 0.0): Crescent? {
        // local noon approx in UT
        val noonUT = jdn - 0.5 + (12.0 - lon / 15.0) / 24.0
        val sunAlt = { t: Double -> val p = SolarCalc.position(t); horizontal(p.ra, p.dec, t, lat, lon).alt }
        val ts = findSet(noonUT, -0.8333, sunAlt)
        if (ts.isNaN()) return null
        val conj = newMoonNear(ts).let { if (it > ts) newMoonNear(it - 29.53) else it }
        // moonset: upper limb with refraction ⇒ topocentric center at −(0.5667 + SD)
        val tmSet = findSet(ts - 0.25, 0.0) { t -> val (h, p) = moonTopo(t, lat, lon, elevM); h.alt + 0.5667 + p.semiDiameter }
        val lag = if (tmSet.isNaN()) 0.0 else (tmSet - ts) * 1440
        val tb = if (lag > 0) ts + 4.0 / 9.0 * lag / 1440 else ts
        val sp = SolarCalc.position(tb)
        val sunH = horizontal(sp.ra, sp.dec, tb, lat, lon)
        val (moonH, mp) = moonTopo(tb, lat, lon, elevM)
        val moonGeoH = horizontal(mp.ra, mp.dec, tb, lat, lon)
        val arcvTopo = moonH.alt - sunH.alt
        val arcvGeo = moonGeoH.alt - sunH.alt
        val daz = CalMath.norm180(sunH.az - moonH.az)
        val arcl = acos((cos(arcvTopo * DEG) * cos(daz * DEG)).coerceIn(-1.0, 1.0)) * RAD
        // topocentric semi-diameter (arcmin)
        val sdTopo = mp.semiDiameter * 60.0 * (1 + sin(moonH.alt.coerceAtLeast(0.0) * DEG) * sin(mp.parallax * DEG))
        val w = sdTopo * (1 - cos(arcl * DEG))
        val poly = 11.8371 - 6.3226 * w + 0.7319 * w * w - 0.1018 * w * w * w
        val q = (arcvGeo - poly) / 10.0
        val v = arcvTopo - (-0.1018 * w * w * w + 0.7319 * w * w - 6.3226 * w + 7.1651)
        val ageH = (tb - conj) * 24
        val invalid = tb < conj || lag <= 0
        val yz = when {
            invalid -> Zone.F
            q > 0.216 -> Zone.A; q > -0.014 -> Zone.B; q > -0.160 -> Zone.C
            q > -0.232 -> Zone.D; q > -0.293 -> Zone.E; else -> Zone.F
        }
        val oz = when {
            invalid -> Zone.D
            v >= 5.65 -> Zone.A; v >= 2.0 -> Zone.B; v >= -0.96 -> Zone.C; else -> Zone.D
        }
        return Crescent(ts, tmSet, tb, conj, ageH, lag, arcl, arcvTopo, daz, w, q, v, yz, oz, moonH.alt)
    }
}
