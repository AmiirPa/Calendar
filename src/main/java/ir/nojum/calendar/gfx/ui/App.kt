package ir.nojum.calendar.gfx.ui

import ir.nojum.calendar.gfx.data.Providers

/**
 * Root of the custom-drawn app UI: starfield backdrop, five sections behind a floating bottom nav, dialog overlay.
 * Pure Kotlin. The Android host (app/UiHostView) and the JVM preview harness drive it identically:
 *   layout(wDp, hDp, topInset, bottomInset) → draw(g) each frame → touch(e).
 */
class NojumApp(val host: UiHost) : UiSurface {
    val s = host.settings
    val bg = Starfield()
    var w = 412f; var h = 915f; var topInset = 24f; var bottomInset = 16f
    var nowMs: () -> Long = { System.currentTimeMillis() }
    /** v13: five destinations in the floating toolbar — today (bento), calendar, sky, tools (incl. reminders), settings. */
    val sections = listOf("home" to "امروز", "calendar" to "تقویم", "planet" to "آسمان", "grid" to "ابزارها", "settings" to "تنظیمات")
    var current = 0
    private var prev = -1
    private val trans = Spring(1f, 190f, 15f)
    private val screens = arrayOfNulls<ScrollView>(5)
    val nav = BottomNav(sections, 0) { select(it) }
    private val dialogs = ArrayList<Dialog>()
    private var toastText: String? = null; private var toastT = 0f
    private val router = TouchRouter { rootNode }
    private val rootNode = object : Node() {
        override val kids: List<Node> get() = if (dialogs.isNotEmpty()) listOf(dialogs.last()) else if (pages.isNotEmpty()) listOf(pages.last().sv) else listOfNotNull(screens[current], nav)
        override fun draw(g: G2) {}
    }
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
    private class Page(val id: String, val title: String, val sub: String, var sv: ScrollView, val anim: Spring = Spring(0f, 260f, 28f).also { it.target = 1f })
    private val pages = ArrayList<Page>()
    private var closing: Page? = null
    /** Id of the feature page on top, or null when a section is showing. */
    val currentFeature: String? get() = pages.lastOrNull()?.id

    private fun buildPage(id: String, title: String, sub: String, content: List<Node>): ScrollView {
        val items = ArrayList<Node>(); items += PageHeader(title, sub) { back() }; items.addAll(content)
        val sv = ScrollView(Column(items, gap = 14f * Theme.gapK, pad = 16f, padTop = 8f, padBottom = 8f), topInset = topInset, bottomInset = bottomInset + 24f)
        sv.viewportH = h; sv.measure(w); return sv
    }

    /** Opens feature [id] (see feat/FeatureIndex) as a full-screen page over the current section. */
    fun openFeature(id: String) {
        val f = lookup(id)
        if (f == null) { toast("این بخش در دسترس نیست"); return }
        val content = try { f.build(this) } catch (t: Throwable) { onError?.invoke("feature $id", t); toast("این بخش فعلاً در دسترس نیست"); return }
        pages += Page(id, f.title, f.sub, buildPage(id, f.title, f.sub, content)); Ui.frame()
    }

    /** Rebuilds the feature page on top (keeps the scroll position). */
    fun rebuildFeature() {
        val p = pages.lastOrNull() ?: return
        val f = lookup(p.id) ?: return
        val pos = p.sv.pos
        val content = try { f.build(this) } catch (t: Throwable) { onError?.invoke("feature ${p.id}", t); return }
        p.sv = buildPage(p.id, p.title, p.sub, content); p.sv.pos = pos; Ui.frame()
    }
    fun closeFeature(): Boolean { val p = pages.removeLastOrNull() ?: return false; closing = p; p.anim.target = 0f; Ui.frame(); return true }
    /** Error sink (Android host logs it). */
    var onError: ((String, Throwable) -> Unit)? = null

    init { applyPrefs() }

