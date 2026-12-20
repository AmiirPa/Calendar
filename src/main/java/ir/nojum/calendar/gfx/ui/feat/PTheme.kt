package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.gfx.ui.*
import kotlin.math.*

/** HSV colour wheel: angle = hue, radius = saturation; value set by a slider below. Calls [onPick] while dragging. */
class HsvWheel(var color: Int, val onPick: (Int, Boolean) -> Unit) : Node() {
    var hue = C.hue(color); var sat = sat(color); var value = value(color)
    private var drag = false
    companion object {
        fun sat(c: Int): Float { val r = ((c shr 16) and 255) / 255f; val g = ((c shr 8) and 255) / 255f; val b = (c and 255) / 255f; val mx = maxOf(r, g, b); val mn = minOf(r, g, b); return if (mx <= 0f) 0f else (mx - mn) / mx }
        fun value(c: Int): Float { val r = ((c shr 16) and 255) / 255f; val g = ((c shr 8) and 255) / 255f; val b = (c and 255) / 255f; return maxOf(r, g, b) }
    }
    private val vSlider = Slider(value, 0f, 1f, rtl = false, format = { Fa.d((it * 100).roundToInt()) + "٪" }) { value = it; emit(true) }
    override val kids: List<Node> get() = listOf(vSlider)
    private val D = 230f
    override fun measure(width: Float): Float { w = width; vSlider.x = 0f; vSlider.y = D + 16f; vSlider.measure(width); h = D + 16f + vSlider.h + 6f; return h }
    private fun emit(end: Boolean) { color = C.hsv(hue, sat, value); onPick(color, end); Ui.frame() }
    override fun draw(g: G2) {
        val cx = w / 2; val cy = D / 2; val R = D / 2 - 6f
        // v12.0.11 (bug 20): the wheel is colour-EXACT — in light mode LightAdapt re-mapped every sector (jagged, wrong hues)
        g.exact { g ->
        g.radial(cx, cy, R + 22f, intArrayOf(C.a(color, .4f), C.a(color, 0f)))
        g.cached("hsvx|${(value * 50).toInt()}", cx - R, cy - R, R * 2, R * 2) { cg ->
            val rr = R; val rings = 14; val segs = 72
            for (k in rings downTo 1) { val r = rr * k / rings; val s = k / rings.toFloat()
                for (i in 0 until segs) cg.strokeArc(rr, rr, r - rr / rings / 2, i * 360f / segs - 90f, 360f / segs + 1.2f, rr / rings + 1f, C.hsv(i * 360f / segs, s, value), false) }
            cg.circle(rr, rr, rr / rings * .6f, C.hsv(0f, 0f, value))
        }
        g.strokeCircle(cx, cy, R, 1.2f, if (ir.nojum.calendar.gfx.ui.Theme.isLight) 0x33000000 else 0x55FFFFFF)
        val a = Math.toRadians((hue - 90).toDouble()); val px = cx + (cos(a) * R * sat).toFloat(); val py = cy + (sin(a) * R * sat).toFloat()
        g.circle(px, py, 14f, 0x66000000); g.circle(px, py, 12f, -1); g.circle(px, py, 9f, color)
        }
        drawKids(g)
    }
    override fun onTouch(e: TouchEvent): Boolean {
        if (e.y > D + 8f) return false
        val cx = w / 2; val cy = D / 2; val R = D / 2 - 6f
        when (e.type) {
            Ev.DOWN, Ev.MOVE -> { drag = true; val dx = e.x - cx; val dy = e.y - cy
                hue = ((Math.toDegrees(atan2(dy, dx).toDouble()) + 90 + 360) % 360).toFloat(); sat = (sqrt(dx * dx + dy * dy) / R).coerceIn(0f, 1f); emit(false) }
            Ev.UP -> { drag = false; emit(true) }
            else -> drag = false
        }
        return true
    }
    override fun intercept(e: TouchEvent) = false
}

/**
 * theme: palette studio — presets, custom accent / second accent / nebula / background via an HSV wheel, live preview.
 * Uses the shell's runtime API Theme.setCustomColors / resetCustomColors / setDynamic (persisted in Settings).
 */
object ThemePage : FPage() {
    var target = 0
    private val TARGETS = listOf("رنگ اصلی", "رنگ دوم", "سحابی ۱", "سحابی ۲", "سحابی ۳", "پس‌زمینه")
    private val BGS = listOf(0xFF000000.toInt() to "سیاه AMOLED", 0xFF05060F.toInt() to "شب لاجوردی", 0xFF0A0614.toInt() to "بنفش ژرف", 0xFF030A0A.toInt() to "سبز شب", 0xFF0D0805.toInt() to "قهوه‌ای سوخته")

