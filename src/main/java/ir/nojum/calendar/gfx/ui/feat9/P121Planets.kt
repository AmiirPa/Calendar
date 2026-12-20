package ir.nojum.calendar.gfx.ui.feat9

import ir.nojum.calendar.astro.*
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.feat.*
import kotlin.math.*
import ir.nojum.calendar.astro.Body as AB

/** v12.1 — one page per planet (G144–G167, R22, A26). */
object Planets121Page : P121() {
    val LIST = listOf(AB.MERCURY, AB.VENUS, AB.MARS, AB.JUPITER, AB.SATURN, AB.URANUS, AB.NEPTUNE, AB.PLUTO)
    val TEX = mapOf(AB.MERCURY to "tex/mercury.webp", AB.VENUS to "tex/venus.webp", AB.MARS to "tex/mars.webp", AB.JUPITER to "tex/jupiter.webp", AB.SATURN to "tex/saturn.webp", AB.URANUS to "tex/uranus.webp", AB.NEPTUNE to "tex/neptune.webp")
    private var sel = 3
    class D(val p: BodyPosition, val mag: Double, val diam: Double, val elong: Double, val rs: RiseSetResult?, val transit: Long?, val hz: Horizontal, val month: FloatArray,
            val maxEl: List<Planets121.MaxElong>, val gal: List<Planets121.Moon4>?, val rings: Planets121.Rings?, val retro: List<TimeInterval>, val con: Constellation, val best: Pair<Long, Double>?)
    private val data = Async<D>()
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>(); val c = PlaceStore.current; val o = V121.obs(); val b = LIST[sel]
        out += FW.hero(b.fa, "${b.en} · ${b.faAlt} · به افق ${c.name}", "planet", 0xFFB8C7FF.toInt())
        out += SelChips(LIST.map { it.fa }, sel) { sel = it; refresh() }
        val now = Feat.now
        data.load("$sel|${c.id}|${FT.todayJdn()}|${V121.refraction}", root = { root }) {
            val p = Ephemeris.position(b, now, true)
            val day = FT.todayJdn()
            val rs = try { RiseSet.of(b, FT.localDate(day), FT.zone(), o) } catch (_: Throwable) { null }
            val tr = RiseSet.transits(b, Pages1207.localMs(day, 0), Pages1207.localMs(day + 1, 0), o).first
            val m = FloatArray(31 * 2) { k -> val i = k / 2; if (k % 2 == 0) i.toFloat() else Ephemeris.position(b, Pages1207.localMs(day + i, 0), false).lonDeg.toFloat() }
            // unwrap the monthly longitude track for the chart
            for (i in 1 until 31) { var v = m[i * 2 + 1]; while (v - m[i * 2 - 1] > 180) v -= 360f; while (v - m[i * 2 - 1] < -180) v += 360f; m[i * 2 + 1] = v }
            val me = if (b == AB.MERCURY || b == AB.VENUS) Planets121.maxElongations(b, now - 30L * 86_400_000L, now + 600L * 86_400_000L) else emptyList()
            val (ra0, de0, jde0) = Triple(p.raDeg, p.decDeg, p.jde)
            val con = Constellations.find(ra0, de0, jde0)
            // best moment tonight: highest altitude while the Sun is below −12°
            var best: Pair<Long, Double>? = null; var t = Pages1207.localMs(day, 17)
            while (t < Pages1207.localMs(day + 1, 7)) { if (V121.horizontal(AB.SUN, t, o).altitudeDeg < -12) { val a = V121.horizontal(b, t, o).altitudeDeg; if (a > 10 && (best == null || a > best.second)) best = t to a }; t += 600_000L }
            D(p, Ephemeris.magnitude(p), Ephemeris.angularDiameterArcsec(p), Ephemeris.elongationDeg(b, now), rs, tr, V121.horizontal(b, now, o), m, me,
                if (b == AB.JUPITER) Planets121.galilean(AstroTime.jdFromMillis(now)) else null, if (b == AB.SATURN) Planets121.saturnRings(now) else null,
                Transits.retrogradePeriods(b, now - 200L * 86_400_000L, now + 400L * 86_400_000L), con, best)
        }
        val d = data.data ?: run { out += FW.note(if (data.error != null) "محاسبه انجام نشد." else "در حال محاسبه…", 1); return out }
        val p = d.p
        out += GlassCard(Custom(150f) { g, w, h -> val r = min(h / 2 - 10f, 64f); val il = if (p.illuminatedFraction.isNaN()) 1f else p.illuminatedFraction.toFloat()
            TEX[b]?.let { g.planet(it, w / 2, h / 2, r, 90f, il) }
            d.rings?.let { rg -> val ry = r * 2.25f * abs(sin(Math.toRadians(rg.bDeg))).toFloat().coerceAtLeast(.02f); g.save(); g.translate(w / 2, h / 2); g.scale(1f, ry / (r * 2.25f)); g.strokeCircle(0f, 0f, r * 2.0f, 5f, 0x99E8D7A6.toInt()); g.strokeCircle(0f, 0f, r * 1.6f, 6f, 0xAAD9C38A.toInt()); g.restore() }
            d.gal?.let { gm -> for (mm in gm) { val x = w / 2 - (mm.x * r).toFloat(); val y = h / 2 - (mm.y * r).toFloat()
                if (x > 4 && x < w - 4) { g.circle(x, y, 3f, if (mm.behind && abs(mm.x) < 1) 0x55FFFFFF else 0xFFF2EAD0.toInt()); g.text(mm.fa, x, y - 7f, 9.5f, Theme.TEXT3, 0) } } } }, pad = 8f)
        if (d.gal != null) out += FW.card(FW.title("قمرهای گالیله‌ای", "شمال بالا، غرب راست (نمای چشم غیرمسلح/دوربین دوچشمی)"),
            FW.kv(d.gal.map { it.fa to "${FT.num(abs(it.x), 2)} شعاع مشتری ${if (it.x > 0) "غرب" else "شرق"} · ${FT.num(abs(it.y), 2)} ${if (it.y > 0) "شمال" else "جنوب"}${if (it.behind && abs(it.x) < 1) " · پشت مشتری" else if (!it.behind && abs(it.x) < 1) " · جلوی قرص (گذر)" else ""}" }, rowH = 32f),
            V121.tag(V121.Kind.COMPUTED, "Meeus فصل ۴۴، روش کم‌دقت", "Meeus, Astronomical Algorithms", "حدود ۰٫۱ شعاع مشتری (Meeus 44.a: ۰٫۰۲؛ در برابر astronomy-engine E5 کمتر از ۰٫۳۵)"))
        if (d.rings != null) out += FW.card(FW.title("حلقه‌های زحل", "زاویه‌ی باز شدن از دید زمین"),
            FW.kv(listOf("B (شیب صفحه‌ی حلقه نسبت به خط دید)" to V121.deg(d.rings.bDeg, 2), "قطر بزرگ بیضی حلقه‌ی بیرونی" to "${FT.num(d.rings.majorArcsec, 1)}″", "قطر کوچک" to "${FT.num(d.rings.minorArcsec, 1)}″"), rowH = 32f),
            FW.note(if (abs(d.rings.bDeg) < 3) "حلقه‌ها تقریباً از لبه دیده می‌شوند (گذر زمین از صفحه‌ی حلقه در مارس ۲۰۲۵ بود)." else "حلقه‌ها ${if (d.rings.bDeg > 0) "از سمت شمالی" else "از سمت جنوبی"} دیده می‌شوند."),
            V121.tag(V121.Kind.COMPUTED, "Meeus فصل ۴۵", "Meeus، سنجیده با astronomy-engine", "کمتر از ۰٫۰۱°"))
        out += FW.card(FW.title("همین حالا", "${d.con.fa} (${d.con.latin})"),
            FW.kv(listOf("بعد (RA)" to V121.ltr(Coords121.hms(p.raDeg)), "میل (Dec)" to V121.ltr(Coords121.dms(p.decDeg)),
                "طول / عرض دایرةالبروجی" to "${V121.deg(p.lonDeg, 3)} / ${V121.deg(p.latDeg, 3)}", "ارتفاع / سمت" to "${V121.deg(d.hz.altitudeDeg, 1)} / ${V121.deg(d.hz.azimuthDeg, 1)}",
                "فاصله از زمین" to "${FT.num(p.distanceAU, 4)} au · ${FT.num(p.distanceKm / 1e6, 1)} میلیون کیلومتر · نور ${FT.num(p.distanceAU * 8.3167, 1)} دقیقه",
                "فاصله از خورشید" to "${FT.num(p.helioDistanceAU, 4)} au", "قدر ظاهری" to FT.num(d.mag, 2), "قطر ظاهری" to "${FT.num(d.diam, 2)}″",
                "کشیدگی از خورشید" to V121.deg(d.elong, 1), "زاویه‌ی فاز" to (if (p.phaseAngleDeg.isNaN()) "—" else V121.deg(p.phaseAngleDeg, 1)),
                "کسر روشن قرص" to (if (p.illuminatedFraction.isNaN()) "—" else "${FT.num(p.illuminatedFraction * 100, 1)}٪"),
                "حرکت" to (if (p.retrograde) "رجعی" else "مستقیم") + " · ${FT.num(p.lonSpeedDegPerDay, 3)}° در روز"), rowH = 32f),
            V121.tag(V121.Kind.COMPUTED, "VSOP87D (پلوتو: Meeus فصل ۳۷)، ظاهری زمین‌مرکزی؛ ارتفاع توپوسنتریک، ${V121.refrNote()}؛ قدر: Astronomical Almanac", Events121.SRC_ENGINE, "کمتر از ۲″ (docs/planetarium_validation.md)"))
        val rs = d.rs
        out += FW.card(FW.title("امروز در ${c.name}", ""), FW.kv(listOfNotNull(
            "طلوع" to (rs?.rise?.let { FT.hm(it) } ?: "—"), "گذر از نصف‌النهار" to (d.transit?.let { FT.hm(it) } ?: "—"), "غروب" to (rs?.set?.let { FT.hm(it) } ?: "—"),
            "بهترین زمان رصد امشب" to (d.best?.let { "${FT.hm(it.first)} · ارتفاع ${V121.deg(it.second, 0)}" } ?: "در تاریکی بالای ۱۰° نمی‌رسد")), rowH = 32f),
            V121.tag(V121.Kind.COMPUTED, "طلوع و غروب لبه‌ی بالایی با شکست نور ۳۴′؛ بهترین زمان = بیشترین ارتفاع وقتی خورشید زیر −۱۲°", Events121.SRC_ENGINE, "حدود ۱ دقیقه"))
        if (d.maxEl.isNotEmpty()) out += FW.card(FW.title("بیشترین کشیدگی‌ها", "بهترین زمان دیدن ${b.fa}"),
            FW.kv(d.maxEl.take(6).map { (if (it.evening) "شرقی (عصر)" else "غربی (صبح)") to "${V121.dt(it.ms)} · ${V121.deg(it.elongDeg, 1)}" }, rowH = 32f),
            V121.tag(V121.Kind.COMPUTED, "بیشینه‌ی فاصله‌ی زاویه‌ای از خورشید", Events121.SRC_ENGINE, "کمتر از ۱۵ دقیقه نسبت به astronomy-engine"))
        if (d.retro.isNotEmpty()) out += FW.card(FW.title("دوره‌های رجعت", ""), FW.kv(d.retro.map { "از ${FT.jShort(FT.jdnOf(it.startMs))}" to "تا ${FT.jShort(FT.jdnOf(it.endMs))} · ${Fa.d((it.durationMs / 86_400_000L).toInt())} روز" }, rowH = 32f))
        val m = d.month; var lo = Float.MAX_VALUE; var hi = -Float.MAX_VALUE; for (i in 0 until 31) { lo = min(lo, m[i * 2 + 1]); hi = max(hi, m[i * 2 + 1]) }
        val pad = max(.5f, (hi - lo) * .1f)
        out += FW.card(FW.title("حرکت در ۳۰ روز آینده", "طول دایرةالبروجی ظاهری؛ پایین‌رفتن = رجعت"),
            Custom(160f) { g, w, h -> Chart.draw(g, w, h, 0f, 30f, lo - pad, hi + pad, listOf(Chart.Series(Theme.accent, m)), (0..30 step 10).map { it.toFloat() to FT.jNoYear(FT.todayJdn() + it) },
                listOf(lo, (lo + hi) / 2, hi).map { it to FT.num(((it % 360) + 360) % 360.0, 1) + "°" }) })
        Planets121.ELEMENTS[b]?.let { e -> out += FW.card(FW.title("مدار", "عناصر میانگین J2000"),
            FW.kv(listOf("نیم‌قطر بزرگ" to "${FT.num(e.a, 5)} au", "خروج از مرکز" to FT.num(e.e, 5), "میل مدار" to V121.deg(e.iDeg, 3), "طول گره‌ی صعودی" to V121.deg(e.nodeDeg, 3),
                "حضیض / اوج خورشیدی" to "${FT.num(e.periAU, 3)} / ${FT.num(e.aphAU, 3)} au", "دوره‌ی تناوب" to "${FT.num(e.periodYears, 3)} سال"), rowH = 32f),
            V121.tag(V121.Kind.REFERENCE, "عناصر کپلری تقریبی (برای نمایش؛ موقعیت‌ها از VSOP87)", Planets121.ELEMENTS_SRC)) }
        Planets121.PHYS[b]?.let { f -> out += FW.card(FW.title("مشخصات فیزیکی", ""),
            FW.kv(listOf("قطر" to V121.km(f.diamKm), "جرم" to "${FT.num(f.mass24, 3)}×۱۰²⁴ کیلوگرم", "چگالی" to "${FT.group(f.density.toLong())} کیلوگرم بر مترمکعب", "گرانش سطح" to "${FT.num(f.gravity, 1)} متر بر مجذور ثانیه",
                "چرخش (نجمی)" to "${FT.num(abs(f.rotH), 1)} ساعت${if (f.rotH < 0) " (پادگرد)" else ""}", "سال" to "${FT.num(f.orbitD, 1)} روز زمینی"), rowH = 32f),
            V121.tag(V121.Kind.REFERENCE, "مقادیر اندازه‌گیری‌شده", Planets121.PHYS_SRC)) }
        return out
    }
}

