package ir.nojum.calendar.gfx.ui

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.PI

// ---------------------------------------------------------------- layout containers

/** Vertical stack. */
open class Column(val items: MutableList<Node> = ArrayList(), var gap: Float = 12f, var pad: Float = 0f, var padTop: Float = pad, var padBottom: Float = pad) : Node() {
    override val kids: List<Node> get() = items
    /** v13.1 staggered entry (M3E): when set, the first visible children fade in and rise [M3.Motion.ENTER_DP] one after another. */
    var enterAt = 0L
    override fun measure(width: Float): Float {
        w = width; var cy = padTop; val gp = Rs.sp(gap)   // responsive: gaps follow the spacing scale
        for (k in items) { if (!k.visible) continue; k.x = pad; k.y = cy; cy += k.measure(width - pad * 2) + gp }
        h = cy - (if (items.any { it.visible }) gp else 0f) + padBottom; return h
    }
    override fun draw(g: G2) {
        val el = Ui.now - enterAt
        if (enterAt == 0L || el > 900L || !Motion.on("enter")) { enterAt = 0L; drawKids(g); return }
        Ui.frame(); var i = 0
        for (k in items) {
            if (!k.visible) continue
            if (!g.visible(k.x - 24f, k.y - 24f, k.w + 48f, k.h + 48f)) { i++; continue }
            val t = ((el - i * M3.Motion.STAGGER_MS) / 260f).coerceIn(0f, 1f); val e = 1f - (1f - t) * (1f - t) * (1f - t); i++
            if (e <= 0f) continue
            g.save(); g.translate(k.x, k.y + M3.Motion.ENTER_DP * (1f - e)); if (e < 1f) g.alphaLayer(e); g.setFit(-6f, k.w + 6f); k.draw(g); g.restore()
        }
    }
}

/** M3E loading skeleton: content-shaped placeholder cards with a soft travelling shimmer (frames only while visible). */
class Skeleton(val blocks: FloatArray = floatArrayOf(150f, 96f, 220f, 96f)) : Node() {
    override fun measure(width: Float): Float { w = width; h = blocks.sum() + 14f * (blocks.size - 1); return h }
    override fun draw(g: G2) {
        val m = M3.c; val ph = (Ui.sec() % 1.4f) / 1.4f; var y = 0f
        g.exact { e -> for ((i, bh) in blocks.withIndex()) {
            e.rrect(0f, y, w, bh, M3.R.XL, m.surfaceContainerLow)
            e.rrect(w - 20f - w * .45f, y + 22f, w * .45f, 16f, 8f, m.surfaceContainerHigh)
            if (bh > 90f) e.rrect(w - 20f - w * .7f, y + 50f, w * .7f, 12f, 6f, m.surfaceContainerHigh)
            if (bh > 150f) e.rrect(20f, y + 80f, w - 40f, bh - 104f, M3.R.L, m.surfaceContainerHigh)
            val sx = w * (1.4f * (1f - ph) - .2f)   // RTL shimmer: right → left
            e.save(); e.clipRRect(0f, y, w, bh, M3.R.XL)
            e.gradRRect(sx - 80f, y, 160f, bh, 0f, sx - 80f, 0f, sx + 80f, 0f, intArrayOf(C.a(m.onSurface, 0f), C.a(m.onSurface, .05f), C.a(m.onSurface, 0f)))
            e.restore(); y += bh + 14f } }
        Ui.frame()
    }
}

/** Horizontal row laid out right-to-left (RTL). weights: share of width; spacing [gap]. */
open class Row(val items: List<Node>, val weights: FloatArray? = null, val gap: Float = 10f, val rtl: Boolean = true) : Node() {
    override val kids: List<Node> get() = items
    override fun measure(width: Float): Float {
        w = width
        val ws = weights ?: FloatArray(items.size) { 1f }; val tot = ws.sum()
        val gap = Rs.sp(gap); val avail = width - gap * (items.size - 1)
        var cx = 0f; var mh = 0f
        for ((i, k) in items.withIndex()) {
            val kw = avail * ws[i] / tot
            mh = max(mh, k.measure(kw)); k.x = if (rtl) width - cx - kw else cx; k.y = 0f; cx += kw + gap
        }
        for (k in items) if (k.h < mh && k is Stretchable) k.h = mh
        h = mh; return h
    }
    override fun draw(g: G2) = drawKids(g)
}
interface Stretchable

/** Fixed-height custom drawing with optional tap. */
open class Custom(var fixedH: Float, val onTap: (() -> Unit)? = null, val painter: (G2, Float, Float) -> Unit) : Node() {
    var pressed = 0f; private var down = false
    /** Tap with local coordinates (for grids drawn inside one Custom). */
    var onTapAt: ((Float, Float) -> Unit)? = null
    override fun measure(width: Float): Float { w = width; h = fixedH; return h }
    override fun draw(g: G2) { pressed = approach(pressed, if (down) 1f else 0f, 18f); g.setFit(-6f, w + 6f); try { painter(g, w, h) } catch (t: Throwable) { Ui.onPaintError?.invoke(t) } finally { g.setFit(Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY) } }
    override fun onTouch(e: TouchEvent): Boolean {
        if (onTap == null && onTapAt == null) return false
        when (e.type) { Ev.DOWN -> down = true; Ev.UP -> { if (down && hit(e.x, e.y)) { Ui.haptic(); onTap?.invoke(); onTapAt?.invoke(e.x, e.y) }; down = false }; Ev.CANCEL -> down = false; else -> {} }
        Ui.frame(); return true
    }
}

class Spacer(val sh: Float) : Node() { override fun measure(width: Float): Float { w = width; h = sh; return h }; override fun draw(g: G2) {} }

/** Wrapped text block (RTL by default). */
class Label(var text: String, var size: Float = 14f, var color: Int = Theme.TEXT, var weight: Int = 0, var align: Int = 1, var lh: Float = 1.65f) : Node() {
    private var lines: List<String> = emptyList()
    private var measureG: G2? = null
    override fun measure(width: Float): Float {
        w = width
        val g = Measure.g
        lines = if (g != null) g.wrap(text, width, size, weight) else listOf(text)
        h = lines.size * Theme.ts(size) * lh; return h
    }
    override fun draw(g: G2) {
        val s = Theme.ts(size); var cy = s * lh / 2
        // review 1-H1 (ui.align): paragraphs (≥ 2 lines, default right-aligned) follow Settings › جهت متن — auto (Latin text left),
        // right, centre or left; single-line labels keep their layout alignment
        var al = align
        if (al == 1 && lines.size >= 2) al = when (Ui.paraAlign) { 1 -> 1; 2 -> 0; 3 -> -1; else -> if (latinFirst(text)) -1 else 1 }
        val ax = when (al) { 1 -> w; 0 -> w / 2; else -> 0f }
        for (l in lines) { g.text(l, ax, cy, size, color, al, weight); cy += s * lh }
    }
    private fun latinFirst(t: String): Boolean { for (c in t) { if (c in 'A'..'Z' || c in 'a'..'z') return true; if (c in '\u0600'..'\u06FF' || c in '\uFB50'..'\uFEFF') return false }; return false
    }
}

/** A G2 used for text measurement during layout (set by the host before measuring). */
/** Text measuring context for layout. review 2-M6: an off-screen renderer (notification art, widgets) measures with its own G2
 *  through [using] — a thread-local override — instead of replacing the app's shared one and leaving it swapped. */
object Measure {
    private val local = ThreadLocal<G2?>()
    @Volatile private var shared: G2? = null
    var g: G2? get() = local.get() ?: shared; set(v) { shared = v }
    fun <T> using(g: G2, f: () -> T): T { val o = local.get(); local.set(g); try { return f() } finally { local.set(o) } }
}

// ---------------------------------------------------------------- scroll

/**
 * Vertical scroll container: velocity from a 100 ms least-squares window, exponential fling decay (iOS-like),
 * Android-12-style stretch overscroll that springs back (the "jelly" edge), a gentle velocity squash while flinging,
 * and a fading scrollbar. Only children intersecting the viewport are drawn (see Node.drawKids + G2.visible).
 */
class ScrollView(val content: Node, var viewportH: Float = 0f, val topInset: Float = 0f, val bottomInset: Float = 0f, var clipBottom: Float = 0f) : Node() {
    override val kids: List<Node> get() = listOf(content)
    var pos = 0f; private var vel = 0f; private var dragging = false
    private var lastY = 0f; private var startY = 0f; private var lastT = 0L; private var barA = 0f
    /** Overscroll stretch amount in dp (negative = top edge, positive = bottom edge). */
    private var over = 0f; private var overVel = 0f
    private var acc = 0f; private var glow = 0f; private var glowTop = true
    private companion object { const val STEP = 1f / 120f; val DECAY = Math.pow(0.135, 1.0 / 120.0).toFloat() }
    private val hy = FloatArray(16); private val ht = LongArray(16); private var hn = 0; private var hi = 0
    override val scrollY: Float get() = pos
    private val maxPos get() = max(0f, content.h + topInset + bottomInset - h)
    /** v13.1 pull-to-refresh: pulling the top edge past 72 dp and releasing calls [onRefresh]; the M3E loading indicator shows while
     *  pulled and while [refreshing] answers true. */
    var onRefresh: (() -> Unit)? = null
    var refreshing: () -> Boolean = { false }
    override fun measure(width: Float): Float { w = width; h = viewportH; content.x = 0f; content.y = topInset; content.measure(width); if (pos > maxPos) pos = maxPos; return h }
    override fun draw(g: G2) {
        val dt = Ui.dt.coerceAtMost(0.05f)
        if (!dragging) {
            // v12.0.11 (item 40a): fixed 1/120 s sub-steps — the fling decay and the edge spring no longer depend on how late a
            // frame arrives (dropped frames used to make the spring overshoot and the content jump).
            val fx = Ui.scrollFx
            // v13.1: fling follows Android's OverScroller spline (same distance / duration / velocity curve as a native list),
            // evaluated from elapsed time (frame-rate independent); the edge spring keeps its fixed 1/120 s sub-steps.
            if (flingT > 0f) { flingE += dt; val f = (flingE / flingT).coerceAtMost(1f)
                val np = flingP0 + flingD * Fling.pos(f); vel = flingD * Fling.vel(f) / flingT; pos = np
                if (f >= 1f) { flingT = 0f; vel = 0f } }
            acc += dt; var steps = 0
            while (acc >= STEP && steps < 12) { acc -= STEP; steps++
                if (abs(vel) > 4f || flingT > 0f) {
                    if (flingT <= 0f) { pos += vel * STEP; vel *= DECAY }
                    if (pos < 0f || pos > maxPos) { flingT = 0f; val edge = if (pos < 0f) 0f else maxPos
                        overVel = if (fx == 5 || fx == 0) 0f else vel * (if (fx == 2) .55f else .35f); over = 0f; pos = edge; vel = 0f
                        if (fx == 0) glow = (glow + .5f).coerceAtMost(1f).also { glowTop = edge == 0f } }
                } else vel = 0f
                // spring the stretched edge back (critically damped for bounce, slightly under-damped stretch)
                if (abs(over) > 0.05f || abs(overVel) > 0.5f) {
                    val a = if (fx == 2) -220f * over - 29.7f * overVel else -170f * over - 21f * overVel
                    overVel += a * STEP; over += overVel * STEP
                } else { over = 0f; overVel = 0f }
                if (glow > 0f) glow = (glow - STEP * 2.2f).coerceAtLeast(0f)
            }
            if (abs(vel) > 4f || flingT > 0f || over != 0f || overVel != 0f || glow > 0f) Ui.frame() else acc = 0f
        }
        Ui.scrollVel = if (dragging) 0f else vel
        // v12.0.3: content is clipped BELOW the status-bar band (topInset) — nothing can be drawn under the clock / status icons
        // v12.2 (#134): main tabs also clip ABOVE the bottom navigation band, so no card is ever drawn behind the nav bar
        g.save(); g.clipRect(0f, topInset, w, h - topInset - clipBottom)
        val ov = over.coerceIn(-h * .4f, h * .4f)
        val fx = Ui.scrollFx
        if (abs(ov) > 0.05f && fx == 1) {
            // stretch: scale content away from the touched edge
            val k = 1f + abs(ov) / h * 0.55f
            val py = if (ov < 0f) 0f else h
            g.translate(0f, py); g.scale(1f, k); g.translate(0f, -py)
        } else if (abs(ov) > 0.05f && (fx == 2 || fx == 3 || fx == 4)) {
            g.translate(0f, -ov * .5f)   // rubber band: the content itself moves past the edge and springs back
        }
        // per-item effect target: the first node below the page wrappers that actually lists several items
        val pList = Ui.fxList; val pTop = Ui.fxTop; val pH = Ui.fxH; val pIn = Ui.fxInset
        if (fx == 3 || fx == 4) { var n: Node = content; var oy = content.y - pos; var guard = 0
            while (guard++ < 6) { val ks = n.kids; if (ks.size != 1) break; val c = ks[0]; oy += c.y - n.scrollY; n = c }
            Ui.fxList = n; Ui.fxTop = oy; Ui.fxH = h - bottomInset; Ui.fxInset = topInset } else Ui.fxList = null
        drawKids(g)
        Ui.fxList = pList; Ui.fxTop = pTop; Ui.fxH = pH; Ui.fxInset = pIn
        g.restore()
        if (onRefresh != null) { val pull = (-over).coerceAtLeast(0f); val busy = refreshing()
            if (pull > 4f || busy) { val k = if (busy) 1f else (pull / 72f).coerceIn(0f, 1f); val m = M3.c
                g.save(); g.alphaLayer(k); Paint13.loading(g, w / 2, topInset + 28f + 24f * k, 16f, m.onPrimaryContainer, m.primaryContainer); g.restore() } }
        // standard: Android ≤11-style edge glow (only drawn while it fades; no content transform)
        val ga = if (fx == 0) maxOf(glow, (abs(ov) / 90f).coerceAtMost(1f)) else 0f
        if (ga > 0.01f) { val top = if (abs(ov) > .05f) ov < 0f else glowTop; val gy = if (top) topInset else h - bottomInset
            g.save(); g.clipRect(0f, topInset, w, h - topInset - bottomInset)
            g.radial(w / 2f, gy, w * .62f, intArrayOf(C.a(Theme.accent, .22f * ga), C.a(Theme.accent, 0f))); g.restore() }
        // v13.1: no scroll indicator anywhere (user request) — the bar is never drawn
        if (false && content.h > h) {
            val bh = max(40f, h * h / (content.h + topInset + bottomInset)); val by = topInset + (h - bh - topInset - bottomInset) * (pos / max(1f, maxPos)).coerceIn(0f, 1f)
            g.rrect(4f, by, 3f, bh, 1.5f, C.a(Theme.accent, 0.55f * barA))
        }
    }
    override fun onTouch(e: TouchEvent): Boolean { handle(e); return true }
    override fun intercept(e: TouchEvent): Boolean {
        if (e.type == Ev.MOVE && !dragging && !Ui.holdScroll && abs(e.y - startY) > 8f && abs(e.y - startY) > abs(e.x - startX)) { dragging = true; lastY = e.y; lastT = e.time; return true }
        return false
    }
    private fun record(y: Float, t: Long) { hy[hi] = y; ht[hi] = t; hi = (hi + 1) % hy.size; if (hn < hy.size) hn++ }
    /** Least-squares slope of finger y over the last 100 ms → content velocity (dp/s). */
    private fun estimate(): Float {
        if (hn < 2) return 0f
        val newest = ht[(hi - 1 + hy.size) % hy.size]
        var n = 0; var st = 0.0; var sy = 0.0; var stt = 0.0; var sty = 0.0
        for (i in 0 until hn) { val k = (hi - 1 - i + hy.size * 2) % hy.size; val dtm = (newest - ht[k]).toDouble(); if (dtm > 100) break
            val t = -dtm / 1000.0; val y = hy[k].toDouble(); n++; st += t; sy += y; stt += t * t; sty += t * y }
        if (n < 2) return 0f
        val den = n * stt - st * st; if (abs(den) < 1e-9) return 0f
        return (-(n * sty - st * sy) / den).toFloat().coerceIn(-9000f, 9000f)
    }
    private fun handle(e: TouchEvent) {
        when (e.type) {
            Ev.DOWN -> { startY = e.y; lastY = e.y; lastT = e.time; vel = 0f; flingT = 0f; dragging = false; hn = 0; record(e.y, e.time) }
            Ev.MOVE -> {
                if (!dragging && abs(e.y - startY) > 8f) dragging = true
                if (dragging) {
                    val d = lastY - e.y
                    if (Ui.scrollFx == 5 && over == 0f && !(onRefresh != null && pos <= 0f && d < 0f)) pos =   // review 2-L5: pull-to-refresh still works with «none»
                        (pos + d).coerceIn(0f, maxPos)   // «none»: plain clamp, no overscroll
                    else if (over != 0f || (pos <= 0f && d < 0f) || (pos >= maxPos && d > 0f)) {
                        // pulling past an edge stretches with resistance; pushing back un-stretches first
                        val res = 1f / (1f + abs(over) / 60f)
                        val nv = over + d * res
                        if (over != 0f && kotlin.math.sign(nv) != kotlin.math.sign(over)) { over = 0f; pos = (pos + nv).coerceIn(0f, maxPos) } else over = nv
                        overVel = 0f
                    } else pos = (pos + d).coerceIn(0f, maxPos)
                    lastY = e.y; lastT = e.time; record(e.y, e.time)
                }
            }
            Ev.UP, Ev.CANCEL -> { record(e.y, e.time); vel = if (e.time - lastT > 80) 0f else estimate()
                if (e.type == Ev.UP && onRefresh != null && over < -72f) { Ui.haptic(); onRefresh?.invoke() }
                if (over != 0f) vel = 0f; dragging = false
                if (abs(vel) > 50f) { val d = Fling.distance(abs(vel)); flingT = Fling.duration(abs(vel)); flingE = 0f; flingP0 = pos; flingD = if (vel > 0) d else -d } else flingT = 0f }
        }
        Ui.frame()
    }
    private var startX = 0f
    override fun preDown(e: TouchEvent) { startX = e.x; startY = e.y; lastY = e.y; lastT = e.time; vel = 0f; flingT = 0f; dragging = false; hn = 0; record(e.y, e.time) }
    private var flingT = 0f; private var flingE = 0f; private var flingP0 = 0f; private var flingD = 0f
}

