package ir.nojum.calendar.gfx.ui

import kotlin.math.*

/** Animated deep-space backdrop: cached nebula layer + twinkling parallax stars + occasional meteor. */
class Starfield(seed: Long = 1405L) {
    private class Star(val x: Float, val y: Float, val r: Float, val b: Float, val tw: Float, val ph: Float, val col: Int, val depth: Float) {
        /** v12.0.11 (item 40a): the glow halo is one cached sprite per star (key built once) instead of a new RadialGradient per frame. */
        val key = "sglow|${Integer.toHexString(col)}|${(r * 10).toInt()}"
    }
    private val stars: List<Star>
    private var meteorT = -1f; private var mx = 0f; private var my = 0f; private var nextMeteor = 4f
    private val rnd = java.util.Random(seed)
    init {
        val cols = intArrayOf(-1, 0xFFCFE0FF.toInt(), 0xFFFFF1D6.toInt(), 0xFFFFD9A8.toInt(), 0xFFB8D4FF.toInt())
        stars = List(640) {
            val big = rnd.nextFloat() < 0.06f
            Star(rnd.nextFloat(), rnd.nextFloat(), if (big) 1.1f + rnd.nextFloat() * 0.9f else 0.35f + rnd.nextFloat() * 0.6f,
                0.35f + rnd.nextFloat() * 0.65f, 0.6f + rnd.nextFloat() * 2.4f, rnd.nextFloat() * 6.28f, cols[rnd.nextInt(cols.size)], 0.2f + rnd.nextFloat() * 0.8f)
        }
    }
    var animate = true

