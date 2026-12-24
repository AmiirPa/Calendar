package ir.nojum.calendar.test.f

import ir.nojum.calendar.gfx.ui.*
import java.awt.*
import java.awt.geom.*
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** v12.4 (review N13): repo root — NJ_ROOT, else the first parent of the working directory that holds build.sh. */
val NJ: String by lazy {
    System.getenv("NJ_ROOT") ?: generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }.firstOrNull { File(it, "build.sh").isFile && File(it, "assets").isDirectory }?.path ?: "."
}

/** ImageIO has no WebP reader: decode through ImageMagick into a temp PNG (v12.4 textures are WebP). */
fun readImg(f: File): BufferedImage {
    ImageIO.read(f)?.let { return it }
    val png = File(System.getProperty("java.io.tmpdir"), "njimg_" + f.path.hashCode().toUInt() + "_" + f.lastModified() + ".png")
    if (!png.isFile) { val tmp = File(png.path + "." + ProcessHandle.current().pid() + ".png")   // parallel gate runs: convert privately, then rename
        ProcessBuilder("convert", f.path, tmp.path).inheritIO().start().waitFor(); if (!tmp.renameTo(png)) tmp.delete() }
    return ImageIO.read(png) ?: error("cannot decode $f")
}

/** java.awt backend of [G2] for desktop PNG previews. */
/** v13.1 perf harness: TextLayout cache, the JVM stand-in for Android's Minikin layout cache behind canvas.drawText / measureText. */
private val TL_CACHE = object : java.util.LinkedHashMap<Any, java.awt.font.TextLayout>(512, .75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<Any, java.awt.font.TextLayout>?) = size > 4000 }
fun tlay(s: String, f: Font, frc: java.awt.font.FontRenderContext): java.awt.font.TextLayout = TL_CACHE.getOrPut(Triple(s, f, frc)) { java.awt.font.TextLayout(s, f, frc) }
@JvmField var PERF_MISS = 0
@JvmField var PERF_BLIT = 0L
val EXP_NOCLIP = System.getProperty("exp") == "noclip"
class AwtG2(val img: BufferedImage, val dpScale: Float) : G2 {
    var g2: Graphics2D = img.createGraphics()
    override val width = img.width / dpScale
    override val height = img.height / dpScale
    private class St(val at: AffineTransform, val clip: Shape?, val alpha: Float, val fl: Float, val fr: Float)
    // v10: same fit bounds as AndroidG2 (Node sets them per child) so the preview shrinks exactly like the device and the checker
    // reports every text that would not fit even after the single allowed autosize step.
    private var fitL = Float.NEGATIVE_INFINITY; private var fitR = Float.POSITIVE_INFINITY
    override fun setFit(l: Float, r: Float) { fitL = l; fitR = r }
    private val stack = ArrayList<St>()
    private var alpha = 1f

