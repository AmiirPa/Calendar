package ir.nojum.calendar.test.app
import ir.nojum.calendar.gfx.data.*
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.feat.FeatureIndex
import ir.nojum.calendar.test.f.AwtG2
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** Renders sections + every registered feature page with REAL providers. Usage: PreviewApp <outDir> [script] */
object PreviewApp {
    class Host(override val settings: Settings) : UiHost { override fun toast(s: String) { println("toast: $s") }; override fun openScene(id: String) { println("scene $id") } }
    @JvmStatic fun main(args: Array<String>) {
        val out = File(args.getOrElse(0) { (System.getenv("NJ_ROOT") ?: ".") + "/test/app/out" }); out.mkdirs()
        if (System.getProperty("placeholder") == null) { Real.install(); Real.warmUp() }
        val pxW = 1080; val pxH = 2340; val sc = pxW / 412f
        val host = Host(Settings(MemKV())); Ui.host = host
        val app = NojumApp(host); app.onError = { m, t -> println("ERROR $m: $t"); t.printStackTrace() }
        val img = BufferedImage(pxW, pxH, BufferedImage.TYPE_INT_ARGB)
        fun g() = AwtG2(img, sc)
        fun frame(ms: Long) { var left = ms; while (left > 0) { val d = minOf(16L, left); Ui.now += d; Ui.dt = d / 1000f; val gg = g(); app.draw(gg); gg.g2.dispose(); left -= d } }
        fun shot(name: String) { val gg = g(); Measure.g = gg; app.draw(gg); gg.g2.dispose(); ImageIO.write(img, "png", File(out, "$name.png")); println("shot $name") }
        run { val gg = g(); Measure.g = gg; app.layout(412f, pxH / sc, 30f, 18f); gg.g2.dispose() }
        val ids = FeatureIndex.all.map { it.id }
        val def = "wait 600;shot today;nav 1;wait 700;shot calendar;nav 2;wait 700;shot astro;nav 3;wait 700;shot tools;nav 4;wait 700;shot settings;nav 3;wait 300;" +
            ids.joinToString(";") { "feat $it;wait 1500;shot feat_$it;back;wait 600" } + ";feat nonexistent;wait 300;shot tools_after"
        for (cmd in args.getOrElse(1) { "" }.ifEmpty { def }.split(';').map { it.trim() }.filter { it.isNotEmpty() }) {
            val a = cmd.split(' ')
            try { when (a[0]) {
                "wait" -> frame(a[1].toLong())
                "shot" -> shot(a[1])
                "nav" -> app.select(a[1].toInt())
                "feat" -> { app.openFeature(a[1]); println("opened ${a[1]} → ${app.currentFeature}") }
                "scroll" -> { val d = a[1].toFloat(); var y = 750f; app.touch(TouchEvent(Ev.DOWN, 200f, y, Ui.now)); for (i in 1..12) { frame(16); y -= d / 12; app.touch(TouchEvent(Ev.MOVE, 200f, y, Ui.now)) }; app.touch(TouchEvent(Ev.UP, 200f, y, Ui.now + 300)); frame(900) }
                "back" -> println("back=" + app.back())
                "set" -> { val c = Class.forName("ir.nojum.calendar.gfx.ui.feat." + a[1]); val inst = c.getField("INSTANCE").get(null); val m = c.methods.first { it.name == "set" + a[2].replaceFirstChar { ch -> ch.uppercase() } }
                    m.invoke(inst, if (m.parameterTypes[0] == Int::class.javaPrimitiveType) a[3].toInt() else a[3]) }
                "shotall" -> { for (k in 0 until a[2].toInt()) { shot(a[1] + "_" + k); val d = 1700f; var y = 780f; app.touch(TouchEvent(Ev.DOWN, 200f, y, Ui.now)); for (i in 1..20) { frame(16); y -= 34f; app.touch(TouchEvent(Ev.MOVE, 200f, y, Ui.now)) }; app.touch(TouchEvent(Ev.UP, 200f, y, Ui.now + 300)); frame(400) } }
                "tap" -> { val x = a[1].toFloat(); val y = a[2].toFloat(); app.touch(TouchEvent(Ev.DOWN, x, y, Ui.now)); frame(50); app.touch(TouchEvent(Ev.UP, x, y, Ui.now)); frame(100) }
                "scene2d" -> { val s2 = Scene2D(a[1], host.settings) {}; val gg = g(); Measure.g = gg; s2.layout(412f, pxH / sc, 30f, 18f); s2.draw(gg); gg.g2.dispose(); ImageIO.write(img, "png", File(out, "scene2d_${a[1]}.png")); println("shot scene2d_${a[1]}") }
            } } catch (t: Throwable) { println("CMD FAIL $cmd: $t"); t.printStackTrace() }
        }
        println("realError=${Real.lastError}")
    }
}
