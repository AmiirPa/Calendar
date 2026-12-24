package ir.nojum.calendar.gfx.ui

import ir.nojum.calendar.gfx.data.Providers
import ir.nojum.calendar.gfx.data.TodayInfo
import java.time.Instant
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.max
import kotlin.math.sin

/**
 * v12.0.6 NEXT_BATCH item 9: eight clock/date widget styles for the «ساعت و تاریخ (سبک‌دار)» widget (provider app/W12Clock).
 * On the phone the TIME is never drawn into the bitmap: digital styles put a system TextClock and analog styles a system
 * AnalogClock (vector hands res/drawable/c12_*.xml, same geometry as [Hand]) over this artwork, so the clock ticks inside the
 * launcher and the app is never woken (no per-second or per-minute updates). [drawTime] = true only for previews (picker,
 * configuration screen, JVM renders), which draw the time the same way at a fixed moment.
 * Layout contract with the RemoteViews layouts (res/layout/c12_*.xml): time boxes are fractions of the widget height
 * ([timeTop]..[timeBot]); analog dials sit in the right [DIAL_W] fraction of the width, centred, diameter = min(box w, h).
 */
object WClock12 {
    class Style(val id: Int, val fa: String, val w: Int, val h: Int, val analog: Boolean)
    val STYLES = listOf(
        Style(0, "عقربه‌ای کلاسیک", 300, 170, true), Style(1, "عقربه‌ای اسطرلابی", 300, 170, true),
        Style(2, "دیجیتال بزرگ", 300, 150, false), Style(3, "مینیمال", 280, 110, false),
        Style(4, "سه تقویم", 300, 170, false), Style(5, "تاریخ و اذان", 300, 170, false),
        Style(6, "تاریخ و ماه", 300, 150, false), Style(7, "عمودی", 150, 300, false))
    const val DIAL_W = .46f
    fun style(s: Settings) = s.kv.int("widget.cstyle", 0).coerceIn(0, 7)
    fun seconds(s: Settings) = s.kv.bool("widget.sec", s.kv.bool("sec.widget", false))
    fun h12(s: Settings) = s.kv.bool("fmt.h12", false)
    /** Time box (fraction of height) of a digital style; vertical uses two boxes (HH, mm). */
    fun timeTop(st: Int) = when (st) { 2 -> .06f; 3 -> .08f; 4 -> .04f; 5 -> .05f; 6 -> .06f; 7 -> .04f; else -> 0f }
    fun timeBot(st: Int) = when (st) { 2 -> .62f; 3 -> .66f; 4 -> .27f; 5 -> .40f; 6 -> .56f; 7 -> .50f; else -> 0f }
    /** TextClock pattern («:ss» only when the user turned seconds on for widgets). */
    fun pattern(s: Settings, part: Int = 0): String = when (part) { 1 -> if (h12(s)) "hh" else "HH"; 2 -> "mm"; 3 -> "ss"
        else -> (if (h12(s)) "h:mm" else "HH:mm") + (if (seconds(s)) ":ss" else "") }
    /** Time text size (dp) for a box [bw]×[bh] and [chars] characters — shared by the preview and the TextClock. */
    fun timeSize(bw: Float, bh: Float, chars: Int): Float = min(bh * .72f, bw * .94f / (chars * .56f)).coerceAtLeast(10f)
    fun timeChars(s: Settings) = pattern(s).length

    // ------------------------------------------------------------------ hands (vector drawables are generated from these)
    /** length / width / tail as fractions of the dial radius. */
    class Hand(val len: Float, val wid: Float, val tail: Float)
    val HANDS = mapOf("classic_h" to Hand(.50f, .075f, .10f), "classic_m" to Hand(.76f, .05f, .12f), "classic_s" to Hand(.84f, .014f, .20f),
        "astro_h" to Hand(.48f, .06f, .0f), "astro_m" to Hand(.74f, .045f, .0f), "astro_s" to Hand(.86f, .012f, .18f))
    const val GOLD = 0xFFC9A646.toInt(); const val GOLD_D = 0xFF8A6A1E.toInt(); const val RED = 0xFFD84343.toInt()

