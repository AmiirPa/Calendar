package ir.nojum.calendar.gfx.gl

import kotlin.math.*

/** Column-major 4×4 matrix helpers (OpenGL layout), pure Kotlin so camera maths is JVM-testable. */
object Mat {
    fun identity() = FloatArray(16).also { it[0] = 1f; it[5] = 1f; it[10] = 1f; it[15] = 1f }

    fun perspective(fovYDeg: Float, aspect: Float, near: Float, far: Float): FloatArray {
        val f = 1f / tan(fovYDeg * PI.toFloat() / 360f); val m = FloatArray(16)
        m[0] = f / aspect; m[5] = f; m[10] = (far + near) / (near - far); m[11] = -1f; m[14] = 2f * far * near / (near - far); return m
    }

    fun lookAt(ex: Float, ey: Float, ez: Float, cx: Float, cy: Float, cz: Float, ux: Float, uy: Float, uz: Float): FloatArray {
        var fx = cx - ex; var fy = cy - ey; var fz = cz - ez; val fl = sqrt(fx * fx + fy * fy + fz * fz); fx /= fl; fy /= fl; fz /= fl
        var sx = fy * uz - fz * uy; var sy = fz * ux - fx * uz; var sz = fx * uy - fy * ux; val sl = sqrt(sx * sx + sy * sy + sz * sz); sx /= sl; sy /= sl; sz /= sl
        val ux2 = sy * fz - sz * fy; val uy2 = sz * fx - sx * fz; val uz2 = sx * fy - sy * fx
        val m = FloatArray(16)
        m[0] = sx; m[4] = sy; m[8] = sz
        m[1] = ux2; m[5] = uy2; m[9] = uz2
        m[2] = -fx; m[6] = -fy; m[10] = -fz
        m[12] = -(sx * ex + sy * ey + sz * ez); m[13] = -(ux2 * ex + uy2 * ey + uz2 * ez); m[14] = fx * ex + fy * ey + fz * ez; m[15] = 1f
        return m
    }

    fun mul(a: FloatArray, b: FloatArray): FloatArray {
        val r = FloatArray(16)
        for (c in 0 until 4) for (rw in 0 until 4) { var s = 0f; for (k in 0 until 4) s += a[k * 4 + rw] * b[c * 4 + k]; r[c * 4 + rw] = s }
        return r
    }

    fun translate(x: Float, y: Float, z: Float) = identity().also { it[12] = x; it[13] = y; it[14] = z }
    fun scale(s: Float) = identity().also { it[0] = s; it[5] = s; it[10] = s }
    fun scale(x: Float, y: Float, z: Float) = identity().also { it[0] = x; it[5] = y; it[10] = z }

    /** Rotation of [deg] about axis (x,y,z). */
    fun rotate(deg: Float, x: Float, y: Float, z: Float): FloatArray {
        val l = sqrt(x * x + y * y + z * z); val ax = x / l; val ay = y / l; val az = z / l
        val a = deg * PI.toFloat() / 180f; val c = cos(a); val s = sin(a); val t = 1 - c
        val m = identity()
        m[0] = t * ax * ax + c; m[1] = t * ax * ay + s * az; m[2] = t * ax * az - s * ay
        m[4] = t * ax * ay - s * az; m[5] = t * ay * ay + c; m[6] = t * ay * az + s * ax
        m[8] = t * ax * az + s * ay; m[9] = t * ay * az - s * ax; m[10] = t * az * az + c
        return m
    }

    /** 3×3 rotation (column-major) from a 4×4. */
    fun mat3(m: FloatArray) = floatArrayOf(m[0], m[1], m[2], m[4], m[5], m[6], m[8], m[9], m[10])

    fun transform(m: FloatArray, x: Float, y: Float, z: Float, w: Float = 1f) = floatArrayOf(
        m[0] * x + m[4] * y + m[8] * z + m[12] * w, m[1] * x + m[5] * y + m[9] * z + m[13] * w,
        m[2] * x + m[6] * y + m[10] * z + m[14] * w, m[3] * x + m[7] * y + m[11] * z + m[15] * w)

