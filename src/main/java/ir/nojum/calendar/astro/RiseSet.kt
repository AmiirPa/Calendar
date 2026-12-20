package ir.nojum.calendar.astro

import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.asin
import kotlin.math.sqrt

enum class RiseSetState { NORMAL, ALWAYS_UP, ALWAYS_DOWN }

/**
 * Rise/set/transit for one local day window. Times are epoch ms UTC; null when the event does not happen in the
 * window (e.g. Moon without moonrise that day, polar day/night).
 */
data class RiseSetResult(
    val rise: Long?,
    val set: Long?,
    /** upper culmination (meridian transit) */
    val transit: Long?,
    /** true geometric altitude at transit, degrees */
    val transitAltitudeDeg: Double,
    /** lower culmination */
    val lowerTransit: Long?,
    val state: RiseSetState,
    /** all rises/sets in the window (rarely more than one) */
    val allRises: List<Long> = emptyList(),
    val allSets: List<Long> = emptyList(),
    /** azimuths (deg from N) at rise and set */
    val riseAzimuthDeg: Double = Double.NaN,
    val setAzimuthDeg: Double = Double.NaN,
)

/** Morning (dawn) and evening (dusk) times for civil (−6°), nautical (−12°) and astronomical (−18°) twilight. */
data class Twilight(
    val civilDawn: Long?, val civilDusk: Long?,
    val nauticalDawn: Long?, val nauticalDusk: Long?,
    val astronomicalDawn: Long?, val astronomicalDusk: Long?,
)

/**
 * Rise, set, transit, twilight and generic Sun-altitude solver (Meeus ch.15 definitions; numeric root finding on
 * the full ephemeris instead of Meeus' interpolation, so it is robust at high latitudes).
 *
 * Standard altitudes h0 (apparent horizon, upper limb, standard refraction 34'):
 *  Sun −0°50' (−0.8333°), Moon −34' − topocentric semidiameter (Moon altitude computed topocentrically),
 *  planets/stars −0.5667°. With [RiseSetOptions.horizonDip] the dip of the horizon for the observer's elevation,
 *  −0.0353°·√h(m), is added (off by default, like most almanacs).
 */
data class RiseSetOptions(
    val horizonDip: Boolean = false,
    val refractionDeg: Double = 34.0 / 60.0,
    /** scan step; the root is then refined to ~0.5 s */
    val stepMinutes: Double = 15.0,
)

object RiseSet {
    private const val MIN_MS = 60000.0

    /** Geometric (airless) altitude & azimuth of a body; topocentric for the Moon (and all bodies, negligible). */
    fun horizontal(body: Body, epochMs: Double, obs: Observer, withRefraction: Boolean = false): Horizontal {
        val jd = AstroTime.jdFromMillis(epochMs)
        val p = Ephemeris.positionJd(body, jd, false)
        var ra = p.raDeg; var dec = p.decDeg
        if (body == Body.MOON || body == Body.SUN || (!body.isPoint && p.distanceAU < 2.0)) {
            val t = EarthFrame.topocentric(ra, dec, p.distanceKm, jd, obs); ra = t.first; dec = t.second
        }
        val ha = EarthFrame.lastDeg(jd, obs.lonDeg) - ra
        val h = EarthFrame.horizontal(ha, dec, obs.latDeg)
        return if (withRefraction) Horizontal(h.azimuthDeg, h.altitudeDeg + EarthFrame.refractionDeg(h.altitudeDeg)) else h
    }

    fun horizontal(body: Body, epochMs: Long, obs: Observer, withRefraction: Boolean = true) =
        horizontal(body, epochMs.toDouble(), obs, withRefraction)

    /** Standard altitude h0 for rise/set (degrees) at time t. */
    fun standardAltitude(body: Body, epochMs: Double, obs: Observer, opt: RiseSetOptions = RiseSetOptions()): Double {
        val dip = if (opt.horizonDip && obs.elevationM > 0) 0.0353 * sqrt(obs.elevationM) else 0.0
        return when (body) {
            Body.SUN -> -opt.refractionDeg - 16.0 / 60.0 - dip
            Body.MOON -> {
                val p = Ephemeris.positionJd(Body.MOON, AstroTime.jdFromMillis(epochMs), false)
                val sd = asin(AMath.MOON_RADIUS_KM / p.distanceKm) * AMath.RAD
                -opt.refractionDeg - sd - dip
            }
            else -> -opt.refractionDeg - dip
        }
    }

    /** Rise/set/transit within a local calendar day. */
    fun of(body: Body, date: LocalDate, zone: ZoneId, obs: Observer, opt: RiseSetOptions = RiseSetOptions()): RiseSetResult {
        val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return inWindow(body, start, end, obs, opt)
    }

