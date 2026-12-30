package ir.nojum.calendar.gfx.ui

/**
 * Platform-neutral 2D drawing surface used by the whole custom UI toolkit.
 * Pure Kotlin (no android.*) so every screen can be rendered on the JVM to PNG (java.awt backend)
 * and on Android (android.graphics.Canvas backend, see app/AndroidG2.kt).
 *
 * Units: the toolkit draws in "dp" — the root applies scale(px/dp) once. Colours are 0xAARRGGBB.
 * Text is laid out with the active app font (Vazirmatn or the user's custom font); Persian is shaped
 * and laid out right-to-left by the platform. Text y is the BASELINE-centred line middle (vertical centre).
 */
interface G2 {
    val width: Float
    val height: Float

    fun rect(x: Float, y: Float, w: Float, h: Float, color: Int)
    fun rrect(x: Float, y: Float, w: Float, h: Float, r: Float, color: Int)
    fun strokeRRect(x: Float, y: Float, w: Float, h: Float, r: Float, sw: Float, color: Int)
    /** Linear gradient fill of a rounded rect, gradient from (x0,y0) to (x1,y1) with evenly spaced [colors] (or [stops]). */
    fun gradRRect(x: Float, y: Float, w: Float, h: Float, r: Float, x0: Float, y0: Float, x1: Float, y1: Float, colors: IntArray, stops: FloatArray? = null)
    /** Linear-gradient stroke (used for glass card borders). */
    fun gradStrokeRRect(x: Float, y: Float, w: Float, h: Float, r: Float, sw: Float, x0: Float, y0: Float, x1: Float, y1: Float, colors: IntArray)
    /** Radial gradient filled circle centred at (cx,cy). */
    fun radial(cx: Float, cy: Float, r: Float, colors: IntArray, stops: FloatArray? = null)
    /** Soft drop shadow / outer glow behind a rounded rect. */
    fun shadowRRect(x: Float, y: Float, w: Float, h: Float, r: Float, blur: Float, color: Int, dy: Float = 0f)
    fun circle(cx: Float, cy: Float, r: Float, color: Int)
    fun strokeCircle(cx: Float, cy: Float, r: Float, sw: Float, color: Int)
    /** Stroked arc, angles in degrees, 0 = 3 o'clock, clockwise. */
    fun strokeArc(cx: Float, cy: Float, r: Float, startDeg: Float, sweepDeg: Float, sw: Float, color: Int, round: Boolean = true)
    fun line(x1: Float, y1: Float, x2: Float, y2: Float, sw: Float, color: Int, round: Boolean = true)
    fun fillPath(p: Path2, color: Int)
    fun strokePath(p: Path2, sw: Float, color: Int)

    /** align: -1 left, 0 centre, 1 right; weight 0 regular, 1 bold, 2 black. */
    fun text(s: String, x: Float, y: Float, size: Float, color: Int, align: Int = 0, weight: Int = 0)
    fun textWidth(s: String, size: Float, weight: Int = 0): Float
    /** Text with a soft glow halo (gold numerals etc.). */
    fun glowText(s: String, x: Float, y: Float, size: Float, color: Int, glow: Int, radius: Float, align: Int = 0, weight: Int = 2)
    /** Arabic with diacritics coloured separately in a single shaping pass (Android: spans). Fallback: plain text. */
    fun tashkeel(s: String, x: Float, y: Float, size: Float, color: Int, harakat: Int, align: Int = 1, weight: Int = 10) = text(s, x, y, size, color, align, weight)
    /**
     * v9: ONE shaped, word-wrapped paragraph (Android: StaticLayout/Minikin; desktop: LineBreakMeasurer). Diacritics/waqf marks
     * are coloured with spans on the same run — never split or positioned per word. Top-left at (x, y), wrapped to [width].
     * Returns the block height; draws only when [draw]. lineMult ≈ 2.0 for Uthmani script (stacked marks).
     */
    fun textBlock(s: String, x: Float, y: Float, width: Float, size: Float, color: Int, harakat: Int, weight: Int, lineMult: Float, align: Int = 1, draw: Boolean = true): Float {
        val lines = wrap(s, width, size, weight); val lh = Theme.ts(size) * lineMult
        if (draw) { var cy = y + lh / 2; for (l in lines) { text(l, if (align == 1) x + width else if (align == 0) x + width / 2 else x, cy, size, color, align, weight); cy += lh } }
        return lines.size * lh
    }

