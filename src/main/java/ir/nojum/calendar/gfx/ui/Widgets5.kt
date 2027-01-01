package ir.nojum.calendar.gfx.ui

import ir.nojum.calendar.gfx.data.Providers
import ir.nojum.calendar.gfx.data.TodayInfo
import java.time.Instant
import kotlin.math.max
import kotlin.math.min

/**
 * v5 widget & notification artwork: every layout honours the alignment setting (right / centre / left),
 * a text-size setting and draws at the widget's real on-screen size so nothing is rescaled (sharp text).
 */
class Aln(val mode: Int, val w: Float, val pad: Float = 16f, val artW: Float = 0f) {
    /** Anchor x for text and the G2 align code (1 right, 0 centre, −1 left). The art sits opposite the text. */
    val x: Float get() = when (mode) { 1 -> if (artW > 0f) artW + (w - artW) / 2f else w / 2f; 2 -> if (artW > 0f) pad else pad; else -> w - pad }
    val a: Int get() = when (mode) { 1 -> 0; 2 -> -1; else -> 1 }
    /** Centre x of an art element of width [aw] (the moon, the big day number). */
    fun artCx(aw: Float): Float = if (mode == 2) w - pad - aw / 2f else pad + aw / 2f
    /** Text region left/right bounds. */
    val textL: Float get() = if (mode == 2) pad else artW + pad * .5f
    val textR: Float get() = if (mode == 2) w - artW - pad * .5f else w - pad
    fun tx(): Float = when (mode) { 1 -> (textL + textR) / 2f; 2 -> textL; else -> textR }
}

object WNum {
    fun j(t: TodayInfo) = Fa.d("${t.jalali.y}/${"%02d".format(t.jalali.m)}/${"%02d".format(t.jalali.d)}")
    fun h(t: TodayInfo) = Fa.d("${t.hijri.y}/${"%02d".format(t.hijri.m)}/${"%02d".format(t.hijri.d)}")
    fun g(t: TodayInfo) = Fa.d("${t.gregorian.y}/${"%02d".format(t.gregorian.m)}/${"%02d".format(t.gregorian.d)}")
}

object WArt5 {
    fun align(s: Settings) = s.kv.int("widget.align", 0)
    fun ts(s: Settings) = when (s.kv.int("widget.tsize", 1)) { 0 -> .88f; 2 -> 1.14f; 3 -> 1.3f; else -> 1f }
    @Volatile var forceShadow = false
    fun shadow(s: Settings) = forceShadow || s.kv.int("widget.glass", 1) == 3 || WStyle.alpha(s) < .25f
    private fun today(s: Settings): TodayInfo = Providers.today.today(System.currentTimeMillis(), s.lat.toDouble(), s.lon.toDouble(), WLegacy.zone(s).id)
    /** Text with an optional soft shadow (transparent widgets over the wallpaper). */
    fun t(g: G2, s: Settings, str: String, x: Float, y: Float, size: Float, color: Int, a: Int, wgt: Int, maxW: Float = 9999f) {
        var sz = size * ts(s); var str2 = str
        while (sz > 8f && g.textWidth(str2, sz, wgt) > maxW) sz -= .5f
        if (g.textWidth(str2, sz, wgt) > maxW) { while (str2.length > 4 && g.textWidth("$str2…", sz, wgt) > maxW) str2 = str2.dropLast(1); str2 += "…" }
        if (shadow(s)) g.glowText(str2, x, y, sz, color, 0xB0000000.toInt(), 5f, a, wgt) else g.text(str2, x, y, sz, color, a, wgt)
    }
    /** 13.2.2: the day's occasions in the box (complete, whole-word lines; holiday red, others secondary ink). [x] is the aligned anchor. */
    private fun occ(g: G2, s: Settings, t: TodayInfo, x: Float, top: Float, maxW: Float, maxH: Float, size: Float, a: Int) {
        val k = ts(s)
        OccLines.block(g, OccLines.items(t.occasions, withAstro = true), x, top, maxW, maxH, size * k, Theme.TEXT3, Theme.RED, 0, 0f, (8f / (size * k)).coerceAtMost(1f)) { s0, _, yy, z, c -> t(g, s, s0, x, yy, z / k, c, a, 0, maxW) }
    }
    /** v13.1: the refresh button's corner (top-left 30 dp) stays free on widgets tall enough to show it. */
    private fun rsv(h: Float) = if (h >= WidgetsV9.REFRESH_MIN_H) 34f else 0f
    private fun cal3w(t: TodayInfo) = Triple("${Fa.d(t.jalali.d)} ${Fa.months[t.jalali.m - 1]} ${Fa.d(t.jalali.y)}", "${Fa.d(t.hijri.d)} ${Fa.hMonths[t.hijri.m - 1]} ${Fa.d(t.hijri.y)}",
        "${Fa.d(t.gregorian.d)} ${Fa.gMonths[t.gregorian.m - 1]} ${Fa.d(t.gregorian.y)}")
    /** v12: «قالب تاریخ» — numeric (۱۴۰۵/۰۸/۲۹) or text (۲۹ آبان ۱۴۰۵), per widget. */
    private fun cal3(t: TodayInfo, s: Settings) = if (s.kv.int("widget.numeric", 0) == 1) Triple(WNum.j(t), WNum.h(t), WNum.g(t)) else cal3w(t)
    private fun calsOn(s: Settings) = listOf(s.kv.bool("widget.cal.j", true), s.kv.bool("widget.cal.h", true), s.kv.bool("widget.cal.g", true))
    private fun mf(m: Int) = if (m < 0) "—" else Fa.time((m / 60) % 24, m % 60)

