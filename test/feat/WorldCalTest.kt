package ir.nojum.calendar.test.feat

import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.gfx.ui.feat.WorldCal

/** Reference dates for WorldCal (sources noted inline). */
object WorldCalTest {
    var pass = 0; var fail = 0
    fun ck(name: String, ok: Boolean, info: String = "") { if (ok) pass++ else fail++; println((if (ok) "PASS " else "FAIL ") + name + " " + info) }
    fun g(y: Int, m: Int, d: Int) = CalMath.gregorianToJdn(y, m, d)
    @JvmStatic fun main(a: Array<String>) {
        // Julian: Orthodox Christmas 25 Dec Julian = 7 Jan 2026
        ck("julian", WorldCal.julianFromJdn(g(2026, 1, 7)) == WorldCal.YMD(2025, 12, 25))
        // Hebrew (hebcal.com): Rosh Hashana 5787 = 12 Sep 2026; 5785 = 3 Oct 2024; 15 Nisan 5785 = 13 Apr 2025; 25 Kislev 5786 = 15 Dec 2025
        ck("heb RH 5787", WorldCal.hebFromJdn(g(2026, 9, 12)).let { it.y == 5787 && it.m == 7 && it.d == 1 }, "${WorldCal.hebFromJdn(g(2026, 9, 12))}")
        ck("heb RH 5785", WorldCal.hebFromJdn(g(2024, 10, 3)).let { it.y == 5785 && it.m == 7 && it.d == 1 })
        ck("heb Pesach 5785", WorldCal.hebFromJdn(g(2025, 4, 13)).let { it.y == 5785 && it.m == 1 && it.d == 15 }, "${WorldCal.hebFromJdn(g(2025, 4, 13))}")
        ck("heb Hanukkah 5786", WorldCal.hebFromJdn(g(2025, 12, 15)).let { it.m == 9 && it.d == 25 }, "${WorldCal.hebFromJdn(g(2025, 12, 15))}")
        ck("heb Purim 5784 (leap, Adar II 14 = 24 Mar 2024)", WorldCal.hebFromJdn(g(2024, 3, 24)).let { it.m == 13 && it.d == 14 }, "${WorldCal.hebFromJdn(g(2024, 3, 24))}")
        // Ethiopian / Coptic new year 11 Sep 2025 = 1 Meskerem 2018 / 1 Thout 1742
        ck("ethiopian", WorldCal.ethiopian(g(2025, 9, 11)) == WorldCal.YMD(2018, 1, 1), "${WorldCal.ethiopian(g(2025, 9, 11))}")
        ck("coptic", WorldCal.coptic(g(2025, 9, 11)) == WorldCal.YMD(1742, 1, 1), "${WorldCal.coptic(g(2025, 9, 11))}")
        ck("ethiopian xmas 29 Tahsas 2018 = 7 Jan 2026", WorldCal.ethiopian(g(2026, 1, 7)) == WorldCal.YMD(2018, 4, 29), "${WorldCal.ethiopian(g(2026, 1, 7))}")
        // Saka: 1 Chaitra 1948 = 22 Mar 2026; 1 Chaitra 1946 = 21 Mar 2024 (leap)
        ck("saka 1948", WorldCal.saka(g(2026, 3, 22)) == WorldCal.YMD(1948, 1, 1))
        ck("saka 1946 leap", WorldCal.saka(g(2024, 3, 21)) == WorldCal.YMD(1946, 1, 1))
        ck("saka 15 Aug 2026 = 24 Shravana", WorldCal.saka(g(2026, 8, 15)) == WorldCal.YMD(1948, 5, 24), "${WorldCal.saka(g(2026, 8, 15))}")
        // Chinese New Year (HKO): 2024-02-10, 2025-01-29, 2026-02-17; leap 2nd month 2023 starts 2023-03-22
        for ((y, m, d) in listOf(Triple(2024, 2, 10), Triple(2025, 1, 29), Triple(2026, 2, 17), Triple(2033, 1, 31))) {
            val l = WorldCal.lunisolar(g(y, m, d)); ck("CNY $y", l.month == 1 && !l.leap && l.day == 1 && l.cycleYear == y, "$l") }
        val lp = WorldCal.lunisolar(g(2023, 3, 22)); ck("leap month 2023", lp.month == 2 && lp.leap && lp.day == 1, "$lp")
        val mid = WorldCal.lunisolar(g(2025, 10, 6)); ck("mid-autumn 2025 = 8/15", mid.month == 8 && mid.day == 15, "$mid")
        ck("animal 2026 horse", WorldCal.animal(2026) == "اسب")
        // Korean Seollal 2026-02-17
        val k = WorldCal.lunisolar(g(2026, 2, 17), 9.0); ck("seollal 2026", k.month == 1 && k.day == 1, "$k")
        // Bahá'í Naw-Rúz: 20 Mar 2024 (181 BE), 20 Mar 2025 (182 BE)
        ck("nawruz 2024", WorldCal.bahai(g(2024, 3, 20)) == WorldCal.YMD(181, 1, 1), "${WorldCal.bahai(g(2024, 3, 20))}")
        ck("nawruz 2025", WorldCal.bahai(g(2025, 3, 20)) == WorldCal.YMD(182, 1, 1), "${WorldCal.bahai(g(2025, 3, 20))}")
        // Japanese: 1 May 2019 = Reiwa 1, 2026 = Reiwa 8
        ck("reiwa 1", WorldCal.japaneseEra(g(2019, 5, 1)) == ("ریوا (令和)" to 1)); ck("reiwa 8", WorldCal.japaneseEra(g(2026, 6, 1))?.second == 8)
        // Hindu: Diwali (Kartika amavasya, amanta Ashvin 30) 2025-10-21; Holi purnima 2026-03-03 (Phalguna shukla 15)
        val h = WorldCal.hindu(g(2026, 3, 3)); ck("hindu holi 2026 phalguna purnima", h.month == 11 && h.shukla && h.tithi in 14..15, "$h")
        println("WorldCal: $pass passed, $fail failed")
    }
}