    /** Draws an image asset (path relative to assets/, e.g. "tex/moon.webp"), optionally clipped to a circle. */
    fun image(asset: String, x: Float, y: Float, w: Float, h: Float, alpha: Float = 1f, circle: Boolean = false)
    /** Remote image (downloaded once in the background, cached); false while not available. */
    fun netImage(url: String, x: Float, y: Float, w: Float, h: Float, radius: Float = 0f): Boolean = false
    /** Equirectangular texture rendered as a lit sphere (2D thumbnail of a planet): lightDeg = direction of sunlight
     *  in screen plane (0 = from right), phase = 0 fully dark .. 1 fully lit. Implemented by the backends with a cache. */
    fun planet(asset: String, cx: Float, cy: Float, r: Float, lightDeg: Float, phase: Float, rotDeg: Float = 0f)

    /** v13: an ARGB pixel buffer [pw]×[ph] produced OFF the UI thread (photoreal globes, Globe.kt) and drawn scaled into (x, y, w, h).
     *  [produce] runs once per [key] on a worker; until it is ready the last finished buffer with the same key prefix (text before
     *  the first '|') is shown, else nothing. Returns true when something was drawn. Backends without support draw nothing. */
    fun async(key: String, pw: Int, ph: Int, x: Float, y: Float, w: Float, h: Float, alpha: Float = 1f, produce: () -> IntArray?): Boolean = false

    /** Draws [draw] into a cached offscreen layer of size w×h (dp) keyed by [key]; redrawn only when key changes. */
    fun cached(key: String, x: Float, y: Float, w: Float, h: Float, draw: (G2) -> Unit)

    /** false when the rect (local coords) is entirely outside the current clip: callers skip drawing it (scroll culling). */
    fun visible(x: Float, y: Float, w: Float, h: Float): Boolean = true
    /** Horizontal bounds (local coords) single-line text must stay inside; text that would cross them is shrunk, then ellipsized. */
    fun setFit(l: Float, r: Float) {}

    fun save()
    fun restore()
    fun translate(dx: Float, dy: Float)
    fun scale(sx: Float, sy: Float)
    fun rotate(deg: Float)
    fun clipRect(x: Float, y: Float, w: Float, h: Float)
    fun clipRRect(x: Float, y: Float, w: Float, h: Float, r: Float)
    /** v12: clip to an arbitrary path (hourglass bulbs etc.). */
    fun clipPath(p: Path2) {}
    /** Multiplies the alpha of everything drawn until restore() (used for fades). */
    fun alphaLayer(a: Float)
}

/** Minimal path recording shared by both backends. */
class Path2 {
    val ops = ArrayList<Float>() // opcode, args...
    /** v12.0.11 (item 40a): backend path cache for long-lived shapes (petal, leaf, icons): built once, re-used every frame. */
    @JvmField var native: Any? = null; @JvmField var nativeN = -1; @JvmField var uses = 0
    fun moveTo(x: Float, y: Float) = apply { ops += 0f; ops += x; ops += y }
    fun lineTo(x: Float, y: Float) = apply { ops += 1f; ops += x; ops += y }
    fun quadTo(cx: Float, cy: Float, x: Float, y: Float) = apply { ops += 2f; ops += cx; ops += cy; ops += x; ops += y }
    fun cubicTo(c1x: Float, c1y: Float, c2x: Float, c2y: Float, x: Float, y: Float) = apply { ops += 3f; ops += c1x; ops += c1y; ops += c2x; ops += c2y; ops += x; ops += y }
    fun close() = apply { ops += 4f }
    /** Replays the path into a backend. */
    inline fun replay(m: (Float, Float) -> Unit, l: (Float, Float) -> Unit, q: (Float, Float, Float, Float) -> Unit,
                      c: (Float, Float, Float, Float, Float, Float) -> Unit, z: () -> Unit) {
        var i = 0
        while (i < ops.size) {
            when (ops[i].toInt()) {
                0 -> { m(ops[i + 1], ops[i + 2]); i += 3 }
                1 -> { l(ops[i + 1], ops[i + 2]); i += 3 }
                2 -> { q(ops[i + 1], ops[i + 2], ops[i + 3], ops[i + 4]); i += 5 }
                3 -> { c(ops[i + 1], ops[i + 2], ops[i + 3], ops[i + 4], ops[i + 5], ops[i + 6]); i += 7 }
                else -> { z(); i += 1 }
            }
        }
    }
}

