package ir.nojum.calendar.gfx.ui

import ir.nojum.calendar.astro.Body as ABody
import ir.nojum.calendar.astro.Ephemeris
import ir.nojum.calendar.astro.Observer
import ir.nojum.calendar.astro.RiseSet
import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.gfx.data.Providers
import kotlin.math.*

/**
 * v13 sky art shared by the home tiles, the day page and the sky tab: a cached starfield, the photoreal Earth (day/night,
 * city lights, clouds, glint, atmosphere) and Moon (true bright-limb angle) rendered by [Globe] off the UI thread, smooth
 * anti-aliased orbit rings, planet spheres with rings.
 */
object SkyArt {
    /** Deterministic starfield (cached layer per size): ~1 star per 900 dp², magnitude-weighted sizes, a few tinted ones. */
    fun starfield(g: G2, w: Float, h: Float, seed: Int, density: Float = 1f) {
        g.exact { e -> e.cached("gcsf$seed|${w.toInt()}x${h.toInt()}|$density", 0f, 0f, w, h) { c ->
            val r = java.util.Random(seed * 7919L + 13); val n = (w * h / 900f * density).toInt().coerceIn(20, 900)
            for (i in 0 until n) { val x = r.nextFloat() * w; val y = r.nextFloat() * h; val m = r.nextFloat().pow(3f)
                val col = when (r.nextInt(9)) { 0 -> 0xFFB9D4FF.toInt(); 1 -> 0xFFFFE3C2.toInt(); else -> 0xFFFFFFFF.toInt() }
                val rr = .35f + 1.25f * m; c.circle(x, y, rr, C.a(col, .35f + .6f * m))
                if (m > .82f && !Ui.lite) c.radial(x, y, rr * 4f, intArrayOf(C.a(col, .22f), C.a(col, 0f))) }
        } }
    }

    private var limbKey = -1L; private var limbVal = 0.0
    /** Screen angle of the Moon's bright limb (0 = right, 90 = up) for north up / east left, from the true position angle χ. */
    fun moonLimbDeg(now: Long, waxing: Boolean): Double {
        val k = now / 600_000L; if (k == limbKey) return limbVal
        val v = try { val s = Ephemeris.position(ABody.SUN, now, false); val m = Ephemeris.position(ABody.MOON, now, false)
            val a0 = Math.toRadians(s.raDeg); val d0 = Math.toRadians(s.decDeg); val a = Math.toRadians(m.raDeg); val d = Math.toRadians(m.decDeg)
            val chi = atan2(cos(d0) * sin(a0 - a), sin(d0) * cos(d) - cos(d0) * sin(d) * cos(a0 - a))
            Math.toDegrees(atan2(cos(chi), -sin(chi)))
        } catch (_: Throwable) { if (waxing) 0.0 else 180.0 }
        limbKey = k; limbVal = v; return v
    }

    /** Photoreal Moon disc at (cx, cy) radius r. */
    fun moon(g: G2, cx: Float, cy: Float, r: Float, now: Long, illum: Double, waxing: Boolean, glow: Boolean = false, limbDeg: Double = moonLimbDeg(now, waxing), slot: String = "") {
        val px = (r * 2 * Ui.pxPerDp).toInt().coerceIn(16, 1400)
        val ib = (illum * 200).roundToInt(); val lb = (limbDeg / 3).roundToInt()
        if (glow && !Ui.lite) g.exact { e -> e.radial(cx, cy, r * 1.5f, intArrayOf(C.a(0xFFDDE4F5.toInt(), .10f + .12f * illum.toFloat()), C.a(0xFFDDE4F5.toInt(), 0f))) }
        val ok = g.async("moon$slot$px|$ib|$lb", px, px, cx - r, cy - r, 2 * r, 2 * r) {
            val tex = TexPix.load("tex/moon.webp", TexPix.widthFor(px)) ?: return@async null
            val sd = Globe.moonSun(ib / 200.0, lb * 3.0); Globe.moon(px, tex, sd[0], sd[1], sd[2])
        }
        if (!ok) g.exact { e -> e.circle(cx, cy, r, 0xFF2A2C33.toInt()) }
    }

