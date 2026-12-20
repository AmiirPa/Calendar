package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.astro.*
import ir.nojum.calendar.cal.Jalali
import ir.nojum.calendar.core.Res
import ir.nojum.calendar.gfx.ui.*
import java.time.Instant
import kotlin.math.*

private fun sgn(lon: Double) = (((lon % 360) + 360) % 360 / 30).toInt()
private fun sname(lon: Double) = Zodiac.SIGNS_FA[sgn(lon)]
private fun sep(a: Double, b: Double): Double { val d = abs(((a - b) % 360 + 540) % 360 - 180); return d }

/** Moon position cached for 20 s: draw code must not run the lunar theory on every frame (v8 lag fix). */
object MoonNow {
    @Volatile private var p: BodyPosition? = null; @Volatile private var at = 0L
    @Volatile private var mi: MoonInfo? = null; @Volatile private var miAt = 0L
    fun pos(): BodyPosition { val n = Feat.now; p?.let { if (n - at < 20_000L) return it }; return Ephemeris.position(Body.MOON, n).also { p = it; at = n } }
    fun info(): MoonInfo { val n = Feat.now; mi?.let { if (n - miAt < 60_000L) return it }; return Lunar.info(n).also { mi = it; miAt = n } }
}

/** Per-year Moon-in-Scorpio results (v8): stepping back to a year already computed is instant. */
object YearCache {
    val sign = java.util.concurrent.ConcurrentHashMap<Int, List<TimeInterval>>()
    val cons = java.util.concurrent.ConcurrentHashMap<Int, List<TimeInterval>>()
}

