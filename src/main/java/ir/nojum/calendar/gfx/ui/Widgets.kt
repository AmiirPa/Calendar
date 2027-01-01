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
    /** v13.1 staggered entry (M3E): when set, the first visible children fade in one after another.
     *  v13.1.5 (page-open jump): entry is OPACITY ONLY. The old 22 dp rise moved every card (and the page title, which had already
     *  been on screen with the skeleton) after it appeared — the small jump on every page open. [enterSkip] leading children (the
     *  page header that the skeleton frame already showed) are drawn as they are, with no re-fade. */
    var enterAt = 0L
    var enterSkip = 0
    override fun measure(width: Float): Float {
        w = width; var cy = padTop
        for (k in items) { if (!k.visible) continue; k.x = pad; k.y = cy; cy += k.measure(width - pad * 2) + gap }
        h = cy - (if (items.any { it.visible }) gap else 0f) + padBottom; return h
    }
    override fun draw(g: G2) {
        val el = Ui.now - enterAt
        if (enterAt == 0L || el > 900L || !Motion.on("enter")) { enterAt = 0L; drawKids(g); return }
        Ui.frame(); var i = 0; var seen = 0
        for (k in items) {
            if (!k.visible) continue
            if (seen++ < enterSkip) { g.save(); g.translate(k.x, k.y); g.setFit(-6f, k.w + 6f); k.draw(g); g.restore(); continue }
            if (!g.visible(k.x - 24f, k.y - 24f, k.w + 48f, k.h + 48f)) { i++; continue }
            val t = ((el - i * M3.Motion.STAGGER_MS) / 220f).coerceIn(0f, 1f); val e = 1f - (1f - t) * (1f - t) * (1f - t); i++
            if (e <= 0f) continue
            g.save(); g.translate(k.x, k.y); if (e < 1f) g.alphaLayer(e); g.setFit(-6f, k.w + 6f); k.draw(g); g.restore()
        }
    }
}

/** M3E loading skeleton: content-shaped placeholder cards with a soft travelling shimmer (frames only while visible). */
class Skeleton(val blocks: FloatArray = floatArrayOf(150f, 96f, 220f, 96f)) : Node() {
    override fun semantics(o: SemOut): Boolean { o.text(Sem.LOADING); return true }
    override fun measure(width: Float): Float { w = width; h = blocks.sum() + 14f * (blocks.size - 1); return h }
    override fun draw(g: G2) {
        val m = M3.c; val ph = .5f; var y = 0f   // 13.2.1: static placeholder (no shimmer animation)
        g.exact { e -> for ((i, bh) in blocks.withIndex()) {
            e.rrect(0f, y, w, bh, M3.R.XL, m.surfaceContainerLow)
            e.rrect(w - 20f - w * .45f, y + 22f, w * .45f, 16f, 8f, m.surfaceContainerHigh)
            if (bh > 90f) e.rrect(w - 20f - w * .7f, y + 50f, w * .7f, 12f, 6f, m.surfaceContainerHigh)
            if (bh > 150f) e.rrect(20f, y + 80f, w - 40f, bh - 104f, M3.R.L, m.surfaceContainerHigh)
            val sx = w * (1.4f * (1f - ph) - .2f)   // RTL shimmer: right → left
            e.save(); e.clipRRect(0f, y, w, bh, M3.R.XL)
            e.gradRRect(sx - 80f, y, 160f, bh, 0f, sx - 80f, 0f, sx + 80f, 0f, intArrayOf(C.a(m.onSurface, 0f), C.a(m.onSurface, .05f), C.a(m.onSurface, 0f)))
            e.restore(); y += bh + 14f } }
    }
}

