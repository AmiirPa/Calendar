package ir.nojum.calendar.gfx.ui

/**
 * v12: in-app / JVM preview of the STANDARD notification (app/NText + res/layout/n12_*). It mirrors the RemoteViews layout:
 * system header row, title, sub line, prayer cells (one row of ≤ 6, or rows of 3 at the two largest sizes), countdown, detail
 * lines that wrap. Every block is measured, so nothing overlaps at any width, size or alignment. It is a preview drawn with the
 * app's renderer — on the phone the same texts are laid out by the system TextViews of the layout.
 */
object NotifStd {
    class Data(val title: String, val sub: String, val prayers: List<Pair<String, String>>, val next: Int, val countdown: String, val detail: List<String>, val holiday: Boolean = false)
    fun weights(font: Int): Pair<Int, Int> = when (font) { 1 -> 11 to 11; 2 -> 12 to 12; else -> 1 to 0 }
    /** Draws the expanded card at (0,0) with width [w]; returns its height. [draw] = false only measures. */
    /** In-app previews of a notification keep factor 1 (as posted), like widgets ([Rs.raw]). */
    fun paint(g: G2, w: Float, font: Int, k: Float, align: Int, dark: Boolean, d: Data, draw: Boolean = true): Float = Rs.raw { paint0(g, w, font, k, align, dark, d, draw) }
    private fun paint0(g: G2, w: Float, font: Int, k: Float, align: Int, dark: Boolean, d: Data, draw: Boolean): Float {
        // minimal palette (same tokens as the app): neutral greys, one accent
        val bg = if (dark) 0xFF1F1F1F.toInt() else 0xFFF4F4F4.toInt(); val fg = if (dark) M3.Min.INK_D else M3.Min.INK_L; val fg2 = if (dark) M3.Min.INK2_D else M3.Min.INK2_L
        val acc = if (dark) M3.Min.ACCENT_D else M3.Min.ACCENT_L
        val (wb, wr) = weights(font); val pad = 16f; val inner = w - pad * 2
        val tS = 15f * k; val bS = 13.5f * k
        fun lh(sz: Float) = Theme.ts(sz) * 1.42f
        fun ax(): Float = when (align) { 1 -> w / 2; 2 -> pad; else -> w - pad }
        val al = when (align) { 1 -> 0; 2 -> -1; else -> 1 }
        // measure
        val titleL = g.wrap(d.title, inner, tS, wb); val subL = g.wrap(d.sub, inner, bS, wr)
        val det = d.detail.flatMap { g.wrap(it, inner, bS, wr) }
        val split = k >= 1.12f; val per = if (split) 3 else maxOf(1, d.prayers.size.coerceAtMost(6))
        val rows = if (d.prayers.isEmpty()) 0 else (d.prayers.size.coerceAtMost(6) + per - 1) / per
        val cellH = lh(12f * k) + lh(14.5f * k) + 6f
        val headH = 30f
        val h = headH + titleL.size * lh(tS) + subL.size * lh(bS) + (if (rows > 0) 6f + rows * cellH else 0f) + (if (d.countdown.isNotEmpty()) lh(bS) + 2f else 0f) + (if (det.isNotEmpty()) 4f + det.size * lh(bS) * 1.12f else 0f) + 14f
        if (!draw) return h
        g.rrect(0f, 0f, w, h, 24f, bg)
        // system header (icon + app name), always drawn by the system in the phone's own font
        g.circle(w - pad - 8f, 16f, 8f, acc); g.text("۲۸", w - pad - 8f, 16f, 8f, Theme.ON_WHITE, 0, 2)
        g.text("تقویم نجومی", w - pad - 24f, 16f, 11f, fg2, 1, 0)
        var y = headH
        for (l in titleL) { g.text(l, ax(), y + lh(tS) / 2, tS, if (d.holiday) 0xFFE53935.toInt() else fg, al, wb); y += lh(tS) }
        for (l in subL) { g.text(l, ax(), y + lh(bS) / 2, bS, fg2, al, wr); y += lh(bS) }
        if (rows > 0) { y += 6f
            val n = d.prayers.size.coerceAtMost(6)
            for (i in 0 until n) { val r = i / per; val c = i % per; val cw = inner / per
                val cx = w - pad - cw * (c + .5f); val cy = y + r * cellH; val hot = i == d.next
                g.save(); g.setFit(cx - cw / 2 + 2f, cx + cw / 2 - 2f)
                g.textFit(d.prayers[i].first, cx, cy + 3f + lh(12f * k) / 2, cw - 4f, 12f * k, if (hot) acc else fg2, 0, wr, .7f)
                g.textFit(d.prayers[i].second, cx, cy + 3f + lh(12f * k) + lh(14.5f * k) / 2, cw - 4f, 14.5f * k, if (hot) acc else fg, 0, wb, .7f)
                g.restore() }
            y += rows * cellH }
        if (d.countdown.isNotEmpty()) { g.text(d.countdown, ax(), y + 2f + lh(bS) / 2, bS, fg2, al, wr); y += lh(bS) + 2f }
        if (det.isNotEmpty()) { y += 4f; for (l in det) { g.text(l, ax(), y + lh(bS) * 1.12f / 2, bS, fg2, al, wr); y += lh(bS) * 1.12f } }
        return h
    }
}
