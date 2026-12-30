package ir.nojum.calendar.gfx.ui

import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.gfx.data.Providers
import ir.nojum.calendar.gfx.data.TodayInfo
import kotlin.math.*

/**
 * v13 home (Material 3 Expressive bento): tonal tiles on the backdrop — date, Moon + Earth (photoreal, rendered off-thread),
 * sun path, next prayer countdown, today's occasion, weather, day's zikr, month mini-grid and the sky quick tiles. Every tile
 * opens the full feature behind it. Tiles are painted into cached layers keyed by minute / palette, so an idle home draws
 * nothing and a scrolling home blits.
 */
object Home13 {
    private var tileSeq = 0
    private var reFrame = Long.MIN_VALUE; private var reLeft = 0
    private fun w0(t: Tile) = t.w
    /** Cached tile: [paint] is rendered into a layer that changes with the minute, the palette and async-globe completions. */
    /** [rollKey]: the tile draws a [Motion.rollText] countdown under that key — drawn live while it rolls, re-cached once after. */
    private fun tile(h: Float, minuteKey: Boolean = true, fill: (() -> Int)? = null, onTap: (() -> Unit)? = null, rollKey: String? = null, paint: (G2, Float, Float) -> Unit): Tile {
        val id = tileSeq++; var lastKey: String? = null
        return Tile(h, fill, onTap) { g, w, hh ->
            if (!Ui.renderCache || Ui.inCache || Motion.rolling(rollKey)) { paint(g, w, hh); return@Tile }
            var key = "gch$id|${w.toInt()}x${hh.toInt()}|${Theme.paletteKey}|${Theme.fontScale}|${Ui.cacheGen}|${if (minuteKey) Ui.now / 60_000L else 0}|${Motion.rollStamp(rollKey)}"
            // v13.1.6 perf: when the minute ticks (or an async result bumps the cache generation) every tile's layer goes stale in the
            // same frame; at most two re-rasterise per frame, the rest show their previous layer one more frame (≤ 16 ms late each)
            val lk = lastKey
            if (lk != null && lk != key && lk.length > 0) { if (reFrame != Ui.now) { reFrame = Ui.now; reLeft = 2 }
                if (reLeft <= 0) { key = lk; Ui.frame() } else reLeft-- }
            lastKey = key
            Ui.inCache = true
            try { g.cached(key, 0f, 0f, w, hh) { c -> paint(c, w, hh) } } finally { Ui.inCache = false }
        }
    }

    /** v13.1 home order, like a real calendar app (user-reorderable in Settings › «چیدمان صفحه‌ی امروز»):
     *  occasion hero → today header → month → today's occasions → prayer times → sun & Moon → weather & hour → zikr. */
    val SECTIONS = listOf("scene" to "صحنه‌ی مناسبت", "today" to "تاریخ امروز", "astro" to "سعد و نحس · قمر در عقرب", "month" to "تقویم ماه", "events" to "مناسبت‌های امروز",
        "prayer" to "اوقات شرعی", "sunmoon" to "خورشید و ماه", "weather" to "آب‌وهوا و ساعت کوکب", "zikr" to "ذکر روز", "sky" to "زمین و ماه (تصویر)")
    fun order(s: Settings): List<String> { val ids = SECTIONS.map { it.first }; val o = s.kv.str("home13.order", "").split(',').filter { it in ids }.distinct().toMutableList()
        // v13.1.5 (restore): a saved order from before «astro» existed gets it right under the date, not at the bottom
        if (o.isNotEmpty() && "astro" !in o) o.add((o.indexOf("today") + 1).coerceIn(0, o.size), "astro")
        return o + ids.filter { it !in o } }
    fun hidden(s: Settings): Set<String> = s.kv.str("home13.hidden", "sky").split(',').filter { it.isNotEmpty() }.toSet()

    fun build(app: NojumApp): MutableList<Node> {
        tileSeq = 0
        val s = app.s
        try { ir.nojum.calendar.gfx.ui.occasion.OccMap.hijriMode = Tri.hmode(s) } catch (_: Throwable) {}
        val t = app.today
        val today = DayCache.todayJdn(s, app.nowMs())
        if (CleanHome.cal < 0) CleanHome.cal = s.calPrimary.coerceIn(0, 2)
        Tri.loadWeekend(s)
        if (CleanHome.builtJdn != 0 && CleanHome.builtJdn != today && CleanHome.selJdn == CleanHome.builtJdn) CleanHome.selJdn = today
        CleanHome.builtJdn = today
        if (CleanHome.selJdn == 0) CleanHome.selJdn = today
        DayCache.get(s, today + 1)
        val out = ArrayList<Node>()
        val hid = hidden(s)
        // v13.1.6 «چیدمان صفحه‌ی اصلی»: a layout replaces the top of home; every section it does not show itself stays below in the
        // user's order, so no home feature is ever dropped (test/v13/LayoutFeatures.kt checks every tap route per layout)
        val lay = layout(s); val used = HashSet<String>()
        if (lay == "classic") out += TopTitle("تقویم نجوم", s.placeName, "pin") { openOr(app, "places", "مکان") }
        else try { out += layoutHead(app, lay, today, t, hid, used) } catch (_: Throwable) { out += TopTitle("تقویم نجوم", s.placeName, "pin") { openOr(app, "places", "مکان") } }
        NotifHint.card(app)?.let { out += it }   // non-modal: a feature is on but POST_NOTIFICATIONS is missing (never a dialog on launch)
        for (id in order(s)) {
            if (id in hid || id in used) continue
            try { when (id) {
                "scene" -> if (s.kv.bool("fx.occasion", true)) out += sceneTile(app)
                "today" -> out += todayTile(app, today)
                "astro" -> out += AstroDay.card(app, today, t) { if (s.kv.bool("trad.show", true)) openOr(app, "saad122", "سعد و نحس") else openOr(app, "scorpio", "قمر در عقرب") }
                "month" -> out += monthTile(app, today)
                "events" -> out += eventsCard(app, today)
                "prayer" -> out += prayerRow(app, t)
                "sunmoon" -> out += TileRow(listOf(sunTile(app, t), moonTile(app, t)), gap = 12f)
                "weather" -> out += TileRow(listOf(weatherTile(app), hourTile(app, t)), gap = 12f)
                "zikr" -> out += zikrTile(app, CalMath.weekdaySat0(today))
                "sky" -> out += skyPair(app, t)
            } } catch (_: Throwable) {}
        }
        val extra = s.kv.str("home.v9extra", "").split(',').filter { it.isNotEmpty() }
        for (id in extra) HomeHooks.extra[id]?.let { f -> try { out += f(app) } catch (_: Throwable) {} }
        if ("livesky" in extra) HomeHooks.liveSky?.let { out += it(app) }
        return out
    }