    /** Main date widget: big day number, three calendars (each toggleable), moon and the day's occasion. */
    fun date(g: G2, w: Float, h: Float, s: Settings, transparent: Boolean = false) {
        forceShadow = transparent; try { date0(g, w, h, s, transparent) } finally { forceShadow = false } }
    private fun date0(g: G2, w: Float, h: Float, s: Settings, transparent: Boolean) {
        if (!transparent) WLegacy.bg(g, w, h, s); val t = today(s); val ac = WLegacy.tint(s)
        val mr = min(h * .27f, w * .13f); val showMoon = s.kv.bool("widget.moon", true) && w > 200
        val al = Aln(align(s), w, 16f, if (showMoon) mr * 2 + 26f else 0f)
        if (showMoon) { val mx = al.artCx(mr * 2 + 10f); val my = h * .46f
            g.radial(mx, my, mr * 1.6f, intArrayOf(0x30FFFFFF, 0x00FFFFFF))
            try { g.planet("tex/moon.webp", mx, my, mr, if (t.moonWaxing) 0f else 180f, t.moonIllum.toFloat()) } catch (_: Throwable) {}
            if (my + mr + 22f <= h) t(g, s, if (t.qamarDarAqrab) "قمر در عقرب" else t.moonPhaseName, mx, my + mr + 14f, 10.5f, if (t.qamarDarAqrab) Theme.RED else Theme.TEXT2, 0, if (t.qamarDarAqrab) 2 else 0, mr * 2.6f) }
        val (j, hj, gg) = cal3(t, s); val on = calsOn(s); val prim = WLegacy.cal(s).coerceIn(0, 2)
        val big = when (prim) { 1 -> t.hijri.d; 2 -> t.gregorian.d; else -> t.jalali.d }
        val primTxt = when (prim) { 1 -> "${Fa.hMonths[t.hijri.m - 1]} ${Fa.d(t.hijri.y)}"; 2 -> "${Fa.gMonths[t.gregorian.m - 1]} ${Fa.d(t.gregorian.y)}"; else -> "${Fa.months[t.jalali.m - 1]} ${Fa.d(t.jalali.y)}" }
        val x = al.tx(); val a = al.a; val mw = al.textR - al.textL
        val bigSz = min(h * .34f, 64f)
        g.glowText(Fa.d(big), x, h * .25f, bigSz * ts(s), if (t.isHolidayToday) Theme.RED else ac, C.a(ac, .55f), 12f, a, 2)
        t(g, s, primTxt + UiText.SEP + Fa.weekdays[t.weekday], x, h * .25f + bigSz * .62f, 15f, Theme.TEXT, a, 2, mw)
        var y = h * .25f + bigSz * .62f + 20f * ts(s)
        val sec = (0..2).filter { it != prim && on[it] }.map { listOf(j, hj, gg)[it] to listOf(Theme.TEXT2, 0xFF7CF2B4.toInt(), 0xFF8CC8FF.toInt())[it] }
        for ((l, c) in sec) { if (y > h - 10f) break; t(g, s, l, x, y, 12.5f, c, a, 1, mw); y += 18f * ts(s) }
        if (WLegacy.detail(s) >= 1) occ(g, s, t, x, y - 6f, mw, h - 4f - (y - 6f), 11f, a)   // 13.2.2: every occasion, complete, own lines
    }

