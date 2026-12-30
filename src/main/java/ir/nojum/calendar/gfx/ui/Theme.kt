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
    var themePreset: Int get() = kv.int("theme.preset", 0); set(v) = kv.put("theme.preset", v)
    /** 0 = use preset accent. */
    var accent: Int get() = kv.int("theme.accent", 0); set(v) = kv.put("theme.accent", v)
    var particles: Boolean get() = kv.bool("theme.particles", true); set(v) = kv.put("theme.particles", v)
    var fontScale: Float get() = kv.float("font.scale", 1f); set(v) = kv.put("font.scale", v)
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
    var placeName: String get() = kv.str("place.name", "تهران"); set(v) = kv.put("place.name", v)
    var lat: Float get() = kv.float("place.lat", 35.6892f); set(v) = kv.put("place.lat", v)
    var lon: Float get() = kv.float("place.lon", 51.3890f); set(v) = kv.put("place.lon", v)

    // ---- appearance (additive)
    /** Material You: use the Android 12+ system palette instead of the preset colours. */
    var dynamicColor: Boolean get() = kv.bool("theme.dynamic", true)   /* v13: Material You on by default (Android 12+; fallback seed elsewhere) */; set(v) = kv.put("theme.dynamic", v)
    /** 0 = preset; custom palette set by the theme studio (Theme.setCustomColors). */
    var accent2: Int get() = kv.int("theme.accent2", 0); set(v) = kv.put("theme.accent2", v)
    /** Comma-separated ARGB ints ("" = preset nebula). */
    var nebulaCsv: String get() = kv.str("theme.nebula", ""); set(v) = kv.put("theme.nebula", v)
    /** 0 = pure black AMOLED. */
    var bgColor: Int get() = kv.int("theme.bg", 0); set(v) = kv.put("theme.bg", v)
    /** 0..2 star density multiplier, 0..1 animation intensity (0 = static). */
    var starDensity: Float get() = kv.float("theme.stars", 1f); set(v) = kv.put("theme.stars", v)
    var animIntensity: Float get() = kv.float("theme.anim", 1f); set(v) = kv.put("theme.anim", v)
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
    // ---- home
    /** Comma-separated Today card ids in display order. */
    var homeOrder: String get() = kv.str("home.order", TodayCards.DEFAULT.joinToString(",")); set(v) = kv.put("home.order", v)
    var homeHidden: String get() = kv.str("home.hidden", ""); set(v) = kv.put("home.hidden", v)
}

/** Ids + Persian names of the Today screen cards (order/visibility configurable). */
/** Hooks the feature module (compiled after ui) fills in at load time. */
object HomeHooks { @JvmStatic var liveSky: ((NojumApp) -> Node)? = null
    /** v6 home cards contributed by the feature module, by TodayCards id. */
    @JvmStatic val extra = HashMap<String, (NojumApp) -> Node>()
    /** Rich AOD painter (feature module). */
    @JvmStatic var aod: ((G2, Float, Float, KV) -> Unit)? = null
    /** v13.1: blocking weather fetch (feature module) — home tile refresh / pull-to-refresh. */
    @JvmStatic var weatherRefresh: ((Settings) -> Boolean)? = null }

object TodayCards {
    val DEFAULT = listOf("livesky", "hero", "clock6", "sun", "prayer", "hourring", "qamar6", "moonikh", "remain", "events", "planets", "sky")
    val names = mapOf("livesky" to "آسمان زنده (افلاک‌نما)", "hero" to "تاریخ و ماه", "sun" to "مسیر خورشید", "prayer" to "اوقات شرعی", "moonikh" to "ماه و اختیارات",
        "events" to "مناسبت‌ها", "planets" to "سیارات امشب", "sky" to "دکمه‌ی آسمان سه‌بعدی", "clock6" to "ساعت عقربه‌ای زنده",
        "hourring" to "حلقه‌ی ساعات کواکب (متحرک)", "qamar6" to "قمر در عقرب و سعد و نحس", "remain" to "مانده‌ی روز، هفته، ماه و سال")
    fun order(s: Settings): List<String> { val o = s.homeOrder.split(',').filter { it in DEFAULT }.distinct(); val head = if ("livesky" !in o) listOf("livesky") else emptyList(); return head + o + DEFAULT.filter { it !in o && it !in head } }
    fun hidden(s: Settings) = s.homeHidden.split(',').filter { it.isNotEmpty() }.toSet()
}

