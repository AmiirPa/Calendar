package ir.nojum.calendar.gfx.ui.occasion

import ir.nojum.calendar.gfx.ui.*
import kotlin.math.*

/**
 * v13.1.6 — dedicated animated scenes for the days that still fell back to another scene (or to the plain daily landscape):
 *
 *  | scene              | day                         | what moves                                                         |
 *  |--------------------|-----------------------------|--------------------------------------------------------------------|
 *  | [RepublicScene]    | 12 Farvardin                | flag of Iran waving over a ballot box, spring tulips, petals       |
 *  | [KhorramshahrScene]| 3 Khordad                   | Khorramshahr Jameh mosque at dawn, Karun shimmer, doves, flag      |
 *  | [GulfScene]        | 10 Ordibehesht              | lenj dhow rocking on the Persian Gulf, waves, gulls, a dolphin     |
 *  | [SadehScene]       | 10 Bahman                   | great bonfire on the snowy plain, sparks, falling snow             |
 *  | [TirganScene]      | 13 Tir                      | water splashes, rainbow tir-o-bad ribbons fluttering, an arrow     |
 *  | [PoetScene]        | 1 & 25 Ordibehesht, 20 Mehr | Saadieh / Ferdowsi tomb / Hafezieh, lamp glow, drifting verses     |
 *  | [Qadr23Scene]      | 23 Ramadan                  | worshippers raising the Qur'an over their heads, lamps, light      |
 *
 * Every scene keeps the cached background + light live layer contract of [SceneBase] (≤ 8 ms per frame on the bench).
 */
internal object OccTitle {
    /** title + pill subtitle, the same type as the painted scenes. [tone] 0 festive-night, 1 festive-day, 2 mourning/solemn. */
    fun draw(g: G2, w: Float, s1: String, s2: String, t: Float, tone: Int, ty: Float = 26f) {
        val size = (17f * ((w - 44f) / g.textWidth(s1, 17f, 2).coerceAtLeast(1f))).coerceIn(12.5f, 17f)
        val sy = ty + 24f
        when (tone) {
            2 -> { g.glowText(s1, w / 2, ty, size, 0xFFF2EEE8.toInt(), C.a(0xCC000000.toInt(), .75f + .25f * sin(t * .9f)), 6f, 0, 2)
                val sw = g.textWidth(s2, 12f, 1) + 22f
                g.rrect(w / 2 - sw / 2, sy - 10f, sw, 20f, 10f, 0xB0101010.toInt()); g.strokeRRect(w / 2 - sw / 2, sy - 10f, sw, 20f, 10f, .6f, 0x80B0A090.toInt())
                g.text(s2, w / 2, sy, 12f, 0xFFE8E0D0.toInt(), 0, 1) }
            else -> { val night = tone == 0
                val tc = if (night) 0xFFFFE6A0.toInt() else 0xFF0B3A5A.toInt(); val glow = if (night) 0xCCB8860B.toInt() else 0xEEFFFFFF.toInt()
                g.glowText(s1, w / 2, ty, size, tc, C.a(glow, .85f + .15f * sin(t * 1.6f)), 6f, 0, 2)
                val sw = g.textWidth(s2, 12f, 1) + 22f
                g.rrect(w / 2 - sw / 2, sy - 10f, sw, 20f, 10f, if (night) 0x8C0B2D3D.toInt() else 0xCCFFFFFF.toInt())
                g.strokeRRect(w / 2 - sw / 2, sy - 10f, sw, 20f, 10f, .6f, if (night) 0x99FFD979.toInt() else 0x990B3A5A.toInt())
                g.text(s2, w / 2, sy, 12f, if (night) 0xFFFFF1C8.toInt() else 0xFF0B3A5A.toInt(), 0, 1) }
        }
    }
    private const val GREEN = 0xFF239F40.toInt(); private const val RED = 0xFFDA0000.toInt(); private const val WHITE = 0xFFF4F4F2.toInt()
    /** flag of Iran (three bands with the takbir marks and a simplified emblem) waving from a pole at (px, top). */
    fun flag(g: G2, px: Float, top: Float, len: Float, bh: Float, t: Float, poleBottom: Float, dk: Boolean, amp: Float = 5f) {
        g.line(px, top - 4f, px, poleBottom, 2.2f, if (dk) 0xFFB8B8C0.toInt() else 0xFF8A8A92.toInt()); g.circle(px, top - 6f, 2.6f, 0xFFE8C060.toInt())
        val strips = (len / 2.2f).toInt().coerceIn(24, 64)
        OA.cloth(g, px, top, len, bh, t, 0f, GREEN, strips, amp, .9f)
        OA.cloth(g, px, top + bh, len, bh, t, 0f, WHITE, strips, amp, .9f)
        OA.cloth(g, px, top + bh * 2, len, bh, t, 0f, RED, strips, amp, .9f)
        for (i in 0 until 9) { val u = (i + .5f) / 9f; val dy = OA.clothDy(u, t, 0f, amp, .9f); val x = px + u * len
            g.rect(x - 2.6f, top + bh - 2f + dy, 5.2f, 1f, 0xCCF4F4F2.toInt()); g.rect(x - 2.6f, top + bh * 2 + 1f + dy, 5.2f, 1f, 0xCCF4F4F2.toInt()) }
        val dy = OA.clothDy(.5f, t, 0f, amp, .9f); val ex = px + .5f * len; val ey = top + bh * 1.5f + dy; val s = bh * .38f
        g.strokeArc(ex - s * .5f, ey, s * .7f, 110f, 140f, s * .16f, RED, true); g.strokeArc(ex + s * .5f, ey, s * .7f, -70f, 140f, s * .16f, RED, true)
        g.line(ex, ey - s * .75f, ex, ey + s * .7f, s * .16f, RED, false)
    }
    fun dove(g: G2, x: Float, y: Float, dir: Float, ph: Float, k: Float, c: Int = 0xF2FFFFFF.toInt()) {
        val wv = sin(ph) * 5f * k
        g.save(); g.translate(x, y); g.scale(dir * k, k)
        g.circle(0f, 0f, 2.6f, c); g.circle(3f, -1.2f, 1.5f, c); g.line(-2f, 0f, -6f, 1.5f, 1.6f, c)
        g.line(-1f, -1f, -4f, -4f - wv, 1.6f, c); g.line(-4f, -4f - wv, -7f, -3f - wv * 1.4f, 1.2f, c)
        g.line(1f, -1f, 2f, -5f - wv, 1.6f, c); g.line(2f, -5f - wv, 0f, -8f - wv * 1.3f, 1.2f, c)
        g.restore()
    }
    fun palm(g: G2, x: Float, y: Float, hh: Float, c: Int, s: Int, t: Float = 0f) {
        g.line(x, y, x + 4f, y - hh, 2.6f, c)
        for (k in 0 until 8) { val a = -170f + k * 23f + OA.hash(s * 10 + k) * 8f + sin(t * 1.1f + k + s) * 3f
            g.save(); g.translate(x + 4f, y - hh); g.rotate(a); g.scale(hh * .36f, 3f); g.translate(1f, 0f); g.fillPath(OA.petal, c); g.restore() }
    }
}