/** Android OverScroller fling model (AOSP SplineOverScroller) in dp: same deceleration, distance, duration and position curve. */
object Fling {
    private const val DECEL = 2.358201815f   // ln(0.78) / ln(0.9)
    private const val INFL = .35f; private const val FRICTION = .015f
    private const val PHYS = 9.80665f * 39.37f * 160f * .84f   // g · in/m · dp per inch · 0.84
    private const val N = 100
    private val POS = FloatArray(N + 1)
    init { val p1 = .5f * INFL; val p2 = 1f - (1f - INFL); var xMin = 0f
        for (i in 0 until N) { val a = i.toFloat() / N; var xMax = 1f; var x: Float; var coef: Float
            while (true) { x = xMin + (xMax - xMin) / 2f; coef = 3f * x * (1f - x); val tx = coef * ((1f - x) * p1 + x * p2) + x * x * x
                if (abs(tx - a) < 1e-5f) break; if (tx > a) xMax = x else xMin = x }
            POS[i] = coef * ((1f - x) * .5f + x) + x * x * x }
        POS[N] = 1f }
    private fun l(v: Float) = Math.log((INFL * v / (FRICTION * PHYS)).toDouble().coerceAtLeast(1e-9))
    fun duration(v: Float): Float = Math.exp(l(v) / (DECEL - 1.0)).toFloat()   // seconds
    fun distance(v: Float): Float = (FRICTION * PHYS * Math.exp(DECEL / (DECEL - 1.0) * l(v))).toFloat()
    fun pos(f: Float): Float { val t = f.coerceIn(0f, 1f) * N; val i = t.toInt().coerceAtMost(N - 1); val a = POS[i]; return a + (POS[i + 1] - a) * (t - i) }
    /** d(pos)/d(f) — velocity as a fraction of the total distance per unit of normalised time. */
    fun vel(f: Float): Float { val t = f.coerceIn(0f, 1f) * N; val i = t.toInt().coerceAtMost(N - 1); return (POS[i + 1] - POS[i]) * N }
}

// ---------------------------------------------------------------- glass card

/** Glassmorphism card: frosted translucent fill, gradient hairline border, inner top highlight, optional accent glow. */
open class GlassCard(val content: Node?, var pad: Float = 16f, var radius: Float = 24f, var glow: Int = 0, val onTap: (() -> Unit)? = null) : Node(), Stretchable {
    override val kids: List<Node> get() = if (content != null) listOf(content) else emptyList()
    private var down = false; private var press = 0f
    /** Optional fill instead of the tonal card colour (e.g. today's card in the soft accent tint). */
    var cardFill: (() -> Int)? = null
    override fun measure(width: Float): Float {
        w = width
        val pad = Rs.pad(pad)   // responsive card padding
        if (content != null) { content.x = pad; content.y = pad; h = content.measure(width - pad * 2) + pad * 2 }
        mver++; staticFrames = 0
        return h
    }
    override fun draw(g: G2) {
        press = approach(press, if (down) 1f else 0f, 20f)
        g.save()
        // modern minimal: a soft tonal card (no outline, no shadow), 20 dp corners; pressed = a faint state layer
        val r = Rs.r(minOf(radius, M3.R.XL))
        clean(g, 0f, 0f, w, h, r, cardFill?.invoke() ?: Theme.CARD)
        if (press > .01f) g.exact { e -> e.rrect(0f, 0f, w, h, r, C.a(Theme.TEXT, .06f * press)) }
        drawContent(g)
        g.restore()
    }
    // ---- render cache: content that requested no redraw for a few frames is drawn from a cached layer
    // v12.0.17 #105b: the cache key no longer carries touch/global-tap counters (every tap re-rasterised every visible card on the CPU).
    // A tap / global UI change only marks the card dirty; while dirty it is drawn directly (hardware canvas) and it is re-cached
    // at most once, after its content has been stable for >= 250 ms (cver bumps once per dirty period).
    private var staticFrames = 0; private var lastGen = -1; private var mver = 0
    private var cver = 0; private var dirty = false; private var stableAt = 0L; private var lastMin = 0L
    private fun markDirty() { dirty = true; staticFrames = 0; stableAt = Ui.now }
    private fun drawContent(g: G2) {
        if (lastGen != Ui.cacheGen) { lastGen = Ui.cacheGen; markDirty() }
        // review H6 / #133 (v12.2): a cached card is re-drawn once per clock minute, so countdowns / «next prayer» never go stale
        val min = Ui.now / 60_000L; if (min != lastMin) { lastMin = min; if (staticFrames >= 3) markDirty() }
        val ok = Ui.renderCache && !Ui.inCache && content != null && press == 0f && h in 24f..2600f && w > 24f
        // review 2-M1: while the finger that went down on this card is still down, its content (a pager, a slider) is drawn live
        if (fingerOn && !Ui.pointerDown) fingerOn = false
        if (ok && !fingerOn && staticFrames >= 3 && (!dirty || Ui.now - stableAt >= 250L)) {
            if (dirty) { cver++; dirty = false }
            val m = 10f
            Ui.inCache = true
            try { g.cached("gc${System.identityHashCode(this)}|${w.toInt()}x${h.toInt()}|$mver|v$cver|${Theme.paletteKey}", -m, -m, w + 2 * m, h + 2 * m) { c -> c.translate(m, m); drawKids(c) } }
            finally { Ui.inCache = false }
            return
        }
        val before = Ui.reqCount
        drawKids(g)
        if (Ui.reqCount == before) staticFrames++ else markDirty()
        if (dirty && ok) Ui.frame()   // keep frames coming until the stable window elapses, then re-cache once
    }
    /** v7: only the card under the finger leaves its cached layer. v12.0.17: no key counter, just dirty. */
    private var fingerOn = false
    override fun preDown(e: TouchEvent) { markDirty(); fingerOn = true }
    override fun onTouch(e: TouchEvent): Boolean {
        if (onTap == null) return false
        when (e.type) { Ev.DOWN -> down = true; Ev.UP -> { if (down && hit(e.x, e.y)) { Ui.haptic(); onTap.invoke() }; down = false }; Ev.CANCEL -> down = false; else -> {} }
        Ui.frame(); return true
    }
    companion object {
        /** Modern minimal card: the soft tonal surface ([Theme.CARD], one grey step from the page), 20 dp corners; no outline, no
         *  shadow, no gradient, no glow. A caller that passes its own [fill] (a selected or tinted block) gets that fill. */
        fun clean(g: G2, x: Float, y: Float, w: Float, h: Float, r: Float, fill: Int = Theme.CARD) {
            val rr = if (r > 8f) Rs.r(minOf(r, M3.R.XL)) else r
            g.exact { e -> e.rrect(x, y, w, h, rr, fill) }
        }
        /** Floating surfaces (toolbar, snackbar, dialog): a flat tonal surface over the scrim, never a shadow. */
        fun elevated(g: G2, x: Float, y: Float, w: Float, h: Float, r: Float, fill: Int) = clean(g, x, y, w, h, r, fill)
        /** Former liquid-glass card: now the minimal card ([glow] is ignored). */
        fun glass(g: G2, x: Float, y: Float, w: Float, h: Float, r: Float, @Suppress("UNUSED_PARAMETER") glow: Int = 0) = clean(g, x, y, w, h, r)
    }
}

// ---------------------------------------------------------------- buttons, chips

class Button(var label: String, var icon: String? = null, var filled: Boolean = true, val fh: Float = 48f, val onTap: () -> Unit) : Node() {
    private var down = false; private var p = 0f
    /** v13.1 M3E button style: -1 = from [filled] (filled / tonal), 0 filled, 1 tonal, 2 outlined, 3 text, 4 elevated. */
    var style = -1
    var enabled = true
    /** Natural width (label + icon + padding) — dialog action rows size buttons to their label. */
    fun natural(g: G2): Float = g.textWidth(label, M3.T.LABEL_L, 3) + (if (icon != null) 28f else 0f) + 48f
    private val ps = M3.Motion.fastSpatial(0f)
    override fun measure(width: Float): Float { w = width; h = fh; return h }
    /** A compact (40–44 dp) button still takes a 48 dp touch target. */
    override fun hit(px: Float, py: Float): Boolean { val sl = maxOf(0f, (48f - h) / 2); return px >= 0f && px <= w && py >= -sl && py <= h + sl }
    override fun draw(g: G2) {
        p = approach(p, if (down) 1f else 0f, 22f)
        val a = Theme.accent; val r = h / 2
        run {   // modern minimal button: pill, flat fill / tonal / text; pressed = state layer only (no shape morph, no shadow)
            val m = M3.c; ps.target = if (down) 1f else 0f; val k = ps.step(); if (abs(ps.vel) > .01f || abs(k - ps.target) > .002f) Ui.frame()
            val rr = minOf(DS.R_CONTROL, r)
            val st = if (style >= 0) style else if (filled) 0 else 1
            // modern minimal pills: filled = the accent; tonal / outlined / elevated = a soft tonal pill in ink; text = accent text
            var bg = when (st) { 0 -> m.primary; 1, 2, 4 -> m.surfaceContainerHigh; else -> 0 }
            var fg = when (st) { 0 -> m.onPrimary; 1, 2, 4 -> m.onSurface; else -> m.primary }
            if (!enabled) { bg = if (bg != 0) C.a(m.onSurface, M3.State.DISABLED_CONTAINER) else 0; fg = C.a(m.onSurface, M3.State.DISABLED) }
            g.exact { e ->
                if (bg != 0) e.rrect(0f, 0f, w, h, rr, bg)
                if (k > .01f && enabled) e.rrect(0f, 0f, w, h, rr, C.a(fg, M3.State.PRESSED * k.coerceIn(0f, 1f)))
                val tw = e.textWidth(label, M3.T.LABEL_L, 3)
                if (icon != null) { val total = tw + 28f; Icons.draw(e, icon!!, w / 2 + total / 2 - 10f, h / 2, 20f, fg, 2f); e.textFit(label, w / 2 + total / 2 - 28f, h / 2, w - 52f, M3.T.LABEL_L, fg, 1, 3) }
                else e.textFit(label, w / 2, h / 2, w - 24f, M3.T.LABEL_L, fg, 0, 3) }
        }
    }
    override fun onTouch(e: TouchEvent): Boolean {
        if (!enabled) return true
        when (e.type) { Ev.DOWN -> down = true; Ev.UP -> { if (down && hit(e.x, e.y)) { Ui.haptic(); onTap() }; down = false }; Ev.CANCEL -> down = false; else -> {} }
        Ui.frame(); return true
    }
}

