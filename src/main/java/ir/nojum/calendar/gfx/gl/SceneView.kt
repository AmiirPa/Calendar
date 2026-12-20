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

/** GLSurfaceView (OpenGL ES 3.0) running one [Scene] continuously at the display rate (120 Hz on the test phone), with orbit gestures. */
class SceneView(ctx: Context, sceneId: String) : GLSurfaceView(ctx) {
    val engine = Engine(ctx.assets)
    val scene: Scene = Scene.create(sceneId, engine)
    var onFrame: (() -> Unit)? = null
    private var last = 0L

    /** Called (on the GL thread) once when shaders fail or rendering throws; the host swaps in the 2D fallback. */
    var onFailure: ((String) -> Unit)? = null
    @Volatile private var dead = false
    private fun die(m: String) { if (dead) return; dead = true; GlStatus.fail(m); onFailure?.invoke(GlStatus.reason.ifEmpty { m }) }

    private val renderer = object : Renderer {
        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            try { engine.init(); scene.setup(); last = System.nanoTime(); if (GlStatus.failed) die("shader") } catch (t: Throwable) { die("init: $t") }
        }
        override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) { try { engine.resize(w, h) } catch (t: Throwable) { die("resize: $t") } }
        override fun onDrawFrame(gl: GL10?) {
            if (dead) { android.opengl.GLES30.glClearColor(0f, 0f, 0f, 1f); android.opengl.GLES30.glClear(android.opengl.GLES30.GL_COLOR_BUFFER_BIT); return }
            try {
                val now = System.nanoTime(); val dt = ((now - last) / 1e9f).coerceIn(0f, 0.1f); last = now
                engine.time += dt; scene.step(dt); scene.render(dt); onFrame?.invoke()
            } catch (t: Throwable) { die("frame: $t") }
        }
    }

    init {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(8, 8, 8, 8, 24, 0)
        preserveEGLContextOnPause = true
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        super.surfaceCreated(holder)
        if (Build.VERSION.SDK_INT >= 30) try { holder.surface.setFrameRate(120f, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT) } catch (_: Exception) {}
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

    override fun onTouchEvent(event: MotionEvent): Boolean { scale.onTouchEvent(event); gest.onTouchEvent(event); return true }
}