/** 12 Farvardin — Islamic Republic Day: a spring morning (or a starry night), the flag over a ballot box, tulips and blossoms. */
class RepublicScene : SceneBase("republic") {
    private val skyL = intArrayOf(0xFF7EC0EE.toInt(), 0xFFBFE2F6.toInt(), 0xFFEAF6F0.toInt())
    private val skyD = intArrayOf(0xFF08102A.toInt(), 0xFF1A2A5A.toInt(), 0xFF3A4E7A.toInt())
    private val tmp = Path2()
    override fun background(g: G2) {
        OA.vgrad(g, 0f, 0f, W, H, if (dk) skyD else skyL)
        if (dk) OA.stars(g, W, H, 0f, 70, .55f, .8f, 1211) else for (i in 0 until 3) Nature.cloud(g, 60f + i * 120f, 96f + (i % 2) * 14f, 11f, 0xEEFFFFFF.toInt(), 0x33A8B8C8)
        OA.ridge(g, W, H * .7f, 20f, 1212, .5f, if (dk) 0xFF26304E.toInt() else 0xFF9AB4C8.toInt(), if (dk) 0xFF8A94B0.toInt() else 0xFFF4F8FC.toInt(), .3f, tmp)
        OA.vgrad(g, 0f, H * .8f, W, H * .2f, if (dk) intArrayOf(0xFF1E3A26.toInt(), 0xFF10201A.toInt()) else intArrayOf(0xFF7CC06A.toInt(), 0xFF4E9A48.toInt()))
        // ballot box (white, the slot, a small emblem in green)
        val bx = 238f; val by = H * .86f
        g.rrect(bx - 34f, by - 46f, 68f, 46f, 4f, if (dk) 0xFFD8DCE4.toInt() else 0xFFFFFFFF.toInt()); g.strokeRRect(bx - 34f, by - 46f, 68f, 46f, 4f, .8f, 0x55303848)
        g.rrect(bx - 38f, by - 52f, 76f, 8f, 3f, if (dk) 0xFFB8BEC8.toInt() else 0xFFE4E8EE.toInt()); g.rect(bx - 16f, by - 49.5f, 32f, 2.6f, 0xFF303848.toInt())
        g.rect(bx - 34f, by - 30f, 68f, 3f, 0xFF239F40.toInt()); g.rect(bx - 34f, by - 24f, 68f, 3f, 0xFFDA0000.toInt())
        g.strokeCircle(bx, by - 13f, 5f, 1.2f, 0xFF239F40.toInt())
    }
    override fun animate(g: G2, t: Float) {
        OccTitle.flag(g, 70f, 96f, 104f, 15f, t, H * .9f, dk)
        // a ballot slips into the box every few seconds
        val ph = OA.wrap(t, 4f); if (ph < 1.4f) { val y = H * .86f - 86f + ph / 1.4f * 36f; val a = if (ph > 1.1f) (1.4f - ph) / .3f else 1f
            g.rect(229f, y, 18f, 13f, C.a(0xFFFFFFFF.toInt(), a)); g.line(232f, y + 4f, 244f, y + 4f, .6f, C.a(0xFF6A7080.toInt(), a)); g.line(232f, y + 7f, 241f, y + 7f, .6f, C.a(0xFF6A7080.toInt(), a)) }
        for (i in 0 until n(14)) { val x = 6f + i * 26f + OA.hash(i + 1220) * 10f; val sway = sin(t * 1.6f + i * .7f) * 6f
            OA.tulip(g, x, H + 2f, 26f + OA.hash(i + 1221) * 12f, sway, if (i % 3 == 0) 0xFFF2F2EE.toInt() else 0xFFE0283A.toInt(), if (i % 3 == 0) 0xFFD0D4D0.toInt() else 0xFFA81828.toInt(), 0xFF2E7A3A.toInt()) }
        for (i in 0 until n(12)) { val p = OA.wrap(OA.hash(i + 1230) + t * .05f, 1f); val x = OA.hash(i + 1231) * W + sin(t * 1.2f + i) * 10f
            OA.blossom(g, x, -6f + p * (H + 12f), 2.4f, t * 50f + i * 40f, C.a(0xFFFFD6E4.toInt(), sin(p * 3.14f).coerceAtLeast(0f)), 0xFFF6C24A.toInt()) }
        OccTitle.draw(g, W, "روز جمهوری اسلامی", "۱۲ فروردین", t, if (dk) 0 else 1)
    }
}

