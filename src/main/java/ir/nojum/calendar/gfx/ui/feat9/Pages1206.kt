package ir.nojum.calendar.gfx.ui.feat9

import ir.nojum.calendar.astro.AMath
import ir.nojum.calendar.astro.Ephemeris
import ir.nojum.calendar.astro.Observer
import ir.nojum.calendar.astro.RiseSet
import ir.nojum.calendar.astro.Season
import ir.nojum.calendar.astro.Seasons
import ir.nojum.calendar.astro.StationType
import ir.nojum.calendar.astro.Transits
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.feat.*
import kotlin.math.*
import ir.nojum.calendar.astro.Body as AB

/**
 * v12.0.6 REQUESTS_MASTER rows (computed charts, no invented data):
 *  «نمودارهای خورشید و ماه» R0710 sun path in four seasons · R0715 sun azimuth · R0712 shadow clock · R0728 Moon altitude tonight ·
 *  R0731 Moon apparent size perigee/apogee · «ماشین‌حساب تلسکوپ» R1454 + R1456 Airy disk · «مقایسه‌ی سیارات» R0746 size scale ·
 *  R0744 orbital speed (Kepler III from the app's periods) · R0749 retrograde loop.
 */
object Pages1206 {
    fun install() {
        Index9.reg(Index9.F("sunmoon-charts", "خورشید و ماه", "مسیر خورشید در چهار فصل، سمت، ساعت سایه، ارتفاع و اندازه‌ی ماه", "sun") { SunMoonCharts.page(it) })
        Index9.reg(Index9.F("telescope-calc", "ماشین‌حساب تلسکوپ", "بزرگ‌نمایی، مردمک خروجی، میدان دید، حد تفکیک، قرص ایری", "eye") { TelescopeCalc.page(it) })
        Index9.reg(Index9.F("planet-compare", "مقایسه‌ی سیارات", "مقیاس اندازه، سرعت مداری، حلقه‌ی حرکت رجعی", "planet") { PlanetCompare.page(it) })
    }
}

/** Line chart with the labels OUTSIDE the plot rectangle (y labels on the right — RTL — and x labels below); legend in its own row. */
object Chart {
    class Series(val color: Int, val pts: FloatArray, val width: Float = 2f)
    fun draw(g: G2, w: Float, h: Float, x0: Float, x1: Float, y0: Float, y1: Float, series: List<Series>, xt: List<Pair<Float, String>>, yt: List<Pair<Float, String>>,
             marks: List<Triple<Float, Float, Int>> = emptyList()) {
        val L = 8f; val R = w - 40f; val T = 8f; val B = h - 24f
        fun px(x: Float) = L + (x - x0) / (x1 - x0) * (R - L)
        fun py(y: Float) = B - (y - y0) / (y1 - y0) * (B - T)
        g.rrect(L, T, R - L, B - T, 6f, C.a(Theme.TEXT, .035f))
        for ((y, s) in yt) { val yy = py(y); if (yy < T - .5f || yy > B + .5f) continue; g.line(L + 2f, yy, R - 2f, yy, .6f, Theme.HAIRLINE); g.textFit(s, R + 34f, yy, 32f, 10f, Theme.TEXT3, 1, 0) }
        // v12.0.8: label width from the real tick spacing (was a fixed 40 dp → long month names overflowed at 1.3× text)
        val xs = xt.map { px(it.first) }.filter { it >= L - .5f && it <= R + .5f }.sorted(); var sp = R - L; for (i in 1 until xs.size) sp = min(sp, xs[i] - xs[i - 1])
        val lw = (sp * .92f).coerceIn(28f, 84f)
        for ((x, s) in xt) { val xx = px(x); if (xx < L - .5f || xx > R + .5f) continue; g.line(xx, T + 2f, xx, B - 2f, .6f, Theme.HAIRLINE)
            val tw = min(g.textWidth(s, 10f, 0), lw); g.textFit(s, xx.coerceIn(tw / 2 + 1f, w - tw / 2 - 1f), B + 12f, lw, 10f, Theme.TEXT3, 0, 0) }   // edge labels stay inside the node
        g.save(); g.clipRect(L, T, R - L, B - T)
        for (sr in series) { var lx = Float.NaN; var ly = 0f; var i = 0
            while (i + 1 < sr.pts.size) { val x = sr.pts[i]; val y = sr.pts[i + 1]; i += 2
                if (x.isNaN() || y.isNaN()) { lx = Float.NaN; continue }
                val a = px(x); val b = py(y); if (!lx.isNaN()) g.line(lx, ly, a, b, sr.width, sr.color); lx = a; ly = b } }
        for ((x, y, c) in marks) g.circle(px(x), py(y), 3.5f, c)
        g.restore()
    }
    // v12.0.8: one column when text is enlarged or a label is long (two columns let long labels run into the other column's swatch)
    fun legend(items: List<Pair<Int, String>>): Node { val nc = if (Theme.fontScale > 1.1f || items.any { it.second.length > 18 }) 1 else 2; val rows = (items.size + nc - 1) / nc
        return Custom(Theme.ts(11f) * 1.6f * rows + 6f) { g, w, h ->
        val rh = (h - 6f) / rows; val cw = w / nc
        for ((i, it) in items.withIndex()) { val col = i % nc; val row = i / nc; val xr = w - col * cw; val y = row * rh + rh / 2
            g.line(xr - 22f, y, xr - 4f, y, 3f, it.first); g.textFit(it.second, xr - 28f, y, cw - 34f, 11f, Theme.TEXT2, 1, 0) } } }
}

