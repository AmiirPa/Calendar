package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.conv.*
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.Fa
import java.io.File
import kotlin.math.*

/** Shared network clients (worker threads only). Cache lives in java.io.tmpdir (= app cache dir on Android). */
object FNet {
    /** Test/preview hook: replaces the network (e.g. canned payloads in the JVM harness). */
    @JvmStatic var override: HttpClient? = null
    val http: HttpClient get() = override ?: real
    private val proxied = HttpClient { u -> http.get(u) }
    private val real: HttpClient by lazy {
        val p = System.getenv("HTTPS_PROXY") ?: System.getenv("https_proxy")
        if (p.isNullOrBlank()) UrlConnectionHttp(timeoutMs = 12000, retries = 1)
        else try { val u = java.net.URI(p); UrlConnectionHttp(timeoutMs = 12000, retries = 1, proxy = java.net.Proxy(java.net.Proxy.Type.HTTP, java.net.InetSocketAddress(u.host, u.port))) } catch (_: Exception) { UrlConnectionHttp() }
    }
    val cache: TextCache by lazy { try { FileCache(File(System.getProperty("java.io.tmpdir") ?: "/tmp", "nojum_net")) } catch (_: Exception) { MemoryCache() } }
    val meteo by lazy { OpenMeteo(proxied, cache) }
    val market by lazy { IranMarket(proxied, cache) }
    val rates by lazy { CurrencyService(proxied, cache) }
    fun ago(ms: Long): String { val m = ((System.currentTimeMillis() - ms) / 60000).coerceAtLeast(0); return when { m < 1 -> "همین حالا"; m < 60 -> "${Fa.d(m)} دقیقه پیش"; m < 1440 -> "${Fa.d(m / 60)} ساعت پیش"; else -> "${Fa.d(m / 1440)} روز پیش" } }
}

/** Vector weather icons for the WMO icon keys of conv.WeatherCodes. */
object WxIcon {
    fun draw(g: G2, key: String, cx: Float, cy: Float, s: Float) {
        val night = key.endsWith("_night")
        fun sun(x: Float, y: Float, r: Float) {
            g.radial(x, y, r * 2.2f, intArrayOf(0x66FFC24A, 0x00FFC24A))
            for (i in 0 until 8) { val a = i * PI / 4; g.line(x + (cos(a) * r * 1.35f).toFloat(), y + (sin(a) * r * 1.35f).toFloat(), x + (cos(a) * r * 1.75f).toFloat(), y + (sin(a) * r * 1.75f).toFloat(), r * .22f, 0xFFFFC24A.toInt()) }
            g.circle(x, y, r, 0xFFFFD25A.toInt())
        }
        fun moon(x: Float, y: Float, r: Float) = wxMoon(g, x, y, r)
        fun cloud(x: Float, y: Float, w: Float, c: Int) = wxCloud(g, x, y, w, c)
        fun drops(n: Int, c: Int, snow: Boolean) { for (i in 0 until n) { val x = cx - s * .25f + i * s * .25f / max(1, n - 1) * 2f; val y = cy + s * .3f
            if (snow) { g.circle(x, y + (i % 2) * s * .08f, s * .045f, c) } else g.line(x, y, x - s * .06f, y + s * .14f, s * .05f, c) } }
        val cl = 0xFFDDE3F0.toInt(); val dark = 0xFF8C93A8.toInt()
        when {
            key.startsWith("clear") -> if (night) moon(cx, cy, s * .3f) else sun(cx, cy, s * .26f)
            key.startsWith("mostly_clear") || key.startsWith("partly_cloudy") -> { if (night) moon(cx + s * .12f, cy - s * .12f, s * .22f) else sun(cx + s * .12f, cy - s * .12f, s * .2f); cloud(cx - s * .05f, cy + s * .02f, s * (if (key.startsWith("mostly")) .55f else .75f), cl) }
            key == "overcast" -> { cloud(cx + s * .12f, cy - s * .1f, s * .6f, dark); cloud(cx - s * .06f, cy + s * .02f, s * .8f, cl) }
            key.startsWith("fog") -> { cloud(cx, cy - s * .12f, s * .7f, dark); for (i in 0..2) g.line(cx - s * .38f + i * s * .05f, cy + s * .18f + i * s * .1f, cx + s * .38f - i * s * .05f, cy + s * .18f + i * s * .1f, s * .05f, cl) }
            key.contains("thunder") -> { cloud(cx, cy - s * .1f, s * .8f, dark); g.fillPath(Path2().moveTo(cx + s * .02f, cy + s * .05f).lineTo(cx - s * .12f, cy + s * .28f).lineTo(cx, cy + s * .28f).lineTo(cx - s * .08f, cy + s * .46f).lineTo(cx + s * .14f, cy + s * .2f).lineTo(cx + s * .02f, cy + s * .2f).close(), 0xFFFFD25A.toInt()) }
            key.contains("snow") -> { cloud(cx, cy - s * .1f, s * .8f, cl); drops(4, 0xFFFFFFFF.toInt(), true) }
            key.contains("rain") || key.contains("drizzle") || key.contains("shower") -> { if (key.startsWith("showers") && !night) sun(cx + s * .18f, cy - s * .18f, s * .14f); cloud(cx, cy - s * .1f, s * .8f, if (key.contains("heavy")) dark else cl); drops(if (key.contains("heavy")) 5 else 3, 0xFF6FB6FF.toInt(), false) }
            else -> cloud(cx, cy, s * .8f, cl)
        }
    }
}