class Preset(val name: String, val accent: Int, val accent2: Int, val nebula: IntArray)

/** Deep-space AMOLED palette. All UI colours come from here so presets / accent picker recolour everything. */
object Theme {
    val presets = listOf(
        Preset("کهکشان", 0xFFF5C451.toInt(), 0xFF39E0F0.toInt(), intArrayOf(0xFF3B1E8C.toInt(), 0xFF0E4A7A.toInt(), 0xFF7A1E5C.toInt())),
        Preset("سحابی", 0xFFE47CFF.toInt(), 0xFF7C9CFF.toInt(), intArrayOf(0xFF5A1C8C.toInt(), 0xFF8C1C6A.toInt(), 0xFF1C2E8C.toInt())),
        Preset("شفق قطبی", 0xFF5CF2B0.toInt(), 0xFF39C4F0.toInt(), intArrayOf(0xFF0B5A4A.toInt(), 0xFF0B3A6A.toInt(), 0xFF3A1A6A.toInt())),
        Preset("خورشیدی", 0xFFFFA43A.toInt(), 0xFFFFD86B.toInt(), intArrayOf(0xFF7A2E0B.toInt(), 0xFF5A0B2E.toInt(), 0xFF2E1A5A.toInt())),
        Preset("یاقوت", 0xFFFF5C7A.toInt(), 0xFFFFB86B.toInt(), intArrayOf(0xFF6A0B2A.toInt(), 0xFF2A0B5A.toInt(), 0xFF5A2A0B.toInt())),
        Preset("یخ", 0xFF9FE8FF.toInt(), 0xFFFFFFFF.toInt(), intArrayOf(0xFF0B3A6A.toInt(), 0xFF0B5A7A.toInt(), 0xFF2A2A6A.toInt())),
        // v6 seasonal themes (index 6..9 = spring, summer, autumn, winter)
        Preset("بهار", 0xFFFF9EC8.toInt(), 0xFF8FE39A.toInt(), intArrayOf(0xFF6A2A5A.toInt(), 0xFF1F5A3A.toInt(), 0xFF3A2A7A.toInt())),
        Preset("تابستان", 0xFFFFC94A.toInt(), 0xFF4FD8F0.toInt(), intArrayOf(0xFF7A4A0B.toInt(), 0xFF0B4A6A.toInt(), 0xFF6A2A0B.toInt())),
        Preset("پاییز", 0xFFFF8A3D.toInt(), 0xFFE8C26B.toInt(), intArrayOf(0xFF6A2A0B.toInt(), 0xFF4A1A0B.toInt(), 0xFF3A2A1A.toInt())),
        Preset("زمستان", 0xFFBFE6FF.toInt(), 0xFFFFFFFF.toInt(), intArrayOf(0xFF1A3A6A.toInt(), 0xFF2A4A7A.toInt(), 0xFF1A1A4A.toInt())),
    )
    /** v6 unified graphics customization (Settings › گرافیک). */
    @JvmStatic var radiusK = 1f
    @JvmStatic var gapK = 1f
    @JvmStatic var cardFill = 0f
    @JvmStatic var meteorRate = 1f
    val accentSwatches = intArrayOf(0xFFF5C451.toInt(), 0xFF39E0F0.toInt(), 0xFFE47CFF.toInt(), 0xFF5CF2B0.toInt(), 0xFFFFA43A.toInt(),
        0xFFFF5C7A.toInt(), 0xFF7C9CFF.toInt(), 0xFF9FE8FF.toInt(), 0xFFB4FF5C.toInt(), 0xFFFFFFFF.toInt())

