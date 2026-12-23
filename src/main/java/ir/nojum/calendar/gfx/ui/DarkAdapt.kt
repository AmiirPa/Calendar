package ir.nojum.calendar.gfx.ui

import kotlin.math.max
import kotlin.math.min

/**
 * v12.0.12 (bug 18) DARK counterpart of LightAdapt — generated from it. Old (v9)note: maps the colours of pages that were designed for the dark astral look onto the clean LIGHT palette, so every
 * page (including the ~40 older feature pages) is readable on the white/lavender theme without rewriting each one.
 *  - near-white text → the theme's dark ink (alpha picks TEXT / TEXT2 / TEXT3); pale saturated text → same hue, darker
 *  - translucent white overlays → faint indigo tints; dark translucent panels → light lavender panels
 *  - a large, opaque, near-black fill marks a deliberately dark scene (sky, planetarium, night views): everything drawn
 *    after it inside the same save() level is passed through unchanged, so real sky graphics keep their colours.
 * Pages that already use Theme.* colours are unaffected (those are light-aware).
 */
class DarkAdapt(val b: G2) : G2 {
    private var pass = false
    private val stack = ArrayList<Boolean>()
    override val width get() = b.width
    override val height get() = b.height

    companion object {
        fun lum(c: Int): Float { val r = (c shr 16) and 255; val g = (c shr 8) and 255; val bl = c and 255; return (0.2126f * r + 0.7152f * g + 0.0722f * bl) / 255f }
        fun sat(c: Int): Float { val r = ((c shr 16) and 255) / 255f; val g = ((c shr 8) and 255) / 255f; val bl = (c and 255) / 255f; val mx = max(r, max(g, bl)); val mn = min(r, min(g, bl)); return if (mx <= 0f) 0f else (mx - mn) / mx }
        fun alpha(c: Int) = (c ushr 24) / 255f
        private const val INK_ON_PASTEL = 0xFF0E0F1A.toInt()
        /** Dark ink hard-coded for white cards → the theme's light text (alpha picks TEXT / TEXT2 / TEXT3). */
        fun text(c: Int): Int {
            if (c == INK_ON_PASTEL || c == Theme.ON_ACCENT) return c
            val a = alpha(c); val l = lum(c); if (a < .2f || l >= 0.34f) return c
            if (sat(c) > 0.35f) return C.withA(C.hsv(C.hue(c), min(1f, sat(c) * .8f), 0.88f), (a * 255).toInt().coerceAtLeast(170))
            return when { a >= .82f -> Theme.TEXT; a >= .5f -> Theme.TEXT2; else -> Theme.TEXT3 }
        }
        /** Opaque white / near-white surfaces → CARD / CHIP; opaque pastels → deep tone of the same hue. Translucent overlays untouched. */
        fun fill(c: Int): Int {
            val a = alpha(c); if (a < 0.6f) return c
            if (isAccent(c)) return c   // #101: a Material You pastel accent (tone 200) is the theme's own fill colour, never «a pastel card»
            val l = lum(c); val s = sat(c)
            if (l > 0.86f && s < 0.18f) return C.withA(Theme.CARD, (a * 255).toInt())
            if (l > 0.74f && s < 0.25f) return C.withA(Theme.CHIP, (a * 255).toInt())
            if (l > 0.78f && s >= 0.18f) return C.withA(C.hsv(C.hue(c), min(1f, s + .1f), 0.30f), (a * 255).toInt())
            return c
        }
        fun isAccent(c: Int): Boolean { val o = c or 0xFF000000.toInt(); return o == (Theme.accent or 0xFF000000.toInt()) || o == (Theme.accent2 or 0xFF000000.toInt()) }
        fun stroke(c: Int): Int { val a = alpha(c); if (a > .45f && lum(c) < .2f && sat(c) < .25f) return C.withA(0xFFE6E3F5.toInt(), (a * .3f * 255).toInt()); return c }
    }
    private fun t(c: Int) = if (pass) c else text(c)
    private fun f(c: Int) = if (pass) c else fill(c)
    private fun s(c: Int) = if (pass) c else stroke(c)
    private fun fa(cs: IntArray) = if (pass) cs else IntArray(cs.size) { fill(cs[it]) }
    @Suppress("UNUSED_PARAMETER") private fun darkScene(area: Float, c: Int) {}