object C {
    fun a(c: Int, a: Float): Int = (((c ushr 24) * a).toInt().coerceIn(0, 255) shl 24) or (c and 0xFFFFFF)
    fun withA(c: Int, a: Int): Int = (a.coerceIn(0, 255) shl 24) or (c and 0xFFFFFF)
    fun mix(a: Int, b: Int, t: Float): Int {
        fun ch(s: Int) = (((a shr s) and 255) + ((((b shr s) and 255) - ((a shr s) and 255)) * t)).toInt().coerceIn(0, 255)
        return (ch(24) shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }
    fun rgb(r: Int, g: Int, b: Int) = (255 shl 24) or (r shl 16) or (g shl 8) or b
    /** HSV (h 0..360, s,v 0..1) to ARGB. */
    fun hsv(h: Float, s: Float, v: Float): Int {
        val hh = ((h % 360f) + 360f) % 360f / 60f; val i = hh.toInt(); val f = hh - i
        val p = v * (1 - s); val q = v * (1 - s * f); val t = v * (1 - s * (1 - f))
        val (r, g, b) = when (i) { 0 -> Triple(v, t, p); 1 -> Triple(q, v, p); 2 -> Triple(p, v, t); 3 -> Triple(p, q, v); 4 -> Triple(t, p, v); else -> Triple(v, p, q) }
        return rgb((r * 255).toInt(), (g * 255).toInt(), (b * 255).toInt())
    }
    fun hue(c: Int): Float {
        val r = ((c shr 16) and 255) / 255f; val g = ((c shr 8) and 255) / 255f; val b = (c and 255) / 255f
        val mx = maxOf(r, g, b); val mn = minOf(r, g, b); val d = mx - mn
        if (d < 1e-6f) return 0f
        val h = when (mx) { r -> ((g - b) / d) % 6f; g -> (b - r) / d + 2f; else -> (r - g) / d + 4f }
        return ((h * 60f) + 360f) % 360f
    }
    /** WCAG 2.x relative luminance of an opaque colour. */
    fun lum(c: Int): Double { fun l(v: Int): Double { val x = v / 255.0; return if (x <= 0.03928) x / 12.92 else Math.pow((x + 0.055) / 1.055, 2.4) }
        return 0.2126 * l((c shr 16) and 255) + 0.7152 * l((c shr 8) and 255) + 0.0722 * l(c and 255) }
    /** WCAG contrast ratio of fg (alpha-composited over bg) against bg. */
    fun contrast(fg: Int, bg: Int): Double { val f = mix(bg or (0xFF shl 24), fg or (0xFF shl 24), (fg ushr 24) / 255f); val a = lum(f); val b = lum(bg); return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05) }
    /** Moves fg towards white (dark bg) or black (light bg) until it reaches [ratio] against bg; keeps the hue as long as possible. */
    fun ensureContrast(fg: Int, bg: Int, ratio: Double): Int {
        val o = fg or (0xFF shl 24); if (contrast(o, bg) >= ratio) return o
        val target = if (lum(bg) < 0.18) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
        var t = 0f; var c = o; while (t < 1f && contrast(c, bg) < ratio) { t += 0.04f; c = mix(o, target, t) }
        return c
    }
}

