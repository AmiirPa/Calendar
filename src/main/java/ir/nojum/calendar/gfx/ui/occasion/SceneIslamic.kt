package ir.nojum.calendar.gfx.ui.occasion

import ir.nojum.calendar.gfx.ui.*
import kotlin.math.*

internal object Lights {
    /** fanous lantern hanging from (px, py) on a cord of length L, swinging as a damped-free pendulum. */
    fun fanous(g: G2, px: Float, py: Float, L: Float, s: Float, glass: Int, t: Float, seed: Float, metal: Int = 0xFF6A4A1E.toInt()) {
        val w0 = sqrt(9.8f / (L * .02f)) * .5f
        val th = (5f + OA.hash((seed * 7).toInt()) * 5f) * cos(t * w0 + seed)
        g.save(); g.translate(px, py); g.rotate(th)
        g.line(0f, 0f, 0f, L, .7f, C.a(metal, .9f))
        OA.glow(g, 0f, L + s * 1.1f, s * 3.4f, C.a(glass, .55f), .85f + .1f * OA.n1(t * 4f, seed))
        g.save(); g.translate(0f, L); g.scale(s, s); g.fillPath(OA.fanous, metal); g.restore()
        g.save(); g.translate(0f, L + s * .55f); g.scale(s * .82f, s * .9f); g.rrect(-.55f, 0f, 1.1f, 1f, .1f, glass)
        g.rrect(-.55f, 0f, 1.1f, .22f, .05f, 0x66FFFFFF); g.restore()
        g.line(-s * .2f, L + s * .55f, -s * .2f, L + s * 1.45f, s * .07f, metal); g.line(s * .2f, L + s * .55f, s * .2f, L + s * 1.45f, s * .07f, metal)
        g.circle(0f, L - s * .12f, s * .14f, metal); g.line(0f, L + s * 2f, 0f, L + s * 2.4f, s * .08f, metal); g.circle(0f, L + s * 2.45f, s * .1f, metal)
        g.restore()
    }
    /** string of small bulbs along a catenary from (x0,y0) to (x1,y1) with sag; twinkle. */
    fun bulbs(g: G2, x0: Float, y0: Float, x1: Float, y1: Float, sag: Float, n: Int, t: Float, cols: IntArray, wire: Int) {
        var lx = x0; var ly = y0
        for (i in 1..n) { val u = i / n.toFloat(); val x = OA.lerp(x0, x1, u); val y = OA.lerp(y0, y1, u) + sag * 4f * u * (1f - u)
            g.line(lx, ly, x, y, .5f, wire); lx = x; ly = y
            if (i < n) { val c = cols[i % cols.size]; val tw = .6f + .4f * sin(t * 3f + i * 1.7f); OA.glow(g, x, y + 2f, 6f, C.a(c, .8f), tw * .8f); g.circle(x, y + 2f, 1.3f, C.a(c, .6f + .4f * tw)) } }
    }
    fun crescentMoon(g: G2, x: Float, y: Float, r: Float, rot: Float, col: Int) {
        OA.glow(g, x, y, r * 4f, C.a(col, .45f), 1f)
        g.save(); g.translate(x, y); g.rotate(rot); g.scale(-r, r); g.fillPath(OA.crescent, col); g.restore()
    }
}

/** Ramadan: the crescent, a teal-indigo night (iftar dusk in light mode), mosque skyline, swinging fanous lanterns on cords and strings of lights. */
class RamadanScene : SceneBase("ramadan") {
    private val skyD = intArrayOf(0xFF04101C.toInt(), 0xFF0A2438.toInt(), 0xFF173E58.toInt(), 0xFF2A5468.toInt())
    private val skyL = intArrayOf(0xFF4A4A8A.toInt(), 0xFF8A6A9A.toInt(), 0xFFE8A08A.toInt(), 0xFFF6C890.toInt())
    private val skyS = floatArrayOf(0f, .45f, .8f, 1f)
    private val glassC = intArrayOf(0xFFFFC24A.toInt(), 0xFF3AD0C0.toInt(), 0xFFE84A5A.toInt(), 0xFFFFE08A.toInt(), 0xFF6A9AF2.toInt())
    override fun background(g: G2) {
        OA.vgrad(g, 0f, 0f, W, H, if (dk) skyD else skyL, skyS)
        OA.stars(g, W, H, 0f, 90, .7f, if (dk) .9f else .5f, 61)
        val sil = if (dk) 0xFF04080E.toInt() else 0xFF2A2440.toInt()
        Arch.skyline(g, W, H - 18f, 10f, C.mix(sil, 0xFF3A5A7A.toInt(), .25f), 0xFFFFD27A.toInt(), 401)
        Arch.shrine(g, W * .62f, H - 14f, 11f, sil, 0xFFFFD27A.toInt(), true)
        g.rect(0f, H - 16f, W, 16f, sil)
    }
    override fun animate(g: G2, t: Float) {
        Lights.crescentMoon(g, 70f, 46f, 22f, -20f + sin(t * .2f) * 1f, 0xFFFFF0C0.toInt())
        OA.shape(g, OA.star5, 92f, 40f, 3.2f, 3.2f, 0f, C.a(0xFFFFF0C0.toInt(), .8f + .2f * sin(t * 2f)))
        Lights.bulbs(g, -4f, 6f, W + 4f, 10f, 26f, 22, t, glassC, 0x88FFFFFF.toInt())
        val xs = lxs
        for (i in 0 until 6) Lights.fanous(g, xs[i], 6f + 26f * 4f * (xs[i] / W) * (1f - xs[i] / W) + 2f, 18f + (i % 3) * 16f, 9f + (i % 2) * 2f, glassC[i % 5], t, i * 1.9f)
    }
    private val lxs = floatArrayOf(128f, 166f, 204f, 246f, 290f, 330f)
}

