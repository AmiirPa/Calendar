package ir.nojum.calendar.gfx.ui

import ir.nojum.calendar.gfx.data.TodayInfo

/** Shared artwork for the home-screen date widget and the notification day-number icon (rendered to bitmaps on Android). */
object WidgetArt {
    /** Home-screen date widget, w×h dp. */
    fun dateWidget(g: G2, w: Float, h: Float, t: TodayInfo, style: Int = 0) {
        if (style == 1) { compact(g, w, h, t); return }
        if (style == 2) { transparent(g, w, h, t); return }
        g.save(); g.clipRRect(0f, 0f, w, h, 28f)
        g.rect(0f, 0f, w, h, 0xF0050409.toInt())
        val n = Theme.nebula
        g.radial(w * .85f, h * .1f, w * .7f, intArrayOf(C.a(n[0], .65f), C.a(n[0], 0f)))
        g.radial(w * .1f, h * .95f, w * .6f, intArrayOf(C.a(n[1], .55f), C.a(n[1], 0f)))
        val r = java.util.Random(5); for (i in 0 until 40) g.circle(r.nextFloat() * w, r.nextFloat() * h, .4f + r.nextFloat() * .8f, C.a(-1, .3f + r.nextFloat() * .5f))
        g.restore()
        GlassCard.glass(g, 0f, 0f, w, h, 28f, Theme.accent)
        val mx = h * .5f; val my = h * .44f
        g.radial(mx, my, h * .38f, intArrayOf(0x30FFFFFF, 0x00FFFFFF))
        g.planet("tex/moon.webp", mx, my, h * .26f, if (t.moonWaxing) 0f else 180f, t.moonIllum.toFloat())
        if (t.qamarDarAqrab) { val bw = g.textWidth("قمر در عقرب", h * .07f, 2) + 16f; g.rrect(mx - bw / 2, h * .79f, bw, h * .12f, h * .06f, C.a(Theme.RED, .25f)); g.text("قمر در عقرب", mx, h * .85f, h * .07f, Theme.RED, 0, 2) }
        else g.text("ماه در " + t.moonSignFa, mx, h * .85f, h * .07f, Theme.TEXT2, 0, 1)
        g.glowText(Fa.d(t.jalali.d), w - 18f, h * .29f, h * .32f, Theme.accent, C.a(Theme.accent, .6f), 10f, 1, 2)
        g.text(Fa.months[t.jalali.m - 1] + " " + Fa.d(t.jalali.y), w - 18f, h * .56f, h * .105f, Theme.TEXT, 1, 2)
        g.text(Fa.weekdays[t.weekday] + "، " + Fa.d(t.gregorian.d) + " " + Fa.gMonths[t.gregorian.m - 1], w - 18f, h * .72f, h * .072f, if (t.isHolidayToday) Theme.RED else Theme.TEXT2, 1, 1)
        g.text(Fa.d(t.hijri.d) + " " + Fa.hMonths[t.hijri.m - 1] + " " + Fa.d(t.hijri.y), w - 18f, h * .85f, h * .072f, Theme.TEXT3, 1, 0)
    }

    private fun lines(t: TodayInfo) = Triple(Fa.d(t.jalali.d) + " " + Fa.months[t.jalali.m - 1] + " " + Fa.d(t.jalali.y),
        Fa.weekdays[t.weekday] + UiText.SEP + Fa.d(t.gregorian.d) + " " + Fa.gMonths[t.gregorian.m - 1] + " " + Fa.d(t.gregorian.y),
        Fa.d(t.hijri.d) + " " + Fa.hMonths[t.hijri.m - 1] + " " + Fa.d(t.hijri.y))
    private fun moonLine(t: TodayInfo) = if (t.qamarDarAqrab) "قمر در عقرب" else "ماه در " + t.moonSignFa

    /** Text-only card. */
    private fun compact(g: G2, w: Float, h: Float, t: TodayInfo) {
        g.rrect(0f, 0f, w, h, 24f, 0xE6050409.toInt()); GlassCard.glass(g, 0f, 0f, w, h, 24f, Theme.accent)
        val (a, b, c) = lines(t)
        g.glowText(a, w - 16f, h * .26f, h * .17f, Theme.accent, C.a(Theme.accent, .5f), 8f, 1, 2)
        g.text(b, w - 16f, h * .50f, h * .095f, if (t.isHolidayToday) Theme.RED else Theme.TEXT, 1, 1)
        g.text(c, w - 16f, h * .68f, h * .085f, Theme.TEXT2, 1, 0)
        g.text(moonLine(t), w - 16f, h * .85f, h * .085f, if (t.qamarDarAqrab) Theme.RED else Theme.TEXT3, 1, if (t.qamarDarAqrab) 2 else 0)
    }

    /** No background: glowing text over the wallpaper. */
    private fun transparent(g: G2, w: Float, h: Float, t: TodayInfo) {
        val (a, b, c) = lines(t)
        g.glowText(Fa.d(t.jalali.d), w - 12f, h * .3f, h * .34f, -1, 0xCC000000.toInt(), 10f, 1, 2)
        g.glowText(a.substringAfter(' '), w - 12f, h * .58f, h * .11f, -1, 0xCC000000.toInt(), 8f, 1, 2)
        g.glowText(b, w - 12f, h * .74f, h * .075f, -1, 0xCC000000.toInt(), 6f, 1, 1)
        g.glowText(c + UiText.SEP + moonLine(t), w - 12f, h * .88f, h * .07f, if (t.qamarDarAqrab) Theme.RED else -1, 0xCC000000.toInt(), 6f, 1, 1)
        g.planet("tex/moon.webp", h * .42f, h / 2, h * .28f, if (t.moonWaxing) 0f else 180f, t.moonIllum.toFloat())
    }

    /** Notification body (custom font) — 2 lines, w×h dp, white text on transparent. */
    fun notifBody(g: G2, w: Float, h: Float, title: String, line2: String, line3: String, accent: Int) {
        g.rrect(0f, 0f, w, h, 14f, 0xFF0B0914.toInt()); g.strokeRRect(.5f, .5f, w - 1, h - 1, 14f, 1f, C.a(accent, .5f))
        val w = w - 10f
        g.text(title, w, h * .2f, 15f, accent, 1, 2)
        g.text(line2, w, h * .52f, 12.5f, 0xFFE8E4F0.toInt(), 1, 1)
        g.text(line3, w, h * .82f, 12f, 0xFFB8B2C8.toInt(), 1, 0)
    }

    /** Notification small icon: white glyph on transparent (Android tints it). Square of side s. */
    fun dayIcon(g: G2, s: Float, day: Int) {
        val txt = Fa.d(day)
        g.strokeCircle(s / 2, s / 2, s * .46f, s * .06f, -1)
        g.text(txt, s / 2, s * .53f, if (day >= 10) s * .5f else s * .62f, -1, 0, 2)
    }
}
