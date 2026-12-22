package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.astro.AstroTime
import ir.nojum.calendar.astro.Constellations
import ir.nojum.calendar.astro.EarthFrame
import ir.nojum.calendar.astro.Lunar
import ir.nojum.calendar.astro.Observer
import ir.nojum.calendar.astro.RiseSet
import ir.nojum.calendar.astro.StarCatalog
import ir.nojum.calendar.gfx.ui.*
import kotlin.math.*
import ir.nojum.calendar.astro.Body as AB

/**
 * Real-sky model for the planetarium: catalogue stars (HYG, precessed to the date), constellation figures,
 * Sun/Moon/planets from the app's ephemeris and the Milky Way along the galactic equator.
 * Per frame only one 3×3 matrix is built; every star costs nine multiplications.
 */
object SkyModel {
    /** Equatorial unit vectors of date: x,y,z per star (index = StarCatalog index). */
    @Volatile var vec = FloatArray(0); private set
    @Volatile var mag = FloatArray(0); private set
    @Volatile var col = IntArray(0); private set
    @Volatile private var epochDay = Long.MIN_VALUE
    /** Milky Way blobs (equatorial unit vectors + weight). */
    val milky: FloatArray by lazy {
        // galactic → equatorial (J2000) rotation
        val r = java.util.Random(11); val out = ArrayList<Float>()
        val m = arrayOf(doubleArrayOf(-0.0548755604, 0.4941094279, -0.8676661490), doubleArrayOf(-0.8734370902, -0.4448296300, -0.1980763734), doubleArrayOf(-0.4838350155, 0.7469822445, 0.4559837762))
        var l = 0.0
        while (l < 360.0) {
            val b = r.nextGaussian() * 4.0; val lr = Math.toRadians(l); val br = Math.toRadians(b)
            val gx = cos(br) * cos(lr); val gy = cos(br) * sin(lr); val gz = sin(br)
            // equatorial = Mᵀ · galactic
            val ex = m[0][0] * gx + m[1][0] * gy + m[2][0] * gz; val ey = m[0][1] * gx + m[1][1] * gy + m[2][1] * gz; val ez = m[0][2] * gx + m[1][2] * gy + m[2][2] * gz
            val core = exp(-((AMathL.norm180(l)) / 70.0).pow(2)).toFloat()     // brighter towards Sagittarius (l = 0)
            out += ex.toFloat(); out += ey.toFloat(); out += ez.toFloat(); out += (.35f + .65f * core) * (.6f + .4f * r.nextFloat())
            l += 2.2 + r.nextDouble() * 1.6
        }
        out.toFloatArray()
    }

    fun ensure(ms: Long) {
        val day = ms / 86_400_000L   // v12.0.6: apparent places (aberration changes up to ~1″/day) → recomputed daily
        if (day == epochDay && vec.isNotEmpty()) return
        val st = StarCatalog.stars; val jde = AstroTime.jdeFromJd(AstroTime.jdFromMillis(ms))
        val v = FloatArray(st.size * 3); val mg = FloatArray(st.size); val cl = IntArray(st.size)
        val fr = ir.nojum.calendar.astro.Apparent.frame(jde); val u = DoubleArray(3)
        for ((i, s) in st.withIndex()) {
            val (ra, dec) = s.meanRaDecAt(jde); val a = Math.toRadians(ra); val d = Math.toRadians(dec)
            u[0] = cos(d) * cos(a); u[1] = cos(d) * sin(a); u[2] = sin(d); ir.nojum.calendar.astro.Apparent.apply(fr, u)   // nutation + annual aberration
            v[i * 3] = u[0].toFloat(); v[i * 3 + 1] = u[1].toFloat(); v[i * 3 + 2] = u[2].toFloat()
            mg[i] = s.mag.toFloat(); cl[i] = s.rgb
        }
        vec = v; mag = mg; col = cl; epochDay = day
    }

    class BodyPt(val body: AB, val az: Double, val alt: Double, val mag: Double)
    private var bodiesAt = Long.MIN_VALUE; private var bodiesPlace = ""
    @Volatile var bodies: List<BodyPt> = emptyList(); private set
    fun bodies(ms: Long, o: Observer): List<BodyPt> {
        val key = "${o.latDeg},${o.lonDeg}"
        if (abs(ms - bodiesAt) < 45_000L && key == bodiesPlace) return bodies
        bodies = listOf(AB.SUN, AB.MOON, AB.MERCURY, AB.VENUS, AB.MARS, AB.JUPITER, AB.SATURN, AB.URANUS, AB.NEPTUNE).map { b ->
            val h = RiseSet.horizontal(b, ms, o)
            val mg = try { ir.nojum.calendar.astro.Ephemeris.magnitude(ir.nojum.calendar.astro.Ephemeris.position(b, ms, false)) } catch (_: Throwable) { 5.0 }
            BodyPt(b, h.azimuthDeg, h.altitudeDeg, mg)
        }
        bodiesAt = ms; bodiesPlace = key; return bodies
    }

    /** v12.0.6: atmospheric refraction (Sæmundsson, EarthFrame.refractionDeg, 1010 mbar / 10 °C) applied to a horizontal unit
     *  vector (e, n, u) → [re], [rn], [ru]. Below −2° altitude nothing changes. */
    @JvmField var re = 0f; @JvmField var rn = 0f; @JvmField var ru = 0f
    fun refract(e: Float, n: Float, u: Float) {
        re = e; rn = n; ru = u
        if (u < -0.035f || u > 0.9999f) return
        val alt = asin(u.toDouble()); val alt2 = alt + Math.toRadians(ir.nojum.calendar.astro.EarthFrame.refractionDeg(Math.toDegrees(alt)))
        val k = (cos(alt2) / cos(alt)).toFloat(); re = e * k; rn = n * k; ru = sin(alt2).toFloat()
    }
    /** Matrix rows mapping an equatorial unit vector to horizontal (east, north, up) for local sidereal time θ and latitude φ. */
    fun horizMatrix(ms: Long, o: Observer): FloatArray {
        val th = Math.toRadians(EarthFrame.lastDeg(AstroTime.jdFromMillis(ms), o.lonDeg)); val ph = Math.toRadians(o.latDeg)
        val ct = cos(th); val stt = sin(th); val cp = cos(ph); val sp = sin(ph)
        // cosδcosH = x·cosθ + y·sinθ ; cosδsinH = x·sinθ − y·cosθ ; sinδ = z
        // east = −cosδ sinH ; north = cosφ sinδ − sinφ cosδ cosH ; up = sinφ sinδ + cosφ cosδ cosH
        return floatArrayOf(
            (-stt).toFloat(), ct.toFloat(), 0f,
            (-sp * ct).toFloat(), (-sp * stt).toFloat(), cp.toFloat(),
            (cp * ct).toFloat(), (cp * stt).toFloat(), sp.toFloat())
    }
}

private object AMathL { fun norm180(x: Double): Double { var r = x % 360.0; if (r < 0) r += 360.0; if (r > 180.0) r -= 360.0; return r } }

