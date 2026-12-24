package ir.nojum.calendar.gfx.gl

import android.content.res.AssetManager
import android.opengl.GLES30.*


/** Shared GL resources: programs, meshes, textures, post chain. Created on the GL thread. */
class Engine(val assets: AssetManager) {
    lateinit var planet: Program; lateinit var atmo: Program; lateinit var sun: Program; lateinit var bill: Program
    lateinit var ring: Program; lateinit var sky: Program; lateinit var dome: Program; lateinit var line: Program; lateinit var star: Program
    lateinit var sphere: Mesh; lateinit var sphereLo: Mesh; lateinit var quad: Mesh
    val tex = Textures(assets)
    val post = PostFx()
    var time = 0f
    var width = 1; var height = 1
    /** 0 low, 1 medium, 2 high, 3 ultra — mesh density, texture size and MSAA (Settings.quality3d). */
    var quality = 2

    /** review 5-H1: the context is gone — every GL name is dead; drop them without glDelete*. */
    fun onContextLost() { tex.forget(); post.forget(); ringMeshV = null }
    /** review 5-H2: textures are capped to what the screen can show — a planet filling a 1440 px screen shows half its equirectangular
     *  map across ~π/2 × 1440 ≈ 2 260 px, so 2048 (quality ≥ 1) keeps visible detail; 4096 only on «ultra» with a large screen. */
    var screenMax = 2048
    fun init() {
        tex.maxSize = when (quality) { 0 -> 1024; 1, 2 -> 2048; else -> if (screenMax >= 1600) 4096 else 2048 }
        post.samples = when (quality) { 0 -> 0; 1 -> 2; 2 -> 4; else -> 8 }
        planet = Program(Shaders.PLANET_VS, Shaders.PLANET_FS, "planet"); atmo = Program(Shaders.PLANET_VS, Shaders.ATMO_FS, "atmo")
        sun = Program(Shaders.PLANET_VS, Shaders.SUN_FS, "sun"); bill = Program(Shaders.BILLBOARD_VS, Shaders.BILLBOARD_FS, "billboard")
        ring = Program(Shaders.RING_VS, Shaders.RING_FS, "ring"); sky = Program(Shaders.SKY_VS, Shaders.SKY_FS, "sky"); dome = Program(Shaders.SKY_VS, Shaders.DOME_FS, "dome")
        line = Program(Shaders.LINE_VS, Shaders.LINE_FS, "line"); star = Program(Shaders.STAR_VS, Shaders.STAR_FS, "star")
        sphere = when (quality) { 0 -> Mesh.sphere(48, 96); 1 -> Mesh.sphere(96, 192); 2 -> Mesh.sphere(128, 256); else -> Mesh.sphere(192, 384) }; sphereLo = Mesh.sphere(32, 64); quad = Mesh.quad()
        tex.clampToDevice()
        post.init()
    }
    fun resize(w: Int, h: Int) { width = w; height = h; post.resize(w, h) }

    class PlanetOpts {
        var day = 0; var night = 0; var clouds = 0; var normal = 0; var spec = 0; var ringTex = 0
        var flags = 0; var sunPos = floatArrayOf(0f, 0f, 0f); var sunDir = floatArrayOf(1f, 0f, 0f)
        var atmo = floatArrayOf(0.35f, 0.6f, 1f); var cloudShift = 0f; var ambient = 0.01f; var exposure = 1.6f
        var ringN = floatArrayOf(0f, 1f, 0f); var ringR = floatArrayOf(1.24f, 2.27f); var normalStrength = 1f
    }

