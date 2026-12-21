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

    // ---- colours: AAA (≥ 7:1) pairs, light and dark
    val BG get() = if (Theme.isLight) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
    val CARD get() = if (Theme.isLight) 0xFFF1F1F1.toInt() else 0xFF161616.toInt()
    val TX get() = if (Theme.isLight) 0xFF111111.toInt() else 0xFFFFFFFF.toInt()
    val TX2 get() = if (Theme.isLight) 0xFF2E2E2E.toInt() else 0xFFE4E4E4.toInt()
    val RED get() = if (Theme.isLight) 0xFF9E0B0B.toInt() else 0xFFFF9C94.toInt()
    /** Highlight fill (next prayer, today, primary buttons) and the text drawn on it. */
    val HI get() = if (Theme.isLight) 0xFF0B3D91.toInt() else 0xFFFFD54F.toInt()
    val ON_HI get() = if (Theme.isLight) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
    val BADGE get() = if (Theme.isLight) 0xFF9E0B0B.toInt() else 0xFFFF9C94.toInt()
    val ON_BADGE get() = if (Theme.isLight) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
    val LINE get() = if (Theme.isLight) 0xFF6B6B6B.toInt() else 0xFF9A9A9A.toInt()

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
    /** A rounded card in the simple palette. */
    class SCard(items: MutableList<Node>, val fill: () -> Int = { CARD }) : Column(items, gap = 12f, pad = 18f) {
        override fun draw(g: G2) { g.exact { e -> e.rrect(0f, 0f, w, h, 22f, fill()); e.strokeRRect(0f, 0f, w, h, 22f, 1.5f, LINE) }; super.draw(g) }
    }
    /** Big button: icon + word, ≥ 64 dp tall (≥ 56 dp touch target), filled or outlined. */
    fun button(label: String, icon: String, filled: Boolean = false, onTap: () -> Unit): Node {
        val hgt = maxOf(64f, Theme.ts(sp(22f)) * 2.2f)
        return Custom(hgt, { Ui.haptic(); onTap() }) { g, w, h -> g.exact { e ->
            val bg = if (filled) HI else CARD; val fg = if (filled) ON_HI else TX
            e.rrect(0f, 0f, w, h, h / 2, bg); if (!filled) e.strokeRRect(1f, 1f, w - 2f, h - 2f, h / 2, 2.5f, TX)
            val sz = sp(22f); val tw = e.textWidth(label, sz, 2); val iz = 30f; val total = tw + iz + 12f
            val right = (w + total) / 2
            Icons.draw(e, icon, right - iz / 2, h / 2, iz, fg, 2.6f, filled)
            e.text(label, right - iz - 12f, h / 2, sz, fg, 1, 2) } }
    }
    private fun badge(text: String): Node { val hgt = maxOf(48f, Theme.ts(sp(22f)) * 1.8f)
        return Custom(hgt) { g, w, h -> g.exact { e -> val sz = sp(22f); val tw = e.textWidth(text, sz, 2) + 40f
            e.rrect(w - tw, 0f, tw, h, h / 2, BADGE); e.text(text, w - 20f, h / 2, sz, ON_BADGE, 1, 2) } } }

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
    fun home(app: NojumApp): MutableList<Node> {
        val s = app.s; val jdn = todayJdn(app); val t = app.today
        val out = ArrayList<Node>()
        out += Spacer(8f)
        out += SCard(arrayListOf(SText(weekday(jdn), sp(40f), { TX }, 2, 1, 1.3f), SText(jalaliText(jdn), sp(44f), { TX }, 2, 1, 1.3f),
            SText("${fa(t.hijri.d)} ${Fa.hMonths[t.hijri.m - 1]} ${fa(t.hijri.y)}", sp(24f), { TX2 }, 1, 1, 1.4f),
            SText("${fa(t.gregorian.d)} ${Fa.gMonths[t.gregorian.m - 1]} ${fa(t.gregorian.y)}", sp(22f), { TX2 }, 1, 1, 1.4f)))
        out += dayOccasion(jdn)
        out += prayerCard(app, jdn, t, live = true)
        if (ttsOk) out += button("بلند بخوان", "play", filled = true) { app.host.action("speak", speech(app, jdn, t)) }
        out += Spacer(8f)
        return out
    }
    private fun dayOccasion(jdn: Int): Node {
        val ev = occasions(jdn); val hol = holiday(jdn)
        val l = arrayListOf<Node>()
        if (hol) l += badge("تعطیل")
        if (ev.isEmpty()) l += SText(if (hol) "امروز تعطیل است." else "امروز مناسبت خاصی ندارد.", sp(22f), { TX2 }, 0)
        else for (o in ev.take(3)) l += SText(plain(o.title), sp(24f), { if (o.holiday) RED else TX }, 2)
        return SCard(l)
    }
    private fun prayerCard(app: NojumApp, jdn: Int, t: TodayInfo?, live: Boolean): Node {
        val l = arrayListOf<Node>(SText("اوقات اذان", sp(26f), { TX }, 2))
        if (t == null) { l += SText("در حال محاسبه…", sp(22f), { TX2 }); return SCard(l) }
        val rows = prayers(t)
        val rh = maxOf(76f, Theme.ts(sp(26f)) * 2.6f)
        for ((i, r) in rows.withIndex()) l += Custom(rh) { g, w, h -> g.exact { e ->
            val nm = if (live) nowMin(app) else -1; val nx = if (live) nextIdx(rows, nm) else -1; val hi = i == nx
            if (hi) e.rrect(0f, 0f, w, h, 18f, HI)
            val fg = if (hi) ON_HI else TX
            val lab = r.first.removePrefix("اذان ")
            if (hi) { e.text(lab, w - 16f, h * .34f, sp(26f), fg, 1, 2); e.text(left(r.second - nm), w - 16f, h * .74f, sp(20f), fg, 1, 1) }
            else e.text(lab, w - 16f, h / 2, sp(26f), fg, 1, 2)
            e.text(if (r.second < 0) "—" else time(r.second), 16f, h / 2, sp(30f), fg, -1, 2)
            if (!hi && i < rows.size - 1) e.line(16f, h - 1f, w - 16f, h - 1f, 1.2f, LINE) } }
        if (live) { val nm = nowMin(app); if (nextIdx(rows, nm) < 0) l += SText("اذان صبحِ فردا در صفحه‌ی ماه، روز فردا", sp(20f), { TX2 }) }
        return SCard(l)
    }
    fun speech(app: NojumApp, jdn: Int, t: TodayInfo?): String {
        val sb = StringBuilder("امروز ${weekday(jdn)}، ${jalaliText(jdn)}.")
        val ev = occasions(jdn); if (holiday(jdn)) sb.append(" امروز تعطیل است.")
        for (o in ev.take(3)) sb.append(" ").append(plain(o.title)).append(".")
        if (t != null) { val rows = prayers(t); val nm = nowMin(app); val nx = nextIdx(rows, nm)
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
        out += SCard(arrayListOf(SText("${Fa.months[mm - 1]} ${fa(my)}", sp(34f), { TX }, 2, 0, 1.3f)))
        out += Row(listOf(button("ماه قبل", "back") { step(app, -1) }, button("ماه بعد", "chevron") { step(app, 1) }), gap = 12f)
        if (mi == null) { out += SText("در حال محاسبه…", sp(22f), { TX2 }); return out }
        val names = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")
        val cellH = maxOf(64f, Theme.ts(sp(26f)) * 2.1f); val rows = (mi.firstWeekday + mi.days + 6) / 7
        val headH = Theme.ts(sp(20f)) * 1.8f
        out += SCard(arrayListOf(Custom(headH + rows * cellH) { g, w, h -> g.exact { e ->
            val cw = w / 7
            for (k in 0 until 7) e.text(names[k], w - (k + .5f) * cw, headH / 2, sp(20f), if (k == 6) RED else TX2, 0, 2)
            // two-digit days fit their cell at any phone font size (1.3× overlapped neighbours at 360 dp)
            val dsz = minOf(sp(26f), sp(26f) * cw * .80f / maxOf(1f, e.textWidth("۲۸", sp(26f), 2)))
            for (d in 1..mi.days) { val cell = mi.firstWeekday + d - 1; val r = cell / 7; val c = cell % 7
                val x = w - (c + 1) * cw; val y = headH + r * cellH; val jd = mi.jdn1 + d - 1
                val isT = jd == today; val red = mi.holidays[d] || c == 6
                if (isT) e.rrect(x + 3f, y + 3f, cw - 6f, cellH - 6f, 14f, HI)
                e.text(fa(d), x + cw / 2, y + cellH * .46f, dsz, if (isT) ON_HI else if (red) RED else TX, 0, 2)
                if (!mi.events[d].isNullOrEmpty() && mi.events[d]!!.any { it.kind != 3 }) e.circle(x + cw / 2, y + cellH * .82f, 4f, if (isT) ON_HI else if (red) RED else TX2) }
        } }.also { n -> n.onTapAt = { tx, ty ->
            val cw = n.w / 7; val c = ((n.w - tx) / cw).toInt(); val r = ((ty - headH) / cellH).toInt()
            val d = r * 7 + c - mi.firstWeekday + 1
            if (ty > headH && d in 1..mi.days) openDay(app, mi.jdn1 + d - 1) } }))
        out += SText("روی هر روز بزنید تا جزئیات آن روز را درشت ببینید. روزهای قرمز تعطیل‌اند.", sp(20f), { TX2 })
        out += button("برگشت به امروز", "today", filled = true) { my = tj.year; mm = tj.month; app.rebuild() }
        out += Spacer(8f)
        return out
    }
    private fun step(app: NojumApp, k: Int) { mm += k; if (mm > 12) { mm = 1; my++ }; if (mm < 1) { mm = 12; my-- }; app.rebuild() }

    // ------------------------------------------------------------------------------------------------ one day, big
    @JvmStatic var dayJdn = 0
    fun openDay(app: NojumApp, jdn: Int) { dayJdn = jdn; app.openPage("simple-day", "روز", "") { a -> dayPage(a) } }
    fun dayPage(app: NojumApp): MutableList<Node> {
        val jdn = dayJdn; val t = info(app.s, jdn); val out = ArrayList<Node>()
        out += SCard(arrayListOf<Node>(SText(weekday(jdn), sp(36f), { TX }, 2, 1, 1.3f), SText(jalaliText(jdn), sp(40f), { TX }, 2, 1, 1.3f)).also { l ->
            if (t != null) { l += SText("${fa(t.hijri.d)} ${Fa.hMonths[t.hijri.m - 1]} ${fa(t.hijri.y)}", sp(22f), { TX2 }, 1); l += SText("${fa(t.gregorian.d)} ${Fa.gMonths[t.gregorian.m - 1]} ${fa(t.gregorian.y)}", sp(22f), { TX2 }, 1) } })
        out += dayOccasion(jdn)
        out += prayerCard(app, jdn, t, live = jdn == todayJdn(app))
        out += Row(listOf(button("روز قبل", "back") { dayJdn--; app.rebuildFeature() }, button("روز بعد", "chevron") { dayJdn++; app.rebuildFeature() }), gap = 12f)
        if (ttsOk) out += button("بلند بخوان", "play", filled = true) { app.host.action("speak", speech(app, jdn, t)) }
        out += button("بستن", "close") { app.back() }
        return out
    }

    // ------------------------------------------------------------------------------------------------ settings
    fun settings(app: NojumApp): MutableList<Node> {
        val s = app.s; val out = ArrayList<Node>()
        out += Spacer(8f)
        out += SCard(arrayListOf(SText("حالت ساده روشن است", sp(28f), { TX }, 2), SText("نوشته‌ها درشت و صفحه‌ها ساده‌اند. برای دیدن همه‌ی امکانات برنامه، دکمه‌ی زیر را بزنید.", sp(20f), { TX2 })))
        out += button("خروج از حالت ساده", "close", filled = true) { setOn(app, false) }
        out += SCard(arrayListOf(SText("رنگ صفحه", sp(24f), { TX }, 2)))
        out += Row(listOf(button("روشن", "sun", filled = s.kv.int("ui.mode", 0) == 1) { s.kv.put("ui.mode", 1); app.restyle(); app.host.refreshNotification() },
            button("تیره", "moon", filled = s.kv.int("ui.mode", 0) == 2) { s.kv.put("ui.mode", 2); app.restyle(); app.host.refreshNotification() }), gap = 12f)
        out += button("انتخاب شهر", "pin") { openOr(app, "places", "انتخاب مکان") }
        out += SText("شهر فعلی: ${s.placeName}", sp(20f), { TX2 })
        out += Spacer(8f)
        return out
    }
    fun setOn(app: NojumApp, v: Boolean) {
        app.s.kv.put("ui.simple", v); on = v
        app.restyle(); app.host.refreshNotification(); app.host.action("widgets", ""); if (v) app.host.action("ttsInit", "")
        app.select(0)
    }

    // ------------------------------------------------------------------------------------------------ widgets & notification
    /** Simple widget, [small] = 2×2 (weekday, day number, month, holiday, next adhan) else 4×2. Static drawing. */
    fun paintWidget(g: G2, w: Float, h: Float, s: Settings, t: TodayInfo, now: Long, small: Boolean) = g.exact { e ->
        val z = zone(s); val off = z.rules.getOffset(java.time.Instant.ofEpochMilli(now)).totalSeconds / 60; val jdn = CalMath.jdnOfMillis(now, off)
        val j = Jalali.fromJdn(jdn); val hol = holiday(jdn)
        e.rrect(0f, 0f, w, h, 24f, BG); e.strokeRRect(1f, 1f, w - 2f, h - 2f, 24f, 2f, LINE)
        val zt = java.time.Instant.ofEpochMilli(now).atZone(z); val nm = zt.hour * 60 + zt.minute
        val rows = prayers(t); val nx = nextIdx(rows, nm)
        val nextLine = if (nx >= 0) "${rows[nx].first} ${time(rows[nx].second)}" else "اذان صبح فردا"
        if (small) {
            e.textFit(weekday(jdn), w / 2, h * .16f, w - 20f, 20f, if (hol) RED else TX, 0, 2)
            e.text(fa(j.day), w / 2, h * .42f, minOf(h * .34f, 64f), if (hol) RED else TX, 0, 2)
            e.textFit(Fa.months[j.month - 1] + (if (hol) " · تعطیل" else ""), w / 2, h * .66f, w - 16f, 18f, if (hol) RED else TX2, 0, 2)
            e.textFit(nextLine, w / 2, h * .86f, w - 16f, 16f, TX, 0, 1)
        } else {
            e.textFit(weekday(jdn), w - 18f, h * .18f, w - 36f, 22f, if (hol) RED else TX, 1, 2)
            e.textFit(jalaliText(jdn), w - 18f, h * .42f, w - 36f, minOf(h * .2f, 34f), if (hol) RED else TX, 1, 2)
            val occ = occasions(jdn).firstOrNull()?.let { plain(it.title) } ?: ""
            e.textFit(listOfNotNull(if (hol) "تعطیل" else null, occ.ifEmpty { null }).joinToString(" · ").ifEmpty { "مناسبتی ندارد" }, w - 18f, h * .64f, w - 36f, 18f, if (hol) RED else TX2, 1, 1)
            e.textFit("اذان بعدی: $nextLine", w - 18f, h * .85f, w - 36f, 19f, TX, 1, 2)
        }
    }
    const val NOTIF_H = 76f
    /** Notification: one big line (weekday + date), then «تعطیل» and the next adhan. */
    fun paintNotif(g: G2, w: Float, h: Float, s: Settings, t: TodayInfo, now: Long, dark: Boolean = !Theme.isLight) = g.exact { e ->
        val z = zone(s); val off = z.rules.getOffset(java.time.Instant.ofEpochMilli(now)).totalSeconds / 60; val jdn = CalMath.jdnOfMillis(now, off)
        val hol = holiday(jdn); val zt = java.time.Instant.ofEpochMilli(now).atZone(z); val nm = zt.hour * 60 + zt.minute
        val rows = prayers(t); val nx = nextIdx(rows, nm)
        val fg = if (!dark) 0xFF111111.toInt() else -1; val red = if (!dark) 0xFF9E0B0B.toInt() else 0xFFFF9C94.toInt()
        e.textFit("${weekday(jdn)} ${jalaliText(jdn)}", w, h * .32f, w, 24f, if (hol) red else fg, 1, 2)
        e.textFit(listOfNotNull(if (hol) "تعطیل" else null, if (nx >= 0) "اذان بعدی: ${rows[nx].first.removePrefix("اذان ")} ${time(rows[nx].second)}" else "اذان بعدی: صبح فردا").joinToString(" · "),
            w, h * .76f, w, 19f, if (hol) red else fg, 1, 1)
    }
}
