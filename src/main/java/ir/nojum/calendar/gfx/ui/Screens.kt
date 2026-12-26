package ir.nojum.calendar.gfx.ui

import ir.nojum.calendar.gfx.data.Body
import ir.nojum.calendar.gfx.data.Providers
import ir.nojum.calendar.gfx.data.TodayInfo
import kotlin.math.*

/** Big screen title with subtitle (RTL). */
class Header(val title: String, val sub: String, val trailingIcon: String? = null, private val trailingText0: String? = null, val liveTrailing: (() -> String)? = null, val onTrailing: (() -> Unit)? = null) : Node() {
    private var subLines: List<String> = listOf(sub)
    override fun measure(width: Float): Float { w = width
        // v13.1.6 gate: a supporting line too long for narrow screens / large font wraps (was clipped off-screen)
        subLines = Measure.g?.wrap(sub, width, if (Theme.clean) M3.T.BODY_M else 13f, 0)?.takeIf { it.isNotEmpty() } ?: listOf(sub)
        h = 74f + (subLines.size - 1) * Theme.ts(if (Theme.clean) M3.T.BODY_M else 13f) * 1.5f; return h }
    private fun subText(g: G2, y: Float, size: Float, color: Int) { val lh = Theme.ts(size) * 1.5f; for ((i, l) in subLines.withIndex()) g.text(l, w, y + i * lh, size, color, 1, 0) }
    override fun draw(g: G2) {
        val trailingText = if (trailingText0 != null) (liveTrailing?.invoke() ?: trailingText0) else null
        if (Theme.clean) {
            val m = M3.c   // v13: M3 headline title in onSurface, supporting text, assist chip (left in RTL)
            g.exact { e -> e.textFit(title, w, 30f, w * .64f, M3.T.HEADLINE_M, m.onSurface, 1, 2)
                if (trailingText != null) { val tw = minOf(w * .36f, e.textWidth(trailingText, M3.T.LABEL_L, 1) + 48f)
                    e.rrect(0f, 12f, tw, 40f, 20f, m.surfaceContainerHigh); Icons.draw(e, trailingIcon ?: "pin", tw - 21f, 32f, 19f, m.primary, 2f); e.textFit(trailingText, tw - 37f, 32f, tw - 46f, M3.T.LABEL_L, m.onSurface, 1, 1) } }
            subText(g, 62f, M3.T.BODY_M, Theme.TEXT3)
            return
        }
        g.glowText(title, w, 30f, 28f, Theme.TEXT, C.a(Theme.accent, .55f), 14f, 1, 2)
        subText(g, 60f, 13f, Theme.TEXT2)
        if (trailingText != null) {
            val tw = g.textWidth(trailingText, 12.5f, 1) + 44f
            g.rrect(0f, 14f, tw, 34f, 17f, 0x1AFFFFFF); g.strokeRRect(.5f, 14.5f, tw - 1, 33f, 17f, 1f, Theme.HAIRLINE)
            Icons.draw(g, trailingIcon ?: "pin", tw - 18f, 31f, 18f, Theme.accent, 1.7f)
            g.text(trailingText, tw - 32f, 31f, 12.5f, Theme.TEXT, 1, 1)
        }
    }
    override fun onTouch(e: TouchEvent): Boolean { if (onTrailing != null && e.x < 160f) { if (e.type == Ev.UP) onTrailing.invoke(); return true }; return false }
}

/** Opens feature [id] when the feature agent has registered it, else shows [fallback] as a toast. */
/** #65: the occasion whose description page («توضیحات») is opened next (read by feat9.OccDescPage). */
object OccDescReq { @JvmField var id = -1; @JvmField var title = "" }

fun openOr(app: NojumApp, id: String, fallback: String) { if (app.hasFeature(id)) app.openFeature(id) else app.toast(fallback) }

fun minToFa(m: Int) = if (m < 0) "—" else Fa.time((m / 60) % 24, m % 60)

object TodayScreen {
    fun build(app: NojumApp): MutableList<Node> {
        val t = app.today
        val out = ArrayList<Node>()
        out += Header("امروز", "تقویم نجومی · ${Fa.weekdays[t.weekday]}", "pin", app.s.placeName, { app.s.placeName }) { openOr(app, "places", "انتخاب مکان") }
        if (app.s.kv.bool("fmt.school", false)) try { out += schoolCard(t) } catch (_: Throwable) {}
        val hidden = TodayCards.hidden(app.s)
        if (HomeHooks.liveSky == null) app.hasFeature("planetarium")
        for (id in TodayCards.order(app.s)) {
            if (id in hidden) continue
            when (id) {
                "livesky" -> HomeHooks.liveSky?.let { out += it(app) }
                "hero" -> { out += hero(app, t); if (app.s.kv.bool("home.classicCal", true)) try { out += CleanHome.monthCalendar(app) } catch (_: Throwable) {} }
                "sun" -> out += sunArc(app, t)
                "prayer" -> out += prayers(app, t)
                "moonikh" -> out += Row(listOf(moonCard(app, t), ikhCard(app, t)), floatArrayOf(1f, 1f), gap = 12f)
                "events" -> if (t.occasions.isNotEmpty()) out += GlassCard(Column(arrayListOf(SectionTitle("مناسبت‌ها و رویدادها"),
                    Chips(t.occasions.map { it.title to if (it.holiday) Theme.RED else if (it.kind == 3) Theme.accent2 else Theme.accent })), gap = 8f), pad = 14f)
                "planets" -> out += planetsCard(app, t)
                "sky" -> out += Button("مشاهده آسمان امشب در سه‌بعدی", "eye") { app.host.openScene("sky") }
                else -> HomeHooks.extra[id]?.let { f -> try { out += f(app) } catch (_: Throwable) {} }
            }
        }
        return out
    }

    /** v8: school-year card (Iran: 1 Mehr → 31 Khordad classes; summer otherwise). */
    private fun schoolCard(t: TodayInfo): Node {
        val J = ir.nojum.calendar.cal.Jalali
        val y = t.jalali.y; val m = t.jalali.m; val today = J.toJdn(y, m, t.jalali.d)
        val sy = if (m >= 7) y else y - 1
        val start = J.toJdn(sy, 7, 1); val end = J.toJdn(sy + 1, 3, 31)
        val line = if (today in start..end) {
            val wk = (today - start) / 7 + 1; val left = end - today
            "سال تحصیلی ${Fa.d(sy)}–${Fa.d(sy + 1)} · هفته‌ی ${Fa.d(wk)} · ${Fa.d(left)} روز تا پایان خرداد · ${if (today < J.toJdn(sy, 11, 1)) "نیم‌سال اول" else "نیم‌سال دوم"}"
        } else { val next = J.toJdn(y, 7, 1); "تعطیلات تابستان · ${Fa.d(next - today)} روز تا آغاز سال تحصیلی ${Fa.d(y)}–${Fa.d(y + 1)} (۱ مهر)" }
        return GlassCard(Column(arrayListOf(SectionTitle("سال تحصیلی"), Label(line, 13.5f, Theme.TEXT, 0, 1, 1.7f)), gap = 6f), pad = 14f)
    }

    private fun hero(app: NojumApp, t: TodayInfo) = GlassCard(Custom(236f) { g, w, h ->
        val day = Fa.d(t.jalali.d)
        // ornamental orbit rings behind the moon
        val mx = 92f; val my = h / 2 - 4f
        g.strokeCircle(mx, my, 84f, 1f, C.a(Theme.accent, .18f)); g.strokeArc(mx, my, 84f, -40f, 120f, 1.6f, C.a(Theme.accent, .7f))
        g.strokeCircle(mx, my, 70f, .8f, C.a(Theme.accent2, .15f))
        val anim = app.s.animIntensity > 0.01f && app.s.particles && !Ui.lite
        val orb = if (anim) (Ui.now / 1000.0 * 12.0 * app.s.animIntensity).toFloat() % 360f else 80f
        g.circle(mx + 84f * cos(orb * PI.toFloat() / 180f), my + 84f * sin(orb * PI.toFloat() / 180f), 3.5f, Theme.accent)
        g.circle(mx + 70f * cos(-orb * 1.7f * PI.toFloat() / 180f), my + 70f * sin(-orb * 1.7f * PI.toFloat() / 180f), 2f, Theme.accent2)
        g.radial(mx, my, 80f, intArrayOf(0x30FFFFFF, 0x00FFFFFF))
        val waxDeg = if (t.moonWaxing) 0f else 180f // Iran (north hemisphere): waxing lit on the right
        g.planet("tex/moon.webp", mx, my, 58f, waxDeg, t.moonIllum.toFloat())
        g.text(t.moonPhaseName, mx, h - 18f, 12f, Theme.TEXT2, 0, 1)
        if (anim) Ui.ambient()
        // date block (right): primary calendar big, the others below (each toggleable)
        val s = app.s
        val jal = Fa.d(t.jalali.d) to (Fa.months[t.jalali.m - 1] + " " + Fa.d(t.jalali.y))
        val greg = Fa.d(t.gregorian.d) to (Fa.gMonths[t.gregorian.m - 1] + " " + Fa.d(t.gregorian.y))
        val hij = Fa.d(t.hijri.d) to (Fa.hMonths[t.hijri.m - 1] + " " + Fa.d(t.hijri.y))
        val prim = when (s.calPrimary) { 1 -> hij; 2 -> greg; else -> jal }
        val shape = s.kv.int("ui.badge", 7)
        if (shape == 7) g.glowText(prim.first, w - 6f, 72f, 82f, Theme.accent, C.a(Theme.accent, .7f), 22f, 1, 2)
        else DateBadge.draw(g, w - 52f, 70f, 46f, shape, Theme.accent, prim.first, if (prim.first.length > 1) 50f else 58f)
        g.text(prim.second, w - 6f, 136f, 22f, Theme.TEXT, 1, 2)
        g.text(Fa.weekdays[t.weekday], w - 6f, 166f, 15f, if (t.isHolidayToday) Theme.RED else Theme.TEXT2, 1, 1)
        val sec = ArrayList<String>()
        if (s.calPrimary != 0 && s.showJalali) sec += jal.first + " " + jal.second
        if (s.calPrimary != 2 && s.showGregorian) sec += greg.first + " " + greg.second
        if (s.calPrimary != 1 && s.showHijri) sec += hij.first + " " + hij.second
        for ((i, l) in sec.take(2).withIndex()) g.text(l, w - 6f, 196f + i * 22f, 12.5f, Theme.TEXT3, 1, 0)
        if (t.isHolidayToday) { g.rrect(w - 190f, 16f, 54f, 24f, 12f, C.a(Theme.RED, .18f)); g.text("تعطیل", w - 163f, 28f, 11.5f, Theme.RED, 0, 1) }
    }, pad = 14f, glow = Theme.accent)

    private fun sunArc(app: NojumApp, t: TodayInfo) = GlassCard(Custom(132f) { g, w, h ->
        val now = CleanHome.nowMinutes(app)
        val cx = w / 2; val base = h - 34f; val rx = w / 2 - 34f; val ry = 74f
        val p = ((now - t.sunrise).toFloat() / max(1, t.sunset - t.sunrise)).coerceIn(-0.05f, 1.05f)
        // horizon + dotted arc
        g.line(10f, base, w - 10f, base, 1f, Theme.HAIRLINE)
        val path = Path2(); val n = 60
        for (i in 0..n) { val a = PI * i / n; val x = cx + (rx * cos(a)).toFloat(); val y = base - (ry * sin(a)).toFloat(); if (i == 0) path.moveTo(x, y) else path.lineTo(x, y) }
        g.strokePath(path, 1.4f, C.a(Theme.accent, .35f))
        // travelled part (RTL: sun rises on the right = east)
        val done = Path2(); val pc = p.coerceIn(0f, 1f)
        for (i in 0..(n * pc).toInt()) { val a = PI * i / n; val x = cx + (rx * cos(a)).toFloat(); val y = base - (ry * sin(a)).toFloat(); if (i == 0) done.moveTo(x, y) else done.lineTo(x, y) }
        g.strokePath(done, 3f, Theme.accent)
        val sa = PI * pc; val sx = cx + (rx * cos(sa)).toFloat(); val sy = base - (ry * sin(sa)).toFloat()
        if (p in 0f..1f) { g.radial(sx, sy, 30f, intArrayOf(C.a(0xFFFFD27A.toInt(), .9f), C.a(0xFFFF9A3A.toInt(), .35f), 0x00FF9A3A), floatArrayOf(0f, .35f, 1f)); g.circle(sx, sy, 8f, 0xFFFFF4D6.toInt()) }
        else { g.circle(cx, base - ry * .55f, 3f, Theme.TEXT3) }
        g.text("طلوع " + minToFa(t.sunrise), w - 10f, h - 14f, 12.5f, Theme.TEXT2, 1, 1)
        g.text("ظهر " + minToFa(t.noon), cx, h - 14f, 12.5f, Theme.accent, 0, 1)
        g.text("غروب " + minToFa(t.sunset), 10f, h - 14f, 12.5f, Theme.TEXT2, -1, 1)
        val dl = t.sunset - t.sunrise
        g.text("طول روز ${Fa.d(dl / 60)} ساعت و ${Fa.d(dl % 60)} دقیقه", w - 10f, 14f, 12f, Theme.TEXT3, 1, 0)
    }, pad = 14f)