/** Shab-e Qadr: deep night, beams of light descending, motes of light coming down (descent of the angels, 97:4), an open
 *  Qur'an on a carved rahl with light rising from its pages, prayer beads; verse 97:3 «لَیْلَةُ الْقَدْرِ خَیْرٌ مِنْ أَلْفِ شَهْرٍ». */
class QadrScene : SceneBase("qadr") {
    private val skyD = intArrayOf(0xFF02040E.toInt(), 0xFF0A1030.toInt(), 0xFF141E4A.toInt())
    private val skyL = intArrayOf(0xFF2A3A7A.toInt(), 0xFF5A6AA8.toInt(), 0xFFA8B0D8.toInt())
    private val rahl = intArrayOf(0xFF5A3418.toInt(), 0xFF8A5A2A.toInt())
    override fun background(g: G2) {
        OA.vgrad(g, 0f, 0f, W, H, if (dk) skyD else skyL)
        OA.stars(g, W, H, 0f, 130, .85f, .9f, 71)
        g.rect(0f, H * .86f, W, H * .14f, if (dk) 0xFF060818.toInt() else 0xFF2A3060.toInt())
        // prayer rug edge
        g.rrect(70f, H * .87f, 220f, 40f, 4f, 0xFF6A1420.toInt()); g.strokeRRect(76f, H * .89f, 208f, 40f, 2f, 1f, 0xFFD2A24A.toInt())
    }
    override fun animate(g: G2, t: Float) {
        // descending beams (slow pulse)
        for (i in 0 until 7) { val a = (i - 3) * 9f + sin(t * .2f + i) * 1.5f; val al = .07f + .05f * sin(t * .7f + i * 1.3f)
            g.save(); g.translate(180f, -20f); g.rotate(a); g.gradRRect(-8f, 0f, 16f, H * 1.1f, 8f, 0f, 0f, 0f, H, beamC); g.restore()
            if (al < 0f) continue }
        OA.glow(g, 180f, -10f, 120f, 0x88FFF4D0.toInt(), .7f + .1f * sin(t))
        // motes descending in gentle spirals
        for (i in 0 until n(34)) { val d = .5f + OA.hash(i + 700) * .8f
            val ph = OA.wrap(OA.hash(i + 701) + t * .04f * d, 1f)
            val x = 180f + (OA.hash(i + 702) - .5f) * 300f * ph + sin(t * 1.3f + i) * 8f; val y = ph * H * .9f
            val a = sin(ph * PI.toFloat())
            OA.glow(g, x, y, 5f * d, 0xCCFFF4C0.toInt(), a * .8f); g.circle(x, y, .8f * d, C.a(-1, a)) }
        // rahl (X stand) + open Qur'an
        val bx = 180f; val by = H * .86f
        g.save(); g.translate(bx, by)
        g.save(); g.rotate(28f); g.gradRRect(-4f, -34f, 8f, 40f, 2f, -4f, 0f, 4f, 0f, rahl); g.restore()
        g.save(); g.rotate(-28f); g.gradRRect(-4f, -34f, 8f, 40f, 2f, -4f, 0f, 4f, 0f, rahl); g.restore()
        OA.glow(g, 0f, -34f, 60f, 0xAAFFE8A0.toInt(), .8f + .1f * sin(t * 1.5f))
        g.fillPath(pageL, 0xFFF8F0DC.toInt()); g.fillPath(pageR, 0xFFF4EAD2.toInt())
        g.strokePath(pageL, .6f, 0xFF1E6A48.toInt()); g.strokePath(pageR, .6f, 0xFF1E6A48.toInt())
        for (k in 0 until 6) { g.line(-34f, -40f + k * 3.6f, -8f, -38f + k * 3.6f, .6f, 0x99202020.toInt()); g.line(8f, -38f + k * 3.6f, 34f, -40f + k * 3.6f, .6f, 0x99202020.toInt()) }
        g.rrect(-38f, -24f, 76f, 4f, 1.5f, 0xFF1E6A48.toInt())
        g.restore()
        // tasbih (prayer beads) on the rug
        for (i in 0 until 33) { val a = i / 33f * 6.283f; g.circle(250f + cos(a) * 12f, by + 14f + sin(a) * 4f, 1.4f, 0xFF4AA88A.toInt()) }
        g.line(250f, by + 18f, 252f, by + 26f, .8f, 0xFF2E7A60.toInt())
        // verse (Qur'an 97:3)
        val tc = if (dk) 0xFFF4E6C0.toInt() else 0xFFFFF8E8.toInt()
        g.glowText("لَيْلَةُ الْقَدْرِ خَيْرٌ مِنْ أَلْفِ شَهْرٍ", 180f, 30f, 15f, tc, 0x55FFE8A0, 3f, 0, 1)
    }
    private val beamC = intArrayOf(0x44FFF4D0, 0x00FFF4D0)
    private val pageL = Path2().moveTo(0f, -22f).cubicTo(-10f, -26f, -26f, -26f, -38f, -22f).lineTo(-38f, -46f).cubicTo(-26f, -50f, -10f, -50f, 0f, -44f).close()
    private val pageR = Path2().moveTo(0f, -22f).cubicTo(10f, -26f, 26f, -26f, 38f, -22f).lineTo(38f, -46f).cubicTo(26f, -50f, 10f, -50f, 0f, -44f).close()
}

