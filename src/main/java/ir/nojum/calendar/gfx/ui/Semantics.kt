package ir.nojum.calendar.gfx.ui

/**
 * review H2: the semantic (accessibility) model of the custom-drawn UI. Pure Kotlin, so the JVM harness can inspect it too; the
 * Android side ([A11yProvider] in HostBridge.kt) turns it into a virtual view hierarchy for TalkBack, Switch Access and
 * keyboard / D-pad users.
 *
 * Every visible node is asked for its semantics through [Node.semantics] while the tree is walked with screen coordinates and
 * the scroll clips applied. Widgets describe themselves (buttons, switches, tabs, chips, list rows, sliders, day cells…);
 * any other leaf is described generically: the text it draws is recorded with a text-only [G2] ([TextRecorder]) and it is
 * exposed as a button when its class handles touches, else as text. So every card on every page has at least a readable
 * label, and every tappable element can be activated (a click is delivered as a real tap at the element's centre).
 */
class SemNode(
    val x: Float, val y: Float, val w: Float, val h: Float,
    val label: String,
    val role: Int,
    /** -1 = not checkable, 0 = off, 1 = on. */
    val checked: Int = -1,
    val selected: Boolean = false,
    val enabled: Boolean = true,
    val heading: Boolean = false,
    /** Screen point (dp) where a click is delivered as a tap. */
    val tapX: Float = x + w / 2, val tapY: Float = y + h / 2,
    /** Slider-like: +1 / -1 steps (accessibility scroll forward / backward). */
    val adjust: ((Int) -> Unit)? = null,
) {
    val clickable: Boolean get() = role != Sem.TEXT && role != Sem.HEADING_TEXT && role != Sem.ADJUST && enabled
    fun contains(px: Float, py: Float) = px >= x && py >= y && px <= x + w && py <= y + h
}

/** Per-frame hook from [NojumApp.draw]; the Android accessibility provider (HostBridge.kt) sets it. Pure, so the harness never
 *  loads an android class through it. */
object A11yHook { @JvmStatic @Volatile var onFrame: ((NojumApp) -> Unit)? = null }

object Sem {
    /** True on Android (ART); false in the JVM harness — guards every call into the android-only HostBridge. */
    @JvmStatic val onAndroid: Boolean = try { (System.getProperty("java.vm.vendor") ?: "").contains("Android", true) || System.getProperty("java.vm.name") == "Dalvik" } catch (_: Throwable) { false }
    const val TEXT = 0; const val BUTTON = 1; const val SWITCH = 2; const val TAB = 3; const val ADJUST = 4; const val HEADING_TEXT = 5
    const val CHECKBOX = 6; const val CELL = 7
    /** Upper bound of exposed elements (a very long page is still exposed as far as the viewport shows, which is all we walk). */
    const val MAX = 600
    /** Strings used in labels (localised in one place). */
    const val BACK = "بازگشت"; const val SWITCH_NAME = "کلید"; const val LOADING = "در حال بارگذاری"; const val BUTTON_NAME = "دکمه"
    const val TODAY = "امروز"; const val HOLIDAY = "تعطیل"; const val PREV_MONTH = "ماه قبل"; const val NEXT_MONTH = "ماه بعد"
    const val SEP = "، "

    private val touchClass = java.util.concurrent.ConcurrentHashMap<Class<*>, Boolean>()
    /** True when the node's class (or a superclass below [Node]) overrides onTouch — it is a control. */
    fun handlesTouch(n: Node): Boolean = touchClass.getOrPut(n.javaClass) {
        try { n.javaClass.getMethod("onTouch", TouchEvent::class.java).declaringClass != Node::class.java } catch (_: Throwable) { false } }

    /** Collects the semantics of everything visible under [root] (screen size [w]×[h] dp). */
    fun collect(root: Node, w: Float, h: Float): List<SemNode> {
        val out = SemOut(); walk(out, root, 0f, 0f, 0f, 0f, w, h); return out.nodes
    }
    private fun walk(o: SemOut, n: Node, ox: Float, oy: Float, cl: Float, ct: Float, cr: Float, cb: Float) {
        if (!n.visible || o.nodes.size >= MAX) return
        val l = maxOf(cl, ox); val t = maxOf(ct, oy); val r = minOf(cr, ox + n.w); val b = minOf(cb, oy + n.h)
        if (r - l < 1f || b - t < 1f) return
        o.at(n, ox, oy, cl, ct, cr, cb)
        val handled = try { n.semantics(o) } catch (_: Throwable) { false }
        if (handled) return
        var nct = ct; var ncb = cb
        if (n is ScrollView) { nct = maxOf(ct, oy + n.topInset); ncb = minOf(cb, oy + n.h - n.clipBottom) }
        val sy = n.scrollY
        for (k in n.kids) walk(o, k, ox + k.x, oy + k.y - sy, cl, nct, cr, ncb)
    }

