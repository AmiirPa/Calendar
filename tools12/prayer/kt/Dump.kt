import ir.nojum.calendar.cal.*
import java.io.File
import java.time.ZoneId

/** Dumps the engine's exact (unrounded) local minutes for every row of the golden TSV. args: tsv out */
fun zoneOf(city: String): ZoneId = ZoneId.of(when (city) {
    "Najaf", "Karbala", "Kadhimain", "Samarra" -> "Asia/Baghdad"
    "Makkah", "Madinah" -> "Asia/Riyadh"
    "Damascus" -> "Asia/Damascus"
    else -> "Asia/Tehran" })
fun main(a: Array<String>) {
    val keys = listOf(PrayerTime.FAJR, PrayerTime.SUNRISE, PrayerTime.DHUHR, PrayerTime.SUNSET, PrayerTime.MAGHRIB, PrayerTime.MIDNIGHT)
    val out = StringBuilder()
    for (l in File(a[0]).readLines()) {
        if (l.isBlank() || l.startsWith("#")) continue
        val p = l.split("\t")
        val jdn = Jalali.toJdn(p[1].toInt(), p[2].toInt(), p[3].toInt())
        val z = zoneOf(p[0])
        val d = PrayerCalc.compute(jdn, p[4].toDouble(), p[5].toDouble(), zone = z)
        val g = CalMath.jdnToGregorian(jdn)
        val ld = java.time.LocalDate.of(g[0], g[1], g[2])
        val mid0 = ld.atStartOfDay(z).toInstant().toEpochMilli()
        out.append(p.take(4).joinToString("\t"))
        for (k in keys) { val ms = d.exactMillis[k]!!; out.append("\t%.6f".format((ms - mid0) / 60000.0)) }
        out.append("\n")
    }
    File(a[1]).writeText(out.toString())
}
