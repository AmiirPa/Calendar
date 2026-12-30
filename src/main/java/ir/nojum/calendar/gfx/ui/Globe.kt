package ir.nojum.calendar.gfx.ui

import kotlin.math.*

/** Decoded texture (ARGB pixels). */
class Tex(val px: IntArray, val w: Int, val h: Int) {
    /** Bilinear sample at (u, v) in 0..1 (u wraps). Returns packed RGB in [out] as floats 0..255. */
    fun sample(u0: Float, v0: Float, out: FloatArray) {
        var u = u0 - floor(u0); val v = v0.coerceIn(0f, 1f)
        val fx = u * w - .5f; val fy = v * h - .5f
        var x0 = floor(fx).toInt(); val y0 = floor(fy).toInt().coerceIn(0, h - 1); val y1 = (y0 + 1).coerceAtMost(h - 1)
        val tx = fx - floor(fx); val ty = (fy - floor(fy)).let { if (fy < 0f) 0f else it }
        if (x0 < 0) x0 += w; val x1 = if (x0 + 1 >= w) 0 else x0 + 1
        val a = px[y0 * w + x0]; val b = px[y0 * w + x1]; val c = px[y1 * w + x0]; val d = px[y1 * w + x1]
        for (k in 0..2) { val s = 16 - 8 * k
            val top = ((a shr s) and 255) * (1 - tx) + ((b shr s) and 255) * tx
            val bot = ((c shr s) and 255) * (1 - tx) + ((d shr s) and 255) * tx
            out[k] = top * (1 - ty) + bot * ty }
    }
}

/** Texture loader installed by the backend (Android: BitmapFactory from assets; JVM: ImageIO / ImageMagick). */
object TexPix {
    @Volatile @JvmStatic var loader: ((String, Int) -> Tex?)? = null
    /** v13.1 (sky-tab stalls on the phone): decoded textures are CACHED (was: every globe render decoded a 4096×2048 WebP into a
     *  new 32 MB bitmap + 32 MB IntArray → GC storms that slowed the whole app). A request decodes the original asset scaled to its width
     *  bucket, once; the cache is bounded to [BUDGET] bytes (LRU). */
    private const val BUDGET = 40L shl 20
    private val cache = object : LinkedHashMap<String, Tex>(16, .75f, true) {}
    private var bytes = 0L
    /** review M3 (regression from a43aca5, which deleted the «_1k»/«_2k» assets): the cache is keyed by asset AND requested width
     *  bucket (power of two). A request is served by its own bucket or by an already-decoded LARGER one (no extra memory, sharper);
     *  a smaller decode is never handed to a bigger globe, and a small tile no longer pins a full-size decode it did not ask for. */
    private fun bucket(maxW: Int): Int { var w = 256; while (w < maxW && w < 8192) w *= 2; return w }
    fun load(asset: String, maxW: Int): Tex? {
        val b = bucket(maxW); val key = "$asset@$b"
        synchronized(cache) {
            cache[key]?.let { return it }
            var best: Tex? = null; var bestB = Int.MAX_VALUE
            for ((k, t) in cache) { val at = k.lastIndexOf('@'); if (at <= 0 || k.substring(0, at) != asset) continue
                val kb = k.substring(at + 1).toIntOrNull() ?: continue; if (kb >= b && kb < bestB) { best = t; bestB = kb } }
            if (best != null) return best
        }
        val t = try { loader?.invoke(asset, b) } catch (_: Throwable) { null } ?: return null
        synchronized(cache) { cache[key]?.let { bytes -= it.px.size * 4L }; cache[key] = t; bytes += t.px.size * 4L
            val it = cache.entries.iterator(); while (bytes > BUDGET && it.hasNext()) { val e = it.next(); if (e.key == key) continue; bytes -= e.value.px.size * 4L; it.remove() } }
        return t
    }
    /** Texture width that covers a disc of [discPx] device pixels (half the globe spans the disc → 2·px), power of two, ≤ 2048 in 2D. */
    fun widthFor(discPx: Int): Int { var w = 512; while (w < discPx * 2 && w < 2048) w *= 2; return w }
    fun trim() { synchronized(cache) { cache.clear(); bytes = 0L } }
    /** Bytes currently held (diagnostics / MemTrim). */
    fun heldBytes(): Long = synchronized(cache) { bytes }
}

