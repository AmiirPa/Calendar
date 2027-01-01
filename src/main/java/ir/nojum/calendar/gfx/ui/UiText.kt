package ir.nojum.calendar.gfx.ui

import ir.nojum.calendar.gfx.data.Terms
import ir.nojum.calendar.gfx.data.TodayInfo

/**
 * 13.2.3 — one place for how text is PRESENTED to the user (no data is changed here, only how it is shown).
 *
 *  - [SEP]: the separator between fields. «•» and «·» next to Persian digits read as a zero («۲۲ • رجب» looked like «۲۲۰»), and a
 *    bare «|» reads as «۱». The Persian comma «،» can be confused with neither.
 *  - [isolateLatin]: every run of Latin text (a book title, an author, «GĀHĀNBĀR») is wrapped in FSI … PDI, so its parentheses and
 *    commas stay with it instead of being flipped into the surrounding right-to-left text.
 *  - [splitUrls]: addresses embedded in a text are taken OUT of the text and returned separately (they become source cards).
 *  - [clean]: the final pass for any user-visible line: no addresses, no code / class names, no English enum labels, no nested
 *    duplicate parentheses, no «•» beside digits, Latin runs isolated.
 */
object UiText {
    const val SEP = "، "
    private const val FSI = '\u2068'; private const val PDI = '\u2069'
    private val DIG = "[0-9\u06F0-\u06F9\u0660-\u0669]"
    /** A URL or a bare web address (archive.org/…, iranicaonline.org/…, lib.eshia.ir/…). */
    val URL = Regex("(?:https?://|www\\.)[^\\s\u00A0<>«»\"'،؛)\\]]+|\\b[a-z0-9-]+(?:\\.[a-z0-9-]+)*\\.(?:org|com|ir|net|edu|info|io|gov|ac\\.ir)(?:/[^\\s\u00A0<>«»\"'،؛)\\]]*)?", RegexOption.IGNORE_CASE)
    private val LATIN_RUN = Regex("[A-Za-z\u00C0-\u024F\u1E00-\u1EFF][A-Za-z\u00C0-\u024F\u1E00-\u1EFF0-9 .,:;'’\\-–/&()\\[\\]]*[A-Za-z\u00C0-\u024F\u1E00-\u1EFF0-9.)\\]]|[A-Za-z\u00C0-\u024F\u1E00-\u1EFF]")

