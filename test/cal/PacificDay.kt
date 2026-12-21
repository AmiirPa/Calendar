import ir.nojum.calendar.cal.*
import java.time.ZoneId

/** review 4-H1 regression: Dhuhr of 2026-12-21 must fall on 2026-12-21 local in far-Pacific zones (minutes in 0 until 1440),
 *  and Tehran must be unchanged. Run after compiling cal/ (see prayer_gate.sh). */
fun main() {
    val jdn = CalMath.gregorianToJdn(2026, 12, 21); var fail = 0
    val places = listOf(Triple("Kiritimati", 1.87, -157.4) to "Pacific/Kiritimati", Triple("Apia", -13.83, -171.76) to "Pacific/Apia",
        Triple("Nukualofa", -21.14, -175.2) to "Pacific/Tongatapu", Triple("Chatham", -43.95, -176.56) to "Pacific/Chatham",
        Triple("Honolulu", 21.31, -157.86) to "Pacific/Honolulu", Triple("Auckland", -36.85, 174.76) to "Pacific/Auckland",
        Triple("Tehran", 35.6892, 51.389) to "Asia/Tehran")
    for ((p, z) in places) {
        val d = PrayerCalc.compute(jdn, p.second, p.third, 0.0, ZoneId.of(z))
        val m = d.minutes[PrayerTime.DHUHR] ?: -9999
        val ok = m in 0 until 1440
        if (!ok) fail++
        println("${p.first.padEnd(11)} $z dhuhr=${d.hm(PrayerTime.DHUHR, Lang.EN)} minutes=$m ${if (ok) "OK" else "FAIL"}")
    }
    println(if (fail == 0) "PACIFIC PASS" else "PACIFIC FAIL $fail"); if (fail != 0) System.exit(1)
}
