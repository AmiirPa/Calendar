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

/** Weather icons for the WMO icon keys of conv.WeatherCodes — v13.1.4: crisp vector art (WxArt), no blur. */
object WxIcon {
    fun draw(g: G2, key: String, cx: Float, cy: Float, s: Float, night: Boolean = key.endsWith("_night")) = WxArt.icon(g, key, cx, cy, s, night, !Theme.isLight)
}

/** v13.1.4: crisp cumulus (WxArt.cloud) — the v12 feathered radial-puff cloud is gone. */
fun wxCloud(g: G2, x: Float, y: Float, w: Float, c: Int, alpha: Float = 1f) = WxArt.cloud(g, x, y, w, C.mix(c, -1, .35f), C.mix(c, 0xFF4A5164.toInt(), .35f), true, alpha)
fun wxMoon(g: G2, x: Float, y: Float, r: Float) = WxArt.moon(g, x, y, r)

/** weather: current + hourly + 7-day forecast + air quality for the chosen place (Open-Meteo). */
object WeatherPage : FPage() {
    private val wx = Async<Fetched<OpenMeteo.WeatherReport>>()
    private val aq = Async<Fetched<OpenMeteo.AirQuality>>()
    private var force = false

    override fun onOpen(app: NojumApp) { PlaceStore.init(app.s) }
    /** v13.1: background / pull-to-refresh fetch of the current reading (blocking — call off the UI thread). Writes the same keys the
     *  page writes (n8.wx, n8.wxcode, n8.wxat) so the home tile, notification and scenes follow. */
    // review 5-M6: a reading without a temperature never reaches n8.wx (it showed «NaN° آسمان صاف»); a missing code is −1 «نامشخص»
    @JvmStatic fun refreshBlocking(s: Settings): Boolean = try {
        PlaceStore.init(s); val c = PlaceStore.current
        val r = FNet.meteo.forecast(c.lat, c.lon, "auto", true)
        val cu = r.data.current
        if (cu != null && !cu.temperature.isNaN()) { s.kv.put("n8.wx", "${c.name}: ${FT.num(cu.temperature, 0)}° ${WeatherCodes.of(cu.weatherCode).fa}")
            s.kv.put("n8.wxcode", cu.weatherCode); s.kv.put("n8.wxat", r.fetchedAtMs.toString()); s.kv.put("n8.wxIsDay", cu.isDay); true } else false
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
        r.current?.takeIf { !it.temperature.isNaN() }?.let { cu -> try { app.s.kv.put("n8.wx", "${c.name}: ${FT.num(cu.temperature, 0)}° ${WeatherCodes.of(cu.weatherCode).fa}")
            // the real reading (code + fetch time) feeds the home weather tile, the simple home and the notification block
            app.s.kv.put("n8.wxcode", cu.weatherCode); app.s.kv.put("n8.wxat", f.fetchedAtMs.toString()) } catch (_: Throwable) {} }   // v8: for the notification block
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
            WxIcon.draw(g, icon, 70f, 84f, 112f, cur?.isDay == false)   // v13.1.4: sharp 112 dp icon, no halo
            g.text(t(cur?.temperature ?: Double.NaN), w - 6f, 62f, 64f, Theme.TEXT, 1, 2)   // v13.1.4: crisp (no glow halo)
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
        // v13.1.4: every 4 hours (6 columns) so each column gets a crisp condition icon ≥ 40 dp aligned over its temperature point
        val hs = r.hourly.filter { it.time >= now - 3600 }.take(24).filterIndexed { i, _ -> i % 4 == 0 }
        if (hs.isEmpty()) return Spacer(0f)
        return FW.card(FW.title("۲۴ ساعت آینده"), Custom(184f) { g, w, h ->
            val n = hs.size; val cw = w / n; val isz = minOf(48f, cw - 4f).coerceAtLeast(40f)
            val tmin = hs.minOf { it.temperature }; val tmax = hs.maxOf { it.temperature }; val span = max(1.0, tmax - tmin)
            fun x(i: Int) = w - (i + .5f) * cw
            fun y(v: Double) = (128f - 36f * ((v - tmin) / span)).toFloat()
            val p = Path2(); for (i in 0 until n) { if (i == 0) p.moveTo(x(i), y(hs[i].temperature)) else p.lineTo(x(i), y(hs[i].temperature)) }
            g.strokePath(p, 2.2f, Theme.accent)
            for ((i, hr) in hs.withIndex()) {
                g.circle(x(i), y(hr.temperature), 3f, Theme.accent)
                g.text(t(hr.temperature), x(i), y(hr.temperature) - 14f, 11f, Theme.TEXT, 0, 1)
                WxIcon.draw(g, hr.icon, x(i), 30f, isz, !hr.isDay)
                if (!hr.precipProbability.isNaN() && hr.precipProbability >= 10) g.text("${Fa.d(hr.precipProbability.roundToInt())}٪", x(i), 148f, 10f, FW.BLUE, 0, 1)
                g.text(java.time.Instant.ofEpochSecond(hr.time).atZone(r.zone).hour.let { hh -> Fa.d(if (DateFmt.h12) (if (hh % 12 == 0) 12 else hh % 12) else hh) }, x(i), 170f   /* review 3-L4: the hour itself, not hm().take(2) */, 11.5f, Theme.TEXT3, 0, 0)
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
                WxIcon.draw(g, d.info.iconKey(true), w - 104f, y, 36f)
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


/**
 * Current-conditions card (minimal pass): the illustrated, animated weather scene (sky gradients, drifting clouds, particles,
 * lightning, parallax hills) was removed with the other decorative scenes. The card is typographic: the condition icon, the
 * temperature large, the condition and «feels like» in secondary ink.
 */
object WxScene {
    fun card(r: OpenMeteo.WeatherReport): Node {
        val cur = r.current
        return GlassCard(Custom(120f) { g, w, h ->
            val m = M3.c; val code = cur?.weatherCode ?: -1; val night = cur?.isDay == false
            g.exact { e ->
                WxArt.icon(e, WxArt.key(code), 40f, h / 2, 48f, night, !Theme.isLight)
                val temp = if (cur != null && !cur.temperature.isNaN()) FT.num(cur.temperature, 0) + "°" else "—"
                e.textFit(temp, w - 4f, 44f, w - 96f, M3.T.DISPLAY_M, m.onSurface, 1, 3)
                e.textFit(ir.nojum.calendar.conv.WeatherCodes.of(code).fa, w - 4f, 82f, w - 96f, M3.T.BODY_L, m.onSurfaceVariant, 1, 0)
                if (cur != null && !cur.apparent.isNaN()) e.textFit("احساس: " + FT.num(cur.apparent, 0) + "°", w - 4f, 104f, w - 96f, M3.T.BODY_S, Theme.TEXT3, 1, 0)
            }
        }, pad = 14f)
    }
}

/** v13.1.1: a fetch failure is shown as one short line (never the raw request URL, which overflowed the card at 360 dp). */
internal fun shortErr(e: String?): String { if (e.isNullOrBlank()) return ""
    val code = Regex("HTTP\\s*(\\d{3})").find(e)?.groupValues?.get(1)
    return if (code != null) "کد خطا: HTTP $code" else if (e.contains("timeout", true) || e.contains("timed out", true)) "پاسخی نرسید (وقفه‌ی زمانی)." else "" }
