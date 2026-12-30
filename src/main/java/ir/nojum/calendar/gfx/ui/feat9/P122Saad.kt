package ir.nojum.calendar.gfx.ui.feat9

import ir.nojum.calendar.gfx.data.SaadBridge
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.feat.*
import ir.nojum.calendar.saad.Fact
import ir.nojum.calendar.saad.MomentFilter
import ir.nojum.calendar.saad.Purpose
import ir.nojum.calendar.saad.SaadCalendar
import ir.nojum.calendar.saad.Sky
import ir.nojum.calendar.saad.Sources

/**
 * v12.2 — «سعد و نحس (با منبع)»: the sourced engine (astro/saad/SaadCalendar.kt).
 * Shows only (a) computed astronomy and (b) text quoted from Makarim al-Akhlaq 1/474–475, Bihar 59/54, Kafi 8/275 and
 * al-Mizan 19/71 with book/volume/page and link. No score, weight or colour. The app's own Hijri date is used
 * (SaadBridge → officialHijri). The Mizan note and the engine's ABOUT text are always shown, even with traditional content off.
 */
object Saad122 : P121() {
    private var dayOff = 0
    private var purpose = 0; private var range = 1; private var mohaq = 0
    private var fJupVen = false; private var fDay = false; private var fWax = false; private var fVoid = false; private var fMerc = false
    val PURPOSES = listOf("هر حاجت" to Purpose.GENERAL, "سفر" to Purpose.TRAVEL, "ازدواج" to Purpose.MARRIAGE, "خرید و فروش" to Purpose.TRADE)
    private val RANGES = listOf(30, 90, 182)
    private val MOHAQ = listOf<Double?>(null, 24.0, 48.0, 72.0)

    class D(val lines: SaadBridge.DayLines, val hours: List<SaadCalendar.Hour>, val nowJd: Double)
    private val data = Async<D>()
    private val found = Async<List<SaadCalendar.Hit>>()

    private fun tzHours(jdn: Int): Double { val z = FT.zone(); return ir.nojum.calendar.core.AppTime.offsetSec(z, FT.localDate(jdn).atTime(12, 0).atZone(z).toInstant()) / 3600.0 }
    private fun msOf(jd: Double) = Math.round((jd - 2440587.5) * 86_400_000.0)
    private fun hm(jd: Double) = FT.hm(msOf(jd))
    private fun place() = PlaceStore.current.let { SaadBridge.place(it.name, it.lat, it.lon) }

