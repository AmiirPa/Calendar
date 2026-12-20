package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.cal.HijriMode
import ir.nojum.calendar.cal.Jalali
import ir.nojum.calendar.gfx.ui.*

/** world-cal: today (or any date) in the world's calendar systems. */
object WorldCalPage : FPage() {
    var jdn = 0
    private val data = Async<List<Array<Any>>>()

    override fun onOpen(app: NojumApp) { if (jdn == 0) jdn = FT.todayJdn() }

    /** rows: [group, name, date, sub, color] */
    private fun rows(j: Int): List<Array<Any>> {
        val W = WorldCal; val out = ArrayList<Array<Any>>()
        val g = CalMath.jdnToGregorian(j); val jl = Jalali.fromJdn(j)
        fun add(gr: String, n: String, d: String, s: String, c: Int) { out += arrayOf(gr, n, d, s, c) }
        add("ایران و همسایگان", "هجری شمسی", "${Fa.d(jl.day)} ${Fa.months[jl.month - 1]} ${Fa.d(jl.year)}", "${Fa.weekdays[jl.weekday]} · تقویم رسمی ایران", Theme.accent)
        add("ایران و همسایگان", "شمسی افغانستان", "${Fa.d(jl.day)} ${W.AFGHAN_M[jl.month - 1]} ${Fa.d(jl.year)}", "نام‌های برجی ماه‌ها", 0xFF7CE0C8.toInt())
        add("ایران و همسایگان", "کردی", "${Fa.d(jl.day)} ${W.KURDISH_M[jl.month - 1]} ${Fa.d(W.kurdishYear(j))}", "سال کردی = شمسی + ۱۳۲۱ (مبدأ ماد)", 0xFFFFA43A.toInt())
        for ((m, n) in listOf(HijriMode.IRAN to "هجری قمری (رسمی ایران)", HijriMode.UMM_AL_QURA to "هجری قمری (ام‌القری، عربستان)", HijriMode.TABULAR to "هجری قمری (حسابی)", HijriMode.ASTRONOMICAL to "هجری قمری (رؤیت نجومی)")) {
            val h = HijriCache.of(j, m); add("اسلامی", n, "${Fa.d(h.day)} ${Fa.hMonths[h.month - 1]} ${Fa.d(h.year)}", "ماه ${Fa.d(HijriCache.monthLength(j, m))} روزه", FW.VIOLET) }
        val bh = W.bahai(j); add("اسلامی", "بدیع (بهائی)", if (bh.m == 0) "${Fa.d(bh.d)} ایام‌ها ${Fa.d(bh.y)}" else "${Fa.d(bh.d)} ${W.BAHAI_M[bh.m - 1]} ${Fa.d(bh.y)}", "سال از نوروز (اعتدال بهاری به افق تهران)", 0xFFB4FF5C.toInt())
        add("غربی و مسیحی", "میلادی (گریگوری)", "${Fa.d(g[2])} ${Fa.gMonths[g[1] - 1]} ${Fa.d(g[0])}", if (CalMath.isGregorianLeap(g[0])) "سال کبیسه" else "سال عادی", Theme.accent2)
        val ju = W.julianFromJdn(j); add("غربی و مسیحی", "ژولینی", "${Fa.d(ju.d)} ${Fa.gMonths[ju.m - 1]} ${Fa.d(ju.y)}", "${Fa.d(j - W.julianToJdn(g[0], g[1], g[2]) + 0)} روز اختلاف · کلیساهای ارتدوکس", FW.BLUE)
        val et = W.ethiopian(j); add("غربی و مسیحی", "اتیوپیایی", "${Fa.d(et.d)} ${W.ETH_M[et.m - 1]} ${Fa.d(et.y)}", "تقویم رسمی اتیوپی", 0xFF5CF29A.toInt())
        val co = W.coptic(j); add("غربی و مسیحی", "قبطی", "${Fa.d(co.d)} ${W.COP_M[co.m - 1]} ${Fa.d(co.y)}", "سال شهیدان (Anno Martyrum)", 0xFFE0B080.toInt())
        val ar = W.armenian(j); add("غربی و مسیحی", "ارمنی کهن", if (ar.m == 13) "${Fa.d(ar.d)} آولیاتس ${Fa.d(ar.y)}" else "${Fa.d(ar.d)} ${W.ARM_M[ar.m - 1]} ${Fa.d(ar.y)}", "سال ۳۶۵ روزه از ۵۵۲ میلادی", 0xFFFF8A9C.toInt())
        val he = W.hebFromJdn(j); add("خاورمیانه", "عبری", "${Fa.d(he.d)} ${W.hebMonthName(he.y, he.m)} ${Fa.d(he.y)}", if (he.leap) "سال کبیسه (۱۳ ماه)" else "سال ۱۲ ماهه", 0xFF9FE8FF.toInt())
        val cn = W.lunisolar(j, 8.0)
        add("شرق آسیا", "چینی (قمری-خورشیدی)", "روز ${Fa.d(cn.day)} ماه ${if (cn.leap) "کبیسه‌ی " else ""}${Fa.d(cn.month)} · سال ${W.animal(cn.cycleYear)}", "${W.ganzhi(cn.cycleYear)} · ${W.element(cn.cycleYear)} · سال ${Fa.d(cn.cycleYear + 2697)} هوانگ‌دی", 0xFFFF5C6E.toInt())
        val kr = W.lunisolar(j, 9.0)
        add("شرق آسیا", "کره‌ای (دانگی)", "روز ${Fa.d(kr.day)} ماه ${if (kr.leap) "کبیسه‌ی " else ""}${Fa.d(kr.month)} · سال ${Fa.d(kr.cycleYear + 2333)}", "قمری-خورشیدی به وقت سئول", 0xFF6FB6FF.toInt())
        W.japaneseEra(j)?.let { (e, y) -> add("شرق آسیا", "ژاپنی", "${Fa.d(g[2])} ${Fa.gMonths[g[1] - 1]} سال ${Fa.d(y)} ${e}", "دوره‌ی امپراتوری", 0xFFFF7A9C.toInt()) }
        add("جنوب و جنوب‌شرق آسیا", "خورشیدی تایلند (بودایی)", "${Fa.d(g[2])} ${Fa.gMonths[g[1] - 1]} ${Fa.d(g[0] + 543)}", "سال بودایی = میلادی + ۵۴۳", 0xFFFFD86B.toInt())
        val sk = W.saka(j); add("جنوب و جنوب‌شرق آسیا", "ملی هند (شَکه)", "${Fa.d(sk.d)} ${W.SAKA_M[sk.m - 1]} ${Fa.d(sk.y)}", "تقویم رسمی هند", 0xFFFFA43A.toInt())
        val hi = W.hindu(j); add("جنوب و جنوب‌شرق آسیا", "هندو (قمری-خورشیدی، تقریبی)", "تیتی ${Fa.d(hi.tithi)} ${if (hi.shukla) "شوکلا" else "کریشنا"} · ${if (hi.adhika) "اَدهیکه‌ی " else ""}${W.HINDU_M[hi.month]}", "ویکرم سمبت ${Fa.d(hi.vikram)} · آمانتا، لاهیری، طلوع ۶ بامداد", 0xFFFF8A5C.toInt())
        return out
    }

    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += FW.card(FW.field("تاریخ (شمسی)", FT.jLong(jdn), "globe") { val j = Jalali.fromJdn(jdn); FPick.date(app, "انتخاب تاریخ", 0, j.year, j.month, j.day) { y, m, d -> jdn = Jalali.toJdn(y, m, clampDay(d, Jalali.monthLength(y, m))); refresh() } },
            FW.pills(listOf("امروز" to { jdn = FT.todayJdn(); refresh() }, "روز قبل" to { jdn--; refresh() }, "روز بعد" to { jdn++; refresh() })))
        val j = jdn
        data.load(j, root = { root }) { rows(j) }
        val r = if (data.key == j) data.data else null
        if (r == null) { out += FW.loading("محاسبه‌ی تقویم‌ها…"); return out }
        for ((grp, items) in r.groupBy { it[0] as String }) {
            out += FW.card(listOf<Node>(FW.title(grp)) + items.map { it2 -> calRow(it2[1] as String, it2[2] as String, it2[3] as String, it2[4] as Int) }, gap = 8f)
        }
        out += FW.note("روز ژولیانی ${Fa.d(j)} · چینی و کره‌ای با ماه‌نو و جَزهای اصلی خورشیدی واقعی؛ هندو تقریبی (بدون طلوع محلی)؛ بهائی با اعتدال بهاری و غروب تهران.", 1)
        return out
    }

    private fun calRow(name: String, date: String, sub: String, col: Int) = Custom(76f) { g, w, h ->
        g.rrect(0f, 0f, w, h, 16f, C.a(col, .08f)); g.strokeRRect(.5f, .5f, w - 1, h - 1, 16f, 1f, C.a(col, .3f))
        g.radial(w - 22f, h / 2, 24f, intArrayOf(C.a(col, .5f), C.a(col, 0f))); g.circle(w - 22f, h / 2, 5f, col)
        g.text(g.ellip(name, w - 50f, 11.5f), w - 40f, 16f, 11.5f, col, 1, 1)
        var sz = 16f; while (sz > 11f && g.textWidth(rtl(date), sz, 2) > w - 54f) sz -= .5f
        g.text(rtl(date), w - 40f, 40f, sz, Theme.TEXT, 1, 2)
        g.text(g.ellip(rtl(sub), w - 54f, 10.5f), w - 40f, 62f, 10.5f, Theme.TEXT3, 1, 0)
    }
}
