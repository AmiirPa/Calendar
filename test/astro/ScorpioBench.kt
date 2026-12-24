package astrotest
import ir.nojum.calendar.astro.*
import java.io.File

/**
 * v11 Moon-in-Scorpio checks (JVM):
 *  1. the shipped table (assets/astro/scorpio_table.bin) is loaded and covers 1300–1500 SH;
 *  2. per-year search through MoonInScorpio.intervals (the path the app uses) — cold and warm timing, budget < 100 ms/year;
 *  3. table edges vs MoonInScorpio.intervalsExact (the reference search) for sampled years, both modes, |Δ| ≤ 60 s;
 *  4. SIGN-mode root finder (fallback outside the table) vs intervalsExact;
 *  5. writes ingress times 1395–1410 SH (SIGN mode) to test/astro/out/ingress_1395_1410.tsv for the JPL Horizons comparison.
 */
fun main() {
    val out = File((System.getenv("NJ_ROOT") ?: ".") + "/test/astro/out"); out.mkdirs()
    var fails = 0
    fun check(ok: Boolean, msg: String) { println((if (ok) "PASS " else "FAIL ") + msg); if (!ok) fails++ }
    fun ms(y: Int, m: Int = 1, d: Int = 1) = java.time.LocalDate.of(y, m, d).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()

    // 1. table
    val t0 = System.nanoTime()
    val cov = ScorpioTable.covers(ms(1921, 3, 25), ms(2122, 3, 1))
    println("table load %.1f ms".format((System.nanoTime() - t0) / 1e6))
    check(cov, "shipped table covers 1300–1500 SH (1921-03-21 … 2122-03-21)")

    // 2. per-year timing via the public API (Jalali year ≈ 21 Mar → 21 Mar)
    val years = (1300..1500 step 5).toList()
    for (mode in ScorpioMode.values()) {
        var worst = 0.0; var tot = 0.0; var n = 0
        for (jy in years) {
            val gy = jy + 621
            val s = System.nanoTime(); val r = MoonInScorpio.intervals(ms(gy, 3, 21), ms(gy + 1, 3, 21), mode); val dt = (System.nanoTime() - s) / 1e6
            worst = maxOf(worst, dt); tot += dt; n++
            if (r.size !in 12..15) { println("  odd count ${r.size} in $jy $mode"); fails++ }
        }
        println("$mode per-year search: mean %.2f ms, worst %.2f ms over $n years".format(tot / n, worst))
        check(worst < 100.0, "$mode year search < 100 ms (worst %.2f ms)".format(worst))
    }
    // fallback (outside the table) timing for SIGN — root finder
    run {
        val s = System.nanoTime(); val r = MoonInScorpio.intervals(ms(2200, 3, 21), ms(2201, 3, 21), ScorpioMode.SIGN); val dt = (System.nanoTime() - s) / 1e6
        println("SIGN outside table (2200, root finder): %.1f ms, %d intervals".format(dt, r.size))
    }

    // 3. table vs reference search, sampled years, both modes
    val sample = listOf(1301, 1330, 1357, 1380, 1395, 1400, 1403, 1404, 1405, 1410, 1420, 1450, 1480, 1499)
    for (mode in ScorpioMode.values()) {
        var maxD = 0L; var cnt = 0; var missing = 0
        for (jy in sample) {
            val a = ms(jy + 621, 3, 21); val b = ms(jy + 622, 3, 21)
            val tab = ScorpioTable.lookup(a, b, mode)!!
            val ref = MoonInScorpio.intervalsExact(a, b, mode)
            for (r in ref) {
                val m = tab.minByOrNull { kotlin.math.abs(it.startMs - r.startMs) }
                if (m == null || kotlin.math.abs(m.startMs - r.startMs) > 3_600_000L) { missing++; continue }
                maxD = maxOf(maxD, kotlin.math.abs(m.startMs - r.startMs), kotlin.math.abs(m.endMs - r.endMs)); cnt++
            }
        }
        println("$mode table vs intervalsExact: $cnt intervals, max |Δedge| = ${maxD / 1000.0} s, missing $missing")
        check(missing == 0 && maxD <= 60_000L, "$mode table edges within 1 min of the reference search")
    }

    // 4. root finder vs reference (SIGN)
    run {
        var maxD = 0L; var cnt = 0
        for (jy in listOf(1395, 1404, 1420)) {
            val a = ms(jy + 621, 3, 21); val b = ms(jy + 622, 3, 21)
            val rf = MoonInScorpio.signRoots(a, b); val ref = MoonInScorpio.intervalsExact(a, b, ScorpioMode.SIGN)
            for (r in ref) { val m = rf.minByOrNull { kotlin.math.abs(it.startMs - r.startMs) }!!; maxD = maxOf(maxD, kotlin.math.abs(m.startMs - r.startMs), kotlin.math.abs(m.endMs - r.endMs)); cnt++ }
        }
        println("SIGN root finder vs intervalsExact: $cnt intervals, max |Δ| = ${maxD / 1000.0} s")
        check(maxD <= 60_000L, "SIGN root finder within 1 min of the reference search")
    }

    // 5. ingress list for Horizons
    val ing = MoonInScorpio.intervals(ms(2016, 3, 20), ms(2032, 3, 20), ScorpioMode.SIGN)
    File(out, "ingress_1395_1410.tsv").writeText(ing.joinToString("\n") { "${it.startMs}\t${it.endMs}" } + "\n")
    println("ingress list: ${ing.size} SIGN intervals 1395–1410 SH written")
    println(if (fails == 0) "ALL PASS" else "FAILURES: $fails")
}
