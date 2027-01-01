package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.gfx.ui.*
import kotlin.math.*

/** v10: NO ellipsis anywhere (user rule). Kept as a pass-through so old call sites compile; the drawing backend applies at most one
 *  autosize step (80 %) inside the node's bounds and the JVM checker fails the build on anything that still does not fit. */
@Suppress("UNUSED_PARAMETER") fun G2.ellip(s: String, maxW: Float, size: Float, weight: Int = 0): String = s

/** Prefixes RLM when a Persian string starts with a neutral/LTR char (digits), so bidi lays it out RTL everywhere. */
/** v11: splits at spaces but never inside a bidi isolate (U+2066..U+2068 … U+2069), so «لندن | San Francisco» breaks only between scripts. */
fun isoWords(t: String): List<String> {
    val out = ArrayList<String>(); val sb = StringBuilder(); var depth = 0
    for (ch in t) {
        when (ch) { '\u2066', '\u2067', '\u2068' -> depth++; '\u2069' -> if (depth > 0) depth-- }
        if (ch == ' ' && depth == 0) { out += sb.toString(); sb.setLength(0) } else sb.append(ch)
    }
    out += sb.toString(); return out
}
fun rtl(s: String): String = if (s.isNotEmpty() && s[0] !in '\u0600'..'\u06FF' && s.any { it in '\u0600'..'\u06FF' }) "\u200F" + s else s

object FW {
    val AMBER = 0xFFFFC24A.toInt()
    val BLUE = 0xFF6FB6FF.toInt()
    val VIOLET = 0xFFB18CFF.toInt()

    /** Small «تفسیر سنتی» pill; (x = right edge). Returns its width. */
    fun tradBadge(g: G2, xRight: Float, cy: Float, text: String = "تفسیر سنتی"): Float {
        val tw = g.textWidth(text, 10.5f, 1) + 24f
        g.rrect(xRight - tw, cy - 11f, tw, 22f, 11f, C.a(VIOLET, .16f)); g.strokeRRect(xRight - tw + .5f, cy - 10.5f, tw - 1, 21f, 10.5f, 1f, C.a(VIOLET, .55f))
        g.circle(xRight - 10f, cy, 2.6f, VIOLET)
        g.text(text, xRight - 16f, cy, 10.5f, 0xFFE2D6FF.toInt(), 1, 1)
        return tw
    }

    /** Badge + one-line caption, e.g. disclaimers. */
    /** Badge + caption; the caption wraps under the badge row when it does not fit beside it (never truncated). */
    fun tradNote(caption: String = "برگرفته از متون کهن احکام نجوم؛ جنبه‌ی علمی ندارد.") = TradNote(caption)
    class TradNote(val caption: String) : Node() {
        private var lines: List<String> = listOf(caption); private var beside = true
        private var off = false
        override fun measure(width: Float): Float { w = width; val g = Measure.g
            off = !Sources.on("pages"); if (off) { h = 0f; return h }   // v13.1 «نمایش منبع‌ها» › صفحه‌ها
            val bw = (g?.textWidth("تفسیر سنتی", 10.5f, 1) ?: 60f) + 24f
            beside = (g?.textWidth(caption, 11f, 0) ?: 0f) <= w - bw - 10f
            lines = if (beside || g == null) listOf(caption) else g.wrap(caption, w, 11f, 0)
            h = if (beside) 26f else 26f + 4f + lines.size * 17f; return h }
        override fun draw(g: G2) {
            if (off) return
            val bw = tradBadge(g, w, 13f)
            if (beside) g.text(caption, w - bw - 8f, 13f, 11f, Theme.TEXT3, 1, 0)
            else { var y = 26f + 4f + 8.5f; for (l in lines) { g.text(rtl(l), w, y, 11f, Theme.TEXT3, 1, 0); y += 17f } }
        }
    }

    fun note(t: String, align: Int = 1, color: Int = Theme.TEXT3, size: Float = 11.5f) = Label(t, size, color, 0, align, 1.6f)

    fun title(t: String, sub: String? = null) = SectionTitle(t, sub)

    fun card(vararg n: Node, pad: Float = 14f, glow: Int = 0, gap: Float = 10f) = GlassCard(Column(n.toMutableList(), gap = gap), pad = pad, glow = glow)
    fun card(n: List<Node>, pad: Float = 14f, glow: Int = 0, gap: Float = 10f) = GlassCard(Column(n.toMutableList(), gap = gap), pad = pad, glow = glow)

    /** v12.0.11 (bug 22): collapsible section card for crowded pages. The header row (title · summary · chevron) toggles the body;
     *  the open/closed state is remembered per [key] for the session. */
    val folds = HashMap<String, Boolean>()
    fun fold(key: String, title: String, sub: String?, icon: String?, defaultOpen: Boolean, refresh: () -> Unit, body: () -> List<Node>, gap: Float = 8f): Node {
        val open = folds[key] ?: defaultOpen
        val head = ListItem(title, (sub ?: "") + (if (open) "" else (if (sub.isNullOrEmpty()) "" else " · ") + "برای باز کردن بزنید"), icon, value = if (open) "▴" else "▾") { folds[key] = !open; refresh() }
        return if (open) card(listOf<Node>(head) + body(), gap = gap) else card(head, gap = gap)
    }

