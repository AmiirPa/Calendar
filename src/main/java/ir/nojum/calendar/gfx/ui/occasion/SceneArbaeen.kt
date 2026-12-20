package ir.nojum.calendar.gfx.ui.occasion

import ir.nojum.calendar.gfx.ui.*
import kotlin.math.*

/**
 * Arbaeen (and Safar): the road to Karbala at dusk in perspective, mawkib lanterns receding along both sides, pilgrims
 * walking towards the glowing shrine (gait bob, perspective scale, some carrying black / green flags). Safar variant: the same
 * road empty and quiet under swinging hanging lanterns and a draped black banner — mourning, not festive.
 */
class ArbaeenScene : SceneBase("arbaeen") {
    private val skyD = intArrayOf(0xFF0B0C1C.toInt(), 0xFF22183A.toInt(), 0xFF5A2A36.toInt(), 0xFFB0603A.toInt())
    private val skyL = intArrayOf(0xFF8F98B8.toInt(), 0xFFC2B4C0.toInt(), 0xFFE8C2A4.toInt(), 0xFFF4D4A8.toInt())
    private val skyS = floatArrayOf(0f, .45f, .8f, 1f)
    private val sandD = intArrayOf(0xFF2A1C1A.toInt(), 0xFF120C0C.toInt()); private val sandL = intArrayOf(0xFFC8A47E.toInt(), 0xFF9C7A5A.toInt())
    private val road = Path2(); private val tmp = Path2()
    private val person = Path2().moveTo(-.16f, -.8f).cubicTo(-.24f, -.6f, -.28f, -.3f, -.3f, 0f).lineTo(.3f, 0f).cubicTo(.28f, -.3f, .24f, -.6f, .16f, -.8f)
        .cubicTo(.1f, -.86f, -.1f, -.86f, -.16f, -.8f).close()
    private val vpX = 180f
    private val hz get() = H * .56f
    private val safar get() = cx.occ == Occ.SAFAR

    override fun keyDay(c: DayCtx) = c.occ.ordinal
    override fun background(g: G2) {
        OA.vgrad(g, 0f, 0f, W, hz + 2f, if (dk) skyD else skyL, skyS)
        if (dk) OA.stars(g, W, H, 0f, 60, .5f, .7f, 21)
        OA.glow(g, vpX, hz, 160f, if (dk) 0x88FFB060.toInt() else 0x77FFE0A0, 1f)
        g.save(); g.alphaLayer(.9f); OA.ridge(g, W, hz + 2f, 6f, 3, .5f, if (dk) 0xFF1A1218.toInt() else 0xFFA88A78.toInt(), 0, -1f, tmp); g.restore()
        Arch.shrine(g, vpX, hz + 1f, 6.5f, if (dk) 0xFF4A3818.toInt() else 0xFF6A5030.toInt(), 0xFFFFD27A.toInt(), true, if (dk) 0xFFD6A440.toInt() else 0xFFC89A3A.toInt())
        OA.glow(g, vpX, hz - 14f, 26f, 0x88FFD27A.toInt(), 1f)
        g.gradRRect(0f, hz, W, H - hz, 0f, 0f, hz, 0f, H, if (dk) sandD else sandL)
        road.ops.clear(); road.native = null; road.moveTo(vpX - 3f, hz).lineTo(vpX + 3f, hz).lineTo(W * .95f, H).lineTo(W * .05f, H).close()
        g.fillPath(road, if (dk) 0xFF1E1A1E.toInt() else 0xFF8C8078.toInt())
        // centre dashes, perspective-spaced
        for (i in 0 until 12) { val s0 = 1f - (i / 12f); val s1 = s0 - .035f
            val y0 = hz + (H - hz) * s0 * s0; val y1 = hz + (H - hz) * s1 * s1
            g.line(vpX, y0, vpX, y1, .5f + 2.5f * s0, if (dk) 0x55E8D8B0 else 0x88F8F0E0.toInt(), false) }
    }

    override fun animate(g: G2, t: Float) {
        lanterns(g, t)
        if (!safar) pilgrims(g, t) else { hanging(g, t); banner(g, t) }
    }