    // ------------------------------------------------------------------ v13.1.6 home layouts («چیدمان صفحه‌ی اصلی»)
    /** id → name. «classic» is the home as it was before 13.1.6 (kept for everyone; upgraders stay on it). */
    val LAYOUTS = listOf("synthesis" to "ترکیبی", "sunarc" to "کمان خورشید", "focus" to "کارت تمرکز", "classic" to "کلاسیک (پیشین)")
    const val KEY_LAYOUT = "home.layout"
    /** v13.1.7: 0 = the main (Jalali) date is the page title (default) · 1 = the Gregorian date is the title, as in 13.1.6 */
    const val KEY_TITLE_CAL = "home.titleCal"
    fun layout(s: Settings): String = s.kv.str(KEY_LAYOUT, "synthesis").let { v -> if (LAYOUTS.any { it.first == v }) v else "synthesis" }
    /** next prayer: (index in cells7, minutes until it, its time in minutes) — the same rule as the prayer card */
    private fun nextPrayer(app: NojumApp, t: TodayInfo): IntArray {
        val nowMin = CleanHome.nowMinutes(app); val c = CleanHome.cells7(t)
        for (i in 0 until 7) { val m0 = c[i]; if (m0 < 0 || i == 1 || i == 3) continue; val mm = if (i == 6 && m0 < 720) m0 + 1440 else m0; if (mm > nowMin) return intArrayOf(i, mm - nowMin, m0) }
        return intArrayOf(0, (c[0] + 1440 - nowMin).coerceAtLeast(0), c[0])
    }
    private fun dur(m: Int) = (if (m >= 60) "${Fa.d(m / 60)} ساعت و " else "") + "${Fa.d(m % 60)} دقیقه"
    private fun firstOcc(jdn: Int) = try { Tri.events(jdn).firstOrNull { it.kind != 3 } } catch (_: Throwable) { null }
    /** a small sun arc: sunrise → sunset, the Sun at now (live layer glides it) */
    private fun arc(e: G2, x0: Float, y0: Float, aw: Float, ah: Float, t: TodayInfo, nowMin: Int, col: Int, base: Int, big: Boolean) {
        val n = 28; var px = 0f; var py = 0f
        for (i in 0..n) { val u = i / n.toFloat(); val x = x0 + aw - u * aw; val y = y0 + ah - kotlin.math.sin(u * Math.PI).toFloat() * ah
            if (i > 0) e.line(px, py, x, y, if (big) 2.6f else 2f, col); px = x; py = y }
        e.line(x0 - 4f, y0 + ah, x0 + aw + 4f, y0 + ah, 1f, base)
    }
    private fun sunU(t: TodayInfo, nowMin: Int) = ((nowMin - t.sunrise).toFloat() / (t.sunset - t.sunrise).coerceAtLeast(1)).coerceIn(-.04f, 1.04f)

