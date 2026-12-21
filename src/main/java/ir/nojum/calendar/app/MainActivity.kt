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
        val v = UiHostView(this, a)
        view = v
        // v10: backdrop + particles on a render thread (TextureView) behind the transparent UI view
        val root = android.widget.FrameLayout(this)
        // v12.4 lite (default): no backdrop TextureView / render thread at all — the UI view paints a flat static background itself,
        // which removes one full-screen layer of overdraw and a second rendering thread. Full graphics keep the backdrop.
        if (!Ui.lite) try { val bd = BackdropView(this, a); backdrop = bd; root.addView(bd, android.widget.FrameLayout.LayoutParams(-1, -1)); SeasonFx.external = true; v.onFrame = { bd.wake(); Perf.screenNow(a.currentFeature ?: SEC[a.current.coerceIn(0, 3)], Ui.lastTouch) } }
        catch (t: Throwable) { Log.w(NjApp.TAG, "backdrop", t); SeasonFx.external = false }
        else { SeasonFx.external = false; v.onFrame = { Perf.screenNow(a.currentFeature ?: SEC[a.current.coerceIn(0, 3)], Ui.lastTouch) } }
        root.addView(v, android.widget.FrameLayout.LayoutParams(-1, -1))
        try { Perf.install(this) } catch (t: Throwable) { Log.w(NjApp.TAG, "perf", t) }   // #105 recorder
        setContentView(root)
        if (Ui.lite) try { window.setBackgroundDrawable(null) } catch (_: Throwable) {}   // v12.4: the UI view paints every pixel → no window-background overdraw
        // v12.3 #135: register the feat9 index (sets the extra-occasions hook for the main calendar) off the UI thread
        // review N9 (v12.4): the feat9 page index is no longer class-initialised on a raw startup thread (a class-init lock the UI
        // thread could block on). It loads lazily on the first feature lookup; the extra-occasions hook is set in NjApp.wire.
        try { imeBar = ImeBar.install(this, root, v, kv) } catch (t: Throwable) { Log.w(NjApp.TAG, "imebar", t) }   // v12.3 #136
        applyRefreshRate()
        NjApp.warmUp(this) {
            // real ephemeris/calendar data arrived → rebuild screens, refresh notification & widgets
            app?.rebuild(); view?.invalidate()
            Thread { try { Notifier.refreshAll(applicationContext) } catch (t: Throwable) { Log.e(NjApp.TAG, "refresh", t) } }.start()
        }
        // review 1-H1 (ui.startPage): a cold start without a deep link opens the chosen start page
        val deep = intent?.hasExtra("open") == true || intent?.hasExtra("fullText") == true
        handleOpen(intent)
        if (savedInstanceState == null && !deep) kv.str("ui.startPage", "").takeIf { it.isNotEmpty() }?.let { p -> try { if (app?.hasFeature(p) == true) app?.openFeature(p); Unit } catch (t: Throwable) { Log.w(NjApp.TAG, "start page", t) } }
        applyNightFilter()
        if (ir.nojum.calendar.gfx.ui.Simple.on) initTts()
        if (!kv.sp.getBoolean("first.perms.asked", false)) {
            kv.put("first.perms.asked", true)
            // review 1-M7: the default coordinates (Tehran) always go with the Tehran zone; a phone set to another zone is asked for its place
            if (!kv.sp.contains("place.tz") && !kv.sp.contains("place.name")) { kv.sp.edit().putString("place.tz", "Asia/Tehran").putString("place.cc", "IR").apply()
                if (java.util.TimeZone.getDefault().id != "Asia/Tehran") { kv.put("mig.1311.place", true); askConfirmPlace() } }
            offerMigration()
            offerSimple()
            askFirstRunPermissions()
        } else resetAutoPlace()
    }

    /** review 1-H3 (v13.1.1): a place an older version set automatically is NEVER reset silently any more (v13.1 moved those users
     *  to Tehran — adhans ~30 min off in Mashhad, Tehran dates abroad). The place, its zone and coordinates are kept, a backup copy
     *  is written to place.prev.*, the place is marked unconfirmed and the user is asked once: «تأیید» keeps it (manual), «انتخاب
     *  مکان» opens the place page. A user already moved to Tehran by 13.1.0 gets the same question with «بازگرداندن مکان قبلی». */
    private fun resetAutoPlace() {
        if (kv.sp.getBoolean("mig.1311.place", false)) return
        kv.put("mig.1311.place", true)
        if (kv.sp.getBoolean("place.manual", false)) return
        val sp = kv.sp
        val hasPrev = sp.contains("place.prev.name")
        // never had a non-default place → nothing to ask; but an upgrade that 13.1.0 may have reset to Tehran (mig.1310.place set,
        // no place stored, not manual) is asked once so the user can pick the real place again
        if (!sp.contains("place.name") && !hasPrev && !sp.getBoolean("mig.1310.place", false)) return
        if (!hasPrev) sp.edit().putString("place.prev.name", settings.placeName).putFloat("place.prev.lat", settings.lat).putFloat("place.prev.lon", settings.lon)
            .putString("place.prev.tz", kv.str("place.tz", "")).putString("place.prev.cc", kv.str("place.cc", "")).putString("place.prev.id", kv.str("place.id", "0")).apply()
        kv.put("place.unconfirmed", true)
        askConfirmPlace()
    }
    private fun askConfirmPlace() { try {
        val name = settings.placeName
        val tv = android.widget.TextView(this).apply { textSize = 16f; setPadding(48, 24, 48, 8); setLineSpacing(0f, 1.25f); textDirection = View.TEXT_DIRECTION_RTL
            text = "مکان فعلی برنامه «$name» است. اوقات شرعی، اذان، تاریخ و منطقه‌ی زمانی بر اساس همین مکان حساب می‌شوند.\nاگر درست است تأیید کنید؛ وگرنه مکان خود را انتخاب کنید."
            try { typeface = FontManager.face(0) } catch (_: Throwable) {} }
        val b = android.app.AlertDialog.Builder(this).setTitle("تأیید مکان").setView(tv).setCancelable(false)
            .setPositiveButton("تأیید «$name»") { _, _ -> kv.put("place.manual", true); kv.put("place.unconfirmed", false) }
            .setNegativeButton("انتخاب مکان") { _, _ -> kv.put("place.unconfirmed", false); app?.let { ir.nojum.calendar.gfx.ui.openOr(it, "places", "مکان") } }
        val prev = kv.sp.getString("place.prev.name", null)
        if (prev != null && prev != name) b.setNeutralButton("بازگرداندن «$prev»") { _, _ -> restorePrevPlace() }
        b.show()
    } catch (t: Throwable) { Log.w(NjApp.TAG, "confirm place", t) } }
    private fun restorePrevPlace() {
        val sp = kv.sp
        sp.edit().putString("place.name", sp.getString("place.prev.name", "تهران")).putFloat("place.lat", sp.getFloat("place.prev.lat", 35.6892f))
            .putFloat("place.lon", sp.getFloat("place.prev.lon", 51.389f)).putString("place.tz", sp.getString("place.prev.tz", "Asia/Tehran"))
            .putString("place.cc", sp.getString("place.prev.cc", "IR")).putString("place.id", sp.getString("place.prev.id", "0"))
            .putBoolean("place.manual", true).putBoolean("place.unconfirmed", false).apply()
        app?.rebuild(); refreshNotification()
        val c = applicationContext; Thread { try { ArtWidget.updateAll(c); DateWidget.updateAll(c) } catch (_: Throwable) {} }.start()
    }
    /** true only after the user explicitly asked for their position (the permission result then applies it). */
    private var locWanted = false

    private fun setupWindow() {
        val w = window
        w.statusBarColor = Color.TRANSPARENT
        w.navigationBarColor = Color.TRANSPARENT
        w.decorView.setBackgroundColor(Color.BLACK)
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
    /** review N14 (v12.4): the package name and the signing key changed, so this build cannot update an older install and its data
     *  is not carried over. On a fresh install, offer the existing backup import once (to-dos, personal dates, settings) and remind
     *  the user to remove the old app so the date notification and adhans are not doubled. */
    private fun offerMigration() { try {
        if (kv.sp.getBoolean("migrate.offered", false)) return
        kv.sp.edit().putBoolean("migrate.offered", true).apply()
        val tv = android.widget.TextView(this).apply { textSize = 15f; setPadding(48, 24, 48, 8); setLineSpacing(0f, 1.25f); textDirection = View.TEXT_DIRECTION_RTL
            text = "اگر نسخه‌ی قبلی تقویم نجومی روی این گوشی نصب است، این نسخه جدا نصب شده و داده‌های آن را ندارد.\n\n" +
                "۱. در نسخه‌ی قبلی: تنظیمات › پشتیبان › «ذخیره‌ی فایل پشتیبان».\n۲. این‌جا «بازیابی از فایل» را بزنید.\n۳. سپس نسخه‌ی قبلی را حذف کنید تا اعلان تاریخ و اذان دو بار نیاید."
            try { typeface = FontManager.face(0) } catch (_: Throwable) {} }
        android.app.AlertDialog.Builder(this).setTitle("انتقال از نسخه‌ی قبلی").setView(tv)
            .setPositiveButton("بازیابی از فایل") { _, _ -> action("backupImport", "") }.setNegativeButton("نصب تازه است", null).show()
    } catch (t: Throwable) { Log.w(NjApp.TAG, "migration hint", t) } }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); setIntent(i); handleOpen(i) }

    override fun onResume() {
        super.onResume()
        try { if (DynamicColor.install(this) && Theme.useDynamic) { app?.restyle(); Thread { Notifier.refreshAll(applicationContext) }.start() } } catch (_: Throwable) {}
        // the day may have changed while we were in the background
        val key = (System.currentTimeMillis() / 3_600_000).toString()
        val dayNow = try { ir.nojum.calendar.gfx.ui.DayCache.todayJdn(settings, System.currentTimeMillis()) } catch (_: Throwable) { 0 }
        if ((lastDayKey.isNotEmpty() && lastDayKey != key) || (ir.nojum.calendar.gfx.ui.CleanHome.builtJdn != 0 && dayNow != ir.nojum.calendar.gfx.ui.CleanHome.builtJdn)) app?.rebuild()
        lastDayKey = key
        lastFeat = null; ticker.removeCallbacksAndMessages(null); ticker.post(tick); applyFullscreen()
        backdrop?.onResume(); try { Perf.onResume(this) } catch (_: Throwable) {}
        SettingsSync.ctx = applicationContext
        SettingsSync.onUi = { app?.liveApply() }
        app?.onPageChange = { ticker.removeCallbacks(tick); ticker.post(tick) }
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
            try { Theme.load(settings); AndroidG2.clearCaches(); app?.restyle() } catch (t: Throwable) { Log.w(NjApp.TAG, "theme switch", t) }
            Thread { try { Notifier.refreshAll(applicationContext, "settings") } catch (_: Throwable) {} }.start()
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

    private fun lastLocation(): Location? {
        val ok = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                 checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!ok) return null
        return try { val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
            lm.getProviders(true).mapNotNull { p -> try { @Suppress("MissingPermission") lm.getLastKnownLocation(p) } catch (_: SecurityException) { null } }.maxByOrNull { it.time } } catch (_: Throwable) { null }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        imeBar?.let { if (it.visible) { it.hide(); return } }
        val handled = try { app?.back() ?: false } catch (t: Throwable) { false }
        view?.invalidate()
        if (!handled) @Suppress("DEPRECATION") super.onBackPressed()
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
    override fun rescheduleAlerts() { refreshNotification() }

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
                Thread { try { Notifier.refreshAll(applicationContext) } catch (_: Throwable) {} }.start()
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
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIF)
    }

    override fun requestExactAlarm() {
        if (Build.VERSION.SDK_INT >= 31 && !exactAlarmAllowed()) {
            try { startActivity(Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName"))) }
            catch (t: Throwable) { app?.toast("از تنظیمات گوشی اجازه‌ی هشدار دقیق را بدهید") }
        } else app?.toast("هشدارهای دقیق مجاز است")
    }

    override fun exactAlarmAllowed(): Boolean = try { Notifier.canExact(this) } catch (_: Throwable) { false }

    override fun refreshNotification() { Thread { try { Notifier.refreshAll(applicationContext, "settings") } catch (t: Throwable) { Log.e(NjApp.TAG, "notif", t) } }.start() }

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
        name == "battery" -> { @Suppress("BatteryLife") startActivity(Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).setData(android.net.Uri.parse("package:" + packageName))); true }
        name == "iconMode" -> { Thread { IconSwitcher.apply(applicationContext) }.start(); true }
        name == "widgets" -> { Thread { Notifier.refreshAll(applicationContext) }.start(); true }
        name == "url" -> { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(arg))); true }
        name == "shareImage" -> Export12Android.shareImage(this)
        name == "sharePdf" -> { if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) Export12Android.sharePdf(this) else { runOnUiThread { try { Export12Android.sharePdf(this) } catch (t: Throwable) { Log.w(NjApp.TAG, "pdf", t) } }; true } }
        name == "pickPhoto" -> Export12Android.pickPhoto(this)
        name == "calInsert" -> { Thread { try { Export12Android.calInsert(this) } catch (t: Throwable) { Log.w(NjApp.TAG, "cal", t); Export12.calResult = "افزودن به تقویم انجام نشد." }; runOnUiThread { app?.rebuild() } }.start(); true }
        name == "share" -> { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, arg), "اشتراک / ذخیره")); true }
        name == "adhanPreview" -> { startActivity(Intent(this, AdhanActivity::class.java).putExtra("title", "وقت اذان ظهر").putExtra("text", "پیش‌نمایش نمایش تمام‌صفحه").putExtra("prayer", arg.toIntOrNull() ?: 1)); true }
        name == "testAlarm" -> { val secs = arg.toIntOrNull() ?: 60; Thread { try { Alerts.scheduleTest(applicationContext, secs) } catch (t: Throwable) { Log.w(NjApp.TAG, "test alarm", t) } }.start(); true }
        name == "diag" -> { Diag.fill(this); true }
        // v13.1.1 «حالت ساده»: read aloud (Persian TextToSpeech, only when the phone has a Persian voice)
        name == "ttsInit" -> { initTts(); true }
        name == "speak" -> { val t = tts; if (t != null && ir.nojum.calendar.gfx.ui.Simple.ttsOk) t.speak(arg, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "nj") else initTts(); true }
        // review 1-H1: the actions of Settings › تنظیمات نجوم علمی (were missing → «else -> false»)
        name == "astroAlerts" || name == "settingsChanged" -> { val c = applicationContext; Thread { try { Alerts.scheduleAll(c); Notifier.refreshAll(c) } catch (t: Throwable) { Log.w(NjApp.TAG, "replan", t) } }.start(); app?.restyle(); true }
        name == "nightFilter" -> { applyNightFilter(); app?.restyle(); view?.invalidate(); true }
        name == "fullScreenPerm" -> { if (Build.VERSION.SDK_INT >= 34) startActivity(Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).setData(android.net.Uri.parse("package:" + packageName))); true }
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
    /** v13.1.1: the first launch offers «حالت ساده» once, in large plain words. */
    private fun offerSimple() { try {
        val tv = android.widget.TextView(this).apply { text = "نوشته‌ها خیلی درشت و صفحه‌ها ساده باشند؟\n\nفقط تاریخ امروز، مناسبت و اوقات اذان نشان داده می‌شود. بعداً در «تنظیمات» می‌توانید عوضش کنید."
            textSize = 22f; setPadding(48, 40, 48, 8); textDirection = View.TEXT_DIRECTION_RTL; try { typeface = FontManager.face(0) } catch (_: Throwable) {} }
        android.app.AlertDialog.Builder(this).setTitle("حالت ساده").setView(tv)
            .setPositiveButton("بله، حالت ساده") { _, _ -> app?.let { ir.nojum.calendar.gfx.ui.Simple.setOn(it, true) } }
            .setNegativeButton("نه، حالت کامل", null).show().also { d -> for (b in listOf(android.content.DialogInterface.BUTTON_POSITIVE, android.content.DialogInterface.BUTTON_NEGATIVE)) d.getButton(b)?.let { it.textSize = 20f; it.minHeight = (56 * resources.displayMetrics.density).toInt() } }
    } catch (t: Throwable) { Log.w(NjApp.TAG, "simple offer", t) } }
    override fun onDestroy() { try { tts?.shutdown() } catch (_: Throwable) {}; tts = null; super.onDestroy() }
    private fun askFirstRunPermissions() {
        val want = ArrayList<String>()
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) want += Manifest.permission.POST_NOTIFICATIONS
        // v13.1: NO location request at start — Tehran (or the user's manual pick) until a feature that needs the position is opened
        if (want.isNotEmpty()) requestPermissions(want.toTypedArray(), REQ_PERMS)
    }

    private fun hasLocation() = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED || checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    /** Asked only when a feature needs the position (place picker «مکان من», automatic place). */
    private fun askLocation() { try { requestPermissions(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION), REQ_PERMS) } catch (_: Throwable) {} }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (permissions.any { it == Manifest.permission.POST_NOTIFICATIONS }) refreshNotification()
        if (locWanted && permissions.any { it == Manifest.permission.ACCESS_COARSE_LOCATION || it == Manifest.permission.ACCESS_FINE_LOCATION }) updateLocationIfAuto()
    }

    /** Only on the user's explicit request («مکان من»): the nearest city to a FRESH fix (≤ 30 min old) becomes the chosen place. */
    private fun updateLocationIfAuto() {
        if (!locWanted) return
        locWanted = false
        val ok = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                 checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!ok) return
        val loc: Location? = try {
            val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
            lm.getProviders(true).mapNotNull { p -> try { @Suppress("MissingPermission") lm.getLastKnownLocation(p) } catch (_: SecurityException) { null } }.maxByOrNull { it.time }
        } catch (t: Throwable) { null }
        if (loc == null || System.currentTimeMillis() - loc.time > 30 * 60_000L) { toast("موقعیت تازه‌ای در دسترس نیست؛ مکان را از فهرست انتخاب کنید"); return }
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
            }
        }.start()
    }

}