    /** Photoreal Earth seen from above (lat, lon) with the real terminator (sub-solar point now), 10-minute buckets. */
    fun earth(g: G2, cx: Float, cy: Float, r: Float, now: Long, lat: Double, lon: Double) {
        val discK = .86f; val R = r / discK
        val px = (R * 2 * Ui.pxPerDp).toInt().coerceIn(32, 1500)
        val bucket = now / 600_000L; val vLat = (lat * .55).roundToInt(); val vLon = lon.roundToInt()
        val ok = g.async("earth$px|$bucket|$vLat|$vLon", px, px, cx - R, cy - R, 2 * R, 2 * R) {
            val tw = TexPix.widthFor((px * discK).toInt())
            val day = TexPix.load("tex/earth_day.webp", tw) ?: return@async null
            val night = TexPix.load("tex/earth_night.webp", tw); val clouds = TexPix.load("tex/earth_clouds.webp", tw); val spec = TexPix.load("tex/earth_spec.webp", 1024)
            val ss = try { Providers.earthSun.subsolar(bucket * 600_000L + 300_000L) } catch (_: Throwable) { doubleArrayOf(0.0, 0.0) }
            Globe.earth(px, vLat.toDouble(), vLon.toDouble(), ss[0], ss[1], day, night, clouds, spec, discK)
        }
        if (!ok) g.exact { e -> e.circle(cx, cy, r, 0xFF16304F.toInt()) }
    }

    /** +1 when the Sun is up at the user's place now, −1 otherwise (from the subsolar point; no ephemeris call per frame). */
    fun sunAltitudeSign(app: NojumApp, now: Long): Int {
        val ss = try { Providers.earthSun.subsolar(now) } catch (_: Throwable) { return 1 }
        val la = Math.toRadians(app.s.lat.toDouble()); val lo = Math.toRadians(app.s.lon.toDouble()); val sa = Math.toRadians(ss[0]); val so = Math.toRadians(ss[1])
        return if (sin(la) * sin(sa) + cos(la) * cos(sa) * cos(lo - so) > -0.0145) 1 else -1
    }

    /** Anti-aliased elliptical orbit: back half (dim) or front half (bright), fading toward the limbs. */
    fun orbit(g: G2, cx: Float, cy: Float, rx: Float, ry: Float, tiltDeg: Float, front: Boolean, color: Int, sw: Float = 1.6f) {
        g.exact { e ->
            e.save(); e.translate(cx, cy); e.rotate(tiltDeg)
            val n = 64; val a0 = if (front) 0.0 else PI
            var px = 0f; var py = 0f
            for (i in 0..n) { val a = a0 + PI * i / n; val x = (rx * cos(a)).toFloat(); val y = (ry * sin(a)).toFloat()
                if (i > 0) { val k = sin(PI * i / n).toFloat(); val al = if (front) .25f + .65f * k else .10f + .22f * k
                    e.line(px, py, x, y, sw, C.a(color, al), true) }
                px = x; py = y }
            e.restore()
        }
    }

    /** Planet sphere (texture lit from [lightDeg]) with Saturn's rings drawn behind / in front. */
    fun planet(g: G2, tex: String, cx: Float, cy: Float, r: Float, saturn: Boolean) {
        if (saturn) ring(g, cx, cy, r, false)
        g.planet(tex, cx, cy, r, 200f, .94f)
        if (saturn) ring(g, cx, cy, r, true)
    }
    private fun ring(g: G2, cx: Float, cy: Float, r: Float, front: Boolean) {
        g.exact { e -> e.save(); e.translate(cx, cy); e.rotate(-16f); e.scale(1f, .3f)
            val a0 = if (front) 0f else 180f
            e.strokeArc(0f, 0f, r * 1.95f, a0, 180f, r * .32f, 0x66B8A27A, false)
            e.strokeArc(0f, 0f, r * 1.62f, a0, 180f, r * .30f, 0xB0E2D2A8.toInt(), false)
            e.strokeArc(0f, 0f, r * 1.36f, a0, 180f, r * .14f, 0x55C9B58C, false)
            e.restore() }
    }
}

/** Off-thread sky data for the sky tab (planet rise/set, Moon rise/set, the month's phases, upcoming events).
 *  v13.1.2 (sky freeze): staged — the fast part (planets, Moon, phases with their illumination) is published first and the slow
 *  75-day event scan follows; a failed run is not retried in a loop (one attempt per key per minute); nothing is computed in draw. */
