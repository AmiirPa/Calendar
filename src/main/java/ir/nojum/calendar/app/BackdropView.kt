package ir.nojum.calendar.app

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.SurfaceTexture
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import android.util.Log
import android.view.Choreographer
import android.view.Surface
import android.view.TextureView
import ir.nojum.calendar.gfx.ui.*

/**
 * v10 (P0 hang fix): the app backdrop — clean wash or astral nebula/stars — and the seasonal rain/snow/leaf/petal particles are
 * rendered on a dedicated render thread into this TextureView, which sits BEHIND the transparent [UiHostView].
 *
 * Root cause of the v9 hang (code analysis, not reproduced on a device): SeasonFx.draw() called Ui.frame() on every frame, so while
 * particles were visible the WHOLE UI tree (every card, text layout and chart) was re-rendered at 120 Hz on the main thread. Any
 * page whose draw took longer than one vsync saturated the main thread: input and layout starved ("whole app hangs"), the
 * particles stepped with late, clamped dt ("freeze / stutter"). Now:
 *  - the particle simulation + drawing run on "nj-backdrop" (THREAD_PRIORITY_DISPLAY) driven by that thread's own Choreographer
 *    (vsync frameTimeNanos), so the UI thread only redraws when the UI itself changes;
 *  - the Surface asks for 120 Hz (Surface.setFrameRate, API 30+);
 *  - a frame-time watchdog: > 32 ms three frames in a row → particle count cut to 40 %; still slow → particles off for the session
 *    (fade-out) and the event is logged (SeasonFx.watchLog, shown in Settings › diagnostics);
 *  - the thread stops when the activity pauses, the backdrop is static, or nothing animates; [wake] restarts it.
 * Private shader/layer caches ([AndroidG2.isolated]) mean the two threads never share a cache map or a bitmap.
 */
@SuppressLint("ViewConstructor")
class BackdropView(ctx: Context, private val app: NojumApp) : TextureView(ctx), TextureView.SurfaceTextureListener {
    private val density = resources.displayMetrics.density
    private var thread: HandlerThread? = null
    private var handler: Handler? = null
    private var surface: Surface? = null
    @Volatile private var w = 0; @Volatile private var h = 0
    @Volatile private var running = false
    @Volatile private var scheduled = false
    @Volatile private var resumed = true
    private var lastNs = 0L
    private var g: AndroidG2? = null
    private var psAt = 0L; private var powerSave = false
    private var lastAmbient = 0L

    init { surfaceTextureListener = this; isOpaque = true }

    override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
        w = width; h = height
        val t = HandlerThread("nj-backdrop", Process.THREAD_PRIORITY_DISPLAY).also { it.start() }
        thread = t; val hd = Handler(t.looper); handler = hd
        hd.post {
            val s = Surface(st); surface = s
            if (Build.VERSION.SDK_INT >= 30) try { s.setFrameRate(120f, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT) } catch (_: Throwable) {}
            running = true; render(System.nanoTime()); schedule()
        }
    }
    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) { w = width; h = height; g = null; wake() }
    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
        running = false
        val hd = handler; val t = thread
        hd?.post { try { surface?.release() } catch (_: Throwable) {}; surface = null; g = null }
        t?.quitSafely(); try { t?.join(300) } catch (_: Throwable) {}
        thread = null; handler = null
        return true
    }
    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}

    fun onPause() { resumed = false }
    fun onResume() { resumed = true; lastNs = 0L; wake() }
    /** Called from the UI thread (touch, theme change): makes sure the loop runs. Cheap when it already does. */
    fun wake() { if (!running || scheduled || posted) return; posted = true
        handler?.post { posted = false; if (!scheduled) { if (key() != lastKey) render(System.nanoTime()); schedule() } } }
    @Volatile private var posted = false
    private var lastKey = ""
    /** What the static backdrop depends on: palette, light/dark, size and (astral parallax) the scroll position. */
    private fun key() = Theme.paletteKey + "|" + Theme.isLight + "|" + w + "x" + h + "|" + (if (Theme.clean) 0 else app.backdropScroll.toInt())

    private val cb = Choreographer.FrameCallback { ns -> scheduled = false; if (running && resumed) { render(ns); schedule() } }

    /** Decides whether another vsync is needed (render thread only). */
    private fun schedule() {
        if (!running || !resumed || scheduled) return
        val now = System.currentTimeMillis()
        // #105: a tool page is open → the backdrop keeps its last frame (static) until the page closes (UiHostView.onFrame → wake());
        // lite → static bitmap (one frame per wake, no particles); particles capped at ≤ 30 fps (were every vsync = 120 Hz on the test phone).
        if (app.currentFeature != null || Ui.lite) { Perf.bgPaused = true; return }
        Perf.bgPaused = false
        val particles = SeasonFx.active || (SeasonFx.season() >= 0 && SeasonFx.level < 2 && SeasonFx.target > 0f && !SeasonFx.sessionOff)
        val ambient = !Theme.clean && !Theme.isLight && Theme.animIntensity > .01f
        when {
            // v12.2 battery: both kinds of motion stop completely after 10 s without a touch (wake() restarts them)
            particles -> { if (now - Ui.lastTouch > 10_000L) return; scheduled = true; Choreographer.getInstance().postFrameCallbackDelayed(cb, 33L) }   /* ≤ 30 fps */
            ambient -> { if (now - Ui.lastTouch > 10_000L) return; scheduled = true; Choreographer.getInstance().postFrameCallbackDelayed(cb, 33L) }
            else -> {}  // static backdrop: nothing to do until wake()
        }
    }

    private fun render(ns: Long) {
        val s = surface ?: return; if (w <= 0 || h <= 0) return
        val now = System.currentTimeMillis(); lastKey = key()
        if (now - psAt > 5000L) { psAt = now; powerSave = try { (context.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager).isPowerSaveMode } catch (_: Throwable) { false } }
        SeasonFx.target = if (SeasonFx.sessionOff || powerSave || now - Ui.lastTouch > 20_000L) 0f else 1f
        val dt = if (lastNs == 0L) 1f / 120f else ((ns - lastNs) / 1e9f).coerceIn(1f / 240f, 1f / 15f); lastNs = ns
        val t0 = SystemClock.elapsedRealtimeNanos()
        var c: Canvas? = null
        try {
            c = if (Build.VERSION.SDK_INT >= 26) s.lockHardwareCanvas() else s.lockCanvas(null)
            val dw = w / density; val dh = h / density
            val gg = g?.takeIf { it.width == dw && it.height == dh }?.also { it.canvas = c } ?: AndroidG2(context, c, density, dw, dh, isolated = true).also { g = it }
            c.save(); c.scale(density, density)
            val gx: G2 = if (Theme.isLight) LightAdapt(gg) else gg
            app.bg.draw(gx, dw, dh, app.backdropScroll, now, dt, rt = true)
            c.restore()
        } catch (t: Throwable) { Log.w(NjApp.TAG, "backdrop", t); SeasonFx.sessionOff = true }
        finally { if (c != null) try { s.unlockCanvasAndPost(c) } catch (_: Throwable) {} }
        SeasonFx.reportFrame((SystemClock.elapsedRealtimeNanos() - t0) / 1e6f, now)
    }
}
