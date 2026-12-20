package ir.nojum.calendar.gfx.ui

import kotlin.math.max
import kotlin.math.min

/** Settings layer for the configuration screen: "widget.*" reads see the unsaved edits first; nothing is written until Save. */
class EditKV(private val base: KV) : KV {
    val edits = LinkedHashMap<String, Any?>()
    override fun str(k: String, def: String): String = (edits[k] as? String) ?: base.str(k, def)
    override fun int(k: String, def: Int): Int = (edits[k] as? Int) ?: base.int(k, def)
    override fun float(k: String, def: Float): Float = (edits[k] as? Float) ?: base.float(k, def)
    override fun bool(k: String, def: Boolean): Boolean = (edits[k] as? Boolean) ?: base.bool(k, def)
    override fun put(k: String, v: Any?) { edits[k] = v; Ui.frame() }
}

/**
 * v12 item 86: widget configuration in the style of Samsung One UI — a large LIVE preview (the real widget painter) on a
 * wallpaper-like backdrop at the top, then Background, Opacity (stops + checkerboard), Colours (match phone / light / dark / indigo /
 * custom swatches), Shape (5 corner styles), plus Nojum's own options (font, text size, alignment, detail, main calendar,
 * calendars shown, tap action), and a bottom «لغو | ذخیره» pill. Pure UI: the Android activity hosts it; the JVM renders it.
 */
