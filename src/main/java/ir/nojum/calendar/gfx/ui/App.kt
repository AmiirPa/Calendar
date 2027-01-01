package ir.nojum.calendar.gfx.ui

import ir.nojum.calendar.gfx.data.Providers
import kotlin.math.abs

/**
 * Root of the custom-drawn app UI: starfield backdrop, five sections behind a floating bottom nav, dialog overlay.
 * Pure Kotlin. The Android host (app/UiHostView) and the JVM preview harness drive it identically:
 *   layout(wDp, hDp, topInset, bottomInset) → draw(g) each frame → touch(e).
 */
/** v13.1.7 (audit M3): the one app clock for every page (Feat.now). On a phone it is the system clock; previews and gates set a
 *  fixed clock through NojumApp.nowMs, so the prayer page, «زمان مانده» and every other feature page agree with home. */
object AppClock { @JvmStatic @Volatile var src: () -> Long = { System.currentTimeMillis() }; @JvmStatic fun now(): Long = src() }

class NojumApp(val host: UiHost) : UiSurface {
    val s = host.settings
    val bg = Starfield()
    var w = 412f; var h = 915f; var topInset = 24f; var bottomInset = 16f
    var nowMs: () -> Long = { System.currentTimeMillis() }
    // v13.1.7 (M3): feature pages read the same clock as home. review M6: the clock holds the app weakly (it pinned the Activity).
    init { val me = java.lang.ref.WeakReference(this); AppClock.src = { me.get()?.nowMs?.invoke() ?: System.currentTimeMillis() }; Ui.app = this }
    /** review H3: horizontal safe-area insets (dp) in effect for the current layout, and the content band between them. */
    var insL = 0f; private set
    var insR = 0f; private set
    val contentW: Float get() = (w - insL - insR).coerceAtLeast(120f)
    /** v13: five destinations in the floating toolbar — today (bento), calendar, sky, tools (incl. reminders), settings. */
    val sections = listOf("home" to "امروز", "calendar" to "تقویم", "planet" to "آسمان", "grid" to "ابزارها", "settings" to "تنظیمات")
    var current = 0
    private var prev = -1
    private val trans = M3.Motion.stdSpatial(1f)   // v13.1: M3E standard spatial spring (700 / 0.9) — no bounce, settles < 300 ms
    private val screens = arrayOfNulls<ScrollView>(5)
    var nav = BottomNav(sections, 0) { select(it) }
    /** v13.1.1 «حالت ساده»: three destinations, swapped in when the mode changes. */
    val simpleSections = listOf("home" to "امروز", "calendar" to "ماه", "settings" to "تنظیمات")
    private var navSimple = false
    private fun fixNav() { if (Simple.on == navSimple) return; navSimple = Simple.on
        nav = BottomNav(if (Simple.on) simpleSections else sections, 0) { select(it) }; current = 0; prev = -1; pages.clear(); for (i in screens.indices) screens[i] = null
        placeNav() }
    private fun placeNav() { nav.x = 14f + insL; nav.measure(contentW - 28f); nav.y = h - bottomInset - nav.h - 10f }
    private val dialogs = ArrayList<Dialog>()
    private var toastText: String? = null; private var toastT = 0f
    private val router = TouchRouter { rootNode }
    private val rootNode = object : Node() {
        override val kids: List<Node> get() = if (dialogs.isNotEmpty()) listOf(dialogs.last()) else if (pages.isNotEmpty()) listOf(pages.last().sv) else listOfNotNull(screens[current], nav)
        override fun draw(g: G2) {}
    }
    /** Harness (v13.1.2): the node tree of the top-most surface (dialog, else page, else section + nav). */
    val topNode: Node get() = rootNode
    var onLayoutChanged: (() -> Unit)? = null

