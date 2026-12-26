package ir.nojum.calendar.gfx.ui

import ir.nojum.calendar.cal.CalMath
import kotlin.math.*

/**
 * v13 calendar tab (f3) and day page (f4), Material 3 Expressive.
 *  - Month grid: big numerals, the secondary calendar's day under each, event dots, Moon quarter icons, holidays and the weekend
 *    column in the error / primary-container tones, TODAY in a scalloped primary shape, the selection in a cookie outline.
 *  - Week and day views of the previous calendar card are kept (all features stay reachable).
 *  - Day page: dates card, photoreal Moon, Moon facts / weather, the Sun's path, occasions and the full day details.
 */
object Cal13 {
    fun build(app: NojumApp): MutableList<Node> {
        val s = app.s; val today = DayCache.todayJdn(s, app.nowMs())
        if (CleanHome.cal < 0) CleanHome.cal = s.calPrimary.coerceIn(0, 2)
        Tri.loadWeekend(s)
        if (CleanHome.selJdn == 0) CleanHome.selJdn = today
        if (CleanHome.shownY == 0) { val d = Tri.ymd(s, CleanHome.cal, CleanHome.selJdn); CleanHome.shownY = d[0]; CleanHome.shownM = d[1] }
        val out = ArrayList<Node>()
        out += TopTitle("تقویم", "برو به تاریخ", "calendar") { CleanHome.goTo(app) }
        out += Seg(listOf("ماهانه", "هفتگی", "روزانه"), CleanHome.view) { CleanHome.view = it; app.rebuild() }
        out += Seg(Tri.calName, CleanHome.cal) { CleanHome.cal = it; val d = Tri.ymd(s, it, CleanHome.selJdn); CleanHome.shownY = d[0]; CleanHome.shownM = d[1]; app.rebuild() }
        when (CleanHome.view) {
            0 -> { out += monthCard(app, today); out += dayCard(app, today); out += cleanCard(CleanHome.legend(app), 14f) }
            1 -> { out += CleanHome.weekHeader(app); out += CleanHome.weekCards(app, today) }
            else -> { out += CleanHome.dayHeader(app, today); out += cleanCard(CleanHome.dayBody(app, CleanHome.selJdn, compact = false), 14f) }
        }
        return out
    }

    /** Quarter phases of the month: jdn → 0 new, 1 first quarter, 2 full, 3 last quarter. */
    private fun phases(app: NojumApp, start: Int, len: Int): Map<Int, Int> {
        val z = DayCache.zone(app.s); val g = CalMath.jdnToGregorian(start)
        val t0 = java.time.LocalDate.of(g[0], g[1], g[2]).atStartOfDay(z).toInstant().toEpochMilli()
        return try { ir.nojum.calendar.astro.Lunar.phases(t0, t0 + len * 86_400_000L).associate { p ->
            val off = z.rules.getOffset(java.time.Instant.ofEpochMilli(p.epochMs)).totalSeconds / 60
            CalMath.jdnOfMillis(p.epochMs, off) to p.type.ordinal } } catch (_: Throwable) { emptyMap() }
    }