/** 3 Khordad — liberation of Khorramshahr: the city's Jameh mosque at dawn on the Karun, date palms, the flag raised on the
 *  dome, doves crossing a warm sky; the river shimmers. */
class KhorramshahrScene : SceneBase("khorramshahr") {
    private val skyL = intArrayOf(0xFF7AAEE0.toInt(), 0xFFF2C8A0.toInt(), 0xFFFFE2B0.toInt())
    private val skyD = intArrayOf(0xFF0C1430.toInt(), 0xFF4A2E4E.toInt(), 0xFFC8704A.toInt())
    override fun background(g: G2) {
        OA.vgrad(g, 0f, 0f, W, H, if (dk) skyD else skyL)
        if (dk) OA.stars(g, W, H * .6f, 0f, 50, .5f, .6f, 331)
        OA.glow(g, W * .62f, H * .74f, 150f, 0x88FFC070.toInt(), 1f)
        val sil = if (dk) 0xFF140E14.toInt() else 0xFF5A3E34.toInt(); val ground = H * .8f
        // Jameh mosque of Khorramshahr: one dome on a drum, a single minaret, scarred walls
        g.rect(150f, ground - 34f, 120f, 34f, sil); g.rect(186f, ground - 52f, 48f, 18f, sil)
        OA.shape(g, OA.dome, 210f, ground - 52f, 22f, 17f, 0f, if (dk) 0xFF2A5A6A.toInt() else 0xFF3E8A9A.toInt())
        g.line(210f, ground - 86f, 210f, ground - 94f, 1.4f, sil)
        g.rect(282f, ground - 86f, 9f, 86f, sil); g.rect(279f, ground - 64f, 15f, 4f, sil); OA.shape(g, OA.dome, 286.5f, ground - 86f, 6f, 6f, 0f, sil)
        for (i in 0 until 5) OA.shape(g, OA.arch, 162f + i * 24f, ground - 10f, 5f, 7f, 0f, 0x88FFC870.toInt())
        for (i in 0 until 9) g.circle(160f + OA.hash(i + 340) * 100f, ground - 6f - OA.hash(i + 341) * 26f, .9f + OA.hash(i + 342), 0x55000000)   // scars
        for (i in 0 until 6) { val x = 14f + i * 22f + (if (i > 2) 236f else 0f); OccTitle.palm(g, x, ground, 34f + OA.hash(i + 350) * 14f, sil, i) }
        g.rect(0f, ground, W, 4f, sil)
        OA.vgrad(g, 0f, ground + 4f, W, H - ground - 4f, if (dk) intArrayOf(0xFF3A2A3A.toInt(), 0xFF141020.toInt()) else intArrayOf(0xFFE8B890.toInt(), 0xFF6A8AA0.toInt()))
    }
    override fun animate(g: G2, t: Float) {
        val ground = H * .8f
        OccTitle.flag(g, 120f, ground - 82f, 54f, 8f, t, ground, dk, 3f)
        for (i in 0 until n(26)) { val y = ground + 8f + OA.hash(i + 360) * (H - ground - 12f); val x = OA.wrap(OA.hash(i + 361) * W + t * (6f + OA.hash(i + 362) * 8f), W)
            val a = .25f + .35f * sin(t * 2f + i); g.line(x - 5f, y, x + 5f, y, .8f, C.a(0xFFFFE6B8.toInt(), a.coerceAtLeast(0f))) }
        for (i in 0 until 5) { val per = 12f + i * 2.1f; val p = OA.wrap(t / per + OA.hash(i + 370), 1f); val x = -20f + p * (W + 40f)
            OccTitle.dove(g, x, 84f + OA.hash(i + 371) * 40f + sin(t * 1.2f + i) * 5f, 1f, t * 9f + i, .9f) }
        OccTitle.draw(g, W, "آزادسازی خرمشهر", "۳ خرداد · روز مقاومت، ایثار و پیروزی", t, if (dk) 0 else 1)
    }
}

