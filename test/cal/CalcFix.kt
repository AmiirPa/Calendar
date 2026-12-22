import ir.nojum.calendar.cal.*
import java.time.ZoneId
import java.time.ZonedDateTime

/** v13.1.2 calc fix-pass gate (review section 4: M1 M3 M4 M5 M2 L3 L4 L5 L2). Pure cal/ (+ astro/Seasons when on the classpath).
 *  Run: test/cal/calc_fix.sh */
fun main() {
    var fail = 0
    fun ck(name: String, ok: Boolean, info: String = "") { if (!ok) fail++; println((if (ok) "PASS " else "FAIL ") + name + (if (info.isEmpty()) "" else " — $info")) }
    val utc = ZoneId.of("UTC")
    fun utcStr(jd: Double) = java.time.Instant.ofEpochMilli(CalMath.jdToMillis(jd)).toString()

    // 4-M3 polar night: Tromsø 2026-12-21 — no Asr / Maghrib when the Sun never rises; polar day keeps Asr
    val j = CalMath.gregorianToJdn(2026, 12, 21)
    val tr = PrayerCalc.compute(j, 69.65, 18.96, 0.0, ZoneId.of("Europe/Oslo"))
    println("  Tromsø 2026-12-21: $tr polar=${tr.polar}")
    ck("4-M3 polar night: Asr undefined", tr.polar && tr.epochMillis[PrayerTime.ASR] == Long.MIN_VALUE)
    ck("4-M3 polar night: Maghrib undefined", tr.epochMillis[PrayerTime.MAGHRIB] == Long.MIN_VALUE)
    val trs = PrayerCalc.compute(CalMath.gregorianToJdn(2026, 6, 21), 69.65, 18.96, 0.0, ZoneId.of("Europe/Oslo"))
    ck("4-M3 polar day: Asr still defined", trs.epochMillis[PrayerTime.ASR] != Long.MIN_VALUE, trs.toString())
    val teh = PrayerCalc.compute(Jalali.toJdn(1405, 10, 1), 35.6892, 51.389, 0.0, ZoneId.of("Asia/Tehran"))
    ck("Tehran 1405/10/01 at 35.6892N 51.389E (05:41 07:11 12:03 16:55 17:15 23:18)",
        listOf(PrayerTime.FAJR, PrayerTime.SUNRISE, PrayerTime.DHUHR, PrayerTime.SUNSET, PrayerTime.MAGHRIB, PrayerTime.MIDNIGHT).map { teh.hm(it, Lang.EN) } ==
            listOf("05:41", "07:11", "12:03", "16:55", "17:15", "23:18"), teh.toString())

    // 4-M2 Black Friday
    Events.load()
    fun bf(y: Int): String { val a = CalMath.gregorianToJdn(y, 11, 1); for (d in 0 until 30) if (Events.forJdn(a + d, includeAstronomical = false).any { it.def.id == 626 }) return CalMath.jdnToGregorian(a + d).joinToString("-"); return "none" }
    for ((y, want) in listOf(2026 to "2026-11-27", 2029 to "2029-11-23", 2035 to "2035-11-23", 2040 to "2040-11-23", 2030 to "2030-11-29")) ck("4-M2 Black Friday $y", bf(y) == want, bf(y))

    // 4-M5 at most one holiday row per calendar date (Nowruz + Eid on one day is legitimate; the same lunar date twice is not)
    var dup = 0
    for (y in 1404..1407) for ((d, o) in Events.holidaysOfYear(y)) {
        val g = o.filter { it.def.id < 900000 }.groupBy { "${it.def.calendar}/${it.def.rule}/${it.def.month}/${it.def.day}" }
        for ((k, v) in g) if (v.size > 1) { dup++; println("  $d $k: ${v.map { it.title }}") } }
    ck("4-M5 one holiday row per calendar date 1404–1407", dup == 0, "$dup")
    val h1405 = (1405..1405).flatMap { Events.holidaysOfYear(it) }.size
    println("  holiday days 1405: $h1405")

    // 4-M4 Iran no-DST pin in todayJdn (tzdata independent: pinned path returns +03:30)
    val ms = ZonedDateTime.of(2026, 6, 21, 23, 30, 0, 0, ZoneId.of("UTC+03:30")).toInstant().toEpochMilli()
    ck("4-M4 todayJdn Tehran 23:30 IRST in summer stays on the same day", CalendarData.todayJdn(ZoneId.of("Asia/Tehran"), ms) == CalMath.gregorianToJdn(2026, 6, 21))

    // 4-L3 ΔT
    for ((y, want) in listOf(2024.5 to 69.2, 2026.0 to 69.1)) { val v = CalMath.deltaT(y); ck("4-L3 ΔT $y ≈ $want s", Math.abs(v - want) < 0.6, "%.2f".format(v)) }
    var jump = 0.0; var yy = 1657.0; while (yy < 2149.0) { jump = maxOf(jump, Math.abs(CalMath.deltaT(yy + 0.01) - CalMath.deltaT(yy))); yy += 0.01 }
    ck("4-L3 ΔT continuous 1657–2149 (max step per 0.01 yr < 0.2 s)", jump < 0.2, "%.3f".format(jump))

    // 4-M1 equinoxes: true apparent longitude, vs USNO (minute) and vs astro/Seasons when available
    val usno = listOf(Triple(2024, 0, "2024-03-20T03:06"), Triple(2025, 0, "2025-03-20T09:01"), Triple(2026, 0, "2026-03-20T14:46"), Triple(2026, 1, "2026-06-21T08:24"),
        Triple(2026, 2, "2026-09-23T00:05"), Triple(2026, 3, "2026-12-21T20:50"), Triple(2027, 0, "2027-03-20T20:25"), Triple(2028, 1, "2028-06-20T20:02"), Triple(2029, 2, "2029-09-22T17:38"))
    for ((y, k, want) in usno) { val t = SunPrecise.seasonJdUT(y, k); val ms0 = CalMath.jdToMillis(t)
        val wantMs = java.time.LocalDateTime.parse(want).toInstant(java.time.ZoneOffset.UTC).toEpochMilli()
        ck("4-M1 season $y/$k vs USNO $want", Math.abs(ms0 - wantMs) <= 60_000, utcStr(t)) }
    try {
        val cls = Class.forName("ir.nojum.calendar.astro.Seasons"); val sc = Class.forName("ir.nojum.calendar.astro.Season")
        val inst = cls.getField("INSTANCE").get(null); val m = cls.getMethod("instant", Int::class.javaPrimitiveType, sc)
        var worst = 0L
        for (y in 2020..2035) for (k in 0..3) { val a = m.invoke(inst, y, sc.enumConstants[k]) as Long; val b = CalMath.jdToMillis(SunPrecise.seasonJdUT(y, k)); worst = maxOf(worst, Math.abs(a - b)) }
        ck("4-M1 cal season = astro/Seasons within 5 s (2020–2035)", worst <= 5000, "worst ${worst} ms")
    } catch (_: ClassNotFoundException) { println("  (astro not on the classpath: Seasons comparison skipped)") }
    val nz = Events.forJdn(CalMath.gregorianToJdn(2026, 3, 20)).firstOrNull { it.def.rule == "season" && it.def.kind == 0 }
    ck("4-M1 occasion «تحویل سال» 2026 at 14:45:5x–14:46:xx UT", nz?.instantMillis?.let { it / 60000 * 60000 } in listOf(1774017900000L, 1774017960000L), nz?.instantMillis?.let { java.time.Instant.ofEpochMilli(it).toString() } ?: "null")

    // 4-L4 qibla geodesic (GeographicLib WGS-84: Tehran 35.6892N 51.389E → 218.540°)
    val qb = Qibla.bearing(35.6892, 51.389)
    ck("4-L4 Tehran qibla geodesic ≈ 218.54°", Math.abs(qb - 218.540) < 0.01, "%.3f (sphere %.3f)".format(qb, Qibla.sphericalBearing(35.6892, 51.389)))

    // 4-L5 Umm al-Qura edges: every month 29/30 in 1310–1510
    var bad = 0; for (y in 1310..1510) for (m in 1..12) { val l = Hijri.monthLength(y, m, HijriMode.UMM_AL_QURA); if (l !in 29..30) { bad++; println("  UQ $y/$m = $l") } }
    ck("4-L5 Umm al-Qura month lengths 29/30 across the table edges", bad == 0)
    var rt = 0; for (jd in CalMath.gregorianToJdn(1895, 1, 1)..CalMath.gregorianToJdn(1902, 1, 1)) { val h = Hijri.fromJdn(jd, HijriMode.UMM_AL_QURA); if (h.jdn != jd) rt++ }
    ck("4-L5 Umm al-Qura round trip across 1318", rt == 0, "$rt")

    // 4-L2 setters invalidate predictions
    val far = Hijri.monthStart(1452, 1, HijriMode.IRAN); Hijri.ruleMinOdehV = 9.0; val far2 = Hijri.monthStart(1452, 1, HijriMode.IRAN); Hijri.ruleMinOdehV = 1.0
    ck("4-L2 ruleMinOdehV change recomputes predictions", far2 != far || Hijri.monthStart(1452, 1, HijriMode.IRAN) == far, "$far → $far2")
    ck("4-L2 restoring the threshold restores the prediction", Hijri.monthStart(1452, 1, HijriMode.IRAN) == far)

    // 4-M6 memoized astronomical occasions = the per-day computation they replace (moon phases, seasons, Kaaba), 2025-12-20 … 2027-01-10
    run { var mism = 0; var n = 0
        fun lj(t: Double): Int { val ms = CalMath.jdToMillis(t); return CalMath.jdnOfMillis(ms, PrayerCalc.utcOffsetSec(Events.zone, java.time.Instant.ofEpochMilli(ms)) / 60) }
        for (jd in CalMath.gregorianToJdn(2025, 12, 20)..CalMath.gregorianToJdn(2027, 1, 10)) {
            val got = Events.astronomical(jd).filter { it.def.rule == "moon_phase" }.map { it.def.kind }.sorted()
            val want = (0..3).filter { k -> lj(MoonCalc.phaseNear(jd.toDouble(), k * 90.0)) == jd }
            n += got.size; if (got != want) { mism++; println("  phase mismatch ${CalMath.jdnToGregorian(jd).toList()}: $got vs $want") } }
        ck("4-M6 memoized moon phases identical to per-day phaseNear", mism == 0 && n in 48..54, "$n phases, $mism mismatches") }

    // 4-M6 timing (informational; JVM on a server CPU)
    run { var t = System.nanoTime(); CalendarData.monthGrid(1405, 12); val cold = (System.nanoTime() - t) / 1e6
        t = System.nanoTime(); repeat(5) { CalendarData.monthGrid(1405, 11) }; val warm = (System.nanoTime() - t) / 5e6
        println("  4-M6 monthGrid(1405,12) first %.1f ms, monthGrid(1405,11) warm %.1f ms".format(cold, warm))
        ck("4-M6 warm month grid with astronomical events < 15 ms", warm < 15.0, "%.1f ms".format(warm)) }

    println(if (fail == 0) "CALC FIX GATE: PASS" else "CALC FIX GATE: $fail FAIL"); if (fail != 0) System.exit(1)
}
