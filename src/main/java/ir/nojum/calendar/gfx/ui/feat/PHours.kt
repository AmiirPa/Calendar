package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.astro.Observer
import ir.nojum.calendar.astro.RiseSet
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.ikh.PlanetaryHour
import ir.nojum.calendar.ikh.PlanetaryHours
import ir.nojum.calendar.ikh.Quality
import ir.nojum.calendar.ikh.SunDay
import java.time.LocalDate
import kotlin.math.*

/** Sunrise/sunset-based planetary-day helper shared by hours and month-ikh pages. */
object SunDays {
    private val cache = HashMap<String, SunDay?>()
    /** Planetary day starting at sunrise of [date] (local, current place). */
    fun of(date: LocalDate): SunDay? {
        val c = PlaceStore.current; val z = FT.zone(); val key = "$date|${c.lat}|${c.lon}|${z.id}"   // review 3-L9: keyed on the zone actually used (tz.override)
        synchronized(cache) { if (cache.containsKey(key)) return cache[key] }
        val obs = Observer(c.lat, c.lon, 0.0)
        val r = try {
            val a = RiseSet.of(ir.nojum.calendar.astro.Body.SUN, date, z, obs); val b = RiseSet.of(ir.nojum.calendar.astro.Body.SUN, date.plusDays(1), z, obs)
            if (a.rise != null && a.set != null && b.rise != null) SunDay(a.rise!!, a.set!!, b.rise!!, date.dayOfWeek) else null
        } catch (_: Exception) { null }
        synchronized(cache) { if (cache.size > 200) cache.clear(); cache[key] = r }
        return r
    }
}

/** hours: today's planetary hours (ساعات کواکب) with sa'd/nahs colouring. */
object HoursPage : FPage() {
    var dayOff = 0; var sel = -1

    override fun onOpen(app: NojumApp) { PlaceStore.init(app.s); sel = -1 }

    fun qColor(h: PlanetaryHour) = if (h.isDay) FW.AMBER else Theme.accent   // v12.2: no sa'd/nahs colouring (no verbatim source)

    override fun content(app: NojumApp): List<Node> {
        val z = FT.zone(); val now = Feat.now
        var base = FT.localDate(FT.todayJdn())
        SunDays.of(base)?.let { if (now < it.sunrise) base = base.minusDays(1) }
        val date = base.plusDays(dayOff.toLong())
        val day = SunDays.of(date) ?: return listOf(FW.errorCard("طلوع یا غروب رخ نمی‌دهد", "در این عرض جغرافیایی و این روز، خورشید طلوع یا غروب نمی‌کند و ساعات کواکب تعریف نمی‌شود."))
        val hrs = PlanetaryHours.hours(day)
        val cur = hrs.indexOfFirst { now >= it.start && now < it.end }
        if (dayOff == 0) expireAt(if (cur >= 0) hrs[cur].end else hrs.firstOrNull { it.start > now }?.start)   // review 3-L16
        val si = if (sel in 0..23) sel else if (cur >= 0) cur else 0
        val jdn = FT.jdnOf(day.sunrise + 3_600_000L, z)
        val out = ArrayList<Node>()
        out += FW.stepper(FT.jLong(jdn), if (dayOff == 0) "روز کواکبی جاری · ${PlaceStore.current.name}" else "از طلوع تا طلوع بعد · ${PlaceStore.current.name}",
            { dayOff--; sel = -1; refresh() }, { dayOff++; sel = -1; refresh() })
        // v12.0.4 view modes: «دایره» (24-hour dial) · «نوار زمانی» (sunrise→sunrise strip) · «فهرست» (lists only)
        val view = app.s.kv.int("hours.view", 0).coerceIn(0, 2)
        out += SelChips(listOf("دایره", "نوار زمانی", "فهرست"), view) { app.s.kv.put("hours.view", it); refresh() }
        val trad = FW.tradNote("ساعات نابرابر به ترتیب کلدانی (محاسبه‌ی طلوع و غروب). برای متن‌های منبع‌دار سعد و نحس، صفحه‌ی «سعد و نحس (با منبع)» را ببینید.")
        when (view) {
            0 -> out += GlassCard(Column(arrayListOf(dial(hrs, cur, si, day), trad), gap = 6f), pad = 12f, glow = qColor(hrs[si]))
            1 -> out += GlassCard(Column(arrayListOf(strip(hrs, cur, si, day), trad), gap = 6f), pad = 12f, glow = qColor(hrs[si]))
            else -> out += trad
        }
        out += detail(hrs[si], si == cur)
        out += FW.card(FW.title("ساعات روز", "طلوع ${FT.hm(day.sunrise, z)} تا غروب ${FT.hm(day.sunset, z)} · هر ساعت ${Fa.d(hrs[0].lengthMinutes.roundToInt())} دقیقه"), list(hrs, 0, cur, si), gap = 4f)
        out += FW.card(FW.title("ساعات شب", "غروب ${FT.hm(day.sunset, z)} تا طلوع ${FT.hm(day.nextSunrise, z)} · هر ساعت ${Fa.d(hrs[12].lengthMinutes.roundToInt())} دقیقه"), list(hrs, 12, cur, si), gap = 4f)
        out += FW.note(PlanetaryHours.convention, 1)
        return out
    }

