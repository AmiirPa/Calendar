package ir.nojum.calendar.gfx.ui.feat9

import ir.nojum.calendar.astro.*
import ir.nojum.calendar.astro.EvCat
import ir.nojum.calendar.core.Res
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.feat.*
import kotlin.math.*
import ir.nojum.calendar.astro.Body as AB

/** v12.1 reference data loaded lazily off the UI thread (Hipparcos extras, OpenNGC, extra occasions). */
object Data121 {
    class HipX(val plx: Double, val ePlx: Double, val sp: String, val bv: Double, val varF: String, val mult: String) {
        val distLy get() = if (plx > 0) 3261.56 / plx else Double.NaN
        /** Ballesteros (2012) blackbody temperature from B−V. */
        val tempK get() = if (bv.isNaN()) Double.NaN else 4600 * (1 / (0.92 * bv + 1.7) + 1 / (0.92 * bv + 0.62))
        val varFa get() = when (varF) { "P" -> "متغیر تناوبی"; "U" -> "متغیر بی‌قاعده/حل‌نشده"; "M" -> "ریزمتغیر"; "D" -> "تغییر ناشی از دوتایی"; "R" -> "رنگ بازبینی‌شده"; "C" -> "ثابت"; else -> "تغییرپذیری آشکار نشده" }
        val multFa get() = when (mult) { "C" -> "دوتایی/چندتایی تفکیک‌شده"; "O" -> "دوتایی مداری"; "G" -> "دوتایی شتاب‌دار"; "V" -> "دوتایی متغیر"; "X" -> "احتمالاً دوتایی"; else -> "" }
    }
    class Dso(val messier: String, val name: String, val type: String, val ra: Double, val dec: Double, val con: String, val maj: Double, val min: Double, val mag: Double, val sb: Double, val hubble: String, val common: String)
    @Volatile private var hip: Map<Int, HipX>? = null
    @Volatile private var dsoL: List<Dso>? = null
    fun hip(): Map<Int, HipX> = hip ?: synchronized(this) { hip ?: run {
        val m = HashMap<Int, HipX>(20000)
        Res.open("v121/hip_ext.tsv").bufferedReader().forEachLine { l -> if (l.startsWith("#")) return@forEachLine; val p = l.split('\t'); if (p.size < 7) return@forEachLine
            m[p[0].toInt()] = HipX(p[1].toDoubleOrNull() ?: Double.NaN, p[2].toDoubleOrNull() ?: Double.NaN, p[3], p[4].toDoubleOrNull() ?: Double.NaN, p[5], p[6]) }
        m.also { hip = it } } }
    fun dso(): List<Dso> = dsoL ?: synchronized(this) { dsoL ?: run {
        val l = ArrayList<Dso>()
        Res.open("v121/dso.tsv").bufferedReader().forEachLine { s -> if (s.startsWith("#")) return@forEachLine; val p = s.split('\t'); if (p.size < 12) return@forEachLine
            l += Dso(p[0], p[1], p[2], p[3].toDouble(), p[4].toDouble(), p[5], p[6].toDoubleOrNull() ?: 0.0, p[7].toDoubleOrNull() ?: 0.0, p[8].toDoubleOrNull() ?: 99.0, p[9].toDoubleOrNull() ?: Double.NaN, p[10], p[11]) }
        l.also { dsoL = it } } }
    /** Observing difficulty from magnitude & surface brightness (simple, labelled rule). */
    fun difficulty(d: Dso): String = when { d.mag <= 5 -> "آسان (چشم غیرمسلح در آسمان تاریک)"; d.mag <= 8 -> "دوربین دوچشمی"; d.mag <= 10.5 && (d.sb.isNaN() || d.sb < 13.5) -> "تلسکوپ کوچک"; else -> "تلسکوپ متوسط و آسمان تاریک" }
}