/** Stereographic camera looking at (az0, alt0) with a horizontal field of view. */
class SkyCam(var az0: Double = 180.0, var alt0: Double = 35.0, var fov: Double = 100.0) {
    var rx = 0f; var ry = 0f; var rz = 0f; var ux = 0f; var uy = 0f; var uz = 0f; var fx = 0f; var fy = 0f; var fz = 0f
    var cx = 0f; var cy = 0f; var scale = 1f
    fun setup(w: Float, h: Float) {
        val a = Math.toRadians(az0); val e = Math.toRadians(alt0)
        fx = (sin(a) * cos(e)).toFloat(); fy = (cos(a) * cos(e)).toFloat(); fz = sin(e).toFloat()
        // right = f × up(0,0,1)
        var x = fy; var y = -fx; val n = sqrt(x * x + y * y).coerceAtLeast(1e-6f); x /= n; y /= n
        rx = x; ry = y; rz = 0f
        // u = r × f
        ux = ry * fz - rz * fy; uy = rz * fx - rx * fz; uz = rx * fy - ry * fx
        cx = w / 2; cy = h / 2; scale = (w / 2f) / (2f * tan(Math.toRadians(fov / 4.0)).toFloat())
    }
    /** Projects a horizontal unit vector; returns false when it lies too far behind the camera. */
    var px = 0f; var py = 0f
    fun proj(e: Float, n: Float, u: Float): Boolean {
        val dz = e * fx + n * fy + u * fz
        if (dz < -0.35f) return false
        val k = 2f / (1f + dz)
        px = cx + k * (e * rx + n * ry + u * rz) * scale
        py = cy - k * (e * ux + n * uy + u * uz) * scale
        return true
    }
    /** Like [projAzAlt] but only for points well in front of the camera (no wrap-around artefacts for filled shapes). */
    fun projAzAltFront(az: Double, alt: Double): Boolean { val a = Math.toRadians(az); val e = Math.toRadians(alt)
        val ee = (sin(a) * cos(e)).toFloat(); val nn = (cos(a) * cos(e)).toFloat(); val uu = sin(e).toFloat()
        if (ee * fx + nn * fy + uu * fz < -0.05f) return false; return proj(ee, nn, uu) }
    fun projAzAlt(az: Double, alt: Double): Boolean { val a = Math.toRadians(az); val e = Math.toRadians(alt)
        return proj((sin(a) * cos(e)).toFloat(), (cos(a) * cos(e)).toFloat(), sin(e).toFloat()) }
    /** Inverse: screen point → (az, alt). */
    fun unproj(sx: Float, sy: Float): Pair<Double, Double> {
        val X = (sx - cx) / scale; val Y = -(sy - cy) / scale; val r2 = X * X + Y * Y
        val dz = (4f - r2) / (4f + r2); val k = (1f + dz) / 2f; val cxr = X * k; val cyu = Y * k
        val e = cxr * rx + cyu * ux + dz * fx; val n = cxr * ry + cyu * uy + dz * fy; val u = cxr * rz + cyu * uz + dz * fz
        return Math.toDegrees(atan2(e.toDouble(), n.toDouble())).let { if (it < 0) it + 360 else it } to Math.toDegrees(asin(u.toDouble().coerceIn(-1.0, 1.0)))
    }
}

/** Shared painter (planetarium page and the home «آسمان زنده» card). */
/** v12: label placement for sky views. Every drawn line, star dot and planet marks a coarse occupancy grid; labels are then placed in
 *  the first free spot among candidate offsets around their anchor (or left out), so no name sits on a line, a star or another name. */
class SkyOcc(val w: Float, val h: Float, val cell: Float = 2f) {
    val cw = (w / cell).toInt() + 1; val ch = (h / cell).toInt() + 1; val b = BooleanArray(cw * ch)
    fun markRect(x0: Float, y0: Float, x1: Float, y1: Float) { val a = (x0 / cell).toInt().coerceIn(0, cw - 1); val bb = (x1 / cell).toInt().coerceIn(0, cw - 1)
        val c = (y0 / cell).toInt().coerceIn(0, ch - 1); val d = (y1 / cell).toInt().coerceIn(0, ch - 1); for (j in c..d) for (i in a..bb) b[j * cw + i] = true }
    fun markDot(x: Float, y: Float, r: Float) { if (x < -r || y < -r || x > w + r || y > h + r) return; markRect(x - r - 1f, y - r - 1f, x + r + 1f, y + r + 1f) }
    fun markSeg(x0: Float, y0: Float, x1: Float, y1: Float) { val len = hypot(x1 - x0, y1 - y0); val n = (len / (cell * .5f)).toInt().coerceIn(1, 4000)
        for (k in 0..n) { val t = k.toFloat() / n; val x = x0 + (x1 - x0) * t; val y = y0 + (y1 - y0) * t; if (x < 0 || y < 0 || x > w || y > h) continue; b[(y / cell).toInt() * cw + (x / cell).toInt()] = true } }
    fun free(x0: Float, y0: Float, x1: Float, y1: Float): Boolean { if (x0 < 2f || y0 < 2f || x1 > w - 2f || y1 > h - 2f) return false
        val a = (x0 / cell).toInt(); val bb = (x1 / cell).toInt(); val c = (y0 / cell).toInt(); val d = (y1 / cell).toInt()
        for (j in c..d) for (i in a..bb) if (b[j * cw + i]) return false; return true }
}

object SkyPainter {
    class Opt(var lines: Boolean = true, var names: Boolean = true, var conNames: Boolean = true, var planets: Boolean = true, var grid: Boolean = false,
              var ecliptic: Boolean = true, var equator: Boolean = false, var atmosphere: Boolean = true, var ground: Boolean = true, var milky: Boolean = true,
              var limitMag: Float = 5.6f, var meteors: Boolean = true, var clouds: Boolean = false, var cardinals: Boolean = true)
    private val ridge = FloatArray(73).also { val r = java.util.Random(77); for (i in it.indices) it[i] = r.nextFloat() }
    private val meteorSeed = java.util.Random(5)
    private var meteorT = 0L; private var mAz = 0.0; private var mAlt = 0.0; private var mDir = 0.0
    /** Last frame's screen positions of named objects (for taps): x, y, label, kind(0 star 1 planet), index. */
    val hits = ArrayList<FloatArray>(); val hitNames = ArrayList<String>()

    private class Lab(val s: String, val x: Float, val y: Float, val size: Float, val color: Int, val weight: Int, val gap: Float, val area: Boolean)
    private var occ: SkyOcc? = null
    private fun ln(g: G2, x0: Float, y0: Float, x1: Float, y1: Float, sw: Float, c: Int) { g.line(x0, y0, x1, y1, sw, c, true); occ?.markSeg(x0, y0, x1, y1) }
    /** Reserved screen rectangles (HUD chips drawn over the sky by the caller), in view coordinates. */
    val reserved = ArrayList<FloatArray>()

