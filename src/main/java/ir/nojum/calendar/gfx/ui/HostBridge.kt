package ir.nojum.calendar.gfx.ui

import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeProvider

/**
 * Android glue for the pure UI, installed on the main host view (app/UiHostView) — Android only; the JVM harness never loads it.
 *  - review H2: an [AccessibilityNodeProvider] exposing [Semantics] as a virtual view hierarchy (labels, roles, checked /
 *    selected state, click, focus, slider steps, scrolling), hover → touch exploration, page titles announced as pane titles.
 *  - review H3: left / right system-bar + display-cutout insets → [Ui.insetL] / [Ui.insetR] before the host relayouts.
 *  - review M2: the phone's font scale → [Simple.sysFont] (also used outside Simple mode now).
 *
 * The host may call [attach] itself; otherwise [NojumApp] attaches on its first layout by finding its host view in the activity
 * ([autoAttach]). Idempotent.
 */
object HostBridge {
    private var attached: java.lang.ref.WeakReference<View>? = null

    @JvmStatic fun attach(view: View) {
        if (attached?.get() === view) return
        attached = java.lang.ref.WeakReference(view)
        val d = view.resources.displayMetrics.density
        try { Simple.sysFont = view.resources.configuration.fontScale } catch (_: Throwable) {}
        // H3: the view keeps its own onApplyWindowInsets (top / bottom / rounded corners); the listener only adds the sides first
        view.setOnApplyWindowInsetsListener { v, ins -> readSides(ins, d); v.onApplyWindowInsets(ins) }
        view.rootWindowInsets?.let { readSides(it, d) }
        view.requestApplyInsets()
        // H2
        val p = A11yProvider(view)
        view.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        view.accessibilityDelegate = object : View.AccessibilityDelegate() {
            override fun getAccessibilityNodeProvider(host: View): AccessibilityNodeProvider = p
        }
        view.setOnHoverListener { _, e -> p.hover(e) }
        A11yHook.onFrame = { a -> p.onFrame(a) }
    }

    private fun readSides(ins: WindowInsets, d: Float) {
        var l = 0; var r = 0
        if (Build.VERSION.SDK_INT >= 30) { val i = ins.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()); l = i.left; r = i.right }
        else { @Suppress("DEPRECATION") run { l = ins.systemWindowInsetLeft; r = ins.systemWindowInsetRight }
            if (Build.VERSION.SDK_INT >= 28) ins.displayCutout?.let { c -> l = maxOf(l, c.safeInsetLeft); r = maxOf(r, c.safeInsetRight) } }
        Ui.insetL = l / d; Ui.insetR = r / d
    }

    /** Finds the host view of [host] (an Activity) that draws the app: the one whose class is app/UiHostView. */
    @JvmStatic fun autoAttach(host: Any?) {
        if (attached?.get() != null) return
        val act = host as? android.app.Activity ?: return
        val root = try { act.window?.decorView } catch (_: Throwable) { null } ?: return
        find(root)?.let { attach(it) }
    }
    private fun find(v: View): View? {
        if (v.javaClass.simpleName == "UiHostView") return v
        if (v is android.view.ViewGroup) for (i in 0 until v.childCount) find(v.getChildAt(i))?.let { return it }
        return null
    }
}

