package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.astro.Ephemeris
import ir.nojum.calendar.astro.Lunar
import ir.nojum.calendar.astro.Observer
import ir.nojum.calendar.astro.PhaseType
import ir.nojum.calendar.astro.RiseSet
import ir.nojum.calendar.astro.Twilight
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.ikh.Quality
import ir.nojum.calendar.ikh.Zodiac
import kotlin.math.*
import ir.nojum.calendar.astro.Body as AB

/** Day data for the sun scene. */
class SunDayInfo(val jdn: Int, val rise: Long?, val set: Long?, val noon: Long?, val noonAlt: Double, val tw: Twilight,
                 val golden: Pair<Long?, Long?>, val goldenEve: Pair<Long?, Long?>, val riseAz: Double, val setAz: Double, val path: List<Triple<Long, Double, Double>>)

object SunCalc {
    private val cache = HashMap<String, SunDayInfo>()
    fun obs(): Observer { val c = PlaceStore.current; return Observer(c.lat, c.lon, c.elev) }
    fun day(jdn: Int): SunDayInfo {
        val c = PlaceStore.current; val key = "$jdn|${c.lat}|${c.lon}|${FT.zone()}"
        synchronized(cache) { cache[key]?.let { return it } }
        val z = FT.zone(); val d = FT.localDate(jdn); val o = obs()
        val r = RiseSet.of(AB.SUN, d, z, o); val tw = RiseSet.twilight(d, z, o)
        val g1 = RiseSet.sunAltitudeTime(d, z, o, 6.0, true); val g0 = RiseSet.sunAltitudeTime(d, z, o, -4.0, true)
        val e1 = RiseSet.sunAltitudeTime(d, z, o, 6.0, false); val e0 = RiseSet.sunAltitudeTime(d, z, o, -4.0, false)
        val m0 = FT.midnight(jdn, z)
        val path = (0..96).map { k -> val t = m0 + k * 15 * 60_000L; val hz = RiseSet.horizontal(AB.SUN, t, o); Triple(t, hz.azimuthDeg, hz.altitudeDeg) }
        val res = SunDayInfo(jdn, r.rise, r.set, r.transit, r.transitAltitudeDeg, tw, g0 to g1, e1 to e0, r.riseAzimuthDeg, r.setAzimuthDeg, path)
        synchronized(cache) { if (cache.size > 60) cache.clear(); cache[key] = res }
        return res
    }
}

/** Painter of a horizon landscape with a sky that follows the real solar altitude. */
object Sky {
    private val ridges: List<FloatArray> = (0 until 3).map { L -> val r = java.util.Random(31L + L * 7); FloatArray(41) { r.nextFloat() } }
    /** Sky colours (top, horizon) for a solar altitude. */
    fun colors(alt: Double): IntArray {
        val stops = listOf(
            -90.0 to intArrayOf(0xFF03040C.toInt(), 0xFF080A1A.toInt()),
            -18.0 to intArrayOf(0xFF04061A.toInt(), 0xFF0E1236.toInt()),
            -12.0 to intArrayOf(0xFF0A0F33.toInt(), 0xFF27306A.toInt()),
            -6.0 to intArrayOf(0xFF16215A.toInt(), 0xFFB0577A.toInt()),
            -1.0 to intArrayOf(0xFF2B3D86.toInt(), 0xFFFF8A4C.toInt()),
            3.0 to intArrayOf(0xFF3D63B8.toInt(), 0xFFFFB25E.toInt()),
            8.0 to intArrayOf(0xFF3E7FD6.toInt(), 0xFFFFD39A.toInt()),
            20.0 to intArrayOf(0xFF2F7FE0.toInt(), 0xFF9CCBF5.toInt()),
            90.0 to intArrayOf(0xFF1E6FD8.toInt(), 0xFF8EC6F7.toInt()))
        for (i in 0 until stops.size - 1) { val (a0, c0) = stops[i]; val (a1, c1) = stops[i + 1]
            if (alt <= a1) { val t = ((alt - a0) / (a1 - a0)).toFloat().coerceIn(0f, 1f); return intArrayOf(C.mix(c0[0], c1[0], t), C.mix(c0[1], c1[1], t)) } }
        return stops.last().second
    }