/** Wrapping chips (RTL). */
class Chips(items0: List<Pair<String, Int>>, val onTap: ((Int) -> Unit)? = null) : Node() {
    /** v12.0.3: plain-Persian terms (Terms.on) in every chip — occasions, day details, sky tiles. */
    var items: List<Pair<String, Int>> = items0.map { ir.nojum.calendar.gfx.data.Terms.plain(it.first) to it.second }
    private val boxes = ArrayList<FloatArray>()
    /** v12: a chip never exceeds the row width — a long title wraps inside a taller chip instead of running off screen. */
    private val lines = ArrayList<List<String>>()
    override fun measure(width: Float): Float {
        w = width; boxes.clear(); lines.clear()
        val g = Measure.g; var x = width; var y = 0f; var rowH = 0f
        val fs = M3.T.LABEL_L; val fw = 0
        val lh = Theme.ts(fs) * 1.45f; val one = maxOf(32f, lh + 12f)
        for ((t, _) in items) {
            val tw = g?.textWidth(t, fs, fw) ?: (t.length * 7f)
            val pad = 34f
            val ls = if (tw + pad <= width || g == null) listOf(t) else g.wrap(t, width - pad - 4f, fs, fw)
            val cw = if (ls.size == 1) minOf(width, tw + pad) else width
            val ch = if (ls.size == 1) one else ls.size * lh + 12f
            if (x - cw < 0 && x < width) { x = width; y += rowH + 8f; rowH = 0f }
            boxes += floatArrayOf(x - cw, y, cw, ch); lines += ls; x -= cw + 8f; rowH = maxOf(rowH, ch)
        }
        h = if (items.isEmpty()) 0f else y + rowH; return h
    }
    override fun draw(g: G2) {
        val lh = Theme.ts(M3.T.LABEL_L) * 1.45f
        for ((i, b) in boxes.withIndex()) {
            // modern minimal chip: a soft tonal pill, ink text; a small dot keeps the item's meaning colour (holiday, type)
            val c = items[i].second; val rc = minOf(b[3] / 2, DS.R_CHIP); val m = M3.c
            g.exact { e -> e.rrect(b[0], b[1], b[2], b[3], rc, m.surfaceContainerHigh) }
            val ls = lines.getOrElse(i) { listOf(items[i].first) }
            g.exact { e -> e.circle(b[0] + b[2] - 13f, b[1] + (if (ls.size == 1) b[3] / 2 else 6f + lh / 2), 3f, c or 0xFF000000.toInt()) }
            if (ls.size == 1) g.exact { e -> e.text(ls[0], b[0] + b[2] - 22f, b[1] + b[3] / 2, M3.T.LABEL_L, m.onSurface, 1, 0) }
            else for ((k, l) in ls.withIndex()) g.exact { e -> e.text(l, b[0] + b[2] - 22f, b[1] + 6f + lh * (k + .5f), M3.T.LABEL_L, m.onSurface, 1, 0) }
        }
    }
    override fun onTouch(e: TouchEvent): Boolean {
        if (onTap == null) return false
        if (e.type == Ev.UP) boxes.indexOfFirst { e.x >= it[0] && e.x <= it[0] + it[2] && e.y >= it[1] && e.y <= it[1] + it[3] }.let { if (it >= 0) { Ui.haptic(); onTap.invoke(it) } }
        return true
    }
}

// ---------------------------------------------------------------- switch & slider

class Switch(var on: Boolean, val onChange: (Boolean) -> Unit) : Node() {
    /** 48 dp touch target around the 36 dp switch. */
    override fun hit(px: Float, py: Float) = px >= -4f && py >= -6f && px <= w + 4f && py <= h + 6f
    private val t = M3.Motion.fastSpatial(if (on) 1f else 0f)
    private val pr = M3.Motion.fastSpatial(0f); private var down = false
    override fun measure(width: Float): Float { w = 56f; h = 36f; return h }
    override fun draw(g: G2) {
        // #102: the checked state is an accent-filled track + knob on the on-side, drawn with exact colours (Dark/LightAdapt used to remap
        // the pastel accent and the white knob, so ON looked like OFF) and never glow-dependent; Lite snaps instead of animating.
        t.target = if (on) 1f else 0f; val v = t.step()   // v13: M3 switches spring on interaction (settles → no frames)
        pr.target = if (down) 1f else 0f; val pk = pr.step()
        if (abs(t.vel) > .01f || abs(v - t.target) > .002f || abs(pr.vel) > .01f || abs(pk - pr.target) > .002f) Ui.frame()
        SwitchPaint.press = pk.coerceIn(0f, 1.2f)
        SwitchPaint.draw(g, w, h, v.coerceIn(0f, 1f)); SwitchPaint.press = 0f
    }
    override fun onTouch(e: TouchEvent): Boolean {
        when (e.type) { Ev.DOWN -> down = true; Ev.UP -> { if (down && hit(e.x, e.y)) { on = !on; Ui.haptic(); onChange(on) }; down = false }; Ev.CANCEL -> down = false; else -> {} }
        Ui.frame(); return true }
}

/** v13.1 M3 switch with icon thumb: 52×32 track; off = surfaceContainerHighest + 2 dp outline with a 24 dp outline thumb carrying a
 *  close (×) glyph in surfaceContainerHighest, on = primary track with a 24 dp onPrimary thumb carrying a check in primary; pressed
 *  thumb grows to 28 dp with a 40 dp state-layer halo. RTL: «on» sits on the left. Exact colours (never remapped by the adapters). */
private fun m3(g: G2, w: Float, h: Float, v: Float) {
    val m = M3.c; val tw = 52f; val th = 32f; val x0 = (w - tw) / 2; val y0 = (h - th) / 2; val pk = SwitchPaint.press
    g.rrect(x0, y0, tw, th, th / 2, C.mix(m.surface, m.primary, v))
    if (v < .99f) g.strokeRRect(x0 + 1f, y0 + 1f, tw - 2f, th - 2f, th / 2 - 1f, 2f, C.a(m.outline, 1f - v))
    val cx = x0 + tw - th / 2 - (tw - th) * v; val cy = y0 + th / 2; val r = 12f + 2f * pk.coerceIn(0f, 1f)
    // minimal: plain thumb (no glyph, no halo); the thumb position and the filled track carry the state
    g.circle(cx, cy, r - 2f, C.mix(m.outline, m.onPrimary, v))
}

/** #101/#102: switch + selected-pill colours with guaranteed contrast (checked vs unchecked ≥ 3:1, label on pill ≥ 4.5:1). */
object SwitchPaint {
    /** Pressed amount of the switch being drawn (0..1.2), set by [Switch.draw]. */
    @JvmField var press = 0f
    fun rawDraw(g: G2, block: () -> Unit) { when (g) { is DarkAdapt -> g.raw(block); is LightAdapt -> g.raw(block); else -> block() } }
    fun offTrack(): Int = if (Theme.isLight) 0xFFC9C7D6.toInt() else 0xFF3A3A48.toInt()
    fun bgRef(): Int = (if (Theme.isLight) 0xFFFFFFFF.toInt() else 0xFF14141C.toInt())
    /** Accent adjusted so it stands ≥ 3:1 from the off track and the card. */
    fun onTrack(): Int { var a = Theme.accent or 0xFF000000.toInt(); var k = 0
        while (k < 10 && (C.contrast(a, offTrack()) < 3.0 || C.contrast(a, bgRef()) < 3.0)) { a = if (Theme.isLight) C.mix(a, 0xFF000000.toInt(), .12f) else C.mix(a, -1, .12f); k++ }
        return a }
    fun onInk(bg: Int): Int = if (C.contrast(-1, bg) >= C.contrast(0xFF101018.toInt(), bg)) -1 else 0xFF101018.toInt()
    fun draw(g: G2, w: Float, h: Float, v: Float) = rawDraw(g) {
        m3(g, w, h, v)
    }
}

/**
 * v9 slider (shared by every page). Touch handling: the drag is claimed only after horizontal intent (|dx| > 6 dp and
 * |dx| > |dy|); from then on the scroll view can no longer steal it (Ui.holdScroll). A tap without drag jumps to the
 * tapped value; long-press (600 ms, no move) resets to [def]. The thumb follows the finger 1:1 with no snapping; the value
 * is delivered ONCE on release (callers that rebuild their page on change used to replace the node mid-drag → "stuck" slider).
 * ± buttons at both ends; haptic only at the ends and at the default. RTL: larger values to the left.
 */
