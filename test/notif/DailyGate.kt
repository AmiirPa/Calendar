package ir.nojum.calendar.test.notif

import ir.nojum.calendar.cal.*
import ir.nojum.calendar.gfx.data.*
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.test.f.AwtG2
import java.awt.image.BufferedImage

/**
 * 13.2.3 daily notification + occasion presentation gate (owner report on 11 Dey 1405, v13.2.2):
 *  A. holiday / Friday red: the standard notification model and the picture model are «red» on every Friday and official holiday of
 *     Dey–Esfand 1405 and on no other day; the error ink is ≥ 4.5:1 on every reference shade (light and dark); no «تعطیل» word in
 *     the title / dates line; the big day number is present.
 *  B. text: no «•»/«·» beside a digit, no nested / parenthetical repetition, no address, no English enum in any notification line.
 *  C. «نیمه‌شب شرعی»: the label is used, and fits its cell (12 sp) in the layout chosen at widths 320–480 dp and text sizes 1.0 / 1.3.
 *  D. prayer times: unchanged engine — 1 Jan 2027 at 37.60° N 46.90° E equals the times 13.2.1 showed on the owner's phone
 *     (صبح ۰۶:۰۵، ظهر ۱۲:۲۶، غروب ۱۷:۱۴، مغرب ۱۷:۳۵) and Tehran equals the times 13.2.2 showed (۰۵:۴۴، ۰۷:۱۴، ۱۲:۰۷/۰۸، ۱۷:۰۱/۰۲، ۱۷:۲۱/۲۲، ۱۸:۱۲).
 *  E. Moon sign: the tropical sign (apparent longitude of date) — on 1 Jan 2027 Libra before 13:45 Tehran, Scorpio after; the line
 *     names «برج» and the change time.
 *  F. occasion merge over every day of 1405 and 1406: the owner's two duplicate pairs merge; no day keeps two entries with the same
 *     normalised title; a merge never joins two main-calendar entries with different holiday flags; titles carry no «— روایت دیگر».
 */
object DailyGate {
    var fails = 0; var checks = 0
    fun check(ok: Boolean, m: String) { checks++; if (!ok) { fails++; println("FAIL $m") } }
    val Z = java.time.ZoneId.of("Asia/Tehran")
    fun ms(y: Int, m: Int, d: Int, h: Int = 10, mi: Int = 30) = java.time.ZonedDateTime.of(y, m, d, h, mi, 0, 0, Z).toInstant().toEpochMilli()