/** v12.1 — stars & deep-sky catalogue with search (G174–G186, G205, G208, R08–R10, I06, I07, I11, M05). */
object Catalog121 : P121() {
    private var q = ""; private var filt = 0; private var selStar: Star? = null; private var selDso: Data121.Dso? = null
    private val data = Async<Boolean>()
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += FW.hero("ستارگان و اجرام عمقی", "${FT.group(StarCatalog.stars.size.toLong())} ستاره (Hipparcos) · ۱۱۰ جرم مسیه · NGC/IC", "star", 0xFFB8C7FF.toInt())
        data.load("x", root = { root }) { Data121.hip(); Data121.dso(); true }
        if (data.data == null) { out += FW.note("در حال بارگذاری کاتالوگ…", 1); return out }
        out += FW.field("جست‌وجو: نام فارسی، لاتین، HIP، M، NGC", q.ifEmpty { "مثلاً شعرای یمانی، Vega، HIP 32349، M31، NGC 7000" }, "star") { FInput.edit(app, "جست‌وجو", q, FInput.FA) { q = it; selStar = null; selDso = null; refresh() } }
        out += SelChips(listOf("همه", "ستارگان", "مسیه", "NGC/IC", "بالای افق اکنون"), filt) { filt = it; refresh() }
        selStar?.let { out += starCard(app, it) }; selDso?.let { out += dsoCard(it) }
        val o = V121.obs(); val now = Feat.now; val qq = q.trim().lowercase()
        fun up(ra: Double, dec: Double) = Coords121.j2000ToHorizontal(ra, dec, now, o, false).altitudeDeg > 0
        val stars = if (filt == 2 || filt == 3) emptyList() else StarCatalog.stars.asSequence().filter { s ->
            if (qq.isEmpty()) s.mag < 2.0 && (s.name.isNotEmpty() || s.nameFa.isNotEmpty()) else
                s.name.lowercase().contains(qq) || s.nameFa.contains(q.trim()) || s.nameAr.contains(q.trim()) || s.designation.lowercase() == qq || "hip ${s.hip}" == qq.replace("hip", "hip ").replace("  ", " ").trim() || qq == s.hip.toString() }
            .filter { filt != 4 || up(it.raDeg, it.decDeg) }.take(40).toList()
        val dsos = if (filt == 1) emptyList() else Data121.dso().asSequence().filter { d -> (filt != 2 || d.messier.isNotEmpty()) && (filt != 3 || d.messier.isEmpty()) &&
            (if (qq.isEmpty()) d.messier.isNotEmpty() else d.messier.lowercase().replace(" ", "") == qq.replace(" ", "") || d.name.lowercase().replace(" ", "") == qq.replace(" ", "") || d.common.lowercase().contains(qq)) }
            .filter { filt != 4 || up(it.ra, it.dec) }.take(if (qq.isEmpty()) 110 else 40).toList()
        if (stars.isNotEmpty()) out += FW.card(FW.title("ستارگان", "${Fa.d(stars.size)} نتیجه"), RowList(stars.map { s -> RowList.Row4(s.nameFa.ifEmpty { s.name.ifEmpty { s.designation } }, "${s.designation} · HIP ${s.hip} · ${s.name}", "قدر ${FT.num(s.mag, 2)}") }, 50f) { i -> selStar = stars[i]; selDso = null; refresh() })
        if (dsos.isNotEmpty()) out += FW.card(FW.title("اجرام عمقی", "${Fa.d(dsos.size)} نتیجه"), RowList(dsos.map { d -> RowList.Row4(listOf(d.messier, d.name).filter { it.isNotEmpty() }.joinToString(" · "), "${d.type} · ${d.con}${if (d.common.isNotEmpty()) " · ${d.common}" else ""}", if (d.mag < 99) "قدر ${FT.num(d.mag, 1)}" else "—") }, 50f) { i -> selDso = dsos[i]; selStar = null; refresh() })
        if (stars.isEmpty() && dsos.isEmpty()) out += FW.note("موردی پیدا نشد.", 1)
        out += FW.attribution("ستارگان: Hipparcos (ESA 1997) از VizieR I/239؛ نام‌های فارسی از صور الکواکب صوفی و منابع برنامه. اجرام عمقی: OpenNGC (M. Verga)، CC BY-SA 4.0. M102 در فهرست‌ها مورد اختلاف است؛ اینجا NGC 5866 در نظر گرفته شده.")
        return out
    }
    private fun riseSet(ra: Double, dec: Double): Triple<Long?, Long?, Long?> {
        val o = V121.obs(); val day = FT.todayJdn(); var rise: Long? = null; var set: Long? = null; var tr: Long? = null; var best = -99.0
        var prev = Coords121.j2000ToHorizontal(ra, dec, Pages1207.localMs(day, 0), o).altitudeDeg; var t = Pages1207.localMs(day, 0) + 300_000L
        while (t <= Pages1207.localMs(day + 1, 0)) { val a = Coords121.j2000ToHorizontal(ra, dec, t, o).altitudeDeg
            if (prev < -0.57 && a >= -0.57 && rise == null) rise = t; if (prev >= -0.57 && a < -0.57 && set == null) set = t; if (a > best) { best = a; tr = t }; prev = a; t += 300_000L }
        return Triple(rise, tr, set)
    }
    private fun starCard(app: NojumApp, s: Star): Node {
        val x = Data121.hip()[s.hip]; val o = V121.obs(); val h = StarCatalog.horizontal(s, Feat.now, o); val (r, tr, st) = riseSet(s.raDeg, s.decDeg)
        val (gl, gb) = Coords121.eqToGal(s.raDeg, s.decDeg)
        val k = 1000.0 / 3600 / 1000 // mas → deg
        fun at(years: Double) = Pair(s.raDeg + s.pmRaMasYr * years * k / cos(Math.toRadians(s.decDeg)), s.decDeg + s.pmDecMasYr * years * k)
        val p10k = at(10000.0); val con = Constellations.find(s.raDeg, s.decDeg)
        return FW.card(FW.title(s.nameFa.ifEmpty { s.name.ifEmpty { s.designation } }, "${s.name} · ${s.designation} · HIP ${s.hip} · ${con.fa}"),
            FW.kv(listOfNotNull("بعد و میل (J2000)" to V121.ltr("${Coords121.hms(s.raDeg)}  ${Coords121.dms(s.decDeg)}"), "کهکشانی" to "l ${V121.deg(gl, 2)} · b ${V121.deg(gb, 2)}",
                "قدر ظاهری" to FT.num(s.mag, 2), x?.let { "اختلاف منظر" to "${FT.num(it.plx, 2)} ± ${FT.num(it.ePlx, 2)} میلی‌ثانیه‌ی قوس" },
                x?.takeIf { it.plx > 0 }?.let { "فاصله" to "${FT.num(it.distLy, if (it.distLy < 100) 1 else 0)} سال نوری" + if (it.ePlx / it.plx > 0.2) " (نامطمئن: خطای اختلاف منظر بیش از ۲۰٪)" else "" },
                x?.takeIf { it.plx > 0 }?.let { "قدر مطلق" to FT.num(Coords121.absoluteMag(s.mag, 1000 / it.plx), 2) },
                x?.let { "نوع طیفی" to V121.ltr(it.sp.trim()) }, x?.takeIf { !it.tempK.isNaN() }?.let { "دمای سطح (از B−V)" to "حدود ${FT.group((it.tempK / 100).roundToLong() * 100)} کلوین" },
                x?.let { "تغییرپذیری (Hipparcos)" to it.varFa }, x?.multFa?.takeIf { it.isNotEmpty() }?.let { "دوتایی" to it },
                "حرکت خاص" to "${FT.num(hypot(s.pmRaMasYr, s.pmDecMasYr), 1)} mas در سال · در ۱۰٬۰۰۰ سال ${FT.num(Coords121.separation(s.raDeg, s.decDeg, p10k.first, p10k.second) * 60, 1)}′ جابه‌جا می‌شود",
                "اکنون" to "ارتفاع ${V121.deg(h.altitudeDeg, 1)} · سمت ${V121.deg(h.azimuthDeg, 0)}", "امروز" to "طلوع ${r?.let { FT.hm(it) } ?: "—"} · گذر ${tr?.let { FT.hm(it) } ?: "—"} · غروب ${st?.let { FT.hm(it) } ?: "—"}"), rowH = 32f),
            FW.note("جرم و شعاع ستاره در این کاتالوگ نیست و برآورد نمی‌شود.", 1),
            V121.tag(V121.Kind.REFERENCE, "کاتالوگ Hipparcos؛ دما از فرمول Ballesteros (2012)؛ طلوع/غروب ارتفاع −۰٫۵۷° هر ۵ دقیقه", "ESA Hipparcos Main Catalogue (VizieR I/239)", "دما تقریبی (±۵۰۰ K)"))
    }
    private fun dsoCard(d: Data121.Dso): Node { val o = V121.obs(); val h = Coords121.j2000ToHorizontal(d.ra, d.dec, Feat.now, o); val (r, tr, st) = riseSet(d.ra, d.dec)
        return FW.card(FW.title(listOf(d.messier, d.name).filter { it.isNotEmpty() }.joinToString(" · "), "${d.type}${if (d.common.isNotEmpty()) " · ${d.common}" else ""}"),
            FW.kv(listOfNotNull("بعد و میل (J2000)" to V121.ltr("${Coords121.hms(d.ra)}  ${Coords121.dms(d.dec)}"), "صورت فلکی" to d.con, if (d.mag < 99) "قدر" to FT.num(d.mag, 1) else null,
                if (d.maj > 0) "اندازه‌ی ظاهری" to "${FT.num(d.maj, 1)}′ × ${FT.num(if (d.min > 0) d.min else d.maj, 1)}′" else null, if (!d.sb.isNaN()) "روشنایی سطحی" to "${FT.num(d.sb, 1)} mag/arcsec²" else null,
                d.hubble.takeIf { it.isNotEmpty() }?.let { "رده‌ی هابل" to it }, "دشواری رصد" to Data121.difficulty(d),
                "اکنون" to "ارتفاع ${V121.deg(h.altitudeDeg, 1)}", "امروز" to "طلوع ${r?.let { FT.hm(it) } ?: "—"} · گذر ${tr?.let { FT.hm(it) } ?: "—"} · غروب ${st?.let { FT.hm(it) } ?: "—"}"), rowH = 32f),
            V121.tag(V121.Kind.REFERENCE, "کاتالوگ OpenNGC؛ دشواری: قاعده‌ی ساده‌ی قدر و روشنایی سطحی", "OpenNGC (CC BY-SA 4.0)")) }
}

