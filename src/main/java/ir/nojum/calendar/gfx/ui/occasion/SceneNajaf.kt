package ir.nojum.calendar.gfx.ui.occasion

import ir.nojum.calendar.gfx.ui.*
import kotlin.math.*

/**
 * v13.1.5 — 13 Rajab: birth of Imam Ali (ع) · Father's day (events.json 466). Dedicated scene (was the generic «mawlid» scene).
 *
 * Static layer (cached once per size / light-dark): a painted view of the Imam Ali shrine in Najaf — the central golden dome
 * behind the golden iwan, the two golden minarets, the tiled facade and courtyard arcades (assets/occ/najaf_night.jpg for dark,
 * najaf_day.jpg for light; 1376×768, AI-assisted illustration, see assets/ATTRIBUTIONS.txt), with the sky continued above it.
 *
 * Live layer (time-based, no allocation per frame): twinkling stars, a light sweep across the golden dome with sparkles, pulsing
 * minaret balconies, two strings of festive bulbs (chasing twinkle) tied to the minarets, four swaying lanterns with flickering
 * flames, firework bursts in the sky on both sides of the shrine, falling green-and-gold confetti, rising light motes, and the
 * title «ولادت امیرالمؤمنین علی (ع)» with «روز پدر مبارک».
 *
 * Budget: ≈ 180 primitives per frame and ≤ 14 radial gradients at tier 2 (particle counts scale with [pk]); the photo itself is
 * blitted from the cached layer. The host pauses the loop when the hero is off-screen, the screen is off or battery saver is on.
 */
class NajafScene : SceneBase("najaf") {
    private val IW = 1376f; private val IH = 768f
    private var ih = 200f; private var y0 = 0f
    private fun px(u: Float) = u / IW * W
    private fun py(v: Float) = y0 + v / IH * ih

    private fun layout() { ih = W * IH / IW; y0 = H - ih }

    override fun background(g: G2) {
        layout()
        // sky continued above the painting (its top row colour), then the painting itself
        val row = if (dk) 0xFF081320.toInt() else 0xFF8ABDDB.toInt()
        if (y0 > 0f) OA.vgrad(g, 0f, 0f, W, y0 + 2f, intArrayOf(if (dk) 0xFF050D18.toInt() else 0xFF7DB2D6.toInt(), row))
        g.image(if (dk) "occ/najaf_night.jpg" else "occ/najaf_day.jpg", 0f, y0, W, ih)
        // the painting's top edge is not one flat colour: a short fade into the sky colour hides the seam
        if (y0 > 0f) OA.vgrad(g, 0f, y0 - .5f, W, 16f, intArrayOf(row, C.a(row, 0f)))
    }

    // ---- dome (image coords) ----
    private val dome = Path2()
    private var domeKey = -1f
    private fun domePath() {
        val key = W * 1000f + y0; if (key == domeKey) return; domeKey = key
        dome.ops.clear(); dome.native = null; dome.nativeN = -1
        dome.moveTo(px(584f), py(356f)).cubicTo(px(574f), py(292f), px(628f), py(236f), px(688f), py(214f))
            .cubicTo(px(748f), py(236f), px(802f), py(292f), px(792f), py(356f)).close()
    }

