package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.cal.*
import ir.nojum.calendar.gfx.ui.*

/** prayer: prayer times for the chosen place with method selection, month table, qibla link. */
object PrayerPage : FPage() {
    var dayOff = 0
    private var app: NojumApp? by Weak()   // review M6: weak (no Activity leak)
    private val SHORT = mapOf(PrayerMethod.TEHRAN to "ژئوفیزیک تهران", PrayerMethod.JAFARI to "لوا، قم", PrayerMethod.MWL to "رابطة العالم", PrayerMethod.ISNA to "ISNA",
        PrayerMethod.EGYPT to "مصر", PrayerMethod.MAKKAH to "ام‌القری", PrayerMethod.KARACHI to "کراچی")

    private var methodIdx: Int get() = app?.s?.kv?.int("prayer.method", 0) ?: 0; set(v) { app?.s?.kv?.put("prayer.method", v) }
    // review 3-M5: one key for the Asr school (prayer.asr, 4 = Hanafi); prayer.hanafi is kept in step for older readers
    private var hanafi: Boolean get() = kv()?.let { it.int("prayer.asr", if (it.bool("prayer.hanafi", false)) 4 else 0) == 4 } ?: false
        set(v) { kv()?.let { it.put("prayer.asr", if (v) 4 else 0); it.put("prayer.hanafi", v) } }
    private fun kv(): ir.nojum.calendar.gfx.ui.KV? = app?.s?.kv ?: Settings.last?.kv

    /** review 3-H3: the prayer page, the adhan page and «اوقات دو شهر» use exactly the settings of home, notification and alarms
     *  (method, Asr school, Fajr/Isha angles, imsak, high-latitude rule, midnight rule, rounding) — one source, PrayerPrefs. */
    fun settings(): PrayerSettings = kv()?.let { PrayerPrefs.settings(it) } ?: PrayerSettings(PrayerMethod.TEHRAN, AsrRule.STANDARD)

    override fun onOpen(app: NojumApp) { this.app = app; PlaceStore.init(app.s) }
    /** review 3-H3: a change here reaches home, notification and the adhan alarms at once (shared engine + re-plan). */
    private fun applyShared(app: NojumApp) { try { ir.nojum.calendar.gfx.data.Real.setPrayer(PrayerPrefs.settings(app.s.kv)) } catch (_: Throwable) {}; app.host.rescheduleAlerts(); refresh() }

    override fun content(app: NojumApp): List<Node> {
        this.app = app
        val c = PlaceStore.current; val z = FT.zone(); val s = settings()
        val jdn = FT.todayJdn() + dayOff
        val day = PrayerCalc.compute(jdn, c.lat, c.lon, c.elev, z, s)
        val out = ArrayList<Node>()
        // v13 (f5): Material 3 Expressive prayer page — countdown ring, rows with adhan bells, qibla compass; the classic tiles /
        // list views stay available under «نمای کلاسیک»
        if (Theme.clean) {
            out += placeChip(app, c.name)
            if (dayOff == 0) out += ring(day)
            out += FW.stepper(FT.jLong(jdn), "به افق ${c.name}", { dayOff--; refresh() }, { dayOff++; refresh() })
            out += rows(app, day)
            out += qiblaTile(app, c.lat, c.lon)
            val view = app.s.kv.int("prayer.view", -1)
            out += SelChips(listOf("نمای کلاسیک: کارت‌ها", "نمای کلاسیک: فهرست"), view) { app.s.kv.put("prayer.view", if (it == view) -1 else it); refresh() }
            if (view == 0) out += timesCard(day, jdn) else if (view == 1) out += timesList(day)
        } else {
        out += FW.stepper(FT.jLong(jdn), "به افق ${c.name}", { dayOff--; refresh() }, { dayOff++; refresh() })
        // v12.0.4 view modes: «کارت‌ها» (3-column tiles + countdown) · «فهرست» (one row per time with how long ago / how long left)
        val view = app.s.kv.int("prayer.view", 0).coerceIn(0, 1)
        out += SelChips(listOf("کارت‌ها", "فهرست"), view) { app.s.kv.put("prayer.view", it); refresh() }
        out += if (view == 0) timesCard(day, jdn) else timesList(day)
        }
        out += FW.card(FW.title("روش محاسبه", s.method.titleFa),
            SelChips(PrayerMethod.values().map { SHORT[it] ?: it.titleFa }, methodIdx) { methodIdx = it; applyShared(app) },
            SelChips(listOf("عصر: شافعی، جعفری", "عصر: حنفی"), if (hanafi) 1 else 0, Theme.accent2) { hanafi = it == 1; applyShared(app) },
            FW.note("زاویه‌ها: صبح ${FT.num(s.method.fajrAngle, 1)}°" + (if (!s.method.ishaAngle.isNaN()) " · عشاء ${FT.num(s.method.ishaAngle, 1)}°" else "") +
                (if (!s.method.maghribAngle.isNaN()) " · مغرب ${FT.num(s.method.maghribAngle, 1)}°" else " · مغرب = غروب"), 1))
        out += monthTable(jdn)
        out += FW.pills(listOf("قبله‌نما" to { Feat.openFeature(app, "qibla") }, "تغییر مکان" to { Feat.openFeature(app, "places") }, "امروز" to { dayOff = 0; refresh() }))
        out += FW.attribution("روش پیش‌فرض با جدول‌های رسمی مؤسسه ژئوفیزیک دانشگاه تهران هم‌خوان است (گردکردن به دقیقه).")
        return out
    }