    /** Full scene: [t] instant shown; az range 45..315 maps to the width (east left, west right). */
    fun scene(g: G2, w: Float, h: Float, t: Long, info: SunDayInfo, showPath: Boolean = true, moon: Boolean = true) {
        val o = SunCalc.obs()
        val sun = RiseSet.horizontal(AB.SUN, t, o)
        val hy = h * .70f
        fun X(az: Double): Float { val south = o.latDeg >= 0; var a = if (south) az else (az + 180) % 360
            return (w * ((a - 45.0) / 270.0)).toFloat() }
        fun Y(alt: Double): Float = (hy - 14f - (alt / 60.0) * (hy - 40f)).toFloat()
        val sk = colors(sun.altitudeDeg)
        g.save(); g.clipRRect(0f, 0f, w, h, 20f)
        g.gradRRect(0f, 0f, w, hy + 2f, 0f, 0f, 0f, 0f, hy, intArrayOf(sk[0], C.mix(sk[0], sk[1], .55f), sk[1]))
        // stars fade in through twilight
        val starA = ((-sun.altitudeDeg - 4) / 10).toFloat().coerceIn(0f, 1f)
        if (false && starA > 0f) { val r = java.util.Random(7); /* v8: random decorative stars removed */ for (i in 0 until if (Ui.lite) 40 else 120) { val x = r.nextFloat() * w; val y = r.nextFloat() * hy * .92f
            val tw = .55f + .45f * sin(Ui.now / 600.0 + i).toFloat(); g.circle(x, y, .6f + r.nextFloat(), C.a(-1, starA * tw * (.4f + .6f * r.nextFloat()))) } ; Ui.ambient() }
        // sun path
        if (showPath) { var px = Float.NaN; var py = 0f
            for ((_, az, alt) in info.path) { val x = X(az); val y = Y(alt); if (!px.isNaN() && abs(x - px) < w / 2 && alt > -12) g.line(px, py, x, y, 1.2f, C.a(0xFFFFD27A.toInt(), if (alt > 0) .55f else .18f), true); px = x; py = y } }
        // moon
        if (moon) { val mh = RiseSet.horizontal(AB.MOON, t, o); if (mh.altitudeDeg > -2) { val mi = Lunar.info(t)
            g.planet("tex/moon.webp", X(mh.azimuthDeg), Y(mh.altitudeDeg), 11f, if (mi.waxing) 0f else 180f, mi.illumination.toFloat()) } }
        // sun disc + glow
        val sx = X(sun.azimuthDeg); val sy = Y(sun.altitudeDeg)
        if (sun.altitudeDeg > -8) {
            val warm = (1 - (sun.altitudeDeg / 25).coerceIn(0.0, 1.0)).toFloat()
            val core = C.mix(0xFFFFF6D8.toInt(), 0xFFFF9A3C.toInt(), warm)
            g.radial(sx, sy, 90f, intArrayOf(C.a(core, .55f), C.a(core, .18f), C.a(core, 0f)), floatArrayOf(0f, .35f, 1f))
            g.circle(sx, sy, 13f, core)
        }
        // horizon glow
        val hg = (1 - abs(sun.altitudeDeg + 2) / 12).toFloat().coerceIn(0f, 1f)
        if (hg > 0f) g.radial(sx.coerceIn(0f, w), hy, w * .6f, intArrayOf(C.a(0xFFFF8A4C.toInt(), .45f * hg), C.a(0xFFFF8A4C.toInt(), 0f)))
        // mountains (3 ridges, back to front)
        val day = (sun.altitudeDeg / 20).toFloat().coerceIn(0f, 1f)
        for (L in 0 until 3) {
            val p = Path2(); val base = hy - 4f + L * 12f; val amp = 20f - L * 5f
            p.moveTo(0f, h); p.lineTo(0f, base)
            val rr = ridges[L]
            for (i in 0..40) { val x = w * i / 40f; p.lineTo(x, base - amp * (rr[i] * .7f + .3f * sin(i * .9f + L).toFloat())) }
            p.lineTo(w, h); p.close()
            val nightC = intArrayOf(0xFF0D0F22.toInt(), 0xFF090A18.toInt(), 0xFF050610.toInt())[L]
            val dayC = intArrayOf(0xFF5D6B8C.toInt(), 0xFF3E5A4A.toInt(), 0xFF2A3E2E.toInt())[L]
            g.fillPath(p, C.mix(nightC, dayC, day * (1f - L * .15f)))
        }
        g.rect(0f, hy + 30f, w, h - hy - 30f, C.mix(0xFF05060E.toInt(), 0xFF243424.toInt(), day))
        // shadow stick (gnomon) in the foreground
        val gx = w * .5f; val gy = h - 18f
        if (sun.altitudeDeg > 0.5) {
            val len = (28.0 / tan(Math.toRadians(sun.altitudeDeg))).coerceAtMost(220.0).toFloat()
            val dir = if (sx < gx) 1f else -1f
            g.line(gx, gy, gx + dir * len, gy + 2f, 4f, 0x66000000)
        }
        g.line(gx, gy, gx, gy - 28f, 3f, 0xFFE8D9B5.toInt())
        g.restore()
        g.text(FT.hm(t), w - 14f, 18f, 15f, -1, 1, 2)
        g.text("ارتفاع ${FT.num(sun.altitudeDeg, 1)}° · سمت ${FT.num(sun.azimuthDeg, 0)}°", w - 14f, 38f, 11f, 0xCCFFFFFF.toInt(), 1, 0)
        g.text("شرق", 14f, hy + 44f, 10f, 0x99FFFFFF.toInt(), -1, 1); g.text("غرب", w - 14f, hy + 44f, 10f, 0x99FFFFFF.toInt(), 1, 1)
    }