    fun errorCard(title: String, msg: String, retry: (() -> Unit)? = null): Node {
        val items = arrayListOf<Node>(Custom(40f) { g, w, h ->
            g.radial(w - 20f, h / 2, 26f, intArrayOf(C.a(Theme.RED, .4f), C.a(Theme.RED, 0f))); g.strokeCircle(w - 20f, h / 2, 13f, 2f, Theme.RED)
            g.line(w - 20f, h / 2 - 6f, w - 20f, h / 2 + 2f, 2.2f, Theme.RED); g.circle(w - 20f, h / 2 + 7f, 1.6f, Theme.RED)
            g.text(title, w - 44f, h / 2, 15f, Theme.TEXT, 1, 2)
        }, Label(msg, 12.5f, Theme.TEXT2))
        if (retry != null) items += Button("تلاش دوباره", "convert", filled = false, fh = 42f, onTap = retry)
        return GlassCard(Column(items, gap = 8f), pad = 14f, glow = Theme.RED)
    }

    /** Animated loading card. */
    fun loading(text: String, hgt: Float = 92f) = GlassCard(Custom(hgt) { g, w, h ->
        val t = 0f; val cx = w / 2; val cy = h / 2 - 12f   // 13.2.1: static loading dots
        for (i in 0 until 12) { val a = i * 30f + t * 240f; val al = ((i + 1) / 12f)
            val r = Math.toRadians(a.toDouble()); g.circle(cx + (cos(r) * 16).toFloat(), cy + (sin(r) * 16).toFloat(), 2.4f, C.a(Theme.accent, al)) }
        g.text(text, cx, h - 14f, 12.5f, Theme.TEXT2, 0, 1)
    }, pad = 12f)

    /** Hero header card used at the top of feature pages. */
    /** v13.1.7: the hero grows to hold every subtitle line at the user's font scale (it clipped the 3rd line, e.g. «خود گوشی»). */
    private fun heroH(sub: String, width: Float, hgt: Float, title: String, extra: Boolean): Float {
        val g = Measure.g ?: return hgt
        val tw = width - 80f; val n = g.wrap(sub, tw, 12.5f).size
        return maxOf(hgt, 56f + (n - 1) * Theme.ts(12.5f) * 1.55f + Theme.ts(12.5f) + 16f)
    }
    fun hero(title: String, sub: String, icon: String, color: Int, hgt: Float = 112f, extra: ((G2, Float, Float) -> Unit)? = null) = GlassCard(object : Custom(hgt, null, paint@{ g, w, h ->
        if (Theme.clean) {   // v13 M3E page hero: icon on a tonal cookie shape, headline title, supporting text
            val m = M3.c; Paint13.badge(g, w - 32f, 34f, 28f, icon, 1, m.primaryContainer, m.onPrimaryContainer)
            // v13.1.2 vector art at the end side, only when the title and the subtitle still fit beside it (no overlap, ≤ 3 lines)
            val art: String? = null   // 13.2.1: decorative vector illustrations removed
            val withArt = art != null && w >= 300f && g.wrap(sub, w - 80f - 92f, 12.5f).size <= g.wrap(sub, w - 80f, 12.5f).size && g.textWidth(title, M3.T.TITLE_L, 2) <= w - 80f - 92f
            if (withArt) VecArt.draw(g, art!!, 10f, (h - 56f) / 2 + 4f, 84f, 56f)
            val tw = if (withArt) w - 80f - 92f else w - 80f
            g.exact { e -> e.textFit(title, w - 74f, 26f, tw, M3.T.TITLE_L, m.onSurface, 1, 2) }
            val lines = g.wrap(sub, tw, 12.5f)
            var y = 56f; for (l in lines) { g.text(l, w - 74f, y, 12.5f, Theme.TEXT2, 1, 0); y += Theme.ts(12.5f) * 1.55f }
            extra?.invoke(g, w, h); return@paint
        }
        g.radial(w - 34f, 34f, 70f, intArrayOf(C.a(color, .38f), C.a(color, 0f)))
        g.rrect(w - 60f, 6f, 56f, 56f, 18f, C.a(color, .16f)); g.strokeRRect(w - 59.5f, 6.5f, 55f, 55f, 18f, 1f, C.a(color, .5f))
        Icons.draw(g, icon, w - 32f, 34f, 30f, color, 2.2f)
        g.glowText(title, w - 74f, 26f, 21f, Theme.TEXT, C.a(color, .5f), 10f, 1, 2)
        val lines = g.wrap(sub, w - 80f, 12.5f)
        var y = 56f; for (l in lines) { g.text(l, w - 74f, y, 12.5f, Theme.TEXT2, 1, 0); y += Theme.ts(12.5f) * 1.55f }
        extra?.invoke(g, w, h)
    }) { override fun measure(width: Float): Float { w = width; h = if (extra != null) fixedH else heroH(sub, width, fixedH, title, false); return h } }, pad = 14f, glow = color)