/** v12.0.11 (bug 26): soft volumetric cloud — overlapping feathered radial puffs, shaded base and lit top (cached per size/colour,
 *  so drifting clouds cost one bitmap blit per frame). */
fun wxCloud(g: G2, x: Float, y: Float, w: Float, c: Int, alpha: Float = 1f) {
    val ww = (w / 4f).toInt() * 4f; if (ww < 4f) return
    val bw = ww * 1.2f; val bh = ww * .8f
    if (alpha < .999f) { g.save(); g.alphaLayer(alpha) }
    // v12.0.12 (bug 26): natural cumulus — 16 puffs on a dome with a flat base, built from many LOW-alpha soft layers
    // (no hard-edged opaque balls), a soft blue-grey underside and sun-lit tops.
    g.cached("wxcloud2-${ww.toInt()}-${Integer.toHexString(c)}", x - ww * .6f, y - ww * .5f, bw, bh) { e ->
        val cx = ww * .6f; val cy = ww * .5f
        val shade = C.mix(c, 0xFF5A6078.toInt(), .42f); val lit = C.mix(c, -1, .6f)
        val rnd = java.util.Random(ww.toLong() * 31L + c)
        val n = 16; val px = FloatArray(n); val py = FloatArray(n); val pr = FloatArray(n)
        for (i in 0 until n) { val t = (i + .5f) / n * 2f - 1f; val dome = 1f - t * t
            pr[i] = ww * (.08f + .10f * dome + rnd.nextFloat() * .035f)
            px[i] = cx + t * ww * .32f + (rnd.nextFloat() - .5f) * ww * .04f
            py[i] = cy + ww * .02f - dome * ww * .13f - rnd.nextFloat() * ww * .04f }
        for (i in 0 until n) e.radial(px[i], py[i] + pr[i] * .3f, pr[i] * 1.2f, intArrayOf(C.a(shade, .26f), C.a(shade, .14f), C.a(shade, 0f)), floatArrayOf(0f, .55f, 1f))
        for (i in 0 until n) e.radial(px[i], py[i], pr[i] * 1.12f, intArrayOf(C.a(c, .60f), C.a(c, .36f), C.a(c, .09f), C.a(c, 0f)), floatArrayOf(0f, .45f, .78f, 1f))
        for (i in 0 until n) e.radial(px[i] - pr[i] * .15f, py[i] - pr[i] * .35f, pr[i] * .7f, intArrayOf(C.a(lit, .32f), C.a(lit, 0f)))
    }
    if (alpha < .999f) g.restore()
}
/** Crescent / gibbous Moon drawn inside its own disc (no dark disc pasted on the sky). */
fun wxMoon(g: G2, x: Float, y: Float, r: Float) {
    g.radial(x, y, r * 2f, intArrayOf(0x44CFD6FF, 0x00CFD6FF))
    g.save(); g.clipRRect(x - r, y - r, r * 2, r * 2, r)
    g.circle(x, y, r, 0xFFE9ECFA.toInt()); g.radial(x + r * .5f, y - r * .32f, r * 1.05f, intArrayOf(0xF2101528.toInt(), 0xE6101528.toInt(), 0x00101528))
    g.restore(); g.strokeCircle(x, y, r, .8f, 0x33FFFFFF)
}