    /** Timeline strip: 24 unequal hours from sunrise to next sunrise, coloured by quality; tap selects an hour. Planet names sit
     *  in two alternating label rows (above for day hours, below for night) so neighbours never collide. */
    private fun strip(hrs: List<PlanetaryHour>, cur: Int, si: Int, day: SunDay): Node {
        val z = FT.zone(); val t0 = day.sunrise; val t1 = day.nextSunrise
        return Custom(112f, onTap = null) { g, w, _ ->
            fun x(t: Long) = w - (t - t0).toFloat() / (t1 - t0) * w
            val by = 40f; val bh = 22f
            for ((i, h) in hrs.withIndex()) { val a = x(h.start); val b = x(h.end); val c = qColor(h)
                g.rrect(b + .6f, by, a - b - 1.2f, bh, 4f, C.a(c, if (i == si || i == cur) 1f else .6f))
                if (i == si) g.strokeRRect(b, by - 2f, a - b, bh + 4f, 5f, 1.6f, Theme.TEXT) }
            // initials of the planets inside wide-enough cells
            for (h in hrs) { val a = x(h.start); val b = x(h.end); val cw = a - b; val t = h.planet.fa
                if (g.textWidth(t, 9.5f, 1) < cw - 3f) g.text(t, (a + b) / 2, by + bh / 2, 9.5f, 0xFF15131C.toInt(), 0, 1) }
            val ss = x(day.sunset); g.line(ss, by - 8f, ss, by + bh + 8f, 1.4f, Theme.TEXT2)
            g.text("طلوع ${FT.hm(t0, z)}", w, by - 16f, 10.5f, Theme.TEXT2, 1, 0)
            g.text("غروب ${FT.hm(day.sunset, z)}", ss, by - 16f, 10.5f, Theme.TEXT2, 0, 0)
            g.text("طلوع ${FT.hm(t1, z)}", 0f, by - 16f, 10.5f, Theme.TEXT2, -1, 0)
            g.text("روز", (w + ss) / 2, by + bh + 16f, 10.5f, Theme.TEXT3, 0, 0); g.text("شب", ss / 2, by + bh + 16f, 10.5f, Theme.TEXT3, 0, 0)
            val now = Feat.now
            if (now in t0 until t1) { val xn = x(now); g.line(xn, by - 4f, xn, by + bh + 4f, 2.4f, Theme.TEXT); g.circle(xn, by - 6f, 3.5f, Theme.TEXT) }
            val hs = hrs[si]; g.text("${if (si == cur) "اکنون" else "ساعت ${Fa.d(hs.index)}"}: ${hs.planet.fa} · ${FT.hm(hs.start, z)} تا ${FT.hm(hs.end, z)}", w / 2, 100f, 12f, qColor(hs), 0, 1)
        }
    }