    /** Rows of «label … value» drawn in one node. */
    /** Label/value rows. v10: measured — a value that does not fit beside its label moves to its own line(s) under it (no «…»). */
    fun kv(rows: List<Pair<String, String>>, valueColor: Int = Theme.TEXT, rowH: Float = 38f): Node = KV(rows, valueColor, rowH)
    class KV(val rows: List<Pair<String, String>>, val valueColor: Int, val rowH: Float) : Node() {
        private class L(val y: Float, val h: Float, val lines: List<String>?)
        private val ls = ArrayList<L>()
        override fun measure(width: Float): Float { w = width; ls.clear(); var y = 0f; val g = Measure.g
            for (r in rows) { val lw = (g?.textWidth(r.first, 13f) ?: 60f) + 14f; val vw = g?.textWidth(rtl(r.second), 13.5f, 1) ?: 0f
                if (vw <= w - lw || g == null) { ls += L(y, rowH, null); y += rowH }
                else { val lines = g.wrap(r.second, w, 13.5f, 1); val hh = 10f + 18f + lines.size * 21f + 8f; ls += L(y, hh, lines); y += hh } }
            h = y; return h }
        override fun draw(g: G2) {
            for ((i, r) in rows.withIndex()) { val l = ls.getOrNull(i) ?: continue
                if (i > 0) { if (Theme.clean) g.rect(0f, l.y, w, 1f, Theme.HAIRLINE) else g.gradRRect(0f, l.y, w, 1f, 0f, 0f, 0f, w, 0f, intArrayOf(0x00FFFFFF, Theme.HAIRLINE, 0x00FFFFFF)) }
                if (l.lines == null) { val y = l.y + rowH / 2; g.text(r.first, w, y, 13f, Theme.TEXT2, 1, 0); g.text(rtl(r.second), 0f, y, 13.5f, valueColor, -1, 1) }
                else { g.text(r.first, w, l.y + 10f + 9f, 13f, Theme.TEXT2, 1, 0); var y = l.y + 10f + 18f + 10.5f
                    for (t in l.lines) { g.text(rtl(t), w, y, 13.5f, valueColor, 1, 1); y += 21f } } }
        }
    }

    /** Grid of stat tiles: (label, value, color). v10: measured — the column count drops (3 → 2 → 1) until every label (11 sp) and
     *  value (≥ 12 sp after one autosize step) fits its tile; nothing is truncated. */
    fun tiles(items: List<Triple<String, String, Int>>, cols: Int = 3, th: Float = 70f, valueSize: Float = 17f): Node = Tiles(items, cols, th, valueSize)
    class Tiles(val items: List<Triple<String, String, Int>>, val maxCols: Int, val th: Float, val valueSize: Float) : Node() {
        private var cols = maxCols
        override fun measure(width: Float): Float { w = width; val g = Measure.g; cols = maxCols
            if (g != null) while (cols > 1) { val cw = (w - (cols - 1) * 8f) / cols
                if (items.all { g.textWidth(it.first, 11f) <= cw - 12f && g.textWidth(it.second, maxOf(12f, valueSize * .8f), 2) <= cw - 12f }) break; cols-- }
            val rows = (items.size + cols - 1) / cols; h = rows * th + (rows - 1) * 8f; return h }
        override fun draw(g: G2) {
            val cw = (w - (cols - 1) * 8f) / cols
            for ((i, t) in items.withIndex()) {
                val c = i % cols; val r = i / cols; val x = w - (c + 1) * cw - c * 8f; val y = r * (th + 8f)
                if (Theme.clean) g.rrect(x, y, cw, th, M3.R.L, C.mix(Theme.CHIP, t.third, .08f))   // v13: tonal stat tile
                else { g.rrect(x, y, cw, th, 16f, C.a(t.third, .09f)); g.strokeRRect(x + .5f, y + .5f, cw - 1, th - 1, 16f, 1f, C.a(t.third, .28f)) }
                g.text(t.first, x + cw / 2, y + 20f, 11f, Theme.TEXT3, 0, 0)
                var vs = valueSize; while (vs > 12f && g.textWidth(t.second, vs, 2) > cw - 12f) vs -= 0.5f
                g.text(rtl(t.second), x + cw / 2, y + th - 24f, vs, t.third, 0, 2)
            }
        }
    }