/** v12.1 — comparison with the reference (G305, G237, R07, A36, I22): live recomputation vs JPL Horizons DE441 rows shipped with the app. */
object Compare121 : P121() {
    class D(val rows: List<Pair<String, String>>, val worst: Map<String, Double>, val tests: List<String>)
    private val data = Async<D>()
    val FILES = listOf("h_10" to AB.SUN, "h_301" to AB.MOON, "h_199" to AB.MERCURY, "h_299" to AB.VENUS, "h_499" to AB.MARS, "h_599" to AB.JUPITER, "h_699" to AB.SATURN, "h_799" to AB.URANUS, "h_899" to AB.NEPTUNE)
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += FW.hero("مقایسه با مرجع", "همین گوشی دوباره محاسبه می‌کند و با JPL Horizons (DE441) می‌سنجد", "book", Theme.accent)
        data.load("c", root = { root }) {
            val rows = ArrayList<Pair<String, String>>(); val worst = LinkedHashMap<String, Double>()
            val fmt = java.time.format.DateTimeFormatter.ofPattern("yyyy-MMM-dd HH:mm:ss.SSS", java.util.Locale.US)
            for ((f, b) in FILES) { var w = 0.0
                Res.open("v121/horizons/$f.txt").bufferedReader().forEachLine { l -> val p = l.trim().split(Regex("\\s+")); if (p.size < 4) return@forEachLine
                    val ms = java.time.LocalDateTime.parse("${p[0]} ${p[1]}", fmt).toInstant(java.time.ZoneOffset.UTC).toEpochMilli()
                    val me = Ephemeris.position(b, ms, false); val d = AMath.separationDeg(me.raDeg, me.decDeg, p[2].toDouble(), p[3].toDouble()) * 3600
                    w = max(w, d); rows += "${b.fa} · ${V121.ltr(p[0])}" to "${FT.num(d, 2)}″" }
                worst[b.fa] = w }
            val tests = try { Res.open("v121/validation.txt").bufferedReader().readLines() } catch (_: Throwable) { emptyList() }
            D(rows, worst, tests)
        }
        val d = data.data ?: run { out += FW.note("در حال محاسبه‌ی ۵۴ موقعیت…", 1); return out }
        out += FW.card(FW.title("بیشترین اختلاف هر جرم (۱۹۸۰ تا ۲۰۳۰)", "اختلاف زاویه‌ای بعد/میل ظاهری با JPL"), FW.kv(d.worst.map { it.key to "${FT.num(it.value, 2)}″" }, rowH = 30f),
            V121.tag(V121.Kind.COMPUTED, "VSOP87D و ELP/MPP02 این برنامه در برابر JPL Horizons، بعد و میل ظاهری زمین‌مرکزی (airless apparent)", "JPL Horizons DE441 (docs/sources/horizons)", "واحد: ثانیه‌ی قوس"))
        out += FW.card(FW.title("همه‌ی ردیف‌ها", ""), FW.kv(d.rows, rowH = 28f))
        if (d.tests.isNotEmpty()) out += FW.card(FW.title("آزمون‌های موتور ۱۲.۱ (JVM)", d.tests.lastOrNull() ?: ""), FW.note(d.tests.dropLast(1).joinToString("\n"), -1, Theme.TEXT2, 10.5f),
            V121.tag(V121.Kind.REFERENCE, "مراجع: astronomy-engine (MIT)، Meeus، Vallado SGP4، JPL Horizons، NASA eclipse، IMO 2026", "test/v121/Ref121.kt"))
        return out
    }
}

