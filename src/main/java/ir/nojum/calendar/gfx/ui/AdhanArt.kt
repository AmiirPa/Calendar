package ir.nojum.calendar.gfx.ui

import kotlin.math.*

/**
 * v12 full-screen adhan screen (AdhanActivity hosts it; pure G2 so it is rendered on the JVM for review).
 * Layout is ZONED so text never meets the artwork: [title + time] top band · [artwork] middle band · [swipe-to-stop] bottom band.
 * Sky follows the prayer: Fajr dawn glow (Sun below the horizon), no invented Moon,
 * Dhuhr/Asr daylight with the Sun, Maghrib sunset glow, Isha night with stars. Styles (adhan.style):
 *   0 «مسجد» mosque silhouette · 1 «شمسه» rotating eight-point rosette · 2 «افق» horizon + sun/stars only · 3 «مینیمال» large time
 * Dismiss: drag the knob across the track (either direction in RTL), or fling the screen upward; back also stops.
 */
class AdhanArt(val title: String, val sub: String, val prayer: Int, var style: Int, val nowText: () -> String, val onStop: () -> Unit) : UiSurface {
    companion object { val STYLES = listOf("مسجد", "شمسه", "افق", "مینیمال") }
    private var w = 0f; private var h = 0f; private var top = 24f; private var bottom = 16f
    private val t0 = Ui.now
    private val rnd = java.util.Random(1405)
    private val stars = List(160) { floatArrayOf(rnd.nextFloat(), rnd.nextFloat() * .62f, .4f + rnd.nextFloat() * 1.2f, rnd.nextFloat() * 6.28f) }
    private var knob = 0f; private var dragging = false; private var downX = 0f; private var downY = 0f; private var downT = 0L; private var stopped = false
    override fun layout(wDp: Float, hDp: Float, top: Float, bottom: Float) { w = wDp; h = hDp; this.top = top; this.bottom = bottom }

    private fun sky(): IntArray = when (prayer) {
        0 -> intArrayOf(0xFF0A0F2E.toInt(), 0xFF2B2F72.toInt(), 0xFF8E5A86.toInt(), 0xFFF0A070.toInt())
        1, 2 -> intArrayOf(0xFF1F5FA8.toInt(), 0xFF4C93D8.toInt(), 0xFF9CCBF0.toInt(), 0xFFDDEEFA.toInt())
        3 -> intArrayOf(0xFF241640.toInt(), 0xFF6A2E62.toInt(), 0xFFD8604A.toInt(), 0xFFFFB55E.toInt())
        else -> intArrayOf(0xFF02040F.toInt(), 0xFF070C26.toInt(), 0xFF101A44.toInt(), 0xFF1A2456.toInt())
    }
    private val day get() = prayer == 1 || prayer == 2

