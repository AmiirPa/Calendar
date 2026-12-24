package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.astro.Ayanamsa
import ir.nojum.calendar.astro.Ephemeris
import ir.nojum.calendar.astro.HouseSystem
import ir.nojum.calendar.astro.Houses
import ir.nojum.calendar.astro.Lunar
import ir.nojum.calendar.astro.MoonInScorpio
import ir.nojum.calendar.astro.Observer
import ir.nojum.calendar.astro.RiseSet
import ir.nojum.calendar.astro.ScorpioMode
import ir.nojum.calendar.astro.TimeInterval
import ir.nojum.calendar.astro.Eclipses
import ir.nojum.calendar.cal.Jalali
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.ikh.*
import java.time.ZoneId
import kotlin.math.*
import ir.nojum.calendar.astro.Body as AB

// =====================================================================================================================
//  v6 traditional astronomy / astrology pages. Every reading is labelled «تفسیر سنتی»; nothing predicts war or death.
// =====================================================================================================================

object Wheel {
    val SIGNS = listOf("حمل", "ثور", "جوزا", "سرطان", "اسد", "سنبله", "میزان", "عقرب", "قوس", "جدی", "دلو", "حوت")
    val SIGNS_EN = listOf("Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo", "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces")
    val ELEM_COL = intArrayOf(0xFFFF7A4A.toInt(), 0xFF9CCC65.toInt(), 0xFF80D8FF.toInt(), 0xFF7986CB.toInt())
    val PCOL = mapOf(Body.SUN to 0xFFFFD27A.toInt(), Body.MOON to 0xFFE8EAF6.toInt(), Body.MERCURY to 0xFFC9B9A6.toInt(), Body.VENUS to 0xFFFFF4C8.toInt(), Body.MARS to 0xFFFF7A4A.toInt(),
        Body.JUPITER to 0xFFF2D6A8.toInt(), Body.SATURN to 0xFFE8D08A.toInt(), Body.URANUS to 0xFF9FE8F0.toInt(), Body.NEPTUNE to 0xFF6F9BFF.toInt(), Body.PLUTO to 0xFFB39DDB.toInt())
    fun pt(cx: Float, cy: Float, r: Float, deg: Double): Pair<Float, Float> { val a = Math.toRadians(deg); return (cx + r * cos(a)).toFloat() to (cy - r * sin(a)).toFloat() }
    /** Zodiac ring: longitude λ is drawn at screen angle (λ − asc + 180) so the Ascendant sits at 9 o'clock (classical chart). */
    fun ring(g: G2, cx: Float, cy: Float, r1: Float, r2: Float, asc: Double, highlight: Int = -1) {
        for (s in 0 until 12) { val a0 = s * 30.0 - asc + 180; val col = ELEM_COL[s % 4]
            val hl = s == highlight
            g.strokeArc(cx, cy, (r1 + r2) / 2, (-(a0 + 30)).toFloat(), 30f, r2 - r1, C.a(col, if (hl) .55f else .16f), false)
            val (x, y) = pt(cx, cy, r1, a0); val (x2, y2) = pt(cx, cy, r2, a0); g.line(x, y, x2, y2, 1f, C.a(-1, .25f))
            val (tx, ty) = pt(cx, cy, (r1 + r2) / 2, a0 + 15); g.text(SIGNS[s], tx, ty, ((r2 - r1) * .36f).coerceIn(8f, 13f), if (hl) -1 else C.a(col, .95f), 0, 1) }
        g.strokeCircle(cx, cy, r1, 1f, C.a(-1, .3f)); g.strokeCircle(cx, cy, r2, 1f, C.a(-1, .3f))
    }
}