/** v12.1 — dwarf planets, asteroids, TNOs (R23, A06, G192). */
object Minor121 : P121() {
    class D(val rows: List<Pair<Planets121.Minor, Planets121.MinorPos>>)
    private val data = Async<D>()
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += FW.hero("کوتوله‌ها و اجرام فرانپتونی", "سرس، وستا، پالاس، اریس، ماکی‌ماکی، هائومیا، سدنا…", "planet", 0xFFB8C7FF.toInt())
        data.load(FT.todayJdn(), root = { root }) { D(Planets121.MINOR.map { it to Planets121.minorPosition(it, Feat.now) }) }
        val d = data.data ?: run { out += FW.note("در حال محاسبه…", 1); return out }
        val o = V121.obs()
        val ageYears = abs(AstroTime.jdFromMillis(Feat.now) - Planets121.MINOR_EPOCH_JD) / 365.25
        for ((m, p) in d.rows) {
            val hz = Coords121.j2000ToHorizontal(p.raJ2000, p.decJ2000, Feat.now, o, V121.refraction != 0, V121.pressure, V121.temperature)
            val con = Constellations.find(p.raJ2000, p.decJ2000)
            out += FW.card(FW.title("${m.fa} (${m.full})", "${m.kind} · ${con.fa}"),
                FW.kv(listOf("بعد و میل (J2000)" to V121.ltr("${Coords121.hms(p.raJ2000)}  ${Coords121.dms(p.decJ2000)}"), "فاصله از زمین / خورشید" to "${FT.num(p.distAU, 3)} / ${FT.num(p.helioAU, 3)} au",
                    "قدر ظاهری (H، G)" to "${FT.num(p.mag, 1)}${if (p.mag > 12) " · فقط با تلسکوپ" else if (p.mag > 6.5) " · دوربین دوچشمی یا تلسکوپ" else ""}", "ارتفاع اکنون" to V121.deg(hz.altitudeDeg, 1),
                    "نیم‌قطر بزرگ / خروج از مرکز / میل" to "${FT.num(m.a, 2)} au / ${FT.num(m.e, 3)} / ${V121.deg(m.i, 1)}", "دوره‌ی تناوب" to "${FT.num(m.a.pow(1.5), 1)} سال", "قطر (تقریبی)" to V121.km(m.diamKm)), rowH = 32f))
        }
        out += FW.card(V121.tag(V121.Kind.COMPUTED, "حل معادله‌ی کپلر با عناصر لحظه‌ای JPL و نور-زمان؛ اختلال سیاره‌ها لحاظ نشده (فاصله از مبدأ عناصر: ${FT.num(ageYears, 1)} سال)", Planets121.MINOR_SRC,
            "در برابر JPL Horizons: اریس و سدنا زیر ۱۰″ تا دو سال؛ سرس و وستا تا چند دقیقه‌ی قوسی پس از دو سال (test/v121)"))
        return out
    }
}

