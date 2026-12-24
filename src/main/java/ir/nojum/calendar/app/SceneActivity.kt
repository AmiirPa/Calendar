package ir.nojum.calendar.app

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.graphics.Color
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import ir.nojum.calendar.gfx.gl.*
import ir.nojum.calendar.gfx.ui.*

/**
 * Full-screen 3D view ("solar", "moon", "earth", "sky") with the glass HUD on top.
 * If OpenGL ES 3 is unavailable, a shader fails to compile/link, or the GL thread throws, it switches to [Scene2D]
 * (Canvas + SphereRaster) so the screen never crashes.
 */
class SceneActivity : Activity(), SensorEventListener {
    companion object { const val EXTRA_SCENE = "scene" }
    private var gl: SceneView? = null
    private var hud: UiHostView? = null
    private lateinit var root: FrameLayout
    private lateinit var settings: Settings
    private var sensors: SensorManager? = null
    private var rotSensor: Sensor? = null
    private var sensorOn = false
    private var sceneId = "solar"
    private var fellBack = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NjApp.wire(this)
        settings = Settings(AndroidKV(this)); Theme.load(settings)
        try { FontManager.load(this, settings) } catch (_: Throwable) {}
        window.statusBarColor = Color.TRANSPARENT; window.navigationBarColor = Color.TRANSPARENT
        window.decorView.setBackgroundColor(Color.BLACK)
        if (Build.VERSION.SDK_INT >= 30) window.setDecorFitsSystemWindows(false)
        else @Suppress("DEPRECATION") { window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION }
        if (Build.VERSION.SDK_INT >= 28) window.attributes = window.attributes.apply { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
        // v13.1.1 battery: the screen is kept on only in sensor (AR) mode — see setSensor
        sceneId = intent?.getStringExtra(EXTRA_SCENE) ?: "solar"
        root = FrameLayout(this); root.setBackgroundColor(Color.BLACK)
        setContentView(root)
        sensors = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        rotSensor = sensors?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

        val glOk = try { (getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).deviceConfigurationInfo.reqGlEsVersion >= 0x30000 } catch (_: Throwable) { false }
        if (!glOk || GlStatus.failed) { fallback(if (!glOk) "OpenGL ES 3 در دسترس نیست" else GlStatus.reason); return }
        try { start3D() } catch (t: Throwable) { Log.e(NjApp.TAG, "3D", t); fallback(t.toString()) }
    }