// ---------------------------------------------------------------------------------------------- قمر در عقرب (v6)
object Qamar6Page : FPage() {
    private var app: NojumApp? = null
    var mode = 0  // 0 tropical sign, 1 sidereal (Lahiri) sign, 2 IAU constellation
    val MODES = listOf("برجی · استوایی (حرکتی)", "برجی · نجومی (ثابت، لاهیری)", "صورت فلکی عقرب (IAU)")
    private val list = Async<List<Triple<TimeInterval?, TimeInterval?, TimeInterval?>>>()
    private fun cur(ms: Long, m: Int): TimeInterval? = try { when (m) { 0 -> MoonInScorpio.current(ms, ScorpioMode.SIGN); 1 -> MoonInScorpio.current(ms, ScorpioMode.SIGN, Ayanamsa.LAHIRI); else -> MoonInScorpio.current(ms, ScorpioMode.CONSTELLATION) } } catch (_: Exception) { null }
    private fun nxt(ms: Long, m: Int): TimeInterval? = try { when (m) { 0 -> MoonInScorpio.next(ms, ScorpioMode.SIGN); 1 -> MoonInScorpio.next(ms, ScorpioMode.SIGN, Ayanamsa.LAHIRI); else -> MoonInScorpio.next(ms, ScorpioMode.CONSTELLATION) } } catch (_: Exception) { null }
    private val stCache = java.util.concurrent.ConcurrentHashMap<Int, Pair<TimeInterval?, TimeInterval?>>(); @Volatile private var stAt = 0L; @Volatile private var stBusy = false
    /** v8: never search ephemerides on the draw thread — results come from a background job, refreshed every 60 s. */
    private fun state(m: Int): Pair<TimeInterval?, TimeInterval?> { val now = Feat.now
        if ((now - stAt > 60_000L || stCache.size < 3) && !stBusy) { stBusy = true
            Feat.bg("qamar-state") { try { val t = Feat.now; for (k in 0..2) stCache[k] = cur(t, k) to nxt(t, k); stAt = t } finally { stBusy = false; root?.invalidateAsync() } } }
        return stCache[m] ?: (null to null) }
    private val path = DoubleArray(72); private var pathAt = 0L; private var pathMode = -1; private var sunL = 0.0
    override fun onOpen(app: NojumApp) { this.app = app }
    override fun content(app: NojumApp): List<Node> {
        this.app = app
        val out = ArrayList<Node>()
        out += SelChips(MODES, mode, Theme.RED) { mode = it; refresh() }
        // wheel
        out += GlassCard(Custom(340f) { g, w, h ->
            val now = Feat.now; val cx = w / 2; val cy = h / 2; val R = min(w, h) / 2 - 8f
            if (now - pathAt > 60_000L || pathMode != mode) { pathAt = now; pathMode = mode; val ay0 = if (mode == 1) Ayanamsa.LAHIRI.degreesAt(now) else 0.0
                for (k in 0 until 72) path[k] = Zodiac.norm(Ephemeris.position(AB.MOON, now + k * 3_600_000L, false).lonDeg - ay0)
                sunL = Ephemeris.position(AB.SUN, now, false).lonDeg }
            val moon = path[0] + (if (mode == 1) Ayanamsa.LAHIRI.degreesAt(now) else 0.0); val sun = sunL
            val ay = if (mode == 1) Ayanamsa.LAHIRI.degreesAt(now) else 0.0
            val ml = Zodiac.norm(moon - ay); val sl = Zodiac.norm(sun - ay)
            g.radial(cx, cy, R, intArrayOf(0x22301848, 0x00000000))
            Wheel.ring(g, cx, cy, R - 34f, R, 0.0, 7)
            // scorpio sector glow
            g.strokeArc(cx, cy, R - 60f, -(7 * 30f + 180f + 30f), 30f, 40f, C.a(Theme.RED, .18f), false)
            // Moon path for the next 3 days
            for (k in 0 until 72) { val l = path[k]; val (x, y) = Wheel.pt(cx, cy, R - 46f, l + 180)
                g.circle(x, y, 1.6f, C.a(-1, .5f * (1 - k / 72f))) }
            val (mx, my) = Wheel.pt(cx, cy, R - 46f, ml + 180); val (sx, sy) = Wheel.pt(cx, cy, R - 70f, sl + 180)
            g.radial(sx, sy, 18f, intArrayOf(0xAAFFD27A.toInt(), 0x00FFD27A)); g.circle(sx, sy, 7f, 0xFFFFD27A.toInt())
            val mi = MoonNow.info()
            g.radial(mx, my, 22f, intArrayOf(0x66FFFFFF, 0x00FFFFFF)); g.circle(mx, my, 11f, 0xFF2A2E3A.toInt()); g.planet("tex/moon.webp", mx, my, 11f, if (mi.waxing) 0f else 180f, mi.illumination.toFloat())
            val (c, n) = state(mode); val inS = c != null
            g.glowText(if (inS) "قمر در عقرب" else "ماه در ${Wheel.SIGNS[(ml / 30).toInt()]}", cx, cy - 18f, 20f, if (inS) Theme.RED else Theme.TEXT, C.a(if (inS) Theme.RED else Theme.accent, .5f), 10f, 0, 2)
            val target = if (inS) c!!.endMs else n?.startMs
            if (target != null) { val sec = ((target - now) / 1000).coerceAtLeast(0)
                g.text((if (inS) "تا پایان " else "تا آغاز ") + "${Fa.d(sec / 86400)} روز ${Fa.two(((sec % 86400) / 3600).toInt())}:${Fa.two(((sec % 3600) / 60).toInt())}:${Fa.two((sec % 60).toInt())}", cx, cy + 12f, 14f, Theme.accent, 0, 2) }
            g.text("${FT.deg(ml % 30)} ${Wheel.SIGNS[(ml / 30).toInt()]} · ${MODES[mode].substringBefore(" ·")}", cx, cy + 38f, 11f, Theme.TEXT3, 0, 0)
            Ui.ambient()
        }, pad = 8f, glow = Theme.RED)
        // three modes side by side
        val rows = (0..2).map { m -> val (c, n) = state(m); val iv = c ?: n
            RowList.Row4(MODES[m], if (iv != null) "${FT.jShort(FT.jdnOf(iv.startMs))} ${FT.hm(iv.startMs)} ← ${FT.jShort(FT.jdnOf(iv.endMs))} ${FT.hm(iv.endMs)}" else "—",
                if (c != null) "اکنون" else "بعدی", if (c != null) Theme.RED else FW.BLUE, strong = m == mode) }
        out += FW.card(FW.title("سه روش، کنار هم", "آغاز ← پایان به وقت ${FT.zone().id}"), RowList(rows, 60f) { mode = it; refresh() })
        // 60-day timeline
        list.load("q6|${Feat.now / (6 * 3_600_000L)}", root   /* review 3-L11: recomputed every 6 h, not once per process */ = { root }) {
            val now = Feat.now; val to = now + 365L * 86_400_000L
            val a = MoonInScorpio.intervals(now - 86_400_000L, to, ScorpioMode.SIGN); val b = MoonInScorpio.intervals(now - 86_400_000L, to, ScorpioMode.SIGN, Ayanamsa.LAHIRI); val c = MoonInScorpio.intervals(now - 86_400_000L, to, ScorpioMode.CONSTELLATION)
            (0 until max(a.size, max(b.size, c.size))).map { Triple(a.getOrNull(it), b.getOrNull(it), c.getOrNull(it)) }
        }
        val l = list.data
        if (l == null) out += FW.loading("محاسبه‌ی دقیق ۱۲ ماه آینده در سه روش…")
        else {
            out += GlassCard(Custom(150f) { g, w, h ->
                val now = Feat.now; val span = 60L * 86_400_000L; fun x(t: Long) = w - (t - now).toFloat() / span * w
                for (k in 0..8) { val xx = w - k * w / 8.57f; g.line(xx, 14f, xx, h - 18f, .6f, Theme.HAIRLINE); g.text(Fa.d(k * 7), xx, h - 6f, 9.5f, Theme.TEXT3, 0, 0) }
                for ((ri, nm) in listOf("استوایی", "نجومی", "صورت فلکی").withIndex()) { val yy = 26f + ri * 36f
                    g.text(nm, w - 2f, yy - 12f, 10f, Theme.TEXT3, 1, 0); g.rrect(0f, yy - 6f, w, 14f, 7f, 0x10FFFFFF)
                    for (t in l) { val iv = when (ri) { 0 -> t.first; 1 -> t.second; else -> t.third } ?: continue
                        val x1 = x(iv.endMs).coerceIn(0f, w); val x0 = x(iv.startMs).coerceIn(0f, w); if (x0 - x1 > .5f) g.rrect(x1, yy - 6f, x0 - x1, 14f, 7f, C.a(Theme.RED, if (ri == mode) .9f else .5f)) } }
                g.line(w, 10f, w, h - 18f, 2f, Theme.accent)
            }, pad = 12f)
            out += FW.note("نوار زمانی ۶۰ روز آینده (راست = اکنون، شماره‌ها روز). فاصله‌ی روش استوایی و نجومی به‌خاطر حرکت تقدیمی اعتدالین حدود ۲۴ درجه (نزدیک ۲ روز) است.", 1)
            out += FW.card(FW.title("۱۲ ماه آینده — آغاز و پایان دقیق"), RowList(l.take(14).map { t -> val iv = when (mode) { 0 -> t.first; 1 -> t.second; else -> t.third }
                if (iv == null) RowList.Row4("—") else RowList.Row4("${FT.jLong(FT.jdnOf(iv.startMs))} · ${FT.hm(iv.startMs)}", "تا ${FT.jShort(FT.jdnOf(iv.endMs))} ${FT.hm(iv.endMs)} · ${FT.dur(iv.durationMs)}", null, Theme.RED, strong = Feat.now in iv) }, 60f))
        }
        out += FW.tradNote("قمر در عقرب در متون کهن برای کارهای مهم ناپسند شمرده شده؛ این حکم سنتی است و پایه‌ی علمی ندارد.")
        return out
    }
}

