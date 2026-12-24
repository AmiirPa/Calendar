package ir.nojum.calendar.test.v13

import ir.nojum.calendar.gfx.data.Providers
import ir.nojum.calendar.gfx.data.Real
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.feat.FeatureIndex
import ir.nojum.calendar.gfx.ui.feat.PlaceStore
import ir.nojum.calendar.test.f.AwtG2
import java.awt.image.BufferedImage

/**
 * v13.1.5 gate — no default city (owner: «شهر پیش‌فرض نباشد؛ تهران هیچ‌جا نباشد»).
 *  1. a fresh install has no place (no name, no coordinates, no zone written; Settings.hasPlace / PlaceStore.has false);
 *  2. nothing location-based is computed: TodayInfo has no sun / prayer minute and no planetary hour, PrayerCalc has no time;
 *  3. nothing location-based is rendered: Home, every location page (empty state «شهر را انتخاب کنید»), every widget kind and
 *     the notification previews show no clock time for a prayer / sunrise and no city name; location widgets say «شهر را انتخاب کنید»;
 *  4. every feature page opens without a crash while no city is chosen (pages that read the place are listed);
 *  5. choosing a city makes everything work: prayer times, home prayer tile, widgets show the times and the city.
 * The static half (no hard-coded default coordinates in src/, adhan / alarms gated) is test/v13/nocity_gate.sh.
 */
object NoCityTest {
    class Host(override val settings: Settings) : UiHost { override fun toast(s: String) {} }
    private var fail = 0
    private fun check(ok: Boolean, what: String) { if (ok) println("ok   $what") else { fail++; println("FAIL $what") } }
    private val TIME = Regex("[0-9۰-۹]{1,2}[:：][0-9۰-۹]{2}")

