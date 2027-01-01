package ir.nojum.calendar.test.ui

import ir.nojum.calendar.gfx.data.*
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.test.f.AwtG2
import java.awt.image.BufferedImage
import java.io.File

/**
 * 13.2.3 user-visible strings gate. Renders (headless, the app's own painters through AwtG2) the five tabs, the day details page,
 * every occasion detail page of 11 Dey 1405, and every registered feature page, scrolling each to its end, and checks every text drawn:
 *   address (http / www / bare domain), English enum label (GOOD/BAD/NEUTRAL), code / class / file / library names, «•»/«·» beside a
 *   digit, nested or parenthetical repetition, Latin run not isolated inside Persian text.
 * The screens rebuilt in 13.2.3 (STRICT) fail the gate on any finding; every other screen is listed in <out>/strings_report.tsv as
 * work left for 13.3.0 (the full UI rewrite) and does not fail it.
 */
object StringsGate {
    class Host(override val settings: Settings) : UiHost { override fun toast(s: String) {}; override fun action(name: String, arg: String) = true }
    val STRICT = setOf("tab:0", "tab:1", "day", "occasion", "page:saad122")

    @JvmStatic fun main(a: Array<String>) {
        val out = File(a.getOrElse(0) { "/tmp/stringsgate" }); out.mkdirs(); val all = a.getOrNull(1) != "strict"
        Real.install(); Real.warmUp(); Notif13.zone = java.time.ZoneId.of("Asia/Tehran")
        try { ir.nojum.calendar.places.Sql12.backend = ir.nojum.calendar.test.v12.SqlJvm() } catch (_: Throwable) {}
        try { ExtraOccasions.source = { ir.nojum.calendar.gfx.ui.feat9.ExtraOccMain.of(it) } } catch (_: Throwable) {}
        val at = java.time.ZonedDateTime.of(2027, 1, 1, 10, 30, 0, 0, java.time.ZoneId.of("Asia/Tehran")).toInstant().toEpochMilli()
        val kv = MemKV(); kv.put("place.name", "تهران"); kv.put("place.lat", 35.6892f); kv.put("place.lon", 51.3890f); kv.put("place.tz", "Asia/Tehran"); kv.put("ui.mode", 2); kv.put("first.perms.asked", true)
        val host = Host(Settings(kv)); Ui.host = host; Settings.primary = host.settings
        val app = NojumApp(host); app.nowMs = { at }; AppClock.src = { at }
        val img = BufferedImage(412, 900, BufferedImage.TYPE_INT_ARGB)
        fun g() = AwtG2(img, 1f)
        fun frame(n: Int = 1) { repeat(n) { Ui.now += 16; Ui.dt = .016f; val gg = g(); Measure.g = gg; app.draw(gg); gg.g2.dispose() } }
        fun settle(k: Int = 12) { repeat(k) { frame(); Thread.sleep(15) } }
        Ui.now = at; run { val gg = g(); Measure.g = gg; app.layout(412f, 900f, 30f, 18f); gg.g2.dispose() }; settle(30)
        val found = LinkedHashMap<String, MutableList<String>>(); val report = StringBuilder()
        fun collect(screen: String) {
            var pages = 0
            do { val gg = g(); Measure.g = gg; AwtG2.Check.reset(); AwtG2.Check.on = true; app.draw(gg); gg.g2.dispose(); AwtG2.Check.on = false
                for (t in AwtG2.Check.texts) { val p = UiText.problems(t.s); if (p.isNotEmpty()) found.getOrPut(screen) { ArrayList() } += "${p.joinToString(",")}\t${t.s.replace('\n', ' ')}" }
                pages++ } while (pages < 10 && app.a11yScroll(1, false).also { if (it) frame(2) })
        }
        for (i in 0..4) { app.select(i); settle(); collect("tab:$i") }
        app.select(0); settle()
        val jdn = DayCache.todayJdn(app.s, at)
        Cal13.openDay(app, jdn); settle(20); collect("day"); app.back(); settle()
        val ev = Tri.events(jdn); val ex = Tri.extraDay(jdn)
        for (e in OccUi.merge(ev + ex.filter { !ExtraOccList.isMonthLong(it) })) { OccUi.detail(app, e); settle(4); collect("occasion"); app.back(); settle(2) }
        val ids = if (!all) listOf("saad122") else (try { val c9 = Class.forName("ir.nojum.calendar.gfx.ui.feat9.Index9"); val i9 = c9.getField("INSTANCE").get(null)
            (c9.getMethod("getAll").invoke(i9) as List<*>).map { f -> f!!.javaClass.getMethod("getId").invoke(f) as String } } catch (_: Throwable) { emptyList() }) +
            (try { val c = Class.forName("ir.nojum.calendar.gfx.ui.feat.FeatureIndex"); val fi = c.getField("INSTANCE").get(null)
                (c.getMethod("getAll").invoke(fi) as List<*>).map { f -> f!!.javaClass.getMethod("getId").invoke(f) as String } } catch (_: Throwable) { emptyList() })
        for (id in ids.distinct()) { try { app.openFeature(id); settle(if (id == "saad122") 60 else 6); if (id == "saad122") repeat(40) { frame(); Thread.sleep(30) }; collect("page:$id") } catch (t: Throwable) { println("page $id: $t") }
            var n = 0; while (app.currentFeature != null && n++ < 4) { app.back(); frame(2) } }
        var strict = 0; var other = 0
        for ((sc, l) in found) { val u = l.distinct(); val st = sc in STRICT
            for (x in u) { report.append(if (st) "STRICT" else "later").append('\t').append(sc).append('\t').append(x).append('\n'); if (st) { strict++; println("FAIL $sc\t$x") } else other++ } }
        File(out, "strings_report.tsv").writeText(report.toString())
        println("strings gate: ${found.size} screens with findings; strict findings $strict, other screens (13.3.0) $other → ${out}/strings_report.tsv")
        if (strict > 0) { println("STRINGS GATE FAILED"); System.exit(1) } else println("STRINGS GATE OK")
    }
}