/** 10 Ordibehesht — National Persian Gulf Day: a lenj (dhow) rocking on the blue Gulf, gulls, a dolphin leaping now and then. */
class GulfScene : SceneBase("gulf") {
    private val skyL = intArrayOf(0xFF5AA8E8.toInt(), 0xFFA8D8F4.toInt(), 0xFFF0F4E8.toInt())
    private val skyD = intArrayOf(0xFF061026.toInt(), 0xFF16305A.toInt(), 0xFFE0905A.toInt())
    private val seaL = intArrayOf(0xFF2E9AC8.toInt(), 0xFF0E5E8E.toInt()); private val seaD = intArrayOf(0xFF1E4A6A.toInt(), 0xFF06182A.toInt())
    private val hull = Path2().moveTo(-38f, -10f).lineTo(40f, -14f).cubicTo(34f, -2f, 24f, 4f, 8f, 5f).lineTo(-26f, 5f).cubicTo(-34f, 2f, -38f, -4f, -38f, -10f).close()
    private val sail = Path2().moveTo(-4f, -66f).cubicTo(14f, -52f, 26f, -34f, 30f, -18f).lineTo(-20f, -16f).cubicTo(-12f, -34f, -8f, -50f, -4f, -66f).close()
    override fun background(g: G2) {
        OA.vgrad(g, 0f, 0f, W, H * .64f, if (dk) skyD else skyL)
        if (dk) OA.stars(g, W, H * .5f, 0f, 50, .5f, .7f, 1011)
        val sun = if (dk) 0xFFFFB070.toInt() else 0xFFFFF4C8.toInt(); OA.glow(g, 90f, H * .5f, 80f, C.a(sun, .7f), 1f); g.circle(90f, H * .5f, 13f, sun)
        OA.vgrad(g, 0f, H * .64f, W, H * .36f, if (dk) seaD else seaL)
        g.rect(300f, H * .64f - 6f, 60f, 6f, if (dk) 0xFF1A2232.toInt() else 0xFF8AA0A8.toInt())   // a far island
        for (i in 0 until 3) Nature.cloud(g, 170f + i * 80f, 40f + (i % 2) * 16f, 9f, if (dk) 0x22FFFFFF else 0xDDFFFFFF.toInt(), if (dk) 0x11000000 else 0x33A8B8C8)
    }
    override fun animate(g: G2, t: Float) {
        val sea = H * .64f
        for (i in 0 until n(30)) { val y = sea + 4f + OA.hash(i + 1020) * (H - sea - 6f); val k = (y - sea) / (H - sea)
            val x = OA.wrap(OA.hash(i + 1021) * W - t * (8f + 14f * k), W); val l = 4f + 8f * k
            g.line(x - l, y, x + l, y, .7f + .6f * k, C.a(-1, (.18f + .3f * k) * (.6f + .4f * sin(t * 2f + i)))) }
        // dolphin: leaps every 9 s
        val dp = OA.wrap(t, 9f); if (dp < 1.6f) { val u = dp / 1.6f; val x = 300f - u * 70f; val y = sea + 18f - sin(u * PI.toFloat()) * 26f
            g.save(); g.translate(x, y); g.rotate(-60f + u * 120f); OA.ellipse(g, 0f, 0f, 9f, 3.2f, if (dk) 0xFF8AA0B8.toInt() else 0xFF4A6A80.toInt()); g.line(-8f, 0f, -12f, -3f, 1.4f, if (dk) 0xFF8AA0B8.toInt() else 0xFF4A6A80.toInt()); g.restore() }
        // lenj
        val bx = 190f + sin(t * .25f) * 16f; val by = sea + 34f + sin(t * 1.1f) * 2.2f; val roll = sin(t * 1.1f + .6f) * 3.5f
        g.save(); g.translate(bx, by); g.rotate(roll)
        g.fillPath(hull, if (dk) 0xFF4A2A18.toInt() else 0xFF8A4E26.toInt()); g.rect(-34f, -11f, 72f, 2f, 0xFFE8C070.toInt())
        g.line(0f, -10f, -4f, -70f, 1.6f, 0xFF3A2414.toInt()); g.line(-22f, -15f, 32f, -17f, 1f, 0xFF3A2414.toInt())
        g.fillPath(sail, if (dk) 0xFFD8CCB0.toInt() else 0xFFF8F0DC.toInt())
        g.restore()
        OA.ellipse(g, bx, by + 6f, 44f, 3f, 0x33000000)
        for (i in 0 until 4) { val p = OA.wrap(t / (14f + i * 3f) + OA.hash(i + 1030), 1f); val x = W + 10f - p * (W + 20f)
            Nature.bird(g, x, 60f + OA.hash(i + 1031) * 40f + sin(t + i) * 4f, 6f, t + i, if (dk) 0xFFE8E8F0.toInt() else 0xFF2A3440.toInt()) }
        OccTitle.draw(g, W, "روز ملی خلیج فارس", "۱۰ اردیبهشت", t, if (dk) 0 else 1)
    }
}