    private fun layoutHead(app: NojumApp, lay: String, today: Int, t: TodayInfo, hid: Set<String>, used: MutableSet<String>): List<Node> {
        val s = app.s; val out = ArrayList<Node>(); val c = s.calPrimary.coerceIn(0, 2); val d = Tri.ymd(s, c, today)
        val wd = Fa.weekdays[CalMath.weekdaySat0(today)]; val hol = Tri.holidayIn(0, today); val occ = firstOcc(today)
        val dayTap = { Cal13.openDay(app, today) }
        val occTap: () -> Unit = occ?.let { o -> { ExtraOccList.open(app, o) } } ?: dayTap
        val o1 = (c + 1) % 3; val o2 = (c + 2) % 3
        fun scorpioTile() = tile(92f, onTap = { openOr(app, "scorpio", "قمر در عقرب") }) { g, w, h -> val m = M3.c; val sc = AstroDay.scorpio(s, today)
            g.exact { e -> e.textFit("قمر در عقرب", w - 16f, 26f, w - 32f, M3.T.LABEL_L, m.onSurfaceVariant, 1, 1, .7f)
                if (sc.isEmpty()) { e.textFit("نیست", w - 16f, 56f, w - 32f, M3.T.TITLE_L, m.onSurface, 1, 2, .7f); e.textFit("ماه در ${t.moonSignFa}", w - 16f, 78f, w - 32f, M3.T.LABEL_M, m.onSurfaceVariant, 1, 0, .7f) }
                else { e.textFit("⚠ هست", w - 16f, 56f, w - 32f, M3.T.TITLE_L, m.holiday, 1, 2, .7f); e.textFit(AstroDay.scorpioLine(s, today, sc[0]), w - 16f, 78f, w - 32f, M3.T.LABEL_M, m.onSurfaceVariant, 1, 0, .7f) } } }
        fun saadTile() = tile(92f, onTap = { openOr(app, "saad122", "سعد و نحس") }) { g, w, h -> val m = M3.c; val v = AstroDay.verdict(t)
            g.exact { e -> e.textFit("سعد و نحس", w - 16f, 26f, w - 32f, M3.T.LABEL_L, m.onSurfaceVariant, 1, 1, .7f)
                e.textFit(v.label, w - 16f, 56f, w - 32f, M3.T.TITLE_L, v.color, 1, 2, .7f); e.textFit("مکارم: «${v.keyword}»", w - 16f, 78f, w - 32f, M3.T.LABEL_M, m.onSurfaceVariant, 1, 0, .7f) } }
        fun prayerCard(withArc: Boolean) = tile(118f, onTap = { openOr(app, "prayer", "اوقات شرعی") }, rollKey = "cd-head") { g, w, h -> val m = M3.c; val np = nextPrayer(app, t)
            // v13.1.7: the text column ends 12 dp before the arc block (it overlapped «طلوع/غروب» at 320 dp × 1.3); a countdown
            // that does not fit even at 70 % switches to the compact «۱:۵۰ دیگر» form instead of running into the arc
            val aw = w * .36f; val colW = if (withArc) w - 16f - (16f + aw) - 12f else w * .62f
            g.exact { e -> e.textFit("اذان بعدی", w - 16f, 24f, colW, M3.T.LABEL_L, m.onSurfaceVariant, 1, 1, .7f)
                e.textFit("${CleanHome.shortPrayer7[np[0]]} ${minToFa(np[2])}", w - 16f, 58f, colW, M3.T.HEADLINE_S, m.onSurface, 1, 2, .7f)
                val cdLong = dur(np[1]) + " دیگر"
                val cd = if (e.textWidth(cdLong, M3.T.LABEL_L * .7f, 3) <= colW) cdLong else "${Fa.d(np[1] / 60)}:${Fa.two(np[1] % 60)} دیگر"
                Motion.rollText(e, "cd-head", cd, w - 16f, 92f, colW, M3.T.LABEL_L, m.primary, 1, 3, .7f)   // v13.1.6 countdown roll
                if (withArc) { arc(e, 16f, 30f, aw, 46f, t, CleanHome.nowMinutes(app), m.primary, C.a(m.onSurfaceVariant, .35f), false)
                    // sunrise / sunset on two short lines under the arc ends (label over time) so they never merge at 1.3×
                    val half = aw * .5f - 2f
                    e.textFit("طلوع", 16f + aw, 92f, half, M3.T.LABEL_S, m.onSurfaceVariant, 1, 0, .7f)
                    e.textFit(minToFa(t.sunrise), 16f + aw, 108f, half, M3.T.LABEL_S, m.onSurface, 1, 2, .7f)
                    e.textFit("غروب", 16f, 92f, half, M3.T.LABEL_S, m.onSurfaceVariant, -1, 0, .7f)
                    e.textFit(minToFa(t.sunset), 16f, 108f, half, M3.T.LABEL_S, m.onSurface, -1, 2, .7f) } }
        }.also { tl -> if (withArc) tl.live = { g, w, h -> val m = M3.c; val aw = w * .36f; val nowMin = CleanHome.nowMinutes(app)
            val u = Motion.glide("sunarc-s", sunU(t, nowMin)); val x = 16f + aw - u * aw; val y = 30f + 46f - kotlin.math.sin(u.coerceIn(0f, 1f) * Math.PI).toFloat() * 46f
            g.exact { e -> e.circle(x, y, 6f, C.a(m.primary, .25f)); e.circle(x, y, 4f, m.primary) } } }
        when (lay) {
            "synthesis" -> {   // #20: date block, occasion hero, next adhan with sun arc, سعد و نحس | قمر در عقرب
                // v13.1.7: the page title is the main (Jalali) date by default; «تاریخ بزرگ بالای صفحه» (home.titleCal) swaps it to the
                // Gregorian date as before — the card under it then shows the other calendar
                val greTop = s.kv.int(KEY_TITLE_CAL, 0) == 1
                out += TopTitle(if (greTop) Tri.fmt(s, 2, today) else Tri.fmt(s, c, today), s.placeName, "pin") { openOr(app, "places", "مکان") }
                out += tile(132f, onTap = dayTap) { g, w, h -> val m = M3.c
                    g.exact { e -> e.textFit(wd, w - 16f, 22f, w - 32f, M3.T.TITLE_S, m.onSurfaceVariant, 1, 1, .7f)
                        if (greTop) e.textFit("${Fa.d(d[2])} ${Tri.monthName(c, d[1])} ${Fa.d(d[0])}", w - 16f, 66f, w - 32f, M3.T.DISPLAY_S, if (hol) m.holiday else m.onSurface, 1, 2, .6f)
                        else { val gd = Tri.ymd(s, if (c == 2) 0 else 2, today)
                            e.textFit("${Fa.d(gd[2])} ${Tri.monthName(if (c == 2) 0 else 2, gd[1])} ${Fa.d(gd[0])}", w - 16f, 64f, w - 32f, M3.T.HEADLINE_M, if (hol) m.holiday else m.onSurface, 1, 2, .6f) }
                        e.textFit(Tri.fmt(s, if (!greTop && o1 == 2) o2 else o1, today), w - 16f, 108f, w * .62f, M3.T.BODY_M, m.onSurfaceVariant, 1, 0, .7f)
                        if (hol) { val lb = Tri.offLabel(0, today); val pw = e.textWidth(lb, M3.T.LABEL_M, 3) + 20f; e.rrect(16f, 96f, pw, 24f, 12f, m.errorContainer); e.text(lb, 16f + pw / 2, 108f, M3.T.LABEL_M, m.onErrorContainer, 0, 3) } } }
                used += "today"
                if ("scene" !in hid && s.kv.bool("fx.occasion", true)) { out += sceneTile(app); used += "scene" }
                else if (occ != null) out += tile(104f, fill = { M3.c.primaryContainer }, onTap = occTap) { g, w, h -> val m = M3.c
                    g.exact { e -> e.textFit("مناسبت امروز", w - 18f, 26f, w - 36f, M3.T.LABEL_L, m.onPrimaryContainer, 1, 1, .7f); e.textFit(occ.title, w - 18f, 62f, w - 36f, M3.T.TITLE_L, m.onPrimaryContainer, 1, 2, .6f) } }
                out += prayerCard(true)
                if ("astro" !in hid) { out += TileRow(listOf(saadTile(), scorpioTile()), gap = 12f); used += "astro" }
            }
            "sunarc" -> {   // #06: big date, the day's sun arc (sunrise · noon · sunset · day length), next adhan, today's occasion line
                out += TopTitle(Tri.fmt(s, 1, today), s.placeName, "pin") { openOr(app, "places", "مکان") }
                out += tile(112f, onTap = dayTap) { g, w, h -> val m = M3.c
                    g.exact { e -> e.textFit("$wd ${Fa.d(d[2])} ${Tri.monthName(c, d[1])}", w - 16f, 44f, w - 32f, M3.T.DISPLAY_S, if (hol) m.holiday else m.onSurface, 1, 2, .6f)
                        e.textFit(Tri.fmt(s, o2, today) + " · " + Fa.d(d[0]), w - 16f, 86f, w - 32f, M3.T.BODY_M, m.onSurfaceVariant, 1, 0, .7f) } }
                used += "today"
                out += tile(196f, onTap = { openOr(app, "sunscene", "طلوع و غروب") }) { g, w, h -> val m = M3.c; val sun = m.sun
                    g.exact { e -> val aw = w - 64f; arc(e, 32f, 40f, aw, 104f, t, CleanHome.nowMinutes(app), sun, C.a(m.onSurfaceVariant, .35f), true)
                        e.textFit("ظهر ${minToFa(t.noon)}", w / 2, 24f, w * .4f, M3.T.LABEL_L, m.onSurface, 0, 2, .7f)
                        val dl = t.sunset - t.sunrise
                        e.textFit("طلوع", w - 32f, 162f, 80f, M3.T.LABEL_S, m.onSurfaceVariant, 0, 0, .7f); e.textFit(minToFa(t.sunrise), w - 32f, 182f, 80f, M3.T.TITLE_S, m.onSurface, 0, 2, .7f)
                        e.textFit("طول روز", w / 2, 162f, 90f, M3.T.LABEL_S, m.onSurfaceVariant, 0, 0, .7f); e.textFit(Fa.time(dl / 60, dl % 60), w / 2, 182f, 90f, M3.T.TITLE_S, m.onSurface, 0, 2, .7f)
                        e.textFit("غروب", 32f, 162f, 80f, M3.T.LABEL_S, m.onSurfaceVariant, 0, 0, .7f); e.textFit(minToFa(t.sunset), 32f, 182f, 80f, M3.T.TITLE_S, m.onSurface, 0, 2, .7f) }
                }.also { tl -> tl.live = { g, w, h -> val m = M3.c; val aw = w - 64f; val u = Motion.glide("sunarc-b", sunU(t, CleanHome.nowMinutes(app)))
                    val x = 32f + aw - u * aw; val y = 40f + 104f - kotlin.math.sin(u.coerceIn(0f, 1f) * Math.PI).toFloat() * 104f
                    g.exact { e -> e.circle(x, y, 11f, C.a(m.sun, .22f)); e.circle(x, y, 6.5f, m.sun); e.textFit("اکنون", x, y + 22f, 60f, M3.T.LABEL_S, m.sun, 0, 2, .7f) } } }
                out += prayerCard(false)
                if (occ != null) out += tile(70f, onTap = occTap) { g, w, h -> val m = M3.c
                    g.exact { e -> e.textFit(occ.title, w - 16f, 26f, w - 32f, M3.T.TITLE_S, m.onSurface, 1, 2, .7f)
                        e.textFit(t.saadNahsFa.ifEmpty { AstroDay.verdict(t).label }, w - 16f, 50f, w * .6f, M3.T.LABEL_M, m.onSurfaceVariant, 1, 0, .7f)
                        if (occ.holiday) { val lb = "تعطیل"; val pw = e.textWidth(lb, M3.T.LABEL_M, 3) + 20f; e.rrect(16f, 23f, pw, 24f, 12f, m.errorContainer); e.text(lb, 16f + pw / 2, 35f, M3.T.LABEL_M, m.onErrorContainer, 0, 3) } } }
            }
            else -> {   // "focus" #03: «امروز», one focus card (today's occasion or the date), then a quiet list of the day's key facts
                out += TopTitle("امروز", s.placeName, "pin") { openOr(app, "places", "مکان") }
                out += tile(150f, fill = { M3.c.primaryContainer }, onTap = occTap) { g, w, h -> val m = M3.c
                    g.exact { e -> if (hol) { val lb = "تعطیل رسمی"; val pw = e.textWidth(lb, M3.T.LABEL_M, 3) + 20f; e.rrect(w - 18f - pw, 16f, pw, 24f, 12f, C.a(m.onPrimaryContainer, .14f)); e.text(lb, w - 18f - pw / 2, 28f, M3.T.LABEL_M, m.onPrimaryContainer, 0, 3) }
                        e.textFit(occ?.title ?: "$wd ${Fa.d(d[2])} ${Tri.monthName(c, d[1])}", w - 18f, 76f, w - 36f, M3.T.HEADLINE_M, m.onPrimaryContainer, 1, 2, .55f)
                        e.textFit("$wd ${Fa.d(d[2])} ${Tri.monthName(c, d[1])} ${Fa.d(d[0])} · " + Tri.fmt(s, o1, today), w - 18f, 128f, w - 36f, M3.T.LABEL_M, C.a(m.onPrimaryContainer, .8f), 1, 0, .7f) } }
                used += "today"
                val np = nextPrayer(app, t); val sc = AstroDay.scorpio(s, today)
                var nx: ir.nojum.calendar.gfx.data.Occasion? = null; var nxd = 0
                for (k in 1..60) { val o = firstOcc(today + k); if (o != null) { nx = o; nxd = k; break } }
                val rows = arrayListOf<Node>(ListItem("اذان ${CleanHome.shortPrayer7[np[0]]}  ${minToFa(np[2])}", dur(np[1]) + " دیگر", "clock", chevron = true) { openOr(app, "prayer", "اوقات شرعی") })
                if ("astro" !in hid) { rows += ListItem("سعد و نحس: " + AstroDay.verdict(t).label, "مکارم: «${AstroDay.verdict(t).keyword}»", "star", chevron = true) { openOr(app, "saad122", "سعد و نحس") }
                    rows += ListItem("قمر در عقرب: " + (if (sc.isEmpty()) "نیست" else "هست"), if (sc.isEmpty()) "ماه در ${t.moonSignFa}" else AstroDay.scorpioLine(s, today, sc[0]), "moon", chevron = true) { openOr(app, "scorpio", "قمر در عقرب") }
                    used += "astro" }
                nx?.let { o -> rows += ListItem("مناسبت بعدی: " + o.title, "${Fa.d(nxd)} روز دیگر", "calendar", chevron = true) { ExtraOccList.open(app, o) } }
                out += ListCard(rows)
            }
        }
        return out
    }

