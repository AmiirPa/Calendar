package ir.nojum.calendar.gfx.ui.feat9

import ir.nojum.calendar.astro.*
import kotlin.math.*

/**
 * v12.0.9 computable astronomy rows (pure engine code, no UI — validated by test/v12/Val1209.kt vs astronomy-engine 2.1.19 and NASA/Espenak tables,
 * docs/astro_val_1209.md):
 *  R0550 Moon–bright-star conjunctions (geocentric, equal apparent ecliptic longitude of date) · R0196 lunar occultations (topocentric, observer) ·
 *  R0554/R0555 transits of Mercury and Venus (geocentric contacts I–IV) · R0574 highest Moon meridian altitude per lunation ·
 *  R0750 geocentric angular speed · R0748 oppositions · R0582 two-year comparison · R1502 altitude of bodies through the night.
 */
object Calc1209 {
    const val MIN = 60_000L; const val HOUR = 3_600_000L; const val DAY = 86_400_000L
    private fun jd(ms: Long) = AstroTime.jdFromMillis(ms)

    /** Geocentric apparent RA/Dec (deg) of a catalogue star (precession + proper motion + nutation + aberration). */
    fun starRaDec(s: Star, ms: Long): Pair<Double, Double> { val jde = AstroTime.jdeFromJd(jd(ms)); val (r, d) = s.meanRaDecAt(jde); return Apparent.raDec(Apparent.frame(jde), r, d) }
    /** Apparent ecliptic longitude/latitude of date (deg) of a star. */
    fun starEcl(s: Star, ms: Long): Pair<Double, Double> { val jde = AstroTime.jdeFromJd(jd(ms)); val (r, d) = starRaDec(s, ms)
        val e = EarthFrame.eqToEcl(r * AMath.DEG, d * AMath.DEG, EarthFrame.trueObliquity(jde)); return e.first * AMath.RAD to e.second * AMath.RAD }

    /** Bright stars the Moon can approach: V ≤ [lim] and |ecliptic latitude| < 7° (J2000). */
    fun zodiacStars(lim: Double = 1.6): List<Star> = StarCatalog.brighterThan(lim).filter { val e = EarthFrame.eqToEcl(it.raDeg * AMath.DEG, it.decDeg * AMath.DEG, 23.4392911 * AMath.DEG); abs(e.second * AMath.RAD) < 7.0 }
    fun starLabel(s: Star): String = s.nameFa.ifEmpty { s.name.ifEmpty { s.designation } }

    // ---------------- R0550 conjunctions ----------------
    class Conj(val star: Star, val ms: Long, val sepDeg: Double, val moonNorth: Boolean)
    fun conjunctions(fromMs: Long, toMs: Long, stars: List<Star> = zodiacStars()): List<Conj> {
        val out = ArrayList<Conj>()
        for (s in stars) {
            fun f(t: Long) = AMath.norm180(Ephemeris.position(Body.MOON, t, false).lonDeg - starEcl(s, t).first)
            var t = fromMs; var a = f(t)
            while (t < toMs) { val t2 = t + 6 * HOUR; val b = f(t2)
                if (a < 0 && b >= 0 && b - a < 30) { var lo = t; var hi = t2; repeat(22) { val m = (lo + hi) / 2; if (f(m) < 0) lo = m else hi = m }
                    val c = (lo + hi) / 2; val mp = Ephemeris.position(Body.MOON, c, false); val (sr, sd) = starRaDec(s, c)
                    out += Conj(s, c, AMath.separationDeg(mp.raDeg, mp.decDeg, sr, sd), mp.latDeg > starEcl(s, c).second) }
                t = t2; a = b }
        }
        return out.sortedBy { it.ms }
    }

