package ir.nojum.calendar.gfx.ui

import kotlin.math.*

/**
 * v8 notification artwork: ONE rich card (merged mode) or single-topic cards, drawn in dp units.
 * Hard rules from the user: main line ≥ 15–16 sp, secondary ≥ 13 sp, ≤ 5 prayer columns per row,
 * collapsed view only what fits (≤ 64 dp), expanded ≤ 256 dp (Android 12+ custom-view limit), day number shown once.
 */
object NotifV8 {
    /** Short prayer labels so nothing is ever ellipsized. */
    val SHORT = mapOf("IMSAK" to "امساک", "FAJR" to "صبح", "SUNRISE" to "طلوع", "DHUHR" to "ظهر", "ASR" to "عصر", "SUNSET" to "غروب",
        "MAGHRIB" to "مغرب", "ISHA" to "عشا", "MIDNIGHT" to "نیمه‌شب شرعی")
    /** Items of the merged card, in default order. */
    val ITEMS = listOf("prayer" to "اوقات شرعی", "occasions" to "مناسبت‌ها", "moon" to "ماه و قمر در عقرب", "saad" to "سعد و نحس و ساعت کواکب",
        "weather" to "آب‌وهوا", "currency" to "ارز و طلا", "countdown" to "روزشمار شخصی", "sun" to "طلوع و غروب", "year" to "پیشرفت سال")
    val DEFAULT_ON = setOf("prayer", "occasions", "moon", "saad")
    val COLLAPSED_MAX = 64f; val EXPANDED_MAX = 256f
    /** Layout designs (combine with any of the colour styles in NotifArt6.STYLES). */
    val LAYOUTS = listOf("کارت کامل", "خط مینیمال", "تاریخ بزرگ", "خط زمانی اذان", "نجومی (ماه و حلقه)", "فشرده‌ی دوردیفه", "مینیمال (مربع روز) · پیش‌فرض")
    const val CLEAN = 6
    @JvmField var layout = CLEAN

    class Prayer(val key: String, val label: String, val time: String, val ms: Long)
    class Data(
        val day: String, val title: String, val sub: String, val holiday: Boolean,
        val moonIllum: Float, val waxing: Boolean,
        val prayers: List<Prayer> = emptyList(), val now: Long = 0L,
        val occasions: List<Pair<String, Boolean>> = emptyList(),
        val lines: Map<String, String> = emptyMap(),   // moon, saad, weather, currency, countdown, sun
        val order: List<String> = ITEMS.map { it.first }, val on: Set<String> = DEFAULT_ON, val place: String = "",
        /** v12.0.3: the first prayer of tomorrow (Fajr) so the countdown rolls over after the last one of today. */
        val nextDay: Prayer? = null)

    /** v12.0.3: the prayer the countdown points at. A prayer that is now or < 30 s away counts as arrived (that was the
     *  «۰ دقیقه تا عشا» with a full bar) → the NEXT one, or tomorrow's Fajr after the last one of today. */
    fun target(d: Data): Prayer? = d.prayers.firstOrNull { it.ms - d.now >= 30_000L } ?: d.nextDay?.takeIf { it.ms - d.now >= 30_000L }
    /** Whole minutes left, rounded UP and never 0. */
    fun minsTo(ms: Long, now: Long): Long = ((ms - now + 59_999L) / 60_000L).coerceAtLeast(1L)
    fun countdown(p: Prayer, now: Long): String { val m = minsTo(p.ms, now); val hh = m / 60; val mm = m % 60
        return (if (hh > 0) (if (mm > 0) "${Fa.d(hh.toInt())} ساعت و ${Fa.d(mm.toInt())} دقیقه" else "${Fa.d(hh.toInt())} ساعت") else "${Fa.d(mm.toInt())} دقیقه") + " تا ${p.label}" }

