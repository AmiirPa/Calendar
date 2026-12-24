package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.astro.*
import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.cal.Hijri
import ir.nojum.calendar.cal.HijriMode
import ir.nojum.calendar.cal.Jalali
import ir.nojum.calendar.core.Res
import ir.nojum.calendar.gfx.ui.*
import java.time.Instant
import java.time.ZoneId

private fun signOf(lon: Double): String { val i = (((lon % 360) + 360) % 360 / 30).toInt(); return Zodiac.SIGNS_FA[i] + " (" + Zodiac.SIGNS_FA_COMMON[i] + ")" }
private fun degIn(lon: Double): String { val x = ((lon % 30) + 30) % 30; return FT.deg(x) }
private fun fullTime(ms: Long, z: ZoneId): String { val t = Instant.ofEpochMilli(ms).atZone(z); return Fa.time(t.hour, t.minute) + ":" + Fa.two(t.second) }
private fun jOf(ms: Long, z: ZoneId) = FT.jdnOf(ms, z)

/** Exact Nowruz (vernal equinox) for any year, in Iran and in other countries, plus the four season starts, Yalda and the ascendant of the moment. */
object NowruzPage : FPage() {
    private var year = 0
    private var tab = 0
    private val WORLD = listOf("تهران" to "Asia/Tehran", "کابل" to "Asia/Kabul", "دوشنبه" to "Asia/Dushanbe", "باکو" to "Asia/Baku", "استانبول" to "Europe/Istanbul",
        "بغداد" to "Asia/Baghdad", "دبی" to "Asia/Dubai", "تاشکند" to "Asia/Tashkent", "آلماتی" to "Asia/Almaty", "دهلی نو" to "Asia/Kolkata", "پکن" to "Asia/Shanghai",
        "توکیو" to "Asia/Tokyo", "سیدنی" to "Australia/Sydney", "مسکو" to "Europe/Moscow", "برلین" to "Europe/Berlin", "پاریس" to "Europe/Paris", "لندن" to "Europe/London",
        "تورنتو" to "America/Toronto", "نیویورک" to "America/New_York", "لس‌آنجلس" to "America/Los_Angeles", "ونکوور" to "America/Vancouver", "سائوپائولو" to "America/Sao_Paulo")
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>(); val z = FT.zone()
        if (year == 0) { val j = Jalali.fromJdn(FT.todayJdn()); year = j.year + 1 }
        val ms = Seasons.nowruz(year); val now = Feat.now
        out += FW.hero("لحظه‌ی تحویل سال ${Fa.d(year)}", "${FT.jLong(jOf(ms, z))} · ساعت ${fullTime(ms, z)}", "sun", 0xFF5CF29A.toInt())
        out += FW.stepper("سال ${Fa.d(year)} هجری شمسی", "${Fa.d(year + 621)}–${Fa.d(year + 622)} میلادی · بازه‌ی محاسبه ۱ تا ۳۰۰۰", { if (year > 1) year--; refresh() }, { if (year < 3000) year++; refresh() })
        out += SelChips(listOf("−۵۰۰", "−۱۰۰", "−۱۰", "امسال", "+۱۰", "+۱۰۰", "+۵۰۰"), -1, Theme.accent2) { i ->
            year = if (i == 3) Jalali.fromJdn(FT.todayJdn()).year else (year + listOf(-500, -100, -10, 0, 10, 100, 500)[i]).coerceIn(1, 3000); refresh() }
        out += GlassCard(Custom(150f) { g, w, h ->
            val left = ms - Feat.now
            g.text("ساعت تحویل (${PlaceStore.current.name})", w / 2, 16f, 12f, Theme.TEXT3, 0, 0)
            g.glowText(fullTime(ms, z), w / 2, 60f, 44f, Theme.accent, C.a(Theme.accent, .6f), 16f, 0, 2)
            if (left > 0) {
                val s = left / 1000; val d = s / 86400; val hh = (s % 86400) / 3600; val mm = (s % 3600) / 60; val ss = s % 60
                g.text("${Fa.d(d)} روز  ${Fa.two(hh.toInt())}:${Fa.two(mm.toInt())}:${Fa.two(ss.toInt())} مانده", w / 2, 108f, 17f, Theme.TEXT, 0, 1); Ui.ambient()
            } else g.text("این تحویل سال ${Fa.d((-left / 86400000L))} روز پیش بوده است", w / 2, 108f, 14f, Theme.TEXT2, 0, 0)
            g.text("دقت محاسبه: حدود ۱ ثانیه (VSOP87 + ΔT)", w / 2, 136f, 10.5f, Theme.TEXT3, 0, 0)
        }, pad = 12f, glow = Theme.accent)
        out += SelChips(listOf("کشورها", "فصل‌ها و یلدا", "طالع تحویل", "سال‌های دیگر"), tab) { tab = it; refresh() }
        when (tab) {
            0 -> out += FW.card(FW.title("تحویل سال در کشورهای دیگر", "به وقت محلی هر شهر"), RowList(WORLD.map { (n, id) ->
                val zz = ZoneId.of(id); val t = Instant.ofEpochMilli(ms).atZone(zz)
                RowList.Row4(n, "${Fa.weekdays[CalMath.weekdaySat0(jOf(ms, zz))]} ${Fa.d(t.dayOfMonth)} ${Fa.gMonths[t.monthValue - 1]} ${Fa.d(t.year)}", fullTime(ms, zz), Theme.accent, Theme.TEXT, id == z.id)
            }, 56f))
            1 -> {
                val gy = year + 621
                val rows = ArrayList<RowList.Row4>()
                val sea = listOf(Seasons.instant(gy, Season.MARCH_EQUINOX) to "آغاز بهار · اعتدال بهاری", Seasons.instant(gy, Season.JUNE_SOLSTICE) to "آغاز تابستان · بلندترین روز",
                    Seasons.instant(gy, Season.SEPTEMBER_EQUINOX) to "آغاز پاییز · اعتدال پاییزی", Seasons.instant(gy, Season.DECEMBER_SOLSTICE) to "آغاز زمستان · انقلاب زمستانی")
                for ((t, n) in sea) rows += RowList.Row4(n, FT.jLong(jOf(t, z)) + " · " + FT.gLong(jOf(t, z)), fullTime(t, z), Theme.accent, Theme.TEXT, false)
                out += FW.card(FW.title("ورود فصل‌های سال ${Fa.d(year)}"), RowList(rows, 58f))
                // Yalda: the night of 30 Azar → 1 Dey at the user's place
                val yaldaJ = Jalali.toJdn(year, 9, 30); val obs = Observer(PlaceStore.current.lat, PlaceStore.current.lon, PlaceStore.current.elev)
                val d0 = FT.localDate(yaldaJ); val d1 = FT.localDate(yaldaJ + 1)
                val set = try { RiseSet.of(Body.SUN, d0, z, obs).set } catch (_: Throwable) { null }; val rise = try { RiseSet.of(Body.SUN, d1, z, obs).rise } catch (_: Throwable) { null }
                val sol = Seasons.instant(gy, Season.DECEMBER_SOLSTICE)
                out += FW.card(FW.title("شب یلدا ${Fa.d(year)}"), FW.kv(listOfNotNull(
                    "شب یلدا" to "${FT.jLong(yaldaJ)} (شب اول دی)", "لحظه‌ی انقلاب زمستانی" to "${FT.jShort(jOf(sol, z))} · ${fullTime(sol, z)}",
                    set?.let { "غروب آفتاب (آغاز یلدا)" to fullTime(it, z) }, rise?.let { "طلوع فردا (پایان یلدا)" to fullTime(it, z) },
                    if (set != null && rise != null) "طول شب در ${PlaceStore.current.name}" to FT.dur(rise - set) else null)),
                    FW.note("یلدا بلندترین شب سال در نیم‌کره‌ی شمالی است؛ شب میان آخرین روز پاییز و نخستین روز زمستان."))
            }
            2 -> {
                val cities = listOf(PlaceStore.current.name to doubleArrayOf(PlaceStore.current.lat, PlaceStore.current.lon), "تهران" to doubleArrayOf(35.69, 51.39), "مشهد" to doubleArrayOf(36.30, 59.60),
                    "اصفهان" to doubleArrayOf(32.65, 51.67), "شیراز" to doubleArrayOf(29.59, 52.58), "تبریز" to doubleArrayOf(38.08, 46.29), "کابل" to doubleArrayOf(34.53, 69.17), "دوشنبه" to doubleArrayOf(38.56, 68.77))
                val rows = cities.distinctBy { it.first }.map { (n, ll) ->
                    val hc = Houses.compute(ms, Observer(ll[0], ll[1]), HouseSystem.values().first())
                    RowList.Row4("طالع $n", "درجه‌ی ${degIn(hc.ascendantDeg)} · وسط‌السماء ${signOf(hc.mcDeg)}", signOf(hc.ascendantDeg), Theme.accent2, Theme.TEXT, false)
                }
                val pos = Ephemeris.positions(ms, listOf(Body.SUN, Body.MOON, Body.MERCURY, Body.VENUS, Body.MARS, Body.JUPITER, Body.SATURN))
                out += FW.card(FW.title("طالع لحظه‌ی تحویل سال (طالع شهرها)"), RowList(rows, 58f))
                out += FW.card(FW.title("جای کواکب در لحظه‌ی تحویل"), FW.kv(pos.map { it.body.fa to (signOf(it.lonDeg) + " " + degIn(it.lonDeg) + if (it.retrograde) " · راجع" else "") }))
                out += FW.tradNote("در احکام نجوم سنتی، «طالع تحویل سال» هر شهر مبنای پیش‌گویی‌های سالانه‌ی آن شهر بوده است؛ جنبه‌ی علمی ندارد.")
            }
            else -> {
                val rows = ((year - 30).coerceAtLeast(1)..(year + 30).coerceAtMost(3000)).map { y -> val t = Seasons.nowruz(y)
                    RowList.Row4("${Fa.d(y)}", "${Fa.weekdays[CalMath.weekdaySat0(jOf(t, z))]} ${FT.jShort(jOf(t, z))}", fullTime(t, z), if (y == year) Theme.accent else Theme.accent2, Theme.TEXT, y == year) }
                out += FW.card(FW.title("تحویل سال‌های گذشته و آینده"), RowList(rows, 54f))
            }
        }
        return out
    }
}

