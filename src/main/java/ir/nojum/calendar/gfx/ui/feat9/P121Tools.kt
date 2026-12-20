package ir.nojum.calendar.gfx.ui.feat9

import ir.nojum.calendar.astro.*
import ir.nojum.calendar.astro.EvCat
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.feat.*
import kotlin.math.*
import ir.nojum.calendar.astro.Body as AB

/** v12.1 — astronomical «today» dashboard (G283–G286, G019 list, R-pages home). */
object Today121 : P121() {
    class D(val moon: MoonInfo, val mansion: Int, val node: MoonEvents.NodeState, val planets: List<Triple<AB, Horizontal, Boolean>>, val tonight: List<AstroEvent>, val showers: List<Meteors121.Peak>,
            val qamar: TimeInterval?, val sunRs: RiseSetResult?, val moonRs: RiseSetResult?, val hour: String?)
    private val data = Async<D>()
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>(); val c = PlaceStore.current; val o = V121.obs()
        out += FW.hero("امروز نجومی", "${FT.jLong(FT.todayJdn())} · ${c.name}", "star", Theme.accent)
        data.load("${FT.todayJdn()}|${c.id}|${Feat.now / 600_000L}", root = { root }) {
            val now = Feat.now; val day = FT.todayJdn(); val n0 = Pages1207.localMs(day, 12); val n1 = Pages1207.localMs(day + 1, 12)
            val pl = listOf(AB.MERCURY, AB.VENUS, AB.MARS, AB.JUPITER, AB.SATURN).map { b -> Triple(b, V121.horizontal(b, now, o), Ephemeris.position(b, now, true).retrograde) }
            val ev = Events121.generate(n0, n1, o, setOf(EvCat.LUNAR, EvCat.PLANET, EvCat.SOLAR, EvCat.ECLIPSE))
            val y = java.time.Instant.ofEpochMilli(now).atZone(FT.zone()).year
            val sh = Meteors121.LIST.filter { it.zhr !in 0..4 }.map { Meteors121.peak(it, y, o) }.filter { now in it.startMs until it.endMs }
            val q = MoonInScorpio.current(now, ScorpioMode.SIGN) ?: MoonInScorpio.next(now, ScorpioMode.SIGN)
            val hr: String? = null
            D(Lunar.info(now), Mansions121.mansionAt(now, Mansions121.Method.EQUAL_TROPICAL), MoonEvents.nodeState(now), pl, ev, sh, q,
                try { RiseSet.of(AB.SUN, FT.localDate(day), FT.zone(), o) } catch (_: Throwable) { null }, try { RiseSet.of(AB.MOON, FT.localDate(day), FT.zone(), o) } catch (_: Throwable) { null }, hr)
        }
        val d = data.data ?: run { out += FW.note("در حال محاسبه…", 1); return out }
        out += FW.card(FW.title("خورشید و ماه", "${d.moon.phaseNameFa} · ${FT.num(d.moon.illumination * 100, 0)}٪ روشن"),
            FW.kv(listOf("طلوع / غروب خورشید" to "${d.sunRs?.rise?.let { FT.hm(it) } ?: "—"} / ${d.sunRs?.set?.let { FT.hm(it) } ?: "—"}",
                "طلوع / غروب ماه" to "${d.moonRs?.rise?.let { FT.hm(it) } ?: "—"} / ${d.moonRs?.set?.let { FT.hm(it) } ?: "—"}",
                "منزل ماه" to "${Lunar.MANSIONS[d.mansion].fa} (${Fa.d(d.mansion + 1)} از ۲۸)", "گره‌ها" to "ماه ${V121.deg(d.node.nearestDeg, 1)} از ${d.node.nearest} · رأس حقیقی ${V121.deg(d.node.trueNodeDeg, 1)}"), rowH = 32f),
            V121.tag(V121.Kind.COMPUTED, "موتور همین برنامه؛ طلوع/غروب با ${V121.refrNote()}", Events121.SRC_ENGINE))
        out += FW.card(FW.title("سیارات همین حالا", "ارتفاع از افق ${c.name}"),
            FW.kv(d.planets.map { (b, h, r) -> b.fa to "${if (h.altitudeDeg > 0) "بالای افق" else "زیر افق"} · ${V121.deg(h.altitudeDeg, 0)} · ${Pages1209.dir(h.azimuthDeg)}${if (r) " · رجعی" else ""}" }, rowH = 30f),
            Button("هر سیاره جدا", "planet", false) { app.openFeature("v121-planets") })
        out += FW.card(FW.title("رویدادهای امروز تا فردا ظهر", "${Fa.d(d.tonight.size)} رویداد"),
            if (d.tonight.isEmpty()) FW.note("رویداد نجومی محاسبه‌شده‌ای در این بازه نیست.") else FW.kv(d.tonight.map { it.title to V121.dt(it.peakMs) }, rowH = 30f),
            Button("تقویم رویدادها", "calendar", false) { app.openFeature("v121-events") })
        out += FW.card(FW.title("بارش‌های شهابی فعال", if (d.showers.isEmpty()) "بارش مهمی فعال نیست" else d.showers.joinToString("، ") { it.shower.fa }),
            if (d.showers.isEmpty()) FW.note("فهرست کامل در «بارش‌های شهابی».") else FW.kv(d.showers.map { it.shower.fa to "اوج ${V121.dt(it.peakMs)} · نرخ ساعتی ${if (it.shower.zhr < 0) "متغیر" else Fa.d(it.shower.zhr)}" }, rowH = 30f),
            V121.tag(V121.Kind.FORECAST, "IMO 2026", Meteors121.SRC))
        out += FW.card(FW.title("وضعیت رصد", "امتیاز با ابر و seeing در «کیفیت رصد امشب»"), Button("کیفیت رصد امشب", "eye", false) { app.openFeature("v121-observe") },
            Button("برنامه‌ریز رصد", "clock", false) { app.openFeature("v121-planner") })
        out += V121.trad { listOf(FW.card(FW.title("احکام سنتی امروز", "تفسیر سنتی — نه پیش‌بینی علمی"),
            FW.kv(listOfNotNull(d.qamar?.let { "قمر در عقرب (برج استوایی)" to "${V121.dt(it.startMs)} تا ${V121.dt(it.endMs)}" }), rowH = 30f),
            Button("سعد و نحس امروز با منبع", "star", false) { app.openFeature("saad122") },
            V121.tag(V121.Kind.TRADITIONAL, "زمان قمر در عقرب: محاسبه؛ حکم: متون اختیارات", "منابع در صفحه‌ی سعد و نحس (هر روایت با منبع و اعتبار سند)"))) }
        return out
    }
}