/** 10 Bahman — Sadeh, the ancient fire festival fifty days before Nowruz: a great bonfire on the snowy plain at night. */
class SadehScene : SceneBase("sadeh") {
    private val skyD = intArrayOf(0xFF040814.toInt(), 0xFF101A38.toInt(), 0xFF3A2A44.toInt())
    private val skyL = intArrayOf(0xFF2E3E6E.toInt(), 0xFF6A5A8A.toInt(), 0xFFE8A07A.toInt())
    private val tmp = Path2()
    override fun background(g: G2) {
        OA.vgrad(g, 0f, 0f, W, H, if (dk) skyD else skyL)
        OA.stars(g, W, H * .6f, 0f, 90, .6f, if (dk) .9f else .4f, 1101)
        OA.ridge(g, W, H * .7f, 26f, 1102, .5f, if (dk) 0xFF1E2438.toInt() else 0xFF4A4A6A.toInt(), if (dk) 0xFF9AA4C0.toInt() else 0xFFE8ECF4.toInt(), .35f, tmp)
        OA.vgrad(g, 0f, H * .78f, W, H * .22f, if (dk) intArrayOf(0xFF8A90A8.toInt(), 0xFF3A3E52.toInt()) else intArrayOf(0xFFE4E8F0.toInt(), 0xFFB8BCD0.toInt()))
        OA.glow(g, 180f, H * .82f, 150f, 0x77FF8A30, 1f)
        val sil = 0xFF120C10.toInt()
        for (i in 0 until 7) { val x = 70f + i * 36f + (if (i > 2) 32f else 0f); val y = H * .86f + (i % 2) * 6f; val s = 1f + OA.hash(i + 1110) * .3f
            g.circle(x, y - 22f * s, 4f * s, sil); g.rrect(x - 5f * s, y - 18f * s, 10f * s, 18f * s, 4f * s, sil) }
    }
    override fun animate(g: G2, t: Float) {
        Nature.fire(g, 180f, H * .84f, 34f, t, 3f, n(26))
        for (i in 0 until n(30)) { val p = OA.wrap(OA.hash(i + 1120) + t * (.05f + .03f * OA.hash(i + 1121)), 1f); val x = OA.hash(i + 1122) * W + sin(t + i) * 8f
            g.circle(x, -4f + p * (H + 8f), .9f + OA.hash(i + 1123) * 1.1f, C.a(-1, .8f * sin(p * 3.14f))) }
        OccTitle.draw(g, W, "جشن سده", "۱۰ بهمن · پنجاه روز مانده به نوروز", t, 0)
    }
}

/** 13 Tir — Tirgan, the summer water festival: splashing water arcs, rainbow tir-o-bad ribbons on the wrist fluttering,
 *  Arash's arrow crossing the sky over Damavand. */