    // ---- v9 clean design system: "clean" (default, light/dark lavender + indigo) or the classic "astral" deep-space look
    /** true = v9 clean style (ui.style 0); false = classic astral glass. */
    @JvmStatic var clean = true
    /** v12.0.6 item 10: classic astral ornaments (parchment / night texture, astrolabe ring, gold card borders); setting «astral.ornate», default on. */
    @JvmStatic var ornate = true
    /** v13.1.2: classic style palette — false/0 = new classic Persian (night-blue/indigo, antique gold, ivory, lapis & turquoise,
     *  terracotta holidays; parchment + lapis/gold in light), 1 = «کلاسیک قدیمی» (the earlier deep-space presets). Setting «astral.palette». */
    @JvmStatic var oldClassic = false
    val persian: Boolean get() = !clean && !oldClassic
    const val P_BG_D = 0xFF0F1A33.toInt()
    const val P_BG_L = 0xFFF4ECD8.toInt()
    val kvOrnate: Boolean get() = !clean && ornate
    /** Resolved light/dark for the clean style (ui.mode 0 auto/1 light/2 dark; auto follows [systemDark]). */
    @JvmStatic var light: Boolean get() = lightTl.get() ?: lightBase; set(v) { lightBase = v }
    @Volatile private var lightBase = true
    /** v12: per-thread override (widget bitmaps are drawn on worker threads with their own light/dark choice). */
    private val lightTl = ThreadLocal<Boolean?>()
    fun <T> withLight(v: Boolean, block: () -> T): T { val was = lightTl.get(); lightTl.set(v); try { return block() } finally { lightTl.set(was) } }
    /** Set by the host from the phone's night mode. */
    @JvmStatic var systemDark = false
    /** v12: light mode works in BOTH styles (it was ignored in the classic astral style). */
    val isLight get() = light
    /** v13.1.6 ui.mode 3: pure-black dark theme for OLED screens (both styles). */
    @JvmStatic @Volatile var amoled = false
    // v12.0.12 (bug 19): with Material You on, surfaces take the system neutral/accent tones too, so accent, background,
    // cards and chips read as one palette (before only the accent changed → pastel accent on unrelated lavender/indigo surfaces).
    private val dynS: IntArray? get() = if (useDynamic) dynamicPalette?.takeIf { it.size > 6 } else null
    // v13 (Material 3 Expressive): in the clean style every legacy token is an M3 colour role (M3.kt) — light/dark tonal schemes,
    // dynamic colour from the wallpaper (Android 12+) or the fallback seed. The classic astral style keeps its own palette.
    private val m get() = M3.c
    val BG: Int get() = if (clean) m.background else if (amoled && !light) 0xFF000000.toInt() else if (persian) (if (light) P_BG_L else P_BG_D) else if (light) 0xFFF4F3FB.toInt() else 0xFF000000.toInt()
    val TEXT: Int get() = if (clean) m.onSurface else if (persian) (if (isLight) 0xFF1E2440.toInt() else 0xFFF3EAD3.toInt()) else if (isLight) 0xFF1A1D3D.toInt() else 0xFFF1F0FA.toInt()
    /** review 1-H1 (ui.hiContrast): secondary text takes the primary text colour, captions the secondary one. */
    @JvmStatic @Volatile var hiContrast = false
    val TEXT2: Int get() = if (hiContrast) TEXT0 else if (clean) m.onSurfaceVariant else if (persian) (if (isLight) 0xFF3E4566.toInt() else 0xFFD9CFB4.toInt()) else if (isLight) 0xFF4B4F72.toInt() else 0xB8E6E3F5.toInt()
    /** Captions / hints: neutral-variant tone 45 (light) / 70 (dark) — AA (≥ 4.5:1) on tiles and on the backdrop. */
    private val TEXT0: Int get() = if (clean) m.onSurface else if (persian) (if (isLight) 0xFF1E2440.toInt() else 0xFFF3EAD3.toInt()) else if (isLight) 0xFF1A1D3D.toInt() else 0xFFF1F0FA.toInt()
    val TEXT3: Int get() = if (hiContrast) (if (clean) m.onSurfaceVariant else if (isLight) 0xFF33364F.toInt() else 0xFFE6E3F5.toInt()) else if (clean) m.nv.t(if (isLight) 42 else 72) else if (persian) (if (isLight) 0xFF555A78.toInt() else 0xFFB8AF96.toInt()) else if (isLight) 0xFF7E82A3.toInt() else 0x73D9D2EE
    val GLASS_TOP: Int get() = if (isLight) 0x0F3A3F8F else 0x1FFFFFFF
    val GLASS_BOTTOM: Int get() = if (isLight) 0x063A3F8F else 0x0AFFFFFF
    val HAIRLINE: Int get() = if (clean) m.outlineVariant else if (persian) (if (isLight) 0x337A5A1A else 0x33C9A45C) else if (isLight) 0x1C2A2F7A else 0x24FFFFFF
    val RED: Int get() = if (clean) m.holiday else if (persian) (if (isLight) 0xFFA8452F.toInt() else 0xFFE08A6E.toInt()) else if (isLight) 0xFFE0323F.toInt() else 0xFFFF5C6E.toInt()
    val GREEN: Int get() = if (clean) m.success else if (persian) (if (isLight) 0xFF2E7D5B.toInt() else 0xFF7FC8A0.toInt()) else if (isLight) 0xFF1E9E5A.toInt() else 0xFF5CF29A.toInt()
    /** Text/icon colour on an accent-filled surface (M3 onPrimary in the clean style). */
    val ON_ACCENT: Int get() = if (clean) m.onPrimary else if (C.lum(accent) > 0.42) 0xFF0E0F1A.toInt() else if (light) ON_WHITE else 0xFFFFFFFF.toInt()
    /** White that the light-theme colour adapter must not darken (text on accent fills). */
    const val ON_WHITE = 0xFFFFFFFE.toInt()
    /** Card (bento tile) and tinted chip fill. */
    val CARD: Int get() = if (clean) m.tile else if (amoled && !light) 0xFF0E0E12.toInt() else if (persian) (if (isLight) 0xFFFBF6EA.toInt() else 0xFF1B2A4A.toInt()) else if (isLight) 0xFFFFFFFF.toInt() else 0xFF1A1C2D.toInt()
    val CHIP: Int get() = if (clean) (if (isLight) m.surfaceContainerHigh else m.tileHigh) else if (persian) (if (isLight) 0xFFEFE4C9.toInt() else 0xFF243659.toInt()) else if (isLight) 0xFFF1F0FA.toInt() else 0xFF24273B.toInt()
    /** #97/#93: نحس / بدیمن → red, ممتزج → amber, سعد / خوش‌یمن → green (checked in that order: «نحس (بدیمن)» never turns green). */
    fun saadColor(s: String): Int = when { s.startsWith("نحس") -> RED; s.startsWith("سعد") -> GREEN; else -> TEXT2 }   // 13.2.1: colour follows the sourced label (SaadRules)
    val SHADOW: Int get() = if (persian) (if (isLight) 0x1E5A4320 else 0x80050A18.toInt()) else if (isLight) 0x14202840 else 0x66000000
    const val CLEAN_INDIGO = 0xFF3446B4.toInt()
    const val CLEAN_INDIGO_DARK = 0xFF8E9CFF.toInt()