class WidgetConfigUi(val title: String, val defW: Float, val defH: Float, base: KV, val v9: Boolean,
                     val painter: (G2, Float, Float, Settings) -> Unit, val onSave: (Map<String, Any?>) -> Unit, val onCancel: () -> Unit, val clockStyles: Boolean = false) : Node(), UiSurface {
    val kv = EditKV(base); val s = Settings(kv)
    private val router = TouchRouter { this }
    private var top = 24f; private var bottom = 16f; private var prevH = 260f
    private val barH = 64f
    private fun seg(label: String, opts: List<String>, key: String, def: () -> Int): Node = Column(arrayListOf(SectionTitle(label), SelChipsW(opts, kv.int(key, def())) { kv.put(key, it); rebuild() }), gap = 6f)
    private val body = Column(ArrayList(), gap = 12f)
    private val scroll = ScrollView(body)
    private val bar = Custom(barH, null) { g, w, h ->
        val bw = min(w - 32f, 360f); val x = (w - bw) / 2; val y = 8f; val bh = h - 16f
        g.shadowRRect(x, y, bw, bh, bh / 2, 14f, 0x33000000); g.rrect(x, y, bw, bh, bh / 2, Theme.CARD); g.strokeRRect(x + .5f, y + .5f, bw - 1, bh - 1, bh / 2, 1f, Theme.HAIRLINE)
        g.line(x + bw / 2, y + 12f, x + bw / 2, y + bh - 12f, 1f, Theme.HAIRLINE)
        g.textFit("ذخیره", x + bw * .75f, y + bh / 2, bw / 2 - 20f, 16f, Theme.accent, 0, 2)     // RTL: the confirming action on the right
        g.textFit("لغو", x + bw * .25f, y + bh / 2, bw / 2 - 20f, 16f, Theme.TEXT2, 0, 1)
    }.also { n -> n.onTapAt = { tx, _ -> Ui.haptic(); if (tx > n.w / 2) onSave(HashMap(kv.edits)) else onCancel() } }
    override val kids: List<Node> get() = listOf(scroll, bar)

    init { rebuild() }
    private fun rebuild() {
        body.items.clear()
        fun card(vararg n: Node) = GlassCard(Column(n.toMutableList(), gap = 10f), pad = 14f)
        if (clockStyles) body.items += card(SectionTitle("سبک ساعت و تاریخ", "پیش‌نمایش زنده‌ی هر سبک؛ ساعت روی گوشی با ساعت خود اندروید (TextClock/AnalogClock) می‌چرخد و برنامه را بیدار نمی‌کند"),
            ClockStylePicker(s, WClock12.style(s), System.currentTimeMillis(), try { java.time.ZoneId.of(s.kv.str("place.tz", "Asia/Tehran").ifEmpty { "Asia/Tehran" }) } catch (_: Throwable) { java.time.ZoneId.of("Asia/Tehran") }) { kv.put("widget.cstyle", it); rebuild() },
            ListItem("نمایش ثانیه", "ثانیه‌شمار با TextClock/عقربه‌ی ثانیه‌ی خود اندروید", "clock", trailing = Switch(WClock12.seconds(s)) { kv.put("widget.sec", it); rebuild() }))
        body.items += card(ListItem("پس‌زمینه", "نمایش کارت پشت ویجت", "eye", trailing = Switch(WStyle.bg(s)) { kv.put("widget.bg", it); rebuild() }))
        if (WStyle.bg(s)) body.items += card(SectionTitle("شفافیت پس‌زمینه", "${Fa.d((WStyle.alpha(s) * 100).toInt())}٪ مات"),
            Custom(36f) { g, w, h -> // checkerboard icon at the transparent end + stops
                val cs = 5f; for (i in 0 until 4) for (j in 0 until 4) g.rect(w - 22f + i * cs, h / 2 - 10f + j * cs, cs, cs, if ((i + j) % 2 == 0) 0xFFBDBDBD.toInt() else -1)
                g.strokeRRect(w - 22.5f, h / 2 - 10.5f, 21f, 21f, 3f, 1f, Theme.HAIRLINE)
                g.circle(14f, h / 2, 10f, Theme.TEXT2) },
            Slider(WStyle.alpha(s) * 100f, 0f, 100f, 25f, format = { Fa.d(it.toInt()) + "٪" }) { kv.put("widget.alpha", it.toInt()) },
            ListItem("جلوه‌ی شیشه‌ای", "درخشش ملایم بالای کارت", "sun", trailing = Switch(WStyle.glass(s)) { kv.put("widget.glass", if (it) 1 else 0) }))
        body.items += card(SectionTitle("رنگ‌ها"), SelChipsW(WStyle.COLORS, WStyle.colors(s, v9)) { kv.put("widget.colors", it); rebuild() },
            *(if (WStyle.colors(s, v9) == 4) arrayOf<Node>(Swatches(WStyle.SWATCHES, WStyle.custom(s)) { kv.put("widget.custom", it) }) else emptyArray()))
        body.items += card(SectionTitle("شکل"), ShapePicker(WStyle.shape(s)) { kv.put("widget.shape", it); rebuild() })
        body.items += card(seg("فونت", WStyle.FONTS, "widget.font") { 0 }, seg("اندازه‌ی متن", WStyle.SIZES, "widget.tsize") { 1 },
            seg("چینش متن", WStyle.ALIGNS, "widget.align") { 0 }, seg("جزئیات", listOf("فشرده", "کامل", "حداکثر"), "widget.detail") { 1 })
        body.items += card(seg("تقویم اصلی", listOf("شمسی", "قمری", "میلادی"), "widget.cal") { s.calPrimary },
            SectionTitle("تقویم‌های نمایش‌داده"),
            ListItem("هجری شمسی", null, "calendar", trailing = Switch(kv.bool("widget.cal.j", true)) { kv.put("widget.cal.j", it) }),
            ListItem("هجری قمری", null, "moon", trailing = Switch(kv.bool("widget.cal.h", true)) { kv.put("widget.cal.h", it) }),
            ListItem("میلادی", null, "globe", trailing = Switch(kv.bool("widget.cal.g", true)) { kv.put("widget.cal.g", it) }),
            seg("قالب تاریخ", listOf("متنی (۲۹ آبان ۱۴۰۵)", "عددی (۱۴۰۵/۰۸/۲۹)"), "widget.numeric") { 0 })
        body.items += card(seg("با لمس ویجت", WStyle.TAPS, "widget.tap") { 0 })
        body.items += Label("پیش‌نمایش بالا همان طرح واقعی ویجت است؛ پس از «ذخیره» روی صفحه‌ی اصلی اعمال می‌شود. گزینه‌هایی که یک طرح ندارد (مثلاً چینش در طرح‌های جدولی) بر آن طرح اثری ندارند.", 11.5f, Theme.TEXT3, 0, 1, 1.6f)
        body.items += Spacer(8f)
        if (w > 0f) layout(w, h, top, bottom)
        Ui.frame()
    }

    override fun layout(wDp: Float, hDp: Float, top: Float, bottom: Float) {
        w = wDp; h = hDp; this.top = top; this.bottom = bottom
        prevH = (hDp * .36f).coerceIn(200f, 330f)
        scroll.x = 0f; scroll.y = top + prevH; scroll.viewportH = hDp - top - prevH - barH - bottom; body.pad = 16f; body.padTop = 12f; body.padBottom = 16f
        scroll.measure(wDp)
        bar.x = 0f; bar.y = hDp - bottom - barH; bar.measure(wDp)
    }
    override fun draw(g: G2) {
        g.rect(0f, 0f, w, h, Theme.BG)
        // wallpaper-like backdrop
        val py = 0f; val ph = top + prevH
        g.gradRRect(0f, py, w, ph, 0f, 0f, py, w, ph, intArrayOf(0xFF6D7FD8.toInt(), 0xFF8E5BBF.toInt(), 0xFF3E8F9C.toInt()))
        g.radial(w * .2f, ph * .3f, w * .6f, intArrayOf(0x33FFFFFF, 0x00FFFFFF)); g.radial(w * .85f, ph * .9f, w * .5f, intArrayOf(0x2A000000, 0x00000000))
        g.textFit("تنظیم ویجت · $title", w - 18f, top + 18f, w - 36f, 14f, -1, 1, 2)
        // live preview, scaled to fit, keeping the widget's own aspect
        val availW = w - 48f; val availH = prevH - 56f; val k = min(availW / defW, availH / defH).coerceAtMost(1.6f)
        val pw = defW * k; val pX = (w - pw) / 2; val pY = top + 34f + (availH - defH * k) / 2
        g.save(); g.translate(pX, pY); g.scale(k, k)
        try { WStyle.themed(s, v9) { painter(g, defW, defH, s) } } catch (_: Throwable) {}
        g.restore()
        // the options scroll inside their own viewport (between the preview and the Cancel/Save bar)
        g.save(); g.clipRect(0f, scroll.y, w, scroll.viewportH); g.translate(scroll.x, scroll.y); scroll.draw(g); g.restore()
        g.save(); g.translate(bar.x, bar.y); bar.draw(g); g.restore()
    }
    override fun touch(e: TouchEvent): Boolean = router.dispatch(e)
    override fun back(): Boolean { onCancel(); return true }
}

