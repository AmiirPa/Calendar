package ir.nojum.calendar.gfx.ui.occasion

import ir.nojum.calendar.gfx.ui.*
import kotlin.math.*

/** Shared silhouettes for the religious scenes. */
internal object Arch {
    /** shrine: dome on a drum between two minarets over an iwan wall; base centre (x, y), scale s (dome radius). */
    fun shrine(g: G2, x: Float, y: Float, s: Float, body: Int, accent: Int, minarets: Boolean = true, domeCol: Int = body) {
        g.rect(x - s * 3.2f, y - s * 1.2f, s * 6.4f, s * 1.2f + 1f, body)                       // courtyard wall
        g.rect(x - s * .9f, y - s * 2.1f, s * 1.8f, s * 2.1f, body)                            // iwan block
        OA.shape(g, OA.arch, x, y - s * .55f, s * .42f, s * .5f, 0f, accent)                     // iwan arch (lit)
        OA.shape(g, OA.dome, x, y - s * 2.05f, s * 1.05f, s * 1.0f, 0f, domeCol)                // dome
        g.line(x, y - s * 4.15f, x, y - s * 4.75f, s * .07f, domeCol); g.circle(x, y - s * 4.5f, s * .1f, domeCol)
        if (minarets) for (sd in -1..1 step 2) { val mx = x + sd * s * 2.0f
            g.rect(mx - s * .17f, y - s * 4.9f, s * .34f, s * 4.9f, body)
            g.rect(mx - s * .27f, y - s * 3.9f, s * .54f, s * .14f, body); g.rect(mx - s * .25f, y - s * 4.25f, s * .5f, s * .12f, body)
            OA.shape(g, OA.dome, mx, y - s * 4.9f, s * .2f, s * .22f, 0f, domeCol); g.line(mx, y - s * 5.35f, mx, y - s * 5.6f, s * .05f, domeCol)
            g.rect(mx - s * .06f, y - s * 3.4f, s * .12f, s * .25f, accent) }
        for (i in -2..2) if (i != 0) OA.shape(g, OA.arch, x + i * s * 1.25f, y - s * .35f, s * .22f, s * .28f, 0f, C.a(accent, .7f))
    }
    /** mosque skyline (cached layers only). */
    fun skyline(g: G2, w: Float, base: Float, s: Float, col: Int, lit: Int, seed: Int) {
        g.rect(0f, base - s * .6f, w, s * 3f, col)
        var x = -10f; var i = 0
        while (x < w + 20f) { val q = OA.hash(seed + i * 7)
            when { q < .22f -> { OA.shape(g, OA.dome, x, base - s * .6f, s * (.7f + q), s * (.7f + q), 0f, col); g.rect(x - s * .8f, base - s * 1.1f, s * 1.6f, s, col) }
                q < .4f -> { g.rect(x - s * .12f, base - s * 4.2f * (.7f + q), s * .24f, s * 4.2f * (.7f + q), col); OA.shape(g, OA.dome, x, base - s * 4.2f * (.7f + q), s * .16f, s * .2f, 0f, col)
                    g.rect(x - s * .2f, base - s * 3f * (.7f + q), s * .4f, s * .1f, col) }
                else -> { val hh = s * (.8f + q * 1.2f); g.rect(x - s * .6f, base - hh, s * 1.2f, hh, col)
                    if (OA.hash(seed + i * 3) < .5f) g.rect(x - s * .2f, base - hh * .7f, s * .14f, s * .2f, lit) } }
            x += s * (1.0f + OA.hash(seed + i * 11) * 1.4f); i++ }
    }
}

/**
 * Muharram · Tasua · Ashura (and the generic mourning days / national mourning): respectful, slow, no festive motion.
 * Dark mourning palette, Karbala shrine on the horizon, three alam flags (black «یا حسین», red, green — «یا ابالفضل» on
 * Tasua) waving slowly in a heavy breeze, a row of candles with real flicker and glow reflected on the floor, red tulips (the
 * martyrs' flower) from whose petals a few crimson drops fall into the dark water with spreading ripples.
 */
class MuharramScene : SceneBase("muharram") {
    private val skyD = intArrayOf(0xFF07070C.toInt(), 0xFF120B12.toInt(), 0xFF2A0E12.toInt(), 0xFF4A1414.toInt())
    private val skyL = intArrayOf(0xFF6C6A74.toInt(), 0xFF8E8790.toInt(), 0xFFB79C98.toInt(), 0xFFC9A79C.toInt())
    private val skyS = floatArrayOf(0f, .45f, .8f, 1f)
    private val floorD = intArrayOf(0xFF0E0A0C.toInt(), 0xFF050406.toInt()); private val floorL = intArrayOf(0xFF3A3236.toInt(), 0xFF262024.toInt())
    private val wax = intArrayOf(0xFFE8DFCB.toInt(), 0xFFFFF8E8.toInt(), 0xFFCFC2A8.toInt())
    private val o get() = cx.occ
    private val ground get() = H * .80f

