package ir.nojum.calendar.gfx.ui

import ir.nojum.calendar.gfx.data.Providers
import kotlin.math.abs

/**
 * Root of the custom-drawn app UI: flat page colour, five sections behind a floating bottom nav, dialog overlay.
 * Pure Kotlin. The Android host (app/UiHostView) and the JVM preview harness drive it identically:
 *   layout(wDp, hDp, topInset, bottomInset) → draw(g) each frame → touch(e).
 */
class NojumApp(val host: UiHost) : UiSurface {
    val s = host.settings
    var w = 412f; var h = 915f; var topInset = 24f; var bottomInset = 16f
    var nowMs: () -> Long = { System.currentTimeMillis() }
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
        nav.x = 0f; nav.measure(w); nav.y = h - bottomInset - nav.h }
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
    private val ALIAS = mapOf("saadnahs" to "saad122", "saadcal" to "saad122", "month-ikh" to "saad122", "activity-hours" to "saad122")
    private fun lookup(id0: String): FeatRef? { dynPages[id0]?.let { return it }; val id = ALIAS[id0] ?: id0; return lookup0(id) }
    /** v13: pages built by the shell itself (day details, reminders) — opened like feature pages, with the same back header. */
    private val dynPages = HashMap<String, FeatRef>()
    fun openPage(id: String, title: String, sub: String, build: (NojumApp) -> MutableList<Node>) { Rs.app { dynPages[id] = FeatRef(title, sub, build); openFeature(id) } }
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
    fun featureContent(id: String): MutableList<Node>? = try { lookup(id)?.let { f -> noCity(id, f.title, f.build) } } catch (t: Throwable) { onError?.invoke("feature $id", t); null }
    /** v13.1.5 (no default city): while no city is chosen, a page about the user's place — listed in [NoCity.PAGES] or found reading
     *  the place while it builds — shows «شهر را انتخاب کنید» with a tap to the city picker instead of values for a place never chosen. */
    private fun noCity(id: String, title: String, build: (NojumApp) -> MutableList<Node>): MutableList<Node> {
        if (s.hasPlace || id in NoCity.SELF) return build(this)
        if (id in NoCity.PAGES) return NoCity.page(this, "«$title»")
        NoCity.touched = false
        val c = build(this)
        return if (NoCity.touched) NoCity.page(this, "«$title»") else c
    }
    /** Harness (v13.1.2): the top-most visible surface — "dialog:<title>" when a dialog/sheet is on top, else "page:<id>", else "section". */
    val topSurface: String get() = if (dialogs.isNotEmpty()) "dialog:" + dialogs.last().title else pages.lastOrNull()?.let { "page:" + it.id } ?: "section"
    /** Harness: number of open dialogs and the current toast text. */
    val dialogCount: Int get() = dialogs.size
    val toastNow: String? get() = pendingToast ?: toastText
    private class Page(val id: String, val title: String, val sub: String, var sv: ScrollView, val anim: Spring = M3.Motion.stdSpatial(0f).also { it.target = 1f }) {
        /** v13.1.2: sheets that were open when this page was opened (restored on close). */
        var underDialogs: List<Dialog>? = null
        /** v13.1 instant open: the page appears at once with its header + a content-shaped skeleton; the real content is built on
         *  the frame after (never between the tap and the first visual response). */
        var loading = false; var openedAt = 0L; var skelFrames = 0
    }
    private val pages = ArrayList<Page>()
    private var closing: Page? = null
    /** Id of the feature page on top, or null when a section is showing. */
    val currentFeature: String? get() = pages.lastOrNull()?.id

    private fun buildPage(id: String, title: String, sub: String, content: List<Node>, stagger: Boolean = false): ScrollView {
        val items = ArrayList<Node>(); items += PageHeader(title, sub) { back() }; items.addAll(content)
        val col = RCol(items, gap = 14f * Theme.gapK, section = false); if (stagger) col.enterAt = Ui.now   // responsive: margins / centred ≥ 600 dp
        val sv = ScrollView(col, topInset = topInset, bottomInset = bottomInset + 24f)
        sv.viewportH = h; sv.measure(w); return sv
    }

    /** Opens feature [id] (see feat/FeatureIndex) as a full-screen page over the current section.
     *  v13.1: the transition starts on the tap's own frame with the page header and an M3E skeleton; the content is built on the
     *  next frame and fades / rises in (staggered). Open latency to first visual response = one frame. */
    fun openFeature(id: String) { Rs.app {
        val f = lookup(id)
        if (f == null) { toast("این بخش در دسترس نیست"); return }
        val pg = Page(id, f.title, f.sub, buildPage(id, f.title, f.sub, listOf(Skeleton())))
        // v13.1.2 (occasion tap): a page opened from a dialog / bottom sheet goes ON TOP of it — the open sheets are put aside and
        // come back when this page is closed (unless the sheet itself was dismissed by the button that opened the page)
        if (dialogs.isNotEmpty()) { pg.underDialogs = ArrayList(dialogs); dialogs.clear() }
        pg.loading = true; pg.openedAt = Ui.now; pages += pg; Ui.frame(); onPageChange?.invoke()
    } }
    /** Host hook: the page on top changed (sensors / location / bars follow it; replaces the old 1 Hz poll). */
    var onPageChange: (() -> Unit)? = null
    /** Builds the content of a page that opened with a skeleton (called from draw, after the first transition frame). */
    private fun finishOpen(pg: Page) {
        pg.loading = false
        val f = lookup(pg.id) ?: return
        val t0 = System.nanoTime()
        val content = try { noCity(pg.id, pg.title, f.build) } catch (t: Throwable) { onError?.invoke("feature ${pg.id}", t); pages.remove(pg); toast("این بخش فعلاً در دسترس نیست"); return }
        pg.sv = buildPage(pg.id, pg.title, pg.sub, content, stagger = true)
        lastOpenMs = (System.nanoTime() - t0) / 1e6; Ui.frame()
    }
    /** Build + layout time of the last opened page (ms), for the perf harness. */
    @Volatile var lastOpenMs = 0.0
    /** True while a page is still showing its skeleton. */
    val pageLoading: Boolean get() = pages.lastOrNull()?.loading == true

    /** Rebuilds the feature page on top (keeps the scroll position). */
    fun rebuildFeature() { Rs.app {
        val p = pages.lastOrNull() ?: return
        val f = lookup(p.id) ?: return
        val pos = p.sv.pos
        val content = try { noCity(p.id, p.title, f.build) } catch (t: Throwable) { onError?.invoke("feature ${p.id}", t); return }
        p.sv = buildPage(p.id, p.title, p.sub, content); p.sv.pos = pos; Ui.frame()
    } }
    fun closeFeature(): Boolean { Rs.app { val p = pages.removeLastOrNull() ?: return false; closing = p
        p.underDialogs?.filter { !it.closing }?.forEach { d -> d.w = w; d.h = h; d.measure(w); dialogs += d }; p.underDialogs = null; p.anim.target = 0f
        // v13.1.5: a city chosen in the picker shows at once on the pages under it (their «شهر را انتخاب کنید» state is rebuilt)
        val sig = "${s.placeName}|${s.lat}|${s.lon}"; if (sig != placeSig) { placeSig = sig; rebuild() }
        Ui.frame(); onPageChange?.invoke(); return true } }
    private var placeSig = "${s.placeName}|${s.lat}|${s.lon}"
    /** Error sink (Android host logs it). */
    var onError: ((String, Throwable) -> Unit)? = null

    init { applyPrefs() }

    /** Applies every persisted preference to the theme and the data layer. */
    /** v13.1 instant apply: called (debounced) after any appearance / calendar / format setting is written. */
    fun liveApply() { Ui.cacheGen++; restyle() }
    fun applyPrefs() {
        Sources.kv = s.kv
        Theme.load(s)
        ir.nojum.calendar.gfx.data.EarthTex.labels = s.kv.bool("earth.labels", true)
        try { ir.nojum.calendar.gfx.data.Real.configure(s.hijriMethod, s.prayerMethod, s.showIntlDays, s.showAstroEvents); ir.nojum.calendar.gfx.data.Real.hijriAtMaghrib = s.kv.bool("cal.hijriMaghrib", false)
            ir.nojum.calendar.gfx.data.Real.setHijriAdjust(s.kv.int("cal.hijriAdj", 0), s.kv.str("cal.hijriStarts", "")) } catch (_: Throwable) {}
        try { ir.nojum.calendar.gfx.data.Real.setPrayer(PrayerPrefs.settings(s.kv)); ir.nojum.calendar.gfx.data.Real.elevM = s.kv.float("place.elev", 0f).toDouble() } catch (_: Throwable) {}
        DateFmt.load(s.kv)
        fixNav()
        if (w > 0f) { nav.x = 0f; nav.measure(w); nav.y = h - bottomInset - nav.h }   // «سبک منوی پایین»: each look has its own height
    }

    fun select(i: Int) { Rs.app { if (i == current) return; prev = current; current = i; nav.selected = i; trans.snap(0f); trans.target = 1f; ensure(i)
        (screens[i]?.content as? Column)?.enterAt = Ui.now; onSection?.invoke(i); Ui.frame() } }
    /** Host hook: the visible section changed (cancels / prewarms off-thread work, e.g. sky renders). */
    var onSection: ((Int) -> Unit)? = null

    fun rebuild() { Rs.app { val pos = screens[current]?.pos ?: 0f; for (i in screens.indices) screens[i] = null; ensure(current); screens[current]?.pos = pos; if (pages.isNotEmpty()) rebuildFeature(); Ui.frame() } }

    private fun ensure(i: Int) {
        if (screens[i] == null) {
            val content = try { if (Simple.on) when (i) { 0 -> Simple.home(this); 1 -> Simple.month(this); else -> Simple.settings(this) } else when (i) {
                0 -> Home13.build(this)
                1 -> Cal13.build(this)
                2 -> Sky13.build(this)
                3 -> ToolsScreen.build(this)
                else -> SettingsScreen.build(this) } }
                catch (t: Throwable) { onError?.invoke("section $i", t); mutableListOf<Node>(Header(sections[i].second, "این بخش فعلاً در دسترس نیست")) }
            val navBand = bottomInset + nav.h + nav.clipGap   // «سبک منوی پایین»: cut by a flat bar's hairline, 12–16 dp (with the window width) above a floating look
            // glass looks: the page runs under the bar (not clipped — the glass shows it blurred); its padding still ends 16 dp above
            // the bar's highest point (hump / circle), so the last card can always be scrolled clear of it
            screens[i] = ScrollView(RCol(content, gap = 12f * Theme.gapK, section = true).also { if (Motion.on("enter")) it.enterAt = Ui.now }, topInset = topInset, bottomInset = navBand + 6f, clipBottom = if (nav.seeThrough) 0f else navBand)   // v13.1: 16 dp margins, 12 dp gutters (one grid)
            if (i == 0) screens[i]!!.let { sv -> sv.onRefresh = { Home13.refreshWeather(this); Ui.cacheGen++; rebuild() }; sv.refreshing = { Home13.wxBusy } }
        }
        val sv = screens[i]!!; sv.viewportH = h; sv.measure(w)
    }

    override fun layout(wDp: Float, hDp: Float, top: Float, bottom: Float) { Rs.app {
        val changed = wDp != w || hDp != h || top != topInset || bottom != bottomInset
        w = wDp; h = hDp; topInset = top; bottomInset = bottom; rootNode.w = w; rootNode.h = h; Rs.winW = w; Rs.winH = h
        if (changed) for (i in screens.indices) screens[i] = null
        nav.x = 0f; nav.measure(w); nav.y = h - bottomInset - nav.h   // the bar sits on the gesture-bar inset (floating looks keep their own gap above it). v12.2: nav measured first → the screens' nav band uses its real height
        ensure(current)
        for (d in dialogs) { d.w = w; d.h = h; d.measure(w) }
        if (changed) for (p in pages) { val pos = p.sv.pos; val f = lookup(p.id)
            val content = try { f?.build?.invoke(this) } catch (t: Throwable) { null }
            if (content != null) { p.sv = buildPage(p.id, p.title, p.sub, content); p.sv.pos = pos } else { p.sv.viewportH = h; p.sv.measure(w) } }
        else for (p in pages) { p.sv.viewportH = h; p.sv.measure(w) }   // content changed height (Feat.relayoutNow)
    } }

    fun relayoutCurrent() { Rs.app { screens[current]?.let { it.measure(w) } } }

    override fun draw(g0: G2) { Rs.app {
        val g: G2 = if (Theme.isLight) LightAdapt(g0) else DarkAdapt(g0)   // v12.0.12 bug 18
        Measure.g = g
        // v13.1 perf: the tap's first frame shows the page with its skeleton (tap-to-first-frame stays short); the content is built
        // on the frame after it (it used to be built inside the first frame, so the skeleton never reached the screen)
        pages.lastOrNull()?.let { if (it.loading) { if (it.skelFrames >= 1 && Ui.now > it.openedAt) finishOpen(it) else { it.skelFrames++; Ui.frame() } } }
        val sv = screens[current] ?: run { ensure(current); screens[current]!! }
        // v6 perf: a fully opened feature page covers the section — don't render the section (and its live cards) underneath
        val topP = pages.lastOrNull()
        if (topP != null && closing == null && topP.anim.value >= .999f && kotlin.math.abs(topP.anim.vel) < .01f && dialogs.isEmpty()) {
            drawPage(g, topP.sv, 1f, covered = false); drawToast(g); return
        }
        // «سبک منوی پایین» glass looks: the page (background, section, status scrim) is captured so the bar can blur what is behind it
        // (Android 12+; elsewhere backdropBegin is false and the bar uses its solid translucent fill)
        val navShown = pages.isEmpty() || (pages.last().anim.value < 1f)
        val rec = nav.seeThrough && navShown && g.backdropBegin(); nav.backdrop = rec
        try {
        g.exact { e -> if (Simple.on) Simple.paintBg(e, w, h) else e.rect(0f, 0f, w, h, Theme.BG or 0xFF000000.toInt()) }   // minimal: flat page colour
        if (!Motion.on("transition")) { trans.snap(1f); pages.forEach { it.anim.snap(it.anim.target) }; closing?.anim?.snap(closing!!.anim.target) }   // v13.1.2 «جابه‌جایی صفحه‌ها» off
        val t = trans.step().coerceIn(0f, 1f)
        if ((t < 1f || kotlin.math.abs(trans.value - 1f) > .003f || kotlin.math.abs(trans.vel) > .01f) && prev >= 0) { Ui.frame()
            // M3 shared-axis X (RTL): outgoing fades out over the first 35 % while moving 30 dp, incoming fades in and travels 30 dp
            val outA = (1f - t / .35f).coerceIn(0f, 1f); val inA = ((t - .2f) / .8f).coerceIn(0f, 1f)
            if (outA > 0f) screens[prev]?.let { p -> g.save(); g.alphaLayer(outA); g.translate(if (current > prev) 30f * t else -30f * t, 0f); p.draw(g); g.restore() }
            g.save(); g.alphaLayer(inA); val tr = trans.value; g.translate(if (current > prev) -30f * (1 - tr) else 30f * (1 - tr), 0f); sv.draw(g); g.restore()
        } else sv.draw(g)
        // top scrim so content fades under the status bar
        statusScrim(g)
        } finally { if (rec) g.backdropEnd() }
        val top = pages.lastOrNull()
        val pt = top?.anim?.step()?.coerceIn(0f, 1f) ?: 0f
        if (top == null || pt < 1f) { g.save(); g.translate(nav.x, nav.y); nav.draw(g); g.restore() }
        closing?.let { c -> val ct = c.anim.step().coerceIn(0f, 1f)
            if (ct <= 0.01f && c.anim.target == 0f) closing = null else { drawPage(g, c.sv, ct); Ui.frame() } }
        if (top != null) { drawPage(g, top.sv, pt); if (pt < 1f) Ui.frame() }
        val list = ArrayList(dialogs)
        for (d in list) d.draw(g)
        drawToast(g)
    } }

    private fun drawToast(g: G2) {
        pendingToast?.let { toastText = it; toastT = 0f; pendingToast = null }
        if (toastText != null) {
            toastT += Ui.dt; val a = when { toastT < .25f -> toastT / .25f; toastT > 2.2f -> (2.5f - toastT) / .3f; else -> 1f }.coerceIn(0f, 1f)
            if (toastT > 2.5f) toastText = null else {
                val ty = nav.y - 56f
                g.save(); g.alphaLayer(a)
                g.exact { e -> val sw = minOf(w - 32f, e.textWidth(toastText!!, M3.T.BODY_M, 0) + 48f); val sy = ty + 4f * (1f - a)   // snackbar: inverse surface, small corners, body text
                    GlassCard.elevated(e, (w - sw) / 2, sy, sw, 48f, M3.R.XS, M3.c.inverseSurface); e.textFit(toastText!!, w / 2, sy + 24f, sw - 32f, M3.T.BODY_M, M3.c.inverseOnSurface, 0, 0) }
                g.restore(); Ui.frame()
            }
        }
        }

    /** The status-bar band: solid page colour exactly as tall as the status bar (content is also clipped below it in ScrollView). */
    private fun statusScrim(g: G2) { g.exact { e -> e.rect(0f, 0f, w, topInset, Theme.BG or 0xFF000000.toInt()) } }
    /** v13.1 M3E collapsing top app bar: once the large page title has scrolled under the status bar a compact bar (surface
     *  container, back button + title-large) fades in, pinned under the status bar. Tapping its back button goes back. */
    private fun pinnedBar(g: G2, sv: ScrollView) {
        val p = pages.lastOrNull() ?: return; if (p.sv !== sv) return
        val k = ((sv.pos - 40f) / 40f).coerceIn(0f, 1f); pinnedK = k; if (k <= 0f) return
        val m = M3.c; val y = topInset; val bh = 56f
        g.exact { e -> e.save(); e.alphaLayer(k)
            e.rect(0f, y, w, bh, m.surface); e.rect(0f, y + bh - .5f, w, 1f, m.outlineVariant)
            Icons.draw(e, "back", w - 28f, y + bh / 2, 24f, m.onSurface)
            e.textFit(p.title, w - 60f, y + bh / 2, w - 80f, M3.T.TITLE_L, m.onSurface, 1, 3)
            e.restore() }
    }
    @Volatile private var pinnedK = 0f
    private fun drawPage(g: G2, sv: ScrollView, t: Float, covered: Boolean = true) {
        g.save(); g.alphaLayer(((t - .05f) / .6f).coerceIn(0f, 1f))
        g.exact { e -> e.rect(0f, 0f, w, h, Theme.BG or 0xFF000000.toInt()) }   // minimal: an opaque page in the page colour
        g.translate(-(1f - t) * 24f, 0f); sv.draw(g); pinnedBar(g, sv); g.restore()
        g.save(); g.alphaLayer(t); statusScrim(g); g.restore()
    }

    // horizontal fling between sections (jelly transition); evaluated on release so taps, scrolls and sliders keep working
    private var fx = 0f; private var fy = 0f; private var ft = 0L
    private var claimed = false
    private var pinnedDown = false
    override fun touch(e: TouchEvent): Boolean { Rs.app {
        if (pages.isNotEmpty() && dialogs.isEmpty() && pinnedK > .5f) {   // collapsed app bar back button
            if (e.type == Ev.DOWN) pinnedDown = e.y in topInset..(topInset + 56f) && e.x > w - 60f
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
    } }

    fun showDialog(d: Dialog) { Rs.app { d.onClosed = { dialogs.remove(d); Ui.frame() }; d.w = w; d.h = h; d.measure(w); dialogs += d; Ui.frame() } }
    /** review 2-L8: callable from any thread — the text is handed over to the draw (UI) thread, which owns toastText / toastT. */
    @Volatile private var pendingToast: String? = null
    fun toast(t: String) { pendingToast = t; Ui.frame(); Ui.poke?.invoke() }

    /** Back press: closes a dialog, else returns to Today; false = let the system finish. */
    override fun back(): Boolean { Rs.app {
        if (dialogs.isNotEmpty()) { dialogs.last().dismiss(); return true }
        if (closeFeature()) return true
        if (current != 0) { select(0); return true }
        return false
    } }

    /** Called after the user's font, theme or size changed. */
    fun restyle() { Rs.app { applyPrefs(); val pos = screens[current]?.pos ?: 0f; for (i in screens.indices) screens[i] = null; ensure(current); screens[current]?.pos = pos; if (pages.isNotEmpty()) rebuildFeature(); Ui.frame() } }

    val today get() = Providers.today.today(nowMs(), s.lat.toDouble(), s.lon.toDouble(), WLegacy.zone(s).id)
}