/** Extra cards for the Moon-in-Scorpio page: live gauge, any-year search, both modes compared, traditional guidance. */
object ScorpioExtra {
    private var year = 0
    private val ya = Async<Pair<List<TimeInterval>, List<TimeInterval>>>()
    fun cards(page: FPage): List<Node> {
        val out = ArrayList<Node>()
        out += GlassCard(Custom(150f) { g, w, h ->
            val p = MoonNow.pos(); val lon = ((p.lonDeg % 360) + 360) % 360
            g.text("ماه اکنون: ${sname(lon)} ${FT.deg(lon % 30)} · سرعت ${FT.num(p.lonSpeedDegPerDay / 24, 2)}° در ساعت", w - 6f, 14f, 12.5f, Theme.TEXT, 1, 1)
            val x0 = 10f; val x1 = w - 10f; val y = 70f
            // 0..360 ecliptic strip, RTL: 0° at right
            fun X(d: Double) = (x1 - (x1 - x0) * d / 360.0).toFloat()
            g.rrect(x0, y - 6f, x1 - x0, 12f, 6f, 0x16FFFFFF)
            g.rrect(X(240.0), y - 6f, X(210.0) - X(240.0), 12f, 4f, C.a(Theme.RED, .85f))
            for (i in 0..12) { val xx = X(i * 30.0); g.line(xx, y - 10f, xx, y + 10f, .7f, 0x33FFFFFF); if (i < 12) g.text(Zodiac.SYMBOLS[i], X(i * 30.0 + 15), y + 24f, 12f, if (i == 7) Theme.RED else Theme.TEXT3, 0, 0) }
            g.circle(X(lon), y, 7f, -1); g.radial(X(lon), y, 18f, intArrayOf(0x88FFFFFF.toInt(), 0x00FFFFFF))
            val toIn = ((210 - lon) % 360 + 360) % 360; val hrs = toIn / (p.lonSpeedDegPerDay / 24)
            g.text(if (lon in 210.0..240.0) "در عقرب · ${FT.num(240 - lon, 1)}° تا خروج (≈ ${FT.num((240 - lon) / (p.lonSpeedDegPerDay / 24), 1)} ساعت)" else "${FT.num(toIn, 1)}° تا ورود به عقرب (≈ ${FT.num(hrs, 0)} ساعت)", w / 2, 122f, 13f, if (lon in 210.0..240.0) Theme.RED else Theme.GREEN, 0, 1)
            Ui.ambient()
        }, pad = 12f)
        if (year == 0) year = Jalali.fromJdn(FT.todayJdn()).year
        // v8: sign and constellation computed separately (sign shows first), cached per year, errors shown; any year works.
        val yr = year
        YearCache.sign[yr] ?: ya.load("s$yr", root = { page.root }) {
            val a = FT.midnight(Jalali.toJdn(yr, 1, 1)); val b = FT.midnight(Jalali.toJdn(yr + 1, 1, 1))
            val sg = MoonInScorpio.intervals(a, b, ScorpioMode.SIGN); YearCache.sign[yr] = sg
            Feat.bg("scorpio-c") { try { YearCache.cons[yr] = MoonInScorpio.intervals(a, b, ScorpioMode.CONSTELLATION) } catch (_: Throwable) { YearCache.cons[yr] = emptyList() }; page.root?.invalidateAsync() }
            sg to emptyList()
        }
        val z = FT.zone()
        val rows = ArrayList<Node>()
        rows += FW.title("جست‌وجوی هر سال (گذشته و آینده)"); rows += FW.stepper("سال ${Fa.d(year)}", "${Fa.d(year + 621)}–${Fa.d(year + 622)} میلادی", { year--; page.refresh() }, { year++; page.refresh() })
        val sg = YearCache.sign[yr]; val cs = YearCache.cons[yr]
        if (sg == null) rows += if (ya.error != null && ya.key == "s$yr") FW.note("خطا در محاسبه: ${ya.error}", 1, Theme.RED, 12f) else FW.loading("محاسبه‌ی سال ${Fa.d(year)}…", 60f) else {
            rows += FW.note("برجی: ${Fa.d(sg.size)} بار، مجموعاً ${FT.num(sg.sumOf { it.endMs - it.startMs } / 86_400_000.0, 1)} روز" +
                (if (cs != null) " · صورت فلکی: ${Fa.d(cs.size)} بار، ${FT.num(cs.sumOf { it.endMs - it.startMs } / 86_400_000.0, 1)} روز" else " · صورت فلکی: در حال محاسبه…"), 1, Theme.TEXT2, 12f)
            rows += RowList(sg.map { iv -> val c = cs?.firstOrNull { it.endMs > iv.startMs - 3 * 86_400_000L && it.startMs < iv.endMs + 3 * 86_400_000L }
                RowList.Row4("${FT.jNoYear(FT.jdnOf(iv.startMs, z))} ${FT.hm(iv.startMs, z)} ← ${FT.jNoYear(FT.jdnOf(iv.endMs, z))} ${FT.hm(iv.endMs, z)}",
                    if (cs == null) "صورت فلکی: …" else c?.let { "صورت فلکی: ${FT.jNoYear(FT.jdnOf(it.startMs, z))} ${FT.hm(it.startMs, z)} تا ${FT.hm(it.endMs, z)} (${FT.jNoYear(FT.jdnOf(it.endMs, z))})" } ?: "صورت فلکی: —",
                    "${Fa.d(((iv.endMs - iv.startMs) / 3_600_000.0).roundToInt())} ساعت", Theme.RED, Theme.TEXT2) }, 60f)
        }
        out += FW.card(rows)
        out += FW.textCard("آنچه در متون سنتی گفته شده", listOf(
            "پرهیز از: عقد و عروسی، آغاز سفر، خرید و پوشیدن لباس نو، حجامت و فصد، آغاز ساختمان، و کارهای مهم.",
            "در روایتی از امام صادق (ع): «مَن سافَرَ أو تَزَوَّجَ و القمرُ فی العقرب لم یَرَ الحُسنى» — کسی که در قمر در عقرب سفر کند یا ازدواج کند، خیر نبیند.",
            "اگر سفر ناگزیر است، صدقه دادن و خواندن آیة‌الکرسی و دعای سفر توصیه شده است.",
            "قمر در عقرب «هبوط» ماه شمرده می‌شود؛ ماه در برج ثور «شرف» دارد."))
        return out
    }
}

