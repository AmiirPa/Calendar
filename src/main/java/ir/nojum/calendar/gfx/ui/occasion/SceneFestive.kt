package ir.nojum.calendar.gfx.ui.occasion

import ir.nojum.calendar.gfx.ui.*
import kotlin.math.*

/** Shared nature pieces for outdoor scenes. */
internal object Nature {
    /** meadow grass band along the bottom with a travelling wind gust; [n] blades. */
    fun grass(g: G2, w: Float, base: Float, hMin: Float, hMax: Float, t: Float, n: Int, c0: Int, c1: Int, seed: Int, wind: Float = 1f) {
        for (i in 0 until n) { val u = OA.hash(seed + i * 3); val x = u * w
            val hh = hMin + OA.hash(seed + i * 3 + 1) * (hMax - hMin)
            val gust = (sin(t * 1.3f - x * .03f) * .5f + .5f); val sway = (gust * gust * 14f + OA.n1(t * 2.1f, i.toFloat()) * 3f) * wind
            g.save(); g.translate(x, base + OA.hash(seed + i * 3 + 2) * 6f); g.rotate(sway + (u - .5f) * 10f); g.scale(hh * .24f, hh)
            g.fillPath(OA.blade, C.mix(c0, c1, OA.hash(seed + i * 7))); g.restore() }
    }
    /** puffy cloud made of overlapping circles (static shape, drifts with x). */
    fun cloud(g: G2, x: Float, y: Float, s: Float, col: Int, shade: Int) {
        g.circle(x - s * .9f, y + s * .15f, s * .55f, shade); g.circle(x + s * .9f, y + s * .18f, s * .5f, shade); g.rrect(x - s * 1.4f, y + s * .05f, s * 2.8f, s * .5f, s * .25f, shade)
        g.circle(x - s * .9f, y, s * .55f, col); g.circle(x - s * .2f, y - s * .35f, s * .75f, col); g.circle(x + s * .6f, y - s * .15f, s * .6f, col); g.circle(x + s * 1.1f, y + s * .1f, s * .42f, col)
        g.rrect(x - s * 1.4f, y - s * .05f, s * 2.6f, s * .5f, s * .25f, col)
    }
    /** butterfly flapping along a Lissajous path. */
    fun butterfly(g: G2, x: Float, y: Float, s: Float, t: Float, c: Int, c2: Int) {
        val flap = abs(sin(t * 14f)) * .85f + .15f
        g.save(); g.translate(x, y); g.rotate(sin(t * 2f) * 15f)
        for (sd in -1..1 step 2) { g.save(); g.scale(sd * flap, 1f)
            g.save(); g.translate(s * .55f, -s * .35f); g.rotate(-30f); g.scale(s * .55f, s * .7f); g.fillPath(OA.petal, c); g.restore()
            g.save(); g.translate(s * .45f, s * .35f); g.rotate(30f); g.scale(s * .38f, s * .5f); g.fillPath(OA.petal, c2); g.restore()
            g.restore() }
        g.line(0f, -s * .6f, 0f, s * .55f, s * .14f, 0xFF2A1A12.toInt()); g.restore()
    }
    /** the steady big glow of [fire] (for a cached background layer). */
    fun fireGlow(g: G2, x: Float, y: Float, s: Float) = OA.glow(g, x, y - s * .5f, s * 3.2f, 0x88FF7A20.toInt(), .8f)
    /** distant bird in flight (wing beat), facing right. */
    fun bird(g: G2, x: Float, y: Float, s: Float, t: Float, col: Int) { val wb = sin(t * 9f); g.save(); g.translate(x, y); g.scale(s, s * (.25f + .75f * abs(wb)) * sign(wb + .3f)); g.fillPath(OA.wings, col); g.restore() }
    /** fire: layered flames with sparks rising (gravity, drag, cooling colour). */
    fun fire(g: G2, x: Float, y: Float, s: Float, t: Float, seed: Float, sparks: Int, steadyGlowCached: Boolean = false) {
        // v13.1.6 perf: a scene may paint the steady part of the big glow into its cached layer ([fireGlow]); only a small flicker stays live
        if (steadyGlowCached) OA.glow(g, x, y - s * .5f, s * 1.5f, 0x88FF7A20.toInt(), .22f + .15f * OA.n1(t * 5f, seed))
        else OA.glow(g, x, y - s * .5f, s * 3.2f, 0x88FF7A20.toInt(), .8f + .15f * OA.n1(t * 5f, seed))
        for (k in 0 until 7) { val dx = (k - 3) * s * .16f; val hh = s * (1f - abs(k - 3) * .16f) * (1f + .25f * OA.n1(t * (6f + k), seed + k))
            g.save(); g.translate(x + dx, y); g.rotate(OA.n1(t * 3f, seed + k * 2f) * 10f + (k - 3) * 4f)
            g.save(); g.scale(s * .42f, hh); g.fillPath(OA.flame, 0xDDFF5A10.toInt()); g.restore()
            g.save(); g.scale(s * .28f, hh * .72f); g.fillPath(OA.flame, 0xEEFFA020.toInt()); g.restore()
            g.save(); g.scale(s * .14f, hh * .42f); g.fillPath(OA.flame, 0xFFFFF0A0.toInt()); g.restore()
            g.restore() }
        // brushwood
        for (k in 0 until 6) { val a = (k - 2.5f) * 6f + (if (k % 2 == 0) 4f else -4f); g.save(); g.translate(x, y + 2f); g.rotate(a); g.rrect(-s * .7f, -1.2f, s * 1.4f, 2.4f, 1.2f, 0xFF3A2416.toInt()); g.restore() }
        for (i in 0 until sparks) { val per = 1.6f + OA.hash(i + (seed * 10).toInt()) * 1.2f; val ph = OA.wrap(t + OA.hash(i * 3 + 7) * per, per); val life = ph / per
            val vx = (OA.hash(i * 5 + 1) - .5f) * 30f; val vy = -60f - OA.hash(i * 5 + 2) * 50f
            val k = 1.4f; val e = (1f - exp(-k * ph)) / k   // drag-integrated displacement
            val sx = x + vx * e + sin(t * 3f + i) * 4f * life; val sy = y - s * .4f + vy * e + 18f * ph * ph
            val col = C.mix(0xFFFFF2B0.toInt(), 0xFFFF4A10.toInt(), life)
            g.circle(sx, sy, 2.8f, C.a(0xFFFF9A30.toInt(), (1f - life) * .22f)); g.circle(sx, sy, (1.3f - life) * 1.1f + .2f, C.a(col, 1f - life)) }   // v13.1.6 perf: flat halo
    }
}