    // ------------------------------------------------------------------ colours with contrast guarantee
    private fun lum(c: Int): Double { fun ch(v: Int): Double { val s = v / 255.0; return if (s <= .03928) s / 12.92 else ((s + .055) / 1.055).pow(2.4) }
        return .2126 * ch((c shr 16) and 255) + .7152 * ch((c shr 8) and 255) + .0722 * ch(c and 255) }
    fun contrast(a: Int, b: Int): Double { val l1 = lum(a); val l2 = lum(b); return (max(l1, l2) + .05) / (min(l1, l2) + .05) }
    /** Base colour of the card under the text (approximate for gradients/transparent: the shade colour). */
    fun baseBg(s: NotifArt6.St): Int = when (s.style) {
        3 -> 0xFF14112A.toInt(); 5 -> 0xFF0E0E12.toInt(); 15 -> 0xFF1B1446.toInt(); 12 -> if (s.dark) 0xFF000000.toInt() else 0xFFF2F2F2.toInt()
        else -> if (s.dark) 0xFF202024.toInt() else 0xFFF6F6F8.toInt() }
    fun fg(s: NotifArt6.St) = if (lum(baseBg(s)) < .25) 0xFFF7F5FF.toInt() else 0xFF15131C.toInt()
    fun fg2(s: NotifArt6.St) = if (lum(baseBg(s)) < .25) 0xFFD6D2E4.toInt() else 0xFF3C3848.toInt()
    /** Accent nudged until it reaches 4.5:1 against the card (WCAG AA for normal text). */
    fun acc(s: NotifArt6.St, c: Int = s.accent): Int {
        val bg = baseBg(s); var a = c; val toward = if (lum(bg) < .25) -1 else 0xFF000000.toInt(); var k = 0
        while (contrast(a, bg) < 4.5 && k < 12) { a = C.mix(a, toward, .18f); k++ }
        return a or 0xFF000000.toInt()
    }
    private fun red(s: NotifArt6.St) = acc(s, 0xFFE53935.toInt())

    fun bg(g: G2, w: Float, h: Float, s: NotifArt6.St) {
        NotifArt6.bg(g, w, h, s)
    }

    private fun sz(s: NotifArt6.St, base: Float, min: Float) = max(min, base * s.size)
    private fun mainSz(s: NotifArt6.St) = sz(s, 16f, 15f)
    private fun secSz(s: NotifArt6.St) = sz(s, 13.5f, 13f)

