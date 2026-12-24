package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.cal.PrayerCalc
import ir.nojum.calendar.cal.PrayerDay
import ir.nojum.calendar.cal.PrayerTime
import ir.nojum.calendar.gfx.ui.*
import java.time.ZoneId
import kotlin.math.abs

/** prayer2: prayer times of two places side by side, with live countdowns and the minute difference. */
object Prayer2Page : FPage() {
    private var app: NojumApp? = null
    var dayOff = 0
    private fun load(k: String, def: PlaceStore.Cur): PlaceStore.Cur {
        val s = app?.s?.kv?.str(k, "") ?: ""; val p = s.split('|'); if (p.size < 6) return def
        return try { PlaceStore.Cur(0, p[0], p[1], p[2].toDouble(), p[3].toDouble(), p[4].toDouble(), p[5]) } catch (_: Exception) { def }
    }
    private fun save(k: String, c: PlaceStore.Cur) { app?.s?.kv?.put(k, listOf(c.name, c.sub.replace('|', ' '), c.lat, c.lon, c.elev, c.tz).joinToString("|")) }
    // v13.1.5: no built-in second city (was Mashhad) — the user picks it

    override fun onOpen(app: NojumApp) { this.app = app; PlaceStore.init(app.s) }

    override fun content(app: NojumApp): List<Node> {
        this.app = app
        val a = load("p2.a", PlaceStore.current); val b = load("p2.b", PlaceStore.NONE)
        val s = PrayerPage.settings()
        val jdn = FT.todayJdn() + dayOff
        fun day(c: PlaceStore.Cur): Pair<PrayerDay, ZoneId> { val z = try { ZoneId.of(c.tz) } catch (_: Exception) { FT.zone() }; return PrayerCalc.compute(jdn, c.lat, c.lon, c.elev, z, s) to z }
        val (da, za) = day(a); val (db, zb) = day(b)
        val out = ArrayList<Node>()
        out += FW.stepper(FT.jLong(jdn), "اوقات شرعی دو شهر هم‌زمان", { dayOff--; refresh() }, { dayOff++; refresh() })
        out += Row(listOf(
            FW.field("شهر اول", a.name, "pin") { FPick.place(app, "شهر اول") { p -> save("p2.a", PlaceStore.Cur(p.id, p.displayName, p.subtitleFa, p.lat, p.lon, (p.elevation ?: 0).toDouble(), p.tz, p.countryCode)); refresh() } },
            FW.field("شهر دوم", b.name.ifEmpty { "انتخاب کنید" }, "pin", Theme.accent2) { FPick.place(app, "شهر دوم") { p -> save("p2.b", PlaceStore.Cur(p.id, p.displayName, p.subtitleFa, p.lat, p.lon, (p.elevation ?: 0).toDouble(), p.tz, p.countryCode)); refresh() } }), gap = 8f)
        if (a.lat.isNaN() || b.lat.isNaN()) { out += FW.card(FW.title(if (a.lat.isNaN()) "شهر اول را انتخاب کنید" else "شهر دوم را انتخاب کنید", "برای مقایسه‌ی اوقات، هر دو شهر را از بالا انتخاب کنید.")); return out }
        val order = listOf(PrayerTime.IMSAK, PrayerTime.FAJR, PrayerTime.SUNRISE, PrayerTime.DHUHR, PrayerTime.ASR, PrayerTime.SUNSET, PrayerTime.MAGHRIB, PrayerTime.ISHA, PrayerTime.MIDNIGHT)
        out += GlassCard(Custom(84f + order.size * 46f) { g, w, h ->
            val now = Feat.now
            val na = order.firstOrNull { (da.epochMillis[it] ?: 0L) > now }; val nb = order.firstOrNull { (db.epochMillis[it] ?: 0L) > now }
            val c1 = w * .70f; val c2 = w * .42f; val c3 = w * .12f
            fun cd(d: PrayerDay, n: PrayerTime?): String { val t = n?.let { d.epochMillis[it] } ?: return "—"; val sec = (t - now) / 1000; return "${n.titleFa} ${Fa.two((sec / 3600).toInt())}:${Fa.two((sec % 3600 / 60).toInt())}:${Fa.two((sec % 60).toInt())}" }
            g.text(a.name, c1, 14f, 14f, Theme.accent, 0, 2); g.text(b.name, c2, 14f, 14f, Theme.accent2, 0, 2); g.text("اختلاف", c3, 14f, 12f, Theme.TEXT3, 0, 1)
            if (dayOff == 0) { g.text(cd(da, na), c1, 38f, 11f, Theme.TEXT2, 0, 1); g.text(cd(db, nb), c2, 38f, 11f, Theme.TEXT2, 0, 1); Ui.ambient() }
            for ((i, p) in order.withIndex()) {
                val y = 76f + i * 46f
                val ta = da.epochMillis[p]; val tb = db.epochMillis[p]
                if (i % 2 == 0) g.rrect(0f, y - 21f, w, 42f, 12f, 0x0CFFFFFF)
                g.text(p.titleFa, w - 6f, y, 13f, Theme.TEXT, 1, 1)
                val hotA = dayOff == 0 && p == na; val hotB = dayOff == 0 && p == nb
                if (hotA) g.rrect(c1 - 34f, y - 15f, 68f, 30f, 15f, C.a(Theme.accent, .22f))
                if (hotB) g.rrect(c2 - 34f, y - 15f, 68f, 30f, 15f, C.a(Theme.accent2, .22f))
                g.text(ta?.let { FT.hm(it, za) } ?: "—", c1, y, 15f, Theme.TEXT, 0, 2)
                g.text(tb?.let { FT.hm(it, zb) } ?: "—", c2, y, 15f, Theme.TEXT, 0, 2)
                if (ta != null && tb != null) { val dm = ((tb - ta) / 60_000L).toInt()
                    g.text(if (dm == 0) "هم‌زمان" else "${Fa.d(abs(dm))} د ${if (dm > 0) "دیرتر" else "زودتر"}", c3, y, 10.5f, if (dm > 0) Theme.RED else Theme.GREEN, 0, 1) }
            }
        }, pad = 14f, glow = Theme.accent)
        val diffTz = za.rules.getOffset(java.time.Instant.ofEpochMilli(Feat.now)).totalSeconds - zb.rules.getOffset(java.time.Instant.ofEpochMilli(Feat.now)).totalSeconds
        out += FW.note("ساعت هر ستون به وقت محلی همان شهر است" + (if (diffTz != 0) " (اختلاف ساعت رسمی ${FT.num(abs(diffTz) / 3600.0, 1)} ساعت)" else "") + "؛ «اختلاف» فاصله‌ی واقعی دو لحظه است. روش محاسبه همان تنظیم صفحه‌ی اوقات شرعی است: ${s.method.titleFa}.", 1, Theme.TEXT3, 11.5f)
        out += FW.pills(listOf("جابه‌جایی دو شهر" to { save("p2.a", b); save("p2.b", a); refresh() }, "شهر اول = مکان فعلی" to { save("p2.a", PlaceStore.current); refresh() }, "امروز" to { dayOff = 0; refresh() }))
        return out
    }
}
