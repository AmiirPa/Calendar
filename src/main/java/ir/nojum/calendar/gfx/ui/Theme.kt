package ir.nojum.calendar.gfx.ui

/** Key-value persistence (Android: SharedPreferences, JVM: in-memory map). */
interface KV {
    fun str(k: String, def: String): String
    fun int(k: String, def: Int): Int
    fun float(k: String, def: Float): Float
    fun bool(k: String, def: Boolean): Boolean
    fun put(k: String, v: Any?)
    /** Every stored key (backup / reset / per-widget override cleanup). */
    fun keys(): Set<String> = emptySet()
    /** Raw stored value (backup). */
    fun raw(k: String): Any? = null
}

class MemKV : KV {
    val m = HashMap<String, Any?>()
    override fun str(k: String, def: String) = m[k] as? String ?: def
    override fun int(k: String, def: Int) = (m[k] as? Number)?.toInt() ?: def
    override fun float(k: String, def: Float) = (m[k] as? Number)?.toFloat() ?: def
    override fun bool(k: String, def: Boolean) = m[k] as? Boolean ?: def
    override fun put(k: String, v: Any?) { if (v == null) m.remove(k) else m[k] = v }
    override fun keys(): Set<String> = m.keys.toSet()
    override fun raw(k: String): Any? = m[k]
}

/** Typed settings over [KV]; one place for every key the app persists. */
class Settings(val kv: KV) {
    /** v12.1 (#133): the most recent Settings, so code outside a page (notification refresh, widgets) never falls back to the
     *  built-in Tehran place when PlaceStore.init has not run in this process. */
    // review UI-C1 (v12.2): throw-away Settings (clock-style previews over MemKV, widget-config EditKV) no longer overwrite the shared
    // one. The host sets [primary] (MainActivity); otherwise the FIRST Settings of the process over a real store becomes it.
    companion object { @Volatile @JvmStatic var primary: Settings? = null
        @JvmStatic val last: Settings? get() = primary }
    init { if (primary == null && kv.javaClass.simpleName != "EditKV") primary = this }
    var fontScale: Float get() = kv.float("font.scale", 1f); set(v) = kv.put("font.scale", v)
    /** «سبک منوی پایین»: 0 floating capsule (default), 1 icons only, 2 underline tabs, 3 dock, 4 glass bump, 5 spotlight,
     *  6 floating circle, 7 warm frosted glass — see [BottomNav]. */
    var navStyle: Int get() = kv.int("ui.navStyle", 0).coerceIn(0, BottomNav.COUNT - 1); set(v) = kv.put("ui.navStyle", v.coerceIn(0, BottomNav.COUNT - 1))
    /** -1 lighter, 0 normal, 1 heavier — shifts every weight. */
    var fontWeightShift: Int get() = kv.int("font.weight", 0); set(v) = kv.put("font.weight", v)
    /** File name of the user font inside app storage ("" = Vazirmatn). */
    var customFont: String get() = kv.str("font.custom", ""); set(v) = kv.put("font.custom", v)
    var customFontName: String get() = kv.str("font.customName", ""); set(v) = kv.put("font.customName", v)
    var ongoingNotification: Boolean get() = kv.bool("notif.ongoing", true); set(v) = kv.put("notif.ongoing", v)
    var prayerAlerts: Boolean get() = kv.bool("notif.prayer", false); set(v) = kv.put("notif.prayer", v)
    var qamarAlerts: Boolean get() = kv.bool("notif.qamar", true); set(v) = kv.put("notif.qamar", v)
    var persianDigits: Boolean get() = kv.bool("ui.faDigits", true); set(v) = kv.put("ui.faDigits", v)
    var haptics: Boolean get() = kv.bool("ui.haptics", true); set(v) = kv.put("ui.haptics", v)
    var highRefresh: Boolean get() = kv.bool("ui.120hz", true)   /* v13.1: native refresh (90/120 Hz) by default; dropped to 60 Hz in battery saver */   /* v12.0.11 battery (bug 8): off by default — 120 Hz doubles frame work */; set(v) = kv.put("ui.120hz", v)
    /** v12.0.11 (bug 17): immersive full screen (status + navigation bars hidden; a swipe from the edge shows them briefly). */
    var fullscreen: Boolean get() = kv.bool("ui.fullscreen", false); set(v) = kv.put("ui.fullscreen", v)
    // v13.1.5 (owner: «شهر پیش‌فرض نباشد»): no built-in place. Until the user picks a city the name is empty and the coordinates are
    // NaN — every location-based view checks [hasPlace] and shows «شهر را انتخاب کنید» instead of a value (nothing computed for a
    // place the user never chose). test/v13/nocity_gate.sh guards this.
    var placeName: String get() = kv.str("place.name", ""); set(v) = kv.put("place.name", v)
    var lat: Float get() = kv.float("place.lat", Float.NaN); set(v) = kv.put("place.lat", v)
    var lon: Float get() = kv.float("place.lon", Float.NaN); set(v) = kv.put("place.lon", v)
    /** True once the user has chosen a city (search, GPS or a restored place). */
    val hasPlace: Boolean get() = NoCity.has(this)

