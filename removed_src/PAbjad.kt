package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.conv.NumberSystems
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.ikh.Abjad
import kotlin.math.*

/** abjad: text → kabir / saghir / wasit / akbar, letter breakdown, tafsir, burj by mother's name, name compatibility. */
object AbjadPage : FPage() {
    var tab = 0
    var text = ""; var persian = true
    var name = ""; var mother = ""
    var a1 = ""; var m1 = ""; var a2 = ""; var m2 = ""
    private const val SAMPLE = "بسم الله الرحمن الرحیم"

    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += TabBar(listOf("حساب ابجد", "طالع با نام", "سازگاری نام"), tab) { tab = it; refresh() }
        when (tab) { 0 -> calc(app, out); 1 -> burj(app, out); else -> compat(app, out) }
        out += FW.tradNote("حساب جُمَّل از علوم غریبه است؛ برای آشنایی با سنت، نه پیشگویی.")
        return out
    }

    private fun calc(app: NojumApp, out: ArrayList<Node>) {
        out += FW.card(FField("متن یا نام (فارسی/عربی)", text, FInput.FA, "abjad", app) { text = it; refresh() },
            SelChips(listOf("پ چ ژ گ = ب ج ز ک", "حذف حروف ویژه‌ی فارسی"), if (persian) 0 else 1) { persian = it == 0; refresh() })
        val t = text.ifBlank { SAMPLE }
        val r = Abjad.compute(t, persian)
        out += GlassCard(Custom(150f) { g, w, h ->
            g.radial(w / 2, 62f, 130f, intArrayOf(C.a(Theme.accent, .3f), C.a(Theme.accent, 0f)))
            g.text(g.ellip(if (text.isBlank()) "نمونه: $SAMPLE" else t, w - 20f, 13f, 1), w / 2, 16f, 13f, Theme.TEXT2, 0, 1)
            g.glowText(Fa.d(r.kabir), w / 2, 72f, 54f, Theme.accent, C.a(Theme.accent, .7f), 18f, 0, 2)
            g.text("ابجد کبیر", w / 2, 116f, 13f, Theme.TEXT, 0, 1)
            if (r.kabir > 0) g.text("به حروف ابجدی: ${NumberSystems.toAbjad(r.kabir.toLong())}", w / 2, 140f, 12f, Theme.TEXT3, 0, 0)
        }, pad = 14f, glow = Theme.accent)
        out += FW.tiles(listOf(Triple("ابجد صغیر", Fa.d(r.saghir), Theme.accent2), Triple("ابجد وسیط", Fa.d(r.wasit), FW.VIOLET), Triple("ابجد اکبر", FT.group(r.akbar), FW.BLUE),
            Triple("جمع ترتیبی", Fa.d(r.ordinalSum), Theme.GREEN), Triple("باقی‌مانده بر ۹", Fa.d(r.root9), FW.AMBER), Triple("باقی‌مانده بر ۱۲", Fa.d(r.root12), Theme.RED)), 3, 66f, 18f)
        if (r.letters.isNotEmpty()) out += FW.card(FW.title("تجزیه‌ی حروف", "${Fa.d(r.letters.size)} حرف · کبیر / صغیر / وسیط"), letterGrid(r.letters), gap = 8f)
        val nr = Abjad.nameReading(t)
        val rows = ArrayList<Pair<String, String>>()
        nr.meaning?.let { rows += "معنی نام" to it }
        rows += "عدد ریشه" to Fa.d(r.root9); rows += "طبع حرف نخست" to nr.firstLetterElement.ifEmpty { "—" }
        out += FW.card(listOf(FW.title("خوانش نام"), FW.kv(rows, Theme.accent), Label(nr.number, 13.5f, Theme.TEXT2, 0, 1, 1.75f)))
        val tf = Abjad.tafsir(t)
        if (tf.isNotEmpty()) out += FW.textCard("تفسیر ابجد (به نقل نراقی)", tf.map { "«${it.first}»: ${it.second}" }, true, FW.VIOLET)
        out += FW.card(listOf(FW.title("تعریف‌ها")) + Abjad.definitions.values.map { Label(it, 12f, Theme.TEXT3, 0, 1, 1.6f) }, gap = 6f)
    }

    private fun letterGrid(ls: List<Abjad.LetterValue>): Node {
        val cw = 56f; val chh = 74f
        return object : Node() {
            override fun measure(width: Float): Float { w = width; val cols = max(1, ((width + 6f) / (cw + 6f)).toInt()); h = ((ls.size + cols - 1) / cols) * (chh + 6f) - 6f; return h }
            override fun draw(g: G2) {
                val cols = max(1, ((w + 6f) / (cw + 6f)).toInt())
                for ((i, l) in ls.withIndex()) {
                    val off = (w - (cols * (cw + 6f) - 6f)) / 2; val x = w - off - (i % cols + 1) * (cw + 6f) + 6f; val y = (i / cols) * (chh + 6f)
                    val c = Theme.presets[i % Theme.presets.size].accent
                    g.rrect(x, y, cw, chh, 14f, C.a(c, .10f)); g.strokeRRect(x + .5f, y + .5f, cw - 1, chh - 1, 14f, 1f, C.a(c, .4f))
                    g.text(l.letter.toString(), x + cw / 2, y + 22f, 22f, Theme.TEXT, 0, 2)
                    g.text(Fa.d(l.kabir), x + cw / 2, y + 48f, 14f, c, 0, 2)
                    g.text("${Fa.d(l.saghir)} · ${Fa.d(l.wasit)}", x + cw / 2, y + 64f, 9.5f, Theme.TEXT3, 0, 0)
                }
            }
        }
    }

    private fun burj(app: NojumApp, out: ArrayList<Node>) {
        out += FW.card(FW.title("طالع با نام و نام مادر", "جمع ابجد دو نام، باقی‌مانده بر ۱۲"),
            FField("نام شما", name, FInput.FA, "font", app) { name = it; refresh() },
            FField("نام مادر", mother, FInput.FA, "font", app) { mother = it; refresh() })
        if (name.isBlank() || mother.isBlank()) { out += FW.note("هر دو نام را بنویسید تا طالع سنتی محاسبه شود.", 0); return }
        val b = Abjad.burj(name, mother)
        out += GlassCard(Custom(150f) { g, w, h ->
            val col = listOf(Theme.RED, Theme.GREEN, FW.BLUE, Theme.accent2)[b.sign % 4]
            g.radial(w / 2, 64f, 120f, intArrayOf(C.a(col, .35f), C.a(col, 0f)))
            g.glowText("برج ${b.signName}", w / 2, 50f, 32f, col, C.a(col, .7f), 14f, 0, 2)
            g.text("${b.element} · سیاره‌ی ${b.planet}", w / 2, 94f, 14f, Theme.TEXT, 0, 1)
            g.text("جمع ابجد ${Fa.d(b.total)} · باقی‌مانده ${Fa.d(b.remainder)}", w / 2, 124f, 12f, Theme.TEXT3, 0, 0)
        }, pad = 14f, glow = Theme.accent)
        out += FW.textCard("تفسیر طالع", listOf(b.text), true)
        out += FW.card(FW.kv(listOf("عنصر (بر ۴)" to b.elementByFour, "سیاره (بر ۷)" to b.planetBySeven), Theme.accent), Label(b.number, 13f, Theme.TEXT2, 0, 1, 1.7f), FW.note(b.method, 1))
    }

    private fun compat(app: NojumApp, out: ArrayList<Node>) {
        out += FW.card(FW.title("نفر نخست"), FField("نام", a1, FInput.FA, "font", app) { a1 = it; refresh() }, FField("نام مادر", m1, FInput.FA, "font", app) { m1 = it; refresh() })
        out += FW.card(FW.title("نفر دوم"), FField("نام", a2, FInput.FA, "font", app) { a2 = it; refresh() }, FField("نام مادر", m2, FInput.FA, "font", app) { m2 = it; refresh() })
        if (a1.isBlank() || a2.isBlank()) { out += FW.note("دست‌کم نام دو نفر را بنویسید (نام مادر دقت سنتی را بیشتر می‌کند).", 0); return }
        val c = Abjad.compatibility(a1, m1, a2, m2)
        out += GlassCard(Custom(110f) { g, w, h ->
            g.radial(w / 2, h / 2, 120f, intArrayOf(C.a(Theme.accent2, .3f), C.a(Theme.accent2, 0f)))
            g.glowText(Fa.d(c.rA), w * .72f, 46f, 40f, Theme.accent, C.a(Theme.accent, .6f), 12f, 0, 2)
            g.glowText(Fa.d(c.rB), w * .28f, 46f, 40f, Theme.accent2, C.a(Theme.accent2, .6f), 12f, 0, 2)
            g.text("و", w / 2, 46f, 18f, Theme.TEXT2, 0, 1)
            g.text(g.ellip(a1, w * .4f, 13f, 1), w * .72f, 90f, 13f, Theme.TEXT, 0, 1); g.text(g.ellip(a2, w * .4f, 13f, 1), w * .28f, 90f, 13f, Theme.TEXT, 0, 1)
        }, pad = 12f, glow = Theme.accent2)
        out += FW.textCard("روش نُه‌گانه", listOf(c.nineText, c.nineMethod), true)
        out += FW.textCard("روش پنج‌گانه (باقی‌مانده ${Fa.d(c.mod5)})", listOf(c.mod5Text), true, Theme.accent2)
    }
}