/** Back header of a feature page: back icon (right, RTL) + title and subtitle. */
class PageHeader(val title: String, val sub: String, val onBack: () -> Unit) : Node(), FullSpan {
    private var down = false
    private val ps = M3.Motion.fastSpatial(0f)
    /** v10: a subtitle that does not fit on one line wraps (measured) instead of running off-screen or being truncated. */
    private var subLines: List<String> = listOf(sub); private var titleLines: List<String> = listOf(title)
    /** Back row height (responsive, ≥ 48 dp touch target). */
    private fun bar() = Rs.touch(Rs.sp(56f))
    private var one = false
    override fun measure(width: Float): Float { w = width; val g = Measure.g
        // minimal page bar: back row, then the headline title; the subtitle shares the title's row when both fit (owner: no
        // stacking), else it wraps under it
        one = g != null && sub.isNotEmpty() && g.textWidth(title, M3.T.HEADLINE_M, 3) + 16f + g.textWidth(sub, M3.T.BODY_M, 0) <= w - 8f
        titleLines = if (g == null) listOf(title) else g.wrap(title, w - 8f, M3.T.HEADLINE_M, 3).take(3)
        subLines = if (sub.isEmpty() || one) emptyList() else if (g == null) listOf(sub) else g.wrap(sub, w - 8f, M3.T.BODY_M, 0)
        h = bar() + titleLines.size * Theme.ts(M3.T.HEADLINE_M) * M3.T.LH_HEADLINE + subLines.size * Theme.ts(M3.T.BODY_M) * 1.5f + Rs.sp(10f); return h }
    override fun draw(g: G2) {
        val m = M3.c; ps.target = if (down) 1f else 0f; val k = ps.step(); if (abs(ps.vel) > .01f || abs(k - ps.target) > .003f) Ui.frame()
        val b = bar()
        g.exact { e ->
            if (k > .01f) e.circle(w - 24f, b / 2, 22f, C.a(m.onSurface, .06f * k.coerceIn(0f, 1f)))
            Icons.draw(e, "back", w - 24f, b / 2, Rs.icon(24f), m.onSurface, 1.8f)
            val tlh = Theme.ts(M3.T.HEADLINE_M) * M3.T.LH_HEADLINE; var y = b + tlh / 2
            for (l in titleLines) { e.textFit(l, w - 4f, y, w - 8f, M3.T.HEADLINE_M, m.onSurface, 1, 3); y += tlh }
            if (one) e.text(sub, w - 4f - e.textWidth(title, M3.T.HEADLINE_M, 3) - 16f, b + tlh / 2 + 2f, M3.T.BODY_M, Theme.TEXT3, 1, 0)
            val slh = Theme.ts(M3.T.BODY_M) * 1.5f; y += slh / 2 - tlh / 2 + 2f
            for (l in subLines) { e.text(l, w - 4f, y, M3.T.BODY_M, Theme.TEXT3, 1, 0); y += slh } }
    }
    override fun onTouch(e: TouchEvent): Boolean {
        if (e.x < w - 60f || (e.y > bar())) return false
        when (e.type) { Ev.DOWN -> down = true; Ev.UP -> { if (down) { Ui.haptic(); onBack() }; down = false }; Ev.CANCEL -> down = false; else -> {} }
        Ui.frame(); return true
    }
}
