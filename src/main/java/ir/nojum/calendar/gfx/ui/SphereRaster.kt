package ir.nojum.calendar.gfx.ui

import kotlin.math.*

/**
 * CPU sphere renderer used for 2D planet/moon thumbnails in the UI (dashboard moon phase, planet chips, widget).
 * Pure Kotlin, shared by the Android and java.awt backends so previews match the device pixel-for-pixel.
 * Lighting model mirrors the GL planet shader: Lambert with soft terminator, limb darkening, faint earthshine.
 */
object SphereRaster {
    /**
     * @param tex equirectangular ARGB pixels (tw×th)
     * @param size output square size in px
     * @param lightDeg direction of the Sun projected on the screen (0 = from the right, 90 = from below), degrees
     * @param illum illuminated fraction 0..1 (sets the phase angle)
     * @param rotDeg longitude rotation of the texture
     * @param atmo rim glow colour (0 = none)
     */
    fun render(tex: IntArray, tw: Int, th: Int, size: Int, lightDeg: Float, illum: Float, rotDeg: Float = 0f, atmo: Int = 0, earthshine: Float = 0.06f): IntArray {
        val out = IntArray(size * size)
        val phaseAngle = acos((2 * illum - 1).coerceIn(-1f, 1f))
        val la = lightDeg * PI.toFloat() / 180f
        val lx = cos(la) * sin(phaseAngle); val ly = sin(la) * sin(phaseAngle); val lz = cos(phaseAngle)
        val r = size / 2f; val rot = rotDeg * PI.toFloat() / 180f
        val ar = (atmo shr 16 and 255) / 255f; val ag = (atmo shr 8 and 255) / 255f; val ab = (atmo and 255) / 255f
        for (py in 0 until size) for (px in 0 until size) {
            // 2x2 supersampled edge
            var accR = 0f; var accG = 0f; var accB = 0f; var cov = 0f
            for (s in 0 until 4) {
                val sx = (px + 0.25f + (s and 1) * 0.5f - r) / r; val sy = (py + 0.25f + (s shr 1) * 0.5f - r) / r
                val d2 = sx * sx + sy * sy
                if (d2 > 1f) continue
                val nz = sqrt(1f - d2)
                val lat = asin(-sy); val lon = atan2(sx, nz) + rot
                var u = (lon / (2 * PI.toFloat()) + 0.5f) % 1f; if (u < 0) u += 1f
                val v = (0.5f - lat / PI.toFloat()).coerceIn(0f, 0.9999f)
                val c = bilinear(tex, tw, th, u, v)   // v13: bilinear (was nearest texel → blocky / shimmering planets)
                val ndl = sx * lx + sy * ly + nz * lz
                val lit = smooth(-0.06f, 0.16f, ndl) * (0.55f + 0.75f * max(ndl, 0f)).coerceAtMost(1.15f) + earthshine * (1f - smooth(-0.2f, 0.1f, ndl))
                val limb = 0.75f + 0.25f * nz
                accR += ((c shr 16) and 255) * lit * limb; accG += ((c shr 8) and 255) * lit * limb; accB += (c and 255) * lit * limb
                if (atmo != 0) { val rim = (1f - nz).pow(3f) * max(0f, ndl + 0.3f) * 255f; accR += rim * ar; accG += rim * ag; accB += rim * ab }
                cov += 1f
            }
            if (cov == 0f) continue
            val n = cov
            out[py * size + px] = ((cov / 4f * 255).toInt() shl 24) or ((accR / n).toInt().coerceIn(0, 255) shl 16) or ((accG / n).toInt().coerceIn(0, 255) shl 8) or (accB / n).toInt().coerceIn(0, 255)
        }
        return out
    }
    private fun bilinear(t: IntArray, tw: Int, th: Int, u: Float, v: Float): Int {
        val fx = u * tw - .5f; val fy = (v * th - .5f).coerceIn(0f, th - 1f)
        var x0 = floor(fx).toInt(); val y0 = fy.toInt(); val y1 = (y0 + 1).coerceAtMost(th - 1); val ax = fx - floor(fx); val ay = fy - y0
        if (x0 < 0) x0 += tw; if (x0 >= tw) x0 -= tw; val x1 = if (x0 + 1 >= tw) 0 else x0 + 1
        val p = t[y0 * tw + x0]; val q = t[y0 * tw + x1]; val r = t[y1 * tw + x0]; val s = t[y1 * tw + x1]
        var o = 0xFF shl 24
        for (k in 0..2) { val sh = 16 - 8 * k
            val top = ((p shr sh) and 255) * (1 - ax) + ((q shr sh) and 255) * ax; val bot = ((r shr sh) and 255) * (1 - ax) + ((s shr sh) and 255) * ax
            o = o or ((top * (1 - ay) + bot * ay).toInt().coerceIn(0, 255) shl sh) }
        return o
    }
    private fun smooth(a: Float, b: Float, x: Float): Float { val t = ((x - a) / (b - a)).coerceIn(0f, 1f); return t * t * (3 - 2 * t) }
}
