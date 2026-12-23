package ir.nojum.calendar.app

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import ir.nojum.calendar.gfx.ui.*

/** SharedPreferences-backed [KV]. */
class AndroidKV(ctx: Context) : KV {
    val sp: SharedPreferences = ctx.getSharedPreferences("nojum", Context.MODE_PRIVATE)
    override fun str(k: String, def: String) = sp.getString(k, def) ?: def
    override fun int(k: String, def: Int) = sp.getInt(k, def)
    override fun float(k: String, def: Float) = sp.getFloat(k, def)
    override fun bool(k: String, def: Boolean) = sp.getBoolean(k, def)
    override fun put(k: String, v: Any?) {
        // #100: writing an unchanged value (pages restoring their state on open) no longer schedules a full widgets/notifications refresh
        val same = try { if (!sp.contains(k)) v == null else when (v) { is Int -> sp.getInt(k, 0) == v; is Float -> sp.getFloat(k, 0f) == v; is Double -> sp.getFloat(k, 0f) == v.toFloat()
            is Boolean -> sp.getBoolean(k, false) == v; is Long -> sp.getLong(k, 0L) == v; is String -> sp.getString(k, null) == v; else -> false } } catch (_: Throwable) { false }
        if (same) return
        val e = sp.edit()
        when (v) { null -> e.remove(k); is Int -> e.putInt(k, v); is Float -> e.putFloat(k, v); is Double -> e.putFloat(k, v.toFloat()); is Boolean -> e.putBoolean(k, v); is Long -> e.putLong(k, v); else -> e.putString(k, v.toString()) }
        e.apply()
        SettingsSync.changed(k)
    }
    override fun keys(): Set<String> = sp.all.keys.toSet()
    override fun raw(k: String): Any? = sp.all[k]
}

/**
 * Hosts a pure-Kotlin [UiSurface] (the app or a scene HUD) in a View: draws through [AndroidG2] in dp,
 * converts touches to dp, and keeps redrawing via postInvalidateOnAnimation while anything animates
 * (vsync-locked, i.e. 120 Hz on the test phone).
 */
@SuppressLint("ViewConstructor")
class UiHostView(ctx: Context, var surface: UiSurface, private val transparent: Boolean = false) : View(ctx) {
    private val density = resources.displayMetrics.density
    private var g: AndroidG2? = null
    private var lastFrame = 0L
    private var topInset = 24f; private var bottomInset = 16f
    var alwaysAnimate = false
    /** v12.3 (#136): height (dp) of the native search bar pinned under the status bar while the phone keyboard is in use. */
    var extraTop = 0f
    /** v10: called after every UI frame (wakes the render-thread backdrop). */
    var onFrame: (() -> Unit)? = null
    private var psAt = 0L; private var powerSave = false

