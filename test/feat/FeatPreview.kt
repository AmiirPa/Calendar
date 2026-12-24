package ir.nojum.calendar.test.feat

import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.feat.*
import ir.nojum.calendar.test.f.AwtG2
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/**
 * Renders feature pages full-screen the way the shell shows them (starfield, back header, scrolling column) to PNGs.
 * Usage: FeatPreview <outDir> "<page>[:script];<page>..."  script cmds separated by ',': wait N | shot NAME | scroll DY | tap X Y | key TEXT | close
 */
object FeatPreview {
    class Host(override val settings: Settings) : UiHost { override fun toast(s: String) { println("toast: $s") } }

    @JvmStatic fun main(args: Array<String>) {
        val out = File(args.getOrElse(0) { (System.getenv("NJ_ROOT") ?: ".") + "/test/feat/out" }); out.mkdirs()
        val pxW = 1080; val pxH = 2400; val sc = pxW / 412f; val W = 412f; val H = pxH / sc
        val host = Host(Settings(MemKV())); Ui.host = host
        val app = NojumApp(host)
        if (System.getenv("REAL_NET") == null) FNet.override = FakeNet
        val img = BufferedImage(pxW, pxH, BufferedImage.TYPE_INT_ARGB)
        var dialog: Dialog? = null
        Feat.dialog = { _, d -> d.onClosed = { if (dialog === d) dialog = null }; d.w = W; d.h = H; d.measure(W); dialog = d }
        val top = 30f + 60f
        for (spec in args.getOrElse(1) { FeatureIndex.all.joinToString(";") { it.id } }.split(';').filter { it.isNotBlank() }) {
            val id = spec.substringBefore(':'); val script = spec.substringAfter(':', "wait 300,shot $id")
            val f = FeatureIndex.byId(id)
            if (f == null) { println("no feature $id"); continue }
            dialog = null
            val g0 = AwtG2(img, sc); Measure.g = g0
            val t0 = System.nanoTime()
            val sv = ScrollView(Column(f.build(app), gap = 14f, pad = 16f, padTop = 8f, padBottom = 8f), topInset = top, bottomInset = 24f)
            sv.viewportH = H; sv.measure(W); g0.g2.dispose()
            println("$id build ${(System.nanoTime() - t0) / 1_000_000} ms")
            Feat.relayout = { sv.measure(W) }
            val root = object : Node() { override val kids: List<Node> get() = listOfNotNull(dialog ?: sv); override fun draw(g: G2) {} }
            root.w = W; root.h = H
            val router = TouchRouter { root }
            fun drawAll(): AwtG2 {
                val g = AwtG2(img, sc); Measure.g = g
                g.rect(0f, 0f, W, H, 0xFF000000.toInt()); app.bg.draw(g, W, H, sv.pos)
                sv.draw(g)
                g.gradRRect(0f, 0f, W, top + 10f, 0f, 0f, 0f, 0f, top + 10f, intArrayOf(0xF2000000.toInt(), 0xCC000000.toInt(), 0x00000000), floatArrayOf(0f, .7f, 1f))
                g.rrect(16f, 38f, 44f, 44f, 22f, 0x1AFFFFFF); Icons.draw(g, "back", 38f, 60f, 22f, Theme.TEXT, 2f)
                g.glowText(f.title, W - 18f, 60f, 21f, Theme.TEXT, C.a(Theme.accent, .5f), 10f, 1, 2)
                dialog?.draw(g)
                return g
            }
            fun frame(ms: Long) { var left = ms; while (left > 0) { val d = minOf(16L, left); Ui.now += d; Ui.dt = d / 1000f; drawAll().g2.dispose(); left -= d } }
            fun settle() { var n = 0; while (Feat.running > 0 && n < 600) { Thread.sleep(50); frame(16); n++ }; frame(64) }
            for (cmd in script.split(',').map { it.trim() }.filter { it.isNotEmpty() }) {
                val a = cmd.split(' ')
                when (a[0]) {
                    "wait" -> { settle(); frame(a[1].toLong()) }
                    "shot" -> { settle(); val g = drawAll(); g.g2.dispose(); ImageIO.write(img, "png", File(out, "${a[1]}.png")); println("shot ${a[1]}  contentH=${sv.content.h}") }
                    "scroll" -> { sv.pos = (sv.pos + a[1].toFloat()).coerceIn(0f, maxOf(0f, sv.content.h + top + 24f - H)); frame(32) }
                    "top" -> { sv.pos = 0f; frame(16) }
                    "tap" -> { val x = a[1].toFloat(); val y = a[2].toFloat(); router.dispatch(TouchEvent(Ev.DOWN, x, y, Ui.now)); frame(40); router.dispatch(TouchEvent(Ev.UP, x, y, Ui.now)); frame(80) }
                    "type" -> { val kb = findKb(dialog); val tx = cmd.substringAfter(' ')
                        if (kb != null) { val buf = kb.buf; buf.append(tx); kb.onChange() }; frame(50) }
                    "close" -> { dialog?.let { it.dismiss(); frame(500) }; dialog = null; frame(32) }
                }
            }
        }
        System.exit(0)
    }

    private fun findKb(n: Node?): Keyboard? {
        if (n == null) return null
        if (n is Keyboard) return n
        for (k in n.kids) findKb(k)?.let { return it }
        return null
    }
}