class Slider(var value: Float, val min: Float, val max: Float, val step: Float = 0f, val rtl: Boolean = true,
             val format: (Float) -> String = { Fa.d((it * 100).roundToInt()) + "٪" }, val hue: Boolean = false, val def: Float = Float.NaN, val onChange: (Float) -> Unit) : Node() {
    private val defV = if (def.isNaN()) value else def
    private var drag = false; private var decided = false; private var downX = 0f; private var downY = 0f; private var downT = 0L
    private var visual = Float.NaN   // continuous thumb position (fraction) while dragging
    private var pending = false
    /** Thumb x in local dp (for tests). */
    fun thumbX(): Float { val f = if (drag && !visual.isNaN()) visual else frac(); val tw = w - pad * 2; return if (rtl) pad + tw * (1 - f) else pad + tw * f }
    private val bubble = Spring(0f, 260f, 22f)
    private val btn = 36f
    override fun measure(width: Float): Float { w = width; h = 52f; return h }
    private fun frac() = ((value - min) / (max - min)).coerceIn(0f, 1f)
    private val pad get() = btn + 14f
    private fun fracAt(x: Float): Float { val f = ((x - pad) / (w - pad * 2)).coerceIn(0f, 1f); return if (rtl) 1 - f else f }
    private fun snap(v: Float) = if (step > 0) (Math.round((v - min) / step) * step + min).coerceIn(min, max) else v.coerceIn(min, max)
    /** Discrete changes (± buttons, tap, reset): snapped to [step] and delivered at once. */
    private fun set(v: Float, force: Boolean) {
        val nv = snap(v); val changed = nv != value
        if (changed && (nv == min || nv == max || nv == defV)) Ui.haptic()
        value = nv; if (changed || force) onChange(value)
    }
    /** Drag: continuous, unsnapped, local only (the page is NOT rebuilt mid-drag, so the gesture can't be lost). */
    private fun dragTo(f: Float) { val nv = (min + (max - min) * f).coerceIn(min, max); if ((nv == min || nv == max) && nv != value) Ui.haptic(); value = nv; pending = true }
    override fun draw(g: G2) {
        val a = Theme.accent; val ty = h / 2; val tw = w - pad * 2
        val f = if (drag && !visual.isNaN()) visual else frac()
        val tx = if (rtl) pad + tw * (1 - f) else pad + tw * f
        if (!hue) { m3(g, ty, tw, tx); return }
        // ± buttons (RTL: plus on the left)
        for ((k, cx) in listOf(btn / 2, w - btn / 2).withIndex()) {
            g.circle(cx, ty, btn / 2, Theme.CHIP)
            val plus = (k == 0) == rtl
            g.line(cx - 7f, ty, cx + 7f, ty, 2f, Theme.TEXT2); if (plus) g.line(cx, ty - 7f, cx, ty + 7f, 2f, Theme.TEXT2)
        }
        if (hue) {
            val cols = IntArray(7) { C.hsv(it * 60f, .85f, 1f) }
            g.exact { e -> e.gradRRect(pad, ty - 4f, tw, 8f, 4f, pad, 0f, pad + tw, 0f, cols) }   // v12.0.11 bug 20: hues stay exact in light mode
        } else {
            g.rrect(pad, ty - 3f, tw, 6f, 3f, if (Theme.isLight) 0xFFE3E2F0.toInt() else 0x24FFFFFF)
            if (rtl) g.rrect(tx, ty - 3f, pad + tw - tx, 6f, 3f, a) else g.rrect(pad, ty - 3f, tx - pad, 6f, 3f, a)
            // default tick
            val df = ((defV - min) / (max - min)).coerceIn(0f, 1f); val dx = if (rtl) pad + tw * (1 - df) else pad + tw * df
            g.rect(dx - .75f, ty + 6f, 1.5f, 5f, Theme.TEXT3)
        }
        val tc = if (hue) C.hsv(value, .85f, 1f) else a
        if (hue) g.exact { e -> e.circle(tx, ty + 1f, 12f, 0x22000000); e.circle(tx, ty, 11f, -1); e.circle(tx, ty, 6f, tc) }
        else { g.circle(tx, ty + 1f, 12f, 0x22000000); g.circle(tx, ty, 11f, -1); g.circle(tx, ty, 6f, tc) }
        bubble.target = if (drag) 1f else 0f; val b = bubble.step()
        if (b > 0.02f) {
            g.save(); g.alphaLayer(b.coerceIn(0f, 1f))
            val s = format(value); val bw = g.textWidth(s, 12f, 1) + 20f; val by = ty - 28f - 4f * b
            g.rrect(tx - bw / 2, by - 12f, bw, 24f, 12f, tc); g.text(s, tx, by, 12f, Theme.ON_ACCENT, 0, 1); g.restore()
        }
    }
    /** v13 M3 Expressive slider: 16 dp track (active primary / inactive secondaryContainer) split by a 4×44 dp handle with 6 dp gaps,
     *  a stop dot at the inactive end, tonal ± icon buttons and an inverse-surface value label while dragging. */
    private fun m3(g: G2, ty: Float, tw: Float, tx: Float) {
        val m = M3.c
        g.exact { e ->
            for ((k, cx) in listOf(btn / 2, w - btn / 2).withIndex()) {
                e.circle(cx, ty, btn / 2, m.secondaryContainer); val plus = (k == 0) == rtl
                e.line(cx - 6f, ty, cx + 6f, ty, 2f, m.onSecondaryContainer); if (plus) e.line(cx, ty - 6f, cx, ty + 6f, 2f, m.onSecondaryContainer) }
            val th = 16f; val gap = 6f; val hw = if (drag) 1f else 2f   // M3E: 4 dp handle that narrows to 2 dp while dragged
            val l = pad; val r = pad + tw
            // active part runs from the «start» end (RTL: right) to the handle
            val (as0, as1) = if (rtl) (tx + gap) to r else l to (tx - gap)
            val (is0, is1) = if (rtl) l to (tx - gap) else (tx + gap) to r
            if (is1 - is0 > 1f) e.rrect(is0, ty - th / 2, is1 - is0, th, minOf(th / 2, (is1 - is0) / 2), m.secondaryContainer)
            if (as1 - as0 > 1f) e.rrect(as0, ty - th / 2, as1 - as0, th, minOf(th / 2, (as1 - as0) / 2), m.primary)
            // stop indicators: every step of a discrete slider (≤ 24 steps), else one at the inactive end; + default tick
            val nSteps = if (step > 0f) ((max - min) / step).roundToInt() else 0
            if (nSteps in 2..24) for (k in 0..nSteps) { val f = k / nSteps.toFloat(); val sx = if (rtl) l + 6f + (tw - 12f) * (1 - f) else l + 6f + (tw - 12f) * f
                if (abs(sx - tx) > gap + 3f) e.circle(sx, ty, 2f, if ((rtl && sx > tx) || (!rtl && sx < tx)) m.onPrimary else m.onSecondaryContainer) }
            else { val sx = if (rtl) l + 6f else r - 6f; if (abs(sx - tx) > 12f) e.circle(sx, ty, 2f, m.onSecondaryContainer) }
            val df = ((defV - min) / (max - min)).coerceIn(0f, 1f); val dx = if (rtl) pad + tw * (1 - df) else pad + tw * df
            if (abs(dx - tx) > 10f) e.rect(dx - .75f, ty + th / 2 + 3f, 1.5f, 4f, m.outline)
            val hh = if (drag) 44f else 40f
            e.rrect(tx - hw, ty - hh / 2, hw * 2, hh, hw, m.primary)
        }
        bubble.target = if (drag) 1f else 0f; val b = bubble.step()
        if (b > 0.02f) g.exact { e ->
            e.save(); e.alphaLayer(b.coerceIn(0f, 1f))
            val s = format(value); val bw = e.textWidth(s, M3.T.LABEL_L, 1) + 24f; val by = ty - 40f - 4f * b
            e.rrect(tx - bw / 2, by - 16f, bw, 32f, 16f, m.inverseSurface); e.text(s, tx, by, M3.T.LABEL_L, m.inverseOnSurface, 0, 1); e.restore() }
    }
    override fun onTouch(e: TouchEvent): Boolean {
        val tw = w - pad * 2
        when (e.type) {
            Ev.DOWN -> { downX = e.x; downY = e.y; downT = e.time; decided = false; drag = false; visual = Float.NaN }
            Ev.MOVE -> {
                if (!decided) {
                    val dx = abs(e.x - downX); val dy = abs(e.y - downY)
                    if (dx > 6f && dx > dy) { decided = true; drag = true; Ui.holdScroll = true; visual = frac() }
                    else if (dy > 10f) { decided = true }   // vertical intent: leave it to the scroll view
                    else if (e.time - downT > 600 && downX in pad..(w - pad)) { decided = true; set(defV, true); visual = Float.NaN }
                }
                if (drag) { visual = fracAt(e.x); dragTo(visual) }
            }
            Ev.UP -> {
                if (drag) { dragTo(fracAt(e.x)); pending = false; onChange(value) }   // released value kept exactly (no snap), written once
                else if (!decided) {
                    if (downX < btn + 6f || downX > w - btn - 6f) {   // ± buttons
                        val plus = (downX < btn + 6f) == rtl; val st = if (step > 0) step else (max - min) / 100f
                        set(value + if (plus) st else -st, true)
                    } else if (e.time - downT > 600) set(defV, true)
                    else set(min + (max - min) * fracAt(e.x), true)   // tap-to-jump
                }
                drag = false; visual = Float.NaN; Ui.holdScroll = false
            }
            Ev.CANCEL -> { if (pending) { pending = false; onChange(value) }; drag = false; visual = Float.NaN; Ui.holdScroll = false }
        }
        Ui.frame(); return true
    }
    override fun intercept(e: TouchEvent) = false
}

// ---------------------------------------------------------------- tabs & bottom nav

/** Segmented tab bar with a springy glowing indicator. RTL: index 0 at the right. */
class TabBar(val tabs: List<String>, var selected: Int = 0, val onSelect: (Int) -> Unit) : Node() {
    private val ind = Spring(selected.toFloat(), 260f, 26f)
    override fun measure(width: Float): Float { w = width; h = 42f; return h }
    override fun hit(px: Float, py: Float) = px >= 0f && py >= -3f && px <= w && py <= h + 3f   // 48 dp touch target
    override fun draw(g: G2) {
        ind.target = selected.toFloat(); if (Ui.lite || !Motion.on("nav")) ind.snap(ind.target)
        SegPaint.draw(g, w, h, tabs, ind.step(), 13.5f); if (abs(ind.vel) > .01f || abs(ind.value - ind.target) > .002f) Ui.frame()
    }
    override fun onTouch(e: TouchEvent): Boolean {
        if (e.type == Ev.UP) { val i = ((w - e.x) / (w / tabs.size)).toInt().coerceIn(0, tabs.size - 1); if (i != selected) { selected = i; Ui.haptic(); onSelect(i) } }
        Ui.frame(); return true
    }
}

/**
 * Bottom navigation, modern minimal. Eight real looks chosen by «سبک منوی پایین» (Settings.navStyle, kv "ui.navStyle", applied
 * in Theme.load → [style]); same destinations, icons and labels in every look, index 0 at the right (RTL).
 *  0 کپسول شناور — a rounded pill floating above the page with side margins, soft tonal fill; active = filled accent icon,
 *    accent label and a small accent dot under it.
 *  1 فقط نماد — a flat bar with a hairline top, icons only; the active destination expands into a soft accent pill holding its
 *    icon and label side by side (the others share the remaining width).
 *  2 خط زیرین — a flat bar with a hairline top, icon + label; active = accent icon and label under a short rounded accent line.
 *  3 داک — a compact centred dock; the active icon sits on an accent circle and only its label is shown.
 * The floating looks (0, 3) stop above the gesture bar and leave the page colour around them; the flat bars (1, 2) run under it.
 *
 * Four glass looks (owner's references «Glassy Navigation Tabs», Dec 2026). Each is a floating rounded bar of frosted glass: on
 * Android 12+ the page really runs under it and is blurred behind it (G2.backdropBegin / glass → RenderNode + RenderEffect); on older
 * phones (and software canvases) the same shape gets a solid translucent fill — no imitation blur. The page is NOT clipped above
 * these looks (that is what the glass shows), and its bottom padding clears the hump / circle.
 *  4 شیشه با برآمدگی — icon + label; the active tab sits in a hump that rises above the bar's top edge with smooth S-curved
 *    shoulders (at the bar's ends the hump becomes the bar's own rounded end); its icon is lifted into the hump, accent icon + label,
 *    a small accent dot under the label and a thin accent glow line along the bar's bottom edge, brightest under the active tab.
 *  5 نورافکن — icons only; a short bright accent bar on the top edge above the active icon casts a soft light cone down (accent
 *    gradient fading out), and the active icon sits in a faintly tinted rounded square.
 *  6 دایره‌ی شناور — icons only; the active icon is lifted into an accent circle with a compact soft halo (≈ 6 dp beyond its
 *    edge) that breaks out above the bar; the bar keeps a concave notch (filleted shoulders) around it, drawn as a faint groove in
 *    the glass: the gap between circle and notch is frosted with the bar (one glass fill, so no seam at the notch edge).
 *  7 شیشه‌ی گرم — light, warm-tinted frosted glass, icon + label on every tab, the active one in accent.
 * Hump, cone and circle slide to the new tab in 220 ms (cubic-bezier .2, 0, 0, 1 — no overshoot), instantly when «نوار پایین»
 * motion or reduce-motion is off; an icon lifts / lights as the hump or circle passes over it.
 *
 * Responsive and compact (owner, Dec 2026: "too big; make them responsive"). Every size follows the window width smoothly — no
 * size is tuned for one phone: u = 0 at 320 dp → 1 at ≥ 412 dp drives the icon (20 → 24 dp), the label (11 → 12 sp, × the
 * user's font scale), paddings, side margins (8 → 12 dp), corner radii, the hump (11 → 13 dp) and the circle (r 16 → 18 dp).
 * Width classes: compact < 360 dp, medium 360–600, expanded ≥ 600 (tablets / landscape): the bar (or, for the flat bars, the
 * row of tabs) is centred and never wider than [MAX_W]. Bars at font 1.0: labelled 52 → 57 dp, icons-only and dock 48 → 52 dp;
 * a larger font grows the labelled bars instead of cutting the labels. Every tab keeps a ≥ 48 × 48 dp touch slot. A pressed slot
 * shows a faint state layer; selection eases in ~150 ms (critically damped; instant with «نوار پایین» motion / reduce-motion off).
 */
class BottomNav(val items: List<Pair<String, String>>, var selected: Int = 0, val onSelect: (Int) -> Unit) : Node() {
    companion object {
        /** Current look, 0..7 (see the class comment). */
        @JvmStatic var style = 0
        /** Row titles of «سبک منوی پایین», in [style] order. */
        val STYLES = listOf("کپسول شناور", "فقط نماد", "خط زیرین", "داک", "شیشه با برآمدگی", "نورافکن", "دایره‌ی شناور", "شیشه‌ی گرم")
        const val COUNT = 8
        /** Icon size range (dp), smallest on a 320 dp window, largest from 412 dp up. */
        const val ICON = 24f; const val ICON_MIN = 20f
        /** Widest bar (expanded windows: tablets, landscape, foldables); it is centred. */
        const val MAX_W = 480f
        /** Circle centre below the bar's top edge (look 6); notch = circle + [NGAP], shoulders [FIL]. */
        const val DY = 2f; const val NGAP = 3.5f; const val FIL = 5f
        /** How far look 6's halo reaches beyond the circle's edge (dp); the node's top leaves room for it. */
        const val GLOW = 6f
        /** Backdrop blur radius (dp) and the selection slide (s). */
        const val BLUR = 20f; const val SLIDE = .22f
        private const val K = .5523f   // cubic handle of a quarter circle
        /** Glass tint (opaque RGB) and its alpha over a real blur / as the solid fallback; light and dark, neutral and warm. */
        fun glassTint(dark: Boolean, warm: Boolean): Int = when { warm && dark -> M3.Min.WARM_D; warm -> M3.Min.WARM_L; dark -> M3.Min.GLASS_D; else -> M3.Min.GLASS_L }
        fun glassAlpha(dark: Boolean, warm: Boolean, blurred: Boolean): Float = if (!blurred) .95f else if (warm) (if (dark) .74f else .72f) else (if (dark) .66f else .64f)
        /** Width class of a window [w] dp wide: 0 compact (< 360), 1 medium (360–600), 2 expanded (≥ 600). */
        fun widthClass(w: Float): Int = if (w < 360f) 0 else if (w < 600f) 1 else 2
    }
    private val n get() = items.size
    private val ind = M3.Motion.fastSpatial(selected.toFloat())
    private val ex = Array(items.size) { M3.Motion.fastSpatial(if (it == selected) 1f else 0f) }
    private val press = M3.Motion.fastEffects(0f); private var pressIdx = -1; private var pressShown = -1
    // last laid-out slots (x, width) and the touchable band, shared by draw and touch
    private val sx = FloatArray(items.size); private val sw = FloatArray(items.size)
    private var bandX = 0f; private var bandW = 0f; private var bandY = 0f; private var bandH = 0f
    private val st get() = style.coerceIn(0, COUNT - 1)
    /** The glass looks (4–7): the page runs under them, so [NojumApp] does not clip it at the bar. */
    val seeThrough: Boolean get() = st >= 4
    /** Set by [NojumApp] each frame: the page behind was captured with G2.backdropBegin, so [glassBody] may blur it. */
    var backdrop = false