    // ------------------------------------------------------------------ header (day badge + date + accent sub + moon)
    /** v9 clean header: white rounded square with the big day number + a tinted block with two date lines. */
    fun cleanBlock(g: G2, w: Float, s: NotifArt6.St, d: Data, y0: Float, bh: Float): Float {
        val pad = 12f; val sq = bh
        val dark = lum(baseBg(s)) < .25
        val sqBg = if (dark) -1 else C.mix(-1, acc(s), .06f)
        val x0 = w - pad - sq
        g.shadowRRect(x0, y0, sq, sq, 12f, 6f, 0x22000000, 1f)
        g.rrect(x0, y0, sq, sq, 12f, sqBg)
        val dc = if (d.holiday) 0xFFD32F2F.toInt() else C.mix(s.accent or 0xFF000000.toInt(), 0xFF000000.toInt(), .25f)
        var ds = sq * .62f; while (ds > 14f && g.textWidth(d.day, ds, 2) > sq - 10f) ds -= 1f
        g.text(d.day, x0 + sq / 2, y0 + sq / 2 + 1f, ds, dc, 0, 2)
        val bx = pad; val bw = x0 - 10f - pad
        g.rrect(bx, y0, bw, sq, 12f, if (dark) C.a(-1, .14f) else C.a(acc(s), .10f))
        val wd = d.title.substringBefore(" · ").trim(); val rest = d.title.substringAfter(" · ", "").trim()
        val l1 = if (rest.isNotEmpty()) "$wd ${d.day} $rest" else d.title
        val parts = d.sub.split(" · ").map { it.trim() }.filter { it.isNotEmpty() }
        val l2 = if (parts.size >= 2) parts.reversed().joinToString(" · ") else d.sub
        g.setFit(bx + 6f, bx + bw - 6f)
        val m = mainSz(s); val sc = secSz(s)
        g.text(l1, bx + bw / 2, y0 + sq * .34f, m + 1f, if (d.holiday) red(s) else fg(s), 0, 2)
        g.text(l2, bx + bw / 2, y0 + sq * .72f, sc, fg2(s), 0, 1)
        g.setFit(Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY)
        return y0 + sq + 8f
    }
    private fun header(g: G2, w: Float, s: NotifArt6.St, d: Data, y0: Float, compact: Boolean): Float {
        val k = s.size; val pad = 14f
        if (layout == CLEAN) return cleanBlock(g, w, s, d, y0 + 2f, if (compact) 52f else 58f)
        if (layout == 1) {   // minimal: no badge, no moon — two clean lines
            g.setFit(pad, w - pad)
            g.text("${d.day} · ${d.title}", w - pad, y0 + mainSz(s) * .8f, mainSz(s), if (d.holiday) red(s) else fg(s), 1, 2)
            g.text(d.sub, w - pad, y0 + mainSz(s) * 1.9f + 2f, secSz(s), acc(s), 1, 1)
            g.setFit(Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY)
            return y0 + mainSz(s) * 1.9f + secSz(s) + 6f
        }
        if (layout == 2 && !compact) {   // big date hero
            val dayC = if (d.holiday) red(s) else acc(s); val big = 64f * k.coerceAtMost(1.25f)
            g.glowText(d.day, w - pad - big * .45f, y0 + big * .55f, big, dayC, C.a(dayC, .45f), 10f, 0, 2)
            val r = w - pad - big - 10f
            g.setFit(pad + 50f, r)
            g.text(d.title, r, y0 + big * .32f, mainSz(s) + 2f, if (d.holiday) red(s) else fg(s), 1, 2)
            g.text(d.sub, r, y0 + big * .32f + mainSz(s) * 1.4f, secSz(s), acc(s), 1, 1)
            g.setFit(Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY)
            g.planet("tex/moon.webp", pad + 20f, y0 + big * .5f, 20f, if (d.waxing) 0f else 180f, d.moonIllum)
            return y0 + big + 8f
        }
        if (layout == 4 && !compact) {   // astro: big moon with illumination ring
            val mr = 30f * k.coerceAtMost(1.25f); val cx = pad + mr + 6f; val cy = y0 + mr + 6f
            g.strokeCircle(cx, cy, mr + 6f, 2f, C.a(fg2(s), .25f))
            g.strokeArc(cx, cy, mr + 6f, -90f, 360f * d.moonIllum, 2.6f, acc(s))
            g.planet("tex/moon.webp", cx, cy, mr, if (d.waxing) 0f else 180f, d.moonIllum)
            val r = w - pad
            g.setFit(cx + mr + 14f, r)
            g.text("${d.day} · ${d.title}", r, y0 + 18f, mainSz(s), if (d.holiday) red(s) else fg(s), 1, 2)
            g.text(d.sub, r, y0 + 18f + mainSz(s) * 1.3f, secSz(s), acc(s), 1, 1)
            g.text("روشنایی ماه ${Fa.d((d.moonIllum * 100).roundToInt())}٪ · ${if (d.waxing) "رو به افزایش" else "رو به کاهش"}", r, y0 + 18f + mainSz(s) * 1.3f + secSz(s) * 1.5f, secSz(s), fg2(s), 1, 0)
            g.setFit(Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY)
            return y0 + mr * 2 + 16f
        }
        val dayC = if (d.holiday) red(s) else acc(s)
        val badge = (if (compact) 40f else 46f) * k.coerceAtMost(1.3f)
        // day number once, as the big badge on the right (RTL)
        g.text(d.day, w - pad - badge / 2, y0 + badge / 2 + 2f, badge * .6f, dayC, 0, 1)
        // moon with the real phase on the left
        val mr = (if (compact) 15f else 19f) * k.coerceAtMost(1.3f)
        g.circle(pad + mr, y0 + badge / 2, mr + 1.5f, 0x33000000)
        g.planet("tex/moon.webp", pad + mr, y0 + badge / 2, mr, if (d.waxing) 0f else 180f, d.moonIllum)
        val l = pad + mr * 2 + 10f; val r = w - pad - badge - 8f
        g.setFit(l, r)
        g.text(d.title, r, y0 + badge * .3f, mainSz(s), if (d.holiday) red(s) else fg(s), 1, 1)
        g.text(d.sub, r, y0 + badge * .3f + mainSz(s) * 1.4f, secSz(s), fg2(s), 1, 0)
        g.setFit(Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY)
        return y0 + badge + 6f
    }