    /** 24-hour band: night / twilights / golden / day with markers. */
    fun band(g: G2, w: Float, y: Float, hh: Float, info: SunDayInfo, t: Long) {
        val m0 = FT.midnight(info.jdn)
        fun X(ms: Long?) = if (ms == null) null else ((ms - m0) / 86_400_000f * w).coerceIn(0f, w)
        g.rrect(0f, y, w, hh, hh / 2, 0xFF070918.toInt())
        fun seg(a: Long?, b: Long?, c: Int) { val xa = X(a) ?: return; val xb = X(b) ?: return; if (xb > xa) g.rect(xa, y, xb - xa, hh, c) }
        g.save(); g.clipRRect(0f, y, w, hh, hh / 2)
        seg(info.tw.astronomicalDawn, info.tw.astronomicalDusk, 0xFF141A44.toInt())
        seg(info.tw.nauticalDawn, info.tw.nauticalDusk, 0xFF26336E.toInt())
        seg(info.tw.civilDawn, info.tw.civilDusk, 0xFF4C5FA8.toInt())
        seg(info.rise, info.set, 0xFF6FB6FF.toInt())
        seg(info.golden.first, info.golden.second, 0xFFFFB45E.toInt()); seg(info.goldenEve.first, info.goldenEve.second, 0xFFFFB45E.toInt())
        g.restore()
        val xt = X(t) ?: 0f
        g.line(xt, y - 4f, xt, y + hh + 4f, 2.5f, -1)
        for (k in 0..24 step 3) g.text(Fa.d(k), w * k / 24f, y + hh + 12f, 9f, Theme.TEXT3, 0, 0)
    }
}

/**
 * v12.0.4 modern sun scene (replaces the mountain painting on the sunscene page): time of day on the x axis (00–24 local),
 * true solar altitude on the y axis (RiseSet.horizontal every 15 min, smoothed with quadratic midpoints), horizon line,
 * civil/nautical/astronomical twilight bands below it (0/−6/−12/−18°), sky gradient from the current solar altitude,
 * passed part of the arc solid and the rest dashed, glowing current-position marker. Labels (sunrise/noon/sunset/band names)
 * go through a collision pass: nothing overlaps; optional labels are dropped rather than overlapped.
 */
object SunArc {
    private class Box(val x0: Float, val y0: Float, val x1: Float, val y1: Float) { fun hit(o: Box) = x0 < o.x1 && o.x0 < x1 && y0 < o.y1 && o.y0 < y1 }
    fun phaseName(alt: Double): String = when { alt >= 6 -> "روز"; alt >= -0.833 -> "ساعت طلایی"; alt >= -6 -> "گرگ‌ومیش مدنی"; alt >= -12 -> "گرگ‌ومیش دریایی"; alt >= -18 -> "گرگ‌ومیش نجومی"; else -> "شب" }

