package ir.nojum.calendar.gfx.ui

/**
 * 13.2.2 — ONE colour scheme for every Nojum notification (date card, alerts, status items, previews).
 *
 * Root causes it replaces (owner report: «در حالت شب رنگ اعلان‌ها خراب می‌شود»; «رنگ‌ها خوب نیست»):
 *  - the picture renderers took their accent from [Theme.accent], which follows the APP's own light/dark setting (M3.c → Theme.light),
 *    and mixed it with white/black by hand; each alert type had its own hue (green pill, purple / teal bars, red holiday, grey header).
 *  - text colours were fixed pairs checked against ONE assumed shade colour only.
 *
 * Now: an M3 tonal scheme ([M3.scheme]) chosen by the SYSTEM night mode only (`dark` is always the system's notification mode,
 * never the app setting), seeded by the app accent (user seed / wallpaper dynamic colour / default seed). Roles:
 *  onSurface (tone 10 / 90) primary text · onSurfaceVariant (30 / 80) secondary text · primary (40 / 80) the one accent for highlights,
 *  icons, bars and the big day number · primaryContainer (90 / 30) + onPrimaryContainer (10 / 90) the current-prayer pill ·
 *  error (40 / 80) the holiday date only. Every text role is checked (and, if needed, pushed) to ≥ 4.5:1 against EVERY reference
 *  notification background of that mode ([bgs]: AOSP, One UI, MIUI, AMOLED black and translucent shades), not one guessed colour.
 */
object NotifInk {
    /** Reference notification backgrounds of the light shade (white, AOSP/M3 light surfaces, One UI light grey, translucent light). */
    val LIGHT_BGS = intArrayOf(0xFFFFFFFF.toInt(), 0xFFFAF9FD.toInt(), 0xFFF7F6FB.toInt(), 0xFFF2F2F2.toInt(), 0xFFEEEEF3.toInt(), 0xFFE6E6EB.toInt())
    /** Reference notification backgrounds of the dark shade (AMOLED black, M3 dark surfaces, One UI dark, translucent dark). */
    val DARK_BGS = intArrayOf(0xFF000000.toInt(), 0xFF121212.toInt(), 0xFF1B1B1F.toInt(), 0xFF1E1E24.toInt(), 0xFF252529.toInt(), 0xFF2A2A30.toInt(), 0xFF303036.toInt(), 0xFF3A3A40.toInt())
    fun bgs(dark: Boolean): IntArray = if (dark) DARK_BGS else LIGHT_BGS
    /** The card colour the in-app previews draw behind the body (one of [bgs]). */
    fun refBg(dark: Boolean): Int = if (dark) 0xFF2A2A30.toInt() else 0xFFF7F6FB.toInt()
    const val TEXT_MIN = 4.5
    const val SECONDARY_MIN = 4.5   // the header / secondary lines must be clearly readable too (owner: «خیلی کم‌رنگ»)

    class Ink(val dark: Boolean, val bg: Int, val onSurface: Int, val onSurfaceVariant: Int, val primary: Int, val onPrimary: Int,
              val primaryContainer: Int, val onPrimaryContainer: Int, val error: Int, val outline: Int) {
        /** Hairlines / «|» separators: decorative, outline tone at partial alpha. */
        val separator: Int get() = C.withA(outline, 0x99)
    }

    private fun opaque(c: Int) = if (c == Theme.ON_WHITE) -1 else c or (0xFF shl 24)
    fun minContrast(fg: Int, bgs: IntArray): Double = bgs.minOf { C.contrast(opaque(fg), it or (0xFF shl 24)) }
    /** Moves [c] towards white (dark) / black (light) in small steps until it reaches [need] against every colour of [bgs]. */
    fun ensure(c0: Int, bgs: IntArray, need: Double, dark: Boolean): Int {
        val o = opaque(c0); if (minContrast(o, bgs) >= need) return o
        val target = if (dark) -1 else 0xFF000000.toInt(); var t = 0f; var c = o
        while (t < 1f && minContrast(c, bgs) < need) { t += 0.03f; c = C.mix(o, target, t) or (0xFF shl 24) }
        return c
    }

    /** Palette of [seed] as M3 does for primary (its hue, chroma 48…72). */
    private fun tonal(seed: Int): M3.Tonal { val hc = M3.hueChroma(seed); return M3.Tonal(hc[0], maxOf(hc[1], 48.0).coerceAtMost(72.0)) }

    /**
     * The scheme for the SYSTEM notification mode [dark]. [seed] 0 = the app accent (M3 scheme: user seed, wallpaper or default);
     * a non-zero seed (a per-type colour the user picked on purpose) is turned into tones of its own hue, never used raw.
     * [bgs] = the backgrounds the text must be readable on (default: every reference shade of that mode; a colorized card passes its own).
     */
    fun of(dark: Boolean, seed: Int = 0, bgs: IntArray = bgs(dark)): Ink {
        val m = M3.scheme(!dark)
        val p = if (seed != 0) tonal(seed) else m.p
        fun t(pl: M3.Tonal, light: Int, dk: Int) = opaque(pl.t(if (dark) dk else light))
        val primary = ensure(t(p, 40, 80), bgs, TEXT_MIN, dark)
        val onSurface = ensure(opaque(m.onSurface), bgs, 7.0, dark)
        val onSurfaceVariant = ensure(opaque(m.onSurfaceVariant), bgs, SECONDARY_MIN, dark)
        val pc = t(p, 90, 30); val opc = ensure(t(p, 10, 90), intArrayOf(pc), 7.0, dark)
        val error = ensure(t(m.e, 40, 80), bgs, TEXT_MIN, dark)
        val onPrimary = ensure(t(p, 100, 20), intArrayOf(primary), TEXT_MIN, !dark)
        return Ink(dark, bgs.first(), onSurface, onSurfaceVariant, primary, onPrimary, pc, opc, error, opaque(m.outline))
    }

    /** Changes whenever the scheme changes (accent, dynamic colour, contrast) — part of every notification signature. */
    fun sig(): String { val l = of(false); val d = of(true)
        return listOf(l.primary, l.onSurface, l.onSurfaceVariant, l.primaryContainer, d.primary, d.onSurface, d.primaryContainer).joinToString(",") { Integer.toHexString(it) } }
}