    /** Horizontal row of small pill buttons. */
    /** v12: pill buttons in a right-to-left FLOW that wraps to as many rows as needed (never runs off-screen). */
    fun pills(items: List<Pair<String, () -> Unit>>, color: Int = Theme.accent): Node = PillFlow(items, color)
    class PillFlow(val items: List<Pair<String, () -> Unit>>, val color: Int) : Custom(36f, null, { _, _, _ -> }) {
        private val rects = ArrayList<FloatArray>()
        private fun lay(width: Float) { rects.clear(); val g = Measure.g; var x = width; var row = 0; val ph = Theme.ts(12.5f) * 1.35f + 14f
            for ((t, _) in items) { val tw = minOf(width, (g?.textWidth(t, 12.5f, 1) ?: t.length * 7f * Theme.fontScale) + 28f)
                if (x - tw < -0.5f && x < width) { row++; x = width }
                rects += floatArrayOf(x - tw, row * (ph + 8f), tw, ph); x -= tw + 8f }
            fixedH = if (rects.isEmpty()) 0f else rects.last()[1] + ph + 2f }
        override fun measure(width: Float): Float { lay(width); return super.measure(width) }
        override fun draw(g: G2) { if (rects.size != items.size) lay(w)
            for ((i, r) in rects.withIndex()) { val (x, y, tw, ph) = r.let { listOf(it[0], it[1], it[2], it[3]) }
                if (Theme.clean) { val m = M3.c   // v13: M3 tonal suggestion chips (secondaryContainer, 8 dp corners)
                    g.exact { e -> e.rrect(x, y + 1f, tw, ph - 2f, M3.R.S, m.secondaryContainer); e.text(items[i].first, x + tw / 2, y + ph / 2, 12.5f, m.onSecondaryContainer, 0, 1) }; continue }
                g.rrect(x, y + 1f, tw, ph - 2f, (ph - 2f) / 2, C.a(color, .14f)); g.strokeRRect(x + .5f, y + 1.5f, tw - 1, ph - 3f, (ph - 2f) / 2, 1f, C.a(color, .5f))
                g.text(items[i].first, x + tw / 2, y + ph / 2, 12.5f, color, 0, 1) } }
        init { onTapAt = { tx, ty -> for ((i, r) in rects.withIndex()) if (tx in r[0]..(r[0] + r[2]) && ty in r[1]..(r[1] + r[3])) { items[i].second(); break } } }
        override fun semantics(o: SemOut): Boolean { for ((i, r) in rects.withIndex()) items.getOrNull(i)?.let { o.button(it.first, r[0], r[1], r[2], r[3]) }; return true }
    }

    /** A tappable field showing [label] and [value] (opens a picker). */
    fun field(label: String, value: String, icon: String = "calendar", color: Int = Theme.accent, onTap: () -> Unit) = Custom(58f, onTap) { g, w, h ->
        if (Theme.clean) g.exact { e -> val m = M3.c   // v13: M3 outlined field
            e.rrect(0f, 0f, w, h, M3.R.L, m.surfaceContainerLow); e.strokeRRect(.5f, .5f, w - 1, h - 1, M3.R.L, 1f, m.outline)
            e.rrect(w - 46f, 9f, 40f, 40f, M3.R.M, m.secondaryContainer); Icons.draw(e, icon, w - 26f, h / 2, 21f, m.onSecondaryContainer, 1.9f) }
        else { g.rrect(0f, 0f, w, h, 18f, 0x14FFFFFF); g.strokeRRect(.5f, .5f, w - 1, h - 1, 18f, 1f, C.a(color, .45f))
        g.rrect(w - 46f, 9f, 40f, 40f, 13f, C.a(color, .14f)); Icons.draw(g, icon, w - 26f, h / 2, 21f, color, 1.9f) }
        g.text(label, w - 56f, 18f, 11f, Theme.TEXT3, 1, 0)
        g.text(g.ellip(value, w - 90f, 15f, 1), w - 56f, 39f, 15f, Theme.TEXT, 1, 1)
        Icons.draw(g, "chevron", 18f, h / 2, 16f, Theme.TEXT3, 1.8f)
    }

