package ir.nojum.calendar.test.shots

import ir.nojum.calendar.gfx.data.*
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.test.f.AwtG2
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/**
 * 13.2.3 screenshot set for visual review (owner: «look at the rendered screens before any release»). Renders with the app's own
 * painters through the JVM G2 backend (AwtG2), 1080×2400 px at 2.625 px/dp (411 dp wide), light and dark, font scale 1.0 and 1.3,
 * for a normal day (23 Dey 1405 = 2027-01-13), 11 Dey 1405 (2027-01-01, Friday, holiday, many occasions) and 16 Dey 1405
 * (2027-01-06, long occasion titles on the Today card).
 *
 * Also collects every text drawn on every screen (for test/ui/strings_gate.sh): <out>/texts.tsv = screen \t text.
 *
 * The STANDARD date notification is made of system TextViews on the phone; here it is drawn by [StdMock] from the same strings
 * (StdNotif.compose) in the same order and sizes as res/layout/n12_date_*.xml — a mock of the system layout, labelled as such.
 * The picture notification and the widgets are the app's own painters (exact).
 */
object Shots {
    const val PX_W = 1080; const val PX_H = 2400; const val D = 2.625f
    val W = PX_W / D; val H = PX_H / D
    class Host(override val settings: Settings) : UiHost { override fun toast(s: String) { println("toast: $s") }; override fun action(name: String, arg: String) = true }
    lateinit var out: File
    val texts = StringBuilder()
    var only: Set<String>? = null

    @JvmStatic fun main(a: Array<String>) {
        out = File(a[0]); out.mkdirs(); only = a.getOrNull(1)?.takeIf { it != "all" }?.split(',')?.toSet()
        Real.install(); Real.warmUp(); Notif13.zone = java.time.ZoneId.of("Asia/Tehran"); java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Tehran"))
        try { ir.nojum.calendar.places.Sql12.backend = ir.nojum.calendar.test.v12.SqlJvm() } catch (_: Throwable) {}
        try { ExtraOccasions.source = { ir.nojum.calendar.gfx.ui.feat9.ExtraOccMain.of(it) } } catch (t: Throwable) { println("extra occasions: $t") }
        val days = listOf("normal-1405-10-23" to ms(2027, 1, 13), "holiday-1405-10-11" to ms(2027, 1, 1), "1405-10-16" to ms(2027, 1, 6))
        for ((dn, at) in days) for (dark in listOf(false, true)) for (fs in listOf(1f, 1.3f)) {
            val tag = dn + "_" + (if (dark) "dark" else "light") + "_fs" + (if (fs == 1f) "100" else "130")
            if (a.size > 2 && !tag.contains(a[2])) continue
            try { run(tag, dn, at, dark, fs) } catch (t: Throwable) { println("FAIL $tag: $t"); t.printStackTrace() }
        }
        File(out, "texts.tsv").writeText(texts.toString())
        println("shots in $out")
    }
    fun ms(y: Int, m: Int, d: Int) = java.time.ZonedDateTime.of(y, m, d, 10, 30, 0, 0, java.time.ZoneId.of("Asia/Tehran")).toInstant().toEpochMilli()