/** Start of every lunar month in 4 methods, crescent visibility, Ramadan / Laylat al-Qadr / Eids with exact evening start at the user's place. */
object HijriMonthsPage : FPage() {
    private var hy = 0
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>(); val z = FT.zone(); val today = FT.todayJdn()
        if (hy == 0) hy = HijriCache.of(today).year
        out += FW.hero("ورود ماه‌های قمری", "رمضان، شب‌های قدر، عیدها و هلال ماه", "moon", 0xFF5CB8FF.toInt())
        out += FW.stepper("سال ${Fa.d(hy)} هجری قمری", null, { hy--; refresh() }, { hy++; refresh() })
        val modes = listOf(HijriMode.IRAN to "ایران", HijriMode.UMM_AL_QURA to "ام‌القری", HijriMode.ASTRONOMICAL to "نجومی", HijriMode.TABULAR to "جدولی")
        val rows = (1..12).map { m ->
            val js = modes.map { (md, _) -> try { Hijri.monthStart(hy, m, md) } catch (_: Exception) { 0 } }
            val vis = try { Hijri.maxOdehV(js[0] - 1) } catch (_: Throwable) { Double.NaN }
            RowList.Row4("${Fa.d(m)}. ${Fa.hMonths[m - 1]}", modes.indices.joinToString(" · ") { i -> modes[i].second + " " + FT.jNoYear(js[i]) } +
                (if (!vis.isNaN()) " · رؤیت شب قبل: " + (if (vis >= 5.65) "با چشم" else if (vis >= 2) "با ابزار" else if (vis >= -.96) "دشوار" else "ناممکن") else ""),
                FT.jShort(js[0]), if (m == 9) Theme.GREEN else if (m == 1) Theme.RED else Theme.accent, Theme.TEXT, today in js[0] until js[0] + 30)
        }
        out += FW.card(FW.title("آغاز ماه‌ها (اول ماه)"), RowList(rows, 70f))
        val obs = Observer(PlaceStore.current.lat, PlaceStore.current.lon, PlaceStore.current.elev)
        fun eve(j: Int): String { val s = try { RiseSet.of(Body.SUN, FT.localDate(j), z, obs).set } catch (_: Throwable) { null }; return if (s != null) "از غروب ${FT.hm(s)} " + FT.jLong(j) else FT.jLong(j) }
        val ram = Hijri.monthStart(hy, 9, HijriMode.IRAN)
        val keys = listOf("آغاز رمضان (نخستین روزه)" to FT.jLong(ram), "شب قدر نوزدهم" to eve(ram + 17), "شب قدر بیست‌ویکم" to eve(ram + 19), "شب قدر بیست‌وسوم" to eve(ram + 21),
            "عید فطر" to FT.jLong(Hijri.monthStart(hy, 10, HijriMode.IRAN)), "روز عرفه" to FT.jLong(Hijri.monthStart(hy, 12, HijriMode.IRAN) + 8),
            "عید قربان" to FT.jLong(Hijri.monthStart(hy, 12, HijriMode.IRAN) + 9), "عید غدیر" to FT.jLong(Hijri.monthStart(hy, 12, HijriMode.IRAN) + 17),
            "عاشورا (${Fa.d(hy + 1)})" to FT.jLong(Hijri.monthStart(hy + 1, 1, HijriMode.IRAN) + 9), "اربعین (${Fa.d(hy + 1)})" to FT.jLong(Hijri.monthStart(hy + 1, 2, HijriMode.IRAN) + 19))
        out += FW.card(FW.title("روزها و شب‌های ویژه (${PlaceStore.current.name})"), FW.kv(keys, rowH = 44f))
        out += FW.attribution("سال‌های آینده پیش‌بینی نجومی است (معیار رؤیت عوده)؛ ملاک نهایی اعلام رسمی رؤیت هلال است و ممکن است یک روز تفاوت کند.")
        return out
    }
}

