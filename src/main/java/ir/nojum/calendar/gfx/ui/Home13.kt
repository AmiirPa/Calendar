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
    /** Cached tile: [paint] is rendered into a layer that changes with the minute, the palette and async-globe completions. */
    private fun tile(h: Float, minuteKey: Boolean = true, fill: (() -> Int)? = null, onTap: (() -> Unit)? = null, paint: (G2, Float, Float) -> Unit): Tile {
        val id = tileSeq++
        return Tile(h, fill, onTap) { g, w, hh ->
            if (!Ui.renderCache || Ui.inCache) { paint(g, w, hh); return@Tile }
            val key = "gch$id|${w.toInt()}x${hh.toInt()}|${Theme.paletteKey}|${Theme.fontScale}|${Ui.cacheGen}|${if (minuteKey) Ui.now / 60_000L else 0}"
            Ui.inCache = true
            try { g.cached(key, 0f, 0f, w, hh) { c -> paint(c, w, hh) } } finally { Ui.inCache = false }
        }
    }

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
        out += TopTitle("تقویم نجوم", s.placeName, "pin") { openOr(app, "places", "مکان") }
        out += TileRow(listOf(dateTile(app, today, t), skyPair(app, t)), floatArrayOf(1f, 1.32f))
        out += TileRow(listOf(prayerTile(app, t), sunTile(app, t)), floatArrayOf(1f, 1f))
        out += TileRow(listOf(weatherTile(app), occasionTile(app, today)), floatArrayOf(1f, 1f))
        out += zikrTile(app, CalMath.weekdaySat0(today))
        out += monthTile(app, today)
        out += quickRow(app, t)
        // occasion scene (Settings › «پویانمایی مناسبت‌ها»): a full-width tile under the bento grid
        if (s.kv.bool("fx.occasion", true)) out += sceneTile(app)
        val extra = s.kv.str("home.v9extra", "").split(',').filter { it.isNotEmpty() }
        for (id in extra) HomeHooks.extra[id]?.let { f -> try { out += f(app) } catch (_: Throwable) {} }
        if ("livesky" in extra) HomeHooks.liveSky?.let { out += it(app) }
        return out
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
    private fun skyPair(app: NojumApp, t: TodayInfo): Node = Tile(184f, { 0xFF06080D.toInt() }, { app.select(2) }) { g, w, h ->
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
    private fun sunTile(app: NojumApp, t: TodayInfo): Node = tile(164f, onTap = { openOr(app, "sunscene", "طلوع و غروب") }) { g, w, h ->
        val m = M3.c; val nowMin = CleanHome.nowMinutes(app)
        val f = if (t.sunset > t.sunrise) (nowMin - t.sunrise).toFloat() / (t.sunset - t.sunrise) else -1f
        Paint13.sunArc(g, 22f, 22f, w - 44f, 66f, f, !Theme.isLight)
        g.exact { e ->
            val y = 112f
            e.textFit(minToFa(t.sunrise), 16f, y, (w - 32f) / 3, M3.T.LABEL_L, m.onSurface, -1, 1)
            e.textFit(minToFa(t.noon), w / 2, y, (w - 32f) / 3, M3.T.LABEL_L, m.onSurfaceVariant, 0, 1)
            e.textFit(minToFa(t.sunset), w - 16f, y, (w - 32f) / 3, M3.T.LABEL_L, m.onSurface, 1, 1)
            e.textFit("طلوع و غروب", w / 2, 142f, w - 24f, M3.T.TITLE_S, m.onSurface, 0, 2)
        }
    }

    // ------------------------------------------------------------------ weather
    private fun weatherTile(app: NojumApp): Node = tile(150f, onTap = { openOr(app, "weather", "آب‌وهوا") }) { g, w, h ->
        val m = M3.c; val s = app.s
        val wx = s.kv.str("n8.wx", ""); val after = wx.substringAfter(':', wx).trim()
        val temp = Regex("[-−]?[0-9۰-۹]+°").find(after)?.value ?: ""
        val desc = after.replace(temp, "").trim()
        val code = s.kv.int("n8.wxcode", -1)
        WxIcon.draw(g, 40f, 40f, 24f, code, !Theme.isLight)
        g.exact { e ->
            e.textFit(s.placeName, w - 16f, 34f, w - 84f, M3.T.TITLE_S, m.onSurface, 1, 2)
            if (wx.isEmpty()) { e.textFit("آب‌وهوا", w - 16f, 92f, w - 28f, M3.T.TITLE_M, m.onSurface, 1, 2); e.textFit("دریافت‌نشده · لمس کنید", w - 16f, 120f, w - 28f, M3.T.BODY_S, Theme.TEXT3, 1, 0) }
            else { e.textFit(temp.ifEmpty { "—" } + if (temp.isNotEmpty()) "C" else "", w - 16f, 92f, w - 28f, M3.T.HEADLINE_L, m.onSurface, 1, 2)
                e.textFit(desc.ifEmpty { "—" }, w - 16f, 126f, w - 28f, M3.T.BODY_M, m.onSurfaceVariant, 1, 1) }
        }
    }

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
        val s = app.s; val c = s.calPrimary.coerceIn(0, 2); val d = Tri.ymd(s, c, today)
        val start = Tri.monthStart(s, c, d[0], d[1]); val len = Tri.monthLen(s, c, d[0], d[1])
        val ws = s.weekStart.coerceIn(0, 2)
        val lead = Math.floorMod(CalMath.weekdaySat0(start) - ws, 7); val rows = (lead + len + 6) / 7
        val hh = 56f + 28f + rows * 38f + 10f
        return tile(hh, minuteKey = false, onTap = { app.select(1) }) { g, w, h ->
            val m = M3.c
            g.exact { e ->
                e.textFit("${Tri.monthName(c, d[1])} ${Fa.d(d[0])}", w - 18f, 30f, w * .6f, M3.T.TITLE_M + 1f, m.onSurface, 1, 2)
                Icons.draw(e, "chevron", 26f, 30f, 18f, m.onSurfaceVariant, 2f)
                val cw = (w - 20f) / 7f; val x0 = w - 10f
                for (k in 0 until 7) { val wd = (ws + k) % 7; e.text(Fa.weekdays[wd].take(1), x0 - (k + .5f) * cw, 66f, M3.T.LABEL_M, if (Tri.weekendCol(c, wd)) m.holiday else m.onSurfaceVariant, 0, 1) }
                for (i in 0 until len) {
                    val jdn = start + i; val p = lead + i; val col = p % 7; val row = p / 7
                    val cx = x0 - (col + .5f) * cw; val cy = 96f + row * 38f
                    val isT = jdn == today; val hol = Tri.holidayIn(c, jdn)
                    if (isT) e.fillPath(Shapes.scallop(cx, cy, 17f), m.primary)
                    e.text(Fa.d(i + 1), cx, cy, M3.T.BODY_M + .5f, if (isT) m.onPrimary else if (hol) m.holiday else m.onSurface, 0, if (isT) 2 else 1)
                    if (!isT && Tri.eventsFor(c, jdn).isNotEmpty()) e.circle(cx, cy + 13f, 2f, if (hol) m.holiday else m.tertiary)
                }
            }
        }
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
    private fun sceneTile(app: NojumApp): Node {
        val s = app.s; val OM = ir.nojum.calendar.gfx.ui.occasion.OccMap
        OM.lat = s.lat.toDouble(); OM.lon = s.lon.toDouble()
        OM.realWeather = OM.weatherOf(s.kv.int("n8.wxcode", -1)); OM.realWeatherAt = s.kv.str("n8.wxat", "0").toLongOrNull() ?: 0L
        val zoneNow = DayCache.zone(s)
        SeasonFx.zoneOffMin = zoneNow.rules.getOffset(java.time.Instant.ofEpochMilli(app.nowMs())).totalSeconds / 60
        return Tile(190f) { g, w, h ->
            val O = ir.nojum.calendar.gfx.ui.occasion.OccasionFx
            val nowE = app.nowMs(); O.tick(nowE, zoneNow.rules.getOffset(java.time.Instant.ofEpochMilli(nowE)).totalSeconds / 60, !Theme.isLight)
            if (Ui.lite) { val key = "occlite|${DayCache.todayJdn(s, nowE)}|${w.toInt()}x${h.toInt()}|${Theme.paletteKey}|${Theme.isLight}|${java.time.Instant.ofEpochMilli(nowE).atZone(zoneNow).hour}"
                g.exact { e -> e.cached(key, 0f, 0f, w, h) { c -> O.draw(c, 0f, 0f, w, h, 12f, 0f) } } }
            else g.exact { e -> if (O.draw(e, 0f, 0f, w, h, HomeClock.sec(), 0f)) { if (O.animating) Ui.ambient() } }
        }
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
    fun draw(g: G2, cx: Float, cy: Float, r: Float, code: Int, dark: Boolean) {
        val m = M3.c
        g.exact { e ->
            val sun = code in 0..1 || code < 0; val cloud = code >= 2
            if (sun || code == 2) { val sx = if (code == 2) cx + r * .35f else cx; val sy = if (code == 2) cy - r * .3f else cy; val rr = if (code == 2) r * .55f else r * .6f
                if (!Ui.lite) e.radial(sx, sy, rr * 2f, intArrayOf(C.a(m.sunGlow, if (dark) .45f else .3f), C.a(m.sunGlow, 0f)))
                for (i in 0 until 8) { val a = i * PI.toFloat() / 4f; e.line(sx + cos(a) * rr * 1.3f, sy + sin(a) * rr * 1.3f, sx + cos(a) * rr * 1.65f, sy + sin(a) * rr * 1.65f, 2.4f, 0xFFFFB300.toInt()) }
                e.circle(sx, sy, rr, 0xFFFFC107.toInt()) }
            if (cloud) { val cc = if (dark) 0xFFD5D9E4.toInt() else 0xFF9AA3B5.toInt()
                e.circle(cx - r * .35f, cy + r * .12f, r * .42f, cc); e.circle(cx + r * .12f, cy - r * .1f, r * .55f, cc); e.circle(cx + r * .55f, cy + r * .18f, r * .38f, cc)
                e.rrect(cx - r * .75f, cy + r * .1f, r * 1.65f, r * .48f, r * .24f, cc)
                if (code in 51..67 || code in 80..82) for (i in 0 until 3) e.line(cx - r * .4f + i * r * .4f, cy + r * .75f, cx - r * .5f + i * r * .4f, cy + r * 1.05f, 2.2f, m.primary)
                if (code in 71..77 || code in 85..86) for (i in 0 until 3) e.circle(cx - r * .4f + i * r * .4f, cy + r * .9f, 2.2f, m.primary)
                if (code >= 95) { val p = Path2().moveTo(cx, cy + r * .55f).lineTo(cx - r * .18f, cy + r * .95f).lineTo(cx + .02f * r, cy + r * .95f).lineTo(cx - r * .1f, cy + r * 1.3f); e.strokePath(p, 2.2f, 0xFFFFB300.toInt()) } }
        }
    }
}
