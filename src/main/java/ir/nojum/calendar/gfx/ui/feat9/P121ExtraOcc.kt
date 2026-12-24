package ir.nojum.calendar.gfx.ui.feat9

import ir.nojum.calendar.core.Res
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.feat.*

/**
 * v12.1 item 9 — supplementary occasions dataset: 25,018 rows → 22,306 entries after merging
 * exact duplicates (same date, event, description, source); every categorisation of an entry is kept (exact path
 * calendar_type › aam › khas › akhas). Flags in docs/occ_extra_flags.tsv.
 * Date rules of the source: month 0 + day 1..7 = weekly a'mal (1 = Saturday … 7 = Friday, inferred), day 0 = the whole month.
 */
object ExtraOccData {
    class E(val id: Int, val ty: Int, val year: Int, val month: Int, val day: Int, val tekrar: Int, val tartib: Int, val paths: List<String>, val event: String, val dsc: String, val manba: String, val flag: String) {
        val top get() = paths.map { it.substringBefore('>') }.distinct()
    }
    @Volatile private var all: List<E>? = null
    @Volatile var tree: Map<String, Int> = emptyMap()
    fun load(): List<E> = all ?: synchronized(this) { all ?: run {
        val l = ArrayList<E>(23000)
        // v13.2 size: the APK ships the same rows NJLZ-packed as «occ_extra.tsv.lz» (opened as occ_extra.tsv through Res, byte-identical
        // to the gunzipped repo file — test/size/njlz_gate.sh); the JVM tests and older layouts read the repo's .gz.
        val src = try { Res.open("v121/occ_extra.tsv") } catch (_: java.io.FileNotFoundException) { java.util.zip.GZIPInputStream(Res.open("v121/occ_extra.tsv.gz")) }
        src.bufferedReader(Charsets.UTF_8).forEachLine { s -> if (s.startsWith("#")) return@forEachLine
            val p = s.split('\t'); if (p.size < 12) return@forEachLine
            // v12.4 (review L9/N10): a malformed row is skipped instead of aborting the whole load
            val i0 = p[0].toIntOrNull() ?: return@forEachLine; val i1 = p[1].toIntOrNull() ?: return@forEachLine; val i2 = p[2].toIntOrNull() ?: return@forEachLine
            val i3 = p[3].toIntOrNull() ?: return@forEachLine; val i4 = p[4].toIntOrNull() ?: return@forEachLine
            l += E(i0, i1, i2, i3, i4, p[5].toIntOrNull() ?: 1, p[6].toIntOrNull() ?: -1, p[7].split('¦'), p[8].replace("\\n", "\n"), p[9].replace("\\n", "\n"), p[10], p[11]) }
        // v13.1.2: researched «تکمیلی» rows (assets/v121/occ_research.tsv, tools/occ/research/build_research.py), same 12 columns, ids 900001+
        try { Res.text("v121/occ_research.tsv").lineSequence().filter { it.isNotBlank() && !it.startsWith("#") }.forEach { s -> val p = s.split('\t'); if (p.size < 12) return@forEach
            val i0 = p[0].toIntOrNull() ?: return@forEach; val i1 = p[1].toIntOrNull() ?: return@forEach; val i3 = p[3].toIntOrNull() ?: return@forEach; val i4 = p[4].toIntOrNull() ?: return@forEach
            l += E(i0, i1, 0, i3, i4, 1, -1, p[7].split('¦'), p[8], p[9], p[10], p[11]) } } catch (_: Throwable) { }
        val t = HashMap<String, Int>()
        for (e in l) { val seen = HashSet<String>(); for (pa in e.paths) { val parts = pa.split('>'); for (i in 1..parts.size) seen += parts.take(i).joinToString(">") }; for (s in seen) t[s] = (t[s] ?: 0) + 1 }
        tree = t; l.also { all = it } } }
    /** v13.1.2: dynasties/caliphate rows of the researched set — their own switch («occextra.dyn»), off unless the user turns it on. */
    const val DYN = "دودمان‌ها و خلافت (تکمیلی)"
    fun dynOn(kv: KV = V121.s()) = kv.bool("occextra.dyn", false)
    /** Disabled category prefixes (exact paths). */
    fun off(): Set<String> = V121.s().str("occextra.off", "کازرون").split('\n').filter { it.isNotEmpty() && it != DYN }.toSet().let { if (dynOn()) it else it + DYN }
    fun setOff(p: String, disabled: Boolean) { if (p == DYN) { V121.s().put("occextra.dyn", !disabled); return }
        val s = off().toMutableSet(); s -= DYN; if (disabled) s += p else s -= p; V121.s().put("occextra.off", s.joinToString("\n")) }
    fun visible(e: E, off: Set<String>): Boolean = e.paths.any { pa -> off.none { o -> pa == o || pa.startsWith("$o>") } }
    /** Entries that fall on civil day [jdn]. */
    fun on(jdn: Int, list: List<E> = load()): List<E> {
        val j = FT.jalali(jdn); val h = HijriCache.of(jdn); val g = ir.nojum.calendar.cal.CalMath.jdnToGregorian(jdn); val wd = j.weekday + 1
        return list.filter { e -> when (e.ty) {
            0 -> (e.month == j.month && (e.day == j.day || e.day == 0)) || (e.month == 0 && e.day == wd)
            1 -> (e.month == h.month && (e.day == h.day || e.day == 0)) || (e.month == 0 && e.day == wd)
            else -> (e.month == g[1] && (e.day == g[2] || e.day == 0)) || (e.month == 0 && e.day == wd) } }
    }
    fun yearsAgo(e: E, jdn: Int): String { if (e.year == 0) return ""
        val now = when (e.ty) { 0 -> FT.jalali(jdn).year; 1 -> HijriCache.of(jdn).year; else -> ir.nojum.calendar.cal.CalMath.jdnToGregorian(jdn)[0] }
        val cal = when (e.ty) { 0 -> "ش"; 1 -> "ق"; else -> "م" }
        return "سال ${Fa.d(e.year)} $cal · ${Fa.d(now - e.year)} سال پیش" }
}

