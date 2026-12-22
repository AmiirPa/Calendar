package ir.nojum.calendar.gfx.ui.occasion

import ir.nojum.calendar.gfx.ui.*
import kotlin.math.*

/**
 * Nowruz — haft-sin on a termeh cloth: sabzeh (swaying, red ribbon), samanu, senjed, sib, sir, serkeh, sekkeh, painted eggs,
 * a glass bowl with two goldfish swimming (3-D turn, tail beat, bubbles), hyacinth, candles, a blossoming almond branch that
 * sways and sheds petals which tumble across the scene in three depth layers. Light = spring morning; dark = Nowruz eve.
 */
class NowruzScene : SceneBase("nowruz") {
    private val skyD = intArrayOf(0xFF1B2348.toInt(), 0xFF3A3466.toInt(), 0xFF8A5A78.toInt(), 0xFFE0A07E.toInt())
    private val skyL = intArrayOf(0xFFBFE0F5.toInt(), 0xFFDDEFF7.toInt(), 0xFFF8EEE4.toInt(), 0xFFFBE6D6.toInt())
    private val skyS = floatArrayOf(0f, .4f, .78f, 1f)
    private val clothTop = intArrayOf(0xFF8E1F2C.toInt(), 0xFFA82A35.toInt())
    private val clothFront = intArrayOf(0xFF8A1C28.toInt(), 0xFF5E1019.toInt())
    private val water = intArrayOf(0x8846B6E8.toInt(), 0xAA1C6FA8.toInt())
    private val bowlCer = intArrayOf(0xFFF4F1EA.toInt(), 0xFFCFD8E6.toInt())
    private val bottle = intArrayOf(0xCC7A3A10.toInt(), 0xEEB8641E.toInt(), 0xCC6A300C.toInt())
    private val waxW = intArrayOf(0xFFF3E9D8.toInt(), 0xFFFFFBF2.toInt(), 0xFFE2D5BE.toInt())
    private val tableY get() = H * .70f

    override fun background(g: G2) {
        OA.vgrad(g, 0f, 0f, W, H, if (dk) skyD else skyL, skyS)
        // distant orchard bokeh (blossoming trees out of focus)
        for (i in 0 until 26) { val x = OA.hash(i * 5 + 1) * W; val y = H * (.25f + OA.hash(i * 5 + 2) * .4f); val r = 10f + OA.hash(i * 5 + 3) * 26f
            val col = if (OA.hash(i * 5 + 4) < .6f) (if (dk) 0x55F2A7C8 else 0x66F7B8D0) else (if (dk) 0x449BD18A else 0x55B9E3A0)
            OA.glow(g, x, y, r, col.toInt(), 1f) }
        if (dk) OA.stars(g, W, H, 0f, 40, .45f, .7f, 3)
        // window light on the wall behind the table
        OA.glow(g, W * .5f, tableY - 10f, W * .55f, if (dk) 0x33FFD9A0 else 0x55FFFFFF, 1f)
        // table: termeh top + front drape
        val ty = tableY
        g.gradRRect(-4f, ty - 8f, W + 8f, 30f, 6f, 0f, ty - 8f, 0f, ty + 22f, clothTop)
        g.gradRRect(-4f, ty + 18f, W + 8f, H - ty, 0f, 0f, ty + 18f, 0f, H, clothFront)
        // boteh (paisley) pattern + gold border lines
        val gold = 0xFFE3B65A.toInt()
        g.line(0f, ty + 22f, W, ty + 22f, 1.2f, C.a(gold, .9f)); g.line(0f, ty + 26f, W, ty + 26f, .6f, C.a(gold, .6f))
        g.line(0f, H - 8f, W, H - 8f, .6f, C.a(gold, .6f))
        var row = 0; var yy = ty + 38f
        while (yy < H - 12f) { var x = if (row % 2 == 0) 16f else 34f
            while (x < W + 10f) { boteh(g, x, yy, 7.5f, if (row % 2 == 0) 25f else -25f, gold); x += 36f }
            yy += 22f; row++ }
        for (i in 0 until 60) { val fx = i * 6.2f; g.line(fx, H - 8f, fx + 1f, H, .7f, C.a(gold, .45f)) }
        // v13.1.6 perf: the haft-sin items that do not move are part of the cached layer
        samanu(g, 96f, ty + 6f); senjed(g, 132f, ty + 8f); apple(g, 266f, ty + 4f); garlic(g, 292f, ty + 7f); vinegar(g, 318f, ty + 6f); eggs(g, 150f, ty + 16f)
    }

