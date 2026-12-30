package ir.nojum.calendar.test.occ

import ir.nojum.calendar.cal.*
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.occasion.*
import ir.nojum.calendar.test.f.AwtG2
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/**
 * JVM harness for items #64 / #66: renders every occasion scene (light + dark, 360 dp wide, ×3 = 1080 px) and contact sheets
 * of consecutive days, plus a frame-time micro-benchmark. Usage: OccShots <outdir> [all|scene names…|days|bench]
 */
object OccShots {
    const val DP = 3f; const val SW = 360; const val SH = 240
    fun ctxFor(o: Occ, v: Int, dark: Boolean, tod: Int = if (dark) 0 else 2): DayCtx = DayCtx().also { c ->
        c.occ = o; c.variant = v; c.dark = dark; c.tod = tod; c.sunAlt = if (dark) -20f else 40f; c.light = if (dark) 0f else 1f
        c.moonIllum = .62f; c.waxing = true; c.moonU = .7f; c.moonAlt = 40f; c.sunU = .35f; c.jm = 1; c.jd = 1; c.doy = 1; c.seed = 1 }

    fun render(s: OccScene, c: DayCtx, t: Float, w: Int = SW, h: Int = SH, dp: Float = DP): BufferedImage {
        val img = BufferedImage((w * dp).toInt(), (h * dp).toInt(), BufferedImage.TYPE_INT_ARGB)
        val g = AwtG2(img, dp); OccasionFx.drawScene(g, s, c, 0f, 0f, w.toFloat(), h.toFloat(), t); g.g2.dispose(); return img
    }
    val SCENES = listOf(
        Triple("nowruz", Occ.NOWRUZ, 0), Triple("sizdah", Occ.SIZDAH, 0), Triple("suri", Occ.CHAHARSHANBE_SURI, 0), Triple("yalda", Occ.YALDA, 0),
        Triple("mehregan", Occ.MEHREGAN, 0), Triple("sepandarmazgan", Occ.SEPANDARMAZGAN, 0),
        Triple("muharram", Occ.MUHARRAM, 0), Triple("tasua", Occ.TASUA, 0), Triple("ashura", Occ.ASHURA, 0), Triple("mourning", Occ.MOURNING, 0),
        Triple("national_mourning", Occ.NATIONAL_MOURNING, 0), Triple("safar", Occ.SAFAR, 0), Triple("arbaeen", Occ.ARBAEEN, 0), Triple("arbaeen_walk", Occ.ARBAEEN, 1),
        Triple("fatemiyeh", Occ.FATEMIYEH, 1), Triple("ramadan", Occ.RAMADAN, 0), Triple("qadr", Occ.QADR, 1), Triple("eid_fitr", Occ.EID_FITR, 0),
        Triple("eid_adha", Occ.ARAFA_ADHA, 0), Triple("ghadir", Occ.GHADIR, 0), Triple("mabath", Occ.MABATH, 0), Triple("nimeh_shaban", Occ.NIMEH_SHABAN, 0),
        Triple("mawlid", Occ.MAWLID, 0), Triple("bahman22", Occ.BAHMAN22, 0), Triple("oil", Occ.OIL, 0))

    @JvmStatic fun main(a: Array<String>) {
        val out = File(a.getOrElse(0) { "${System.getenv("NJ_ROOT") ?: "."}/v12shots/occasion" }); out.mkdirs()
        val what = a.drop(1).ifEmpty { listOf("all") }
        OccasionFx.deviceTier = 2
        val t = (System.getenv("OCC_T") ?: "3.7").toFloat()
        for ((name, o, v) in SCENES) if ("all" in what || name in what) {
            for (dark in listOf(false, true)) { val c = ctxFor(o, v, dark); val s = OccasionFx.scene(o)
                ImageIO.write(render(s, c, t), "png", File(out, "${name}_${if (dark) "dark" else "light"}.png")) }
            println("scene $name ok")
        }
        if ("frames" in what) { val nm = System.getenv("OCC_SCENE") ?: "nowruz"; val (_, o, v) = SCENES.first { it.first == nm }
            for (i in 0 until 4) ImageIO.write(render(OccasionFx.scene(o), ctxFor(o, v, true), i * .5f), "png", File(out, "anim_${nm}_$i.png")) }
        if ("days" in what || "all" in what) days(out)
        if ("sheet" in what || "all" in what) sheet(out)
        if ("bench" in what || "all" in what) bench(out)
        if ("map" in what || "all" in what) { val sb = StringBuilder("# occasion scene per day, 1405-01-01 .. 1405-12-29 (IRAN hijri). Only non-DAILY days listed.\n")
            val j0 = Jalali.toJdn(1405, 1, 1); var daily = 0
            for (d in 0 until 365) { val jdn = j0 + d; val c = DayCtx(); val o = OccMap.occasionOf(jdn, c); val j = Jalali.fromJdn(jdn); val h = Hijri.fromJdn(jdn, OccMap.hijriMode)
                if (o == Occ.DAILY) daily++ else sb.append("${j.year}/${j.month}/${j.day}  hijri ${h.year}/${h.month}/${h.day}  ${o.name} v${c.variant}\n") }
            sb.append("# DAILY days: $daily\n"); File(out, "scene_map_1405.txt").writeText(sb.toString()); println("map ok") }
    }

