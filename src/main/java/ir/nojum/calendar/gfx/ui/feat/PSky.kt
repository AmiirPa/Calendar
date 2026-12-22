package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.astro.*
import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.Fa
import kotlin.math.*

/** sky: tonight's planets (rise/set/transit, visibility, animated night tracks), retrogrades, aspects, eclipses,
 *  meteor showers, seasons, moon phases and lunar mansions. */
object SkyPage : FPage() {
    var tab = 0
    val PLANETS = listOf(Body.MOON, Body.MERCURY, Body.VENUS, Body.MARS, Body.JUPITER, Body.SATURN, Body.URANUS, Body.NEPTUNE)
    val COL = mapOf(Body.MOON to 0xFFEDE6D2.toInt(), Body.MERCURY to 0xFFB9B2A8.toInt(), Body.VENUS to 0xFFFFE7A6.toInt(), Body.MARS to 0xFFFF7A59.toInt(),
        Body.JUPITER to 0xFFF0C890.toInt(), Body.SATURN to 0xFFE8D27A.toInt(), Body.URANUS to 0xFF8FE3F0.toInt(), Body.NEPTUNE to 0xFF6F8CFF.toInt(), Body.SUN to 0xFFFFC24A.toInt(), Body.PLUTO to 0xFFB0A090.toInt())

    class PInfo(val b: Body, val rs: RiseSetResult, val mag: Double, val sign: String, val retro: Boolean, val elong: Double,
                val track: List<Triple<Long, Double, Double>>, val visible: Boolean, val best: Long?, val bestAlt: Double, val con: String)
    class Night(val dusk: Long, val dawn: Long, val sunset: Long, val sunrise: Long, val planets: List<PInfo>, val moonIllum: Double, val moonWaxing: Boolean)
    class Ev(val ms: Long, val title: String, val sub: String, val color: Int)
    class Events(val retro: List<Ev>, val aspects: List<Ev>, val eclipses: List<Ev>, val seasons: List<Ev>, val phases: List<Ev>, val mansions: List<Ev>, val mansionNow: LunarMansion)

    private val night = Async<Night>()
    private val events = Async<Events>()

    override fun onOpen(app: NojumApp) { PlaceStore.init(app.s) }

    private fun obs() = PlaceStore.current.let { Observer(it.lat, it.lon, it.elev) }

    private fun computeNight(): Night {
        val z = FT.zone(); val o = obs(); val now = Feat.now
        var date = FT.localDate(FT.todayJdn())
        RiseSet.of(Body.SUN, date, z, o).rise?.let { if (now < it) date = date.minusDays(1) }   // after midnight: still last night
        val sun = RiseSet.of(Body.SUN, date, z, o); val sun2 = RiseSet.of(Body.SUN, date.plusDays(1), z, o)
        val sunset = sun.set ?: (FT.midnight(FT.todayJdn()) + 18 * 3_600_000L); val sunrise = sun2.rise ?: (sunset + 12 * 3_600_000L)
        val dusk = RiseSet.sunAltitudeTime(sunset, sunset + 3 * 3_600_000L, o, -12.0, false) ?: (sunset + 3_600_000L)
        val dawn = RiseSet.sunAltitudeTime(sunrise - 3 * 3_600_000L, sunrise, o, -12.0, true) ?: (sunrise - 3_600_000L)
        val step = 20 * 60_000L
        val ps = PLANETS.map { b ->
            val rs = RiseSet.of(b, date, z, o)
            val mid = (sunset + sunrise) / 2; val p = Ephemeris.position(b, mid)
            val tr = ArrayList<Triple<Long, Double, Double>>(); var t = sunset; var best: Long? = null; var bestAlt = -90.0
            while (t <= sunrise) { val h = RiseSet.horizontal(b, t, o, true); tr += Triple(t, h.azimuthDeg, h.altitudeDeg)
                if (t in dusk..dawn && h.altitudeDeg > bestAlt) { bestAlt = h.altitudeDeg; best = t }; t += step }
            val mag = try { Ephemeris.magnitude(p) } catch (_: Exception) { 0.0 }
            val el = if (b == Body.MOON) 180.0 else Ephemeris.elongationDeg(b, mid)
            val con = try { val c = Constellations.find(p.raDeg, p.decDeg, p.jde); c.fa } catch (_: Exception) { "" }
            PInfo(b, rs, mag, Zodiac.of(p).signFa, p.retrograde, el, tr, bestAlt > 8 && mag < 6.0 && el > 12, best, bestAlt, con)
        }
        val mi = Lunar.info(now)
        return Night(dusk, dawn, sunset, sunrise, ps, mi.illumination, mi.waxing)
    }