/** weather: current + hourly + 7-day forecast + air quality for the chosen place (Open-Meteo). */
object WeatherPage : FPage() {
    private val wx = Async<Fetched<OpenMeteo.WeatherReport>>()
    private val aq = Async<Fetched<OpenMeteo.AirQuality>>()
    private var force = false

    override fun onOpen(app: NojumApp) { PlaceStore.init(app.s) }
    /** v13.1: background / pull-to-refresh fetch of the current reading (blocking — call off the UI thread). Writes the same keys the
     *  page writes (n8.wx, n8.wxcode, n8.wxat) so the home tile, notification and scenes follow. */
    @JvmStatic fun refreshBlocking(s: Settings): Boolean = try {
        PlaceStore.init(s); val c = PlaceStore.current
        val r = FNet.meteo.forecast(c.lat, c.lon, "auto", true)
        val cu = r.data.current
        if (cu != null) { s.kv.put("n8.wx", "${c.name}: ${FT.num(cu.temperature, 0)}° ${WeatherCodes.of(cu.weatherCode).fa}")
            s.kv.put("n8.wxcode", cu.weatherCode); s.kv.put("n8.wxat", r.fetchedAtMs.toString()); s.kv.put("n8.wxIsDay", cu.isDay)
            ir.nojum.calendar.gfx.ui.occasion.OccMap.realWeather = ir.nojum.calendar.gfx.ui.occasion.OccMap.weatherOf(cu.weatherCode)
            ir.nojum.calendar.gfx.ui.occasion.OccMap.realWeatherAt = r.fetchedAtMs; true } else false
    } catch (_: Throwable) { false }

    private fun load() {
        val c = PlaceStore.current; val k = "${c.lat},${c.lon}"; val f = force; force = false
        wx.load(k, f, { root }) { FNet.meteo.forecast(c.lat, c.lon, "auto", f) }
        aq.load(k, f, { root }) { FNet.meteo.airQuality(c.lat, c.lon, "auto", f) }
    }

    override fun content(app: NojumApp): List<Node> {
        load()
        val c = PlaceStore.current
        val out = ArrayList<Node>()
        val f = wx.data
        if (f == null) {
            out += if (wx.loading) FW.loading("دریافت پیش‌بینی هوای ${c.name}…", 120f)
                   else FW.errorCard("اتصال برقرار نشد", "برای آب‌وهوا به اینترنت نیاز است و هنوز داده‌ی ذخیره‌شده‌ای وجود ندارد.\n${shortErr(wx.error)}".trim()) { force = true; wx.key = null; refresh() }
            out += FW.attribution("Weather data by Open-Meteo.com (CC BY 4.0)")
            return out
        }
        val r = f.data; val z = r.zone
        r.current?.let { cu -> try { app.s.kv.put("n8.wx", "${c.name}: ${FT.num(cu.temperature, 0)}° ${WeatherCodes.of(cu.weatherCode).fa}")
            // v12.2: the real reading (code + fetch time) drives the home scene / season particles; unknown or > 3 h old → none
            app.s.kv.put("n8.wxcode", cu.weatherCode); app.s.kv.put("n8.wxat", f.fetchedAtMs.toString())
            ir.nojum.calendar.gfx.ui.occasion.OccMap.realWeather = ir.nojum.calendar.gfx.ui.occasion.OccMap.weatherOf(cu.weatherCode)
            ir.nojum.calendar.gfx.ui.occasion.OccMap.realWeatherAt = f.fetchedAtMs } catch (_: Throwable) {} }   // v8: for the notification block
        out += WxScene.card(r)
        out += hero(c.name, r, f)
        out += hourly(r)
        out += daily(r)
        out += details(r)
        val a = aq.data
        if (a != null) out += air(a.data) else if (aq.loading) out += FW.loading("دریافت کیفیت هوا…")
        out += FW.pills(listOf("به‌روزرسانی" to { force = true; wx.key = null; aq.key = null; refresh() }, "تغییر مکان" to { Feat.openFeature(app, "places") }))
        out += FW.attribution("Weather data by Open-Meteo.com (CC BY 4.0) · منطقه‌ی زمانی ${z.id}")
        return out
    }

