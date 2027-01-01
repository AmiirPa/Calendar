package ir.nojum.calendar.gfx.ui

import kotlin.math.max
import kotlin.math.min

/**
 * v9: maps the colours of pages that were designed for the dark astral look onto the clean LIGHT palette, so every
 * page (including the ~40 older feature pages) is readable on the white/lavender theme without rewriting each one.
 *  - near-white text → the theme's dark ink (alpha picks TEXT / TEXT2 / TEXT3); pale saturated text → same hue, darker
 *  - translucent white overlays → faint indigo tints; dark translucent panels → light lavender panels
 *  - a large, opaque, near-black fill marks a deliberately dark scene (sky, planetarium, night views): everything drawn
 *    after it inside the same save() level is passed through unchanged, so real sky graphics keep their colours.
 * Pages that already use Theme.* colours are unaffected (those are light-aware).
 */
class LightAdapt(val b: G2) : G2 {
    private var pass = false
    private val stack = ArrayList<Boolean>()
    override val width get() = b.width
    override val height get() = b.height

    companion object {
        private const val INK = 0xFF2A2F7A.toInt()
        fun lum(c: Int): Float { val r = (c shr 16) and 255; val g = (c shr 8) and 255; val bl = c and 255; return (0.2126f * r + 0.7152f * g + 0.0722f * bl) / 255f }
        fun sat(c: Int): Float { val r = ((c shr 16) and 255) / 255f; val g = ((c shr 8) and 255) / 255f; val bl = (c and 255) / 255f; val mx = max(r, max(g, bl)); val mn = min(r, min(g, bl)); return if (mx <= 0f) 0f else (mx - mn) / mx }
        fun alpha(c: Int) = (c ushr 24) / 255f
        fun text(c: Int): Int {
            if (c == Theme.ON_WHITE) return -1
            val a = alpha(c); val l = lum(c)
            if (l < 0.55f) return c
            if (sat(c) > 0.30f) return C.withA(C.hsv(C.hue(c), min(1f, sat(c) * 1.05f + .1f), 0.52f), (a * 255).toInt().coerceAtLeast(150))
            return when { a >= .82f -> Theme.TEXT; a >= .5f -> Theme.TEXT2; else -> Theme.TEXT3 }
        }
        fun fill(c: Int): Int {
            val a = alpha(c); val l = lum(c); val s = sat(c)
            if (a <= 0.001f) return c
            if (l > 0.8f && s < 0.25f) return if (a < 0.6f) C.withA(INK, (a * 0.55f * 255).toInt()) else c
            if (l < 0.2f) return if (a > 0.45f) C.withA(C.mix(Theme.CARD, Theme.CHIP, l * 3f), (a * 255).toInt()) else C.withA(INK, (a * 0.3f * 255).toInt())
            if (s > 0.3f && l > 0.72f) return C.withA(C.hsv(C.hue(c), min(1f, s + .15f), 0.72f), (a * 255).toInt())
            return c
        }
        fun stroke(c: Int): Int { val l = lum(c); val s = sat(c); val a = alpha(c)
            if (l > 0.8f && s < 0.25f) return C.withA(INK, (min(1f, a * 0.9f + 0.05f) * 255).toInt())
            if (s > 0.3f && l > 0.72f) return C.withA(C.hsv(C.hue(c), min(1f, s + .15f), 0.68f), (a * 255).toInt())
            return c }
    }
    private fun t(c: Int) = if (pass) c else text(c)
    private fun f(c: Int) = if (pass) c else fill(c)
    private fun s(c: Int) = if (pass) c else stroke(c)
    private fun fa(cs: IntArray) = if (pass) cs else IntArray(cs.size) { fill(cs[it]) }
    private fun darkScene(area: Float, c: Int) { if (!pass && area > 30000f && alpha(c) > 0.82f && lum(c) < 0.16f) pass = true }

