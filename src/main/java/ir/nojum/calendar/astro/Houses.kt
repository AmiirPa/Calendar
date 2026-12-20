package ir.nojum.calendar.astro

import ir.nojum.calendar.astro.AMath.DEG
import ir.nojum.calendar.astro.AMath.RAD
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

enum class HouseSystem(val fa: String) {
    PLACIDUS("پلاسیدوس"), KOCH("کخ"), EQUAL("مساوی (از طالع)"), WHOLE_SIGN("برج کامل"), PORPHYRY("فرفوریوس"),
}

/**
 * House cusps. [cusps] has 12 entries, cusps[0] = 1st house (Ascendant for quadrant systems), all tropical
 * ecliptic longitudes in degrees (apply an [Ayanamsa] yourself or use [Houses.compute] with ayanamsa).
 * [systemUsed] may differ from the requested one: Placidus/Koch are undefined above the polar circles
 * (|φ| > 90° − ε) and fall back to Porphyry there.
 */
data class HouseCusps(
    val requested: HouseSystem,
    val systemUsed: HouseSystem,
    val cusps: DoubleArray,
    val ascendantDeg: Double,
    val mcDeg: Double,
    /** Armc = local sidereal time, degrees */
    val armcDeg: Double,
    val vertexDeg: Double,
    val obliquityDeg: Double,
) {
    /** House number 1..12 containing ecliptic longitude [lonDeg]. */
    fun houseOf(lonDeg: Double): Int {
        for (i in 0 until 12) {
            val a = cusps[i]; val b = cusps[(i + 1) % 12]
            val span = AMath.norm360(b - a); val x = AMath.norm360(lonDeg - a)
            if (x < span) return i + 1
        }
        return 1
    }
}

/** Ascendant, MC and house cusps (Placidus, Koch, Equal, Whole-sign, Porphyry). */
object Houses {
    fun compute(epochMs: Long, obs: Observer, system: HouseSystem, ayanamsa: Ayanamsa = Ayanamsa.NONE): HouseCusps {
        val jd = AstroTime.jdFromMillis(epochMs); val jde = AstroTime.jdeFromJd(jd)
        val eps = EarthFrame.trueObliquity(jde)
        val armc = EarthFrame.lastDeg(jd, obs.lonDeg)
        val h = computeArmc(armc, obs.latDeg, eps * RAD, system)
        if (ayanamsa == Ayanamsa.NONE) return h
        val a = ayanamsa.degrees(jde)
        val sid = DoubleArray(12) { AMath.norm360(h.cusps[it] - a) }
        val wholeSid = if (system == HouseSystem.WHOLE_SIGN) DoubleArray(12) { AMath.norm360(kotlin.math.floor(AMath.norm360(h.ascendantDeg - a) / 30) * 30 + 30 * it) } else sid
        return h.copy(cusps = wholeSid, ascendantDeg = AMath.norm360(h.ascendantDeg - a), mcDeg = AMath.norm360(h.mcDeg - a), vertexDeg = AMath.norm360(h.vertexDeg - a))
    }

    /** Ecliptic longitude of the point with oblique ascension [oaDeg] at latitude [latDeg] (= Ascendant for RAMC=OA−90). */
    private fun ascFromOa(oaDeg: Double, latDeg: Double, epsDeg: Double): Double {
        val r = (oaDeg - 90.0) * DEG; val e = epsDeg * DEG; val f = latDeg * DEG
        return AMath.norm360(atan2(cos(r), -(sin(r) * cos(e) + tan(f) * sin(e))) * RAD)
    }

    fun ascendant(armcDeg: Double, latDeg: Double, epsDeg: Double) = ascFromOa(armcDeg + 90.0, latDeg, epsDeg)

    fun mc(armcDeg: Double, epsDeg: Double): Double {
        val r = armcDeg * DEG
        return AMath.norm360(atan2(sin(r), cos(r) * cos(epsDeg * DEG)) * RAD)
    }