    private val ORDER = listOf(PrayerTime.IMSAK, PrayerTime.FAJR, PrayerTime.SUNRISE, PrayerTime.DHUHR, PrayerTime.ASR, PrayerTime.SUNSET, PrayerTime.MAGHRIB, PrayerTime.ISHA, PrayerTime.MIDNIGHT)
    private fun adhanOn(app: NojumApp, p: PrayerTime) = app.s.kv.bool("adhan.on.${p.name}", p == PrayerTime.FAJR || p == PrayerTime.DHUHR || p == PrayerTime.MAGHRIB)

    private fun placeChip(app: NojumApp, name: String): Node = Tile(52f, { Theme.BG }, { Feat.openFeature(app, "places") }) { g, w, h -> val m = M3.c
        g.exact { e -> val cw = minOf(w * .6f, e.textWidth(name, M3.T.LABEL_L, 1) + 52f)
            e.rrect(w - cw, 6f, cw, 40f, 20f, m.surfaceContainerHigh); Icons.draw(e, "pin", w - 22f, 26f, 19f, m.primary, 2f)
            e.textFit(name, w - 38f, 26f, cw - 48f, M3.T.LABEL_L, m.onSurface, 1, 1)
            e.text("اوقات شرعی امروز", 4f, 26f, M3.T.LABEL_L, m.onSurfaceVariant, -1, 1) } }