    // ---------------------------------------------------------------- feature sub-pages (full screen, back header)
    /** Feature pages live in gfx/ui/feat (separate compilation unit); reached through FeatureIndex by reflection. */
    private class FeatRef(val title: String, val sub: String, val build: (NojumApp) -> MutableList<Node>)
    private val featCache = HashMap<String, FeatRef?>()
    /** v12.2: removed unsourced sa'd/nahs pages → the sourced «سعد و نحس (با منبع)» page (old shortcuts, widgets and notifications keep working). */
    private val ALIAS = mapOf("saadnahs" to "saad122", "saadcal" to "saad122", "month-ikh" to "saad122", "activity-hours" to "saad122") + Merge1321.ALIAS
    private fun lookup(id0: String): FeatRef? { dynPages[id0]?.let { return it }; val id = ALIAS[id0] ?: id0; return lookup0(id) }
    /** v13: pages built by the shell itself (day details, reminders) — opened like feature pages, with the same back header. */
    private val dynPages = HashMap<String, FeatRef>()
    fun openPage(id: String, title: String, sub: String, build: (NojumApp) -> MutableList<Node>) { dynPages[id] = FeatRef(title, sub, build); openFeature(id) }
    private fun lookup0(id: String): FeatRef? = featCache.getOrPut(id) {
        try {   // v9 pages first (feat9 unit), then the classic index
            val c9 = Class.forName("ir.nojum.calendar.gfx.ui.feat9.Index9"); val i9 = c9.getField("INSTANCE").get(null)
            @Suppress("UNCHECKED_CAST") val f9 = c9.getMethod("byId", String::class.java).invoke(i9, id) as? Array<Any?>
            if (f9 != null) return@getOrPut FeatRef(f9[0] as String, f9[1] as String, f9[2] as (NojumApp) -> MutableList<Node>)
        } catch (_: ClassNotFoundException) {} catch (t: Throwable) { onError?.invoke("feature index 9", t) }
        try {
            val c = Class.forName("ir.nojum.calendar.gfx.ui.feat.FeatureIndex"); val inst = c.getField("INSTANCE").get(null)
            val f = c.getMethod("byId", String::class.java).invoke(inst, id)
            if (f == null) null else {
                val fc = f.javaClass
                @Suppress("UNCHECKED_CAST")
                FeatRef(fc.getMethod("getTitle").invoke(f) as String, fc.getMethod("getSub").invoke(f) as String, fc.getMethod("getBuild").invoke(f) as (NojumApp) -> MutableList<Node>)
            }
        } catch (t: Throwable) { onError?.invoke("feature index", t); null }
    }
    fun hasFeature(id: String) = lookup(id) != null
    /** v13.1 merged pages: a feature's title and freshly built content (embedded as a tab of another page). */
    fun featureTitle(id: String): String? = lookup(id)?.title
    fun featureContent(id: String): MutableList<Node>? = try { lookup(id)?.build?.invoke(this) } catch (t: Throwable) { onError?.invoke("feature $id", t); null }
    /** Harness (v13.1.2): the top-most visible surface — "dialog:<title>" when a dialog/sheet is on top, else "page:<id>", else "section". */
    val topSurface: String get() = if (dialogs.isNotEmpty()) "dialog:" + dialogs.last().title else pages.lastOrNull()?.let { "page:" + it.id } ?: "section"
    /** Harness: number of open dialogs and the current toast text. */
    val dialogCount: Int get() = dialogs.size
    val toastNow: String? get() = toastText
    private class Page(val id: String, val title: String, val sub: String, var sv: ScrollView, val anim: Spring = M3.Motion.stdSpatial(0f).also { it.target = 1f }) {
        /** v13.1.2: sheets that were open when this page was opened (restored on close). */
        var underDialogs: List<Dialog>? = null
        /** v13.1 instant open: the page appears at once with its header + a content-shaped skeleton; the real content is built on
         *  the frame after (never between the tap and the first visual response). */
        var loading = false; var openedAt = 0L; var skelFrames = 0
        /** v13.1.5: the skeleton fades out UNDER the arriving content (it used to vanish in one frame → a blink before the fade-in). */
        var skel: ScrollView? = null; var skelGone = 0L
        /** v13.1.6 container transform: bounds (x, y, w, h dp) of the card this page was opened from, or null (plain fade). */
        var origin: FloatArray? = null
        /** review M5: laid out for an older width while it was under another page — rebuilt when it is on top again. */
        var stale = false
        /** review M10: scroll position to restore once the content is built. */
        var restorePos = 0f
    }
    private val pages = ArrayList<Page>()
    private var closing: Page? = null
    private var primedTab = -1
    /** v13.1.6 perf: a page (opening, open or closing) or a dialog / sheet is over the sections — the home scene holds a still frame. */
    val sectionCovered: Boolean get() = pages.isNotEmpty() || closing != null || dialogs.isNotEmpty()
    /** Id of the feature page on top, or null when a section is showing. */
    val currentFeature: String? get() = pages.lastOrNull()?.id

    private fun buildPage(id: String, title: String, sub: String, content: List<Node>, stagger: Boolean = false): ScrollView {
        val items = ArrayList<Node>(); items += PageHeader(title, sub) { back() }; items.addAll(content)
        val col = Column(items, gap = 14f * Theme.gapK, pad = 16f, padTop = 8f, padBottom = 8f); if (stagger) { col.enterAt = Ui.now; col.enterSkip = 1 }
        val sv = ScrollView(col, topInset = topInset, bottomInset = bottomInset + 24f)
        sv.x = insL; sv.viewportH = h; sv.measure(contentW); return sv
    }

    /** Opens feature [id] (see feat/FeatureIndex) as a full-screen page over the current section.
     *  v13.1: the transition starts on the tap's own frame with the page header and an M3E skeleton; the content is built on the
     *  next frame and fades / rises in (staggered). Open latency to first visual response = one frame. */
    fun openFeature(id: String) {
        val f = lookup(id)
        if (f == null) { toast("این بخش در دسترس نیست"); return }
        // 13.2.1: the page is built at once and shown complete on its first frame (no skeleton frame, no fade / grow transition)
        val content = try { f.build(this) } catch (t: Throwable) { onError?.invoke("feature $id", t); toast("این بخش فعلاً در دسترس نیست"); return }
        val pg = Page(id, f.title, f.sub, buildPage(id, f.title, f.sub, content))
        // v13.1.2 (occasion tap): a page opened from a dialog / bottom sheet goes ON TOP of it — the open sheets are put aside and
        // come back when this page is closed (unless the sheet itself was dismissed by the button that opened the page)
        if (dialogs.isNotEmpty()) { pg.underDialogs = ArrayList(dialogs); dialogs.clear() }
        // v13.1.6: opened by a tap on a card (this frame or the last 400 ms) → the page grows out of that card's bounds
        val r = Ui.tapRect
        if (Ui.uiMotion && Ui.now - Ui.tapAt in 0L..400L && r[2] > 8f && r[3] > 8f && (r[2] < w - 1f || r[3] < h - 1f)) pg.origin = r.copyOf()
        pg.loading = false; pg.openedAt = Ui.now; pg.anim.snap(1f); pages += pg; Ui.frame(); onPageChange?.invoke(); backChanged()
    }
    /** Host hook: the page on top changed (sensors / location / bars follow it; replaces the old 1 Hz poll). */
    var onPageChange: (() -> Unit)? = null
    /** Builds the content of a page that opened with a skeleton (called from draw, after the first transition frame). */
    private fun finishOpen(pg: Page) {
        pg.loading = false
        val f = lookup(pg.id) ?: return
        val t0 = System.nanoTime()
        val content = try { f.build(this) } catch (t: Throwable) { onError?.invoke("feature ${pg.id}", t); pages.remove(pg); toast("این بخش فعلاً در دسترس نیست"); return }
        pg.skel = pg.sv; pg.skelGone = Ui.now
        pg.sv = buildPage(pg.id, pg.title, pg.sub, content, stagger = true)
        if (pg.restorePos > 0f) { pg.sv.pos = pg.restorePos; pg.restorePos = 0f }   // review M10: scroll position after recreation
        lastOpenMs = (System.nanoTime() - t0) / 1e6; Ui.frame()
    }
    /** Build + layout time of the last opened page (ms), for the perf harness. */
    @Volatile var lastOpenMs = 0.0
    /** True while a page is still showing its skeleton. */
    val pageLoading: Boolean get() = pages.lastOrNull()?.loading == true

