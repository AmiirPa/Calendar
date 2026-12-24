package astrotest
import ir.nojum.calendar.astro.*
import java.io.File
import kotlin.math.abs
import kotlin.math.cos

/** Compares Ephemeris against JPL Horizons (DE441) apparent RA/Dec (Q2), range (Q20), ecliptic of date (Q31). */
fun main() {
    val jds = doubleArrayOf(2451545.0, 2455000.25, 2458849.5, 2460390.1, 2460755.0, 2460995.7, 2461357.3, 2461700.9, 2462500.0, 2466000.5)
    val lines = File((System.getenv("NJ_ROOT") ?: ".") + "/tools/astro/ref/horizons_out.txt").readLines()
    val maxBy = HashMap<String, DoubleArray>()
    var idx = 0
    for (ln in lines) {
        val p = ln.trim().split(Regex("\\s+"))
        val body = Body.valueOf(p[0]); val n = p.takeLast(6).map { it.toDouble() }
        val jd = jds[idx % 10]; idx++
        val e = Ephemeris.positionJd(body, jd)
        val sep = AMath.separationDeg(e.raDeg, e.decDeg, n[0], n[1]) * 3600
        val dlon = AMath.norm180(e.lonDeg - n[4]) * 3600 * (if (abs(n[5]) < 89) 1.0 else 0.0)
        val dlat = (e.latDeg - n[5]) * 3600
        val dr = (e.distanceAU - n[2]) / n[2]
        val m = maxBy.getOrPut(p[0]) { DoubleArray(4) }
        m[0] = maxOf(m[0], sep); m[1] = maxOf(m[1], abs(dlon)); m[2] = maxOf(m[2], abs(dlat)); m[3] = maxOf(m[3], abs(dr))
        println(String.format("%-8s jd=%.2f  dRADec=%7.3f\"  dLon=%7.3f\"  dLat=%7.3f\"  dR/R=%.1e", p[0], jd, sep, dlon, dlat, dr))
    }
    println("\nMAX ERRORS vs Horizons (2000–2025-2035 sample):")
    for ((k, m) in maxBy) println(String.format("%-8s RA/Dec %6.2f\"  lon %6.2f\"  lat %6.2f\"  range %.1e", k, m[0], m[1], m[2], m[3]))
}