    fun collapsed(g: G2, w: Float, h: Float, s: NotifArt6.St, d: Data, line: String) {
        bg(g, w, h, s)
        if (layout == CLEAN) { cleanBlock(g, w, s, d, (h - 52f) / 2, 52f); return }
        val hy = header(g, w, s, d.let { Data(it.day, it.title, line.ifEmpty { it.sub }, it.holiday, it.moonIllum, it.waxing) }, (h - 46f * s.size.coerceAtMost(1.3f)) / 2 - 2f, true)
        if (hy > h + 4f) Unit
    }

    // ------------------------------------------------------------------ sections
    /** v9 spacing standard: balanced grid (≤5 → one row, 6 → 3×2, 7–8 → 4×2), Persian line height ≥1.35, label above time with ≥4 dp gap. */
    private fun perRow(n: Int) = when { n <= 5 -> n.coerceAtLeast(1); n == 6 -> 3; n <= 8 -> 4; else -> 5 }
    private fun prayerRows(n: Int) = (n + perRow(n) - 1) / perRow(n)
    private fun lblSz(s: NotifArt6.St) = secSz(s) * .92f
    private fun timeSz(s: NotifArt6.St) = mainSz(s) - .5f
    private fun rowH(s: NotifArt6.St) = lblSz(s) * 1.35f + 4f + timeSz(s) * 1.35f + 10f
    private fun prayerH(s: NotifArt6.St, n: Int) = if (layout == 3) secSz(s) * 2 + 58f else secSz(s) * 1.6f + 14f + prayerRows(n) * rowH(s) + 4f
    private fun chipsH(g: G2?, s: NotifArt6.St, d: Data, w: Float): Float { if (d.occasions.isEmpty()) return 0f; return chipLayout(g, s, d, w).let { (it.maxOfOrNull { b -> b[1] } ?: 0f) + secSz(s) + 16f + 6f } }
    private fun lineH(s: NotifArt6.St) = secSz(s) * 1.75f

    private fun chipLayout(g: G2?, s: NotifArt6.St, d: Data, w: Float): List<FloatArray> {
        val out = ArrayList<FloatArray>(); var x = w - 14f; var y = 0f; val ch = secSz(s) + 14f
        for ((t, _) in d.occasions) { val cw = (g?.textWidth(t, secSz(s), 1) ?: t.length * 7f) + 22f
            if (x - cw < 14f && x < w - 14f) { x = w - 14f; y += ch + 6f; if (y > ch + 6f) break }
            out += floatArrayOf(x - cw, y, cw); x -= cw + 6f }
        return out
    }

    /** Sections that fit into [maxH] in the user's order. */
    fun headerH(s: NotifArt6.St): Float { val k = s.size.coerceAtMost(1.3f)
        return when (layout) { 6 -> 68f; 1 -> mainSz(s) * 1.9f + secSz(s) + 6f; 2 -> 64f * s.size.coerceAtMost(1.25f) + 8f; 4 -> 60f * s.size.coerceAtMost(1.25f) + 16f; 5 -> 40f * k + 6f; else -> 46f * k + 6f } }
    fun plan(g: G2?, w: Float, s: NotifArt6.St, d: Data, maxH: Float = EXPANDED_MAX): Pair<List<String>, Float> {
        var h = 6f + headerH(s)
        val take = ArrayList<String>()
        for (id in d.order) { if (id !in d.on) continue
            val need = when (id) {
                "prayer" -> if (d.prayers.isEmpty()) 0f else prayerH(s, d.prayers.size)
                "occasions" -> chipsH(g, s, d, w)
                else -> if (d.lines[id].isNullOrEmpty()) 0f else lineH(s) }
            if (need <= 0f) continue
            if (h + need + 8f > maxH) continue
            take += id; h += need }
        return take to (h + 8f)
    }

