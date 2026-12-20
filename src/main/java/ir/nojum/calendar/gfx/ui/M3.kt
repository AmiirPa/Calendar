package ir.nojum.calendar.gfx.ui

import kotlin.math.*

/**
 * v13 Material 3 Expressive design tokens: colour roles generated from tonal palettes (light + dark, dynamic colour from the
 * wallpaper on Android 12+ with a fallback seed), the M3E shape set (corner scale + cookie / scallop / clover / burst shapes),
 * the type scale on Vazirmatn, and spring motion specs. Every screen reads these through [Theme] (legacy getters map onto the
 * roles) or directly via [M3.c].
 *
 * Tones are CIELAB L* (that is what an M3 tone is); hue and chroma are kept in CIELAB LCh and the chroma is reduced until the
 * colour is inside sRGB. This is a compact stand-in for HCT that gives the same tone ladder (and so the same contrast pairs).
 */
object M3 {
    // ------------------------------------------------------------------ colour science
    private fun lin(c: Int): Double { val v = c / 255.0; return if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4) }
    private fun gam(v: Double): Int { val c = if (v <= 0.0031308) v * 12.92 else 1.055 * v.pow(1 / 2.4) - 0.055; return (c * 255.0).roundToInt().coerceIn(0, 255) }
    private fun f(t: Double) = if (t > 216.0 / 24389.0) cbrt(t) else (24389.0 / 27.0 * t + 16) / 116
    private fun fi(t: Double) = if (t * t * t > 216.0 / 24389.0) t * t * t else (116 * t - 16) / (24389.0 / 27.0)
    private const val XN = 0.95047; private const val ZN = 1.08883
    /** ARGB → [L*, a*, b*]. */
    fun lab(argb: Int): DoubleArray {
        val r = lin(argb shr 16 and 255); val g = lin(argb shr 8 and 255); val b = lin(argb and 255)
        val x = 0.4124 * r + 0.3576 * g + 0.1805 * b; val y = 0.2126 * r + 0.7152 * g + 0.0722 * b; val z = 0.0193 * r + 0.1192 * g + 0.9505 * b
        val fx = f(x / XN); val fy = f(y); val fz = f(z / ZN)
        return doubleArrayOf(116 * fy - 16, 500 * (fx - fy), 200 * (fy - fz))
    }
    /** Lab → ARGB, or null when outside sRGB. */
    private fun fromLab(l: Double, a: Double, b: Double, clip: Boolean): Int? {
        val fy = (l + 16) / 116; val fx = fy + a / 500; val fz = fy - b / 200
        val x = XN * fi(fx); val y = fi(fy); val z = ZN * fi(fz)
        val r = 3.2406 * x - 1.5372 * y - 0.4986 * z; val g = -0.9689 * x + 1.8758 * y + 0.0415 * z; val bb = 0.0557 * x - 0.2040 * y + 1.0570 * z
        val e = 0.0005
        if (!clip && (r < -e || g < -e || bb < -e || r > 1 + e || g > 1 + e || bb > 1 + e)) return null
        return (0xFF shl 24) or (gam(r.coerceIn(0.0, 1.0)) shl 16) or (gam(g.coerceIn(0.0, 1.0)) shl 8) or gam(bb.coerceIn(0.0, 1.0))
    }
    /** Hue (deg) and chroma of a colour in LCh(ab). */
    fun hueChroma(argb: Int): DoubleArray { val l = lab(argb); return doubleArrayOf((Math.toDegrees(atan2(l[2], l[1])) + 360) % 360, hypot(l[1], l[2])) }
    /** Colour of tone [t] (0..100) at hue [h] with at most chroma [c]: chroma is reduced until it fits sRGB. */
    fun lch(t: Double, c: Double, h: Double): Int {
        if (t <= 0.0) return 0xFF000000.toInt(); if (t >= 100.0) return -1
        val hr = Math.toRadians(h)
        fromLab(t, c * cos(hr), c * sin(hr), false)?.let { return it }
        var lo = 0.0; var hi = c
        repeat(18) { val m = (lo + hi) / 2; if (fromLab(t, m * cos(hr), m * sin(hr), false) != null) lo = m else hi = m }
        return fromLab(t, lo * cos(hr), lo * sin(hr), true)!!
    }

    /** One M3 tonal palette (hue + chroma); tones are cached. */
    class Tonal(val hue: Double, val chroma: Double) {
        private val cache = HashMap<Int, Int>()
        fun t(tone: Int): Int = synchronized(cache) { cache.getOrPut(tone) { lch(tone.toDouble(), chroma, hue) } }
    }

    /** Every M3 colour role of one scheme. White is written as [Theme.ON_WHITE] so the light colour adapter never re-inks it. */
    class Scheme(val dark: Boolean, val p: Tonal, val s: Tonal, val t: Tonal, val n: Tonal, val nv: Tonal, val e: Tonal) {
        private fun w(c: Int) = if (c == -1) Theme.ON_WHITE else c
        private fun tone(pl: Tonal, light: Int, dk: Int) = w(pl.t(if (dark) dk else light))
        val primary = tone(p, 40, 80); val onPrimary = tone(p, 100, 20); val primaryContainer = tone(p, 90, 30); val onPrimaryContainer = tone(p, 10, 90)
        val secondary = tone(s, 40, 80); val onSecondary = tone(s, 100, 20); val secondaryContainer = tone(s, 90, 30); val onSecondaryContainer = tone(s, 10, 90)
        val tertiary = tone(t, 40, 80); val onTertiary = tone(t, 100, 20); val tertiaryContainer = tone(t, 90, 30); val onTertiaryContainer = tone(t, 10, 90)
        val error = tone(e, 40, 80); val onError = tone(e, 100, 20); val errorContainer = tone(e, 90, 30); val onErrorContainer = tone(e, 10, 90)
        val surface = tone(n, 98, 6); val surfaceDim = tone(n, 87, 6); val surfaceBright = tone(n, 98, 24)
        val surfaceContainerLowest = tone(n, 100, 4); val surfaceContainerLow = tone(n, 96, 10); val surfaceContainer = tone(n, 94, 12)
        val surfaceContainerHigh = tone(n, 92, 17); val surfaceContainerHighest = tone(n, 90, 22)
        val onSurface = tone(n, 10, 90); val onSurfaceVariant = tone(nv, 30, 80); val outline = tone(nv, 50, 60); val outlineVariant = tone(nv, 80, 30)
        val inverseSurface = tone(n, 20, 90); val inverseOnSurface = tone(n, 95, 20); val inversePrimary = tone(p, 80, 40)
        val scrim = 0xFF000000.toInt()
        /** Fixed accents (same in light and dark) for the sun / gold details. */
        val primaryFixed = w(p.t(90)); val primaryFixedDim = p.t(80); val onPrimaryFixed = p.t(10)
        val tertiaryFixed = w(t.t(90)); val tertiaryFixedDim = t.t(80); val onTertiaryFixed = t.t(10)
        /** App backdrop (bento: tiles on a slightly darker field) and tile colour. */
        val background = if (dark) n.t(6) else w(n.t(94))
        val tile = if (dark) n.t(17) else w(n.t(100))
        val tileHigh = if (dark) n.t(22) else w(n.t(96))
        /** Holiday / Friday red that stays AA on [tile] and [surface] (error palette). */
        val holiday = tone(e, 40, 80)
        val success = if (dark) 0xFF7DDB9B.toInt() else 0xFF1B7A43.toInt()
        val sun = if (dark) 0xFFFFB95C.toInt() else 0xFFB45F00.toInt()
        val sunGlow = 0xFFFFA726.toInt()
    }

    // ------------------------------------------------------------------ scheme selection
    /** Fallback seed (no wallpaper colour): a calm night-sky blue; tertiary is a warm amber for sun / gold details. */
    const val SEED = 0xFF2B5BE0.toInt()
    const val SEED_TERTIARY = 0xFFC88A2E.toInt()
    /** Wallpaper seeds from the Android host (accent1, accent2, accent3, neutral1, neutral2 at tone 500), or null. */
    @Volatile @JvmStatic var wallpaper: IntArray? = null
    /** User-picked seed from the theme studio (0 = none). */
    @Volatile @JvmStatic var userSeed = 0
    private var cacheKey = ""; private var cacheLight: Scheme? = null; private var cacheDark: Scheme? = null

    private fun build(dark: Boolean): Scheme {
        val wp = if (Theme.useDynamic) wallpaper else null
        val seed = if (userSeed != 0) userSeed else wp?.getOrNull(0) ?: SEED
        val (h, c) = hueChroma(seed).let { it[0] to it[1] }
        val pc = max(c, 42.0).coerceAtMost(64.0)
        val p = Tonal(h, pc)
        val s = if (wp != null && userSeed == 0) hueChroma(wp[1]).let { Tonal(it[0], it[1].coerceIn(10.0, 22.0)) } else Tonal(h, 18.0)
        val t = if (wp != null && userSeed == 0) hueChroma(wp[2]).let { Tonal(it[0], max(it[1], 26.0).coerceAtMost(48.0)) } else hueChroma(SEED_TERTIARY).let { Tonal(it[0], 44.0) }
        val n = Tonal(h, if (wp != null) 6.0 else 4.0); val nv = Tonal(h, if (wp != null) 10.0 else 8.0)
        val e = Tonal(29.0, 72.0)
        return Scheme(dark, p, s, t, n, nv, e)
    }
    /** The active scheme (follows Theme.light and the dynamic-colour switch). */
    val c: Scheme get() {
        val key = "${Theme.useDynamic}|${wallpaper?.contentHashCode()}|$userSeed"
        if (key != cacheKey) { synchronized(this) { cacheLight = build(false); cacheDark = build(true); cacheKey = key } }
        return if (Theme.light) cacheLight!! else cacheDark!!
    }
    fun scheme(light: Boolean): Scheme { c; return if (light) cacheLight!! else cacheDark!! }

    // ------------------------------------------------------------------ type scale (sp before the user's font scale)
    /** M3E type scale on Vazirmatn (weight 0 regular, 1 bold, 2 black). Persian glyphs sit smaller than Latin at the same
     *  size, so body / label sizes are +1 sp over the Latin spec. */
    object T {
        const val DISPLAY_L = 57f; const val DISPLAY_M = 45f; const val DISPLAY_S = 36f
        const val HEADLINE_L = 32f; const val HEADLINE_M = 28f; const val HEADLINE_S = 24f
        const val TITLE_L = 22f; const val TITLE_M = 17f; const val TITLE_S = 15f
        const val BODY_L = 16.5f; const val BODY_M = 14.5f; const val BODY_S = 12.5f
        const val LABEL_L = 14.5f; const val LABEL_M = 12.5f; const val LABEL_S = 11.5f
    }

    // ------------------------------------------------------------------ shape scale (dp)
    object R {
        const val XS = 4f; const val S = 8f; const val M = 12f; const val L = 16f; const val LI = 20f
        const val XL = 28f; const val XLI = 32f; const val XXL = 48f
        fun full(h: Float) = h / 2f
    }

    // ------------------------------------------------------------------ motion (M3 Expressive spring specs)
    /** Spring(stiffness, damping coefficient) for unit mass from (stiffness, damping ratio). */
    private fun sp(v: Float, k: Float, z: Float) = Spring(v, k, 2f * z * sqrt(k))
    object Motion {
        /** Spatial (position / size / shape) — expressive, slight overshoot. */
        fun fastSpatial(v: Float = 0f) = sp(v, 800f, .6f)
        fun spatial(v: Float = 0f) = sp(v, 380f, .8f)
        fun slowSpatial(v: Float = 0f) = sp(v, 200f, .8f)
        /** Effects (colour / opacity) — no overshoot. */
        fun fastEffects(v: Float = 0f) = sp(v, 3800f, 1f)
        fun effects(v: Float = 0f) = sp(v, 1600f, 1f)
        fun slowEffects(v: Float = 0f) = sp(v, 800f, 1f)
    }
}

