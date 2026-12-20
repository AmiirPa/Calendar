package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.cal.*
import ir.nojum.calendar.gfx.ui.*

/** prayer: prayer times for the chosen place with method selection, month table, qibla link. */
object PrayerPage : FPage() {
    var dayOff = 0
    private var app: NojumApp? = null
    private val SHORT = mapOf(PrayerMethod.TEHRAN to "ژئوفیزیک تهران", PrayerMethod.JAFARI to "لوا، قم", PrayerMethod.MWL to "رابطة العالم", PrayerMethod.ISNA to "ISNA",
        PrayerMethod.EGYPT to "مصر", PrayerMethod.MAKKAH to "ام‌القری", PrayerMethod.KARACHI to "کراچی")

    private var methodIdx: Int get() = app?.s?.kv?.int("prayer.method", 0) ?: 0; set(v) { app?.s?.kv?.put("prayer.method", v) }
    private var hanafi: Boolean get() = app?.s?.kv?.bool("prayer.hanafi", false) ?: false; set(v) { app?.s?.kv?.put("prayer.hanafi", v) }

    fun settings() = PrayerSettings(PrayerMethod.values()[methodIdx.coerceIn(0, PrayerMethod.values().size - 1)], if (hanafi) AsrRule.HANAFI else AsrRule.STANDARD)

    override fun onOpen(app: NojumApp) { this.app = app; PlaceStore.init(app.s) }

    override fun content(app: NojumApp): List<Node> {
        this.app = app
        val c = PlaceStore.current; val z = FT.zone(); val s = settings()
        val jdn = FT.todayJdn() + dayOff
        val day = PrayerCalc.compute(jdn, c.lat, c.lon, c.elev, z, s)
        val out = ArrayList<Node>()
        out += FW.stepper(FT.jLong(jdn), "به افق ${c.name}", { dayOff--; refresh() }, { dayOff++; refresh() })
        // v12.0.4 view modes: «کارت‌ها» (3-column tiles + countdown) · «فهرست» (one row per time with how long ago / how long left)
        val view = app.s.kv.int("prayer.view", 0).coerceIn(0, 1)
        out += SelChips(listOf("کارت‌ها", "فهرست"), view) { app.s.kv.put("prayer.view", it); refresh() }
        out += if (view == 0) timesCard(day, jdn) else timesList(day)
        out += FW.card(FW.title("روش محاسبه", s.method.titleFa),
            SelChips(PrayerMethod.values().map { SHORT[it] ?: it.titleFa }, methodIdx) { methodIdx = it; refresh() },
            SelChips(listOf("عصر: شافعی، جعفری", "عصر: حنفی"), if (hanafi) 1 else 0, Theme.accent2) { hanafi = it == 1; refresh() },
            FW.note("زاویه‌ها: صبح ${FT.num(s.method.fajrAngle, 1)}°" + (if (!s.method.ishaAngle.isNaN()) " · عشاء ${FT.num(s.method.ishaAngle, 1)}°" else "") +
                (if (!s.method.maghribAngle.isNaN()) " · مغرب ${FT.num(s.method.maghribAngle, 1)}°" else " · مغرب = غروب"), 1))
        out += monthTable(jdn)
        out += FW.pills(listOf("قبله‌نما" to { Feat.openFeature(app, "qibla") }, "تغییر مکان" to { Feat.openFeature(app, "places") }, "امروز" to { dayOff = 0; refresh() }))
        out += FW.attribution("روش پیش‌فرض با جدول‌های رسمی مؤسسه ژئوفیزیک دانشگاه تهران هم‌خوان است (گردکردن به دقیقه).")
        return out
    }

