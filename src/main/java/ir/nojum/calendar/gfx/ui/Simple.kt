package ir.nojum.calendar.gfx.ui

import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.cal.Jalali
import ir.nojum.calendar.gfx.data.Occasion
import ir.nojum.calendar.gfx.data.Providers
import ir.nojum.calendar.gfx.data.TodayInfo

/**
 * «حالت ساده» (v13.1.1): the whole app, widgets and notification for an older user with low literacy and weak eyes.
 * Big type that follows the phone's font size (body ≥ 20 sp, date ≥ 40 sp), contrast ≥ 7:1 (checked in test/v12/SimpleContrast),
 * every icon with a word, touch targets ≥ 56 dp, big ‹ › buttons instead of swipes, no animation, plain Persian, Persian digits.
 * Three destinations: امروز · ماه · تنظیمات. Nothing else.
 */
object Simple {
    @JvmStatic @Volatile var on = false
    /** TextToSpeech has a Persian voice on this phone (set by the Android host); the read-aloud button is hidden otherwise. */
    @JvmStatic @Volatile var ttsOk = false
    /** The phone's own font scale (Settings › Display › Font size); big text grows with it, never shrinks below 1. */
    @JvmStatic @Volatile var sysFont = 1f
    fun sp(v: Float) = v * sysFont.coerceIn(1f, 2f)

    // ---- colours (minimal pass): the app's one palette — flat page colour, cards outlined by a hairline, the accent deepened to
    //      ≥ 7:1 for highlights; every text pair still ≥ 7:1 (simple mode keeps its AAA contrast)
    private val acc get() = Theme.accent
    val BG get() = Theme.BG
    val BG2 get() = Theme.BG
    val CARD get() = Theme.BG
    val CARD2 get() = Theme.BG
    val TX get() = if (Theme.isLight) 0xFF111111.toInt() else 0xFFFFFFFF.toInt()
    val TX2 get() = if (Theme.isLight) 0xFF2E2E2E.toInt() else 0xFFE4E4E4.toInt()
    val RED get() = if (Theme.isLight) 0xFF9E0B0B.toInt() else 0xFFFF9C94.toInt()
    /** Highlight (next prayer, today, primary buttons) in the accent, and the text drawn on it (≥ 7:1). */
    val HI get() = if (Theme.isLight) C.ensureContrast(C.mix(acc, 0xFF000000.toInt(), .30f), 0xFFFFFFFF.toInt(), 7.2) else C.ensureContrast(C.mix(acc, 0xFFFFFFFF.toInt(), .45f), 0xFF000000.toInt(), 7.2)
    val HI2 get() = HI
    val ON_HI get() = if (Theme.isLight) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
    val BADGE get() = RED
    val ON_BADGE get() = if (Theme.isLight) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
    val LINE get() = if (Theme.isLight) 0xFF6B6B6B.toInt() else 0xFF9A9A9A.toInt()
    /** Card outline: the app's hairline, one step stronger for low vision. */
    val RIM get() = if (Theme.isLight) 0xFFCFCFCF.toInt() else 0xFF3A3A3A.toInt()

    /** Occasion chip palette: (background, text/icon) per kind; light and dark, every pair ≥ 7:1. */
    class Tone(bg0: Int, val fg: Int, val icon: String) { @Suppress("unused") private val unusedBg = bg0; val bg: Int get() = CARD }
    fun tone(o: Occasion?, holiday: Boolean): Tone { val L = Theme.isLight
        return when {
            holiday || o?.holiday == true -> if (L) Tone(0xFFFDE7E7.toInt(), 0xFF8A0A0A.toInt(), "celebration") else Tone(0xFF3A1214.toInt(), 0xFFFFB4AE.toInt(), "celebration")
            o?.kind == 1 -> if (L) Tone(0xFFE3F4E8.toInt(), 0xFF0B4F25.toInt(), "mosque") else Tone(0xFF0F2F1C.toInt(), 0xFFA8E6BC.toInt(), "mosque")
            o?.kind == 2 -> if (L) Tone(0xFFEFE7FB.toInt(), 0xFF3E1A78.toInt(), "public") else Tone(0xFF24173F.toInt(), 0xFFD6C2FF.toInt(), "public")
            o?.kind == 4 -> if (L) Tone(0xFFFFF1DC.toInt(), 0xFF5C3200.toInt(), "star") else Tone(0xFF33230C.toInt(), 0xFFFFD49A.toInt(), "star")
            else -> if (L) Tone(0xFFE4ECFB.toInt(), 0xFF0B2F6B.toInt(), "event") else Tone(0xFF10203F.toInt(), 0xFFB5CCFF.toInt(), "event")
        } }

    /** Sun phase of the day (0 day, 1 twilight ±45 min of sunrise/sunset, 2 night) — only picks the weather icon's day/night form. */
    fun skyPhase(t: TodayInfo?, nowMin: Int): Int { if (t == null || t.sunrise < 0 || t.sunset < 0) return 0
        return when { nowMin in (t.sunrise - 45)..(t.sunrise + 45) || nowMin in (t.sunset - 45)..(t.sunset + 45) -> 1; nowMin in t.sunrise..t.sunset -> 0; else -> 2 } }
    /** (top, bottom, text, text2) of the date card: flat card colour and the AAA inks (the old sky gradient was removed). */
    fun sky(@Suppress("UNUSED_PARAMETER") phase: Int): IntArray = intArrayOf(CARD, CARD, TX, TX2)

