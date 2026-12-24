package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.cal.*
import ir.nojum.calendar.conv.Json
import ir.nojum.calendar.core.Res
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.Fa

/** One occasion on a civil day, with a display category. */
class Occ(val jdn: Int, val title: String, val holiday: Boolean, val cat: Int, val color: Int, val note: String? = null)

/** Event categories for filters (Iran). */
object EvCat {
    const val ALL = 0; const val HOLIDAY = 1; const val RELIGIOUS = 2; const val NATIONAL = 3; const val DEFENSE = 4; const val CULTURAL = 5; const val ANCIENT = 6; const val WORLD = 7; const val ASTRO = 8; const val EXTRA = 9
    val names = listOf("همه", "تعطیلات رسمی", "مذهبی", "ملی و انقلابی", "دفاع مقدس", "فرهنگی و مفاخر", "جشن‌های باستانی", "روزهای جهانی", "نجومی", "تکمیلی")
    /** Category tag (name + calm hue, [OccTag]) of a category index. */
    private val HUE = doubleArrayOf(255.0, 25.0, 150.0, 255.0, 45.0, 175.0, 320.0, 305.0, 75.0, 195.0)
    fun tag(c: Int): Pair<String, Double> = names[c.coerceIn(0, names.size - 1)] to HUE[c.coerceIn(0, HUE.size - 1)]
    val colors: IntArray get() = intArrayOf(Theme.accent, Theme.RED, Theme.GREEN, 0xFFFFC24A.toInt(), 0xFFFF8A5C.toInt(), 0xFF7CE0C8.toInt(), 0xFFE47CFF.toInt(), 0xFF6FB6FF.toInt(), 0xFFB18CFF.toInt(), 0xFF2F9E62.toInt())
    private val DEF = listOf("دفاع مقدس", "عملیات", "آزادسازی", "خرمشهر", "بسیج", "سپاه", "ارتش", "جانباز", "آزادگان", "مقاومت", "قطعنامه", "حلبچه", "سردشت", "هویزه", "ایثار", "مدافع حرم", "جنگ", "شیمیایی", "فرماندهان", "رزمنده", "شهید چمران", "چمران", "صیاد", "نیروی دریایی", "نیروی هوایی", "پدافند")
    private val CUL = listOf("بزرگداشت", "زادروز", "روز شعر", "ادب", "روز کتاب", "روز هنر", "سینما", "موسیقی", "روز فرهنگ", "میراث", "زبان فارسی", "خوشنویسی", "روز معلم")
    fun of(o: Occasion): Int = when {
        o.type == EventType.ASTRONOMICAL -> ASTRO
        o.def.isAncient || o.title.startsWith("جشن") && o.type == EventType.NATIONAL && !o.holiday -> ANCIENT
        o.type == EventType.INTERNATIONAL -> WORLD
        o.type == EventType.RELIGIOUS -> RELIGIOUS
        DEF.any { o.title.contains(it) } -> DEFENSE
        CUL.any { o.title.contains(it) } -> CULTURAL
        else -> NATIONAL
    }
    fun matches(o: Occ, c: Int) = if (o.cat == EXTRA) c == EXTRA else c == ALL || (c == HOLIDAY && o.holiday) || o.cat == c
}

/** Extra Iranian commemorations (assets/feat/feat_events_ir_extra.json). */
object ExtraEvents {
    class E(val cal: String, val month: Int, val day: Int, val title: String, val cat: Int, val src: String)
    val list: List<E> by lazy {
        try { Json.node(Res.text("feat/feat_events_ir_extra.json"))["events"].list().map { n ->
            E(n["calendar"].str(), n["month"].int(), n["day"].int(), n["title"].str(), when (n["category"].str()) { "defense" -> EvCat.DEFENSE; "contemporary" -> EvCat.NATIONAL; else -> EvCat.CULTURAL }, n["src"].str()) } }
        catch (_: Exception) { emptyList() }
    }
    fun on(jdn: Int): List<Occ> {
        if (list.isEmpty()) return emptyList()
        val j = Jalali.fromJdn(jdn); val h = HijriCache.of(jdn)
        return list.filter { (it.cal == "solar" && it.month == j.month && it.day == j.day) || (it.cal == "hijri" && it.month == h.month && it.day == h.day) }
            .map { Occ(jdn, it.title, false, it.cat, EvCat.colors[it.cat], it.src) }
    }
}

/** All occasions of a civil day (official + extra), categorised; cached per day. */
object DayOccs {
    private val cache = HashMap<Int, List<Occ>>()
    fun of(jdn: Int): List<Occ> {
        synchronized(cache) { cache[jdn]?.let { return it + extraOcc(jdn) } }
        val l = (try { Events.forJdn(jdn) } catch (_: Exception) { emptyList() }).map { o -> val c = EvCat.of(o); Occ(jdn, o.title, o.holiday, c, if (o.holiday) Theme.RED else EvCat.colors[c], o.def.note) } + ExtraEvents.on(jdn)
        synchronized(cache) { if (cache.size > 1200) cache.clear(); cache[jdn] = l }
        return l + extraOcc(jdn)
    }
    private fun extraOcc(jdn: Int) = ir.nojum.calendar.gfx.data.ExtraOccasions.of(jdn).map { Occ(jdn, it.title, false, EvCat.EXTRA, 0xFF2F9E62.toInt(), listOf(it.cat, it.src).filter { s -> s.isNotEmpty() }.joinToString(" · ")) }   // v12.3 #135
}

