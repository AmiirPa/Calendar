package ir.nojum.calendar.gfx.ui

import ir.nojum.calendar.gfx.data.Body
import ir.nojum.calendar.gfx.data.Providers
import java.time.Instant
import java.time.ZoneId
import kotlin.math.*

/**
 * 2D fallback for the 3D scenes (used when OpenGL ES 3 / shaders are unavailable). Pure Kotlin, drawn through [G2]:
 * moon & earth as SphereRaster globes, the solar system as a top-down orbit map, the sky as a stereographic dome.
 * Drag horizontally to move through time (solar: days, others: hours).
 */
class Scene2D(val id: String, val s: Settings, val onClose: () -> Unit) : UiSurface {
    private var w = 412f; private var h = 900f; private var top = 24f; private var bottom = 16f
    private var simMs = System.currentTimeMillis()
    private var downX = 0f; private var downY = 0f; private var lastX = 0f; private var dragging = false
    private val title = when (id) { "moon" -> "ماه"; "earth" -> "زمین"; "sky" -> "آسمان امشب"; else -> "منظومه شمسی" }

    override fun layout(wDp: Float, hDp: Float, top: Float, bottom: Float) { w = wDp; h = hDp; this.top = top; this.bottom = bottom }

    override fun draw(g: G2) {
        g.rect(0f, 0f, w, h, 0xFF000000.toInt())
        g.rect(0f, 0f, w, h, 0xFF000000.toInt())   // plain black sky behind the 2D scene (the random decorative star layer was removed)
        try {
            when (id) { "moon" -> moon(g); "earth" -> earth(g); "sky" -> sky(g); else -> solar(g) }
        } catch (t: Throwable) { g.text("نمایش در دسترس نیست", w / 2, h / 2, 15f, Theme.TEXT2, 0, 1) }
        // header
        g.gradRRect(0f, 0f, w, top + 90f, 0f, 0f, 0f, 0f, top + 90f, intArrayOf(0xB3000000.toInt(), 0x00000000))
        g.circle(w - 40f, top + 34f, 22f, 0x99100D1A.toInt()); GlassCard.glass(g, w - 62f, top + 12f, 44f, 44f, 22f); Icons.draw(g, "back", w - 40f, top + 34f, 20f, Theme.TEXT, 2f)
        g.glowText(title, w - 76f, top + 26f, 22f, Theme.TEXT, C.a(Theme.accent, .5f), 10f, 1, 2)
        val t = Instant.ofEpochMilli(simMs).atZone(Settings.primary?.let { WLegacy.zone(it) } ?: ZoneId.systemDefault())
        g.text(Fa.d(String.format("%04d/%02d/%02d  %02d:%02d", t.year, t.monthValue, t.dayOfMonth, t.hour, t.minute)) + " · نمای دوبعدی", w - 76f, top + 52f, 12f, Theme.accent, 1, 1)
        g.text("برای جابه‌جایی در زمان، افقی بکشید", w / 2, h - bottom - 24f, 12f, Theme.TEXT3, 0, 0)
    }

    private fun moon(g: G2) {
        val m = Providers.moon.moon(simMs)
        val cx = w / 2; val cy = h * .45f; val r = min(w, h) * .36f
        g.radial(cx, cy, r * 1.6f, intArrayOf(0x22FFFFFF, 0x00FFFFFF))
        g.planet("tex/moon.webp", cx, cy, r, if (m.phaseDeg < 180) 0f else 180f, m.illumination.toFloat())
        info(g, listOf("روشنایی ${Fa.d((m.illumination * 100).roundToInt())}٪ · سن ${Fa.d(String.format("%.1f", m.ageDays))} روز",
            "فاصله ${Fa.d((m.moonGeoKm.len()).roundToInt())} کیلومتر"))
    }

    private fun earth(g: G2) {
        val ss = Providers.earthSun.subsolar(simMs)
        val cx = w / 2; val cy = h * .45f; val r = min(w, h) * .36f
        g.radial(cx, cy, r * 1.25f, intArrayOf(0x405CB8FF, 0x005CB8FF))
        // light direction: sub-solar longitude relative to the user's meridian
        val lon0 = if (s.hasPlace) s.lon else 0f   // v13.1.5: no city → the globe faces longitude 0 and no «مکان شما» line
        val rel = ((ss[1] - lon0 + 540) % 360 - 180).toFloat()
        g.planet(ir.nojum.calendar.gfx.data.EarthTex.day, cx, cy, r, 270f + rel, .5f, lon0)
        info(g, listOf("نقطه‌ی زیر خورشید: عرض ${Fa.d(String.format("%.1f", ss[0]))}° · طول ${Fa.d(String.format("%.1f", ss[1]))}°", if (s.hasPlace) "مکان شما: ${s.placeName}" else NoCity.TITLE))
    }