/**
 * v13 photoreal CPU globe renderer for the 2D screens (sky tab hero, Earth / Moon tiles, day page). Runs on a worker thread
 * through [G2.async]; the result is cached per (size, time bucket), so nothing is re-rendered per frame.
 *  - Earth: bilinear day map, night-side city lights behind a soft terminator (civil-twilight width), clouds lit by the Sun,
 *    ocean sun glint from the specular mask, limb darkening, Rayleigh-tinted atmosphere rim + outer halo, 2×2 supersampled edge.
 *  - Moon: bilinear albedo, Lommel–Seeliger + Lambert mix (flat full Moon like the real one), correct phase from the Sun direction,
 *    faint earthshine on the dark side.
 * View/Sun vectors are in a right-handed frame: x right, y up, z toward the viewer.
 */
object Globe {
    private fun smooth(a: Float, b: Float, x: Float): Float { val t = ((x - a) / (b - a)).coerceIn(0f, 1f); return t * t * (3 - 2 * t) }

    /**
     * @param size output square size in px (the disc fills [discK] of it; the rest is atmosphere halo)
     * @param viewLatDeg / viewLonDeg sub-viewer point (the centre of the disc)
     * @param sunLatDeg / sunLonDeg sub-solar point
     */
    fun earth(size: Int, viewLatDeg: Double, viewLonDeg: Double, sunLatDeg: Double, sunLonDeg: Double,
              day: Tex, night: Tex?, clouds: Tex?, spec: Tex?, discK: Float = .86f): IntArray {
        val out = IntArray(size * size)
        val R = size * discK / 2f; val c0 = size / 2f
        val vl = Math.toRadians(viewLatDeg); val vo = Math.toRadians(viewLonDeg)
        // Sun direction in Earth-fixed coordinates (x toward lon 0 on the equator, y toward lon 90E, z north)
        val sl = Math.toRadians(sunLatDeg); val so = Math.toRadians(sunLonDeg)
        val sx = (cos(sl) * cos(so)).toFloat(); val sy = (cos(sl) * sin(so)).toFloat(); val sz = sin(sl).toFloat()
        // view basis in Earth-fixed coords: forward f (toward viewer), east e, north n
        val fx = (cos(vl) * cos(vo)).toFloat(); val fy = (cos(vl) * sin(vo)).toFloat(); val fz = sin(vl).toFloat()
        val ex = (-sin(vo)).toFloat(); val ey = cos(vo).toFloat(); val ez = 0f
        val nx = (-sin(vl) * cos(vo)).toFloat(); val ny = (-sin(vl) * sin(vo)).toFloat(); val nz = cos(vl).toFloat()
        // Sun in view coords (for glint / rim)
        val svx = sx * ex + sy * ey + sz * ez; val svy = sx * nx + sy * ny + sz * nz; val svz = sx * fx + sy * fy + sz * fz
        val hl = sqrt(svx * svx + svy * svy + (svz + 1f) * (svz + 1f)).coerceAtLeast(1e-4f)
        val hx = svx / hl; val hy = svy / hl; val hz = (svz + 1f) / hl
        val d = FloatArray(3); val nt = FloatArray(3); val cl = FloatArray(3); val sp = FloatArray(3)
        val TWO_PI = (2 * PI).toFloat(); val PIf = PI.toFloat()
        for (py in 0 until size) for (pxl in 0 until size) {
            val dx0 = pxl + .5f - c0; val dy0 = py + .5f - c0; val rr = sqrt(dx0 * dx0 + dy0 * dy0)
            if (rr > R + 1.5f) {   // outer atmosphere halo (scattered light, brightest toward the Sun side)
                val t = ((rr - R) / (size / 2f - R)).coerceIn(0f, 1f); if (t >= 1f) continue
                val dirx = dx0 / rr; val diry = -dy0 / rr
                val sunSide = (dirx * svx + diry * svy).coerceIn(-1f, 1f)
                val k = (1f - t).pow(3f) * (.35f + .65f * smooth(-.4f, .6f, sunSide + .35f * svz))
                val a = (k * 200f).toInt().coerceIn(0, 255); if (a <= 0) continue
                out[py * size + pxl] = (a shl 24) or (0x6F shl 16) or (0xB4 shl 8) or 0xFF
                continue
            }
            var ar = 0f; var ag = 0f; var ab = 0f; var cov = 0
            val ss = if (rr > R - 2f) 2 else 1
            for (sj in 0 until ss) for (si in 0 until ss) {
                val qx = (pxl + (si + .5f) / ss - c0) / R; val qy = -(py + (sj + .5f) / ss - c0) / R
                val d2 = qx * qx + qy * qy; if (d2 > 1f) continue
                val qz = sqrt(1f - d2)
                // normal in Earth-fixed
                val wx = qx * ex + qy * nx + qz * fx; val wy = qx * ey + qy * ny + qz * fy; val wz = qx * ez + qy * nz + qz * fz
                val lat = asin(wz.coerceIn(-1f, 1f)); val lon = atan2(wy, wx)
                val u = lon / TWO_PI + .5f; val v = .5f - lat / PIf
                day.sample(u, v, d)
                val ndl = wx * sx + wy * sy + wz * sz
                val lit = smooth(-.10f, .12f, ndl)
                val lamb = (.18f + .95f * max(ndl, 0f)).coerceAtMost(1.05f)
                var r = d[0] * lamb; var g = d[1] * lamb; var b = d[2] * lamb
                // clouds
                if (clouds != null) { clouds.sample(u, v, cl); val ca = (cl[0] / 255f).pow(1.25f) * .85f
                    val cv = 255f * (.10f + .95f * max(ndl, 0f)).coerceAtMost(1f)
                    r = r * (1 - ca) + cv * ca; g = g * (1 - ca) + cv * ca; b = b * (1 - ca) + cv * ca * 1.02f }
                // day/night blend with city lights
                r *= lit; g *= lit; b *= lit
                if (night != null && lit < .999f) { night.sample(u, v, nt); val k = (1f - lit) * 1.15f
                    val cloudDim = if (clouds != null) 1f - (cl[0] / 255f) * .8f else 1f
                    r += nt[0] * k * cloudDim; g += nt[1] * k * .92f * cloudDim; b += nt[2] * k * .7f * cloudDim }
                // ocean glint
                if (spec != null && ndl > 0f) { spec.sample(u, v, sp); val m = sp[0] / 255f
                    if (m > .05f) { val nh = (qx * hx + qy * hy + qz * hz).coerceAtLeast(0f); val gl = nh.pow(140f) * m * 110f * lit + nh.pow(14f) * m * 14f * lit
                        r += gl; g += gl * .97f; b += gl * .9f } }
                // limb darkening + atmosphere rim (blue on the day side, thin on the night side)
                val limb = .72f + .28f * qz
                r *= limb; g *= limb; b *= limb
                val rim = (1f - qz).pow(2.6f); val day2 = smooth(-.25f, .35f, ndl)
                r += rim * (60f * day2 + 6f); g += rim * (130f * day2 + 10f); b += rim * (255f * day2 + 26f)
                ar += r; ag += g; ab += b; cov++
            }
            if (cov == 0) continue
            val n = cov.toFloat(); val alpha = (cov * 255 / (ss * ss))
            out[py * size + pxl] = (alpha shl 24) or ((ar / n).toInt().coerceIn(0, 255) shl 16) or ((ag / n).toInt().coerceIn(0, 255) shl 8) or (ab / n).toInt().coerceIn(0, 255)
        }
        return out
    }