/** Space weather (auroras, NOAA Kp forecast), notable comets and meteor-shower peaks. */
object AuroraPage : FPage() {
    private val kp = Async<List<Pair<String, Double>>>()
    class Comet(val name: String, val period: String, val next: String, val note: String)
    val COMETS = listOf(Comet("هالی 1P/Halley", "۷۶ سال", "حضیض: ژوئیه‌ی ۲۰۶۱", "دیده‌شدنی با چشم غیرمسلح"), Comet("انکه 2P/Encke", "۳٫۳ سال", "حضیض: اکتبر ۲۰۲۶", "کوتاه‌ترین دوره‌ی شناخته‌شده"),
        Comet("تمپل-تاتل 55P", "۳۳ سال", "حضیض: ۲۰۳۱", "مادر بارش شهابی اسدی (لئونیدها)"), Comet("سویفت-تاتل 109P", "۱۳۳ سال", "حضیض: ۲۱۲۶", "مادر بارش برساوشی (پرسئیدها)"),
        Comet("پونس-بروکس 12P", "۷۱ سال", "حضیض بعدی: ۲۰۹۵", "در ۲۰۲۴ دیده شد"), Comet("گیاکوبینی-زینر 21P", "۶٫۵ سال", "حضیض: ۲۰۳۱", "مادر بارش اژدهایی"),
        Comet("چوریوموف-گراسیمنکو 67P", "۶٫۴ سال", "حضیض: ۲۰۲۸", "مقصد کاوشگر روزتا"), Comet("تسوچینشان-اطلس C/2023 A3", "غیرتناوبی", "حضیض: اکتبر ۲۰۲۴", "از درخشان‌ترین دنباله‌دارهای دهه"))
    val SHOWERS = listOf("ربعی (Quadrantids)" to "۱۳ دی (۳–۴ ژانویه)", "شلیاقی (Lyrids)" to "۲–۳ اردیبهشت (۲۲–۲۳ آوریل)", "اتادلوی (Eta Aquariids)" to "۱۵–۱۶ اردیبهشت (۵–۶ مه)",
        "برساوشی (Perseids)" to "۲۱–۲۳ مرداد (۱۲–۱۳ اوت)", "اژدهایی (Draconids)" to "۱۶ مهر (۸ اکتبر)", "جباری (Orionids)" to "۲۹–۳۰ مهر (۲۱–۲۲ اکتبر)",
        "اسدی (Leonids)" to "۲۶–۲۷ آبان (۱۷–۱۸ نوامبر)", "توأمانی (Geminids)" to "۲۳–۲۴ آذر (۱۳–۱۴ دسامبر)", "دب اصغری (Ursids)" to "۱–۲ دی (۲۲–۲۳ دسامبر)")
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += FW.hero("شفق و دنباله‌دارها", "دنباله‌دارهای تناوبی و بارش‌های شهابی سالانه", "star", 0xFF7CE0C8.toInt())
        if (false) kp.load("kp", root = { root }) {   // v8: offline rule — NOAA live Kp removed
            val t = java.net.URL("https://services.swpc.noaa.gov/products/noaa-planetary-k-index-forecast.json").openConnection().apply { connectTimeout = 10000; readTimeout = 15000 }.getInputStream().bufferedReader().readText()
            val arr = ir.nojum.calendar.conv.Json.node(t).list()
            arr.mapNotNull { r -> if (r.isObject) r["kp"].dblOrNull()?.let { r["time_tag"].str() to it } else { val l = r.list(); l.getOrNull(1)?.dblOrNull()?.let { l[0].str() to it } } }
        }
        val d = kp.data
        when {
            d != null -> {
                val now = java.time.Instant.now().toString().take(13)
                val fut = d.filter { it.first.replace(' ', 'T').take(13) >= now }.take(24)
                val mx = fut.maxOfOrNull { it.second } ?: 0.0
                out += GlassCard(Custom(150f) { g, w, h ->
                    val bw = (w - 10f) / max(1, fut.size)
                    for ((i, p) in fut.withIndex()) { val x = w - 5f - (i + 1) * bw; val bh = (h - 50f) * (p.second / 9.0).toFloat()
                        val c = when { p.second >= 7 -> Theme.RED; p.second >= 5 -> 0xFFFFB74D.toInt(); else -> Theme.GREEN }
                        g.rrect(x + 1.5f, h - 26f - bh, bw - 3f, bh.coerceAtLeast(2f), 3f, c) }
                    g.text("شاخص Kp سه روز آینده (هر ۳ ساعت) · بیشینه ${FT.num(mx, 1)}", w - 6f, 12f, 12f, Theme.TEXT2, 1, 1)
                    g.text(if (mx >= 7) "توفان شدید ژئومغناطیسی محتمل — شفق تا عرض‌های میانه" else if (mx >= 5) "توفان ژئومغناطیسی — شفق در عرض‌های بالا (بالای ۵۵°)" else "آرام — شفق فقط نزدیک قطب‌ها", w / 2, h - 10f, 11.5f, Theme.TEXT, 0, 1)
                }, pad = 12f)
                out += FW.note("از ایران (عرض ۲۵ تا ۴۰ درجه) شفق قطبی تنها در توفان‌های بسیار شدید (Kp ۹) و به‌صورت سرخی کم‌رنگ در افق شمال دیده می‌شود؛ آخرین نمونه مه ۲۰۲۴ بود.")
            }
            kp.error != null -> out += FW.errorCard("دریافت پیش‌بینی NOAA ناموفق بود", kp.error ?: "") { kp.load("kp2", force = true, root = { root }) { emptyList() } }
            else -> {}
        }
        out += FW.card(FW.title("دنباله‌دارهای شناخته‌شده"), RowList(COMETS.map { RowList.Row4(it.name, "${it.note} · دوره ${it.period}", it.next, 0xFF7CE0C8.toInt(), Theme.TEXT2) }, 60f))
        out += FW.card(FW.title("اوج بارش‌های شهابی سالانه"), FW.kv(SHOWERS, rowH = 40f))
        out += FW.attribution("دوره و حضیض دنباله‌دارها از فهرست مدارهای منتشرشده (JPL/MPC)، گردشده به ماه یا سال؛ تاریخ بارش‌ها اوج میانگین سالانه (IMO).")
        return out
    }
}

