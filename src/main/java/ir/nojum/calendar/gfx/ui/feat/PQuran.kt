package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.core.Res
import ir.nojum.calendar.gfx.ui.*
import kotlin.math.*

/** Quran text (Tanzil "simple" with full tashkeel, CC-BY) + four Persian translations (Tanzil, non-commercial use). */
object QuranData {
    class Sura(val idx: Int, val ayas: Int, val start: Int, val name: String, val tname: String, val meccan: Boolean, val order: Int)
    val TRANS = listOf("بدون ترجمه" to "", "مکارم شیرازی" to "makarem", "انصاریان" to "ansarian", "فولادوند" to "fooladvand", "الهی قمشه‌ای" to "ghomshei")
    @Volatile private var ar: List<String>? = null
    private val tr = HashMap<String, List<String>>()
    val suras: List<Sura> by lazy {
        Res.text("quran/meta.tsv").lines().filter { it.isNotBlank() }.map { val p = it.split('\t')
            Sura(p[0].toInt(), p[1].toInt(), p[2].toInt(), p[3], p[4], p[6] == "Meccan", p[7].toInt()) }
    }
    val juz: List<Pair<Int, Int>> by lazy { Res.text("quran/juz.tsv").lines().filter { it.isNotBlank() }.map { val p = it.split('\t'); p[1].toInt() to p[2].toInt() } }
    val sajda: Set<Pair<Int, Int>> by lazy { Res.text("quran/sajda.tsv").lines().filter { it.isNotBlank() }.map { val p = it.split('\t'); p[0].toInt() to p[1].toInt() }.toSet() }
    /** Search text (Tanzil simple, used only for diacritic-insensitive search). */
    fun arabic(): List<String> = ar ?: synchronized(this) { ar ?: Res.text("quran/ar.txt").split('\n').also { ar = it } }
    @Volatile private var uth: List<String>? = null
    /** Display text: Tanzil Uthmani (Hafs) v1.1, stored verbatim with its licence block (assets/quran/quran-uthmani.txt). */
    fun uthmani(): List<String> = uth ?: synchronized(this) { uth ?: Res.text("quran/quran-uthmani.txt").split('\n').filter { it.isNotEmpty() && !it.startsWith("#") }.map { it.substringAfter('|').substringAfter('|') }.also { uth = it } }
    const val BISMILLAH = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ"
    /** Display-only split of the Basmala that Tanzil prefixes to āyah 1 (the stored text is not modified). */
    fun display(s: Int, a: Int): String { val t = uthmani()[suras[s - 1].start + a - 1]; return if (a == 1 && s != 1 && t.startsWith("$BISMILLAH ")) t.substring(BISMILLAH.length + 1) else t }
    /** āyah-end marker inside the same run (U+06DD + Arabic-Indic digits). */
    fun withMarker(t: String, a: Int): String = "$t\u00A0\u06DD" + a.toString().map { '\u0660' + (it - '0') }.joinToString("")
    /** review M8: true once the display text is decoded (pages build without blocking the UI thread on the LZMA decode). */
    fun uthLoaded(): Boolean = uth != null
    /** The translation if it is already decoded, else null (never decodes; see [trans]). */
    fun transLoaded(key: String): List<String>? = if (key.isEmpty()) null else synchronized(tr) { tr[key] }
    /** Normalised search skeleton of every āyah (built once, off the UI thread, by the first search). */
    @Volatile private var normAr: List<String>? = null
    fun normArabic(): List<String> = normAr ?: arabic().map { norm(it) }.also { normAr = it }
    init {   // review M7: the decoded translations / search index (several MB) are released when the app is in the background
        MemTrim.register("quran") { level -> if (level >= MemTrim.BACKGROUND || level == MemTrim.RUNNING_CRITICAL) { synchronized(tr) { tr.clear() }; normAr = null } }
    }
    /** Decodes on first use (LZMA, up to tens of ms on a phone): call from a worker, or after [transLoaded] said it is ready. */
    fun trans(key: String): List<String>? = if (key.isEmpty()) null else synchronized(tr) { tr.getOrPut(key) {
        // v12.4 size: every translation (incl. Elahi Ghomshei, Tanzil fa.ghomshei — notice in licenses12/) is one line per āyah in
        // assets/quran/fa_<key>.txt; the Quran is no longer stored a second time in v12db/quran.sqlite.
        try { Res.text("quran/fa_$key.txt").split('\n') } catch (_: Throwable) { List(6236) { "" } } } }
    fun aya(s: Int, a: Int): String = display(s, a)
    fun juzOf(s: Int, a: Int): Int { var j = 1; for ((i, p) in juz.withIndex()) if (s > p.first || (s == p.first && a >= p.second)) j = i + 1; return j }
    /** Removes Arabic diacritics (harakat, tanween, sukun, shadda, small marks) — base skeleton keeps glyph positions. */
    fun strip(s: String): String { val b = StringBuilder(s.length); for (c in s) if (!(c in '\u064B'..'\u065F' || c == '\u0670' || c in '\u06D6'..'\u06ED')) b.append(c); return b.toString() }
    /** Normalised for search: no diacritics, unified alef/ya/kaf. */
    fun norm(s: String) = strip(s).replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ٱ', 'ا').replace('ى', 'ي').replace('ی', 'ي').replace('ک', 'ك').replace('ة', 'ه').replace("ـ", "")
}