object ExtraOcc121 : P121() {
    private var dayOff = 0; private var path = ""; private var q = ""; private var tab = 0
    private val data = Async<Boolean>()
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += FW.hero("مناسبت‌های تکمیلی", "بیش از ۲۲ هزار مناسبت با شرح و منبع", "calendar", 0xFF2FBF71.toInt())
        data.load("x", root = { root }) { ExtraOccData.load(); true }
        if (data.data == null) { out += FW.note(if (data.error != null) "بارگذاری نشد." else "در حال بارگذاری ۲۲ هزار مناسبت…", 1); return out }
        out += SelChips(listOf("این روز", "روزی در تاریخ", "اعمال", "دسته‌ها", "جست‌وجو"), tab) { tab = it; refresh() }
        val jdn = FT.todayJdn() + dayOff; val off = ExtraOccData.off()
        if (tab != 3 && tab != 4) out += FW.stepper(FT.jLong(jdn), "${FT.hLong(HijriCache.of(jdn))} · ${FT.gLong(jdn)}", { dayOff--; refresh() }, { dayOff++; refresh() })
        when (tab) {
            0, 1, 2 -> {
                val day = ExtraOccData.on(jdn).filter { ExtraOccData.visible(it, off) }
                val list = when (tab) { 0 -> day.filter { it.year == 0 && !it.top.contains("اعمال") }; 1 -> day.filter { it.year != 0 && !it.top.contains("اعمال") }.sortedBy { it.year }
                    else -> day.filter { it.top.contains("اعمال") }.sortedWith(compareBy({ if (it.month == 0) 1 else 0 }, { if (it.tartib < 0) 999 else it.tartib })) }
                out += FW.note("${Fa.d(list.size)} مورد${if (off.isNotEmpty()) " · ${Fa.d(off.size)} دسته خاموش (برگه‌ی «دسته‌ها»)" else ""}", 1)
                for (e in list.take(150)) out += entryCard(e, jdn)
                if (list.size > 150) out += FW.note("${Fa.d(list.size - 150)} مورد دیگر؛ با خاموش کردن دسته‌ها فهرست را کوتاه کنید.", 1)
            }
            3 -> {
                val prefix = path; val depth = if (prefix.isEmpty()) 0 else prefix.count { it == '>' } + 1
                val names = listOf("نوع تقویم (calendar_type)", "عام (aam)", "خاص (khas)", "اخص (akhas)")
                out += FW.card(FW.title(if (prefix.isEmpty()) "همه‌ی دسته‌ها" else prefix.replace(">", " › "), "سطح ${Fa.d(depth + 1)}: ${names.getOrElse(depth) { "" }}"),
                    if (prefix.isNotEmpty()) Button("بازگشت به سطح بالاتر", "back", false) { path = if (prefix.contains('>')) prefix.substringBeforeLast('>') else ""; refresh() } else Spacer(0f))
                val kids = ExtraOccData.tree.entries.filter { (k, _) -> if (prefix.isEmpty()) !k.contains('>') else k.startsWith("$prefix>") && k.count { it == '>' } == depth }.sortedByDescending { it.value }
                for ((k, n) in kids) { val nm = k.substringAfterLast('>'); val disabled = off.any { k == it || k.startsWith("$it>") }
                    out += GlassCard(ListItem(nm, "${Fa.d(n)} مناسبت${if (depth < 3) " · لمس برای زیردسته‌ها" else ""}", "calendar", if (disabled) Theme.TEXT3 else 0xFF2FBF71.toInt(),
                        trailing = Switch(!disabled) { ExtraOccData.setOff(k, !it); refresh() }) { if (depth < 3) { path = k; refresh() } }, pad = 6f) }
            }
            else -> {
                out += FW.field("جست‌وجو در رویداد و شرح", q.ifEmpty { "مثلاً سعدی، تأسیس، قرارداد" }, "book") { FInput.edit(app, "جست‌وجو", q, FInput.FA) { q = it; refresh() } }
                if (q.trim().length >= 2) { val qq = q.trim(); val r = ExtraOccData.load().filter { (it.event.contains(qq) || it.dsc.contains(qq)) && ExtraOccData.visible(it, off) }
                    out += FW.note("${Fa.d(r.size)} نتیجه${if (r.size > 100) "؛ ۱۰۰ مورد نخست" else ""}", 1)
                    for (e in r.take(100)) out += entryCard(e, -1) }
            }
        }
        out += FW.attribution("داده: مجموعه‌ی مناسبت‌های تکمیلی؛ منبع هر مورد زیر آن آمده. موارد بدون ماه/روز معتبر و ردیف‌های دارای نویسه‌ی کنترلی در docs/occ_extra_flags.tsv علامت خورده‌اند.")
        return out
    }
    private fun entryCard(e: ExtraOccData.E, jdn: Int): Node {
        val cal = when (e.ty) { 0 -> "شمسی"; 1 -> "قمری"; else -> "میلادی" }
        val date = if (e.month == 0) "هر هفته، ${listOf("شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه")[(e.day - 1).coerceIn(0, 6)]}" else if (e.day == 0) "سراسر ماه ${Fa.d(e.month)} $cal" else "${Fa.d(e.day)}/${Fa.d(e.month)} $cal"
        val head = listOf(date, if (jdn >= 0) ExtraOccData.yearsAgo(e, jdn) else if (e.year != 0) "سال ${Fa.d(e.year)}" else "").filter { it.isNotEmpty() }.joinToString(" · ")
        val body = ArrayList<Node>()
        body += FW.title(e.event, head)
        if (e.dsc.isNotEmpty()) body += FW.fold("occx${e.id}", "شرح", e.dsc.take(60).replace('\n', ' ') + if (e.dsc.length > 60) "…" else "", "book", false, { refresh() }, { listOf(FW.note(e.dsc, 1, Theme.TEXT2, 12.5f)) })
        body += FW.note("دسته: " + e.paths.joinToString(" | ") { it.split('>').filter { s -> s != "فاقد نمایه" }.joinToString(" › ") } + (if (e.manba.isNotEmpty()) "\nمنبع: ${e.manba}" else "\nمنبع: ذکر نشده") + (if (e.flag.isNotEmpty()) "\n⚑ نیاز به بازبینی متن (${e.flag})" else ""), 1, Theme.TEXT3, 10.5f)
        if (e.top.contains("اعمال")) body += V121.tag(V121.Kind.REFERENCE, "اعمال و ادعیه‌ی منقول (متن دینی، نه محاسبه)", e.manba.ifEmpty { "منبع ذکر نشده" })
        return FW.card(body, gap = 6f)
    }
}

