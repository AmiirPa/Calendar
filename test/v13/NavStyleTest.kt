package ir.nojum.calendar.test.v13
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.test.f.AwtG2
import java.awt.image.BufferedImage
import kotlin.math.abs

/** «سبک منوی پایین»: each of the eight looks really changes the bar, keeps RTL order (index 0 at the right), gives every
 *  destination a ≥ 48 × 48 dp touch slot that selects the tab drawn there, and stays inside the screen — at 320, 360, 412, 600,
 *  840 dp and a landscape phone (892 dp), font 1.0 and 1.3, for 5 tabs and the 3 of «حالت ساده», light and dark. The setting
 *  goes through Settings → Theme.load.
 *  Compact + responsive (owner, Dec 2026): at font 1.0 the labelled bars are 52–60 dp, the icons-only bars and the dock 48–54 dp;
 *  icons 20–24 dp, labels 11–12 sp; the width class is compact < 360, medium 360–600, expanded ≥ 600 dp, where the bar (or the
 *  flat bars' row of tabs) is centred and ≤ BottomNav.MAX_W; sizes change smoothly with the width (no jump > 1 dp per 2 dp of
 *  width from 300 to 1000 dp) and the bars only grow with the width up to 412 dp.
 *  The four glass looks (4–7) also: the hump / cone / circle slide ends within 250 ms (no overshoot, never backwards) and is
 *  instant with «نوار پایین» motion or reduce-motion off; a touch above / beside / below the bar (outside the active hump or
 *  circle) goes to the page under it through the real TouchRouter; the hump (4) and circle (6) are centred on the active tab
 *  (layout and pixels); no label is cut (ellipsis or wider than its slot) and every label stays inside the bar and the screen. */
object NavStyleTest {
    class Rec(val d: G2) : G2 by d {
        class T(val s: String, val x: Float, val y: Float, val size: Float, val align: Int, val weight: Int)
        val texts = ArrayList<T>()
        override fun text(s: String, x: Float, y: Float, size: Float, color: Int, align: Int, weight: Int) { if (s.isNotEmpty()) texts += T(s, x, y, size, align, weight); d.text(s, x, y, size, color, align, weight) }
    }
    class Page : Node() { var downs = 0
        override fun measure(width: Float): Float { w = width; h = 3000f; return h }
        override fun draw(g: G2) {}
        override fun onTouch(e: TouchEvent): Boolean { if (e.type == Ev.DOWN) downs++; return true } }
    class Root(val page: Node, val nav: Node) : Node() { override val kids: List<Node> get() = listOf(page, nav); override fun draw(g: G2) {} }

