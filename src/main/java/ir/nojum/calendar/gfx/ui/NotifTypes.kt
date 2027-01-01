package ir.nojum.calendar.gfx.ui

import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.gfx.data.Terms
import ir.nojum.calendar.gfx.data.Providers

/**
 * v12.0.3 — one settings model for EVERY Nojum notification type («اعلان‌ها» › one sub-page per type).
 * Keys: nt.<type>.<name>. Font / size / alignment fall back to the global n12.* values when a type has none of its own.
 * The same [Msg] is rendered by the app (RemoteViews n13_alert_f*, system header kept) and by [paint] (live preview / JVM render),
 * so what the settings page shows is what the notification shade shows.
 */
object NotifTypes {
    class T(val id: String, val title: String, val sub: String, val onKey: String, val onDef: Boolean, val glyph: String, val accent: Int,
            val hasRange: Boolean, val hasTrad: Boolean, val lead: Int /*0 none, 1 minutes before, 2 time of day, 3 per-prayer (adhan page)*/,
            val hasSound: Boolean, val soundDef: Int, val fieldsDef: String)
    val TYPES = listOf(
        T("date", "اعلان تاریخ (دائمی)", "تاریخ سه تقویم، اوقات شرعی و شمارش معکوس", "notif.ongoing", true, "calendar", 0xFF5B5BD6.toInt(), false, false, 0, false, 1, ""),
        T("hour", "ساعت‌های سیاره‌ای (مثل ساعت ماه)", "آغاز هر ساعت سیاره‌ای با کارهای مناسب و نامناسب", "nt.hour.on", true, "planet", 0xFF7C5CC4.toInt(), true, true, 0, true, 0, ""),
        T("saad", "سعد و نحس روز", "یک اعلان روزانه: خوب یا بد بودن امروز در تقویم سنتی", "nt.saad.on", false, "star", 0xFF2E9E6A.toInt(), true, true, 2, true, 0, ""),
        T("qamar", "قمر در عقرب", "پیش از ورود، هنگام ورود و هنگام خروج ماه از برج عقرب", "notif.qamar", true, "moon", 0xFFD14B4B.toInt(), true, true, 1, true, 2, ""),
        T("adhan", "اذان", "وقت اذان هر نماز (صدای اذان در صفحه‌ی اذان تنظیم می‌شود)", "notif.prayer", false, "clock", 0xFF0F8F8A.toInt(), false, false, 3, false, 2, ""),
        T("preadhan", "پیش از اذان", "چند دقیقه پیش از هر وقت", "nt.preadhan.on", true, "bell", 0xFF0F8F8A.toInt(), false, false, 3, true, 2, ""),
        T("reminder", "یادآورها و کارها", "روزشمار، تولد و سررسید کارها", "nt.reminder.on", true, "bell", 0xFFB7791F.toInt(), false, false, 2, true, 2, ""),
        T("occasion", "مناسبت‌های امروز", "یک اعلان روزانه با مناسبت‌های امروز", "nt.occasion.on", false, "calendar", 0xFF2F7DE1.toInt(), false, false, 2, true, 0, ""),
        T("salawat", "صلوات خاصه امام رضا (ع)", "یادآور روزانه در دو زمان، با متن مفاتیح و صوت انتخابی شما", "sal.on", false, "star", 0xFF1F8A70.toInt(), false, false, 2, true, 2, ""),
        T("ayat", "گرفت و نماز آیات", "آغاز خورشیدگرفتگی یا ماه‌گرفتگی قابل مشاهده در افق شما (محاسبه‌ی نجومی)", "nt.ayat.on", true, "moon", 0xFF8A5CD1.toInt(), false, false, 0, true, 2, ""))
    fun type(id: String) = TYPES.firstOrNull { it.id == id } ?: TYPES[1]

    val FIELDS = listOf("time" to "ساعت", "weekday" to "روز هفته", "jalali" to "تاریخ شمسی", "hijri" to "تاریخ قمری", "greg" to "تاریخ میلادی", "kind" to "نوع اعلان", "place" to "مکان")
    val SEPS = listOf("|", "·", "•", "─")
    val SOUND_NAMES = listOf("بی‌صدا، کم‌اهمیت", "بی‌صدا با نماد", "با صدای اعلان", "فقط لرزش")
    val TRAD_NAMES = listOf("کامل", "کوتاه", "خاموش")