    private fun prayers(app: NojumApp, t: TodayInfo): Node {
        val now = CleanHome.nowMinutes(app)
        val next = t.prayer.indexOfFirst { it.minutesOfDay > now }.let { if (it < 0) 0 else it }
        return GlassCard(Column(arrayListOf(SectionTitle("اوقات شرعی", "به افق ${app.s.placeName} · روش ${CleanHome.METHOD_SHORT.getOrElse(app.s.kv.int("prayer.method", 0)) { CleanHome.METHOD_SHORT[0] }}"), Custom(172f) { g, w, h ->
            val cols = 3; val cw = (w - 16f) / cols; val ch = 68f
            for ((i, r) in t.prayer.withIndex()) {
                val x = w - (i % cols + 1) * cw - (i % cols) * 8f; val y = (i / cols) * (ch + 10f)
                val hot = i == next
                if (hot) { g.shadowRRect(x, y, cw, ch, 16f, 14f, C.a(Theme.accent, .5f)); g.gradRRect(x, y, cw, ch, 16f, x, y, x + cw, y + ch, intArrayOf(C.a(Theme.accent, .30f), C.a(Theme.accent2, .12f))) }
                else g.rrect(x, y, cw, ch, 16f, 0x10FFFFFF)
                g.strokeRRect(x + .5f, y + .5f, cw - 1, ch - 1, 16f, 1f, if (hot) C.a(Theme.accent, .8f) else Theme.HAIRLINE)
                g.text(r.name, x + cw / 2, y + 22f, 12f, if (hot) Theme.TEXT else Theme.TEXT2, 0, 1)
                g.text(minToFa(r.minutesOfDay), x + cw / 2, y + 47f, 19f, if (hot) Theme.accent else Theme.TEXT, 0, 2)
                if (r.note.isNotEmpty()) g.textFit(r.note, x + cw / 2, y + 62f, cw - 8f, 9.5f, Theme.TEXT3, 0, 0)
            }
            val left = (t.prayer[next].minutesOfDay - now + 1440) % 1440
            g.text("تا ${t.prayer[next].name}: ${Fa.d(left / 60)} ساعت و ${Fa.d(left % 60)} دقیقه", w / 2, h - 6f, 12f, Theme.accent, 0, 1)
        }), gap = 6f), pad = 14f)
    }

    private fun moonCard(app: NojumApp, t: TodayInfo) = GlassCard(Custom(176f, { app.host.openScene("moon") }) { g, w, h ->
        g.text("ماه", w, 14f, 15f, Theme.TEXT, 1, 2)
        g.planet("tex/moon.webp", w / 2, 70f, 34f, if (t.moonWaxing) 0f else 180f, t.moonIllum.toFloat())
        g.text("روشنایی ${Fa.d((t.moonIllum * 100).roundToInt())}٪", w / 2, 122f, 12.5f, Theme.TEXT2, 0, 1)
        g.text("سن ${Fa.d(String.format("%.1f", t.moonAgeDays))} روز · ${t.moonSignFa}", w / 2, 144f, 11.5f, Theme.TEXT3, 0, 0)
        if (t.qamarDarAqrab) { g.rrect(4f, h - 22f, w - 8f, 22f, 11f, C.a(Theme.RED, .2f)); g.text("قمر در عقرب", w / 2, h - 11f, 11.5f, Theme.RED, 0, 2) }
        else g.text("قمر در عقرب نیست", w / 2, h - 11f, 11f, Theme.GREEN, 0, 1)
    }, pad = 12f)

    private fun ikhCard(app: NojumApp, t: TodayInfo) = GlassCard(Custom(176f) { g, w, h ->
        g.text("اختیارات", w, 14f, 15f, Theme.TEXT, 1, 2)
        val c = Theme.saadColor(t.saadNahsFa)   // #97: نحس red, ممتزج amber, سعد green
        g.radial(w / 2, 72f, 44f, intArrayOf(C.a(c, .35f), C.a(c, 0f)))
        g.strokeCircle(w / 2, 72f, IKH_R, 2f, C.a(c, .8f))
        for (it in ikhLines(g, w, h, t.saadNahsFa, t.planetaryHourFa))
            if (it.glow) g.glowText(it.s, w / 2, it.y, it.size, c, C.a(c, .6f), 8f, 0, it.wt)
            else g.text(it.s, w / 2, it.y, it.size, if (it.paren) C.a(c, .85f) else it.col, 0, it.wt)
    }, pad = 12f)
    /** v12.0.17 #113: the ring holds only the short verdict (fitted to the ring's inner width); «(بدیمن)» etc. sits under the ring;
     *  every other line is shrunk (then ellipsised) to the card's content width. Pure layout so the gate can measure it. */
    const val IKH_R = 30f
    class IkhLine(val s: String, val y: Float, val size: Float, val wt: Int, val maxW: Float, val glow: Boolean = false, val paren: Boolean = false, val col: Int = 0)
    fun ikhLines(g: G2, w: Float, h: Float, verdict: String, hour: String): List<IkhLine> {
        fun fit(s0: String, size: Float, wt: Int, maxW: Float, min: Float): Pair<String, Float> {
            var z = size; while (z > min && g.textWidth(s0, z, wt) > maxW) z -= .5f
            if (g.textWidth(s0, z, wt) <= maxW) return s0 to z
            var t = s0; while (t.length > 1 && g.textWidth("$t…", z, wt) > maxW) t = t.substring(0, t.length - 1).trimEnd()
            return "$t…" to z }
        val v = verdict.trim(); val i = v.indexOf(" (")
        val short = if (i > 0) v.substring(0, i) else v; val paren = if (i > 0) v.substring(i + 1) else ""
        val inner = (IKH_R - 4f) * 2f; val cw = w - 4f
        val out = ArrayList<IkhLine>()
        fit(short, 22f, 2, inner, 9f).let { (s, z) -> out += IkhLine(s, 72f, z, 2, inner, glow = true) }
        if (paren.isNotEmpty()) fit(paren, 11f, 1, cw, 8f).let { (s, z) -> out += IkhLine(s, 72f + IKH_R + 10f, z, 1, cw, paren = true) }
        fit(hour, 13f, 1, cw, 9f).let { (s, z) -> out += IkhLine(s, 130f, z, 1, cw, col = Theme.TEXT) }
        fit("ساعت سیاره‌ای (کلدانی)", 11f, 0, cw, 8f).let { (s, z) -> out += IkhLine(s, 149f, z, 0, cw, col = Theme.TEXT3) }
        fit("تفسیر سنتی", 10.5f, 0, cw, 8f).let { (s, z) -> out += IkhLine(s, h - 9f, z, 0, cw, col = Theme.TEXT3) }
        return out
    }

    private fun planetsCard(app: NojumApp, t: TodayInfo): Node {
        val vis = Body.values().filter { it != Body.EARTH }
        return GlassCard(Column(arrayListOf(SectionTitle("سیارات امشب", "قابل رؤیت با چشم غیرمسلح پررنگ‌ترند"), Custom(92f, { app.host.openScene("solar") }) { g, w, h ->
            val cw = w / vis.size
            for ((i, b) in vis.withIndex()) {
                val cx = w - (i + .5f) * cw; val on = b.fa in t.visiblePlanets
                val r = when (b) { Body.JUPITER, Body.SATURN -> 18f; Body.URANUS, Body.NEPTUNE -> 14f; else -> 12f }
                if (on) g.radial(cx, 34f, r * 2.2f, intArrayOf(C.a(Theme.accent, .25f), C.a(Theme.accent, 0f)))
                fun ring(a0: Float) { if (b == Body.SATURN) { g.save(); g.translate(cx, 34f); g.rotate(-18f); g.scale(1f, .28f); g.strokeArc(0f, 0f, r * 1.75f, a0, 180f, 3.2f, 0xAAD8C9A0.toInt(), false); g.restore() } }
                ring(180f); g.planet(b.tex, cx, 34f, r, 200f, .92f); ring(0f)
                g.text(b.fa, cx, 74f, 11f, if (on) Theme.TEXT else Theme.TEXT3, 0, if (on) 1 else 0)
            }
        }), gap = 6f), pad = 14f)
    }
}

object CalendarScreen {
    var viewY = 0; var viewM = 0; var selDay = 0; var tab = 0
    fun build(app: NojumApp): MutableList<Node> {
        val t = app.today
        if (viewY == 0) { viewY = t.jalali.y; viewM = t.jalali.m; selDay = t.jalali.d }
        val out = ArrayList<Node>()
        out += Header("تقویم", "خورشیدی · قمری · میلادی", "calendar", "برو به تاریخ") { datePicker(app) }
        out += TabBar(listOf("ماه", "سال", "مناسبت‌ها"), tab) { tab = it; app.rebuild() }
        when (tab) {
            0 -> { out += monthCard(app, t); out += dayDetail(app) }
            1 -> out += yearGrid(app, t)
            else -> out += upcoming(app, t)
        }
        return out
    }

    /** Occasions of the next ~3 Jalali months (real data from the calendar module). */
    private fun upcoming(app: NojumApp, t: TodayInfo): Node {
        val rows = ArrayList<Node>()
        var y = t.jalali.y; var m = t.jalali.m
        for (k in 0 until 3) {
            val mi = Providers.today.month(y, m)
            for (d in 1..mi.days) {
                if (k == 0 && d < t.jalali.d) continue
                for (o in mi.events[d] ?: emptyList()) if (rows.size < 40)
                    rows += ListItem(o.title, "${Fa.d(d)} ${Fa.months[m - 1]}" + if (o.holiday) " · تعطیل رسمی" else "", if (o.kind == 1) "moon" else if (o.kind == 3) "star" else "sun", if (o.holiday) Theme.RED else 0, chevron = true) { ExtraOccList.open(app, o) }
            }
            m++; if (m > 12) { m = 1; y++ }
        }
        if (rows.isEmpty()) rows += EmptyArt("art_search", "مناسبتی یافت نشد")
        return ListCard(rows, "مناسبت‌های پیش‌رو")
    }

    private fun monthCard(app: NojumApp, t: TodayInfo): Node {
        val mi = Providers.today.month(viewY, viewM)
        val ws = app.s.weekStart.coerceIn(0, 2); val fw = (mi.firstWeekday - ws + 7) % 7
        val rows = (fw + mi.days + 6) / 7
        return GlassCard(Custom(64f + rows * 58f) { g, w, h ->
            g.text("${Fa.months[viewM - 1]} ${Fa.d(viewY)}", w / 2, 16f, 19f, Theme.TEXT, 0, 2)
            Icons.draw(g, "chevron", 18f, 16f, 22f, Theme.accent, 2f)
            g.save(); g.translate(w - 18f, 16f); g.rotate(180f); Icons.draw(g, "chevron", 0f, 0f, 22f, Theme.accent, 2f); g.restore()
            val cw = w / 7
            val wd = arrayOf("ش", "ی", "د", "س", "چ", "پ", "ج")
            for (i in 0 until 7) g.text(wd[(i + ws) % 7], w - (i + .5f) * cw, 48f, 12f, if ((i + ws) % 7 == 6) Theme.RED else Theme.TEXT3, 0, 1)
            for (d in 1..mi.days) {
                val idx = fw + d - 1; val col = idx % 7; val row = idx / 7
                val cx = w - (col + .5f) * cw; val cy = 88f + row * 58f
                val isToday = viewY == t.jalali.y && viewM == t.jalali.m && d == t.jalali.d
                val sel = d == selDay
                if (sel) { g.shadowRRect(cx - cw / 2 + 4, cy - 25f, cw - 8, 50f, 14f, 12f, C.a(Theme.accent, .5f)); g.gradRRect(cx - cw / 2 + 4, cy - 25f, cw - 8, 50f, 14f, cx, cy - 25f, cx, cy + 25f, intArrayOf(C.a(Theme.accent, .45f), C.a(Theme.accent2, .2f))) }
                if (isToday) g.strokeRRect(cx - cw / 2 + 4, cy - 25f, cw - 8, 50f, 14f, 1.6f, Theme.accent)
                val c = if (mi.holidays[d]) Theme.RED else Theme.TEXT
                g.text(Fa.d(d), cx, cy - 5f, 17f, c, 0, if (sel || isToday) 2 else 1)
                val gd = ir.nojum.calendar.gfx.data.Placeholder.d2g(ir.nojum.calendar.gfx.data.Placeholder.j2d(viewY, viewM, d))
                g.text(Fa.d(gd.d), cx, cy + 15f, 9.5f, Theme.TEXT3, 0, 0)
                if (mi.events.containsKey(d)) g.circle(cx + cw / 2 - 12f, cy - 17f, 2.6f, if (mi.holidays[d]) Theme.RED else Theme.accent2)
                else if (ir.nojum.calendar.gfx.data.ExtraOccasions.of(mi.jdn1 + d - 1).isNotEmpty()) g.circle(cx + cw / 2 - 12f, cy - 17f, 2.2f, 0xFF2F9E62.toInt())   // v12.3 #135
            }
        }.also { n -> n.onTapAt = { x, y -> tapGrid(app, x, y, n.w, fw, mi.days) } }, pad = 14f, glow = Theme.accent2)
    }

    private fun tapGrid(app: NojumApp, x: Float, y: Float, w: Float, first: Int, days: Int) {
        if (y < 32f) { if (x < 50f) step(app, 1) else if (x > w - 50f) step(app, -1); return }
        val cw = w / 7; val col = ((w - x) / cw).toInt(); val row = ((y - 63f) / 58f).toInt()
        val d = row * 7 + col - first + 1
        if (d in 1..days) { selDay = d; app.rebuild() }
    }
    private fun step(app: NojumApp, k: Int) { viewM += k; if (viewM > 12) { viewM = 1; viewY++ }; if (viewM < 1) { viewM = 12; viewY-- }; selDay = 1; app.rebuild() }

    private fun dayDetail(app: NojumApp): Node {
        val mi = Providers.today.month(viewY, viewM)
        val ev = mi.events[selDay] ?: emptyList()
        val wd = (mi.firstWeekday + selDay - 1) % 7 // weekday name index (Sat = 0), independent of week start
        val rows = ArrayList<Node>()
        rows += ListItem("${Fa.weekdays[wd]} ${Fa.d(selDay)} ${Fa.months[viewM - 1]}", if (mi.holidays[selDay]) "تعطیل" else "روز کاری", "calendar", if (mi.holidays[selDay]) Theme.RED else 0)
        val diff = try { ir.nojum.calendar.cal.Jalali.toJdn(viewY, viewM, selDay) - (java.time.LocalDate.now().toEpochDay() + 2440588).toInt() } catch (_: Exception) { 0 }
        rows += ListItem(daysLabel(diff), daysDetail(diff), "clock", if (diff == 0) Theme.accent else if (diff > 0) Theme.GREEN else Theme.TEXT3)
        for (o in ev) rows += ListItem(o.title, (if (o.holiday) "تعطیل رسمی" else "مناسبت") + " · " + daysLabel(diff) + (if (o.kind != 3) " · توضیحات" else ""), "star", if (o.holiday) Theme.RED else Theme.accent2,
            chevron = true, onTap = { ExtraOccList.open(app, o) })   // occasion tap fix: one path for every row (astro rows open the events page)
        val rz = ir.nojum.calendar.gfx.data.ExtraOccasions.of(mi.jdn1 + selDay - 1)   // v12.3 #135
        if (ev.isEmpty() && rz.isEmpty()) rows += ListItem("مناسبتی ثبت نشده", "داده‌های کامل از ماژول تقویم", "book", Theme.TEXT3)
        if (rz.isNotEmpty()) return Column(arrayListOf(ListCard(rows), GlassCard(ExtraOccList.of(app, rz, 25), pad = 14f)), gap = 12f)
        return ListCard(rows)
    }

