package ir.nojum.calendar.gfx.ui.occasion

import ir.nojum.calendar.gfx.ui.*
import kotlin.math.*

/**
 * National days. 22 Bahman: the flag of Iran waving over the Azadi Tower, crowds' tiny flags, gentle fireworks at night.
 * Oil Nationalisation (29 Esfand): the flag over a Khuzestan oil field at dusk — a nodding pump-jack, a refinery with a
 * flare stack burning, palms. Flags appear only on these national days (item #64 «flags only where appropriate»).
 */
class NationalScene : SceneBase("national") {
    private val skyL = intArrayOf(0xFF6AA8E0.toInt(), 0xFFA8D0F0.toInt(), 0xFFE8F0F4.toInt())
    private val skyD = intArrayOf(0xFF060A1C.toInt(), 0xFF14204A.toInt(), 0xFF2A3A6A.toInt())
    private val skyOL = intArrayOf(0xFF5A6AA8.toInt(), 0xFFE8A07A.toInt(), 0xFFF8D08A.toInt())
    private val skyOD = intArrayOf(0xFF0A0A1E.toInt(), 0xFF3A1E3A.toInt(), 0xFFB0503A.toInt())
    private val azadiL = Path2().moveTo(-1f, 0f).cubicTo(-.75f, -.5f, -.35f, -1.1f, -.2f, -1.62f).lineTo(0f, -1.68f).lineTo(0f, -.8f)
        .cubicTo(-.26f, -.72f, -.46f, -.42f, -.55f, 0f).close()
    private val tmp = Path2()
    private val oil get() = cx.occ == Occ.OIL
    override fun keyDay(c: DayCtx) = c.occ.ordinal
    override fun background(g: G2) {
        OA.vgrad(g, 0f, 0f, W, H, if (oil) (if (dk) skyOD else skyOL) else (if (dk) skyD else skyL))
        if (dk) OA.stars(g, W, H, 0f, 70, .6f, .8f, 151)
        if (!oil) {
            OA.ridge(g, W, H * .72f, 22f, 153, .5f, if (dk) 0xFF2A3050.toInt() else 0xFFB0BCD0.toInt(), if (dk) 0xFF8A94B0.toInt() else 0xFFF4F8FC.toInt(), .3f, tmp)
            val c = if (dk) 0xFF1E2234.toInt() else 0xFFE8E0D0.toInt(); val sh = if (dk) 0xFF14182A.toInt() else 0xFFC8BCA8.toInt()
            g.rect(0f, H * .84f, W, H * .16f, if (dk) 0xFF14182A.toInt() else 0xFFD8D0C0.toInt())
            g.save(); g.translate(250f, H * .86f); g.scale(52f, 52f); g.fillPath(azadiL, c); g.scale(-1f, 1f); g.fillPath(azadiL, sh); g.restore()
            g.rect(250f - 5f, H * .86f - 52f * 1.66f - 6f, 10f, 6f, c)
            for (i in 0 until 7) g.line(250f - 46f + i * 2f, H * .86f - i * 7f, 250f - 40f + i * 3f, H * .86f - i * 7f - 3f, .5f, 0x33000000)
            for (i in 0 until 3) Nature.cloud(g, 40f + i * 120f, 30f + (i % 2) * 18f, 12f, if (dk) 0x22FFFFFF else 0xDDFFFFFF.toInt(), if (dk) 0x11000000 else 0x33A8B8C8)
        } else {
            OA.glow(g, 280f, H * .7f, 140f, 0x88FF9A4A.toInt(), 1f)
            g.rect(0f, H * .78f, W, H * .22f, if (dk) 0xFF1A1210.toInt() else 0xFF6A4A3A.toInt())
            val sil = if (dk) 0xFF0C0808.toInt() else 0xFF2A1E1E.toInt()
            // refinery: towers, tanks, pipes, flare stack
            for (i in 0 until 4) { val x = 210f + i * 26f; val hh = 26f + (i % 2) * 20f; g.rect(x, H * .78f - hh, 9f, hh, sil); g.rect(x - 2f, H * .78f - hh, 13f, 3f, sil) }
            for (i in 0 until 3) { val x = 300f + i * 22f; OA.ellipse(g, x, H * .78f - 8f, 10f, 4f, sil); g.rect(x - 10f, H * .78f - 8f, 20f, 8f, sil) }
            g.rect(326f, H * .78f - 78f, 4f, 78f, sil); g.line(200f, H * .78f - 14f, 340f, H * .78f - 14f, 1.4f, sil)
            for (i in 0 until 4) { val x = 30f + i * 40f; palmS(g, x, H * .78f, 34f + OA.hash(i + 160) * 12f, sil, i) }
        }
    }
    private fun palmS(g: G2, x: Float, y: Float, hh: Float, c: Int, s: Int) {
        g.line(x, y, x + 4f, y - hh, 2.4f, c)
        for (k in 0 until 7) { val a = -160f + k * 24f + OA.hash(s * 10 + k) * 8f; g.save(); g.translate(x + 4f, y - hh); g.rotate(a); g.scale(13f, 2.8f); g.translate(1f, 0f); g.fillPath(OA.petal, c); g.restore() }
    }
    override fun animate(g: G2, t: Float) {
        if (oil) {
            // flare
            Nature.fire(g, 328f, H * .78f - 78f, 9f, t, 4f, n(10))
            pumpJack(g, 150f, H * .78f, t)
        } else if (dk) {
            for (k in 0 until 3) { val per = 3.4f + k * .8f; val ph = OA.wrap(t + k * 1.3f, per); if (ph < 1.8f) { val bx = 60f + k * 110f; val by = 40f + (k % 2) * 22f; val r = (1f - exp(-ph * 2.2f)) * 30f; val a = 1f - ph / 1.8f
                val col = when (k) { 0 -> 0xFF3AD07A.toInt(); 1 -> 0xFFFFFFFF.toInt(); else -> 0xFFFF4A4A.toInt() }
                for (i in 0 until 18) { val an = i * .349f; g.circle(bx + cos(an) * r, by + sin(an) * r + ph * ph * 5f, 1.2f, C.a(col, a)) }; OA.glow(g, bx, by, r, C.a(col, .5f), a * .4f) } }
        }
        flag(g, 40f, 30f, t)
        // a crowd of small flags (22 Bahman)
        if (!oil) for (i in 0 until n(18)) { val x = 10f + i * 19.5f; val y = H - 6f - OA.hash(i + 170) * 10f; val sw = sin(t * 2.2f + i) * 8f
            g.save(); g.translate(x, y); g.rotate(sw); g.line(0f, 0f, 0f, -18f, .9f, 0xFF4A3A2A.toInt())
            g.rect(0f, -18f, 10f, 2.4f, 0xFF239F40.toInt()); g.rect(0f, -15.6f, 10f, 2.4f, -1); g.rect(0f, -13.2f, 10f, 2.4f, 0xFFDA0000.toInt()); g.restore() }
    }
    /** Flag of Iran on a pole (green / white / red, emblem and takbir bands simplified), waving. */
    private fun flag(g: G2, px: Float, top: Float, t: Float) {
        val len = 140f; val bh = 22f; val amp = 6f
        g.line(px, top - 4f, px, H, 2.6f, if (dk) 0xFFB8B8C0.toInt() else 0xFF8A8A92.toInt()); g.circle(px, top - 6f, 3f, 0xFFE8C060.toInt())
        OA.cloth(g, px, top, len, bh, t, 0f, 0xFF239F40.toInt(), 70, amp, .9f)
        OA.cloth(g, px, top + bh, len, bh, t, 0f, 0xFFF4F4F2.toInt(), 70, amp, .9f)
        OA.cloth(g, px, top + bh * 2, len, bh, t, 0f, 0xFFDA0000.toInt(), 70, amp, .9f)
        // takbir bands: small white marks along the green / red edges, following the wave
        for (i in 0 until 11) { val u = (i + .5f) / 11f; val dy = OA.clothDy(u, t, 0f, amp, .9f); val x = px + u * len
            g.rect(x - 3.5f, top + bh - 2.6f + dy, 7f, 1.2f, 0xCCF4F4F2.toInt()); g.rect(x - 1f, top + bh - 4.2f + dy, 1.1f, 2.4f, 0xCCF4F4F2.toInt())
            g.rect(x - 3.5f, top + bh * 2 + 1.4f + dy, 7f, 1.2f, 0xCCF4F4F2.toInt()); g.rect(x + .5f, top + bh * 2 + 1.4f + dy, 1.1f, 2.4f, 0xCCF4F4F2.toInt()) }
        // emblem (stylised: four crescents and the central sword) on the white band
        val u = .5f; val dy = OA.clothDy(u, t, 0f, amp, .9f); val ex = px + u * len; val ey = top + bh * 1.5f + dy
        val red = 0xFFDA0000.toInt(); val s = 8.5f
        g.save(); g.translate(ex, ey)
        g.strokeArc(-s * .55f, 0f, s * .75f, 110f, 140f, s * .16f, red, true); g.strokeArc(s * .55f, 0f, s * .75f, -70f, 140f, s * .16f, red, true)
        g.strokeArc(-s * .2f, 0f, s * .55f, 115f, 130f, s * .13f, red, true); g.strokeArc(s * .2f, 0f, s * .55f, -65f, 130f, s * .13f, red, true)
        g.line(0f, -s * .78f, 0f, s * .72f, s * .14f, red, false); OA.shape(g, OA.drop, 0f, -s * .7f, s * .14f, s * .24f, 0f, red)
        g.line(-s * .14f, -s * .92f, s * .14f, -s * .92f, s * .07f, red)
        g.restore()
    }
    private fun pumpJack(g: G2, x: Float, y: Float, t: Float) {
        val c = if (dk) 0xFF0C0808.toInt() else 0xFF2A1E1E.toInt()
        val ang = sin(t * 1.6f) * 14f
        g.line(x - 16f, y, x, y - 30f, 2.4f, c); g.line(x + 16f, y, x, y - 30f, 2.4f, c)       // A-frame
        g.save(); g.translate(x, y - 30f); g.rotate(ang)
        g.rrect(-34f, -3f, 58f, 6f, 2f, c)                                                      // walking beam
        g.save(); g.translate(-34f, 0f); g.fillPath(head, c); g.restore()                       // horse head
        g.restore()
        val hx = x - 34f * cos(ang * .01745f) - 4f; val hy = y - 30f - 34f * sin(ang * .01745f) * -1f
        g.line(hx, hy, hx, y - 4f, .9f, c); g.rect(hx - 4f, y - 4f, 8f, 4f, c)                // polished rod + wellhead
        val cxr = x + 22f; val cyr = y - 10f; val ca = t * 1.6f
        g.circle(cxr, cyr, 7f, c); g.line(cxr, cyr, cxr + cos(ca) * 9f, cyr + sin(ca) * 9f, 2.4f, c)          // crank + counterweight
        g.line(cxr + cos(ca) * 9f, cyr + sin(ca) * 9f, x + 22f * cos(ang * .01745f), y - 30f + 22f * sin(ang * .01745f), 1.2f, c)
        g.rect(x - 20f, y - 2f, 52f, 3f, c)
    }
    private val head = Path2().moveTo(0f, -6f).cubicTo(-6f, -6f, -9f, -1f, -9f, 4f).lineTo(-6f, 10f).lineTo(-2f, 8f).cubicTo(-4f, 4f, -3f, 0f, 0f, -1f).close()
}
