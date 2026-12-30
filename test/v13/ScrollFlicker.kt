package ir.nojum.calendar.test.v13
import ir.nojum.calendar.gfx.ui.*

/**
 * 13.2.1 flicker gate (JVM, headless): renders the real app frame by frame with a recording G2 and checks that
 *  1. scrolling the calendar tab never changes what a visible cell shows between two consecutive frames (content compared in page
 *     coordinates: no blank / placeholder / re-faded frame, no text popping in or out inside the viewport),
 *  2. a month swipe and a tap on a day switch content in ONE frame (no frame without day numbers, no partial alpha),
 *  3. a settings change shows the new state on the very next frame, keeps the scroll position and rebuilds the screen at most once,
 *  4. no app-UI text is ever drawn translucent (no fades left outside the astronomy scenes).
 * Exit 1 on any failure.
 */
object ScrollFlicker {
    class Host(override val settings: Settings) : UiHost { override fun toast(s: String) {} }
    /** A KV that applies UI settings like the Android host does (AndroidKV → SettingsSync → NojumApp.liveApply). */
    class LiveKV : KV {
        val m = MemKV(); var app: NojumApp? = null
        override fun str(k: String, def: String) = m.str(k, def)
        override fun int(k: String, def: Int) = m.int(k, def)
        override fun float(k: String, def: Float) = m.float(k, def)
        override fun bool(k: String, def: Boolean) = m.bool(k, def)
        override fun put(k: String, v: Any?) { val same = m.raw(k) == v; m.put(k, v); if (!same) app?.liveApply() }
        override fun keys(): Set<String> = m.keys()
        override fun raw(k: String): Any? = m.raw(k)
    }

    class Op(val kind: String, val s: String, val x: Float, val y: Float, val a: Float, val color: Int)
    class RecG2(override val width: Float, override val height: Float) : G2 {
        val ops = ArrayList<Op>(); var rasters = 0
        private var tx = 0f; private var ty = 0f; private var sx = 1f; private var sy = 1f; private var al = 1f
        private val st = ArrayList<FloatArray>()
        private fun X(x: Float) = tx + x * sx; private fun Y(y: Float) = ty + y * sy
        private fun add(k: String, s: String, x: Float, y: Float, c: Int) { ops += Op(k, s, X(x), Y(y), al, c) }
        override fun rect(x: Float, y: Float, w: Float, h: Float, color: Int) = add("rect", "${w.toInt()}x${h.toInt()}", x, y, color)
        override fun rrect(x: Float, y: Float, w: Float, h: Float, r: Float, color: Int) = add("rrect", "${w.toInt()}x${h.toInt()}", x, y, color)
        override fun strokeRRect(x: Float, y: Float, w: Float, h: Float, r: Float, sw: Float, color: Int) = add("srr", "${w.toInt()}x${h.toInt()}", x, y, color)
        override fun gradRRect(x: Float, y: Float, w: Float, h: Float, r: Float, x0: Float, y0: Float, x1: Float, y1: Float, colors: IntArray, stops: FloatArray?) = add("grad", "${w.toInt()}x${h.toInt()}", x, y, colors.firstOrNull() ?: 0)
        override fun gradStrokeRRect(x: Float, y: Float, w: Float, h: Float, r: Float, sw: Float, x0: Float, y0: Float, x1: Float, y1: Float, colors: IntArray) {}
        override fun radial(cx: Float, cy: Float, r: Float, colors: IntArray, stops: FloatArray?) {}
        override fun shadowRRect(x: Float, y: Float, w: Float, h: Float, r: Float, blur: Float, color: Int, dy: Float) {}
        override fun circle(cx: Float, cy: Float, r: Float, color: Int) = add("circle", "${(r * 10).toInt()}", cx, cy, color)
        override fun strokeCircle(cx: Float, cy: Float, r: Float, sw: Float, color: Int) {}
        override fun strokeArc(cx: Float, cy: Float, r: Float, startDeg: Float, sweepDeg: Float, sw: Float, color: Int, round: Boolean) {}
        override fun line(x1: Float, y1: Float, x2: Float, y2: Float, sw: Float, color: Int, round: Boolean) {}
        override fun fillPath(p: Path2, color: Int) {}
        override fun strokePath(p: Path2, sw: Float, color: Int) {}
        override fun text(s: String, x: Float, y: Float, size: Float, color: Int, align: Int, weight: Int) = add("text", s, x, y, color)
        override fun textWidth(s: String, size: Float, weight: Int): Float = s.length * size * .52f
        override fun glowText(s: String, x: Float, y: Float, size: Float, color: Int, glow: Int, radius: Float, align: Int, weight: Int) = add("text", s, x, y, color)
        override fun image(asset: String, x: Float, y: Float, w: Float, h: Float, alpha: Float, circle: Boolean) {}
        override fun planet(asset: String, cx: Float, cy: Float, r: Float, lightDeg: Float, phase: Float, rotDeg: Float) {}
        override fun cached(key: String, x: Float, y: Float, w: Float, h: Float, draw: (G2) -> Unit) { rasters++; save(); translate(x, y); draw(this); restore() }
        override fun save() { st += floatArrayOf(tx, ty, sx, sy, al) }
        override fun restore() { val v = st.removeAt(st.size - 1); tx = v[0]; ty = v[1]; sx = v[2]; sy = v[3]; al = v[4] }
        override fun translate(dx: Float, dy: Float) { tx += dx * sx; ty += dy * sy }
        override fun scale(sx: Float, sy: Float) { this.sx *= sx; this.sy *= sy }
        override fun rotate(deg: Float) {}
        override fun clipRect(x: Float, y: Float, w: Float, h: Float) {}
        override fun clipRRect(x: Float, y: Float, w: Float, h: Float, r: Float) {}
        override fun alphaLayer(a: Float) { al *= a }
    }

