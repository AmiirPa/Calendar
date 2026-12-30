package ir.nojum.calendar.app

import android.content.Context
import android.graphics.*
import android.os.Build
import ir.nojum.calendar.gfx.ui.*
import java.io.File

/** Typefaces for the whole app: bundled Vazirmatn or the user's custom .ttf/.otf (copied into app storage). */
object FontManager {
    private var faces: Array<Typeface>? = null
    var customName = ""
    /** #100 (root cause, 12.0.13): load() ran on every notification/alert text render (NText, #99) and on every settings refresh (Notify),
     *  re-creating three Typefaces from assets each time and swapping [faces] under the UI thread → new native fonts, HWUI glyph caches
     *  and text-layout caches thrown away on every frame after a refresh. Now: same font key → no-op; bundled faces created once. */
    @Volatile private var loadedKey: String? = null
    @Volatile private var bundledFaces: Array<Typeface>? = null
    @JvmStatic @Volatile var loads = 0
    fun load(ctx: Context, s: Settings) {
        assets = ctx.applicationContext.assets; appCtx = ctx.applicationContext
        val custom = s.customFont
        val f = if (custom.isNotEmpty()) File(ctx.filesDir, "fonts/$custom") else null
        val key = if (f != null && f.exists()) "f:" + f.path + ":" + f.length() + ":" + f.lastModified() else "bundled"
        if (key == loadedKey && faces != null) return
        synchronized(this) {
            if (key == loadedKey && faces != null) return
            loads++
            faces = if (f != null && f.exists()) {
                val base = try { Typeface.createFromFile(f) } catch (e: Exception) { null }
                if (base == null) bundled(ctx) else if (Build.VERSION.SDK_INT >= 28)
                    arrayOf(Typeface.create(base, 400, false), Typeface.create(base, 700, false), Typeface.create(base, 900, false), Typeface.create(base, 500, false))
                else arrayOf(base, Typeface.create(base, Typeface.BOLD), Typeface.create(base, Typeface.BOLD), base)
            } else bundled(ctx)
            loadedKey = key
        }
    }
    private fun bundled(ctx: Context): Array<Typeface> = bundledFaces ?: synchronized(this) { bundledFaces ?: arrayOf("Regular", "Bold", "Black", "Medium").map { Typeface.createFromAsset(ctx.assets, "fonts/Vazirmatn-$it.ttf") }.toTypedArray().also { bundledFaces = it } }
    @Volatile private var scheFaces: Array<Typeface>? = null
    /** v12.4 size: Scheherazade New is shipped once, as res/font/nj_naskh_r.ttf (the assets/fonts copy was byte-identical).
     *  res.getFont first; on receivers where that fails (#82) the same resource file is read raw and loaded from a cache copy. */
    @Volatile private var naskh: Typeface? = null
    fun naskh(ctx: Context): Typeface = naskh ?: synchronized(this) { naskh ?: run {
        val res = ctx.resources
        try { res.getFont(ir.nojum.calendar.R.font.nj_naskh_r) } catch (_: Throwable) {
            val f = java.io.File(ctx.cacheDir, "nj_naskh_r.ttf")
            if (!f.isFile || f.length() < 1000) res.openRawResource(ir.nojum.calendar.R.font.nj_naskh_r).use { i -> f.outputStream().use { i.copyTo(it) } }
            Typeface.createFromFile(f) }
    }.also { naskh = it } }
    @Volatile var appCtx: Context? = null
    fun face(w: Int): Typeface = (override.get() ?: faces)?.let { it.getOrNull(w.coerceIn(0, 3)) ?: it[if (w == 3) 0 else 1] } ?: Typeface.DEFAULT   // v13.1: 3 = Vazirmatn Medium (M3 title / label weight)
    /** v12: per-thread face override for widget bitmaps (widget.font: 1 Vazirmatn, 2 Scheherazade New, 3 phone font). */
    private val override = ThreadLocal<Array<Typeface>?>()
    fun <T> withWidgetFont(ctx: Context, mode: Int, block: () -> T): T {
        val f: Array<Typeface>? = when (mode) { 1 -> bundled(ctx)
            2 -> scheFaces ?: try { val b = naskh(ctx); arrayOf(b, Typeface.create(b, Typeface.BOLD), Typeface.create(b, Typeface.BOLD)).also { scheFaces = it } } catch (_: Throwable) { null }
            3 -> arrayOf(Typeface.DEFAULT, Typeface.DEFAULT_BOLD, Typeface.create(Typeface.DEFAULT, Typeface.BOLD)); else -> null }
        val was = override.get(); override.set(f); try { return block() } finally { override.set(was) } }
    /** Extra faces addressed by weight codes ≥ 10: 10 Amiri Quran, 11 Scheherazade New, 12 Vazirmatn regular (ignores the user font). */
    @Volatile var assets: android.content.res.AssetManager? = null
    private val specials = HashMap<Int, Typeface>()
    fun special(w: Int): Typeface = synchronized(specials) { specials.getOrPut(w) {
        val a = assets ?: return@getOrPut face(0)
        try { when (w) { 10 -> Typeface.createFromAsset(a, "fonts/AmiriQuran.ttf"); 11 -> appCtx?.let { naskh(it) } ?: face(0); 13 -> Typeface.createFromAsset(a, "fonts/Vazirmatn-Bold.ttf"); 14 -> Typeface.create(appCtx?.let { naskh(it) } ?: face(0), Typeface.BOLD); 15 -> Typeface.DEFAULT; 16 -> Typeface.DEFAULT_BOLD; else -> Typeface.createFromAsset(a, "fonts/Vazirmatn-Regular.ttf") } } catch (_: Exception) { face(0) }
    } }

