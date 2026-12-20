package ir.nojum.calendar.test.v121
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.feat.*
import ir.nojum.calendar.gfx.data.Real
import ir.nojum.calendar.cal.*
/** v12.1 #133 evidence: (1) outside a page (no PlaceStore.init) the place is the saved one, not Tehran;
 *  (2) TodayInfo (Classic/notification path) and PrayerPrefs-based rows (Minimal/prayer page) give the same minutes
 *  once Real gets the user's PrayerPrefs + elevation — with non-default user settings. */
fun main() {
    var fail = 0
    fun check(n: String, ok: Boolean, d: String) { println((if (ok) "PASS " else "FAIL ") + n + " — " + d); if (!ok) fail++ }
    val kv = MemKV(); val s = Settings(kv)
    s.placeName = "شیراز"; s.lat = 29.6100f; s.lon = 52.5311f; kv.put("place.tz", "Asia/Tehran"); kv.put("place.elev", 1500f)
    kv.put("prayer.fajrA", 3); kv.put("prayer.ishaA", 2)
    val c = PlaceStore.current
    check("place without init", c.name == "شیراز" && Math.abs(c.lat - 29.61) < 1e-3, "${c.name} ${c.lat},${c.lon} (Tehran would be 35.6892,51.389)")
    val z = java.time.ZoneId.of("Asia/Tehran")
    val ps = PrayerPrefs.settings(kv)
    Real.configure(0, 0, true, true); Real.setPrayer(ps); Real.elevM = kv.float("place.elev", 0f).toDouble()
    val now = 1797634800000L // 2026-12-18 ~02:00 IRST
    val t = Real.today(now, c.lat, c.lon, "Asia/Tehran")
    val jdn = CalMath.jdnOfMillis(now, 210)
    val pd = PrayerCalc.compute(jdn, c.lat, c.lon, c.elev, z, ps)
    val map = mapOf("اذان صبح" to PrayerTime.FAJR, "طلوع آفتاب" to PrayerTime.SUNRISE, "اذان ظهر" to PrayerTime.DHUHR, "غروب آفتاب" to PrayerTime.SUNSET, "اذان مغرب" to PrayerTime.MAGHRIB)
    for (row in t.prayer) { val p = map[row.name] ?: continue; val m = pd.minutes[p] ?: -9
        check("same minute ${p.name}", row.minutesOfDay == m, "TodayInfo ${row.minutesOfDay} vs PrayerPrefs path $m") }
}
