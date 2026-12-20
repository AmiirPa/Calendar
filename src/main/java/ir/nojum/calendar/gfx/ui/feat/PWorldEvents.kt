package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.cal.Jalali
import ir.nojum.calendar.core.Res
import ir.nojum.calendar.gfx.ui.*
import java.util.Locale
import kotlin.math.abs

/** Offline public holidays of ~250 countries, 2020–2035 (assets/feat/world_holidays.txt, from python-holidays). */
object WorldHolidays {
    class H(val jdn: Int, val name: String, val idx: Int = -1, val cc: String = "") {
        /** v11: Persian name and short explanation (assets/feat/world_holidays_fa.tsv; country-specific line first), or null. */
        val fa: Pair<String, String>? get() = WorldHolidays.faOf(idx, cc)
    }
    private val faCc = HashMap<String, Pair<String, String>>()
    private var names: List<String> = emptyList()
    private var faNames: Array<Pair<String, String>?> = emptyArray()
    fun faOf(i: Int, cc: String = ""): Pair<String, String>? = faCc["$cc:$i"] ?: faNames.getOrNull(i)
    /** number of raw holiday names that have a Persian translation / all */
    fun faCoverage(): Pair<Int, Int> { load(); return faNames.count { it != null } to names.size }
    private val data = HashMap<String, HashMap<Int, List<Pair<Int, Int>>>>()
    @Volatile private var loaded = false
    @Synchronized fun load() {
        if (loaded) return
        val nl = ArrayList<String>(); var cc = ""
        try {
            Res.text("feat/world_holidays.txt").lineSequence().forEach { l ->
                when {
                    l.startsWith("#N") -> nl += l.substringAfter('\t')
                    l.startsWith("#") || l.isBlank() -> {}
                    l.startsWith("@") -> { cc = l.substring(1, 3); data[cc] = HashMap() }
                    else -> { val y = l.substringBefore('\t').toInt()
                        data[cc]!![y] = l.substringAfter('\t').split(',').map { val md = it.substringBefore(':'); md.toInt() to it.substringAfter(':').toInt() } }
                }
            }
        } catch (_: Exception) {}
        names = nl
        val fa = arrayOfNulls<Pair<String, String>>(nl.size)
        try {
            Res.text("feat/world_holidays_fa.tsv").lineSequence().forEach { l ->
                if (l.startsWith("#") || l.isBlank()) return@forEach
                val f = l.split('\t')
                if (f[0].length > 3 && f[0][2] == ':') { if (f.size >= 3) faCc[f[0]] = f[1] to f[2]; return@forEach }
                val i = f[0].toIntOrNull() ?: return@forEach
                if (i in fa.indices && f.size >= 3 && f[1].isNotEmpty()) fa[i] = f[1] to f[2]
            }
        } catch (_: Exception) {}
        faNames = fa; loaded = true
    }
    fun countries(): List<String> { load(); return data.keys.sorted() }
    fun year(cc: String, y: Int): List<H> { load(); return data[cc]?.get(y)?.map { (md, n) -> H(CalMath.gregorianToJdn(y, md / 100, md % 100), names.getOrElse(n) { "?" }, n, cc) } ?: emptyList() }
    private val fa = Locale("fa")
    fun countryFa(cc: String): String = try { Locale("", cc).getDisplayCountry(fa).ifBlank { cc } } catch (_: Exception) { cc }
    fun countryEn(cc: String): String = try { Locale("", cc).getDisplayCountry(Locale.ENGLISH) } catch (_: Exception) { cc }
    fun flag(cc: String) = cc
}

/** world-events: public holidays of every country, month calendar + list, offline. */
object WorldEventsPage : FPage() {
    var cc = ""; var gy = 0; var gm = 0; var query = ""; var picking = false
    private var dir = 0f

