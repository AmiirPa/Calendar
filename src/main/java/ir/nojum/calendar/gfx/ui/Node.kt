package ir.nojum.calendar.gfx.ui

import kotlin.math.abs
import kotlin.math.exp

/** Frame clock + redraw requests shared by the whole toolkit. The host sets [now]/[dt] every frame. */
object Ui {
    var now = 0L          // ms
    /** v12.4 (review N-M1): animation clock in seconds relative to the process start. `epochMs / 1000f` is ~1.8e9 and a Float
     *  only resolves 128 s there, so every `now / 1000f` animation was frozen. Subtract first (Long), then convert; wraps every 11.5 days. */
    private val secBase = System.currentTimeMillis()
    fun sec(ms: Long = now): Float = (((ms - secBase) % 1_000_000_000L) / 1000.0).toFloat()
    var dt = 16f / 1000f  // seconds since previous frame (8.3ms at 120Hz)
    var needFrame = false
    /** Background-only animation (twinkle, clock hands): redrawn at a capped rate instead of every vsync. */
    var needAmbient = false
    /** v13.1.1: weather particles were drawn in this frame (lets the lite host keep its ≤ 30 fps ambient loop for them only). */
    @JvmStatic var needParticles = false
    /** v13.1.2: a [Motion] loop asked for an ambient frame this frame (host: allowed in lite, stops 20 s after the last touch). */
    @JvmStatic var needMotion = false
    /** Lite mode (v12.4: ON by default): no glow/blur/shadow/gradients, flat static backdrop drawn by the UI view itself (no backdrop
     *  render thread), static occasion banner, no ambient motion. Clocks still tick through [second]. */
    @JvmStatic var lite = true
    /** A clock face wants one redraw at the next second boundary (honoured in lite mode too, unlike [ambient]). */
    var needSecond = false
    var lastTouch = 0L
    /** v13.1.6: screen bounds (x, y, w, h dp) of the node the last tap ended on and when ([Ui.now]) — origin of a page's container transform. */
    @JvmStatic val tapRect = FloatArray(4); @JvmStatic var tapAt = Long.MIN_VALUE / 2
    /** Current scroll velocity of the active scroll view (dp/s); heavy decor may simplify while it is high. */
    @JvmStatic var scrollVel = 0f
    /** A child that pans (planetarium, maps) sets this while the finger is down so scroll containers don't steal the drag. */
    @JvmStatic var holdScroll = false
    /** review 2-M1: true while a finger is down (set by the touch router); a card under the finger never serves its cached layer. */
    @JvmStatic var pointerDown = false
    /** 13.2.1: when the finger went down ([Ui.now]) and whether a scroll container took the gesture over (a card under the finger
     *  then keeps serving what it showed — no live/cached switch at the start of every scroll). */
    @JvmStatic var downAt = 0L
    @JvmStatic var gestureStolen = false
    /** 13.2.1 (user request): no animation in the app UI outside the astronomy scenes — springs, fades, glides and transitions jump to
     *  their end state in the same frame. Astronomy pages and GL scenes keep their own motion (they do not use these helpers). */
    const val uiMotion = false
    /** 13.2.1: worker results (day data, Moon phases, renders) mark cached layers stale through ONE coalesced bump at the start of
     *  the next frame, instead of one global invalidation per finished job (several re-raster cycles in a row while scrolling). */
    @Volatile @JvmStatic var genPending = false
    @JvmStatic fun dataChanged() { genPending = true; needFrame = true; poke?.invoke() }
    /** Called by the surface at the start of a frame (UI thread). */
    @JvmStatic fun applyPendingGen() { if (genPending) { genPending = false; cacheGen++ } }
    /** review M6: held weakly — a recreated or destroyed MainActivity is no longer kept alive (with its view and bitmap graph) by this
     *  static. The live host is strongly referenced by the framework and by its NojumApp, so the reference never vanishes early. */
    private var hostRef: java.lang.ref.WeakReference<UiHost>? = null
    var host: UiHost? get() = hostRef?.get(); set(v) { hostRef = if (v == null) null else java.lang.ref.WeakReference(v) }
    /** The main app surface (weak, M6): set by [NojumApp] when it is created; read by [UiState], [canGoBack] and accessibility. */
    private var appRef: java.lang.ref.WeakReference<NojumApp>? = null
    @JvmStatic var app: NojumApp? get() = appRef?.get(); set(v) { appRef = if (v == null) null else java.lang.ref.WeakReference(v) }
    /** review H3: horizontal safe-area insets in dp (system bars + display cutout, e.g. the side navigation bar in landscape and a
     *  side punch-hole). Set by the host / [HostBridge] before it calls [UiSurface.layout]; the app lays content out between them. */
    @JvmStatic @Volatile var insetL = 0f
    @JvmStatic @Volatile var insetR = 0f
    /** review M1: true while a back gesture has something to do inside the app (a dialog / sheet, a page, or a tab other than the
     *  first). The host registers its predictive-back callback only while this is true, so at the root the system plays its own
     *  back-to-home animation. */
    @JvmStatic fun canGoBack(): Boolean = app?.canGoBack() ?: false
    /** Called (UI thread) whenever [canGoBack] changes; the host toggles its OnBackInvokedCallback from it. */
    @JvmStatic var onBackStateChanged: ((Boolean) -> Unit)? = null
    /** Counts redraw requests; a node whose draw adds none is static and may be served from a cached layer. */
    @JvmStatic var reqCount = 0L
    /** Bumped on every touch release and content rebuild: cached card layers are re-rendered. */
    @JvmStatic var cacheGen = 0
    /** Set while drawing into a cached layer (no nested caching). */
    @JvmStatic var inCache = false
    /** Render cache for static cards (Settings › performance). */
    @JvmStatic var renderCache = true
    /** v7 battery: ambient (decorative) frame rate and idle stop delay (0 = never stop). */
    @JvmStatic var ambientFps = 30   // v13.1.1 battery: ambient scenes ≤ 30 fps (time-based), stopped after idle / off-screen; 15 with «حرکت کم»
    /** v12.3 (redesign §6): reduce motion — springs and fades jump to their end state; ambient motion off. Settings or the
     *  phone's «remove animations» (animator duration scale 0, set by the host in [systemReduceMotion]). */
    @JvmStatic var reduceMotion = false
    @JvmStatic var systemReduceMotion = false
    /** v13.1 battery saver: static scenes, no ambient animation. [systemPowerSave] is the phone's battery saver (host);
     *  Settings «ui.saver»: 0 follow the phone, 1 always, 2 never → [saver]. */
    @JvmStatic var systemPowerSave = false
    @JvmStatic var saver = false
    /** v13: device pixels per dp (set by the backend) — sizes the off-thread globe renders. */
    @JvmStatic var pxPerDp = 2.75f
    @JvmStatic var idleStopMs = 10_000L   // v12.2 battery: was 2 min
    /** v12.0.11 (item 40b): scroll animation style, Settings › ظاهر › «انیمیشن پیمایش» (applies on the next frame, every page):
     *  0 standard (hard stop + edge glow), 1 stretch overscroll (Android 12+), 2 bounce / spring (iOS-like rubber band),
     *  3 fade-in items, 4 scale / parallax cards, 5 none (no overscroll, no item effects — weak phones / battery). */
    @JvmStatic var scrollFx = 0
    /** Set by the ScrollView being drawn: the node whose children get the per-item effect, its screen y origin and the viewport. */
    @JvmStatic var fxList: Node? = null
    @JvmStatic var fxTop = 0f
    @JvmStatic var fxH = 0f
    @JvmStatic var fxInset = 0f
    fun frame() { needFrame = true; reqCount++; trace?.invoke(true) }
    fun ambient() { needAmbient = true; reqCount++; trace?.invoke(false) }
    /** v13.1.5: the occasion hero on an occasion day wants continuous motion (≤ 30 fps) while it is drawn. Honoured in lite mode;
     *  the host drops it in battery saver / reduce motion, when the window is hidden and after [sceneIdleMs] without a touch.
     *  Nothing requests it when the hero is scrolled off-screen or covered (it is not drawn then). */
    @JvmStatic var needScene = false
    @JvmStatic var sceneIdleMs = 300_000L
    fun scene() { needScene = true; reqCount++; trace?.invoke(false) }
    /** v12.4: 1 Hz redraw for second hands / live clocks — cheaper than a vsync loop and kept in lite mode. */
    fun second() { needSecond = true; trace?.invoke(false) }
    /** Debug/perf hook (JVM perf harness): called on every redraw request. Null in the app. */
    @JvmStatic var trace: ((Boolean) -> Unit)? = null
    /** review 3-H2/3-M1: a painter that throws no longer closes the app — the error is logged by the host and the card stays blank. */
    @JvmStatic var onPaintError: ((Throwable) -> Unit)? = null
    /** review 1-H1: paragraph alignment (Settings › جهت متن): 0 auto, 1 right, 2 centre, 3 left. */
    @JvmStatic @Volatile var paraAlign = 0
    /** Wakes the render loop from a worker thread (set by the Android host view). */
    @JvmStatic var poke: (() -> Unit)? = null
    fun haptic() { host?.haptic() }
}

