package ir.nojum.calendar.gfx.ui.feat9

import ir.nojum.calendar.astro.*
import ir.nojum.calendar.astro.EvCat
import ir.nojum.calendar.conv.Json
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.feat.*
import kotlin.math.*
import ir.nojum.calendar.astro.Body as AB

/** Online sources used by v12.1 (all optional, cached, marked online in the UI). */
object Net121 {
    class Got(val text: String, val atMs: Long, val fromCache: Boolean, val source: String)
    /** First source that answers wins; the last good answer is cached and shown with its time when offline. */
    fun get(key: String, maxAgeMs: Long, urls: List<String>, force: Boolean = false): Got? {
        val c = FNet.cache.read(key)
        if (!force && c != null && System.currentTimeMillis() - c.first < maxAgeMs) return Got(c.second, c.first, true, "cache")
        for (u in urls) { try { val t = FNet.http.get(u); if (t.isNotBlank()) { FNet.cache.write(key, t); return Got(t, System.currentTimeMillis(), false, java.net.URI(u).host) } } catch (_: Throwable) {} }
        return c?.let { Got(it.second, it.first, true, "cache") }
    }
    fun ago(ms: Long) = FNet.ago(ms)
}

/** v12.1 — ISS / satellites (G197 G198 R11 M18). */
object Iss121 : P121() {
    private var sel = 0
    val SATS = listOf(25544 to "ایستگاه فضایی بین‌المللی (ISS)", 48274 to "ایستگاه فضایی تیانگونگ (چین)", 20580 to "تلسکوپ فضایی هابل")
    class D(val tle: Tle?, val src: String, val passes: List<Sgp4.Pass>, val now: Sgp4.Look?)
    private val data = Async<D>()
    fun tleFor(cat: Int, force: Boolean): Pair<Tle?, String> {
        val g = Net121.get("tle_$cat", 6 * 3_600_000L, listOf("https://celestrak.org/NORAD/elements/gp.php?CATNR=$cat&FORMAT=TLE", "https://tle.ivanstanojevic.me/api/tle/$cat"), force)
        if (g != null) { val t = g.text.trim()
            val tle = if (t.startsWith("{")) { val j = Json.parse(t) as? Map<*, *>; if (j != null) Tle(j["name"].toString(), j["line1"].toString(), j["line2"].toString()) else null } else Tle.parse(t).firstOrNull()
            if (tle != null) return tle to (if (g.fromCache) "حافظه‌ی آنلاین قبلی (${Net121.ago(g.atMs)})" else "${g.source} (همین حالا)") }
        // bundled fallback (offline): TLE shipped with the app — old, accuracy decays
        val txt = try { ir.nojum.calendar.core.Res.open("v121/tle_fallback.txt").bufferedReader().readText() } catch (_: Throwable) { "" }
        return Tle.parse(txt).firstOrNull { it.satnum == cat } to "TLE همراه برنامه (آفلاین)"
    }
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>(); val c = PlaceStore.current
        out += FW.hero("گذر ماهواره‌ها", "ایستگاه‌های فضایی و هابل از ${c.name}", "eye", 0xFF7FD6FF.toInt())
        out += SelChips(SATS.map { it.second }, sel) { sel = it; refresh() }
        data.load("$sel|${c.id}|${FT.todayJdn()}", root = { root }) {
            val (t, src) = tleFor(SATS[sel].first, false)
            if (t == null) D(null, src, emptyList(), null) else { val s = Sgp4(t); D(t, src, s.passes(V121.obs(), Feat.now, Feat.now + 7L * 86_400_000L), s.look(Feat.now, V121.obs())) }
        }
        val d = data.data ?: run { out += FW.note("در حال دریافت TLE و محاسبه‌ی گذرها…", 1); return out }
        val t = d.tle ?: run { out += FW.errorCard("TLE در دسترس نیست", "نه از اینترنت و نه نسخه‌ی همراه برنامه") { data.load("x${Feat.now}", true, { root }) { D(null, "", emptyList(), null) } }; return out }
        val age = (Feat.now - t.epochMs) / 86_400_000.0
        out += FW.card(FW.title("داده‌ی مداری", "TLE شماره‌ی ${Fa.d(t.satnum)} · ${d.src}"),
            FW.kv(listOfNotNull("زمان مبدأ TLE" to V121.dt(t.epochMs), "سن داده" to "${FT.num(abs(age), 1)} روز ${if (age < 0) "(پیش‌بینی آینده)" else ""}",
                d.now?.let { "اکنون بالای" to "${V121.lat(it.latDeg)} · ${V121.lon(it.lonDeg)} · ارتفاع ${V121.km(it.heightKm)}" },
                d.now?.let { "از ${c.name}" to "ارتفاع ${V121.deg(it.altDeg, 1)} · سمت ${V121.deg(it.azDeg, 0)} · فاصله ${V121.km(it.rangeKm)}" }), rowH = 34f),
            FW.note(if (abs(age) > 3) "هشدار: TLE بیش از ۳ روز فاصله دارد؛ زمان گذرها ممکن است چند دقیقه خطا داشته باشد (ایستگاه‌ها مانور مداری هم می‌کنند)." else "TLE تازه است؛ خطای معمول کمتر از یک دقیقه در زمان گذر.", 1, if (abs(age) > 3) Theme.RED else Theme.TEXT3),
            Button("به‌روزرسانی TLE (اینترنت)", "globe", false) { Feat.bg("tle") { tleFor(SATS[sel].first, true) }; data.load("r${Feat.now}", true, { root }) { val (tt, src) = tleFor(SATS[sel].first, true); if (tt == null) D(null, src, emptyList(), null) else { val s = Sgp4(tt); D(tt, src, s.passes(V121.obs(), Feat.now, Feat.now + 7L * 86_400_000L), s.look(Feat.now, V121.obs())) } } },
            V121.tag(V121.Kind.ONLINE, "SGP4 (Vallado 2006، WGS-72) روی TLE؛ دید: ماهواره در نور خورشید و خورشید ناظر زیر −۶°", "CelesTrak / NORAD (پشتیبان: tle.ivanstanojevic.me)", "سنجیده با مجموعه‌ی آزمون Vallado: کمتر از ۱ متر"))
        val vis = d.passes
        out += FW.card(FW.title("گذرهای ۷ روز آینده (بالای ۱۰°)", "${Fa.d(vis.count { it.visible })} گذر دیدنی با چشم از ${Fa.d(vis.size)}"),
            if (vis.isEmpty()) FW.note("در هفت روز آینده گذری بالای ۱۰° نیست.") else FW.kv(vis.map { p ->
                (if (p.visible) "★ " else "") + V121.dt(p.rise.ms) to "اوج ${FT.hm(p.max.ms)} · ارتفاع ${V121.deg(p.max.altDeg, 0)} · از ${Pages1209.dir(p.rise.azDeg)} به ${Pages1209.dir(p.set.azDeg)}${if (p.visible) " · ${p.maxMagHint}" else " · در سایه یا روز"}" }, rowH = 36f),
            V121.tag(V121.Kind.FORECAST, "پیش‌بینی بر پایه‌ی TLE؛ آسمان باید صاف باشد", "CelesTrak/NORAD"))
        return out
    }
}