    /** World point → screen px (origin top-left) through [vp]; null when behind the camera. */
    fun project(vp: FloatArray, x: Float, y: Float, z: Float, w: Float, h: Float): FloatArray? {
        val p = transform(vp, x, y, z); if (p[3] <= 1e-5f) return null
        return floatArrayOf((p[0] / p[3] * .5f + .5f) * w, (1f - (p[1] / p[3] * .5f + .5f)) * h, p[2] / p[3])
    }

    fun invert(m: FloatArray): FloatArray? {
        val inv = FloatArray(16)
        inv[0] = m[5] * m[10] * m[15] - m[5] * m[11] * m[14] - m[9] * m[6] * m[15] + m[9] * m[7] * m[14] + m[13] * m[6] * m[11] - m[13] * m[7] * m[10]
        inv[4] = -m[4] * m[10] * m[15] + m[4] * m[11] * m[14] + m[8] * m[6] * m[15] - m[8] * m[7] * m[14] - m[12] * m[6] * m[11] + m[12] * m[7] * m[10]
        inv[8] = m[4] * m[9] * m[15] - m[4] * m[11] * m[13] - m[8] * m[5] * m[15] + m[8] * m[7] * m[13] + m[12] * m[5] * m[11] - m[12] * m[7] * m[9]
        inv[12] = -m[4] * m[9] * m[14] + m[4] * m[10] * m[13] + m[8] * m[5] * m[14] - m[8] * m[6] * m[13] - m[12] * m[5] * m[10] + m[12] * m[6] * m[9]
        inv[1] = -m[1] * m[10] * m[15] + m[1] * m[11] * m[14] + m[9] * m[2] * m[15] - m[9] * m[3] * m[14] - m[13] * m[2] * m[11] + m[13] * m[3] * m[10]
        inv[5] = m[0] * m[10] * m[15] - m[0] * m[11] * m[14] - m[8] * m[2] * m[15] + m[8] * m[3] * m[14] + m[12] * m[2] * m[11] - m[12] * m[3] * m[10]
        inv[9] = -m[0] * m[9] * m[15] + m[0] * m[11] * m[13] + m[8] * m[1] * m[15] - m[8] * m[3] * m[13] - m[12] * m[1] * m[11] + m[12] * m[3] * m[9]
        inv[13] = m[0] * m[9] * m[14] - m[0] * m[10] * m[13] - m[8] * m[1] * m[14] + m[8] * m[2] * m[13] + m[12] * m[1] * m[10] - m[12] * m[2] * m[9]
        inv[2] = m[1] * m[6] * m[15] - m[1] * m[7] * m[14] - m[5] * m[2] * m[15] + m[5] * m[3] * m[14] + m[13] * m[2] * m[7] - m[13] * m[3] * m[6]
        inv[6] = -m[0] * m[6] * m[15] + m[0] * m[7] * m[14] + m[4] * m[2] * m[15] - m[4] * m[3] * m[14] - m[12] * m[2] * m[7] + m[12] * m[3] * m[6]
        inv[10] = m[0] * m[5] * m[15] - m[0] * m[7] * m[13] - m[4] * m[1] * m[15] + m[4] * m[3] * m[13] + m[12] * m[1] * m[7] - m[12] * m[3] * m[5]
        inv[14] = -m[0] * m[5] * m[14] + m[0] * m[6] * m[13] + m[4] * m[1] * m[14] - m[4] * m[2] * m[13] - m[12] * m[1] * m[6] + m[12] * m[2] * m[5]
        inv[3] = -m[1] * m[6] * m[11] + m[1] * m[7] * m[10] + m[5] * m[2] * m[11] - m[5] * m[3] * m[10] - m[9] * m[2] * m[7] + m[9] * m[3] * m[6]
        inv[7] = m[0] * m[6] * m[11] - m[0] * m[7] * m[10] - m[4] * m[2] * m[11] + m[4] * m[3] * m[10] + m[8] * m[2] * m[7] - m[8] * m[3] * m[6]
        inv[11] = -m[0] * m[5] * m[11] + m[0] * m[7] * m[9] + m[4] * m[1] * m[11] - m[4] * m[3] * m[9] - m[8] * m[1] * m[7] + m[8] * m[3] * m[5]
        inv[15] = m[0] * m[5] * m[10] - m[0] * m[6] * m[9] - m[4] * m[1] * m[10] + m[4] * m[2] * m[9] + m[8] * m[1] * m[6] - m[8] * m[2] * m[5]
        var det = m[0] * inv[0] + m[1] * inv[4] + m[2] * inv[8] + m[3] * inv[12]
        if (abs(det) < 1e-12f) return null
        det = 1f / det; for (i in 0 until 16) inv[i] *= det; return inv
    }
}

