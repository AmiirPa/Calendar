package ir.nojum.calendar.gfx.gl

import android.opengl.GLES30.*
import ir.nojum.calendar.gfx.data.Body
import ir.nojum.calendar.gfx.data.Providers
import ir.nojum.calendar.gfx.data.V3
import kotlin.math.*

/** Base of the four 3D scenes. Simulation clock + orbit camera + labels for the HUD. */
abstract class Scene(val e: Engine) {
    val cam = OrbitCamera()
    @Volatile var labels: List<Label3D> = emptyList()
    @Volatile var info: List<String> = emptyList()
    abstract val title: String
    /** Simulated UTC (ms). [rate] = simulated seconds per real second (1 = real time). */
    @Volatile private var simV = System.currentTimeMillis()
    private val simSet = java.util.concurrent.atomic.AtomicLong(Long.MIN_VALUE)
    /** review 5-L7: a set from the UI thread (HUD «اکنون», date jumps) is queued and applied by [step] on the GL thread, so the GL
     *  thread's `+=` can no longer overwrite it. */
    var simMs: Long get() = simV; set(x) { simSet.set(x); simV = x }
    @Volatile var rate = 1.0
    @Volatile var playing = true
    open val timeControls = true
    open fun setup() {}
    /** review 5-H1: drop meshes / GL names of a lost context (setup() rebuilds them). */
    open fun onContextLost() {}
    fun step(dt: Float) { val s = simSet.getAndSet(Long.MIN_VALUE); if (s != Long.MIN_VALUE) simV = s; if (playing) simV += (dt * 1000.0 * rate).toLong() }
    abstract fun render(dt: Float)
    open fun onTap(x: Float, y: Float) {}
    open fun onDoubleTap() {}
    open fun onDrag(dx: Float, dy: Float) = cam.drag(dx, dy)
    open fun onFling(vx: Float, vy: Float) = cam.fling(vx, vy)
    open fun onPinch(s: Float) = cam.pinch(s)
    val aspect get() = e.width.toFloat() / e.height
    protected fun proj(p: FloatArray, vp: FloatArray = cam.vp) = Mat.project(vp, p[0], p[1], p[2], e.width.toFloat(), e.height.toFloat())

    companion object {
        fun create(id: String, e: Engine): Scene = when (id) { "moon" -> MoonScene(e); "earth" -> EarthScene(e); "sky" -> SkyScene(e); else -> SolarSystemScene(e) }
        /** IAU pole RA/Dec (deg, J2000) → GLW unit vector. */
        fun poleGlw(raDeg: Double, decDeg: Double): FloatArray {
            val v = Frames.apply(Frames.EQ_TO_ECL, Frames.eqVec(raDeg * PI / 180, decDeg * PI / 180)); return Frames.eclToGlw(v[0], v[1], v[2])
        }
    }
}

// =================================================================================================== (a) solar system
class SolarSystemScene(e: Engine) : Scene(e) {
    override val title = "منظومه شمسی"
    private val sceneR = floatArrayOf(.16f, .27f, .29f, .21f, .85f, .74f, .46f, .44f)
    private val poles = arrayOf(poleGlw(281.01, 61.45), poleGlw(272.76, 67.16), poleGlw(0.0, 90.0), poleGlw(317.68, 52.89),
        poleGlw(268.06, 64.50), poleGlw(40.59, 83.54), poleGlw(257.31, -15.18), poleGlw(299.36, 43.46))
    /** Sidereal rotation periods (hours, negative = retrograde). */
    private val rotH = doubleArrayOf(1407.6, -5832.5, 23.934, 24.623, 9.925, 10.656, -17.24, 16.11)
    private val sunR = 1.5f
    private var orbits: Mesh? = null; private var orbitEpoch = Long.MIN_VALUE; private var orbitBuiltNs = 0L
    override fun onContextLost() { orbits = null; orbitEpoch = Long.MIN_VALUE }
    private val bodies = Body.values()                    // review 5-M4: one copy, not three per frame
    private val opts = Engine.PlanetOpts()
    private val orbitBuf = FloatArray(Body.values().size * 360 * 2 * 7)
    private val earthAtmo = floatArrayOf(.35f, .6f, 1f); private val venusAtmo = floatArrayOf(1f, .85f, .55f); private val marsAtmo = floatArrayOf(1f, .55f, .35f)
    private val uranusAtmo = floatArrayOf(.55f, .9f, 1f); private val neptuneAtmo = floatArrayOf(.35f, .5f, 1f); private val earthShell = floatArrayOf(.3f, .55f, 1f)
    private val sunC = floatArrayOf(0f, 0f, 0f)
    private val pos = Array(8) { FloatArray(3) }
    var focus = -1
    var trueScale = false