/** Eid al-Fitr: dawn of the 1st of Shawwal — the thin new crescent low in a golden sky, mosque skyline, hanging golden
 *  eight-point stars bobbing on threads, festive sparkles floating up. */
class FitrScene : SceneBase("fitr") {
    private val skyL = intArrayOf(0xFF7AA8E0.toInt(), 0xFFF2C8A8.toInt(), 0xFFFFE6B0.toInt())
    private val skyD = intArrayOf(0xFF101A3A.toInt(), 0xFF5A3A6A.toInt(), 0xFFE8A060.toInt())
    override fun background(g: G2) {
        OA.vgrad(g, 0f, 0f, W, H, if (dk) skyD else skyL)
        OA.stars(g, W, H, 0f, 60, .5f, if (dk) .7f else .25f, 81)
        OA.glow(g, W * .5f, H, 220f, 0x88FFD27A.toInt(), 1f)
        Arch.skyline(g, W, H - 12f, 9f, if (dk) 0xFF1A1428.toInt() else 0xFF5A4A6A.toInt(), 0xFFFFD27A.toInt(), 503)
        Arch.shrine(g, W * .5f, H - 10f, 12f, if (dk) 0xFF140E1E.toInt() else 0xFF4A3A5A.toInt(), 0xFFFFE6A0.toInt(), true, if (dk) 0xFF2E7A5A.toInt() else 0xFF3E8A6A.toInt())
    }
    override fun animate(g: G2, t: Float) {
        Lights.crescentMoon(g, 322f, 84f, 14f, 30f, 0xFFFFF4D0.toInt())
        for (i in 0 until 6) { val x = 26f + i * 50f; val L = 26f + (i % 3) * 22f; val bob = sin(t * 1.4f + i) * 3f; val rot = sin(t * .9f + i * 1.3f) * 14f
            g.line(x, 0f, x, L + bob, .6f, 0xAAE8C870.toInt())
            OA.glow(g, x, L + bob + 8f, 18f, 0x77FFD27A, .8f)
            g.save(); g.translate(x, L + bob + 8f); g.rotate(rot); g.scale(8f * (.4f + .6f * abs(cos(t * .8f + i))), 8f); g.fillPath(OA.star8, 0xFFE8B84A.toInt()); g.scale(.55f, .55f); g.fillPath(OA.star8, 0xFFFFE08A.toInt()); g.restore() }
        for (i in 0 until n(30)) { val ph = OA.wrap(OA.hash(i + 900) + t * .06f, 1f); val x = OA.hash(i + 901) * W + sin(t + i) * 6f; val y = H - ph * H
            val a = sin(ph * PI.toFloat()); g.circle(x, y, .9f + OA.hash(i) * 1.1f, C.a(0xFFFFE6A0.toInt(), a)) }
    }
}

/** Eid al-Adha (variant 0): the Ka'ba with the tawaf — pilgrims circling counter-clockwise on the white mataf in perspective.
 *  Arafa (variant 1): Jabal al-Rahma at sunset with its white pillar and pilgrims in white. */