    /** lanterns on poles along both sides, receding to the vanishing point. */
    private fun lanterns(g: G2, t: Float) {
        for (k in 0 until 9) { val s = 1f - k / 9f; val p = s * s           // depth factor (1 near)
            val y = hz + (H - hz) * p; val sc = .15f + .85f * p
            for (side in -1..1 step 2) { val x = vpX + side * ((W * .5f + 30f) * p + 4f)
                val ph = OA.n1(t * 2.2f, k * 2f + side)
                g.line(x, y, x, y - 46f * sc, 1.6f * sc + .3f, if (dk) 0xFF2A2222.toInt() else 0xFF5A4A42.toInt())
                OA.glow(g, x, y - 46f * sc, 22f * sc + 3f, 0xAAFFC060.toInt(), .75f + .15f * ph)
                g.rrect(x - 3f * sc, y - 50f * sc, 6f * sc, 8f * sc, 1.5f * sc, 0xFFFFE2A0.toInt())
                // mawkib flag on every other pole
                if (k % 2 == 0 && !safar) OA.cloth(g, x, y - 44f * sc, 18f * sc, 10f * sc, t, k + side * 3f, if ((k / 2) % 2 == 0) 0xFF0C0C0C.toInt() else 0xFF0E5A34.toInt(), 8, 1.6f * sc, .6f, -side.toFloat())
            }
        }
    }
    private fun pilgrims(g: G2, t: Float) {
        val n = n(26)
        val col = if (dk) 0xFF0C0A0E.toInt() else 0xFF3A2E2E.toInt()
        // far first so near ones overlap them
        for (k in n - 1 downTo 0) {
            val sp = .010f + OA.hash(k + 5) * .006f
            val s = 1f - OA.wrap(OA.hash(k) + t * sp, 1f)    // 1 near → 0 far (walking away from viewer towards the shrine)
            val p = s * s; val y = hz + (H - hz) * p
            val lane = (OA.hash(k + 9) - .5f) * 1.7f
            val x = vpX + lane * (W * .42f) * p
            val sc = 3f + 30f * p
            val bob = abs(sin(t * 5.2f * (1f + OA.hash(k + 2) * .2f) + k)) * .05f * sc
            val fade = OA.sm(0f, .08f, s)
            g.save(); g.alphaLayer(fade)
            g.save(); g.translate(x, y - bob); g.scale(sc, sc); g.fillPath(person, col); g.circle(0f, -.95f, .13f, col); g.restore()
            if (k % 5 == 0) { g.line(x + sc * .22f, y - sc * .55f, x + sc * .22f, y - sc * 1.55f, .1f * sc * .25f + .4f, col)
                OA.cloth(g, x + sc * .22f, y - sc * 1.55f, sc * .5f, sc * .3f, t, k.toFloat(), if (k % 10 == 0) 0xFF101010.toInt() else 0xFF0E5A34.toInt(), 6, sc * .04f, .8f, 1f) }
            g.restore()
        }
    }
    private fun hanging(g: G2, t: Float) {
        for (i in 0 until 5) { val px = 36f + i * 72f; val L = 34f + (i % 2) * 18f
            val w0 = sqrt(9.8f / (L * .02f)) * .55f
            val th = (6f + OA.hash(i) * 4f) * cos(t * w0 + i * 1.3f)        // pendulum swing (deg)
            g.save(); g.translate(px, 0f); g.rotate(th)
            g.line(0f, 0f, 0f, L, .8f, if (dk) 0xFF6A5A40.toInt() else 0xFF4A3E30.toInt())
            OA.glow(g, 0f, L + 12f, 30f, 0x88FFB050.toInt(), .8f + .1f * OA.n1(t * 5f, i.toFloat()))
            g.save(); g.translate(0f, L); g.scale(10f, 12f); g.fillPath(OA.fanous, 0xFF2A2018.toInt()); g.restore()
            g.rrect(-4.2f, L + 6f, 8.4f, 11f, 1f, 0xFFFFD27A.toInt())
            g.line(0f, L + 6f, 0f, L + 17f, .7f, 0xFF2A2018.toInt()); g.line(-4.2f, L + 11.5f, 4.2f, L + 11.5f, .6f, 0xFF2A2018.toInt())
            g.restore() }
    }
    private fun banner(g: G2, t: Float) {
        // black cloth draped along the top edge (scalloped), barely moving
        val c = if (dk) 0xFF050505.toInt() else 0xFF161616.toInt()
        g.rect(0f, 0f, W, 6f, c)
        for (i in 0 until 9) { val x = i * 40f + 20f; val sag = 10f + sin(t * .7f + i) * 1f
            OA.ellipse(g, x, 6f, 21f, sag, c) }
    }
}

/**
 * Fatemiyeh: mauve-black dusk, the Prophet's mosque green dome far away, a black banner hanging in a catenary with
 * «یا فاطمة الزهرا» (variant 1 on 3 Jumada II, the main day), candles in a niche, white petals falling very slowly.
 */