object SkyData {
    class Planet(val name: String, val tex: String, val rise: Long?, val set: Long?, val up: Boolean, val saturn: Boolean)
    /** One phase of the strip: time, name, illuminated fraction, waxing. */
    class Phase(val ms: Long, val name: String, val illum: Double, val waxing: Boolean)
    class Data(val day: Int, val planets: List<Planet>, val moonRise: Long?, val moonSet: Long?, val phases: List<Pair<Long, String>>, val events: List<Pair<Long, String>>?,
               val phaseInfo: List<Phase> = emptyList())
    @Volatile var data: Data? = null
    @Volatile private var busy = -1
    @Volatile private var triedKey = -1; @Volatile private var triedAt = 0L
    private val PL = listOf(ABody.MERCURY to "tex/mercury.webp", ABody.VENUS to "tex/venus.webp", ABody.MARS to "tex/mars.webp", ABody.JUPITER to "tex/jupiter.webp", ABody.SATURN to "tex/saturn.webp")
    /** Current data for [jdn] or null; starts the background computation once per day/place. */
    fun get(app: NojumApp, jdn: Int): Data? {
        val d = data; val key = jdn * 31 + (app.s.lat * 10).toInt() * 7 + (app.s.lon * 10).toInt()
        if (d != null && d.day == key && d.events != null) return d
        if (busy == key) return d?.takeIf { it.day == key }
        if (triedKey == key && System.currentTimeMillis() - triedAt < 60_000L) return d?.takeIf { it.day == key }
        busy = key; triedKey = key; triedAt = System.currentTimeMillis()
        val lat = app.s.lat.toDouble(); val lon = app.s.lon.toDouble(); val elev = app.s.kv.float("place.elev", 0f).toDouble(); val zone = DayCache.zone(app.s); val now = app.nowMs()
        Thread({
            try {
                val obs = Observer(lat, lon, elev)
                val g = CalMath.jdnToGregorian(jdn); val date = java.time.LocalDate.of(g[0], g[1], g[2])
                val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
                // «tonight»: from local noon to the next noon
                val n0 = start + 12 * 3_600_000L; val n1 = n0 + 24 * 3_600_000L
                val pl = PL.map { (b, t) -> val rs = try { RiseSet.inWindow(b, n0, n1, obs) } catch (_: Throwable) { null }
                    val up = try { RiseSet.horizontal(b, now, obs, true).altitudeDeg > 0 } catch (_: Throwable) { false }
                    Planet(b.fa, t, rs?.rise, rs?.set, up, b == ABody.SATURN) }
                val mrs = try { RiseSet.of(ABody.MOON, date, zone, obs) } catch (_: Throwable) { null }
                val ph = try { ir.nojum.calendar.astro.Lunar.phases(start - 2 * 86_400_000L, start + 34 * 86_400_000L).map { it.epochMs to it.type.fa } } catch (_: Throwable) { emptyList() }
                val pi = ph.map { p -> val inf = try { ir.nojum.calendar.astro.Lunar.info(p.first) } catch (_: Throwable) { null }
                    Phase(p.first, p.second, inf?.illumination ?: .5, (inf?.elongationLonDeg ?: 90.0) < 180.0) }
                data = Data(key, pl, mrs?.rise, mrs?.set, ph, null, pi)
                Ui.cacheGen++; Ui.frame(); Ui.poke?.invoke()
                val ev = try { ir.nojum.calendar.astro.Events121.generate(start, start + 75 * 86_400_000L, obs,
                    setOf(ir.nojum.calendar.astro.EvCat.SOLAR, ir.nojum.calendar.astro.EvCat.ECLIPSE, ir.nojum.calendar.astro.EvCat.METEOR, ir.nojum.calendar.astro.EvCat.LUNAR))
                    .filter { it.importance >= 2 }.sortedBy { it.peakMs }.take(8).map { it.peakMs to it.title } } catch (_: Throwable) { emptyList() }
                data = Data(key, pl, mrs?.rise, mrs?.set, ph, ev, pi)
            } catch (_: Throwable) {} finally { busy = -1 }
            Ui.cacheGen++; Ui.frame(); Ui.poke?.invoke()
        }, "nj-sky").apply { isDaemon = true; priority = Thread.MIN_PRIORITY }.start()
        return d?.takeIf { it.day == key }
    }
}

/** v13 sky tab (f6): photoreal Earth with the Moon on its orbit, today's Sun & Moon, the month's phases, planets tonight,
 *  upcoming events and every 3D / astronomy page. */
