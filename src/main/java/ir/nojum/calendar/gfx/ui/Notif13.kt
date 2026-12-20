package ir.nojum.calendar.gfx.ui

import ir.nojum.calendar.gfx.data.TodayInfo
import ir.nojum.calendar.gfx.data.Terms

/**
 * v12.0.11 — ONE engine for the persistent date notification (bugs 1–7, 36 of USER_BUGS_20261122).
 *
 *  - [cfg] reads every setting from ONE set of keys; [sig] contains every one of them, so any change re-posts immediately.
 *  - [build] turns today's data into a [Model] (plain-Persian terms, digits per setting, traditional verdicts with their quality).
 *  - [paintCollapsed] / [paintExpanded] draw the notification body with the app's own fonts (Vazirmatn / Scheherazade / phone font).
 *    The phone posts exactly these drawings as bitmaps (One UI ignores app fonts in RemoteViews TextViews), the settings page shows
 *    them as the live preview, and the JVM test renders them — one code path for all three.
 *  - [spec] = the Notification.Builder flags: no group key (Android 16 force-groups «group without summary»), showWhen false,
 *    no future `when`, chronometer only when the user turns the timer on, colorized foreground-service card (colorized FGS
 *    notifications are exempt from Android 16 auto-grouping and survive a «clear all»).
 * Every text line is fitted: shrink to ≥ 82 %, then drop trailing «•» clauses, then cut at a word with «…» — never wider than the box.
 */
object Notif13 {
    // ------------------------------------------------------------------ settings
    val LAYOUTS = listOf("ساده", "با عدد بزرگ روز", "فشرده")
    val FONTS = listOf("فونت برنامه", "نسخ (شهرزاد)", "قلم گوشی")
    val SIZES = floatArrayOf(.85f, .92f, 1f, 1.1f, 1.2f, 1.3f)
    val SIZE_NAMES = listOf("خیلی کوچک", "کوچک", "معمولی", "بزرگ", "خیلی بزرگ", "درشت")
    val ALIGNS = listOf("راست", "وسط", "چپ")
    /** Card background (colorized). 0 = the system's own notification colour (not colorized). */
    val BGS = intArrayOf(0, 0xFF1F2152.toInt(), 0xFF14213D.toInt(), 0xFF0F3D3A.toInt(), 0xFF4A1D2F.toInt(), 0xFF1E1E22.toInt(), 0xFFF4ECD8.toInt(), 0xFFE9EEF8.toInt(), -1)
    /** #109: default = «پیش‌فرض گوشی» (0: no custom background, the shade's own surface + text colours). The old default 1 «نیلی شب»
     *  (the navy card) stays selectable; users still on it from the old default are migrated once (nt.bg.m109). */
    fun bgSetting(kv: KV): Int {
        if (!kv.bool("nt.bg.m109", false)) { if (kv.int("nt.bg", 1) == 1) kv.put("nt.bg", 0); kv.put("nt.bg.m109", true) }
        return kv.int("nt.bg", 0).coerceIn(0, BGS.size - 1)
    }
    val BG_NAMES = listOf("پیش‌فرض گوشی", "نیلی شب", "سرمه‌ای", "زمردی", "شرابی", "زغالی", "کرم روشن", "مه‌آبی روشن", "رنگ برنامه")

    class Cfg(val layout: Int, val font: Int, val k: Float, val align: Int, val bg: Int, val chrono: Boolean, val vcolors: Boolean, val verdict: Boolean,
              val prayers: Boolean, val moon: Boolean, val occasion: Boolean, val sun: Boolean, val personal: Boolean, val weekday: Boolean,
              val calJ: Boolean, val calH: Boolean, val calG: Boolean, val primary: Int, val holidayRed: Boolean, val fgs: Boolean)

    fun cfg(kv: KV): Cfg = Cfg(
        kv.int("nt.layout", 1).coerceIn(0, 2), kv.int("n12.font", 0).coerceIn(0, 2), kv.float("n12.size", 1f).coerceIn(.8f, 1.4f),
        kv.int("n12.align", 0).coerceIn(0, 2), bgSetting(kv), kv.bool("nt.chrono", false), kv.bool("nt.vcolors", true),
        kv.bool("nt.verdict", true), kv.bool("notif.prayerRow", true), kv.bool("notif.moon", true), kv.bool("notif.occasion", true),
        kv.bool("notif.sun", false), kv.bool("notif.countdown", true), kv.bool("notif.weekday", true),
        kv.bool("notif.cal.j", true), kv.bool("notif.cal.h", true), kv.bool("notif.cal.g", true), kv.int("notif.primary", 0).coerceIn(0, 2),
        kv.bool("notif.holidayRed", true), kv.bool("nt.fgs", false))