    override fun opened(app: NojumApp) { SaadBridge.mode = Tri.hmode(app.s) }

    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        SaadBridge.mode = Tri.hmode(app.s)
        out += FW.hero("سعد و نحس با منبع", "متن مکارم، بحار، کافی و المیزان با جلد و صفحه · حساب نجومی روی خود گوشی", "book", Theme.accent)
        out += FW.card(FW.title("پیش از خواندن"), Label(Sources.ABOUT, 12.5f, Theme.TEXT2, 0, 1, 1.75f),
            quoteNode(Sources.MIZAN.ar, Sources.MIZAN.fa), V121.tag(V121.Kind.TRADITIONAL, "یادداشت علامه طباطبایی", Sources.MIZAN.book + "، " + Sources.MIZAN.ref),
            Button("صفحه‌ی المیزان (lib.eshia.ir)", "book", false) { app.host.action("url", Sources.MIZAN.url) })
        val jdn = FT.todayJdn() + dayOff
        if (V121.showTrad) out += verdictCards(app, jdn)
        out += scorpioCard(app, jdn)
        if (V121.showTrad) out += monthCard(app, jdn)
        out += FW.stepper(FT.jLong(jdn), if (dayOff == 0) "امروز · ${PlaceStore.current.name}" else PlaceStore.current.name, { dayOff--; refresh() }, { dayOff++; refresh() })
        val pl = place(); val tz = tzHours(jdn)
        data.load("$jdn|${pl.lat}|${pl.lon}|${SaadBridge.mode}|$tz", root = { root }) {
            val l = SaadBridge.day(jdn, pl, tz)
            val hrs = SaadBridge.at(tz) { SaadCalendar.hours(jdn, pl) }
            D(l, hrs, SaadCalendar.nowJd())
        }
        val d = data.data ?: run { out += FW.loading("در حال محاسبه‌ی روز…"); return out }
        val L = d.lines
        // ---- day (sourced)
        out += V121.trad { listOf(FW.card(FW.title("روز ${L.hijriText}", if (L.official) "تاریخ قمری از تقویم رسمی ایران (همان تاریخ صفحه‌ی اصلی)" else "تاریخ قمری همان تقویم برنامه است (پیش‌بینی؛ ممکن است با اعلام رسمی یک روز فرق کند)"),
            Label("مکارم الأخلاق درباره‌ی این روز ماه قمری:", 12.5f, Theme.TEXT2, 1, 1),
            quoteNode(L.makarimAr, L.makarimFa),
            FW.kv(listOf("کلمه‌ی متن" to "«${L.keyword}»", "خوانش این کلمه" to L.verdict), rowH = 36f),
            V121.tag(V121.Kind.TRADITIONAL, SaadBridge.LABEL, Sources.MAKARIM_REF, extra = Sources.MAKARIM_READ))) +
            (if (L.yearlyNahs) listOf(FW.card(FW.title("از روزهای نحس سال", "بحار الأنوار ج۵۹ ص۵۴"), quoteNode(Sources.BIHAR_NAHS.ar, Sources.BIHAR_NAHS.fa), FW.note(Sources.BIHAR_NAHS.note, 1),
                V121.tag(V121.Kind.TRADITIONAL, SaadBridge.LABEL, Sources.BIHAR_NAHS.book + "، " + Sources.BIHAR_NAHS.ref),
                Button("خواندن صفحه‌ی بحار", "book", false) { app.host.action("url", Sources.BIHAR_NAHS.url) })) else emptyList()) }
        // ---- every fact of the day, each with its kind and source
        val facts = L.facts.filter { V121.showTrad || it.kind == Fact.Kind.ASTRONOMY }
        out += FW.card(listOf<Node>(FW.title("واقعیت‌های این روز", "هر سطر: حساب نجومی یا متن منقول با منبع")) + facts.map { f ->
            Column(arrayListOf(Label(f.textFa, 12.5f, Theme.TEXT, 0, 1, 1.75f),
                if (f.kind == Fact.Kind.ASTRONOMY) V121.tag(V121.Kind.COMPUTED, "حساب نجومی روی گوشی (فایل SaadCalendar)", accuracy = "ماه ±۰٫۰۰۳°، طلوع و غروب ±۰٫۰۳ دقیقه در برابر pyephem")
                else V121.tag(V121.Kind.TRADITIONAL, SaadBridge.LABEL, f.sourceRef ?: "")), gap = 4f) })
        // links to the existing (computed) pages, now pointing at the sourced texts
        if (V121.showTrad) out += FW.card(FW.title("قمر در عقرب و سفر/ازدواج", Sources.KAFI.book + "، " + Sources.KAFI.ref), quoteNode(Sources.KAFI.ar, Sources.KAFI.fa), FW.note(Sources.KAFI.note, 1),
            V121.tag(V121.Kind.TRADITIONAL, SaadBridge.LABEL, Sources.KAFI.book + "، " + Sources.KAFI.ref),
            FW.pills(listOf("زمان‌های قمر در عقرب" to { app.openFeature("qamar6") }, "چهار روش عقرب" to { app.openFeature("v121-scorpio") }, "متن کافی (lib.eshia.ir)" to { app.host.action("url", Sources.KAFI.url) })))
        // ---- 24 planetary hours
        val nowH = d.hours.indexOfFirst { dayOff == 0 && d.nowJd >= it.start && d.nowJd < it.end }
        out += FW.card(FW.title("۲۴ ساعت سیاره‌ای", "از طلوع تا طلوع بعد · ترتیب کلدانی · فقط نام سیاره (برچسب سعد/نحس منبع عین‌متن نداشت)"),
            RowList(d.hours.map { h -> RowList.Row4("${Fa.d(h.n)}. ${SaadCalendar.PLANETS_PLAIN[h.planet]} (${SaadCalendar.PLANETS[h.planet]})", "${if (h.day) "روز" else "شب"} · ${hm(h.start)} تا ${hm(h.end)}",
                if (d.hours.indexOf(h) == nowH) "اکنون" else null, if (h.day) FW.AMBER else Theme.accent, Theme.accent, d.hours.indexOf(h) == nowH) }, 50f),
            V121.tag(V121.Kind.COMPUTED, "طلوع و غروب خورشید (بدون شکست نور، مانند pyephem)؛ ساعت‌های نابرابر ۱/۱۲ روز و شب", "SaadCalendar.hours"),
            FW.pills(listOf("چرخ ۲۴ ساعت" to { app.openFeature("hourwheel") }, "ساعات کواکب امروز" to { app.openFeature("hours") })))
        // ---- best time finder
        out += V121.trad { finder(app, jdn, pl, tz) }
        out += FW.attribution("متن عربی عین کتاب است؛ ترجمه‌ی فارسی از فایل منبع است، نه از خود کتاب. " + SaadBridge.LABEL)
        return out
    }

    private fun finder(app: NojumApp, jdn: Int, pl: ir.nojum.calendar.saad.Place, tz: Double): List<Node> {
        val out = ArrayList<Node>()
        out += FW.card(FW.title("بهترین زمان برای…", "قاعده‌ها همه آشکارند؛ هیچ امتیاز پنهانی نیست"),
            SelChips(PURPOSES.map { it.first }, purpose) { purpose = it; refresh() },
            SelChips(RANGES.map { "${Fa.d(it)} روز آینده" }, range, Theme.accent2, 11.5f) { range = it; refresh() },
            Label("شرط‌های نجومی دلخواه (این‌ها را شما انتخاب می‌کنید؛ هیچ‌کدام در متن‌ها «سعد» شمرده نشده):", 11.5f, Theme.TEXT3, 0, 1, 1.6f),
            FW.pills(listOf((if (fJupVen) "✓ " else "") + "فقط ساعت مشتری/زهره" to { fJupVen = !fJupVen; refresh() }, (if (fDay) "✓ " else "") + "فقط ساعت‌های روز" to { fDay = !fDay; refresh() },
                (if (fWax) "✓ " else "") + "ماه رو به پر" to { fWax = !fWax; refresh() }, (if (fVoid) "✓ " else "") + "ماه بی‌نظر نباشد" to { fVoid = !fVoid; refresh() },
                (if (fMerc) "✓ " else "") + "عطارد برگشتی نباشد" to { fMerc = !fMerc; refresh() }), Theme.accent2),
            if (PURPOSES[purpose].second == Purpose.TRAVEL || PURPOSES[purpose].second == Purpose.MARRIAGE)
                SelChips(listOf("محاق: اعمال نشود", "۲۴ ساعت پیش از ماه نو", "۴۸ ساعت", "۷۲ ساعت"), mohaq, FW.VIOLET, 11f) { mohaq = it; refresh() } else Label("", 1f),
            FW.note("ترتیب: ۱) روزهایی که مکارم یا بحار برای این کار منع کرده و روزهای نحس سال کنار می‌روند؛ برای سفر و ازدواج لحظه‌های ماه در عقرب (کافی) هم. ۲) فقط شرط‌های بالا. ۳) اول روزهایی که مکارم صریحاً برای همین کار نام برده، بعد بقیه؛ هر گروه به ترتیب زمان؛ از هر روز یک لحظه.", 1))
        val p = PURPOSES[purpose].second; val days = RANGES[range]; val mq = MOHAQ[mohaq]
        val filter = MomentFilter(hourPlanets = if (fJupVen) setOf(Sky.JUPITER, Sky.VENUS) else null, dayHoursOnly = fDay, waxingOnly = fWax, notVoid = fVoid, mercuryDirect = fMerc)
        found.load("$jdn|$p|$days|$mq|$filter|${pl.lat}|${pl.lon}|${SaadBridge.mode}", root = { root }) {
            SaadBridge.at(tz) { SaadCalendar.find(p, jdn, days, pl, filter, 12, if (p == Purpose.TRAVEL || p == Purpose.MARRIAGE) mq else null) }
        }
        val hits = found.data
        if (hits == null) { out += FW.loading("جست‌وجو در ${Fa.d(days)} روز…"); return out }
        if (hits.isEmpty()) { out += FW.card(FW.note("با این شرط‌ها لحظه‌ای پیدا نشد. شرطی را بردارید یا بازه را بزرگ‌تر کنید.", 1)); return out }
        for ((i, h) in hits.withIndex()) {
            val ms = msOf(h.moment.jd); val j = FT.jdnOf(ms)
            out += FW.card(FW.title("${Fa.d(i + 1)}. ${FT.jLong(j)} · ساعت ${FT.hm(ms)}", "از ${hm(h.moment.from)} تا ${hm(h.moment.to)} · ${Fa.d(h.hijri.d)} ${h.hijri.monthName}" + if (h.namedForPurpose.isNotEmpty()) " · مکارم این روز را برای همین کار نام برده" else ""),
                Column(ArrayList<Node>(h.reasons.map { r -> Column(arrayListOf(Label(r.textFa, 12f, Theme.TEXT, 0, 1, 1.7f),
                    if (r.kind == Fact.Kind.ASTRONOMY) V121.tag(V121.Kind.COMPUTED, "حساب نجومی") else V121.tag(V121.Kind.TRADITIONAL, SaadBridge.LABEL, r.sourceRef ?: "")), gap = 3f) }), gap = 8f))
        }
        return out
    }


    // ---------------- 13.2.1: verdict card, Moon in Scorpio, month view (astro/saad/SaadRules.kt) ----------------
    private fun ruleNode(r: ir.nojum.calendar.saad.SaadRule): Node = Column(arrayListOf(
        Label("• " + r.effect.fa + ": " + r.textFa, 12.5f, Theme.TEXT, 0, 1, 1.7f),
        V121.tag(V121.Kind.TRADITIONAL, SaadBridge.LABEL, r.source)), gap = 3f)

    private fun verdictCards(app: NojumApp, jdn: Int): List<Node> {
        val v = SaadBridge.verdict(jdn) ?: return listOf(FW.card(FW.note("تاریخ قمری این روز در دسترس نیست.", 1)))
        val col = AstroDay.colorOf(v.cls); val isToday = jdn == FT.todayJdn()
        val adj = app.s.kv.int("cal.hijriAdj", 0).coerceIn(-2, 2)
        val big = Custom(64f) { g, w, _ ->
            g.rrect(w - 120f, 8f, 120f, 48f, 24f, C.a(col, .18f))
            g.text(v.cls.fa, w - 60f, 32f, 22f, col, 0, 2)
            g.textFit(if (isToday) "حکم امروز" else "حکم این روز", w - 140f, 22f, w - 150f, 13f, Theme.TEXT2, 1, 1)
            g.textFit(Fa.d(v.hijriDay) + " " + ir.nojum.calendar.saad.Cal.HIJRI_MONTHS[v.hijriMonth - 1] + (if (adj != 0) " (تصحیح ${Fa.d(kotlin.math.abs(adj))}${if (adj > 0) "+" else "-"} روز)" else ""), w - 140f, 46f, w - 150f, 12f, Theme.TEXT3, 1, 0)
        }
        val out = ArrayList<Node>()
        val items = ArrayList<Node>(); items += big
        items += Label("دلیل: " + v.reasonFa, 12.5f, Theme.TEXT, 0, 1, 1.7f)
        items += Label("منبع: " + v.sourceFa, 11.5f, Theme.TEXT2, 0, 1, 1.6f)
        if (v.rules.size > 1) { items += Label("همه‌ی قاعده‌های این روز:", 11.5f, Theme.TEXT3, 1, 1); v.rules.forEach { items += ruleNode(it) } }
        items += FW.note(ir.nojum.calendar.saad.SaadRules.BOUNDARY_FA, 1)
        items += FW.note(ir.nojum.calendar.saad.SaadRules.NO_WEEKDAY_FA, 1)
        // the lunar day changes at sunset: after this evening's sunset the next lunar day is in force
        if (isToday) try {
            val pl = place(); val tz = tzHours(jdn)
            val ss = SaadBridge.at(tz) { ir.nojum.calendar.saad.SaadCalendar.riseSet(jdn, pl)[1] }
            val ssMs = msOf(ss)
            val n = SaadBridge.verdict(jdn + 1)
            if (n != null) items += Label((if (ir.nojum.calendar.saad.SaadRules.lunarShiftAt(Feat.now, ssMs) == 1) "اکنون (پس از غروب ${FT.hm(ssMs)}) روز قمری بعد است: " else "از غروب امروز (${FT.hm(ssMs)}) روز قمری بعد: ") +
                Fa.d(n.hijriDay) + " " + ir.nojum.calendar.saad.Cal.HIJRI_MONTHS[n.hijriMonth - 1] + " · " + n.cls.fa + " (" + n.sourceFa.substringBefore("،") + ")", 12f, AstroDay.colorOf(n.cls), 1, 1, 1.6f)
        } catch (_: Throwable) {}
        items += SelChips(listOf("۲-", "۱-", "بدون تصحیح", "۱+", "۲+"), adj + 2, Theme.accent2, 11f) {
            val d = it - 2; app.s.kv.put("cal.hijriAdj", d); ir.nojum.calendar.gfx.data.Real.setHijriAdjust(d, app.s.kv.str("cal.hijriStarts", "")); Ui.cacheGen++; app.restyle(); app.host.rescheduleAlerts(); refresh() }
        items += FW.note("تصحیح تاریخ قمری (همان تنظیم «تقویم › تصحیح تاریخ قمری»؛ برای هماهنگی با اعلام رسمی ماه)", 1)
        out += FW.card(items)
        return out
    }

    private fun scorpioCard(app: NojumApp, jdn: Int): Node {
        val items = ArrayList<Node>()
        items += FW.title("قمر در عقرب", "زمان‌ها به وقت ${PlaceStore.current.name} · جدول همراه برنامه (assets/astro/scorpio_table.bin)")
        val cur = AstroDay.mode(app.s)
        for (m in listOf(ir.nojum.calendar.astro.ScorpioMode.SIGN, ir.nojum.calendar.astro.ScorpioMode.CONSTELLATION)) {
            val iv = AstroDay.scorpioFor(app.s, jdn, m)
            val head = (if (m == ir.nojum.calendar.astro.ScorpioMode.SIGN) "برجی (۲۱۰° تا ۲۴۰°)" else "صورت فلکی (مرزهای IAU)") + if (m == cur) " · حالت تنظیمات" else ""
            items += Label(head, 12.5f, Theme.TEXT, 1, 1)
            items += if (iv.isEmpty()) Label("در این روز نیست", 12f, Theme.TEXT2, 0, 1)
                else Column(ArrayList<Node>(iv.map { Label("شروع ${AstroDay.hm(app.s, it.start, jdn)} · پایان ${AstroDay.hm(app.s, it.end, jdn)}", 12.5f, AstroDay.RED, 0, 1) }), gap = 2f)
        }
        if (V121.showTrad) items += V121.tag(V121.Kind.TRADITIONAL, SaadBridge.LABEL, Sources.KAFI.book + "، " + Sources.KAFI.ref + " — فقط برای سفر و ازدواج")
        items += V121.tag(V121.Kind.COMPUTED, "طول دایرةالبروجی ماه (زمین‌مرکزی)", "MoonInScorpio / ScorpioTable")
        return FW.card(items)
    }

    private fun monthCard(app: NojumApp, sel: Int): List<Node> {
        val j = ir.nojum.calendar.cal.Jalali.fromJdn(sel)
        val start = ir.nojum.calendar.cal.Jalali.toJdn(j.year, j.month, 1); val len = ir.nojum.calendar.cal.Jalali.monthLength(j.year, j.month)
        val vs = SaadBridge.month(start, len); val today = FT.todayJdn()
        val first = ir.nojum.calendar.cal.CalMath.weekdaySat0(start)
        val rows = (first + len + 6) / 7; val cellH = 46f; val headH = 54f
        val node = Custom(headH + rows * cellH + 6f) { g, w, _ ->
            g.text(ir.nojum.calendar.saad.Cal.JALALI_MONTHS[j.month - 1] + " " + Fa.d(j.year), w - 8f, 16f, 15f, Theme.TEXT, 1, 2)
            val cw = (w - 8f) / 7f
            for (i in 0 until 7) g.text(Fa.weekdays[i], w - 4f - (i + .5f) * cw, 42f, 10.5f, Theme.TEXT3, 0, 1)
            for (d in 1..len) {
                val idx = first + d - 1; val col = idx % 7; val row = idx / 7; val jd = start + d - 1
                val cx = w - 4f - (col + .5f) * cw; val cy = headH + row * cellH + 16f
                // M3E calendar cells: today = filled primary cookie, selected = tonal (secondaryContainer) cookie, drawn at once
                val m = M3.c
                if (jd == today) g.fillPath(Shapes.path("cookie12", cx, cy, 17f), m.primary) else if (jd == sel) g.fillPath(Shapes.path("cookie9", cx, cy, 17f), m.secondaryContainer)
                g.text(Fa.d(d), cx, cy, 14f, if (jd == today) m.onPrimary else if (jd == sel) m.onSecondaryContainer else Theme.TEXT, 0, if (jd == today) 2 else 1)
                val v = vs.getOrNull(d - 1); if (v != null) g.circle(cx, cy + 20f, 3.4f, AstroDay.colorOf(v.cls))
            }
        }
        node.onTapAt = { x, y -> val cw = (node.w - 8f) / 7f
            if (y > headH) { val col = ((node.w - 4f - x) / cw).toInt().coerceIn(0, 6); val row = ((y - headH) / cellH).toInt(); val d = row * 7 + col - first + 1
                if (d in 1..len) { dayOff = start + d - 1 - FT.todayJdn(); refresh() } } }
        node.semItems = { o -> for (d in 1..len) { val v = vs.getOrNull(d - 1); o.text(Fa.d(d) + " " + ir.nojum.calendar.saad.Cal.JALALI_MONTHS[j.month - 1] + ": " + (v?.cls?.fa ?: "—")) } }
        val legend = Custom(24f) { g, w, _ -> var x = w - 8f
            for (c in ir.nojum.calendar.saad.DayClass.values()) { g.circle(x - 5f, 12f, 4f, AstroDay.colorOf(c)); g.text(c.fa, x - 14f, 12f, 11.5f, Theme.TEXT2, 1, 1); x -= 26f + g.textWidth(c.fa, 11.5f, 1) } }
        return listOf(FW.card(FW.title("ماه در یک نگاه", "روی هر روز بزنید تا جزئیاتش را ببینید"), node, legend,
            FW.note("هر نقطه برچسب منبع‌دار همان روز است (مکارم ج۱ ص۴۷۴–۴۷۵ و روزهای نحس سال بحار ج۵۹ ص۵۴).", 1)))
    }

    /** Arabic text (exact) above its Persian translation. */
    private fun quoteNode(ar: String, fa: String): Node = Column(arrayListOf(Label("«$ar»", 14f, Theme.TEXT, 1, 1, 1.9f), Label(fa, 12.5f, Theme.TEXT2, 0, 1, 1.75f)), gap = 6f)
}