    /** ‹ value › stepper (RTL: right arrow = previous). */
    fun stepper(value: String, sub: String? = null, onPrev: () -> Unit, onNext: () -> Unit) = Custom(if (sub != null) 56f else 46f) { g, w, h ->
        if (Theme.clean) g.exact { e -> val m = M3.c   // v13: tonal pill with two icon buttons
            e.rrect(0f, 0f, w, h, h / 2, m.surfaceContainerHigh); e.circle(24f, h / 2, 18f, m.secondaryContainer); e.circle(w - 24f, h / 2, 18f, m.secondaryContainer)
            e.save(); e.translate(w - 24f, h / 2); e.rotate(180f); Icons.draw(e, "chevron", 0f, 0f, 20f, m.onSecondaryContainer, 2f); e.restore()
            Icons.draw(e, "chevron", 24f, h / 2, 20f, m.onSecondaryContainer, 2f) }
        else { g.rrect(0f, 0f, w, h, h / 2, 0x12FFFFFF); g.strokeRRect(.5f, .5f, w - 1, h - 1, h / 2, 1f, Theme.HAIRLINE)
        g.save(); g.translate(w - 24f, h / 2); g.rotate(180f); Icons.draw(g, "chevron", 0f, 0f, 20f, Theme.accent, 2f); g.restore()
        Icons.draw(g, "chevron", 24f, h / 2, 20f, Theme.accent, 2f) }
        if (sub != null) { g.text(value, w / 2, h / 2 - 9f, 15.5f, Theme.TEXT, 0, 2); g.text(sub, w / 2, h / 2 + 13f, 11f, Theme.TEXT3, 0, 0) }
        else g.text(value, w / 2, h / 2, 15.5f, Theme.TEXT, 0, 2)
    }.also { n -> n.onTapAt = { x, _ -> if (x > n.w - 70f) onPrev() else if (x < 70f) onNext() }
        // review H2: «previous» (right, RTL), the value, «next» (left)
        n.semItems = { o -> o.button(PREV, n.w - 48f, 0f, 48f, n.h); o.text(listOfNotNull(value, sub).joinToString(Sem.SEP), 48f, 0f, n.w - 96f, n.h); o.button(NEXT, 0f, 0f, 48f, n.h) } }
    private const val PREV = "قبلی"; private const val NEXT = "بعدی"

    /** Attribution line. */
    fun attribution(t: String) = Label(t, 10.5f, Theme.TEXT3, 0, 0, 1.5f)

    /** Paragraph card with a title and «تفسیر سنتی» badge. */
    fun textCard(title: String, paras: List<String>, badge: Boolean = true, color: Int = Theme.accent): Node {
        val items = ArrayList<Node>()
        items += Custom(30f) { g, w, h ->
            g.rrect(w - 4f, 6f, 4f, 18f, 2f, color); g.shadowRRect(w - 4f, 6f, 4f, 18f, 2f, 8f, C.a(color, .8f))
            val bw = if (badge) tradBadge(g, 92f, h / 2) else 0f
            g.text(g.ellip(title, w - 14f - (if (badge) 100f else 0f), 15.5f, 2), w - 14f, h / 2, 15.5f, Theme.TEXT, 1, 2)
            if (bw > 92f) {}
        }
        for (p in paras) if (p.isNotBlank()) items += Label(p, 13.5f, Theme.TEXT2, 0, 1, 1.75f)
        return GlassCard(Column(items, gap = 8f), pad = 16f)
    }

    /** v12.4 (review N-M6): planetary hours are coloured by their planet (same palette as the hour wheel), never by a sa'd/nahs verdict. */
    fun planetColor(p: ir.nojum.calendar.ikh.Body): Int = Wheel.PCOL[p] ?: Theme.accent
    fun qualityColor(q: ir.nojum.calendar.ikh.Quality) = when (q) {
        ir.nojum.calendar.ikh.Quality.SAAD -> Theme.GREEN; ir.nojum.calendar.ikh.Quality.NAHS -> Theme.RED
        ir.nojum.calendar.ikh.Quality.MOMTAZEJ -> AMBER; else -> BLUE
    }
}