    // ------------------------------------------------------------------ responsive metrics (set in measure from the width)
    /** 0 on a 320 dp window → 1 from 412 dp up (linear in between): every size below follows it, so nothing jumps. */
    private var u = 1f
    /** Icon size (dp), label size (sp, before the user's font scale), and the window's width class. */
    var iconSize = ICON; private set
    var labelSp = M3.T.LABEL_M; private set
    var widthClass = 1; private set
    private var padV = 7f; private var gapIL = 3f; private var side = 12f; private var gapTop = 4f; private var gapBot = 10f
    /** Look 4's hump height above the bar's top edge, and look 6's circle radius (dp). */
    var humpH = 13f; private set
    var circleR = 18f; private set
    /** Look 5's light bar: half its width (dp). */
    var beamHalf = 12f; private set
    private fun metrics(width: Float) {
        u = ((width - 320f) / 92f).coerceIn(0f, 1f); widthClass = widthClass(width)
        iconSize = ICON_MIN + (ICON - ICON_MIN) * u; labelSp = M3.T.LABEL_M - 1f + u
        padV = 6f + u; gapIL = 2f + u; side = 8f + 4f * u; gapTop = 3f + u; gapBot = 8f + 2f * u
        humpH = 11f + 2f * u; circleR = 16f + 2f * u; beamHalf = 10f + 2f * u
    }
    /** Page content is clipped this far above the nav's top: 0 under a flat bar (cut by its hairline); above a floating look,
     *  enough that 12–16 dp of page colour (with the look's own top gap) is left between the last visible content and it. */
    val clipGap: Float get() = if (st == 1 || st == 2) 0f else 12f + 4f * u - gapTop
    /** One label line at the user's font scale. */
    private fun lh() = Theme.ts(labelSp) * 1.34f
    /** Icon + gap + label: the block every labelled look centres. */
    private fun block() = iconSize + gapIL + lh()
    /** Labelled bars (0, 2, 4, 7): the block with [padV] above and below, at least 52 → 56 dp. */
    private fun lbH() = maxOf(52f + 4f * u, block() + 2 * padV)
    /** Icons-only bars (5, 6): 48 → 52 dp. */
    private fun ioH() = maxOf(48f + 4f * u, iconSize + 28f)
    private fun pillH() = maxOf(32f + 4f * u, Theme.ts(labelSp + 2f) * 1.34f + 12f)
    private fun bar1H() = maxOf(ioH(), pillH() + 12f + 4f * u)
    private fun dockR() = 14f + u
    private fun dockH() = maxOf(48f + 4f * u, 3f + 2 * dockR() + 1f + lh() + 3f)
    /** Width of a floating bar: the window minus its side margins, never wider than [MAX_W]. */
    private fun floatW() = minOf(w - side * 2, MAX_W)
    /** The row of tabs on a flat bar (1, 2): full width less 8 dp each side, centred and ≤ [MAX_W] on wide windows. */
    private fun flatRow(): Float = minOf(w - 16f, MAX_W)
    // responsive pass: the bar keeps its own responsive metrics ([Rs.raw] — no second scale on top)
    override fun measure(width: Float): Float = Rs.raw { measure0(width) }
    private fun measure0(width: Float): Float {
        w = width; metrics(width)
        h = when (st) { 0 -> gapTop + lbH() + gapBot; 1 -> bar1H(); 2 -> lbH(); 3 -> gapTop + dockH() + gapBot
            4 -> humpH + 3f + lbH() + gapBot; 5 -> gapTop + ioH() + gapBot; 6 -> circleR - DY + GLOW + 1f + ioH() + gapBot
            else -> gapTop + lbH() + gapBot }
        if (seeThrough) glassLayout() else plainLayout()
        return h
    }
    private fun animate() {
        val snap = !Motion.on("nav")
        ind.target = selected.toFloat(); if (snap) ind.snap(ind.target)
        var moving = false
        ind.step(); if (abs(ind.vel) > .01f || abs(ind.value - ind.target) > .002f) moving = true
        for (i in ex.indices) { val s = ex[i]; s.target = if (i == selected) 1f else 0f; if (snap) s.snap(s.target)
            s.step(); if (abs(s.vel) > .01f || abs(s.value - s.target) > .002f) moving = true }
        press.target = if (pressIdx >= 0) 1f else 0f; if (pressIdx >= 0) pressShown = pressIdx
        press.step(); if (abs(press.vel) > .01f || abs(press.value - press.target) > .003f) moving = true
        if (moving) Ui.frame()
    }
    private fun e(i: Int) = ex[i].value.coerceIn(0f, 1f)
    private fun pk(i: Int) = if (i == pressShown) press.value.coerceIn(0f, 1f) else 0f
    /** Equal slots right → left inside [x, x + width]. */
    private fun equalSlots(x: Float, width: Float) { val s = width / n; for (i in 0 until n) { sw[i] = s; sx[i] = x + width - (i + 1) * s } }
    private fun icon(g: G2, i: Int, cx: Float, cy: Float, col: Int) {
        val name = items[i].first
        if (e(i) > .5f && Icons.sym(name, true) != null) Icons.drawFilled(g, name, cx, cy, iconSize, col) else Icons.draw(g, name, cx, cy, iconSize, col, 1.75f)
    }
    /** The bar's visible rectangle [left, top, width, height] in local dp (every look; for the glass looks the bar without its
     *  hump / circle). Read by NavStyleTest. */
    val barRect: FloatArray get() = if (seeThrough) floatArrayOf(gL, gTop, gW, gH) else floatArrayOf(bandX, bandY, bandW, bandH)
    /** Where the label row is centred and how wide each slot is (layout probe for NavStyleTest). */
    fun slotCenter(i: Int): Float = sx[i] + sw[i] / 2
    fun slotWidth(i: Int): Float = sw[i]
    /** Lays out the opaque looks' bar and slots (the glass looks use [glassLayout]); measure and draw both call it. */
    private fun plainLayout() {
        when (st) {
            0 -> { val cw = floatW(); bandX = (w - cw) / 2; bandW = cw; bandY = gapTop; bandH = lbH(); equalSlots(bandX + 6f, cw - 12f) }
            1 -> { bandX = 0f; bandW = w; bandY = 0f; bandH = bar1H() }
            2 -> { val rw = flatRow(); bandX = 0f; bandW = w; bandY = 0f; bandH = lbH(); equalSlots((w - rw) / 2, rw) }
            3 -> { val iw = ((minOf(w, MAX_W) - 24f - 12f) / n).coerceIn(48f, 52f + 4f * u); val dw = iw * n + 12f
                bandX = (w - dw) / 2; bandW = dw; bandY = gapTop; bandH = dockH(); equalSlots(bandX + 6f, dw - 12f) }
        }
    }

    override fun draw(g: G2) = Rs.raw { draw0(g) }
    private fun draw0(g: G2) {
        animate(); stepPos()
        val m = M3.c; val dark = !Theme.light; val ic = iconSize
        if (!seeThrough) plainLayout()
        when (st) {
            0 -> {   // floating capsule
                val cx0 = bandX; val cw = bandW; val ch = bandH; val cy0 = bandY
                val fill = if (dark) m.surfaceContainerHighest else m.surfaceContainerHigh
                // icon + label centred on the capsule (measured: the symbol's empty top ≈ the label's empty bottom, so no optical shift);
                // the active dot sits in the bottom padding, under the label
                val top = cy0 + (ch - block()) / 2; val dotY = top + block() + minOf(3f, (ch - block()) / 4 + 1f)
                g.exact { ee -> ee.rrect(cx0, cy0, cw, ch, ch / 2, fill)
                    for (i in 0 until n) { val p = pk(i); if (p > .01f) ee.rrect(sx[i] + 3f, cy0 + 4f, sw[i] - 6f, ch - 8f, (ch - 8f) / 2, C.a(m.onSurface, .08f * p)) }
                    for (i in 0 until n) { val k = e(i); val c = sx[i] + sw[i] / 2
                        val col = C.mix(m.onSurfaceVariant, m.primary, k)
                        icon(ee, i, c, top + ic / 2, col)
                        ee.textFit(items[i].second, c, top + ic + gapIL + lh() / 2, sw[i] - 6f, labelSp, col, 0, if (k > .5f) 3 else 0)
                        if (k > .01f) ee.circle(c, dotY, 1.75f * k, C.a(m.primary, k)) } }
            }
            1 -> {   // icons only, active expands into a pill with its label
                val bh = bandH; val rw = flatRow(); val rx = (w - rw) / 2
                val base = rw / n; val ph = pillH(); val pcy = bh / 2; val lsp = labelSp + 2f; val ip = 12f + 2f * u
                g.exact { ee ->
                    ee.rect(0f, 0f, w, bh + 120f, m.surface)   /* runs under the gesture-bar inset */
                    ee.rect(0f, 0f, w, 1f, m.outlineVariant)
                    val full = FloatArray(n) { minOf(ip + ic + 6f + ee.textWidth(items[it].second, lsp, 3) + ip + 2f, rw - (n - 1) * 48f) }
                    val extra = FloatArray(n) { e(it) * maxOf(0f, full[it] - base) }; val tot = extra.sum()
                    val rest = (0 until n).sumOf { (1f - e(it)).toDouble() }.toFloat()
                    var x = rx + rw
                    for (i in 0 until n) { val wi = base + extra[i] - (if (rest > .001f) tot * (1f - e(i)) / rest else 0f); sw[i] = wi; x -= wi; sx[i] = x }
                    for (i in 0 until n) { val k = e(i); val c = sx[i] + sw[i] / 2; val pw = 48f + k * (minOf(full[i], sw[i] - 4f) - 48f)
                        val pr = c + pw / 2
                        if (k > .01f) ee.rrect(c - pw / 2, pcy - ph / 2, pw, ph, ph / 2, C.a(m.primaryContainer, k))
                        val p = pk(i); if (p > .01f) ee.rrect(c - pw / 2, pcy - ph / 2, pw, ph, ph / 2, C.a(m.onSurface, .08f * p))
                        val col = C.mix(m.onSurfaceVariant, m.onPrimaryContainer, k)
                        val icx = c + (pr - ip - ic / 2 - c) * k
                        icon(ee, i, icx, pcy, col)
                        if (k > .3f) { val a = (k - .3f) / .7f
                            ee.textFit(items[i].second, pr - ip - ic - 6f, pcy, maxOf(0f, pw - ip - ic - 6f - ip), lsp, C.a(col, a), 1, 3) } }
                }
            }
            2 -> {   // underline tabs
                val bh = bandH; val top = (bh - block()) / 2; val rw = flatRow(); val rx = (w - rw) / 2; val lw = 24f + 4f * u
                g.exact { ee ->
                    ee.rect(0f, 0f, w, bh + 120f, m.surface)   /* runs under the gesture-bar inset */
                    ee.rect(0f, 0f, w, 1f, m.outlineVariant)
                    val s = sw[0]; val icx = rx + rw - (ind.value + .5f) * s
                    ee.rrect(icx - lw / 2, 0f, lw, 3f, 1.5f, m.primary)   // the short accent line sits on the bar's top edge, over the hairline
                    for (i in 0 until n) { val p = pk(i); val c = sx[i] + sw[i] / 2
                        if (p > .01f) ee.rrect(c - minOf(32f, sw[i] / 2 - 2f), top - 3f, minOf(64f, sw[i] - 4f), block() + 6f, 12f, C.a(m.onSurface, .08f * p)) }
                    for (i in 0 until n) { val k = e(i); val c = sx[i] + sw[i] / 2
                        val col = C.mix(m.onSurfaceVariant, m.primary, k)
                        icon(ee, i, c, top + ic / 2, col)
                        ee.textFit(items[i].second, c, top + ic + gapIL + lh() / 2, sw[i] - 6f, labelSp, col, 0, if (k > .5f) 3 else 0) } }
            }
            3 -> {   // dock
                val dx = bandX; val dw = bandW; val dh = bandH; val dy = bandY; val iw = (dw - 12f) / n; val r = dockR()
                val fill = if (dark) m.surfaceContainerHighest else m.surfaceContainerHigh
                val ccy = dy + 3f + r
                g.exact { ee -> ee.rrect(dx, dy, dw, dh, minOf(dh / 2, 18f + 2f * u), fill)
                    val icx = dx + dw - 6f - (ind.value + .5f) * iw
                    ee.circle(icx, ccy, r, m.primary)
                    for (i in 0 until n) { val p = pk(i); if (p > .01f) ee.circle(sx[i] + sw[i] / 2, ccy, r + 4f, C.a(m.onSurface, .08f * p)) }
                    for (i in 0 until n) { val k = e(i); val c = sx[i] + sw[i] / 2
                        icon(ee, i, c, ccy, C.mix(m.onSurfaceVariant, m.onPrimary, k))
                        if (k > .01f) ee.textFit(items[i].second, c, ccy + r + 1f + lh() / 2, iw + 20f, labelSp, C.a(m.onSurface, k), 0, 3) } }
            }
            else -> drawGlass(g)
        }
    }

    // ------------------------------------------------------------------ glass looks (4–7)
    // bar geometry, laid out in measure (touch needs it before the first draw)
    private var gL = 0f; private var gW = 0f; private var gTop = 0f; private var gH = 0f; private var gRad = 0f; private var gIns = 8f; private var gSw = 0f
    /** Corner radius of the glass bar now (dp; read by NavStyleTest). */
    val cornerR: Float get() = gRad
    private fun notchR() = circleR + NGAP
    /** Horizontal distance from the circle's centre to where the notch's shoulder meets the bar's top edge. */
    private fun notchDx(): Float { val a = notchR() + FIL; val b = FIL - DY; return kotlin.math.sqrt(a * a - b * b) }
    private fun glassLayout() {
        gW = floatW(); gL = (w - gW) / 2
        when (st) {
            4 -> { gTop = humpH + 3f; gH = lbH(); gRad = 18f + 4f * u; gIns = 6f + 2f * u }
            // the light bar on the top edge must stay on the straight part even above the end tabs: the slots are inset so the
            // end slot's centre is ≥ corner radius + half the light bar + 4 dp from the bar's end
            5 -> { gTop = gapTop; gH = ioH(); gRad = 18f + 4f * u; val need = gRad + beamHalf + 4f; val min = 8f + 4f * u
                gIns = if (n > 1) maxOf(min, (need - gW / (2 * n)) / (1f - 1f / n)) else min }
            // the notch (with its shoulders) must stay on the straight top edge even under the end tabs: the slots are inset so
            // that end slot's centre is ≥ notchDx + corner radius from the bar's end
            6 -> { gTop = circleR - DY + GLOW + 1f; gH = ioH(); gRad = 16f + 2f * u; val need = notchDx() + gRad; val min = 6f + 2f * u
                gIns = if (n > 1) maxOf(min, (need - gW / (2 * n)) / (1f - 1f / n)) else min }
            else -> { gTop = gapTop; gH = lbH(); gRad = 18f + 2f * u; gIns = 6f + 2f * u }
        }
        gSw = (gW - 2 * gIns) / n
        for (i in 0 until n) { sw[i] = gSw; sx[i] = gL + gW - gIns - (i + 1) * gSw }
        bandX = gL; bandW = gW; bandY = gTop; bandH = gH
    }
    /** Centre x of (fractional) slot [k], index 0 at the right. */
    private fun cAt(k: Float) = gL + gW - gIns - (k + .5f) * gSw

