package ir.nojum.calendar.app

import android.app.Activity
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import java.io.File

/**
 * #105 «گزارش کندی» — on-device jank/freeze recorder (on by default during the debug period, KV perf.rec).
 *  - Main-thread watchdog: Looper message logging marks the start/end of every dispatch (two volatile stores, no allocation by us).
 *    A sampler thread checks every 50 ms ONLY while the activity is resumed; while a dispatch has run > 100 ms it grabs the main
 *    thread's stack (max 4 samples). A dispatch > 100 ms becomes a «block» event: duration, what was dispatched, the stack samples.
 *  - Frame stats per screen: Window.addOnFrameMetricsAvailableListener (frames the system actually drew, delivered on the sampler
 *    thread → no per-vsync callback of ours). Per screen: frames, janky frames (> 1.5 × vsync), worst frame, tap → first-frame time.
 *  - Ring file files/perf_ring.txt (last 200 lines), written on the sampler thread. No network.
 */
object Perf {
    @Volatile var enabled = true
    @Volatile var bgPaused = false
    @Volatile private var startNs = 0L
    @Volatile private var what: String = ""
    private val samples = ArrayList<String>()
    private var th: HandlerThread? = null; private var h: Handler? = null
    @Volatile private var resumed = false
    private var file: File? = null
    private val lines = ArrayDeque<String>()
    private var mainThread: Thread? = null

    // per-screen frame stats (sampler thread)
    @Volatile var screen = "home"
    private var curScreen = ""; private var frames = 0; private var janky = 0; private var worstMs = 0f
    @Volatile private var openAtMs = 0L; @Volatile private var openScreen = ""
    private var frameListener: Any? = null

    fun install(ctx: Context) {
        if (th != null) return
        enabled = try { ctx.getSharedPreferences("nojum", Context.MODE_PRIVATE).getBoolean("perf.rec", false) } catch (_: Throwable) { false }
        file = File(ctx.filesDir, "perf_ring.txt")
        val t = HandlerThread("nj-perf", android.os.Process.THREAD_PRIORITY_BACKGROUND).also { it.start() }; th = t; h = Handler(t.looper)
        mainThread = Looper.getMainLooper().thread
        h?.post { try { file?.takeIf { it.exists() }?.readLines()?.takeLast(200)?.let { lines.addAll(it) } } catch (_: Throwable) {} }
        if (!enabled) return
        Looper.getMainLooper().setMessageLogging { s ->
            if (s.length > 0 && s[0] == '>') { what = s; startNs = System.nanoTime() }
            else { val st = startNs; startNs = 0L; if (st != 0L) { val ms = (System.nanoTime() - st) / 1_000_000L; if (ms > 100) block(ms, what) } }
        }
    }

    private val sampler = object : Runnable { override fun run() {
        val st = startNs
        if (st != 0L && (System.nanoTime() - st) > 100_000_000L) synchronized(samples) { if (samples.size < 4) samples += stack() }
        if (resumed) h?.postDelayed(this, 50)
    } }
    private fun stack(): String = try { (mainThread?.stackTrace ?: emptyArray()).take(14).joinToString(" < ") { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" } } catch (_: Throwable) { "?" }
    private fun block(ms: Long, w: String) {
        val smp = synchronized(samples) { val c = samples.toList(); samples.clear(); c }
        val tgt = w.substringAfter("to ", w).take(120)
        add("BLOCK ${ms}ms screen=$screen bg=${if (bgPaused) "paused" else "on"} msg=$tgt" + smp.withIndex().joinToString("") { " | s${it.index}: ${it.value}" })
    }

    fun onResume(a: Activity) {
        if (!enabled) return; resumed = true; h?.removeCallbacks(sampler); h?.post(sampler)
        if (Build.VERSION.SDK_INT >= 24 && frameListener == null) try {
            val l = android.view.Window.OnFrameMetricsAvailableListener { _, m, _ ->
                val tot = m.getMetric(android.view.FrameMetrics.TOTAL_DURATION) / 1e6f
                val sc = screen
                if (sc != curScreen) { flush(); curScreen = sc }
                frames++; if (tot > vsyncMs * 1.5f) janky++; if (tot > worstMs) worstMs = tot
                if (openScreen == sc && openAtMs != 0L) { add("OPEN screen=$sc tap→first-frame=${System.currentTimeMillis() - openAtMs}ms frame=${"%.1f".format(tot)}ms"); openAtMs = 0L }
            }
            a.window.addOnFrameMetricsAvailableListener(l, h); frameListener = l
            vsyncMs = 1000f / (try { a.display?.refreshRate } catch (_: Throwable) { null } ?: 60f)
        } catch (_: Throwable) {}
    }
    @Volatile private var vsyncMs = 16.7f
    fun onPause(a: Activity) {
        resumed = false; h?.removeCallbacks(sampler)
        if (Build.VERSION.SDK_INT >= 24) try { (frameListener as? android.view.Window.OnFrameMetricsAvailableListener)?.let { a.window.removeOnFrameMetricsAvailableListener(it) } } catch (_: Throwable) {}
        frameListener = null; h?.post { flush() }
    }
    /** Called on the UI thread from UiHostView.onDraw with the screen being drawn (cheap string compare). */
    fun screenNow(name: String, lastTouch: Long) { if (name != screen) { screen = name; openScreen = name; openAtMs = lastTouch } }
    private fun flush() {
        if (frames > 0) add("FRAMES screen=$curScreen n=$frames janky=$janky (${janky * 100 / frames}%) worst=${"%.0f".format(worstMs)}ms vsync=${"%.1f".format(vsyncMs)}ms")
        frames = 0; janky = 0; worstMs = 0f
    }
    private fun add(l: String) { val line = "${java.text.SimpleDateFormat("MM-dd HH:mm:ss", java.util.Locale.US).format(java.util.Date())} $l"
        h?.post { lines.addLast(line); while (lines.size > 200) lines.removeFirst()
            try { file?.writeText(lines.joinToString("\n")) } catch (_: Throwable) {} } }

    /** Header (device, version) + the last [n] events, newest first. */
    fun report(ctx: Context, n: Int = 20): String {
        val v = try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName } catch (_: Throwable) { "?" }
        val ev = (try { file?.takeIf { it.exists() }?.readLines() } catch (_: Throwable) { null } ?: emptyList()).takeLast(n).reversed()
        return "Nojum $v · ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n" +
            "recorder ${if (enabled) "on" else "off"} · background ${if (bgPaused) "paused" else "running"}\n\n" +
            (if (ev.isEmpty()) "هنوز رویدادی ثبت نشده است." else ev.joinToString("\n\n"))
    }
    fun show(a: Activity) {
        val txt = report(a)
        val tv = android.widget.TextView(a).apply { text = txt; textSize = 11f; setTextIsSelectable(true); setPadding(32, 24, 32, 24); textDirection = android.view.View.TEXT_DIRECTION_LTR }
        val sv = android.widget.ScrollView(a).apply { addView(tv) }
        android.app.AlertDialog.Builder(a).setTitle("گزارش کندی (۲۰ رویداد آخر)").setView(sv)
            .setPositiveButton("اشتراک") { _, _ -> a.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                .putExtra(android.content.Intent.EXTRA_SUBJECT, "Nojum گزارش کندی").putExtra(android.content.Intent.EXTRA_TEXT, report(a, 200)), "ارسال گزارش کندی")) }
            .setNegativeButton("بستن", null).show()
    }
}
