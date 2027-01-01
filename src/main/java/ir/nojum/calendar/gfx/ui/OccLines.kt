package ir.nojum.calendar.gfx.ui

import ir.nojum.calendar.gfx.data.Occasion

/**
 * 13.2.2 (owner: «مناسبت‌ها ناقص و تکه‌تکه نمایش داده می‌شوند») — ONE layout for occasion text in the date notification, the widgets
 * and previews. Before: the first occasion only, glued to the sunrise/noon/sunset line with «•», then fitted by dropping «•» clauses or
 * cut with «…» / take(42) — silently incomplete.
 *
 *  - every occasion starts on its own line and is wrapped at whole words only (the shared [wrap]: spaces are the only break points, so a
 *    ZWNJ word such as «می‌شود» or a date/number unit is never split); each line is drawn as ONE text run (one shaped RTL paragraph, no
 *    per-word tiles), so Persian/Arabic joining and bidi of mixed numbers are done by the text engine over the whole line.
 *  - when the room is short the size steps down (to [minK]); only when even that cannot hold everything, whole occasions are kept and
 *    the rest is named explicitly («… و ۲ مناسبت دیگر») — never a word cut in the middle, never a silent drop.
 */
object OccLines {
    class L(val text: String, val holiday: Boolean, val more: Boolean = false, val first: Boolean = true)
    /** [lines] to draw at [size]; [hidden] occasions that did not fit (already named by the last «more» line). */
    class Out(val lines: List<L>, val size: Float, val hidden: Int) { val complete get() = hidden == 0 }

    /** Display items of a day: plain-Persian titles with the user's digits, holiday flag; astronomical rows (kind 3) optional. */
    fun items(list: List<Occasion>, withAstro: Boolean = false): List<Pair<String, Boolean>> =
        list.filter { withAstro || it.kind != 3 }.map { DateFmt.digits(ir.nojum.calendar.gfx.data.Terms.plain(it.title).trim()) to it.holiday }
            .filter { it.first.isNotEmpty() }.distinctBy { it.first }

    fun more(n: Int) = "… و ${Fa.d(n)} مناسبت دیگر"