/** v12.1 — Lagrange points (A04). */
object Lagrange121 : P121() {
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += FW.hero("نقاط لاگرانژ", "جاهایی که گرانش دو جرم و نیروی گریز از مرکز در دستگاه چرخان هم را خنثی می‌کنند", "planet", 0xFFB8C7FF.toInt())
        val (s1, s2, s3) = Planets121.collinear(Planets121.MU_SUN_EARTH); val au = 149597870.7
        val r = Ephemeris.sunDistanceAU(AstroTime.jdeFromJd(AstroTime.jdFromMillis(Feat.now)))
        val sun = Ephemeris.position(AB.SUN, Feat.now, false)
        val anti = Coords121.eclToEq(AMath.norm360(sun.lonDeg + 180), 0.0, 23.44)
        out += FW.card(FW.title("خورشید – زمین", "فاصله‌ی امروز زمین تا خورشید ${FT.num(r, 5)} au"),
            FW.kv(listOf("L1 (به سوی خورشید؛ SOHO و آدیتیا)" to "${FT.group((s1 * r * au).roundToLong())} کیلومتر از زمین", "L2 (پشت زمین؛ جیمز وب، گایا، اقلیدس)" to "${FT.group((s2 * r * au).roundToLong())} کیلومتر از زمین",
                "L3 (آن سوی خورشید)" to "${FT.num(s3 * r, 5)} au از خورشید", "L4 / L5" to "۶۰° جلوتر / عقب‌تر از زمین در مدار",
                "جهت L2 در آسمان امشب" to V121.ltr("RA ${Coords121.hms(anti.first)}  Dec ${Coords121.dms(anti.second)}") + " (نقطه‌ی مقابل خورشید)"), rowH = 32f))
        val (m1, m2, m3) = Planets121.collinear(Planets121.MU_EARTH_MOON)
        val md = Ephemeris.position(AB.MOON, Feat.now, false)
        out += FW.card(FW.title("زمین – ماه", "فاصله‌ی امروز ماه ${V121.km(md.distanceKm)}"),
            FW.kv(listOf("L1" to "${V121.km(m1 * md.distanceKm)} از ماه، به سوی زمین", "L2 (پشت ماه؛ ماهواره‌ی ارتباطی چانگ‌ئه)" to "${V121.km(m2 * md.distanceKm)} آن سوی ماه",
                "L3" to "${V121.km(m3 * md.distanceKm)} از زمین، روبه‌روی ماه", "L4 / L5" to "۶۰° جلو / عقب ماه در مدارش؛ طول دایرةالبروجی تقریبی ${V121.deg(AMath.norm360(md.lonDeg + 60), 0)} / ${V121.deg(AMath.norm360(md.lonDeg - 60), 0)}"), rowH = 32f))
        out += FW.card(FW.note("آزمایشگاه گرانش (آموزشی): L1 تا L3 ناپایدارند و فضاپیماها با مانور منظم در مدار هاله می‌مانند؛ L4 و L5 پایدارند (سیارک‌های تروجان مشتری در L4/L5 خورشید–مشتری جمع شده‌اند)."),
            V121.tag(V121.Kind.COMPUTED, "مسئله‌ی سه‌جسمی محدود دایره‌ای؛ حل دقیق معادله‌ی درجه‌ی پنج با نیوتن؛ μ از نسبت جرم‌های IAU 2015", "Szebehely, Theory of Orbits (1967)", "مدارهای واقعی بیضی‌اند: فاصله‌ها با فاصله‌ی روز مقیاس شده‌اند"))
        return out
    }
}