    private fun start3D() {
        val v = SceneView(this, sceneId)
        v.engine.quality = settings.quality3d.coerceIn(0, 3)
        v.engine.screenMax = maxOf(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)   // review 5-H2
        v.reduceMotion = ir.nojum.calendar.gfx.ui.Ui.reduceMotion
        val sc = v.scene
        when (sc) {
            // v13.1.5: the sky dome needs the user's city — without one the 2D view shows «شهر را انتخاب کنید»
            is SkyScene -> { if (!settings.hasPlace) throw IllegalStateException("no city chosen"); sc.lat = settings.lat.toDouble(); sc.lon = settings.lon.toDouble() }
            is EarthScene -> { sc.userLat = settings.lat.toDouble(); sc.userLon = settings.lon.toDouble(); sc.userName = settings.placeName }
            else -> {}
        }
        v.onFailure = { reason -> runOnUiThread { fallback(reason) } }
        gl = v
        val model = object : HudModel {
            override val title get() = sc.title
            override val info get() = sc.info
            override val labels get() = sc.labels
            override var playing: Boolean get() = sc.playing; set(x) { sc.playing = x }
            override var rate: Double get() = sc.rate; set(x) { sc.rate = x }
            override var simMs: Long get() = sc.simMs; set(x) { sc.simMs = x }
            override val timeControls get() = sc.timeControls
            override val sensorAvailable get() = sc is SkyScene && rotSensor != null
            override var sensorMode: Boolean get() = sensorOn; set(x) { setSensor(x) }
            override fun close() { finish() }
        }
        val h = UiHostView(this, SceneHud(model) { resources.displayMetrics.density }, transparent = true)
        // v13.1.1 battery: the HUD (labels follow the planets) redraws once per GL frame — no display-rate loop of its own
        v.onFrame = { h.postInvalidate() }
        hud = h
        root.addView(v, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        root.addView(h, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    /** Replaces the GL view with the Canvas renderer. Safe to call more than once. */
    private fun fallback(reason: String) {
        if (fellBack) return
        fellBack = true
        Log.w(NjApp.TAG, "3D fallback: $reason")
        setSensor(false)
        gl?.let { g -> try { g.onPause() } catch (_: Throwable) {}; root.removeView(g) }
        gl = null
        hud?.let { root.removeView(it) }; hud = null
        val s2 = Scene2D(sceneId, settings) { finish() }
        val v = UiHostView(this, s2)
        v.alwaysAnimate = true
        root.addView(v, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        hud = v
    }

    private fun setSensor(on: Boolean) {
        val sc = gl?.scene as? SkyScene
        if (on && rotSensor != null && sc != null) {
            sensors?.registerListener(this, rotSensor, SensorManager.SENSOR_DELAY_GAME); sensorOn = true
            gl?.keepAlive = true; gl?.poke(); window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            sensors?.unregisterListener(this); sensorOn = false; sc?.deviceRot = null; qf = null
            gl?.keepAlive = false; window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    private val rm = FloatArray(9)
    override fun onSensorChanged(e: SensorEvent) {
        if (e.sensor.type != Sensor.TYPE_ROTATION_VECTOR) return
        try {
            // v12.0.11 (bug 11): adaptive low-pass on the rotation quaternion — tiny hand tremor (< ~0.6°) is filtered hard (labels stop
            // jumping), real turns pass quickly (no lag). Hemisphere-aligned so q and −q never cancel.
            val v = e.values; var x = v[0]; var y = v[1]; var z = v[2]
            var w = if (v.size >= 4) v[3] else Math.sqrt(maxOf(0.0, 1.0 - x * x - y * y - z * z).toDouble()).toFloat()
            val f = qf
            if (f == null) qf = floatArrayOf(x, y, z, w) else {
                if (f[0] * x + f[1] * y + f[2] * z + f[3] * w < 0f) { x = -x; y = -y; z = -z; w = -w }
                val dot = (f[0] * x + f[1] * y + f[2] * z + f[3] * w).coerceIn(-1f, 1f)
                val ang = Math.toDegrees(2.0 * Math.acos(dot.toDouble())).toFloat()
                val a = when { ang < .6f -> .06f; ang < 3f -> .06f + (ang - .6f) / 2.4f * .3f; else -> .6f }
                f[0] += (x - f[0]) * a; f[1] += (y - f[1]) * a; f[2] += (z - f[2]) * a; f[3] += (w - f[3]) * a
                val n = Math.sqrt((f[0] * f[0] + f[1] * f[1] + f[2] * f[2] + f[3] * f[3]).toDouble()).toFloat().coerceAtLeast(1e-6f); for (i in 0..3) f[i] /= n
            }
            val q = qf!!
            SensorManager.getRotationMatrixFromVector(rm, floatArrayOf(q[0], q[1], q[2], q[3])); (gl?.scene as? SkyScene)?.deviceRot = rm.copyOf()
        } catch (_: Throwable) {}
    }
    private var qf: FloatArray? = null
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean { gl?.poke(); return super.dispatchTouchEvent(ev) }
    override fun onResume() { super.onResume(); try { gl?.onResume() } catch (_: Throwable) {}; if (sensorOn) setSensor(true) }
    override fun onPause() { super.onPause(); try { gl?.onPause() } catch (_: Throwable) {}; sensors?.unregisterListener(this) }

}