    var presetIdx = 0
    var customAccent = 0
    var customAccent2 = 0
    var customNebula: IntArray? = null
    /** Screen background (pure black by default for AMOLED). */
    var bg = BG
    /** Android 12+ system palette [accent, accent2, neb0, neb1, neb2], set by the Android host; used when [useDynamic]. */
    var dynamicPalette: IntArray? = null
    var useDynamic = false
    var starDensity = 1f
    var animIntensity = 1f
    private val dyn get() = if (useDynamic) dynamicPalette else null
    val preset get() = presets[presetIdx.coerceIn(0, presets.size - 1)]
    val accent: Int get() = if (clean) M3.c.primary else if (persian && customAccent == 0 && dyn == null) (if (light) 0xFF7A5A1A.toInt() else 0xFFC9A45C.toInt()) else if (customAccent != 0) customAccent else dyn?.let { d -> if (light && d.size > 8) d[7] else d[0] } ?: if (clean) (if (seasonClean) seasonCleanAccent() else if (light) CLEAN_INDIGO else CLEAN_INDIGO_DARK) else preset.accent
    /** v12.0.11 (bug 25): «پوسته‌ی فصلی خودکار» also in the Minimal style — the season's accent (deepened on light backgrounds for
     *  contrast) plus a faint seasonal tint of the background wash (Starfield); the seasonal particles already run in Minimal. */
    @JvmStatic var seasonClean = false
    private fun seasonCleanAccent(): Int = if (light) C.mix(preset.accent, 0xFF1A1D3D.toInt(), .38f) else preset.accent
    val accent2: Int get() = if (clean) M3.c.tertiary else if (persian && customAccent2 == 0 && dyn == null) (if (light) 0xFF1F4E9A.toInt() else 0xFF45C2B8.toInt()) else if (customAccent2 != 0) customAccent2 else dyn?.let { d -> if (light && d.size > 8) d[8] else d[1] } ?: if (clean) (if (light) 0xFF0F8F8A.toInt() else 0xFF4FD1C5.toInt()) else preset.accent2
    val nebula: IntArray get() = customNebula ?: dyn?.let { intArrayOf(it[2], it[3], it[4]) } ?: if (persian) intArrayOf(0xFF1F3A78.toInt(), 0xFF0E5A66.toInt(), 0xFF3A2A5A.toInt()) else preset.nebula
    /** Key that changes whenever the palette changes (cache keys for pre-rendered layers). */
    val paletteKey get() = "$presetIdx-${accent}-${nebula.contentHashCode()}-$bg-$useDynamic-$clean$light$amoled$ornate$persian$hiContrast-${M3.userSeed}-${M3.userTertiary}-${M3.wallpaper?.contentHashCode()}-${M3.variant}-${M3.contrastLevel}"