    private fun cur(): Int = when (target) { 0 -> Theme.accent; 1 -> Theme.accent2; 2, 3, 4 -> Theme.nebula[target - 2]; else -> Theme.bg }

    private fun apply(app: NojumApp, c: Int, end: Boolean) {
        val s = app.s
        when (target) {
            0 -> Theme.setCustomColors(s, accent = c); 1 -> Theme.setCustomColors(s, accent2 = c)
            2, 3, 4 -> { val n = Theme.nebula.copyOf(); n[target - 2] = c; Theme.setCustomColors(s, nebula = n) }
            else -> Theme.setCustomColors(s, background = c)
        }
        if (end) app.restyle()
    }

    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += preview()
        out += FW.card(FW.title("پوسته‌های آماده", "هر پوسته رنگ‌ها و سحابی پس‌زمینه را با هم تغییر می‌دهد"), presets(app), gap = 8f)
        out += FW.card(FW.title("رنگ دلخواه", "روی چرخ رنگ بکشید؛ روشنایی با نوار پایین"),
            SelChips(TARGETS, target) { target = it; refresh() },
            HsvWheel(cur()) { c, end -> apply(app, c, end) },
            swatches(app), gap = 10f)
        out += FW.card(FW.title("پس‌زمینه"), SelChips(BGS.map { it.second }, BGS.indexOfFirst { it.first == Theme.bg }) { i -> Theme.setCustomColors(app.s, background = BGS[i].first); app.restyle() })
        out += FW.card(FW.title("ستاره‌ها و جنبش"),
            Label("تراکم ستاره‌ها", 12.5f, Theme.TEXT2), Slider(app.s.starDensity, .2f, 2f, .1f) { app.s.starDensity = it; Theme.load(app.s) },
            Label("شدت پویانمایی", 12.5f, Theme.TEXT2), Slider(app.s.animIntensity, 0f, 1.5f, .1f) { app.s.animIntensity = it; Theme.load(app.s) })
        if (Theme.dynamicAvailable) out += FW.card(Row(listOf(Label("رنگ‌های پویای اندروید (Material You)", 14f, Theme.TEXT, 1), Switch(app.s.dynamicColor) { Theme.setDynamic(app.s, it); app.restyle() }), floatArrayOf(4f, 1f)))
        out += Button("بازگشت به رنگ‌های پوسته", "convert", filled = false) { Theme.resetCustomColors(app.s); app.restyle(); refresh() }
        return out
    }

    /** #136 (v12.2): the ten presets in a 5-column grid (two rows) — in one row each tile was ~28 dp and the names ran together.
     *  Each name is shrunk to fit its tile (never wider than the tile, never below 9 sp). */
    private const val COLS = 5
    private fun presets(app: NojumApp) = Custom(((Theme.presets.size + COLS - 1) / COLS) * 112f) { g, w, _ ->
        val cw = (w - (COLS - 1) * 10f) / COLS
        for ((i, p) in Theme.presets.withIndex()) {
            val col = i % COLS; val row = i / COLS; val y0 = row * 112f
            val x = w - (col + 1) * cw - col * 10f; val sel = i == Theme.presetIdx
            g.save(); g.clipRRect(x, y0, cw, 78f, 16f); g.rect(x, y0, cw, 78f, 0xFF000000.toInt())
            g.radial(x + cw * .3f, y0 + 20f, cw, intArrayOf(C.a(p.nebula[0], .9f), C.a(p.nebula[0], 0f))); g.radial(x + cw * .8f, y0 + 62f, cw * .8f, intArrayOf(C.a(p.nebula[1], .8f), C.a(p.nebula[1], 0f)))
            g.radial(x + cw * .5f, y0 + 80f, cw * .7f, intArrayOf(C.a(p.nebula[2], .7f), C.a(p.nebula[2], 0f)))
            for (k in 0 until 9) g.circle(x + (k * 37 % cw.toInt().coerceAtLeast(1)), y0 + (k * 23 % 70).toFloat() + 4f, .8f, 0xAAFFFFFF.toInt())
            g.radial(x + cw / 2, y0 + 39f, 18f, intArrayOf(C.a(p.accent, .7f), C.a(p.accent, 0f))); g.circle(x + cw / 2, y0 + 39f, 8f, p.accent); g.circle(x + cw / 2 + 12f, y0 + 31f, 3.5f, p.accent2); g.restore()
            if (sel) { g.shadowRRect(x, y0, cw, 78f, 16f, 12f, C.a(p.accent, .6f)); g.strokeRRect(x, y0, cw, 78f, 16f, 2f, p.accent) } else g.strokeRRect(x + .5f, y0 + .5f, cw - 1, 77f, 16f, 1f, Theme.HAIRLINE)
            val wt = if (sel) 1 else 0; var sz = 11.5f
            while (sz > 9f && g.textWidth(p.name, sz, wt) > cw - 2f) sz -= .5f
            g.text(p.name, x + cw / 2, y0 + 95f, sz, if (sel) Theme.TEXT else Theme.TEXT2, 0, wt)
        }
    }.also { n -> n.onTapAt = { x, y -> val cw = (n.w - (COLS - 1) * 10f) / COLS
        val col = ((n.w - x) / (cw + 10f)).toInt().coerceIn(0, COLS - 1); val row = (y / 112f).toInt().coerceAtLeast(0)
        val i = (row * COLS + col).coerceIn(0, Theme.presets.size - 1)
        app.s.themePreset = i; Theme.resetCustomColors(app.s); app.restyle(); refresh() } }

    private fun swatches(app: NojumApp) = Custom(40f) { g, w, h ->
        val sw = Theme.accentSwatches; val cw = w / sw.size
        for ((i, c) in sw.withIndex()) { val cx = w - (i + .5f) * cw; g.circle(cx, h / 2, 13f, c); if (c == cur()) g.strokeCircle(cx, h / 2, 17f, 2f, c) }
    }.also { n -> n.onTapAt = { x, _ -> val sw = Theme.accentSwatches; val i = ((n.w - x) / (n.w / sw.size)).toInt().coerceIn(0, sw.size - 1); apply(app, sw[i], true); refresh() } }

    /** Live preview: a miniature Today hero with the current palette. */
    private fun preview() = GlassCard(Custom(170f) { g, w, h ->
        val a = Theme.accent; val a2 = Theme.accent2; val neb = Theme.nebula
        g.save(); g.clipRRect(0f, 0f, w, h, 18f); g.rect(0f, 0f, w, h, Theme.bg)
        g.radial(w * .2f, 30f, w * .6f, intArrayOf(C.a(neb[0], .8f), C.a(neb[0], 0f))); g.radial(w * .85f, h, w * .55f, intArrayOf(C.a(neb[1], .7f), C.a(neb[1], 0f))); g.radial(w * .6f, h * .3f, w * .4f, intArrayOf(C.a(neb[2], .5f), C.a(neb[2], 0f)))
        for (k in 0 until 40) g.circle(((k * 97) % w.toInt().coerceAtLeast(1)).toFloat(), ((k * 53) % h.toInt().coerceAtLeast(1)).toFloat(), .7f + (k % 3) * .4f, 0x99FFFFFF.toInt())   // v12.2: static (no redraw loop)
        g.restore()
        g.glowText(Fa.d(FT.jalali(FT.todayJdn()).day), w - 20f, 56f, 60f, a, C.a(a, .7f), 18f, 1, 2)
        g.text(Fa.months[FT.jalali(FT.todayJdn()).month - 1], w - 20f, 108f, 18f, Theme.TEXT, 1, 2)
        g.gradRRect(20f, h - 52f, 130f, 36f, 18f, 20f, 0f, 150f, 0f, intArrayOf(C.mix(a, -1, .25f), a, C.mix(a, a2, .45f)))
        g.text("دکمه", 85f, h - 34f, 13f, Theme.ON_ACCENT, 0, 1)
        // #136: «نشانه» was accent2 text on a 16 % accent2 tint (unreadable on light palettes) → theme surface chip + theme text
        g.rrect(20f, 22f, 110f, 30f, 15f, C.a(Theme.CARD, .92f)); g.strokeRRect(20.5f, 22.5f, 109f, 29f, 15f, 1.5f, a2); g.circle(36f, 37f, 5f, a2); g.text("نشانه", 80f, 37f, 12.5f, Theme.TEXT, 0, 1)
        val lw = g.textWidth("پیش‌نمایش زنده", 11.5f, 1) + 20f
        g.rrect(w - 14f - lw, h - 40f, lw, 26f, 13f, C.a(Theme.CARD, .85f)); g.text("پیش‌نمایش زنده", w - 24f, h - 27f, 11.5f, Theme.TEXT, 1, 1)
    }, pad = 10f, glow = Theme.accent)
}