/**
 * v9: an ayah is ONE shaped paragraph (G2.textBlock → StaticLayout on Android): no per-line or per-word drawing, diacritics
 * and waqf marks coloured with spans inside the same run, line height 2.1× for stacked Uthmani marks.
 */
class TashkeelLabel(val text: String, val size: Float, val color: Int, val harakat: Int, val font: Int, val lh: Float = 2.1f) : Node() {
    override fun measure(width: Float): Float { w = width; h = Measure.g?.textBlock(text, 0f, 0f, width, size, color, harakat, font, lh, 1, false) ?: (size * lh * 3); return h }
    override fun draw(g: G2) { g.textBlock(text, 0f, 0f, w, size, color, harakat, font, lh, 1, true) }
}

/** v13.1.2 framed Arabic card: double rule (accent, soft) with an 8-point star at each corner; the text sits 20 dp inside. */
class ArabicFrame(val child: Node, val pad: Float = 20f) : Node() {
    override val kids: List<Node> get() = listOf(child)
    override fun measure(width: Float): Float { w = width; child.x = pad; child.y = pad; h = child.measure(width - pad * 2) + pad * 2; return h }
    override fun draw(g: G2) {
        val m = M3.c; val ac = C.ensureContrast(m.primary, Theme.CARD, 3.0)
        g.exact { e -> e.rrect(0f, 0f, w, h, 20f, Theme.CARD); e.strokeRRect(5f, 5f, w - 10f, h - 10f, 16f, 1.6f, C.a(ac, .75f)); e.strokeRRect(10f, 10f, w - 20f, h - 20f, 12f, 1f, C.a(ac, .35f))
            for ((cx, cy) in listOf(10f to 10f, w - 10f to 10f, 10f to h - 10f, w - 10f to h - 10f)) { val p = Path2()
                for (i in 0 until 16) { val a = (i * PI / 8).toFloat(); val r = if (i % 2 == 0) 7f else 3.2f; val px = cx + r * cos(a); val py = cy + r * sin(a); if (i == 0) p.moveTo(px, py) else p.lineTo(px, py) }
                p.close(); e.circle(cx, cy, 8f, Theme.CARD); e.fillPath(p, ac) } }
        g.save(); g.translate(child.x, child.y); child.draw(g); g.restore()
    }
}