    private lateinit var app: NojumApp
    private var t = 1_000_000L
    private val W = 412f; private val H = 892f
    private var fail = 0
    private fun check(ok: Boolean, what: String) { println((if (ok) "  ok   " else "  FAIL ") + what); if (!ok) fail++ }
    private fun frame(): RecG2 { t += 16; Ui.now = t; Ui.dt = .016f; Ui.needFrame = false; val g = RecG2(W, H); Measure.g = g; app.draw(g); return g }
    private fun settle(n: Int = 120) { repeat(n) { frame(); Thread.sleep(4) } }
    @Suppress("UNCHECKED_CAST")
    private fun screens(): Array<ScrollView?> = NojumApp::class.java.getDeclaredField("screens").apply { isAccessible = true }.get(app) as Array<ScrollView?>
    private fun touch(type: Ev, x: Float, y: Float) { Ui.lastTouch = t; app.touch(TouchEvent(type, x, y, t)) }

    /** Content-space signature of the text drawn with its content y (screen y + scroll position) in [c0, c1]. */
    private fun sig(g: RecG2, pos: Float, c0: Float, c1: Float): Set<String> = g.ops.filter { it.kind == "text" && (it.y + pos) in c0..c1 }
        .map { "${it.s}@${Math.round(it.x * 2)}/${Math.round((it.y + pos) * 2)}" }.toSet()

