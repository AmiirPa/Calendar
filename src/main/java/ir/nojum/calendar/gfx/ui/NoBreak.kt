package ir.nojum.calendar.gfx.ui

/**
 * v13.1.2 «متن دوتکه نشود»: one shared rule for every line of text in the app, its widgets and notifications.
 *
 *  - A *unit* is text that must never be split across lines: a calendar date («۱۲ دسامبر ۲۰۲۶ میلادی»), a time with its
 *    label («ساعت ۱۲:۳۰»), a number with its unit («۳ کیلومتر بر ساعت»، «۲۵ درجه»). Inside a unit the spaces become
 *    NO-BREAK SPACE (U+00A0): our own [G2.wrap] splits only on U+0020, and Android's line breaker (TextView, StaticLayout in
 *    notifications and RemoteViews) never breaks at U+00A0 (UAX #14 class GL).
 *  - [isolate] wraps a unit in FIRST STRONG ISOLATE … POP DIRECTIONAL ISOLATE so a Latin/number run never reorders across
 *    separators.
 *  - [wrapUnits] breaks only between units and never leaves a lone short word on the last line (orphan control).
 *  - [fit] chooses, for a single line, the longest variant that fits, then shrinks to a minimum size, and only then wraps at a
 *    unit boundary.
 */
object NoBreak {
    const val NBSP = '\u00A0'
    const val FSI = '\u2068'; const val PDI = '\u2069'
    private const val D = "[0-9\u06F0-\u06F9\u0660-\u0669]"
    private val MONTHS: List<String> = (Fa.months.toList() + Fa.gMonths.toList() + Fa.hMonthsShort.toList() + Fa.hMonthsFull.toList() +
        listOf("ژانویه", "فوریه", "مارس", "آوریل", "مه", "ژوئن", "ژوئیه", "اوت", "سپتامبر", "اکتبر", "نوامبر", "دسامبر", "جولای", "آگوست", "می", "ژوئیهٔ",
            "January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December",
            "ربیع‌الاول", "ربیع‌الثانی", "جمادی‌الاول", "جمادی‌الثانی", "جمادی‌الاولی", "جمادی‌الآخر", "ذی‌القعده", "ذی‌الحجه", "ربیع الاول", "ربیع الثانی")).distinct()
            .sortedByDescending { it.length }
    private val UNITS = listOf("کیلومتر بر ساعت", "کیلومتر بر ثانیه", "متر بر ثانیه", "میلی‌متر", "سانتی‌متر", "کیلومتر", "متر", "مایل", "میلی‌ثانیه", "ثانیه", "دقیقه", "ساعت",
        "روز", "هفته", "ماه", "سال", "درجه", "هکتوپاسکال", "میلی‌بار", "واحد نجومی", "سال نوری", "کیلوگرم", "گرم", "تومان", "ریال", "درصد", "قدر", "برابر",
        "km/h", "km/s", "m/s", "km", "mm", "hPa", "AU", "°C", "°F", "°", "٪", "%")
    private val ERA = "(?:میلادی|شمسی|خورشیدی|قمری|هجری(?:\u200Cی)?(?: قمری| شمسی)?|ه\\.ق|ه\\.ش|م\\.|ق\\.م|BC|AD)"
    private fun alt(xs: List<String>) = xs.joinToString("|") { Regex.escape(it) }
    // day month [year] [era]   |   month year
    private val DATE = Regex("($D{1,4})\\s+(${alt(MONTHS)})(?![\\p{L}\u200C])(?:\\s+($D{1,5}))?(?:\\s+($ERA))?")
    private val YEAR_ERA = Regex("($D{1,5})\\s+($ERA)")
    private val NUM_UNIT = Regex("($D[0-9\u06F0-\u06F9\u0660-\u0669\u066B\u066C.,:/]*)\\s+(${alt(UNITS)})(?![\\p{L}])")
    private val SEP = Regex(" ([|•·]) ")
    private val TIME_LABEL = Regex("(ساعت|طلوع|غروب|ظهر|اذان)\\s+($D{1,2}[:٫]$D{2})")

