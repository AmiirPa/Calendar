package ir.nojum.calendar.test.f

import ir.nojum.calendar.gfx.data.Providers
import ir.nojum.calendar.gfx.ui.*
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** Renders the custom-drawn UI to PNGs (test phone: 1080×2340 px, ~412 dp wide). Usage: Preview <outDir> [script] */
object Preview {
    class Host(override val settings: Settings) : UiHost {
        var opened = ""
        override fun openScene(id: String) { opened = id }
        override fun toast(s: String) { println("toast: $s") }
    }

    @JvmStatic fun main(args: Array<String>) {
        val out = File(args.getOrElse(0) { "$NJ/test/F/out" }); out.mkdirs()
        val pxW = 1080; val pxH = 2340; val sc = pxW / 412f
        val kv = MemKV(); val host = Host(Settings(kv)); Ui.host = host
        val app = NojumApp(host)
        val fixed = System.currentTimeMillis(); var clock = fixed
        app.nowMs = { clock }
        val img = BufferedImage(pxW, pxH, BufferedImage.TYPE_INT_ARGB)
        fun g() = AwtG2(img, sc)
        fun frame(ms: Long) { var left = ms; while (left > 0) { val d = minOf(16L, left); Ui.now += d; Ui.dt = d / 1000f; val gg = g(); app.draw(gg); gg.g2.dispose(); left -= d } }
        fun shot(name: String) { val gg = g(); Measure.g = gg; app.draw(gg); gg.g2.dispose(); ImageIO.write(img, "png", File(out, "$name.png")); println("shot $name") }
        run { val gg = g(); Measure.g = gg; app.layout(412f, pxH / sc, 30f, 18f); gg.g2.dispose() }
        val script = args.getOrElse(1) { "wait 600;shot today;scroll 900;wait 900;shot today2;nav 1;wait 700;shot calendar;dialog;wait 600;shot datepicker;back;wait 500;nav 2;wait 700;shot astro;nav 3;wait 700;shot tools;nav 4;wait 700;shot settings;scroll 700;wait 900;shot settings2;preset 2;wait 600;shot theme_aurora;widget" }
        for (cmd in script.split(';').map { it.trim() }.filter { it.isNotEmpty() }) {
            val a = cmd.split(' ')
            when (a[0]) {
                "wait" -> frame(a[1].toLong())
                "shot" -> shot(a[1])
                "nav" -> { app.select(a[1].toInt()) }
                "scroll" -> { val d = a[1].toFloat(); val x = 200f; var y = 700f
                    app.touch(TouchEvent(Ev.DOWN, x, y, Ui.now)); for (i in 1..12) { frame(16); y -= d / 12; app.touch(TouchEvent(Ev.MOVE, x, y, Ui.now)) }; app.touch(TouchEvent(Ev.UP, x, y, Ui.now + 200)) }
                "tap" -> { val x = a[1].toFloat(); val y = a[2].toFloat(); app.touch(TouchEvent(Ev.DOWN, x, y, Ui.now)); frame(50); app.touch(TouchEvent(Ev.UP, x, y, Ui.now)); frame(100) }
                "dialog" -> CalendarScreen.datePicker(app)
                "back" -> app.back()
                "preset" -> { app.s.themePreset = a[1].toInt(); app.s.accent = 0; app.restyle() }
                "widget" -> {
                    val t = Providers.today.today(clock, 35.6892, 51.389)
                    val wi = BufferedImage((340 * sc).toInt(), (160 * sc).toInt(), BufferedImage.TYPE_INT_ARGB); val wg = AwtG2(wi, sc);
                    WidgetArt.dateWidget(wg, 340f, 160f, t); wg.g2.dispose(); ImageIO.write(wi, "png", File(out, "widget.png"))
                    val ii = BufferedImage(96, 96, BufferedImage.TYPE_INT_ARGB); val ig = AwtG2(ii, 1f); WidgetArt.dayIcon(ig, 96f, t.jalali.d); ig.g2.dispose(); ImageIO.write(ii, "png", File(out, "notif_icon.png"))
                    println("widget + icon; today=${t.jalali} wd=${t.weekday} sunrise=${t.sunrise} sunset=${t.sunset} moon=${t.moonIllum} ${t.moonPhaseName} sign=${t.moonSignFa}")
                }
            }
        }
        println("scene requested: ${host.opened}")
    }
}