// ---------------------------------------------------------------------------------------------- ۲۴ ساعت کواکب برای هر زمان
object HourWheelPage : FPage() {
    private var app: NojumApp? = null
    var jdn = 0; var hh = -1; var mm = 0
    override fun onOpen(app: NojumApp) { this.app = app; if (jdn == 0) jdn = FT.todayJdn() }
    private fun ms(): Long { val z = FT.zone(); val t = if (hh < 0) FT.zdt(Feat.now, z).let { it.hour to it.minute } else hh to mm
        return FT.localDate(jdn).atTime(t.first, t.second).atZone(z).toInstant().toEpochMilli() }
    override fun content(app: NojumApp): List<Node> {
        this.app = app; if (jdn == 0) jdn = FT.todayJdn()
        val out = ArrayList<Node>()
        val t = ms(); val date = FT.localDate(jdn)
        val sd = SunDays.of(date); val sdY = SunDays.of(date.minusDays(1))
        val day = if (sd != null && t < sd.sunrise) sdY else sd
        val hours = try { day?.let { PlanetaryHours.hours(it) } ?: emptyList() } catch (_: Exception) { emptyList() }
        val cur = hours.firstOrNull { t >= it.start && t < it.end }
        if (hh < 0 && jdn == FT.todayJdn()) expireAt(cur?.end ?: (Feat.now + 60_000L))   // review 3-L16: «اکنون» follows the clock
        out += Row(listOf(FW.field("تاریخ (هر سالی، گذشته یا آینده)", FT.jLong(jdn)) { val j = Jalali.fromJdn(jdn); FPick.date(app, "تاریخ", 0, j.year, j.month, j.day) { y, m, d -> jdn = Jalali.toJdn(y, m, Math.min(d, Jalali.monthLength(y, m))); refresh() } },
            FW.field("ساعت", if (hh < 0) "اکنون" else DateFmt.time(hh, mm), "clock", Theme.accent2) { val z = FT.zdt(t); FPick.time(app, "ساعت", z.hour, z.minute) { h2, m2 -> hh = h2; mm = m2; refresh() } }), floatArrayOf(1.4f, 1f), gap = 8f)
        out += FW.pills(listOf("اکنون" to { jdn = FT.todayJdn(); hh = -1; refresh() }, "۱ سال پیش" to { jdn -= 365; refresh() }, "۱۰ سال پیش" to { jdn -= 3652; refresh() }, "روز قبل" to { jdn--; refresh() }, "روز بعد" to { jdn++; refresh() }))
        out += GlassCard(Custom(360f) { g, w, h ->
            val cx = w / 2; val cy = h / 2; val R = min(w, h) / 2 - 6f
            if (hours.size < 24) { g.text("برای این مکان و روز، طلوع یا غروب تعریف نمی‌شود.", cx, cy, 13f, Theme.TEXT2, 0, 0); return@Custom }
            val t0 = hours[0].start; val span = (hours[23].end - t0).toDouble()
            fun ang(x: Long) = 90.0 - (x - t0) / span * 360.0   // clockwise from top
            for (ph in hours) { val a0 = ang(ph.start); val a1 = ang(ph.end)
                val col = (Wheel.PCOL[ph.planet] ?: Theme.accent); val hot = ph === cur
                g.strokeArc(cx, cy, R - 22f, (-a0).toFloat(), (a0 - a1).toFloat() - .6f, if (hot) 40f else 32f, C.a(col, if (hot) .95f else if (ph.isDay) .55f else .32f), false)
                val (tx, ty) = Wheel.pt(cx, cy, R - 22f, (a0 + a1) / 2)
                g.text(ph.planet.fa, tx, ty, 9.5f, if (hot) Theme.ON_ACCENT else Theme.TEXT, 0, 1) }
            // day/night disc
            g.strokeArc(cx, cy, R - 54f, (-ang(t0)).toFloat(), ((ang(t0) - ang(hours[11].end))).toFloat(), 6f, 0xFFFFC24A.toInt(), false)
            g.strokeArc(cx, cy, R - 54f, (-ang(hours[12].start)).toFloat(), ((ang(hours[12].start) - ang(hours[23].end))).toFloat(), 6f, 0xFF5C6BC0.toInt(), false)
            // hand
            // #68: the hand starts outside the centre label zone (it used to cross «سعد اصغر» and the time range)
            val (hx, hy) = Wheel.pt(cx, cy, R - 4f, ang(t)); val (h0x, h0y) = Wheel.pt(cx, cy, R - 66f, ang(t))
            g.line(h0x, h0y, hx, hy, 2.4f, Theme.accent); g.circle(hx, hy, 5f, Theme.accent); g.circle(h0x, h0y, 3.5f, Theme.accent)
            if (cur != null) { g.radial(cx, cy, 70f, intArrayOf(C.a((Wheel.PCOL[cur.planet] ?: Theme.accent), .35f), 0x00000000))
                g.glowText(cur.planet.fa, cx, cy - 24f, 22f, (Wheel.PCOL[cur.planet] ?: Theme.accent), C.a((Wheel.PCOL[cur.planet] ?: Theme.accent), .5f), 10f, 0, 2)
                g.text(if (cur.isDay) "ساعت روز" else "ساعت شب", cx, cy + 4f, 14f, Theme.TEXT, 0, 2)
                g.text("ساعت ${Fa.d(if (cur.isDay) cur.index else cur.index - 12)} ${if (cur.isDay) "روز" else "شب"} · ${FT.hm(cur.start)} تا ${FT.hm(cur.end)}", cx, cy + 28f, 11f, Theme.TEXT3, 0, 0) }   // #68: «از … تا …» reads start→end in RTL
            if (hh < 0) Ui.ambient()
        }, pad = 8f, glow = cur?.let { (Wheel.PCOL[it.planet] ?: Theme.accent) } ?: Theme.accent)
        if (cur != null) out += FW.card(FW.title("پاسخ"), Label(rtl("در ${FT.jLong(jdn)} ساعت ${FT.hm(t)} به افق ${PlaceStore.current.name}، ساعت ${cur.planet.fa} ${if (t < Feat.now) "بوده است" else "است"} (ترتیب کلدانی، محاسبه‌ی طلوع و غروب)."), 14f, Theme.TEXT, 1, 1, 1.8f),
            FW.note("برچسب «سعد/نحس» برای ساعت‌ها منبع عین‌متن نداشت و برداشته شد؛ متن‌های منبع‌دار سعد و نحس در صفحه‌ی «سعد و نحس (با منبع)» است.", 1))
        out += FW.card(FW.title("۲۴ ساعت این روز سیاره‌ای", "از طلوع تا طلوع بعد"), RowList(hours.map { RowList.Row4("${it.planet.fa}", "${if (it.isDay) "روز" else "شب"} · ${FT.hm(it.start)} تا ${FT.hm(it.end)} · ${FT.num(it.lengthMinutes, 0)} دقیقه", null, (Wheel.PCOL[it.planet] ?: Theme.accent), strong = it === cur) }, 54f))
        return out
    }
}

