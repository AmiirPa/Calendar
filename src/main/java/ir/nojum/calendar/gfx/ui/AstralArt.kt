package ir.nojum.calendar.gfx.ui

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * v12.0.6 NEXT_BATCH item 10: «نجومی کلاسیک» (ui.style 1) artwork, drawn procedurally on the canvas (no bitmaps, no third-party
 * SVG, so no licence question):
 *  - night: fine star-dust grain over the nebula + a large gold astrolabe / zodiac ring watermark (mater scale, zodiac sectors,
 *    tympan arcs, rete star pointers) at low alpha, cached once per size/palette
 *  - light: parchment (warm paper gradient, deterministic fibres and foxing specks, sepia vignette) + the same ring in sepia
 *  - cards: ornamental double gold border with corner rosettes and a top cartouche tick (inside the 6 px edge band — never
 *    under content, which starts at the card padding)
 * Everything is static (cached layers): no extra per-frame work.
 */
object AstralArt {
    const val GOLD = 0xFFC9A646.toInt(); const val GOLD_L = 0xFFE9D48F.toInt(); const val SEPIA = 0xFF8A6A1E.toInt()
    val SIGNS = listOf("حمل", "ثور", "جوزا", "سرطان", "اسد", "سنبله", "میزان", "عقرب", "قوس", "جدی", "دلو", "حوت")

    private fun raw(g: G2, block: () -> Unit) { val la = g as? LightAdapt; if (la != null) la.raw(block) else block() }

    /** Night texture + astrolabe watermark (dark astral). Call after the nebula. */
    fun night(g: G2, w: Float, h: Float) {
        g.cached("astral-night-${w.toInt()}x${h.toInt()}-${Theme.paletteKey}", 0f, 0f, w, h) { c -> nightInto(c, w, h) }
    }
    fun nightInto(c: G2, w: Float, h: Float) {
        run {
            val r = java.util.Random(1405)
            for (i in 0 until (w * h / 260f).toInt().coerceAtMost(6000)) c.circle(r.nextFloat() * w, r.nextFloat() * h, .35f + r.nextFloat() * .3f, C.a(-1, .04f + r.nextFloat() * .07f))
            ring(c, w * .86f, h * .17f, w * .62f, GOLD, .05f, false)   // v12.0.12 item 37c: very faint
            ring(c, w * .08f, h * .86f, w * .42f, GOLD, .03f, false)
            c.gradRRect(0f, 0f, w, 3f, 0f, 0f, 0f, w, 0f, intArrayOf(C.a(GOLD, 0f), C.a(GOLD, .18f), C.a(GOLD, 0f)))
        }
    }
    /** Parchment backdrop (light astral). */
    fun parchment(g: G2, w: Float, h: Float) {
        raw(g) {
            g.cached("astral-parch-${w.toInt()}x${h.toInt()}", 0f, 0f, w, h) { c ->
                c.gradRRect(0f, 0f, w, h, 0f, 0f, 0f, w * .3f, h, intArrayOf(0xFFF8F1DE.toInt(), 0xFFF2E6C6.toInt(), 0xFFEEDFBC.toInt()))
                val r = java.util.Random(77)
                for (i in 0 until 90) { val x = r.nextFloat() * w; val y = r.nextFloat() * h; val l = 20f + r.nextFloat() * 70f; val a = r.nextFloat() * 6.28f
                    c.line(x, y, x + l * cos(a), y + l * sin(a) * .25f, .6f, C.a(SEPIA, .05f + r.nextFloat() * .05f)) }
                for (i in 0 until 26) c.radial(r.nextFloat() * w, r.nextFloat() * h, 6f + r.nextFloat() * 26f, intArrayOf(C.a(0xFFB0894A.toInt(), .07f), C.a(0xFFB0894A.toInt(), 0f)))
                c.radial(w / 2, h / 2, maxOf(w, h) * .85f, intArrayOf(0x00000000, 0x00000000, C.a(0xFF8A6A1E.toInt(), .20f)), floatArrayOf(0f, .62f, 1f))
                ring(c, w * .86f, h * .17f, w * .62f, SEPIA, .05f, true)   // v12.0.12 item 37c
                ring(c, w * .08f, h * .86f, w * .42f, SEPIA, .03f, true)
            }
        }
    }

