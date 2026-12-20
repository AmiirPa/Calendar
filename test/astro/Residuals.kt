package astrotest
import ir.nojum.calendar.astro.*
import java.io.File
/** args: file body → prints "decimalYear dLon(arcsec) dLat" (TT comparison) */
fun main(args: Array<String>) {
    val b = Body.valueOf(args[1])
    for (ln in File(args[0]).readLines()) {
        val p = ln.trim().split(Regex("\\s+")).map { it.toDouble() }
        val e = Ephemeris.positionJd(b, AstroTime.jdFromJde(p[0]))
        println(String.format("%.3f %.4f %.4f %.4f", AstroTime.decimalYear(p[0]), AMath.norm180(e.lonDeg - p[5]) * 3600, (e.latDeg - p[6]) * 3600,
            AMath.separationDeg(e.raDeg, e.decDeg, p[1], p[2]) * 3600))
    }
}