/** v13 M3E shape paths (selection indicators, FAB, avatars, badges). All are smooth polar curves — anti-aliased by the backend. */
object Shapes {
    /** Rounded-lobe polygon: [lobes] bumps of relative depth [depth]; cookie = 9 lobes, scallop = 12, clover = 4, burst = 10. */
    fun lobed(cx: Float, cy: Float, r: Float, lobes: Int, depth: Float, rotDeg: Float = -90f, seg: Int = 0): Path2 {
        val p = Path2(); val n = if (seg > 0) seg else max(72, lobes * 12); val k = 1f - depth
        for (i in 0..n) {
            val a = (2 * PI * i / n).toFloat(); val rr = r * (k + depth * (.5f + .5f * cos(lobes * a)))
            val aa = a + Math.toRadians(rotDeg.toDouble()).toFloat()
            val x = cx + rr * cos(aa); val y = cy + rr * sin(aa)
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        return p.close()
    }
    fun cookie(cx: Float, cy: Float, r: Float) = lobed(cx, cy, r, 9, .14f)
    fun scallop(cx: Float, cy: Float, r: Float) = lobed(cx, cy, r, 12, .10f)
    fun clover(cx: Float, cy: Float, r: Float) = lobed(cx, cy, r, 4, .30f, 45f)
    fun burst(cx: Float, cy: Float, r: Float) = lobed(cx, cy, r, 10, .22f)
    fun sunny(cx: Float, cy: Float, r: Float) = lobed(cx, cy, r, 8, .12f)
    /** Superellipse-ish rounded square ("square" shape of the M3E set). */
    fun squircle(cx: Float, cy: Float, r: Float): Path2 {
        val p = Path2(); val n = 64
        for (i in 0..n) { val a = 2 * PI * i / n; val c = cos(a); val s = sin(a)
            val x = cx + r * (sign(c) * abs(c).pow(.5)).toFloat(); val y = cy + r * (sign(s) * abs(s).pow(.5)).toFloat()
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y) }
        return p.close()
    }
}
