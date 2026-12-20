package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.cal.*
import ir.nojum.calendar.gfx.ui.*

/** convert-date: Jalali ↔ Gregorian ↔ Hijri (method choice), weekday, day difference, age. */
object DatePage : FPage() {
    var tab = 0
    var src = 0
    var jdn = 0
    var mode = HijriMode.IRAN
    var a = 0; var b = 0
    var birth = 0

    override fun onOpen(app: NojumApp) {
        PlaceStore.init(app.s)
        val t = FT.todayJdn()
        if (jdn == 0) jdn = t; if (a == 0) a = t; if (b == 0) b = Jalali.nowruzJdn(Jalali.fromJdn(t).year + 1)
        if (birth == 0) birth = Jalali.toJdn(1370, 1, 1)
    }

    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += TabBar(listOf("تبدیل تاریخ", "فاصله دو تاریخ", "محاسبه سن"), tab) { tab = it; refresh() }
        when (tab) { 0 -> convert(app, out); 1 -> diff(app, out); else -> age(app, out) }
        return out
    }

    private fun srcText(j: Int): String = when (src) {
        1 -> FT.gLong(j); 2 -> FT.hLong(HijriCache.of(j, mode)); else -> FT.jShort(j)
    }

    private fun pickSrc(app: NojumApp) {
        when (src) {
            1 -> { val g = CalMath.jdnToGregorian(jdn); FPick.date(app, "تاریخ میلادی", 1, g[0], g[1], g[2]) { y, m, d -> jdn = CalMath.gregorianToJdn(y, m, clampDay(d, CalMath.gregorianMonthLength(y, m))); refresh() } }
            2 -> { val h = HijriCache.of(jdn, mode); FPick.date(app, "تاریخ قمری (${hijriModeName(mode)})", 2, h.year, h.month, h.day) { y, m, d ->
                jdn = try { Hijri.toJdn(y, m, clampDay(d, Hijri.monthLength(y, m, mode)), mode) } catch (_: Exception) { jdn }; refresh() } }
            else -> { val j = Jalali.fromJdn(jdn); FPick.date(app, "تاریخ شمسی", 0, j.year, j.month, j.day) { y, m, d -> jdn = Jalali.toJdn(y, m, clampDay(d, Jalali.monthLength(y, m))); refresh() } }
        }
    }

    private fun convert(app: NojumApp, out: ArrayList<Node>) {
        val j = Jalali.fromJdn(jdn); val g = CalMath.jdnToGregorian(jdn); val h = HijriCache.of(jdn, mode); val wd = CalMath.weekdaySat0(jdn)
        out += FW.card(FW.title("تاریخ مبدأ", "تقویم مبدأ را برگزینید و تاریخ را با چرخ‌ها تنظیم کنید"),
            SelChips(listOf("شمسی", "میلادی", "قمری"), src) { src = it; refresh() },
            FW.field("تاریخ ${listOf("شمسی", "میلادی", "قمری")[src]}", srcText(jdn)) { pickSrc(app) },
            FW.pills(listOf("امروز" to { jdn = FT.todayJdn(); refresh() }, "روز قبل" to { jdn--; refresh() }, "روز بعد" to { jdn++; refresh() })))
        val holiday = Events.isHoliday(jdn, mode)
        out += GlassCard(Custom(276f) { gg, w, hh ->
            gg.radial(w / 2, 50f, 120f, intArrayOf(C.a(Theme.accent, .22f), C.a(Theme.accent, 0f)))
            gg.glowText(Fa.weekdays[wd], w / 2, 34f, 26f, if (holiday) Theme.RED else Theme.accent, C.a(if (holiday) Theme.RED else Theme.accent, .6f), 12f, 0, 2)
            if (jdn == FT.todayJdn()) gg.text("امروز", w / 2, 66f, 11.5f, Theme.TEXT3, 0, 1)
            val rows = listOf(Triple("هجری شمسی", "${Fa.d(j.day)} ${Fa.months[j.month - 1]} ${Fa.d(j.year)}", Theme.accent),
                Triple("میلادی", "${Fa.d(g[2])} ${Fa.gMonths[g[1] - 1]} ${Fa.d(g[0])}", Theme.accent2),
                Triple("هجری قمری", "${Fa.d(h.day)} ${Fa.hMonths[h.month - 1]} ${Fa.d(h.year)}", FW.VIOLET))
            for ((i, r) in rows.withIndex()) {
                val y = 84f + i * 58f
                gg.rrect(0f, y, w, 50f, 16f, C.a(r.third, .10f)); gg.strokeRRect(.5f, y + .5f, w - 1, 49f, 16f, 1f, C.a(r.third, .35f))
                gg.rrect(w - 6f, y + 12f, 4f, 26f, 2f, r.third)
                gg.text(r.first, w - 18f, y + 25f, 12.5f, Theme.TEXT2, 1, 0)
                gg.text(r.second, 14f, y + 25f, 18f, Theme.TEXT, -1, 2)
            }
            val numeric = "${Fa.d(j.year)}/${Fa.two(j.month)}/${Fa.two(j.day)}   ·   ${Fa.d(g[0])}/${Fa.two(g[1])}/${Fa.two(g[2])}   ·   ${Fa.d(h.year)}/${Fa.two(h.month)}/${Fa.two(h.day)}"
            gg.text(gg.ellip(numeric, w, 11.5f), w / 2, hh - 8f, 11.5f, Theme.TEXT3, 0, 0)
        }, pad = 16f, glow = Theme.accent)
        out += FW.card(FW.title("روش تقویم قمری", if (mode == HijriMode.IRAN && !Hijri.isIranMonthOfficial(h.year, h.month)) "این ماه هنوز در تقویم رسمی منتشر نشده؛ پیش‌بینی رؤیت هلال" else null),
            SelChips(HIJRI_MODES.map { it.second }, HIJRI_MODES.indexOfFirst { it.first == mode }) { mode = HIJRI_MODES[it].first; refresh() })
        val nowruz = Jalali.nowruzJdn(j.year + 1)
        val diffToday = jdn - FT.todayJdn()
        out += FW.tiles(listOf(
            Triple("روز سال", "${Fa.d(j.dayOfYear)} از ${Fa.d(Jalali.yearLength(j.year))}", Theme.accent),
            Triple("تا نوروز", "${Fa.d(nowruz - jdn)} روز", Theme.GREEN),
            Triple("فاصله تا امروز", if (diffToday == 0) "امروز" else "${Fa.d(Math.abs(diffToday))} روز ${if (diffToday > 0) "بعد" else "پیش"}", Theme.accent2),
            Triple("برج", CalText.ZODIAC_MONTHS_FA[j.month - 1], FW.VIOLET),
            Triple("فصل", seasonOf(j.month), FW.BLUE),
            Triple("سال شمسی", if (Jalali.isLeap(j.year)) "کبیسه" else "عادی", FW.AMBER),
            Triple("روز ژولیانی", Fa.d(jdn), Theme.TEXT2),
            Triple("روز ماه قمری", "${Fa.d(h.day)} از ${Fa.d(HijriCache.monthLength(jdn, mode))}", FW.VIOLET),
            Triple("سال میلادی", if (CalMath.isGregorianLeap(g[0])) "کبیسه" else "عادی", Theme.accent2),
        ), 3, 66f, 14.5f)
        val occ = try { Events.forJdn(jdn, mode) } catch (_: Exception) { emptyList() }
        if (occ.isNotEmpty()) out += FW.card(FW.title("مناسبت‌های این روز"), RowList(occ.map { RowList.Row4(it.title, typeName(it.type), if (it.holiday) "تعطیل" else null, typeColor(it), Theme.RED) }), gap = 6f)
    }

    private fun diff(app: NojumApp, out: ArrayList<Node>) {
        out += FW.card(FW.title("دو تاریخ شمسی را برگزینید"),
            FW.field("از تاریخ", FT.jLong(a)) { val j = Jalali.fromJdn(a); FPick.date(app, "از تاریخ", 0, j.year, j.month, j.day) { y, m, d -> a = Jalali.toJdn(y, m, clampDay(d, Jalali.monthLength(y, m))); refresh() } },
            FW.field("تا تاریخ", FT.jLong(b), "clock", Theme.accent2) { val j = Jalali.fromJdn(b); FPick.date(app, "تا تاریخ", 0, j.year, j.month, j.day) { y, m, d -> b = Jalali.toJdn(y, m, clampDay(d, Jalali.monthLength(y, m))); refresh() } },
            FW.pills(listOf("امروز ← " to { a = FT.todayJdn(); refresh() }, "جابه‌جایی" to { val t = a; a = b; b = t; refresh() }, "تا نوروز" to { a = FT.todayJdn(); b = Jalali.nowruzJdn(Jalali.fromJdn(a).year + 1); refresh() })))
        val lo = minOf(a, b); val hi = maxOf(a, b); val n = hi - lo
        val ag = DateDiff.age(Jalali.fromJdn(lo), Jalali.fromJdn(hi))
        out += GlassCard(Custom(150f) { g, w, h ->
            g.radial(w / 2, h / 2, 140f, intArrayOf(C.a(Theme.accent2, .25f), C.a(Theme.accent2, 0f)))
            g.glowText(Fa.d(n), w / 2, 56f, 54f, Theme.accent, C.a(Theme.accent, .6f), 16f, 0, 2)
            g.text("روز فاصله" + if (a > b) " (تاریخ دوم پیش از اولی است)" else "", w / 2, 104f, 14f, Theme.TEXT2, 0, 1)
            g.text("${Fa.d(ag.years)} سال و ${Fa.d(ag.months)} ماه و ${Fa.d(ag.days)} روز", w / 2, 132f, 14f, Theme.TEXT, 0, 2)
        }, pad = 14f, glow = Theme.accent2)
        var work = -1
        if (n <= 3700) { work = 0; for (x in lo until hi) if (CalMath.weekdaySat0(x) != 6 && !Events.isOfficialHoliday(x)) work++ }
        out += FW.tiles(listOf(
            Triple("هفته", "${Fa.d(n / 7)} هفته و ${Fa.d(n % 7)} روز", Theme.accent),
            Triple("ماه (تقریبی)", FT.num(n / 30.436875, 1), Theme.accent2),
            Triple("ساعت", Fa.d(n.toLong() * 24), FW.BLUE),
            Triple("روز کاری", if (work >= 0) Fa.d(work) else "—", Theme.GREEN),
            Triple("جمعه‌ها", Fa.d((lo until hi).count { CalMath.weekdaySat0(it) == 6 }), Theme.RED),
            Triple("ماه قمری", FT.num(n / 29.530589, 1), FW.VIOLET)), 3, 66f, 14.5f)
        out += FW.note("روز کاری: بدون جمعه‌ها و تعطیلات رسمی، روز پایانی شمرده نمی‌شود.", 0)
    }

    private fun age(app: NojumApp, out: ArrayList<Node>) {
        val today = FT.todayJdn()
        out += FW.card(FW.title("تاریخ تولد", "به تقویم شمسی"),
            FW.field("تاریخ تولد", FT.jLong(birth), "star") { val j = Jalali.fromJdn(birth); FPick.date(app, "تاریخ تولد", 0, j.year, j.month, j.day) { y, m, d -> birth = Jalali.toJdn(y, m, clampDay(d, Jalali.monthLength(y, m))); refresh() } })
        if (birth > today) { out += FW.errorCard("تاریخ تولد در آینده است", "تاریخی پیش از امروز برگزینید."); return }
        val ag = DateDiff.age(Jalali.fromJdn(birth), Jalali.fromJdn(today))
        val bj = Jalali.fromJdn(birth)
        out += GlassCard(Custom(200f) { g, w, h ->
            val cx = w / 2; val cy = 92f
            val frac = 1f - ag.daysToNextBirthday / 365f
            g.strokeCircle(cx, cy, 74f, 8f, 0x14FFFFFF)
            g.strokeArc(cx, cy, 74f, -90f, 360f * frac, 8f, Theme.accent)
            g.radial(cx, cy, 70f, intArrayOf(C.a(Theme.accent, .18f), C.a(Theme.accent, 0f)))
            g.glowText(Fa.d(ag.years), cx, cy - 8f, 50f, Theme.TEXT, C.a(Theme.accent, .6f), 14f, 0, 2)
            g.text("سال", cx, cy + 32f, 13f, Theme.TEXT2, 0, 1)
            g.text("${Fa.d(ag.years)} سال و ${Fa.d(ag.months)} ماه و ${Fa.d(ag.days)} روز", cx, h - 14f, 15f, Theme.accent, 0, 2)
        }, pad = 14f, glow = Theme.accent)
        out += FW.tiles(listOf(
            Triple("تا تولد بعدی", if (ag.daysToNextBirthday == 0) "امروز!" else "${Fa.d(ag.daysToNextBirthday)} روز", Theme.GREEN),
            Triple("روز تولد", Fa.weekdays[ag.bornWeekday], Theme.accent2),
            Triple("سن قمری", "${Fa.d(ag.hijriYears)} سال", FW.VIOLET),
            Triple("کل روزها", Fa.d(ag.totalDays), Theme.accent),
            Triple("کل هفته‌ها", Fa.d(ag.totalWeeks), FW.BLUE),
            Triple("کل ماه‌ها", Fa.d(ag.totalMonths), FW.AMBER),
            Triple("برج تولد", CalText.ZODIAC_MONTHS_FA[bj.month - 1], FW.VIOLET),
            Triple("فصل تولد", seasonOf(bj.month), Theme.GREEN),
            Triple("تاریخ میلادی", FT.gLong(birth), Theme.accent2)), 3, 66f, 14f)
        out += FW.card(FW.kv(listOf("تولد به قمری" to FT.hLong(HijriCache.of(birth, HijriMode.IRAN)), "تولد به میلادی" to FT.gLong(birth),
            "ساعت‌های زندگی (تقریبی)" to Fa.d(ag.totalDays.toLong() * 24), "گردش ماه به دور زمین" to FT.num(ag.totalDays / 27.321661, 0) + " دور")))
    }

    fun typeName(t: EventType) = when (t) { EventType.RELIGIOUS -> "مذهبی"; EventType.NATIONAL -> "ملی"; EventType.INTERNATIONAL -> "جهانی"; EventType.ASTRONOMICAL -> "نجومی" }
    fun typeColor(o: Occasion) = if (o.holiday) Theme.RED else when (o.type) { EventType.RELIGIOUS -> Theme.GREEN; EventType.NATIONAL -> Theme.accent; EventType.INTERNATIONAL -> FW.BLUE; EventType.ASTRONOMICAL -> FW.VIOLET }
}