    init { cam.dist = 34f; cam.pitch = 28f; cam.yaw = 20f; cam.minDist = 0.6f; cam.maxDist = 160f; rate = 86400.0 * 5 }

    /** Compressed distance scale: r_scene = 4.4·r_AU^0.6 + sun radius margin. */
    private fun scale(v: V3): FloatArray { val r = v.len(); val k = (if (trueScale) 10.0 * r else 4.4 * r.pow(0.6) + 1.2) / r; return Frames.eclToGlw(v.x * k, v.y * k, v.z * k) }

    /** review 5-M4: written into one reused FloatArray (was ~40 k boxed floats per rebuild). */
    private fun buildOrbits() {
        val data = orbitBuf; var k = 0
        val cols = arrayOf(floatArrayOf(.7f, .7f, .75f), floatArrayOf(.95f, .8f, .5f), floatArrayOf(.4f, .7f, 1f), floatArrayOf(1f, .5f, .35f),
            floatArrayOf(.95f, .75f, .55f), floatArrayOf(.95f, .85f, .6f), floatArrayOf(.6f, .9f, .95f), floatArrayOf(.45f, .6f, 1f))
        for (b in bodies) {
            val n = 360; var prev: FloatArray? = null
            for (i in 0..n) {
                val t = simMs + (b.periodDays * 86400000.0 * i / n).toLong()
                val p = scale(Providers.planets.helio(b, t))
                if (prev != null) { val c = cols[b.ordinal]; val a = 0.18f + 0.5f * (1f - i.toFloat() / n)
                    for (q in arrayOf(prev, p)) { data[k++] = q[0]; data[k++] = q[1]; data[k++] = q[2]; data[k++] = c[0]; data[k++] = c[1]; data[k++] = c[2]; data[k++] = a } }
                prev = p
            }
        }
        orbits?.release(); orbits = Mesh.colored(if (k == data.size) data else data.copyOf(k), GL_LINES); orbitEpoch = simMs; orbitBuiltNs = System.nanoTime()
    }