    // ---------------- R0196 occultations (topocentric) ----------------
    class Occ(val name: String, val isPlanet: Boolean, val disappear: Long, val reappear: Long, val minSepDeg: Double, val moonAltD: Double, val moonAltR: Double, val sunAltD: Double, val sunAltR: Double, val ms: Long)
    /** Topocentric separation of the Moon's centre from a target, minus the Moon's topocentric semidiameter (deg). Negative = target behind the Moon. */
    private fun edge(ms: Long, obs: Observer, tgt: (Long) -> Triple<Double, Double, Double>): Pair<Double, Double> {
        val j = jd(ms); val m = Ephemeris.position(Body.MOON, ms, false); val tm = EarthFrame.topocentric(m.raDeg, m.decDeg, m.distanceKm, j, obs)
        val (r, d, dk) = tgt(ms); val tt = if (dk > 0) EarthFrame.topocentric(r, d, dk, j, obs) else Triple(r, d, 0.0)
        val sd = asin(AMath.MOON_RADIUS_KM / tm.third) * AMath.RAD; val sep = AMath.separationDeg(tm.first, tm.second, tt.first, tt.second)
        return (sep - sd) to sep
    }
    /** Occultations of bright zodiac stars and the planets Mercury–Neptune visible (Moon above the horizon) or not from [obs]. Geocentric pre-filter, then topocentric 2-min scan and bisection to ~1 s. */
    fun occultations(fromMs: Long, toMs: Long, obs: Observer, stars: List<Star> = zodiacStars()): List<Occ> {
        val targets = ArrayList<Triple<String, Boolean, (Long) -> Triple<Double, Double, Double>>>()
        for (s in stars) targets += Triple(starLabel(s), false) { t: Long -> val (r, d) = starRaDec(s, t); Triple(r, d, 0.0) }
        for (b in listOf(Body.MERCURY, Body.VENUS, Body.MARS, Body.JUPITER, Body.SATURN, Body.URANUS, Body.NEPTUNE))
            targets += Triple(b.fa, true) { t: Long -> val p = Ephemeris.position(b, t, false); Triple(p.raDeg, p.decDeg, p.distanceKm) }
        val out = ArrayList<Occ>()
        for ((name, pl, tgt) in targets) {
            fun gsep(t: Long): Double { val m = Ephemeris.position(Body.MOON, t, false); val (r, d) = tgt(t).let { it.first to it.second }; return AMath.separationDeg(m.raDeg, m.decDeg, r, d) }
            var t = fromMs
            while (t < toMs) {
                val s0 = gsep(t)
                if (s0 > 6.0) { t += max(2 * HOUR, ((s0 - 5.0) / 0.6 * HOUR).toLong().coerceAtMost(48 * HOUR)); continue }
                // local geocentric minimum in the next ~12 h
                var best = t; var bv = s0; var k = t
                while (k < t + 14 * HOUR) { val v = gsep(k); if (v < bv) { bv = v; best = k }; k += 20 * MIN }
                if (bv < 1.45) { // Moon HP (≤1.02°) + SD (≤0.28°) + margin: occultation possible somewhere
                    var mt = best - 3 * HOUR; var mv = Double.MAX_VALUE; var q = mt
                    while (q < best + 3 * HOUR) { val e = edge(q, obs, tgt).first; if (e < mv) { mv = e; mt = q }; q += 2 * MIN }
                    if (mv < 0) {
                        fun bis(a0: Long, b0: Long): Long { var a = a0; var b = b0; val ia = edge(a, obs, tgt).first < 0; repeat(24) { val m = (a + b) / 2; if ((edge(m, obs, tgt).first < 0) == ia) a = m else b = m }; return (a + b) / 2 }
                        var a = mt; while (edge(a, obs, tgt).first < 0 && a > mt - 3 * HOUR) a -= 2 * MIN
                        var b = mt; while (edge(b, obs, tgt).first < 0 && b < mt + 3 * HOUR) b += 2 * MIN
                        val d = bis(a, a + 2 * MIN); val r = bis(b - 2 * MIN, b)
                        fun alt(bd: Body, x: Long) = RiseSet.horizontal(bd, x, obs, true).altitudeDeg
                        out += Occ(name, pl, d, r, edge(mt, obs, tgt).second, alt(Body.MOON, d), alt(Body.MOON, r), alt(Body.SUN, d), alt(Body.SUN, r), mt)
                    }
                }
                t = best + 20 * HOUR
            }
        }
        return out.sortedBy { it.disappear }
    }