/** review M6: a weakly held property (`private var app: NojumApp? by Weak()`) for long-lived objects that must not pin a page,
 *  the app or its Activity after the activity is recreated. */
class Weak<T : Any>(init: T? = null) {
    private var r: java.lang.ref.WeakReference<T>? = init?.let { java.lang.ref.WeakReference(it) }
    operator fun getValue(thisRef: Any?, p: kotlin.reflect.KProperty<*>): T? = r?.get()
    operator fun setValue(thisRef: Any?, p: kotlin.reflect.KProperty<*>, v: T?) { r = if (v == null) null else java.lang.ref.WeakReference(v) }
}

/** Services the platform provides to the pure UI (Android Activity or JVM harness). */
interface UiHost {
    val settings: Settings
    fun haptic() {}
    /** Starts the system file picker for a .ttf/.otf; result arrives via App.onFontPicked. */
    fun pickFont() {}
    fun resetFont() {}
    /** Imported fonts: (stored file name, display name). */
    fun listFonts(): List<Pair<String, String>> = emptyList()
    fun selectFont(file: String) {}
    fun deleteFont(file: String) {}
    /** Re-schedules every alarm (scorpio, planetary hours, prayer) and refreshes notification + widgets. */
    fun rescheduleAlerts() { refreshNotification() }
    fun applyFont() {}
    /** Opens a full-screen OpenGL scene: "solar", "moon", "earth", "sky". */
    fun openScene(id: String) {}
    /** Shows the system POST_NOTIFICATIONS prompt (only ever called from a user action: a notification switch turned on, or
     *  the button on [NotifHint]'s in-page card — never on launch/resume, see LaunchPolicy). */
    fun requestNotificationPermission() {}
    /** True when a notification feature needs POST_NOTIFICATIONS and it is not granted (Android 13+). */
    fun notificationPermissionMissing(): Boolean = false
    fun requestExactAlarm() {}
    fun exactAlarmAllowed(): Boolean = true
    fun refreshNotification() {}
    fun toast(s: String) {}
    fun back() {}
    /** Platform actions by name (pickAdhan, testAdhan, stopAdhan, notifSettings, channel:<id>, battery, iconMode). Returns false when unsupported. */
    fun action(name: String, arg: String = ""): Boolean = false
}