    /** Every key that changes what is posted. Part of the post signature → a changed setting can never be skipped as «same». */
    val KEYS = listOf("nt.layout", "n12.font", "n12.size", "n12.align", "nt.bg", "nt.chrono", "nt.vcolors", "nt.verdict", "notif.prayerRow", "notif.moon",
        "notif.occasion", "notif.sun", "notif.countdown", "notif.weekday", "notif.cal.j", "notif.cal.h", "notif.cal.g", "notif.primary", "notif.holidayRed",
        "nt.fgs", "ui.faDigits", "ui.digits", "terms.plain", "fmt.h12", "fmt.j", "fmt.h", "fmt.g", "fmt.wd", "notif.iconStyle", "notif.iconDigits", "notif.iconCal", "fmt.wdigits", "font.custom", "notif.tmrw", "notif.tmrwHour")   // #103: app font / notif digits re-post live
    fun sig(kv: KV): String = KEYS.joinToString(",") { it + "=" + (kv.raw(it) ?: "") }

    // ------------------------------------------------------------------ builder flags (bug 36)
    class Spec(val group: String?, val showWhen: Boolean, val usesChronometer: Boolean, val colorized: Boolean, val foreground: Boolean, val sortKey: String,
               val color: Int, val onlyAlertOnce: Boolean, val ongoing: Boolean)
    fun spec(kv: KV, now: Long): Spec { val c = cfg(kv); val col = bgColor(c, Theme.accent)
        return Spec(null, false, false, c.fgs && c.bg != 0, c.fgs, "0nojum.date", if (c.bg == 0) Theme.accent else col, true, true) }

    // ------------------------------------------------------------------ model
    /** q: 1 good (سعد), 0 neutral (ممتزج/میانه), -1 bad (نحس). */
    class Verdict(val label: String, val value: String, val q: Int)
    class Prayer(val label: String, val time: String, val ms: Long)
    class Model(val day: String, val title: String, val sub: String, val holiday: Boolean, val verdicts: List<Verdict>, val prayers: List<Prayer>, val next: Int,
                val nextLine: String, val nextMs: Long, val lines: List<Pair<String, Boolean>> /* text, holiday */, val moon: String)

    fun qOf(@Suppress("UNUSED_PARAMETER") s: String): Int = 0   // v12.2: no verdict colours (no sourced colour scale)
    /** «سعد بزرگ (بسیار خوش‌یمن)» → «سعد بزرگ»: the parenthesised gloss is dropped in the tight notification; nested parens never pile up. */
    fun shortQ(s: String): String { val t = Terms.plain(s).trim(); val i = t.indexOf(" ("); return (if (i > 0) t.substring(0, i) else t) }   // #133: one term everywhere — «ممتزج» (was rewritten to «خنثی» only here)