/** events: occasions and holidays of the Jalali year — month calendar + searchable, filterable list. */
object EventsPage : FPage() {
    var year = 0; var cat = 0; var query = ""; var fromToday = true; var tab = 0; var vm = 0; var sel = 0
    private val yearData = Async<List<Occ>>()

    override fun onOpen(app: NojumApp) { if (year == 0) { val j = Jalali.fromJdn(FT.todayJdn()); year = j.year; vm = j.month; sel = FT.todayJdn() } }

    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += TabBar(listOf("تقویم مناسبت‌ها", "فهرست سال"), tab) { tab = it; refresh() }
        out += FW.card(SelChips(EvCat.names, cat, EvCat.colors[cat], 11.5f) { cat = it; refresh() })
        if (tab == 0) calendar(app, out) else list(app, out)
        out += FW.attribution("منابع: تقویم رسمی ۱۴۰۵ مرکز تقویم مؤسسه ژئوفیزیک دانشگاه تهران، time.ir، سازمان ملل، منابع جشن‌های ایران باستان؛ مناسبت‌های افزوده با ارجاع ویکی‌پدیا")
        return out
    }

    private fun calendar(app: NojumApp, out: ArrayList<Node>) {
        val first = Jalali.toJdn(year, vm, 1); val days = HashMap<Int, DayInfo>()
        for (d in 0 until Jalali.monthLength(year, vm)) { val j = first + d; val oc = DayOccs.of(j).filter { EvCat.matches(it, cat) }; val (il, wx) = MoonDays.of(j)
            days[j] = DayInfo(j, DayOccs.of(j).any { it.holiday }, CalMath.weekdaySat0(j) == 6, -1, il, wx, oc.size) }
        out += GlassCard(MonthCal(year, vm, days, sel, Theme.accent, { sel = it; refresh() }, { k -> vm += k; if (vm > 12) { vm = 1; year++ }; if (vm < 1) { vm = 12; year-- }; sel = Jalali.toJdn(year, vm, 1); refresh() }), pad = 10f, glow = Theme.accent)
        val oc = DayOccs.of(sel).filter { EvCat.matches(it, cat) }
        val h = HijriCache.of(sel)
        out += FW.card(FW.title(FT.jLong(sel), "${FT.gLong(sel)} · ${FT.hLong(h)}"),
            if (oc.isEmpty()) FW.note("مناسبتی در این دسته برای این روز ثبت نشده است.", 1) else RowList(oc.map { RowList.Row4(it.title, null, if (it.holiday) "تعطیل" else null, it.color, Theme.RED, tag = EvCat.tag(it.cat)) }, 58f), gap = 6f)
    }

    private fun list(app: NojumApp, out: ArrayList<Node>) {
        out += FW.stepper("سال ${Fa.d(year)}", if (Jalali.isLeap(year)) "کبیسه · ${Fa.d(366)} روز" else "${Fa.d(365)} روز", { year--; refresh() }, { year++; refresh() })
        out += FField("جست‌وجوی مناسبت", query, FInput.FA, "star", app) { query = it; refresh() }
        out += TagLegend((1 until EvCat.names.size).map { EvCat.tag(it) })   // category legend (the tags on every row)
        out += SelChips(listOf("از امروز به بعد", "تمام سال"), if (fromToday) 0 else 1, Theme.accent2) { fromToday = it == 0; refresh() }
        val y = year
        yearData.load(y, root = { root }) { val a = Jalali.nowruzJdn(y); val b = Jalali.nowruzJdn(y + 1); (a until b).flatMap { DayOccs.of(it) } }
        val all = if (yearData.key == y) yearData.data else null
        if (all == null) { out += FW.loading("گردآوری مناسبت‌های سال ${Fa.d(y)}…"); return }
        val t = FT.todayJdn(); val q = query.trim()
        val items = all.filter { EvCat.matches(it, cat) && (!fromToday || it.jdn >= t) && (q.isEmpty() || it.title.contains(q)) }
        out += FW.note("${Fa.d(items.size)} مناسبت", 1)
        if (items.isEmpty()) { out += FW.card(FW.note("موردی یافت نشد.", 0)); return }
        for ((m, l) in items.take(400).groupBy { Jalali.fromJdn(it.jdn).month }) {
            out += FW.card(FW.title("${Fa.months[m - 1]} ${Fa.d(Jalali.fromJdn(l[0].jdn).year)}", "${Fa.d(l.size)} مناسبت"), RowList(l.map { o ->
                val dd = o.jdn - t
                RowList.Row4(o.title, FT.jLong(o.jdn).substringBeforeLast(' '), when { dd == 0 -> "امروز"; dd > 0 -> "${Fa.d(dd)} روز دیگر"; else -> null }, o.color, if (o.holiday) Theme.RED else Theme.TEXT2, false, EvCat.tag(o.cat))
            }, 58f) { i -> sel = l[i].jdn; vm = m; tab = 0; refresh() }, gap = 6f)
        }
    }
}