object SunMoonCharts : FPage() {
    private val seasons = Async<List<Chart.Series>>()
    private val moonSize = Async<DoubleArray>()
    override fun onOpen(app: NojumApp) { PlaceStore.init(app.s) }
    private fun dayStart(jdn: Int): Long { val g = ir.nojum.calendar.cal.CalMath.jdnToGregorian(jdn); return java.time.LocalDate.of(g[0], g[1], g[2]).atStartOfDay(FT.zone()).toInstant().toEpochMilli() }
    val COLS = intArrayOf(0xFFE5484D.toInt(), 0xFF2EA37A.toInt(), 0xFF4A86E8.toInt(), 0xFFC9A646.toInt())

    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>(); val c = PlaceStore.current; val obs = Observer(c.lat, c.lon, c.elev); val z = FT.zone()
        out += FW.hero("خورشید و ماه", "به افق ${c.name} · همه از محاسبه‌ی نجومی همین برنامه", "sun", 0xFFFFC24A.toInt())
        val today = FT.todayJdn(); val d0 = dayStart(today)
        // ---- sun path in four seasons (altitude vs azimuth)
        seasons.load(c.id, root = { root }) {
            val y = FT.zdt(Feat.now).year
            val days = Seasons.year(y).sortedBy { it.second }.map { FT.jdnOf(it.second, z) } + today
            days.map { jdn -> val s0 = dayStart(jdn); val pts = ArrayList<Float>()
                var t = s0; while (t <= s0 + 86_400_000L) { val hz = RiseSet.horizontal(AB.SUN, t, obs, true)
                    if (hz.altitudeDeg > -0.9) { pts += hz.azimuthDeg.toFloat(); pts += hz.altitudeDeg.toFloat() } else { pts += Float.NaN; pts += Float.NaN }; t += 10 * 60_000L }
                Chart.Series(0, pts.toFloatArray()) }
        }
        val ss = seasons.data
        if (ss == null) out += FW.note("در حال محاسبه…", 1) else {
            val y = FT.zdt(Feat.now).year; val sy = Seasons.year(y).sortedBy { it.second }
            val names = sy.map { (when (it.first) { Season.MARCH_EQUINOX -> "اعتدال بهاری"; Season.JUNE_SOLSTICE -> "انقلاب تابستانی"; Season.SEPTEMBER_EQUINOX -> "اعتدال پاییزی"; else -> "انقلاب زمستانی" }) + " " + FT.jLong(FT.jdnOf(it.second, z)).substringAfter(' ') }
            val colsSeason = sy.map { when (it.first) { Season.MARCH_EQUINOX -> COLS[1]; Season.JUNE_SOLSTICE -> COLS[0]; Season.SEPTEMBER_EQUINOX -> COLS[3]; else -> COLS[2] } }
            val ser = ss.mapIndexed { i, s -> Chart.Series(if (i < 4) colsSeason[i] else Theme.TEXT, s.pts, if (i < 4) 2f else 1.4f) }
            out += FW.card(FW.title("مسیر خورشید در چهار فصل", "ارتفاع (محور عمودی) بر حسب سمت (افقی)، هر ۱۰ دقیقه؛ خط تیره = امروز"),
                Custom(220f) { g, w, h -> Chart.draw(g, w, h, 30f, 330f, 0f, 90f, ser,
                    listOf(90f to "شرق", 180f to "جنوب", 270f to "غرب"), listOf(0f to Fa.d(0) + "°", 30f to Fa.d(30) + "°", 60f to Fa.d(60) + "°", 90f to Fa.d(90) + "°")) },
                Chart.legend(names.mapIndexed { i, n -> colsSeason[i] to n } + (Theme.TEXT to "امروز")))
        }
        // ---- today's azimuth and the shadow clock (1 m vertical gnomon)
        val az = ArrayList<Float>(); var t = d0; val rows = ArrayList<Pair<String, String>>()
        while (t <= d0 + 86_400_000L) { val hz = RiseSet.horizontal(AB.SUN, t, obs, true); val hr = (t - d0) / 3_600_000f
            if (hz.altitudeDeg > -0.9) { az += hr; az += hz.azimuthDeg.toFloat() } else { az += Float.NaN; az += Float.NaN }
            if ((t - d0) % 3_600_000L == 0L && hz.altitudeDeg > 2.0) { val len = 1.0 / tan(Math.toRadians(hz.altitudeDeg)); val dir = (hz.azimuthDeg + 180.0) % 360.0
                rows += FT.hm(t) to "${FT.num(len, 2)} متر · سوی ${FT.num(dir, 0)}° (${dirFa(dir)})" }
            t += 10 * 60_000L }
        out += FW.card(FW.title("سمت خورشید امروز", "درجه از شمال در جهت ساعت؛ محور افقی ساعت"),
            Custom(190f) { g, w, h -> Chart.draw(g, w, h, 0f, 24f, 0f, 360f, listOf(Chart.Series(0xFFFFA43A.toInt(), az.toFloatArray())),
                (0..24 step 4).map { it.toFloat() to Fa.d(it) }, listOf(0f to "ش", 90f to "خ", 180f to "ج", 270f to "غ", 360f to "ش")) })
        if (rows.isNotEmpty()) out += FW.card(FW.title("ساعت سایه", "طول و سوی سایه‌ی یک شاخص قائم یک‌متری، هر ساعت کامل (شکست جو لحاظ شده)"), FW.kv(rows, rowH = 34f))
        // ---- Moon altitude tonight (sunset → sunrise)
        var sset = 0L; var srise = 0L; t = d0 + 12 * 3_600_000L
        var prev = RiseSet.horizontal(AB.SUN, t, obs, true).altitudeDeg
        while (t < d0 + 48 * 3_600_000L) { t += 5 * 60_000L; val a = RiseSet.horizontal(AB.SUN, t, obs, true).altitudeDeg
            if (sset == 0L && prev > -0.833 && a <= -0.833) sset = t; if (sset != 0L && prev < -0.833 && a >= -0.833) { srise = t; break }; prev = a }
        if (sset > 0 && srise > sset) {
            val mp = ArrayList<Float>(); var top = -90.0; var topAt = 0L; t = sset
            while (t <= srise) { val a = RiseSet.horizontal(AB.MOON, t, obs, true).altitudeDeg; mp += (t - sset) / 3_600_000f; mp += a.toFloat(); if (a > top) { top = a; topAt = t }; t += 10 * 60_000L }
            val span = (srise - sset) / 3_600_000f
            out += FW.card(FW.title("ارتفاع ماه در شب امشب", "از غروب ${FT.hm(sset)} تا طلوع ${FT.hm(srise)}؛ زیر صفر یعنی ماه زیر افق است"),
                Custom(190f) { g, w, h -> Chart.draw(g, w, h, 0f, span, -60f, 90f, listOf(Chart.Series(0xFFB8C7FF.toInt(), mp.toFloatArray()), Chart.Series(Theme.TEXT3, floatArrayOf(0f, 0f, span, 0f), 1f)),
                    (0..span.toInt() step 2).map { it.toFloat() to FT.hm(sset + it * 3_600_000L) }, listOf(-60f to "−۶۰°", -30f to "−۳۰°", 0f to "۰°", 30f to "۳۰°", 60f to "۶۰°", 90f to "۹۰°")) },
                FW.note(if (top > 0) "بیشترین ارتفاع ${FT.num(top, 1)}° ساعت ${FT.hm(topAt)}." else "ماه امشب بالای افق نمی‌آید."))
        }
        // ---- Moon apparent size: next perigee / apogee
        moonSize.load(today, root = { root }) {
            fun dist(ms: Long) = Ephemeris.position(AB.MOON, ms, false).distanceKm
            fun refine(ms: Long, minimum: Boolean): Long { var best = ms; var bd = dist(ms); var tt = ms - 36 * 3_600_000L
                while (tt <= ms + 36 * 3_600_000L) { val d = dist(tt); if (if (minimum) d < bd else d > bd) { bd = d; best = tt }; tt += 1_800_000L }; return best }
            val st = Feat.now; val ds = DoubleArray(40) { dist(st + it * 86_400_000L) }
            var per = 0L; var apo = 0L
            for (i in 1 until 39) { if (per == 0L && ds[i] < ds[i - 1] && ds[i] <= ds[i + 1]) per = refine(st + i * 86_400_000L, true); if (apo == 0L && ds[i] > ds[i - 1] && ds[i] >= ds[i + 1]) apo = refine(st + i * 86_400_000L, false) }
            doubleArrayOf(per.toDouble(), dist(per), apo.toDouble(), dist(apo))
        }
        moonSize.data?.let { m -> if (m[0] > 0 && m[2] > 0) {
            fun ang(d: Double) = 2 * Math.toDegrees(asin(AMath.MOON_RADIUS_KM / d)) * 60.0
            val ap = ang(m[1]); val aa = ang(m[3])
            out += FW.card(FW.title("اندازه‌ی ظاهری ماه در حضیض و اوج", "دو قرص به یک مقیاس (قطر زاویه‌ای مرکز زمین)"),
                Custom(130f) { g, w, h -> val k = (h * .38f) / ap.toFloat()
                    val r1 = ap.toFloat() * k; val r2 = aa.toFloat() * k
                    g.circle(w * .72f, h * .46f, r1, 0xFFEDE6CF.toInt()); g.circle(w * .28f, h * .46f, r2, 0xFFEDE6CF.toInt())
                    g.textFit("حضیض", w * .72f, h - 10f, w * .4f, 11.5f, Theme.TEXT2, 0, 1); g.textFit("اوج", w * .28f, h - 10f, w * .4f, 11.5f, Theme.TEXT2, 0, 1) },
                FW.kv(listOf("حضیض بعدی" to "${FT.jLong(FT.jdnOf(m[0].toLong(), z))} ${FT.hm(m[0].toLong())} · ${Fa.d(m[1].roundToInt())} کیلومتر · ${FT.num(ap, 1)}′",
                    "اوج بعدی" to "${FT.jLong(FT.jdnOf(m[2].toLong(), z))} ${FT.hm(m[2].toLong())} · ${Fa.d(m[3].roundToInt())} کیلومتر · ${FT.num(aa, 1)}′",
                    "نسبت قطر" to FT.num(ap / aa, 3) + " برابر"), rowH = 46f),
                FW.note("فاصله از نظریه‌ی ELP-MPP02 همین برنامه (مرکز زمین تا مرکز ماه)، با دقت نیم‌ساعت."))
        } }
        return out
    }
    fun dirFa(d: Double): String = listOf("شمال", "شمال‌شرق", "شرق", "جنوب‌شرق", "جنوب", "جنوب‌غرب", "غرب", "شمال‌غرب")[(((d + 22.5) % 360) / 45).toInt().coerceIn(0, 7)]
}

