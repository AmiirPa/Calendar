package njperf
import ir.nojum.calendar.gfx.ui.*

/** No-op G2 that counts primitives; [cached] models AndroidG2's layer cache (first use rasterises, later uses = 1 blit). */
class CountG2(override val width: Float, override val height: Float) : G2 {
    val c = HashMap<String, Int>(); var ops = 0
    companion object { val layers = HashSet<String>() }
    private fun n(k: String) { ops++; c[k] = (c[k] ?: 0) + 1 }
    override fun rect(x: Float, y: Float, w: Float, h: Float, color: Int) = n("rect")
    override fun rrect(x: Float, y: Float, w: Float, h: Float, r: Float, color: Int) = n("rrect")
    override fun strokeRRect(x: Float, y: Float, w: Float, h: Float, r: Float, sw: Float, color: Int) = n("stroke")
    override fun gradRRect(x: Float, y: Float, w: Float, h: Float, r: Float, x0: Float, y0: Float, x1: Float, y1: Float, colors: IntArray, stops: FloatArray?) = n("gradient")
    override fun gradStrokeRRect(x: Float, y: Float, w: Float, h: Float, r: Float, sw: Float, x0: Float, y0: Float, x1: Float, y1: Float, colors: IntArray) = n("gradient")
    override fun radial(cx: Float, cy: Float, r: Float, colors: IntArray, stops: FloatArray?) = n("radial")
    override fun shadowRRect(x: Float, y: Float, w: Float, h: Float, r: Float, blur: Float, color: Int, dy: Float) = n("shadow")
    override fun circle(cx: Float, cy: Float, r: Float, color: Int) = n("circle")
    override fun strokeCircle(cx: Float, cy: Float, r: Float, sw: Float, color: Int) = n("stroke")
    override fun strokeArc(cx: Float, cy: Float, r: Float, startDeg: Float, sweepDeg: Float, sw: Float, color: Int, round: Boolean) = n("stroke")
    override fun line(x1: Float, y1: Float, x2: Float, y2: Float, sw: Float, color: Int, round: Boolean) = n("line")
    override fun fillPath(p: Path2, color: Int) = n("path")
    override fun strokePath(p: Path2, sw: Float, color: Int) = n("path")
    override fun text(s: String, x: Float, y: Float, size: Float, color: Int, align: Int, weight: Int) = n("text")
    override fun textWidth(s: String, size: Float, weight: Int): Float = s.length * size * .52f
    override fun glowText(s: String, x: Float, y: Float, size: Float, color: Int, glow: Int, radius: Float, align: Int, weight: Int) = n("glowText")
    override fun image(asset: String, x: Float, y: Float, w: Float, h: Float, alpha: Float, circle: Boolean) = n("image")
    override fun planet(asset: String, cx: Float, cy: Float, r: Float, lightDeg: Float, phase: Float, rotDeg: Float) = n("planet")
    override fun cached(key: String, x: Float, y: Float, w: Float, h: Float, draw: (G2) -> Unit) { if (layers.add(key)) { n("layerRaster"); draw(this) } else n("layerBlit") }
    override fun save() {}
    override fun restore() {}
    override fun translate(dx: Float, dy: Float) {}
    override fun scale(sx: Float, sy: Float) {}
    override fun rotate(deg: Float) {}
    override fun clipRect(x: Float, y: Float, w: Float, h: Float) {}
    override fun clipRRect(x: Float, y: Float, w: Float, h: Float, r: Float) {}
    override fun alphaLayer(a: Float) {}
}

class Host(override val settings: Settings) : UiHost