    // selection slide: a 220 ms tween (cubic-bezier .2, 0, 0, 1 — decelerating, never past the target)
    private var pFrom = selected.toFloat(); private var pTo = selected.toFloat(); private var pT = 1f
    /** Where the hump / cone / circle is now, in slot units. */
    var pos = selected.toFloat(); private set
    /** Centre x of the hump / cone / circle now (layout probe for NavStyleTest). */
    val activeCx: Float get() = cAt(pos)
    private fun stepPos() {
        val tgt = selected.coerceIn(0, maxOf(0, n - 1)).toFloat()
        if (tgt != pTo) { pFrom = pos; pTo = tgt; pT = 0f }
        if (!Motion.on("nav") || Ui.reduceMotion) pT = 1f
        if (pT < 1f) { pT = minOf(1f, pT + Ui.dt / SLIDE); Ui.frame() }
        pos = pFrom + (pTo - pFrom) * emph(pT)
    }
    private fun bez(u: Float, p1: Float, p2: Float): Float { val v = 1f - u; return 3f * v * v * u * p1 + 3f * v * u * u * p2 + u * u * u }
    private fun emph(t: Float): Float {
        if (t <= 0f) return 0f; if (t >= 1f) return 1f
        var lo = 0f; var hi = 1f; repeat(20) { val mid = (lo + hi) / 2; if (bez(mid, .2f, 0f) < t) lo = mid else hi = mid }
        return bez((lo + hi) / 2, 0f, 1f)
    }
    /** 1 when the hump / circle is centred on tab [i], falling to 0 one slot away (sharper for the small circle). */
    private fun near(i: Int, sharp: Float = 1f) = (1f - abs(pos - i) * sharp).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

    // paths (one closed outline each, so the hairline never crosses the inside)
    private fun arc(p: Path2, cx: Float, cy: Float, r: Float, a0: Float, sweep: Float) {
        val segs = kotlin.math.ceil(abs(sweep) / 90f).toInt().coerceAtLeast(1); val d = Math.toRadians((sweep / segs).toDouble())
        val k = (4.0 / 3.0 * kotlin.math.tan(d / 4)).toFloat(); var a = Math.toRadians(a0.toDouble())
        repeat(segs) { val a1 = a + d
            val c0 = kotlin.math.cos(a).toFloat(); val s0 = kotlin.math.sin(a).toFloat(); val c1 = kotlin.math.cos(a1).toFloat(); val s1 = kotlin.math.sin(a1).toFloat()
            p.cubicTo(cx + r * (c0 - k * s0), cy + r * (s0 + k * c0), cx + r * (c1 + k * s1), cy + r * (s1 - k * c1), cx + r * c1, cy + r * s1); a = a1 }
    }
    private fun rrPath(x: Float, y: Float, ww: Float, hh: Float, r: Float): Path2 = Path2().moveTo(x, y + r)
        .cubicTo(x, y + r - r * K, x + r - r * K, y, x + r, y).lineTo(x + ww - r, y)
        .cubicTo(x + ww - r + r * K, y, x + ww, y + r - r * K, x + ww, y + r).lineTo(x + ww, y + hh - r)
        .cubicTo(x + ww, y + hh - r + r * K, x + ww - r + r * K, y + hh, x + ww - r, y + hh).lineTo(x + r, y + hh)
        .cubicTo(x + r - r * K, y + hh, x, y + hh - r + r * K, x, y + hh - r).close()
    private fun circlePath(cx: Float, cy: Float, r: Float): Path2 { val p = Path2().moveTo(cx + r, cy); arc(p, cx, cy, r, 0f, 360f); return p.close() }
    /** The bar's lower part: right side down from (R, top + r), bottom corners, closed back up the left side. */
    private fun closeBottom(p: Path2, L: Float, R: Float, top: Float, bot: Float, r: Float): Path2 = p.lineTo(R, bot - r)
        .cubicTo(R, bot - r + r * K, R - r + r * K, bot, R - r, bot).lineTo(L + r, bot)
        .cubicTo(L + r - r * K, bot, L, bot - r + r * K, L, bot - r).close()
    /** Base width of the hump: on the straight top edge at the end tabs when it fits there; otherwise wide enough that the end
     *  tab's hump always becomes the bar's rounded end (so every resting state is one of the two clean shapes, never a blend). */
    private fun humpBase(): Float { val fit = gSw + 2 * gIns - 2 * gRad; val q = humpH / 16f   // sizes scale with the hump
        return if (fit >= 72f * q) minOf((gSw * 1.4f).coerceIn(72f * q, 104f * q), fit) else maxOf((gSw * 1.5f).coerceIn(72f * q, 104f * q), fit + 32f * q) }
    /** Look 4: the bar with a hump centred on [c]. Each side of the hump is a smooth S (horizontal tangents at the foot and on the
     *  plateau); where the foot would run into the bar's corner, that side becomes a wall: the bar's end rises to the plateau
     *  with its own rounded corner. [e] blends the two forms continuously while the hump slides. */
    private fun humpPath(L: Float, R: Float, top: Float, bot: Float, r: Float, c: Float): Path2 {
        val hh = humpH; val rt = minOf(r, 14f); val wb = humpBase(); val wt = wb * .34f
        fun lp(a: Float, b: Float, e: Float) = a + (b - a) * e
        val eL = (((L + r) - (c - wb / 2)) / 16f).coerceIn(0f, 1f); val eR = (((c + wb / 2) - (R - r)) / 16f).coerceIn(0f, 1f)
        val fA = maxOf(c - wb / 2, L + r); val pA = maxOf(c - wt / 2, fA + 2f); val sA = pA - fA
        val fAR = minOf(c + wb / 2, R - r); val pAR = minOf(c + wt / 2, fAR - 2f); val sAR = fAR - pAR
        val tH = top - hh
        // Each end is the same pieces in both forms, so the blend never adds a step: wall, corner, flat run, shoulder.
        //  A (hump away from the end): wall to the bar's corner, quarter corner r, flat top edge to the foot, S-shoulder up.
        //  B (hump on the end tab): wall up to tH + rt, a zero corner, no flat run, and the shoulder IS the plateau's rounded
        //  corner (quarter rt). While blending, the corner shrinks and the tangent where it meets the shoulder turns from
        //  horizontal (A) to vertical (B) — shared by both curves, so the outline stays smooth (no crease) and never has a flat
        //  shelf / momentary dent between corner and shoulder (the flat run is already 0 whenever eL > 0: the foot is then
        //  clamped to the corner's end).
        val p = Path2().moveTo(L, top + r)
        // the corner is a true circular arc of radius r·(1 − e) that turns from the wall's vertical to the joint's direction
        // θ = 90°·e (0 = horizontal, A; 90° = vertical, B); the shoulder leaves the joint along the same direction
        run {
            val th = (eL * Math.PI / 2).toFloat(); val dx = kotlin.math.cos(th); val dy = -kotlin.math.sin(th)
            val phi = 90f * (1f - eL); val rc = r * (1f - eL); val pr = Math.toRadians(phi.toDouble())
            val jy = lp(top, tH + rt, eL); val wl = jy + rc * kotlin.math.sin(pr).toFloat(); val jx = L + rc * (1f - kotlin.math.cos(pr).toFloat())
            p.lineTo(L, wl); if (rc > .01f) arc(p, L + rc, wl, rc, 180f, phi)
            if (eL <= 0f) p.lineTo(fA, top)
            val sx0 = if (eL <= 0f) fA else jx; val k3 = lp(sA * .5f, rt * K, eL)
            p.cubicTo(sx0 + dx * k3, jy + dy * k3, lp(pA - sA * .5f, L + rt - rt * K, eL), tH, lp(pA, L + rt, eL), tH)
        }
        // plateau, then the right end mirrored
        run {
            val th = (eR * Math.PI / 2).toFloat(); val dx = kotlin.math.cos(th); val dy = kotlin.math.sin(th)
            val phi = 90f * (1f - eR); val rc = r * (1f - eR); val pr = Math.toRadians(phi.toDouble())
            val jy = lp(top, tH + rt, eR); val wr = jy + rc * kotlin.math.sin(pr).toFloat(); val jx = R - rc * (1f - kotlin.math.cos(pr).toFloat())
            val ex = if (eR <= 0f) fAR else jx; val k3 = lp(sAR * .5f, rt * K, eR)
            p.lineTo(lp(pAR, R - rt, eR), tH)
            p.cubicTo(lp(pAR + sAR * .5f, R - rt + rt * K, eR), tH, ex - dx * k3, jy - dy * k3, ex, jy)
            if (eR <= 0f) p.lineTo(R - r, top)
            if (rc > .01f) arc(p, R - rc, wr, rc, -phi, phi)
        }
        p.lineTo(R, top + r)
        return closeBottom(p, L, R, top, bot, r)
    }
    /** Look 6: the notch's outline alone (shoulder fillet, the arc around the circle, the other fillet), open at both ends on the
     *  top edge — stroked faintly as a groove in the glass (the glass itself is one fill, the gap included). */
    private fun notchGroove(top: Float, c: Float): Path2 {
        val rn = notchR(); val f = FIL; val cy = top + DY; val dx = notchDx()
        fun deg(y: Float, x: Float) = Math.toDegrees(kotlin.math.atan2(y.toDouble(), x.toDouble())).toFloat()
        val p = Path2().moveTo(c - dx, top)
        val aL = deg(cy - (top + f), dx); arc(p, c - dx, top + f, f, -90f, aL + 90f)
        val n0 = deg(f - DY, -dx); val n1 = deg(f - DY, dx); arc(p, c, cy, rn, n0, n1 - n0)
        val aR = deg(cy - (top + f), -dx); arc(p, c + dx, top + f, f, aR, -90f - aR)
        return p
    }

    /** Frosted glass: the real blur of the page behind (when the backdrop was captured and the platform blurs), then the tint at its
     *  alpha (higher, near-opaque, when nothing was blurred), a faint light sheen over the upper part and a hairline edge. */
    private fun glassBody(ee: G2, p: Path2, warm: Boolean, sheenTop: Float) {
        val dark = !Theme.light
        val blurred = backdrop && ee.glass(p, BLUR, x, y)
        ee.fillPath(p, C.a(glassTint(dark, warm), glassAlpha(dark, warm, blurred)))
        val wht = 0xFFFFFFFF.toInt()
        ee.shade(p, 0f, sheenTop, 0f, gTop + gH, intArrayOf(C.a(wht, if (dark) .07f else if (warm) .30f else .45f), C.a(wht, 0f)), floatArrayOf(0f, .7f))
        ee.strokePath(p, 1f, hairline(dark, warm))
    }
    private fun hairline(dark: Boolean, warm: Boolean) = if (dark) C.a(0xFFFFFFFF.toInt(), .13f) else C.a(0xFF000000.toInt(), if (warm) .10f else .09f)
    private fun iconK(g: G2, i: Int, cx: Float, cy: Float, col: Int, filled: Boolean) {
        val name = items[i].first
        if (filled && Icons.sym(name, true) != null) Icons.drawFilled(g, name, cx, cy, iconSize, col) else Icons.draw(g, name, cx, cy, iconSize, col, 1.75f)
    }
    private fun pressLayer(ee: G2, m: M3.Scheme) { for (i in 0 until n) { val p = pk(i); if (p > .01f) {
        val hh = gH - 8f; ee.rrect(sx[i] + 3f, gTop + 4f, sw[i] - 6f, hh, minOf(hh / 2, 18f), C.a(m.onSurface, .08f * p)) } } }