    fun expanded(g: G2, w: Float, h: Float, s: NotifArt6.St, d: Data) {
        bg(g, w, h, s)
        val (ids, _) = plan(g, w, s, d, h)
        var y = header(g, w, s, d, 6f, layout == 5)
        val pad = 14f
        for (id in ids) when (id) {
            "prayer" -> y = prayers(g, w, s, d, y)
            "occasions" -> { val boxes = chipLayout(g, s, d, w); val ch = secSz(s) + 14f
                g.line(pad, y + 2f, w - pad, y + 2f, 1f, C.a(fg2(s), .18f)); y += 8f
                for ((i, b) in boxes.withIndex()) { val hol = d.occasions[i].second; val c = if (hol) red(s) else acc(s)
                    g.rrect(b[0], y + b[1], b[2], ch, ch / 2, C.a(c, .14f)); g.strokeRRect(b[0] + .5f, y + b[1] + .5f, b[2] - 1, ch - 1, ch / 2, 1f, C.a(c, .55f))
                    g.text(d.occasions[i].first, b[0] + b[2] / 2, y + b[1] + ch / 2, secSz(s), fg(s), 0, 1) }
                y += (boxes.maxOfOrNull { it[1] } ?: 0f) + ch + 8f }
            else -> { val t = d.lines[id] ?: ""
                val c = when (id) { "moon" -> if (t.contains("قمر در عقرب") && !t.contains("بعدی")) red(s) else acc(s); "saad" -> acc(s, 0xFF43A047.toInt()); "weather" -> acc(s, 0xFF1E88E5.toInt()); "currency" -> acc(s, 0xFFF9A825.toInt()); else -> acc(s) }
                g.circle(w - pad - 4f, y + lineH(s) / 2, 2.5f, C.a(c, .7f))
                g.setFit(pad, w - pad - 14f); g.text(t, w - pad - 14f, y + lineH(s) / 2, secSz(s), fg2(s), 1, 0); g.setFit(Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY)
                y += lineH(s) }
        }
    }