    /** boteh jeqqe (paisley): teardrop with curled tip, inner teardrop and dots, in gold on the termeh. */
    private fun boteh(g: G2, x: Float, y: Float, s: Float, rot: Float, gold: Int) {
        g.save(); g.translate(x, y); g.rotate(rot)
        g.save(); g.scale(s, s * 1.35f); g.fillPath(OA.drop, C.a(gold, .75f)); g.restore()
        g.save(); g.translate(0f, s * .12f); g.scale(s * .62f, s * .85f); g.fillPath(OA.drop, 0xFF7A1622.toInt()); g.restore()
        g.save(); g.translate(0f, s * .2f); g.scale(s * .32f, s * .45f); g.fillPath(OA.drop, C.a(0xFF2E8A7A.toInt(), .9f)); g.restore()
        g.strokeArc(s * .35f, -s * 1.35f, s * .38f, 90f, 200f, s * .16f, C.a(gold, .75f))
        for (i in 0 until 5) { val a = (i * 36f + 200f) * .01745f; g.circle(cos(a) * s * .82f, s * .15f + sin(a) * s * .8f, s * .07f, C.a(gold, .6f)) }
        g.restore()
    }

    override fun animate(g: G2, t: Float) {
        val ty = tableY
        branch(g, t)
        petals(g, t, 0)
        candles(g, t, ty)
        sabzeh(g, 44f, ty + 4f, t)
        fishbowl(g, 186f, ty - 30f, t)
        hyacinth(g, 238f, ty + 2f, t)
        coins(g, 343f, ty + 9f, t)
        petals(g, t, 1)
    }

    private fun candles(g: G2, t: Float, ty: Float) {
        OA.candle(g, 70f, ty - 2f, 7f, 30f, waxW, t, 1.3f, !dk)
    }

    private fun branch(g: G2, t: Float) {
        val sway = sin(t * .7f) * 1.6f + OA.n1(t * .9f, 2f) * .8f
        g.save(); g.translate(W + 6f, -6f); g.rotate(sway)
        val bark = if (dk) 0xFF3A2620.toInt() else 0xFF5A3A2A.toInt()
        g.line(0f, 0f, -70f, 38f, 4.2f, bark); g.line(-70f, 38f, -128f, 52f, 2.6f, bark); g.line(-48f, 26f, -74f, 70f, 2.2f, bark)
        g.line(-100f, 46f, -112f, 72f, 1.5f, bark); g.line(-128f, 52f, -150f, 48f, 1.3f, bark)
        val pc = if (dk) 0xFFF6C4D6.toInt() else 0xFFFFD3E2.toInt(); val pc2 = if (dk) 0xFFFFE6EE.toInt() else 0xFFFFF0F5.toInt()
        val pts = floatArrayOfNotAlloc
        for (i in 0 until pts.size / 3) { val bx = pts[i * 3]; val by = pts[i * 3 + 1]; val r = pts[i * 3 + 2]
            val flut = sin(t * 2.1f + i) * 6f
            OA.blossomLite(g, bx, by, r, i * 37f + flut, if (i % 3 == 0) pc2 else pc, 0xFFE85A8A.toInt()) }   // v13.1.6 perf: no stamen dots at this size
        for (i in 0 until 6) { val bx = -30f - i * 22f; val by = 20f + (i % 3) * 14f; g.circle(bx, by, 2.2f, 0xFFE86F98.toInt()) }
        g.restore()
    }
    private val floatArrayOfNotAlloc = floatArrayOf(-20f, 10f, 7f, -40f, 24f, 8f, -58f, 30f, 6.5f, -76f, 40f, 8f, -90f, 46f, 6f, -110f, 50f, 7.5f, -130f, 52f, 6.5f, -146f, 47f, 5.5f,
        -62f, 48f, 7f, -70f, 66f, 6f, -106f, 66f, 5.5f, -30f, 22f, 5f, -84f, 32f, 5f, -118f, 40f, 5f)