class AdhaScene : SceneBase("adha") {
    private val skyL = intArrayOf(0xFF8AC0E8.toInt(), 0xFFD8E8F0.toInt(), 0xFFF4EAD8.toInt())
    private val skyD = intArrayOf(0xFF0A1028.toInt(), 0xFF2A2A54.toInt(), 0xFF6A4A6A.toInt())
    private val matD = intArrayOf(0xFF8A8694.toInt(), 0xFFC8C4D0.toInt()); private val matL = intArrayOf(0xFFDCD8D0.toInt(), 0xFFFAF8F4.toInt())
    private val skyA = intArrayOf(0xFF3A3A6A.toInt(), 0xFFD87A5A.toInt(), 0xFFF8C070.toInt())
    private val tmp = Path2()
    override fun background(g: G2) {
        if (cx.variant == 1) {
            OA.vgrad(g, 0f, 0f, W, H, if (dk) skyD else skyA); OA.glow(g, 290f, H * .62f, 120f, 0xAAFFC070.toInt(), 1f); g.circle(290f, H * .62f, 16f, 0xFFFFD8A0.toInt())
            OA.ridge(g, W, H * .7f, 40f, 91, .5f, if (dk) 0xFF2A1E26.toInt() else 0xFF8A5A4A.toInt(), 0, .45f, tmp)
            g.rect(0f, H * .72f, W, H * .28f, if (dk) 0xFF3A2A2A.toInt() else 0xFFC8A07A.toInt())
            return
        }
        OA.vgrad(g, 0f, 0f, W, H, if (dk) skyD else skyL)
        if (dk) OA.stars(g, W, H, 0f, 70, .5f, .7f, 91)
        // the Haram arcades + minarets
        val arc = if (dk) 0xFF2A2834.toInt() else 0xFFD8D2C8.toInt()
        g.rect(0f, H * .42f, W, 26f, arc)
        for (i in 0 until 18) OA.shape(g, OA.arch, 10f + i * 20f, H * .42f + 14f, 7f, 9f, 0f, if (dk) 0xFFFFD890.toInt() else 0xFF8A8478.toInt())
        for (k in 0 until 4) { val mx = 30f + k * 100f; g.rect(mx - 3f, H * .1f, 6f, H * .32f, arc); OA.shape(g, OA.dome, mx, H * .1f, 3.5f, 4f, 0f, arc); g.circle(mx, H * .2f, 4f, arc) }
        OA.vgrad(g, 0f, H * .5f, W, H * .5f, if (dk) matD else matL)   // mataf marble
        OA.glow(g, 180f, H * .62f, 160f, if (dk) 0x55FFE0A0 else 0x22000000, 1f)
    }
    override fun animate(g: G2, t: Float) {
        if (cx.variant == 1) { arafa(g, t); return }
        val kx = 180f; val ky = H * .66f
        // pilgrims behind the Ka'ba (far half of the orbit), then the Ka'ba, then the near half
        pilgrims(g, t, kx, ky, true)
        // Ka'ba in 3/4 view
        val fw = 34f; val sw = 20f; val hh = 46f; g.save(); g.translate(kx, ky); g.scale(1.35f, 1.35f); g.translate(-kx, -ky)
        g.rect(kx - fw, ky - hh, fw, hh, 0xFF141416.toInt()); g.rect(kx, ky - hh + 4f, sw, hh - 4f, 0xFF0A0A0C.toInt())
        g.save(); g.translate(kx, ky); g.fillPath(kTop, 0xFF2A2A2E.toInt()); g.fillPath(kBand, 0xFFB08A3A.toInt()); g.restore()
        g.rect(kx - fw, ky - hh + 10f, fw, 5f, 0xFFD4A84A.toInt())
        g.rrect(kx - 12f, ky - 30f, 9f, 18f, 1f, 0xFFC89A3A.toInt()); g.rect(kx - 11f, ky - 28f, 7f, 14f, 0xFFE8C060.toInt())
        g.line(kx - fw, ky - hh, kx - fw, ky, .5f, 0x55FFFFFF); g.restore()
        pilgrims(g, t, kx, ky, false)
        // doves
        for (i in 0 until 4) { val x = OA.wrap(t * 22f + i * 90f, W + 40f) - 20f; Nature.bird(g, x, 40f + i * 8f + sin(t + i) * 4f, 4f, t + i, if (dk) 0xFFD8D8E0.toInt() else 0xFF5A5A6A.toInt()) }
    }
    /** Ka'ba roof and the side of the gold band (hizam), local to the Ka'ba's front-bottom corner. */
    private val kTop = Path2().moveTo(-34f, -46f).lineTo(0f, -46f).lineTo(20f, -42f).lineTo(-14f, -42f).close()
    private val kBand = Path2().moveTo(0f, -36f).lineTo(20f, -32f).lineTo(20f, -27f).lineTo(0f, -31f).close()
    private fun pilgrims(g: G2, t: Float, kx: Float, ky: Float, far: Boolean) {
        val n = n(300)
        for (i in 0 until n) { val ring = OA.hash(i + 1000).let { it * it }; val rx = 56f + ring * 150f; val ry = rx * .3f
            val sp = .22f - ring * .12f
            val a = OA.hash(i + 1001) * 6.283f + t * sp       // counter-clockwise seen from above → on screen moves right at the front
            val x = kx + cos(a) * rx; val y = ky - 8f + sin(a) * ry
            val isFar = sin(a) < 0; if (isFar != far) continue
            val sc = .8f + (y - (ky - 8f - ry)) / (2 * ry + 1f) * .6f
            g.circle(x, y - 3f * sc, 1.3f * sc, if (OA.hash(i) < .8f) 0xFFFFFFFF.toInt() else 0xFF2A2A2A.toInt())
            g.rect(x - 1.1f * sc, y - 2f * sc, 2.2f * sc, 3f * sc, if (OA.hash(i) < .8f) 0xFFF4F4F0.toInt() else 0xFF2A2A2A.toInt()) }
    }
    private fun arafa(g: G2, t: Float) {
        val px = 150f; val py = H * .7f - 38f
        g.rect(px - 2.5f, py - 26f, 5f, 26f, 0xFFF4F4F0.toInt())
        for (i in 0 until n(160)) { val x = OA.hash(i + 2000) * W; val y = H * .72f + OA.hash(i + 2001) * H * .28f; val bob = sin(t * 1.5f + i) * .4f
            g.circle(x, y + bob, .9f + (y - H * .72f) / (H * .28f) * 1.4f, 0xFFF8F8F4.toInt()) }
        for (i in 0 until 3) { val x = OA.wrap(t * 14f + i * 120f, W + 40f) - 20f; Nature.bird(g, x, 50f + i * 10f, 4f, t + i, 0xFF3A2A2A.toInt()) }
    }
}