    private fun computeEvents(): Events {
        val now = Feat.now; val z = FT.zone(); val o = obs(); val yr = 365L * 86_400_000L
        val retro = ArrayList<Ev>()
        for (b in listOf(Body.MERCURY, Body.VENUS, Body.MARS, Body.JUPITER, Body.SATURN, Body.URANUS, Body.NEPTUNE, Body.PLUTO)) try {
            for (iv in Transits.retrogradePeriods(b, now - 120L * 86_400_000L, now + yr)) if (iv.endMs > now)
                retro += Ev(iv.startMs, "رجعت ${b.fa}", "تا ${FT.jShort(FT.jdnOf(iv.endMs, z))} · ${Fa.d(((iv.endMs - iv.startMs) / 86_400_000L).toInt())} روز" + if (iv.startMs < now) " · اکنون در رجعت" else "", COL[b] ?: Theme.accent)
        } catch (_: Exception) {}
        val asp = try { Transits.allAspects(listOf(Body.SUN, Body.MOON, Body.MERCURY, Body.VENUS, Body.MARS, Body.JUPITER, Body.SATURN), now, now + 75L * 86_400_000L, listOf(Aspect.CONJUNCTION, Aspect.OPPOSITION))
            .filter { !(it.body1 == Body.MOON && it.body2 == Body.SUN) && !(it.body1 == Body.SUN && it.body2 == Body.MOON) }
            .map { Ev(it.epochMs, "${it.aspect.fa} ${it.body1.fa} و ${it.body2.fa}", "در ${Zodiac.of(it.lon1Deg).signFa}", if (it.aspect == Aspect.CONJUNCTION) FW.AMBER else Theme.accent2) } } catch (_: Exception) { emptyList() }
        val y = FT.zdt(now, z).year
        val ecl = ArrayList<Ev>()
        for (yy in y..y + 2) {
            try { for (e in Eclipses.solarEclipses(yy)) if (e.maxMs > now - 86_400_000L) { val l = Eclipses.solarLocal(e, o)
                ecl += Ev(e.maxMs, e.type.fa, if (l.visible) "دیده می‌شود در ${PlaceStore.current.name} · پوشش ${Fa.d((if (l.obscuration.isNaN()) l.magnitude * 100 else l.obscuration * 100).roundToInt())}٪ · ارتفاع ${Fa.d(l.altitudeAtMaxDeg.roundToInt())}°" else "از ${PlaceStore.current.name} دیده نمی‌شود", if (l.visible) Theme.GREEN else Theme.TEXT3) } } catch (_: Exception) {}
            try { for (e in Eclipses.lunarEclipses(yy)) if (e.maxMs > now - 86_400_000L) { val l = Eclipses.lunarLocal(e, o)
                ecl += Ev(e.maxMs, e.type.fa, (if (l.visible) "دیده می‌شود · ارتفاع ماه ${Fa.d(l.altitudeAtMaxDeg.roundToInt())}°" else "از ${PlaceStore.current.name} دیده نمی‌شود") + (if (e.type == LunarEclipseType.PENUMBRAL) " · قدر نیم‌سایه ${FT.num(e.penumbralMagnitude, 2)}" else " · قدر سایه ${FT.num(e.umbralMagnitude, 2)}"), if (l.visible) Theme.GREEN else Theme.TEXT3) } } catch (_: Exception) {}
        }
        ecl.sortBy { it.ms }
        val sn = listOf("اعتدال بهاری (نوروز)", "انقلاب تابستانی", "اعتدال پاییزی", "انقلاب زمستانی (یلدا)")
        val seasons = (y..y + 1).flatMap { yy -> (0..3).map { k -> val ms = Seasons.instant(yy, Season.values()[k]) /* review 4-M1: one equinox engine (VSOP87D), as PClock/PV3Time */; Ev(ms, sn[k], "آغاز ${listOf("بهار", "تابستان", "پاییز", "زمستان")[k]}", listOf(Theme.GREEN, FW.AMBER, 0xFFFF8A5C.toInt(), FW.BLUE)[k]) } }.filter { it.ms > now }.take(5)
        val phases = Lunar.phases(now, now + 60L * 86_400_000L).map { Ev(it.epochMs, it.type.fa, "فاصله ${FT.group(it.distanceKm.roundToLong())} کیلومتر" + if (it.isSupermoon) " · ابرماه" else if (it.isMicromoon) " · ریزماه" else "", if (it.type == PhaseType.FULL) 0xFFEDE6D2.toInt() else Theme.TEXT3) }
        val mans = Lunar.mansionIngresses(now, now + 4L * 86_400_000L).map { (t, m) -> Ev(t, "منزل ${Fa.d(m.index + 1)}: ${m.fa}", m.ar, FW.VIOLET) }
        return Events(retro.sortedBy { it.ms }, asp, ecl, seasons, phases, mans, Lunar.mansion(now))
    }

    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += TabBar(listOf("آسمان امشب", "رویدادها", "ماه"), tab) { tab = it; refresh() }
        val key = "${PlaceStore.current.lat},${PlaceStore.current.lon},${FT.todayJdn()}"
        when (tab) {
            0 -> {
                night.load(key, root = { root }) { computeNight() }
                val n = if (night.key == key) night.data else null
                if (n == null) { out += FW.loading("محاسبه‌ی مسیر سیارات در آسمان امشب…", 200f); return out }
                out += GlassCard(Column(arrayListOf(skyChart(n), FW.note("رو به جنوب · مسیر هر جرم از غروب تا طلوع؛ نقطه‌ی درخشان = اکنون", 0)), gap = 4f), pad = 8f, glow = FW.BLUE)
                val z = FT.zone()
                out += FW.card(FW.title("دیدنی‌های امشب", "شفق نجومی ${FT.hm(n.dusk, z)} تا ${FT.hm(n.dawn, z)}"),
                    RowList(n.planets.map { p -> RowList.Row4(p.b.fa + if (p.retro) " · رجعت" else "", if (p.visible) "بهترین زمان ${p.best?.let { FT.hm(it, z) } ?: "—"} · ارتفاع ${Fa.d(p.bestAlt.roundToInt())}° · ${p.con}" else "امشب به‌خوبی دیده نمی‌شود · ${p.sign}",
                        "قدر ${FT.num(p.mag, 1)}", COL[p.b] ?: Theme.accent, if (p.visible) Theme.GREEN else Theme.TEXT3, p.visible) }, 60f), gap = 6f)
                out += FW.card(FW.title("طلوع، عبور و غروب", "به وقت ${PlaceStore.current.name}"), riseTable(n), gap = 6f)
            }
            1 -> {
                events.load(key, root = { root }) { computeEvents() }
                val e = if (events.key == key) events.data else null
                if (e == null) { out += FW.loading("محاسبه‌ی رجعت‌ها، مقارنه‌ها و گرفتگی‌ها…", 200f); return out }
                out += evCard("گرفتگی‌ها", "سه سال آینده با دیدپذیری محلی", e.eclipses)
                out += evCard("رجعت سیارات", "۱۲ ماه آینده", e.retro)
                out += evCard("مقارنه‌ها و مقابله‌ها", "۷۵ روز آینده", e.aspects.take(20))
                out += evCard("اعتدال‌ها و انقلاب‌ها", null, e.seasons)
                out += meteorCard()
            }
            else -> {
                events.load(key, root = { root }) { computeEvents() }
                val e = if (events.key == key) events.data else null
                out += moonHero()
                if (e == null) { out += FW.loading("محاسبه‌ی منازل ماه…"); return out }
                out += FW.card(FW.title("منزل کنونی ماه", "از ۲۸ منزل قمر"), FW.kv(listOf("منزل" to "${Fa.d(e.mansionNow.index + 1)} · ${e.mansionNow.fa}", "نام عربی" to e.mansionNow.ar,
                    "بازه" to "${FT.num(e.mansionNow.startDeg, 1)}° تا ${FT.num(e.mansionNow.endDeg, 1)}°"), FW.VIOLET), FW.tradNote("منازل قمر در احکام نجوم کهن کاربرد داشته‌اند."))
                out += evCard("ورود به منازل بعدی", null, e.mansions)
                out += evCard("اهلّه و فازهای ماه", "۶۰ روز آینده", e.phases)
            }
        }
        out += FW.attribution("محاسبه‌ی آفلاین: VSOP87، ELP/MPP02، مرزهای صورت‌های فلکی IAU؛ قدر سیارات طبق الماناک نجومی")
        return out
    }

    private fun evCard(title: String, sub: String?, l: List<Ev>): Node {
        val z = FT.zone()
        return FW.card(FW.title(title, sub), if (l.isEmpty()) FW.note("موردی در این بازه نیست.", 1) else RowList(l.map { RowList.Row4(it.title, it.sub, "${FT.jShort(FT.jdnOf(it.ms, z))} · ${FT.hm(it.ms, z)}", it.color) }, 60f), gap = 6f)
    }

    private fun riseTable(n: Night): Node {
        val z = FT.zone(); val rh = 34f
        return Custom((n.planets.size + 1) * rh) { g, w, _ ->
            val cw = (w - 80f) / 3
            g.rrect(0f, 0f, w, rh, 10f, C.a(Theme.accent, .14f))
            listOf("طلوع", "عبور", "غروب").forEachIndexed { i, s -> g.text(s, w - 80f - (i + .5f) * cw, rh / 2, 11.5f, Theme.accent, 0, 1) }
            for ((r, p) in n.planets.withIndex()) { val y = (r + 1) * rh
                g.circle(w - 10f, y + rh / 2, 4f, COL[p.b] ?: Theme.accent); g.text(p.b.fa, w - 20f, y + rh / 2, 12.5f, Theme.TEXT, 1, 1)
                listOf(p.rs.rise, p.rs.transit, p.rs.set).forEachIndexed { i, t -> g.text(t?.let { FT.hm(it, z) } ?: "—", w - 80f - (i + .5f) * cw, y + rh / 2, 12.5f, Theme.TEXT2, 0, 0) } }
        }
    }

    /** Animated night-sky chart: horizon, cardinal points, twinkling stars, each body's track with a time-lapse comet. */
    private fun skyChart(n: Night) = Custom(250f) { g, w, h ->
        val hz = h - 34f
        fun x(az: Double) = (w / 2 + (az - 180.0) / 180.0 * (w / 2)).toFloat()
        fun y(alt: Double) = (hz - alt.coerceAtLeast(-5.0) / 90.0 * (hz - 10f)).toFloat()
        g.gradRRect(0f, 0f, w, hz, 14f, 0f, 0f, 0f, hz, intArrayOf(0xFF050818.toInt(), 0xFF0C1438.toInt(), 0xFF1A2050.toInt()))
        val t = Ui.sec()
        for (k in 0 until 90) { val sx = ((k * 7919) % 1000) / 1000f * w; val sy = ((k * 104729) % 1000) / 1000f * (hz - 4f)
            val tw = .45f + .45f * sin(t * (1.3f + k % 5) + k).toFloat(); g.circle(sx, sy, .6f + (k % 3) * .35f, C.a(-1, tw)) }
        for (a in listOf(30.0, 60.0)) g.line(0f, y(a), w, y(a), .6f, 0x22FFFFFF)
        g.rect(0f, hz, w, h - hz, 0xFF0A0C10.toInt()); g.line(0f, hz, w, hz, 1.4f, C.a(Theme.accent2, .6f))
        for ((az, nm) in listOf(0.0 to "شمال", 90.0 to "شرق", 180.0 to "جنوب", 270.0 to "غرب", 360.0 to "شمال")) {
            val xx = x(az).coerceIn(14f, w - 14f); g.line(x(az), hz, x(az), hz + 5f, 1f, Theme.TEXT3); g.text(nm, xx, hz + 18f, 11f, Theme.TEXT2, 0, 1) }
        val loop = 7f; val frac = (t % loop) / loop
        val now = Feat.now
        for (p in n.planets) {
            val col = COL[p.b] ?: Theme.accent
            val path = Path2(); var started = false; var prevX = 0f
            for ((_, az, alt) in p.track) { if (alt < -2) { started = false; continue }
                val px = x(az); val py = y(alt)
                if (!started || abs(px - prevX) > w / 2) { path.moveTo(px, py); started = true } else path.lineTo(px, py); prevX = px }
            g.strokePath(path, 1.4f, C.a(col, .45f))
            // time-lapse comet
            val idx = (frac * (p.track.size - 1)).toInt().coerceIn(0, p.track.size - 1); val tp = p.track[idx]
            if (tp.third > 0) { g.radial(x(tp.second), y(tp.third), 9f, intArrayOf(C.a(col, .8f), C.a(col, 0f))) }
            // now marker
            val ni = p.track.indexOfLast { it.first <= now }
            if (ni >= 0 && now <= n.sunrise) { val c = p.track[ni]; if (c.third > 0) { val pulse = 1f + .3f * sin(t * 3f).toFloat()
                g.radial(x(c.second), y(c.third), 16f * pulse, intArrayOf(C.a(col, .6f), C.a(col, 0f)))
                if (p.b == Body.MOON) moonGlyph(g, x(c.second), y(c.third), 6f, n.moonIllum, n.moonWaxing) else g.circle(x(c.second), y(c.third), 3.6f, col)
                g.text(p.b.fa, x(c.second), y(c.third) - 14f, 10f, col, 0, 1) } }
        }
        val tl = n.sunset + ((n.sunrise - n.sunset) * frac).toLong()
        g.rrect(8f, 8f, 70f, 22f, 11f, 0x88000000.toInt()); g.text(FT.hm(tl), 43f, 19f, 11f, Theme.accent2, 0, 1)
        Ui.ambient()
    }

    private fun moonHero() = GlassCard(Custom(170f) { g, w, h ->
        val mi = MoonNow.info()
        g.radial(86f, h / 2, 100f, intArrayOf(0x33FFFFFF, 0x00FFFFFF))
        g.planet("tex/moon.webp", 86f, h / 2, 58f, if (mi.waxing) 0f else 180f, mi.illumination.toFloat())
        g.text(mi.phaseNameFa, w - 6f, 30f, 20f, Theme.TEXT, 1, 2)
        g.text("روشنایی ${Fa.d((mi.illumination * 100).roundToInt())}٪ · سن ${FT.num(mi.ageDays, 1)} روز", w - 6f, 64f, 13f, Theme.TEXT2, 1, 0)
        g.text("فاصله ${FT.group(mi.distanceKm.roundToLong())} کیلومتر", w - 6f, 92f, 12.5f, Theme.TEXT3, 1, 0)
        g.text("قطر ظاهری ${FT.num(mi.diameterArcsec / 60, 1)}′", w - 6f, 118f, 12.5f, Theme.TEXT3, 1, 0)
        g.text("رهایش ${FT.num(mi.librationLonDeg, 1)}° / ${FT.num(mi.librationLatDeg, 1)}°", w - 6f, 144f, 12.5f, Theme.TEXT3, 1, 0)
    }, pad = 14f, glow = 0xFFEDE6D2.toInt())

    /** Major annual meteor showers (IMO calendar peaks, ZHR) with moonlight at peak. */
    private fun meteorCard(): Node {
        val z = FT.zone(); val now = Feat.now; val y = FT.zdt(now, z).year
        val showers = listOf(Triple("ربعی (Quadrantids)", 1 to 4, 110), Triple("شلیاقی (Lyrids)", 4 to 22, 18), Triple("اتا دلوی (Eta Aquariids)", 5 to 6, 50),
            Triple("دلتا دلوی جنوبی", 7 to 30, 25), Triple("برساوشی (Perseids)", 8 to 12, 100), Triple("تنینی (Draconids)", 10 to 8, 10),
            Triple("جباری (Orionids)", 10 to 21, 20), Triple("اسدی (Leonids)", 11 to 17, 15), Triple("جوزایی (Geminids)", 12 to 14, 150), Triple("دب اصغری (Ursids)", 12 to 22, 10))
        val rows = (y..y + 1).flatMap { yy -> showers.map { (n, md, zhr) -> val j = CalMath.gregorianToJdn(yy, md.first, md.second); Triple(n, j, zhr) } }
            .filter { FT.midnight(it.second) + 86_400_000L > now }.take(8)
        return FW.card(FW.title("بارش‌های شهابی", "اوج سالانه (سازمان بین‌المللی شهاب) و نور ماه در شب اوج"), RowList(rows.map { (n, j, zhr) ->
            val il = MoonDays.of(j).first
            RowList.Row4(n, "اوج ${FT.jShort(j)} · حداکثر ${Fa.d(zhr)} شهاب در ساعت", if (il < .35) "ماه کم‌نور · عالی" else if (il < .7) "ماه نیمه‌روشن" else "ماه پرنور", if (il < .35) Theme.GREEN else if (il < .7) FW.AMBER else Theme.RED, if (il < .35) Theme.GREEN else Theme.TEXT2) }, 60f), gap = 6f)
    }
}