fun main(args: Array<String>) {
    if (System.getProperty("nj.assets") == null) System.setProperty("nj.assets", "assets")
    val label = args.getOrElse(0) { "run" }
    val kv = MemKV(); args.drop(1).forEach { a -> val (k, v) = a.split('='); if (v == "true" || v == "false") kv.put(k, v.toBoolean()) else kv.put(k, v.toIntOrNull() ?: v.toFloatOrNull() ?: v) }
    val t0 = System.nanoTime()
    val host = Host(Settings(kv)); Ui.host = host; Settings.primary = host.settings
    SeasonFx.external = false
    val app = NojumApp(host)
    val g0 = CountG2(412f, 892f); Measure.g = g0
    app.layout(412f, 892f, 30f, 18f)
    System.getProperty("tab")?.toIntOrNull()?.let { tb -> app.select(tb); Ui.now = 500L; val gt = CountG2(412f, 892f); Measure.g = gt; app.draw(gt) }
    val g1 = CountG2(412f, 892f); Measure.g = g1; Ui.now = 1_000L; app.draw(g1)
    val coldMs = (System.nanoTime() - t0) / 1e6
    // steady state: simulate 30 s of an idle home screen with the host's frame policy (vsync 60 Hz for frame(), ambient capped
    // at Ui.ambientFps and stopped after Ui.idleStopMs idle, in lite mode, or with reduce-motion)
    val callers = HashMap<String, Int>()
    if (System.getProperty("trace") != null) Ui.trace = { f -> val st = Throwable().stackTrace
        val e = st.firstOrNull { !it.className.startsWith("ir.nojum.calendar.gfx.ui.Ui") && !it.className.startsWith("njperf") && it.methodName != "invoke" }
        val k = (if (f) "F " else "A ") + (e?.let { it.className.substringAfterLast('.') + ":" + it.lineNumber } ?: "?"); callers[k] = (callers[k] ?: 0) + 1 }
    // v13.1.7: a frame's cost is the UI thread's own CPU time (ThreadMXBean), not wall time — on a 2-core build box the wall clock
    // also counts time the thread sat preempted by the app's own background workers (sky events, texture decode), JIT and GC
    // threads, which Java thread priorities cannot express on Linux. Wall time is still reported.
    val tmx = java.lang.management.ManagementFactory.getThreadMXBean().also { it.isThreadCpuTimeEnabled = true }
    var maxFrameNs = 0L; var maxWallNs = 0L; var slowFrames = 0
    var frames = 0; var ops = 0L; val tot = HashMap<String, Int>(); var drawNs = 0L
    var lastAmb = 0L; var lastSec = 0L; Ui.lastTouch = 1_000L
    var t = 1_000L
    Ui.needFrame = true
    val durMs = (System.getProperty("dur") ?: "30").toLong() * 1000L
    // v13.1.1: weather particles keep a lite host's ambient loop (Ui.needParticles; read reflectively so older jars run too)
    val np = try { Ui::class.java.getMethod("getNeedParticles") } catch (_: Throwable) { null }
    fun particles() = try { np?.invoke(null) == true } catch (_: Throwable) { false }
    val npSet = try { Ui::class.java.getMethod("setNeedParticles", Boolean::class.javaPrimitiveType) } catch (_: Throwable) { null }
    val fadeHost = npSet != null   // v13.1.1 host: particles fade after 20 s idle and are exempt from the idle stop until faded
    val fpsCap = (System.getProperty("fpscap") ?: "60").toInt()
    val nm = try { Ui::class.java.getMethod("getNeedMotion") } catch (_: Throwable) { null }
    val nmSet = try { Ui::class.java.getMethod("setNeedMotion", Boolean::class.javaPrimitiveType) } catch (_: Throwable) { null }
    fun motion() = try { nm?.invoke(null) == true } catch (_: Throwable) { false }
    var late = 0; var minGap = Long.MAX_VALUE; var lastF = 0L   // frames drawn after 20 s idle; shortest gap between ambient frames
    while (t < 1_000L + durMs) {
        t += 16; Ui.now = t; Ui.dt = .016f
        val idle = t - Ui.lastTouch
        val p = particles()
        val mo = motion()   // v13.1.2 host: «پویانمایی» loops run in lite and stop 20 s after the last touch
        val ambStop = (Ui.lite && !p && !mo) || Ui.reduceMotion || (Ui.idleStopMs > 0 && idle > Ui.idleStopMs && !(fadeHost && p) && !(mo && idle < 20_000L))
        val doFrame = Ui.needFrame || (Ui.needAmbient && !ambStop && t - lastAmb >= 1000L / Ui.ambientFps.coerceIn(1, fpsCap)) ||
            (Ui.needSecond && t / 1000L != lastSec)
        if (!doFrame) continue
        if (Ui.needAmbient) lastAmb = t
        lastSec = t / 1000L
        val ambOnly = !Ui.needFrame && Ui.needAmbient
        Ui.needFrame = false; Ui.needAmbient = false; Ui.needSecond = false; try { npSet?.invoke(null, false); nmSet?.invoke(null, false) } catch (_: Throwable) {}
        if (idle > 20_000L && ambOnly) late++; if (ambOnly && lastF > 0L) minGap = minOf(minGap, t - lastF); lastF = t
        val g = CountG2(412f, 892f); Measure.g = g
        val a = System.nanoTime(); val ca = tmx.currentThreadCpuTime; app.draw(g); val wns = System.nanoTime() - a; val fns = tmx.currentThreadCpuTime - ca; if (wns > maxWallNs) maxWallNs = wns; if (fns > maxFrameNs) maxFrameNs = fns; if (fns > 16_000_000L) slowFrames++; if (fadeHost && !SeasonFx.external) SeasonFx.target = if (Ui.reduceMotion || t - Ui.lastTouch > 20_000L) 0f else 1f; drawNs += System.nanoTime() - a
        frames++; ops += g.ops; if (System.getProperty("seq") != null) print("${t}:${g.ops} "); for ((k, v) in g.c) tot[k] = (tot[k] ?: 0) + v
    }
    // scroll scenario: a 700 dp drag-fling on the home screen, then 3 s of settling
    run {
        var sf = 0; var sops = 0L; var sNs = 0L; val st = HashMap<String, Int>()
        fun step() { t += 16; Ui.now = t; Ui.dt = .016f; Ui.needFrame = false; Ui.needAmbient = false; Ui.needSecond = false
            val g = CountG2(412f, 892f); Measure.g = g; val a = System.nanoTime(); app.draw(g); sNs += System.nanoTime() - a; sf++; sops += g.ops; for ((k, v) in g.c) st[k] = (st[k] ?: 0) + v }
        var y = 700f; Ui.lastTouch = t; app.touch(TouchEvent(Ev.DOWN, 200f, y, t))
        for (i in 1..20) { step(); y -= 35f; Ui.lastTouch = t; app.touch(TouchEvent(Ev.MOVE, 200f, y, t)) }
        app.touch(TouchEvent(Ev.UP, 200f, y, t))
        val end = t + 3000; while (t < end) { val want = Ui.needFrame || Ui.needSecond; if (want) step() else { t += 16 } }
        println("   scroll+3s: frames=$sf ops=$sops avg=${if (sf > 0) sops / sf else 0} drawCPU=${"%.0f".format(sNs / 1e6)} ms ${st.toSortedMap()}")
    }
    println("== $label: cold(build+layout+1st draw) ${"%.0f".format(coldMs)} ms JVM | first-frame ops ${g1.ops} ${g1.c.toSortedMap()}")
    println("   motion: frames after 20 s idle=$late, shortest ambient gap=${if (minGap == Long.MAX_VALUE) "-" else "$minGap ms"}")
    println("   ${durMs / 1000} s idle: frames=$frames ops=$ops drawCPU=${"%.0f".format(drawNs / 1e6)} ms  per-frame avg ops=${if (frames > 0) ops / frames else 0}")
    println("   totals ${tot.toSortedMap()}")
    println("   max frame ${"%.1f".format(maxFrameNs / 1e6)} ms (UI-thread CPU), frames >16 ms: $slowFrames, max wall ${"%.1f".format(maxWallNs / 1e6)} ms")
    if (callers.isNotEmpty()) println("   redraw requests: " + callers.entries.sortedByDescending { it.value }.take(12))
}
