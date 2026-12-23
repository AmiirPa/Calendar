package ir.nojum.calendar.gfx.ui.occasion

import ir.nojum.calendar.gfx.ui.*
import kotlin.math.*

/**
 * v12.0.12 item #64/#66 — shared vector toolkit for the occasion / daily scenes.
 *
 * Rules (item #59 frame budget):
 *  - every Path2 here is built ONCE in unit coordinates and placed with translate/rotate/scale, so the backends' native path
 *    cache (Path2.native) is reused every frame;
 *  - gradient colour ramps are constant per call site (backend shader caches stay bounded); animated brightness goes through
 *    alphaLayer, never through a new colour ramp;
 *  - motion is analytic (closed-form functions of time t) → no per-frame state, no allocation, frame-rate independent and
 *    bit-identical in the JVM harness.
 */
internal object OA {
    const val K = .5523f  // cubic circle constant

    // ---------- deterministic hash / noise ----------
    fun hash(i: Int): Float { var x = i * 374761393 + 668265263; x = (x xor (x ushr 13)) * 1274126177; x = x xor (x ushr 16); return (x and 0xFFFFFF) / 16777215f }
    fun h2(a: Int, b: Int) = hash(a * 7919 + b * 104729 + 17)
    /** smooth 1-D noise in −1..1 built from incommensurate sines (cheap, no tables). */
    fun n1(t: Float, s: Float) = sin(t + s) * .5f + sin(t * 2.13f + s * 1.7f) * .3f + sin(t * 4.71f + s * .37f) * .2f
    fun fract(v: Float) = v - floor(v)
    fun wrap(v: Float, m: Float): Float { val r = v % m; return if (r < 0) r + m else r }
    fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
    fun sm(e0: Float, e1: Float, x: Float): Float { val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return t * t * (3 - 2 * t) }