    fun k(t: String, n: String) = "nt.$t.$n"
    fun on(kv: KV, t: String): Boolean { val ty = type(t); return kv.bool(ty.onKey, ty.onDef) }
    fun font(kv: KV, t: String) = kv.int(k(t, "font"), -1).let { if (it < 0) kv.int("n12.font", 0) else it }.coerceIn(0, 2)
    fun size(kv: KV, t: String) = kv.float(k(t, "size"), -1f).let { if (it < 0f) kv.float("n12.size", 1f) else it }.coerceIn(.85f, 1.4f)
    fun align(kv: KV, t: String) = kv.int(k(t, "align"), -1).let { if (it < 0) kv.int("n12.align", 0) else it }.coerceIn(0, 2)
    fun showTitle(kv: KV, t: String) = kv.bool(k(t, "title"), true)
    fun showRange(kv: KV, t: String) = kv.bool(k(t, "range"), true)
    fun showFields(kv: KV, t: String) = kv.bool(k(t, "fieldsOn"), true)
    fun trad(kv: KV, t: String) = kv.int(k(t, "trad"), if (t == "hour") 1 else 0).coerceIn(0, 2)
    fun showSrc(kv: KV, t: String) = kv.bool(k(t, "src"), true) && Sources.on(kv, "alerts")   // v13.1 global / per-area source switch
    fun lock(kv: KV, t: String) = kv.bool(k(t, "lock"), true)
    fun sound(kv: KV, t: String) = kv.int(k(t, "sound"), type(t).soundDef).coerceIn(0, 3)
    /** v12.0.4 per-type accent (stripe, glyph, source tag, system header tint); index 0 = the type's own colour. */
    val ACCENTS = listOf(0, 0xFF5B5BD6.toInt(), 0xFF7C5CC4.toInt(), 0xFF2F7DE1.toInt(), 0xFF0F8F8A.toInt(), 0xFF2E9E6A.toInt(), 0xFFB7791F.toInt(), 0xFFD14B4B.toInt(), 0xFFC2417F.toInt(), 0xFF5F6B7A.toInt())
    val ACCENT_NAMES = listOf("رنگ برنامه", "نیلی", "بنفش", "آبی", "فیروزه‌ای", "سبز", "کهربایی", "قرمز", "سرخابی", "خاکستری")
    fun accentIdx(kv: KV, t: String) = kv.int(k(t, "accent"), 0).coerceIn(0, ACCENTS.size - 1)
    /** 13.2.2: the seed of a type's accent — 0 (default, «رنگ برنامه») = the app scheme; a colour picked on purpose is a seed whose
     *  tones [NotifInk] derives (never drawn raw). The old per-type hues (purple, teal, green…) are no longer the default. */
    fun seed(kv: KV, t: String): Int = accentIdx(kv, t).let { if (it == 0) 0 else ACCENTS[it] }
    /** The type's accent for the SYSTEM mode [dark] (stripe, glyph, source tag). */
    fun ink(kv: KV, t: String, dark: Boolean): NotifInk.Ink = NotifInk.of(dark, seed(kv, t))
    /** Accent used where one colour serves both modes (Notification.setColor: the system adapts it to the shade) and the settings swatch. */
    fun accent(kv: KV, t: String): Int = ink(kv, t, false).primary
    fun sep(kv: KV, t: String) = SEPS[kv.int(k(t, "sep"), 0).coerceIn(0, SEPS.size - 1)]
    /** Time of day (minutes) for the daily types. */
    fun at(kv: KV, t: String) = kv.int(k(t, "at"), when (t) { "saad" -> 7 * 60; "occasion" -> 8 * 60; "reminder" -> 9 * 60; else -> 8 * 60 }).coerceIn(0, 1439)
    /** 13.2.2 one-time upgrade (owner: «تکرار»): the «|» header row (time | date | Hijri date | kind) repeated the title, the post time
     *  and the date card on every alert → it is off by default now and stored choices from older versions are cleared once. */
    fun migrate1322(kv: KV) { if (kv.bool("nt.m1322", false)) return
        for (ty in TYPES) { kv.put(k(ty.id, "fields"), null); kv.put(k(ty.id, "fieldsOn"), null) }; kv.put("nt.m1322", true) }
    fun fields(kv: KV, t: String): List<String> = migrate1322(kv).let { kv.str(k(t, "fields"), type(t).fieldsDef) }.split(',').map { it.trim() }.filter { f -> FIELDS.any { it.first == f } }.distinct()