/** Something a platform view can host: the main app or a 3D scene HUD. Sizes in dp. */
interface UiSurface {
    fun layout(wDp: Float, hDp: Float, top: Float, bottom: Float)
    fun draw(g: G2)
    fun touch(e: TouchEvent): Boolean
    fun back(): Boolean
}

enum class Ev { DOWN, MOVE, UP, CANCEL }
class TouchEvent(val type: Ev, val x: Float, val y: Float, val time: Long)

/** Critically-damped spring for buttery 120 Hz motion. */
class Spring(var value: Float, var stiffness: Float = 220f, var damping: Float = 26f) {
    var target = value
    var vel = 0f
    fun step(): Float {
        if (Ui.reduceMotion || !Ui.uiMotion) { value = target; vel = 0f; return value }
        val dt = Ui.dt.coerceAtMost(0.05f)
        if (abs(target - value) < 0.0005f && abs(vel) < 0.0005f) { value = target; vel = 0f; return value }
        // semi-implicit Euler, sub-stepped for stability
        var t = dt; while (t > 0f) { val h = minOf(t, 1f / 240f); val a = stiffness * (target - value) - damping * vel; vel += a * h; value += vel * h; t -= h }
        Ui.frame(); return value
    }
    fun snap(v: Float) { value = v; target = v; vel = 0f }
}