/** Eid Ghadir: green festive — the pond of Khumm among palms at golden dusk, garlands of green / white / gold pennants
 *  waving, green flags, golden lights and gentle green-gold fireworks. */
class GhadirScene : SceneBase("ghadir") {
    private val skyD = intArrayOf(0xFF061A14.toInt(), 0xFF0E3A2A.toInt(), 0xFF6A7A3A.toInt(), 0xFFE8C060.toInt())
    private val skyL = intArrayOf(0xFF7AC8A8.toInt(), 0xFFB8E8C8.toInt(), 0xFFF0F0C0.toInt(), 0xFFFFE8A0.toInt())
    private val skyS = floatArrayOf(0f, .4f, .8f, 1f)
    private val penn = intArrayOf(0xFF0E7A44.toInt(), 0xFFF4F4E8.toInt(), 0xFFE8B84A.toInt(), 0xFF14A060.toInt())
    private val tmp = Path2()
    override fun background(g: G2) {
        OA.vgrad(g, 0f, 0f, W, H * .74f, if (dk) skyD else skyL, skyS)
        if (dk) OA.stars(g, W, H, 0f, 60, .45f, .7f, 111)
        OA.ridge(g, W, H * .72f, 10f, 113, .45f, if (dk) 0xFF1A2A1A.toInt() else 0xFFC8B87A.toInt(), 0, -1f, tmp)
        g.rect(0f, H * .72f, W, H * .28f, if (dk) 0xFF2A2A14.toInt() else 0xFFE0C890.toInt())
        OA.ellipse(g, 200f, H * .84f, 120f, 14f, if (dk) 0xFF2A5A5A.toInt() else 0xFF6AB8C0.toInt())     // the pond
        for (i in 0 until 5) palm(g, 70f + i * 60f + (if (i == 2) 70f else 0f), H * .78f, 40f + OA.hash(i + 3) * 18f, if (dk) 0xFF0E1A10.toInt() else 0xFF3A5A2A.toInt(), i)
    }
    private fun palm(g: G2, x: Float, y: Float, hh: Float, c: Int, s: Int) {
        val tr = Path2().moveTo(x - 2.5f, y).quadTo(x + 3f, y - hh * .5f, x + 6f, y - hh).lineTo(x + 8f, y - hh).quadTo(x + 5f, y - hh * .5f, x + 2.5f, y).close(); g.fillPath(tr, c)
        for (k in 0 until 7) { val a = -160f + k * 24f + OA.hash(s * 10 + k) * 8f; g.save(); g.translate(x + 7f, y - hh); g.rotate(a); g.scale(16f, 3.4f); g.translate(1f, 0f); g.rotate(0f); g.fillPath(OA.leaf.let { OA.petal }, c); g.restore() }
    }
    override fun animate(g: G2, t: Float) {
        // reflections shimmer on the pond
        for (i in 0 until 12) { val x = 100f + i * 17f + sin(t + i) * 3f; g.line(x - 5f, H * .84f + (i % 3) * 3f - 3f, x + 5f, H * .84f + (i % 3) * 3f - 3f, .7f, C.a(0xFFFFE8A0.toInt(), .35f + .25f * sin(t * 2f + i))) }
        // fireworks (green / gold), gentle
        for (k in 0 until 3) { val per = 3.2f + k * .7f; val ph = OA.wrap(t + k * 1.1f, per); if (ph < 1.8f) { val bx = 70f + k * 110f; val by = 44f + (k % 2) * 18f; val r = (1f - exp(-ph * 2.2f)) * 30f; val a = 1f - ph / 1.8f
            for (i in 0 until 18) { val an = i * .349f; g.circle(bx + cos(an) * r, by + sin(an) * r + ph * ph * 5f, 1.2f, C.a(if ((i + k) % 2 == 0) 0xFF4AE88A.toInt() else 0xFFFFD86A.toInt(), a)) }
            OA.glow(g, bx, by, r, 0x5560FFA0, a * .5f) } }
        // pennant garlands (catenary, each pennant swings)
        for (row in 0 until 2) { val y0 = 8f + row * 30f; val sag = 22f; val n = 16
            var lx = -4f; var ly = y0
            for (i in 0..n) { val u = i / n.toFloat(); val x = -4f + (W + 8f) * u; val y = y0 + sag * 4f * u * (1f - u) + sin(t * 1.2f + row) * 1.5f * 4f * u * (1f - u)
                g.line(lx, ly, x, y, .6f, 0xAAE8D8A0.toInt()); lx = x; ly = y
                if (i < n) { val sw = sin(t * 2.4f + i * .7f + row) * 12f
                    g.save(); g.translate(x + (W + 8f) / n * .5f, y + 1f); g.rotate(sw); g.fillPath(pennant, penn[(i + row) % 4]); g.restore() } } }
        // green flags at the sides
        g.line(18f, 70f, 18f, H * .8f, 1.8f, 0xFF3A2A1A.toInt()); OA.cloth(g, 18f, 72f, 50f, 26f, t, 1f, 0xFF0E7A44.toInt(), 28, 3.5f, 1f, 1f)
        g.line(342f, 70f, 342f, H * .8f, 1.8f, 0xFF3A2A1A.toInt()); OA.cloth(g, 342f, 72f, 50f, 26f, t, 2f, 0xFF0E7A44.toInt(), 28, 3.5f, 1f, -1f)
        OA.shape(g, OA.drop, 18f, 66f, 3f, 5f, 0f, 0xFFE8B84A.toInt()); OA.shape(g, OA.drop, 342f, 66f, 3f, 5f, 0f, 0xFFE8B84A.toInt())
    }
    private val pennant = Path2().moveTo(-6f, 0f).lineTo(6f, 0f).lineTo(0f, 13f).close()
}

