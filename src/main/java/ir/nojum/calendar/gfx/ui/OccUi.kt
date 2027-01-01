package ir.nojum.calendar.gfx.ui

import ir.nojum.calendar.gfx.data.Occasion
import ir.nojum.calendar.gfx.data.Terms

/**
 * 13.2.3 occasion PRESENTATION (owner report on the day details of 11 Dey 1405). Nothing here changes the datasets: entries of the
 * main calendar and of the supplementary dataset that describe the same event on the same day are merged for display only, and each
 * entry's title / source / description text is split into its parts.
 *
 *  - [merge]: one [Entry] per event. Titles are normalised (Arabic/Persian letter variants, hamza, diacritics, ZWNJ, punctuation,
 *    parentheses, a few synonyms; a «؛ role» descriptor left out) and two entries of one day are the same event when their word sets
 *    are equal, or when every word (≥ 2) of one title appears in the other, and their years (when both have one) agree. The merged entry keeps every
 *    source and description of its members.
 *  - [split]: «آغاز گاهنبار میدیوزرم (به ضبط بیرونی، ۱۱ تا ۱۵ دی) — روایت دیگر» → title «آغاز گاهنبار میدیوزرم», note «به ضبط بیرونی،
 *    ۱۱ تا ۱۵ دی», alternative = true.
 *  - [sources]: a source field «… · … https://archive.org/…» → cards (text + address); addresses never stay in the text.
 */
object OccUi {
    /** A source card: [text] = the work (title / author), [detail] = the rest of the citation (page, publisher), [url] opens it. */
    class Source(val text: String, val url: String?, val detail: String = "")
    class Entry(val title: String, val note: String, val holiday: Boolean, val members: List<Occasion>) {
        val first get() = members.first()
        val alternative get() = members.any { split(it.title).third }
        val year get() = members.firstOrNull { it.year != 0 }?.let { it.year to it.cal } ?: (0 to -1)
        val category get() = members.firstOrNull { it.cat.isNotEmpty() }?.cat?.let { topCat(it) } ?: ""
    }

    // ------------------------------------------------------------------ normalisation / matching
    private val STOP = setOf("و", "در", "از", "به", "با", "را", "که", "این", "آن", "ال", "بن", "ابن", "روز", "جشن")
    private val SYN = mapOf("جدید" to "نو", "نوین" to "نو", "وفات" to "درگذشت", "رحلت" to "درگذشت", "میلاد" to "ولادت", "زادروز" to "ولادت", "تولد" to "ولادت")
    fun norm(s: String): String {
        val sb = StringBuilder(s.length)
        for (c0 in s) { val c = when (c0) { 'ي', 'ى' -> 'ی'; 'ك' -> 'ک'; 'ة' -> 'ه'; 'أ', 'إ', 'آ', 'ٱ' -> 'ا'; 'ؤ' -> 'و'; 'ئ' -> 'ی'; '\u200C', '\u00A0', '_', '-', '–', '—' -> ' '; else -> c0 }
            if (c in '\u064B'..'\u065F' || c == '\u0670' || c == 'ء' || c == 'ـ') continue
            sb.append(if (c.isLetterOrDigit() || c == ' ') c else ' ') }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }
    /** Words of the title's name part: the trailing parenthesis, «— روایت دیگر» and a «؛ role» descriptor («؛ فقیه») left out. */
    fun tokens(title: String): Set<String> = norm(split(title).first.substringBefore('؛')).split(' ').map { w -> SYN[w] ?: w.removePrefix("ال").ifEmpty { w } }
        .filter { it.length > 1 && it !in STOP }.toSet()
    fun same(a: Occasion, b: Occasion): Boolean {
        if (a.year != 0 && b.year != 0 && a.cal == b.cal && a.year != b.year) return false
        val ta = tokens(a.title); val tb = tokens(b.title); if (ta.isEmpty() || tb.isEmpty()) return false
        if (ta == tb) return true
        // one title's words all appear in the other's («آغاز جنگ تحمیلی» ⊂ «آغاز رسمی جنگ تحمیلی عراق…»); two different names that share
        // the rest of the wording («افتتاح ایستگاه متروی آزادگان / جوادیه تهران») are NOT the same event
        val (sm, lg) = if (ta.size <= tb.size) ta to tb else tb to ta
        return sm.size >= 2 && lg.containsAll(sm)
    }
    /** Occasions of one day → merged display entries, in the given order (the first member names the entry). */
    fun merge(list: List<Occasion>): List<Entry> {
        val groups = ArrayList<MutableList<Occasion>>()
        for (o in list) { val g = groups.firstOrNull { gr -> gr.any { same(it, o) } }; if (g != null) g += o else groups += mutableListOf(o) }
        return groups.map { g ->
            // the main-calendar entry (kind 0..3) names the merged row; a title without «روایت دیگر» is preferred
            val lead = g.sortedWith(compareBy({ if (it.kind in 0..3) 0 else 1 }, { if (split(it.title).third) 1 else 0 }, { -tokens(it.title).size })).first()
            val (t, n, _) = split(lead.title)
            Entry(t, n, g.any { it.holiday }, listOf(lead) + g.filter { it !== lead }) }
    }