// ---------------------------------------------------------------------------------------------- تقویم رنگی سعد و نحس
// ---------------------------------------------------------------------------------------------- منازل ماه
object Mansions6 {
    /** Short labels for the wheel (full names stay in the list and the detail card). */
    val SHORT = listOf("شرطین", "بطین", "ثریا", "دبران", "هقعه", "هنعه", "ذراع", "نثره", "طرف", "جبهه", "زبره", "صرفه", "عوا", "سماک",
        "غفر", "زبانا", "اکلیل", "قلب", "شوله", "نعائم", "بلده", "ذابح", "بلع", "سعود", "اخبیه", "فرغ ۱", "فرغ ۲", "رشا")
    fun short(i: Int) = SHORT.getOrElse(i) { Fa.d(i + 1) }
}
object Mansions6Page : FPage() {
    private val ing = Async<List<Pair<Long, Int>>>()
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        val now = Feat.now; val ml = Zodiac.norm(Ephemeris.position(AB.MOON, now, false).lonDeg); val curM = (ml / (360.0 / 28)).toInt()
        out += GlassCard(Custom(400f) { g, w, h ->
            val cx = w / 2; val cy = h / 2; val R = min(w, h) / 2 - 6f
            val band = 58f; val rc = R - band / 2
            for (i in 0 until 28) { val a0 = i * 360.0 / 28; val info = try { MoonIkh.mansion(i + 1) } catch (_: Exception) { null }
                val col = if (i % 2 == 0) Theme.accent else Theme.accent2; val hot = i == curM
                g.strokeArc(cx, cy, rc, (-(a0 + 180 + 360.0 / 28)).toFloat(), (360f / 28) - 1.2f, if (hot) band + 6f else band, C.a(col, if (hot) .95f else .42f), false)
                // v8: radial labels (short names, auto-fitted) instead of overlapping tangential long names
                val (tx, ty) = Wheel.pt(cx, cy, rc, a0 + 180 + 180.0 / 28)
                var th = Math.toDegrees(atan2((ty - cy).toDouble(), (tx - cx).toDouble())).toFloat()
                if (th > 90f || th < -90f) th += 180f
                val name = Mansions6.short(i); var fs = 10.5f; val maxL = band - 8f
                val tw = g.textWidth(name, fs, 1); if (tw > maxL) fs *= maxL / tw
                g.save(); g.translate(tx, ty); g.rotate(th)
                g.text(name, 0f, 0f, fs, if (hot) Theme.ON_ACCENT else -1, 0, 1); g.restore()
                val (nx, ny) = Wheel.pt(cx, cy, R - band - 9f, a0 + 180 + 180.0 / 28)
                g.text(Fa.d(i + 1), nx, ny, 8.5f, if (hot) Theme.accent else Theme.TEXT3, 0, 1) }
            Wheel.ring(g, cx, cy, R - band - 48f, R - band - 20f, 0.0)
            val (mx, my) = Wheel.pt(cx, cy, R - band - 64f, ml + 180); val mi = MoonNow.info()
            g.circle(mx, my, 12f, 0xFF2A2E3A.toInt()); g.planet("tex/moon.webp", mx, my, 12f, if (mi.waxing) 0f else 180f, mi.illumination.toFloat())
            val info = try { MoonIkh.mansion(curM + 1) } catch (_: Exception) { null }
            g.glowText(info?.nameFa ?: "", cx, cy - 8f, 20f, Theme.accent, C.a(Theme.accent, .5f), 10f, 0, 2)
            g.text("منزل ${Fa.d(curM + 1)} از ۲۸", cx, cy + 18f, 12f, Theme.TEXT2, 0, 0)
        }, pad = 8f, glow = Theme.accent)
        val info = try { MoonIkh.mansion(curM + 1) } catch (_: Exception) { null }
        if (info != null) out += FW.card(FW.title("${info.nameFa} (${info.nameAr})", "موقعیت محاسبه‌ای ماه"), FW.note("احکام سعد و نحس منازل منبع جلد و صفحه نداشت و در نسخه‌ی ۱۲.۲ برداشته شد. متن منبع‌دار درباره‌ی ماه در عقرب (الکافی ج۸ ص۲۷۵) در صفحه‌ی «سعد و نحس (با منبع)» است.", 1), Button("سعد و نحس (با منبع)", "book", false) { app.openFeature("saad122") })
        ing.load("m6|${Feat.now / (6 * 3_600_000L)}", root   /* review 3-L11 */ = { root }) { Lunar.mansionIngresses(now, now + 30L * 86_400_000L).map { it.first to it.second.index + 1 } }   // v8: 1-based (was 0 → «۰ · منزل ۰»)
        ing.data?.let { l -> out += FW.card(FW.title("ورود ماه به منازل در ۳۰ روز آینده"), RowList(l.map { (t, i) -> val mi = try { MoonIkh.mansion(i) } catch (_: Exception) { null }
            RowList.Row4("${mi?.nameFa ?: Fa.d(i)} · منزل ${Fa.d(i)}", "${FT.jLong(FT.jdnOf(t))} ساعت ${FT.hm(t)}", null, Theme.accent) }, 56f)) } ?: run { out += FW.loading("محاسبه‌ی زمان ورود به منازل…") }
        out += FW.note("منازل بیست‌وهشت‌گانه با تقسیم برابر ۱۲°۵۱′ از نقطه‌ی اعتدال (محاسبه). روش‌های دیگر مرزبندی در «منازل ماه (کامل)».", 1)
        return out
    }
}