    fun build(kv: KV, t: TodayInfo, prayers: List<Triple<String, String, Long>>, now: Long, personal: String = ""): Model {
        val c = cfg(kv)
        val jal = DateFmt.j(t.jalali.y, t.jalali.m, t.jalali.d); val hij = DateFmt.h(t.hijri.y, t.hijri.m, t.hijri.d); val gre = DateFmt.g(t.gregorian.y, t.gregorian.m, t.gregorian.d)
        val on = listOf(c.calJ, c.calH, c.calG); var prim = c.primary; if (!on[prim]) prim = on.indexOfFirst { it }.let { if (it < 0) 0 else it }
        val cals = listOf(jal, hij, gre)
        val wd = if (c.weekday) Fa.weekdays[t.weekday.coerceIn(0, 6)] + " " else ""
        val title = DateFmt.digits(wd + cals[prim])
        val sub = DateFmt.digits((0..2).filter { it != prim && on[it] }.joinToString(" • ") { cals[it] })
        val day = DateFmt.digits(Fa.d(when (prim) { 1 -> t.hijri.d; 2 -> t.gregorian.d; else -> t.jalali.d }))
        val vs = ArrayList<Verdict>()
        if (c.verdict) {
            // v12.2: day = the Makarim keyword in the book's words (+ Bihar yearly nahs day); hour = planet name only. Neutral colour.
            if (t.saadNahsFa.isNotBlank() && t.saadNahsFa != "—") vs += Verdict("امروز (مکارم)", t.saadNahsFa.replace("مکارم: ", ""), 0)
            val h = t.planetaryHourFa
            if (h.isNotBlank() && h != "—") { val planet = Terms.plain(h.removePrefix("ساعت ").substringBefore(" · ")).let { val i = it.indexOf(" ("); if (i > 0) it.substring(0, i) else it }
                vs += Verdict("ساعت", planet, 0) }
        }
        val ps = if (c.prayers) prayers.map { Prayer(it.second, DateFmt.digits(fmtTime(it.third)), it.third) } else emptyList()
        val tgt = prayers.firstOrNull { it.third - now >= 30_000L }
        val next = if (tgt == null) -1 else ps.indexOfFirst { it.ms == tgt.third }
        val nextLine = if (tgt == null) "" else DateFmt.digits("بعدی: ${tgt.second} ساعت ${fmtTime(tgt.third)}")
        val lines = ArrayList<Pair<String, Boolean>>()
        val moon = if (c.moon) DateFmt.digits(Terms.plain("ماه در ${t.moonSignFa}" + (if (t.qamarDarAqrab && !Terms.on) " (قمر در عقرب)" else "") + " • ${t.moonPhaseName}") +
            " • " + Fa.d((t.moonIllum * 100).toInt().coerceIn(0, 100)) + "٪ روشن") else ""
        if (c.occasion) t.occasions.filter { it.kind != 3 }.take(3).forEach { lines += DateFmt.digits((if (it.holiday) "تعطیل: " else "") + it.title) to (it.holiday && c.holidayRed) }
        if (c.personal && personal.isNotEmpty()) lines += DateFmt.digits(personal) to false
        if (c.sun) lines += DateFmt.digits("طلوع ${hm(t.sunrise)} • ظهر ${hm(t.noon)} • غروب ${hm(t.sunset)}") to false
        return Model(day, title, sub, t.isHolidayToday && c.holidayRed, vs, ps, next, nextLine, tgt?.third ?: 0L, lines, moon)
    }
    /** Clock time of [ms] in the app zone. */
    @JvmStatic var zone: java.time.ZoneId = java.time.ZoneId.systemDefault()
    fun fmtTime(ms: Long): String { val z = java.time.Instant.ofEpochMilli(ms).atZone(zone); return DateFmt.time(z.hour, z.minute) }
    private fun hm(min: Int) = DateFmt.time((min / 60) % 24, min % 60)