object QuranPage : FPage() {
    private var app: NojumApp? by Weak()   // review M6: weak (no Activity leak)
    private var sura = 0            // 0 = index
    private var page = 0
    private var tab = 0             // 0 suras, 1 juz, 2 search, 3 settings
    /** v13.1.2 Settings › «متن عربی و ترجمه»: the Quran page on its settings tab (font, sizes, colours, «رنگی کردن اعراب», preview). */
    fun settingsPage(app: NojumApp): MutableList<Node> { sura = 0; tab = 3; return page(app) }
    private var query = ""
    private const val PER = 15
    private val kv get() = app?.s?.kv
    private var trIdx: Int get() = kv?.int("quran.tr", 1) ?: 1; set(v) { kv?.put("quran.tr", v) }
    private var font: Int get() = kv?.int("quran.font", 10) ?: 10; set(v) { kv?.put("quran.font", v) }
    private var size: Float get() = kv?.float("quran.size", 24f) ?: 24f; set(v) { kv?.put("quran.size", v) }
    private var trSize: Float get() = kv?.float("quran.trSize", 14f) ?: 14f; set(v) { kv?.put("quran.trSize", v) }
    private var harakatOn: Boolean get() = kv?.bool("quran.harakatColor", true) ?: true; set(v) { kv?.put("quran.harakatColor", v) }
    private var harakatHue: Int get() = kv?.int("quran.harakatHue", 0) ?: 0; set(v) { kv?.put("quran.harakatHue", v) }
    private var textHue: Int get() = kv?.int("quran.textHue", 0) ?: 0; set(v) { kv?.put("quran.textHue", v) }
    private var bookmark: String get() = kv?.str("quran.bookmark", "") ?: ""; set(v) { kv?.put("quran.bookmark", v) }
    /** Harakat hues: bright tints on dark cards, deep inks on light cards; each kept at ≥ 3:1 against the card (WCAG non-text/large). */
    private val HCOL_D = listOf(0xFFFF8A65.toInt(), 0xFF4FC3F7.toInt(), 0xFF81C784.toInt(), 0xFFFFD54F.toInt(), 0xFFE57373.toInt(), 0xFFCE93D8.toInt())
    private val HCOL_L = listOf(0xFFD84315.toInt(), 0xFF0277BD.toInt(), 0xFF2E7D32.toInt(), 0xFF8D6E00.toInt(), 0xFFC62828.toInt(), 0xFF7B1FA2.toInt())
    val HCOL: List<Int> get() = (if (Theme.isLight) HCOL_L else HCOL_D).map { C.ensureContrast(it, Theme.CARD, 3.0) }
    private val HNAMES = listOf("نارنجی", "آبی", "سبز", "طلایی", "قرمز", "بنفش")
    /** Body ink, resolved against the CURRENT theme on every read (v9 captured the light ink once → invisible in dark mode). Kept ≥ 7:1 (WCAG AAA). */
    val TCOL: List<Int> get() = (if (Theme.isLight) listOf(Theme.TEXT, 0xFF3E2A10.toInt(), 0xFF0E3B2C.toInt(), 0xFF000000.toInt())
        else listOf(Theme.TEXT, 0xFFFFF3D6.toInt(), 0xFFD7F5E9.toInt(), 0xFFFFFFFF.toInt())).map { C.ensureContrast(it, Theme.CARD, 7.0) }
    private val TNAMES = listOf("پیش‌فرض", "کاغذی", "سبز ملایم", "پررنگ")

    override fun onOpen(app: NojumApp) { this.app = app
        // review M8: every LZMA-stored text this page needs is decoded on a worker (the display text and the chosen translation too)
        Feat.bg("quran") { QuranData.arabic(); QuranData.uthmani(); QuranData.trans(QuranData.TRANS[trIdx.coerceIn(0, QuranData.TRANS.lastIndex)].second); refreshAsync() } }
    /** A note shown while a text is still being decoded off the UI thread; the page rebuilds itself when it is ready. */
    private fun loadingCard(what: String): Node = FW.card(FW.note("$what در حال بارگذاری…"))

    fun openAt(s: Int, a: Int) { sura = s; page = (a - 1) / PER; refresh() }

    override fun content(app: NojumApp): List<Node> {
        this.app = app
        return if (sura == 0) index(app) else reader(app)
    }

    private fun index(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += FW.hero("قرآن کریم", "۱۱۴ سوره · ۶٬۲۳۶ آیه · ۳ ترجمه‌ی فارسی", "book", 0xFF5CF29A.toInt())
        if (bookmark.isNotEmpty()) { val p = bookmark.split(':'); val s = p[0].toInt(); val a = p[1].toInt()
            out += FW.card(ListItem("ادامه‌ی تلاوت", "سوره‌ی ${QuranData.suras[s - 1].name} · آیه‌ی ${Fa.d(a)}", "book", 0xFF5CF29A.toInt(), chevron = true) { openAt(s, a) }) }
        out += SelChips(listOf("سوره‌ها", "جزءها", "جست‌وجو", "تنظیمات"), tab) { tab = it; refresh() }
        when (tab) {
            0 -> out += FW.card(RowList(QuranData.suras.map { RowList.Row4("${Fa.d(it.idx)}. ${it.name}", "${it.tname} · ${if (it.meccan) "مکی" else "مدنی"} · ترتیب نزول ${Fa.d(it.order)}", "${Fa.d(it.ayas)} آیه", if (it.meccan) 0xFFFFB84A.toInt() else 0xFF5CB8FF.toInt()) }, 58f) { openAt(it + 1, 1) })
            1 -> out += FW.card(RowList(QuranData.juz.mapIndexed { i, p -> RowList.Row4("جزء ${Fa.d(i + 1)}", "از سوره‌ی ${QuranData.suras[p.first - 1].name} آیه‌ی ${Fa.d(p.second)}", null, Theme.accent) }, 54f) { val p = QuranData.juz[it]; openAt(p.first, p.second) })
            2 -> {
                out += FField("یک واژه‌ی عربی یا فارسی…", query, FInput.FA, "eye", app) { query = it; refresh() }
                if (query.trim().length >= 2) out += searchResults(query.trim())
            }
            else -> out += settingsCard()
        }
        out += FW.attribution("متن قرآن: Tanzil Quran Text (Uthmani, Version 1.1)، © Tanzil Project، مجوز CC BY 3.0، بدون هیچ تغییر — tanzil.net. ترجمه‌ها: Tanzil.net (استفاده‌ی غیرتجاری)؛ ترجمه‌ی مهدی الهی قمشه‌ای (۱۲۸۰–۱۳۵۲) از tanzil.net/trans/fa.ghomshei. قلم‌ها: Amiri Quran و Scheherazade New (مجوز OFL).")
        return out
    }