    /**
     * Moon disc filling the whole square.
     * @param sunX / sunY / sunZ Sun direction in view coords (x right, y up, z toward the viewer); z = −cos(phase angle)… i.e. a full
     * Moon has the Sun behind the viewer (z > 0).
     * @param rotDeg rotation of the texture about the view axis (position angle of the lunar north pole), [libLon] longitude shift
     */
    fun moon(size: Int, tex: Tex, sunX: Float, sunY: Float, sunZ: Float, rotDeg: Float = 0f, libLonDeg: Float = 0f, earthshine: Float = .045f): IntArray {
        val out = IntArray(size * size); val R = size / 2f
        val sl = sqrt(sunX * sunX + sunY * sunY + sunZ * sunZ).coerceAtLeast(1e-5f); val lx = sunX / sl; val ly = sunY / sl; val lz = sunZ / sl
        val cr = cos(Math.toRadians(rotDeg.toDouble())).toFloat(); val sr = sin(Math.toRadians(rotDeg.toDouble())).toFloat()
        val col = FloatArray(3); val TWO_PI = (2 * PI).toFloat(); val PIf = PI.toFloat(); val lib = Math.toRadians(libLonDeg.toDouble()).toFloat()
        for (py in 0 until size) for (pxl in 0 until size) {
            val dx0 = pxl + .5f - R; val dy0 = py + .5f - R; if (dx0 * dx0 + dy0 * dy0 > (R + 1f) * (R + 1f)) continue
            var ar = 0f; var ag = 0f; var ab = 0f; var cov = 0
            val edge = dx0 * dx0 + dy0 * dy0 > (R - 2f) * (R - 2f); val ss = if (edge) 2 else 1
            for (sj in 0 until ss) for (si in 0 until ss) {
                val qx = (pxl + (si + .5f) / ss - R) / R; val qy = -(py + (sj + .5f) / ss - R) / R
                val d2 = qx * qx + qy * qy; if (d2 > 1f) continue
                val qz = sqrt(1f - d2)
                // texture frame: rotate the screen normal by the pole position angle
                val tx = qx * cr - qy * sr; val ty = qx * sr + qy * cr
                val lat = asin(ty.coerceIn(-1f, 1f)); val lon = atan2(tx, qz) + lib
                tex.sample(lon / TWO_PI + .5f, .5f - lat / PIf, col)
                val mu0 = qx * lx + qy * ly + qz * lz
                // Lommel–Seeliger (lunar regolith) mixed with Lambert → flat-looking full Moon, crisp terminator
                val ls = if (mu0 > 0f) 2f * mu0 / (mu0 + qz) else 0f
                val lit = (.62f * ls + .38f * max(mu0, 0f)) * smooth(-.02f, .05f, mu0)
                val k = (lit * 1.08f + earthshine * (1f - smooth(-.15f, .05f, mu0))).coerceAtMost(1.25f)
                ar += col[0] * k; ag += col[1] * k; ab += col[2] * k * .98f; cov++
            }
            if (cov == 0) continue
            val n = cov.toFloat(); val alpha = cov * 255 / (ss * ss)
            out[py * size + pxl] = (alpha shl 24) or ((ar / n).toInt().coerceIn(0, 255) shl 16) or ((ag / n).toInt().coerceIn(0, 255) shl 8) or (ab / n).toInt().coerceIn(0, 255)
        }
        return out
    }

    /** Sun direction (view coords) for a Moon of illuminated fraction [illum] whose bright limb points at screen angle
     *  [limbDeg] (0 = right, 90 = up). */
    fun moonSun(illum: Double, limbDeg: Double): FloatArray {
        val i = acos((2 * illum - 1).coerceIn(-1.0, 1.0))   // phase angle: 0 full, π new
        val a = Math.toRadians(limbDeg)
        return floatArrayOf((sin(i) * cos(a)).toFloat(), (sin(i) * sin(a)).toFloat(), cos(i).toFloat())
    }
}