    fun paint(g: G2, w: Float, h: Float, ms: Long, o: Observer, cam: SkyCam, op: Opt, radius: Float = 0f, labelScale: Float = 1f) {
        SkyModel.ensure(ms)
        cam.setup(w, h)
        val oc = SkyOcc(w, h); occ = oc; for (r in reserved) oc.markRect(r[0], r[1], r[2], r[3])
        val labs = ArrayList<Lab>()
        val m = SkyModel.horizMatrix(ms, o)
        val bodies = SkyModel.bodies(ms, o)
        val sun = bodies[0]
        val atm = op.atmosphere
        val sky = if (atm) Sky.colors(sun.alt) else intArrayOf(0xFF02030A.toInt(), 0xFF070A1C.toInt())
        val dayK = if (atm) ((sun.alt + 4) / 14).toFloat().coerceIn(0f, 1f) else 0f
        hits.clear(); hitNames.clear()
        g.save(); if (radius > 0f) g.clipRRect(0f, 0f, w, h, radius) else g.clipRect(0f, 0f, w, h)
        // ground everywhere, then the sky disc (the horizon maps to a circle in a stereographic view)
        val groundC = C.mix(0xFF04050A.toInt(), 0xFF22301F.toInt(), dayK)
        g.rect(0f, 0f, w, h, if (op.ground) groundC else sky[0])
        val hc = horizonCircle(cam)
        if (hc != null && op.ground) {
            val (hx, hy, hr) = hc
            g.radial(hx, hy, hr, intArrayOf(sky[0], sky[0], C.mix(sky[0], sky[1], .6f), sky[1]), floatArrayOf(0f, .55f, .9f, 1f))
        } else g.gradRRect(0f, 0f, w, h, 0f, 0f, 0f, 0f, h, intArrayOf(sky[0], sky[1]))
        // sun glow across the sky
        if (atm && sun.alt > -12 && cam.projAzAlt(sun.az, sun.alt)) {
            val k = ((sun.alt + 12) / 20).toFloat().coerceIn(0f, 1f); val warm = (1 - (sun.alt / 25).coerceIn(0.0, 1.0)).toFloat()
            val c = C.mix(0xFFFFF2D0.toInt(), 0xFFFF8A40.toInt(), warm)
            g.radial(cam.px, cam.py, w * .9f, intArrayOf(C.a(c, .55f * k), C.a(c, .18f * k), C.a(c, 0f)), floatArrayOf(0f, .3f, 1f))
        }
        // v6: during twilight the brightest stars and planets appear first. Naked-eye limiting magnitude as a function
        // of the Sun's altitude (≈ −1 at sunset, 1 at −3°, 3 at −7°, 4.5 at −11°, full dark sky below −15°).
        val starA = if (atm) ((-sun.alt + 1.5) / 10).toFloat().coerceIn(0f, 1f) else 1f
        val twiLim = if (atm) (when { sun.alt > 0 -> -2.0; sun.alt > -18 -> -1.0 + (-sun.alt) * 0.42; else -> 9.0 }).toFloat() else 9f
        // Milky Way
        if (op.milky && starA > .05f) {
            val mw = SkyModel.milky; var i = 0; val rr = cam.scale * .16f
            while (i < mw.size) { val x = mw[i]; val y = mw[i + 1]; val z = mw[i + 2]; val wt = mw[i + 3]; i += 4
                val e = m[0] * x + m[1] * y + m[2] * z; val n = m[3] * x + m[4] * y + m[5] * z; val u = m[6] * x + m[7] * y + m[8] * z
                if (u < -0.05f || !cam.proj(e, n, u)) continue
                if (cam.px < -rr || cam.px > w + rr || cam.py < -rr || cam.py > h + rr) continue
                g.radial(cam.px, cam.py, rr * (.7f + wt * .6f), intArrayOf(C.a(0xFFC9D2FF.toInt(), .085f * wt * starA), 0x00C9D2FF))
            }
        }
        // grids
        if (op.grid) { for (alt in listOf(0.0, 30.0, 60.0)) arc(g, cam, w, h, 0x3360A0FF) { k -> Math.toRadians(k * 5.0) to Math.toRadians(alt) }
            for (az in 0 until 360 step 30) polyAzAlt(g, cam, w, h, 0x2260A0FF, (0..18).map { az.toDouble() to it * 5.0 }) }
        if (op.ecliptic) eclLine(g, cam, w, h, m, ms, 0x88FFC24A.toInt(), true)
        if (op.equator) eclLine(g, cam, w, h, m, ms, 0x6650C8FF, false)
        // constellation figures
        val v = SkyModel.vec; val mags = SkyModel.mag; val cols = SkyModel.col
        if (op.lines && starA > .05f && v.isNotEmpty()) {
            val lc = C.a(0xFF7FA8FF.toInt(), .38f * starA)
            for (f in StarCatalog.figures) {
                var sxm = 0f; var sym = 0f; var cnt = 0
                for (pl in f.polylines) { var lx = Float.NaN; var ly = 0f
                    for (si in pl) { val x = v[si * 3]; val y = v[si * 3 + 1]; val z = v[si * 3 + 2]
                        SkyModel.refract(m[0] * x + m[1] * y + m[2] * z, m[3] * x + m[4] * y + m[5] * z, m[6] * x + m[7] * y + m[8] * z)
                        val e = SkyModel.re; val n = SkyModel.rn; val u = SkyModel.ru
                        if ((op.ground && u < -0.02f) || !cam.proj(e, n, u)) { lx = Float.NaN; continue }
                        val px = cam.px; val py = cam.py
                        if (!lx.isNaN() && abs(px - lx) < w && abs(py - ly) < h) ln(g, lx, ly, px, py, 1f, lc)
                        lx = px; ly = py; sxm += px; sym += py; cnt++ } }
                if (op.conNames && cnt > 2) { val ax = sxm / cnt; val ay = sym / cnt
                    if (ax in 0f..w && ay in 0f..h) labs += Lab(f.constellation.fa, ax, ay, 11f * labelScale, C.a(0xFF9FBCFF.toInt(), .8f * starA), 1, 0f, true) }
            }
        }
        // stars
        if ((starA > .02f || twiLim > -1f) && v.isNotEmpty()) {
            val lim = if (Ui.lite) min(op.limitMag, 4.6f) else op.limitMag
            val zoomBoost = (100.0 / cam.fov).toFloat().coerceIn(.6f, 3f)
            val tw = Ui.now / 300.0
            var i = 0; val n0 = mags.size
            while (i < n0) {
                val mg = mags[i]; if (mg > min(lim, twiLim) + (zoomBoost - 1f) * 1.2f) break
                val x = v[i * 3]; val y = v[i * 3 + 1]; val z = v[i * 3 + 2]
                val u0 = m[6] * x + m[7] * y + m[8] * z
                if (op.ground && u0 < -0.012f) { i++; continue }
                SkyModel.refract(m[0] * x + m[1] * y + m[2] * z, m[3] * x + m[4] * y + m[5] * z, u0)   // v12.0.6 refraction
                val u = SkyModel.ru; if (op.ground && u < 0f) { i++; continue }
                val e = SkyModel.re; val nn = SkyModel.rn
                if (!cam.proj(e, nn, u) || cam.px < -4 || cam.px > w + 4 || cam.py < -4 || cam.py > h + 4) { i++; continue }
                // extinction near the horizon
                val ext = if (atm) (u * 6f + .25f).coerceIn(.25f, 1f) else 1f
                val r = ((4.8f - mg) * .42f + .55f).coerceIn(.45f, 3.6f) * sqrt(zoomBoost)
                val twk = if (mg < 2.5f && !Ui.lite) .82f + .18f * sin(tw + i * 1.7).toFloat() else 1f
                val a = (((6.5f - mg) / 5f).coerceIn(.18f, 1f) * (if (atm && twiLim < 8f) ((twiLim - mg + .6f) / 1.6f).coerceIn(0f, 1f) else starA) * ext * twk)
                val c = cols[i] or 0xFF000000.toInt()
                if (mg < 1.6f) g.radial(cam.px, cam.py, r * 5f, intArrayOf(C.a(c, .45f * a), C.a(c, 0f)))
                g.circle(cam.px, cam.py, r, C.a(C.mix(c, -1, .45f), a)); if (a > .15f && r >= 1.1f) oc.markDot(cam.px, cam.py, r)   // faint specks (< 1.1 dp) may sit behind a name
                if (mg < 2.2f) {
                    hits += floatArrayOf(cam.px, cam.py, 0f, i.toFloat()); hitNames += ""
                    if (op.names) { val s = StarCatalog.stars[i]; val nm = s.nameFa.ifEmpty { s.name }
                        if (nm.isNotEmpty() && mg < 1.6f + (zoomBoost - 1f)) labs += Lab(nm, cam.px, cam.py, 10f * labelScale, C.a(-1, .78f * a), 0, r + 3f, false) }
                }
                i++
            }
            if (!Ui.lite && Motion.on("sky")) Ui.ambient()   // Settings › پویانمایی › «آسمان» (motion.area.sky)
        }
        // meteor (shooting star) every ~9 s at night
        if (false && op.meteors && starA > .6f && !Ui.lite) {   // v8: random meteors removed (not real data)
            val ph = (Ui.now - meteorT)
            if (ph > 9000L) { meteorT = Ui.now; mAz = meteorSeed.nextDouble() * 360; mAlt = 25 + meteorSeed.nextDouble() * 45; mDir = meteorSeed.nextDouble() * 360 }
            else if (ph < 900L) { val k = ph / 900f
                if (cam.projAzAlt(mAz + cos(Math.toRadians(mDir)) * 18 * k, mAlt + sin(Math.toRadians(mDir)) * 10 * k)) { val x1 = cam.px; val y1 = cam.py
                    if (cam.projAzAlt(mAz + cos(Math.toRadians(mDir)) * 18 * max(0f, k - .18f), mAlt + sin(Math.toRadians(mDir)) * 10 * max(0f, k - .18f))) {
                        val a = sin(k * PI).toFloat(); g.line(cam.px, cam.py, x1, y1, 1.6f, C.a(-1, .85f * a * starA)); g.circle(x1, y1, 1.6f, C.a(-1, a)) } }
                Ui.frame() }
        }
        // planets, Moon, Sun
        if (op.planets) for ((bi, b) in bodies.withIndex()) {
            if (op.ground && b.alt < -1.0) continue
            if (!cam.projAzAlt(b.az, b.alt)) continue
            val x = cam.px; val y = cam.py; if (x < -40 || x > w + 40 || y < -40 || y > h + 40) continue
            when (b.body) {
                AB.SUN -> { g.radial(x, y, 46f, intArrayOf(0xEEFFF6DA.toInt(), 0x66FFC24A, 0x00FFC24A), floatArrayOf(0f, .3f, 1f)); g.circle(x, y, (cam.scale * .0093f).coerceIn(7f, 60f), 0xFFFFF6DA.toInt()) }
                AB.MOON -> { val mi = Lunar.info(ms); val r = (cam.scale * .0091f).coerceIn(8f, 70f)
                    g.radial(x, y, r * 3.2f, intArrayOf(C.a(-1, .22f * (.3f + mi.illumination.toFloat())), 0x00FFFFFF))
                    if (dayK > .25f) moonLit(g, x, y, r, mi.illumination.toFloat(), mi.waxing, dayK)   // bright sky: the dark limb is invisible
                    else { g.circle(x, y, r, C.a(0xFF3A4152.toInt(), .55f)); g.planet("tex/moon.webp", x, y, r, if (mi.waxing) 0f else 180f, mi.illumination.toFloat())
                        if (mi.illumination < .15) g.strokeCircle(x, y, r, .8f, C.a(0xFF9FB4D8.toInt(), .35f)) } }   // earthshine rim on a thin / new Moon
                else -> { val pc = PCOL[b.body] ?: -1; val r = ((2.2 - b.mag) * .55 + 2.4).toFloat().coerceIn(1.8f, 5.5f)
                    if (starA > .05f || b.mag < -3.5) { g.radial(x, y, r * 4f, intArrayOf(C.a(pc, .4f), C.a(pc, 0f))); g.circle(x, y, r, pc) } }
            }
            hits += floatArrayOf(x, y, 1f, bi.toFloat()); hitNames += b.body.fa
            val br = when (b.body) { AB.SUN -> (cam.scale * .0093f).coerceIn(7f, 60f); AB.MOON -> (cam.scale * .0091f).coerceIn(8f, 70f); else -> 5f }
            oc.markDot(x, y, br)
            if (op.names) labs.add(0, Lab(b.body.fa, x, y, 11.5f * labelScale, C.a(PCOL[b.body] ?: -1, .95f), 1, br + 3f, false))
        }
        // ground silhouette + horizon line + cardinal points
        if (op.ground) {
            val lo = C.mix(0xFF020306.toInt(), 0xFF1B2619.toInt(), dayK); val hi = C.mix(0xFF0A0C16.toInt(), 0xFF3A4F3A.toInt(), dayK)
            // v7: the ridge is swept starting opposite the camera so the visible part is one contiguous run (the old sweep
            // started at az 0 and, when north was in view, joined two runs across the sky → the green band bug). Each
            // contiguous run becomes its own polygon; points close to/behind the camera plane are rejected.
            val step = 2.5; val base = cam.az0 + 180.0
            val topX = FloatArray(146); val topY = FloatArray(146); val botX = FloatArray(146); val botY = FloatArray(146); var n = 0
            fun flush() {
                if (n >= 2) { val p = Path2(); p.moveTo(topX[0], topY[0]); for (q in 1 until n) p.lineTo(topX[q], topY[q]); for (q in n - 1 downTo 0) p.lineTo(botX[q], botY[q]); p.close(); g.fillPath(p, hi) }
                n = 0 }
            for (k in 0..144) { val az = base + k * step; val idx = Math.floorMod(Math.round(az / step).toInt(), 144)
                val ri = ridge[(idx / 2) % 72] * .55f + .45f * ridge[((idx / 2) + 1) % 72]
                val alt = 0.6 + ri * 2.6 + 1.2 * sin(idx * .21)
                val okTop = cam.projAzAltFront(az, alt); val tx = cam.px; val ty = cam.py
                val okBot = okTop && cam.projAzAltFront(az, -8.0)
                if (okTop && okBot && abs(tx) < w * 6 && abs(ty) < h * 6 && abs(cam.px) < w * 6 && abs(cam.py) < h * 6) { topX[n] = tx; topY[n] = ty; botX[n] = cam.px; botY[n] = cam.py; n++ } else flush() }
            flush()
            if (hc != null) g.strokeCircle(hc.first, hc.second, hc.third, 1f, C.a(0xFFFFB25E.toInt(), .25f + .2f * (1 - dayK)))
            if (op.cardinals) for ((az, nm) in listOf(0.0 to "شمال", 45.0 to "شمال‌شرق", 90.0 to "شرق", 135.0 to "جنوب‌شرق", 180.0 to "جنوب", 225.0 to "جنوب‌غرب", 270.0 to "غرب", 315.0 to "شمال‌غرب")) {
                if (!cam.projAzAlt(az, -2.0)) continue; if (cam.px !in 0f..w || cam.py !in 0f..h) continue
                val main = az % 90.0 == 0.0; val sz = if (main) 13f * labelScale else 10f * labelScale; val tw = g.textWidth(nm, sz, if (main) 2 else 0); val th = Theme.ts(sz) * 1.2f
                if (!oc.free(cam.px - tw / 2, cam.py + 10f - th / 2, cam.px + tw / 2, cam.py + 10f + th / 2)) continue
                oc.markRect(cam.px - tw / 2 - 2f, cam.py + 10f - th / 2, cam.px + tw / 2 + 2f, cam.py + 10f + th / 2)
                g.text(nm, cam.px, cam.py + 10f, sz, if (az == 0.0) 0xFFFF6B6B.toInt() else C.a(-1, if (main) .85f else .55f), 0, if (main) 2 else 0) }
            if (lo != hi) {} // keeps colours referenced on all branches
        }
        // labels last: planets/Sun/Moon first, then star names (brightest first), then constellation names
        val sky5 = if (op.ground) horizonCircle(cam, 5.0) else null
        fun inSky(x: Float, y: Float) = sky5 == null || hypot(x - sky5.first, y - sky5.second) < sky5.third
        for (lb in labs) {
            val tw = g.textWidth(lb.s, lb.size, lb.weight); val th = Theme.ts(lb.size) * 1.22f
            val cands = if (lb.area) listOf(0f to 0f, 0f to -th, 0f to th, tw * .5f to 0f, -tw * .5f to 0f, tw * .4f to -th, -tw * .4f to th)
                        else listOf(0f to lb.gap + th / 2, 0f to -(lb.gap + th / 2), (lb.gap + tw / 2 + 2f) to 0f, -(lb.gap + tw / 2 + 2f) to 0f,
                                    (lb.gap + tw / 2) to (lb.gap + th / 2), -(lb.gap + tw / 2) to (lb.gap + th / 2), (lb.gap + tw / 2) to -(lb.gap + th / 2), -(lb.gap + tw / 2) to -(lb.gap + th / 2))
            for ((dx, dy) in cands) { val cx = lb.x + dx; val cy = lb.y + dy
                val x0 = cx - tw / 2 - 1.5f; val y0 = cy - th / 2; val x1 = cx + tw / 2 + 1.5f; val y1 = cy + th / 2
                if (!oc.free(x0, y0, x1, y1) || !inSky(x0, y1) || !inSky(x1, y1) || !inSky(x0, y0) || !inSky(x1, y0)) continue
                oc.markRect(x0 - 1f, y0, x1 + 1f, y1); g.text(lb.s, cx, cy, lb.size, lb.color, 0, lb.weight); break }
        }
        occ = null
        g.restore()
    }