    private fun dialColors(light: Boolean) = if (light) intArrayOf(0xFFFBF6E9.toInt(), 0xFFEFE3C4.toInt()) else intArrayOf(0xFF1C2140.toInt(), 0xFF0E1124.toInt())

    fun paint(g: G2, w: Float, h: Float, s: Settings, t: TodayInfo, nowMs: Long, zone: ZoneId, drawTime: Boolean) {
        val st = style(s)
        WStyle.frame(g, w, h, s, false, if (st == 3) 4 else 2)
        when (st) {
            0, 1 -> analog(g, w, h, s, t, nowMs, zone, drawTime, st == 1)
            2 -> { timeBox(g, w, h, s, nowMs, zone, drawTime, 2); dateLines(g, 14f, h * .66f, w - 28f, h * .30f, t, 3, s) }
            3 -> { timeBox(g, w, h, s, nowMs, zone, drawTime, 3, thin = true)
                g.textFit("${Fa.weekdays[t.weekday]} ${Fa.d(t.jalali.d)} ${Fa.months[t.jalali.m - 1]}", w / 2, h * .82f, w - 24f, 13f, Theme.TEXT2, 0, 0) }
            4 -> { timeBox(g, w, h, s, nowMs, zone, drawTime, 4); stack(g, w, h, t) }
            5 -> { timeBox(g, w, h, s, nowMs, zone, drawTime, 5); prayer(g, w, h, t, nowMs, zone) }
            6 -> { timeBox(g, w, h, s, nowMs, zone, drawTime, 6); moon(g, w, h, t) }
            7 -> vertical(g, w, h, s, t, nowMs, zone, drawTime)
        }
    }
    private fun hm(nowMs: Long, zone: ZoneId): IntArray { val z = Instant.ofEpochMilli(nowMs).atZone(zone); return intArrayOf(z.hour, z.minute, z.second) }
    fun timeText(s: Settings, nowMs: Long, zone: ZoneId): String { val (h, m, sec) = hm(nowMs, zone).toList()
        val hh = if (h12(s)) (if (h % 12 == 0) 12 else h % 12).toString() else h.toString().padStart(2, '0')
        return Fa.d(hh + ":" + m.toString().padStart(2, '0') + (if (seconds(s)) ":" + sec.toString().padStart(2, '0') else "")) }

    private fun timeBox(g: G2, w: Float, h: Float, s: Settings, nowMs: Long, zone: ZoneId, drawTime: Boolean, st: Int, thin: Boolean = false) {
        val y0 = h * timeTop(st); val y1 = h * timeBot(st); val bh = y1 - y0
        if (!drawTime) return
        val sz = timeSize(w - 16f, bh, timeChars(s))
        g.text(timeText(s, nowMs, zone), w / 2, (y0 + y1) / 2, sz, Theme.TEXT, 0, if (thin) 0 else 1)
    }
    private fun dateLines(g: G2, x: Float, y: Float, bw: Float, bh: Float, t: TodayInfo, n: Int, @Suppress("UNUSED_PARAMETER") s: Settings?) {
        val l1 = "${Fa.weekdays[t.weekday]} ${Fa.d(t.jalali.d)} ${Fa.months[t.jalali.m - 1]} ${Fa.d(t.jalali.y)}"
        val l2 = "${Fa.d(t.hijri.d)} ${Fa.hMonths[t.hijri.m - 1]} ${Fa.d(t.hijri.y)}  •  ${Fa.d(t.gregorian.d)} ${Fa.gMonths[t.gregorian.m - 1]} ${Fa.d(t.gregorian.y)}"
        val rows = if (n >= 2) listOf(l1, l2) else listOf(l1)
        val step = bh / rows.size
        for ((i, r) in rows.withIndex()) g.textFit(r, x + bw / 2, y + step * (i + .5f), bw, if (i == 0) 15f else 11.5f,
            if (i == 0) (if (t.isHolidayToday) 0xFFE5484D.toInt() else Theme.TEXT) else Theme.TEXT2, 0, if (i == 0) 2 else 0)
    }