    /** Astrolabe ring: mater limb with 5° ticks, 12 zodiac sectors with names, tympan almucantar arcs, rete pointers. */
    fun ring(g: G2, cx: Float, cy: Float, R: Float, col: Int, a: Float, light: Boolean, names: Boolean = false) {
        val c = C.a(col, a); val c2 = C.a(col, a * .6f)
        g.strokeCircle(cx, cy, R, R * .018f, c); g.strokeCircle(cx, cy, R * .955f, 1f, c2)
        for (i in 0 until 72) { val t = i * 5.0 * PI / 180; val o = R * .955f; val inn = if (i % 6 == 0) R * .88f else R * .915f
            g.line(cx + (o * sin(t)).toFloat(), cy - (o * cos(t)).toFloat(), cx + (inn * sin(t)).toFloat(), cy - (inn * cos(t)).toFloat(), if (i % 6 == 0) 1.4f else .7f, c) }
        g.strokeCircle(cx, cy, R * .86f, 1f, c2); g.strokeCircle(cx, cy, R * .72f, 1f, c2)
        for (i in 0 until 12) { val t0 = i * 30.0 * PI / 180
            g.line(cx + (R * .86f * sin(t0)).toFloat(), cy - (R * .86f * cos(t0)).toFloat(), cx + (R * .72f * sin(t0)).toFloat(), cy - (R * .72f * cos(t0)).toFloat(), .8f, c2)
            val mid = (i * 30 + 15).toFloat(); val rr = R * .79f
            if (names) { g.save(); g.translate(cx + (rr * sin(Math.toRadians(mid.toDouble()))).toFloat(), cy - (rr * cos(Math.toRadians(mid.toDouble()))).toFloat()); g.rotate(mid + (if (i in 3..8) 180f else 0f))
            g.text(SIGNS[i], 0f, 0f, R * .055f, c, 0, 1); g.restore() }
            else { val t1 = Math.toRadians(mid.toDouble()); g.circle(cx + (rr * sin(t1)).toFloat(), cy - (rr * cos(t1)).toFloat(), R * .012f, c) } }
        for (k in 1..5) g.strokeArc(cx, cy + R * .1f * k, R * (.66f - k * .085f), 190f, 160f, .7f, c2, false)
        g.line(cx - R * .72f, cy, cx + R * .72f, cy, .7f, c2); g.line(cx, cy - R * .72f, cx, cy + R * .72f, .7f, c2)
        // rete: an ecliptic circle off-centre + star pointers
        g.strokeCircle(cx, cy - R * .16f, R * .5f, 1.1f, c)
        val ptr = listOf(40f to .62f, 110f to .55f, 200f to .66f, 290f to .5f, 330f to .6f)
        for ((deg, rr) in ptr) { val t = Math.toRadians(deg.toDouble()); val x = cx + (R * rr * sin(t)).toFloat(); val y = cy - (R * rr * cos(t)).toFloat()
            val p = Path2().moveTo(x, y).lineTo(x - R * .025f * cos(t).toFloat() - R * .05f * sin(t).toFloat(), y - R * .025f * sin(t).toFloat() + R * .05f * cos(t).toFloat())
                .lineTo(x + R * .025f * cos(t).toFloat() - R * .05f * sin(t).toFloat(), y + R * .025f * sin(t).toFloat() + R * .05f * cos(t).toFloat()).close()
            g.fillPath(p, c) }
        g.circle(cx, cy, R * .02f, c)
    }

    /** Light astral card: parchment fill (more opaque than the backdrop so text keeps its contrast). */
    fun lightCard(g: G2, x: Float, y: Float, w: Float, h: Float, r: Float) {
        raw(g) { g.shadowRRect(x, y, w, h, r, 14f, 0x22573F10, 3f); g.rrect(x, y, w, h, r, 0xF2FBF6E8.toInt())
            g.gradRRect(x, y, w, h, r, x, y, x, y + h, intArrayOf(0x14FFFFFF, 0x00FFFFFF, 0x0C8A6A1E)) }
    }
    /** Ornamental border: outer gold hairline, inner double line 4 px inside, corner rosettes, top-centre cartouche tick. */
    @JvmStatic var legacyOrnament = false
    fun ornament(g: G2, x: Float, y: Float, w: Float, h: Float, r: Float) {
        if (w < 60f || h < 36f) return
        val light = Theme.isLight; val col = if (light) SEPIA else GOLD
        // v12.0.12 item 41.5: corner stars, the top diamond and the inner double border were clutter — one faint hairline only
        if (!legacyOrnament) { raw(g) { g.strokeRRect(x + .5f, y + .5f, w - 1f, h - 1f, r, .8f, C.a(col, if (light) .30f else .24f)) }; return }
        raw(g) {
            g.strokeRRect(x + .5f, y + .5f, w - 1f, h - 1f, r, 1.1f, C.a(col, if (light) .55f else .50f))
            val ins = 4f; val ri = (r - ins).coerceAtLeast(2f)
            g.strokeRRect(x + ins, y + ins, w - 2 * ins, h - 2 * ins, ri, .7f, C.a(col, if (light) .32f else .26f))
            val k = min(r, 14f).coerceAtLeast(8f) * .45f
            for ((cx, cy) in listOf(x + ins + k * .8f to y + ins + k * .8f, x + w - ins - k * .8f to y + ins + k * .8f, x + ins + k * .8f to y + h - ins - k * .8f, x + w - ins - k * .8f to y + h - ins - k * .8f)) {
                if (h < 70f && cy > y + h / 2) continue
                val p = Path2(); for (i in 0 until 8) { val rr = if (i % 2 == 0) k * .55f else k * .2f; val t = i * PI / 4; val px = cx + (rr * sin(t)).toFloat(); val py = cy - (rr * cos(t)).toFloat(); if (i == 0) p.moveTo(px, py) else p.lineTo(px, py) }
                g.fillPath(p.close(), C.a(col, if (light) .55f else .6f)) }
            val tw = min(w * .18f, 48f)
            g.line(x + w / 2 - tw, y + 1.2f, x + w / 2 + tw, y + 1.2f, 1.6f, C.a(if (light) col else GOLD_L, .65f))
            val d = Path2().moveTo(x + w / 2, y - 2.2f).lineTo(x + w / 2 + 3.2f, y + 1.2f).lineTo(x + w / 2, y + 4.6f).lineTo(x + w / 2 - 3.2f, y + 1.2f).close()
            g.fillPath(d, C.a(if (light) col else GOLD_L, .8f))
        }
    }
}