    /** Lit part of the Moon only (daytime sky): a bright limb + terminator ellipse, so no black disc shows. */
    fun moonLit(g: G2, x: Float, y: Float, r: Float, illum: Float, waxing: Boolean, dayK: Float) {
        if (illum < .02f) return
        val p = Path2(); val side = if (waxing) 1f else -1f; val k = 1f - 2f * illum   // terminator x-scale: 1 new … −1 full
        for (i in 0..24) { val a = -PI / 2 + PI * i / 24; p.lineTo2(x + side * r * cos(a).toFloat(), y + r * sin(a).toFloat(), i == 0) }
        for (i in 24 downTo 0) { val a = -PI / 2 + PI * i / 24; p.lineTo(x + side * r * k * cos(a).toFloat(), y + r * sin(a).toFloat()) }
        p.close(); g.fillPath(p, C.a(0xFFF4F6FF.toInt(), .55f + .3f * (1 - dayK)))
    }
    private fun Path2.lineTo2(x: Float, y: Float, first: Boolean) { if (first) moveTo(x, y) else lineTo(x, y) }
    val PCOL = mapOf(AB.SUN to 0xFFFFD27A.toInt(), AB.MOON to 0xFFE8EAF6.toInt(), AB.MERCURY to 0xFFC9B9A6.toInt(), AB.VENUS to 0xFFFFF4C8.toInt(), AB.MARS to 0xFFFF7A4A.toInt(),
        AB.JUPITER to 0xFFF2D6A8.toInt(), AB.SATURN to 0xFFE8D08A.toInt(), AB.URANUS to 0xFF9FE8F0.toInt(), AB.NEPTUNE to 0xFF6F9BFF.toInt())