    // ------------------------------------------------------------------ colours
    fun bgColor(c: Cfg, accent: Int): Int = when (val b = BGS[c.bg]) { -1 -> C.mix(accent, 0xFF101018.toInt(), .62f); else -> b }
    class Pal(val bg: Int, val fg: Int, val fg2: Int, val acc: Int, val good: Int, val neutral: Int, val bad: Int, val holiday: Int, val cell: Int, val dark: Boolean)
    /** [systemDark] is used only for bg 0 (the system draws the card). */
    fun pal(c: Cfg, systemDark: Boolean, accent: Int): Pal {
        val bg = if (c.bg == 0) (if (systemDark) 0xFF2A2A30.toInt() else 0xFFF7F6FB.toInt()) else bgColor(c, accent)
        val dark = C.lum(bg) < 0.35
        val fg = if (dark) 0xFFF4F2FA.toInt() else 0xFF1B1A22.toInt(); val fg2 = if (dark) 0xFFC6C3D6.toInt() else 0xFF4F4D5E.toInt()
        fun ok(c0: Int) = C.ensureContrast(c0, bg, 4.5)
        val acc = ok(if (dark) C.mix(accent, -1, .45f) else C.mix(accent, 0xFF000000.toInt(), .25f))
        // #106: verdict colours — سعد green, ممتزج/خنثی amber, نحس clearly red (was pale pink on the test phone dark shade)
        return Pal(bg, fg, ok(fg2), acc, ok(vText(1, dark)), ok(vText(0, dark)),
            ok(vText(-1, dark)), ok(if (dark) 0xFFFF8A80.toInt() else 0xFFC62828.toInt()), C.withA(fg, if (dark) 26 else 18), dark)
    }
    // ---- #106 verdict colours (shared by the date notification pills and the alert title / accent bar)
    const val NO_Q = 99
    /** Verdict of a text: -1 نحس, 1 سعد, 0 ممتزج/خنثی/میانه, [NO_Q] none. */
    fun verdictQ(@Suppress("UNUSED_PARAMETER") s: String): Int = NO_Q   // v12.2: verdict words are no longer colour-coded
    /** Solid fill (pill, accent bar) — saturated, identical on dark and light shades. */
    fun vSolid(@Suppress("UNUSED_PARAMETER") q: Int): Int = 0xFF4A5670.toInt()   // v12.2: one neutral pill colour
    /** Text drawn on [vSolid]. */
    fun vOn(@Suppress("UNUSED_PARAMETER") q: Int): Int = -1
    /** Verdict text colour on the shade background. */
    fun vText(q: Int, dark: Boolean): Int = when (q) { 1 -> if (dark) 0xFF5BD68A.toInt() else 0xFF1B7A45.toInt(); -1 -> if (dark) 0xFFFF6B5E.toInt() else 0xFFC62828.toInt(); else -> if (dark) 0xFFFFC14D.toInt() else 0xFF9A5B00.toInt() }
    /** The «·»/«•» clause of [s] that carries the verdict word (start, end) or null. */
    fun verdictSpan(s: String): IntRange? {
        val q = verdictQ(s); if (q == NO_Q) return null
        val word = when (q) { -1 -> "نحس"; 1 -> "سعد"; else -> listOf("ممتزج", "خنثی", "میانه").first { it in s } }
        val i = s.indexOf(word); val seps = charArrayOf('·', '•')
        val a = (s.lastIndexOfAny(seps, i).let { if (it < 0) 0 else it + 1 }).let { var k = it; while (k < i && s[k] == ' ') k++; k }
        val b = s.indexOfAny(seps, i).let { if (it < 0) s.length else it }.let { var k = it; while (k > i + word.length && s[k - 1] == ' ') k--; k }
        return a until b
    }
    private fun qOf(col: Int, p: Pal) = when (col) { p.good -> 1; p.bad -> -1; else -> 0 }
    fun qColor(p: Pal, c: Cfg, q: Int) = if (!c.vcolors) p.fg else when (q) { 1 -> p.good; -1 -> p.bad; else -> p.neutral }

    // ------------------------------------------------------------------ fonts (weights ≥ 12 are notification faces, independent of the in-app font & scale)
    fun wB(font: Int) = when (font) { 1 -> 14; 2 -> 16; else -> 1 }   // #103: 0 = app font (FontManager faces, live), not fixed Vazirmatn 13
    fun wR(font: Int) = when (font) { 1 -> 11; 2 -> 15; else -> 0 }
    /** Size in dp, neutralising the in-app «font.scale» that G2 backends apply (notifications follow the phone, not the app). */
    private fun sz(v: Float) = v / Theme.fontScale.coerceAtLeast(.5f)

    /** Fits [s] in [maxW]: shrink ≥ 82 %, then drop trailing «•» clauses, then cut at a word + «…». Returns (text, size). */
    fun fit(g: G2, s0: String, maxW: Float, size: Float, w: Int): Pair<String, Float> {
        var s = Fa.norm(s0); var z = size
        fun wd(x: String, zz: Float) = g.textWidth(x, sz(zz), w)
        while (z > size * .82f && wd(s, z) > maxW) z -= .25f
        while (wd(s, z) > maxW && s.contains(" • ")) s = s.substring(0, s.lastIndexOf(" • "))
        if (wd(s, z) > maxW) { var t = s; while (t.length > 2 && wd("$t…", z) > maxW) { val i = t.lastIndexOf(' '); t = if (i > 2) t.substring(0, i) else t.substring(0, t.length - 1) }; s = "$t…" }
        return s to z
    }
    private fun line(g: G2, s: String, x: Float, y: Float, maxW: Float, size: Float, color: Int, al: Int, w: Int): Float {
        val (t, z) = fit(g, s, maxW, size, w); g.text(t, x, y, sz(z), color, al, w); return z
    }
    private fun lh(size: Float) = size * 1.45f