    /** Countdown ring: progress from the previous time to the next one, 60 ticks, the remaining time in the middle. */
    private fun ring(day: PrayerDay): Node = Tile(300f) { g, w, h ->
        val m = M3.c; val now = Feat.now
        val times = ORDER.mapNotNull { p -> day.epochMillis[p]?.let { p to it } }
        val nx = times.firstOrNull { it.second > now }
        val pv = times.lastOrNull { it.second <= now }
        g.exact { e ->
            val cx = w / 2; val cy = h / 2; val r = minOf(w, h) * .40f
            for (i in 0 until 60) { val a = Math.toRadians(i * 6.0).toFloat(); val l = if (i % 5 == 0) 9f else 4f
                e.line(cx + kotlin.math.cos(a) * (r - 18f), cy + kotlin.math.sin(a) * (r - 18f), cx + kotlin.math.cos(a) * (r - 18f - l), cy + kotlin.math.sin(a) * (r - 18f - l), if (i % 5 == 0) 2f else 1.2f, C.a(m.outline, if (i % 5 == 0) .7f else .35f)) }
            e.strokeArc(cx, cy, r, 0f, 360f, 14f, m.secondaryContainer, false)
            if (nx == null) { e.text("همه‌ی اوقات امروز گذشته است", cx, cy, M3.T.TITLE_S, m.onSurfaceVariant, 0, 1); return@exact }
            val start = pv?.second ?: (nx.second - 6 * 3_600_000L)
            val f = ((now - start).toFloat() / (nx.second - start)).coerceIn(0f, 1f)
            e.strokeArc(cx, cy, r, -90f, 360f * f, 14f, m.primary, true)
            val sec = (nx.second - now) / 1000; val mnt = (sec + 59) / 60
            val cd = if (DateFmt.sec) "${Fa.d((sec / 3600).toInt())}:${Fa.two((sec % 3600 / 60).toInt())}:${Fa.two((sec % 60).toInt())}" else "${Fa.d((mnt / 60).toInt())}:${Fa.two((mnt % 60).toInt())}"
            e.textFit("تا ${nx.first.titleFa}", cx, cy - 46f, r * 1.5f, M3.T.TITLE_M, m.onSurface, 0, 2)
            e.textFit(cd, cx, cy + 4f, r * 1.5f, M3.T.DISPLAY_M, m.primary, 0, 2)
            // v13.1.7: the caption sits inside the tick ring — its width is the chord of the inner tick radius at the caption's
            // lower edge (it ran over the ticks at 1.3×); a caption that still does not fit falls back to «مانده»
            val inner = r - 18f - 9f - 4f; val dy = 50f + M3.T.BODY_M * Theme.fontScale * .7f
            val chord = 2f * kotlin.math.sqrt((inner * inner - dy * dy).coerceAtLeast(0f))
            val cap = if (mnt >= 60) "ساعت و دقیقه مانده" else "دقیقه مانده"
            e.textFit(if (e.textWidth(cap, M3.T.BODY_M * .7f, 1) <= chord) cap else "مانده", cx, cy + 50f, chord, M3.T.BODY_M, m.onSurfaceVariant, 0, 1, .7f)
        }
        if (DateFmt.sec) Ui.second()
    }

    /** One row per time: icon, name, time, «x minutes left», and the adhan bell (adhan.on.<TIME>, same switch as اذان‌گو). */
    private fun rows(app: NojumApp, day: PrayerDay): Node {
        val now = Feat.now; val next = if (dayOff == 0) ORDER.firstOrNull { (day.epochMillis[it] ?: Long.MIN_VALUE) > now } else null
        val rh = 54f
        val n = Custom(40f + ORDER.size * (rh + 4f)) { g, w, h -> val m = M3.c
            g.exact { e ->
                e.text("وقت", w - 16f, 18f, M3.T.LABEL_L, m.onSurfaceVariant, 1, 1); e.text("ساعت", w * .42f, 18f, M3.T.LABEL_L, m.onSurfaceVariant, 0, 1); e.text("اذان", 30f, 18f, M3.T.LABEL_L, m.onSurfaceVariant, 0, 1)
                for ((i, p) in ORDER.withIndex()) { val y = 40f + i * (rh + 4f); val hot = p == next
                    e.rrect(0f, y, w, rh, if (hot) M3.R.L else M3.R.M, if (hot) m.primaryContainer else if (i % 2 == 0) m.surfaceContainerHigh else m.surfaceContainerLow)
                    val tc = if (hot) m.onPrimaryContainer else m.onSurface
                    val night = p == PrayerTime.ISHA || p == PrayerTime.MIDNIGHT || p == PrayerTime.IMSAK
                    if (night) Icons.draw(e, "moon", w * .58f, y + rh / 2, 18f, if (hot) tc else m.onSurfaceVariant, 1.8f)
                    else { val sc = 0xFFF0A020.toInt(); e.circle(w * .58f, y + rh / 2 + 2f, 5f, sc); e.line(w * .58f - 10f, y + rh / 2 + 7f, w * .58f + 10f, y + rh / 2 + 7f, 1.6f, sc) }
                    e.textFit(p.titleFa, w - 16f, y + rh / 2, w - 16f - (w * .58f + 16f), M3.T.TITLE_S, tc, 1, if (hot) 2 else 1, .7f)   // v13.1.7: stops before the icon
                    val mm = day.minutes[p]; e.text(if (mm == null) "—" else Fa.time((mm / 60) % 24, mm % 60), w * .42f, y + rh / 2 - (if (hot) 7f else 0f), M3.T.TITLE_M, if (hot) m.onPrimaryContainer else m.onSurface, 0, 2)
                    if (hot) { val ms = day.epochMillis[p] ?: now; val left = ((ms - now) / 60_000L).toInt()
                        run { val lg = "${if (left >= 60) "${Fa.d(left / 60)} ساعت و " else ""}${Fa.d(left % 60)} دقیقه دیگر"   // v13.1.7: compact «۱:۴۹ دیگر» instead of a sub-9 dp line
                            val cd = if (e.textWidth(lg, M3.T.LABEL_S * .74f, 0) <= w * .3f) lg else "${Fa.d(left / 60)}:${Fa.two(left % 60)} دیگر"
                            e.textFit(cd, w * .42f, y + rh / 2 + 13f, w * .3f, M3.T.LABEL_S, m.onPrimaryContainer, 0, 0) } }
                    val on = adhanOn(app, p)
                    if (on) e.circle(30f, y + rh / 2, 17f, if (hot) m.primary else m.secondaryContainer)
                    Bell.draw(e, 30f, y + rh / 2, 18f, if (on) (if (hot) m.onPrimary else m.onSecondaryContainer) else C.a(m.onSurfaceVariant, .55f), on) }
            }
        }
        n.onTapAt = { x, y -> val i = ((y - 40f) / (rh + 4f)).toInt()
            if (y > 40f && i in ORDER.indices && x < 64f) { val p = ORDER[i]; app.s.kv.put("adhan.on.${p.name}", !adhanOn(app, p)); Ui.haptic()
                if (!app.s.prayerAlerts && !adhanOn(app, p).not()) { app.s.prayerAlerts = true; app.host.requestNotificationPermission() }
                app.host.rescheduleAlerts(); refresh() }
            else if (y > 40f) Feat.openFeature(app, "adhan") }
        return cleanCard(n, 12f)
    }