    // ------------------------------------------------------------------ v13.1 today header (full width, 3 calendars)
    private fun todayTile(app: NojumApp, jdn: Int): Node = tile(128f, onTap = { Cal13.openDay(app, jdn) }) { g, w, h ->
        val m = M3.c; val s = app.s; val c = s.calPrimary.coerceIn(0, 2)
        val d = Tri.ymd(s, c, jdn); val hol = Tri.holidayIn(0, jdn)
        g.exact { e ->
            val big = Fa.d(d[2]); val bw = minOf(96f, e.textWidth(big, M3.T.DISPLAY_L, 1) + 8f)   // the number itself is drawn by the live layer (count-up)
            val x = w - 16f - bw - 12f; val tw = x - 16f
            e.textFit("${Fa.weekdays[CalMath.weekdaySat0(jdn)]} ${Tri.monthName(c, d[1])} ${Fa.d(d[0])}", x, 36f, tw, M3.T.TITLE_L, m.onSurface, 1, 1, .7f)
            val o1 = (c + 1) % 3; val o2 = (c + 2) % 3
            e.textFit(Tri.fmt(s, o1, jdn), x, 68f, tw, M3.T.BODY_M, m.onSurfaceVariant, 1, 0, .7f)
            e.textFit(Tri.fmt(s, o2, jdn), x, 92f, tw, M3.T.BODY_M, m.onSurfaceVariant, 1, 0, .7f)
            if (hol) { val lb = Tri.offLabel(0, jdn); val pw = e.textWidth(lb, M3.T.LABEL_M, 3) + 20f
                e.rrect(16f, 16f, pw, 24f, 12f, m.errorContainer); e.text(lb, 16f + pw / 2, 28f, M3.T.LABEL_M, m.onErrorContainer, 0, 3) }
        }
    }.also { t -> t.live = { g, w, h ->   // v13.1.2 motion: the day number counts up the first time the home shows it
        val m = M3.c; val s = app.s; val c = s.calPrimary.coerceIn(0, 2); val d = Tri.ymd(s, c, jdn); val col = if (Tri.holidayIn(0, jdn)) m.holiday else m.primary
        g.exact { e -> val big = Fa.d(d[2]); val bw = minOf(96f, e.textWidth(big, M3.T.DISPLAY_L, 1) + 8f)
            e.textFit(Fa.d(Motion.countUp("today$jdn", d[2], from = 1)), w - 16f, h / 2 + 2f, bw, M3.T.DISPLAY_L, col, 1, 1) } } }

    // ------------------------------------------------------------------ v13.1 today's occasions (real list, every row opens)
    private fun eventsCard(app: NojumApp, jdn: Int): Node {
        val ev = (Tri.eventsFor(0, jdn) + Tri.extraFor(0, jdn)).distinctBy { it.title.trim() }
        val rows = ArrayList<Node>()
        if (ev.isEmpty()) rows += ListItem("مناسبتی ثبت نشده", "تقویم رسمی و مناسبت‌های تکمیلی", "event")
        rows.addAll(ExtraOccList.dayRows(app, ev, 4, { o -> ListItem(ir.nojum.calendar.gfx.data.Terms.plain(o.title), ExtraOccList.label(o),
            if (o.holiday) "celebration" else "event", Tri.kindColor(o), chevron = true) { ExtraOccList.open(app, o) } },
            { n -> ListItem("${Fa.d(n)} مناسبت دیگر", "همه در جزئیات روز", "list", chevron = true) { Cal13.openDay(app, jdn) } }))
        return ListCard(rows, "مناسبت‌های امروز")
    }

    // ------------------------------------------------------------------ v13.1 prayer times: one row, next highlighted + wavy progress
    private fun prayerRow(app: NojumApp, t: TodayInfo): Node { var wf = 0f; return tile(152f, onTap = { openOr(app, "prayer", "اوقات شرعی") }, rollKey = "cd-row") { g, w, h ->
        val m = M3.c
        val today = DayCache.todayJdn(app.s, app.nowMs()); val nowMin = CleanHome.nowMinutes(app)
        val tomorrow = if (CleanHome.showTomorrow(app, t, nowMin)) DayCache.get(app.s, today + 1) else null
        val cells = CleanHome.cells7(tomorrow ?: t)
        var ni = -1
        if (tomorrow != null) ni = 0 else for (i in 0 until 7) { val m0 = cells[i]; if (m0 < 0) continue; val mm = if (i == 6 && m0 < 720) m0 + 1440 else m0; if (mm > nowMin) { ni = i; break } }
        if (ni < 0) ni = 0
        var d = cells[ni] + (if (tomorrow != null || (ni == 6 && cells[ni] < 720)) 1440 else 0) - nowMin; if (d < 0) d += 1440
        var prev = if (ni - 1 >= 0) cells[ni - 1] else -1; if (prev < 0) prev = nowMin - 120
        val span = ((cells[ni] + (if (cells[ni] < prev) 1440 else 0)) - prev).coerceAtLeast(1)
        val frac = (1f - d.toFloat() / span).coerceIn(0f, 1f)
        g.exact { e ->
            Icons.draw(e, "mosque", w - 28f, 30f, 24f, m.primary)
            val name = CleanHome.shortPrayer7[ni]
            val title = "اوقات شرعی" + if (tomorrow != null) " · فردا" else ""
            val tw = minOf(w * .45f, e.textWidth(title, M3.T.TITLE_M, 3))
            e.textFit(title, w - 52f, 30f, tw, M3.T.TITLE_M, m.onSurface, 1, 3)
            // v13.1 (gate, 320 dp × 1.3): the countdown takes only the room the title leaves (short form when it does not fit)
            val room = w - 52f - tw - 12f - 16f
            val left = (if (d >= 60) "${Fa.d(d / 60)} ساعت و " else "") + "${Fa.d(d % 60)} دقیقه تا $name"
            val leftS = if (e.textWidth(left, M3.T.LABEL_L, 3) * .7f <= room) left else (if (d >= 60) "${Fa.d(d / 60)}:${Fa.d(String.format(java.util.Locale.US, "%02d", d % 60))}" else "${Fa.d(d % 60)} دقیقه") + " تا $name"
            Motion.rollText(e, "cd-row", leftS, 16f, 30f, room, M3.T.LABEL_L, m.primary, -1, 3, .7f)   // v13.1.6 countdown roll
            wf = frac   // M3E wavy linear progress toward the next time: drawn by the live layer (flows while motion is on)
            val n = 7; val cw = (w - 16f) / n
            for (i in 0 until n) { val cx = w - 8f - cw * (i + .5f); val hot = i == ni
                if (hot) e.rrect(cx - cw / 2 + 2f, 72f, cw - 4f, 64f, 16f, m.primaryContainer)
                e.textFit(CleanHome.shortPrayer7[i], cx, 92f, cw - 6f, M3.T.LABEL_M, if (hot) m.onPrimaryContainer else m.onSurfaceVariant, 0, 3, .7f)
                e.textFit(minToFa(cells[i]), cx, 118f, cw - 6f, M3.T.TITLE_S, if (hot) m.onPrimaryContainer else m.onSurface, 0, if (hot) 1 else 3, .7f) }
        }
    }.also { tl -> tl.live = { g, w, _ -> val ph = Motion.tick("home")
        // v13.1.6 prayer progress fill: the fill glides (spring, ~320 ms) from empty to the elapsed share on first show and to each new value
        Paint13.wavy(g, 16f, 54f, w - 32f, Motion.glide("prayer-fill", wf), M3.c.primary, M3.c.secondaryContainer, phase = -ph * 3.2f * Motion.amp()) } } }

