package ir.nojum.calendar.gfx.ui

import kotlin.math.*

/**
 * v13.1 Material 3 Expressive design tokens: colour roles generated from HCT tonal palettes (CAM16 hue + chroma, CIELAB L* tone —
 * the same colour space as Google's material-color-utilities), light + dark, dynamic colour from the wallpaper on Android 12+
 * with a fallback seed; state-layer opacities; the full M3E corner scale; the M3E type scale on Vazirmatn; spring motion tokens.
 * Every screen reads these through [Theme] (legacy getters map onto the roles) or directly via [M3.c].
 */
object M3 {
    // ------------------------------------------------------------------ colour science (sRGB ⇄ XYZ ⇄ CAM16 / L*)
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
    /** Relative luminance Y (0..100) of tone L*. */
    fun yOfTone(t: Double) = 100.0 * fi((t + 16) / 116)
    fun toneOf(argb: Int) = lab(argb)[0]

    /** CAM16 under the default M3 viewing conditions (D65, La = 200/π·Y(50)/100, grey background L* 50, average surround). */
    private object Cam {
        val M = arrayOf(doubleArrayOf(0.401288, 0.650173, -0.051461), doubleArrayOf(-0.250268, 1.204414, 0.045854), doubleArrayOf(-0.002079, 0.048952, 0.953127))
        val MI = arrayOf(doubleArrayOf(1.8620678, -1.0112547, 0.14918678), doubleArrayOf(0.38752654, 0.62144744, -0.00897398), doubleArrayOf(-0.01584150, -0.03412294, 1.0499644))
        val wp = doubleArrayOf(95.047, 100.0, 108.883)
        val la = 200.0 / PI * (yOfTone(50.0) / 100.0); val bgY = yOfTone(50.0)
        val fS = 1.0; val c = 0.69; val nc = 1.0
        val d = (fS * (1.0 - 1.0 / 3.6 * exp((-la - 42.0) / 92.0))).coerceIn(0.0, 1.0)
        val rgbW = DoubleArray(3) { i -> M[i][0] * wp[0] + M[i][1] * wp[1] + M[i][2] * wp[2] }
        val rgbD = DoubleArray(3) { i -> d * (100.0 / rgbW[i]) + 1.0 - d }
        val k = 1.0 / (5.0 * la + 1.0); val k4 = k * k * k * k
        val fl = k4 * la + 0.1 * (1.0 - k4) * (1.0 - k4) * cbrt(5.0 * la)
        val n = bgY / wp[1]; val z = 1.48 + sqrt(n); val nbb = 0.725 / n.pow(0.2)
        val aw: Double = run { val af = DoubleArray(3) { i -> (fl * rgbD[i] * rgbW[i] / 100.0).pow(0.42) }
            val ra = DoubleArray(3) { 400.0 * af[it] / (af[it] + 27.13) }; (2.0 * ra[0] + ra[1] + 0.05 * ra[2]) * nbb }
        val tFactor = (1.64 - 0.29.pow(n)).pow(0.73)
        /** linear sRGB (0..1) → [J, C, h]. */
        fun jch(r: Double, g: Double, b: Double): DoubleArray {
            val x = (0.41233895 * r + 0.35762064 * g + 0.18051042 * b) * 100; val y = (0.2126 * r + 0.7152 * g + 0.0722 * b) * 100; val zz = (0.01932141 * r + 0.11916382 * g + 0.95034478 * b) * 100
            val ra = DoubleArray(3) { i -> val cc = (M[i][0] * x + M[i][1] * y + M[i][2] * zz) * rgbD[i]; val af = (fl * abs(cc) / 100.0).pow(0.42); sign(cc) * 400.0 * af / (af + 27.13) }
            val a = (11.0 * ra[0] - 12.0 * ra[1] + ra[2]) / 11.0; val bb = (ra[0] + ra[1] - 2.0 * ra[2]) / 9.0
            val u = (20.0 * ra[0] + 20.0 * ra[1] + 21.0 * ra[2]) / 20.0; val p2 = (40.0 * ra[0] + 20.0 * ra[1] + ra[2]) / 20.0
            val h = (Math.toDegrees(atan2(bb, a)) + 360.0) % 360.0
            val j = 100.0 * (max(0.0, p2 * nbb) / aw).pow(c * z)
            val hp = if (h < 20.14) h + 360 else h; val eHue = 0.25 * (cos(Math.toRadians(hp) + 2.0) + 3.8)
            val p1 = 50000.0 / 13.0 * eHue * nc * nbb; val t = p1 * hypot(a, bb) / (u + 0.305)
            val alpha = t.pow(0.9) * tFactor; return doubleArrayOf(j, alpha * sqrt(j / 100.0), h)
        }
        /** [J, C, h] → linear sRGB (may be out of 0..1). */
        fun rgb(j: Double, cc: Double, h: Double, out: DoubleArray) {
            val alpha = if (cc == 0.0 || j == 0.0) 0.0 else cc / sqrt(j / 100.0)
            val t = (alpha / tFactor).pow(1.0 / 0.9); val hr = Math.toRadians(h)
            val eHue = 0.25 * (cos(hr + 2.0) + 3.8); val ac = aw * (j / 100.0).pow(1.0 / c / z)
            val p1 = eHue * (50000.0 / 13.0) * nc * nbb; val p2 = ac / nbb; val hs = sin(hr); val hc = cos(hr)
            val gamma = 23.0 * (p2 + 0.305) * t / (23.0 * p1 + 11.0 * t * hc + 108.0 * t * hs)
            val a = gamma * hc; val b = gamma * hs
            val ra = doubleArrayOf((460.0 * p2 + 451.0 * a + 288.0 * b) / 1403.0, (460.0 * p2 - 891.0 * a - 261.0 * b) / 1403.0, (460.0 * p2 - 220.0 * a - 6300.0 * b) / 1403.0)
            val cf = DoubleArray(3) { i -> val base = max(0.0, 27.13 * abs(ra[i]) / (400.0 - abs(ra[i]))); sign(ra[i]) * (100.0 / fl) * base.pow(1.0 / 0.42) / rgbD[i] }
            val x = MI[0][0] * cf[0] + MI[0][1] * cf[1] + MI[0][2] * cf[2]; val y = MI[1][0] * cf[0] + MI[1][1] * cf[1] + MI[1][2] * cf[2]; val zz = MI[2][0] * cf[0] + MI[2][1] * cf[1] + MI[2][2] * cf[2]
            out[0] = (3.2413774792388685 * x - 1.5376652402851851 * y - 0.49885366846268053 * zz) / 100
            out[1] = (-0.9691452513005321 * x + 1.8758853451067872 * y + 0.04156585616912061 * zz) / 100
            out[2] = (0.05562093689691305 * x - 0.20395524564742123 * y + 1.0571799111220335 * zz) / 100
        }
    }
    /** HCT hue (deg) and chroma of a colour. */
    fun hueChroma(argb: Int): DoubleArray { val j = Cam.jch(lin(argb shr 16 and 255), lin(argb shr 8 and 255), lin(argb and 255)); return doubleArrayOf(j[2], j[1]) }
    private fun argb(r: DoubleArray) = (0xFF shl 24) or (gam(r[0].coerceIn(0.0, 1.0)) shl 16) or (gam(r[1].coerceIn(0.0, 1.0)) shl 8) or gam(r[2].coerceIn(0.0, 1.0))
    /** Linear sRGB at HCT (h, c) whose luminance is [y] (J found by bisection; luminance rises monotonically with J). */
    private fun atY(h: Double, c: Double, y: Double, out: DoubleArray) {
        var lo = 0.0; var hi = 100.0
        repeat(26) { val m = (lo + hi) / 2; Cam.rgb(m, c, h, out); val yy = 0.2126 * out[0] + 0.7152 * out[1] + 0.0722 * out[2]; if (yy < y) lo = m else hi = m }
        Cam.rgb((lo + hi) / 2, c, h, out)
    }
    private fun inGamut(r: DoubleArray) = r.all { it >= -1e-4 && it <= 1.0001 }
    /** HCT → ARGB: colour of tone [t] at hue [h] with the highest chroma ≤ [c] that fits sRGB (tone is kept exactly). */
    fun hct(h: Double, c: Double, t: Double): Int {
        if (t <= 0.0) return 0xFF000000.toInt(); if (t >= 100.0) return -1
        val y = yOfTone(t) / 100.0; val out = DoubleArray(3)
        if (c < 0.5) { val v = y; return argb(doubleArrayOf(v, v, v)) }
        atY(h, c, y, out); if (inGamut(out)) return argb(out)
        var lo = 0.0; var hi = c
        repeat(16) { val m = (lo + hi) / 2; atY(h, m, y, out); if (inGamut(out)) lo = m else hi = m }
        atY(h, lo, y, out); return argb(out)
    }
    /** Back-compat name (tone, chroma, hue). */
    fun lch(t: Double, c: Double, h: Double): Int = hct(h, c, t)