    override fun rect(x: Float, y: Float, w: Float, h: Float, color: Int) { darkScene(w * h, color); b.rect(x, y, w, h, if (pass) color else f(color)) }
    override fun rrect(x: Float, y: Float, w: Float, h: Float, r: Float, color: Int) { darkScene(w * h, color); b.rrect(x, y, w, h, r, if (pass) color else f(color)) }
    override fun strokeRRect(x: Float, y: Float, w: Float, h: Float, r: Float, sw: Float, color: Int) = b.strokeRRect(x, y, w, h, r, sw, s(color))
    override fun gradRRect(x: Float, y: Float, w: Float, h: Float, r: Float, x0: Float, y0: Float, x1: Float, y1: Float, colors: IntArray, stops: FloatArray?) {
        if (colors.isNotEmpty()) darkScene(w * h, colors.minByOrNull { lum(it) } ?: colors[0].let { it })
        val white = colors.isNotEmpty() && colors.all { alpha(it) > .6f && lum(it) > .74f }
        b.gradRRect(x, y, w, h, r, x0, y0, x1, y1, if (white && !pass) fa(colors) else colors, stops)
    }
    override fun gradStrokeRRect(x: Float, y: Float, w: Float, h: Float, r: Float, sw: Float, x0: Float, y0: Float, x1: Float, y1: Float, colors: IntArray) =
        b.gradStrokeRRect(x, y, w, h, r, sw, x0, y0, x1, y1, if (pass) colors else IntArray(colors.size) { stroke(colors[it]) })
    override fun radial(cx: Float, cy: Float, r: Float, colors: IntArray, stops: FloatArray?) = b.radial(cx, cy, r, colors, stops)
    override fun shade(p: Path2, x0: Float, y0: Float, x1: Float, y1: Float, colors: IntArray, stops: FloatArray?) = b.shade(p, x0, y0, x1, y1, colors, stops)
    override fun halo(cx: Float, cy: Float, rx: Float, ry: Float, color: Int, core: Float) = b.halo(cx, cy, rx, ry, color, core)
    override fun backdropBegin(): Boolean = b.backdropBegin()
    override fun backdropEnd() = b.backdropEnd()
    override fun glass(p: Path2, blur: Float, ox: Float, oy: Float): Boolean = b.glass(p, blur, ox, oy)
    override fun circle(cx: Float, cy: Float, r: Float, color: Int) = b.circle(cx, cy, r, color)
    override fun strokeCircle(cx: Float, cy: Float, r: Float, sw: Float, color: Int) = b.strokeCircle(cx, cy, r, sw, s(color))
    override fun strokeArc(cx: Float, cy: Float, r: Float, startDeg: Float, sweepDeg: Float, sw: Float, color: Int, round: Boolean) = b.strokeArc(cx, cy, r, startDeg, sweepDeg, sw, s(color), round)
    override fun line(x1: Float, y1: Float, x2: Float, y2: Float, sw: Float, color: Int, round: Boolean) = b.line(x1, y1, x2, y2, sw, s(color), round)
    override fun fillPath(p: Path2, color: Int) = b.fillPath(p, color)
    override fun strokePath(p: Path2, sw: Float, color: Int) = b.strokePath(p, sw, s(color))
    override fun text(s: String, x: Float, y: Float, size: Float, color: Int, align: Int, weight: Int) = b.text(s, x, y, size, t(color), align, weight)
    override fun textWidth(s: String, size: Float, weight: Int) = b.textWidth(s, size, weight)
    override fun tashkeel(s: String, x: Float, y: Float, size: Float, color: Int, harakat: Int, align: Int, weight: Int) = b.tashkeel(s, x, y, size, t(color), if (pass) harakat else text(harakat), align, weight)
    override fun textBlock(s: String, x: Float, y: Float, width: Float, size: Float, color: Int, harakat: Int, weight: Int, lineMult: Float, align: Int, draw: Boolean) =
        b.textBlock(s, x, y, width, size, t(color), if (pass) harakat else text(harakat), weight, lineMult, align, draw)
    override fun image(asset: String, x: Float, y: Float, w: Float, h: Float, alpha: Float, circle: Boolean) { if (w * h > 30000f && !asset.contains("icon")) pass = true; b.image(asset, x, y, w, h, alpha, circle) }
    override fun netImage(url: String, x: Float, y: Float, w: Float, h: Float, radius: Float) = b.netImage(url, x, y, w, h, radius)
    override fun planet(asset: String, cx: Float, cy: Float, r: Float, lightDeg: Float, phase: Float, rotDeg: Float) = b.planet(asset, cx, cy, r, lightDeg, phase, rotDeg)
    override fun async(key: String, pw: Int, ph: Int, x: Float, y: Float, w: Float, h: Float, alpha: Float, produce: () -> IntArray?): Boolean = b.async(key, pw, ph, x, y, w, h, alpha, produce)
    override fun cached(key: String, x: Float, y: Float, w: Float, h: Float, draw: (G2) -> Unit) {
        val p = pass
        b.cached("D$p|$key", x, y, w, h) { c -> val a = DarkAdapt(c); a.pass = p; draw(a) }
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