object TelescopeCalc : FPage() {
    var D = 150f; var F = 1200f; var fe = 25f; var afov = 52f
    /** Bessel J1 by its integral (π⁻¹∫₀^π cos(τ − x sin τ) dτ), 200 steps. */
    fun j1(x: Double): Double { val n = 200; var s = 0.0; for (i in 0..n) { val t = PI * i / n; val f = cos(t - x * sin(t)); s += if (i == 0 || i == n) f / 2 else f }; return s / n }
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += FW.hero("ماشین‌حساب تلسکوپ", "فرمول‌های نورشناسی هندسی و پراش؛ مقدارها را با لغزنده‌ها تنظیم کنید", "eye", 0xFF7C9CFF.toInt())
        fun sl(label: String, v: Float, mn: Float, mx: Float, st: Float, unit: String, set: (Float) -> Unit) = Column(arrayListOf(
            Label("$label: ${Fa.d(v.roundToInt())} $unit", 13f, Theme.TEXT, 0, 1), Slider(v, mn, mx, st, format = { Fa.d(it.roundToInt()) }) { set(it); refresh() }), gap = 4f)
        out += FW.card(sl("دهانه (D)", D, 50f, 400f, 5f, "میلی‌متر") { D = it }, sl("فاصله‌ی کانونی تلسکوپ (F)", F, 300f, 4000f, 50f, "میلی‌متر") { F = it },
            sl("فاصله‌ی کانونی چشمی (f)", fe, 3f, 40f, 1f, "میلی‌متر") { fe = it }, sl("میدان دید ظاهری چشمی", afov, 40f, 110f, 1f, "درجه") { afov = it })
        val M = F / fe; val exit = D / M; val tfov = afov / M; val fr = F / D
        val dawes = 116.0 / D; val rayl = 1.22 * 550e-9 / (D / 1000.0) * 206264.806
        out += FW.card(FW.title("نتیجه"), FW.kv(listOf(
            "بزرگ‌نمایی (F ÷ f)" to FT.num(M.toDouble(), 0) + "×",
            "نسبت کانونی (F ÷ D)" to "f/" + FT.num(fr.toDouble(), 1),
            "مردمک خروجی (D ÷ بزرگ‌نمایی)" to FT.num(exit.toDouble(), 2) + " میلی‌متر" + (if (exit > 7f) " (بیش از مردمک چشم تاریک‌شده، بخشی از نور هدر می‌رود)" else ""),
            "میدان دید واقعی (میدان ظاهری ÷ بزرگ‌نمایی)" to FT.num(tfov.toDouble(), 2) + "° (" + FT.num(tfov * 60.0, 0) + "′)",
            "نورگیری نسبت به چشم (مردمک ۷ میلی‌متر)" to FT.num((D / 7.0).pow(2), 0) + " برابر",
            "بیشترین بزرگ‌نمایی سودمند (≈ ۲ × D)" to FT.num(2.0 * D, 0) + "×",
            "حد تفکیک دیوز (۱۱۶ ÷ D)" to FT.num(dawes, 2) + "″",
            "حد تفکیک ریلی (۱٫۲۲λ/D، λ = ۵۵۰ نانومتر)" to FT.num(rayl, 2) + "″"), rowH = 46f))
        // Airy pattern
        val first = rayl
        val pts = FloatArray(2 * 161); for (i in 0..160) { val th = first * 3.0 * i / 160; val x = 3.8317 * th / first; val I = if (x < 1e-6) 1.0 else (2 * j1(x) / x).pow(2); pts[2 * i] = th.toFloat(); pts[2 * i + 1] = I.toFloat() }
        out += FW.card(FW.title("قرص ایری", "شدت نور تصویر یک ستاره بر حسب فاصله از مرکز: (2J₁(x)/x)²؛ نخستین حلقه‌ی تاریک در ۱٫۲۲λ/D"),
            Custom(190f) { g, w, h -> Chart.draw(g, w, h, 0f, (first * 3).toFloat(), 0f, 1f, listOf(Chart.Series(0xFFFFD25A.toInt(), pts)),
                (0..3).map { (first * it).toFloat() to FT.num(first * it, 1) + "″" }, listOf(0f to "۰", .5f to "۰٫۵", 1f to "۱")) },
            Custom(70f) { g, w, h -> val cx = w / 2; val cy = h / 2; val R = h * .45f
                for (k in 40 downTo 1) { val th = first * 3.0 * k / 40; val x = 3.8317 * th / first; val I = (2 * j1(x) / x).pow(2).toFloat()
                    g.circle(cx, cy, R * k / 40f, C.a(0xFFFFF2C0.toInt(), sqrt(I).coerceIn(0f, 1f))) }
                g.circle(cx, cy, R / 40f, 0xFFFFF2C0.toInt()) },
            FW.note("حلقه‌ها برای دیده‌شدن با ریشه‌ی شدت کشیده شده‌اند؛ در واقعیت حلقه‌ی اول حدود ۱٫۷٪ شدت مرکز است. اثر جو (سیینگ) لحاظ نشده است."))
        return out
    }
}

