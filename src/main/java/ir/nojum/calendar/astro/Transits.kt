package ir.nojum.calendar.astro

import kotlin.math.abs
import kotlin.math.floor

/** Ptolemaic aspects (نظرات). */
enum class Aspect(val angleDeg: Double, val fa: String, val en: String, val symbol: String) {
    CONJUNCTION(0.0, "مقارنه", "Conjunction", "☌"),
    SEXTILE(60.0, "تسدیس", "Sextile", "⚹"),
    SQUARE(90.0, "تربیع", "Square", "□"),
    TRINE(120.0, "تثلیث", "Trine", "△"),
    OPPOSITION(180.0, "مقابله", "Opposition", "☍");
}

/** Exact aspect between two bodies (geocentric apparent ecliptic longitude). */
data class AspectEvent(val epochMs: Long, val body1: Body, val body2: Body, val aspect: Aspect, val lon1Deg: Double, val lon2Deg: Double) {
    /** 'waxing' when the faster body is moving ahead of the slower (λ1−λ2 increasing) */
    val separationDeg get() = AMath.norm360(lon1Deg - lon2Deg)
}

enum class StationType(val fa: String) { RETROGRADE("ایستایی رجعی (آغاز رجعت)"), DIRECT("ایستایی مستقیم (پایان رجعت)") }

/** A station: the body's apparent geocentric longitude speed crosses zero. */
data class Station(val epochMs: Long, val body: Body, val type: StationType, val lonDeg: Double)

/** Ingress/aspect/station searches on the geocentric apparent ecliptic. */
object Transits {
    private const val DAY = 86400000L

    private fun lon(body: Body, t: Double) = Ephemeris.positionJd(body, AstroTime.jdFromMillis(t), false).lonDeg
    private fun defaultStep(b: Body): Long = when (b) {
        Body.MOON -> 2 * 3600000L
        Body.SUN, Body.MERCURY, Body.VENUS, Body.MARS -> DAY / 2
        Body.TRUE_NODE, Body.TRUE_SOUTH_NODE -> DAY / 2
        else -> 2 * DAY
    }

    /**
     * Times when floor((λ − ayanamsa)/stepDeg) changes, with the new division index. Retrograde re-entries are
     * reported too. For signs use stepDeg = 30.
     */
    fun longitudeIngresses(body: Body, fromMs: Long, toMs: Long, stepDeg: Double, ayanamsa: Ayanamsa = Ayanamsa.NONE): List<Pair<Long, Int>> {
        val n = floor(360.0 / stepDeg + 0.5).toInt()
        fun idx(t: Double): Int {
            val jd = AstroTime.jdFromMillis(t)
            val p = Ephemeris.positionJd(body, jd, false)
            return floor(AMath.norm360(p.lonDeg - ayanamsa.degrees(p.jde)) / stepDeg).toInt().coerceIn(0, n - 1)
        }
        val step = minOf(defaultStep(body), if (body == Body.MOON) 3600000L else DAY / 4).toDouble()
        val out = ArrayList<Pair<Long, Int>>()
        var t = fromMs.toDouble(); var i = idx(t)
        while (t < toMs) {
            val t1 = minOf(t + step, toMs.toDouble()); val i1 = idx(t1)
            if (i1 != i) {
                val e = EventSearch.edge(t, t1, 500.0) { idx(it) == i }
                out.add(Pair(Math.round(e), i1))
            }
            t = t1; i = i1
        }
        return out
    }

    /** Zodiac sign ingresses (index 0..11 = Aries..Pisces). */
    fun signIngresses(body: Body, fromMs: Long, toMs: Long, ayanamsa: Ayanamsa = Ayanamsa.NONE) =
        longitudeIngresses(body, fromMs, toMs, 30.0, ayanamsa)