/** Persian digits and small text helpers. */
object Fa {
    private const val FD = "۰۱۲۳۴۵۶۷۸۹"
    /** The UI's digit setting (Settings.persianDigits, set by Theme.load): false = Latin digits everywhere. */
    @Volatile private var appPersian = true
    /** app #10: a background render (date notification, widgets, a widget's own «digits» option) runs with its own digit style on
     *  ITS thread only ([withDigits]); the UI thread keeps reading the app setting, so it never flips mid-frame (the old code swapped
     *  this global and asked the UI to redraw afterwards). */
    private val threadPersian = ThreadLocal<Boolean?>()
    /** perf: number of [withDigits] scopes open on any thread — 0 (the normal case while the UI draws) skips the ThreadLocal lookup
     *  that would otherwise run for every drawn string */
    private val scopes = java.util.concurrent.atomic.AtomicInteger(0)
    /** Digit style in effect on the calling thread. Assigning sets the app-wide (UI) setting. */
    @JvmStatic var persian: Boolean
        get() = if (scopes.get() == 0) appPersian else threadPersian.get() ?: appPersian
        set(v) { appPersian = v }
    /** Runs [block] with digit style [p] on this thread only (nests; restores the previous per-thread value). */
    @JvmStatic fun <T> withDigits(p: Boolean, block: () -> T): T {
        val prev = threadPersian.get(); threadPersian.set(p); scopes.incrementAndGet()
        try { return block() } finally { threadPersian.set(prev); scopes.decrementAndGet() }
    }
    fun d(s: String): String { if (!persian) return s; val sb = StringBuilder(s.length); for (ch in s) sb.append(if (ch in '0'..'9') FD[ch - '0'] else ch); return sb.toString() }
    /**
     * Normalises stray digits in any drawn string so the whole app follows the digit setting:
     * Persian on → ASCII digits not glued to Latin letters become Persian; off → Persian/Arabic-Indic digits become ASCII.
     * Quran faces (weight ≥ 10) are left untouched.
     */
    private class Lru : LinkedHashMap<String, String>(256, .75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<String, String>?) = size > 600 }
    /** one memo per digit style, so a worker rendering Latin digits never clears (or pollutes) the UI's Persian memo */
    private val cacheFa = Lru(); private val cacheEn = Lru()
    /** Digits + v9 bidi isolation, memoised (called for every drawn string). */
    fun norm(s: String, weight: Int = 0): String {
        if (weight >= 10 || s.isEmpty()) return s
        val p = persian; val cache = if (p) cacheFa else cacheEn
        synchronized(cache) { cache[s]?.let { return it } }
        val r = Bidi.isolate(norm0(s))
        synchronized(cache) { cache[s] = r }
        return r
    }
    private fun norm0(s: String, weight: Int = 0): String {
        if (weight >= 10 || s.isEmpty()) return s
        var has = false
        for (ch in s) if (ch in '0'..'9' || ch in '۰'..'۹' || ch in '٠'..'٩') { has = true; break }
        if (!has) return s
        val sb = StringBuilder(s.length)
        if (persian) {
            // v9: a middle dot next to Persian digits reads as a Persian zero (۰) → use a bullet separator instead
            if (s.indexOf('·') >= 0) return norm0(s.replace('·', '•'), weight)
            // v12.0.6: URLs / domains / paths keep (and get back) Latin digits — «gowharin.ir/gowhar/100011281», never «۱۰۰۰۱۱۲۸۱»
            val inUrl = urlMask(s)
            for (i in s.indices) { val ch = s[i]
                if (inUrl != null && inUrl[i]) { sb.append(when (ch) { in '۰'..'۹' -> '0' + (ch - '۰'); in '٠'..'٩' -> '0' + (ch - '٠'); else -> ch }); continue }
                if (ch in '0'..'9') {
                    var j = i - 1; while (j >= 0 && s[j] in '0'..'9') j--
                    var k = i + 1; while (k < s.length && (s[k] in '0'..'9')) k++
                    val latinPrev = j >= 0 && (s[j] in 'A'..'Z' || s[j] in 'a'..'z' || s[j] == '\u2060' || s[j] == '/' && s.contains("://"))   // v12.0.11: U+2060 marks «keep Latin digits» (e.g. «English 123»)
                    val latinNext = k < s.length && (s[k] in 'A'..'Z' || s[k] in 'a'..'z')
                    sb.append(if (latinPrev || latinNext || latinRun(s, j, k)) ch else FD[ch - '0'])
                } else sb.append(ch) }
        } else for (ch in s) sb.append(when (ch) { in '۰'..'۹' -> '0' + (ch - '۰'); in '٠'..'٩' -> '0' + (ch - '٠'); '٫' -> '.'; '٬' -> ','; else -> ch })
        return sb.toString()
    }
    /** v13.1.7: a number inside an English phrase keeps Latin digits («CC BY 4.0», «Open-Meteo.com (CC BY 4.0)»): the nearest letter
     *  before it (past spaces, digits and . , : -) is Latin, and after it there is no letter before the phrase ends (end of text,
     *  «)», «·», «•», «،», «؛») or the next letter is Latin too. */
    private fun latinRun(s: String, j0: Int, k0: Int): Boolean {
        fun skip(c: Char) = c == ' ' || c == '.' || c == ',' || c == ':' || c == '-' || c in '0'..'9' || c == '\u00A0'
        var j = j0; while (j >= 0 && skip(s[j])) j--
        if (j < 0 || !(s[j] in 'A'..'Z' || s[j] in 'a'..'z')) return false
        var k = k0; while (k < s.length && skip(s[k])) k++
        if (k >= s.length) return true
        val c = s[k]; return c == ')' || c == '·' || c == '•' || c == '،' || c == '؛' || c == '/' || c in 'A'..'Z' || c in 'a'..'z'
    }
    /** v12.0.6: URL-like spans (scheme://…, www.…, or host.tld[/path]) — their digits are never localised. */
    private val URL = Regex("(?:https?://|www\\.)[^\\s«»()،؛\"']+|[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)*\\.(?:ir|org|com|net|gov|edu|int|info|io|app|de|uk|fr|eu|us|ca|au|jp|in)(?![A-Za-z])(?:[/?#][^\\s«»()،؛\"']*)?")
    fun urlMask(s: String): BooleanArray? {
        if (s.indexOf('.') < 0 && s.indexOf("://") < 0) return null
        var m: BooleanArray? = null
        for (r in URL.findAll(s)) { val a = m ?: BooleanArray(s.length).also { m = it }; for (i in r.range) a[i] = true }
        return m
    }
    /** Latin digits inside URL spans of [s] (for strings drawn outside the canvas: TextViews, clipboard, share text). */
    fun urlLatin(s: String): String { val m = urlMask(s) ?: return s; val sb = StringBuilder(s.length)
        for (i in s.indices) { val ch = s[i]; sb.append(if (m[i]) when (ch) { in '۰'..'۹' -> '0' + (ch - '۰'); in '٠'..'٩' -> '0' + (ch - '٠'); else -> ch } else ch) }
        return sb.toString() }
    fun d(n: Int) = d(n.toString())
    fun d(n: Long) = d(n.toString())
    fun two(n: Int) = d(n.toString().padStart(2, '0'))
    fun time(h: Int, m: Int) = two(h) + ":" + two(m)
    val weekdays = arrayOf("شنبه", "یک‌شنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنج‌شنبه", "جمعه")
    val months = arrayOf("فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور", "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند")
    val gMonths = arrayOf("ژانویه", "فوریه", "مارس", "آوریل", "مه", "ژوئن", "ژوئیه", "اوت", "سپتامبر", "اکتبر", "نوامبر", "دسامبر")
    /** v13.1.7: short Hijri month names (used where space is tight, and when «نام کامل ماه‌های قمری» is off). */
    val hMonthsShort = arrayOf("محرم", "صفر", "ربیع‌الاول", "ربیع‌الثانی", "جمادی‌الاول", "جمادی‌الثانی", "رجب", "شعبان", "رمضان", "شوال", "ذی‌القعده", "ذی‌الحجه")
    /** v13.1.7: the customary full (honorific) names, as printed on the official Iranian calendar. */
    val hMonthsFull = ir.nojum.calendar.cal.CalText.HIJRI_MONTHS_FULL_FA
    const val KEY_HFULL = "hijri.fullNames"
    const val KEY_HARAM = "hijri.haramBadge"
    /** «نام کامل ماه‌های قمری» (default on). */
    @JvmStatic fun hFull(): Boolean = try { Settings.primary?.kv?.bool(KEY_HFULL, true) ?: true } catch (_: Throwable) { true }
    val hMonths: Array<String> get() = if (hFull()) hMonthsFull else hMonthsShort
    /** v13.1.7 NoBreak fallback: every full honorific month name in [s] replaced by its short form (used when a line does not fit). */
    @JvmStatic fun hShort(s: String): String { var t = s
        for (i in 0 until 12) if (hMonthsFull[i] != hMonthsShort[i]) {
            if (t.contains(hMonthsFull[i])) t = t.replace(hMonthsFull[i], hMonthsShort[i])
            val nb = hMonthsFull[i].replace(' ', '\u00A0')   // the same name inside a NoBreak-protected unit
            if (nb != hMonthsFull[i] && t.contains(nb)) t = t.replace(nb, hMonthsShort[i]) }
        return t }
    /** The four sacred months (ماه‌های حرام): محرّم، رجب، ذی‌القعده، ذی‌الحجه — Quran 9:36; Sahih al-Bukhari 4662. m is 1-based. */
    @JvmStatic fun hHaram(m: Int): Boolean = m == 1 || m == 7 || m == 11 || m == 12
}