/** v12.1 — offline rule-based astronomy Q&A (G230, R32, A29). Answers only from the engine; no answer is invented. */
object Ask121 : P121() {
    private var q = ""
    val SAMPLES = listOf("ماه امشب چند درصد روشن است؟", "بدر بعدی کی است؟", "ماه نو بعدی؟", "خورشید امروز کی طلوع می‌کند؟", "قمر در عقرب بعدی؟", "مشتری کجاست؟", "گرفت بعدی؟", "تحویل سال بعدی؟", "بارش شهابی بعدی؟", "ماه در کدام منزل است؟", "زحل رجعی است؟")
    fun answer(q0: String): Pair<String, String>? {
        val q = q0.replace('ي', 'ی').replace('ك', 'ک'); val now = Feat.now; val o = V121.obs(); val c = PlaceStore.current
        val planet = AB.values().firstOrNull { it.isPlanet && it != AB.SUN && it != AB.MOON && (q.contains(it.fa) || q.contains(it.faAlt)) }
        return when {
            planet != null -> { val p = Ephemeris.position(planet, now, true); val h = V121.horizontal(planet, now, o)
                "${planet.fa} اکنون در ${Constellations.find(p.raDeg, p.decDeg, p.jde).fa} است، ارتفاع ${V121.deg(h.altitudeDeg, 0)} و سمت ${V121.deg(h.azimuthDeg, 0)} از ${c.name}؛ قدر ${FT.num(Ephemeris.magnitude(p), 1)}، ${if (p.retrograde) "رجعی" else "مستقیم"}، فاصله ${FT.num(p.distanceAU, 3)} واحد نجومی." to "VSOP87D، موتور همین برنامه" }
            q.contains("بدر") -> Lunar.nextPhase(now, PhaseType.FULL).let { "بدر بعدی ${V121.dts(it.epochMs)} است${if (it.isSupermoon) " (ابرماه)" else ""}." to "ELP/MPP02، موتور همین برنامه" }
            q.contains("ماه نو") || q.contains("مقارنه") || q.contains("محاق") -> Lunar.nextPhase(now, PhaseType.NEW).let { "مقارنه‌ی بعدی (ماه نو نجومی) ${V121.dts(it.epochMs)} است؛ دیدن هلال در «رؤیت هلال» بررسی می‌شود." to "ELP/MPP02" }
            q.contains("عقرب") -> (MoonInScorpio.current(now, ScorpioMode.SIGN) ?: MoonInScorpio.next(now, ScorpioMode.SIGN)).let { "قمر در عقرب (برج استوایی ۲۱۰° تا ۲۴۰°): ${V121.dts(it.startMs)} تا ${V121.dts(it.endMs)}. سه روش دیگر در «قمر در عقرب: چهار روش». حکم آن باور سنتی است." to "زمان: ELP/MPP02؛ حکم: متون اختیارات (سنتی)" }
            q.contains("منزل") -> Lunar.MANSIONS[Mansions121.mansionAt(now, Mansions121.Method.EQUAL_TROPICAL)].let { "ماه اکنون در منزل ${it.fa} (${it.ar}) است، به روش تقسیم برابر از اعتدال." to Mansions121.SRC }
            q.contains("طلوع") && q.contains("خورشید") || q.contains("غروب") && q.contains("خورشید") -> RiseSet.of(AB.SUN, FT.localDate(FT.todayJdn()), FT.zone(), o).let { "در ${c.name} امروز طلوع خورشید ${it.rise?.let { t -> FT.hm(t) } ?: "—"} و غروب ${it.set?.let { t -> FT.hm(t) } ?: "—"} است (لبه‌ی بالایی، شکست نور ۳۴′)." to "VSOP87D، موتور همین برنامه" }
            q.contains("ماه") && (q.contains("روشن") || q.contains("درصد") || q.contains("فاز") || q.contains("امشب")) -> Lunar.info(now).let { "ماه اکنون ${FT.num(it.illumination * 100, 0)}٪ روشن، ${it.phaseNameFa} و ${FT.num(it.ageDays, 1)} روزه است؛ فاصله ${V121.km(it.distanceKm)}." to "ELP/MPP02" }
            q.contains("گرفت") || q.contains("کسوف") || q.contains("خسوف") -> { val y = java.time.Instant.ofEpochMilli(now).atZone(FT.zone()).year
                val s = (y..y + 3).flatMap { Eclipses.solarEclipses(it) }.firstOrNull { it.maxMs > now }; val l = (y..y + 3).flatMap { Eclipses.lunarEclipses(it) }.firstOrNull { it.maxMs > now }
                "خورشیدگرفتگی بعدی: ${s?.let { "${it.type.fa}، ${V121.dt(it.maxMs)}" } ?: "—"}. ماه‌گرفتگی بعدی: ${l?.let { "${it.type.fa}، ${V121.dt(it.maxMs)}" } ?: "—"}. دیده‌شدن از ${c.name} در صفحه‌ی گرفت‌ها." to "Meeus فصل ۵۴ + اپمریس کامل" }
            q.contains("تحویل") || q.contains("نوروز") || q.contains("اعتدال") -> { val y = FT.jalali(FT.todayJdn()).year; val t = Seasons.nowruz(y).let { if (it < now) Seasons.nowruz(y + 1) else it }
                "تحویل سال بعدی ${V121.dts(t)} به وقت ${c.name} است." to "VSOP87D (طول ظاهری خورشید = ۰°)" }
            q.contains("شهاب") || q.contains("بارش") -> { val y = java.time.Instant.ofEpochMilli(now).atZone(FT.zone()).year
                val p = (Meteors121.LIST.filter { it.zhr !in 0..9 }.map { Meteors121.peak(it, y, o) } + Meteors121.LIST.filter { it.zhr !in 0..9 }.map { Meteors121.peak(it, y + 1, o) }).filter { it.peakMs > now }.minByOrNull { it.peakMs }
                (p?.let { "بارش بعدی ${it.shower.fa} با اوج ${V121.dt(it.peakMs)}؛ ZHR ${if (it.shower.zhr < 0) "متغیر" else Fa.d(it.shower.zhr)}، ماه ${FT.num(it.moonIllum * 100, 0)}٪ روشن." } ?: "—") to Meteors121.SRC }
            q.contains("ایستگاه") || q.contains("ISS", true) -> "گذرهای ایستگاه فضایی به TLE تازه نیاز دارد؛ صفحه‌ی «گذر ایستگاه فضایی» را باز کنید." to "CelesTrak/NORAD + SGP4"
            else -> null
        }
    }
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += FW.hero("پرسش نجومی (آفلاین)", "پاسخ فقط از محاسبه‌ی همین برنامه، با منبع؛ حدس زده نمی‌شود", "abjad", Theme.accent)
        out += FW.field("پرسش", q.ifEmpty { "بپرسید…" }, "abjad") { FInput.edit(app, "پرسش", q, FInput.FA) { q = it; refresh() } }
        out += FW.pills(SAMPLES.map { s -> s to { q = s; refresh() } })
        if (q.isNotBlank()) { val a = try { answer(q) } catch (t: Throwable) { null }
            out += if (a == null) FW.card(FW.note("برای این پرسش پاسخ محاسباتی ندارم و حدس نمی‌زنم. پرسش‌های نمونه را ببینید یا صفحه‌ی مربوط را باز کنید.", 1))
            else FW.card(FW.note(a.first, 1, Theme.TEXT, 14f), V121.tag(if (a.second.contains("سنتی")) V121.Kind.TRADITIONAL else V121.Kind.COMPUTED, "پاسخ قاعده‌محور از موتور", a.second)) }
        out += FW.note("این دستیار مدل زبانی نیست و به اینترنت وصل نمی‌شود؛ فقط پرسش‌هایی را که الگوی محاسباتی دارند پاسخ می‌دهد.", 1)
        return out
    }
}