/**
 * Sizdah Bedar: a spring day in nature — Alborz with snow far away, green hills, a winding stream whose ripples flow,
 * a kilim picnic with a samovar, a kite tugging on its string, butterflies, wildflowers, meadow grass swept by wind gusts,
 * and in front the sabzeh dish whose blades are tied in knots (wishes) before it is given to the water.
 */
class SizdahScene : SceneBase("sizdah") {
    private val skyL = intArrayOf(0xFF6FB6EA.toInt(), 0xFFA8D6F4.toInt(), 0xFFE4F2F8.toInt())
    private val skyD = intArrayOf(0xFF2A4A8A.toInt(), 0xFFB07A8A.toInt(), 0xFFF4B880.toInt())
    private val stream = Path2(); private val tmp = Path2()
    private val gelim = intArrayOf(0xFFA8202A.toInt(), 0xFF2A3E7A.toInt(), 0xFFE8B84A.toInt(), 0xFFF2E8D4.toInt())
    private val samovar = intArrayOf(0xFF8A8E96.toInt(), 0xFFE8ECF2.toInt(), 0xFF7A7E86.toInt())
    override fun background(g: G2) {
        OA.vgrad(g, 0f, 0f, W, H * .62f, if (dk) skyD else skyL)
        if (dk) OA.glow(g, W * .2f, H * .5f, 120f, 0x88FFC870.toInt(), 1f)
        OA.ridge(g, W, H * .44f, 34f, 3, .5f, if (dk) 0xFF6A6A8A.toInt() else 0xFF8AA0BC.toInt(), if (dk) 0xFFF0D8D8.toInt() else 0xFFF4F8FC.toInt(), .62f, tmp)
        OA.ridge(g, W, H * .54f, 18f, 8, .45f, if (dk) 0xFF4A6A3A.toInt() else 0xFF7AB04A.toInt(), 0, -1f, tmp)
        for (i in 0 until 9) { val x = 12f + i * 13f + OA.hash(i) * 5f; OA.shape(g, OA.cypress, x, H * .55f + OA.hash(i + 1) * 3f, 16f, 22f + OA.hash(i + 2) * 8f, 0f, if (dk) 0xFF243A20.toInt() else 0xFF3E6A2E.toInt()) }
        OA.ridge(g, W, H * .62f, 10f, 15, .4f, if (dk) 0xFF4E7A34.toInt() else 0xFF8CC24E.toInt(), 0, -1f, tmp)
        g.rect(0f, H * .64f, W, H * .36f, if (dk) 0xFF4E7A30.toInt() else 0xFF8CC24E.toInt())
        // stream winding from the hills to the bottom right
        stream.ops.clear(); stream.native = null
        stream.moveTo(150f, H * .62f).cubicTo(170f, H * .7f, 120f, H * .74f, 170f, H * .82f).cubicTo(210f, H * .9f, 300f, H * .88f, 330f, H + 4f)
            .lineTo(380f, H + 4f).cubicTo(330f, H * .86f, 236f, H * .86f, 196f, H * .8f).cubicTo(150f, H * .73f, 196f, H * .68f, 160f, H * .62f).close()
        g.fillPath(stream, if (dk) 0xFF6A8AB0.toInt() else 0xFF7EC4E8.toInt())
        g.save(); g.clipPath(stream); OA.vgrad(g, 0f, H * .6f, W, H * .4f, streamG); g.restore()
    }
    private val streamG = intArrayOf(0x00FFFFFF, 0x55FFFFFF)

