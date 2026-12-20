package ir.nojum.calendar.gfx.ui.feat9

import ir.nojum.calendar.astro.*
import ir.nojum.calendar.cal.Jalali
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.feat.*
import kotlin.math.*
import ir.nojum.calendar.astro.Body as AB

/**
 * v12.0.9 REQUESTS_MASTER rows, all computed by [Calc1209] (validation docs/astro_val_1209.md):
 *  «اختفا و اجتماع ماه» R0196 · R0550 · R0574 — «گذر عطارد و زهره» R0554 · R0555 — «سرعت و مقابله‌ی سیارات» R0750 · R0748 —
 *  «مقایسه‌ی دو سال» R0582 — «ارتفاع اجرام در شب» R1502.
 */
object Pages1209 {
    fun install() {
        ShareStudio.install()
        Index9.reg(Index9.F("moon-occult", "اختفا و اجتماع ماه", "پوشاندن ستاره و سیاره، اجتماع با ستارگان درخشان، بیشترین ارتفاع ماه", "moon") { MoonOccultPage.page(it) })
        Index9.reg(Index9.F("transits-mv", "گذر عطارد و زهره", "عبور از روی قرص خورشید، ۱۹۹۹ تا ۲۱۲۵", "sun") { TransitPage.page(it) })
        Index9.reg(Index9.F("planet-motion", "سرعت و مقابله", "سرعت زاویه‌ای سیارات و مقابله با خورشید", "planet") { PlanetMotionPage.page(it) })
        Index9.reg(Index9.F("year-compare", "مقایسه‌ی دو سال", "تحویل سال، طول فصل‌ها، ماه‌های قمری", "calendar") { YearComparePage.page(it) })
        Index9.reg(Index9.F("night-altaz", "اجرام در شب", "ارتفاع و سمت ماه، سیارات و ستارگان از غروب تا طلوع", "star") { NightAltAzPage.page(it) })
    }
    val DIRS = listOf("شمال", "شمال‌شرق", "شرق", "جنوب‌شرق", "جنوب", "جنوب‌غرب", "غرب", "شمال‌غرب")
    fun dir(az: Double) = DIRS[((AMath.norm360(az) + 22.5) / 45.0).toInt() % 8]
    fun dt(ms: Long) = Pages1207.dateTime(ms)
    fun dur(ms: Long): String { val m = (ms / 60_000L).toInt(); return if (m >= 60) "${Fa.d(m / 60)} ساعت و ${Fa.d(m % 60)} دقیقه" else "${Fa.d(m)} دقیقه" }
    const val SRC = "محاسبه با موتور همین برنامه (VSOP87 و ELP-MPP02)؛ سنجیده با astronomy-engine و جدول‌های NASA"
}