    /** One notification's content. [range] = «۱۰:۲۰ تا ۱۲:۴۵», [trad] = the traditional reading (full text; [shortOf] trims it). */
    class Msg(val type: String, val title: String, val kind: String, val range: String, val body: String, val trad: String, val src: String, val atMs: Long, val place: String = "")

    /** First sentence (or ≤ ~90 chars ending at a word) of a long traditional text. */
    fun shortOf(s: String): String {
        val t = s.trim(); if (t.length <= 90) return t
        val i = t.indexOfAny(charArrayOf('.', '؛', '!', '؟'), 30); if (i in 30..140) return t.substring(0, i + 1)
        val j = t.lastIndexOf(' ', 90); return if (j > 40) t.substring(0, j) + "." else t
    }

    /** Values of the top-row fields at [ms] (Tehran-style local zone [z]). */
    fun fieldValue(s: Settings, f: String, m: Msg, z: java.time.ZoneId): String {
        val t = java.time.Instant.ofEpochMilli(m.atMs).atZone(z)
        val jdn = CalMath.gregorianToJdn(t.year, t.monthValue, t.dayOfMonth)
        return when (f) {
            "time" -> "ساعت\u00A0" + DateFmt.time(t.hour, t.minute)
            "weekday" -> Fa.weekdays[CalMath.weekdaySat0(jdn)]
            "jalali" -> { val d = Tri.ymd(s, 0, jdn); Fa.d(d[0]) + "/" + Fa.two(d[1]) + "/" + Fa.two(d[2]) }
            "hijri" -> { val d = Tri.ymd(s, 1, jdn); "${Fa.d(d[2])}\u00A0${Fa.hMonths[d[1] - 1]}\u00A0${Fa.d(d[0])}" }   // v13.1.2: one unit
            "greg" -> { val d = Tri.ymd(s, 2, jdn); "${Fa.d(d[2])}\u00A0${Fa.gMonths[d[1] - 1]}\u00A0${Fa.d(d[0])}" }
            "kind" -> m.kind
            "place" -> if (m.place.isNotEmpty()) "به افق ${m.place}" else ""
            else -> ""
        }.let { DateFmt.digits(it) }
    }

    /** Everything the renderer needs, after the user's show/hide choices and plain-Persian wording. */
    class Out(val fields: List<String>, val sep: String, val title: String, val body: List<String>, val tag: String)
    fun zone(s: Settings): java.time.ZoneId = DayCache.zone(s)
    fun compose(s: Settings, m: Msg, z: java.time.ZoneId = zone(s)): Out {
        val kv = s.kv; val t = m.type
        val body = ArrayList<String>()
        if (m.range.isNotEmpty() && showRange(kv, t)) body += Terms.plain(m.range)
        if (m.body.isNotEmpty()) body += m.body.split('\n').map { Terms.plain(it) }.filter { it.isNotBlank() }
        val trd = if (m.type == "hour") m.trad.replace(Regex("^ساعت [^،]+،[^.]*?\\)\\s*و\\s*"), "").replace(Regex("^ساعت [^،]+،\\s*"), "") else m.trad
        val tr = if (trd.isEmpty()) "" else when (trad(kv, t)) { 0 -> Terms.plain(trd); 1 -> Terms.plain(shortOf(trd)); else -> "" }
        if (tr.isNotEmpty()) body += tr
        val tag = if (showSrc(kv, t) && m.src.isNotEmpty()) m.src else ""
        val title = if (showTitle(kv, t)) DateFmt.digits(Terms.plain(m.title)) else ""
        // 13.2.2: nothing twice — a body line equal to the title (or an earlier line) is dropped, and a header field whose value the
        // title / body / tag already carries (the time, «ساعت مشتری», «به افق …») is not repeated in the header row
        val lines = ArrayList<String>(); for (l in body.map { DateFmt.digits(it) }) if (norm(l) != norm(title) && lines.none { norm(it) == norm(l) }) lines += l
        val said = norm((listOf(title, tag) + lines).joinToString(" ")); val saidW = words(said)
        val fl = if (showFields(kv, t)) fields(kv, t).map { fieldValue(s, it, m, z) }.filter { it.isNotBlank() && norm(it).removePrefix("ساعت ").let { v -> v.isNotEmpty() && !said.contains(v) } && words(it).none { w -> w in saidW } } else emptyList()
        return Out(fl, sep(kv, t), title, lines, DateFmt.digits(tag))
    }
    private val STOP = setOf("از", "تا", "به", "و", "در", "با", "برای", "را", "که", "است", "شد", "ساعت", "روز", "امروز", "یا", "این", "آن", "نه", "شما", "تعطیل")
    /** Content words of [x] (no numbers, no particles) — a header field sharing one with the title / body is a repetition. */
    fun words(x: String): Set<String> = norm(x).replace(Regex("[«»()\\[\\]،؛:.!?؟\"'/]"), " ").split(' ').map { it.trim('\u200C', ' ') }
        .filter { it.length >= 2 && it !in STOP && it.any { ch -> ch !in '۰'..'۹' && ch != '٪' } }.toSet()
    /** Comparison form: digits unified, NBSP / isolates / punctuation folded to single spaces. */
    fun norm(x: String): String = x.map { ch -> when (ch) { in '0'..'9' -> '۰' + (ch - '0'); in '٠'..'٩' -> '۰' + (ch - '٠'); '\u00A0', '\u2009', '\u200F', '\u200E', '\u2068', '\u2069', '\u2066', '\u2067', '·', '•', '|', '،', '«', '»', '(', ')', ':', '\n' -> ' '; else -> ch } }
        .joinToString("").replace(Regex(" +"), " ").trim()