    @JvmStatic fun main(a: Array<String>) {
        Real.install(); Real.warmUp()
        try { ir.nojum.calendar.places.Sql12.backend = ir.nojum.calendar.test.v12.SqlJvm() } catch (_: Throwable) {}
        val part = System.getProperty("part") ?: "all"   // all | base | pages | city — the gate runs the parts in separate JVMs
        fun on(p: String) = part == "all" || part == p
        val clock = System.getProperty("now")?.toLong() ?: 1795069800000L   // 2026-11-19 (a fixed day; not a place)

        // ---- 1. fresh install
        val kv = MemKV()
        val dialogs = LaunchPolicy.coldStart(kv, { kv.raw(it) != null }, "Europe/Berlin")
        check(dialogs.isEmpty(), "fresh install: no dialog")
        val placeKeys = kv.keys().filter { it.startsWith("place.") }
        check(placeKeys.isEmpty(), "fresh install writes no place key (got $placeKeys)")
        val s = Settings(kv); Settings.primary = s
        check(!s.hasPlace && s.placeName.isEmpty() && s.lat.isNaN() && s.lon.isNaN(), "fresh install: no city, no coordinates")
        PlaceStore.init(s)
        check(!PlaceStore.has && PlaceStore.current.name.isEmpty() && PlaceStore.current.lat.isNaN(), "PlaceStore: no place")
        check(WLegacy.zone(s) == java.time.ZoneId.systemDefault(), "zone without a city = the device zone (${WLegacy.zone(s)})")

        // ---- 2. no location value computed
        val t = Providers.today.today(clock, s.lat.toDouble(), s.lon.toDouble(), WLegacy.zone(s).id)
        check(t.sunrise < 0 && t.sunset < 0 && t.noon < 0 && t.isha < 0 && t.prayer.all { it.minutesOfDay < 0 }, "TodayInfo: no sun / prayer minute")
        check(t.planetaryHourFa.trim() == "—" || t.planetaryHourFa.isBlank(), "TodayInfo: no planetary hour («${t.planetaryHourFa}»)")
        check(t.jalali.y in 1400..1500 && t.occasions.isNotEmpty(), "TodayInfo: the date and occasions still work")
        val pd = ir.nojum.calendar.cal.PrayerCalc.compute(t.let { ir.nojum.calendar.cal.Jalali.toJdn(it.jalali.y, it.jalali.m, it.jalali.d) }, Double.NaN, Double.NaN)
        check(pd.minutes.isEmpty() && pd.epochMillis.values.all { it == Long.MIN_VALUE }, "PrayerCalc(NaN): no time")
        check(WLegacy.prayerTimes(s, clock).isEmpty(), "prayer plan (adhan / widgets): empty")

        // ---- 3. rendering
        val host = Host(s); Ui.host = host
        val app = NojumApp(host); app.nowMs = { clock }
        val pxW = 1080; val pxH = 2340; val sc = pxW / 412f
        val img = BufferedImage(pxW, pxH, BufferedImage.TYPE_INT_ARGB)
        fun frame(ms: Long) { var left = ms; while (left > 0) { val d = minOf(16L, left); Ui.now += d; Ui.dt = d / 1000f; val gg = AwtG2(img, sc); Measure.g = gg; app.draw(gg); gg.g2.dispose(); left -= d } }
        fun texts(): List<String> { val gg = AwtG2(img, sc); Measure.g = gg; AwtG2.Check.reset(); AwtG2.Check.on = true; app.draw(gg); AwtG2.Check.on = false; gg.g2.dispose(); return AwtG2.Check.texts.map { it.s } }
        run { val gg = AwtG2(img, sc); Measure.g = gg; app.layout(412f, pxH / sc, 30f, 18f); gg.g2.dispose() }
        frame(400)
        if (on("base")) {
        // the whole home, scrolled through
        val home = ArrayList<String>()
        for (k in 0 until 6) { home += texts(); app.touch(TouchEvent(Ev.DOWN, 200f, 700f, Ui.now)); var y = 700f
            for (i in 1..12) { frame(16); y -= 50f; app.touch(TouchEvent(Ev.MOVE, 200f, y, Ui.now)) }; Ui.now += 400; app.touch(TouchEvent(Ev.UP, 200f, y, Ui.now)); frame(600) }
        check(home.any { it.contains(NoCity.TITLE) }, "home: «${NoCity.TITLE}» shown")
        check(home.any { it.contains("شهر خود را انتخاب کنید") }, "home: first-run city offer (card, not a dialog)")
        check(app.dialogCount == 0, "home: no dialog")
        val homeTimes = home.filter { TIME.containsMatchIn(it) }
        check(homeTimes.isEmpty(), "home: no clock time drawn (got ${homeTimes.take(5)})")
        // sky tab + simple mode
        app.select(2); frame(600); val sky = texts()
        check(sky.any { it.contains(NoCity.TITLE) } && sky.none { it.contains("طلوع ") && TIME.containsMatchIn(it) }, "sky tab: rise/set → «${NoCity.TITLE}»")
        app.select(0); frame(300)
        kv.put("ui.simple", true); Simple.on = true; app.restyle(); frame(500)
        val simple = ArrayList<String>(); for (k in 0 until 3) { simple += texts(); app.touch(TouchEvent(Ev.DOWN, 200f, 700f, Ui.now)); var y = 700f
            for (i in 1..12) { frame(16); y -= 50f; app.touch(TouchEvent(Ev.MOVE, 200f, y, Ui.now)) }; Ui.now += 400; app.touch(TouchEvent(Ev.UP, 200f, y, Ui.now)); frame(600) }
        check(simple.any { it.contains(NoCity.TITLE) } && simple.none { TIME.containsMatchIn(it) }, "simple mode home: no adhan time, «${NoCity.TITLE}»")
        kv.put("ui.simple", false); Simple.on = false; app.restyle(); frame(300)
        }

        // ---- 4. every feature page (no crash; location pages show the empty state)
        if (on("pages")) {
        val all = (FeatureIndex.all.map { it.id } + ir.nojum.calendar.gfx.ui.feat9.Index9.all.map { it.id }).distinct()
        val from = (System.getProperty("from")?.toInt() ?: 0).coerceIn(0, all.size); val to = (System.getProperty("to")?.toInt() ?: all.size).coerceIn(from, all.size)
        val ids = all.subList(from, to); println("     pages $from..$to of ${all.size}")
        var crashes = 0; val gated = ArrayList<String>(); val noTitle = ArrayList<String>()
        for (id in ids) {
            try { app.openFeature(id); frame(700); val tx = texts()   // the page fully open (mid-slide the home under it is still drawn)
                if (tx.any { it.contains(NoCity.TITLE) }) gated += id
                else if (id in NoCity.PAGES) noTitle += id
                if (app.currentFeature == id) app.back(); frame(80); while (app.currentFeature != null) { app.back(); frame(40) }
            } catch (e: Throwable) { crashes++; println("  crash $id: $e"); while (app.currentFeature != null) app.back() }
        }
        check(crashes == 0, "all ${ids.size} feature pages open with no city ($crashes crash)")
        check(noTitle.isEmpty(), "location pages show «${NoCity.TITLE}» (missing: $noTitle)")
        println("     pages in the empty state while no city is chosen (${gated.size}): ${gated.sorted().joinToString(" ")}")
        }

        fun paint(w: Float, h: Float, f: (G2) -> Unit): List<String> { val k = 2.5f
            val im = BufferedImage((w * k).toInt(), (h * k).toInt(), BufferedImage.TYPE_INT_ARGB); val gg = AwtG2(im, k); Measure.g = gg
            AwtG2.Check.reset(); AwtG2.Check.on = true; try { f(gg) } finally { AwtG2.Check.on = false; gg.g2.dispose() }; return AwtG2.Check.texts.map { it.s } }
        if (on("base")) {
        // widgets: every v9 kind, the classic painters, simple widgets, clock-widget prayer style
        val wt = HashMap<String, List<String>>()
        for (k in WidgetsV9.KINDS) wt["v9:" + k.id] = paint(k.w.toFloat(), k.h.toFloat()) { g -> WStyle.themed(s) { WidgetsV9.paint(k.id, g, k.w.toFloat(), k.h.toFloat(), s, t) } }
        wt["w5:prayer"] = paint(320f, 110f) { g -> WStyle.themed(s) { WArt5.prayer(g, 320f, 110f, s) } }
        wt["w5:astro"] = paint(300f, 160f) { g -> WStyle.themed(s) { WArt5.astro(g, 300f, 160f, s) } }
        wt["w5:date"] = paint(300f, 130f) { g -> WStyle.themed(s) { WArt5.date(g, 300f, 130f, s) } }
        wt["w5:clockDate"] = paint(300f, 80f) { g -> kv.put("widget.detail", 1); WStyle.themed(s) { WArt5.clockDate(g, 300f, 80f, s) } }
        wt["simple2"] = paint(160f, 160f) { g -> Simple.paintWidget(g, 160f, 160f, s, t, clock, true) }
        wt["simple4"] = paint(320f, 160f) { g -> Simple.paintWidget(g, 320f, 160f, s, t, clock, false) }
        wt["simpleNotif"] = paint(360f, Simple.NOTIF_H) { g -> Simple.paintNotif(g, 360f, Simple.NOTIF_H, s, t, clock) }
        run { kv.put("widget.cstyle", 5)
            wt["clock12:prayer"] = paint(300f, 170f) { g -> WClock12.paint(g, 300f, 170f, s, t, clock, WLegacy.zone(s), false) } }
        val locKinds = setOf("v9:prayer6", "v9:prayer32", "v9:next", "w5:prayer", "simple2", "simple4", "simpleNotif", "clock12:prayer")
        for ((k, tx) in wt.toSortedMap()) {
            val times = tx.filter { TIME.containsMatchIn(it) }
            check(times.isEmpty(), "widget $k: no clock time (got ${times.take(3)})")
            if (k in locKinds) check(tx.any { it.contains(NoCity.TITLE) }, "widget $k: «${NoCity.TITLE}»")
        }
        for (ty in listOf("adhan", "preadhan", "hour")) { val m = NotifTypes.sample(s, ty, clock)
            check((m.title + m.body).let { !TIME.containsMatchIn(it) && it.contains(NoCity.TITLE) }, "notification sample $ty: no time, «${NoCity.TITLE}»") }

        }
        // ---- 5. choose a city → everything works
        if (on("city")) {
        val city = ir.nojum.calendar.places.PlaceDb.search("تبریز", 5).firstOrNull()
        check(city != null, "place search finds a city to choose")
        if (city != null) {
            PlaceStore.set(city)
            check(s.hasPlace && PlaceStore.has && s.placeName.isNotEmpty(), "after choosing «${city.displayName}»: hasPlace")
            val t2 = Providers.today.today(clock, s.lat.toDouble(), s.lon.toDouble(), WLegacy.zone(s).id)
            check(t2.sunrise in 0..1439 && t2.sunset in 0..1439 && t2.prayer.count { it.minutesOfDay >= 0 } >= 5, "after choosing: sunrise/sunset/prayers computed")
            check(WLegacy.prayerTimes(s, clock).size >= 10, "after choosing: prayer plan (adhan) has times")
            app.rebuild(); app.select(0); frame(400)
            val home2 = ArrayList<String>(); for (k in 0 until 6) { home2 += texts(); app.touch(TouchEvent(Ev.DOWN, 200f, 700f, Ui.now)); var y = 700f
                for (i in 1..12) { frame(16); y -= 50f; app.touch(TouchEvent(Ev.MOVE, 200f, y, Ui.now)) }; Ui.now += 400; app.touch(TouchEvent(Ev.UP, 200f, y, Ui.now)); frame(600) }
            check(home2.none { it.contains(NoCity.TITLE) } && home2.none { it.contains("شهر خود را انتخاب کنید") }, "after choosing: home has no empty state")
            check(home2.count { TIME.containsMatchIn(it) } >= 5, "after choosing: home shows prayer / sun times")
            check(home2.any { it.contains(city.displayName) }, "after choosing: home shows the city name")
            app.openFeature("prayer"); frame(300); val pr = texts(); while (app.currentFeature != null) { app.back(); frame(40) }
            check(pr.none { it.contains(NoCity.TITLE) } && pr.count { TIME.containsMatchIn(it) } >= 5, "after choosing: prayer page shows times")
            val w6 = paint(320f, 120f) { g -> WStyle.themed(s) { WidgetsV9.paint("prayer6", g, 320f, 120f, s, t2) } }
            check(w6.count { TIME.containsMatchIn(it) } >= 5 && w6.none { it.contains(NoCity.TITLE) }, "after choosing: prayer widget shows times")
            val wp = paint(320f, 110f) { g -> WStyle.themed(s) { WArt5.prayer(g, 320f, 110f, s) } }
            check(wp.any { it.contains(city.displayName) }, "after choosing: classic prayer widget names the city")
            val ad = NotifTypes.sample(s, "adhan", clock)
            check(TIME.containsMatchIn(ad.title + ad.body) && !(ad.title + ad.body).contains(NoCity.TITLE), "after choosing: adhan preview has the real time")
        }
        }
        println(if (fail == 0) "NOCITY GATE PASS" else "NOCITY GATE FAIL ($fail)"); if (fail != 0) System.exit(1)
    }
}