    override fun render(dt: Float) {
        // review 5-M4: at fast simulation rates the 30-sim-day rule rebuilt the orbit VBO every few frames; at most twice a second now
        if (orbits == null || (abs(simMs - orbitEpoch) > 86400000L * 30 && System.nanoTime() - orbitBuiltNs > 500_000_000L)) buildOrbits()
        for (b in bodies) { val p = scale(Providers.planets.helio(b, simMs)); pos[b.ordinal] = p }
        if (focus >= 0) cam.focus(pos[focus][0], pos[focus][1], pos[focus][2])
        cam.update(dt, aspect, 0.05f, 3000f)
        e.post.begin(); glClearColor(0f, 0f, 0f, 1f); glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        e.drawSky(cam.view, cam.proj, Frames.gl3(Frames.TEX_TO_GLW), 5f)
        e.drawLines(orbits!!, cam.vp, 0.9f)
        val sun = sunC
        e.drawSun(cam, sun, sunR)
        val days = (simMs / 86400000.0)
        val o = opts
        val lab = ArrayList<Label3D>()
        for (b in bodies) {
            val i = b.ordinal; val c = pos[i]; val r = sceneR[i]
            val spin = ((days * 24.0 / rotH[i]) % 1.0 * 360.0).toFloat()
            val rot = Mat.mul(Frames.alignY(poles[i]), Mat.rotate(spin, 0f, 1f, 0f))
            o.day = e.tex.get(b.tex); o.flags = 64; o.sunPos = sun; o.ambient = 0.012f; o.night = 0; o.clouds = 0; o.spec = 0; o.normal = 0
            when (b) {
                Body.EARTH -> { o.night = e.tex.get("tex/earth_night.webp"); o.clouds = e.tex.get("tex/earth_clouds.webp"); o.spec = e.tex.get("tex/earth_spec.webp"); o.flags = 64 or 1 or 2 or 8 or 16; o.atmo = earthAtmo; o.cloudShift = (days * 0.01).toFloat() % 1f }
                Body.SATURN -> { o.ringTex = e.tex.get("tex/saturn_ring.png", false); o.ringN = poles[i]; o.flags = 64 or 32 }
                Body.VENUS -> { o.flags = 64 or 16; o.atmo = venusAtmo }
                Body.MARS -> { o.flags = 64 or 16; o.atmo = marsAtmo }
                Body.URANUS, Body.NEPTUNE -> { o.flags = 64 or 16; o.atmo = if (b == Body.URANUS) uranusAtmo else neptuneAtmo }
                else -> {}
            }
            e.drawPlanet(cam, c, r, rot, o)
            if (b == Body.EARTH) e.drawAtmosphere(cam, c, r, 1.06f, earthShell, sun, null)
            if (b == Body.SATURN) e.drawRing(cam, c, r, Frames.alignY(poles[i]), poles[i], sun)
            proj(c)?.let { s -> if (s[2] < 1f) lab += Label3D(b.fa, s[0], s[1] + 22f + r * 300f / cam.dist, if (i == focus) 0xFFF5C451.toInt() else 0xFFE6E1F5.toInt(), 12f) }
        }
        // Sun corona + glare drawn last (additive)
        e.billboard(cam.view, cam.proj, sun, sunR * 3.6f, 1f, .62f, .25f, .9f, 1)
        e.billboard(cam.view, cam.proj, sun, sunR * 9f, 1f, .5f, .2f, .35f, 0)
        proj(sun)?.let { lab += Label3D("خورشید", it[0], it[1] + 40f, 0xFFFFD27A.toInt(), 12f) }
        e.post.bloomStrength = 1.0f; e.post.end()
        labels = lab
        // wrong-date fix (v13.1.1): the simulated date is shown in the APP's zone (the place), as a Jalali date — not an ISO date in the device zone
        val d = java.time.Instant.ofEpochMilli(simMs).atZone(glZone).toLocalDate()
        val jl = ir.nojum.calendar.cal.Jalali.fromJdn(ir.nojum.calendar.cal.CalMath.gregorianToJdn(d.year, d.monthValue, d.dayOfMonth))
        val inf = listOf("تاریخ شبیه‌سازی: " + "${fa(jl.day)} ${JMONTHS[jl.month - 1]} ${fa(jl.year)}", if (focus >= 0) "کانون: " + bodies[focus].fa else "برای تمرکز روی سیاره بزنید")
        if (inf != info) info = inf
    }

    override fun onTap(x: Float, y: Float) {
        var best = -1; var bd = 90f * 90f
        for (i in 0 until 8) proj(pos[i])?.let { s -> val d = (s[0] - x).pow(2) + (s[1] - y).pow(2); if (d < bd) { bd = d; best = i } }
        if (best >= 0) { focus = best; cam.focus(pos[best][0], pos[best][1], pos[best][2], sceneR[best] * 7f) }
    }
    override fun onDoubleTap() { focus = -1; cam.focus(0f, 0f, 0f, 34f) }
}