    /** Applies every persisted preference to the theme and the data layer. */
    fun applyPrefs() {
        Theme.load(s); bg.animate = s.particles && s.animIntensity > 0.01f
        GlassCard.strength = s.kv.float("ui.glass", 1f); GlassCard.frost = s.kv.float("ui.blur", .2f); ir.nojum.calendar.gfx.data.EarthTex.labels = s.kv.bool("earth.labels", true)
        try { ir.nojum.calendar.gfx.data.Real.configure(s.hijriMethod, s.prayerMethod, s.showIntlDays, s.showAstroEvents); ir.nojum.calendar.gfx.data.Real.hijriAtMaghrib = s.kv.bool("cal.hijriMaghrib", false) } catch (_: Throwable) {}
        try { ir.nojum.calendar.gfx.data.Real.setPrayer(PrayerPrefs.settings(s.kv)); ir.nojum.calendar.gfx.data.Real.elevM = s.kv.float("place.elev", 0f).toDouble() } catch (_: Throwable) {}
        DateFmt.load(s.kv)
    }

    fun select(i: Int) { if (i == current) return; prev = current; current = i; nav.selected = i; trans.snap(0f); trans.target = 1f; ensure(i); Ui.frame() }

    fun rebuild() { val pos = screens[current]?.pos ?: 0f; for (i in screens.indices) screens[i] = null; ensure(current); screens[current]?.pos = pos; if (pages.isNotEmpty()) rebuildFeature(); Ui.frame() }

    private fun ensure(i: Int) {
        if (screens[i] == null) {
            val content = try { when (i) {
                0 -> if (Theme.clean) Home13.build(this) else TodayScreen.build(this)
                1 -> if (Theme.clean) Cal13.build(this) else ArrayList<Node>().also { it += Header("تقویم", "ماهانه · هفتگی · روزانه"); it += CleanHome.monthCalendar(this) }
                2 -> Sky13.build(this)
                3 -> ToolsScreen.build(this)
                else -> SettingsScreen.build(this) } }
                catch (t: Throwable) { onError?.invoke("section $i", t); mutableListOf<Node>(Header(sections[i].second, "این بخش فعلاً در دسترس نیست")) }
            val navBand = bottomInset + maxOf(nav.h, 72f) + 18f
            screens[i] = ScrollView(Column(content, gap = 14f * Theme.gapK, pad = 16f, padTop = 8f, padBottom = 8f), topInset = topInset, bottomInset = navBand + 6f, clipBottom = navBand)   // v12.0.11: last card clears the floating nav (its real height + margin)
        }
        val sv = screens[i]!!; sv.viewportH = h; sv.measure(w)
    }

    override fun layout(wDp: Float, hDp: Float, top: Float, bottom: Float) {
        val changed = wDp != w || hDp != h || top != topInset || bottom != bottomInset
        w = wDp; h = hDp; topInset = top; bottomInset = bottom; rootNode.w = w; rootNode.h = h
        if (changed) for (i in screens.indices) screens[i] = null
        nav.x = 14f; nav.measure(w - 28f); nav.y = h - bottomInset - nav.h - 10f   // v12.2: nav measured first → the screens' nav band uses its real height
        ensure(current)
        for (d in dialogs) { d.w = w; d.h = h; d.measure(w) }
        if (changed) for (p in pages) { val pos = p.sv.pos; val f = lookup(p.id)
            val content = try { f?.build?.invoke(this) } catch (t: Throwable) { null }
            if (content != null) { p.sv = buildPage(p.id, p.title, p.sub, content); p.sv.pos = pos } else { p.sv.viewportH = h; p.sv.measure(w) } }
        else for (p in pages) { p.sv.viewportH = h; p.sv.measure(w) }   // content changed height (Feat.relayoutNow)
    }

    fun relayoutCurrent() { screens[current]?.let { it.measure(w) } }