    /** 30 consecutive days starting today (Tehran), real sun / moon at 17:30 local, + one day per Jalali month at 3 times. */
    fun days(out: File) { for ((tag, mins) in listOf("noon" to 12 * 60 + 30, "dusk" to 17 * 60, "night" to 21 * 60)) days(out, tag, mins) }
    fun days(out: File, tag: String, mins: Int) {
        val off = 210; val start = CalMath.jdnOfMillis(System.currentTimeMillis(), off)
        val cols = 5; val rows = 6; val w = 360; val h = 240; val dp = 1f
        val sheet = BufferedImage(cols * w * 2 / 2 * 1, rows * (h + 26), BufferedImage.TYPE_INT_ARGB)
        val sg = sheet.createGraphics(); sg.color = java.awt.Color(20, 20, 26); sg.fillRect(0, 0, sheet.width, sheet.height)
        val font = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, File("${System.getenv("NJ_ROOT") ?: "."}/assets/fonts/Vazirmatn-Regular.ttf")).deriveFont(15f)
        sg.font = font; sg.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING, java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        val log = StringBuilder()
        for (i in 0 until 30) { val jdn = start + i
            val ms = CalMath.millisOfJdnMidnight(jdn, off) + mins * 60000L
            val c = DayCtx(); c.dark = OccMap.run { false }; OccMap.fill(c, ms, off); c.dark = c.light < .5f
            val s = OccasionFx.scene(c.occ)
            val img = render(s, c, 2f + i * .37f, w, h, 2f)
            val x = (i % cols) * w; val y = (i / cols) * (h + 26)
            sg.drawImage(img, x, y, w, h, null)
            val j = Jalali.fromJdn(jdn); sg.color = java.awt.Color(230, 230, 236)
            val label = "${j.day} ${Fa.months[j.month - 1]} · ${if (c.occ == Occ.DAILY) "روزانه/" + DailyScene.motifName(c.motif) else c.occ.fa}"
            sg.drawString(label, x + 8, y + h + 18)
            log.append("$jdn $c\n")
        }
        sg.dispose(); ImageIO.write(sheet, "png", File(out, "days30_${tag}_sheet.png")); File(out, "days30_${tag}_ctx.txt").writeText(log.toString())
        println("days ok")
    }
    /** contact sheet of all occasion scenes (dark row + light row thumbnails). */
    fun sheet(out: File) {
        val cols = 5; val w = 360; val h = 240; val n = SCENES.size; val rows = (n + cols - 1) / cols
        for (dark in listOf(true, false)) {
            val sheet = BufferedImage(cols * w, rows * (h + 26), BufferedImage.TYPE_INT_ARGB); val sg = sheet.createGraphics()
            sg.color = java.awt.Color(20, 20, 26); sg.fillRect(0, 0, sheet.width, sheet.height); sg.color = java.awt.Color(230, 230, 236); sg.font = java.awt.Font("Dialog", 0, 15)
            for ((i, sc) in SCENES.withIndex()) { val (name, o, v) = sc; val img = render(OccasionFx.scene(o), ctxFor(o, v, dark), 3.7f, w, h, 2f)
                val x = (i % cols) * w; val y = (i / cols) * (h + 26); sg.drawImage(img, x, y, w, h, null); sg.drawString(name, x + 8, y + h + 18) }
            sg.dispose(); ImageIO.write(sheet, "png", File(out, "occasions_sheet_${if (dark) "dark" else "light"}.png"))
        }
        // 12 months, one day each (the 7th), at morning / dusk / night
        val w2 = 360; val h2 = 240; val sheet = BufferedImage(3 * w2, 12 * (h2 + 26), BufferedImage.TYPE_INT_ARGB); val sg = sheet.createGraphics()
        sg.color = java.awt.Color(20, 20, 26); sg.fillRect(0, 0, sheet.width, sheet.height); sg.color = java.awt.Color(230, 230, 236)
        sg.font = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, File("${System.getenv("NJ_ROOT") ?: "."}/assets/fonts/Vazirmatn-Regular.ttf")).deriveFont(15f)
        val off = 210
        for (m in 1..12) { val jdn = Jalali.toJdn(1405, m, 7)
            for ((k, hm) in listOf(9 * 60, 0, 22 * 60).withIndex()) {
                val c = DayCtx(); val ms0 = CalMath.millisOfJdnMidnight(jdn, off)
                // dusk = 10 min after the real sunset (search the evening for the altitude crossing)
                var ms = ms0 + hm * 60000L
                if (k == 1) { var mm = 15 * 60; while (mm < 21 * 60) { val tt = ms0 + mm * 60000L; if (SolarCalc.altitude(CalMath.millisToJd(tt), OccMap.lat, OccMap.lon) < -2) break; mm += 5 }; ms = ms0 + mm * 60000L }
                OccMap.fill(c, ms, off); c.dark = c.light < .5f; c.occ = Occ.DAILY
                val img = render(OccasionFx.scene(Occ.DAILY), c, 4f + m, w2, h2, 2f)
                sg.drawImage(img, k * w2, (m - 1) * (h2 + 26), w2, h2, null)
                sg.drawString("7 ${Fa.months[m - 1]} · ${listOf("صبح", "غروب", "شب")[k]} · ${DailyScene.motifName(c.motif)} · ${DailyScene.biomeName(c.biome)}", k * w2 + 8, (m - 1) * (h2 + 26) + h2 + 18)
            } }
        sg.dispose(); ImageIO.write(sheet, "png", File(out, "months12_sheet.png"))
        println("sheets ok")
    }

    /** frame-time micro-benchmark: N frames per scene, steady-state (after warm-up), java2d software raster at 1080 px. */
    fun bench(out: File) {
        val sb = StringBuilder("# Occasion scenes — JVM frame-time micro-benchmark (java.awt software raster, 360x240 dp @3x = 1080x720 px)\n")
        sb.append("# columns: scene, tier, mean ms, p95 ms, allocated bytes/frame (ThreadMXBean)\n")
        val mx = java.lang.management.ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
        val img = BufferedImage(1080, 720, BufferedImage.TYPE_INT_ARGB)
        val all = SCENES + Triple("daily", Occ.DAILY, 0)
        for (tier in listOf(2, 0)) { OccasionFx.qualityPref = tier
            for ((name, o, v) in all) { val s = OccasionFx.scene(o); val c = ctxFor(o, v, true); c.motif = 27; c.biome = 9
                val g = AwtG2(img, 3f)
                for (i in 0 until 30) OccasionFx.drawScene(g, s, c, 0f, 0f, 360f, 240f, i / 60f)
                val n = 120; val ts = LongArray(n); val a0 = mx.getThreadAllocatedBytes(Thread.currentThread().id)
                for (i in 0 until n) { val t0 = System.nanoTime(); OccasionFx.drawScene(g, s, c, 0f, 0f, 360f, 240f, 1f + i / 60f); ts[i] = System.nanoTime() - t0 }
                val a1 = mx.getThreadAllocatedBytes(Thread.currentThread().id)
                ts.sort(); val mean = ts.average() / 1e6; val p95 = ts[(n * .95).toInt()] / 1e6
                sb.append(String.format("%-18s t%d %7.2f %7.2f %9d\n", name, tier, mean, p95, (a1 - a0) / n))
            } }
        OccasionFx.qualityPref = -1
        sb.append("# note: java2d software AA is ~5-15x slower than Android's hardware canvas; use these numbers relatively (scene vs scene, tier 2 vs 0).\n")
        sb.append("# allocated bytes include java.awt's own per-primitive allocation (Shape/Paint objects) — the Kotlin scene code itself allocates nothing per frame.\n")
        File(out, "bench_frametime.txt").writeText(sb.toString()); println(sb)
    }
}