    /** WCAG 2.x contrast ratio of two opaque colours. */
    fun contrast(a: Int, b: Int): Double { fun y(c: Int) = 0.2126 * lin(c shr 16 and 255) + 0.7152 * lin(c shr 8 and 255) + 0.0722 * lin(c and 255)
        val l1 = y(a) + .05; val l2 = y(b) + .05; return max(l1, l2) / min(l1, l2) }

    // ------------------------------------------------------------------ state layers (M3: hover 8 %, focus 10 %, pressed 10 %, dragged 16 %)
    object State { const val HOVER = .08f; const val FOCUS = .10f; const val PRESSED = .10f; const val DRAGGED = .16f
        /** Disabled content 38 %, disabled container 12 % of onSurface. */
        const val DISABLED = .38f; const val DISABLED_CONTAINER = .12f
        fun layer(base: Int, on: Int, a: Float) = C.mix(base, on or 0xFF000000.toInt(), a.coerceIn(0f, 1f)) }

    /** One tonal palette (hue + chroma); tones are cached. */
    class Tonal(val hue: Double, val chroma: Double) {
        private val cache = HashMap<Int, Int>()
        fun t(tone: Int): Int = synchronized(cache) { cache.getOrPut(tone) { lch(tone.toDouble(), chroma, hue) } }
    }