    /** Page background (App.kt draws it behind every simple page): the flat page colour. */
    fun paintBg(e: G2, w: Float, h: Float) { e.rect(0f, 0f, w, h, BG or 0xFF000000.toInt()) }

    private const val FD = "۰۱۲۳۴۵۶۷۸۹"
    /** Persian digits always (simple mode). */
    fun fa(n: Int): String = n.toString().map { if (it in '0'..'9') FD[it - '0'] else it }.joinToString("")
    fun fa(s: String): String = s.map { if (it in '0'..'9') FD[it - '0'] else it }.joinToString("")
    fun time(min: Int): String { val m = ((min % 1440) + 1440) % 1440; return fa("${m / 60}:${(m % 60).toString().padStart(2, '0')}") }

    // ------------------------------------------------------------------------------------------------ nodes
    /** Text in the simple palette (bypasses the theme's light/dark colour adaptation, so the AAA pairs stay exact). */
    class SText(val text: String, val size: Float, val color: () -> Int, val weight: Int = 0, val align: Int = 1, val lh: Float = 1.45f) : Node() {
        private var lines: List<String> = emptyList()
        override fun measure(width: Float): Float { w = width; val g = Measure.g; lines = if (g != null) g.wrap(text, width, size, weight) else listOf(text)
            h = lines.size * Theme.ts(size) * lh; return h }
        override fun draw(g: G2) { val s = Theme.ts(size); var cy = s * lh / 2; val ax = when (align) { 1 -> w; 0 -> w / 2; else -> 0f }
            g.exact { e -> for (l in lines) { e.text(l, ax, cy, size, color(), align, weight); cy += s * lh } } }
    }
    /** Flat card: page colour with a clear hairline rim (16 dp corners). */
    open class SCard(items: MutableList<Node>, val fill: () -> Int = { CARD }) : Column(items, gap = 12f, pad = 18f) {
        override fun draw(g: G2) { g.exact { e -> e.rrect(0f, 0f, w, h, DS.R_SHEET, fill()); e.strokeRRect(.75f, .75f, w - 1.5f, h - 1.5f, DS.R_SHEET, 1.5f, RIM) }; super.draw(g) }
    }
    /** Accent card (month title): solid highlight colour, text in [ON_HI]. */
    class AccentCard(items: MutableList<Node>) : Column(items, gap = 4f, pad = 18f) {
        override fun draw(g: G2) { g.exact { e -> e.rrect(0f, 0f, w, h, DS.R_SHEET, HI) }; super.draw(g) }
    }
    fun seasonOf(m: Int) = when (m) { in 1..3 -> "بهار"; in 4..6 -> "تابستان"; in 7..9 -> "پاییز"; else -> "زمستان" }
    /** Small icon in a tinted circle (section headings, prayer rows). */
    fun iconDot(e: G2, name: String, cx: Float, cy: Float, r: Float, @Suppress("UNUSED_PARAMETER") bg: Int, fg: Int) { Icons.draw(e, name, cx, cy, r * 1.2f, fg, 2.2f) }   // minimal: the line icon alone
    /** Heading row: icon dot + bold title. */
    fun heading(title: String, icon: String, tint: Int = acc): Node { val hh = maxOf(48f, Theme.ts(sp(26f)) * 1.6f)
        return Custom(hh) { g, w, h -> g.exact { e -> val r = 20f
            iconDot(e, icon, w - r, h / 2, r, C.a(tint, if (Theme.isLight) .16f else .30f), if (Theme.isLight) C.ensureContrast(tint, CARD, 4.5) else C.ensureContrast(tint, CARD, 4.5))
            e.text(title, w - 2 * r - 12f, h / 2, sp(26f), TX, 1, 2) } } }
    /** Big button: icon + word, ≥ 64 dp tall (≥ 56 dp touch target), accent gradient when filled. */
    fun button(label: String, icon: String, filled: Boolean = false, onTap: () -> Unit): Node {
        val hgt = maxOf(64f, Theme.ts(sp(22f)) * 2.2f)
        return Custom(hgt, { Ui.haptic(); onTap() }) { g, w, h -> g.exact { e ->
            val fg = if (filled) ON_HI else TX
            if (filled) e.rrect(0f, 0f, w, h, DS.R_SHEET, HI)
            else { e.rrect(0f, 0f, w, h, DS.R_SHEET, CARD); e.strokeRRect(1.25f, 1.25f, w - 2.5f, h - 2.5f, DS.R_SHEET, 2.5f, HI) }
            val sz = sp(22f); val tw = e.textWidth(label, sz, 2); val iz = 30f; val total = tw + iz + 12f
            val right = (w + total) / 2
            Icons.draw(e, icon, right - iz / 2, h / 2, iz, if (filled) fg else HI, 2.4f)
            e.text(label, right - iz - 12f, h / 2, sz, fg, 1, 2) } }
    }
    /** Occasion chip: tinted rounded row, icon disc at the start, title wrapped at ≥ 20 sp. */
    class Chip(val title: String, val tn: Tone, val size: Float) : Node() {
        private var lines: List<String> = emptyList(); private val ir = 22f
        override fun measure(width: Float): Float { w = width; val g = Measure.g
            lines = if (g != null) g.wrap(title, width - 2 * ir - 40f, size, 2) else listOf(title)
            h = maxOf(2 * ir + 20f, lines.size * Theme.ts(size) * 1.4f + 20f); return h }
        override fun draw(g: G2) { g.exact { e ->
            e.strokeRRect(.75f, .75f, w - 1.5f, h - 1.5f, DS.R_CARD, 1.5f, RIM)
            iconDot(e, tn.icon, w - 10f - ir, h / 2, ir, C.a(tn.fg, .16f), tn.fg)
            val s = Theme.ts(size) * 1.4f; var cy = (h - lines.size * s) / 2 + s / 2
            for (l in lines) { e.text(l, w - 2 * ir - 24f, cy, size, tn.fg, 1, 2); cy += s } } }
    }
    private fun badge(text: String): Node { val hgt = maxOf(48f, Theme.ts(sp(22f)) * 1.8f)
        return Custom(hgt) { g, w, h -> g.exact { e -> val sz = sp(22f); val tw = e.textWidth(text, sz, 2) + 76f
            e.rrect(w - tw, 0f, tw, h, DS.R_CARD, BADGE)
            Icons.draw(e, "celebration", w - 28f, h / 2, 26f, ON_BADGE, 2.2f); e.text(text, w - 50f, h / 2, sz, ON_BADGE, 1, 2) } } }