    /** Screen circle of the horizon (alt = 0), from three projected points. */
    fun horizonCircle(cam: SkyCam, alt: Double = 0.0): Triple<Float, Float, Float>? {
        val pts = ArrayList<Pair<Float, Float>>()
        for (d in listOf(-60.0, 0.0, 60.0)) { if (cam.projAzAlt(cam.az0 + d, alt)) pts += cam.px to cam.py }
        if (pts.size < 3) { // fall back to points spread around
            pts.clear(); for (d in listOf(90.0, 180.0, 270.0)) if (cam.projAzAlt(cam.az0 + d, alt)) pts += cam.px to cam.py }
        if (pts.size < 3) return null
        val (ax, ay) = pts[0]; val (bx, by) = pts[1]; val (cx, cy) = pts[2]
        val d = 2 * (ax * (by - cy) + bx * (cy - ay) + cx * (ay - by)); if (abs(d) < 1e-3f) return null
        val ux = ((ax * ax + ay * ay) * (by - cy) + (bx * bx + by * by) * (cy - ay) + (cx * cx + cy * cy) * (ay - by)) / d
        val uy = ((ax * ax + ay * ay) * (cx - bx) + (bx * bx + by * by) * (ax - cx) + (cx * cx + cy * cy) * (bx - ax)) / d
        val r = sqrt((ax - ux) * (ax - ux) + (ay - uy) * (ay - uy))
        if (!r.isFinite() || r > 2e5f) return null
        return Triple(ux, uy, r)
    }

    private fun polyAzAlt(g: G2, cam: SkyCam, w: Float, h: Float, c: Int, pts: List<Pair<Double, Double>>) {
        var lx = Float.NaN; var ly = 0f
        for ((az, alt) in pts) { if (!cam.projAzAlt(az, alt)) { lx = Float.NaN; continue }
            if (!lx.isNaN() && abs(cam.px - lx) < w && abs(cam.py - ly) < h) ln(g, lx, ly, cam.px, cam.py, 1f, c); lx = cam.px; ly = cam.py }
    }
    private fun arc(g: G2, cam: SkyCam, w: Float, h: Float, c: Int, f: (Int) -> Pair<Double, Double>) =
        polyAzAlt(g, cam, w, h, c, (0..72).map { val (a, e) = f(it); Math.toDegrees(a) to Math.toDegrees(e) })

    /** Ecliptic (or celestial equator) drawn through the horizontal matrix. */
    private fun eclLine(g: G2, cam: SkyCam, w: Float, h: Float, m: FloatArray, ms: Long, c: Int, ecl: Boolean) {
        val eps = Math.toRadians(23.4393 - 0.013 * (AstroTime.jdFromMillis(ms) - AstroTime.J2000) / 36525.0)
        var lx = Float.NaN; var ly = 0f
        for (k in 0..120) { val l = Math.toRadians(k * 3.0)
            val x = cos(l).toFloat(); val y = if (ecl) (sin(l) * cos(eps)).toFloat() else sin(l).toFloat(); val z = if (ecl) (sin(l) * sin(eps)).toFloat() else 0f
            val e = m[0] * x + m[1] * y + m[2] * z; val n = m[3] * x + m[4] * y + m[5] * z; val u = m[6] * x + m[7] * y + m[8] * z
            if (u < -0.02f || !cam.proj(e, n, u)) { lx = Float.NaN; continue }
            if (!lx.isNaN() && abs(cam.px - lx) < w && abs(cam.py - ly) < h) ln(g, lx, ly, cam.px, cam.py, 1.2f, c); lx = cam.px; ly = cam.py }
    }
}

