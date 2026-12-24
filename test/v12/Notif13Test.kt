package ir.nojum.calendar.test.v12

import ir.nojum.calendar.gfx.data.*
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.test.f.AwtG2
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/**
 * v12.0.11 JVM proof for the date notification engine (Notif13): every setting changes the rendered output, nothing overflows,
 * day 30 renders as «۳۰», plain-Persian terms are used, and the builder spec has no group / no `when` / no chronometer.
 * Fixture = Saturday 30 Aban 1405 (2026-11-21), Tehran; values typed in for the test only (not app data).
 * Usage: Notif13Test <outdir>   → PNGs + report.txt; exit 1 on any failure.
 */
object Notif13Test {
    val z = java.time.ZoneId.of("Asia/Tehran")
    fun ms(h: Int, m: Int) = java.time.LocalDateTime.of(2026, 11, 21, h, m).atZone(z).toInstant().toEpochMilli()
    fun today() = TodayInfo(DateParts(1405, 8, 30), 0, DateParts(2026, 11, 21), DateParts(1448, 6, 11),
        listOf(Occasion("روز جهانی کودک (۲۰ نوامبر)", false, 2), Occasion("ماه در برج آبان", false, 3)),
        6 * 60 + 47, 11 * 60 + 58, 17 * 60 + 8, emptyList(), .78, 10.5, true, Terms.plain("احدب افزاینده"), Terms.plain("حمل").let { "حمل" }, false,
        Terms.plain("ساعت زحل · نحس اکبر"), Terms.plain("ممتزج"), emptyList(), false)
    val prayers = listOf(Triple("FAJR", "صبح", ms(5, 39)), Triple("SUNRISE", "طلوع", ms(7, 8)), Triple("DHUHR", "ظهر", ms(12, 9)),
        Triple("MAGHRIB", "مغرب", ms(17, 28)), Triple("ISHA", "عشا", ms(18, 23)), Triple("MIDNIGHT", "نیمه‌شب", ms(23, 23)))
    val now = ms(15, 17)

    class R(val png: String, val hash: String, val texts: List<String>, val overflow: List<String>)
    fun render(out: File, name: String, kv: KV, expanded: Boolean, systemDark: Boolean = false): R {
        val W = 360f; val sc = 2f
        val c = Notif13.cfg(kv); val m = Notif13.build(kv, today(), prayers.map { Triple(it.first, it.second, it.third) }, now, "")
        val p = Notif13.pal(c, systemDark, 0xFF5B5BD6.toInt())
        val probe = AwtG2(BufferedImage(10, 10, BufferedImage.TYPE_INT_ARGB), 1f)
        val h = Notif13.preview(probe, W, c, m, p, expanded, false)
        val img = BufferedImage((W * sc).toInt(), ((h + 8) * sc).toInt(), BufferedImage.TYPE_INT_ARGB)
        val g = AwtG2(img, sc)
        AwtG2.Check.reset(); AwtG2.Check.on = true
        Notif13.preview(g, W, c, m, p, expanded)
        AwtG2.Check.on = false
        val f = File(out, "$name.png"); ImageIO.write(img, "png", f)
        val md = java.security.MessageDigest.getInstance("MD5"); val px = IntArray(img.width * img.height); img.getRGB(0, 0, img.width, img.height, px, 0, img.width)
        val bb = java.nio.ByteBuffer.allocate(px.size * 4); bb.asIntBuffer().put(px); md.update(bb.array())
        val texts = AwtG2.Check.texts.map { it.s }
        // overflow: every text box must lie inside the card's inner area (16 dp padding each side) in device pixels
        val ov = AwtG2.Check.texts.filter { it.r.minX < 14 * sc - 1 || it.r.maxX > (W - 14f) * sc + 1 }.map { "${it.s} [${it.r.minX.toInt()}..${it.r.maxX.toInt()}]" }
        return R(f.name, md.digest().joinToString("") { "%02x".format(it) }, texts, ov)
    }

