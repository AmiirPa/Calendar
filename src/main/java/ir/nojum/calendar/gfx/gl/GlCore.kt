package ir.nojum.calendar.gfx.gl

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.opengl.GLES30.*
import android.opengl.GLUtils
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer
import java.nio.ShortBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val TAG = "NojumGL"

fun floatBuf(a: FloatArray): FloatBuffer = ByteBuffer.allocateDirect(a.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(a); position(0) }
fun intBuf(a: IntArray): IntBuffer = ByteBuffer.allocateDirect(a.size * 4).order(ByteOrder.nativeOrder()).asIntBuffer().apply { put(a); position(0) }

/** Set when a shader fails to compile/link — a device capability, so it stays set for the process and SceneActivity opens the 2D
 *  renderer directly. review 5-M3: a runtime failure (OOM, a one-off exception, an incomplete framebuffer) only drops THAT view to 2D
 *  ([SceneView.onFailure]); the next scene tries 3D again. */
object GlStatus {
    @Volatile var failed = false; @Volatile var reason = ""
    fun fail(m: String) { if (!failed) reason = m; failed = true }
}

/** Linked GLSL program with a uniform-location cache. */
class Program(vs: String, fs: String, val name: String) {
    val id: Int
    private val locs = HashMap<String, Int>()
    init {
        val v = compile(GL_VERTEX_SHADER, vs); val f = compile(GL_FRAGMENT_SHADER, fs)
        id = glCreateProgram(); glAttachShader(id, v); glAttachShader(id, f); glLinkProgram(id)
        val st = IntArray(1); glGetProgramiv(id, GL_LINK_STATUS, st, 0)
        if (st[0] == 0) { val m = "link $name: " + glGetProgramInfoLog(id); Log.e(TAG, m); GlStatus.fail(m) }
        glDeleteShader(v); glDeleteShader(f)
    }
    private fun compile(type: Int, src: String): Int {
        val s = glCreateShader(type); glShaderSource(s, src); glCompileShader(s)
        val st = IntArray(1); glGetShaderiv(s, GL_COMPILE_STATUS, st, 0)
        if (st[0] == 0) { val m = "compile $name: " + glGetShaderInfoLog(s); Log.e(TAG, m); GlStatus.fail(m) }
        return s
    }
    fun use() = glUseProgram(id)
    fun loc(n: String) = locs.getOrPut(n) { glGetUniformLocation(id, n) }
    fun m4(n: String, m: FloatArray) = glUniformMatrix4fv(loc(n), 1, false, m, 0)
    fun m3(n: String, m: FloatArray) = glUniformMatrix3fv(loc(n), 1, false, m, 0)
    fun f(n: String, v: Float) = glUniform1f(loc(n), v)
    fun i(n: String, v: Int) = glUniform1i(loc(n), v)
    fun v2(n: String, a: Float, b: Float) = glUniform2f(loc(n), a, b)
    fun v3(n: String, a: Float, b: Float, c: Float) = glUniform3f(loc(n), a, b, c)
    fun v3(n: String, v: FloatArray) = glUniform3f(loc(n), v[0], v[1], v[2])
    fun v4(n: String, a: Float, b: Float, c: Float, d: Float) = glUniform4f(loc(n), a, b, c, d)
    fun tex(n: String, unit: Int, tex: Int) { glActiveTexture(GL_TEXTURE0 + unit); glBindTexture(GL_TEXTURE_2D, tex); glUniform1i(loc(n), unit) }
}

