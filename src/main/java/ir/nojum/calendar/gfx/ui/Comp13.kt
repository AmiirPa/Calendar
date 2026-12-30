package ir.nojum.calendar.gfx.ui

import kotlin.math.*

/**
 * v13 Material 3 Expressive components shared by every screen: connected button group (segmented), bento tile, icon button,
 * FAB with a morphing cookie shape, top app bar title, tonal chip row. All colours come from [M3.c]; everything that carries
 * an M3 role is drawn with exact colours (bypassing the legacy Light/Dark adapters).
 */
object SegPaint {
    /** M3E connected button group: segments 2 dp apart, outer corners fully round, inner corners 8 dp; the selected segment fills
     *  with primary and its inner corners morph to fully round (expressive spring driven by [p]). */
    fun draw(g: G2, w: Float, h: Float, tabs: List<String>, p: Float, size: Float, minSize: Float = 9f) {
        val m = M3.c; val n = tabs.size; val gap = 2f; val tw = (w - gap * (n - 1)) / n; val full = minOf(h / 2, 20f); val inner = 8f
        g.exact { e ->
            for ((i, t) in tabs.withIndex()) {
                val x = w - (i + 1) * tw - i * gap; val d = (1f - abs(p - i)).coerceIn(0f, 1f)
                val rIn = inner + (full - inner) * d
                val rR = if (i == 0) full else rIn; val rL = if (i == n - 1) full else rIn
                e.fillPath(rr4(x, 0f, tw, h, rL, rR, rR, rL), C.mix(m.surfaceContainerHigh, m.primary, d))
                val cx = x + tw / 2
                var sz = size; while (sz > minSize && e.textWidth(t, sz, 3) > tw - 12f) sz -= .25f
                val col = C.mix(m.onSurfaceVariant, m.onPrimary, d); val wt = if (d > .5f) 1 else 3
                if (t.indexOf(' ') > 0 && e.textWidth(t, sz, 3) > tw - 12f) {   // v13.1.6/13.1.7: two lines inside its segment (never below minSize)
                    var s2 = size; var ls = NoBreak.wrapUnits(t.split(' '), tw - 10f) { e.textWidth(it, s2, 3) }
                    while (s2 > minSize && (ls.size > 2 || ls.any { e.textWidth(it, s2, 3) > tw - 10f })) { s2 -= .25f; ls = NoBreak.wrapUnits(t.split(' '), tw - 10f) { e.textWidth(it, s2, 3) } }
                    val two = ls.take(2).let { if (ls.size > 2) listOf(it[0], ls.drop(1).joinToString(" ")) else it }
                    val lh = Theme.ts(s2) * 1.2f; val y0 = h / 2 - lh * (two.size - 1) / 2
                    for ((k, l) in two.withIndex()) e.text(l, cx, y0 + k * lh, s2, col, 0, wt)
                } else e.text(t, cx, h / 2, sz, col, 0, wt)
            }
        }
    }
}

/** Rounded rect with four corner radii (tl, tr, br, bl) — asymmetric M3E group corners. Circular arcs as cubic Béziers. */
fun rr4(x: Float, y: Float, w: Float, h: Float, tl0: Float, tr0: Float, br0: Float, bl0: Float): Path2 {
    val mx = minOf(w, h) / 2; val tl = tl0.coerceIn(0f, mx); val tr = tr0.coerceIn(0f, mx); val br = br0.coerceIn(0f, mx); val bl = bl0.coerceIn(0f, mx)
    val k = .5523f; val p = Path2()
    p.moveTo(x + tl, y); p.lineTo(x + w - tr, y); p.cubicTo(x + w - tr + tr * k, y, x + w, y + tr - tr * k, x + w, y + tr)
    p.lineTo(x + w, y + h - br); p.cubicTo(x + w, y + h - br + br * k, x + w - br + br * k, y + h, x + w - br, y + h)
    p.lineTo(x + bl, y + h); p.cubicTo(x + bl - bl * k, y + h, x, y + h - bl + bl * k, x, y + h - bl)
    p.lineTo(x, y + tl); p.cubicTo(x, y + tl - tl * k, x + tl - tl * k, y, x + tl, y)
    return p.close()
}

