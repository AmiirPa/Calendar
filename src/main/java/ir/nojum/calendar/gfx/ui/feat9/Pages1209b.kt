package ir.nojum.calendar.gfx.ui.feat9

import ir.nojum.calendar.astro.MoonInScorpio
import ir.nojum.calendar.astro.ScorpioMode
import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.cal.Jalali
import ir.nojum.calendar.gfx.data.Providers
import ir.nojum.calendar.gfx.data.TodayInfo
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.feat.*
import kotlin.math.*

/**
 * v12.0.9 «اشتراک، PDF و تقویم گوشی» (id share-studio): R0273/R1419 day as image + month PDF, R0909 photo-with-text, R0823/R1632 phone calendar
 * (CalendarContract insert with reminders). Drawing lambdas are rendered by the host (app/Export12Android.kt) and by the JVM test (AwtG2).
 * Everything drawn comes from the app's own providers (Providers.today) — no extra data.
 */
object ShareStudio : FPage() {
    private var style = 0; private var src = 0; private var font = 0; private var bold = true; private var size = 1; private var frame = 2; private var gold = true; private var pos = 1
    private var remind = 2; private var smode = 0
    val STYLES = listOf("شب نجومی", "روشن", "مینیمال")
    fun install() { Index9.reg(Index9.F("share-studio", "اشتراک و خروجی", "تصویر روز، PDF ماه، عکس‌نوشته، تقویم گوشی", "share") { page(it) }) }
    override fun onOpen(app: NojumApp) { PlaceStore.init(app.s) }

    fun today(): TodayInfo { val c = PlaceStore.current; return Providers.today.today(Feat.now, c.lat, c.lon, FT.zone().id) }
    fun hm(min: Int) = DateFmt.time(min / 60 % 24, min % 60)
    fun jLine(t: TodayInfo) = "${Fa.weekdays[t.weekday]} ${Fa.d(t.jalali.d)} ${Fa.months[t.jalali.m - 1]} ${Fa.d(t.jalali.y)}"
    fun hLine(t: TodayInfo) = "${Fa.d(t.hijri.d)} ${Fa.hMonths[t.hijri.m - 1]} ${Fa.d(t.hijri.y)}"
    fun gLine(t: TodayInfo) = "${Fa.d(t.gregorian.d)} ${Fa.gMonths[t.gregorian.m - 1]} ${Fa.d(t.gregorian.y)}"

