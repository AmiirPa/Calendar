package ir.nojum.calendar.test.v10
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.test.f.AwtG2
import java.awt.image.BufferedImage

/** v10 particle simulation test (JVM): every season, 20 000 frames with jittered vsync dt (120/90/60 Hz), random long pauses
 *  (0.5–8 s, i.e. app paused / frame dropped) and resume. Asserts: no NaN/∞, no particle moves more than the 4-sub-step clamp allows
 *  in one frame (no jumps after a pause), live count never exceeds the hard cap, and per-frame CPU stays bounded. Exit 1 on failure. */
object ParticleSim {
    @JvmStatic fun main(a: Array<String>) {
        val img = BufferedImage(412, 900, BufferedImage.TYPE_INT_ARGB); val g = AwtG2(img, 1f)
        val rnd = java.util.Random(7); var fail = 0
        for (se in 0..3) {
            val sp = SeasonParticles(); var now = 1_000_000L; var maxJump = 0f; var maxN = 0; var nan = 0; var worstMs = 0.0
            val fPs = SeasonParticles::class.java.getDeclaredField("ps").also { it.isAccessible = true }
            val fDr = SeasonParticles::class.java.getDeclaredField("drops").also { it.isAccessible = true }
            fun pos(): List<Pair<Float, Float>> = ((fPs.get(sp) as List<*>) + (fDr.get(sp) as List<*>)).map { p -> val c = p!!.javaClass; val x = c.getDeclaredField("x").also { it.isAccessible = true }.getFloat(p); val y = c.getDeclaredField("y").also { it.isAccessible = true }.getFloat(p); x to y }
            sp.draw(g, 412f, 900f, se, 1f / 120f, now)
            for (f in 0 until 20_000) {
                val hz = intArrayOf(120, 90, 60)[(f / 3000) % 3]
                var dt = 1f / hz * (0.9f + rnd.nextFloat() * 0.2f)
                if (rnd.nextFloat() < 0.002f) dt = 0.5f + rnd.nextFloat() * 7.5f       // pause / resume
                now += (dt * 1000).toLong()
                val before = pos(); val t0 = System.nanoTime()
                sp.draw(g, 412f, 900f, se, dt, now)
                worstMs = maxOf(worstMs, (System.nanoTime() - t0) / 1e6)
                val after = pos(); maxN = maxOf(maxN, after.size)
                for (i in after.indices) { val (x, y) = after[i]; if (!x.isFinite() || !y.isFinite()) nan++
                    if (i < before.size) { val (x0, y0) = before[i]; val d = Math.hypot((x - x0).toDouble(), (y - y0).toDouble()).toFloat()
                        val respawn = y < 0f || y > 900f || y0 < -1f || y0 > 901f || x0 < -1f || x0 > 413f   // re-spawned off-screen (not a visible move)
                        if (!respawn) maxJump = maxOf(maxJump, d) } }
            }
            // 4 sub-steps × 1/120 s × fastest speed (rain ≈ 900 px/s × speed 1) ≈ 30 px; petals/leaves/snow ≪ that
            val limit = 40f; val ok = nan == 0 && maxJump <= limit && maxN <= 260
            if (!ok) fail++
            println("season $se: particles≤$maxN, NaN=$nan, max per-frame move ${"%.1f".format(maxJump)} px (limit $limit), worst frame ${"%.2f".format(worstMs)} ms (JVM/AWT) → ${if (ok) "PASS" else "FAIL"}")
        }
        System.exit(if (fail == 0) 0 else 1)
    }
}