// ---------------------------------------------------------------------------------------------- شرف و وبال، حدود و وجوه
object Dignities {
    val RULER = listOf(Body.MARS, Body.VENUS, Body.MERCURY, Body.MOON, Body.SUN, Body.MERCURY, Body.VENUS, Body.MARS, Body.JUPITER, Body.SATURN, Body.SATURN, Body.JUPITER)
    val EXALT = mapOf(0 to (Body.SUN to 19), 1 to (Body.MOON to 3), 5 to (Body.MERCURY to 15), 11 to (Body.VENUS to 27), 9 to (Body.MARS to 28), 3 to (Body.JUPITER to 15), 6 to (Body.SATURN to 21))
    /** Dorothean triplicity rulers (day, night, participating) by element (fire, earth, air, water). */
    val TRIP = listOf(listOf(Body.SUN, Body.JUPITER, Body.SATURN), listOf(Body.VENUS, Body.MOON, Body.MARS), listOf(Body.SATURN, Body.MERCURY, Body.JUPITER), listOf(Body.VENUS, Body.MARS, Body.MOON))
    private val J = Body.JUPITER; private val V = Body.VENUS; private val M = Body.MERCURY; private val Ma = Body.MARS; private val S = Body.SATURN
    /** Egyptian terms (حدود): (ruler, end degree). */
    val TERMS = listOf(
        listOf(J to 6, V to 12, M to 20, Ma to 25, S to 30), listOf(V to 8, M to 14, J to 22, S to 27, Ma to 30), listOf(M to 6, J to 12, V to 17, Ma to 24, S to 30),
        listOf(Ma to 7, V to 13, M to 19, J to 26, S to 30), listOf(J to 6, V to 11, S to 18, M to 24, Ma to 30), listOf(M to 7, V to 17, J to 21, Ma to 28, S to 30),
        listOf(S to 6, M to 14, J to 21, V to 28, Ma to 30), listOf(Ma to 7, V to 11, M to 19, J to 24, S to 30), listOf(J to 12, V to 17, M to 21, S to 26, Ma to 30),
        listOf(M to 7, J to 14, V to 22, S to 26, Ma to 30), listOf(M to 7, V to 13, J to 20, Ma to 25, S to 30), listOf(V to 12, J to 16, M to 19, Ma to 28, S to 30))
    private val CHALDEAN = listOf(Body.MARS, Body.SUN, Body.VENUS, Body.MERCURY, Body.MOON, Body.SATURN, Body.JUPITER)
    fun face(sign: Int, deg: Double) = CHALDEAN[(sign * 3 + (deg / 10).toInt().coerceIn(0, 2)) % 7]
    fun term(sign: Int, deg: Double) = TERMS[sign].first { deg < it.second }.first
    fun detriment(b: Body) = (0 until 12).filter { RULER[(it + 6) % 12] == b }
    fun fall(b: Body) = EXALT.entries.firstOrNull { it.value.first == b }?.key?.let { (it + 6) % 12 }
    /** v12.2: the planet's essential condition by the tables of Ptolemy, Tetrabiblos I.17 (houses), I.19 (exaltations), I.20 (Egyptian terms).
     *  The old Lilly point score (+5/+4/+3/+2/+1/−5/−4), Dorothean triplicities and Chaldean faces were removed: no verified page source. */
    fun states(b: Body, lon: Double): List<String> {
        val s = Zodiac.sign(lon); val d = Zodiac.degInSign(lon); val why = ArrayList<String>()
        if (RULER[s] == b) why += "در خانه‌ی خود"
        if (EXALT[s]?.first == b) why += "در برج شرف"
        if (term(s, d) == b) why += "در حد خود"
        if (s in detriment(b)) why += "در وبال"
        if (fall(b) == s) why += "در هبوط"
        if (why.isEmpty()) why += "هیچ‌یک از این جدول‌ها"
        return why
    }
    const val SRC = "بطلمیوس، الاربع مقالات (Tetrabiblos)، ترجمه‌ی رابینز، Loeb ۴۳۵ (۱۹۴۰)، کتاب ۱: فصل ۱۷ خانه‌ها ص۷۸، فصل ۱۹ شرف ص۸۸، فصل ۲۰ حدود مصری ص۹۰"
    const val URL = "https://penelope.uchicago.edu/Thayer/E/Roman/Texts/Ptolemy/Tetrabiblos/1B*.html"
}

object DignityPage : FPage() {
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        val now = Feat.now; val sunAlt = try { RiseSet.sunAltitude(now, Observer(PlaceStore.current.lat, PlaceStore.current.lon)) } catch (_: Exception) { 10.0 }; val day = sunAlt > 0
        val rows = Body.CLASSICAL.map { b -> val lon = Ephemeris.position(AB.valueOf(b.name), now, false).lonDeg; val why = Dignities.states(b, lon)
            RowList.Row4("${b.fa} · ${FT.deg(Zodiac.degInSign(lon))} ${Wheel.SIGNS[Zodiac.sign(lon)]}", why.joinToString("، ") + " · حد ${Dignities.term(Zodiac.sign(lon), Zodiac.degInSign(lon)).fa}", null, Wheel.PCOL[b] ?: Theme.accent) }
        out += FW.card(FW.title("جای سیارات در جدول‌های بطلمیوس، همین لحظه", "موقعیت‌ها محاسبه؛ جدول‌ها منقول"), RowList(rows, 62f))
        // terms bar chart for 12 signs
        out += GlassCard(Custom(12 * 30f + 30f) { g, w, _ ->
            g.text("حدود مصری (هر نوار ۳۰ درجه) — Tetrabiblos I.20", w / 2, 10f, 12f, Theme.TEXT2, 0, 1)
            val lw = 52f; val bw = w - lw
            for (s in 0 until 12) { val yy = 26f + s * 30f; g.text(Wheel.SIGNS[s], w, yy + 9f, 12f, Wheel.ELEM_COL[s % 4], 1, 2)
                var prev = 0; for ((b, end) in Dignities.TERMS[s]) { val x0 = bw - prev / 30f * bw; val x1 = bw - end / 30f * bw
                    g.rrect(x1 + 1f, yy, x0 - x1 - 2f, 18f, 5f, C.a(Wheel.PCOL[b] ?: -1, .45f)); g.text(b.fa.take(3), (x0 + x1) / 2, yy + 9f, 8.5f, Theme.TEXT, 0, 1); prev = end }
                }
        }, pad = 12f)
        out += FW.card(FW.title("جدول بروج"), RowList((0 until 12).map { s -> val ex = Dignities.EXALT[s]; val fall = Dignities.EXALT.entries.firstOrNull { (it.key + 6) % 12 == s }?.value?.first
            RowList.Row4("${Wheel.SIGNS[s]} (${Wheel.SIGNS_EN[s]})", "صاحب: ${Dignities.RULER[s].fa} · شرف: ${ex?.first?.fa ?: "—"} · وبال: ${Dignities.RULER[(s + 6) % 12].fa} · هبوط: ${fall?.fa ?: "—"}",
                null, Wheel.ELEM_COL[s % 4]) }, 62f))
        out += FW.tradNote("منبع جدول‌ها: " + Dignities.SRC + ". امتیازدهی لیلی، مثلثه‌ها و وجوه به دلیل نداشتن منبع صفحه‌دار برداشته شد."); out += Button("متن آنلاین Tetrabiblos (LacusCurtius)", "book", false) { app.host.action("url", Dignities.URL) }
        return out
    }
}