/** review H2: virtual view hierarchy over [Semantics]. Virtual ids are indexes into the current snapshot. */
class A11yProvider(private val view: View) : AccessibilityNodeProvider() {
    private val am = view.context.getSystemService(android.content.Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
    private val density get() = view.resources.displayMetrics.density
    private var snap: List<SemNode>? = null
    private var focused = INVALID; private var hovered = INVALID
    private var lastSig = ""; private var lastSent = 0L; private var pendingSend = false; private var lastPane = ""
    private val enabled: Boolean get() = am?.isEnabled == true

    private fun app(): NojumApp? = Ui.app
    private fun nodes(): List<SemNode> = snap ?: run {
        val a = app(); val n: List<SemNode> = if (a == null) emptyList() else try { Sem.collect(a.topNode, a.w, a.h) } catch (_: Throwable) { emptyList() }
        snap = n; n }

    /** Called once per frame: after a tab / page / dialog / rebuild / scroll change, the snapshot is dropped and a content-change
     *  event is sent (at most every 400 ms); a new page or dialog title becomes the window's pane title (announced by TalkBack). */
    fun onFrame(a: NojumApp) {
        if (!enabled) { snap = null; return }
        val top = a.pageTitleForA11y()
        val sig = "${a.topSurface}|${a.current}|${Ui.cacheGen}|${a.scrollSig()}"
        if (top != lastPane) { lastPane = top
            if (top.isNotEmpty()) try { if (Build.VERSION.SDK_INT >= 28) view.accessibilityPaneTitle = top else @Suppress("DEPRECATION") view.announceForAccessibility(top) } catch (_: Throwable) {} }
        if (sig != lastSig) { lastSig = sig; snap = null; pendingSend = true }
        val now = System.currentTimeMillis()
        if (pendingSend && now - lastSent > 400L) { pendingSend = false; lastSent = now; sendForHost(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) }
        else if (pendingSend) { Ui.frame() }
    }

    private fun obtain(): AccessibilityNodeInfo = if (Build.VERSION.SDK_INT >= 30) AccessibilityNodeInfo(view) else @Suppress("DEPRECATION") AccessibilityNodeInfo.obtain(view)
    private fun obtain(id: Int): AccessibilityNodeInfo = if (Build.VERSION.SDK_INT >= 30) AccessibilityNodeInfo(view, id) else @Suppress("DEPRECATION") AccessibilityNodeInfo.obtain(view, id)
    private fun event(type: Int): AccessibilityEvent = if (Build.VERSION.SDK_INT >= 30) AccessibilityEvent(type) else @Suppress("DEPRECATION") AccessibilityEvent.obtain(type)

    override fun createAccessibilityNodeInfo(virtualViewId: Int): AccessibilityNodeInfo? {
        if (virtualViewId == AccessibilityNodeProvider.HOST_VIEW_ID) {
            val info = obtain(); view.onInitializeAccessibilityNodeInfo(info)
            val ns = nodes(); for (i in ns.indices) info.addChild(view, i)
            info.className = "android.widget.FrameLayout"
            if (canScroll(1)) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD)
            if (canScroll(-1)) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD)
            info.isScrollable = canScroll(1) || canScroll(-1)
            return info
        }
        val n = nodes().getOrNull(virtualViewId) ?: return null
        val info = obtain(virtualViewId)
        info.setParent(view); info.packageName = view.context.packageName
        info.className = when (n.role) { Sem.BUTTON -> "android.widget.Button"; Sem.SWITCH -> "android.widget.Switch"; Sem.CHECKBOX -> "android.widget.CheckBox"
            Sem.TAB -> "android.widget.RadioButton"; Sem.ADJUST -> "android.widget.SeekBar"; Sem.CELL -> "android.widget.Button"; else -> "android.widget.TextView" }
        if (n.role == Sem.TEXT || n.role == Sem.HEADING_TEXT) info.text = n.label else info.contentDescription = n.label
        val loc = IntArray(2); view.getLocationOnScreen(loc); val dd = density
        val r = Rect((n.x * dd).toInt(), (n.y * dd).toInt(), ((n.x + n.w) * dd).toInt(), ((n.y + n.h) * dd).toInt())
        @Suppress("DEPRECATION") info.setBoundsInParent(r)
        r.offset(loc[0], loc[1]); info.setBoundsInScreen(r)
        info.isVisibleToUser = true; info.isEnabled = n.enabled; info.isFocusable = true; info.isImportantForAccessibility = true
        if (Build.VERSION.SDK_INT >= 28 && n.heading) info.isHeading = true
        if (n.clickable) { info.isClickable = true; info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK) }
        if (n.checked >= 0) { info.isCheckable = true; info.isChecked = n.checked == 1 }
        if (n.selected) info.isSelected = true
        if (n.adjust != null) { info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD); info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD); info.isScrollable = true }
        if (focused == virtualViewId) { info.isAccessibilityFocused = true; info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLEAR_ACCESSIBILITY_FOCUS) }
        else info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_ACCESSIBILITY_FOCUS)
        return info
    }

    override fun findFocus(focus: Int): AccessibilityNodeInfo? =
        if (focus == AccessibilityNodeInfo.FOCUS_ACCESSIBILITY && focused != INVALID) createAccessibilityNodeInfo(focused) else null

    override fun performAction(virtualViewId: Int, action: Int, arguments: Bundle?): Boolean {
        if (virtualViewId == AccessibilityNodeProvider.HOST_VIEW_ID) return when (action) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD -> scroll(1); AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD -> scroll(-1)
            else -> view.performAccessibilityAction(action, arguments) }
        val n = nodes().getOrNull(virtualViewId) ?: return false
        return when (action) {
            AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS -> { if (focused != virtualViewId) { val old = focused; focused = virtualViewId
                if (old != INVALID) send(old, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED); send(virtualViewId, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED); view.invalidate() }; true }
            AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS -> { if (focused == virtualViewId) { focused = INVALID; send(virtualViewId, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED) }; true }
            AccessibilityNodeInfo.ACTION_CLICK -> { if (!n.clickable) false else { tap(n.tapX, n.tapY); send(virtualViewId, AccessibilityEvent.TYPE_VIEW_CLICKED); true } }
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD -> n.adjust?.let { it(1); snap = null; send(virtualViewId, AccessibilityEvent.TYPE_VIEW_SELECTED); true } ?: false
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD -> n.adjust?.let { it(-1); snap = null; send(virtualViewId, AccessibilityEvent.TYPE_VIEW_SELECTED); true } ?: false
            else -> false
        }
    }

    /** A click is a real tap at the element's point: the same code path as a finger, so every control works without wiring. */
    private fun tap(x: Float, y: Float) {
        val a = app() ?: return; val t = android.os.SystemClock.uptimeMillis()
        try { a.touch(TouchEvent(Ev.DOWN, x, y, t)); a.touch(TouchEvent(Ev.UP, x, y, t + 40L)) } catch (_: Throwable) {}
        Ui.lastTouch = System.currentTimeMillis(); snap = null; pendingSend = true; Ui.frame(); view.postInvalidateOnAnimation()
    }
    private fun canScroll(dir: Int): Boolean = app()?.a11yScroll(dir, dryRun = true) == true
    private fun scroll(dir: Int): Boolean { val ok = app()?.a11yScroll(dir, dryRun = false) == true
        if (ok) { snap = null; pendingSend = true; sendForHost(AccessibilityEvent.TYPE_VIEW_SCROLLED); view.postInvalidateOnAnimation() }; return ok }

    /** Touch exploration: the finger hovering over an element focuses it (TalkBack reads it). */
    fun hover(e: MotionEvent): Boolean {
        val m = am ?: return false; if (!m.isEnabled || !m.isTouchExplorationEnabled) return false
        val x = e.x / density; val y = e.y / density
        when (e.actionMasked) {
            MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_MOVE -> { val id = at(x, y)
                if (id != hovered) { val old = hovered; hovered = id
                    if (id != INVALID) send(id, AccessibilityEvent.TYPE_VIEW_HOVER_ENTER); if (old != INVALID) send(old, AccessibilityEvent.TYPE_VIEW_HOVER_EXIT) }
                return id != INVALID }
            MotionEvent.ACTION_HOVER_EXIT -> { if (hovered != INVALID) send(hovered, AccessibilityEvent.TYPE_VIEW_HOVER_EXIT); hovered = INVALID; return true }
        }
        return false
    }
    /** The smallest element under (x, y), controls before text. */
    private fun at(x: Float, y: Float): Int { var best = INVALID; var area = Float.MAX_VALUE; var bestClick = false
        for ((i, n) in nodes().withIndex()) { if (!n.contains(x, y)) continue; val a = n.w * n.h
            if ((n.clickable && !bestClick) || (n.clickable == bestClick && a < area)) { best = i; area = a; bestClick = n.clickable } }
        return best }

    private fun send(id: Int, type: Int) {
        if (!enabled) return
        val n = nodes().getOrNull(id); val ev = event(type)
        ev.packageName = view.context.packageName; ev.setSource(view, id)
        if (n != null) { ev.className = if (n.clickable) "android.widget.Button" else "android.widget.TextView"; ev.contentDescription = n.label
            if (n.checked >= 0) ev.isChecked = n.checked == 1 }
        try { view.parent?.requestSendAccessibilityEvent(view, ev) } catch (_: Throwable) {}
    }
    private fun sendForHost(type: Int) {
        if (!enabled) return
        val ev = event(type); ev.packageName = view.context.packageName; ev.setSource(view)
        if (type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) ev.contentChangeTypes = AccessibilityEvent.CONTENT_CHANGE_TYPE_SUBTREE
        try { view.parent?.requestSendAccessibilityEvent(view, ev) } catch (_: Throwable) {}
    }
    private companion object { const val INVALID = Int.MIN_VALUE }
}