    /** Spaces inside dates, number+unit and «ساعت ۱۲:۳۰» become NBSP. Idempotent; leaves every other space alone. */
    private val memo = object : LinkedHashMap<String, String>(256, .75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<String, String>?) = size > 1024 }
    fun protect(s: String): String {
        if (s.isEmpty() || s.indexOf(' ') < 0) return s
        synchronized(memo) { memo[s]?.let { return it } }
        val r = protect0(s); synchronized(memo) { memo[s] = r }; return r
    }
    private fun protect0(s: String): String {
        var t = DATE.replace(s) { m -> m.value.replace(' ', NBSP) }
        t = YEAR_ERA.replace(t) { m -> m.value.replace(' ', NBSP) }
        t = NUM_UNIT.replace(t) { m -> m.value.replace(' ', NBSP) }
        t = TIME_LABEL.replace(t) { m -> m.value.replace(' ', NBSP) }
        t = SEP.replace(t) { m -> NBSP + m.groupValues[1] + " " }   // a separator stays with the unit before it (never starts a line)
        return t
    }
    /** One unit: every space non-breaking, the whole run direction-isolated. */
    fun unit(s: String): String = FSI + s.trim().replace(' ', NBSP) + PDI
    fun isolate(s: String): String = if (s.isEmpty() || s[0] == FSI) s else FSI + s + PDI
    /** Joins units with a separator that may break only around it (never inside a unit). */
    fun join(units: List<String>, sep: String = " • "): String = units.filter { it.isNotBlank() }.joinToString(sep) { unit(it) }

    /** Greedy wrap at unit boundaries (U+0020 only), then orphan control: a lone short last word pulls one word down.
     *  v13.1.7: short blocks (2–4 lines) are balanced — the narrowest width that still gives the same number of lines is
     *  used, so the last line is never a single orphan word («کهن»، «سال»، «جهان») hanging under a full line. */
    fun wrapUnits(words: List<String>, maxW: Float, width: (String) -> Float): List<String> {
        val base = greedy(words, maxW, width)
        if (base.size in 2..4) {
            var lo = maxW * .45f; var hi = maxW
            repeat(12) { val mid = (lo + hi) / 2; if (greedy(words, mid, width).size <= base.size) hi = mid else lo = mid }
            val bal = greedy(words, hi, width)
            if (bal.size == base.size && bal.none { width(it) > maxW }) return orphan(bal, maxW, width)
        }
        return orphan(base, maxW, width)
    }
    private fun greedy(words: List<String>, maxW: Float, width: (String) -> Float): List<String> {
        val lines = ArrayList<String>(); var cur = ""
        for (wd in words) { if (wd.isEmpty()) continue
            val t = if (cur.isEmpty()) wd else "$cur $wd"
            if (cur.isNotEmpty() && width(t) > maxW) { lines += cur; cur = wd } else cur = t }
        if (cur.isNotEmpty()) lines += cur
        return lines
    }
    private fun orphan(ls: List<String>, maxW: Float, width: (String) -> Float): List<String> {
        if (ls.size < 2) return ls
        val lines = ls.map { it.split(' ').toMutableList() }.toMutableList()
        val last = lines.last(); val prev = lines[lines.size - 2]
        if (last.size == 1 && prev.size >= 3) {
            val moved = prev.last(); val nl = listOf(moved) + last
            if (width(nl.joinToString(" ")) <= maxW) { prev.removeAt(prev.size - 1); lines[lines.size - 1] = nl.toMutableList() }
        }
        return lines.map { it.joinToString(" ") }
    }

    /** Single-line fitting: first variant (longest → shortest) that fits at [size]; else the shortest shrunk down to [minSize];
     *  else the shortest wrapped at unit boundaries at [minSize]. Returns (lines, size). */
    fun fit(variants: List<String>, maxW: Float, size: Float, minSize: Float, width: (String, Float) -> Float): Pair<List<String>, Float> {
        val vs = variants.filter { it.isNotBlank() }.map { protect(it) }.ifEmpty { return listOf("") to size }
        for (v in vs) if (width(v, size) <= maxW) return listOf(v) to size
        val sh = vs.last(); var z = size
        while (z > minSize) { z = maxOf(minSize, z - .5f); if (width(sh, z) <= maxW) return listOf(sh) to z }
        return wrapUnits(sh.split(' '), maxW) { width(it, minSize) } to minSize
    }

    /** Gregorian date variants for a tight line: «۱۲ دسامبر ۲۰۲۶ میلادی» → «۱۲ دسامبر ۲۰۲۶» → «۱۲ دسامبر». */
    fun gregVariants(full: String): List<String> {
        val a = full.trim(); val b = a.removeSuffix("میلادی").trim(); return listOf(a, b).distinct()
    }
}