    /** Vector Moon phase disc (widgets/notification draw it without a bitmap): lit side right while waxing. */
    fun phaseDisc(e: G2, cx: Float, cy: Float, r: Float, illum: Double, waxing: Boolean, dark: Int, lit: Int) {
        e.circle(cx, cy, r, dark)
        val k = (1 - 2 * illum.coerceIn(0.0, 1.0)).toFloat()   // terminator ellipse x-radius factor (1 new … −1 full)
        val p = Path2(); val n = 24; val sgn = if (waxing) 1f else -1f
        for (i in 0..n) { val a = (-90f + 180f * i / n) * (Math.PI.toFloat() / 180f); val x = cx + sgn * r * kotlin.math.cos(a); val y = cy + r * kotlin.math.sin(a); if (i == 0) p.moveTo(x, y) else p.lineTo(x, y) }
        for (i in n downTo 0) { val a = (-90f + 180f * i / n) * (Math.PI.toFloat() / 180f); val x = cx + sgn * k * r * kotlin.math.cos(a); val y = cy + r * kotlin.math.sin(a); p.lineTo(x, y) }
        p.close(); e.fillPath(p, lit); e.strokeCircle(cx, cy, r, 1.2f, C.a(lit, .5f))
    }
    /** "۶° قسمتی ابری" from the stored reading (empty when there is none). */
    fun wxText(s: Settings): String { val wx = s.kv.str("n8.wx", ""); return wx.substringAfter(':', wx).trim() }

    // ------------------------------------------------------------------------------------------------ data
    fun zone(s: Settings) = DayCache.zone(s)
    fun todayJdn(app: NojumApp) = DayCache.todayJdn(app.s, app.nowMs())
    fun info(s: Settings, jdn: Int): TodayInfo? = try { Providers.today.today(DayCache.noonMs(s, jdn), s.lat.toDouble(), s.lon.toDouble(), zone(s).id) } catch (_: Throwable) { null }
    fun occasions(jdn: Int): List<Occasion> = Tri.events(jdn).filter { it.kind != 3 }
    fun holiday(jdn: Int): Boolean = try { val j = Jalali.fromJdn(jdn); Providers.today.month(j.year, j.month).holidays[j.day] || CalMath.weekdaySat0(jdn) == 6 } catch (_: Throwable) { CalMath.weekdaySat0(jdn) == 6 }
    fun plain(t: String) = try { ir.nojum.calendar.gfx.data.Terms.plain(t) } catch (_: Throwable) { t }
    fun jalaliText(jdn: Int): String { val j = Jalali.fromJdn(jdn); return "${fa(j.day)} ${Fa.months[j.month - 1]} ${fa(j.year)}" }
    fun weekday(jdn: Int) = Fa.weekdays[CalMath.weekdaySat0(jdn)]
    /** The three prayer rows of simple mode: صبح، ظهر، مغرب (minutes of the local day; −1 when there is none). */
    fun prayers(t: TodayInfo): List<Pair<String, Int>> = listOf("اذان صبح" to (t.prayer.getOrNull(0)?.minutesOfDay ?: -1), "اذان ظهر" to (t.prayer.getOrNull(2)?.minutesOfDay ?: -1), "اذان مغرب" to (t.prayer.getOrNull(4)?.minutesOfDay ?: -1))
    /** «۲ ساعت و ۱۵ دقیقه دیگر» / «۴۰ دقیقه دیگر» / «همین حالا». */
    fun left(min: Int): String = when { min <= 0 -> "همین حالا"; min < 60 -> "${fa(min)} دقیقه دیگر"; min % 60 == 0 -> "${fa(min / 60)} ساعت دیگر"; else -> "${fa(min / 60)} ساعت و ${fa(min % 60)} دقیقه دیگر" }
    fun nowMin(app: NojumApp): Int { val z = zone(app.s); val t = java.time.Instant.ofEpochMilli(app.nowMs()).atZone(z); return t.hour * 60 + t.minute }
    /** Index (0..2) of the next of the three prayers today, or −1 when all have passed. */
    fun nextIdx(rows: List<Pair<String, Int>>, nowMin: Int) = rows.indexOfFirst { it.second > nowMin }