    // ---------- unit shapes ----------
    /** petal, centred, length 2 (−1..1). */
    val petal: Path2 = Path2().moveTo(0f, -1f).cubicTo(.75f, -.75f, .7f, .55f, 0f, 1f).cubicTo(-.7f, .55f, -.75f, -.75f, 0f, -1f).close()
    /** five-lobed blossom petal (notched tip, cherry / almond), base at origin, tip at y = −1. */
    val bPetal: Path2 = Path2().moveTo(0f, 0f).cubicTo(.55f, -.15f, .62f, -.82f, .2f, -1f).quadTo(.07f, -.9f, 0f, -.84f).quadTo(-.07f, -.9f, -.2f, -1f).cubicTo(-.62f, -.82f, -.55f, -.15f, 0f, 0f).close()
    /** ovate leaf, centred, length 2. */
    val leaf: Path2 = Path2().moveTo(0f, -1f).cubicTo(.45f, -.75f, .6f, -.15f, .46f, .3f).cubicTo(.34f, .7f, .12f, .9f, 0f, 1f)
        .cubicTo(-.14f, .88f, -.4f, .66f, -.5f, .26f).cubicTo(-.6f, -.2f, -.42f, -.8f, 0f, -1f).close()
    /** grass blade, base centred at origin, tip at (0,−1), base width .1. */
    val blade: Path2 = Path2().moveTo(-.05f, 0f).cubicTo(-.045f, -.45f, -.02f, -.8f, 0f, -1f).cubicTo(.02f, -.8f, .045f, -.45f, .05f, 0f).close()
    /** flame teardrop, base (bottom, rounded) at y=0, tip at y=−1, max half-width ≈ .32. */
    val flame: Path2 = Path2().moveTo(0f, -1f).cubicTo(.08f, -.72f, .36f, -.48f, .32f, -.2f).cubicTo(.29f, -.02f, .15f, .06f, 0f, .06f)
        .cubicTo(-.15f, .06f, -.29f, -.02f, -.32f, -.2f).cubicTo(-.36f, -.48f, -.08f, -.72f, 0f, -1f).close()
    /** raindrop / blood drop, tip at y=−1, round bottom radius .45 centred at y=0. */
    val drop: Path2 = Path2().moveTo(0f, -1f).cubicTo(.12f, -.7f, .45f, -.35f, .45f, 0f).cubicTo(.45f, .25f, .25f, .45f, 0f, .45f)
        .cubicTo(-.25f, .45f, -.45f, .25f, -.45f, 0f).cubicTo(-.45f, -.35f, -.12f, -.7f, 0f, -1f).close()
    /** tulip cup (3 visible petals), base at origin, top at y=−1, width ≈ .8. */
    val tulipBack: Path2 = Path2().moveTo(-.36f, -.25f).cubicTo(-.42f, -.7f, -.3f, -.95f, -.18f, -1.02f).lineTo(0f, -.82f).lineTo(.18f, -1.02f)
        .cubicTo(.3f, -.95f, .42f, -.7f, .36f, -.25f).cubicTo(.3f, -.02f, .14f, .04f, 0f, .04f).cubicTo(-.14f, .04f, -.3f, -.02f, -.36f, -.25f).close()
    val tulipFront: Path2 = Path2().moveTo(0f, .04f).cubicTo(-.3f, 0f, -.34f, -.5f, -.06f, -.98f).cubicTo(.0f, -.9f, .06f, -.9f, .1f, -.97f)
        .cubicTo(.33f, -.5f, .26f, 0f, 0f, .04f).close()
    /** crescent (waxing, horns to the left), outer radius 1. */
    val crescent: Path2 = Path2().moveTo(0f, -1f).cubicTo(K * 1.06f + .02f, -1f, 1f, -K, 1f, 0f).cubicTo(1f, K, K, 1f, 0f, 1f)
        .cubicTo(.52f, .78f, .72f, .42f, .72f, 0f).cubicTo(.72f, -.42f, .52f, -.78f, 0f, -1f).close()
    /** five-pointed star, radius 1. */
    val star5: Path2 = Path2().also { p -> for (i in 0 until 10) { val a = -PI / 2 + i * PI / 5; val r = if (i % 2 == 0) 1f else .42f
        val x = (cos(a) * r).toFloat(); val y = (sin(a) * r).toFloat(); if (i == 0) p.moveTo(x, y) else p.lineTo(x, y) }; p.close() }
    /** eight-pointed Islamic star (khatam), radius 1. */
    val star8: Path2 = Path2().also { p -> for (i in 0 until 16) { val a = -PI / 2 + i * PI / 8; val r = if (i % 2 == 0) 1f else .62f
        val x = (cos(a) * r).toFloat(); val y = (sin(a) * r).toFloat(); if (i == 0) p.moveTo(x, y) else p.lineTo(x, y) }; p.close() }
    /** Persian pointed (four-centred) arch window, width 2 (−1..1), springing at y=0, apex at y=−1.25, down to y = +1. */
    val arch: Path2 = Path2().moveTo(-1f, 1f).lineTo(-1f, 0f).cubicTo(-1f, -.62f, -.45f, -.95f, 0f, -1.25f).cubicTo(.45f, -.95f, 1f, -.62f, 1f, 0f).lineTo(1f, 1f).close()
    /** goldfish body (head to the right), length 2 (−1..1). */
    val fishBody: Path2 = Path2().moveTo(1f, 0f).cubicTo(.95f, -.42f, .3f, -.58f, -.25f, -.38f).cubicTo(-.55f, -.27f, -.72f, -.12f, -.8f, 0f)
        .cubicTo(-.72f, .12f, -.55f, .27f, -.25f, .38f).cubicTo(.3f, .58f, .95f, .42f, 1f, 0f).close()
    /** fish tail fin, attached at origin, pointing −x, length 1. */
    val fishTail: Path2 = Path2().moveTo(0f, 0f).cubicTo(-.3f, -.25f, -.75f, -.75f, -1f, -.62f).cubicTo(-.82f, -.3f, -.78f, -.05f, -.9f, .1f)
        .cubicTo(-.75f, .2f, -.85f, .55f, -1f, .7f).cubicTo(-.72f, .78f, -.3f, .28f, 0f, 0f).close()
    /** dome + drum silhouette (onion-ish Persian dome), base width 2 at y=0, apex y=−2.1 (finial excluded). */
    val dome: Path2 = Path2().moveTo(-1f, 0f).lineTo(-1f, -.55f).cubicTo(-1.12f, -1.15f, -.62f, -1.62f, -.12f, -1.95f).lineTo(0f, -2.1f).lineTo(.12f, -1.95f)
        .cubicTo(.62f, -1.62f, 1.12f, -1.15f, 1f, -.55f).lineTo(1f, 0f).close()
    /** fanous lantern body outline (hexagonal Ramadan lantern), top at y=0, bottom y=2, width 1.2. */
    val fanous: Path2 = Path2().moveTo(-.25f, 0f).lineTo(.25f, 0f).lineTo(.42f, .35f).lineTo(.6f, .5f).lineTo(.6f, 1.45f).lineTo(.35f, 1.75f).lineTo(.18f, 2f)
        .lineTo(-.18f, 2f).lineTo(-.35f, 1.75f).lineTo(-.6f, 1.45f).lineTo(-.6f, .5f).lineTo(-.42f, .35f).close()
    /** egg, centred, height 2 (pointier top). */
    val egg: Path2 = Path2().moveTo(0f, -1f).cubicTo(.45f, -1f, .76f, -.2f, .76f, .25f).cubicTo(.76f, .72f, .42f, 1f, 0f, 1f)
        .cubicTo(-.42f, 1f, -.76f, .72f, -.76f, .25f).cubicTo(-.76f, -.2f, -.45f, -1f, 0f, -1f).close()
    /** apple, centred radius ≈1, with top dimple. */
    val apple: Path2 = Path2().moveTo(0f, -.72f).cubicTo(.35f, -1.05f, 1.02f, -.95f, 1f, -.15f).cubicTo(.98f, .55f, .55f, 1f, .2f, .95f)
        .cubicTo(.08f, .93f, -.08f, .93f, -.2f, .95f).cubicTo(-.55f, 1f, -.98f, .55f, -1f, -.15f).cubicTo(-1.02f, -.95f, -.35f, -1.05f, 0f, -.72f).close()
    /** garlic bulb, centred, height 2. */
    val garlic: Path2 = Path2().moveTo(0f, -1.05f).cubicTo(.08f, -.7f, .3f, -.55f, .62f, -.3f).cubicTo(.95f, -.02f, .9f, .55f, .55f, .78f)
        .cubicTo(.3f, .92f, -.3f, .92f, -.55f, .78f).cubicTo(-.9f, .55f, -.95f, -.02f, -.62f, -.3f).cubicTo(-.3f, -.55f, -.08f, -.7f, 0f, -1.05f).close()
    /** pomegranate with crown, centred radius ≈1. */
    val pomegranate: Path2 = Path2().moveTo(-.22f, -.86f).lineTo(-.3f, -1.12f).lineTo(-.1f, -1f).lineTo(0f, -1.18f).lineTo(.1f, -1f).lineTo(.3f, -1.12f).lineTo(.22f, -.86f)
        .cubicTo(.75f, -.78f, 1.02f, -.35f, 1f, .1f).cubicTo(.98f, .65f, .55f, 1f, 0f, 1f).cubicTo(-.55f, 1f, -.98f, .65f, -1f, .1f).cubicTo(-1.02f, -.35f, -.75f, -.78f, -.22f, -.86f).close()
    /** cypress (sarv) flame-shaped tree, base centred, top at −1, width .36. */
    val cypress: Path2 = Path2().moveTo(0f, -1f).cubicTo(.1f, -.75f, .2f, -.4f, .18f, -.12f).cubicTo(.16f, 0f, .06f, .02f, 0f, .02f)
        .cubicTo(-.06f, .02f, -.16f, 0f, -.18f, -.12f).cubicTo(-.2f, -.4f, -.1f, -.75f, 0f, -1f).close()
    /** bird wing pair for distant flocks (M shape), span 2, drawn with wing angle by scaleY. */
    val wings: Path2 = Path2().moveTo(-1f, 0f).quadTo(-.5f, -.55f, 0f, 0f).quadTo(.5f, -.55f, 1f, 0f).quadTo(.5f, -.3f, 0f, .12f).quadTo(-.5f, -.3f, -1f, 0f).close()

