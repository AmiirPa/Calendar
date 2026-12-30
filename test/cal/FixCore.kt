import ir.nojum.calendar.cal.*
import ir.nojum.calendar.core.AppTime
import ir.nojum.calendar.core.IranZone
import ir.nojum.calendar.core.Lzma
import java.time.ZoneId

/** fix-core regressions (H1, H3, M1, M7, L1, L2, L3, L6). Run: test/cal/fix_core.sh */
fun main() {
    var fail = 0
    fun eq(name: String, a: Any?, b: Any?) { val ok = a == b; if (!ok) fail++; println((if (ok) "PASS " else "FAIL ") + "$name: $a" + if (ok) "" else " (want $b)") }
    fun g(y: Int, m: Int, d: Int) = CalMath.gregorianToJdn(y, m, d)
    // H1: official 1406 calendar
    eq("1 Dhu al-Qa'dah 1448", Hijri.monthStart(1448, 11, HijriMode.IRAN), g(2027, 4, 8))
    eq("Eid al-Adha 1448 (10/12) = 2027-05-17", Hijri.toJdn(1448, 12, 10, HijriMode.IRAN), g(2027, 5, 17))
    eq("Ashura 1449 (10/1) = 2027-06-15", Hijri.toJdn(1449, 1, 10, HijriMode.IRAN), g(2027, 6, 15))
    eq("1 Shawwal 1449 = 2028-02-27", Hijri.monthStart(1449, 10, HijriMode.IRAN), g(2028, 2, 27))
    eq("1449/10 official", Hijri.iranMonthSource(1449, 10), Hijri.IranSource.OFFICIAL_CALENDAR)
    eq("1449/11 predicted", Hijri.iranMonthSource(1449, 11), Hijri.IranSource.PREDICTED)
    // L3: an announced start is not shifted again by the user's correction
    Hijri.setMonthStart(1449, 11, g(2028, 3, 28)); Hijri.userAdjustDays = 1
    eq("announced start not shifted by ±", Hijri.monthStart(1449, 11, HijriMode.IRAN), g(2028, 3, 28))
    eq("table month shifted by ±", Hijri.monthStart(1449, 10, HijriMode.IRAN), g(2028, 2, 28))
    Hijri.userAdjustDays = 0; Hijri.clearOverrides()
    // L2: Umm al-Qura edges
    eq("UQ 1500/12 length 29/30", Hijri.monthLength(1500, 12, HijriMode.UMM_AL_QURA) in 29..30, true)
    eq("UQ 1317/12 length 29/30", Hijri.monthLength(1317, 12, HijriMode.UMM_AL_QURA) in 29..30, true)
    // M1: Ashura 1447 (Iran 2025-07-06; Umm al-Qura 2025-07-05) — the red day stays on the Iranian date in every mode
    for (m in HijriMode.values()) eq("Ashura 1447 holiday in $m", Events.isOfficialHoliday(g(2025, 7, 6), m), true)
    eq("UQ mode: Iran 8 Muharram (UQ Tasua) 2025-07-04 not red", Events.forJdn(g(2025, 7, 4), HijriMode.UMM_AL_QURA, false).any { it.holiday }, false)
    // H3: Iran pinned to +03:30 after 2022-09-22 whatever the device rules
    val jul2027 = java.time.ZonedDateTime.of(2027, 7, 1, 12, 0, 0, 0, java.time.ZoneOffset.UTC).toInstant()
    eq("Tehran offset 2027-07-01", AppTime.offsetSec(ZoneId.of("Asia/Tehran"), jul2027), 12600)
    eq("Iran alias offset", AppTime.offsetSec("Iran", jul2027.toEpochMilli()), 12600)
    eq("Tehran DST 2021-07-01 kept (+04:30)", AppTime.offsetSec(ZoneId.of("Asia/Tehran"), java.time.Instant.parse("2021-07-01T12:00:00Z")), 16200)
    // 2027-06-30 20:15Z = 23:45 IRST → still 30 Jun locally (a stale +04:30 tzdata would say 1 Jul 00:45)
    eq("IranZone day at 23:45 IRST", IranZone.localJdn(java.time.Instant.parse("2027-06-30T20:15:00Z").toEpochMilli()), g(2027, 6, 30))
    eq("unknown zone id → UTC", AppTime.offsetSec("Nowhere/Nothing", 0L), 0)
    eq("localToUtcMillis 09:00 IRST", AppTime.localToUtcMillis(g(2027, 7, 1), 9 * 3600L, ZoneId.of("Asia/Tehran")), java.time.Instant.parse("2027-07-01T05:30:00Z").toEpochMilli())
    // L1: no negative days
    val a = DateDiff.age(JalaliDate(1380, 6, 31), JalaliDate(1405, 1, 1))
    eq("age 1380/06/31 → 1405/01/01", listOf(a.years, a.months, a.days), listOf(24, 6, 1))
    // L6: locale-independent strings
    val old = java.util.Locale.getDefault(); java.util.Locale.setDefault(java.util.Locale.forLanguageTag("fa-IR"))
    eq("JalaliDate.toString on fa", JalaliDate(1405, 9, 30).toString(), "1405/09/30")
    eq("HijriDate.toString on fa", HijriDate(1448, 7, 1).toString(), "1448/07/01")
    java.util.Locale.setDefault(old)
    // M7: truncated LZMA fails with IOException
    val packed = java.io.File(System.getProperty("nj.assets") ?: "assets", "v12/tzdb.bin.lzma").readBytes()
    val r = try { Lzma.decode(packed.copyOf(packed.size - 64)); "decoded" } catch (e: java.io.IOException) { "IOException" } catch (e: Throwable) { e.javaClass.simpleName }
    eq("truncated lzma", r, "IOException")
    eq("full lzma decodes", Lzma.decode(packed).size.toLong(), Lzma.size(packed))
    println(if (fail == 0) "ALL PASS" else "$fail FAILED"); if (fail != 0) System.exit(1)
}