/** Precise differences, live age to the second, leap years, animal years by culture, month/day names in many languages. */
object CalLabPage : FPage() {
    private var tab = 0
    private var ay = 1370; private var am = 1; private var ad = 1; private var ah = 12; private var amin = 0
    private var by = 1405; private var bm = 1; private var bd = 1; private var bh = 0; private var bmin = 0
    private var ly = 0; private var lang = 0
    private val ANIM = listOf("موش", "گاو", "ببر", "خرگوش", "اژدها", "مار", "اسب", "گوسفند", "میمون", "خروس", "سگ", "خوک")
    private val ELEM = listOf("چوب", "آتش", "خاک", "فلز", "آب")
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>(); val z = FT.zone()
        out += FW.hero("آزمایشگاه تقویم", "اختلاف دقیق تا ثانیه، سن زنده، کبیسه، حیوان سال و نام ماه‌ها", "calendar", Theme.accent)
        out += SelChips(listOf("سن دقیق", "اختلاف دو تاریخ", "سال کبیسه", "حیوان سال", "نام ماه‌ها و روزها"), tab) { tab = it; refresh() }
        when (tab) {
            0 -> {
                out += FW.card(FW.field("تاریخ تولد", "${Fa.d(ad)} ${Fa.months[am - 1]} ${Fa.d(ay)}") { FPick.date(app, "تاریخ تولد", 0, ay, am, ad) { y, m, d -> ay = y; am = m; ad = d; refresh() } },
                    FW.field("ساعت تولد", Fa.time(ah, amin), "clock") { FPick.time(app, "ساعت تولد", ah, amin) { h, m -> ah = h; amin = m; refresh() } })
                val birth = FT.midnight(Jalali.toJdn(ay, am, ad), z) + (ah * 60 + amin) * 60000L
                out += GlassCard(Custom(250f) { g, w, h ->
                    val now = System.currentTimeMillis(); val a = Instant.ofEpochMilli(birth).atZone(z); val b = Instant.ofEpochMilli(now).atZone(z)
                    // review 3-L7: before the birth time of day the last day is not complete yet → the Period ends one day earlier
                    var secOfDay = (b.toLocalTime().toSecondOfDay() - a.toLocalTime().toSecondOfDay()).toLong(); val early = secOfDay < 0; if (early) secOfDay += 86400
                    val p = java.time.Period.between(a.toLocalDate(), if (early) b.toLocalDate().minusDays(1) else b.toLocalDate())
                    g.glowText("${Fa.d(p.years)} سال", w / 2, 30f, 30f, Theme.accent, C.a(Theme.accent, .5f), 12f, 0, 2)
                    g.text("${Fa.d(p.months)} ماه و ${Fa.d(p.days)} روز و ${Fa.two((secOfDay / 3600).toInt())}:${Fa.two(((secOfDay % 3600) / 60).toInt())}:${Fa.two((secOfDay % 60).toInt())}", w / 2, 68f, 17f, Theme.TEXT, 0, 1)
                    val tot = (now - birth) / 1000
                    val lines = listOf("کل روزها: " + FT.group(tot / 86400), "کل ساعت‌ها: " + FT.group(tot / 3600), "کل دقیقه‌ها: " + FT.group(tot / 60), "کل ثانیه‌ها: " + FT.group(tot),
                        "سن قمری: " + FT.num((now - birth) / 86400000.0 / 354.367, 2) + " سال", "دور ماه به گرد زمین: " + FT.num((now - birth) / 86400000.0 / 27.3217, 1))
                    for ((i, l) in lines.withIndex()) g.text(l, w - 8f, 100f + i * 24f, 13f, Theme.TEXT2, 1, 0)
                    Ui.ambient()
                }, pad = 12f, glow = Theme.accent)
                val bj = Jalali.toJdn(ay, am, ad); val tj = FT.todayJdn(); val tjd = Jalali.fromJdn(tj)
                val nb = Personal.nextYearly(bj, tj)   // review 3-L7: 30 Esfand → 29 Esfand in common years
                val ages = listOf("عطارد" to 87.969, "زهره" to 224.701, "مریخ" to 686.98, "مشتری" to 4332.59, "زحل" to 10759.22)
                out += FW.card(FW.kv(listOf("روز تولد" to Fa.weekdays[CalMath.weekdaySat0(bj)], "تولد به قمری" to FT.hLong(HijriCache.of(bj)), "تولد به میلادی" to FT.gLong(bj),
                    "تولد بعدی" to "${FT.jLong(nb)} · ${Fa.d(nb - tj)} روز دیگر") + ages.map { (n, p) -> "سن در $n" to FT.num((tj - bj) / p, 2) + " سال" }))
            }
            1 -> {
                out += FW.card(FW.field("از", "${Fa.d(ad)} ${Fa.months[am - 1]} ${Fa.d(ay)} · ${Fa.time(ah, amin)}") { FPick.date(app, "تاریخ آغاز", 0, ay, am, ad) { y, m, d -> ay = y; am = m; ad = d; FPick.time(app, "ساعت آغاز", ah, amin) { h, mi -> ah = h; amin = mi; refresh() } } },
                    FW.field("تا", "${Fa.d(bd)} ${Fa.months[bm - 1]} ${Fa.d(by)} · ${Fa.time(bh, bmin)}") { FPick.date(app, "تاریخ پایان", 0, by, bm, bd) { y, m, d -> by = y; bm = m; bd = d; FPick.time(app, "ساعت پایان", bh, bmin) { h, mi -> bh = h; bmin = mi; refresh() } } })
                val t0 = FT.midnight(Jalali.toJdn(ay, am, ad), z) + (ah * 60 + amin) * 60000L; val t1 = FT.midnight(Jalali.toJdn(by, bm, bd), z) + (bh * 60 + bmin) * 60000L
                val d = kotlin.math.abs(t1 - t0); val s = d / 1000
                val a = Instant.ofEpochMilli(minOf(t0, t1)).atZone(z).toLocalDate(); val b = Instant.ofEpochMilli(maxOf(t0, t1)).atZone(z).toLocalDate(); val p = java.time.Period.between(a, b)
                out += FW.card(FW.title(if (t1 >= t0) "فاصله" else "فاصله (تاریخ دوم پیش از اولی است)"), FW.kv(listOf(
                    "سال، ماه، روز (میلادی)" to "${Fa.d(p.years)} سال، ${Fa.d(p.months)} ماه، ${Fa.d(p.days)} روز",
                    "روز و ساعت" to "${FT.group(s / 86400)} روز و ${Fa.d((s % 86400 / 3600).toInt())} ساعت و ${Fa.d((s % 3600 / 60).toInt())} دقیقه",
                    "هفته" to FT.num(s / 604800.0, 2), "ساعت" to FT.group(s / 3600), "دقیقه" to FT.group(s / 60), "ثانیه" to FT.group(s),
                    "روزهای کاری تقریبی (بدون جمعه)" to FT.group((s / 86400) - (s / 86400) / 7))))
            }
            2 -> {
                if (ly == 0) ly = Jalali.fromJdn(FT.todayJdn()).year
                out += FW.stepper("سال ${Fa.d(ly)} شمسی", "${Fa.d(ly + 621)} میلادی · ${Fa.d(HijriCache.of(Jalali.toJdn(ly, 1, 1)).year)} قمری", { ly--; refresh() }, { ly++; refresh() })
                val jl = Jalali.yearLength(ly) == 366; val gy = ly + 622; val gl = (gy % 4 == 0 && gy % 100 != 0) || gy % 400 == 0
                val hyy = HijriCache.of(Jalali.toJdn(ly, 6, 1)).year; val hl = Hijri.isTabularLeap(hyy)
                val heb = ((7 * (gy + 3761) + 1) % 19) < 7
                out += FW.card(FW.kv(listOf("شمسی ${Fa.d(ly)}" to if (jl) "کبیسه (۳۶۶ روز · اسفند ۳۰ روزه)" else "عادی (۳۶۵ روز)", "میلادی ${Fa.d(gy)}" to if (gl) "کبیسه (۲۹ فوریه)" else "عادی",
                    "قمری جدولی ${Fa.d(hyy)}" to if (hl) "کبیسه (۳۵۵ روز)" else "عادی (۳۵۴ روز)", "عبری ${Fa.d(gy + 3761)}" to if (heb) "کبیسه (۱۳ ماه)" else "عادی (۱۲ ماه)")))
                val next = (ly - 20..ly + 40).filter { Jalali.yearLength(it) == 366 }
                out += FW.card(FW.title("سال‌های کبیسه‌ی شمسی نزدیک"), Label(next.joinToString("، ") { Fa.d(it) }, 14f, Theme.TEXT, 0, 1, 1.9f),
                    FW.note("کبیسه‌ی تقویم رسمی ایران نجومی است: سالی ۳۶۶ روزه می‌شود که لحظه‌ی تحویل سال بعدش پس از ظهر تهران بیفتد؛ معمولاً هر ۴ سال و گاهی ۵ سال یک‌بار."))
            }
            3 -> {
                if (ly == 0) ly = Jalali.fromJdn(FT.todayJdn()).year
                out += FW.stepper("سال ${Fa.d(ly)} شمسی", "${Fa.d(ly + 621)}/${Fa.d(ly + 622)} میلادی", { ly--; refresh() }, { ly++; refresh() })
                val ir = ((ly + 5) % 12 + 12) % 12; val gy = ly + 622; val ch = ((gy - 4) % 12 + 12) % 12; val el = ELEM[(((gy - 4) % 10 + 10) % 10) / 2]
                val IR = listOf("موش (سیچقان‌ئیل)", "گاو (اودئیل)", "پلنگ (پارس‌ئیل)", "خرگوش (توشقان‌ئیل)", "نهنگ (لوی‌ئیل)", "مار (ییلان‌ئیل)", "اسب (یونت‌ئیل)", "گوسفند (قوی‌ئیل)", "میمون (بیچین‌ئیل)", "مرغ (تخاقوی‌ئیل)", "سگ (ایت‌ئیل)", "خوک (تنگوزئیل)")
                val VN = ANIM.toMutableList().also { it[1] = "گاومیش"; it[3] = "گربه" }; val JP = ANIM.toMutableList().also { it[11] = "گراز" }
                val KZ = ANIM.toMutableList().also { it[2] = "پلنگ برفی"; it[4] = "حلزون" }
                out += FW.card(FW.title("حیوان سال"), FW.kv(listOf("ایران (تقویم ترکی-ایرانی، از نوروز)" to IR[ir], "چین (از سال نو چینی در بهمن)" to "${ANIM[ch]} ${el}ی",
                    "ویتنام" to VN[ch], "ژاپن" to JP[ch], "قزاقستان" to KZ[ch], "مغولستان و تبت" to ANIM[ch], "تایلند" to ANIM[ch].replace("اژدها", "مار بزرگ (ناگا)"))),
                    FW.note("در تقویم دوازده‌حیوانی رایج در ایران سال از نوروز آغاز می‌شود و «نهنگ» به‌جای اژدها و «پلنگ» به‌جای ببر آمده است؛ سال نو چینی در اواخر ژانویه تا اواسط فوریه است."))
            }
            else -> {
                val rows = try { Res.text("feat/langnames.tsv").lines().filter { it.isNotBlank() }.map { it.split('\t') } } catch (_: Exception) { emptyList() }
                if (rows.isNotEmpty()) {
                    out += SelChips(rows.map { it[1] }, lang.coerceIn(0, rows.size - 1)) { lang = it; refresh() }
                    val r = rows[lang.coerceIn(0, rows.size - 1)]; val mn = r[3].split('|'); val dn = r[4].split('|')
                    out += FW.card(FW.title("ماه‌های میلادی به ${r[1]}"), FW.kv(mn.mapIndexed { i, n -> Fa.gMonths[i] to n }, rowH = 36f))
                    out += FW.card(FW.title("روزهای هفته به ${r[1]}"), FW.kv(dn.mapIndexed { i, n -> Fa.weekdays[i] to n }, rowH = 36f))
                    out += FW.attribution("منبع نام‌ها: پایگاه داده‌ی CLDR یونیکد.")
                }
                out += FW.card(FW.title("نام ماه‌ها در تقویم‌های دیگر"), FW.kv(listOf(
                    "ماه‌های اوستایی/زرتشتی" to "فروردین، اردیبهشت، خرداد، تیر، امرداد، شهریور، مهر، آبان، آذر، دی، بهمن، اسفند",
                    "ماه‌های سریانی (شام و عراق)" to "کانون‌الثانی، شباط، آذار، نیسان، ایار، حزیران، تموز، آب، ایلول، تشرین‌الاول، تشرین‌الثانی، کانون‌الاول",
                    "ماه‌های افغانستان (برجی)" to "حمل، ثور، جوزا، سرطان، اسد، سنبله، میزان، عقرب، قوس، جدی، دلو، حوت",
                    "ماه‌های کردی" to "خاکه‌لێوه، گوڵان، جۆزەردان، پووشپەڕ، گەلاوێژ، خەرمانان، ڕەزبەر، گەڵاڕێزان، سەرماوەز، بەفرانبار، ڕێبەندان، ڕەشەمێ",
                    "ماه‌های عبری" to "تیشری، حشوان، کسلو، طبت، شباط، آذار، نیسان، ایار، سیوان، تموز، آب، ایلول"), rowH = 64f))
            }
        }
        return out
    }
}