    @JvmStatic fun main(a: Array<String>) {
        Real.install(); Real.warmUp(); Notif13.zone = Z
        try { ExtraOccasions.source = { ir.nojum.calendar.gfx.ui.feat9.ExtraOccMain.of(it) } } catch (_: Throwable) {}
        val kv = MemKV(); kv.put("place.lat", 35.6892f); kv.put("place.lon", 51.3890f); kv.put("place.tz", "Asia/Tehran"); val s = Settings(kv)
        val img = BufferedImage(10, 10, BufferedImage.TYPE_INT_ARGB); val g = AwtG2(img, 1f); Measure.g = g
        // ---- A/B/C over Dey–Esfand 1405
        val j0 = Jalali.toJdn(1405, 10, 1); val j1 = Jalali.toJdn(1405, 12, 29)
        var reds = 0
        for (jdn in j0..j1) {
            val gg = CalMath.jdnToGregorian(jdn); val at = ms(gg[0], gg[1], gg[2])
            val t = Providers.today.today(at, s.lat.toDouble(), s.lon.toDouble(), "Asia/Tehran")
            val pts = WLegacy.prayerTimes(s, at).filter { java.time.Instant.ofEpochMilli(it.second).atZone(Z).toLocalDate() == java.time.LocalDate.of(gg[0], gg[1], gg[2]) && it.first.name in setOf("FAJR", "SUNRISE", "DHUHR", "SUNSET", "MAGHRIB", "ISHA", "MIDNIGHT") }
                .map { Triple(NotifV8.SHORT[it.first.name] ?: it.first.titleFa, DateFmt.digits(Notif13.fmtTime(it.second)), it.second) }
            val others = listOf("${Fa.d(t.hijri.d)} ${Fa.hMonths[t.hijri.m - 1]} ${Fa.d(t.hijri.y)}", "${Fa.d(t.gregorian.d)} ${Fa.gMonths[t.gregorian.m - 1]} ${Fa.d(t.gregorian.y)}")
            val title = Fa.weekdays[t.weekday] + " ${Fa.d(t.jalali.d)} ${Fa.months[t.jalali.m - 1]} ${Fa.d(t.jalali.y)}"
            val tag = "1405/${t.jalali.m}/${t.jalali.d}"
            val wantRed = t.weekday == 6 || t.isHolidayToday
            for (k in listOf(1f, 1.3f)) {
                val m = StdNotif.compose(kv, t, pts, 0, 0, title, others, "", true, k)
                check(m.red == wantRed, "$tag std red=${m.red} want $wantRed")
                check(m.day.isNotEmpty(), "$tag std day number missing")
                check(!m.title.contains("تعطیل") && !m.sub.contains("تعطیل"), "$tag «تعطیل» word in the date lines")
                for (l in listOf(m.title, m.sub) + m.occHoliday + m.occOther + m.detail + m.prayers.map { it.first + " " + it.second })
                    UiText.problems(l).let { check(it.isEmpty(), "$tag line «$l»: $it") }
                // C: the chosen rows give every label (12 sp) its width, 320–480 dp content widths (minus the 16 dp paddings)
                val rows = if (m.split) listOf(m.prayers.take(m.row1), m.prayers.drop(m.row1)) else listOf(m.prayers)
                for (wd in listOf(320f, 360f, 411f, 480f)) for (r in rows) if (r.isNotEmpty()) { val cw = (wd - 64f) / r.size
                    // the label TextView takes up to two lines, broken between whole words
                    for (p in r) check(g.textWidth(p.first, 12f * k, 0) <= cw - 6f || (p.first.split(' ').size == 2 && p.first.split(' ').all { g.textWidth(it, 12f * k, 0) <= cw - 6f }),
                        "$tag «${p.first}» does not fit ${cw.toInt()} dp cell at ${wd.toInt()} dp × $k")
                    for (p in r) check(g.textWidth(p.second, 14.5f * k, 1) <= cw - 6f, "$tag time «${p.second}» does not fit ${cw.toInt()} dp at ${wd.toInt()} dp × $k") }
            }
            check(pts.any { it.first == "نیمه‌شب شرعی" }, "$tag midnight label is not «نیمه‌شب شرعی»")
            val pm = Notif13.build(kv, t, pts, at); check(pm.holiday == wantRed, "$tag picture model holiday=${pm.holiday} want $wantRed")
            for (l in listOf(pm.title, pm.sub, pm.moon) + pm.occ.map { it.first } + pm.lines.map { it.first }) UiText.problems(l).let { check(it.isEmpty(), "$tag picture «$l»: $it") }
            if (wantRed) reds++
        }
        check(reds >= 12, "only $reds red days in Dey–Esfand 1405")
        for (dark in listOf(false, true)) { val k = NotifInk.of(dark); for (bg in NotifInk.bgs(dark)) check(C.contrast(k.error, bg) >= 4.5, "error ink ${if (dark) "dark" else "light"} contrast ${C.contrast(k.error, bg)}") }
        // ---- D prayer times
        val jd = CalMath.gregorianToJdn(2027, 1, 1)
        val p1 = PrayerCalc.compute(jd, 37.60, 46.90, 0.0, Z, PrayerSettings()).toString()
        for (w in listOf("Fajr=06:05", "Dhuhr=12:26", "Sunset=17:14", "Maghrib=17:35")) check(p1.contains(w), "37.60N 46.90E 2027-01-01: want $w, got $p1")
        val p2 = PrayerCalc.compute(jd, 35.6892, 51.3890, 0.0, Z, PrayerSettings()).toString()
        for (w in listOf(listOf("Fajr=05:44"), listOf("Sunrise=07:14"), listOf("Dhuhr=12:07", "Dhuhr=12:08"), listOf("Sunset=17:01", "Sunset=17:02"), listOf("Maghrib=17:21", "Maghrib=17:22"), listOf("Isha=18:12")))
            check(w.any { p2.contains(it) }, "Tehran 2027-01-01: want ${w.joinToString("/")}, got $p2")
        // ---- E Moon sign
        check(DailyLines.moonSignAt(ms(2027, 1, 1, 13, 30)) == 6, "Moon at 13:30 Tehran should be Libra (tropical)")
        check(DailyLines.moonSignAt(ms(2027, 1, 1, 14, 0)) == 7, "Moon at 14:00 Tehran should be Scorpio (tropical)")
        val ml = DailyLines.moonSigns(java.time.LocalDate.of(2027, 1, 1).atStartOfDay(Z).toInstant().toEpochMilli(), Z)
        check(ml.contains("برج") && ml.contains("۱۳:۴") && ml.contains("کژدم"), "Moon line 1 Jan 2027: «$ml»")
        println("moon 2027-01-01: $ml")
        // ---- F occasion merge over 1405–1406
        val kvs = HashMap<Int, List<ir.nojum.calendar.gfx.data.Occasion>>()
        fun extras(j: Int): List<ir.nojum.calendar.gfx.data.Occasion> { var l = ExtraOccasions.of(j); var n = 0; while (l.isEmpty() && n++ < 60 && j == Jalali.toJdn(1405, 10, 11)) { Thread.sleep(50); l = ExtraOccasions.of(j) }; return l }
        extras(Jalali.toJdn(1405, 10, 11))
        var merged = 0; var days = 0
        for (j in Jalali.toJdn(1405, 1, 1) until Jalali.toJdn(1407, 1, 1)) { days++
            val ev = Tri.events(j); val ex = ExtraOccasions.of(j).filter { !ExtraOccList.isMonthLong(it) }
            val es = OccUi.merge(ev + ex); merged += (ev.size + ex.size) - es.size
            val tag = "occ ${Jalali.fromJdn(j).let { "${it.year}/${it.month}/${it.day}" }}"
            val keys = es.map { OccUi.norm(it.title) }; check(keys.size == keys.toSet().size, "$tag two rows with one title: ${keys.groupBy { it }.filter { it.value.size > 1 }.keys}")
            for (e in es) { val main = e.members.filter { it.kind in 0..3 }; check(main.map { it.holiday }.distinct().size <= 1, "$tag merged main entries with different holiday flags: ${e.members.map { it.title }}")
                check(!e.title.contains("روایت دیگر"), "$tag title keeps «روایت دیگر»: ${e.title}")
                UiText.problems(e.title).let { check(it.isEmpty(), "$tag title «${e.title}»: $it") }
                UiText.problems(OccUi.meta(e)).let { check(it.isEmpty(), "$tag meta «${OccUi.meta(e)}»: $it") } }
            if (j == Jalali.toJdn(1405, 10, 11)) { kvs[j] = ev + ex
                val titles = es.map { it.members.map { m -> m.title } }
                check(titles.any { g -> g.any { "سال نو میلادی" in it } && g.any { "سال جدید میلادی" in it } } || ex.none { "سال جدید میلادی" in it.title }, "11 Dey: new-year entries not merged: $titles")
                check(titles.any { g -> g.count { "کاشف الغطا" in it } >= 2 } || ex.count { "کاشف الغطا" in it.title } < 2, "11 Dey: Kashif al-Ghita entries not merged: $titles") }
        }
        println("occasions: $days days, $merged rows merged")
        // ---- sources never keep an address in their text
        for (o in kvs.values.flatten()) for (src in OccUi.sources(o)) { check(!UiText.URL.containsMatchIn(src.text) && !UiText.URL.containsMatchIn(src.detail), "source text keeps an address: ${src.text}") }
        println("daily gate: $checks checks, $fails failures")
        if (fails > 0) { println("DAILY GATE FAILED"); System.exit(1) } else println("DAILY GATE OK")
    }
}
