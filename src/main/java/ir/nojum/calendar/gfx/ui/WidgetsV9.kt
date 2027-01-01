package ir.nojum.calendar.gfx.ui

import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.gfx.data.TodayInfo
import kotlin.math.min

/**
 * v9 clean home-screen widgets (bitmap artwork, drawn with the app font). Colour schemes:
 * 0 light (white card), 1 dark (ink), 2 indigo (default), 3 transparent (text with shadow over the wallpaper).
 * The next prayer is highlighted in every prayer widget.
 */
object WidgetsV9 {
    class Kind(val id: String, val fa: String, val w: Int, val h: Int)
    val KINDS = listOf(
        Kind("prayer6", "تاریخ و اوقات شرعی (۶ ستونه)", 320, 120), Kind("prayer32", "اوقات شرعی (۳×۲)", 250, 170), Kind("pill", "تاریخ تک‌خطی", 260, 52),
        Kind("triple", "سه تقویم", 320, 120), Kind("month", "تقویم ماه", 300, 260), Kind("day", "روز بزرگ", 300, 90),
        Kind("next", "اذان بعدی", 200, 120), Kind("moon", "ماه امشب", 200, 120), Kind("zikr", "ذکر روز", 320, 70),
        Kind("events", "مناسبت‌های امروز", 300, 150), Kind("saad", "سعد و نحس و ساعت کواکب", 260, 110), Kind("week", "هفته", 320, 110))
    val SCHEMES = listOf("روشن", "تیره", "نیلی", "شفاف")

    class Pal(val bg: Int, val card: Int, val text: Int, val text2: Int, val accent: Int, val chip: Int, val onAccent: Int, val red: Int, val transparent: Boolean = false)
    /** v13: the light / dark / tinted widget schemes take the app's Material 3 roles (wallpaper colours on Android 12+). */
    private fun wc(c: Int) = if (c == Theme.ON_WHITE) -1 else c
    fun pal(scheme: Int, accent: Int = 0): Pal = if (Theme.clean && scheme != 3) M3.scheme(scheme == 0).let { m -> when (scheme) {
        0 -> Pal(wc(m.surfaceContainerLowest), wc(m.surfaceContainer), m.onSurface, m.onSurfaceVariant, if (accent != 0) accent else m.primary, wc(m.surfaceContainerHigh), wc(m.onPrimary), m.holiday)
        1 -> Pal(m.surfaceContainer, m.surfaceContainerHighest, m.onSurface, m.onSurfaceVariant, if (accent != 0) accent else m.primary, m.surfaceContainerHigh, m.onPrimary, m.holiday)
        else -> M3.scheme(true).let { l -> Pal(l.primary, 0x2EFFFFFF, -1, 0xD9FFFFFF.toInt(), wc(l.primaryFixed), 0x24FFFFFF, l.onPrimaryFixed, 0xFFFFB3B8.toInt()) } } }
    else when (scheme) {
        0 -> Pal(0xFFFFFFFF.toInt(), 0xFFF2F1FA.toInt(), 0xFF1A1D3D.toInt(), 0xFF5A5E80.toInt(), if (accent != 0) accent else Theme.CLEAN_INDIGO, 0xFFEEEDF8.toInt(), -1, 0xFFE0323F.toInt())
        1 -> Pal(0xFF16182A.toInt(), 0xFF22253A.toInt(), 0xFFF1F0FA.toInt(), 0xFFB5B8D6.toInt(), if (accent != 0) accent else Theme.CLEAN_INDIGO_DARK, 0xFF262A42.toInt(), 0xFF0E0F1A.toInt(), 0xFFFF6B78.toInt())
        3 -> Pal(0x00000000, 0x33FFFFFF, -1, 0xE6FFFFFF.toInt(), -1, 0x26FFFFFF, 0xFF1A1D3D.toInt(), 0xFFFF8A94.toInt(), true)
        else -> Pal(0xFF3446B4.toInt(), 0x2EFFFFFF, -1, 0xD9E8EBFF.toInt(), 0xFF1E9BE0.toInt(), 0x24FFFFFF, -1, 0xFFFF9AA2.toInt())
    }
    fun scheme(s: Settings) = s.kv.int("w9.scheme", 2)
    /** v12: palette from the per-widget style (colour mode, custom colour, background on/off). */
    fun pal(s: Settings): Pal {
        val acc = s.kv.int("w9.accent", 0)
        if (!WStyle.bg(s)) return pal(3, acc)
        return when (WStyle.colors(s, true)) { 0 -> pal(if (WStyle.sysNight) 1 else 0, acc); 1 -> pal(0, acc); 2 -> pal(1, acc); 3 -> pal(2, acc)
            else -> { val c = WStyle.custom(s) or 0xFF000000.toInt(); val light = WStyle.lum(c) > .45
                if (light) Pal(c, C.mix(c, 0xFF000000.toInt(), .06f), 0xFF1A1D3D.toInt(), 0xFF4A4E6A.toInt(), if (acc != 0) acc else 0xFF1A1D3D.toInt(), C.mix(c, 0xFF000000.toInt(), .07f), -1, 0xFFC62828.toInt())
                else Pal(c, 0x2EFFFFFF, -1, 0xD9FFFFFF.toInt(), if (acc != 0) acc else -1, 0x24FFFFFF, C.mix(c, 0xFF000000.toInt(), .2f), 0xFFFFB3B8.toInt()) } }
    }
    private val curS = ThreadLocal<Settings?>()

