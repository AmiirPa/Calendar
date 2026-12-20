package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.astro.Ephemeris
import ir.nojum.calendar.astro.Lunar
import ir.nojum.calendar.astro.PhaseType
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.ikh.*
import kotlin.math.*

/** Real transit snapshot for horoscopes (cached per hour). */
object Transit {
    private var at = -1L; private var lon: Map<Body, Double> = emptyMap(); private var retro: Set<Body> = emptySet()
    @Synchronized fun at(ms: Long): Pair<Map<Body, Double>, Set<Body>> {
        val k = ms / 3_600_000L
        if (k != at) {
            val m = LinkedHashMap<Body, Double>(); val r = HashSet<Body>()
            for (b in Body.values()) { val p = Ephemeris.position(ir.nojum.calendar.astro.Body.valueOf(b.name), ms); m[b] = p.lonDeg; if (p.retrograde) r += b }
            lon = m; retro = r; at = k
        }
        return lon to retro
    }
    fun moonLon(ms: Long) = Ephemeris.position(ir.nojum.calendar.astro.Body.MOON, ms, false).lonDeg
}

/** horoscope: daily / weekly / monthly reading per sign, from real planetary transits (traditional interpretation). */
object HoroscopePage : FPage() {
    var period = 0
    private var app: NojumApp? = null
    private var sign: Int get() = app?.s?.kv?.int("horo.sign", 0) ?: 0; set(v) { app?.s?.kv?.put("horo.sign", v) }
    val SIGN_FA_COMMON = listOf("بره", "گاو", "دوپیکر", "خرچنگ", "شیر", "خوشه", "ترازو", "کژدم", "کمان", "بز", "دلو", "ماهی")
    val MONTH = listOf("فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور", "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند")
    private val gen = Async<Horoscope>()

    override fun onOpen(app: NojumApp) { this.app = app; PlaceStore.init(app.s) }

    override fun content(app: NojumApp): List<Node> {
        this.app = app
        val out = ArrayList<Node>()
        out += signGrid()
        out += TabBar(listOf("روزانه", "هفتگی", "ماهانه"), period) { period = it; refresh() }
        val s = sign; val p = HoroscopePeriod.values()[period]; val now = Feat.now; val jdn = FT.todayJdn()
        gen.load("$s|$p|${now / 3_600_000L}", root = { root }) { make(s, p, now, jdn) }
        val h = gen.data
        if (h == null || gen.loading) { out += FW.loading("خواندن گذر ستارگان…"); return out }
        out += GlassCard(Column(arrayListOf<Node>(Custom(70f) { g, w, hh ->
            g.radial(w - 30f, 34f, 50f, intArrayOf(C.a(ChartPage.ELEM_COL[s % 4], .4f), C.a(ChartPage.ELEM_COL[s % 4], 0f)))
            g.text(g.ellip(h.title, w - 10f, 16f, 2), w, 18f, 16f, Theme.TEXT, 1, 2)
            FW.tradBadge(g, w, 52f, "تفسیر سنتی · گذر واقعی ستارگان")
        }, ratings(h)).also { l -> l.addAll(h.paragraphs.filter { it.isNotBlank() }.map { Label(it, 13.5f, Theme.TEXT2, 0, 1, 1.8f) }) }, gap = 10f), pad = 16f, glow = ChartPage.ELEM_COL[s % 4])
        out += transitsCard(now)
        out += FW.note("برج شما برج خورشید در روز تولد است (تقریباً ماه شمسی تولد). برای خوانش دقیق‌تر، زایچه‌ی کامل را ببینید.", 1)
        out += FW.pills(listOf("زایچه‌ی تولد" to { Feat.openFeature(app, "chart") }))
        return out
    }

    private fun make(s: Int, p: HoroscopePeriod, now: Long, jdn: Int): Horoscope {
        val (tr, rt) = Transit.at(now)
        val noon = FT.midnight(jdn) + 12 * 3_600_000L
        return when (p) {
            HoroscopePeriod.DAILY -> HoroscopeGen.generate(HoroscopeInput(s, p, tr, retrograde = rt, dateLabel = FT.jLong(jdn)))
            HoroscopePeriod.WEEKLY -> HoroscopeGen.generate(HoroscopeInput(s, p, tr, (0..6).map { Fa.weekdays[(FT.jalali(jdn + it).weekday)] to Transit.moonLon(noon + it * 86_400_000L) }, retrograde = rt, dateLabel = "هفته‌ی ${FT.jNoYear(jdn)}"))
            HoroscopePeriod.MONTHLY -> {
                val nm = Lunar.nextPhase(now, PhaseType.NEW); val fm = Lunar.nextPhase(now, PhaseType.FULL)
                val lun = listOf("ماه نو" to Transit.moonLon(nm.epochMs), "بدر" to Transit.moonLon(fm.epochMs))
                val j = FT.jalali(jdn)
                HoroscopeGen.generate(HoroscopeInput(s, p, tr, (0 until 30 step 3).map { "${Fa.d(FT.jalali(jdn + it).day)} ${MONTH[FT.jalali(jdn + it).month - 1]}" to Transit.moonLon(noon + it * 86_400_000L) }, lun, rt, "${MONTH[j.month - 1]} ${Fa.d(j.year)}"))
            }
        }
    }