/**
 * v12.3 (#135): extra occasions merged into the main calendar. Indexed once off the UI thread by (calendar, month, day);
 * the user's per-category filter (top-level category, Settings › «مناسبت‌های تکمیلی در تقویم») is applied per day.
 * Local (Kazerun) and weekly a'mal categories are off by default because they would fill every day; all can be turned on.
 */
object ExtraOccMain {
    val DEF_OFF = listOf("کازرون", "کازرون-شخصیت‌ها", "اعمال", "فاقد نمایه", "مردم نهاد")
    private fun kv(): KV = Settings.last?.kv ?: V121.s()
    fun enabled() = kv().bool("occextra.main", true)
    fun off(): Set<String> = kv().str("occextra.main.off", DEF_OFF.joinToString("\n")).split('\n').filter { it.isNotEmpty() && it != ExtraOccData.DYN }.toSet().let { if (ExtraOccData.dynOn(kv())) it else it + ExtraOccData.DYN }
    fun setOff(c: String, disabled: Boolean) { if (c == ExtraOccData.DYN) { kv().put("occextra.dyn", !disabled); clear(); return }
        val s = off().toMutableSet(); s -= ExtraOccData.DYN; if (disabled) s += c else s -= c; kv().put("occextra.main.off", s.joinToString("\n")); clear() }
    fun setEnabled(on: Boolean) { kv().put("occextra.main", on); clear() }
    @Volatile private var idx: HashMap<Int, List<ExtraOccData.E>>? = null
    @Volatile private var loading = false
    private val cache = HashMap<Int, List<ir.nojum.calendar.gfx.data.Occasion>>()
    fun clear() { synchronized(cache) { cache.clear() }; Ui.frame(); Ui.poke?.invoke() }
    private fun key(ty: Int, m: Int, d: Int) = ty * 10000 + m * 100 + d
    fun cats(): List<Pair<String, Int>> = ExtraOccData.tree.entries.filter { !it.key.contains('>') }.sortedByDescending { it.value }.map { it.key to it.value }
    private fun ensure(): HashMap<Int, List<ExtraOccData.E>>? {
        idx?.let { return it }
        if (!loading) { loading = true; Feat.bg("occextramain") { try { val m = HashMap<Int, ArrayList<ExtraOccData.E>>()
            for (e in ExtraOccData.load()) m.getOrPut(key(e.ty, e.month, e.day)) { ArrayList() } += e
            @Suppress("UNCHECKED_CAST") run { idx = m as HashMap<Int, List<ExtraOccData.E>> }; clear() } finally { loading = false } } }   // review N10: a failed load is retried
        return null
    }
    private fun pretty(p: String) = p.split('>').filter { it != "فاقد نمایه" }.joinToString(" › ")
    /** v13.1.4: semantic keys of the day's official occasions — a supplementary row that repeats one of them is not shown again
     *  (every reader of ExtraOccasions: month dots, day lists, occasions page). */
    private fun officialKeys(jdn: Int): Set<String> = try { val j = ir.nojum.calendar.cal.Jalali.fromJdn(jdn)
        ir.nojum.calendar.gfx.data.Providers.today.month(j.year, j.month).events[j.day]?.mapTo(HashSet()) { ir.nojum.calendar.cal.OccNorm.key(it.title) } ?: emptySet() } catch (_: Throwable) { emptySet() }
    fun of(jdn: Int): List<ir.nojum.calendar.gfx.data.Occasion> {
        if (!enabled()) return emptyList()
        val ix = ensure() ?: return emptyList()
        synchronized(cache) { cache[jdn]?.let { return it } }
        val j = FT.jalali(jdn); val h = HijriCache.of(jdn); val g = ir.nojum.calendar.cal.CalMath.jdnToGregorian(jdn); val wd = j.weekday + 1
        val cand = ArrayList<ExtraOccData.E>()
        for (k in intArrayOf(key(0, j.month, j.day), key(0, j.month, 0), key(1, h.month, h.day), key(1, h.month, 0), key(2, g[1], g[2]), key(2, g[1], 0), key(0, 0, wd), key(1, 0, wd), key(2, 0, wd)))
            ix[k]?.let { cand.addAll(it) }
        val off = off()
        val r = cand.mapNotNull { e -> val vis = e.paths.filter { pa -> pa.substringBefore('>') !in off }
            if (vis.isEmpty()) null else ir.nojum.calendar.gfx.data.Occasion(e.event.lineSequence().first().trim(), false, 4, e.id, if (e.month == 0) 3 else e.ty, pretty(vis[0]), e.manba, e.dsc, e.year, if (e.day == 0) 30 else maxOf(1, e.tekrar)) }
            .distinctBy { ir.nojum.calendar.cal.OccNorm.key(it.title) + '|' + it.year }   // v13.1.4: same occasion from two categories («رسمی» … (تعطیل) / «اسلام») listed once; other years stay
            .let { rows -> val o = officialKeys(jdn); if (o.isEmpty()) rows else rows.filter { ir.nojum.calendar.cal.OccNorm.key(it.title) !in o } }
            .sortedWith(compareBy({ if (it.year == 0) 0 else 1 }, { it.year }))
        synchronized(cache) { if (cache.size > 800) cache.clear(); cache[jdn] = r }
        return r
    }
}