/** Mab'ath: Jabal al-Nour before dawn, light pouring from the cave of Hira in slowly turning rays, stars fading, motes rising. */
class MabathScene : SceneBase("mabath") {
    private val skyD = intArrayOf(0xFF04061A.toInt(), 0xFF141A44.toInt(), 0xFF4A3A6A.toInt(), 0xFFC88A6A.toInt())
    private val skyL = intArrayOf(0xFF5A6AA8.toInt(), 0xFF9A9AC8.toInt(), 0xFFE8C0B0.toInt(), 0xFFFFE0B0.toInt())
    private val skyS = floatArrayOf(0f, .4f, .8f, 1f)
    private val mtn = Path2().moveTo(0f, 240f).lineTo(0f, 214f).cubicTo(40f, 206f, 70f, 196f, 100f, 180f).lineTo(118f, 170f).cubicTo(136f, 150f, 150f, 130f, 166f, 116f).lineTo(176f, 110f)
        .lineTo(186f, 118f).cubicTo(204f, 134f, 222f, 150f, 246f, 160f).lineTo(262f, 166f).cubicTo(290f, 180f, 330f, 196f, 360f, 204f).lineTo(360f, 240f).close()
    private val mtn2 = Path2().moveTo(0f, 240f).lineTo(0f, 196f).cubicTo(30f, 188f, 50f, 186f, 70f, 192f).cubicTo(90f, 198f, 104f, 204f, 120f, 206f).lineTo(260f, 206f).cubicTo(290f, 190f, 320f, 176f, 360f, 180f).lineTo(360f, 240f).close()
    private val rayC = intArrayOf(0x66FFF0C0, 0x00FFF0C0)
    override fun background(g: G2) { OA.vgrad(g, 0f, 0f, W, H, if (dk) skyD else skyL, skyS); OA.stars(g, W, H, 0f, 110, .7f, if (dk) .9f else .4f, 121) }
    override fun animate(g: G2, t: Float) {
        val cxp = 168f; val cyp = H * .58f
        g.save(); g.translate(cxp, cyp); g.rotate(t * 2f)
        for (i in 0 until 14) { g.save(); g.rotate(i * 25.7f + sin(t * .5f + i) * 2f); g.gradRRect(-5f, 0f, 10f, 260f, 5f, 0f, 0f, 0f, 260f, rayC); g.restore() }
        g.restore()
        OA.glow(g, cxp, cyp, 90f, 0xCCFFF0C0.toInt(), .8f + .1f * sin(t * 1.2f))
        g.save(); g.scale(W / 360f, H / 240f); g.fillPath(mtn2, if (dk) 0xFF1A1428.toInt() else 0xFF5A4A6A.toInt()); g.fillPath(mtn, if (dk) 0xFF0C0A14.toInt() else 0xFF3A3050.toInt()); g.restore()
        OA.ellipse(g, cxp, cyp + 2f, 6f, 4f, 0xFFFFF4D0.toInt()); OA.glow(g, cxp, cyp, 18f, 0xFFFFFFFF.toInt(), .9f)
        for (i in 0 until n(30)) { val ph = OA.wrap(OA.hash(i + 1200) + t * .05f, 1f); val an = OA.hash(i + 1201) * 6.283f; val r = ph * 150f
            val a = (1f - ph); g.circle(cxp + cos(an) * r, cyp + sin(an) * r * .7f - ph * 20f, 1f, C.a(0xFFFFF4D0.toInt(), a)) }
    }
}

