package ir.nojum.calendar.test.v9
import ir.nojum.calendar.gfx.data.Real
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.test.f.AwtG2
import ir.nojum.calendar.test.f.NJ
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** v9 JVM preview: renders real app screens (all modules + feature pages) to PNG. Usage: Shots <outDir> <script> */
object Shots {
    class Host(override val settings: Settings) : UiHost { override fun toast(s: String) { println("toast: $s") } }
    @JvmStatic fun main(args: Array<String>) {
        val out = File(args.getOrElse(0) { "$NJ/v9shots" }); out.mkdirs()
        Real.install(); Real.warmUp(); ir.nojum.calendar.places.Sql12.backend = ir.nojum.calendar.test.v12.SqlJvm()
        val pxW = 1080; val pxH = 2340; val dpW = System.getProperty("dp")?.toFloat() ?: 412f; val sc = pxW / dpW
        val kv = MemKV(); kv.put("place.name", "تهران"); kv.put("place.lat", 35.6892f); kv.put("place.lon", 51.3890f); kv.put("place.tz", "Asia/Tehran"); kv.put("n8.wx", "تهران: ۶° قسمتی ابری")
        val host = Host(Settings(kv)); Ui.host = host
        val fixed = 1763506800000L + 2 * 3600_000L  // 2025-11-19 ~ local morning
        val clock = (System.getProperty("now")?.toLong()) ?: System.currentTimeMillis()
        val app = NojumApp(host); app.nowMs = { clock }
        val img = BufferedImage(pxW, pxH, BufferedImage.TYPE_INT_ARGB)
        fun g() = AwtG2(img, sc)
        var fstep = 16L
        fun frame(ms: Long) { var left = ms; while (left > 0) { val d = minOf(fstep, left); Ui.now += d; Ui.dt = d / 1000f; val gg = g(); app.draw(gg); gg.g2.dispose(); left -= d } }
        var checkTotal = 0; val checkLog = StringBuilder(); var topFails = 0
        fun shot(name: String) { val gg = g(); Measure.g = gg; AwtG2.Check.reset(); AwtG2.Check.on = System.getProperty("check") != null
            app.draw(gg); gg.g2.dispose(); AwtG2.Check.on = false
            if (!name.startsWith("f_")) ImageIO.write(img, "png", File(out, "$name.png")) else { val sm = BufferedImage(540, 1170, BufferedImage.TYPE_INT_RGB); val sg = sm.createGraphics(); sg.drawImage(img, 0, 0, 540, 1170, null); sg.dispose(); ImageIO.write(sm, "jpg", File(out, "$name.jpg")) }
            if (System.getProperty("check") != null) { val hits = Checker.analyse(pxW.toDouble(), pxH.toDouble(), 30.0 * sc, if (app.currentFeature == null) app.nav.y.toDouble() * sc else pxH.toDouble(), appW = app.w.toDouble() * sc); checkTotal += hits.size
                checkLog.append("== $name: ${hits.size} issue(s)\n"); hits.forEach { checkLog.append("  ").append(it).append('\n') } }
            println("shot $name") }
        run { val gg = g(); Measure.g = gg; app.layout(dpW, pxH / sc, 30f, 18f); gg.g2.dispose() }
        val script = args.getOrElse(1) { "wait 400;shot home" }
        for (cmd in script.split(';').map { it.trim() }.filter { it.isNotEmpty() }) {
            val a = cmd.split(' ')
            when (a[0]) {
                "wait" -> frame(a[1].toLong())
                "settle" -> { var n = 0; while (Thread.activeCount() > 2 && n < 200) { Thread.sleep(50); n++ }; Thread.sleep(300); frame(300) }
                "shot" -> shot(a[1])
                "nav" -> app.select(a[1].toInt())
                "perf" -> { val n = a[1].toInt(); val ts = LongArray(n); ir.nojum.calendar.test.f.PERF_MISS = 0; ir.nojum.calendar.test.f.PERF_BLIT = 0L; for (i in 0 until n) { val t0 = System.nanoTime(); Ui.now += 16; Ui.dt = .016f; val gg = g(); app.draw(gg); gg.g2.dispose(); ts[i] = System.nanoTime() - t0 }
                    ts.sort(); println("perf ${a.getOrElse(2) { "-" }} frames=$n avg=${"%.2f".format(ts.average() / 1e6)}ms p50=${"%.2f".format(ts[n / 2] / 1e6)}ms p95=${"%.2f".format(ts[(n * 95) / 100] / 1e6)}ms (JVM/AWT software render) cacheMiss=${ir.nojum.calendar.test.f.PERF_MISS} blit=${"%.2f".format(ir.nojum.calendar.test.f.PERF_BLIT / 1e6 / n)}ms/f")
                    if (ir.nojum.calendar.test.f.BLITLOG) { for ((k, v) in ir.nojum.calendar.test.f.PERF_BLITK.entries.sortedByDescending { it.value[0] }.take(12)) println("perf   blit ${"%.3f".format(v[0] / 1e6 / n)}ms/f x${v[1] / n} $k"); ir.nojum.calendar.test.f.PERF_BLITK.clear() } }
                // v13.1 perf: horizontal swipe (month pager) per-frame timing; args: dx frames [label]
                "pswipe" -> { val dx = a[1].toFloat(); val n = a.getOrElse(2) { "30" }.toInt(); val ts = LongArray(n + 40); var k = 0; val y = 420f; var x = 300f
                    fun tf(f: () -> Unit) { val t0 = System.nanoTime(); f(); Ui.now += 16; Ui.dt = .016f; val gg = g(); app.draw(gg); gg.g2.dispose(); ts[k++] = System.nanoTime() - t0 }
                    tf { app.touch(TouchEvent(Ev.DOWN, x, y, Ui.now)) }
                    for (i in 1 until n) tf { x -= dx / n; app.touch(TouchEvent(Ev.MOVE, x, y, Ui.now)) }
                    tf { app.touch(TouchEvent(Ev.UP, x, y, Ui.now)) }
                    while (k < ts.size) tf { }
                    val r = ts.copyOf(k); r.sort(); println("perf ${a.getOrElse(3) { "swipe" }} frames=$k avg=${"%.2f".format(r.average() / 1e6)}ms p50=${"%.2f".format(r[k / 2] / 1e6)}ms p95=${"%.2f".format(r[(k * 95) / 100] / 1e6)}ms max=${"%.2f".format(r[k - 1] / 1e6)}ms") }
                // v13.1 perf: tap-to-first-frame for a page open (openFeature + layout + first draw), UI thread only
                "popen" -> { val t0 = System.nanoTime(); app.openFeature(a[1]); Ui.now += 16; Ui.dt = .016f; val gg = g(); app.draw(gg); gg.g2.dispose()
                    val t1 = System.nanoTime(); Ui.now += 16; Ui.dt = .016f; val g2b = g(); app.draw(g2b); g2b.g2.dispose()
                    println("perf open ${a[1]} first-frame=${"%.2f".format((t1 - t0) / 1e6)}ms content-frame=${"%.2f".format((System.nanoTime() - t1) / 1e6)}ms (build ${"%.2f".format(app.lastOpenMs)}ms)") }
                // v13.1 perf: UI-thread time of one tap (DOWN+UP handlers + the next frame)
                "ptap" -> { val x = a[1].toFloat(); val y = a[2].toFloat(); app.touch(TouchEvent(Ev.DOWN, x, y, Ui.now)); frame(50)
                    val t0 = System.nanoTime(); app.touch(TouchEvent(Ev.UP, x, y, Ui.now)); Ui.now += 16; Ui.dt = .016f; val gg = g(); app.draw(gg); gg.g2.dispose()
                    println("perf tap ${a.getOrElse(3) { "$x,$y" }} ui=${"%.2f".format((System.nanoTime() - t0) / 1e6)}ms") }
                // v13.1.6 perf: per-frame cost DURING an animation. args: kind arg [label]; kinds: tab <i> (crossfade+scale), open <id> (container
                // transform from a card's bounds), tap <x,y> (tap + whatever animates after it: day sheet spring, press feedback), press <x,y>
                // (finger held: 0.97 press scale), roll (clock +60 s: countdown roll / progress glide). Times 40 frames from the trigger.
                "panim" -> { val kind = a[1]; val arg = a.getOrElse(2) { "" }; val n = 40; val ts = LongArray(n)
                    fun xy() = arg.split(',').let { it[0].toFloat() to it[1].toFloat() }
                    var held: Pair<Float, Float>? = null
                    when (kind) {
                        "tab" -> app.select(arg.toInt())
                        "open" -> { Ui.tapRect[0] = 16f; Ui.tapRect[1] = 260f; Ui.tapRect[2] = app.w - 32f; Ui.tapRect[3] = 120f; Ui.tapAt = Ui.now; app.openFeature(arg) }
                        "tap" -> { val (x, y) = xy(); app.touch(TouchEvent(Ev.DOWN, x, y, Ui.now)); app.touch(TouchEvent(Ev.UP, x, y, Ui.now + 60)) }
                        "press" -> { val (x, y) = xy(); held = x to y; app.touch(TouchEvent(Ev.DOWN, x, y, Ui.now)) }
                        "roll" -> { Ui.now += 60_000L }
                    }
                    for (i in 0 until n) { val t0 = System.nanoTime(); Ui.now += 16; Ui.dt = .016f; val gg = g(); app.draw(gg); gg.g2.dispose(); ts[i] = System.nanoTime() - t0 }
                    held?.let { (x, y) -> app.touch(TouchEvent(Ev.CANCEL, x, y, Ui.now)) }
                    val r = ts.copyOf(); r.sort(); println("perf anim ${a.getOrElse(3) { kind }} frames=$n avg=${"%.2f".format(r.average() / 1e6)}ms p50=${"%.2f".format(r[n / 2] / 1e6)}ms p95=${"%.2f".format(r[(n * 95) / 100] / 1e6)}ms max=${"%.2f".format(r[n - 1] / 1e6)}ms (JVM/AWT software render)") }
                "placekb" -> { ir.nojum.calendar.gfx.ui.feat.FPick.place(app) {}; frame(500) }   // v12.3 #136: in-app keyboard place dialog
                "open" -> app.openFeature(a[1])
                "setgroup" -> SettingsScreen.openGroup(app, a[1])   // v13.1.6: a settings group page
                "layoutfeat" -> {   // v13.1.6: every home feature present + its tap routes to the same page in every layout (⊇ classic)
                    fun taps(n: Node, acc: MutableList<() -> Unit>) {
                        when (n) { is Tile -> n.onTap?.let { acc += it }; is ListItem -> n.onTap?.let { acc += it }; is TopTitle -> n.onChip?.let { acc += it }
                            is GlassCard -> n.onTap?.let { acc += it }; is Custom -> n.onTap?.let { acc += it }; else -> {} }
                        for (k in n.kids) taps(k, acc) }
                    fun norm(x: String) = x.replace(Regex("^page:day\\d+"), "page:day")
                    val res = LinkedHashMap<String, Set<String>>(); val rep = StringBuilder()
                    val keep = kv.str(Home13.KEY_LAYOUT, "synthesis")
                    // classic first and twice (the first pass warms the lazily loaded occasion descriptions, so every layout sees the same data)
                    for ((lay, nm) in listOf("classic" to "warm-up") + Home13.LAYOUTS.sortedBy { if (it.first == "classic") 0 else 1 }) {
                        kv.put(Home13.KEY_LAYOUT, lay); app.restyle(); while (app.topSurface != "section") { if (!app.back()) break }; app.select(0); frame(200)
                        val acc = ArrayList<() -> Unit>(); taps(app.topNode, acc)
                        if (System.getProperty("lfdebug") != null) { fun dump(n: Node, d: Int) { rep.append("  ".repeat(d) + n.javaClass.simpleName + (if (n is ListItem) " " + n.title else "") + "\n"); for (k in n.kids) dump(k, d + 1) }; dump(app.topNode, 0) }
                        val got = LinkedHashSet<String>()
                        for (f in acc) { try { f() } catch (t: Throwable) { got += "ERR:" + t.javaClass.simpleName }; frame(50); got += norm(app.topSurface); if (System.getProperty("lfdebug") != null) rep.append("   tap → ${app.topSurface} dialogs=${app.dialogCount}\n"); var g = 0; while (app.topSurface != "section" && g++ < 6) app.back(); frame(30) }
                        got.remove("section"); if (nm == "warm-up") continue; res[lay] = got; rep.append("$lay ($nm): ${acc.size} tappables → ${got.sorted()}\n") }
                    kv.put(Home13.KEY_LAYOUT, keep); app.restyle()
                    val base = res["classic"] ?: emptySet(); val need = setOf("page:places", "page:prayer", "page:saad122", "page:day", "page:sunscene", "page:moonring", "page:tasbih")
                    var fail = 0
                    for ((lay, got) in res) { val miss = (base + need) - got; val errs = got.filter { it.startsWith("ERR") }
                        if (miss.isNotEmpty() || errs.isNotEmpty()) { fail++; rep.append("FAIL $lay missing=$miss errors=$errs\n") } else rep.append("ok   $lay (covers all ${base.size} classic routes)\n") }
                    rep.append(if (fail == 0) "LAYOUT FEATURES PASS\n" else "LAYOUT FEATURES FAIL ($fail)\n"); File(out, "layoutfeat.txt").writeText(rep.toString()); print(rep); if (fail > 0) topFails++
                }
                "occtap" -> {   // occasion tap test: the same handler as every occasion row (month/day sheet/home/events): day offset, row index
                    val jd = DayCache.todayJdn(host.settings, clock) + a[1].toInt(); val evs = Tri.events(jd)
                    println("occtap day=$jd rows=" + evs.joinToString(" | ") { "${it.title}#${it.eventId}/k${it.kind}" })
                    evs.getOrNull(a.getOrElse(2) { "0" }.toInt())?.let { ExtraOccList.open(app, it); println("occtap opened → ${app.currentFeature}") } ?: println("occtap: no row") }
                "day" -> Cal13.openDay(app, DayCache.todayJdn(host.settings, clock) + (a.getOrNull(1)?.toInt() ?: 0))   // v13 day page
                "kv" -> { val v = a[2]; kv.put(a[1], v.toIntOrNull() ?: v.toFloatOrNull() ?: v.toBooleanStrictOrNull() ?: v); app.restyle() }
                "dark" -> { kv.put("ui.mode", 2); app.restyle() }
                "light" -> { kv.put("ui.mode", 1); app.restyle() }
                "astral" -> { kv.put("ui.style", 1); app.restyle() }
                "clean" -> { kv.put("ui.style", 0); app.restyle() }
                // v12.0.12 test fixture: a sample Android-12 system palette (green seed, tones as Alerts.kt reads them) so Material You can be rendered on the JVM
                "dyn" -> { Theme.dynamicPalette = intArrayOf(0xFFA6D396.toInt(), 0xFFA0CFD2.toInt(), 0xFF1B4E1A.toInt(), 0xFF3A4C36.toInt(), 0xFF1E4D50.toInt(), 0xFF1A1C19.toInt(), 0xFFC1F0B0.toInt(), 0xFF3D6A33.toInt(), 0xFF38656A.toInt()); kv.put("theme.dynamic", true); app.restyle() }
                "scroll" -> { val d = a[1].toFloat(); val x = 200f; var y = 700f
                    app.touch(TouchEvent(Ev.DOWN, x, y, Ui.now)); for (i in 1..12) { frame(16); y -= d / 12; app.touch(TouchEvent(Ev.MOVE, x, y, Ui.now)) }; Ui.now += 400; app.touch(TouchEvent(Ev.UP, x, y, Ui.now)); frame(1500) }
                "tap" -> { val x = a[1].toFloat(); val y = a[2].toFloat(); app.touch(TouchEvent(Ev.DOWN, x, y, Ui.now)); frame(50); app.touch(TouchEvent(Ev.UP, x, y, Ui.now)); frame(200) }
                "back" -> app.back()
                "sysfont" -> { Simple.sysFont = a[1].toFloat(); app.rebuild() }   // v13.1.1 «حالت ساده» follows the phone font size
                // v13.1.2 occasion-tap harness: open the day bottom sheet, tap the n-th tappable occasion row of the top surface, assert the top surface
                "daysheet" -> { Cal13.daySheet(app, DayCache.todayJdn(host.settings, clock) + (a.getOrNull(1)?.toInt() ?: 0)); frame(400) }
                "listtap" -> { val rows = ArrayList<ListItem>(); fun walk(n: Node) { if (n is ListItem && n.onTap != null && n.chevron) rows += n; for (k in n.kids) walk(k) }
                    walk(app.topNode); val i = a.getOrElse(1) { "0" }.toInt(); val r = rows.getOrNull(i)
                    println("listtap $i/${rows.size}: ${r?.title}"); r?.onTap?.invoke(); frame(700) }
                "top" -> { val want = a.getOrElse(1) { "" }; val got = app.topSurface; val ok = got.startsWith(want)
                    println((if (ok) "TOP OK " else "TOP FAIL ") + "want=$want got=$got"); if (!ok) topFails++ }
                "simpleday" -> Simple.openDay(app, DayCache.todayJdn(host.settings, clock) + (a.getOrNull(1)?.toInt() ?: 0))
                "home" -> { a.getOrNull(1)?.let { CleanHome.view = it.toInt() }; a.getOrNull(2)?.let { CleanHome.cal = it.toInt(); CleanHome.shownY = 0 }; app.rebuild() }
                "simplew" -> {   // v13.1.1 «حالت ساده»: widgets 2×2 / 4×2 and the notification line, light + dark (+ launcher previews)
                    val t = ir.nojum.calendar.gfx.data.Providers.today.today(clock, 35.6892, 51.3890, "Asia/Tehran"); val k2 = 3f
                    for (dark in listOf(false, true)) { kv.put("ui.mode", if (dark) 2 else 1); app.restyle()
                        for ((nm, ww, hh) in listOf(Triple("w2", 160f, 160f), Triple("w4", 320f, 160f), Triple("notif", 360f, ir.nojum.calendar.gfx.ui.Simple.NOTIF_H))) {
                            val im = BufferedImage((ww * k2).toInt(), (hh * k2).toInt(), BufferedImage.TYPE_INT_ARGB); val gg = AwtG2(im, k2); Measure.g = gg
                            if (nm == "notif") { gg.rrect(0f, 0f, ww, hh, 16f, if (dark) 0xFF2B2B2B.toInt() else 0xFFF3F3F3.toInt()); gg.translate(12f, 0f); ir.nojum.calendar.gfx.ui.Simple.paintNotif(gg, ww - 24f, hh, host.settings, t, clock, dark) }
                            else ir.nojum.calendar.gfx.ui.Simple.paintWidget(gg, ww, hh, host.settings, t, clock, nm == "w2")
                            gg.g2.dispose(); ImageIO.write(im, "png", File(out, "simple_${nm}_${if (dark) "dark" else "light"}.png"))
                            if (!dark && nm != "notif") ImageIO.write(im, "png", File("$NJ/res/drawable-nodpi", "wprev_simple${if (nm == "w2") 2 else 4}.png")) } }
                    println("simplew done") }
                "widgets" -> {   // launcher previews (res/drawable-nodpi/wprev_*.png) + a contact sheet of every scheme
                    val t = ir.nojum.calendar.gfx.data.Providers.today.today(clock, 35.6892, 51.3890, "Asia/Tehran")
                    val res = File("$NJ/res/drawable-nodpi"); res.mkdirs()
                    val k2 = 2.5f; kv.put("widget.bg", true); kv.put("widget.alpha", 100)   // #72: opaque card → readable on any picker background
                    for (k in WidgetsV9.KINDS) {
                        kv.put("w9.scheme", 2)
                        val im = BufferedImage((k.w * k2).toInt(), (k.h * k2).toInt(), BufferedImage.TYPE_INT_ARGB); val gg = AwtG2(im, k2); Measure.g = gg
                        WidgetsV9.paint(k.id, gg, k.w.toFloat(), k.h.toFloat(), host.settings, t); gg.g2.dispose(); ImageIO.write(im, "png", File(res, "wprev_${k.id}.png")) }
                    val colW = 340f; val sheet = BufferedImage((colW * 4 * 2).toInt() + 40, 0 + (WidgetsV9.KINDS.sumOf { it.h + 16 } * 2) + 40, BufferedImage.TYPE_INT_ARGB)
                    val sg = AwtG2(sheet, 2f); Measure.g = sg
                    sg.gradRRect(0f, 0f, colW * 4 + 20f, 9999f, 0f, 0f, 0f, colW * 4, 2000f, intArrayOf(0xFF6D7FD8.toInt(), 0xFF8E5BBF.toInt(), 0xFF3E8F9C.toInt()))
                    for (sc in 0..3) { kv.put("w9.scheme", sc); var y = 10f
                        for (k in WidgetsV9.KINDS) { sg.save(); sg.translate(10f + sc * colW, y); WidgetsV9.paint(k.id, sg, k.w.toFloat(), k.h.toFloat(), host.settings, t); sg.restore(); y += k.h + 16f } }
                    sg.g2.dispose(); ImageIO.write(sheet, "png", File(out, "widgets_v9.png")); kv.put("w9.scheme", 2); println("widgets done")
                }
                // v13.1 widget gate: every widget kind × Samsung-like cell sizes × light/dark → PNG contact sheet + overlap checker +
                // text-vs-refresh-corner + text-outside-widget. args: [kinds csv]
                "wsizes" -> {
                    val t = ir.nojum.calendar.gfx.data.Providers.today.today(clock, 35.6892, 51.3890, "Asia/Tehran")
                    val st = host.settings; kv.put("widget.colors", 0)
                    val sizes = listOf("2x1" to (170f to 56f), "3x1" to (260f to 56f), "4x1" to (357f to 56f), "5x1" to (412f to 62f), "4x2s" to (357f to 85f),
                        "2x2" to (170f to 150f), "3x2" to (260f to 120f), "4x2" to (357f to 150f), "5x2" to (412f to 110f), "4x3" to (357f to 230f))
                    val old = mapOf<String, (G2, Float, Float, Settings) -> Unit>("o_date" to { g, w, h, ss -> WArt5.date(g, w, h, ss, false) }, "o_prayer" to { g, w, h, ss -> WArt5.prayer(g, w, h, ss) },
                        "o_moon" to { g, w, h, ss -> WArt5.moon(g, w, h, ss) }, "o_countdown" to { g, w, h, ss -> WArt5.countdown(g, w, h, ss) }, "o_astro" to { g, w, h, ss -> WArt5.astro(g, w, h, ss) },
                        "o_triple" to { g, w, h, ss -> WArt5.triple(g, w, h, ss) })
                    val kinds = a.getOrNull(1)?.split(',') ?: (WidgetsV9.KINDS.map { it.id } + old.keys)
                    val wd = File(out, "wsizes"); wd.mkdirs(); var issues = 0; var warns = 0; val k2 = 2.625f; val log = StringBuilder()
                    for (kind in kinds) for (night in listOf(false, true)) {
                        WStyle.sysNight = night
                        val sheetW = (sizes.sumOf { it.second.first.toDouble() } / 2 + 60).toInt(); val sheet = BufferedImage((sheetW * k2 / 2).toInt() + 40, (2 * 260 * k2 / 2).toInt() + 40, BufferedImage.TYPE_INT_ARGB)
                        val sg = sheet.createGraphics(); sg.color = java.awt.Color(if (night) 0x202024 else 0x6E8F5A); sg.fillRect(0, 0, sheet.width, sheet.height)
                        var sx = 10; var sy = 10; var rowH = 0
                        for ((nm, wh) in sizes) { val (w, h) = wh
                            val im = BufferedImage((w * k2).toInt(), (h * k2).toInt(), BufferedImage.TYPE_INT_ARGB); val gg = AwtG2(im, k2); Measure.g = gg
                            AwtG2.Check.reset(); AwtG2.Check.on = true
                            try { WStyle.themed(st, !kind.startsWith("o_")) { if (kind.startsWith("o_")) old[kind]!!(gg, w, h, st) else WidgetsV9.paint(kind, gg, w, h, st, t) } }
                            catch (e: Throwable) { issues++; log.append("$kind $nm: CRASH $e\n") }
                            AwtG2.Check.on = false; gg.g2.dispose()
                            val hits = Checker.analyse(w * k2.toDouble(), h * k2.toDouble()).toMutableList()
                            val corner = java.awt.geom.Rectangle2D.Double(0.0, 0.0, 30.0 * k2, 30.0 * k2)
                            for (tt in AwtG2.Check.texts) { if (h >= WidgetsV9.REFRESH_MIN_H && tt.r.intersects(corner)) hits += "text under refresh button: '${tt.s.take(30)}'"
                                if (tt.r.minX < -1 || tt.r.maxX > w * k2 + 1 || tt.r.minY < -1 || tt.r.maxY > h * k2 + 1) hits += "text outside widget: '${tt.s.take(30)}'" }
                            val warn = hits.count { it.startsWith("ELLIPSIS") }; warns += warn
                            if (hits.isNotEmpty()) { issues += hits.size - warn; log.append("$kind ${if (night) "dark" else "light"} $nm (${w.toInt()}x${h.toInt()}): ${hits.size}\n"); hits.take(6).forEach { log.append("   ").append(it).append('\n') } }
                            val dw = (w * k2 / 2).toInt(); val dh = (h * k2 / 2).toInt()
                            if (sx + dw > sheet.width - 10) { sx = 10; sy += rowH + 12; rowH = 0 }
                            sg.drawImage(im, sx, sy, dw, dh, null); sx += dw + 12; rowH = maxOf(rowH, dh) }
                        sg.dispose(); ImageIO.write(sheet.getSubimage(0, 0, sheet.width, minOf(sheet.height, sy + rowH + 10)), "png", File(wd, "${kind}_${if (night) "dark" else "light"}.png")) }
                    File(wd, "report.txt").writeText(log.toString()); print(log); println("wsizes issues: $issues (ellipsis warnings: $warns)") }
                // v13.1 contrast gate: M3 roles (static + a sample Material-You palette) × light/dark, and the widget palettes
                "contrast" -> { var fails = 0; var n = 0
                    fun runSet(tag: String) { for (light in listOf(true, false)) { val m = M3.scheme(light)
                        for ((nm, r, need) in M3.contrastPairs(m)) { n++; if (r < need) { fails++; println("contrast FAIL $tag ${if (light) "light" else "dark"} $nm ${"%.2f".format(r)} < $need") } } } }
                    Theme.dynamicPalette = null; kv.put("theme.dynamic", false); app.restyle(); runSet("static")
                    Theme.dynamicPalette = intArrayOf(0xFFA6D396.toInt(), 0xFFA0CFD2.toInt(), 0xFF1B4E1A.toInt(), 0xFF3A4C36.toInt(), 0xFF1E4D50.toInt(), 0xFF1A1C19.toInt(), 0xFFC1F0B0.toInt(), 0xFF3D6A33.toInt(), 0xFF38656A.toInt()); kv.put("theme.dynamic", true); app.restyle(); runSet("dynamic")
                    for (sc in 0..3) { val pp = WidgetsV9.pal(sc); val bg = if (pp.transparent) 0xFF505050.toInt() else pp.bg
                        fun chk(nm: String, fg: Int, b: Int, need: Double) { n++; val r = C.contrast(fg, b); if (r < need) { fails++; println("contrast FAIL widget scheme $sc $nm ${"%.2f".format(r)} < $need") } }
                        chk("text/bg", pp.text, bg, 4.5); chk("text2/bg", pp.text2, bg, 4.5); chk("onAccent/accent", pp.onAccent, pp.accent, 4.5); chk("text/chip", pp.text, C.mix(bg, pp.chip or 0xFF000000.toInt(), (pp.chip ushr 24) / 255f), 4.5) }
                    println("contrast checked $n pairs, failures: $fails") }
                "wconfig" -> {   // v12 item 86: widget configuration screen (args: kind light|dark scroll)
                    val kind = a.getOrElse(1) { "day" }; val k = WidgetsV9.KINDS.firstOrNull { it.id == kind }
                    val t = ir.nojum.calendar.gfx.data.Providers.today.today(clock, 35.6892, 51.3890, "Asia/Tehran")
                    val st = host.settings
                    val painter: (ir.nojum.calendar.gfx.ui.G2, Float, Float, Settings) -> Unit = if (k != null) { g, w, h, ss -> WidgetsV9.paint(kind, g, w, h, ss, t) } else { g, w, h, ss -> WArt5.triple(g, w, h, ss) }
                    val ui = WidgetConfigUi(k?.fa ?: "سه تقویم", (k?.w ?: 300).toFloat(), (k?.h ?: 130).toFloat(), kv, k != null, painter, { println("saved $it") }, {})
                    a.getOrNull(3)?.split(',')?.forEach { kv2 -> val (kk, vv) = kv2.split('='); ui.kv.put(kk, vv.toIntOrNull() ?: vv.toBooleanStrictOrNull() ?: vv) }
                    val wd = app.w; run { val gg = g(); Measure.g = gg; ui.layout(wd, pxH / sc, 30f, 18f); gg.g2.dispose() }
                    val sy = a.getOrNull(2)?.toFloat() ?: 0f
                    if (sy > 0f) { ui.touch(TouchEvent(Ev.DOWN, 200f, 600f, Ui.now)); var y = 600f; for (q in 1..10) { Ui.now += 16; y -= sy / 10; ui.touch(TouchEvent(Ev.MOVE, 200f, y, Ui.now)) }; Ui.now += 600; ui.touch(TouchEvent(Ev.UP, 200f, y, Ui.now)) }
                    for (q in 0 until 60) { Ui.now += 16; Ui.dt = .016f; val gg = g(); Measure.g = gg; ui.draw(gg); gg.g2.dispose() }
                    val gg = g(); Measure.g = gg; AwtG2.Check.reset(); AwtG2.Check.on = System.getProperty("check") != null; ui.draw(gg); gg.g2.dispose(); AwtG2.Check.on = false
                    val nm = "wcfg_${kind}_${(sy).toInt()}"
                    if (System.getProperty("check") != null) { val hits = Checker.analyse(pxW.toDouble(), pxH.toDouble(), 30.0 * sc, pxH.toDouble(), appW = app.w.toDouble() * sc); checkTotal += hits.size; checkLog.append("== $nm: ${hits.size} issue(s)\n"); hits.forEach { checkLog.append("  ").append(it).append('\n') } }
                    ImageIO.write(img, "png", File(out, "$nm.png")); println("shot $nm")
                }
                "clockstyles" -> {   // v12.0.6 item 9: the 8 clock/date widget styles × light/dark × seconds off/on (previews draw the time), + overlap check
                    val o = File(out, "c12"); o.mkdirs(); val k2 = 2.5f; val z = java.time.ZoneId.of("Asia/Tehran")
                    for (st in ir.nojum.calendar.gfx.ui.WClock12.STYLES) for (mode in listOf(1, 2)) for (sec in listOf(false, true)) {
                        kv.put("widget.colors", mode); kv.put("widget.sec", sec)
                        val im = BufferedImage((st.w * k2).toInt(), (st.h * k2).toInt(), BufferedImage.TYPE_INT_ARGB); val gg = AwtG2(im, k2); Measure.g = gg
                        AwtG2.Check.reset(); AwtG2.Check.on = true
                        ir.nojum.calendar.gfx.ui.WClock12.preview(gg, st.w.toFloat(), st.h.toFloat(), host.settings, st.id, clock, z)
                        AwtG2.Check.on = false; gg.g2.dispose()
                        val nm = "c12_${st.id}_${if (mode == 1) "light" else "dark"}${if (sec) "_sec" else ""}"
                        val hits = Checker.analyse(st.w.toDouble() * k2, st.h.toDouble() * k2, 0.0, st.h.toDouble() * k2); checkTotal += hits.size
                        checkLog.append("== $nm: ${hits.size} issue(s)\n"); hits.forEach { checkLog.append("  ").append(it).append('\n') }
                        ImageIO.write(im, "png", File(o, "$nm.png")); println(nm) }
                    kv.put("widget.colors", 0); kv.put("widget.sec", false)
                    run { val st = ir.nojum.calendar.gfx.ui.WClock12.STYLES[1]; kv.put("widget.colors", 2)
                        val im = BufferedImage((st.w * k2).toInt(), (st.h * k2).toInt(), BufferedImage.TYPE_INT_ARGB); val gg = AwtG2(im, k2); Measure.g = gg
                        ir.nojum.calendar.gfx.ui.WClock12.preview(gg, st.w.toFloat(), st.h.toFloat(), host.settings, 1, clock, z); gg.g2.dispose()
                        ImageIO.write(im, "png", File("$NJ/res/drawable-nodpi/wprev_c12.png")); kv.put("widget.colors", 0) }
                    println("clockstyles done")
                }
                "urltest" -> {   // v12.0.6: digits inside URLs stay Latin, other digits follow the setting
                    val cases = listOf("منبع: gowharin.ir/gowhar/100011281 (۱۴۰۵)", "ویکی‌شیعه (https://fa.wikishia.net/view/فهرست?oldid=1421807)، نسخه‌ی 1421807",
                        "sistani.org/persian/book/26795/ م. 1470", "دمای 25 درجه", "time.ir · سال 1405")
                    for (c in cases) println("URLTEST «" + c + "» → «" + Fa.norm(c).filter { it != '\u2066' && it != '\u2069' } + "»")
                }
                "legacyprev" -> {   // v12: launcher previews of the 8 original widgets, drawn by their real painters (WArt5/WLegacy)
                    val res = File("$NJ/res/drawable-nodpi"); val k2 = 2.5f; kv.put("widget.bg", true); kv.put("widget.alpha", 100)   // #72
                    val today = ir.nojum.calendar.cal.CalMath.jdnOfMillis(clock, 210)
                    Personal.saveItems(kv, listOf(Personal.Item(1, "نوروز ۱۴۰۶", 0, today, ir.nojum.calendar.cal.Jalali.toJdn(1406, 1, 1), 0xFF66BB6A.toInt(), true),
                        Personal.Item(2, "شب یلدا", 0, today, ir.nojum.calendar.cal.Jalali.toJdn(1405, 9, 30), 0xFFFF7043.toInt(), true)))
                    fun one(id: String, w: Int, h: Int, paint: (ir.nojum.calendar.gfx.ui.G2, Float, Float) -> Unit) {
                        val im = BufferedImage((w * k2).toInt(), (h * k2).toInt(), BufferedImage.TYPE_INT_ARGB); val gg = AwtG2(im, k2); Measure.g = gg
                        AwtG2.Check.reset(); AwtG2.Check.on = true; WStyle.themed(host.settings) { paint(gg, w.toFloat(), h.toFloat()) }; AwtG2.Check.on = false
                        val hits = Checker.analyse(im.width.toDouble(), im.height.toDouble()).filter { !it.startsWith("TEXT×SHAPE") }; if (hits.isNotEmpty()) println("legacyprev $id: $hits")
                        gg.g2.dispose(); ImageIO.write(im, "png", File(res, "wprev_$id.png")); println("wprev_$id") }
                    val st = host.settings
                    one("astro", 300, 130) { g, w, h -> WArt5.astro(g, w, h, st) }
                    one("triple", 300, 130) { g, w, h -> WArt5.triple(g, w, h, st) }
                    one("prayer", 320, 110) { g, w, h -> WArt5.prayer(g, w, h, st) }
                    one("moon", 250, 110) { g, w, h -> WArt5.moon(g, w, h, st) }
                    one("countdown", 250, 120) { g, w, h -> WArt5.countdown(g, w, h, st) }
                    one("date", 300, 130) { g, w, h -> WArt5.date(g, w, h, st, false) }
                    one("clock", 300, 150) { g, w, h -> WLegacy.baseBg(g, w, h, st); val z = WLegacy.zone(st); val t = java.time.Instant.ofEpochMilli(clock).atZone(z)
                        g.text(Fa.time(t.hour, t.minute), w / 2, h * .27f, 40f, Theme.TEXT, 0, 2); g.save(); g.translate(0f, h * .52f); WArt5.clockDate(g, w, h * .48f, st); g.restore() }
                    one("weather", 300, 140) { g, w, h -> WLegacy.bg(g, w, h, st)
                        g.radial(48f, h * .42f, 44f, intArrayOf(0x66FFC24A, 0x00FFC24A)); g.circle(48f, h * .42f, 22f, 0xFFFFD25A.toInt())
                        g.text("آب‌وهوای ${st.placeName}", w - 14f, h * .3f, 16f, Theme.TEXT, 1, 2)
                        g.text("دمای لحظه‌ای و پیش‌بینی ۵ روز", w - 14f, h * .52f, 12f, Theme.TEXT2, 1, 0)
                        g.text("داده‌ی آنلاین Open-Meteo (اختیاری)", w - 14f, h * .72f, 11f, Theme.TEXT3, 1, 0) }
                    Personal.saveItems(kv, emptyList()); println("legacyprev done")
                }
                "notif" -> {   // v9 clean notification layout, collapsed + expanded, light & dark shades
                    val now = clock; val d = NotifV8.Data("۲۸", "پنجشنبه · آبان ۱۴۰۵", "۹ جمادی‌الثانی ۱۴۴۸ · ۱۹ نوامبر ۲۰۲۶", false, .64f, true,
                        listOf("FAJR" to "۰۵:۳۶", "SUNRISE" to "۰۷:۰۵", "DHUHR" to "۱۲:۰۷", "SUNSET" to "۱۷:۰۹", "MAGHRIB" to "۱۷:۲۹", "MIDNIGHT" to "۲۳:۲۳").mapIndexed { i, (k, v) -> NotifV8.Prayer(k, NotifV8.SHORT[k]!!, v, now + (i * 3 - 4) * 3600_000L) }, now,
                        listOf("روز جهانی فلسفه" to false, "روز جهانی مرد" to false), mapOf("moon" to "ماه در حوت", "saad" to "امروز: سعد (تفسیر سنتی)", "year" to "روز ۲۴۴ از ۳۶۵ سال · ۶۶٪ گذشته · ۱۲۱ روز مانده"), on = NotifV8.DEFAULT_ON + "year", place = "تهران")
                    val nd = File(out, "notif"); nd.mkdirs()
                    val d8 = NotifV8.Data(d.day, d.title, d.sub, false, .64f, true, d.prayers + listOf(NotifV8.Prayer("ASR", "عصر", "۱۴:۳۵", now + 3 * 3600_000L)).let { l -> l.sortedBy { it.ms } }, now, d.occasions, d.lines, on = d.on, place = "تهران")
                    for (lay in 0..6) for (Wd in listOf(360f, 412f)) { NotifV8.layout = lay
                        val W2 = Wd - 32f; val im2 = BufferedImage(((W2 * 2 + 48) * 3).toInt(), ((64 + 270 + 30) * 3), BufferedImage.TYPE_INT_ARGB); val g3 = AwtG2(im2, 3f); Measure.g = g3
                        for ((i, dark) in listOf(false, true).withIndex()) { val x = 12f + i * (W2 + 24f)
                            g3.rect(x - 12f, 0f, W2 + 24f, 364f, if (dark) 0xFF101012.toInt() else 0xFFE4E4EA.toInt())
                            val st = NotifArt6.St(if (dark) 5 else 0, 0, 1f, 0xFF3446B4.toInt(), dark)
                            g3.save(); g3.translate(x, 10f); g3.clipRRect(0f, 0f, W2, 64f, 20f); NotifV8.collapsed(g3, W2, 64f, st, d8, "۲ ساعت و ۵۳ دقیقه تا اذان صبح"); g3.restore()
                            val (_, hh) = NotifV8.plan(g3, W2, st, d8); g3.save(); g3.translate(x, 84f); g3.clipRRect(0f, 0f, W2, hh, 20f); NotifV8.expanded(g3, W2, hh, st, d8); g3.restore() }
                        g3.g2.dispose(); ImageIO.write(im2, "png", File(nd, "L${lay}_${Wd.toInt()}.png")) }
                    NotifV8.layout = NotifV8.CLEAN
                    val W = 344f; val im = BufferedImage(((W * 2 + 48) * 3).toInt(), ((64 + 270 + 30) * 3), BufferedImage.TYPE_INT_ARGB); val gg = AwtG2(im, 3f); Measure.g = gg
                    for ((i, dark) in listOf(false, true).withIndex()) { val x = 12f + i * (W + 24f)
                        gg.rect(x - 12f, 0f, W + 24f, 364f, if (dark) 0xFF101012.toInt() else 0xFFE4E4EA.toInt())
                        val st = NotifArt6.St(if (dark) 5 else 0, 0, 1f, 0xFF3446B4.toInt(), dark)
                        gg.save(); gg.translate(x, 10f); gg.clipRRect(0f, 0f, W, 64f, 20f); NotifV8.collapsed(gg, W, 64f, st, d, ""); gg.restore()
                        val (_, hh) = NotifV8.plan(gg, W, st, d); gg.save(); gg.translate(x, 84f); gg.clipRRect(0f, 0f, W, hh, 20f); NotifV8.expanded(gg, W, hh, st, d); gg.restore() }
                    gg.g2.dispose(); ImageIO.write(im, "png", File(out, "notif_clean.png")); println("notif done")
                }
                "sset" -> { val c = Class.forName("ir.nojum.calendar.gfx.ui.feat." + a[1]); val inst = c.getField("INSTANCE").get(null)
                    c.methods.first { it.name == "set" + a[2].replaceFirstChar { ch -> ch.uppercase() } && it.parameterTypes.size == 1 }.invoke(inst, a.drop(3).joinToString(" ")); frame(100) }
                "sgroup" -> { ir.nojum.calendar.gfx.ui.SettingsScreen.openGroup(app, a[1]); frame(100) }   // v13.1.7: a settings group page
                "call" -> { val c = Class.forName("ir.nojum.calendar.gfx.ui.feat." + a[1]); val inst = c.getField("INSTANCE").get(null)
                    val args = a.drop(3).map { it.toInt() }; c.methods.first { it.name == a[2] && it.parameterTypes.size == args.size }.invoke(inst, *args.toTypedArray()); frame(100) }
                "sweep" -> {   // every feature page: open, then screenshot each screenful until the end; args: from count [prefix]
                    val ids = (Class.forName("ir.nojum.calendar.gfx.ui.feat.FeatureIndex").getField("INSTANCE").get(null).let { fi -> (fi.javaClass.getMethod("getAll").invoke(fi) as List<*>).map { f -> f!!.javaClass.getMethod("getId").invoke(f) as String } } +
                        (try { val c9 = Class.forName("ir.nojum.calendar.gfx.ui.feat9.Index9"); val i9 = c9.getField("INSTANCE").get(null); (c9.getMethod("getAll").invoke(i9) as List<*>).map { f -> f!!.javaClass.getMethod("getId").invoke(f) as String } } catch (_: Throwable) { emptyList() })).distinct()
                    val from = a.getOrNull(1)?.toInt() ?: 0; val n = a.getOrNull(2)?.toInt() ?: ids.size
                    fstep = 150L
                    for (id in ids.drop(from).take(n)) { val tf = System.currentTimeMillis()
                        try { app.openFeature(id); frame(1500); val t0 = System.currentTimeMillis(); while (System.currentTimeMillis() - t0 < 1500 && Thread.activeCount() > 3) Thread.sleep(40); frame(300)
                            for (k in 0 until 6) { shot("f_${id}_$k"); val before = img.getRGB(540, 1200); app.touch(TouchEvent(Ev.DOWN, 200f, 760f, Ui.now)); var y = 760f
                                for (q in 1..10) { Ui.now += 16; y -= 60f; app.touch(TouchEvent(Ev.MOVE, 200f, y, Ui.now)) }; Ui.now += 600; app.touch(TouchEvent(Ev.UP, 200f, y, Ui.now)); frame(900)
                                val gg = g(); Measure.g = gg; app.draw(gg); gg.g2.dispose(); if (img.getRGB(540, 1200) == before && k > 0 && img.getRGB(540, 600) == img.getRGB(540, 600)) { } }
                            app.back(); frame(400); println("sweep $id ${System.currentTimeMillis() - tf} ms")
                        } catch (t: Throwable) { println("sweep $id: $t"); try { app.back() } catch (_: Throwable) {} }
                    }
                }
                "notif12" -> {   // v12 standard notification previews: font × size × alignment × light/dark at 360/412 dp (+ overlap check)
                    val nd = File(out, "notif"); nd.mkdirs(); var issues = 0
                    val d = NotifStd.Data("پنجشنبه ۲۸ آبان ۱۴۰۵", "۹ جمادی‌الثانی ۱۴۴۸ · ۱۹ نوامبر ۲۰۲۶", listOf("صبح" to "۰۵:۳۶", "طلوع" to "۰۷:۰۵", "ظهر" to "۱۲:۰۸", "مغرب" to "۱۷:۲۹", "عشا" to "۱۸:۱۹", "نیمه‌شب" to "۲۳:۲۲"), 3, "تا مغرب: ۲:۱۴:۰۵",
                        listOf("ماه در حوت · احدب افزاینده", "روز جهانی فلسفه (سومین پنجشنبه‌ی نوامبر)", "امروز سعد · ساعت مشتری (تفسیر سنتی)"))
                    for (font in 0..2) for ((si, k) in listOf(.9f, 1f, 1.15f, 1.3f).withIndex()) for (wd in listOf(360f, 412f)) {
                        val W = wd - 32f; val k2 = 3f
                        val probe = AwtG2(BufferedImage(10, 10, BufferedImage.TYPE_INT_ARGB), 1f); val hh = (0..2).maxOf { NotifStd.paint(probe, W, font, k, it, false, d, false) }
                        val im = BufferedImage(((W * 3 + 40) * k2).toInt(), ((hh * 2 + 30) * k2).toInt(), BufferedImage.TYPE_INT_ARGB); val gg = AwtG2(im, k2); Measure.g = gg
                        AwtG2.Check.reset(); AwtG2.Check.on = true
                        for (al in 0..2) for ((di, dark) in listOf(false, true).withIndex()) { gg.save(); gg.translate(10f + al * (W + 10f), 10f + di * (hh + 10f)); NotifStd.paint(gg, W, font, k, al, dark, d); gg.restore() }
                        AwtG2.Check.on = false
                        val hits = Checker.analyse(im.width.toDouble(), im.height.toDouble()).filter { !it.startsWith("TEXT×SHAPE") }   // text on its own card background is not an overlap
                        issues += hits.size; if (hits.isNotEmpty()) println("notif12 f$font s$si w${wd.toInt()}: " + hits.take(5))
                        gg.g2.dispose(); ImageIO.write(im, "png", File(nd, "std_f${font}_s${si}_${wd.toInt()}.png")) }
                    println("notif12 done, overlap issues: $issues") }
                "adhan" -> {   // v12 adhan screen: every style × every prayer, 360 dp
                    val ad = File(out, "adhan"); ad.mkdirs(); var issues = 0
                    for (st in 0..3) { val W = 360f; val H = 780f; val k2 = 1.5f
                        val im = BufferedImage((W * 5 * k2).toInt(), (H * k2).toInt(), BufferedImage.TYPE_INT_ARGB); val gg = AwtG2(im, k2); Measure.g = gg
                        for (p in 0..4) { val names = listOf("صبح", "ظهر", "عصر", "مغرب", "عشا")
                            val art = AdhanArt("وقت اذان ${names[p]}", "۱۲:۰۸ به افق تهران", p, st, { "۱۲:۰۸" }) {}
                            art.layout(W, H, 30f, 18f); Ui.now += 3000; Ui.dt = .016f
                            AwtG2.Check.reset(); AwtG2.Check.on = true
                            gg.save(); gg.clipRect(p * W, 0f, W, H); gg.translate(p * W, 0f); art.draw(gg); gg.restore(); AwtG2.Check.on = false
                            val hits = Checker.analyse(im.width.toDouble(), im.height.toDouble()); issues += hits.size; if (hits.isNotEmpty()) println("adhan s$st p$p: ${hits.take(4)}") }
                        gg.g2.dispose(); ImageIO.write(im, "png", File(ad, "adhan_style$st.png")) }
                    println("adhan done, issues: $issues") }
                "openperf" -> {   // #100: time the synchronous (main-thread) part of opening every tile + its first frame; IO on main via IoWatch
                    ir.nojum.calendar.core.IoWatch.main = Thread.currentThread()
                    val all = ToolsScreen.v9Groups + ToolsScreen.groups; val rep = StringBuilder("id\topen_ms\tframe_ms\tio_on_main\n"); var slow = 0; var io = 0; var n = 0
                    val lim = (System.getProperty("lim") ?: "100").toLong()
                    for (tab in 0..3) { ir.nojum.calendar.core.IoWatch.hits.clear(); val t0 = System.nanoTime(); app.select(tab); val gg = g(); app.draw(gg); gg.g2.dispose(); val ms = (System.nanoTime() - t0) / 1_000_000
                        val h = ir.nojum.calendar.core.IoWatch.hits.toList(); rep.append("tab$tab\t$ms\t0\t${h.joinToString(";")}\n"); println("OP\ttab$tab\t$ms\t0\t${h.distinct().take(4).joinToString(";")}"); frame(48) }
                    app.select(1); frame(48)
                    for ((_, l) in all) for (t in l) { if (!app.hasFeature(t.id)) continue; n++
                        ir.nojum.calendar.core.IoWatch.hits.clear()
                        val t0 = System.nanoTime(); app.openFeature(t.id); val t1 = System.nanoTime()
                        val gg = g(); Measure.g = gg; app.draw(gg); gg.g2.dispose(); val t2 = System.nanoTime()
                        val om = (t1 - t0) / 1_000_000; val fm = (t2 - t1) / 1_000_000; val h = ir.nojum.calendar.core.IoWatch.hits.toList()
                        if (om + fm > lim) slow++; if (h.isNotEmpty()) io++
                        rep.append("${t.id}\t$om\t$fm\t${h.distinct().joinToString(";")}\n"); println("OP\t${t.id}\t$om\t$fm\t${h.distinct().take(4).joinToString(";")}")
                        var settleN = 0; while (Thread.activeCount() > 2 && settleN < 40) { Thread.sleep(25); settleN++ }
                        if (app.currentFeature != null) { app.back(); frame(48) } }
                    File(out, "openperf.tsv").writeText(rep.toString()); println("openperf: $n tiles, slow(>${lim}ms open+frame)=$slow, io_on_main=$io") }
                "audit2" -> {   // v12.0.4 minimal-mode tile audit: OPEN every tile of the Tools tab, settle, check the page on top is that tile's page,
                    // collect build errors, and flag pages whose rendered text says «در دسترس نیست» / «به‌زودی» / «نسخه‌ی بعد» (placeholders). Writes audit2.tsv.
                    val errs = ArrayList<String>(); app.onError = { w, t -> errs += "$w: ${t.javaClass.simpleName} ${t.message?.take(80)}" }
                    val all = ToolsScreen.v9Groups + ToolsScreen.groups; val rep = StringBuilder("group\tid\ttile\tresult\tdetail\n"); var bad = 0; var n = 0
                    val flags = listOf("در دسترس نیست", "به‌زودی", "به زودی", "نسخه‌ی بعد", "نسخه بعد")
                    for ((g0, l) in all) for (t in l) { n++; errs.clear()
                        val before = app.currentFeature; app.openFeature(t.id); frame(120)
                        var settleN = 0; while (Thread.activeCount() > 2 && settleN < 60) { Thread.sleep(50); settleN++ }; frame(200)
                        val gg = g(); Measure.g = gg; AwtG2.Check.reset(); AwtG2.Check.on = true; app.draw(gg); gg.g2.dispose(); AwtG2.Check.on = false
                        val txt = AwtG2.Check.texts.map { it.s }; val fl = flags.filter { f -> txt.any { it.contains(f) } }
                        val res = when { app.currentFeature != t.id -> "NOT_OPENED"; errs.isNotEmpty() -> "ERROR"; fl.isNotEmpty() -> "PLACEHOLDER_TEXT"; else -> "OK" }
                        if (res != "OK") bad++
                        if (n % 1 == 0) { val sm = BufferedImage(270, 585, BufferedImage.TYPE_INT_RGB); val sg = sm.createGraphics(); sg.drawImage(img, 0, 0, 270, 585, null); sg.dispose(); File(out, "tiles").mkdirs(); ImageIO.write(sm, "jpg", File(out, "tiles/${n.toString().padStart(3, '0')}_${t.id}.jpg")) }
                        rep.append("$g0\t${t.id}\t${t.title}\t$res\t${(errs + fl.map { "text: $it" }).joinToString(" | ").replace('\t', ' ')}\n")
                        if (app.currentFeature != null && app.currentFeature != before) { app.back(); frame(400) } }
                    File(out, "audit2.tsv").writeText(rep.toString()); println("audit2: $n tiles, $bad not OK") }
                "audit" -> { val all = ToolsScreen.v9Groups + ToolsScreen.groups; var miss = 0
                    for ((g0, l) in all) for (t in l) if (!app.hasFeature(t.id)) { miss++; println("MISSING tool ${t.id} «${t.title}» in «$g0»") }
                    println("audit: ${all.sumOf { it.second.size }} tools, $miss missing") }
                "shift" -> {   // v13.1.5: layout-shift gate — every section and feature page: the position of each text from the first frame it is
                    // visible to the settled frame. Horizontal travel during the first 400 ms is the open transition and is ignored; any
                    // vertical move (or a horizontal one after 400 ms) is a visible jump. Args: [maxPages]. Writes <out>/shift.txt
                    fstep = 16L
                    val ids = (Class.forName("ir.nojum.calendar.gfx.ui.feat.FeatureIndex").getField("INSTANCE").get(null).let { fi -> (fi.javaClass.getMethod("getAll").invoke(fi) as List<*>).map { f -> f!!.javaClass.getMethod("getId").invoke(f) as String } } +
                        (try { val c9 = Class.forName("ir.nojum.calendar.gfx.ui.feat9.Index9"); val i9 = c9.getField("INSTANCE").get(null); (c9.getMethod("getAll").invoke(i9) as List<*>).map { f -> f!!.javaClass.getMethod("getId").invoke(f) as String } } catch (_: Throwable) { emptyList() })).distinct()
                    val maxN = a.getOrNull(1)?.toInt() ?: ids.size
                    class P(val s: String, val x: Float, val y: Float)
                    fun snap(): Map<String, P> { val gg = g(); Measure.g = gg; AwtG2.Check.reset(); AwtG2.Check.on = true; app.draw(gg); gg.g2.dispose(); AwtG2.Check.on = false
                        // only texts drawn exactly ONCE in the frame are tracked (a label that is both in the nav and a header, or an
                        // outgoing section still fading out under the incoming one, cannot be matched unambiguously)
                        val m = HashMap<String, P>(); val cnt = HashMap<String, Int>()
                        for (t in AwtG2.Check.texts) cnt.merge(t.s, 1, Int::plus)
                        for (t in AwtG2.Check.texts) { if (cnt[t.s] != 1 || t.a < .15f) continue; val c = t.clip; if (c != null && !c.intersects(t.r)) continue
                            if (t.r.minY < 0 || t.r.maxY > pxH) continue
                            m[t.s] = P(t.s, (t.r.minX / sc).toFloat(), (t.r.minY / sc).toFloat()) }
                        return m }
                    val rep = StringBuilder(); var fails = 0; var worst = 0f
                    fun measure(label: String, start: () -> Unit) {
                        val pre = snap()   // what was on screen before the open: texts still drawn at exactly that place are the view underneath
                        // v13.1.5: every place each text was drawn before the open (also texts drawn more than once, e.g. «۱» in two cards of the
                        // outgoing section) — an outgoing copy sliding away must not be matched to the incoming view's copy
                        val preAll = HashMap<String, MutableList<Float>>().also { m -> for (t in AwtG2.Check.texts) m.getOrPut(t.s) { ArrayList() } += (t.r.minY / sc).toFloat() }
                        start(); val fr = ArrayList<Map<String, P>>()
                        for (k in 0 until 45) { Ui.now += 16; Ui.dt = .016f; fr += snap() }
                        val t0 = System.currentTimeMillis(); while (System.currentTimeMillis() - t0 < 2500 && Thread.activeCount() > 3) Thread.sleep(40)
                        frame(900); val fin = snap()
                        var mx = 0f; var what = ""
                        for ((k, f) in fr.withIndex()) for ((key, p) in f) { val q = fin[key] ?: continue
                            val o = pre[key]; if (o != null && kotlin.math.abs(o.y - p.y) < 1f) continue
                            // the view underneath: v13.1.6 the outgoing section shrinks to 96 % about the screen centre while it fades out
                            // (tab crossfade + scale), so its copy of a text sits between its old y and that y scaled by .96 about the centre
                            val cyS = (pxH / sc).toFloat() / 2f
                            if (preAll[key]?.any { o -> val o2 = cyS + (o - cyS) * .96f; p.y >= minOf(o, o2) - 1f && p.y <= maxOf(o, o2) + 1f } == true) continue
                            val dy = kotlin.math.abs(p.y - q.y); val dx = if (k * 16 >= 400) kotlin.math.abs(p.x - q.x) else 0f; val d = maxOf(dy, dx)
                            if (d > mx) { mx = d; what = "frame ${k + 1} «${p.s.take(30)}» dy=${"%.1f".format(dy)} dx=${"%.1f".format(dx)}" } }
                        // pages whose content moves continuously BY DESIGN (not a layout shift): the compass preview dial rotates without a sensor
                        if (label in setOf("page compass6")) { rep.append("ok*  ").append(label).append(" (dial rotates by design; max ").append("%.1f".format(mx)).append(" dp)\n"); return }
                        worst = maxOf(worst, mx); val bad = mx > .75f; if (bad) fails++
                        rep.append(if (bad) "FAIL " else "ok   ").append(label).append(" max ").append("%.1f".format(mx)).append(" dp ").append(what).append('\n')
                    }
                    for (i in listOf(1, 2, 3, 4, 0)) measure("section $i") { app.select(i) }
                    for (id in ids.take(maxN)) { try { measure("page $id") { app.openFeature(id) }; app.back(); frame(500) } catch (t: Throwable) { rep.append("ERR  page $id $t\n"); try { app.back() } catch (_: Throwable) {} } }
                    rep.append("SHIFT ${if (fails == 0) "PASS" else "FAIL"}: $fails view(s) move after appearing; worst ${"%.1f".format(worst)} dp\n")
                    File(out, "shift.txt").writeText(rep.toString()); println(rep.lines().last { it.isNotBlank() }); fstep = 16L
                }
                "occbench" -> {   // v13.1.5: per-frame cost of the occasion scenes (hero size 380×248 dp @ device scale), java2d software raster
                    val O = ir.nojum.calendar.gfx.ui.occasion.OccasionFx; val n = a.getOrNull(1)?.toInt() ?: 120; val sb = StringBuilder()
                    // v13.1.6: every variant of every scene (each variant can be its own painting / scene)
                    fun vmax(o: ir.nojum.calendar.gfx.ui.occasion.Occ) = when (o.name) { "MAWLID" -> 15; "MOURNING" -> 10; "QADR" -> 4; "POET" -> 2; "DAILY" -> 0; else -> 1 }
                    val only = a.getOrNull(2)?.split(',')?.toSet()   // optional: occbench N NOWRUZ,SADEH
                    for (o in ir.nojum.calendar.gfx.ui.occasion.Occ.values()) for (v in 0..vmax(o)) { if (only != null && o.name !in only) continue
                        val c = ir.nojum.calendar.gfx.ui.occasion.DayCtx(); c.occ = o; c.variant = v; c.dark = true; val sc0 = O.scene(o)
                        // v13.1.5: also the live layer alone (total minus the cached-background blit: at 380 dp the layer is drawn scaled ×1.056, which
                        // Java2D does per pixel in software — on Android that blit is a hardware drawBitmap)
                        val ts = LongArray(n); val lv = LongArray(n); for (i in 0 until n + 40) { val gg = g(); val b0 = ir.nojum.calendar.test.f.PERF_BLIT; val t0 = System.nanoTime(); O.drawScene(gg, sc0, c, 0f, 0f, 380f, 248f, i / 30f, 0f); val d = System.nanoTime() - t0; gg.g2.dispose(); if (i >= 40) { ts[i - 40] = d; lv[i - 40] = d - (ir.nojum.calendar.test.f.PERF_BLIT - b0) } }
                        ts.sort(); lv.sort(); sb.append("%-18s v%d mean %.2f ms  p95 %.2f ms  live layer mean %.2f p95 %.2f ms\n".format(o.name, v, ts.average() / 1e6, ts[(n * 95) / 100] / 1e6, lv.average() / 1e6, lv[(n * 95) / 100] / 1e6)) }
                    File(out, "occbench.txt").writeText(sb.toString()); print(sb)
                }
                "occ" -> {   // v13.1.6: one occasion scene at hero size (380×248 dp): occ OCC variant hijriMonth hijriDay light|dark name [t]
                    val O = ir.nojum.calendar.gfx.ui.occasion.OccasionFx; val c = ir.nojum.calendar.gfx.ui.occasion.DayCtx()
                    c.occ = ir.nojum.calendar.gfx.ui.occasion.Occ.valueOf(a[1]); c.variant = a[2].toInt(); c.hm = a[3].toInt(); c.hd = a[4].toInt(); c.dark = a[5] == "dark"
                    val tt = a.getOrNull(7)?.toFloat() ?: 3.1f
                    val im2 = BufferedImage((380 * sc).toInt(), (248 * sc).toInt(), BufferedImage.TYPE_INT_ARGB); val gg = AwtG2(im2, sc); Measure.g = gg
                    O.drawScene(gg, O.scene(c.occ), c, 0f, 0f, 380f, 248f, tt, 24f); gg.g2.dispose(); ImageIO.write(im2, "png", File(out, a[6] + ".png")); println("occ " + a[6])
                }
                "w" -> { val wd = a[1].toFloat(); run { val gg = g(); Measure.g = gg; app.layout(wd, pxH / sc, 30f, 18f); gg.g2.dispose() } }
                else -> println("?? $cmd")
            }
        }
        if (topFails > 0) { println("TOP ASSERT FAILURES: $topFails"); System.exit(3) }
        if (System.getProperty("check") != null) { File(out, "check").mkdirs(); File(out, "check/${System.getProperty("check")}.txt").writeText(checkLog.toString()); println("CHECK total issues: $checkTotal") }
        System.exit(0)
    }
}