    // ------------------------------------------------------------------------------------------------ home
    /** The date card: a flat outlined card with the dates, the Moon's real phase and the weather. */
    class SkyCard(items: MutableList<Node>, @Suppress("UNUSED_PARAMETER") phase: () -> Int, @Suppress("UNUSED_PARAMETER") code: () -> Int) : Column(items, gap = 10f, pad = 20f) {
        override fun draw(g: G2) { g.exact { e -> e.rrect(0f, 0f, w, h, DS.R_SHEET, CARD); e.strokeRRect(.75f, .75f, w - 1.5f, h - 1.5f, DS.R_SHEET, 1.5f, RIM) }; super.draw(g) }
    }
    /** Moon + weather row inside the sky card: two tinted pills that wrap to two lines when the text is large. */
    private fun skyPills(app: NojumApp, t: TodayInfo?, jdn: Int, phase: Int, solid: Boolean = false, weather: Boolean = true): Node {
        val c0 = sky(phase); val c = if (solid) intArrayOf(c0[0], c0[1], TX, TX2) else c0
        val wx = if (weather && app.s.hasPlace) wxText(app.s) else ""; val code = app.s.kv.int("n8.wxcode", -1)
        // v13.1.2 (moon pill overflow): the phase name without its parenthetical gloss, plus the lit percentage — 1–2 lines at font 1.3
        val moonTxt = if (t != null) "ماه: ${plain(t.moonPhaseName).substringBefore(" (").trim()} · ${Fa.d(Math.round(t.moonIllum * 100).toInt().coerceIn(0, 100))}٪ روشن" else ""
        val items = listOfNotNull(if (moonTxt.isNotEmpty()) moonTxt to true else null, if (wx.isNotEmpty()) wx to false else null)
        val sz = sp(20f); val ph = maxOf(64f, Theme.ts(sz) * 2.3f); val lh = Theme.ts(sz) * 1.35f
        return object : Node() {
            val lines = ArrayList<List<String>>(); val hs = ArrayList<Float>()
            override fun measure(width: Float): Float { w = width; val g = Measure.g; lines.clear(); hs.clear()
                for ((tx, _) in items) { val l = if (g != null) g.wrap(tx, width - ph - 24f, sz, 1) else listOf(tx); lines += l; hs += maxOf(ph, l.size * lh + 22f) }
                h = hs.sum() + 10f * maxOf(0, hs.size - 1); return h }
            override fun draw(g: G2) { g.exact { e ->
                @Suppress("UNUSED_VARIABLE") val unusedSolid = solid
                var y = 0f
                for ((i, it) in items.withIndex()) { val (_, moon) = it; val hh = hs[i]
                    e.strokeRRect(.75f, y + .75f, w - 1.5f, hh - 1.5f, DS.R_CARD, 1.5f, RIM)
                    val r = ph * .34f; val icx = w - ph / 2
                    if (moon && t != null) SkyArt.moon(e, icx, y + hh / 2, r, DayCache.noonMs(app.s, jdn), t.moonIllum, t.moonWaxing, slot = "s")
                    else if (!moon) WxIcon.draw(e, icx, y + hh / 2, r * .85f, code, !Theme.isLight, phase == 2)
                    val ls = lines[i]; var cy = y + (hh - ls.size * lh) / 2 + lh / 2
                    for (l in ls) { e.text(l, icx - ph / 2 - 4f, cy, sz, c[2], 1, 1); cy += lh }
                    y += hh + 10f } } }
        }
    }
    private fun dateCard(app: NojumApp, jdn: Int, t: TodayInfo?, big: Float, live: Boolean): Node {
        val phase = if (live) skyPhase(t, nowMin(app)) else 0; val c = sky(phase)
        val l = arrayListOf<Node>(SText(weekday(jdn), sp(big - 4f), { c[2] }, 2, 1, 1.3f), SText(jalaliText(jdn), sp(big), { c[2] }, 2, 1, 1.3f))
        if (t != null) { l += SText("${fa(t.hijri.d)} ${Fa.hMonths[t.hijri.m - 1]} ${fa(t.hijri.y)}", sp(24f), { c[3] }, 1, 1, 1.4f)
            l += SText("${fa(t.gregorian.d)} ${Fa.gMonths[t.gregorian.m - 1]} ${fa(t.gregorian.y)}", sp(22f), { c[3] }, 1, 1, 1.4f) }
        l += skyPills(app, t, jdn, phase, weather = live)
        return SkyCard(l, { phase }, { if (live) app.s.kv.int("n8.wxcode", -1) else -1 })
    }
    /** Moon phase and the weather in their own card (they used to sit under the removed illustrated scene). */
    private fun moonWeather(app: NojumApp, t: TodayInfo?, jdn: Int): Node = SCard(arrayListOf(skyPills(app, t, jdn, skyPhase(t, nowMin(app)), solid = true)))
    /** Date card (flat, outlined). */
    class SoftCard(items: MutableList<Node>) : Column(items, gap = 6f, pad = 20f) {
        override fun draw(g: G2) { g.exact { e -> e.rrect(0f, 0f, w, h, DS.R_SHEET, CARD); e.strokeRRect(.75f, .75f, w - 1.5f, h - 1.5f, DS.R_SHEET, 1.5f, RIM) }; super.draw(g) }
    }
    private fun softDate(jdn: Int, t: TodayInfo?): Node {
        val l = arrayListOf<Node>(SText(weekday(jdn), sp(40f), { TX }, 2, 1, 1.3f), SText(jalaliText(jdn), sp(44f), { TX }, 2, 1, 1.3f))
        if (t != null) { l += SText("${fa(t.hijri.d)} ${Fa.hMonths[t.hijri.m - 1]} ${fa(t.hijri.y)}", sp(24f), { TX2 }, 1, 1, 1.4f)
            l += SText("${fa(t.gregorian.d)} ${Fa.gMonths[t.gregorian.m - 1]} ${fa(t.gregorian.y)}", sp(22f), { TX2 }, 1, 1, 1.4f) }
        return SoftCard(l)
    }
    /** Gentle staggered fade/slide-in of a page's cards (Column.enterAt; skipped with reduce-motion). */
    fun enter(items: MutableList<Node>): MutableList<Node> = arrayListOf(Column(items, gap = 16f).also { if (!Ui.reduceMotion) it.enterAt = Ui.now })
    fun home(app: NojumApp): MutableList<Node> {
        val jdn = todayJdn(app); val t = app.today
        val out = ArrayList<Node>()
        out += Spacer(4f)
        out += softDate(jdn, t)          // v13.1.2: the date comes first (what an older reader opens the app for), the scene after it
        out += moonWeather(app, t, jdn)
        out += dayOccasion(jdn)
        out += prayerCard(app, jdn, t, live = true)
        if (ttsOk) out += button("بلند بخوان", "play", filled = true) { app.host.action("speak", speech(app, jdn, t)) }
        out += Spacer(8f)
        return enter(out)
    }
    private fun dayOccasion(jdn: Int): Node {
        val ev = occasions(jdn); val hol = holiday(jdn)
        val l = arrayListOf<Node>(heading("مناسبت‌ها", "event", if (hol) RED else acc))
        if (hol) l += badge("تعطیل")
        if (ev.isEmpty()) l += SText(if (hol) "امروز تعطیل است." else "امروز مناسبت خاصی ندارد.", sp(22f), { TX2 }, 0)
        else for (o in ev.take(3)) l += Chip(plain(o.title), tone(o, false), sp(22f))
        return SCard(l)
    }
    private val PICON = listOf("wb_twilight", "sunny", "nights_stay")
    private fun prayerCard(app: NojumApp, jdn: Int, t: TodayInfo?, live: Boolean): Node {
        val l = arrayListOf<Node>(heading("اوقات اذان", "mosque"))
        // v13.1.5: no default city — without one there is no adhan time to show (one tap opens the city picker)
        if (!app.s.hasPlace) { l += SText(NoCity.TITLE, sp(24f), { TX }, 2); l += button("انتخاب شهر", "pin", filled = true) { openOr(app, "places", "انتخاب مکان") }; return SCard(l) }
        if (t == null) { l += SText("در حال محاسبه…", sp(22f), { TX2 }); return SCard(l) }
        val rows = prayers(t)
        val rh = maxOf(96f, Theme.ts(sp(26f)) * 3.1f)
        for ((i, r) in rows.withIndex()) l += Custom(rh) { g, w, h -> g.exact { e ->
            val nm = if (live) nowMin(app) else -1; val nx = if (live) nextIdx(rows, nm) else -1; val hi = i == nx
            if (hi) e.rrect(0f, 0f, w, h, DS.R_CARD, HI)   // minimal: the next prayer is the one solid accent block; the others are plain rows
            val fg = if (hi) ON_HI else TX
            val ir = minOf(32f, h * .38f); val icx = w - 14f - ir
            if (hi) iconDot(e, PICON[i], icx, h / 2, ir, C.a(ON_HI, .22f), ON_HI)
            else Icons.draw(e, PICON[i], icx, h / 2, ir * 1.2f, TX2, 2.2f)
            val lab = r.first.removePrefix("اذان "); val tx = icx - ir - 14f
            // the time (left) and the name (right) share the row: the time shrinks to ≤ 55 % of the room, the name takes the rest
            // (no overlap at 320 dp × font 1.3 — the lite redesign left this pending)
            val ts = if (r.second < 0) "—" else time(r.second); val tsz = e.fitSize(ts, (tx - 18f) * .55f, sp(30f), 2, .7f)
            val labW = tx - 18f - e.textWidth(ts, tsz, 2) - 12f; val ly = if (hi) h * .30f else h / 2
            e.textFit(lab, tx, ly, labW, sp(26f), fg, 1, 2, .7f); e.text(ts, 18f, ly, tsz, fg, -1, 2)
            if (hi) e.textFit(left(r.second - nm), tx, h * .74f, tx - 18f, sp(20f), fg, 1, 1, .8f) } }
        if (live) { val nm = nowMin(app); if (nextIdx(rows, nm) < 0) l += SText("اذان صبحِ فردا در صفحه‌ی ماه، روز فردا", sp(20f), { TX2 }) }
        return SCard(l)
    }
    fun speech(app: NojumApp, jdn: Int, t: TodayInfo?): String {
        val sb = StringBuilder("امروز ${weekday(jdn)}، ${jalaliText(jdn)}.")
        val ev = occasions(jdn); if (holiday(jdn)) sb.append(" امروز تعطیل است.")
        for (o in ev.take(3)) sb.append(" ").append(plain(o.title)).append(".")
        if (t != null && app.s.hasPlace) { val rows = prayers(t); val nm = nowMin(app); val nx = nextIdx(rows, nm)
            if (nx >= 0 && jdn == todayJdn(app)) sb.append(" ${rows[nx].first} ساعت ${time(rows[nx].second)}، ${left(rows[nx].second - nm)}.")
            else for (r in rows) if (r.second >= 0) sb.append(" ${r.first} ساعت ${time(r.second)}.") }
        return sb.toString()
    }

    // ------------------------------------------------------------------------------------------------ month
    @JvmStatic var my = 0; @JvmStatic var mm = 0
    fun month(app: NojumApp): MutableList<Node> {
        val today = todayJdn(app); val tj = Jalali.fromJdn(today)
        if (my == 0) { my = tj.year; mm = tj.month }
        val mi = try { Providers.today.month(my, mm) } catch (_: Throwable) { null }
        val out = ArrayList<Node>()
        out += Spacer(8f)
        out += AccentCard(arrayListOf(SText("${Fa.months[mm - 1]} ${fa(my)}", sp(34f), { ON_HI }, 2, 0, 1.3f), SText(seasonOf(mm), sp(20f), { ON_HI }, 1, 0, 1.3f)))
        out += Row(listOf(button("ماه قبل", "back") { step(app, -1) }, button("ماه بعد", "chevron") { step(app, 1) }), gap = 12f)
        if (mi == null) { out += SText("در حال محاسبه…", sp(22f), { TX2 }); return out }
        val names = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")
        val cellH = maxOf(64f, Theme.ts(sp(26f)) * 2.1f); val rows = (mi.firstWeekday + mi.days + 6) / 7
        val headH = Theme.ts(sp(20f)) * 1.8f
        out += SCard(arrayListOf(Custom(headH + rows * cellH) { g, w, h -> g.exact { e ->
            val cw = w / 7
            e.rrect(0f, 0f, w, headH - 6f, (headH - 6f) / 2, C.a(acc, if (Theme.isLight) .10f else .18f))
            for (k in 0 until 7) e.text(names[k], w - (k + .5f) * cw, (headH - 6f) / 2, sp(20f), if (k == 6) RED else TX, 0, 2)
            // two-digit days fit their cell at any phone font size (1.3× overlapped neighbours at 360 dp)
            val dsz = minOf(sp(26f), sp(26f) * cw * .80f / maxOf(1f, e.textWidth("۲۸", sp(26f), 2)))
            for (d in 1..mi.days) { val cell = mi.firstWeekday + d - 1; val r = cell / 7; val c = cell % 7
                val x = w - (c + 1) * cw; val y = headH + r * cellH; val jd = mi.jdn1 + d - 1
                val isT = jd == today; val red = mi.holidays[d] || c == 6
                if (isT) e.rrect(x + 3f, y + 3f, cw - 6f, cellH - 6f, DS.R_CARD, HI)
                e.text(fa(d), x + cw / 2, y + cellH * .46f, dsz, if (isT) ON_HI else if (red) tone(null, true).fg else TX, 0, 2)
                val evs = mi.events[d]?.filter { it.kind != 3 }.orEmpty()
                if (evs.isNotEmpty()) { val k = minOf(3, evs.size); for (q in 0 until k) e.circle(x + cw / 2 + (q - (k - 1) / 2f) * 11f, y + cellH * .82f, 4.2f, if (isT) ON_HI else tone(evs[q], false).fg) } }
        } }.also { n -> n.onTapAt = { tx, ty ->
            val cw = n.w / 7; val c = ((n.w - tx) / cw).toInt(); val r = ((ty - headH) / cellH).toInt()
            val d = r * 7 + c - mi.firstWeekday + 1
            if (ty > headH && d in 1..mi.days) openDay(app, mi.jdn1 + d - 1) } }))
        out += SText("روی هر روز بزنید تا جزئیات آن روز را درشت ببینید. روزهای قرمز تعطیل‌اند؛ نقطه‌های رنگی یعنی مناسبت دارد.", sp(20f), { TX2 })
        out += button("برگشت به امروز", "today", filled = true) { my = tj.year; mm = tj.month; app.rebuild() }
        out += Spacer(8f)
        return enter(out)
    }
    private fun step(app: NojumApp, k: Int) { mm += k; if (mm > 12) { mm = 1; my++ }; if (mm < 1) { mm = 12; my-- }; app.rebuild() }

    // ------------------------------------------------------------------------------------------------ one day, big
    @JvmStatic var dayJdn = 0
    fun openDay(app: NojumApp, jdn: Int) { dayJdn = jdn; app.openPage("simple-day", "روز", "") { a -> dayPage(a) } }
    fun dayPage(app: NojumApp): MutableList<Node> {
        val jdn = dayJdn; val t = info(app.s, jdn); val out = ArrayList<Node>()
        out += dateCard(app, jdn, t, 40f, live = jdn == todayJdn(app))
        out += dayOccasion(jdn)
        out += prayerCard(app, jdn, t, live = jdn == todayJdn(app))
        out += Row(listOf(button("روز قبل", "back") { dayJdn--; app.rebuildFeature() }, button("روز بعد", "chevron") { dayJdn++; app.rebuildFeature() }), gap = 12f)
        if (ttsOk) out += button("بلند بخوان", "play", filled = true) { app.host.action("speak", speech(app, jdn, t)) }
        out += button("بستن", "close") { app.back() }
        return enter(out)
    }

    // ------------------------------------------------------------------------------------------------ settings
    fun settings(app: NojumApp): MutableList<Node> {
        val s = app.s; val out = ArrayList<Node>()
        out += Spacer(8f)
        out += SCard(arrayListOf(heading("حالت ساده روشن است", "visibility"), SText("نوشته‌ها درشت و صفحه‌ها ساده‌اند. برای دیدن همه‌ی امکانات برنامه، دکمه‌ی زیر را بزنید.", sp(20f), { TX2 })))
        out += button("خروج از حالت ساده", "close", filled = true) { setOn(app, false) }
        out += SCard(arrayListOf(heading("رنگ صفحه", "palette")))
        out += Row(listOf(button("روشن", "sun", filled = s.kv.int("ui.mode", 0) == 1) { s.kv.put("ui.mode", 1); app.restyle(); app.host.refreshNotification() },
            button("تیره", "moon", filled = s.kv.int("ui.mode", 0) == 2) { s.kv.put("ui.mode", 2); app.restyle(); app.host.refreshNotification() }), gap = 12f)
        out += button("انتخاب شهر", "pin") { openOr(app, "places", "انتخاب مکان") }
        out += SCard(arrayListOf(heading("شهر فعلی", "location_on"), SText(s.placeName.ifEmpty { NoCity.TITLE }, sp(24f), { TX }, 2)))
        out += Spacer(8f)
        return enter(out)
    }
    fun setOn(app: NojumApp, v: Boolean) {
        app.s.kv.put("ui.simple", v); on = v
        app.restyle(); app.host.refreshNotification(); app.host.action("widgets", ""); if (v) app.host.action("ttsInit", "")
        app.select(0)
    }

    // ------------------------------------------------------------------------------------------------ widgets & notification
    /** Simple widget, [small] = 2×2 (weekday, day number, month, holiday, next adhan) else 4×2. Minimal: a flat card in the page
     *  colour with a hairline rim, the Moon's phase disc, the holiday in red and the next adhan in an outlined pill with its icon. */
    fun paintWidget(g: G2, w: Float, h: Float, s: Settings, t: TodayInfo, now: Long, small: Boolean) = g.exact { e ->
        val z = zone(s); val off = z.rules.getOffset(java.time.Instant.ofEpochMilli(now)).totalSeconds / 60; val jdn = CalMath.jdnOfMillis(now, off)
        val j = Jalali.fromJdn(jdn); val hol = holiday(jdn)
        val zt = java.time.Instant.ofEpochMilli(now).atZone(z); val nm = zt.hour * 60 + zt.minute
        val ph = skyPhase(t, nm); val c = sky(ph); val tx = c[2]; val tx2 = c[3]
        val red = RED
        e.rrect(0f, 0f, w, h, DS.R_SHEET, c[0]); e.strokeRRect(1f, 1f, w - 2f, h - 2f, DS.R_SHEET, 1.5f, RIM)
        val rows = prayers(t); val nx = nextIdx(rows, nm)
        val nextLine = if (!s.hasPlace) NoCity.TITLE else if (nx >= 0) "${rows[nx].first.removePrefix("اذان ")} ${time(rows[nx].second)}" else "صبح فردا"
        fun adhanPill(cy: Float, x0: Float, x1: Float, size: Float) { val hh = size * 1.9f
            e.strokeRRect(x0 + .75f, cy - hh / 2 + .75f, x1 - x0 - 1.5f, hh - 1.5f, DS.R_CARD, 1.5f, RIM)
            Icons.draw(e, "mosque", x1 - hh / 2, cy, size * 1.2f, tx, 2f)
            e.textFit(nextLine, x1 - hh - 2f, cy, x1 - x0 - hh - 12f, size, tx, 1, 2) }
        if (small) {
            phaseDisc(e, 24f, 24f, 11f, t.moonIllum, t.moonWaxing, C.a(tx, .18f), if (Theme.isLight) 0xFF8A7A3A.toInt() else 0xFFF3EBC8.toInt())
            e.textFit(weekday(jdn), w - 14f, h * .15f, w - 56f, 19f, if (hol) red else tx, 1, 2)
            e.text(fa(j.day), w / 2, h * .42f, minOf(h * .34f, 64f), if (hol) red else tx, 0, 2)
            e.textFit(Fa.months[j.month - 1] + (if (hol) " · تعطیل" else ""), w / 2, h * .64f, w - 16f, 18f, if (hol) red else tx2, 0, 2)
            adhanPill(h * .85f, 8f, w - 8f, 15f)
        } else {
            phaseDisc(e, 34f, 34f, 18f, t.moonIllum, t.moonWaxing, C.a(0xFF000000.toInt(), .35f), 0xFFF3EBC8.toInt())
            e.textFit(weekday(jdn), w - 18f, h * .17f, w - 80f, 22f, if (hol) red else tx, 1, 2)
            e.textFit(jalaliText(jdn), w - 18f, h * .40f, w - 36f, minOf(h * .2f, 34f), if (hol) red else tx, 1, 2)
            val occ = occasions(jdn).firstOrNull()?.let { plain(it.title) } ?: ""
            val line = listOfNotNull(if (hol) "تعطیل" else null, occ.ifEmpty { null }).joinToString(" · ").ifEmpty { "مناسبتی ندارد" }
            e.textFit(line, w - 18f, h * .62f, w - 36f, 18f, if (hol) red else tx2, 1, 1)
            adhanPill(h * .84f, 12f, w - 12f, 18f)
        }
    }
    const val NOTIF_H = 76f
    /** Notification: a coloured day disc (red on holidays) with the day number, the weekday + date in one big line, then the next
     *  adhan with its mosque icon and the Moon phase disc; text colours follow the shade (dark/light) at ≥ 7:1. */
    fun paintNotif(g: G2, w: Float, h: Float, s: Settings, t: TodayInfo, now: Long, dark: Boolean = !Theme.isLight) = g.exact { e ->
        val z = zone(s); val off = z.rules.getOffset(java.time.Instant.ofEpochMilli(now)).totalSeconds / 60; val jdn = CalMath.jdnOfMillis(now, off)
        val hol = holiday(jdn); val zt = java.time.Instant.ofEpochMilli(now).atZone(z); val nm = zt.hour * 60 + zt.minute
        val rows = prayers(t); val nx = nextIdx(rows, nm); val j = Jalali.fromJdn(jdn)
        val fg = if (!dark) 0xFF111111.toInt() else -1; val red = if (!dark) 0xFF9E0B0B.toInt() else 0xFFFF9C94.toInt()
        val hiFill = if (hol) (if (!dark) 0xFF9E0B0B.toInt() else 0xFFFF9C94.toInt()) else (if (!dark) C.ensureContrast(C.mix(acc, 0xFF000000.toInt(), .30f), -1, 7.2) else C.ensureContrast(C.mix(acc, -1, .45f), 0xFF000000.toInt(), 7.2))
        val onHi = if (!dark) -1 else 0xFF000000.toInt()
        val r = minOf(h * .42f, 30f); val cx = w - r - 2f
        e.circle(cx, h / 2, r, hiFill); e.textFit(fa(j.day), cx, h / 2, r * 1.6f, 22f, onHi, 0, 2)
        val tw = w - 2 * r - 14f
        e.textFit("${weekday(jdn)} ${jalaliText(jdn)}", tw, h * .30f, tw - 30f, 22f, if (hol) red else fg, 1, 2)
        val ad = listOfNotNull(if (hol) "تعطیل" else null, if (!s.hasPlace) NoCity.TITLE else if (nx >= 0) "اذان ${rows[nx].first.removePrefix("اذان ")} ${time(rows[nx].second)}" else "اذان صبح فردا").joinToString(" · ")
        Icons.draw(e, "mosque", tw - 10f, h * .74f, 20f, if (hol) red else fg, 2f)
        e.textFit(ad, tw - 26f, h * .74f, tw - 60f, 18f, if (hol) red else fg, 1, 1)
        phaseDisc(e, 14f, h * .30f, 10f, t.moonIllum, t.moonWaxing, if (!dark) 0xFF3A3F55.toInt() else 0xFF2A2E3E.toInt(), 0xFFF3EBC8.toInt())
    }
}
