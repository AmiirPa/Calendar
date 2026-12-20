package ir.nojum.calendar.gfx.ui.feat9

import ir.nojum.calendar.astro.*
import ir.nojum.calendar.cal.MoonCalc
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.feat.*
import kotlin.math.*
import ir.nojum.calendar.astro.Body as AB

/** v12.1 — Moon detail (G035 G039 G040 G043 G046 G052 G053 G054 G055 R12 R13 A11–A13). */
object MoonDetail121 : P121() {
    private var dayOff = 0; private var cmpOff = 365
    class D(val info: MoonInfo, val pos: BodyPosition, val node: MoonEvents.NodeState, val nodes: List<MoonEvents.NodeCrossing>, val aps: List<MoonEvents.Apsis>,
            val info2: MoonInfo, val pos2: BodyPosition, val track: FloatArray, val csv: String)
    private val data = Async<D>()
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>(); val c = PlaceStore.current; val o = V121.obs()
        val jdn = FT.todayJdn() + dayOff; val t = if (dayOff == 0) Feat.now else Pages1207.localMs(jdn, 21)
        out += FW.hero("ماه با جزئیات", "${FT.jLong(jdn)} · به افق ${c.name}", "moon", 0xFFC9D4FF.toInt())
        out += FW.stepper(FT.jLong(jdn), if (dayOff == 0) "اکنون" else "ساعت ۲۱ به وقت محلی", { dayOff--; refresh() }, { dayOff++; refresh() })
        data.load("$jdn|$cmpOff|${c.id}", root = { root }) {
            val p = Ephemeris.position(AB.MOON, t, true)
            val t2 = t + cmpOff * 86_400_000L
            val n0 = Pages1207.localMs(jdn, 0)
            val tr = FloatArray(49 * 2) { k -> val i = k / 2; val tm = n0 + i * 1_800_000L; if (k % 2 == 0) i / 2f else V121.horizontal(AB.MOON, tm, o).altitudeDeg.toFloat() }
            val sb = StringBuilder("utc_iso,local,illum_pct,phase_angle_deg,lon_deg,lat_deg,ra_deg,dec_deg,dist_km,alt_deg,az_deg\n")
            for (h in 0 until 24) { val tm = n0 + h * 3_600_000L; val i = Lunar.info(tm); val q = Ephemeris.position(AB.MOON, tm, false); val hz = V121.horizontal(AB.MOON, tm, o)
                sb.append("${java.time.Instant.ofEpochMilli(tm)},${FT.zdt(tm).toLocalDateTime()},${"%.2f".format(java.util.Locale.US, i.illumination * 100)},${"%.3f".format(java.util.Locale.US, i.phaseAngleDeg)},${"%.5f".format(java.util.Locale.US, q.lonDeg)},${"%.5f".format(java.util.Locale.US, q.latDeg)},${"%.5f".format(java.util.Locale.US, q.raDeg)},${"%.5f".format(java.util.Locale.US, q.decDeg)},${"%.1f".format(java.util.Locale.US, q.distanceKm)},${"%.3f".format(java.util.Locale.US, hz.altitudeDeg)},${"%.3f".format(java.util.Locale.US, hz.azimuthDeg)}\n") }
            D(Lunar.info(t), p, MoonEvents.nodeState(t), MoonEvents.nodeCrossings(t - 15 * 86_400_000L, t + 60 * 86_400_000L), MoonEvents.apsides(t - 15 * 86_400_000L, t + 60 * 86_400_000L),
                Lunar.info(t2), Ephemeris.position(AB.MOON, t2, false), tr, sb.toString())
        }
        val d = data.data ?: run { out += FW.note(if (data.error != null) "محاسبه انجام نشد." else "در حال محاسبه…", 1); return out }
        val i = d.info; val p = d.pos
        out += FW.card(FW.title("فاز و روشنایی", i.phaseNameFa),
            FW.kv(listOf("روشنایی" to "${FT.num(i.illumination * 100, 1)}٪", "زاویه‌ی فاز (خورشید–ماه–زمین)" to V121.deg(i.phaseAngleDeg, 2),
                "کشیدگی از خورشید" to V121.deg(i.elongationDeg, 2), "سن ماه" to "${FT.num(i.ageDays, 2)} روز (${FT.num(i.ageDays * 24, 1)} ساعت)",
                "قطر ظاهری" to "${FT.num(i.diameterArcsec / 60, 2)}′", "فاصله‌ی مرکز به مرکز" to V121.km(i.distanceKm),
                "زاویه‌ی لبه‌ی روشن" to V121.deg(i.brightLimbAngleDeg, 1)), rowH = 34f),
            V121.tag(V121.Kind.COMPUTED, "ELP/MPP02، زمین‌مرکزی، ظاهری (نور-زمان، ابیراهی، ترقص)", Events121.SRC_ENGINE, "کمتر از ۲″ در موقعیت"))
        out += FW.card(FW.title("مختصات ماه", "دستگاه‌های مختلف؛ لحظه‌ی بالا"),
            FW.kv(listOf("بعد (RA)، استوایی حقیقی همان تاریخ" to V121.ltr(Coords121.hms(p.raDeg)), "میل (Dec)" to V121.ltr(Coords121.dms(p.decDeg)),
                "طول دایرةالبروجی ظاهری" to V121.deg(p.lonDeg, 4), "عرض دایرةالبروجی" to V121.deg(p.latDeg, 4),
                "سرعت طولی" to "${FT.num(p.lonSpeedDegPerDay, 3)}° در روز",
                "ارتفاع و سمت از ${PlaceStore.current.name}" to V121.horizontal(AB.MOON, if (dayOff == 0) Feat.now else Pages1207.localMs(FT.todayJdn() + dayOff, 21), V121.obs()).let { "${V121.deg(it.altitudeDeg, 1)} · سمت ${V121.deg(it.azimuthDeg, 1)}" }), rowH = 34f),
            V121.tag(V121.Kind.COMPUTED, "بعد/میل: استوای حقیقی و اعتدال همان تاریخ (of date)؛ ارتفاع: توپوسنتریک، " + V121.refrNote(), Events121.SRC_ENGINE, "کمتر از ۲″"))
        val n = d.node
        out += FW.card(FW.title("گره‌های مداری ماه", "رأس و ذنب — محل تلاقی مدار ماه با دایرةالبروج"),
            FW.kv(listOf("گره‌ی صعودی حقیقی (رأس)" to V121.deg(n.trueNodeDeg, 3), "گره‌ی صعودی میانگین" to V121.deg(n.meanNodeDeg, 3),
                "فاصله‌ی ماه از نزدیک‌ترین گره" to "${V121.deg(n.nearestDeg, 2)} تا ${n.nearest}", "عرض ماه" to V121.deg(n.moonLatDeg, 3)) +
                d.nodes.filter { it.ms > Feat.now - 86_400_000L }.take(5).map { (if (it.ascending) "عبور از گره‌ی صعودی" else "عبور از گره‌ی نزولی") to V121.dts(it.ms) }, rowH = 34f),
            FW.note("گرفت‌ها فقط وقتی رخ می‌دهند که ماه نو یا بدر نزدیک یکی از گره‌ها باشد."),
            V121.tag(V121.Kind.COMPUTED, "عبور = صفر شدن عرض دایرةالبروجی ظاهری (ریشه‌یابی دوبخشی)؛ گره‌ی حقیقی: نظریه‌ی ماه", Events121.SRC_ENGINE, "کمتر از ۳۰ ثانیه نسبت به astronomy-engine (test/v121)"))
        out += FW.card(FW.title("حضیض و اوج ماه", "نزدیک‌ترین و دورترین فاصله در هر ماه"),
            FW.kv(d.aps.filter { it.ms > Feat.now - 86_400_000L }.take(6).map { (if (it.perigee) "حضیض" else "اوج") to "${V121.dt(it.ms)} · ${V121.km(it.distKm)}" }, rowH = 34f),
            FW.note("ابرماه در این برنامه: بدر یا ماه نو در فاصله‌ی کمتر از ${FT.group(Lunar.SUPERMOON_KM.toLong())} کیلومتر (تعریف رایج ناسا/timeanddate؛ تعریف‌های دیگر هم وجود دارد)."),
            V121.tag(V121.Kind.COMPUTED, "کمینه/بیشینه‌ی فاصله‌ی زمین‌مرکزی با جست‌وجوی طلایی", Events121.SRC_ENGINE, "حدود ۲ دقیقه در زمان، ۱۵ کیلومتر در فاصله"))
        out += FW.card(FW.title("لیبراسیون", "نوسان ظاهری که بخش بیشتری از سطح ماه را نشان می‌دهد"),
            FW.kv(listOf("در طول" to V121.deg(i.librationLonDeg, 2) + if (i.librationLonDeg > 0) " (لبه‌ی شرقی بیشتر دیده می‌شود)" else " (لبه‌ی غربی بیشتر دیده می‌شود)",
                "در عرض" to V121.deg(i.librationLatDeg, 2) + if (i.librationLatDeg > 0) " (قطب شمال ماه)" else " (قطب جنوب ماه)"), rowH = 34f),
            V121.tag(V121.Kind.COMPUTED, "Meeus فصل ۵۳ (نوری + فیزیکی)", "Meeus, Astronomical Algorithms", "حدود ۰٫۰۱°"))
        val tr = d.track
        out += FW.card(FW.title("ارتفاع ماه در این روز", "از نیمه‌شب تا نیمه‌شب، هر نیم ساعت · ${V121.refrNote()}"),
            Custom(170f) { g, w, h -> Chart.draw(g, w, h, 0f, 24f, -90f, 90f, listOf(Chart.Series(0xFFEDE6CF.toInt(), tr), Chart.Series(0x55FFFFFF, floatArrayOf(0f, 0f, 24f, 0f), 1f)),
                (0..24 step 6).map { it.toFloat() to Fa.two(it) + ":۰۰" }, listOf(-60f, -30f, 0f, 30f, 60f).map { it to Fa.d(it.toInt()) + "°" }) },
            Button("اشتراک جدول ساعتی (CSV)", "share", false) { app.host.action("share", d.csv) },
            V121.tag(V121.Kind.COMPUTED, "توپوسنتریک، ${V121.refrNote()}", Events121.SRC_ENGINE))
        val j2 = d.info2
        out += FW.card(FW.title("مقایسه‌ی دو تاریخ", "همین لحظه و ${Fa.d(abs(cmpOff))} روز ${if (cmpOff > 0) "بعد" else "قبل"}"),
            SelChips(listOf("−۳۶۵", "−۳۰", "+۷", "+۳۰", "+۳۶۵", "+۶۸۰۰ (چرخه‌ی ساروس ≈۱۸ سال)"), listOf(-365, -30, 7, 30, 365, 6585).indexOf(cmpOff).coerceAtLeast(0)) { cmpOff = listOf(-365, -30, 7, 30, 365, 6585)[it]; refresh() },
            FW.kv(listOf("روشنایی" to "${FT.num(i.illumination * 100, 1)}٪  ←→  ${FT.num(j2.illumination * 100, 1)}٪", "فاز" to "${i.phaseNameFa}  ←→  ${j2.phaseNameFa}",
                "فاصله" to "${V121.km(i.distanceKm)}  ←→  ${V121.km(j2.distanceKm)}", "قطر ظاهری" to "${FT.num(i.diameterArcsec / 60, 2)}′  ←→  ${FT.num(j2.diameterArcsec / 60, 2)}′",
                "طول دایرةالبروجی" to "${V121.deg(p.lonDeg, 1)}  ←→  ${V121.deg(d.pos2.lonDeg, 1)}"), rowH = 34f),
            Custom(120f) { g, w, h -> val r = h / 2 - 8f
                for ((k, inf) in listOf(i, j2).withIndex()) { val cx = if (k == 0) w * .72f else w * .28f; val rr = r * (inf.diameterArcsec / 2000.0).toFloat()
                    g.planet("tex/moon.webp", cx, h / 2, rr, if (inf.waxing) 90f else -90f, inf.illumination.toFloat()) } })
        return out
    }
}

