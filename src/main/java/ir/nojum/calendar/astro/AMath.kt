package ir.nojum.calendar.astro

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.sqrt

/** Small numeric helpers shared by the astronomy engine. Angles: radians unless the name says Deg. */
object AMath {
    const val DEG = PI / 180.0
    const val RAD = 180.0 / PI
    const val ARCSEC = PI / 648000.0
    const val TWO_PI = 2.0 * PI

    /** Astronomical unit in km (IAU 2012). */
    const val AU_KM = 149597870.7
    /** Light time for 1 AU in days. */
    const val LIGHT_DAY_PER_AU = 0.0057755183
    const val EARTH_RADIUS_KM = 6378.137
    const val MOON_RADIUS_KM = 1737.4
    const val SUN_RADIUS_KM = 696000.0

    fun norm360(x: Double): Double { val r = x - 360.0 * floor(x / 360.0); return if (r >= 360.0) r - 360.0 else r }
    fun norm180(x: Double): Double { var r = norm360(x); if (r > 180.0) r -= 360.0; return r }
    fun norm2Pi(x: Double): Double { val r = x - TWO_PI * floor(x / TWO_PI); return if (r >= TWO_PI) r - TWO_PI else r }
    fun normPi(x: Double): Double { var r = norm2Pi(x); if (r > PI) r -= TWO_PI; return r }

    /** c0 + c1 x + c2 x² + … */
    fun horner(x: Double, vararg c: Double): Double { var s = 0.0; for (i in c.indices.reversed()) s = s * x + c[i]; return s }

    fun atan2Deg(y: Double, x: Double) = norm360(atan2(y, x) * RAD)
    fun sinD(d: Double) = kotlin.math.sin(d * DEG)
    fun cosD(d: Double) = kotlin.math.cos(d * DEG)
    fun tanD(d: Double) = kotlin.math.tan(d * DEG)
    fun asinD(x: Double) = kotlin.math.asin(x.coerceIn(-1.0, 1.0)) * RAD
    fun acosD(x: Double) = kotlin.math.acos(x.coerceIn(-1.0, 1.0)) * RAD

    /** Great-circle separation of two (lon,lat) or (ra,dec) points, all in degrees. */
    fun separationDeg(lon1: Double, lat1: Double, lon2: Double, lat2: Double): Double {
        // Vincenty form (stable for small and large angles)
        val dl = (lon2 - lon1) * DEG; val p1 = lat1 * DEG; val p2 = lat2 * DEG
        val sdl = kotlin.math.sin(dl); val cdl = kotlin.math.cos(dl)
        val num1 = kotlin.math.cos(p2) * sdl
        val num2 = kotlin.math.cos(p1) * kotlin.math.sin(p2) - kotlin.math.sin(p1) * kotlin.math.cos(p2) * cdl
        val den = kotlin.math.sin(p1) * kotlin.math.sin(p2) + kotlin.math.cos(p1) * kotlin.math.cos(p2) * cdl
        return atan2(sqrt(num1 * num1 + num2 * num2), den) * RAD
    }

    /** Format degrees as D°MM'SS". */
    fun dms(deg: Double, secDecimals: Int = 0): String {
        val s = if (deg < 0) "-" else ""
        var a = kotlin.math.abs(deg)
        val d = floor(a); a = (a - d) * 60; val m = floor(a); val sec = (a - m) * 60
        return s + d.toInt() + "°" + m.toInt().toString().padStart(2, '0') + "'" +
            String.format(java.util.Locale.US, "%0${if (secDecimals > 0) 3 + secDecimals else 2}.${secDecimals}f", sec) + "\""
    }
}

/** Simple 3-vector. */
data class Vec3(val x: Double, val y: Double, val z: Double) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(k: Double) = Vec3(x * k, y * k, z * k)
    fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z
    fun cross(o: Vec3) = Vec3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    fun norm() = sqrt(x * x + y * y + z * z)
    fun unit(): Vec3 { val n = norm(); return Vec3(x / n, y / n, z / n) }
    /** longitude (rad, 0..2π) */
    fun lon() = AMath.norm2Pi(atan2(y, x))
    /** latitude (rad) */
    fun lat() = atan2(z, sqrt(x * x + y * y))

    companion object {
        fun fromSpherical(lon: Double, lat: Double, r: Double = 1.0): Vec3 {
            val cb = kotlin.math.cos(lat)
            return Vec3(r * cb * kotlin.math.cos(lon), r * cb * kotlin.math.sin(lon), r * kotlin.math.sin(lat))
        }
    }
}