/** v12.1 — observing conditions tonight (G226–G229, R19, A09, I02). Weather is online (Open-Meteo, 7Timer); the rest is computed. */
object Observe121 : P121() {
    class Hr(val ms: Long, val low: Double, val mid: Double, val high: Double, val tot: Double, val rh: Double, val wind: Double, val see: Int?, val tr: Int?, val score: ObsScore121.Result, val sunAlt: Double, val moonAlt: Double)
    class D(val hours: List<Hr>, val src: String, val at: Long, val err: String?)
    private val data = Async<D>()
    private fun obsKey(c: PlaceStore.Cur): String = "${c.id}|${FT.todayJdn()}|${V121.bortle}"
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>(); val c = PlaceStore.current
        out += FW.hero("کیفیت رصد امشب", "${c.name} · ابر سه لایه، seeing، ماه، آلودگی نوری", "eye", 0xFF66E0BD.toInt())
        out += FW.card(FW.title("آلودگی نوری محل (Bortle)", SkyDark121.ofClass(V121.bortle).fa), SelChips((1..9).map { Fa.d(it) }, V121.bortle - 1) { V121.s().put("sky.bortle", it + 1); data.load(obsKey(c), true, { root }) { load() }; refresh() },
            SkyDark121.ofClass(V121.bortle).let { b -> FW.note("حد قدر چشم: ${FT.num(b.nelmLo, 1)} تا ${FT.num(b.nelmHi, 1)} · SQM حدود ${FT.num(b.sqmLo, 2)} تا ${FT.num(b.sqmHi, 2)} mag/arcsec². نقشه‌ی جهانی آلودگی نوری آفلاین در برنامه نیست؛ رده را خودتان انتخاب کنید (مثلاً از lightpollutionmap.info).") },
            V121.tag(V121.Kind.REFERENCE, "انتخاب کاربر", SkyDark121.SRC))
        data.load(obsKey(c), root = { root }) { load() }   // review L5: same key as the Bortle chip → one fetch, not two
        val d = data.data ?: run { out += FW.note("در حال دریافت پیش‌بینی ابر و seeing…", 1); return out }
        if (d.hours.isEmpty()) { out += FW.errorCard("پیش‌بینی هوا در دسترس نیست", d.err ?: "اتصال اینترنت را بررسی کنید") { data.load(obsKey(c), true, { root }) { load() } }; return out }
        val best = d.hours.maxByOrNull { it.score.score }!!
        out += FW.card(FW.title("بهترین ساعت امشب: ${FT.hm(best.ms)}", "امتیاز ${FT.num(best.score.score, 1)} از ۱۰"),
            FW.kv(best.score.factors.map { "${it.name} (وزن ${FT.num(it.weight * 100, 0)}٪)" to "${it.value} → ${FT.num(it.score * 10, 1)}/۱۰" }, rowH = 32f),
            V121.tag(V121.Kind.FORECAST, "امتیاز وزن‌دار شفاف از عوامل بالا؛ ابر کامل امتیاز را به ۱ و روز روشن به ۲ محدود می‌کند", "Open-Meteo (ابر سه لایه، رطوبت، باد)، 7Timer ASTRO (seeing و شفافیت)، موتور همین برنامه (خورشید و ماه)", "پیش‌بینی هوا قطعی نیست", "دریافت ${Net121.ago(d.at)} از ${d.src}"))
        out += FW.card(FW.title("ساعت به ساعت", "ابر پایین/میانی/بالا · seeing · امتیاز"),
            Custom(150f) { g, w, h -> val n = d.hours.size; val bw = w / n
                for ((i, hr) in d.hours.withIndex()) { val x = w - (i + 1) * bw; val sh = (hr.score.score / 10 * (h - 30)).toFloat()
                    g.rrect(x + 2, h - 22 - sh, bw - 4, sh, 4f, C.mix(0xFFE5484D.toInt(), 0xFF2FBF71.toInt(), (hr.score.score / 10).toFloat()))
                    if (i % 2 == 0) g.text(Fa.two(FT.zdt(hr.ms).hour), x + bw / 2, h - 6f, 9.5f, Theme.TEXT3, 0) } },
            FW.kv(d.hours.map { hr -> FT.hm(hr.ms) to "ابر ${hr.low.roundToInt()}/${hr.mid.roundToInt()}/${hr.high.roundToInt()}٪ · seeing ${hr.see ?: "—"} · شفافیت ${hr.tr ?: "—"} · ماه ${V121.deg(hr.moonAlt, 0)} · ${FT.num(hr.score.score, 1)}" }, rowH = 30f))
        return out
    }
    private fun load(): D {
        val c = PlaceStore.current; val o = V121.obs()
        val url = "https://api.open-meteo.com/v1/forecast?latitude=${"%.3f".format(java.util.Locale.US, c.lat)}&longitude=${"%.3f".format(java.util.Locale.US, c.lon)}&hourly=cloud_cover,cloud_cover_low,cloud_cover_mid,cloud_cover_high,relative_humidity_2m,wind_speed_10m&forecast_hours=36&timeformat=unixtime&timezone=UTC"
        val g = Net121.get("obs121_${c.id}", 2 * 3_600_000L, listOf(url)) ?: return D(emptyList(), "", 0, "Open-Meteo پاسخ نداد")
        val t7 = Net121.get("7t_${c.id}", 6 * 3_600_000L, listOf("https://www.7timer.info/bin/astro.php?lon=${"%.2f".format(java.util.Locale.US, c.lon)}&lat=${"%.2f".format(java.util.Locale.US, c.lat)}&ac=0&unit=metric&output=json"))
        val j = Json.parse(g.text) as Map<*, *>; val h = j["hourly"] as Map<*, *>
        fun arr(k: String) = (h[k] as? List<*>)?.map { (it as? Number)?.toDouble() ?: Double.NaN } ?: emptyList()
        val tt = arr("time"); val lo = arr("cloud_cover_low"); val mi = arr("cloud_cover_mid"); val hi = arr("cloud_cover_high"); val to = arr("cloud_cover"); val rh = arr("relative_humidity_2m"); val wi = arr("wind_speed_10m")
        // 7Timer: 3-hourly from init (UTC "YYYYMMDDHH")
        val seeing = HashMap<Long, Pair<Int, Int>>()
        try { val tj = Json.parse(t7!!.text) as Map<*, *>; val init = tj["init"].toString()
            val i0 = java.time.LocalDateTime.of(init.substring(0, 4).toInt(), init.substring(4, 6).toInt(), init.substring(6, 8).toInt(), init.substring(8, 10).toInt(), 0).toInstant(java.time.ZoneOffset.UTC).toEpochMilli()
            for (e in tj["dataseries"] as List<*>) { val m = e as Map<*, *>; val tp = (m["timepoint"] as Number).toLong(); seeing[i0 + tp * 3_600_000L] = (m["seeing"] as Number).toInt() to (m["transparency"] as Number).toInt() } } catch (_: Throwable) {}
        val out = ArrayList<Hr>()
        for (i in tt.indices) { val ms = (tt[i] * 1000).toLong(); val sun = V121.horizontal(AB.SUN, ms, o).altitudeDeg; if (sun > -6) continue
            val moon = V121.horizontal(AB.MOON, ms, o).altitudeDeg; val il = Lunar.info(ms).illumination
            val sv = seeing.entries.minByOrNull { abs(it.key - ms) }?.takeIf { abs(it.key - ms) <= 90 * 60_000L }?.value
            out += Hr(ms, lo[i], mi[i], hi[i], to[i], rh[i], wi[i], sv?.first, sv?.second, ObsScore121.score(lo[i], mi[i], hi[i], to[i], rh[i], wi[i], sv?.first, sv?.second, sun, il, moon, V121.bortle), sun, moon)
            if (out.size >= 14) break }
        return D(out, g.source + if (t7 != null) " + 7timer.info" else "", g.atMs, null)
    }
}

