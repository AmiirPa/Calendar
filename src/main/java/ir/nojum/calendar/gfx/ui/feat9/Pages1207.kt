package ir.nojum.calendar.gfx.ui.feat9

import ir.nojum.calendar.astro.AMath
import ir.nojum.calendar.astro.Ephemeris
import ir.nojum.calendar.astro.Lunar
import ir.nojum.calendar.astro.Observer
import ir.nojum.calendar.astro.RiseSet
import ir.nojum.calendar.astro.RiseSetState
import ir.nojum.calendar.astro.Transits
import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.cal.Jalali
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.feat.*
import kotlin.math.*
import ir.nojum.calendar.astro.Body as AB

/**
 * v12.0.8 REQUESTS_MASTER rows — every value is computed by this app's validated engine (VSOP87 / ELP-MPP02, docs/planetarium_validation.md):
 *  «خورشید و زمین در یک سال»: R0496/R0568 sun sign ingresses · R0516 day-length curve · R0500 equilux · R1519 noon altitude through the year ·
 *  R0518/R0519 subsolar latitude & zenith passage · R1520 analemma · R0575 perihelion/aphelion · R0573 top-of-atmosphere daily insolation.
 *  «ماه و سیارات در یک سال»: R0538 Moon meridian transit · R0539 Moon time above the horizon · R0533/R0534 perigee & apogee table ·
 *  R1506 Moon illumination for 30 days · R0557 greatest elongations of Mercury & Venus · R1503 magnitude · R1504 apparent diameter · R1505 distance.
 */
object Pages1207 {
    fun install() {
        Index9.reg(Index9.F("sun-earth-year", "خورشید و زمین", "ورود به برج‌ها، طول روز، سمت‌الرأس، آنالما، حضیض و اوج زمین، تابش", "sun") { SunEarthYear.page(it) })
        Index9.reg(Index9.F("moon-planets-year", "ماه و سیارات", "گذر ماه از نصف‌النهار، حضیض و اوج، روشنایی، کشیدگی، قدر و قطر", "planet") { MoonPlanetsYear.page(it) })
    }
    /** x ticks at 1 Farvardin and 1 Mehr (two labels per year: long month names do not fit closer at 320 dp × 1.3), for a series whose x is days since [jdn0]. */
    fun monthTicks(jdn0: Int, days: Int): List<Pair<Float, String>> {
        val out = ArrayList<Pair<Float, String>>(); var j = Jalali.fromJdn(jdn0); var y = j.year; var m = j.month
        for (k in 0 until 14) { val jd = Jalali.toJdn(y, m, 1); val x = (jd - jdn0).toFloat(); if (x in 0f..days.toFloat() && m % 6 == 1) out += x to Fa.months[m - 1]
            m++; if (m > 12) { m = 1; y++ } }
        return out
    }
    fun dateTime(ms: Long): String = "${FT.jShort(FT.jdnOf(ms))} · ${FT.hm(ms)}"
    fun localMs(jdn: Int, hour: Int, min: Int = 0): Long { val g = CalMath.jdnToGregorian(jdn); return java.time.LocalDate.of(g[0], g[1], g[2]).atTime(hour, min).atZone(FT.zone()).toInstant().toEpochMilli() }
}

object SunEarthYear : FPage() {
    /** Solar constant, W/m² (Kopp & Lean 2011, Geophys. Res. Lett. 38, L01706). */
    const val S0 = 1361.0
    class Y(val jdn0: Int, val days: Int, val ingress: List<Pair<Long, Int>>, val dayLen: FloatArray, val noonAlt: FloatArray, val dec: FloatArray,
            val insol: FloatArray, val analemma: FloatArray, val peri: Pair<Long, Double>, val aph: Pair<Long, Double>)
    private val data = Async<Y>()
    override fun onOpen(app: NojumApp) { PlaceStore.init(app.s) }

