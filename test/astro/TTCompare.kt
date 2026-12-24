package astrotest
import ir.nojum.calendar.astro.*
import java.io.File
/** args: file body — compares in TT (no ΔT), prints dLon", dRA/Dec" */
fun main(args: Array<String>) {
    for ((f, b) in listOf("sun_tt.txt" to Body.SUN, "mars_tt.txt" to Body.MARS, "jup_tt.txt" to Body.JUPITER)) {
        println(b)
        for (ln in File((System.getenv("NJ_ROOT") ?: ".") + "/tools/astro/ref/$f").readLines()) {
            val p = ln.trim().split(Regex("\\s+")).map { it.toDouble() }
            val jde = p[0]; val e = Ephemeris.positionJd(b, AstroTime.jdFromJde(jde))
            val y = AstroTime.decimalYear(jde)
            println(String.format("  %.1f dLon=%7.3f\" dLat=%7.3f\" dRA*cos=%7.3f\" dDec=%7.3f\"", y, AMath.norm180(e.lonDeg - p[5]) * 3600, (e.latDeg - p[6]) * 3600,
                AMath.norm180(e.raDeg - p[1]) * 3600 * Math.cos(Math.toRadians(p[2])), (e.decDeg - p[2]) * 3600))
        }
    }
}
