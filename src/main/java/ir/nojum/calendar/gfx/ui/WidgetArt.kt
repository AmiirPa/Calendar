package ir.nojum.calendar.gfx.ui

import ir.nojum.calendar.gfx.data.TodayInfo

/** Shared artwork for the home-screen date widget and the notification day-number icon (rendered to bitmaps on Android). */
object WidgetArt {
    /** Home-screen date widget, w×h dp. */
    fun dateWidget(g: G2, w: Float, h: Float, t: TodayInfo, style: Int = 0) {
        if (style == 1) { compact(g, w, h, t); return }
        if (style == 2) { transparent(g, w, h, t); return }
        GlassCard.clean(g, 0f, 0f, w, h, DS.R_SHEET, Theme.BG)   // minimal: flat page-coloured card with a hairline
        val mx = h * .5f; val my = h * .44f
        g.planet("tex/moon.webp", mx, my, h * .26f, if (t.moonWaxing) 0f else 180f, t.moonIllum.toFloat())
        if (t.qamarDarAqrab) { val bw = g.textWidth("قمر در عقرب", h * .07f, 2) + 16f; g.rrect(mx - bw / 2, h * .79f, bw, h * .12f, h * .06f, C.a(Theme.RED, .25f)); g.text("قمر در عقرب", mx, h * .85f, h * .07f, Theme.RED, 0, 2) }
        else g.text("ماه در " + t.moonSignFa, mx, h * .85f, h * .07f, Theme.TEXT2, 0, 1)
        g.text(Fa.d(t.jalali.d), w - 18f, h * .29f, h * .32f, if (t.isHolidayToday) Theme.RED else Theme.TEXT, 1, 3)
        g.text(Fa.months[t.jalali.m - 1] + " " + Fa.d(t.jalali.y), w - 18f, h * .56f, h * .105f, Theme.TEXT, 1, 2)
        g.text(Fa.weekdays[t.weekday] + "، " + Fa.d(t.gregorian.d) + " " + Fa.gMonths[t.gregorian.m - 1], w - 18f, h * .72f, h * .072f, if (t.isHolidayToday) Theme.RED else Theme.TEXT2, 1, 1)
        g.text(Fa.d(t.hijri.d) + " " + Fa.hMonths[t.hijri.m - 1] + " " + Fa.d(t.hijri.y), w - 18f, h * .85f, h * .072f, Theme.TEXT3, 1, 0)
    }

    private fun lines(t: TodayInfo) = Triple(Fa.d(t.jalali.d) + " " + Fa.months[t.jalali.m - 1] + " " + Fa.d(t.jalali.y),
        Fa.weekdays[t.weekday] + " · " + Fa.d(t.gregorian.d) + " " + Fa.gMonths[t.gregorian.m - 1] + " " + Fa.d(t.gregorian.y),
        Fa.d(t.hijri.d) + " " + Fa.hMonths[t.hijri.m - 1] + " " + Fa.d(t.hijri.y))
    private fun moonLine(t: TodayInfo) = if (t.qamarDarAqrab) "قمر در عقرب" else "ماه در " + t.moonSignFa

    /** Text-only card. */
    private fun compact(g: G2, w: Float, h: Float, t: TodayInfo) {
        GlassCard.clean(g, 0f, 0f, w, h, DS.R_SHEET, Theme.BG)
        val (a, b, c) = lines(t)
        g.text(a, w - 16f, h * .26f, h * .17f, Theme.TEXT, 1, 3)
        g.text(b, w - 16f, h * .50f, h * .095f, if (t.isHolidayToday) Theme.RED else Theme.TEXT, 1, 1)
        g.text(c, w - 16f, h * .68f, h * .085f, Theme.TEXT2, 1, 0)
        g.text(moonLine(t), w - 16f, h * .85f, h * .085f, if (t.qamarDarAqrab) Theme.RED else Theme.TEXT3, 1, if (t.qamarDarAqrab) 2 else 0)
    }

    /** No card: white text over the wallpaper on a faint flat scrim (the old glow halo is gone; the scrim keeps it legible). */
    private fun transparent(g: G2, w: Float, h: Float, t: TodayInfo) {
        g.rrect(0f, 0f, w, h, DS.R_SHEET, 0x47000000)
        val (a, b, c) = lines(t)
        g.glowText(Fa.d(t.jalali.d), w - 12f, h * .3f, h * .34f, -1, 0xCC000000.toInt(), 10f, 1, 2)
        g.glowText(a.substringAfter(' '), w - 12f, h * .58f, h * .11f, -1, 0xCC000000.toInt(), 8f, 1, 2)
        g.glowText(b, w - 12f, h * .74f, h * .075f, -1, 0xCC000000.toInt(), 6f, 1, 1)
        g.glowText(c + " · " + moonLine(t), w - 12f, h * .88f, h * .07f, if (t.qamarDarAqrab) Theme.RED else -1, 0xCC000000.toInt(), 6f, 1, 1)
        g.planet("tex/moon.webp", h * .42f, h / 2, h * .28f, if (t.moonWaxing) 0f else 180f, t.moonIllum.toFloat())
    }

    /** Notification body (custom font) — 2 lines, w×h dp, white text on transparent. */
    fun notifBody(g: G2, w: Float, h: Float, title: String, line2: String, line3: String, accent: Int) {
        g.rrect(0f, 0f, w, h, DS.R_CARD, 0xFF121212.toInt())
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