    // ------------------------------------------------------------------ text parts
    private val ALT = Regex("\\s*[—–-]\\s*روایت دیگر\\s*$")
    /** (short title, note from a trailing parenthesis, «روایت دیگر»). */
    fun split(title0: String): Triple<String, String, Boolean> {
        var t = Terms.plain(title0).trim(); val alt = ALT.containsMatchIn(t); t = ALT.replace(t, "").trim()
        var note = ""
        if (t.endsWith(")")) { var d = 0; var i = t.length - 1
            while (i >= 0) { if (t[i] == ')') d++ else if (t[i] == '(') { d--; if (d == 0) break }; i-- }
            if (i > 0) { val inner = t.substring(i + 1, t.length - 1).trim(); val head = t.substring(0, i).trim()
                // a short gloss that is part of the name («(کاشف الغطاء)», «(ع)») stays in the title
                if (inner.length > 12 || inner.any { it.isDigit() || it in '\u06F0'..'\u06F9' }) { note = inner; t = head } } }
        return Triple(UiText.clean(t), UiText.clean(note), alt)
    }
    fun topCat(c: String) = c.substringBefore('›').substringBefore('>').trim()
    /** Source field → cards: entries are separated by « · » (a «؛» or «—» separates the parts of ONE citation: title؛ author؛ publisher,
     *  or work — page — address); each entry's addresses are taken out of its text. */
    fun sources(o: Occasion): List<Source> {
        val out = ArrayList<Source>()
        for (p in o.src.split(" · ", " • ").map { it.trim() }.filter { it.isNotEmpty() }) {
            val (txt, urls) = UiText.splitUrls(p)
            val parts = txt.removePrefix("منبع:").split("؛", " — ", " – ").map { UiText.clean(it.trim()) }.filter { it.isNotEmpty() }
            val head = parts.firstOrNull() ?: ""; val rest = parts.drop(1).joinToString(UiText.SEP)
            val u = urls.firstOrNull()?.let { if (it.startsWith("http")) it else "https://$it" }
            if (head.isNotEmpty() || u != null) out += Source(head.ifEmpty { hostName(u!!) }, u, rest)
            for (x in urls.drop(1)) out += Source(hostName(x), if (x.startsWith("http")) x else "https://$x")
        }
        // addresses inside the description become cards too
        for (u in UiText.splitUrls(o.dsc).second) if (out.none { it.url?.contains(u.removePrefix("https://").removePrefix("http://")) == true }) out += Source(hostName(u), if (u.startsWith("http")) u else "https://$u")
        return out
    }
    /** A readable site name for an address (never shown as a raw address). */
    fun hostName(u: String): String { val h = u.removePrefix("https://").removePrefix("http://").removePrefix("www.").substringBefore('/').lowercase()
        return when { "archive.org" in h -> "نسخه‌ی دیجیتال در آرشیو اینترنت"; "iranica" in h -> "دانشنامه‌ی ایرانیکا"; "eshia" in h -> "کتابخانه‌ی مدرسه‌ی فقاهت"
            "wikipedia" in h -> "ویکی‌پدیا"; "wikisource" in h -> "ویکی‌نبشته"; "noormags" in h || "noorlib" in h -> "کتابخانه‌ی نور"; else -> "منبع برخط" } }
    fun body(o: Occasion): String = UiText.clean(UiText.splitUrls(o.dsc).first)

    // ------------------------------------------------------------------ meta line / icon
    private val CAL = listOf("ش", "ق", "م", "")
    fun meta(e: Entry): String {
        val f = e.first; val parts = ArrayList<String>()
        parts += when { e.holiday -> "تعطیل رسمی"; f.kind == 4 -> e.category.ifEmpty { "تکمیلی" }; else -> Tri.kindName[f.kind.coerceIn(0, 4)] }
        val (y, c) = e.year; if (y != 0) parts += "${Fa.d(y)} ${CAL[c.coerceIn(0, 3)]}".trim()
        if (e.note.isNotEmpty() && e.note.length <= 28) parts += e.note
        return parts.joinToString(UiText.SEP)
    }
    fun icon(e: Entry): String { val c = e.category
        return when { e.holiday -> "celebration"; e.first.kind == 3 -> "planet"; "شخصیت" in c || "درگذشت" in e.title || "ولادت" in e.title -> "user"
            "جشن" in c || "ایران باستان" in c -> "spark"; "تاریخ" in c -> "history"; "جهان" in c || e.first.kind == 2 -> "globe"; "اعمال" in c || "دعا" in c || "زیارت" in c -> "book"
            e.first.kind == 1 -> "moon"; else -> "event" } }
    fun color(e: Entry): Int = if (e.holiday) Holi.holiday() else M3.c.primary

