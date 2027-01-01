package ir.nojum.calendar.app

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import ir.nojum.calendar.gfx.ui.*

/** The single main screen: hosts the custom-drawn [NojumApp] in a [UiHostView]. */
class MainActivity : Activity(), UiHost, android.hardware.SensorEventListener {
    private var backdrop: BackdropView? = null
    private lateinit var kv: AndroidKV
    override lateinit var settings: Settings
    private var app: NojumApp? = null
    private var view: UiHostView? = null
    private var imeBar: ImeBar? = null
    private var lastDayKey = ""

    companion object {
        const val REQ_FONT = 41; const val REQ_ADHAN = 44; const val REQ_PERMS = 42; const val REQ_NOTIF = 43
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        registerPredictiveBack()   // v13.1.7
        try { V6Android.install(this) } catch (_: Throwable) {}
        NjApp.wire(this)
        kv = AndroidKV(this); settings = Settings(kv)
        try { ir.nojum.calendar.gfx.ui.Ui.systemReduceMotion = android.provider.Settings.Global.getFloat(contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f } catch (_: Throwable) {}   // v12.3
        Settings.primary = settings   // review UI-C1 (v12.2): only the host sets the shared settings; throw-away Settings no longer overwrite it
        // review H1 (v12.2): device tier for the home scene (particle count / frame interval), once per start
        try { val am = getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
            val hz = try { if (Build.VERSION.SDK_INT >= 30) display?.refreshRate ?: 60f else @Suppress("DEPRECATION") windowManager.defaultDisplay.refreshRate } catch (_: Throwable) { 60f }
            ir.nojum.calendar.gfx.ui.occasion.OccasionFx.deviceTier = ir.nojum.calendar.gfx.ui.occasion.OccasionFx.tierFor(am.isLowRamDevice, am.memoryClass, hz, Runtime.getRuntime().availableProcessors())
        } catch (_: Throwable) {}
        Theme.systemDark = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        DynamicColor.install(this)
        setupWindow()
        try { FontManager.load(this, settings) } catch (t: Throwable) { Log.e(NjApp.TAG, "font", t); settings.customFont = ""; FontManager.load(this, settings) }
        Ui.host = this
        try { ir.nojum.calendar.gfx.ui.Simple.sysFont = resources.configuration.fontScale } catch (_: Throwable) {}   // «حالت ساده» follows the phone font size
        ir.nojum.calendar.gfx.ui.Ui.onPaintError = { t -> Log.e(NjApp.TAG, "paint", t) }   // review 3-H2/3-M1: a failing card is logged, never fatal
        val a = NojumApp(this)
        a.onError = { m, t -> Log.e(NjApp.TAG, m, t) }
        app = a
        applyWindowBg()   // the theme is loaded now
        val v = UiHostView(this, a)
        view = v
        try { ir.nojum.calendar.gfx.ui.UiState.restore(savedInstanceState) } catch (t: Throwable) { Log.w(NjApp.TAG, "ui state restore", t) }   // after the UI host (NojumApp + its view) exists
        // v10: backdrop + particles on a render thread (TextureView) behind the transparent UI view
        val root = android.widget.FrameLayout(this)
        // v12.4 lite (default): no backdrop TextureView / render thread at all — the UI view paints a flat static background itself,
        // which removes one full-screen layer of overdraw and a second rendering thread. Full graphics keep the backdrop.
        if (!Ui.lite) try { val bd = BackdropView(this, a); backdrop = bd; root.addView(bd, android.widget.FrameLayout.LayoutParams(-1, -1)); SeasonFx.external = true; v.onFrame = { bd.wake(); Perf.screenNow(a.currentFeature ?: SEC[a.current.coerceIn(0, 3)], Ui.lastTouch); updateBackCallback() } }
        catch (t: Throwable) { Log.w(NjApp.TAG, "backdrop", t); SeasonFx.external = false }
        else { SeasonFx.external = false; v.onFrame = { Perf.screenNow(a.currentFeature ?: SEC[a.current.coerceIn(0, 3)], Ui.lastTouch); updateBackCallback() } }
        root.addView(v, android.widget.FrameLayout.LayoutParams(-1, -1))
        try { Perf.install(this) } catch (t: Throwable) { Log.w(NjApp.TAG, "perf", t) }   // #105 recorder
        setContentView(root)
        if (Ui.lite) try { window.setBackgroundDrawable(null) } catch (_: Throwable) {}   // v12.4: the UI view paints every pixel → no window-background overdraw
        // v12.3 #135: register the feat9 index (sets the extra-occasions hook for the main calendar) off the UI thread
        // review N9 (v12.4): the feat9 page index is no longer class-initialised on a raw startup thread (a class-init lock the UI
        // thread could block on). It loads lazily on the first feature lookup; the extra-occasions hook is set in NjApp.wire.
        try { imeBar = ImeBar.install(this, root, v, kv) } catch (t: Throwable) { Log.w(NjApp.TAG, "imebar", t) }   // v12.3 #136
        applyRefreshRate()
        holdFirstFrame(root)
        NjApp.warmUp(this) {
            // real ephemeris/calendar data arrived → rebuild screens, refresh notification & widgets
            app?.rebuild(); dataApplied = true; view?.invalidate()
            Notifier.refreshAsync(applicationContext)
        }
        // review 1-H1 (ui.startPage): a cold start without a deep link opens the chosen start page
        val deep = intent?.hasExtra("open") == true || intent?.hasExtra("fullText") == true
        handleOpen(intent)
        if (savedInstanceState == null && !deep) try { app?.openStartPage() } catch (t: Throwable) { Log.w(NjApp.TAG, "start page", t) }   // v13.1.6: logic in NojumApp (settings gate runs it)
        applyNightFilter()
        if (ir.nojum.calendar.gfx.ui.Simple.on) initTts()
        // v13.1.2: a cold start opens NO dialog or sheet (fresh install and upgrades alike) — see LaunchPolicy
        try { ir.nojum.calendar.gfx.ui.LaunchPolicy.coldStart(kv, { kv.sp.contains(it) }, java.util.TimeZone.getDefault().id) } catch (t: Throwable) { Log.w(NjApp.TAG, "launch", t) }
    }

    /** jump fix: the first frame used to be drawn with placeholder day data and then rebuilt when the ephemeris/calendar tables
     *  finished loading (cards changed height and content right after the app appeared). The first draw now waits — the system
     *  launch screen stays up — until that data is ready, at most [FIRST_FRAME_WAIT_MS]; a slow device falls back to the old path. */
    private val FIRST_FRAME_WAIT_MS = 900L
    /** set once the warm-up callback rebuilt the screens with the real data */
    @Volatile private var dataApplied = false
    private fun holdFirstFrame(root: View) {
        if (ir.nojum.calendar.gfx.data.Real.ready) return
        val t0 = android.os.SystemClock.uptimeMillis()
        val vto = root.viewTreeObserver
        vto.addOnPreDrawListener(object : android.view.ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (dataApplied || android.os.SystemClock.uptimeMillis() - t0 > FIRST_FRAME_WAIT_MS) {
                    try { root.viewTreeObserver.removeOnPreDrawListener(this) } catch (_: Throwable) {}
                    return true }
                return false   // the view root schedules the next traversal itself
            }
        })
    }

    /** true only after the user explicitly asked for their position (the permission result then applies it). */
    private var locWanted = false

    /** The window background behind the UI view (seen at start and during transitions) follows light/dark instead of always black:
     *  before the theme is loaded ([early]) from the «حالت نمایش» setting / system night mode, afterwards the theme's own background. */
    private fun applyWindowBg(early: Boolean = false) {
        val c = try {
            if (!early) Theme.BG
            else { val dark = when (settings.kv.int("ui.mode", 0)) { 1 -> false; 2, 3 -> true; else -> Theme.systemDark }
                if (dark) Color.BLACK else 0xFFF4F3FB.toInt() }
        } catch (_: Throwable) { Color.BLACK }
        try { window.decorView.setBackgroundColor(c or 0xFF000000.toInt()) } catch (_: Throwable) {}
    }

    private fun setupWindow() {
        val w = window
        w.statusBarColor = Color.TRANSPARENT
        w.navigationBarColor = Color.TRANSPARENT
        applyWindowBg(early = true)
        if (Build.VERSION.SDK_INT >= 30) {
            w.setDecorFitsSystemWindows(false)
        } else {
            @Suppress("DEPRECATION")
            w.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        }
        if (Build.VERSION.SDK_INT >= 28) w.attributes = w.attributes.apply { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
        if (Build.VERSION.SDK_INT >= 29) { w.isNavigationBarContrastEnforced = false; w.isStatusBarContrastEnforced = false }
    }

    /** v12.0.11 (bug 37b/18): status- and navigation-bar icons follow the luminance of the app background (dark icons on the
     *  light/parchment themes, light icons on dark) — before, white icons sat on the cream background and the clock vanished. */
    private var barsLight: Boolean? = null
    fun applyBars() { try {
        val light = ir.nojum.calendar.gfx.ui.C.lum(ir.nojum.calendar.gfx.ui.Theme.BG) > 0.45 || ir.nojum.calendar.gfx.ui.Theme.isLight
        if (barsLight == light) return; barsLight = light
        val w = window
        if (Build.VERSION.SDK_INT >= 30) { val c = w.insetsController ?: return
            val m = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            c.setSystemBarsAppearance(if (light) m else 0, m) }
        else if (Build.VERSION.SDK_INT >= 23) { @Suppress("DEPRECATION") run {
            var v = w.decorView.systemUiVisibility
            v = if (light) v or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR else v and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
            if (Build.VERSION.SDK_INT >= 26) v = if (light) v or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR else v and View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR.inv()
            w.decorView.systemUiVisibility = v } }
    } catch (t: Throwable) { Log.w(NjApp.TAG, "bars", t) } }

    private fun applyRefreshRate() {
        try {
            val w = window
            if (Build.VERSION.SDK_INT >= 30) {
                val d = display ?: return
                val modes = d.supportedModes
                val cur = d.mode
                val saver = try { (getSystemService(POWER_SERVICE) as android.os.PowerManager).isPowerSaveMode } catch (_: Throwable) { false }
                val want = if (settings.highRefresh && !saver) modes.filter { it.physicalWidth == cur.physicalWidth && it.physicalHeight == cur.physicalHeight }.maxByOrNull { it.refreshRate }
                           else modes.filter { it.physicalWidth == cur.physicalWidth && it.physicalHeight == cur.physicalHeight }.minByOrNull { kotlin.math.abs(it.refreshRate - 60f) }
                if (want != null) w.attributes = w.attributes.apply { preferredDisplayModeId = want.modeId; preferredRefreshRate = want.refreshRate }
            }
        } catch (t: Throwable) { Log.w(NjApp.TAG, "refresh rate", t) }
    }

    /** v12: widgets can ask to open a page ("month" = calendar tab, any other value = a feature id). */
    private fun handleOpen(i: Intent?) {
        i?.getStringExtra("fullText")?.let { txt -> val ttl = i.getStringExtra("fullTitle") ?: ""; i.removeExtra("fullText")   // #108 «متن کامل»
            try { val tv = android.widget.TextView(this).apply { text = txt; textSize = 17f; setTextIsSelectable(true); setPadding(40, 24, 40, 24); setLineSpacing(0f, 1.25f); textDirection = View.TEXT_DIRECTION_RTL
                    try { typeface = FontManager.face(0) } catch (_: Throwable) {} }
                android.app.AlertDialog.Builder(this).setTitle(ttl).setView(android.widget.ScrollView(this).apply { addView(tv) }).setPositiveButton("بستن", null).show() } catch (t: Throwable) { Log.w(NjApp.TAG, "full text", t) }
            return }
        val o = i?.getStringExtra("open") ?: return; i.removeExtra("open")
        try { if (o == "month") { CleanHome.view = 0; app?.select(1); app?.rebuild() } else app?.openFeature(o) } catch (t: Throwable) { Log.w(NjApp.TAG, "open $o", t) } }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); setIntent(i); handleOpen(i) }

    private var lastNotifMissing: Boolean? = null
    override fun onResume() {
        super.onResume()
        try { if (DynamicColor.install(this) && Theme.useDynamic) { app?.restyle(); Notifier.refreshAsync(applicationContext) } } catch (_: Throwable) {}
        // the day may have changed while we were in the background
        val key = (System.currentTimeMillis() / 3_600_000).toString()
        val dayNow = try { ir.nojum.calendar.gfx.ui.DayCache.todayJdn(settings, System.currentTimeMillis()) } catch (_: Throwable) { 0 }
        if ((lastDayKey.isNotEmpty() && lastDayKey != key) || (ir.nojum.calendar.gfx.ui.CleanHome.builtJdn != 0 && dayNow != ir.nojum.calendar.gfx.ui.CleanHome.builtJdn)) app?.rebuild()
        lastDayKey = key
        // permission granted/revoked in system settings while we were away → the NotifHint card follows (no dialog)
        permMissingNow().let { m -> val was = lastNotifMissing; lastNotifMissing = m; if (was != null && was != m) app?.rebuild() }
        lastFeat = null; ticker.removeCallbacksAndMessages(null); ticker.post(tick); applyFullscreen()
        backdrop?.onResume(); try { Perf.onResume(this) } catch (_: Throwable) {}
        SettingsSync.ctx = applicationContext
        SettingsSync.onUi = { app?.liveApply() }
        Ui.host = this   // review L13 / UI: another screen (widget settings) may have replaced it; place changes reschedule adhans through it
        updateBackCallback()
        app?.onPageChange = { ticker.removeCallbacks(tick); ticker.post(tick); updateBackCallback() }
        try { Ui.systemPowerSave = (getSystemService(Context.POWER_SERVICE) as android.os.PowerManager).isPowerSaveMode; Theme.load(settings) } catch (_: Throwable) {}   // v13.1: every setting applies the same moment (no restart / «apply» button)
        ir.nojum.calendar.gfx.ui.occasion.OccasionFx.visible = true   // #83: scenes animate only while the app is on screen
        // (battery saver → OccasionFx.powerSave is set by Theme.load from Ui.saver)
        view?.invalidate()
    }

    /** #94: uiMode is in configChanges, so the activity is not recreated at the system day/night switch — apply it live
     *  (app theme, widgets re-rendered, notifications re-posted with the matching palette). */
    override fun onConfigurationChanged(c: android.content.res.Configuration) {
        super.onConfigurationChanged(c)
        val dark = (c.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        if (dark != Theme.systemDark) {
            Theme.systemDark = dark; ir.nojum.calendar.gfx.ui.WStyle.sysNight = dark
            try { Theme.load(settings); AndroidG2.clearCaches(); app?.restyle(); applyWindowBg() } catch (t: Throwable) { Log.w(NjApp.TAG, "theme switch", t) }
            Notifier.refreshAsync(applicationContext, "uimode")   // 13.2.2: re-posts the alerts too (NjApp does the same with the app in the background)
        }
    }

    override fun onPause() { super.onPause(); ir.nojum.calendar.gfx.ui.occasion.OccasionFx.visible = false; backdrop?.onPause(); try { Perf.onPause(this) } catch (_: Throwable) {}; lastDayKey = (System.currentTimeMillis() / 3_600_000).toString(); ticker.removeCallbacksAndMessages(null); compass(false) }

    // ------------------------------------------------------------------------------------------ feature-page hooks
    // (feature pages live in gfx/ui/feat, owned by another agent → reached by reflection so their refactors can't break the build)
    private val SEC = arrayOf("home", "tools", "reminders", "settings")
    private val ticker = android.os.Handler(android.os.Looper.getMainLooper())
    private var lastFeat: String? = null
    private val tick = object : Runnable { override fun run() {
        val f = app?.currentFeature
        applyBars()
        if (f != lastFeat) {
            compass(f == "qibla" || f == "compass6")
            // v13.1: opening «مکان» no longer applies a (possibly stale) last-known fix — the page's «مکان من» row asks explicitly
            lastFeat = f
        }
        // review H6 / #133 (v12.2): one redraw at each minute boundary, so time-based cards (prayer countdown, next prayer) never freeze
        val m = System.currentTimeMillis() / 60_000L; if (m != lastMinute) { lastMinute = m
            // review N-H1 (v12.4): a new local day (midnight, zone or place change) rebuilds the screens; otherwise just redraw
            val j = try { ir.nojum.calendar.gfx.ui.DayCache.todayJdn(settings, System.currentTimeMillis()) } catch (_: Throwable) { 0 }
            val b = lastTickJdn; lastTickJdn = j
            if (j != 0 && b != 0 && j != b) app?.rebuild() else view?.invalidate() }
        // v13.1 battery (N-L9): no 1 Hz loop — the next run is the exact next minute boundary; page changes run it at once
        // (NojumApp.onPageChange). Removed in onPause → zero work while the activity is not visible.
        ticker.postDelayed(this, 60_000L - System.currentTimeMillis() % 60_000L + 30L)
    } }
    private var lastMinute = 0L; private var lastTickJdn = 0
    // review 3-L9: the reflective hook is resolved once per (class, method, arity) — not on every compass sensor event
    private val hookCache = HashMap<String, java.lang.reflect.Method?>()
    private fun featStatic(cls: String, m: String, vararg a: Any?): Any? = try {
        val k = "$cls.$m/${a.size}"
        val mt = if (hookCache.containsKey(k)) hookCache[k] else (try { Class.forName("ir.nojum.calendar.gfx.ui.feat.$cls").methods.firstOrNull { it.name == m && it.parameterTypes.size == a.size } } catch (_: Throwable) { null }).also { hookCache[k] = it }
        mt?.invoke(null, *a)
    } catch (t: Throwable) { Log.w(NjApp.TAG, "hook $cls.$m", t); null }
    private var compassOn = false
    private fun compass(on: Boolean) {
        val sm = getSystemService(Context.SENSOR_SERVICE) as? android.hardware.SensorManager ?: return
        if (on && !compassOn) { val sn = sm.getDefaultSensor(android.hardware.Sensor.TYPE_ROTATION_VECTOR) ?: return; sm.registerListener(this, sn, android.hardware.SensorManager.SENSOR_DELAY_UI)
            sm.getDefaultSensor(android.hardware.Sensor.TYPE_MAGNETIC_FIELD)?.let { sm.registerListener(this, it, android.hardware.SensorManager.SENSOR_DELAY_UI) }
            try { val s = app?.s; if (s != null) decl = android.hardware.GeomagneticField(s.lat, s.lon, s.kv.float("place.elev", 0f), System.currentTimeMillis()).declination } catch (_: Throwable) {}
            compassOn = true }
        else if (!on && compassOn) { sm.unregisterListener(this); compassOn = false; featStatic("QiblaPage", "setHeading", null as Float?); featStatic("Qibla9", "clearSensor") }
    }
    private val rotM = FloatArray(9); private val ori = FloatArray(3); private var smooth = Float.NaN
    private var decl = Float.NaN; private var magAcc = -1; private var fieldUT = Float.NaN; private var declKey = ""; @Volatile private var trueHeading = 0f
    override fun onSensorChanged(e: android.hardware.SensorEvent) {
        if (e.sensor.type == android.hardware.Sensor.TYPE_MAGNETIC_FIELD) {
            fieldUT = Math.sqrt((e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2]).toDouble()).toFloat(); magAcc = e.accuracy; return }
        try {
            android.hardware.SensorManager.getRotationMatrixFromVector(rotM, e.values); android.hardware.SensorManager.getOrientation(rotM, ori)
            var az = Math.toDegrees(ori[0].toDouble()).toFloat(); az = (az + 360f) % 360f
            smooth = if (smooth.isNaN()) az else { var d = az - smooth; if (d > 180) d -= 360; if (d < -180) d += 360; (smooth + d * .2f + 360f) % 360f }
            // review 3-H1: the rotation vector gives a MAGNETIC azimuth; Compass6 draws true bearings (qibla, Sun, Moon) → true heading =
            // magnetic + WMM declination of the CURRENT place (recomputed when the place changes)
            val s0 = settings; val dk = "${s0.lat},${s0.lon}"
            if (dk != declKey) { declKey = dk; try { decl = android.hardware.GeomagneticField(s0.lat, s0.lon, s0.kv.float("place.elev", 0f), System.currentTimeMillis()).declination } catch (_: Throwable) {} }
            trueHeading = ((smooth + (if (decl.isNaN()) 0f else decl)) % 360f + 360f) % 360f
            if (ir.nojum.calendar.gfx.ui.V6Hooks.heading == null) ir.nojum.calendar.gfx.ui.V6Hooks.heading = { if (compassOn) trueHeading else null }
            featStatic("QiblaPage", "setHeading", smooth); featStatic("Qibla9", "setSensor", az, decl, magAcc, fieldUT); V6Android.tilt = floatArrayOf(Math.toDegrees(ori[1].toDouble()).toFloat(), Math.toDegrees(ori[2].toDouble()).toFloat()); Ui.frame(); view?.postInvalidateOnAnimation()
        } catch (_: Throwable) {}
    }
    override fun onAccuracyChanged(sensor: android.hardware.Sensor?, accuracy: Int) { if (sensor?.type == android.hardware.Sensor.TYPE_MAGNETIC_FIELD) magAcc = accuracy }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (!backInApp()) @Suppress("DEPRECATION") super.onBackPressed()
    }
    /** v13.1.7: one back rule for the legacy key path and predictive back — keyboard bar, then the app's own page stack. */
    private fun backInApp(): Boolean {
        imeBar?.let { if (it.visible) { it.hide(); return true } }
        val handled = try { app?.back() ?: false } catch (t: Throwable) { false }
        view?.invalidate(); updateBackCallback(); return handled
    }
    /** v13.1.7 predictive back (Android 13+; the manifest opts this activity in with android:enableOnBackInvokedCallback).
     *  review L14: the callback is registered ONLY while there is something to go back to inside the app (keyboard bar, dialog,
     *  feature page, a tab other than Today). At the root it is unregistered, so the system plays its back-to-home animation
     *  and does its own default. Re-evaluated on every frame/touch (cheap) and on page changes. */
    private var backCb: Any? = null
    private var backRegistered = false
    private fun registerPredictiveBack() { updateBackCallback() }
    private val canGoBackM: java.lang.reflect.Method? by lazy { try { NojumApp::class.java.methods.firstOrNull { it.name == "canGoBack" && it.parameterTypes.isEmpty() } } catch (_: Throwable) { null } }
    private val dialogsF: java.lang.reflect.Field? by lazy { try { NojumApp::class.java.getDeclaredField("dialogs").apply { isAccessible = true } } catch (_: Throwable) { null } }
    private fun hasInAppBack(): Boolean {
        if (imeBar?.visible == true) return true
        val a = app ?: return false
        canGoBackM?.let { m -> return try { m.invoke(a) as? Boolean ?: true } catch (_: Throwable) { true } }
        if (a.currentFeature != null || a.current != 0) return true
        val f = dialogsF ?: return true   // unknown app state → keep handling back in-app (the previous behaviour)
        return try { (f.get(a) as? Collection<*>)?.isNotEmpty() ?: true } catch (_: Throwable) { true }
    }
    private fun updateBackCallback() {
        if (Build.VERSION.SDK_INT < 33 || isDestroyed) return
        val want = hasInAppBack()
        if (want == backRegistered) return
        try {
            val cb = (backCb as? android.window.OnBackInvokedCallback) ?: android.window.OnBackInvokedCallback {
                if (!backInApp()) { if (isTaskRoot) moveTaskToBack(true) else finish() }
                updateBackCallback()
            }.also { backCb = it }
            if (want) onBackInvokedDispatcher.registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, cb)
            else onBackInvokedDispatcher.unregisterOnBackInvokedCallback(cb)
            backRegistered = want
        } catch (t: Throwable) { Log.w(NjApp.TAG, "back callback", t) }
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean = super.onKeyUp(keyCode, event)

    // ------------------------------------------------------------------------------------------ UiHost
    override fun haptic() { if (settings.haptics) view?.haptic() }

    override fun pickFont() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
            .putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("font/ttf", "font/otf", "font/sfnt", "application/x-font-ttf", "application/x-font-otf", "application/font-sfnt", "application/vnd.ms-opentype", "application/octet-stream"))
        try { @Suppress("DEPRECATION") startActivityForResult(i, REQ_FONT) } catch (t: Throwable) {
            try { @Suppress("DEPRECATION") startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), REQ_FONT) }
            catch (t2: Throwable) { app?.toast("انتخاب‌گر فایل در دسترس نیست") }
        }
    }

    override fun listFonts(): List<Pair<String, String>> = try { FontManager.list(this) } catch (_: Throwable) { emptyList() }
    override fun selectFont(file: String) {
        val label = listFonts().firstOrNull { it.first == file }?.second ?: file
        settings.customFont = file; settings.customFontName = label
        try { FontManager.load(this, settings) } catch (_: Throwable) { settings.customFont = ""; FontManager.load(this, settings) }
        AndroidG2.clearCaches(); app?.restyle(); app?.toast("قلم «$label» فعال شد"); refreshNotification()
    }
    override fun deleteFont(file: String) {
        FontManager.delete(this, file)
        if (settings.customFont == file) resetFont() else { app?.restyle(); app?.toast("قلم حذف شد") }
    }
    /** review M11: «add to phone calendar» — the permission is checked and requested on the UI thread; after a grant the insert
     *  continues by itself (onRequestPermissionsResult, REQ_CAL), so the user does not have to tap again. */
    private var calPending = false
    private fun calInsertWithPermission() {
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.WRITE_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            calPending = true
            try { requestPermissions(arrayOf(Manifest.permission.WRITE_CALENDAR, Manifest.permission.READ_CALENDAR), Export12Android.REQ_CAL) }
            catch (t: Throwable) { calPending = false; Log.w(NjApp.TAG, "cal perm", t) }
            return
        }
        Thread { try { Export12Android.calInsert(this) } catch (t: Throwable) { Log.w(NjApp.TAG, "cal", t); Export12.calResult = "افزودن به تقویم انجام نشد." }; runOnUiThread { app?.rebuild() } }.start()
    }
    /** review L16: nothing to do when already exempt; the direct exemption request (sideload / Bazaar / Myket builds) falls back to
     *  the system list of battery-optimised apps, which is what a Play build must use (REQUEST_IGNORE_BATTERY_OPTIMIZATIONS
     *  needs a policy exception there). */
    private fun openBatterySettings() {
        val pmr = getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
        if (pmr?.isIgnoringBatteryOptimizations(packageName) == true) { app?.toast("بهینه‌سازی باتری برای این برنامه خاموش است"); return }
        try { @Suppress("BatteryLife") startActivity(Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).setData(Uri.parse("package:$packageName"))) }
        catch (t: Throwable) { try { startActivity(Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } catch (_: Throwable) { app?.toast("از تنظیمات باتری گوشی، این برنامه را «بدون محدودیت» کنید") } }
    }
    override fun rescheduleAlerts() { refreshNotification(); checkFullScreenIntent() }

    /** review H5: the full-screen adhan needs «USE_FULL_SCREEN_INTENT» on Android 14+. Opens the system page for it only when it
     *  is really missing; when allowed just says so. */
    private fun openFullScreenSettings() {
        if (AdhanActivity.canFullScreen(this)) { app?.toast("نمایش تمام‌صفحه‌ی اذان مجاز است"); return }
        fsiPrompted = true
        app?.toast("برای نمایش تمام‌صفحه‌ی اذان، اجازه‌ی «اعلان تمام‌صفحه» را روشن کنید؛ تا آن زمان اذان به‌صورت اعلان بازشو می‌آید")
        try { if (Build.VERSION.SDK_INT >= 34) startActivity(Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).setData(Uri.parse("package:$packageName"))) }
        catch (t: Throwable) { try { startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, packageName)) } catch (_: Throwable) {} }
    }
    /** Called after alert settings change: when the full-screen adhan is chosen but not allowed, guide the user once per choice. */
    private var fsiPrompted = false
    private fun checkFullScreenIntent() {
        val want = try { settings.kv.int("adhan.display", 0) == 1 } catch (_: Throwable) { false }
        if (!want) { fsiPrompted = false; return }
        if (fsiPrompted || AdhanActivity.canFullScreen(this)) return
        fsiPrompted = true; openFullScreenSettings()
    }

    override fun resetFont() {
        settings.customFont = ""; settings.customFontName = ""
        FontManager.load(this, settings); AndroidG2.clearCaches(); app?.restyle(); app?.toast("قلم وزیرمتن فعال شد"); refreshNotification()
    }

    override fun applyFont() { applyRefreshRate(); applyFullscreen(); AndroidG2.clearCaches(); app?.restyle() }
    /** v12.0.11 (bug 17): full-screen toggle (Settings › نمایش). Off → bars shown again immediately. */
    private fun applyFullscreen() { try {
        val on = settings.fullscreen; val w = window
        if (Build.VERSION.SDK_INT >= 30) { val c = w.insetsController ?: return
            if (on) { c.systemBarsBehavior = android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE; c.hide(android.view.WindowInsets.Type.systemBars()) }
            else c.show(android.view.WindowInsets.Type.systemBars()) }
        else @Suppress("DEPRECATION") run {
            val base = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            val imm = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            val keep = w.decorView.systemUiVisibility and (View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR)
            w.decorView.systemUiVisibility = base or keep or (if (on) imm else 0) }
        view?.requestApplyInsets()
    } catch (t: Throwable) { Log.w(NjApp.TAG, "fullscreen", t) } }
    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); if (hasFocus && settings.fullscreen) applyFullscreen() }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION") super.onActivityResult(requestCode, resultCode, data)
        if ((requestCode == 62 || requestCode == 63) && resultCode == RESULT_OK) { val u = data?.data ?: return
            Thread { try {
                if (requestCode == 62) { contentResolver.openOutputStream(u)?.use { it.write(V6Android.pendingBackup.toByteArray()) }; runOnUiThread { app?.toast("پشتیبان ذخیره شد") } }
                else { val txt = contentResolver.openInputStream(u)?.use { String(it.readBytes()) } ?: ""; val n = V6Hooks.restore(settings.kv, txt)
                    runOnUiThread { app?.toast(if (n > 0) "${Fa.d(n)} مورد بازیابی شد" else "فایل پشتیبان معتبر نیست"); app?.restyle(); rescheduleAlerts() } }
            } catch (t: Throwable) { runOnUiThread { app?.toast("خواندن/نوشتن فایل ممکن نشد") } } }.start(); return }
        if (requestCode == Export12Android.REQ_PHOTO && resultCode == RESULT_OK) { val u = data?.data ?: return; Thread { try { Export12Android.onPhoto(this, u) } catch (t: Throwable) { Log.w(NjApp.TAG, "photo", t) }; runOnUiThread { app?.rebuild() } }.start(); return }
        if (requestCode == 45 && resultCode == RESULT_OK) { val u = data?.data ?: return   // v12.0.3: صلوات audio, any quality the user owns (copied as is — never re-encoded)
            Thread { try { val f = java.io.File(filesDir, "salawat_audio"); contentResolver.openInputStream(u)?.use { i -> f.outputStream().use { i.copyTo(it) } }
                settings.kv.put("sal.file", f.absolutePath); settings.kv.put("sal.fileName", displayName(u) ?: "فایل صوتی"); runOnUiThread { app?.toast("صدای صلوات ذخیره شد"); app?.rebuild() } } catch (t: Throwable) { runOnUiThread { app?.toast("خواندن فایل ممکن نشد") } } }.start(); return }
        if (requestCode == REQ_ADHAN && resultCode == RESULT_OK) { val u = data?.data ?: return
            Thread { try { val f = java.io.File(filesDir, "adhan_audio"); contentResolver.openInputStream(u)?.use { i -> f.outputStream().use { i.copyTo(it) } }
                settings.kv.put("adhan.sound", 2); settings.kv.put("adhan.file", f.absolutePath); runOnUiThread { app?.toast("صدای اذان ذخیره شد"); app?.rebuild() } } catch (t: Throwable) { runOnUiThread { app?.toast("خواندن فایل ممکن نشد") } } }.start(); return }
        if (requestCode != REQ_FONT || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        val name = displayName(uri) ?: "font.ttf"
        val low = name.lowercase()
        if (!(low.endsWith(".ttf") || low.endsWith(".otf") || low.endsWith(".ttc"))) app?.toast("فایل باید TTF یا OTF باشد؛ تلاش می‌کنیم…")
        Thread {
            val stored = try { FontManager.importFont(this, uri, name) } catch (t: Throwable) { Log.e(NjApp.TAG, "font import", t); null }
            runOnUiThread {
                if (stored == null) { app?.toast("این فایل قلم معتبر نیست") ; return@runOnUiThread }
                settings.customFont = stored; settings.customFontName = name.substringBeforeLast('.')
                try { FontManager.load(this, settings) } catch (t: Throwable) { settings.customFont = ""; FontManager.load(this, settings) }
                AndroidG2.clearCaches(); app?.restyle(); app?.toast("قلم «${settings.customFontName}» فعال شد")
                Notifier.refreshAsync(applicationContext)
            }
        }.start()
    }

    private fun displayName(uri: Uri): String? = try {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    } catch (t: Throwable) { null } ?: uri.lastPathSegment

    override fun openScene(id: String) {
        try { startActivity(Intent(this, SceneActivity::class.java).putExtra(SceneActivity.EXTRA_SCENE, id)) }
        catch (t: Throwable) { Log.e(NjApp.TAG, "scene", t); app?.toast("نمای سه‌بعدی باز نشد") }
    }

    override fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        // review C1: after a second denial Android no longer shows the dialog (rationale false although we asked before) →
        // the app's notification settings page is the only way left
        if (kv.bool("perm.notif.asked", false) && !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
            app?.toast("اعلان‌ها برای این برنامه خاموش است؛ از تنظیمات گوشی «اجازه‌ی اعلان» را روشن کنید")
            try { startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, packageName)) }
            catch (_: Throwable) { try { startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(Uri.parse("package:$packageName"))) } catch (_: Throwable) {} }
            return
        }
        kv.put("perm.notif.asked", true)
        try { requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIF) } catch (t: Throwable) { Log.w(NjApp.TAG, "notif perm", t) }
    }

    /** LaunchPolicy: POST_NOTIFICATIONS is never asked on launch/resume. The switches ask when the user turns a notification
     *  feature on; when one is already on without the permission, gfx/ui/NotifHint shows a non-modal card with an «اجازه دادن» button. */
    override fun notificationPermissionMissing(): Boolean = lastNotifMissing ?: permMissingNow()   // perf: cached (refreshed on resume / result)
    private fun permMissingNow(): Boolean =
        Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    override fun requestExactAlarm() {
        if (Build.VERSION.SDK_INT >= 31 && !exactAlarmAllowed()) {
            try { startActivity(Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName"))) }
            catch (t: Throwable) { app?.toast("از تنظیمات گوشی اجازه‌ی هشدار دقیق را بدهید") }
        } else app?.toast("هشدارهای دقیق مجاز است")
    }

    override fun exactAlarmAllowed(): Boolean = try { Notifier.canExact(this) } catch (_: Throwable) { false }

    override fun refreshNotification() { Notifier.refreshAsync(applicationContext, "settings") }   // review M10: one queue, merged

    override fun toast(s: String) { app?.toast(s) }
    override fun action(name: String, arg: String): Boolean = try { when {
        name == "alarm" -> { startActivity(Intent(android.provider.AlarmClock.ACTION_SET_ALARM).putExtra(android.provider.AlarmClock.EXTRA_MESSAGE, arg.ifEmpty { "تقویم نجومی" })); true }
        name == "exactAlarm" -> { if (Build.VERSION.SDK_INT >= 31) startActivity(Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).setData(android.net.Uri.parse("package:" + packageName))); true }
        name == "appDetails" -> { startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(android.net.Uri.parse("package:" + packageName))); true }
        name == "oem" -> { Oem.open(this, arg) }
        name == "widgetsUpdate" -> { val c = applicationContext; Thread { try { ArtWidget.updateAll(c); DateWidget.updateAll(c) } catch (_: Throwable) {} }.start(); true }
        name == "askLocation" -> { locWanted = true; if (!hasLocation()) askLocation() else updateLocationIfAuto(); true }
        name == "perfReport" -> { Perf.show(this); true }   // #105 «گزارش کندی»
        name == "aod" -> { startActivity(Intent(this, AodActivity::class.java)); true }
        name == "calendarPerm" -> { if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) requestPermissions(arrayOf(Manifest.permission.READ_CALENDAR), 61); true }
        name == "backupExport" -> { V6Android.pendingBackup = arg; @Suppress("DEPRECATION") startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE, "nojum-backup-" + java.time.LocalDate.now() + ".json"), 62); true }
        name == "backupImport" -> { @Suppress("DEPRECATION") startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 63); true }
        name == "pickAdhan" -> { @Suppress("DEPRECATION") startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*"), REQ_ADHAN); true }
        name == "pickSalawat" -> { @Suppress("DEPRECATION") startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*"), 45); true }
        name == "testSalawat" -> { val f = settings.kv.str("sal.file", ""); if (f.isNotEmpty() && java.io.File(f).exists()) AdhanService.startFile(this, "صلوات خاصه امام رضا (ع)", "پخش آزمایشی", f) else app?.toast("هنوز فایل صوتی انتخاب نشده است"); true }
        name == "stopSalawat" -> { AdhanService.stop(this); true }
        name == "testAdhan" -> { AdhanService.start(this, "اذان آزمایشی", "پخش صدای انتخاب‌شده"); true }
        name == "stopAdhan" -> { AdhanService.stop(this); true }
        name == "notifSettings" -> { startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, packageName)); true }
        name == "channel" -> { startActivity(Intent(android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, packageName).putExtra(android.provider.Settings.EXTRA_CHANNEL_ID, arg)); true }
        name == "battery" -> { openBatterySettings(); true }
        name == "iconMode" -> { Thread { IconSwitcher.apply(applicationContext) }.start(); true }
        name == "widgets" -> { Notifier.refreshAsync(applicationContext); true }
        name == "url" -> { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(arg))); true }
        name == "shareImage" -> Export12Android.shareImage(this)
        name == "sharePdf" -> { if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) Export12Android.sharePdf(this) else { runOnUiThread { try { Export12Android.sharePdf(this) } catch (t: Throwable) { Log.w(NjApp.TAG, "pdf", t) } }; true } }
        name == "pickPhoto" -> Export12Android.pickPhoto(this)
        name == "calInsert" -> { runOnUiThread { calInsertWithPermission() }; true }
        name == "share" -> { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, arg), "اشتراک / ذخیره")); true }
        name == "adhanPreview" -> { startActivity(Intent(this, AdhanActivity::class.java).putExtra("title", "وقت اذان ظهر").putExtra("text", "پیش‌نمایش نمایش تمام‌صفحه").putExtra("prayer", arg.toIntOrNull() ?: 1)); true }
        name == "testAlarm" -> { val secs = arg.toIntOrNull() ?: 60; Thread { try { Alerts.scheduleTest(applicationContext, secs) } catch (t: Throwable) { Log.w(NjApp.TAG, "test alarm", t) } }.start(); true }
        name == "diag" -> { Diag.fill(this); true }
        // v13.1.1 «حالت ساده»: read aloud (Persian TextToSpeech, only when the phone has a Persian voice)
        name == "ttsInit" -> { initTts(); true }
        name == "speak" -> { val t = tts; if (t != null && ir.nojum.calendar.gfx.ui.Simple.ttsOk) t.speak(arg, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "nj") else initTts(); true }
        // review 1-H1: the actions of Settings › تنظیمات نجوم علمی (were missing → «else -> false»)
        name == "astroAlerts" || name == "settingsChanged" -> { Notifier.refreshAsync(applicationContext, "settings"); app?.restyle(); true }
        name == "nightFilter" -> { applyNightFilter(); app?.restyle(); view?.invalidate(); true }
        name == "fullScreenPerm" -> { openFullScreenSettings(); true }
        else -> false } } catch (t: Throwable) { Log.w(NjApp.TAG, "action $name", t); app?.toast("این گزینه روی این گوشی در دسترس نیست"); false }
    /** review 1-H1 (ui.nightRed): observing mode — the whole window through a red-only colour matrix (luminance → red channel). */
    private fun applyNightFilter() { try {
        val on = settings.kv.bool("ui.nightRed", false); val d = window.decorView
        if (on) { val m = android.graphics.ColorMatrix(floatArrayOf(.30f, .59f, .11f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 1f, 0f))
            d.setLayerType(View.LAYER_TYPE_HARDWARE, android.graphics.Paint().apply { colorFilter = android.graphics.ColorMatrixColorFilter(m) }) }
        else d.setLayerType(View.LAYER_TYPE_NONE, null)
    } catch (t: Throwable) { Log.w(NjApp.TAG, "night", t) } }
    override fun back() { onBackPressed() }
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        val k = event.keyCode
        if ((k == android.view.KeyEvent.KEYCODE_VOLUME_UP || k == android.view.KeyEvent.KEYCODE_VOLUME_DOWN)) {
            val used = if (event.action == android.view.KeyEvent.ACTION_DOWN) { if (event.repeatCount == 0) featStatic("TasbihPro", "volumeTap", k == android.view.KeyEvent.KEYCODE_VOLUME_DOWN) as? Boolean ?: false else featStatic("TasbihPro", "volumeActive") as? Boolean ?: false }
                       else featStatic("TasbihPro", "volumeActive") as? Boolean ?: false
            if (used) { window.decorView.postInvalidate(); return true }
        }
        return super.dispatchKeyEvent(event)
    }

    // ------------------------------------------------------------------------------------------ permissions & location
    private var tts: android.speech.tts.TextToSpeech? = null
    private fun initTts() { if (tts != null) return
        try { tts = android.speech.tts.TextToSpeech(applicationContext) { st ->
            val ok = st == android.speech.tts.TextToSpeech.SUCCESS && try { val loc = java.util.Locale("fa", "IR"); val r = tts?.isLanguageAvailable(loc) ?: -2
                if (r >= android.speech.tts.TextToSpeech.LANG_AVAILABLE) { tts?.language = loc; true } else false } catch (_: Throwable) { false }
            ir.nojum.calendar.gfx.ui.Simple.ttsOk = ok
            runOnUiThread { if (ok && ir.nojum.calendar.gfx.ui.Simple.on) app?.rebuild() } } } catch (t: Throwable) { Log.w(NjApp.TAG, "tts", t) } }
    override fun onDestroy() {
        try { tts?.shutdown() } catch (_: Throwable) {}; tts = null
        // review L13: no static reference keeps the destroyed activity alive — cleared only when it still points at THIS one
        // (a new MainActivity may already have taken over)
        if (Ui.host === this) Ui.host = null
        SettingsSync.onUi = null
        view?.let { v -> if (Ui.poke === v.pokeFn) Ui.poke = null }   // the view's invalidate lambda pins this activity (cleared only while it is still ours)
        if (compassOn) compass(false)
        V6Hooks.heading = null
        locSeq++; locHandler.removeCallbacksAndMessages(null)
        ticker.removeCallbacksAndMessages(null)
        if (Build.VERSION.SDK_INT >= 33) (backCb as? android.window.OnBackInvokedCallback)?.let { if (backRegistered) try { onBackInvokedDispatcher.unregisterOnBackInvokedCallback(it) } catch (_: Throwable) {} }
        backRegistered = false
        super.onDestroy()
    }

    // integration hooks with gfx/ui (fix-ui): memory trimming and UI state across process death / recreation
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        try { ir.nojum.calendar.gfx.ui.MemTrim.trim(level) } catch (t: Throwable) { Log.w(NjApp.TAG, "trim", t) }
    }
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        try { ir.nojum.calendar.gfx.ui.UiState.save(outState) } catch (t: Throwable) { Log.w(NjApp.TAG, "ui state save", t) }
    }
    private fun hasLocation() = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED || checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    /** Asked only when a feature needs the position (place picker «مکان من», automatic place). */
    private fun askLocation() { try { requestPermissions(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION), REQ_PERMS) } catch (_: Throwable) {} }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == Export12Android.REQ_CAL) {
            val ok = permissions.indexOf(Manifest.permission.WRITE_CALENDAR).let { it >= 0 && grantResults.getOrNull(it) == PackageManager.PERMISSION_GRANTED }
            val wanted = calPending; calPending = false
            if (ok && wanted) calInsertWithPermission()
            else if (!ok) { Export12.calResult = "بدون اجازه‌ی تقویم، رویدادها به تقویم گوشی افزوده نمی‌شوند."; app?.rebuild() }
        }
        val ni = permissions.indexOf(Manifest.permission.POST_NOTIFICATIONS)
        if (ni >= 0) {
            lastNotifMissing = permMissingNow(); app?.rebuild()   // NotifHint card shows/hides with the result
            if (grantResults.getOrNull(ni) == PackageManager.PERMISSION_GRANTED) refreshNotification()
            else if (settings.ongoingNotification || settings.prayerAlerts) app?.toast("بدون اجازه‌ی اعلان، تاریخ در نوار وضعیت و یادآورها نمایش داده نمی‌شوند. هر وقت خواستید از تنظیمات اعلان دوباره روشنش کنید.")
        }
        if (locWanted && permissions.any { it == Manifest.permission.ACCESS_COARSE_LOCATION || it == Manifest.permission.ACCESS_FINE_LOCATION }) updateLocationIfAuto()
    }

    /** Only on the user's explicit request («مکان من»). review M7: a last-known fix is used only when it is a few minutes old;
     *  otherwise a FRESH fix is requested from every enabled provider (getCurrentLocation on API 30+, requestSingleUpdate before),
     *  the first answer wins, and after [LOC_TIMEOUT] a last-known fix ≤ 30 min old is the fallback. */
    private fun updateLocationIfAuto() {
        if (!locWanted) return
        locWanted = false
        if (!hasLocation()) return
        val lm = getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return
        val last: Location? = try { lm.getProviders(true).mapNotNull { p -> try { @Suppress("MissingPermission") lm.getLastKnownLocation(p) } catch (_: SecurityException) { null } }.maxByOrNull { it.time } } catch (_: Throwable) { null }
        val now = System.currentTimeMillis()
        if (last != null && now - last.time <= 2 * 60_000L) { applyLocation(last); return }
        val providers = try { lm.getProviders(true).filter { it != LocationManager.PASSIVE_PROVIDER } } catch (_: Throwable) { emptyList<String>() }
        if (providers.isEmpty()) { locFallback(last, "مکان‌یابی گوشی خاموش است؛ آن را روشن کنید یا مکان را از فهرست انتخاب کنید"); return }
        locSeq++; val seq = locSeq
        app?.toast("در حال یافتن موقعیت شما…")
        val cancels = ArrayList<() -> Unit>()
        var done = false
        val timeout = Runnable { if (!done && seq == locSeq) { done = true; cancels.forEach { try { it() } catch (_: Throwable) {} }; locFallback(last, "موقعیت تازه‌ای پیدا نشد؛ مکان را از فهرست انتخاب کنید") } }
        val onFix: (Location?) -> Unit = { l -> runOnUiThread {
            if (!done && seq == locSeq && l != null) { done = true; locHandler.removeCallbacks(timeout); cancels.forEach { try { it() } catch (_: Throwable) {} }; applyLocation(l) } } }
        for (p in providers) try {
            if (Build.VERSION.SDK_INT >= 30) {
                val cs = android.os.CancellationSignal(); cancels += { cs.cancel() }
                @Suppress("MissingPermission") lm.getCurrentLocation(p, cs, mainExecutor) { l -> onFix(l) }
            } else {
                val ll = object : android.location.LocationListener {
                    override fun onLocationChanged(l: Location) { onFix(l) }
                    @Deprecated("Deprecated in Java") override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                    override fun onProviderEnabled(provider: String) {}
                    override fun onProviderDisabled(provider: String) {}
                }
                cancels += { lm.removeUpdates(ll) }
                @Suppress("DEPRECATION", "MissingPermission") lm.requestSingleUpdate(p, ll, android.os.Looper.getMainLooper())
            }
        } catch (t: Throwable) { Log.w(NjApp.TAG, "location $p", t) }
        locHandler.postDelayed(timeout, LOC_TIMEOUT)
    }
    private val LOC_TIMEOUT = 20_000L
    /** own handler: onResume clears [ticker], and the permission dialog that precedes a fix pauses/resumes the activity */
    private val locHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var locSeq = 0
    private fun locFallback(last: Location?, msg: String) {
        if (last != null && System.currentTimeMillis() - last.time <= 30 * 60_000L) applyLocation(last) else toast(msg)
    }

    /** The nearest city to [loc] becomes the chosen place. */
    private fun applyLocation(loc: Location) {
        val lat = loc.latitude; val lon = loc.longitude
        Thread {
            val near = try { ir.nojum.calendar.places.PlaceDb.displayPlaceFor(lat, lon)?.place } catch (t: Throwable) { Log.w(NjApp.TAG, "nearest", t); null }
            val name = near?.displayName
            // review cal-H1 (v12.4): the zone follows the fix (place record → country polygon → device zone), never the previous place's
            // review 4-H2: without a place record the PHONE's zone (set by the network where the phone is) beats a country guess from a
            // coarse border polygon (a census village in Sistan was put on Asia/Karachi); the guess is used only for a UTC/GMT device
            val dev = java.util.TimeZone.getDefault().id
            val tz = near?.tz?.takeIf { it.isNotEmpty() } ?: (if (dev.isNotEmpty() && !dev.startsWith("UTC") && !dev.startsWith("GMT") && !dev.startsWith("Etc/")) dev else null)
                ?: try { ir.nojum.calendar.places.PlaceDb.zoneFor(lat, lon) } catch (_: Throwable) { null } ?: ""
            val cc = near?.countryCode ?: (try { ir.nojum.calendar.places.PlaceDb.countryAt(lat, lon) } catch (_: Throwable) { null } ?: "")
            runOnUiThread {
                val changed = kotlin.math.abs(settings.lat - lat) > 0.01 || kotlin.math.abs(settings.lon - lon) > 0.01
                val nm = name ?: "مکان من"
                val renamed = nm != settings.placeName
                settings.lat = lat.toFloat(); settings.lon = lon.toFloat(); settings.placeName = nm; kv.put("place.manual", true); kv.sp.edit().remove("place.autoName").apply()
                if (changed || renamed) { kv.put("place.id", "0"); kv.put("place.sub", ""); kv.put("place.elev", 0f); kv.put("place.tz", tz); kv.put("place.cc", cc); app?.rebuild(); refreshNotification() }
                rescheduleAlerts()   // v13.1.2: adhan text/times follow the place the app shows
            }
        }.start()
    }

}