    /** Collapsed body (≤ 44 dp so it fits the decorated collapsed row of Android 12+). [w] = available width in dp. Returns height. */
    fun paintCollapsed(g: G2, w: Float, c: Cfg, m: Model, p: Pal, draw: Boolean = true): Float {
        val k = c.k.coerceAtMost(1.2f); val H = 44f
        if (!draw) return H
        val al = when (c.align) { 1 -> 0; 2 -> -1; else -> 1 }
        var right = w; val numW = if (c.layout == 1) 40f else 0f
        if (c.layout == 1) { val (t, z) = fit(g, m.day, numW - 2f, 30f, wB(c.font)); g.text(t, w - numW / 2, H / 2 + 1f, sz(z), if (m.holiday) p.holiday else p.acc, 0, wB(c.font)); right = w - numW - 6f }
        // v12.0.17 #111: centre mode centres every line on the FULL card width; text width is kept symmetric around w/2 so the big number never shifts it
        if (c.align == 1 && c.layout == 1) right = w - 2f * (numW + 6f)
        fun ax() = when (c.align) { 1 -> w / 2; 2 -> 0f; else -> right }
        if (c.layout == 2) {
            val txt = m.title + (m.verdicts.firstOrNull()?.let { " • ${it.label}: ${it.value}" } ?: "")
            line(g, txt, ax(), H / 2, right, 14.5f * k, if (m.holiday) p.holiday else p.fg, al, wB(c.font)); return H
        }
        val tS = 14.5f * k; val bS = 12.5f * k
        val two = m.sub.isNotEmpty()
        val y1 = if (two) H / 2 - lh(bS) / 2 + 1f else H / 2; val y2 = y1 + lh(tS) / 2 + lh(bS) / 2 - 1f
        line(g, m.title, ax(), y1, right, tS, if (m.holiday) p.holiday else p.fg, al, wB(c.font))
        if (two) line(g, m.sub, ax(), y2, right, bS, p.fg2, al, wR(c.font))
        return H
    }

    /** Collapsed body of an ALERT (hour, qamar, adhan, reminder …): title + first line, app font, fitted — never system font, never overflow. */
    fun paintAlertCollapsed(g: G2, w: Float, title: String, sub: String, font: Int, k0: Float, align: Int, fg: Int, fg2: Int, acc: Int, vq: Int = NO_Q): Float {
        val k = k0.coerceAtMost(1.2f); val H = 44f; val al = when (align) { 1 -> 0; 2 -> -1; else -> 1 }; val ax = when (align) { 1 -> w / 2; 2 -> 0f; else -> w }
        val tS = 14f * k; val bS = 12.5f * k
        val y1 = if (sub.isEmpty()) H / 2 else H / 2 - lh(bS) / 2 + 1f; val y2 = y1 + lh(tS) / 2 + lh(bS) / 2 - 1f
        titleV(g, title, ax, y1, w, tS, fg, al, wB(font), vq)
        if (sub.isNotEmpty()) line(g, sub, ax, y2, w, bS, fg2, al, wR(font))
        return H
    }
    /** #106: title with its verdict clause in the verdict colour (RTL: the clause sits after = left of the head). */
    private fun titleV(g: G2, title: String, x: Float, y: Float, maxW: Float, size: Float, fg: Int, al: Int, wt: Int, vq: Int) {
        val r = if (vq == NO_Q) null else verdictSpan(title)
        if (r == null) { line(g, title, x, y, maxW, size, fg, al, wt); return }
        val dark = C.lum(fg) > .5
        val (t, z) = fit(g, title, maxW, size, wt)
        val tr = verdictSpan(t)
        if (tr == null || t.length != Fa.norm(title).length) { line(g, title, x, y, maxW, size, vText(vq, dark), al, wt); return }
        val a = t.substring(0, tr.first); val v = t.substring(tr.first, tr.last + 1); val b = t.substring(tr.last + 1)
        val ww = { s0: String -> if (s0.isEmpty()) 0f else g.textWidth(s0, sz(z), wt) }
        val tot = ww(a) + ww(v) + ww(b)
        var right = when (al) { 0 -> x + tot / 2; -1 -> x + tot; else -> x }
        if (a.isNotEmpty()) { g.text(a, right, y, sz(z), fg, 1, wt); right -= ww(a) }
        g.text(v, right, y, sz(z), vText(vq, dark), 1, wt); right -= ww(v)
        if (b.isNotEmpty()) g.text(b, right, y, sz(z), fg, 1, wt)
    }