    /** Text with its web addresses removed (and left-over «منبع:»/«()»/separators tidied), plus the addresses. */
    fun splitUrls(s: String): Pair<String, List<String>> {
        if (s.isEmpty()) return s to emptyList()
        val urls = URL.findAll(s).map { it.value.trimEnd('.', ',', ';', ':') }.toList()
        if (urls.isEmpty()) return s to emptyList()
        var t = URL.replace(s, "")
        t = t.replace(Regex("[\\s\u00A0]*[،,;؛:—–-]+[\\s\u00A0]*\\)"), ")").replace(Regex("\\([\\s\u00A0]*[،,;؛:—–-]+[\\s\u00A0]*"), "(")
            .replace(Regex("\\(\\s*\\)"), "").replace(Regex("\\[\\s*\\]"), "")
            .replace(Regex("[\\s\u00A0]*[،,؛;:·•|—–-]+[\\s\u00A0]*$"), "").replace(Regex("[ \u00A0]{2,}"), " ")
            .replace(Regex("\\s+([،,؛;.])"), "$1").trim()
        return t to urls.distinct()
    }
    /** Wraps every Latin run in FSI…PDI (idempotent: text already isolated is left alone). */
    fun isolateLatin(s: String): String {
        if (s.isEmpty() || s.none { it in 'A'..'Z' || it in 'a'..'z' || it in '\u00C0'..'\u024F' || it in '\u1E00'..'\u1EFF' }) return s
        val sb = StringBuilder(s.length + 8); var last = 0
        for (m in LATIN_RUN.findAll(s)) {
            val a = m.range.first; val b = m.range.last + 1
            if (a > 0 && s[a - 1] == FSI) continue
            var run = m.value
            // a closing parenthesis belongs to the run only when the run also opened one
            var end = b; while (run.endsWith(")") && run.count { it == '(' } < run.count { it == ')' }) { run = run.dropLast(1); end-- }
            while (run.endsWith("(")) { run = run.dropLast(1); end-- }
            if (run.isBlank()) continue
            sb.append(s, last, a).append(FSI).append(run.trimEnd()).append(PDI)
            last = a + run.trimEnd().length
        }
        sb.append(s, last, s.length); return sb.toString()
    }
    /** English enum / internal labels that leaked into text → their Persian words. */
    private val ENUMS = mapOf("GOOD" to "سعد", "BAD" to "نحس", "NEUTRAL" to "عادی", "MIXED" to "ممتزج", "UNKNOWN" to "نامعلوم")
    private val CODE = Regex("\\b(?:[A-Z][a-z0-9]+){2,}(?:\\.[a-z][A-Za-z0-9_]*)+\\b|\\b[a-z]+_[a-z_]+\\b|\\b[A-Za-z0-9_]+\\.kt\\b|\\bpyephem\\b", RegexOption.IGNORE_CASE)
    /** Repeated parenthetical: «(X) (X)», and «A (A)» where the gloss repeats the words before it. */
    private val DUP_PAREN = Regex("(\\([^()]+\\))(?:[\\s\u00A0\u200C]*\\1)+")
    fun dedupeParens(s: String): String {
        var t = DUP_PAREN.replace(s, "$1")
        // «ماه در برج آبان (کژدم) (ماه در برج آبان (کژدم))»: a parenthesis whose content equals (or contains) the text before it
        val open = t.indexOf(" (")
        if (open > 0) { var i = open
            while (i >= 0) { val close = matching(t, i + 1)
                if (close > i) { val inner = t.substring(i + 2, close).trim(); val before = t.substring(0, i).trim()
                    if (inner.length >= 4 && (before.endsWith(inner) || inner == before || norm(inner) == norm(before))) { t = t.substring(0, i) + t.substring(close + 1); i = t.indexOf(" (", i); continue } }
                i = t.indexOf(" (", i + 1) } }
        return t
    }
    private fun matching(s: String, open: Int): Int { var d = 0; for (k in open until s.length) { if (s[k] == '(') d++ else if (s[k] == ')') { d--; if (d == 0) return k } }; return -1 }
    private fun norm(s: String) = s.replace(Regex("[\\s\u00A0\u200C()«»:،,.]"), "")
    /** «•» / «·» directly next to a digit (spaces aside) → the Persian comma. */
    private val DOT_DIG = Regex("[\\s\u00A0]*[•·][\\s\u00A0]*(?=$DIG)|(?<=$DIG)[\\s\u00A0]*[•·][\\s\u00A0]*")
    fun fixDots(s: String): String = DOT_DIG.replace(s, SEP)
    /** 13.2.3: the display pass every in-app text goes through (LightAdapt / DarkAdapt): «•»/«·» beside a digit → «، ». A text without
     *  either character is returned as it is (no work per frame); others are memoised. */
    private val dispMemo = object : LinkedHashMap<String, String>(256, .75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<String, String>?) = size > 2048 }
    @JvmStatic fun display(s: String): String {
        if (s.indexOf('•') < 0 && s.indexOf('·') < 0) return s
        synchronized(dispMemo) { dispMemo[s]?.let { return it } }
        val r = fixDots(s); synchronized(dispMemo) { dispMemo[s] = r }; return r
    }
    /** The final pass for a user-visible line (see the class comment). Addresses are REMOVED here — callers that want them as source
     *  cards take them first with [splitUrls]. */
    fun clean(s: String): String {
        if (s.isEmpty()) return s
        var t = splitUrls(s).first
        for ((k, v) in ENUMS) if (t.contains(k)) t = t.replace(Regex("\\(\\s*$k\\s*\\)"), "").replace(Regex("\\b$k\\b"), v)
        t = CODE.replace(t, "").replace(Regex("منبع:\\s*(?=$|[،؛.])"), "")
        t = dedupeParens(fixDots(t)).replace(Regex("[ \u00A0]{2,}"), " ").replace(Regex("\\s+([،؛.])"), "$1").trim().trimEnd('،', '؛', '·', '•').trim()
        return persianDigits(isolateLatin(t))
    }
    /** ASCII digits outside isolated Latin runs → the user's digits («ص 212» → «ص ۲۱۲»); digits inside a Latin title stay. */
    fun persianDigits(s: String): String {
        if (!Fa.persian || s.none { it in '0'..'9' }) return s
        val sb = StringBuilder(s.length); var depth = 0
        for (c in s) { if (c == FSI) depth++ else if (c == PDI) depth = (depth - 1).coerceAtLeast(0)
            sb.append(if (depth == 0 && c in '0'..'9') ('\u06F0' + (c - '0')) else c) }
        return sb.toString()
    }

    // ------------------------------------------------------------------ checks shared by the gates (test/ui/strings_gate.sh)
    fun problems(s: String): List<String> {
        val out = ArrayList<String>(); val t = s.replace(FSI.toString(), "").replace(PDI.toString(), "")
        if (Regex("https?://|www\\.", RegexOption.IGNORE_CASE).containsMatchIn(t) || URL.containsMatchIn(t)) out += "address"
        if (Regex("\\b(GOOD|BAD|NEUTRAL)\\b").containsMatchIn(t)) out += "enum"
        if (CODE.containsMatchIn(t) || Regex("\\b[A-Z][a-z]+[A-Z][A-Za-z]*\\.[a-z]+\\b").containsMatchIn(t)) out += "code"
        if (Regex("$DIG[\\s\u00A0]*[•·]|[•·][\\s\u00A0]*$DIG").containsMatchIn(t)) out += "dot-digit"
        if (dedupeParens(t) != t) out += "nested-repeat"
        // Latin run not isolated inside right-to-left text
        if (t.any { it in '\u0600'..'\u06FF' } && s.indexOf(FSI) < 0 && s.indexOf(PDI) < 0 && Regex("[A-Za-z]{2,}[^\u0600-\u06FF]*[()،]").containsMatchIn(t)) out += "bidi"
        return out
    }
}