    // ---------- reusable gradient ramps (constant arrays → backend shader cache hit) ----------
    private val glowCache = IntArray(64); private val glowArr = arrayOfNulls<IntArray>(64); private var glowN = 0
    /** colour → [col, col@0] ramp, memoised in a small linear table (no boxing, no allocation after warm-up). */
    fun ramp(col: Int): IntArray {
        for (i in 0 until glowN) if (glowCache[i] == col) return glowArr[i]!!
        val a = intArrayOf(col, col and 0xFFFFFF)
        if (glowN < 64) { glowCache[glowN] = col; glowArr[glowN] = a; glowN++ }
        return a
    }
    private val glow3Stops = floatArrayOf(0f, .35f, 1f)
    private val g3Cache = IntArray(64); private val g3Arr = arrayOfNulls<IntArray>(64); private var g3N = 0
    fun ramp3(col: Int): IntArray {
        for (i in 0 until g3N) if (g3Cache[i] == col) return g3Arr[i]!!
        val a = intArrayOf(col, C.a(col, .45f), col and 0xFFFFFF)
        if (g3N < 64) { g3Cache[g3N] = col; g3Arr[g3N] = a; g3N++ }
        return a
    }
    // ---------- v13.1.6 perf: sprite layers ----------
    // A glow / point light of a fixed size and colour is rasterised once into a cached layer at the FINAL device scale (the scene's
    // 360-unit scale [OccasionFx.drawK] folded in) and blitted back 1:1 with its brightness as the layer alpha, instead of a radial
    // gradient (or three anti-aliased discs) filled per pixel every frame. Keys come from a small fixed table: nothing is allocated
    // per frame.
    private val sprId = LongArray(256); private val sprKey = arrayOfNulls<String>(256)
    private fun spriteKey(kind: Int, col: Int, rq: Int): String {
        val id = (kind.toLong() shl 56) or ((rq.toLong() and 0xFFFFFFL) shl 32) or (col.toLong() and 0xFFFFFFFFL)
        var i = ((id xor (id ushr 29)) * -0x61c8864680b583ebL ushr 56).toInt() and 255
        for (n in 0 until 256) { val k = sprKey[i]; if (k == null) { sprId[i] = id; return "oas$kind|$col|$rq".also { sprKey[i] = it } }; if (sprId[i] == id) return k; i = (i + 1) and 255 }
        return "oas$kind|$col|$rq"
    }
    private var sprCol = 0; private var sprR = 0f
    private val sprGlow: (G2) -> Unit = { c -> c.radial(sprR, sprR, sprR, ramp3(sprCol), glow3Stops) }
    private val sprHalo: (G2) -> Unit = { c -> val r = sprR / 1.0f; c.circle(r, r, r, C.a(sprCol, .16f)); c.circle(r, r, r * .55f, C.a(sprCol, .38f)); c.circle(r, r, r * .25f, C.a(sprCol, .8f)) }
    /** kind 0 = soft radial glow (as [glow]), 1 = three-disc point light (halo). */
    fun sprite(g: G2, kind: Int, cx: Float, cy: Float, r: Float, col: Int, a: Float) {
        if (a <= .003f || r <= 0f) return
        val k = OccasionFx.drawK; val rq = (r * k * 4f + .5f).toInt().coerceAtLeast(1); val R = rq / 4f
        val key = spriteKey(kind, col, rq)
        g.save(); g.translate(cx, cy); if (k != 1f) g.scale(1f / k, 1f / k); if (a < .999f) g.alphaLayer(a.coerceAtMost(1f))
        sprCol = col; sprR = R
        g.cached(key, -R, -R, 2f * R, 2f * R, if (kind == 0) sprGlow else sprHalo)
        g.restore()
    }
    /** [glow] of a fixed radius and colour (most scene lights): drawn from a cached sprite. */
    fun glowS(g: G2, cx: Float, cy: Float, r: Float, col: Int, a: Float = 1f) = sprite(g, 0, cx, cy, r, col, a)