object MoonOccultPage : FPage() {
    class D(val occ: List<Calc1209.Occ>, val conj: List<Calc1209.Conj>, val lmax: List<Calc1209.LunMax>)
    private val data = Async<D>()
    override fun onOpen(app: NojumApp) { PlaceStore.init(app.s) }
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>(); val c = PlaceStore.current; val obs = Observer(c.lat, c.lon, c.elev)
        out += FW.hero("اختفا و اجتماع ماه", "به افق ${c.name} · همه از محاسبه‌ی همین برنامه", "moon", 0xFFC9D4FF.toInt())
        val d0 = Pages1207.localMs(FT.todayJdn(), 0)
        data.load("${FT.todayJdn()}|${c.id}", root = { root }) {
            D(Calc1209.occultations(d0, d0 + 730L * Calc1209.DAY, obs), Calc1209.conjunctions(d0, d0 + 365L * Calc1209.DAY), Calc1209.moonMaxPerLunation(d0, 12, obs))
        }
        val d = data.data
        if (d == null) { out += FW.note(if (data.error != null) "محاسبه انجام نشد." else "در حال محاسبه‌ی دو سال…", 1); return out }
        // R0196
        val rows = d.occ.map { o ->
            val vis = when { o.moonAltD <= 0 && o.moonAltR <= 0 -> "ماه زیر افق؛ دیده نمی‌شود"
                o.sunAltD > -6 && o.sunAltR > -6 -> "در روز یا گرگ‌ومیش؛ با تلسکوپ"
                else -> "ماه بالای افق" + (if (o.moonAltD <= 0 || o.moonAltR <= 0) " در بخشی از آن" else "") }
            "${o.name} · ${FT.jShort(FT.jdnOf(o.disappear))}" to "پنهان ${FT.hms(o.disappear)} · پیدا ${FT.hms(o.reappear)} · $vis" }
        out += FW.card(FW.title("اختفا: پوشیده شدن ستاره یا سیاره پشت ماه", "دو سال آینده برای ${c.name}؛ ستارگان درخشان منطقه‌البروج و سیارات عطارد تا نپتون"),
            if (rows.isEmpty()) FW.note("در دو سال آینده هیچ اختفای ستاره‌ی درخشان یا سیاره‌ای از این مکان رخ نمی‌دهد.", 1) else FW.kv(rows, rowH = 44f),
            FW.note("زمان پنهان و پیدا شدن مرکز ستاره (یا مرکز سیاره) پشت لبه‌ی ماه، از دید همین مکان (توپوسنتریک). ناهمواری لبه‌ی ماه چند ثانیه اثر دارد و در نظر گرفته نشده."))
        // R0550
        val cj = d.conj.take(24).map { k -> "${Calc1209.starLabel(k.star)}" to "${Pages1209.dt(k.ms)} · ماه ${FT.num(k.sepDeg, 1)}° ${if (k.moonNorth) "شمال" else "جنوب"} ستاره" }
        out += FW.card(FW.title("اجتماع ماه و ستارگان درخشان", "لحظه‌ی هم‌طولی ماه و ستاره (مرکز زمین) در یک سال آینده"), FW.kv(cj, rowH = 40f),
            FW.note("ستارگان: ${Calc1209.zodiacStars().joinToString("، ") { Calc1209.starLabel(it) }} (قدر ۱٫۶ و درخشان‌تر، نزدیک دایره‌البروج). فاصله‌ی زاویه‌ای مرکز ماه تا ستاره در همان لحظه."))
        // R0574
        if (d.lmax.isNotEmpty()) {
            val pts = FloatArray(d.lmax.size * 2) { if (it % 2 == 0) (it / 2).toFloat() else d.lmax[it / 2].altDeg.toFloat() }
            val lo = floor(d.lmax.minOf { it.altDeg } / 5) * 5 - 5; val hi = min(90.0, ceil(d.lmax.maxOf { it.altDeg } / 5) * 5 + 5)
            out += FW.card(FW.title("بیشترین ارتفاع ماه در هر ماه قمری", "بلندترین گذر ماه از نصف‌النهار میان دو ماه نو"),
                Custom(170f) { g, w, h -> Chart.draw(g, w, h, 0f, (d.lmax.size - 1).toFloat(), lo.toFloat(), hi.toFloat(), listOf(Chart.Series(0xFFEDE6CF.toInt(), pts)),
                    listOf(0f to FT.jShort(FT.jdnOf(d.lmax[0].ms)).substringBeforeLast(' '), (d.lmax.size - 1).toFloat() to FT.jShort(FT.jdnOf(d.lmax.last().ms)).substringBeforeLast(' ')),
                    (lo.toInt()..hi.toInt() step 10).map { it.toFloat() to Fa.d(it) + "°" }, d.lmax.indices.map { Triple(it.toFloat(), d.lmax[it].altDeg.toFloat(), Theme.accent) }) },
                FW.kv(d.lmax.map { l -> "از ماه نو ${FT.jShort(FT.jdnOf(l.newMoon))}" to "${Pages1209.dt(l.ms)} · ${FT.num(l.altDeg, 1)}°" }, rowH = 36f),
                FW.note("ارتفاع هندسی مرکز ماه (بدون شکست جو) از دید ${c.name}. بیشینه وقتی است که میل ماه بیشترین مقدار شمالی را دارد."))
        }
        out += FW.attribution(Pages1209.SRC)
        return out
    }
}

