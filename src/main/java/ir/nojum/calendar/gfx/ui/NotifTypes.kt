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
        T("date", "اعلان تاریخ (دائمی)", "تاریخ سه تقویم، اوقات شرعی و شمارش معکوس", "notif.ongoing", true, "calendar", 0xFF5B5BD6.toInt(), false, false, 0, false, 1, "jalali,hijri,greg"),
        T("hour", "ساعت‌های سیاره‌ای (مثل ساعت ماه)", "آغاز هر ساعت سیاره‌ای با کارهای مناسب و نامناسب", "nt.hour.on", true, "planet", 0xFF7C5CC4.toInt(), true, true, 0, true, 0, "time,jalali,hijri,kind"),
        T("saad", "سعد و نحس روز", "یک اعلان روزانه: خوب یا بد بودن امروز در تقویم سنتی", "nt.saad.on", false, "star", 0xFF2E9E6A.toInt(), true, true, 2, true, 0, "weekday,jalali,hijri,kind"),
        T("qamar", "قمر در عقرب", "پیش از ورود، هنگام ورود و هنگام خروج ماه از برج عقرب", "notif.qamar", true, "moon", 0xFFD14B4B.toInt(), true, true, 1, true, 2, "time,jalali,hijri,kind"),
        T("adhan", "اذان", "وقت اذان هر نماز (صدای اذان در صفحه‌ی اذان تنظیم می‌شود)", "notif.prayer", false, "clock", 0xFF0F8F8A.toInt(), false, false, 3, false, 2, "time,jalali,place"),
        T("preadhan", "پیش از اذان", "چند دقیقه پیش از هر وقت", "nt.preadhan.on", true, "bell", 0xFF0F8F8A.toInt(), false, false, 3, true, 2, "time,place"),
        T("reminder", "یادآورها و کارها", "روزشمار، تولد و سررسید کارها", "nt.reminder.on", true, "bell", 0xFFB7791F.toInt(), false, false, 2, true, 2, "time,jalali,kind"),
        T("occasion", "مناسبت‌های امروز", "یک اعلان روزانه با مناسبت‌های امروز", "nt.occasion.on", false, "calendar", 0xFF2F7DE1.toInt(), false, false, 2, true, 0, "weekday,jalali,hijri"),
        T("salawat", "صلوات خاصه امام رضا (ع)", "یادآور روزانه در دو زمان، با متن مفاتیح و صوت انتخابی شما", "sal.on", false, "star", 0xFF1F8A70.toInt(), false, false, 2, true, 2, "time,jalali,hijri"),
        T("ayat", "گرفت و نماز آیات", "آغاز خورشیدگرفتگی یا ماه‌گرفتگی قابل مشاهده در افق شما (محاسبه‌ی نجومی)", "nt.ayat.on", true, "moon", 0xFF8A5CD1.toInt(), false, false, 0, true, 2, "time,jalali,place"))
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
    val ACCENT_NAMES = listOf("رنگ خود اعلان", "نیلی", "بنفش", "آبی", "فیروزه‌ای", "سبز", "کهربایی", "قرمز", "سرخابی", "خاکستری")
    fun accentIdx(kv: KV, t: String) = kv.int(k(t, "accent"), 0).coerceIn(0, ACCENTS.size - 1)
    fun accent(kv: KV, t: String): Int = accentIdx(kv, t).let { if (it == 0) type(t).accent else ACCENTS[it] }
    fun sep(kv: KV, t: String) = SEPS[kv.int(k(t, "sep"), 0).coerceIn(0, SEPS.size - 1)]
    /** Time of day (minutes) for the daily types. */
    fun at(kv: KV, t: String) = kv.int(k(t, "at"), when (t) { "saad" -> 7 * 60; "occasion" -> 8 * 60; "reminder" -> 9 * 60; else -> 8 * 60 }).coerceIn(0, 1439)
    fun fields(kv: KV, t: String): List<String> = kv.str(k(t, "fields"), type(t).fieldsDef).split(',').map { it.trim() }.filter { f -> FIELDS.any { it.first == f } }.distinct()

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
        val fl = if (showFields(kv, t)) fields(kv, t).map { fieldValue(s, it, m, z) }.filter { it.isNotBlank() } else emptyList()
        val body = ArrayList<String>()
        if (m.range.isNotEmpty() && showRange(kv, t)) body += Terms.plain(m.range)
        if (m.body.isNotEmpty()) body += m.body.split('\n').map { Terms.plain(it) }.filter { it.isNotBlank() }
        val trd = if (m.type == "hour") m.trad.replace(Regex("^ساعت [^،]+،[^.]*?\\)\\s*و\\s*"), "").replace(Regex("^ساعت [^،]+،\\s*"), "") else m.trad
        val tr = if (trd.isEmpty()) "" else when (trad(kv, t)) { 0 -> Terms.plain(trd); 1 -> Terms.plain(shortOf(trd)); else -> "" }
        if (tr.isNotEmpty()) body += tr
        val tag = if (showSrc(kv, t) && m.src.isNotEmpty()) m.src else ""
        return Out(fl, sep(kv, t), if (showTitle(kv, t)) DateFmt.digits(Terms.plain(m.title)) else "", body.map { DateFmt.digits(it) }, DateFmt.digits(tag))
    }

    /** Top-row tokens laid into lines of ≤ [maxW]: never splits a field unless the field alone is wider than a line. */
    fun rowLines(g: G2, fields: List<String>, sep: String, maxW: Float, sz: Float): List<List<String>> {
        val out = ArrayList<List<String>>(); var cur = ArrayList<String>(); var w = 0f; val sw = g.textWidth("  $sep  ", sz, 0)
        // v13.1.2: a field wider than the whole line steps down (drops «میلادی») and otherwise takes a line of its own as a whole unit
        fun shorten(f: String): List<String> { if (g.textWidth(f, sz, 0) <= maxW) return listOf(f)
            val b = f.removeSuffix("میلادی").trimEnd(' ', '\u00A0'); if (g.textWidth(b, sz, 0) <= maxW) return listOf(b)
            return g.wrap(f, maxW, sz, 0) }
        for (f in fields) for (part in shorten(f)) {
            val pw = g.textWidth(part, sz, 0)
            if (cur.isNotEmpty() && w + sw + pw > maxW) { out += cur; cur = ArrayList(); w = 0f }
            w += (if (cur.isEmpty()) 0f else sw) + pw; cur += part
        }
        if (cur.isNotEmpty()) out += cur
        return out
    }

    /** Live preview of the expanded notification (system header drawn as the system draws it). Returns the height. */
    /** In-app previews of a notification keep factor 1 (as posted), like widgets ([Rs.raw]). */
    fun paint(g: G2, w: Float, dark: Boolean, kv: KV, type: String, o: Out, draw: Boolean = true): Float = Rs.raw { paint0(g, w, dark, kv, type, o, draw) }
    private fun paint0(g: G2, w: Float, dark: Boolean, kv: KV, type: String, o: Out, draw: Boolean): Float {
        val font = font(kv, type); val k = size(kv, type); val align = align(kv, type); val ty0 = type(type); val acc = accent(kv, type)
        val bg = if (dark) 0xFF2B2A33.toInt() else 0xFFF5F3FA.toInt(); val fg = if (dark) 0xFFEDEBF5.toInt() else 0xFF1C1B22.toInt()
        val fg2 = if (dark) 0xFFB9B6C6.toInt() else 0xFF5A5866.toInt(); val sepC = if (dark) 0x66FFFFFF else 0x55000000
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
        g.circle(w - pad - 8f, 16f, 8f, acc); g.text("۲۸", w - pad - 8f, 16f, 8f, Theme.ON_WHITE, 0, 2)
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
            g.rrect(tx, y - 1f, tw, th, 7f, C.a(acc, .14f))
            for (l in tagL) { g.text(l, tx + tw - 6f, y + lh(iS) / 2, iS, acc, 1, wr); y += lh(iS) } }
        return h
    }

    /** Sample message of each type for the settings preview (real values where the data layer has them). */
    fun sample(s: Settings, type: String, now: Long): Msg {
        val t = try { Providers.today.today(now, s.lat.toDouble(), s.lon.toDouble(), zone(s).id) } catch (_: Throwable) { null }
        val place = s.placeName
        // v13.1.5: no city chosen → the location messages show «شهر را انتخاب کنید» (no time, no city name)
        if (!s.hasPlace && type in setOf("hour", "adhan", "preadhan")) return Msg(type, NoCity.TITLE, when (type) { "hour" -> "ساعت سیاره‌ای"; "adhan" -> "اذان"; else -> "پیش از اذان" }, "",
            "این اعلان پس از انتخاب شهر فعال می‌شود.", "", "", now)
        return when (type) {
            "date" -> Msg(type, t?.let { "${Fa.weekdays[it.weekday]} ${Fa.d(it.jalali.d)} ${Fa.months[it.jalali.m - 1]} ${Fa.d(it.jalali.y)}" } ?: "تاریخ امروز", "تاریخ", "", t?.let { "ماه در ${it.moonSignFa} · ${it.moonPhaseName}" } ?: "", "", "", now, place)
            // v12.0.4: the preview shows the REAL current planetary hour / next Moon-in-Scorpio window (same text the alert posts), never a made-up sample
            "hour" -> realHour(s, now) ?: Msg(type, "ساعت سیاره‌ای", "ساعت سیاره‌ای", "", "ساعات کواکب برای این مکان در دسترس نیست", "", "", now)
            "saad" -> Msg(type, "امروز: ${t?.saadNahsFa ?: "سعد"}", "سعد و نحس", "", "", "روز ${t?.saadNahsFa ?: "سعد"} در تقویم سنتی", "تفسیر سنتی", now)
            "qamar" -> realQamar(s, now) ?: Msg(type, "قمر در عقرب", "قمر در عقرب", "", "زمان ورود بعدی در دسترس نیست", "", "", now)
            // #98: the preview shows the REAL time of today's Dhuhr and the next prayer (was «وقت اذان ظهر» with no time)
            "adhan" -> { val pr = t?.prayer.orEmpty(); fun tm(i: Int) = pr.getOrNull(i)?.minutesOfDay?.takeIf { it >= 0 }?.let { DateFmt.time((it / 60) % 24, it % 60) }
                val z = tm(2); val a = pr.getOrNull(4)?.let { r -> tm(4)?.let { "بعدی: ${r.name} $it" } } ?: ""
                Msg(type, if (z != null) "اذان ظهر $z" else "اذان ظهر", "اذان", "", "ظهر: ${z ?: "—"} به افق $place" + (if (a.isNotEmpty()) "\n$a" else ""), "", "", now, place) }
            "preadhan" -> { val mg = t?.prayer?.getOrNull(4)?.minutesOfDay?.takeIf { it >= 0 }?.let { DateFmt.time((it / 60) % 24, it % 60) }   // the real Maghrib of today
                Msg(type, "۱۰ دقیقه تا اذان مغرب", "پیش از اذان", "", "مغرب: ${mg ?: "—"} به افق $place", "", "", now, place) }
            "reminder" -> Msg(type, "یادآور روزشمار", "یادآور", "", "۷ روز تا «سالگرد»", "", "", now)
            "occasion" -> Msg(type, "مناسبت‌های امروز", "مناسبت", "", (t?.occasions?.filter { it.kind != 3 }?.take(3)?.joinToString("\n") { it.title } ?: "").ifEmpty { "مناسبتی ثبت نشده" }, "", "", now)
            else -> Msg(type, "صلوات خاصه امام رضا (ع)", "صلوات", "", SalawatText.ARABIC, "", "مفاتیح الجنان · زیارت امام رضا (ع)", now)
        }
    }

    private fun hm(ms: Long, z: java.time.ZoneId): String { val t = java.time.Instant.ofEpochMilli(ms).atZone(z); return DateFmt.time(t.hour, t.minute) }
    private fun dayHm(ms: Long, z: java.time.ZoneId): String { val t = java.time.Instant.ofEpochMilli(ms).atZone(z); val jdn = CalMath.gregorianToJdn(t.year, t.monthValue, t.dayOfMonth)
        val j = ir.nojum.calendar.cal.Jalali.fromJdn(jdn); return "${Fa.weekdays[CalMath.weekdaySat0(jdn)]} ${Fa.d(j.day)} ${Fa.months[j.month - 1]} ساعت ${hm(ms, z)}" }
    /** Same content as Alerts "hour" (app module): planet, quality, range, good/avoid lists and the planets7 text of ikh/moon.json. */
    fun realHour(s: Settings, now: Long): Msg? = try {
        val z = zone(s); val h = ir.nojum.calendar.gfx.data.Real.planetaryHours(now, s.lat.toDouble(), s.lon.toDouble(), z).firstOrNull { now in it.start until it.end }
        h?.let { fun list(a: List<ir.nojum.calendar.ikh.Activity>) = a.take(4).map { it.fa }.let { l -> if (l.size <= 1) l.joinToString("") else l.dropLast(1).joinToString("، ") + " و " + l.last() }
            val body = listOfNotNull(if (h.good.isNotEmpty()) "مناسب برای ${list(h.good)}" else null, if (h.avoid.isNotEmpty()) "از ${list(h.avoid)} پرهیز شود" else null).joinToString("\n")
            Msg("hour", "ساعت ${h.planet.fa}", "ساعت ${h.planet.fa}", "از ${hm(h.start, z)} تا ${hm(h.end, z)}", body, h.text, "تفسیر سنتی · نجوم احکامی (التفهیم بیرونی)", h.start) }
    } catch (_: Throwable) { null }
    /** Next (or current) Moon-in-Scorpio interval from the astronomy engine, in the user's sign/constellation mode. */
    fun realQamar(s: Settings, now: Long): Msg? = try {
        val z = zone(s); val m = if (s.scorpioMode == 1) ir.nojum.calendar.astro.ScorpioMode.CONSTELLATION else ir.nojum.calendar.astro.ScorpioMode.SIGN
        ir.nojum.calendar.astro.MoonInScorpio.intervals(now - 3 * 86_400_000L, now + 40 * 86_400_000L, m).firstOrNull { it.endMs > now }?.let { iv ->
            Msg("qamar", if (iv.startMs <= now) "قمر در عقرب است" else "قمر در عقرب نزدیک است", "قمر در عقرب", "از ${dayHm(iv.startMs, z)} تا ${dayHm(iv.endMs, z)}",
                "حالت محاسبه: ${if (s.scorpioMode == 1) "صورت فلکی" else "برج"} عقرب",
                "از عقد و ازدواج، سفر و آغاز کار مهم پرهیز شود؛ زمان‌ها نجومی و دقیق‌اند، پرهیز توصیه‌ی سنتی است.", "تفسیر سنتی · احکام نجوم", iv.startMs) }
    } catch (_: Throwable) { null }
}