/** Horizontal row laid out right-to-left (RTL). weights: share of width; spacing [gap]. */
open class Row(val items: List<Node>, val weights: FloatArray? = null, val gap: Float = 10f, val rtl: Boolean = true) : Node() {
    override val kids: List<Node> get() = items
    override fun measure(width: Float): Float {
        w = width
        val ws = weights ?: FloatArray(items.size) { 1f }; val tot = ws.sum()
        val avail = width - gap * (items.size - 1)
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
    /** review H2: page code can describe the tappable parts of a painter that handles taps by position ([onTapAt]). */
    var semItems: ((SemOut) -> Unit)? = null
    override fun semantics(o: SemOut): Boolean {
        semItems?.let { it(o); return true }
        val label = a11yLabel ?: TextRecorder.record(this)
        if (onTap != null) o.button(label) else o.text(label)
        return true
    }
    override fun measure(width: Float): Float { w = width; h = fixedH; return h }
    override fun draw(g: G2) { pressed = approach(pressed, if (down) 1f else 0f, 18f); g.setFit(-6f, w + 6f)
        // v13.1.6 press feedback 0.97 for tappable custom tiles (h ≤ 400 dp: not for full-width canvases such as maps)
        val ps = if (pressed > .001f && onTap != null && h <= 400f && Motion.effective() != Motion.OFF) 1f - .03f * pressed else 1f
        g.save(); if (ps != 1f) { g.translate(w / 2, h / 2); g.scale(ps, ps); g.translate(-w / 2, -h / 2) }
        try { if (failed == 0 || Ui.now - failedAt > 5_000L) { painter(g, w, h); failed = 0 } else PaintError.draw(g, w, h) }
        catch (t: Throwable) { failed++; failedAt = Ui.now; PaintError.report(t); PaintError.draw(g, w, h) }
        finally { g.restore(); g.setFit(Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY) } }
    /** review L7: a painter that threw shows an error state (retried every 5 s), not a blank card. */
    private var failed = 0; private var failedAt = 0L
    override fun onTouch(e: TouchEvent): Boolean {
        if (onTap == null && onTapAt == null) return false
        when (e.type) { Ev.DOWN -> down = true; Ev.UP -> { if (down && hit(e.x, e.y)) { Ui.haptic(); onTap?.invoke(); onTapAt?.invoke(e.x, e.y) }; down = false }; Ev.CANCEL -> down = false; else -> {} }
        Ui.frame(); return true
    }
}

class Spacer(val sh: Float) : Node() { override fun measure(width: Float): Float { w = width; h = sh; return h }; override fun draw(g: G2) {}; override fun semantics(o: SemOut) = true; override fun semText(): String? = "" }

/** Wrapped text block (RTL by default). */
class Label(var text: String, var size: Float = 14f, var color: Int = Theme.TEXT, var weight: Int = 0, var align: Int = 1, var lh: Float = 1.65f) : Node() {
    override fun semText(): String = text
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

/** review L7: painter failures are counted (diagnostics page) and drawn as a quiet error state instead of an empty card. */
object PaintError {
    @JvmStatic @Volatile var count = 0; private set
    @JvmStatic @Volatile var last = ""; private set
    const val TEXT = "این بخش نمایش داده نشد"
    fun report(t: Throwable) { count++; last = (t.javaClass.simpleName + ": " + (t.message ?: "")).take(160); try { Ui.onPaintError?.invoke(t) } catch (_: Throwable) {} }
    fun draw(g: G2, w: Float, h: Float) { if (w < 40f || h < 20f) return
        try { g.exact { e -> e.rrect(0f, 0f, w, h, minOf(16f, h / 2), C.a(Theme.TEXT, .05f)); Icons.draw(e, "close", w - 22f, h / 2, 16f, Theme.TEXT3)
            e.textFit(TEXT, w - 38f, h / 2, w - 48f, 12.5f, Theme.TEXT3, 1, 0) } } catch (_: Throwable) {} }
}

/** A G2 used for text measurement during layout (set by the host before measuring). */
object Measure { var g: G2? = null }

// ---------------------------------------------------------------- scroll

/**
 * Vertical scroll container: velocity from a 100 ms least-squares window, exponential fling decay (iOS-like),
 * Android-12-style stretch overscroll that springs back (the "jelly" edge), a gentle velocity squash while flinging,
 * and a fading scrollbar. Only children intersecting the viewport are drawn (see Node.drawKids + G2.visible).
 */
class ScrollView(val content: Node, var viewportH: Float = 0f, var topInset: Float = 0f, var bottomInset: Float = 0f, var clipBottom: Float = 0f) : Node() {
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
    /** review H2 (accessibility scroll): true when the content can move in [dir] (+1 down the page, -1 up). */
    fun canScroll(dir: Int): Boolean = if (dir > 0) pos < maxPos - .5f else pos > .5f
    /** Scrolls by [d] dp at once (accessibility page scroll); false when already at that edge. */
    fun scrollBy(d: Float): Boolean { val np = (pos + d).coerceIn(0f, maxPos); if (np == pos) return false; pos = np; vel = 0f; flingT = 0f; Ui.frame(); return true }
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
    /** review H2: a tappable card is ONE control labelled with everything it shows; a plain card lets its content speak. */
    override fun semantics(o: SemOut): Boolean {
        if (onTap == null) return a11yLabel?.let { o.text(it); true } ?: false
        o.button(a11yLabel ?: content?.let { Sem.textOf(it) } ?: ""); return true
    }
    override fun measure(width: Float): Float {
        w = width
        if (content != null) { content.x = pad; content.y = pad; h = content.measure(width - pad * 2) + pad * 2 }
        mver++; staticFrames = 0
        return h
    }
    override fun draw(g: G2) {
        press = approach(press, if (down) 1f else 0f, 20f)
        g.save()
        if (Theme.clean) {   // v13 M3E: pressed card morphs to a smaller corner and gets an onSurface state layer (no scale, no shadow)
            val r = minOf(radius, 24f) * (1f - .3f * press)   // v13.1: 24 dp cards (16 dp for small tiles via [radius]); no multiplier
            // v13.1.6 press feedback 0.97 (only a tappable card; none with reduce motion / saver / motion off)
            if (press > .001f && onTap != null && Motion.effective() != Motion.OFF) { val s = 1f - .03f * press; g.translate(w / 2, h / 2); g.scale(s, s); g.translate(-w / 2, -h / 2) }
            clean(g, 0f, 0f, w, h, r)
            if (press > .01f) g.exact { e -> e.rrect(0f, 0f, w, h, r, C.a(Theme.TEXT, .10f * press)) }
            drawContent(g); g.restore(); return
        }
        if (press > 0f) { val s = 1f - 0.02f * press; g.translate(w / 2, h / 2); g.scale(s, s); g.translate(-w / 2, -h / 2) }
        glass(g, 0f, 0f, w, h, radius * Theme.radiusK, glow)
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
        /** v9 clean card: white (light) or ink (dark) rounded card with a soft shadow and a hairline. */
        /** v13 M3 filled card: a tonal surface (tile role) on the backdrop — no shadow and no outline (tonal elevation only). */
        fun clean(g: G2, x: Float, y: Float, w: Float, h: Float, r: Float, fill: Int = Theme.CARD) {
            g.exact { e -> e.rrect(x, y, w, h, r, fill) }
        }
        /** Elevated surface (floating toolbar, snackbar, FAB): fill + a soft level-2 shadow (skipped in lite mode). */
        fun elevated(g: G2, x: Float, y: Float, w: Float, h: Float, r: Float, fill: Int) {
            g.exact { e -> if (!Ui.lite) e.shadowRRect(x, y, w, h, r, 16f, if (Theme.isLight) 0x26202840 else 0x8C000000.toInt(), 4f); e.rrect(x, y, w, h, r, fill) }
        }
        /** Liquid-glass strength (0..2) and frost (0..1), from Appearance settings. */
        @Volatile @JvmStatic var strength = 1f
        @Volatile @JvmStatic var frost = .2f
        fun glass(g: G2, x: Float, y: Float, w: Float, h: Float, r: Float, glow: Int = 0) {
            if (Theme.clean) { clean(g, x, y, w, h, r); return }
            // v12.0.11 perf (bugs 9/10): the Classic Astro card (blurred shadow, 3–4 gradients, ornament paths) was re-drawn live on every
            // frame of every scroll; it is now one cached bitmap per size/palette (content stays in the card's own layer cache).
            if (Theme.kvOrnate && !Ui.inCache && w > 8f && h > 8f && w * h < 900_000f) {
                val pad = 30f
                val key = "og|${w.toInt()}x${h.toInt()}|${r.toInt()}|$glow|${Theme.isLight}|${Ui.lite}|${Theme.paletteKey}|${Theme.accent}|$strength|$frost|${Theme.cardFill}"
                Ui.inCache = true
                try { g.cached(key, x - pad, y - pad, w + 2 * pad, h + 2 * pad) { c -> glassLive(c, pad, pad, w, h, r, glow) } } finally { Ui.inCache = false }
                return
            }
            glassLive(g, x, y, w, h, r, glow)
        }
        private fun glassLive(g: G2, x: Float, y: Float, w: Float, h: Float, r: Float, glow: Int) {
            if (Theme.kvOrnate && Theme.isLight) { AstralArt.lightCard(g, x, y, w, h, r); if (!Ui.lite) AstralArt.ornament(g, x, y, w, h, r); return }   // v12.0.6 item 10
            if (Ui.lite) { g.rrect(x, y, w, h, r, 0xD0141226.toInt()); g.strokeRRect(x + .5f, y + .5f, w - 1f, h - 1f, r, 1f, if (glow != 0) C.a(glow, .45f) else 0x26FFFFFF); return }
            if (glow != 0) g.shadowRRect(x, y, w, h, r, 26f, C.a(glow, 0.35f))
            if (frost > 0.01f) g.rrect(x, y, w, h, r, C.a(0xFF15122A.toInt(), .55f * frost))
            if (Theme.cardFill > 0.01f) g.rrect(x, y, w, h, r, C.a(0xFF0A0816.toInt(), Theme.cardFill.coerceIn(0f, 1f)))
            g.gradRRect(x, y, w, h, r, x, y, x + w * 0.4f, y + h, intArrayOf(0x2A1C1A33, 0x1A0E0C1C, 0x22100E1E))
            g.gradRRect(x, y, w, h, r, x, y, x, y + h, intArrayOf(C.a(Theme.GLASS_TOP, strength.coerceIn(0f, 2f)), Theme.GLASS_BOTTOM, 0x05FFFFFF))
            if (strength > 1.05f) { val k = (strength - 1f).coerceIn(0f, 1f); g.gradRRect(x + 2f, y + 2f, w - 4f, h * .42f, r - 2f, x, y, x, y + h * .42f, intArrayOf(C.a(-1, .10f * k), 0x00FFFFFF)); g.radial(x + w * .82f, y, w * .5f, intArrayOf(C.a(Theme.accent, .10f * k), C.a(Theme.accent, 0f))) }
            g.gradStrokeRRect(x + .5f, y + .5f, w - 1f, h - 1f, r, 1.1f, x, y, x + w, y + h,
                intArrayOf(0x55FFFFFF, 0x14FFFFFF, C.a(if (glow != 0) glow else Theme.accent, 0.35f)))
            if (Theme.kvOrnate) AstralArt.ornament(g, x, y, w, h, r)   // v12.0.6 item 10: gold ornamental border
        }
    }
}

// ---------------------------------------------------------------- buttons, chips

class Button(var label: String, var icon: String? = null, var filled: Boolean = true, val fh: Float = 48f, val onTap: () -> Unit) : Node() {
    private var down = false; private var p = 0f
    /** v13.1 M3E button style: -1 = from [filled] (filled / tonal), 0 filled, 1 tonal, 2 outlined, 3 text, 4 elevated. */
    var style = -1
    var enabled = true
    override fun semantics(o: SemOut): Boolean { o.button(a11yLabel ?: label, enabled = enabled); return true }
    override fun semText(): String = label
    /** Natural width (label + icon + padding) — dialog action rows size buttons to their label. */
    fun natural(g: G2): Float = g.textWidth(label, M3.T.LABEL_L, 3) + (if (icon != null) 28f else 0f) + 48f
    private val ps = M3.Motion.fastSpatial(0f)
    override fun measure(width: Float): Float { w = width; h = fh; return h }
    override fun draw(g: G2) {
        p = approach(p, if (down) 1f else 0f, 22f)
        val a = Theme.accent; val r = h / 2
        if (Theme.clean) {   // v13.1 M3E button: round (pill) shape that squashes to a 12 dp corner while pressed (expressive spring)
            val m = M3.c; ps.target = if (down) 1f else 0f; val k = ps.step(); if (abs(ps.vel) > .01f || abs(k - ps.target) > .002f) Ui.frame()
            val rr = (r + (minOf(12f, r) - r) * k).coerceIn(4f, r)
            val st = if (style >= 0) style else if (filled) 0 else 1
            var bg = when (st) { 0 -> m.primary; 1 -> m.secondaryContainer; 4 -> m.surfaceContainerLow; else -> 0 }
            var fg = when (st) { 0 -> m.onPrimary; 1 -> m.onSecondaryContainer; else -> m.primary }
            if (!enabled) { bg = if (bg != 0) C.a(m.onSurface, M3.State.DISABLED_CONTAINER) else 0; fg = C.a(m.onSurface, M3.State.DISABLED) }
            g.exact { e ->
                if (st == 4 && enabled) GlassCard.elevated(e, 0f, 0f, w, h, rr, bg) else if (bg != 0) e.rrect(0f, 0f, w, h, rr, bg)
                if (st == 2) e.strokeRRect(.5f, .5f, w - 1f, h - 1f, rr, 1f, if (enabled) m.outlineVariant else C.a(m.onSurface, .12f))
                if (k > .01f && enabled) e.rrect(0f, 0f, w, h, rr, C.a(fg, M3.State.PRESSED * k.coerceIn(0f, 1f)))
                val tw = e.textWidth(label, M3.T.LABEL_L, 3)
                if (icon != null) { val total = tw + 28f; Icons.draw(e, icon!!, w / 2 + total / 2 - 10f, h / 2, 20f, fg, 2f); e.textFit(label, w / 2 + total / 2 - 28f, h / 2, w - 52f, M3.T.LABEL_L, fg, 1, 3) }
                else e.textFit(label, w / 2, h / 2, w - 24f, M3.T.LABEL_L, fg, 0, 3) }
            return
        }
        g.save(); val s = 1f - .03f * p; g.translate(w / 2, h / 2); g.scale(s, s); g.translate(-w / 2, -h / 2)
        if (Theme.clean) {
            if (filled) { g.shadowRRect(0f, 0f, w, h, r, 14f, C.a(a, .28f), 4f); g.rrect(0f, 0f, w, h, r, C.mix(a, if (Theme.isLight) 0xFF000000.toInt() else -1, .12f * p)) }
            else { g.rrect(0f, 0f, w, h, r, C.a(a, .08f + .1f * p)); g.strokeRRect(.75f, .75f, w - 1.5f, h - 1.5f, r, 1.2f, C.a(a, .45f)) }
        } else if (filled) {
            g.shadowRRect(0f, 0f, w, h, r, 18f, C.a(a, .45f + .25f * p), 4f)
            g.gradRRect(0f, 0f, w, h, r, 0f, 0f, w, h, intArrayOf(C.mix(a, -1, .25f), a, C.mix(a, Theme.accent2, .45f)))
            g.gradRRect(1f, 1f, w - 2f, h * .5f, r, 0f, 0f, 0f, h * .5f, intArrayOf(0x40FFFFFF, 0x00FFFFFF))
        } else {
            g.rrect(0f, 0f, w, h, r, C.a(a, .10f + .12f * p)); g.strokeRRect(.75f, .75f, w - 1.5f, h - 1.5f, r, 1.5f, C.a(a, .7f))
        }
        val tc = if (filled) (if (Theme.clean) (Theme.ON_ACCENT) else Theme.ON_ACCENT) else a
        val tw = g.textWidth(label, 15f, 1)
        if (icon != null) { val total = tw + 30f; Icons.draw(g, icon!!, w / 2 + total / 2 - 11f, h / 2, 20f, tc); g.text(label, w / 2 + total / 2 - 28f, h / 2, 15f, tc, 1, 1) }
        else g.text(label, w / 2, h / 2, 15f, tc, 0, 1)
        g.restore()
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
    override fun semantics(o: SemOut): Boolean {
        for ((i, b) in boxes.withIndex()) { val t = items.getOrNull(i)?.first ?: continue
            if (onTap != null) o.button(t, b[0], b[1], b[2], b[3]) else o.text(t, b[0], b[1], b[2], b[3]) }
        return true }
    override fun semText(): String = items.joinToString(Sem.SEP) { it.first }
    private val lines = ArrayList<List<String>>()
    override fun measure(width: Float): Float {
        w = width; boxes.clear(); lines.clear()
        val g = Measure.g; var x = width; var y = 0f; var rowH = 0f
        val fs = if (Theme.clean) M3.T.LABEL_L else 12.5f; val fw = if (Theme.clean) 3 else 1
        val lh = Theme.ts(fs) * 1.45f; val one = maxOf(32f, lh + 12f)
        for ((t, _) in items) {
            val tw = g?.textWidth(t, fs, fw) ?: (t.length * 7f)
            val pad = if (Theme.clean) 34f else 26f
            val ls = if (tw + pad <= width || g == null) listOf(t) else g.wrap(t, width - pad - 4f, fs, fw)
            val cw = if (ls.size == 1) minOf(width, tw + pad) else width
            val ch = if (ls.size == 1) one else ls.size * lh + 12f
            if (x - cw < 0 && x < width) { x = width; y += rowH + 8f; rowH = 0f }
            boxes += floatArrayOf(x - cw, y, cw, ch); lines += ls; x -= cw + 8f; rowH = maxOf(rowH, ch)
        }
        h = if (items.isEmpty()) 0f else y + rowH; return h
    }
    override fun draw(g: G2) {
        val lh = Theme.ts(if (Theme.clean) M3.T.LABEL_L else 12.5f) * 1.45f
        for ((i, b) in boxes.withIndex()) {
            val c = items[i].second; val r = minOf(b[3] / 2, 16f)
            if (Theme.clean) { val rc = minOf(b[3] / 2, M3.R.S); val m = M3.c   // v13.1 M3 assist chip: 32 dp, 8 dp corner, outlineVariant border, tinted by its category
                g.exact { e -> e.rrect(b[0], b[1], b[2], b[3], rc, C.mix(m.surfaceContainerLow, c or 0xFF000000.toInt(), .08f)); e.strokeRRect(b[0] + .5f, b[1] + .5f, b[2] - 1, b[3] - 1, rc, 1f, m.outlineVariant) }
                val ls = lines.getOrElse(i) { listOf(items[i].first) }
                g.exact { e -> e.fillPath(Shapes.cached("cookie6", b[0] + b[2] - 13f, b[1] + (if (ls.size == 1) b[3] / 2 else 6f + lh / 2), 4.5f), c) }
                if (ls.size == 1) g.exact { e -> e.text(ls[0], b[0] + b[2] - 22f, b[1] + b[3] / 2, M3.T.LABEL_L, m.onSurfaceVariant, 1, 3) }
                else for ((k, l) in ls.withIndex()) g.exact { e -> e.text(l, b[0] + b[2] - 22f, b[1] + 6f + lh * (k + .5f), M3.T.LABEL_L, m.onSurfaceVariant, 1, 3) }
                continue }
            else { g.rrect(b[0], b[1], b[2], b[3], r, C.a(c, .14f)); g.strokeRRect(b[0] + .5f, b[1] + .5f, b[2] - 1, b[3] - 1, r, 1f, C.a(c, .5f)) }
            val ls = lines.getOrElse(i) { listOf(items[i].first) }
            g.circle(b[0] + b[2] - 11f, b[1] + (if (ls.size == 1) b[3] / 2 else 6f + lh / 2), 3f, c)
            if (ls.size == 1) g.text(ls[0], b[0] + b[2] - 18f, b[1] + b[3] / 2, 12.5f, Theme.TEXT, 1, 1)
            else for ((k, l) in ls.withIndex()) g.text(l, b[0] + b[2] - 18f, b[1] + 6f + lh * (k + .5f), 12.5f, Theme.TEXT, 1, 1)
        }
    }
    override fun onTouch(e: TouchEvent): Boolean {
        if (onTap == null) return false
        // review L2: a chip takes touches up to 8 dp around it (≥ 48 dp tall); the nearest chip wins where the margins meet
        if (e.type == Ev.UP) { var best = -1; var bd = Float.MAX_VALUE
            for ((i, b) in boxes.withIndex()) { if (e.x < b[0] - 4f || e.x > b[0] + b[2] + 4f || e.y < b[1] - 8f || e.y > b[1] + b[3] + 8f) continue
                val d = abs(e.x - (b[0] + b[2] / 2)) + abs(e.y - (b[1] + b[3] / 2)); if (d < bd) { bd = d; best = i } }
            if (best >= 0) { Ui.haptic(); onTap.invoke(best) } }
        return true
    }
}

// ---------------------------------------------------------------- switch & slider

class Switch(var on: Boolean, val onChange: (Boolean) -> Unit) : Node() {
    private val t = M3.Motion.fastSpatial(if (on) 1f else 0f)
    private val pr = M3.Motion.fastSpatial(0f); private var down = false
    // review L2: the touch target is 56×48 dp (the drawn switch stays 56×36, centred)
    override fun measure(width: Float): Float { w = 56f; h = 48f; return h }
    override fun semantics(o: SemOut): Boolean { o.button(a11yLabel ?: Sem.SWITCH_NAME, role = Sem.SWITCH, checked = if (on) 1 else 0); return true }
    override fun draw(g: G2) {
        g.save(); g.translate(0f, (h - 36f) / 2); try { drawSwitch(g) } finally { g.restore() } }
    private fun drawSwitch(g: G2) {
        val h = 36f
        // #102: the checked state is an accent-filled track + knob on the on-side, drawn with exact colours (Dark/LightAdapt used to remap
        // the pastel accent and the white knob, so ON looked like OFF) and never glow-dependent; Lite snaps instead of animating.
        t.target = if (on) 1f else 0f; val v = if (Ui.lite && !Theme.clean) { t.snap(t.target); t.target } else t.step()   // v13: M3 switches spring on interaction (settles → no frames)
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
    g.rrect(x0, y0, tw, th, th / 2, C.mix(m.surfaceContainerHighest, m.primary, v))
    if (v < .99f) g.strokeRRect(x0 + 1f, y0 + 1f, tw - 2f, th - 2f, th / 2 - 1f, 2f, C.a(m.outline, 1f - v))
    val cx = x0 + tw - th / 2 - (tw - th) * v; val cy = y0 + th / 2; val r = 12f + 2f * pk.coerceIn(0f, 1f)
    if (pk > .01f) g.circle(cx, cy, 20f, C.a(if (v > .5f) m.primary else m.onSurface, M3.State.PRESSED * pk.coerceIn(0f, 1f)))
    g.circle(cx, cy, r, C.mix(m.outline, if (pk > .5f && v > .5f) m.primaryContainer else m.onPrimary, v))
    val ic = if (v > .5f) C.a(m.onPrimaryContainer.let { if (pk > .5f) it else m.primary }, (v - .5f) * 2f) else C.a(m.surfaceContainerHighest, 1f - v * 2f)
    Icons.draw(g, if (v > .5f) "check" else "close", cx, cy, 16f, ic)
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
        if (Theme.clean) { m3(g, w, h, v); return@rawDraw }
        val on = onTrack(); val off = offTrack()
        g.rrect(0f, 0f, w, h, h / 2, C.mix(off, on, v))
        if (v < .5f) g.strokeRRect(.5f, .5f, w - 1f, h - 1f, h / 2, 1.2f, if (Theme.isLight) 0xFF8E8BA3.toInt() else 0xFF8A8AA0.toInt())
        val cx = (w - h / 2) + (h / 2 - (w - h / 2)) * v   // RTL: «on» knob on the left
        g.circle(cx, h / 2 + 1f, h / 2 - 3f, if (Theme.isLight) 0x22000000 else 0x55000000)
        val knobOff = if (Theme.isLight) 0xFF6E6B80.toInt() else 0xFFB8B6C8.toInt()
        g.circle(cx, h / 2, if (v > .5f) h / 2 - 4f else h / 2 - 6f, C.mix(knobOff, onInk(on), v))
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
    /** review H2: an adjustable element (TalkBack volume keys / swipe up-down): one step per action, delivered like a release. */
    override fun semantics(o: SemOut): Boolean {
        o.add((a11yLabel?.let { "$it${Sem.SEP}" } ?: "") + format(value), Sem.ADJUST, adjust = { d ->
            val st = if (step > 0f) step else (max - min) / 20f
            val nv = (value + d * st).coerceIn(min, max); if (nv != value) { value = nv; onChange(nv); Ui.frame() } })
        return true }
    /** Drag: continuous, unsnapped, local only (the page is NOT rebuilt mid-drag, so the gesture can't be lost). */
    private fun dragTo(f: Float) { val nv = (min + (max - min) * f).coerceIn(min, max); if ((nv == min || nv == max) && nv != value) Ui.haptic(); value = nv; pending = true }
    override fun draw(g: G2) {
        val a = Theme.accent; val ty = h / 2; val tw = w - pad * 2
        val f = if (drag && !visual.isNaN()) visual else frac()
        val tx = if (rtl) pad + tw * (1 - f) else pad + tw * f
        if (Theme.clean && !hue) { m3(g, ty, tw, tx); return }
        // ± buttons (RTL: plus on the left)
        for ((k, cx) in listOf(btn / 2, w - btn / 2).withIndex()) {
            g.circle(cx, ty, btn / 2, if (Theme.clean) Theme.CHIP else 0x1AFFFFFF)
            val plus = (k == 0) == rtl
            g.line(cx - 7f, ty, cx + 7f, ty, 2f, Theme.TEXT2); if (plus) g.line(cx, ty - 7f, cx, ty + 7f, 2f, Theme.TEXT2)
        }
        if (hue) {
            val cols = IntArray(7) { C.hsv((if (rtl) 6 - it else it) * 60f, .85f, 1f) }   // v13.1.7: every slider grows towards «+» on the left (RTL)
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
    override fun semantics(o: SemOut): Boolean { val tw = w / tabs.size
        for ((i, t) in tabs.withIndex()) o.button(t, w - (i + 1) * tw, 0f, tw, h, role = Sem.TAB, selected = i == selected); return true }
    private val ind = Spring(selected.toFloat(), 260f, 26f)
    override fun measure(width: Float): Float { w = width; h = 48f; return h }   // review L2: 48 dp touch target (was 42)
    override fun draw(g: G2) {
        val tw = w / tabs.size; ind.target = selected.toFloat(); val p = if (Ui.lite) { ind.snap(ind.target); ind.target } else ind.step()
        val ix = w - (p + 1) * tw
        // #101/#102: selected segment = filled accent pill with exact colours (no glow dependence, not remapped by Dark/LightAdapt);
        // label ink picked for ≥ 4.5:1 on the pill
        val pill = SwitchPaint.onTrack(); val ink = SwitchPaint.onInk(pill)
        if (Theme.clean) { SegPaint.draw(g, w, h, tabs, ind.step(), 13.5f); return }
        if (Theme.clean) g.rrect(0f, 0f, w, h, h / 2, Theme.CHIP) else { g.rrect(0f, 0f, w, h, h / 2, 0x14FFFFFF); g.strokeRRect(.5f, .5f, w - 1, h - 1, h / 2, 1f, Theme.HAIRLINE) }
        if (!Ui.lite) g.shadowRRect(ix + 3f, 3f, tw - 6f, h - 6f, (h - 6f) / 2, 8f, C.a(pill, .25f), 2f)
        SwitchPaint.rawDraw(g) { g.rrect(ix + 3f, 3f, tw - 6f, h - 6f, (h - 6f) / 2, pill) }
        for ((i, t) in tabs.withIndex()) { val cx = w - (i + .5f) * tw; val d = (1f - abs(p - i)).coerceIn(0f, 1f)
            if (d > .5f) SwitchPaint.rawDraw(g) { g.textFit(t, cx, h / 2, tw - 10f, 13.5f, ink, 0, 2) } else g.textFit(t, cx, h / 2, tw - 10f, 13.5f, Theme.TEXT2, 0, 1) }
    }
    override fun onTouch(e: TouchEvent): Boolean {
        if (e.type == Ev.UP) { val i = ((w - e.x) / (w / tabs.size)).toInt().coerceIn(0, tabs.size - 1); if (i != selected) { selected = i; Ui.haptic(); onSelect(i) } }
        Ui.frame(); return true
    }
}

/** Floating glass bottom navigation with sliding glow pill. */
class BottomNav(val items: List<Pair<String, String>>, var selected: Int = 0, val onSelect: (Int) -> Unit) : Node() {
    /** v9 clean floating pill: white (light) / ink (dark), active item in a tinted pill, vector icon + label. */
    /** v13 M3E floating toolbar: an elevated pill (surfaceContainer) holding the destinations; the active one sits in a
     *  springing secondaryContainer indicator pill (56×32) behind its icon, label below. Width follows the item count. */
    private fun pw() = minOf(w, 76f * items.size + 16f)
    override fun semantics(o: SemOut): Boolean {
        if (Theme.clean) { val pw = pw(); val px = (w - pw) / 2; val iw = (pw - 16f) / items.size
            for ((i, it) in items.withIndex()) o.button(it.second, px + pw - 8f - (i + 1) * iw, h - 68f, iw, 68f, role = Sem.TAB, selected = i == selected) }
        else { val iw = w / items.size; for ((i, it) in items.withIndex()) o.button(it.second, w - (i + 1) * iw, 0f, iw, h, role = Sem.TAB, selected = i == selected) }
        return true }
    private fun drawClean(g: G2) {
        val m = M3.c; val pw = pw(); val px = (w - pw) / 2; val ph = 68f; val py = h - ph
        GlassCard.elevated(g, px, py, pw, ph, ph / 2, if (Theme.isLight) m.surfaceContainerLowest else m.surfaceContainerHigh)
        val iw = (pw - 16f) / items.size; ind.target = selected.toFloat(); if (!Motion.on("nav")) ind.snap(ind.target); val p = ind.step()
        val cx = px + pw - 8f - (p + .5f) * iw
        val stretch = 1f + .35f * minOf(1f, abs(ind.vel) / 8f)   // the indicator stretches while it travels (expressive)
        val iwid = 56f * stretch
        g.exact { e -> e.rrect(cx - iwid / 2, py + 9f, iwid, 32f, 16f, m.secondaryContainer) }
        for ((i, it) in items.withIndex()) {
            val ic = px + pw - 8f - (i + .5f) * iw; val d = (1f - abs(p - i)).coerceIn(0f, 1f)
            val col = C.mix(m.onSurfaceVariant, m.onSecondaryContainer, d)
            val pop = if (d in .02f..0.98f && Motion.on("nav")) 1f + .14f * Motion.amp() * sin(PI.toFloat() * d) else 1f   // v13.1.2 icon morph: outline→fill with a small pop mid-way
            g.exact { e -> Icons.draw(e, it.first, ic, py + 25f, 24f * pop, col, 2f + .3f * d, d > .5f)   // M3: FILL 1 for the active destination
                e.textFit(it.second, ic, py + ph - 14f, iw - 4f, M3.T.LABEL_M, if (d > .5f) m.onSurface else m.onSurfaceVariant, 0, if (d > .5f) 2 else 1) }
        }
    }
    private val ind = M3.Motion.spatial(selected.toFloat())
    private val bump = FloatArray(items.size)
    override fun measure(width: Float): Float { w = width; h = 72f; return h }
    override fun draw(g: G2) {
        if (Theme.clean) { drawClean(g); return }
        g.shadowRRect(0f, 0f, w, h, 30f, 30f, 0xCC000000.toInt(), 6f)
        g.rrect(0f, 0f, w, h, 30f, 0xE60B0914.toInt())
        GlassCard.glass(g, 0f, 0f, w, h, 30f)
        val iw = w / items.size; ind.target = selected.toFloat(); val p = ind.step()
        val cx = w - (p + .5f) * iw
        g.radial(cx, h / 2 - 6f, 46f, intArrayOf(C.a(Theme.accent, .30f), C.a(Theme.accent, 0f)))
        g.rrect(cx - 18f, 4f, 36f, 3f, 1.5f, Theme.accent)
        g.shadowRRect(cx - 18f, 4f, 36f, 3f, 1.5f, 10f, C.a(Theme.accent, .9f))
        for ((i, it) in items.withIndex()) {
            val ic = w - (i + .5f) * iw; val d = (1f - abs(p - i)).coerceIn(0f, 1f)
            bump[i] = approach(bump[i], 0f, 10f)
            val col = C.mix(Theme.TEXT3, Theme.accent, d)
            val s = 24f * (1f + .12f * d + .25f * bump[i])
            Icons.draw(g, it.first, ic, h / 2 - 9f - 2f * d, s, col, 2.1f)
            g.text(it.second, ic, h - 15f, 11f, C.mix(Theme.TEXT3, Theme.TEXT, d), 0, if (d > .5f) 1 else 0)
        }
    }
    override fun onTouch(e: TouchEvent): Boolean {
        if (Theme.clean) { val pw = pw(); val px = (w - pw) / 2
            if (e.x < px || e.x > px + pw) return false
            if (e.type == Ev.UP) { val i = ((px + pw - 8f - e.x) / ((pw - 16f) / items.size)).toInt().coerceIn(0, items.size - 1); if (i != selected) { selected = i; onSelect(i) }; Ui.haptic() }
            Ui.frame(); return true }
        if (e.type == Ev.UP) { val i = ((w - e.x) / (w / items.size)).toInt().coerceIn(0, items.size - 1); bump[i] = 1f; if (i != selected) { selected = i; onSelect(i) }; Ui.haptic() }
        Ui.frame(); return true
    }
}

// ---------------------------------------------------------------- list items

class ListItem(var title: String, var subtitle: String? = null, var icon: String? = null, var iconColor: Int = 0,
               var trailing: Node? = null, var value: String? = null, val chevron: Boolean = false, val onTap: (() -> Unit)? = null) : Node() {
    override val kids: List<Node> get() = trailing?.let { listOf(it) } ?: emptyList()
    init { subtitle = subtitle?.let { UiText.isolateLatin(UiText.fixDots(ir.nojum.calendar.gfx.data.Terms.plain(it))) }; value = value?.let { ir.nojum.calendar.gfx.data.Terms.plain(it) }; title = UiText.isolateLatin(title) }
    /** 13.2.3: list rows may cap their title / supporting text (whole words + «…»); 0 = no cap. */
    var maxTitleLines = 0; var maxSubLines = 0
    private fun cap(ls: List<String>, n: Int, size: Float, weight: Int, maxW: Float): List<String> {
        if (n <= 0 || ls.size <= n) return ls
        val g = Measure.g ?: return ls.take(n)
        var last = ls.subList(n - 1, ls.size).joinToString(" ")
        while (last.contains(' ') && g.textWidth("$last…", size, weight) > maxW) last = last.substringBeforeLast(' ')
        return ls.take(n - 1) + "$last…" }
    override fun semText(): String = listOfNotNull(title, subtitle, value).joinToString(Sem.SEP)
    /** review H2: one element per row — title, subtitle and value; a trailing switch makes the row a switch (a click toggles it). */
    override fun semantics(o: SemOut): Boolean {
        val label = a11yLabel ?: semText(); val t = trailing
        if (t is Switch) { o.button(label, role = Sem.SWITCH, checked = if (t.on) 1 else 0, tapX = t.x + t.w / 2, tapY = t.y + t.h / 2); return true }
        if (onTap != null) o.button(label) else o.text(label)
        return t == null || t is Label
    }
    private var down = false; private var rip = 0f; private var ripX = 0f; private var ripY = 0f
    // v8: title/subtitle wrap inside the space left of the icon and right of the switch/value/chevron (no overlap in RTL)
    private var tLines: List<String> = emptyList(); private var sLines: List<String> = emptyList()
    private fun wrap(t: String, size: Float, weight: Int, maxW: Float): List<String> {
        val g = Measure.g ?: return listOf(t)
        if (maxW <= 20f || g.textWidth(t, size, weight) <= maxW) return listOf(t)
        // v13.1.7: list titles/subtitles use the shared no-split wrap (dates, times, number+unit stay together; balanced, no orphan)
        return t.split('\n').flatMap { NoBreak.wrapUnits(NoBreak.protect(it).split(' '), maxW) { x -> g.textWidth(x, size, weight) } }
    }
    private fun leftReserve(): Float {
        var lx = 6f; if (chevron) lx += 22f
        val g = Measure.g
        if (chevron && Theme.clean) lx += 2f
        if (value != null) lx += (g?.textWidth(value!!, 13.5f, if (Theme.clean) 3 else 0) ?: value!!.length * 7f) + 10f
        trailing?.let { lx = maxOf(lx, 4f + it.w + 10f) }
        return lx
    }
    override fun measure(width: Float): Float {
        w = width
        trailing?.measure(width)
        val tx = if (icon != null) w - 58f else w - 4f
        val avail = tx - leftReserve()
        tLines = cap(wrap(title, 15f, if (Theme.clean) 3 else 1, avail), maxTitleLines, 15f, if (Theme.clean) 3 else 1, avail)
        sLines = subtitle?.let { cap(wrap(it, if (Theme.clean) 12.5f else 12f, 0, avail), maxSubLines, if (Theme.clean) 12.5f else 12f, 0, avail) } ?: emptyList()
        val textH = tLines.size * lhT() + sLines.size * lhS()
        h = maxOf(if (subtitle != null) 64f else 54f, textH + 18f)
        trailing?.let { it.x = 4f; it.y = (h - it.h) / 2 }
        return h
    }
    // review M2: line heights follow the effective text scale (in-app × phone font size) — rows grow instead of overlapping
    private fun lhT() = maxOf(20f, Theme.ts(15f) * 1.33f)
    private fun lhS() = maxOf(17f, Theme.ts(12.5f) * 1.36f)
    private val ps = M3.Motion.fastSpatial(0f)
    /** v13.1 M3E list item: 40 dp leading icon in a tonal shaped container that morphs (square → cookie) while pressed, title in
     *  title-medium (medium weight) onSurface, supporting text body-medium onSurfaceVariant, trailing value in primary, Material
     *  chevron; pressed = 10 % onSurface state layer on a 12 dp rounded row. */
    private fun drawClean(g: G2) {
        val m = M3.c; ps.target = if (down) 1f else 0f; val k = ps.step().coerceIn(0f, 1.1f)
        if (abs(ps.vel) > .01f || abs(k - ps.target) > .003f) Ui.frame()
        if (k > .01f) g.exact { e -> e.rrect(-6f, 1f, w + 12f, h - 2f, M3.R.M, C.a(m.onSurface, M3.State.PRESSED * k.coerceIn(0f, 1f))) }
        var tx = w - 4f
        if (icon != null) {
            val fill = if (iconColor != 0) C.mix(m.surfaceContainerHigh, iconColor or 0xFF000000.toInt(), if (Theme.isLight) .16f else .22f) else m.secondaryContainer
            val ic = if (iconColor != 0) iconColor else m.onSecondaryContainer
            g.exact { e -> e.fillPath(if (k < .01f) Shapes.cached("square", w - 24f, h / 2, 21f) else Shapes.morph("square", "cookie9", k, w - 24f, h / 2, 21f), fill); Icons.draw(e, icon!!, w - 24f, h / 2, 22f, ic, 1.9f, k > .5f) }
            tx = w - 58f
        }
        val tl = if (tLines.isEmpty()) listOf(title) else tLines
        val sl = if (subtitle == null) emptyList() else if (sLines.isEmpty()) listOf(subtitle!!) else sLines
        val lt = lhT(); val lsub = lhS(); val total = tl.size * lt + sl.size * lsub
        var y = h / 2 - total / 2 + lt / 2
        g.exact { e ->
            for (l in tl) { e.text(l, tx, y, 15f, m.onSurface, 1, 3); y += lt }
            y += (lsub - lt) / 2
            for (l in sl) { e.text(l, tx, y, 12.5f, m.onSurfaceVariant, 1, 0); y += lsub }
            var lx = 6f
            if (chevron) { Icons.draw(e, "chevron", lx + 9f, h / 2, 22f, m.onSurfaceVariant); lx += 24f }
            if (value != null) e.text(value!!, lx, h / 2, 13.5f, m.primary, -1, 3)
        }
        drawKids(g)
    }
    override fun draw(g: G2) {
        if (Theme.clean) { drawClean(g); return }
        if (rip > 0f) { rip = approach(rip, if (down) 0.6f else 1.2f, 6f); g.save(); g.clipRRect(0f, 0f, w, h, 14f); g.circle(ripX, ripY, w * rip, C.a(Theme.accent, .10f * (1.2f - rip).coerceIn(0f, 1f) * 2)); g.restore(); if (rip >= 1.19f) rip = 0f }
        var tx = w - 4f
        if (icon != null) {
            val c = if (iconColor != 0) iconColor else Theme.accent
            run { g.rrect(w - 44f, h / 2 - 20f, 40f, 40f, 13f, C.a(c, .14f)); Icons.draw(g, icon!!, w - 24f, h / 2, 22f, c, 1.9f) }
            tx = w - 58f
        }
        val tl = if (tLines.isEmpty()) listOf(title) else tLines
        val sl = if (subtitle == null) emptyList() else if (sLines.isEmpty()) listOf(subtitle!!) else sLines
        val lt = lhT(); val lsub = lhS(); val total = tl.size * lt + sl.size * lsub
        var y = h / 2 - total / 2 + lt / 2
        for (l in tl) { g.text(l, tx, y, 15f, Theme.TEXT, 1, 1); y += lt }
        y += (lsub - lt) / 2
        for (l in sl) { g.text(l, tx, y, 12f, Theme.TEXT3, 1, 0); y += lsub }
        var lx = 6f
        if (chevron) { Icons.draw(g, "chevron", lx + 8f, h / 2, 18f, Theme.TEXT3, 1.8f); lx += 22f }
        if (value != null) g.text(value!!, lx, h / 2, 13.5f, Theme.accent, -1, 1)
        drawKids(g)
    }
    override fun onTouch(e: TouchEvent): Boolean {
        if (onTap == null) return false
        when (e.type) { Ev.DOWN -> { down = true; rip = 0.01f; ripX = e.x; ripY = e.y }; Ev.UP -> { if (down && hit(e.x, e.y)) { Ui.haptic(); onTap.invoke() }; down = false }; Ev.CANCEL -> { down = false; rip = 0f }; else -> {} }
        Ui.frame(); return true
    }
}

/** Card holding list items. v13.1 (M3E, clean style): a segmented list group — each row on its own tonal container, 2 dp apart, the
 *  group's outer corners large (20 dp) and the inner ones 4 dp; the optional title sits above the group as a section header.
 *  Classic style keeps one glass card with hairlines. */
class ListCard(val rows: List<Node>, title: String? = null) : GlassCard(Column(ArrayList<Node>().also { l ->
    if (title != null && !Theme.clean) l += SectionTitle(title)
    if (Theme.clean) { if (title != null) l += SectionTitle(title); for (r in rows) l += SegRow(r) }
    else for ((i, r) in rows.withIndex()) { l += r; if (i < rows.size - 1) l += Divider() }
}, gap = if (Theme.clean) 2f else 2f), pad = if (Theme.clean) 0f else 12f) {
    override fun draw(g: G2) { if (Theme.clean) { val c = content as Column; SegRow.layoutGroup(c); drawKids(g) } else super.draw(g) }
}

/** One row of a segmented list group: its own surface container with per-position corners (see [ListCard]). */
class SegRow(val row: Node) : Node() {
    override val kids: List<Node> get() = listOf(row)
    var top = false; var bottom = false
    override fun measure(width: Float): Float { w = width; row.x = 12f; row.y = 4f; h = row.measure(width - 24f) + 8f; return h }
    override fun draw(g: G2) {
        val big = M3.R.LI; val sm = M3.R.INNER
        val tr = if (top) big else sm; val br = if (bottom) big else sm
        g.exact { e -> e.fillPath(rr4(0f, 0f, w, h, tr, tr, br, br), Theme.CARD) }
        drawKids(g)
    }
    override fun onTouch(e: TouchEvent): Boolean = false
    companion object { fun layoutGroup(c: Column) { val rs = c.items.filterIsInstance<SegRow>(); rs.forEachIndexed { i, r -> r.top = i == 0; r.bottom = i == rs.size - 1 } } }
}

class Divider : Node() { override fun semantics(o: SemOut) = true; override fun semText(): String? = ""; override fun measure(width: Float): Float { w = width; h = 1f; return h }; override fun draw(g: G2) = if (Theme.clean) g.exact { e -> e.rect(12f, 0f, w - 24f, 1f, M3.c.outlineVariant) } else g.gradRRect(0f, 0f, w, 1f, 0f, 0f, 0f, w, 0f, intArrayOf(0x00FFFFFF, Theme.HAIRLINE, 0x00FFFFFF)) }

class SectionTitle(val t: String, val sub: String? = null) : Node() {
    override fun semantics(o: SemOut): Boolean { o.text(t, heading = true); if (sub != null) o.text(sub); return true }
    override fun semText(): String = listOfNotNull(t, sub).joinToString(Sem.SEP)
    // v12: measured — the title line and the (wrapping) subtitle lines are sized from the font scale, so long subtitles no
    // longer run off screen and nothing overlaps at 1.3×.
    private var tl: List<String> = emptyList(); private var sl: List<String> = emptyList()
    private fun inset() = if (Theme.clean) 4f else 14f
    override fun measure(width: Float): Float {
        w = width; val g = Measure.g; val avail = width - inset() - 2f
        tl = if (g != null) g.wrap(t, avail, 16f, 2) else listOf(t)
        sl = if (sub == null) emptyList() else if (g != null) g.wrap(sub, avail, if (Theme.clean) 12f else 11.5f, 0) else listOf(sub)
        h = 6f + tl.size * Theme.ts(16f) * 1.4f + (if (sl.isEmpty()) 4f else 2f + sl.size * Theme.ts(11.5f) * 1.5f + 4f); return h
    }
    override fun draw(g: G2) {
        val x = w - inset(); val tlh = Theme.ts(16f) * 1.4f; var y = 6f + tlh / 2
        if (!Theme.clean) { g.rrect(w - 4f, y - 8f, 4f, 16f, 2f, Theme.accent); g.shadowRRect(w - 4f, y - 8f, 4f, 16f, 2f, 8f, C.a(Theme.accent, .8f)) }
        if (Theme.clean) { val m = M3.c   // v13.1 M3E section header: title-medium emphasized in primary, supporting text onSurfaceVariant
            g.exact { e -> for (l in tl) { e.text(l, x, y, 16f, m.primary, 1, 1); y += tlh }
                val slh = Theme.ts(11.5f) * 1.5f; y += 2f - tlh / 2 + slh / 2
                for (l in sl) { e.text(l, x, y, 12f, m.onSurfaceVariant, 1, 0); y += slh } }
            return }
        for (l in tl) { g.text(l, x, y, 16f, Theme.TEXT, 1, 2); y += tlh }
        val slh = Theme.ts(11.5f) * 1.5f; y += 2f - tlh / 2 + slh / 2
        for (l in sl) { g.text(l, x, y, 11.5f, Theme.TEXT3, 1, 0); y += slh }
    }
}

// ---------------------------------------------------------------- wheel picker

/** iOS-style wheel picker with fling and snap; items rendered with perspective fade. */
class WheelPicker(val items: List<String>, var index: Int, val rowH: Float = 40f, val rows: Int = 5, val onChange: (Int) -> Unit) : Node() {
    override fun semantics(o: SemOut): Boolean { o.add(items.getOrElse(index) { "" }, Sem.ADJUST, adjust = { d -> val ni = (index + d).coerceIn(0, items.size - 1)
        if (ni != index) { index = ni; off = ni * rowH; vel = 0f; onChange(ni); Ui.frame() } }); return true }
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
        if (Theme.clean) g.exact { e -> e.rrect(0f, mid - rowH / 2, w, rowH, rowH / 2, M3.c.secondaryContainer) }   // v13.1 M3 picker: tonal pill selection band
        else { g.rrect(0f, mid - rowH / 2, w, rowH, 12f, C.a(Theme.accent, .12f)); g.strokeRRect(0f, mid - rowH / 2, w, rowH, 12f, 1f, C.a(Theme.accent, .35f)) }
        g.save(); g.clipRect(0f, 0f, w, h)
        val first = ((off - mid) / rowH).toInt() - 1; val last = ((off + mid) / rowH).toInt() + 1
        for (i in max(0, first)..min(items.size - 1, last)) {
            val cy = mid + i * rowH - off; val d = ((cy - mid) / mid).coerceIn(-1f, 1f)
            val sc = 1f - .25f * abs(d); val al = (1f - abs(d) * .85f).coerceIn(0.1f, 1f)
            g.save(); g.translate(w / 2, cy); g.scale(1f, sc)
            val selRow = abs(cy - mid) < rowH / 2
            if (Theme.clean) g.exact { e -> e.text(items[i], 0f, 0f, 17f, C.a(if (selRow) M3.c.onSecondaryContainer else M3.c.onSurfaceVariant, al), 0, if (selRow) 1 else 0) }
            else g.text(items[i], 0f, 0f, 17f, C.a(if (selRow) Theme.accent else Theme.TEXT, al), 0, if (selRow) 2 else 0)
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

// ---------------------------------------------------------------- colour picker

/** Accent picker: swatch grid + hue slider. */
class AccentPicker(var color: Int, val onPick: (Int) -> Unit) : Node() {
    private val hue = Slider(C.hue(color), 0f, 360f, hue = true, format = { Fa.d(it.roundToInt()) + "°" }) { color = C.hsv(it, .7f, 1f); onPick(color) }
    override val kids: List<Node> get() = listOf(hue)
    override fun measure(width: Float): Float { w = width; hue.x = 0f; hue.y = 58f; hue.measure(width); h = 104f; return h }
    override fun draw(g: G2) {
        val n = Theme.accentSwatches.size; val sw = w / n
        g.exact { g -> for ((i, c) in Theme.accentSwatches.withIndex()) {   // v12.0.11 bug 20: swatches show their real colour in light mode
            val cx = w - (i + .5f) * sw; val sel = c == color
            if (sel) { g.radial(cx, 24f, 26f, intArrayOf(C.a(c, .55f), C.a(c, 0f))); g.strokeCircle(cx, 24f, 17f, 2f, c) }
            g.circle(cx, 24f, 12f, c)
        } }
        drawKids(g)
    }
    override fun onTouch(e: TouchEvent): Boolean {
        if (e.y < 50f) { if (e.type == Ev.UP) { val i = ((w - e.x) / (w / Theme.accentSwatches.size)).toInt().coerceIn(0, Theme.accentSwatches.size - 1); color = Theme.accentSwatches[i]; hue.value = C.hue(color); Ui.haptic(); onPick(color) }; return true }
        return false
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
    /** review H4: the body scrolls inside the dialog when the whole dialog would not fit the safe area. */
    private val bodyScroll = ScrollView(body)
    /** review H3/H4: safe area (dp) the dialog / sheet must stay inside — set by the app before [measure]. */
    var safeL = 0f; var safeR = 0f; var safeT = 0f; var safeB = 0f
    private var dTop = 0f
    private val btns = buttons.mapIndexed { i, (l, f) -> Button(l, filled = i == 0, fh = if (Theme.clean) 40f else 46f) { f(); dismiss() }.also { b -> if (Theme.clean && i > 0) b.style = 3 } }
    init { col.items += Label(title, if (Theme.clean) M3.T.HEADLINE_S else 18f, Theme.TEXT, if (Theme.clean) 3 else 2, 1, if (Theme.clean) M3.T.LH_HEADLINE else 1.65f); col.items += body
        // v12.0.11: long button labels («خاموش کردن یادآور») were clipped in a 2-up row → stack them full-width
        col.items += if (Theme.clean) Actions(btns) else if (buttons.size > 1 && buttons.any { it.first.length > 9 }) Column(btns.toMutableList<Node>(), gap = 8f) else Row(btns, gap = 10f) }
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
    override fun measure(width: Float): Float {
        w = width; val band = (width - safeL - safeR).coerceAtLeast(160f)
        cw = if (sheet) band else min(band - 40f, if (Theme.clean) 360f else 380f)
        val padIn = if (Theme.clean) 48f else 40f; val extra = padIn + (if (sheet) 24f + safeB else 0f)
        // review H4: never taller than the safe area (sheet: under the status bar; dialog: 24 dp clear of both bars). When the whole
        // column does not fit, the body becomes a scroll view with the height that is left — title and buttons stay reachable.
        val maxCh = if (sheet) h - safeT - 8f else h - safeT - safeB - 48f
        if (col.items.size > 1 && col.items[1] !== body) col.items[1] = body
        ch = col.measure(cw - padIn) + extra
        if (h > 0f && ch > maxCh && col.items.size > 1) {
            val rest = ch - body.h; val vh = (maxCh - rest).coerceAtLeast(96f)
            bodyScroll.viewportH = vh; col.items[1] = bodyScroll
            ch = col.measure(cw - padIn) + extra
        }
        col.x = safeL + (band - cw) / 2 + (if (Theme.clean) 24f else 20f)
        dTop = safeT + ((h - safeT - safeB) - ch) / 2; if (dTop < safeT) dTop = safeT
        return h }
    fun dismiss() { closing = true; appear.target = 0f; Ui.frame() }
    override fun draw(g: G2) {
        // v13.1.6 day-sheet spring: a bottom sheet rises on a near-critically damped spring (380 / ζ .85 → settles in ~250 ms, a hint
        // of overshoot); the centred dialog keeps its own. Motion off / reduce motion / battery saver → no animation at all.
        if (sheet) { appear.stiffness = 380f; appear.damping = 33f }
        appear.target = if (closing) 0f else 1f
        if (Motion.effective() == Motion.OFF) appear.snap(appear.target)
        val a = appear.step().coerceIn(0f, 1.1f)
        if (closing && a < 0.02f) { onClosed?.invoke(); return }
        if (!dragging && drag != 0f) { back.target = 0f; drag = if (Motion.effective() == Motion.OFF) 0f else back.step(); if (abs(drag) < .5f && abs(back.vel) < 1f) drag = 0f; Ui.frame() }
        val dimA = a.coerceIn(0f, 1f) * (if (sheet && drag > 0f) (1f - drag / maxOf(1f, ch)).coerceIn(0f, 1f) else 1f)
        g.exact { e -> e.rect(0f, 0f, w, h, C.a(if (Theme.clean) 0x52000000 else if (Theme.isLight) 0x8C1A1D3D.toInt() else 0xB3000000.toInt(), dimA)) }
        if (sheet) {
            val top = h - ch * a.coerceIn(0f, 1.05f) + drag.coerceAtLeast(0f); col.y = top + 26f
            GlassCard.clean(g, 0f, top, w, ch + 40f, M3.R.XL, if (Theme.clean) M3.c.surfaceContainerLow else Theme.CARD)   // surface runs under the nav bar; content stops above it (safeB in ch)
            g.exact { e -> e.rrect(w / 2 - 16f, top + 10f, 32f, 4f, 2f, C.a(M3.c.onSurfaceVariant, .4f)) }
            drawKids(g); return
        }
        val top = dTop; col.y = top + (if (Theme.clean) 24f else 20f)
        g.save(); g.alphaLayer(a.coerceIn(0f, 1f)); val s = .9f + .1f * a; g.translate(w / 2, h / 2); g.scale(s, s); g.translate(-w / 2, -h / 2)
        val x = safeL + ((w - safeL - safeR) - cw) / 2
        if (Theme.clean) GlassCard.elevated(g, x, top, cw, ch, M3.R.XL, M3.c.surfaceContainerHigh) else { g.rrect(x, top, cw, ch, 28f, if (Theme.isLight) 0xF7FFFFFF.toInt() else 0xF20D0B16.toInt()); GlassCard.glass(g, x, top, cw, ch, 28f, Theme.accent) }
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
    private var dx0 = 0f; private var vy = 0f; private var lastY = 0f; private var lastT = 0L
    override fun preDown(e: TouchEvent) { dx0 = e.x; dy0 = e.y; dragging = false; vy = 0f; lastY = e.y; lastT = e.time }
    override fun onTouch(e: TouchEvent): Boolean {
        if (sheet && (dragging || (e.type == Ev.DOWN && e.y >= h - ch && e.y < h - ch + 48f))) {
            when (e.type) {
                Ev.DOWN -> { dy0 = e.y; dragging = true; vy = 0f; lastY = e.y; lastT = e.time }
                Ev.MOVE -> { drag = (e.y - dy0).coerceAtLeast(0f)
                    val dt = maxOf(1L, e.time - lastT); vy = .7f * vy + .3f * ((e.y - lastY) / dt * 1000f); lastY = e.y; lastT = e.time; Ui.frame() }
                // v13.1.6: the release velocity decides too (a quick flick down closes it) and carries into the spring back
                Ev.UP, Ev.CANCEL -> { dragging = false; if (drag > ch * .3f || (vy > 900f && drag > 12f)) { Ui.haptic(); dismiss() } else { back.snap(drag); back.vel = vy.coerceIn(-4000f, 4000f); back.target = 0f }; Ui.frame() }
            }
            return true
        }
        if (e.type == Ev.UP && (if (sheet) e.y < h - ch else (e.y < dTop || e.y > dTop + ch))) dismiss(); return true }
}