    // ------------------------------------------------------------------ analog (classic / astrolabe)
    private fun analog(g: G2, w: Float, h: Float, s: Settings, t: TodayInfo, nowMs: Long, zone: ZoneId, drawTime: Boolean, astro: Boolean) {
        val bw = w * DIAL_W; val r = min(bw, h) / 2f; val cx = w - bw / 2; val cy = h / 2
        val R = r * .94f; val light = Theme.isLight
        if (astro) astroDial(g, cx, cy, R, light) else classicDial(g, cx, cy, R, light)
        if (drawTime) { val (hh, mm, ss) = hm(nowMs, zone).toList()
            val p = if (astro) "astro" else "classic"
            hand(g, cx, cy, R, HANDS["${p}_h"]!!, ((hh % 12) + mm / 60f) * 30f, if (astro) GOLD else (if (light) 0xFF2B2B3A.toInt() else 0xFFF1EBD8.toInt()), astro)
            hand(g, cx, cy, R, HANDS["${p}_m"]!!, (mm + ss / 60f) * 6f, if (astro) GOLD else (if (light) 0xFF2B2B3A.toInt() else 0xFFF1EBD8.toInt()), astro)
            if (seconds(s)) hand(g, cx, cy, R, HANDS["${p}_s"]!!, ss * 6f, RED, false)
            g.circle(cx, cy, R * .045f, GOLD); g.circle(cx, cy, R * .02f, GOLD_D) }
        // date block on the left
        val dx = 12f; val dw = w - bw - 22f
        g.textFit(Fa.weekdays[t.weekday], dx + dw / 2, h * .2f, dw, 14f, Theme.TEXT2, 0, 1)
        g.textFit(Fa.d(t.jalali.d), dx + dw / 2, h * .42f, dw, min(42f, h * .26f), if (t.isHolidayToday) 0xFFE5484D.toInt() else Theme.TEXT, 0, 2)
        g.textFit("${Fa.months[t.jalali.m - 1]} ${Fa.d(t.jalali.y)}", dx + dw / 2, h * .62f, dw, 14f, Theme.TEXT, 0, 1)
        g.line(dx + dw * .2f, h * .72f, dx + dw * .8f, h * .72f, 1f, C.a(GOLD, .7f))
        g.textFit("${Fa.d(t.hijri.d)} ${Fa.hMonths[t.hijri.m - 1]}", dx + dw / 2, h * .80f, dw, 11.5f, Theme.TEXT2, 0, 0)
        g.textFit("${Fa.d(t.gregorian.d)} ${Fa.gMonths[t.gregorian.m - 1]} ${Fa.d(t.gregorian.y)}", dx + dw / 2, h * .91f, dw, 11f, Theme.TEXT2, 0, 0)
    }
    fun hand(g: G2, cx: Float, cy: Float, R: Float, hd: Hand, deg: Float, c: Int, astro: Boolean) {
        val a = Math.toRadians(deg.toDouble()); val ux = sin(a).toFloat(); val uy = -cos(a).toFloat(); val px = -uy; val py = ux
        val L = hd.len * R; val W = hd.wid * R / 2; val T = hd.tail * R
        val p = Path2().moveTo(cx - ux * T + px * W * .6f, cy - uy * T + py * W * .6f)
            .lineTo(cx + px * W, cy + py * W).lineTo(cx + ux * L * .82f + px * W * .55f, cy + uy * L * .82f + py * W * .55f).lineTo(cx + ux * L, cy + uy * L)
            .lineTo(cx + ux * L * .82f - px * W * .55f, cy + uy * L * .82f - py * W * .55f).lineTo(cx - px * W, cy - py * W)
            .lineTo(cx - ux * T - px * W * .6f, cy - uy * T - py * W * .6f).close()
        g.fillPath(p, c)
        if (astro && hd.wid > .03f) { val sx = cx + ux * L * .86f; val sy = cy + uy * L * .86f; star(g, sx, sy, W * 1.8f, c) }
    }
    private fun star(g: G2, cx: Float, cy: Float, r: Float, c: Int) { val p = Path2()
        for (i in 0 until 16) { val rr = if (i % 2 == 0) r else r * .42f; val a = i * PI / 8; val x = cx + (rr * sin(a)).toFloat(); val y = cy - (rr * cos(a)).toFloat(); if (i == 0) p.moveTo(x, y) else p.lineTo(x, y) }
        g.fillPath(p.close(), c) }
    private fun classicDial(g: G2, cx: Float, cy: Float, R: Float, light: Boolean) {
        val dc = dialColors(light)
        g.circle(cx, cy, R * 1.04f, C.a(0xFF000000.toInt(), .18f))
        g.radial(cx, cy, R, intArrayOf(dc[0], dc[1]))
        g.strokeCircle(cx, cy, R, R * .05f, GOLD); g.strokeCircle(cx, cy, R * .955f, 1f, GOLD_D); g.strokeCircle(cx, cy, R * .80f, .8f, C.a(GOLD, .55f))
        for (i in 0 until 60) { val a = i * 6.0 * PI / 180; val o = R * .93f; val inn = if (i % 5 == 0) R * .84f else R * .89f
            g.line(cx + (o * sin(a)).toFloat(), cy - (o * cos(a)).toFloat(), cx + (inn * sin(a)).toFloat(), cy - (inn * cos(a)).toFloat(), if (i % 5 == 0) R * .022f else R * .008f, if (i % 5 == 0) GOLD_D else C.a(Theme.TEXT, .5f)) }
        for (i in 1..12) { val a = i * 30.0 * PI / 180; val rr = R * .68f
            g.text(Fa.d(i), cx + (rr * sin(a)).toFloat(), cy - (rr * cos(a)).toFloat(), R * (if (i % 3 == 0) .17f else .13f), if (i % 3 == 0) Theme.TEXT else Theme.TEXT2, 0, if (i % 3 == 0) 2 else 0) }
    }
    val SIGNS = listOf("حمل", "ثور", "جوزا", "سرطان", "اسد", "سنبله", "میزان", "عقرب", "قوس", "جدی", "دلو", "حوت")
    private fun astroDial(g: G2, cx: Float, cy: Float, R: Float, light: Boolean) {
        val dc = if (light) intArrayOf(0xFFF6EDD3.toInt(), 0xFFE2CFA0.toInt()) else intArrayOf(0xFF17204A.toInt(), 0xFF070A1C.toInt())
        g.circle(cx, cy, R * 1.05f, C.a(0xFF000000.toInt(), .2f))
        g.radial(cx, cy, R, intArrayOf(dc[0], dc[1]))
        // mater rim: gold limb with a 360° scale (5° ticks), the zodiac ring and the hour circle
        g.strokeCircle(cx, cy, R, R * .06f, GOLD); g.strokeCircle(cx, cy, R * .94f, .8f, GOLD_D)
        for (i in 0 until 72) { val a = i * 5.0 * PI / 180; val inn = if (i % 6 == 0) R * .86f else R * .9f
            g.line(cx + (R * .94f * sin(a)).toFloat(), cy - (R * .94f * cos(a)).toFloat(), cx + (inn * sin(a)).toFloat(), cy - (inn * cos(a)).toFloat(), if (i % 6 == 0) R * .016f else R * .007f, GOLD_D) }
        g.strokeCircle(cx, cy, R * .855f, .8f, C.a(GOLD, .8f)); g.strokeCircle(cx, cy, R * .70f, .8f, C.a(GOLD, .8f))
        val ink = if (light) 0xFF5A4512.toInt() else 0xFFE9D48F.toInt()
        for (i in 0 until 12) { val mid = (i * 30 + 15) * PI / 180; val rr = R * .78f
            val a0 = i * 30.0 * PI / 180; g.line(cx + (R * .855f * sin(a0)).toFloat(), cy - (R * .855f * cos(a0)).toFloat(), cx + (R * .70f * sin(a0)).toFloat(), cy - (R * .70f * cos(a0)).toFloat(), .8f, C.a(GOLD, .8f))
            g.save(); g.translate(cx + (rr * sin(mid)).toFloat(), cy - (rr * cos(mid)).toFloat()); g.rotate((i * 30 + 15).toFloat() + (if (i in 3..8) 180f else 0f))
            g.text(SIGNS[i], 0f, 0f, R * .085f, ink, 0, 1); g.restore() }
        // tympan: almucantar-like concentric arcs and the horizon line (ornament), hour numerals
        for (k in 1..3) g.strokeArc(cx, cy + R * .1f * k, R * (.44f - k * .08f), 200f, 140f, .7f, C.a(GOLD, .35f), false)
        g.line(cx - R * .44f, cy, cx + R * .44f, cy, .7f, C.a(GOLD, .45f)); g.line(cx, cy - R * .44f, cx, cy + R * .44f, .7f, C.a(GOLD, .45f))
        for (i in 1..12) { val a = i * 30.0 * PI / 180; val rr = R * .58f
            g.text(Fa.d(i), cx + (rr * sin(a)).toFloat(), cy - (rr * cos(a)).toFloat(), R * (if (i % 3 == 0) .13f else .10f), ink, 0, if (i % 3 == 0) 2 else 0) }
        // throne (kursi) ornament at the top
        val p = Path2().moveTo(cx - R * .14f, cy - R * 1.0f).quadTo(cx, cy - R * 1.22f, cx + R * .14f, cy - R * 1.0f).close(); g.fillPath(p, GOLD)
        g.circle(cx, cy - R * 1.08f, R * .035f, if (light) dc[0] else dc[1])
    }