    private fun frame(g: G2, w: Float, h: Float, p: Pal, r: Float = 24f) {
        if (p.transparent) return
        val s = curS.get()
        if (s != null) { WStyle.frame(g, w, h, s, true, if (r >= h / 2 - 1f) 4 else 2); return }
        g.rrect(0f, 0f, w, h, r, p.bg)
        g.strokeRRect(1f, 1f, w - 2f, h - 2f, r, 2f, if (p.bg == -1) 0x143446B4 else 0x40FFFFFF)
    }
    /** Text-size multiplier from the per-widget «اندازه‌ی متن» setting. */
    private fun tk(): Float = curS.get()?.let { when (it.kv.int("widget.tsize", 1)) { 0 -> .9f; 2 -> 1.12f; 3 -> 1.25f; else -> 1f } } ?: 1f
    /** v13.1: never below 9 sp (field report: squashed, unreadable cells); text that still does not fit is shortened by the caller. */
    const val MIN_SP = 9f
    private fun tx(g: G2, p: Pal, s: String, x: Float, y: Float, size: Float, c: Int, a: Int, wt: Int, maxW: Float = 9999f) {
        var sz = maxOf(MIN_SP, size * tk()); while (sz > MIN_SP && g.textWidth(s, sz, wt) > maxW) sz -= .5f
        if (p.transparent) g.glowText(s, x, y, sz, c, 0xB0000000.toInt(), 5f, a, wt) else g.text(s, x, y, sz, c, a, wt)
    }
    /** Fits at [size] (after the text-size setting, floored at 9 sp) within [maxW]? */
    private fun fits(g: G2, s: String, size: Float, wt: Int, maxW: Float) = g.textWidth(s, maxOf(MIN_SP, size * tk()), wt) <= maxW
    /** First option that fits [maxW] at [size] (≥ 9 sp); the last option when none does (callers end with the shortest form). */
    private fun pick(g: G2, size: Float, wt: Int, maxW: Float, vararg o: String): String = o.firstOrNull { fits(g, it, size, wt, maxW) } ?: o.last()
    /** Line box of a text size (the glyph block a centred text occupies), used to stack lines without overlap. */
    private fun lh(size: Float) = maxOf(MIN_SP, size * tk()) * 1.3f
    /** Refresh button corner (top-left, 30 dp) — content never draws there while the button is shown (h ≥ [REFRESH_MIN_H]). */
    const val REFRESH_MIN_H = 72f
    private fun reserve(h: Float) = if (h >= REFRESH_MIN_H) 34f else 0f

    private fun nowMin(zone: String): Int { val z = WLegacy.zoneOf(zone); val n = ir.nojum.calendar.core.AppTime.zoned(System.currentTimeMillis(), z); return n.hour * 60 + n.minute }
    private val SHORT = listOf("صبح", "طلوع", "ظهر", "غروب", "مغرب", "نیمه‌شب شرعی")
    private fun numeric() = curS.get()?.kv?.int("widget.numeric", 0) == 1
    private fun line1(t: TodayInfo) = if (numeric()) "${Fa.weekdays[t.weekday]} ${WNum.j(t)}" else "${Fa.weekdays[t.weekday]} ${Fa.d(t.jalali.d)} ${Fa.months[t.jalali.m - 1]} ${Fa.d(t.jalali.y)}"
    private fun line2(t: TodayInfo) = if (numeric()) "${WNum.h(t)}   ${WNum.g(t)}" else "${Fa.d(t.hijri.d)} ${Fa.hMonths[t.hijri.m - 1]} ${Fa.d(t.hijri.y)}   ${Fa.d(t.gregorian.d)} ${Fa.gMonths[t.gregorian.m - 1]} ${Fa.d(t.gregorian.y)}"
    private fun next(t: TodayInfo, nm: Int): Int { for (i in 0 until min(6, t.prayer.size)) { val m = t.prayer[i].minutesOfDay.let { if (i == 5 && it < 720) it + 1440 else it }; if (m > nm) return i }; return 0 }

