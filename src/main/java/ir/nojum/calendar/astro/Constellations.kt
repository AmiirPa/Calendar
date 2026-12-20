package ir.nojum.calendar.astro

import ir.nojum.calendar.astro.AMath.DEG
import ir.nojum.calendar.astro.AMath.RAD
import ir.nojum.calendar.core.Res
import java.io.DataInputStream

/** One of the 88 IAU constellations. */
data class Constellation(
    val index: Int,
    /** IAU 3-letter abbreviation, e.g. "Sco". */
    val abbr: String,
    val latin: String,
    /** Traditional Persian name, e.g. «عقرب». */
    val fa: String,
    /** Descriptive Persian name where common (e.g. «کژدم»), else empty. */
    val faDesc: String,
    /** Arabic traditional name. */
    val ar: String,
)

/** A boundary edge as a polyline (RA°, Dec° pairs) between two constellations. */
class BoundaryEdge(val raDeg: DoubleArray, val decDeg: DoubleArray, val con1: Int, val con2: Int)

/**
 * IAU constellation identification (all 88) using the Delporte (1930) boundaries defined in B1875.0, via the
 * Roman (1987) lookup table (CDS VI/42). Boundary drawing data: pbarbier.com edges_18 (as shipped by Stellarium,
 * CC BY-SA 4.0) in assets/astro/const_bounds.bin.
 */
object Constellations {
    val all: List<Constellation> = List(88) {
        Constellation(it, ConstellationData.ABBR[it], ConstellationData.LATIN[it], ConstellationData.FA[it],
            ConstellationData.FA_DESC[it], ConstellationData.AR[it])
    }
    private val byAbbr = all.associateBy { it.abbr.lowercase() }
    fun byAbbr(abbr: String): Constellation? = byAbbr[abbr.lowercase()]

    /** The 13 constellations crossed by the ecliptic (incl. Ophiuchus). */
    val ZODIACAL = listOf("Psc", "Ari", "Tau", "Gem", "Cnc", "Leo", "Vir", "Lib", "Sco", "Oph", "Sgr", "Cap", "Aqr").map { byAbbr(it)!! }

    /** Identify the constellation of mean RA/Dec (degrees) referred to the equinox of [epochJde] (default J2000). */
    fun find(raDeg: Double, decDeg: Double, epochJde: Double = AstroTime.J2000): Constellation {
        val (ra, dec) = EarthFrame.precessEquatorial(raDeg, decDeg, epochJde, AstroTime.B1875)
        return findB1875(ra, dec)
    }

    /** Identify from B1875.0 coordinates (degrees). */
    fun findB1875(raDeg: Double, decDeg: Double): Constellation {
        val raH = AMath.norm360(raDeg) / 15.0
        val t = ConstellationData.ROMAN
        var i = 0
        while (i < t.size) {
            if (decDeg >= t[i + 2] && raH >= t[i] && raH < t[i + 1]) return all[t[i + 3].toInt()]
            i += 4
        }
        return all[ConstellationData.ABBR.indexOf("Oct")]
    }

    /**
     * Constellation a body is in at an instant (geocentric, or topocentric if [observer] is given).
     * Uses apparent place with nutation removed (mean equator & equinox of date), then precesses to B1875.
     */
    fun ofBody(body: Body, epochMillis: Long, observer: Observer? = null): Constellation {
        val (ra, dec, jde) = meanRaDec(body, AstroTime.jdFromMillis(epochMillis), observer)
        return find(ra, dec, jde)
    }

    /** Mean-of-date RA/Dec (deg) of a body + its jde (internal helper also used by MoonInScorpio). */
    internal fun meanRaDec(body: Body, jd: Double, observer: Observer?): Triple<Double, Double, Double> {
        val jde = AstroTime.jdeFromJd(jd)
        val nut = EarthFrame.nutation(jde)
        val e = Ephemeris.apparentEcliptic(body, jde, nut)
        val eps0 = EarthFrame.meanObliquity(jde)
        var (ra, dec) = EarthFrame.eclToEq(e.lon - nut.dPsi, e.lat, eps0)
        if (observer != null && e.r > 0) {
            // topocentric shift computed with mean sidereal time (nutation-free frame)
            val (tra, tdec, _) = EarthFrame.topocentric(ra * RAD, dec * RAD, e.r * AMath.AU_KM, jd,
                observer.copy(lonDeg = observer.lonDeg - (EarthFrame.gastDeg(jd, jde) - EarthFrame.gmstDeg(jd))))
            ra = tra * DEG; dec = tdec * DEG
        }
        return Triple(ra * RAD, dec * RAD, jde)
    }