    // ------------------------------------------------------------------ list + detail
    /** Which category groups are expanded (kept while the app runs). */
    val expanded = HashSet<String>()
    fun row(app: NojumApp, e: Entry): Node = ListItem(e.title, meta(e), icon(e), color(e), chevron = true) { detail(app, e) }.also { it.maxTitleLines = 2; it.maxSubLines = 1 }
    /** The day's occasions: official ones first (ungrouped), then the supplementary ones grouped by category, each group showing three
     *  rows and a «نمایش همه (n)» row; month-long devotions as one row (as before). */
    fun dayList(app: NojumApp, official: List<Occasion>, extra: List<Occasion>, pageId: String): List<Node> {
        val out = ArrayList<Node>()
        val single = extra.filter { !ExtraOccList.isMonthLong(it) }; val grp = extra.filter { ExtraOccList.isMonthLong(it) }
        val all = merge(official.sortedBy { ExtraOccList.rank(it) } + single)
        val main = all.filter { it.first.kind in 0..3 }; val sup = all.filter { it.first.kind !in 0..3 }
        for (e in main) out += row(app, e)
        if (sup.isNotEmpty()) {
            for ((cat, items) in sup.groupBy { it.category.ifEmpty { "سایر" } }) {
                val key = "$pageId|$cat"; val open = key in expanded || items.size <= 4
                out += SectionTitle(cat, "${Fa.d(items.size)} مورد")
                for (e in if (open) items else items.take(3)) out += row(app, e)
                if (!open) out += ListItem("نمایش همه (${Fa.d(items.size)})", null, "expand", chevron = false) { expanded += key; app.rebuildFeature() }
            }
        }
        if (grp.isNotEmpty()) { val t = ExtraOccList.groupTitle(grp)
            out += ListItem("$t (${Fa.d(grp.size)})", "دعاها، ذکرها، نمازها و روزه‌های همه‌ی ماه", "book", M3.c.primary, chevron = true) { ExtraOccList.openGroup(app, t, grp) } }
        return out
    }
    fun detail(app: NojumApp, e: Entry) {
        val sub = listOfNotNull(e.note.ifEmpty { null }).joinToString(UiText.SEP)
        app.openPage("xocc${e.title.hashCode()}${e.members.size}", e.title, sub) { a ->
            val body = ArrayList<Node>()
            val chips = ArrayList<Pair<String, Int>>()
            chips += (if (e.holiday) "تعطیل رسمی" else if (e.first.kind == 4) "تکمیلی" else Tri.kindName[e.first.kind.coerceIn(0, 4)]) to color(e)
            e.category.takeIf { it.isNotEmpty() }?.let { chips += it to M3.c.primary }
            val cal = e.members.firstOrNull { it.cal in 0..2 }?.cal ?: e.first.kind.takeIf { it in 0..2 }
            cal?.let { chips += listOf("شمسی", "قمری", "میلادی")[it] to M3.c.primary }
            e.year.first.takeIf { it != 0 }?.let { chips += "سال ${Fa.d(it)} ${CAL[e.year.second.coerceIn(0, 3)]}".trim() to M3.c.primary }
            body += Chips(chips)
            val mainText = e.members.filter { !split(it.title).third }.map { body(it) }.filter { it.isNotEmpty() }.distinct()
            val altText = e.members.filter { split(it.title).third }.map { body(it) }.filter { it.isNotEmpty() }.distinct()
            if (mainText.isEmpty() && altText.isEmpty()) body += GlassCard(Label("متنی برای این مورد در داده‌ها ثبت نشده است.", M3.T.BODY_M, M3.c.onSurfaceVariant, 0, 1, M3.T.LH_BODY), pad = 16f)
            for (t in mainText) body += GlassCard(Label(t, M3.T.BODY_L, M3.c.onSurface, 0, 1, M3.T.LH_BODY + .1f), pad = 16f)
            if (altText.isNotEmpty()) { body += SectionTitle("روایت دیگر", null)
                for (t in altText) body += GlassCard(Label(t, M3.T.BODY_L, M3.c.onSurface, 0, 1, M3.T.LH_BODY + .1f), pad = 16f) }
            val src = e.members.flatMap { sources(it) }.distinctBy { it.text + "|" + (it.url ?: "") }
            body += SectionTitle("منابع", if (src.isEmpty()) "منبعی ثبت نشده است" else "${Fa.d(src.size)} مورد")
            if (src.isNotEmpty()) body += ListCard(src.map { s -> ListItem(s.text, listOfNotNull(s.detail.ifEmpty { null }, s.url?.let { hostName(it) }).joinToString(UiText.SEP).ifEmpty { null }, "book", chevron = s.url != null,
                onTap = s.url?.let { u -> { if (!a.host.action("url", u)) a.toast("باز کردن پیوند در این محیط ممکن نیست") } }) as Node })
            body }
    }
}