/** Three calendars side by side: the same month in Jalali, Hijri and Gregorian, with a shared selected day. */
object SideBySidePage : FPage() {
    private var sel = 0; private var base = 0
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>(); val today = FT.todayJdn()
        if (sel == 0) sel = today; if (base == 0) base = today
        out += FW.hero("تقویم‌ها در کنار هم", "شمسی، قمری و میلادی هم‌زمان", "calendar", Theme.accent)
        val j = Jalali.fromJdn(base)
        out += FW.stepper("${Fa.months[j.month - 1]} ${Fa.d(j.year)}", null, { base = Jalali.toJdn(if (j.month == 1) j.year - 1 else j.year, if (j.month == 1) 12 else j.month - 1, 1); refresh() },
            { base = Jalali.toJdn(if (j.month == 12) j.year + 1 else j.year, if (j.month == 12) 1 else j.month + 1, 1); refresh() })
        val js = Jalali.toJdn(j.year, j.month, 1); val jl = Jalali.toJdn(if (j.month == 12) j.year + 1 else j.year, if (j.month == 12) 1 else j.month + 1, 1) - js
        out += GlassCard(Custom(64f + 6 * 54f) { g, w, h ->
            val cw = w / 7f; val head = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")
            for (i in 0 until 7) g.text(head[i], w - cw * i - cw / 2, 12f, 12f, if (i == 6) Theme.RED else Theme.TEXT3, 0, 1)
            val off = CalMath.weekdaySat0(js)
            for (d in 0 until jl) {
                val k = d + off; val col = k % 7; val row = k / 7; val x = w - cw * col - cw; val y = 28f + row * 54f; val jd = js + d
                val hh = HijriCache.of(jd); val gg = CalMath.jdnToGregorian(jd)
                if (jd == sel) g.rrect(x + 2f, y, cw - 4f, 50f, 12f, C.a(Theme.accent, .25f)); if (jd == today) g.strokeRRect(x + 2f, y, cw - 4f, 50f, 12f, 1.5f, Theme.accent)
                g.text(Fa.d(d + 1), x + cw / 2, y + 15f, 16f, if (col == 6) Theme.RED else Theme.TEXT, 0, 2)
                g.text(Fa.d(hh.day), x + cw - 6f, y + 38f, 10f, 0xFF5CF29A.toInt(), 1, 1)
                g.text(gg[2].toString().let { if (Fa.persian) Fa.d(it) else it }, x + 6f, y + 38f, 10f, 0xFF5CB8FF.toInt(), -1, 1)
            }
        }.also { n -> n.onTapAt = { x, y -> val cw = n.w / 7f; val col = ((n.w - x) / cw).toInt(); val row = ((y - 28f) / 54f).toInt(); val d = row * 7 + col - CalMath.weekdaySat0(js); if (d in 0 until jl) { sel = js + d; refresh() } } }, pad = 10f)
        val hs = HijriCache.of(sel); val gs = CalMath.jdnToGregorian(sel)
        out += FW.card(FW.title("روز انتخاب‌شده"), FW.kv(listOf("شمسی" to FT.jLong(sel), "قمری" to FT.hLong(hs), "میلادی" to FT.gLong(sel),
            "زرتشتی (فصلی)" to try { val f = AncientCal.fasli(sel); if (f.second == 0) "${AncientCal.GATHA.getOrElse(f.third - 1) { "" }} · سال ${Fa.d(f.first)}" else "روز ${AncientCal.ZDAY[f.third - 1]} از ماه ${Fa.months[f.second - 1]} ${Fa.d(f.first)}" } catch (_: Throwable) { "—" }, "روز ژولینی" to FT.group(sel.toLong()))))
        out += Row(listOf(Label("● عدد سبز: روز قمری", 11.5f, 0xFF5CF29A.toInt(), 1, 1), Label("● عدد آبی: روز میلادی", 11.5f, 0xFF5CB8FF.toInt(), 1, 1)), gap = 8f)
        return out
    }
}