    /** Lays out [items] in ≤ [maxLines] lines of ≤ [maxW] (dp) at [size], shrinking down to [minK] × size before anything is left out. */
    /** [maxH] (with [lh], the line pitch of a size) limits the lines by height: a smaller size fits more lines. */
    fun layout(g: G2, items: List<Pair<String, Boolean>>, maxW: Float, size: Float, weight: Int = 0, maxLines0: Int = Int.MAX_VALUE, minK: Float = .82f,
               maxH: Float = Float.MAX_VALUE, lh: (Float) -> Float = ::lineH): Out {
        fun cap(z: Float) = minOf(maxLines0, if (maxH == Float.MAX_VALUE) Int.MAX_VALUE else (maxH / lh(z) + .01f).toInt())
        if (items.isEmpty() || cap(size * minK) <= 0) return Out(emptyList(), size, items.size)
        val steps = listOf(1f, .94f, .88f, minK).filter { it >= minK }.distinct()
        var last: List<List<L>> = emptyList(); var z = size
        for (k in steps) { z = size * k
            last = items.map { (t, h) -> g.wrap(t, maxW, z, weight).mapIndexed { i, x -> L(x, h, false, i == 0) } }
            if (last.sumOf { it.size } <= cap(z) && last.all { o -> o.all { g.textWidth(it.text, z, weight) <= maxW + .5f } }) return Out(last.flatten(), z, 0)
        }
        val maxLines = cap(z).coerceAtLeast(1)
        // keep whole occasions, then one line that names the rest
        val out = ArrayList<L>(); var used = 0; var shown = 0
        for ((i, o) in last.withIndex()) { val rest = items.size - i - 1
            val need = o.size + (if (rest > 0) 1 else 0)
            if (used + need <= maxLines) { out += o; used += o.size; shown++ } else break }
        val hidden = items.size - shown
        if (hidden > 0) {
            if (shown == 0) {   // even the first occasion is longer than the room (a tiny widget): its whole words that fit, then «…»
                val first = last.first(); val room = (maxLines - (if (items.size > 1) 1 else 0)).coerceAtLeast(1)
                first.take(room).forEachIndexed { i, l -> out += if (i == room - 1 && first.size > room) L(trimWords(g, l.text, maxW, z, weight), l.holiday, false, i == 0) else l }
                if (items.size > 1 && out.size < maxLines) out += L(more(items.size - 1), false, true)
                return Out(out.take(maxLines), z, items.size - 1 + (if (first.size > room) 1 else 0))
            }
            out += L(more(hidden), false, true)
        }
        return Out(out, z, hidden)
    }
    /** Whole words of [s] that fit with a trailing «…» (collapsed views / tiny widgets only). */
    fun trimWords(g: G2, s: String, maxW: Float, size: Float, weight: Int = 0): String {
        if (g.textWidth("$s…", size, weight) <= maxW) return "$s…"
        val w = s.split(' ').toMutableList()
        while (w.size > 1 && g.textWidth(w.joinToString(" ") + "…", size, weight) > maxW) w.removeAt(w.size - 1)
        return w.joinToString(" ") + "…"
    }
    /** One line for a collapsed view: every occasion «•»-joined when it fits, otherwise the first ones by whole words + «…». */
    fun oneLine(g: G2, items: List<Pair<String, Boolean>>, maxW: Float, size: Float, weight: Int = 0): String {
        val all = items.joinToString(UiText.SEP) { it.first }
        return if (g.textWidth(all, size, weight) <= maxW) all else trimWords(g, all, maxW, size, weight)
    }
    fun lineH(size: Float) = Theme.ts(size) * 1.42f
    /** In-app day card (Home13 month card): every occasion as its own wrapped paragraph (the first in the title size), holidays in the
     *  holiday colour, the others on-surface / on-surface-variant. Returns the bottom y. */
    fun card(g: G2, titles: List<Pair<String, Boolean>>, width: Float, top: Float, draw: Boolean, first: Int, other: Int, holiday: Int): Float { var y = top
        for ((i, tt) in titles.withIndex()) { val sz = if (i == 0) M3.T.TITLE_S else M3.T.BODY_M
            // 13.2.3 fix (owner: text drawn off-screen to the right): textBlock's x is the LEFT edge of the box (align 1 draws at x + width),
            // it was given the right edge (width − 16) → every line started beyond the card; the harakat colour was the int 1 (transparent)
            val col = if (tt.second) holiday else first
            y += g.textBlock(UiText.clean(tt.first), 16f, y, width - 32f, sz, col, col, if (i == 0) 2 else 0, 1.5f, 1, draw = draw) + 4f }
        return y }
    /** Widgets: lays out and draws the occasions in the box right edge [x] (RTL), [top], [maxW] × [maxH]; [bullet] > 0 draws a dot before
     *  the first line of each occasion (text indented by it). [put] draws one line (a widget may add a glow). Returns the height used. */
    fun block(g: G2, items: List<Pair<String, Boolean>>, x: Float, top: Float, maxW: Float, maxH: Float, size: Float, color: Int, holiday: Int,
              weight: Int = 0, bullet: Float = 0f, minK: Float = .8f, put: (String, Float, Float, Float, Int) -> Unit = { t, xx, y, z, c -> g.text(t, xx, y, z, c, 1, weight) }): Float {
        if (items.isEmpty() || maxH <= 0f) return 0f
        val ind = if (bullet > 0f) bullet * 2f + 6f else 0f
        val o = layout(g, items, maxW - ind, size, weight, Int.MAX_VALUE, minK, maxH)
        val lh = lineH(o.size); var y = top + lh / 2
        for (l in o.lines) { val c = if (l.holiday && !l.more) holiday else color
            if (bullet > 0f && l.first && !l.more) g.circle(x - bullet, y, bullet, c)
            put(l.text, x - ind, y, o.size, c); y += lh }
        return o.lines.size * lh
    }
    /** Draws [o] from [top]; each line ONE text run. Returns the height used. */
    fun draw(g: G2, o: Out, x: Float, top: Float, color: Int, holiday: Int, align: Int = 1, weight: Int = 0, lh: Float = lineH(o.size)): Float {
        var y = top + lh / 2
        for (l in o.lines) { g.text(l.text, x, y, o.size, if (l.holiday && !l.more) holiday else color, align, weight); y += lh }
        return o.lines.size * lh
    }
}