/** Exponential approach (for simple fades). */
fun approach(cur: Float, target: Float, rate: Float = 14f): Float {
    if (Ui.reduceMotion || !Ui.uiMotion || abs(cur - target) < 0.002f) return target
    Ui.frame(); return target + (cur - target) * exp(-rate * Ui.dt)
}

fun easeOutCubic(t: Float) = 1 - (1 - t).let { it * it * it }
fun easeInOut(t: Float) = if (t < .5f) 4 * t * t * t else 1 - (-2 * t + 2).let { it * it * it } / 2

/**
 * Base of the custom-drawn view tree. Positions are relative to the parent's content origin, in dp.
 * Layout is single-pass: parent calls measure(width) which returns the height.
 */
abstract class Node {
    var x = 0f; var y = 0f; var w = 0f; var h = 0f
    var visible = true
    open val kids: List<Node> get() = emptyList()
    /** Content scroll offset applied to children (ScrollView). */
    open val scrollY: Float get() = 0f
    open fun measure(width: Float): Float { w = width; return h }
    abstract fun draw(g: G2)
    /** Return true to become the touch target for this gesture. Coordinates are local. */
    open fun onTouch(e: TouchEvent): Boolean = false
    /** Ancestors may steal an in-progress gesture (scrolling). */
    open fun intercept(e: TouchEvent): Boolean = false
    /** Called on every node under the finger at DOWN (before targeting), so scroll containers can track the gesture start. */
    open fun preDown(e: TouchEvent) {}
    fun hit(px: Float, py: Float) = px >= 0 && py >= 0 && px <= w && py <= h

    // ---- review H2: accessibility semantics (see Semantics.kt)
    /** Spoken label that replaces whatever the node would describe itself as (set by page code for icon-only controls). */
    var a11yLabel: String? = null
    /** Text this node contributes when an ancestor merges its subtree into one label (a tappable card); null = describe generically. */
    open fun semText(): String? = null
    /** Describes this node to [o] in local coordinates. Return true when the subtree is covered (children are not walked).
     *  Default: an explicit [a11yLabel] or [semText]; a container lets its children speak; any other leaf is described by the
     *  text it draws — a button when its class handles touches, else text. */
    open fun semantics(o: SemOut): Boolean {
        a11yLabel?.let { if (Sem.handlesTouch(this)) o.button(it) else o.text(it); return true }
        semText()?.let { o.text(it); return true }
        if (kids.isNotEmpty()) return false
        val t = TextRecorder.record(this)
        if (Sem.handlesTouch(this) && this !is ScrollView) o.button(t) else o.text(t)
        return true
    }