class FatemiyehScene : SceneBase("fatemiyeh") {
    private val skyD = intArrayOf(0xFF07060C.toInt(), 0xFF1A1424.toInt(), 0xFF3A2638.toInt(), 0xFF5A3A44.toInt())
    private val skyL = intArrayOf(0xFF7A7686.toInt(), 0xFF9C94A4.toInt(), 0xFFC0AEB4.toInt(), 0xFFD2BEBE.toInt())
    private val skyS = floatArrayOf(0f, .45f, .8f, 1f)
    private val wax = intArrayOf(0xFFE8DFCB.toInt(), 0xFFFFF8E8.toInt(), 0xFFCFC2A8.toInt())
    private val ground get() = H * .82f
    override fun background(g: G2) {
        OA.vgrad(g, 0f, 0f, W, ground, if (dk) skyD else skyL, skyS)
        if (dk) OA.stars(g, W, H, 0f, 70, .6f, .6f, 33)
        OA.glow(g, W * .5f, ground - 10f, 140f, if (dk) 0x5570C8A0 else 0x4490E0C0, 1f)
        val sil = if (dk) 0xFF0C0A10.toInt() else 0xFF4A4250.toInt()
        Arch.skyline(g, W, ground, 7f, sil, if (dk) 0xFFB89A60.toInt() else 0xFFE8D8B0.toInt(), 77)
        // green dome (Masjid al-Nabi) with its minaret
        OA.glow(g, W * .5f, ground - 30f, 60f, 0x5560E0A0, 1f)
        OA.shape(g, OA.dome, W * .5f, ground - 12f, 22f, 19f, 0f, if (dk) 0xFF1E7A50.toInt() else 0xFF2E8A5E.toInt())
        g.rect(W * .5f - 25f, ground - 13f, 50f, 14f, sil)
        g.rect(W * .5f + 34f, ground - 62f, 5f, 62f, sil); OA.shape(g, OA.dome, W * .5f + 36.5f, ground - 62f, 3.4f, 3.6f, 0f, sil)
        g.rect(0f, ground, W, H - ground, if (dk) 0xFF08060A.toInt() else 0xFF3A3440.toInt())
    }
    private val floatArrayOf4 = floatArrayOf(66f, 112f, 248f, 294f)
    override fun animate(g: G2, t: Float) {
        // catenary banner
        val c = if (dk) 0xFF030303.toInt() else 0xFF141414.toInt(); val gold = 0xFFC9A24A.toInt()
        val n = 72; val x0 = 18f; val x1 = W - 18f; val top = 18f; val hh = 40f
        val sway = sin(t * .6f) * 1.5f
        for (i in 0 until n) { val u = (i + .5f) / n; val sag = (14f + sway) * (1f - (2f * u - 1f).let { it * it })
            val x = x0 + (x1 - x0) * i / n
            g.rect(x, top + sag, (x1 - x0) / n + .6f, hh, c)
            if (i % 2 == 0) g.rect(x, top + sag + hh - 2f, (x1 - x0) / n * .6f, 5f, C.a(gold, .7f)) }
        g.line(x0, top - 6f, x0, top + 2f, 1.2f, gold); g.line(x1, top - 6f, x1, top + 2f, 1.2f, gold)
        val mid = top + 14f + sway + hh * .5f
        g.text("یا فاطمة الزهرا", W * .5f, mid, 19f, if (dk) 0xFFEDE6D8.toInt() else 0xFFF8F2E8.toInt(), 0, 2)
        // candles in a row
        for (i in 0 until 4) { val x = floatArrayOf4[i]; OA.candle(g, x, ground + 12f, 8f, 18f + OA.hash(i + 70) * 14f, wax, t * .8f, i * 2.1f, !dk)
            OA.ellipse(g, x, ground + 22f, 14f, 2.5f, C.a(0xFFFFB050.toInt(), .1f)) }
        // slow white petals (white rose / lily) — mourning: slow, sparse
        val m = n(16)
        for (i in 0 until m) { val d = .6f + OA.hash(i + 200) * .6f
            val x = OA.wrap(OA.hash(i + 210) * W + sin(t * .5f + i) * 14f - t * 3f * d, W + 20f) - 10f
            val y = OA.wrap(OA.hash(i + 220) * (H + 30f) + t * 7f * d, H + 30f) - 15f
            val flip = cos(t * .8f + i)
            g.save(); g.translate(x, y); g.rotate(i * 47f + t * 10f); g.scale(2.6f * d * (.3f + .7f * abs(flip)), 3.4f * d)
            g.fillPath(OA.petal, if (dk) 0xDDF4F0EA.toInt() else 0xEEFFFFFF.toInt()); g.restore() }
    }
}