    fun draw(g: G2, w: Float, h: Float, t: Long, info: SunDayInfo) {
        val o = SunCalc.obs(); val sun = RiseSet.horizontal(AB.SUN, t, o); val alt = sun.altitudeDeg
        val m0 = FT.midnight(info.jdn); val padX = 14f
        val top = 70f; val yH = h * .56f; val bottom = h - 26f
        val maxAlt = max(15.0, info.path.maxOf { it.third }); val minAlt = -18.0
        fun X(ms: Long): Float = padX + ((ms - m0) / 86_400_000f).coerceIn(0f, 1f) * (w - 2 * padX)
        fun Y(a: Double): Float = if (a >= 0) (yH - a / maxAlt * (yH - top)).toFloat() else (yH + (max(a, minAlt - 2) / minAlt) * (bottom - 8f - yH)).toFloat()
        val sk = Sky.colors(alt)
        g.save(); g.clipRRect(0f, 0f, w, h, 22f)
        // opaque dark base: tells LightAdapt this is a real-sky scene, so its colours and white labels stay unchanged in light mode
        g.rect(0f, 0f, w, h, 0xFF05060E.toInt())
        // sky above the horizon
        g.gradRRect(0f, 0f, w, yH, 0f, 0f, 0f, 0f, yH, intArrayOf(sk[0], C.mix(sk[0], sk[1], .6f), sk[1]))
        // twilight bands (0..−6 civil, −6..−12 nautical, −12..−18 astronomical, below that night)
        val bandC = intArrayOf(C.mix(sk[1], 0xFF1B2350.toInt(), .55f), 0xFF151B44.toInt(), 0xFF0D1132.toInt(), 0xFF070A1E.toInt())
        val lim = doubleArrayOf(0.0, -6.0, -12.0, -18.0)
        for (i in 0 until 4) { val y0 = Y(lim[i]); val y1 = if (i < 3) Y(lim[i + 1]) else h
            g.gradRRect(0f, y0, w, y1 - y0 + .5f, 0f, 0f, y0, 0f, y1, intArrayOf(bandC[i], C.mix(bandC[i], if (i < 3) bandC[i + 1] else bandC[3], .5f))) }
        for (i in 1 until 4) g.line(0f, Y(lim[i]), w, Y(lim[i]), .8f, 0x22FFFFFF, false)
        // horizon glow + line
        val hg = (1 - abs(alt + 2) / 14).toFloat().coerceIn(0f, 1f)
        if (hg > 0f) g.radial(X(t), yH, w * .55f, intArrayOf(C.a(0xFFFF9A50.toInt(), .42f * hg), C.a(0xFFFF9A50.toInt(), 0f)))
        // smoothed arc
        val pts = info.path.map { (ms, _, a) -> X(ms) to Y(a) }
        fun pathOf(from: Int, to: Int): Path2 { val p = Path2(); p.moveTo(pts[from].first, pts[from].second)
            for (i in from + 1 until to) { val (x, y) = pts[i]; val (nx, ny) = pts[i + 1]; p.quadTo(x, y, (x + nx) / 2, (y + ny) / 2) }
            p.lineTo(pts[to].first, pts[to].second); return p }
        // glow fill between the daytime arc and the horizon
        val day = pts.indices.filter { info.path[it].third > 0 }
        if (day.size >= 2) { val f = pathOf(day.first(), day.last()); f.lineTo(pts[day.last()].first, yH); f.lineTo(pts[day.first()].first, yH); f.close()
            g.fillPath(f, C.a(0xFFFFD27A.toInt(), if (alt > 0) .18f else .07f)) }
        val k = ((t - m0) / (15 * 60_000L)).toInt().coerceIn(0, pts.size - 1)
        // remaining part: dashed
        var i = k; while (i < pts.size - 1) { val (x0, y0) = pts[i]; val (x1, y1) = pts[i + 1]
            g.line(x0, y0, (x0 + x1) / 2, (y0 + y1) / 2, 1.6f, C.a(-1, if (info.path[i].third > 0) .55f else .25f)); i++ }
        // passed part: solid warm
        if (k >= 1) g.strokePath(pathOf(0, k), 2.6f, C.a(0xFFFFC266.toInt(), .95f))
        g.line(0f, yH, w, yH, 1.3f, 0xCCFFFFFF.toInt(), false)
        // rise / set ticks
        for (ms in listOf(info.rise, info.set)) if (ms != null) { val x = X(ms); g.line(x, yH - 5f, x, yH + 5f, 2f, -1); }
        // current position marker
        val sx = X(t); val sy = Y(alt)
        g.line(sx, sy, sx, yH, 1f, 0x55FFFFFF, false)
        val pulse = .5f + .5f * sin(Ui.now / 700.0).toFloat()
        val core = if (alt > 0) C.mix(0xFFFFF6D8.toInt(), 0xFFFF9A3C.toInt(), (1 - (alt / 25).coerceIn(0.0, 1.0)).toFloat()) else 0xFFB9C3FF.toInt()
        if (alt > -6) g.radial(sx, sy, 40f + 8f * pulse, intArrayOf(C.a(core, .55f), C.a(core, .15f), C.a(core, 0f)), floatArrayOf(0f, .4f, 1f))
        g.circle(sx, sy, 8.5f, core); g.strokeCircle(sx, sy, 11.5f, 1.5f, C.a(-1, .7f))
        // ---------------- labels with collision avoidance ----------------
        val used = ArrayList<Box>()
        fun place(lines: List<Triple<String, Float, Int>>, cx: Float, cy: Float, required: Boolean): Boolean {
            val ww = lines.maxOf { g.textWidth(it.first, it.second, it.third) } + 8f; val hh = lines.sumOf { (it.second * 1.35f).toDouble() }.toFloat()
            var x = cx.coerceIn(ww / 2 + 4f, w - ww / 2 - 4f); var y = cy
            var b = Box(x - ww / 2, y - hh / 2, x + ww / 2, y + hh / 2)
            var tries = 0
            while (used.any { it.hit(b) } && tries < 12) { tries++
                val step = (if (tries % 2 == 1) 1 else -1) * ((tries + 1) / 2) * 10f
                if (required) { x = (cx + step * 1.6f).coerceIn(ww / 2 + 4f, w - ww / 2 - 4f) } else return false
                b = Box(x - ww / 2, y - hh / 2, x + ww / 2, y + hh / 2) }
            if (used.any { it.hit(b) }) return false
            used += b; var yy = b.y0
            for ((s, sz, wt) in lines) { val lh = sz * 1.35f; g.text(s, x, yy + lh / 2, sz, -1, 0, wt); yy += lh }
            return true
        }
        // header (right, RTL): time + altitude/azimuth; left: phase name
        val h1 = FT.hm(t); val h2 = "ارتفاع ${FT.num(alt, 1)}° · سمت ${FT.num(sun.azimuthDeg, 0)}°"
        val hw = max(g.textWidth(h1, 16f, 2), g.textWidth(h2, 11f, 0))
        g.text(h1, w - 14f, 20f, 16f, -1, 1, 2); g.text(h2, w - 14f, 41f, 11f, 0xDDFFFFFF.toInt(), 1, 0)
        used += Box(w - 18f - hw, 6f, w - 8f, 50f)
        val ph = phaseName(alt); val pw = g.textWidth(ph, 12f, 1) + 20f
        if (14f + pw < w - 22f - hw) { g.rrect(12f, 10f, pw, 24f, 12f, 0x33FFFFFF); g.text(ph, 12f + pw / 2, 22f, 12f, -1, 0, 1); used += Box(10f, 8f, 14f + pw, 36f) }
        if (info.noon != null && info.noonAlt > 0) place(listOf(Triple("ظهر " + FT.hm(info.noon), 11f, 1)), X(info.noon), Y(info.noonAlt) - 16f, true)
        // rise/set labels sit on the daytime side of their tick: the below-horizon part of the arc leaves the tick outward
        val rw = g.textWidth(info.rise?.let { FT.hm(it) } ?: "", 13f, 2) / 2 + 10f; val sw = g.textWidth(info.set?.let { FT.hm(it) } ?: "", 13f, 2) / 2 + 10f
        if (info.rise != null) place(listOf(Triple("طلوع", 10f, 0), Triple(FT.hm(info.rise), 13f, 2)), X(info.rise) + rw, yH + 22f, true)
        if (info.set != null) place(listOf(Triple("غروب", 10f, 0), Triple(FT.hm(info.set), 13f, 2)), X(info.set) - sw, yH + 22f, true)
        if (info.rise == null && info.set == null) place(listOf(Triple(if (info.noonAlt > 0) "خورشید امروز غروب نمی‌کند" else "خورشید امروز طلوع نمی‌کند", 12f, 1)), w / 2, yH + 20f, true)
        // twilight band names (optional; dropped when they would touch another label)
        val bn = listOf("مدنی", "دریایی", "نجومی")
        for (b in 0 until 3) { val cy = (Y(lim[b]) + Y(lim[b + 1])) / 2; val s = bn[b]; val tw = g.textWidth(s, 9f, 0)
            val bx = Box(w - 12f - tw - 4f, cy - 7f, w - 8f, cy + 7f)
            if (used.none { it.hit(bx) } && Y(lim[b + 1]) - Y(lim[b]) >= 12f) { g.text(s, w - 12f, cy, 9f, 0x99FFFFFF.toInt(), 1, 0); used += bx } }
        // hour axis
        for (hh in 0..24 step 6) { val x = padX + hh / 24f * (w - 2 * padX); val s = Fa.d(hh); val tw = g.textWidth(s, 9f, 0)
            val bx = Box(x - tw / 2 - 2f, h - 15f, x + tw / 2 + 2f, h - 3f); if (used.none { it.hit(bx) }) { g.text(s, x, h - 9f, 9f, 0x88FFFFFF.toInt(), 0, 0); used += bx } }
        g.restore()
    }
}

