package ir.nojum.calendar.gfx.ui

import kotlin.math.max
import kotlin.math.min

/**
 * Responsive dimension system (whole-app responsive pass, owner Dec 2026: "they're too big; make the whole app responsive").
 *
 * ONE place that turns the window size into the app's dimensions. Same width classes as the bottom bar ([BottomNav]):
 * compact < 360 dp, medium 360–600 dp, expanded ≥ 600 dp (tablets, foldables, landscape).
 *
 * Phone sizes follow the window's SHORT side smoothly (no size is tuned for one phone): u = 0 at 320 dp → 1 at 412 dp, then
 * e = 0 at 412 dp → 1 at ≥ 600 dp. Every factor is 1.0 on a tablet (short side ≥ 600 dp) and smaller on phones:
 *
 *   factor   320 dp   360 dp   412 dp   ≥ 600 dp   used for
 *   type      0.90     0.92     0.95     1.00       every text size (× the user's font size, see [Theme.ts])
 *   space     0.75     0.81     0.88     1.00       gaps between items (Column / Row), list row heights
 *   pad       0.78     0.82     0.88     1.00       card padding
 *   radius    0.80     0.84     0.90     1.00       card / tile corners
 *   icon      0.90     0.92     0.95     1.00       list and header icons
 *   hero      0.82     0.86     0.92     1.00       hero / scene heights (landscape: also capped by the window height)
 *
 * Layout follows the window WIDTH: side margins 12 dp (320) → 16 dp (≥ 412), 24 dp when expanded; expanded pages are centred at
 * ≤ [PAGE_MAX] dp, the main tabs flow into two balanced columns (≤ [SECTION_MAX] dp) — see [RCol]; grids pick their column
 * count from the width ([cols]). Touch targets never go below 48 dp ([touch]).
 *
 * Scope: the factors apply only inside the app UI ([app], entered by [NojumApp] for layout, drawing and touch). Everything else —
 * home-screen widgets, notifications, the adhan screen, AOD, launcher previews — and anything wrapped in [raw] (the bottom bar,
 * which has its own responsive metrics; widget previews inside the app) keeps factor 1, so the widget / notification gates and
 * the bars' own metrics are unchanged.
 */
object Rs {
    /** The app window in dp (set by [NojumApp.layout]). */
    @JvmStatic @Volatile var winW = 412f
    @JvmStatic @Volatile var winH = 915f
    /** [0] app-scope depth, [1] raw (factor-1) depth — per thread, so a widget drawn on a worker thread is never scaled. */
    private val depth = ThreadLocal.withInitial { IntArray(2) }
    @PublishedApi internal fun push(i: Int) { depth.get()[i]++ }
    @PublishedApi internal fun pop(i: Int) { depth.get()[i]-- }
    /** Runs [f] with the responsive factors on (the app UI). */
    inline fun <T> app(f: () -> T): T { push(0); try { return f() } finally { pop(0) } }
    /** Runs [f] at factor 1 (fixed-size art inside the app: widget previews, the bottom bar's own metrics). */
    inline fun <T> raw(f: () -> T): T { push(1); try { return f() } finally { pop(1) } }
    /** True inside the app UI (and not inside [raw]). */
    val on: Boolean get() { val d = depth.get(); return d[0] > 0 && d[1] == 0 }

    const val COMPACT = 0; const val MEDIUM = 1; const val EXPANDED = 2
    /** Width class of a window [w] dp wide (same bands as the bottom bar). */
    fun cls(w: Float): Int = if (w < 360f) COMPACT else if (w < 600f) MEDIUM else EXPANDED
    /** Width class of the app window (medium outside the app UI). */
    val widthClass: Int get() = if (on) cls(winW) else MEDIUM
    val expanded: Boolean get() = on && winW >= 600f
    /** A phone on its side: wide but short (the hero shrinks, the content scrolls). */
    val landscape: Boolean get() = on && winW > winH && winH < 600f
    private val short: Float get() = min(winW, winH)
    private fun u(): Float = ((short - 320f) / 92f).coerceIn(0f, 1f)
    private fun e(): Float = ((short - 412f) / 188f).coerceIn(0f, 1f)
    /** a at 320 dp → b at 412 dp → 1 at ≥ 600 dp (short side); 1 outside the app UI. */
    private fun k(a: Float, b: Float): Float { if (!on) return 1f; val v = a + (b - a) * u(); return v + (1f - v) * e() }
    val typeK: Float get() = k(.90f, .95f)
    val spaceK: Float get() = k(.75f, .88f)
    val padK: Float get() = k(.78f, .88f)
    val radiusK: Float get() = k(.80f, .90f)
    val iconK: Float get() = k(.90f, .95f)
    val heroK: Float get() = k(.82f, .92f)
    /** Gap / spacing. */
    fun sp(v: Float): Float = v * spaceK
    /** Card padding. */
    fun pad(v: Float): Float = v * padK
    /** Corner radius. */
    fun r(v: Float): Float = v * radiusK
    /** Icon size. */
    fun icon(v: Float): Float = v * iconK
    /** Text size (before the user's font scale; [Theme.ts] applies both). */
    fun type(v: Float): Float = v * typeK
    /** Hero / scene height: scaled on phones; on a landscape phone never more than ~62 % of the space between the bars. */
    fun hero(v: Float): Float { if (!on) return v; var x = v * heroK; if (landscape) x = min(x, max(v * .45f, (winH - 120f) * .62f)); return x }
    /** A touch target: never below 48 dp. */
    fun touch(v: Float): Float = max(48f, v)
    /** Side margin of the page content. */
    val margin: Float get() = if (!on) 16f else if (winW >= 600f) 24f else 12f + 4f * ((winW - 320f) / 92f).coerceIn(0f, 1f)
    /** Widest single column of a feature page (expanded windows centre it). */
    const val PAGE_MAX = 680f
    /** Widest two-column main tab. */
    const val SECTION_MAX = 1120f
    /** Narrowest column of a two-column main tab. */
    const val COL_MIN = 300f
    /** Number of grid columns of at least [minCol] dp that fit in [width] (with [gap] between them), 1..[max]. */
    fun cols(width: Float, minCol: Float, gap: Float = 8f, max: Int = 6): Int = ((width + gap) / (minCol + gap)).toInt().coerceIn(1, max)
}