    /** v13.1.7: shared by the calendar tab and the home month card (same pager, spring, chevrons, «امروز» chip, day sheet). */
    fun monthCard(app: NojumApp, today: Int): Node {
        val s = app.s; val c = CleanHome.cal; val y = CleanHome.shownY; val mo = CleanHome.shownM
        val start = Tri.monthStart(s, c, y, mo); val len = Tri.monthLen(s, c, y, mo)
        val ws = s.weekStart.coerceIn(0, 2); val lead = Math.floorMod(CalMath.weekdaySat0(start) - ws, 7); val rows = (lead + len + 6) / 7
        val rowH = 64f; val top = 104f
        lateinit var node: MonthGrid
        node = MonthGrid(app, today, top, rowH) { x, yy ->
            val w = node.w; val tw = Measure.g?.textWidth("امروز", M3.T.LABEL_L, 3)?.plus(52f) ?: 110f
            if (MonthGrid.isMoving) return@MonthGrid   // review 2-H2: no cell taps while the pager moves
            if (c == 1 && yy in 48f..76f) {   // v13.1.7: a tap on a Hijri header chip opens its sourced note
                var cx = w - 6f; val gm = Measure.g
                for ((txt, hot) in HijriMarks.header(s, CleanHome.shownY, CleanHome.shownM)) { val pw = (gm?.textWidth(txt, M3.T.LABEL_M, 3) ?: txt.length * 7f) + 18f
                    if (hot && x in (cx - pw - 3f)..(cx + 3f)) { HijriMarks.note(app, if (txt == "ماه حرام") HijriMarks.HARAM else HijriMarks.SEASON); return@MonthGrid }
                    cx -= pw + 6f } }
            if (yy < 48f) {
                when { x < tw -> { CleanHome.selJdn = today; val d = Tri.ymd(s, c, today); CleanHome.shownY = d[0]; CleanHome.shownM = d[1]; app.rebuild() }
                    x < tw + 48f -> CleanHome.shiftMonth(app, -1)
                    x < tw + 96f -> CleanHome.shiftMonth(app, 1) }
            } else if (yy > top - 6f) {
                val cw = w / 7f; val col = ((w - x) / cw).toInt().coerceIn(0, 6); val row = ((yy - top) / rowH).toInt()   // review 2-M7: the hit boundary is the drawn divider
                val i = row * 7 + col - lead
                // a tap on a day opens its details sheet (selection moves with the morph); the full day page is one tap away there
                if (i in 0 until len) { val j = start + i; CleanHome.selJdn = j; Ui.haptic(); app.rebuild(); daySheet(app, j) }
            }
        }
        // horizontal swipe on the grid changes the month (RTL: swipe right → next)
        return cleanCard(node, 14f)
    }

    /** Selected day's occasions (f3 «مناسبت‌های امروز») with a button into the day page. */
    private fun dayCard(app: NojumApp, today: Int): Node {
        val s = app.s; val j = CleanHome.selJdn; val c = CleanHome.cal
        val ev = (Tri.eventsFor(c, j) + Tri.extraFor(c, j)).distinctBy { it.title.trim() }
        val l = ArrayList<Node>()
        l += Custom(52f) { g, w, h -> val m = M3.c
            g.exact { e -> e.textFit((if (j == today) "مناسبت‌های امروز" else "مناسبت‌های ${Fa.weekdays[CalMath.weekdaySat0(j)]}"), w, 16f, w - 8f, M3.T.TITLE_M, m.onSurface, 1, 2)
                e.textFit(listOf(0, 1, 2).joinToString(" · ") { Tri.fmt(s, it, j) }, w, 40f, w - 8f, M3.T.LABEL_M, Theme.TEXT3, 1, 0) } }
        if (ev.isEmpty()) l += Label("مناسبتی در این روز ثبت نشده است.", 13f, Theme.TEXT3, 0, 1)
        l.addAll(ExtraOccList.dayRows(app, ev, 6, { o -> ListItem(ir.nojum.calendar.gfx.data.Terms.plain(o.title), ExtraOccList.label(o), if (o.holiday) "star" else "book", Tri.kindColor(o), chevron = true) { ExtraOccList.open(app, o) } },
            { n -> ListItem("${Fa.d(n)} مناسبت دیگر", "همه در جزئیات روز", "list", chevron = true) { openDay(app, j) } }))
        l += Button("جزئیات روز", "calendar", filled = false, fh = 48f) { openDay(app, j) }
        return cleanCard(Column(l, gap = 6f), 16f)
    }