/** Status-bar / AOD day icon designer. */
object StatusIconPage : FPage() {
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>(); val kv = app.s.kv; val shape = kv.int("notif.iconShape", 10)
        out += FW.hero("نماد تاریخ در نوار وضعیت", "همین نماد در صفحه‌ی همیشه‌روشن (AOD) هم دیده می‌شود", "bell", Theme.accent)
        // v8: packaged vector styles (crisp at every size; the system tints them white/black for light/dark bars)
        val stl = kv.int("notif.iconStyle", 4); val dg = kv.int("notif.iconDigits", 0)
        val names = listOf("عدد پررنگ", "عدد نیم‌پررنگ", "عدد معمولی", "حلقه و عدد", "دایره‌ی توپر", "مربع گرد توپر", "شکل‌های پویا", "فقط نماد برنامه")
        val dd = Jalali.fromJdn(FT.todayJdn()).day; val faD = when (dg) { 1 -> true; 2 -> false; else -> Fa.persian }
        val txt = if (faD) Fa.d(dd) else dd.toString()
        out += FW.card(FW.title("سبک نماد", "روی هر کدام بزنید · پیش‌نمایش روی نوار روشن و تیره"), Custom(2 * 112f) { g, w, _ ->
            val cw = w / 4
            for (i in names.indices) { val c = i % 4; val r = i / 4; val x = w - (c + 1) * cw; val y = r * 112f
                if (i == stl) g.rrect(x + 3f, y + 2f, cw - 6f, 106f, 16f, C.a(Theme.accent, .22f))
                for ((k, bgc) in listOf(0xFF111111.toInt(), 0xFFF1F1F1.toInt()).withIndex()) {
                    val fg = if (k == 0) -1 else 0xFF111111.toInt(); val bx = x + cw / 2 - 40f + k * 42f; val by = y + 10f
                    g.rrect(bx, by, 38f, 38f, 10f, bgc); val cx = bx + 19f; val cy = by + 19f
                    when (i) {
                        0, 1, 2 -> g.text(txt, cx, cy, 20f, fg, 0, if (i == 0) 2 else if (i == 1) 1 else 0)
                        3 -> { g.strokeCircle(cx, cy, 13f, 2f, fg); g.text(txt, cx, cy, 12f, fg, 0, 2) }
                        4 -> { g.circle(cx, cy, 14f, fg); g.text(txt, cx, cy, 13f, bgc, 0, 2) }
                        5 -> { g.rrect(cx - 14f, cy - 14f, 28f, 28f, 8f, fg); g.text(txt, cx, cy, 13f, bgc, 0, 2) }
                        6 -> { g.strokeRRect(cx - 13f, cy - 13f, 26f, 26f, 6f, 1.6f, fg); g.text(txt, cx, cy + 2f, 11f, fg, 0, 2); g.rect(cx - 13f, cy - 13f, 26f, 6f, fg) }
                        else -> { g.circle(cx - 2f, cy, 10f, fg); g.circle(cx + 3f, cy - 3f, 9f, bgc) }
                    } }
                g.text(names[i], x + cw / 2, y + 66f, 10.5f, if (i == stl) Theme.accent else Theme.TEXT2, 0, if (i == stl) 2 else 0) }
        }.also { nd -> nd.onTapAt = { x, y -> val cw = nd.w / 4; val i = (y / 112f).toInt() * 4 + ((nd.w - x) / cw).toInt(); if (i in names.indices) { kv.put("notif.iconStyle", i); app.host.refreshNotification(); refresh() } } },
            FW.title("ارقام نماد"), SelChips(listOf("مانند برنامه", "فارسی ۲۸", "انگلیسی 28"), dg) { kv.put("notif.iconDigits", it); app.host.refreshNotification(); refresh() },
            FW.note("نکته: اندروید نماد نوار وضعیت را همیشه تک‌رنگ (سفید یا سیاه، بسته به نوار) نشان می‌دهد؛ رنگ و قلم دلخواه در نوار وضعیت ممکن نیست، ولی شکل، وزن قلم و ارقام قابل انتخاب است. «شکل‌های پویا» همان شکل‌های قبلی است که در پایین انتخاب می‌شود.", 1))
        if (stl != 6) return out.also { it += FW.note("برای شکل‌های بیشتر، «شکل‌های پویا» را انتخاب کنید.", 1) }
        val n = StatusIcon.NAMES.size; val cols = 4
        out += GlassCard(Custom(((n + cols - 1) / cols) * 96f) { g, w, _ ->
            val cw = w / cols; val day = Jalali.fromJdn(FT.todayJdn())
            for (i in 0 until n) { val c = i % cols; val r = i / cols; val x = w - (c + 1) * cw; val y = r * 96f
                if (i == shape) g.rrect(x + 4f, y + 2f, cw - 8f, 90f, 16f, C.a(Theme.accent, .2f))
                g.rrect(x + cw / 2 - 26f, y + 10f, 52f, 52f, 12f, 0xFF000000.toInt())
                StatusIcon.draw(g, x + cw / 2 - 20f, y + 16f, 40f, i, Fa.d(day.day), -1, 0xFF000000.toInt(), Fa.d(day.month))
                g.text(StatusIcon.NAMES[i], x + cw / 2, y + 78f, 10f, if (i == shape) Theme.accent else Theme.TEXT2, 0, if (i == shape) 1 else 0) }
        }.also { nd -> nd.onTapAt = { x, y -> val cw = nd.w / cols; val i = (y / 96f).toInt() * cols + ((nd.w - x) / cw).toInt(); if (i in 0 until n) { kv.put("notif.iconShape", i); app.host.refreshNotification(); refresh() } } }, pad = 10f)
        out += FW.card(FW.title("منبع نماد"), SelChips(listOf("وکتور داخلی (پیشنهادی)", "رسم پویا"), kv.int("notif.iconSrc", 0)) { kv.put("notif.iconSrc", it); app.host.refreshNotification(); refresh() },
            FW.note("در وان‌یوآی ۹ / اندروید ۱۷ نماد وکتوری بسته‌بندی‌شده برای «فقط عدد» و «دایره توخالی» مطمئن‌ترین حالت است؛ شکل‌های دیگر با بیت‌مپ تک‌رنگ (Icon.createWithBitmap) پویا کشیده می‌شوند.", 1))
        out += FW.textCard("نمایش روی صفحه‌ی همیشه‌روشن (AOD) گلکسی", listOf(
            "اندروید اجازه نمی‌دهد برنامه‌ها مستقیماً روی AOD چیزی بکشند؛ اما نماد اعلان دائمی تاریخ (همین عدد) روی AOD نمایش داده می‌شود.",
            "در گوشی سامسونگ: تنظیمات ← صفحه‌ی قفل و AOD ← Always On Display ← «نمایش اعلان‌ها» را روشن و حالت «نمادها» را انتخاب کنید. اعلان دائمی تاریخ هم باید روشن باشد."), badge = false)
        return out
    }
}