    /** All the text drawn by [n] and its subtree, in drawing order (labels of merged elements, e.g. a tappable card). */
    fun textOf(n: Node, max: Int = 400): String {
        val sb = StringBuilder(); collectText(n, sb, max); return sb.toString().trim()
    }
    private fun collectText(n: Node, sb: StringBuilder, max: Int) {
        if (!n.visible || sb.length >= max) return
        n.a11yLabel?.let { add(sb, it); return }
        val own = n.semText()
        if (own != null) { add(sb, own); return }
        if (n.kids.isEmpty()) { add(sb, TextRecorder.record(n)); return }
        for (k in n.kids) collectText(k, sb, max)
    }
    private fun add(sb: StringBuilder, s: String) { val t = s.trim(); if (t.isEmpty()) return; if (sb.isNotEmpty()) sb.append(SEP); sb.append(t) }
}

/** Collector handed to [Node.semantics]: coordinates are the node's LOCAL dp; they are moved to the screen and clipped here. */
class SemOut internal constructor() {
    val nodes = ArrayList<SemNode>()
    private var ox = 0f; private var oy = 0f; private var cl = 0f; private var ct = 0f; private var cr = 0f; private var cb = 0f
    /** The node being described (its size is the default rect). */
    var node: Node? = null; private set
    internal fun at(n: Node, x: Float, y: Float, l: Float, t: Float, r: Float, b: Float) { node = n; ox = x; oy = y; cl = l; ct = t; cr = r; cb = b }
    fun add(label: String, role: Int, x: Float = 0f, y: Float = 0f, w: Float = node?.w ?: 0f, h: Float = node?.h ?: 0f,
            checked: Int = -1, selected: Boolean = false, enabled: Boolean = true, heading: Boolean = false,
            tapX: Float = Float.NaN, tapY: Float = Float.NaN, adjust: ((Int) -> Unit)? = null) {
        val lab = label.trim(); if (lab.isEmpty() && role == Sem.TEXT) return
        if (nodes.size >= Sem.MAX) return
        val sx = ox + x; val sy = oy + y
        val l = maxOf(cl, sx); val t = maxOf(ct, sy); val r = minOf(cr, sx + w); val b = minOf(cb, sy + h)
        if (r - l < 1f || b - t < 1f) return
        // the tap lands inside the VISIBLE part of the element (a row half under the status band is tapped on its visible half)
        val tx = (if (tapX.isNaN()) sx + w / 2 else ox + tapX).coerceIn(l + .5f, r - .5f)
        val ty = (if (tapY.isNaN()) sy + h / 2 else oy + tapY).coerceIn(t + .5f, b - .5f)
        nodes += SemNode(l, t, r - l, b - t, lab.ifEmpty { Sem.BUTTON_NAME }, role, checked, selected, enabled, heading, tx, ty, adjust)
    }
    fun text(label: String, x: Float = 0f, y: Float = 0f, w: Float = node?.w ?: 0f, h: Float = node?.h ?: 0f, heading: Boolean = false) =
        add(label, if (heading) Sem.HEADING_TEXT else Sem.TEXT, x, y, w, h, heading = heading)
    fun button(label: String, x: Float = 0f, y: Float = 0f, w: Float = node?.w ?: 0f, h: Float = node?.h ?: 0f, enabled: Boolean = true,
               selected: Boolean = false, role: Int = Sem.BUTTON, checked: Int = -1, tapX: Float = Float.NaN, tapY: Float = Float.NaN) =
        add(label, role, x, y, w, h, checked = checked, selected = selected, enabled = enabled, tapX = tapX, tapY = tapY)
}

/**
 * A [G2] that draws nothing and records the text a node draws — the generic label source for painters ([Custom], [Tile] and
 * every page-specific node). Measurement is delegated to the real backend ([Measure.g]), so painters lay out as usual.
 */