    fun computeArmc(armcDeg: Double, latDeg: Double, epsDeg: Double, system: HouseSystem): HouseCusps {
        val asc = ascendant(armcDeg, latDeg, epsDeg)
        val mc = mc(armcDeg, epsDeg)
        // vertex (v12.4, review astro-1): western intersection of the ecliptic with the prime vertical — the "ascendant" of the
        // co-latitude (90−φ, or −90−φ south) at RAMC−180. Checked against a brute-force prime-vertical search (< 0.001°).
        val vtx = ascFromOa(armcDeg - 90.0, if (latDeg >= 0) 90.0 - latDeg else -90.0 - latDeg, epsDeg)
        val polar = abs(latDeg) > 90.0 - epsDeg
        var used = system
        val c = DoubleArray(12)
        when (system) {
            HouseSystem.EQUAL -> for (i in 0 until 12) c[i] = AMath.norm360(asc + 30.0 * i)
            HouseSystem.WHOLE_SIGN -> { val s = kotlin.math.floor(asc / 30.0) * 30.0; for (i in 0 until 12) c[i] = AMath.norm360(s + 30.0 * i) }
            HouseSystem.PORPHYRY -> porphyry(asc, mc, c)
            HouseSystem.KOCH -> if (polar) { used = HouseSystem.PORPHYRY; porphyry(asc, mc, c) } else koch(armcDeg, latDeg, epsDeg, asc, mc, c)
            HouseSystem.PLACIDUS -> if (polar || !placidus(armcDeg, latDeg, epsDeg, asc, mc, c)) { used = HouseSystem.PORPHYRY; porphyry(asc, mc, c) }
        }
        return HouseCusps(system, used, c, asc, mc, AMath.norm360(armcDeg), vtx, epsDeg)
    }

    private fun fillOpposites(asc: Double, mc: Double, c: DoubleArray) {
        c[0] = asc; c[9] = mc
        c[3] = AMath.norm360(mc + 180); c[6] = AMath.norm360(asc + 180)
        c[4] = AMath.norm360(c[10] + 180); c[5] = AMath.norm360(c[11] + 180)
        c[7] = AMath.norm360(c[1] + 180); c[8] = AMath.norm360(c[2] + 180)
    }

    private fun porphyry(asc: Double, mc: Double, c: DoubleArray) {
        val q = AMath.norm360(asc - mc) / 3.0 // MC→ASC quadrant
        c[10] = AMath.norm360(mc + q); c[11] = AMath.norm360(mc + 2 * q)
        val q2 = AMath.norm360(mc + 180 - asc) / 3.0 // ASC→IC
        c[1] = AMath.norm360(asc + q2); c[2] = AMath.norm360(asc + 2 * q2)
        fillOpposites(asc, mc, c)
    }

    /** Koch (birthplace) houses: trisection of the MC degree's diurnal semi-arc in time. */
    private fun koch(armc: Double, lat: Double, eps: Double, asc: Double, mc: Double, c: DoubleArray) {
        val decMc = asin(sin(eps * DEG) * sin(mc * DEG))
        val ad = asin((tan(lat * DEG) * tan(decMc)).coerceIn(-1.0, 1.0)) * RAD
        val dsa = 90.0 + ad
        // cusp n = Ascendant computed for sidereal time ARMC + k·DSA/3
        c[10] = ascendant(armc - 2 * dsa / 3, lat, eps)
        c[11] = ascendant(armc - dsa / 3, lat, eps)
        c[1] = ascendant(armc + dsa / 3, lat, eps)
        c[2] = ascendant(armc + 2 * dsa / 3, lat, eps)
        fillOpposites(asc, mc, c)
    }

    /** Placidus: each intermediate cusp's RA satisfies the semi-arc proportion; solved by fixed-point iteration. */
    private fun placidus(armc: Double, lat: Double, eps: Double, asc: Double, mc: Double, c: DoubleArray): Boolean {
        val e = eps * DEG; val tf = tan(lat * DEG)
        fun solve(frac: Double, above: Boolean): Double? {
            // above: RA = ARMC + frac·DSA ; below: RA = ARMC + 180 − frac·NSA
            var lon = AMath.norm360(mc + (if (above) frac * 90 else 180 - frac * 90))
            repeat(100) {
                val dec = asin(sin(e) * sin(lon * DEG))
                val x = tf * tan(dec); if (abs(x) >= 1) return null
                val ad = asin(x) * RAD
                val ra = if (above) armc + frac * (90 + ad) else armc + 180 - frac * (90 - ad)
                val newLon = AMath.norm360(atan2(sin(ra * DEG), cos(ra * DEG) * cos(e)) * RAD)
                if (abs(AMath.norm180(newLon - lon)) < 1e-9) return newLon
                lon = newLon
            }
            return lon
        }
        c[10] = solve(1.0 / 3, true) ?: return false
        c[11] = solve(2.0 / 3, true) ?: return false
        c[1] = solve(2.0 / 3, false) ?: return false
        c[2] = solve(1.0 / 3, false) ?: return false
        fillOpposites(asc, mc, c)
        return true
    }

}