    // ---------------- boundaries ----------------
    private class RawEdge(val parallel: Boolean, val ra1: Double, val de1: Double, val ra2: Double, val de2: Double, val c1: Int, val c2: Int)

    private val rawEdges: List<RawEdge> by lazy {
        DataInputStream(Res.open("astro/const_bounds.bin").buffered()).use { inp ->
            val m = ByteArray(4); inp.readFully(m); require(String(m) == "CBND")
            List(inp.readInt()) {
                RawEdge(inp.readByte().toInt() == 1, inp.readFloat().toDouble(), inp.readFloat().toDouble(),
                    inp.readFloat().toDouble(), inp.readFloat().toDouble(), inp.readByte().toInt(), inp.readByte().toInt())
            }
        }
    }

    /**
     * All boundary edges precessed to the mean equinox of [epochJde] (default J2000). Parallels of B1875 declination
     * are densified every [stepDeg] of RA so they curve correctly after precession.
     */
    fun boundaries(epochJde: Double = AstroTime.J2000, stepDeg: Double = 1.0, onlyConstellation: String? = null): List<BoundaryEdge> {
        val mat = EarthFrame.precessionMatrix(AstroTime.B1875, epochJde)
        val only = onlyConstellation?.let { byAbbr(it)?.index }
        return rawEdges.filter { only == null || it.c1 == only || it.c2 == only }.map { e ->
            val pts = ArrayList<Pair<Double, Double>>()
            if (e.parallel) {
                var d = AMath.norm180(e.ra2 - e.ra1)
                val n = maxOf(1, (kotlin.math.abs(d) / stepDeg).toInt())
                for (k in 0..n) pts.add(Pair(e.ra1 + d * k / n, e.de1))
            } else { pts.add(Pair(e.ra1, e.de1)); pts.add(Pair(e.ra2, e.de2)) }
            val ra = DoubleArray(pts.size); val de = DoubleArray(pts.size)
            for (k in pts.indices) {
                val v = mat * Vec3.fromSpherical(pts[k].first * DEG, pts[k].second * DEG)
                ra[k] = v.lon() * RAD; de[k] = v.lat() * RAD
            }
            BoundaryEdge(ra, de, e.c1, e.c2)
        }
    }

    /**
     * Closed outline polygon of one constellation (e.g. "Sco"): edges chained end-to-end in B1875 and then precessed.
     * Returns RA/Dec vertex lists (degrees) — one list per closed ring (Serpens has two).
     */
    fun outline(abbr: String, epochJde: Double = AstroTime.J2000, stepDeg: Double = 1.0): List<List<Pair<Double, Double>>> {
        val ci = byAbbr(abbr)?.index ?: return emptyList()
        val segs = rawEdges.filter { it.c1 == ci || it.c2 == ci }.toMutableList()
        fun key(r: Double, d: Double) = Math.round(AMath.norm360(r) * 1000) * 1000000L + Math.round(d * 1000)
        val rings = ArrayList<List<Pair<Double, Double>>>()
        val mat = EarthFrame.precessionMatrix(AstroTime.B1875, epochJde)
        while (segs.isNotEmpty()) {
            val first = segs.removeAt(0)
            val chain = ArrayList<RawEdge>(); chain.add(first)
            var endR = first.ra2; var endD = first.de2; val startKey = key(first.ra1, first.de1)
            var guard = 0
            while (key(endR, endD) != startKey && guard++ < 1000) {
                val k = key(endR, endD)
                val i = segs.indexOfFirst { key(it.ra1, it.de1) == k || key(it.ra2, it.de2) == k }
                if (i < 0) break
                val s = segs.removeAt(i)
                val fwd = key(s.ra1, s.de1) == k
                val oriented = if (fwd) s else RawEdge(s.parallel, s.ra2, s.de2, s.ra1, s.de1, s.c1, s.c2)
                chain.add(oriented); endR = oriented.ra2; endD = oriented.de2
            }
            val ring = ArrayList<Pair<Double, Double>>()
            for (e in chain) {
                val n = if (e.parallel) maxOf(1, (kotlin.math.abs(AMath.norm180(e.ra2 - e.ra1)) / stepDeg).toInt()) else 1
                val d = AMath.norm180(e.ra2 - e.ra1)
                for (k in 0 until n) {
                    val r = if (e.parallel) e.ra1 + d * k / n else e.ra1
                    val de = if (e.parallel) e.de1 else e.de1 + (e.de2 - e.de1) * k / n
                    val v = mat * Vec3.fromSpherical(r * DEG, de * DEG)
                    ring.add(Pair(v.lon() * RAD, v.lat() * RAD))
                }
            }
            rings.add(ring)
        }
        return rings
    }
}