    /** soft glow: constant ramp, brightness through alphaLayer. */
    fun glow(g: G2, cx: Float, cy: Float, r: Float, col: Int, a: Float = 1f) {
        if (a <= .003f || r <= 0f) return
        if (a < .999f) { g.save(); g.alphaLayer(a); g.radial(cx, cy, r, ramp3(col), glow3Stops); g.restore() } else g.radial(cx, cy, r, ramp3(col), glow3Stops)
    }

    // ---------- placement helpers ----------
    inline fun at(g: G2, x: Float, y: Float, sx: Float, sy: Float, rotDeg: Float, body: () -> Unit) {
        g.save(); g.translate(x, y); if (rotDeg != 0f) g.rotate(rotDeg); g.scale(sx, sy); body(); g.restore()
    }
    fun shape(g: G2, p: Path2, x: Float, y: Float, sx: Float, sy: Float, rotDeg: Float, col: Int) {
        g.save(); g.translate(x, y); if (rotDeg != 0f) g.rotate(rotDeg); g.scale(sx, sy); g.fillPath(p, col); g.restore()
    }
    fun ellipse(g: G2, cx: Float, cy: Float, rx: Float, ry: Float, col: Int) { g.save(); g.translate(cx, cy); g.scale(rx, ry); g.circle(0f, 0f, 1f, col); g.restore() }

