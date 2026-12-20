package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.ikh.Hafez
import kotlin.math.*

/** hafez: take a fal with a niyyat animation, read the full ghazal + تعبیر; browse/search all 495 ghazals. */
object HafezPage : FPage() {
    var tab = 0
    var falN = 0
    private var animStart = -1L
    var query = ""; var open = 0; var limit = 40; var notes = false
    private val ANIM = 2200L

    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += TabBar(listOf("فال حافظ", "دیوان غزلیات"), tab) { tab = it; refresh() }
        if (tab == 0) fal(app, out) else browse(app, out)
        out += FW.attribution(Hafez.source)
        return out
    }

    private fun takeFal() { falN = java.util.Random().nextInt(Hafez.count) + 1; animStart = Ui.now; notes = false; refresh() }

    private fun fal(app: NojumApp, out: ArrayList<Node>) {
        val animating = animStart >= 0 && Ui.now - animStart < ANIM
        if (falN == 0 || animating) {
            out += GlassCard(Column(arrayListOf(niyyat(animating), FW.note(if (animating) "دیوان گشوده می‌شود…" else
                "«ای حافظ شیرازی! تو محرم هر رازی، تو را به خدا و به شاخ نباتت قسم می‌دهم که هر چه صلاح و مصلحت می‌بینی برایم آشکار و آرزوی مرا برآورده سازی.»", 0, Theme.TEXT2, 13f),
                if (animating) Spacer(48f) else Button("نیت کردم، فال بگیر", "book") { takeFal() }), gap = 12f), pad = 16f, glow = Theme.accent)
            out += FW.tradNote("فال حافظ سنتی کهن ایرانی است؛ برای تفأل و تأمل، نه پیشگویی.")
            return
        }
        ghazal(app, out, falN, true)
        out += Button("فال دوباره", "convert", filled = false) { takeFal() }
    }

    /** Open book with drifting pages and a glowing «حافظ» seal; spins while animating. */
    private fun niyyat(animating: Boolean) = Custom(250f) { g, w, h ->
        val t = if (animating) (Ui.now - animStart) / ANIM.toFloat() else 0f
        if (animating && t >= 1f) { animStart = -1; refreshAsync() }
        val cx = w / 2; val cy = h / 2 + 6f; val now = Ui.now / 1000f
        g.radial(cx, cy, 130f, intArrayOf(C.a(Theme.accent, .30f + .2f * sin(now * 2f)), C.a(Theme.accent, 0f)))
        for (i in 0 until 18) { val a = now * .4f + i * 20f * PI.toFloat() / 180f; val r = 92f + 8f * sin(now + i)
            g.circle(cx + cos(a) * r, cy + sin(a) * r * .55f, 1.6f + (i % 3), C.a(Theme.accent2, .35f + .3f * sin(now * 3 + i))) }
        // book
        val bw = 150f; val bh = 104f
        g.shadowRRect(cx - bw / 2, cy - bh / 2, bw, bh, 8f, 22f, C.a(Theme.accent, .5f))
        val left = Path2().moveTo(cx, cy - bh / 2 + 8f).quadTo(cx - bw / 4, cy - bh / 2 - 6f, cx - bw / 2, cy - bh / 2 + 2f).lineTo(cx - bw / 2, cy + bh / 2).quadTo(cx - bw / 4, cy + bh / 2 - 10f, cx, cy + bh / 2 + 4f).close()
        val right = Path2().moveTo(cx, cy - bh / 2 + 8f).quadTo(cx + bw / 4, cy - bh / 2 - 6f, cx + bw / 2, cy - bh / 2 + 2f).lineTo(cx + bw / 2, cy + bh / 2).quadTo(cx + bw / 4, cy + bh / 2 - 10f, cx, cy + bh / 2 + 4f).close()
        g.fillPath(left, 0xFFF3E6C4.toInt()); g.fillPath(right, 0xFFFBF1D8.toInt()); g.strokePath(left, 1.4f, 0xFFB08A3C.toInt()); g.strokePath(right, 1.4f, 0xFFB08A3C.toInt())
        for (k in 0 until 6) { val y = cy - bh / 2 + 22f + k * 13f; g.line(cx - bw / 2 + 12f, y, cx - 10f, y + 2f, 1f, 0x55705020); g.line(cx + 10f, y + 2f, cx + bw / 2 - 12f, y, 1f, 0x55705020) }
        if (animating) { // flipping page
            val f = (t * 5f) % 1f; val sx = cos(f * PI.toFloat())
            val pg = Path2().moveTo(cx, cy - bh / 2 + 8f).lineTo(cx + bw / 2 * sx, cy - bh / 2 + 2f - 10f * sin(f * PI.toFloat())).lineTo(cx + bw / 2 * sx, cy + bh / 2 - 10f * sin(f * PI.toFloat())).lineTo(cx, cy + bh / 2 + 4f).close()
            g.fillPath(pg, if (sx > 0) 0xFFFFF7E4.toInt() else 0xFFE9D9B0.toInt()); g.strokePath(pg, 1f, 0xFFB08A3C.toInt()); Ui.frame()
        }
        g.circle(cx, cy - bh / 2 - 26f, 22f, C.a(Theme.accent, .2f)); g.strokeCircle(cx, cy - bh / 2 - 26f, 22f, 1.5f, Theme.accent)
        g.glowText("حافظ", cx, cy - bh / 2 - 26f, 14f, Theme.accent, C.a(Theme.accent, .7f), 6f, 0, 2)
        Ui.frame()
    }

    private fun ghazal(app: NojumApp, out: ArrayList<Node>, n: Int, isFal: Boolean) {
        val gz = Hafez.ghazal(n)
        out += GlassCard(Custom(78f) { g, w, h ->
            g.radial(w / 2, h / 2, 120f, intArrayOf(C.a(Theme.accent, .22f), C.a(Theme.accent, 0f)))
            g.glowText("غزل شماره‌ی ${Fa.d(gz.number)}", w / 2, 26f, 21f, Theme.accent, C.a(Theme.accent, .6f), 10f, 0, 2)
            g.text(if (isFal) "فال شما · ${Fa.d(gz.couplets.size)} بیت" else "${Fa.d(gz.couplets.size)} بیت", w / 2, 58f, 12f, Theme.TEXT2, 0, 0)
        }, pad = 12f, glow = Theme.accent)
        val verses = ArrayList<Node>()
        for ((i, c) in gz.couplets.withIndex()) {
            if (i > 0) verses += Custom(14f) { g, w, h -> g.line(w * .3f, h / 2, w * .45f, h / 2, 1f, C.a(Theme.accent, .3f)); g.line(w * .55f, h / 2, w * .7f, h / 2, 1f, C.a(Theme.accent, .3f)); g.circle(w / 2, h / 2, 2.4f, C.a(Theme.accent, .7f)) }
            verses += Label(c.getOrElse(0) { "" }, 15.5f, Theme.TEXT, 1, 1, 1.7f)
            if (c.size > 1) verses += Label(c[1], 15.5f, Theme.TEXT, 1, -1, 1.7f)
            if (notes && gz.coupletNotes.getOrNull(i)?.isNotBlank() == true) verses += Label(gz.coupletNotes[i].replace("\n", " "), 12f, Theme.TEXT3, 0, 1, 1.6f)
        }
        out += GlassCard(Column(verses, gap = 2f), pad = 18f)
        if (gz.coupletNotes.any { it.isNotBlank() }) out += FW.pills(listOf((if (notes) "پنهان کردن معنی ابیات" else "نمایش معنی ابیات") to { notes = !notes; refresh() }), Theme.accent2)
        if (gz.tabir.isNotBlank()) out += FW.textCard("تعبیر فال", listOf(gz.tabir), true, Theme.accent)
        val sum = gz.summary.removePrefix("هوش مصنوعی:").trim()
        if (sum.isNotBlank()) out += FW.textCard("درون‌مایه‌ی غزل", listOf(sum), false, Theme.accent2)
    }

    private fun browse(app: NojumApp, out: ArrayList<Node>) {
        if (open > 0) {
            out += FW.pills(listOf("بازگشت به فهرست" to { open = 0; refresh() }, "غزل قبلی" to { if (open > 1) open--; refresh() }, "غزل بعدی" to { if (open < Hafez.count) open++; refresh() }))
            ghazal(app, out, open, false); return
        }
        out += FField("جست‌وجو در دیوان (واژه یا مصراع)", query, FInput.FA, "book", app) { query = it; limit = 40; refresh() }
        val ids = if (query.isBlank()) (1..Hafez.count).toList() else Hafez.search(query, 495)
        out += FW.note(if (query.isBlank()) "${Fa.d(Hafez.count)} غزل · برای خواندن بزنید" else "${Fa.d(ids.size)} غزل شامل «$query»", 1)
        val shown = ids.take(limit)
        if (shown.isEmpty()) out += FW.errorCard("یافت نشد", "واژه‌ی دیگری را امتحان کنید.")
        else out += GlassCard(RowList(shown.map { n -> val gz = Hafez.ghazal(n); RowList.Row4(gz.firstLine, gz.couplets.getOrNull(0)?.getOrNull(1), Fa.d(n), Theme.accent, Theme.accent) }, 62f) { i -> open = shown[i]; refresh() }, pad = 10f)
        if (ids.size > limit) out += Button("نمایش ${Fa.d(min(40, ids.size - limit))} غزل دیگر", filled = false) { limit += 40; refresh() }
    }
}
