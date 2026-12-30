package ir.nojum.calendar.test.saad

import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.cal.Hijri
import ir.nojum.calendar.cal.HijriMode
import ir.nojum.calendar.astro.ScorpioMode
import ir.nojum.calendar.astro.ScorpioTable
import ir.nojum.calendar.astro.MoonInScorpio
import ir.nojum.calendar.saad.DayClass
import ir.nojum.calendar.saad.SaadCalendar
import ir.nojum.calendar.saad.SaadRules

/** 13.2.1: سعد/نحس/عادی rules (astro/saad/SaadRules.kt) on known dates of the official Iranian Hijri table, the day boundary, and the
 *  shipped Moon-in-Scorpio table (both modes). Run: test/saad/run_rules.sh */
object SaadRulesTest {
    private var fails = 0; private var n = 0
    private fun check(name: String, ok: Boolean, detail: String = "") { n++; if (!ok) fails++; println((if (ok) "  ok   " else "  FAIL ") + name + (if (detail.isNotEmpty()) " — $detail" else "")) }
    private fun g(y: Int, m: Int, d: Int) = CalMath.gregorianToJdn(y, m, d)
    private fun hv(jdn: Int) = Hijri.fromJdn(jdn, HijriMode.IRAN).let { Triple(it, SaadRules.classify(it.month, it.day), it.toString()) }

    @JvmStatic fun main(a: Array<String>) {
        Hijri.userAdjustDays = 0
        // --- pure rules (Makarim 1/474–475 days; Bihar 59/54 yearly days)
        check("day 1 → سعد (Makarim «سعد»)", SaadRules.classify(9, 1).cls == DayClass.SAAD)
        check("day 3 → نحس (Makarim «ردئ…»)", SaadRules.classify(9, 3).cls == DayClass.NAHS)
        check("day 4 → سعد with exception", SaadRules.classify(9, 4).cls == DayClass.SAAD && SaadRules.classify(9, 4).reasonFa.contains("استثنا"))
        check("day 28 → عادی (Makarim «ممزوج»)", SaadRules.classify(9, 28).cls == DayClass.NORMAL)
        val m22 = SaadRules.classify(1, 22)
        check("22 Muharram → نحس (Bihar yearly beats Makarim GOOD)", m22.cls == DayClass.NAHS && m22.yearlyNahs && m22.rules.size == 2 && m22.sourceFa.contains("بحار"))
        check("every label names its source", (1..12).all { m -> (1..30).all { d -> SaadRules.classify(m, d).rules.all { it.source.isNotBlank() } } })
        check("short line keeps «مکارم: » suffix", SaadRules.classify(1, 22).short.startsWith("نحس · روز نحس سال") && SaadRules.classify(1, 22).short.contains("مکارم: «"))
        // --- known dates, official Iranian calendar (تقویم رسمی ۱۴۰۶: 1 Dhu al-Qa'dah 1448 = 2027-04-08; 1 Shawwal 1449 = 2028-02-27)
        val (h1, v1, s1) = hv(g(2027, 4, 8)); check("2027-04-08 = 1448/11/01 → سعد", h1.year == 1448 && h1.month == 11 && h1.day == 1 && v1.cls == DayClass.SAAD, s1)
        val (h2, v2, s2) = hv(g(2027, 5, 5)); check("2027-05-05 = 28 Dhu al-Qa'dah → نحس (Bihar yearly)", h2.month == 11 && h2.day == 28 && v2.cls == DayClass.NAHS && v2.yearlyNahs, s2)
        val (h3, v3, s3) = hv(g(2028, 2, 28)); check("2028-02-28 = 2 Shawwal 1449 → نحس (Bihar yearly)", h3.year == 1449 && h3.month == 10 && h3.day == 2 && v3.cls == DayClass.NAHS, s3)
        // user ± correction moves the date (Settings › تقویم; Real.setHijriAdjust stores -days)
        Hijri.userAdjustDays = -1
        val (h4, _, s4) = hv(g(2028, 6, 1)); Hijri.userAdjustDays = 0; val (h5, _, s5) = hv(g(2028, 6, 1))
        check("± correction shifts a predicted date by one day", h4.jdn != h5.jdn || h4.day != h5.day, "$s4 vs $s5")
        // --- day boundary: lunar day changes at sunset
        check("before sunset → same lunar day", SaadRules.lunarShiftAt(1000L, 2000L) == 0)
        check("at/after sunset → next lunar day", SaadRules.lunarShiftAt(2000L, 2000L) == 1 && SaadRules.lunarShiftAt(3000L, 2000L) == 1)
        SaadCalendar.tzHours = 3.5
        val j = g(2026, 12, 31)
        check("civil day boundary: jdnOf(midnight(j)) == j and the instant before is j-1", SaadCalendar.jdnOf(SaadCalendar.midnight(j) + 1e-7) == j && SaadCalendar.jdnOf(SaadCalendar.midnight(j) - 1e-7) == j - 1)
        // --- shipped Scorpio table, both modes
        val from = 1798761600000L /* 2027-01-01T00:00Z */; val to = from + 90L * 86_400_000L
        for (m in ScorpioMode.values()) {
            val t = ScorpioTable.lookup(from, to, m)
            // sign: 30° of longitude ≈ 2–2.8 days; the IAU Scorpius boundary cuts a shorter stretch of the ecliptic (≈ 1–1.5 days)
            val lo = if (m == ScorpioMode.SIGN) 129_600_000L else 7_200_000L; val hi = if (m == ScorpioMode.SIGN) 302_400_000L else 129_600_000L
            check("scorpio table ${m.name}: 3–4 intervals in 90 days, plausible lengths", t != null && t.size in 3..4 && t.all { it.durationMs in lo..hi }, t?.joinToString { String.format(java.util.Locale.US, "%.2fh", it.durationMs / 3.6e6) } ?: "null")
        }
        val tS = ScorpioTable.lookup(from, to, ScorpioMode.SIGN)!!; val rS = MoonInScorpio.signRoots(from - 3 * 86_400_000L, to + 3 * 86_400_000L).filter { it.endMs > from && it.startMs < to }
        check("table SIGN matches root finding within 60 s", tS.size == rS.size && tS.zip(rS).all { (p, q) -> Math.abs(p.startMs - q.startMs) < 60_000 && Math.abs(p.endMs - q.endMs) < 60_000 })
        println("SaadRulesTest: ${n - fails}/$n passed"); if (fails > 0) { println("SaadRulesTest: FAIL"); System.exit(1) } else println("SaadRulesTest: PASS")
    }
}