    // ------------------------------------------------------------------ v13.1 Moon (photoreal, true phase)
    private fun moonTile(app: NojumApp, t: TodayInfo): Node = cachedTile("hmoon", 164f, { 0xFF0A0D14.toInt() }, { openOr(app, "moonring", "ماه") }) { g, w, h ->   // v13.1 perf: rasterised once a minute, not every frame
        val now = app.nowMs(); SkyArt.starfield(g, w, h, 5, .7f)
        SkyArt.moon(g, w / 2, 66f, 40f, now, t.moonIllum, t.moonWaxing, glow = true, slot = "h")
        g.exact { e -> e.textFit(t.moonPhaseName.substringBefore(" ("), w / 2, 128f, w - 24f, M3.T.TITLE_S, 0xFFE8EAF2.toInt(), 0, 3, .7f)
            e.textFit("${Fa.d((t.moonIllum * 100).roundToInt())}٪ روشن", w / 2, 148f, w - 24f, M3.T.LABEL_M, 0xFFB9C0D4.toInt(), 0, 0) }
    }.also { tl -> tl.live = { g, w, _ -> val ph = Motion.tick("home")   // v13.1.2: a few stars twinkle on both sides of the Moon (never over it or the text)
        Motion.twinkle(g, 8f, 10f, (w / 2 - 58f).coerceAtLeast(0f), 92f, 5, 17, ph, 0xFFE8EEFF.toInt()); Motion.twinkle(g, w / 2 + 50f, 10f, (w / 2 - 58f).coerceAtLeast(0f), 92f, 5, 41, ph, 0xFFE8EEFF.toInt()) } }

    // ------------------------------------------------------------------ v13.1 planetary hour + مکارم (traditional, labelled)
    private fun hourTile(app: NojumApp, t: TodayInfo): Node = tile(150f, onTap = { openOr(app, "saad122", "سعد و نحس") }) { g, w, h ->
        val m = M3.c
        Paint13.badge(g, w - 34f, 34f, 20f, "clock", 2, m.tertiaryContainer, m.onTertiaryContainer)
        g.exact { e -> e.textFit("ساعت کوکب", w - 64f, 34f, w - 76f, M3.T.LABEL_L, m.onSurfaceVariant, 1, 3, .7f)
            e.textFit(t.planetaryHourFa.substringBefore('·').trim().ifEmpty { "—" }, w - 16f, 84f, w - 28f, M3.T.TITLE_M, m.onSurface, 1, 1, .7f)
            e.textFit("مکارم: " + t.saadNahsFa.substringAfterLast("مکارم: ").trim().ifEmpty { "—" }, w - 16f, 116f, w - 28f, M3.T.BODY_S, m.onSurfaceVariant, 1, 0, .66f)
            if (Sources.on("home")) e.textFit("تفسیر سنتی", w - 16f, 138f, w - 28f, M3.T.LABEL_S, Theme.TEXT3, 1, 0) }
    }

    // ------------------------------------------------------------------ date
    private fun dateTile(app: NojumApp, jdn: Int, t: TodayInfo): Node = tile(184f, onTap = { Cal13.openDay(app, jdn) }) { g, w, h ->
        val m = M3.c; val s = app.s; val c = s.calPrimary.coerceIn(0, 2)
        val d = Tri.ymd(s, c, jdn); val hol = Tri.holidayIn(0, jdn)
        g.exact { e ->
            val big = Fa.d(d[2]); val col = if (hol) m.holiday else m.primary
            e.textFit(big, w - 18f, 52f, w - 30f, M3.T.DISPLAY_L + 6f, col, 1, 2)
            e.textFit(Tri.monthName(c, d[1]), w - 18f, 100f, w - 30f, M3.T.TITLE_L, m.onSurface, 1, 2)
            e.textFit("${Fa.weekdays[CalMath.weekdaySat0(jdn)]} ${Fa.d(d[0])}", w - 18f, 126f, w - 30f, M3.T.BODY_M, m.onSurfaceVariant, 1, 1)
            val o1 = (c + 1) % 3; val o2 = (c + 2) % 3
            e.textFit(Tri.fmt(s, o1, jdn), w - 18f, 152f, w - 30f, M3.T.LABEL_M, Theme.TEXT3, 1, 0)
            e.textFit(Tri.fmt(s, o2, jdn), w - 18f, 170f, w - 30f, M3.T.LABEL_M, Theme.TEXT3, 1, 0)
            if (hol) { val lb = Tri.offLabel(0, jdn); val bw = e.textWidth(lb, M3.T.LABEL_S, 2) + 18f
                e.rrect(14f, 16f, bw, 24f, 12f, m.errorContainer); e.text(lb, 14f + bw / 2, 28f, M3.T.LABEL_S, m.onErrorContainer, 0, 2) }
        }
    }

    // ------------------------------------------------------------------ Moon + Earth (photoreal, off-thread)
    private fun skyPair(app: NojumApp, t: TodayInfo): Node = cachedTile("hsky", 184f, { 0xFF06080D.toInt() }, { app.select(2) }) { g, w, h ->
        val now = app.nowMs(); val r = minOf(w / 4.4f, 52f); val cy = h / 2 - 14f
        val mx = w * .73f; val ex = w * .27f
        SkyArt.starfield(g, w, h, 7)
        SkyArt.moon(g, mx, cy, r, now, t.moonIllum, t.moonWaxing, glow = true)
        SkyArt.earth(g, ex, cy, r, now, app.s.lat.toDouble(), app.s.lon.toDouble())
        val dayHere = SkyArt.sunAltitudeSign(app, now) > 0
        g.exact { e ->
            e.textFit("ماه · ${Fa.d((t.moonIllum * 100).roundToInt())}٪", mx, h - 22f, w * .46f, M3.T.LABEL_L, 0xFFE8E9F2.toInt(), 0, 1)
            e.textFit(if (dayHere) "زمین · روز" else "زمین · شب", ex, h - 22f, w * .46f, M3.T.LABEL_L, 0xFFE8E9F2.toInt(), 0, 1) }
    }