    // ---- appearance (additive)
    /** 0 low, 1 medium, 2 high, 3 ultra. */
    var quality3d: Int get() = kv.int("gl.quality", 2); set(v) = kv.put("gl.quality", v)
    // ---- calendar
    /** 0 Jalali, 1 Hijri, 2 Gregorian — the big date on Today / widget. */
    var calPrimary: Int get() = kv.int("cal.primary", 0); set(v) = kv.put("cal.primary", v)
    var showHijri: Boolean get() = kv.bool("cal.showHijri", true); set(v) = kv.put("cal.showHijri", v)
    var showGregorian: Boolean get() = kv.bool("cal.showGreg", true); set(v) = kv.put("cal.showGreg", v)
    var showJalali: Boolean get() = kv.bool("cal.showJalali", true); set(v) = kv.put("cal.showJalali", v)
    /** 0 Saturday, 1 Sunday, 2 Monday. */
    var weekStart: Int get() = kv.int("cal.weekStart", 0); set(v) = kv.put("cal.weekStart", v)
    /** Occasion sets: Iranian official always; plus international days / astronomical events. */
    var showIntlDays: Boolean get() = kv.bool("cal.intl", true); set(v) = kv.put("cal.intl", v)
    var showAstroEvents: Boolean get() = kv.bool("cal.astro", true); set(v) = kv.put("cal.astro", v)
    /** 0 Iran official, 1 Umm al-Qura, 2 tabular, 3 astronomical. */
    var hijriMethod: Int get() = kv.int("cal.hijri", 0); set(v) = kv.put("cal.hijri", v)
    /** Index into cal.PrayerMethod.values() (0 = Tehran). */
    var prayerMethod: Int get() = kv.int("prayer.method", 0); set(v) = kv.put("prayer.method", v)
    /** 0 zodiacal sign (برجی), 1 IAU constellation (صورت فلکی). */
    var scorpioMode: Int get() = kv.int("scorpio.mode", 0); set(v) = kv.put("scorpio.mode", v)
    // ---- notifications
    var scorpioLeadMin: Int get() = kv.int("notif.scorpioLead", 60); set(v) = kv.put("notif.scorpioLead", v)
    var scorpioEndAlert: Boolean get() = kv.bool("notif.scorpioEnd", true); set(v) = kv.put("notif.scorpioEnd", v)
    var hourAlertSaad: Boolean get() = kv.bool("notif.hourSaad", false); set(v) = kv.put("notif.hourSaad", v)
    var hourAlertNahs: Boolean get() = kv.bool("notif.hourNahs", false); set(v) = kv.put("notif.hourNahs", v)
    var hourAlertMixed: Boolean get() = kv.bool("notif.hourMixed", false); set(v) = kv.put("notif.hourMixed", v)
    var notifShowHour: Boolean get() = kv.bool("notif.showHour", true); set(v) = kv.put("notif.showHour", v)
    /** Custom-font drawn notification body (bitmap) instead of system text. */
    var notifCustomFont: Boolean get() = kv.bool("notif.font", true); set(v) = kv.put("notif.font", v)
    /** 0 moon + dates, 1 compact text, 2 transparent. */
    var widgetStyle: Int get() = kv.int("widget.style", 0); set(v) = kv.put("widget.style", v)
}

/** Hooks the feature module (compiled after ui) fills in at load time. */
object HomeHooks { @JvmStatic var liveSky: ((NojumApp) -> Node)? = null
    /** Extra home cards contributed by the feature module (Settings › «کارت‌های بیشتر صفحه‌ی امروز», key home.v9extra). */
    @JvmStatic val extra = HashMap<String, (NojumApp) -> Node>()
    /** Rich AOD painter (feature module). */
    @JvmStatic var aod: ((G2, Float, Float, KV) -> Unit)? = null
    /** v13.1: blocking weather fetch (feature module) — home tile refresh / pull-to-refresh. */
    @JvmStatic var weatherRefresh: ((Settings) -> Boolean)? = null }