    private fun extremum(fromMs: Long, toMs: Long, min: Boolean): Pair<Long, Double> {
        fun r(t: Long) = Ephemeris.position(AB.SUN, t, false).distanceAU
        var best = fromMs; var bv = r(fromMs); var t = fromMs
        while (t <= toMs) { val v = r(t); if (if (min) v < bv else v > bv) { bv = v; best = t }; t += 86_400_000L }
        var lo = best - 2 * 86_400_000L; val hi = best + 2 * 86_400_000L; t = lo
        while (t <= hi) { val v = r(t); if (if (min) v < bv else v > bv) { bv = v; best = t }; t += 600_000L }
        return best to bv
    }

    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>(); val c = PlaceStore.current; val obs = Observer(c.lat, c.lon, c.elev); val z = FT.zone()
        out += FW.hero("خورشید و زمین", "به افق ${c.name} · سال ${Fa.d(Jalali.fromJdn(FT.todayJdn()).year)} خورشیدی · همه از محاسبه‌ی همین برنامه", "sun", 0xFFFFB13A.toInt())
        val jy = Jalali.fromJdn(FT.todayJdn()).year
        data.load("$jy|${c.id}", root = { root }) {
            val jdn0 = Jalali.toJdn(jy, 1, 1); val days = Jalali.toJdn(jy + 1, 1, 1) - jdn0
            val ing = Transits.signIngresses(AB.SUN, Pages1207.localMs(jdn0, 0) - 86_400_000L, Pages1207.localMs(jdn0 + days, 0))
            val dl = FloatArray(days); val na = FloatArray(days); val de = FloatArray(days); val ins = FloatArray(days); val an = FloatArray(days * 2)
            val phi = Math.toRadians(c.lat)
            for (i in 0 until days) { val jd = jdn0 + i; val g = CalMath.jdnToGregorian(jd)
                val rs = RiseSet.of(AB.SUN, java.time.LocalDate.of(g[0], g[1], g[2]), z, obs)
                dl[i] = when { rs.state == RiseSetState.ALWAYS_UP -> 24f; rs.state == RiseSetState.ALWAYS_DOWN -> 0f
                    rs.rise != null && rs.set != null && rs.set!! > rs.rise!! -> (rs.set!! - rs.rise!!) / 3_600_000f; else -> Float.NaN }
                na[i] = rs.transitAltitudeDeg.toFloat()
                val noon = rs.transit ?: Pages1207.localMs(jd, 12); val p = Ephemeris.position(AB.SUN, noon, false); de[i] = p.decDeg.toFloat()
                val d = Math.toRadians(p.decDeg); val h0 = acos((-tan(phi) * tan(d)).coerceIn(-1.0, 1.0))
                ins[i] = (S0 / PI / (p.distanceAU * p.distanceAU) * (h0 * sin(phi) * sin(d) + cos(phi) * cos(d) * sin(h0))).toFloat()
                val hz = RiseSet.horizontal(AB.SUN, Pages1207.localMs(jd, 12), obs, true); an[i * 2] = hz.azimuthDeg.toFloat(); an[i * 2 + 1] = hz.altitudeDeg.toFloat() }
            val s = Pages1207.localMs(jdn0, 0); val e = Pages1207.localMs(jdn0 + days, 0)
            // perihelion ≈ early January (Dey), aphelion ≈ early July (Tir): search the whole Jalali year
            Y(jdn0, days, ing, dl, na, de, ins, an, extremum(s, e, true), extremum(s, e, false))
        }
        val y = data.data
        if (y == null) { out += FW.note(if (data.error != null) "محاسبه انجام نشد." else "در حال محاسبه‌ی ۳۶۵ روز…", 1); return out }
        val today = FT.todayJdn() - y.jdn0; val ticks = Pages1207.monthTicks(y.jdn0, y.days)
        fun series(a: FloatArray) = FloatArray(a.size * 2) { if (it % 2 == 0) (it / 2).toFloat() else a[it / 2] }
        fun mark(a: FloatArray) = if (today in a.indices && !a[today].isNaN()) listOf(Triple(today.toFloat(), a[today], Theme.accent)) else emptyList()
        // 1) sign ingresses (R0496, R0568)
        out += FW.card(FW.title("ورود خورشید به برج‌ها", "لحظه‌ی رسیدن طول دایره‌البروجی ظاهری خورشید به آغاز هر برج (منطقه‌البروج استوایی)"),
            FW.kv(y.ingress.filter { it.first >= Pages1207.localMs(y.jdn0, 0) - 86_400_000L }.take(12).map { (ms, k) -> ir.nojum.calendar.gfx.data.Terms.SIGNS[k] to Pages1207.dateTime(ms) }, rowH = 34f),
            FW.note("ورود به حمل همان لحظه‌ی تحویل سال است؛ ساعت‌ها به وقت ${c.name}."))
        // 2) day length (R0516) + equilux (R0500)
        val dl = y.dayLen; val valid = dl.indices.filter { !dl[it].isNaN() }
        if (valid.isNotEmpty()) {
            val lmax = valid.maxByOrNull { dl[it] }!!; val lmin = valid.minByOrNull { dl[it] }!!
            fun hm(hrs: Float): String { val m = (hrs * 60).roundToInt(); return "${Fa.d(m / 60)} ساعت و ${Fa.d(m % 60)} دقیقه" }
            val half = y.days / 2
            val eqA = valid.filter { it < half }.minByOrNull { abs(dl[it] - 12f) }; val eqB = valid.filter { it >= half }.minByOrNull { abs(dl[it] - 12f) }
            val rows = arrayListOf("بلندترین روز" to "${FT.jShort(y.jdn0 + lmax)} · ${hm(dl[lmax])}", "کوتاه‌ترین روز" to "${FT.jShort(y.jdn0 + lmin)} · ${hm(dl[lmin])}")
            if (today in dl.indices && !dl[today].isNaN()) rows.add(0, "امروز" to hm(dl[today]))
            if (eqA != null && abs(dl[eqA] - 12f) < .05f) rows += "برابری روز و شب (بهار)" to "${FT.jShort(y.jdn0 + eqA)} · ${hm(dl[eqA])}"
            if (eqB != null && abs(dl[eqB] - 12f) < .05f) rows += "برابری روز و شب (پاییز)" to "${FT.jShort(y.jdn0 + eqB)} · ${hm(dl[eqB])}"
            val lo = floor(dl[lmin] - 1f).coerceAtLeast(0f); val hi = ceil(dl[lmax] + 1f).coerceAtMost(24f)
            out += FW.card(FW.title("طول روز در طول سال", "از طلوع تا غروب (لبه‌ی بالای قرص، با شکست جو)؛ نقطه = امروز"),
                Custom(190f) { g, w, h -> Chart.draw(g, w, h, 0f, y.days.toFloat(), lo, hi, listOf(Chart.Series(0xFFFFA43A.toInt(), series(dl))), ticks,
                    (lo.toInt()..hi.toInt() step 2).map { it.toFloat() to Fa.d(it) + "س" }, mark(dl)) },
                FW.kv(rows, rowH = 34f),
                FW.note("روز «برابری» (طول روز ۱۲ ساعت) به خاطر شکست جو و تعریف طلوع با لبه‌ی بالای قرص، چند روز با اعتدال فرق دارد."))
        }
        // 3) noon altitude through the year (R1519) + subsolar point / zenith passage (R0518, R0519)
        val na = y.noonAlt
        out += FW.card(FW.title("ارتفاع خورشید هنگام ظهر در طول سال", "ارتفاع هندسی در لحظه‌ی گذر از نصف‌النهار؛ نقطه = امروز"),
            Custom(190f) { g, w, h -> Chart.draw(g, w, h, 0f, y.days.toFloat(), 0f, 90f, listOf(Chart.Series(0xFFE5484D.toInt(), series(na))), ticks,
                listOf(0f to "۰°", 30f to "۳۰°", 60f to "۶۰°", 90f to "۹۰°"), mark(na)) })
        val decT = if (today in y.dec.indices) y.dec[today] else Float.NaN
        val zen = ArrayList<Int>(); for (i in 1 until y.dec.size) if ((y.dec[i - 1] - c.lat) * (y.dec[i] - c.lat) <= 0) zen += i
        val zRows = arrayListOf<Pair<String, String>>()
        if (!decT.isNaN()) zRows += "تابش عمود امروز" to "روی مدار ${FT.num(abs(decT).toDouble(), 2)}° ${if (decT >= 0) "شمالی" else "جنوبی"}"
        val maxDec = y.dec.maxOrNull() ?: 23.44f
        zRows += if (zen.isNotEmpty()) "خورشید در سمت‌الرأس ${c.name}" to zen.joinToString(" و ") { FT.jShort(y.jdn0 + it) }
            else "خورشید در سمت‌الرأس ${c.name}" to "هرگز (عرض ${FT.num(abs(c.lat), 1)}° بیرون از مدارهای ±${FT.num(maxDec.toDouble(), 2)}° است)"
        out += FW.card(FW.title("تابش عمودی و عبور از سمت‌الرأس", "خورشید ظهر فقط روی عرضی عمود می‌تابد که برابر میل آن است"), FW.kv(zRows, rowH = 40f))
        // 4) analemma (R1520)
        val an = y.analemma; var amin = 90f; var amax = 0f; var zmin = 360f; var zmax = 0f
        for (i in 0 until an.size / 2) { amin = min(amin, an[i * 2 + 1]); amax = max(amax, an[i * 2 + 1]); zmin = min(zmin, an[i * 2]); zmax = max(zmax, an[i * 2]) }
        val ap = FloatArray(an.size); for (i in 0 until an.size / 2) { ap[i * 2] = an[i * 2]; ap[i * 2 + 1] = an[i * 2 + 1] }
        val dots = (0 until an.size / 2 step 7).map { Triple(an[it * 2], an[it * 2 + 1], 0xFFFFA43A.toInt()) } + (if (today in 0 until an.size / 2) listOf(Triple(an[today * 2], an[today * 2 + 1], Theme.accent)) else emptyList())
        val zp = max(2f, (zmax - zmin) * .08f); val alp = max(2f, (amax - amin) * .06f)
        out += FW.card(FW.title("آنالما (هشت خورشیدی)", "جای خورشید هر روز ساعت ۱۲:۰۰ به وقت رسمی؛ محور افقی سمت، عمودی ارتفاع"),
            Custom(240f) { g, w, h -> Chart.draw(g, w, h, zmin - zp, zmax + zp, amin - alp, amax + alp, emptyList(),
                listOf(floor(zmin).toFloat() to Fa.d(floor(zmin).toInt()) + "°", ((zmin + zmax) / 2).roundToInt().toFloat() to Fa.d(((zmin + zmax) / 2).roundToInt()) + "°", ceil(zmax).toFloat() to Fa.d(ceil(zmax).toInt()) + "°"),
                (0..90 step 15).map { it.toFloat() to Fa.d(it) + "°" }, dots) },
            FW.note("پهنای هشت از معادله‌ی زمان می‌آید و بلندی آن از میل خورشید (±۲۳٫۴°)."))
        // 5) perihelion / aphelion (R0575)
        out += FW.card(FW.title("حضیض و اوج مداری زمین", "نزدیک‌ترین و دورترین فاصله‌ی زمین تا خورشید در این سال (VSOP87)"),
            FW.kv(listOf("حضیض (نزدیک‌ترین)" to "${Pages1207.dateTime(y.peri.first)} · ${FT.num(y.peri.second, 6)} واحد نجومی",
                "اوج (دورترین)" to "${Pages1207.dateTime(y.aph.first)} · ${FT.num(y.aph.second, 6)} واحد نجومی",
                "اختلاف" to "${Fa.d(((y.aph.second - y.peri.second) * AMath.AU_KM / 1000).roundToInt())} هزار کیلومتر"), rowH = 40f),
            FW.note("فاصله‌ی مرکز زمین تا مرکز خورشید با گام جست‌وجوی ۱۰ دقیقه. چون کمینه و بیشینه بسیار پهن‌اند، زمان آن‌ها با مرجع مستقل (astronomy-engine) تا حدود نیم ساعت فرق دارد؛ فاصله‌ها تا پنج رقم اعشار یکسان‌اند."))
        // 6) top-of-atmosphere daily insolation (R0573)
        val ins = y.insol; val imax = ins.indices.maxByOrNull { ins[it] }!!; val imin = ins.indices.minByOrNull { ins[it] }!!
        val itop = ceil(ins[imax] / 50f) * 50f
        out += FW.card(FW.title("تابش روزانه‌ی خورشید بالای جو", "میانگین شبانه‌روزی روی سطح افقی به عرض ${FT.num(c.lat, 2)}° (وات بر متر مربع)"),
            Custom(190f) { g, w, h -> Chart.draw(g, w, h, 0f, y.days.toFloat(), 0f, itop, listOf(Chart.Series(0xFFFFC24A.toInt(), series(ins))), ticks,
                (0..itop.toInt() step 100).map { it.toFloat() to Fa.d(it) }, mark(ins)) },
            FW.kv(listOf("بیشترین" to "${FT.jShort(y.jdn0 + imax)} · ${Fa.d(ins[imax].roundToInt())} W/m²", "کمترین" to "${FT.jShort(y.jdn0 + imin)} · ${Fa.d(ins[imin].roundToInt())} W/m²") +
                (if (today in ins.indices) listOf("امروز" to "${Fa.d(ins[today].roundToInt())} W/m²") else emptyList()), rowH = 34f),
            FW.note("Q = (S₀/π)(۱/r²)(h₀ sinφ sinδ + cosφ cosδ sin h₀)، با ثابت خورشیدی S₀ = ۱۳۶۱ W/m² (Kopp & Lean 2011). این تابش بالای جوّ است، نه روی زمین (ابر و هوا لحاظ نشده)."))
        return out
    }
}