    // ---------------- R0554 / R0555 transits ----------------
    class Transit(val body: Body, val c1: Long, val c2: Long?, val max: Long, val c3: Long?, val c4: Long, val minSepArcsec: Double, val sunSdArcsec: Double, val planetSdArcsec: Double)
    private fun sunSep(b: Body, ms: Long): Triple<Double, Double, Double> {
        val s = Ephemeris.position(Body.SUN, ms, false); val p = Ephemeris.position(b, ms, false)
        val sdS = 959.63 / s.distanceAU; val sdP = (if (b == Body.MERCURY) 3.36 else 8.41) / p.distanceAU
        // superior conjunction (planet behind the Sun) is not a transit: report it as far away
        val sep = AMath.separationDeg(s.raDeg, s.decDeg, p.raDeg, p.decDeg) * 3600.0
        return Triple(if (p.distanceAU < s.distanceAU) sep else 1e6 + sep, sdS, sdP)
    }
    /** Geocentric transits of [b] (MERCURY or VENUS) for Gregorian years [y0]..[y1]: only the node windows (May/Nov, Jun/Dec) are scanned. */
    fun transits(b: Body, y0: Int, y1: Int): List<Transit> {
        val win = if (b == Body.MERCURY) listOf(5 to 1, 11 to 3) else listOf(6 to 1, 12 to 3)
        val len = if (b == Body.MERCURY) 17 else 14
        val out = ArrayList<Transit>()
        for (y in y0..y1) for ((mo, d0) in win) {
            val start = java.time.LocalDate.of(y, mo, d0).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
            var best = start; var bv = Double.MAX_VALUE
            for (i in 0..len) { val v = sunSep(b, start + i * DAY).first; if (v < bv) { bv = v; best = start + i * DAY } }
            if (best == start || best == start + len * DAY || bv > 40_000) continue
            var lo = best - DAY; var hi = best + DAY
            repeat(40) { val m1 = lo + (hi - lo) / 3; val m2 = hi - (hi - lo) / 3; if (sunSep(b, m1).first < sunSep(b, m2).first) hi = m2 else lo = m1 }
            val tm = (lo + hi) / 2; val (ms, sdS, sdP) = sunSep(b, tm)
            if (ms >= sdS + sdP) continue
            fun root(a0: Long, b0: Long, lim: Double): Long { var a = a0; var bb = b0; val fa = sunSep(b, a).first - lim
                repeat(30) { val m = (a + bb) / 2; if ((sunSep(b, m).first - lim) * fa > 0) a = m else bb = m }; return (a + bb) / 2 }
            val w = if (b == Body.MERCURY) 6 * HOUR else 9 * HOUR
            val c1 = root(tm - w, tm, sdS + sdP); val c4 = root(tm, tm + w, sdS + sdP)
            val inner = ms < sdS - sdP
            out += Transit(b, c1, if (inner) root(tm - w, tm, sdS - sdP) else null, tm, if (inner) root(tm, tm + w, sdS - sdP) else null, c4, ms, sdS, sdP)
        }
        return out
    }

    // ---------------- R0574 highest Moon per lunation ----------------
    class LunMax(val newMoon: Long, val nextNew: Long, val ms: Long, val altDeg: Double, val decDeg: Double)
    fun moonMaxPerLunation(fromMs: Long, count: Int, obs: Observer): List<LunMax> {
        val nm = Lunar.phases(fromMs - 32 * DAY, fromMs + (count + 2) * 30L * DAY).filter { it.type == PhaseType.NEW }.map { it.epochMs }
        val out = ArrayList<LunMax>()
        for (i in 0 until nm.size - 1) { if (nm[i + 1] < fromMs) continue; if (out.size >= count) break
            var t = nm[i]; var best = 0L; var ba = -99.0
            while (t < nm[i + 1]) { val tr = RiseSet.transits(Body.MOON, t, min(t + DAY, nm[i + 1]), obs).first
                if (tr != null) { val a = RiseSet.horizontal(Body.MOON, tr, obs, false).altitudeDeg; if (a > ba) { ba = a; best = tr } }; t += DAY }
            if (best > 0) out += LunMax(nm[i], nm[i + 1], best, ba, Ephemeris.position(Body.MOON, best, false).decDeg) }
        return out
    }

    // ---------------- R0750 angular speed ----------------
    /** Geocentric apparent ecliptic longitude speed (deg/day) of [b] every [stepDays] for [n] samples: x = day index. */
    fun speeds(b: Body, fromMs: Long, n: Int, stepDays: Int): FloatArray = FloatArray(n * 2) { i -> if (i % 2 == 0) (i / 2 * stepDays).toFloat() else Ephemeris.position(b, fromMs + (i / 2) * stepDays * DAY, true).lonSpeedDegPerDay.toFloat() }