    override fun keyDay(c: DayCtx) = c.occ.ordinal
    override fun background(g: G2) {
        OA.vgrad(g, 0f, 0f, W, ground, if (dk) skyD else skyL, skyS)
        if (dk) OA.stars(g, W, H, 0f, 50, .55f, .45f, 9)
        val hz = ground - 6f
        // red horizon haze (Ashura strongest)
        val haze = if (o == Occ.ASHURA) .95f else if (o == Occ.NATIONAL_MOURNING) .35f else .65f
        OA.glow(g, W * .5f, hz, W * .75f, if (dk) 0x99A0202A.toInt() else 0x66A04848, haze)
        val sil = if (dk) 0xFF0B080A.toInt() else 0xFF3E3438.toInt()
        // distant desert line
        g.save(); g.alphaLayer(.85f); OA.ridge(g, W, hz, 10f, 7, .45f, if (dk) 0xFF140C0E.toInt() else 0xFF5A4C50.toInt(), 0, -1f, tmp); g.restore()
        when (o) {
            Occ.MUHARRAM, Occ.TASUA, Occ.ASHURA -> { OA.glow(g, W * .5f, hz - 30f, 70f, if (dk) 0x77E0A040 else 0x55FFE0B0, .8f)
                Arch.shrine(g, W * .5f, hz, 13f, sil, if (dk) 0xFFB08A3A.toInt() else 0xFFE8D0A0.toInt(), true, if (dk) 0xFF6A5420.toInt() else 0xFF5A4A30.toInt()) }
            Occ.MOURNING -> { OA.glow(g, W * .5f, hz - 20f, 60f, if (dk) 0x55E0B070 else 0x44FFE0B0, .7f); Arch.shrine(g, W * .5f, hz, 11f, sil, if (dk) 0xFF7A6A4A.toInt() else 0xFFD8C8A8.toInt(), true) }
            else -> {}
        }
        g.gradRRect(0f, ground, W, H - ground, 0f, 0f, ground, 0f, H, if (dk) floorD else floorL)
        g.line(0f, ground, W, ground, .6f, if (dk) 0x33FFB070 else 0x33FFFFFF)
        // v13.1.6 perf: the candle bodies do not move → cached layer (the flames stay live in [candles])
        for (i in 0 until 7) { val x = 70f + i * 37f; val hh = 16f + OA.hash(i + 3) * 18f; OA.candleBody(g, x, ground + 12f, 7.5f, hh, wax, i * 1.7f + .4f, !dk) }
    }
    private val tmp = Path2()

    override fun animate(g: G2, t: Float) {
        val mourning = o != Occ.NATIONAL_MOURNING
        if (mourning) {
            val txtCol = if (dk) 0xFFEDE3CF.toInt() else 0xFFF6EFE2.toInt()
            // far green flag (smaller, dimmer → depth)
            val karbala = o == Occ.MUHARRAM || o == Occ.TASUA || o == Occ.ASHURA
            if (karbala) flag(g, 334f, 24f, 100f, 42f, 0xFF8E0E14.toInt(), t, 3.1f, -1f, .5f, null, txtCol, 0f)   // red: Karbala only
            flag(g, if (karbala) 300f else 330f, if (karbala) 90f else 40f, 74f, 30f, 0xFF0E5A34.toInt(), t, 1.7f, -1f, .55f, if (o == Occ.TASUA) "یا ابالفضل" else null, txtCol, 11.5f)
            // «یا حسین» only in Muharram / Tasua / Ashura; other martyrdom days get a plain black alam (no wrong name on the flag)
            flag(g, 30f, 18f, 132f, 58f, 0xFF0A0A0C.toInt(), t, .3f, 1f, .45f, if (karbala) "یا حسین" else null, txtCol, 21f)
        } else {
            // national mourning: black ribbon band
            ribbon(g, t)
        }
        floorReflections(g, t)
        candles(g, t)
        tulips(g, t)
    }