    init { isFocusable = true; isHapticFeedbackEnabled = true; Ui.lastTouch = System.currentTimeMillis(); if (!transparent) Ui.poke = { postInvalidate() } }

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        if (Build.VERSION.SDK_INT >= 30) {
            val i = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            topInset = i.top / density; bottomInset = i.bottom / density
        } else { @Suppress("DEPRECATION") run { topInset = insets.systemWindowInsetTop / density; bottomInset = insets.systemWindowInsetBottom / density } }
        // v12.0.11 (bug 16): rounded display corners — keep the top title and the bottom bar out of the curve: at least the depth
        // where a 45° ray meets the corner arc (r·(1−1/√2) ≈ 0.29 r). Android 12+ reports the real corner radii.
        if (Build.VERSION.SDK_INT >= 31) try {
            val rt = maxOf(insets.getRoundedCorner(android.view.RoundedCorner.POSITION_TOP_LEFT)?.radius ?: 0, insets.getRoundedCorner(android.view.RoundedCorner.POSITION_TOP_RIGHT)?.radius ?: 0)
            val rb = maxOf(insets.getRoundedCorner(android.view.RoundedCorner.POSITION_BOTTOM_LEFT)?.radius ?: 0, insets.getRoundedCorner(android.view.RoundedCorner.POSITION_BOTTOM_RIGHT)?.radius ?: 0)
            topInset = maxOf(topInset, rt * .29f / density); bottomInset = maxOf(bottomInset, rb * .29f / density)
        } catch (_: Throwable) {}
        relayout(); return insets
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { relayout() }
    /** v12.0.3: never trust a single inset source — One UI sometimes delivers no (or a late) onApplyWindowInsets, which left the
     *  24 dp default and let scrolled titles slide under the clock/VPN icons. Take the largest of the dispatched inset, the root
     *  window insets and the platform status_bar_height resource. */
    private fun safeTop(): Float {
        var t = topInset
        try { if (Build.VERSION.SDK_INT >= 30) rootWindowInsets?.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())?.let { t = maxOf(t, it.top / density) }
              else @Suppress("DEPRECATION") rootWindowInsets?.let { t = maxOf(t, it.systemWindowInsetTop / density) } } catch (_: Throwable) {}
        try { val id = resources.getIdentifier("status_bar_height", "dimen", "android"); if (id != 0) t = maxOf(t, resources.getDimensionPixelSize(id) / density) } catch (_: Throwable) {}
        return t
    }
    fun relayout() { if (width > 0) { ensureG(); Measure.g = g; surface.layout(width / density, height / density, (if (transparent) topInset else safeTop()) + extraTop, if (extraTop > 0f) 8f else bottomInset); invalidate() } }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); requestApplyInsets(); post { relayout() } }
    private fun ensureG() { val c = g; if (c == null || c.width != width / density || c.height != height / density) g = AndroidG2(context, Canvas(), density, width / density, height / density) }

    override fun onDraw(canvas: Canvas) {
        val now = System.currentTimeMillis()
        // v9: frame-time-independent step snapped to whole vsync intervals (removes jitter from late timestamps), clamped after pauses
        val hz = try { display?.refreshRate ?: 60f } catch (_: Throwable) { 60f }
        val raw = if (lastFrame == 0L) 1f / hz else (now - lastFrame) / 1000f
        // v12.0.11 (item 40a): a stalled frame (page build, GC) advances animations by at most 2 vsyncs — springs slow down for a
        // moment instead of jumping ahead (the «jump» at the start of section / page transitions).
        Ui.dt = (Math.max(1, Math.round(raw * hz)) / hz).coerceIn(1f / 240f, minOf(1f / 20f, 2f / hz)); lastFrame = now; Ui.now = now
        Ui.needFrame = false
        Ui.needAmbient = false
        Ui.needSecond = false
        Ui.needParticles = false; Ui.needMotion = false; Ui.needHero = false
        val cur = g
        val gg = if (cur != null && cur.width == width / density && cur.height == height / density) cur.also { it.canvas = canvas } else AndroidG2(context, canvas, density, width / density, height / density)
        g = gg; Measure.g = gg
        canvas.save(); canvas.scale(density, density)
        surface.draw(gg)
        canvas.restore()
        // v9: weather particles fade out (still moving) after 20 s without touch or in battery saver, then stop; a touch fades them back in
        if (now - psAt > 5000L) { psAt = now; powerSave = try { (context.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager).isPowerSaveMode } catch (_: Throwable) { false } }
        if (!SeasonFx.external) SeasonFx.target = if (powerSave || Ui.reduceMotion || now - Ui.lastTouch > 20_000L) 0f else 1f
        onFrame?.invoke()
        // v13.1.1 battery: an always-animating host (2D sky fallback, full-screen adhan) runs at ≤ 30 fps and stops 60 s after the last touch
        if (Ui.needFrame) postInvalidateOnAnimation()
        else if (alwaysAnimate && !Ui.reduceMotion && now - Ui.lastTouch < 60_000L) postInvalidateDelayed(33L)
        // v13.1.4 (owner): the home hero scene animates while it is drawn — no idle stop, also in lite; ≤ 30 fps, 15 in battery saver.
        // It pauses by itself: a hidden window posts nothing (postInvalidateDelayed below), MainActivity.onPause clears
        // OccasionFx.visible, and a scrolled-away hero is not drawn, so it does not ask again.
        else if (Ui.needHero && ir.nojum.calendar.gfx.ui.occasion.OccasionFx.frameIntervalMs > 0L) { postInvalidateDelayed(ir.nojum.calendar.gfx.ui.occasion.OccasionFx.frameIntervalMs); lastFrame = 0L }
        else if (Ui.needAmbient) {
            // background-only motion: 30 fps while the user is active, 1 fps when idle or in lite mode (clocks still tick)
            // v7 battery: ambient motion is capped (Settings › performance), slows to 1 fps after 25 s without touch and stops
            // completely after 2 min (minute-level content is refreshed by the 60 s keep-alive) until the next touch.
            val idleMs = now - Ui.lastTouch
            // v8: battery saver (Samsung / Xiaomi / Android) → ambient motion at most 1 fps and stops after 10 s idle
            // v12.2 battery («no redraw when idle»): ambient motion runs only while the user is interacting; after 10 s without a touch
            // (immediately in battery saver / lite) the view stops redrawing entirely. Minute-level content is refreshed by the single
            // minute-boundary invalidate in MainActivity's ticker; a touch restarts the motion.
            // v13.1.1: weather particles are exempt from the 10 s idle stop: they keep ≤ 30 fps until the 20 s fade-out above has finished
            // (SeasonFx.draw stops asking for frames at fade 0), so rain never freezes mid-air
            // v13.1.2: «پویانمایی» loops (Ui.needMotion) run in lite too and carry their own 20 s idle stop (Motion.live)
            val stop = powerSave || Ui.saver || (Ui.lite && !Ui.needParticles && !Ui.needMotion) || Ui.reduceMotion || (Ui.idleStopMs > 0 && idleMs > Ui.idleStopMs && !Ui.needParticles && !(Ui.needMotion && idleMs < 20_000L))
            if (!stop) postInvalidateDelayed(1000L / Ui.ambientFps.coerceIn(5, 30)) /* #83: ≤ 30 fps (hard cap) */
            else if (Ui.needSecond) postInvalidateDelayed(1005L - now % 1000L)
            lastFrame = 0L
        } else { if (Ui.needSecond) postInvalidateDelayed(1005L - now % 1000L); lastFrame = 0L }   // v12.4: clocks tick at 1 Hz, also in lite
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        val t = when (ev.actionMasked) { MotionEvent.ACTION_DOWN -> Ev.DOWN; MotionEvent.ACTION_MOVE -> Ev.MOVE; MotionEvent.ACTION_UP -> Ev.UP; MotionEvent.ACTION_CANCEL -> Ev.CANCEL; else -> return true }
        if (ev.pointerCount > 1 && transparent) return false
        Ui.lastTouch = System.currentTimeMillis()
        val handled = surface.touch(TouchEvent(t, ev.x / density, ev.y / density, ev.eventTime))
        postInvalidateOnAnimation(); onFrame?.invoke()
        return if (transparent) handled else true
    }

    fun haptic() { performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }

    /** v12.0.6 battery: no frame loop at all while the window is not visible (screen off, app in background, another
     *  activity on top). The pending ambient re-draw is dropped; becoming visible again redraws once and the loop restarts
     *  only if the content asks for it. */
    private var shown = true
    override fun onWindowVisibilityChanged(v: Int) { super.onWindowVisibilityChanged(v); shown = v == VISIBLE
        if (shown) { Ui.lastTouch = System.currentTimeMillis(); postInvalidateOnAnimation() } }
    override fun postInvalidateDelayed(delayMilliseconds: Long) { if (shown) super.postInvalidateDelayed(delayMilliseconds) }
    override fun postInvalidateOnAnimation() { if (shown) super.postInvalidateOnAnimation() }
}

