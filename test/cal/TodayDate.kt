import ir.nojum.calendar.cal.*
import java.time.ZoneId
import java.time.ZonedDateTime

/** Wrong-date regression (v13.1.1): 2026-12-21 is 1405/09/30 (Monday) in Asia/Tehran; the day turns at LOCAL midnight of the
 *  app zone; the same instant gives the device zone's own date. Independent reference: jalaali (Borkowski) in Python, and the
 *  official 1405 calendar (30 Azar 1405 = 21 Dec 2026, Yalda). Run: test/cal/today_date.sh */
fun main() {
    var fail = 0
    fun eq(name: String, a: Any, b: Any) { val ok = a == b; if (!ok) fail++; println((if (ok) "PASS " else "FAIL ") + "$name: $a" + if (ok) "" else " (want $b)") }
    fun jal(z: String, y: Int, mo: Int, d: Int, h: Int, mi: Int): String {
        val ms = ZonedDateTime.of(y, mo, d, h, mi, 0, 0, ZoneId.of(z)).toInstant().toEpochMilli()
        val j = Jalali.fromJdn(CalendarData.todayJdn(ZoneId.of(z), ms)); return "${j.year}/${j.month}/${j.day}" }
    eq("Tehran 2026-12-21 03:55", jal("Asia/Tehran", 2026, 12, 21, 3, 55), "1405/9/30")
    eq("Tehran 2026-12-20 23:59", jal("Asia/Tehran", 2026, 12, 20, 23, 59), "1405/9/29")
    eq("Tehran 2026-12-21 00:00", jal("Asia/Tehran", 2026, 12, 21, 0, 0), "1405/9/30")
    eq("Tehran 2026-12-21 23:59", jal("Asia/Tehran", 2026, 12, 21, 23, 59), "1405/9/30")
    eq("Tehran 2026-12-22 00:00", jal("Asia/Tehran", 2026, 12, 22, 0, 0), "1405/10/1")
    // same instant (03:55 Tehran) in other device zones
    val ms = ZonedDateTime.of(2026, 12, 21, 3, 55, 0, 0, ZoneId.of("Asia/Tehran")).toInstant().toEpochMilli()
    for ((z, want) in listOf("UTC" to "1405/9/30", "America/Los_Angeles" to "1405/9/29", "Pacific/Kiritimati" to "1405/9/30", "Europe/Berlin" to "1405/9/30")) {
        val j = Jalali.fromJdn(CalendarData.todayJdn(ZoneId.of(z), ms)); eq("device zone $z", "${j.year}/${j.month}/${j.day}", want) }
    eq("weekday (Sat=0) of 2026-12-21", CalMath.weekdaySat0(CalMath.gregorianToJdn(2026, 12, 21)), 2)   // Monday
    eq("Nowruz 1405", CalMath.jdnToGregorian(Jalali.toJdn(1405, 1, 1)).toList(), listOf(2026, 3, 21))
    eq("Hijri (Iran) 2026-12-21", Hijri.fromJdn(CalMath.gregorianToJdn(2026, 12, 21), HijriMode.IRAN).toString(), "1448/07/11")
    eq("Hijri (Umm al-Qura) 2026-12-21", Hijri.fromJdn(CalMath.gregorianToJdn(2026, 12, 21), HijriMode.UMM_AL_QURA).toString(),
        java.time.chrono.HijrahDate.from(java.time.LocalDate.of(2026, 12, 21)).let { String.format("%04d/%02d/%02d", it.get(java.time.temporal.ChronoField.YEAR), it.get(java.time.temporal.ChronoField.MONTH_OF_YEAR), it.get(java.time.temporal.ChronoField.DAY_OF_MONTH)) })
    // lunar correction (Settings ‹ +1 day › = the lunar DATE one day later): Real.setHijriAdjust(+1) sets userAdjustDays = -1 (month starts a day earlier)
    val j0 = CalMath.gregorianToJdn(2026, 12, 21)
    Hijri.userAdjustDays = -1; Hijri.clearCaches(); eq("lunar correction +1 → later date", Hijri.fromJdn(j0, HijriMode.IRAN).toString(), "1448/07/12")
    Hijri.userAdjustDays = 1; Hijri.clearCaches(); eq("lunar correction -1 → earlier date", Hijri.fromJdn(j0, HijriMode.IRAN).toString(), "1448/07/10")
    Hijri.userAdjustDays = 0; Hijri.clearCaches()
    println(if (fail == 0) "TODAY DATE: PASS" else "TODAY DATE: $fail FAIL"); if (fail != 0) System.exit(1)
}
