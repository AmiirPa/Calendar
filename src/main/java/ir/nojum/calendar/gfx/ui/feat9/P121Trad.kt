package ir.nojum.calendar.gfx.ui.feat9

import ir.nojum.calendar.astro.*
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.feat.*
import kotlin.math.*
import ir.nojum.calendar.astro.Body as AB

/** v12.1 — lunar mansions, complete (G081–G092, G089 list form, A20). The positions are computed; the rulings are traditional. */
object Mansions121Page : P121() {
    private var method = 0; private var dayOff = 0
    class D(val stays: List<Mansions121.Stay>, val bounds: DoubleArray, val cur: Int)
    private val data = Async<D>()
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        val m = Mansions121.Method.values()[method]
        out += FW.hero("منازل ۲۸گانه‌ی ماه", "موقعیت‌ها محاسبه‌ی علمی · احکام سنتی جداگانه", "moon", 0xFFC9D4FF.toInt())
        out += SelChips(Mansions121.Method.values().map { it.fa }, method) { method = it; refresh() }
        out += FW.note(m.note, 1)
        val jdn = FT.todayJdn() + dayOff
        out += FW.stepper(FT.jLong(jdn), if (dayOff < 0) "روزهای گذشته" else if (dayOff == 0) "امروز" else "روزهای آینده", { dayOff -= 7; refresh() }, { dayOff += 7; refresh() })
        val t0 = Pages1207.localMs(jdn, 0)
        data.load("$method|$jdn", root = { root }) {
            val jde = AstroTime.jdeFromJd(AstroTime.jdFromMillis(t0))
            D(Mansions121.stays(t0 - 2 * 86_400_000L, t0 + 30L * 86_400_000L, m), Mansions121.bounds(m, jde), Mansions121.mansionAt(if (dayOff == 0) Feat.now else t0 + 12 * 3_600_000L, m))
        }
        val d = data.data ?: run { out += FW.note("در حال محاسبه…", 1); return out }
        val cur = Lunar.MANSIONS[d.cur]; val st = Mansions121.star(d.cur)
        out += FW.card(FW.title("منزل ${if (dayOff == 0) "اکنون" else "این روز"}: ${cur.fa} (${cur.ar})", "${Fa.d(d.cur + 1)} از ۲۸ · ${cur.translit}"),
            FW.kv(listOfNotNull("ستاره‌ی شاخص" to "${Mansions121.STARS[d.cur].first}${st?.nameFa?.takeIf { it.isNotEmpty() }?.let { " · $it" } ?: ""}${st?.name?.takeIf { it.isNotEmpty() }?.let { " ($it)" } ?: ""}",
                st?.let { "مختصات ستاره (J2000)" to V121.ltr("${Coords121.hms(it.raDeg)}  ${Coords121.dms(it.decDeg)}") }, st?.let { "قدر ستاره" to FT.num(it.mag, 2) },
                "محدوده‌ی طول دایرةالبروجی" to "${V121.deg(d.bounds[d.cur], 2)} تا ${V121.deg(d.bounds[(d.cur + 1) % 28], 2)} (${V121.deg(AMath.norm360(d.bounds[(d.cur + 1) % 28] - d.bounds[d.cur]), 2)})",
                "صورت منزل" to Mansions121.STARS[d.cur].second), rowH = 34f),
            V121.tag(V121.Kind.COMPUTED, "طول ظاهری ماه (ELP/MPP02) در برابر مرزهای «${m.fa}»؛ ستارگان از کاتالوگ Hipparcos با حرکت خاص", Mansions121.SRC, "ورود و خروج کمتر از ۱ ثانیه"))
        val rows = d.stays.map { s -> val mm = Lunar.MANSIONS[s.index]
            "${Fa.d(s.index + 1)}. ${mm.fa}" to "ورود ${V121.dts(s.enterMs)}\nخروج ${V121.dts(s.exitMs)} · ${FT.num((s.exitMs - s.enterMs) / 3.6e6, 2)} ساعت" }
        out += FW.card(FW.title("ورود، خروج و مدت", "از دو روز پیش تا ۳۰ روز پس از تاریخ بالا"), FW.kv(rows, rowH = 44f))
        // ring of the 28 mansions with the Moon
        val moonLon = Ephemeris.position(AB.MOON, if (dayOff == 0) Feat.now else t0 + 12 * 3_600_000L, false).lonDeg
        out += GlassCard(Custom(260f) { g, w, h -> val cx = w / 2; val cy = h / 2; val R = min(w, h) / 2 - 22f
            g.strokeCircle(cx, cy, R, 1.2f, Theme.HAIRLINE)
            for (i in 0 until 28) { val a = Math.toRadians(-d.bounds[i] + 180); val x1 = cx + (R - 10) * cos(a).toFloat(); val y1 = cy + (R - 10) * sin(a).toFloat(); val x2 = cx + (R + 6) * cos(a).toFloat(); val y2 = cy + (R + 6) * sin(a).toFloat()
                g.line(x1, y1, x2, y2, if (i == d.cur) 2.5f else 1f, if (i == d.cur) Theme.accent else Theme.TEXT3)
                val mid = d.bounds[i] + AMath.norm360(d.bounds[(i + 1) % 28] - d.bounds[i]) / 2; val am = Math.toRadians(-mid + 180)
                g.text(Fa.d(i + 1), cx + (R - 22) * cos(am).toFloat(), cy + (R - 22) * sin(am).toFloat() + 4f, 10f, if (i == d.cur) Theme.accent else Theme.TEXT2, 0, if (i == d.cur) 1 else 0) }
            val am = Math.toRadians(-moonLon + 180); g.circle(cx + R * cos(am).toFloat(), cy + R * sin(am).toFloat(), 7f, 0xFFEDE6CF.toInt())
            g.text("۰° حمل", cx - R - 4f, cy + 4f, 9.5f, Theme.TEXT3, -1)
            g.text("ماه", cx, cy + 4f, 12f, Theme.TEXT2, 0, 1) }, pad = 8f)
        out += FW.card(FW.title("جدول کامل ۲۸ منزل", "ستاره‌ی شاخص و مرز آغاز در روش انتخاب‌شده"),
            FW.kv((0 until 28).map { i -> val mm = Lunar.MANSIONS[i]; "${Fa.d(i + 1)}. ${mm.fa} · ${mm.translit}" to "${Mansions121.STARS[i].first} · آغاز ${V121.deg(d.bounds[i], 2)}" }, rowH = 36f),
            FW.note("توضیح تاریخی: منازل قمر نظام ۲۸ (یا ۲۷) بخشی مسیر ماه در آسمان است که در نجوم عرب پیش از اسلام، هند (نکشتره) و چین (شیو) دیده می‌شود. ابوریحان بیرونی در التفهیم ستاره‌های هر منزل را برمی‌شمارد و یادآور می‌شود که منازل برابرِ ۱۲°۵۱′ قراردادی‌اند و ستارگان با تقدیم اعتدالین جابه‌جا شده‌اند؛ برای همین سه روش مرزبندی اینجا هست."),
            V121.tag(V121.Kind.REFERENCE, "فهرست ستاره‌های شاخص", Mansions121.SRC))
        out += V121.trad { listOf(FW.card(FW.title("حکم سنتی منزل ${cur.fa}", "تفسیر سنتی — نه پیش‌بینی علمی"),
            FW.note("احکام اختیارات هر منزل در صفحه‌ی «منازل ماه» و «اختیارات» با منبع آمده است؛ این صفحه فقط موقعیت علمی را می‌دهد.", 1),
            Button("باز کردن احکام منزل", "book", false) { app.openFeature("mansions6") },
            V121.tag(V121.Kind.TRADITIONAL, "متون اختیارات نجومی", "منبع هر حکم در همان صفحه"))) }
        return out
    }
}

