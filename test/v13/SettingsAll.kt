package ir.nojum.calendar.test.v13

import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.data.Real
import ir.nojum.calendar.test.f.AwtG2
import java.awt.image.BufferedImage
import java.io.File

/** v13.1.6 settings gate, runtime part for EVERY written key (old and new): a key passes when changing it changes what the app
 *  renders on a surface that reads it (a section, a feature page or a settings group page, rendered whole: texts + pixels), or —
 *  for keys whose effect is not drawn in the app window — when a dedicated probe (probes.tsv, from SettingsProbe) sees its effect.
 *  1) trace: every surface is rendered with a recording KV → which keys each surface reads; 2) per key: each candidate value is
 *  written, prefs re-applied (applyPrefs + liveApply, the same calls the rows make), the reading surfaces re-rendered and compared
 *  with their baseline. Args: keys.tsv out-dir. Writes out/settings_runtime.tsv; exit 1 when any key (bar the 3 markers) has no effect. */
object SettingsAll {
    class TKV(val m: MemKV) : KV {
        @JvmField var rec: MutableSet<String>? = null
        override fun str(k: String, def: String): String { rec?.add(k); return m.str(k, def) }
        override fun int(k: String, def: Int): Int { rec?.add(k); return m.int(k, def) }
        override fun float(k: String, def: Float): Float { rec?.add(k); return m.float(k, def) }
        override fun bool(k: String, def: Boolean): Boolean { rec?.add(k); return m.bool(k, def) }
        override fun put(k: String, v: Any?) = m.put(k, v)
        override fun keys(): Set<String> = m.keys()
        override fun raw(k: String): Any? { rec?.add(k); return m.raw(k) }
    }
    class Host(override val settings: Settings) : UiHost { override fun toast(s: String) {} }
    val MARKERS = setOf("migrate.offered", "simple.offered", "n8.wxIsDay")