    // ------------------------------------------------------------------ date stacks / prayer / moon / vertical
    private fun stack(g: G2, w: Float, h: Float, t: TodayInfo) {
        val y0 = h * .30f; val rh = (h * .96f - y0) / 3f
        val rows = listOf(Triple("شمسی", "${Fa.weekdays[t.weekday]} ${Fa.d(t.jalali.d)} ${Fa.months[t.jalali.m - 1]} ${Fa.d(t.jalali.y)}", Theme.accent),
            Triple("قمری", "${Fa.d(t.hijri.d)} ${Fa.hMonths[t.hijri.m - 1]} ${Fa.d(t.hijri.y)}", 0xFF2EA37A.toInt()),
            Triple("میلادی", "${Fa.d(t.gregorian.d)} ${Fa.gMonths[t.gregorian.m - 1]} ${Fa.d(t.gregorian.y)}", 0xFF4A86E8.toInt()))
        for ((i, r) in rows.withIndex()) { val y = y0 + rh * i
            g.rrect(w - 16f, y + rh * .2f, 4f, rh * .6f, 2f, r.third)
            g.textFit(r.first, w - 26f, y + rh / 2, 52f, 11f, Theme.TEXT2, 1, 0)
            g.textFit(r.second, w - 84f, y + rh / 2, w - 100f, if (i == 0) 15f else 13.5f, if (i == 0 && t.isHolidayToday) 0xFFE5484D.toInt() else Theme.TEXT, 1, if (i == 0) 2 else 1)
            if (i < 2) g.line(16f, y + rh, w - 16f, y + rh, .6f, Theme.HAIRLINE) }
    }
    private fun prayer(g: G2, w: Float, h: Float, t: TodayInfo, nowMs: Long, zone: ZoneId) {
        dateLines(g, 14f, h * .41f, w - 28f, h * .2f, t, 1, null)   // review N-L8: no throw-away Settings per draw
        val z = Instant.ofEpochMilli(nowMs).atZone(zone); val nowMin = z.hour * 60 + z.minute
        val five = t.prayer.filter { it.name.contains("صبح") || it.name.contains("ظهر") || it.name.contains("مغرب") || it.name.contains("طلوع") || it.name.contains("غروب") || it.name.contains("نیمه") }.take(5)
        val list = (if (five.size >= 3) five else t.prayer.take(5)).filter { it.minutesOfDay >= 0 }
        // v13.1.5: no city chosen → no times at all (the strip says «شهر را انتخاب کنید»)
        if (list.isEmpty()) { NoCity.paint(g, 10f, h * .64f, w - 20f, h * .30f, Theme.TEXT2, 13f); return }
        val next = list.indexOfFirst { it.minutesOfDay > nowMin }
        val cw = (w - 20f) / list.size; val y = h * .64f; val ch = h * .30f
        for ((i, p) in list.withIndex()) { val x = w - 10f - (i + 1) * cw; val on = i == next
            if (on) g.rrect(x + 3f, y, cw - 6f, ch, 10f, C.a(Theme.accent, .18f))
            g.textFit(p.name, x + cw / 2, y + ch * .32f, cw - 8f, 11f, if (on) Theme.accent else Theme.TEXT2, 0, if (on) 2 else 0)
            g.textFit(Fa.time(p.minutesOfDay / 60, p.minutesOfDay % 60), x + cw / 2, y + ch * .70f, cw - 8f, 14f, Theme.TEXT, 0, if (on) 2 else 1) }
    }
    /** Moon disc with the real illuminated fraction / waxing side (northern-hemisphere view). */
    fun moonDisc(g: G2, cx: Float, cy: Float, r: Float, illum: Double, waxing: Boolean, light: Boolean) {
        g.circle(cx, cy, r, if (light) 0xFF3A3F55.toInt() else 0xFF2A2F45.toInt())
        val k = illum.toFloat().coerceIn(0f, 1f); val sgn = if (waxing) 1f else -1f
        val ex = r * (1f - 2f * k) * sgn; val c4 = 4f / 3f
        val p = Path2().moveTo(cx, cy - r).cubicTo(cx + sgn * r * c4, cy - r, cx + sgn * r * c4, cy + r, cx, cy + r)
            .cubicTo(cx + ex * c4, cy + r, cx + ex * c4, cy - r, cx, cy - r).close()
        g.fillPath(p, 0xFFF3EBCB.toInt()); g.strokeCircle(cx, cy, r, 1f, C.a(GOLD, .6f))
    }
    private fun moon(g: G2, w: Float, h: Float, t: TodayInfo) {
        val y0 = h * .58f; val bh = h * .40f; val r = min(bh * .42f, 30f)
        moonDisc(g, 18f + r, y0 + bh / 2, r, t.moonIllum, t.moonWaxing, Theme.isLight)
        val tx = 30f + 2 * r; val tw = w - tx - 14f
        g.textFit("${Fa.weekdays[t.weekday]} ${Fa.d(t.jalali.d)} ${Fa.months[t.jalali.m - 1]}", tx + tw, y0 + bh * .22f, tw, 14.5f, if (t.isHolidayToday) 0xFFE5484D.toInt() else Theme.TEXT, 1, 2)
        g.textFit("${t.moonPhaseName} • ${Bidi.pct((t.moonIllum * 100).toInt())} روشن", tx + tw, y0 + bh * .55f, tw, 12f, Theme.TEXT2, 1, 0)
        g.textFit("ماه در ${t.moonSignFa} • ${Fa.d(t.hijri.d)} ${Fa.hMonths[t.hijri.m - 1]}", tx + tw, y0 + bh * .85f, tw, 11.5f, if (t.qamarDarAqrab) 0xFFE5484D.toInt() else Theme.TEXT2, 1, 0)
    }
    private fun vertical(g: G2, w: Float, h: Float, s: Settings, t: TodayInfo, nowMs: Long, zone: ZoneId, drawTime: Boolean) {
        val y0 = h * timeTop(7); val y1 = h * timeBot(7); val half = (y1 - y0) / 2
        if (drawTime) { val (hh, mm) = hm(nowMs, zone).toList(); val sz = timeSize(w - 16f, half, 2)
            val hs = if (h12(s)) (if (hh % 12 == 0) 12 else hh % 12) else hh
            g.text(Fa.d(hs.toString().padStart(2, '0')), w / 2, y0 + half / 2, sz, Theme.TEXT, 0, 2)
            g.text(Fa.d(mm.toString().padStart(2, '0')), w / 2, y0 + half * 1.5f, sz, Theme.accent, 0, 1) }
        g.line(w * .3f, h * .53f, w * .7f, h * .53f, 1.2f, C.a(GOLD, .8f))
        val rows = listOf(Fa.weekdays[t.weekday] to 13f, Fa.d(t.jalali.d) to 30f, "${Fa.months[t.jalali.m - 1]} ${Fa.d(t.jalali.y)}" to 13f,
            "${Fa.d(t.hijri.d)} ${Fa.hMonths[t.hijri.m - 1]}" to 11f, "${Fa.d(t.gregorian.d)} ${Fa.gMonths[t.gregorian.m - 1]}" to 11f)
        val ys = floatArrayOf(.585f, .665f, .745f, .82f, .885f)   // #73: last line (Gregorian) was clipped at the bottom edge
        for ((i, r) in rows.withIndex()) g.textFit(r.first, w / 2, h * ys[i], w - 16f, min(r.second, h * .062f + if (i == 1) h * .028f else 0f), if (i <= 2) (if (i == 1 && t.isHolidayToday) 0xFFE5484D.toInt() else Theme.TEXT) else Theme.TEXT2, 0, if (i == 1) 2 else 0)
    }