    fun prayer(g: G2, w: Float, h: Float, s: Settings) {
        WLegacy.bg(g, w, h, s); val now = System.currentTimeMillis(); val z = WLegacy.zone(s); val ac = WLegacy.tint(s)
        val list = WLegacy.prayerTimes(s, now).filter { it.first.name in setOf("FAJR", "SUNRISE", "DHUHR", "ASR", "MAGHRIB", "ISHA") }
        val today = list.filter { Instant.ofEpochMilli(it.second).atZone(z).toLocalDate() == Instant.ofEpochMilli(now).atZone(z).toLocalDate() }.ifEmpty { list.take(6) }
        val next = list.firstOrNull { it.second > now }
        val al = Aln(align(s), w, 14f)
        val head = "اوقات شرعی · ${s.placeName}" + (next?.let { " · ${it.first.titleFa} ${java.time.Instant.ofEpochMilli(it.second).atZone(z).let { tt -> Fa.time(tt.hour, tt.minute) }}" } ?: "")
        // v13.1 responsive (field report: names and times drawn over each other in a short widget): header only when there is room,
        // name over time only when both lines fit the cell, otherwise the time alone; the refresh corner stays free
        val hasHead = h >= 64f; if (hasHead) t(g, s, head, al.tx(), 18f, 12.5f, Theme.TEXT, al.a, 2, w - 28f - rsv(h))
        val n = today.size.coerceAtLeast(1); val cw = (w - 16f) / n; val top = if (hasHead) 34f else 6f; val ch = h - top - 6f; val k = ts(s)
        val ns = min(11.5f, ch * .26f); val tsz = min(16f, ch * .34f); val stacked = ch >= 34f && (ns + tsz) * k * 1.3f <= ch - 4f
        for ((i, p) in today.withIndex()) {
            val x = w - 8f - (i + .5f) * cw; val tt = Instant.ofEpochMilli(p.second).atZone(z); val hot = next != null && p == next
            if (hot) { g.rrect(x - cw / 2 + 2f, top, cw - 4f, ch, min(14f, ch / 2), C.a(ac, .26f)); g.strokeRRect(x - cw / 2 + 2f, top, cw - 4f, ch, min(14f, ch / 2), 1f, C.a(ac, .7f)) }
            if (stacked) { val y0 = top + (ch - (ns + tsz) * k * 1.3f) / 2
                t(g, s, p.first.titleFa, x, y0 + ns * k * .65f, ns, if (hot) Theme.TEXT else Theme.TEXT2, 0, 1, cw - 12f)
                t(g, s, Fa.time(tt.hour, tt.minute), x, y0 + ns * k * 1.3f + tsz * k * .65f, tsz, if (hot) ac else Theme.TEXT, 0, 2, cw - 10f) }
            else t(g, s, Fa.time(tt.hour, tt.minute), x, top + ch / 2, min(14f, ch * .5f), if (hot) ac else Theme.TEXT, 0, 2, cw - 10f)
        }
    }