    /**
     * Minimal design tokens (the only look of the app since the minimal pass): one neutral grey ramp, ONE accent (ink blue), the
     * holiday red (meaning, not decoration), plus three data colours (success green, sun amber) that only mark data. Every M3 role
     * name the screens read is kept and mapped onto these tokens, so no screen needs to know there is a single palette.
     * Light: near-white page, near-black text. Dark: near-black page, near-white text. Surfaces are flat and soft: a "card" is the
     * tonal container one grey step from the page, 20 dp corners, no outline or shadow; chips, inputs and segmented tracks step once more.
     */
    object Min {
        // neutral ramp (light, dark)
        const val BG_L = 0xFFFAFAFA.toInt(); const val BG_D = 0xFF121212.toInt()
        const val C1_L = 0xFFF4F4F4.toInt(); const val C1_D = 0xFF1A1A1A.toInt()     // container low
        const val C2_L = 0xFFEFEFEF.toInt(); const val C2_D = 0xFF1F1F1F.toInt()     // container
        const val C3_L = 0xFFEAEAEA.toInt(); const val C3_D = 0xFF252525.toInt()     // container high
        const val C4_L = 0xFFE3E3E3.toInt(); const val C4_D = 0xFF2C2C2C.toInt()     // container highest
        const val INK_L = 0xFF141414.toInt(); const val INK_D = 0xFFEDEDED.toInt()   // primary text
        const val INK2_L = 0xFF545454.toInt(); const val INK2_D = 0xFFADADAD.toInt() // secondary text
        const val INK3_L = 0xFF616161.toInt(); const val INK3_D = 0xFF9A9A9A.toInt() // captions (≥ 4.5:1 on every container)
        const val LINE_L = 0xFFE2E2E2.toInt(); const val LINE_D = 0xFF2C2C2C.toInt() // hairline
        const val OUTLINE_L = 0xFF7E7E7E.toInt(); const val OUTLINE_D = 0xFF7A7A7A.toInt() // control outline (≥ 3:1)
        // the one accent
        const val ACCENT_L = 0xFF2A55C8.toInt(); const val ACCENT_D = 0xFF9DB5FF.toInt()
        const val ON_ACCENT_D = 0xFF0E1A3A.toInt()
        const val TINT_L = 0xFFD9E2F8.toInt(); const val TINT_D = 0xFF26355C.toInt()   // soft accent tint (selection, today, active pill) — visible on the tonal cards
        const val ON_TINT_L = 0xFF1A3A8F.toInt(); const val ON_TINT_D = 0xFFDCE5FF.toInt()
        // meaning colours
        const val RED_L = 0xFFB71C1C.toInt(); const val RED_D = 0xFFFF8A80.toInt()
        const val RED_C_L = 0xFFFDECEA.toInt(); const val RED_C_D = 0xFF4A1512.toInt()
        const val ON_RED_C_L = 0xFF8C1D18.toInt(); const val ON_RED_C_D = 0xFFFFDAD6.toInt()
        const val GREEN_L = 0xFF2E7D32.toInt(); const val GREEN_D = 0xFF81C784.toInt()
        const val SUN_L = 0xFFA15C00.toInt(); const val SUN_D = 0xFFF2B866.toInt()
        const val SUN_C_L = 0xFFFFF1DC.toInt(); const val SUN_C_D = 0xFF3A2A12.toInt()
        // «سبک منوی پایین» glass looks (BottomNav 4–7): tint of the frosted bar (drawn translucent over a real blur, near-opaque
        // without one) and the warm look's own secondary ink; minimal_gate checks the inks on these tints composited over the page
        const val GLASS_L = 0xFFF1F2F5.toInt(); const val GLASS_D = 0xFF202124.toInt()
        const val WARM_L = 0xFFF5EBDD.toInt(); const val WARM_D = 0xFF2B2520.toInt()
        const val WARM_INK_L = 0xFF5A4E42.toInt(); const val WARM_INK_D = 0xFFC9BBAA.toInt()
    }