// ---------------------------------------------------------------------------------------------- زایچه، ساعت (horary)، هم‌سنجی و ترکیبی
object Natal6Page : FPage() {
    class P(var name: String, var jdn: Int, var h: Int, var m: Int, var place: PlaceStore.Cur?)
    var a = P("نفر نخست", 0, 12, 0, null); var b = P("نفر دوم", 0, 12, 0, null)
    var tab = 0; var hs = 0; var zod = 0
    val TABS = listOf("زایچه", "طالع همین لحظه", "دو زایچه کنار هم", "زایچه‌ی ترکیبی")
    val ZOD = listOf("استوایی", "نجومی لاهیری", "فاگان–بردلی")
    private var app: NojumApp? = null
    override fun onOpen(app: NojumApp) { this.app = app; if (a.jdn == 0) { a.jdn = FT.todayJdn() - 365 * 30; b.jdn = FT.todayJdn() - 365 * 28 } }
    private fun ay() = when (zod) { 1 -> Ayanamsa.LAHIRI; 2 -> Ayanamsa.FAGAN_BRADLEY; else -> Ayanamsa.NONE }
    fun msOf(p: P): Long { val pl = p.place ?: PlaceStore.current; val z = try { ZoneId.of(pl.tz) } catch (_: Exception) { FT.zone() }; return FT.localDate(p.jdn).atTime(p.h, p.m).atZone(z).toInstant().toEpochMilli() }
    fun chart(ms: Long, pl: PlaceStore.Cur): NatalChart {
        val ayv = if (ay() == Ayanamsa.NONE) 0.0 else ay().degreesAt(ms)
        val bodies = LinkedHashMap<Body, Double>(); val retro = HashSet<Body>()
        for (bd in Body.values()) { val pos = Ephemeris.position(AB.valueOf(bd.name), ms); bodies[bd] = Zodiac.norm(pos.lonDeg - ayv); if (pos.retrograde) retro += bd }
        val hc = Houses.compute(ms, Observer(pl.lat, pl.lon, 0.0), HouseSystem.values()[hs])
        return NatalChart(bodies, Zodiac.norm(hc.ascendantDeg - ayv), Zodiac.norm(hc.mcDeg - ayv), hc.cusps.map { Zodiac.norm(it - ayv) }, retro)
    }
    fun composite(x: NatalChart, y: NatalChart): NatalChart {
        fun mid(p: Double, q: Double): Double { val d = Zodiac.norm(q - p); return Zodiac.norm(p + (if (d > 180) d - 360 else d) / 2) }
        val bodies = LinkedHashMap<Body, Double>(); for (k in x.bodies.keys) bodies[k] = mid(x.bodies[k]!!, y.bodies[k] ?: x.bodies[k]!!)
        val asc = mid(x.asc ?: 0.0, y.asc ?: 0.0); val cus = x.cusps?.indices?.map { mid(x.cusps!![it], y.cusps?.get(it) ?: x.cusps!![it]) }
        return NatalChart(bodies, asc, mid(x.mc ?: 0.0, y.mc ?: 0.0), cus)
    }
    private fun personCard(app: NojumApp, p: P, title: String): Node = FW.card(FW.title(title),
        FField("نام (اختیاری)", p.name, FInput.FA, "font", app) { p.name = it },
        Row(listOf(FW.field("تاریخ تولد", FT.jShort(p.jdn)) { val j = Jalali.fromJdn(p.jdn); FPick.date(app, "تاریخ تولد", 0, j.year, j.month, j.day) { y, m, d -> p.jdn = Jalali.toJdn(y, m, min(d, Jalali.monthLength(y, m))); refresh() } },
            FW.field("ساعت", Fa.time(p.h, p.m), "clock", Theme.accent2) { FPick.time(app, "ساعت تولد", p.h, p.m) { h, m -> p.h = h; p.m = m; refresh() } }), floatArrayOf(1.3f, 1f), gap = 8f),
        FW.field("محل تولد", (p.place ?: PlaceStore.current).name, "pin") { FPick.place(app, "محل تولد") { pl -> p.place = PlaceStore.Cur(pl.id, pl.displayName, pl.subtitleFa, pl.lat, pl.lon, (pl.elevation ?: 0).toDouble(), pl.tz, pl.countryCode); refresh() } })