/** Pannable sky surface: one-finger drag pans with inertia, double tap zooms in, a tap selects the nearest object. */
class SkyView(val hgt: Float, val cam: SkyCam, val opt: SkyPainter.Opt, val time: () -> Long, val obs: () -> Observer, val onPick: (Int, Int) -> Unit) : Node() {
    private var lx = 0f; private var ly = 0f; private var sx = 0f; private var sy = 0f; private var moved = false; private var downT = 0L; private var lastTap = 0L
    private var vAz = 0.0; private var vAlt = 0.0; private var lastMove = 0L
    var target: Pair<Double, Double>? = null
    private var lastSig = ""
    private fun optSig() = "${opt.lines}${opt.names}${opt.conNames}${opt.planets}${opt.grid}${opt.ecliptic}${opt.equator}${opt.atmosphere}${opt.ground}${opt.milky}${opt.limitMag}${opt.meteors}${opt.cardinals}"
    override fun measure(width: Float): Float { w = width; h = hgt; return h }
    override fun draw(g: G2) {
        if (!(Ui.holdScroll && moved)) {
            if (abs(vAz) > .02 || abs(vAlt) > .02) { cam.az0 = (cam.az0 + vAz * Ui.dt * 60 + 360) % 360; cam.alt0 = (cam.alt0 + vAlt * Ui.dt * 60).coerceIn(4.0, 89.0)
                val k = Math.pow(0.06, Ui.dt.toDouble()); vAz *= k; vAlt *= k; Ui.frame() }
        }
        target?.let { (az, alt) -> var d = AMathL.norm180(az - cam.az0); val k = min(1.0, Ui.dt * 6.0); cam.az0 = (cam.az0 + d * k + 360) % 360; cam.alt0 += (alt.coerceIn(4.0, 89.0) - cam.alt0) * k
            if (abs(d) < .05 && abs(alt.coerceIn(4.0, 89.0) - cam.alt0) < .05) target = null; Ui.frame() }
        // v7 perf: while the view is still, the painted sky is served from a layer refreshed once per second of sky time
        val tt = time(); val sig = "${cam.az0.toFloat()}|${cam.alt0.toFloat()}|${cam.fov.toFloat()}|${opt.hashCode()}"
        val still = sig == lastSig && !moved; lastSig = sig
        val hud = "سمت ${Fa.d(cam.az0.roundToInt())}° · ارتفاع ${Fa.d(cam.alt0.roundToInt())}° · دید ${Fa.d(cam.fov.roundToInt())}°"
        val hw = g.textWidth(hud, 10f) + 20f; val hh = Theme.ts(10f) * 1.3f + 8f
        SkyPainter.reserved.clear(); SkyPainter.reserved += floatArrayOf(6f, h - 10f - hh - 4f, 14f + hw, h - 6f)
        if (still && !Ui.inCache) g.cached("gcSkyView|${w.toInt()}x${h.toInt()}|$sig|${tt / 1000L}|${optSig()}|${Theme.fontScale}", 0f, 0f, w, h) { c -> SkyPainter.paint(c, w, h, tt, obs(), cam, opt, 22f) }
        else SkyPainter.paint(g, w, h, tt, obs(), cam, opt, 22f)
        SkyPainter.reserved.clear()
        // HUD: view direction + field of view (opaque chip; the painter keeps labels out of its rectangle)
        g.rrect(10f, h - 10f - hh, hw, hh, hh / 2, 0xE6070A14.toInt())
        g.text(hud, 10f + hw / 2, h - 10f - hh / 2, 10f, 0xDDFFFFFF.toInt(), 0, 0)
    }
    override fun onTouch(e: TouchEvent): Boolean {
        when (e.type) {
            Ev.DOWN -> { Ui.holdScroll = true; lx = e.x; ly = e.y; sx = e.x; sy = e.y; moved = false; downT = e.time; vAz = 0.0; vAlt = 0.0; target = null; lastMove = e.time }
            Ev.MOVE -> {
                val dx = e.x - lx; val dy = e.y - ly
                if (abs(e.x - sx) + abs(e.y - sy) > 6f) moved = true
                if (moved) { val k = cam.fov / w
                    val dAz = -dx * k; val dAlt = dy * k
                    cam.az0 = (cam.az0 + dAz + 360) % 360; cam.alt0 = (cam.alt0 + dAlt).coerceIn(4.0, 89.0)
                    val dt = max(1L, e.time - lastMove).toDouble(); vAz = dAz * 16.0 / dt; vAlt = dAlt * 16.0 / dt; lastMove = e.time }
                lx = e.x; ly = e.y
            }
            Ev.UP -> { Ui.holdScroll = false
                if (e.time - lastMove > 80) { vAz = 0.0; vAlt = 0.0 }
                if (!moved) {
                    if (e.time - lastTap < 300) { cam.fov = (cam.fov / 1.8).coerceAtLeast(12.0); lastTap = 0L }
                    else { lastTap = e.time; pick(e.x, e.y) }
                } }
            Ev.CANCEL -> Ui.holdScroll = false
        }
        Ui.frame(); return true
    }
    private fun pick(x: Float, y: Float) {
        var best = -1; var bd = 30f * 30f
        for ((i, hgt) in SkyPainter.hits.withIndex()) { val d = (hgt[0] - x).pow(2) + (hgt[1] - y).pow(2); if (d < bd) { bd = d; best = i } }
        if (best >= 0) { val hh = SkyPainter.hits[best]; onPick(hh[2].toInt(), hh[3].toInt()) } else onPick(-1, -1)
    }
    override fun intercept(e: TouchEvent) = false
}

/** planetarium: the real sky over the chosen place, any moment, with stars, constellations, planets and the Milky Way. */
object Planetarium : FPage() {
    val cam = SkyCam(180.0, 46.0, 100.0)
    val opt = SkyPainter.Opt()
    private var offset = 0L          // simulated − real (ms)
    private var speed = 0            // index into SPEEDS
    private val SPEEDS = longArrayOf(1, 60, 600, 3600, 86400 / 4)
    private val SPEED_FA = listOf("زنده", "۶۰×", "۱۰ دقیقه/ثانیه", "۱ ساعت/ثانیه", "۶ ساعت/ثانیه")
    private var playBase = 0L; private var playReal = 0L
    private var sel: Pair<Int, Int> = -1 to -1
    private var app: NojumApp? = null

    fun now(): Long {
        if (speed == 0) return Feat.now + offset
        val sim = playBase + (System.currentTimeMillis() - playReal) * SPEEDS[speed]; Ui.frame(); return sim
    }
    private fun setSpeed(i: Int) { val t = now(); speed = i; playBase = t; playReal = System.currentTimeMillis(); if (i == 0) offset = t - Feat.now }
    private fun shift(ms: Long) { if (speed == 0) offset += ms else playBase += ms; Ui.frame(); refresh() }
    fun obs(): Observer { val c = PlaceStore.current; return Observer(c.lat, c.lon, c.elev) }

    override fun onOpen(app: NojumApp) { this.app = app; PlaceStore.init(app.s)
        val kv = app.s.kv
        opt.lines = kv.bool("pl.lines", true); opt.names = kv.bool("pl.names", true); opt.conNames = kv.bool("pl.con", true); opt.grid = kv.bool("pl.grid", false)
        opt.ecliptic = kv.bool("pl.ecl", true); opt.equator = kv.bool("pl.eq", false); opt.atmosphere = kv.bool("pl.atm", true); opt.ground = kv.bool("pl.ground", true)
        opt.milky = kv.bool("pl.milky", true); opt.meteors = kv.bool("pl.meteor", true); opt.limitMag = kv.float("pl.mag", 5.6f)
        // first open: face the brightest planet above the horizon, else south
        if (!inited) { inited = true; val b = SkyModel.bodies(now(), obs()).filter { it.alt > 8 && it.body != AB.SUN }.minByOrNull { it.mag }
            if (b != null) { cam.az0 = b.az; cam.alt0 = b.alt.coerceIn(10.0, 60.0) } }
    }
    private var inited = false

