package ir.nojum.calendar.gfx.ui

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.PI

/** Vector line icons drawn with the toolkit (no bitmaps). Each draws centred at (cx,cy) inside a size×size box. */
object Icons {
    /** v13.1: app icon names → Material Symbols Rounded glyphs (SymData). Names without a symbol (kaaba, zikr, abjad, qibla
     *  needle …) keep their hand-drawn glyph below, drawn at the same optical size. */
    private val SYM = hashMapOf("today" to "light_mode", "sun" to "light_mode", "calendar" to "calendar_month", "planet" to "planet",
        "tools" to "widgets", "settings" to "settings", "moon" to "dark_mode", "star" to "star", "bell" to "notifications",
        "font" to "text_fields", "palette" to "palette", "pin" to "location_on", "clock" to "schedule", "compass" to "explore",
        "chevron" to "chevron_left", "back" to "arrow_forward", "play" to "play_arrow", "pause" to "pause", "check" to "check",
        "plus" to "add", "eye" to "visibility", "convert" to "swap_horiz", "book" to "menu_book", "globe" to "public",
        "sensor" to "sensors", "home" to "home", "grid" to "grid_view", "cloud" to "cloud", "help" to "help", "map" to "map",
        "refresh" to "refresh", "share" to "share", "alarm" to "alarm", "list" to "format_list_bulleted", "edit" to "edit",
        "search" to "search", "battery" to "battery_full", "chart" to "bar_chart", "user" to "person", "heart" to "favorite",
        "trash" to "delete", "bookmarkOn" to "bookmark", "info" to "info", "arrowup" to "arrow_upward", "wave" to "waves",
        "infinity" to "all_inclusive", "football" to "sports_soccer", "close" to "close", "mosque" to "mosque", "event" to "event",
        "timer" to "timer", "hourglass" to "hourglass_top", "history" to "history", "spark" to "auto_awesome", "more" to "more_vert",
        "expand" to "expand_more", "drop" to "water_drop", "celebration" to "celebration", "flower" to "local_florist", "cake" to "cake",
        "orbit" to "orbit", "night" to "nights_stay", "twilight" to "wb_twilight", "language" to "language", "today2" to "today")
    private val cache = HashMap<String, Path2>()
    /** Material Symbols glyph path (24-unit box) or null. */
    fun sym(name: String, fill: Boolean): Path2? {
        val sn = SYM[name] ?: if (SymData.D.containsKey(name)) name else return null
        val key = if (fill) "$sn#1" else sn
        return synchronized(cache) { cache.getOrPut(key) { parse(SymData.D[sn]!![if (fill) 1 else 0]) } }
    }
    fun has(name: String) = SYM.containsKey(name) || SymData.D.containsKey(name)
    private fun parse(d: String): Path2 {
        val p = Path2(); var i = 0; val n = d.length; val buf = FloatArray(6)
        while (i < n) {
            val op = d[i++]; var k = 0
            while (i < n && !d[i].isLetter()) { var j = i; while (j < n && d[j] != ',' && !d[j].isLetter()) j++
                buf[k++] = d.substring(i, j).toFloat(); i = if (j < n && d[j] == ',') j + 1 else j }
            when (op) { 'M' -> p.moveTo(buf[0], buf[1]); 'L' -> p.lineTo(buf[0], buf[1]); 'Q' -> p.quadTo(buf[0], buf[1], buf[2], buf[3])
                'C' -> p.cubicTo(buf[0], buf[1], buf[2], buf[3], buf[4], buf[5]); 'Z' -> p.close() }
        }
        return p
    }
    /** Selected / active variant: FILL = 1 (Material Symbols), e.g. the current navigation destination. */
    fun drawFilled(g: G2, name: String, cx: Float, cy: Float, s: Float, c: Int) = draw(g, name, cx, cy, s, c, s * .085f, true)
    fun draw(g: G2, name: String, cx: Float, cy: Float, s: Float, c: Int, sw: Float = s * 0.085f, fill: Boolean = false) {
        val sp = sym(name, fill)
        if (sp != null) { val k = s / 24f; g.save(); g.translate(cx - 12f * k, cy - 12f * k); g.scale(k, k); g.fillPath(sp, c); g.restore(); return }
        val r = s / 2
        when (name) {
            "today", "sun" -> {
                g.strokeCircle(cx, cy, r * 0.38f, sw, c)
                for (i in 0 until 8) { val a = i * PI / 4; val c1 = cos(a).toFloat(); val s1 = sin(a).toFloat()
                    g.line(cx + c1 * r * 0.6f, cy + s1 * r * 0.6f, cx + c1 * r * 0.86f, cy + s1 * r * 0.86f, sw, c) }
            }
            "calendar" -> {
                g.strokeRRect(cx - r * .78f, cy - r * .62f, r * 1.56f, r * 1.42f, r * .22f, sw, c)
                g.line(cx - r * .78f, cy - r * .2f, cx + r * .78f, cy - r * .2f, sw, c)
                g.line(cx - r * .38f, cy - r * .86f, cx - r * .38f, cy - r * .48f, sw, c)
                g.line(cx + r * .38f, cy - r * .86f, cx + r * .38f, cy - r * .48f, sw, c)
                for (i in 0..2) for (j in 0..1) g.circle(cx - r * .42f + i * r * .42f, cy + r * .16f + j * r * .36f, sw * .75f, c)
            }
            "planet" -> {
                g.strokeCircle(cx, cy, r * .46f, sw, c)
                val p = Path2(); val n = 40
                for (i in 0..n) { val a = i * 2 * PI / n; val px = cos(a) * r * .95; val py = sin(a) * r * .3
                    val rx = (px * cos(-0.4) - py * sin(-0.4)).toFloat(); val ry = (px * sin(-0.4) + py * cos(-0.4)).toFloat()
                    if (i == 0) p.moveTo(cx + rx, cy + ry) else p.lineTo(cx + rx, cy + ry) }
                g.strokePath(p, sw * .8f, c)
            }
            "tools" -> {
                for (i in 0..1) for (j in 0..1) {
                    val x = cx - r * .72f + i * r * .82f; val y = cy - r * .72f + j * r * .82f
                    if (i == 1 && j == 0) g.strokeCircle(x + r * .31f, y + r * .31f, r * .31f, sw, c)
                    else g.strokeRRect(x, y, r * .62f, r * .62f, r * .16f, sw, c)
                }
            }
            "settings" -> {
                g.strokeCircle(cx, cy, r * .26f, sw, c)
                val p = Path2(); val n = 64
                for (i in 0..n) { val a = i * 2 * PI / n; val k = if ((i / 4) % 2 == 0) .82 else .62
                    val px = cx + (cos(a) * r * k).toFloat(); val py = cy + (sin(a) * r * k).toFloat()
                    if (i == 0) p.moveTo(px, py) else p.lineTo(px, py) }
                p.close(); g.strokePath(p, sw, c)
            }
            "moon" -> {
                val p = Path2(); val n = 40
                for (i in 0..n) { val a = PI / 2 + i * PI / n; p.lineTo(cx + (cos(a) * r * .72).toFloat(), cy + (sin(a) * r * .72).toFloat()) }
                for (i in 0..n) { val a = 3 * PI / 2 - i * PI / n; p.lineTo(cx - r * .2f + (cos(a) * r * .42).toFloat(), cy + (sin(a) * r * .72).toFloat()) }
                p.ops[0] = 0f; p.close(); g.strokePath(p, sw, c)
            }
            "star" -> {
                val p = Path2()
                for (i in 0 until 10) { val a = -PI / 2 + i * PI / 5; val k = if (i % 2 == 0) .86 else .38
                    val px = cx + (cos(a) * r * k).toFloat(); val py = cy + (sin(a) * r * k).toFloat(); if (i == 0) p.moveTo(px, py) else p.lineTo(px, py) }
                p.close(); g.strokePath(p, sw, c)
            }
            "bell" -> {
                val p = Path2().moveTo(cx - r * .6f, cy + r * .4f).cubicTo(cx - r * .5f, cy + r * .2f, cx - r * .55f, cy - r * .2f, cx - r * .5f, cy - r * .25f)
                    .cubicTo(cx - r * .45f, cy - r * .75f, cx + r * .45f, cy - r * .75f, cx + r * .5f, cy - r * .25f)
                    .cubicTo(cx + r * .55f, cy - r * .2f, cx + r * .5f, cy + r * .2f, cx + r * .6f, cy + r * .4f).close()
                g.strokePath(p, sw, c); g.line(cx - r * .14f, cy + r * .62f, cx + r * .14f, cy + r * .62f, sw, c)
            }
            "font" -> {
                g.line(cx - r * .6f, cy + r * .6f, cx - r * .1f, cy - r * .65f, sw, c); g.line(cx - r * .1f, cy - r * .65f, cx + r * .4f, cy + r * .6f, sw, c)
                g.line(cx - r * .38f, cy + r * .12f, cx + r * .18f, cy + r * .12f, sw, c); g.line(cx + r * .45f, cy - r * .3f, cx + r * .75f, cy - r * .3f, sw, c)
                g.line(cx + r * .6f, cy - r * .45f, cx + r * .6f, cy - r * .15f, sw, c)
            }
            "palette" -> {
                g.strokeCircle(cx, cy, r * .78f, sw, c)
                for (i in 0 until 4) { val a = -PI * .85 + i * PI * .42; g.circle(cx + (cos(a) * r * .45).toFloat(), cy + (sin(a) * r * .45).toFloat(), sw * 1.2f, c) }
            }
            "pin" -> {
                val p = Path2().moveTo(cx, cy + r * .85f).cubicTo(cx - r * .3f, cy + r * .4f, cx - r * .65f, cy, cx - r * .65f, cy - r * .25f)
                    .cubicTo(cx - r * .65f, cy - r * .95f, cx + r * .65f, cy - r * .95f, cx + r * .65f, cy - r * .25f)
                    .cubicTo(cx + r * .65f, cy, cx + r * .3f, cy + r * .4f, cx, cy + r * .85f).close()
                g.strokePath(p, sw, c); g.strokeCircle(cx, cy - r * .25f, r * .22f, sw, c)
            }
            "clock" -> { g.strokeCircle(cx, cy, r * .78f, sw, c); g.line(cx, cy, cx, cy - r * .45f, sw, c); g.line(cx, cy, cx + r * .32f, cy + r * .18f, sw, c) }
            "compass" -> {
                g.strokeCircle(cx, cy, r * .78f, sw, c)
                g.fillPath(Path2().moveTo(cx, cy - r * .55f).lineTo(cx + r * .18f, cy).lineTo(cx - r * .18f, cy).close(), c)
                g.strokePath(Path2().moveTo(cx, cy + r * .55f).lineTo(cx + r * .18f, cy).lineTo(cx - r * .18f, cy).close(), sw * .7f, c)
            }
            "chevron" -> { g.line(cx + r * .2f, cy - r * .4f, cx - r * .2f, cy, sw, c); g.line(cx - r * .2f, cy, cx + r * .2f, cy + r * .4f, sw, c) }
            "back" -> { g.line(cx - r * .55f, cy, cx + r * .55f, cy, sw, c); g.line(cx + r * .55f, cy, cx + r * .1f, cy - r * .45f, sw, c); g.line(cx + r * .55f, cy, cx + r * .1f, cy + r * .45f, sw, c) }
            "play" -> g.fillPath(Path2().moveTo(cx - r * .35f, cy - r * .5f).lineTo(cx + r * .5f, cy).lineTo(cx - r * .35f, cy + r * .5f).close(), c)
            "pause" -> { g.rrect(cx - r * .42f, cy - r * .5f, r * .28f, r, r * .08f, c); g.rrect(cx + r * .14f, cy - r * .5f, r * .28f, r, r * .08f, c) }
            "check" -> { g.line(cx - r * .5f, cy, cx - r * .12f, cy + r * .38f, sw, c); g.line(cx - r * .12f, cy + r * .38f, cx + r * .55f, cy - r * .4f, sw, c) }
            "plus" -> { g.line(cx - r * .5f, cy, cx + r * .5f, cy, sw, c); g.line(cx, cy - r * .5f, cx, cy + r * .5f, sw, c) }
            "eye" -> {
                g.strokePath(Path2().moveTo(cx - r * .85f, cy).quadTo(cx, cy - r * .9f, cx + r * .85f, cy).quadTo(cx, cy + r * .9f, cx - r * .85f, cy).close(), sw, c)
                g.circle(cx, cy, r * .22f, c)
            }
            "qibla" -> { g.strokeRRect(cx - r * .55f, cy - r * .55f, r * 1.1f, r * 1.1f, r * .1f, sw, c); g.line(cx - r * .55f, cy - r * .2f, cx + r * .55f, cy - r * .2f, sw, c) }
            "convert" -> {
                g.line(cx - r * .6f, cy - r * .3f, cx + r * .6f, cy - r * .3f, sw, c); g.line(cx + r * .6f, cy - r * .3f, cx + r * .3f, cy - r * .6f, sw, c)
                g.line(cx + r * .6f, cy + r * .3f, cx - r * .6f, cy + r * .3f, sw, c); g.line(cx - r * .6f, cy + r * .3f, cx - r * .3f, cy + r * .6f, sw, c)
            }
            "book" -> {
                g.strokePath(Path2().moveTo(cx, cy - r * .5f).quadTo(cx - r * .4f, cy - r * .75f, cx - r * .8f, cy - r * .55f).lineTo(cx - r * .8f, cy + r * .6f)
                    .quadTo(cx - r * .4f, cy + r * .4f, cx, cy + r * .65f).quadTo(cx + r * .4f, cy + r * .4f, cx + r * .8f, cy + r * .6f).lineTo(cx + r * .8f, cy - r * .55f)
                    .quadTo(cx + r * .4f, cy - r * .75f, cx, cy - r * .5f).close(), sw, c)
                g.line(cx, cy - r * .5f, cx, cy + r * .62f, sw * .8f, c)
            }
            "abjad" -> { g.text("اب", cx, cy, s * .5f, c, 0, 2) }   // v13.1.7: two letters at a readable size (4 letters were ~7 dp)
            "globe" -> {
                g.strokeCircle(cx, cy, r * .78f, sw, c); g.line(cx - r * .78f, cy, cx + r * .78f, cy, sw * .8f, c)
                g.strokePath(Path2().moveTo(cx, cy - r * .78f).quadTo(cx + r * .62f, cy, cx, cy + r * .78f).quadTo(cx - r * .62f, cy, cx, cy - r * .78f).close(), sw * .8f, c)
            }
            "sensor" -> { g.strokeRRect(cx - r * .38f, cy - r * .7f, r * .76f, r * 1.4f, r * .14f, sw, c); g.strokeArc(cx, cy, r * .95f, -150f, 60f, sw * .8f, c); g.strokeArc(cx, cy, r * .95f, 30f, 60f, sw * .8f, c) }
            // ---- v9 icons
            "home" -> { val p = Path2().moveTo(cx - r * .74f, cy - r * .05f).lineTo(cx, cy - r * .78f).lineTo(cx + r * .74f, cy - r * .05f); g.strokePath(p, sw, c)
                g.strokeRRect(cx - r * .56f, cy - r * .18f, r * 1.12f, r * .96f, r * .14f, sw, c); g.strokeRRect(cx - r * .18f, cy + r * .28f, r * .36f, r * .5f, r * .08f, sw, c) }
            "grid" -> for (i in 0..1) for (j in 0..1) g.strokeRRect(cx - r * .78f + i * r * .86f, cy - r * .78f + j * r * .86f, r * .7f, r * .7f, r * .16f, sw, c)
            "cloud" -> { g.strokeCircle(cx - r * .28f, cy + r * .08f, r * .34f, sw, c); g.strokeCircle(cx + r * .18f, cy - r * .12f, r * .44f, sw, c); g.line(cx - r * .6f, cy + r * .42f, cx + r * .6f, cy + r * .42f, sw, c) }
            "help" -> { g.strokeCircle(cx, cy, r * .82f, sw, c); g.strokeArc(cx, cy - r * .2f, r * .26f, 180f, 230f, sw, c); g.line(cx + r * .02f, cy + r * .06f, cx, cy + r * .2f, sw, c); g.circle(cx, cy + r * .46f, sw * .8f, c) }
            "map" -> { val p = Path2().moveTo(cx - r * .8f, cy - r * .55f).lineTo(cx - r * .27f, cy - r * .78f).lineTo(cx + r * .27f, cy - r * .55f).lineTo(cx + r * .8f, cy - r * .78f)
                .lineTo(cx + r * .8f, cy + r * .55f).lineTo(cx + r * .27f, cy + r * .78f).lineTo(cx - r * .27f, cy + r * .55f).lineTo(cx - r * .8f, cy + r * .78f).close(); g.strokePath(p, sw, c)
                g.line(cx - r * .27f, cy - r * .78f, cx - r * .27f, cy + r * .55f, sw * .8f, c); g.line(cx + r * .27f, cy - r * .55f, cx + r * .27f, cy + r * .78f, sw * .8f, c) }
            "kaaba" -> { val p = Path2().moveTo(cx - r * .7f, cy - r * .3f).lineTo(cx, cy - r * .62f).lineTo(cx + r * .7f, cy - r * .3f).lineTo(cx + r * .7f, cy + r * .5f).lineTo(cx, cy + r * .8f).lineTo(cx - r * .7f, cy + r * .5f).close()
                g.fillPath(p, c); g.line(cx - r * .7f, cy - r * .08f, cx, cy + r * .22f, sw * 1.2f, 0xFFE8B84A.toInt()); g.line(cx, cy + r * .22f, cx + r * .7f, cy - r * .08f, sw * 1.2f, 0xFFE8B84A.toInt()) }
            "refresh" -> { g.strokeArc(cx, cy, r * .66f, -60f, 290f, sw, c); val p = Path2().moveTo(cx + r * .62f, cy - r * .78f).lineTo(cx + r * .44f, cy - r * .5f).lineTo(cx + r * .74f, cy - r * .4f); g.strokePath(p, sw, c) }
            "share" -> { g.strokeCircle(cx - r * .5f, cy, r * .2f, sw, c); g.strokeCircle(cx + r * .5f, cy - r * .5f, r * .2f, sw, c); g.strokeCircle(cx + r * .5f, cy + r * .5f, r * .2f, sw, c)
                g.line(cx - r * .32f, cy - r * .1f, cx + r * .32f, cy - r * .42f, sw, c); g.line(cx - r * .32f, cy + r * .1f, cx + r * .32f, cy + r * .42f, sw, c) }
            "alarm" -> { g.strokeCircle(cx, cy + r * .08f, r * .62f, sw, c); g.line(cx, cy + r * .08f, cx, cy - r * .28f, sw, c); g.line(cx, cy + r * .08f, cx + r * .26f, cy + r * .22f, sw, c)
                g.line(cx - r * .8f, cy - r * .5f, cx - r * .5f, cy - r * .78f, sw, c); g.line(cx + r * .8f, cy - r * .5f, cx + r * .5f, cy - r * .78f, sw, c) }
            "list" -> for (i in 0..2) { val y = cy - r * .5f + i * r * .5f; g.circle(cx + r * .62f, y, sw * .9f, c); g.line(cx - r * .7f, y, cx + r * .36f, y, sw, c) }
            "edit" -> { val p = Path2().moveTo(cx - r * .6f, cy + r * .66f).lineTo(cx - r * .5f, cy + r * .3f).lineTo(cx + r * .38f, cy - r * .58f).lineTo(cx + r * .64f, cy - r * .32f).lineTo(cx - r * .24f, cy + r * .56f).close(); g.strokePath(p, sw, c) }
            "search" -> { g.strokeCircle(cx - r * .12f, cy - r * .12f, r * .5f, sw, c); g.line(cx + r * .25f, cy + r * .25f, cx + r * .72f, cy + r * .72f, sw * 1.2f, c) }
            "battery" -> { g.strokeRRect(cx - r * .8f, cy - r * .4f, r * 1.44f, r * .8f, r * .16f, sw, c); g.rrect(cx + r * .68f, cy - r * .18f, r * .14f, r * .36f, r * .05f, c); g.rrect(cx - r * .64f, cy - r * .24f, r * .7f, r * .48f, r * .08f, c) }
            "chart" -> { g.line(cx - r * .76f, cy + r * .7f, cx + r * .76f, cy + r * .7f, sw, c); for (i in 0..2) { val hh = floatArrayOf(.6f, 1.1f, .85f)[i]; g.rrect(cx - r * .56f + i * r * .48f, cy + r * .58f - r * hh, r * .28f, r * hh, r * .06f, c) } }
            "user" -> { g.strokeCircle(cx, cy - r * .3f, r * .32f, sw, c); g.strokeArc(cx, cy + r * .8f, r * .66f, 200f, 140f, sw, c) }
            "heart" -> { val p = Path2().moveTo(cx, cy + r * .7f).cubicTo(cx - r * 1.1f, cy, cx - r * .5f, cy - r * .9f, cx, cy - r * .35f).cubicTo(cx + r * .5f, cy - r * .9f, cx + r * 1.1f, cy, cx, cy + r * .7f); g.strokePath(p, sw, c) }
            "trash" -> { g.line(cx - r * .7f, cy - r * .5f, cx + r * .7f, cy - r * .5f, sw, c); g.strokeRRect(cx - r * .5f, cy - r * .5f, r, r * 1.25f, r * .12f, sw, c); g.line(cx - r * .2f, cy - r * .72f, cx + r * .2f, cy - r * .72f, sw, c) }
            "bookmarkOn" -> { val p = Path2().moveTo(cx - r * .5f, cy - r * .8f).lineTo(cx + r * .5f, cy - r * .8f).lineTo(cx + r * .5f, cy + r * .8f).lineTo(cx, cy + r * .4f).lineTo(cx - r * .5f, cy + r * .8f).close(); g.fillPath(p, c) }
            "info" -> { g.strokeCircle(cx, cy, r * .82f, sw, c); g.line(cx, cy - r * .08f, cx, cy + r * .42f, sw, c); g.circle(cx, cy - r * .34f, sw * .8f, c) }
            "arrowup" -> { g.line(cx, cy + r * .7f, cx, cy - r * .7f, sw, c); g.line(cx - r * .45f, cy - r * .25f, cx, cy - r * .7f, sw, c); g.line(cx + r * .45f, cy - r * .25f, cx, cy - r * .7f, sw, c) }
            "wave" -> { val p = Path2(); for (i in 0..24) { val x = cx - r * .8f + i * r * 1.6f / 24; val y = cy + (sin(i / 24.0 * 4 * PI) * r * .3).toFloat(); if (i == 0) p.moveTo(x, y) else p.lineTo(x, y) }; g.strokePath(p, sw, c) }
            "infinity" -> { val p = Path2(); for (i in 0..48) { val t = i / 48.0 * 2 * PI; val d = 1 + sin(t) * sin(t); val x = cx + (r * .8 * cos(t) / d).toFloat(); val y = cy + (r * .8 * sin(t) * cos(t) / d).toFloat(); if (i == 0) p.moveTo(x, y) else p.lineTo(x, y) }; g.strokePath(p, sw, c) }
            "football" -> { g.strokeCircle(cx, cy, r * .78f, sw, c); val p = Path2(); for (i in 0..5) { val a = -PI / 2 + i * 2 * PI / 5; val x = cx + (cos(a) * r * .3).toFloat(); val y = cy + (sin(a) * r * .3).toFloat(); if (i == 0) p.moveTo(x, y) else p.lineTo(x, y) }; g.fillPath(p, c) }
            "zikr" -> { for (i in 0 until 9) { val a = i * 2 * PI / 9; g.circle(cx + (cos(a) * r * .55).toFloat(), cy + (sin(a) * r * .55).toFloat(), r * .14f, c) }; g.line(cx, cy + r * .55f, cx, cy + r * .95f, sw, c) }
            else -> g.strokeCircle(cx, cy, r * .6f, sw, c)
        }
    }
}
