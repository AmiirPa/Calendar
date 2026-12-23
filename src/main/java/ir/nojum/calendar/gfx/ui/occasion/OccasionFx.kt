package ir.nojum.calendar.gfx.ui.occasion

import ir.nojum.calendar.gfx.ui.*

/** A hand-made scene. Draws into a logical frame 360 dp wide × [h] dp (the host scales), at time [t] seconds. */
interface OccScene {
    fun draw(g: G2, w: Float, h: Float, t: Float, c: DayCtx)
}

/**
 * v12.0.12 items #64 / #66 — host of the per-day animated scene (occasion scenes + the daily scene for every other day).
 *
 * Settings (KV keys):
 *  - [KEY_ON]      "fx.occasion"        Boolean, default true  — master toggle (Settings › ظاهر › پویانمایی مناسبت‌ها)
 *  - [KEY_DAILY]   "fx.occasion.daily"  Boolean, default true  — also animate ordinary days (#66); off → only occasion days
 *  - [KEY_QUALITY] "fx.occasion.q"      Int −1 auto (device class), 0 low, 1 medium, 2 high
 *
 * Performance (item #59): particle counts scale with [particleK] (device tier), animation runs only while [visible]
 * (host sets false when the home page is scrolled away / paused / screen off) and not in battery saver; tier 0 draws a single
 * still frame (no vsync loop at all). Draw path allocates nothing: [ctx] is refreshed once a minute by [tick] (outside draw).
 */
object OccasionFx {
    const val KEY_ON = "fx.occasion"; const val KEY_DAILY = "fx.occasion.daily"; const val KEY_QUALITY = "fx.occasion.q"
    /** v13.1.6 «شدت پویانمایی صحنه»: 0 still frame · 1 calm (half speed, fewer particles) · 2 full (default) */
    const val KEY_INTENSITY = "fx.occasion.intensity"
    @JvmStatic var intensity = 2
    @JvmStatic var on = true; @JvmStatic var daily = true; @JvmStatic var qualityPref = -1
    /** device tier 0 low · 1 mid · 2 high (from [tierFor]); [qualityPref] ≥ 0 overrides. */
    @JvmStatic var deviceTier = 2
    @JvmStatic @Volatile var visible = true
    @JvmStatic @Volatile var powerSave = false
    val tier get() = if (qualityPref >= 0) qualityPref.coerceIn(0, 2) else deviceTier
    /** particle multiplier used by every scene. */
    val particleK get() = when (tier) { 0 -> .35f; 1 -> .65f; else -> 1f } * (if (intensity == 1) .55f else 1f)
    /** target frame interval for the host loop (ms); 0 = do not animate (draw one still frame). */
    /** v13.1.5: an occasion day animates in lite mode too (lite still keeps ordinary days as a still frame). */
    val frameIntervalMs get() = if (!on || !visible || powerSave || Ui.saver || Ui.reduceMotion || tier == 0 || (Ui.lite && ctx.occ == Occ.DAILY) || intensity == 0) 0L else if (tier == 1) 33L else 16L
    val animating get() = frameIntervalMs > 0L && current() != null

    fun configure(kv: KV) { on = kv.bool(KEY_ON, true); daily = kv.bool(KEY_DAILY, true); qualityPref = kv.int(KEY_QUALITY, -1); intensity = kv.int(KEY_INTENSITY, 2).coerceIn(0, 2) }

    /** Device class (call once at startup on Android with ActivityManager / Display values). */
    @JvmStatic fun tierFor(lowRam: Boolean, memClassMb: Int, refreshHz: Float, cores: Int): Int = when {
        lowRam || memClassMb < 128 || cores <= 4 -> 0
        memClassMb < 256 || refreshHz < 75f || cores < 8 -> 1
        else -> 2
    }

    val ctx = DayCtx()
    private var lastTick = Long.MIN_VALUE
    /** Refresh "today" (cheap after the first call of a minute). Call from the host before draw, NOT inside the scene. */
    fun tick(ms: Long, offMin: Int, dark: Boolean) {
        ctx.dark = dark
        val m = ms / 60000L; if (m == lastTick) return; lastTick = m
        OccMap.fill(ctx, ms, offMin)
    }