/** Word-wraps [s] into lines no wider than [maxW]. */
fun G2.wrap(s: String, maxW: Float, size: Float, weight: Int = 0): List<String> {
    // v13.1.2: dates, times and number+unit runs are one unit (NoBreak.protect → NBSP) and a lone last word is avoided
    val out = ArrayList<String>()
    for (raw in s.split('\n')) {
        // v13.1.7: a protected unit (e.g. a full honorific Hijri date) wider than the whole line falls back to the short month name
        val words = NoBreak.protect(raw).split(' ').map { w -> if (textWidth(w, size, weight) > maxW) Fa.hShort(w) else w }
        out += NoBreak.wrapUnits(words, maxW) { textWidth(it, size, weight) } }
    return out
}

/** Draws wrapped paragraph; returns height. align 1 = right (RTL default). */
fun G2.para(s: String, x: Float, y: Float, maxW: Float, size: Float, color: Int, align: Int = 1, weight: Int = 0, lh: Float = 1.6f): Float {
    val lines = wrap(s, maxW, size, weight)
    val step = Theme.ts(size) * lh   // v12: line pitch follows the user font scale (was the unscaled size → lines overlapped at 1.3×)
    var cy = y + step / 2
    val ax = when (align) { 1 -> x + maxW; 0 -> x + maxW / 2; else -> x }
    for (l in lines) { text(l, ax, cy, size, color, align, weight); cy += step }
    return lines.size * step
}