    override fun draw(g0: G2) {
        val g: G2 = if (Theme.isLight) LightAdapt(g0) else DarkAdapt(g0)   // v12.0.12 bug 18
        Measure.g = g
        val sv = screens[current] ?: run { ensure(current); screens[current]!! }
        // v6 perf: a fully opened feature page covers the section — don't render the section (and its live cards) underneath
        val topP = pages.lastOrNull()
        if (topP != null && closing == null && topP.anim.value >= .999f && kotlin.math.abs(topP.anim.vel) < .01f && dialogs.isEmpty()) {
            drawPage(g, topP.sv, 1f, covered = false); drawToast(g); return
        }
        if (SeasonFx.external) backdropScroll = sv.pos else bg.draw(g, w, h, sv.pos)
        val t = trans.step().coerceIn(0f, 1f)
        if ((t < 1f || kotlin.math.abs(trans.value - 1f) > .003f || kotlin.math.abs(trans.vel) > .01f) && prev >= 0) { Ui.frame()
            screens[prev]?.let { p -> g.save(); g.alphaLayer(1f - t); g.translate(if (current > prev) 70f * t else -70f * t, 0f); p.draw(g); g.restore() }
            g.save(); g.alphaLayer(t); val tr = trans.value; g.translate(if (current > prev) -90f * (1 - tr) else 90f * (1 - tr), 0f); sv.draw(g); g.restore()
        } else sv.draw(g)
        // top scrim so content fades under the status bar
        statusScrim(g)
        val top = pages.lastOrNull()
        val pt = top?.anim?.step()?.coerceIn(0f, 1f) ?: 0f
        if (top == null || pt < 1f) { g.save(); g.translate(nav.x, nav.y); nav.draw(g); g.restore() }
        closing?.let { c -> val ct = c.anim.step().coerceIn(0f, 1f)
            if (ct <= 0.01f && c.anim.target == 0f) closing = null else { drawPage(g, c.sv, ct); Ui.frame() } }
        if (top != null) { drawPage(g, top.sv, pt); if (pt < 1f) Ui.frame() }
        val list = ArrayList(dialogs)
        for (d in list) d.draw(g)
        drawToast(g)
    }