    override fun content(app: NojumApp): List<Node> {
        this.app = app
        val out = ArrayList<Node>()
        val t = now()
        out += GlassCard(Column(arrayListOf(
            SkyView(520f, cam, opt, { now() }, { obs() }) { kind, idx -> sel = kind to idx; refresh() },
            object : Custom(52f, null, { g, w, h -> val tt = now(); val c = PlaceStore.current
                // v12 bug 13: date/time and place on two right-aligned lines (the place no longer floats low-left)
                val l1 = Theme.ts(13f) * 1.3f
                g.text("${FT.jLong(FT.jdnOf(tt))} · ${FT.hms(tt)}", w - 8f, l1 / 2 + 4f, 13f, if (speed == 0 && abs(offset) < 60_000) Theme.TEXT else FW.AMBER, 1, 2)
                g.text("به افق ${c.name} · ${FT.num(abs(c.lat), 2)}° ${if (c.lat >= 0) "ش" else "ج"} · ${FT.num(abs(c.lon), 2)}° ${if (c.lon >= 0) "ق" else "غ"}", w - 8f, l1 + 6f + Theme.ts(11.5f) * .65f, 11.5f, Theme.TEXT3, 1, 0)
                if (speed != 0) Ui.frame() else Ui.ambient() }) { override fun measure(width: Float): Float { fixedH = Theme.ts(13f) * 1.3f + Theme.ts(11.5f) * 1.3f + 14f; return super.measure(width) } }), gap = 6f), pad = 6f, glow = 0xFF6F9BFF.toInt())
        // v12: in daylight the stars are (correctly) not visible — offer a jump to tonight's astronomical night
        run { val sunAlt = SkyModel.bodies(t, obs())[0].alt
            if (sunAlt > -12) out += FW.card(FW.title("الان روز یا گرگ‌ومیش است", "ستاره‌ها در نور خورشید دیده نمی‌شوند؛ آسمان امشب را ببینید"),
                FW.pills(listOf("آسمان امشب (پایان شفق نجومی)" to { val z = FT.zone(); val o = obs()
                    val tw = try { RiseSet.twilight(FT.localDate(FT.jdnOf(t)), z, o) } catch (_: Throwable) { null }
                    val target = tw?.astronomicalDusk ?: (FT.midnight(FT.jdnOf(t), z) + 22 * 3_600_000L)
                    val tgt = if (target < t) target + 86_400_000L else target
                    if (speed == 0) offset += tgt - now() else playBase += tgt - now(); refresh() }), FW.VIOLET)) }
        // selected object
        val (kind, idx) = sel
        if (kind >= 0) out += info(kind, idx, t)
        out += FW.card(FW.title("زمان"),
            SelChips(SPEED_FA, speed, FW.BLUE, 12.5f) { setSpeed(it); refresh() },
            FW.pills(listOf("−۱ روز" to { shift(-86_400_000L) }, "−۱ ساعت" to { shift(-3_600_000L) }, "اکنون" to { offset = 0; speed = 0; refresh() }, "+۱ ساعت" to { shift(3_600_000L) }, "+۱ روز" to { shift(86_400_000L) }), FW.BLUE),
            FW.pills(listOf("−۱ ماه" to { shift(-30L * 86_400_000L) }, "−۱ سال" to { shift(-365L * 86_400_000L) }, "+۱ سال" to { shift(365L * 86_400_000L) }, "+۱ ماه" to { shift(30L * 86_400_000L) }), FW.VIOLET))
        out += FW.card(FW.title("بزرگ‌نمایی و جهت"),
            FW.pills(listOf("دورتر" to { cam.fov = (cam.fov * 1.35).coerceAtMost(150.0); Ui.frame() }, "نزدیک‌تر" to { cam.fov = (cam.fov / 1.35).coerceAtLeast(12.0); Ui.frame() }, "سرسو (بالای سر)" to { look(cam.az0, 89.0) })),
            FW.pills(listOf("شمال" to { look(0.0, 25.0) }, "شرق" to { look(90.0, 25.0) }, "جنوب" to { look(180.0, 25.0) }, "غرب" to { look(270.0, 25.0) }), FW.AMBER),
            FW.note("با یک انگشت آسمان را بکشید؛ دو ضربه برای بزرگ‌نمایی؛ یک ضربه روی ستاره یا سیاره برای مشخصات.", 1))
        // find objects
        val bodies = SkyModel.bodies(t, obs())
        out += FW.card(FW.title("پیدا کن", "سیاره یا ستاره را بزنید تا دید به سمتش برود"),
            SelChips(bodies.map { it.body.fa + if (it.alt < 0) " (زیر افق)" else "" }, -1, FW.AMBER, 12.5f) { i -> val b = SkyModel.bodies(now(), obs())[i]; look(b.az, b.alt); sel = 1 to i; refresh() },
            SelChips(BRIGHT.map { it.second }, -1, FW.BLUE, 12f) { i -> val s = StarCatalog.byName(BRIGHT[i].first) ?: return@SelChips
                val hz = StarCatalog.horizontal(s, now(), obs()); look(hz.azimuthDeg, hz.altitudeDeg); sel = 0 to s.index; refresh() })
        // layers
        val kv = app.s.kv
        fun tog(t: String, k: String, get: () -> Boolean, set: (Boolean) -> Unit) = ListItem(t, null, "eye", trailing = Switch(get()) { set(it); kv.put(k, it); Ui.frame() })
        out += FW.card(FW.title("لایه‌ها"),
            tog("خطوط صورت‌های فلکی", "pl.lines", { opt.lines }) { opt.lines = it }, tog("نام صورت‌های فلکی", "pl.con", { opt.conNames }) { opt.conNames = it },
            tog("نام ستاره‌ها و سیارات", "pl.names", { opt.names }) { opt.names = it }, tog("دایره‌البروج (مسیر خورشید)", "pl.ecl", { opt.ecliptic }) { opt.ecliptic = it },
            tog("استوای سماوی", "pl.eq", { opt.equator }) { opt.equator = it }, tog("شبکه‌ی سمت و ارتفاع", "pl.grid", { opt.grid }) { opt.grid = it },
            tog("کهکشان راه شیری", "pl.milky", { opt.milky }) { opt.milky = it }, tog("جو (رنگ واقعی آسمان روز و شب)", "pl.atm", { opt.atmosphere }) { opt.atmosphere = it },
            tog("زمین و افق", "pl.ground", { opt.ground }) { opt.ground = it }, tog("شهاب‌ها", "pl.meteor", { opt.meteors }) { opt.meteors = it },
            FW.title("کم‌نورترین ستاره (قدر)", "بیشتر = ستاره‌های بیشتر"),
            Slider(opt.limitMag, 3f, 6.5f, .1f, format = { FT.num(it.toDouble(), 1) }) { opt.limitMag = it; kv.put("pl.mag", it); Ui.frame() })
        out += FW.card(FW.pills(listOf("آسمان سه‌بعدی با حسگر گوشی" to { app.host.openScene("sky") }, "طلوع و غروب" to { Feat.openFeature(app, "sunscene") })),
            FW.note("ستاره‌ها از کاتالوگ HYG (قدر تا ۶٫۵)، خطوط صورت‌های فلکی از Stellarium و موقعیت سیارات، ماه و خورشید از محاسبات VSOP87/ELP همین برنامه است.", 1))
        return out
    }
    private fun look(az: Double, alt: Double) { (root?.let { findView(it) })?.target = az to alt; Ui.frame() }
    private fun findView(n: Node): SkyView? { if (n is SkyView) return n; for (k in n.kids) findView(k)?.let { return it }; return null }

    private val BRIGHT = listOf("Sirius" to "شباهنگ", "Vega" to "واقع (نسر واقع)", "Arcturus" to "سماک رامح", "Capella" to "عیوق", "Rigel" to "رجل الجبار", "Betelgeuse" to "ابط الجوزا",
        "Aldebaran" to "دبران", "Antares" to "قلب العقرب", "Spica" to "سماک اعزل", "Altair" to "نسر طائر", "Deneb" to "ذنب الدجاجه", "Polaris" to "ستاره‌ی قطبی", "Regulus" to "قلب الاسد", "Canopus" to "سهیل")