/** Wrapping selectable chips (RTL). */
class SelChips(var items: List<String>, var sel: Int, val color: Int = Theme.accent, val size: Float = 12.5f, val onSel: (Int) -> Unit) : Node() {
    private val boxes = ArrayList<FloatArray>()
    /** review L2: chips are drawn 34 dp tall but take touches over 48 dp — 7 dp of padding above and below each row (rows 14 dp
     *  apart), and a touch picks the nearest chip. */
    private val vpad = 7f
    override fun measure(width: Float): Float {
        w = width; boxes.clear(); val g = Measure.g; var x = width; val ch = maxOf(34f, Theme.ts(size) * 1.35f + 14f); var y = vpad
        for (t in items) {
            val cw = ((g?.textWidth(t, size, 1) ?: t.length * 7f) + 26f).coerceAtMost(width)
            if (x - cw < 0 && x < width) { x = width; y += ch + 2 * vpad }
            boxes += floatArrayOf(x - cw, y, cw, ch); x -= cw + 8f
        }
        h = if (items.isEmpty()) 0f else y + ch + vpad; return h
    }
    override fun semantics(o: SemOut): Boolean { for ((i, b) in boxes.withIndex()) items.getOrNull(i)?.let { o.button(it, b[0], b[1] - vpad, b[2], b[3] + 2 * vpad, role = Sem.TAB, selected = i == sel) }; return true }
    override fun semText(): String = items.getOrNull(sel) ?: ""
    private fun pick(px: Float, py: Float): Int { var best = -1; var bd = Float.MAX_VALUE
        for ((i, b) in boxes.withIndex()) { if (px < b[0] - 4f || px > b[0] + b[2] + 4f || py < b[1] - vpad || py > b[1] + b[3] + vpad) continue
            val d = Math.abs(px - (b[0] + b[2] / 2)) + Math.abs(py - (b[1] + b[3] / 2)); if (d < bd) { bd = d; best = i } }
        return best }
    override fun draw(g: G2) {
        for ((i, b) in boxes.withIndex()) {
            val on = i == sel; val r = b[3] / 2
            if (Theme.clean) { val m = M3.c   // v13 M3 filter chip: selected = secondaryContainer + check, else outlined (8 dp corners)
                g.exact { e -> if (on) e.rrect(b[0], b[1], b[2], b[3], M3.R.S, m.secondaryContainer) else e.strokeRRect(b[0] + .5f, b[1] + .5f, b[2] - 1, b[3] - 1, M3.R.S, 1f, m.outlineVariant)
                    val label = e.ellip(items[i], b[2] - (if (on) 30f else 16f), size, 1)
                    if (on) { val tw = e.textWidth(label, size, 1); val cx = b[0] + b[2] / 2 + tw / 2 + 4f; val cy = b[1] + b[3] / 2
                        e.line(cx, cy, cx + 3f, cy + 3f, 1.8f, m.onSecondaryContainer); e.line(cx + 3f, cy + 3f, cx + 8.5f, cy - 3.5f, 1.8f, m.onSecondaryContainer)
                        e.text(label, b[0] + b[2] / 2 - 6f, cy, size, m.onSecondaryContainer, 0, 1) }
                    else e.text(label, b[0] + b[2] / 2, b[1] + b[3] / 2, size, m.onSurfaceVariant, 0, 1) }
                continue }
            if (on) { g.shadowRRect(b[0], b[1], b[2], b[3], r, 10f, C.a(color, .45f)); g.gradRRect(b[0], b[1], b[2], b[3], r, b[0], b[1], b[0] + b[2], b[1] + b[3], intArrayOf(C.a(color, .95f), C.mix(color, Theme.accent2, .45f))) }
            else { g.rrect(b[0], b[1], b[2], b[3], r, 0x12FFFFFF); g.strokeRRect(b[0] + .5f, b[1] + .5f, b[2] - 1, b[3] - 1, r, 1f, Theme.HAIRLINE) }
            g.text(g.ellip(items[i], b[2] - 16f, size, 1), b[0] + b[2] / 2, b[1] + b[3] / 2, size, if (on) Theme.ON_ACCENT else Theme.TEXT2, 0, 1)
        }
    }
    override fun onTouch(e: TouchEvent): Boolean {
        if (e.type == Ev.UP) pick(e.x, e.y).let { if (it >= 0 && it != sel) { sel = it; Ui.haptic(); onSel(it) } }
        Ui.frame(); return true
    }
}

/** Custom-drawn list of rows (cheap for long lists): each row = title, subtitle, left value, dot color. */
/**
 * v9 list rows: never ellipsized. Title and value share a line only when both fit; otherwise the value moves to a chip
 * under the title (row grows). Subtitles wrap rather than truncate. Row heights are measured per row.
 */