    private fun flag(g: G2, px: Float, top: Float, len: Float, hh: Float, col: Int, t: Float, seed: Float, dir: Float, speed: Float, txt: String?, txtCol: Int, ts: Float) {
        val poleCol = if (dk) 0xFF2A2420.toInt() else 0xFF4A3E36.toInt()
        val gold = 0xFFD4A64A.toInt()
        g.line(px, top - 6f, px, ground + 2f, 2.6f, poleCol)
        // alam finial: gold drop + small crescent
        OA.shape(g, OA.drop, px, top - 10f, 4.4f, 7f, 0f, gold); g.circle(px, top - 4f, 2.2f, gold)
        OA.glow(g, px, top - 12f, 10f, 0x66FFD080, .5f)
        val amp = 5.5f
        OA.cloth(g, px, top, len, hh, t, seed, col, (len / 3.6f).toInt(), amp, speed, dir)   // v13.1.6 perf: ~3.6 dp strips
        // fringe (gold tassels) at the free edge follows the wave
        val endDy = OA.clothDy(1f, t, seed, amp, speed)
        val ex = px + dir * len
        for (i in 0..5) { val yy = top + endDy + i * hh / 5f; g.line(ex, yy, ex + dir * 3f, yy + 2f, .9f, C.a(gold, .8f)) }
        g.line(px, top + OA.clothDy(.02f, t, seed, amp, speed), px + dir * len, top + endDy, .8f, C.a(gold, .55f))
        if (txt != null) {
            val u = .5f; val dy = OA.clothDy(u, t, seed, amp, speed); val dy2 = OA.clothDy(u + .06f, t, seed, amp, speed)
            val ang = atan2(dy2 - dy, len * .06f) * 57.3f * dir
            g.save(); g.translate(px + dir * len * u, top + hh * .5f + dy); g.rotate(ang)
            g.text(txt, 0f, 0f, ts, txtCol, 0, 2)
            g.restore()
        }
    }

    private fun ribbon(g: G2, t: Float) {
        // diagonal black mourning ribbon in the top-left corner, gently moving
        val sw = sin(t * .5f) * 1f
        g.save(); g.translate(0f, 0f); g.rotate(sw * .3f)
        val p = ribbonPath; g.fillPath(p, if (dk) 0xFF000000.toInt() else 0xFF1A1A1A.toInt()); g.restore()
    }
    private val ribbonPath = Path2().moveTo(0f, 46f).lineTo(46f, 0f).lineTo(70f, 0f).lineTo(0f, 70f).close()

    private fun floorReflections(g: G2, t: Float) {
        for (i in 0 until 7) { val x = 70f + i * 37f
            val fl = .7f + .3f * OA.n1(t * 6f, i * 1.3f)
            OA.ellipse(g, x, ground + 22f, 14f, 3f, C.a(0xFFFFB050.toInt(), .10f * fl)) }
    }
    private fun candles(g: G2, t: Float) {
        for (i in 0 until 7) { val x = 70f + i * 37f; val hh = 16f + OA.hash(i + 3) * 18f
            OA.candleFlame(g, x, ground + 12f, 7.5f, hh, t * .85f, i * 1.7f + .4f) }
    }
    private fun tulips(g: G2, t: Float) {
        val red = 0xFFC8102E.toInt(); val redD = 0xFF7E0A1C.toInt(); val stem = if (dk) 0xFF2E5A2A.toInt() else 0xFF3E7A36.toInt()
        // left cluster and right cluster
        for (i in 0 until 9) { val left = i < 5; val k = if (left) i else i - 5
            val x = if (left) 12f + k * 11f else W - 12f - k * 11f
            val hgt = 44f + OA.hash(i + 30) * 26f
            val sway = sin(t * .6f + i * .9f) * 2.2f + (if (left) 4f else -4f) * (OA.hash(i + 50) - .3f)
            OA.tulip(g, x, H + 2f, hgt, sway, red, redD, stem)
            // crimson drop that forms at the petal tip, falls (gravity) and ripples on the floor — every ~6 s, staggered
            if (i % 2 == 0) {
                val per = 6.5f; val ph = OA.wrap(t + i * 1.37f, per)
                val swR = sway * .01745f
                val tipX = x + sin(swR) * hgt * .74f + hgt * .1f; val tipY = H + 2f - cos(swR) * hgt * .74f + hgt * .02f
                val fallY = H - 4f
                if (ph < 2f) { val gs = ph / 2f; OA.shape(g, OA.drop, tipX, tipY + gs * 2f, 1.8f * gs, 2.4f * gs, 0f, C.a(0xFFB00018.toInt(), .95f)) }
                else if (ph < 2.6f) { val ft = ph - 2f; val y = tipY + 2f + .5f * 380f * ft * ft
                    if (y < fallY) { OA.shape(g, OA.drop, tipX, y, 1.8f, 3.2f, 0f, 0xF0B00018.toInt()) } }
                if (ph >= 2.2f) { val rt = (ph - 2.2f) / (per - 2.2f); val ra = (1f - rt)
                    g.save(); g.translate(tipX, fallY); g.scale(1f, .28f)
                    g.strokeCircle(0f, 0f, 2f + rt * 16f, .9f / .28f * .35f, C.a(0xFFB0202A.toInt(), .55f * ra))
                    g.strokeCircle(0f, 0f, 1f + rt * 9f, .9f / .28f * .25f, C.a(0xFFB0202A.toInt(), .4f * ra))
                    g.restore() }
            }
        }
    }
}