class TirganScene : SceneBase("tirgan") {
    private val skyL = intArrayOf(0xFF3E9AE8.toInt(), 0xFF8ACCF4.toInt(), 0xFFE4F4F8.toInt())
    private val skyD = intArrayOf(0xFF081430.toInt(), 0xFF1A3466.toInt(), 0xFF3A5A8A.toInt())
    private val bow = intArrayOf(0xFFE53935.toInt(), 0xFFFB8C00.toInt(), 0xFFFDD835.toInt(), 0xFF43A047.toInt(), 0xFF1E88E5.toInt(), 0xFF3949AB.toInt(), 0xFF8E24AA.toInt())
    private val tmp = Path2()
    override fun background(g: G2) {
        OA.vgrad(g, 0f, 0f, W, H, if (dk) skyD else skyL)
        if (dk) OA.stars(g, W, H * .6f, 0f, 60, .5f, .7f, 1301)
        OA.ridge(g, W, H * .66f, 44f, 1302, .3f, if (dk) 0xFF2A3654.toInt() else 0xFF8A9AB8.toInt(), if (dk) 0xFFC8D0E0.toInt() else 0xFFFFFFFF.toInt(), .55f, tmp)
        OA.vgrad(g, 0f, H * .74f, W, H * .26f, if (dk) intArrayOf(0xFF1A4A6A.toInt(), 0xFF0A2236.toInt()) else intArrayOf(0xFF5AC0E8.toInt(), 0xFF1E7AB0.toInt()))
        if (!dk) for (i in bow.indices) g.strokeArc(250f, H * .74f, 90f - i * 3.2f, 180f, 180f, 3.2f, C.a(bow[i], .22f), false)
    }
    override fun animate(g: G2, t: Float) {
        // water arcs (bowls thrown) with droplets
        for (k in 0 until 3) { val per = 2.6f + k * .5f; val ph = OA.wrap(t + k * .9f, per) / per; val ox = 60f + k * 120f; val oy = H * .8f
            for (i in 0 until n(14)) { val v = .7f + OA.hash(k * 40 + i) * .6f; val ang = -1.2f - OA.hash(k * 40 + i + 1) * .7f
                val x = ox + cos(ang) * 120f * v * ph * (if (k == 1) -1f else 1f); val y = oy + sin(ang) * 190f * v * ph + 200f * ph * ph
                if (y < oy + 4f) { g.circle(x, y, 2.4f, C.a(0xFFE8F6FF.toInt(), (1f - ph * .7f))); g.circle(x - .6f, y - .6f, .9f, C.a(-1, 1f - ph * .7f)) } }
            OA.ellipse(g, ox, oy + 2f, 14f + 8f * ph, 3f, C.a(-1, .35f * (1f - ph))) }
        for (i in 0 until n(24)) { val y = H * .76f + OA.hash(i + 1310) * H * .22f; val x = OA.wrap(OA.hash(i + 1311) * W + t * 12f, W)
            g.line(x - 5f, y, x + 5f, y, .8f, C.a(-1, .25f + .25f * sin(t * 3f + i))) }
        // tir-o-bad: a rainbow cord tied on a branch, its tails fluttering
        g.line(250f, 70f, 352f, 60f, 3f, 0xFF5A3A22.toInt())
        for (i in bow.indices) { val bx = 300f + i * 2f; for (s in 0 until 10) { val u = s / 10f; val dx = sin(t * 3f - u * 5f + i) * 6f * u
            g.line(bx + dx, 66f + u * 50f, bx + sin(t * 3f - (u + .1f) * 5f + i) * 6f * (u + .1f), 66f + (u + .1f) * 50f, 1.6f, bow[i]) } }
        // Arash's arrow crosses every 10 s
        val ap = OA.wrap(t, 10f) / 2.2f; if (ap < 1f) { val x = -20f + ap * (W + 40f); val y = 70f - sin(ap * PI.toFloat()) * 30f; val ang = cos(ap * PI.toFloat()) * -20f
            g.save(); g.translate(x, y); g.rotate(ang); g.line(-16f, 0f, 10f, 0f, 1.2f, if (dk) 0xFFE8E0C8.toInt() else 0xFF3A2A1A.toInt())
            g.line(10f, 0f, 6f, -2.5f, 1.2f, 0xFFB0B8C0.toInt()); g.line(10f, 0f, 6f, 2.5f, 1.2f, 0xFFB0B8C0.toInt()); g.line(-16f, 0f, -19f, -3f, 1f, 0xFFE53935.toInt()); g.line(-16f, 0f, -19f, 3f, 1f, 0xFFE53935.toInt()); g.restore()
            for (i in 1..6) g.circle(x - i * 6f, y + sin((ap - i * .02f) * PI.toFloat()) * 30f - sin(ap * PI.toFloat()) * 30f, .9f, C.a(0xFFFFF4C8.toInt(), (1f - i / 7f) * .7f)) }
        OccTitle.draw(g, W, "جشن تیرگان", "۱۳ تیر · جشن آب و باران", t, if (dk) 0 else 1)
    }
}

/** Poets' days: 0 Saadi (1 Ordibehesht · the turquoise Saadieh dome, Shiraz), 1 Ferdowsi (25 Ordibehesht · the stone tomb at
 *  Tus, Persian language day), 2 Hafez (20 Mehr · the Hafezieh pavilion with its copper dome between cypresses). A lamp
 *  glows, verses drift up like light, petals (spring) or leaves (autumn) fall. */