    /** IAU constellation changes of a body: (time, new constellation). Step 1 h for the Moon, ½ d otherwise. */
    fun constellationIngresses(body: Body, fromMs: Long, toMs: Long, observer: Observer? = null): List<Pair<Long, Constellation>> {
        fun c(t: Double): Int { val (ra, dec, jde) = Constellations.meanRaDec(body, AstroTime.jdFromMillis(t), observer); return Constellations.find(ra, dec, jde).index }
        val step = if (body == Body.MOON) 3600000.0 else DAY / 2.0
        val out = ArrayList<Pair<Long, Constellation>>()
        var t = fromMs.toDouble(); var i = c(t)
        while (t < toMs) {
            val t1 = minOf(t + step, toMs.toDouble()); val i1 = c(t1)
            if (i1 != i) { val e = EventSearch.edge(t, t1, 500.0) { c(it) == i }; out.add(Pair(Math.round(e), Constellations.all[i1])) }
            t = t1; i = i1
        }
        return out
    }

    /** Exact aspects between [b1] and [b2] in the range. */
    fun aspects(b1: Body, b2: Body, fromMs: Long, toMs: Long, aspects: List<Aspect> = Aspect.values().toList()): List<AspectEvent> {
        val step = minOf(defaultStep(b1), defaultStep(b2)).toDouble()
        val out = ArrayList<AspectEvent>()
        // sample once, evaluate all target angles on the same samples
        val ts = ArrayList<Double>(); var t = fromMs.toDouble()
        while (t < toMs) { ts.add(t); t += step }; ts.add(toMs.toDouble())
        val diff = ts.map { AMath.norm360(lon(b1, it) - lon(b2, it)) }
        for (a in aspects) {
            val targets = if (a.angleDeg == 0.0 || a.angleDeg == 180.0) listOf(a.angleDeg) else listOf(a.angleDeg, 360.0 - a.angleDeg)
            for (target in targets) {
                for (k in 0 until ts.size - 1) {
                    val f0 = AMath.norm180(diff[k] - target); val f1 = AMath.norm180(diff[k + 1] - target)
                    if ((f0 < 0) != (f1 < 0) && abs(f1 - f0) < 90) {
                        val r = Solve.bisect(ts[k], ts[k + 1], 500.0) { AMath.norm180(lon(b1, it) - lon(b2, it) - target) }
                        out.add(AspectEvent(Math.round(r), b1, b2, a, lon(b1, r), lon(b2, r)))
                    }
                }
            }
        }
        return out.sortedBy { it.epochMs }
    }

    /** All exact aspects among [bodies] (each unordered pair once). */
    fun allAspects(bodies: List<Body>, fromMs: Long, toMs: Long, aspects: List<Aspect> = Aspect.values().toList()): List<AspectEvent> {
        val out = ArrayList<AspectEvent>()
        for (i in bodies.indices) for (j in i + 1 until bodies.size) out.addAll(aspects(bodies[i], bodies[j], fromMs, toMs, aspects))
        return out.sortedBy { it.epochMs }
    }

    /** Stations (retrograde/direct) of a planet. Accuracy ≈ 1 min (speed root, bisection to 30 s). */
    fun stations(body: Body, fromMs: Long, toMs: Long): List<Station> {
        require(body != Body.SUN && body != Body.MOON)
        fun speed(t: Double) = Ephemeris.positionJd(body, AstroTime.jdFromMillis(t), true).lonSpeedDegPerDay
        val step = (if (body == Body.MERCURY || body == Body.VENUS || body == Body.MARS) DAY / 2 else 2 * DAY).toDouble()
        return Solve.roots(fromMs.toDouble(), toMs.toDouble(), step, 30000.0) { speed(it) }.map { r ->
            val after = speed(r + 3600000)
            Station(Math.round(r), body, if (after < 0) StationType.RETROGRADE else StationType.DIRECT, lon(body, r))
        }
    }

    /** Retrograde intervals (from station-R to station-D) overlapping the range. */
    fun retrogradePeriods(body: Body, fromMs: Long, toMs: Long): List<TimeInterval> {
        val st = stations(body, fromMs - 200 * DAY, toMs + 200 * DAY)
        val out = ArrayList<TimeInterval>()
        for (i in st.indices) if (st[i].type == StationType.RETROGRADE) {
            val d = st.drop(i + 1).firstOrNull { it.type == StationType.DIRECT } ?: continue
            if (d.epochMs > fromMs && st[i].epochMs < toMs) out.add(TimeInterval(st[i].epochMs, d.epochMs))
        }
        return out
    }
}