    /** «۱۲ روز مانده» / «امروز» / «۵ روز گذشته» */
    fun daysLabel(d: Int): String = when { d == 0 -> "همین امروز"; d == 1 -> "فردا"; d == -1 -> "دیروز"; d > 0 -> "${Fa.d(d)} روز مانده"; else -> "${Fa.d(-d)} روز گذشته" }
    fun daysDetail(d: Int): String {
        val a = kotlin.math.abs(d); if (a < 7) return if (d >= 0) "تا این روز" else "از این روز"
        val parts = ArrayList<String>()
        val y = a / 365; val m = (a % 365) / 30; val r = (a % 365) % 30
        if (y > 0) parts += "${Fa.d(y)} سال"; if (m > 0) parts += "${Fa.d(m)} ماه"; if (r > 0) parts += "${Fa.d(r)} روز"
        return "≈ " + parts.joinToString(" و ") + " · ${Fa.d(a / 7)} هفته و ${Fa.d(a % 7)} روز" + (if (d > 0) " مانده" else " گذشته")
    }

    private fun yearGrid(app: NojumApp, t: TodayInfo) = GlassCard(Custom(4 * 150f) { g, w, h ->
        val cw = w / 3; val chh = 150f
        for (m in 1..12) {
            val mi = Providers.today.month(viewY, m); val col = (m - 1) % 3; val row = (m - 1) / 3
            val x0 = w - (col + 1) * cw; val y0 = row * chh
            g.text(Fa.months[m - 1], x0 + cw / 2, y0 + 14f, 13f, if (m == t.jalali.m && viewY == t.jalali.y) Theme.accent else Theme.TEXT, 0, 2)
            val dw = (cw - 10f) / 7
            val fw = (mi.firstWeekday - app.s.weekStart.coerceIn(0, 2) + 7) % 7
            for (d in 1..mi.days) { val idx = fw + d - 1; val cx = x0 + cw - 5f - (idx % 7 + .5f) * dw; val cy = y0 + 36f + (idx / 7) * 18f
                val today = m == t.jalali.m && d == t.jalali.d && viewY == t.jalali.y
                if (today) g.circle(cx, cy, 8f, Theme.accent)
                g.text(Fa.d(d), cx, cy, 8.5f, if (today) 0xFF000000.toInt() else if (mi.holidays[d]) Theme.RED else Theme.TEXT2, 0, 0) }
        }
    }, pad = 10f)

    fun datePicker(app: NojumApp) {
        var y = viewY; var m = viewM; var d = selDay
        val years = (1..3000).map { Fa.d(it) }   // v12.0.9: was 1300–1500
        val row = Row(listOf(WheelPicker((1..31).map { Fa.d(it) }, d - 1) { d = it + 1 }, WheelPicker(Fa.months.toList(), m - 1) { m = it + 1 }, WheelPicker(years, (y - 1).coerceIn(0, 2999)) { y = it + 1 }), floatArrayOf(1f, 1.6f, 1.2f), gap = 6f)
        app.showDialog(Dialog("برو به تاریخ", row, listOf("برو" to { viewY = y; viewM = m; selDay = d.coerceAtMost(Providers.today.month(y, m).days); tab = 0; app.rebuild() }, "انصراف" to {})))
    }
}

object AstroScreen {
    fun build(app: NojumApp): MutableList<Node> {
        val out = ArrayList<Node>()
        out += Header("نجوم", "رصدخانه‌ی جیبی · سه‌بعدی و بلادرنگ")
        out += scene(app, "solar", "منظومه شمسی", "موقعیت واقعی سیارات · جابه‌جایی در زمان", "tex/saturn.webp", 0xFFE8C27A.toInt(), true)
        out += Row(listOf(small(app, "moon", "ماه", "فاز دقیق و رقص ماه", "tex/moon.webp", 0xFFCFD6E6.toInt()), small(app, "earth", "زمین", "شب و روز زنده", "tex/earth_day.webp", 0xFF5CB8FF.toInt())), gap = 12f)
        out += scene(app, "sky", "افلاک‌نما", "گوشی را به آسمان بگیرید · صورت‌های فلکی", "tex/milkyway.webp", 0xFF9C8CFF.toInt(), false)
        out += ListCard(listOf(ListItem("فاصله‌ها", "فاصله‌ی لحظه‌ای خورشید، ماه و سیارات از شهر شما", "sun", 0xFFFFB84A.toInt(), chevron = true) { openOr(app, "distance", "") },
            ListItem("رویدادهای نجومی", "کسوف، خسوف، مقارنه‌ها و بارش شهابی", "star", chevron = true) { openOr(app, "events", "رویدادهای نجومی") },
            ListItem("ستارگان و صورت‌های فلکی", "نام فارسی ستاره‌ها و ۸۸ صورت فلکی", "moon", chevron = true) { openOr(app, "stars", "") }, ListItem("اسطرلاب و ساعت نجومی", "اسطرلاب زنده برای عرض جغرافیایی شما", "compass", chevron = true) { openOr(app, "astrolabe", "") }, ListItem("تاریخچه‌ی گرفتگی‌ها", "خورشید و ماه‌گرفتگی‌ها از ۱۹۰۰ تا ۲۱۰۰", "sun", chevron = true) { openOr(app, "eclipses", "") }, ListItem("واژه‌نامه‌ی نجوم", "معنی فارسی اصطلاحات نجومی", "abjad", chevron = true) { openOr(app, "glossary", "") }), "ابزارهای رصدی")
        return out
    }
    private fun scene(app: NojumApp, id: String, t: String, sub: String, tex: String, glow: Int, planet: Boolean) = GlassCard(Custom(170f) { g, w, h ->
        if (planet) {
            val cx = 92f; val cy = h / 2
            g.radial(cx, cy, 110f, intArrayOf(C.a(glow, .35f), C.a(glow, 0f)))
            for (k in 0..3) g.strokeCircle(cx, cy, 30f + k * 18f, .8f, C.a(glow, .18f))
            fun ring(a0: Float) { g.save(); g.translate(cx, cy); g.rotate(-20f); g.scale(1f, .26f); g.strokeArc(0f, 0f, 68f, a0, 180f, 9f, 0x99D8C9A0.toInt(), false); g.strokeArc(0f, 0f, 56f, a0, 180f, 5f, 0x66C9B48A, false); g.restore() }
            ring(180f); g.planet(tex, cx, cy, 40f, 210f, .95f); ring(0f)
        } else {
            g.save(); g.clipRRect(-14f, -14f, w + 28f, h + 28f, 24f); g.image(tex, -14f, -14f, w + 28f, h + 28f, .85f); g.restore()
            g.gradRRect(-14f, -14f, w + 28f, h + 28f, 24f, 0f, 0f, w, 0f, intArrayOf(0x00000000, 0xCC000000.toInt()))
            Icons.draw(g, "sensor", 70f, h / 2, 58f, C.a(glow, .9f), 2.4f)
        }
        g.text(t, w - 4f, 52f, 24f, Theme.TEXT, 1, 2); g.text(sub, w - 4f, 86f, 12.5f, Theme.TEXT2, 1, 0)
        g.rrect(w - 112f, 112f, 108f, 34f, 17f, C.a(glow, .2f)); g.strokeRRect(w - 112f, 112f, 108f, 34f, 17f, 1f, C.a(glow, .7f))
        g.text("ورود ←", w - 58f, 129f, 13f, glow, 0, 2)
    }, pad = 14f, glow = glow, onTap = { app.host.openScene(id) })
    private fun small(app: NojumApp, id: String, t: String, sub: String, tex: String, glow: Int) = GlassCard(Custom(168f) { g, w, h ->
        g.radial(w / 2, 62f, 70f, intArrayOf(C.a(glow, .3f), C.a(glow, 0f)))
        g.planet(tex, w / 2, 62f, 44f, 200f, .8f, 0f)
        g.text(t, w / 2, 126f, 17f, Theme.TEXT, 0, 2); g.text(sub, w / 2, 150f, 11.5f, Theme.TEXT2, 0, 0)
    }, pad = 12f, glow = glow, onTap = { app.host.openScene(id) })
}