    // ------------------------------------------------------------------ next prayer
    private fun prayerTile(app: NojumApp, t: TodayInfo): Node = tile(164f, onTap = { openOr(app, "prayer", "اوقات شرعی") }) { g, w, h ->
        val m = M3.c
        val today = DayCache.todayJdn(app.s, app.nowMs()); val nowMin = CleanHome.nowMinutes(app)
        val tomorrow = if (CleanHome.showTomorrow(app, t, nowMin)) DayCache.get(app.s, today + 1) else null
        val cells = CleanHome.cells7(tomorrow ?: t)
        var ni = -1
        if (tomorrow != null) ni = 0 else for (i in 0 until 7) { val m0 = cells[i]; if (m0 < 0) continue; val mm = if (i == 6 && m0 < 720) m0 + 1440 else m0; if (mm > nowMin) { ni = i; break } }
        if (ni < 0) ni = 0
        var d = cells[ni] + (if (tomorrow != null || (ni == 6 && cells[ni] < 720)) 1440 else 0) - nowMin; if (d < 0) d += 1440
        // progress since the previous time (ring)
        var pi = ni - 1; var prev = if (pi >= 0) cells[pi] else -1
        if (prev < 0) prev = nowMin - 120
        val span = ((cells[ni] + (if (cells[ni] < prev) 1440 else 0)) - prev).coerceAtLeast(1)
        val frac = (1f - d.toFloat() / span).coerceIn(0f, 1f)
        g.exact { e ->
            Mosque.draw(e, w - 40f, 40f, 24f, m.primary)
            val cx = 38f; val cy = 40f
            e.strokeArc(cx, cy, 22f, 0f, 360f, 5f, m.secondaryContainer, false)
            e.strokeArc(cx, cy, 22f, -90f, 360f * frac, 5f, m.primary, true)
            val name = CleanHome.shortPrayer7[ni]; val label = if (ni == 1 || ni == 3 || ni == 6) name else "اذان $name"
            e.textFit(label, w - 16f, 92f, w - 28f, M3.T.TITLE_M + 1f, m.onSurface, 1, 2)
            val txt = (if (d >= 60) "${Fa.d(d / 60)} ساعت و " else "") + "${Fa.d(d % 60)} دقیقه دیگر"
            e.textFit(txt, w - 16f, 118f, w - 28f, M3.T.BODY_M, m.onSurfaceVariant, 1, 0, .66f)
            e.textFit(minToFa(cells[ni]) + if (tomorrow != null) " · فردا" else "", w - 16f, 143f, w - 28f, M3.T.TITLE_M, m.primary, 1, 2)
        }
    }

    // ------------------------------------------------------------------ sun path
    private fun sunTile(app: NojumApp, t: TodayInfo): Node = tile(164f, onTap = { openOr(app, "sunscene", "طلوع و غروب") }) { g, w, h ->   // the Sun disc is drawn by the live layer
        val m = M3.c; val nowMin = CleanHome.nowMinutes(app)
        val f = if (t.sunset > t.sunrise) (nowMin - t.sunrise).toFloat() / (t.sunset - t.sunrise) else -1f
        val night = f !in 0f..1f
        if (!night) Paint13.sunArc(g, 22f, 22f, w - 44f, 66f, f, !Theme.isLight, disc = false)
        else g.exact { e ->   // v13.1 night: the arc below the horizon (dashed) with the Moon glyph and the next sunrise
            val cx = w / 2; val base = 70f; val rx = (w - 44f) / 2
            e.line(18f, base, w - 18f, base, 1.5f, m.outlineVariant)
            for (i in 0 until 24 step 2) { val a0 = PI.toFloat() * i / 24; val a1 = PI.toFloat() * (i + 1) / 24
                e.line(cx + rx * cos(a0), base + 40f * sin(a0) * .9f, cx + rx * cos(a1), base + 40f * sin(a1) * .9f, 2f, C.a(m.outline, .5f)) }
            Icons.draw(e, "moon", cx, 40f, 30f, m.tertiary, fill = true) }
        g.exact { e ->
            val y = 128f
            // review 2-L7: after sunset the next sunrise is tomorrow's
            val nextRise = if (nowMin > t.sunset) DayCache.get(app.s, DayCache.todayJdn(app.s, app.nowMs()) + 1)?.sunrise ?: t.sunrise else t.sunrise
            if (night) { e.textFit("شب · طلوع بعدی ${minToFa(nextRise)}", w - 16f, y, w - 32f, M3.T.LABEL_L, m.onSurface, 1, 3, .7f) }
            else { // v13.1.7: one common size for the three times, each in its own third with a 6 dp gutter (they merged into
                   // «۱۶:۵۵۱۱:۵۰۰۶:۴۴» on narrow tiles at 1.3×); below 62 % of the label size the noon time is left out
                val col = (w - 32f) / 3 - 6f
                val szs = listOf(t.sunrise, t.noon, t.sunset).map { e.fitSize(minToFa(it), col, M3.T.LABEL_L, 3, .62f) }; val sz = szs.min()
                val two = e.textWidth(minToFa(t.noon), sz, 3) > col
                val c2 = if (two) (w - 32f) / 2 - 6f else col
                val sz2 = if (two) listOf(t.sunrise, t.sunset).minOf { e.fitSize(minToFa(it), c2, M3.T.LABEL_L, 3, .62f) } else sz
                e.text(minToFa(t.sunrise), w - 16f, y, sz2, m.onSurface, 1, 3)
                if (!two) e.text(minToFa(t.noon), w / 2, y, sz2, m.onSurfaceVariant, 0, 3)
                e.text(minToFa(t.sunset), 16f, y, sz2, m.onSurface, -1, 3) }
            e.textFit("طلوع و غروب", w - 16f, 152f, w - 32f, M3.T.TITLE_S, m.onSurface, 1, 1)
        }
    }.also { tl -> tl.live = { g, w, _ ->   // v13.1.2 motion: the Sun sits at the current second on its arc (moves continuously), glow breathes
        if (t.sunset > t.sunrise) { val sec = (app.nowMs() / 1000L).let { val z = java.time.Instant.ofEpochSecond(it).atZone(DayCache.zone(app.s)); z.hour * 3600 + z.minute * 60 + z.second }
            val f = (sec / 60f - t.sunrise) / (t.sunset - t.sunrise)
            if (f in 0f..1f) { val ph = Motion.tick("home"); g.exact { e -> sunDisc(e, 22f, 22f, w - 44f, 66f, f, !Theme.isLight, ph) } } } } }