// =================================================================================================== (b) moon
class MoonScene(e: Engine) : Scene(e) {
    override val title = "ماه"
    init { cam.dist = 3.4f; cam.yaw = 0f; cam.pitch = 0f; cam.minDist = 1.4f; cam.maxDist = 12f; cam.fov = 35f }

    override fun render(dt: Float) {
        val m = Providers.moon.moon(simMs)
        // view basis at the Moon: Z → Earth, Y → ecliptic north (projected), X = Y × Z (screen right = west on the sky)
        val z = (m.moonGeoKm * -1.0).norm()
        val n = V3(0.0, 0.0, 1.0); val y = (n - z * n.dot(z)).norm()
        val x = V3(y.y * z.z - y.z * z.y, y.z * z.x - y.x * z.z, y.x * z.y - y.y * z.x)
        val s = (m.sunGeoKm - m.moonGeoKm).norm()
        val sunDir = floatArrayOf(s.dot(x).toFloat(), s.dot(y).toFloat(), s.dot(z).toFloat())
        // libration: sub-Earth selenographic point (l, b) rotated to face +Z, then axis position angle
        val rot = Mat.mul(Mat.rotate(-m.axisPositionAngleDeg.toFloat(), 0f, 0f, 1f), Mat.mul(Mat.rotate(m.librationLatDeg.toFloat(), 1f, 0f, 0f), Mat.rotate(-m.librationLonDeg.toFloat(), 0f, 1f, 0f)))
        cam.update(dt, aspect, 0.05f, 200f)
        e.post.begin(); glClearColor(0f, 0f, 0f, 1f); glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        e.drawSky(cam.view, cam.proj, Frames.gl3(Frames.TEX_TO_GLW), 3f)
        val o = Engine.PlanetOpts().apply {
            day = e.tex.get("tex/moon.webp"); normal = e.tex.get("tex/moon_normal.webp"); flags = 4; this.sunDir = sunDir
            ambient = (0.004 + 0.03 * (1 - m.illumination)).toFloat() // earthshine strongest near new moon
            normalStrength = 1.4f; exposure = 2.0f
        }
        e.drawPlanet(cam, floatArrayOf(0f, 0f, 0f), 1f, rot, o)
        e.post.bloomStrength = 0.45f; e.post.end()
        labels = emptyList()
        info = listOf("روشنایی ${fa((m.illumination * 100).roundToInt())}٪ · سن ${fa1(m.ageDays)} روز",
            "رقص ماه: طول ${fa1(m.librationLonDeg)}° · عرض ${fa1(m.librationLatDeg)}°",
            "فاصله ${fa(m.moonGeoKm.len().roundToInt())} کیلومتر")
    }
    override fun onDoubleTap() { cam.yaw = 0f; cam.pitch = 0f; cam.dist = 3.4f }
}

// =================================================================================================== (c) earth
class EarthScene(e: Engine) : Scene(e) {
    override val title = "زمین"
    // v13.1.5: no built-in place — NaN until the app passes the user's city (then a marker is drawn there)
    @Volatile var userLat = Double.NaN; @Volatile var userLon = Double.NaN; @Volatile var userName = ""
    private val hasUser get() = !userLat.isNaN() && !userLon.isNaN()
    init { cam.minDist = 1.15f; cam.maxDist = 20f; cam.dist = 3.2f; cam.fov = 40f; rate = 1.0 }
    override fun setup() { if (hasUser) { cam.yaw = userLon.toFloat(); cam.pitch = userLat.toFloat().coerceIn(-60f, 60f) } }

