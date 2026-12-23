package ir.nojum.calendar.gfx.ui

import kotlin.math.cos
import kotlin.math.sin

/** Shapes for the big date number (Appearance → date badge). 7 = no frame (classic). */
object DateBadge {
    fun draw(g: G2, cx: Float, cy: Float, r: Float, shape: Int, col: Int, text: String?, textSize: Float = r * .95f) {
        var onFill = false
        when (shape) {
            0 -> { g.radial(cx, cy, r * 1.5f, intArrayOf(C.a(col, .45f), C.a(col, 0f))); g.circle(cx, cy, r, col); onFill = true }
            1 -> { g.strokeCircle(cx, cy, r, r * .1f, col); g.radial(cx, cy, r * 1.4f, intArrayOf(C.a(col, .25f), C.a(col, 0f))) }
            2 -> { g.rrect(cx - r, cy - r, 2 * r, 2 * r, r * .08f, col); onFill = true }
            3 -> { g.shadowRRect(cx - r, cy - r, 2 * r, 2 * r, r * .45f, r * .4f, C.a(col, .5f)); g.rrect(cx - r, cy - r, 2 * r, 2 * r, r * .45f, col); onFill = true }
            4 -> { val p = Path2(); for (i in 0 until 6) { val a = Math.toRadians(60.0 * i - 90); val x = cx + r * 1.08f * cos(a).toFloat(); val y = cy + r * 1.08f * sin(a).toFloat(); if (i == 0) p.moveTo(x, y) else p.lineTo(x, y) }; p.close(); g.fillPath(p, col); onFill = true }
            5 -> { val p = Path2(); for (i in 0 until 16) { val a = Math.toRadians(22.5 * i - 90); val rr = if (i % 2 == 0) r * 1.2f else r * .86f; val x = cx + rr * cos(a).toFloat(); val y = cy + rr * sin(a).toFloat(); if (i == 0) p.moveTo(x, y) else p.lineTo(x, y) }; p.close()
                   g.radial(cx, cy, r * 1.6f, intArrayOf(C.a(col, .35f), C.a(col, 0f))); g.fillPath(p, col); onFill = true }
            6 -> { val p = Path2().moveTo(cx, cy - r * 1.25f).cubicTo(cx + r * 1.1f, cy - r * .2f, cx + r, cy + r, cx, cy + r).cubicTo(cx - r, cy + r, cx - r * 1.1f, cy - r * .2f, cx, cy - r * 1.25f).close(); g.fillPath(p, col); onFill = true }
            else -> {}
        }
        if (text != null) { if (onFill) g.text(text, cx, cy + r * .04f, textSize, 0xFF0B0820.toInt(), 0, 2) else g.glowText(text, cx, cy, textSize, col, C.a(col, .7f), 14f, 0, 2) }
    }
}

/** Status-bar / AOD day-number icon styles (v3). Shapes are pure paths so the Android side can cut the digits out of filled ones. */
object StatusIcon {
    val NAMES = listOf("دایره توخالی", "دایره توپر", "مربع توخالی", "مربع توپر", "مربع گرد توخالی", "مربع گرد توپر",
        "شش‌ضلعی توخالی", "شش‌ضلعی توپر", "لوزی توپر", "شمسه‌ی هشت‌پر", "فقط عدد درشت", "عدد با خط زیر", "برگ تقویم", "روز و ماه")
    fun filled(shape: Int) = shape in setOf(1, 3, 5, 7, 8, 9)
    /** v13.1.6 settings gate: the status-bar day icon the «سبک نماد» / «شکل‌های پویا» / «منبع نماد» rows ask for. null = packaged digits
     *  (styles 0–2, vector source: the One UI-safe default); -1 = the app symbol only (style 7); else a [path] shape drawn as a bitmap
     *  (3 ring, 4 filled circle, 5 filled rounded square, 6 the chosen dynamic shape, or «رسم پویا» with plain digits). Styles 3–7 and
     *  the dynamic shapes used to fall back to bold digits, so those choices did nothing. */
    fun shapeFor(kv: KV): Int? = when (kv.int("notif.iconStyle", 1)) {
        3 -> 0; 4 -> 1; 5 -> 5; 6 -> kv.int("notif.iconShape", 10).coerceIn(0, NAMES.size - 1); 7 -> -1
        else -> if (kv.int("notif.iconSrc", 0) == 1) 10 else null }
    fun outline(shape: Int) = shape in setOf(0, 2, 4, 6, 12)
    /** Shape outline in an s×s box (null = no frame). */
    fun path(shape: Int, s: Float): Path2? {
        val c = s / 2; val r = s * .46f
        fun poly(n: Int, rot: Double, rad: Float, inner: Float = 0f): Path2 { val p = Path2(); val m = if (inner > 0) n * 2 else n
            for (i in 0 until m) { val a = Math.toRadians(rot + 360.0 * i / m); val rr = if (inner > 0 && i % 2 == 1) inner else rad
                val x = c + rr * cos(a).toFloat(); val y = c + rr * sin(a).toFloat(); if (i == 0) p.moveTo(x, y) else p.lineTo(x, y) }; return p.close() }
        fun rr(rad: Float, inset: Float): Path2 { val a = inset; val b = s - inset; val k = rad * .55f
            return Path2().moveTo(a + rad, a).lineTo(b - rad, a).cubicTo(b - rad + k, a, b, a + rad - k, b, a + rad).lineTo(b, b - rad)
                .cubicTo(b, b - rad + k, b - rad + k, b, b - rad, b).lineTo(a + rad, b).cubicTo(a + rad - k, b, a, b - rad + k, a, b - rad)
                .lineTo(a, a + rad).cubicTo(a, a + rad - k, a + rad - k, a, a + rad, a).close() }
        return when (shape) {
            0, 1 -> poly(48, 0.0, r)
            2, 3 -> rr(.001f, s * .06f)
            4, 5 -> rr(s * .22f, s * .05f)
            6, 7 -> poly(6, -90.0, r * 1.06f)
            8 -> poly(4, -90.0, r * 1.08f)
            9 -> poly(8, -90.0, r * 1.1f, r * .84f)
            12 -> rr(s * .12f, s * .07f)
            else -> null
        }
    }
    /** Preview / fallback renderer (filled shapes draw the digits in [bg]). */
    fun draw(g: G2, x: Float, y: Float, s: Float, shape: Int, text: String, col: Int, bg: Int, sub: String = "") {
        g.save(); g.translate(x, y)
        val p = path(shape, s)
        if (p != null) { if (filled(shape)) g.fillPath(p, col) else g.strokePath(p, s * .07f, col) }
        if (shape == 12) g.rect(s * .07f, s * .07f, s * .86f, s * .2f, col)
        val tc = if (filled(shape)) bg else col
        when (shape) {
            10 -> g.text(text, s / 2, s * .54f, if (text.length > 1) s * .78f else s * .95f, tc, 0, 2)
            11 -> { g.text(text, s / 2, s * .44f, s * .6f, tc, 0, 2); g.rect(s * .2f, s * .82f, s * .6f, s * .08f, col) }
            12 -> g.text(text, s / 2, s * .62f, s * .46f, tc, 0, 2)
            13 -> { g.text(text, s / 2, s * .34f, s * .5f, tc, 0, 2); g.rect(s * .18f, s * .6f, s * .64f, s * .05f, col); g.text(sub, s / 2, s * .8f, s * .3f, tc, 0, 2) }
            else -> g.text(text, s / 2, s * .53f, if (text.length > 1) s * .5f else s * .62f, tc, 0, 2)
        }
        g.restore()
    }
}