/** v12.1 — observing planner: best time tonight for each object (A27, G325, I02, M08). */
object Planner121 : P121() {
    class Row(val name: String, val best: Long?, val alt: Double, val mag: Double, val note: String)
    private val data = Async<List<Row>>()
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>(); val c = PlaceStore.current
        out += FW.hero("برنامه‌ریز رصد امشب", "بهترین زمان هر جرم: بیشترین ارتفاع در تاریکی · ${c.name}", "clock", 0xFF66E0BD.toInt())
        data.load("${FT.todayJdn()}|${c.id}", root = { root }) {
            val o = V121.obs(); val day = FT.todayJdn(); val out2 = ArrayList<Row>()
            val dusk = (0 until 200).map { Pages1207.localMs(day, 15) + it * 300_000L }.firstOrNull { V121.horizontal(AB.SUN, it, o).altitudeDeg < -12 } ?: Pages1207.localMs(day, 20)
            val dawn = (0 until 200).map { Pages1207.localMs(day + 1, 3) + it * 300_000L }.firstOrNull { V121.horizontal(AB.SUN, it, o).altitudeDeg > -12 } ?: Pages1207.localMs(day + 1, 5)
            fun scan(alt: (Long) -> Double): Pair<Long?, Double> { var b: Long? = null; var a = -90.0; var t = dusk; while (t <= dawn) { val h = alt(t); if (h > a) { a = h; b = t }; t += 600_000L }; return (if (a > 15) b else null) to a }
            for (b in listOf(AB.MOON, AB.MERCURY, AB.VENUS, AB.MARS, AB.JUPITER, AB.SATURN, AB.URANUS, AB.NEPTUNE)) { val (t, a) = scan { V121.horizontal(b, it, o).altitudeDeg }
                val p = Ephemeris.position(b, t ?: dusk, false); out2 += Row(b.fa, t, a, Ephemeris.magnitude(p), if (b == AB.MOON) "${FT.num(Lunar.info(t ?: dusk).illumination * 100, 0)}٪ روشن" else "") }
            for (dso in Data121.dso().filter { it.messier.isNotEmpty() && it.mag < 7.5 }) { val (t, a) = scan { Coords121.j2000ToHorizontal(dso.ra, dso.dec, it, o).altitudeDeg }
                if (t != null) out2 += Row("${dso.messier} · ${dso.common.ifEmpty { dso.name }}", t, a, dso.mag, dso.type) }
            for (s in StarCatalog.brighterThan(1.0)) { val (t, a) = scan { StarCatalog.horizontal(s, it, o).altitudeDeg }; if (t != null) out2 += Row(s.nameFa.ifEmpty { s.name }, t, a, s.mag, "ستاره") }
            out2.sortedBy { it.best ?: Long.MAX_VALUE }
        }
        val rows = data.data ?: run { out += FW.note("در حال محاسبه‌ی شب…", 1); return out }
        val ok = rows.filter { it.best != null }; val no = rows.filter { it.best == null }
        out += FW.card(FW.title("به ترتیب زمان", "${Fa.d(ok.size)} جرم بالای ۱۵° در تاریکی (خورشید زیر −۱۲°)"),
            FW.kv(ok.map { r -> r.name to "${FT.hm(r.best!!)} · ارتفاع ${V121.deg(r.alt, 0)} · قدر ${FT.num(r.mag, 1)}${if (r.note.isNotEmpty()) " · ${r.note}" else ""}" }, rowH = 32f),
            V121.tag(V121.Kind.COMPUTED, "بیشترین ارتفاع هر ۱۰ دقیقه بین گرگ‌ومیش دریایی شامگاه و بامداد؛ اجرام مسیه از OpenNGC", "موتور همین برنامه + OpenNGC (CC BY-SA 4.0)", "ابر در نظر گرفته نشده — «کیفیت رصد امشب»"))
        if (no.isNotEmpty()) out += FW.card(FW.title("امشب مناسب نیست", ""), FW.note(no.joinToString("، ") { it.name }, 1))
        return out
    }
}