    private fun signGrid() = GlassCard(Custom(3 * 70f + 16f) { g, w, _ ->
        val cw = (w - 3 * 8f) / 4; val s = sign
        for (i in 0 until 12) {
            val c = i % 4; val r = i / 4; val x = w - (c + 1) * cw - c * 8f; val y = r * 78f
            val col = ChartPage.ELEM_COL[i % 4]; val on = i == s
            if (on) { g.shadowRRect(x, y, cw, 70f, 16f, 12f, C.a(col, .5f)); g.gradRRect(x, y, cw, 70f, 16f, x, y, x + cw, y + 70f, intArrayOf(C.a(col, .38f), C.a(col, .12f))) }
            else g.rrect(x, y, cw, 70f, 16f, 0x10FFFFFF)
            g.strokeRRect(x + .5f, y + .5f, cw - 1, 69f, 16f, 1f, if (on) col else Theme.HAIRLINE)
            g.text(Zodiac.SIGNS[i], x + cw / 2, y + 22f, 15f, if (on) Theme.TEXT else Theme.TEXT2, 0, 2)
            g.text(SIGN_FA_COMMON[i], x + cw / 2, y + 42f, 10.5f, col, 0, 1)
            g.text(MONTH[i], x + cw / 2, y + 58f, 9.5f, Theme.TEXT3, 0, 0)
        }
    }.also { n -> n.onTapAt = { x, y -> val cw = (n.w - 24f) / 4; val c = ((n.w - x) / (cw + 8f)).toInt().coerceIn(0, 3); val r = (y / 78f).toInt().coerceIn(0, 2); sign = r * 4 + c; refresh() } }, pad = 12f)

    private fun ratings(h: Horoscope) = Custom(64f) { g, w, _ ->
        val cw = w / h.ratings.size
        for ((i, e) in h.ratings.entries.withIndex()) {
            val cx = w - (i + .5f) * cw
            g.text(e.key, cx, 14f, 12f, Theme.TEXT2, 0, 1)
            for (k in 0 until 5) { val sx = cx + 28f - k * 14f; val on = k < e.value
                val p = Path2(); for (j in 0 until 10) { val a = -PI / 2 + j * PI / 5; val rr = if (j % 2 == 0) 6f else 2.6f; val px = sx + (cos(a) * rr).toFloat(); val py = 42f + (sin(a) * rr).toFloat(); if (j == 0) p.moveTo(px, py) else p.lineTo(px, py) }
                p.close(); if (on) g.fillPath(p, Theme.accent) else g.strokePath(p, 1f, Theme.TEXT3) }
        }
    }

    private fun transitsCard(now: Long): Node {
        val (tr, rt) = Transit.at(now)
        return FW.card(FW.title("گذر ستارگان اکنون", "موقعیت واقعی سیارات در دایرة‌البروج"), Custom(((tr.size + 1) / 2) * 34f) { g, w, _ ->
            val cw = (w - 10f) / 2
            for ((i, e) in tr.entries.withIndex()) {
                val x = w - (i % 2 + 1) * cw - (i % 2) * 10f; val y = (i / 2) * 34f
                val s = Zodiac.sign(e.value); val col = ChartPage.ELEM_COL[s % 4]
                g.rrect(x, y + 2f, cw, 30f, 10f, C.a(col, .08f))
                g.text(e.key.fa, x + cw - 10f, y + 17f, 12.5f, Theme.TEXT, 1, 1)
                g.text("${Zodiac.SIGNS[s]} ${Fa.d(Zodiac.degInSign(e.value).toInt())}°" + if (e.key in rt) " · رجعت" else "", x + 10f, y + 17f, 12f, if (e.key in rt) Theme.RED else col, -1, 1)
            }
        }, gap = 6f)
    }
}