/** sunscene: animated sunrise/sunset over mountains, time scrub & time-lapse, twilights, golden/blue hours, day-length chart. */
object SunScenePage : FPage() {
    var dayOff = 0
    var scrub = -1f        // minutes of day, -1 = live
    var playing = false
    private var playStart = 0L
    private val year = Async<List<Pair<Int, Double>>>()

    override fun onOpen(app: NojumApp) { PlaceStore.init(app.s) }

    private fun shown(info: SunDayInfo): Long {
        if (playing) { val k = ((Ui.now - playStart) % 14_000L) / 14_000f; return FT.midnight(info.jdn) + (k * 86_400_000L).toLong() }
        return if (scrub < 0f && dayOff == 0) Feat.now else FT.midnight(info.jdn) + (if (scrub < 0f) 12 * 60f else scrub).toLong() * 60_000L
    }

    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        val jdn = FT.todayJdn() + dayOff
        val info = SunCalc.day(jdn)
        out += FW.stepper(FT.jLong(jdn), "خورشید به افق ${PlaceStore.current.name}", { dayOff--; refresh() }, { dayOff++; refresh() })
        out += GlassCard(Custom(320f) { g, w, h ->
            val t = shown(info)
            SunArc.draw(g, w, 300f, t, info)
            // v12.0.4 battery: animation frames are requested only while the card is on screen (culled cards request none)
            if (g.visible(0f, 0f, w, h)) { if (playing) Ui.frame() else if (scrub < 0f) Ui.ambient() }
        }, pad = 8f, glow = 0xFFFFB25E.toInt())
        out += Row(listOf(
            Button(if (playing) "توقف" else "پخش روز (تایم‌لپس)", "sun", filled = true) { playing = !playing; playStart = Ui.now; refresh() },
            Button("اکنون", "clock", filled = false) { scrub = -1f; dayOff = 0; playing = false; refresh() }), gap = 10f)
        out += FW.card(FW.title("جابه‌جایی در زمان", "انگشت را بکشید تا خورشید حرکت کند"),
            Slider(if (scrub < 0f) FT.zdt(Feat.now).let { it.hour * 60f + it.minute } else scrub, 0f, 1439f, 1f, false, { Fa.time((it / 60).toInt(), (it % 60).toInt()) }) { scrub = it; playing = false; Ui.frame() })
        fun hm(ms: Long?) = ms?.let { FT.hm(it) } ?: "—"
        val len = if (info.rise != null && info.set != null) info.set - info.rise else 0L
        out += FW.card(FW.title("زمان‌های خورشید"), FW.tiles(listOf(
            Triple("طلوع", hm(info.rise), 0xFFFFB25E.toInt()), Triple("ظهر حقیقی", hm(info.noon), 0xFFFFD86B.toInt()), Triple("غروب", hm(info.set), 0xFFFF8A4C.toInt()),
            Triple("طول روز", FT.dur(len), Theme.accent), Triple("ارتفاع ظهر", "${FT.num(info.noonAlt, 1)}°", FW.AMBER), Triple("نیمه‌شب خورشیدی", hm(info.noon?.plus(12 * 3_600_000L)), FW.VIOLET),
            Triple("سمت طلوع", "${FT.num(info.riseAz, 0)}°", FW.BLUE), Triple("سمت غروب", "${FT.num(info.setAz, 0)}°", FW.BLUE), Triple("طول شب", FT.dur(86_400_000L - len), 0xFF9C8CFF.toInt())), 3, 64f, 14f))
        out += FW.card(FW.title("گرگ‌ومیش‌ها و ساعت‌های عکاسی"), FW.kv(listOf(
            "سپیده‌ی نجومی (−۱۸°)" to hm(info.tw.astronomicalDawn), "سپیده‌ی دریایی (−۱۲°)" to hm(info.tw.nauticalDawn), "سپیده‌ی مدنی (−۶°)" to hm(info.tw.civilDawn),
            "ساعت آبی صبح" to "${hm(info.tw.civilDawn)} تا ${hm(info.golden.first)}", "ساعت طلایی صبح" to "${hm(info.golden.first)} تا ${hm(info.golden.second)}",
            "ساعت طلایی عصر" to "${hm(info.goldenEve.first)} تا ${hm(info.goldenEve.second)}", "ساعت آبی عصر" to "${hm(info.goldenEve.second)} تا ${hm(info.tw.civilDusk)}",
            "پایان شفق مدنی" to hm(info.tw.civilDusk), "پایان شفق دریایی" to hm(info.tw.nauticalDusk), "تاریکی کامل (نجومی)" to hm(info.tw.astronomicalDusk)), rowH = 36f))
        // day length through the year
        val y0 = FT.todayJdn() - 182
        year.load("$y0|${PlaceStore.current.lat}|${PlaceStore.current.lon}|${FT.zone().id}", root = { root }) { (0..73).map { k -> val j = y0 + k * 5; val d = SunCalc.day(j); j to (if (d.rise != null && d.set != null) (d.set - d.rise) / 3_600_000.0 else 0.0) } }
        val yd = year.data
        if (yd != null) out += FW.card(FW.title("طول روز در یک سال", "۶ ماه گذشته تا ۶ ماه آینده"), Custom(170f) { g, w, h ->
            val mn = yd.minOf { it.second }; val mx = yd.maxOf { it.second }; val ch = h - 34f
            val p = Path2(); val pf = Path2(); pf.moveTo(0f, ch)
            for ((i, e) in yd.withIndex()) { val x = w * i / (yd.size - 1); val y = (ch - (e.second - mn) / max(.1, mx - mn) * (ch - 20)).toFloat()
                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y); pf.lineTo(x, y) }
            pf.lineTo(w, ch); pf.close()
            g.fillPath(pf, C.a(0xFFFFB25E.toInt(), .18f)); g.strokePath(p, 2.2f, 0xFFFFB25E.toInt())
            val xi = w * ((jdn - y0) / 5f) / (yd.size - 1); g.line(xi, 0f, xi, ch, 1.5f, Theme.accent)
            g.text("بیشینه ${FT.num(mx, 1)} ساعت", w, h - 22f, 11f, Theme.TEXT2, 1, 0); g.text("کمینه ${FT.num(mn, 1)} ساعت", 0f, h - 22f, 11f, Theme.TEXT2, -1, 0)
            g.text("امروز", xi, h - 6f, 10f, Theme.accent, 0, 1)
        })
        return out
    }
}

