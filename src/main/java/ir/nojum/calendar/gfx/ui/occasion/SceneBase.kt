package ir.nojum.calendar.gfx.ui.occasion

import ir.nojum.calendar.gfx.ui.*

/**
 * Base for scenes: owns the static background layer (drawn once into a cached bitmap keyed by name/size/light-dark/day) and
 * keeps the key string so nothing is concatenated per frame.
 */
abstract class SceneBase(private val name: String) : OccScene {
    protected var W = 360f; protected var H = 240f; protected var dk = true; protected var cx: DayCtx = DayCtx()
    private var kw = -1f; private var kh = -1f; private var kd = false; private var kv = -1; private var kj = -1
    private var key = ""
    protected val bgDraw: (G2) -> Unit = { g -> background(g) }
    // v13.1.6 perf: the host draws scenes in 360-wide units scaled by k = width / 360. The static layer is rasterised at the FINAL
    // scale (k folded in) and drawn back unscaled, so it is a 1:1 device-pixel blit instead of a per-frame resampled bitmap.
    private var kk = 0f; private var keyK = ""
    private val bgDrawK: (G2) -> Unit = { g -> g.save(); g.scale(kk, kk); background(g); g.restore() }
    /** static layer (sky, far landscape). Drawn into a cache; must depend only on W, H, dk, cx. */
    protected abstract fun background(g: G2)
    protected abstract fun animate(g: G2, t: Float)
    /** part of the cache key besides size / dark / variant (e.g. the day for DAILY). */
    protected open fun keyDay(c: DayCtx) = 0

    override fun draw(g: G2, w: Float, h: Float, t: Float, c: DayCtx) {
        W = w; H = h; dk = c.dark; cx = c
        val kd2 = keyDay(c)
        if (w != kw || h != kh || dk != kd || c.variant != kv || kd2 != kj) { kw = w; kh = h; kd = dk; kv = c.variant; kj = kd2
            key = "occ-$name|${w.toInt()}x${h.toInt()}|$dk|${c.variant}|$kd2" }
        val k = OccasionFx.drawK
        if (k == 1f) g.cached(key, 0f, 0f, w, h, bgDraw)
        else { if (k != kk || keyK.length <= key.length || !keyK.startsWith(key)) { kk = k; keyK = key + "|k" + (k * 10000f).toInt() }
            g.save(); g.scale(1f / k, 1f / k); g.cached(keyK, 0f, 0f, w * k, h * k, bgDrawK); g.restore() }
        animate(g, t)
    }
    /** v13.1.6 perf: a cached layer of scene content at the FINAL device scale ([OccasionFx.drawK] folded in), blitted back 1:1. The
     *  caller's [key] must change with everything [draw] depends on, including the scale. */
    protected fun layer(g: G2, key: String, x: Float, y: Float, w: Float, h: Float, draw: (G2) -> Unit) {
        val k = OccasionFx.drawK
        layK = k; layX = x; layY = y; layDraw = draw   // [draw] paints in scene coordinates; the layer starts at (x, y)
        g.save(); if (k != 1f) g.scale(1f / k, 1f / k); g.cached(key, x * k, y * k, w * k, h * k, layDrawK); g.restore()
    }
    private var layK = 1f; private var layX = 0f; private var layY = 0f; private var layDraw: (G2) -> Unit = {}
    private val layDrawK: (G2) -> Unit = { c -> c.save(); c.scale(layK, layK); c.translate(-layX, -layY); layDraw(c); c.restore() }
    protected val pk get() = OccasionFx.particleK
    protected fun n(max: Int) = (max * pk).toInt().coerceAtLeast(1)
}
