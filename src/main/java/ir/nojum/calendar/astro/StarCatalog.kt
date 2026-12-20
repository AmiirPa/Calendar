package ir.nojum.calendar.astro

import ir.nojum.calendar.astro.AMath.DEG
import ir.nojum.calendar.astro.AMath.RAD
import ir.nojum.calendar.core.Res
import java.io.DataInputStream

/**
 * A catalogue star (J2000.0, epoch 2000). Source: HYG database v4.1 (astronexus, CC BY-SA 4.0), all stars with
 * V ≤ 6.5 plus every star used by a constellation figure. Sorted by magnitude (brightest first).
 */
class Star(
    val index: Int,
    val hip: Int,
    val raDeg: Double,
    val decDeg: Double,
    val mag: Double,
    /** B−V colour index, NaN if unknown. */
    val bv: Double,
    /** proper motion in RA·cosδ and Dec, mas/yr */
    val pmRaMasYr: Double,
    val pmDecMasYr: Double,
    /** IAU/common proper name ("Antares") or "". */
    val name: String,
    /** Persian traditional name («قلب‌العقرب») or "". */
    val nameFa: String,
    /** Arabic traditional name or "". */
    val nameAr: String,
    /** Bayer/Flamsteed designation with Greek letter, e.g. "α Sco", or "". */
    val designation: String,
) {
    /** Approximate RGB colour (0xRRGGBB) from B−V (Ballesteros 2012 temperature → blackbody). */
    val rgb: Int get() = StarCatalog.bvToRgb(if (bv.isNaN()) 0.6 else bv)

    /** Mean RA/Dec (deg) at [jde]'s equinox including proper motion. */
    fun meanRaDecAt(jde: Double): Pair<Double, Double> {
        val years = (jde - AstroTime.J2000) / 365.25
        val dec0 = decDeg + pmDecMasYr * years / 3.6e6
        val ra0 = raDeg + pmRaMasYr * years / 3.6e6 / kotlin.math.cos(decDeg * DEG).coerceAtLeast(1e-6)
        return EarthFrame.precessEquatorial(ra0, dec0, AstroTime.J2000, jde)
    }

    val constellation: Constellation get() = Constellations.find(raDeg, decDeg)
}

/** Constellation stick figure: polylines of star indices into [StarCatalog.stars]. */
class ConstellationFigure(val constellation: Constellation, val polylines: List<IntArray>)

/** Reader for assets/astro/stars.bin and const_lines.bin (Stellarium "modern" sky culture lines, CC BY-SA 4.0). */
object StarCatalog {
    val stars: List<Star> by lazy { loadStars() }
    val figures: List<ConstellationFigure> by lazy { loadFigures() }
    private val byHip: Map<Int, Star> by lazy { stars.filter { it.hip > 0 }.associateBy { it.hip } }

    fun byHip(hip: Int): Star? = byHip[hip]
    fun byName(name: String): Star? = stars.firstOrNull { it.name.equals(name, true) || it.nameFa == name }
    /** Stars brighter than or equal to [limitMag] (fast: list is magnitude-sorted). */
    fun brighterThan(limitMag: Double): List<Star> { val i = stars.indexOfFirst { it.mag > limitMag }; return if (i < 0) stars else stars.subList(0, i) }
    fun figure(abbr: String): ConstellationFigure? = figures.firstOrNull { it.constellation.abbr.equals(abbr, true) }

    private fun loadStars(): List<Star> = DataInputStream(Res.open("astro/stars.bin").buffered()).use { inp ->
        val m = ByteArray(4); inp.readFully(m); require(String(m) == "STAR")
        val n = inp.readInt()
        fun str(): String { val len = inp.readUnsignedShort(); val b = ByteArray(len); inp.readFully(b); return String(b, Charsets.UTF_8) }
        List(n) { i ->
            val hip = inp.readInt(); val ra = inp.readFloat().toDouble(); val dec = inp.readFloat().toDouble()
            val mag = inp.readShort() / 100.0; val bvS = inp.readShort().toInt()
            val pmr = inp.readFloat().toDouble(); val pmd = inp.readFloat().toDouble()
            val name = str(); val fa = str(); val ar = str(); val des = str()
            Star(i, hip, ra, dec, mag, if (bvS == -32768) Double.NaN else bvS / 1000.0, pmr, pmd, name, fa, ar, des)
        }
    }

    private fun loadFigures(): List<ConstellationFigure> = DataInputStream(Res.open("astro/const_lines.bin").buffered()).use { inp ->
        val m = ByteArray(4); inp.readFully(m); require(String(m) == "CLIN")
        List(inp.readInt()) {
            val c = Constellations.all[inp.readByte().toInt()]
            val np = inp.readShort().toInt()
            ConstellationFigure(c, List(np) { IntArray(inp.readShort().toInt()) { inp.readInt() } })
        }
    }

    /** B−V → sRGB (approximate). */
    fun bvToRgb(bv0: Double): Int {
        val bv = bv0.coerceIn(-0.4, 2.0)
        val t = 4600.0 * (1.0 / (0.92 * bv + 1.7) + 1.0 / (0.92 * bv + 0.62))
        // Tanner Helland blackbody approximation
        val k = t / 100.0
        val r = if (k <= 66) 255.0 else (329.698727446 * Math.pow(k - 60, -0.1332047592)).coerceIn(0.0, 255.0)
        val g = if (k <= 66) (99.4708025861 * kotlin.math.ln(k) - 161.1195681661).coerceIn(0.0, 255.0)
                else (288.1221695283 * Math.pow(k - 60, -0.0755148492)).coerceIn(0.0, 255.0)
        val b = if (k >= 66) 255.0 else if (k <= 19) 0.0 else (138.5177312231 * kotlin.math.ln(k - 10) - 305.0447927307).coerceIn(0.0, 255.0)
        return (r.toInt() shl 16) or (g.toInt() shl 8) or b.toInt()
    }

    /** Horizontal position of a star for an observer (v12.0.6 apparent place: precession + nutation + annual aberration, then refraction). */
    fun horizontal(star: Star, epochMillis: Long, obs: Observer, refraction: Boolean = true): Horizontal {
        val jd = AstroTime.jdFromMillis(epochMillis); val jde = AstroTime.jdeFromJd(jd)
        val (ra0, dec0) = star.meanRaDecAt(jde)
        val (ra2, dec2) = Apparent.raDec(Apparent.frame(jde), ra0, dec0)
        val ha = EarthFrame.lastDeg(jd, obs.lonDeg) - ra2
        val h = EarthFrame.horizontal(ha, dec2, obs.latDeg)
        return if (refraction) Horizontal(h.azimuthDeg, h.altitudeDeg + EarthFrame.refractionDeg(h.altitudeDeg)) else h
    }
}