/** v12.1 — conception ↔ birth (#119). Medical rule-of-thumb, labelled; not medical advice. */
object Conception121 : P121() {
    private var mode = 0; private var jdn = 0; private var reverse = false
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>(); if (jdn == 0) jdn = FT.todayJdn()
        out += FW.hero("از اقدام تا تولد", "تاریخ احتمالی زایمان و برعکس", "calendar", 0xFFFF8FB1.toInt())
        out += SelChips(listOf("از تاریخ به زایمان", "از زایمان دلخواه به عقب"), if (reverse) 1 else 0) { reverse = it == 1; refresh() }
        if (!reverse) out += SelChips(listOf("تاریخ اقدام (نزدیکی)", "تاریخ لقاح", "اولین روز آخرین قاعدگی (LMP)", "روز تخمک‌گذاری"), mode) { mode = it; refresh() }
        val j = FT.jalali(jdn)
        out += FW.field(if (reverse) "تاریخ زایمان دلخواه" else "تاریخ", FT.jLong(jdn), "calendar") { FPick.date(app, "تاریخ", 0, j.year, j.month, j.day) { y, m, d -> jdn = ir.nojum.calendar.cal.Jalali.toJdn(y, m, d); refresh() } }
        fun f(x: Int) = "${FT.jLong(x)} (${FT.gLong(x)})"
        if (!reverse) {
            // conception (fertilisation) day range
            val (c0, c1) = when (mode) { 0 -> jdn to jdn + 5; 1 -> jdn to jdn; 2 -> jdn + 11 to jdn + 21; else -> jdn to jdn + 1 }
            out += FW.card(FW.title("نتیجه", ""), FW.kv(listOf("لقاح محتمل" to if (c0 == c1) f(c0) else "${FT.jShort(c0)} تا ${FT.jShort(c1)}",
                "تاریخ احتمالی زایمان (۲۶۶ روز پس از لقاح = ۲۸۰ روز پس از LMP)" to if (c0 == c1) f(c0 + 266) else "${FT.jShort(c0 + 266)} تا ${FT.jShort(c1 + 266)}",
                "بازه‌ی زایمان رسیده (هفته‌ی ۳۷ تا ۴۲)" to "${FT.jShort(c0 + 245)} تا ${FT.jShort(c1 + 280)}", "پایان سه‌ماهه‌ی اول (هفته‌ی ۱۳)" to FT.jShort(c0 - 14 + 91)), rowH = 34f),
                FW.note(when (mode) { 0 -> "لقاح فقط اگر نزدیکی در «پنجره‌ی باروری» (۵ روز پیش تا روز تخمک‌گذاری) باشد رخ می‌دهد؛ اسپرم تا حدود ۵ روز زنده می‌ماند، پس لقاح تا ۵ روز پس از نزدیکی ممکن است."
                    2 -> "تخمک‌گذاری در چرخه‌ی ۲۸ روزه حدود روز ۱۴ است اما در افراد مختلف ۱۱ تا ۲۱ روز پس از LMP رخ می‌دهد."; else -> "" }),
                V121.tag(V121.Kind.FORECAST, "قاعده‌ی نگله (LMP + ۲۸۰ روز)؛ ترم کامل ۳۷ تا ۴۲ هفته؛ فقط حدود ۴٪ نوزادان دقیقاً در تاریخ احتمالی به دنیا می‌آیند", "ACOG Committee Opinion 579 (تعریف ترم)، ACOG 700 (تخمین تاریخ زایمان)", "توصیه‌ی پزشکی نیست؛ سونوگرافی سه‌ماهه‌ی اول دقیق‌تر است"))
        } else {
            out += FW.card(FW.title("برای زایمان در ${FT.jShort(jdn)}", ""), FW.kv(listOf("لقاح محتمل" to f(jdn - 266), "بازه‌ی لقاح (اگر زایمان در هفته‌ی ۳۷ تا ۴۲ باشد)" to "${FT.jShort(jdn - 280)} تا ${FT.jShort(jdn - 245)}",
                "پنجره‌ی اقدام (تا ۵ روز پیش از لقاح)" to "${FT.jShort(jdn - 266 - 5)} تا ${FT.jShort(jdn - 266)}", "اولین روز آخرین قاعدگی معادل" to f(jdn - 280)), rowH = 34f),
                V121.tag(V121.Kind.FORECAST, "۲۶۶ روز از لقاح؛ پراکندگی طبیعی ±۲ هفته", "ACOG 579 و 700", "توصیه‌ی پزشکی نیست"))
        }
        return out
    }
}
