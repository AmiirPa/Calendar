package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.astro.*
import ir.nojum.calendar.gfx.ui.*
import java.time.Instant
import java.time.ZoneId
import kotlin.math.*

object Cities {
    class City(val fa: String, val en: String, val tz: String, val lat: Double, val lon: Double)
    val all = listOf(
        City("تهران", "Tehran", "Asia/Tehran", 35.69, 51.39), City("مشهد", "Mashhad", "Asia/Tehran", 36.30, 59.60), City("مکه", "Mecca", "Asia/Riyadh", 21.42, 39.83),
        City("مدینه", "Medina", "Asia/Riyadh", 24.47, 39.61), City("نجف", "Najaf", "Asia/Baghdad", 32.00, 44.33), City("کربلا", "Karbala", "Asia/Baghdad", 32.62, 44.02),
        City("بغداد", "Baghdad", "Asia/Baghdad", 33.31, 44.36), City("استانبول", "Istanbul", "Europe/Istanbul", 41.01, 28.98), City("دبی", "Dubai", "Asia/Dubai", 25.20, 55.27),
        City("دوحه", "Doha", "Asia/Qatar", 25.29, 51.53), City("مسقط", "Muscat", "Asia/Muscat", 23.59, 58.41), City("کابل", "Kabul", "Asia/Kabul", 34.53, 69.17),
        City("هرات", "Herat", "Asia/Kabul", 34.35, 62.20), City("دوشنبه", "Dushanbe", "Asia/Dushanbe", 38.56, 68.77), City("باکو", "Baku", "Asia/Baku", 40.41, 49.87),
        City("ایروان", "Yerevan", "Asia/Yerevan", 40.18, 44.51), City("تفلیس", "Tbilisi", "Asia/Tbilisi", 41.72, 44.79), City("تاشکند", "Tashkent", "Asia/Tashkent", 41.30, 69.24),
        City("آلماتی", "Almaty", "Asia/Almaty", 43.24, 76.89), City("دمشق", "Damascus", "Asia/Damascus", 33.51, 36.29), City("بیروت", "Beirut", "Asia/Beirut", 33.89, 35.50),
        City("قاهره", "Cairo", "Africa/Cairo", 30.04, 31.24), City("لندن", "London", "Europe/London", 51.51, -0.13), City("پاریس", "Paris", "Europe/Paris", 48.86, 2.35),
        City("برلین", "Berlin", "Europe/Berlin", 52.52, 13.40), City("رم", "Rome", "Europe/Rome", 41.90, 12.50), City("مادرید", "Madrid", "Europe/Madrid", 40.42, -3.70),
        City("آمستردام", "Amsterdam", "Europe/Amsterdam", 52.37, 4.90), City("استکهلم", "Stockholm", "Europe/Stockholm", 59.33, 18.07), City("وین", "Vienna", "Europe/Vienna", 48.21, 16.37),
        City("مسکو", "Moscow", "Europe/Moscow", 55.76, 37.62), City("ریکیاویک", "Reykjavik", "Atlantic/Reykjavik", 64.15, -21.94), City("ژوهانسبورگ", "Johannesburg", "Africa/Johannesburg", -26.20, 28.05),
        City("لاگوس", "Lagos", "Africa/Lagos", 6.52, 3.38), City("نایروبی", "Nairobi", "Africa/Nairobi", -1.29, 36.82), City("دهلی نو", "New Delhi", "Asia/Kolkata", 28.61, 77.21),
        City("کراچی", "Karachi", "Asia/Karachi", 24.86, 67.00), City("کاتماندو", "Kathmandu", "Asia/Kathmandu", 27.72, 85.32), City("پکن", "Beijing", "Asia/Shanghai", 39.90, 116.40),
        City("توکیو", "Tokyo", "Asia/Tokyo", 35.68, 139.69), City("سئول", "Seoul", "Asia/Seoul", 37.57, 126.98), City("سنگاپور", "Singapore", "Asia/Singapore", 1.35, 103.82),
        City("جاکارتا", "Jakarta", "Asia/Jakarta", -6.20, 106.85), City("بانکوک", "Bangkok", "Asia/Bangkok", 13.76, 100.50), City("کوالالامپور", "Kuala Lumpur", "Asia/Kuala_Lumpur", 3.14, 101.69),
        City("سیدنی", "Sydney", "Australia/Sydney", -33.87, 151.21), City("ملبورن", "Melbourne", "Australia/Melbourne", -37.81, 144.96), City("پرت", "Perth", "Australia/Perth", -31.95, 115.86),
        City("اوکلند", "Auckland", "Pacific/Auckland", -36.85, 174.76), City("نیویورک", "New York", "America/New_York", 40.71, -74.00), City("واشنگتن", "Washington", "America/New_York", 38.90, -77.04),
        City("تورنتو", "Toronto", "America/Toronto", 43.65, -79.38), City("ونکوور", "Vancouver", "America/Vancouver", 49.28, -123.12), City("لس‌آنجلس", "Los Angeles", "America/Los_Angeles", 34.05, -118.24),
        City("شیکاگو", "Chicago", "America/Chicago", 41.88, -87.63), City("مکزیکوسیتی", "Mexico City", "America/Mexico_City", 19.43, -99.13), City("سائوپائولو", "São Paulo", "America/Sao_Paulo", -23.55, -46.63),
        City("بوئنوس‌آیرس", "Buenos Aires", "America/Argentina/Buenos_Aires", -34.60, -58.38), City("سانتیاگو", "Santiago", "America/Santiago", -33.45, -70.67), City("هونولولو", "Honolulu", "Pacific/Honolulu", 21.31, -157.86),
        City("آنکوریج", "Anchorage", "America/Anchorage", 61.22, -149.90), City("کیپ‌تاون", "Cape Town", "Africa/Johannesburg", -33.92, 18.42), City("ریاض", "Riyadh", "Asia/Riyadh", 24.71, 46.68))