    /** Typography scale (dp before user font scale). */
    var fontScale = 1f
    var weightShift = 0
    /** review M2: the phone's font size (Settings › Display › Font size, incl. Android 14's non-linear 130–200 %) now applies to the
     *  whole app, not only «حالت ساده» — on top of the in-app «اندازه‌ی نوشته» factor. It is applied only to what the app UI draws
     *  ([uiThread], set by NojumApp on layout / draw), so widgets and notifications rendered on workers keep their sizes, and not in
     *  Simple mode, which sizes itself from the same value ([Simple.sp]). Large text grows less (as the platform's FontScaleConverter). */
    @JvmStatic @Volatile var uiThread: Thread? = null
    fun ts(s: Float): Float { val k = s * fontScale; val f = Simple.sysFont
        if (f == 1f || Simple.on || Thread.currentThread() !== uiThread) return k
        return k * sysK(k, f.coerceIn(.85f, 2f)) }
    /** Multiplier for a size [k] (dp) at phone font scale [f]: linear up to 130 % and for body text; above that, text larger than 18 dp
     *  grows progressively less (30 dp → ⅔ of the extra, 100 dp → none), like Android 14's non-linear font scaling. */
    fun sysK(k: Float, f: Float): Float {
        if (f <= 1.3f || k <= 18f) return f
        val share = if (k <= 30f) 1f - (k - 18f) / 12f * .33f else (.67f - (k - 30f) / 105f).coerceAtLeast(0f)
        return 1f + (f - 1f) * share }
    /** Effective text scale for body text (in-app × phone), for layouts that size rows from it. */
    val textK: Float get() = ts(14f) / 14f
    fun w(weight: Int) = if (weight == 3) (if (weightShift == 0) 3 else if (weightShift > 0) 1 else 0) else (weight + weightShift).coerceIn(0, 2)   // 3 = medium