    fun paint(id: String, g: G2, w: Float, h: Float, s: Settings, t: TodayInfo, zone: String = WLegacy.zone(s).id) {
        val p = pal(s); curS.set(s)
        try { paint0(id, g, w, h, p, t, zone) } finally { curS.set(null) }
    }
    private fun paint0(id: String, g: G2, w: Float, h: Float, p: Pal, t: TodayInfo, zone: String) {
        when (id) {
            "prayer6" -> prayer6(g, w, h, p, t, zone)
            "prayer32" -> prayer32(g, w, h, p, t, zone)
            "pill" -> { frame(g, w, h, p, h / 2); tx(g, p, line1(t), w / 2, h / 2, min(18f, h * .36f), if (t.isHolidayToday) p.red else p.text, 0, 2, w - 24f - 2 * reserve(h)) }
            "triple" -> triple(g, w, h, p, t)
            "month" -> month(g, w, h, p, t)
            "day" -> day(g, w, h, p, t)
            "next" -> nextW(g, w, h, p, t, zone)
            "moon" -> moonW(g, w, h, p, t)
            "zikr" -> { frame(g, w, h, p, h / 2); val ls = minOf(11.5f, h * .17f); val zs = minOf(15f, h * .24f); val r = reserve(h)
                if (h >= 48f && lh(ls) + lh(zs) <= h - 8f) { val top = (h - lh(ls) - lh(zs)) / 2
                    tx(g, p, "ذکر روز ${Fa.weekdays[t.weekday]}", w - 18f, top + lh(ls) / 2, ls, p.text2, 1, 1, w - 36f - r); tx(g, p, Zikr.DAYS[t.weekday], w - 18f, top + lh(ls) + lh(zs) / 2, zs, p.text, 1, 2, w - 36f - r) }
                else tx(g, p, Zikr.DAYS[t.weekday], w - 18f, h / 2, minOf(14f, h * .45f), p.text, 1, 2, w - 36f) }
            "events" -> events(g, w, h, p, t)
            "saad" -> saad(g, w, h, p, t)
            "week" -> week(g, w, h, p, t)
            else -> prayer6(g, w, h, p, t, zone)
        }
    }