    private fun t(x: Double) = if (x.isNaN()) "—" else Fa.d(x.roundToInt()).replace("-", "−") + "°"

    private fun hero(name: String, r: OpenMeteo.WeatherReport, f: Fetched<OpenMeteo.WeatherReport>): Node {
        val cur = r.current; val today = r.daily.firstOrNull()
        return GlassCard(Custom(200f) { g, w, h ->
            val icon = cur?.icon ?: "unknown"
            val col = if (cur?.isDay == false) FW.VIOLET else Theme.accent
            g.radial(90f, 86f, 120f, intArrayOf(C.a(col, .3f), C.a(col, 0f)))
            WxIcon.draw(g, icon, 86f, 82f, 120f)
            g.glowText(t(cur?.temperature ?: Double.NaN), w - 6f, 62f, 64f, Theme.TEXT, C.a(col, .6f), 16f, 1, 2)
            g.text(cur?.info?.fa ?: "", w - 6f, 120f, 16f, Theme.TEXT, 1, 2)
            g.text("احساس ${t(cur?.apparent ?: Double.NaN)} · بیشینه ${t(today?.tMax ?: Double.NaN)} · کمینه ${t(today?.tMin ?: Double.NaN)}", w - 6f, 148f, 12.5f, Theme.TEXT2, 1, 0)
            g.text(name, w - 6f, 176f, 12.5f, Theme.TEXT3, 1, 0)
            val st = if (f.stale) "داده‌ی قدیمی · ${FNet.ago(f.fetchedAtMs)}" else "به‌روزشده ${FNet.ago(f.fetchedAtMs)}"
            val tw = g.textWidth(st, 10.5f, 1) + 20f
            g.rrect(8f, h - 26f, tw, 22f, 11f, if (f.stale) C.a(Theme.RED, .18f) else 0x18FFFFFF); g.text(st, 8f + tw / 2, h - 15f, 10.5f, if (f.stale) Theme.RED else Theme.TEXT3, 0, 1)
        }, pad = 14f, glow = Theme.accent)
    }

    private fun hourly(r: OpenMeteo.WeatherReport): Node {
        val now = Feat.now / 1000
        // v13.1.2: every 3 hours (8 columns) so each hour gets a big condition icon (≥ 34 dp, within its column)
        val hs = r.hourly.filter { it.time >= now - 3600 }.take(24).filterIndexed { i, _ -> i % 3 == 0 }
        if (hs.isEmpty()) return Spacer(0f)
        return FW.card(FW.title("۲۴ ساعت آینده"), Custom(184f) { g, w, h ->
            val n = hs.size; val cw = w / n; val isz = minOf(40f, cw - 6f)
            val tmin = hs.minOf { it.temperature }; val tmax = hs.maxOf { it.temperature }; val span = max(1.0, tmax - tmin)
            fun x(i: Int) = w - (i + .5f) * cw
            fun y(v: Double) = (128f - 36f * ((v - tmin) / span)).toFloat()
            val p = Path2(); for (i in 0 until n) { if (i == 0) p.moveTo(x(i), y(hs[i].temperature)) else p.lineTo(x(i), y(hs[i].temperature)) }
            g.strokePath(p, 2.2f, Theme.accent)
            for ((i, hr) in hs.withIndex()) {
                g.circle(x(i), y(hr.temperature), 3f, Theme.accent)
                g.text(t(hr.temperature), x(i), y(hr.temperature) - 14f, 11f, Theme.TEXT, 0, 1)
                WxIcon.draw(g, hr.icon, x(i), 26f, isz)
                if (!hr.precipProbability.isNaN() && hr.precipProbability >= 10) g.text("${Fa.d(hr.precipProbability.roundToInt())}٪", x(i), 148f, 10f, FW.BLUE, 0, 1)
                g.text(FT.hm(hr.time * 1000, r.zone).take(2), x(i), 170f, 11.5f, Theme.TEXT3, 0, 0)
            }
        }, gap = 6f)
    }