    /** v12.0.3 one-time upgrade: standard (non-bitmap) date notification, plain-Persian terms ON, a digits-only status icon
     *  (the ring / disc / square / app-symbol styles are gone), the old separate graphic cards (n8.mode 0) merged. */
    fun migrate1203(kv: KV) {
        if (kv.int("mig.v", 0) >= 1203) return
        kv.put("n12.style", 0); kv.put("ui.plainTerms", true); kv.put("n8.mode", 1)
        val st = kv.int("notif.iconStyle", 1); if (st !in 0..2) kv.put("notif.iconStyle", 1)
        kv.put("mig.v", 1203)
    }
    /** 13.2.1 one-time migration: the merged colour settings get their keys (theme.src / theme.contrast from the old accent, preset,
     *  dynamic and high-contrast switches), and the preferences of the removed Quran and BMI tools are deleted. */
    fun migrate1321(kv: KV) {
        if (kv.int("mig.v1321", 0) >= 1) return
        if (kv.int(ColorPrefs.K_SRC, -1) !in 0..2) kv.put(ColorPrefs.K_SRC, ColorPrefs.source(kv))
        if (kv.int(ColorPrefs.K_CONTRAST, -1) !in 0..2) kv.put(ColorPrefs.K_CONTRAST, if (kv.bool("ui.hiContrast", false)) 2 else 0)
        for (k in kv.keys()) if (k.startsWith("quran.") || k.startsWith("bmi.")) kv.put(k, null)
        kv.put("mig.v1321", 1)
    }
    fun load(s: Settings) {
        presetIdx = s.themePreset; customAccent = s.accent; fontScale = s.fontScale; weightShift = s.fontWeightShift
        // v13.1.6: home layout — new installs start on «ترکیبی», an existing install keeps the home it had («کلاسیک»)
        if (s.kv.str(Home13.KEY_LAYOUT, "").isEmpty()) s.kv.put(Home13.KEY_LAYOUT, if (s.kv.int("mig.v", 0) > 0) "classic" else "synthesis")
        migrate1203(s.kv); Notif13.migrate1317(s.kv)
        migrate1321(s.kv)
        if (!s.kv.bool("mig.v9", false)) { s.kv.put("mig.v9", true); if (s.kv.int("ui.style", 0) == 0) { s.accent = 0; s.accent2 = 0; s.nebulaCsv = ""; s.bgColor = 0 } }
        clean = true   // 13.2.1: one design (Material 3 Expressive); the ornamental classic style is gone (its decoration flickered)
        ornate = s.kv.bool("astral.ornate", true)
        oldClassic = s.kv.int("astral.palette", 0) == 1
        val md = s.kv.int("ui.mode", 0)
        light = when (md) { 1 -> true; 2, 3 -> false; else -> !systemDark }
        amoled = md == 3   // v13.1.6: «سیاه AMOLED» — dark with true-black backgrounds and near-black tiles
        customAccent2 = s.accent2; useDynamic = s.dynamicColor; bg = if (clean || light) BG else if (s.bgColor != 0) s.bgColor else dynamicPalette?.takeIf { useDynamic && it.size > 5 }?.let { C.mix(BG, it[5], .55f) } ?: BG
        customNebula = s.nebulaCsv.split(',').mapNotNull { it.trim().toLongOrNull()?.toInt() }.takeIf { it.size >= 3 }?.toIntArray()
        starDensity = s.starDensity; animIntensity = s.animIntensity
        Fa.persian = s.persianDigits
        try { ir.nojum.calendar.gfx.gl.glZone = WLegacy.zone(s) } catch (_: Throwable) {}
        ir.nojum.calendar.gfx.gl.glPersianDigits = s.persianDigits   // v12.0.12 (bug 21): 3D scene HUD/labels follow the digit setting
        Ui.lite = true   // 13.2.1: no glow / blur / backdrop render thread / weather particles in the app UI
        Ui.saver = when (s.kv.int("ui.saver", 0)) { 1 -> true; 2 -> false; else -> Ui.systemPowerSave }
        try { ir.nojum.calendar.gfx.ui.occasion.OccasionFx.powerSave = Ui.saver } catch (_: Throwable) {}
        val motion = if (!s.kv.bool("motion.master", true)) 2 else s.kv.int("ui.motion", 0)   // review 1-H1 (#124): 0 full · 1 low (15 fps ambient) · 2 off; v13.1.2 «پویانمایی» master off = off
        Ui.ambientFps = if (motion == 1) 15 else 30
        Simple.on = s.kv.bool("ui.simple", false)   // v13.1.2 «حالت ساده»: gentle fades allowed (owner), reduce-motion still honoured
        Ui.reduceMotion = s.kv.bool("ui.reduceMotion", false) || Ui.systemReduceMotion || motion == 2
        Motion.configure(s.kv)   // v13.1.2 app-wide motion system (per-area switches)
        ir.nojum.calendar.gfx.data.Terms.on = s.kv.bool("ui.plainTerms", true)
        val kv = s.kv
        radiusK = kv.float("gfx.radius", 1f); gapK = kv.float("gfx.gap", 1f) * floatArrayOf(.78f, 1f, 1.28f)[kv.int("ui.density", 1).coerceIn(0, 2)]   /* review 1-H1: ui.density */; hiContrast = kv.bool("ui.hiContrast", false); Ui.paraAlign = kv.int("ui.align", 0); cardFill = kv.float("gfx.cardFill", 0f); meteorRate = kv.float("gfx.meteors", 1f)
        Ui.renderCache = false   // 13.2.1 flicker fix: cards are drawn live every frame — no switch between a live card and a bitmap copy
        Ui.scrollFx = 5   // 13.2.1: no overscroll stretch / bounce / per-item effects (non-astro animation removed)
        if (kv.bool("theme.seasonAuto", false)) presetIdx = 6 + SeasonFx.currentSeason()
        seasonClean = clean && kv.bool("theme.seasonAuto", false)
        // v13: the clean (M3) scheme is generated from one seed — the theme studio's accent, else the season's accent, else the
        // wallpaper (dynamic colour) or the fallback seed
        // 13.2.1 colour source (Settings › ظاهر › رنگ): 0 dynamic (wallpaper, Android 12+), 1 preset swatch, 2 custom seed. Older
        // installs had no «theme.src»: a custom accent → custom, a preset → preset, otherwise dynamic (migrated once, here).
        val src = ColorPrefs.source(kv)
        useDynamic = src == ColorPrefs.DYNAMIC
        M3.variant = kv.int(ColorPrefs.K_VARIANT, 0).coerceIn(0, 8); M3.contrastLevel = kv.int(ColorPrefs.K_CONTRAST, if (hiContrast) 2 else 0).coerceIn(0, 2)
        M3.userSeed = if (src == ColorPrefs.DYNAMIC) 0 else if (customAccent != 0) customAccent else if (seasonClean || presetIdx != 0) preset.accent else 0   // v13.1.6 settings gate: «پوسته» (preset) now seeds the M3 scheme too (it did nothing in the default style)
        M3.userTertiary = if (clean) customAccent2 else 0   // v13.1.6 settings gate: «رنگ دوم» seeds the M3 tertiary (it did nothing in the default style)
        SeasonFx.configure(kv)
        try { ir.nojum.calendar.gfx.ui.occasion.OccasionFx.configure(kv) } catch (_: Throwable) {}
    }

