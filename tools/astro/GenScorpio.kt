import ir.nojum.calendar.astro.*
import java.io.File
/** Generates Moon-in-Scorpio intervals with the reference search for [y0, y1) Gregorian years (args: y0 y1 outFile). */
fun main(a: Array<String>) {
    val y0 = a[0].toInt(); val y1 = a[1].toInt(); val sb = StringBuilder()
    for (m in ScorpioMode.values()) {
        val from = java.time.LocalDate.of(y0, 1, 1).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        val to = java.time.LocalDate.of(y1, 1, 1).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        for (iv in MoonInScorpio.intervalsExact(from, to, m)) if (iv.startMs < to && iv.startMs >= from) sb.append("${m.ordinal}\t${iv.startMs}\t${iv.endMs}\n")
    }
    File(a[2]).writeText(sb.toString())
}