    override fun animate(g: G2, t: Float) {
        layout(); domePath()
        val gold = 0xFFFFD979.toInt(); val green = 0xFF3DDC84.toInt(); val white = 0xFFFFFFFF.toInt()
        // 1) stars (dark sky only, outside the building)
        if (dk) for (i in 0 until n(34)) {
            val x = OA.hash(i * 7 + 3) * W; val y = OA.hash(i * 7 + 4) * (y0 + 95f)
            if (x > px(400f) && x < px(980f) && y > py(140f)) continue
            val a = .35f + .65f * (.5f + .5f * sin(t * (1.3f + OA.hash(i) * 2f) + i * 1.7f))
            g.circle(x, y, .55f + OA.hash(i * 7 + 5) * .7f, C.a(white, a * .85f))
            if (i % 6 == 0) { g.line(x - 2.6f, y, x + 2.6f, y, .4f, C.a(white, a * .5f)); g.line(x, y - 2.6f, x, y + 2.6f, .4f, C.a(white, a * .5f)) }
        }
        // 2) dome: breathing halo, light sweep, sparkles
        val dcx = px(688f); val dcy = py(292f); val dw = px(800f) - px(576f)
        OA.glow(g, dcx, dcy, dw * 1.05f, if (dk) 0x66FFD36A else 0x55FFF2C0, .55f + .25f * sin(t * 1.4f))
        val per = 4.2f; val ph = OA.wrap(t, per) / 1.5f
        if (ph < 1f) { val sx = px(560f) + (px(816f) - px(560f)) * ph
            g.save(); g.clipPath(dome)
            g.gradRRect(sx - 16f, py(200f), 32f, py(360f) - py(200f), 0f, sx - 16f, py(260f), sx + 16f, py(230f),
                intArrayOf(0x00FFFFFF, if (dk) 0x88FFF6D8.toInt() else 0x99FFFFFF.toInt(), 0x00FFFFFF))
            g.restore() }
        for (i in 0 until 5) { val tw = sin(t * 2.1f + i * 2.3f); if (tw < .55f) continue
            val a = (tw - .55f) / .45f; val x = px(610f + OA.hash(i + 70) * 156f); val y = py(240f + OA.hash(i + 80) * 100f)
            sparkle(g, x, y, 2.2f + 2.4f * a, C.a(white, a)) }
        // 3) minaret balconies and finials pulse
        for (u in floatArrayOf(467f, 908f)) { val k = .5f + .5f * sin(t * 2f + u)
            OA.glow(g, px(u), py(250f), 13f, 0xAAFFE28A.toInt(), .45f + .4f * k)
            halo(g, px(u), py(125f), 5f, 0xFFFFF0C0.toInt(), .5f + .5f * k) }
        halo(g, dcx, py(178f), 5f, 0xFFFFF0C0.toInt(), .6f + .4f * sin(t * 2.6f))
        // 4) festive bulb strings: top corners → minaret balconies (chasing twinkle)
        bulbs(g, t, 0f, py(300f), px(452f), py(240f), 0)
        bulbs(g, t, W, py(300f), px(924f), py(240f), 1)
        // 5) fireworks on both sides of the shrine
        for (b in 0 until (if (pk < .5f) 2 else 4)) firework(g, t, b)
        // 6) lanterns
        lantern(g, t, 20f, 26f, 0); lantern(g, t, 48f, 10f, 1); lantern(g, t, W - 48f, 10f, 2); lantern(g, t, W - 20f, 26f, 3)
        // 7) confetti falling and light motes rising
        for (i in 0 until n(22)) { val sp = .05f + OA.hash(i + 300) * .05f; val p = OA.wrap(OA.hash(i + 301) + t * sp, 1f)
            val x = OA.hash(i + 302) * W + sin(t * 1.3f + i) * 8f; val y = -6f + p * (H + 12f)
            val c = when (i % 3) { 0 -> 0xFFFFD24A.toInt(); 1 -> 0xFF2FBF71.toInt(); else -> if (dk) 0xFFFFFFFF.toInt() else 0xFFE8505B.toInt() }
            g.save(); g.translate(x, y); g.rotate(t * (90f + i * 13f) + i * 40f); g.scale(1f, .35f + .65f * abs(sin(t * 3f + i)))
            g.rect(-1.6f, -2.4f, 3.2f, 4.8f, C.a(c, .9f * sin(p * 3.14f).coerceAtLeast(0f) + .1f)); g.restore() }
        for (i in 0 until n(12)) { val p = OA.wrap(OA.hash(i + 500) + t * .07f, 1f); val x = OA.hash(i + 501) * W + sin(t + i) * 6f
            val y = H - p * (H * .55f); halo(g, x, y, 4f, 0xFFFFE9A8.toInt(), sin(p * 3.14f) * .8f) }
        // 8) title
        title(g, t)
    }