    override fun animate(g: G2, t: Float) {
        // clouds drifting (parallax: far slower)
        if (!dk) { for (i in 0 until 3) { val x = OA.wrap(40f + i * 140f + t * (3f + i), W + 120f) - 60f; Nature.cloud(g, x, 22f + i * 14f, 14f + i * 3f, 0xF2FFFFFF.toInt(), 0x55B8C8D8) } }
        // stream ripples flowing along
        g.save(); g.clipPath(stream)
        for (i in 0 until n(26)) { val u = OA.wrap(OA.hash(i + 30) + t * .05f, 1f)
            val sx = streamX(u) + (OA.hash(i + 40) - .5f) * 26f * u; val sy = H * .62f + u * H * .38f
            g.line(sx - 3f - 6f * u, sy, sx + 3f + 6f * u, sy, .6f + u, C.a(-1, .55f * (1f - abs(u - .5f)))) }
        g.restore()
        // kite
        val kx = 270f + sin(t * .7f) * 10f; val ky = 36f + sin(t * 1.1f) * 6f; val kr = sin(t * .9f) * 12f
        g.save(); g.translate(kx, ky); g.rotate(kr); g.fillPath(kite, 0xFFE8344A.toInt()); g.save(); g.clipPath(kite); g.rect(-12f, -18f, 12f, 36f, 0xFFF2C84A.toInt()); g.restore()
        g.line(0f, -16f, 0f, 16f, .6f, 0xFF4A2A1A.toInt()); g.line(-10f, -4f, 10f, -4f, .6f, 0xFF4A2A1A.toInt()); g.restore()
        var tx = kx; var ty = ky + 14f
        for (s in 1..10) { val u = s / 10f; val nx = kx - 4f + sin(t * 3f - u * 6f) * 4f * u; val ny = ky + 14f + u * 34f; g.line(tx, ty, nx, ny, .7f, 0xFF4A2A1A.toInt()); if (s % 2 == 0) { g.save(); g.translate(nx, ny); g.rotate(sin(t * 3f - u * 6f) * 30f); g.rrect(-2.5f, -1f, 5f, 2f, 1f, if (s % 4 == 0) 0xFFE8344A.toInt() else 0xFF2E7AD0.toInt()); g.restore() }; tx = nx; ty = ny }
        // kite string down to the picnic (catenary)
        var lx = kx; var ly = ky + 4f
        for (s in 1..12) { val u = s / 12f; val nx = kx + (96f - kx) * u; val ny = ky + 4f + (H * .74f - ky) * u + sin(u * PI.toFloat()) * 18f; g.line(lx, ly, nx, ny, .5f, 0x99FFFFFF.toInt()); lx = nx; ly = ny }
        picnic(g, 70f, H * .76f, t)
        // wildflowers
        for (i in 0 until 26) { val x = OA.hash(i + 800) * W; val y = H * .68f + OA.hash(i + 810) * H * .3f; if (abs(x - streamX((y - H * .62f) / (H * .38f))) < 26f) continue
            val sw = sin(t * 1.3f - x * .03f) * 1.5f
            g.circle(x + sw, y, 1.6f + OA.hash(i) * 1f, if (i % 3 == 0) 0xFFE8344A.toInt() else if (i % 3 == 1) 0xFFFFFFFF.toInt() else 0xFFF2D04A.toInt()) }
        Nature.grass(g, W, H - 10f, 12f, 34f, t, n(150), if (dk) 0xFF3E6A28.toInt() else 0xFF5E9E34.toInt(), if (dk) 0xFF8AB04A.toInt() else 0xFFB8E06A.toInt(), 71)
        knottedSabzeh(g, 296f, H - 14f, t)
        for (i in 0 until 3) { val bx = 120f + i * 70f + sin(t * (.7f + i * .2f) + i) * 30f; val by = H * .72f + cos(t * (.9f + i * .1f) + i * 2f) * 16f
            Nature.butterfly(g, bx, by, 7f, t + i, intArrayOfB[i * 2], intArrayOfB[i * 2 + 1]) }
    }
    private val intArrayOfB = intArrayOf(0xFFF29A2E.toInt(), 0xFFF2C84A.toInt(), 0xFFFFFFFF.toInt(), 0xFFE8E0F8.toInt(), 0xFF5A8AF2.toInt(), 0xFF8AB4FF.toInt())
    private fun streamX(u: Float): Float { val q = u.coerceIn(0f, 1f); return if (q < .5f) OA.lerp(155f, 183f, q * 2f) + sin(q * 6.28f) * -20f else OA.lerp(183f, 350f, (q - .5f) * 2f) }
    private val kite = Path2().moveTo(0f, -16f).lineTo(11f, -4f).lineTo(0f, 16f).lineTo(-11f, -4f).close()
    private fun picnic(g: G2, x: Float, y: Float, t: Float) {
        // kilim (gelim) in perspective with diamond pattern
        g.save(); g.translate(x, y); g.scale(1f, .42f)
        g.rrect(-52f, -30f, 104f, 60f, 3f, gelim[0])
        for (r in 0 until 3) for (c in 0 until 5) { g.save(); g.translate(-40f + c * 20f, -18f + r * 18f); g.rotate(45f); g.rect(-5f, -5f, 10f, 10f, gelim[(r + c) % 2 + 1]); g.rect(-2f, -2f, 4f, 4f, gelim[3]); g.restore() }
        g.strokeRRect(-48f, -26f, 96f, 52f, 2f, 2f, gelim[3])
        g.restore()
        // samovar
        val sx = x + 18f; val sy = y - 2f
        g.gradRRect(sx - 9f, sy - 24f, 18f, 20f, 7f, sx - 9f, 0f, sx + 9f, 0f, samovar)
        g.rrect(sx - 5f, sy - 5f, 10f, 5f, 1.5f, samovar[2]); g.rrect(sx - 3f, sy - 30f, 6f, 7f, 2f, samovar[0])
        g.gradRRect(sx - 5f, sy - 38f, 10f, 9f, 4f, sx - 5f, 0f, sx + 5f, 0f, samovar)   // teapot on top
        g.line(sx + 9f, sy - 14f, sx + 13f, sy - 12f, 1.6f, samovar[2])
        // steam from the teapot
        for (k in 0 until 2) { val ph = OA.fract(t * .4f + k * .5f); g.circle(sx + sin(t * 2f + k) * 2f, sy - 40f - ph * 14f, 1.6f + ph * 2f, C.a(-1, .35f * (1f - ph))) }
        // tea glasses and a bowl of fruit
        g.rrect(x - 22f, y - 9f, 5f, 7f, 1.2f, 0xCC9A3A12.toInt()); g.rrect(x - 12f, y - 6f, 5f, 7f, 1.2f, 0xCC9A3A12.toInt())
        OA.ellipse(g, x - 34f, y - 1f, 9f, 3f, 0xFFF2F0EA.toInt()); g.circle(x - 37f, y - 4f, 3f, 0xFFC8182A.toInt()); g.circle(x - 32f, y - 5f, 3f, 0xFF8AC03A.toInt()); g.circle(x - 34f, y - 7f, 2.6f, 0xFFF2A030.toInt())
    }
    private fun knottedSabzeh(g: G2, x: Float, y: Float, t: Float) {
        OA.ellipse(g, x, y + 2f, 26f, 6f, 0xFFD8D2C8.toInt()); OA.ellipse(g, x, y, 23f, 4.4f, 0xFF4E3A22.toInt())
        for (i in 0 until 54) { val u = OA.hash(i * 3 + 900); val bx = x - 20f + u * 40f; val hgt = 24f + OA.hash(i * 3 + 901) * 14f
            val gust = sin(t * 1.3f - bx * .03f) * 6f + OA.n1(t * 2f, i.toFloat()) * 2f
            g.save(); g.translate(bx, y - 1f); g.rotate((u - .5f) * 20f + gust); g.scale(6f, hgt); g.fillPath(OA.blade, C.mix(0xFF4F9A2E.toInt(), 0xFFA8D84A.toInt(), OA.hash(i + 950))); g.restore() }
        // knots: two tall blades bent towards each other and tied (loop + short tails), swaying together
        for (k in 0 until 2) { val kx = x - 8f + k * 16f; val sway = sin(t * 1.3f - kx * .03f) * 3f
            val topY = y - 44f - k * 4f; val c = 0xFF6AAE34.toInt()
            val p = knot; g.save(); g.translate(kx + sway, topY); g.strokePath(p, 1.7f, c); g.restore()
            g.line(kx - 7f, y - 2f, kx - 2.5f + sway, topY + 6f, 1.6f, c); g.line(kx + 7f, y - 2f, kx + 2.5f + sway, topY + 6f, 1.6f, c)
            g.line(kx + sway, topY - 3f, kx - 4f + sway, topY - 10f, 1.3f, c); g.line(kx + sway, topY - 3f, kx + 5f + sway, topY - 9f, 1.3f, c) }
        // red ribbon around the dish
        g.rrect(x - 18f, y - 6f, 36f, 3.5f, 1.5f, 0xFFD7263D.toInt())
    }
    private val knot = Path2().moveTo(-2.5f, 6f).cubicTo(-3f, 0f, 4f, -4f, 3f, 1f).cubicTo(2f, 5f, -4f, 2f, -1f, -3f).lineTo(2.5f, 6f)
}