/** v12.3 (#135): settings page — merge on/off and one switch per extra-occasions top-level category. */
object ExtraOccFilter121 : P121() {
    private val data = Async<Boolean>()
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += FW.card(FW.title("مناسبت‌های تکمیلی در تقویم اصلی", "جدول ماه (نقطه‌ی سبز)، جزئیات روز و فهرست مناسبت‌ها"),
            ListItem("نمایش در تقویم اصلی", if (ExtraOccMain.enabled()) "روشن" else "خاموش", "calendar", trailing = Switch(ExtraOccMain.enabled()) { ExtraOccMain.setEnabled(it); refresh() }))
        data.load("x", root = { root }) { ExtraOccData.load(); true }
        if (data.data == null) { out += FW.note("در حال بارگذاری دسته‌ها…", 1); return out }
        val off = ExtraOccMain.off()
        out += FW.note("هر دسته را جدا روشن یا خاموش کنید. «کازرون» (محلی) و «اعمال» (هر روز تکرار می‌شوند) به‌طور پیش‌فرض خاموش‌اند. «دودمان‌ها و خلافت (تکمیلی)» کلید جدای خود را دارد و تا روشنش نکنید خاموش است.", 1)
        for ((c, n) in ExtraOccMain.cats()) out += GlassCard(ListItem(c, "${Fa.d(n)} مناسبت", "calendar", if (c in off) Theme.TEXT3 else 0xFF2F9E62.toInt(),
            trailing = Switch(c !in off) { ExtraOccMain.setOff(c, !it); refresh() }), pad = 6f)
        out += FW.attribution("داده: مجموعه‌ی مناسبت‌های تکمیلی؛ اصلاحات املایی در docs/occ_extra_text_fixes.tsv. دسته‌ی «پژوهشی» مناسبت‌های تکمیلیِ پژوهش‌شده است و منبع هر ردیف زیر آن آمده؛ «روایت دیگر» یعنی منابع در تاریخ اختلاف دارند. هیچ مناسبتی ساخته نشده است.")
        return out
    }
}