class PoetScene : SceneBase("poet") {
    private val skyD = intArrayOf(0xFF0A0E24.toInt(), 0xFF22284E.toInt(), 0xFF5A4A6A.toInt())
    private val skyL = intArrayOf(0xFF8AC0E8.toInt(), 0xFFD8ECF4.toInt(), 0xFFF8F0DC.toInt())
    private val verses = arrayOf(arrayOf("بنی‌آدم اعضای یکدیگرند", "که در آفرینش ز یک گوهرند"),
        arrayOf("توانا بود هر که دانا بود", "ز دانش دل پیر برنا بود"),
        arrayOf("الا یا ایها الساقی ادر کأساً و ناولها", "که عشق آسان نمود اول ولی افتاد مشکل‌ها"))
    private val v get() = cx.variant.coerceIn(0, 2)
    override fun background(g: G2) {
        OA.vgrad(g, 0f, 0f, W, H, if (dk) skyD else skyL)
        if (dk) OA.stars(g, W, H * .6f, 0f, 70, .55f, .8f, 1401 + v)
        val ground = H * .86f
        OA.vgrad(g, 0f, ground, W, H - ground, if (dk) intArrayOf(0xFF2A2A34.toInt(), 0xFF14141C.toInt()) else intArrayOf(0xFFD8CCB0.toInt(), 0xFFB8A888.toInt()))
        val stone = if (dk) 0xFF3A3A48.toInt() else 0xFFE8DCC0.toInt(); val stoneSh = if (dk) 0xFF26262F.toInt() else 0xFFC8B898.toInt()
        val cyp = if (dk) 0xFF0E1E16.toInt() else 0xFF2E5A3A.toInt()
        for (sd in -1..1 step 2) for (k in 0 until 2) { val x = 180f + sd * (110f + k * 34f); val hh = 70f - k * 12f
            g.save(); g.translate(x, ground - hh * .62f); g.scale(8f, hh * .62f); g.fillPath(OA.petal, cyp); g.restore() }
        when (v) {
            0 -> { // Saadieh: columned portico with a tall turquoise tiled dome
                g.rect(120f, ground - 40f, 120f, 40f, stone); for (i in 0 until 7) g.rect(124f + i * 18f, ground - 40f, 5f, 40f, stoneSh)
                g.rect(116f, ground - 46f, 128f, 7f, stone); g.rect(158f, ground - 70f, 44f, 24f, stone)
                OA.shape(g, OA.dome, 180f, ground - 70f, 20f, 17f, 0f, if (dk) 0xFF1E7A88.toInt() else 0xFF2EA8B8.toInt()); g.line(180f, ground - 104f, 180f, ground - 112f, 1.2f, stone) }
            1 -> { // Ferdowsi tomb: stepped base, square block with columns, flat crown
                for (i in 0 until 4) g.rect(100f + i * 8f, ground - 8f - i * 7f, 160f - i * 16f, 8f, if (i % 2 == 0) stone else stoneSh)
                g.rect(130f, ground - 98f, 100f, 62f, stone); for (i in 0 until 4) g.rect(134f + i * 28f, ground - 92f, 6f, 54f, stoneSh)
                g.rect(124f, ground - 106f, 112f, 9f, stone); g.rect(150f, ground - 114f, 60f, 8f, stoneSh)
                g.rect(170f, ground - 70f, 20f, 34f, stoneSh) }
            else -> { // Hafezieh: eight columns under a copper (green) helmet dome on a raised plinth
                g.rect(130f, ground - 12f, 100f, 12f, stone); for (i in 0 until 6) g.rect(136f + i * 17f, ground - 62f, 4f, 50f, stoneSh)
                g.rect(128f, ground - 66f, 104f, 6f, stone)
                OA.shape(g, OA.dome, 180f, ground - 66f, 46f, 13f, 0f, if (dk) 0xFF3A6A5A.toInt() else 0xFF5A9A82.toInt())
                g.rrect(160f, ground - 24f, 40f, 10f, 2f, if (dk) 0xFFB8B0A0.toInt() else 0xFFFFFFFF.toInt()) }
        }
    }
    override fun animate(g: G2, t: Float) {
        val ground = H * .86f
        // lamp at the foot of the tomb
        OA.flame(g, 180f, ground - 4f, 6f, t, 1.3f)
        // verses drifting up and fading
        val vs = verses[v]; val p = OA.wrap(t / 6f, 2f); val i = p.toInt(); val a = sin((p - i) * PI.toFloat()).coerceAtLeast(0f)
        g.text(vs[i], W / 2, H - 13f + (1f - a) * 3f, 11.5f, C.a(if (dk) 0xFFFFE8B8.toInt() else 0xFF4A3418.toInt(), a), 0, 1)
        // petals (spring days) / chinar leaves (Hafez, autumn)
        for (i in 0 until n(14)) { val p = OA.wrap(OA.hash(i + 1410) + t * (.04f + .02f * OA.hash(i + 1411)), 1f); val x = OA.hash(i + 1412) * W + sin(t * 1.3f + i) * 12f; val y = -6f + p * (H + 12f)
            val c = if (v == 2) (if (i % 2 == 0) 0xFFE08A2A.toInt() else 0xFFB84A1E.toInt()) else (if (i % 2 == 0) 0xFFFFD6E4.toInt() else 0xFFFFFFFF.toInt())
            g.save(); g.translate(x, y); g.rotate(t * 70f + i * 40f); g.scale(2.6f, 1.6f + abs(sin(t * 2f + i))); g.fillPath(OA.petal, C.a(c, .9f * sin(p * 3.14f).coerceAtLeast(0f))); g.restore() }
        val (s1, s2) = when (v) { 0 -> "روز بزرگداشت سعدی" to "۱ اردیبهشت · شیراز"; 1 -> "روز بزرگداشت فردوسی" to "۲۵ اردیبهشت · پاسداشت زبان فارسی"; else -> "روز بزرگداشت حافظ" to "۲۰ مهر · حافظیه، شیراز" }
        OccTitle.draw(g, W, s1, s2, t, if (dk) 0 else 1)
    }
}