/** v12.1 — time scales (R01–R03, R33, A22). */
object TimeScales121 : P121() {
    private var jdIn = ""
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>(); val t = Feat.now
        out += FW.hero("مقیاس‌های زمان", "ساعت گوشی، اتمی، زمینی، چرخش زمین", "clock", Theme.accent)
        fun iso(ms: Long) = V121.ltr(java.time.Instant.ofEpochMilli(ms).toString().substring(0, 19).replace('T', ' '))
        val tai = TimeScales.taiMinusUtc(t); val tt = TimeScales.ttMinusUtc(t)
        out += FW.card(FW.title("همین لحظه", "از ساعت گوشی (UTC)؛ دقت ساعت گوشی معمولاً کمتر از یک ثانیه"),
            FW.kv(listOf("UTC" to iso(t), "TAI = UTC + ${FT.num(tai, 0)} s" to iso(t + (tai * 1000).toLong()), "TT = TAI + 32.184 s" to iso(t + (tt * 1000).toLong()) + V121.ltr(".%03d".format((tt * 1000 % 1000).toInt())),
                "GPS = TAI − 19 s" to iso(t + (TimeScales.gpsMinusUtc(t) * 1000).toLong()), "UT1 ≈ UTC + DUT1 (مدل)" to "DUT1 ≈ ${FT.num(TimeScales.dut1(t), 3)} s",
                "ΔT = TT − UT1" to "${FT.num(TimeScales.deltaT(t), 2)} s", "TDB − TT" to "${FT.num(TimeScales.tdbMinusTt(t) * 1000, 3)} ms",
                "روز ژولینی JD (UTC)" to V121.ltr("%.6f".format(TimeScales.jd(t))), "MJD" to V121.ltr("%.6f".format(TimeScales.mjd(t))), "JDE (TT)" to V121.ltr("%.6f".format(TimeScales.jdTT(t))),
                "هفته / ثانیه‌ی GPS" to TimeScales.gpsWeek(t).let { "${Fa.d(it.first)} / ${FT.num(it.second, 0)}" },
                "زمان نجومی گرینویچ (GMST)" to V121.ltr(Coords121.hms(TimeScales.gmstDeg(t))), "زمان نجومی محلی ظاهری (LAST)" to V121.ltr(Coords121.hms(AMath.norm360(TimeScales.gastDeg(t) + PlaceStore.current.lon)))), rowH = 32f),
            V121.tag(V121.Kind.COMPUTED, "جدول ثانیه‌های کبیسه + تعریف‌های IAU", TimeScales.SOURCE, "TAI/TT/GPS دقیق؛ UT1 از مدل ΔT (حدود ۰٫۱ ثانیه)"))
        out += FW.card(FW.title("ثانیه‌های کبیسه (IERS Bulletin C)", "۲۷ ثانیه از ۱۹۷۲؛ آخرین: ۱ ژانویه‌ی ۲۰۱۷"),
            FW.kv(TimeScales.LEAP.reversed().map { (ms, s) -> FT.jShort(FT.jdnOf(ms, java.time.ZoneOffset.UTC)) + " (" + V121.ltr(java.time.Instant.ofEpochMilli(ms).toString().substring(0, 10)) + ")" to "TAI − UTC = ${Fa.d(s)} ثانیه" }, rowH = 30f),
            FW.note("مجمع عمومی اوزان و مقیاس‌ها (CGPM، ۲۰۲۲) تصمیم گرفت ثانیه‌ی کبیسه تا سال ۲۰۳۵ کنار گذاشته شود و اختلاف UTC و UT1 بیش از ۰٫۹ ثانیه مجاز شود؛ تا آن زمان IERS هر شش ماه اعلام می‌کند که کبیسه‌ای هست یا نه."))
        out += FW.card(FW.title("تبدیل JD / MJD", "عدد روز ژولینی یا MJD را بدهید"),
            FW.field("JD یا MJD", jdIn.ifEmpty { "مثلاً ۲۴۶۱۳۹۳٫۵ یا ۶۱۳۹۳" }, "calendar") { FInput.edit(app, "روز ژولینی", jdIn, FInput.NUM) { jdIn = it; refresh() } },
            run { val v = FInput.parse(jdIn); if (v == null) FW.note("") else { val ms = if (v > 2_000_000) TimeScales.msFromJd(v) else TimeScales.msFromMjd(v)
                FW.kv(listOf("UTC" to iso(ms), "تاریخ شمسی" to FT.jLong(FT.jdnOf(ms, java.time.ZoneOffset.UTC)), "تاریخ میلادی" to FT.gLong(FT.jdnOf(ms, java.time.ZoneOffset.UTC))), rowH = 32f) } })
        out += FW.textCard("دانشنامه: مقیاس‌ها و دستگاه‌ها", listOf(
            "UTC ساعت مدنی جهان است و با ثانیه‌ی کبیسه نزدیک UT1 (چرخش واقعی زمین) نگه داشته می‌شود. TAI زمان اتمی پیوسته است. TT = TAI + ۳۲٫۱۸۴ ثانیه و مبنای اپمریس‌هاست. TDB برای منظومه‌ی شمسی است و حداکثر ۱٫۷ میلی‌ثانیه با TT فرق دارد. ΔT = TT − UT1 را فقط با رصد می‌توان دانست؛ برای گذشته‌ی دور و آینده از مدل (اسپناک و میوس) استفاده می‌شود و خطای آن در قرن‌های دور به دقیقه‌ها می‌رسد.",
            "دستگاه‌های مختصات: استوایی (بعد و میل) نسبت به استوای سماوی؛ دایرةالبروجی (طول و عرض) نسبت به مسیر خورشید؛ کهکشانی نسبت به صفحه‌ی راه شیری؛ افقی (ارتفاع و سمت) نسبت به افق ناظر. هر مختصاتی باید با «Epoch» (مثلاً J2000 یا «همان تاریخ») گزارش شود چون تقدیم اعتدالین هر سال ۵۰″ مبدأ را جابه‌جا می‌کند. زودیاک استوایی از اعتدال بهاری و زودیاک نجومی (سیدرال) از ستارگان سنجیده می‌شود."), badge = false)
        return out
    }
}

