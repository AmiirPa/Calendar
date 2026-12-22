package njsky
import ir.nojum.calendar.gfx.data.*

/** JVM frame-work harness for the 3D sky / solar-system scenes (no GL): measures the per-frame CPU work of the scene's
 *  non-GL path (ephemeris, LST, label projection inputs) at real time and at time-lapse rates. Usage: test/v13/sky_perf.sh */
fun main() {
    if (System.getProperty("nj.assets") == null) System.setProperty("nj.assets", "assets")
    Real.install(); Real.warmUp()
    val t0 = 1_766_400_000_000L   // 2025-12-22 UTC
    fun bench(name: String, rateSimSecPerSec: Double, frames: Int = 300, f: (Long) -> Unit): DoubleArray {
        var sim = t0; val ns = LongArray(frames)
        for (i in 0 until frames) { val a = System.nanoTime(); f(sim); ns[i] = System.nanoTime() - a; sim += (rateSimSecPerSec * 1000 / 30).toLong() }
        val s = ns.sorted(); val med = s[frames / 2] / 1e6; val p95 = s[(frames * .95).toInt()] / 1e6; val mx = s.last() / 1e6
        println(String.format("%-38s rate=%10.0f  median=%7.3f ms  p95=%7.3f ms  max=%8.3f ms", name, rateSimSecPerSec, med, p95, mx)); return doubleArrayOf(med, p95, mx)
    }
    val res = LinkedHashMap<String, DoubleArray>()
    for (r in doubleArrayOf(1.0, 3600.0, 86400.0, 2629800.0)) {
        res["sky bodies+lst r=$r"] = bench("sky: bodies()+lst()", r) { t -> Providers.skyBodies.bodies(t); Providers.skyBodies.lst(t, 51.39) }
        res["solar helio r=$r"] = bench("solar: 8×helio", r) { t -> for (b in Body.values()) Providers.planets.helio(b, t) }
    }
    run { // the sky tab's background job (SkyData): planets rise/set, Moon rise/set, phases, 75-day events
        val obs = ir.nojum.calendar.astro.Observer(35.69, 51.39, 1200.0)
        fun tm(n: String, f: () -> Any?) { val a = System.nanoTime(); val r = try { f() } catch (t: Throwable) { t }; println(String.format("  SkyData %-22s %8.1f ms %s", n, (System.nanoTime() - a) / 1e6, if (r is Throwable) "THROWS " + r else "")) }
        val n0 = t0; val n1 = t0 + 86_400_000L
        tm("planets rise/set") { for (b in listOf(ir.nojum.calendar.astro.Body.MERCURY, ir.nojum.calendar.astro.Body.VENUS, ir.nojum.calendar.astro.Body.MARS, ir.nojum.calendar.astro.Body.JUPITER, ir.nojum.calendar.astro.Body.SATURN)) { ir.nojum.calendar.astro.RiseSet.inWindow(b, n0, n1, obs); ir.nojum.calendar.astro.RiseSet.horizontal(b, n0, obs, true) } }
        tm("moon rise/set") { ir.nojum.calendar.astro.RiseSet.of(ir.nojum.calendar.astro.Body.MOON, java.time.LocalDate.of(2025, 12, 22), java.time.ZoneId.of("Asia/Tehran"), obs) }
        tm("phases 36 d") { ir.nojum.calendar.astro.Lunar.phases(t0 - 2 * 86_400_000L, t0 + 34 * 86_400_000L) }
        tm("events 75 d") { ir.nojum.calendar.astro.Events121.generate(t0, t0 + 75 * 86_400_000L, obs, setOf(ir.nojum.calendar.astro.EvCat.SOLAR, ir.nojum.calendar.astro.EvCat.ECLIPSE, ir.nojum.calendar.astro.EvCat.METEOR, ir.nojum.calendar.astro.EvCat.LUNAR)) }
        tm("Lunar.info x4") { for (i in 0 until 4) ir.nojum.calendar.astro.Lunar.info(t0 + i * 7 * 86_400_000L) }
    }
    println("sky labels: ${Providers.sky.labels.size}, stars: ${Providers.sky.stars.size / 4}")
    val worst = res.values.maxOf { it[1] }
    val ok = worst <= 8.0
    println(if (ok) "SKY PERF OK (worst p95 ${"%.2f".format(worst)} ms ≤ 8 ms of a 33 ms frame)" else "SKY PERF FAIL (worst p95 ${"%.2f".format(worst)} ms)")
    if (!ok) System.exit(1)
}