    /** model = T·R·S with uniform scale [radius]; [rot] = pure rotation part (4×4). */
    fun drawPlanet(cam: OrbitCamera, center: FloatArray, radius: Float, rot: FloatArray, o: PlanetOpts, eye: FloatArray = cam.eye, vp: FloatArray = cam.vp) {
        val model = Mat.mul(Mat.translate(center[0], center[1], center[2]), Mat.mul(rot, Mat.scale(radius)))
        val p = planet; p.use()
        p.m4("uMvp", Mat.mul(vp, model)); p.m4("uModel", model); p.m3("uRot", Mat.mat3(rot))
        val w = tex.white()
        p.tex("uDay", 0, o.day); p.tex("uNight", 1, if (o.night != 0) o.night else w); p.tex("uClouds", 2, if (o.clouds != 0) o.clouds else w)
        p.tex("uNormal", 3, if (o.normal != 0) o.normal else w); p.tex("uSpec", 4, if (o.spec != 0) o.spec else w); p.tex("uRing", 5, if (o.ringTex != 0) o.ringTex else w)
        p.i("uFlags", o.flags); p.v3("uSunPos", o.sunPos); p.v3("uSunDir", o.sunDir); p.v3("uCam", eye); p.v3("uCenter", center); p.f("uRadius", radius)
        p.v3("uAtmo", o.atmo); p.f("uCloudShift", o.cloudShift); p.f("uAmbient", o.ambient); p.f("uExposure", o.exposure)
        p.v3("uRingN", o.ringN); p.v2("uRingR", o.ringR[0], o.ringR[1]); p.f("uNormalStrength", o.normalStrength)
        glEnable(GL_DEPTH_TEST); glDepthMask(true); glDisable(GL_BLEND); glEnable(GL_CULL_FACE); glCullFace(GL_BACK)
        sphere.draw(); glDisable(GL_CULL_FACE)
    }