    /** v13.1: tapping a day opens a bottom sheet with that day's dates and occasions (each opens its text); «جزئیات کامل» → day page. */
    fun daySheet(app: NojumApp, j: Int) {
        val s = app.s; val ev = (Tri.eventsFor(0, j) + Tri.extraFor(0, j)).distinctBy { it.title.trim() }
        val col = Column(gap = 4f)
        col.items += Label(listOf(0, 1, 2).joinToString(" · ") { Tri.fmt(s, it, j) }, M3.T.BODY_M, M3.c.onSurfaceVariant, 0, 1, 1.5f)
        for ((t, note) in HijriMarks.day(s, j)) col.items += ListItem(t, "منبع: " + note.third, "moon", M3.c.tertiary, chevron = true) { HijriMarks.note(app, note) }   // v13.1.7
        if (Tri.holidayIn(0, j)) col.items += Label(if (Tri.eventsFor(0, j).any { it.holiday }) "تعطیل رسمی: " + Tri.eventsFor(0, j).filter { it.holiday }.joinToString("، ") { it.title } else "آخر هفته",
            M3.T.TITLE_S, Holi.holiday(), 1, 1, 1.5f)
        if (ev.isEmpty()) col.items += Label("مناسبتی در این روز ثبت نشده است.", M3.T.BODY_M, Theme.TEXT3, 0, 1)
        col.items.addAll(ExtraOccList.dayRows(app, ev, 6, { o -> ListItem(ir.nojum.calendar.gfx.data.Terms.plain(o.title), ExtraOccList.label(o), if (o.holiday) "celebration" else "event", Holi.color(o), chevron = true) { ExtraOccList.open(app, o) } },
            { n -> Label("و ${Fa.d(n)} مناسبت دیگر در جزئیات کامل", M3.T.BODY_S, Theme.TEXT3, 0, 1) }))
        val d = Dialog("${Fa.weekdays[CalMath.weekdaySat0(j)]} ${Tri.fmt(s, CleanHome.cal, j)}", col, listOf("جزئیات کامل روز" to { openDay(app, j) }, "بستن" to {}))
        d.sheet = true; app.showDialog(d)
    }

    // ------------------------------------------------------------------ day page (f4)
    fun openDay(app: NojumApp, jdn: Int) { CleanHome.selJdn = jdn; app.openPage("day$jdn", "جزئیات روز", "") { a -> dayPage(a, jdn) } }