    // ------------------------------------------------------------------ 13.2.2: message builders (one wording for the alert, the preview and the JVM gate)
    /** Planetary hour: title = the planet, ONE line = the time range + day/night. The method explanation («ترتیب کلدانی…») and the
     *  «محاسبه‌ی ساعات نابرابر» tag were the same text every hour — they live on the planetary-hours page now. */
    fun msgHour(planetFa: String, start: String, end: String, isDay: Boolean, atMs: Long) =
        Msg("hour", "ساعت $planetFa", "ساعت $planetFa", "از $start تا $end (${if (isDay) "روز" else "شب"})", "", "", "", atMs)
    /** Adhan: the title carries prayer + time; the body only what the title does not (the horizon). */
    fun msgAdhan(title: String, place: String, atMs: Long) = Msg("adhan", title, "اذان", "", if (place.isNotEmpty()) "به افق $place" else "", "", "", atMs, place)
    /** Minutes before a prayer: the title carries the prayer, the body the clock time and the horizon. */
    fun msgPreAdhan(mins: String, prayerFa: String, time: String, place: String, atMs: Long) =
        Msg("preadhan", "$mins دقیقه تا $prayerFa", "پیش از اذان", "", "ساعت $time" + (if (place.isNotEmpty()) "، به افق $place" else ""), "", "", atMs, place)
    const val QAMAR_TRAD = "«مَنْ سَافَرَ أَوْ تَزَوَّجَ وَالْقَمَرُ فِي الْعَقْرَبِ لَمْ يَرَ الْحُسْنَى» — زمان‌ها نجومی و محاسبه‌شده‌اند؛ متن روایت است، نه پیش‌بینی علمی."
    fun msgQamar(pre: Boolean, range: String, constellation: Boolean, atMs: Long) = Msg("qamar", if (pre) "قمر در عقرب نزدیک است" else "قمر در عقرب آغاز شد", "قمر در عقرب",
        range, scorpioBasis(constellation), QAMAR_TRAD, "تفسیر سنتی · الکافی ج۸ ص۲۷۵ ح۴۱۶", atMs)
    fun msgQamarEnd(end: String, atMs: Long) = Msg("qamar", "قمر از عقرب خارج شد", "قمر در عقرب", "پایان: $end", "", "", "", atMs)
    fun msgAyat(eclipseFa: String, start: String, end: String, max: String, atMs: Long) = Msg("ayat", "$eclipseFa آغاز شد", "نماز آیات", "",
        "از $start تا $end (بیشینه $max) به افق شما.\nوقت نماز آیات: تا پایان گرفتگی.", "", "توضیح المسائل آیت‌الله سیستانی، م. ۱۴۷۰ و ۲۰۲۶", atMs)
    /** Astronomical event: the horizon is named once (in the body when it carries it, otherwise in the tag). */
    fun msgAstro(title: String, body: String, place: String, atMs: Long) = Msg("reminder", title, "رویداد نجومی", "", body, "",
        if (body.contains("افق") || place.isEmpty()) "محاسبه‌ی نجومی" else "محاسبه‌ی نجومی برای افق $place", atMs)
    fun msgOccasions(items: List<Pair<String, Boolean>>, atMs: Long) = Msg("occasion", "مناسبت‌های امروز", "مناسبت", "", items.take(5).joinToString("\n") { (if (it.second) "تعطیل: " else "") + it.first }, "", "", atMs)
    /** The collapsed title of an alert: the post time is appended only when neither the title nor the body already says it. */
    fun collapsedTitle(title: String, body: List<String>, time: String): String =
        if (time.isEmpty() || norm((listOf(title) + body).joinToString(" ")).contains(norm(time))) title else "$title  •  $time"
    fun scorpioBasis(constellation: Boolean) = "مبنای محاسبه: " + if (constellation) "صورت فلکی" else "منطقه‌البروج"
    fun msgSaad(verdictFa: String, hijriDay: String, atMs: Long) =
        Msg("saad", "امروز: $verdictFa", "سعد و نحس روز (با منبع)", "", "", "متن مکارم الأخلاق ج۱ ص۴۷۴–۴۷۵ برای روز $hijriDay ماه قمری", "تفسیر سنتی — نه پیش‌بینی علمی", atMs)

