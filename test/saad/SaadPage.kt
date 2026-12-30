package ir.nojum.calendar.test.saad

import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.data.Real
import ir.nojum.calendar.test.f.AwtG2
import java.awt.image.BufferedImage

/** 13.2.1: headless render of the «سعد و نحس» page (saad122): verdict card, Moon-in-Scorpio card (both modes), month view + legend (texts drawn). Run: test/saad/run_page.sh */
object SaadPage {
    class Host(override val settings: Settings) : UiHost { override fun toast(s: String) {} }
    @JvmStatic fun main(a: Array<String>) {
        Real.install(); Real.warmUp()
        val mem = MemKV(); mem.put("place.name", "تهران"); mem.put("place.lat", 35.6892f); mem.put("place.lon", 51.3890f); mem.put("place.tz", "Asia/Tehran")
        val host = Host(Settings(mem)); Ui.host = host
        val clock = 1797791400000L
        val app = NojumApp(host); app.nowMs = { clock }
        val img = BufferedImage(412, 9000, BufferedImage.TYPE_INT_ARGB)
        fun frame(ms: Long) { var left = ms; while (left > 0) { val d = minOf(48L, left); Ui.now += d; Ui.dt = d / 1000f; val gg = AwtG2(img, 1f); app.draw(gg); gg.g2.dispose(); left -= d } }
        fun settle() { val t0 = System.currentTimeMillis(); while (Thread.activeCount() > 3 && System.currentTimeMillis() - t0 < 4000) Thread.sleep(30); frame(300) }
        fun texts(): List<String> { val gg = AwtG2(img, 1f); Measure.g = gg; AwtG2.Check.reset(); AwtG2.Check.on = true; app.draw(gg); gg.g2.dispose(); AwtG2.Check.on = false; return AwtG2.Check.texts.map { it.s } }
        run { val gg = AwtG2(img, 1f); Measure.g = gg; app.layout(412f, 9000f, 30f, 18f); gg.g2.dispose() }
        app.openFeature("saad122"); frame(400); settle(); settle()
        val t = texts(); var fails = 0
        fun need(s: String) { val ok = t.any { it.contains(s) }; if (!ok) fails++; println((if (ok) "  ok   " else "  FAIL ") + "page shows «$s»") }
        need("حکم امروز"); need("دلیل: "); need("منبع: "); need("قمر در عقرب"); need("برجی"); need("صورت فلکی"); need("ماه در یک نگاه"); need("عادی")
        val any = t.any { it == "سعد" || it == "نحس" || it == "عادی" }; if (!any) fails++; println((if (any) "  ok   " else "  FAIL ") + "verdict label drawn")
        a.getOrNull(0)?.let { javax.imageio.ImageIO.write(img.getSubimage(0, 0, 412, 3200), "png", java.io.File(it)) }
        println(if (fails == 0) "saad page: PASS" else "saad page: FAIL ($fails)"); System.exit(if (fails == 0) 0 else 1)
    }
}