    /** Every colour role of one scheme, mapped onto [Min]. White is written as [Theme.ON_WHITE] so the light colour adapter never
     *  re-inks it. [hc] = «کنتراست بالا»: secondary text = primary text, hairlines and outlines one step stronger. */
    class Scheme(val dark: Boolean, val hc: Boolean = false) {
        private fun v(l: Int, d: Int) = if (dark) d else l
        private val white = Theme.ON_WHITE
        val primary = v(Min.ACCENT_L, Min.ACCENT_D); val onPrimary = v(white, Min.ON_ACCENT_D)
        val primaryContainer = v(Min.TINT_L, Min.TINT_D); val onPrimaryContainer = v(Min.ON_TINT_L, Min.ON_TINT_D)
        val secondary = v(Min.INK2_L, Min.INK2_D); val onSecondary = v(white, Min.BG_D)
        val secondaryContainer = primaryContainer; val onSecondaryContainer = onPrimaryContainer
        // one accent: tertiary is the accent too
        val tertiary = primary; val onTertiary = onPrimary; val tertiaryContainer = primaryContainer; val onTertiaryContainer = onPrimaryContainer
        val error = v(Min.RED_L, Min.RED_D); val onError = v(white, 0xFF3B0A08.toInt()); val errorContainer = v(Min.RED_C_L, Min.RED_C_D); val onErrorContainer = v(Min.ON_RED_C_L, Min.ON_RED_C_D)
        val surface = v(Min.BG_L, Min.BG_D); val surfaceDim = v(Min.C3_L, Min.BG_D); val surfaceBright = v(Min.BG_L, Min.C3_D)
        val surfaceContainerLowest = surface; val surfaceContainerLow = v(Min.C1_L, Min.C1_D); val surfaceContainer = v(Min.C2_L, Min.C2_D)
        val surfaceContainerHigh = v(Min.C3_L, Min.C3_D); val surfaceContainerHighest = v(Min.C4_L, Min.C4_D)
        val onSurface = if (hc) v(0xFF000000.toInt(), white) else v(Min.INK_L, Min.INK_D)
        val onSurfaceVariant = if (hc) onSurface else v(Min.INK2_L, Min.INK2_D)
        val outline = if (hc) v(Min.INK2_L, Min.INK2_D) else v(Min.OUTLINE_L, Min.OUTLINE_D)
        val outlineVariant = if (hc) v(Min.OUTLINE_L, Min.OUTLINE_D) else v(Min.LINE_L, Min.LINE_D)
        /** Caption tone (Theme.TEXT3). */
        val caption = if (hc) onSurfaceVariant else v(Min.INK3_L, Min.INK3_D)
        val inverseSurface = v(0xFF2A2A2A.toInt(), 0xFFE6E6E6.toInt()); val inverseOnSurface = v(0xFFF2F2F2.toInt(), 0xFF1E1E1E.toInt()); val inversePrimary = v(Min.ACCENT_D, Min.ACCENT_L)
        val scrim = 0xFF000000.toInt(); val shadow = 0xFF000000.toInt()
        val surfaceVariant = surfaceContainerHighest; val surfaceTint = primary
        val primaryFixed = Min.TINT_L; val primaryFixedDim = 0xFFC9D6F8.toInt(); val onPrimaryFixed = Min.ON_ACCENT_D
        val secondaryFixed = primaryFixed; val secondaryFixedDim = primaryFixedDim; val onSecondaryFixed = onPrimaryFixed; val onSecondaryFixedVariant = Min.ON_TINT_L
        val onPrimaryFixedVariant = Min.ON_TINT_L; val onTertiaryFixedVariant = Min.ON_TINT_L
        val tertiaryFixed = primaryFixed; val tertiaryFixedDim = primaryFixedDim; val onTertiaryFixed = onPrimaryFixed
        /** Page colour and the (flat) card colour — the same tone: cards are separated by a hairline and whitespace, not by a fill. */
        val background = surface
        val tile = surfaceContainer          // modern minimal: cards are a soft tonal surface one step from the page (no outline)
        val tileHigh = surfaceContainerHigh
        /** Holiday / Friday red (AA on every surface). */
        val holiday = error
        /** Data colours: success (green), the Sun (amber). Never decoration. */
        val success = v(Min.GREEN_L, Min.GREEN_D)
        val sun = v(Min.SUN_L, Min.SUN_D)
        val sunContainer = v(Min.SUN_C_L, Min.SUN_C_D)
        val sunGlow = sun
    }

    // ------------------------------------------------------------------ scheme selection
    private class Cache(val hc: Boolean, val light: Scheme, val dark: Scheme)
    @Volatile private var cache: Cache? = null
    private fun current(): Cache {
        cache?.let { if (it.hc == Theme.hiContrast) return it }
        synchronized(this) { cache?.let { if (it.hc == Theme.hiContrast) return it }
            val k = Cache(Theme.hiContrast, Scheme(false, Theme.hiContrast), Scheme(true, Theme.hiContrast)); cache = k; return k }
    }
    val c: Scheme get() { val k = current(); return if (Theme.light) k.light else k.dark }
    fun scheme(light: Boolean): Scheme { val k = current(); return if (light) k.light else k.dark }