    /** Day card, 360×640 dp. */
    fun dayCard(t: TodayInfo, place: String, st: Int): (G2, Float, Float) -> Unit = { g, w, h ->
        val dark = st == 0; val bg0 = when (st) { 0 -> 0xFF0B1030.toInt(); 1 -> 0xFFF6EBD3.toInt(); else -> 0xFFFFFFFF.toInt() }
        val bg1 = when (st) { 0 -> 0xFF1E1550.toInt(); 1 -> 0xFFE9D6AE.toInt(); else -> 0xFFF2F3F7.toInt() }
        val tx = if (dark) 0xFFF3EEDB.toInt() else 0xFF1E2238.toInt(); val t2 = if (dark) 0xB8E6E3F5.toInt() else 0xFF5A5F7A.toInt()
        val acc = when (st) { 0 -> 0xFFE8C46A.toInt(); 1 -> 0xFF9A6A1E.toInt(); else -> 0xFF3A5BD9.toInt() }
        g.gradRRect(0f, 0f, w, h, 0f, 0f, 0f, 0f, h, intArrayOf(bg0, bg1))
        if (dark) { var s = 12345L; repeat(90) { s = s * 6364136223846793005L + 1442695040888963407L; val x = ((s ushr 33) % 1000) / 1000f * w; s = s * 6364136223846793005L + 1L; val y = ((s ushr 33) % 1000) / 1000f * h * .55f
            g.circle(x, y, if (it % 9 == 0) 1.4f else .8f, C.a(0xFFFFFFFF.toInt(), if (it % 3 == 0) .8f else .45f)) } }
        if (st != 2) { g.strokeRRect(10f, 10f, w - 20f, h - 20f, 18f, 1.2f, C.a(acc, .8f)); g.strokeRRect(15f, 15f, w - 30f, h - 30f, 15f, .6f, C.a(acc, .5f)) }
        g.text(Fa.weekdays[t.weekday], w / 2, 62f, 20f, t2, 0, 1)
        g.glowText(Fa.d(t.jalali.d), w / 2, 140f, 92f, tx, C.a(acc, if (dark) .55f else .0f), if (dark) 18f else 0f, 0, 2)
        g.text("${Fa.months[t.jalali.m - 1]} ${Fa.d(t.jalali.y)}", w / 2, 214f, 24f, acc, 0, 1)
        g.text(hLine(t), w / 2, 252f, G2Fit.size(g, hLine(t), w - 56f, 16f), t2, 0, 0); g.text(gLine(t), w / 2, 278f, G2Fit.size(g, gLine(t), w - 56f, 16f), t2, 0, 0)
        var y = 318f
        g.line(60f, y - 14f, w - 60f, y - 14f, .8f, C.a(acc, .5f))
        for (o in t.occasions.take(3)) { val sz = G2Fit.size(g, o.title, w - 60f, 15f); g.text(o.title, w / 2, y + 6f, sz, if (o.holiday) 0xFFE5484D.toInt() else tx, 0, if (o.holiday) 1 else 0); y += 28f }
        if (t.occasions.isEmpty()) { g.text("مناسبتی ثبت نشده", w / 2, y + 6f, 14f, t2, 0); y += 28f }
        y = max(y + 12f, 420f)
        val rows = listOf("طلوع" to t.sunrise, "اذان ظهر" to t.noon, "غروب" to t.sunset)
        val cw = (w - 60f) / 3
        rows.forEachIndexed { i, (n, m) -> val cx = w - 30f - cw * i - cw / 2
            g.rrect(cx - cw / 2 + 4f, y, cw - 8f, 70f, 14f, C.a(acc, if (dark) .14f else .12f)); g.text(n, cx, y + 22f, 13f, t2, 0); g.text(hm(m), cx, y + 48f, 20f, tx, 0, 1) }
        y += 96f
        val ml = "ماه: ${t.moonPhaseName} · ${Fa.d((t.moonIllum * 100).roundToInt())}٪ روشن"; g.text(ml, w / 2, y, G2Fit.size(g, ml, w - 56f, 14f), t2, 0)
        g.text("تقویم نجومی · به افق $place", w / 2, h - 34f, 12f, C.a(t2, .8f), 0)
    }

    private fun photoText(t: TodayInfo): String = when (src) { 0 -> jLine(t); 1 -> t.occasions.firstOrNull()?.title ?: jLine(t)
        else -> "طلوع ${hm(t.sunrise)} · ظهر ${hm(t.noon)} · غروب ${hm(t.sunset)}" }
    /** Photo with text, 360×450 dp (1080×1350 px export). */
    fun photoCard(t: TodayInfo): (G2, Float, Float) -> Unit { val text = photoText(t); val sub = if (src == 0) "${hLine(t)} · ${gLine(t)}" else jLine(t)
        val ph = Export12.photo; val fz = floatArrayOf(20f, 26f, 34f)[size]; val wt = if (font == 1) 10 else if (bold) 2 else 0
        return { g, w, h ->
            if (ph.isNotEmpty() && java.io.File(ph).exists()) { g.image(ph, 0f, 0f, w, h); g.rect(0f, 0f, w, h, 0x33000000) }
            else g.gradRRect(0f, 0f, w, h, 0f, 0f, 0f, w, h, intArrayOf(0xFF1B2A6B.toInt(), 0xFF6B2A5E.toInt()))
            val cy = when (pos) { 0 -> h * .2f; 1 -> h * .5f; else -> h * .8f }
            g.rrect(16f, cy - fz * 1.6f, w - 32f, fz * 3.4f, 16f, 0x66000000)
            val s = G2Fit.size(g, text, w - 52f, fz, wt)
            if (gold) g.glowText(text, w / 2, cy - fz * .3f, s, 0xFFFFFFFF.toInt(), 0xFFE8C46A.toInt(), 6f, 0, wt) else g.text(text, w / 2, cy - fz * .3f, s, 0xFFFFFFFF.toInt(), 0, wt)
            g.text(sub, w / 2, cy + fz * .9f, G2Fit.size(g, sub, w - 52f, 13f), 0xE6FFFFFF.toInt(), 0)
            when (frame) { 1 -> g.strokeRRect(8f, 8f, w - 16f, h - 16f, 14f, 2f, 0xDDFFFFFF.toInt())
                2 -> { g.strokeRRect(8f, 8f, w - 16f, h - 16f, 14f, 2.2f, 0xFFE8C46A.toInt()); g.strokeRRect(14f, 14f, w - 28f, h - 28f, 10f, .8f, 0xFFE8C46A.toInt()) } }
        } }