object MoonPlanetsYear : FPage() {
    class M(val transit: Long?, val transitAlt: Double, val upFrom: Long?, val upTo: Long?, val apsides: List<Triple<Long, Double, Boolean>>, val illum: FloatArray,
            val elong: List<Triple<AB, Long, Double>>, val east: List<Boolean>, val mag: List<FloatArray>, val diam: List<FloatArray>, val dist: List<FloatArray>, val helio: List<FloatArray>, val t0: Long)
    private val data = Async<M>()
    val PL = listOf(AB.MERCURY, AB.VENUS, AB.MARS, AB.JUPITER, AB.SATURN)
    val PC = intArrayOf(0xFFB0B0B0.toInt(), 0xFFE8C46A.toInt(), 0xFFE5484D.toInt(), 0xFFC9A07A.toInt(), 0xFF4A86E8.toInt())
    override fun onOpen(app: NojumApp) { PlaceStore.init(app.s) }

    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>(); val c = PlaceStore.current; val obs = Observer(c.lat, c.lon, c.elev)
        out += FW.hero("ماه و سیارات", "به افق ${c.name} · همه از محاسبه‌ی همین برنامه (ELP-MPP02 و VSOP87)", "planet", 0xFFB8C7FF.toInt())
        val today = FT.todayJdn()
        data.load("$today|${c.id}", root = { root }) {
            val d0 = Pages1207.localMs(today, 0)
            // Moon: meridian transit today, and the above-horizon interval that contains it (5-min scan, then 20-s refine)
            val tr = RiseSet.transits(AB.MOON, d0, d0 + 86_400_000L, obs).first
            val trAlt = if (tr != null) RiseSet.horizontal(AB.MOON, tr, obs, false).altitudeDeg else Double.NaN
            fun up(t: Long) = RiseSet.horizontal(AB.MOON, t.toDouble(), obs, false).altitudeDeg > RiseSet.standardAltitude(AB.MOON, t.toDouble(), obs)
            var a: Long? = null; var b: Long? = null
            if (tr != null && trAlt > 0) {
                fun edge(dir: Int): Long? { var t: Long = tr; var k = 0; while (k < 400 && up(t)) { t += dir * 300_000L; k++ }; if (k >= 400) return null
                    var lo: Long = t - dir * 300_000L; var hi: Long = t; repeat(14) { val m = (lo + hi) / 2; if (up(m)) lo = m else hi = m }; return lo }
                a = edge(-1); b = edge(1)
            }
            // perigee / apogee for ~6 months
            fun dist(ms: Long) = Ephemeris.position(AB.MOON, ms, false).distanceKm
            val ds = DoubleArray(190) { dist(d0 + it * 86_400_000L) }; val aps = ArrayList<Triple<Long, Double, Boolean>>()
            for (i in 1 until ds.size - 1) { val isMin = ds[i] < ds[i - 1] && ds[i] <= ds[i + 1]; val isMax = ds[i] > ds[i - 1] && ds[i] >= ds[i + 1]
                if (isMin || isMax) { var best = d0 + i * 86_400_000L; var bv = ds[i]; var t = best - 36 * 3_600_000L
                    while (t <= best + 36 * 3_600_000L) { val v = dist(t); if (if (isMin) v < bv else v > bv) { bv = v; best = t }; t += 600_000L }
                    aps += Triple(best, bv, isMin) } }
            // Moon illumination, every 3 h for 30 days
            val il = FloatArray(240) { Lunar.info(d0 + it * 3 * 3_600_000L).illumination.toFloat() }
            // greatest elongations of Mercury / Venus in the next ~2 years (Venus has a ~584-day cycle)
            val el = ArrayList<Triple<AB, Long, Double>>(); val east = ArrayList<Boolean>()
            for (pb in listOf(AB.MERCURY, AB.VENUS)) {
                val n = 760; val e = DoubleArray(n) { Ephemeris.elongationDeg(pb, d0 + it * 86_400_000L) }
                for (i in 1 until n - 1) if (e[i] > e[i - 1] && e[i] >= e[i + 1]) {
                    var best = d0 + i * 86_400_000L; var bv = e[i]; var t = best - 36 * 3_600_000L
                    while (t <= best + 36 * 3_600_000L) { val v = Ephemeris.elongationDeg(pb, t); if (v > bv) { bv = v; best = t }; t += 600_000L }
                    el += Triple(pb, best, bv)
                    val sl = Ephemeris.position(AB.SUN, best, false).lonDeg; val pl = Ephemeris.position(pb, best, false).lonDeg
                    east += AMath.norm180(pl - sl) > 0 }
            }
            // magnitude / apparent diameter / distance, every 3 days for a year
            val mg = ArrayList<FloatArray>(); val dm = ArrayList<FloatArray>(); val dt = ArrayList<FloatArray>(); val hl = ArrayList<FloatArray>()
            for (pb in PL) { val n = 122; val m1 = FloatArray(n * 2); val m2 = FloatArray(n * 2); val m3 = FloatArray(n * 2); val m4 = FloatArray(n * 2)
                for (i in 0 until n) { val p = Ephemeris.position(pb, d0 + i * 3 * 86_400_000L, false); val x = (i * 3).toFloat()
                    m1[i * 2] = x; m1[i * 2 + 1] = if ((pb == AB.MERCURY || pb == AB.VENUS) && Ephemeris.elongationDeg(pb, d0 + i * 3 * 86_400_000L) < 10.0) Float.NaN else Ephemeris.magnitude(p).toFloat(); m2[i * 2] = x; m2[i * 2 + 1] = Ephemeris.angularDiameterArcsec(p).toFloat(); m3[i * 2] = x; m3[i * 2 + 1] = p.distanceAU.toFloat(); m4[i * 2] = x; m4[i * 2 + 1] = p.helioDistanceAU.toFloat() }
                mg += m1; dm += m2; dt += m3; hl += m4 }
            M(tr, trAlt, a, b, aps, il, el.sortedBy { it.second }, el.sortedBy { it.second }.map { e -> east[el.indexOf(e)] }, mg, dm, dt, hl, d0)
        }
        val m = data.data
        if (m == null) { out += FW.note(if (data.error != null) "محاسبه انجام نشد." else "در حال محاسبه…", 1); return out }
        // 1) Moon transit + time above the horizon (R0538, R0539)
        val mRows = ArrayList<Pair<String, String>>()
        if (m.transit != null) mRows += "گذر از نصف‌النهار" to "${FT.hm(m.transit)} · ارتفاع ${FT.num(m.transitAlt, 1)}°" else mRows += "گذر از نصف‌النهار" to "امروز گذری ندارد (هر ~۲۴ ساعت و ۵۰ دقیقه یک بار)"
        if (m.upFrom != null && m.upTo != null) { val mins = ((m.upTo - m.upFrom) / 60_000L).toInt()
            mRows += "بالای افق" to "${Pages1207.dateTime(m.upFrom)} تا ${Pages1207.dateTime(m.upTo)}"; mRows += "مدت حضور بالای افق" to "${Fa.d(mins / 60)} ساعت و ${Fa.d(mins % 60)} دقیقه" }
        else if (m.transit != null && m.transitAlt <= 0) mRows += "بالای افق" to "ماه هنگام گذر هم زیر افق است"
        out += FW.card(FW.title("ماه امروز: گذر و مدت حضور", "طلوع و غروب با لبه‌ی بالای قرص و شکست جو"), FW.kv(mRows, rowH = 40f))
        // 2) perigee/apogee table (R0533, R0534)
        out += FW.card(FW.title("حضیض و اوج ماه در شش ماه آینده", "فاصله‌ی مرکز زمین تا مرکز ماه، دقت ۱۰ دقیقه"),
            FW.kv(m.apsides.map { (t, d, per) -> (if (per) "حضیض" else "اوج") to "${Pages1207.dateTime(t)} · ${Fa.d(d.roundToInt())} km" }, rowH = 32f))
        // 3) Moon illumination (R1506)
        val ip = FloatArray(m.illum.size * 2) { if (it % 2 == 0) (it / 2) * 3f / 24f else m.illum[it / 2] * 100f }
        out += FW.card(FW.title("روشنایی ماه در ۳۰ روز آینده", "درصد روشن قرص، هر ۳ ساعت"),
            Custom(180f) { g, w, h -> Chart.draw(g, w, h, 0f, 30f, 0f, 100f, listOf(Chart.Series(0xFFEDE6CF.toInt(), ip)),
                (0..30 step 10).map { it.toFloat() to FT.jShort(today + it).substringBeforeLast(' ').ifEmpty { Fa.d(it) } }, listOf(0f to "۰٪", 50f to "۵۰٪", 100f to "۱۰۰٪")) })
        // 4) greatest elongations (R0557)
        out += FW.card(FW.title("بیشترین کشیدگی عطارد و زهره", "دورترین فاصله‌ی زاویه‌ای از خورشید؛ شرقی = آسمان شامگاه، غربی = آسمان بامداد"),
            FW.kv(m.elong.mapIndexed { i, (b, t, e) -> "${b.fa} (${if (m.east[i]) "شرقی" else "غربی"})" to "${FT.jShort(FT.jdnOf(t))} · ${FT.num(e, 1)}°" }, rowH = 34f))
        // 5) magnitude / diameter / distance (R1503, R1504, R1505)
        val xt = (0..360 step 120).map { it.toFloat() to FT.jShort(today + it).substringBeforeLast(' ').ifEmpty { Fa.d(it) } }
        val leg = Chart.legend(PL.mapIndexed { i, b -> PC[i] to b.fa })
        fun range(l: List<FloatArray>): Pair<Float, Float> { var lo = Float.MAX_VALUE; var hi = -Float.MAX_VALUE; for (a in l) for (i in 1 until a.size step 2) if (!a[i].isNaN()) { lo = min(lo, a[i]); hi = max(hi, a[i]) }; return lo to hi }
        val (mlo, mhi) = range(m.mag)
        out += FW.card(FW.title("قدر ظاهری سیارات در یک سال", "عدد کمتر = درخشان‌تر (محور وارونه)؛ فرمول‌های Meeus فصل ۴۱. عطارد و زهره در کشیدگی کمتر از ۱۰° نشان داده نمی‌شوند (فرمول آن‌جا معتبر نیست و سیاره در نور خورشید دیده نمی‌شود)"),
            Custom(200f) { g, w, h -> Chart.draw(g, w, h, 0f, 363f, -mhi - .3f, -mlo + .3f, PL.indices.map { i -> Chart.Series(PC[i], FloatArray(m.mag[i].size) { k -> if (k % 2 == 0) m.mag[i][k] else -m.mag[i][k] }) }, xt,
                (floor(mlo).toInt()..ceil(mhi).toInt()).filter { it % 2 == 0 }.map { -it.toFloat() to FT.num(it.toDouble(), 0) }) }, leg)
        val (dlo, dhi) = range(m.diam)
        out += FW.card(FW.title("قطر ظاهری سیارات در یک سال", "ثانیه‌ی قوسی (قطر استوایی)"),
            Custom(200f) { g, w, h -> Chart.draw(g, w, h, 0f, 363f, 0f, ceil(dhi / 10f) * 10f, PL.indices.map { i -> Chart.Series(PC[i], m.diam[i]) }, xt,
                (0..(ceil(dhi / 10f) * 10f).toInt() step 10).filter { it % 20 == 0 }.map { it.toFloat() to Fa.d(it) + "″" }) }, Chart.legend(PL.mapIndexed { i, b -> PC[i] to b.fa }))
        val (tlo, thi) = range(m.dist)
        out += FW.card(FW.title("فاصله‌ی سیارات از زمین در یک سال", "واحد نجومی (هر واحد ≈ ۱۴۹٫۶ میلیون کیلومتر)"),
            Custom(200f) { g, w, h -> Chart.draw(g, w, h, 0f, 363f, 0f, ceil(thi), PL.indices.map { i -> Chart.Series(PC[i], m.dist[i]) }, xt,
                (0..ceil(thi).toInt() step 2).map { it.toFloat() to Fa.d(it) }) }, Chart.legend(PL.mapIndexed { i, b -> PC[i] to b.fa }),
            FW.note("کمینه‌ی فاصله نزدیک مقابله (سیارات بیرونی) و مقارنه‌ی داخلی (عطارد و زهره) است. کمترین در این بازه: ${FT.num(tlo.toDouble(), 2)} واحد."))
        // 6) heliocentric (orbital) distance (R1505): log scale so Mercury and Saturn fit one chart
        out += FW.card(FW.title("فاصله‌ی سیارات از خورشید (شعاع مداری) در یک سال", "واحد نجومی، محور لگاریتمی؛ تغییر هر خط = کشیدگی مدار آن سیاره"),
            Custom(200f) { g, w, h -> Chart.draw(g, w, h, 0f, 363f, log10(0.25f), log10(12f), PL.indices.map { i -> Chart.Series(PC[i], FloatArray(m.helio[i].size) { k -> if (k % 2 == 0) m.helio[i][k] else log10(m.helio[i][k]) }) }, xt,
                listOf(0.3f, 0.5f, 1f, 2f, 5f, 10f).map { log10(it) to FT.num(it.toDouble(), if (it < 1f) 1 else 0) }) }, Chart.legend(PL.mapIndexed { i, b -> PC[i] to b.fa }),
            FW.kv(PL.indices.map { i -> val a = m.helio[i]; var lo = Float.MAX_VALUE; var hi = 0f; for (k in 1 until a.size step 2) { lo = min(lo, a[k]); hi = max(hi, a[k]) }
                PL[i].fa to "${FT.num(lo.toDouble(), 3)} تا ${FT.num(hi.toDouble(), 3)} واحد" }, rowH = 32f))
        return out
    }
}