    /** Expanded body (≤ 252 dp). Lines that do not fit are dropped from the bottom (lowest priority last). Returns the height used. */
    fun paintExpanded(g: G2, w: Float, c: Cfg, m: Model, p: Pal, draw: Boolean = true): Float {
        val k = c.k; val MAX = 250f; val al = when (c.align) { 1 -> 0; 2 -> -1; else -> 1 }
        val tS = 15.5f * k; val bS = 13f * k; val sS = 11.5f * k
        val big = c.layout == 1; val numW = if (big) 54f * minOf(k, 1.15f) else 0f
        var y = 2f
        // header: [big day number] title / sub
        val hdrH = maxOf(lh(tS) + (if (m.sub.isNotEmpty()) lh(bS) else 0f), if (big) 50f * minOf(k, 1.15f) else 0f)
        if (draw) {
            var right = w
            if (big) { val (t, z) = fit(g, m.day, numW - 4f, 40f * minOf(k, 1.15f), wB(c.font)); g.text(t, w - numW / 2, y + hdrH / 2 + 1f, sz(z), if (m.holiday) p.holiday else p.acc, 0, wB(c.font)); right = w - numW - 8f }
            if (big && c.align == 1) right = w - 2f * (numW + 8f)   // v12.0.17 #111: symmetric width, centred on full card width
            val ax = when (c.align) { 1 -> w / 2; 2 -> 0f; else -> right }
            val ty = y + (hdrH - lh(tS) - (if (m.sub.isNotEmpty()) lh(bS) else 0f)) / 2
            line(g, m.title, ax, ty + lh(tS) / 2, right, tS, if (m.holiday) p.holiday else p.fg, al, wB(c.font))
            if (m.sub.isNotEmpty()) line(g, m.sub, ax, ty + lh(tS) + lh(bS) / 2, right, bS, p.fg2, al, wR(c.font))
        }
        y += hdrH + 6f
        val ax = when (c.align) { 1 -> w / 2; 2 -> 0f; else -> w }
        // verdict pills (traditional reading) — coloured by quality, never red for neutral
        if (m.verdicts.isNotEmpty() && y + lh(sS) + 14f < MAX) {
            val ph = lh(sS) + 8f
            if (draw) {
                var x = w; val gap = 6f; val avail = w
                val pills = m.verdicts.map { v -> "${v.label}: ${v.value}" to qColor(p, c, v.q) }
                // v13: pills share the row by their natural width, so a long verdict is not cut while a short one keeps half the row
                val free = (avail - gap * (pills.size - 1)).coerceAtLeast(1f)
                val nat = pills.map { (txt, _) -> g.textWidth(Fa.norm(txt), sz(sS), wR(c.font)) + 26f }
                val tot = nat.sum().coerceAtLeast(1f)
                val widths = nat.map { (free * it / tot).coerceAtLeast(56f) }
                for ((i, pill) in pills.withIndex()) {
                    val (txt, col) = pill; val each = widths[i]
                    val (t, z) = fit(g, txt, each - 24f, sS, wR(c.font)); val tw = minOf(each, g.textWidth(t, sz(z), wR(c.font)) + 26f)
                    val x0 = when (c.align) { 2 -> w - x; else -> x - tw }
                    if (c.vcolors) { val q = qOf(col, p)   // #106: SOLID verdict pill (red / green / amber), white or dark text on it
                        g.rrect(x0, y, tw, ph, ph / 2, vSolid(q)); g.circle(x0 + tw - 10f, y + ph / 2, 3.5f, vOn(q)); g.text(t, x0 + tw - 17f, y + ph / 2, sz(z), vOn(q), 1, wR(c.font))
                    } else {
                    g.rrect(x0, y, tw, ph, ph / 2, C.withA(col, if (p.dark) 40 else 30))
                    g.circle(x0 + tw - 10f, y + ph / 2, 3.5f, col)
                    g.text(t, x0 + tw - 17f, y + ph / 2, sz(z), col, 1, wR(c.font)) }
                    x -= tw + gap }
            }
            y += ph + 2f
            if (draw) line(g, "مکارم الأخلاق ج۱ ص۴۷۴ · تفسیر سنتی — نه پیش‌بینی علمی", ax, y + lh(10f * k) / 2, w, 10f * k, p.fg2, al, wR(c.font))
            y += lh(10f * k) + 4f
        }
        // prayer cells (≤ 6 in one row; rows of 3 when the text is large)
        if (m.prayers.isNotEmpty()) {
            val n = m.prayers.size.coerceAtMost(6); val per = if (k >= 1.15f && n > 3) 3 else n; val rows = (n + per - 1) / per
            val cellH = lh(11f * k) + lh(13.5f * k) + 6f
            if (y + rows * (cellH + 4f) <= MAX) {
                if (draw) for (i in 0 until n) { val r = i / per; val cI = i % per; val cw = w / per
                    val cx = w - cw * (cI + .5f); val cy = y + r * (cellH + 4f); val hot = i == m.next
                    if (hot) g.rrect(cx - cw / 2 + 2f, cy, cw - 4f, cellH, 10f, C.withA(p.acc, if (p.dark) 46 else 30))
                    else g.rrect(cx - cw / 2 + 2f, cy, cw - 4f, cellH, 10f, p.cell)
                    line(g, m.prayers[i].label, cx, cy + 3f + lh(11f * k) / 2, cw - 8f, 11f * k, if (hot) p.acc else p.fg2, 0, wR(c.font))
                    line(g, m.prayers[i].time, cx, cy + 3f + lh(11f * k) + lh(13.5f * k) / 2, cw - 8f, 13.5f * k, if (hot) p.acc else p.fg, 0, wB(c.font)) }
                y += rows * (cellH + 4f) + 2f
            }
        }
        if (!c.chrono && m.nextLine.isNotEmpty() && y + lh(bS) <= MAX) { if (draw) line(g, m.nextLine, ax, y + lh(bS) / 2, w, bS, p.acc, al, wR(c.font)); y += lh(bS) }
        if (m.moon.isNotEmpty() && y + lh(bS) <= MAX) { if (draw) line(g, m.moon, ax, y + lh(bS) / 2, w, bS, p.fg2, al, wR(c.font)); y += lh(bS) }
        for ((txt, hol) in m.lines) { if (y + lh(bS) > MAX) break; if (draw) line(g, txt, ax, y + lh(bS) / 2, w, bS, if (hol) p.holiday else p.fg2, al, wR(c.font)); y += lh(bS) }
        return (y + 2f).coerceAtMost(MAX + 2f)
    }