    // ---------- sky & atmosphere ----------
    fun vgrad(g: G2, x: Float, y: Float, w: Float, h: Float, cols: IntArray, stops: FloatArray? = null) = g.gradRRect(x, y, w, h, 0f, 0f, y, 0f, y + h, cols, stops)

    private val sx = FloatArray(160); private val sy = FloatArray(160); private val sr = FloatArray(160); private val sph = FloatArray(160)
    init { for (i in 0 until 160) { sx[i] = hash(i * 3 + 1); sy[i] = hash(i * 3 + 2); val q = hash(i * 3 + 3); sr[i] = .35f + q * q * q * 1.25f; sph[i] = hash(i + 999) * 6.28f } }
    /** twinkling stars in the top [frac] of the scene, density n (≤160), deterministic layout offset by [seed]. */
    fun stars(g: G2, w: Float, h: Float, t: Float, n: Int, frac: Float, alpha: Float, seed: Int = 0, col: Int = -1) {
        if (alpha <= .01f) return
        val m = n.coerceAtMost(160); val o = (seed * 37) % 160
        for (k in 0 until m) { val i = (k + o) % 160
            val x = sx[i] * w; val y = sy[i] * sy[i] * h * frac; val r = sr[i]
            val tw = .62f + .38f * sin(t * (1.1f + sph[i] * .35f) + sph[i])
            val a = alpha * tw * (.45f + .55f * (1f - sy[i]))
            if (r > 1.15f) { glow(g, x, y, r * 4.5f, C.a(col, .55f), a * .6f); g.line(x - r * 2.6f, y, x + r * 2.6f, y, .45f, C.a(col, .35f * a)); g.line(x, y - r * 2.6f, x, y + r * 2.6f, .45f, C.a(col, .35f * a)) }
            g.circle(x, y, r * .62f, C.a(col, a))
        }
    }

    /** Moon disc with the real phase: [illum] 0..1, [waxing] lit limb on the right (northern hemisphere). [path] is reused. */
    fun moon(g: G2, cx: Float, cy: Float, r: Float, illum: Float, waxing: Boolean, lit: Int, dark: Int, halo: Float, path: Path2, key: FloatArray) {
        glow(g, cx, cy, r * 4.2f, C.a(lit, .40f), halo)
        g.circle(cx, cy, r, dark)
        if (illum > .015f) {
            if (key[0] != illum || key[1] != (if (waxing) 1f else 0f)) {   // terminator path rebuilt only when the phase changes (once a day)
                key[0] = illum; key[1] = if (waxing) 1f else 0f
                path.ops.clear(); path.native = null; path.nativeN = -1
                val s = if (waxing) 1f else -1f; val e = (1f - 2f * illum) * s
                path.moveTo(0f, -1f).cubicTo(K * s, -1f, s, -K, s, 0f).cubicTo(s, K, K * s, 1f, 0f, 1f)
                    .cubicTo(e * K, 1f, e, K, e, 0f).cubicTo(e, -K, e * K, -1f, 0f, -1f).close()
            }
            g.save(); g.translate(cx, cy); g.scale(r, r); g.fillPath(path, lit); g.restore()
        }
        // maria (subtle, inside lit part only approximately)
        g.circle(cx - r * .28f, cy - r * .22f, r * .22f, C.a(0xFF000000.toInt(), .06f * illum)); g.circle(cx + r * .2f, cy + r * .25f, r * .16f, C.a(0xFF000000.toInt(), .05f * illum))
    }