    private fun list(hrs: List<PlanetaryHour>, from: Int, cur: Int, si: Int): Node {
        val z = FT.zone(); val sub = hrs.subList(from, from + 12)
        return RowList(sub.mapIndexed { i, h ->
            RowList.Row4("ساعت ${Fa.d(h.index)} · ${h.planet.fa}", (if (h.isDay) "روز" else "شب") + if (from + i == cur) " · اکنون" else "", "${FT.hm(h.start, z)} تا ${FT.hm(h.end, z)}", qColor(h),
                if (from + i == cur) Theme.TEXT else Theme.TEXT2, from + i == si) }, 54f) { i -> sel = from + i; refresh() }
    }

    private fun detail(h: PlanetaryHour, isNow: Boolean): Node {
        val c = qColor(h); val z = FT.zone()
        val items = arrayListOf<Node>(Custom(Theme.ts(17f) * 1.5f + Theme.ts(12.5f) * 3.2f + 6f) { g, w, hh ->
            g.radial(w - 30f, 30f, 44f, intArrayOf(C.a(c, .45f), C.a(c, 0f))); g.strokeCircle(w - 30f, 30f, 24f, 2f, c)
            PlanetGlyph.draw(g, h.planet, w - 30f, 30f, 10f, c)
            // v12.0.6 gate 320 dp × 1.3: quality and time range on separate lines (one line overflowed off-screen)
            val y1 = Theme.ts(17f) * .75f + 2f; val y2 = y1 + Theme.ts(17f) * .75f + Theme.ts(12.5f) * .9f; val y3 = y2 + Theme.ts(12.5f) * 1.5f
            g.textFit("${if (isNow) "ساعت جاری" else "ساعت " + Fa.d(h.index)}: ${h.planet.fa}", w - 66f, y1, w - 70f, 17f, Theme.TEXT, 1, 2, .8f)
            g.textFit(if (h.isDay) "ساعت روز" else "ساعت شب", w - 66f, y2, w - 70f, 12.5f, c, 1, 1, .8f)
            g.textFit("${FT.hm(h.start, z)} تا ${FT.hm(h.end, z)} · ${if (h.isDay) "روز" else "شب"}", w - 66f, y3, w - 70f, 12.5f, Theme.TEXT2, 1, 0, .8f)
        })
        if (h.text.isNotBlank()) items += Label(h.text, 13.5f, Theme.TEXT2, 0, 1, 1.75f)
        if (h.good.isNotEmpty()) { items += FW.note("مناسب برای", 1, Theme.GREEN, 12f); items += Chips(h.good.map { it.fa to Theme.GREEN }) }
        if (h.avoid.isNotEmpty()) { items += FW.note("پرهیز از", 1, Theme.RED, 12f); items += Chips(h.avoid.map { it.fa to Theme.RED }) }
        return GlassCard(Column(items, gap = 8f), pad = 14f)
    }