    /** Top-row tokens laid into lines of ≤ [maxW]: never splits a field unless the field alone is wider than a line. */
    fun rowLines(g: G2, fields: List<String>, sep: String, maxW: Float, sz: Float): List<List<String>> {
        val out = ArrayList<List<String>>(); var cur = ArrayList<String>(); var w = 0f; val sw = g.textWidth("  $sep  ", sz, 0)
        // v13.1.2: a field wider than the whole line steps down (drops «میلادی») and otherwise takes a line of its own as a whole unit
        fun shorten(f: String): List<String> { if (g.textWidth(f, sz, 0) <= maxW) return listOf(f)
            val b = f.removeSuffix("میلادی").trimEnd(' ', '\u00A0'); if (g.textWidth(b, sz, 0) <= maxW) return listOf(b)
            // v13.1.7: full honorific Hijri month names fall back to the short names when the unit is wider than the row
            val h = Fa.hShort(f); if (g.textWidth(h, sz, 0) <= maxW) return listOf(h)
            val hb = Fa.hShort(b); if (g.textWidth(hb, sz, 0) <= maxW) return listOf(hb)
            return g.wrap(hb, maxW, sz, 0) }
        for (f in fields) for (part in shorten(f)) {
            val pw = g.textWidth(part, sz, 0)
            if (cur.isNotEmpty() && w + sw + pw > maxW) { out += cur; cur = ArrayList(); w = 0f }
            w += (if (cur.isEmpty()) 0f else sw) + pw; cur += part
        }
        if (cur.isNotEmpty()) out += cur
        return out
    }