    /** v9 overlap/clip checker: device-space records of text boxes and graphic primitives (filled shapes, strokes, lines). */
    object Check {
        @JvmField var on = false
        class T(val r: Rectangle2D, val s: String, val clip: Rectangle2D?, val seq: Int)
        class Gx(val shape: Shape, val stroke: Boolean, val area: Double, val alpha: Float, val seq: Int)
        val texts = ArrayList<T>(); val gfx = ArrayList<Gx>(); var seq = 0; val fit = ArrayList<String>()
        fun reset() { texts.clear(); gfx.clear(); fit.clear(); seq = 0 }
    }
    private fun recG(sh: Shape, stroke: Boolean, color: Int, sw: Float = 1f) {
        if (!Check.on) return; val a = (color ushr 24) / 255f * alpha; if (a < .2f) return
        var dev = if (stroke) g2.transform.createTransformedShape(BasicStroke(maxOf(sw, 1f)).createStrokedShape(sh)) else g2.transform.createTransformedShape(sh)
        // v12: only the visible (clipped) part of a graphic can overlap text
        val cl = g2.clip; if (cl != null) { val ar = java.awt.geom.Area(dev); ar.intersect(java.awt.geom.Area(g2.transform.createTransformedShape(cl))); if (ar.isEmpty) return; dev = ar }
        val b = dev.bounds2D; Check.gfx += Check.Gx(dev, stroke, b.width * b.height, a, Check.seq++)
    }
    private fun recT(s: String, bx: Float, top: Float, wd: Float, hh: Float) {
        if (!Check.on || s.isBlank()) return
        val r = g2.transform.createTransformedShape(Rectangle2D.Float(bx, top, wd, hh)).bounds2D
        val c = g2.clip?.let { g2.transform.createTransformedShape(it).bounds2D }
        Check.texts += Check.T(r, s, c, Check.seq++)
    }
    companion object {
        /** One autosize step: text may shrink to 80 % of its size, never more, and is never ellipsized (same as AndroidG2). */
        const val AUTOSIZE_MIN = .8f
        val fonts: Array<Font> by lazy { arrayOf("Regular", "Bold", "Black", "Medium").map { Font.createFont(Font.TRUETYPE_FONT, File("$NJ/assets/fonts/Vazirmatn-$it.ttf")) }.toTypedArray() }
        val texCache = HashMap<String, Triple<IntArray, Int, Int>>()
        val imgCache = HashMap<String, BufferedImage>()
        val layerCache = HashMap<String, BufferedImage>()
        val planetCache = HashMap<String, BufferedImage>()
        val asyncCache = HashMap<String, BufferedImage>()
        /** v13: texture loader for the CPU globe renderer (largest power-of-two level ≤ maxW, like inSampleSize). */
        fun installTex() { if (TexPix.loader != null) return
            TexPix.loader = { asset, maxW -> val src = readImg(if (asset.startsWith("/")) File(asset) else File("$NJ/assets/$asset"))
                var s = 1; while (src.width / (s * 2) >= maxW) s *= 2
                val w = src.width / s; val h = src.height / s
                val b = if (s == 1) src else BufferedImage(w, h, BufferedImage.TYPE_INT_RGB).also { val gg = it.createGraphics(); gg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR); gg.drawImage(src, 0, 0, w, h, null); gg.dispose() }
                Tex(b.getRGB(0, 0, w, h, null, 0, w), w, h) } }
        val quranFonts = HashMap<Int, Font>()
        fun tex(asset: String) = texCache.getOrPut(asset) {
            val src = readImg(if (asset.startsWith("/")) File(asset) else File("$NJ/assets/$asset")); val tw = 1024; val th = 512
            val b = BufferedImage(tw, th, BufferedImage.TYPE_INT_ARGB); val g = b.createGraphics()
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR); g.drawImage(src, 0, 0, tw, th, null); g.dispose()
            Triple(b.getRGB(0, 0, tw, th, null, 0, tw), tw, th)
        }
    }

    init { setup(g2); g2.scale(dpScale.toDouble(), dpScale.toDouble()); installTex(); Ui.pxPerDp = dpScale }
    private fun setup(g: Graphics2D) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON)
    }
    private fun c(argb: Int): Color { val a = ((argb ushr 24) * alpha).toInt().coerceIn(0, 255); return Color((a shl 24) or (argb and 0xFFFFFF), true) }
    private fun rr(x: Float, y: Float, w: Float, h: Float, r: Float) = RoundRectangle2D.Float(x, y, w, h, r * 2, r * 2)
    private fun fr(colors: IntArray, stops: FloatArray?): FloatArray {
        val f = stops ?: FloatArray(colors.size) { if (colors.size == 1) 0f else it.toFloat() / (colors.size - 1) }
        for (i in 1 until f.size) if (f[i] <= f[i - 1]) f[i] = f[i - 1] + 1e-4f
        return f
    }

    override fun rect(x: Float, y: Float, w: Float, h: Float, color: Int) { g2.color = c(color); val sh = Rectangle2D.Float(x, y, w, h); g2.fill(sh); recG(sh, false, color) }
    override fun rrect(x: Float, y: Float, w: Float, h: Float, r: Float, color: Int) { g2.color = c(color); val sh = rr(x, y, w, h, r); g2.fill(sh); recG(sh, false, color) }
    override fun strokeRRect(x: Float, y: Float, w: Float, h: Float, r: Float, sw: Float, color: Int) { g2.color = c(color); g2.stroke = BasicStroke(sw); val sh = rr(x, y, w, h, r); g2.draw(sh); recG(sh, true, color, sw) }
    override fun circle(cx: Float, cy: Float, r: Float, color: Int) { g2.color = c(color); val sh = Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2); g2.fill(sh); recG(sh, false, color) }
    override fun strokeCircle(cx: Float, cy: Float, r: Float, sw: Float, color: Int) { g2.color = c(color); g2.stroke = BasicStroke(sw); val sh = Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2); g2.draw(sh); recG(sh, true, color, sw) }
    override fun strokeArc(cx: Float, cy: Float, r: Float, startDeg: Float, sweepDeg: Float, sw: Float, color: Int, round: Boolean) {
        g2.color = c(color); g2.stroke = BasicStroke(sw, if (round) BasicStroke.CAP_ROUND else BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND)
        val sh = Arc2D.Float(cx - r, cy - r, r * 2, r * 2, -startDeg, -sweepDeg, Arc2D.OPEN); g2.draw(sh); recG(sh, true, color, sw)
    }
    override fun line(x1: Float, y1: Float, x2: Float, y2: Float, sw: Float, color: Int, round: Boolean) {
        g2.color = c(color); g2.stroke = BasicStroke(sw, if (round) BasicStroke.CAP_ROUND else BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND); val sh = Line2D.Float(x1, y1, x2, y2); g2.draw(sh); recG(sh, true, color, sw)
    }
    // v13.1: same native-path reuse as AndroidG2.toPath (a Path2 drawn twice keeps its converted path)
    private fun path(p: Path2): Path2D.Float { val n = p.native; if (n is Path2D.Float && p.nativeN == p.ops.size) return n
        if (++p.uses >= 2) { val np = path0(p); p.native = np; p.nativeN = p.ops.size; return np }; return path0(p) }
    private fun path0(p: Path2): Path2D.Float { val o = Path2D.Float(); p.replay({ x, y -> o.moveTo(x, y) }, { x, y -> o.lineTo(x, y) }, { a, b, x, y -> o.quadTo(a, b, x, y) }, { a, b, c2, d, x, y -> o.curveTo(a, b, c2, d, x, y) }, { o.closePath() }); return o }
    override fun clipPath(p: Path2) { g2.clip(path(p)) }
    override fun fillPath(p: Path2, color: Int) { g2.color = c(color); val sh = path(p); g2.fill(sh); recG(sh, false, color) }
    override fun strokePath(p: Path2, sw: Float, color: Int) { g2.color = c(color); g2.stroke = BasicStroke(sw, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND); val sh = path(p); g2.draw(sh); recG(sh, true, color, sw) }

    private fun font(size: Float, weight: Int) = if (weight >= 10) quranFont(weight, size) else fonts[Theme.w(weight)].deriveFont(Theme.ts(size))
    override fun text(s0: String, x: Float, y: Float, size: Float, color: Int, align: Int, weight: Int) {
        if (s0.isEmpty()) return
        // java.awt's TextLayout predates bidi isolates: preview LRI/PDI as LRE/PDF (same visual result for these runs; Android uses ICU isolates)
        val s = ir.nojum.calendar.gfx.ui.Fa.norm(s0, weight).replace('\u2066', '\u202A').replace('\u2069', '\u202C')
        var f = font(size, weight); var tl = tlay(s, f, g2.fontRenderContext)
        if (fitL != Float.NEGATIVE_INFINITY || fitR != Float.POSITIVE_INFINITY) {
            val avail = when (align) { 1 -> x - fitL; -1 -> fitR - x; else -> 2f * minOf(x - fitL, fitR - x) }
            if (avail.isFinite() && avail >= 12f && tl.advance > avail) { val k = avail / tl.advance
                f = f.deriveFont(f.size2D * maxOf(k * .98f, AUTOSIZE_MIN)); tl = tlay(s, f, g2.fontRenderContext)
                if (k < AUTOSIZE_MIN && Check.on) Check.fit += "FIT-OVERFLOW «${s0.take(40)}» needs ${(k * 100).toInt()}% (> 1 autosize step)" } }
        val wd = tl.advance; val bx = when (align) { -1 -> x; 1 -> x - wd; else -> x - wd / 2 }
        val fm = g2.getFontMetrics(f); val base = y + (fm.ascent - fm.descent) / 2f
        g2.color = c(color); tl.draw(g2, bx, base)
        if ((color ushr 24) * alpha > 60) { val bb = tl.bounds; recT(s0, bx + bb.x.toFloat(), base + bb.y.toFloat(), bb.width.toFloat(), bb.height.toFloat()) }
    }
    override fun textWidth(s: String, size: Float, weight: Int): Float = if (s.isEmpty()) 0f else tlay(ir.nojum.calendar.gfx.ui.Fa.norm(s, weight).replace('\u2066', '\u202A').replace('\u2069', '\u202C'), font(size, weight), g2.fontRenderContext).advance
    private fun quranFont(weight: Int, size: Float): Font = if (weight == 15 || weight == 16) Font("Dialog", if (weight == 16) Font.BOLD else Font.PLAIN, 12).deriveFont(Theme.ts(size)) /* v12.0.11: «phone font» stand-in on the JVM */ else if (weight >= 10) quranFonts.getOrPut(weight) { Font.createFont(Font.TRUETYPE_FONT, File(if (weight == 11 || weight == 14) "$NJ/res/font/nj_naskh_r.ttf" else "$NJ/assets/fonts/" + (if (false) "" else if (weight == 10) "AmiriQuran.ttf" else if (weight == 13 || weight == 16) "Vazirmatn-Bold.ttf" else "Vazirmatn-Regular.ttf"))) }.deriveFont(Theme.ts(size)) else font(size, weight)
    override fun textBlock(s0: String, x: Float, y: Float, width: Float, size: Float, color: Int, harakat: Int, weight: Int, lineMult: Float, align: Int, draw: Boolean): Float {
        if (s0.isEmpty()) return 0f
        val s = if (weight >= 10) s0 else ir.nojum.calendar.gfx.ui.Fa.norm(s0, weight)
        val f = quranFont(weight, size)
        val at = java.text.AttributedString(s); at.addAttribute(java.awt.font.TextAttribute.FONT, f); at.addAttribute(java.awt.font.TextAttribute.RUN_DIRECTION, java.awt.font.TextAttribute.RUN_DIRECTION_RTL)
        at.addAttribute(java.awt.font.TextAttribute.FOREGROUND, c(color))
        if (harakat != color) { var i = 0; while (i < s.length) { val ch = s[i]; if (ch in '\u064B'..'\u065F' || ch == '\u0670' || ch in '\u06D6'..'\u06ED') at.addAttribute(java.awt.font.TextAttribute.FOREGROUND, c(harakat), i, i + 1); i++ } }
        val lbm = java.awt.font.LineBreakMeasurer(at.iterator, g2.fontRenderContext)
        val lh = Theme.ts(size) * lineMult; var yy = y; var n = 0
        while (lbm.position < s.length) { val tl = lbm.nextLayout(width); n++
            if (draw) { val bx = when (align) { 1 -> x + width - tl.advance; 0 -> x + (width - tl.advance) / 2; else -> x }
                val by = yy + lh / 2 + (tl.ascent - tl.descent) / 2; tl.draw(g2, bx, by); val bb = tl.bounds; recT("¶" + s0.take(20), bx + bb.x.toFloat(), by + bb.y.toFloat(), bb.width.toFloat(), bb.height.toFloat()) }
            yy += lh }
        return n * lh
    }
    override fun image(asset: String, x: Float, y: Float, w: Float, h: Float, alpha: Float, circle: Boolean) {
        val im = imgCache.getOrPut(asset) { val src = readImg(if (asset.startsWith("/")) File(asset) else File("$NJ/assets/$asset")); val b = BufferedImage(1024, (1024f * src.height / src.width).toInt(), BufferedImage.TYPE_INT_RGB)
            val g = b.createGraphics(); setup(g); g.drawImage(src, 0, 0, b.width, b.height, null); g.dispose(); b }
        val old = g2.composite; g2.composite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (alpha * this.alpha).coerceIn(0f, 1f))
        val sc = g2.clip; if (circle) g2.clip(Ellipse2D.Float(x, y, w, h))
        g2.drawImage(im, x.toInt(), y.toInt(), w.toInt(), h.toInt(), null); g2.clip = sc; g2.composite = old
    }
    override fun planet(asset: String, cx: Float, cy: Float, r: Float, lightDeg: Float, phase: Float, rotDeg: Float) {
        val px = (r * 2 * dpScale).toInt().coerceAtLeast(4)
        val key = "$asset|$px|${lightDeg.toInt()}|${(phase * 200).toInt()}|${rotDeg.toInt()}"
        val im = planetCache.getOrPut(key) {
            val (t, tw, th) = tex(asset); val atmo = if (asset.contains("earth")) 0xFF6FB6FF.toInt() else 0
            val pix = SphereRaster.render(t, tw, th, px, lightDeg, phase, rotDeg, atmo)
            BufferedImage(px, px, BufferedImage.TYPE_INT_ARGB).also { it.setRGB(0, 0, px, px, pix, 0, px) }
        }
        val old = g2.composite; g2.composite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha.coerceIn(0f, 1f))
        g2.drawImage(im, AffineTransform(r * 2 / px, 0f, 0f, r * 2 / px, cx - r, cy - r), null); g2.composite = old
    }
    override fun async(key: String, pw: Int, ph: Int, x: Float, y: Float, w: Float, h: Float, alpha: Float, produce: () -> IntArray?): Boolean {
        val im = asyncCache.getOrPut(key) { val px = produce() ?: return false; BufferedImage(pw, ph, BufferedImage.TYPE_INT_ARGB).also { it.setRGB(0, 0, pw, ph, px, 0, pw) } }
        val old = g2.composite; g2.composite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (alpha * this.alpha).coerceIn(0f, 1f))
        g2.drawImage(im, AffineTransform(w / pw, 0f, 0f, h / ph, x, y), null); g2.composite = old; return true
    }
    override fun cached(key: String, x: Float, y: Float, w: Float, h: Float, draw: (G2) -> Unit) {
        if (Check.on) { save(); translate(x, y); clipRect(0f, 0f, w, h); draw(this); restore(); return }
        if (layerCache.size > 60 && key !in layerCache) layerCache.clear()
        val im = layerCache.getOrPut(key) { PERF_MISS++
            val b = BufferedImage((w * dpScale).toInt().coerceAtLeast(1), (h * dpScale).toInt().coerceAtLeast(1), BufferedImage.TYPE_INT_ARGB)
            val sub = AwtG2(b, dpScale); draw(sub); sub.g2.dispose(); b
        }
        val old = g2.composite; g2.composite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha)
        val tq = System.nanoTime()
        // v13.1 perf harness: a layer drawn back at 1:1 device pixels (net transform = pure translation) is blitted pixel-aligned like
        // Android's identity-matrix drawBitmap; the generic transformed-image path (per-pixel interpolation) is a Java2D artifact.
        val at = AffineTransform(g2.transform); at.concatenate(AffineTransform(1 / dpScale, 0f, 0f, 1 / dpScale, x, y))
        if (Math.abs(at.scaleX - 1.0) < 2e-3 && Math.abs(at.scaleY - 1.0) < 2e-3 && Math.abs(at.shearX) < 1e-6 && Math.abs(at.shearY) < 1e-6) {
            val t0 = g2.transform; g2.transform = AffineTransform(); g2.drawImage(im, Math.round(at.translateX).toInt(), Math.round(at.translateY).toInt(), null); g2.transform = t0 }
        else g2.drawImage(im, AffineTransform(1 / dpScale, 0f, 0f, 1 / dpScale, x, y), null)
        PERF_BLIT += System.nanoTime() - tq; g2.composite = old
    }
    override fun save() { stack += St(g2.transform, g2.clip, alpha, fitL, fitR) }
    override fun restore() { val s = stack.removeAt(stack.size - 1); g2.transform = s.at; g2.clip = s.clip; alpha = s.alpha; fitL = s.fl; fitR = s.fr }
    override fun translate(dx: Float, dy: Float) { g2.translate(dx.toDouble(), dy.toDouble()); fitL -= dx; fitR -= dx }
    override fun scale(sx: Float, sy: Float) { g2.scale(sx.toDouble(), sy.toDouble()); if (sx > 0f && sx != 1f) { fitL /= sx; fitR /= sx } }
    override fun rotate(deg: Float) { g2.rotate(Math.toRadians(deg.toDouble())); if (deg % 360f != 0f) { fitL = Float.NEGATIVE_INFINITY; fitR = Float.POSITIVE_INFINITY } }
    override fun clipRect(x: Float, y: Float, w: Float, h: Float) = g2.clip(Rectangle2D.Float(x, y, w, h))
    override fun clipRRect(x: Float, y: Float, w: Float, h: Float, r: Float) = if (EXP_NOCLIP) g2.clip(Rectangle2D.Float(x, y, w, h)) else g2.clip(rr(x, y, w, h, r))
    override fun alphaLayer(a: Float) { alpha *= a }

    // >>> nav-glass — «سبک منوی پایین» looks 5–8 only (minimal_gate allows a gradient / glow / blur inside this block alone).
    // The preview models an Android 12+ phone (real blur of what is already drawn under the bar); -Dnoblur=1 models an older phone
    // (glass() → false, BottomNav paints its opaque fallback fill).
    override fun shade(p: Path2, x0: Float, y0: Float, x1: Float, y1: Float, colors: IntArray, stops: FloatArray?) {
        if (colors.size < 2) { if (colors.isNotEmpty()) fillPath(p, colors[0]); return }
        if (x0 == x1 && y0 == y1) { fillPath(p, colors.last()); return }
        g2.paint = LinearGradientPaint(Point2D.Float(x0, y0), Point2D.Float(x1, y1), fr(colors, stops), Array(colors.size) { c(colors[it]) }, MultipleGradientPaint.CycleMethod.NO_CYCLE)
        g2.fill(path(p)) }
    override fun halo(cx: Float, cy: Float, rx: Float, ry: Float, color: Int, core: Float) {
        if (rx <= 0f || ry <= 0f) return
        val mid = color and 0xFFFFFF or ((color ushr 24) * 45 / 100 shl 24)
        val sv = g2.transform; g2.translate(cx.toDouble(), cy.toDouble()); g2.scale(rx.toDouble(), ry.toDouble())
        g2.paint = if (core <= 0f) RadialGradientPaint(Point2D.Float(0f, 0f), 1f, floatArrayOf(0f, .45f, 1f), arrayOf(c(color), c(mid), c(color and 0xFFFFFF)))
        else {   // same ramp as AndroidG2: [color] to [core], then 1 − smoothstep over 12 stops to transparent
            val k = 12; val c0 = core.coerceIn(0f, .98f); val a0 = color ushr 24; val rgb = color and 0xFFFFFF
            val st = FloatArray(k + 2); val cs = IntArray(k + 2); st[0] = 0f; cs[0] = color
            for (i in 0..k) { val s = i / k.toFloat(); val f = 1f - s * s * (3f - 2f * s)
                st[i + 1] = c0 + (1f - c0) * s; cs[i + 1] = rgb or ((a0 * f + .5f).toInt().coerceIn(0, 255) shl 24) }
            RadialGradientPaint(Point2D.Float(0f, 0f), 1f, st, Array(cs.size) { c(cs[it]) }) }
        g2.fill(Ellipse2D.Float(-1f, -1f, 2f, 2f)); g2.transform = sv }
    override fun backdropBegin(): Boolean = !NO_BLUR
    override fun glass(p: Path2, blur: Float, ox: Float, oy: Float): Boolean {
        if (NO_BLUR) return false
        val sh = g2.transform.createTransformedShape(path0(p)); val bb = sh.bounds2D
        val sigma = blur * dpScale * .57735f + .5f; val pad = Math.ceil(3.0 * sigma).toInt()
        val x0 = (Math.floor(bb.x).toInt() - pad).coerceIn(0, img.width); val y0 = (Math.floor(bb.y).toInt() - pad).coerceIn(0, img.height)
        val x1 = (Math.ceil(bb.maxX).toInt() + pad).coerceIn(0, img.width); val y1 = (Math.ceil(bb.maxY).toInt() + pad).coerceIn(0, img.height)
        val w = x1 - x0; val h = y1 - y0; if (w <= 0 || h <= 0) return false
        val src = img.getRGB(x0, y0, w, h, null, 0, w)
        val bl = src.copyOf(); val rb = ((Math.sqrt(12.0 * sigma * sigma / 3 + 1) - 1) / 2).toInt().coerceAtLeast(1)
        repeat(3) { boxH(bl, w, h, rb); boxV(bl, w, h, rb) }
        val mask = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB); val mg = mask.createGraphics(); setup(mg)
        mg.translate(-x0.toDouble(), -y0.toDouble()); mg.color = Color.WHITE; mg.fill(sh); mg.dispose()
        val ma = mask.getRGB(0, 0, w, h, null, 0, w)
        for (i in src.indices) { val a = (ma[i] ushr 24) * alpha / 255f; if (a <= 0f) continue
            val s0 = src[i]; val b0 = bl[i]
            fun ch(sh: Int) = (((s0 ushr sh) and 255) + ((((b0 ushr sh) and 255) - ((s0 ushr sh) and 255)) * a)).toInt().coerceIn(0, 255)
            src[i] = (ch(24) shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0) }
        img.setRGB(x0, y0, w, h, src, 0, w); return true }
    private fun boxH(px: IntArray, w: Int, h: Int, r: Int) { val row = IntArray(w); val n = 2 * r + 1
        for (y in 0 until h) { val o = y * w; System.arraycopy(px, o, row, 0, w)
            for (sh in intArrayOf(24, 16, 8, 0)) { var acc = 0; for (k in -r..r) acc += (row[k.coerceIn(0, w - 1)] ushr sh) and 255
                for (x in 0 until w) { px[o + x] = (px[o + x] and (255 shl sh).inv()) or ((acc / n) shl sh)
                    acc += ((row[(x + r + 1).coerceAtMost(w - 1)] ushr sh) and 255) - ((row[(x - r).coerceAtLeast(0)] ushr sh) and 255) } } } }
    private fun boxV(px: IntArray, w: Int, h: Int, r: Int) { val col = IntArray(h); val n = 2 * r + 1
        for (x in 0 until w) { for (y in 0 until h) col[y] = px[y * w + x]
            for (sh in intArrayOf(24, 16, 8, 0)) { var acc = 0; for (k in -r..r) acc += (col[k.coerceIn(0, h - 1)] ushr sh) and 255
                for (y in 0 until h) { val i = y * w + x; px[i] = (px[i] and (255 shl sh).inv()) or ((acc / n) shl sh)
                    acc += ((col[(y + r + 1).coerceAtMost(h - 1)] ushr sh) and 255) - ((col[(y - r).coerceAtLeast(0)] ushr sh) and 255) } } } }
    // <<< nav-glass
}
val NO_BLUR = System.getProperty("noblur") != null