    /** Astronomical season at [lat] for instant [ms] (Persian name), with hemisphere note. */
    fun season(lat: Double, ms: Long): String {
        val y = Instant.ofEpochMilli(ms).atZone(ZoneId.of("UTC")).year
        fun inst(yy: Int, s: Season) = Seasons.instant(yy, s)
        val mar = inst(y, Season.MARCH_EQUINOX); val jun = inst(y, Season.JUNE_SOLSTICE); val sep = inst(y, Season.SEPTEMBER_EQUINOX); val dec = inst(y, Season.DECEMBER_SOLSTICE)
        val n = when { ms < mar -> 3; ms < jun -> 0; ms < sep -> 1; ms < dec -> 2; else -> 3 }
        val names = listOf("بهار", "تابستان", "پاییز", "زمستان")
        val idx = if (lat >= 0) n else (n + 2) % 4
        return if (abs(lat) < 10) names[idx] + " (نجومی؛ منطقه‌ی استوایی، اقلیم تقریباً یکنواخت)" else names[idx]
    }
    fun seasonShort(lat: Double, ms: Long) = season(lat, ms).substringBefore(" (")
    fun offStr(sec: Int): String { val s = if (sec < 0) "−" else "+"; val a = abs(sec); return "$s${Fa.d(a / 3600)}:${Fa.two(a % 3600 / 60)}" }
}