    fun draw(g: G2, w: Float, h: Float, scroll: Float, now: Long = Ui.now, dt: Float = Ui.dt, rt: Boolean = false, fx: Boolean = true) {
        if (Ui.lite && !rt) { lite(g, w, h); return }
        if (Theme.clean) {   // v9 clean: calm lavender (light) or ink (dark) wash, no decorative stars
            val top0 = if (Theme.isLight) 0xFFF6F5FD.toInt() else 0xFF10111D.toInt(); val bot0 = if (Theme.isLight) 0xFFEEEDF9.toInt() else 0xFF0C0D17.toInt()
            val top = if (Theme.seasonClean) C.mix(top0, Theme.preset.accent, if (Theme.isLight) .10f else .07f) else top0   // v12.0.11 bug 25
            g.exact { e -> e.gradRRect(0f, 0f, w, h, 0f, 0f, 0f, 0f, h, intArrayOf(top, bot0)) }
            if (fx && !Ui.lite) SeasonFx.draw(g, w, h, dt, now, rt)
            return
        }
        if (Theme.isLight && Theme.kvOrnate) {   // v12.0.6: classic astral LIGHT = parchment + sepia astrolabe ring (item 10)
            g.exact { e -> AstralArt.parchment(e, w, h) }
            if (fx && !Ui.lite) SeasonFx.draw(g, w, h, dt, now, rt)
            return
        }
        if (Theme.isLight) {   // v12: astral style, LIGHT — pale sky wash tinted by the preset's nebula colours, no decorative stars
            val neb0 = Theme.nebula
            g.exact { e -> e.gradRRect(0f, 0f, w, h, 0f, 0f, 0f, 0f, h, intArrayOf(0xFFF7F6FD.toInt(), 0xFFEDEBF8.toInt()))
                e.cached("lneb-${Theme.paletteKey}-${w.toInt()}x${h.toInt()}", 0f, 0f, w, h) { c ->
                    c.radial(w * .85f, h * .1f, w * .8f, intArrayOf(C.a(neb0[0], .10f), C.a(neb0[0], 0f))); c.radial(w * .1f, h * .55f, w * .7f, intArrayOf(C.a(neb0[1 % neb0.size], .08f), C.a(neb0[1 % neb0.size], 0f)))
                    c.radial(w * .7f, h * .9f, w * .7f, intArrayOf(C.a(neb0[2 % neb0.size], .08f), C.a(neb0[2 % neb0.size], 0f))) } }
            if (fx && !Ui.lite) SeasonFx.draw(g, w, h, dt, now, rt)
            return
        }
        g.rect(0f, 0f, w, h, Theme.bg)
        val neb = Theme.nebula
        // #100: classic (astral) grain + astrolabe rings are baked INTO the nebula layer — before, they were a second full-screen layer
        // which, with the nebula and star layers, overflowed the render-thread layer budget (8 M px) on a 1080×2340 screen, so every frame
        // evicted and re-drew a full-screen layer (6 000 grain dots + rings) → the classic style stuttered on every screen.
        g.cached("nebula-${Theme.paletteKey}-${w.toInt()}x${h.toInt()}", 0f, 0f, w, h) { c -> nebula(c, w, h, neb); if (Theme.kvOrnate) AstralArt.nightInto(c, w, h) }
        val t = Ui.sec(now) * Theme.animIntensity.coerceIn(0.05f, 2f)
        val n = (stars.size * (Theme.starDensity / 2f).coerceIn(0f, 1f) * (if (Ui.lite) .35f else 1f)).toInt().coerceIn(0, stars.size)
        // static stars live in one cached layer (drawn twice for the parallax wrap); only the bright ones twinkle live
        val off = ((scroll * 0.04f) % h + h) % h
        g.cached("stars-$n-${w.toInt()}x${h.toInt()}", 0f, -off, w, h) { c -> for (i in 0 until n) { val s = stars[i]; if (s.r <= 1f) c.circle(s.x * w, s.y * h, s.r, C.a(s.col, s.b * .8f)) } }
        if (off > 0.5f) g.cached("stars-$n-${w.toInt()}x${h.toInt()}", 0f, h - off, w, h) { c -> for (i in 0 until n) { val s = stars[i]; if (s.r <= 1f) c.circle(s.x * w, s.y * h, s.r, C.a(s.col, s.b * .8f)) } }
        for (i in 0 until n) { val s = stars[i]; if (s.r <= 1f) continue
            var y = (s.y * h - scroll * 0.06f * s.depth) % h; if (y < 0) y += h
            val x = s.x * w
            val a = if (animate && !Ui.lite) s.b * (0.55f + 0.45f * sin(t * s.tw + s.ph)) else s.b
            val R = s.r * 5f; g.save(); g.alphaLayer(a); g.cached(s.key, x - R, y - R, 2 * R, 2 * R) { c -> c.radial(R, R, R, intArrayOf(C.a(s.col, 0.35f), C.a(s.col, 0f))) }; g.restore()
            val gl = min(.19f, .35f * a)   // v12.0.6: glints stay a faint texture behind text (readability)
            g.line(x - s.r * 3, y, x + s.r * 3, y, 0.5f, C.a(s.col, gl)); g.line(x, y - s.r * 3, x, y + s.r * 3, 0.5f, C.a(s.col, gl))
            g.circle(x, y, s.r, C.a(s.col, a))
        }
        if (fx && !Ui.lite) SeasonFx.draw(g, w, h, dt, now, rt)
        if (animate && !Ui.lite && Theme.animIntensity > 0.01f && Theme.meteorRate > 0.01f) {
            if (meteorT < 0) { nextMeteor -= dt; if (nextMeteor <= 0) { meteorT = 0f; mx = w * (0.3f + rnd.nextFloat() * 0.7f); my = h * rnd.nextFloat() * 0.4f; nextMeteor = (6f + rnd.nextFloat() * 8f) / Theme.meteorRate.coerceIn(.1f, 5f) } }
            else {
                meteorT += dt; val p = meteorT / 0.9f
                if (p >= 1f) meteorT = -1f else {
                    val hx = mx - p * 260f; val hy = my + p * 150f; val fade = sin(p * PI.toFloat())
                    for (i in 0 until 10) { val k = i / 10f; g.line(hx + k * 90f, hy - k * 52f, hx + (k + .1f) * 90f, hy - (k + .1f) * 52f, 1.8f * (1 - k), C.a(-1, fade * (1 - k) * .9f)) }
                    g.radial(hx, hy, 6f, intArrayOf(C.a(-1, fade), C.a(Theme.accent2, 0f)))
                }
            }
            if (!rt) Ui.ambient()
        }
    }

