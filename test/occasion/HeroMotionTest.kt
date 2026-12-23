package ir.nojum.calendar.test.occ

import ir.nojum.calendar.cal.*
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.occasion.*
import ir.nojum.calendar.test.f.AwtG2
import java.awt.image.BufferedImage

/**
 * v13.1.4 owner reports (1 Dey 1405): (1) the Yalda scene stayed on all day after Yalda; (2) the home hero was a still picture.
 *  A. Yalda cutoff at Tehran: 30 Azar 1405 13:00 → YALDA; 1 Dey 05:30 (before sunrise ≈ 07:10) → YALDA (variant 1);
 *     1 Dey 13:55 and 21:00 → DAILY; OccasionFx.tick switches at sunrise within the same day (no day change needed).
 *  B. Default settings (graphics-lite ON, motion level full, no touch for 60 s): drawing the hero keeps asking for frames
 *     (Ui.needHero) at ≤ 30 fps for 61 simulated seconds; battery saver lowers the rate (66 ms) but does not stop it;
 *     the phone's «remove animations» stops it.
 *  C. Every scene (24 occasion scenes + the daily landscape in several biomes / times of day) changes its pixels between two
 *     animation times, i.e. it really moves.
 * Exit 0 = PASS.
 */
object HeroMotionTest {
    var fails = 0
    fun chk(c: Boolean, m: String) { if (!c) { fails++; println("FAIL $m") } else println("ok   $m") }
    fun ms(y: Int, mo: Int, d: Int, h: Int, mi: Int) = java.time.ZonedDateTime.of(y, mo, d, h, mi, 0, 0, java.time.ZoneId.of("Asia/Tehran")).toInstant().toEpochMilli()

