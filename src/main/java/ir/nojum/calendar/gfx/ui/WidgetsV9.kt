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
    private fun tx(g: G2, p: Pal, s: String, x: Float, y: Float, size: Float, c: Int, a: Int, wt: Int, maxW: Float = 9999f) {
        val k = curS.get()?.let { when (it.kv.int("widget.tsize", 1)) { 0 -> .9f; 2 -> 1.12f; 3 -> 1.25f; else -> 1f } } ?: 1f
        var sz = size * k; while (sz > 7f && g.textWidth(s, sz, wt) > maxW) sz -= .5f
        if (p.transparent) g.glowText(s, x, y, sz, c, 0xB0000000.toInt(), 5f, a, wt) else g.text(s, x, y, sz, c, a, wt)
    }
    private fun nowMin(zone: String): Int { val z = WLegacy.zoneOf(zone); val n = java.time.ZonedDateTime.now(z); return n.hour * 60 + n.minute }
    private val SHORT = listOf("صبح", "طلوع", "ظهر", "غروب", "مغرب", "نیمه‌شب")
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
            "pill" -> { frame(g, w, h, p, h / 2); tx(g, p, line1(t), w / 2, h / 2, min(18f, h * .36f), if (t.isHolidayToday) p.red else p.text, 0, 2, w - 24f) }
            "triple" -> triple(g, w, h, p, t)
            "month" -> month(g, w, h, p, t)
            "day" -> day(g, w, h, p, t)
            "next" -> nextW(g, w, h, p, t, zone)
            "moon" -> { frame(g, w, h, p); g.planet("tex/moon.webp", h * .42f + 6f, h / 2, h * .3f, if (t.moonWaxing) 0f else 180f, t.moonIllum.toFloat())
                tx(g, p, "${Fa.d((t.moonIllum * 100).toInt())}٪", w - 14f, h * .3f, 22f, p.text, 1, 2); tx(g, p, t.moonPhaseName, w - 14f, h * .55f, 12.5f, p.text2, 1, 1, w - h * .9f)
                tx(g, p, if (t.qamarDarAqrab) "قمر در عقرب" else "ماه در ${t.moonSignFa}", w - 14f, h * .78f, 12f, if (t.qamarDarAqrab) p.red else p.text2, 1, 1, w - h * .9f) }
            "zikr" -> { frame(g, w, h, p, h / 2); tx(g, p, "ذکر روز ${Fa.weekdays[t.weekday]}", w - 18f, h * .3f, 11.5f, p.text2, 1, 1); tx(g, p, Zikr.DAYS[t.weekday], w - 18f, h * .66f, 15f, p.text, 1, 2, w - 36f) }
            "events" -> { frame(g, w, h, p); tx(g, p, line1(t), w - 14f, 22f, 15f, if (t.isHolidayToday) p.red else p.text, 1, 2, w - 28f)
                var y = 48f; if (t.occasions.isEmpty()) tx(g, p, "مناسبتی ثبت نشده است", w - 14f, y, 12f, p.text2, 1, 0)
                for (o in t.occasions.take(((h - 40f) / 24f).toInt())) { g.circle(w - 18f, y, 3f, if (o.holiday) p.red else p.accent); tx(g, p, o.title, w - 28f, y, 12.5f, p.text, 1, 1, w - 42f); y += 24f } }
            "saad" -> { frame(g, w, h, p); tx(g, p, "تفسیر سنتی", 14f, 18f, 10f, p.text2, -1, 0)
                tx(g, p, "سعد و نحس امروز", w - 14f, 20f, 12f, p.text2, 1, 1); tx(g, p, t.saadNahsFa.ifEmpty { "—" }, w - 14f, h * .45f, 17f, if (Theme.saadColor(t.saadNahsFa) == Theme.RED) p.red else p.text, 1, 2, w - 28f)
                tx(g, p, t.planetaryHourFa, w - 14f, h * .78f, 12f, p.text2, 1, 1, w - 28f) }
            "week" -> week(g, w, h, p, t)
            else -> prayer6(g, w, h, p, t, zone)
        }
    }

    private fun header(g: G2, w: Float, p: Pal, t: TodayInfo, y: Float) {
        tx(g, p, line1(t), w - 16f, y, 17f, if (t.isHolidayToday) p.red else p.text, 1, 2, w - 32f)
        tx(g, p, line2(t), w - 16f, y + 24f, 12f, p.text2, 1, 1, w - 32f)
    }
    private fun prayer6(g: G2, w: Float, h: Float, p: Pal, t: TodayInfo, zone: String) {
        frame(g, w, h, p); header(g, w, p, t, 22f)
        g.rect(16f, 58f, w - 32f, 1f, if (p.bg == -1) 0x1A1A1D3D else 0x33FFFFFF)
        val n = next(t, nowMin(zone)); val gap = 5f; val cw = (w - 24f - gap * 5) / 6; val y = 66f; val ch = h - y - 10f
        for (i in 0 until 6) { val x = w - 12f - (i + 1) * cw - i * gap; val on = i == n
            g.rrect(x, y, cw, ch, 12f, if (on) p.accent else p.chip)
            tx(g, p, SHORT[i], x + cw / 2, y + ch * .3f, 11.5f, if (on) p.onAccent else p.text2, 0, 1, cw - 4f)
            tx(g, p, minToFa(t.prayer.getOrNull(i)?.minutesOfDay ?: -1), x + cw / 2, y + ch * .7f, 14f, if (on) p.onAccent else p.text, 0, 2, cw - 4f) }
    }
    private fun prayer32(g: G2, w: Float, h: Float, p: Pal, t: TodayInfo, zone: String) {
        frame(g, w, h, p); header(g, w, p, t, 22f)
        val n = next(t, nowMin(zone)); val gap = 6f; val cw = (w - 24f - gap * 2) / 3; val y0 = 62f; val ch = (h - y0 - 10f - gap) / 2
        for (i in 0 until 6) { val r = i / 3; val c = i % 3; val x = w - 12f - (c + 1) * cw - c * gap; val y = y0 + r * (ch + gap); val on = i == n
            g.rrect(x, y, cw, ch, 12f, if (on) p.accent else p.chip)
            tx(g, p, SHORT[i], x + cw / 2, y + ch * .32f, 12f, if (on) p.onAccent else p.text2, 0, 1, cw - 4f)
            tx(g, p, minToFa(t.prayer.getOrNull(i)?.minutesOfDay ?: -1), x + cw / 2, y + ch * .7f, 15f, if (on) p.onAccent else p.text, 0, 2, cw - 4f) }
    }
    private fun triple(g: G2, w: Float, h: Float, p: Pal, t: TodayInfo) {
        frame(g, w, h, p); val gap = 6f; val cw = (w - 20f - gap * 2) / 3
        val data = listOf(Triple("شمسی", t.jalali, Fa.months[t.jalali.m - 1]), Triple("قمری", t.hijri, Fa.hMonths[t.hijri.m - 1]), Triple("میلادی", t.gregorian, Fa.gMonths[t.gregorian.m - 1]))
        for ((i, d) in data.withIndex()) { val x = w - 10f - (i + 1) * cw - i * gap
            g.rrect(x, 10f, cw, h - 20f, 16f, p.card)
            tx(g, p, d.first, x + cw / 2, 10f + (h - 20f) * .15f, 10.5f, p.accent.takeIf { !p.transparent && p.bg == -1 } ?: p.text2, 0, 2)
            tx(g, p, Fa.d(d.second.d), x + cw / 2, 10f + (h - 20f) * .42f, min(30f, h * .26f), if (p.bg == -1) p.accent else p.text, 0, 2)
            tx(g, p, d.third, x + cw / 2, 10f + (h - 20f) * .68f, 12.5f, p.text, 0, 2, cw - 6f)
            tx(g, p, Fa.d(d.second.y), x + cw / 2, 10f + (h - 20f) * .88f, 11f, p.text2, 0, 1) }
    }
    /** v12 responsive «روز بزرگ»: the day tile is sized from BOTH sides of the cell (it was h − 20 → wider than a narrow cell,
     *  which pushed the tile and the text panel off the left edge — screenshot 1000005360). Wide cells: tile + text side by side;
     *  tall/narrow cells: tile on top, text below; tiny cells: the number only. */
    private fun day(g: G2, w: Float, h: Float, p: Pal, t: TodayInfo) {
        frame(g, w, h, p)
        val numC = if (t.isHolidayToday) 0xFFE0323F.toInt() else if (p.bg == -1) p.accent else 0xFF3446B4.toInt()
        val tileC = if (p.bg == -1) p.card else -1
        val l2 = "${Fa.d(t.gregorian.d)} ${Fa.gMonths[t.gregorian.m - 1]} ${Fa.d(t.gregorian.y)} • ${Fa.d(t.hijri.d)} ${Fa.hMonths[t.hijri.m - 1]} ${Fa.d(t.hijri.y)}"
        val wide = w >= h * 1.9f
        if (wide) {
            val sq = min(h - 20f, w * .38f); val ty = (h - sq) / 2
            g.rrect(w - 10f - sq, ty, sq, sq, 14f, tileC)
            tx(g, p, Fa.d(t.jalali.d), w - 10f - sq / 2, h / 2, sq * .58f, numC, 0, 2, sq - 8f)
            val bx = 10f; val bw = w - sq - 28f
            if (bw > 40f) { g.rrect(bx, ty, bw, sq, 14f, p.chip)
                tx(g, p, line1(t), bx + bw / 2, ty + sq * .36f, min(15f, sq * .22f), p.text, 0, 2, bw - 10f)
                tx(g, p, l2, bx + bw / 2, ty + sq * .70f, min(11.5f, sq * .17f), p.text2, 0, 1, bw - 10f) }
        } else {
            val textH = if (h > 150f) 52f else 0f
            val sq = min(w - 20f, h - 20f - textH)
            val sx = (w - sq) / 2; val sy = 10f + (h - 20f - textH - sq) / 2
            g.rrect(sx, sy, sq, sq, 16f, tileC)
            tx(g, p, Fa.d(t.jalali.d), w / 2, sy + sq * .44f, sq * .5f, numC, 0, 2, sq - 10f)
            tx(g, p, Fa.months[t.jalali.m - 1], w / 2, sy + sq * .82f, sq * .14f, numC, 0, 1, sq - 10f)
            if (textH > 0f) { tx(g, p, line1(t), w / 2, h - 10f - textH * .66f, 14f, p.text, 0, 2, w - 20f); tx(g, p, l2, w / 2, h - 10f - textH * .2f, 11f, p.text2, 0, 1, w - 20f) }
        }
    }
    private fun nextW(g: G2, w: Float, h: Float, p: Pal, t: TodayInfo, zone: String) {
        frame(g, w, h, p); val nm = nowMin(zone); val n = next(t, nm); val m = t.prayer.getOrNull(n)?.minutesOfDay ?: -1
        var d = m - nm; if (d < 0) d += 1440
        tx(g, p, "اذان بعدی", w - 14f, 20f, 11.5f, p.text2, 1, 1)
        tx(g, p, t.prayer.getOrNull(n)?.name ?: "", w - 14f, h * .42f, 17f, p.text, 1, 2, w - 28f)
        tx(g, p, minToFa(m), 14f, h * .42f, 17f, p.accent.takeIf { p.bg == -1 } ?: p.text, -1, 2)
        tx(g, p, "${if (d >= 60) "${Fa.d(d / 60)} ساعت و " else ""}${Fa.d(d % 60)} دقیقه مانده", w - 14f, h * .74f, 12.5f, p.text2, 1, 1, w - 28f)
    }
    private fun week(g: G2, w: Float, h: Float, p: Pal, t: TodayInfo) {
        frame(g, w, h, p); val gap = 4f; val cw = (w - 20f - gap * 6) / 7
        val today = Jal.jdn(t)
        val start = today - t.weekday
        for (i in 0 until 7) { val j = start + i; val x = w - 10f - (i + 1) * cw - i * gap; val on = j == today
            val jd = ir.nojum.calendar.cal.Jalali.fromJdn(j)
            g.rrect(x, 10f, cw, h - 20f, 12f, if (on) p.accent else p.chip)
            tx(g, p, Fa.weekdays[i].take(1), x + cw / 2, 10f + (h - 20f) * .25f, 11f, if (on) p.onAccent else if (i == 6) p.red else p.text2, 0, 1)
            tx(g, p, Fa.d(jd.day), x + cw / 2, 10f + (h - 20f) * .6f, 17f, if (on) p.onAccent else if (i == 6) p.red else p.text, 0, 2)
            val gd = CalMath.jdnToGregorian(j)[2]
            tx(g, p, Fa.d(gd), x + cw / 2, 10f + (h - 20f) * .85f, 9.5f, if (on) p.onAccent else p.text2, 0, 0) }
    }
    private fun month(g: G2, w: Float, h: Float, p: Pal, t: TodayInfo) {
        frame(g, w, h, p)
        tx(g, p, "${Fa.months[t.jalali.m - 1]} ${Fa.d(t.jalali.y)}", w - 14f, 20f, 15f, p.text, 1, 2)
        tx(g, p, "${Fa.hMonths[t.hijri.m - 1]} • ${Fa.gMonths[t.gregorian.m - 1]}", 14f, 20f, 10.5f, p.text2, -1, 1)
        val J = ir.nojum.calendar.cal.Jalali
        val start = J.toJdn(t.jalali.y, t.jalali.m, 1); val len = J.monthLength(t.jalali.y, t.jalali.m); val first = CalMath.weekdaySat0(start)
        val cw = (w - 16f) / 7; val top = 40f; val rows = (first + len + 6) / 7; val rh = (h - top - 22f) / rows
        for (i in 0 until 7) tx(g, p, Fa.weekdays[i].take(1), w - 8f - (i + .5f) * cw, top, 10.5f, if (i == 6) p.red else p.text2, 0, 1)
        for (d in 1..len) { val idx = first + d - 1; val cx = w - 8f - (idx % 7 + .5f) * cw; val cy = top + 18f + (idx / 7) * rh + rh / 2 - 6f
            val on = d == t.jalali.d
            if (on) g.circle(cx, cy, min(rh, cw) * .42f, p.accent)
            tx(g, p, Fa.d(d), cx, cy, 12.5f, if (on) p.onAccent else if (idx % 7 == 6) p.red else p.text, 0, if (on) 2 else 1) }
    }
    private object Jal { fun jdn(t: TodayInfo) = ir.nojum.calendar.cal.Jalali.toJdn(t.jalali.y, t.jalali.m, t.jalali.d) }
}