    /** Preview tile used by the style picker (configuration screen and the in-app gallery). */
    fun preview(g: G2, w: Float, h: Float, base: Settings, st: Int, nowMs: Long, zone: ZoneId) {
        val kv = MemKV(); kv.put("widget.sec", seconds(base)); kv.put("fmt.h12", h12(base))
        for (k in listOf("widget.colors", "widget.alpha", "widget.shape", "widget.custom")) kv.put(k, base.kv.int(k, when (k) { "widget.alpha" -> 92; "widget.shape" -> 2; "widget.custom" -> WStyle.SWATCHES[0]; else -> 0 }))
        kv.put("widget.bg", base.kv.bool("widget.bg", true)); kv.put("widget.glass", base.kv.int("widget.glass", 1))
        kv.put("widget.cstyle", st); val s = Settings(kv)
        val t = Providers.today.today(nowMs, base.lat.toDouble(), base.lon.toDouble(), zone.id)
        WStyle.themed(s) { paint(g, w, h, s, t, nowMs, zone, true) }
    }
}

/** v12.0.6: 2-column grid of live style previews (tap = choose). Used by the widget configuration screen and the gallery page. */
class ClockStylePicker(val base: Settings, var sel: Int, val nowMs: Long, val zone: ZoneId, val onSel: (Int) -> Unit) : Node() {
    private val cellH = 128f
    override fun measure(width: Float): Float { w = width; h = ((WClock12.STYLES.size + 1) / 2) * (cellH + 10f); return h }
    override fun draw(g: G2) { val cw = (w - 10f) / 2
        for (st in WClock12.STYLES) { val col = st.id % 2; val row = st.id / 2; val x = w - (col + 1) * cw - col * 10f; val y = row * (cellH + 10f); val on = st.id == sel
            g.rrect(x, y, cw, cellH, 14f, if (on) C.a(Theme.accent, .16f) else C.a(Theme.TEXT, .05f))
            g.strokeRRect(x + .5f, y + .5f, cw - 1, cellH - 1, 14f, if (on) 2f else 1f, if (on) Theme.accent else Theme.HAIRLINE)
            val ah = cellH - 34f; val aw = cw - 16f; val k = min(aw / st.w, ah / st.h)
            g.save(); g.translate(x + (cw - st.w * k) / 2, y + 6f + (ah - st.h * k) / 2); g.scale(k, k)
            try { WClock12.preview(g, st.w.toFloat(), st.h.toFloat(), base, st.id, nowMs, zone) } catch (_: Throwable) {}
            g.restore()
            g.textFit(st.fa, x + cw / 2, y + cellH - 14f, cw - 12f, 12.5f, if (on) Theme.accent else Theme.TEXT, 0, if (on) 2 else 1) } }
    override fun onTouch(e: TouchEvent): Boolean { if (e.type == Ev.UP) { val cw = (w - 10f) / 2; val col = if (e.x > w - cw) 0 else 1; val row = (e.y / (cellH + 10f)).toInt()
        val i = row * 2 + col; if (i in WClock12.STYLES.indices) { sel = i; Ui.haptic(); onSel(i) } }; Ui.frame(); return e.type == Ev.DOWN || e.type == Ev.UP }
}