/** v12.1 — crescent visibility (G218–G224, G004, R17, R18, A15, A17). */
object Crescent121 : P121() {
    private var model = 1; private var monthOff = 0
    class Ev(val jdn: Int, val c: MoonCalc.Crescent?)
    class D(val conj: Long, val evenings: List<Ev>, val cities: List<Triple<String, Int, MoonCalc.Crescent?>>, val grid: Array<IntArray>, val gridJdn: Int)
    private val data = Async<D>()
    val CITIES = listOf(Triple("تهران", 35.69, 51.39), Triple("مشهد", 36.30, 59.60), Triple("اصفهان", 32.65, 51.67), Triple("شیراز", 29.59, 52.58),
        Triple("تبریز", 38.08, 46.29), Triple("اهواز", 31.32, 48.67), Triple("بندرعباس", 27.18, 56.27), Triple("زاهدان", 29.50, 60.86), Triple("مکه", 21.42, 39.83),
        Triple("نجف", 32.00, 44.33), Triple("استانبول", 41.01, 28.98), Triple("کابل", 34.53, 69.17), Triple("لاهور", 31.55, 74.34), Triple("قاهره", 30.04, 31.24), Triple("رباط", 34.02, -6.83))
    fun zone(c: MoonCalc.Crescent?, m: Int): Pair<String, Int> {
        if (c == null) return "ماه پیش از خورشید غروب می‌کند / پس از مقارنه نیست" to 0xFF888888.toInt()
        return if (m == 0) when (c.yallop) { MoonCalc.Zone.A -> "A: با چشم آسان" to 0xFF2FBF71.toInt(); MoonCalc.Zone.B -> "B: با چشم در شرایط خوب" to 0xFF8BD450.toInt()
            MoonCalc.Zone.C -> "C: شاید نیاز به ابزار برای یافتن" to 0xFFE8C547.toInt(); MoonCalc.Zone.D -> "D: فقط با ابزار" to 0xFFF29A38.toInt()
            MoonCalc.Zone.E -> "E: حتی با تلسکوپ نه" to 0xFFE5484D.toInt(); else -> "F: ناممکن (زیر حد دانجون)" to 0xFF666666.toInt() }
        else when (c.odeh) { MoonCalc.Zone.A -> "A: با چشم غیرمسلح دیده می‌شود" to 0xFF2FBF71.toInt(); MoonCalc.Zone.B -> "B: با ابزار، شاید با چشم" to 0xFF8BD450.toInt()
            MoonCalc.Zone.C -> "C: فقط با ابزار" to 0xFFF29A38.toInt(); else -> "D: حتی با ابزار نه" to 0xFFE5484D.toInt() }
    }
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>(); val c = PlaceStore.current
        out += FW.hero("رؤیت هلال", "پیش‌بینی هندسی — نه اعلام رسمی ماه", "moon", 0xFFE8D9A8.toInt())
        out += SelChips(listOf("معیار یالوپ (q)", "معیار عوده (V)"), model) { model = it; refresh() }
        val nm0 = Lunar.nextPhase(Feat.now - 20L * 86_400_000L, PhaseType.values().first { it.targetDeg == 0.0 }).epochMs
        val conj = nm0 + monthOff * 2_551_443_000L
        out += FW.stepper("ماه نو ${FT.jShort(FT.jdnOf(conj))}", "مقارنه‌ی بعدی/قبلی", { monthOff--; refresh() }, { monthOff++; refresh() })
        data.load("$monthOff|${c.id}", root = { root }) {
            val cj = Lunar.nextPhase(conj - 5L * 86_400_000L, PhaseType.values().first { it.targetDeg == 0.0 }).epochMs
            val j0 = FT.jdnOf(cj)
            val ev = (0..2).map { Ev(j0 + it, MoonCalc.crescent(j0 + it, c.lat, c.lon, c.elev)) }
            val cs = CITIES.flatMap { (n, la, lo) -> (0..1).map { k -> Triple(n, j0 + k, MoonCalc.crescent(j0 + k, la, lo, 0.0)) } }
            // world map grid: lat −60..60 step 6, lon −180..180 step 9, evening of the first day after conjunction where Yallop ≥ C somewhere
            val gj = j0 + 1
            val grid = Array(21) { r -> IntArray(41) { k -> val cr = MoonCalc.crescent(gj, 60.0 - r * 6, -180.0 + k * 9, 0.0)
                if (cr == null) 0 else if (model == 0) cr.yallop.ordinal + 1 else cr.odeh.ordinal + 1 } }
            D(cj, ev, cs, grid, gj)
        }
        val d = data.data ?: run { out += FW.note(if (data.error != null) "محاسبه انجام نشد." else "در حال محاسبه‌ی ۸۶۱ نقطه‌ی نقشه…", 1); return out }
        out += FW.card(FW.title("مقارنه (ماه نو نجومی)", V121.dts(d.conj)),
            FW.note("زمان مقارنه لحظه‌ی هم‌طولی ماه و خورشید است و هلال در آن لحظه دیدنی نیست. امکان رؤیت فقط عصرِ پس از مقارنه، وقتی ماه به اندازه‌ی کافی از خورشید دور و پس از آن غروب کند، بررسی می‌شود."),
            V121.tag(V121.Kind.COMPUTED, "طول ظاهری ماه = طول ظاهری خورشید", Events121.SRC_ENGINE, "کمتر از ۱ ثانیه"))
        for (e in d.evenings) {
            val cr = e.c; val (zt, zc) = zone(cr, model)
            out += FW.card(FW.title("عصر ${FT.jLong(e.jdn)} · ${c.name}", zt),
                if (cr == null) FW.note("در این عصر شرط پایه برقرار نیست (غروب ماه پیش از خورشید یا مقارنه پس از غروب).") else FW.kv(listOf(
                    "غروب خورشید" to FT.hm(AstroTime.millisFromJd(cr.sunsetJd)), "غروب ماه" to FT.hm(AstroTime.millisFromJd(cr.moonsetJd)),
                    "مکث (فاصله‌ی غروب‌ها)" to "${FT.num(cr.lagMin, 0)} دقیقه", "سن هلال در بهترین زمان" to "${FT.num(cr.ageHours, 1)} ساعت",
                    "بهترین زمان (یالوپ: غروب + ۴/۹ مکث)" to FT.hm(AstroTime.millisFromJd(cr.bestJd)), "ارتفاع ماه (توپوسنتریک)" to V121.deg(cr.moonAltTopo, 2),
                    "جدایی (ARCL)" to V121.deg(cr.arcl, 2), "اختلاف ارتفاع (ARCV)" to V121.deg(cr.arcv, 2), "اختلاف سمت (DAZ)" to V121.deg(cr.daz, 2),
                    "ضخامت هلال (W′)" to "${FT.num(cr.widthArcmin, 2)}′", "q یالوپ" to FT.num(cr.yallopQ, 3) + " (${cr.yallop.name})", "V عوده" to FT.num(cr.odehV, 2) + " (${cr.odeh.name})"), rowH = 32f),
                Custom(10f) { g, w, h -> g.rrect(0f, 2f, w, 6f, 3f, zc) })
        }
        out += FW.card(FW.title("شهرها (دو عصر نخست)", if (model == 0) "معیار یالوپ" else "معیار عوده"),
            FW.kv(d.cities.map { (n, j, cr) -> "$n · ${FT.jNoYear(j)}" to zone(cr, model).first }, rowH = 32f))
        val gr = d.grid
        out += FW.card(FW.title("نقشه‌ی رؤیت · عصر ${FT.jLong(d.gridJdn)}", "عرض ۶۰ جنوبی تا ۶۰ شمالی، هر ۶° در ۹°"),
            Custom(200f) { g, w, h -> val cw = w / 41; val ch = (h - 18f) / 21
                for (r in 0 until 21) for (k in 0 until 41) { val v = gr[r][k]; val col = when (if (model == 0) v else v) { 0 -> 0x22888888; 1 -> 0xCC2FBF71.toInt(); 2 -> 0xCC8BD450.toInt(); 3 -> 0xCCE8C547.toInt(); 4 -> 0xCCF29A38.toInt(); 5 -> 0xCCE5484D.toInt(); else -> 0x88666666.toInt() }
                    g.rect(w - (k + 1) * cw, r * ch, cw - .5f, ch - .5f, col) }
                // Iran marker (lon 44–63, lat 25–40); map drawn with east on the LEFT? no — west on the right for RTL reading would mislead: east = left edge mirrored
                g.text("۱۸۰° غرب", w - 2f, h - 3f, 9.5f, Theme.TEXT3, 1); g.text("۱۸۰° شرق", 2f, h - 3f, 9.5f, Theme.TEXT3, -1); g.text("نصف‌النهار گرینویچ", w / 2, h - 3f, 9.5f, Theme.TEXT3, 0)
                val ix = w - ((53.0 + 180) / 9 + .5).toFloat() * cw; val iy = ((60 - 32.5) / 6 + .5).toFloat() * ch; g.strokeCircle(ix, iy, 5f, 1.5f, Theme.TEXT) },
            FW.note("سبز: آسان با چشم · زرد: شرایط خوب یا ابزار · نارنجی: فقط ابزار · قرمز: ناممکن · خاکستری: شرط پایه برقرار نیست. دایره: ایران. غرب در راست، شرق در چپ نقشه."),
            V121.tag(V121.Kind.FORECAST, "پارامترهای هندسی محاسبه‌اند؛ دیدن واقعی به جو، ابر، آلودگی نوری و چشم ناظر بستگی دارد", "Yallop (1997) NAO TN 69؛ Odeh (2004) Experimental Astronomy 18", "مرز مناطق تقریبی است"))
        // R18 morning crescent (last visibility before conjunction)
        val mc = run { val jd = FT.jdnOf(d.conj) - 1; val o = V121.obs()
            val t = (0 until 360).map { Pages1207.localMs(jd, 3) + it * 60_000L }.firstOrNull { V121.horizontal(AB.SUN, it, o).altitudeDeg > -0.83 } ?: return@run null
            val hm = V121.horizontal(AB.MOON, t, o); val e = Ephemeris.elongationDeg(AB.MOON, t); Triple(t, hm.altitudeDeg, e) }
        if (mc != null) out += FW.card(FW.title("هلال صبحگاهی (پیش از مقارنه)", "طلوع خورشید ${FT.jLong(FT.jdnOf(mc.first))}"),
            FW.kv(listOf("ارتفاع ماه هنگام طلوع خورشید" to V121.deg(mc.second, 2), "جدایی از خورشید" to V121.deg(mc.third, 2), "ساعت مانده تا مقارنه" to FT.num((d.conj - mc.first) / 3.6e6, 1)), rowH = 32f),
            FW.note("آخرین هلال کاهنده را بامداد پیش از مقارنه می‌توان جست؛ همان قاعده‌ی جدایی و ارتفاع اینجا هم برقرار است."),
            V121.tag(V121.Kind.FORECAST, "ارتفاع توپوسنتریک هنگام طلوع هندسی خورشید (−۰٫۸۳°)", Events121.SRC_ENGINE))
        // G222/A17 observation report vs prediction
        val key = "cres.obs.${FT.jdnOf(d.conj)}"
        val rep = V121.s().str(key, "")
        out += FW.card(FW.title("گزارش رؤیت واقعی", "کنار پیش‌بینی ثبت می‌شود؛ فقط روی همین گوشی"),
            FW.note(if (rep.isEmpty()) "برای این ماه گزارشی ثبت نشده است." else rep, 1, Theme.TEXT2, 13f),
            SelChips(listOf("دیده شد با چشم", "دیده شد با ابزار", "دیده نشد", "اعلام رسمی: ماه نو", "پاک کردن"), -1) { k ->
                val txt = listOf("دیده شد با چشم", "دیده شد با ابزار", "دیده نشد", "اعلام رسمی دفتر استهلال: آغاز ماه", "")[k]
                V121.s().put(key, if (txt.isEmpty()) null else "$txt · ثبت ${V121.dt(Feat.now)} · مکان ${c.name}"); refresh() },
            V121.tag(V121.Kind.FORECAST, "مقایسه‌ی پیش‌بینی با گزارش کاربر یا اعلام رسمی"))
        return out
    }
}