    override fun draw(g: G2) {
        val t = 0f   // 13.2.1: the adhan screen is static (no twinkling / pulsing animation)
        val ink = if (day) 0xFF0E1E3A.toInt() else 0xFFFFF4DA.toInt(); val ink2 = if (day) 0xCC0E1E3A.toInt() else 0xCCFFFFFF.toInt()
        val gold = if (day) 0xFF6A3A00.toInt() else 0xFFFFD27A.toInt()
        g.gradRRect(0f, 0f, w, h, 0f, 0f, 0f, 0f, h, sky(), floatArrayOf(0f, .35f, .7f, 1f))
        if (!day) { val fade = if (prayer == 0) .55f else 1f
            for (s in stars) { if (top + s[1] * h * .55f < top + 170f) continue; val a = ((.45f + .55f * sin(t * s[2] + s[3])) * fade).coerceIn(0f, 1f); g.circle(s[0] * w, top + s[1] * h * .55f, s[2] * .7f, C.a(-1, a)) } }
        // ---- zones
        val titleTop = top + 28f
        val trackH = 64f; val trackY = h - bottom - 28f - trackH
        val artTop = titleTop + 150f; val artBot = trackY - 24f
        // ---- artwork (middle band only)
        val cx = w / 2; val artH = artBot - artTop
        when (style) {
            1 -> rosette(g, cx, artTop + artH * .5f, min(w * .36f, artH * .42f), t, gold)
            2 -> horizon(g, artTop, artBot, t)
            3 -> { val big = nowText(); g.glowText(big, cx, artTop + artH * .45f, min(96f, w * .26f), ink, C.a(gold, .5f), 18f, 0, 2) }
            else -> mosque(g, artTop, artBot, t, gold)
        }
        // ---- text (top band)
        val a = (t / .9f).coerceIn(0f, 1f)
        g.save(); g.alphaLayer(a)
        g.textFit(title, cx, titleTop + 22f, w - 40f, 34f, ink, 0, 2)
        g.textFit(sub, cx, titleTop + 66f, w - 40f, 16f, ink2, 0, 1)
        g.textFit("حَیَّ عَلَى الصَّلَاة", cx, titleTop + 108f, w - 40f, 22f, C.a(gold, .75f + .25f * sin(t * 2.2f)), 0, 11)
        g.restore()
        // ---- swipe to stop (bottom band)
        val tx = 24f; val tw = w - 48f; val kr = trackH / 2 - 6f
        g.rrect(tx, trackY, tw, trackH, trackH / 2, if (day) 0x33FFFFFF else 0x26FFFFFF); g.strokeRRect(tx, trackY, tw, trackH, trackH / 2, 1.4f, C.a(gold, .7f))
        if (!dragging && !stopped) knob = approach(knob, 0f, 10f)
        val kx = tx + tw - trackH / 2 - knob * (tw - trackH)
        val hint = "برای قطع اذان بکشید"
        g.save(); g.alphaLayer((1f - knob * 1.6f).coerceIn(0f, 1f)); g.textFit(hint, tx + (tw - trackH) / 2, trackY + trackH / 2, tw - trackH - 20f, 15f, ink2, 0, 1); g.restore()
        g.circle(kx, trackY + trackH / 2, kr, gold); g.text("‹", kx, trackY + trackH / 2 - 1f, 26f, if (day) -1 else 0xFF1A1206.toInt(), 0, 2)
        // 13.2.1: no continuous frame loop — touches request their own frames
    }

    private fun approach(v: Float, target: Float, k: Float) = target   // 13.2.1: no spring-back animation

