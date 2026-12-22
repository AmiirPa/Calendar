import ir.nojum.calendar.cal.*
import java.io.File
import java.time.ZoneId

/** JVM test main for Module B (cal). Run: test/cal/run_tests.sh */
var pass = 0; var fail = 0
fun check(name: String, ok: Boolean, info: String = "") {
    if (ok) pass++ else { fail++; println("FAIL: $name $info") }
}
fun g(y: Int, m: Int, d: Int) = CalMath.gregorianToJdn(y, m, d)
fun gs(jdn: Int) = GregorianDate.fromJdn(jdn).toString()
val R = System.getenv("NJ_ROOT") ?: "/workspace/work/nj"
val T = "$R/tools/cal"

fun main() {
    val t0 = System.currentTimeMillis()
    // ---------------- 1. Jalali ----------------
    println("== Jalali")
    val off = Regex("\"(\\d+)\": \\[\"(\\**)\", (\\d+), (\\d+)\\]").findAll(File("$T/official_nowruz_1206_1498.json").readText()).toList()
    check("official table rows", off.size == 293, "${off.size}")
    var tbl = 0; var astro = 0
    for (m in off) {
        val y = m.groupValues[1].toInt(); val jdn = g(m.groupValues[3].toInt(), 3, m.groupValues[4].toInt())
        if (Jalali.nowruzJdn(y) == jdn) tbl++ else println("  table mismatch $y")
        if (Jalali.astronomicalNowruz(y) == jdn) astro++ else println("  astronomical mismatch $y")
        check("leap mark $y", (m.groupValues[2].isNotEmpty()) == Jalali.isLeap(y))
    }
    println("  official Nowruz 1206–1498: embedded=$tbl/293 astronomical-rule=$astro/293")
    check("embedded==official", tbl == 293); check("astro==official", astro == 293)
    check("1403 leap", Jalali.isLeap(1403)); check("1404 common", !Jalali.isLeap(1404))
    check("1407 common", !Jalali.isLeap(1407)); check("1408 leap", Jalali.isLeap(1408))
    check("1405-08-22 = 2026-11-13", JalaliDate(1405, 8, 22).jdn == g(2026, 11, 13))
    check("1403-01-01 = 2024-03-20", Jalali.nowruzJdn(1403) == g(2024, 3, 20))
    check("1404-01-01 = 2025-03-21", Jalali.nowruzJdn(1404) == g(2025, 3, 21))
    check("1405-01-01 = 2026-03-21", Jalali.nowruzJdn(1405) == g(2026, 3, 21))
    check("1406-01-01 = 2027-03-21", Jalali.nowruzJdn(1406) == g(2027, 3, 21))
    check("1357-11-22 = 1979-02-11", JalaliDate(1357, 11, 22).jdn == g(1979, 2, 11))
    check("weekday 1405-08-22 Friday", JalaliDate(1405, 8, 22).weekday == 6)
    // round trip every day 1200..1600
    var rt = 0; var days = 0
    for (jdn in Jalali.nowruzJdn(1200) until Jalali.nowruzJdn(1601)) { days++; val j = Jalali.fromJdn(jdn); if (j.jdn == jdn && Jalali.isValid(j.year, j.month, j.day)) rt++ }
    check("round trip 1200–1600", rt == days, "$rt/$days"); println("  round-trip days 1200–1600: $rt/$days")
    val leapsOut = (1200..1205).filter { Jalali.isLeap(it) } + (1499..1600).filter { Jalali.isLeap(it) }
    println("  astronomical leap years 1200–1205 & 1499–1600: $leapsOut")
    println("  borderline (|equinox − true noon| < 10 min) 1200–1600: " +
        (1200..1600).map { it to Jalali.equinoxNoonMarginMinutes(it) }.filter { Math.abs(it.second) < 10 }.joinToString { "%d(%+.1f′)".format(it.first, it.second) })
    for (y in intArrayOf(1403, 1404, 1405)) {
        val jd = SolarCalc.seasonJdUT(y + 621, 0)
        println("  tahvil $y: " + java.time.Instant.ofEpochMilli(CalMath.jdToMillis(jd)).atZone(ZoneId.of("Asia/Tehran")).toLocalDateTime())
    }
    // official: 1403 06:36:26, 1404 12:31:30, 1405 18:15:59 IRST (calendar.ut.ac.ir)
    run {
        val refs = listOf(Triple(1403, "2024-03-20T06:36:26", 0), Triple(1404, "2025-03-20T12:31:30", 0), Triple(1405, "2026-03-20T18:15:59", 0))
        for ((y, s, _) in refs) {
            val ref = java.time.LocalDateTime.parse(s).atZone(ZoneId.of("Asia/Tehran")).toInstant().toEpochMilli()
            val d = (CalMath.jdToMillis(SolarCalc.seasonJdUT(y + 621, 0)) - ref) / 1000.0
            println("  equinox $y error vs official: %+.0f s".format(d)); check("equinox $y < 90 s", Math.abs(d) < 90)
        }
    }

    // ---------------- 2. Hijri ----------------
    println("== Hijri")
    check("tabular epoch 1/1/1 = JDN 1948440", Hijri.tabularToJdn(1, 1, 1) == 1948440)
    var tabRt = 0
    for (jdn in 2400000 until 2500000 step 7) { val t = Hijri.tabularFromJdn(jdn); if (Hijri.tabularToJdn(t[0], t[1], t[2]) == jdn) tabRt++ }
    check("tabular round trip", tabRt == (2500000 - 2400000 + 6) / 7, "$tabRt")
    check("UQ 1446-01-01 = 2024-07-07", Hijri.toJdn(1446, 1, 1, HijriMode.UMM_AL_QURA) == g(2024, 7, 7))
    check("UQ 1447-01-01 = 2025-06-26", Hijri.toJdn(1447, 1, 1, HijriMode.UMM_AL_QURA) == g(2025, 6, 26))
    check("UQ 1318-01-01 = 1900-04-30", Hijri.toJdn(1318, 1, 1, HijriMode.UMM_AL_QURA) == g(1900, 4, 30))
    check("UQ 1500-12-30 → 2077-11-16", Hijri.toJdn(1500, 12, 30, HijriMode.UMM_AL_QURA) == g(2077, 11, 16))
    check("Iran 1405-08-22 = 3 Jumada II 1448", Hijri.fromJdn(g(2026, 11, 13)).let { it.year == 1448 && it.month == 6 && it.day == 3 })
    // full day-by-day check against time.ir 1405 calendar (day_list hijri day per day)
    run {
        val js = File("$T/timeir_1405.json").readText()
        val dl = Regex("\"index_in_base1\": (\\d+), \"index_in_base2\": (\\d+), \"index_in_base3\": (\\d+), \"enabled\": true").findAll(js).toList()
        var ok = 0; var n = 0
        val months = Regex("\"month\": (\\d+), \"day\": 1, \"base1\"").findAll(js).map { it.groupValues[1].toInt() }.toList()
        // walk the 12 month blocks in order
        var jm = 0; var lastDay = 0
        for (m in dl) {
            val jd = m.groupValues[1].toInt(); val hd = m.groupValues[3].toInt()
            if (jd < lastDay) jm++
            lastDay = jd
            val month = jm + 1
            if (month > 12) break
            n++
            if (Hijri.fromJdn(Jalali.toJdn(1405, month, jd)).day == hd) ok++ else println("  hijri day mismatch 1405/$month/$jd timeir=$hd ours=${Hijri.fromJdn(Jalali.toJdn(1405, month, jd))}")
        }
        println("  time.ir 1405 day-by-day Hijri day: $ok/$n (months parsed: ${months.size})")
        check("time.ir 1405 hijri days", ok == n && n == 365, "$ok/$n")
    }
    // prediction quality vs official table
    run {
        val rows = Regex("\\[(\\d+), (\\d+), (\\d+), (\\d)\\]").findAll(File("$T/iran_hijri_table.json").readText()).map { it.groupValues.drop(1).map(String::toInt) }.toList()
        var ok = 0; var n = 0; val miss = ArrayList<String>()
        for (i in 1 until rows.size) { val p = rows[i - 1]; val r = rows[i]; if (r[3] != 0) continue
            n++; val pred = if (Hijri.crescentSeenEveningOf(p[2] + 28)) p[2] + 29 else p[2] + 30
            if (pred == r[2]) ok++ else miss.add("${r[0]}/${r[1]}(${pred - r[2]})") }
        println("  crescent predictor vs official month starts 1442/09–1449/10: $ok/$n  misses: $miss")
        check("predictor >= 90%", ok * 100 >= 90 * n)
    }
    // official 1406 calendar (calendar.ut.ac.ir, «تقویم رسمی سال ۱۴۰۶»): 1448/11 … 1449/10, parsed from its day-by-day pages
    run {
        val js = File("$T/iran_hijri_starts_1406.json").readText()
        val st = Regex("\"hijri\": \"(\\d+)-(\\d+)\",[^}]*?\"gregorian\": \"(\\d+)-(\\d+)-(\\d+)\",\\s*\"jdn\": (\\d+)").findAll(js).map { it.groupValues.drop(1).map(String::toInt) }.toList()
        check("1406 starts parsed", st.size == 12, "${st.size}")
        for (r in st) {
            check("1406 jdn=gregorian ${r[0]}/${r[1]}", g(r[2], r[3], r[4]) == r[5])
            check("Iran ${r[0]}/${r[1]} starts ${r[2]}-${r[3]}-${r[4]}", Hijri.monthStart(r[0], r[1], HijriMode.IRAN) == r[5], gs(Hijri.monthStart(r[0], r[1], HijriMode.IRAN)))
            check("Iran ${r[0]}/${r[1]} official", Hijri.isIranMonthOfficial(r[0], r[1]))
        }
        for (k in 1 until st.size) check("1406 month length ${st[k - 1][0]}/${st[k - 1][1]}", st[k][5] - st[k - 1][5] in 29..30)
        check("1406-01-01 = 12 Shawwal 1448", Hijri.fromJdn(Jalali.toJdn(1406, 1, 1), HijriMode.IRAN).toString() == "1448/10/12")
        check("1406-12-29 = 22 Shawwal 1449", Hijri.fromJdn(Jalali.toJdn(1406, 12, 29), HijriMode.IRAN).toString() == "1449/10/22")
        check("Ashura 1449 = 1406-03-25", Hijri.toJdn(1449, 1, 10, HijriMode.IRAN) == Jalali.toJdn(1406, 3, 25))
        check("Eid al-Fitr 1449 = 1406-12-08 = 2028-02-27", Hijri.toJdn(1449, 10, 1, HijriMode.IRAN) == g(2028, 2, 27))
        check("1449/11 is predicted", !Hijri.isIranMonthOfficial(1449, 11))
    }
    println("  official Iranian month starts 1445–1449:")
    for (y in 1445..1449) println("   $y: " + (1..12).joinToString(" ") { m -> "${m}:" + gs(Hijri.monthStart(y, m, HijriMode.IRAN)).substring(5) + (if (Hijri.isIranMonthOfficial(y, m)) "" else "*") })
    println("   (* = predicted)")
    println("  next predicted (Iran) 1449/11 … 1450/12: " + (11..24).joinToString(" ") { k -> val y = 1449 + (k - 1) / 12; val m = (k - 1) % 12 + 1; "$y/$m=" + gs(Hijri.monthStart(y, m, HijriMode.IRAN)) })
    Hijri.userAdjustDays = 1
    check("user adjust +1", Hijri.fromJdn(g(2026, 11, 13)).day == 2)
    Hijri.userAdjustDays = 0
    // crescent sample: evening 2024-04-09 Tehran (Shawwal 1445; Iran Eid 10 Apr 2024)
    println("  crescent Tehran 2024-04-08: ${MoonCalc.crescent(g(2024, 4, 8), 35.6892, 51.389)}")
    println("  crescent Tehran 2024-04-09: ${MoonCalc.crescent(g(2024, 4, 9), 35.6892, 51.389)}")
    check("2024-04-09 crescent visible (Odeh A/B)", MoonCalc.crescent(g(2024, 4, 9), 35.6892, 51.389)!!.odeh.let { it == MoonCalc.Zone.A || it == MoonCalc.Zone.B })
    run {
        val jde = 2448724.5; val p = MoonCalc.position(jde - CalMath.deltaT(1992.28) / 86400)
        println("  Meeus 47.a moon: Δλ=%.1f″ Δβ=%.1f″ ΔΔ=%.1f km".format((p.lambda - 133.162655) * 3600, (p.beta + 3.229126) * 3600, p.distKm - 368409.7))
        check("moon λ < 30″", Math.abs(p.lambda - 133.162655) * 3600 < 30)
        val nm = MoonCalc.newMoonNear(g(2024, 4, 8).toDouble())
        val ref = java.time.Instant.parse("2024-04-08T18:21:00Z").toEpochMilli()
        println("  new moon 2024-04-08 error vs 18:21 UTC: %+.1f min".format((CalMath.jdToMillis(nm) - ref) / 60000.0))
        check("new moon < 3 min", Math.abs(CalMath.jdToMillis(nm) - ref) < 180000)
    }

    // ---------------- 3. Events ----------------
    println("== Events")
    val all = Events.load()
    println("  events.json entries: ${all.size} by type " + all.groupingBy { it.type }.eachCount() + " holidays-defs " + all.count { it.holiday })
    check("events >= 500", all.size >= 500)
    val ev = Events.forJdn(g(2026, 11, 13))
    println("  1405/08/22: " + ev.joinToString(" | "))
    check("Fatima martyrdom holiday on 1405/08/22", ev.any { it.holiday && it.title.contains("فاطمه") })
    val hol = Events.holidaysOfYear(1405)
    // time.ir official holiday days in 1405 (is_holiday, not weekend)
    val js = File("$T/timeir_1405.json").readText()
    // time.ir: enabled day cells flagged is_holiday, walked month by month
    val timeirHol = HashSet<String>()
    run { var jm = 0; var last = 0
        for (m in Regex("\"index_in_base1\": (\\d+), \"index_in_base2\": \\d+, \"index_in_base3\": \\d+, \"enabled\": true, \"is_holiday\": (true|false)").findAll(js)) {
            val d = m.groupValues[1].toInt(); if (d < last) jm++; last = d
            if (m.groupValues[2] == "true") timeirHol.add("${jm + 1}/$d") } }
    val ourHol = hol.map { "${it.first.month}/${it.first.day}" }.toSet()
    println("  official holiday days in 1405: ours=${ourHol.size}, time.ir=${timeirHol.size}, identical sets=${ourHol == timeirHol}")
    hol.forEach { (d, o) -> println("    ${CalText.format(d, "EEEE d MMMM")}: " + o.joinToString("، ") { it.title }) }
    check("1405 holiday days == time.ir", ourHol == timeirHol, "${ourHol - timeirHol} / ${timeirHol - ourHol}")
    println("  astronomical 1405/01/01..: " + (Jalali.nowruzJdn(1405) - 1..Jalali.nowruzJdn(1405) + 1).flatMap { Events.astronomical(it) }.joinToString { "${it.title} @ " + java.time.Instant.ofEpochMilli(it.instantMillis!!).atZone(ZoneId.of("Asia/Tehran")).toLocalDateTime() })

    // ---------------- 4. Prayer times ----------------
    println("== Prayer times vs official (Institute of Geophysics, Univ. of Tehran) 1405")
    val city = mapOf("Tehran" to doubleArrayOf(35.6961, 51.4231), "Mashhad" to doubleArrayOf(36.2972, 59.6067), "Tabriz" to doubleArrayOf(38.0800, 46.2919),
        "Zahedan" to doubleArrayOf(29.4963, 60.8629), "BandarAbbas" to doubleArrayOf(27.1832, 56.2666), "Sari" to doubleArrayOf(36.5633, 53.0601))
    val keys = listOf(PrayerTime.FAJR, PrayerTime.SUNRISE, PrayerTime.DHUHR, PrayerTime.SUNSET, PrayerTime.MAGHRIB, PrayerTime.MIDNIGHT)
    val rows = File("$R/test/cal/official_prayer_1405.txt").readLines().filter { it.isNotBlank() && !it.startsWith("#") }
    val hist = IntArray(3); var cells = 0; val outliers = ArrayList<String>()
    val table = StringBuilder("| city | date | Fajr | Sunrise | Dhuhr | Sunset | Maghrib | Midnight |\n|---|---|---|---|---|---|---|---|\n")
    for (l in rows) {
        val p = l.split(Regex("\\s+")); val c = city[p[0]]!!
        val jdn = Jalali.toJdn(1405, p[1].toInt(), p[2].toInt())
        val d = PrayerCalc.compute(jdn, c[0], c[1])
        table.append("| ${p[0]} | 1405/${p[1]}/${p[2]} |")
        for ((i, k) in keys.withIndex()) {
            val (h, mi) = p[3 + i].split(":").map(String::toInt)
            val diff = d.minutes[k]!! - (h * 60 + mi)
            cells++
            when { diff == 0 -> hist[0]++; Math.abs(diff) == 1 -> hist[1]++; else -> { hist[2]++; outliers.add("${p[0]} ${p[1]}/${p[2]} ${k.titleEn} official ${p[3 + i]} ours ${d.hm(k, Lang.EN)}") } }
            table.append(" ${p[3 + i]}/${d.hm(k, Lang.EN)}${if (diff != 0) " (%+d)".format(diff) else ""} |")
        }
        table.append("\n")
    }
    println(table)
    println("  cells=$cells exact=${hist[0]} ±1=${hist[1]} >1=${hist[2]}  outliers: $outliers")
    File("$R/test/cal/prayer_verification.md").writeText(table.toString() + "\ncells=$cells exact=${hist[0]} ±1min=${hist[1]} >1min=${hist[2]}\noutliers: $outliers\n")
    check("prayer ≤1 min except transcription outliers", hist[2] <= 2)
    // today in Tehran per time.ir homepage (fetched 1405/08/22): 05:10 06:38 11:49 16:59 17:17 23:05
    val today = PrayerCalc.compute(g(2026, 11, 13), 35.6961, 51.4231)
    println("  Tehran 1405/08/22 ours: $today   (time.ir: Fajr 05:10 Sunrise 06:38 Dhuhr 11:49 Sunset 16:59 Maghrib 17:17 Midnight 23:05)")
    val mwl = PrayerCalc.compute(g(2026, 11, 13), 35.6961, 51.4231, s = PrayerSettings(method = PrayerMethod.MWL, asr = AsrRule.HANAFI))
    println("  Tehran MWL+Hanafi: $mwl")
    val oslo = PrayerCalc.compute(g(2026, 6, 21), 59.91, 10.75, zone = ZoneId.of("Europe/Oslo"))
    println("  Oslo 21 Jun (high-lat ANGLE_BASED): $oslo")
    check("Oslo fajr defined", oslo.minutes[PrayerTime.FAJR] != null)

    // ---------------- 5. Qibla ----------------
    println("== Qibla")
    for ((n, c) in city) println("  $n: bearing %.2f°  distance %.1f km".format(Qibla.bearing(c[0], c[1]), Qibla.distanceKm(c[0], c[1])))
    check("Tehran qibla ≈ 218.7°", Math.abs(Qibla.bearing(35.6961, 51.4231) - 218.7) < 0.5)
    println("  sun over Kaaba 2026: " + Qibla.sunOverKaabaJdUT(2026).joinToString { java.time.Instant.ofEpochMilli(CalMath.jdToMillis(it)).toString() })

    // ---------------- 6. Text & utils ----------------
    println("== Text")
    val jd = JalaliDate(1405, 8, 22)
    println("  " + CalText.format(jd) + " | " + CalText.format(jd.toHijri()) + " | " + CalText.format(jd.toGregorian(), lang = Lang.EN) + " | " + CalText.format(jd.toHijri(), "EEEE d MMMM yyyy", Lang.AR))
    check("format fa", CalText.format(jd) == "جمعه ۲۲ آبان ۱۴۰۵", CalText.format(jd))
    check("digits", CalText.toLatinDigits("۱۴۰۵/٠٨") == "1405/08")
    val age = DateDiff.age(JalaliDate(1380, 1, 1), jd)
    println("  age 1380/01/01 → 1405/08/22: ${age.years}y ${age.months}m ${age.days}d, total ${age.totalDays} d, next birthday in ${age.daysToNextBirthday} d")
    check("age y", age.years == 25 && age.months == 7 && age.days == 21, "${age.years} ${age.months} ${age.days}")
    check("days between", DateDiff.daysBetween(JalaliDate(1405, 1, 1), JalaliDate(1406, 1, 1)) == 365)

    // ---------------- 7. Month grid ----------------
    println("== Month grid Aban 1405")
    val t1 = System.currentTimeMillis()
    val mg = CalendarData.monthGrid(1405, 8, todayJdn = g(2026, 11, 13))
    println("  ${mg.titleFa} | ${mg.gregorianSpanFa} | ${mg.hijriSpanFa} | red days ${mg.holidaysCount} | built in ${System.currentTimeMillis() - t1} ms")
    println("  " + CalText.WEEKDAYS_FA_SHORT.joinToString("    "))
    for (w in mg.weeks) println("  " + w.joinToString(" ") { c -> (if (!c.inMonth) "  ." else "%3d".format(c.jalali.day)) + (if (c.isRed) "*" else " ") + "/%02d".format(c.hijri.day) })
    check("grid starts Saturday", mg.weeks[0][0].weekday == 0)
    check("today flagged", mg.days.single { it.isToday }.jalali.day == 22)
    val t2 = System.currentTimeMillis()
    val yg = CalendarData.yearGrids(1406)
    println("  yearGrids(1406) built in ${System.currentTimeMillis() - t2} ms (includes crescent predictions)")
    check("year grids", yg.size == 12)

    println("\nRESULT pass=$pass fail=$fail  (${System.currentTimeMillis() - t0} ms)")
    if (fail > 0) System.exit(1)
}