/** moonring: the Moon on the 28 mansions and 12 signs, live phase sphere, next phases and mansion ingresses. */
object MoonRingPage : FPage() {
    private val ing = Async<List<Pair<Long, ir.nojum.calendar.astro.LunarMansion>>>()
    override fun onOpen(app: NojumApp) { PlaceStore.init(app.s) }
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += GlassCard(Custom(360f) { g, w, h ->
            val t = Feat.now; val cx = w / 2; val cy = h / 2; val R = min(w, h) / 2 - 8f
            val ml = Ephemeris.position(AB.MOON, t, false).lonDeg; val sl = Ephemeris.position(AB.SUN, t, false).lonDeg
            fun P(lon: Double, r: Float): Pair<Float, Float> { val a = Math.toRadians(180.0 - lon); return (cx + cos(a) * r).toFloat() to (cy - sin(a) * r).toFloat() }
            // outer: 12 signs (Aries at left like a chart wheel), Scorpio highlighted
            for (s in 0 until 12) {                 val col = if (s == 7) Theme.RED else C.hsv(s * 30f, .45f, .9f)
                g.strokeArc(cx, cy, R - 10f, s * 30f - 180f + .5f, 29f, 20f, C.a(col, if (s == 7) .55f else .18f), false)
                val (x, y) = P(s * 30 + 15.0, R - 10f); g.text(ir.nojum.calendar.astro.Zodiac.SYMBOLS[s], x, y, 12f, if (s == 7) Theme.RED else Theme.TEXT2, 0, 0) }
            // inner: 28 mansions coloured by tradition
            for (i in 0 until 28) { val mi = MoonIkh.mansion(i + 1); val col = SaadArt.qc(mi.quality); val st = i * 360.0 / 28
                g.strokeArc(cx, cy, R - 38f, (st - 180.0).toFloat() + .8f, (360f / 28) - 1.6f, 14f, C.a(col, .45f), false)
                val (x, y) = P(st + 360.0 / 56, R - 58f); g.text(Fa.d(i + 1), x, y, 8.5f, Theme.TEXT3, 0, 0) }
            // planets on the wheel
            for (b in listOf(AB.SATURN, AB.JUPITER, AB.MARS, AB.VENUS, AB.MERCURY)) { val l = Ephemeris.position(b, t, false).lonDeg; val (x, y) = P(l, R - 78f); g.text(b.symbol, x, y, 13f, SaadArt.PC[ir.nojum.calendar.ikh.Body.valueOf(b.name)] ?: -1, 0, 0) }
            val (sx, sy) = P(sl, R - 38f); g.radial(sx, sy, 16f, intArrayOf(0xCCFFC24A.toInt(), 0x00FFC24A)); g.circle(sx, sy, 6f, 0xFFFFC24A.toInt())
            val (mx, my) = P(ml, R - 38f); g.radial(mx, my, 20f, intArrayOf(0xCCFFFFFF.toInt(), 0x00FFFFFF)); g.circle(mx, my, 6f, -1)
            g.line(cx, cy, mx, my, 1f, 0x55FFFFFF)
            val mi = Lunar.info(t)
            g.planet("tex/moon.webp", cx, cy, R * .30f, if (mi.waxing) 0f else 180f, mi.illumination.toFloat(), 0f)
            Ui.ambient()
        }, pad = 8f, glow = 0xFFE6E1F5.toInt())
        val t = Feat.now; val mi = Lunar.info(t); val ml = Ephemeris.position(AB.MOON, t, false).lonDeg
        val mn = MoonIkh.mansion((Zodiac.norm(ml) / (360.0 / 28)).toInt().coerceIn(0, 27) + 1)
        out += FW.card(FW.title("ماه اکنون"), FW.tiles(listOf(
            Triple("برج", "${Zodiac.SIGNS[Zodiac.sign(ml)]} ${FT.deg(Zodiac.degInSign(ml))}", if (Zodiac.sign(ml) == 7) Theme.RED else Theme.accent),
            Triple("منزل", mn.nameFa, Theme.accent),
            Triple("روشنایی", "${Fa.d((mi.illumination * 100).roundToInt())}٪", FW.BLUE)), 3, 64f, 14f),
            FW.note("جای ماه محاسبه است؛ احکام منازل منبع صفحه‌دار نداشت و برداشته شد.", 1, Theme.TEXT2, 12f))
        val ph = Lunar.phases(t, t + 32 * 86_400_000L).take(4)
        out += FW.card(FW.title("فازهای پیش‌رو"), RowList(ph.map { e -> RowList.Row4(e.type.fa + (if (e.isSupermoon) " · ابرماه" else if (e.isMicromoon) " · ماه کوچک" else ""),
            "${FT.jLong(FT.jdnOf(e.epochMs))} ساعت ${FT.hm(e.epochMs)} · فاصله ${FT.group(e.distanceKm.roundToLong())} کیلومتر", FT.dur(e.epochMs - t), FW.BLUE) }, 58f))
        ing.load(t / 3_600_000L, root = { root }) { Lunar.mansionIngresses(t, t + 7 * 86_400_000L) }
        ing.data?.let { l -> out += FW.card(FW.title("ورود ماه به منازل (۷ روز)"), RowList(l.map { (ms, m) -> val info = MoonIkh.mansion(m.index + 1)
            RowList.Row4("${Fa.d(m.index + 1)}. ${m.fa} (${m.ar})", "${FT.jLong(FT.jdnOf(ms))} · ساعت ${FT.hm(ms)}", null, Theme.accent) }, 54f)) }
        out += FW.note("جای ماه، برج و منازل: محاسبه‌ی نجومی.", 1)
        return out
    }
}