    fun moon(g: G2, w: Float, h: Float, s: Settings) {
        WLegacy.bg(g, w, h, s); val t = today(s); val ac = WLegacy.tint(s)
        val r = min(h * .34f, w * .2f); val al = Aln(align(s), w, 14f, r * 2 + 24f)
        val mx = al.artCx(r * 2 + 4f)
        g.radial(mx, h / 2, r * 1.6f, intArrayOf(0x30FFFFFF, 0x00FFFFFF))
        try { g.planet("tex/moon.webp", mx, h / 2, r, if (t.moonWaxing) 0f else 180f, t.moonIllum.toFloat(), 0f) } catch (_: Throwable) {}
        val x = al.tx(); val a = al.a; val mw = al.textR - al.textL
        if (h < 90f) { t(g, s, t.moonPhaseName, x, h * .34f, min(14f, h * .24f), Theme.TEXT, a, 2, mw)
            t(g, s, if (t.qamarDarAqrab) "قمر در عقرب" else "${Fa.d((t.moonIllum * 100).toInt())}٪ · ماه در ${t.moonSignFa}", x, h * .72f, min(12f, h * .2f), if (t.qamarDarAqrab) Theme.RED else ac, a, 1, mw); return }
        t(g, s, t.moonPhaseName, x, h * .26f, 16f, Theme.TEXT, a, 2, mw - rsv(h))
        t(g, s, "ماه در ${t.moonSignFa}", x, h * .48f, 13f, Theme.TEXT2, a, 1, mw)
        t(g, s, if (t.qamarDarAqrab) "قمر در عقرب" else "${Fa.d((t.moonIllum * 100).toInt())}٪ روشن · ${Fa.d(t.moonAgeDays.toInt())} روزه", x, h * .70f, 13f, if (t.qamarDarAqrab) Theme.RED else ac, a, 2, mw)
        if (h > 130) t(g, s, "${Fa.d(t.hijri.d)} ${Fa.hMonths[t.hijri.m - 1]} ${Fa.d(t.hijri.y)}", x, h * .88f, 11.5f, Theme.TEXT3, a, 0, mw)
    }

    fun countdown(g: G2, w: Float, h: Float, s: Settings) {
        WLegacy.bg(g, w, h, s)
        val z = WLegacy.zone(s); val off = ir.nojum.calendar.core.AppTime.offsetSec(z, java.time.Instant.now()) / 60; val today = ir.nojum.calendar.cal.CalMath.jdnOfMillis(System.currentTimeMillis(), off)
        val items = Personal.items(s.kv).map { it to Personal.daysLeft(it, today) }.filter { it.second >= 0 }.sortedBy { it.second }.take(if (h > 150) 4 else 3)
        val al = Aln(align(s), w, 16f)
        if (items.isEmpty()) { t(g, s, "روزشماری ثبت نشده", al.tx(), h / 2, 13f, Theme.TEXT2, al.a, 1); return }
        val rh = (h - 16f) / items.size
        for ((i, p) in items.withIndex()) { val (it, d) = p; val y = 8f + i * rh + rh / 2; val dl = if (d == 0) "امروز" else "${Fa.d(d)} روز"
            when (al.mode) {
                1 -> t(g, s, "${it.title} · $dl", w / 2, y, 13.5f, it.color, 0, 2, w - 24f)
                2 -> { g.circle(18f, y, 5f, it.color); t(g, s, it.title, 30f, y, 13.5f, Theme.TEXT, -1, 1, w * .6f); t(g, s, dl, w - 14f, y, 15f, it.color, 1, 2) }
                else -> { g.circle(w - 18f, y, 5f, it.color); t(g, s, it.title, w - 30f, y, 13.5f, Theme.TEXT, 1, 1, w * .6f); t(g, s, dl, 14f, y, 15f, it.color, -1, 2) }
            } }
    }

    fun clockDate(g: G2, w: Float, h: Float, s: Settings) {
        val t = today(s); val det = WLegacy.detail(s); val al = Aln(align(s), w, 16f)
        val (j, hj, gg) = cal3(t, s); val on = calsOn(s)
        t(g, s, DateTpl.widget(s.kv, t) ?: "${Fa.weekdays[t.weekday]} ${if (on[0]) j else if (on[1]) hj else gg}", al.tx(), h * (if (det >= 1) .22f else .32f), 16f, if (t.isHolidayToday) Theme.RED else Theme.TEXT, al.a, 2, w - 32f)
        val l2 = listOfNotNull(if (on[0] && on[1]) hj else null, if ((on[0] || on[1]) && on[2]) gg else null).joinToString(UiText.SEP)
        if (l2.isNotEmpty()) t(g, s, l2, al.tx(), h * (if (det >= 1) .5f else .72f), 12.5f, Theme.TEXT2, al.a, 1, w - 32f)
        // 13.2.2: the sun line alone; the occasions below it on their own lines (were glued to it with «·» and cut)
        if (det >= 1) { t(g, s, "طلوع ${mf(t.sunrise)} · غروب ${mf(t.sunset)}", al.tx(), h * .7f, 11f, Theme.TEXT3, al.a, 0, w - 32f)
            occ(g, s, t, al.tx(), h * .7f + 8f * ts(s), w - 32f, h - 2f - (h * .7f + 8f * ts(s)), 10.5f, al.a) }
    }