    /** Month PDF: page 1 grid (Jalali + Gregorian, holidays red), page 2 sunrise/noon/sunset per day, page 3 occasions. A4 portrait points. */
    fun monthPdf(jy: Int, jm: Int): List<(G2, Float, Float) -> Unit> {
        val mi = Providers.today.month(jy, jm); val c = PlaceStore.current; val j0 = Jalali.toJdn(jy, jm, 1)
        val days = (1..mi.days).map { d -> val g = CalMath.jdnToGregorian(j0 + d - 1); Providers.today.today(java.time.LocalDate.of(g[0], g[1], g[2]).atTime(12, 0).atZone(FT.zone()).toInstant().toEpochMilli(), c.lat, c.lon, FT.zone().id) }
        val title = "${Fa.months[jm - 1]} ${Fa.d(jy)}"
        fun head(g: G2, w: Float, s: String) { g.rect(0f, 0f, w, 842f, 0xFFFFFFFF.toInt()); g.text(s, w / 2, 48f, 22f, 0xFF1E2238.toInt(), 0, 2); g.text("تقویم نجومی · به افق ${c.name}", w / 2, 76f, 11f, 0xFF5A5F7A.toInt(), 0); g.text("تقویم نجومی", w / 2, 815f, 9f, 0xFF8A8FA8.toInt(), 0) }
        val p1: (G2, Float, Float) -> Unit = { g, w, _ -> head(g, w, title)
            val cw = (w - 60f) / 7; val top = 110f; val rh = 100f
            for (k in 0 until 7) g.text(Fa.weekdays[k], w - 30f - cw * k - cw / 2, top, 11f, if (k == 6) 0xFFC62828.toInt() else 0xFF1E2238.toInt(), 0, 1)
            for (d in 1..mi.days) { val idx = mi.firstWeekday + d - 1; val col = idx % 7; val row = idx / 7; val x = w - 30f - cw * (col + 1); val y = top + 18f + row * rh
                val hol = mi.holidays.getOrElse(d) { false } || col == 6
                g.strokeRRect(x + 2f, y, cw - 4f, rh - 6f, 6f, .6f, 0xFFB8BCCB.toInt())
                g.text(Fa.d(d), x + cw / 2, y + 30f, 22f, if (hol) 0xFFC62828.toInt() else 0xFF1E2238.toInt(), 0, 1)
                val gd = days[d - 1].gregorian; g.text("${Fa.d(gd.d)} ${Fa.gMonths[gd.m - 1]}", x + cw / 2, y + 58f, 8.5f, 0xFF5A5F7A.toInt(), 0)
                val hd = days[d - 1].hijri; g.text("${Fa.d(hd.d)} ${Fa.hMonths[hd.m - 1]}", x + cw / 2, y + 74f, 8.5f, 0xFF5A5F7A.toInt(), 0) }
            g.text("قرمز = تعطیل رسمی یا جمعه", w - 30f, 790f, 9f, 0xFF5A5F7A.toInt(), 1) }
        val p2: (G2, Float, Float) -> Unit = { g, w, _ -> head(g, w, "$title · طلوع، ظهر و غروب")
            val cols = listOf("روز", "روز هفته", "طلوع", "اذان ظهر", "غروب"); val cw = (w - 60f) / 5; var y = 108f
            cols.forEachIndexed { i, s -> g.text(s, w - 30f - cw * i - cw / 2, y, 10.5f, 0xFF1E2238.toInt(), 0, 1) }; y += 8f
            for ((i, t) in days.withIndex()) { y += 21f; if (i % 2 == 0) g.rect(30f, y - 11f, w - 60f, 21f, 0xFFF1F2F7.toInt())
                val v = listOf(Fa.d(i + 1), Fa.weekdays[t.weekday], hm(t.sunrise), hm(t.noon), hm(t.sunset))
                v.forEachIndexed { k, s -> g.text(s, w - 30f - cw * k - cw / 2, y, 10f, 0xFF1E2238.toInt(), 0) } } }
        val occ = (1..mi.days).flatMap { d -> (mi.events[d] ?: emptyList()).map { d to it } }
        val p3: (G2, Float, Float) -> Unit = { g, w, _ -> head(g, w, "$title · مناسبت‌ها"); var y = 110f
            for ((d, o) in occ.take(34)) { val s = "${Fa.d(d)} ${Fa.months[jm - 1]}: ${o.title}"; g.text(s, w - 30f, y, G2Fit.size(g, s, w - 60f, 11f), if (o.holiday) 0xFFC62828.toInt() else 0xFF1E2238.toInt(), 1); y += 20f }
            if (occ.size > 34) g.text("و ${Fa.d(occ.size - 34)} مناسبت دیگر در برنامه", w - 30f, y + 6f, 10f, 0xFF5A5F7A.toInt(), 1)
            if (occ.isEmpty()) g.text("مناسبتی در این ماه ثبت نشده است.", w - 30f, y, 11f, 0xFF5A5F7A.toInt(), 1) }
        return listOf(p1, p2, p3)
    }