/** Indexed mesh in a VAO. Vertex layout: location0 = pos (3 or 2 floats), location1 = optional attr (2 or 4 floats). */
class Mesh(verts: FloatArray, val posSize: Int, val attrSize: Int, idx: IntArray?, val mode: Int = GL_TRIANGLES) {
    val vao: Int; private val vbo: Int; private val ibo: Int; val count: Int
    init {
        val a = IntArray(1); glGenVertexArrays(1, a, 0); vao = a[0]; glBindVertexArray(vao)
        glGenBuffers(1, a, 0); vbo = a[0]; glBindBuffer(GL_ARRAY_BUFFER, vbo); glBufferData(GL_ARRAY_BUFFER, verts.size * 4, floatBuf(verts), GL_STATIC_DRAW)
        val stride = (posSize + attrSize) * 4
        glEnableVertexAttribArray(0); glVertexAttribPointer(0, posSize, GL_FLOAT, false, stride, 0)
        if (attrSize > 0) { glEnableVertexAttribArray(1); glVertexAttribPointer(1, attrSize, GL_FLOAT, false, stride, posSize * 4) }
        if (idx != null) { glGenBuffers(1, a, 0); ibo = a[0]; glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, ibo); glBufferData(GL_ELEMENT_ARRAY_BUFFER, idx.size * 4, intBuf(idx), GL_STATIC_DRAW); count = idx.size }
        else { ibo = 0; count = verts.size / (posSize + attrSize) }
        glBindVertexArray(0)
    }
    fun draw() { glBindVertexArray(vao); if (ibo != 0) glDrawElements(mode, count, GL_UNSIGNED_INT, 0) else glDrawArrays(mode, 0, count); glBindVertexArray(0) }
    fun release() { glDeleteVertexArrays(1, intArrayOf(vao), 0); glDeleteBuffers(if (ibo != 0) 2 else 1, intArrayOf(vbo, ibo), 0) }

    companion object {
        /** Unit UV sphere, see Shaders mapping convention. */
        fun sphere(stacks: Int = 96, slices: Int = 192): Mesh {
            val v = FloatArray((stacks + 1) * (slices + 1) * 5); var k = 0
            for (i in 0..stacks) { val phi = PI / 2 - PI * i / stacks
                for (j in 0..slices) { val lam = -PI + 2 * PI * j / slices
                    v[k++] = (cos(phi) * sin(lam)).toFloat(); v[k++] = sin(phi).toFloat(); v[k++] = (cos(phi) * cos(lam)).toFloat()
                    v[k++] = j.toFloat() / slices; v[k++] = i.toFloat() / stacks } }
            val idx = IntArray(stacks * slices * 6); k = 0
            for (i in 0 until stacks) for (j in 0 until slices) {
                val a = i * (slices + 1) + j; val b = a + slices + 1
                idx[k++] = a; idx[k++] = b; idx[k++] = a + 1; idx[k++] = a + 1; idx[k++] = b; idx[k++] = b + 1
            }
            return Mesh(v, 3, 2, idx)
        }
        /** Flat annulus in the XZ plane (radii in planet radii); uv.x = radial 0..1. */
        fun ring(inner: Float, outer: Float, seg: Int = 256): Mesh {
            val v = FloatArray((seg + 1) * 2 * 5); var k = 0
            for (i in 0..seg) { val a = 2 * PI * i / seg; val c = cos(a).toFloat(); val s = sin(a).toFloat()
                v[k++] = c * inner; v[k++] = 0f; v[k++] = s * inner; v[k++] = 0f; v[k++] = 0.5f
                v[k++] = c * outer; v[k++] = 0f; v[k++] = s * outer; v[k++] = 1f; v[k++] = 0.5f }
            val idx = IntArray(seg * 6); k = 0
            for (i in 0 until seg) { val a = i * 2; idx[k++] = a; idx[k++] = a + 1; idx[k++] = a + 2; idx[k++] = a + 2; idx[k++] = a + 1; idx[k++] = a + 3 }
            return Mesh(v, 3, 2, idx)
        }
        fun quad(): Mesh = Mesh(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f), 2, 0, intArrayOf(0, 1, 2, 2, 1, 3))
        /** Line list / point list with per-vertex RGBA: [x,y,z,r,g,b,a]*. */
        fun colored(data: FloatArray, mode: Int) = Mesh(data, 3, 4, null, mode)
    }
}

/** Texture loader with a cache keyed by asset path. Uploads with mipmaps + trilinear + anisotropic filtering.
 *  v13.1.2 (3D freeze): bitmaps are DECODED on a background thread (was: every texture of a scene — up to 11 maps of 2048–4096 px —
 *  was decoded synchronously inside the first onDrawFrame, freezing the GL thread for seconds, and GLSurfaceView.onPause() on the
 *  main thread waits for that frame → ANR risk). Until a map is ready [get] answers a 1×1 neutral texture; at most [uploadsPerFrame]
 *  finished bitmaps are uploaded per frame so no single frame takes the whole upload cost. [onReady] asks the view for a frame. */