    fun wheel(c: NatalChart, outer: NatalChart? = null, hgt: Float = 380f) = GlassCard(Custom(hgt) { g, w, h ->
        val cx = w / 2; val cy = h / 2; val R = min(w, h) / 2 - 4f; val asc = c.asc ?: 0.0
        g.radial(cx, cy, R, intArrayOf(0x22301848, 0x00000000))
        Wheel.ring(g, cx, cy, R - 30f, R, asc)
        // houses
        c.cusps?.forEachIndexed { i, cu -> val (x1, y1) = Wheel.pt(cx, cy, R - 30f, cu - asc + 180); val (x2, y2) = Wheel.pt(cx, cy, 46f, cu - asc + 180)
            g.line(x1, y1, x2, y2, if (i % 3 == 0) 1.8f else .8f, C.a(if (i % 3 == 0) Theme.accent else -1, if (i % 3 == 0) .8f else .25f))
            val nx = c.cusps!![(i + 1) % 12]; val midA = cu + Zodiac.norm(nx - cu) / 2; val (tx, ty) = Wheel.pt(cx, cy, 58f, midA - asc + 180); g.text(Fa.d(i + 1), tx, ty, 9.5f, Theme.TEXT3, 0, 0) }
        g.strokeCircle(cx, cy, 46f, 1f, C.a(-1, .2f))
        // aspects
        val inner = R - 108f
        val pl = c.bodies.entries.toList()
        for (i in pl.indices) for (j in i + 1 until pl.size) { val f = AspectKind.find(pl[i].value, pl[j].value, 6.0) ?: continue; if (f.first == AspectKind.CONJ) continue
            val (x1, y1) = Wheel.pt(cx, cy, inner, pl[i].value - asc + 180); val (x2, y2) = Wheel.pt(cx, cy, inner, pl[j].value - asc + 180)
            g.line(x1, y1, x2, y2, 1f, C.a(if (f.first.nature == "HARM") 0xFF64B5F6.toInt() else 0xFFEF5350.toInt(), .55f)) }
        fun planets(ch: NatalChart, r: Float, alpha: Float) { val placed = ArrayList<Double>()
            for ((bd, lon) in ch.bodies.entries.sortedBy { it.value }) { var a = lon; while (placed.any { abs(Zodiac.sep(it, a)) < 7 }) a += 4.0; placed += a
                val (x, y) = Wheel.pt(cx, cy, r, a - asc + 180); val col = C.a(Wheel.PCOL[bd] ?: -1, alpha)
                g.circle(x, y, 13f, C.a(0xFF0B0820.toInt(), .8f)); g.strokeCircle(x, y, 13f, 1f, col); g.text(bd.fa.take(2), x, y, 9f, col, 0, 2)
                if (bd in ch.retrograde) g.text("R", x + 12f, y - 10f, 8f, Theme.RED, 0, 2)
                val (tx, ty) = Wheel.pt(cx, cy, R - 30f, lon - asc + 180); g.line(tx, ty, Wheel.pt(cx, cy, R - 38f, lon - asc + 180).first, Wheel.pt(cx, cy, R - 38f, lon - asc + 180).second, 1.4f, col) } }
        planets(c, R - 56f, 1f); if (outer != null) planets(outer, R - 84f, .8f)
        val (ax, ay2) = Wheel.pt(cx, cy, R + 2f, 180.0); g.text("طالع", ax + 16f, ay2 - 12f, 9f, Theme.accent, 0, 2)
    }, pad = 6f, glow = Theme.accent)

    private fun table(c: NatalChart): Node = RowList(c.bodies.map { (bd, lon) -> val s = Zodiac.sign(lon)
        RowList.Row4("${bd.fa}${if (bd in c.retrograde) " (رجعت)" else ""}", "${FT.deg(Zodiac.degInSign(lon))} ${Wheel.SIGNS[s]} · خانه‌ی ${Fa.d(c.houseOf(lon))}" + (Natal.dignity(bd, s)?.let { " · $it" } ?: ""), null, Wheel.PCOL[bd] ?: Theme.accent) }, 52f)

    override fun content(app: NojumApp): List<Node> {
        this.app = app; if (a.jdn == 0) onOpen(app)
        val out = ArrayList<Node>()
        out += SelChips(TABS, tab) { tab = it; refresh() }
        out += FW.card(FW.title("روش"), SelChips(HouseSystem.values().map { it.fa }, hs, Theme.accent2, 11.5f) { hs = it; refresh() }, SelChips(ZOD, zod, FW.VIOLET, 11.5f) { zod = it; refresh() })
        try {
            when (tab) {
                0 -> { out += personCard(app, a, "مشخصات تولد"); val c = chart(msOf(a), a.place ?: PlaceStore.current); out += wheel(c)
                    out += FW.card(FW.title("طالع ${Wheel.SIGNS[Zodiac.sign(c.asc ?: 0.0)]} ${FT.deg(Zodiac.degInSign(c.asc ?: 0.0))} · وسط‌السماء ${Wheel.SIGNS[Zodiac.sign(c.mc ?: 0.0)]}"), table(c))
                }
                1 -> { val now = Feat.now; val c = chart(now, PlaceStore.current); out += FW.note("زایچه‌ی همین لحظه به افق ${PlaceStore.current.name}.", 1); out += wheel(c)
                    out += FW.card(FW.title("طالع ساعت: ${Wheel.SIGNS[Zodiac.sign(c.asc ?: 0.0)]}", "صاحب طالع: ${Dignities.RULER[Zodiac.sign(c.asc ?: 0.0)].fa} · ماه در ${Wheel.SIGNS[Zodiac.sign(c.bodies[Body.MOON] ?: 0.0)]}"), table(c))
                }
                2 -> { out += personCard(app, a, "نفر نخست"); out += personCard(app, b, "نفر دوم")
                    val ca = chart(msOf(a), a.place ?: PlaceStore.current); val cb = chart(msOf(b), b.place ?: PlaceStore.current)
                    out += wheel(ca, cb); out += FW.note("حلقه‌ی درونی: ${a.name} · حلقه‌ی بیرونی: ${b.name}", 0)
                }
                else -> { out += personCard(app, a, "نفر نخست"); out += personCard(app, b, "نفر دوم")
                    val c = composite(chart(msOf(a), a.place ?: PlaceStore.current), chart(msOf(b), b.place ?: PlaceStore.current)); out += wheel(c)
                    out += FW.card(FW.title("زایچه‌ی ترکیبی (نقطه‌ی میانی)", "هر سیاره در نیمه‌ی راه دو زایچه"), table(c)) }
            }
        } catch (t: Throwable) { out += FW.errorCard("خطا در محاسبه‌ی زایچه", t.toString()) }
        out += FW.note("فقط محاسبه: جای سیارات، طالع، خانه‌ها و نظرها. متن‌های تفسیر زایچه و «هماهنگی» دو نفر منبع نداشتند و در ۱۲.۲ برداشته شدند.", 1)
        return out
    }
}

