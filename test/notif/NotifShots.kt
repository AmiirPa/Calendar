package ir.nojum.calendar.test.notif
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.test.f.AwtG2
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** Renders the v8 notification designs (collapsed 64 dp + expanded ≤256 dp) at 3x for a 360-dp-wide shade, light and dark. */
object NotifShots {
    @JvmStatic fun main(a: Array<String>) {
        val out = File(a.getOrElse(0) { "/tmp/notif" }); out.mkdirs()
        val sc = 3f; val W = 344f
        val now = 1763560000000L
        val pr = listOf("FAJR" to "۰۵:۱۶", "SUNRISE" to "۰۶:۴۲", "DHUHR" to "۱۱:۴۹", "ASR" to "۱۴:۳۶", "SUNSET" to "۱۶:۵۶", "MAGHRIB" to "۱۷:۱۴", "ISHA" to "۱۸:۰۴", "MIDNIGHT" to "۲۳:۰۶")
        val ms = listOf(-9.0, -7.6, -2.5, 0.3, 2.6, 2.9, 3.8, 9.0).map { now + (it * 3600_000).toLong() }
        val d = NotifV8.Data("۲۸", "پنجشنبه · آبان ۱۴۰۵", "۹ جمادی‌الثانی ۱۴۴۸ · ۱۹ نوامبر ۲۰۲۶", false, .64f, false,
            pr.mapIndexed { i, (k, t) -> NotifV8.Prayer(k, NotifV8.SHORT[k]!!, t, ms[i]) }, now,
            listOf("روز جهانی فلسفه" to false, "روز جهانی مرد" to false, "سالروز آزادسازی سوسنگرد" to false),
            mapOf("moon" to "ماه در حوت · قمر در عقرب بعدی: ۱۴ آذر ساعت ۰۸:۰۵", "saad" to "امروز: سعد · ساعت خورشید (ممتزج) تا ۱۸:۱۸", "weather" to "تهران: ۸° نیمه‌ابری", "countdown" to "۱۲ روز تا تولد"),
            place = "تهران")
        val styles = (a.getOrNull(1) ?: "0,2,3,4,5,14,15,12").split(',').map { it.toInt() }
        val layouts = (a.getOrNull(2) ?: "0,1,2,3,4,5").split(',').map { it.toInt() }
        for (lay in layouts) for (dark in listOf(false, true)) {
            NotifV8.layout = lay
            val rows = styles.size; val cellH = 64f + 8f + 256f + 24f
            val img = BufferedImage(((W + 16) * sc).toInt(), ((rows * cellH + 8) * sc).toInt(), BufferedImage.TYPE_INT_ARGB)
            val g = AwtG2(img, sc); Measure.g = g
            g.rect(0f, 0f, W + 16, rows * cellH + 8, if (dark) 0xFF101012.toInt() else 0xFFE4E4EA.toInt())
            for ((i, st) in styles.withIndex()) {
                val s = NotifArt6.St(st, 0, 1f, 0xFF7C5CFF.toInt(), dark, false, false)
                val y = 8f + i * cellH
                g.save(); g.translate(8f, y); g.clipRRect(0f, 0f, W, 64f, 20f); NotifV8.collapsed(g, W, 64f, s, d, "۲ ساعت و ۳۰ دقیقه تا اذان ظهر"); g.restore()
                val (_, h) = NotifV8.plan(g, W, s, d)
                g.save(); g.translate(8f, y + 72f); g.clipRRect(0f, 0f, W, h, 20f); NotifV8.expanded(g, W, h, s, d); g.restore()
                g.text("style $st · layout $lay · h=${h.toInt()}dp", W, y + 72f + h + 10f, 10f, if (dark) -1 else 0xFF000000.toInt(), 1, 0)
            }
            g.g2.dispose()
            ImageIO.write(img, "png", File(out, "notif_L${lay}_${if (dark) "dark" else "light"}.png"))
        }
        println("done"); System.exit(0)
    }
}