/**
 * v9 central bidi fix. In right-to-left text a degree sign, minus/plus sign, percent sign or unit next to a number is
 * reordered by the Unicode bidi algorithm («°۳۰۹», «۱۰-», «٪۶۲»). Every signed number or number+unit run is wrapped in a
 * left-to-right isolate (U+2066 LRI … U+2069 PDI) and a leading hyphen becomes the true minus sign U+2212.
 * Runs: optional sign, then one or more number[unit] groups (so «۳۵°۴۱′» stays one run). Plain numbers are left alone.
 */
object Bidi {
    const val LRI = '\u2066'; const val PDI = '\u2069'
    private val NUM = "[0-9\u06F0-\u06F9\u0660-\u0669](?:[0-9\u06F0-\u06F9\u0660-\u0669\u066B\u066C.,]*[0-9\u06F0-\u06F9\u0660-\u0669])?"
    private val UNIT = "(?:°C|°F|°|′|″|\u066A|%|\u2030)"
    private val RUN = Regex("(?<![\\p{L}0-9\u06F0-\u06F9])([+\\-\u2212±]?)((?:$NUM(?:\\s?$UNIT)?)+)")
    /** Joins a label and a number/value with the value isolated left-to-right (v10 helper for canvas text). */
    fun ltr(prefix: String, v: String): String = prefix + LRI + v.replace('-', '\u2212') + PDI
    fun ltr(v: String): String = "" + LRI + v + PDI
    /** Separator between two isolated values: RLM on both sides keeps it (and the order of the values) right-to-left. */
    const val SEP = " \u200F·\u200F "
    /** «۶۲٪» as one LTR-isolated run so the percent sign never jumps to the other side in RTL text. */
    fun pct(v: Int): String = "" + LRI + Fa.d(v.toString()) + "\u066A" + PDI
    fun hasRtl(s: String): Boolean { for (c in s) if (c in '\u0590'..'\u08FF' || c in '\uFB1D'..'\uFDFF' || c in '\uFE70'..'\uFEFF') return true; return false }
    fun isolate(s: String): String {
        if (!hasRtl(s) || s.indexOf(LRI) >= 0) return s
        var any = false
        for (c in s) if (c == '°' || c == '%' || c == '\u066A' || c == '-' || c == '+' || c == '\u2212' || c == '′' || c == '±' || c == '\u2030') { any = true; break }
        if (!any) return s
        return RUN.replace(s) { m ->
            val sign = m.groupValues[1]; val body = m.groupValues[2].trimEnd()
            val hasUnit = body.any { it == '°' || it == '%' || it == '\u066A' || it == '′' || it == '″' || it == '\u2030' }
            if (sign.isEmpty() && !hasUnit) m.value
            else "$LRI${if (sign == "-") "\u2212" else sign}$body$PDI" + m.value.substring(m.groupValues[1].length + m.groupValues[2].trimEnd().length)
        }
    }
}