    private fun header(g: G2, w: Float, p: Pal, t: TodayInfo, y: Float, lines: Int = 2) {
        val mw = w - 32f - reserve(999f)
        tx(g, p, line1(t), w - 16f, y, 17f, if (t.isHolidayToday) p.red else p.text, 1, 2, mw)
        if (lines >= 2) tx(g, p, line2(t), w - 16f, y + 24f, 12f, p.text2, 1, 1, mw)
    }
    /** v13.1 responsive header: 2 lines (≥ [h2]), 1 line (≥ [h1]) or none; returns the y where the content below may start. */
    private fun hdr(g: G2, w: Float, h: Float, p: Pal, t: TodayInfo, h2: Float, h1: Float): Float = when {
        h >= h2 -> { header(g, w, p, t, 22f, 2); g.rect(16f, 58f, w - 32f, 1f, if (p.bg == -1) 0x1A1A1D3D else 0x33FFFFFF); 64f }
        h >= h1 -> { header(g, w, p, t, 20f, 1); 38f }
        else -> 8f }
    /** One prayer cell: name over time when the cell is tall enough, else «name time» on one line, else the time only. Never overlaps. */
    private fun cell(g: G2, p: Pal, name: String, time: String, x: Float, y: Float, cw: Float, ch: Float, on: Boolean) {
        g.rrect(x, y, cw, ch, minOf(12f, ch / 2), if (on) p.accent else p.chip)
        val c1 = if (on) p.onAccent else p.text2; val c2 = if (on) p.onAccent else p.text; val iw = cw - 6f
        val ts = minOf(15f, ch * .34f); val ns = minOf(12f, ch * .27f)
        if (ch >= 34f && lh(ts) + lh(ns) <= ch - 4f) { val top = y + (ch - lh(ts) - lh(ns)) / 2
            tx(g, p, name, x + cw / 2, top + lh(ns) / 2, ns, c1, 0, 1, iw); tx(g, p, time, x + cw / 2, top + lh(ns) + lh(ts) / 2, ts, c2, 0, 2, iw); return }
        val s1 = minOf(13f, ch * .5f); val one = "$name $time"
        if (fits(g, one, s1, 2, iw)) { tx(g, p, one, x + cw / 2, y + ch / 2, s1, c2, 0, 2, iw); return }
        tx(g, p, time, x + cw / 2, y + ch / 2, minOf(14f, ch * .55f), c2, 0, 2, iw)
    }
    /** The six prayer times in the area (x0..x0+aw, y0..y0+ah): 3×2 when both rows stay readable (stacked cells), else 6×1, else
     *  3×2 single-line cells. [prefer6] puts the 6-column row first (the «۶ ستونه» design). */
    private fun prayers(g: G2, p: Pal, t: TodayInfo, zone: String, x0: Float, y0: Float, aw: Float, ah: Float, prefer6: Boolean) {
        val n = next(t, nowMin(zone)); val gap = 5f
        val ch2 = (ah - gap) / 2; val ch1 = ah
        val cols = when { prefer6 && (aw - 5 * gap) / 6 >= 44f -> 6; !prefer6 && ch2 >= 34f -> 3; (aw - 5 * gap) / 6 >= 44f && ch1 >= 30f -> 6; else -> 3 }
        val rows = 6 / cols; val cw = (aw - gap * (cols - 1)) / cols; val ch = (ah - gap * (rows - 1)) / rows
        for (i in 0 until 6) { val r = i / cols; val c = i % cols
            cell(g, p, SHORT[i], minToFa(t.prayer.getOrNull(i)?.minutesOfDay ?: -1), x0 + aw - (c + 1) * cw - c * gap, y0 + r * (ch + gap), cw, ch, i == n) }
    }
    private fun prayer6(g: G2, w: Float, h: Float, p: Pal, t: TodayInfo, zone: String) {
        frame(g, w, h, p); val y = hdr(g, w, h, p, t, 116f, REFRESH_MIN_H)
        prayers(g, p, t, zone, 12f, y, w - 24f, h - y - 8f, true)
    }
    private fun prayer32(g: G2, w: Float, h: Float, p: Pal, t: TodayInfo, zone: String) {
        frame(g, w, h, p); val y = hdr(g, w, h, p, t, 150f, REFRESH_MIN_H)
        prayers(g, p, t, zone, 12f, y, w - 24f, h - y - 8f, false)
    }
    /** v13.1 responsive: 4 lines in a tall cell, «day / month» in a medium one, one line «۳۰ آذر» when short. */
    private fun triple(g: G2, w: Float, h: Float, p: Pal, t: TodayInfo) {
        frame(g, w, h, p); val gap = 8f; val top = 10f; val cw = (w - 32f - gap * 2) / 3; val ch = h - 20f   // 13.2.1: M3 16 dp padding / 8 dp gap
        val data = listOf(Triple("شمسی", t.jalali, Fa.months[t.jalali.m - 1]), Triple("قمری", t.hijri, Fa.hMonths[t.hijri.m - 1]), Triple("میلادی", t.gregorian, Fa.gMonths[t.gregorian.m - 1]))
        for ((i, d) in data.withIndex()) { val x = w - 16f - (i + 1) * cw - i * gap; val cx = x + cw / 2; val iw = cw - 8f
            g.rrect(x, top, cw, ch, WStyle.innerR(ch), p.card)
            val lc = p.accent.takeIf { !p.transparent && p.bg == -1 } ?: p.text2; val nc = if (p.bg == -1) p.accent else p.text
            val big = minOf(30f, ch * .26f); val sizes = floatArrayOf(10.5f, big, 12.5f, 11f)
            if (ch >= 84f && sizes.sumOf { lh(it).toDouble() } <= ch - 6f) { var y = top + (ch - sizes.sumOf { lh(it).toDouble() }.toFloat()) / 2
                val txts = listOf(d.first, Fa.d(d.second.d), d.third, Fa.d(d.second.y)); val cols = intArrayOf(lc, nc, p.text, p.text2); val wts = intArrayOf(2, 2, 2, 1)
                for (k in 0..3) { tx(g, p, txts[k], cx, y + lh(sizes[k]) / 2, sizes[k], cols[k], 0, wts[k], iw); y += lh(sizes[k]) } }
            else if (ch >= 40f) { val b2 = minOf(24f, ch * .38f); val m2 = minOf(12f, ch * .22f); val y = top + (ch - lh(b2) - lh(m2)) / 2
                tx(g, p, Fa.d(d.second.d), cx, y + lh(b2) / 2, b2, nc, 0, 2, iw); tx(g, p, d.third, cx, y + lh(b2) + lh(m2) / 2, m2, p.text, 0, 1, iw) }
            else tx(g, p, "${Fa.d(d.second.d)} ${d.third}", cx, top + ch / 2, minOf(13f, ch * .5f), nc, 0, 2, iw) }
    }
    /** v12 responsive «روز بزرگ»: the day tile is sized from BOTH sides of the cell (it was h − 20 → wider than a narrow cell,
     *  which pushed the tile and the text panel off the left edge — screenshot 1000005360). Wide cells: tile + text side by side;
     *  tall/narrow cells: tile on top, text below; tiny cells: the number only. */
    /** 13.2.1: M3 Expressive date badge — the 12-lobe «cookie» (scalloped) shape; a holiday gets the soft burst. */
    private fun badge(g: G2, cx: Float, cy: Float, r: Float, c: Int, holiday: Boolean) = g.fillPath(Shapes.path(if (holiday) "softburst" else "cookie12", cx, cy, r), c)
    private fun day(g: G2, w: Float, h: Float, p: Pal, t: TodayInfo) {
        frame(g, w, h, p)
        val numC = if (t.isHolidayToday) 0xFFE0323F.toInt() else if (p.bg == -1) p.accent else 0xFF3446B4.toInt()
        val tileC = if (p.bg == -1) p.card else -1
        val l2 = "${Fa.d(t.gregorian.d)} ${Fa.gMonths[t.gregorian.m - 1]} ${Fa.d(t.gregorian.y)} • ${Fa.d(t.hijri.d)} ${Fa.hMonths[t.hijri.m - 1]} ${Fa.d(t.hijri.y)}"
        val wide = w >= h * 1.9f
        if (wide) {
            val sq = min(h - 20f, w * .38f); val ty = (h - sq) / 2
            badge(g, w - 10f - sq / 2, h / 2, sq / 2, tileC, t.isHolidayToday)
            tx(g, p, Fa.d(t.jalali.d), w - 10f - sq / 2, h / 2, sq * .52f, numC, 0, 2, sq * .7f)
            val bx = 10f + reserve(h); val bw = w - sq - 28f - reserve(h)
            if (bw > 40f) { g.rrect(bx, ty, bw, sq, WStyle.innerR(sq), p.chip); val a1 = min(15f, sq * .22f); val a2 = min(11.5f, sq * .17f)
                val gl = "${Fa.d(t.gregorian.d)} ${Fa.gMonths[t.gregorian.m - 1]}"; val l1 = pick(g, a1, 2, bw - 10f, line1(t), "${Fa.weekdays[t.weekday]} ${Fa.d(t.jalali.d)} ${Fa.months[t.jalali.m - 1]}", Fa.weekdays[t.weekday])
                if (sq >= 50f && lh(a1) + lh(a2) <= sq - 6f) { val y = ty + (sq - lh(a1) - lh(a2)) / 2
                    tx(g, p, l1, bx + bw / 2, y + lh(a1) / 2, a1, p.text, 0, 2, bw - 10f)
                    val l3 = pick(g, a2, 1, bw - 10f, l2, gl, ""); if (l3.isNotEmpty() && fits(g, l3, a2, 1, bw - 10f)) tx(g, p, l3, bx + bw / 2, y + lh(a1) + lh(a2) / 2, a2, p.text2, 0, 1, bw - 10f) }
                else tx(g, p, l1, bx + bw / 2, ty + sq / 2, a1, p.text, 0, 2, bw - 10f) }
        } else {
            val textH = if (h > 150f) 52f else 0f
            val sq = min(w - 20f, h - 20f - textH)
            val sx = (w - sq) / 2; val sy = 10f + (h - 20f - textH - sq) / 2
            badge(g, sx + sq / 2, sy + sq / 2, sq / 2, tileC, t.isHolidayToday)
            tx(g, p, Fa.d(t.jalali.d), w / 2, sy + sq * .44f, sq * .5f, numC, 0, 2, sq - 10f)
            tx(g, p, Fa.months[t.jalali.m - 1], w / 2, sy + sq * .78f, sq * .13f, numC, 0, 1, sq * .6f)
            if (textH > 0f) { tx(g, p, line1(t), w / 2, h - 10f - textH * .66f, 14f, p.text, 0, 2, w - 20f); tx(g, p, l2, w / 2, h - 10f - textH * .2f, 11f, p.text2, 0, 1, w - 20f) }
        }
    }
    private fun nextW(g: G2, w: Float, h: Float, p: Pal, t: TodayInfo, zone: String) {
        frame(g, w, h, p); val nm = nowMin(zone); val n = next(t, nm); val m = t.prayer.getOrNull(n)?.minutesOfDay ?: -1
        var d = m - nm; if (d < 0) d += 1440
        val name = t.prayer.getOrNull(n)?.name ?: ""; val left = "${if (d >= 60) "${Fa.d(d / 60)} ساعت و " else ""}${Fa.d(d % 60)} دقیقه مانده"
        val tc = p.accent.takeIf { p.bg == -1 } ?: p.text; val r = reserve(h)
        val s1 = 11.5f; val s2 = minOf(17f, h * .2f); val s3 = 12.5f
        if (h >= 90f && lh(s1) + lh(s2) + lh(s3) <= h - 16f) { var y = (h - lh(s1) - lh(s2) - lh(s3)) / 2
            tx(g, p, "اذان بعدی", w - 14f, y + lh(s1) / 2, s1, p.text2, 1, 1, w - 28f - r); y += lh(s1)
            tx(g, p, name, w - 14f, y + lh(s2) / 2, s2, p.text, 1, 2, (w - 28f) * .6f); tx(g, p, minToFa(m), 14f, y + lh(s2) / 2, s2, tc, -1, 2, (w - 28f) * .38f); y += lh(s2)
            tx(g, p, left, w - 14f, y + lh(s3) / 2, s3, p.text2, 1, 1, w - 28f) }
        else if (h >= 44f) { val a1 = minOf(15f, h * .3f); val a2 = minOf(11.5f, h * .22f); val y = (h - lh(a1) - lh(a2)) / 2
            tx(g, p, "$name ${minToFa(m)}", w - 14f, y + lh(a1) / 2, a1, p.text, 1, 2, w - 28f - r); tx(g, p, left, w - 14f, y + lh(a1) + lh(a2) / 2, a2, p.text2, 1, 1, w - 28f) }
        else tx(g, p, "$name ${minToFa(m)} · $left", w / 2, h / 2, minOf(13f, h * .45f), p.text, 0, 2, w - 24f)
    }
    private fun moonW(g: G2, w: Float, h: Float, p: Pal, t: TodayInfo) {
        frame(g, w, h, p); val pr = minOf(h * .3f, w * .2f); val px = pr + 14f
        g.planet("tex/moon.webp", px, h / 2, pr, if (t.moonWaxing) 0f else 180f, t.moonIllum.toFloat())
        val tw = w - px - pr - 26f; val r = reserve(h); val pct = "${Fa.d((t.moonIllum * 100).toInt())}٪"
        val sign = if (t.qamarDarAqrab) "قمر در عقرب" else "ماه در ${t.moonSignFa}"; val sc = if (t.qamarDarAqrab) p.red else p.text2
        val s1 = minOf(22f, h * .2f); val s2 = 12.5f; val s3 = 12f
        if (h >= 96f && lh(s1) + lh(s2) + lh(s3) <= h - 12f) { var y = (h - lh(s1) - lh(s2) - lh(s3)) / 2
            tx(g, p, pct, w - 14f, y + lh(s1) / 2, s1, p.text, 1, 2, tw); y += lh(s1); tx(g, p, t.moonPhaseName, w - 14f, y + lh(s2) / 2, s2, p.text2, 1, 1, tw); y += lh(s2)
            tx(g, p, sign, w - 14f, y + lh(s3) / 2, s3, sc, 1, 1, tw) }
        else if (h >= 44f) { val a1 = minOf(16f, h * .3f); val a2 = minOf(11.5f, h * .22f); val y = (h - lh(a1) - lh(a2)) / 2
            tx(g, p, pick(g, a1, 2, tw, "$pct · ${t.moonPhaseName}", pct), w - 14f, y + lh(a1) / 2, a1, p.text, 1, 2, tw); tx(g, p, sign, w - 14f, y + lh(a1) + lh(a2) / 2, a2, sc, 1, 1, tw) }
        else { val z = minOf(13f, h * .45f); tx(g, p, pick(g, z, 2, tw, "$pct · $sign", "$pct · ${t.moonPhaseName}", pct), w - 14f, h / 2, z, p.text, 1, 2, tw) }
        if (r > 0f && px - pr < r) Unit   // the Moon sits under the refresh corner only on tiny widgets (no refresh button there)
    }
    private fun events(g: G2, w: Float, h: Float, p: Pal, t: TodayInfo) {
        frame(g, w, h, p); val r = reserve(h)
        // 13.2.2: every occasion, complete, on its own whole-word-wrapped lines (smaller type before anything is left out; the rest is
        // then named «… و n مناسبت دیگر»); holidays in the holiday red, others in the secondary (on-surface-variant) ink
        val occ = OccLines.items(t.occasions, withAstro = true)
        if (h < 60f) { val z = maxOf(MIN_SP, minOf(13f, h * .4f) * tk()); val o = occ.firstOrNull()
            tx(g, p, if (o == null) line1(t) else OccLines.oneLine(g, occ, w - 28f, z, 2), w - 14f, h / 2, minOf(13f, h * .4f), if (o?.second == true || (o == null && t.isHolidayToday)) p.red else p.text, 1, 2, w - 28f); return }
        tx(g, p, line1(t), w - 14f, 22f, minOf(15f, h * .2f), if (t.isHolidayToday) p.red else p.text, 1, 2, w - 28f - r)
        val y = 38f
        if (occ.isEmpty()) { tx(g, p, "مناسبتی ثبت نشده است", w - 14f, y + 10f, 12f, p.text2, 1, 0, w - 28f); return }
        OccLines.block(g, occ, w - 14f, y, w - 28f, h - y - 8f, maxOf(MIN_SP, 12.5f * tk()), p.text2, p.red, 1, 3f, MIN_SP / maxOf(MIN_SP, 12.5f * tk())) { s0, x, yy, z, c ->
            if (p.transparent) g.glowText(s0, x, yy, z, c, 0xB0000000.toInt(), 5f, 1, 1) else g.text(s0, x, yy, z, c, 1, 1) }
    }
    private fun saad(g: G2, w: Float, h: Float, p: Pal, t: TodayInfo) {
        frame(g, w, h, p); val r = reserve(h); val v = t.saadNahsFa.ifEmpty { "—" }
        // 13.2.1: the sourced label (SaadRules: سعد / نحس / عادی) leads the line; نحس in the error role, سعد in a green tone
        val vc = when { v.startsWith("نحس") -> p.red; v.startsWith("سعد") -> if (p.bg == -1 || WStyle.lum(p.bg) > .45) 0xFF1B7F3B.toInt() else 0xFF8BE0A8.toInt(); else -> p.text }
        val s1 = 12f; val s2 = minOf(17f, h * .2f); val s3 = 12f
        if (h >= 96f && lh(s1) + lh(s2) + lh(s3) <= h - 12f) { var y = (h - lh(s1) - lh(s2) - lh(s3)) / 2
            tx(g, p, "سعد و نحس امروز · تفسیر سنتی", w - 14f, y + lh(s1) / 2, s1, p.text2, 1, 1, w - 28f - r); y += lh(s1)
            tx(g, p, v, w - 14f, y + lh(s2) / 2, s2, vc, 1, 2, w - 28f); y += lh(s2)
            tx(g, p, t.planetaryHourFa, w - 14f, y + lh(s3) / 2, s3, p.text2, 1, 1, w - 28f) }
        else if (h >= 44f) { val a1 = minOf(11f, h * .2f); val a2 = minOf(15f, h * .3f); val y = (h - lh(a1) - lh(a2)) / 2
            tx(g, p, "سعد و نحس · تفسیر سنتی", w - 14f, y + lh(a1) / 2, a1, p.text2, 1, 1, w - 28f - r); tx(g, p, v, w - 14f, y + lh(a1) + lh(a2) / 2, a2, vc, 1, 2, w - 28f) }
        else tx(g, p, v, w - 14f, h / 2, minOf(13f, h * .45f), vc, 1, 2, w - 28f)
    }
    private fun week(g: G2, w: Float, h: Float, p: Pal, t: TodayInfo) {
        frame(g, w, h, p); val gap = 4f; val rs = reserve(h); val cw = (w - 20f - rs - gap * 6) / 7; val ch = h - 20f
        val today = Jal.jdn(t)
        val start = today - t.weekday
        for (i in 0 until 7) { val j = start + i; val x = w - 10f - (i + 1) * cw - i * gap; val on = j == today; val cx = x + cw / 2
            val jd = ir.nojum.calendar.cal.Jalali.fromJdn(j)
            g.rrect(x, 10f, cw, ch, minOf(12f, cw / 2), if (on) p.accent else p.chip)
            val cl = if (on) p.onAccent else if (i == 6) p.red else p.text2; val cn = if (on) p.onAccent else if (i == 6) p.red else p.text
            val a = 11f; val b = minOf(17f, ch * .3f); val c = 9.5f; val gd = CalMath.jdnToGregorian(j)[2]
            if (ch >= 56f && lh(a) + lh(b) + lh(c) <= ch - 4f) { var y = 10f + (ch - lh(a) - lh(b) - lh(c)) / 2
                tx(g, p, Fa.weekdays[i].take(1), cx, y + lh(a) / 2, a, cl, 0, 1, cw - 2f); y += lh(a); tx(g, p, Fa.d(jd.day), cx, y + lh(b) / 2, b, cn, 0, 2, cw - 2f); y += lh(b)
                tx(g, p, Fa.d(gd), cx, y + lh(c) / 2, c, if (on) p.onAccent else p.text2, 0, 0, cw - 2f) }
            else if (ch >= 30f) { val b2 = minOf(15f, ch * .4f); val a2 = minOf(10f, ch * .26f); val y = 10f + (ch - lh(a2) - lh(b2)) / 2
                tx(g, p, Fa.weekdays[i].take(1), cx, y + lh(a2) / 2, a2, cl, 0, 1, cw - 2f); tx(g, p, Fa.d(jd.day), cx, y + lh(a2) + lh(b2) / 2, b2, cn, 0, 2, cw - 2f) }
            else tx(g, p, Fa.d(jd.day), cx, 10f + ch / 2, minOf(13f, ch * .55f), cn, 0, 2, cw - 2f) }
    }
    /** v13.1: the month grid only where its rows stay ≥ 14 dp (smaller → the week strip, same data the user can read). */
    private fun month(g: G2, w: Float, h: Float, p: Pal, t: TodayInfo) {
        val J = ir.nojum.calendar.cal.Jalali
        val start = J.toJdn(t.jalali.y, t.jalali.m, 1); val len = J.monthLength(t.jalali.y, t.jalali.m); val first = CalMath.weekdaySat0(start)
        val rows = (first + len + 6) / 7; val top = 40f; val rh = (h - top - 22f) / rows
        if (rh < 14f) { week(g, w, h, p, t); return }
        frame(g, w, h, p); val r = reserve(h)
        tx(g, p, "${Fa.months[t.jalali.m - 1]} ${Fa.d(t.jalali.y)}", w - 14f, 20f, 15f, p.text, 1, 2, w * .55f)
        tx(g, p, "${Fa.hMonths[t.hijri.m - 1]} • ${Fa.gMonths[t.gregorian.m - 1]}", 14f + r, 20f, 10.5f, p.text2, -1, 1, w * .4f - r)
        val cw = (w - 16f) / 7; val fs = minOf(12.5f, rh * .62f, cw * .45f)
        for (i in 0 until 7) tx(g, p, Fa.weekdays[i].take(1), w - 8f - (i + .5f) * cw, top, minOf(10.5f, fs), if (i == 6) p.red else p.text2, 0, 1, cw - 2f)
        for (d in 1..len) { val idx = first + d - 1; val cx = w - 8f - (idx % 7 + .5f) * cw; val cy = top + 16f + (idx / 7) * rh + rh / 2
            val on = d == t.jalali.d
            if (on) g.circle(cx, cy, min(rh, cw) * .46f, p.accent)
            tx(g, p, Fa.d(d), cx, cy, fs, if (on) p.onAccent else if (idx % 7 == 6) p.red else p.text, 0, if (on) 2 else 1, cw - 2f) }
    }
    private object Jal { fun jdn(t: TodayInfo) = ir.nojum.calendar.cal.Jalali.toJdn(t.jalali.y, t.jalali.m, t.jalali.d) }
}