    private fun timesList(day: PrayerDay): Node {
        val order = listOf(PrayerTime.IMSAK, PrayerTime.FAJR, PrayerTime.SUNRISE, PrayerTime.DHUHR, PrayerTime.ASR, PrayerTime.SUNSET, PrayerTime.MAGHRIB, PrayerTime.ISHA, PrayerTime.MIDNIGHT)
        val now = Feat.now; val next = if (dayOff == 0) order.firstOrNull { (day.epochMillis[it] ?: Long.MIN_VALUE) > now } else null
        fun rel(ms: Long?): String { if (ms == null || dayOff != 0) return ""; val m = ((ms - now) / 60_000L).toInt()
            return when { m > 0 -> "${if (m >= 60) "${Fa.d(m / 60)} ساعت و " else ""}${Fa.d(m % 60)} دقیقه دیگر"; m == 0 -> "اکنون"; else -> "گذشته" } }
        return FW.card(order.map { p -> val mm = day.minutes[p]; val hot = p == next
            Custom(46f) { g, w, h ->
                if (hot) g.rrect(0f, 3f, w, h - 6f, 12f, C.a(Theme.accent, .16f))
                val t = if (mm == null) "—" else Fa.time((mm / 60) % 24, mm % 60)
                g.text(p.titleFa, w - 12f, h / 2, 14f, if (hot) Theme.accent else Theme.TEXT, 1, 2)
                g.text(t, 12f, h / 2, 16f, if (hot) Theme.accent else Theme.TEXT, -1, 2)
                val r = rel(day.epochMillis[p]); if (r.isNotEmpty()) { val tw = g.textWidth(t, 16f, 2); val nw = g.textWidth(p.titleFa, 14f, 2)
                    g.textFit(r, 12f + tw + 14f, h / 2, w - tw - nw - 52f, 11.5f, if (hot) Theme.accent else Theme.TEXT3, -1, 0, .8f) } } as Node }, gap = 0f)
    }

    private fun timesCard(day: PrayerDay, jdn: Int): Node {
        val order = listOf(PrayerTime.IMSAK, PrayerTime.FAJR, PrayerTime.SUNRISE, PrayerTime.DHUHR, PrayerTime.ASR, PrayerTime.SUNSET, PrayerTime.MAGHRIB, PrayerTime.ISHA, PrayerTime.MIDNIGHT)
        val now = Feat.now
        val next = order.firstOrNull { (day.epochMillis[it] ?: Long.MIN_VALUE) > now }
        return GlassCard(Custom(330f) { g, w, h ->
            val z = FT.zone()
            if (next != null && dayOff == 0) {
                val t = day.epochMillis[next]!!
                g.radial(w / 2, 34f, 140f, intArrayOf(C.a(Theme.accent, .25f), C.a(Theme.accent, 0f)))
                g.text("تا ${next.titleFa}", w / 2, 14f, 13f, Theme.TEXT2, 0, 1)
                val sec = (t - now) / 1000
                // v12.0.4: seconds only when «نمایش ثانیه › درون برنامه» is on (otherwise HH:MM, rounded up to the minute)
                val cd = if (DateFmt.sec) "${Fa.two((sec / 3600).toInt())}:${Fa.two((sec % 3600 / 60).toInt())}:${Fa.two((sec % 60).toInt())}" else { val mnt = (sec + 59) / 60; "${Fa.two((mnt / 60).toInt())}:${Fa.two((mnt % 60).toInt())}" }
                g.glowText(cd, w / 2, 46f, 30f, Theme.accent, C.a(Theme.accent, .6f), 12f, 0, 2)
                Ui.ambient()
            } else {
                g.text(if (dayOff == 0) "همه‌ی اوقات امروز گذشته است" else FT.jLong(jdn), w / 2, 30f, 15f, Theme.TEXT2, 0, 1)
            }
            val cols = 3; val cw = (w - 16f) / cols; val ch = 74f; val top = 78f
            for ((i, p) in order.withIndex()) {
                val x = w - (i % cols + 1) * cw - (i % cols) * 8f; val y = top + (i / cols) * (ch + 10f)
                val hot = p == next && dayOff == 0
                val main = p == PrayerTime.FAJR || p == PrayerTime.DHUHR || p == PrayerTime.MAGHRIB
                if (hot) { g.shadowRRect(x, y, cw, ch, 16f, 14f, C.a(Theme.accent, .5f)); g.gradRRect(x, y, cw, ch, 16f, x, y, x + cw, y + ch, intArrayOf(C.a(Theme.accent, .30f), C.a(Theme.accent2, .12f))) }
                else g.rrect(x, y, cw, ch, 16f, if (main) 0x16FFFFFF else 0x0CFFFFFF)
                g.strokeRRect(x + .5f, y + .5f, cw - 1, ch - 1, 16f, 1f, if (hot) C.a(Theme.accent, .8f) else Theme.HAIRLINE)
                g.text(p.titleFa, x + cw / 2, y + 24f, 12f, if (hot) Theme.TEXT else Theme.TEXT2, 0, 1)
                val mm = day.minutes[p]
                g.text(if (mm == null) "—" else Fa.time((mm / 60) % 24, mm % 60), x + cw / 2, y + 51f, 20f, if (hot) Theme.accent else if (main) Theme.TEXT else Theme.TEXT2, 0, 2)
            }
        }, pad = 14f, glow = Theme.accent)
    }