class RowList(val rows: List<Row4>, val rowH: Float = 58f, val oneLine: Boolean = false, val onTap: ((Int) -> Unit)? = null) : Node() {
    class Row4(val title: String, val sub: String? = null, val value: String? = null, val color: Int = Theme.accent, val valueColor: Int = Theme.TEXT2, val strong: Boolean = false)
    private class L(var y: Float = 0f, var h: Float = 0f, var stacked: Boolean = false, var tLines: List<String> = emptyList(), var sLines: List<String> = emptyList(), var vW: Float = 0f, var tSize: Float = 14f)
    /**
     * v11 one-line titles: the title never wraps. If it does not fit next to the value column, the clause after the
     * last fitting separator («·»، «،»، « و »، « در »، « با »، « به ») moves to the start of the subtitle; failing that the
     * title steps down once to 12.5 sp; the last resort splits at a word boundary. No ellipsis.
     */
    private fun fitOne(g: G2?, t: String, maxW: Float): Triple<String, String?, Float> {
        if (g == null || g.textWidth(t, 14f, 1) <= maxW) return Triple(t, null, 14f)
        val seps = listOf(" · ", "، ", " و ", " در ", " با ", " به ")
        fun clean(h: String) = h.trim().trimEnd('·', '،', ' ').trim()
        val cuts = ArrayList<Pair<Int, String>>()
        for (sp in seps) { var i = t.indexOf(sp); while (i > 0) { cuts += i to sp; i = t.indexOf(sp, i + 1) } }
        for ((i, sp) in cuts.sortedByDescending { it.first }) {
            val head = clean(t.substring(0, i))
            if (head.length >= 4 && g.textWidth(head, 14f, 1) <= maxW) {
                val rest = t.substring(i + sp.length).trim()
                val tail = if (sp.trim() in listOf("·", "،")) rest else sp.trim() + " " + rest
                return Triple(head, tail, 14f)
            }
        }
        if (g.textWidth(t, 12.5f, 1) <= maxW) return Triple(t, null, 12.5f)
        val ws = isoWords(t); var head = ""; var k = 0
        while (k < ws.size) { val c = if (head.isEmpty()) ws[k] else head + " " + ws[k]; if (g.textWidth(c, 14f, 1) > maxW && head.isNotEmpty()) break; head = c; k++ }
        return Triple(head, ws.drop(k).joinToString(" ").ifEmpty { null }, 14f)
    }
    private val ls = ArrayList<L>()
    private var downRow = -1
    override fun semantics(o: SemOut): Boolean {
        for ((i, r) in rows.withIndex()) { val l = ls.getOrNull(i) ?: continue
            val label = listOfNotNull(r.title, r.sub, r.value).joinToString(Sem.SEP)
            if (onTap != null) o.button(label, 0f, l.y, w, l.h) else o.text(label, 0f, l.y, w, l.h) }
        return true }
    override fun semText(): String = rows.joinToString(Sem.SEP) { listOfNotNull(it.title, it.sub, it.value).joinToString(" ") }
    private fun wrapW(g: G2?, t: String, size: Float, weight: Int, maxW: Float): List<String> {
        if (t.indexOf('\n') >= 0) return t.split('\n').flatMap { wrapW(g, it, size, weight, maxW) }
        if (g == null || maxW < 30f || g.textWidth(t, size, weight) <= maxW) return listOf(t)
        // v11: break preferably at « · » separators (a date or a name is never split across lines when it fits alone)
        val segs = t.split(" · ")
        if (segs.size > 1) {
            val out = ArrayList<String>(); var cur = ""
            for (sg in segs) {
                val c = if (cur.isEmpty()) sg else "$cur · $sg"
                if (g.textWidth(c, size, weight) <= maxW) { cur = c; continue }
                if (cur.isNotEmpty()) out += cur
                if (g.textWidth(sg, size, weight) <= maxW) cur = sg
                else { val ww = wrapW(g, sg, size, weight, maxW); out += ww.dropLast(1); cur = ww.last() }
            }
            if (cur.isNotEmpty()) out += cur; return out
        }
        val out = ArrayList<String>(); var cur = ""
        for (wd in isoWords(t)) { val c = if (cur.isEmpty()) wd else "$cur $wd"; if (g.textWidth(c, size, weight) <= maxW || cur.isEmpty()) cur = c else { out += cur; cur = wd } }
        if (cur.isNotEmpty()) out += cur; return out
    }
    override fun measure(width: Float): Float {
        w = width; ls.clear(); val g = Measure.g; var y = 0f
        val vCol = if (!oneLine) 0f else rows.maxOfOrNull { r -> r.value?.let { (g?.textWidth(it, 12.5f, 1) ?: it.length * 7f) + 22f } ?: 0f } ?: 0f
        for (r in rows) {
            val l = L(); val avail = w - 30f
            if (oneLine) {
                val (tt, extra, ts) = fitOne(g, r.title, avail - vCol - 8f)
                l.vW = vCol; l.tSize = ts; l.tLines = listOf(tt)
                val sub = listOfNotNull(extra, r.sub).joinToString("\n").ifEmpty { null }
                l.sLines = sub?.let { wrapW(g, it, 12f, 0, avail - vCol - 8f) } ?: emptyList()
                val content = 21f + l.sLines.size * 18f
                l.h = maxOf(rowH, content + 20f); l.y = y; y += l.h; ls += l
                continue
            }
            val tW = g?.textWidth(r.title, 14f, 1) ?: r.title.length * 7f
            l.vW = if (r.value != null) (g?.textWidth(r.value, 12.5f, 1) ?: r.value.length * 7f) + 14f else 0f
            l.stacked = r.value != null && tW + l.vW > avail
            l.tLines = if (l.stacked || r.value == null) wrapW(g, r.title, 14f, 1, avail) else listOf(r.title)
            l.sLines = r.sub?.let { wrapW(g, it, 12f, 0, avail - (if (l.stacked) 0f else l.vW)) } ?: emptyList()
            val content = l.tLines.size * 21f + l.sLines.size * 18f + (if (l.stacked) 30f else 0f)
            l.h = maxOf(rowH, content + 20f); l.y = y; y += l.h; ls += l
        }
        h = y; return h
    }
    override fun draw(g: G2) {
        for ((i, r) in rows.withIndex()) {
            val l = ls.getOrNull(i) ?: continue; val y = l.y; val rh = l.h
            if (i == downRow) g.rrect(0f, y + 2f, w, rh - 4f, 12f, C.a(Theme.accent, .10f))
            if (r.strong) { g.rrect(0f, y + 3f, w, rh - 6f, 14f, C.a(r.color, .10f)); g.strokeRRect(.5f, y + 3.5f, w - 1, rh - 7f, 14f, 1f, C.a(r.color, .45f)) }
            if (i > 0 && !r.strong && !rows[i - 1].strong) g.rect(8f, y, w - 16f, 1f, Theme.HAIRLINE)
            val content = l.tLines.size * 21f + l.sLines.size * 18f + (if (l.stacked) 30f else 0f)
            var cy = y + (rh - content) / 2 + 10.5f
            g.circle(w - 12f, cy, 4f, r.color)
            for (t in l.tLines) { g.text(rtl(t), w - 26f, cy, l.tSize, Theme.TEXT, 1, 1); cy += 21f }
            cy -= 1.5f
            for (t in l.sLines) { g.text(rtl(t), w - 26f, cy, 12f, Theme.TEXT3, 1, 0); cy += 18f }
            if (r.value != null && oneLine) {
                val cw = l.vW - 8f; g.rrect(4f, y + rh / 2 - 12f, cw, 24f, 12f, C.a(r.color, .10f)); g.text(rtl(r.value), 4f + cw / 2, y + rh / 2, 12.5f, r.valueColor, 0, 1)
            } else if (r.value != null) {
                if (l.stacked) { val cw = l.vW; g.rrect(w - 26f - cw, cy - 3f, cw, 24f, 12f, C.a(r.color, .10f)); g.text(rtl(r.value), w - 26f - 7f, cy + 9f, 12.5f, r.valueColor, 1, 1) }
                else g.text(rtl(r.value), 4f, y + rh / 2, 12.5f, r.valueColor, -1, 1)
            }
        }
    }
    override fun onTouch(e: TouchEvent): Boolean {
        if (onTap == null) return false
        val i = ls.indexOfFirst { e.y >= it.y && e.y < it.y + it.h }
        when (e.type) { Ev.DOWN -> downRow = i; Ev.UP -> { if (downRow == i && i in rows.indices) { Ui.haptic(); onTap.invoke(i) }; downRow = -1 }; Ev.CANCEL -> downRow = -1; else -> {} }
        Ui.frame(); return true
    }
}