/** Iranian history calendars: Sacred Defense & contemporary events, dynasties, battles. */
object IranHistoryPage : FPage() {
    var tab = 0
    class H(val y: String, val t: String, val note: String = "")
    val DYN = listOf(H("۳۲۰۰ تا ۵۳۹ پ.م", "تمدن ایلام", "شوش، انشان و هفت‌تپه؛ آغاز تقریبی"), H("۶۷۸ تا ۵۴۹ پ.م", "ماد", "پایتخت: هگمتانه"), H("۵۵۰ تا ۳۳۰ پ.م", "هخامنشی", "کوروش، داریوش، خشایارشا"),
        H("۳۱۲ تا ۱۴۱ پ.م", "سلوکی", "جانشینان اسکندر؛ دوره‌ی فرمانروایی در ایران"), H("۲۴۷ پ.م تا ۲۲۴ م", "اشکانی (پارتی)", "تیسفون، نسا"), H("۲۲۴ تا ۶۵۱ م", "ساسانی", "اردشیر بابکان تا یزدگرد سوم"),
        H("۸۲۱ تا ۸۷۳ م", "طاهریان", "خراسان"), H("۸۶۱ تا ۱۰۰۳ م", "صفاریان", "یعقوب لیث، سیستان"), H("۸۱۹ تا ۹۹۹ م", "سامانیان", "بخارا؛ رودکی و فردوسی"),
        H("۹۳۰ تا ۱۰۹۰ م", "زیاریان", "گرگان و طبرستان"), H("۹۳۴ تا ۱۰۶۲ م", "آل‌بویه", "شیراز، ری، بغداد"), H("۹۷۷ تا ۱۱۸۶ م", "غزنویان", "سلطان محمود"),
        H("۱۰۳۷ تا ۱۱۹۴ م", "سلجوقیان", "طغرل، ملکشاه، خواجه نظام‌الملک"), H("۱۰۷۷ تا ۱۲۳۱ م", "خوارزمشاهیان", "حمله‌ی مغول"), H("۱۲۵۶ تا ۱۳۳۵ م", "ایلخانان", "هلاکو، غازان، رصدخانه‌ی مراغه"),
        H("۱۳۷۰ تا ۱۵۰۷ م", "تیموریان", "سمرقند و هرات"), H("۱۳۷۴ تا ۱۴۶۸ م", "قراقویونلو", "تبریز"), H("۱۳۷۸ تا ۱۵۰۳ م", "آق‌قویونلو", "اوزون حسن"),
        H("۱۵۰۱ تا ۱۷۳۶ م", "صفویه", "شاه اسماعیل، شاه عباس؛ تشیع مذهب رسمی"), H("۱۷۳۶ تا ۱۷۹۶ م", "افشاریه", "نادرشاه"), H("۱۷۵۱ تا ۱۷۹۴ م", "زندیه", "کریم‌خان، شیراز"),
        H("۱۷۸۹ تا ۱۹۲۵ م", "قاجار", "انقلاب مشروطه ۱۲۸۵ ش"), H("۱۳۰۴ تا ۱۳۵۷ ش", "پهلوی", "رضاشاه و محمدرضاشاه"), H("۱۳۵۷ ش تاکنون", "جمهوری اسلامی", "انقلاب ۲۲ بهمن ۱۳۵۷"))
    /** v11: hand-shortened titles «short · detail» for the long event names (the detail goes to the subtitle; nothing is dropped). */
    val SHORT = mapOf(
        "شهادت رهبر انقلاب اسلامی آیت‌الله سید علی خامنه‌ای و آغاز جنگ ۱۴۰۴" to ("شهادت آیت‌الله خامنه‌ای" to "رهبر انقلاب اسلامی؛ آغاز جنگ ۱۴۰۴"),
        "حمله‌ی ناو آمریکایی وینسنس به هواپیمای مسافربری ایران‌ایر" to ("حمله‌ی وینسنس به هواپیمای ایران‌ایر" to "ناو آمریکایی، پرواز مسافربری"),
        "حمله‌ی آمریکا به تأسیسات هسته‌ای فردو، نطنز و اصفهان" to ("حمله‌ی آمریکا به تأسیسات هسته‌ای" to "فردو، نطنز و اصفهان"),
        "شهادت رئیس‌جمهور سید ابراهیم رئیسی و همراهان" to ("شهادت رئیس‌جمهور رئیسی" to "سید ابراهیم رئیسی و همراهان"),
        "روز ایمنی در برابر زلزله · سالروز زلزله‌ی بم" to ("روز ایمنی در برابر زلزله" to "سالروز زلزله‌ی بم"),
        "انتخاب آیت‌الله سید مجتبی خامنه‌ای به رهبری" to ("انتخاب رهبر انقلاب" to "آیت‌الله سید مجتبی خامنه‌ای"),
        "آغاز جنگ ۱۲ روزه با حمله‌ی رژیم صهیونیستی" to ("آغاز جنگ ۱۲ روزه" to "با حمله‌ی رژیم صهیونیستی"),
        "حمله‌ی موشکی سپاه به پایگاه عین‌الاسد" to ("حمله‌ی موشکی به عین‌الاسد" to "سپاه پاسداران"),
        "شهادت سردار مهدی باکری در عملیات بدر" to ("شهادت سردار مهدی باکری" to "در عملیات بدر"),
        "حمله‌ی موشکی ایران به پایگاه العدید" to ("حمله‌ی موشکی به العدید" to "پایگاه آمریکا در قطر"),
        "پایان جنگ ۱۲ روزه و برقراری آتش‌بس" to ("پایان جنگ ۱۲ روزه" to "برقراری آتش‌بس"),
        "عملیات طریق‌القدس و آزادسازی بستان" to ("عملیات طریق‌القدس" to "آزادسازی بستان"),
        "پایان جنگ تحمیلی و برقراری آتش‌بس" to ("پایان جنگ تحمیلی" to "برقراری آتش‌بس"),
        "آغاز جنگ تحمیلی عراق علیه ایران" to ("آغاز جنگ تحمیلی" to "حمله‌ی عراق به ایران"),
        "آغاز عملیات والفجر ۸ و فتح فاو" to ("عملیات والفجر ۸" to "فتح فاو"),
        "زادروز نیما یوشیج، پدر شعر نو" to ("زادروز نیما یوشیج" to "پدر شعر نو"),
        "برقراری آتش‌بس موقت جنگ ۱۴۰۴" to ("آتش‌بس موقت جنگ ۱۴۰۴" to "برقراری آتش‌بس"))
    val BATTLES = listOf(H("۵۳۹ پ.م", "فتح بابل به دست کوروش", "صدور منشور کوروش"), H("۴۹۰ پ.م", "نبرد ماراتن", "داریوش در برابر آتن"), H("۴۸۰ پ.م", "نبرد ترموپیل و سالامیس", "لشکرکشی خشایارشا"),
        H("۴۷۹ پ.م", "نبرد پلاته", ""), H("۳۳۴ پ.م", "نبرد گرانیکوس", "آغاز حمله‌ی اسکندر"), H("۳۳۳ پ.م", "نبرد ایسوس", "داریوش سوم"), H("۳۳۱ پ.م", "نبرد گوگمل (گوگمل)", "سقوط هخامنشیان"),
        H("۵۳ پ.م", "نبرد حران (کاره)", "پیروزی سورنا بر کراسوس رومی"), H("۲۶۰ م", "نبرد ادسا", "اسارت والرین به دست شاپور یکم"), H("۶۳۶ م", "نبرد قادسیه", ""),
        H("۶۴۲ م", "نبرد نهاوند (فتح‌الفتوح)", "پایان ساسانیان"), H("۱۲۱۹ تا ۱۲۲۱ م", "حمله‌ی مغول به ایران", ""), H("۱۵۱۴ م", "نبرد چالدران", "شاه اسماعیل و سلطان سلیم"),
        H("۱۶۲۲ م", "بازپس‌گیری هرمز از پرتغال", "شاه عباس و امام‌قلی‌خان"), H("۱۷۳۹ م", "نبرد کرنال", "نادرشاه در هند"), H("۱۸۱۳ م", "عهدنامه‌ی گلستان", "جنگ‌های ایران و روس"),
        H("۱۸۲۸ م", "عهدنامه‌ی ترکمانچای", ""), H("۱۳۵۹ تا ۱۳۶۷ ش", "جنگ تحمیلی (دفاع مقدس)", "۳۱ شهریور ۱۳۵۹ تا ۲۹ مرداد ۱۳۶۷"),
        H("۲۳ خرداد تا ۳ تیر ۱۴۰۴ ش", "جنگ ۱۲ روزه", "حمله‌ی اسرائیل و سپس آمریکا؛ آتش‌بس ۳ تیر ۱۴۰۴"), H("از ۹ اسفند ۱۴۰۴ ش", "جنگ ۱۴۰۴/۱۴۰۵ (جنگ ۲۰۲۶)", "حمله‌ی آمریکا و اسرائیل؛ آتش‌بس موقت ۱۹ فروردین ۱۴۰۵"))
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += FW.hero("تقویم تاریخ ایران", "معاصر، سلسله‌ها، نبردها", "book", 0xFFFFB74D.toInt())
        out += SelChips(listOf("دفاع مقدس و معاصر", "سلسله‌های ایران", "نبردها و پیمان‌ها"), tab) { tab = it; refresh() }
        when (tab) {
            0 -> { val today = FT.todayJdn(); val jy = Jalali.fromJdn(today).year
                val list = ExtraEvents.list.filter { it.cal == "solar" }.map { e -> var j = Jalali.toJdn(jy, e.month, e.day); if (j < today) j = Jalali.toJdn(jy + 1, e.month, e.day); j to e }.sortedBy { it.first }
                // v11: the year moves from the title «(۱۳۸۲ ه‍.ش)» to the subtitle date; titles stay on one line (RowList.oneLine)
                val yr = Regex("\\s*\\(([۰-۹0-9]{3,4})\\s*ه[\u200D]?\\.?ش\\)\\s*$")
                out += FW.card(RowList(list.map { (j, e) ->
                    val m = yr.find(e.title); val full = if (m != null) e.title.substring(0, m.range.first).trim() else e.title
                    val sh = SHORT[full]; val title = sh?.first ?: full
                    val yTxt = m?.groupValues?.get(1)?.let { " " + Fa.d(it) } ?: ""
                    val nb = { x: String -> x.replace(' ', '\u00A0') }   // a date / a category never breaks inside
                    RowList.Row4(title, (if (sh != null) sh.second + "\n" else "") + nb("${Fa.d(e.day)} ${Fa.months[e.month - 1]}$yTxt") + " · " + nb(EvCat.names[e.cat]), if (j == today) "امروز" else "${Fa.d(j - today)} روز", EvCat.colors[e.cat], Theme.TEXT3, j == today) }, 62f, oneLine = true))
                out += FW.attribution("سالگرد رویدادها بر پایه‌ی منابع خبری و دانشنامه‌ای؛ مناسبت‌های رسمی تقویم کشور در بخش «مناسبت‌ها» آمده است.") }
            // v11: dates move to the subtitle (a long range «۳۲۰۰ تا ۵۳۹ پ.م» next to a title forced two lines); one-line titles
            1 -> out += FW.card(RowList(DYN.map { RowList.Row4(it.t, listOf(it.y.replace(' ', '\u00A0'), it.note).filter { s -> s.isNotEmpty() }.joinToString(" · "), null, 0xFFFFB74D.toInt(), Theme.TEXT2) }, 58f, oneLine = true))
            else -> out += FW.card(RowList(BATTLES.map { RowList.Row4(it.t, listOf(it.y.replace(' ', '\u00A0'), it.note).filter { s -> s.isNotEmpty() }.joinToString(" · "), null, 0xFFFF8A65.toInt(), Theme.TEXT2) }, 58f, oneLine = true))
        }
        return out
    }
}

