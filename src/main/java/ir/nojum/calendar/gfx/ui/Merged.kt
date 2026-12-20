package ir.nojum.calendar.gfx.ui

/**
 * v13.1 merged pages (Tools information architecture): related pages behind ONE entry, shown as tabs (M3 filter chips) above the
 * selected page's own content. Every original page keeps its id and still opens directly; nothing is deleted.
 */
object Merged {
    private val sel = HashMap<String, Int>()
    fun open(app: NojumApp, id: String, title: String, sub: String, tabs: List<String>) {
        app.openPage(id, title, sub) { a -> build(a, id, tabs) }
    }
    fun build(app: NojumApp, id: String, tabs0: List<String>): MutableList<Node> {
        val tabs = tabs0.filter { app.hasFeature(it) }
        val out = ArrayList<Node>()
        if (tabs.isEmpty()) { out += Label("این بخش در دسترس نیست", M3.T.BODY_M, Theme.TEXT3, 0, 1); return out }
        val i = (sel[id] ?: 0).coerceIn(0, tabs.size - 1)
        out += TabChips(tabs.map { app.featureTitle(it) ?: it }, i) { k -> sel[id] = k; app.rebuildFeature() }
        out.addAll(app.featureContent(tabs[i]) ?: mutableListOf<Node>(Label("این بخش فعلاً در دسترس نیست", M3.T.BODY_M, Theme.TEXT3, 0, 1)))
        return out
    }
}

/** M3 filter-chip tab row (wraps; RTL): the selected chip is secondaryContainer with a check icon, the others outlined. */
class TabChips(val labels: List<String>, var selected: Int, val onSelect: (Int) -> Unit) : Node() {
    private val boxes = ArrayList<FloatArray>()
    override fun measure(width: Float): Float {
        w = width; boxes.clear(); val g = Measure.g; var x = width; var y = 0f; val ch = 36f
        for ((i, l) in labels.withIndex()) {
            val tw = (g?.textWidth(l, M3.T.LABEL_L, 3) ?: l.length * 7f) + 32f + (if (i == selected) 22f else 0f)
            val cw = minOf(width, tw)
            if (x - cw < 0f && x < width) { x = width; y += ch + 8f }
            boxes += floatArrayOf(x - cw, y, cw, ch); x -= cw + 8f
        }
        h = if (boxes.isEmpty()) 0f else y + ch; return h
    }
    override fun draw(g: G2) {
        val m = M3.c
        g.exact { e -> for ((i, b) in boxes.withIndex()) { val on = i == selected
            if (on) e.rrect(b[0], b[1], b[2], b[3], M3.R.S, m.secondaryContainer) else e.strokeRRect(b[0] + .5f, b[1] + .5f, b[2] - 1f, b[3] - 1f, M3.R.S, 1f, m.outlineVariant)
            var tx = b[0] + b[2] - 16f
            if (on) { Icons.draw(e, "check", tx - 8f, b[1] + b[3] / 2, 18f, m.onSecondaryContainer); tx -= 22f }
            e.textFit(labels[i], tx, b[1] + b[3] / 2, b[2] - 28f - (if (on) 22f else 0f), M3.T.LABEL_L, if (on) m.onSecondaryContainer else m.onSurfaceVariant, 1, 3, .7f) } }
    }
    override fun onTouch(e: TouchEvent): Boolean {
        if (e.type == Ev.UP) { val i = boxes.indexOfFirst { e.x >= it[0] && e.x <= it[0] + it[2] && e.y >= it[1] && e.y <= it[1] + it[3] }
            if (i >= 0 && i != selected) { selected = i; Ui.haptic(); onSelect(i) } }
        return true
    }
}