    private fun daily(r: OpenMeteo.WeatherReport): Node {
        val ds = r.daily.take(7)
        if (ds.isEmpty()) return Spacer(0f)   // review: minOf on an empty forecast crashed
        val lo = ds.minOf { it.tMin }; val hi = ds.maxOf { it.tMax }; val span = max(1.0, hi - lo)
        return FW.card(FW.title("پیش‌بینی ۷ روز"), Custom(ds.size * 50f) { g, w, _ ->
            for ((i, d) in ds.withIndex()) {
                val y = i * 50f + 25f
                if (i > 0) g.gradRRect(0f, i * 50f, w, 1f, 0f, 0f, 0f, w, 0f, intArrayOf(0x00FFFFFF, Theme.HAIRLINE, 0x00FFFFFF))
                val wd = Fa.weekdays[(d.date.dayOfWeek.value + 1) % 7]
                g.text(if (i == 0) "امروز" else wd, w, y, 13.5f, Theme.TEXT, 1, if (i == 0) 2 else 1)
                WxIcon.draw(g, d.info.iconKey(true), w - 104f, y, 30f)
                if (!d.precipProbMax.isNaN() && d.precipProbMax >= 10) g.text("${Fa.d(d.precipProbMax.roundToInt())}٪", w - 136f, y, 10.5f, FW.BLUE, 1, 1)
                val bx0 = 44f; val bx1 = w - 176f; val bw = bx1 - bx0
                g.rrect(bx0, y - 3f, bw, 6f, 3f, 0x16FFFFFF)
                val xa = bx1 - bw * ((d.tMin - lo) / span).toFloat(); val xb = bx1 - bw * ((d.tMax - lo) / span).toFloat()
                g.gradRRect(xb, y - 3f, max(6f, xa - xb), 6f, 3f, xb, 0f, xa, 0f, intArrayOf(0xFFFF8A5C.toInt(), 0xFF6FB6FF.toInt()))
                g.text(t(d.tMin), bx1 + 6f, y, 12.5f, Theme.TEXT3, -1, 1)
                g.text(t(d.tMax), 0f, y, 12.5f, Theme.TEXT, -1, 1)
            }
        }, gap = 6f)
    }