    /** Qibla: compass rose with the great-circle bearing to the Kaaba (from true north); opens the live qibla page. */
    private fun qiblaTile(app: NojumApp, lat: Double, lon: Double): Node {
        val k1 = Math.toRadians(21.4225); val l1 = Math.toRadians(39.8262); val p = Math.toRadians(lat); val dl = l1 - Math.toRadians(lon)
        val brg = ((Math.toDegrees(kotlin.math.atan2(kotlin.math.sin(dl), kotlin.math.cos(p) * kotlin.math.tan(k1) - kotlin.math.sin(p) * kotlin.math.cos(dl))) + 360) % 360).toFloat()
        return Tile(132f, onTap = { Feat.openFeature(app, "qibla") }) { g, w, h -> val m = M3.c
            g.exact { e ->
                val cx = 74f; val cy = h / 2; val r = 48f
                e.circle(cx, cy, r, m.surfaceContainerHigh); e.strokeCircle(cx, cy, r, 2f, m.outlineVariant)
                for (i in 0 until 4) { val a = Math.toRadians(i * 90.0 - 90).toFloat(); e.line(cx + kotlin.math.cos(a) * (r - 4f), cy + kotlin.math.sin(a) * (r - 4f), cx + kotlin.math.cos(a) * (r - 11f), cy + kotlin.math.sin(a) * (r - 11f), 2f, m.outline) }
                e.text("ش", cx, cy - r + 18f, M3.T.LABEL_S, m.onSurfaceVariant, 0, 1)
                e.save(); e.translate(cx, cy); e.rotate(brg)
                val arrow = Path2().moveTo(0f, -r + 14f).lineTo(11f, 12f).lineTo(0f, 5f).lineTo(-11f, 12f).close(); e.fillPath(arrow, m.primary)
                e.restore(); e.circle(cx, cy, 4f, m.onSurface)
                e.textFit("قبله", w - 18f, 40f, w - 160f, M3.T.TITLE_M, m.onSurface, 1, 2)
                e.textFit("${Fa.d(brg.toInt())}° از شمال جغرافیایی", w - 18f, 70f, w - 160f, M3.T.BODY_M, m.onSurfaceVariant, 1, 1)
                e.textFit("لمس برای قبله‌نمای زنده", w - 18f, 98f, w - 160f, M3.T.LABEL_M, m.primary, 1, 1)
            }
        }
    }