    @JvmStatic fun main(a: Array<String>) {
        var fail = 0; var checks = 0; fun bad(s: String) { fail++; println("FAIL $s") }
        fun ok(c: Boolean, s: String) { checks++; if (!c) bad(s) }
        val tabs5 = listOf("home" to "امروز", "calendar" to "تقویم", "planet" to "آسمان", "grid" to "ابزارها", "settings" to "تنظیمات")
        val tabs3 = listOf("home" to "امروز", "calendar" to "ماه", "settings" to "تنظیمات")
        val heights = HashSet<String>(); val slideMs = HashMap<Int, Float>()
        ok(BottomNav.COUNT == 8 && BottomNav.STYLES.size == 8, "expected 8 looks, got COUNT=${BottomNav.COUNT} STYLES=${BottomNav.STYLES.size}")
        // widths: a.size > 0 → only those (nav_gate runs the widths in parallel)
        val widths = if (a.isNotEmpty()) a.map { it.toFloat() } else listOf(320f, 360f, 412f, 600f, 840f, 892f)
        // 0. smooth: bar height, icon and label follow the width without jumps (font 1.0, light, 5 tabs)
        if (a.isEmpty() || a.contains("320")) for (st in 0 until BottomNav.COUNT) {
            val kv = MemKV(); val s = Settings(kv); s.navStyle = st; kv.put("ui.mode", 1); Theme.load(s); Theme.fontScale = 1f
            val g0 = AwtG2(BufferedImage(1080, 400, BufferedImage.TYPE_INT_ARGB), 1080f / 412f); Measure.g = g0
            var pH = -1f; var pI = -1f; var wd = 300f; var jumps = 0; var shrink = 0
            while (wd <= 1000f) { val b = BottomNav(tabs5, 0) {}; b.measure(wd); b.draw(g0); val bh = b.barRect[3]; val ic = b.iconSize
                if (pH >= 0f && (abs(bh - pH) > 1f || abs(ic - pI) > 1f)) jumps++
                if (pH >= 0f && wd <= 412f && bh < pH - 1e-3f) shrink++
                pH = bh; pI = ic; wd += 2f }
            ok(jumps == 0, "style $st: bar height / icon jump by > 1 dp between neighbouring widths ($jumps times)")
            ok(shrink == 0, "style $st: bar gets lower as the window gets wider ($shrink times, ≤ 412 dp)")
        }
        val barsAt = HashMap<String, String>()
        for (st in 0 until BottomNav.COUNT) for (wd in widths) for (fs in listOf(1f, 1.3f)) for (tabs in listOf(tabs5, tabs3)) for (light in listOf(true, false)) {
            val kv = MemKV(); val s = Settings(kv); s.navStyle = st; s.fontScale = fs; kv.put("ui.mode", if (light) 1 else 2)
            Ui.reduceMotion = false; Theme.load(s); Theme.fontScale = fs
            if (BottomNav.style != st) bad("style $st not applied through Theme.load (got ${BottomNav.style})")
            val scale = 1080f / wd
            val im = BufferedImage(1080, 400, BufferedImage.TYPE_INT_ARGB); val g = AwtG2(im, scale); Measure.g = g
            var got = -1; val nav = BottomNav(tabs, 0) { got = it }
            val h = nav.measure(wd); nav.draw(g); heights += "$st:${"%.1f".format(h)}"
            val tag = "style $st w=$wd fs=$fs n=${tabs.size} ${if (light) "light" else "dark"}"
            // compact, responsive sizes
            run { val r = nav.barRect; val bh = r[3]; val labelled = st == 0 || st == 2 || st == 4 || st == 7
                if (light && tabs === tabs5) barsAt["$st w${wd.toInt()} fs$fs"] = "%.1f".format(bh)
                if (fs == 1f) { if (labelled) ok(bh in 52f..60f, "$tag: labelled bar $bh dp (want 52–60)") else ok(bh in 48f..54f, "$tag: bar $bh dp (want 48–54)") }
                else ok(bh <= (if (labelled) 66f else 58f), "$tag: bar $bh dp at font $fs")
                ok(nav.iconSize in 20f..24f, "$tag: icon ${nav.iconSize} dp"); ok(nav.labelSp in 11f..12f, "$tag: label ${nav.labelSp} sp")
                ok(nav.widthClass == BottomNav.widthClass(wd) && nav.widthClass == (if (wd < 360f) 0 else if (wd < 600f) 1 else 2), "$tag: width class ${nav.widthClass}")
                ok(r[0] >= -.01f && r[0] + r[2] <= wd + .01f, "$tag: bar ${r.toList()} outside the window")
                if (st != 1 && st != 2) {   // floating looks: centred, ≤ MAX_W, side margins ≥ 8 dp
                    ok(abs(r[0] - (wd - r[0] - r[2])) < .5f, "$tag: bar not centred (${r[0]} | ${wd - r[0] - r[2]})")
                    ok(r[2] <= BottomNav.MAX_W + .01f, "$tag: bar ${r[2]} dp wider than ${BottomNav.MAX_W}")
                    ok(r[0] >= 8f - .01f, "$tag: side margin ${r[0]} dp < 8") }
                else { var lo = Float.MAX_VALUE; var hi = -Float.MAX_VALUE
                    for (i in tabs.indices) { lo = minOf(lo, nav.slotCenter(i) - nav.slotWidth(i) / 2); hi = maxOf(hi, nav.slotCenter(i) + nav.slotWidth(i) / 2) }
                    ok(hi - lo <= BottomNav.MAX_W + .5f, "$tag: row of tabs ${hi - lo} dp wider than ${BottomNav.MAX_W}")
                    ok(abs(lo - (wd - hi)) < .5f, "$tag: row of tabs not centred ($lo | ${wd - hi})") }
            }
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
            val n = tabs.size; val last = n - 1
            // labels (labelled looks 0, 2, 4, 7): never cut (no ellipsis, never wider than the slot), inside the bar and the screen
            if (st == 0 || st == 2 || st == 4 || st == 7) for (sel in 0 until n) {
                Ui.reduceMotion = true; val rg = Rec(AwtG2(BufferedImage(1080, 400, BufferedImage.TYPE_INT_ARGB), scale)); Measure.g = rg
                val b = BottomNav(tabs, sel) {}; b.measure(wd); b.draw(rg); Ui.reduceMotion = false; Measure.g = g
                val r = b.barRect; val slotW = b.slotWidth(0)   // ≤ the slot width minus its 6 dp padding
                for (t in tabs) {
                    val d = rg.texts.firstOrNull { it.s == t.second }
                    if (d == null) { bad("$tag sel=$sel: label «${t.second}» not drawn whole (drawn: ${rg.texts.map { it.s }})"); continue }
                    checks++
                    val tw = rg.textWidth(d.s, d.size, d.weight)
                    ok(tw <= slotW - 6f + .5f, "$tag sel=$sel: «${d.s}» ${"%.1f".format(tw)} dp wider than its slot")
                    ok(d.x - tw / 2 >= r[0] && d.x + tw / 2 <= r[0] + r[2], "$tag sel=$sel: «${d.s}» runs out of the bar")
                    val hh = Theme.ts(d.size) * .6f
                    ok(d.y - hh >= r[1] && d.y + hh <= r[1] + r[3], "$tag sel=$sel: «${d.s}» cut at the bar's top/bottom (y ${d.y}, size ${d.size}, bar ${r[1]}–${r[1] + r[3]})")
                    ok(d.size >= b.labelSp * .74f - .01f, "$tag sel=$sel: «${d.s}» shrunk to ${d.size}")
                }
                ok(rg.texts.none { it.s.contains('…') }, "$tag sel=$sel: an ellipsis was drawn")
            }
            if (st < 4) continue

            // ---------------------------------------------------------------- glass looks 4–7
            fun fresh(sel: Int): BottomNav { val b = BottomNav(tabs, sel) {}; b.measure(wd); b.draw(g); return b }
            // 1. slide: ≤ 250 ms at 60 Hz and 120 Hz, monotonic, no overshoot
            for (hz in listOf(60f, 120f)) {
                Ui.dt = 1f / hz; val b = fresh(0); b.selected = last
                var t = 0f; var prev = b.pos; var frames = 0; var mono = true
                while (frames < 200 && b.pos != last.toFloat()) { b.draw(g); frames++; t += Ui.dt
                    if (b.pos < prev - 1e-4f || b.pos > last + 1e-4f) mono = false; prev = b.pos }
                val ms = t * 1000f; slideMs[st] = maxOf(slideMs[st] ?: 0f, ms)
                ok(b.pos == last.toFloat() && ms <= 250f, "$tag: slide 0→$last took ${"%.0f".format(ms)} ms at ${hz.toInt()} Hz (pos ${b.pos})")
                ok(mono, "$tag: slide went backwards or past the target at ${hz.toInt()} Hz")
            }
            Ui.dt = 1f / 60f
            // instant with reduce-motion, and with the «نوار پایین» motion switch off
            run { val b = fresh(0); Ui.reduceMotion = true; b.selected = last; b.draw(g); Ui.reduceMotion = false
                ok(b.pos == last.toFloat(), "$tag: reduce-motion did not jump the selection (pos ${b.pos})") }
            run { kv.put(Motion.areaKey("nav"), false); Motion.configure(kv); val b = fresh(0); b.selected = last; b.draw(g)
                ok(b.pos == last.toFloat(), "$tag: «نوار پایین» motion off did not jump the selection (pos ${b.pos})")
                kv.put(Motion.areaKey("nav"), true); Motion.configure(kv) }
            run { kv.put("motion.master", false); Motion.configure(kv); val b = fresh(0); b.selected = last; b.draw(g)
                ok(b.pos == last.toFloat(), "$tag: motion master off did not jump the selection (pos ${b.pos})")
                kv.put("motion.master", true); Motion.configure(kv) }

            // 2. touches outside the bar go to the page (real TouchRouter, the nav on top of a page as in NojumApp)
            for (sel in listOf(0, last)) {
                val b = fresh(sel); val r = b.barRect; val bl = r[0]; val bt = r[1]; val bw = r[2]; val bh = r[3]
                val page = Page(); val H = 800f; page.measure(wd); b.x = 0f; b.y = H - b.h
                val root = Root(page, b); root.w = wd; root.h = H
                val router = TouchRouter { root }
                fun goesToPage(px: Float, py: Float): Boolean { val d0 = page.downs
                    router.dispatch(TouchEvent(Ev.DOWN, px, b.y + py, 0)); router.dispatch(TouchEvent(Ev.CANCEL, px, b.y + py, 0)); return page.downs > d0 }
                val other = if (sel == 0) last else 0; val ox = b.slotCenter(other)
                ok(goesToPage(ox, bt - 5f), "$tag sel=$sel: touch 5 dp above the bar (inactive tab) did not reach the page")
                ok(goesToPage(ox, .5f), "$tag sel=$sel: touch at the top of the nav band did not reach the page")
                ok(goesToPage(bl / 2, bt + bh / 2), "$tag sel=$sel: touch in the side margin did not reach the page")
                ok(goesToPage(b.slotCenter(sel), b.h - .5f), "$tag sel=$sel: touch below the bar did not reach the page")
                ok(!goesToPage(b.slotCenter(other), bt + bh / 2), "$tag sel=$sel: touch on the bar fell through to the page")
                // full scan of the band above the bar: only the active hump / circle may take a touch there
                var stray = 0; var yy = .5f
                while (yy < bt - 4f) { var xx = .5f; while (xx < wd) { if (b.hit(xx, yy) && abs(xx - b.activeCx) > r[2] / n / 2 + .5f) stray++; xx += 1f }; yy += 1f }
                ok(stray == 0, "$tag sel=$sel: $stray points above the bar (outside the active tab) still taken by the bar")
                if (st == 4 || st == 6) ok(!goesToPage(b.slotCenter(sel), bt - (if (st == 4) b.humpH / 2 else 6f)), "$tag sel=$sel: the raised hump / circle does not take its own touch")
                ok(bl >= 0f && bl + bw <= wd && bt >= 0f && bt + bh <= b.h, "$tag: bar ${r.toList()} outside the nav node ${wd}×${b.h}")
            }

            // 3. hump / circle centred on the active tab (layout, then pixels)
            for (i in 0 until n) {
                Ui.reduceMotion = true
                val img = BufferedImage((wd * scale).toInt(), (h * scale).toInt() + 2, BufferedImage.TYPE_INT_ARGB)
                val bg = Theme.BG or 0xFF000000.toInt()
                for (yy in 0 until img.height) for (xx in 0 until img.width) img.setRGB(xx, yy, bg)
                val gi = AwtG2(img, scale); Measure.g = gi
                val b = BottomNav(tabs, i) {}; b.measure(wd); b.draw(gi); Ui.reduceMotion = false
                ok(abs(b.activeCx - b.slotCenter(i)) < .01f, "$tag: active centre ${b.activeCx} ≠ slot $i centre ${b.slotCenter(i)}")
                val r = b.barRect
                fun rowXs(ydp: Float, pred: (Int) -> Boolean): List<Int> { val py = (ydp * scale).toInt().coerceIn(0, img.height - 1)
                    return (0 until img.width).filter { pred(img.getRGB(it, py)) } }
                fun near(c: Int, t: Int, tol: Int) = abs(((c shr 16) and 255) - ((t shr 16) and 255)) + abs(((c shr 8) and 255) - ((t shr 8) and 255)) + abs((c and 255) - (t and 255)) <= tol
                val cxPx = b.slotCenter(i) * scale
                if (st == 4) {   // the hump's top row: centred on the tab when it sits on the straight edge; at an end it covers the tab
                    val xs = rowXs(r[1] - b.humpH + 2f) { !near(it, bg, 6) }
                    if (xs.isEmpty()) bad("$tag tab $i: no hump drawn above the bar")
                    else { val mid = (xs.first() + xs.last()) / 2f; // at an end tab the hump may merge with the bar's own rounded end (its "wall" form, by design): its top row then starts
                        // within the end's corner radius (18 dp) of the bar's end
                        val endTab = xs.first() <= (r[0] + 20f) * scale || xs.last() >= (r[0] + r[2] - 20f) * scale
                        if (!endTab) ok(abs(mid - cxPx) <= scale, "$tag tab $i: hump centred at ${mid / scale} dp, tab at ${cxPx / scale} dp")
                        else ok(xs.first() <= cxPx - 12f * scale && xs.last() >= cxPx + 12f * scale, "$tag tab $i: end hump ${xs.first() / scale}–${xs.last() / scale} dp does not cover the tab icon at ${cxPx / scale}") }
                }
                if (st == 5) { val bh = b.beamHalf; val cr = b.cornerR
                    ok(b.activeCx - bh >= r[0] + cr - .01f && b.activeCx + bh <= r[0] + r[2] - cr + .01f,
                    "$tag tab $i: spotlight bar ${b.activeCx - bh}–${b.activeCx + bh} leaves the straight top edge ${r[0] + cr}–${r[0] + r[2] - cr}") }
                if (st == 6) {   // accent circle pixels on the row through its centre
                    val xs = rowXs(r[1] + BottomNav.DY) { near(it, M3.c.primary or 0xFF000000.toInt(), 60) }
                    if (xs.isEmpty()) bad("$tag tab $i: no accent circle drawn")
                    else { val mid = (xs.first() + xs.last()) / 2f
                        ok(abs(mid - cxPx) <= scale, "$tag tab $i: circle centred at ${mid / scale} dp, tab at ${cxPx / scale} dp")
                        ok((xs.last() - xs.first()) / scale >= 2 * b.circleR - 3f - 2f / scale, "$tag tab $i: circle only ${(xs.last() - xs.first()) / scale} dp wide") }
                    // compact halo: on the column above the circle the glow starts ≤ 7 dp above its edge (and is there at all), and it
                    // rises smoothly: never fades back, and no step is a band (≤ 2.5 × the average rise per pixel + 3 levels)
                    val col = cxPx.toInt(); val topPx = ((r[1] + BottomNav.DY - b.circleR) * scale).toInt()
                    fun dif(c: Int) = abs(((c shr 16) and 255) - ((bg shr 16) and 255)) + abs(((c shr 8) and 255) - ((bg shr 8) and 255)) + abs((c and 255) - (bg and 255))
                    var y0 = 0; while (y0 < topPx && dif(img.getRGB(col, y0)) <= 3) y0++
                    val reach = (topPx - y0) / scale
                    ok(reach in 2f..7.2f, "$tag tab $i: circle glow reaches ${"%.1f".format(reach)} dp above the circle (want ≈ 6)")
                    var back = 0; var step = 0; var prev = 0; val y1 = topPx - (2 * scale).toInt()
                    for (yy in y0 until y1) { val d = dif(img.getRGB(col, yy)); if (d < prev - 2) back++; step = maxOf(step, d - prev); prev = d }
                    val avg = prev.toFloat() / maxOf(1, y1 - y0)
                    ok(back == 0 && step <= avg * 2.5f + 3f, "$tag tab $i: circle glow not smooth (fades back $back×, biggest step $step, average ${"%.1f".format(avg)})")
                }
            }
            Measure.g = g

            // 3a. look 6: the gap between the circle and the notch is frosted like the bar — over a page of hard black / white stripes
            // the ring below the bar's top edge shows the blurred (or, without blur, covered) page, never the sharp stripes
            if (st == 6) for (i in listOf(0, n / 2, last)) for (bd in listOf(false, true)) {
                Ui.reduceMotion = true
                val img = BufferedImage((wd * scale).toInt(), (h * scale).toInt() + 2, BufferedImage.TYPE_INT_ARGB)
                val stripe = maxOf(2, (3f * scale).toInt())
                for (yy in 0 until img.height) for (xx in 0 until img.width) img.setRGB(xx, yy, if ((xx / stripe) % 2 == 0) 0xFF000000.toInt() else 0xFFFFFFFF.toInt())
                val gi = AwtG2(img, scale); Measure.g = gi
                val b = BottomNav(tabs, i) {}; b.measure(wd); b.backdrop = bd; b.draw(gi); Ui.reduceMotion = false
                val r = b.barRect; val cy = r[1] + BottomNav.DY; val rad = b.circleR + BottomNav.NGAP / 2
                var lo = 255; var hi = 0; var a = 25f
                while (a <= 155f) { val px = ((b.activeCx + rad * kotlin.math.cos(Math.toRadians(a.toDouble())).toFloat()) * scale).toInt()
                    val py = ((cy + rad * kotlin.math.sin(Math.toRadians(a.toDouble())).toFloat()) * scale).toInt()
                    if (py > (r[1] + 1f) * scale) { val c = img.getRGB(px, py); val l = (((c shr 16) and 255) * 3 + ((c shr 8) and 255) * 6 + (c and 255)) / 10
                        lo = minOf(lo, l); hi = maxOf(hi, l) }
                    a += 2.5f }
                ok(hi - lo <= 40, "$tag tab $i blur=$bd: the notch gap shows the page unfrosted (luminance spread ${hi - lo} over black/white stripes)")
                // control: the same probe on the open page (a ring above the bar, beside the circle) does see the sharp stripes
                var clo = 255; var chi = 0; var cx = 0f
                while (cx < 3f * stripe / scale + 1f) { val px = ((b.activeCx + b.circleR + BottomNav.GLOW + 3f + cx) * scale).toInt().coerceAtMost(img.width - 1); val py = (1.5f * scale).toInt()
                    val c = img.getRGB(px, py); val l = (((c shr 16) and 255) * 3 + ((c shr 8) and 255) * 6 + (c and 255)) / 10; clo = minOf(clo, l); chi = maxOf(chi, l); cx += .5f }
                ok(chi - clo >= 150, "$tag tab $i: control probe on the open page sees no stripes (spread ${chi - clo}) — the gap test proves nothing")
            }
            Measure.g = g

            // 3b. look 4: the hump's outline never dips while it slides onto / off an end tab (the S-shoulder ↔ wall blend):
            // in every frame the bar's top profile rises to one peak and falls (± 1 px), never down-and-up
            if (st == 4) for ((from, to) in listOf(n - 2 to n - 1, n - 1 to n - 2, 1 to 0, 0 to 1)) {
                Ui.dt = 1f / 240f; val sw = (wd * scale).toInt(); val sh = (h * scale).toInt() + 2
                val bg = Theme.BG or 0xFF000000.toInt()
                val b = BottomNav(tabs, from) {}; b.measure(wd); b.selected = to; var worst = 0; var worstPos = 0f; var shelf = 0; var shelfPos = 0f
                for (f in 0 until 70) {
                    val img = BufferedImage(sw, sh, BufferedImage.TYPE_INT_ARGB); val gr = img.createGraphics(); gr.color = java.awt.Color(bg, true); gr.fillRect(0, 0, sw, sh); gr.dispose()
                    val gi = AwtG2(img, scale); Measure.g = gi; b.draw(gi)
                    val r = b.barRect; val x0 = ((r[0] + 3f) * scale).toInt(); val x1 = ((r[0] + r[2] - 3f) * scale).toInt(); val yb = ((r[1] + 8f) * scale).toInt()
                    fun diff(c: Int) = abs(((c shr 16) and 255) - ((bg shr 16) and 255)) + abs(((c shr 8) and 255) - ((bg shr 8) and 255)) + abs((c and 255) - (bg and 255))
                    val prof = IntArray(x1 - x0) { k -> var y = 0; while (y < yb && diff(img.getRGB(x0 + k, y)) <= 8) y++; y }   // top y of the outline per column
                    val peak = prof.indices.minByOrNull { prof[it] } ?: 0
                    var bad = 0
                    for (k in 1..peak) bad = maxOf(bad, prof[k] - prof[k - 1])          // left of the peak the top must keep rising (y falling)
                    for (k in peak + 1 until prof.size) bad = maxOf(bad, prof[k - 1] - prof[k])   // right of it, keep falling
                    if (bad > worst) { worst = bad; worstPos = b.pos }
                    // no flat shelf part-way up (the old corner/shoulder blend left one ≈ 5 dp long): flat runs between the bar's
                    // top edge and the hump's top must stay under 1.5 dp
                    val yTop = (r[1] * scale).toInt(); val yHump = ((r[1] - b.humpH) * scale).toInt(); var run = 0
                    for (k in 1 until prof.size) { run = if (prof[k] == prof[k - 1] && prof[k] > yHump + 3 && prof[k] < yTop - 3) run + 1 else 0
                        if (run > shelf) { shelf = run; shelfPos = b.pos } }
                    if (b.pos == to.toFloat()) break
                }
                ok(shelf < 1.5f * scale, "$tag: hump outline has a ${"%.1f".format(shelf / scale)} dp flat shelf part-way up while sliding $from→$to (at pos ${"%.2f".format(shelfPos)})")
                ok(worst <= 1, "$tag: hump outline dips ${worst} px (≈ ${"%.1f".format(worst / scale)} dp) while sliding $from→$to (at pos ${"%.2f".format(worstPos)})")
                Ui.dt = 1f / 60f; Measure.g = g
            }

        }
        Ui.reduceMotion = false
        val per = heights.groupBy { it.substringBefore(':') }.mapValues { it.value.map { v -> v.substringAfter(':') }.toSet() }
        println("heights per look (dp): $per")
        println("bar heights (dp, light, 5 tabs): " + barsAt.toSortedMap().entries.joinToString("  ") { "${it.key}=${it.value}" })
        println("glass slide, worst case (ms): ${slideMs.toSortedMap().mapValues { "%.0f".format(it.value) }}  · glass checks: $checks")
        println(if (fail == 0) "nav style test: PASS (8 looks × widths ${widths.map { it.toInt() }} × 2 font scales × 5/3 tabs × light/dark; glass: slide, pass-through, centring, labels)" else "nav style test: FAIL ($fail)")
        if (fail > 0) System.exit(1)
    }
}