    override fun onOpen(app: NojumApp) {
        PlaceStore.init(app.s)
        if (cc.isEmpty()) cc = app.s.kv.str("world.cc", PlaceStore.current.countryCode.ifBlank { "IR" })
        if (gy == 0) { val g = CalMath.jdnToGregorian(FT.todayJdn()); gy = g[0]; gm = g[1] }
    }

    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        WorldHolidays.load()
        out += FW.field("کشور", "${WorldHolidays.countryFa(cc)} · ${WorldHolidays.countryEn(cc)}", "globe", Theme.accent2) { picking = !picking; refresh() }
        if (picking) {
            out += FField("جست‌وجوی کشور (فارسی یا English)", query, FInput.FA, "globe", app) { query = it; refresh() }
            val q = query.trim()
            val list = WorldHolidays.countries().filter { q.isEmpty() || WorldHolidays.countryFa(it).contains(q) || WorldHolidays.countryEn(it).contains(q, true) || it.equals(q, true) }
                .sortedWith(Comparator { a, b -> WorldHolidays.countryFa(a).compareTo(WorldHolidays.countryFa(b)) })
            out += FW.card(RowList(list.take(60).map { RowList.Row4(WorldHolidays.countryFa(it), WorldHolidays.countryEn(it), it, Theme.accent2, Theme.TEXT3, it == cc) }, 54f) { i ->
                cc = list[i]; app.s.kv.put("world.cc", cc); picking = false; query = ""; refresh() })
            return out
        }
        if (gy !in 2020..2035) out += FW.note("داده‌ها برای سال‌های ۲۰۲۰ تا ۲۰۳۵ موجود است.", 0, Theme.RED)
        val hs = WorldHolidays.year(cc, gy)
        out += GlassCard(gregCal(hs), pad = 10f, glow = Theme.accent2)
        val first = CalMath.gregorianToJdn(gy, gm, 1); val last = first + CalMath.gregorianMonthLength(gy, gm) - 1
        val inMonth = hs.filter { it.jdn in first..last }
        val tr = app.s.kv.bool("world.tr", true)
        fun title(h: WorldHolidays.H) = if (tr) h.fa?.first ?: h.name else h.name
        fun sub(h: WorldHolidays.H, date: String): String {
            val f = h.fa
            return if (tr && f != null) "$date · \u2068${h.name}\u2069\n${f.second}" else date
        }
        out += TabBar(listOf("فارسی با توضیح", "نام اصلی"), if (tr) 0 else 1) { app.s.kv.put("world.tr", it == 0); refresh() }
        out += FW.card(FW.title("تعطیلات ${Fa.gMonths[gm - 1]} ${Fa.d(gy)}", "${WorldHolidays.countryFa(cc)} · ${Fa.d(inMonth.size)} مورد"),
            if (inMonth.isEmpty()) FW.note("تعطیل رسمی در این ماه ثبت نشده است.", 1) else RowList(inMonth.map { h -> RowList.Row4(title(h), sub(h, "${Fa.weekdays[CalMath.weekdaySat0(h.jdn)]} ${FT.gLong(h.jdn)} · ${FT.jShort(h.jdn)}"), null, Theme.RED) }, 58f), gap = 6f)
        val t = FT.todayJdn(); val next = (hs + WorldHolidays.year(cc, gy + 1)).filter { it.jdn >= t }.take(8)
        if (next.isNotEmpty()) out += FW.card(FW.title("پیش‌رو"), RowList(next.map { h -> RowList.Row4(title(h), sub(h, FT.gLong(h.jdn)), if (h.jdn == t) "امروز" else "${Fa.d(h.jdn - t)} روز دیگر", Theme.accent2, Theme.accent) }, 58f), gap = 6f)
        val cov = WorldHolidays.faCoverage()
        out += FW.attribution("داده: کتابخانه‌ی آزاد python-holidays (MIT) · ${Fa.d(WorldHolidays.countries().size)} کشور · ۲۰۲۰–۲۰۳۵\nنام فارسی و توضیح: ${Fa.d(cov.first)} از ${Fa.d(cov.second)} نام (نوشته‌ی نجوم، آفلاین)")
        return out
    }

    private fun step(k: Int) { gm += k; if (gm > 12) { gm = 1; gy++ }; if (gm < 1) { gm = 12; gy-- }; dir = -k.toFloat(); refresh() }

    /** Gregorian month grid (Saturday first, RTL) with holidays in red and Jalali sub-dates. */
    private fun gregCal(hs: List<WorldHolidays.H>): Node {
        val first = CalMath.gregorianToJdn(gy, gm, 1); val len = CalMath.gregorianMonthLength(gy, gm); val lead = CalMath.weekdaySat0(first)
        val set = hs.map { it.jdn }.toHashSet(); val rows = (lead + len + 6) / 7; val today = FT.todayJdn()
        val slide = Spring(dir, 170f, 22f).also { it.target = 0f; dir = 0f }
        return Custom(92f + rows * 56f) { g, w, _ ->
            val sx = slide.step()
            g.glowText("${Fa.gMonths[gm - 1]} ${Fa.d(gy)}", w / 2, 20f, 20f, Theme.TEXT, C.a(Theme.accent2, .5f), 10f, 0, 2)
            val j1 = Jalali.fromJdn(first); val j2 = Jalali.fromJdn(first + len - 1)
            g.text("${Fa.months[j1.month - 1]} – ${Fa.months[j2.month - 1]} ${Fa.d(j2.year)}", w / 2, 46f, 11f, Theme.TEXT3, 0, 0)
            g.circle(22f, 22f, 18f, 0x14FFFFFF); Icons.draw(g, "chevron", 22f, 22f, 20f, Theme.accent2, 2f)
            g.circle(w - 22f, 22f, 18f, 0x14FFFFFF); g.save(); g.translate(w - 22f, 22f); g.rotate(180f); Icons.draw(g, "chevron", 0f, 0f, 20f, Theme.accent2, 2f); g.restore()
            val cw = w / 7; val wd = arrayOf("ش", "ی", "د", "س", "چ", "پ", "ج")
            for (i in 0 until 7) g.text(wd[i], w - (i + .5f) * cw, 74f, 12f, Theme.TEXT3, 0, 1)
            g.save(); g.alphaLayer(1f - abs(sx).coerceIn(0f, 1f) * .8f); g.translate(sx * 120f, 0f)
            for (d in 1..len) { val j = first + d - 1; val idx = lead + d - 1; val x = w - (idx % 7 + 1) * cw; val y = 90f + (idx / 7) * 56f
                val hol = j in set
                if (hol) { g.shadowRRect(x + 4f, y + 2f, cw - 8f, 50f, 14f, 8f, C.a(Theme.RED, .4f)); g.rrect(x + 4f, y + 2f, cw - 8f, 50f, 14f, C.a(Theme.RED, .22f)) }
                if (j == today) g.strokeRRect(x + 4.5f, y + 2.5f, cw - 9f, 49f, 14f, 1.6f, Theme.accent2)
                g.text(Fa.d(d), x + cw / 2, y + 20f, 16f, if (hol) Theme.RED else Theme.TEXT, 0, if (hol) 2 else 1)
                g.text(Fa.d(Jalali.fromJdn(j).day), x + cw / 2, y + 40f, 9.5f, Theme.TEXT3, 0, 0) }
            g.restore()
        }.also { n -> n.onTapAt = { x, y -> if (y < 46f) { if (x < 56f) step(1) else if (x > n.w - 56f) step(-1) } } }
    }
}
