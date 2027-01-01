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
    /** v13.1.6 settings gate: the «اعلان‌بار» page's older rows (text size / alignment / style) drive the current renderer unless the
     *  newer per-renderer setting was chosen (they used to feed only the retired artwork paths, so they did nothing). */
    fun legacySize(kv: KV): Float = when (kv.int("notif.size", 1)) { 0 -> .9f; 2 -> 1.15f; 3 -> 1.3f; else -> 1f }
    /** 0 system text (default), 1 picture — «سبک اعلان» «طرح گرافیکی» (notif.mode2 = 2) selects the picture renderer when notif.render is unset. */
    @JvmStatic fun render(kv: KV): Int { migrate1317(kv); return kv.int("notif.render", if (kv.int("notif.mode2", 1) == 2) 1 else 0) }
    /** v13.1.7 one-time upgrade: a value of the older «اعلان‌بار» rows left over from an earlier version (notif.mode2 = 2 «طرح
     *  گرافیکی», or any stored notif.bg) must not switch an upgrading user to the picture notification or a coloured card on its
     *  own — the system-text notification with the phone's own background stays (notif.render = 0, nt.bg = 0 written explicitly).
     *  Choosing those rows again afterwards still works (the page clears the newer key, see PSettings2). Runs once (notif.m1317). */
    @JvmStatic fun migrate1317(kv: KV) {
        if (kv.bool("notif.m1317", false)) return
        val unset = Int.MIN_VALUE
        if (kv.int("notif.render", unset) == unset && kv.int("notif.mode2", unset) != unset) kv.put("notif.render", 0)
        if (kv.int("nt.bg", unset) == unset && kv.int("notif.bg", unset) != unset) kv.put("nt.bg", 0)
        kv.put("notif.m1317", true)
    }
    /** v8 merged card: everything lives in the date notification (n12.style 0 = standard renderer, or n8.mode 1 = merged). */
    @JvmStatic fun mergedCard(kv: KV): Boolean = kv.int("n12.style", 0) == 0 || kv.int("n8.mode", 1) == 1
    /** The user's own salawat recording (sal.file), or null when none is chosen / the file is gone (then only the text is posted). */
    @JvmStatic fun salawatFile(kv: KV): String? = kv.str("sal.file", "").takeIf { it.isNotEmpty() && java.io.File(it).exists() && kv.bool("sal.play", true) }
    /** Snoozed alerts «snooze.items»: one per line «atMs|nid|key|f0..f7» (fields %-escaped); parsed here so it is testable off-device. */
    class Snooze(val at: Long, val nid: Int, val key: String, val f: List<String>)
    private fun su(x: String) = x.replace("%0A", "\n").replace("%7C", "|").replace("%25", "%")
    @JvmStatic fun snoozes(kv: KV): List<Snooze> = kv.str("snooze.items", "").split('\n').filter { it.isNotBlank() }.mapNotNull { l -> val p = l.split('|')
        if (p.size < 11) null else Snooze(p[0].toLongOrNull() ?: return@mapNotNull null, p[1].toIntOrNull() ?: 0, su(p[2]), p.drop(3).map { su(it) }) }
    fun bgSetting(kv: KV): Int {
        migrate1317(kv)
        if (!kv.bool("nt.bg.m109", false)) { if (kv.int("nt.bg", -1) == 1) kv.put("nt.bg", 0); kv.put("nt.bg.m109", true) }
        // v13.1.6 settings gate: «پس‌زمینه» of the «اعلان‌بار» page (notif.bg: 0 system · 1 dark · 2 theme colour · 3 starry night) applies when nt.bg is unset
        val legacy = when (kv.int("notif.bg", -1)) { 1 -> 5; 2 -> BGS.size - 1; 3 -> 1; else -> 0 }
        return kv.int("nt.bg", legacy).coerceIn(0, BGS.size - 1)
    }
    val BG_NAMES = listOf("پیش‌فرض گوشی", "نیلی شب", "سرمه‌ای", "زمردی", "شرابی", "زغالی", "کرم روشن", "مه‌آبی روشن", "رنگ برنامه")

    class Cfg(val layout: Int, val font: Int, val k: Float, val align: Int, val bg: Int, val chrono: Boolean, val vcolors: Boolean, val verdict: Boolean,
              val prayers: Boolean, val moon: Boolean, val occasion: Boolean, val sun: Boolean, val personal: Boolean, val weekday: Boolean,
              val calJ: Boolean, val calH: Boolean, val calG: Boolean, val primary: Int, val holidayRed: Boolean, val fgs: Boolean,
              val src: Boolean = false, val nextLine: Boolean = false)

    fun cfg(kv: KV): Cfg = Cfg(
        kv.int("nt.layout", 1).coerceIn(0, 2), kv.int("n12.font", 0).coerceIn(0, 2), kv.float("n12.size", legacySize(kv)).coerceIn(.8f, 1.4f),
        kv.int("n12.align", kv.int("notif.align", 0)).coerceIn(0, 2), bgSetting(kv), kv.bool("nt.chrono", false), kv.bool("nt.vcolors", true),
        kv.bool("nt.verdict", false), kv.bool("notif.prayerRow", true), kv.bool("notif.moon", false), kv.bool("notif.occasion", true),
        kv.bool("notif.sun", false), kv.bool("notif.countdown", true), kv.bool("notif.weekday", true),
        kv.bool("notif.cal.j", true), kv.bool("notif.cal.h", true), kv.bool("notif.cal.g", true), kv.int("notif.primary", 0).coerceIn(0, 2),
        kv.bool("notif.holidayRed", true), kv.bool("nt.fgs", false), Sources.on(kv, "notif"), kv.bool("notif.nextLine", false))

    /** Every key that changes what is posted. Part of the post signature → a changed setting can never be skipped as «same». */
    val KEYS = listOf("notif.align", "notif.size", "notif.bg", "notif.mode2", "notif.render", "nt.layout", "n12.font", "n12.size", "n12.align", "nt.bg", "nt.chrono", "nt.vcolors", "nt.verdict", "notif.prayerRow", "notif.moon",
        "notif.occasion", "notif.sun", "notif.countdown", "notif.weekday", "notif.cal.j", "notif.cal.h", "notif.cal.g", "notif.primary", "notif.holidayRed",
        "nt.fgs", "ui.faDigits", "ui.digits", "terms.plain", "fmt.h12", "fmt.j", "fmt.h", "fmt.g", "fmt.wd", "notif.iconStyle", "notif.iconDigits", "notif.iconCal", "fmt.wdigits", "font.custom", "notif.tmrw", "notif.tmrwHour", "src.show", "src.notif", "notif.nextLine", "ui.simple")   // #103: app font / notif digits re-post live
    fun sig(kv: KV): String = KEYS.joinToString(",") { it + "=" + (kv.raw(it) ?: "") }

    // ------------------------------------------------------------------ builder flags (bug 36)
    class Spec(val group: String?, val showWhen: Boolean, val usesChronometer: Boolean, val colorized: Boolean, val foreground: Boolean, val sortKey: String,
               val color: Int, val onlyAlertOnce: Boolean, val ongoing: Boolean)
    fun spec(kv: KV, now: Long): Spec { val c = cfg(kv); val col = bgColor(c, NotifInk.of(false).primary)
        return Spec(null, false, false, c.fgs && c.bg != 0, c.fgs, "0nojum.date", if (c.bg == 0) NotifInk.of(false).primary else col, true, true) }   // 13.2.2: scheme accent (the system adapts the header tint per shade)

    // ------------------------------------------------------------------ model
    /** q: 1 good (سعد), 0 neutral (ممتزج/میانه), -1 bad (نحس). */
    class Verdict(val label: String, val value: String, val q: Int)
    class Prayer(val label: String, val time: String, val ms: Long)
    class Model(val day: String, val title: String, val sub: String, val holiday: Boolean, val verdicts: List<Verdict>, val prayers: List<Prayer>, val next: Int,
                val nextLine: String, val nextMs: Long, val lines: List<Pair<String, Boolean>> /* personal countdown, sun line */, val moon: String,
                /** 13.2.2: every occasion of the day (text, holiday colour) — drawn on their own lines, complete */
                val occ: List<Pair<String, Boolean>> = emptyList())

    fun qOf(@Suppress("UNUSED_PARAMETER") s: String): Int = 0   // v12.2: no verdict colours (no sourced colour scale)
    /** «سعد بزرگ (بسیار خوش‌یمن)» → «سعد بزرگ»: the parenthesised gloss is dropped in the tight notification; nested parens never pile up. */
    fun shortQ(s: String): String { val t = Terms.plain(s).trim(); val i = t.indexOf(" ("); return (if (i > 0) t.substring(0, i) else t) }   // #133: one term everywhere — «ممتزج» (was rewritten to «خنثی» only here)

    fun build(kv: KV, t: TodayInfo, prayers: List<Triple<String, String, Long>>, now: Long, personal: String = ""): Model {
        val c = cfg(kv)
        val jal = DateFmt.j(t.jalali.y, t.jalali.m, t.jalali.d); val hij = DateFmt.h(t.hijri.y, t.hijri.m, t.hijri.d); val gre = DateFmt.g(t.gregorian.y, t.gregorian.m, t.gregorian.d)
        val on = listOf(c.calJ, c.calH, c.calG); var prim = c.primary; if (!on[prim]) prim = on.indexOfFirst { it }.let { if (it < 0) 0 else it }
        val cals = listOf(jal, hij, gre)
        val wd = if (c.weekday) Fa.weekdays[t.weekday.coerceIn(0, 6)] + " " else ""
        // v13.1.2: each calendar's date is one unbreakable unit (never «۱۲ دسامبر» on one line and «۲۰۲۶» on the next)
        val title = DateFmt.digits(wd + NoBreak.protect(cals[prim]).replace(' ', NoBreak.NBSP))
        val sub = DateFmt.digits((0..2).filter { it != prim && on[it] }.joinToString(UiText.SEP) { cals[it].trim().replace(' ', NoBreak.NBSP) })   // 13.2.3: «،» — «•» beside digits read as «۰»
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
        // 13.2.3: «ماه در کژدم · هلال کاهنده، ۳۱٪ روشن» — no nested gloss, the Persian comma before the number
        val moon = if (c.moon) DateFmt.digits(DailyLines.moon(t, StdNotif.dayStart(t), zone) + UiText.SEP + Fa.d((t.moonIllum * 100).toInt().coerceIn(0, 100)) + "٪ روشن") else ""
        // 13.2.2: ALL occasions of the day, each its own item (no take(3), not glued to the sun line)
        val occ = if (c.occasion) OccLines.items(t.occasions).map { (txt, hol) -> DailyLines.occ(txt) to (hol && c.holidayRed) } else emptyList()
        if (c.personal && personal.isNotEmpty()) lines += DateFmt.digits(personal) to false
        if (c.sun) sunLine(t, ps.map { it.label }).takeIf { it.isNotEmpty() }?.let { lines += DateFmt.digits(it) to false }
        return Model(day, title, sub, DailyLines.red(t) && c.holidayRed, vs, ps, next, nextLine, tgt?.third ?: 0L, lines, moon, occ)
    }
    /** 13.2.2 (owner: «تکرار»): the sunrise / noon / sunset line keeps only the times the prayer row does not already show. */
    fun sunLine(t: TodayInfo, shown: List<String>): String {
        val all = listOf("طلوع" to t.sunrise, "ظهر" to t.noon, "غروب" to t.sunset).filter { it.second >= 0 && it.first !in shown }
        return all.joinToString(UiText.SEP) { "${it.first} ${hm(it.second)}" }
    }
    /** Clock time of [ms] in the app zone. */
    @JvmStatic var zone: java.time.ZoneId = java.time.ZoneId.systemDefault()
    fun fmtTime(ms: Long): String { val z = java.time.Instant.ofEpochMilli(ms).atZone(zone); return DateFmt.time(z.hour, z.minute) }
    private fun hm(min: Int) = DateFmt.time((min / 60) % 24, min % 60)

    // ------------------------------------------------------------------ colours
    fun bgColor(c: Cfg, accent: Int): Int = when (val b = BGS[c.bg]) { -1 -> C.mix(accent, 0xFF101018.toInt(), .62f); else -> b }
    /** [cell] = the current-prayer pill (primaryContainer), [onCell] = text on it (onPrimaryContainer). */
    class Pal(val bg: Int, val fg: Int, val fg2: Int, val acc: Int, val good: Int, val neutral: Int, val bad: Int, val holiday: Int, val cell: Int, val dark: Boolean,
              val onCell: Int = fg, val onAcc: Int = -1)
    /**
     * 13.2.2: colours of the picture notification from [NotifInk] (one M3 tonal scheme). [systemDark] = the SYSTEM notification night
     * mode at render time — never the app's own light/dark setting. [accent] is used only by the «رنگ برنامه» card colour (bgColor).
     * bg 0 («پیش‌فرض گوشی»): transparent bitmap on the shade → text must read on every reference shade of that mode.
     * A colorized card (bg ≠ 0) is its own background → the scheme of its darkness, checked against that card colour.
     */
    fun pal(c: Cfg, systemDark: Boolean, accent: Int): Pal {
        val cardBg = if (c.bg == 0) 0 else bgColor(c, accent)
        val dark = if (c.bg == 0) systemDark else C.lum(cardBg) < 0.35
        val k = if (c.bg == 0) NotifInk.of(dark) else NotifInk.of(dark, 0, intArrayOf(cardBg))
        val bg = if (c.bg == 0) NotifInk.refBg(dark) else cardBg
        val all = if (c.bg == 0) NotifInk.bgs(dark) else intArrayOf(cardBg)
        fun ok(c0: Int) = NotifInk.ensure(c0, all, NotifInk.TEXT_MIN, dark)
        return Pal(bg, k.onSurface, k.onSurfaceVariant, k.primary, ok(vText(1, dark)), ok(vText(0, dark)), ok(vText(-1, dark)), k.error, k.primaryContainer, dark, k.onPrimaryContainer, k.onPrimary)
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
        while (wd(s, z) > maxW && s.contains(UiText.SEP)) s = s.substring(0, s.lastIndexOf(UiText.SEP))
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
            val txt = m.title + (m.verdicts.firstOrNull()?.let { UiText.SEP + "${it.label}: ${it.value}" } ?: "")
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

    /** Expanded body (≤ 252 dp). v13.1 clean layout (real-phone review): header (big day number + date line + other calendars),
     *  ONE row of prayer times with the next one highlighted, ONE line of today's occasions. Secondary lines (traditional verdict
     *  pills, their source line, the next-prayer line, the Moon line) only when switched on in Settings (default off).
     *  Type sizes: title 16, sub 13, cell label 11.5, cell time 14, occasion 13 (× the notification size setting); 8 dp rhythm. */
    fun paintExpanded(g: G2, w: Float, c: Cfg, m: Model, p: Pal, draw: Boolean = true): Float {
        val k = c.k; val MAX = 250f; val al = when (c.align) { 1 -> 0; 2 -> -1; else -> 1 }
        val tS = 16f * k; val bS = 13f * k; val sS = 11.5f * k
        val big = c.layout == 1; val numW = if (big) 52f * minOf(k, 1.15f) else 0f
        var y = 4f
        val hdrH = maxOf(lh(tS) + (if (m.sub.isNotEmpty()) lh(bS) else 0f), if (big) 48f * minOf(k, 1.15f) else 0f)
        if (draw) {
            var right = w
            if (big) { val (t, z) = fit(g, m.day, numW - 4f, 40f * minOf(k, 1.15f), wB(c.font)); g.text(t, w - numW / 2, y + hdrH / 2 + 1f, sz(z), if (m.holiday) p.holiday else p.acc, 0, wB(c.font)); right = w - numW - 8f }
            if (big && c.align == 1) right = w - 2f * (numW + 8f)
            val ax = when (c.align) { 1 -> w / 2; 2 -> 0f; else -> right }
            val ty = y + (hdrH - lh(tS) - (if (m.sub.isNotEmpty()) lh(bS) else 0f)) / 2
            line(g, m.title, ax, ty + lh(tS) / 2, right, tS, if (m.holiday) p.holiday else p.fg, al, wB(c.font))
            if (m.sub.isNotEmpty()) line(g, m.sub, ax, ty + lh(tS) + lh(bS) / 2, right, bS, p.fg2, al, wR(c.font))
        }
        y += hdrH + 8f
        val ax = when (c.align) { 1 -> w / 2; 2 -> 0f; else -> w }
        // prayer times: one aligned row (equal columns), the next one on a tonal pill
        if (m.prayers.isNotEmpty()) {
            val n = m.prayers.size.coerceAtMost(6); val cellH = lh(sS) + lh(14f * k) + 4f
            // 13.2.2: at the large sizes the row splits in two (3 + 3) — unless that would leave the day's occasions incomplete
            var per = if (k >= 1.2f && n > 3) 3 else n
            if (per < n && m.occ.isNotEmpty()) { val fs = Theme.fontScale.coerceAtLeast(.5f); fun pitch(z: Float) = lh(z * fs)
                val need = OccLines.layout(g, m.occ, w, sz(bS), wR(c.font), Int.MAX_VALUE, (10f / bS).coerceAtMost(.9f), MAX - (y + 2 * (cellH + 4f) + 4f) - 3f * (m.occ.size - 1), ::pitch)
                if (!need.complete) per = n }
            val rows = (n + per - 1) / per
            if (y + rows * (cellH + 4f) <= MAX) {
                if (draw) { if (rows == 1) g.rect(0f, y - 4f, w, 1f, C.withA(p.fg2, 48))
                    for (i in 0 until n) { val r = i / per; val cI = i % per; val cw = w / per
                    val cx = w - cw * (cI + .5f); val cy = y + r * (cellH + 4f); val hot = i == m.next
                    if (hot) g.rrect(cx - cw / 2 + 2f, cy, cw - 4f, cellH, 12f, p.cell)   // 13.2.2: M3 primaryContainer pill, onPrimaryContainer text
                    line(g, m.prayers[i].label, cx, cy + 2f + lh(sS) / 2, cw - 6f, sS, if (hot) p.onCell else p.fg2, 0, wR(c.font))
                    line(g, m.prayers[i].time, cx, cy + 2f + lh(sS) + lh(14f * k) / 2, cw - 6f, 14f * k, if (hot) p.onCell else p.fg, 0, wB(c.font)) } }
                y += rows * (cellH + 4f) + 4f
            }
        }
        // 13.2.2 (owner: «مناسبت‌ها ناقص و تکه‌تکه»): occasions first, each on its own whole-word-wrapped line(s), never «•»-glued to the
        // sun line and never cut; the room left for them is what the 250 dp expanded view has after the prayer row and the personal / sun
        // lines (the optional next/verdict/moon lines only take what is left afterwards)
        val fixedH = m.lines.size * lh(bS)
        if (m.occ.isNotEmpty()) {
            val fs = Theme.fontScale.coerceAtLeast(.5f); fun pitch(z: Float) = lh(z * fs)   // drawn size z = dp size / fontScale (see sz)
            // room: everything below the prayer row; the personal / sun lines only get what the complete occasions leave. Type may
            // step down to 10 dp (long official titles reach ~150 characters; three of them must still fit the 252 dp expanded view)
            val minK = (10f / bS).coerceAtMost(.9f)
            var gapO = 3f; var room = MAX - y - gapO * (m.occ.size - 1)   // a little air between two occasions (dropped when it costs a line)
            var o = OccLines.layout(g, m.occ, w, sz(bS), wR(c.font), Int.MAX_VALUE, minK, (room - fixedH).coerceAtLeast(pitch(sz(bS) * minK)), ::pitch)
            if (!o.complete) o = OccLines.layout(g, m.occ, w, sz(bS), wR(c.font), Int.MAX_VALUE, minK, room, ::pitch)
            if (!o.complete) { gapO = 0f; room = MAX - y; o = OccLines.layout(g, m.occ, w, sz(bS), wR(c.font), Int.MAX_VALUE, minK, room, ::pitch) }
            if (draw) { var yy = y + pitch(o.size) / 2
                for ((li, l) in o.lines.withIndex()) { if (li > 0 && l.first) yy += gapO; g.text(l.text, ax, yy, o.size, if (l.holiday && !l.more) p.holiday else p.fg, al, wR(c.font)); yy += pitch(o.size) } }
            y += o.lines.size * pitch(o.size) + gapO * (o.lines.count { it.first } - 1).coerceAtLeast(0) + 2f
        }
        // personal countdown and the sun line (times not already in the prayer row): one line each
        for ((txt, _) in m.lines) if (y + lh(bS) <= MAX + 1f) { if (draw) line(g, txt, ax, y + lh(bS) / 2, w, bS, p.fg2, al, wR(c.font)); y += lh(bS) }
        if (c.nextLine && !c.chrono && m.nextLine.isNotEmpty() && (m.next < 0 || !c.prayers) && y + lh(bS) <= MAX) { if (draw) line(g, m.nextLine, ax, y + lh(bS) / 2, w, bS, p.acc, al, wR(c.font)); y += lh(bS) }   // 13.2.2: never repeats the highlighted cell
        // optional secondary lines
        if (c.verdict && m.verdicts.isNotEmpty() && y + lh(sS) + 8f < MAX) {
            val txt = m.verdicts.joinToString(UiText.SEP) { "${it.label}: ${it.value}" }
            if (draw) line(g, txt, ax, y + lh(sS) / 2, w, sS, p.fg2, al, wR(c.font)); y += lh(sS)
            if (c.src && y + lh(10f * k) < MAX) { if (draw) line(g, "مکارم الأخلاق، ج۱ ص۴۷۴ — باور سنتی", ax, y + lh(10f * k) / 2, w, 10f * k, p.fg2, al, wR(c.font)); y += lh(10f * k) }
        }
        if (c.moon && m.moon.isNotEmpty() && y + lh(sS) <= MAX) { if (draw) line(g, m.moon, ax, y + lh(sS) / 2, w, sS, p.fg2, al, wR(c.font)); y += lh(sS) }
        return (y + 4f).coerceAtMost(MAX + 2f)
    }

    /** In-app preview: a phone-like card (header row like the system's, then the body) — the same painters the phone posts. */
    fun preview(g: G2, w: Float, c: Cfg, m: Model, p: Pal, expanded: Boolean, draw: Boolean = true): Float {
        val pad = 16f; val inner = w - pad * 2; val head = 26f
        val body = if (expanded) paintExpanded(g, inner, c, m, p, false) else paintCollapsed(g, inner - 34f, c, m, p, false)
        val h = head + body + 14f
        if (!draw) return h
        g.exact { e ->
            e.rrect(0f, 0f, w, h, 22f, p.bg)
            e.circle(w - pad - 9f, 15f, 9.5f, p.acc); e.text(Fa.norm(m.day), w - pad - 9f, 15f, sz(9f), p.bg, 0, 13)   // v13.1.7: ≥ 9 dp digits (was 7)
            e.text(Fa.norm("تقویم نجومی"), w - pad - 24f, 15f, sz(11f), p.fg2, 1, 12)
            e.strokeCircle(pad + 9f, 15f, 8f, 1.2f, C.withA(p.fg2, 120)); e.line(pad + 6f, if (expanded) 17f else 13.5f, pad + 9f, if (expanded) 14f else 16.5f, 1.3f, p.fg2); e.line(pad + 9f, if (expanded) 14f else 16.5f, pad + 12f, if (expanded) 17f else 13.5f, 1.3f, p.fg2)
            e.save(); e.translate(pad + (if (expanded) 0f else 34f), head)
            if (expanded) paintExpanded(e, inner, c, m, p) else paintCollapsed(e, inner - 34f, c, m, p)
            e.restore()
        }
        return h
    }
}