object ToolsScreen {
    class Tool(val id: String, val icon: String, val title: String, val sub: String)
    val groups = listOf(
        "تقویم‌ها" to listOf(Tool("hub-calendars", "globe", "تقویم‌های جهان و کهن", "۱۷ گاه‌شماری · جهان · کهن"), Tool("occasions6", "star", "تقویم‌های مناسبت", "۲۳ دسته · شخصی · گوگل"),
            Tool("convert-date", "convert", "تبدیل تاریخ", "شمسی · قمری · میلادی"), Tool("events", "bell", "مناسبت‌ها", "با روزشمار"), Tool("nowruz", "sun", "تحویل سال و فصل‌ها", "هر سال، هر کشور"),
            Tool("world-events", "globe", "تعطیلات جهان", "۲۴۸ کشور"), Tool("iran-history", "book", "تقویم تاریخ ایران", "دفاع مقدس، سلسله‌ها"), Tool("histmap", "globe", "نقشه‌ی تاریخی", "مرزها از ۳۴۰۰ پ.م تا امروز"), Tool("hub-datefmt", "font", "قالب تاریخ و ساعت", "تقویم‌ها، اعلان، ویجت")),
        "زمان و شمارش" to listOf(Tool("countdown", "calendar", "روزشمار و تولد", "با یادآور"), Tool("hub-datecalc", "calendar", "سن و فاصله‌ی تاریخ", "سن دقیق، سه تاریخ، سن قانونی"),
            Tool("remaining", "clock", "مانده‌ی زمان", "حلقه، باتری، ساعت شنی"), Tool("worldclock", "globe", "ساعت جهانی", "اختلاف ساعت"),
            Tool("clocks6", "clock", "گالری ساعت‌ها", "۲۴ مدل عقربه‌ای و دیجیتال"), Tool("aod", "eye", "همیشه‌روشن (AOD)", "ساعت و تاریخ روی قفل")),
        "سعد و نحس (تقویم سنتی، با منبع)" to listOf(Tool("hourwheel", "clock", "چرخ ۲۴ ساعت کواکب", "هر تاریخ، حتی گذشته"), Tool("qamar6", "moon", "قمر در عقرب (گرافیکی)", "استوایی، نجومی، صورت فلکی"), Tool("hours", "clock", "ساعات کواکب", "امروز"),
            Tool("scorpio", "moon", "قمر در عقرب (فهرست)", "۱۲ ماه آینده"), Tool("mansions6", "moon", "منازل ماه", "۲۸ منزل با زمان ورود"),
            Tool("dignities", "star", "شرف، وبال و حدود", "جدول‌های بطلمیوس"), Tool("natal6", "planet", "زایچه (محاسبه)", "طالع، خانه‌ها، نظرها")),
        "آسمان و نجوم" to listOf(Tool("hub-121", "planet", "نجوم علمی و ابزارهای ۱۲.۱", "۲۶ صفحه‌ی تازه · روش و منبع هر عدد"), Tool("saad122", "book", "سعد و نحس (با منبع)", "مکارم، بحار، کافی، المیزان"), Tool("planetarium", "eye", "افلاک‌نما", "آسمان واقعی همین لحظه"), Tool("skyday", "sun", "گرگ‌ومیش و نور روز", "ساعت طلایی و آبی، گرفت"), Tool("sunscene", "sun", "طلوع و غروب زنده", "افق متحرک"), Tool("sunmoon-charts", "sun", "نمودارهای خورشید و ماه", "مسیر فصلی، سایه، ارتفاع ماه"), Tool("telescope-calc", "eye", "ماشین‌حساب تلسکوپ", "بزرگ‌نمایی، تفکیک، قرص ایری"), Tool("planet-compare", "planet", "مقایسه‌ی سیارات", "اندازه، سرعت، حلقه‌ی رجعی"), Tool("sun-earth-year", "sun", "خورشید و زمین در یک سال", "ورود به برج‌ها، طول روز، آنالما، حضیض زمین"), Tool("moon-planets-year", "planet", "ماه و سیارات در یک سال", "حضیض و اوج ماه، کشیدگی، قدر و قطر سیارات"), Tool("moon-occult", "moon", "اختفا و اجتماع ماه", "پوشاندن ستاره و سیاره، بیشترین ارتفاع ماه"), Tool("transits-mv", "sun", "گذر عطارد و زهره", "عبور از روی قرص خورشید"), Tool("planet-motion", "planet", "سرعت و مقابله‌ی سیارات", "رجعت، مقابله با خورشید"), Tool("night-altaz", "star", "اجرام در شب", "ارتفاع و سمت از غروب تا طلوع"), Tool("year-compare", "calendar", "مقایسه‌ی دو سال", "تحویل، طول فصل‌ها، ماه‌های قمری"),
            Tool("moonring", "moon", "ماه و منازل", "حلقه‌ی ۲۸ منزل"), Tool("sky", "eye", "آسمان شب", "سیارات و رجعت"), Tool("stars", "star", "ستارگان", "۸۸ صورت فلکی"), Tool("eclipses", "sun", "گرفتگی‌ها", "۱۹۰۰ تا ۲۱۰۰"),
            Tool("astrolabe", "compass", "اسطرلاب", "ساعت نجومی"), Tool("aurora", "star", "دنباله‌دار و شهاب", "بارش‌های سالانه"), Tool("glossary", "abjad", "واژه‌نامه", "معنی اصطلاحات")),
        "مذهبی" to listOf(Tool("prayer", "clock", "اوقات شرعی", "هر شهر و روستا"), Tool("prayer2", "clock", "اوقات دو شهر", "کنار هم"), Tool("shari-exact", "moon", "اوقات شرعی دقیق", "نیمه‌شب، زوال، روزه، نماز آیات"), Tool("prayerset", "clock", "روش اوقات", "عصر، عشاء، مختصات"),
            Tool("adhan", "bell", "اذان‌گو", "اذان و پیش از اذان"), Tool("quran", "book", "قرآن کریم", "اعراب رنگی و ترجمه"), Tool("qibla", "qibla", "قبله‌نما", "با قطب‌نمای گوشی"), Tool("tasbih", "star", "ذکر شمار", "صلوات خاصه"),
            Tool("shia", "moon", "تقویم شیعه", "مناسبت‌های مذهبی"), Tool("muharram", "moon", "روزشمار محرم و صفر", "روز به روز"), Tool("hijri-months", "moon", "ورود ماه‌های قمری", "رمضان، قدر، عیدها"),
            Tool("islamcalc", "abjad", "محاسبات شرعی", "تکلیف، مهریه، خمس"), Tool("mafatih", "book", "مفاتیح الجنان", "باب اول، متن کامل"), Tool("shrines", "compass", "حرم‌ها و زیارتگاه‌ها", "جهت و فاصله"), Tool("occwiki", "book", "دانشنامه‌ی مناسبت‌ها", "ویکی‌پدیای فارسی")),
        "زندگی و کار" to listOf(Tool("accounting", "convert", "حسابداری", "درآمد، هزینه، گزارش"), Tool("installments", "calendar", "اقساط", "سررسید و یادآور"), Tool("shifts", "clock", "شیفت کاری", "چرخه‌ی صبح، عصر، شب"),
            Tool("timetable", "book", "برنامه‌ی کلاسی", "جدول هفتگی"), Tool("notes", "book", "یادداشت‌ها", "نوت‌برداری"), Tool("bmi", "sensor", "شاخص توده‌ی بدن", "قد، وزن و محدوده‌ی سالم")),
        "ابزار و آنلاین" to listOf(Tool("compass6", "compass", "قطب‌نما و تراز", "پیشرفته با حباب"), Tool("weather", "sun", "آب‌وهوا", "انیمیشنی"), Tool("online", "globe", "اخبار و ارز", "RSS و ریال/تومان"),
            Tool("units", "convert", "تبدیل واحد و بازار", "طلا، سکه، ۶۳ مبدل"), Tool("distance", "pin", "فاصله‌ها", "شهرها، ماه، سیارات"), Tool("sea", "globe", "فاصله تا دریا و رود", "دریا، دریاچه، رود، مرز"), Tool("places", "pin", "مکان‌ها", "شهرها و روستاها")))
    val tools get() = groups.flatMap { it.second }
    /** v9 groups prepended in the clean layout (astrology suite, calendars hub, classic sections). */
    /** v9/v12 groups prepended in the minimal layout. v12: every tile opens a real page (audited by the JVM «audit» check);
     *  the v9 astrology tiles that had no page behind them were removed, the real ones re-pointed. */
    val v9Groups = listOf(
        "مرکز" to listOf(Tool("astrohub", "planet", "رصدخانه‌ی سه‌بعدی", "منظومه، ماه، زمین"), Tool("todo", "list", "کارها و چک‌لیست", "با سررسید و یادآور"),
            Tool("diagnostics", "battery", "عیب‌یابی هشدارها", "مجوزها و آزمایش اذان"), Tool("notifs", "bell", "اعلان‌ها", "هر نوع جدا، پیش‌نمایش زنده"), Tool("statusbar", "bell", "نوار وضعیت", "عدد روزها در نوار بالا"), Tool("salawat", "star", "صلوات خاصه امام رضا", "یادآور روزانه"),
            Tool("datetpl", "calendar", "قالب تاریخ و ساعت", "اعلان، نوار وضعیت، ویجت"), Tool("seconds", "clock", "نمایش ثانیه", "برنامه، اعلان، ویجت"), Tool("countries", "globe", "کشورها", "پرچم، پایتخت، ارز، زبان"),
            Tool("glossary", "abjad", "اصطلاحات ساده", "حوت ← برج ماهی"), Tool("appearance", "palette", "ظاهر و ویجت‌ها", "رنگ، ویجت، نماد"), Tool("credits", "book", "منابع و مجوزها", "داده‌های آفلاین"), Tool("share-studio", "share", "اشتراک و خروجی", "تصویر روز، PDF، عکس‌نوشته، تقویم گوشی")))
    fun build(app: NojumApp): MutableList<Node> {
        val out = ArrayList<Node>()
        if (Theme.clean) return buildClean(app)
        out += Header("ابزارها", "${Fa.d(tools.size)} ابزار در ${Fa.d(groups.size)} دسته")
        var ci = 0
        for ((title, list) in groups) {
            out += SectionTitle(title)
            for (i in list.indices step 2) out += Row(listOfNotNull(tile(app, list[i], ci + i), if (i + 1 < list.size) tile(app, list[i + 1], ci + i + 1) else Spacer(118f)), gap = 12f)
            ci += list.size
        }
        return out
    }
    // ---------------------------------------------------------------- v13.1 information architecture (real-phone review)
    /** One Tools entry: a single page, or a MERGED page whose related pages become tabs. Every original page id still opens
     *  directly (deep links, widgets, search); only the duplicate entry points are gone. */
    class Entry(val id: String, val icon: String, val title: String, val sub: String, val tabs: List<String> = emptyList())
    val TOOLS13: List<Pair<String, List<Entry>>> = listOf(
        "تقویم و تاریخ" to listOf(
            Entry("m-calendars", "globe", "تقویم‌های جهان و کهن", "همه‌ی تقویم‌ها، کنار هم، جهان، کهن", listOf("calviews", "sidebyside", "world-cal", "ancient")),
            Entry("m-dates", "convert", "تبدیل و محاسبه‌ی تاریخ", "تبدیل، سن دقیق، اختلاف سه تاریخ، سن‌های قانونی، بارداری", listOf("convert-date", "callab", "diff3", "agecalc", "v121-conception")),
            Entry("m-occasions", "star", "مناسبت‌ها", "روزشمار مناسبت‌ها، تکمیلی، دانشنامه، تعطیلات جهان", listOf("events", "v121-occextra", "occwiki", "world-events")),
            Entry("m-time", "clock", "روزشمار و زمان", "روزشمار و تولد، مانده‌ی زمان، ساعت جهانی، مقیاس‌های زمان", listOf("countdown", "remaining", "worldclock", "v121-time")),
            Entry("m-year", "sun", "سال و فصل‌ها", "تحویل سال، خورشید و زمین، ماه و سیارات، مقایسه‌ی دو سال", listOf("nowruz", "sun-earth-year", "moon-planets-year", "year-compare")),
            Entry("m-history", "book", "تاریخ و کشورها", "تقویم تاریخ ایران، نقشه‌ی تاریخی، کشورها", listOf("iran-history", "histmap", "countries"))),
        "اوقات شرعی و مذهبی" to listOf(
            Entry("m-prayer", "mosque", "اوقات شرعی", "امروز، دو شهر، اوقات دقیق", listOf("prayer", "prayer2", "shari-exact")),
            Entry("m-qibla", "compass", "قبله و جهت‌ها", "قبله‌نما، قطب‌نما و تراز، حرم‌ها", listOf("qibla", "compass6", "shrines")),
            Entry("m-quran", "book", "قرآن، دعا و ذکر", "قرآن کریم، مفاتیح، ذکر شمار، صلوات خاصه", listOf("quran", "mafatih", "tasbih", "salawat")),
            Entry("m-religcal", "moon", "تقویم مذهبی", "تقویم شیعه، محرم و صفر، ماه‌های قمری، محاسبات شرعی", listOf("shia", "muharram", "hijri-months", "islamcalc"))),
        "سعد و نحس (تقویم سنتی، با منبع)" to listOf(
            Entry("m-saad", "star", "سعد و نحس و ساعات", "با منبع، ساعات کواکب، چرخ ۲۴ ساعت", listOf("saad122", "hours", "hourwheel")),
            Entry("m-moonscorp", "moon", "ماه، عقرب و منازل", "قمر در عقرب (گرافیکی و فهرست)، منازل، حلقه‌ی ماه", listOf("qamar6", "scorpio", "mansions6", "moonring")),
            Entry("m-natal", "planet", "زایچه و احکام", "زایچه، شرف و وبال و حدود", listOf("natal6", "dignities"))),
        "زندگی و کار" to listOf(
            Entry("m-plans", "list", "کارها و برنامه‌ها", "کارها، شیفت کاری، برنامه‌ی کلاسی، یادداشت‌ها", listOf("todo", "shifts", "timetable", "notes")),
            Entry("m-money", "chart", "حساب و اقساط", "حسابداری شخصی، اقساط", listOf("accounting", "installments")),
            Entry("bmi", "user", "شاخص توده‌ی بدن", "قد، وزن و محدوده‌ی سالم")),
        "ابزار و آنلاین" to listOf(
            Entry("weather", "cloud", "آب‌وهوا", "امروز و روزهای آینده"),
            Entry("m-online", "globe", "اخبار، ارز و واحدها", "اخبار، نرخ ارز، طلا و ۶۳ مبدل", listOf("online", "units")),
            Entry("m-distance", "pin", "فاصله‌ها", "شهرها، ماه و سیارات، دریا و رود و مرز", listOf("distance", "sea")),
            Entry("share-studio", "share", "اشتراک و خروجی", "تصویر روز، PDF، عکس‌نوشته، تقویم گوشی")))
    /** Astronomy lives in the Sky tab (one place), grouped the same way. */
    val SKY13: List<Entry> = listOf(
        Entry("astrohub", "orbit", "رصدخانه‌ی سه‌بعدی", "منظومه، ماه و زمین"),
        Entry("m-skynight", "star", "آسمان شب", "افلاک‌نما، سیارات، اجرام در شب، ستارگان، دنباله‌دار و شهاب", listOf("planetarium", "sky", "night-altaz", "stars", "aurora")),
        Entry("m-sun", "sun", "خورشید و روز", "گرگ‌ومیش، طلوع و غروب زنده، نمودارها، گذر عطارد و زهره", listOf("skyday", "sunscene", "sunmoon-charts", "transits-mv")),
        Entry("m-planets", "planet", "سیارات و ماه", "مقایسه، سرعت و مقابله، اختفا و اجتماع، فاصله‌ها", listOf("planet-compare", "planet-motion", "moon-occult", "distance")),
        Entry("m-eclipse", "sun", "گرفت‌ها", "تاریخچه‌ی گرفتگی‌ها و مسیر سایه‌ی کسوف", listOf("eclipses", "v121-eclipse-map")),
        Entry("m-instruments", "compass", "ابزارهای نجومی", "اسطرلاب، ماشین‌حساب تلسکوپ", listOf("astrolabe", "telescope-calc")),
        Entry("hub-121", "planet", "نجوم علمی (۱۲.۱)", "رؤیت هلال، ماهواره‌ها، کیفیت رصد، مختصات و …"),
        Entry("glossary", "abjad", "واژه‌نامه", "معنی ساده‌ی اصطلاحات"))
    /** Ids that appear inside a merged page or the Sky list → the 12.1 hub skips them (nothing in two places). */
    val placed: Set<String> by lazy { (TOOLS13.flatMap { it.second } + SKY13).flatMap { e -> if (e.tabs.isEmpty()) listOf(e.id) else e.tabs }.toSet() }

    fun open(app: NojumApp, e: Entry) { if (e.tabs.isEmpty()) openOr(app, e.id, e.title) else Merged.open(app, e.id, e.title, e.sub, e.tabs) }
    fun rows(app: NojumApp, list: List<Entry>): List<Node> = list.map { e -> ListItem(e.title, e.sub, e.icon, chevron = true) { open(app, e) } }

    private fun buildClean(app: NojumApp): MutableList<Node> {
        val out = ArrayList<Node>()
        out += Header("ابزارها", "${Fa.d(TOOLS13.sumOf { it.second.size })} ابزار در ${Fa.d(TOOLS13.size)} دسته · نجوم در زبانه‌ی آسمان، تنظیمات در زبانه‌ی تنظیمات")
        // v13: reminders (the former «یادآوری» tab) live at the top of Tools
        out += Tile(88f, { M3.c.secondaryContainer }, { app.openPage("reminders", "یادآوری", "روزشمار، کارها، هشدار و اعلان‌ها") { a -> RemindersScreen.build(a).drop(1).toMutableList() } }) { g, w, h ->
            val m = M3.c; Paint13.badge(g, w - 38f, h / 2, 22f, "bell", 1, m.primary, m.onPrimary)
            g.exact { e -> // v13.1.7: the subtitle wraps to a second line (it dropped «اقساط و شیفت» at 320 dp × 1.3)
                val sub = "روزشمار، کارها، اذان‌گو، اقساط و شیفت"; val th = Theme.ts(M3.T.TITLE_M) * 1.3f
                val bh = e.textBlock(sub, w - 74f, 0f, w - 110f, M3.T.BODY_S, 0, 1, 0, 2, draw = false); val top = (h - th - 2f - bh) / 2
                e.textFit("یادآوری‌ها", w - 74f, top + th / 2, w - 110f, M3.T.TITLE_M, m.onSecondaryContainer, 1, 1)
                e.textBlock(sub, w - 74f, top + th + 2f, w - 110f, M3.T.BODY_S, m.onSecondaryContainer, 1, 0, 2)
                Icons.draw(e, "chevron", 24f, h / 2, 24f, m.onSecondaryContainer) } }.also { it.radius = 24f }
        for ((title, list) in TOOLS13) out += ListCard(rows(app, list), title)
        return out
    }
    private fun cleanTile(app: NojumApp, tl: Tool): Node = GlassCard(Custom(104f) { g, w, h ->
        // v13: icon on an M3E shape (cookie / clover / sunny / circle, varied by tool) in the secondary container tone
        val m = M3.c; Paint13.badge(g, w / 2, 22f, 23f, tl.icon, (tl.id.hashCode() and 3), m.secondaryContainer, m.onSecondaryContainer)
        var sz = 13f; while (sz > 10f && g.textWidth(tl.title, sz, 2) > w) sz -= .5f
        g.text(tl.title, w / 2, 64f, sz, Theme.TEXT, 0, 2)
        g.textFit(tl.sub, w / 2, 88f, w, 10.5f, Theme.TEXT3, 0, 0)
    }, pad = 10f, radius = 22f, onTap = { if (app.hasFeature(tl.id)) app.openFeature(tl.id) else app.toast("${tl.title} — در دسترس نیست") })
    private fun tile(app: NojumApp, tl: Tool, i: Int): Node {
        val col = Theme.presets[i % Theme.presets.size].accent
        return GlassCard(Custom(112f) { g, w, h ->
            g.radial(w - 26f, 26f, 40f, intArrayOf(C.a(col, .35f), C.a(col, 0f)))
            g.rrect(w - 48f, 4f, 44f, 44f, 14f, C.a(col, .16f)); Icons.draw(g, tl.icon, w - 26f, 26f, 26f, col, 2f)
            g.text(tl.title, w - 4f, 70f, 15f, Theme.TEXT, 1, 2); g.text(tl.sub, w - 4f, 94f, 11.5f, Theme.TEXT3, 1, 0)
        }, pad = 14f, onTap = { if (app.hasFeature(tl.id)) app.openFeature(tl.id) else app.toast("${tl.title} — در دسترس نیست") })
    }
}