    /** v12.4 lite backdrop: one flat fill (clean / light styles) or one cached layer (classic dark: nebula + every star, static, no
     *  parallax, no twinkle, no meteors, no season particles). Nothing here asks for another frame. */
    private fun lite(g: G2, w: Float, h: Float) {
        if (Theme.clean) { val top = if (Theme.isLight) 0xFFF3F2FB.toInt() else 0xFF0E0F1A.toInt()
            g.exact { e -> e.rect(0f, 0f, w, h, if (Theme.seasonClean) C.mix(top, Theme.preset.accent, if (Theme.isLight) .06f else .04f) else top) }; return }
        if (Theme.isLight) { g.exact { e -> if (Theme.kvOrnate) e.cached("liteparch-${Theme.paletteKey}-${w.toInt()}x${h.toInt()}", 0f, 0f, w, h) { c -> AstralArt.parchment(c, w, h) } else e.rect(0f, 0f, w, h, 0xFFF2F1FA.toInt()) }; return }
        g.rect(0f, 0f, w, h, Theme.bg)
        val neb = Theme.nebula; val n = (stars.size * (Theme.starDensity / 2f).coerceIn(0f, 1f) * .5f).toInt().coerceIn(0, stars.size)
        g.cached("litebg-${Theme.paletteKey}-$n-${w.toInt()}x${h.toInt()}", 0f, 0f, w, h) { c -> nebula(c, w, h, neb); if (Theme.kvOrnate) AstralArt.nightInto(c, w, h)
            for (i in 0 until n) { val s = stars[i]; c.circle(s.x * w, s.y * h, s.r, C.a(s.col, s.b * .85f)) } }
    }

    private fun nebula(g: G2, w: Float, h: Float, neb: IntArray) {
        val r = java.util.Random(77)
        // large soft clouds
        val spots = listOf(floatArrayOf(.85f, .12f, .75f), floatArrayOf(.1f, .35f, .65f), floatArrayOf(.7f, .62f, .7f), floatArrayOf(.2f, .85f, .6f), floatArrayOf(.55f, .3f, .5f))
        for ((i, s) in spots.withIndex()) {
            val c = neb[i % neb.size]; val R = s[2] * w
            g.radial(s[0] * w, s[1] * h, R, intArrayOf(C.a(c, .42f), C.a(c, .16f), C.a(c, 0f)), floatArrayOf(0f, .45f, 1f))
        }
        // filaments / dust
        for (i in 0 until 26) {
            val c = C.mix(neb[i % neb.size], -1, .15f); val R = (0.08f + r.nextFloat() * 0.22f) * w
            g.radial(r.nextFloat() * w, r.nextFloat() * h, R, intArrayOf(C.a(c, .10f + r.nextFloat() * .08f), C.a(c, 0f)))
        }
        // dark lanes
        for (i in 0 until 8) g.radial(r.nextFloat() * w, r.nextFloat() * h, (0.1f + r.nextFloat() * .2f) * w, intArrayOf(0x66000000, 0x00000000))
        // vignette
        g.gradRRect(0f, 0f, w, h * .25f, 0f, 0f, 0f, 0f, h * .25f, intArrayOf(0x99000000.toInt(), 0x00000000))
        g.gradRRect(0f, h * .7f, w, h * .3f, 0f, 0f, h * .7f, 0f, h, intArrayOf(0x00000000, 0xCC000000.toInt()))
    }
}