    /**
     * Runtime palette API for the theme studio (feat "theme"). Any null argument keeps the current value; 0 resets that
     * colour to the preset. Persists to [s] and applies immediately; call app.restyle() afterwards to rebuild screens.
     */
    fun setCustomColors(s: Settings, accent: Int? = null, accent2: Int? = null, nebula: IntArray? = null, background: Int? = null) {
        if (accent != null) s.accent = accent
        if (accent2 != null) s.accent2 = accent2
        if (nebula != null) s.nebulaCsv = if (nebula.isEmpty()) "" else nebula.joinToString(",")
        if (background != null) s.bgColor = background
        load(s)
    }
    /** Back to the preset's own colours (keeps preset index). */
    fun resetCustomColors(s: Settings) { s.accent = 0; s.accent2 = 0; s.nebulaCsv = ""; s.bgColor = 0; load(s) }
    /** Turns Material You on/off (only effective when the host supplied [dynamicPalette]). */
    fun setDynamic(s: Settings, on: Boolean) { s.dynamicColor = on; load(s) }
    val dynamicAvailable get() = dynamicPalette != null
}

/**
 * v12.3 design system tokens (docs/ui_redesign_plan.md §2). One spacing scale, one type scale and one radius scale; user
 * adjustments still apply on top (Theme.radiusK, Theme.gapK, font scale via Theme.ts).
 */
