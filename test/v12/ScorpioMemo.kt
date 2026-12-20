package ir.nojum.calendar.test.v12
import ir.nojum.calendar.astro.*
/** 12.0.11: MoonInScorpio memoised (chunked) results == uncached intervalsExact, sidereal + constellation, 2026-01-01..2028-03-01. */
object ScorpioMemo {
    @JvmStatic fun main(a: Array<String>) {
        val from = 1767225600000L; val to = 1835481600000L // 2026-01-01 .. 2028-03-01 UTC (26 months)
        var fails = 0; var n = 0
        for ((mode, ay) in listOf(ScorpioMode.CONSTELLATION to Ayanamsa.NONE, ScorpioMode.SIGN to Ayanamsa.LAHIRI, ScorpioMode.CONSTELLATION to Ayanamsa.LAHIRI)) {
            val ref = MoonInScorpio.intervalsExact(from - 5 * 86_400_000L, to + 5 * 86_400_000L, mode, ay, null)
            // query sliding windows of varying length (crossing 64-day chunk edges) through the cached path
            var t = from; var w = 0
            while (t < to) {
                val len = minOf(longArrayOf(1, 3, 10, 30, 92)[w % 5] * 86_400_000L + 3_600_000L * (w % 7), to - t)
                val got = MoonInScorpio.intervals(t, t + len, mode, ay, null)
                val exp = ref.filter { it.endMs > t && it.startMs < t + len }
                n++
                val ok = got.size == exp.size && got.zip(exp).all { (g, e) -> Math.abs(g.startMs - e.startMs) <= 2000 && Math.abs(g.endMs - e.endMs) <= 2000 }
                if (!ok) { fails++; if (fails < 10) println("MISMATCH $mode $ay t=$t len=$len got=$got exp=$exp") }
                t += len / 2 + 86_400_000L; w++
            }
            println("$mode/$ay: ref intervals=${ref.size}")
        }
        println("windows=$n failures=$fails")
        // timing: second call served from cache
        val t0 = System.nanoTime(); MoonInScorpio.intervals(from, from + 90L * 86_400_000L, ScorpioMode.CONSTELLATION, Ayanamsa.LAHIRI, null); val t1 = System.nanoTime()
        println("cached 90-day query ms=" + (t1 - t0) / 1e6)
        if (fails > 0) System.exit(1)
    }
}