object SettingsScreen {
    private fun seg(title: String, tabs: List<String>, sel: Int, on: (Int) -> Unit): List<Node> = listOf(SectionTitle(title), TabBar(tabs, sel.coerceIn(0, tabs.size - 1), on))
    private fun sw(title: String, sub: String?, icon: String, on: Boolean, f: (Boolean) -> Unit) = ListItem(title, sub, icon, trailing = Switch(on, f))
    private fun card(title: String, sub: String?, items: List<Node>) = GlassCard(Column(ArrayList<Node>().also { it += SectionTitle(title, sub); it.addAll(items) }, gap = 10f), pad = 14f)

    /** v13.1.6 settings redesign: a short top level (search, quick personalisation, ten groups with an icon and one line each);
     *  every earlier setting moved into a group page (none removed). Groups open as pages with the usual back header. */
    class Group(val id: String, val title: String, val sub: String, val icon: String, val build: (NojumApp) -> MutableList<Node>)
    val groups: List<Group> by lazy { listOf(
        Group("look", "ظاهر و رنگ", "روشن، تیره، سیاه AMOLED · رنگ تأکید · پوسته · رنگ تعطیلات", "palette") { gLook(it) },
        Group("text", "قلم، اندازه و اعداد", "قلم دلخواه · اندازه و ضخامت نوشته · ارقام فارسی یا لاتین · قالب تاریخ", "font") { gText(it) },
        Group("home", "صفحه‌ی امروز", "چیدمان و نمایش کارت‌ها · صحنه‌ی مناسبت و شدت پویانمایی آن", "home") { gHome(it) },
        Group("widgets", "ویجت، آیکون و ساعت", "سبک و شفافیت ویجت · آیکون برنامه · ساعت‌ها و همیشه‌روشن", "grid") { gWidgets(it) },
        Group("calendar", "تقویم و مناسبت‌ها", "تقویم‌های نمایش‌داده‌شده · شروع و آخر هفته · تقویم قمری · مناسبت‌ها", "calendar") { gCal(it) },
        Group("prayer", "اوقات شرعی و اذان", "روش محاسبه · صدای اذان و پیش‌اذان · عیب‌یابی هشدارها", "alarm") { gPrayer(it) },
        Group("notif", "اعلان‌ها و نوار وضعیت", "اعلان تاریخ، صدا و هشدارها · نوار وضعیت · باتری و صفحه‌ی قفل", "bell") { gNotif(it) },
        Group("motion", "پویانمایی و باتری", "سطح پویانمایی · صرفه‌جویی باتری · حالت سبک · پس‌زمینه‌ی کیهانی", "wave") { gMotion(it) },
        Group("place", "مکان و نمایش", "شهر شما · ۱۲۰ هرتز · تمام‌صفحه · لرزش · صفحه‌کلید", "pin") { gPlace(it) },
        Group("advanced", "پیشرفته", "منبع‌ها · قمر در عقرب · نجوم علمی · سه‌بعدی · پشتیبان · گزارش کندی · درباره", "settings") { gAdv(it) }) }
    fun group(id: String) = groups.firstOrNull { it.id == id }
    /** Opens a group page («تنظیمات › …»). */
    fun openGroup(app: NojumApp, id: String) { val gr = group(id) ?: return; app.openPage("settings:$id", gr.title, gr.sub) { gr.build(it) } }

    /** Search text (kept while the app runs); results are built from the text of every group page. */
    @JvmStatic var query = ""
    private var index: List<Array<String>>? = null   // [text, detail, group id]
    private fun norm(t: String) = t.lowercase().replace('\u200c', ' ').replace('ي', 'ی').replace('ك', 'ک').replace('ة', 'ه').replace(Regex("\\s+"), " ").trim()
    private fun buildIndex(app: NojumApp): List<Array<String>> {
        val out = ArrayList<Array<String>>(); val seen = HashSet<String>()
        fun add(t: String?, d: String?, gid: String) { if (t.isNullOrBlank()) return; if (seen.add(gid + "|" + t)) out += arrayOf(t, d ?: "", gid) }
        fun walk(n: Node, gid: String) { when (n) { is ListItem -> add(n.title, n.subtitle, gid); is SectionTitle -> add(n.t, n.sub, gid)
            is Seg -> add(n.tabs.joinToString(" · "), null, gid); is TabBar -> add(n.tabs.joinToString(" · "), null, gid); else -> {} }
            for (k in n.kids) walk(k, gid) }
        for (gr in groups) { add(gr.title, gr.sub, gr.id); try { for (n in gr.build(app)) walk(n, gr.id) } catch (_: Throwable) {} }
        return out
    }
    fun search(app: NojumApp, q: String): List<Array<String>> {
        val words = norm(q).split(' ').filter { it.isNotEmpty() }; if (words.isEmpty()) return emptyList()
        val idx = index ?: buildIndex(app).also { index = it }
        return idx.filter { e -> val hay = norm(e[0] + " " + e[1] + " " + (group(e[2])?.title ?: "")); words.all { hay.contains(it) } }
    }
    /** Text entry through the feature module's keyboard (phone IME or the in-app one), reached by reflection like the pages. */
    private fun editText(app: NojumApp, title: String, initial: String, cb: (String) -> Unit) {
        try { val c = Class.forName("ir.nojum.calendar.gfx.ui.feat.FInput"); val i = c.getField("INSTANCE").get(null)
            c.getMethod("edit", NojumApp::class.java, String::class.java, String::class.java, Int::class.javaPrimitiveType, Function1::class.java).invoke(i, app, title, initial, 0, cb)
        } catch (t: Throwable) { app.toast("جست‌وجو در دسترس نیست") }
    }
    private fun searchBox(app: NojumApp) = Custom(54f, { editText(app, "جست‌وجو در تنظیمات", query) { q -> query = q; app.rebuild() } }) { g, w, hh ->
        val m = M3.c; g.rrect(0f, 0f, w, hh, hh / 2, if (Theme.clean) m.surfaceContainerHigh else Theme.CHIP)
        Icons.draw(g, "search", w - 28f, hh / 2, 20f, Theme.TEXT2, 1.8f)
        val empty = query.isEmpty()
        // v13.1.6 gate: the hint keeps as many examples as fit the box (no ellipsis at 320 dp / font ×1.3)
        val hint = if (!empty) query else HINTS.firstOrNull { g.textWidth(it, 14.5f, 0) <= w - 80f } ?: HINTS.last()
        g.textFit(hint, w - 50f, hh / 2, w - 76f, 14.5f, if (empty) Theme.TEXT3 else Theme.TEXT, 1, if (empty) 0 else 1)
    }
    private val HINTS = listOf("جست‌وجو در تنظیمات (مثلاً «قلم»، «اذان»، «ویجت»)", "جست‌وجو (مثلاً «قلم»، «اذان»، «ویجت»)",
        "جست‌وجو (مثلاً «قلم»، «اذان»)", "جست‌وجو (مثلاً «اذان»)", "جست‌وجو در تنظیمات")
    private var lastWidgetPush = 0L
    private fun pushWidgets(app: NojumApp) { val n = System.currentTimeMillis(); if (n - lastWidgetPush > 350) { lastWidgetPush = n; app.host.action("widgets") } }
    /** a one-of-many choice as chips (✓ on the current one) — for options too long for a segmented row */
    private fun pick(items: List<String>, sel: Int, on: (Int) -> Unit): Node = Chips(items.mapIndexed { i, t -> (if (i == sel) "✓ " else "") + t to (if (i == sel) Theme.accent else Theme.TEXT3) }) { i -> on(i) }

    /** v13.1.6: the home layout picker — a live miniature of each layout in the current colours; tap to switch (home rebuilds at once). */
    fun layoutPicker(app: NojumApp): Node {
        val L = Home13.LAYOUTS
        val n = Custom(160f, null) { g, w, _ -> val m = M3.c; val cur = Home13.layout(app.s); val cw = (w - (L.size - 1) * 8f) / L.size
            g.exact { e -> for ((i, p) in L.withIndex()) { val x = w - (i + 1) * cw - i * 8f; val sel = p.first == cur
                val ph = 112f; val k = Motion.glide("lp-" + p.first, if (sel) 1f else 0f, if (sel) 1f else 0f)
                e.rrect(x, 0f, cw, ph, 14f, m.background); e.strokeRRect(x + .5f, .5f, cw - 1f, ph - 1f, 14f, 1f + 1.5f * k, C.mix(m.outlineVariant, m.primary, k))
                val ix = x + 8f; val iw = cw - 16f
                fun bar(y: Float, hh: Float, c: Int, r: Float = 4f, ww: Float = iw, rx: Boolean = true) = e.rrect(if (rx) ix + iw - ww else ix, y, ww, hh, r, c)
                when (p.first) {
                    "synthesis" -> { bar(10f, 6f, m.onSurfaceVariant, 3f, iw * .5f); bar(20f, 10f, m.onSurface, 3f, iw * .7f); bar(36f, 26f, m.primary, 6f); bar(66f, 18f, m.tile, 5f)
                        e.rrect(ix, 88f, iw * .48f, 16f, 5f, m.tile); e.rrect(ix + iw * .52f, 88f, iw * .48f, 16f, 5f, m.tile) }
                    "sunarc" -> { bar(10f, 10f, m.onSurface, 3f, iw * .75f); var px = 0f; var py = 0f
                        for (j in 0..14) { val u = j / 14f; val xx = ix + iw - u * iw; val yy = 66f - kotlin.math.sin(u * Math.PI).toFloat() * 34f; if (j > 0) e.line(px, py, xx, yy, 1.6f, m.sun); px = xx; py = yy }
                        e.circle(ix + iw * .75f, 66f - kotlin.math.sin(.25f * Math.PI).toFloat() * 34f, 3f, m.sun); bar(74f, 18f, m.tile, 5f); bar(96f, 8f, m.onSurfaceVariant, 3f, iw * .6f) }
                    "focus" -> { bar(10f, 9f, m.onSurface, 3f, iw * .45f); bar(24f, 40f, m.primaryContainer, 7f); bar(68f, 38f, m.tile, 6f) }
                    else -> { bar(10f, 8f, m.onSurface, 3f, iw * .5f); bar(22f, 22f, m.tile, 5f); bar(48f, 30f, m.tile, 5f); bar(82f, 22f, m.tile, 5f) }
                }
                val lc = if (sel) m.primary else m.onSurfaceVariant; val lw = if (sel) 3 else 1; val sp = p.second.indexOf(' ')
                if (sp > 0 && e.textWidth(p.second, M3.T.LABEL_M, lw) > cw - 4f) {   // v13.1.6 gate: wrap «کلاسیک (صفحه‌ی پیشین)» instead of shrinking it
                    e.textFit(p.second.substring(0, sp), x + cw / 2, ph + 14f, cw - 2f, M3.T.LABEL_M, lc, 0, lw)
                    e.textFit(p.second.substring(sp + 1), x + cw / 2, ph + 34f, cw - 2f, M3.T.LABEL_M, lc, 0, lw)
                } else e.textFit(p.second, x + cw / 2, ph + 20f, cw - 2f, M3.T.LABEL_M, lc, 0, lw, .6f) } }
        }
        n.onTapAt = { x, _ -> val cw = n.w / L.size; val i = ((n.w - x) / cw).toInt().coerceIn(0, L.size - 1)
            Ui.haptic(); app.s.kv.put(Home13.KEY_LAYOUT, L[i].first); Ui.cacheGen++; app.rebuild() }
        return n
    }