    /** Copies a picked document into filesDir/fonts and validates that it parses as a font. Returns stored file name or null. */
    fun importFont(ctx: Context, uri: android.net.Uri, displayName: String): String? {
        val dir = File(ctx.filesDir, "fonts"); dir.mkdirs()
        val ext = if (displayName.lowercase().endsWith(".otf")) ".otf" else ".ttf"
        val name = "user_" + System.currentTimeMillis() + ext
        val out = File(dir, name)
        ctx.contentResolver.openInputStream(uri)?.use { inp -> out.outputStream().use { inp.copyTo(it) } } ?: return null
        return try {
            val tf = Typeface.createFromFile(out)
            if (tf == null || tf == Typeface.DEFAULT) throw IllegalArgumentException("not a font")
            File(dir, "$name.label").writeText(displayName.substringBeforeLast('.')); name
        } catch (e: Exception) { out.delete(); null }
    }

    /** Imported fonts (file, label), newest first. */
    fun list(ctx: Context): List<Pair<String, String>> = (File(ctx.filesDir, "fonts").listFiles() ?: emptyArray())
        .filter { it.name.endsWith(".ttf") || it.name.endsWith(".otf") }.sortedByDescending { it.lastModified() }
        .map { f -> f.name to (File(f.parentFile, f.name + ".label").takeIf { it.exists() }?.readText() ?: f.name) }
    fun delete(ctx: Context, file: String) { val d = File(ctx.filesDir, "fonts"); File(d, file).delete(); File(d, "$file.label").delete() }
}