    /** Rebuilds the feature page on top (keeps the scroll position). */
    fun rebuildFeature() {
        val p = pages.lastOrNull() ?: return
        val f = lookup(p.id) ?: return
        val pos = p.sv.pos
        val content = try { f.build(this) } catch (t: Throwable) { onError?.invoke("feature ${p.id}", t); return }
        p.sv = buildPage(p.id, p.title, p.sub, content); p.sv.pos = pos; Ui.frame()
    }
    fun closeFeature(): Boolean { val p = pages.removeLastOrNull() ?: return false; closing = p
        p.underDialogs?.filter { !it.closing }?.forEach { d -> placeDialog(d); dialogs += d }; p.underDialogs = null; p.anim.target = 0f
        pages.lastOrNull()?.let { refreshPage(it) }   // review M5: the page underneath is laid out only now that it is visible again
        Ui.frame(); onPageChange?.invoke(); backChanged(); return true }
    /** Brings a page that was covered up to date with the current size (rebuilt after a width change, else re-measured). */
    private fun refreshPage(p: Page) {
        if (p.stale) { p.stale = false; val pos = p.sv.pos; val content = try { lookup(p.id)?.build?.invoke(this) } catch (t: Throwable) { null }
            if (content != null) { p.sv = buildPage(p.id, p.title, p.sub, content); p.sv.pos = pos; return } }
        fitScroll(p.sv, topInset, bottomInset + 24f, 0f)
    }
    /** Puts a scroll view in the current content band with the given insets and re-measures it (no rebuild). */
    private fun fitScroll(sv: ScrollView, top: Float, bottom: Float, clip: Float) {
        sv.topInset = top; sv.bottomInset = bottom; sv.clipBottom = clip; sv.x = insL; sv.viewportH = h; sv.measure(contentW) }
    private fun navBand() = bottomInset + maxOf(nav.h, 72f) + 18f
    /** review H3/H4: a dialog or sheet is laid out inside the safe area (system bars, cutout, keyboard band). */
    private fun placeDialog(d: Dialog) { d.w = w; d.h = h; d.safeL = insL; d.safeR = insR; d.safeT = topInset; d.safeB = bottomInset; d.measure(w) }
    /** Error sink (Android host logs it). */
    var onError: ((String, Throwable) -> Unit)? = null

    init { applyPrefs() }

    /** Applies every persisted preference to the theme and the data layer. */
    /** v13.1 instant apply: called (debounced) after any appearance / calendar / format setting is written. */
    /** 13.2.1 (settings jump): a settings write only MARKS the screens for restyling; the restyle runs once at the start of the next
     *  frame, before anything is drawn — so a change shows up complete in one frame, never as «old state, then new state» (the 120 ms
     *  debounced second rebuild), and several writes from one tap cost one rebuild. A restyle the tap handler already ran is not
     *  repeated. */
    fun liveApply() { if (Ui.now - textSizeAt in 0L..1500L && kotlin.math.abs(s.fontScale - textSizeApplied) < 1e-4f) return   // already applied by applyTextSize
        applyPending = true; restyledSinceChange = false; Ui.frame(); Ui.poke?.invoke() }
    private var applyPending = false; private var restyledSinceChange = false
    /** Runs a pending [liveApply] (start of a frame; also callable by hosts and tests). */
    fun flushApply() { if (!applyPending) return; applyPending = false; Ui.cacheGen++; if (!restyledSinceChange) restyle() }
    private var textSizeAt = Long.MIN_VALUE / 2; private var textSizeApplied = Float.NaN
    /** review M9: the in-app text-size slider re-lays out every open screen at once (text used to be drawn at the new size inside
     *  boxes measured for the old one until «اعمال» or a restart). The slider delivers its value once, on release. */
    fun applyTextSize(v: Float) { s.fontScale = v; Theme.fontScale = v; textSizeApplied = v; textSizeAt = Ui.now; Ui.cacheGen++; restyle() }
    /** review 1-H1 (ui.startPage): a cold start without a deep link opens the chosen start page. Returns the page opened, or null. */
    fun openStartPage(): String? { val p = s.kv.str("ui.startPage", ""); if (p.isEmpty() || !hasFeature(p)) return null; openFeature(p); return p }
    fun applyPrefs() {
        Sources.kv = s.kv
        Merge1321.migrate(s.kv)
        Theme.load(s); bg.animate = s.particles && s.animIntensity > 0.01f
        GlassCard.strength = s.kv.float("ui.glass", 1f); GlassCard.frost = s.kv.float("ui.blur", .2f); ir.nojum.calendar.gfx.data.EarthTex.labels = s.kv.bool("earth.labels", true)
        try { ir.nojum.calendar.gfx.data.Real.configure(s.hijriMethod, s.prayerMethod, s.showIntlDays, s.showAstroEvents); ir.nojum.calendar.gfx.data.Real.hijriAtMaghrib = s.kv.bool("cal.hijriMaghrib", false)
            ir.nojum.calendar.gfx.data.Real.setHijriAdjust(s.kv.int("cal.hijriAdj", 0), s.kv.str("cal.hijriStarts", "")) } catch (_: Throwable) {}
        try { ir.nojum.calendar.gfx.data.Real.setPrayer(PrayerPrefs.settings(s.kv)); ir.nojum.calendar.gfx.data.Real.elevM = s.kv.float("place.elev", 0f).toDouble() } catch (_: Throwable) {}
        DateFmt.load(s.kv)
        fixNav()
    }