/** Bento tile: an M3 filled card with its own painter; tap = state layer + corner morph (28 → 20 dp). */
class Tile(fixedH: Float, val fill: (() -> Int)? = null, val onTap: (() -> Unit)? = null, val paint: (G2, Float, Float) -> Unit) : Node() {
    private val hh = fixedH
    private var down = false
    private val press = M3.Motion.fastSpatial(0f)
    /** v13.1 (real-phone review): cards 24 dp everywhere — no user corner multiplier in the M3 style. */
    var radius = 24f
    /** Optional position-aware tap (used when [onTap] is null). */
    var tapAt: ((Float, Float) -> Unit)? = null
    /** v13.1.2: uncached painter drawn over the (cached) content every frame — the tile's motion layer (see [Motion]). */
    var live: ((G2, Float, Float) -> Unit)? = null
    override fun measure(width: Float): Float { w = width; h = hh; return h }
    override fun draw(g: G2) {
        press.target = if (down) 1f else 0f; val p = if (Ui.lite && !down) { press.snap(press.target); press.target } else press.step()
        val r = radius * (1f - .3f * p.coerceIn(0f, 1.2f))
        val bg = fill?.invoke() ?: Theme.CARD
        // v13.1.6 press feedback: the pressed tile settles at 97 % (fast spatial spring, ~200 ms, follows the finger both ways);
        // none with reduce motion / battery saver / motion off (the state layer and corner morph still show the press)
        // perf: not for a tile that repaints every frame (the occasion scene): scaling it resamples its whole scene each frame — it
        // shows the press with the corner morph and the state layer only
        val ps = if (p > .001f && capColor == null && Motion.effective() != Motion.OFF) 1f - .03f * p.coerceIn(0f, 1.15f) else 1f
        g.save(); if (ps != 1f) { g.translate(w / 2, h / 2); g.scale(ps, ps); g.translate(-w / 2, -h / 2) }
        g.exact { e -> e.rrect(0f, 0f, w, h, r, bg) }
        // v13.1.6 perf: a tile whose content animates every frame (the occasion scene) over a known solid backdrop clips to its
        // rectangle and paints the four rounded corners back in the backdrop colour (anti-aliased caps) — a rounded clip path made
        // every primitive of the scene go through a shape mask. Elsewhere (astral backdrop, render-thread backdrop) it keeps the clip.
        val cap = capColor?.invoke()
        g.save(); if (cap == null) g.clipRRect(0f, 0f, w, h, r) else g.clipRect(0f, 0f, w, h)
        // review L7: a failing painter shows an error state instead of tearing down the frame / leaving a blank tile
        try { paint(g, w, h); live?.invoke(g, w, h) } catch (t: Throwable) { PaintError.report(t); PaintError.draw(g, w, h) }
        if (p > .01f) g.exact { e -> e.rect(0f, 0f, w, h, C.a(if (C.lum(bg) > .4) 0xFF000000.toInt() else -1, .08f * p.coerceIn(0f, 1f))) }
        if (cap != null && r > .5f) g.exact { e -> e.fillPath(Corners.path(r, w, h), cap) }
        g.restore(); g.restore()
    }
    /** Backdrop colour for corner caps (see [draw]); null = clip to the rounded shape. */
    var capColor: (() -> Int?)? = null
    /** review H2: a tile is one element labelled with the text it paints; tappable when it has [onTap] (position taps: [semItems]). */
    var semItems: ((SemOut) -> Unit)? = null
    override fun semantics(o: SemOut): Boolean {
        semItems?.let { it(o); return true }
        val label = a11yLabel ?: TextRecorder.record(this)
        if (onTap != null) o.button(label) else o.text(label); return true }
    override fun onTouch(e: TouchEvent): Boolean {
        if (onTap == null && tapAt == null) return false
        when (e.type) { Ev.DOWN -> down = onTap != null; Ev.UP -> { if (hit(e.x, e.y)) { if (onTap != null && down) { Ui.haptic(); onTap.invoke() } else tapAt?.invoke(e.x, e.y) }; down = false }; Ev.CANCEL -> down = false; else -> {} }
        Ui.frame(); return true
    }
}