object PlanetCompare : FPage() {
    private var sel = 0
    private val PL = listOf(AB.MARS, AB.JUPITER, AB.SATURN, AB.MERCURY, AB.VENUS)
    private val loop = Async<Triple<FloatArray, List<Triple<Float, Float, Int>>, Pair<Long, Long>>>()
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += FW.hero("مقایسه‌ی سیارات", "اندازه، سرعت مداری و حرکت رجعی", "planet", 0xFFFFA43A.toInt())
        val ps = ir.nojum.calendar.gfx.data.Body.values().toList()
        val maxR = ps.maxOf { it.radiusKm }
        out += FW.card(FW.title("مقیاس اندازه‌ی سیارات", "شعاع میانگین، همه به یک مقیاس"),
            Custom(150f) { g, w, h -> var x = w - 10f; val k = (h * .42f) / maxR.toFloat()
                val tot = ps.sumOf { 2 * it.radiusKm * k + 8 }.toFloat(); val kk = if (tot > w - 20f) k * (w - 20f) / tot else k
                for (p in ps) { val r = (p.radiusKm * kk).toFloat().coerceAtLeast(1.2f); x -= r; g.circle(x, h * .45f, r, when (p.name) { "MARS" -> 0xFFD9673E.toInt(); "EARTH" -> 0xFF4A86E8.toInt(); "JUPITER" -> 0xFFD8B48A.toInt(); "SATURN" -> 0xFFE6CF8C.toInt(); "URANUS" -> 0xFF9FE3E8.toInt(); "NEPTUNE" -> 0xFF5B7FE0.toInt(); "VENUS" -> 0xFFEAD9A6.toInt(); else -> 0xFFB0A89C.toInt() }); x -= r + 8f } },
            FW.kv(ps.map { p -> p.fa to Fa.d(p.radiusKm.roundToInt()) + " کیلومتر · " + FT.num(p.radiusKm / 6371.0, 2) + " برابر زمین" }, rowH = 32f))
        val v = ps.map { p -> val a = (p.periodDays / 365.256).pow(2.0 / 3.0); p to 2 * PI * a * 1.495978707e8 / (p.periodDays * 86400.0) }
        val vmax = v.maxOf { it.second }.toFloat()
        out += FW.card(FW.title("سرعت میانگین مداری", "از دوره‌ی تناوب و قانون سوم کپلر: a = P^(2/3)، v = 2πa/P"),
            Custom(v.size * 26f) { g, w, h -> for ((i, pv) in v.withIndex()) { val y = i * 26f + 13f; val bw = (w - 160f) * pv.second.toFloat() / vmax
                g.textFit(pv.first.fa, w - 4f, y, 64f, 12.5f, Theme.TEXT, 1, 1); g.rrect(w - 72f - bw, y - 6f, bw, 12f, 6f, C.a(Theme.accent, .7f))
                g.textFit(FT.num(pv.second, 1) + " کیلومتر بر ثانیه", w - 80f - bw, y, 80f, 11f, Theme.TEXT2, 1, 0) } },
            FW.note("شعاع میانگین و دوره‌ی تناوب نجومی: جدول سیارات خود برنامه (gfx/data)؛ سرعت از آن‌ها محاسبه شده و جرم سیاره و خروج از مرکز مدار در آن لحاظ نشده است."))
        out += FW.card(FW.title("حلقه‌ی حرکت رجعی", "مسیر ظاهری روی دایرةالبروج پیرامون رجعت بعدی (طول دایرةالبروجی افقی، عرض عمودی)"),
            SelChips(PL.map { it.fa }, sel) { sel = it; loop.data = null; loop.key = null; refresh() })
        loop.load(sel, root = { root }) {
            val b = PL[sel]; val st = Transits.stations(b, Feat.now, Feat.now + 800L * 86_400_000L)
            val s1 = st.firstOrNull { it.type == StationType.RETROGRADE } ?: st.first(); val s2 = st.firstOrNull { it.epochMs > s1.epochMs && it.type == StationType.DIRECT } ?: s1
            val pad = (s2.epochMs - s1.epochMs).coerceAtLeast(20L * 86_400_000L)
            val pts = ArrayList<Float>(); var t = s1.epochMs - pad; var l0 = Double.NaN
            while (t <= s2.epochMs + pad) { val p = Ephemeris.position(b, t, false); var l = p.lonDeg; if (!l0.isNaN()) { while (l - l0 > 180) l -= 360; while (l - l0 < -180) l += 360 }; l0 = l
                pts += (-l).toFloat(); pts += p.latDeg.toFloat(); t += 86_400_000L }
            val m1 = Ephemeris.position(b, s1.epochMs, false); val m2 = Ephemeris.position(b, s2.epochMs, false)
            fun near(l: Double): Float { var x = l; while (x - (-pts[0]) > 180) x -= 360; while (x - (-pts[0]) < -180) x += 360; return (-x).toFloat() }
            Triple(pts.toFloatArray(), listOf(Triple(near(m1.lonDeg), m1.latDeg.toFloat(), 0xFFE5484D.toInt()), Triple(near(m2.lonDeg), m2.latDeg.toFloat(), 0xFF2EA37A.toInt())), s1.epochMs to s2.epochMs)
        }
        loop.data?.let { (pts, marks, ss) ->
            var xmin = Float.MAX_VALUE; var xmax = -Float.MAX_VALUE; var ymin = Float.MAX_VALUE; var ymax = -Float.MAX_VALUE
            var i = 0; while (i < pts.size) { xmin = min(xmin, pts[i]); xmax = max(xmax, pts[i]); ymin = min(ymin, pts[i + 1]); ymax = max(ymax, pts[i + 1]); i += 2 }
            val yp = max(.2f, (ymax - ymin) * .25f); val xp = (xmax - xmin) * .06f
            val z = FT.zone(); val zod = ir.nojum.calendar.gfx.ui.WClock12.SIGNS
            out += FW.card(Custom(200f) { g, w, h -> Chart.draw(g, w, h, xmin - xp, xmax + xp, ymin - yp, ymax + yp, listOf(Chart.Series(0xFFFFA43A.toInt(), pts)),
                    (0..4).map { k -> val x = xmin + (xmax - xmin) * k / 4; val lon = ((-x) % 360 + 360) % 360; x to Fa.d(lon.toInt() % 30) + "° " + zod[(lon / 30).toInt() % 12] },
                    listOf(ymin to FT.num(ymin.toDouble(), 1) + "°", ymax to FT.num(ymax.toDouble(), 1) + "°"), marks) },
                Chart.legend(listOf(0xFFE5484D.toInt() to "ایستایی رجعی " + FT.jLong(FT.jdnOf(ss.first, z)).substringAfter(' '), 0xFF2EA37A.toInt() to "ایستایی مستقیم " + FT.jLong(FT.jdnOf(ss.second, z)).substringAfter(' '))),
                FW.note("مکان ظاهری زمین‌مرکز (VSOP87 همین برنامه)، روزانه. شرق در سمت چپ است، همان‌گونه که رو به جنوب در آسمان دیده می‌شود."))
        } ?: run { out += FW.note("در حال محاسبه…", 1) }
        return out
    }
}