object Sky13 {
    private val NIGHT = 0xFF05070C.toInt()
    fun build(app: NojumApp): MutableList<Node> {
        val s = app.s; val t = app.today; val today = DayCache.todayJdn(s, app.nowMs())
        val out = ArrayList<Node>()
        out += hero(app, today)
        out += sunMoon(app, t)
        out += phaseStrip(app, today)
        out += planets(app, today)
        out += events(app, today)
        out += scenes(app)
        // v13.1: every astronomy page lives here (merged groups), not in Tools
        out += ListCard(ToolsScreen.rows(app, ToolsScreen.SKY13), "ابزارهای نجوم")
        return out
    }

    private fun hero(app: NojumApp, jdn: Int): Node = cachedTile("skyhero", 430f, { NIGHT }, { app.host.openScene("solar") }, { "$jdn" }) { g, w, h ->
        val now = app.nowMs(); val t = app.today
        SkyArt.starfield(g, w, h, 21, 1.4f)
        val r = minOf(w * .29f, 140f); val cx = w / 2; val cy = 238f
        val mi = try { ir.nojum.calendar.astro.Lunar.info(now) } catch (_: Throwable) { null }
        val el = Math.toRadians(mi?.elongationLonDeg ?: (t.moonAgeDays / 29.53 * 360.0)).toFloat()
        // the Sun lies toward the screen right in this view; the Moon sits on the NEAR half of its orbit at half its elongation
        // (new Moon → right end, full → front, old Moon → left end), so it is always visible and its lit side faces the Sun
        val rx = minOf(r * 1.6f, w / 2 - 22f); val ry = rx * .26f; val tilt = -12f
        val ta = Math.toRadians(tilt.toDouble()).toFloat()
        val th = -el / 2f; val ox = rx * cos(th); val oy = -ry * sin(th)   // screen y down: −sin(θ) ≥ 0 → front (lower) half
        val mx = cx + ox * cos(ta) - oy * sin(ta); val my = cy + ox * sin(ta) + oy * cos(ta)
        val behind = false
        val mr = r * .2f
        SkyArt.orbit(g, cx, cy, rx, ry, tilt, false, 0xFFAFC8FF.toInt())
        if (behind) SkyArt.moon(g, mx, my, mr, now, t.moonIllum, t.moonWaxing)
        SkyArt.earth(g, cx, cy, r, now, app.s.lat.toDouble(), app.s.lon.toDouble())
        SkyArt.orbit(g, cx, cy, rx, ry, tilt, true, 0xFFC9DAFF.toInt(), 1.8f)
        // v13.1: in this diorama the Sun is toward the screen right → the Moon's bright limb faces right, with the TRUE illuminated
        // fraction (the same % as the card below; was lit by the sky position angle and read as «full»)
        if (!behind) SkyArt.moon(g, mx, my, mr, now, t.moonIllum, t.moonWaxing, limbDeg = 0.0)
        g.exact { e ->
            e.gradRRect(0f, 0f, w, 110f, 0f, 0f, 0f, 0f, 110f, intArrayOf(C.a(NIGHT, .85f), C.a(NIGHT, 0f)))
            e.text(Fa.weekdays[CalMath.weekdaySat0(jdn)], w / 2, 30f, M3.T.TITLE_M, 0xFFE3E6F0.toInt(), 0, 1)
            e.textFit(Tri.fmt(app.s, 0, jdn), w / 2, 66f, w - 40f, M3.T.HEADLINE_L, 0xFFFFFFFF.toInt(), 0, 2)
            e.gradRRect(0f, h - 70f, w, 70f, 0f, 0f, h - 70f, 0f, h, intArrayOf(C.a(NIGHT, 0f), C.a(NIGHT, .8f)))
            e.textFit("نمای فعلی آسمان · لمس برای منظومه‌ی سه‌بعدی", w / 2, h - 26f, w - 40f, M3.T.LABEL_L, 0xFFD5DAE8.toInt(), 0, 1)
        }
    }

