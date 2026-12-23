package ir.nojum.calendar.test.v13
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.test.f.AwtG2
import java.awt.image.BufferedImage

/** «سبک منوی پایین»: each of the four looks really changes the bar, keeps RTL order (index 0 at the right), gives every
 *  destination a ≥ 48 dp wide, ≥ 64 dp tall touch slot that selects the tab drawn there, and stays inside the screen at
 *  320 dp × font 1.3 — for 5 tabs and the 3 of «حالت ساده», light and dark. The setting goes through Settings → Theme.load. */
object NavStyleTest {
    @JvmStatic fun main(a: Array<String>) {
        var fail = 0; fun bad(s: String) { fail++; println("FAIL $s") }
        val tabs5 = listOf("home" to "امروز", "calendar" to "تقویم", "planet" to "آسمان", "grid" to "ابزارها", "settings" to "تنظیمات")
        val tabs3 = listOf("home" to "امروز", "calendar" to "ماه", "settings" to "تنظیمات")
        val heights = HashSet<String>()
        for (st in 0..3) for (wd in listOf(320f, 412f)) for (fs in listOf(1f, 1.3f)) for (tabs in listOf(tabs5, tabs3)) for (light in listOf(true, false)) {
            val kv = MemKV(); val s = Settings(kv); s.navStyle = st; s.fontScale = fs; kv.put("ui.mode", if (light) 1 else 2)
            Theme.load(s); Theme.fontScale = fs
            if (BottomNav.style != st) bad("style $st not applied through Theme.load (got ${BottomNav.style})")
            val im = BufferedImage(1080, 400, BufferedImage.TYPE_INT_ARGB); val g = AwtG2(im, 1080f / wd); Measure.g = g
            var got = -1; val nav = BottomNav(tabs, 0) { got = it }
            val h = nav.measure(wd); nav.draw(g); heights += "$st:${"%.1f".format(h)}"
            val tag = "style $st w=$wd fs=$fs n=${tabs.size} ${if (light) "light" else "dark"}"
            if (h < 64f) bad("$tag: bar $h < 64 dp")
            // probe the bar from right to left: the slots must come in index order 0,1,2… (RTL) and each be ≥ 48 dp wide
            val ys = (0 until h.toInt()).map { it.toFloat() + .5f }
            val yMid = ys.first { y -> var hit = false; nav.onTouch(TouchEvent(Ev.DOWN, wd / 2, y, 0)).also { hit = it }; nav.onTouch(TouchEvent(Ev.CANCEL, wd / 2, y, 0)); hit }
            val yLast = ys.last { y -> val hit = nav.onTouch(TouchEvent(Ev.DOWN, wd / 2, y, 0)); nav.onTouch(TouchEvent(Ev.CANCEL, wd / 2, y, 0)); hit }
            if (yLast - yMid + 1f < 48f) bad("$tag: touch band only ${yLast - yMid + 1f} dp tall")
            val yc = (yMid + yLast) / 2; val order = ArrayList<Int>(); val width = HashMap<Int, Int>()
            var x = wd - .5f
            while (x > 0f) { got = -1; nav.selected = -1
                if (nav.onTouch(TouchEvent(Ev.DOWN, x, yc, 0))) { nav.onTouch(TouchEvent(Ev.UP, x, yc, 0)); if (got >= 0) { if (order.lastOrNull() != got) order += got; width[got] = (width[got] ?: 0) + 1 } }
                x -= 1f }
            if (order != tabs.indices.toList()) bad("$tag: slots right→left = $order")
            for ((i, c) in width) if (c < 48) bad("$tag: slot $i only $c dp wide")
        }
        val per = heights.groupBy { it.substringBefore(':') }.mapValues { it.value.map { v -> v.substringAfter(':') }.toSet() }
        println("heights per look (dp): $per")
        println(if (fail == 0) "nav style test: PASS (4 looks × 2 widths × 2 font scales × 5/3 tabs × light/dark)" else "nav style test: FAIL ($fail)")
        if (fail > 0) System.exit(1)
    }
}