object TransitPage : FPage() {
    class T(val list: List<Calc1209.Transit>, val vis: List<String>, val track: List<FloatArray>)
    private val data = Async<T>()
    override fun onOpen(app: NojumApp) { PlaceStore.init(app.s) }
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>(); val c = PlaceStore.current; val obs = Observer(c.lat, c.lon, c.elev)
        out += FW.hero("گذر عطارد و زهره", "عبور سیاره از روی قرص خورشید · ۱۹۹۹ تا ۲۱۲۵", "sun", 0xFFFFB13A.toInt())
        data.load("${c.id}", root = { root }) {
            val l = (Calc1209.transits(AB.MERCURY, 1999, 2125) + Calc1209.transits(AB.VENUS, 1999, 2125)).sortedBy { it.max }
            fun up(t: Long) = RiseSet.horizontal(AB.SUN, t, obs, true).altitudeDeg > -0.83
            val vis = l.map { t -> val n = listOf(t.c1, t.max, t.c4).count { up(it) } + (0 until 8).count { up(t.c1 + (t.c4 - t.c1) * it / 8) }
                when { n == 11 -> "سراسر گذر دیده می‌شود"; n == 0 -> "خورشید زیر افق؛ دیده نمی‌شود"; else -> "بخشی دیده می‌شود" } }
            // planet track relative to the Sun's centre (arcsec; x = −Δα·cosδ so east is left, y = Δδ) at 9 instants c1..c4
            val tr = l.map { t -> FloatArray(18) { k -> val ms = t.c1 + (t.c4 - t.c1) * (k / 2) / 8; val s = Ephemeris.position(AB.SUN, ms, false); val p = Ephemeris.position(t.body, ms, false)
                if (k % 2 == 0) (-AMath.norm180(p.raDeg - s.raDeg) * cos(Math.toRadians(s.decDeg)) * 3600).toFloat() else ((p.decDeg - s.decDeg) * 3600).toFloat() } }
            T(l, vis, tr)
        }
        val d = data.data
        if (d == null) { out += FW.note(if (data.error != null) "محاسبه انجام نشد." else "در حال محاسبه‌ی ۱۲۷ سال…", 1); return out }
        val now = Feat.now; val ni = d.list.indexOfFirst { it.c4 > now }
        if (ni >= 0) { val t = d.list[ni]; val pts = d.track[ni]
            out += FW.card(FW.title("گذر بعدی: ${t.body.fa}", "${Pages1209.dt(t.max)} · ${Fa.d(((t.max - now) / Calc1209.DAY).toInt())} روز دیگر"),
                Custom(240f) { g, w, h -> val R = min(w, h - 28f) / 2 - 6f; val cx = w / 2; val cy = h / 2 + 12f; val k = R / t.sunSdArcsec.toFloat()
                    g.circle(cx, cy, R, 0xFFFFB13A.toInt()); g.strokeCircle(cx, cy, R, 1.5f, 0xFFFFD27A.toInt())
                    for (i in 0 until 8) g.line(cx + pts[i * 2] * k, cy - pts[i * 2 + 1] * k, cx + pts[i * 2 + 2] * k, cy - pts[i * 2 + 3] * k, 1.5f, 0xAA222222.toInt())
                    val pr = max(2f, t.planetSdArcsec.toFloat() * k); for (i in listOf(0, 4, 8)) g.circle(cx + pts[i * 2] * k, cy - pts[i * 2 + 1] * k, pr, 0xFF111111.toInt())
                    g.text("شرق", 6f, 10f, 11f, Theme.TEXT3, -1); g.text("غرب", w - 6f, 10f, 11f, Theme.TEXT3, 1) },
                FW.kv(listOfNotNull("تماس اول (ورود)" to Pages1209.dt(t.c1), t.c2?.let { "تماس دوم" to Pages1209.dt(it) }, "بیشینه" to Pages1209.dt(t.max),
                    t.c3?.let { "تماس سوم" to Pages1209.dt(it) }, "تماس چهارم (خروج)" to Pages1209.dt(t.c4), "مدت" to Pages1209.dur(t.c4 - t.c1),
                    "کمترین فاصله از مرکز خورشید" to "${FT.num(t.minSepArcsec, 0)} ثانیه‌ی قوسی؛ شعاع خورشید ${FT.num(t.sunSdArcsec, 0)}", "از ${c.name}" to d.vis[ni]), rowH = 36f),
                FW.note("شکل: قرص خورشید با شمال بالا و شرق چپ؛ مسیر سیاره از تماس اول تا چهارم. هرگز بدون فیلتر خورشیدی استاندارد به خورشید نگاه نکنید."))
        }
        val rows = d.list.mapIndexed { i, t -> "${t.body.fa} · ${FT.jShort(FT.jdnOf(t.max))}" to "بیشینه ${FT.hm(t.max)} · ${Pages1209.dur(t.c4 - t.c1)} · ${d.vis[i]}" }
        out += FW.card(FW.title("همه‌ی گذرها ۱۹۹۹ تا ۲۱۲۵", "${Fa.d(d.list.count { it.body == AB.MERCURY })} گذر عطارد و ${Fa.d(d.list.count { it.body == AB.VENUS })} گذر زهره؛ زمان‌ها به وقت ${c.name}"), FW.kv(rows, rowH = 40f),
            FW.note("تماس‌ها از مرکز زمین (ژئوسنتریک) حساب شده‌اند، مانند جدول‌های NASA؛ از هر مکان تا چند دقیقه فرق دارند. لحظه‌ی بیشینه برای همه‌ی گذرهای فهرست NASA در همان دقیقه است."))
        out += FW.attribution(Pages1209.SRC)
        return out
    }
}