    /** layered mountain ridge as a filled polygon from a deterministic profile (cached by callers). */
    fun ridge(g: G2, w: Float, base: Float, amp: Float, seed: Int, rough: Float, col: Int, snow: Int = 0, peakBias: Float = -1f, path: Path2) {
        path.ops.clear(); path.native = null; path.nativeN = -1
        val n = 48; path.moveTo(0f, base + amp * 2f)
        var prevY = 0f
        for (i in 0..n) { val u = i / n.toFloat(); val x = u * w
            var y = 0f; var a = 1f; var f = 1.4f
            for (o in 0 until 4) { y += a * sin(u * f * 6.283f + hash(seed * 11 + o) * 6.28f); a *= rough; f *= 2.1f }
            if (peakBias >= 0f) y -= 1.6f * exp(-((u - peakBias) * (u - peakBias)) / .012f)
            val yy = base - amp * (y * .5f + .5f); prevY = yy
            path.lineTo(x, yy) }
        path.lineTo(w, base + amp * 2f).close(); g.fillPath(path, col)
        if (snow != 0) { g.save(); g.clipPath(path); g.rect(0f, 0f, w, base - amp * .62f, snow); g.restore() }
    }

    // ---------- reusable objects ----------
    /** realistic candle flame with glow; [t] seconds, [seed] decorrelates candles, [s] flame height in dp. */
    fun flame(g: G2, x: Float, y: Float, s: Float, t: Float, seed: Float, calm: Float = 1f) {
        val fl = n1(t * 7.3f, seed) * .5f + n1(t * 13.7f, seed * 3.1f) * .25f   // flicker
        val lean = n1(t * 1.6f, seed * 2.3f) * 7f * calm + n1(t * 9f, seed) * 2.2f
        val hk = 1f + fl * .16f * calm; val wk = 1f - fl * .06f
        glow(g, x, y - s * .45f, s * 3.6f, 0x66FFB04A, .55f + fl * .12f)
        glow(g, x, y - s * .4f, s * 1.5f, 0xAAFFC870.toInt(), .7f + fl * .2f)
        g.save(); g.translate(x, y); g.rotate(lean)
        g.save(); g.scale(s * .62f * wk, s * hk); g.fillPath(flame, 0xE6FF8A1E.toInt()); g.restore()
        g.save(); g.translate(0f, -s * .02f); g.scale(s * .46f * wk, s * .82f * hk); g.fillPath(flame, 0xFFFFC23D.toInt()); g.restore()
        g.save(); g.translate(0f, -s * .04f); g.scale(s * .3f, s * .56f * hk); g.fillPath(flame, 0xFFFFF4C8.toInt()); g.restore()
        ellipse(g, 0f, -s * .06f, s * .07f, s * .12f, 0xCC4A6CFF.toInt())   // blue base of the flame
        g.restore()
        g.line(x, y + s * .02f, x + lean * .01f * s, y - s * .14f, s * .045f + .3f, 0xFF2A1A12.toInt())  // wick
    }
    /** candle (cylinder with melted lip) standing at (x, base), width cw, height ch, then its flame. */
    fun candle(g: G2, x: Float, base: Float, cw: Float, ch: Float, wax: IntArray, t: Float, seed: Float, light: Boolean) {
        candleBody(g, x, base, cw, ch, wax, seed, light); candleFlame(g, x, base, cw, ch, t, seed)
    }
    /** v13.1.6 perf: the candle's flame alone (the body can live in a scene's cached layer, [candleBody]). */
    fun candleFlame(g: G2, x: Float, base: Float, cw: Float, ch: Float, t: Float, seed: Float) = flame(g, x, base - ch - cw * .02f, cw * 1.25f, t, seed)
    /** the still part of [candle]: wax body, rim, drips and the inner glow. */
    fun candleBody(g: G2, x: Float, base: Float, cw: Float, ch: Float, wax: IntArray, seed: Float, light: Boolean) {
        val top = base - ch
        g.gradRRect(x - cw / 2, top, cw, ch, cw * .12f, x - cw / 2, 0f, x + cw / 2, 0f, wax)
        ellipse(g, x, top + cw * .06f, cw * .5f, cw * .14f, C.a(wax[1], 1f))
        // melted drips
        g.rrect(x - cw * .38f, top, cw * .12f, ch * (.18f + hash((seed * 10).toInt()) * .2f), cw * .06f, C.a(wax[1], .95f))
        g.rrect(x + cw * .18f, top, cw * .1f, ch * (.1f + hash((seed * 17).toInt()) * .15f), cw * .05f, C.a(wax[1], .95f))
        // inner translucency lit by the flame
        glow(g, x, top + cw * .3f, cw * .9f, 0x88FFC870.toInt(), if (light) .45f else .8f)
    }