/** The app's one look (minimal pass, v13.1.4): every UI colour comes from [M3.Min] through the role scheme [M3.c]; light and dark
 *  are the only two variants. The old styles (classic astral, Persian classic, deep-space presets, Material You wallpaper colour,
 *  seasonal palettes, user accents, nebula / star backgrounds) were removed with their settings. */
object Theme {
    /** Spacing multiplier from «تراکم» (ui.density: compact / normal / roomy) — layout only, not a look. */
    @JvmStatic var gapK = 1f
    /** Resolved light/dark (ui.mode 0 auto/1 light/2 dark; auto follows [systemDark]). */
    @JvmStatic var light: Boolean get() = lightTl.get() ?: lightBase; set(v) { lightBase = v }
    @Volatile private var lightBase = true
    /** v12: per-thread override (widget bitmaps are drawn on worker threads with their own light/dark choice). */
    private val lightTl = ThreadLocal<Boolean?>()
    /** Responsive pass: widget art drawn this way (widgets, their previews in the app) keeps its fixed sizes ([Rs.raw]). */
    fun <T> withLight(v: Boolean, block: () -> T): T { val was = lightTl.get(); lightTl.set(v); try { return Rs.raw(block) } finally { lightTl.set(was) } }
    /** Set by the host from the phone's night mode. */
    @JvmStatic var systemDark = false
    val isLight get() = light
    private val m get() = M3.c
    val BG: Int get() = m.background
    val TEXT: Int get() = m.onSurface
    /** review 1-H1 (ui.hiContrast): secondary text takes the primary text colour, captions the secondary one. */
    @JvmStatic @Volatile var hiContrast = false
    val TEXT2: Int get() = m.onSurfaceVariant
    val TEXT3: Int get() = m.caption
    /** Former glass gradient stops: the minimal look has no glass — both are transparent (kept so painters compile unchanged). */
    val GLASS_TOP: Int get() = 0
    val GLASS_BOTTOM: Int get() = 0
    val HAIRLINE: Int get() = m.outlineVariant
    val RED: Int get() = m.holiday
    val GREEN: Int get() = m.success
    /** Text/icon colour on an accent-filled surface. */
    val ON_ACCENT: Int get() = m.onPrimary
    /** White that the light-theme colour adapter must not darken (text on accent fills). */
    const val ON_WHITE = 0xFFFFFFFE.toInt()
    /** Card fill (= the page colour: cards are flat, outlined by [HAIRLINE]) and chip / input fill. */
    val CARD: Int get() = m.tile
    val CHIP: Int get() = m.surfaceContainerHigh
    fun saadColor(@Suppress("UNUSED_PARAMETER") s: String): Int = TEXT2   // v12.2: no sa'd/nahs colours (no sourced colour scale)
    /** No shadows in the minimal look. */
    val SHADOW: Int get() = 0
    /** Screen background. */
    val bg: Int get() = BG
    /** The one accent. [accent2] is the same colour (one accent); kept as a name for data painters. */
    val accent: Int get() = m.primary
    val accent2: Int get() = m.primary
    /** Key that changes whenever the palette changes (cache keys for pre-rendered layers). */
    val paletteKey get() = "min-$light-$hiContrast"

    /** Typography scale (dp before user font scale). */
    var fontScale = 1f
    var weightShift = 0
    /** Drawn text size: [s] × the user's font size × the responsive type factor (smaller on phones, 1 outside the app UI — see [Rs]). */
    fun ts(s: Float) = s * fontScale * Rs.typeK
    /** Weight codes: 0 regular, 3 medium, 1 bold, 2 black. Minimal type uses three weights only: black is drawn as bold. */
    fun w(weight: Int): Int { val b = if (weight == 2) 1 else weight
        return if (b == 3) (if (weightShift == 0) 3 else if (weightShift > 0) 1 else 0) else (b + weightShift).coerceIn(0, 1) }