    fun select(i: Int) { if (i == current) return; prev = current; current = i; nav.selected = i; trans.snap(0f); trans.target = 1f; ensure(i)
        (screens[i]?.content as? Column)?.enterAt = Ui.now; onSection?.invoke(i); Ui.frame(); backChanged() }
    /** review M1: something to go back to inside the app (see [Ui.canGoBack]). */
    fun canGoBack(): Boolean = dialogs.any { !it.closing } || pages.isNotEmpty() || current != 0
    private var lastCanBack: Boolean? = null
    /** Tells the host when [canGoBack] flips (also checked once per frame, so no path that changes it can be missed). */
    private fun backChanged() { val b = canGoBack(); if (b != lastCanBack) { lastCanBack = b; try { Ui.onBackStateChanged?.invoke(b) } catch (_: Throwable) {} } }
    /** review M10: current tab, the ids of the open pages (bottom → top) and the top page's scroll position. */
    fun stateSnapshot(): Triple<Int, List<String>, Float> = Triple(current, pages.map { it.id }, pages.lastOrNull()?.sv?.pos ?: (screens[current]?.pos ?: 0f))
    /** review M10: reopens a saved tab and page stack; pages that cannot be rebuilt (shell-built pages such as day details) are skipped. */
    fun restoreState(tab: Int, ids: List<String>, pos: Float) {
        val n = if (Simple.on) simpleSections.size else sections.size
        if (tab in 0 until n && tab != current) { select(tab); trans.snap(1f); prev = -1 }
        val open = ids.filter { hasFeature(it) && pages.none { p -> p.id == it } }
        for (id in open) { openFeature(id); pages.lastOrNull()?.let { it.anim.snap(1f); it.origin = null } }
        if (open.isNotEmpty()) pages.lastOrNull()?.restorePos = pos else if (ids.isEmpty()) screens[current]?.let { it.pos = pos }
        Ui.frame(); backChanged()
    }
    /** Host hook: the visible section changed (cancels / prewarms off-thread work, e.g. sky renders). */
    var onSection: ((Int) -> Unit)? = null

    fun rebuild() { val pos = screens[current]?.pos ?: 0f; for (i in screens.indices) screens[i] = null; ensure(current); screens[current]?.pos = pos; if (pages.isNotEmpty()) rebuildFeature(); Ui.frame() }

    private fun ensure(i: Int) {
        if (screens[i] == null) {
            val content = try { if (Simple.on) when (i) { 0 -> Simple.home(this); 1 -> Simple.month(this); else -> Simple.settings(this) } else when (i) {
                0 -> if (Theme.clean) Home13.build(this) else TodayScreen.build(this)
                1 -> if (Theme.clean) Cal13.build(this) else ArrayList<Node>().also { it += Header("تقویم", "ماهانه · هفتگی · روزانه"); it += CleanHome.monthCalendar(this) }
                2 -> Sky13.build(this)
                3 -> ToolsScreen.build(this)
                else -> SettingsScreen.build(this) } }
                catch (t: Throwable) { onError?.invoke("section $i", t); mutableListOf<Node>(Header(sections[i].second, "این بخش فعلاً در دسترس نیست")) }
            val navBand = navBand()
            screens[i] = ScrollView(Column(content, gap = 12f, pad = 16f, padTop = 8f, padBottom = 8f).also { if (Motion.on("enter")) it.enterAt = Ui.now }, topInset = topInset, bottomInset = navBand + 6f, clipBottom = navBand)   // v13.1: 16 dp margins, 12 dp gutters (one grid)
            if (i == 0) screens[i]!!.let { sv -> sv.onRefresh = { Home13.refreshWeather(this); Ui.cacheGen++; rebuild() }; sv.refreshing = { Home13.wxBusy } }
        }
        val sv = screens[i]!!; val nb = navBand(); fitScroll(sv, topInset, nb + 6f, nb)   // review M5: insets updated in place, no rebuild
    }

    /** review M5: a change of height or vertical insets (keyboard shown / hidden, the search bar above it, window resize steps) only
     *  re-measures what is visible — the open sections keep their content and scroll position, covered pages are re-measured when they
     *  come back on top. A width change (rotation, split screen, freeform) is re-measured at once and rebuilt once it has been stable for
     *  250 ms, again only for the visible section and the top page. review H3: content sits between [Ui.insetL] and [Ui.insetR]. */
    override fun layout(wDp: Float, hDp: Float, top: Float, bottom: Float) {
        Theme.uiThread = Thread.currentThread()
        // jump fix: attach (accessibility, side insets, font scale) BEFORE the first layout reads Ui.insetL/R — attaching after it
        // changed the side insets right after the first frame, which discarded every screen and rebuilt them 250 ms later (visible jump)
        if (!laidOut && Sem.onAndroid) try { HostBridge.autoAttach(host) } catch (_: Throwable) {}
        val l = Ui.insetL.coerceIn(0f, wDp / 3); val r = Ui.insetR.coerceIn(0f, wDp / 3)
        val widthChanged = wDp != w || l != insL || r != insR
        w = wDp; h = hDp; topInset = top; bottomInset = bottom; insL = l; insR = r; rootNode.w = w; rootNode.h = h
        placeNav()   // v12.2: nav measured first → the screens' nav band uses its real height
        // 13.2.1: a width change rebuilds the visible section and top page ONCE, right now (it used to re-measure first and rebuild
        // 250 ms later: two visible passes, a jump)
        if (widthChanged && laidOut) { for (i in screens.indices) if (i != current) screens[i] = null
            for ((k, p) in pages.withIndex()) if (k < pages.lastIndex) p.stale = true
            val pos = screens[current]?.pos ?: 0f; screens[current] = null; ensure(current); screens[current]?.pos = pos
            pages.lastOrNull()?.let { if (!it.loading) { it.stale = true; refreshPage(it) } } }
        laidOut = true
        ensure(current)
        for (d in dialogs) placeDialog(d)
        pages.lastOrNull()?.let { if (!it.loading) fitScroll(it.sv, topInset, bottomInset + 24f, 0f) else { it.sv.x = insL; it.sv.viewportH = h; it.sv.measure(contentW) } }
        Ui.frame()
    }
    /** When a width change was laid out (re-measured only); the full rebuild runs once the size has been stable for 250 ms. */
    private var pendingRebuildAt = 0L
    private var laidOut = false
    private fun rebuildAfterResize() {
        pendingRebuildAt = 0L
        val pos = screens[current]?.pos ?: 0f; screens[current] = null; ensure(current); screens[current]?.pos = pos
        pages.lastOrNull()?.let { if (!it.loading) { it.stale = true; refreshPage(it) } }
    }