/**
 * Chaharshanbe Suri: the eve of the last Wednesday — bonfires of brushwood in a lane, sparks rising and cooling, a person
 * leaping over the fire on a parabola every few seconds («زردی من از تو، سرخی تو از من»), smoke, distant fireworks.
 */
class SuriScene : SceneBase("suri") {
    private val skyD = intArrayOf(0xFF05060E.toInt(), 0xFF141430.toInt(), 0xFF3A1E30.toInt())
    private val skyL = intArrayOf(0xFF2A2E5A.toInt(), 0xFF5A4A7A.toInt(), 0xFFB07A6A.toInt())
    private val tmp = Path2()
    private val ground get() = H * .78f
    override fun background(g: G2) {
        OA.vgrad(g, 0f, 0f, W, ground, if (dk) skyD else skyL)
        OA.stars(g, W, H, 0f, 70, .6f, if (dk) .8f else .4f, 51)
        // alley walls (mud-brick houses) silhouettes
        val sil = if (dk) 0xFF0E0A10.toInt() else 0xFF2A2234.toInt()
        Arch.skyline(g, W, ground - 2f, 9f, sil, 0xFFFFC870.toInt(), 13)
        g.rect(0f, ground, W, H - ground, if (dk) 0xFF140E0E.toInt() else 0xFF2E2420.toInt())
        OA.glow(g, W * .5f, ground, 200f, 0x66FF7A20, 1f)
        Nature.fireGlow(g, 90f, ground + 6f, 22f); Nature.fireGlow(g, 200f, ground + 8f, 26f); Nature.fireGlow(g, 300f, ground + 6f, 20f)
    }
    override fun animate(g: G2, t: Float) {
        // distant fireworks (gentle)
        for (k in 0 until 2) { val per = 3.4f + k; val ph = OA.wrap(t + k * 1.7f, per); if (ph < 1.6f) { val bx = 70f + k * 210f; val by = 40f + k * 16f; val r = ph * 28f; val a = (1f - ph / 1.6f)
            for (i in 0 until 16) { val an = i * .3927f; g.circle(bx + cos(an) * r, by + sin(an) * r + ph * ph * 6f, 1.1f, C.a(if (k == 0) 0xFFFFD27A.toInt() else 0xFF7AD8FF.toInt(), a)) } } }
        // smoke
        for (i in 0 until 8) { val ph = OA.fract(t * .12f + i / 8f); val x = 130f + i * 14f + sin(t * .5f + i) * 10f; val y = ground - 30f - ph * 110f; val r = 16f + ph * 30f; val a = (1f - ph) * .6f
            g.circle(x, y, r * .8f, C.a(0x30A09090, a)) }   // v13.1.6 perf: one flat disc per puff (was two overlapping)
        val sp = n(15)   // v13.1.6 perf (was 26 per fire)
        Nature.fire(g, 90f, ground + 6f, 22f, t, 1f, sp, true)
        Nature.fire(g, 200f, ground + 8f, 26f, t + 3f, 2f, sp, true)
        Nature.fire(g, 300f, ground + 6f, 20f, t + 7f, 3f, sp, true)
        // the leap: parabola over the middle fire every 4.5 s
        val per = 4.5f; val ph = OA.wrap(t, per)
        val run = (ph / per)
        val x = 140f + run * 120f
        val jump = ((x - 175f) / 50f).coerceIn(0f, 1f)
        val y = ground + 6f - (if (x in 175f..225f) 4f * 42f * jump * (1f - jump) else 0f)
        val col = 0xFF0A0606.toInt(); val air = x in 175f..225f
        val stride = if (air) .9f else sin(t * 14f) * .6f   // legs split in the air, running stride on the ground
        val S = 30f; val hipX = x; val hipY = y - S * .46f; val sw2 = S * .11f
        g.line(hipX, hipY, hipX + S * .08f, hipY - S * .34f, S * .15f, col)                       // torso, leaning forward
        g.circle(hipX + S * .12f, hipY - S * .46f, S * .1f, col)                                   // head
        val shX = hipX + S * .07f; val shY = hipY - S * .3f
        g.line(shX, shY, shX + S * .22f, shY + (if (air) -S * .2f else S * .08f), sw2 * .8f, col); g.line(shX, shY, shX - S * .2f, shY + (if (air) -S * .16f else S * .1f), sw2 * .8f, col)
        // front leg (knee bent forward) and back leg (trailing)
        val kx1 = hipX + S * .2f * (.4f + stride); val ky1 = hipY + S * .14f; g.line(hipX, hipY, kx1, ky1, sw2, col); g.line(kx1, ky1, kx1 + S * .02f, hipY + S * (if (air) .26f else .46f), sw2, col)
        val kx2 = hipX - S * .16f * (.4f + stride); val ky2 = hipY + S * .2f; g.line(hipX, hipY, kx2, ky2, sw2, col); g.line(kx2, ky2, kx2 - S * .16f * (if (air) 1.4f else .6f), hipY + S * (if (air) .3f else .46f), sw2, col)
        OA.glow(g, x, y - 14f, 18f, 0x55FF9030, .6f)
    }
}