    private fun drawGlass(g: G2) {
        glassLayout()
        val m = M3.c; val dark = !Theme.light; val L = gL; val R = gL + gW; val top = gTop; val bot = gTop + gH; val c = cAt(pos)
        val wht = 0xFFFFFFFF.toInt(); val ic = iconSize
        g.exact { ee -> when (st) {
            4 -> {   // glass bump
                glassBody(ee, humpPath(L, R, top, bot, gRad, c), false, top - humpH)
                // thin accent glow line on the bar's bottom edge, brightest under the active tab, with a soft glow around it
                // both stay on the bar's straight bottom edge: the glow shrinks near an end tab instead of spilling past the bar,
                // and the line fades out over its last 20 dp instead of stopping while still bright
                val spread = (gW * .30f).coerceIn(60f, 130f); val x0 = L + gRad; val x1 = R - gRad
                ee.halo(c, bot, minOf(spread * .75f, minOf(c - x0, x1 - c) + 12f), 5f, C.a(m.primary, if (dark) .42f else .26f))
                val lp = Path2().moveTo(x0, bot - 1.25f).lineTo(x1, bot - 1.25f).lineTo(x1, bot + .25f).lineTo(x0, bot + .25f).close()
                val ns = 25; val cols = IntArray(ns); val stops = FloatArray(ns)
                for (k in 0 until ns) { val t = k / (ns - 1f); val xx = x0 + (x1 - x0) * t; stops[k] = t
                    val a = (1f - abs(xx - c) / spread).coerceIn(0f, 1f) * minOf(1f, (xx - x0) / 20f, (x1 - xx) / 20f).coerceIn(0f, 1f)
                    cols[k] = C.a(m.primary, a) }
                ee.shade(lp, x0, bot, x1, bot, cols, stops)
                pressLayer(ee, m)
                // the active icon rises into the hump (its centre ≈ 3/8 of the hump height below the bar's top edge)
                val bt = top + (gH - block()) / 2; val lift = (gH - block()) / 2 + humpH * .375f
                // the dot hangs under the label but stays ≥ 2.5 dp clear of the accent line on the bottom edge (font 1.3 at 320 dp)
                val dotY = minOf(bt + block() + 2.75f, bot - 2.5f - 1.5f)
                for (i in 0 until n) { val k = near(i); val cx = sx[i] + sw[i] / 2; val col = C.mix(m.onSurfaceVariant, m.primary, k)
                    iconK(ee, i, cx, bt + ic / 2 - lift * k, col, k > .5f)
                    ee.textFit(items[i].second, cx, bt + ic + gapIL + lh() / 2, sw[i] - 6f, labelSp, col, 0, if (k > .5f) 3 else 0)
                    if (k > .01f) ee.circle(cx, dotY, 1.5f * k, C.a(m.primary, k)) }
            }
            5 -> {   // spotlight
                glassBody(ee, rrPath(L, top, gW, gH, gRad), false, top)
                val cy = top + gH / 2; val hb = minOf(56f, gSw + 8f) / 2; val cb = top + gH * .8f; val bh = beamHalf
                val cone = Path2().moveTo(c - bh, top + 1f).lineTo(c + bh, top + 1f).lineTo(c + hb, cb).lineTo(c - hb, cb).close()
                ee.shade(cone, c, top + 1f, c, cb, intArrayOf(C.a(m.primary, if (dark) .34f else .24f), C.a(m.primary, if (dark) .10f else .07f), C.a(m.primary, 0f)), floatArrayOf(0f, .45f, 1f))
                val sq = minOf(gH - 12f, 36f + 4f * u); ee.rrect(c - sq / 2, cy - sq / 2, sq, sq, 12f + 2f * u, C.a(m.primary, if (dark) .18f else .11f))
                pressLayer(ee, m)
                ee.halo(c, top, bh + 14f, 6f, C.a(m.primary, if (dark) .55f else .38f))
                ee.rrect(c - bh, top - 1.5f, bh * 2, 3f, 1.5f, if (dark) C.mix(m.primary, wht, .35f) else m.primary)
                val act = if (dark) m.onPrimaryContainer else m.primary
                for (i in 0 until n) { val k = near(i); iconK(ee, i, sx[i] + sw[i] / 2, cy, C.mix(m.onSurfaceVariant, act, k), k > .5f) }
            }
            6 -> {   // floating circle in a notch
                // one glass fill for the bar AND the gap between the circle and the notch (the plain rounded bar: the circle covers
                // its own part), so the notch region is frosted like the rest — real blur where the platform blurs, the 95 % fill
                // elsewhere — with no second fill meeting the first (no seam); the bar's hairline keeps its straight top edge, and
                // the notch stays visible as a faint groove line in the glass
                val bar = rrPath(L, top, gW, gH, gRad)
                glassBody(ee, bar, false, top)
                ee.strokePath(notchGroove(top, c), 1f, C.a(hairline(dark, false), .7f))
                pressLayer(ee, m)
                val cy = top + DY; val cr = circleR
                // compact halo: full strength at the circle's edge, smooth (smoothstep) falloff to nothing 6 dp beyond it
                ee.halo(c, cy, cr + GLOW, cr + GLOW, C.a(m.primary, if (dark) .36f else .22f), cr / (cr + GLOW))
                ee.circle(c, cy, cr, m.primary)
                ee.shade(circlePath(c, cy, cr), c, cy - cr, c, cy + cr, intArrayOf(C.a(wht, if (dark) .22f else .20f), C.a(wht, 0f)), floatArrayOf(0f, .6f))
                ee.strokeCircle(c, cy, cr - .5f, 1f, C.a(wht, if (dark) .30f else .28f))
                val rest = top + gH / 2
                for (i in 0 until n) { val k = near(i, 1.6f); iconK(ee, i, sx[i] + sw[i] / 2, rest + (cy - rest) * k, C.mix(m.onSurfaceVariant, m.onPrimary, k), k > .5f) }
            }
            else -> {   // warm frosted
                glassBody(ee, rrPath(L, top, gW, gH, gRad), true, top)
                pressLayer(ee, m)
                val ink = if (dark) M3.Min.WARM_INK_D else M3.Min.WARM_INK_L
                val bt = top + (gH - block()) / 2
                for (i in 0 until n) { val k = near(i); val cx = sx[i] + sw[i] / 2; val col = C.mix(ink, m.primary, k)
                    iconK(ee, i, cx, bt + ic / 2, col, k > .5f)
                    ee.textFit(items[i].second, cx, bt + ic + gapIL + lh() / 2, sw[i] - 6f, labelSp, col, 0, if (k > .5f) 3 else 0) }
            }
        } }
    }
    private fun slotAt(x: Float): Int { for (i in 0 until n) if (x >= sx[i] && x < sx[i] + sw[i]) return i
        if (n == 0) return -1
        // inside the bar but beside the slots (the floating / glass looks' end insets): the nearest end slot; on a flat bar only
        // within 16 dp of the row (on a wide window the empty bar beside the centred row selects nothing)
        val lim = if (st == 1 || st == 2) 16f else Float.MAX_VALUE
        return if (x >= sx[0] + sw[0] && x - (sx[0] + sw[0]) <= lim) 0 else if (x < sx[n - 1] && sx[n - 1] - x <= lim) n - 1 else -1 }
    private fun inBand(x: Float, y: Float): Boolean {
        // a little slack above (4 dp) and below (8 dp) the bar; on the glass looks never the node's own top / bottom edge rows,
        // which belong to the page running under them
        val up = if (seeThrough) minOf(4f, maxOf(0f, bandY - 1.5f)) else 4f; val dn = if (seeThrough) minOf(8f, maxOf(0f, h - bandY - bandH - 1.5f)) else 8f
        if (x >= bandX && x <= bandX + bandW && y >= bandY - up && y <= bandY + bandH + dn) return true
        if (!seeThrough) return false
        val c = cAt(pos)   // the raised hump / lifted circle of the active tab belongs to it
        return when (st) { 4 -> abs(x - c) <= gSw / 2 && y >= gTop - humpH && y <= bandY + bandH; 6 -> kotlin.math.hypot(x - c, y - (gTop + DY)) <= circleR + 4f; else -> false }
    }
    /** Glass looks: only the bar (and the active hump / circle) takes touches — the transparent band around it belongs to the page,
     *  which runs under these looks. The opaque looks keep the whole node as before. */
    override fun hit(px: Float, py: Float): Boolean = px >= 0 && py >= 0 && px <= w && py <= h && (!seeThrough || inBand(px, py))
    override fun onTouch(e: TouchEvent): Boolean = Rs.raw { touch0(e) }
    private fun touch0(e: TouchEvent): Boolean {
        if (!seeThrough && w > 0f) plainLayout()
        val inside = inBand(e.x, e.y)
        when (e.type) {
            Ev.DOWN -> { if (!inside) return false; pressIdx = slotAt(e.x) }
            Ev.MOVE -> if (pressIdx >= 0 && (!inside || slotAt(e.x) != pressIdx)) pressIdx = -1
            Ev.UP -> { val i = if (inside) slotAt(e.x) else -1; pressIdx = -1
                if (i >= 0) { if (i != selected) { selected = i; onSelect(i) }; Ui.haptic() } }
            else -> pressIdx = -1
        }
        Ui.frame(); return true
    }
}

// ---------------------------------------------------------------- list items

class ListItem(var title: String, var subtitle: String? = null, var icon: String? = null, var iconColor: Int = 0,
               var trailing: Node? = null, var value: String? = null, val chevron: Boolean = false, val onTap: (() -> Unit)? = null) : Node() {
    override val kids: List<Node> get() = trailing?.let { listOf(it) } ?: emptyList()
    init { subtitle = subtitle?.let { ir.nojum.calendar.gfx.data.Terms.plain(it) }; value = value?.let { ir.nojum.calendar.gfx.data.Terms.plain(it) } }
    private var down = false; private var rip = 0f; private var ripX = 0f; private var ripY = 0f
    // v8: title/subtitle wrap inside the space left of the icon and right of the switch/value/chevron (no overlap in RTL)
    private var tLines: List<String> = emptyList(); private var sLines: List<String> = emptyList()
    private fun wrap(t: String, size: Float, weight: Int, maxW: Float): List<String> {
        val g = Measure.g ?: return listOf(t)
        if (maxW <= 20f || g.textWidth(t, size, weight) <= maxW) return listOf(t)
        val out = ArrayList<String>(); var cur = ""
        for (wd in t.split(' ')) { val c = if (cur.isEmpty()) wd else "$cur $wd"
            if (g.textWidth(c, size, weight) <= maxW || cur.isEmpty()) cur = c else { out += cur; cur = wd } }
        if (cur.isNotEmpty()) out += cur; return out
    }
    private fun leftReserve(): Float {
        var lx = 6f; if (chevron) lx += 22f
        val g = Measure.g
        if (chevron) lx += 2f
        if (value != null) lx += (g?.textWidth(value!!, 13.5f, 3) ?: value!!.length * 7f) + 10f
        trailing?.let { lx = maxOf(lx, 4f + it.w + 10f) }
        return lx
    }
    override fun measure(width: Float): Float {
        w = width
        trailing?.measure(width)
        val tx = if (icon != null) w - iconW() else w - 4f
        val avail = tx - leftReserve()
        // responsive pass (owner: no top / bottom stacking where one row works): title and supporting text share one row when
        // both fit; otherwise they wrap as before
        val g = Measure.g; val sub = subtitle
        tagW = tag?.let { t -> g?.let { OccTag.w(it, t.first) + 8f } } ?: 0f
        one = sub != null && g != null && g.textWidth(title, 15f, 3) + tagW + 12f + g.textWidth(sub, 12.5f, 0) <= avail
        tLines = wrap(title, 15f, 3, avail - tagW); sLines = if (one) emptyList() else sub?.let { wrap(it, 12.5f, 0, avail) } ?: emptyList()
        val textH = tLines.size * tlh() + sLines.size * slh()
        h = maxOf(Rs.touch(Rs.sp(if (subtitle != null && !one) 64f else 54f)), textH + Rs.sp(18f))
        trailing?.let { it.x = 4f; it.y = (h - it.h) / 2 }
        return h
    }
    private var one = false
    /** Occasion category tag on the title's row ([OccTag]); null = none. */
    var tag: Pair<String, Double>? = null
    private var tagW = 0f
    private fun tlh() = maxOf(Theme.ts(15f) * 1.36f, if (tag != null) OccTag.h() + 2f else 0f)
    private fun slh() = Theme.ts(12.5f) * 1.38f
    private fun iconW() = 22f + Rs.icon(22f)
    private val ps = M3.Motion.fastSpatial(0f)
    /** Minimal list item: line icon in secondary ink (no container), title medium, supporting text in secondary ink, trailing value in
     *  the accent, chevron; pressed = a faint state layer. */
    private fun drawClean(g: G2) {
        val m = M3.c; ps.target = if (down) 1f else 0f; val k = ps.step().coerceIn(0f, 1f)
        if (abs(ps.vel) > .01f || abs(k - ps.target) > .003f) Ui.frame()
        if (k > .01f) g.exact { e -> e.rrect(-6f, 1f, w + 12f, h - 2f, M3.R.M, C.a(m.onSurface, .06f * k)) }
        var tx = w - 4f
        if (icon != null) {
            // an explicit icon colour carries meaning (a holiday, a warning) and is kept; otherwise secondary ink
            val ic = if (iconColor != 0) iconColor else m.onSurfaceVariant
            g.exact { e -> Icons.draw(e, icon!!, w - 5f - Rs.icon(22f) / 2, h / 2, Rs.icon(22f), ic, 1.8f) }
            tx = w - iconW()
        }
        val tl = if (tLines.isEmpty()) listOf(title) else tLines
        val sl = if (subtitle == null) emptyList() else if (sLines.isEmpty()) listOf(subtitle!!) else sLines
        val total = tl.size * tlh() + sl.size * slh()
        var y = h / 2 - total / 2 + tlh() / 2
        g.exact { e ->
            if (one) { e.text(title, tx, h / 2, 15f, m.onSurface, 1, 3); val tw = e.textWidth(title, 15f, 3)
                tag?.let { OccTag.draw(e, tx - tw - 8f, h / 2, it) }
                e.text(subtitle!!, tx - tw - tagW - 12f, h / 2 + 1f, 12.5f, m.onSurfaceVariant, 1, 0) }
            else { for ((li, l) in tl.withIndex()) { e.text(l, tx, y, 15f, m.onSurface, 1, 3)
                    if (li == 0) tag?.let { OccTag.draw(e, tx - e.textWidth(l, 15f, 3) - 8f, y, it) }; y += tlh() }
                y += (slh() - tlh()) / 2 - 1f
                for (l in sl) { e.text(l, tx, y, 12.5f, m.onSurfaceVariant, 1, 0); y += slh() } }
            var lx = 6f
            if (chevron) { Icons.draw(e, "chevron", lx + 9f, h / 2, 22f, m.onSurfaceVariant); lx += 24f }
            if (value != null) e.text(value!!, lx, h / 2, 13.5f, m.primary, -1, 3)
        }
        drawKids(g)
    }
    override fun draw(g: G2) = drawClean(g)
    override fun onTouch(e: TouchEvent): Boolean {
        if (onTap == null) return false
        when (e.type) { Ev.DOWN -> { down = true; rip = 0.01f; ripX = e.x; ripY = e.y }; Ev.UP -> { if (down && hit(e.x, e.y)) { Ui.haptic(); onTap.invoke() }; down = false }; Ev.CANCEL -> { down = false; rip = 0f }; else -> {} }
        Ui.frame(); return true
    }
}