    fun relayoutCurrent() { screens[current]?.let { it.measure(contentW) } }

    // ---- review H2: accessibility helpers (HostBridge's provider reads them)
    /** Title of what is on top (dialog, page or section) — announced as the pane title when it changes. */
    fun pageTitleForA11y(): String = dialogs.lastOrNull { !it.closing }?.title ?: pages.lastOrNull()?.title ?: (if (Simple.on) simpleSections else sections).getOrNull(current)?.second ?: ""
    private fun topScroll(): ScrollView? = if (dialogs.isNotEmpty()) null else pages.lastOrNull()?.sv ?: screens[current]
    /** Coarse scroll position of the top surface (accessibility content-change signature). */
    fun scrollSig(): Int = ((topScroll()?.pos ?: 0f) / 48f).toInt()
    /** Accessibility page scroll of the top surface by 80 % of the viewport. */
    fun a11yScroll(dir: Int, dryRun: Boolean): Boolean { val sv = topScroll() ?: return false
        if (dryRun) return sv.canScroll(dir); return sv.scrollBy(dir * (h - topInset - bottomInset) * .8f) }

    override fun draw(g0: G2) {
        Theme.uiThread = Thread.currentThread()
        A11yHook.onFrame?.let { try { it(this) } catch (_: Throwable) {} }
        val g: G2 = if (Theme.isLight) LightAdapt(g0) else DarkAdapt(g0)   // v12.0.12 bug 18
        Measure.g = g
        Ui.applyPendingGen(); flushApply()
        if (pendingRebuildAt != 0L) { if (Ui.now - pendingRebuildAt > 250L) rebuildAfterResize() else Ui.frame() }
        backChanged()
        // v13.1 perf: the tap's first frame shows the page with its skeleton (tap-to-first-frame stays short); the content is built
        // on the frame after it (it used to be built inside the first frame, so the skeleton never reached the screen)
        pages.lastOrNull()?.let { if (it.loading) { if (it.skelFrames >= 1 && Ui.now > it.openedAt) finishOpen(it) else { it.skelFrames++; Ui.frame() } } }
        val sv = screens[current] ?: run { ensure(current); screens[current]!! }
        // v6 perf: a fully opened feature page covers the section — don't render the section (and its live cards) underneath
        val topP = pages.lastOrNull()
        if (topP != null && closing == null && topP.anim.value >= .999f && kotlin.math.abs(topP.anim.vel) < .01f && dialogs.isEmpty()) {
            if (SeasonFx.external) backdropScroll = topP.sv.pos   // v13.1.5: the render-thread backdrop follows the PAGE (it kept the section's scroll → a parallax jump when the page settled)
            drawPage(g, topP.sv, 1f, covered = false, under = topP); drawToast(g); return
        }
        if (Simple.on) g.exact { e -> Simple.paintBg(e, w, h) } else if (SeasonFx.external) backdropScroll = sv.pos else bg.draw(g, w, h, sv.pos)
        if (!Motion.on("transition")) { trans.snap(1f); pages.forEach { it.anim.snap(it.anim.target) }; closing?.anim?.snap(closing!!.anim.target) }   // v13.1.2 «جابه‌جایی صفحه‌ها» off
        val t = trans.step().coerceIn(0f, 1f)
        if ((t < 1f || kotlin.math.abs(trans.value - 1f) > .003f || kotlin.math.abs(trans.vel) > .01f) && prev >= 0) { Ui.frame()
            // v13.1.6 tab fade-through (M3): the outgoing tab fades out over the first 35 %, then the incoming tab fades in IN PLACE
            // (no translation, no scale → nothing on it moves after it appears). perf: one tab per frame, drawn 1:1 — the earlier
            // overlapping crossfade with a 96 % scale on the outgoing tab drew two whole tabs per frame, one of them resampled.
            // the incoming tab is drawn once (invisible) on the transition's first frame, so its first-render work (lazy layers,
            // textures) happens at the tap — as before — and not in the middle of the fade
            if (primedTab != current) { primedTab = current; g.save(); g.alphaLayer(0f); drawSv(g, sv); g.restore() }
            if (t < .35f) screens[prev]?.let { p -> g.save(); g.alphaLayer(1f - t / .35f); drawSv(g, p); g.restore() }
            else { val inA = ((t - .35f) / .65f).coerceIn(0f, 1f); g.save(); g.alphaLayer(inA * (2f - inA)); drawSv(g, sv); g.restore() }
        } else drawSv(g, sv)
        // top scrim so content fades under the status bar
        statusScrim(g)
        val top = pages.lastOrNull()
        val pt = top?.anim?.step()?.coerceIn(0f, 1f) ?: 0f
        if (top == null || pt < 1f) { g.save(); g.translate(nav.x, nav.y); nav.draw(g); g.restore() }
        closing?.let { c -> val ct = c.anim.step().coerceIn(0f, 1f)
            if (ct <= 0.01f && c.anim.target == 0f) closing = null else { drawPage(g, c.sv, ct, origin = c.origin); Ui.frame() } }
        if (top != null) { drawPage(g, top.sv, pt, under = top, origin = top.origin); if (pt < 1f) Ui.frame() }
        val list = ArrayList(dialogs)
        for (d in list) d.draw(g)
        drawToast(g)
    }