    private fun sunMoon(app: NojumApp, t: ir.nojum.calendar.gfx.data.TodayInfo): Node = cachedTile("skysm", 196f, onTap = { openOr(app, "moonring", "ماه") }, key = { if (SkyData.get(app, DayCache.todayJdn(app.s, app.nowMs())) == null) null else "d" }) { g, w, h ->
        val m = M3.c; val now = app.nowMs(); val d = SkyData.get(app, DayCache.todayJdn(app.s, now))
        g.exact { e -> e.textFit("امروز · خورشید و ماه", w - 18f, 30f, w - 36f, M3.T.TITLE_M, m.onSurface, 1, 2) }
        // sun disc
        g.exact { e -> if (!Ui.lite) e.radial(52f, 92f, 44f, intArrayOf(C.a(m.sunGlow, .45f), C.a(m.sunGlow, 0f))); e.circle(52f, 92f, 24f, 0xFFFFB300.toInt()); e.circle(52f, 92f, 19f, 0xFFFFD54F.toInt()) }
        SkyArt.moon(g, 118f, 92f, 26f, now, t.moonIllum, t.moonWaxing)
        val z = DayCache.zone(app.s)
        fun hm(ms: Long?) = if (ms == null) "—" else java.time.Instant.ofEpochMilli(ms).atZone(z).let { Fa.time(it.hour, it.minute) }
        g.exact { e ->   // v13.1.7: each line wraps to a second line instead of dropping its tail (sunset, moonset, «٪ روشن» were cut)
            val cw = w - 170f
            val ls = listOf("خورشید: طلوع ${minToFa(t.sunrise)} · غروب ${minToFa(t.sunset)}" to m.onSurfaceVariant,
                "ماه: ${if (d == null) "…" else "طلوع ${hm(d.moonRise)} · غروب ${hm(d.moonSet)}"}" to m.onSurfaceVariant,
                "${t.moonPhaseName.substringBefore(" (")} · ${Fa.d((t.moonIllum * 100).roundToInt())}٪ روشن" to m.primary)
            val gap = 6f; val tot = ls.sumOf { (tx, _) -> e.textBlock(tx, w - 18f, 0f, cw, M3.T.BODY_M, 0, 1, 1, 2, draw = false).toDouble() }.toFloat() + gap * 2
            var y = 46f + ((h - 54f) - tot).coerceAtLeast(0f) / 2
            for ((tx, col) in ls) y += e.textBlock(tx, w - 18f, y, cw, M3.T.BODY_M, col, 1, 1, 2) + gap
        }
    }

    private fun phaseStrip(app: NojumApp, today: Int): Node = cachedTile("skyph", 168f, onTap = { openOr(app, "moonring", "ماه") }, key = { if (SkyData.get(app, today) == null) null else "$today" }) { g, w, h ->
        val m = M3.c; val d = SkyData.get(app, today); val z = DayCache.zone(app.s)
        g.exact { e -> e.textFit("تقویم فاز ماه", w - 18f, 30f, w - 36f, M3.T.TITLE_M, m.onSurface, 1, 2) }
        val ph = d?.phaseInfo?.filter { it.ms > app.nowMs() - 3 * 86_400_000L }?.take(4) ?: emptyList()
        if (ph.isEmpty()) { val cw0 = (w - 20f) / 4; for (i in 0 until 4) Paint13.shimmer(g, w - 10f - (i + .5f) * cw0 - 24f, 54f, 48f, 48f, 24f); Paint13.shimmer(g, 20f, 116f, w - 40f, 14f, 7f); return@cachedTile }
        val cw = (w - 20f) / ph.size
        for ((i, p) in ph.withIndex()) {
            val cx = w - 10f - (i + .5f) * cw
            val il = p.illum; val wax = p.waxing   // v13.1.2: computed off the UI thread in SkyData (was a per-phase lunar computation in draw)
            SkyArt.moon(g, cx, 78f, 24f, p.ms, il, wax, limbDeg = if (wax) 0.0 else 180.0, slot = "p$i")
            val zd = java.time.Instant.ofEpochMilli(p.ms).atZone(z); val jd = CalMath.jdnOfMillis(p.ms, zd.offset.totalSeconds / 60)
            val dd = Tri.ymd(app.s, 0, jd)
            g.exact { e -> e.textFit("${Fa.d(dd[2])} ${Fa.months[dd[1] - 1]}", cx, 122f, cw - 6f, M3.T.LABEL_M, m.onSurface, 0, 1)
                e.textFit(p.name.substringBefore(" ("), cx, 144f, cw - 6f, M3.T.LABEL_S, m.onSurfaceVariant, 0, 0) }
        }
    }

    private fun planets(app: NojumApp, today: Int): Node = cachedTile("skypl", 70f + 5 * 62f, onTap = { app.host.openScene("solar") }, key = { if (SkyData.get(app, today)?.planets == null) null else "$today" }) { g, w, h ->
        val m = M3.c; val d = SkyData.get(app, today); val z = DayCache.zone(app.s)
        fun hm(ms: Long?) = if (ms == null) "—" else java.time.Instant.ofEpochMilli(ms).atZone(z).let { Fa.time(it.hour, it.minute) }
        g.exact { e -> e.textFit("سیارات امشب", w - 18f, 32f, w - 36f, M3.T.TITLE_M, m.onSurface, 1, 2) }
        val list = d?.planets
        if (list == null) { for (i in 0 until 5) { val y = 62f + i * 62f + 31f; Paint13.shimmer(g, 26f, y - 18f, 36f, 36f, 18f); Paint13.shimmer(g, 90f, y - 8f, w - 108f, 16f, 8f) }; return@cachedTile }
        for ((i, p) in list.withIndex()) {
            val y = 62f + i * 62f + 31f
            if (i > 0) g.exact { e -> e.rect(18f, y - 31f, w - 36f, 1f, m.outlineVariant) }
            SkyArt.planet(g, p.tex, 44f, y, if (p.saturn) 15f else 18f, p.saturn)
            g.exact { e ->
                e.textFit(p.name, w - 18f, y - 9f, 90f, M3.T.TITLE_S, m.onSurface, 1, 2)
                e.textFit(if (p.up) "اکنون بالای افق" else "زیر افق", w - 18f, y + 13f, 110f, M3.T.LABEL_M, if (p.up) m.primary else Theme.TEXT3, 1, 0)
                val txt = "طلوع ${hm(p.rise)}  ·  غروب ${hm(p.set)}"
                e.textFit(txt, w - 140f, y, w - 220f, M3.T.BODY_M, m.onSurfaceVariant, 1, 1)
            }
        }
    }

    private fun events(app: NojumApp, today: Int): Node = cachedTile("skyev", 70f + 4 * 34f, onTap = { openOr(app, "events", "رویدادهای نجومی") }, key = { if (SkyData.get(app, today)?.events == null) null else "$today" }) { g, w, h ->
        val m = M3.c; val d = SkyData.get(app, today); val z = DayCache.zone(app.s)
        g.exact { e -> e.textFit("رویدادهای آتی", w - 18f, 32f, w - 36f, M3.T.TITLE_M, m.onSurface, 1, 2)
            val ev = d?.events
            if (ev == null) { for (i in 0 until 4) Paint13.shimmer(e, 18f, 62f + i * 34f, w - 36f, 16f, 8f); return@exact }
            if (ev.isEmpty()) { e.text("رویداد مهمی در دو ماه آینده نیست", w / 2, 100f, M3.T.BODY_M, Theme.TEXT3, 0, 0); return@exact }
            for ((i, p) in ev.take(4).withIndex()) { val y = 70f + i * 34f
                val zd = java.time.Instant.ofEpochMilli(p.first).atZone(z); val dd = Tri.ymd(app.s, 0, CalMath.jdnOfMillis(p.first, zd.offset.totalSeconds / 60))
                val ds = "${Fa.d(dd[2])} ${Fa.months[dd[1] - 1]}:"; val dw = e.textWidth(ds, M3.T.BODY_M, 2)
                e.text(ds, w - 18f, y, M3.T.BODY_M, m.tertiary, 1, 2)
                e.textFit(p.second, w - 26f - dw, y, w - 44f - dw, M3.T.BODY_M, m.onSurface, 1, 0) }
        }
    }

    private fun scenes(app: NojumApp): Node {
        fun sc(title: String, tex: String, id: String, saturn: Boolean = false) = cachedTile("skysc$id", 132f, onTap = { app.host.openScene(id) }) { g, w, h ->
            g.exact { e -> e.rrect(0f, 0f, w, h, 0f, NIGHT) }
            SkyArt.starfield(g, w, h, title.length, .8f)
            if (id == "earth") SkyArt.earth(g, w / 2, 56f, 34f, app.nowMs(), app.s.lat.toDouble(), app.s.lon.toDouble())
            else if (id == "moon") SkyArt.moon(g, w / 2, 56f, 34f, app.nowMs(), app.today.moonIllum, app.today.moonWaxing)
            else SkyArt.planet(g, tex, w / 2, 56f, if (saturn) 22f else 32f, saturn)
            g.exact { e -> e.textFit(title, w / 2, h - 22f, w - 12f, M3.T.LABEL_L, 0xFFE8EAF2.toInt(), 0, 2) }
        }
        return TileRow(listOf(sc("منظومه", "tex/saturn.webp", "solar", true), sc("ماه", "tex/moon.webp", "moon"), sc("زمین", "tex/earth_day.webp", "earth"), sc("آسمان", "tex/jupiter.webp", "sky")), gap = 10f)
    }
}