/** v13.1 perf: a [Tile] whose content is drawn once into a layer and re-used until its key changes (palette, font scale, any
 *  cache-generation bump — async render done, data loaded, a tap — the minute, or [key]). [key] returning null draws live (loading
 *  shimmer, running animation). Same scheme as the home tiles. */
fun cachedTile(name: String, h: Float, fill: (() -> Int)? = null, onTap: (() -> Unit)? = null, key: () -> String? = { "" }, paint: (G2, Float, Float) -> Unit): Tile =
    Tile(h, fill, onTap) { g, w, hh ->
        val k = if (!Ui.renderCache || Ui.inCache) null else key()
        if (k == null) { paint(g, w, hh); return@Tile }
        val full = "gc$name|${w.toInt()}x${hh.toInt()}|${Theme.paletteKey}|${Theme.fontScale}|${Ui.cacheGen}|${Ui.now / 60_000L}|$k"
        Ui.inCache = true
        try { g.cached(full, 0f, 0f, w, hh) { c -> paint(c, w, hh) } } finally { Ui.inCache = false }
    }

/** Two (or more) tiles side by side with fixed weights, all as tall as the tallest. */
/** v13.1.6: the four "outside the rounded corner" pieces of a w×h rounded rectangle, as one path (cached per size and radius). */
object Corners {
    private var kr = -1f; private var kw = -1f; private var kh = -1f; private var p = Path2()
    fun path(r: Float, w: Float, h: Float): Path2 {
        if (r == kr && w == kw && h == kh) return p
        kr = r; kw = w; kh = h; val c = r * .5523f; val q = Path2()
        q.moveTo(0f, 0f).lineTo(r, 0f).cubicTo(r - c, 0f, 0f, r - c, 0f, r).close()
        q.moveTo(w, 0f).lineTo(w, r).cubicTo(w, r - c, w - r + c, 0f, w - r, 0f).close()
        q.moveTo(w, h).lineTo(w - r, h).cubicTo(w - r + c, h, w, h - r + c, w, h - r).close()
        q.moveTo(0f, h).lineTo(0f, h - r).cubicTo(0f, h - r + c, r - c, h, r, h).close()
        p = q; return q
    }
    /** The section backdrop is a plain [Theme.BG] fill (default M3 style, drawn in the frame, not on the render thread). */
    fun solidBackdrop(): Int? = if (Theme.clean && !SeasonFx.external && !Simple.on) Theme.BG else null
}

class TileRow(val tiles: List<Node>, val weights: FloatArray? = null, val gap: Float = 12f) : Node() {
    override val kids: List<Node> get() = tiles
    override fun measure(width: Float): Float {
        w = width; val ws = weights ?: FloatArray(tiles.size) { 1f }; val tot = ws.sum(); val avail = width - gap * (tiles.size - 1)
        var x = width; var hh = 0f
        for ((i, t) in tiles.withIndex()) { val tw = avail * ws[i] / tot; x -= tw; t.x = x; t.y = 0f; hh = maxOf(hh, t.measure(tw)); x -= gap }
        h = hh; return h
    }
    override fun draw(g: G2) = drawKids(g)
}

/** Large screen title (M3 headline) with an optional trailing assist chip (left in RTL). */
class TopTitle(val title: String, val chip: String? = null, val chipIcon: String = "pin", val onChip: (() -> Unit)? = null) : Node() {
    override fun measure(width: Float): Float { w = width; h = 64f; return h }
    override fun draw(g: G2) {
        val m = M3.c
        g.exact { e ->
            e.textFit(title, w - 4f, h / 2 + 2f, w * .62f, M3.T.HEADLINE_M, m.onSurface, 1, 2)
            if (chip != null) { val cw = minOf(w * .4f, e.textWidth(chip, M3.T.LABEL_L, 1) + 48f)
                e.rrect(0f, h / 2 - 20f, cw, 40f, 20f, m.surfaceContainerHigh)
                Icons.draw(e, chipIcon, cw - 22f, h / 2, 19f, m.primary, 2f)
                e.textFit(chip, cw - 38f, h / 2, cw - 50f, M3.T.LABEL_L, m.onSurface, 1, 1) }
        }
    }
    override fun onTouch(e: TouchEvent): Boolean { if (onChip != null && e.x < w * .45f) { if (e.type == Ev.UP) { Ui.haptic(); onChip.invoke() }; return true }; return false }
}