    fun drawKids(g: G2) {
        val sy = scrollY
        for (k in kids) {
            if (!k.visible) continue
            if (k.y - sy > h + 400 || k.y + k.h - sy < -400) continue // cull
            if (!g.visible(k.x - 24f, k.y - sy - 24f, k.w + 48f, k.h + 48f)) continue // outside the scroll viewport (clip)
            g.save(); g.translate(k.x, k.y - sy)
            if (this === Ui.fxList) itemFx(g, k)
            g.setFit(-6f, k.w + 6f); k.draw(g); g.restore()
        }
    }
    /** v12.0.11 (item 40b): per-item scroll effect — pure transforms/alpha on the already-saved canvas, no allocation, no layers. */
    private fun itemFx(g: G2, k: Node) {
        val top = Ui.fxTop + k.y; val vh = Ui.fxH
        when (Ui.scrollFx) {
            3 -> {   // fade-in: items rise 16 dp and fade in over the last 150 dp above the bottom edge (and out under the top band)
                val inB = ((vh - top) / 150f).coerceIn(0f, 1f); val inT = ((top + k.h - Ui.fxInset) / 150f).coerceIn(0f, 1f)
                val e = minOf(inB, inT); if (e >= 1f) return
                val ee = e * e * (3f - 2f * e)
                g.alphaLayer(.2f + .8f * ee); if (inB < 1f) g.translate(0f, 16f * (1f - ee))
            }
            4 -> {   // scale / parallax: cards shrink a little and lag towards the edges, full size at the centre
                if (k.h > vh * .9f) return
                val d = ((top + k.h / 2f) - vh / 2f) / vh
                val sc = 1f - .055f * kotlin.math.min(1f, abs(d) * 1.6f)
                g.translate(k.w / 2f, k.h / 2f - d * 14f); g.scale(sc, sc); g.translate(-k.w / 2f, -k.h / 2f)
            }
        }
    }
}

/** Routes pointer events through the tree: deepest accepting node wins, scrolling ancestors may intercept. */
class TouchRouter(val root: () -> Node) {
    private class Entry(val node: Node, val ox: Float, val oy: Float)
    private var target: Entry? = null
    private val chain = ArrayList<Entry>()

    fun dispatch(e: TouchEvent): Boolean {
        when (e.type) {
            Ev.DOWN -> {
                // a gesture that ended without UP/CANCEL (page closed mid-drag) must not leave scrolling locked app-wide
                Ui.holdScroll = false; Ui.pointerDown = true; Ui.downAt = Ui.now; Ui.gestureStolen = false
                chain.clear(); target = null
                collect(root(), e.x, e.y, 0f, 0f)
                for (en in chain) en.node.preDown(TouchEvent(Ev.DOWN, e.x - en.ox, e.y - en.oy, e.time))
                for (i in chain.indices.reversed()) {
                    val en = chain[i]
                    if (en.node.onTouch(TouchEvent(Ev.DOWN, e.x - en.ox, e.y - en.oy, e.time))) { target = en; break }
                }
                return target != null
            }
            else -> {
                val t = target ?: return false
                if (e.type == Ev.MOVE) {
                    val ti = chain.indexOf(t)
                    for (i in 0 until ti) {
                        val en = chain[i]
                        if (en.node.intercept(TouchEvent(Ev.MOVE, e.x - en.ox, e.y - en.oy, e.time))) {
                            t.node.onTouch(TouchEvent(Ev.CANCEL, e.x - t.ox, e.y - t.oy, e.time))
                            target = en; Ui.gestureStolen = true
                            en.node.onTouch(TouchEvent(Ev.MOVE, e.x - en.ox, e.y - en.oy, e.time))
                            return true
                        }
                    }
                }
                // v13.1.6 container transform: the bounds (screen dp) of the node a tap ends on (recorded before its onTap runs) — a page it opens grows out of it
                if (e.type == Ev.UP && t.node !is ScrollView) { Ui.tapRect[0] = t.ox; Ui.tapRect[1] = t.oy; Ui.tapRect[2] = t.node.w; Ui.tapRect[3] = t.node.h; Ui.tapAt = Ui.now }
                t.node.onTouch(TouchEvent(e.type, e.x - t.ox, e.y - t.oy, e.time))
                if (e.type == Ev.UP || e.type == Ev.CANCEL) { if (t.node !is ScrollView && e.type == Ev.UP) Ui.cacheGen++; target = null; Ui.pointerDown = false }
                Ui.frame()
                return true
            }
        }
    }

    private fun collect(n: Node, px: Float, py: Float, ox: Float, oy: Float) {
        if (!n.visible || !n.hit(px - ox, py - oy)) return
        chain += Entry(n, ox, oy)
        val sy = n.scrollY
        for (k in n.kids.reversed()) {
            val kx = ox + k.x; val ky = oy + k.y - sy
            if (k.visible && k.hit(px - kx, py - ky)) { collect(k, px, py, kx, ky); return }
        }
    }
}