// ---------------------------------------------------------------------------------------------- گرگ‌ومیش، ساعت طلایی/آبی، ماه، گرفت و شهاب
object SkyDayPage : FPage() {
    var jdn = 0
    val SHOWERS = listOf(Triple("ربعی (Quadrantids)", "۳–۴ ژانویه", 110), Triple("شلیاقی (Lyrids)", "۲۲–۲۳ آوریل", 18), Triple("اتا دلوی (Eta Aquariids)", "۵–۶ مه", 50),
        Triple("دلتا دلوی جنوبی", "۳۰ ژوئیه", 25), Triple("برساوشی (Perseids)", "۱۲–۱۳ اوت", 100), Triple("جباری (Orionids)", "۲۱–۲۲ اکتبر", 20),
        Triple("ثوری جنوبی و شمالی (Taurids)", "۵ و ۱۲ نوامبر", 10), Triple("اسدی (Leonids)", "۱۷–۱۸ نوامبر", 15), Triple("جوزایی (Geminids)", "۱۳–۱۴ دسامبر", 150), Triple("دب اصغری (Ursids)", "۲۲ دسامبر", 10))
    override fun content(app: NojumApp): List<Node> {
        if (jdn == 0) jdn = FT.todayJdn()
        val out = ArrayList<Node>()
        val c = PlaceStore.current; val obs = Observer(c.lat, c.lon, 0.0); val z = FT.zone(); val date = FT.localDate(jdn)
        out += FW.stepper(FT.jLong(jdn), "گرگ‌ومیش و نور روز به افق ${c.name}", { jdn--; refresh() }, { jdn++; refresh() })
        val tw = try { RiseSet.twilight(date, z, obs) } catch (_: Exception) { null }
        val sun = try { RiseSet.of(AB.SUN, date, z, obs) } catch (_: Exception) { null }
        val moon = try { RiseSet.of(AB.MOON, date, z, obs) } catch (_: Exception) { null }
        fun alt(a: Double, r: Boolean) = try { RiseSet.sunAltitudeTime(date, z, obs, a, r) } catch (_: Exception) { null }
        val m0 = FT.midnight(jdn, z)
        // 24 h sky strip coloured by the real Sun altitude
        out += GlassCard(Custom(150f) { g, w, h ->
            val n = 96; val bw = w / n
            g.save(); g.clipRRect(0f, 0f, w, h - 40f, 14f)   // v12 bug 9: the sky strip follows the card's rounded corners
            for (k in 0 until n) { val t = m0 + k * 15 * 60_000L; val a = RiseSet.sunAltitude(t, obs); val cols = Sky.colors(a)
                g.gradRRect(w - (k + 1) * bw, 0f, bw + .6f, h - 40f, 0f, 0f, 0f, 0f, h - 40f, intArrayOf(cols[0], cols[1])) }
            val now = Feat.now; if (now in m0 until m0 + 86_400_000L) { val x = w - (now - m0) / 86_400_000f * w; g.line(x, 0f, x, h - 40f, 2f, -1) }
            // sun altitude curve
            var px = 0f; var py = 0f
            for (k in 0..96) { val t = m0 + k * 15 * 60_000L; val a = RiseSet.sunAltitude(t, obs).toFloat(); val x = w - k * bw; val y = (h - 40f) / 2 - a / 90f * (h - 40f) / 2
                if (k > 0) g.line(px, py, x, y, 2f, 0xFFFFD27A.toInt()); px = x; py = y }
            g.line(0f, (h - 40f) / 2, w, (h - 40f) / 2, 1f, 0x66FFFFFF)
            g.restore()
            for (hh in 0..24 step 3) g.text(Fa.d(hh), w - hh / 24f * w, h - 26f, 10f, Theme.TEXT3, if (hh == 0) 1 else if (hh == 24) -1 else 0, 0)
            g.text("رنگ آسمان از ارتفاع واقعی خورشید · خط زرد ارتفاع خورشید", w / 2, h - 8f, 10.5f, Theme.TEXT3, 0, 0)
        }, pad = 10f)
        fun t(x: Long?) = x?.let { FT.hm(it, z) } ?: "—"
        out += FW.card(FW.title("صبح"), FW.kv(listOf("فجر نجومی (−۱۸°)" to t(tw?.astronomicalDawn), "فجر دریایی (−۱۲°)" to t(tw?.nauticalDawn), "فجر مدنی (−۶°)" to t(tw?.civilDawn),
            "ساعت آبی" to "${t(alt(-6.0, true))} تا ${t(alt(-4.0, true))}", "طلوع خورشید" to t(sun?.rise), "ساعت طلایی" to "${t(alt(-4.0, true))} تا ${t(alt(6.0, true))}"), rowH = 36f))
        out += FW.card(FW.title("عصر و شب"), FW.kv(listOf("ساعت طلایی" to "${t(alt(6.0, false))} تا ${t(alt(-4.0, false))}", "غروب خورشید" to t(sun?.set), "ساعت آبی" to "${t(alt(-4.0, false))} تا ${t(alt(-6.0, false))}",
            "پایان شفق مدنی" to t(tw?.civilDusk), "پایان شفق دریایی" to t(tw?.nauticalDusk), "پایان شفق نجومی" to t(tw?.astronomicalDusk),
            "طول روز" to (sun?.let { r -> val a = r.rise; val b = r.set; if (a != null && b != null) FT.dur(b - a) else null } ?: "—"), "طلوع ماه" to t(moon?.rise), "غروب ماه" to t(moon?.set)), rowH = 36f))
        // eclipses of this year and the next
        val gy = date.year
        val ecl = try { (Eclipses.solarEclipses(gy) + Eclipses.solarEclipses(gy + 1)).map { it.maxMs to "خورشیدگرفتگی ${it.type.fa}" } + (Eclipses.lunarEclipses(gy) + Eclipses.lunarEclipses(gy + 1)).map { it.maxMs to "ماه‌گرفتگی ${it.type.fa}" } } catch (_: Exception) { emptyList() }
        if (ecl.isNotEmpty()) out += FW.card(FW.title("گرفتگی‌های ${Fa.d(gy)} و ${Fa.d(gy + 1)}"), RowList(ecl.sortedBy { it.first }.map { (ms, nm) -> RowList.Row4(nm, "${FT.jLong(FT.jdnOf(ms))} · بیشینه ${FT.hm(ms)}", if (ms > Feat.now) "${Fa.d((ms - Feat.now) / 86_400_000L)} روز" else "گذشته", if (nm.startsWith("خورشید")) FW.AMBER else FW.VIOLET) }, 56f))
        out += FW.card(FW.title("بارش‌های شهابی سالانه", "اوج تقریبی و نرخ ساعتی در آسمان ایده‌آل (ZHR)"), RowList(SHOWERS.map { RowList.Row4(it.first, "اوج: ${it.second}", "ZHR ${Fa.d(it.third)}", FW.BLUE) }, 52f))
        return out
    }
}