/** Chips that wrap (never off-screen), RTL. */
class SelChipsW(items: List<String>, sel: Int, onSel: (Int) -> Unit) : Node() {
    private val inner = ir.nojum.calendar.gfx.ui.ChipWrap(items, sel, onSel)
    override val kids: List<Node> get() = listOf(inner)
    override fun measure(width: Float): Float { w = width; inner.x = 0f; inner.y = 0f; h = inner.measure(width); return h }
    override fun draw(g: G2) = drawKids(g)
}
/** Wrapping single-choice chip row (the configuration screen's segmented choices). */
class ChipWrap(val items: List<String>, var sel: Int, val onSel: (Int) -> Unit) : Node() {
    private val boxes = ArrayList<FloatArray>()
    override fun measure(width: Float): Float { w = width; boxes.clear(); val g = Measure.g; var x = width; var y = 0f; val ch = Theme.ts(13f) * 1.3f + 14f
        for (t in items) { val cw = ((g?.textWidth(t, 13f, 1) ?: t.length * 7f) + 28f).coerceAtMost(width); if (x - cw < -.5f && x < width) { x = width; y += ch + 8f }
            boxes += floatArrayOf(x - cw, y, cw, ch); x -= cw + 8f }
        h = if (boxes.isEmpty()) 0f else boxes.last()[1] + ch; return h }
    override fun draw(g: G2) { for ((i, b) in boxes.withIndex()) { val on = i == sel
        if (on) SwitchPaint.rawDraw(g) { g.rrect(b[0], b[1], b[2], b[3], b[3] / 2, SwitchPaint.onTrack()) } else g.rrect(b[0], b[1], b[2], b[3], b[3] / 2, C.a(Theme.TEXT, .06f)); if (!on) g.strokeRRect(b[0] + .5f, b[1] + .5f, b[2] - 1, b[3] - 1, b[3] / 2, 1f, Theme.HAIRLINE)
        if (on) SwitchPaint.rawDraw(g) { g.textFit(items[i], b[0] + b[2] / 2, b[1] + b[3] / 2, b[2] - 16f, 13f, SwitchPaint.onInk(SwitchPaint.onTrack()), 0, 2) } else g.textFit(items[i], b[0] + b[2] / 2, b[1] + b[3] / 2, b[2] - 16f, 13f, Theme.TEXT, 0, 1) } }
    override fun onTouch(e: TouchEvent): Boolean { if (e.type == Ev.UP) for ((i, b) in boxes.withIndex()) if (e.x in b[0]..(b[0] + b[2]) && e.y in b[1]..(b[1] + b[3])) { sel = i; Ui.haptic(); onSel(i); break }
        Ui.frame(); return e.type == Ev.DOWN || e.type == Ev.UP }
}
/** Five corner styles drawn as small cards (square, mixed, rounded, very rounded, capsule). */
class ShapePicker(var sel: Int, val onSel: (Int) -> Unit) : Node() {
    override fun measure(width: Float): Float { w = width; h = 64f + Theme.ts(11f) * 1.4f + 4f; return h }
    override fun draw(g: G2) { val cw = w / 5
        for (i in 0 until 5) { val cx = w - (i + .5f) * cw; val bw = min(cw - 14f, 54f); val bh = 40f; val x = cx - bw / 2; val y = 8f; val on = i == sel
            val p = WStyle.path(x, y, bw, bh, WStyle.radii(i, bw, bh).map { it * .55f }.toFloatArray().also { if (i == 4) for (k in 0..3) it[k] = bh / 2 })
            g.fillPath(p, if (on) C.a(Theme.accent, .22f) else C.a(Theme.TEXT, .07f)); g.strokePath(p, if (on) 2f else 1f, if (on) Theme.accent else Theme.HAIRLINE)
            g.textFit(WStyle.SHAPES[i], cx, 64f + Theme.ts(11f) * .7f, cw - 4f, 11f, if (on) Theme.TEXT else Theme.TEXT2, 0, if (on) 1 else 0) } }
    override fun onTouch(e: TouchEvent): Boolean { if (e.type == Ev.UP) { val i = ((w - e.x) / (w / 5)).toInt().coerceIn(0, 4); sel = i; Ui.haptic(); onSel(i) }; Ui.frame(); return true }
}
/** Colour swatches (wrapping rows of 6). */
class Swatches(val cols: IntArray, var sel: Int, val onSel: (Int) -> Unit) : Node() {
    override fun measure(width: Float): Float { w = width; h = ((cols.size + 5) / 6) * 46f; return h }
    override fun draw(g: G2) { val cw = w / 6
        for ((i, c) in cols.withIndex()) { val cx = w - (i % 6 + .5f) * cw; val cy = (i / 6) * 46f + 23f
            g.circle(cx, cy, 16f, c or 0xFF000000.toInt()); g.strokeCircle(cx, cy, 16f, 1f, Theme.HAIRLINE)
            if ((c or 0xFF000000.toInt()) == (sel or 0xFF000000.toInt())) g.strokeCircle(cx, cy, 20f, 2.2f, Theme.accent) } }
    override fun onTouch(e: TouchEvent): Boolean { if (e.type == Ev.UP) { val i = ((w - e.x) / (w / 6)).toInt().coerceIn(0, 5) + (e.y / 46f).toInt() * 6
        if (i in cols.indices) { sel = cols[i]; Ui.haptic(); onSel(cols[i]) } }; Ui.frame(); return true }
}