    // ---------------- R0748 oppositions ----------------
    class Opp(val body: Body, val ms: Long, val lonDeg: Double, val distAU: Double, val mag: Double, val constellation: String, val helioLonP: Double, val helioRP: Double, val helioLonE: Double, val helioRE: Double)
    fun vsopIndex(b: Body) = when (b) { Body.MERCURY -> 0; Body.VENUS -> 1; Body.MARS -> 3; Body.JUPITER -> 4; Body.SATURN -> 5; Body.URANUS -> 6; Body.NEPTUNE -> 7; else -> -1 }
    /** Next opposition (geocentric apparent longitude difference planet − Sun = 180°) after [fromMs]. */
    fun nextOpposition(b: Body, fromMs: Long): Opp? {
        fun f(t: Long) = AMath.norm180(Ephemeris.position(b, t, false).lonDeg - Ephemeris.position(Body.SUN, t, false).lonDeg - 180.0)
        var t = fromMs; var a = f(t); val end = fromMs + 900 * DAY
        while (t < end) { val t2 = t + 2 * DAY; val c = f(t2)
            if (a > 0 && c <= 0 && a - c < 20) { var lo = t; var hi = t2; repeat(30) { val m = (lo + hi) / 2; if (f(m) > 0) lo = m else hi = m }
                val x = (lo + hi) / 2; val p = Ephemeris.position(b, x, false); val jde = AstroTime.jdeFromJd(jd(x))
                val hp = Vsop87.heliocentric(vsopIndex(b), jde); val he = Vsop87.heliocentric(2, jde)
                return Opp(b, x, p.lonDeg, p.distanceAU, Ephemeris.magnitude(p), Constellations.find(p.raDeg, p.decDeg, jde).let { it.fa }, hp.lon * AMath.RAD, hp.r, he.lon * AMath.RAD, he.r) }
            t = t2; a = c }
        return null
    }

    // ---------------- R0582 two-year comparison ----------------
    class YearCmp(val jy: Int, val tahvil: Long, val seasons: List<Long> /* spring, summer, autumn, winter starts, next tahvil */, val tropicalDays: Double, val newMoons: Int, val fullMoons: Int, val bigFull: Int, val calDays: Int)
    fun yearCmp(jy: Int, calDays: Int): YearCmp {
        val gy = jy + 621
        val st = listOf(Seasons.instant(gy, Season.MARCH_EQUINOX), Seasons.instant(gy, Season.values()[1]), Seasons.instant(gy, Season.values()[2]), Seasons.instant(gy, Season.values()[3]), Seasons.instant(gy + 1, Season.MARCH_EQUINOX))
        val ph = Lunar.phases(st[0], st[4])
        return YearCmp(jy, st[0], st, (st[4] - st[0]) / 86_400_000.0, ph.count { it.type == PhaseType.NEW }, ph.count { it.type == PhaseType.FULL }, ph.count { it.type == PhaseType.FULL && it.isSupermoon }, calDays)
    }

    // ---------------- R1502 altitude through the night ----------------
    class NightTrack(val name: String, val color: Int, val alt: FloatArray, val maxAlt: Double, val maxMs: Long, val azAtMax: Double)
    /** Altitudes (with refraction) every [stepMin] minutes from [startMs] to [endMs] for the Moon, the five naked-eye planets and the given stars. */
    fun night(startMs: Long, endMs: Long, obs: Observer, stars: List<Pair<Star, Int>>, stepMin: Int = 10): List<NightTrack> {
        val n = ((endMs - startMs) / (stepMin * MIN)).toInt() + 1
        val res = ArrayList<NightTrack>()
        val bodies = listOf(Body.MOON to 0xFFEDE6CF.toInt(), Body.MERCURY to 0xFFB0B0B0.toInt(), Body.VENUS to 0xFFE8C46A.toInt(), Body.MARS to 0xFFE5484D.toInt(), Body.JUPITER to 0xFFC9A07A.toInt(), Body.SATURN to 0xFF4A86E8.toInt())
        fun track(name: String, col: Int, h: (Long) -> Horizontal) { val a = FloatArray(n * 2); var mx = -99.0; var mt = startMs; var az = 0.0
            for (i in 0 until n) { val t = startMs + i * stepMin * MIN; val hz = h(t); a[i * 2] = i * stepMin / 60f; a[i * 2 + 1] = hz.altitudeDeg.toFloat(); if (hz.altitudeDeg > mx) { mx = hz.altitudeDeg; mt = t; az = hz.azimuthDeg } }
            res += NightTrack(name, col, a, mx, mt, az) }
        for ((b, c) in bodies) track(b.fa, c) { RiseSet.horizontal(b, it, obs, true) }
        for ((s, c) in stars) track(starLabel(s), c) { StarCatalog.horizontal(s, it, obs, true) }
        return res
    }
}