/** M3E icon + shape helpers used by the bento tiles. */
object Paint13 {
    private val LI = listOf("softburst", "cookie9", "pentagon", "pill", "sunny", "cookie4", "oval")
    /** M3E loading indicator: a shape that morphs through the expressive set while rotating (≈ 650 ms per shape). */
    fun loading(g: G2, cx: Float, cy: Float, r: Float, color: Int, container: Int = 0) {
        val t = abs(Ui.sec()) / .65f; val i = Math.floorMod(t.toInt(), LI.size); val f = (t - t.toInt()).coerceIn(0f, 1f); val e0 = f * f * (3f - 2f * f)
        g.exact { e -> if (container != 0) e.circle(cx, cy, r * 1.25f, container)
            e.fillPath(Shapes.morph(LI[i % LI.size], LI[(i + 1) % LI.size], e0, cx, cy, r * .78f, (Ui.sec() * 140f) % 360f), color) }
        Ui.frame()
    }
    /** M3E wavy linear progress (RTL: fills from the right): wavy active part, flat inactive track with a 4 dp gap and stop dot. */
    fun wavy(g: G2, x: Float, y: Float, w: Float, f: Float, active: Int, track: Int, amp: Float = 3f, wl: Float = 20f, phase: Float = 0f) {
        g.exact { e ->
            val ax = x + w * (1f - f.coerceIn(0f, 1f))
            if (ax - x > 6f) { e.line(x, y, ax - 6f, y, 4f, track); e.circle(x + 2f, y, 2f, active) }
            if (x + w - ax > 2f) { val p = Path2(); var px = x + w; p.moveTo(px, y)
                while (px > ax) { px -= 2f; val xx = maxOf(px, ax); p.lineTo(xx, y + amp * sin((x + w - xx) / wl * 2f * PI.toFloat() + phase)) }
                e.strokePath(p, 4f, active) }
        }
    }
    /** M3E skeleton block with a travelling shimmer (requests frames only while drawn). */
    fun shimmer(g: G2, x: Float, y: Float, w: Float, h: Float, r: Float) {
        val m = M3.c; val ph = (Ui.sec() % 1.3f) / 1.3f
        g.exact { e -> e.rrect(x, y, w, h, r, m.surfaceContainerHigh)
            val sx = x + w * (1.3f * (1f - ph) - .15f)
            e.save(); e.clipRRect(x, y, w, h, r); e.gradRRect(sx - 40f, y, 80f, h, 0f, sx - 40f, 0f, sx + 40f, 0f, intArrayOf(C.a(m.onSurface, 0f), C.a(m.onSurface, .07f), C.a(m.onSurface, 0f))); e.restore() }
        // v13.1.2: the shimmer is ambient motion (≤ 30 fps, stops when idle / reduce-motion) — was Ui.frame() = display rate for as long
        // as the data took (seconds on the sky tab), competing with the background job that produces the data
        if (!Ui.reduceMotion) Ui.ambient()
    }
    /** Small leading badge: icon on a tonal shape (cookie / clover / circle) — used as tile headers. */
    fun badge(g: G2, cx: Float, cy: Float, r: Float, icon: String, shape: Int, bg: Int, fg: Int) {
        g.exact { e ->
            when (shape) { 1 -> e.fillPath(Shapes.cookie(cx, cy, r), bg); 2 -> e.fillPath(Shapes.clover(cx, cy, r), bg); 3 -> e.fillPath(Shapes.sunny(cx, cy, r), bg); else -> e.circle(cx, cy, r, bg) }
            Icons.draw(e, icon, cx, cy, r * 1.05f, fg, 2f)
        }
    }
    /** Tile header line: label in onSurfaceVariant at the start edge (RTL right). */
    fun label(g: G2, s: String, x: Float, y: Float, maxW: Float, color: Int = M3.c.onSurfaceVariant) { g.exact { e -> e.textFit(s, x, y, maxW, M3.T.LABEL_L, color, 1, 1) } }
    /** Sun path arc (half ellipse) with the sun at fraction [f] (0 = sunrise, 1 = sunset; <0 / >1 = below the horizon). */
    fun sunArc(g: G2, x: Float, y: Float, w: Float, h: Float, f: Float, dark: Boolean, disc: Boolean = true) {
        val m = M3.c; val cx = x + w / 2; val base = y + h; val rx = w / 2; val ry = h
        g.exact { e ->
            e.line(x - 6f, base, x + w + 6f, base, 1.5f, m.outlineVariant)
            val p = Path2(); val n = 48
            for (i in 0..n) { val a = PI.toFloat() * i / n; val px = cx + rx * cos(a); val py = base - ry * sin(a); if (i == 0) p.moveTo(px, py) else p.lineTo(px, py) }
            e.strokePath(p, 2f, C.a(m.outline, .55f))
            if (f in 0f..1f) {   // travelled part in the sun colour
                val q = Path2(); val k = (f * n).toInt().coerceAtLeast(1)
                for (i in 0..k) { val a = PI.toFloat() * (i.toFloat() / n); val px = cx + rx * cos(a); val py = base - ry * sin(a); if (i == 0) q.moveTo(px, py) else q.lineTo(px, py) }
                e.strokePath(q, 3.5f, m.sun)
                // review 2-H4: RTL — the path starts at the RIGHT end (sunrise label side) and the Sun travels to the left
                if (disc) sunDisc(e, x, y, w, h, f, dark, 0f)
            } else e.circle(if (f < 0f) x + w else x, base, 5f, m.outline)
        }
    }
}

