import ir.nojum.calendar.ikh.*
import java.time.*

var fails = 0; var passes = 0
fun check(name: String, ok: Boolean, info: String = "") { if (ok) passes++ else fails++; println((if (ok) "PASS " else "FAIL ") + name + (if (info.isNotEmpty()) "  [$info]" else "")) }
val TEH: ZoneId = ZoneId.of("Asia/Tehran")
fun t(y: Int, mo: Int, d: Int, h: Int, mi: Int, s: Int = 0) = ZonedDateTime.of(y, mo, d, h, mi, s, 0, TEH).toInstant().toEpochMilli()
fun hm(ms: Long) = Instant.ofEpochMilli(ms).atZone(TEH).toLocalTime().toString().take(5)

fun main() {
    // ---------- 1. Planetary hours vs published table ----------
    // Reference: old.dailytime.ir (روزانه، ساعات سعد و نحس کواکب تهران) for Friday 22 Aban 1405 = 13 Nov 2026:
    // sunrise 06:38, sunset 16:59; day-hour starts ♀06:38 ☿07:29 ☽08:21 ♄09:13 ♃10:05 ♂10:56 ☉11:48 ♀12:40 ☿13:32 ☽14:23 ♄15:15 ♃16:07
    // Sunrise/sunset to the second from timeanddate-style calculation are unknown; we feed the minute values (+30 s) and allow ±1 min.
    val day = SunDay(t(2026, 11, 13, 6, 38, 30), t(2026, 11, 13, 16, 59, 30), t(2026, 11, 14, 6, 39, 30), DayOfWeek.FRIDAY)
    val hrs = PlanetaryHours.hours(day)
    val refStart = listOf("06:38", "07:29", "08:21", "09:13", "10:05", "10:56", "11:48", "12:40", "13:32", "14:23", "15:15", "16:07")
    val refPl = listOf(Body.VENUS, Body.MERCURY, Body.MOON, Body.SATURN, Body.JUPITER, Body.MARS, Body.SUN, Body.VENUS, Body.MERCURY, Body.MOON, Body.SATURN, Body.JUPITER)
    var maxErr = 0.0
    for (i in 0 until 12) {
        val ref = LocalTime.parse(refStart[i]); val got = Instant.ofEpochMilli(hrs[i].start).atZone(TEH).toLocalTime()
        val err = Math.abs(Duration.between(ref, got).seconds / 60.0 - 0.0)
        maxErr = maxOf(maxErr, err)
        check("hour ${i + 1} planet ${refPl[i]}", hrs[i].planet == refPl[i], "${hrs[i].planet}")
        check("hour ${i + 1} start ${refStart[i]}", err <= 1.0, "got ${got.toString().take(8)} err ${"%.2f".format(err)} min")
    }
    println("max start error vs dailytime table: ${"%.2f".format(maxErr)} min")
    check("night hour 13 = Mars (Friday night)", hrs[12].planet == Body.MARS)
    check("24 hours contiguous", (1 until 24).all { hrs[it].start == hrs[it - 1].end } && hrs[23].end == day.nextSunrise)
    // weekday continuity: hour 25 (= next day's first) must equal next day's ruler
    for (d in DayOfWeek.values()) {
        val h = PlanetaryHours.hours(SunDay(0, 43_200_000, 86_400_000, d))
        val next = PlanetaryHours.CHALDEAN[(PlanetaryHours.CHALDEAN.indexOf(h[23].planet) + 1) % 7]
        check("continuity $d→${d.plus(1)}", next == PlanetaryHours.dayRuler(d.plus(1)))
    }
    val at = PlanetaryHours.at(t(2026, 11, 13, 12, 19), day)!!
    check("12:19 is Sun hour (dailytime 'now' = ساعت ۷ · خورشید)", at.planet == Body.SUN && at.index == 7)
    check("qualities convention", hrs.first { it.planet == Body.SATURN }.qualityFa == "نحس اکبر" && hrs.first { it.planet == Body.JUPITER }.qualityFa == "سعد اکبر"
            && hrs.first { it.planet == Body.MARS }.qualityFa == "نحس اصغر" && hrs.first { it.planet == Body.VENUS }.qualityFa == "سعد اصغر")
    println("Night hours: " + hrs.drop(12).joinToString(" ") { "${it.symbol}${hm(it.start)}" })

    // ---------- 2. Day quality ----------
    // 13 Nov 2026 = 3 Jumada II 1448 (dailytime) = 22 Aban 1405, Friday
    val di = DayInput(3, 6, 29, 8, 22, 11, 13, DayOfWeek.FRIDAY, moonInScorpio = false)
    val v = DayQuality.verdict(di)
    check("lunar day 3 is نحس", v.lunar.quality == Quality.NAHS)
    check("Persian day 22 = باد", v.persian?.name == "باد")
    check("Aban variant for باد = وسط", v.persian?.monthVariant == Quality.VASAT)
    println("Verdict: ${v.quality.fa} score=${v.score}\n${v.summary}")
    for (d in 1..30) { val l = DayQuality.lunarDay(d); if (d in listOf(3, 5, 13, 16, 21, 24, 25)) check("lunar $d nahs", l.quality == Quality.NAHS) }
    check("Askari nahs 10 Safar", DayQuality.isAskariNahs(2, 10))
    check("Askari nahs 22 Muharram", DayQuality.isAskariNahs(1, 22))
    check("Roman nahs Oct 10 & 20", DayQuality.isRomanNahs(10, 10) && DayQuality.isRomanNahs(10, 20) && !DayQuality.isRomanNahs(10, 11))
    check("last Wednesday", DayQuality.isLastWednesday(DayInput(27, 1, 30, 1, 1, 1, 1, DayOfWeek.WEDNESDAY)))

    // ---------- 3. Moon ikhtiyarat ----------
    // 13 Nov 2026 ~12:00 Tehran: Moon in Capricorn (dailytime) ~ 3 days after new moon (9 Nov 2026). Sun ~ 231°.
    val moon = MoonState(moonLon = 278.0, sunLon = 231.0, hijriDay = 3, hijriMonthLength = 29)
    val rep = MoonIkh.describe(moon)
    check("moon sign Capricorn", rep.sign.sign == 9)
    check("mansion index 22 or 23", moon.mansion in 21..23, "${moon.mansion} ${rep.mansion.nameFa}")
    println("Moon report: ${rep.sign.name} | منزل ${rep.mansion.nameFa} (${rep.mansion.quality.fa}) | ${rep.phase} | warnings=${rep.warnings.size}")
    val scorp = MoonState(225.0, 100.0)
    check("Scorpio flagged", MoonIkh.describe(scorp).warnings.any { it.contains("عقرب") })
    check("taht al-shoa flagged", MoonState(105.0, 100.0).underSunBeams && MoonState(105.0, 100.0).combust)
    val mi = MomentInput(t(2026, 11, 13, 10, 30), di, day, null, moon)
    val sMar = Ikhtiyarat.score(Activity.MARRIAGE, mi)
    println("Marriage @13Nov 10:30: ${sMar.score} ${sMar.verdict.fa}"); sMar.reasons.forEach { println("   ${"%+.1f".format(it.delta)} ${it.text}") }
    check("marriage on nahs lunar day 3 scores low", sMar.score < 50)
    val miS = MomentInput(t(2026, 11, 13, 10, 30), di, day, null, MoonState(225.0, 200.0, 17, 30))
    check("Scorpio moon kills travel", Ikhtiyarat.score(Activity.TRAVEL, miS).score <= 35)
    // scan 30 days with a synthetic provider (lunar day advances 1/day, moon 13.2°/day, sun ~1°/day)
    val start = t(2026, 11, 13, 0, 0)
    val wins = Ikhtiyarat.scan(Activity.MARRIAGE, start, start + 30L * 86_400_000, 60, 70, 5) { ms ->
        val dd = ((ms - start) / 86_400_000).toInt()
        val ld = LocalDate.of(2026, 11, 13).plusDays(dd.toLong())
        val hd = ((3 - 1 + dd) % 29) + 1
        val sr = t(ld.year, ld.monthValue, ld.dayOfMonth, 6, 38); val ss = t(ld.year, ld.monthValue, ld.dayOfMonth, 16, 59)
        if (ms < sr || ms >= ss) null else MomentInput(ms, DayInput(hd, 6, 29, 8, ((22 + dd - 1) % 30) + 1, ld.monthValue, ld.dayOfMonth, ld.dayOfWeek),
            SunDay(sr, ss, sr + 86_400_000, ld.dayOfWeek), null,
            MoonState(Zodiac.norm(278.0 + 13.18 * (ms - t(2026, 11, 13, 12, 0)) / 86_400_000.0), Zodiac.norm(231.0 + 1.01 * (ms - t(2026, 11, 13, 12, 0)) / 86_400_000.0), hd, 29))
    }
    check("scan found windows", wins.isNotEmpty(), "${wins.size}")
    wins.forEach { w -> println("  window ${Instant.ofEpochMilli(w.start).atZone(TEH).toLocalDateTime()} – ${hm(w.end)} best=${w.bestScore} avg=${w.avgScore}") }

    // ---------- 4. Natal ----------
    val chart = NatalChart(mapOf(Body.SUN to 15.5, Body.MOON to 128.0, Body.MERCURY to 2.0, Body.VENUS to 48.0, Body.MARS to 280.0,
        Body.JUPITER to 95.0, Body.SATURN to 200.0, Body.URANUS to 330.0, Body.NEPTUNE to 300.0, Body.PLUTO to 245.0), asc = 160.0, mc = 70.0)
    val rpt = Natal.interpret(chart, ForecastInput(mapOf(Body.JUPITER to 128.5, Body.SATURN to 16.0, Body.MARS to 160.5, Body.URANUS to 60.0, Body.NEPTUNE to 2.0, Body.PLUTO to 304.0, Body.SUN to 231.0),
        mapOf(Body.MOON to 210.0, Body.SUN to 42.0), "آبان ۱۴۰۵"))
    val txt = rpt.fullText()
    check("natal report has 9 sections", rpt.sections.size == 9, "${rpt.sections.size}")
    check("natal report long", txt.length > 6000, "${txt.length} chars")
    check("Sun exalted in Aries detected", txt.contains("خورشید در شرف"))
    check("Saturn-Sun opposition found", rpt.aspects.any { (it.a == "SUN" && it.b == "SATURN") && it.kind == AspectKind.OPP })
    check("no Arabic yeh/kaf in output", !txt.contains('ي') && !txt.contains('ك'))
    println(txt.take(2500)); println("…")
    println(rpt.sections.last().paragraphs.joinToString("\n"))
    val other = NatalChart(mapOf(Body.SUN to 130.0, Body.MOON to 20.0, Body.VENUS to 278.0, Body.MARS to 50.0, Body.MERCURY to 140.0, Body.JUPITER to 300.0, Body.SATURN to 330.0), asc = 15.0)
    val syn = Natal.synastry(chart, other, "علی", "سارا")
    println(syn.fullText().take(1500))
    check("synastry score range", syn.score in 0..100)

    // ---------- 5. Horoscope ----------
    // transits ~13 Nov 2026 (signs per dailytime): Moon Cap, Mercury Sco, Venus Lib, Mars Leo, Jupiter Leo, Saturn Aries
    val tr = mapOf(Body.SUN to 231.0, Body.MOON to 278.0, Body.MERCURY to 235.0, Body.VENUS to 200.0, Body.MARS to 140.0, Body.JUPITER to 125.0, Body.SATURN to 2.0, Body.URANUS to 60.0, Body.NEPTUNE to 3.0, Body.PLUTO to 304.0)
    for (s in listOf(0, 7)) {
        val h = HoroscopeGen.generate(HoroscopeInput(s, HoroscopePeriod.DAILY, tr, dateLabel = "جمعه ۲۲ آبان ۱۴۰۵")); println(h.fullText())
        check("daily horoscope ${Zodiac.SIGNS[s]}", h.paragraphs.size >= 3)
    }
    val wk = HoroscopeGen.generate(HoroscopeInput(4, HoroscopePeriod.WEEKLY, tr, (0..6).map { "روز ${it + 1}" to Zodiac.norm(278.0 + 13.2 * it) }))
    println(wk.fullText()); check("weekly", wk.paragraphs.size >= 4)
    val mo = HoroscopeGen.generate(HoroscopeInput(9, HoroscopePeriod.MONTHLY, tr, lunations = listOf("ماه نو" to 247.0, "بدر" to 62.0), retrograde = setOf(Body.MERCURY)))
    println(mo.fullText()); check("monthly", mo.paragraphs.size >= 6)
    // determinism
    check("deterministic", HoroscopeGen.generate(HoroscopeInput(0, HoroscopePeriod.DAILY, tr)) == HoroscopeGen.generate(HoroscopeInput(0, HoroscopePeriod.DAILY, tr)))

    // ---------- 6. Abjad ----------
    check("محمد = 92", Abjad.kabir("محمد") == 92)
    check("علی = 110", Abjad.kabir("علی") == 110)
    check("زهرا = 213", Abjad.kabir("زهرا") == 213)
    check("فاطمه = 135", Abjad.kabir("فاطمه") == 135)
    check("عدل مظفر = 1324 (ماده تاریخ مشروطه)", Abjad.kabir("عدل مظفر") == 1324)
    check("diacritics ignored: مُحَمَّد = 92", Abjad.kabir("مُحَمَّد") == 92)
    check("هوشنگ without Persian letters = 361", Abjad.compute("هوشنگ", false).kabir == 361)
    check("ژاله without Persian letters = 36", Abjad.compute("ژاله", false).kabir == 36)
    val b1 = Abjad.burj("زهرا", "فاطمه"); check("زهرا/فاطمه 348 → rem 0 → حوت", b1.total == 348 && b1.signName == "حوت")
    val cp = Abjad.compatibility("محمد", "مریم", "فاطمه", "بتول"); check("مثال ۹۵۵ mod 5 = 0", cp.mod5 == 0, "${cp.mod5}")
    println("Compat: ${cp.rA}-${cp.rB}: ${cp.nineText} | ${cp.mod5Text}")
    val nr = Abjad.nameReading("علی"); println("علی: ${nr.abjad.kabir} صغیر=${nr.abjad.saghir} وسیط=${nr.abjad.wasit} اکبر=${nr.abjad.akbar} معنی=${nr.meaning} ${nr.number}")
    check("علی = 110", nr.abjad.kabir == 110)
    println("tafsir: " + Abjad.tafsir("علی"))

    // ---------- 7. Hafez ----------
    check("Hafez 495 ghazals", Hafez.count == 495)
    val g1 = Hafez.ghazal(1); check("ghazal 1 first line", g1.firstLine.contains("ساقی"))
    check("all have tabir", (1..495).all { Hafez.ghazal(it).tabir.isNotEmpty() })
    val f = Hafez.fal(java.util.Random(7)); println("Fal #${f.number}: ${f.firstLine}\nتعبیر: ${f.tabir}")
    check("search 'شیرازی'", Hafez.search("ترک شیرازی").contains(3))

    println("\n==== $passes passed, $fails failed ====")
    if (fails > 0) System.exit(1)
}
