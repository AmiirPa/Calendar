package ir.nojum.calendar.gfx.ui.occasion

import ir.nojum.calendar.gfx.ui.*
import kotlin.math.*

/**
 * Shab-e Yalda: the longest night seen through a Persian arched window with a girih lattice (moon, stars, snowy hills, snow
 * falling outside), and inside a korsi under a termeh quilt with a split pomegranate (seeds glint), a watermelon slice, the
 * Divan of Hafez, a bowl of ajil, a glass of tea with rising steam and an oil lamp whose flicker breathes light on the wall.
 */
class YaldaScene : SceneBase("yalda") {
    private val wallD = intArrayOf(0xFF2A130F.toInt(), 0xFF3E1C14.toInt(), 0xFF2A120E.toInt())
    private val wallL = intArrayOf(0xFFE9CDB0.toInt(), 0xFFF2DCC2.toInt(), 0xFFE2C0A0.toInt())
    private val nightD = intArrayOf(0xFF050818.toInt(), 0xFF0E1838.toInt(), 0xFF1E2C56.toInt())
    private val nightL = intArrayOf(0xFF1A2A5A.toInt(), 0xFF34508A.toInt(), 0xFF6A84B8.toInt())
    private val dawn = intArrayOf(0xFF2A3A7A.toInt(), 0xFFB07A9A.toInt(), 0xFFFFC890.toInt())
    private val quilt = intArrayOf(0xFF8A1A22.toInt(), 0xFF5C0E16.toInt())
    private val bookC = intArrayOf(0xFF5A2A16.toInt(), 0xFF7A3A1E.toInt())
    private val glass = intArrayOf(0x99FFFFFF.toInt(), 0x55FFFFFF)
    private val moonPath = Path2(); private val moonKey = FloatArray(2) { -1f }; private val tmp = Path2()
    private val wx = 112f; private val ww = 62f
    private val korsiY get() = H * .64f

    override fun background(g: G2) {
        g.gradRRect(0f, 0f, W, H, 0f, 0f, 0f, W, 0f, if (dk) wallD else wallL)
        // window: night outside (clipped to the arch)
        val top = 30f; val bot = korsiY
        g.save()
        g.translate(wx, top + 62f); g.scale(ww, (bot - top - 62f).coerceAtLeast(10f)); g.clipPath(OA.arch); g.scale(1f / ww, 1f / (bot - top - 62f).coerceAtLeast(10f)); g.translate(-wx, -(top + 62f))
        // v13.1.6: 1 Dey (variant 1) — the morning after the longest night: dawn breaks behind the hills, the sun rising
        if (cx.variant == 1) { OA.vgrad(g, wx - ww, 0f, ww * 2, bot, dawn); OA.stars(g, W, bot * .5f, 0f, 30, .5f, .5f, 5)
            OA.glow(g, wx - 14f, bot - 10f, 70f, 0xAAFFC070.toInt(), 1f); g.circle(wx - 14f, bot - 12f, 10f, 0xFFFFE6A0.toInt()) }
        else { OA.vgrad(g, wx - ww, 0f, ww * 2, bot, if (dk) nightD else nightL)
        OA.stars(g, W, bot, 0f, 110, .9f, 1f, 5) }
        OA.ridge(g, W, bot - 6f, 16f, 41, .5f, if (dk) 0xFFB8C4DC.toInt() else 0xFFDCE6F4.toInt(), 0, .35f, tmp)
        OA.ridge(g, W, bot + 4f, 10f, 43, .4f, if (dk) 0xFFD8E0F0.toInt() else 0xFFF2F6FC.toInt(), 0, -1f, tmp)
        // distant village lights
        for (i in 0 until 6) g.circle(wx - 40f + i * 15f + OA.hash(i) * 6f, bot - 5f - OA.hash(i + 3) * 3f, .8f, 0xFFFFD27A.toInt())
        g.restore()
        // frame + lattice
        val frame = if (dk) 0xFF4A2A18.toInt() else 0xFF8A5A3A.toInt()
        latticeFrame(g, top, bot, frame)
        // niche shadow at the korsi line
        OA.glow(g, W * .5f, korsiY + 10f, W * .7f, if (dk) 0x55000000 else 0x33000000, 1f)
    }
    private fun latticeFrame(g: G2, top: Float, bot: Float, frame: Int) {
        // outer frame drawn as the arch outline (stroke) + mullions
        g.save(); g.translate(wx, top + 62f); val sy = bot - top - 62f; g.scale(ww, sy)
        g.strokePath(OA.arch, 5f / ww, frame)
        g.restore()
        g.line(wx, top + 62f - sy(top, bot) * 1.25f + 2f, wx, bot, 1.6f, frame)
        g.line(wx - ww, top + 62f, wx + ww, top + 62f, 1.6f, frame)
        // girih: small eight-point stars at intersections in the arch head
        g.save(); g.translate(wx, top + 42f); g.scale(9f, 9f); g.strokePath(OA.star8, .16f, frame); g.restore()
        g.save(); g.translate(wx - ww * .5f, top + 70f + (bot - top - 62f) * .4f); g.scale(7f, 7f); g.strokePath(OA.star8, .18f, frame); g.restore()
        g.save(); g.translate(wx + ww * .5f, top + 70f + (bot - top - 62f) * .4f); g.scale(7f, 7f); g.strokePath(OA.star8, .18f, frame); g.restore()
        g.rect(wx - ww - 8f, bot - 3f, ww * 2 + 16f, 5f, frame)
    }
    private fun sy(top: Float, bot: Float) = bot - top - 62f

