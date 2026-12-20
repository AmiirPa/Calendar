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
        g.cached(key, 0f, 0f, w, h, bgDraw)
        animate(g, t)
    }
    protected val pk get() = OccasionFx.particleK
    protected fun n(max: Int) = (max * pk).toInt().coerceAtLeast(1)
}