/** Overlap / clip / ellipsis analysis over the records AwtG2 collected for one frame (device pixels). */
object Checker {
    /** Texts outside [top, bottom) (under the status bar / floating nav, i.e. scrolled content passing beneath an overlay) are skipped. */
    fun analyse(W: Double, H: Double, top: Double = 0.0, bottom: Double = H, appW: Double = W): List<String> {
        val out = ArrayList<String>(); val ts = AwtG2.Check.texts; val gs = AwtG2.Check.gfx.filter { it.area < W * H * .5 }
        fun shrink(r: java.awt.geom.Rectangle2D, k: Double) = java.awt.geom.Rectangle2D.Double(r.x + k, r.y + k, (r.width - 2 * k).coerceAtLeast(1.0), (r.height - 2 * k).coerceAtLeast(1.0))
        // v10: a text fully covered by a LATER opaque fill (a page/dialog over the section beneath) is hidden, not overlapping
        val opaque = AwtG2.Check.gfx.filter { !it.stroke && it.alpha >= .9f }
        fun hidden(t: AwtG2.Check.T) = opaque.any { it.seq > t.seq && it.shape.contains(t.r) }
        // v12: a text entirely outside its clip is invisible (scrolled out of a clipped viewport)
        val vis = ts.filter { !hidden(it) && (it.clip == null || it.clip.intersects(it.r)) }
        for ((i, t) in vis.withIndex()) {
            if (t.r.maxY < top || t.r.minY > bottom || t.r.minY < top - 2 || t.r.maxY > bottom + 2) continue   // scrolled under an overlay / off screen
            val label = t.s.take(40)
            if (t.s.contains('…')) out += "ELLIPSIS «$label»"
            if (t.r.minX < -2 || t.r.maxX > W + 2) out += "OFFSCREEN «$label»"
            val c = t.clip; if (c != null && (t.r.minX < c.minX - 3 || t.r.maxX > c.maxX + 3)) out += "CLIPPED «$label»"
            // v12: only the visible (clipped) part of a text can collide
            val vr = t.clip?.let { c -> java.awt.geom.Rectangle2D.Double().also { java.awt.geom.Rectangle2D.intersect(t.r, c, it) } } ?: t.r
            val box = shrink(vr, 2.0)
            for (j in i + 1 until vis.size) { val u = vis[j]; if (u.s == t.s) continue
                val ur = u.clip?.let { c -> java.awt.geom.Rectangle2D.Double().also { java.awt.geom.Rectangle2D.intersect(u.r, c, it) } } ?: u.r
                if (ur.width <= 0 || ur.height <= 0) continue
                val ix = box.createIntersection(shrink(ur, 2.0)); if (ix.width > 0 && ix.height > 0) { val a = ix.width * ix.height; val m = minOf(box.width * box.height, u.r.width * u.r.height)
                    if (a > m * .12) out += "TEXT×TEXT «$label» / «${u.s.take(30)}»" } }
            // v13.1.7 same-tile rule: two texts in the same tile (the smallest opaque fill drawn before them that holds both) on the
            // same line must keep ≥ 1.5 dp apart — the 12 % area rule missed runs that merely touched («۱۶:۵۵۱۱:۵۰۰۶:۴۴») or overlapped
            // by a sliver at font ×1.3 (countdown vs «طلوع/غروب»)
            val tile = opaque.filter { it.seq < t.seq && it.shape.contains(t.r) && it.area < W * H * .5 }.minByOrNull { it.area }
            if (tile != null) for (j in i + 1 until vis.size) { val u = vis[j]; if (u.s == t.s || u.seq < tile.seq || !tile.shape.contains(u.r)) continue
                if (opaque.any { it.seq > tile.seq && it.area < tile.area && it.shape.contains(u.r) && !it.shape.contains(t.r) && it.seq < u.seq }) continue   // u sits in a nested tile
                val vo = minOf(t.r.maxY, u.r.maxY) - maxOf(t.r.minY, u.r.minY); if (vo < minOf(t.r.height, u.r.height) * .5) continue
                val gap = maxOf(u.r.minX - t.r.maxX, t.r.minX - u.r.maxX)
                if (gap < 1.5 * (W / 412.0) && gap > -minOf(t.r.width, u.r.width) * .9) out += "TEXT~TEXT «$label» / «${u.s.take(30)}» gap ${"%.1f".format(gap)}px" }
            if (t.dp in 1f..8.4f && t.s.trim().length > 1) out += "SMALL-TEXT «$label» ${"%.1f".format(t.dp)} dp"
            for (g in gs) {
                val gb = g.shape.bounds2D
                if (!gb.intersects(box)) continue
                if (!g.stroke && g.shape.contains(box)) continue      // background / container, or an opaque overlay that fully hides it
                if (!g.stroke && gb.width < 6.0 && gb.height < 6.0) continue   // v12: a sub-2 dp speck (faint star) behind a name does not impair it
                // v13.1: an opaque full-width bar drawn AFTER the text (sticky page header / bottom bar) only clips text scrolled beneath it
                // v13.1.5: "full width" is the APP width — at 320/360 dp the app is narrower than the 1080 px canvas (dp scale is fixed at 412)
                if (!g.stroke && g.alpha >= .9f && g.seq > t.seq && gb.width >= minOf(W, appW) * .9 && gb.height < H * .2) continue
                // v12: a line drawn BEFORE an opaque label backing that covers the whole label (and is itself drawn before the label) is masked
                if (opaque.any { it.seq > g.seq && it.seq < t.seq && it.shape.contains(box) }) continue
                if (g.shape.intersects(box)) out += "TEXT×${if (g.stroke) "LINE" else "SHAPE"} «$label» @(${gb.x.toInt()},${gb.y.toInt()},${gb.width.toInt()}x${gb.height.toInt()})"
            }
        }
        out += AwtG2.Check.fit
        return out.distinct()
    }
}
