package ir.nojum.calendar.test.v13

import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.test.f.AwtG2
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** Weather icon sheet (dark + light) at 40/112 dp. (The animated weather scene was removed in the minimal pass.) */
object WxShots {
    @JvmStatic fun main(args: Array<String>) {
        val out = File(args.getOrElse(0) { (System.getenv("NJ_SHOTS") ?: (System.getProperty("java.io.tmpdir") + "/nojum_shots")) + "/weather2" }); out.mkdirs()
        val host = object : UiHost { override val settings = Settings(MemKV()) }; Ui.host = host
        val sc = 3f
        for (dark in listOf(true, false)) {
            val keys = WxArt.ALL; val cell = 120f; val cols = 4; val rows = (keys.size * 2 + cols - 1) / cols
            val im = BufferedImage((cols * cell * sc).toInt(), (rows * cell * sc).toInt(), BufferedImage.TYPE_INT_ARGB)
            val g = AwtG2(im, sc); Measure.g = g
            g.rect(0f, 0f, cols * cell, rows * cell, if (dark) 0xFF1B1E26.toInt() else 0xFFF4F6FA.toInt())
            var n = 0
            for (night in listOf(false, true)) for (k in keys) { val x = (n % cols) * cell; val y = (n / cols) * cell
                WxArt.icon(g, k, x + cell / 2, y + 52f, 76f, night, dark); WxArt.icon(g, k, x + 22f, y + 100f, 40f, night, dark)
                g.text(k + if (night) " ☾" else "", x + cell - 6f, y + 104f, 10f, if (dark) -1 else 0xFF222222.toInt(), 1, 1); n++ }
            g.g2.dispose(); ImageIO.write(im, "png", File(out, "icons_${if (dark) "dark" else "light"}.png"))
        }
        println("wx shots -> $out"); System.exit(0)
    }
}