    /** Prayer times: ≤ 5 columns per row, next one highlighted, countdown + progress bar between the previous and next time. */
    private fun timeline(g: G2, w: Float, s: NotifArt6.St, d: Data, y0: Float): Float {
        val pad = 22f; val ps = d.prayers; if (ps.size < 2) return y0
        val ni = target(d)?.let { ps.indexOf(it) } ?: -1; val t0 = ps.first().ms; val t1 = ps.last().ms
        val ly = y0 + secSz(s) + 14f
        // equal spacing per prayer (times close together never collide); "now" interpolated between neighbours
        val n = ps.size; fun Xi(i: Int) = w - pad - (w - pad * 2) * i / (n - 1).toFloat()
        fun X(t: Long): Float { if (t <= t0) return Xi(0); if (t >= t1) return Xi(n - 1)
            val j = ps.indexOfLast { it.ms <= t }.coerceIn(0, n - 2); val f = (t - ps[j].ms).toFloat() / (ps[j + 1].ms - ps[j].ms).coerceAtLeast(1)
            return Xi(j) + (Xi(j + 1) - Xi(j)) * f }
        g.rrect(pad, ly - 2.5f, w - pad * 2, 5f, 2.5f, C.a(fg2(s), .22f))
        val nx = X(d.now); if (d.now in t0..t1) g.rrect(nx, ly - 2.5f, w - pad - nx, 5f, 2.5f, acc(s))
        for ((i, p) in ps.withIndex()) { val x = Xi(i); val hot = i == ni; val up = i % 2 == 0
            g.circle(x, ly, if (hot) 6f else 4f, if (hot) acc(s) else fg2(s))
            val ty = if (up) ly - 12f else ly + 14f
            // v12: labels are clamped inside the card (edge labels were clipped: «نیمه‌شب», «صبح»)
            fun cx(t: String, sz: Float, wt: Int) = x.coerceIn(g.textWidth(t, sz, wt) / 2 + 6f, w - g.textWidth(t, sz, wt) / 2 - 6f)
            g.text(p.label, cx(p.label, secSz(s) - .5f, if (hot) 2 else 0), ty - (if (up) secSz(s) * .9f else 0f), secSz(s) - .5f, if (hot) acc(s) else fg2(s), 0, if (hot) 2 else 0)
            g.text(p.time, cx(p.time, secSz(s), 2), ty + (if (up) 0f else secSz(s) * 1.05f), secSz(s), if (hot) acc(s) else fg(s), 0, 2) }
        if (d.now in t0..t1) g.circle(nx, ly, 3f, -1)
        return y0 + secSz(s) * 2 + 54f
    }
    private fun prayers(g: G2, w: Float, s: NotifArt6.St, d: Data, y0: Float): Float {
        if (layout == 3) return timeline(g, w, s, d, y0 + 4f)
        val pad = 14f; val ps = d.prayers; var y = y0
        g.line(pad, y + 2f, w - pad, y + 2f, 1f, C.a(fg2(s), .18f)); y += 6f
        val nextP = target(d); val ni = if (nextP == null) -1 else ps.indexOf(nextP)
        val prevMs = if (ni > 0) ps[ni - 1].ms else if (nextP != null && ni < 0) ps.lastOrNull { it.ms <= d.now }?.ms else null
        val head = if (nextP != null) countdown(nextP, d.now) else "اوقات شرعی امروز"
        val hy = y + secSz(s) * .8f
        // v12.0.3: the headline gets the whole width (it wraps the place name away instead of being crossed by the bar) and the
        // progress bar sits on its OWN line below it — never on top of the text.
        val full = head + if (d.place.isNotEmpty()) "، به افق ${d.place}" else ""
        val headTxt = if (g.textWidth(full, secSz(s), 0) <= w - pad * 2) full else head
        g.textFit(headTxt, w - pad, hy, w - pad * 2, secSz(s), C.a(fg2(s), .95f), 1, 0)
        val by = hy + secSz(s) * .62f + 5f
        if (nextP != null && prevMs != null && nextP.ms > prevMs) { val f = ((d.now - prevMs).toFloat() / (nextP.ms - prevMs)).coerceIn(0f, 1f)
            val bw = w - pad * 2; g.rrect(pad, by, bw, 3.5f, 1.75f, C.a(fg2(s), .18f)); g.rrect(pad + bw * (1 - f), by, bw * f, 3.5f, 1.75f, acc(s)) }
        y += secSz(s) * 1.6f + 14f
        val per = perRow(ps.size); val rh = rowH(s); val cw = (w - pad * 2) / per
        for ((i, p) in ps.withIndex()) {
            val r = i / per; val c = i % per; val inRow = minOf(per, ps.size - r * per)
            val off = (per - inRow) * cw / 2   // centre an incomplete last row
            val cx = w - pad - off - cw * c - cw / 2; val ry = y + r * rh
            val hot = i == ni
            if (hot) g.rrect(cx - cw / 2 + 3f, ry + 1f, cw - 6f, rh - 6f, 12f, C.a(acc(s), .12f))
            g.setFit(cx - cw / 2 + 3f, cx + cw / 2 - 3f)
            val ly = ry + 5f + lblSz(s) * .68f
            g.text(p.label, cx, ly, lblSz(s), if (hot) acc(s) else C.a(fg2(s), .9f), 0, 0)
            g.text(p.time, cx, ly + lblSz(s) * .68f + 4f + timeSz(s) * .68f, timeSz(s), if (hot) acc(s) else fg(s), 0, 1)
            g.setFit(Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY)
        }
        return y + prayerRows(ps.size) * rh + 2f
    }
}