    private fun timesList(day: PrayerDay): Node {
        val order = listOf(PrayerTime.IMSAK, PrayerTime.FAJR, PrayerTime.SUNRISE, PrayerTime.DHUHR, PrayerTime.ASR, PrayerTime.SUNSET, PrayerTime.MAGHRIB, PrayerTime.ISHA, PrayerTime.MIDNIGHT)
        val now = Feat.now; val next = if (dayOff == 0) order.firstOrNull { (day.epochMillis[it] ?: Long.MIN_VALUE) > now } else null
        fun rel(ms: Long?): String { if (ms == null || dayOff != 0) return ""; val m = ((ms - now) / 60_000L).toInt()
            return when { m > 0 -> "${if (m >= 60) "${Fa.d(m / 60)} ساعت و " else ""}${Fa.d(m % 60)} دقیقه دیگر"; m == 0 -> "اکنون"; else -> "گذشته" } }
        return FW.card(order.map { p -> val mm = day.minutes[p]; val hot = p == next
            Custom(46f) { g, w, h ->
                if (hot) g.rrect(0f, 3f, w, h - 6f, 12f, C.a(Theme.accent, .16f))
                val t = if (mm == null) "—" else Fa.time((mm / 60) % 24, mm % 60)
                g.text(p.titleFa, w - 12f, h / 2, 14f, if (hot) Theme.accent else Theme.TEXT, 1, 2)
                g.text(t, 12f, h / 2, 16f, if (hot) Theme.accent else Theme.TEXT, -1, 2)
                val r = rel(day.epochMillis[p]); if (r.isNotEmpty()) { val tw = g.textWidth(t, 16f, 2); val nw = g.textWidth(p.titleFa, 14f, 2)
                    g.textFit(r, 12f + tw + 14f, h / 2, w - tw - nw - 52f, 11.5f, if (hot) Theme.accent else Theme.TEXT3, -1, 0, .8f) } } as Node }, gap = 0f)
    }

    private fun timesCard(day: PrayerDay, jdn: Int): Node {
        val order = listOf(PrayerTime.IMSAK, PrayerTime.FAJR, PrayerTime.SUNRISE, PrayerTime.DHUHR, PrayerTime.ASR, PrayerTime.SUNSET, PrayerTime.MAGHRIB, PrayerTime.ISHA, PrayerTime.MIDNIGHT)
        val now = Feat.now
        val next = order.firstOrNull { (day.epochMillis[it] ?: Long.MIN_VALUE) > now }
        return GlassCard(Custom(330f) { g, w, h ->
            val z = FT.zone()
            if (next != null && dayOff == 0) {
                val t = day.epochMillis[next]!!
                g.radial(w / 2, 34f, 140f, intArrayOf(C.a(Theme.accent, .25f), C.a(Theme.accent, 0f)))
                g.text("تا ${next.titleFa}", w / 2, 14f, 13f, Theme.TEXT2, 0, 1)
                val sec = (t - now) / 1000
                // v12.0.4: seconds only when «نمایش ثانیه › درون برنامه» is on (otherwise HH:MM, rounded up to the minute)
                val cd = if (DateFmt.sec) "${Fa.two((sec / 3600).toInt())}:${Fa.two((sec % 3600 / 60).toInt())}:${Fa.two((sec % 60).toInt())}" else { val mnt = (sec + 59) / 60; "${Fa.two((mnt / 60).toInt())}:${Fa.two((mnt % 60).toInt())}" }
                g.glowText(cd, w / 2, 46f, 30f, Theme.accent, C.a(Theme.accent, .6f), 12f, 0, 2)
                Ui.ambient()
            } else {
                g.text(if (dayOff == 0) "همه‌ی اوقات امروز گذشته است" else FT.jLong(jdn), w / 2, 30f, 15f, Theme.TEXT2, 0, 1)
            }
            val cols = 3; val cw = (w - 16f) / cols; val ch = 74f; val top = 78f
            for ((i, p) in order.withIndex()) {
                val x = w - (i % cols + 1) * cw - (i % cols) * 8f; val y = top + (i / cols) * (ch + 10f)
                val hot = p == next && dayOff == 0
                val main = p == PrayerTime.FAJR || p == PrayerTime.DHUHR || p == PrayerTime.MAGHRIB
                if (hot) { g.shadowRRect(x, y, cw, ch, 16f, 14f, C.a(Theme.accent, .5f)); g.gradRRect(x, y, cw, ch, 16f, x, y, x + cw, y + ch, intArrayOf(C.a(Theme.accent, .30f), C.a(Theme.accent2, .12f))) }
                else g.rrect(x, y, cw, ch, 16f, if (main) 0x16FFFFFF else 0x0CFFFFFF)
                g.strokeRRect(x + .5f, y + .5f, cw - 1, ch - 1, 16f, 1f, if (hot) C.a(Theme.accent, .8f) else Theme.HAIRLINE)
                g.text(p.titleFa, x + cw / 2, y + 24f, 12f, if (hot) Theme.TEXT else Theme.TEXT2, 0, 1)
                val mm = day.minutes[p]
                g.text(if (mm == null) "—" else Fa.time((mm / 60) % 24, mm % 60), x + cw / 2, y + 51f, 20f, if (hot) Theme.accent else if (main) Theme.TEXT else Theme.TEXT2, 0, 2)
            }
        }, pad = 14f, glow = Theme.accent)
    }