    private fun info(kind: Int, idx: Int, t: Long): Node {
        val o = obs()
        if (kind == 1) {
            val b = SkyModel.bodies(t, o).getOrNull(idx) ?: return Spacer(0f)
            val r = try { RiseSet.of(b.body, FT.localDate(FT.jdnOf(t)), FT.zone(), o) } catch (_: Throwable) { null }
            val con = try { Constellations.ofBody(b.body, t, o).fa } catch (_: Throwable) { "—" }
            return FW.card(FW.title(b.body.fa + " · " + b.body.en), FW.tiles(listOf(
                Triple("ارتفاع", "${FT.num(b.alt, 1)}°", if (b.alt > 0) FW.BLUE else Theme.RED), Triple("سمت", "${FT.num(b.az, 0)}° ${dir(b.az)}", FW.AMBER), Triple("قدر ظاهری", FT.num(b.mag, 1), Theme.accent),
                Triple("صورت فلکی", con, FW.VIOLET), Triple("طلوع", r?.rise?.let { FT.hm(it) } ?: "—", 0xFFFFB25E.toInt()), Triple("غروب", r?.set?.let { FT.hm(it) } ?: "—", 0xFFFF8A4C.toInt())), 3, 62f, 14f),
                FW.note(if (b.alt > 0) "اکنون بالای افق است" + (if (b.mag < 2 && b.body != AB.SUN) " و با چشم غیرمسلح دیده می‌شود." else ".") else "اکنون زیر افق است.", 1), glow = SkyPainter.PCOL[b.body] ?: 0)
        }
        val s = StarCatalog.stars.getOrNull(idx) ?: return Spacer(0f)
        val hz = StarCatalog.horizontal(s, t, o)
        return FW.card(FW.title(listOf(s.nameFa, s.name, s.designation).filter { it.isNotEmpty() }.joinToString(" · ").ifEmpty { "ستاره‌ی HIP ${s.hip}" }), FW.tiles(listOf(
            Triple("قدر", FT.num(s.mag, 2), Theme.accent), Triple("ارتفاع", "${FT.num(hz.altitudeDeg, 1)}°", if (hz.altitudeDeg > 0) FW.BLUE else Theme.RED), Triple("سمت", "${FT.num(hz.azimuthDeg, 0)}° ${dir(hz.azimuthDeg)}", FW.AMBER),
            Triple("صورت فلکی", s.constellation.fa, FW.VIOLET), Triple("بُعد", "${FT.num(s.raDeg / 15, 2)}h", FW.BLUE), Triple("میل", "${FT.num(s.decDeg, 1)}°", FW.BLUE)), 3, 62f, 14f),
            FW.note(if (s.nameAr.isNotEmpty()) "نام عربی: ${s.nameAr}" else "رنگ ستاره از شاخص B−V محاسبه شده است.", 1), glow = s.rgb or 0xFF000000.toInt())
    }
    private fun dir(az: Double) = listOf("شمال", "شمال‌شرق", "شرق", "جنوب‌شرق", "جنوب", "جنوب‌غرب", "غرب", "شمال‌غرب")[(((az + 22.5) % 360) / 45).toInt()]
}

/** Home hero: the real sky over the user's place right now, animated (twinkle, meteors, drifting clouds). */
object LiveSkyCard {
    private val cam = SkyCam(180.0, 22.0, 120.0)
    private val opt = SkyPainter.Opt(lines = false, names = false, conNames = false, grid = false, ecliptic = false, limitMag = 4.8f)
    private val clouds = FloatArray(18).also { val r = java.util.Random(9); for (i in it.indices) it[i] = r.nextFloat() }
    fun node(app: NojumApp, onTap: () -> Unit): Node = GlassCard(Custom(230f, onTap) { g, w, h ->
        val t = System.currentTimeMillis(); val o = Planetarium.obs()
        val sun = SkyModel.bodies(t, o)[0]
        // face the sun by day, the south (or the Moon) by night
        val moon = SkyModel.bodies(t, o)[1]
        cam.az0 = when { sun.alt > -6 -> sun.az; moon.alt > 5 -> moon.az; else -> 180.0 }
        cam.alt0 = 22.0
        opt.lines = app.s.kv.bool("home.sky.lines", true); opt.conNames = opt.lines; opt.meteors = app.s.kv.bool("home.sky.meteor", true); opt.cardinals = false
        // v7 perf: the sky moves ~0.25°/min, so the full star/Milky-Way paint is cached as a layer for 30 s;
        // only the drifting clouds and twinkle overlay are drawn per frame.
        val bucket = t / 30_000L
        SkyPainter.reserved.clear(); SkyPainter.reserved += floatArrayOf(0f, h - 80f, w, h)
        if (Ui.inCache) SkyPainter.paint(g, w, h, t, o, cam, opt, 20f, .9f)
        else g.cached("gcLiveSky|${w.toInt()}x${h.toInt()}|$bucket|${opt.lines}|${Theme.paletteKey}", 0f, 0f, w, h) { c -> SkyPainter.paint(c, w, h, bucket * 30_000L, o, cam, opt, 20f, .9f) }
        SkyPainter.reserved.clear()
        // drifting clouds (cheap radial puffs)
        if (app.s.kv.bool("home.sky.clouds", true) && !Ui.lite) {
            val day = ((sun.alt + 6) / 16).toFloat().coerceIn(0f, 1f); val cc = C.mix(0xFF2A2E48.toInt(), 0xFFFFFFFF.toInt(), day)
            g.save(); g.clipRRect(0f, 0f, w, h, 20f)
            for (i in 0 until app.s.kv.float("home.sky.cloudN", 6f).toInt().coerceIn(0, 6)) { val sp = 6f + clouds[i] * 10f; val x = ((clouds[i + 6] * w + Ui.sec() * sp) % (w + 240f)) - 120f; val y = h * (.12f + clouds[i + 12] * .35f)
                for (k in 0 until 4) g.radial(x + k * 26f - 40f, y + (if (k % 2 == 0) 0f else -8f), 34f, intArrayOf(C.a(cc, .16f), C.a(cc, 0f))) }
            g.restore(); Ui.ambient()
        }
        // overlay text
        // v12.0.11 (bug 37d): drawn EXACT — the light-theme colour adaptation used to turn this dark scrim into a white band;
        // the place name is not repeated here (the page header already shows it)
        val stat = when { sun.alt > 6 -> "روز · ارتفاع خورشید ${FT.num(sun.alt, 0)}°"; sun.alt > -6 -> "گرگ‌ومیش"; sun.alt > -18 -> "شفق"; else -> "شب · ستاره‌ها پیداست" }
        g.exact { e ->
            e.gradRRect(0f, h - 78f, w, 78f, 20f, 0f, h - 78f, 0f, h, intArrayOf(0x00000000, 0xB3000000.toInt()))
            e.text(e.ellip("آسمان همین لحظه", w - 130f, 14f, 2), w - 14f, h - 40f, 14f, -1, 1, 2)
            e.text(stat, w - 14f, h - 18f, 11.5f, 0xDDFFFFFF.toInt(), 1, 0)
            e.rrect(10f, h - 44f, 96f, 30f, 15f, 0x66000000); e.strokeRRect(10f, h - 44f, 96f, 30f, 15f, 1f, 0xB3FFFFFF.toInt()); e.text("افلاک‌نما ←", 58f, h - 29f, 12f, -1, 0, 2)
        }
    }, pad = 0f, glow = 0xFF6F9BFF.toInt())
}