    private fun drawToast(g: G2) {
        if (toastText != null) {
            toastT += Ui.dt; val a = when { toastT < .25f -> toastT / .25f; toastT > 2.2f -> (2.5f - toastT) / .3f; else -> 1f }.coerceIn(0f, 1f)
            if (toastT > 2.5f) toastText = null else {
                val tw = g.textWidth(toastText!!, 13f, 1) + 36f; val ty = nav.y - 56f
                g.save(); g.alphaLayer(a)
                if (Theme.clean) g.exact { e -> GlassCard.elevated(e, (w - tw) / 2, ty, tw, 44f, 14f, M3.c.inverseSurface); e.text(toastText!!, w / 2, ty + 22f, 13.5f, M3.c.inverseOnSurface, 0, 1) }   // v13 M3 snackbar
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
    private fun drawPage(g: G2, sv: ScrollView, t: Float, covered: Boolean = true) {
        g.save(); g.alphaLayer(t)
        // v10: with the render-thread backdrop the page is transparent once nothing else is drawn beneath it (the
        // backdrop shows through); while a section or dialog is underneath it gets an opaque wash so nothing bleeds through.
        if (!SeasonFx.external) { g.rect(0f, 0f, w, h, C.a(Theme.BG, .92f)); bg.draw(g, w, h, sv.pos) }
        // v12.0.11 (bug 10): while a page slides in it gets the SAME backdrop the render thread shows once it settles (was a flat
        // Theme.BG wash → a visible colour jump at the end of every page-open in Classic Astro, whose backdrop is parchment / night sky)
        else if (covered || t < .999f) { bg.draw(g, w, h, sv.pos, fx = false) }   // particles stay on the render thread only (no shared state across threads) else backdropScroll = sv.pos
        g.translate(-(1f - t) * w * .35f, 0f); sv.draw(g); g.restore()
        g.save(); g.alphaLayer(t); statusScrim(g); g.restore()
    }

    // horizontal fling between sections (jelly transition); evaluated on release so taps, scrolls and sliders keep working
    private var fx = 0f; private var fy = 0f; private var ft = 0L
    private var claimed = false
    override fun touch(e: TouchEvent): Boolean {
        if (e.type == Ev.DOWN) claimed = false
        val r = router.dispatch(e)
        if (Ui.holdScroll) claimed = true   // a slider/pan owned this gesture → never a section swipe
        if (dialogs.isEmpty() && pages.isEmpty() && current != 4 && s.kv.bool("ui.swipe", true)) when (e.type) {
            Ev.DOWN -> { fx = e.x; fy = e.y; ft = e.time }
            Ev.UP -> { val dx = e.x - fx; val dy = e.y - fy
                if (!claimed && kotlin.math.abs(dx) > 90f && kotlin.math.abs(dx) > 2.4f * kotlin.math.abs(dy) && e.time - ft < 450 && e.y < nav.y) {
                    val n = if (dx > 0) current + 1 else current - 1   // RTL: the next tab sits to the left
                    if (n in 0 until sections.size) { Ui.haptic(); select(n) } } }
            else -> {}
        }
        return r
    }

    fun showDialog(d: Dialog) { d.onClosed = { dialogs.remove(d); Ui.frame() }; d.w = w; d.h = h; d.measure(w); dialogs += d; Ui.frame() }
    fun toast(t: String) { toastText = t; toastT = 0f; Ui.frame() }

    /** Back press: closes a dialog, else returns to Today; false = let the system finish. */
    override fun back(): Boolean {
        if (dialogs.isNotEmpty()) { dialogs.last().dismiss(); return true }
        if (closeFeature()) return true
        if (current != 0) { select(0); return true }
        return false
    }

    /** Called after the user's font, theme or size changed. */
    fun restyle() { applyPrefs(); val pos = screens[current]?.pos ?: 0f; for (i in screens.indices) screens[i] = null; ensure(current); screens[current]?.pos = pos; if (pages.isNotEmpty()) rebuildFeature(); Ui.frame() }

    val today get() = Providers.today.today(nowMs(), s.lat.toDouble(), s.lon.toDouble(), WLegacy.zone(s).id)
}

/** Back header of a feature page: round back button (right, RTL) + title and subtitle. */
class PageHeader(val title: String, val sub: String, val onBack: () -> Unit) : Node() {
    private var down = false
    /** v10: a subtitle that does not fit on one line wraps (measured) instead of running off-screen or being truncated. */
    private var subLines: List<String> = listOf(sub)
    override fun measure(width: Float): Float { w = width; val g = Measure.g
        subLines = if (sub.isEmpty() || g == null || g.textWidth(sub, 12.5f) <= w - 58f - 8f) listOf(sub) else g.wrap(sub, w - 58f - 8f, 12.5f, 0)
        h = 70f + (subLines.size - 1) * 19f; return h }
    override fun draw(g: G2) {
        if (Theme.clean) {   // v13 M3 top app bar: 48 dp icon button (state layer when pressed), title large in onSurface
            val m = M3.c
            g.exact { e -> e.circle(w - 24f, 30f, 24f, if (down) C.a(m.onSurface, .12f) else m.surfaceContainerHigh)
                Icons.draw(e, "back", w - 24f, 30f, 22f, m.onSurface, 2.2f)
                e.textFit(title, w - 60f, if (sub.isNotEmpty()) 24f else 30f, w - 64f, M3.T.TITLE_L, m.onSurface, 1, 2) }
            if (sub.isNotEmpty()) subLines.forEachIndexed { i, l -> g.text(l, w - 60f, 52f + i * 19f, M3.T.BODY_S, Theme.TEXT3, 1, 0) }
            return
        }
        g.circle(w - 22f, 30f, 22f, if (down) C.a(Theme.accent, .3f) else 0x1AFFFFFF); g.strokeCircle(w - 22f, 30f, 22f, 1f, Theme.HAIRLINE)
        Icons.draw(g, "back", w - 22f, 30f, 20f, Theme.TEXT, 2f)
        g.glowText(title, w - 58f, 24f, 22f, Theme.TEXT, C.a(Theme.accent, .5f), 10f, 1, 2)
        if (sub.isNotEmpty()) subLines.forEachIndexed { i, l -> g.text(l, w - 58f, 52f + i * 19f, 12.5f, Theme.TEXT2, 1, 0) }
    }
    override fun onTouch(e: TouchEvent): Boolean {
        if (e.x < w - 60f) return false
        when (e.type) { Ev.DOWN -> down = true; Ev.UP -> { if (down) { Ui.haptic(); onBack() }; down = false }; Ev.CANCEL -> down = false; else -> {} }
        Ui.frame(); return true
    }
}