class Textures(private val assets: AssetManager) {
    private val cache = HashMap<String, Int>()
    var maxSize = 4096
    @Volatile var onReady: (() -> Unit)? = null
    var uploadsPerFrame = 1
    private var uploadsThisFrame = 0
    private val pending = java.util.concurrent.ConcurrentHashMap<String, Bitmap>()
    private val loading = java.util.Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap<String, Boolean>())
    companion object {
        private val pool = java.util.concurrent.Executors.newFixedThreadPool(2) { r -> Thread(r, "nj-tex").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 1 } }
        /** Decoded texture bitmaps survive the activity (process cache, bounded), so reopening a scene does not decode again. */
        private val decoded = object : LinkedHashMap<String, Bitmap>(16, .75f, true) {
            override fun removeEldestEntry(e: MutableMap.MutableEntry<String, Bitmap>?): Boolean { var tot = 0L; for (b in values) tot += b.byteCount; return tot > (64L shl 20) } }
    }
    /** Call once at the start of each frame (GL thread). */
    fun frameStart() { uploadsThisFrame = 0 }
    /** true while any requested map is still decoding or waiting for upload. */
    val busy: Boolean get() = loading.isNotEmpty() || pending.isNotEmpty()
    /** review 5-H2 / 5-L12: [maxSize] never above the device's GL_MAX_TEXTURE_SIZE (ES 3.0 only guarantees 2048). Call on the GL thread. */
    fun clampToDevice() { val a = IntArray(1); glGetIntegerv(GL_MAX_TEXTURE_SIZE, a, 0); if (a[0] >= 1024) maxSize = minOf(maxSize, a[0]) }
    fun get(path: String, repeatS: Boolean = true): Int {
        cache[path]?.let { return it }
        val bmp = pending[path]
        if (bmp != null && uploadsThisFrame < uploadsPerFrame) { pending.remove(path); uploadsThisFrame++; val id = upload(bmp, repeatS); cache[path] = id; return id }
        if (bmp == null && loading.add(path)) { val cap = maxSize
            val hit = synchronized(decoded) { decoded["$path@$cap"] }
            if (hit != null && !hit.isRecycled) { pending[path] = hit; loading.remove(path); onReady?.invoke() }
            else pool.execute { try { decode(path, cap)?.let { b -> synchronized(decoded) { decoded["$path@$cap"] = b }; pending[path] = b } } catch (t: Throwable) { Log.w(TAG, "tex $path", t) }
                loading.remove(path); onReady?.invoke() } }
        return placeholder()
    }
    /** Blocking load (decode + upload now) — only for tiny maps needed in the very first frame. */
    fun getNow(path: String, repeatS: Boolean = true): Int = cache.getOrPut(path) { decode(path, maxSize)?.let { upload(it, repeatS) } ?: white() }
    /** review 5-H2 / 5-L12: the bundled _2k / _1k variants (until now used only by the 2D globe) are decoded directly when the cap
     *  is that small — decoding the 4096 px moon / earth maps just to subsample them cost most of the load time. */
    private fun variant(path: String, cap: Int): String {
        val suf = when { cap <= 1024 -> listOf("_1k", "_2k"); cap <= 2048 -> listOf("_2k"); else -> emptyList() }
        val dot = path.lastIndexOf('.'); if (dot < 0) return path
        for (x in suf) { val p = path.substring(0, dot) + x + path.substring(dot); if (try { assets.open(p).close(); true } catch (_: Exception) { false }) return p }
        return path
    }
    private fun decode(path0: String, cap: Int): Bitmap? {
        val path = variant(path0, cap)
        val o = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888; inScaled = false }
        val probe = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        assets.open(path).use { BitmapFactory.decodeStream(it, null, probe) }
        var s = 1; while (probe.outWidth / s > cap || probe.outHeight / s > cap) s *= 2; o.inSampleSize = s
        return assets.open(path).use { BitmapFactory.decodeStream(it, null, o) }
    }
    private fun upload(bmp: Bitmap, repeatS: Boolean): Int {
        val t = IntArray(1); glGenTextures(1, t, 0); glBindTexture(GL_TEXTURE_2D, t[0])
        GLUtils.texImage2D(GL_TEXTURE_2D, 0, bmp, 0)
        glGenerateMipmap(GL_TEXTURE_2D)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, if (repeatS) GL_REPEAT else GL_CLAMP_TO_EDGE); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        if (aniso == null) aniso = (glGetString(GL_EXTENSIONS) ?: "").contains("GL_EXT_texture_filter_anisotropic")
        if (aniso == true) glTexParameterf(GL_TEXTURE_2D, 0x84FE /*MAX_ANISOTROPY*/, 8f)
        return t[0]
    }
    private var aniso: Boolean? = null
    /** Dark neutral 1×1 stand-in while a map decodes (a planet shows as a lit grey sphere for a moment, never white). */
    fun placeholder(): Int = cache.getOrPut("#ph") {
        val t = IntArray(1); glGenTextures(1, t, 0); glBindTexture(GL_TEXTURE_2D, t[0])
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, 1, 1, 0, GL_RGBA, GL_UNSIGNED_BYTE, ByteBuffer.allocateDirect(4).put(byteArrayOf(0x60, 0x5C, 0x58, -1)).position(0))
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR); t[0]
    }
    fun white(): Int = cache.getOrPut("#white") {
        val t = IntArray(1); glGenTextures(1, t, 0); glBindTexture(GL_TEXTURE_2D, t[0])
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, 1, 1, 0, GL_RGBA, GL_UNSIGNED_BYTE, ByteBuffer.allocateDirect(4).put(byteArrayOf(-1, -1, -1, -1)).position(0))
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR); t[0]
    }
    fun release() { if (cache.isNotEmpty()) glDeleteTextures(cache.size, cache.values.toIntArray(), 0); cache.clear(); pending.clear() }
    /** review 5-H1: context lost — the names belong to the dead context. */
    fun forget() { cache.clear(); pending.clear(); loading.clear() }
}