/** v12.1 — Qamar dar Aqrab, four methods side by side (G061 G065–G078, A19, I17). */
object Scorpio121 : P121() {
    private var year = 0; private var topo = false
    class Row(val name: String, val list: List<TimeInterval>)
    class D(val methods: List<Row>, val edges: List<Array<String>>)
    private val data = Async<D>()
    val NAMES = listOf("۱. صورت فلکی (مرزهای IAU ۱۹۳۰)", "۲. برج استوایی (۲۱۰° تا ۲۴۰°)", "۳. برج نجومی (لاهیری)", "۴. سنتی: منازل اکلیل، قلب، شوله")
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        val jy = FT.jalali(FT.todayJdn()).year + year
        out += FW.hero("قمر در عقرب: چهار روش", "سال ${Fa.d(jy)} · هر روش جدا با تعریف و منبع", "moon", 0xFFFF8A80.toInt())
        out += FW.stepper("سال ${Fa.d(jy)}", "آرشیو و آینده: هر سال از ۱۳۰۰ تا ۱۵۰۰", { year--; refresh() }, { year++; refresh() })
        out += SelChips(listOf("زمین‌مرکزی (مانند تقویم‌ها)", "از دید محل من (توپوسنتریک)"), if (topo) 1 else 0) { topo = it == 1; refresh() }
        val from = Pages1207.localMs(ir.nojum.calendar.cal.Jalali.toJdn(jy, 1, 1), 0); val to = Pages1207.localMs(ir.nojum.calendar.cal.Jalali.toJdn(jy + 1, 1, 1), 0)
        data.load("$jy|$topo|${PlaceStore.current.id}", root = { root }) {
            val o = if (topo) V121.obs() else null
            val ms = listOf(Row(NAMES[0], MoonInScorpio.intervals(from, to, ScorpioMode.CONSTELLATION, Ayanamsa.NONE, o)), Row(NAMES[1], MoonInScorpio.intervals(from, to, ScorpioMode.SIGN, Ayanamsa.NONE, o)),
                Row(NAMES[2], MoonInScorpio.intervals(from, to, ScorpioMode.SIGN, Ayanamsa.LAHIRI, o)), Row(NAMES[3], Mansions121.scorpioByMansions(from, to)))
            // difference table, anchored on method 2 (tropical sign)
            val ed = ms[1].list.map { base -> val cells = ArrayList<String>(); cells += FT.jShort(FT.jdnOf(base.startMs))
                for (k in listOf(0, 2, 3)) { val m = ms[k].list.minByOrNull { abs((it.startMs + it.endMs) / 2 - (base.startMs + base.endMs) / 2) }
                    cells += if (m == null || abs(m.startMs - base.startMs) > 6 * 86_400_000L) "—" else "${sgn((m.startMs - base.startMs) / 60000)} / ${sgn((m.endMs - base.endMs) / 60000)}" }
                cells.toTypedArray() }
            D(ms, ed)
        }
        val d = data.data ?: run { out += FW.note("در حال محاسبه‌ی چهار روش برای یک سال…", 1); return out }
        out += FW.card(FW.title("اختلاف روش‌ها با روش ۲ (دقیقه)", "ورود / خروج؛ مثبت = دیرتر"),
            FW.kv(d.edges.map { e -> e[0] to "صورت: ${e[1]} · لاهیری: ${e[2]} · منازل: ${e[3]}" }, rowH = 34f),
            FW.note("چرا فرق دارند؟ روش ۱ مرز واقعی صورت فلکی عقرب را می‌سنجد (ماه گاهی از صورت حوّا می‌گذرد و عرضش مهم است)؛ روش ۲ برج قراردادی ۳۰ درجه‌ای از اعتدال بهاری است؛ روش ۳ همان برج در زودیاک ستاره‌ای است و حدود ۲۴° (تقدیم اعتدالین) جابه‌جاست؛ روش ۴ از ستاره‌های منازل عقرب پیروی می‌کند."))
        for ((k, r) in d.methods.withIndex()) {
            out += FW.card(FW.title(r.name, "${Fa.d(r.list.size)} دوره در سال ${Fa.d(jy)}"),
                FW.kv(r.list.map { iv -> val a = Ephemeris.position(AB.MOON, iv.startMs, false)
                    "${V121.dts(iv.startMs)}" to "تا ${V121.dts(iv.endMs)} · ${FT.num(iv.durationMs / 3.6e6, 2)} ساعت\nورود: λ ${V121.deg(a.lonDeg, 3)} β ${V121.deg(a.latDeg, 2)} · RA ${V121.ltr(Coords121.hms(a.raDeg))} Dec ${V121.ltr(Coords121.dms(a.decDeg))}" }, rowH = 50f),
                when (k) {
                    0 -> V121.tag(V121.Kind.COMPUTED, "مرزهای رسمی IAU (Delporte 1930، اعتدال B1875)؛ " + (if (topo) "توپوسنتریک" else "زمین‌مرکزی"), "ELP/MPP02 + IAU 1930", "کمتر از ۵ ثانیه")
                    1 -> V121.tag(V121.Kind.COMPUTED, "طول دایرةالبروجی ظاهری ماه، اعتدال حقیقی همان تاریخ؛ ayanamsa: ندارد (استوایی)", "ELP/MPP02", "کمتر از ۵ ثانیه")
                    2 -> V121.tag(V121.Kind.COMPUTED, "همان، منهای ayanamsa لاهیری (${V121.deg(Ayanamsa.LAHIRI.degreesAt(from), 4)} در آغاز سال)", "ELP/MPP02 + Lahiri (Indian Ephemeris)", "کمتر از ۵ ثانیه")
                    else -> V121.tag(V121.Kind.TRADITIONAL, "عبور ماه از منازل ۱۷ تا ۱۹ با مرز ستاره‌ی شاخص (روش ۴ تعریف قراردادی همین برنامه بر پایه‌ی فهرست منازل است، نه جدول تاریخی چاپی)", Mansions121.SCORPIO_TRAD_SRC)
                })
        }
        out += FW.card(FW.note("زمان‌ها با ثانیه و به وقت ${PlaceStore.current.name}. جدول آماده‌ی سال‌های ۱۳۰۰ تا ۱۵۰۰ از همین موتور تولید شده (ScorpioTable) و با ریشه‌یابی دوباره قابل بازتولید است؛ روش‌های ۳ و ۴ و حالت توپوسنتریک همیشه از نو محاسبه می‌شوند."),
            V121.tag(V121.Kind.TRADITIONAL, "حکم «پرهیز در قمر در عقرب» باور سنتی است؛ زمان‌ها محاسبه‌ی علمی‌اند", "متون اختیارات؛ زمان: موتور همین برنامه"))
        return out
    }
    private fun sgn(m: Long) = (if (m > 0) "+" else if (m < 0) "−" else "") + Fa.d(abs(m))
}
