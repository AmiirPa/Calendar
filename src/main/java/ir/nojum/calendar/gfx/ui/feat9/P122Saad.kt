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

    /** Arabic text (exact) above its Persian translation. */
    private fun quoteNode(ar: String, fa: String): Node = Column(arrayListOf(Label("«$ar»", 14f, Theme.TEXT, 1, 1, 1.9f), Label(fa, 12.5f, Theme.TEXT2, 0, 1, 1.75f)), gap = 6f)
}