    /** v13.1.5 perf (occbench ≤ 8 ms): a soft point light from two translucent discs — no gradient shader. */
    private fun halo(g: G2, x: Float, y: Float, r: Float, c: Int, a: Float) { if (a <= .01f) return
        g.circle(x, y, r, C.a(c, .16f * a)); g.circle(x, y, r * .55f, C.a(c, .38f * a)); g.circle(x, y, r * .25f, C.a(c, .8f * a)) }

    private fun sparkle(g: G2, x: Float, y: Float, r: Float, c: Int) {
        g.line(x - r, y, x + r, y, .7f, c); g.line(x, y - r, x, y + r, .7f, c)
        g.line(x - r * .45f, y - r * .45f, x + r * .45f, y + r * .45f, .5f, C.a(c, .6f)); g.line(x - r * .45f, y + r * .45f, x + r * .45f, y - r * .45f, .5f, C.a(c, .6f))
        g.circle(x, y, r * .22f, c)
    }

    private val bulbCols = intArrayOf(0xFFFFD24A.toInt(), 0xFF39D98A.toInt(), 0xFFFFF4D6.toInt(), 0xFFFF8FA3.toInt())
    private fun bulbs(g: G2, t: Float, x0: Float, y0s: Float, x1: Float, y1: Float, side: Int) {
        val n = 14; val sag = 22f; val wire = if (dk) 0x66FFE7B0 else 0x88705A30.toInt()
        var lx = x0; var ly = y0s
        for (i in 1..n) { val u = i / n.toFloat(); val x = x0 + (x1 - x0) * u; val y = y0s + (y1 - y0s) * u + sag * 4f * u * (1f - u)
            g.line(lx, ly, x, y, .5f, wire); lx = x; ly = y }
        for (i in 1 until n) { val u = i / n.toFloat(); val x = x0 + (x1 - x0) * u; val y = y0s + (y1 - y0s) * u + sag * 4f * u * (1f - u) + 2.2f
            val chase = .5f + .5f * sin(t * 4f - i * .9f + side * 2f); val c = bulbCols[(i + side) % 4]
            if (dk && pk > .5f) halo(g, x, y, 5f, c, .25f + .55f * chase)   // v13.1.5 perf: two flat discs instead of a radial gradient per bulb
            g.circle(x, y, 1.5f, C.mix(C.a(c, 1f), 0xFFFFFFFF.toInt(), .35f * chase)) }
    }

    private val fwCx = floatArrayOf(.16f, .84f, .08f, .93f); private val fwCy = floatArrayOf(.32f, .26f, .62f, .55f)
    private val fwCol = intArrayOf(0xFFFFD24A.toInt(), 0xFF3DDC84.toInt(), 0xFFFFF1C8.toInt(), 0xFFFF9EB5.toInt())
    private fun firework(g: G2, t: Float, b: Int) {
        val per = 3.4f + b * .55f; val lt = OA.wrap(t + b * 1.37f, per); val cycle = floor((t + b * 1.37f) / per).toInt()
        val cx = W * (fwCx[b] + (OA.hash(cycle * 7 + b) - .5f) * .06f); val top = y0 + 90f
        val cy = 14f + (top - 14f) * (fwCy[b] + (OA.hash(cycle * 5 + b + 9) - .5f) * .12f)
        val c = fwCol[(b + cycle) % 4]; val launch = .55f
        if (lt < launch) { val p = lt / launch; val y = H - (H - cy) * (1f - (1f - p) * (1f - p))
            g.line(cx, y, cx, y + 8f, 1.1f, C.a(c, .8f)); g.circle(cx, y, 1.3f, C.a(0xFFFFFFFF.toInt(), .9f)); return }
        val p = ((lt - launch) / 1.8f); if (p >= 1f) return
        val e = 1f - (1f - p) * (1f - p) * (1f - p); val r = (if (b < 2) 40f else 28f) * e; val fall = 10f * p * p; val a = (1f - p).coerceIn(0f, 1f)
        if (p < .3f) OA.glow(g, cx, cy, 34f * (1f - p), C.a(c, if (dk) 1f else .7f), (1f - p / .3f))
        val m = if (pk < .5f) 12 else 20
        for (i in 0 until m) { val ang = i * 6.2832f / m + cycle; val dx = cos(ang) * r; val dy = sin(ang) * r + fall
            g.line(cx + dx * .7f, cy + dy * .7f - fall * .2f, cx + dx, cy + dy, 1.3f, C.a(if (dk) c else C.mix(c, 0xFF000000.toInt(), .25f), a * .85f))
            g.circle(cx + dx, cy + dy, 1.6f, C.a(if (i % 2 == 0 || !dk) c else 0xFFFFFFFF.toInt(), a)) }
    }