    override fun render(dt: Float) {
        val ss = Providers.earthSun.subsolar(simMs)
        val L = Frames.geoVec(ss[0], ss[1])
        cam.update(dt, aspect, 0.02f, 200f)
        e.post.begin(); glClearColor(0f, 0f, 0f, 1f); glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        val gmst = Providers.skyBodies.lst(simMs, 0.0)
        val skyRot = Frames.mul(Frames.eqToGeo(gmst), Frames.mul(Frames.GAL_TO_EQ, Frames.TEX_TO_GAL))
        e.drawSky(cam.view, cam.proj, Frames.gl3(skyRot), 4f)
        val o = Engine.PlanetOpts().apply {
            day = e.tex.get(ir.nojum.calendar.gfx.data.EarthTex.day); night = e.tex.get("tex/earth_night.webp"); clouds = e.tex.get("tex/earth_clouds.webp")
            normal = e.tex.get("tex/earth_normal.webp"); spec = e.tex.get("tex/earth_spec.webp"); flags = 1 or 2 or 4 or 8 or 16; sunDir = L
            cloudShift = ((e.time * 0.0004f) % 1f); ambient = 0.004f; normalStrength = 0.6f
        }
        val c = floatArrayOf(0f, 0f, 0f)
        e.drawPlanet(cam, c, 1f, Mat.identity(), o)
        e.drawAtmosphere(cam, c, 1f, 1.045f, floatArrayOf(.3f, .55f, 1f), null, L, 1.2f)
        val mk = if (hasUser) Frames.geoVec(userLat, userLon).map { it * 1.004f }.toFloatArray() else floatArrayOf(0f, 0f, 0f)
        val facing = hasUser && mk[0] * cam.eye[0] + mk[1] * cam.eye[1] + mk[2] * cam.eye[2] > 1.0f
        if (facing) e.billboard(cam.view, cam.proj, mk, 0.06f, 1f, .78f, .3f, 1f, 2, false)
        e.post.bloomStrength = 0.7f; e.post.end()
        labels = if (facing) proj(mk)?.let { listOf(Label3D(userName, it[0], it[1] - 34f, 0xFFF5C451.toInt(), 13f, 1)) } ?: emptyList() else emptyList()
        info = listOf("نقطه‌ی زیر خورشید: عرض ${fa1(ss[0])}° · طول ${fa1(ss[1])}°", "شب و روز و چراغ‌های شهرها به‌صورت زنده")
    }
    override fun onDoubleTap() { cam.focus(0f, 0f, 0f, 3.2f); if (hasUser) { cam.yaw = userLon.toFloat(); cam.pitch = userLat.toFloat() } }
}

// =================================================================================================== (d) sky dome
class SkyScene(e: Engine) : Scene(e) {
    override val title = "افلاک‌نما"
    override val timeControls = true
    @Volatile var lat = Double.NaN; @Volatile var lon = Double.NaN   // v13.1.5: set from the user's city (no built-in place)
    /** Device rotation matrix (row-major 3×3, device → ENU) from TYPE_ROTATION_VECTOR, or null for touch mode. */
    @Volatile var deviceRot: FloatArray? = null
    var az = 180f; var alt = 30f; var fov = 70f
    private var starMesh: Mesh? = null; private var lineMesh: Mesh? = null; private var horizon: Mesh? = null
    override fun onContextLost() { starMesh = null; lineMesh = null; horizon = null; uploadedReal = null }
    private var view = Mat.identity(); private var projM = Mat.identity()
    private var vAz = 0f; private var vAlt = 0f