/** 23 Ramadan — the night of Qadr most kept in Iran: worshippers in a lit mosque raising the Qur'an over their heads
 *  («قرآن به سر»), hanging lamps flickering, light descending from the dome. */
class Qadr23Scene : SceneBase("qadr23") {
    private val wallD = intArrayOf(0xFF0A0E22.toInt(), 0xFF141E40.toInt()); private val wallL = intArrayOf(0xFF2A3466.toInt(), 0xFF4A5A90.toInt())
    override fun background(g: G2) {
        OA.vgrad(g, 0f, 0f, W, H, if (dk) wallD else wallL)
        // three tall arches with tile borders
        for (i in 0 until 3) { val x = 70f + i * 110f
            OA.shape(g, OA.arch, x, H * .78f, 40f, 120f, 0f, if (dk) 0xFF101830.toInt() else 0xFF243066.toInt())
            g.strokeRRect(x - 42f, H * .1f, 84f, H * .7f, 6f, 1f, 0x55D2A24A) }
        g.rect(0f, H * .78f, W, H * .22f, 0xFF3A1A22.toInt())
        for (i in 0 until 6) g.rect(i * 62f + 4f, H * .8f, 54f, H * .2f, 0xFF6A1E2A.toInt())   // prayer carpets
        OA.glow(g, 180f, 0f, 160f, 0x66FFF0C0, 1f)
    }
    override fun animate(g: G2, t: Float) {
        for (i in 0 until 5) { val a = (i - 2) * 10f + sin(t * .2f + i) * 1.5f
            g.save(); g.translate(180f, -10f); g.rotate(a); g.gradRRect(-7f, 0f, 14f, H, 7f, 0f, 0f, 0f, H, intArrayOf(0x33FFF4D0, 0x00FFF4D0)); g.restore() }
        for (i in 0 until 5) { val x = 36f + i * 72f; val L = 30f + (i % 2) * 16f
            g.line(x, 0f, x, L, .6f, 0x88E8C870.toInt()); val f = .8f + .2f * sin(t * 6f + i * 2f) * sin(t * 2.3f + i)
            OA.glow(g, x, L + 6f, 16f, 0x88FFD27A.toInt(), f); g.rrect(x - 4f, L, 8f, 11f, 3f, C.a(0xFFFFE6A0.toInt(), f)) }
        // rows of seated worshippers; the Qur'an rises over the head in a slow wave down the row
        val sil = 0xFF0A0A12.toInt(); val book = 0xFF1E6A48.toInt()
        for (row in 0 until 2) { val y = H * .88f + row * 16f; val s = 1.25f + row * .3f
            for (i in 0 until 7) { val x = 26f + i * 52f + row * 26f; if (x > W + 10f) continue
                val lift = (.5f + .5f * sin(t * .8f - i * .6f - row)).let { it * it }
                g.circle(x, y - 22f * s, 5f * s, sil); g.rrect(x - 8f * s, y - 17f * s, 16f * s, 20f * s, 6f * s, sil)
                val by = y - 28f * s - lift * 6f * s
                g.line(x - 6f * s, y - 12f * s, x - 4f * s, by + 2f, 2.2f * s, sil); g.line(x + 6f * s, y - 12f * s, x + 4f * s, by + 2f, 2.2f * s, sil)
                g.rrect(x - 6f * s, by - 2.5f * s, 12f * s, 4f * s, 1f, book); g.rect(x - .5f, by - 2.5f * s, 1f, 4f * s, 0xFFE8C870.toInt()) } }
        g.glowText("لَيْلَةُ الْقَدْرِ خَيْرٌ مِنْ أَلْفِ شَهْرٍ", 180f, 24f, 14f, 0xFFF4E6C0.toInt(), 0x55FFE8A0, 3f, 0, 1)
        val sub = "شب بیست و سوم ماه رمضان · احیا"; val sw = g.textWidth(sub, 11.5f, 1) + 22f
        g.rrect(W / 2 - sw / 2, 40f, sw, 20f, 10f, 0x8C0B1D3D.toInt()); g.text(sub, W / 2, 50f, 11.5f, 0xFFFFF1C8.toInt(), 0, 1)
    }
}

/** QADR nights: 19–21 keep the drawn Qadr scene; 4 = the 23rd night → worshippers raising the Qur'an (vector).
 *  v13.1.7: the painted Najaf-in-mourning image (AI-generated) was removed at the owner's request. */
class QadrHub : OccScene {
    private val base by lazy { QadrScene() }
    private val q23 by lazy { Qadr23Scene() }
    fun pick(c: DayCtx): OccScene = if (c.variant == 4) q23 else base
    override fun draw(g: G2, w: Float, h: Float, t: Float, c: DayCtx) = pick(c).draw(g, w, h, t, c)
}