    private val scenes = arrayOfNulls<OccScene>(Occ.values().size)
    fun scene(o: Occ): OccScene = scenes[o.ordinal] ?: create(o).also { scenes[o.ordinal] = it }
    private fun create(o: Occ): OccScene = when (o) {
        Occ.NOWRUZ -> NowruzScene(); Occ.SIZDAH -> SizdahScene(); Occ.CHAHARSHANBE_SURI -> SuriScene()
        Occ.YALDA -> YaldaScene(); Occ.MEHREGAN -> MehreganScene(); Occ.SEPANDARMAZGAN -> SepandScene()
        Occ.MUHARRAM -> MuharramScene(); Occ.MOURNING -> MourningHub()
        // v13.1.6: Tasua (Abbas shrine), Ashura (Imam Husayn shrine), 14–15 Khordad, Arbaeen day, Safar each have their own scene
        Occ.TASUA -> PaintedScene(Shrines2.TASUA); Occ.ASHURA -> PaintedScene(Shrines2.ASHURA); Occ.NATIONAL_MOURNING -> PaintedScene(Shrines2.KHORDAD)
        Occ.ARBAEEN -> ArbaeenHub(); Occ.SAFAR -> PaintedScene(Shrines2.ZAYNAB_MOURN); Occ.FATEMIYEH -> FatemiyehScene()
        Occ.RAMADAN -> RamadanScene(); Occ.QADR -> QadrHub(); Occ.EID_FITR -> FitrScene(); Occ.ARAFA_ADHA -> AdhaScene()
        Occ.GHADIR -> GhadirScene(); Occ.MABATH -> MabathScene(); Occ.NIMEH_SHABAN -> ShabanScene(); Occ.MAWLID -> MawlidHub()
        Occ.BAHMAN22 -> BahmanHub(); Occ.OIL -> PaintedScene(Shrines2.OIL); Occ.DAILY -> DailyScene()
        Occ.REPUBLIC -> RepublicScene(); Occ.KHORRAMSHAHR -> KhorramshahrScene(); Occ.PERSIAN_GULF -> GulfScene(); Occ.SADEH -> SadehScene()
        Occ.TIRGAN -> TirganScene(); Occ.POET -> PoetScene()
    }
    /** the scene for today, or null when switched off (or an ordinary day with [daily] off). */
    fun current(): OccScene? = if (!on || (ctx.occ == Occ.DAILY && !daily)) null else scene(ctx.occ)

    /**
     * Draws today's scene into (x, y, w, h). [tSec] = animation clock in seconds (host keeps it monotonic, frozen when paused).
     * Colours are absolute (the scene has its own light / dark palettes): wrap with G2.exact when the host G2 is a Light/DarkAdapt.
     */
    fun draw(g: G2, x: Float, y: Float, w: Float, h: Float, tSec: Float, radius: Float = 0f): Boolean {
        val s = current() ?: return false
        drawScene(g, s, ctx, x, y, w, h, if (frameIntervalMs == 0L) 2.5f else if (intensity == 1) tSec * .55f else tSec, radius)
        return true
    }
    /** v13.1.6 perf: the scale [drawScene] applies (scene units → dp); [SceneBase] folds it into its cached static layer. */
    @JvmStatic var drawK = 1f
    fun drawScene(g: G2, s: OccScene, c: DayCtx, x: Float, y: Float, w: Float, h: Float, tSec: Float, radius: Float = 0f) {
        val k = w / 360f; drawK = k
        g.save(); g.translate(x, y)
        if (radius > 0f) g.clipRRect(0f, 0f, w, h, radius) else g.clipRect(0f, 0f, w, h)
        g.scale(k, k)
        try { s.draw(g, 360f, h / k, tSec, c) } finally { drawK = 1f }
        g.restore()
    }
}