/** v13.1.2: the Sun on its arc (glow breathes with [phase] seconds; 0 = still). Same geometry as [Paint13.sunArc]. */
fun sunDisc(e: G2, x: Float, y: Float, w: Float, h: Float, f: Float, dark: Boolean, phase: Float) {
    val m = M3.c; val cx = x + w / 2; val base = y + h; val a = PI.toFloat() * f.coerceIn(0f, 1f); val sx = cx + w / 2 * cos(a); val sy = base - h * sin(a)
    val br = if (phase == 0f) 1f else 1f + .18f * Motion.amp() * sin(phase * 2.4f)
    if (!Ui.lite) e.radial(sx, sy, 22f * br, intArrayOf(C.a(m.sunGlow, if (dark) .55f else .45f), C.a(m.sunGlow, 0f)))
    e.circle(sx, sy, 8f, m.sunGlow); e.circle(sx, sy, 5f, 0xFFFFE6A8.toInt())
}

/** Material Symbols «notifications» bell, filled when [on] (outlined + slash when off). */
object Bell {
    fun draw(g: G2, cx: Float, cy: Float, s: Float, c: Int, on: Boolean) {
        val k = s / 24f
        fun x(v: Float) = cx + (v - 12f) * k
        fun y(v: Float) = cy + (v - 12f) * k
        val p = Path2().moveTo(x(5f), y(17.5f)).lineTo(x(19f), y(17.5f)).lineTo(x(17.3f), y(15.4f)).lineTo(x(17.3f), y(10.6f))
            .cubicTo(x(17.3f), y(7.3f), x(15.2f), y(4.9f), x(12f), y(4.6f)).cubicTo(x(8.8f), y(4.9f), x(6.7f), y(7.3f), x(6.7f), y(10.6f)).lineTo(x(6.7f), y(15.4f)).close()
        if (on) g.fillPath(p, c) else g.strokePath(p, 1.8f * k, c)
        g.circle(x(12f), y(19.6f), 1.9f * k, c); g.rect(x(11.2f), y(2.6f), 1.6f * k, 2.2f * k, c)
        if (!on) g.line(x(4f), y(4f), x(20f), y(20f), 1.8f * k, c)
    }
}