    // review M8: the search ran inside content() on every keystroke (LZMA decode of the translation + 2 × 6,236 normalisations on
    // the UI thread). It now runs on a worker, debounced 250 ms; only the newest query's result is shown.
    @Volatile private var hitsKey = ""
    @Volatile private var hits: List<Triple<Int, Int, String>>? = null
    @Volatile private var searchGen = 0
    private fun searchResults(q: String): Node {
        val tk = QuranData.TRANS[trIdx.coerceIn(0, QuranData.TRANS.lastIndex)].second.ifEmpty { "makarem" }; val key = "$tk|$q"
        val done = hits
        if (hitsKey == key && done != null) return resultCard(done)
        val gen = ++searchGen
        Feat.bg("quran-search") {
            Thread.sleep(250); if (gen != searchGen) return@bg
            val r = runSearch(q, tk); if (gen != searchGen) return@bg
            hits = r; hitsKey = key; refreshAsync()
        }
        return FW.card(FW.note("در حال جست‌وجو…"))
    }
    private fun runSearch(q: String, tk: String): List<Triple<Int, Int, String>> {
        val nq = QuranData.norm(q); val ar = QuranData.normArabic(); val tr = QuranData.trans(tk) ?: List(ar.size) { "" }
        val out = ArrayList<Triple<Int, Int, String>>()
        loop@ for (s in QuranData.suras) for (a in 1..s.ayas) { val i = s.start + a - 1
            if (ar[i].contains(nq) || tr.getOrElse(i) { "" }.contains(q)) { out += Triple(s.idx, a, tr.getOrElse(i) { "" }); if (out.size >= 80) break@loop } }
        return out
    }
    private fun resultCard(hits: List<Triple<Int, Int, String>>): Node {
        if (hits.isEmpty()) return FW.card(FW.note("نتیجه‌ای پیدا نشد."))
        return FW.card(listOf(FW.title("${Fa.d(hits.size)}${if (hits.size >= 80) "+" else ""} نتیجه"), RowList(hits.map { RowList.Row4("${QuranData.suras[it.first - 1].name} · ${Fa.d(it.second)}", it.third, null, 0xFF5CF29A.toInt()) }, 58f) { openAt(hits[it].first, hits[it].second) }))
    }

    private fun settingsCard(): Node = FW.card(
        FW.title("متن عربی و ترجمه", "برای قرآن؛ پیش‌نمایش پایین همین کارت"),
        FW.title("ترجمه"), SelChips(QuranData.TRANS.map { it.first }, trIdx) { trIdx = it; refresh() },
        FW.title("قلم عربی"), SelChips(listOf("امیری قرآن", "شهرزاد", "وزیرمتن"), when (font) { 10 -> 0; 11 -> 1; else -> 2 }) { font = 10 + it; refresh() },
        FW.title("اندازه‌ی متن عربی"), Slider(size, 16f, 44f, 1f, format = { Fa.d(it.toInt()) }) { size = it; Ui.frame() },
        FW.title("اندازه‌ی ترجمه"), Slider(trSize, 11f, 24f, 1f, format = { Fa.d(it.toInt()) }) { trSize = it; Ui.frame() },
        ListItem("رنگی کردن اعراب", "حرکات، تنوین، تشدید و سکون با رنگ جداگانه", "palette", trailing = Switch(harakatOn) { harakatOn = it; refresh() }),
        FW.title("رنگ اعراب"), SelChips(HNAMES, harakatHue, HCOL[harakatHue]) { harakatHue = it; refresh() },
        FW.title("رنگ متن"), SelChips(TNAMES, textHue) { textHue = it; refresh() },
        FW.title("پیش‌نمایش"), if (QuranData.uthLoaded()) ArabicFrame(TashkeelLabel(QuranData.withMarker(QuranData.aya(1, 1), 1), size, TCOL[textHue], if (harakatOn) HCOL[harakatHue] else TCOL[textHue], font)) else FW.note("متن قرآن در حال بارگذاری…"))