    private fun petals(g: G2, t: Float, layer: Int) {
        val n = n(if (layer == 0) 12 else 7)
        val pc = if (dk) 0xEEF7C6D8.toInt() else 0xF0FFC8DA.toInt()
        for (i in 0 until n) { val q = i + layer * 50
            val d = if (layer == 0) .55f + OA.hash(q) * .35f else 1f + OA.hash(q) * .45f
            val vy = 9f + 14f * d; val vx = -14f * d - 6f
            val x = OA.wrap(OA.hash(q + 7) * (W + 60f) + vx * t + 9f * sin(t * .9f + q), W + 60f) - 30f
            val y = OA.wrap(OA.hash(q + 13) * (H + 40f) + vy * t, H + 40f) - 20f
            val flip = cos(t * (1.3f + OA.hash(q + 3)) + q)          // tumbling (3-D flip)
            val s = 2.6f * d
            g.save(); g.translate(x, y); g.rotate(t * 40f * (OA.hash(q + 5) - .5f) + q * 30f); g.scale(s * (.25f + .75f * abs(flip)), s * .8f)
            g.fillPath(OA.petal, if (flip > 0) pc else C.mix(pc, 0xFFE07AA0.toInt(), .25f)); g.restore() }
    }

    private fun sabzeh(g: G2, x: Float, y: Float, t: Float) {
        // dish
        OA.ellipse(g, x, y + 2f, 30f, 7f, if (dk) 0xFF2F5E7A.toInt() else 0xFF3F86A8.toInt())
        OA.ellipse(g, x, y - 1f, 27f, 5f, 0xFF4E3A22.toInt())
        // blades: back to front, each swaying with a wind gust that travels across
        val n = 40   // v13.1.6 perf (was 64)
        for (i in 0 until n) { val u = OA.hash(i * 3 + 1); val bx = x - 24f + u * 48f; val back = OA.hash(i * 3 + 2)
            val by = y - 1f + (back - .5f) * 4f
            val hgt = 26f + OA.hash(i * 3 + 3) * 16f - abs(u - .5f) * 10f
            val gust = sin(t * 1.4f - bx * .05f) * 5f + OA.n1(t * 2.3f, i.toFloat()) * 3f
            val col = C.mix(0xFF4F9A2E.toInt(), 0xFF9BD04A.toInt(), OA.hash(i * 7 + 5) * (if (dk) .7f else 1f))
            g.save(); g.translate(bx, by); g.rotate((u - .5f) * 22f + gust); g.scale(7f, hgt); g.fillPath(OA.blade, col); g.restore() }
        // red ribbon with a bow
        val rb = 0xFFD7263D.toInt()
        g.rrect(x - 22f, y - 9f, 44f, 4.5f, 1.5f, rb)
        g.save(); g.translate(x + 2f, y - 7f); g.rotate(-25f); g.scale(4f, 5f); g.fillPath(OA.leaf, rb); g.restore()
        g.save(); g.translate(x + 9f, y - 7f); g.rotate(35f); g.scale(4f, 5f); g.fillPath(OA.leaf, C.mix(rb, -0x1000000, .15f)); g.restore()
        g.line(x + 5f, y - 6f, x + 2f, y + 3f, 1.4f, rb); g.line(x + 6f, y - 6f, x + 11f, y + 2f, 1.4f, rb)
    }
    private fun samanu(g: G2, x: Float, y: Float) {
        g.gradRRect(x - 17f, y - 10f, 34f, 14f, 7f, x - 17f, 0f, x + 17f, 0f, bowlCer)
        g.line(x - 15f, y - 5f, x + 15f, y - 5f, 1.2f, 0xFF2F68B5.toInt()); g.line(x - 13f, y - 1f, x + 13f, y - 1f, .8f, 0xFF2F68B5.toInt())
        OA.ellipse(g, x, y - 10f, 17f, 4f, 0xFFF4F1EA.toInt()); OA.ellipse(g, x, y - 10f, 15f, 3.2f, 0xFF7A4A22.toInt())
        OA.ellipse(g, x - 3f, y - 11f, 6f, 1.2f, 0x33FFFFFF)
        for (i in 0 until 5) { val a = i * 1.256f; g.circle(x + cos(a) * 8f, y - 10f + sin(a) * 1.6f, 1.2f, 0xFFE9D6A8.toInt()) }
    }
    private fun senjed(g: G2, x: Float, y: Float) {
        g.gradRRect(x - 13f, y - 8f, 26f, 11f, 5f, x - 13f, 0f, x + 13f, 0f, bowlCer)
        g.line(x - 11f, y - 3f, x + 11f, y - 3f, 1f, 0xFF2F68B5.toInt())
        for (i in 0 until 13) { val px = x - 10f + OA.hash(i + 40) * 20f; val py = y - 9f - OA.hash(i + 60) * 5f * (1f - abs(px - x) / 12f)
            OA.ellipse(g, px, py, 2.6f, 1.8f, C.mix(0xFF8A3B1E.toInt(), 0xFFC07A3A.toInt(), OA.hash(i + 80)))
            g.circle(px - .8f, py - .6f, .6f, 0x55FFFFFF) }
    }
    private fun fishbowl(g: G2, cx: Float, cy: Float, t: Float) {
        val r = 34f
        OA.ellipse(g, cx, cy + r - 2f, r * .62f, 4f, 0x44000000)
        g.save(); g.clipRRect(cx - r, cy - r * .7f, r * 2, r * 1.75f, 0f)
        g.circle(cx, cy, r, if (dk) 0x2290C8FF else 0x30C8ECFF)
        g.restore()
        // water (lower 75 %)
        g.save(); g.clipRRect(cx - r, cy - r * .48f, r * 2, r * 1.6f, 0f)
        g.radial(cx, cy, r, water); 
        // weed + pebbles
        for (i in 0 until 9) OA.ellipse(g, cx - 22f + i * 5.5f, cy + r * .82f - (i % 2), 3.4f, 2.2f, C.mix(0xFFB9A88A.toInt(), 0xFF6E8E9A.toInt(), OA.hash(i + 3)))
        for (k in 0 until 2) { val fx0 = cx + (if (k == 0) -6f else 9f); val ph = k * 3.4f + 1f
            val px = fx0 + 11f * sin(t * .55f + ph); val vx = 11f * .55f * cos(t * .55f + ph)
            val py = cy + 4f + 6f * sin(t * .9f + ph * 1.3f) + k * 5f
            val dir = vx / 6f; val sx = (if (abs(dir) < .25f) .25f * sign(dir + 1e-4f) else dir.coerceIn(-1f, 1f))
            val beat = sin(t * (7f + abs(vx) * .4f) + k) * 22f
            val L = 12.5f - k * 2.2f; val col = if (k == 0) 0xFFFF7A1A.toInt() else 0xFFFFA43A.toInt()
            g.save(); g.translate(px, py); g.scale(sx, 1f); g.rotate(sin(t * .9f + ph * 1.3f + 1.57f) * 8f)
            g.save(); g.translate(-L * .75f, 0f); g.rotate(beat); g.scale(L * .85f, L * .8f); g.fillPath(OA.fishTail, C.a(col, .85f)); g.restore()
            g.save(); g.scale(L, L * .95f); g.fillPath(OA.fishBody, col); g.restore()
            g.save(); g.translate(-L * .05f, -L * .35f); g.rotate(-20f + beat * .2f); g.scale(L * .35f, L * .2f); g.fillPath(OA.fishTail, C.a(col, .8f)); g.restore()
            g.circle(L * .55f, -L * .1f, 1.1f, 0xFF101010.toInt()); g.circle(L * .58f, -L * .14f, .35f, -1)
            g.restore()
        }
        // rising bubbles
        for (i in 0 until 5) { val bx = cx - 10f + OA.hash(i + 9) * 22f + sin(t * 2f + i) * 1.5f
            val by = cy + r * .8f - OA.wrap(t * 9f + OA.hash(i + 19) * 40f, r * 1.25f)
            g.strokeCircle(bx, by, .9f + OA.hash(i) * .9f, .5f, 0xCCFFFFFF.toInt()) }
        g.restore()
        // water surface + glass
        OA.ellipse(g, cx, cy - r * .48f, r * .88f, 3.4f, 0x5599DDFF)
        g.strokeCircle(cx, cy, r, 1.1f, if (dk) 0x88CDEBFF.toInt() else 0xAA7FB2D0.toInt())
        g.save(); g.translate(cx, cy - r * .74f); g.scale(r * .66f, 3.2f); g.strokeCircle(0f, 0f, 1f, .45f, if (dk) 0xAACDEBFF.toInt() else 0xCC7FB2D0.toInt()); g.restore()
        g.save(); g.translate(cx - r * .55f, cy - r * .25f); g.rotate(-28f); g.scale(3.2f, 13f); g.fillPath(OA.petal, 0x66FFFFFF); g.restore()
        g.circle(cx + r * .5f, cy - r * .45f, 2f, 0x88FFFFFF.toInt())
    }
    private fun hyacinth(g: G2, x: Float, y: Float, t: Float) {
        g.gradRRect(x - 9f, y - 10f, 18f, 12f, 4f, x - 9f, 0f, x + 9f, 0f, bowlCer)
        val sw = sin(t * 1.1f + 1f) * 1.5f
        g.save(); g.translate(x, y - 10f); g.rotate(sw)
        g.line(0f, 0f, 0f, -34f, 2.4f, 0xFF4E8E3A.toInt())
        g.save(); g.rotate(-14f); g.scale(3.2f, 13f); g.translate(0f, -1f); g.fillPath(OA.leaf, 0xFF5FA246.toInt()); g.restore()
        g.save(); g.rotate(16f); g.scale(3f, 12f); g.translate(0f, -1f); g.fillPath(OA.leaf, 0xFF4B9038.toInt()); g.restore()
        val c1 = 0xFF8E6BE0.toInt(); val c2 = 0xFFB89BF2.toInt()
        for (i in 0 until 18) { val yy = -18f - i * 1.15f; val xx = (if (i % 2 == 0) -3.2f else 3.2f) * (1f - i / 26f)
            OA.blossomLite(g, xx, yy, 2.3f, i * 41f, if (i % 3 == 0) c2 else c1, 0xFFF3E9FF.toInt()) }
        g.restore()
    }
    private fun apple(g: G2, x: Float, y: Float) {
        val r = 11f
        OA.ellipse(g, x, y + 2f, r, 2.6f, 0x44000000)
        g.save(); g.translate(x, y - r); g.scale(r, r); g.fillPath(OA.apple, 0xFFC8182A.toInt()); g.restore()
        g.radial(x - r * .35f, y - r * 1.35f, r * .8f, OA.ramp(0x88FF8A7A.toInt()))
        g.circle(x - r * .38f, y - r * 1.4f, 1.8f, 0xCCFFFFFF.toInt())
        g.line(x, y - r * 1.7f, x + 1.5f, y - r * 2.15f, 1.3f, 0xFF4A2E1A.toInt())
        g.save(); g.translate(x + 5f, y - r * 2f); g.rotate(60f); g.scale(2.4f, 4.4f); g.fillPath(OA.leaf, 0xFF4F9A2E.toInt()); g.restore()
    }
    private fun garlic(g: G2, x: Float, y: Float) {
        OA.ellipse(g, x, y + 1f, 9f, 2f, 0x33000000)
        g.save(); g.translate(x, y - 9f); g.scale(9f, 9f); g.fillPath(OA.garlic, 0xFFF4EEE4.toInt()); g.restore()
        g.line(x - 3f, y - 14f, x - 4f, y - 2f, .7f, 0x66A88AB0); g.line(x + 3f, y - 14f, x + 4f, y - 2f, .7f, 0x66A88AB0); g.line(x, y - 17f, x, y - 1f, .6f, 0x55A88AB0)
        g.line(x, y - 18f, x + 1f, y - 21f, 1.4f, 0xFFD8CDB8.toInt())
    }
    private fun vinegar(g: G2, x: Float, y: Float) {
        g.gradRRect(x - 8f, y - 26f, 16f, 26f, 4f, x - 8f, 0f, x + 8f, 0f, bottle)
        g.rrect(x - 3.4f, y - 36f, 6.8f, 11f, 1.5f, 0xCC8A4614.toInt()); g.rrect(x - 3.8f, y - 39f, 7.6f, 4f, 1.4f, 0xFF3A2414.toInt())
        g.rrect(x - 6f, y - 20f, 3f, 16f, 1.5f, 0x55FFFFFF)
        g.rrect(x - 6f, y - 16f, 12f, 7f, 1f, 0xFFF0E2C4.toInt()); g.line(x - 4f, y - 12.5f, x + 4f, y - 12.5f, .7f, 0xFF8A4614.toInt())
    }
    private fun coins(g: G2, x: Float, y: Float, t: Float) {
        val gold = 0xFFE4B24A.toInt(); val dkG = 0xFFB07F22.toInt()
        for (i in 0 until 5) { val yy = y - i * 2.6f; OA.ellipse(g, x, yy + 1f, 9f, 3f, dkG); OA.ellipse(g, x, yy, 9f, 3f, gold) }
        g.save(); g.translate(x - 13f, y - 6f); g.rotate(-14f); OA.ellipse(g, 0f, 0f, 4f, 8f, dkG); OA.ellipse(g, .8f, 0f, 3.4f, 7.4f, gold); g.restore()
        val gl = OA.fract(t * .25f); if (gl < .2f) { val a = sin(gl / .2f * PI.toFloat())
            g.line(x + 2f - 6f * a, y - 11f, x + 2f + 6f * a, y - 11f, .7f, C.a(-1, a)); g.line(x + 2f, y - 11f - 6f * a, x + 2f, y - 11f + 6f * a, .7f, C.a(-1, a))
            OA.glow(g, x + 2f, y - 11f, 6f, 0xCCFFF0C0.toInt(), a) }
    }
    private fun eggs(g: G2, x: Float, y: Float) {
        val cols = eggCols
        OA.ellipse(g, x + 16f, y + 7f, 24f, 4.5f, 0xFFE9E4DA.toInt()); OA.ellipse(g, x + 16f, y + 6.5f, 20f, 3.3f, 0xFFF8F5EE.toInt())
        for (i in 0 until 4) { val ex = x + i * 10.5f + 0.5f; val ey = y - (if (i == 1 || i == 2) 1.5f else 0f)
            OA.ellipse(g, ex, ey + 6.5f, 5f, 1.4f, 0x44000000)
            g.save(); g.translate(ex, ey); g.rotate((i - 1.5f) * 10f); g.scale(6f, 7f); g.fillPath(OA.egg, cols[i * 2])
            g.save(); g.clipPath(OA.egg)
            g.rect(-1f, -.2f, 2f, .22f, cols[i * 2 + 1]); g.rect(-1f, .35f, 2f, .1f, -1)
            for (k in 0 until 4) g.circle(-.6f + k * .4f, -.5f, .09f, cols[i * 2 + 1])
            g.restore(); g.restore()
            g.circle(ex - 2f, ey - 3f, 1f, 0x88FFFFFF.toInt()) }
    }
    private val eggCols = intArrayOf(0xFF2F7FD0.toInt(), 0xFFFFD34A.toInt(), 0xFFE84A6A.toInt(), 0xFF57C2A0.toInt(), 0xFFF0A23A.toInt(), 0xFF7A4AD0.toInt(), 0xFF4DB37A.toInt(), 0xFFFFFFFF.toInt())
}