    override fun rect(x: Float, y: Float, w: Float, h: Float, color: Int) { darkScene(w * h, color); b.rect(x, y, w, h, if (pass) color else f(color)) }
    override fun rrect(x: Float, y: Float, w: Float, h: Float, r: Float, color: Int) { darkScene(w * h, color); b.rrect(x, y, w, h, r, if (pass) color else f(color)) }
    override fun strokeRRect(x: Float, y: Float, w: Float, h: Float, r: Float, sw: Float, color: Int) = b.strokeRRect(x, y, w, h, r, sw, s(color))
    override fun gradRRect(x: Float, y: Float, w: Float, h: Float, r: Float, x0: Float, y0: Float, x1: Float, y1: Float, colors: IntArray, stops: FloatArray?) {
        if (colors.isNotEmpty()) darkScene(w * h, colors.minByOrNull { lum(it) } ?: colors[0].let { it })
        val dark = colors.all { alpha(it) > 0.82f && lum(it) < 0.16f }
        if (!dark || w * h <= 30000f) b.gradRRect(x, y, w, h, r, x0, y0, x1, y1, fa(colors), stops) else b.gradRRect(x, y, w, h, r, x0, y0, x1, y1, colors, stops)
    }
    override fun gradStrokeRRect(x: Float, y: Float, w: Float, h: Float, r: Float, sw: Float, x0: Float, y0: Float, x1: Float, y1: Float, colors: IntArray) =
        b.gradStrokeRRect(x, y, w, h, r, sw, x0, y0, x1, y1, if (pass) colors else IntArray(colors.size) { stroke(colors[it]) })
    override fun radial(cx: Float, cy: Float, r: Float, colors: IntArray, stops: FloatArray?) = b.radial(cx, cy, r, fa(colors), stops)
    override fun shadowRRect(x: Float, y: Float, w: Float, h: Float, r: Float, blur: Float, color: Int, dy: Float) =
        b.shadowRRect(x, y, w, h, r, blur, if (pass) color else if (lum(color) < .3f) C.withA(0xFF3A3F8F.toInt(), (alpha(color) * 0.22f * 255).toInt()) else C.withA(color, (alpha(color) * .4f * 255).toInt()), dy)
    override fun circle(cx: Float, cy: Float, r: Float, color: Int) { darkScene(3.14f * r * r, color); b.circle(cx, cy, r, if (pass) color else f(color)) }
    override fun strokeCircle(cx: Float, cy: Float, r: Float, sw: Float, color: Int) = b.strokeCircle(cx, cy, r, sw, s(color))
    override fun strokeArc(cx: Float, cy: Float, r: Float, startDeg: Float, sweepDeg: Float, sw: Float, color: Int, round: Boolean) = b.strokeArc(cx, cy, r, startDeg, sweepDeg, sw, s(color), round)
    override fun line(x1: Float, y1: Float, x2: Float, y2: Float, sw: Float, color: Int, round: Boolean) = b.line(x1, y1, x2, y2, sw, s(color), round)
    override fun fillPath(p: Path2, color: Int) = b.fillPath(p, f(color))
    override fun strokePath(p: Path2, sw: Float, color: Int) = b.strokePath(p, sw, s(color))
    override fun text(s: String, x: Float, y: Float, size: Float, color: Int, align: Int, weight: Int) = b.text(UiText.display(s), x, y, size, t(color), align, weight)
    override fun textWidth(s: String, size: Float, weight: Int) = b.textWidth(UiText.display(s), size, weight)
    override fun glowText(s: String, x: Float, y: Float, size: Float, color: Int, glow: Int, radius: Float, align: Int, weight: Int) {
        if (pass) b.glowText(s, x, y, size, color, glow, radius, align, weight) else b.text(s, x, y, size, t(color), align, weight)
    }
    override fun tashkeel(s: String, x: Float, y: Float, size: Float, color: Int, harakat: Int, align: Int, weight: Int) = b.tashkeel(s, x, y, size, t(color), if (pass) harakat else text(harakat), align, weight)
    override fun textBlock(s: String, x: Float, y: Float, width: Float, size: Float, color: Int, harakat: Int, weight: Int, lineMult: Float, align: Int, draw: Boolean) =
        b.textBlock(UiText.display(s), x, y, width, size, t(color), if (pass) harakat else text(harakat), weight, lineMult, align, draw)
    override fun image(asset: String, x: Float, y: Float, w: Float, h: Float, alpha: Float, circle: Boolean) { if (w * h > 30000f && !asset.contains("icon")) pass = true; b.image(asset, x, y, w, h, alpha, circle) }
    override fun netImage(url: String, x: Float, y: Float, w: Float, h: Float, radius: Float) = b.netImage(url, x, y, w, h, radius)
    override fun planet(asset: String, cx: Float, cy: Float, r: Float, lightDeg: Float, phase: Float, rotDeg: Float) = b.planet(asset, cx, cy, r, lightDeg, phase, rotDeg)
    override fun async(key: String, pw: Int, ph: Int, x: Float, y: Float, w: Float, h: Float, alpha: Float, produce: () -> IntArray?): Boolean = b.async(key, pw, ph, x, y, w, h, alpha, produce)
    override fun cached(key: String, x: Float, y: Float, w: Float, h: Float, draw: (G2) -> Unit) {
        val p = pass
        b.cached("L$p|$key", x, y, w, h) { c -> val a = LightAdapt(c); a.pass = p; draw(a) }
    }
    override fun visible(x: Float, y: Float, w: Float, h: Float) = b.visible(x, y, w, h)
    override fun setFit(l: Float, r: Float) = b.setFit(l, r)
    override fun save() { stack.add(pass); b.save() }
    override fun restore() { if (stack.isNotEmpty()) pass = stack.removeAt(stack.size - 1); b.restore() }
    override fun translate(dx: Float, dy: Float) = b.translate(dx, dy)
    override fun scale(sx: Float, sy: Float) = b.scale(sx, sy)
    override fun rotate(deg: Float) = b.rotate(deg)
    override fun clipRect(x: Float, y: Float, w: Float, h: Float) = b.clipRect(x, y, w, h)
    override fun clipRRect(x: Float, y: Float, w: Float, h: Float, r: Float) = b.clipRRect(x, y, w, h, r)
    override fun clipPath(p: Path2) = b.clipPath(p)
    override fun alphaLayer(a: Float) = b.alphaLayer(a)
    /** Draw [block] with colours passed through unchanged (for intentionally dark or colour-exact art). */
    fun raw(block: () -> Unit) { val p = pass; pass = true; try { block() } finally { pass = p } }
}

/** Runs [block] with exact colours when [g] adapts colours for the light theme. */
fun G2.exact(block: (G2) -> Unit) { when (this) { is LightAdapt -> this.raw { block(this.b) }; is DarkAdapt -> this.raw { block(this.b) }; else -> block(this) } }