    /** Text / icon pairs every screen relies on, with the WCAG level each must reach (4.5 text, 3.0 large text / UI parts). */
    fun contrastPairs(m: Scheme): List<Triple<String, Double, Double>> {
        fun r(n: String, fg: Int, bg: Int, need: Double) = Triple(n, contrast(fg or 0xFF000000.toInt(), bg or 0xFF000000.toInt()), need)
        val bgs = listOf("surface" to m.surface, "background" to m.background, "tile" to m.tile, "sc-lowest" to m.surfaceContainerLowest,
            "sc-low" to m.surfaceContainerLow, "sc" to m.surfaceContainer, "sc-high" to m.surfaceContainerHigh, "sc-highest" to m.surfaceContainerHighest)
        val out = ArrayList<Triple<String, Double, Double>>()
        for ((n, b) in bgs) { out += r("onSurface/$n", m.onSurface, b, 4.5); out += r("onSurfaceVariant/$n", m.onSurfaceVariant, b, 4.5)
            out += r("primary/$n", m.primary, b, 4.5); out += r("tertiary/$n", m.tertiary, b, 3.0); out += r("holiday/$n", m.holiday, b, 4.5)
            out += r("outline/$n", m.outline, b, 3.0); out += r("sun/$n", m.sun, b, 3.0); out += r("success/$n", m.success, b, 3.0); out += r("caption/$n", m.caption, b, 4.5) }
        out += r("onPrimary/primary", m.onPrimary, m.primary, 4.5); out += r("onPrimaryContainer/primaryContainer", m.onPrimaryContainer, m.primaryContainer, 4.5)
        out += r("onSecondary/secondary", m.onSecondary, m.secondary, 4.5); out += r("onSecondaryContainer/secondaryContainer", m.onSecondaryContainer, m.secondaryContainer, 4.5)
        out += r("onTertiary/tertiary", m.onTertiary, m.tertiary, 4.5); out += r("onTertiaryContainer/tertiaryContainer", m.onTertiaryContainer, m.tertiaryContainer, 4.5)
        out += r("onError/error", m.onError, m.error, 4.5); out += r("onErrorContainer/errorContainer", m.onErrorContainer, m.errorContainer, 4.5)
        out += r("inverseOnSurface/inverseSurface", m.inverseOnSurface, m.inverseSurface, 4.5); out += r("inversePrimary/inverseSurface", m.inversePrimary, m.inverseSurface, 3.0)
        out += r("primary/secondaryContainer", m.primary, m.secondaryContainer, 3.0); out += r("onSurface/secondaryContainer", m.onSurface, m.secondaryContainer, 4.5)
        return out
    }

    // ------------------------------------------------------------------ type scale (sp before the user's font scale)
    /** M3E type scale on Vazirmatn. Weight codes: 0 regular (400), 3 medium (500), 1 bold (700), 2 black (900).
     *  Baseline roles use the M3 weights (display / headline / body 400, title / label 500); the *emphasized* roles (M3E) step up
     *  (display / headline → 700, title / label → 700, body → 500). Persian glyphs sit smaller than Latin at the same size, so body /
     *  label sizes are +1 sp over the Latin spec. Line heights are the M3 values scaled by the same factor (LH_*). */
    object T {
        // minimal type scale: 12 · 14 · 16 · 20 · 24 · 32 · 44 (sp), every role maps onto one of these seven sizes
        const val DISPLAY_L = 44f; const val DISPLAY_M = 32f; const val DISPLAY_S = 32f
        const val HEADLINE_L = 24f; const val HEADLINE_M = 24f; const val HEADLINE_S = 20f
        const val TITLE_L = 20f; const val TITLE_M = 16f; const val TITLE_S = 16f
        const val BODY_L = 16f; const val BODY_M = 14f; const val BODY_S = 12f
        const val LABEL_L = 14f; const val LABEL_M = 12f; const val LABEL_S = 12f
        /** Weights: regular, medium and bold only (black is drawn as bold, see Theme.w). */
        const val W_REGULAR = 0; const val W_MEDIUM = 3; const val W_BOLD = 1; const val W_BLACK = 1
        const val W_DISPLAY = 0; const val W_HEADLINE = 0; const val W_TITLE = 3; const val W_BODY = 0; const val W_LABEL = 3
        const val W_DISPLAY_EMPH = 3; const val W_HEADLINE_EMPH = 3; const val W_TITLE_EMPH = 3; const val W_BODY_EMPH = 3; const val W_LABEL_EMPH = 3
        /** Line-height multipliers (Persian needs a touch more for dots and kasra). */
        const val LH_DISPLAY = 1.16f; const val LH_HEADLINE = 1.30f; const val LH_TITLE = 1.40f; const val LH_BODY = 1.62f; const val LH_LABEL = 1.45f
    }

    // ------------------------------------------------------------------ shape scale (dp) — the M3E corner tokens
    object R {
        // modern minimal corner scale: soft, generous radii (cards 20 dp, sheets 24 dp)
        const val NONE = 0f; const val XS = 4f; const val S = 8f; const val M = 12f; const val L = 16f; const val LI = 18f
        const val XL = 20f; const val XLI = 22f; const val XXL = 28f
        fun full(h: Float) = h / 2f
        const val INNER = 4f
    }