/**
 * HDR-ish post chain: 4× MSAA render target → resolve → bright pass (½ res) → separable Gaussian ping-pong → composite
 * with bloom + vignette onto the default framebuffer.
 */
class PostFx {
    private var w = 0; private var h = 0
    private var msFbo = 0; private var msColor = 0; private var msDepth = 0
    private var resFbo = 0; private var resTex = 0
    private val bFbo = IntArray(2); private val bTex = IntArray(2)
    private lateinit var bright: Program; private lateinit var blur: Program; private lateinit var comp: Program
    private var emptyVao = 0
    var samples = 4
    var bloomStrength = 0.9f; var threshold = 0.62f; var vignette = 0.35f

    fun init() {
        bright = Program(Shaders.FULLSCREEN_VS, Shaders.BRIGHT_FS, "bright"); blur = Program(Shaders.FULLSCREEN_VS, Shaders.BLUR_FS, "blur"); comp = Program(Shaders.FULLSCREEN_VS, Shaders.COMPOSITE_FS, "composite")
        val a = IntArray(1); glGenVertexArrays(1, a, 0); emptyVao = a[0]
    }

    private fun tex(tw: Int, th: Int): Int {
        val t = IntArray(1); glGenTextures(1, t, 0); glBindTexture(GL_TEXTURE_2D, t[0])
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, tw, th, 0, GL_RGBA, GL_UNSIGNED_BYTE, null)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        return t[0]
    }
    private fun fbo(t: Int): Int { val f = IntArray(1); glGenFramebuffers(1, f, 0); glBindFramebuffer(GL_FRAMEBUFFER, f[0]); glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, t, 0); return f[0] }

    /** review 5-L5: an incomplete multisample target is rebuilt without MSAA; if that (or the resolve / bloom targets) is still
     *  incomplete it throws, so the view falls back to 2D instead of drawing a black screen. */
    fun resize(width: Int, height: Int) {
        build(width, height, samples)
        if (!complete()) { Log.w(TAG, "post FBOs incomplete with $samples samples — retrying without MSAA"); build(width, height, 0)
            if (!complete()) throw IllegalStateException("framebuffer incomplete") }
    }
    private fun complete(): Boolean {
        for (f in intArrayOf(msFbo, resFbo, bFbo[0], bFbo[1])) { glBindFramebuffer(GL_FRAMEBUFFER, f); if (glCheckFramebufferStatus(GL_FRAMEBUFFER) != GL_FRAMEBUFFER_COMPLETE) { glBindFramebuffer(GL_FRAMEBUFFER, 0); return false } }
        glBindFramebuffer(GL_FRAMEBUFFER, 0); return true
    }
    private fun build(width: Int, height: Int, wantSamples: Int) {
        release(); w = width; h = height
        val r = IntArray(2); glGenRenderbuffers(2, r, 0); msColor = r[0]; msDepth = r[1]
        val maxS = IntArray(1); glGetIntegerv(GL_MAX_SAMPLES, maxS, 0); val s = minOf(wantSamples, maxS[0]).coerceAtLeast(0)
        glBindRenderbuffer(GL_RENDERBUFFER, msColor); glRenderbufferStorageMultisample(GL_RENDERBUFFER, s, GL_RGBA8, w, h)
        glBindRenderbuffer(GL_RENDERBUFFER, msDepth); glRenderbufferStorageMultisample(GL_RENDERBUFFER, s, GL_DEPTH_COMPONENT24, w, h)
        val f = IntArray(1); glGenFramebuffers(1, f, 0); msFbo = f[0]; glBindFramebuffer(GL_FRAMEBUFFER, msFbo)
        glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_RENDERBUFFER, msColor)
        glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_RENDERBUFFER, msDepth)
        resTex = tex(w, h); resFbo = fbo(resTex)
        for (i in 0..1) { bTex[i] = tex(maxOf(1, w / 2), maxOf(1, h / 2)); bFbo[i] = fbo(bTex[i]) }
        glBindFramebuffer(GL_FRAMEBUFFER, 0)
    }

    /** Bind before drawing the 3D scene. */
    fun begin() { glBindFramebuffer(GL_FRAMEBUFFER, msFbo); glViewport(0, 0, w, h) }

    /** Resolve, bloom and present to the default framebuffer. */
    fun end() {
        glBindFramebuffer(GL_READ_FRAMEBUFFER, msFbo); glBindFramebuffer(GL_DRAW_FRAMEBUFFER, resFbo)
        glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, GL_COLOR_BUFFER_BIT, GL_NEAREST)
        glDisable(GL_DEPTH_TEST); glDisable(GL_BLEND); glBindVertexArray(emptyVao)
        glBindFramebuffer(GL_FRAMEBUFFER, bFbo[0]); glViewport(0, 0, w / 2, h / 2)
        bright.use(); bright.tex("uTex", 0, resTex); bright.f("uThreshold", threshold); glDrawArrays(GL_TRIANGLES, 0, 3)
        blur.use()
        for (pass in 0 until 3) {
            val sp = (pass + 1).toFloat()
            glBindFramebuffer(GL_FRAMEBUFFER, bFbo[1]); blur.tex("uTex", 0, bTex[0]); blur.v2("uDir", sp * 2f / w, 0f); glDrawArrays(GL_TRIANGLES, 0, 3)
            glBindFramebuffer(GL_FRAMEBUFFER, bFbo[0]); blur.tex("uTex", 0, bTex[1]); blur.v2("uDir", 0f, sp * 2f / h); glDrawArrays(GL_TRIANGLES, 0, 3)
        }
        glBindFramebuffer(GL_FRAMEBUFFER, 0); glViewport(0, 0, w, h)
        comp.use(); comp.tex("uTex", 0, resTex); comp.tex("uBloom", 1, bTex[0]); comp.f("uBloomStrength", bloomStrength); comp.f("uVignette", vignette)
        glDrawArrays(GL_TRIANGLES, 0, 3); glBindVertexArray(0)
    }

    /** review 5-H1: context lost — zero the names without deleting them. */
    fun forget() { msFbo = 0; resFbo = 0; resTex = 0; msColor = 0; msDepth = 0; bFbo[0] = 0; bFbo[1] = 0; bTex[0] = 0; bTex[1] = 0; emptyVao = 0; w = 0; h = 0 }
    fun release() {
        if (msFbo != 0) { glDeleteFramebuffers(4, intArrayOf(msFbo, resFbo, bFbo[0], bFbo[1]), 0); glDeleteRenderbuffers(2, intArrayOf(msColor, msDepth), 0); glDeleteTextures(3, intArrayOf(resTex, bTex[0], bTex[1]), 0) }
        msFbo = 0
    }
}