/** android.graphics.Canvas backend of [G2] (dp units; the host applies density scaling). */
class AndroidG2(val ctx: Context, var canvas: Canvas, val density: Float, override val width: Float, override val height: Float,
                /** 13.2.1: a G2 created off the main thread (widget / notification renders) is isolated by default — it never shares the UI
                 *  thread's shader / shadow / layer caches (LRU maps that are not thread-safe; layer bitmaps get recycled). */
                val isolated: Boolean = android.os.Looper.myLooper() !== android.os.Looper.getMainLooper()) : G2 {
    /** v10: an [isolated] G2 (render-thread backdrop) owns private shader/shadow/layer caches, so the UI thread's shared LRU maps are never
     *  touched (or their bitmaps recycled) from two threads. */
    init { installTexLoader(ctx); if (!isolated) ir.nojum.calendar.gfx.ui.Ui.pxPerDp = density }
    private val shM: LinkedHashMap<Long, Shader> = if (isolated) object : LinkedHashMap<Long, Shader>(64, .75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<Long, Shader>?) = size > 200 } else shaders
    private val sdM: LinkedHashMap<Long, Bitmap> = if (isolated) object : LinkedHashMap<Long, Bitmap>(8, .75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<Long, Bitmap>?) = size > 8 } else shadows
    private val lyM: LinkedHashMap<String, Bitmap> = if (isolated) LinkedHashMap(128, .75f, true) else layers
    private var isoPx = 0L
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val textP = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
    private val bmpP = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val rf = RectF(); private val path = Path()
    // #105: reused per-draw scratch objects (Paint.getFontMetrics() / Rect() / arrays allocated on every text/shadow call → GC hitches on device)
    private val fmR = Paint.FontMetrics(); private val sSrc = Rect(); private val sDst = RectF(); private val sXs = FloatArray(4); private val sYs = FloatArray(4); private val sUs = IntArray(4)
    private var alpha = 1f
    private val alphaStack = ArrayList<Float>()

    companion object {
        /** review L3: while a widget renders, every text drawn on this thread is collected here so the widget's ImageView gets the
         *  real rendered text as its runtime contentDescription (TalkBack otherwise reads nothing / a static label). */
        private val spokenTL = ThreadLocal<StringBuilder?>()
        /** perf: open collectors on any thread; 0 while the UI draws → [spoke] returns without touching the ThreadLocal */
        private val collectors = java.util.concurrent.atomic.AtomicInteger(0)
        fun <T> collectingText(block: () -> T): Pair<T, String> {
            val sb = StringBuilder(); val prev = spokenTL.get(); spokenTL.set(sb); collectors.incrementAndGet()
            try { return block() to sb.toString() } finally { spokenTL.set(prev); collectors.decrementAndGet() }
        }
        private fun spoke(s: String) { if (collectors.get() == 0) return; val sb = spokenTL.get() ?: return; val t = s.replace('\n', ' ').trim(); if (t.isEmpty() || sb.length > 600) return
            if (sb.isNotEmpty()) sb.append("، "); sb.append(t) }
        private val layers = LinkedHashMap<String, Bitmap>(64, .75f, true)
        private var layerPx = 0L
        /** Pixel budget for cached layers (cards, nebula): ~20 M px ≈ 80 MB of native bitmap memory. */
        private const val LAYER_BUDGET = 20_000_000L
        private val planets = object : LinkedHashMap<String, Bitmap>(32, .75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<String, Bitmap>?) = size > 40 }
        private val texPix = HashMap<String, Triple<IntArray, Int, Int>>()
        /** v13: off-thread pixel buffers (G2.async): finished bitmaps (LRU, never recycled while possibly in a frame) + last per prefix. */
        // v13.1.2 (sky-tab freeze): bounded by BYTES (48 MB) instead of 14 entries — the sky tab alone keeps ~9 globe/moon slots alive and
        // with the home tab's slots a 14-entry LRU evicted bitmaps that were still on screen, so they were re-rendered, each finish bumped
        // Ui.cacheGen (re-raster of every cached tile) and evicted the next one: an endless render loop that froze the tab.
        private var asyncBytes = 0L
        private val asyncDone = object : LinkedHashMap<String, Bitmap>(32, .75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<String, Bitmap>?): Boolean {
            if ((asyncBytes > ASYNC_BUDGET || size > 64) && e != null) { asyncBytes -= e.value.byteCount.toLong(); return true }; return false } }
        private const val ASYNC_BUDGET = 48L shl 20
        private val asyncLast = HashMap<String, Bitmap>()
        private val asyncBusy = HashSet<String>()
        /** v13.1: ONE low-priority worker (THREAD_PRIORITY_BACKGROUND) for every off-thread render (globes, planets); a queued job whose
         *  result nobody asked for in the last 1.5 s (the tab was left) is dropped before it starts. */
        private val asyncPool: java.util.concurrent.ExecutorService = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread({ try { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND) } catch (_: Throwable) {}; r.run() }, "nj-render").apply { isDaemon = true } }
        private val lastReq = HashMap<String, Long>()
        /** Coalesced cache invalidation: many renders finishing together re-raster the cached cards ONCE (≤ every 150 ms). */
        private val main = android.os.Handler(android.os.Looper.getMainLooper())
        @Volatile private var bumpPending = false; @Volatile private var lastBump = 0L
        private fun bump() { if (bumpPending) return; val now = android.os.SystemClock.uptimeMillis(); val wait = (150L - (now - lastBump)).coerceAtLeast(0L)
            bumpPending = true; main.postDelayed({ bumpPending = false; lastBump = android.os.SystemClock.uptimeMillis(); Ui.dataChanged() }, wait) }
        /** Disk copies of the last render per slot (prefix) → shown at once on a cold start while the fresh one renders. */
        @Volatile var diskDir: java.io.File? = null
        private val diskTried = HashSet<String>()
        /** v13: texture pixels for the CPU globe renderer (decoded on the worker, bilinear-sampled; mip level chosen by maxW). */
        fun installTexLoader(ctx: Context) { if (ir.nojum.calendar.gfx.ui.TexPix.loader != null) return
            val app = ctx.applicationContext
            // v13.1.2: vector art (res/drawable/art_*.xml) read from the compiled XML, drawn by gfx.ui.VecArt with the M3 roles
            ir.nojum.calendar.gfx.ui.VecArt.source = { name -> val id = app.resources.getIdentifier(name, "drawable", app.packageName)
                if (id == 0) null else app.resources.getXml(id).use { x -> val out = ArrayList<Map<String, String>>()
                    while (x.next() != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) if (x.eventType == org.xmlpull.v1.XmlPullParser.START_TAG) {
                        val a = HashMap<String, String>(); a["_tag"] = x.name; for (i in 0 until x.attributeCount) a[x.getAttributeName(i)] = x.getAttributeValue(i) ?: ""; out += a }
                    out } }
            diskDir = java.io.File(app.cacheDir, "rcache")
            ir.nojum.calendar.gfx.ui.TexPix.loader = { asset, maxW ->
                val probe = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                app.assets.open(asset).use { BitmapFactory.decodeStream(it, null, probe) }
                var s = 1; while (probe.outWidth / (s * 2) >= maxW) s *= 2
                val b = app.assets.open(asset).use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s; inPreferredConfig = Bitmap.Config.ARGB_8888 }) }
                if (b == null) null else { val a = IntArray(b.width * b.height); b.getPixels(a, 0, b.width, 0, 0, b.width, b.height); val t = ir.nojum.calendar.gfx.ui.Tex(a, b.width, b.height); b.recycle(); t }
            } }
        private val images = HashMap<String, Bitmap>()
        private val blurs = HashMap<Int, BlurMaskFilter>()
        private val EMPTY: Bitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ALPHA_8)
        private val net = object : LinkedHashMap<String, Bitmap>(32, .75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<String, Bitmap>?) = size > 60 }
        private val loadingNet = HashSet<String>()
        private val tlayouts = object : LinkedHashMap<String, android.text.StaticLayout>(64, .75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<String, android.text.StaticLayout>?) = size > 300 }
        /** 13.2.1 flicker fix: background renders (widgets, notification) keep their OWN text-layout cache. They shared the UI's map
         *  (an access-ordered LinkedHashMap, not thread-safe) and its StaticLayout objects, whose paint colour each draw rewrites —
         *  a widget render on a worker could recolour / corrupt text the UI thread was drawing in the same moment. */
        private val tlayoutsBg = ThreadLocal.withInitial { object : LinkedHashMap<String, android.text.StaticLayout>(32, .75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<String, android.text.StaticLayout>?) = size > 120 } }
        private val mainLooper = android.os.Looper.getMainLooper()
        private fun layoutMap(): LinkedHashMap<String, android.text.StaticLayout> = if (android.os.Looper.myLooper() === mainLooper) tlayouts else tlayoutsBg.get()
        fun clearCaches() { layers.clear(); layerPx = 0; planets.clear(); shaders.clear(); shadows.clear() }
        /** Gradient shaders are immutable and positioned in local coords, so the same card re-uses its shader every frame (no per-frame allocation → no GC hitches while scrolling). */
        private val shaders = object : LinkedHashMap<Long, Shader>(256, .75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<Long, Shader>?) = size > 600 }
        /** Pre-blurred rounded-rect shadows drawn as 9-slices (BlurMaskFilter per frame is the most expensive call on HWUI). */
        private val shadows = object : LinkedHashMap<Long, Bitmap>(32, .75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<Long, Bitmap>?) = size > 48 }
    }

    /** #105: alpha bucket for cached text layouts — only needed when a harakat span colour differs (span colours are baked in). */
    private fun aKey(color: Int, harakat: Int, spans: Boolean = harakat != color): Int = if (!spans || alpha >= 1f) 8 else (alpha * 8f).toInt()
    private fun ca(c: Int): Int = if (alpha >= 1f) c else (((c ushr 24) * alpha).toInt().coerceIn(0, 255) shl 24) or (c and 0xFFFFFF)
    private fun cols(c: IntArray) = IntArray(c.size) { ca(c[it]) }
    /** v12.0.11 (items 10/40a): gradient shaders are built from the RAW colours and the current fade is applied as paint alpha, so a
     *  fading section/page re-uses its cached shaders instead of allocating a new gradient for every alpha step of every frame. */
    private fun pa(): Int = (alpha * 255f).toInt().coerceIn(0, 255)
    private fun stops(c: IntArray, s: FloatArray?) = s ?: FloatArray(c.size) { if (c.size == 1) 0f else it.toFloat() / (c.size - 1) }

    private fun gkey(kind: Int, a: Float, b: Float, c: Float, d: Float, cs: IntArray, st: FloatArray?): Long {
        var h = kind.toLong() * 1_000_003L
        h = h * 31 + a.toRawBits(); h = h * 31 + b.toRawBits(); h = h * 31 + c.toRawBits(); h = h * 31 + d.toRawBits()
        for (x in cs) h = h * 31 + x; if (st != null) for (x in st) h = h * 31 + x.toRawBits()
        return h
    }
    private fun linear(x0: Float, y0: Float, x1: Float, y1: Float, colors: IntArray, st: FloatArray?): Shader {
        val k = gkey(1, x0, y0, x1, y1, colors, st)
        return shM[k] ?: LinearGradient(x0, y0, x1, y1, colors.clone(), st?.let { stops(colors, it) } ?: stops(colors, null), Shader.TileMode.CLAMP).also { shM[k] = it }
    }
    override fun visible(x: Float, y: Float, w: Float, h: Float): Boolean = !canvas.quickReject(x, y, x + w, y + h)

    override fun rect(x: Float, y: Float, w: Float, h: Float, color: Int) { fill.shader = null; fill.color = ca(color); canvas.drawRect(x, y, x + w, y + h, fill) }
    override fun rrect(x: Float, y: Float, w: Float, h: Float, r: Float, color: Int) { fill.shader = null; fill.color = ca(color); rf.set(x, y, x + w, y + h); canvas.drawRoundRect(rf, r, r, fill) }
    override fun strokeRRect(x: Float, y: Float, w: Float, h: Float, r: Float, sw: Float, color: Int) { stroke.shader = null; stroke.color = ca(color); stroke.strokeWidth = sw; rf.set(x, y, x + w, y + h); canvas.drawRoundRect(rf, r, r, stroke) }
    override fun gradRRect(x: Float, y: Float, w: Float, h: Float, r: Float, x0: Float, y0: Float, x1: Float, y1: Float, colors: IntArray, stops: FloatArray?) {
        if (w <= 0 || h <= 0) return
        fill.shader = linear(x0, y0, x1, y1, colors, stops); fill.color = -1; fill.alpha = pa()
        rf.set(x, y, x + w, y + h); canvas.drawRoundRect(rf, r, r, fill); fill.shader = null
    }
    override fun gradStrokeRRect(x: Float, y: Float, w: Float, h: Float, r: Float, sw: Float, x0: Float, y0: Float, x1: Float, y1: Float, colors: IntArray) {
        stroke.shader = linear(x0, y0, x1, y1, colors, null); stroke.color = -1; stroke.alpha = pa(); stroke.strokeWidth = sw
        rf.set(x, y, x + w, y + h); canvas.drawRoundRect(rf, r, r, stroke); stroke.shader = null
    }
    override fun radial(cx: Float, cy: Float, r: Float, colors: IntArray, stops: FloatArray?) {
        if (r <= 0) return
        // v7: one unit-radius shader per colour ramp, positioned by the canvas matrix. The old key included the centre, so every
        // moving glow (stars, particles, Milky Way, clouds) allocated a new RadialGradient each frame → GC hitches while scrolling.
        val k = gkey(2, 0f, 0f, 1f, 0f, colors, stops)
        fill.shader = shM[k] ?: RadialGradient(0f, 0f, 1f, colors.clone(), stops(colors, stops), Shader.TileMode.CLAMP).also { shM[k] = it }; fill.color = -1; fill.alpha = pa()
        canvas.save(); canvas.translate(cx, cy); canvas.scale(r, r); canvas.drawCircle(0f, 0f, 1f, fill); canvas.restore(); fill.shader = null
    }
    override fun shadowRRect(x: Float, y: Float, w: Float, h: Float, r: Float, blur: Float, color: Int, dy: Float) {
        if (Ui.lite || w <= 0 || h <= 0) return
        // 9-slice of a pre-blurred alpha mask: corner size = r + blur, tinted by the paint colour (ALPHA_8 bitmap)
        val rr = r.coerceAtMost(minOf(w, h) / 2f); val c = rr + blur * 2f
        val k = (Math.round(rr * 4).toLong() shl 20) or Math.round(blur * 4).toLong() or (Math.round(density * 8).toLong() shl 40)
        val bm = sdM[k] ?: run {
            val side = ((c * 2 + 2) * density).toInt().coerceAtLeast(4)
            val b = Bitmap.createBitmap(side, side, Bitmap.Config.ALPHA_8); val cv = Canvas(b)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = -1; maskFilter = BlurMaskFilter(blur * density, BlurMaskFilter.Blur.NORMAL) }
            val inset = blur * 2f * density
            cv.drawRoundRect(RectF(inset, inset, side - inset, side - inset), rr * density, rr * density, p)
            // punch the inside out (OUTER-style) so translucent cards don't show a dark core
            val clr = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR) }
            cv.drawRoundRect(RectF(inset, inset, side - inset, side - inset), rr * density, rr * density, clr)
            b.also { sdM[k] = it }
        }
        val sp = bmpP; val oc = sp.color; sp.color = ca(color)
        val bs = bm.width; val cs = (c * density).toInt().coerceAtMost(bs / 2)
        val L = x - blur * 2f; val T = y + dy - blur * 2f; val R = x + w + blur * 2f; val B = y + h + dy + blur * 2f
        val cw = minOf(c, (R - L) / 2f); val ch = minOf(c, (B - T) / 2f)
        val xs = sXs; xs[0] = L; xs[1] = L + cw; xs[2] = R - cw; xs[3] = R; val ys = sYs; ys[0] = T; ys[1] = T + ch; ys[2] = B - ch; ys[3] = B
        val us = sUs; us[0] = 0; us[1] = cs; us[2] = bs - cs; us[3] = bs
        val src = sSrc; val dst = sDst   // #105: no per-frame allocation
        for (i in 0..2) for (j in 0..2) {
            if (i == 1 && j == 1) continue
            if (xs[i + 1] - xs[i] <= 0f || ys[j + 1] - ys[j] <= 0f) continue
            src.set(us[i], us[j], us[i + 1], us[j + 1]); dst.set(xs[i], ys[j], xs[i + 1], ys[j + 1])
            canvas.drawBitmap(bm, src, dst, sp)
        }
        sp.color = oc; sp.alpha = 255
    }
    override fun circle(cx: Float, cy: Float, r: Float, color: Int) { fill.shader = null; fill.color = ca(color); canvas.drawCircle(cx, cy, r, fill) }
    override fun strokeCircle(cx: Float, cy: Float, r: Float, sw: Float, color: Int) { stroke.shader = null; stroke.color = ca(color); stroke.strokeWidth = sw; canvas.drawCircle(cx, cy, r, stroke) }
    override fun strokeArc(cx: Float, cy: Float, r: Float, startDeg: Float, sweepDeg: Float, sw: Float, color: Int, round: Boolean) {
        stroke.shader = null; stroke.color = ca(color); stroke.strokeWidth = sw; stroke.strokeCap = if (round) Paint.Cap.ROUND else Paint.Cap.BUTT
        rf.set(cx - r, cy - r, cx + r, cy + r); canvas.drawArc(rf, startDeg, sweepDeg, false, stroke); stroke.strokeCap = Paint.Cap.BUTT
    }
    override fun line(x1: Float, y1: Float, x2: Float, y2: Float, sw: Float, color: Int, round: Boolean) {
        stroke.shader = null; stroke.color = ca(color); stroke.strokeWidth = sw; stroke.strokeCap = if (round) Paint.Cap.ROUND else Paint.Cap.BUTT
        canvas.drawLine(x1, y1, x2, y2, stroke); stroke.strokeCap = Paint.Cap.BUTT
    }
    private fun toPath(p: Path2): Path {
        val n = p.native; if (n is Path && p.nativeN == p.ops.size) return n
        if (++p.uses >= 2) { val np = Path(); buildPath(np, p); p.native = np; p.nativeN = p.ops.size; return np }
        path.reset(); buildPath(path, p); return path }
    private fun buildPath(path: Path, p: Path2) { p.replay({ x, y -> path.moveTo(x, y) }, { x, y -> path.lineTo(x, y) }, { a, b, x, y -> path.quadTo(a, b, x, y) }, { a, b, c, d, x, y -> path.cubicTo(a, b, c, d, x, y) }, { path.close() }) }
    override fun clipPath(p: Path2) { canvas.clipPath(toPath(p)) }
    override fun fillPath(p: Path2, color: Int) { fill.shader = null; fill.color = ca(color); canvas.drawPath(toPath(p), fill) }
    override fun strokePath(p: Path2, sw: Float, color: Int) { stroke.shader = null; stroke.color = ca(color); stroke.strokeWidth = sw; stroke.strokeJoin = Paint.Join.ROUND; stroke.strokeCap = Paint.Cap.ROUND; canvas.drawPath(toPath(p), stroke); stroke.strokeCap = Paint.Cap.BUTT }

    private fun tp(size: Float, weight: Int, color: Int, align: Int): Paint {
        textP.typeface = if (weight >= 10) FontManager.special(weight) else FontManager.face(Theme.w(weight)); textP.textSize = Theme.ts(size); textP.color = ca(color)
        textP.textAlign = when (align) { -1 -> Paint.Align.LEFT; 1 -> Paint.Align.RIGHT; else -> Paint.Align.CENTER }
        return textP
    }
    private var fitL = Float.NEGATIVE_INFINITY; private var fitR = Float.POSITIVE_INFINITY
    private val fitStack = ArrayList<Float>()
    override fun setFit(l: Float, r: Float) { fitL = l; fitR = r }
    /** v10: one autosize step only; NEVER ellipsizes (the user's rule: no «…» anywhere). Layouts are sized so this step is rarely
     *  needed; the JVM checker fails the build when a text needs more.
     *  review M2: the text keeps the size the user's font scale (phone font size × in-app «اندازه‌ی نوشته») gave it unless it truly
     *  overflows its fit bounds (more than half a pixel), and then it shrinks by exactly the amount that makes it fit — no extra
     *  margin, no fixed «80 % of the enlarged size» step that threw away most of the enlargement. The floor is 80 % of the
     *  designed size [size] (or of the scaled size when the user made text smaller), so an enlarged text is never drawn smaller
     *  than an un-enlarged one would be in the same place. */
    private fun fit(t: String, x: Float, align: Int, p: Paint, size: Float): String {
        if (fitL == Float.NEGATIVE_INFINITY && fitR == Float.POSITIVE_INFINITY) return t
        val avail = when (align) { 1 -> x - fitL; -1 -> fitR - x; else -> 2f * minOf(x - fitL, fitR - x) }
        if (!avail.isFinite() || avail < 12f) return t
        val w0 = p.measureText(t); if (w0 <= avail + .5f) return t
        val cur = p.textSize; val floor = .8f * minOf(size, cur)
        p.textSize = maxOf(cur * (avail / w0), floor)
        return t
    }
    override fun text(s: String, x: Float, y: Float, size: Float, color: Int, align: Int, weight: Int) {
        if (s.isEmpty()) return
        spoke(s)
        val p = tp(size, weight, color, align); val t = fit(Fa.norm(s, weight), x, align, p, size); val fm = fmR; p.getFontMetrics(fm)
        canvas.drawText(t, x, y - (fm.ascent + fm.descent) / 2f, p)
    }
    override fun textWidth(s: String, size: Float, weight: Int): Float = tp(size, weight, -1, -1).measureText(Fa.norm(s, weight))
    override fun glowText(s: String, x: Float, y: Float, size: Float, color: Int, glow: Int, radius: Float, align: Int, weight: Int) {
        spoke(s)
        val p = tp(size, weight, color, align); val t = fit(Fa.norm(s, weight), x, align, p, size); val fm = fmR; p.getFontMetrics(fm); val by = y - (fm.ascent + fm.descent) / 2f
        if (Ui.lite) { canvas.drawText(t, x, by, p); return }
        p.setShadowLayer(radius, 0f, 0f, ca(glow)); canvas.drawText(t, x, by, p); p.clearShadowLayer(); canvas.drawText(t, x, by, p)
    }

    override fun tashkeel(s: String, x: Float, y: Float, size: Float, color: Int, harakat: Int, align: Int, weight: Int) {
        if (s.isEmpty()) return
        spoke(s)
        val key = "$s|${Theme.ts(size)}|$color|$harakat|$weight|${aKey(color, harakat, true)}"   /* 13.2.1: effective size (phone font scale applies on the UI thread only) */   /* #105: key had the live alpha → new StaticLayout every fade frame */
        val lay = layoutMap().getOrPut(key) {
            val sp = android.text.SpannableString(s)
            var i = 0
            while (i < s.length) { val c = s[i]
                if (c in '\u064B'..'\u065F' || c == '\u0670' || c in '\u06D6'..'\u06ED') { var k = i; while (k < s.length && (s[k] in '\u064B'..'\u065F' || s[k] == '\u0670' || s[k] in '\u06D6'..'\u06ED')) k++
                    sp.setSpan(android.text.style.ForegroundColorSpan(ca(harakat)), i, k, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE); i = k } else i++ }
            val tpp = android.text.TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = if (weight >= 10) FontManager.special(weight) else FontManager.face(Theme.w(weight)); textSize = Theme.ts(size); this.color = ca(color) }
            val wd = kotlin.math.ceil(android.text.Layout.getDesiredWidth(sp, tpp)).toInt() + 2
            android.text.StaticLayout.Builder.obtain(sp, 0, sp.length, tpp, wd).setIncludePad(false).setTextDirection(android.text.TextDirectionHeuristics.RTL).build()
        }
        val lw = lay.width.toFloat(); val lh = lay.height.toFloat()
        val left = when (align) { 1 -> x - lw; -1 -> x; else -> x - lw / 2 }
        lay.paint.color = ca(color); canvas.save(); canvas.translate(left, y - lh / 2f); lay.draw(canvas); canvas.restore()
    }

    override fun textBlock(s: String, x: Float, y: Float, width: Float, size: Float, color: Int, harakat: Int, weight: Int, lineMult: Float, align: Int, draw: Boolean): Float {
        if (s.isEmpty() || width < 8f) return 0f
        if (draw) spoke(s)
        val key = "B|$s|${Theme.ts(size)}|$color|$harakat|$weight|${aKey(color, harakat)}|${width.toInt()}|$lineMult|$align"   /* #105 */
        val lay = layoutMap().getOrPut(key) {
            val sp = android.text.SpannableString(s)
            if (harakat != color) { var i = 0
                while (i < s.length) { val c = s[i]
                    if (c in '\u064B'..'\u065F' || c == '\u0670' || c in '\u06D6'..'\u06ED') { var k = i; while (k < s.length && (s[k] in '\u064B'..'\u065F' || s[k] == '\u0670' || s[k] in '\u06D6'..'\u06ED')) k++
                        sp.setSpan(android.text.style.ForegroundColorSpan(ca(harakat)), i, k, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE); i = k } else i++ } }
            val tpp = android.text.TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = if (weight >= 10) FontManager.special(weight) else FontManager.face(Theme.w(weight)); textSize = Theme.ts(size); this.color = ca(color) }
            val fm = tpp.fontMetrics; val natural = fm.descent - fm.ascent
            val extra = (Theme.ts(size) * lineMult - natural).coerceAtLeast(0f)
            val b = android.text.StaticLayout.Builder.obtain(sp, 0, sp.length, tpp, width.toInt().coerceAtLeast(1))
                .setIncludePad(true).setLineSpacing(extra, 1f).setTextDirection(android.text.TextDirectionHeuristics.FIRSTSTRONG_RTL)
                .setAlignment(when (align) { 0 -> android.text.Layout.Alignment.ALIGN_CENTER; -1 -> android.text.Layout.Alignment.ALIGN_OPPOSITE; else -> android.text.Layout.Alignment.ALIGN_NORMAL })
                .setBreakStrategy(android.text.Layout.BREAK_STRATEGY_HIGH_QUALITY)
            if (Build.VERSION.SDK_INT >= 28) b.setUseLineSpacingFromFallbacks(true)
            if (Build.VERSION.SDK_INT >= 26 && align == 1) b.setJustificationMode(android.text.Layout.JUSTIFICATION_MODE_INTER_WORD)
            b.build()
        }
        if (draw) { lay.paint.color = ca(color); canvas.save(); canvas.translate(x, y); lay.draw(canvas); canvas.restore() }
        return lay.height.toFloat()
    }

    override fun netImage(url: String, x: Float, y: Float, w: Float, h: Float, radius: Float): Boolean {
        val b = synchronized(net) { net[url] } ?: run { fetchNet(url); return false }
        if (b === EMPTY) return false
        canvas.save(); rf.set(x, y, x + w, y + h); path.reset(); path.addRoundRect(rf, radius, radius, Path.Direction.CW); canvas.clipPath(path)
        // centre-crop
        val sr = b.width.toFloat() / b.height; val dr = w / h
        val src = if (sr > dr) { val cw = b.height * dr; Rect(((b.width - cw) / 2).toInt(), 0, ((b.width + cw) / 2).toInt(), b.height) } else { val ch = b.width / dr; Rect(0, ((b.height - ch) / 2).toInt(), b.width, ((b.height + ch) / 2).toInt()) }
        bmpP.alpha = (alpha * 255).toInt().coerceIn(0, 255); canvas.drawBitmap(b, src, rf, bmpP); bmpP.alpha = 255; canvas.restore(); return true
    }
    private fun fetchNet(url: String) {
        synchronized(net) { if (net.containsKey(url) || loadingNet.contains(url) || loadingNet.size > 6) return; loadingNet += url }
        Thread {
            var bmp: Bitmap? = null
            try {
                val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
                c.connectTimeout = 8000; c.readTimeout = 12000; c.setRequestProperty("User-Agent", "Mozilla/5.0")
                val bytes = c.inputStream.use { it.readBytes() }
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
                var s = 1; while (o.outWidth / (s * 2) >= 480) s *= 2
                bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = s })
            } catch (_: Throwable) {}
            synchronized(net) { net[url] = bmp ?: EMPTY; loadingNet -= url }
            Ui.frame(); Ui.poke?.invoke()
        }.apply { isDaemon = true }.start()
    }

    private fun decode(asset: String, maxW: Int): Bitmap {
        val probe = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        fun open(): java.io.InputStream = if (asset.startsWith("/")) java.io.File(asset).inputStream() else ctx.assets.open(asset)   // v12.0.9: user photo (photo-with-text)
        open().use { BitmapFactory.decodeStream(it, null, probe) }
        var s = 1; while (probe.outWidth / (s * 2) >= maxW) s *= 2
        return open().use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s }) }!!.also { it.setHasMipMap(true) }   // v13: mipmapped (smooth when drawn small)
    }
    override fun image(asset: String, x: Float, y: Float, w: Float, h: Float, alpha: Float, circle: Boolean) {
        val b = images.getOrPut(asset) { decode(asset, 1024) }
        bmpP.alpha = (alpha * this.alpha * 255).toInt().coerceIn(0, 255)
        canvas.save(); if (circle) { path.reset(); path.addOval(x, y, x + w, y + h, Path.Direction.CW); canvas.clipPath(path) }
        rf.set(x, y, x + w, y + h); canvas.drawBitmap(b, null, rf, bmpP); canvas.restore(); bmpP.alpha = 255
    }
    override fun planet(asset: String, cx: Float, cy: Float, r: Float, lightDeg: Float, phase: Float, rotDeg: Float) {
        val px = (r * 2 * density).toInt().coerceIn(4, 1024)
        val key = "$asset|$px|${lightDeg.toInt()}|${(phase * 200).toInt()}|${rotDeg.toInt()}"
        // v13.1: sphere thumbnails are rendered on the background worker (was: texture decode + raster on the UI thread → the sky
        // tab froze while its planet list appeared); a tinted disc stands in for the first frames.
        val bmp = synchronized(planets) { planets[key] }
        if (bmp == null) {
            val start = synchronized(asyncDone) { asyncBusy.add("pl|$key") }
            if (start) asyncPool.execute {
                try { val tw0 = if (px > 300) 2048 else 1024
                    val (t, tw, th) = synchronized(texPix) { texPix["$asset@$tw0"] } ?: run { val b = decode(asset, tw0); val sb = Bitmap.createScaledBitmap(b, tw0, tw0 / 2, true)
                        val a = IntArray(tw0 * tw0 / 2); sb.getPixels(a, 0, tw0, 0, 0, tw0, tw0 / 2); if (sb != b) sb.recycle(); b.recycle(); Triple(a, tw0, tw0 / 2).also { tp -> synchronized(texPix) { if (texPix.size > 6) texPix.clear(); texPix["$asset@$tw0"] = tp } } }
                    val pix = SphereRaster.render(t, tw, th, px, lightDeg, phase, rotDeg, if (asset.contains("earth")) 0xFF6FB6FF.toInt() else 0)
                    val nb = Bitmap.createBitmap(pix, px, px, Bitmap.Config.ARGB_8888).also { it.prepareToDraw() }
                    synchronized(planets) { planets[key] = nb } } catch (_: Throwable) {}
                synchronized(asyncDone) { asyncBusy.remove("pl|$key") }; bump() }
            bmpP.color = 0xFF2B2E3A.toInt(); bmpP.alpha = (alpha * 255).toInt(); canvas.drawCircle(cx, cy, r, bmpP); bmpP.alpha = 255; return
        }
        bmpP.alpha = (alpha * 255).toInt(); rf.set(cx - r, cy - r, cx + r, cy + r); canvas.drawBitmap(bmp, null, rf, bmpP); bmpP.alpha = 255
    }
    override fun async(key: String, pw: Int, ph: Int, x: Float, y: Float, w: Float, h: Float, alpha: Float, produce: () -> IntArray?): Boolean {
        val pre = key.substringBefore('|')
        val tNow = android.os.SystemClock.uptimeMillis()
        val bmp = synchronized(asyncDone) {
            lastReq[key] = tNow
            asyncDone[key] ?: asyncLast[pre] ?: run {
                // cold start: the last render of this slot from disk (small WebP, a few ms) is shown at once
                val dir = diskDir; if (dir != null && diskTried.add(pre)) try { val f = java.io.File(dir, "$pre.webp")
                    if (f.isFile) BitmapFactory.decodeFile(f.path)?.also { asyncLast[pre] = it } else null } catch (_: Throwable) { null } else null } }
        if (synchronized(asyncDone) { !asyncDone.containsKey(key) && asyncBusy.add(key) }) asyncPool.execute {
            var b: Bitmap? = null
            val fresh = synchronized(asyncDone) { android.os.SystemClock.uptimeMillis() - (lastReq[key] ?: 0L) < 1500L }
            if (fresh) try { val px = produce(); if (px != null && px.size >= pw * ph) b = Bitmap.createBitmap(px, pw, ph, Bitmap.Config.ARGB_8888).also { it.prepareToDraw() } } catch (_: Throwable) {}
            synchronized(asyncDone) { asyncBusy.remove(key); if (b != null) { asyncBytes += b.byteCount.toLong(); asyncDone.put(key, b)?.let { o -> asyncBytes -= o.byteCount.toLong() }; asyncLast[pre] = b }; if (lastReq.size > 200) lastReq.clear() }
            if (b != null) { bump()
                val dir = diskDir; if (dir != null) try { dir.mkdirs(); val f = java.io.File(dir, "$pre.tmp")
                    f.outputStream().use { o -> @Suppress("DEPRECATION") b.compress(Bitmap.CompressFormat.WEBP, 88, o) }; f.renameTo(java.io.File(dir, "$pre.webp")) } catch (_: Throwable) {} }
        }
        if (bmp == null || bmp.isRecycled) return false
        bmpP.alpha = (alpha * this.alpha * 255).toInt().coerceIn(0, 255); rf.set(x, y, x + w, y + h); canvas.drawBitmap(bmp, null, rf, bmpP); bmpP.alpha = 255
        return true
    }
    override fun cached(key: String, x: Float, y: Float, w: Float, h: Float, draw: (G2) -> Unit) {
        var b = lyM[key]
        if (b == null || b.isRecycled) {
            val bw = (w * density).toInt().coerceAtLeast(1); val bh = (h * density).toInt().coerceAtLeast(1)
            // a card's older layers (same prefix before '|') are stale: drop them first, then evict least-recently used
            val pre = key.substringBefore('|') + "|"
            // v7: a stale layer of the same card with the same pixel size is re-used (erased + redrawn) instead of recycled and
            // re-allocated — allocation of multi-MB bitmaps was the main stall when a card re-rendered while scrolling.
            var reuse: Bitmap? = null
            if (key.startsWith("gc")) { val it = lyM.entries.iterator(); while (it.hasNext()) { val e = it.next(); if (e.key.startsWith(pre)) {
                if (reuse == null && !e.value.isRecycled && e.value.width == bw && e.value.height == bh) { reuse = e.value; it.remove(); if (isolated) isoPx -= bw.toLong() * bh else layerPx -= bw.toLong() * bh }
                else { if (isolated) isoPx -= e.value.width.toLong() * e.value.height else layerPx -= e.value.width.toLong() * e.value.height; e.value.recycle(); it.remove() } } } }
            // v12.0.11 (item 40a): the render-thread cache is an LRU (≤ 96 layers, ≤ 8 M px) instead of a full clear past 6 entries, so the
            // ~50 star-glow sprites stay cached. Evicted bitmaps are NOT recycled (one may still be referenced by the frame being recorded).
            while (isolated && lyM.isNotEmpty() && (lyM.size >= 96 || isoPx + bw.toLong() * bh > 12_000_000L)) { val e = lyM.entries.iterator().next(); isoPx -= e.value.width.toLong() * e.value.height; lyM.remove(e.key) }
            while (!isolated && lyM.isNotEmpty() && layerPx + bw.toLong() * bh > LAYER_BUDGET) { val e = lyM.entries.iterator().next(); layerPx -= e.value.width.toLong() * e.value.height; e.value.recycle(); lyM.remove(e.key) }
            val bm = reuse?.also { it.eraseColor(0) } ?: try { Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888) } catch (_: OutOfMemoryError) { null }
            if (bm == null) { save(); translate(x, y); draw(this); restore(); return }
            val c = Canvas(bm); c.scale(density, density)
            draw(AndroidG2(ctx, c, density, w, h, isolated)); lyM[key] = bm; if (!isolated) layerPx += bw.toLong() * bh else isoPx += bw.toLong() * bh; b = bm
        }
        // 13.2.1 flicker fix: the layer is blitted 1:1 onto whole device pixels. It used to be stretched into (x, y, w, h) at whatever
        // fractional pixel offset the scroll position gave, so the bitmap was re-sampled differently on every frame of a scroll
        // (text and edges shimmered sharp / soft = «blinking»).
        var dx = x; var dy = y; var dw = w; var dh = h
        try { canvas.getMatrix(snapM); snapM.getValues(snapV)
            if (snapV[1] == 0f && snapV[3] == 0f && snapV[0] > 0f && snapV[4] > 0f) { val sx = snapV[0]; val sy = snapV[4]
                dx = (Math.round(sx * x + snapV[2]) - snapV[2]) / sx; dy = (Math.round(sy * y + snapV[5]) - snapV[5]) / sy
                dw = b.width / sx; dh = b.height / sy } } catch (_: Throwable) {}
        bmpP.alpha = (alpha * 255).toInt(); rf.set(dx, dy, dx + dw, dy + dh); canvas.drawBitmap(b, null, rf, bmpP); bmpP.alpha = 255
    }
    private val snapM = android.graphics.Matrix(); private val snapV = FloatArray(9)
    override fun save() { canvas.save(); alphaStack += alpha; fitStack += fitL; fitStack += fitR }
    override fun restore() { canvas.restore(); alpha = alphaStack.removeAt(alphaStack.size - 1); if (fitStack.size >= 2) { fitR = fitStack.removeAt(fitStack.size - 1); fitL = fitStack.removeAt(fitStack.size - 1) } }
    override fun translate(dx: Float, dy: Float) { canvas.translate(dx, dy); fitL -= dx; fitR -= dx }
    override fun scale(sx: Float, sy: Float) { canvas.scale(sx, sy); if (sx > 0f && sx != 1f) { fitL /= sx; fitR /= sx } }
    override fun rotate(deg: Float) { canvas.rotate(deg); if (deg % 360f != 0f) { fitL = Float.NEGATIVE_INFINITY; fitR = Float.POSITIVE_INFINITY } }
    override fun clipRect(x: Float, y: Float, w: Float, h: Float) { canvas.clipRect(x, y, x + w, y + h) }
    override fun clipRRect(x: Float, y: Float, w: Float, h: Float, r: Float) { path.reset(); path.addRoundRect(x, y, x + w, y + h, r, r, Path.Direction.CW); canvas.clipPath(path) }
    override fun alphaLayer(a: Float) { alpha *= a }
}