    /** Live preview of the expanded notification (system header drawn as the system draws it). Returns the height. */
    fun paint(g: G2, w: Float, dark: Boolean, kv: KV, type: String, o: Out, draw: Boolean = true): Float {
        val font = font(kv, type); val k = size(kv, type); val align = align(kv, type); val ty0 = type(type); val ink = ink(kv, type, dark); val acc = ink.primary
        // 13.2.2: the preview card uses the same scheme as the posted notification (NotifInk, system mode [dark])
        val bg = NotifInk.refBg(dark); val fg = ink.onSurface; val fg2 = ink.onSurfaceVariant; val sepC = ink.separator
        val (wb, wr) = NotifStd.weights(font)
        val pad = 16f; val glyphW = 30f; val inner = w - pad * 2; val innerB = inner - glyphW
        val fS = 12f * k; val tS = 15f * k; val bS = 13.5f * k; val iS = 11f * k
        fun lh(sz: Float) = Theme.ts(sz) * 1.42f
        val al = when (align) { 1 -> 0; 2 -> -1; else -> 1 }
        val rows = if (o.fields.isEmpty()) emptyList() else rowLines(g, o.fields, o.sep, inner, fS)
        val titleL = if (o.title.isEmpty()) emptyList() else g.wrap(o.title, innerB, tS, wb)
        val bodyL = o.body.flatMap { g.wrap(it, innerB, bS, wr) }
        val tagL = if (o.tag.isEmpty()) emptyList() else g.wrap(o.tag, innerB - 12f, iS, wr)
        val headH = 30f
        val blockH = titleL.size * lh(tS) + bodyL.size * lh(bS) * 1.1f + (if (tagL.isNotEmpty()) 6f + tagL.size * lh(iS) + 4f else 0f)
        val h = headH + rows.size * lh(fS) + (if (rows.isNotEmpty()) 6f else 0f) + maxOf(blockH, 26f) + 14f
        if (!draw) return h
        g.rrect(0f, 0f, w, h, 24f, bg)
        g.circle(w - pad - 8f, 16f, 8f, acc); g.text("۲۸", w - pad - 8f, 16f, 8f, ink.onPrimary, 0, 2)
        g.text("تقویم نجومی", w - pad - 24f, 16f, 11f, fg2, 1, 0)
        var y = headH
        for (r in rows) { // fields right→left with thin low-contrast separators; aligned as a whole line
            val sw = g.textWidth("  ${o.sep}  ", fS, 0); val total = r.sumOf { g.textWidth(it, fS, 0).toDouble() }.toFloat() + sw * (r.size - 1)
            var x = when (align) { 1 -> w / 2 + total / 2; 2 -> pad + total; else -> w - pad }
            for ((i, f) in r.withIndex()) { if (i > 0) { g.text(o.sep, x - sw / 2, y + lh(fS) / 2, fS, sepC, 0, 0); x -= sw }
                g.text(f, x, y + lh(fS) / 2, fS, fg2, 1, wr); x -= g.textWidth(f, fS, 0) }
            y += lh(fS) }
        if (rows.isNotEmpty()) { g.line(pad, y + 3f, w - pad, y + 3f, .6f, sepC); y += 6f }
        // accent stripe + glyph (right side, RTL)
        val gx = w - pad - 11f
        g.rrect(w - pad - 2f, y + 2f, 2.5f, maxOf(blockH, 26f) - 4f, 1.2f, C.a(acc, .75f))
        Icons.draw(g, ty0.glyph, gx - 4f, y + 13f, 18f, acc, 1.6f)
        fun ax(): Float = when (align) { 1 -> (w - glyphW) / 2; 2 -> pad; else -> w - pad - glyphW }
        for (l in titleL) { g.text(l, ax(), y + lh(tS) / 2, tS, fg, al, wb); y += lh(tS) }
        for (l in bodyL) { g.text(l, ax(), y + lh(bS) * 1.1f / 2, bS, fg2, al, wr); y += lh(bS) * 1.1f }
        if (tagL.isNotEmpty()) { y += 6f; val tw = tagL.maxOf { g.textWidth(it, iS, wr) } + 12f; val th = tagL.size * lh(iS) + 2f
            val tx = when (align) { 1 -> (w - glyphW) / 2 - tw / 2; 2 -> pad; else -> w - pad - glyphW - tw }
            g.rrect(tx, y - 1f, tw, th, 7f, C.a(ink.primaryContainer, .55f))
            for (l in tagL) { g.text(l, tx + tw - 6f, y + lh(iS) / 2, iS, acc, 1, wr); y += lh(iS) } }
        return h
    }