/**
 * Mehregan: the autumn feast of Mithra — a great sun disc with slow rays over golden hills, harvest of pomegranates,
 * apples, grapes and wheat on a cloth, a fire-holder, leaves of the chinar falling and tumbling in the warm wind.
 */
class MehreganScene : SceneBase("mehregan") {
    private val skyL = intArrayOf(0xFFF2C47A.toInt(), 0xFFF8DCA8.toInt(), 0xFFFBEAD0.toInt())
    private val skyD = intArrayOf(0xFF2A1A3A.toInt(), 0xFF8A3A3A.toInt(), 0xFFE88A3A.toInt())
    private val tmp = Path2(); private val cloth = intArrayOf(0xFF7A3A12.toInt(), 0xFF4A2008.toInt())
    override fun background(g: G2) {
        OA.vgrad(g, 0f, 0f, W, H, if (dk) skyD else skyL)
        OA.ridge(g, W, H * .6f, 26f, 22, .5f, if (dk) 0xFF5A2A1E.toInt() else 0xFFD89A4A.toInt(), 0, -1f, tmp)
        OA.ridge(g, W, H * .7f, 16f, 25, .45f, if (dk) 0xFF3A1A12.toInt() else 0xFFB8742E.toInt(), 0, -1f, tmp)
        g.rect(0f, H * .72f, W, H * .28f, if (dk) 0xFF2A140E.toInt() else 0xFFA4642A.toInt())
        for (i in 0 until 6) { val x = 20f + i * 62f; OA.shape(g, OA.cypress, x, H * .7f, 14f, 30f, 0f, if (dk) 0xFF2A1A12.toInt() else 0xFF6A4A1E.toInt()) }
        // v13.1.6 perf: the sun's glow and the harvest table do not move → cached layer
        OA.glow(g, 180f, H * .48f, 120f, if (dk) 0xAAFFB040.toInt() else 0xAAFFFFFF.toInt(), 1f)
        // harvest cloth
        g.gradRRect(40f, H * .8f, 280f, 40f, 8f, 0f, H * .8f, 0f, H, cloth)
        g.line(46f, H * .82f, 314f, H * .82f, 1f, 0xFFE8B84A.toInt())
        g.rrect(64f, H * .78f, 12f, 4f, 2f, 0xFF8A2A1A.toInt())
        // fruits
        for (i in 0 until 3) { val px = 120f + i * 22f; g.save(); g.translate(px, H * .85f - (i % 2) * 6f); g.scale(10f, 10f); g.fillPath(OA.pomegranate, 0xFFB01828.toInt()); g.restore(); g.circle(px - 3f, H * .85f - (i % 2) * 6f - 4f, 2f, 0x55FFFFFF) }
        for (i in 0 until 2) { val px = 196f + i * 18f; g.save(); g.translate(px, H * .86f); g.scale(8f, 8f); g.fillPath(OA.apple, if (i == 0) 0xFFD8302A.toInt() else 0xFFE8B83A.toInt()); g.restore() }
        for (r in 0 until 4) for (c in 0 until 4 - r) g.circle(250f + c * 5f + r * 2.5f, H * .78f + r * 5f, 2.8f, 0xFF6A2A6A.toInt())
        // fire-holder (atashdan)
        g.rrect(292f, H * .8f, 18f, 12f, 3f, 0xFFB08A3A.toInt()); g.rrect(288f, H * .78f, 26f, 4f, 2f, 0xFFC89A4A.toInt())
    }
    override fun animate(g: G2, t: Float) {
        val sx = 180f; val sy = H * .48f
        g.save(); g.translate(sx, sy); g.rotate(t * 3f)
        for (i in 0 until 16) { g.save(); g.rotate(i * 22.5f); g.save(); g.translate(0f, -40f); g.scale(4f, 18f); g.fillPath(OA.flame, C.a(0xFFFFD060.toInt(), .55f)); g.restore(); g.restore() }
        g.restore()
        g.circle(sx, sy, 30f, 0xFFFFC23D.toInt()); g.circle(sx, sy, 24f, 0xFFFFE07A.toInt())
        g.strokeCircle(sx, sy, 27f, 1.2f, 0xFFE8962A.toInt())
        // wheat sheaf
        for (i in 0 until 9) { val a = (i - 4) * 5f + sin(t * 1.2f + i) * 1.5f; g.save(); g.translate(70f, H * .86f); g.rotate(a); g.line(0f, 0f, 0f, -46f, 1f, 0xFFD8A84A.toInt())
            for (k in 0 until 5) { g.save(); g.translate(0f, -40f - k * 2.6f); g.rotate(25f); g.scale(1.3f, 2.6f); g.fillPath(OA.petal, 0xFFE8B84A.toInt()); g.restore()
                g.save(); g.translate(0f, -40f - k * 2.6f); g.rotate(-25f); g.scale(1.3f, 2.6f); g.fillPath(OA.petal, 0xFFD8A040.toInt()); g.restore() }
            g.restore() }
        OA.flame(g, 301f, H * .78f, 14f, t, 5f)
        // chinar leaves falling (tumbling)
        for (i in 0 until n(16)) { val d = .6f + OA.hash(i + 300) * .6f
            val x = OA.wrap(OA.hash(i + 301) * W + t * 12f * d + sin(t + i) * 12f, W + 30f) - 15f; val y = OA.wrap(OA.hash(i + 302) * H + t * 16f * d, H + 30f) - 15f
            val flip = cos(t * 1.4f + i)
            g.save(); g.translate(x, y); g.rotate(t * 50f * (OA.hash(i) - .5f) + i * 40f); g.scale(4.5f * d * (.3f + .7f * abs(flip)), 5f * d)
            g.fillPath(OA.leaf, intArrayOfL[i % 4]); g.restore() }
    }
    private val intArrayOfL = intArrayOf(0xFFD8702A.toInt(), 0xFFB8402A.toInt(), 0xFFE8A83A.toInt(), 0xFF9A5A2A.toInt())
}