/** v10: classical planet symbols drawn as vector strokes (no dependence on a font having ☉☽☿♀♂♃♄ — Samsung fonts render them as
 *  emoji or tofu). The glyph fits a box of ±r around (cx, cy). */
object PlanetGlyph {
    fun draw(g: G2, b: Enum<*>, cx: Float, cy: Float, r: Float, c: Int) {
        val sw = (r * .2f).coerceAtLeast(1.1f)
        fun l(x1: Float, y1: Float, x2: Float, y2: Float) = g.line(cx + x1 * r, cy + y1 * r, cx + x2 * r, cy + y2 * r, sw, c)
        when (b.name) {
            "SUN" -> { g.strokeCircle(cx, cy, r * .9f, sw, c); g.circle(cx, cy, r * .2f, c) }
            "MOON" -> { val p = Path2().moveTo(cx + r * .25f, cy - r * .92f).cubicTo(cx - r * 1.05f, cy - r * .8f, cx - r * 1.05f, cy + r * .8f, cx + r * .25f, cy + r * .92f)
                    .cubicTo(cx - r * .45f, cy + r * .5f, cx - r * .45f, cy - r * .5f, cx + r * .25f, cy - r * .92f).close(); g.fillPath(p, c) }
            "MERCURY" -> { g.strokeCircle(cx, cy - r * .1f, r * .42f, sw, c); g.strokeArc(cx, cy - r * .78f, r * .38f, 20f, 140f, sw, c, true)
                    l(0f, .32f, 0f, 1f); l(-.3f, .68f, .3f, .68f) }
            "VENUS" -> { g.strokeCircle(cx, cy - r * .3f, r * .52f, sw, c); l(0f, .22f, 0f, 1f); l(-.35f, .62f, .35f, .62f) }
            "MARS" -> { g.strokeCircle(cx - r * .22f, cy + r * .22f, r * .5f, sw, c); l(.14f, -.14f, .8f, -.8f); l(.8f, -.8f, .32f, -.8f); l(.8f, -.8f, .8f, -.32f) }
            "JUPITER" -> { val p = Path2().moveTo(cx - r * .7f, cy - r * .55f).cubicTo(cx - r * .55f, cy - r * 1.0f, cx + r * .15f, cy - r * .9f, cx - r * .05f, cy - r * .35f)
                    .lineTo(cx - r * .7f, cy + r * .3f).lineTo(cx + r * .8f, cy + r * .3f); g.strokePath(p, sw, c); l(.42f, -.75f, .42f, .95f) }
            "SATURN" -> { l(-.45f, -.95f, -.45f, .55f); l(-.8f, -.6f, -.05f, -.6f)
                    val p = Path2().moveTo(cx - r * .45f, cy - r * .05f).cubicTo(cx - r * .1f, cy - r * .45f, cx + r * .65f, cy - r * .35f, cx + r * .4f, cy + r * .25f)
                    .cubicTo(cx + r * .2f, cy + r * .65f, cx + r * .35f, cy + r * .95f, cx + r * .7f, cy + r * .8f); g.strokePath(p, sw, c) }
            else -> g.circle(cx, cy, r * .5f, c)
        }
    }
}
