package ir.nojum.calendar.gfx.gl

import android.content.Context
import android.opengl.GLSurfaceView
import android.os.Build
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.Surface
import android.view.SurfaceHolder
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/** GLSurfaceView (OpenGL ES 3.0) running one [Scene] with orbit gestures.
 *  v13.1.1 battery: RENDERMODE_WHEN_DIRTY driven by a ≤ 30 fps pacer that runs only while the view is visible and the user interacted
 *  in the last [IDLE_MS] (sensor mode counts as interaction); idle / paused / off-screen = no GL frames at all. Reduce-motion: frames only
 *  while touching. review 5-H1: an EGL context loss drops every cached GL name (textures, post chain, meshes) before re-initialising. */
class SceneView(ctx: Context, sceneId: String) : GLSurfaceView(ctx) {
    val engine = Engine(ctx.assets)
    val scene: Scene = Scene.create(sceneId, engine)
    var onFrame: (() -> Unit)? = null
    private var last = 0L

    /** Called (on the GL thread) once when shaders fail or rendering throws; the host swaps in the 2D fallback. */
    var onFailure: ((String) -> Unit)? = null
    @Volatile private var dead = false
    /** review M4: a transient failure blocks 3D only for a back-off window (see [GlStatus]); shader failures were already recorded. */
    private fun die(m: String, shader: Boolean = false) { if (dead) return; dead = true; if (!shader) GlStatus.transient(m); onFailure?.invoke(GlStatus.reason.ifEmpty { m }) }
    /** Consecutive throwing frames; one bad frame (e.g. a context lost mid-frame) is skipped, only a persistent error falls back. */
    private var frameErrors = 0; private var goodFrames = 0

    private val renderer = object : Renderer {
        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            // review 5-H1: onSurfaceCreated on a NEW context — the old names are dead; forget them (no glDelete*) and rebuild
            if (contexts++ > 0) try { engine.onContextLost(); scene.onContextLost() } catch (_: Throwable) {}
            try { GlStatus.onContext(android.opengl.GLES30.glGetString(android.opengl.GLES30.GL_RENDERER) ?: "") } catch (_: Throwable) {}
            val sf = GlStatus.shaderFailures
            try { engine.init(); scene.setup(); last = System.nanoTime(); frameErrors = 0; if (GlStatus.shaderFailures != sf) die("shader", shader = true) } catch (t: Throwable) { die("init: $t") }
        }
        override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) { try { engine.resize(w, h) } catch (t: Throwable) {
            try { engine.resize(w, h) } catch (t2: Throwable) { die("resize: $t2") } } }   // one retry before falling back
        override fun onDrawFrame(gl: GL10?) {
            if (dead) { android.opengl.GLES30.glClearColor(0f, 0f, 0f, 1f); android.opengl.GLES30.glClear(android.opengl.GLES30.GL_COLOR_BUFFER_BIT); return }
            try {
                val now = System.nanoTime(); val dt = ((now - last) / 1e9f).coerceIn(0f, 0.1f); last = now
                engine.tex.frameStart(); engine.time += dt; scene.step(dt); scene.render(dt); framesDrawn++; onFrame?.invoke()
                frameErrors = 0; if (++goodFrames == 300) GlStatus.healthy()
            } catch (t: Throwable) { goodFrames = 0; if (++frameErrors >= 3) die("frame: $t") else post { poke() } }
        }
    }

    private var contexts = 0
    companion object { const val IDLE_MS = 30_000L; const val FRAME_MS = 33L }
    @Volatile var lastPoke = System.currentTimeMillis()
    @Volatile var keepAlive = false            // e.g. sensor (AR) mode
    @Volatile var reduceMotion = false
    @Volatile var framesDrawn = 0L
    private var resumedNow = false; private var pacing = false
    private val pacer = object : Runnable { override fun run() {
        val now = System.currentTimeMillis()
        val active = resumedNow && isShown && (keepAlive || engine.tex.busy || (!reduceMotion && now - lastPoke < IDLE_MS) || (reduceMotion && now - lastPoke < 600L))
        if (!active) { pacing = false; return }
        requestRender(); postDelayed(this, FRAME_MS)
    } }
    /** Any interaction: (re)starts the ≤ 30 fps pacer. */
    fun poke() { lastPoke = System.currentTimeMillis(); if (!pacing && resumedNow) { pacing = true; post(pacer) } else requestRender() }
    override fun onResume() { super.onResume(); resumedNow = true; poke() }
    override fun onPause() { resumedNow = false; removeCallbacks(pacer); pacing = false; super.onPause() }
    override fun onWindowVisibilityChanged(v: Int) { super.onWindowVisibilityChanged(v); if (v == VISIBLE) poke() else { removeCallbacks(pacer); pacing = false } }

    init {
        // v13.1.2: a texture finished decoding off the GL thread → draw a frame to upload and show it
        engine.tex.onReady = { post { poke() } }
        setEGLContextClientVersion(3)
        setEGLConfigChooser(8, 8, 8, 8, 24, 0)
        preserveEGLContextOnPause = true
        setRenderer(renderer)
        renderMode = RENDERMODE_WHEN_DIRTY
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        super.surfaceCreated(holder)
        if (Build.VERSION.SDK_INT >= 30) try { holder.surface.setFrameRate(30f, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT) } catch (_: Exception) {}
    }

    private val scale = ScaleGestureDetector(ctx, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean { val f = d.scaleFactor; queueEvent { scene.onPinch(f) }; return true }
    })
    private val gest = GestureDetector(ctx, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true
        override fun onScroll(e1: MotionEvent?, e2: MotionEvent, dx: Float, dy: Float): Boolean {
            if (e2.pointerCount > 1 || scale.isInProgress) return true
            val sx = -dx; val sy = -dy; queueEvent { scene.onDrag(sx, sy) }; return true
        }
        override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean { if (!scale.isInProgress) queueEvent { scene.onFling(vx, vy) }; return true }
        override fun onSingleTapConfirmed(e: MotionEvent): Boolean { val x = e.x; val y = e.y; queueEvent { scene.onTap(x, y) }; return true }
        override fun onDoubleTap(e: MotionEvent): Boolean { queueEvent { scene.onDoubleTap() }; return true }
    })

    override fun onTouchEvent(event: MotionEvent): Boolean { poke(); scale.onTouchEvent(event); gest.onTouchEvent(event); return true }
}