    /** Rise/set/transit within [startMs, endMs). */
    fun inWindow(body: Body, startMs: Long, endMs: Long, obs: Observer, opt: RiseSetOptions = RiseSetOptions()): RiseSetResult {
        val step = opt.stepMinutes * MIN_MS
        val h0Fixed = if (body == Body.MOON) Double.NaN else standardAltitude(body, startMs.toDouble(), obs, opt)
        val f = { t: Double ->
            val h0 = if (h0Fixed.isNaN()) standardAltitude(body, t, obs, opt) else h0Fixed
            horizontal(body, t, obs).altitudeDeg - h0
        }
        val rises = ArrayList<Long>(); val sets = ArrayList<Long>()
        var t0 = startMs.toDouble(); var f0 = f(t0)
        while (t0 < endMs) {
            val t1 = minOf(t0 + step, endMs.toDouble()); val f1 = f(t1)
            if ((f0 < 0) != (f1 < 0)) {
                val r = Solve.bisect(t0, t1, 500.0, f)
                if (f0 < 0) rises.add(Math.round(r)) else sets.add(Math.round(r))
            } else if (f0 < 0 && f1 < 0 || f0 > 0 && f1 > 0) {
                // grazing check: an extremum between samples might hide two roots
                val fm = f(0.5 * (t0 + t1))
                if ((fm < 0) != (f0 < 0)) {
                    val r1 = Solve.bisect(t0, 0.5 * (t0 + t1), 500.0, f); val r2 = Solve.bisect(0.5 * (t0 + t1), t1, 500.0, f)
                    if (f0 < 0) { rises.add(Math.round(r1)); sets.add(Math.round(r2)) } else { sets.add(Math.round(r1)); rises.add(Math.round(r2)) }
                }
            }
            t0 = t1; f0 = f1
        }
        val (tr, ltr) = transits(body, startMs, endMs, obs)
        val trAlt = if (tr != null) horizontal(body, tr.toDouble(), obs).altitudeDeg else {
            // no transit in window: use max altitude sample
            var m = -90.0; var t = startMs.toDouble(); while (t <= endMs) { m = maxOf(m, horizontal(body, t, obs).altitudeDeg); t += step }; m
        }
        val state = if (rises.isEmpty() && sets.isEmpty()) {
            if (f(tr?.toDouble() ?: startMs.toDouble()) > 0) RiseSetState.ALWAYS_UP else RiseSetState.ALWAYS_DOWN
        } else RiseSetState.NORMAL
        return RiseSetResult(rises.firstOrNull(), sets.firstOrNull(), tr, trAlt, ltr, state, rises, sets,
            rises.firstOrNull()?.let { horizontal(body, it.toDouble(), obs).azimuthDeg } ?: Double.NaN,
            sets.firstOrNull()?.let { horizontal(body, it.toDouble(), obs).azimuthDeg } ?: Double.NaN)
    }

    /** Upper and lower meridian transit times inside the window. */
    fun transits(body: Body, startMs: Long, endMs: Long, obs: Observer): Pair<Long?, Long?> {
        fun ha(t: Double): Double {
            val jd = AstroTime.jdFromMillis(t)
            val p = Ephemeris.positionJd(body, jd, false)
            var ra = p.raDeg
            if (body == Body.MOON) ra = EarthFrame.topocentric(p.raDeg, p.decDeg, p.distanceKm, jd, obs).first
            return AMath.norm180(EarthFrame.lastDeg(jd, obs.lonDeg) - ra)
        }
        val step = 30 * MIN_MS
        val up = Solve.roots(startMs.toDouble(), endMs.toDouble(), step, 200.0, 90.0) { ha(it) }.firstOrNull()
        val low = Solve.roots(startMs.toDouble(), endMs.toDouble(), step, 200.0, 90.0) { AMath.norm180(ha(it) - 180.0) }.firstOrNull()
        return Pair(up?.let { Math.round(it) }, low?.let { Math.round(it) })
    }

    /**
     * Generic solver: time in [startMs, endMs) when the Sun's centre (geometric, topocentric, no refraction unless
     * [apparent]) reaches altitude [altDeg] while rising ([rising]=true) or setting. Used for twilight, Fajr/Isha,
     * Asr (with the altitude computed by the caller), etc. Returns null if the altitude is not reached.
     */
    fun sunAltitudeTime(startMs: Long, endMs: Long, obs: Observer, altDeg: Double, rising: Boolean, apparent: Boolean = false): Long? =
        altitudeTime(Body.SUN, startMs, endMs, obs, altDeg, rising, apparent)

    fun altitudeTime(body: Body, startMs: Long, endMs: Long, obs: Observer, altDeg: Double, rising: Boolean, apparent: Boolean = false): Long? {
        val f = { t: Double -> horizontal(body, t, obs, apparent).altitudeDeg - altDeg }
        val step = 15 * MIN_MS
        var t0 = startMs.toDouble(); var f0 = f(t0)
        while (t0 < endMs) {
            val t1 = minOf(t0 + step, endMs.toDouble()); val f1 = f(t1)
            if ((f0 < 0) != (f1 < 0) && (f0 < 0) == rising) return Math.round(Solve.bisect(t0, t1, 500.0, f))
            t0 = t1; f0 = f1
        }
        return null
    }

    /** Sun-altitude time on a local date (rising = morning). */
    fun sunAltitudeTime(date: LocalDate, zone: ZoneId, obs: Observer, altDeg: Double, rising: Boolean, apparent: Boolean = false): Long? {
        val s = date.atStartOfDay(zone).toInstant().toEpochMilli(); val e = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return sunAltitudeTime(s, e, obs, altDeg, rising, apparent)
    }

    fun twilight(date: LocalDate, zone: ZoneId, obs: Observer): Twilight {
        fun t(a: Double, r: Boolean) = sunAltitudeTime(date, zone, obs, a, r)
        return Twilight(t(-6.0, true), t(-6.0, false), t(-12.0, true), t(-12.0, false), t(-18.0, true), t(-18.0, false))
    }

    /** Altitude (deg) of the Sun's centre at a time, geometric topocentric (convenience for prayer modules). */
    fun sunAltitude(epochMs: Long, obs: Observer) = horizontal(Body.SUN, epochMs.toDouble(), obs).altitudeDeg
}