    /** Draws a section or page scroll view at its place in the content band (review H3). */
    private fun drawSv(g: G2, sv: ScrollView) { if (sv.x == 0f && sv.y == 0f) { sv.draw(g); return }; g.save(); g.translate(sv.x, sv.y); sv.draw(g); g.restore() }
    private fun drawToast(g: G2) {
        if (toastText != null) {
            toastT += Ui.dt; val a = 1f; Ui.frame()   // 13.2.1: shown and removed in one frame (no fade)
            if (toastT > 2.5f) toastText = null else {
                val tw = g.textWidth(toastText!!, 13f, 1) + 36f; val ty = nav.y - 56f
                g.save(); g.alphaLayer(a)
                if (Theme.clean) g.exact { e -> val sw = minOf(w - 32f, e.textWidth(toastText!!, M3.T.BODY_M, 0) + 48f); val sy = ty + 4f * (1f - a)   // v13.1 M3 snackbar: inverse surface, 4 dp corners, body-medium
                    GlassCard.elevated(e, (w - sw) / 2, sy, sw, 48f, M3.R.XS, M3.c.inverseSurface); e.textFit(toastText!!, w / 2, sy + 24f, sw - 32f, M3.T.BODY_M, M3.c.inverseOnSurface, 0, 0) }
                else { g.rrect((w - tw) / 2, ty, tw, 40f, 20f, 0xF0141020.toInt()); GlassCard.glass(g, (w - tw) / 2, ty, tw, 40f, 20f, Theme.accent); g.text(toastText!!, w / 2, ty + 20f, 13f, Theme.TEXT, 0, 1) }
                g.restore(); Ui.frame()
            }
        }
        }

    /** Scroll position the render-thread backdrop uses for parallax (v10). */
    @Volatile var backdropScroll = 0f
    /** v12: the status-bar band is OPAQUE (scrolled text could be read through the old 92 % fade, under the clock and icons),
     *  then fades out over 22 dp. */
    private fun statusScrim(g: G2) { val hh = topInset + 22f; val bgc = if (SeasonFx.external || Theme.clean || Theme.isLight) Theme.BG else 0xFF05040A.toInt()
        // v12.0.3: a SOLID band exactly as tall as the status bar (content is also clipped below it in ScrollView), then a short fade
        g.exact { e -> e.rect(0f, 0f, w, topInset, bgc or 0xFF000000.toInt()); e.gradRRect(0f, topInset, w, hh - topInset, 0f, 0f, topInset, 0f, hh, intArrayOf(bgc or 0xFF000000.toInt(), C.a(bgc, 0f)), null) } }
    /** v13.1 M3E collapsing top app bar: once the large page title has scrolled under the status bar a compact bar (surface
     *  container, back button + title-large) fades in, pinned under the status bar. Tapping its back button goes back. */
    private fun pinnedBar(g: G2, sv: ScrollView) {
        if (!Theme.clean) return
        val p = pages.lastOrNull() ?: return; if (p.sv !== sv) return
        val k = collapseOf(sv); pinnedK = k; if (k <= 0f) return
        val m = M3.c; val y = topInset; val bh = 56f
        g.exact { e ->
            e.save(); e.alphaLayer((k * 3f).coerceAtMost(1f)); e.rect(0f, y, w, bh, m.surfaceContainer); e.rect(0f, y + bh - 1f, w, 1f, C.a(m.outlineVariant, .6f)); e.restore()
            e.save(); e.alphaLayer(k)
            Icons.draw(e, "back", w - insR - 28f, y + bh / 2, 24f, m.onSurface)
            e.textFit(p.title, w - insR - 60f, y + bh / 2, contentW - 80f, M3.T.TITLE_L, m.onSurface, 1, 3)
            e.restore() }
    }
    @Volatile private var pinnedK = 0f
    /** 0 = large title (page top), 1 = collapsed into the bar: the large title's last line passes under the 56 dp bar. */
    private fun collapseOf(sv: ScrollView): Float { val hdr = ((sv.content as? Column)?.items?.firstOrNull() as? PageHeader) ?: return ((sv.pos - 40f) / 40f).coerceIn(0f, 1f)
        val start = hdr.titleBottom() - 56f - 24f; return ((sv.pos - start) / 32f).coerceIn(0f, 1f) }
    private fun drawPage(g: G2, sv: ScrollView, t: Float, covered: Boolean = true, under: Page? = null, origin: FloatArray? = null) {
        g.save()
        // v13.1.6 container transform (card → page): the page's container grows from the tapped card's bounds to the screen (corner
        // 24 → 0 dp) while its content fades in. The content is drawn at its final place the whole time — revealed, never moved.
        // Without an origin (opened from code / a menu) the page just fades in; there is no sideways slide any more.
        if (origin != null && t < .999f) { val e = t.coerceIn(0f, 1f)
            val x0 = origin[0] * (1f - e); val y0 = origin[1] * (1f - e)
            val x1 = (origin[0] + origin[2]) + (w - origin[0] - origin[2]) * e; val y1 = (origin[1] + origin[3]) + (h - origin[1] - origin[3]) * e
            // perf: a rectangular reveal (the corner radius used to morph 24 → 0 dp through a shape clip on every primitive of the page)
            g.clipRect(x0, y0, x1 - x0, y1 - y0)
            g.alphaLayer((e / .35f).coerceIn(0f, 1f))   // the container is opaque early; the content fades in under it
        } else g.alphaLayer(((t - .05f) / .6f).coerceIn(0f, 1f))
        // v10: with the render-thread backdrop the page is transparent once nothing else is drawn beneath it (the
        // backdrop shows through); while a section or dialog is underneath it gets an opaque wash so nothing bleeds through.
        if (!SeasonFx.external) { g.rect(0f, 0f, w, h, C.a(Theme.BG, .92f)); bg.draw(g, w, h, sv.pos) }
        // v12.0.11 (bug 10): while a page slides in it gets the SAME backdrop the render thread shows once it settles (was a flat
        // Theme.BG wash → a visible colour jump at the end of every page-open in Classic Astro, whose backdrop is parchment / night sky)
        else if (covered || t < .999f) { bg.draw(g, w, h, sv.pos, fx = false) }   // particles stay on the render thread only (no shared state across threads) else backdropScroll = sv.pos
        under?.skel?.let { sk -> val k = 1f - ((Ui.now - under.skelGone) / 200f).coerceIn(0f, 1f)
            if (k <= 0f) under.skel = null else { sk.pos = sv.pos; ((sk.content as? Column)?.items?.firstOrNull())?.visible = false; g.save(); g.alphaLayer(k); drawSv(g, sk); g.restore(); Ui.frame() } }
        // 13.2.3 (owner: two titles drawn over each other mid-scroll): ONE title at any scroll offset — the large title fades out exactly as
        // the compact bar's title fades in (alpha sum = 1) and the bar's surface is opaque while its title shows, so nothing ghosts through
        PageHeader.collapseK = if (Theme.clean && pages.lastOrNull()?.sv === sv) collapseOf(sv) else 0f
        drawSv(g, sv); pinnedBar(g, sv); g.restore(); PageHeader.collapseK = 0f
        g.save(); g.alphaLayer(t); statusScrim(g); g.restore()
    }