    // ------------------------------------------------------------------ weather
    /** Weather refresh in progress (spinning refresh glyph on the tile). */
    @Volatile var wxBusy = false
    fun refreshWeather(app: NojumApp) {
        val f = HomeHooks.weatherRefresh ?: run { openOr(app, "weather", "آب‌وهوا"); return }
        if (wxBusy) return; wxBusy = true; Ui.frame()
        Thread({ val ok = try { f(app.s) } catch (_: Throwable) { false }; wxBusy = false; Ui.cacheGen++; Ui.frame(); Ui.poke?.invoke()
            if (!ok) app.toast("دریافت آب‌وهوا ممکن نشد") }, "nj-wx").apply { isDaemon = true }.start()
    }
    private fun weatherTile(app: NojumApp): Node = cachedTile("hwx", 164f, null, null, key = { if (wxBusy) null else app.s.kv.str("n8.wx", "") + app.s.kv.str("n8.wxat", "") }) { g, w, h ->   // v13.1 perf: live only while refreshing
        val m = M3.c; val s = app.s
        val wx = s.kv.str("n8.wx", ""); val after = wx.substringAfter(':', wx).trim()
        val temp = Regex("[-−]?[0-9۰-۹]+°").find(after)?.value ?: ""
        val desc = after.replace(temp, "").trim()
        val code = s.kv.int("n8.wxcode", -1)
        val night = SkyArt.sunAltitudeSign(app, app.nowMs()) < 0
        // v13.1.2: the condition icon is drawn by the live layer (gentle drift while motion is on)
        // refresh control (start corner = left in RTL) with the reading's time; spins while fetching
        val at = s.kv.str("n8.wxat", "0").toLongOrNull() ?: 0L
        g.exact { e -> e.save(); e.translate(28f, 28f); if (wxBusy) { e.rotate((Ui.sec() * 360f) % 360f); Ui.frame() }
            Icons.draw(e, "refresh", 0f, 0f, 22f, m.onSurfaceVariant); e.restore()
            if (at > 0L) { val z = java.time.Instant.ofEpochMilli(at).atZone(DayCache.zone(s)); e.textFit(Fa.time(z.hour, z.minute), 28f, 52f, 60f, M3.T.LABEL_S, Theme.TEXT3, 0, 0) } }
        g.exact { e ->
            e.textFit(s.placeName, w - 16f, 80f, w - 32f, M3.T.LABEL_L, m.onSurfaceVariant, 1, 3, .7f)
            if (wx.isEmpty()) { e.textFit("آب‌وهوا", w - 16f, 112f, w - 28f, M3.T.TITLE_M, m.onSurface, 1, 1); e.textFit("دریافت‌نشده · لمس کنید", w - 16f, 140f, w - 28f, M3.T.BODY_S, Theme.TEXT3, 1, 0) }
            else { e.textFit(temp.ifEmpty { "—" } + if (temp.isNotEmpty()) "C" else "", w - 16f, 112f, w - 28f, M3.T.HEADLINE_M, m.onSurface, 1, 1)
                e.textFit(desc.ifEmpty { "—" }, w - 16f, 144f, w - 28f, M3.T.BODY_M, m.onSurfaceVariant, 1, 0, .7f) }
        }
    }.also { t -> t.tapAt = { x, y -> if (x < 64f && y < 70f) refreshWeather(app) else openOr(app, "weather", "آب‌وهوا") }
        t.live = { g, _, _ -> val ph = if (Motion.on("weather")) Motion.tick("home") else 0f; val code = app.s.kv.int("n8.wxcode", -1)
            val night = SkyArt.sunAltitudeSign(app, app.nowMs()) < 0; val dx = 2.5f * Motion.amp() * sin(ph * 1.1f); val dy = 1.5f * Motion.amp() * sin(ph * 1.7f)
            WxIcon.draw(g, w0(t) - 40f + dx, 40f + dy, 24f, code, !Theme.isLight, night) } }

    // ------------------------------------------------------------------ occasion
    private fun occasionTile(app: NojumApp, jdn: Int): Node = tile(150f, minuteKey = false, onTap = { Cal13.openDay(app, jdn) }) { g, w, h ->
        val m = M3.c
        val ev = (Tri.eventsFor(0, jdn) + Tri.extraFor(0, jdn)).distinctBy { it.title.trim() }
        val hol = ev.any { it.holiday }
        Paint13.badge(g, w - 34f, 34f, 20f, if (hol) "star" else "heart", 3, if (hol) m.errorContainer else m.tertiaryContainer, if (hol) m.onErrorContainer else m.onTertiaryContainer)
        g.exact { e ->
            e.textFit(if (ev.isEmpty()) "مناسبت امروز" else "مناسبت${if (ev.size > 1) "‌ها" else ""} امروز", w - 64f, 34f, w - 76f, M3.T.LABEL_L, m.onSurfaceVariant, 1, 3, .66f)
            if (ev.isEmpty()) e.textFit("مناسبتی ثبت نشده", w - 16f, 96f, w - 28f, M3.T.TITLE_S, Theme.TEXT3, 1, 1)
            else { val title = ir.nojum.calendar.gfx.data.Terms.plain(ev[0].title)
                var sz = M3.T.TITLE_M; var ls = e.wrap(title, w - 28f, sz, 2); while (ls.size > 3 && sz > 12f) { sz -= .5f; ls = e.wrap(title, w - 28f, sz, 2) }
                val lh = Theme.ts(sz) * 1.35f; var y = 78f
                for (l in ls.take(3)) { e.textFit(l, w - 16f, y, w - 28f, sz, if (ev[0].holiday) m.holiday else m.onSurface, 1, 2); y += lh }
                if (ev.size > 1) e.text("و ${Fa.d(ev.size - 1)} مناسبت دیگر", w - 16f, h - 16f, M3.T.LABEL_M, Theme.TEXT3, 1, 0) }
        }
    }

    // ------------------------------------------------------------------ zikr
    private fun zikrTile(app: NojumApp, wd: Int): Node = tile(60f, minuteKey = false, fill = { M3.c.secondaryContainer }, onTap = { openOr(app, "tasbih", "ذکر") }) { g, w, h ->
        val m = M3.c
        g.exact { e ->
            Icons.draw(e, "zikr", w - 28f, h / 2, 21f, m.onSecondaryContainer, 1.7f)
            val label = "ذکر ${Fa.weekdays[wd]}: "; val z = Zikr.DAYS[wd]; val lw = e.textWidth(label, M3.T.LABEL_L, 1)
            val avail = w - 50f - 24f
            if (e.textWidth(z, 12f, 2) <= avail - lw) { e.text(label, w - 50f, h / 2, M3.T.LABEL_L, m.onSecondaryContainer, 1, 1); e.textFit(z, w - 50f - lw, h / 2, avail - lw, 15f, m.onSecondaryContainer, 1, 2) }
            else e.textFit(z, w - 50f, h / 2, avail, 15f, m.onSecondaryContainer, 1, 2, .66f)
        }
    }

    // ------------------------------------------------------------------ month mini grid
    private fun monthTile(app: NojumApp, today: Int): Node {
        // v13.1.7: the calendar tab's month pager on home — horizontal swipe between months (RTL: swipe right → next, same spring),
        // working ‹ › chevrons and the «امروز» chip in its header, vertical scrolling passes through, a tap on a day opens the day sheet
        val s = app.s
        if (CleanHome.cal < 0) CleanHome.cal = s.calPrimary.coerceIn(0, 2)
        if (CleanHome.selJdn == 0) CleanHome.selJdn = today
        if (CleanHome.shownY == 0) { val d = Tri.ymd(s, CleanHome.cal, CleanHome.selJdn); CleanHome.shownY = d[0]; CleanHome.shownM = d[1] }
        val grid = Cal13.monthCard(app, today)
        // occasion row of the selected day: wraps to a second line (no-split units, no orphan word) instead of being cut
        val j = CleanHome.selJdn
        val ev = try { (Tri.eventsFor(0, j) + Tri.extraFor(0, j)).distinctBy { it.title.trim() } } catch (_: Throwable) { emptyList() }
        if (ev.isEmpty()) return grid
        val o = ev[0]; val title = ir.nojum.calendar.gfx.data.Terms.plain(o.title)
        val more = if (ev.size > 1) "و ${Fa.d(ev.size - 1)} مناسبت دیگر" else null
        val lab = if (j == today) "مناسبت امروز" else "مناسبت ${Fa.weekdays[CalMath.weekdaySat0(j)]} ${Tri.fmt(s, CleanHome.cal, j)}"
        val row = object : Custom(64f, { ExtraOccList.open(app, o) }, { g, w, h -> val m = M3.c
            g.exact { e -> e.textFit(lab, w - 16f, 18f, w - 32f, M3.T.LABEL_M, m.onSurfaceVariant, 1, 1, .8f)
                val bh = e.textBlock(title, w - 16f, 30f, w - 32f, M3.T.TITLE_S, if (o.holiday) m.holiday else m.onSurface, 1, 2, 2)
                if (more != null) e.textFit(more, w - 16f, 30f + bh + 12f, w - 32f, M3.T.LABEL_M, Theme.TEXT3, 1, 0, .8f) } }) {
            override fun measure(width: Float): Float { w = width; val g = Measure.g
                val bh = g?.textBlock(title, width - 16f, 0f, width - 32f, M3.T.TITLE_S, 0, 1, 2, 2, draw = false) ?: 24f
                h = 30f + bh + (if (more != null) 26f else 10f); return h } }
        return Column(arrayListOf(grid, cleanCard(row, 6f)), gap = 8f)
    }