    fun run(tag: String, dn: String, at: Long, dark: Boolean, fs: Float) {
        val kv = MemKV(); kv.put("place.name", "تهران"); kv.put("place.lat", 35.6892f); kv.put("place.lon", 51.3890f); kv.put("place.tz", "Asia/Tehran")
        kv.put("ui.mode", if (dark) 2 else 1); kv.put("font.scale", fs); kv.put("first.perms.asked", true); kv.put("theme.src", 1)
        val host = Host(Settings(kv)); Ui.host = host; Settings.primary = host.settings
        val app = NojumApp(host); app.nowMs = { at }; AppClock.src = { at }
        val img = BufferedImage(PX_W, PX_H, BufferedImage.TYPE_INT_ARGB)
        fun g() = AwtG2(img, D)
        fun frame(n: Int = 1) { repeat(n) { Ui.now = at + (Ui.now - at + 16).coerceAtLeast(16); Ui.dt = .016f; val gg = g(); Measure.g = gg; app.draw(gg); gg.g2.dispose() } }
        fun settle() { repeat(30) { frame(); Thread.sleep(25) } }
        fun shot(name: String) {
            if (only != null && only!!.none { name.startsWith(it) }) return
            val gg = g(); Measure.g = gg; AwtG2.Check.reset(); AwtG2.Check.on = true; app.draw(gg); gg.g2.dispose(); AwtG2.Check.on = false
            for (t in AwtG2.Check.texts) texts.append(name).append('\t').append(t.s.replace('\n', ' ').replace('\t', ' ')).append('\n')
            ImageIO.write(img, "png", File(out, "${name}_$tag.png")); println("shot ${name}_$tag")
        }
        fun pages(name: String, n: Int) { shot("${name}_1"); for (k in 2..n) { if (!app.a11yScroll(1, false)) break; frame(3); shot("${name}_$k") } }
        Ui.now = at
        run { val gg = g(); Measure.g = gg; app.layout(W, H, 30f, 18f); gg.g2.dispose() }
        settle()
        val s = app.s; val jdn = DayCache.todayJdn(s, at)
        // ---- Today tab
        pages("01-today", 5)
        // ---- day details page
        Cal13.openDay(app, jdn); settle(); pages("02-daydetails", 6); app.back(); settle()
        // ---- occasion detail page: the entry of the day with the most sources (a supplementary one when present)
        val ev = Tri.events(jdn); val ex = Tri.extraDay(jdn)
        val entries = OccUi.merge(ev + ex.filter { !ExtraOccList.isMonthLong(it) })
        entries.maxByOrNull { e -> e.members.sumOf { OccUi.sources(it).size } * 10 + e.members.size }?.let { e -> OccUi.detail(app, e); settle(); pages("03-occasion", 3); app.back(); settle() }
        entries.firstOrNull { it.alternative }?.let { e -> OccUi.detail(app, e); settle(); pages("03b-occasion-alt", 2); app.back(); settle() }
        // ---- calendar tab (month card, selected day card)
        app.select(1); settle(); pages("04-calendar", 2); app.select(0); settle()
        // ---- سعد و نحس
        app.openFeature("saad122"); repeat(60) { frame(); Thread.sleep(40) }; pages("05-saad", 7); app.back(); settle()
        // ---- tasks page (not redesigned in 13.2.3 — for review only)
        app.openFeature("todo"); settle(); pages("06-tasks", 2); app.back(); settle()
        // ---- collapsing title: the saad page at the offsets where the large title passes under the bar
        app.openFeature("saad122"); repeat(40) { frame(); Thread.sleep(30) }
        for ((i, d) in listOf(40f, 70f, 100f).withIndex()) { (app.topNode.kids.firstOrNull() as? ScrollView)?.let { it.pos = d }; frame(2); shot("07-collapse-$i") }
        app.back(); settle()
        // ---- notifications and widgets
        notifs(tag, s, at, dark)
    }

    fun notifs(tag: String, s: Settings, at: Long, dark: Boolean) {
        val t = Providers.today.today(at, s.lat.toDouble(), s.lon.toDouble(), "Asia/Tehran")
        val kv = s.kv
        val z = java.time.ZoneId.of("Asia/Tehran"); val d0 = java.time.Instant.ofEpochMilli(at).atZone(z).toLocalDate()
        val all = WLegacy.prayerTimes(s, at)
        val pts = all.filter { java.time.Instant.ofEpochMilli(it.second).atZone(z).toLocalDate() == d0 && it.first.name in setOf("FAJR", "SUNRISE", "DHUHR", "SUNSET", "MAGHRIB", "ISHA", "MIDNIGHT") }
            .map { Triple(NotifV8.SHORT[it.first.name] ?: it.first.titleFa, DateFmt.digits(Notif13.fmtTime(it.second)), it.second) }
        val next = pts.indexOfFirst { it.third - at >= 30_000L }
        val jal = "${Fa.d(t.jalali.d)} ${Fa.months[t.jalali.m - 1]} ${Fa.d(t.jalali.y)}"; val greg = "${Fa.d(t.gregorian.d)} ${Fa.gMonths[t.gregorian.m - 1]} ${Fa.d(t.gregorian.y)}"
        val hij = "${Fa.d(t.hijri.d)} ${Fa.hMonths[t.hijri.m - 1]} ${Fa.d(t.hijri.y)}"
        val m = StdNotif.compose(kv, t, pts, next, 0, Fa.weekdays[t.weekday] + " " + jal, listOf(hij, greg), "", true, 1f)
        for (t2 in listOf(m.title, m.sub) + m.occHoliday + m.occOther + m.detail + m.prayers.map { it.first + " " + it.second }) texts.append("notif-std\t").append(t2).append('\n')
        val ink = NotifInk.of(dark)
        for (big in listOf(false, true)) {
            val img = BufferedImage(PX_W, if (big) 1500 else 420, BufferedImage.TYPE_INT_ARGB); val g = AwtG2(img, D); Measure.g = g
            StdMock.draw(g, PX_W / D, m, ink, big)
            g.g2.dispose(); ImageIO.write(img, "png", File(out, "08-notif-standard-${if (big) "expanded" else "collapsed"}_$tag.png"))
        }
        // picture notification (notif.render 1): the app's painter
        try {
            val c = Notif13.cfg(kv); val mm = Notif13.build(kv, t, pts, at); val p = Notif13.pal(c, dark, NotifInk.of(false).primary)
            for (big in listOf(false, true)) {
                val wDp = 360f; val img = BufferedImage((wDp * D).toInt(), ((if (big) 300 else 80) * D).toInt(), BufferedImage.TYPE_INT_ARGB); val g = AwtG2(img, D); Measure.g = g
                g.rect(0f, 0f, wDp, if (big) 300f else 80f, NotifInk.refBg(dark))
                g.save(); g.translate(12f, 6f); if (big) Notif13.paintExpanded(g, wDp - 24f, c, mm, p) else Notif13.paintCollapsed(g, wDp - 24f, c, mm, p); g.restore()
                g.g2.dispose(); ImageIO.write(img, "png", File(out, "09-notif-picture-${if (big) "expanded" else "collapsed"}_$tag.png"))
            }
        } catch (e: Throwable) { println("picture notif: $e") }
    }
}