    /** Sample message of each type for the settings preview (real values where the data layer has them). */
    fun sample(s: Settings, type: String, now: Long): Msg {
        val t = try { Providers.today.today(now, s.lat.toDouble(), s.lon.toDouble(), zone(s).id) } catch (_: Throwable) { null }
        val place = s.placeName
        return when (type) {
            "date" -> Msg(type, t?.let { "${Fa.weekdays[it.weekday]} ${Fa.d(it.jalali.d)} ${Fa.months[it.jalali.m - 1]} ${Fa.d(it.jalali.y)}" } ?: "تاریخ امروز", "تاریخ", "", t?.let { "ماه در ${it.moonSignFa} · ${it.moonPhaseName}" } ?: "", "", "", now, place)
            // v12.0.4: the preview shows the REAL current planetary hour / next Moon-in-Scorpio window (same text the alert posts), never a made-up sample
            "hour" -> realHour(s, now) ?: Msg(type, "ساعت سیاره‌ای", "ساعت سیاره‌ای", "", "ساعات کواکب برای این مکان در دسترس نیست", "", "", now)
            "saad" -> msgSaad(t?.saadNahsFa ?: "سعد", t?.let { Fa.d(it.hijri.d) } ?: "۱", now)
            "qamar" -> realQamar(s, now) ?: Msg(type, "قمر در عقرب", "قمر در عقرب", "", "زمان ورود بعدی در دسترس نیست", "", "", now)
            // #98: the preview shows the REAL time of today's Dhuhr and the next prayer (was «وقت اذان ظهر» with no time)
            "adhan" -> { val pr = t?.prayer.orEmpty(); fun tm(i: Int) = pr.getOrNull(i)?.minutesOfDay?.takeIf { it >= 0 }?.let { DateFmt.time((it / 60) % 24, it % 60) }
                val z = tm(2)
                msgAdhan(if (z != null) "اذان ظهر $z" else "اذان ظهر", place, now) }
            "preadhan" -> msgPreAdhan("۱۰", "اذان مغرب", "۱۷:۲۸", place, now)
            "reminder" -> Msg(type, "یادآور روزشمار", "یادآور", "", "۷ روز تا «سالگرد»", "", "", now)
            "occasion" -> Msg(type, "مناسبت‌های امروز", "مناسبت", "", (t?.occasions?.filter { it.kind != 3 }?.take(3)?.joinToString("\n") { it.title } ?: "").ifEmpty { "مناسبتی ثبت نشده" }, "", "", now)
            else -> Msg(type, SalawatText.TITLE, "صلوات", "", SalawatText.ARABIC, "", SalawatText.SOURCE_TAG, now)
        }
    }

    private fun hm(ms: Long, z: java.time.ZoneId): String { val t = java.time.Instant.ofEpochMilli(ms).atZone(z); return DateFmt.time(t.hour, t.minute) }
    private fun dayHm(ms: Long, z: java.time.ZoneId): String { val t = java.time.Instant.ofEpochMilli(ms).atZone(z); val jdn = CalMath.gregorianToJdn(t.year, t.monthValue, t.dayOfMonth)
        val j = ir.nojum.calendar.cal.Jalali.fromJdn(jdn); return "${Fa.weekdays[CalMath.weekdaySat0(jdn)]} ${Fa.d(j.day)} ${Fa.months[j.month - 1]} ساعت ${hm(ms, z)}" }
    /** Same content as Alerts "hour" (app module): planet, quality, range, good/avoid lists and the planets7 text of ikh/moon.json. */
    fun realHour(s: Settings, now: Long): Msg? = try {
        val z = zone(s); val h = ir.nojum.calendar.gfx.data.Real.planetaryHours(now, s.lat.toDouble(), s.lon.toDouble(), z).firstOrNull { now in it.start until it.end }
        h?.let { msgHour(h.planet.fa, hm(h.start, z), hm(h.end, z), h.isDay, h.start) }   // 13.2.2: same wording as the posted alert
    } catch (_: Throwable) { null }
    /** Next (or current) Moon-in-Scorpio interval from the astronomy engine, in the user's sign/constellation mode. */
    fun realQamar(s: Settings, now: Long): Msg? = try {
        val z = zone(s); val m = if (s.scorpioMode == 1) ir.nojum.calendar.astro.ScorpioMode.CONSTELLATION else ir.nojum.calendar.astro.ScorpioMode.SIGN
        ir.nojum.calendar.astro.MoonInScorpio.intervals(now - 3 * 86_400_000L, now + 40 * 86_400_000L, m).firstOrNull { it.endMs > now }?.let { iv ->
            Msg("qamar", if (iv.startMs <= now) "قمر در عقرب است" else "قمر در عقرب نزدیک است", "قمر در عقرب", "از ${dayHm(iv.startMs, z)} تا ${dayHm(iv.endMs, z)}",
                scorpioBasis(s.scorpioMode == 1),
                "از عقد و ازدواج، سفر و آغاز کار مهم پرهیز شود؛ زمان‌ها نجومی و دقیق‌اند، پرهیز توصیه‌ی سنتی است.", "تفسیر سنتی · احکام نجوم", iv.startMs) }
    } catch (_: Throwable) { null }
}
