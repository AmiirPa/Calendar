package ir.nojum.calendar.test.v9
import ir.nojum.calendar.cal.*
import java.io.File
import java.time.*

/** Validates PrayerCalc (Geophysics method) against the official tables in test/fixtures/prayer. Exit code 1 when any |Δ| > limit. */
object PrayerValidate {
    @JvmStatic fun main(a: Array<String>) {
        val limit = a.getOrNull(0)?.toDouble() ?: 60.0
        val z = ZoneId.of("Asia/Tehran"); var n = 0; var worst = 0.0; var sum = 0.0; var exact = 0; var signed = 0.0
        val per = LinkedHashMap<String, DoubleArray>()   // city|time → [max, sum, n]
        val names = listOf("FAJR", "SUNRISE", "DHUHR", "SUNSET", "MAGHRIB", "MIDNIGHT")
        val files = File((System.getenv("NJ_ROOT") ?: ".") + "/test/fixtures/prayer").listFiles { f -> f.name.startsWith("geophysics_") && f.name.endsWith(".csv") }!!.sorted()
        for (l in files.flatMap { it.readLines() }) {
            if (l.startsWith("#") || l.isBlank()) continue
            val f = l.split(','); val city = f[0]; val lat = f[1].toDouble(); val lon = f[2].toDouble(); val d = f[3].toInt()
            val jdn = Jalali.toJdn(1405, 1, d)
            val p = PrayerCalc.compute(jdn, lat, lon, 0.0, z, PrayerSettings(roundToMinute = false))
            for ((i, k) in names.withIndex()) {
                val off = f[4 + i].split(':'); var offMin = off[0].toInt() * 60 + off[1].toInt()
                val ms = p.epochMillis[PrayerTime.valueOf(k)]!!
                val loc = Instant.ofEpochMilli(ms).atZone(z); var ourSec = loc.hour * 3600 + loc.minute * 60 + loc.second + loc.nano / 1e9
                val err = ourSec - offMin * 60.0    // official = HH:MM (rounded); ideal |err| ≤ 30 s
                if (Math.round(ourSec / 60.0).toInt() == offMin) exact++; signed += err
                val e = Math.abs(err); worst = maxOf(worst, e); sum += e; n++
                val r = per.getOrPut("$city|$k") { DoubleArray(3) }; r[0] = maxOf(r[0], err.let { Math.abs(it) }); r[1] += e; r[2]++
            }
        }
        println("prayer validation: $n comparisons, max |Δ| = ${"%.1f".format(worst)} s, mean |Δ| = ${"%.1f".format(sum / n)} s (official minute vs exact seconds); nearest-minute identical: $exact/$n; mean signed Δ ${"%.1f".format(signed / n)} s")
        for ((k, v) in per) println("  $k max ${"%.0f".format(v[0])} s mean ${"%.0f".format(v[1] / v[2])} s")
        if (worst > limit) { println("FAIL: limit $limit s"); System.exit(1) }
    }
}