    @JvmStatic fun main(a: Array<String>) {
        val out = File(a[1]); out.mkdirs()
        Real.install(); Real.warmUp(); ir.nojum.calendar.places.Sql12.backend = ir.nojum.calendar.test.v12.SqlJvm()
        val mem = MemKV(); mem.put("place.name", "تهران"); mem.put("place.lat", 35.6892f); mem.put("place.lon", 51.3890f); mem.put("place.tz", "Asia/Tehran"); mem.put("n8.wx", "تهران: ۶° قسمتی ابری")
        val kv = TKV(mem); val host = Host(Settings(kv)); Ui.host = host
        val clock = System.getProperty("now")?.toLong() ?: 1797791400000L
        val app = NojumApp(host); app.nowMs = { clock }
        val dpW = 412f; val dpH = 7000f; val img = BufferedImage(412, 7000, BufferedImage.TYPE_INT_ARGB)
        fun g() = AwtG2(img, 1f)
        val small = BufferedImage(103, 1750, BufferedImage.TYPE_INT_ARGB)   // animation steps between signatures: quarter scale
        fun frame(ms: Long) { var left = ms; while (left > 0) { val d = minOf(48L, left); Ui.now += d; Ui.dt = d / 1000f; val gg = AwtG2(small, .25f); app.draw(gg); gg.g2.dispose(); left -= d } }
        fun settle() { val t0 = System.currentTimeMillis(); while (Thread.activeCount() > 3 && System.currentTimeMillis() - t0 < 1200) Thread.sleep(30); frame(160) }
        run { val gg = g(); Measure.g = gg; app.layout(dpW, dpH, 30f, 18f); gg.g2.dispose() }
        var mask: Set<String> = emptySet(); var lastTexts: List<String> = emptyList()
        // texts whose content changes by itself between two renders (a running clock, a countdown) are masked: left out of the text
        // signature and blanked in the pixels, so they never count as an effect
        fun sig(): String { val gg = g(); Measure.g = gg; AwtG2.Check.reset(); AwtG2.Check.on = true; app.draw(gg); gg.g2.dispose(); AwtG2.Check.on = false
            val t = StringBuilder(); val all = ArrayList<String>()
            for (x in AwtG2.Check.texts) { all += x.s; if (x.s in mask) { val r = x.r.bounds; for (yy in maxOf(0, r.y - 2) until minOf(img.height, r.y + r.height + 2)) for (xx in maxOf(0, r.x - 2) until minOf(img.width, r.x + r.width + 2)) img.setRGB(xx, yy, 0); continue }
                t.append(x.s).append('@').append((x.r.minX / 4).toInt()).append(',').append((x.r.minY / 4).toInt()).append(';') }
            lastTexts = all
            var h = 1125899906842597L; var y = 0; while (y < img.height) { var x = 0; while (x < img.width) { h = 31 * h + img.getRGB(x, y); x += 3 }; y += 3 }
            return t.toString().hashCode().toString() + "/" + h }
        fun home() { var n = 0; while (app.currentFeature != null && n < 8) { app.back(); frame(420); n++ } }
        // surfaces
        val pages = (Class.forName("ir.nojum.calendar.gfx.ui.feat.FeatureIndex").getField("INSTANCE").get(null).let { fi -> (fi.javaClass.getMethod("getAll").invoke(fi) as List<*>).map { f -> f!!.javaClass.getMethod("getId").invoke(f) as String } } +
            (try { val c9 = Class.forName("ir.nojum.calendar.gfx.ui.feat9.Index9"); val i9 = c9.getField("INSTANCE").get(null); (c9.getMethod("getAll").invoke(i9) as List<*>).map { f -> f!!.javaClass.getMethod("getId").invoke(f) as String } } catch (_: Throwable) { emptyList() })).distinct()
        val groups = listOf("look", "text", "home", "widgets", "calendar", "prayer", "notif", "motion", "place", "advanced")
        val surfaces = (0..4).map { "sec:$it" } + listOf("sec:0:L1", "sec:0:L2", "sec:0:L3", "x:notif", "x:widget") + groups.map { "grp:$it" } + pages.map { "page:$it" }
        val layouts = listOf("synthesis", "sunarc", "focus", "classic")
        val vol = HashMap<String, Set<String>>()
        fun render(sf: String): String = try { mask = vol[sf] ?: emptySet()
            home(); val p = sf.split(':')
            when (p[0]) {
                "sec" -> { val i = p[1].toInt(); val lay = p.getOrNull(2)?.substring(1)?.toInt()
                    val old = mem.raw(Home13.KEY_LAYOUT); if (lay != null) mem.put(Home13.KEY_LAYOUT, layouts[lay])
                    app.select(if (i == 0) 1 else 0); frame(200); Ui.cacheGen++; app.rebuild(); app.select(i); frame(500); settle()
                    val s = sig(); if (lay != null) { mem.put(Home13.KEY_LAYOUT, old); Ui.cacheGen++; app.rebuild() }; s }
                "grp" -> { SettingsScreen.openGroup(app, p[1]); frame(450); settle(); sig() }
                "x" -> { val gg = g(); gg.g2.background = java.awt.Color(0, 0, 0, 0); gg.g2.clearRect(0, 0, img.width, img.height); gg.g2.dispose()
                    AwtG2.Check.reset(); AwtG2.Check.on = true; val e = g(); Measure.g = e
                    if (p[1] == "notif") { val c = Notif13.cfg(kv); val m = Notif13.build(kv, app.today, emptyList(), clock); val pl = Notif13.pal(c, true, Theme.accent)
                        Notif13.preview(e, 360f, c, m, pl, false); e.translate(0f, 300f); Notif13.preview(e, 360f, c, m, pl, true)
                        e.translate(0f, 400f); e.text("render=" + Notif13.render(kv), 10f, 10f, 12f, -1, 2, 0) }
                    else { WClock12.preview(e, 360f, 180f, host.settings, WClock12.style(host.settings), clock, java.time.ZoneId.of("Asia/Tehran")); e.translate(0f, 200f)
                        e.text("bg=${WStyle.bg(host.settings)} colors=${WStyle.colors(host.settings)} custom=${WStyle.custom(host.settings)} shape=${WStyle.shape(host.settings)} alpha=${WStyle.alpha(host.settings)}", 10f, 10f, 12f, -1, 2, 0) }
                    e.g2.dispose(); AwtG2.Check.on = false
                    val t = StringBuilder(); for (x in AwtG2.Check.texts) t.append(x.s).append(';')
                    var h = 7L; var y = 0; while (y < 1200) { var x = 0; while (x < img.width) { h = 31 * h + img.getRGB(x, y); x += 2 }; y += 2 }
                    t.toString().hashCode().toString() + "/" + h }
                else -> { app.openFeature(p[1]); frame(450); settle(); sig() }
            }
        } catch (t: Throwable) { "ERR " + t.javaClass.simpleName }
        var curKV = ""
        fun apply() { try { app.applyPrefs() } catch (_: Throwable) {}
            try { app.liveApply(); try { ir.nojum.calendar.gfx.ui.occasion.OccasionFx.configure(kv) } catch (_: Throwable) {}; Ui.cacheGen++; app.rebuild() } catch (t: Throwable) { println("  CRASH on apply with $curKV: $t") } }
        // 1) trace + baseline (twice: a surface whose render is not repeatable is compared on texts only)
        val reads = LinkedHashMap<String, Set<String>>(); val base = HashMap<String, String>(); val textOnly = HashSet<String>()
        var ns = 0
        for (sf in surfaces) { if (++ns % 20 == 0) println("trace $ns/${surfaces.size}"); val r = HashSet<String>(); kv.rec = r; val s1 = render(sf); kv.rec = null; reads[sf] = r
            val t1 = lastTexts; val s2 = render(sf); base[sf] = s1
            if (s1 != s2) { val t2 = lastTexts; val v = (t1.toSet() - t2.toSet()) + (t2.toSet() - t1.toSet()); vol[sf] = v
                val s3 = render(sf); val s4 = render(sf); base[sf] = s3
                if (s3 != s4) { if (s3.substringBefore('/') == s4.substringBefore('/')) textOnly += sf else textOnly += "$sf!" } } }
        File(out, "volatile.tsv").writeText(vol.entries.joinToString("\n") { "${it.key}\t${if (it.key + "!" in textOnly) "UNUSABLE" else if (it.key in textOnly) "text-only" else "masked"}\t${it.value.take(8)}" })
        // startup-only reads (applyPrefs) count as read by every section
        run { val r = HashSet<String>(); kv.rec = r; apply(); kv.rec = null; reads["sec:0"] = reads["sec:0"]!! + r }
        File(out, "surface_reads.tsv").writeText(reads.entries.joinToString("\n") { "${it.key}\t${it.value.sorted().joinToString(",")}" })
        fun cmp(sf: String, s: String): Boolean { val b = base[sf] ?: return false
            if ("$sf!" in textOnly) return false; return if (sf in textOnly) s.substringBefore('/') != b.substringBefore('/') else s != b }
        class Spec(val ctx: Map<String, Any?> = emptyMap(), val vals: List<Any>? = null, val sfs: List<String>? = null, val hook: (() -> Unit)? = null, val probe: (() -> Any?)? = null)
        val RED = 0xFFE53935.toInt()
        var specKey = ""
        // the value under test as the probe loop wrote it (null = baseline): a fresh store is seeded from it, not from the live store,
        // because apply() runs the app's own one-time migrations on the live store and would overwrite e.g. mig.v / mig.v9 there
        var probeVal: Any? = null
        fun fresh(f: (MemKV) -> Any?): Any? { val m = MemKV(); probeVal?.let { m.put(specKey, it) }; return f(m) }
        fun launch(has: Set<String>, pre: Map<String, Any>): Any? = fresh { m -> for ((a1, b1) in pre) if (m.raw(a1) == null) m.put(a1, b1); LaunchPolicy.coldStart(m, { it in has || m.raw(it) != null }, "Europe/Berlin")
            "tz=${m.raw("place.tz")} unconf=${m.raw("place.unconfirmed")} prev=${m.raw("place.prev.name")}" }
        fun restore(k2: String): Any? { mem.put("place.unconfirmed", true); val addedPrev = mem.raw("place.prev.name") == null; if (addedPrev) mem.put("place.prev.name", "مشهد")
            val card = LaunchPolicy.placeCard(app) ?: return "no card"; var b: Button? = null
            fun find(n: Node) { if (n is Button && n.label.startsWith("بازگرداندن")) b = n; for (c in n.kids) find(c) }; find(card)
            val saved = listOf("place.name", "place.lat", "place.lon", "place.tz", "place.cc", "place.id", "place.manual").associateWith { mem.raw(it) }
            b?.onTap?.invoke(); val r = mem.raw(k2.replace("prev.", "")); for ((a1, b1) in saved) mem.put(a1, b1); mem.put("place.unconfirmed", null)
            if (addedPrev) mem.put("place.prev.name", null)   // leave no prev name behind for the keys tested after this one
            return r }
        val SPEC: Map<String, Spec> = mapOf(
            "astral.ornate" to Spec(mapOf("ui.style" to 1), listOf(false), listOf("sec:0", "sec:1", "sec:4")),
            "astral.palette" to Spec(mapOf("ui.style" to 1), listOf(1), probe = { "${Theme.persian}/${Integer.toHexString(Theme.BG)}/${Integer.toHexString(Theme.accent)}" }),
            "theme.preset" to Spec(vals = listOf(1, 3, 5), probe = { Integer.toHexString(M3.c.primary) }),
            "theme.accent2" to Spec(vals = listOf(RED), probe = { Integer.toHexString(Theme.accent2) }),
            "theme.nebula" to Spec(mapOf("ui.style" to 1, "ui.mode" to 2), listOf("-65536,-16711936,-16776961"), listOf("sec:0", "sec:1", "sec:2")),
            "theme.bg" to Spec(mapOf("ui.style" to 1, "ui.mode" to 2), listOf(0xFF402010.toInt()), listOf("sec:0", "sec:1")),
            "theme.dynamic" to Spec(vals = listOf(false), hook = { Theme.dynamicPalette = IntArray(8) { 0xFF2E7D32.toInt() + it * 0x0A0A }; M3.wallpaper = intArrayOf(0xFF2E7D32.toInt(), 0xFF6A1B9A.toInt(), 0xFFF9A825.toInt(), 0xFF00838F.toInt()) }, probe = { Integer.toHexString(M3.c.primary) }),
            "home.hidden" to Spec(mapOf(Home13.KEY_LAYOUT to "classic"), listOf(TodayCards.order(host.settings).take(3).joinToString(",")), listOf("sec:0")),
            "home13.order" to Spec(vals = listOf("month,today,scene", "prayer,scene,today"), sfs = listOf("sec:0")),
            "cd.items" to Spec(vals = listOf("1|آزمون روزشمار|0|2461390|2461420|0|1"), sfs = listOf("page:countdown", "sec:0")),
            "notes.items" to Spec(vals = listOf("1|1|0|1797791400000|یادداشت آزمون|متن"), sfs = listOf("page:notes")),
            "pcal.items" to Spec(vals = listOf("1|رویداد آزمون|0|1405|10|1|1|0", "2|رویداد آزمون|0|1405|9|30|1|0"), sfs = listOf("sec:1", "sec:0", "page:events")),
            "n8.wxcode" to Spec(mapOf("n8.wxat" to clock.toString()), listOf(61, 95, 71, 0), listOf("sec:0", "sec:0:L1", "sec:0:L3")),
            "place.cc" to Spec(mapOf("place.countryFa" to "", "place.sub" to "برلین", Home13.KEY_LAYOUT to "classic"), listOf("DE"), listOf("sec:0", "page:qibla")),
            "place.id" to Spec(vals = listOf("112931"), probe = { fresh { m -> ir.nojum.calendar.gfx.ui.feat.PlaceStore.init(Settings(m)); ir.nojum.calendar.gfx.ui.feat.PlaceStore.current.id }.also { ir.nojum.calendar.gfx.ui.feat.PlaceStore.init(host.settings) } }),
            "place.recent" to Spec(vals = listOf(listOf("5", "مشهد", "خراسان", "36.3", "59.6", "0", "Asia/Tehran", "IR").joinToString("\u001F")), probe = { ir.nojum.calendar.gfx.ui.feat.PlaceStore.recent().size }),
            "place.sub" to Spec(mapOf("place.countryFa" to "", "place.cc" to "DE", Home13.KEY_LAYOUT to "classic"), listOf("باواریا"), listOf("sec:0", "page:planetarium")),
            // pl.mag: the star limit only shows in the sky at night, and the page's window may be daylight at the gate clock → dedicated
            // probe: open the page (its onOpen reads the key), then paint the sky with the page's limit at a fixed Tehran night and
            // count the stars drawn (lit pixels; no lines/labels/meteors, so only stars and planets light up)
            "pl.mag" to Spec(vals = listOf(3.0f, 4.0f, 6.5f), probe = { home(); app.openFeature("planetarium"); frame(100)
                val lim = ir.nojum.calendar.gfx.ui.feat.Planetarium.opt.limitMag; home()
                val op = ir.nojum.calendar.gfx.ui.feat.SkyPainter.Opt(lines = false, names = false, conNames = false, grid = false, ecliptic = false, equator = false,
                    milky = false, limitMag = lim, meteors = false, cardinals = false)
                val night = java.time.ZonedDateTime.of(2026, 12, 22, 23, 0, 0, 0, java.time.ZoneId.of("Asia/Tehran")).toInstant().toEpochMilli()
                val im = BufferedImage(400, 400, BufferedImage.TYPE_INT_ARGB); val gg = AwtG2(im, 1f)
                ir.nojum.calendar.gfx.ui.feat.SkyPainter.paint(gg, 400f, 400f, night, ir.nojum.calendar.astro.Observer(35.6892, 51.389, 1200.0), ir.nojum.calendar.gfx.ui.feat.SkyCam(180.0, 60.0, 120.0), op)
                gg.g2.dispose(); var lit = 0; for (y in 0 until 400) for (x in 0 until 400) { val c = im.getRGB(x, y); if (((c shr 16 and 255) + (c shr 8 and 255) + (c and 255)) > 300) lit++ }
                "lim=$lim lit=$lit" }),
            "world.cc" to Spec(vals = listOf("DE", "US", "SA")),
            // v13.1.7 Hijri month names / marks and the 3D bright view
            "hijri.fullNames" to Spec(vals = listOf(false), probe = { Fa.hMonths.joinToString() }),
            "hijri.haramBadge" to Spec(vals = listOf(false), probe = { HijriMarks.header(host.settings, 1448, 7).joinToString() }),
            "hijri.season" to Spec(vals = listOf(false), probe = { HijriMarks.header(host.settings, 1448, 8).joinToString() }),
            "hijri.len" to Spec(vals = listOf(false), probe = { HijriMarks.header(host.settings, 1448, 6).joinToString() }),
            "hijri.bayz" to Spec(vals = listOf(true), probe = { (0 until 420).sumOf { HijriMarks.day(host.settings, 2461000 + it).size } }),
            "hijri.qadr" to Spec(vals = listOf(false), probe = { (0 until 420).sumOf { HijriMarks.day(host.settings, 2461000 + it).size } }),
            "sky3d.bright" to Spec(vals = listOf(false), probe = { Sky3dPref.sync(kv) }),
            "ui.startPage" to Spec(vals = listOf("qibla", "prayer"), probe = { home(); val r = app.openStartPage(); home(); r }),
            "mig.v" to Spec(vals = listOf(0, 1), probe = { fresh { m -> Theme.load(Settings(m)); "${m.raw(Home13.KEY_LAYOUT)}/${m.raw("n12.style")}" }.also { Theme.load(host.settings) } }),
            "mig.v9" to Spec(vals = listOf(true), probe = { fresh { m -> m.put("theme.accent", RED); Theme.load(Settings(m)); m.raw("theme.accent") }.also { Theme.load(host.settings) } }),
            "nt.bg.m109" to Spec(vals = listOf(true), probe = { fresh { m -> m.put("nt.bg", 1); Notif13.bgSetting(m) } }),
            "first.perms.asked" to Spec(vals = listOf(true), probe = { launch(emptySet(), emptyMap()) }),
            "mig.1311.place" to Spec(vals = listOf(true), probe = { launch(setOf("place.name"), mapOf("first.perms.asked" to true, "place.name" to "کرج")) }),
            "place.manual" to Spec(vals = listOf(true), probe = { launch(setOf("place.name"), mapOf("first.perms.asked" to true, "place.name" to "کرج")) }),
            "place.prev.name" to Spec(mapOf("place.unconfirmed" to true), listOf("شیراز"), listOf("sec:4")),
            "place.prev.lat" to Spec(vals = listOf(36.3f), probe = { restore("place.prev.lat") }),
            "place.prev.lon" to Spec(vals = listOf(59.6f), probe = { restore("place.prev.lon") }),
            "place.prev.tz" to Spec(vals = listOf("Asia/Dubai"), probe = { restore("place.prev.tz") }),
            "place.prev.cc" to Spec(vals = listOf("AE"), probe = { restore("place.prev.cc") }),
            "place.prev.id" to Spec(vals = listOf("77"), probe = { restore("place.prev.id") }),
            "day.view" to Spec(mapOf(Home13.KEY_LAYOUT to "classic"), listOf(1), listOf("sec:0"), hook = { CleanHome.view = 2 }),
            "font.customName" to Spec(mapOf("font.custom" to "/tmp/none.ttf"), listOf("قلم آزمون"), listOf("grp:text")),
            "notif.tmrwHour" to Spec(mapOf("notif.tmrw" to 4, Home13.KEY_LAYOUT to "classic"), listOf(8, 3), listOf("sec:0")),
            "refr.p" to Spec(mapOf("refr.model" to 2), listOf(900f), probe = { ir.nojum.calendar.gfx.ui.feat9.V121.pressure }),
            "refr.t" to Spec(mapOf("refr.model" to 2), listOf(30f), probe = { ir.nojum.calendar.gfx.ui.feat9.V121.temperature }),
            "sco.view" to Spec(vals = listOf(1, 2), sfs = listOf("page:scorpio")),
            "notif.iconShape" to Spec(mapOf("notif.iconStyle" to 6), listOf(3, 9), probe = { StatusIcon.shapeFor(kv) }),
            "notif.iconSrc" to Spec(vals = listOf(1), probe = { StatusIcon.shapeFor(kv) }),
            "notif.iconCal" to Spec(vals = listOf(1, 2), probe = { StatusBar.mainKind(kv) }),
            "n8.mode" to Spec(mapOf("n12.style" to 1), listOf(0), probe = { Notif13.mergedCard(kv) }),
            "n12.style" to Spec(mapOf("n8.mode" to 0), listOf(1), probe = { Notif13.mergedCard(kv) }),
            "sal.file" to Spec(mapOf("sal.on" to true), listOf("/etc/hostname"), probe = { Notif13.salawatFile(kv) }),
            "snooze.items" to Spec(vals = listOf("1797791400000|101|prayer|a|b|c|d|e|f|g|h"), probe = { Notif13.snoozes(kv).size }),
            "notif.align" to Spec(vals = listOf(1, 2), sfs = listOf("x:notif")),
            "notif.size" to Spec(vals = listOf(3, 0), sfs = listOf("x:notif")),
            "notif.bg" to Spec(vals = listOf(2, 3), sfs = listOf("x:notif")),
            "notif.mode2" to Spec(vals = listOf(2), sfs = listOf("x:notif")),
        )
        // 2) per key
        val rows = File(a[0]).readLines().filter { it.isNotBlank() }.map { it.split('\t') }
        val res = StringBuilder(); var pass = 0; val fails = ArrayList<String>(); val unreached = ArrayList<String>()
        var nk = 0
        for (r in rows) { if (++nk % 20 == 0) println("keys $nk/${rows.size} pass=$pass"); val k = r[0]; val typ = r.getOrElse(1) { "" }; val def = r.getOrElse(2) { "" }; val cands = r.getOrElse(3) { "" }.split('|').filter { it.isNotBlank() }
            if (k in MARKERS) { res.append("$k\tmarker\t-\t-\n"); continue }
            val sp = SPEC[k]; specKey = k
            if (sp?.probe != null) { val saved = sp.ctx.keys.associateWith { mem.raw(it) }; for ((a1, b1) in sp.ctx) mem.put(a1, b1); sp.hook?.invoke(); apply()
                probeVal = null; val before = sp.probe.invoke(); var hit: String? = null
                for (v in sp.vals ?: emptyList()) { kv.put(k, v); apply(); probeVal = v; val after = sp.probe.invoke(); probeVal = null; if (after != before) { hit = "probe $before → $after ← $v"; break } }
                kv.put(k, null); for ((a1, b1) in saved) mem.put(a1, b1); apply()
                if (hit != null) { pass++; res.append("$k\tpass\t$hit\tprobe\n") } else { fails += k; res.append("$k\tNO EFFECT\tprobe=$before\t${sp.vals}\n") }
                continue }
            val sfs = (sp?.sfs ?: surfaces.filter { k in (reads[it] ?: emptySet()) }.sortedBy { if (it.startsWith("x")) -1 else if (it.startsWith("grp")) 1 else if (it.startsWith("sec")) 0 else 2 }.take(10))
            if (sfs.isEmpty()) { unreached += k; res.append("$k\tunreached\t-\t-\n"); continue }
            val savedCtx = (sp?.ctx ?: emptyMap()).keys.associateWith { mem.raw(it) }
            if (sp != null && (sp.ctx.isNotEmpty() || sp.hook != null)) { for ((a1, b1) in sp.ctx) mem.put(a1, b1); sp.hook?.invoke(); apply(); for (sf in sfs) base[sf] = render(sf); for (sf in sfs) textOnly.remove(sf) }
            val vals: List<Any> = when (typ) {
                "bool" -> if (def == "true") listOf(false) else if (def == "false") listOf(true) else listOf(true, false)
                "int" -> { val d = def.toIntOrNull(); (cands.mapNotNull { it.toIntOrNull() } + listOfNotNull(d?.plus(1), d?.minus(1)) + listOf(0, 1, 2, 3, 5, 10, 30, 100)).filter { it != d }.distinct().take(8) }
                "float" -> { val d = def.removeSuffix("f").toFloatOrNull(); (cands.mapNotNull { it.removeSuffix("f").toFloatOrNull() } + listOfNotNull(d?.times(1.5f), d?.times(.5f)) + listOf(0f, 1f, .5f, 1.4f, 20f)).filter { it != d }.distinct().take(7) }
                else -> { val d = def.trim('"'); (cands.map { it.trim('"') } + listOf("x", "classic", "1", "0")).filter { it != d }.distinct().take(8) }
            }
            val vals2 = sp?.vals ?: vals
            var hit: String? = null
            loop@ for (v in vals2) { curKV = "$k=$v"; kv.put(k, v); apply()
                for (sf in sfs) { val s = render(sf); if (!s.startsWith("ERR") && cmp(sf, s)) { hit = "$sf ← $v"; break@loop } } }
            kv.put(k, null); for ((a1, b1) in savedCtx) mem.put(a1, b1); if (sp?.hook != null) { CleanHome.view = 0; Theme.dynamicPalette = null; M3.wallpaper = null }; apply()
            if (sp != null && (sp.ctx.isNotEmpty() || sp.hook != null)) for (sf in sfs) base[sf] = render(sf)
            if (hit != null) { pass++; res.append("$k\tpass\t$hit\t${sfs.size}\n")
                val sf = hit.substringBefore(" ←"); val now = render(sf); if (now != base[sf]) base[sf] = now }   // re-baseline if a cache kept the old value
            else { fails += k; res.append("$k\tNO EFFECT\t${sfs.joinToString(",")}\t${vals2.joinToString(",")}\n") }
        }
        File(out, "settings_runtime.tsv").writeText(res.toString())
        println("settings runtime: ${rows.size} keys, pass=$pass, no-effect=${fails.size}, unreached=${unreached.size}, markers=${MARKERS.size}")
        if (fails.isNotEmpty()) println("  NO EFFECT: " + fails.joinToString(" "))
        if (unreached.isNotEmpty()) println("  UNREACHED (no rendered surface reads it): " + unreached.joinToString(" "))
        System.exit(0)
    }
}