    /** In-app preview: a phone-like card (header row like the system's, then the body) — the same painters the phone posts. */
    fun preview(g: G2, w: Float, c: Cfg, m: Model, p: Pal, expanded: Boolean, draw: Boolean = true): Float {
        val pad = 16f; val inner = w - pad * 2; val head = 26f
        val body = if (expanded) paintExpanded(g, inner, c, m, p, false) else paintCollapsed(g, inner - 34f, c, m, p, false)
        val h = head + body + 14f
        if (!draw) return h
        g.exact { e ->
            e.rrect(0f, 0f, w, h, 22f, p.bg)
            e.circle(w - pad - 7f, 15f, 7f, p.acc); e.text(Fa.norm(m.day), w - pad - 7f, 15f, sz(7f), p.bg, 0, 13)
            e.text(Fa.norm("تقویم نجومی"), w - pad - 20f, 15f, sz(11f), p.fg2, 1, 12)
            e.strokeCircle(pad + 9f, 15f, 8f, 1.2f, C.withA(p.fg2, 120)); e.line(pad + 6f, if (expanded) 17f else 13.5f, pad + 9f, if (expanded) 14f else 16.5f, 1.3f, p.fg2); e.line(pad + 9f, if (expanded) 14f else 16.5f, pad + 12f, if (expanded) 17f else 13.5f, 1.3f, p.fg2)
            e.save(); e.translate(pad + (if (expanded) 0f else 34f), head)
            if (expanded) paintExpanded(e, inner, c, m, p) else paintCollapsed(e, inner - 34f, c, m, p)
            e.restore()
        }
        return h
    }
}