/**
 * Orbit camera: yaw/pitch/distance around a target with inertia (fling) and smooth target transitions.
 * Gestures feed [drag], [pinch], [fling]; [update] integrates every frame.
 */
class OrbitCamera(var yaw: Float = 30f, var pitch: Float = 20f, var dist: Float = 4f) {
    var tx = 0f; var ty = 0f; var tz = 0f
    var minDist = 1.3f; var maxDist = 200f; var minPitch = -85f; var maxPitch = 85f
    private var vYaw = 0f; private var vPitch = 0f
    private var goalX = 0f; private var goalY = 0f; private var goalZ = 0f; private var goalDist = -1f
    var fov = 45f
    val eye = FloatArray(3)
    var view = Mat.identity(); var proj = Mat.identity(); var vp = Mat.identity()

    fun drag(dxPx: Float, dyPx: Float, pxPerDeg: Float = 6f) { yaw -= dxPx / pxPerDeg; pitch = (pitch + dyPx / pxPerDeg).coerceIn(minPitch, maxPitch); vYaw = 0f; vPitch = 0f }
    fun fling(vxPxS: Float, vyPxS: Float, pxPerDeg: Float = 6f) { vYaw = -vxPxS / pxPerDeg; vPitch = vyPxS / pxPerDeg }
    fun pinch(scale: Float) { dist = (dist / scale).coerceIn(minDist, maxDist); goalDist = -1f }
    fun focus(x: Float, y: Float, z: Float, d: Float = -1f) { goalX = x; goalY = y; goalZ = z; goalDist = d }
    fun snapTarget(x: Float, y: Float, z: Float) { tx = x; ty = y; tz = z; goalX = x; goalY = y; goalZ = z }

    /** Integrates inertia/transitions; returns true while still moving. */
    fun update(dt: Float, aspect: Float, near: Float = 0.01f, far: Float = 5000f): Boolean {
        var moving = false
        if (abs(vYaw) > 0.5f || abs(vPitch) > 0.5f) {
            yaw += vYaw * dt; pitch = (pitch + vPitch * dt).coerceIn(minPitch, maxPitch)
            val k = exp(-3.2f * dt); vYaw *= k; vPitch *= k; moving = true
        }
        val k = 1f - exp(-6f * dt)
        if (abs(goalX - tx) + abs(goalY - ty) + abs(goalZ - tz) > 1e-4f) { tx += (goalX - tx) * k; ty += (goalY - ty) * k; tz += (goalZ - tz) * k; moving = true }
        if (goalDist > 0 && abs(goalDist - dist) > 1e-3f) { dist += (goalDist - dist) * k; moving = true }
        val yr = yaw * PI.toFloat() / 180f; val pr = pitch * PI.toFloat() / 180f
        eye[0] = tx + dist * cos(pr) * sin(yr); eye[1] = ty + dist * sin(pr); eye[2] = tz + dist * cos(pr) * cos(yr)
        view = Mat.lookAt(eye[0], eye[1], eye[2], tx, ty, tz, 0f, 1f, 0f)
        proj = Mat.perspective(fov, aspect, near, far)
        vp = Mat.mul(proj, view)
        return moving
    }
}

/** A screen-space label (px) produced by a scene each frame; drawn in Persian by the HUD. kind: 0 body, 1 marker, 2 constellation, 3 cardinal. */
class Label3D(val text: String, val x: Float, val y: Float, val color: Int, val size: Float = 12f, val kind: Int = 0)