/** v12.1 — space weather from NOAA SWPC (A07, I09, G330 Kp). Online, optional, off by default. */
object SpaceWeather121 : P121() {
    class D(val kp: List<Pair<String, Double>>, val wind: String?, val ssn: List<Pair<String, Double>>, val at: Long, val err: String?)
    private val data = Async<D>()
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += FW.hero("آب‌وهوای فضایی", "شاخص Kp، باد خورشیدی، لکه‌های خورشید · منبع آنلاین NOAA SWPC", "sun", 0xFFFFB13A.toInt())
        val on = V121.s().bool("swx.on", false)
        out += FW.card(ListItem("دریافت آنلاین از NOAA", "پیش‌فرض خاموش؛ فقط با اجازه‌ی شما به اینترنت وصل می‌شود", "globe", Theme.accent, trailing = Switch(on) { V121.s().put("swx.on", it); refresh() }))
        if (!on) { out += FW.note("دریافت خاموش است. پیش‌بینی شفق قطبی، طوفان ژئومغناطیسی و چرخه‌ی خورشیدی فقط آنلاین در دسترس است.", 1); return out }
        data.load("swx${FT.todayJdn()}", root = { root }) {
            val k = Net121.get("swx_kp", 3_600_000L, listOf("https://services.swpc.noaa.gov/products/noaa-planetary-k-index.json"))
            val w = Net121.get("swx_wind", 1_800_000L, listOf("https://services.swpc.noaa.gov/products/summary/solar-wind-speed.json"))
            val s = Net121.get("swx_ssn", 86_400_000L, listOf("https://services.swpc.noaa.gov/json/solar-cycle/observed-solar-cycle-indices.json"))
            if (k == null) D(emptyList(), null, emptyList(), 0, "NOAA پاسخ نداد") else {
                val kp = (Json.parse(k.text) as List<*>).mapNotNull { (it as? Map<*, *>)?.let { m -> m["time_tag"].toString() to ((m["Kp"] as? Number)?.toDouble() ?: return@mapNotNull null) } }.takeLast(24)
                val ws = try { ((Json.parse(w!!.text) as List<*>)[0] as Map<*, *>)["proton_speed"].toString() } catch (_: Throwable) { null }
                val sn = try { (Json.parse(s!!.text) as List<*>).mapNotNull { (it as? Map<*, *>)?.let { m -> m["time-tag"].toString() to ((m["ssn"] as? Number)?.toDouble() ?: return@mapNotNull null) } }.takeLast(36) } catch (_: Throwable) { emptyList() }
                D(kp, ws, sn, k.atMs, null) }
        }
        val d = data.data ?: run { out += FW.note("در حال دریافت…", 1); return out }
        if (d.err != null) { out += FW.errorCard("داده‌ی NOAA در دسترس نیست", d.err) { data.load("r${Feat.now}", true, { root }) { D(emptyList(), null, emptyList(), 0, "NOAA پاسخ نداد") } }; return out }
        val last = d.kp.lastOrNull()
        val g = last?.second?.let { when { it >= 9 -> "G5 (بسیار شدید)"; it >= 8 -> "G4 (شدید)"; it >= 7 -> "G3 (قوی)"; it >= 6 -> "G2 (متوسط)"; it >= 5 -> "G1 (ضعیف)"; else -> "بدون طوفان" } }
        out += FW.card(FW.title("شاخص Kp سیاره‌ای", "${last?.first ?: ""} UTC · $g"),
            Custom(120f) { gg, w, h -> val n = d.kp.size; val bw = w / max(n, 1)
                for ((i, p) in d.kp.withIndex()) { val v = p.second; val bh = (v / 9 * (h - 16)).toFloat(); val x = w - (i + 1) * bw
                    gg.rect(x + 1, h - 14 - bh, bw - 2, bh, if (v >= 5) 0xFFE5484D.toInt() else if (v >= 4) 0xFFE8C547.toInt() else 0xFF2FBF71.toInt()) } },
            FW.kv(listOfNotNull(last?.let { "Kp اکنون" to FT.num(it.second, 2) }, d.wind?.let { "سرعت باد خورشیدی" to "$it کیلومتر بر ثانیه" },
                "شفق قطبی از ایران" to if ((last?.second ?: 0.0) >= 8.5) "در طوفان‌های بسیار شدید (Kp ۹) گاهی در شمال ایران گزارش شده" else "دیده نمی‌شود (برای عرض ۳۰ تا ۴۰ درجه Kp حدود ۹ لازم است)"), rowH = 32f),
            V121.tag(V121.Kind.ONLINE, "اندازه‌گیری ایستگاه‌های مغناطیسی (Kp سه‌ساعته) و ماهواره‌ی DSCOVR/ACE", "NOAA Space Weather Prediction Center", "", "دریافت ${Net121.ago(d.at)}"))
        if (d.ssn.isNotEmpty()) out += FW.card(FW.title("عدد لکه‌های خورشیدی (ماهانه)", "سه سال اخیر · چرخه‌ی ۲۵"),
            FW.kv(d.ssn.takeLast(6).reversed().map { it.first to FT.num(it.second, 1) }, rowH = 30f),
            V121.tag(V121.Kind.ONLINE, "عدد لکه‌ی بین‌المللی (SILSO) گردآوری NOAA", "NOAA SWPC / SILSO"))
        return out
    }
}