    /** 24-hour clock dial: noon at top, segments coloured by hour quality, a marker at now.
     *  v10 rings (outer → inner, none overlapping): quality arc · vector planet glyph ring · day/night band · ticks · hour numbers · hub.
     *  The hub carries only the planet name and «اکنون/ساعت n»; the verdict + time range are a caption row under the dial. */
    private fun dial(hrs: List<PlanetaryHour>, cur: Int, si: Int, day: SunDay) = Custom(344f) { g, w, _ ->
        val h = 300f
        val z = FT.zone(); val cx = w / 2; val cy = h / 2; val R = min(w, h) / 2 - 14f
        fun ang(ms: Long): Float { val t = FT.zdt(ms, z); val m = t.hour * 60 + t.minute + t.second / 60f; return m / 1440f * 360f + 90f }
        fun px(a: Double, r: Float) = cx + (cos(a) * r).toFloat()
        fun py(a: Double, r: Float) = cy + (sin(a) * r).toFloat()
        g.radial(cx, cy, R + 14f, intArrayOf(if (Theme.isLight) 0x113446B4 else 0x22FFFFFF, 0x00FFFFFF))
        // day/night band
        g.strokeArc(cx, cy, R - 42f, ang(day.sunrise), ((ang(day.sunset) - ang(day.sunrise)) + 360f) % 360f, 10f, 0x44FFD27A, false)
        g.strokeArc(cx, cy, R - 42f, ang(day.sunset), ((ang(day.nextSunrise) - ang(day.sunset)) + 360f) % 360f, 10f, 0x446F8CFF, false)
        for ((i, hr) in hrs.withIndex()) {
            val a0 = ang(hr.start); var sw = ang(hr.end) - a0; if (sw < 0) sw += 360f
            val col = qColor(hr); val on = i == si
            if (on) g.strokeArc(cx, cy, R, a0 + .6f, sw - 1.2f, 22f, C.a(col, .35f), false)
            g.strokeArc(cx, cy, R, a0 + .6f, sw - 1.2f, if (on) 14f else 9f, C.a(col, if (i == cur || on) 1f else .55f), false)
            val mid = Math.toRadians((a0 + sw / 2).toDouble())
            PlanetGlyph.draw(g, hr.planet, px(mid, R - 24f), py(mid, R - 24f), 5.5f, C.a(SaadArt.PC[hr.planet] ?: Theme.TEXT2, if (on || i == cur) 1f else .8f))
        }
        val tick = if (Theme.isLight) 0x553A3F8F else 0x55FFFFFF
        for (k in 0 until 24) { val a = Math.toRadians(k / 24.0 * 360 + 90); val r1 = R - 58f; val r2 = R - 54f + if (k % 6 == 0) 4f else 0f
            g.line(px(a, r1), py(a, r1), px(a, r2), py(a, r2), 1f, tick)
            if (k % 6 == 0) g.text(Fa.d(k), px(a, R - 68f), py(a, R - 68f), 10f, Theme.TEXT3, 0, 1) }
        for (t in listOf(day.sunrise, day.sunset)) { val a = Math.toRadians(ang(t).toDouble()); g.circle(px(a, R - 42f), py(a, R - 42f), 4f, 0xFFFFD27A.toInt()) }
        val now = Feat.now
        if (now in day.sunrise until day.nextSunrise) {   // "now" marker on the quality ring only (never crosses the labels)
            val a = Math.toRadians(ang(now).toDouble())
            g.circle(px(a, R), py(a, R), 7f, Theme.TEXT); g.circle(px(a, R), py(a, R), 3.5f, Theme.CARD)
        }
        val hs = hrs[si]; val col = qColor(hs); val hub = R - 68f - 10f
        g.circle(cx, cy, hub, if (Theme.isLight) 0xF2FFFFFF.toInt() else 0xEE0B0914.toInt()); g.strokeCircle(cx, cy, hub, 1.2f, C.a(col, .6f))
        var fs = 22f; while (fs > 14f && g.textWidth(hs.planet.fa, fs, 2) > hub * 1.6f) fs -= 1f
        g.glowText(hs.planet.fa, cx, cy - 8f, fs, col, C.a(col, .6f), 8f, 0, 2)
        g.text(if (si == cur) "اکنون" else "ساعت ${Fa.d(hs.index)}", cx, cy + 18f, 11f, Theme.TEXT3, 0, 0)
        // caption under the dial
        g.text(if (hs.isDay) "ساعت روز" else "ساعت شب", cx, h + 12f, 12.5f, col, 0, 1)
        g.text(Bidi.ltr(FT.hm(hs.start, z)) + " تا " + Bidi.ltr(FT.hm(hs.end, z)), cx, h + 32f, 11f, Theme.TEXT3, 0, 0)
    }
}