/** Nimeh Sha'ban: a celebrating lane at night — zig-zag strings of coloured bulbs, lanterns, a lit dome, fireworks bursting
 *  with gravity and fading trails (variant 1, the Sha'baniyeh days: lights only, no fireworks). */
class ShabanScene : SceneBase("shaban") {
    private val skyD = intArrayOf(0xFF050818.toInt(), 0xFF101A3E.toInt(), 0xFF1E2E5A.toInt())
    private val skyL = intArrayOf(0xFF2A3A7A.toInt(), 0xFF5A5A9A.toInt(), 0xFFB08AA8.toInt())
    private val bulbC = intArrayOf(0xFFFFD24A.toInt(), 0xFF4AE88A.toInt(), 0xFF5AB8FF.toInt(), 0xFFFF6A8A.toInt(), 0xFFFFFFFF.toInt())
    override fun background(g: G2) {
        OA.vgrad(g, 0f, 0f, W, H, if (dk) skyD else skyL); OA.stars(g, W, H, 0f, 80, .6f, .8f, 131)
        Arch.skyline(g, W, H - 10f, 11f, if (dk) 0xFF070A16.toInt() else 0xFF241E3A.toInt(), 0xFFFFD27A.toInt(), 133)
        // v13.1.6: the Jamkaran mosque larger (it was a speck under the lights) with its blue dome lit from below
        OA.glow(g, W * .5f, H - 40f, 120f, 0x664A8AE0, 1f)
        Arch.shrine(g, W * .5f, H - 8f, 20f, if (dk) 0xFF070A16.toInt() else 0xFF241E3A.toInt(), 0xFFFFE08A.toInt(), true, if (dk) 0xFF3A7AC0.toInt() else 0xFF4A8AD0.toInt())
    }
    override fun animate(g: G2, t: Float) {
        if (cx.variant == 0) for (k in 0 until 4) { val per = 2.8f + k * .6f; val ph = OA.wrap(t + k * .9f, per)
            val bx = 50f + k * 86f; val by = 40f + (k % 2) * 26f
            if (ph < .6f) { val y = H - (H - by) * (1f - (1f - ph / .6f).let { it * it }); g.circle(bx, y, 1.2f, 0xFFFFE8A0.toInt()); g.line(bx, y, bx, y + 10f, .8f, 0x88FFE8A0.toInt()) }
            else if (ph < 2.4f) { val q = ph - .6f; val r = (1f - exp(-q * 2.4f)) * 34f; val a = 1f - q / 1.8f; val col = bulbC[k % 4]
                for (i in 0 until 22) { val an = i * .2856f; val x = bx + cos(an) * r; val y = by + sin(an) * r + 9f * q * q
                    g.line(x - cos(an) * 4f, y - sin(an) * 4f, x, y, 1f, C.a(col, a * .5f)); g.circle(x, y, 1.2f, C.a(col, a)) }
                OA.glow(g, bx, by, r * 1.2f, C.a(col, .5f), a * .5f) } }
        for (row in 0 until 3) { val y0 = 10f + row * 22f
            Lights.bulbs(g, -6f, y0, W * .5f, y0 + 18f, 10f, 12, t + row, bulbC, 0x66FFFFFF)
            Lights.bulbs(g, W * .5f, y0 + 18f, W + 6f, y0, 10f, 12, t + row + 5f, bulbC, 0x66FFFFFF) }
        Lights.fanous(g, 30f, 0f, 70f, 9f, 0xFF4AE88A.toInt(), t, 1f); Lights.fanous(g, 330f, 0f, 76f, 9f, 0xFFFFD24A.toInt(), t, 2f)
    }
}