    override fun animate(g: G2, t: Float) {
        val top = 30f; val bot = korsiY; val shy = bot - top - 62f
        // moon + falling snow outside (clipped)
        g.save(); g.translate(wx, top + 62f); g.scale(ww, shy); g.clipPath(OA.arch); g.scale(1f / ww, 1f / shy); g.translate(-wx, -(top + 62f))
        if (cx.variant == 1) OA.glow(g, wx - 14f, bot - 12f, 30f + 4f * sin(t * .8f), 0x66FFE0A0, 1f)   // v13.1.6: the new sun breathes
        else OA.moon(g, wx + 26f, top + 28f, 11f, max(cx.moonIllum, .55f).coerceAtMost(1f), cx.waxing, 0xFFFFF4D6.toInt(), if (dk) 0xFF1A2440.toInt() else 0xFF3A5080.toInt(), 1f, moonPath, moonKey)
        for (i in 0 until n(40)) { val d = .4f + OA.hash(i + 400) * .8f
            val x = wx - ww + OA.wrap(OA.hash(i + 410) * ww * 2 + sin(t * .8f + i) * 6f + t * 4f, ww * 2)
            val y = OA.wrap(OA.hash(i + 420) * bot + t * 10f * d, bot)
            g.circle(x, y, .6f + d * .7f, C.a(-1, .55f + .4f * d)) }
        g.restore()
        latticeFrame(g, top, bot, if (dk) 0xFF4A2A18.toInt() else 0xFF8A5A3A.toInt())
        // lamp light breathing on the wall
        val fl = OA.n1(t * 6.5f, 1f) * .5f + OA.n1(t * 13f, 3f) * .25f
        OA.glow(g, 318f, bot - 40f, 150f, if (dk) 0x66FF9A3A else 0x44FFB060, .8f + fl * .15f)
        // korsi quilt
        g.gradRRect(-6f, bot + 4f, W + 12f, H - bot, 18f, 0f, bot, 0f, H, quilt)
        g.rrect(0f, bot - 4f, W, 14f, 6f, if (dk) 0xFFEFE2CC.toInt() else 0xFFF8EEDC.toInt())   // white termeh table-cloth on top
        g.line(0f, bot + 9f, W, bot + 9f, 1f, 0xFFD2A24A.toInt())
        for (i in 0 until 10) { val x = 18f + i * 36f; boteh(g, x, bot + 34f + (i % 2) * 14f, 6f, if (i % 2 == 0) 25f else -25f) }
        for (i in 0 until 8) { val x = 20f + i * 46f; g.line(x, bot + 12f, x + 6f, H, .8f, 0x33000000) }   // quilt folds
        // items
        divan(g, 46f, bot + 2f)
        ajil(g, 92f, bot + 4f)
        pomegranates(g, 146f, bot + 2f, t)
        watermelon(g, 214f, bot + 4f)
        tea(g, 262f, bot + 4f, t)
        lamp(g, 318f, bot + 2f, t, fl)
    }
    private fun boteh(g: G2, x: Float, y: Float, s: Float, rot: Float) {
        val gold = 0xFFD2A24A.toInt()
        g.save(); g.translate(x, y); g.rotate(rot); g.save(); g.scale(s, s * 1.35f); g.fillPath(OA.drop, C.a(gold, .7f)); g.restore()
        g.save(); g.translate(0f, s * .12f); g.scale(s * .6f, s * .85f); g.fillPath(OA.drop, 0xFF6A1018.toInt()); g.restore()
        g.strokeArc(s * .35f, -s * 1.35f, s * .38f, 90f, 200f, s * .16f, C.a(gold, .7f)); g.restore()
    }
    private fun divan(g: G2, x: Float, y: Float) {
        // standing open book (Hafez) behind
        g.save(); g.translate(x, y - 2f); g.scale(1.15f, 1.15f)
        g.gradRRect(-22f, -30f, 22f, 30f, 2f, -22f, 0f, 0f, 0f, bookC); g.gradRRect(0f, -30f, 22f, 30f, 2f, 0f, 0f, 22f, 0f, bookC)
        g.rrect(-19f, -27f, 18f, 24f, 1f, 0xFFF4E8CC.toInt()); g.rrect(1f, -27f, 18f, 24f, 1f, 0xFFF4E8CC.toInt())
        for (i in 0 until 5) { g.line(-17f, -22f + i * 4f, -4f, -22f + i * 4f, .6f, 0x887A5A3A.toInt()); g.line(3f, -22f + i * 4f, 16f, -22f + i * 4f, .6f, 0x887A5A3A.toInt()) }
        g.rrect(-17f, -26f, 14f, 3f, .8f, 0xFF2E6A8A.toInt()); g.rrect(3f, -26f, 14f, 3f, .8f, 0xFF2E6A8A.toInt())
        g.rrect(-24f, -2f, 48f, 4f, 1.5f, bookC[0])
        g.restore()
    }
    private fun ajil(g: G2, x: Float, y: Float) {
        g.gradRRect(x - 15f, y - 8f, 30f, 10f, 5f, x - 15f, 0f, x + 15f, 0f, intArrayOfC)
        for (i in 0 until 16) { val px = x - 12f + OA.hash(i + 500) * 24f; val py = y - 9f - OA.hash(i + 520) * 5f * (1f - abs(px - x) / 14f)
            val c = when (i % 4) { 0 -> 0xFFD8B47A.toInt(); 1 -> 0xFF8AB04A.toInt(); 2 -> 0xFF9A5A2E.toInt(); else -> 0xFFF0E0C0.toInt() }
            OA.ellipse(g, px, py, 2.4f, 1.6f, c) }
    }
    private val intArrayOfC = intArrayOf(0xFF2A5A8A.toInt(), 0xFF3E7AB0.toInt())
    private fun pomegranates(g: G2, x: Float, y: Float, t: Float) {
        // whole pomegranate
        OA.ellipse(g, x - 10f, y + 1f, 14f, 3f, 0x44000000)
        g.save(); g.translate(x - 12f, y - 13f); g.scale(13f, 13f); g.fillPath(OA.pomegranate, 0xFFB01828.toInt()); g.restore()
        g.radial(x - 17f, y - 19f, 9f, OA.ramp(0x77FF8070))
        g.circle(x - 18f, y - 20f, 1.6f, 0xAAFFFFFF.toInt())
        // split half showing arils (seeds glint)
        val hx = x + 14f; val hy = y - 6f
        OA.ellipse(g, hx, hy + 6f, 13f, 3f, 0x44000000)
        OA.ellipse(g, hx, hy, 12f, 8f, 0xFFA8161E.toInt()); OA.ellipse(g, hx, hy - 1f, 10.5f, 6.4f, 0xFFF2D8B8.toInt())
        var k = 0
        for (r in 0 until 4) for (c in 0 until 7) { val px = hx - 8f + c * 2.7f + (r % 2) * 1.3f; val py = hy - 4.5f + r * 2.6f
            if (((px - hx) / 10f).let { it * it } + ((py - hy + 1f) / 6f).let { it * it } > .9f) continue
            g.circle(px, py, 1.25f, 0xFFC4102A.toInt()); g.circle(px - .35f, py - .35f, .4f, 0xAAFFFFFF.toInt())
            val tw = OA.fract(t * .35f + OA.hash(k + 600)); if (tw < .06f) { val a = sin(tw / .06f * PI.toFloat()); g.line(px - 2.4f * a, py - .4f, px + 2.4f * a, py - .4f, .5f, C.a(-1, a)); g.line(px - .4f, py - 2.4f * a, px - .4f, py + 2.4f * a, .5f, C.a(-1, a)) }
            k++ }
        // loose arils on the cloth
        for (i in 0 until 5) g.circle(hx - 10f + i * 4.5f, y + 2f + (i % 2), 1.2f, 0xFFC4102A.toInt())
    }
    private fun watermelon(g: G2, x: Float, y: Float) {
        g.save(); g.translate(x, y - 2f)
        OA.ellipse(g, 0f, 3f, 20f, 3f, 0x44000000)
        g.strokeArc(0f, -22f, 22f, 20f, 140f, 4.5f, 0xFF2E7A3A.toInt(), false)
        g.strokeArc(0f, -22f, 19.2f, 22f, 136f, 2.2f, 0xFFE8F0D0.toInt(), false)
        wedge.let { g.fillPath(it, 0xFFE8344A.toInt()) }
        for (i in 0 until 7) { val a = (35f + i * 18f) * .01745f; val rr = 11f + (i % 2) * 3f
            OA.shape(g, OA.drop, cos(a) * rr, -22f + sin(a) * rr, .9f, 1.3f, (a / .01745f) - 90f, 0xFF1A1010.toInt()) }
        g.restore()
    }
    private val wedge = Path2().also { p -> p.moveTo(0f, -22f); for (i in 0..12) { val a = (22f + i * 136f / 12f) * .01745f; p.lineTo(cos(a) * 18f, -22f + sin(a) * 18f) }; p.close() }
    private fun tea(g: G2, x: Float, y: Float, t: Float) {
        OA.ellipse(g, x, y + 1f, 11f, 2.6f, 0xFFD8C8A8.toInt())                                   // saucer
        g.save(); g.translate(x, y - 1f)
        val p = teaGlass; g.fillPath(p, 0x55FFF0E0)
        g.save(); g.clipPath(p); g.rect(-8f, -12f, 16f, 13f, 0xEE9A3A12.toInt()); g.restore()
        g.strokePath(p, .6f, 0xAAFFFFFF.toInt()); g.line(-4f, -14f, -3f, -3f, .8f, 0x66FFFFFF)
        g.restore()
        // steam: three wisps rising, drifting and fading
        for (k in 0 until 3) { val ph = OA.fract(t * .35f + k / 3f)
            var py = y - 18f; var px = x + (k - 1) * 2.5f
            for (s in 0 until 8) { val u = s / 8f; val yy = y - 18f - (ph * 18f + u * 14f)
                val xx = x + (k - 1) * 2.5f + sin(t * 1.6f + u * 6f + k) * (1.5f + u * 3f)
                val a = (1f - ph) * (1f - u) * .5f
                if (s > 0) g.line(px, py, xx, yy, 1.4f, C.a(-1, a)); px = xx; py = yy } }
    }
    private val teaGlass = Path2().moveTo(-6f, -16f).cubicTo(-4f, -12f, -6.5f, -6f, -4.5f, 0f).lineTo(4.5f, 0f).cubicTo(6.5f, -6f, 4f, -12f, 6f, -16f).close()
    private fun lamp(g: G2, x: Float, y: Float, t: Float, fl: Float) {
        // brass oil lamp with glass chimney
        val brass = 0xFFC08A3A.toInt(); val brassD = 0xFF8A5A22.toInt()
        OA.ellipse(g, x, y + 1f, 14f, 3f, 0x55000000)
        OA.ellipse(g, x, y - 3f, 12f, 4f, brassD); g.rrect(x - 3f, y - 14f, 6f, 11f, 2f, brass); OA.ellipse(g, x, y - 18f, 11f, 6f, brass)
        OA.ellipse(g, x - 3f, y - 20f, 4f, 1.6f, 0x88FFFFFF.toInt())
        OA.flame(g, x, y - 26f, 13f, t, 4.2f, .6f)
        g.save(); g.translate(x, y - 24f); g.scale(9f, 22f); g.translate(0f, -1f); g.fillPath(chimney, C.a(0xFFFFE8C0.toInt(), .18f)); g.strokePath(chimney, .05f, 0x66FFFFFF); g.restore()
    }
    private val chimney = Path2().moveTo(-.45f, 1f).cubicTo(-1.1f, .7f, -1.1f, .1f, -.45f, -.2f).lineTo(-.4f, -1f).lineTo(.4f, -1f).lineTo(.45f, -.2f).cubicTo(1.1f, .1f, 1.1f, .7f, .45f, 1f).close()
}