    /** v13.1.2 (sky freeze + quality): the star / line / horizon vertex arrays are built OFF the GL thread (5 000 stars boxed into
     *  ArrayList<Float> on the first frame) and rebuilt once the full Hipparcos pack is ready — the view opened before the app's warm-up
     *  finished used to keep the ~300-star placeholder for its whole life. The GL thread only uploads finished arrays. */
    private class Prep(val stars: FloatArray, val lines: FloatArray, val horizon: FloatArray, val real: Boolean)
    private var frameN = 0
    @Volatile private var prep: Prep? = null; @Volatile private var prepRunning = false; private var uploadedReal: Boolean? = null
    override fun setup() { startPrep() }
    private fun startPrep() {
        if (prepRunning) return; prepRunning = true
        Thread({ try {
            var real = Providers.sky.stars !== ir.nojum.calendar.gfx.data.Placeholder.stars
            prep = build(real)
            var waited = 0
            while (!real && waited < 30_000) { Thread.sleep(400); waited += 400
                if (Providers.sky.stars !== ir.nojum.calendar.gfx.data.Placeholder.stars) { real = true; prep = build(true) } }
        } catch (_: Throwable) {} finally { prepRunning = false } }, "nj-sky3d").apply { isDaemon = true }.start()
    }
    private fun build(real: Boolean): Prep {
        val st = Providers.sky.stars; val n = st.size / 4; val d = FloatArray(n * 7)
        for (i in 0 until n) {
            val v = Frames.eqVec(st[i * 4].toDouble(), st[i * 4 + 1].toDouble()); val c = Frames.bvColor(st[i * 4 + 3])
            // point size by magnitude (Pogson): flux ∝ 10^(−0.4 m); the core stays a crisp point, the glow grows with flux
            val size = (1.6f + 3.4f * Math.pow(10.0, -0.2 * (st[i * 4 + 2] - 1.0)).toFloat()).coerceIn(1.6f, 16f)
            val o = i * 7; d[o] = v[0].toFloat(); d[o + 1] = v[1].toFloat(); d[o + 2] = v[2].toFloat(); d[o + 3] = c[0]; d[o + 4] = c[1]; d[o + 5] = c[2]; d[o + 6] = size
        }
        val ln = Providers.sky.lines; val l = FloatArray(ln.size * 7)
        for (k in ln.indices) { val i = ln[k]; if (i < 0 || i >= n) continue   // stars / lines read across the catalogue switch
            val v = Frames.eqVec(st[i * 4].toDouble(), st[i * 4 + 1].toDouble()); val o = k * 7
            l[o] = v[0].toFloat() * .999f; l[o + 1] = v[1].toFloat() * .999f; l[o + 2] = v[2].toFloat() * .999f; l[o + 3] = .45f; l[o + 4] = .7f; l[o + 5] = 1f; l[o + 6] = .55f }
        val h = ArrayList<Float>()
        for (i in 0 until 180) for (j in 0..1) { val a = (i + j) * 2 * PI / 180; h += sin(a).toFloat(); h += cos(a).toFloat(); h += 0f; h += 1f; h += .8f; h += .45f; h += .6f }
        for (altDeg in intArrayOf(30, 60)) for (i in 0 until 180) for (j in 0..1) { val a = (i + j) * 2 * PI / 180; val ca = cos(altDeg * PI / 180)
            h += (sin(a) * ca).toFloat(); h += (cos(a) * ca).toFloat(); h += sin(altDeg * PI / 180).toFloat(); h += .5f; h += .6f; h += .9f; h += .14f }
        return Prep(d, l, h.toFloatArray(), real)
    }
    private fun uploadPrep() {
        val p = prep ?: return
        if (uploadedReal == p.real && starMesh != null) return
        starMesh?.release(); lineMesh?.release(); horizon?.release()
        starMesh = Mesh.colored(p.stars, GL_POINTS); lineMesh = Mesh.colored(p.lines, GL_LINES); horizon = Mesh.colored(p.horizon, GL_LINES); uploadedReal = p.real
    }

    private fun enu(az: Float, alt: Float): FloatArray { val a = az * PI.toFloat() / 180; val h = alt * PI.toFloat() / 180
        return floatArrayOf(cos(h) * sin(a), cos(h) * cos(a), sin(h)) }

    override fun onDrag(dx: Float, dy: Float) { if (deviceRot == null) { val k = fov / e.height; az += dx * k; alt = (alt + dy * k).coerceIn(-10f, 89f); vAz = 0f; vAlt = 0f } }
    override fun onFling(vx: Float, vy: Float) { if (deviceRot == null) { val k = fov / e.height; vAz = vx * k; vAlt = vy * k } }
    override fun onPinch(s: Float) { fov = (fov / s).coerceIn(15f, 110f) }