/**
 * Sepandarmazgan (29 Bahman): the ancient feast of the Earth and of love — a late-winter sunrise over snow-patched hills,
 * an almond tree starting to bloom, a vase of red roses and tulips, rose petals drifting on the cold air.
 */
class SepandScene : SceneBase("sepand") {
    private val skyL = intArrayOf(0xFFB8D4F0.toInt(), 0xFFF2D8E0.toInt(), 0xFFFBE4D0.toInt())
    private val skyD = intArrayOf(0xFF1E1E44.toInt(), 0xFF6A3A6A.toInt(), 0xFFE89A8A.toInt())
    private val tmp = Path2(); private val vase = intArrayOf(0xFF1E5A8A.toInt(), 0xFF3A86C0.toInt(), 0xFF1A4A74.toInt())
    override fun background(g: G2) {
        OA.vgrad(g, 0f, 0f, W, H, if (dk) skyD else skyL)
        OA.glow(g, 90f, H * .58f, 120f, 0xAAFFD8A0.toInt(), 1f); g.circle(90f, H * .58f, 14f, 0xFFFFE8C0.toInt())
        OA.ridge(g, W, H * .6f, 24f, 31, .5f, if (dk) 0xFF6A5A7A.toInt() else 0xFFA8B0C8.toInt(), if (dk) 0xFFE8D8E8.toInt() else 0xFFFFFFFF.toInt(), -1f, tmp)
        OA.ridge(g, W, H * .74f, 14f, 34, .4f, if (dk) 0xFFD8D0E0.toInt() else 0xFFF4F4FA.toInt(), 0, -1f, tmp)
        g.rect(0f, H * .76f, W, H * .24f, if (dk) 0xFFC8C0D4.toInt() else 0xFFEEEEF6.toInt())
        for (i in 0 until 7) OA.ellipse(g, 30f + i * 50f + OA.hash(i) * 10f, H * .84f + OA.hash(i + 1) * 20f, 14f, 3f, if (dk) 0xFF6A8A4A.toInt() else 0xFF9AC06A.toInt())   // thawing patches
        run { val vx = 270f; val vy = H * .92f   // v13.1.6 perf: the vase does not move → cached layer
            g.save(); g.translate(vx, vy); g.fillPath(vasePath, vase[0]); g.save(); g.clipPath(vasePath); g.gradRRect(-20f, -40f, 40f, 42f, 0f, -20f, 0f, 20f, 0f, vase); g.restore()
        g.line(-12f, -22f, 12f, -22f, 1.2f, 0xFFF2E8D0.toInt()); g.restore()
        }
    }
    override fun animate(g: G2, t: Float) {
        // almond tree (left) with first blossoms
        val bark = if (dk) 0xFF3A2A2A.toInt() else 0xFF5A4038.toInt(); val sw = sin(t * .6f) * 1f
        g.save(); g.translate(60f, H * .82f); g.rotate(sw)
        g.line(0f, 0f, 4f, -60f, 4f, bark); g.line(4f, -60f, -26f, -96f, 2.6f, bark); g.line(4f, -60f, 36f, -100f, 2.6f, bark); g.line(2f, -40f, -30f, -56f, 2f, bark); g.line(20f, -80f, 44f, -78f, 1.6f, bark)
        for (i in 0 until 14) { val bx = floatArrayOfB[i * 2]; val by = floatArrayOfB[i * 2 + 1]; OA.blossomLite(g, bx, by, 4.2f, i * 40f + sin(t * 2f + i) * 5f, if (i % 3 == 0) 0xFFFFFFFF.toInt() else 0xFFF8D0E0.toInt(), 0xFFE07090.toInt()) }
        g.restore()
        // vase with red roses & tulips (right)
        val vx = 270f; val vy = H * .92f
        for (i in 0 until 7) { val a = (i - 3) * 9f + sin(t * .8f + i) * 1.2f; val hh = 64f + OA.hash(i + 70) * 18f
            g.save(); g.translate(vx, vy - 34f); g.rotate(a); g.line(0f, 0f, 0f, -hh, 1.4f, 0xFF3E7A36.toInt())
            g.save(); g.translate(4f, -hh * .5f); g.rotate(40f); g.scale(3f, 6f); g.fillPath(OA.leaf, 0xFF4E8A3E.toInt()); g.restore()
            if (i % 2 == 0) rose(g, 0f, -hh, 7.5f, i) else { g.save(); g.translate(0f, -hh + 8f); g.scale(16f, 16f); g.fillPath(OA.tulipBack, 0xFF9A1020.toInt()); g.fillPath(OA.tulipFront, 0xFFD8203A.toInt()); g.restore() }
            g.restore() }
        // drifting rose petals
        for (i in 0 until n(10)) { val d = .6f + OA.hash(i + 500) * .7f
            val x = OA.wrap(OA.hash(i + 501) * W - t * 10f * d, W + 20f) - 10f; val y = OA.wrap(OA.hash(i + 502) * H + t * 9f * d + sin(t + i) * 8f, H + 20f) - 10f
            val flip = cos(t * 1.2f + i); g.save(); g.translate(x, y); g.rotate(i * 50f + t * 20f); g.scale(2.8f * d * (.3f + .7f * abs(flip)), 3.2f * d); g.fillPath(OA.petal, 0xEED8203A.toInt()); g.restore() }
    }
    private val floatArrayOfB = floatArrayOf(-26f, -96f, -20f, -90f, 36f, -100f, 30f, -94f, 44f, -78f, -30f, -56f, -22f, -52f, 10f, -70f, 20f, -80f, -8f, -78f, 26f, -64f, 4f, -60f, -14f, -66f, 38f, -88f)
    private val vasePath = Path2().moveTo(-10f, -40f).lineTo(10f, -40f).cubicTo(8f, -34f, 20f, -26f, 18f, -12f).cubicTo(16f, -2f, 10f, 0f, 0f, 0f).cubicTo(-10f, 0f, -16f, -2f, -18f, -12f).cubicTo(-20f, -26f, -8f, -34f, -10f, -40f).close()
    /** rose head: spiral of petals (top view, tilted). */
    private fun rose(g: G2, x: Float, y: Float, r: Float, seed: Int) {
        g.save(); g.translate(x, y); g.scale(1f, .85f)
        g.circle(0f, 0f, r, 0xFF9A0E1E.toInt())
        for (k in 0 until 2) { val rr = r * (1f - k * .36f); for (i in 0 until 5) { g.save(); g.rotate(i * 72f + k * 36f + seed * 13f); g.save(); g.translate(0f, -rr * .45f); g.scale(rr * .6f, rr * .55f); g.fillPath(OA.petal, C.mix(0xFFC8102A.toInt(), 0xFFE8304A.toInt(), k / 2f)); g.restore(); g.restore() } }
        g.strokeArc(0f, 0f, r * .25f, 0f, 270f, .8f, 0xFF7A0A18.toInt())
        g.restore()
    }
}