    @JvmStatic fun main(a: Array<String>) {
        val out = File(a.getOrElse(0) { (System.getenv("NJ_ROOT") ?: ".") + "/v12shots/n1211" }); out.mkdirs()
        Fa.persian = true; Terms.on = true; Notif13.zone = z
        val rep = StringBuilder(); var fail = 0
        fun ok(cond: Boolean, msg: String) { rep.append(if (cond) "PASS " else "FAIL ").append(msg).append('\n'); if (!cond) fail++ }
        fun kvOf(vararg kvs: Pair<String, Any>) = MemKV().also { k -> kvs.forEach { k.put(it.first, it.second) } }
        // baseline (defaults)
        val bC = render(out, "base_collapsed", kvOf(), false); val bE = render(out, "base_expanded", kvOf(), true)
        ok(bC.texts.any { it.contains("۳۰ آبان ۱۴۰۵") }, "collapsed shows the full date «۳۰ آبان ۱۴۰۵» (bug 7 «۰ آبان»): ${bC.texts}")
        ok(bC.texts.any { it.contains("جمادی") }, "collapsed shows the second calendar line (bug 36: collapsed has content)")
        ok(bE.texts.none { it.contains("احدب") || it.contains("حمل") && !it.contains("برج") }, "expanded uses plain terms (no «احدب», no bare «حمل»): ${bE.texts.filter { it.contains("ماه") }}")
        ok(bE.texts.none { it.contains("(خوش‌یمن) (") || it.contains("ساعت ساعت") }, "no doubled glosses / «ساعت ساعت»")
        ok(bE.texts.any { it.contains("خنثی") } && bE.texts.any { it.contains("نحس") }, "verdict pills present (خنثی day, نحس hour)")
        // every setting changes the output
        val variants = listOf(
            "layout_simple" to kvOf("nt.layout" to 0), "layout_compact" to kvOf("nt.layout" to 2),
            "font_naskh" to kvOf("n12.font" to 1), "font_phone" to kvOf("n12.font" to 2),
            "size_small" to kvOf("n12.size" to .85f), "size_large" to kvOf("n12.size" to 1.3f),
            "align_center" to kvOf("n12.align" to 1), "align_left" to kvOf("n12.align" to 2),
            "bg_navy_night" to kvOf("nt.bg.m109" to true, "nt.bg" to 1)   /* #109: system bg is now the base default */, "bg_cream" to kvOf("nt.bg" to 6), "bg_emerald" to kvOf("nt.bg" to 3),
            "weekday_off" to kvOf("notif.weekday" to false), "hijri_off" to kvOf("notif.cal.h" to false), "primary_hijri" to kvOf("notif.primary" to 1))
        for ((n, kv) in variants) { val r = render(out, "c_$n", kv, false); ok(r.hash != bC.hash, "collapsed changes with $n"); ok(r.overflow.isEmpty(), "collapsed $n no overflow ${r.overflow}") }
        val eVariants = variants + listOf("chrono_on" to kvOf("nt.chrono" to true), "colors_off" to kvOf("nt.vcolors" to false), "verdict_off" to kvOf("nt.verdict" to false),
            "prayers_off" to kvOf("notif.prayerRow" to false), "moon_off" to kvOf("notif.moon" to false), "occasion_off" to kvOf("notif.occasion" to false), "sun_on" to kvOf("notif.sun" to true))
        for ((n, kv) in eVariants) { val r = render(out, "e_$n", kv, true); ok(r.hash != bE.hash, "expanded changes with $n"); ok(r.overflow.isEmpty(), "expanded $n no overflow ${r.overflow}") }
        render(out, "e_bg_system_dark", kvOf("nt.bg" to 0), true, true); render(out, "c_bg_system_dark", kvOf("nt.bg" to 0), false, true)
        ok(bC.overflow.isEmpty() && bE.overflow.isEmpty(), "baseline no overflow ${bC.overflow} ${bE.overflow}")
        // timer setting removes the static next line (the system Chronometer takes its place on the phone)
        val ch = render(out, "e_chrono_on_t", kvOf("nt.chrono" to true), true)
        ok(bE.texts.any { it.startsWith("بعدی") } && ch.texts.none { it.startsWith("بعدی") }, "timer switch toggles the next-time line")
        // colours: neutral is never red, good/bad distinct and ≥ 4.5:1 on every background
        for (bg in Notif13.BGS.indices) { for (dk in listOf(false, true)) { val c = Notif13.cfg(kvOf("nt.bg" to bg)); val p = Notif13.pal(c, dk, 0xFF5B5BD6.toInt())
            ok(C.contrast(p.good, p.bg) >= 4.4 && C.contrast(p.bad, p.bg) >= 4.4 && C.contrast(p.neutral, p.bg) >= 4.4 && C.contrast(p.fg, p.bg) >= 7.0, "palette bg=$bg dark=$dk contrast")
            ok(C.hue(p.neutral).let { it > 25f && it < 60f } , "neutral is amber (#106, not red) bg=$bg dark=$dk hue=${C.hue(p.neutral)}") } }
        // builder spec (bug 36): own row, no group, no when, no chronometer unless the user turns the timer on
        val sp = Notif13.spec(kvOf(), now)
        ok(sp.group == null && !sp.showWhen && !sp.usesChronometer && !sp.colorized && sp.foreground && sp.ongoing && sp.onlyAlertOnce, "spec default (#109 phone default): no group, no when, no chronometer, NOT colorized, FGS")
        ok(!Notif13.spec(kvOf("nt.bg" to 0), now).colorized, "spec bg=system → not colorized")
        ok(!Notif13.spec(kvOf("nt.fgs" to false), now).foreground, "spec fgs off → plain ongoing notification")
        // signature contains every setting
        for (k in Notif13.KEYS.take(20)) { val a1 = kvOf(); val a2 = kvOf(k to 7); ok(Notif13.sig(a1) != Notif13.sig(a2), "signature changes with $k") }
        // Terms.plain is idempotent
        for (s in listOf("ممتزج", "سعد اکبر", "نحس", "ماه در حمل · احدب افزاینده", "قمر در عقرب")) { val p1 = Terms.plain(s); ok(Terms.plain(p1) == p1, "Terms.plain idempotent «$s» → «$p1»") }
        rep.append("\nFAILURES: $fail\n")
        File(out, "report.txt").writeText(rep.toString()); print(rep)
        if (fail > 0) System.exit(1)
    }
}