object PlanetMotionPage : FPage() {
    class M(val sp: List<FloatArray>, val today: List<Pair<AB, Double>>, val opp: List<Calc1209.Opp>)
    private val data = Async<M>(); private var sel = 0
    val PL = listOf(AB.MERCURY, AB.VENUS, AB.MARS, AB.JUPITER, AB.SATURN)
    val PC = intArrayOf(0xFFB0B0B0.toInt(), 0xFFE8C46A.toInt(), 0xFFE5484D.toInt(), 0xFFC9A07A.toInt(), 0xFF4A86E8.toInt())
    val OP = listOf(AB.MARS, AB.JUPITER, AB.SATURN, AB.URANUS, AB.NEPTUNE)
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += FW.hero("سرعت و مقابله", "سرعت ظاهری سیارات در آسمان و مقابله‌های پیش رو", "planet", 0xFFB8C7FF.toInt())
        val d0 = Pages1207.localMs(FT.todayJdn(), 12)
        data.load("${FT.todayJdn()}", root = { root }) {
            M(PL.map { Calc1209.speeds(it, d0, 122, 3) }, (listOf(AB.SUN, AB.MOON) + PL + listOf(AB.URANUS, AB.NEPTUNE)).map { it to Ephemeris.position(it, d0, true).lonSpeedDegPerDay },
                OP.mapNotNull { Calc1209.nextOpposition(it, d0) })
        }
        val m = data.data
        if (m == null) { out += FW.note(if (data.error != null) "محاسبه انجام نشد." else "در حال محاسبه…", 1); return out }
        // R0750
        var lo = 0f; var hi = 0f; for (a in m.sp) for (i in 1 until a.size step 2) { lo = min(lo, a[i]); hi = max(hi, a[i]) }
        val ylo = floor(lo * 2) / 2; val yhi = ceil(hi * 2) / 2
        val xt = (0..360 step 120).map { it.toFloat() to FT.jShort(FT.todayJdn() + it).substringBeforeLast(' ') }
        out += FW.card(FW.title("سرعت زاویه‌ای سیارات در یک سال", "درجه در روز روی دایره‌البروج (از دید زمین)؛ زیر صفر = رجعت"),
            Custom(210f) { g, w, h -> Chart.draw(g, w, h, 0f, 363f, ylo, yhi, PL.indices.map { Chart.Series(PC[it], m.sp[it]) } + Chart.Series(0x55FFFFFF, floatArrayOf(0f, 0f, 363f, 0f), 1f), xt,
                (((ylo * 2).toInt())..((yhi * 2).toInt())).map { it / 2f }.filter { (it * 2).toInt() % 2 == 0 }.map { it to FT.num(it.toDouble(), 0) }) },
            Chart.legend(PL.mapIndexed { i, b -> PC[i] to b.fa }),
            FW.kv(m.today.map { (b, v) -> b.fa to "${FT.num(v, if (b == AB.MOON) 2 else 3)}° در روز${if (v < 0) " · رجعی" else ""}" }, rowH = 32f),
            FW.note("سرعت ماه (حدود ۱۲ تا ۱۵ درجه در روز) و خورشید (۰٫۹۵ تا ۱٫۰۲) در جدول آمده و برای خوانایی در نمودار نیست."))
        // R0748
        if (m.opp.isNotEmpty()) {
            if (sel >= m.opp.size) sel = 0; val o = m.opp[sel]
            out += FW.card(FW.title("مقابله با خورشید", "سیاره درست روبه‌روی خورشید: تمام شب در آسمان، نزدیک‌ترین و درخشان‌ترین"),
                SelChips(m.opp.map { it.body.fa }, sel) { sel = it; refresh() },
                Custom(250f) { g, w, h -> val cx = w / 2; val cy = h / 2; val R = min(w, h) / 2 - 22f; val k = R / o.helioRP.toFloat()
                    val re = max(14f, o.helioRE.toFloat() * k)
                    g.strokeCircle(cx, cy, R, 1f, Theme.HAIRLINE); g.strokeCircle(cx, cy, re, 1f, Theme.HAIRLINE); g.circle(cx, cy, 7f, 0xFFFFB13A.toInt())
                    val ae = Math.toRadians(o.helioLonE); val ap = Math.toRadians(o.helioLonP)
                    val ex = cx + re * cos(ae).toFloat(); val ey = cy - re * sin(ae).toFloat(); val px = cx + R * cos(ap).toFloat(); val py = cy - R * sin(ap).toFloat()
                    g.line(cx, cy, px, py, 1f, 0x88FFFFFF.toInt()); g.circle(ex, ey, 5f, 0xFF4A9BFF.toInt()); g.circle(px, py, 6f, PC.getOrElse(PL.indexOf(o.body)) { 0xFF7FD3E0.toInt() })
                    g.text("زمین", ex, ey + 16f, 11f, Theme.TEXT2, 0); g.text(o.body.fa, px, py + (if (py > cy) -16f else 16f), 12f, Theme.TEXT, 0, 2) },
                FW.kv(listOf("لحظه‌ی مقابله" to Pages1209.dt(o.ms), "فاصله از زمین" to "${FT.num(o.distAU, 3)} واحد نجومی (${Fa.d((o.distAU * AMath.AU_KM / 1e6).roundToInt())} میلیون کیلومتر)",
                    "قدر ظاهری" to FT.num(o.mag, 1), "صورت فلکی" to o.constellation), rowH = 36f),
                FW.kv(m.opp.map { it.body.fa to Pages1209.dt(it.ms) }, rowH = 32f),
                FW.note("نما از بالای قطب شمال دایره‌البروج، خورشید در مرکز؛ مدار سیاره به اندازه‌ی واقعی و مدار زمین به همان مقیاس (کمینه ۱۴ نقطه برای دیده شدن). مقابله = لحظه‌ی اختلاف ۱۸۰° طول ظاهری سیاره و خورشید."))
        }
        out += FW.attribution(Pages1209.SRC)
        return out
    }
}