/** Mock of res/layout/n12_date_*.xml (system TextViews, Notification.Title appearance ≈ 14 sp; sizes from NText.style). */
object StdMock {
    fun draw(g: G2, w: Float, m: StdNotif.Model, k: NotifInk.Ink, big: Boolean) {
        val bg = NotifInk.refBg(k.dark); val hdr = if (big) 1500f / Shots.D else 420f / Shots.D
        g.rect(0f, 0f, w, hdr, bg)
        val pad = 16f; var y = 16f
        // system header row (app icon + app name) as drawn by the system
        g.circle(w - pad - 8f, y + 8f, 8f, k.primary); g.text("نجوم", w - pad - 24f, y + 8f, 12f, k.onSurfaceVariant, 1, 0); y += 28f
        val right = w - pad; val inner = w - 2 * pad
        if (big) { // header: big day number + title / sub
            val dayW = maxOf(44f, g.textWidth(m.day, 34f, 1)) + 10f
            g.text(m.day, right - dayW / 2 + 5f, y + 24f, 34f, if (m.red) k.error else k.primary, 0, 1)
            g.textFit(m.title, right - dayW, y + 12f, inner - dayW, 14.5f, if (m.red) k.error else k.onSurface, 1, 1)
            g.textFit(m.sub, right - dayW, y + 34f, inner - dayW, 13.5f, k.onSurface, 1, 0); y += 56f
            // prayer rows
            val rows = if (m.split) listOf(m.prayers.take(m.row1), m.prayers.drop(m.row1)) else listOf(m.prayers)
            var idx = 0
            for (r in rows) { if (r.isEmpty()) continue; val cw = inner / r.size
                for ((i, p) in r.withIndex()) { val cx = right - cw * (i + .5f); val hot = idx == m.next
                    if (hot) g.rrect(cx - cw / 2 + 2f, y, cw - 4f, 44f, 14f, k.primaryContainer)
                    g.textFit(p.first, cx, y + 13f, cw - 6f, 12f, if (hot) k.onPrimaryContainer else k.onSurface, 0, 0, 1f)
                    g.textFit(p.second, cx, y + 31f, cw - 6f, 14.5f, if (hot) k.onPrimaryContainer else k.onSurface, 0, 1, 1f); idx++ }
                y += 48f }
            y += 4f
            fun para(s: String, col: Int) { val ls = g.wrap(s, inner, 13.5f, 0); for (l in ls) { g.text(l, right, y + 10f, 13.5f, col, 1, 0); y += 20f } }
            for (o in m.occHoliday) para(o, k.error)
            for (o in m.occOther) para(o, k.onSurface)
            y += 4f
            for (d in m.detail) para(d, k.onSurface)
        } else {
            g.textFit(m.title, right, y + 10f, inner, 14.5f, if (m.red) k.error else k.onSurface, 1, 1)
            g.textFit(m.sub, right, y + 32f, inner, 13.5f, k.onSurface, 1, 0)
        }
        g.text("(نمای شبیه‌سازی‌شده‌ی چیدمان سیستمی)", 8f, hdr - 10f, 9f, k.onSurfaceVariant, -1, 0)
    }
}