    private fun details(r: OpenMeteo.WeatherReport): Node {
        val c = r.current ?: return Spacer(0f); val d = r.daily.firstOrNull(); val z = r.zone
        val (bf, bfName) = WeatherText.beaufort(c.windSpeed)
        // v12.4 (review logic-M3): a missing value shows «—» (roundToInt() on NaN used to throw)
        fun n(x: Double) = if (x.isNaN() || x.isInfinite()) "—" else Fa.d(x.roundToInt())
        return FW.tiles(listOf(
            Triple("رطوبت", "${n(c.humidity)}٪", FW.BLUE),
            Triple("باد از ${WeatherText.windDirection(c.windDirection)}", "${n(c.windSpeed)} کیلومتر بر ساعت", Theme.accent2),
            Triple(if (bf < 0) "بوفورت" else "بوفورت ${Fa.d(bf)}", bfName, Theme.accent2),
            Triple("فشار", "${n(c.pressureMsl)} هکتوپاسکال", FW.VIOLET),
            Triple("شاخص فرابنفش", "${if (c.uvIndex.isNaN()) "—" else FT.num(c.uvIndex, 1)} · ${WeatherText.uvCategory(c.uvIndex)}", FW.AMBER),
            Triple("ابرناکی", "${n(c.cloudCover)}٪", Theme.TEXT2),
            Triple("نقطه‌ی شبنم", t(c.dewPoint), FW.BLUE),
            Triple("طلوع", d?.takeIf { it.sunrise > 0 }?.let { FT.hm(it.sunrise * 1000, z) } ?: "—", Theme.accent),
            Triple("غروب", d?.takeIf { it.sunset > 0 }?.let { FT.hm(it.sunset * 1000, z) } ?: "—", 0xFFFF8A5C.toInt())), 3, 66f, 14f)
    }

    private fun air(a: OpenMeteo.AirQuality): Node {
        val (fa, _, hex) = WeatherText.usAqiCategory(a.usAqi)
        val col = try { (0xFF shl 24) or Integer.parseInt(hex.removePrefix("#"), 16) } catch (_: Exception) { Theme.accent }
        return FW.card(FW.title("کیفیت هوا", "شاخص آمریکا (US AQI) · مبنای شرکت کنترل کیفیت هوای تهران"), Custom(150f) { g, w, h ->
            val cx = w - 80f; val cy = 84f; val r = 62f
            g.radial(cx, cy, r + 30f, intArrayOf(C.a(col, .3f), C.a(col, 0f)))
            val segs = listOf(0xFF00E400.toInt(), 0xFFFFFF00.toInt(), 0xFFFF7E00.toInt(), 0xFFFF0000.toInt(), 0xFF8F3F97.toInt(), 0xFF7E0023.toInt())
            for ((i, s) in segs.withIndex()) g.strokeArc(cx, cy, r, 150f + i * 40f + 1f, 38f, 9f, C.a(s, .85f), false)
            val frac = (a.usAqi / 300.0).coerceIn(0.0, 1.0); val ang = Math.toRadians(150 + 240 * frac)
            g.circle(cx + (cos(ang) * r).toFloat(), cy + (sin(ang) * r).toFloat(), 7f, -1); g.circle(cx + (cos(ang) * r).toFloat(), cy + (sin(ang) * r).toFloat(), 4f, col)
            g.glowText(if (a.usAqi.isNaN()) "—" else Fa.d(a.usAqi.roundToInt()), cx, cy - 4f, 30f, col, C.a(col, .5f), 8f, 0, 2)
            g.text("AQI", cx, cy + 24f, 10.5f, Theme.TEXT3, 0, 1)
            val lines = g.wrap(fa, w - 190f, 16f, 2); var y = 40f
            for (l in lines) { g.text(l, w - 168f, y, 16f, col, 1, 2); y += 26f }
            g.text("ریزگرد ۲٫۵: ${FT.num(a.pm25, 1)} µg/m³", w - 168f, y + 6f, 12f, Theme.TEXT2, 1, 0)
            g.text("ریزگرد ۱۰: ${FT.num(a.pm10, 1)} µg/m³", w - 168f, y + 30f, 12f, Theme.TEXT2, 1, 0)
        }, FW.tiles(listOf(Triple("ازن (O₃)", FT.num(a.o3, 0), Theme.accent2), Triple("دی‌اکسید نیتروژن", FT.num(a.no2, 0), FW.AMBER), Triple("دی‌اکسید گوگرد", FT.num(a.so2, 0), FW.VIOLET),
            Triple("مونوکسید کربن", FT.num(a.co, 0), Theme.TEXT2), Triple("گردوغبار", FT.num(a.dust, 0), 0xFFE0B080.toInt()), Triple("شاخص اروپا", FT.num(a.europeanAqi, 0), FW.BLUE)), 3, 62f, 15f),
            FW.note("واحد گازها و گردوغبار: میکروگرم بر مترمکعب (مدل CAMS)", 1), gap = 8f)
    }
}