    // horizontal fling between sections (jelly transition); evaluated on release so taps, scrolls and sliders keep working
    private var fx = 0f; private var fy = 0f; private var ft = 0L
    private var claimed = false
    private var pinnedDown = false
    override fun touch(e: TouchEvent): Boolean {
        if (pages.isNotEmpty() && dialogs.isEmpty() && pinnedK > .5f && Theme.clean) {   // collapsed app bar back button
            if (e.type == Ev.DOWN) pinnedDown = e.y in topInset..(topInset + 56f) && e.x > w - insR - 64f && e.x <= w - insR
            if (pinnedDown) { if (e.type == Ev.UP) { pinnedDown = false; Ui.haptic(); back() }; if (e.type == Ev.CANCEL) pinnedDown = false; return true }
        }
        if (e.type == Ev.DOWN) claimed = false
        val r = router.dispatch(e)
        if (Ui.holdScroll) claimed = true   // a slider/pan owned this gesture → never a section swipe
        if (dialogs.isEmpty() && pages.isEmpty() && current != 4 && !Simple.on && s.kv.bool("ui.swipe", true)) when (e.type) {
            Ev.DOWN -> { fx = e.x; fy = e.y; ft = e.time }
            Ev.UP -> { val dx = e.x - fx; val dy = e.y - fy
                if (!claimed && kotlin.math.abs(dx) > 90f && kotlin.math.abs(dx) > 2.4f * kotlin.math.abs(dy) && e.time - ft < 450 && e.y < nav.y) {
                    val n = if (dx > 0) current + 1 else current - 1   // RTL: the next tab sits to the left
                    if (n in 0 until sections.size) { Ui.haptic(); select(n) } } }
            else -> {}
        }
        return r
    }

    fun showDialog(d: Dialog) { d.onClosed = { dialogs.remove(d); Ui.frame(); backChanged() }; placeDialog(d); dialogs += d; Ui.frame(); backChanged() }
    fun toast(t: String) { toastText = t; toastT = 0f; Ui.frame() }

    /** Back press: closes a dialog, else returns to Today; false = let the system finish. */
    override fun back(): Boolean {
        if (dialogs.isNotEmpty()) { dialogs.last().dismiss(); backChanged(); return true }
        if (closeFeature()) return true
        if (current != 0) { select(0); return true }
        return false
    }

    /** Called after the user's font, theme or size changed. */
    fun restyle() { restyledSinceChange = true; applyPrefs(); val pos = screens[current]?.pos ?: 0f; for (i in screens.indices) screens[i] = null; ensure(current); screens[current]?.pos = pos; if (pages.isNotEmpty()) rebuildFeature(); Ui.frame() }

    val today get() = Providers.today.today(nowMs(), s.lat.toDouble(), s.lon.toDouble(), WLegacy.zone(s).id)
}