/** v12.1 — coordinate converter (G323, R04, R05, A25, M02). */
object Coords121Page : P121() {
    private var a = "101.2875"; private var b = "-16.7161"; private var mode = 0
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += FW.hero("مبدل مختصات", "استوایی J2000 ↔ همان تاریخ ↔ دایرةالبروجی ↔ کهکشانی ↔ افقی", "compass", Theme.accent)
        out += SelChips(listOf("ورودی: RA/Dec J2000 (درجه)", "ورودی: l/b کهکشانی", "ورودی: سمت/ارتفاع از محل من"), mode) { mode = it; refresh() }
        out += Row(listOf(FW.field(if (mode == 0) "بعد (درجه)" else if (mode == 1) "l (درجه)" else "سمت (درجه)", a, "compass") { FInput.edit(app, "عدد اول", a, FInput.NUM) { a = it; refresh() } },
            FW.field(if (mode == 0) "میل (درجه)" else if (mode == 1) "b (درجه)" else "ارتفاع (درجه)", b, "compass") { FInput.edit(app, "عدد دوم", b, FInput.NUM) { b = it; refresh() } }))
        val x = FInput.parse(a); val y = FInput.parse(b)
        if (x == null || y == null) { out += FW.note("دو عدد معتبر وارد کنید.", 1); return out }
        val now = Feat.now; val o = V121.obs(); val jde = AstroTime.jdeFromJd(AstroTime.jdFromMillis(now))
        val (ra, de) = when (mode) { 1 -> Coords121.galToEq(x, y); 2 -> Coords121.horizontalToJ2000(x, y, now, o); else -> AMath.norm360(x) to y }
        val (rd, dd) = EarthFrame.precessEquatorial(ra, de, AstroTime.J2000, jde)
        val (l, bb) = Coords121.eqToEcl(ra, de, Math.toDegrees(EarthFrame.meanObliquity(AstroTime.J2000)))
        val (gl, gb) = Coords121.eqToGal(ra, de); val hz = Coords121.j2000ToHorizontal(ra, de, now, o, V121.refraction != 0, V121.pressure, V121.temperature)
        out += FW.card(FW.kv(listOf("استوایی J2000 (ICRS تقریبی)" to V121.ltr("${Coords121.hms(ra)}  ${Coords121.dms(de)}"), "استوایی میانگین همان تاریخ" to V121.ltr("${Coords121.hms(rd)}  ${Coords121.dms(dd)}"),
            "دایرةالبروجی J2000" to "طول ${V121.deg(l, 4)} · عرض ${V121.deg(bb, 4)}", "کهکشانی" to "l ${V121.deg(gl, 4)} · b ${V121.deg(gb, 4)}",
            "افقی اکنون از ${PlaceStore.current.name}" to "ارتفاع ${V121.deg(hz.altitudeDeg, 2)} · سمت ${V121.deg(hz.azimuthDeg, 2)}", "صورت فلکی" to Constellations.find(ra, de).let { "${it.fa} (${it.latin})" }), rowH = 34f),
            V121.tag(V121.Kind.COMPUTED, "تقدیم IAU (Meeus ۲۱)؛ قطب کهکشانی IAU (هیپارکوس)؛ افقی با ${V121.refrNote()}؛ ترقص و ابیراهی در «همان تاریخ» لحاظ نشده (≤ ۳۰″)", "Meeus ch. 13, 21؛ ESA 1997 Hipparcos vol. 1 §1.5.3", "کمتر از ۱″ برای تبدیل‌ها"))
        return out
    }
}

