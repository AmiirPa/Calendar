package ir.nojum.calendar.gfx.gl

import kotlin.math.*

/**
 * Coordinate-frame matrices (pure Kotlin, 3×3 column-major for GLSL mat3 / row helpers for CPU).
 * Frames: TEX (Milky Way texture mesh coords), GAL (galactic), EQ (equatorial J2000), ECL (ecliptic), GLW (solar-system GL world:
 * x = ecl x, y = ecl north, z = −ecl y), ENU (observer: x east, y north, z up), GEO (Earth-fixed mesh: y north, +z Greenwich).
 */
object Frames {
    const val EPS = 23.4392911 * PI / 180.0
    /** Row-major 3×3 product helpers. */
    fun mul(a: DoubleArray, b: DoubleArray) = DoubleArray(9) { i -> val r = i / 3; val c = i % 3; a[r * 3] * b[c] + a[r * 3 + 1] * b[3 + c] + a[r * 3 + 2] * b[6 + c] }
    fun apply(m: DoubleArray, v: DoubleArray) = doubleArrayOf(m[0] * v[0] + m[1] * v[1] + m[2] * v[2], m[3] * v[0] + m[4] * v[1] + m[5] * v[2], m[6] * v[0] + m[7] * v[1] + m[8] * v[2])
    fun transpose(m: DoubleArray) = doubleArrayOf(m[0], m[3], m[6], m[1], m[4], m[7], m[2], m[5], m[8])
    /** Row-major → GLSL column-major float mat3. */
    fun gl3(m: DoubleArray) = floatArrayOf(m[0].toFloat(), m[3].toFloat(), m[6].toFloat(), m[1].toFloat(), m[4].toFloat(), m[7].toFloat(), m[2].toFloat(), m[5].toFloat(), m[8].toFloat())
    /** Row-major 3×3 → GL column-major 4×4. */
    fun gl4(m: DoubleArray) = floatArrayOf(m[0].toFloat(), m[3].toFloat(), m[6].toFloat(), 0f, m[1].toFloat(), m[4].toFloat(), m[7].toFloat(), 0f, m[2].toFloat(), m[5].toFloat(), m[8].toFloat(), 0f, 0f, 0f, 0f, 1f)

    /** Milky Way panorama (galactic, l = 0 centre, l increasing leftwards) mesh coords → galactic. */
    val TEX_TO_GAL = doubleArrayOf(0.0, 0.0, 1.0, -1.0, 0.0, 0.0, 0.0, 1.0, 0.0)
    /** IAU J2000 equatorial → galactic. */
    val EQ_TO_GAL = doubleArrayOf(-0.0548755604, -0.8734370902, -0.4838350155, 0.4941094279, -0.4448296300, 0.7469822445, -0.8676661490, -0.1980763734, 0.4559837762)
    val GAL_TO_EQ = transpose(EQ_TO_GAL)
    val EQ_TO_ECL = doubleArrayOf(1.0, 0.0, 0.0, 0.0, cos(EPS), sin(EPS), 0.0, -sin(EPS), cos(EPS))
    val ECL_TO_GLW = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0, -1.0, 0.0)
    val TEX_TO_GLW = mul(ECL_TO_GLW, mul(EQ_TO_ECL, mul(GAL_TO_EQ, TEX_TO_GAL)))

    fun eqVec(ra: Double, dec: Double) = doubleArrayOf(cos(dec) * cos(ra), cos(dec) * sin(ra), sin(dec))
    fun eclToGlw(x: Double, y: Double, z: Double) = floatArrayOf(x.toFloat(), z.toFloat(), (-y).toFloat())

    /** Equatorial (of date ≈ J2000 here) → local ENU for local sidereal time [lst] (rad) and latitude [lat] (rad). */
    fun eqToEnu(lst: Double, lat: Double): DoubleArray {
        fun f(v: DoubleArray): DoubleArray {
            val ra = atan2(v[1], v[0]); val dec = asin(v[2].coerceIn(-1.0, 1.0)); val H = lst - ra
            return doubleArrayOf(-cos(dec) * sin(H), sin(dec) * cos(lat) - cos(dec) * cos(H) * sin(lat), sin(dec) * sin(lat) + cos(dec) * cos(H) * cos(lat))
        }
        val c0 = f(doubleArrayOf(1.0, 0.0, 0.0)); val c1 = f(doubleArrayOf(0.0, 1.0, 0.0)); val c2 = f(doubleArrayOf(0.0, 0.0, 1.0))
        return doubleArrayOf(c0[0], c1[0], c2[0], c0[1], c1[1], c2[1], c0[2], c1[2], c2[2])
    }

    /** Equatorial → Earth-fixed GEO mesh frame for Greenwich sidereal angle [gmst] (rad). */
    fun eqToGeo(gmst: Double): DoubleArray {
        fun f(v: DoubleArray): DoubleArray { val ra = atan2(v[1], v[0]); val dec = asin(v[2].coerceIn(-1.0, 1.0)); val lon = ra - gmst
            return doubleArrayOf(cos(dec) * sin(lon), sin(dec), cos(dec) * cos(lon)) }
        val c0 = f(doubleArrayOf(1.0, 0.0, 0.0)); val c1 = f(doubleArrayOf(0.0, 1.0, 0.0)); val c2 = f(doubleArrayOf(0.0, 0.0, 1.0))
        return doubleArrayOf(c0[0], c1[0], c2[0], c0[1], c1[1], c2[1], c0[2], c1[2], c2[2])
    }

    fun geoVec(latDeg: Double, lonDeg: Double): FloatArray { val la = latDeg * PI / 180; val lo = lonDeg * PI / 180
        return floatArrayOf((cos(la) * sin(lo)).toFloat(), sin(la).toFloat(), (cos(la) * cos(lo)).toFloat()) }

    /** Rotation (GL 4×4) taking +Y onto unit vector [p]. */
    fun alignY(p: FloatArray): FloatArray {
        val ax = p[2]; val az = -p[0]; val s = sqrt(ax * ax + az * az); val ang = acos(p[1].coerceIn(-1f, 1f)) * 180f / PI.toFloat()
        return if (s < 1e-6f) (if (p[1] > 0) Mat.identity() else Mat.rotate(180f, 1f, 0f, 0f)) else Mat.rotate(ang, ax, 0f, az)
    }

    /** B−V colour index → RGB (approximate blackbody). */
    fun bvColor(bv: Float): FloatArray {
        val t = ((bv + 0.4f) / 2.4f).coerceIn(0f, 1f)
        return floatArrayOf((0.62f + 0.38f * min(1f, t * 2.2f)), (0.75f + 0.2f * (1 - abs(t - .35f) * 2)).coerceIn(.55f, 1f), (1f - 0.65f * t).coerceIn(.35f, 1f))
    }
}