/**
 * 13.2.3 daily date notification / widget lines (the owner's report on 11 Dey 1405): short, separate lines, no nested glosses, no
 * «تعطیل» word (holidays and Fridays are shown in the error colour), occasions with a leading marker.
 */
object DailyLines {
    const val MARK = "•\u2002"   // U+2022 (in Vazirmatn) + en space: never touches a digit
    /** Friday (weekday 6, Saturday = 0) or an official holiday. */
    fun red(t: TodayInfo): Boolean = t.isHolidayToday || t.weekday == 6
    private val PHASE_SHORT = mapOf("هلال رو به بزرگ شدن" to "هلال افزاینده", "هلال رو به کوچک شدن" to "هلال کاهنده",
        "نیمه‌ماه (رو به کامل شدن)" to "تربیع اول", "نیمه‌ماه (رو به کاستن)" to "تربیع آخر", "ماه رو به کامل شدن (بیش از نیمه روشن)" to "کوژ افزاینده",
        "ماه رو به کاستن (بیش از نیمه روشن)" to "کوژ کاهنده", "ماه برآمده (بیش از نیمه روشن)" to "کوژ", "ماه پنهان" to "محاق")
    fun phase(name: String): String = PHASE_SHORT[name.trim()] ?: name.substringBefore(" (").trim()
    /** «برج آبان (کژدم)» → «کژدم»; a traditional name («عقرب») stays. */
    fun sign(s: String): String { val t = s.trim(); val a = t.indexOf('('); val b = t.lastIndexOf(')')
        return if (a >= 0 && b > a) t.substring(a + 1, b).trim() else t.removePrefix("برج ").trim() }
    /** Tropical zodiac sign (0 = Aries) of the Moon at [ms]: apparent geocentric ecliptic longitude of date — the same quantity as the
     *  app's «ماه در برج …» (Real.today) and «قمر در عقرب» (210°–240°). */
    fun moonSignAt(ms: Long): Int = try { val l = ir.nojum.calendar.astro.Ephemeris.position(ir.nojum.calendar.astro.Body.MOON, ms, false).lonDeg
        (((l % 360) + 360) % 360 / 30).toInt().coerceIn(0, 11) } catch (_: Throwable) { -1 }
    /** «برج کژدم» (plain wording) / «برج عقرب» — always with «برج»: the TROPICAL sign, never the constellation. */
    fun signName(i: Int): String = "برج " + if (Terms.on) Terms.SIGN_ANIMAL[i] else Terms.SIGNS[i]
    /** 13.2.3: the Moon line for the whole local day [dayStart, dayStart + 24 h): the sign now, and the time it changes on that day
     *  («ماه در برج ترازو، از ۱۳:۴۵ در برج کژدم») — the notification is correct whenever during the day it was drawn. */
    fun moonSigns(dayStart: Long, zone: java.time.ZoneId): String {
        val a = moonSignAt(dayStart); val b = moonSignAt(dayStart + 86_400_000L - 60_000L); if (a < 0) return ""
        if (a == b) return "ماه در ${signName(a)}"
        var lo = dayStart; var hi = dayStart + 86_400_000L - 60_000L
        while (hi - lo > 30_000L) { val mid = (lo + hi) / 2; if (moonSignAt(mid) == a) lo = mid else hi = mid }
        val z = java.time.Instant.ofEpochMilli(hi).atZone(zone)
        return "ماه در ${signName(a)}، از ${Fa.d(z.hour.toString().padStart(2, '0'))}:${Fa.d(z.minute.toString().padStart(2, '0'))} در ${signName(b)}"
    }
    /** «ماه در برج کژدم · هلال کاهنده» (+ «قمر در عقرب» only when the sign shown is not already the Scorpion). With [dayStart] the
     *  line covers the whole local day (see [moonSigns]). */
    fun moon(t: TodayInfo, dayStart: Long = 0L, zone: java.time.ZoneId? = null): String {
        val sg = sign(t.moonSignFa); val parts = ArrayList<String>()
        val ms = if (dayStart != 0L && zone != null) moonSigns(dayStart, zone) else ""
        if (ms.isNotEmpty()) parts += ms
        else if (sg.isNotEmpty() && sg != "—") parts += "ماه در برج $sg"
        if (t.qamarDarAqrab && sg != "کژدم" && sg != "عقرب" && ms.isEmpty()) parts += "قمر در عقرب"
        phase(t.moonPhaseName).takeIf { it.isNotEmpty() && it != "—" }?.let { parts += it }
        return parts.joinToString(" · ")
    }
    /** «سعد و نحس سنتی: سعد · مکارم: «…»» — the verdict without its gloss, then the book's keyword. */
    fun saad(t: TodayInfo): String {
        val v = t.saadNahsFa.trim(); if (v.isEmpty() || v == "—") return ""
        val parts = v.split(" · ", " • ").map { it.trim() }.filter { it.isNotEmpty() }
        val label = parts.firstOrNull()?.let { Notif13.shortQ(it) } ?: return ""
        val rest = parts.drop(1).joinToString(" · ")
        return "سعد و نحس سنتی: $label" + if (rest.isNotEmpty()) " · $rest" else ""
    }
    /** «ساعت سیاره‌ای: تیر (عطارد)» — one gloss at most. */
    fun hour(t: TodayInfo): String {
        val h = t.planetaryHourFa.trim(); if (h.isEmpty() || h == "—") return ""
        val planet = h.removePrefix("ساعت ").substringBefore(" · ").substringBefore(" • ").trim()
        return "ساعت سیاره‌ای: " + UiText.dedupeParens(Terms.plain(planet))
    }
    /** The other calendars' dates, joined by the Persian comma (never «•» beside digits). */
    fun otherDates(dates: List<String>): String = dates.filter { it.isNotBlank() }.joinToString(UiText.SEP) { it.trim() }
    /** One occasion row: marker + title (its holiday state is carried by colour, not by a «تعطیل:» prefix). */
    fun occ(title: String): String = MARK + UiText.clean(title)
}