/** v12.1 — calculators: angular separation & position angle (G322), magnitudes (G324), eyepiece chooser (R21, A08), dark sky & moonlight (A09, M11). */
object Calc121 : P121() {
    private var o1 = 0; private var o2 = 1; private var m1 = "1.0"; private var m2 = "6.0"; private var dist = "10"
    private var ap = "130"; private var fl = "650"; private var mount = 0
    val EYEPIECES = listOf(32.0 to 52.0, 25.0 to 52.0, 17.0 to 68.0, 12.0 to 60.0, 9.0 to 66.0, 6.0 to 68.0, 4.0 to 70.0)
    private val OBJ = listOf(AB.MOON, AB.SUN, AB.MERCURY, AB.VENUS, AB.MARS, AB.JUPITER, AB.SATURN)
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += FW.hero("ماشین‌حساب‌های رصدی", "فاصله‌ی زاویه‌ای، قدر، چشمی، تاریکی آسمان", "convert", Theme.accent)
        val now = Feat.now; val a = Ephemeris.position(OBJ[o1], now, false); val b = Ephemeris.position(OBJ[o2], now, false)
        out += FW.card(FW.title("فاصله‌ی زاویه‌ای دو جرم (همین حالا)", ""), SelChips(OBJ.map { it.fa }, o1) { o1 = it; refresh() }, SelChips(OBJ.map { it.fa }, o2) { o2 = it; refresh() },
            FW.kv(listOf("فاصله‌ی زاویه‌ای" to V121.deg(Coords121.separation(a.raDeg, a.decDeg, b.raDeg, b.decDeg), 4), "زاویه‌ی موقعیت (از شمال به شرق)" to V121.deg(Coords121.positionAngle(a.raDeg, a.decDeg, b.raDeg, b.decDeg), 1),
                "اختلاف طول دایرةالبروجی" to V121.deg(AMath.norm180(b.lonDeg - a.lonDeg), 3) + " (مقارنه‌ی طولی وقتی صفر شود؛ با کمترین فاصله فرق دارد)"), rowH = 32f),
            V121.tag(V121.Kind.COMPUTED, "زمین‌مرکزی ظاهری؛ فرمول هاورسین", Events121.SRC_ENGINE))
        val x1 = FInput.parse(m1) ?: 0.0; val x2 = FInput.parse(m2) ?: 0.0; val dpc = FInput.parse(dist) ?: 10.0
        out += FW.card(FW.title("ماشین‌حساب قدر", "مقیاس پوگسون: ۵ قدر = ۱۰۰ برابر"),
            Row(listOf(FW.field("قدر ۱", m1, "star") { FInput.edit(app, "قدر ۱", m1, FInput.NUM) { m1 = it; refresh() } }, FW.field("قدر ۲", m2, "star") { FInput.edit(app, "قدر ۲", m2, FInput.NUM) { m2 = it; refresh() } })),
            FW.field("فاصله (پارسک)", dist, "star") { FInput.edit(app, "فاصله", dist, FInput.NUM) { dist = it; refresh() } },
            FW.kv(listOf("نسبت درخشندگی" to "${FT.num(Coords121.fluxRatio(x1, x2), 2)} برابر", "قدر مجموع دو جرم" to FT.num(Coords121.combinedMag(x1, x2), 2),
                "قدر مطلق جرم ۱ در این فاصله" to FT.num(Coords121.absoluteMag(x1, dpc), 2), "فاصله به سال نوری" to FT.num(dpc * 3.26156, 2)), rowH = 32f),
            V121.tag(V121.Kind.COMPUTED, "m₁−m₂ = −۲٫۵ log(F₁/F₂)؛ M = m − ۵ log(d/۱۰)", "Pogson 1856", "دقیق (جذب میان‌ستاره‌ای لحاظ نشده)"))
        val D = FInput.parse(ap) ?: 130.0; val F = FInput.parse(fl) ?: 650.0
        out += FW.card(FW.title("انتخاب چشمی", "دهانه و فاصله‌ی کانونی تلسکوپ خودتان"),
            Row(listOf(FW.field("دهانه (mm)", ap, "eye") { FInput.edit(app, "دهانه", ap, FInput.NUM) { ap = it; refresh() } }, FW.field("فاصله‌ی کانونی (mm)", fl, "eye") { FInput.edit(app, "کانونی", fl, FInput.NUM) { fl = it; refresh() } })),
            FW.kv(EYEPIECES.map { (f, afov) -> val m = F / f; val ep = D / m; val tfov = afov / m
                "چشمی ${FT.num(f, 0)} میلی‌متری (${Fa.d(afov.toInt())}°)" to "${FT.num(m, 0)}× · میدان ${FT.num(tfov * 60, 0)}′ · مردمک ${FT.num(ep, 1)} mm · ${when { ep > 7 -> "مردمک بزرگ‌تر از چشم (هدر نور)"; m > 2 * D -> "بیش از حد مفید (۲× دهانه)"; ep >= 4 -> "میدان باز: خوشه‌ها و سحابی‌ها"; ep >= 1.5 -> "همه‌منظوره: کهکشان‌ها، خوشه‌های کروی"; else -> "ماه و سیارات در seeing خوب" }}" }, rowH = 36f),
            FW.kv(listOf("حد تفکیک داوز" to "${FT.num(116.0 / D, 2)}″", "حد قدر تلسکوپ (تقریبی)" to FT.num(7.5 + 5 * log10(D / 10), 1), "نسبت کانونی" to "f/${FT.num(F / D, 1)}"), rowH = 30f),
            V121.tag(V121.Kind.COMPUTED, "M = F/f، میدان واقعی = میدان ظاهری/M، مردمک = D/M، داوز = ۱۱۶/D، حد قدر ≈ ۷٫۵ + ۵ log(D/cm)", "فرمول‌های استاندارد اپتیک تلسکوپ", "حد قدر به آسمان و چشم وابسته است"))
        val il = Lunar.info(now); val mh = V121.horizontal(AB.MOON, now, V121.obs())
        val bc = SkyDark121.ofClass(V121.bortle); val base = (bc.sqmLo + bc.sqmHi) / 2
        val withMoon = SkyDark121.addNl(base, SkyDark121.moonSkyNl(il.phaseAngleDeg, 90.0, mh.altitudeDeg, 60.0))
        out += FW.card(FW.title("تاریکی آسمان و نور ماه", "Bortle ${Fa.d(V121.bortle)} (در «کیفیت رصد امشب» تغییر دهید)"),
            FW.kv(listOf("SQM آسمان بی‌ماه" to "${FT.num(base, 2)} mag/arcsec²", "حد قدر چشم بی‌ماه" to FT.num(SkyDark121.nelmFromSqm(base), 2),
                "ماه اکنون" to "${FT.num(il.illumination * 100, 0)}٪ · ارتفاع ${V121.deg(mh.altitudeDeg, 0)}", "SQM با نور ماه (۹۰° دورتر از ماه، ارتفاع ۶۰°)" to FT.num(withMoon, 2),
                "حد قدر چشم با نور ماه" to FT.num(SkyDark121.nelmFromSqm(withMoon), 2)), rowH = 32f),
            V121.tag(V121.Kind.COMPUTED, "روشنایی آسمان از ماه: Krisciunas & Schaefer (1991)؛ SQM↔حد قدر: Unihedron/Schaefer", "PASP 103:1033؛ ${SkyDark121.SRC}", "تقریبی (±۰٫۵ قدر)"))
        return out
    }
}