object YearComparePage : FPage() {
    private var ya = 0; private var yb = 0
    private val cache = HashMap<Int, Calc1209.YearCmp>()
    private fun get(y: Int) = cache.getOrPut(y) { Calc1209.yearCmp(y, if (Jalali.isLeap(y)) 366 else 365) }
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        if (ya == 0) { ya = Jalali.fromJdn(FT.todayJdn()).year; yb = ya + 1 }
        ya = ya.coerceIn(1300, 1500); yb = yb.coerceIn(1300, 1500)
        out += FW.hero("مقایسه‌ی دو سال", "لحظه‌ی تحویل، طول فصل‌ها و ماه‌های قمری · به وقت ${PlaceStore.current.name}", "calendar", 0xFF7FD3E0.toInt())
        out += FW.card(FW.title("سال‌ها", "بازه‌ی ۱۳۰۰ تا ۱۵۰۰"),
            FW.stepper("سال ${Fa.d(ya)}", null, { ya--; refresh() }, { ya++; refresh() }), FW.stepper("سال ${Fa.d(yb)}", null, { yb--; refresh() }, { yb++; refresh() }))
        val a = get(ya); val b = get(yb)
        val sn = listOf("بهار", "تابستان", "پاییز", "زمستان")
        fun len(ms: Long): String { val h = (ms / 3_600_000L).toInt(); return "${Fa.d(h / 24)} روز و ${Fa.d(h % 24)} ساعت" }
        fun card(y: Calc1209.YearCmp) = FW.card(FW.title("سال ${Fa.d(y.jy)}", if (y.calDays == 366) "کبیسه · ۳۶۶ روز" else "۳۶۵ روز"),
            FW.kv(listOf("تحویل سال" to "${FT.jShort(FT.jdnOf(y.tahvil))} · ${FT.hms(y.tahvil)}") + sn.indices.map { i -> "طول ${sn[i]}" to len(y.seasons[i + 1] - y.seasons[i]) } +
                listOf("سال خورشیدی (تا تحویل بعد)" to "${FT.num(y.tropicalDays, 4)} روز", "ماه نو" to Fa.d(y.newMoons), "ماه کامل" to "${Fa.d(y.fullMoons)}${if (y.bigFull > 0) " · ${Fa.d(y.bigFull)} ابرماه" else ""}"), rowH = 34f))
        out += card(a); out += card(b)
        val dt = b.tahvil - a.tahvil; val shift = ((dt % Calc1209.DAY) + Calc1209.DAY) % Calc1209.DAY
        out += FW.card(FW.title("تفاوت", "سال ${Fa.d(yb)} نسبت به ${Fa.d(ya)}"),
            FW.kv(listOf("فاصله‌ی دو تحویل" to "${FT.num(dt / 86_400_000.0, 3)} روز", "جابه‌جایی ساعت تحویل" to "${Pages1209.dur(shift)} دیرتر در شبانه‌روز") +
                sn.indices.map { i -> val x = ((b.seasons[i + 1] - b.seasons[i]) - (a.seasons[i + 1] - a.seasons[i])) / 60_000L; "اختلاف طول ${sn[i]}" to "${if (x < 0) "−" else "+"}${Fa.d(abs(x).toInt())} دقیقه" }, rowH = 34f),
            FW.note("هر سال تحویل حدود ۵ ساعت و ۴۹ دقیقه دیرتر از سال قبل است و در سال کبیسه یک روز عقب می‌آید. تابستان بلندترین فصل است چون زمین در تیر از خورشید دورتر است و کندتر می‌رود."))
        out += FW.attribution("آغاز فصل‌ها: طول ظاهری خورشید ۰°، ۹۰°، ۱۸۰°، ۲۷۰° (Seasons.kt)؛ با astronomy-engine حداکثر ۲۹ ثانیه اختلاف. ابرماه: ماه کامل نزدیک‌تر از ۳۶۰٬۰۰۰ کیلومتر.")
        return out
    }
}