    // ------------------------------------------------------------------ motion (M3 Expressive spring tokens)
    /** Spring(stiffness, damping coefficient) for unit mass from (stiffness, damping ratio). */
    private fun sp(v: Float, k: Float, z: Float) = Spring(v, k, 2f * z * sqrt(k))
    object Motion {
        /** Expressive spatial (position / size / shape) — slight overshoot: fast 800 / 0.6, default 380 / 0.8, slow 200 / 0.8. */
        // minimal motion: every spatial spring is critically damped (no bounce, no overshoot)
        fun fastSpatial(v: Float = 0f) = sp(v, 800f, 1f)
        fun spatial(v: Float = 0f) = sp(v, 380f, 1f)
        fun slowSpatial(v: Float = 0f) = sp(v, 200f, 1f)
        /** Standard spatial (no visible bounce: page-level moves): fast 1400 / 0.9, default 700 / 0.9, slow 300 / 0.9. */
        fun stdFastSpatial(v: Float = 0f) = sp(v, 1400f, 1f)
        fun stdSpatial(v: Float = 0f) = sp(v, 700f, 1f)
        fun stdSlowSpatial(v: Float = 0f) = sp(v, 300f, 1f)
        /** Effects (colour / opacity) — critically damped: fast 3800, default 1600, slow 800. */
        fun fastEffects(v: Float = 0f) = sp(v, 3800f, 1f)
        fun effects(v: Float = 0f) = sp(v, 1600f, 1f)
        fun slowEffects(v: Float = 0f) = sp(v, 800f, 1f)
        /** Stagger between list items entering (ms) and their travel (dp). */
        const val STAGGER_MS = 20L; const val ENTER_DP = 8f
    }
}

/**
 * v13.1 M3 Expressive shape library. Every shape of the M3E set used here is star-shaped around its centre, so each is stored as a
 * unit radius profile r(θ) sampled at [N] angles; drawing scales it, and MORPHING between any two shapes is a per-angle
 * interpolation of the profiles (no point-correspondence problems, always a valid outline). Profiles are built once, from rounded
 * polygons (corner radius as a fraction of the shape size, like androidx.graphics.shapes RoundedPolygon) or polar curves.
 */
object Shapes {
    const val N = 120
    private val prof = HashMap<String, FloatArray>()
    /** Names of the shapes available to [path] / [morph]. */
    val NAMES = listOf("circle", "square", "slanted", "arch", "semicircle", "oval", "pill", "triangle", "arrow", "fan", "diamond",
        "clamshell", "pentagon", "gem", "verysunny", "sunny", "cookie4", "cookie6", "cookie7", "cookie9", "cookie12", "ghostish",
        "clover4", "clover8", "burst", "softburst", "boom", "softboom", "flower", "puffy", "puffydiamond", "pixelcircle", "heart", "bun")

    /** Profile of a rounded convex/star polygon given vertices (unit space, centred) and a corner rounding (0..1 of the edge). */
    private fun polyProfile(vx: FloatArray, vy: FloatArray, round: Float, smooth: Int = 10): FloatArray {
        // build a dense outline: each corner replaced by a quadratic Bézier from (v - round·e_in) to (v + round·e_out)
        val n = vx.size; val px = ArrayList<Float>(); val py = ArrayList<Float>()
        for (i in 0 until n) {
            val a = (i - 1 + n) % n; val b = (i + 1) % n
            val ax = vx[i] + (vx[a] - vx[i]) * round * .5f; val ay = vy[i] + (vy[a] - vy[i]) * round * .5f
            val bx = vx[i] + (vx[b] - vx[i]) * round * .5f; val by = vy[i] + (vy[b] - vy[i]) * round * .5f
            for (k in 0..smooth) { val t = k / smooth.toFloat(); val u = 1 - t
                px += u * u * ax + 2 * u * t * vx[i] + t * t * bx; py += u * u * ay + 2 * u * t * vy[i] + t * t * by }
        }
        return fromOutline(px.toFloatArray(), py.toFloatArray())
    }
    /** Converts a closed outline (star-shaped around 0,0) to the radius profile by ray casting at N angles; normalised to max 1. */
    private fun fromOutline(px: FloatArray, py: FloatArray): FloatArray {
        val out = FloatArray(N); val m = px.size
        for (k in 0 until N) {
            val th = 2.0 * PI * k / N - PI / 2; val dx = cos(th); val dy = sin(th); var best = 0.0
            for (i in 0 until m) { val j = (i + 1) % m
                val x1 = px[i].toDouble(); val y1 = py[i].toDouble(); val x2 = px[j].toDouble(); val y2 = py[j].toDouble()
                val ex = x2 - x1; val ey = y2 - y1; val den = dx * ey - dy * ex; if (abs(den) < 1e-12) continue
                val t = (x1 * ey - y1 * ex) / den; val u = (x1 * dy - y1 * dx) / den
                if (t > 0 && u >= -1e-9 && u <= 1 + 1e-9 && t > best) best = t }
            out[k] = best.toFloat()
        }
        val mx = out.maxOrNull() ?: 1f; for (k in 0 until N) out[k] /= mx; return out
    }
    private fun regular(n: Int, rot: Double = -PI / 2, rx: Float = 1f, ry: Float = 1f): Pair<FloatArray, FloatArray> =
        FloatArray(n) { (rx * cos(rot + 2 * PI * it / n)).toFloat() } to FloatArray(n) { (ry * sin(rot + 2 * PI * it / n)).toFloat() }
    private fun star(n: Int, inner: Float, rot: Double = -PI / 2): Pair<FloatArray, FloatArray> =
        FloatArray(2 * n) { val r = if (it % 2 == 0) 1f else inner; (r * cos(rot + PI * it / n)).toFloat() } to
        FloatArray(2 * n) { val r = if (it % 2 == 0) 1f else inner; (r * sin(rot + PI * it / n)).toFloat() }
    /** Top half-circle (y from -1 to [base]) over a flat bottom at [bottom], small corner rounding [round]. */
    private fun arc(top: Float, bottom: Float, round: Float): FloatArray {
        val n = 14; val xs = FloatArray(n + 2); val ys = FloatArray(n + 2); val cy = top + 1f
        for (i in 0 until n) { val a = PI + PI * i / (n - 1); xs[i] = cos(a).toFloat(); ys[i] = (cy + sin(a)).toFloat() }
        xs[n] = 1f; ys[n] = bottom; xs[n + 1] = -1f; ys[n + 1] = bottom
        val my = (ys.minOrNull()!! + bottom) / 2; for (i in ys.indices) ys[i] -= my
        return polyProfile(xs, ys, round, 6)
    }
    private fun polar(f: (Double) -> Double): FloatArray { val o = FloatArray(N) { f(2 * PI * it / N).toFloat() }; val mx = o.maxOrNull() ?: 1f; for (i in o.indices) o[i] /= mx; return o }

