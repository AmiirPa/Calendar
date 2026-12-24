package ir.nojum.calendar.gfx.ui

import ir.nojum.calendar.gfx.data.Occasion

/**
 * Occasion category tags (owner, Dec 2026): a small rounded coloured pill on the title's row of every occasion row, naming its
 * category from the data itself — [Holi.typeOf]: official holiday, solar / national, religious (lunar), Gregorian / world,
 * astronomical, extra (dataset), personal — or, on the occasions page, its [EvCat]-style category. Calm palette: one hue per
 * category, a soft container (tone 93 light / 26 dark) with ink of the same hue (tone 30 / 86); every pair ≥ 4.5:1 (contrast gate).
 */
object OccTag {
    const val SIZE = 11f
    /** Hue per [Holi.typeOf] type (0 holiday … 6 personal). */
    val HUES = doubleArrayOf(25.0, 255.0, 150.0, 305.0, 75.0, 195.0, 350.0)
    val SHORT = listOf("تعطیل رسمی", "ملی و شمسی", "مذهبی", "جهانی", "نجومی", "تکمیلی", "شخصی")
    private val cache = java.util.concurrent.ConcurrentHashMap<Long, Int>()
    private fun c(h: Double, chroma: Double, light: Double, dark: Double): Int { val l = Theme.isLight
        return cache.getOrPut(((h * 10).toLong() shl 20) or ((chroma * 10).toLong() shl 2) or (if (l) 1L else 0L)) { M3.hct(h, chroma, if (l) light else dark) } }
    fun bg(hue: Double) = c(hue, 18.0, 93.0, 26.0)
    fun fg(hue: Double) = c(hue, 42.0, 30.0, 86.0)
    fun ofType(t: Int): Pair<String, Double> = SHORT[t.coerceIn(0, 6)] to HUES[t.coerceIn(0, 6)]
    fun of(o: Occasion): Pair<String, Double> = ofType(Holi.typeOf(o))
    fun h(): Float = Theme.ts(SIZE) * 1.35f + 4f
    fun w(g: G2, t: String): Float = g.textWidth(t, SIZE, 3) + 14f
    /** Draws the tag with its RIGHT edge at [xRight] (RTL), vertically centred on [cy]; returns its width. */
    fun draw(g: G2, xRight: Float, cy: Float, tag: Pair<String, Double>): Float { val tw = w(g, tag.first); val th = h()
        g.exact { e -> e.rrect(xRight - tw, cy - th / 2, tw, th, th / 2, bg(tag.second)); e.text(tag.first, xRight - 7f, cy, SIZE, fg(tag.second), 1, 3) }
        return tw }
    /** Contrast of every tag (light and dark) for the contrast gate: (name, ratio). */
    fun contrastPairs(): List<Pair<String, Double>> = HUES.indices.map { i -> SHORT[i] to M3.contrast(fg(HUES[i]), bg(HUES[i])) }
}

/** Legend of the occasion categories (the occasions page / filters): every tag in a wrapping row, RTL. */
class TagLegend(val tags: List<Pair<String, Double>> = OccTag.HUES.indices.map { OccTag.ofType(it) }) : Node() {
    private val xs = ArrayList<FloatArray>()
    override fun measure(width: Float): Float { w = width; xs.clear(); val g = Measure.g; var x = width; var y = 0f; val th = OccTag.h()
        for (t in tags) { val tw = g?.let { OccTag.w(it, t.first) } ?: 60f; if (x - tw < 0f && x < width) { x = width; y += th + 6f }; xs += floatArrayOf(x, y + th / 2); x -= tw + 6f }
        h = if (tags.isEmpty()) 0f else y + th; return h }
    override fun draw(g: G2) { for ((i, t) in tags.withIndex()) OccTag.draw(g, xs[i][0], xs[i][1], t) }
}