/** Nodes that span both columns of a two-column main tab (titles, segmented controls). */
interface FullSpan

/**
 * The app's content column (main tabs and feature pages). Side margins from [Rs.margin], gaps from [Rs.sp]. On an expanded window
 * (≥ 600 dp) a feature page is centred at ≤ [Rs.PAGE_MAX] dp; a main tab ([section]) flows into two balanced columns
 * (≤ [Rs.SECTION_MAX] dp, RTL: the first card on the right): [FullSpan] nodes span both columns, a [SectionTitle] stays with the
 * card after it. Outside the app UI (and on phones for pages) it is the plain 16 dp column it replaced.
 */
class RCol(items: MutableList<Node>, gap: Float, val section: Boolean, padTop: Float = 8f, padBottom: Float = 8f) : Column(items, gap, 16f, padTop, padBottom) {
    /** Content width and left edge of the last layout (the harness checks them). */
    var contentW = 0f; var contentX = 0f; var columns = 1
    override fun measure(width: Float): Float {
        w = width; val m = Rs.margin; val g = Rs.sp(gap); val inner = (width - 2 * m).coerceAtLeast(1f)
        val two = section && Rs.expanded && min(inner, Rs.SECTION_MAX) >= 2 * Rs.COL_MIN + g
        val cw = if (two) min(inner, Rs.SECTION_MAX) else if (Rs.expanded) min(inner, Rs.PAGE_MAX) else inner
        val x0 = (width - cw) / 2; contentW = cw; contentX = x0; columns = if (two) 2 else 1
        var cy = padTop; val vis = items.filter { it.visible }
        if (!two) {
            for (k in vis) { k.x = x0; k.y = cy; cy += k.measure(cw) + g }
            h = cy - (if (vis.isNotEmpty()) g else 0f) + padBottom; return h
        }
        val colW = (cw - g) / 2; val xR = x0 + colW + g; val xL = x0
        var yR = cy; var yL = cy; var i = 0
        while (i < vis.size) {
            val k = vis[i]
            if (k is FullSpan) { val top = max(yR, yL); k.x = x0; k.y = top; yR = top + k.measure(cw) + g; yL = yR; i++; continue }
            // a section title travels with the card below it
            val group = if (k is SectionTitle && i + 1 < vis.size && vis[i + 1] !is FullSpan) listOf(k, vis[i + 1]) else listOf(k)
            val right = yR <= yL + 1f; var y = if (right) yR else yL
            for (n in group) { n.x = if (right) xR else xL; n.y = y; y += n.measure(colW) + g }
            if (right) yR = y else yL = y
            i += group.size
        }
        h = max(yR, yL) - (if (vis.isNotEmpty()) g else 0f) + padBottom; return h
    }
}

/** Month-span chips (owner): small tonal pills side by side on ONE row, centred on [cx], each with its calendar's tinted dot; the
 *  text shrinks (≤ 20 %) before anything is cut — never wrapped, never abbreviated. */
fun spanChips(g: G2, items: List<Pair<String, Int>>, cx: Float, cy: Float, maxW: Float, alignRight: Boolean = false, size: Float = 11f) {
    var fs = size; var pad = 10f; val gap = 6f
    fun cw(t: String) = g.textWidth(t, fs, 0) + 2 * pad + 10f
    fun tot() = items.sumOf { cw(it.first).toDouble() }.toFloat() + gap * (items.size - 1)
    if (tot() > maxW) pad = 6f
    while (tot() > maxW && fs > 8.8f) fs -= .2f
    val ch = Theme.ts(fs) * 1.45f + 6f; var x = if (alignRight) cx else cx + tot() / 2; val m = M3.c
    g.exact { e -> for ((t, dot) in items) { val w = cw(t); e.rrect(x - w, cy - ch / 2, w, ch, ch / 2, m.surfaceContainerHigh)
        e.circle(x - pad - 2f, cy, 2.6f, dot); e.text(t, x - pad - 9f, cy, fs, m.onSurfaceVariant, 1, 0); x -= w + gap } }
}
