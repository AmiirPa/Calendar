package ir.nojum.calendar.cal

/**
 * v13.1.4 (owner report: «تکراری» — the same occasion listed twice on a day, e.g. «ولادت حضرت امام جواد(ع)» next to
 * «تولد حضرت امام جواد (ع)», or an official row next to the same row from the supplementary set with «(تعطیل)» or the year added).
 *
 * [key] gives a semantic key for an occasion title: two titles with the same key on the same day are the same occasion.
 * It folds Arabic/Persian letter forms, digits, diacritics, ZWNJ and punctuation; drops parenthesised parts ((ع), (۱۳۵۸ ه‍.ش), (تعطیل)),
 * honorifics («حضرت», «علیه‌السلام» …) and «روز»/«سالروز»; and maps synonyms (میلاد/تولد/زادروز → ولادت, رحلت/درگذشت/فوت → وفات).
 * «شهادت» and «وفات» stay different (sources disagree on purpose). tools/occ/occnorm.py is the Python twin used by the data tools
 * and test/occasion/occ_dedupe_gate.py, which checks that both give the same keys.
 */
object OccNorm {
    private val DIAC = Regex("[\u064B-\u065F\u0670\u06D6-\u06ED\u0640]")
    private val FOLD: Map<Char, Char> = buildMap {
        "يىئ".forEach { put(it, 'ی') }; put('ك', 'ک'); put('ة', 'ه'); put('ۀ', 'ه'); "أإآٱ".forEach { put(it, 'ا') }; put('ؤ', 'و')
        "\u200c\u200d\u00a0".forEach { put(it, ' ') }
        "۰۱۲۳۴۵۶۷۸۹".forEachIndexed { i, c -> put(c, '0' + i) }; "٠١٢٣٤٥٦٧٨٩".forEachIndexed { i, c -> put(c, '0' + i) }
    }
    private val PAREN = Regex("\\([^()]*\\)|\\[[^\\[\\]]*]")
    private val PUNCT = Regex("(?U)[^\\w\\s]|_")
    private val WS = Regex("\\s+")
    private val HON: List<String> = listOf("صلی الله علیه و اله و سلم", "صلی الله علیه و اله", "صلی الله علیه واله", "علیهم السلام", "علیهما السلام",
        "علیها السلام", "علیه السلام", "علیهاالسلام", "علیهماالسلام", "علیهمالسلام", "علیهالسلام", "سلام الله علیها", "سلام الله علیه",
        "رحمه الله علیه", "رحمه الله", "رضی الله عنه", "رضی الله عنها", "قدس سره", "عجل الله تعالی فرجه الشریف", "عجل الله فرجه", "حضرت")
        .distinct().sortedByDescending { it.length }
    private val SYN: List<Pair<Regex, String>> = listOf(
        Regex("(?U)\\b(?:سالروز|سالگرد)\\s+") to "", Regex("(?U)\\b(?:میلاد|زادروز|تولد)\\b") to "ولادت",
        Regex("(?U)\\b(?:رحلت|درگذشت|فوت)\\b") to "وفات", Regex("(?U)\\bروز\\s+") to "")
    private val LETTERS = Regex("(?U)\\b(?:ع|س|ص|ره|عج)\\b")

    private val memo = java.util.concurrent.ConcurrentHashMap<String, String>()
    /** Memoised (titles repeat on every redraw of a month grid); the memo is dropped past 8192 titles. */
    fun key(title: String): String = memo[title] ?: compute(title).also { if (memo.size > 8192) memo.clear(); memo[title] = it }

    private fun compute(title: String): String {
        val sb = StringBuilder(title.length); for (ch in title) sb.append(FOLD[ch] ?: ch)
        var s = DIAC.replace(sb, "")
        s = PAREN.replace(s, " "); s = PUNCT.replace(s, " "); s = WS.replace(s, " ").trim()
        for (h in HON) s = s.replace(h, " ")
        s = WS.replace(s, " ").trim()
        for ((r, v) in SYN) s = r.replace(s, v)
        s = LETTERS.replace(s, " ")
        return WS.replace(s, " ").trim()
    }

    /** Keeps the first of every group of same-key items, in order (callers sort the preferred row first: holiday, official). */
    fun <T> dedupe(items: List<T>, title: (T) -> String): List<T> {
        if (items.size < 2) return items
        val seen = HashSet<String>(items.size * 2); val out = ArrayList<T>(items.size)
        for (it in items) if (seen.add(key(title(it)))) out.add(it)
        return if (out.size == items.size) items else out
    }
}