    fun drawAtmosphere(cam: OrbitCamera, center: FloatArray, radius: Float, shell: Float, color: FloatArray, sunPos: FloatArray?, sunDir: FloatArray?, intensity: Float = 1f) {
        val model = Mat.mul(Mat.translate(center[0], center[1], center[2]), Mat.scale(radius * shell))
        val p = atmo; p.use()
        p.m4("uMvp", Mat.mul(cam.vp, model)); p.m4("uModel", model)
        p.i("uFlags", if (sunPos != null) 64 else 0); p.v3("uSunPos", sunPos ?: floatArrayOf(0f, 0f, 0f)); p.v3("uSunDir", sunDir ?: floatArrayOf(1f, 0f, 0f))
        p.v3("uCam", cam.eye); p.v3("uCenter", center); p.v3("uAtmo", color); p.f("uShellR", shell); p.f("uIntensity", intensity)
        glEnable(GL_DEPTH_TEST); glDepthMask(false); glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE); glEnable(GL_CULL_FACE); glCullFace(GL_FRONT)
        sphere.draw(); glCullFace(GL_BACK); glDisable(GL_CULL_FACE); glDepthMask(true); glDisable(GL_BLEND)
    }

    fun drawSun(cam: OrbitCamera, center: FloatArray, radius: Float) {
        val model = Mat.mul(Mat.translate(center[0], center[1], center[2]), Mat.mul(Mat.rotate(time * 0.8f, 0f, 1f, 0f), Mat.scale(radius)))
        val p = sun; p.use(); p.m4("uMvp", Mat.mul(cam.vp, model)); p.m4("uModel", model)
        p.tex("uDay", 0, tex.get("tex/sun.webp")); p.v3("uCam", cam.eye); p.v3("uCenter", center); p.f("uTime", time)
        glEnable(GL_DEPTH_TEST); glDisable(GL_BLEND); glEnable(GL_CULL_FACE); sphere.draw(); glDisable(GL_CULL_FACE)
    }

    /** Camera-facing quad. mode: 0 glow, 1 corona, 2 pulsing marker, 3 star glare. [depthTest] false = always on top. */
    fun billboard(view: FloatArray, proj: FloatArray, center: FloatArray, size: Float, r: Float, g: Float, b: Float, a: Float, mode: Int, depthTest: Boolean = true) {
        val p = bill; p.use(); p.m4("uView", view); p.m4("uProj", proj); p.v3("uCenter", center); p.f("uSize", size)
        p.v4("uColor", r, g, b, a); p.f("uTime", time); p.i("uMode", mode)
        if (depthTest) glEnable(GL_DEPTH_TEST) else glDisable(GL_DEPTH_TEST)
        glDepthMask(false); glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_COLOR)
        quad.draw(); glDepthMask(true); glDisable(GL_BLEND)
    }

    /** Milky Way background. [rot] = TEX→world (GLSL mat3). */
    fun drawSky(view: FloatArray, proj: FloatArray, rot: FloatArray, bright: Float) {
        val vr = view.copyOf().also { it[12] = 0f; it[13] = 0f; it[14] = 0f }
        val p = sky; p.use(); p.m4("uViewRot", vr); p.m4("uProj", proj); p.m3("uSkyRot", rot); p.tex("uDay", 0, tex.get("tex/milkyway.webp")); p.f("uBright", bright)
        glDisable(GL_DEPTH_TEST); glDepthMask(false); glDisable(GL_BLEND); sphereLo.draw(); glDepthMask(true)
    }

    /** Milky Way added on top of the twilight dome (planetarium). */
    fun drawSkyAdditive(view: FloatArray, proj: FloatArray, rot: FloatArray, bright: Float) {
        val vr = view.copyOf().also { it[12] = 0f; it[13] = 0f; it[14] = 0f }
        val p = sky; p.use(); p.m4("uViewRot", vr); p.m4("uProj", proj); p.m3("uSkyRot", rot); p.tex("uDay", 0, tex.get("tex/milkyway.webp")); p.f("uBright", bright)
        glDisable(GL_DEPTH_TEST); glDepthMask(false); glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE); sphereLo.draw(); glDepthMask(true); glDisable(GL_BLEND)
    }

    fun drawDome(view: FloatArray, proj: FloatArray, sunAlt: Float, sunDirEnu: FloatArray, ground: Boolean) {
        val vr = view.copyOf().also { it[12] = 0f; it[13] = 0f; it[14] = 0f }
        val p = dome; p.use(); p.m4("uViewRot", vr); p.m4("uProj", proj); p.m3("uSkyRot", floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f))
        p.f("uSunAlt", sunAlt); p.v3("uSunDirL", sunDirEnu); p.i("uGround", if (ground) 1 else 0)
        glDisable(GL_DEPTH_TEST); glDepthMask(false); glDisable(GL_BLEND); sphereLo.draw(); glDepthMask(true)
    }

    fun drawRing(cam: OrbitCamera, center: FloatArray, radius: Float, rot: FloatArray, ringN: FloatArray, sunPos: FloatArray) {
        val model = Mat.mul(Mat.translate(center[0], center[1], center[2]), Mat.mul(rot, Mat.scale(radius)))
        val p = ring; p.use(); p.m4("uMvp", Mat.mul(cam.vp, model)); p.m4("uModel", model)
        p.tex("uRing", 0, tex.get("tex/saturn_ring.png", false)); p.v3("uSunPos", sunPos); p.v3("uCenter", center); p.f("uRadius", radius)
        p.v3("uCam", cam.eye); p.v3("uRingN", ringN); p.f("uExposure", 1.6f)
        glEnable(GL_DEPTH_TEST); glDepthMask(false); glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA)
        ringMesh.draw(); glDepthMask(true); glDisable(GL_BLEND)
    }
    private var ringMeshV: Mesh? = null
    val ringMesh: Mesh get() = ringMeshV ?: Mesh.ring(1.24f, 2.27f).also { ringMeshV = it }

    fun drawLines(m: Mesh, mvp: FloatArray, alpha: Float, depth: Boolean = true) {
        val p = line; p.use(); p.m4("uMvp", mvp); p.f("uAlpha", alpha)
        if (depth) glEnable(GL_DEPTH_TEST) else glDisable(GL_DEPTH_TEST)
        glDepthMask(false); glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA); m.draw(); glDepthMask(true); glDisable(GL_BLEND)
    }

    fun drawStars(m: Mesh, mvp: FloatArray, pointScale: Float, fade: Float) {
        val p = star; p.use(); p.m4("uMvp", mvp); p.f("uPointScale", pointScale); p.f("uTime", time); p.f("uFade", fade)
        glDisable(GL_DEPTH_TEST); glDepthMask(false); glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE); m.draw(); glDepthMask(true); glDisable(GL_BLEND)
    }

    fun release() { tex.release(); post.release() }
}