    fun build(app: NojumApp): MutableList<Node> {
        val s = app.s; val h = app.host
        val out = ArrayList<Node>()
        out += Header("تنظیمات", "شخصی‌سازی ساده · همه‌چیز با جست‌وجو پیدا می‌شود")
        if (Theme.clean) out += Custom(76f) { g, w, h -> VecArt.draw(g, "art_settings", w / 2 - 60f, 2f, 120f, 72f) }   // v13.1.2 vector art
        out += searchBox(app)
        if (query.isNotBlank()) {
            val res = search(app, query)
            if (res.isEmpty()) out += GlassCard(Label("چیزی پیدا نشد. واژه‌ی دیگری را امتحان کنید یا از گروه‌های زیر بگردید.", 13.5f, Theme.TEXT2, 0, 1), pad = 16f)
            else out += ListCard(res.take(40).map { e -> val gr = group(e[2])!!; ListItem(e[0], gr.title + (if (e[1].isNotBlank() && e[1] != gr.sub) " · " + e[1] else ""), gr.icon, chevron = true) { openGroup(app, gr.id) } as Node }, "نتیجه‌ها (${Fa.d(res.size)})")
            out += Button("پاک کردن جست‌وجو", "refresh", filled = false) { query = ""; index = null; app.rebuild() }
        }

        // v13.1.1 «حالت ساده»: first row of Settings
        out += GlassCard(Column(arrayListOf(ListItem("حالت ساده (درشت و آسان)", "تاریخ، مناسبت و اوقات اذان با نوشته‌ی خیلی درشت؛ برای سالمندان و کم‌سوها", "eye", Theme.accent,
            trailing = Switch(Simple.on) { Simple.setOn(app, it) })), gap = 10f), pad = 14f)   // v13.1.7: one control (the switch); the duplicate button squeezed the text
        LaunchPolicy.placeCard(app)?.let { out += it }   // v13.1.2: quiet place confirmation (was a launch dialog)
        // quick personalisation: the four things people change most, right here
        out += card("شخصی‌سازی سریع", null, listOf(
            SectionTitle("چیدمان صفحه‌ی اصلی"), layoutPicker(app),
            SectionTitle("حالت نمایش"),
            Seg(listOf("مطابق گوشی", "روشن", "تیره", "سیاه AMOLED"), s.kv.int("ui.mode", 0)) { s.kv.put("ui.mode", it); app.restyle(); h.refreshNotification() },
            SectionTitle("رنگ تأکید"), AccentPicker(if (s.accent != 0) s.accent else Theme.accent) { s.accent = it; Theme.load(s); Ui.cacheGen++; Ui.frame() },
            SectionTitle("اندازه‌ی نوشته"),
            Slider(s.fontScale, 0.8f, 1.5f, 0.05f, format = { Fa.d((it * 100).roundToInt()) + "٪" }) { s.fontScale = it; Theme.fontScale = it },
            sw("صحنه‌ی متحرک بالای صفحه‌ی اول", "نوروز، یلدا، اعیاد، سوگواری‌ها و منظره‌ی روزهای عادی", "star", s.kv.bool("fx.occasion", true)) { s.kv.put("fx.occasion", it); ir.nojum.calendar.gfx.ui.occasion.OccasionFx.configure(s.kv); app.rebuild() },
            Button("اعمال در کل برنامه", "check", filled = false) { app.restyle(); h.refreshNotification() }))
        fun rows(ids: List<String>) = ids.mapNotNull { id -> group(id)?.let { gr -> ListItem(gr.title, gr.sub, gr.icon, chevron = true) { openGroup(app, gr.id) } as Node } }
        out += ListCard(rows(listOf("look", "text", "home", "widgets")), "شخصی‌سازی")
        out += ListCard(rows(listOf("calendar", "prayer", "notif")), "تقویم، اذان و اعلان")
        out += ListCard(rows(listOf("motion", "place", "advanced")), "سیستم")
        return out
    }


    private fun gLook(app: NojumApp): MutableList<Node> {
        val s = app.s; val h = app.host
        val out = ArrayList<Node>()
        out += card("ظاهر برنامه", "سبک متریال ۳ اکسپرسیو (پیش‌فرض) یا سبک نجومی کلاسیک · روشن، تیره یا مطابق گوشی؛ همه‌ی بخش‌ها در هر دو سبک در دسترس‌اند", listOf(
            Seg(listOf("متریال ۳ (پیش‌فرض)", "نجومی کلاسیک"), s.kv.int("ui.style", 0)) { s.kv.put("ui.style", it); app.restyle(); h.refreshNotification() },
            *(if (s.kv.int("ui.style", 0) == 1) arrayOf<Node>(Seg(listOf("پارسی کلاسیک (تازه)", "کلاسیک قدیمی"), s.kv.int("astral.palette", 0)) { s.kv.put("astral.palette", it); app.restyle(); h.refreshNotification() }) else emptyArray()),
            *(if (s.kv.int("ui.style", 0) == 1) arrayOf<Node>(ListItem("تزئینات نجومی", "کاغذ کهنه (روشن) یا بافت آسمان شب (تیره)، حلقه‌ی اسطرلاب و منطقةالبروج، قاب‌های طلایی", "sun",
                trailing = Switch(s.kv.bool("astral.ornate", true)) { s.kv.put("astral.ornate", it); app.restyle() })) else emptyArray()),
            Seg(listOf("مطابق گوشی", "روشن", "تیره", "سیاه AMOLED"), s.kv.int("ui.mode", 0)) { s.kv.put("ui.mode", it); app.restyle(); h.refreshNotification() }))
        out += card("پوسته", "رنگ‌بندی فضای عمیق برای نمایشگر AMOLED", listOf(presetStrip(app),
            sw("رنگ پویا (Material You)", if (Theme.dynamicAvailable) "رنگ‌ها از کاغذدیواری گوشی" else "نیازمند اندروید ۱۲ یا بالاتر", "eye", s.dynamicColor && Theme.dynamicAvailable) {
                if (!Theme.dynamicAvailable) { app.toast("این گوشی رنگ پویا ندارد"); return@sw }; Theme.setDynamic(s, it); app.restyle(); h.refreshNotification() },
            SectionTitle("رنگ تأکید", "روی دکمه‌ها، عنوان‌ها و نشانه‌ها؛ همان لحظه اعمال می‌شود"), AccentPicker(if (s.accent != 0) s.accent else Theme.accent) { s.accent = it; Theme.load(s); Ui.cacheGen++; Ui.frame() },   // v13.1.6: live in both styles (the M3 seed follows the accent)
            Row(listOf(Button("استودیوی رنگ", "plus") { openOr(app, "theme", "استودیوی رنگ") },
                Button("رنگ‌های پیش‌فرض", filled = false) { Theme.resetCustomColors(s); app.restyle(); h.refreshNotification() }), gap = 10f),
            Button("اعمال رنگ در کل برنامه", "check", filled = false) { app.restyle(); h.refreshNotification() }))
        // ---- v13.1 holiday / weekend / dot colours (live)
        run {
            val pal = Holi.PALETTE; fun nm(c: Int) = Holi.PALETTE_NAMES[pal.indexOf(c).coerceAtLeast(0)]
            val curH = s.kv.int("hol.color", 0); val curW = s.kv.int("hol.wkColor", 0)
            val DOTS = intArrayOf(0, 0xFFD32F2F.toInt(), 0xFF1565C0.toInt(), 0xFF2E7D32.toInt(), 0xFF6A1B9A.toInt(), 0xFFEF6C00.toInt(), 0xFF00838F.toInt(), 0xFFAD1457.toInt())
            out += ListCard(listOf<Node>(
                SectionTitle("رنگ تعطیلات", "عدد روزهای تعطیل رسمی در تقویم"),
                Chips(pal.mapIndexed { i, c -> (if (c == curH) "✓ " else "") + Holi.PALETTE_NAMES[i] to (if (c == 0) M3.c.holiday else c) }) { i -> s.kv.put("hol.color", pal[i]); app.liveApply() },
                SectionTitle("رنگ آخر هفته", "جمعه (یا آخر هفته‌ی هر تقویم)"),
                Chips(listOf((if (curW == 0) "✓ " else "") + "مثل تعطیلات" to Holi.holiday()) + pal.drop(1).map { c -> (if (c == curW) "✓ " else "") + nm(c) to c }) { i -> s.kv.put("hol.wkColor", if (i == 0) 0 else pal[i]); app.liveApply() },
                sw("زمینه‌ی رنگی خانه‌ی تعطیل", "دایره‌ی کم‌رنگ پشت عدد روز تعطیل (خاموش = فقط رنگ عدد)", "palette", s.kv.bool("hol.tint", true)) { s.kv.put("hol.tint", it); app.liveApply() },
                SectionTitle("رنگ نقطه‌ی مناسبت‌ها", "برای تغییر رنگ هر نوع، روی آن بزنید"),
                Chips(Holi.TYPES.mapIndexed { t, n -> n to Holi.dot(t) }) { t -> val cur = s.kv.int("dot.k$t", 0); val i = DOTS.indexOf(cur).coerceAtLeast(0); s.kv.put("dot.k$t", DOTS[(i + 1) % DOTS.size]); app.liveApply() },
                Button("رنگ‌های پیش‌فرض تقویم", "refresh", filled = false) { for (k in listOf("hol.color", "hol.wkColor", "hol.tint") + (0..6).map { "dot.k$it" }) s.kv.put(k, null); app.liveApply() }), "تعطیلات و نقطه‌ها")
        }
        out += ListCard(listOf<Node>(
            ListItem("استودیوی رنگ و پوسته‌ها", "رنگ تم، پوسته‌های آماده", "palette", chevron = true) { openOr(app, "theme", "استودیوی رنگ") },
            ListItem("گرافیک و پویانمایی فصل‌ها", "گردی، فاصله، کدری، ستاره، شهاب، ابر، شکوفه و برف", "palette", chevron = true) { openOr(app, "graphics", "گرافیک") },
            ), "بیشتر")
        return out
    }

    private fun gText(app: NojumApp): MutableList<Node> {
        val s = app.s; val h = app.host
        val out = ArrayList<Node>()
        // ---- fonts
        val fonts = h.listFonts()
        val fontName = if (s.customFont.isNotEmpty()) s.customFontName.ifEmpty { "قلم دلخواه" } else "وزیرمتن (پیش‌فرض)"
        val fontRows = ArrayList<Node>()
        fontRows += ListItem("قلم فعلی", fontName, "font")
        for ((file, name) in fonts) fontRows += ListItem(name, if (file == s.customFont) "فعال · برای حذف بزنید" else "برای انتخاب بزنید", "font",
            if (file == s.customFont) Theme.accent else 0, chevron = true) {
            if (file == s.customFont) app.showDialog(Dialog("حذف قلم «$name»؟", Label("فایل این قلم از حافظه‌ی برنامه پاک می‌شود.", 13f, Theme.TEXT2), listOf("حذف" to { h.deleteFont(file) }, "انصراف" to {})))
            else h.selectFont(file) }
        out += card("قلم", "فایل TTF یا OTF را از حافظه یا درایو انتخاب کنید", fontRows + listOf(
            Row(listOf(Button("افزودن قلم", "plus") { h.pickFont() }, Button("وزیرمتن", filled = false) { h.resetFont() }), gap = 10f),
            SectionTitle("اندازه‌ی نوشته"),
            Slider(s.fontScale, 0.8f, 1.5f, 0.05f, format = { Fa.d((it * 100).roundToInt()) + "٪" }) { s.fontScale = it; Theme.fontScale = it },
            SectionTitle("ضخامت"),
            TabBar(listOf("نازک", "معمولی", "ضخیم"), s.fontWeightShift + 1) { s.fontWeightShift = it - 1; Theme.weightShift = it - 1 },
            Custom(70f) { g, w, _ -> g.rrect(0f, 0f, w, 70f, 16f, 0x10FFFFFF); g.text("آسمان شب، پر از ستاره‌های درخشان است", w / 2, 24f, 15f, Theme.TEXT, 0, 0)
                g.text(Fa.d("1234567890") + " · نمونه‌ی متن", w / 2, 50f, 13f, Theme.accent, 0, 1) },
            Button("اعمال در کل برنامه", "check", filled = false) { app.restyle(); h.refreshNotification() }))
        out += card("شکل اعداد", "در کل برنامه، اعلان و ویجت", listOf(
            TabBar(listOf("فارسی ۱۲۳", "English \u2060123"), if (s.persianDigits) 0 else 1) { s.persianDigits = it == 0; Theme.load(s); app.restyle(); h.refreshNotification() }))
        out += ListCard(listOf<Node>(
            ListItem("قالب تاریخ و ساعت", "۱۴۰۵/۰۸/۲۵ یا ۲۵ آبان · ۱۲/۲۴ ساعته · جولای یا ژوئیه", "font", chevron = true) { openOr(app, "calfmt", "قالب تاریخ") },
            ListItem("قالب اعلان، نوار وضعیت و ویجت", "تاریخ و ساعت در اعلان و ویجت‌ها با پیش‌نمایش", "font", chevron = true) { openOr(app, "datetpl", "قالب تاریخ") },
            ListItem("نمایش ثانیه", "برنامه، اعلان، ویجت", "clock", chevron = true) { openOr(app, "seconds", "نمایش ثانیه") },
            ListItem("متن عربی و ترجمه", "قلم (امیری قرآن، شهرزاد، وزیرمتن)، اندازه، رنگ و «رنگی کردن اعراب» با پیش‌نمایش", "book", chevron = true) { openOr(app, "arabic-text", "متن عربی و ترجمه") },
            ), "قالب تاریخ و متن")
        return out
    }