    private val cap = Path2().moveTo(-4.5f, 2.5f).lineTo(0f, -1.5f).lineTo(4.5f, 2.5f).close()
    private val gl = Path2().moveTo(-4.5f, 2.5f).lineTo(4.5f, 2.5f).lineTo(6f, 9f).lineTo(4f, 15f).lineTo(-4f, 15f).lineTo(-6f, 9f).close()
    private fun lantern(g: G2, t: Float, x: Float, len: Float, i: Int) {
        val sw = sin(t * (1.1f + i * .13f) + i * 1.9f) * 7f
        val body = if (dk) 0xFF8A6A1E.toInt() else 0xFF7A5A18.toInt(); val glass = if (i % 2 == 0) 0xFF34C77B.toInt() else 0xFFFFC94A.toInt()
        g.save(); g.translate(x, -2f); g.rotate(sw)
        g.line(0f, 0f, 0f, len, .7f, if (dk) 0xAAE8D29A.toInt() else 0xAA6A5420.toInt())
        g.translate(0f, len)
        val fl = .75f + .25f * sin(t * 9f + i * 2f) * sin(t * 5.3f + i)
        OA.glow(g, 0f, 9f, 17f, C.a(glass, .85f), (if (dk) .7f else .4f) * fl)
        g.fillPath(cap, body)
        g.fillPath(gl, C.a(glass, .9f)); g.strokePath(gl, .6f, body)
        g.line(0f, 2.5f, 0f, 15f, .5f, C.a(body, .8f))
        g.circle(0f, 9.5f, 2.2f * fl, 0xEEFFF6D0.toInt())
        g.rect(-3.5f, 15f, 7f, 1.6f, body); g.line(0f, 16.6f, 0f, 20f, .8f, body); g.circle(0f, 20.5f, 1f, body)
        g.restore()
    }

    private fun title(g: G2, t: Float) {
        val avail = (y0 + 28f).coerceAtLeast(52f)
        val ty = avail * .36f; val sy = avail * .74f
        val tc = if (dk) 0xFFFFE6A0.toInt() else 0xFF0B4A32.toInt(); val glow = if (dk) 0xCCB8860B.toInt() else 0xEEFFFFFF.toInt()
        val pulse = .85f + .15f * sin(t * 1.6f)
        g.glowText("ولادت امیرالمؤمنین علی (ع)", W / 2, ty, 17f, tc, C.a(glow, pulse), 6f, 0, 2)
        val s2 = "روز پدر مبارک"; val sw = g.textWidth(s2, 12f, 1) + 22f
        g.rrect(W / 2 - sw / 2, sy - 10f, sw, 20f, 10f, if (dk) 0x8C0B3D2A.toInt() else 0xCCFFFFFF.toInt())
        g.strokeRRect(W / 2 - sw / 2, sy - 10f, sw, 20f, 10f, .6f, if (dk) 0x99FFD979.toInt() else 0x990B4A32.toInt())
        g.text(s2, W / 2, sy, 12f, if (dk) 0xFFFFF1C8.toInt() else 0xFF0B4A32.toInt(), 0, 1)
    }
}

/** MAWLID days dispatch to their own scene by variant (1 = 13 Rajab → Najaf); the rest keep the shared mawlid scene for now. */
class MawlidHub : OccScene {
    private val najaf by lazy { NajafScene() }
    private val base by lazy { MawlidScene() }
    fun pick(c: DayCtx): OccScene = if (c.variant == 1) najaf else base
    override fun draw(g: G2, w: Float, h: Float, t: Float, c: DayCtx) = pick(c).draw(g, w, h, t, c)
}
