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
 * (host sets false when paused / screen off); see [frameIntervalMs] for the rate (v13.1.4: never frozen by lite / saver / tier). Draw path allocates nothing: [ctx] is refreshed once a minute by [tick] (outside draw).
 */
object OccasionFx {
    const val KEY_ON = "fx.occasion"; const val KEY_DAILY = "fx.occasion.daily"; const val KEY_QUALITY = "fx.occasion.q"
    @JvmStatic var on = true; @JvmStatic var daily = true; @JvmStatic var qualityPref = -1
    /** device tier 0 low · 1 mid · 2 high (from [tierFor]); [qualityPref] ≥ 0 overrides. */
    @JvmStatic var deviceTier = 2
    @JvmStatic @Volatile var visible = true
    @JvmStatic @Volatile var powerSave = false
    val tier get() = if (qualityPref >= 0) qualityPref.coerceIn(0, 2) else deviceTier
    /** particle multiplier used by every scene. */
    val particleK get() = when (tier) { 0 -> .35f; 1 -> .65f; else -> 1f }
    /**
     * Target frame interval for the hero loop (ms); 0 = do not animate (draw one still frame).
     * v13.1.4 (owner: «it's a still picture, all these scenes must be animated»): the hero scene used to be frozen at a fixed t in
     * graphics-lite (the DEFAULT), on tier-0 phones and in battery saver, and the host stopped ambient frames 10–20 s after the last
     * touch. Now it animates whenever it is drawn on screen: ≤ 30 fps, 15 fps in battery saver / «ملایم» / tier 0 (lower rate, never
     * frozen). Still only with the phone's «remove animations» / in-app reduce-motion, «پویانمایی» off (master or level خاموش), or
     * when the activity is not visible ([visible]); the host stops drawing when the view is hidden or the screen is off, and the
     * scroll view does not draw it when scrolled away.
     */
    val frameIntervalMs: Long get() = when {
        !on || !visible || Ui.reduceMotion || !Motion.master || Motion.level == Motion.OFF -> 0L
        powerSave || Ui.saver || Motion.level == Motion.SOFT || tier == 0 -> 66L
        else -> 33L
    }
    val animating get() = frameIntervalMs > 0L && current() != null
    /** Called by a host painter after drawing the live hero: asks for the next frame at [frameIntervalMs] (no idle stop). */
    fun requestFrame() { if (frameIntervalMs > 0L) { Ui.needHero = true; Ui.ambient() } }
    /** Cache key part of a still hero frame (scene + variant, so a time-limited scene such as 1 Dey's Yalda morning re-renders). */
    fun stillKey(): String = "${ctx.occ}.${ctx.variant}.${ctx.tod}"

    fun configure(kv: KV) { on = kv.bool(KEY_ON, true); daily = kv.bool(KEY_DAILY, true); qualityPref = kv.int(KEY_QUALITY, -1) }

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
        Occ.MUHARRAM, Occ.TASUA, Occ.ASHURA, Occ.MOURNING, Occ.NATIONAL_MOURNING -> MuharramScene()
        Occ.SAFAR, Occ.ARBAEEN -> ArbaeenScene(); Occ.FATEMIYEH -> FatemiyehScene()
        Occ.RAMADAN -> RamadanScene(); Occ.QADR -> QadrScene(); Occ.EID_FITR -> FitrScene(); Occ.ARAFA_ADHA -> AdhaScene()
        Occ.GHADIR -> GhadirScene(); Occ.MABATH -> MabathScene(); Occ.NIMEH_SHABAN -> ShabanScene(); Occ.MAWLID -> MawlidScene()
        Occ.BAHMAN22, Occ.OIL -> NationalScene(); Occ.DAILY -> DailyScene()
    }
    /** the scene for today, or null when switched off (or an ordinary day with [daily] off). */
    fun current(): OccScene? = if (!on || (ctx.occ == Occ.DAILY && !daily)) null else scene(ctx.occ)

    /**
     * Draws today's scene into (x, y, w, h). [tSec] = animation clock in seconds (host keeps it monotonic, frozen when paused).
     * Colours are absolute (the scene has its own light / dark palettes): wrap with G2.exact when the host G2 is a Light/DarkAdapt.
     */
    fun draw(g: G2, x: Float, y: Float, w: Float, h: Float, tSec: Float, radius: Float = 0f): Boolean {
        val s = current() ?: return false
        drawScene(g, s, ctx, x, y, w, h, if (frameIntervalMs == 0L) 2.5f else tSec, radius)
        return true
    }
    fun drawScene(g: G2, s: OccScene, c: DayCtx, x: Float, y: Float, w: Float, h: Float, tSec: Float, radius: Float = 0f) {
        val k = w / 360f
        g.save(); g.translate(x, y)
        if (radius > 0f) g.clipRRect(0f, 0f, w, h, radius) else g.clipRect(0f, 0f, w, h)
        g.scale(k, k)
        s.draw(g, 360f, h / k, tSec, c)
        g.restore()
    }
}