    /** Unit radius profile of [name] (angle 0 = 12 o'clock, clockwise). */
    fun profile(name: String): FloatArray = synchronized(prof) { prof.getOrPut(name) { build(name) } }
    private fun build(name: String): FloatArray = when (name) {
        "circle" -> FloatArray(N) { 1f }
        "square" -> regular(4, -PI / 4).let { polyProfile(it.first, it.second, .6f) }
        "slanted" -> polyProfile(floatArrayOf(-.8f, .95f, .8f, -.95f), floatArrayOf(-.9f, -.9f, .9f, .9f), .5f)
        "arch" -> arc(-1f, 1f, .42f)
        "semicircle" -> arc(-.5f, .55f, .3f)
        "oval" -> polar { th -> 1.0 / sqrt((sin(th) / 1.0).pow(2) + (cos(th) / .72).pow(2)) }
        "pill" -> polyProfile(floatArrayOf(-1f, 1f, 1f, -1f), floatArrayOf(-.62f, -.62f, .62f, .62f), 1f, 18)
        "triangle" -> regular(3).let { polyProfile(it.first, it.second, .45f) }
        "arrow" -> polyProfile(floatArrayOf(0f, 1f, 0f, -1f), floatArrayOf(-1f, .8f, .35f, .8f), .45f)
        "fan" -> polyProfile(floatArrayOf(-1f, 1f, 1f, -1f), floatArrayOf(-1f, -1f, 1f, 1f), .3f).let { b -> val c = FloatArray(N) { 1f }; FloatArray(N) { k -> if (k < N / 4 || k > N / 2 + N / 4) c[k] * .98f else b[k] } }
        "diamond" -> regular(4).let { polyProfile(it.first, it.second, .4f) }
        "clamshell" -> regular(6, 0.0, 1f, .82f).let { polyProfile(it.first, it.second, .55f) }
        "pentagon" -> regular(5).let { polyProfile(it.first, it.second, .45f) }
        "gem" -> polyProfile(floatArrayOf(0f, .78f, .95f, .4f, -.4f, -.95f, -.78f), floatArrayOf(-1f, -.62f, .1f, .9f, .9f, .1f, -.62f), .5f)
        "verysunny" -> star(8, .78f).let { polyProfile(it.first, it.second, .55f) }
        "sunny" -> star(8, .86f).let { polyProfile(it.first, it.second, .65f) }
        "cookie4" -> polar { th -> 1 - .12 * (.5 - .5 * cos(4 * th)) }
        "cookie6" -> polar { th -> 1 - .11 * (.5 - .5 * cos(6 * th)) }
        "cookie7" -> polar { th -> 1 - .10 * (.5 - .5 * cos(7 * th)) }
        "cookie9" -> polar { th -> 1 - .09 * (.5 - .5 * cos(9 * th)) }
        "cookie12" -> polar { th -> 1 - .075 * (.5 - .5 * cos(12 * th)) }
        "ghostish" -> polar { th -> val c = cos(th); if (c < 0) 1.0 - .07 * (.5 - .5 * cos(6 * th)) else 1.0 }
        "clover4" -> polar { th -> 1 - .32 * (.5 - .5 * cos(4 * th + PI / 4 * 4)).pow(1.6) }
        "clover8" -> polar { th -> 1 - .2 * (.5 - .5 * cos(8 * th)).pow(1.4) }
        "burst" -> star(12, .76f).let { polyProfile(it.first, it.second, .3f) }
        "softburst" -> star(10, .78f).let { polyProfile(it.first, it.second, .75f) }
        "boom" -> star(15, .66f).let { polyProfile(it.first, it.second, .25f) }
        "softboom" -> star(16, .74f).let { polyProfile(it.first, it.second, .8f) }
        "flower" -> polar { th -> .78 + .22 * abs(cos(4 * th)).pow(.7) }
        "puffy" -> polar { th -> .86 + .14 * abs(cos(3 * th + PI / 2 * 3)).pow(.5) }
        "puffydiamond" -> polar { th -> val d = 1.0 / (abs(cos(th)) + abs(sin(th))).pow(.85); d * (.9 + .1 * abs(cos(4 * th + PI / 4 * 4)).pow(.5)) }
        "pixelcircle" -> regular(16, -PI / 2 + PI / 16).let { polyProfile(it.first, it.second, .15f) }
        "heart" -> run { val m = 96; val xs = FloatArray(m); val ys = FloatArray(m); for (i in 0 until m) { val t = 2 * PI * i / m; xs[i] = (16 * sin(t).pow(3) / 17).toFloat(); ys[i] = (-(13 * cos(t) - 5 * cos(2 * t) - 2 * cos(3 * t) - cos(4 * t)) / 17 + .12).toFloat() }; fromOutline(xs, ys) }
        "bun" -> polar { th -> 1.0 / sqrt((sin(th) / 1.0).pow(2) + (cos(th) / .84).pow(2)) * (1 - .05 * (.5 + .5 * cos(2 * th))) }
        else -> FloatArray(N) { 1f }
    }