/** Mawlid (Prophet's birthday & the Imams' births): Mohammadi (damask) roses opening on a branch, petals and light drifting
 *  up, the Prophet's green dome (v0, v2) or a golden-domed shrine (v1 Imam Ali – Najaf, v3 Imam Reza – Mashhad). */
class MawlidScene : SceneBase("mawlid") {
    private val skyD = intArrayOf(0xFF0A1424.toInt(), 0xFF1E3A4A.toInt(), 0xFF6A8A6A.toInt(), 0xFFE8D090.toInt())
    private val skyL = intArrayOf(0xFF9AD0E8.toInt(), 0xFFD0EEE8.toInt(), 0xFFF8F4D8.toInt(), 0xFFFFF0C8.toInt())
    private val skyS = floatArrayOf(0f, .4f, .8f, 1f)
    override fun background(g: G2) {
        OA.vgrad(g, 0f, 0f, W, H, if (dk) skyD else skyL, skyS)
        if (dk) OA.stars(g, W, H, 0f, 70, .5f, .8f, 141)
        OA.glow(g, W * .5f, H * .8f, 170f, 0x88FFF0B0.toInt(), 1f)
        val sil = if (dk) 0xFF0E1A1E.toInt() else 0xFF8AA0A0.toInt()
        Arch.skyline(g, W, H - 10f, 8f, C.mix(sil, -1, if (dk) .05f else .25f), 0xFFFFE08A.toInt(), 143)
        val gold = cx.variant == 1 || cx.variant == 3
        Arch.shrine(g, W * .5f, H - 8f, 13f, sil, 0xFFFFE6A0.toInt(), true, if (gold) 0xFFE0B04A.toInt() else 0xFF1E8A5A.toInt())
    }
    override fun animate(g: G2, t: Float) {
        val pink = if (cx.variant == 2) 0xFFF8F0F4.toInt() else 0xFFE87AA0.toInt(); val pink2 = if (cx.variant == 2) 0xFFFFFFFF.toInt() else 0xFFF6A8C4.toInt()
        // rising petals and light motes
        for (i in 0 until n(26)) { val ph = OA.wrap(OA.hash(i + 1400) + t * .05f, 1f); val x = OA.hash(i + 1401) * W + sin(t * .8f + i) * 12f; val y = H - ph * (H + 20f)
            if (i % 2 == 0) { g.save(); g.translate(x, y); g.rotate(t * 30f + i * 40f); g.scale(2.6f * (.3f + .7f * abs(cos(t + i))), 3.2f); g.fillPath(OA.petal, C.a(pink2, sin(ph * 3.14f))); g.restore() }
            else { OA.glow(g, x, y, 5f, 0xCCFFF0B0.toInt(), sin(ph * 3.14f)) } }
        // rose branches from both lower corners
        for (side in 0..1) { val sx = if (side == 0) -6f else W + 6f; val dir = if (side == 0) 1f else -1f; val sw = sin(t * .7f + side) * 1.5f
            g.save(); g.translate(sx, H + 6f); g.rotate(sw * dir); g.scale(dir, 1f)
            g.line(0f, 0f, 60f, -70f, 2.4f, 0xFF3E6A2E.toInt()); g.line(30f, -36f, 76f, -38f, 1.8f, 0xFF3E6A2E.toInt())
            for (k in 0 until 4) { g.save(); g.translate(18f + k * 14f, -22f - k * 15f); g.rotate(-40f + k * 20f); g.scale(4f, 7f); g.fillPath(OA.leaf, 0xFF4E8A3A.toInt()); g.restore() }
            val open = .85f + .15f * sin(t * .8f + side)
            rose(g, 60f, -72f, 11f * open, pink, pink2, side); rose(g, 78f, -38f, 8f * open, pink, pink2, side + 2)
            g.restore() }
    }
    private fun rose(g: G2, x: Float, y: Float, r: Float, c1: Int, c2: Int, s: Int) {
        g.save(); g.translate(x, y)
        for (i in 0 until 5) { g.save(); g.rotate(i * 72f + s * 20f); g.save(); g.translate(0f, -r * .5f); g.scale(r * .62f, r * .62f); g.fillPath(OA.petal, c1); g.restore(); g.restore() }
        for (i in 0 until 5) { g.save(); g.rotate(i * 72f + 36f + s * 20f); g.save(); g.translate(0f, -r * .3f); g.scale(r * .42f, r * .42f); g.fillPath(OA.petal, c2); g.restore(); g.restore() }
        g.circle(0f, 0f, r * .22f, 0xFFE8C04A.toInt()); g.restore()
    }
}