/** Distance to the nearest sea or ocean coast (Natural Earth 1:50m coastline incl. the Caspian). */
object SeaPage : FPage() {
    private val pts: IntArray by lazy {
        val b = Res.bytes("feat/coast.bin"); val bb = java.nio.ByteBuffer.wrap(b); val n = bb.int; val a = IntArray(n * 2); for (i in 0 until n) { a[2 * i] = bb.short.toInt(); a[2 * i + 1] = bb.short.toInt() }; a
    }
    fun nearest(lat: Double, lon: Double): Triple<Double, Double, Double> {
        var best = Double.MAX_VALUE; var bl = 0.0; var bo = 0.0; val p = pts; val cl = cos(Math.toRadians(lat))
        var i = 0; while (i < p.size) { val a = p[i] / 100.0; val o = p[i + 1] / 100.0; val dl = a - lat; var dd = o - lon; if (dd > 180) dd -= 360; if (dd < -180) dd += 360
            val d2 = dl * dl + dd * dd * cl * cl; if (d2 < best) { best = d2; bl = a; bo = o }; i += 2 }
        return Triple(hav(lat, lon, bl, bo), bl, bo)
    }
    fun hav(a1: Double, o1: Double, a2: Double, o2: Double): Double { val r = 6371.0; val da = Math.toRadians(a2 - a1); val dl = Math.toRadians(o2 - o1)
        val h = sin(da / 2).pow(2) + cos(Math.toRadians(a1)) * cos(Math.toRadians(a2)) * sin(dl / 2).pow(2); return 2 * r * asin(sqrt(h)) }
    private val res = Async<List<Triple<String, Double, String>>>()
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>(); val c = PlaceStore.current
        out += FW.hero("فاصله تا دریا", "نزدیک‌ترین ساحل دریا یا اقیانوس", "globe", 0xFF4FC3F7.toInt())
        res.load(c.id to c.lat, root = { root }) {
            val (d, la, lo) = nearest(c.lat, c.lon)
            val seas = listOf("دریای خزر" to doubleArrayOf(36.4, 47.0, 47.0, 55.0), "خلیج فارس" to doubleArrayOf(24.0, 30.6, 47.8, 56.4), "دریای عمان" to doubleArrayOf(22.3, 26.6, 56.4, 62.0))
            listOf(Triple("نزدیک‌ترین ساحل", d, "${FT.num(la, 2)}°، ${FT.num(lo, 2)}°")) + seas.map { s ->
                Triple(s.first, nearestIn(c.lat, c.lon, s.second), "") }
        }
        val r = res.data
        if (r == null) out += FW.loading("محاسبه‌ی فاصله…", 60f) else {
            out += GlassCard(Custom(110f) { g, w, _ -> g.glowText("${FT.group(r[0].second.roundToLong())} کیلومتر", w / 2, 40f, 34f, 0xFF4FC3F7.toInt(), 0x884FC3F7.toInt(), 14f, 0, 2)
                g.text("از ${c.name} تا نزدیک‌ترین ساحل (${r[0].third})", w / 2, 86f, 12.5f, Theme.TEXT2, 0, 0) }, pad = 12f, glow = 0xFF4FC3F7.toInt())
            out += FW.card(FW.title("فاصله تا دریاهای ایران (خط مستقیم)"), FW.kv(r.drop(1).map { it.first to "${FT.group(it.second.roundToLong())} کیلومتر" }))
        }
        out += FW.attribution("خط ساحلی: Natural Earth 1:50m (مالکیت عمومی) همراه با دریای خزر؛ دقت حدود ۱ تا ۳ کیلومتر.")
        return out
    }
    /** Distance to the closest coast point within ~6° of a sea's reference point (picks the right water body). */
    private fun nearestIn(lat: Double, lon: Double, box: DoubleArray): Double {
        var best = Double.MAX_VALUE; val p = pts; var i = 0
        while (i < p.size) { val a = p[i] / 100.0; val o = p[i + 1] / 100.0
            if (a >= box[0] && a <= box[1] && o >= box[2] && o <= box[3]) { val d = hav(lat, lon, a, o); if (d < best) best = d }; i += 2 }
        return best
    }
}