object DS {
    // spacing (dp): 4-pt grid
    const val S1 = 4f; const val S2 = 8f; const val S3 = 12f; const val S4 = 16f; const val S5 = 24f; const val S6 = 32f
    // type (sp before the user's font scale): caption, label, body, title, headline, display
    const val T_CAPTION = 11f; const val T_LABEL = 12.5f; const val T_BODY = 14f; const val T_TITLE = 16f; const val T_HEADLINE = 19f; const val T_DISPLAY = 24f
    // radius (dp) before Theme.radiusK: chip, control, card, sheet
    const val R_CHIP = 12f; const val R_CONTROL = 18f; const val R_CARD = 24f; const val R_SHEET = 28f
    fun gap(v: Float) = v * Theme.gapK
    fun radius(v: Float) = v * Theme.radiusK
    fun type(v: Float) = Theme.ts(v)
}

/**
 * 13.2.1 advanced accent colour (رنگ تأکید), tied to the M3 Expressive scheme generator ([M3]): the colour source (dynamic wallpaper
 * colour on Android 12+, one of [PRESETS], or a custom seed picked by hue / chroma / tone or typed as hex), the scheme variant and the
 * contrast level. The seed of «رنگ آماده» and «دلخواه» is stored in the existing «theme.accent» key, so older choices carry over.
 */
object ColorPrefs {
    const val DYNAMIC = 0; const val PRESET = 1; const val CUSTOM = 2
    const val K_SRC = "theme.src"; const val K_VARIANT = "theme.variant"; const val K_CONTRAST = "theme.contrast"
    /** Curated seeds, several from Persian art and architecture. */
    val PRESETS: List<Pair<String, Int>> = listOf(
        "فیروزه‌ای" to 0xFF1E9AA8.toInt(), "لاجوردی" to 0xFF2647A8.toInt(), "آبی آسمانی" to 0xFF2B5BE0.toInt(), "زعفرانی" to 0xFFE39B1B.toInt(),
        "اناری" to 0xFFB3243C.toInt(), "پسته‌ای" to 0xFF7FA650.toInt(), "سبز کاشی" to 0xFF1F7A5A.toInt(), "شنگرفی" to 0xFFD2452B.toInt(),
        "بنفش سلطنتی" to 0xFF6A3FB0.toInt(), "گلبهی" to 0xFFE0708A.toInt(), "قهوه‌ای کاهگلی" to 0xFF9A6B3F.toInt(), "طلایی" to 0xFFC8A031.toInt(),
        "نیلی" to 0xFF3A3F9E.toInt(), "سرخابی" to 0xFFB0306E.toInt(), "خاکستری سنگی" to 0xFF5F6B73.toInt(), "زیتونی" to 0xFF6E7A2E.toInt())
    val CONTRASTS = listOf("استاندارد", "متوسط", "زیاد")
    fun source(kv: KV): Int { val v = kv.int(K_SRC, -1); if (v in 0..2) return v
        return if (kv.int("theme.accent", 0) != 0) CUSTOM else if (kv.int("theme.preset", 0) != 0) PRESET else if (kv.bool("theme.dynamic", true)) DYNAMIC else PRESET }
    /** «#RRGGBB» / «RRGGBB» → opaque ARGB, or null. */
    fun parseHex(t: String): Int? { val h = t.trim().removePrefix("#").filter { !it.isWhitespace() }; if (h.length != 6) return null
        return h.toLongOrNull(16)?.let { (0xFF000000L or it).toInt() } }
    fun hex(c: Int) = "#" + String.format("%06X", c and 0xFFFFFF)
}