    fun astro(g: G2, w: Float, h: Float, s: Settings) {
        WLegacy.bg(g, w, h, s); val ac = WLegacy.tint(s); val t = today(s)
        val r = min(h * .3f, w * .16f); val al = Aln(align(s), w, 14f, r * 2 + 24f)
        val mx = al.artCx(r * 2 + 4f)
        try { g.planet("tex/moon.webp", mx, h * .42f, r, if (t.moonWaxing) 0f else 180f, t.moonIllum.toFloat(), 0f) } catch (_: Throwable) {}
        if (h * .42f + r + 22f <= h) t(g, s, "${Fa.d((t.moonIllum * 100).toInt())}٪ · ${Fa.d(t.moonAgeDays.toInt())} روزه", mx, h * .42f + r + 14f, 10.5f, Theme.TEXT2, 0, 0, r * 2.6f)
        val x = al.tx(); val a = al.a; val mw = al.textR - al.textL; val lh = (if (h > 150) 24f else if (h < 72f) 18f else 20f) * ts(s)
        var y = if (h < 72f) (h - 2 * lh) / 2 + lh / 2 else 20f
        fun fitsY() = y + lh * .45f <= h - 2f
        t(g, s, "ماه در ${t.moonSignFa} · ${t.moonPhaseName}", x, y, 14f, Theme.TEXT, a, 2, mw - rsv(h)); y += lh
        if (fitsY()) t(g, s, if (t.qamarDarAqrab) "قمر در عقرب است" else "قمر در عقرب نیست", x, y, 13f, if (t.qamarDarAqrab) Theme.RED else Theme.GREEN, a, 1, mw); y += lh
        if (fitsY()) t(g, s, "طلوع ${mf(t.sunrise)} · ظهر ${mf(t.noon)} · غروب ${mf(t.sunset)}", x, y, 12f, ac, a, 1, mw); y += lh
        if (WLegacy.detail(s) >= 1 && fitsY()) { t(g, s, "ساعت ${t.planetaryHourFa} · روز ${t.saadNahsFa}", x, y, 11.5f, Theme.TEXT2, a, 0, mw); y += lh }
        if (WLegacy.detail(s) >= 2 && fitsY() && t.visiblePlanets.isNotEmpty()) t(g, s, "امشب: " + t.visiblePlanets.take(4).joinToString("، "), x, y, 11f, Theme.TEXT3, a, 0, mw)
    }

    fun triple(g: G2, w: Float, h: Float, s: Settings) {
        WLegacy.bg(g, w, h, s); val ac = WLegacy.tint(s); val t = today(s)
        val big = when (WLegacy.cal(s)) { 1 -> Fa.d(t.hijri.d); 2 -> Fa.d(t.gregorian.d); else -> Fa.d(t.jalali.d) }
        val bw = 80f; val al = Aln(align(s), w, 14f, bw)
        val bx = if (al.mode == 2) w - 14f - bw / 2 else 14f + bw / 2 + rsv(h) * .3f
        val bs = min(60f, h * .42f); val by = if (rsv(h) > 0f) maxOf(h * .38f, 32f + bs * ts(s) * .45f) else h * .38f
        g.glowText(big, bx, by, bs * ts(s), if (t.isHolidayToday) Theme.RED else ac, C.a(ac, .55f), 14f, 0, 2)
        if (by + bs * .66f + 8f <= h) t(g, s, Fa.weekdays[t.weekday], bx, by + bs * .66f, 12f, if (t.isHolidayToday) Theme.RED else Theme.TEXT2, 0, 1, bw)
        val (j, hj, gg) = cal3(t, s); val on = calsOn(s)
        val lines = listOf(Triple(j, Theme.TEXT, on[0]), Triple(hj, 0xFF7CF2B4.toInt(), on[1]), Triple(gg, 0xFF8CC8FF.toInt(), on[2])).filter { it.third }
        val x = al.tx(); val mw = al.textR - al.textL; val step = (if (h < 72f) 18f else 23f) * ts(s); var y = if (h < 72f) maxOf(14f, (h - step * min(lines.size, 2)) / 2 + step / 2) else 24f
        for ((i, l) in lines.withIndex()) { if (y + step * .45f > h - 2f) break; t(g, s, l.first, x, y, if (i == 0) min(15.5f, step * .7f) else min(13.5f, step * .62f), l.second, al.a, if (i == 0) 2 else 1, mw); y += step }
        if (WLegacy.detail(s) >= 1) occ(g, s, t, x, y - step / 2 + 2f, mw, h - 2f - (y - step / 2 + 2f), 11.5f, al.a)
    }
}