    override fun render(dt: Float) {
        if (prep == null && !prepRunning) startPrep()
        // review 5-M5: warm-up slower than the prep thread's 30 s wait → pick the full catalogue up as soon as it is ready
        if (++frameN % 60 == 0 && !prepRunning && prep?.real == false && Providers.sky.stars !== ir.nojum.calendar.gfx.data.Placeholder.stars) startPrep()
        uploadPrep()
        if (abs(vAz) > .1f || abs(vAlt) > .1f) { az += vAz * dt; alt = (alt + vAlt * dt).coerceIn(-10f, 89f); val k = exp(-3f * dt); vAz *= k; vAlt *= k }
        val R = deviceRot
        view = if (R != null) {
            // camera looks out of the back of the phone (device −Z), up = device +Y
            val dir = floatArrayOf(-R[2], -R[5], -R[8]); val up = floatArrayOf(R[1], R[4], R[7])
            az = (atan2(dir[0], dir[1]) * 180f / PI.toFloat() + 360f) % 360f; alt = asin(dir[2].coerceIn(-1f, 1f)) * 180f / PI.toFloat()
            Mat.lookAt(0f, 0f, 0f, dir[0], dir[1], dir[2], up[0], up[1], up[2])
        } else { val d = enu(az, alt); Mat.lookAt(0f, 0f, 0f, d[0], d[1], d[2], 0f, 0f, 1f) }
        projM = Mat.perspective(fov, aspect, 0.01f, 100f)
        val vp = Mat.mul(projM, view)
        val lst = Providers.skyBodies.lst(simMs, lon); val latR = lat * PI / 180
        val eq2enu = Frames.eqToEnu(lst, latR); val m4 = Frames.gl4(eq2enu)
        val bodies = Providers.skyBodies.bodies(simMs)
        val sunB = bodies.first { it.kind == 0 }; val sunEnu = Frames.apply(eq2enu, Frames.eqVec(sunB.raDec().first, sunB.raDec().second))
        val sunEnuF = floatArrayOf(sunEnu[0].toFloat(), sunEnu[1].toFloat(), sunEnu[2].toFloat())
        val sunAlt = asin(sunEnu[2].coerceIn(-1.0, 1.0)).toFloat()   // review 5-L4: rounding past ±1 gave NaN (no stars, no dome)
        val night = (1f - ((sunAlt + 0.3f) / 0.4f)).coerceIn(0f, 1f) // 1 at night, 0 in daylight

        e.post.begin(); glClearColor(0f, 0f, 0f, 1f); glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        e.drawDome(view, projM, sunAlt, sunEnuF, false)
        if (night > 0.01f) {
            val skyRot = Frames.mul(eq2enu, Frames.mul(Frames.GAL_TO_EQ, Frames.TEX_TO_GAL))
            glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE)
            e.drawSkyAdditive(view, projM, Frames.gl3(skyRot), 6f * night)
        }
        val vpm = Mat.mul(vp, m4)
        lineMesh?.let { e.drawLines(it, vpm, 0.8f * night.coerceAtLeast(.25f), false) }
        starMesh?.let { e.drawStars(it, vpm, e.height / 900f * 70f / fov, (0.15f + 0.85f * night)) }
        horizon?.let { e.drawLines(it, vp, 0.9f, false) }
        val lab = ArrayList<Label3D>()
        for (b in bodies) {
            val v = Frames.apply(eq2enu, Frames.eqVec(b.raDec().first, b.raDec().second)).map { it.toFloat() * 50f }.toFloatArray()
            when (b.kind) {
                0 -> { e.billboard(view, projM, v, 4f, 1f, .85f, .55f, 1f, 1, false); e.billboard(view, projM, v, 1.2f, 1f, 1f, .9f, 1f, 3, false) }
                1 -> {
                    val sd = Frames.apply(eq2enu, Frames.eqVec(sunB.raDec().first, sunB.raDec().second))
                    val mv = v.map { it / 50f }; val ld = floatArrayOf((sd[0] - mv[0] * 0.0026).toFloat(), (sd[1] - mv[1] * 0.0026).toFloat(), (sd[2] - mv[2] * 0.0026).toFloat())
                    val o = Engine.PlanetOpts().apply { day = e.tex.get("tex/moon.webp"); sunDir = ld; ambient = 0.02f; exposure = 2.2f }
                    val c = OrbitCamera(); c.view = view; c.proj = projM; c.vp = vp
                    e.drawPlanet(c, v, 50f * 0.0045f * 3f, Mat.identity(), o, floatArrayOf(0f, 0f, 0f), vp)
                    e.billboard(view, projM, v, 1.4f, .7f, .75f, .85f, .35f, 0, false)
                }
                else -> e.billboard(view, projM, v, (1.6f - b.mag.toFloat() * .12f).coerceIn(.4f, 1.8f), 1f, .93f, .8f, 1f, 3, false)
            }
            Mat.project(vp, v[0], v[1], v[2], e.width.toFloat(), e.height.toFloat())?.let { s -> if (s[2] < 1f) lab += Label3D(b.nameFa, s[0], s[1] + 26f, if (b.kind == 2) 0xFFF5C451.toInt() else 0xFFE6E1F5.toInt(), 12f) }
        }
        e.drawDome(view, projM, sunAlt, sunEnuF, true)
        e.post.bloomStrength = 0.8f; e.post.end()
        for ((name, ra, dec) in Providers.sky.labels) {
            val v = Frames.apply(eq2enu, Frames.eqVec(ra.toDouble(), dec.toDouble()))
            if (v[2] > 0) Mat.project(vp, v[0].toFloat(), v[1].toFloat(), v[2].toFloat(), e.width.toFloat(), e.height.toFloat())?.let { s -> if (s[2] < 1f) lab += Label3D(name, s[0], s[1], 0x998FB8FF.toInt(), 11f, 2) }
        }
        for ((n, a) in listOf("شمال" to 0f, "شرق" to 90f, "جنوب" to 180f, "غرب" to 270f)) {
            val d = enu(a, 1.5f); Mat.project(vp, d[0], d[1], d[2], e.width.toFloat(), e.height.toFloat())?.let { s -> if (s[2] < 1f) lab += Label3D(n, s[0], s[1] - 14f, 0xFFFF9A6B.toInt(), 14f, 3) }
        }
        labels = lab
        info = listOf("سمت ${fa(az.roundToInt())}° · ارتفاع ${fa(alt.roundToInt())}° · میدان دید ${fa(fov.roundToInt())}°",
            if (deviceRot != null) "حالت حسگر: گوشی را به آسمان بگیرید" else "بکشید برای چرخش · دو انگشت برای بزرگ‌نمایی")
    }
}

private fun ir.nojum.calendar.gfx.data.SkyBody.raDec() = raRad to decRad
private const val FD = "۰۱۲۳۴۵۶۷۸۹"
/** v12.0.12 (bug 21): false = English digits (Settings «ارقام»); set by Theme.load. */
@Volatile @JvmField var glPersianDigits = true
/** The app zone (place / manual override), set with [glPersianDigits] by Theme.load. */
@Volatile @JvmField var glZone: java.time.ZoneId = java.time.ZoneId.systemDefault()   // v13.1.5: the app zone is set by Theme.load
private val JMONTHS = listOf("فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور", "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند")
fun fa(n: Int) = if (!glPersianDigits) n.toString() else n.toString().map { if (it in '0'..'9') FD[it - '0'] else it }.joinToString("")
fun fa1(x: Double) = if (!glPersianDigits) String.format(java.util.Locale.US, "%.1f", x) else String.format(java.util.Locale.US, "%.1f", x).map { if (it in '0'..'9') FD[it - '0'] else if (it == '.') '٫' else it }.joinToString("")