/** Row-major 3×3 matrix. */
class Mat3(val m: DoubleArray) {
    operator fun times(v: Vec3) = Vec3(
        m[0] * v.x + m[1] * v.y + m[2] * v.z,
        m[3] * v.x + m[4] * v.y + m[5] * v.z,
        m[6] * v.x + m[7] * v.y + m[8] * v.z)
    operator fun times(o: Mat3): Mat3 {
        val r = DoubleArray(9)
        for (i in 0..2) for (j in 0..2) { var s = 0.0; for (k in 0..2) s += m[i * 3 + k] * o.m[k * 3 + j]; r[i * 3 + j] = s }
        return Mat3(r)
    }
    fun transpose() = Mat3(doubleArrayOf(m[0], m[3], m[6], m[1], m[4], m[7], m[2], m[5], m[8]))

    companion object {
        fun rotX(a: Double): Mat3 { val c = kotlin.math.cos(a); val s = kotlin.math.sin(a); return Mat3(doubleArrayOf(1.0, 0.0, 0.0, 0.0, c, s, 0.0, -s, c)) }
        fun rotY(a: Double): Mat3 { val c = kotlin.math.cos(a); val s = kotlin.math.sin(a); return Mat3(doubleArrayOf(c, 0.0, -s, 0.0, 1.0, 0.0, s, 0.0, c)) }
        fun rotZ(a: Double): Mat3 { val c = kotlin.math.cos(a); val s = kotlin.math.sin(a); return Mat3(doubleArrayOf(c, s, 0.0, -s, c, 0.0, 0.0, 0.0, 1.0)) }
    }
}

/** Root finding helpers on functions of time (days or millis as Double). */
object Solve {
    /** Bisection between a and b where f(a), f(b) have opposite signs. */
    inline fun bisect(a0: Double, b0: Double, tol: Double, f: (Double) -> Double): Double {
        var a = a0; var b = b0; var fa = f(a)
        var it = 0
        while (b - a > tol && it < 200) {
            val m = 0.5 * (a + b); val fm = f(m)
            if ((fm <= 0) == (fa <= 0)) { a = m; fa = fm } else b = m
            it++
        }
        return 0.5 * (a + b)
    }

    /**
     * Scan [a,b] with [step]; return every root (sign change, with |f| small enough on both sides to rule out wrap
     * discontinuities when [maxJump] is given), refined to [tol].
     */
    fun roots(a: Double, b: Double, step: Double, tol: Double, maxJump: Double = Double.MAX_VALUE, f: (Double) -> Double): List<Double> {
        val out = ArrayList<Double>()
        var t0 = a; var f0 = f(t0)
        while (t0 < b) {
            val t1 = minOf(t0 + step, b); val f1 = f(t1)
            if (f0 == 0.0) out.add(t0)
            else if ((f0 < 0) != (f1 < 0) && f1 != 0.0 && kotlin.math.abs(f1 - f0) < maxJump) out.add(bisect(t0, t1, tol, f))
            t0 = t1; f0 = f1
        }
        return out
    }

    /** Golden-section minimum of f on [a,b]. */
    inline fun minimize(a0: Double, b0: Double, tol: Double, f: (Double) -> Double): Double {
        val g = 0.6180339887498949
        var a = a0; var b = b0
        var c = b - g * (b - a); var d = a + g * (b - a)
        var fc = f(c); var fd = f(d)
        var it = 0
        while (b - a > tol && it < 300) {
            if (fc < fd) { b = d; d = c; fd = fc; c = b - g * (b - a); fc = f(c) } else { a = c; c = d; fc = fd; d = a + g * (b - a); fd = f(d) }
            it++
        }
        return 0.5 * (a + b)
    }
}