/** Artwork notification (app font): collapsed (≤ 48 dp) and expanded. */
object NotifArt {
    class Style(val align: Int, val bg: Int, val size: Int, val holiday: Boolean, val accent: Int) { val k get() = when (size) { 0 -> .9f; 2 -> 1.12f; 3 -> 1.25f; else -> 1f } }
    private fun bg(g: G2, w: Float, h: Float, st: Style) {
        when (st.bg) {
            1 -> { g.rrect(0f, 0f, w, h, 14f, 0xFF0B0914.toInt()); g.strokeRRect(.5f, .5f, w - 1, h - 1, 14f, 1f, C.a(st.accent, .45f)) }
            2 -> { g.gradRRect(0f, 0f, w, h, 14f, 0f, 0f, w, h, intArrayOf(C.mix(0xFF0B0914.toInt(), st.accent, .35f), 0xFF0B0914.toInt())); g.strokeRRect(.5f, .5f, w - 1, h - 1, 14f, 1f, C.a(st.accent, .6f)) }
            3 -> { g.gradRRect(0f, 0f, w, h, 14f, 0f, 0f, w, 0f, intArrayOf(0xFF0E1236.toInt(), 0xFF3A1A6A.toInt(), 0xFF0B3A6A.toInt()))
                val r = java.util.Random(3); for (i in 0 until 30) g.circle(r.nextFloat() * w, r.nextFloat() * h, .5f + r.nextFloat() * .7f, C.a(-1, .3f + .4f * r.nextFloat())) }
            else -> {}
        }
    }
    private fun tc(st: Style) = if (st.bg == 0) 0xFF202124.toInt() else 0xFFF4F1FA.toInt()
    private fun tc2(st: Style) = if (st.bg == 0) 0xFF5F6368.toInt() else 0xFFB8B2C8.toInt()
    private fun ax(st: Style, w: Float) = when (st.align) { 1 -> w / 2; 2 -> 10f; else -> w - 10f }
    private fun aa(st: Style) = when (st.align) { 1 -> 0; 2 -> -1; else -> 1 }
    fun collapsed(g: G2, w: Float, h: Float, title: String, line2: String, st: Style) {
        bg(g, w, h, st)
        g.text(title, ax(st, w), h * .32f, 15f * st.k, if (st.holiday) Theme.RED else if (st.bg == 0) tc(st) else st.accent, aa(st), 2)
        g.text(line2, ax(st, w), h * .74f, 12.5f * st.k, tc2(st), aa(st), 1)
    }
    fun expanded(g: G2, w: Float, h: Float, title: String, line2: String, detail: List<String>, prayers: List<Pair<String, String>>, illum: Float, waxing: Boolean, st: Style) {
        bg(g, w, h, st)
        val mr = 20f; val mx = if (st.align == 2) w - 12f - mr else 12f + mr
        try { g.planet("tex/moon.webp", mx, 30f, mr, if (waxing) 0f else 180f, illum) } catch (_: Throwable) {}
        val x = when (st.align) { 1 -> w / 2; 2 -> 10f; else -> w - 10f }
        g.text(title, x, 18f, 16f * st.k, if (st.holiday) Theme.RED else if (st.bg == 0) tc(st) else st.accent, aa(st), 2)
        if (line2.isNotEmpty()) g.text(line2, x, 42f, 12.5f * st.k, tc(st), aa(st), 1)
        var y = 64f
        for (d in detail) { g.text(d, x, y, 12f * st.k, tc2(st), aa(st), 0); y += 20f }
        if (prayers.isNotEmpty()) { val cw = (w - 12f) / prayers.size; val top = y - 4f
            for ((i, p) in prayers.withIndex()) { val cx = w - 6f - (i + .5f) * cw
                g.rrect(cx - cw / 2 + 2f, top, cw - 4f, 44f, 10f, if (st.bg == 0) 0x14000000 else 0x18FFFFFF)
                g.text(p.first, cx, top + 14f, 10.5f * st.k, tc2(st), 0, 0); g.text(p.second, cx, top + 32f, 13f * st.k, tc(st), 0, 2) } }
    }
}
