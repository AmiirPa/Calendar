package ir.nojum.calendar.gfx.ui

import kotlin.math.min

/**
 * v12 (items 6, 33, 86): ONE per-widget style shared by every Nojum widget (the 12 v9 designs and the 8 original ones).
 * Keys live under "widget.*" and are stored per widget id as "wcfg.<id>.*" by the configuration screen (see WidgetKV).
 *  widget.bg      background on/off           widget.alpha   background opacity 0…100
 *  widget.colors  0 match phone · 1 light · 2 dark · 3 indigo · 4 custom      widget.custom  custom background colour
 *  widget.shape   0 square · 1 mixed (asymmetric) · 2 rounded · 3 very rounded · 4 capsule
 *  widget.font    0 app font · 1 Vazirmatn · 2 Scheherazade (naskh) · 3 phone font
 *  widget.tsize   0 small · 1 normal · 2 large · 3 extra large      widget.align 0 right · 1 centre · 2 left
 *  widget.glass   0 flat · 1 glass sheen       widget.tap 0 app · 1 month · 2 prayer times · 3 nothing
 */
object WStyle {
    /** Phone night mode at render time (set by the Android widget host before painting). */
    @JvmStatic @Volatile var sysNight = false
    val COLORS = listOf("مطابق گوشی", "روشن", "تیره", "نیلی", "سفارشی")
    val SHAPES = listOf("مربع", "ترکیبی", "گرد", "خیلی گرد", "کپسولی")
    val FONTS = listOf("فونت برنامه", "وزیرمتن", "نسخ (شهرزاد)", "فونت گوشی")
    val SIZES = listOf("کوچک", "معمولی", "بزرگ", "خیلی بزرگ")
    val ALIGNS = listOf("راست", "وسط", "چپ")
    val TAPS = listOf("باز کردن برنامه", "تقویم ماه", "اوقات شرعی", "هیچ")
    val SWATCHES = intArrayOf(0xFF3446B4.toInt(), 0xFF1E9BE0.toInt(), 0xFF00897B.toInt(), 0xFF2E7D32.toInt(), 0xFFF9A825.toInt(), 0xFFEF6C00.toInt(),
        0xFFC62828.toInt(), 0xFFAD1457.toInt(), 0xFF6A1B9A.toInt(), 0xFF37474F.toInt(), 0xFF000000.toInt(), 0xFFFFFFFF.toInt())

    fun bg(s: Settings) = s.kv.bool("widget.bg", true)
    fun alpha(s: Settings) = s.kv.int("widget.alpha", 92).coerceIn(0, 100) / 100f
    /** Default colours keep each family's previous look: v9 designs follow the old global scheme, the original ones the phone. */
    /** v13.1: «مطابق گوشی» (dynamic colours + system dark/light) is the default for every widget; an explicit older v9 scheme is kept. */
    fun colors(s: Settings, v9: Boolean = false): Int = s.kv.int("widget.colors", if (v9) when (s.kv.int("w9.scheme", -1)) { 0 -> 1; 1 -> 2; 2 -> 3; else -> 0 } else 0)
    /** Launcher's widget corner radius (dp) on Android 12+ (system_app_widget_background_radius); 0 = unknown → the shape's own radius. */
    @JvmStatic @Volatile var sysRadius = 0f
    /** 13.2.1: system_app_widget_inner_radius on Android 12+ (0 = not known: [innerR] derives it from the outer radius, M3: outer − padding). */
    @JvmStatic @Volatile var sysInner = 0f
    /** M3 widget inner corner for content cards/badges of height [h]: the system inner radius on 12+, else outer (28 dp fallback) − 8 dp padding. */
    fun innerR(h: Float): Float = minOf(h / 2, if (sysInner > 0f) sysInner else maxOf(8f, (if (sysRadius > 0f) sysRadius else 28f) - 8f))
    fun custom(s: Settings) = s.kv.int("widget.custom", SWATCHES[0])
    fun shape(s: Settings, def: Int = 2) = s.kv.int("widget.shape", def).coerceIn(0, 4)
    fun font(s: Settings) = s.kv.int("widget.font", 0).coerceIn(0, 3)
    fun glass(s: Settings) = s.kv.int("widget.glass", 1) >= 1
    fun lum(c: Int): Double = C.lum(c or 0xFF000000.toInt())
    /** Light (dark text) or dark (light text) content for this widget. */
    fun isLight(s: Settings, v9: Boolean = false): Boolean = when (colors(s, v9)) {
        0 -> !sysNight; 1 -> true; 2 -> false; 3 -> false; else -> lum(custom(s)) > .45 }
    /** Background base colour (opaque) for the colour mode. */
    fun base(s: Settings, v9: Boolean = false): Int = when (colors(s, v9)) {
        0 -> if (sysNight) Theme.dynamicPalette?.getOrNull(3)?.let { C.mix(it, 0xFF101218.toInt(), .55f) } ?: 0xFF1B1D2B.toInt()
             else Theme.dynamicPalette?.getOrNull(1)?.let { C.mix(it, -1, .86f) } ?: 0xFFFFFFFF.toInt()
        1 -> 0xFFFFFFFF.toInt(); 2 -> 0xFF1B1D2B.toInt(); 3 -> 0xFF3446B4.toInt(); else -> custom(s) or 0xFF000000.toInt() }
    /** Corner radii (top-right, top-left, bottom-left, bottom-right) for the shape — RTL-first naming, symmetric where it matters. */
    fun radii(shape: Int, w: Float, h: Float): FloatArray { val m = min(w, h) / 2
        return when (shape) { 0 -> floatArrayOf(4f, 4f, 4f, 4f); 1 -> floatArrayOf(min(30f, m), 8f, min(30f, m), 8f); 2 -> FloatArray(4) { if (sysRadius > 0f) min(sysRadius, m) else min(28f, m) }   // 13.2.1: M3 fallback 28 dp below Android 12
            3 -> FloatArray(4) { min(30f, m) }; else -> FloatArray(4) { m } } }
    fun path(x: Float, y: Float, w: Float, h: Float, r: FloatArray): Path2 { val (tr, tl, bl, br) = r.toList()
        return Path2().moveTo(x + tl, y).lineTo(x + w - tr, y).quadTo(x + w, y, x + w, y + tr).lineTo(x + w, y + h - br).quadTo(x + w, y + h, x + w - br, y + h)
            .lineTo(x + bl, y + h).quadTo(x, y + h, x, y + h - bl).lineTo(x, y + tl).quadTo(x, y, x + tl, y).close() }
    /** Draws the widget background (nothing when the background is off). */
    fun frame(g: G2, w: Float, h: Float, s: Settings, v9: Boolean = false, defShape: Int = 2) {
        if (!bg(s)) return
        val a = alpha(s); val b = base(s, v9); val r = radii(shape(s, defShape), w, h); val p = path(0f, 0f, w, h, r); val light = isLight(s, v9)
        g.fillPath(p, C.a(b, a))
        if (glass(s) && a > .05f) { g.save(); g.clipPath(p); g.gradRRect(0f, 0f, w, h * .55f, 0f, 0f, 0f, 0f, h * .55f, intArrayOf(C.a(-1, (if (light) .25f else .08f) * a), 0x00FFFFFF)); g.restore() }
        g.strokePath(p, 1f, if (light) C.a(0xFF1A1D3D.toInt(), .08f * a + .02f) else C.a(-1, .14f * a + .02f))
    }
    /** Runs [block] with the app theme switched to this widget's light/dark content colours. */
    fun <T> themed(s: Settings, v9: Boolean = false, block: () -> T): T = Theme.withLight(isLight(s, v9), block)
}