    /** v12.0.3 one-time upgrade: standard (non-bitmap) date notification, plain-Persian terms ON, a digits-only status icon
     *  (the ring / disc / square / app-symbol styles are gone), the old separate graphic cards (n8.mode 0) merged. */
    fun migrate1203(kv: KV) {
        if (kv.int("mig.v", 0) >= 1203) return
        kv.put("n12.style", 0); kv.put("ui.plainTerms", true); kv.put("n8.mode", 1)
        val st = kv.int("notif.iconStyle", 1); if (st !in 0..2) kv.put("notif.iconStyle", 1)
        kv.put("mig.v", 1203)
    }
    /** Keys of the removed look settings (old styles, presets, accents, scenes, particles, backgrounds); dropped once on upgrade so
     *  a backup never carries them and nothing can read them. */
    val REMOVED_KEYS = listOf("ui.style", "astral.ornate", "astral.palette", "theme.preset", "theme.accent", "theme.accent2", "theme.nebula",
        "theme.bg", "theme.dynamic", "theme.stars", "theme.anim", "theme.particles", "theme.seasonAuto", "gfx.radius", "gfx.cardFill",
        "gfx.meteors", "gfx.glass", "gfx.frost", "fx.mode", "fx.season", "fx.density", "fx.rain", "fx.speed", "fx.occasion",
        "fx.occasion.daily", "fx.occasion.scale", "motion.occasion", "home.scene", "mig.v9")
    fun migrateMinimal(kv: KV) {
        if (kv.int("mig.min", 0) >= 1) return
        for (k in REMOVED_KEYS) kv.put(k, null)
        // the old home "scene" section is gone: drop it from a saved order
        val o = kv.str("home13.order", ""); if (o.isNotEmpty()) kv.put("home13.order", o.split(',').filter { it != "scene" }.joinToString(","))
        kv.put("mig.min", 1)
    }
    fun load(s: Settings) {
        fontScale = s.fontScale; weightShift = s.fontWeightShift
        migrate1203(s.kv); migrateMinimal(s.kv)
        light = when (s.kv.int("ui.mode", 0)) { 1 -> true; 2 -> false; else -> !systemDark }
        Fa.persian = s.persianDigits
        try { ir.nojum.calendar.gfx.gl.glZone = WLegacy.zone(s) } catch (_: Throwable) {}
        ir.nojum.calendar.gfx.gl.glPersianDigits = s.persianDigits   // v12.0.12 (bug 21): 3D scene HUD/labels follow the digit setting
        Ui.lite = s.kv.bool("ui.lite", true)
        Ui.saver = when (s.kv.int("ui.saver", 0)) { 1 -> true; 2 -> false; else -> Ui.systemPowerSave }
        val motion = if (!s.kv.bool("motion.master", true)) 2 else s.kv.int("ui.motion", 0)   // review 1-H1 (#124): 0 full · 1 low (15 fps ambient) · 2 off; v13.1.2 «پویانمایی» master off = off
        Ui.ambientFps = if (motion == 1) 15 else 30
        BottomNav.style = s.navStyle   // «سبک منوی پایین»
        Simple.on = s.kv.bool("ui.simple", false)   // v13.1.2 «حالت ساده»: gentle fades allowed (owner), reduce-motion still honoured
        Ui.reduceMotion = s.kv.bool("ui.reduceMotion", false) || Ui.systemReduceMotion || motion == 2
        Motion.configure(s.kv)   // v13.1.2 app-wide motion system (per-area switches)
        ir.nojum.calendar.gfx.data.Terms.on = s.kv.bool("ui.plainTerms", true)
        val kv = s.kv
        gapK = floatArrayOf(.78f, 1f, 1.28f)[kv.int("ui.density", 1).coerceIn(0, 2)]   /* review 1-H1: ui.density */; hiContrast = kv.bool("ui.hiContrast", false); Ui.paraAlign = kv.int("ui.align", 0)
        Ui.renderCache = kv.bool("perf.cache", true)
        Ui.scrollFx = kv.int("ui.scrollFx", 0).coerceIn(0, 5)   // v12.0.11 item 40b
    }
}

/**
 * Minimal design tokens (v13.1.4 minimal pass). One spacing scale (4/8 grid), one type scale (7 sizes, 3 weights) and one small
 * radius scale; the user's density and font size still apply on top (Theme.gapK, Theme.ts). [M3.T] / [M3.R] carry the same values
 * under their role names.
 */
object DS {
    // spacing (dp): 4/8 grid
    const val S1 = 4f; const val S2 = 8f; const val S3 = 12f; const val S4 = 16f; const val S5 = 24f; const val S6 = 32f
    // type (sp before the user's font scale): caption, label, body, title, headline, display
    const val T_CAPTION = 12f; const val T_LABEL = 12f; const val T_BODY = 14f; const val T_TITLE = 16f; const val T_HEADLINE = 20f; const val T_DISPLAY = 24f
    // radius (dp): modern minimal — chips and controls are pills (capped at half their height by every caller), cards 20, sheets 24
    const val R_CHIP = 100f; const val R_CONTROL = 100f; const val R_CARD = 20f; const val R_SHEET = 24f
    fun gap(v: Float) = v * Theme.gapK
    fun radius(v: Float) = v
    fun type(v: Float) = Theme.ts(v)
}