    private fun reader(app: NojumApp): List<Node> {
        if (!QuranData.uthLoaded()) { Feat.bg("quran-text") { QuranData.uthmani(); refreshAsync() }; return listOf(loadingCard("متن قرآن")) }
        val s = QuranData.suras[sura - 1]; val pages = (s.ayas + PER - 1) / PER; page = page.coerceIn(0, pages - 1)
        val out = ArrayList<Node>()
        out += FW.stepper("سوره‌ی ${s.name}", "${s.tname} · ${Fa.d(s.ayas)} آیه · بخش ${Fa.d(page + 1)} از ${Fa.d(pages)}", { if (page > 0) page-- else if (sura < 114) { sura++; page = 0 }; refresh() }, { if (page < pages - 1) page++ else if (sura > 1) { sura--; page = 0 }; refresh() })
        out += FW.pills(listOf("فهرست" to { sura = 0; refresh() }, "بخش قبل" to { if (page > 0) { page--; refresh() } }, "بخش بعد" to { if (page < pages - 1) { page++; refresh() } }))
        val tc = TCOL[textHue]; val hc = if (harakatOn) HCOL[harakatHue] else tc
        val tk = QuranData.TRANS[trIdx.coerceIn(0, QuranData.TRANS.lastIndex)].second; val tr = QuranData.transLoaded(tk)
        if (tk.isNotEmpty() && tr == null) { Feat.bg("quran-tr") { QuranData.trans(tk); refreshAsync() }; out += loadingCard("ترجمه") }
        if (page == 0 && sura != 1 && sura != 9) out += ArabicFrame(TashkeelLabel(QuranData.BISMILLAH, size, tc, hc, font))   // v13.1.2 framed
        val from = page * PER + 1; val to = minOf(s.ayas, from + PER - 1)
        for (a in from..to) {
            val i = s.start + a - 1
            val items = ArrayList<Node>()
            val sj = QuranData.sajda.contains(sura to a)
            items += Custom(36f, onTap = { bookmark = "$sura:$a"; app.toast("نشانه گذاشته شد: ${s.name} ${Fa.d(a)}"); refresh() }) { g, w, h ->
                val mark = bookmark == "$sura:$a"
                g.circle(w - 16f, h / 2, 15f, C.a(Theme.accent, .12f)); g.strokeCircle(w - 16f, h / 2, 15f, 1.2f, Theme.accent)
                g.text(Fa.d(a), w - 16f, h / 2, 12.5f, Theme.TEXT, 0, 1)
                val info = "جزء ${Fa.d(QuranData.juzOf(sura, a))}" + (if (sj) "، سجده‌ی ${if (sura in setOf(32, 41, 53, 96)) "واجب" else "مستحب"}" else "")
                g.rrect(w - 48f - g.textWidth(info, 11.5f, 0) - 20f, h / 2 - 12f, g.textWidth(info, 11.5f, 0) + 20f, 24f, 12f, Theme.CHIP)
                g.text(info, w - 58f, h / 2, 11.5f, if (sj) Theme.RED else Theme.TEXT2, 1, 0)
                Icons.draw(g, if (mark) "bookmarkOn" else "star", 18f, h / 2, 20f, if (mark) 0xFFE0A21B.toInt() else Theme.TEXT3, 1.8f)
            }
            items += TashkeelLabel(QuranData.withMarker(QuranData.display(sura, a), a), size, tc, hc, font)
            if (tr != null) { items += Spacer(6f); items += Divider(); items += Spacer(4f); items += Label(tr[i], trSize, Theme.TEXT2, 0, 1, 1.8f) }
            out += FW.card(items, gap = 8f)
        }
        out += FW.pills(listOf("بخش قبل" to { if (page > 0) { page--; refresh() } }, "بخش بعد" to { if (page < pages - 1) { page++; refresh() } else if (sura < 114) { sura++; page = 0; refresh() } }, "فهرست" to { sura = 0; refresh() }))
        return out
    }
}