    private fun gHome(app: NojumApp): MutableList<Node> {
        val s = app.s; val h = app.host
        val out = ArrayList<Node>()
        out += card("چیدمان صفحه‌ی اصلی", "همه‌ی کارت‌ها در هر چیدمان هستند؛ آنچه بالای صفحه نیست، پایین‌تر می‌آید", listOf(layoutPicker(app)))
        // v13.1.7: which date is the big page title of the «ترکیبی» home
        out += card("تاریخ بزرگ بالای صفحه", "کدام تاریخ عنوان بزرگ صفحه‌ی امروز باشد؛ تاریخ دیگر در کارت زیر آن می‌آید", arrayListOf(
            Seg(listOf("شمسی", "میلادی"), s.kv.int(Home13.KEY_TITLE_CAL, 0).coerceIn(0, 1)) { s.kv.put(Home13.KEY_TITLE_CAL, it); app.liveApply() }))
        // v13.1.6: the hero scene (occasion / daily landscape) — on/off, ordinary days, and how lively it is
        out += card("صحنه‌ی بالای صفحه", "صحنه‌ی متحرک مناسبت‌ها (نوروز، یلدا، اعیاد، سوگواری‌ها…) و منظره‌ی روزهای عادی", listOf(
            SectionTitle("شدت پویانمایی صحنه", "ثابت: یک تصویر بی‌حرکت · آرام: حرکت کندتر و ذره‌های کمتر · کامل: همه‌ی جلوه‌ها"),
            Seg(listOf("ثابت", "آرام", "کامل"), s.kv.int(ir.nojum.calendar.gfx.ui.occasion.OccasionFx.KEY_INTENSITY, 2).coerceIn(0, 2)) { s.kv.put(ir.nojum.calendar.gfx.ui.occasion.OccasionFx.KEY_INTENSITY, it); ir.nojum.calendar.gfx.ui.occasion.OccasionFx.configure(s.kv); Ui.cacheGen++; Ui.frame() },
            Label("جلوه‌های فصلی (برف، باران، برگ)", 13f, Theme.TEXT2, 1, 1),
            Seg(listOf("روشن", "کاهش‌یافته", "خاموش"), s.kv.int("fx.mode", 0)) { s.kv.put("fx.mode", it); SeasonFx.configure(s.kv); Ui.frame() },
            // #64/#66: occasion & daily scenes (home banner)
            ListItem("پویانمایی صفحه‌ی اول", "صحنه‌ی متحرک یلدا، نوروز و مناسبت‌های دیگر بالای صفحه‌ی اول", "star",
                trailing = Switch(s.kv.bool("fx.occasion", true)) { s.kv.put("fx.occasion", it); ir.nojum.calendar.gfx.ui.occasion.OccasionFx.configure(s.kv); app.rebuild() }),
            ListItem("صحنه برای روزهای عادی هم", "منظره‌ی روز با آسمان و ماه واقعی", "sun",
                trailing = Switch(s.kv.bool("fx.occasion.daily", true)) { s.kv.put("fx.occasion.daily", it); ir.nojum.calendar.gfx.ui.occasion.OccasionFx.configure(s.kv); app.rebuild() })))
        // ---- v13.1 home order (the M3 home's sections, reorderable)
        if (Theme.clean) { val order = Home13.order(s); val hidden = Home13.hidden(s); val names = Home13.SECTIONS.toMap()
            out += ListCard(order.mapIndexed { i, id -> ListItem(names[id] ?: id, if (i == 0) "اول صفحه" else "برای بالا بردن بزنید", "list",
                trailing = Switch(id !in hidden) { on -> s.kv.put("home13.hidden", (if (on) hidden - id else hidden + id).joinToString(",")); app.liveApply() }) {
                if (i > 0) { val l = order.toMutableList(); l.removeAt(i); l.add(i - 1, id); s.kv.put("home13.order", l.joinToString(",")); app.liveApply() } } }, "چیدمان صفحه‌ی امروز") }
        // ---- home sections
        val order = TodayCards.order(s); val hidden = TodayCards.hidden(s)
        out += ListCard(order.mapIndexed { i, id -> ListItem(TodayCards.names[id] ?: id, if (i == 0) "اولین کارت" else "برای بالا بردن بزنید", "chevron",
            trailing = Switch(id !in hidden) { on -> s.homeHidden = (if (on) hidden - id else hidden + id).joinToString(","); app.restyle() }) {
            if (i > 0) { val l = order.toMutableList(); l.removeAt(i); l.add(i - 1, id); s.homeOrder = l.joinToString(","); app.restyle() } }
        }, "کارت‌های صفحه‌ی امروز")
        return out
    }

    private fun gWidgets(app: NojumApp): MutableList<Node> {
        val s = app.s; val h = app.host
        val out = ArrayList<Node>()
        // v13.1.6: widget style + background transparency here (also in «ظاهر و ویجت‌ها» and each widget's own settings)
        out += card("ویجت‌ها", "روی همه‌ی ویجت‌ها اعمال می‌شود", seg("سبک ابزارک صفحه‌ی اصلی", listOf("ماه و تاریخ", "فشرده", "شفاف"), s.widgetStyle) { s.widgetStyle = it; h.refreshNotification(); h.action("widgets") } + listOf<Node>(
            SectionTitle("شفافیت پس‌زمینه‌ی ویجت", "۰٪ یعنی بدون پس‌زمینه"),
            Slider(WStyle.alpha(s) * 100f, 0f, 100f, 5f, format = { Fa.d(it.toInt()) + "٪" }) { v -> s.kv.put("widget.alpha", v.toInt()); for (k in s.kv.keys()) if (k.startsWith("wcfg.") && k.endsWith(".alpha")) s.kv.put(k, null); pushWidgets(app) }))
        // v13.1.6: app icon variants (same keys as «ظاهر و ویجت‌ها › آیکون برنامه»)
        out += card("آیکون برنامه", "نسخه‌ی آیکون روی صفحه‌ی گوشی", listOf<Node>(
            pick(listOf("هماهنگ با روشن/تیره‌ی گوشی", "پویا: روز و شب", "همیشه روشن", "عدد روز امروز"), s.kv.int("icon.mode", 0)) { s.kv.put("icon.mode", it); h.action("iconMode"); h.rescheduleAlerts(); app.rebuildFeature() },
            SectionTitle("عدد روی آیکون پویا"),
            pick(listOf("روز شمسی", "روز قمری", "روز میلادی"), s.kv.int("icon.dayCal", 0)) { s.kv.put("icon.dayCal", it); h.action("iconMode"); app.rebuildFeature() },
            pick(listOf("کلاسیک", "اسطرلاب شب، ارقام فارسی", "اسطرلاب روز، ارقام فارسی", "اسطرلاب شب، ارقام لاتین"), s.kv.int("icon.dayStyle", 0)) { s.kv.put("icon.dayStyle", it); h.action("iconMode"); app.rebuildFeature() }))
        out += ListCard(listOf<Node>(
            ListItem("ظاهر، ویجت و آیکون پویا", "عدد روز روی آیکون برنامه", "palette", chevron = true) { openOr(app, "appearance", "ظاهر") },
            ListItem("ساعت‌ها و همیشه‌روشن", "۲۴ مدل ساعت و AOD غنی", "clock", chevron = true) { openOr(app, "clocks6", "ساعت‌ها") },
            ListItem("همیشه‌روشن (AOD)", "ساعت و تاریخ روی صفحه‌ی قفل", "eye", chevron = true) { openOr(app, "aod", "همیشه‌روشن") },
            ), "بیشتر")
        return out
    }

    private fun gCal(app: NojumApp): MutableList<Node> {
        val s = app.s; val h = app.host
        val out = ArrayList<Node>()
        // ---- calendar
        out += card("تقویم", null, seg("تقویم اصلی", listOf("شمسی", "قمری", "میلادی"), s.calPrimary) { s.calPrimary = it; app.restyle(); h.refreshNotification() } + listOf(
            sw("نمایش تاریخ شمسی", null, "calendar", s.showJalali) { s.showJalali = it; app.restyle() },
            sw("نمایش تاریخ قمری", null, "moon", s.showHijri) { s.showHijri = it; app.restyle() },
            sw("نمایش تاریخ میلادی", null, "globe", s.showGregorian) { s.showGregorian = it; app.restyle() }) +
            seg("شروع هفته", listOf("شنبه", "یک‌شنبه", "دوشنبه"), s.weekStart) { s.weekStart = it; app.restyle() } +
            // v12.0.3: weekend of each calendar's own culture (month grid red days, weekday header, «آخر هفته» ribbon)
            (0..2).flatMap { c -> val ch = Tri.WK_CHOICES[c]; val cur = s.kv.int("cal.wk.$c", Tri.WK_DEF[c])
                seg("آخر هفته در تقویم ${Tri.calName[c]}", ch.map { it.first }, ch.indexOfFirst { it.second == cur }.coerceAtLeast(0)) { i -> s.kv.put("cal.wk.$c", ch[i].second); Tri.loadWeekend(s); app.restyle() } } +
            seg("روش تقویم قمری", listOf("رسمی ایران", "ام‌القری", "جدولی", "نجومی"), s.hijriMethod) { s.hijriMethod = it; app.restyle(); h.rescheduleAlerts() } +
            // review 4-H3: the official Iranian table ends at 1448/10; later months are predicted (crescent visibility). A ± correction
            // lets the user match an announced start (applies to «رسمی ایران» and «نجومی»).
            (if (s.hijriMethod == 0 || s.hijriMethod == 3) seg("تصحیح تاریخ قمری", listOf("۲- روز", "۱- روز", "بدون تصحیح", "۱+ روز", "۲+ روز"), s.kv.int("cal.hijriAdj", 0).coerceIn(-2, 2) + 2) {
                s.kv.put("cal.hijriAdj", it - 2); ir.nojum.calendar.gfx.data.Real.setHijriAdjust(it - 2, s.kv.str("cal.hijriStarts", "")); Ui.cacheGen++; app.restyle(); h.rescheduleAlerts() } else emptyList()) + listOf(
            // v13.1.7 Hijri month names and marks
            sw("نام کامل ماه‌های قمری", "محرّم الحرام، صفر المظفّر، رمضان المبارک…؛ جایی که جا نباشد نام کوتاه می‌آید", "moon", s.kv.bool(Fa.KEY_HFULL, true)) { s.kv.put(Fa.KEY_HFULL, it); Ui.cacheGen++; app.restyle(); h.refreshNotification() },
            sw("نشان ماه‌های حرام", "محرّم، رجب، ذی‌القعده و ذی‌الحجه (توبه، ۳۶)", "moon", s.kv.bool(Fa.KEY_HARAM, true)) { s.kv.put(Fa.KEY_HARAM, it); Ui.cacheGen++; app.restyle() },
            sw("نشان اشهر ثلاثه", "رجب، شعبان و رمضان (فضائل الأشهر الثلاثة، شیخ صدوق)", "moon", s.kv.bool(HijriMarks.KEY_SEASON, true)) { s.kv.put(HijriMarks.KEY_SEASON, it); Ui.cacheGen++; app.restyle() },
            sw("تعداد روزهای ماه قمری", "۲۹ یا ۳۰ روزه، در سرِ جدول ماه قمری", "calendar", s.kv.bool("hijri.len", true)) { s.kv.put("hijri.len", it); Ui.cacheGen++; app.restyle() },
            sw("ایام‌البیض", "روزهای ۱۳، ۱۴ و ۱۵ ماه قمری در جزئیات روز (سنن ترمذی ۷۶۱)", "moon", s.kv.bool("hijri.bayz", false)) { s.kv.put("hijri.bayz", it); app.restyle() },
            sw("لیالی قدر", "شب‌های ۱۹، ۲۱ و ۲۳ رمضان در جزئیات روز", "moon", s.kv.bool("hijri.qadr", true)) { s.kv.put("hijri.qadr", it); app.restyle() },
            sw("روزهای جهانی", "مناسبت‌های بین‌المللی", "globe", s.showIntlDays) { s.showIntlDays = it; app.restyle() },
            sw("رویدادهای نجومی", "اعتدال‌ها، انقلاب‌ها، فازهای ماه", "star", s.showAstroEvents) { s.showAstroEvents = it; app.restyle() },
            ListItem("روش اوقات شرعی", prayerMethods.getOrElse(s.prayerMethod) { prayerMethods[0] }, "clock", chevron = true) { prayerPicker(app) }))
        out += ListCard(listOf<Node>(
            ListItem("تقویم‌های مناسبت", "۲۳ دسته، تقویم شخصی، تقویم گوشی", "star", chevron = true) { openOr(app, "occasions6", "مناسبت‌ها") },
            ListItem("مناسبت‌های تکمیلی در تقویم", "نمایش در جدول ماه و جزئیات روز · هر دسته جدا روشن/خاموش", "calendar", chevron = true) { openOr(app, "occextra-filter", "مناسبت‌های تکمیلی") },
            ), "مناسبت‌ها")
        return out
    }

    private fun gPrayer(app: NojumApp): MutableList<Node> {
        val s = app.s; val h = app.host
        val out = ArrayList<Node>()
        out += ListCard(listOf<Node>(
            ListItem("روش محاسبه‌ی اوقات شرعی", prayerMethods.getOrElse(s.prayerMethod) { prayerMethods[0] }, "clock", chevron = true) { prayerPicker(app) },
            sw("یادآور اذان", "اعلان در اوقات شرعی", "clock", s.prayerAlerts) { s.prayerAlerts = it; h.requestNotificationPermission(); h.rescheduleAlerts() },
            ), "اوقات شرعی")
        out += ListCard(listOf<Node>(
            ListItem("اوقات شرعی", "روش، عصر جعفری/حنفی، شفق عشاء، مختصات دستی", "clock", chevron = true) { openOr(app, "prayerset", "اوقات شرعی") },
            ListItem("اذان‌گو", "صدای اذان (مؤذن)، پیش‌اذان، زمان و بلندی صدا", "alarm", chevron = true) { openOr(app, "adhan", "اذان‌گو") },
            ListItem("عیب‌یابی هشدارها", "مجوزها و آزمایش اذان", "battery", chevron = true) { openOr(app, "diagnostics", "عیب‌یابی") },
            ), "اذان")
        return out
    }