/** Back header of a feature page: round back button (right, RTL) + title and subtitle. */
class PageHeader(val title: String, val sub: String, val onBack: () -> Unit) : Node() {
    companion object { /** 13.2.3: how far the top page's large title has collapsed into the pinned bar (set by NojumApp while drawing). */ @JvmStatic var collapseK = 0f }
    /** Bottom (dp, from the header top) of the large title lines. */
    fun titleBottom(): Float = 56f + titleLines.size * Theme.ts(M3.T.HEADLINE_M) * M3.T.LH_HEADLINE
    /** review H2: the back button, then the page title as a heading. */
    override fun semantics(o: SemOut): Boolean {
        if (Theme.clean) o.button(Sem.BACK, w - 52f, 0f, 52f, 56f, tapX = w - 24f, tapY = 28f) else o.button(Sem.BACK, w - 52f, 4f, 52f, 52f, tapX = w - 22f, tapY = 30f)
        o.text(title, 0f, if (Theme.clean) 56f else 0f, if (Theme.clean) w else w - 58f, h - (if (Theme.clean) 56f else 0f), heading = true)
        if (sub.isNotEmpty()) o.text(sub, 0f, h - 24f, w, 24f)
        return true }
    override fun semText(): String = title
    private var down = false
    private val ps = M3.Motion.fastSpatial(0f)
    /** v10: a subtitle that does not fit on one line wraps (measured) instead of running off-screen or being truncated. */
    private var subLines: List<String> = listOf(sub); private var titleLines: List<String> = listOf(title)
    override fun measure(width: Float): Float { w = width; val g = Measure.g
        if (Theme.clean) {   // v13.1 M3E medium flexible top app bar: 56 dp row with the navigation button, then a headline title + subtitle
            titleLines = if (g == null) listOf(title) else g.wrap(title, w - 8f, M3.T.HEADLINE_M, 3).take(3)
            subLines = if (sub.isEmpty()) emptyList() else if (g == null) listOf(sub) else g.wrap(sub, w - 8f, M3.T.BODY_M, 0)
            h = 56f + titleLines.size * Theme.ts(M3.T.HEADLINE_M) * M3.T.LH_HEADLINE + subLines.size * Theme.ts(M3.T.BODY_M) * 1.5f + 10f; return h }
        subLines = if (sub.isEmpty() || g == null || g.textWidth(sub, 12.5f) <= w - 58f - 8f) listOf(sub) else g.wrap(sub, w - 58f - 8f, 12.5f, 0)
        h = 70f + (subLines.size - 1) * 19f; return h }
    override fun draw(g: G2) {
        if (Theme.clean) {
            val m = M3.c; ps.target = if (down) 1f else 0f; val k = ps.step(); if (abs(ps.vel) > .01f || abs(k - ps.target) > .003f) Ui.frame()
            g.exact { e ->
                // tonal icon button: circle that squashes toward a rounded square while pressed (M3E shape morph)
                e.fillPath(if (k < .01f) Shapes.cached("circle", w - 24f, 28f, 24f) else Shapes.morph("circle", "square", k, w - 24f, 28f, 24f), m.surfaceContainerHigh)
                if (k > .01f) e.circle(w - 24f, 28f, 24f, C.a(m.onSurface, M3.State.PRESSED * k.coerceIn(0f, 1f)))
                Icons.draw(e, "back", w - 24f, 28f, 24f, m.onSurface)
                val tlh = Theme.ts(M3.T.HEADLINE_M) * M3.T.LH_HEADLINE; var y = 56f + tlh / 2
                val ta = 1f - collapseK; if (ta > 0f) { e.save(); if (ta < 1f) e.alphaLayer(ta); for (l in titleLines) { e.textFit(l, w - 4f, y, w - 8f, M3.T.HEADLINE_M, m.onSurface, 1, 3); y += tlh }; e.restore() } else y += tlh * titleLines.size
                val slh = Theme.ts(M3.T.BODY_M) * 1.5f; y += slh / 2 - tlh / 2 + 2f
                for (l in subLines) { e.text(l, w - 4f, y, M3.T.BODY_M, m.onSurfaceVariant, 1, 0); y += slh } }
            return
        }
        g.circle(w - 22f, 30f, 22f, if (down) C.a(Theme.accent, .3f) else 0x1AFFFFFF); g.strokeCircle(w - 22f, 30f, 22f, 1f, Theme.HAIRLINE)
        Icons.draw(g, "back", w - 22f, 30f, 20f, Theme.TEXT, 2f)
        g.glowText(title, w - 58f, 24f, 22f, Theme.TEXT, C.a(Theme.accent, .5f), 10f, 1, 2)
        if (sub.isNotEmpty()) subLines.forEachIndexed { i, l -> g.text(l, w - 58f, 52f + i * 19f, 12.5f, Theme.TEXT2, 1, 0) }
    }
    override fun onTouch(e: TouchEvent): Boolean {
        if (e.x < w - 60f || (Theme.clean && e.y > 56f)) return false
        when (e.type) { Ev.DOWN -> down = true; Ev.UP -> { if (down) { Ui.haptic(); onBack() }; down = false }; Ev.CANCEL -> down = false; else -> {} }
        Ui.frame(); return true
    }
}

/**
 * 13.2.1: duplicate tool pages merged — one page per function. A removed page's id still opens the kept page (deep links, widgets,
 * search, saved start page), its menu entries are gone, and its settings are carried over to the kept page once, at startup.
 *  - «قمر در عقرب (فهرست)» scorpio → «قمر در عقرب» qamar6 (same 12-month list, plus the three methods side by side)
 *  - «ساعت‌ها» clocks (ClockStudio) → «گالری ساعت‌ها» clocks6: analog/digital choice carried over (clock.analog → clock6.digital);
 *    the style indexes are not carried (the two pages draw different clock sets); AOD has its own page (aod)
 *  - classic «فاصله تا دریا» sea and «مدیریت اعلان‌ها» notifs registrations: shadowed by the v12 pages with the same ids (never reachable);
 *    their registrations were removed, the v12 pages stay
 */
object Merge1321 {
    val ALIAS = mapOf("scorpio" to "qamar6", "clocks" to "clocks6")
    private const val FLAG = "merge1321.done"
    fun migrate(kv: KV) {
        if (kv.bool(FLAG, false)) return
        try {
            if (kv.raw("clock.analog") != null && kv.raw("clock6.digital") == null) kv.put("clock6.digital", !kv.bool("clock.analog", true))
            ALIAS[kv.str("ui.startPage", "")]?.let { kv.put("ui.startPage", it) }
        } catch (_: Throwable) {}
        kv.put(FLAG, true)
    }
}
