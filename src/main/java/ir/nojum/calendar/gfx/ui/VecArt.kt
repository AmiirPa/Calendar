package ir.nojum.calendar.gfx.ui

import java.io.File

/**
 * v13.1.2 vector art: the Android VectorDrawables in res/drawable/art_*.xml (built by tools/art/build_vectors.py, licences in
 * assets/licenses12/vector_art.tsv) drawn on any G2 backend with the current M3 role colours.
 *
 * A drawable is read as a list of element attribute maps (tag in "_tag"): on Android the host installs [source] over
 * Resources.getXml (compiled XML, attribute names without the android: prefix); on the JVM the default reads the XML text from
 * res/drawable (-Dnj.res overrides the folder). Paths named «accent» take the accent role colour, the rest the base colour with their
 * fillAlpha. autoMirrored art is flipped in the RTL layout. Parsed once per name.
 */
object VecArt {
    class P(val accent: Boolean, val alpha: Float, val path: Path2)
    class Art(val vw: Float, val vh: Float, val mirror: Boolean, val paths: List<P>)
    /** Every drawable the app uses (the art gate checks each exists, is referenced and stays small). */
    val NAMES = listOf("art_calendar", "art_mosque", "art_sky", "art_compass", "art_weather", "art_book", "art_notes", "art_search", "art_settings")
    @JvmStatic var rtl = true
    @JvmStatic var source: (String) -> List<Map<String, String>>? = { name -> jvmRead(name) }
    private val cache = HashMap<String, Art?>()

    fun jvmRead(name: String): List<Map<String, String>>? {
        val f = File(System.getProperty("nj.res") ?: (System.getProperty("nj.assets")?.let { File(it).parent + "/res" } ?: "res"), "drawable/$name.xml")
        if (!f.exists()) return null
        val s = f.readText(); val out = ArrayList<Map<String, String>>()
        Regex("<(vector|path)\\b([^>]*)>").findAll(s).forEach { m ->
            val a = HashMap<String, String>(); a["_tag"] = m.groupValues[1]
            Regex("android:(\\w+)=\"([^\"]*)\"").findAll(m.groupValues[2]).forEach { a[it.groupValues[1]] = it.groupValues[2] }
            out += a }
        return out
    }
    fun get(name: String): Art? = synchronized(cache) { cache.getOrPut(name) { try { build(source(name)) } catch (_: Throwable) { null } } }
    private fun build(els: List<Map<String, String>>?): Art? {
        if (els.isNullOrEmpty()) return null
        val root = els.firstOrNull { it["_tag"] == "vector" } ?: return null
        val paths = els.filter { it["_tag"] == "path" }.mapNotNull { a -> val d = a["pathData"] ?: return@mapNotNull null
            P(a["name"] == "accent", a["fillAlpha"]?.toFloatOrNull() ?: 1f, parse(d)) }
        return Art(root["viewportWidth"]?.toFloatOrNull() ?: 24f, root["viewportHeight"]?.toFloatOrNull() ?: 24f, root["autoMirrored"] == "true", paths)
    }
    /** SVG path subset written by the generator: absolute M L Q C Z (relative and H/V also accepted). */
    fun parse(d: String): Path2 {
        val p = Path2(); val nums = ArrayList<Float>(); var op = 'M'; var cx = 0f; var cy = 0f; var sx = 0f; var sy = 0f
        val tok = Regex("[MLQCZHVmlqczhv]|-?[0-9]*\\.?[0-9]+(?:[eE][-+]?[0-9]+)?").findAll(d).map { it.value }.toList()
        var i = 0
        fun n() = tok[i++].toFloat()
        while (i < tok.size) {
            val t = tok[i]; if (t[0].isLetter()) { op = t[0]; i++; if (op == 'Z' || op == 'z') { p.close(); cx = sx; cy = sy; continue } }
            val rel = op.isLowerCase(); val ox = if (rel) cx else 0f; val oy = if (rel) cy else 0f
            when (op.uppercaseChar()) {
                'M' -> { cx = ox + n(); cy = oy + n(); sx = cx; sy = cy; p.moveTo(cx, cy); op = if (rel) 'l' else 'L' }
                'L' -> { cx = ox + n(); cy = oy + n(); p.lineTo(cx, cy) }
                'H' -> { cx = ox + n(); p.lineTo(cx, cy) }
                'V' -> { cy = (if (rel) cy else 0f) + n(); p.lineTo(cx, cy) }
                'Q' -> { val a = ox + n(); val b = oy + n(); cx = ox + n(); cy = oy + n(); p.quadTo(a, b, cx, cy) }
                'C' -> { val a = ox + n(); val b = oy + n(); val c = ox + n(); val e = oy + n(); cx = ox + n(); cy = oy + n(); p.cubicTo(a, b, c, e, cx, cy) }
                else -> i++
            }
        }
        return p
    }
    /** Draws [name] fitted (aspect kept) and centred in (x, y, w, h). Returns false when the drawable is missing. */
    fun draw(g: G2, name: String, x: Float, y: Float, w: Float, h: Float, base: Int = M3.c.onSurfaceVariant, accent: Int = M3.c.primary): Boolean {
        val a = get(name) ?: return false
        val k = minOf(w / a.vw, h / a.vh); val dx = x + (w - a.vw * k) / 2; val dy = y + (h - a.vh * k) / 2
        g.save(); g.translate(dx, dy)
        if (a.mirror && rtl) { g.translate(a.vw * k, 0f); g.scale(-k, k) } else g.scale(k, k)
        for (p in a.paths) g.fillPath(p.path, if (p.accent) C.a(accent, p.alpha) else C.a(base, p.alpha))
        g.restore(); return true
    }
    /** Art for a feature icon name (page heroes). */
    fun forIcon(icon: String): String? = when (icon) {
        "book", "quran", "zikr" -> "art_book"; "moon", "star", "planet" -> "art_sky"; "calendar", "today" -> "art_calendar"
        "mosque", "kaaba", "alarm" -> "art_mosque"; "compass", "qibla" -> "art_compass"; "cloud", "sun" -> "art_weather"
        "settings" -> "art_settings"; "search" -> "art_search"; "edit", "list" -> "art_notes"; else -> null }
}

/** v13.1.2 empty state: the vector illustration above a short centred message. */
class EmptyArt(val art: String, val text: String) : Node() {
    private var lines: List<String> = emptyList()
    override fun measure(width: Float): Float { w = width; lines = Measure.g?.wrap(text, width - 32f, 13f, 0) ?: listOf(text)
        h = 96f + 12f + lines.size * Theme.ts(13f) * 1.5f + 8f; return h }
    override fun draw(g: G2) {
        VecArt.draw(g, art, w / 2 - 72f, 4f, 144f, 92f)
        var y = 108f + Theme.ts(13f) * .75f; for (l in lines) { g.text(l, w / 2, y, 13f, Theme.TEXT3, 0, 0); y += Theme.ts(13f) * 1.5f }
    }
}