    fun dayPage(app: NojumApp, jdn: Int): MutableList<Node> {
        val s = app.s; val today = DayCache.todayJdn(s, app.nowMs()); val t = DayCache.get(s, jdn) ?: if (jdn == today) app.today else null
        val out = ArrayList<Node>()
        val c = s.calPrimary.coerceIn(0, 2); val hol = Tri.holidayIn(0, jdn)
        out += Tile(156f) { g, w, h -> val m = M3.c
            g.exact { e ->
                val d = Tri.ymd(s, c, jdn)
                e.textFit("${Fa.d(d[2])} ${Tri.monthName(c, d[1])} ${Fa.d(d[0])}", w / 2, 44f, w - 100f, M3.T.HEADLINE_L, if (hol) m.holiday else m.onSurface, 0, 2)
                e.textFit((if (jdn == today) "امروز · " else "") + Fa.weekdays[CalMath.weekdaySat0(jdn)] + if (hol) " · ${Tri.offLabel(0, jdn)}" else "", w / 2, 82f, w - 40f, M3.T.TITLE_M, if (hol) m.holiday else m.primary, 0, 2)
                val o = listOf(0, 1, 2).filter { it != c }
                e.textFit("${Tri.calName[o[0]]}: ${Tri.fmt(s, o[0], jdn)}", w / 2, 110f, w - 40f, M3.T.BODY_M, m.onSurfaceVariant, 0, 1)
                e.textFit("${Tri.calName[o[1]]}: ${Tri.fmt(s, o[1], jdn)}", w / 2, 134f, w - 40f, M3.T.BODY_M, m.onSurfaceVariant, 0, 1)
                for ((k, cx) in listOf(w - 30f, 30f).withIndex()) { e.circle(cx, 44f, 20f, m.surfaceContainerHigh)
                    if (k == 1) { e.save(); e.translate(cx, 44f); e.rotate(180f); Icons.draw(e, "chevron", 0f, 0f, 18f, m.onSurface, 2.2f); e.restore() } else Icons.draw(e, "chevron", cx, 44f, 18f, m.onSurface, 2.2f) }
            }
        }.also { n -> n.tapAt = { x, y -> if (y < 80f) { if (x > n.w - 60f) swapDay(app, jdn - 1) else if (x < 60f) swapDay(app, jdn + 1) } } }
        val noon = DayCache.noonMs(s, jdn)
        if (t != null) {
            // v13.1.5 (restore): the day's سعد / نحس verdict (coloured) and «قمر در عقرب» with its start / end times, right under the date
            try { out += AstroDay.card(app, jdn, t) { if (s.kv.bool("trad.show", true)) openOr(app, "saad122", "سعد و نحس") else openOr(app, "scorpio", "قمر در عقرب") } } catch (_: Throwable) {}
            val moonTile = Tile(196f, { 0xFF06080D.toInt() }, { openOr(app, "moonring", "ماه") }) { g, w, h ->
                SkyArt.starfield(g, w, h, 5)
                val r = minOf(w, h) * .40f; SkyArt.moon(g, w / 2, h / 2, r, noon, t.moonIllum, t.moonWaxing, glow = true) }
            val info = Tile(196f) { g, w, h -> val m = M3.c
                g.exact { e ->
                    var y = 30f
                    if (jdn == today) { val wx = s.kv.str("n8.wx", ""); if (wx.isNotEmpty()) { e.textFit(wx, w - 16f, y, w - 28f, M3.T.TITLE_S, m.onSurface, 1, 2); y += 30f } }
                    e.textFit("وضعیت ماه", w - 16f, y, w - 28f, M3.T.LABEL_L, m.onSurfaceVariant, 1, 1); y += 30f
                    e.textFit("${Fa.d((t.moonIllum * 100).roundToInt())}٪ روشن", w - 16f, y, w - 28f, M3.T.TITLE_L, m.onSurface, 1, 2); y += 30f
                    e.textFit(t.moonPhaseName.substringBefore(" ("), w - 16f, y, w - 28f, M3.T.BODY_M, m.onSurfaceVariant, 1, 1); y += 24f
                    e.textFit("سن ماه: ${Fa.d(t.moonAgeDays.roundToInt())} روز", w - 16f, y, w - 28f, M3.T.BODY_M, m.onSurfaceVariant, 1, 1); y += 24f
                    e.textFit("ماه در ${t.moonSignFa}", w - 16f, y, w - 28f, M3.T.BODY_M, m.onSurfaceVariant, 1, 1)
                }
            }
            out += TileRow(listOf(moonTile, info))
            val sunTile = Tile(176f, onTap = { openOr(app, "sunscene", "طلوع و غروب") }) { g, w, h -> val m = M3.c
                val f = if (jdn == today && t.sunset > t.sunrise) (CleanHome.nowMinutes(app) - t.sunrise).toFloat() / (t.sunset - t.sunrise) else .5f
                Paint13.sunArc(g, 22f, 22f, w - 44f, 64f, f, !Theme.isLight)
                g.exact { e -> e.textFit(minToFa(t.sunrise), w - 16f, 110f, (w - 32f) / 3, M3.T.LABEL_L, m.onSurface, 1, 1)   // review 2-H4: sunrise on the arc's start (right)
                    e.textFit(minToFa(t.noon), w / 2, 110f, (w - 32f) / 3, M3.T.LABEL_L, m.onSurfaceVariant, 0, 1)
                    e.textFit(minToFa(t.sunset), 16f, 110f, (w - 32f) / 3, M3.T.LABEL_L, m.onSurface, -1, 1)
                    val dl = t.sunset - t.sunrise
                    e.textFit("طلوع و غروب خورشید", w / 2, 138f, w - 20f, M3.T.TITLE_S, m.onSurface, 0, 2)
                    e.textFit("طول روز ${Fa.d(dl / 60)} ساعت و ${Fa.d(dl % 60)} دقیقه", w / 2, 160f, w - 20f, M3.T.LABEL_M, Theme.TEXT3, 0, 0) } }
            val ev = (Tri.events(jdn) + Tri.extraDay(jdn)).distinctBy { it.title.trim() }
            val occ = Tile(176f) { g, w, h -> val m = M3.c
                Paint13.badge(g, w - 30f, 30f, 18f, "star", 3, m.tertiaryContainer, m.onTertiaryContainer)
                g.exact { e -> e.textFit("مناسبت‌ها", w - 58f, 30f, w - 70f, M3.T.TITLE_S, m.onSurface, 1, 2)
                    if (ev.isEmpty()) e.textFit("مناسبتی ثبت نشده", w - 16f, 96f, w - 28f, M3.T.BODY_M, Theme.TEXT3, 1, 0)
                    var y = 72f; for (o in ev.take(4)) { e.textFit(ir.nojum.calendar.gfx.data.Terms.plain(o.title).substringBefore(" ("), w - 16f, y, w - 28f, M3.T.BODY_M, if (o.holiday) m.holiday else m.onSurface, 1, 1, .6f); y += 26f } } }
            out += TileRow(listOf(sunTile, occ))
            // prayer row
            out += Tile(118f, onTap = { openOr(app, "prayer", "اوقات شرعی") }) { g, w, h -> val m = M3.c
                Mosque.draw(g, 34f, 34f, 26f, m.primary)
                g.exact { e -> e.textFit("اوقات شرعی", w - 18f, 30f, w - 80f, M3.T.TITLE_M, m.onSurface, 1, 2)
                    val cells = CleanHome.cells7(t); val cw = (w - 24f) / 7f
                    for (i in 0 until 7) { val cx = w - 12f - (i + .5f) * cw
                        e.textFit(CleanHome.shortPrayer7[i], cx, 68f, cw - 2f, M3.T.LABEL_S, m.onSurfaceVariant, 0, 1)
                        e.textFit(minToFa(cells[i]), cx, 92f, cw - 2f, M3.T.LABEL_L, m.onSurface, 0, 2) } } }
        } else out += cleanCard(Label("در حال محاسبه…", 13f, Theme.TEXT3, 0, 0), 20f)
        // the complete day details (occasion descriptions, extra occasions, list view, سعد و نحس with source, zikr)
        out += cleanCard(CleanHome.dayBody(app, jdn, compact = false), 16f)
        val share = listOf(0, 1, 2).joinToString("\n") { Tri.fmt(s, it, jdn) } + (Tri.events(jdn).takeIf { it.isNotEmpty() }?.joinToString("\n", "\n") { "• " + it.title } ?: "")
        out += Row(listOf(Button("یادآوری", "bell", filled = false, fh = 52f) { openOr(app, "todo", "کارها") },
            Button("اشتراک‌گذاری", "share", filled = true, fh = 52f) { if (!app.host.action("share", Fa.weekdays[CalMath.weekdaySat0(jdn)] + "\n" + share)) app.toast("اشتراک‌گذاری در این محیط ممکن نیست") }), gap = 12f)
        return out
    }
    private fun swapDay(app: NojumApp, jdn: Int) { CleanHome.selJdn = jdn; app.closeFeature(); openDay(app, jdn) }
}