/** v12.1 — observing log (G313, A10, I16). Stored on the phone (settings store, JSON lines); exportable as CSV. */
object ObsLog121 : P121() {
    private var obj = ""; private var eq = ""; private var note = ""; private var cond = 2
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>(); val c = PlaceStore.current
        out += FW.hero("دفترچه‌ی رصد", "ثبت مشاهده روی همین گوشی · خروجی CSV", "book", Theme.accent)
        val o = V121.obs(); val il = Lunar.info(Feat.now); val sun = V121.horizontal(AB.SUN, Feat.now, o).altitudeDeg
        out += FW.card(FW.title("ثبت تازه", "${V121.dt(Feat.now)} · ${c.name} (${V121.lat(c.lat)}، ${V121.lon(c.lon)}، ${Fa.d(c.elev.toInt())} متر)"),
            FW.field("جرم رصدشده", obj.ifEmpty { "مثلاً M31، مشتری، ماه" }, "star") { FInput.edit(app, "جرم", obj, FInput.FA) { obj = it; refresh() } },
            FW.field("تجهیزات", eq.ifEmpty { V121.s().str("log.lastEq", "چشم غیرمسلح") }, "eye") { FInput.edit(app, "تجهیزات", eq, FInput.FA) { eq = it; refresh() } },
            FW.field("یادداشت", note.ifEmpty { "چه دیدید؟" }, "book") { FInput.edit(app, "یادداشت", note, FInput.FA) { note = it; refresh() } },
            SelChips(listOf("آسمان بد", "متوسط", "خوب", "عالی"), cond) { cond = it; refresh() },
            Button("ذخیره", "check", true) {
                if (obj.isBlank()) app.toast("نام جرم را بنویسید") else {
                    val e = eq.ifBlank { V121.s().str("log.lastEq", "چشم غیرمسلح") }
                    val line = listOf(Feat.now.toString(), obj, e, note, cond.toString(), c.name, "%.4f".format(java.util.Locale.US, c.lat), "%.4f".format(java.util.Locale.US, c.lon), c.elev.toInt().toString(), "%.0f".format(java.util.Locale.US, il.illumination * 100), "%.1f".format(java.util.Locale.US, sun)).joinToString("\t") { it.replace('\t', ' ').replace('\n', ' ') }
                    V121.s().put("log.entries", (V121.s().str("log.entries", "") + "\n" + line).trim()); V121.s().put("log.lastEq", e); obj = ""; note = ""; app.toast("ثبت شد"); refresh() } },
            V121.tag(V121.Kind.FORECAST, "مشاهده‌ی شما؛ شرایط ماه و خورشید خودکار از موتور برنامه ضمیمه می‌شود"))
        val rows = V121.s().str("log.entries", "").split('\n').filter { it.isNotBlank() }.map { it.split('\t') }.reversed()
        out += FW.card(FW.title("مشاهده‌ها", "${Fa.d(rows.size)} ثبت"),
            if (rows.isEmpty()) FW.note("هنوز مشاهده‌ای ثبت نشده.") else FW.kv(rows.take(60).map { r -> "${V121.dt(r[0].toLong())} · ${r[1]}" to "${r[2]} · ${listOf("بد", "متوسط", "خوب", "عالی")[r[4].toIntOrNull()?.coerceIn(0, 3) ?: 2]} · ماه ${r.getOrNull(9) ?: "?"}٪${if (r[3].isNotEmpty()) " · ${r[3]}" else ""} · ${r[5]}" }, rowH = 38f),
            Button("خروجی CSV (اشتراک)", "share", false) { app.host.action("share", "utc_ms,object,equipment,note,condition0to3,place,lat,lon,elev_m,moon_pct,sun_alt\n" + V121.s().str("log.entries", "").replace('\t', ',')) })
        out += FW.note("عکس: از دکمه‌ی «اشتراک» عکس دوربین گوشی را کنار این ثبت نگه دارید؛ پیوست مستقیم عکس در این نسخه نیست.", 1)
        return out
    }
}