object NightAltAzPage : FPage() {
    class N(val start: Long, val end: Long, val tr: List<Calc1209.NightTrack>)
    private val data = Async<N>()
    override fun onOpen(app: NojumApp) { PlaceStore.init(app.s) }
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>(); val c = PlaceStore.current; val obs = Observer(c.lat, c.lon, c.elev); val z = FT.zone()
        out += FW.hero("اجرام در شب", "ارتفاع و سمت از غروب تا طلوع · ${c.name}", "star", 0xFF9DB4FF.toInt())
        val today = FT.todayJdn()
        data.load("$today|${c.id}", root = { root }) {
            val g = ir.nojum.calendar.cal.CalMath.jdnToGregorian(today); val ld = java.time.LocalDate.of(g[0], g[1], g[2])
            val s = RiseSet.of(AB.SUN, ld, z, obs).set ?: Pages1207.localMs(today, 18); val r = RiseSet.of(AB.SUN, ld.plusDays(1), z, obs).rise ?: Pages1207.localMs(today + 1, 6)
            val stars = listOf(32349 to 0xFFCFE3FF.toInt(), 69673 to 0xFFFFC38A.toInt(), 91262 to 0xFFDDE7FF.toInt(), 24608 to 0xFFFFF2B0.toInt()).mapNotNull { (h, col) -> StarCatalog.byHip(h)?.let { it to col } }
            N(s, r, Calc1209.night(s, r, obs, stars, 10))
        }
        val d = data.data
        if (d == null) { out += FW.note(if (data.error != null) "محاسبه انجام نشد." else "در حال محاسبه…", 1); return out }
        val hrs = (d.end - d.start) / 3_600_000f
        val first = ((d.start / 3_600_000L) + 1) * 3_600_000L
        val xt = (0..14).map { first + it * 3 * 3_600_000L }.filter { it < d.end }.map { ((it - d.start) / 3_600_000f) to FT.hm(it) }
        val vis = d.tr.filter { it.maxAlt > 0 }
        out += FW.card(FW.title("ارتفاع اجرام امشب", "از غروب ${FT.hm(d.start)} تا طلوع ${FT.hm(d.end)}؛ فقط بالای افق (با شکست جو)"),
            Custom(220f) { g, w, h -> Chart.draw(g, w, h, 0f, hrs, 0f, 90f, vis.map { t -> Chart.Series(t.color, FloatArray(t.alt.size) { k -> if (k % 2 == 0) t.alt[k] else if (t.alt[k] < 0f) Float.NaN else t.alt[k] }) }, xt,
                listOf(0f to "۰°", 30f to "۳۰°", 60f to "۶۰°", 90f to "۹۰°")) },
            Chart.legend(vis.map { it.color to it.name }))
        out += FW.card(FW.title("بیشترین ارتفاع و سمت", "سمت از شمال به سوی شرق"),
            FW.kv(d.tr.map { t -> t.name to if (t.maxAlt <= 0) "امشب بالای افق نمی‌آید" else "${FT.num(t.maxAlt, 0)}° · ساعت ${FT.hm(t.maxMs)} · ${Pages1209.dir(t.azAtMax)} (${FT.num(t.azAtMax, 0)}°)" }, rowH = 36f),
            FW.note("عطارد و زهره نزدیک خورشیدند و بیشتر در سرِ شب یا پیش از طلوع دیده می‌شوند؛ ارتفاع کمتر از ۱۰° معمولاً پشت غبار افق است."))
        out += FW.attribution(Pages1209.SRC)
        return out
    }
}