/** 13.2.3: M3 filter chips with several selected at once (each selected chip: secondaryContainer + check mark; others outlined). */
class SelChipsMulti(val items: List<String>, sel0: List<Boolean>, val size: Float = 12.5f, val onToggle: (Int, Boolean) -> Unit) : Node() {
    private val on = BooleanArray(items.size) { sel0.getOrElse(it) { false } }
    private val boxes = ArrayList<FloatArray>(); private val vpad = 7f
    override fun measure(width: Float): Float {
        w = width; boxes.clear(); val g = Measure.g; var x = width; val ch = maxOf(34f, Theme.ts(size) * 1.35f + 14f); var y = vpad
        for ((i, t) in items.withIndex()) { val cw = ((g?.textWidth(t, size, 1) ?: t.length * 7f) + (if (on[i]) 40f else 26f)).coerceAtMost(width)
            if (x - cw < 0 && x < width) { x = width; y += ch + 2 * vpad }; boxes += floatArrayOf(x - cw, y, cw, ch); x -= cw + 8f }
        h = if (items.isEmpty()) 0f else y + ch + vpad; return h
    }
    override fun semantics(o: SemOut): Boolean { for ((i, b) in boxes.withIndex()) o.button(items[i], b[0], b[1] - vpad, b[2], b[3] + 2 * vpad, role = Sem.SWITCH, checked = if (on[i]) 1 else 0); return true }
    override fun draw(g: G2) { val m = M3.c
        g.exact { e -> for ((i, b) in boxes.withIndex()) { val cy = b[1] + b[3] / 2
            if (on[i]) { e.rrect(b[0], b[1], b[2], b[3], M3.R.S, m.secondaryContainer); val label = e.ellip(items[i], b[2] - 40f, size, 1); val tw = e.textWidth(label, size, 1)
                val cx = b[0] + b[2] / 2 + tw / 2 + 2f
                e.line(cx, cy, cx + 3f, cy + 3f, 1.8f, m.onSecondaryContainer); e.line(cx + 3f, cy + 3f, cx + 8.5f, cy - 3.5f, 1.8f, m.onSecondaryContainer)
                e.text(label, b[0] + b[2] / 2 - 7f, cy, size, m.onSecondaryContainer, 0, 1) }
            else { e.strokeRRect(b[0] + .5f, b[1] + .5f, b[2] - 1, b[3] - 1, M3.R.S, 1f, m.outline); e.text(e.ellip(items[i], b[2] - 16f, size, 1), b[0] + b[2] / 2, cy, size, m.onSurfaceVariant, 0, 1) } } }
    }
    override fun onTouch(e: TouchEvent): Boolean {
        if (e.type == Ev.UP) for ((i, b) in boxes.withIndex()) if (e.x >= b[0] - 4f && e.x <= b[0] + b[2] + 4f && e.y >= b[1] - vpad && e.y <= b[1] + b[3] + vpad) { on[i] = !on[i]; Ui.haptic(); onToggle(i, on[i]); break }
        Ui.frame(); return true
    }
}