    private fun monthTable(jdn: Int): Node {
        val c = PlaceStore.current; val z = FT.zone(); val j = Jalali.fromJdn(jdn); val today = FT.todayJdn()
        val rows = CalendarData.monthPrayerTable(j.year, j.month, c.lat, c.lon, c.elev, z, settings())
        val cols = listOf(PrayerTime.FAJR, PrayerTime.SUNRISE, PrayerTime.DHUHR, PrayerTime.ASR, PrayerTime.MAGHRIB, PrayerTime.MIDNIGHT)
        val heads = listOf("صبح", "طلوع", "ظهر", "عصر", "مغرب", "نیمه‌شب")
        val rh = 27f
        return FW.card(FW.title("جدول ماه ${Fa.months[j.month - 1]} ${Fa.d(j.year)}", "به افق ${c.name}"), Custom(rh * (rows.size + 1) + 4f) { g, w, _ ->
            val dw = 50f; val cw = (w - dw) / cols.size
            g.rrect(0f, 0f, w, rh, 10f, C.a(Theme.accent, .14f))
            g.text("روز", w - dw / 2, rh / 2, 11f, Theme.accent, 0, 1)
            for ((k, hd) in heads.withIndex()) g.text(hd, w - dw - (k + .5f) * cw, rh / 2, 11f, Theme.accent, 0, 1)
            for ((i, d) in rows.withIndex()) {
                val y = (i + 1) * rh + 2f; val isT = d.jdn == today; val isSel = d.jdn == jdn; val fri = CalMath.weekdaySat0(d.jdn) == 6
                if (isT) g.rrect(0f, y, w, rh, 9f, C.a(Theme.accent, .22f)) else if (isSel) g.rrect(0f, y, w, rh, 9f, 0x14FFFFFF) else if (i % 2 == 1) g.rect(0f, y, w, rh, 0x07FFFFFF)
                g.text("${Fa.d(i + 1)} ${Fa.weekdays[CalMath.weekdaySat0(d.jdn)].take(1)}", w - dw / 2, y + rh / 2, 11.5f, if (fri) Theme.RED else Theme.TEXT2, 0, if (isT) 2 else 0)
                for ((k, p) in cols.withIndex()) {
                    val mm = d.minutes[p]
                    g.text(if (mm == null) "—" else Fa.time((mm / 60) % 24, mm % 60), w - dw - (k + .5f) * cw, y + rh / 2, 12f, if (isT) Theme.TEXT else Theme.TEXT2, 0, if (isT) 1 else 0)
                }
            }
        }, gap = 6f)
    }
}