    @JvmStatic fun main(a: Array<String>) {
        // ---------------------------------------------------------------- A. Yalda cutoff
        OccMap.lat = 35.6892; OccMap.lon = 51.3890; OccMap.hijriMode = HijriMode.IRAN
        fun occAt(t: Long): Pair<Occ, Int> { val c = DayCtx(); OccMap.fill(c, t, 210); return c.occ to c.variant }
        val j1 = Jalali.fromJdn(CalMath.jdnOfMillis(ms(2026, 12, 21, 13, 0), 210)); chk(j1.month == 9 && j1.day == 30, "2026-12-21 is 30 Azar (${j1.month}/${j1.day})")
        chk(occAt(ms(2026, 12, 21, 13, 0)).first == Occ.YALDA, "30 Azar 13:00 → YALDA (${occAt(ms(2026, 12, 21, 13, 0))})")
        chk(occAt(ms(2026, 12, 21, 23, 30)).first == Occ.YALDA, "30 Azar 23:30 (Yalda night) → YALDA")
        chk(occAt(ms(2026, 12, 22, 5, 30)) == (Occ.YALDA to 1), "1 Dey 05:30 (before sunrise) → YALDA v1 (${occAt(ms(2026, 12, 22, 5, 30))})")
        chk(occAt(ms(2026, 12, 22, 13, 55)).first == Occ.DAILY, "1 Dey 13:55 → DAILY (${occAt(ms(2026, 12, 22, 13, 55))})")
        chk(occAt(ms(2026, 12, 22, 21, 0)).first == Occ.DAILY, "1 Dey 21:00 → DAILY")
        // same ctx across the morning: switches at sunrise without a day change
        run { val c = DayCtx(); var t = ms(2026, 12, 22, 6, 0); var switchedAt = -1L; var prev = Occ.YALDA
            while (t < ms(2026, 12, 22, 9, 0)) { OccMap.fill(c, t, 210); if (prev == Occ.YALDA && c.occ == Occ.DAILY) switchedAt = t; prev = c.occ; t += 60_000L }
            val z = java.time.Instant.ofEpochMilli(switchedAt).atZone(java.time.ZoneId.of("Asia/Tehran"))
            chk(switchedAt > 0 && z.hour == 7, "same DayCtx switches YALDA → DAILY at sunrise (${if (switchedAt > 0) "%02d:%02d".format(z.hour, z.minute) else "never"})") }
        // Chaharshanbe-Suri only on its Tuesday (1405: 26 Esfand = 2027-03-16), not on the Wednesday
        run { val tue = CalMath.jdnOfMillis(ms(2027, 3, 16, 20, 0), 210)
            chk(OccMap.occasionOf(tue) == Occ.CHAHARSHANBE_SURI && OccMap.occasionOf(tue + 1) != Occ.CHAHARSHANBE_SURI, "Chaharshanbe-Suri = the Tuesday only (${Jalali.fromJdn(tue).let { "${it.month}/${it.day}" }})") }

        // ---------------------------------------------------------------- B. hero keeps producing frames after 60 s idle
        val kv = MemKV(); Motion.configure(kv); OccasionFx.configure(kv)
        Ui.lite = true; Ui.saver = false; Ui.reduceMotion = false; OccasionFx.powerSave = false; OccasionFx.visible = true; OccasionFx.deviceTier = 2
        val img = BufferedImage(360, 200, BufferedImage.TYPE_INT_ARGB)
        fun simulate(secs: Int): Pair<Int, Long> {
            val t0 = ms(2026, 12, 22, 13, 55); Ui.lastTouch = t0; var now = t0; var frames = 0; var maxGap = 0L
            while (now - t0 < secs * 1000L) {
                Ui.now = now; Ui.needHero = false; OccasionFx.tick(now, 210, true)
                val g = AwtG2(img, 1f); if (OccasionFx.draw(g, 0f, 0f, 360f, 200f, Ui.sec(), 0f)) OccasionFx.requestFrame(); g.g2.dispose()
                if (!Ui.needHero) return frames to -1L
                val d = OccasionFx.frameIntervalMs; if (d <= 0L) return frames to -1L
                frames++; maxGap = maxOf(maxGap, d); now += d
            }
            return frames to maxGap
        }
        run { val (f, gap) = simulate(61); chk(gap in 1..34 && f >= 61 * 29, "default settings, no touch: hero still animating after 61 s ($f frames, every $gap ms ≤ 30 fps)") }
        run { Ui.saver = true; OccasionFx.powerSave = true; val (f, gap) = simulate(61); chk(gap in 34..100, "battery saver: lower rate, not frozen ($f frames, every $gap ms)"); Ui.saver = false; OccasionFx.powerSave = false }
        run { Ui.reduceMotion = true; chk(OccasionFx.frameIntervalMs == 0L, "«remove animations»: hero still frame"); Ui.reduceMotion = false }
        run { OccasionFx.visible = false; chk(OccasionFx.frameIntervalMs == 0L, "activity not visible: no frames"); OccasionFx.visible = true }

        // ---------------------------------------------------------------- C. every scene moves
        fun diff(s: OccScene, c: DayCtx): Double {
            val a1 = OccShots.render(s, c, 2.0f, 360, 240, 1f); val a2 = OccShots.render(s, c, 2.7f, 360, 240, 1f)
            var n = 0; for (y in 0 until a1.height) for (x in 0 until a1.width) { val p = a1.getRGB(x, y); val q = a2.getRGB(x, y)
                if (Math.abs((p shr 16 and 255) - (q shr 16 and 255)) + Math.abs((p shr 8 and 255) - (q shr 8 and 255)) + Math.abs((p and 255) - (q and 255)) > 12) n++ }
            return n * 100.0 / (a1.width * a1.height)
        }
        for ((name, o, v) in OccShots.SCENES) for (dark in listOf(true, false)) {
            val d = diff(OccasionFx.scene(o), OccShots.ctxFor(o, v, dark)); chk(d >= .05, "scene $name ${if (dark) "dark" else "light"} moves (%.2f%% of pixels change)".format(d)) }
        for (biome in 0..11) for (tod in listOf(0, 2)) { val c = OccShots.ctxFor(Occ.DAILY, 0, tod == 0, tod); c.biome = biome; c.motif = (biome * 3) % 35; c.jm = 1 + biome; c.doy = 1 + biome * 30
            val d = diff(OccasionFx.scene(Occ.DAILY), c); chk(d >= .05, "daily biome $biome ${if (tod == 0) "night" else "day"} moves (%.2f%%)".format(d)) }
        println(if (fails == 0) "HERO MOTION TEST PASS" else "HERO MOTION TEST: $fails failure(s)")
        System.exit(if (fails == 0) 0 else 1)
    }
}