    private fun chips(title: String, items: List<String>, sel: Int, on: (Int) -> Unit): List<Node> = listOf(FW.note(title, 1, Theme.TEXT2, 12f), SelChips(items, sel) { on(it); refresh() })

    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>(); val c = PlaceStore.current; val t = today()
        out += FW.hero("اشتراک و خروجی", "تصویر روز، PDF ماه، عکس‌نوشته و افزودن به تقویم گوشی", "share", Theme.accent)
        // 1) day image
        val day = dayCard(t, c.name, style)
        out += FW.card(listOf(FW.title("تصویر امروز", "۱۰۸۰×۱۹۲۰ پیکسل برای استوری و پیام‌رسان")) + chips("سبک", STYLES, style) { style = it } +
            listOf(Custom(400f) { g0, w, h -> g0.exact { g -> val sc = min(w / 360f, h / 640f); g.save(); g.translate((w - 360f * sc) / 2, 0f); g.scale(sc, sc); g.clipRRect(0f, 0f, 360f, 640f, 18f); day(g, 360f, 640f); g.restore() } },
                Button("اشتراک تصویر امروز", "share") { if (!Export12.shareImage(app, 360f, 640f, "nojum-day", day)) app.toast("اشتراک‌گذاری در این محیط ممکن نیست") }))
        // 2) month PDF
        val jd = Jalali.fromJdn(FT.todayJdn())
        out += FW.card(FW.title("PDF ماه ${Fa.months[jd.month - 1]}", "سه صفحه‌ی A4: جدول ماه با تاریخ میلادی و قمری، طلوع و ظهر و غروب هر روز، مناسبت‌ها"),
            Button("ساختن و اشتراک PDF", "list") { app.toast("در حال ساختن PDF…")   // review N-M8 (v12.4): the 30 day computations run on a worker
                val y = jd.year; val m = jd.month
                Feat.bg("pdf") { val pages = try { monthPdf(y, m) } catch (_: Throwable) { null }
                    if (pages == null || !Export12.sharePdf(app, "nojum-$y-$m", pages)) app.toast("ساختن PDF در این محیط ممکن نیست") } })
        // 3) photo with text
        val pc = photoCard(t)
        out += FW.card(listOf(FW.title("عکس‌نوشته", "عکس خودتان با تاریخ، مناسبت یا اوقات امروز"),
            Button(if (Export12.photo.isEmpty()) "انتخاب عکس از گالری" else "تغییر عکس", "palette", filled = false, fh = 44f) { if (!Export12.pickPhoto(app)) app.toast("انتخاب عکس در این محیط ممکن نیست") }) +
            chips("متن", listOf("تاریخ امروز", "مناسبت امروز", "طلوع و ظهر و غروب"), src) { src = it } +
            chips("قلم", listOf("وزیرمتن", "نسخ"), font) { font = it } + chips("ضخامت", listOf("پررنگ", "معمولی"), if (bold) 0 else 1) { bold = it == 0 } +
            chips("اندازه", listOf("کوچک", "متوسط", "بزرگ"), size) { size = it } + chips("جای متن", listOf("بالا", "وسط", "پایین"), pos) { pos = it } +
            chips("قاب", listOf("بدون قاب", "ساده", "طلایی دوخط"), frame) { frame = it } + chips("خط زر دور متن", listOf("روشن", "خاموش"), if (gold) 0 else 1) { gold = it == 0 } +
            listOf(Custom(330f) { g0, w, h -> g0.exact { g -> val sc = min(w / 360f, h / 450f); g.save(); g.translate((w - 360f * sc) / 2, 0f); g.scale(sc, sc); g.clipRRect(0f, 0f, 360f, 450f, 16f); pc(g, 360f, 450f); g.restore() } },
                Button("اشتراک عکس‌نوشته", "share") { if (!Export12.shareImage(app, 360f, 450f, "nojum-photo", pc)) app.toast("اشتراک‌گذاری در این محیط ممکن نیست") }))
        // 4) phone calendar
        val rem = listOf(-1, 15, 60, 180)
        out += FW.card(listOf(FW.title("افزودن به تقویم گوشی", "در تقویم اصلی گوشی ثبت می‌شود و با تقویم گوگل/سامسونگ همگام می‌شود")) +
            chips("هشدار پیش از آغاز", listOf("بدون هشدار", "۱۵ دقیقه", "۱ ساعت", "۳ ساعت"), remind) { remind = it } +
            chips("قمر در عقرب", listOf("برجی", "صورت فلکی"), smode) { smode = it } +
            listOf(Button("قمر در عقرب ۳ ماه آینده", "moon", filled = false, fh = 44f) {
                    val now = Feat.now; val mode = if (smode == 0) ScorpioMode.SIGN else ScorpioMode.CONSTELLATION
                    val iv = MoonInScorpio.intervals(now, now + 92L * 86_400_000L, mode)
                    val ev = iv.map { Export12.Ev(mode.fa, "محاسبه‌ی تقویم نجومی (${mode.fa})؛ طول ظاهری ماه با ELP-MPP02.", it.startMs, it.endMs, false, rem[remind]) }
                    if (!Export12.calendarInsert(app, ev)) app.toast("دسترسی به تقویم گوشی در این محیط ممکن نیست") },
                Button("تعطیلات رسمی امسال", "calendar", filled = false, fh = 44f) {
                    val ev = ArrayList<Export12.Ev>(); val ty = jd.year
                    for (m in jd.month..12) { val mi = Providers.today.month(ty, m); val j0 = Jalali.toJdn(ty, m, 1)
                        for (d in 1..mi.days) { val jdn = j0 + d - 1; if (jdn < FT.todayJdn() || !mi.holidays.getOrElse(d) { false }) continue
                            val title = (mi.events[d] ?: emptyList()).filter { it.holiday }.joinToString(" · ") { it.title }.ifEmpty { "تعطیل رسمی" }
                            val g = CalMath.jdnToGregorian(jdn); val ms = java.time.LocalDate.of(g[0], g[1], g[2]).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
                            ev += Export12.Ev(title, "تعطیل رسمی ${Fa.d(d)} ${Fa.months[m - 1]} ${Fa.d(ty)} (تقویم رسمی)", ms, ms + 86_400_000L, true, -1) } }
                    if (!Export12.calendarInsert(app, ev)) app.toast("دسترسی به تقویم گوشی در این محیط ممکن نیست") }) +
            (if (Export12.calResult.isNotEmpty()) listOf(FW.note(Export12.calResult, 1, Theme.accent, 12.5f)) else emptyList()) +
            listOf(FW.note("برای نوشتن در تقویم گوشی اجازه‌ی «تقویم» لازم است. رویدادها را از خود برنامه‌ی تقویم گوشی می‌توانید پاک کنید.")))
        return out
    }
}

/** Shrink-to-fit helper for drawing lambdas (≥ 60 % of the requested size). */
object G2Fit { fun size(g: G2, s: String, maxW: Float, size: Float, weight: Int = 0): Float { val tw = g.textWidth(s, size, weight); return if (tw <= maxW) size else max(size * .6f, size * maxW / tw) } }