/** Animated weather scene: sky by time & cloud cover, drifting clouds, rain/snow/hail particles, lightning, sun rays, stars, wind streaks, fog. */
object WxScene {
    private val rnd = java.util.Random(11)
    private val drops = List(160) { floatArrayOf(rnd.nextFloat(), rnd.nextFloat(), .6f + rnd.nextFloat() * .8f, rnd.nextFloat()) }
    private val starsW = List(70) { floatArrayOf(rnd.nextFloat(), rnd.nextFloat() * .6f, rnd.nextFloat() * 6.28f) }
    fun card(r: OpenMeteo.WeatherReport): Node {
        val cur = r.current
        return GlassCard(Custom(210f) { g, w, h ->
            val key = cur?.icon ?: "unknown"; val day = cur?.isDay != false; val t = if (Motion.on("weather")) Ui.sec() else 0f
            val cloud = ((cur?.cloudCover?.takeIf { !it.isNaN() } ?: 30.0) / 100.0).toFloat().coerceIn(0f, 1f); val wind = ((cur?.windSpeed?.takeIf { !it.isNaN() } ?: 5.0) / 40.0).toFloat().coerceIn(.05f, 1.5f)   // review 3-M1: NaN-safe
            val sky = if (day) intArrayOf(C.mix(0xFF2E7BD6.toInt(), 0xFF5B6475.toInt(), cloud), C.mix(0xFF8CC8FF.toInt(), 0xFF9AA3B0.toInt(), cloud)) else intArrayOf(0xFF04061A.toInt(), C.mix(0xFF1A2050.toInt(), 0xFF2A2D3A.toInt(), cloud))
            g.save(); g.clipRRect(0f, 0f, w, h, 18f); g.gradRRect(0f, 0f, w, h, 18f, 0f, 0f, 0f, h, sky)
            if (!day) for (st in starsW) g.circle(st[0] * w, st[1] * h, .9f, C.a(-1, ((.5f + .5f * sin(t * 1.7f + st[2])) * (1f - cloud)).coerceIn(0f, 1f)))
            val sx = w * .78f; val sy = h * .3f
            if (cloud < .85f) { if (day) { g.save(); g.translate(sx, sy); g.rotate(t * 6f)
                    for (i in 0 until 12) { val a = i * PI / 6; g.line((cos(a) * 34).toFloat(), (sin(a) * 34).toFloat(), (cos(a) * 54).toFloat(), (sin(a) * 54).toFloat(), 3f, C.a(0xFFFFD25A.toInt(), .5f * (1 - cloud))) }
                    g.restore(); g.radial(sx, sy, 70f, intArrayOf(C.a(0xFFFFE9A0.toInt(), .8f), 0x00FFE9A0)); g.circle(sx, sy, 26f, 0xFFFFE27A.toInt()) }
                else wxMoon(g, sx, sy, 20f) }
            // clouds drifting with wind
            val nC = (2 + cloud * 6).toInt()
            for (i in 0 until nC) { val sp = 6f + wind * 30f; val x = ((i * 137f + t * sp * (1 + i % 3 * .3f)) % (w + 160f)) - 80f; val y = 30f + (i * 41 % 90)
                val cc = if (key.contains("thunder") || key.contains("heavy")) 0xFF5A6070.toInt() else if (day) 0xFFF4F7FC.toInt() else 0xFF8A90A8.toInt(); val a = .55f + .4f * cloud
                wxCloud(g, x + 26f, y, 112f + (i % 3) * 20f, cc, a) }
            val rain = key.contains("rain") || key.contains("drizzle") || key.contains("shower"); val snow = key.contains("snow")
            if (rain || snow) { val n = if (key.contains("heavy")) drops.size else if (key.contains("drizzle")) 50 else 100
                for (i in 0 until n) { val d = drops[i]; val fall = if (snow) 40f * d[2] else 320f * d[2]
                    val y = ((d[1] * h + t * fall) % (h + 20f)) - 10f; val x = ((d[0] * w + (if (snow) sin(t + d[3] * 6f) * 10f else t * wind * 60f)) % w + w) % w
                    if (snow) g.circle(x, y, 1.6f + d[3] * 1.6f, 0xEEFFFFFF.toInt()) else g.line(x, y, x - wind * 6f, y + 10f * d[2], 1.2f, 0xAA9FD0FF.toInt()) } }
            if (key.contains("thunder")) { val ph = (t * .7f) % 4f; if (ph < .12f) { g.rect(0f, 0f, w, h, 0x55FFFFFF); val bx = w * .35f
                g.strokePath(Path2().moveTo(bx, 40f).lineTo(bx - 16f, 90f).lineTo(bx + 6f, 92f).lineTo(bx - 12f, 150f), 3f, 0xFFFFF3B0.toInt()) } }
            if (key.contains("fog")) for (i in 0 until 5) { val y = 60f + i * 28f; val off = sin(t * .3f + i) * 30f; g.rrect(-40f + off, y, w + 80f, 16f, 8f, 0x33FFFFFF) }
            // v13.1.2 sharp scene: two crisp hill silhouettes (far/near) on the horizon, tinted by day/night and cloud cover
            run { val far = if (day) C.mix(0xFF5E8F6E.toInt(), 0xFF5F6670.toInt(), cloud) else 0xFF141A2E.toInt(); val near = if (day) C.mix(0xFF3F6E4E.toInt(), 0xFF474D57.toInt(), cloud) else 0xFF0B0F1E.toInt()
                val p1 = Path2().moveTo(0f, h); p1.lineTo(0f, h - 52f); p1.cubicTo(w * .18f, h - 78f, w * .32f, h - 46f, w * .5f, h - 62f); p1.cubicTo(w * .68f, h - 80f, w * .84f, h - 50f, w, h - 66f); p1.lineTo(w, h); p1.close(); g.fillPath(p1, far)
                val p2 = Path2().moveTo(0f, h); p2.lineTo(0f, h - 30f); p2.cubicTo(w * .25f, h - 50f, w * .45f, h - 22f, w * .7f, h - 38f); p2.cubicTo(w * .82f, h - 46f, w * .92f, h - 34f, w, h - 40f); p2.lineTo(w, h); p2.close(); g.fillPath(p2, near) }
            if (wind > .6f) for (i in 0 until 6) { val y = 40f + i * 26f; val x = ((t * 220f + i * 90f) % (w + 120f)) - 60f; g.line(x, y, x + 50f, y, 1.2f, 0x55FFFFFF) }
            g.gradRRect(0f, h - 34f, w, 34f, 0f, 0f, h - 34f, 0f, h, intArrayOf(0x00000000, 0x88000000.toInt()))
            g.text((cur?.info?.fa ?: "") + (if (cur != null) " · ابر ${if (cur.cloudCover.isNaN()) "—" else Fa.d((cloud * 100).roundToInt())}٪ · باد ${if (cur.windSpeed.isNaN()) "—" else Fa.d(cur.windSpeed.roundToInt())} کیلومتر بر ساعت" else ""), w - 12f, h - 14f, 12f, -1, 1, 1)
            g.restore()
            Motion.tick("weather")   // v13.1.2: Motion «آب‌وهوا» (≤ 30 fps, only while drawn, 20 s idle stop, off with reduce-motion / saver)
        }, pad = 0f)
    }
}

/** v13.1.1: a fetch failure is shown as one short line (never the raw request URL, which overflowed the card at 360 dp). */
internal fun shortErr(e: String?): String { if (e.isNullOrBlank()) return ""
    val code = Regex("HTTP\\s*(\\d{3})").find(e)?.groupValues?.get(1)
    return if (code != null) "کد خطا: HTTP $code" else if (e.contains("timeout", true) || e.contains("timed out", true)) "پاسخی نرسید (وقفه‌ی زمانی)." else "" }