/** List group (modern minimal): the optional title sits above as a section header; the rows share ONE soft tonal group (20 dp
 *  corners, no outline) with a thin inset divider between rows (no per-row containers, no cards in cards). */
class ListCard(val rows: List<Node>, title: String? = null) : GlassCard(Column(ArrayList<Node>().also { l ->
    if (title != null) l += SectionTitle(title); for (r in rows) l += SegRow(r)
}, gap = 0f), pad = 0f) {
    override fun draw(g: G2) {
        val c = content as Column; SegRow.layoutGroup(c)
        val rs = c.items.filterIsInstance<SegRow>().filter { it.visible }
        if (rs.isNotEmpty()) { val y0 = c.y + rs.first().y; val y1 = c.y + rs.last().y + rs.last().h
            g.exact { e -> e.rrect(0f, y0, w, y1 - y0, DS.R_CARD, Theme.CARD) } }
        drawKids(g)
    }
}

/** One row of a list group: its divider (not after the last row) is drawn by the row itself. */
class SegRow(val row: Node) : Node() {
    override val kids: List<Node> get() = listOf(row)
    var top = false; var bottom = false
    override fun measure(width: Float): Float { w = width; row.x = 12f; row.y = 4f; h = row.measure(width - 24f) + 8f; return h }
    override fun draw(g: G2) {
        if (!bottom) g.exact { e -> e.rect(16f, h - .25f, w - 32f, .5f, Theme.HAIRLINE) }   // modern minimal: a half-dp inset divider
        drawKids(g)
    }
    override fun onTouch(e: TouchEvent): Boolean = false
    companion object { fun layoutGroup(c: Column) { val rs = c.items.filterIsInstance<SegRow>(); rs.forEachIndexed { i, r -> r.top = i == 0; r.bottom = i == rs.size - 1 } } }
}

class Divider : Node() { override fun measure(width: Float): Float { w = width; h = 1f; return h }; override fun draw(g: G2) = g.exact { e -> e.rect(12f, 0f, w - 24f, 1f, M3.c.outlineVariant) }}

class SectionTitle(val t: String, val sub: String? = null) : Node() {
    // v12: measured — the title line and the (wrapping) subtitle lines are sized from the font scale, so long subtitles no
    // longer run off screen and nothing overlaps at 1.3×.
    private var tl: List<String> = emptyList(); private var sl: List<String> = emptyList()
    private fun inset() = 4f
    override fun measure(width: Float): Float {
        w = width; val g = Measure.g; val avail = width - inset() - 2f
        tl = if (g != null) g.wrap(t, avail, 16f, 3) else listOf(t)
        sl = if (sub == null) emptyList() else if (g != null) g.wrap(sub, avail, 12f, 0) else listOf(sub)
        h = 6f + tl.size * Theme.ts(16f) * 1.4f + (if (sl.isEmpty()) 4f else 2f + sl.size * Theme.ts(11.5f) * 1.5f + 4f); return h
    }
    override fun draw(g: G2) {
        val x = w - inset(); val tlh = Theme.ts(16f) * 1.4f; var y = 6f + tlh / 2
        // minimal section header: title in ink (medium weight), supporting text in caption ink
        val m = M3.c
        g.exact { e -> for (l in tl) { e.text(l, x, y, 16f, m.onSurface, 1, 3); y += tlh }
            val slh = Theme.ts(11.5f) * 1.5f; y += 2f - tlh / 2 + slh / 2
            for (l in sl) { e.text(l, x, y, 12f, Theme.TEXT3, 1, 0); y += slh } }
    }
}

// ---------------------------------------------------------------- wheel picker

/** iOS-style wheel picker with fling and snap; items rendered with perspective fade. */
class WheelPicker(val items: List<String>, var index: Int, val rowH: Float = 40f, val rows: Int = 5, val onChange: (Int) -> Unit) : Node() {
    private var off = index * rowH; private var vel = 0f; private var drag = false; private var lastY = 0f; private var lastT = 0L
    override fun measure(width: Float): Float { w = width; h = rowH * rows; return h }
    override fun draw(g: G2) {
        if (!drag) {
            if (abs(vel) > 30f) { off += vel * Ui.dt; vel *= Math.pow(0.02, Ui.dt.toDouble()).toFloat(); Ui.frame() }
            else { vel = 0f; val t = (off / rowH).roundToInt().coerceIn(0, items.size - 1) * rowH; off = approach(off, t, 18f) }
            off = off.coerceIn(-rowH, (items.size) * rowH)
            val ni = (off / rowH).roundToInt().coerceIn(0, items.size - 1); if (ni != index) { index = ni; Ui.haptic(); onChange(ni) }
        }
        val mid = h / 2
        g.exact { e -> e.rect(12f, mid - rowH / 2, w - 24f, 1f, M3.c.outlineVariant); e.rect(12f, mid + rowH / 2 - 1f, w - 24f, 1f, M3.c.outlineVariant) }   // minimal picker: the selected row between two hairlines
        g.save(); g.clipRect(0f, 0f, w, h)
        val first = ((off - mid) / rowH).toInt() - 1; val last = ((off + mid) / rowH).toInt() + 1
        for (i in max(0, first)..min(items.size - 1, last)) {
            val cy = mid + i * rowH - off; val d = ((cy - mid) / mid).coerceIn(-1f, 1f)
            val sc = 1f - .25f * abs(d); val al = (1f - abs(d) * .85f).coerceIn(0.1f, 1f)
            g.save(); g.translate(w / 2, cy); g.scale(1f, sc)
            val selRow = abs(cy - mid) < rowH / 2
            g.exact { e -> e.text(items[i], 0f, 0f, 17f, C.a(if (selRow) M3.c.onSurface else M3.c.onSurfaceVariant, al), 0, if (selRow) 3 else 0) }
            g.restore()
        }
        g.restore()
    }
    override fun onTouch(e: TouchEvent): Boolean {
        when (e.type) {
            Ev.DOWN -> { drag = true; lastY = e.y; lastT = e.time; vel = 0f }
            Ev.MOVE -> { val d = lastY - e.y; off += d; vel = 0.6f * vel + 0.4f * (d / max(1L, e.time - lastT) * 1000f); lastY = e.y; lastT = e.time }
            Ev.UP -> { drag = false; if (abs(vel) < 30f && e.time - lastT < 200) { val tap = ((e.y - h / 2) / rowH).roundToInt(); if (tap != 0) vel = 0f; off += tap * rowH } }
            Ev.CANCEL -> drag = false
        }
        if (Ui.now - lastT > 100 && e.type == Ev.UP) vel = 0f
        Ui.frame(); return true
    }
}

// ---------------------------------------------------------------- dialog

/** Modal dialog with scale/fade spring entrance. Shown by [UiOverlay].
 *  v13.1 M3: surfaceContainerHigh, 28 dp corners, headline-small title, actions at the end edge (RTL: left) — the first action a
 *  filled button, the others text buttons, sized to their labels (stacked full width when they do not fit). Bottom sheet: drag
 *  handle, drag-down to dismiss (follows the finger, springs back below the threshold). */
class Dialog(val title: String, val body: Node, val buttons: List<Pair<String, () -> Unit>>) : Node() {
    val appear = Spring(0f, 300f, 24f)
    var closing = false
    var onClosed: (() -> Unit)? = null
    private val col = Column(gap = 16f)
    private val btns = buttons.mapIndexed { i, (l, f) -> Button(l, filled = i == 0, fh = 40f) { f(); dismiss() }.also { b -> if (i > 0) b.style = 3 } }
    init { col.items += Label(title, M3.T.HEADLINE_S, Theme.TEXT, 3, 1, M3.T.LH_HEADLINE); col.items += body
        // v12.0.11: long button labels («خاموش کردن یادآور») were clipped in a 2-up row → stack them full-width
        col.items += Actions(btns)}
    /** M3 dialog action row: natural-width buttons packed at the end edge (left in RTL), 8 dp apart; stacked when too wide. */
    private class Actions(val bs: List<Button>) : Node() {
        override val kids: List<Node> get() = bs
        override fun measure(width: Float): Float {
            w = width; val g = Measure.g; val ws = bs.map { b -> g?.let { b.natural(it) } ?: 96f }
            if (ws.sum() + 8f * (bs.size - 1) <= width) { var x = 0f
                for ((i, b) in bs.withIndex().reversed()) { b.measure(ws[i]); b.x = x; b.y = 0f; x += ws[i] + 8f }; h = bs.maxOfOrNull { it.h } ?: 0f }
            else { var y = 0f; for (b in bs) { b.measure(width); b.x = 0f; b.y = y; y += b.h + 8f }; h = y - 8f }
            return h }
        override fun draw(g: G2) = drawKids(g)
    }
    override val kids: List<Node> get() = listOf(col)
    private var cw = 0f; private var ch = 0f
    /** v9: bottom sheet (full width, slides up from the bottom edge). */
    var sheet = false
    private var drag = 0f; private var dragging = false; private var dy0 = 0f; private val back = M3.Motion.spatial(0f)
    override fun measure(width: Float): Float { w = width; cw = if (sheet) min(width, if (Rs.expanded) 640f else width) else min(width - 40f, 360f); ch = col.measure(cw - (48f)) + (48f) + (if (sheet) 24f else 0f); col.x = (width - cw) / 2 + (24f); return h }
    fun dismiss() { closing = true; appear.target = 0f; Ui.frame() }
    override fun draw(g: G2) {
        appear.target = if (closing) 0f else 1f; val a = appear.step().coerceIn(0f, 1.1f)
        if (closing && a < 0.02f) { onClosed?.invoke(); return }
        if (!dragging && drag != 0f) { back.target = 0f; drag = back.step(); if (abs(drag) < .5f && abs(back.vel) < 1f) drag = 0f; Ui.frame() }
        val dimA = a.coerceIn(0f, 1f) * (if (sheet && drag > 0f) (1f - drag / maxOf(1f, ch)).coerceIn(0f, 1f) else 1f)
        g.exact { e -> e.rect(0f, 0f, w, h, C.a(0x52000000, dimA)) }
        if (sheet) {
            val top = h - ch * a.coerceIn(0f, 1.05f) + drag.coerceAtLeast(0f); col.y = top + 26f
            GlassCard.clean(g, (w - cw) / 2, top, cw, ch + 40f, M3.R.XL, M3.c.surfaceContainerLow)
            g.exact { e -> e.rrect(w / 2 - 16f, top + 10f, 32f, 4f, 2f, C.a(M3.c.onSurfaceVariant, .4f)) }
            drawKids(g); return
        }
        val top = (h - ch) / 2; col.y = top + (24f)
        g.save(); g.alphaLayer(a.coerceIn(0f, 1f)); val s = .9f + .1f * a; g.translate(w / 2, h / 2); g.scale(s, s); g.translate(-w / 2, -h / 2)
        val x = (w - cw) / 2
        GlassCard.elevated(g, x, top, cw, ch, M3.R.XL, M3.c.surfaceContainerHigh)
        drawKids(g); g.restore()
    }
    override fun intercept(e: TouchEvent): Boolean {
        // sheet: a vertical drag that starts on the handle band, or anywhere while the content does not take it, moves the sheet
        // review 2-H1: the router calls intercept for MOVE only — the start point is recorded in preDown; only a mostly
        // vertical downward drag that STARTED on the handle band (top 48 dp of the sheet) takes the gesture from a row.
        if (!sheet || e.type != Ev.MOVE || dragging) return false
        val top = h - ch; val dy = e.y - dy0; val dx = e.x - dx0
        if (dy > 10f && abs(dy) > abs(dx) && dy0 >= top && dy0 < top + 48f) { dragging = true; return true }
        return false
    }
    private var dx0 = 0f
    override fun preDown(e: TouchEvent) { dx0 = e.x; dy0 = e.y; dragging = false }
    override fun onTouch(e: TouchEvent): Boolean {
        if (sheet && (dragging || (e.type == Ev.DOWN && e.y >= h - ch && e.y < h - ch + 48f))) {
            when (e.type) {
                Ev.DOWN -> { dy0 = e.y; dragging = true }
                Ev.MOVE -> { drag = (e.y - dy0).coerceAtLeast(0f); Ui.frame() }
                Ev.UP, Ev.CANCEL -> { dragging = false; if (drag > ch * .3f) { Ui.haptic(); dismiss() } else { back.snap(drag); back.target = 0f }; Ui.frame() }
            }
            return true
        }
        if (e.type == Ev.UP && (if (sheet) e.y < h - ch else (e.y < (h - ch) / 2 || e.y > (h + ch) / 2))) dismiss(); return true }
}

/** Empty state (minimal): a short centred caption — the old illustration ([art] is kept as a parameter for the call sites) was
 *  removed with the decorative vector art. */
class EmptyArt(@Suppress("UNUSED_PARAMETER") art: String, val text: String) : Node() {
    private var lines: List<String> = emptyList()
    override fun measure(width: Float): Float { w = width; lines = Measure.g?.wrap(text, width - 32f, 14f, 0) ?: listOf(text)
        h = 24f + lines.size * Theme.ts(14f) * 1.5f + 16f; return h }
    override fun draw(g: G2) {
        var y = 24f + Theme.ts(14f) * .75f; for (l in lines) { g.text(l, w / 2, y, 14f, Theme.TEXT3, 0, 0); y += Theme.ts(14f) * 1.5f }
    }
}