class TextRecorder private constructor(private val m: G2?) : G2 {
    private val parts = ArrayList<String>()
    override val width: Float get() = m?.width ?: 412f
    override val height: Float get() = m?.height ?: 915f
    override fun rect(x: Float, y: Float, w: Float, h: Float, color: Int) {}
    override fun rrect(x: Float, y: Float, w: Float, h: Float, r: Float, color: Int) {}
    override fun strokeRRect(x: Float, y: Float, w: Float, h: Float, r: Float, sw: Float, color: Int) {}
    override fun gradRRect(x: Float, y: Float, w: Float, h: Float, r: Float, x0: Float, y0: Float, x1: Float, y1: Float, colors: IntArray, stops: FloatArray?) {}
    override fun gradStrokeRRect(x: Float, y: Float, w: Float, h: Float, r: Float, sw: Float, x0: Float, y0: Float, x1: Float, y1: Float, colors: IntArray) {}
    override fun radial(cx: Float, cy: Float, r: Float, colors: IntArray, stops: FloatArray?) {}
    override fun shadowRRect(x: Float, y: Float, w: Float, h: Float, r: Float, blur: Float, color: Int, dy: Float) {}
    override fun circle(cx: Float, cy: Float, r: Float, color: Int) {}
    override fun strokeCircle(cx: Float, cy: Float, r: Float, sw: Float, color: Int) {}
    override fun strokeArc(cx: Float, cy: Float, r: Float, startDeg: Float, sweepDeg: Float, sw: Float, color: Int, round: Boolean) {}
    override fun line(x1: Float, y1: Float, x2: Float, y2: Float, sw: Float, color: Int, round: Boolean) {}
    override fun fillPath(p: Path2, color: Int) {}
    override fun strokePath(p: Path2, sw: Float, color: Int) {}
    override fun text(s: String, x: Float, y: Float, size: Float, color: Int, align: Int, weight: Int) { if (parts.size < 80) parts += s }
    override fun textWidth(s: String, size: Float, weight: Int): Float = m?.textWidth(s, size, weight) ?: (s.length * size * .5f)
    override fun glowText(s: String, x: Float, y: Float, size: Float, color: Int, glow: Int, radius: Float, align: Int, weight: Int) = text(s, x, y, size, color, align, weight)
    override fun image(asset: String, x: Float, y: Float, w: Float, h: Float, alpha: Float, circle: Boolean) {}
    override fun planet(asset: String, cx: Float, cy: Float, r: Float, lightDeg: Float, phase: Float, rotDeg: Float) {}
    override fun cached(key: String, x: Float, y: Float, w: Float, h: Float, draw: (G2) -> Unit) { draw(this) }
    override fun save() {}
    override fun restore() {}
    override fun translate(dx: Float, dy: Float) {}
    override fun scale(sx: Float, sy: Float) {}
    override fun rotate(deg: Float) {}
    override fun clipRect(x: Float, y: Float, w: Float, h: Float) {}
    override fun clipRRect(x: Float, y: Float, w: Float, h: Float, r: Float) {}
    override fun alphaLayer(a: Float) {}

    companion object {
        /** The text [n] draws (its own painter only — a leaf), joined in drawing order, bidi marks and duplicates removed. */
        fun record(n: Node): String {
            val r = TextRecorder(Measure.g)
            val pf = Ui.needFrame; val pa = Ui.needAmbient; val ps = Ui.needSecond; val pc = Ui.inCache
            try { Ui.inCache = true; n.draw(r) } catch (_: Throwable) {} finally { Ui.needFrame = pf; Ui.needAmbient = pa; Ui.needSecond = ps; Ui.inCache = pc }
            val seen = HashSet<String>(); val sb = StringBuilder()
            for (p in r.parts) { val t = clean(p); if (t.isEmpty() || !seen.add(t)) continue; if (sb.isNotEmpty()) sb.append(Sem.SEP); sb.append(t); if (sb.length > 300) break }
            return sb.toString()
        }
        private fun clean(s: String): String { val b = StringBuilder(s.length)
            for (c in s) if (c !in '\u2066'..'\u2069' && c != '\u200E' && c != '\u200F' && c != '\u202A' && c != '\u202B' && c != '\u202C' && c != '\u2060') b.append(c)
            return b.toString().replace('\n', ' ').trim() }
    }
}