/** #87: a setting that affects widgets / notifications applies at once (debounced 1.2 s, at most one refresh per 3 s), not on the next app start. */
object SettingsSync {
    @Volatile var ctx: Context? = null
    private val h by lazy { android.os.Handler(android.os.Looper.getMainLooper()) }
    private var last = 0L
    private val PREFIX = listOf("widget.", "wcfg.", "notif.", "n12.", "n13.", "n14.", "n6.", "n8.", "nt.", "fmt.", "sec.", "ui.", "theme", "digits", "place.", "prayer", "adhan.", "hijri", "font", "icon", "status", "astral", "dyn", "w9.", "cal.", "tz.", "sal.", "ayat", "todo.", "personal", "rem", "fx.", "sec.", "astro", "qamar", "hour", "saad", "occ", "lang", "num", "week")
    private val run = Runnable { val c = ctx ?: return@Runnable; last = System.currentTimeMillis()
        Thread { try { NjApp.warmUpBlocking(c); Notifier.refreshAll(c, "settings") } catch (t: Throwable) { android.util.Log.w(NjApp.TAG, "settings sync", t) } }.start() }
    /** v13.1 instant apply: keys that change what the app itself shows → the open screens restyle on the next frame (debounced
     *  120 ms, coalesced); the notification + widgets follow 250 ms later (was 1.2–3 s). */
    private val UI_PREFIX = listOf("ui.", "theme", "font", "cal.", "fmt.", "digits", "num", "week", "fx.", "home", "src.", "astral", "prayer", "hijri", "place.",
        "lang", "terms", "quran", "hol.", "dot.", "tz.", "occ", "saad", "astro", "earth.", "graphics", "input.", "wk")
    @Volatile var onUi: (() -> Unit)? = null
    @Volatile var applying = false
    private val runUi = Runnable { val f = onUi ?: return@Runnable; applying = true; try { f() } catch (t: Throwable) { android.util.Log.w(NjApp.TAG, "live apply", t) } finally { applying = false } }
    fun changed(k: String) {
        if (!applying && UI_PREFIX.any { k.startsWith(it) }) { h.removeCallbacks(runUi); h.postDelayed(runUi, 120L) }   // one-shot debounce on a settings change, not a loop
        // review 1-L11: n8.wx* / n8.fx* are fetched DATA (hourly weather, currency), not settings — the weather job redraws its own
        // widget and the notification line; a data write must not run a full refreshAll (all widgets, alarm re-plan, icon, jobs)
        if (k.startsWith("n8.wx") || k.startsWith("n8.fx")) return
        if (ctx == null || PREFIX.none { k.startsWith(it) }) return
        h.removeCallbacks(run); h.postDelayed(run, maxOf(250L, 600L - (System.currentTimeMillis() - last)))
    }
}