    private fun monthTable(jdn: Int): Node {
        val c = PlaceStore.current; val z = FT.zone(); val j = Jalali.fromJdn(jdn); val today = FT.todayJdn()
        val rows = CalendarData.monthPrayerTable(j.year, j.month, c.lat, c.lon, c.elev, z, settings())
        val cols = listOf(PrayerTime.FAJR, PrayerTime.SUNRISE, PrayerTime.DHUHR, PrayerTime.ASR, PrayerTime.MAGHRIB, PrayerTime.MIDNIGHT)
        val heads = listOf("صبح", "طلوع", "ظهر", "عصر", "مغرب", "نیمه‌شب")
        val rh = 27f
        return FW.card(FW.title("جدول ماه ${Fa.months[j.month - 1]} ${Fa.d(j.year)}", "به افق ${c.name}"), Custom(rh * (rows.size + 1) + 4f) { g, w, _ ->
            val dw = 50f; val cw = (w - dw) / cols.size
            g.rrect(0f, 0f, w, rh, 10f, C.a(Theme.accent, .14f))
            g.text("روز", w - dw / 2, rh / 2, 11f, Theme.accent, 0, 1)
            for ((k, hd) in heads.withIndex()) g.text(hd, w - dw - (k + .5f) * cw, rh / 2, 11f, Theme.accent, 0, 1)
            for ((i, d) in rows.withIndex()) {
                val y = (i + 1) * rh + 2f; val isT = d.jdn == today; val isSel = d.jdn == jdn; val fri = CalMath.weekdaySat0(d.jdn) == 6
                if (isT) g.rrect(0f, y, w, rh, 9f, C.a(Theme.accent, .22f)) else if (isSel) g.rrect(0f, y, w, rh, 9f, 0x14FFFFFF) else if (i % 2 == 1) g.rect(0f, y, w, rh, 0x07FFFFFF)
                g.text("${Fa.d(i + 1)} ${Fa.weekdays[CalMath.weekdaySat0(d.jdn)].take(1)}", w - dw / 2, y + rh / 2, 11.5f, if (fri) Theme.RED else Theme.TEXT2, 0, if (isT) 2 else 0)
                for ((k, p) in cols.withIndex()) {
                    val mm = d.minutes[p]
                    g.text(if (mm == null) "—" else Fa.time((mm / 60) % 24, mm % 60), w - dw - (k + .5f) * cw, y + rh / 2, 12f, if (isT) Theme.TEXT else Theme.TEXT2, 0, if (isT) 1 else 0)
                }
            }
        }, gap = 6f)
    }
}