    /** waving cloth (flag / banner) as vertical strips with a travelling wave whose amplitude grows from the pole. */
    fun cloth(g: G2, x0: Float, y0: Float, len: Float, hh: Float, t: Float, seed: Float, col: Int, strips: Int, amp: Float, speed: Float = 1f, dir: Float = 1f) {
        val n = strips; val dx = len / n
        for (i in 0 until n) { val u = (i + .5f) / n
            val ph = u * 7.5f - t * 3.2f * speed + seed
            val dy = amp * u * sin(ph) + amp * .25f * u * sin(ph * 1.9f + 1f)
            val slope = cos(ph)                            // −1..1 → shading
            val c = if (slope > 0) C.mix(col, 0xFFFFFFFF.toInt(), slope * .10f) else C.mix(col, 0xFF000000.toInt(), -slope * .32f)
            val shrink = 1f - u * .06f * (1f + sin(ph))     // perspective fore-shortening in the troughs
            val x = if (dir > 0) x0 + i * dx else x0 - (i + 1) * dx
            g.rect(x, y0 + dy + hh * (1f - shrink) * .5f, dx + .7f, hh * shrink, c)
        }
    }
    /** vertical offset of [cloth] at fraction u (to pin text / emblems onto the wave). */
    fun clothDy(u: Float, t: Float, seed: Float, amp: Float, speed: Float = 1f): Float { val ph = u * 7.5f - t * 3.2f * speed + seed; return amp * u * sin(ph) + amp * .25f * u * sin(ph * 1.9f + 1f) }

    /** tulip with stem and leaves; [sway] degrees at the base. */
    fun tulip(g: G2, x: Float, base: Float, hgt: Float, sway: Float, petal: Int, petalDark: Int, stem: Int) {
        g.save(); g.translate(x, base); g.rotate(sway)
        g.line(0f, 0f, 0f, -hgt * .78f, hgt * .045f, stem)
        g.save(); g.translate(hgt * .02f, -hgt * .18f); g.rotate(-18f); g.scale(hgt * .09f, hgt * .26f); g.translate(0f, -1f); g.fillPath(leaf, C.mix(stem, 0xFF000000.toInt(), .1f)); g.restore()
        g.save(); g.translate(-hgt * .02f, -hgt * .1f); g.rotate(22f); g.scale(hgt * .08f, hgt * .22f); g.translate(0f, -1f); g.fillPath(leaf, stem); g.restore()
        g.save(); g.translate(0f, -hgt * .74f); g.scale(hgt * .27f, hgt * .3f); g.fillPath(tulipBack, petalDark); g.fillPath(tulipFront, petal); g.restore()
        g.restore()
    }
    /** small five-petal blossom (top view). */
    /** v13.1.6 perf: a small blossom from five discs (no curved paths, no transform) for the live layer of busy scenes. */
    fun blossomLite(g: G2, x: Float, y: Float, r: Float, rot: Float, petal: Int, center: Int) {
        val a0 = rot * .01745f
        for (i in 0 until 5) { val a = a0 + i * 1.2566f; g.circle(x + cos(a) * r * .5f, y + sin(a) * r * .5f, r * .48f, petal) }
        g.circle(x, y, r * .26f, center)
    }
    fun blossom(g: G2, x: Float, y: Float, r: Float, rot: Float, petal: Int, center: Int, stamens: Boolean = true) {
        g.save(); g.translate(x, y); g.rotate(rot)
        for (i in 0 until 5) { g.save(); g.rotate(i * 72f); g.scale(r, r); g.fillPath(bPetal, petal); g.restore() }
        g.circle(0f, 0f, r * .26f, center)
        if (stamens) for (i in 0 until 5) { val a = (i * 72f + 36f) * PI.toFloat() / 180f; g.circle(cos(a) * r * .38f, sin(a) * r * .38f, r * .06f, 0xFFB8862B.toInt()) }
        g.restore()
    }
}