    private fun gNotif(app: NojumApp): MutableList<Node> {
        val s = app.s; val h = app.host
        val out = ArrayList<Node>()
        // ---- notifications
        out += ListCard(listOf(
            sw("اعلان دائمی تاریخ", "تاریخ امروز با عدد روز در نوار وضعیت", "bell", s.ongoingNotification) { s.ongoingNotification = it; h.requestNotificationPermission(); h.refreshNotification() },
            sw("اعلان ثابت (غیرقابل حذف)", "سرویس پیش‌زمینه‌ی سبک؛ اگر کنار زده شود بی‌درنگ برمی‌گردد · بدون کار در پس‌زمینه", "battery", s.kv.bool("nt.fgs", false)) { s.kv.put("nt.fgs", it); h.refreshNotification() },
            sw("ساعت سیاره‌ای در اعلان", "سیاره‌ی ساعت جاری و متن مکارم امروز", "clock", s.notifShowHour) { s.notifShowHour = it; h.rescheduleAlerts() },
            sw("اعلان با قلم برنامه", "متن اعلان با قلم انتخابی شما", "font", s.notifCustomFont) { s.notifCustomFont = it; h.refreshNotification() },
            sw("آغاز ساعت زهره و مشتری", "هشدار", "star", s.hourAlertSaad) { s.hourAlertSaad = it; h.requestNotificationPermission(); h.rescheduleAlerts() },
            sw("آغاز ساعت زحل و مریخ", "هشدار", "moon", s.hourAlertNahs) { s.hourAlertNahs = it; h.requestNotificationPermission(); h.rescheduleAlerts() },
            sw("آغاز ساعات ممتزج", "خورشید، عطارد، ماه", "sun", s.hourAlertMixed) { s.hourAlertMixed = it; h.requestNotificationPermission(); h.rescheduleAlerts() },
            sw("یادآور اذان", "اعلان در اوقات شرعی", "clock", s.prayerAlerts) { s.prayerAlerts = it; h.requestNotificationPermission(); h.rescheduleAlerts() },
            ListItem("هشدارهای دقیق", if (h.exactAlarmAllowed()) "مجاز است" else "نیاز به اجازه — بزنید", "check", if (h.exactAlarmAllowed()) Theme.GREEN else Theme.RED, chevron = true) { h.requestExactAlarm() }), "اعلان‌ها")
        out += ListCard(listOf<Node>(
            ListItem("اعلان‌ها", "هر نوع اعلان جدا: نمایش، قلم، اندازه، چینش، زمان، صدا · نوار وضعیت", "bell", chevron = true) { openOr(app, "notifs", "اعلان‌ها") },
            ListItem("نوار وضعیت", "عدد روز شمسی، قمری، میلادی و روز هفته", "bell", chevron = true) { openOr(app, "statusbar", "نوار وضعیت") },
            ListItem("باتری و صفحه‌ی قفل", "اجرای مطمئن اذان و اعلان", "sensor", chevron = true) { openOr(app, "battery", "باتری") },
            ), "بیشتر")
        return out
    }

    private fun gMotion(app: NojumApp): MutableList<Node> {
        val s = app.s; val h = app.host
        val out = ArrayList<Node>()
        // v13.1.2 «پویانمایی»: master switch + level (خاموش / ملایم / کامل) + one switch per area (see Motion)
        run { val st = if (Ui.systemReduceMotion) "«حذف انیمیشن» گوشی روشن است: همه‌ی پویانمایی‌ها خاموش" else if (Ui.saver) "صرفه‌جویی باتری فعال است: پویانمایی‌ها متوقف" else "حرکت‌ها حداکثر ۳۰ فریم، فقط وقتی دیده می‌شوند، و ۲۰ ثانیه پس از آخرین لمس می‌ایستند"
            val lv = Motion.level
            out += ListCard(listOf<Node>(sw("پویانمایی", st, "wave", s.kv.bool("motion.master", true)) { s.kv.put("motion.master", it); Theme.load(s); app.restyle() },
                Seg(listOf("خاموش", "ملایم", "کامل"), when (lv) { Motion.OFF -> 0; Motion.SOFT -> 1; else -> 2 }) { s.kv.put("ui.motion", when (it) { 0 -> Motion.OFF; 1 -> Motion.SOFT; else -> Motion.FULL }); Theme.load(s); app.liveApply() }) +
                Motion.AREAS.map { (id, n, sub) -> sw(n, sub, "eye", s.kv.bool(Motion.areaKey(id), true)) { s.kv.put(Motion.areaKey(id), it); Theme.load(s); app.liveApply() } as Node }, "پویانمایی") }
        // v13.1 battery: static scenes / no animations — automatic (follows the phone's battery saver), always, or never
        out += ListCard(listOf<Node>(SectionTitle("حالت صرفه‌جویی باتری", "صحنه‌ها ثابت، بدون پویانمایی"),
            Seg(listOf("خودکار (کم‌مصرف)", "همیشه", "هرگز"), s.kv.int("ui.saver", 0)) { s.kv.put("ui.saver", it); Theme.load(s); app.liveApply() }))
        // ---- performance / lite + digits (v3)
        out += card("حالت سبک", "برای سرعت بیشتر و مصرف باتری کمتر (شکل اعداد: «قلم، اندازه و اعداد»)", listOf(
            sw("کاهش حرکت", if (Ui.systemReduceMotion) "روشن (حذف انیمیشن در تنظیمات گوشی)" else "بدون انیمیشن ورود، فنر و حرکت پس‌زمینه", "eye", s.kv.bool("ui.reduceMotion", false) || Ui.systemReduceMotion) { s.kv.put("ui.reduceMotion", it); Theme.load(s); app.restyle() },
            sw("حالت سبک (Lite)", if (Ui.lite) "فعال: بدون درخشش، سایه و پویانمایی پس‌زمینه" else "غیرفعال: گرافیک کامل", "sensor", Ui.lite) { s.kv.put("ui.lite", it); Theme.load(s); app.restyle(); h.applyFont() }))
        // v12.0.11 (item 40b): scroll animation style (same key as Settings › ظاهر)
        out += card("انیمیشن پیمایش", "«بدون» برای گوشی ضعیف و باتری", listOf<Node>(Chips(listOf("استاندارد", "کشسان", "فنری", "محوشدن", "پارالاکس", "بدون").mapIndexed { i, t ->
            (if (i == Ui.scrollFx) "✓ $t" else t) to (if (i == Ui.scrollFx) Theme.accent else Theme.TEXT3) }) { i -> s.kv.put("ui.scrollFx", i); Ui.scrollFx = i; app.restyle() }))
        // ---- background
        out += card("پس‌زمینه‌ی کیهانی", null, listOf(
            sw("ستاره‌ها و شهاب‌های متحرک", null, "star", s.particles) { s.particles = it; app.applyPrefs(); Ui.frame() },
            SectionTitle("تراکم ستاره‌ها"), Slider(s.starDensity, 0f, 2f, 0.1f, format = { Fa.d((it * 100).roundToInt()) + "٪" }) { s.starDensity = it; Theme.starDensity = it; Ui.frame() },
            SectionTitle("شدت پویانمایی"), Slider(s.animIntensity, 0f, 1f, 0.05f) { s.animIntensity = it; app.applyPrefs(); Ui.frame() }))
        return out
    }

    private fun gPlace(app: NojumApp): MutableList<Node> {
        val s = app.s; val h = app.host
        val out = ArrayList<Node>()
        // ---- display & place
        out += ListCard(listOf(
            sw("نرخ تازه‌سازی ۱۲۰ هرتز", "روان‌تر، ولی مصرف باتری بیشتر", "eye", s.highRefresh) { s.highRefresh = it; h.applyFont() },
            sw("تمام‌صفحه", "پنهان کردن نوار وضعیت و ناوبری؛ با کشیدن از لبه موقتاً دیده می‌شوند", "eye", s.fullscreen) { s.fullscreen = it; h.applyFont() },
            sw("ارقام فارسی", "۱۲۳ به‌جای 123", "abjad", s.persianDigits) { s.persianDigits = it; Theme.load(s); app.restyle(); h.refreshNotification() },
            sw("لرزش لمسی", null, "sensor", s.haptics) { s.haptics = it },
            ListItem("مکان", s.placeName + " · " + Fa.d(String.format("%.2f", s.lat)) + "، " + Fa.d(String.format("%.2f", s.lon)), "pin", chevron = true) { openOr(app, "places", "انتخاب مکان") }), "نمایش و مکان")
        out += ListCard(listOf<Node>(
            ListItem("صفحه‌کلید جست‌وجو", if (s.kv.bool("input.system", true)) "کیبورد گوشی (پیش‌فرض)" else "کیبورد داخلی برنامه", "font",
                trailing = Switch(s.kv.bool("input.system", true)) { s.kv.put("input.system", it); app.rebuild() }),
            ), "ورود متن")
        return out
    }

    private fun gAdv(app: NojumApp): MutableList<Node> {
        val s = app.s; val h = app.host
        val out = ArrayList<Node>()
        // #105: on-device jank/freeze recorder (main-thread blocks > 100 ms with stack samples, per-screen frame stats); share as text
        out += ListCard(listOf(ListItem("گزارش کندی", "۲۰ رویداد آخرِ کندی و یخ‌زدگی · ارسال به‌صورت متن (بدون اینترنت)", "clock", chevron = true) { h.action("perfReport") }))
        // v13.1: source / attribution lines — one global switch + per area (display only; the data stays)
        out += ListCard(listOf(sw("نمایش منبع‌ها", "خط منبع و «تفسیر سنتی» زیر متن‌ها", "book", s.kv.bool("src.show", true)) { s.kv.put("src.show", it); app.liveApply(); h.refreshNotification() }) +
            Sources.AREAS.map { (k, n) -> sw(n, null, "info", s.kv.bool("src.$k", Sources.def(k))) { s.kv.put("src.$k", it); app.liveApply(); h.refreshNotification() } }, "منبع‌ها")
        // ---- moon in scorpio
        out += card("قمر در عقرب", "زمان‌ها از موتور نجومی برنامه (ELP/MPP02) تا دقیقه", seg("مبنای محاسبه", listOf("برج عقرب (منطقة‌البروج)", "صورت فلکی عقرب"), s.scorpioMode) { s.scorpioMode = it; app.restyle(); h.rescheduleAlerts() } + listOf(
            sw("هشدار شروع", "پیش از ورود ماه به عقرب", "bell", s.qamarAlerts) { s.qamarAlerts = it; h.requestNotificationPermission(); h.rescheduleAlerts() },
            SectionTitle("زمان هشدار پیش از شروع"),
            Slider(s.scorpioLeadMin.toFloat(), 0f, 720f, 15f, format = { v -> val m = v.roundToInt(); if (m == 0) "هم‌زمان" else if (m % 60 == 0) "${Fa.d(m / 60)} ساعت" else "${Fa.d(m / 60)}:${Fa.two(m % 60)}" }) { s.scorpioLeadMin = it.roundToInt(); h.rescheduleAlerts() },
            sw("هشدار پایان", "هنگام خروج ماه از عقرب", "moon", s.scorpioEndAlert) { s.scorpioEndAlert = it; h.rescheduleAlerts() }))
        out += card("نمای سه‌بعدی", null, seg("کیفیت نمای سه‌بعدی", listOf("کم", "متوسط", "زیاد", "فوق‌العاده"), s.quality3d) { s.quality3d = it } +
            listOf(ListItem("نمای روشن", "نیمه‌ی تاریک سیاره‌ها کمی روشن دیده شود (عطارد و زهره کنار خورشید سیاه نشوند)؛ خاموش = نور واقعی", "sun",
                trailing = Switch(s.kv.bool("sky3d.bright", true)) { s.kv.put("sky3d.bright", it); Sky3dPref.sync(s.kv) })))   // v13.1.7
        out += ListCard(listOf<Node>(
            ListItem("تنظیمات نجوم علمی", "احکام سنتی، شب قرمز، کنتراست، شکست نور", "planet", chevron = true) { openOr(app, "v121-settings", "تنظیمات") },
            ListItem("پشتیبان، بازیابی، بازنشانی و چیدمان", "فایل JSON · ترتیب کارت‌های صفحه‌ی اول", "convert", chevron = true) { openOr(app, "backup", "پشتیبان") },
            ListItem("منابع داده و مجوزها", "داده‌های آفلاین و مجوزها", "info", chevron = true) { openOr(app, "credits", "منابع") },
            ), "نجوم، داده و پشتیبان")
        out += ListCard(listOf(ListItem("تقویم نجومی", "نسخه‌ی ۱٫۰ · کاملاً آفلاین به‌جز آب‌وهوا و نرخ ارز", "star"),
            ListItem("بافت‌های سیارات", "Solar System Scope · CC BY 4.0", "planet"), ListItem("قلم وزیرمتن", "صابر راستی‌کردار · OFL", "font"),
            ListItem("تفسیرها", "تفسیر سنتی — نه ادعای علمی", "book")), "درباره")
        return out
    }

    val prayerMethods = listOf("ژئوفیزیک تهران (رسمی)", "لوا، قم", "رابطة العالم الاسلامی", "ISNA آمریکای شمالی", "مصر", "ام‌القری، مکه", "کراچی")
    private fun prayerPicker(app: NojumApp) {
        var sel = app.s.prayerMethod.coerceIn(0, prayerMethods.size - 1)
        app.showDialog(Dialog("روش اوقات شرعی", WheelPicker(prayerMethods, sel) { sel = it }, listOf("تأیید" to { app.s.prayerMethod = sel; app.restyle(); app.host.rescheduleAlerts() }, "انصراف" to {})))
    }

    private fun presetStrip(app: NojumApp) = Custom(98f, null) { g, w, _ ->
        val n = Theme.presets.size; val cw = (w - (n - 1) * 8f) / n
        for ((i, p) in Theme.presets.withIndex()) {
            val x = w - (i + 1) * cw - i * 8f; val sel = i == Theme.presetIdx
            g.save(); g.clipRRect(x, 0f, cw, 74f, 14f); g.rect(x, 0f, cw, 74f, 0xFF000000.toInt())
            g.radial(x + cw * .3f, 20f, cw, intArrayOf(C.a(p.nebula[0], .9f), C.a(p.nebula[0], 0f))); g.radial(x + cw * .8f, 60f, cw * .8f, intArrayOf(C.a(p.nebula[1], .8f), C.a(p.nebula[1], 0f)))
            g.circle(x + cw / 2, 37f, 9f, p.accent); g.circle(x + cw / 2 + 12f, 30f, 4f, p.accent2); g.restore()
            if (sel) { g.shadowRRect(x, 0f, cw, 74f, 14f, 12f, C.a(p.accent, .6f)); g.strokeRRect(x, 0f, cw, 74f, 14f, 2f, p.accent) }
            else g.strokeRRect(x + .5f, .5f, cw - 1, 73f, 14f, 1f, Theme.HAIRLINE)
        }
        // v13.1.7: one readable caption (the chosen preset) instead of ten names squeezed under ~28 dp tiles (they shrank to ~7 dp and touched)
        Theme.presets.getOrNull(Theme.presetIdx)?.let { p -> g.textFit("پوسته: ${p.name}", w - 4f, 88f, w - 8f, 12.5f, Theme.TEXT, 1, 1, .85f) }
    }.also { n -> n.onTapAt = { x, _ -> val cw = n.w / Theme.presets.size; val i = ((n.w - x) / cw).toInt().coerceIn(0, Theme.presets.size - 1)
        app.s.themePreset = i; app.s.accent = 0; app.restyle() } }
}