/**
 * 13.2.3: the text content of the STANDARD date notification (system TextViews, notif.render 0), composed here as pure data so that the
 * app (Notify.kt) and the JVM screenshot / gate harness use the same strings. [prim] = the primary calendar (0 Jalali, 1 Hijri, 2 Gregorian).
 */
object StdNotif {
    /** Local midnight (Notif13.zone) of the day [t] describes. */
    fun dayStart(t: TodayInfo): Long = java.time.LocalDate.of(t.gregorian.y, t.gregorian.m, t.gregorian.d).atStartOfDay(Notif13.zone).toInstant().toEpochMilli()
    class Model(val day: String, val title: String, val sub: String, val red: Boolean, val prayers: List<Triple<String, String, Long>>, val next: Int,
                val row1: Int, val split: Boolean, val occHoliday: List<String>, val occOther: List<String>, val detail: List<String>)
    fun compose(kv: KV, t: TodayInfo, pts: List<Triple<String, String, Long>>, next: Int, prim: Int, title: String, others: List<String>, countdown: String,
                showHour: Boolean, textK: Float): Model {
        val titleS = UiText.fixDots(DateTpl.notif(kv, t) ?: DateFmt.digits(title))
        val red = DailyLines.red(t) && kv.bool("notif.holidayRed", true)
        val dayS = DateFmt.digits(Fa.d(when (prim) { 1 -> t.hijri.d; 2 -> t.gregorian.d; else -> t.jalali.d }))
        val subS = DateFmt.digits(DailyLines.otherDates(others))
        val det = ArrayList<String>()
        if (kv.bool("notif.moon", true)) DailyLines.moon(t, dayStart(t), Notif13.zone).takeIf { it.isNotEmpty() }?.let { det += DateFmt.digits(it) }
        val occ = if (kv.bool("notif.occasion", true)) OccLines.items(t.occasions) else emptyList()
        if (countdown.isNotEmpty()) det += DateFmt.digits(UiText.fixDots(countdown))
        if (showHour) { DailyLines.saad(t).takeIf { it.isNotEmpty() }?.let { det += DateFmt.digits(it) }; DailyLines.hour(t).takeIf { it.isNotEmpty() }?.let { det += DateFmt.digits(it) } }
        val nP = minOf(pts.size, 9)
        // ≤ 6 cells in one row; 7 (with «غروب») → 4 + 3; a large text size, or the long «نیمه‌شب شرعی» label in a 5–6 cell row → rows of ≤ 4
        val split = textK >= 1.12f || nP > 6 || (nP > 4 && pts.any { it.first.length > 8 })
        val row1 = if (!split) nP else if (nP > 6) nP - 3 else if (nP > 4) (nP + 1) / 2 else 3
        return Model(dayS, titleS, subS, red, pts.take(nP), next, row1, split,
            occ.filter { it.second }.map { DailyLines.occ(it.first) }, occ.filter { !it.second }.map { DailyLines.occ(it.first) }, det)
    }
}