    private fun crescent(g: G2, cx: Float, cy: Float, r: Float, col: Int) {
        // a true crescent outline (two arcs), not a disc covered by a sky-coloured disc
        val p = Path2(); val n = 40
        for (i in 0..n) { val a = -PI / 2 + PI * i / n; val x = cx + r * cos(a).toFloat(); val y = cy + r * sin(a).toFloat(); if (i == 0) p.moveTo(x, y) else p.lineTo(x, y) }
        for (i in n downTo 0) { val a = -PI / 2 + PI * i / n; val x = cx + r * .45f * cos(a).toFloat(); val y = cy + r * sin(a).toFloat(); p.lineTo(x, y) }
        p.close(); g.fillPath(p, col)
    }
    private fun celestial(g: G2, cx: Float, cy: Float, r: Float) {
        if (day) { g.radial(cx, cy, r * 2.6f, intArrayOf(0x66FFF6D0, 0x00FFF6D0)); g.circle(cx, cy, r, 0xFFFFF8E2.toInt()) }
        else if (prayer == 3) { g.radial(cx, cy, r * 2.8f, intArrayOf(0x88FFB060.toInt(), 0x00FFB060)); g.circle(cx, cy, r, 0xFFFFD6A0.toInt()) }
        else if (prayer == 0) g.radial(cx, cy + r * 3f, r * 3.2f, intArrayOf(0x55FFB070, 0x00FFB070))   // dawn glow: the Sun is still below the horizon
        // Isha: no Moon is drawn — its real position is not known on this screen, so none is invented
    }
    private fun mosque(g: G2, y0: Float, y1: Float, t: Float, gold: Int) {
        val base = y1; val hh = y1 - y0; val cx = w / 2
        celestial(g, cx + w * .26f, y0 + hh * .12f, min(26f, hh * .08f))
        val sil = if (day) 0xFF16324F.toInt() else 0xFF04050E.toInt()
        val dw = min(w * .3f, hh * .42f); val dh = dw * .95f
        val drum = base - hh * .18f
        g.rect(cx - dw, drum, dw * 2, base - drum, sil)
        val dome = Path2().moveTo(cx - dw * .92f, drum).cubicTo(cx - dw * .98f, drum - dh * .9f, cx - dw * .2f, drum - dh, cx, drum - dh * 1.08f)
            .cubicTo(cx + dw * .2f, drum - dh, cx + dw * .98f, drum - dh * .9f, cx + dw * .92f, drum).close(); g.fillPath(dome, sil)
        g.rect(cx - 1.5f, drum - dh * 1.08f - 22f, 3f, 22f, sil); crescent(g, cx, drum - dh * 1.08f - 28f, 7f, sil)
        for (sx in listOf(cx - dw * 1.45f, cx + dw * 1.45f)) { val mh = hh * .78f; val mw = 16f
            g.rect(sx - mw / 2, base - mh, mw, mh, sil); g.rect(sx - mw / 2 - 5f, base - mh * .78f, mw + 10f, 6f, sil); g.rect(sx - mw / 2 - 4f, base - mh * .5f, mw + 8f, 5f, sil)
            g.fillPath(Path2().moveTo(sx - mw / 2, base - mh).lineTo(sx, base - mh - 22f).lineTo(sx + mw / 2, base - mh).close(), sil) }
        // lit windows
        for (k in -2..2) g.rrect(cx + k * dw * .32f - 5f, drum + (base - drum) * .3f, 10f, (base - drum) * .45f, 5f, C.a(gold, .55f + .2f * sin(t * 1.5f + k)))
        g.rect(0f, base, w, h - base, sil)
    }
    private fun rosette(g: G2, cx: Float, cy: Float, R: Float, t: Float, gold: Int) {
        g.radial(cx, cy, R * 1.3f, intArrayOf(C.a(gold, .25f + .1f * sin(t * 2f)), C.a(gold, 0f)))
        for (k in 0 until 3) { val rr = R * (1f - k * .22f); val rot = t * (if (k % 2 == 0) 8f else -6f)
            val p = Path2(); for (i in 0 until 16) { val a = Math.toRadians(rot + 22.5 * i - 90.0); val r2 = if (i % 2 == 0) rr else rr * .78f
                val x = cx + r2 * cos(a).toFloat(); val y = cy + r2 * sin(a).toFloat(); if (i == 0) p.moveTo(x, y) else p.lineTo(x, y) }; p.close()
            g.strokePath(p, 1.8f, C.a(gold, .8f - k * .2f)) }
        celestial(g, cx, cy, R * .22f)
    }
    private fun horizon(g: G2, y0: Float, y1: Float, t: Float) {
        val hy = y0 + (y1 - y0) * .72f
        val sunY = when (prayer) { 0 -> hy + 6f; 1 -> y0 + (y1 - y0) * .12f; 2 -> y0 + (y1 - y0) * .35f; 3 -> hy - 4f; else -> hy + 40f }
        g.radial(w / 2, hy, w * .7f, intArrayOf(C.a(if (day) -1 else 0xFFFFB060.toInt(), if (prayer == 0 || prayer == 3) .35f else .12f), 0x00FFFFFF))
        g.save(); g.clipRect(0f, 0f, w, hy); celestial(g, w * .62f, sunY, 22f); g.restore()
        g.gradRRect(0f, hy, w, y1 - hy + 40f, 0f, 0f, hy, 0f, y1, intArrayOf(if (day) 0xFF2E5B3A.toInt() else 0xFF05070F.toInt(), if (day) 0xFF1D3A26.toInt() else 0xFF020308.toInt()))
        g.rect(0f, y1 + 40f, w, h, if (day) 0xFF1D3A26.toInt() else 0xFF020308.toInt())
    }

    override fun touch(e: TouchEvent): Boolean {
        val trackH = 64f; val trackY = h - bottom - 28f - trackH; val tw = w - 48f
        when (e.type) {
            Ev.DOWN -> { downX = e.x; downY = e.y; downT = e.time; dragging = e.y in trackY - 20f..trackY + trackH + 20f }
            Ev.MOVE -> if (dragging) { knob = (abs(e.x - downX) / (tw - trackH)).coerceIn(0f, 1f) }
            Ev.UP, Ev.CANCEL -> {
                val fling = downY - e.y > h * .25f && e.time - downT < 600   // fling up anywhere
                if ((dragging && knob > .8f) || fling) { stopped = true; knob = 1f; onStop() }
                dragging = false }
        }
        Ui.frame(); return true
    }
    override fun back(): Boolean { onStop(); return true }
}