    /** Path of shape [name] at (cx, cy), outer radius [r], rotated [rotDeg]. */
    fun path(name: String, cx: Float, cy: Float, r: Float, rotDeg: Float = 0f) = fromProfile(profile(name), cx, cy, r, rotDeg)
    /** Shape morph: [t] 0 → [a], 1 → [b] (per-angle radius interpolation; t may overshoot slightly with an expressive spring). */
    fun morph(a: String, b: String, t: Float, cx: Float, cy: Float, r: Float, rotDeg: Float = 0f): Path2 {
        val pa = profile(a); val pb = profile(b); val k = t.coerceIn(-.15f, 1.15f)
        return fromProfile(FloatArray(N) { (pa[it] + (pb[it] - pa[it]) * k).coerceAtLeast(.05f) }, cx, cy, r, rotDeg)
    }
    private fun fromProfile(pr: FloatArray, cx: Float, cy: Float, r: Float, rotDeg: Float): Path2 {
        val p = Path2(); val rot = Math.toRadians(rotDeg.toDouble()) - PI / 2
        // smooth outline: Catmull-Rom through the profile samples, emitted as quadratic segments through midpoints
        fun pt(i: Int): FloatArray { val k = (i % N + N) % N; val a = rot + 2 * PI * k / N; return floatArrayOf(cx + (r * pr[k] * cos(a)).toFloat(), cy + (r * pr[k] * sin(a)).toFloat()) }
        val p0 = pt(0); val p1 = pt(1); p.moveTo((p0[0] + p1[0]) / 2, (p0[1] + p1[1]) / 2)
        for (i in 1..N) { val c = pt(i); val nx = pt(i + 1); p.quadTo(c[0], c[1], (c[0] + nx[0]) / 2, (c[1] + nx[1]) / 2) }
        return p.close()
    }

    // ---- back-compat helpers (v13 call sites)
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
    fun cookie(cx: Float, cy: Float, r: Float) = path("cookie9", cx, cy, r)
    fun scallop(cx: Float, cy: Float, r: Float) = path("cookie12", cx, cy, r)
    fun clover(cx: Float, cy: Float, r: Float) = path("clover4", cx, cy, r)
    fun burst(cx: Float, cy: Float, r: Float) = path("softburst", cx, cy, r)
    fun sunny(cx: Float, cy: Float, r: Float) = path("sunny", cx, cy, r)
    fun squircle(cx: Float, cy: Float, r: Float) = path("square", cx, cy, r)
    /** Cached path for a static shape (the backend keeps its native path across frames). */
    private val pc = HashMap<String, Path2>()
    fun cached(name: String, cx: Float, cy: Float, r: Float, rotDeg: Float = 0f): Path2 { val k = "$name|$cx|$cy|$r|$rotDeg"
        return synchronized(pc) { if (pc.size > 400) pc.clear(); pc.getOrPut(k) { path(name, cx, cy, r, rotDeg) } } }
}