/** Moon quarter glyphs for the month grid: 0 new (outlined), 1 first quarter, 2 full, 3 last quarter. */
object PhaseIcon {
    fun draw(g: G2, cx: Float, cy: Float, r: Float, q: Int, c: Int) {
        when (q) {
            0 -> g.circle(cx, cy, r, c)                       // new Moon: dark disc
            2 -> g.strokeCircle(cx, cy, r - .6f, 1.2f, c)     // full Moon: open disc
            else -> { g.strokeCircle(cx, cy, r - .6f, 1.2f, c)
                val p = Path2(); val n = 16; val s = if (q == 1) 1f else -1f   // lit half: right for first quarter
                p.moveTo(cx, cy - r); for (i in 0..n) { val a = -PI.toFloat() / 2 + PI.toFloat() * i / n; p.lineTo(cx + s * r * cos(a), cy + r * sin(a)) }; p.close()
                g.fillPath(p, c) }
        }
    }
}

/** v13.1.7 Hijri marks (Settings › تقویم): sacred months, ایام‌البیض, لیالی قدر and the month length. Every note carries its source. */
object HijriMarks {
    /** (title, body, source) */
    val HARAM = Triple("ماه‌های حرام", "در قرآن آمده است که شمار ماه‌ها نزد خدا دوازده ماه است و چهار ماه از آن‌ها حرام است (توبه، ۳۶). " +
        "در حدیث پیامبر (ص) این چهار ماه نام برده شده‌اند: ذی‌القعده، ذی‌الحجه، محرّم و رجب (صحیح بخاری، حدیث ۴۶۶۲). در این ماه‌ها جنگ‌آغازی حرام شمرده می‌شد.",
        "قرآن، سوره‌ی توبه، آیه‌ی ۳۶ · صحیح بخاری، حدیث ۴۶۶۲")
    val BAYZ = Triple("ایام‌البیض", "روزهای ۱۳، ۱۴ و ۱۵ هر ماه قمری را «ایام‌البیض» (روزهای سپید، شب‌های ماه کامل) می‌نامند؛ در روایت، روزه‌ی این سه روز سفارش شده است.",
        "سنن ترمذی، حدیث ۷۶۱ · مفاتیح‌الجنان، اعمال ماه رجب")
    val QADR = Triple("لیالی قدر", "شب‌های نوزدهم، بیست‌ویکم و بیست‌وسوم ماه رمضان «لیالی قدر» شمرده می‌شوند. شب قمری پیش از روزش می‌آید؛ یعنی شب نوزدهم، غروب روز هجدهم آغاز می‌شود.",
        "الکافی، کلینی، ج ۴، باب «فی لیلة القدر» · مفاتیح‌الجنان، اعمال شب‌های قدر")
    /** v13.1.7 season marker: رجب، شعبان و رمضان («اَشهُر ثلاثه»), from the Prophet's saying «رجب ماه خدا، شعبان ماه من و رمضان ماه امت من است». */
    val SEASON = Triple("اَشهُر ثلاثه: رجب، شعبان، رمضان", "سه ماهِ پیاپی رجب، شعبان و رمضان را «اَشهُر ثلاثه» (ماه‌های سه‌گانه) می‌نامند. در روایتی از پیامبر (ص) آمده است: «بدانید که رجب ماه خداست، شعبان ماه من است و ماه رمضان ماه امت من است.» شیخ صدوق کتاب جداگانه‌ای در فضیلت همین سه ماه نوشته است.",
        "شیخ صدوق، فضائل الأشهر الثلاثة، باب فضائل شهر رجب، حدیث ۱۲ (ص ۲۴، چاپ عرفانیان) · مفاتیح‌الجنان، اعمال ماه رجب")
    const val KEY_SEASON = "hijri.season"
    fun note(app: NojumApp, n: Triple<String, String, String>) {
        val col = Column(gap = 6f); col.items += Label(n.second, M3.T.BODY_M, M3.c.onSurface, 1, 1, 1.6f)
        col.items += Label("منبع: " + n.third, M3.T.BODY_S, Theme.TEXT3, 1, 1, 1.5f)
        app.showDialog(Dialog(n.first, col, listOf("بستن" to {})))
    }
    /** header chips of a Hijri month: («ماه حرام», true), («اشهر ثلاثه», true) and («۳۰ روزه», false) */
    fun header(s: Settings, y: Int, m: Int): List<Pair<String, Boolean>> {
        val out = ArrayList<Pair<String, Boolean>>()
        if (s.kv.bool(Fa.KEY_HARAM, true) && Fa.hHaram(m)) out += "ماه حرام" to true
        if (s.kv.bool(KEY_SEASON, true) && m in 7..9) out += "اشهر ثلاثه" to true
        if (s.kv.bool("hijri.len", true)) try { out += "${Fa.d(Tri.monthLen(s, 1, y, m))} روزه" to false } catch (_: Throwable) {}
        return out
    }
    /** day-sheet rows for [j]: (title, note) */
    fun day(s: Settings, j: Int): List<Pair<String, Triple<String, String, String>>> {
        val out = ArrayList<Pair<String, Triple<String, String, String>>>()
        val h = try { Tri.ymd(s, 1, j) } catch (_: Throwable) { return out }
        if (s.kv.bool(Fa.KEY_HARAM, true) && Fa.hHaram(h[1])) out += "ماه حرام · ${Fa.hMonths[h[1] - 1]}" to HARAM
        if (s.kv.bool("hijri.bayz", false) && h[2] in 13..15) out += "ایام‌البیض · ${Fa.d(h[2])} ${Fa.hMonths[h[1] - 1]}" to BAYZ
        if (s.kv.bool(KEY_SEASON, true) && h[1] in 7..9 && h[2] == 1) out += "آغاز ${Fa.hMonths[h[1] - 1]} · اشهر ثلاثه" to SEASON
        if (s.kv.bool("hijri.qadr", true) && h[1] == 9 && h[2] in intArrayOf(18, 20, 22)) out += "امشب شب ${Fa.d(h[2] + 1)} رمضان · لیالی قدر" to QADR
        return out
    }
}