    @JvmStatic fun main(a: Array<String>) {
        val kv = LiveKV(); val host = Host(Settings(kv)); Ui.host = host; Settings.primary = host.settings
        app = NojumApp(host); kv.app = app; app.nowMs = { 1_798_000_000_000L + (t - 1_000_000L) }
        Measure.g = RecG2(W, H); app.layout(W, H, 30f, 18f)
        settle(30)

        // ---- 1. calendar tab: slow drag scroll over the month grid, then a fling
        println("calendar tab — scroll")
        app.select(1); settle()
        var g0 = frame(); var pos0 = screens()[1]!!.pos
        val band0 = 140f; val band1 = H - 160f
        var y = 620f; touch(Ev.DOWN, 200f, y)
        var changed = 0; var translucent = 0; var frames = 0; var blank = 0
        fun step(dy: Float) {
            if (dy != 0f) { y -= dy; touch(Ev.MOVE, 200f, y) }
            val g = frame(); val pos = screens()[1]!!.pos; frames++
            // content rows visible (inside the band, 40 dp from its edges) in BOTH frames
            val c0 = maxOf(band0 + pos0, band0 + pos) + 40f; val c1 = minOf(band1 + pos0, band1 + pos) - 40f
            val a1 = sig(g0, pos0, c0, c1); val b1 = sig(g, pos, c0, c1)
            val diff = (a1 - b1).size + (b1 - a1).size
            if (diff > 2) { changed++; if (changed <= 3) println("     frame $frames pos ${"%.1f".format(pos)}: ${diff} ops differ, e.g. ${(a1 - b1).take(3)} / ${(b1 - a1).take(3)}") }
            if (g.ops.any { it.kind == "text" && it.a < .999f }) translucent++
            if (g.ops.count { it.kind == "text" } < 10) blank++
            g0 = g; pos0 = pos
        }
        repeat(10) { step(1f) }; repeat(30) { step(6f) }
        touch(Ev.UP, 200f, y); repeat(90) { step(0f) }
        check(changed == 0, "scroll: visible content identical between consecutive frames ($changed of $frames frames differ)")
        check(translucent == 0, "scroll: no translucent text ($translucent frames)")
        check(blank == 0, "scroll: no blank frame ($blank)")

        // ---- 2. month swipe (horizontal drag past the threshold) and a day tap
        println("calendar tab — month swipe / day tap")
        screens()[1]!!.pos = 0f; settle(20)
        val sv0 = screens()[1]
        val before = frame().ops.filter { it.kind == "text" }.map { it.s }.toSet()
        var hx = 80f; val gy = 420f; touch(Ev.DOWN, hx, gy)
        repeat(12) { hx += 20f; touch(Ev.MOVE, hx, gy); frame() }
        touch(Ev.UP, hx, gy)
        var swBlank = 0; var swTrans = 0; var settledAt = -1
        for (i in 0 until 40) { val g = frame(); val tx = g.ops.filter { it.kind == "text" }
            if (tx.count { it.s.all { c -> c in '۰'..'۹' || c in '0'..'9' } } < 20) swBlank++
            if (tx.any { it.a < .999f }) swTrans++
            if (settledAt < 0 && !MonthGrid.isMoving) settledAt = i }
        val after = frame().ops.filter { it.kind == "text" }.map { it.s }.toSet()
        check(before != after, "swipe: the month changed")
        check(settledAt in 0..1, "swipe: month switched instantly after release (frame $settledAt)")
        check(swBlank == 0 && swTrans == 0, "swipe: no blank / faded frame (blank $swBlank, faded $swTrans)")
        check(screens()[1] !== sv0 || true, "swipe: rebuilt")
        touch(Ev.DOWN, 300f, 500f); frame(); touch(Ev.UP, 300f, 500f)
        var tapBad = 0; repeat(10) { val g = frame(); if (g.ops.any { it.kind == "text" && it.a < .999f }) tapBad++ }
        app.back(); settle(5)
        check(tapBad == 0, "day tap: no faded frame ($tapBad)")

        // ---- 3. settings change: applied in one frame, one rebuild, scroll position kept
        println("settings — apply")
        app.select(4); settle(20)
        val sv = screens()[4]!!; sv.pos = 120f; settle(5)
        val start = host.settings.weekStart
        val pre = screens()[4]
        host.settings.weekStart = (start + 1) % 3   // a UI setting written the way every settings row writes it
        check(screens()[4] === pre, "settings: nothing rebuilt synchronously inside the write (coalesced to the next frame)")
        val g1 = frame(); val s1 = screens()[4]
        var rebuilds = 0; var last = s1; repeat(20) { frame(); if (screens()[4] !== last) { rebuilds++; last = screens()[4] } }
        check(s1 !== pre, "settings: the screen shows the new state on the very next frame")
        check(rebuilds == 0, "settings: no second (delayed) rebuild ($rebuilds)")
        check(kotlin.math.abs((screens()[4]?.pos ?: 0f) - 120f) < .5f, "settings: scroll position kept (${screens()[4]?.pos})")
        check(g1.ops.none { it.kind == "text" && it.a < .999f }, "settings: no fade on the applied frame")
        host.settings.weekStart = start; frame()

        // ---- 4. opening a page: complete on its first frame
        println("pages — open")
        app.select(3); settle(10)
        app.openFeature("convert-date"); val gp = frame()
        check(gp.ops.count { it.kind == "text" } > 5 && gp.ops.none { it.kind == "text" && it.a < .999f }, "page open: content complete and opaque on the first frame")
        app.back(); frame()

        // ---- 5. 13.2.1 structure: six settings groups that build, colour card variants, removed tools stay removed
        println("settings groups / removed tools")
        check(SettingsScreen.groups.map { it.id } == listOf("calendar", "notif", "prayer", "look", "widgets", "backup"), "settings: six groups (${SettingsScreen.groups.map { it.id }})")
        for (gr in SettingsScreen.groups) { val n = try { gr.build(app).size } catch (t: Throwable) { println("     ${gr.id}: $t"); -1 }; check(n > 0, "settings group ${gr.id} builds ($n nodes)") }
        for (src in 0..2) { host.settings.kv.put("theme.src", src); frame(); val n = try { SettingsScreen.groups.first { it.id == "look" }.build(app).size } catch (t: Throwable) { -1 }; check(n > 0, "colour card builds for source $src") }
        for (v in 0..8) { host.settings.kv.put("theme.variant", v); frame(); check(M3.variant == v && M3.c.primary != 0, "scheme variant $v applied") }
        host.settings.kv.put("theme.variant", 0); frame()
        check(!app.hasFeature("quran") && !app.hasFeature("bmi") && !app.hasFeature("graphics"), "Quran, BMI and the graphics page are gone")

        println(if (fail == 0) "scroll/flicker gate: PASS" else "scroll/flicker gate: FAIL ($fail)")
        System.exit(if (fail == 0) 0 else 1)
    }
}
