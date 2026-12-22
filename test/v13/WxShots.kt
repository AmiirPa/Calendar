package ir.nojum.calendar.test.v13

import ir.nojum.calendar.conv.OpenMeteo
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.feat.WxScene
import ir.nojum.calendar.test.f.AwtG2
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** v13.1.4 weather art renders: every condition × day/twilight/night scene at 360 dp, plus an icon sheet (dark + light) at 40/112 dp. */
object WxShots {
    @JvmStatic fun main(args: Array<String>) {
        val out = File(args.getOrElse(0) { "/workspace/work/Calendar_shots/weather2" }); out.mkdirs()
        val host = object : UiHost { override val settings = Settings(MemKV()) }; Ui.host = host
        val sc = 3f; val W = 360f
        val codes = listOf(0 to "clear", 1 to "mostly_clear", 2 to "partly", 3 to "overcast", 45 to "fog", 53 to "drizzle", 63 to "rain", 65 to "heavy_rain",
            81 to "showers", 73 to "snow", 67 to "sleet", 95 to "thunder", 99 to "hail")
        fun cur(code: Int, day: Boolean) = OpenMeteo.Current(0L, 12.0, 10.0, 60.0, day, 0.0, 0.0, 0.0, code, 46.0, 1015.0, 1000.0, 14.0, 200.0, 20.0, 2.0, 4.0, 10000.0)
        for ((mode, tw) in listOf("day" to 1f, "dusk" to .35f, "night" to 0f)) {
            val im = BufferedImage((W * sc).toInt(), (codes.size * 222 * sc).toInt(), BufferedImage.TYPE_INT_ARGB)
            val g = AwtG2(im, sc); Measure.g = g
            for ((i, p) in codes.withIndex()) { WxScene.forceCode = p.first; WxScene.forceDay = tw > 0f; WxScene.forceTwilight = tw
                Ui.now = 7_000L + i * 1300L
                g.save(); g.translate(0f, i * 222f); WxScene.paint(g, W, 210f, null, cur(p.first, tw > 0f)); g.text(p.second, 12f, 18f, 12f, -1, -1, 2); g.restore() }
            g.g2.dispose(); ImageIO.write(im, "png", File(out, "scene_$mode.png"))
        }
        WxScene.forceCode = null; WxScene.forceDay = null; WxScene.forceTwilight = null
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