/** Analog / digital clock faces shared by the clock studio, world clock and AOD preview. */
object ClockArt {
    val ANALOG = listOf("کلاسیک", "مینیمال", "رومی", "فارسی", "نجومی", "نئون", "اسکلتی", "خورشیدی")
    val DIGITAL = listOf("درشت", "نئون", "سگمنتی", "دو خطی", "حلقه‌ای", "کم‌مصرف AOD")
    private val roman = arrayOf("XII", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI")
    fun analog(g: G2, cx: Float, cy: Float, r: Float, h: Int, m: Int, s: Float, style: Int, col: Int, dim: Boolean = false) {
        val a = if (dim) .55f else 1f
        when (style) {
            1 -> {}
            5 -> { g.strokeCircle(cx, cy, r, 3f, C.a(col, a)); g.radial(cx, cy, r * 1.2f, intArrayOf(C.a(col, .0f), C.a(col, .15f * a), C.a(col, 0f)), floatArrayOf(.7f, .85f, 1f)) }
            7 -> { for (i in 0 until 24) { val an = Math.toRadians(i * 15.0); g.line(cx + (r * .92f * sin(an)).toFloat(), cy - (r * .92f * cos(an)).toFloat(), cx + (r * 1.05f * sin(an)).toFloat(), cy - (r * 1.05f * cos(an)).toFloat(), 2f, C.a(0xFFFFB84A.toInt(), a)) }
                 g.radial(cx, cy, r * .9f, intArrayOf(C.a(0xFFFFB84A.toInt(), .25f * a), C.a(0xFFFF7043.toInt(), .05f * a))) }
            4 -> { g.radial(cx, cy, r, intArrayOf(C.a(0xFF1A237E.toInt(), .8f * a), C.a(0xFF000010.toInt(), .9f))); for (i in 0 until 60) { val an = i * 6.0; val rr = r * (.2f + ((i * 37) % 70) / 100f); g.circle(cx + (rr * sin(Math.toRadians(an * 7))).toFloat(), cy - (rr * cos(Math.toRadians(an * 7))).toFloat(), .9f, C.a(-1, .6f * a)) }
                 g.strokeCircle(cx, cy, r, 1.5f, C.a(0xFFFFD54F.toInt(), a)); g.strokeCircle(cx, cy, r * .78f, 1f, C.a(0xFFFFD54F.toInt(), .5f * a)) }
            else -> if (!dim) { g.circle(cx, cy, r, 0x14FFFFFF); g.strokeCircle(cx, cy, r, 1.5f, Theme.HAIRLINE) }
        }
        for (i in 0 until 60) {
            if (style == 1 && i % 15 != 0) continue
            if (style == 6 && i % 5 != 0) continue
            val an = Math.toRadians(i * 6.0); val big = i % 5 == 0
            val r0 = r * (if (big) .86f else .92f)
            g.line(cx + (r0 * sin(an)).toFloat(), cy - (r0 * cos(an)).toFloat(), cx + (r * .97f * sin(an)).toFloat(), cy - (r * .97f * cos(an)).toFloat(), if (big) 2.4f else 1f, C.a(if (big) Theme.TEXT else Theme.TEXT3, a))
        }
        if (style == 0 || style == 2 || style == 3 || style == 4) for (i in 0 until 12) {
            val an = Math.toRadians(i * 30.0); val t = when (style) { 2 -> roman[i]; 3 -> Fa.d(if (i == 0) 12 else i); else -> (if (i == 0) 12 else i).toString() }
            if (style == 4 && i % 3 != 0) continue
            g.text(t, cx + (r * .72f * sin(an)).toFloat(), cy - (r * .72f * cos(an)).toFloat(), r * (if (style == 2) .12f else .15f), C.a(Theme.TEXT, a), 0, 2)
        }
        val ha = Math.toRadians(((h % 12) + m / 60.0) * 30); val ma = Math.toRadians((m + s / 60.0) * 6); val sa = Math.toRadians(s * 6.0)
        fun hand(an: Double, len: Float, wdt: Float, c: Int, tail: Float = .12f) = g.line(cx - (r * tail * sin(an)).toFloat(), cy + (r * tail * cos(an)).toFloat(), cx + (len * sin(an)).toFloat(), cy - (len * cos(an)).toFloat(), wdt, c)
        val hc = if (style == 5) col else Theme.TEXT
        if (style == 6) { hand(ha, r * .5f, 7f, C.a(hc, .3f * a)); hand(ma, r * .78f, 5f, C.a(hc, .3f * a)) }
        hand(ha, r * .5f, if (style == 1) 6f else 5f, C.a(hc, a)); hand(ma, r * .78f, if (style == 1) 4f else 3.2f, C.a(hc, a))
        if (!dim && DateFmt.sec) hand(sa, r * .88f, 1.4f, col, .2f)
        g.circle(cx, cy, 5f, C.a(col, a)); g.circle(cx, cy, 2f, 0xFF000000.toInt())
    }
    fun digital(g: G2, x: Float, y: Float, w: Float, h: Float, hh: Int, mm: Int, ss: Int, date: String, style: Int, col: Int) {
        val t = Fa.time(hh, mm) + if (DateFmt.sec && style != 2 && style != 3 && style != 4) ":" + Fa.two(ss) else ""
        when (style) {
            1 -> { g.glowText(t, x + w / 2, y + h * .45f, h * .42f, col, C.a(col, .9f), 22f, 0, 2); g.text(date, x + w / 2, y + h * .85f, 13f, C.a(col, .8f), 0, 1) }
            2 -> { g.text(t, x + w / 2, y + h * .45f, h * .44f, col, 0, 0); if (DateFmt.sec) g.text(Fa.two(ss), x + w * .86f, y + h * .62f, h * .14f, Theme.TEXT2, 0, 0); g.text(date, x + w / 2, y + h * .86f, 13f, Theme.TEXT2, 0, 0) }
            3 -> { g.text(Fa.two(hh), x + w / 2, y + h * .27f, h * .34f, Theme.TEXT, 0, 2); g.text(Fa.two(mm), x + w / 2, y + h * .62f, h * .34f, col, 0, 2); g.text(date, x + w / 2, y + h * .9f, 12f, Theme.TEXT2, 0, 0) }
            4 -> { val r = min(w, h) * .4f; g.strokeCircle(x + w / 2, y + h / 2, r, 6f, 0x22FFFFFF); g.strokeArc(x + w / 2, y + h / 2, r, -90f, (if (DateFmt.sec) ss else mm) * 6f, 6f, col)
                   g.text(t, x + w / 2, y + h / 2 - 6f, r * .5f, Theme.TEXT, 0, 2); g.text(date, x + w / 2, y + h / 2 + r * .42f, 11f, Theme.TEXT2, 0, 0) }
            5 -> { g.text(t, x + w / 2, y + h * .45f, h * .36f, C.a(col, .75f), 0, 0); g.text(date, x + w / 2, y + h * .8f, 12f, 0x99FFFFFF.toInt(), 0, 0) }
            else -> { g.text(t, x + w / 2, y + h * .42f, h * .46f, Theme.TEXT, 0, 2); g.text(date, x + w / 2, y + h * .85f, 14f, col, 0, 1) }
        }
    }
}

object WorldClockPage : FPage() {
    private var app: NojumApp? = null
    private var tab = 0; private var a = 0; private var b = 22; private var pick = -1; private var q = ""
    private val kv get() = app?.s?.kv
    private var list: List<Int>
        get() = (kv?.str("wc.list", "0,2,7,22,48,40") ?: "0,2,7,22,48,40").split(',').mapNotNull { it.toIntOrNull() }.filter { it in Cities.all.indices }
        set(v) { kv?.put("wc.list", v.joinToString(",")) }
    override fun onOpen(app: NojumApp) { this.app = app }
    override fun content(app: NojumApp): List<Node> {
        this.app = app
        val out = ArrayList<Node>()
        out += SelChips(listOf("ساعت جهانی", "اختلاف ساعت", "منطقه‌ی زمانی برنامه"), tab) { tab = it; refresh() }
        val now = Feat.now; val myZ = FT.zone()
        when (tab) {
            0 -> {
                out += GlassCard(Custom(170f) { g, w, h ->
                    val t = FT.zdt(Feat.now, myZ)
                    ClockArt.analog(g, w - 80f, h / 2, 72f, t.hour, t.minute, t.second + t.nano / 1e9f, 0, Theme.accent)
                    val has = PlaceStore.has   // v13.1.5: no city → no name and no hemisphere season (the zone is the phone's)
                    g.text(if (has) PlaceStore.current.name else "ساعت گوشی", w - 170f, 40f, 20f, Theme.TEXT, 1, 2)
                    g.text("${myZ.id} · UTC${Cities.offStr(myZ.rules.getOffset(Instant.now()).totalSeconds)}", w - 170f, 70f, 12f, Theme.TEXT2, 1, 0)
                    if (has) g.text("فصل: ${Cities.season(PlaceStore.current.lat, Feat.now)}", w - 170f, 98f, 13f, Theme.accent2, 1, 1)
                    g.text(FT.jLong(FT.todayJdn()), w - 170f, 126f, 12f, Theme.TEXT3, 1, 0)
                    Ui.ambient()
                }, pad = 12f, glow = Theme.accent)
                for (i in list) out += cityCard(Cities.all[i], now, myZ) { Feat.showDialog(app, Dialog("حذف ${Cities.all[i].fa}؟", Label("این شهر از ساعت جهانی برداشته شود؟", 14f, Theme.TEXT2), listOf("حذف" to { list = list - i; refresh() }, "انصراف" to {}))) }   // review 3 (info): no removal on a single accidental tap
                out += FW.pills(listOf("افزودن شهر" to { pick = 0; refresh() }))
                if (pick == 0) out += cityPicker { idx -> list = (list + idx).distinct(); pick = -1; refresh() }
                out += FW.card(FW.title("همه‌ی مناطق زمانی جهان", "اکنون"), RowList(ir.nojum.calendar.conv.TimeZones.zones(Instant.now(), majorOnly = true).take(40).map {
                    val z = ZoneId.of(it.id); val t = Instant.now().atZone(z)
                    RowList.Row4(it.id, "UTC${Cities.offStr(z.rules.getOffset(Instant.now()).totalSeconds)}" + if (z.rules.isDaylightSavings(Instant.now())) " · ساعت تابستانی" else "", Fa.time(t.hour, t.minute), Theme.accent2)
                }, 50f))
            }
            1 -> {
                out += FW.field("شهر اول", Cities.all[a].fa, "globe") { pick = 1; refresh() }
                out += FW.field("شهر دوم", Cities.all[b].fa, "globe", Theme.accent2) { pick = 2; refresh() }
                if (pick == 1 || pick == 2) out += cityPicker { idx -> if (pick == 1) a = idx else b = idx; pick = -1; refresh() }
                val ca = Cities.all[a]; val cb = Cities.all[b]; val za = ZoneId.of(ca.tz); val zb = ZoneId.of(cb.tz)
                val diff = zb.rules.getOffset(Instant.now()).totalSeconds - za.rules.getOffset(Instant.now()).totalSeconds
                val ta = Instant.now().atZone(za); val tb = Instant.now().atZone(zb)
                val dist = Geo.km(ca.lat, ca.lon, cb.lat, cb.lon)
                out += FW.card(FW.title("${ca.fa} ← → ${cb.fa}"), FW.kv(listOf(
                    "ساعت ${ca.fa}" to "${Fa.time(ta.hour, ta.minute)} · ${Cities.seasonShort(ca.lat, now)}",
                    "ساعت ${cb.fa}" to "${Fa.time(tb.hour, tb.minute)} · ${Cities.seasonShort(cb.lat, now)}",
                    "اختلاف" to (if (diff == 0) "هم‌زمان" else "${cb.fa} ${Fa.d(abs(diff) / 3600)} ساعت" + (if (abs(diff) % 3600 != 0) " و ${Fa.d(abs(diff) % 3600 / 60)} دقیقه" else "") + if (diff > 0) " جلوتر" else " عقب‌تر"),
                    "ساعت تابستانی" to "${if (za.rules.isDaylightSavings(Instant.now())) "دارد" else "ندارد"} / ${if (zb.rules.isDaylightSavings(Instant.now())) "دارد" else "ندارد"}",
                    "فاصله‌ی هوایی" to "${FT.group(dist.roundToLong())} کیلومتر",
                    "زمان پرواز تقریبی" to FT.dur((dist / 850.0 * 3600_000 + 1800_000).toLong()))))
                out += FW.card(FW.title("جدول هم‌زمانی ۲۴ ساعته"), Custom(24 * 26f) { g, w, _ ->
                    val base = java.time.LocalDate.now(za).atStartOfDay(za)
                    for (hh in 0 until 24) { val t1 = base.plusHours(hh.toLong()); val t2 = t1.withZoneSameInstant(zb); val y = hh * 26f
                        val work = t2.hour in 8..17; if (hh % 2 == 0) g.rect(0f, y, w, 26f, 0x08FFFFFF)
                        g.text("${ca.fa} ${Fa.time(t1.hour, 0)}", w - 6f, y + 13f, 12f, Theme.TEXT2, 1, 0)
                        g.text("${cb.fa} ${Fa.time(t2.hour, t2.minute)}" + if (t2.dayOfYear != t1.dayOfYear) (if (t2.isAfter(t1.withZoneSameLocal(zb))) " (فردا)" else " (دیروز)") else "", 6f, y + 13f, 12f, if (work) Theme.GREEN else Theme.TEXT3, -1, if (work) 1 else 0) }
                })
                out += FW.note("سبز: ساعت کاری (۸ تا ۱۷) در شهر دوم.")
            }
            else -> {
                val cur = kv?.str("tz.override", "") ?: ""
                out += FW.card(FW.title("منطقه‌ی زمانی برنامه", "برای اوقات شرعی، تقویم، اعلان‌ها و ساعات کواکب"),
                    FW.kv(listOf("حالت" to (if (cur.isEmpty()) (if (PlaceStore.has) "خودکار از مکان (${PlaceStore.current.tz})" else "خودکار از ساعت گوشی (${PlaceStore.current.tz})") else cur))),
                    FW.pills(listOf("خودکار" to { kv?.put("tz.override", ""); FT.override = ""; app.host.rescheduleAlerts(); refresh() })))
                out += FField("جست‌وجوی منطقه (مثلاً Europe یا Tehran)", q, FInput.EN, "globe", app) { q = it; refresh() }
                val zs = (if (q.isBlank()) ir.nojum.calendar.conv.TimeZones.zones(Instant.now(), majorOnly = true) else ir.nojum.calendar.conv.TimeZones.search(q)).take(60)
                out += FW.card(RowList(zs.map { val z = ZoneId.of(it.id); RowList.Row4(it.id, "UTC${Cities.offStr(z.rules.getOffset(Instant.now()).totalSeconds)}", null, Theme.accent, Theme.TEXT2, it.id == cur) }, 50f) { i ->
                    kv?.put("tz.override", zs[i].id); FT.override = zs[i].id; app.host.rescheduleAlerts(); app.toast("منطقه‌ی زمانی: ${zs[i].id}"); refresh() })
            }
        }
        return out
    }
    private fun cityPicker(on: (Int) -> Unit): Node = FW.card(RowList(Cities.all.map { RowList.Row4(it.fa, it.en + " · " + it.tz, null, Theme.accent2) }, 50f) { on(it) })
    private fun cityCard(c: Cities.City, now: Long, my: ZoneId, onRemove: () -> Unit): Node = GlassCard(Custom(92f, onTap = onRemove) { g, w, h ->
        val z = ZoneId.of(c.tz); val t = Instant.ofEpochMilli(Feat.now).atZone(z)
        val diff = z.rules.getOffset(Instant.now()).totalSeconds - my.rules.getOffset(Instant.now()).totalSeconds
        val day = t.hour in 6..18
        ClockArt.analog(g, 44f, h / 2, 38f, t.hour, t.minute, t.second.toFloat(), 1, if (day) 0xFFFFB84A.toInt() else 0xFF7C9CFF.toInt())
        g.text(c.fa, w - 4f, 22f, 17f, Theme.TEXT, 1, 2)
        g.text("${if (day) "☀ روز" else "☾ شب"} · ${Cities.seasonShort(c.lat, now)} · ${if (diff == 0) "هم‌زمان" else (if (diff > 0) "+" else "−") + FT.num(abs(diff) / 3600.0, if (diff % 3600 == 0) 0 else 1) + " ساعت"}", w - 4f, 50f, 12f, Theme.TEXT2, 1, 0)
        g.text(Fa.time(t.hour, t.minute), 100f, h / 2, 26f, Theme.TEXT, -1, 2)
        g.text(c.en + (if (z.rules.isDaylightSavings(Instant.now())) " · DST" else ""), w - 4f, 74f, 11f, Theme.TEXT3, 1, 0)
        Ui.ambient()
    }, pad = 10f)
}

object Geo {
    fun km(la1: Double, lo1: Double, la2: Double, lo2: Double): Double {
        val p1 = Math.toRadians(la1); val p2 = Math.toRadians(la2); val dp = p2 - p1; val dl = Math.toRadians(lo2 - lo1)
        val a = sin(dp / 2).pow(2) + cos(p1) * cos(p2) * sin(dl / 2).pow(2); return 6371.0088 * 2 * atan2(sqrt(a), sqrt(1 - a))
    }
    fun bearing(la1: Double, lo1: Double, la2: Double, lo2: Double): Double {
        val p1 = Math.toRadians(la1); val p2 = Math.toRadians(la2); val dl = Math.toRadians(lo2 - lo1)
        return (Math.toDegrees(atan2(sin(dl) * cos(p2), cos(p1) * sin(p2) - sin(p1) * cos(p2) * cos(dl))) + 360) % 360
    }
    fun dir(b: Double) = arrayOf("شمال", "شمال‌شرق", "شرق", "جنوب‌شرق", "جنوب", "جنوب‌غرب", "غرب", "شمال‌غرب")[(((b + 22.5) % 360) / 45).toInt()]
}

/** Clock studio: analog/digital faces, full-screen-like preview, AOD-friendly dark mode. */
object ClockStudioPage : FPage() {
    private var app: NojumApp? = null
    private val kv get() = app?.s?.kv
    private var analog: Boolean get() = kv?.bool("clock.analog", true) ?: true; set(v) { kv?.put("clock.analog", v) }
    private var aStyle: Int get() = kv?.int("clock.aStyle", 0) ?: 0; set(v) { kv?.put("clock.aStyle", v) }
    private var dStyle: Int get() = kv?.int("clock.dStyle", 0) ?: 0; set(v) { kv?.put("clock.dStyle", v) }
    private var aod: Boolean get() = kv?.bool("clock.aod", false) ?: false; set(v) { kv?.put("clock.aod", v) }
    override fun onOpen(app: NojumApp) { this.app = app }
    override fun content(app: NojumApp): List<Node> {
        this.app = app
        val out = ArrayList<Node>()
        out += Custom(420f) { g, w, h ->
            if (aod) g.rrect(0f, 0f, w, h, 26f, 0xFF000000.toInt())
            val t = FT.zdt(Feat.now); val date = FT.jLong(FT.todayJdn())
            if (analog) { ClockArt.analog(g, w / 2, h / 2 - 20f, min(w, h) * .4f, t.hour, t.minute, t.second + t.nano / 1e9f, aStyle, Theme.accent, aod); g.text(date, w / 2, h - 22f, 14f, if (aod) 0x99FFFFFF.toInt() else Theme.TEXT2, 0, 1) }
            else ClockArt.digital(g, 0f, 40f, w, h - 80f, t.hour, t.minute, t.second, date, if (aod) 5 else dStyle, Theme.accent)
            if (aod) { val tt = FT.zdt(Feat.now); g.text("${Fa.d(tt.dayOfMonth)} · قمر در ${try { ir.nojum.calendar.gfx.data.Providers.today.today(Feat.now, PlaceStore.current.lat, PlaceStore.current.lon, FT.zone().id).moonSignFa } catch (_: Throwable) { "" }}", w / 2, 24f, 12f, 0x77FFFFFF, 0, 0) }
            Ui.ambient()
        }
        out += SelChips(listOf("عقربه‌ای", "دیجیتال"), if (analog) 0 else 1) { analog = it == 0; refresh() }
        out += if (analog) SelChips(ClockArt.ANALOG, aStyle) { aStyle = it; refresh() } else SelChips(ClockArt.DIGITAL, dStyle) { dStyle = it; refresh() }
        out += FW.card(ListItem("حالت همیشه‌روشن (AOD)", "پس‌زمینه‌ی کاملاً مشکی، پیکسل‌های کم‌نور برای صرفه‌جویی باتری AMOLED", "eye", trailing = Switch(aod) { aod = it; refresh() }),
            FW.note("برای نمایش روی صفحه‌ی قفل، ویجت «ساعت و تاریخ» را روی صفحه‌ی اصلی بگذارید؛ اندروید اجازه‌ی تغییر خودِ صفحه‌ی AOD سامسونگ را به برنامه‌ها نمی‌دهد."))
        return out
    }
}

/** Astrolabe (stereographic, south-pole projection) + astronomical clock readouts. */
object AstrolabePage : FPage() {
    private var speed = 0; private var t0 = 0L; private var offset = 0L
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += GlassCard(object : Custom(320f, null, { g, w, h -> drawAstrolabe(g, w, h); Ui.ambient() }) { override fun measure(width: Float): Float { fixedH = width.coerceIn(260f, 520f); return super.measure(width) } }, pad = 8f, glow = 0xFFFFD54F.toInt())
        out += SelChips(listOf("زمان واقعی", "۱ ساعت در ثانیه", "۱ روز در ثانیه"), speed) { speed = it; t0 = System.currentTimeMillis(); refresh() }
        out += GlassCard(Custom(250f) { g, w, h -> readouts(g, w); Ui.ambient() }, pad = 14f)
        out += FW.textCard("اسطرلاب چیست؟", listOf(
            "اسطرلاب (ستاره‌یاب) ابزار کهن منجمان ایرانی و مسلمان بود: صفحه‌ی ثابت «صفیحه» دایره‌های ارتفاع (مقنطرات) و افق یک عرض جغرافیایی را دارد و «عنکبوت» گردان، دایره‌ی البروج و شاخک ستارگان روشن را.",
            "این اسطرلاب برای عرض جغرافیایی مکان انتخابی شما رسم شده و عنکبوت آن با زمان نجومی محلی می‌چرخد؛ ستاره‌هایی که داخل دایره‌ی افق‌اند الان بالای افق‌اند. خورشید (نارنجی) و ماه (سفید) روی دایره‌ی البروج نشان داده شده‌اند."), badge = false)
        return out
    }
    private fun nowMs(): Long { val n = System.currentTimeMillis(); return when (speed) { 1 -> n + (n - t0) * 3600; 2 -> n + (n - t0) * 86400; else -> n } }
    // v12 bug 10 (lag): the plate (mater, almucantars, hour ring) is drawn once into a cached layer; the rete's star/Sun/Moon
    // positions are recomputed at most every 10 s of sky time in real-time mode (the rete turns 0.25°/min ≈ <1 dp per minute);
    // the ephemeris is never evaluated inside a frame twice for the same instant; star labels are placed with collision avoidance.
    private var lastRete = 0L; private var reteKey = Long.MIN_VALUE; private var reteSun: Pair<Double, Double>? = null; private var reteMoon: Pair<Double, Double>? = null
    private var retePl: List<Triple<String, Double, Double>> = emptyList()
    private val PL = listOf(Body.MERCURY to "عطارد", Body.VENUS to "زهره", Body.MARS to "مریخ", Body.JUPITER to "مشتری", Body.SATURN to "زحل")
    private val bright by lazy { StarCatalog.brighterThan(1.6).filter { it.nameFa.isNotEmpty() || it.mag < 1.0 } }
    private fun updateRete(ms: Long) {
        val k = ms / 10_000L; if (k == reteKey) return; reteKey = k
        reteSun = try { Ephemeris.position(Body.SUN, ms, false).let { it.raDeg to it.decDeg } } catch (_: Throwable) { null }
        reteMoon = try { Ephemeris.position(Body.MOON, ms, false).let { it.raDeg to it.decDeg } } catch (_: Throwable) { null }
        retePl = PL.mapNotNull { (b, n) -> try { Ephemeris.position(b, ms, false).let { Triple(n, it.raDeg, it.decDeg) } } catch (_: Throwable) { null } }
    }
    private fun drawAstrolabe(g: G2, w: Float, h: Float) {
        val c = PlaceStore.current; val phi = c.lat.coerceIn(-66.0, 66.0); val north = phi >= 0; val ph = abs(phi)
        val cx = w / 2; val cy = h / 2; val R = min(w, h) / 2 - 30f
        val eps = 23.44; val req = (R / tan(Math.toRadians((90 + eps) / 2))).toFloat()
        fun rad(dec: Double) = (req * tan(Math.toRadians((90 - dec) / 2))).toFloat()
        val gold = 0xFFFFD54F.toInt(); val brass = 0xFFCFA54A.toInt()
        g.cached("astrolabePlate|${FT.num(phi, 2)}|${w.toInt()}|${h.toInt()}|${Theme.fontScale}", 0f, 0f, w, h) { q ->
            q.radial(cx, cy, R + 28f, intArrayOf(0xFF2A2210.toInt(), 0xFF120E06.toInt()))
            q.strokeCircle(cx, cy, R + 26f, 5f, brass); q.strokeCircle(cx, cy, R, 1.5f, gold)
            // limb: 5° ticks (long every 30° = 2 h) inside R..R+11, hour numerals in the clear band at R+18
            for (i in 0 until 72) { val an = Math.toRadians(i * 5.0); val r1 = if (i % 6 == 0) R + 11f else R + 6f
                q.line(cx + (R * sin(an)).toFloat(), cy - (R * cos(an)).toFloat(), cx + (r1 * sin(an)).toFloat(), cy - (r1 * cos(an)).toFloat(), 1f, brass) }
            for (i in 0 until 24 step 2) { val an = Math.toRadians(i * 15.0); q.text(Fa.d(i), cx + ((R + 18f) * sin(an)).toFloat(), cy - ((R + 18f) * cos(an)).toFloat(), 9f, C.a(gold, .8f), 0, 1) }
            q.strokeCircle(cx, cy, req, 1f, C.a(gold, .6f)); q.strokeCircle(cx, cy, rad(eps), .8f, C.a(gold, .4f))
            q.save(); q.clipRRect(cx - R, cy - R, 2 * R, 2 * R, R)
            for (alt in 0..80 step 10) {
                val z = 90.0 - alt; val ds = ph - z; val dn = ph + z
                val ys = -rad(ds); val yn = if (dn <= 90) -rad(dn) else rad(180 - dn)
                val ccy = cy + (ys + yn) / 2; val rr = abs(ys - yn) / 2
                q.strokeCircle(cx, ccy, rr, if (alt == 0) 2f else .8f, if (alt == 0) 0xFF5CF29A.toInt() else C.a(gold, .35f))
            }
            q.restore()
            run { val lb = if (north) "جنوب" else "شمال"; val tw = q.textWidth(lb, 10f, 1) + 10f; val th = Theme.ts(10f) + 4f
                q.rrect(cx - tw / 2, cy - R + 30f - th / 2, tw, th, th / 2, 0xF0161107.toInt()); q.text(lb, cx, cy - R + 30f, 10f, C.a(gold, .9f), 0, 1) }
        }
        val ms = nowMs(); val real = System.currentTimeMillis()
        if (speed == 0) updateRete(ms) else if (real - lastRete > 120L) { lastRete = real; reteKey = Long.MIN_VALUE; updateRete(ms) }   // fast modes: ≤ 8 ephemeris updates/s
        val jd = AstroTime.jdFromMillis(ms)
        val lst = (EarthFrame.gmstDeg(jd) + c.lon + 360) % 360
        fun pos(ra: Double, dec: Double): Pair<Float, Float> { val ha = Math.toRadians(lst - ra); val d = if (north) dec else -dec; val r = rad(d); val s = if (north) 1 else -1
            return Pair(cx + s * (r * sin(ha)).toFloat(), cy - (r * cos(ha)).toFloat()) }
        val p = Path2(); for (i in 0..72) { val l = Math.toRadians(i * 5.0); val e = Math.toRadians(eps)
            val ra = Math.toDegrees(atan2(sin(l) * cos(e), cos(l))); val dec = Math.toDegrees(asin(sin(l) * sin(e))); val (x, y) = pos(ra, dec); if (i == 0) p.moveTo(x, y) else p.lineTo(x, y) }
        g.strokePath(p, 2.4f, C.a(0xFFFFB84A.toInt(), .9f))
        g.save(); g.clipRRect(cx - R, cy - R, 2 * R, 2 * R, R)
        // collision-avoiding labels: candidate offsets above / below / right / left of the pointer; a label that cannot be placed is
        // left out (the star itself is always drawn).
        val placed = ArrayList<FloatArray>()
        fun free(x0: Float, y0: Float, x1: Float, y1: Float): Boolean { if (hypot((x0 + x1) / 2 - cx, (y0 + y1) / 2 - cy) > R - 8f) return false
            for (r in placed) if (x0 < r[2] && x1 > r[0] && y0 < r[3] && y1 > r[1]) return false; return true }
        val pts = bright.map { st -> val (x, y) = pos(st.raDeg, st.decDeg); Triple(st, x, y) }.filter { hypot(it.second - cx, it.third - cy) <= R }
        for ((_, x, y) in pts) placed += floatArrayOf(x - 4f, y - 4f, x + 4f, y + 4f)
        val sunP = reteSun?.let { pos(it.first, it.second) }; val moonP = reteMoon?.let { pos(it.first, it.second) }
        sunP?.let { placed += floatArrayOf(it.first - 8f, it.second - 8f, it.first + 8f, it.second + 8f) }
        moonP?.let { placed += floatArrayOf(it.first - 6f, it.second - 6f, it.first + 6f, it.second + 6f) }
        // plate's «جنوب/شمال» label is reserved space
        run { val tw = g.textWidth("جنوب", 10f) + 8f; val th = Theme.ts(10f) + 4f; placed += floatArrayOf(cx - tw / 2, cy - R + 30f - th / 2, cx + tw / 2, cy - R + 30f + th / 2) }
        // pass 1: every pointer, star, planet, Sun and Moon; pass 2: labels on small opaque plates so no line runs through a name
        val plPts = retePl.mapNotNull { (n, ra, dec) -> val (x, y) = pos(ra, dec); if (hypot(x - cx, y - cy) > R) null else Triple(n, x, y) }
        for ((_, x, y) in pts) { g.line(x, y, x + (cx - x) * .06f, y + (cy - y) * .06f, 1.4f, brass); g.circle(x, y, 3f, 0xFFFFF3D6.toInt()) }
        for ((_, x, y) in plPts) { g.circle(x, y, 3.2f, 0xFF9AD1FF.toInt()); placed += floatArrayOf(x - 4f, y - 4f, x + 4f, y + 4f) }
        sunP?.let { (sx, sy) -> g.radial(sx, sy, 14f, intArrayOf(0xFFFFB84A.toInt(), 0x00FFB84A)); g.circle(sx, sy, 5f, 0xFFFFB84A.toInt()) }
        moonP?.let { (mx, my) -> g.circle(mx, my, 4.5f, -1) }
        fun label(s: String, x: Float, y: Float, size: Float, col: Int) {
            val tw = g.textWidth(s, size) + 6f; val th = Theme.ts(size) + 3f
            val cand = listOf(0f to -(th / 2 + 5f), 0f to (th / 2 + 5f), (tw / 2 + 6f) to 0f, -(tw / 2 + 6f) to 0f, (tw / 2 + 4f) to -(th / 2 + 4f), -(tw / 2 + 4f) to (th / 2 + 4f))
            for ((dx, dy) in cand) { val lx = x + dx; val ly = y + dy
                if (free(lx - tw / 2, ly - th / 2, lx + tw / 2, ly + th / 2)) { placed += floatArrayOf(lx - tw / 2, ly - th / 2, lx + tw / 2, ly + th / 2)
                    g.rrect(lx - tw / 2, ly - th / 2, tw, th, th / 2, 0xF0161107.toInt()); g.text(s, lx, ly, size, col, 0, 0); return } }
        }
        for ((st, x, y) in pts) if (st.nameFa.isNotEmpty()) label(st.nameFa, x, y, 8.5f, C.a(gold, .9f))
        for ((n, x, y) in plPts) label(n, x, y, 8f, 0xFF9AD1FF.toInt())
        g.restore()
        g.circle(cx, cy, 4f, gold)
    }
    private var roKey = -1L; private var roRows: List<Pair<String, String>> = emptyList()
    private fun readouts(g: G2, w: Float) {
        val ms = nowMs(); val k = ms / 1000L
        if (k != roKey) { roKey = k; roRows = readRows(ms) }
        var y = 16f
        for ((kk, v) in roRows) { g.text(kk, w, y, 13f, Theme.TEXT2, 1, 0); g.text(v, 0f, y, 14f, Theme.TEXT, -1, 1); y += 38f }
    }
    private fun readRows(ms: Long): List<Pair<String, String>> {
        val c = PlaceStore.current; val jd = AstroTime.jdFromMillis(ms)
        val lst = (EarthFrame.gmstDeg(jd) + c.lon + 360) % 360
        val obs = Observer(c.lat, c.lon, c.elev)
        val sun = try { RiseSet.horizontal(Body.SUN, ms, obs) } catch (_: Throwable) { null }
        val moon = try { RiseSet.horizontal(Body.MOON, ms, obs) } catch (_: Throwable) { null }
        val t = FT.zdt(ms)
        val rows = listOf("زمان محلی" to "${Fa.time(t.hour, t.minute)}:${Fa.two(t.second)}",
            "زمان نجومی محلی (LST)" to "${Fa.d((lst / 15).toInt())}h ${Fa.two(((lst / 15 % 1) * 60).toInt())}m",
            "روز ژولینی" to FT.num(jd, 4),
            "خورشید (سمت / ارتفاع)" to (sun?.let { "${FT.num(it.azimuthDeg, 0)}° / ${FT.num(it.altitudeDeg, 1)}°" } ?: "—"),
            "ماه (سمت / ارتفاع)" to (moon?.let { "${FT.num(it.azimuthDeg, 0)}° / ${FT.num(it.altitudeDeg, 1)}°" } ?: "—"),
            "عرض جغرافیایی صفیحه" to FT.deg(abs(c.lat)) + if (c.lat >= 0) " شمالی" else " جنوبی")
        return rows
    }
}