    // ------------------------------------------------------------------ quick tiles (moon / مکارم / planetary hour)
    private fun quickRow(app: NojumApp, t: TodayInfo): Node {
        // v13.1 (gate 320 dp / 1.3×): badge on its own row, label under it at full tile width, value below — nothing shares a line
        fun q(icon: String, title: String, value: String, id: String, shape: Int) = tile(122f, onTap = { openOr(app, id, title) }) { g, w, h ->
            val m = M3.c
            Paint13.badge(g, w - 28f, 26f, 17f, icon, shape, m.secondaryContainer, m.onSecondaryContainer)
            g.exact { e -> e.textFit(title, w - 12f, 56f, w - 20f, M3.T.LABEL_M, m.onSurfaceVariant, 1, 3, .7f)
                var sz = M3.T.TITLE_S; var ls = e.wrap(value, w - 20f, sz, 1); while (ls.size > 2 && sz > 10f) { sz -= .5f; ls = e.wrap(value, w - 20f, sz, 1) }
                val lh = Theme.ts(sz) * 1.3f; var y = 90f - lh * (ls.size.coerceAtMost(2) - 1) / 2f
                for (l in ls.take(2)) { e.textFit(l, w - 12f, y, w - 20f, sz, m.onSurface, 1, 1, .7f); y += lh } }
        }
        return TileRow(listOf(
            q("moon", "ماه", "${t.moonPhaseName.substringBefore(" (")}، ${Fa.d((t.moonIllum * 100).toInt())}٪", "moonring", 1),
            q("book", "مکارم (سنتی)", t.saadNahsFa.substringAfterLast("مکارم: ").trim().ifEmpty { "—" }, "saad122", 2),
            q("clock", "ساعت کوکب", t.planetaryHourFa.substringBefore('·').trim().ifEmpty { "—" }, "hourwheel", 3)), gap = 10f)
    }

    // ------------------------------------------------------------------ occasion scene
    private var freezeKey: String? = null; private var freezeT = 0f
    private fun sceneTile(app: NojumApp): Node {
        val s = app.s; val OM = ir.nojum.calendar.gfx.ui.occasion.OccMap
        OM.lat = s.lat.toDouble(); OM.lon = s.lon.toDouble()
        OM.realWeather = OM.weatherOf(s.kv.int("n8.wxcode", -1)); OM.realWeatherAt = s.kv.str("n8.wxat", "0").toLongOrNull() ?: 0L
        val zoneNow = DayCache.zone(s)
        SeasonFx.zoneOffMin = zoneNow.rules.getOffset(java.time.Instant.ofEpochMilli(app.nowMs())).totalSeconds / 60
        // v13.1: the occasion scene is the hero at the TOP of home; on an ordinary day it is a compact daily scene
        val O0 = ir.nojum.calendar.gfx.ui.occasion.OccasionFx
        val isOcc = try { O0.tick(app.nowMs(), SeasonFx.zoneOffMin, !Theme.isLight); O0.ctx.occ != ir.nojum.calendar.gfx.ui.occasion.Occ.DAILY } catch (_: Throwable) { false }
        // occasion tap fix: the hero opens today's first occasion (its description page), when the day has one
        val todayOcc = try { Tri.events(DayCache.todayJdn(s, app.nowMs())).firstOrNull { it.kind != 3 } } catch (_: Throwable) { null }
        return Tile(if (isOcc) 248f else 128f, onTap = todayOcc?.let { o -> { ExtraOccList.open(app, o) } }) { g, w, h ->
            val O = ir.nojum.calendar.gfx.ui.occasion.OccasionFx
            val nowE = app.nowMs(); O.tick(nowE, zoneNow.rules.getOffset(java.time.Instant.ofEpochMilli(nowE)).totalSeconds / 60, !Theme.isLight)
            if (Ui.lite && !isOcc) { val key = "occlite|${DayCache.todayJdn(s, nowE)}|${w.toInt()}x${h.toInt()}|${Theme.paletteKey}|${Theme.isLight}|${java.time.Instant.ofEpochMilli(nowE).atZone(zoneNow).hour}"
                g.exact { e -> e.cached(key, 0f, 0f, w, h) { c -> O.draw(c, 0f, 0f, w, h, 12f, 0f) } } }
            else if (app.sectionCovered && O.current() != null) {
                // v13.1.6 perf: while a page or sheet covers home (and during its open / close transition) the scene holds the frame it
                // showed when it was covered (one cached still, no per-frame scene work, no animation frames requested)
                if (freezeKey == null) { val ft = HomeClock.sec(); freezeT = ft; freezeKey = "occfz|${(ft * 1000f).toInt()}|${w.toInt()}x${h.toInt()}|${Theme.paletteKey}|${Theme.isLight}" }
                val ft = freezeT; g.exact { e -> e.cached(freezeKey!!, 0f, 0f, w, h) { c -> O.draw(c, 0f, 0f, w, h, ft, 0f) } } }
            else { freezeKey = null
                g.exact { e -> if (O.draw(e, 0f, 0f, w, h, HomeClock.sec(), 0f)) { if (O.animating && Motion.on("occasion")) { if (isOcc) Ui.scene() else Ui.ambient() } } } }
        }.also { it.capColor = Corners::solidBackdrop }
    }
}

/** Mosque glyph (dome + two minarets), filled — Material Symbols «mosque»-like silhouette drawn as paths. */
object Mosque {
    fun draw(g: G2, cx: Float, cy: Float, s: Float, c: Int) {
        val k = s / 24f
        fun x(v: Float) = cx + (v - 12f) * k
        fun y(v: Float) = cy + (v - 12f) * k
        // minarets
        g.rrect(x(1.5f), y(6f), 3.2f * k, 17f * k, .8f * k, c); g.rrect(x(19.3f), y(6f), 3.2f * k, 17f * k, .8f * k, c)
        val tip = Path2().moveTo(x(1.2f), y(6.4f)).lineTo(x(3.1f), y(1.5f)).lineTo(x(5f), y(6.4f)).close(); g.fillPath(tip, c)
        val tip2 = Path2().moveTo(x(19f), y(6.4f)).lineTo(x(20.9f), y(1.5f)).lineTo(x(22.8f), y(6.4f)).close(); g.fillPath(tip2, c)
        // hall + dome
        g.rrect(x(6f), y(14f), 12f * k, 9f * k, .8f * k, c)
        val dome = Path2().moveTo(x(6.3f), y(14.4f)).cubicTo(x(6.3f), y(9.5f), x(10f), y(8.6f), x(12f), y(6.6f)).cubicTo(x(14f), y(8.6f), x(17.7f), y(9.5f), x(17.7f), y(14.4f)).close()
        g.fillPath(dome, c); g.rect(x(11.5f), y(4f), 1f * k, 2.8f * k, c)
        g.circle(x(12f), y(3.6f), .9f * k, c)
    }
}

/** Weather glyphs (sun / cloud / rain / snow / storm) from the WMO code the weather reader stored (n8.wxcode, −1 = unknown). */
object WxIcon {
    /** v13.1.4: crisp WxArt glyph (no blurred halo); [r] is the old glyph radius, the art box is 2.3 r. */
    fun draw(g: G2, cx: Float, cy: Float, r: Float, code: Int, dark: Boolean, night: Boolean = false) = WxArt.icon(g, WxArt.key(code), cx, cy, r * 2.3f, night, dark)
}