    private fun solar(g: G2) {
        val cx = w / 2; val cy = h * .47f; val maxR = min(w, h) * .45f
        g.radial(cx, cy, 40f, intArrayOf(0xFFFFE9A8.toInt(), 0x80FFB347.toInt(), 0x00FF8C00)); g.circle(cx, cy, 9f, 0xFFFFF4D6.toInt())
        fun sc(au: Double) = (maxR * (au.pow(0.5) / 30.0.pow(0.5))).toFloat()
        for (b in Body.values()) {
            val p = Providers.planets.helio(b, simMs)
            val rr = sc(sqrt(p.x * p.x + p.y * p.y))
            g.strokeCircle(cx, cy, rr, .8f, C.a(Theme.accent, .22f))
            val a = atan2(p.y, p.x)
            val x = cx + rr * cos(a).toFloat(); val y = cy - rr * sin(a).toFloat()
            val pr = when (b) { Body.JUPITER, Body.SATURN -> 9f; Body.URANUS, Body.NEPTUNE -> 7f; else -> 5.5f }
            g.planet(b.tex, x, y, pr, 200f, .95f)
            g.text(b.fa, x, y + pr + 10f, 10.5f, Theme.TEXT2, 0, 1)
        }
        info(g, listOf("نمای از بالا · فاصله‌ها فشرده (ریشه‌ی دوم)", "موقعیت واقعی سیارات در تاریخ نمایش‌داده‌شده"))
    }

    private fun sky(g: G2) {
        val cx = w / 2; val cy = h * .46f; val R = min(w, h) * .45f
        g.circle(cx, cy, R, 0xFF070B1A.toInt()); g.strokeCircle(cx, cy, R, 1.2f, C.a(Theme.accent, .5f))
        if (!s.hasPlace) { NoCity.paint(g, cx - R, cy - 20f, 2 * R, 40f, Theme.TEXT, 16f); info(g, listOf("آسمان بالای سر شما", "برای این نما شهر خود را در برنامه انتخاب کنید")); return }
        val lat = Math.toRadians(s.lat.toDouble()); val lst = Providers.skyBodies.lst(simMs, s.lon.toDouble())
        fun proj(ra: Double, dec: Double): FloatArray? {
            val ha = lst - ra
            val alt = asin(sin(lat) * sin(dec) + cos(lat) * cos(dec) * cos(ha))
            if (alt < 0) return null
            val az = atan2(-cos(dec) * sin(ha), sin(dec) * cos(lat) - cos(dec) * sin(lat) * cos(ha))
            val rr = R * tan((PI / 2 - alt) / 2).toFloat()
            return floatArrayOf(cx - rr * sin(az).toFloat(), cy - rr * cos(az).toFloat())   // north up, east left (looking up)
        }
        val st = Providers.sky.stars; val n = st.size / 4
        val pts = arrayOfNulls<FloatArray>(n)
        for (i in 0 until n) { val p = proj(st[i * 4].toDouble(), st[i * 4 + 1].toDouble()) ?: continue; pts[i] = p
            val mag = st[i * 4 + 2]; if (mag > 5f) continue
            g.circle(p[0], p[1], (2.6f - mag * .42f).coerceAtLeast(.5f), C.a(-1, (1f - mag / 6f).coerceIn(.25f, 1f))) }
        val ln = Providers.sky.lines
        for (k in 0 until ln.size / 2) { val a = pts.getOrNull(ln[k * 2]) ?: continue; val b = pts.getOrNull(ln[k * 2 + 1]) ?: continue; g.line(a[0], a[1], b[0], b[1], .7f, C.a(Theme.accent, .35f)) }
        for (b in Providers.skyBodies.bodies(simMs)) { val p = proj(b.raRad, b.decRad) ?: continue
            val c = when (b.kind) { 0 -> 0xFFFFD27A.toInt(); 1 -> 0xFFE8ECF5.toInt(); else -> Theme.accent }
            g.radial(p[0], p[1], 12f, intArrayOf(C.a(c, .6f), C.a(c, 0f))); g.circle(p[0], p[1], 3.5f, c); g.text(b.nameFa, p[0], p[1] - 12f, 11f, c, 0, 1) }
        g.text("شمال", cx, cy - R - 12f, 12f, Theme.TEXT2, 0, 1); g.text("جنوب", cx, cy + R + 12f, 12f, Theme.TEXT2, 0, 1)
        g.text("شرق", cx - R + 8f, cy, 12f, Theme.TEXT2, -1, 1); g.text("غرب", cx + R - 8f, cy, 12f, Theme.TEXT2, 1, 1)
        info(g, listOf("آسمان بالای سر ${s.placeName}", "ستارگان تا قدر ۵ و صورت‌های فلکی"))
    }

    private fun info(g: G2, lines: List<String>) {
        val ch = 18f + lines.size * 22f; val cy = h - bottom - 56f - ch
        g.rrect(16f, cy, w - 32f, ch, 18f, 0x990B0914.toInt()); GlassCard.glass(g, 16f, cy, w - 32f, ch, 18f)
        for ((i, s) in lines.withIndex()) g.text(s, w - 30f, cy + 20f + i * 22f, 12.5f, if (i == 0) Theme.TEXT else Theme.TEXT2, 1, if (i == 0) 1 else 0)
    }

    override fun touch(e: TouchEvent): Boolean {
        when (e.type) {
            Ev.DOWN -> { downX = e.x; downY = e.y; lastX = e.x; dragging = false }
            Ev.MOVE -> { if (abs(e.x - downX) > 8f) dragging = true
                if (dragging) { val step = if (id == "solar") 86400000L * 3 else 600000L; simMs -= ((e.x - lastX) * step).toLong(); lastX = e.x; Ui.frame() } }
            Ev.UP -> { if (!dragging && e.x > w - 70f && e.y < top + 64f) onClose() }
            else -> {}
        }
        return true
    }
    override fun back(): Boolean { onClose(); return true }
}
