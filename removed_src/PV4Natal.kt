package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.astro.Ephemeris
import ir.nojum.calendar.astro.HouseSystem
import ir.nojum.calendar.astro.Houses
import ir.nojum.calendar.astro.Observer
import ir.nojum.calendar.cal.Jalali
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.ikh.Body
import ir.nojum.calendar.ikh.NatalChart
import ir.nojum.calendar.ikh.Zodiac
import java.time.ZoneId
import kotlin.math.*
import ir.nojum.calendar.astro.Body as AB

/** Classical (Hellenistic/Persian) technique: dignities, sect, house lords, lots, profections, firdaria, returns, transits. */
object Classic {
    val SEVEN = listOf(Body.SUN, Body.MOON, Body.MERCURY, Body.VENUS, Body.MARS, Body.JUPITER, Body.SATURN)
    val RULER = listOf(Body.MARS, Body.VENUS, Body.MERCURY, Body.MOON, Body.SUN, Body.MERCURY, Body.VENUS, Body.MARS, Body.JUPITER, Body.SATURN, Body.SATURN, Body.JUPITER)
    val EXALT = mapOf(Body.SUN to 0, Body.MOON to 1, Body.MERCURY to 5, Body.VENUS to 11, Body.MARS to 9, Body.JUPITER to 3, Body.SATURN to 6)
    // Dorothean triplicity rulers (day, night) for fire, earth, air, water
    val TRIP = listOf(Body.SUN to Body.JUPITER, Body.VENUS to Body.MOON, Body.SATURN to Body.MERCURY, Body.VENUS to Body.MARS)
    private val J = Body.JUPITER; private val V = Body.VENUS; private val M = Body.MERCURY; private val R = Body.MARS; private val S = Body.SATURN
    // Egyptian terms: (end degree, ruler)
    val TERMS = listOf(
        listOf(6 to J, 12 to V, 20 to M, 25 to R, 30 to S), listOf(8 to V, 14 to M, 22 to J, 27 to S, 30 to R), listOf(6 to M, 12 to J, 17 to V, 24 to R, 30 to S),
        listOf(7 to R, 13 to V, 19 to M, 26 to J, 30 to S), listOf(6 to J, 11 to V, 18 to S, 24 to M, 30 to R), listOf(7 to M, 17 to V, 21 to J, 28 to R, 30 to S),
        listOf(6 to S, 14 to M, 21 to J, 28 to V, 30 to R), listOf(7 to R, 11 to V, 19 to M, 24 to J, 30 to S), listOf(12 to J, 17 to V, 21 to M, 26 to S, 30 to R),
        listOf(7 to M, 14 to J, 22 to V, 26 to S, 30 to R), listOf(7 to M, 13 to V, 20 to J, 25 to R, 30 to S), listOf(12 to V, 16 to J, 19 to M, 28 to R, 30 to S))
    val FACE_ORDER = listOf(Body.MARS, Body.SUN, Body.VENUS, Body.MERCURY, Body.MOON, Body.SATURN, Body.JUPITER)
    fun term(lon: Double): Body { val s = Zodiac.sign(lon); val d = Zodiac.degInSign(lon); return TERMS[s].first { d < it.first }.second }
    fun face(lon: Double): Body { val s = Zodiac.sign(lon); return FACE_ORDER[(s * 3 + (Zodiac.degInSign(lon) / 10).toInt().coerceAtMost(2)) % 7] }
    fun tripRuler(sign: Int, day: Boolean) = TRIP[sign % 4].let { if (day) it.first else it.second }

    class Dig(val b: Body, val lon: Double, val house: Int, val parts: List<Pair<String, Int>>, val retro: Boolean) {
        val essential get() = parts.filter { it.first.startsWith("◆") }.sumOf { it.second }
        val total get() = parts.sumOf { it.second }
        val label get() = when { total >= 8 -> "بسیار قوی"; total >= 3 -> "قوی"; total >= -2 -> "میانه"; total >= -7 -> "ضعیف"; else -> "بسیار ضعیف" }
    }
    fun dignity(c: NatalChart, b: Body, day: Boolean): Dig {
        val lon = c.bodies[b]!!; val s = Zodiac.sign(lon); val p = ArrayList<Pair<String, Int>>()
        var ess = false
        if (RULER[s] == b) { p += "◆ در خانه‌ی خود" to 5; ess = true }
        if (EXALT[b] == s) { p += "◆ در شرف" to 4; ess = true }
        if (tripRuler(s, day) == b) { p += "◆ صاحب مثلثه" to 3; ess = true }
        if (term(lon) == b) { p += "◆ در حد خود" to 2; ess = true }
        if (face(lon) == b) { p += "◆ در وجه خود" to 1; ess = true }
        if (RULER[(s + 6) % 12] == b) p += "◆ در وبال" to -5
        if (EXALT[b] == (s + 6) % 12) p += "◆ در هبوط" to -4
        if (!ess && p.isEmpty()) p += "◆ غریب (بی‌حظ)" to -5
        val h = c.houseOf(lon)
        val acc = when (h) { 1, 10 -> 5; 4, 7, 11 -> 4; 2, 5 -> 3; 9 -> 2; 3 -> 1; 12 -> -5; 6, 8 -> -2; else -> 0 }
        p += "خانه‌ی ${Fa.d(h)}" to acc
        val retro = b in c.retrograde
        if (retro) p += "راجع" to -5 else if (b != Body.SUN && b != Body.MOON) p += "مستقیم" to 4
        if (b != Body.SUN) { val d = Zodiac.sep(lon, c.bodies[Body.SUN]!!)
            when { d < 17.0 / 60 -> p += "در صمیم (کازیمی)" to 5; d < 8.5 -> p += "محترق" to -5; d < 15 -> p += "تحت‌الشعاع" to -4 } }
        // sect
        val diurnal = b == Body.SUN || b == Body.JUPITER || b == Body.SATURN
        if (b != Body.MERCURY && b != Body.MOON && b != Body.VENUS && b != Body.MARS) { if (diurnal == day) p += "هم‌فرقه (حیّز)" to 1 }
        if ((b == Body.MOON || b == Body.VENUS || b == Body.MARS) && !day) p += "هم‌فرقه (حیّز)" to 1
        return Dig(b, lon, h, p, retro)
    }

    val TOPIC = listOf("جان و تن و شخصیت", "مال و درآمد", "برادر و خواهر، سفرهای کوتاه، آموزش پایه", "پدر، خانه، ملک و پایان کار", "فرزند، عشق و تفریح",
        "بیماری، کار روزمره و زیردستان", "همسر، شریک و دشمن آشکار", "مرگ، میراث، مال دیگران و بحران", "سفر دور، دین، دانشگاه و حکمت", "شغل، جاه و آبرو",
        "دوستان، امید و پشتیبانان", "دشمن پنهان، گوشه‌گیری و غم")
    val PROF = mapOf(Body.SUN to "مدیریت، دولت، ریاست، طلا و جواهر", Body.MOON to "پرستاری، تغذیه، دریا، خدمات عمومی، مادری و آموزش کودک",
        Body.MERCURY to "نویسندگی، حسابداری، برنامه‌نویسی، تجارت، تدریس و ترجمه", Body.VENUS to "هنر، موسیقی، طراحی، زیبایی و مد، دکوراسیون",
        Body.MARS to "مهندسی، جراحی، نظامی و انتظامی، ورزش، صنعت و فلز", Body.JUPITER to "حقوق و قضاوت، دین، دانشگاه، بانک و مشاوره",
        Body.SATURN to "ملک و ساختمان، کشاورزی و معدن، پژوهش طولانی، مدیریت سازمان")
    val BENEFIC = setOf(Body.JUPITER, Body.VENUS); val MALEFIC = setOf(Body.SATURN, Body.MARS)

    /** Firdaria (Abu Ma'shar): returns (lord, sub-lord, start, end) for the date. */
    fun firdar(birthMs: Long, day: Boolean, at: Long): Triple<String, String, Pair<Long, Long>> {
        val seq = if (day) listOf(Body.SUN to 10, Body.VENUS to 8, Body.MERCURY to 13, Body.MOON to 9, Body.SATURN to 11, Body.JUPITER to 12, Body.MARS to 7)
                  else listOf(Body.MOON to 9, Body.SATURN to 11, Body.JUPITER to 12, Body.MARS to 7, Body.SUN to 10, Body.VENUS to 8, Body.MERCURY to 13)
        val full = seq + listOf(null to 3, null to 2)
        val yr = 365.2422 * 86_400_000.0
        var t = birthMs.toDouble(); var cycle = 0
        while (true) {
            for ((b, y) in full) {
                val end = t + y * yr
                if (at < end) {
                    if (b == null) return Triple(if (y == 3) "رأس" else "ذنب", "—", t.toLong() to end.toLong())
                    val ch = listOf(Body.SATURN, Body.JUPITER, Body.MARS, Body.SUN, Body.VENUS, Body.MERCURY, Body.MOON)
                    val i0 = ch.indexOf(b); val sub = (at - t) / ((end - t) / 7.0); val si = sub.toInt().coerceIn(0, 6)
                    val sb = ch[(i0 + si) % 7]
                    return Triple(b.fa, sb.fa, (t + si * (end - t) / 7).toLong() to (t + (si + 1) * (end - t) / 7).toLong())
                }
                t = end
            }
            if (++cycle > 3) return Triple("—", "—", 0L to 0L)
        }
    }

    /** Exact times a slow planet makes 0/90/120/180° to a fixed natal longitude in [from,to]. */
    fun transits(b: AB, natal: Double, from: Long, to: Long): List<Pair<Long, Int>> {
        val out = ArrayList<Pair<Long, Int>>(); val step = 86_400_000L
        val angs = intArrayOf(0, 90, 120, 180)
        var t = from; var prev = Ephemeris.position(b, t, false).lonDeg
        while (t < to) {
            val t2 = t + step; val cur = Ephemeris.position(b, t2, false).lonDeg
            for (a in angs) for (sgn in if (a == 0 || a == 180) intArrayOf(1) else intArrayOf(1, -1)) {
                val tgt = Zodiac.norm(natal + sgn * a)
                fun f(x: Double): Double { var d = Zodiac.norm(x - tgt); if (d > 180) d -= 360; return d }
                val f1 = f(prev); val f2 = f(cur)
                if (f1 != 0.0 && sign(f1) != sign(f2) && abs(f1 - f2) < 20) {
                    var lo = t; var hi = t2; repeat(20) { val mid = (lo + hi) / 2; if (sign(f(Ephemeris.position(b, mid, false).lonDeg)) == sign(f1)) lo = mid else hi = mid }
                    out += lo to a
                }
            }
            prev = cur; t = t2
        }
        return out
    }
}

/** natal-pro: a concrete birth-chart report — dignity scores, house lords, verdicts per life topic with reasons, timing. */
object NatalPro : FPage() {
    class Report(val c: NatalChart, val birthMs: Long, val day: Boolean, val digs: List<Classic.Dig>, val pof: Double?, val spirit: Double?,
                 val trans: List<Triple<Long, String, Int>>, val srMs: Long, val srAsc: Double?)
    private val calc = Async<Report>()
    var open = -1

    override fun onOpen(app: NojumApp) { PlaceStore.init(app.s); if (ChartPage.a.jdn == 0) ChartPage.a.jdn = Jalali.toJdn(1370, 1, 1) }

    private fun birthMs(): Long { val p = ChartPage.a; val pl = p.place ?: PlaceStore.current; val z = try { ZoneId.of(pl.tz) } catch (_: Exception) { FT.TEHRAN }
        return FT.localDate(p.jdn).atTime(if (p.timeKnown) p.h else 12, if (p.timeKnown) p.m else 0).atZone(z).toInstant().toEpochMilli() }

    private fun compute(): Report {
        val p = ChartPage.a; val c = ChartPage.chart(p, false).first; val ms = birthMs()
        val sunH = c.houseOf(c.bodies[Body.SUN]!!); val day = if (c.asc != null) sunH in 7..12 else true
        val digs = Classic.SEVEN.map { Classic.dignity(c, it, day) }
        val a = c.asc; val sun = c.bodies[Body.SUN]!!; val moon = c.bodies[Body.MOON]!!
        val pof = a?.let { Zodiac.norm(if (day) it + moon - sun else it + sun - moon) }
        val spi = a?.let { Zodiac.norm(if (day) it + sun - moon else it + moon - sun) }
        val now = Feat.now; val to = now + 2 * 365L * 86_400_000L
        val pts = ArrayList<Pair<String, Double>>(); pts += "خورشید" to sun; pts += "ماه" to moon; pts += "زهره" to c.bodies[Body.VENUS]!!
        if (a != null) pts += "طالع" to a; c.mc?.let { pts += "وسط‌السماء" to it }
        val tr = ArrayList<Triple<Long, String, Int>>()
        for ((bn, b) in listOf("مشتری" to AB.JUPITER, "زحل" to AB.SATURN)) for ((pn, pl) in pts)
            for ((t, ang) in Classic.transits(b, pl, now, to)) tr += Triple(t, "$bn ${when (ang) { 0 -> "مقارن"; 90 -> "مربع"; 120 -> "مثلث"; else -> "مقابل" }} $pn", if (b == AB.JUPITER) (if (ang == 90 || ang == 180) 0 else 2) else (if (ang == 120) 0 else -2))
        tr.sortBy { it.first }
        // solar return (this year's)
        val year = FT.zdt(now).year
        var sr = FT.localDate(p.jdn).withYear(year).atStartOfDay(FT.zone()).toInstant().toEpochMilli()
        repeat(6) { val sp = Ephemeris.position(AB.SUN, sr, true); var d = sun - sp.lonDeg; if (d > 180) d -= 360; if (d < -180) d += 360; sr += (d / sp.lonSpeedDegPerDay * 86_400_000L).toLong() }
        val pl = PlaceStore.current
        val srAsc = try { Houses.compute(sr, Observer(pl.lat, pl.lon, 0.0), HouseSystem.PLACIDUS).ascendantDeg } catch (_: Exception) { null }
        return Report(c, ms, day, digs, pof, spi, tr, sr, srAsc)
    }

    private fun lordOf(c: NatalChart, h: Int) = Classic.RULER[c.houseSign(h)]

    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        val p = ChartPage.a; val pl = p.place ?: PlaceStore.current
        out += FW.hero("زایچه‌ی دقیق (روش کلاسیک)", "قوت هر سیاره با عدد، صاحب هر خانه، حکم هر موضوع با دلیل، و زمان‌بندی سال‌ها", "star", FW.VIOLET)
        out += FW.card(
            FW.field("تاریخ تولد", FT.jLong(p.jdn), "calendar") { val j = Jalali.fromJdn(p.jdn); FPick.date(app, "تاریخ تولد", 0, j.year, j.month, j.day) { y, m, d -> p.jdn = Jalali.toJdn(y, m, clampDay(d, Jalali.monthLength(y, m))); refresh() } },
            SelChips(listOf("ساعت را می‌دانم", "ساعت را نمی‌دانم"), if (p.timeKnown) 0 else 1) { p.timeKnown = it == 0; refresh() },
            *(if (p.timeKnown) arrayOf<Node>(FW.field("ساعت تولد", Fa.time(p.h, p.m), "clock", Theme.accent2) { FPick.time(app, "ساعت تولد", p.h, p.m) { h, m -> p.h = h; p.m = m; refresh() } }) else emptyArray()),
            FW.field("محل تولد", pl.name, "pin", FW.VIOLET) { FPick.place(app, "محل تولد") { pp -> p.place = PlaceStore.Cur(pp.id, pp.displayName, pp.subtitleFa, pp.lat, pp.lon, (pp.elevation ?: 0).toDouble(), pp.tz, pp.countryCode); refresh() } })
        val key = ChartPage.key(p)
        calc.load(key, root = { root }) { compute() }
        val r = calc.data
        if (r == null || calc.key != key) { out += if (calc.error != null) FW.errorCard("محاسبه ناموفق بود", calc.error ?: "") else FW.loading("محاسبه‌ی زایچه و زمان‌بندی…"); return out }
        if (!p.timeKnown) out += FW.note("بدون ساعت تولد، طالع، خانه‌ها، سهم‌ها و انتهاها محاسبه‌پذیر نیستند؛ خانه‌ها از برج خورشید گرفته شده‌اند و بسیاری از احکام پایین تقریبی‌اند.", 1, FW.AMBER, 12.5f)
        val c = r.c
        // 1) strength table
        val maxAbs = r.digs.maxOf { abs(it.total) }.coerceAtLeast(10)
        out += FW.card(FW.title("قوت سیارات (عدد)", "${if (r.day) "زایچه‌ی روزانه" else "زایچه‌ی شبانه"} · جمع حظوظ ذاتی و عرضی"), Custom(r.digs.size * 44f) { g, w, _ ->
            for ((i, d) in r.digs.withIndex()) { val y = i * 44f + 22f; val col = SaadArt.PC[d.b] ?: -1
                g.text("${d.b.fa}${if (d.retro) " ℞" else ""}", w, y - 6f, 13.5f, Theme.TEXT, 1, 2)
                g.text("${Zodiac.SIGNS[Zodiac.sign(d.lon)]} ${FT.deg(Zodiac.degInSign(d.lon))} · خ${Fa.d(d.house)}", w, y + 12f, 10.5f, Theme.TEXT3, 1, 0)
                val bx = w * .52f; val mid = bx / 2; val bw = mid * abs(d.total) / maxAbs
                g.rrect(0f, y - 5f, bx, 10f, 5f, 0x14FFFFFF)
                if (d.total >= 0) g.rrect(mid, y - 5f, bw, 10f, 5f, C.a(Theme.GREEN, .85f)) else g.rrect(mid - bw, y - 5f, bw, 10f, 5f, C.a(Theme.RED, .85f))
                g.line(mid, y - 9f, mid, y + 9f, 1f, 0x55FFFFFF)
                g.text("${if (d.total > 0) "+" else ""}${Fa.d(d.total)} ${d.label}", bx + 8f, y, 11f, col, -1, 1) }
        }, *r.digs.map { d -> FW.note("${d.b.fa}: " + d.parts.joinToString("، ") { "${it.first.removePrefix("◆ ")} ${if (it.second > 0) "+" else ""}${Fa.d(it.second)}" }, 1, Theme.TEXT3, 11f) }.toTypedArray())
        val strongest = r.digs.maxByOrNull { it.total }!!; val weakest = r.digs.minByOrNull { it.total }!!
        out += FW.card(FW.title("خلاصه‌ی روشن"), FW.kv(listOfNotNull(
            "قوی‌ترین سیاره" to "${strongest.b.fa} (${Fa.d(strongest.total)})", "ضعیف‌ترین سیاره" to "${weakest.b.fa} (${Fa.d(weakest.total)})",
            c.asc?.let { "طالع" to "${Zodiac.SIGNS[Zodiac.sign(it)]} ${FT.deg(Zodiac.degInSign(it))}" },
            c.asc?.let { "صاحب طالع" to "${lordOf(c, 1).fa} در خانه‌ی ${Fa.d(c.houseOf(c.bodies[lordOf(c, 1)]!!))}" },
            r.pof?.let { "سهم سعادت" to "${Zodiac.SIGNS[Zodiac.sign(it)]} ${FT.deg(Zodiac.degInSign(it))} · خانه‌ی ${Fa.d(c.houseOf(it))}" },
            r.spirit?.let { "سهم غیب (روح)" to "${Zodiac.SIGNS[Zodiac.sign(it)]} · خانه‌ی ${Fa.d(c.houseOf(it))}" }), rowH = 36f),
            FW.note("${strongest.b.fa} بیشترین توان را دارد؛ امور منسوب به آن (${Classic.PROF[strongest.b]}) و خانه‌هایی که صاحبشان است، آسان‌تر به ثمر می‌رسند. " +
                "${weakest.b.fa} ضعیف است؛ امور آن دیرتر و با زحمت پیش می‌رود.", 1, Theme.TEXT2, 12.5f))
        // 2) topics with verdicts
        val topics = listOf(Triple("ازدواج و همسر", 7, Body.VENUS), Triple("شغل و جایگاه", 10, Body.SUN), Triple("مال و درآمد", 2, Body.JUPITER),
            Triple("سلامت", 6, Body.MARS), Triple("سفر و مهاجرت", 9, Body.JUPITER), Triple("فرزند", 5, Body.JUPITER), Triple("تحصیل و دانش", 3, Body.MERCURY), Triple("خانه و ملک", 4, Body.SATURN))
        for ((ti, t) in topics.withIndex()) out += topicCard(ti, t.first, t.second, t.third, r)
        // 3) house lords
        out += FW.card(FW.title("صاحب هر خانه کجاست؟", "زنجیره‌ی خانه‌ها: موضوع هر خانه به کجا گره خورده"), RowList((1..12).map { h ->
            val l = lordOf(c, h); val lh = c.houseOf(c.bodies[l]!!); val d = r.digs.first { it.b == l }
            RowList.Row4("خانه‌ی ${Fa.d(h)} (${Classic.TOPIC[h - 1].substringBefore('،')}) ← ${l.fa} در خانه‌ی ${Fa.d(lh)}",
                "${Classic.TOPIC[h - 1].substringBefore('،')} از راه «${Classic.TOPIC[lh - 1]}»", d.label, if (d.total >= 0) Theme.GREEN else Theme.RED, if (d.total >= 0) Theme.GREEN else Theme.RED) }, 58f))
        // 4) timing
        val ageY = ((Feat.now - r.birthMs) / (365.2422 * 86_400_000.0)).toInt()
        val profH = ageY % 12 + 1; val profSign = (c.houseSign(1) + ageY) % 12; val loy = Classic.RULER[profSign]
        val fd = Classic.firdar(r.birthMs, r.day, Feat.now)
        out += FW.card(FW.title("زمان‌بندی سال جاری", "سن ${Fa.d(ageY)} سال"), FW.kv(listOf(
            "انتهای سالانه (پروفکشن)" to "خانه‌ی ${Fa.d(profH)} · ${Zodiac.SIGNS[profSign]}", "صاحب سال (کدخدا)" to loy.fa,
            "فِردار" to "${fd.first} / ${fd.second}", "تا پایان دوره‌ی فرعی" to FT.jShort(FT.jdnOf(fd.third.second)),
            "تحویل سال شخصی (بازگشت خورشید)" to "${FT.jShort(FT.jdnOf(r.srMs))} ${FT.hm(r.srMs)}",
            "طالع بازگشت خورشید" to (r.srAsc?.let { "${Zodiac.SIGNS[Zodiac.sign(it)]} (به افق ${PlaceStore.current.name})" } ?: "—")), rowH = 36f),
            FW.note("امسال موضوع «${Classic.TOPIC[profH - 1]}» فعال است و ${loy.fa} کدخدای سال است؛ ${loy.fa} در زایچه‌ی شما «${r.digs.first { it.b == loy }.label}» است، پس امسال این موضوع " +
                (if (r.digs.first { it.b == loy }.total >= 0) "روان‌تر و پربارتر" else "با کندی و نیاز به صبر") + " پیش می‌رود.", 1, Theme.TEXT, 13f))
        if (r.trans.isNotEmpty()) out += FW.card(FW.title("گذرهای مهم ۲ سال آینده", "مشتری و زحل بر نقاط حساس زایچه (تاریخ دقیق)"),
            RowList(r.trans.take(24).map { (t, s, tone) -> RowList.Row4(s, "${FT.jLong(FT.jdnOf(t))}", if (t < Feat.now) "گذشته" else FT.dur(t - Feat.now).substringBefore(" و"),
                if (tone > 0) Theme.GREEN else if (tone < 0) Theme.RED else FW.AMBER) }, 54f))
        out += FW.pills(listOf("نمودار چرخ زایچه" to { Feat.openFeature(app, "chart") }, "سعد و نحس" to { Feat.openFeature(app, "saadnahs") }))
        out += FW.tradNote("احکام نجوم کلاسیک (بطلمیوس، ابومعشر، بیرونی)؛ تفسیر سنتی است، نه پیش‌بینی قطعی.")
        return out
    }

    private fun topicCard(i: Int, title: String, house: Int, karaka: Body, r: Report): Node {
        val c = r.c; val lord = lordOf(c, house); val ld = r.digs.first { it.b == lord }; val kd = r.digs.first { it.b == karaka }
        val inside = Classic.SEVEN.filter { c.houseOf(c.bodies[it]!!) == house }
        var score = 0.0; val why = ArrayList<Pair<String, Int>>()
        fun add(t: String, v: Int) { score += v; why += t to v }
        add("صاحب خانه‌ی ${Fa.d(house)} (${lord.fa}) ${ld.label} است و در خانه‌ی ${Fa.d(ld.house)} نشسته", (ld.total / 3.0).roundToInt().coerceIn(-3, 3))
        if (ld.house in listOf(6, 8, 12)) add("صاحب خانه در خانه‌ی سقوط (${Fa.d(ld.house)}) افتاده", -2)
        if (ld.house in listOf(1, 10, 7, 4)) add("صاحب خانه در وتد (زاویه) است", 2)
        add("دلیل طبیعی موضوع (${karaka.fa}) ${kd.label}", (kd.total / 4.0).roundToInt().coerceIn(-2, 2))
        for (b in inside) add("${b.fa} درون خانه‌ی ${Fa.d(house)}", when (b) { in Classic.BENEFIC -> 2; in Classic.MALEFIC -> if (r.digs.first { it.b == b }.total > 3) -1 else -2; else -> 0 })
        // hard aspects from malefics to the house lord
        for (m in Classic.MALEFIC) if (m != lord) { val sep = Zodiac.sep(c.bodies[m]!!, c.bodies[lord]!!); if (abs(sep - 90) < 6 || abs(sep - 180) < 6 || sep < 6) add("${m.fa} با صاحب خانه نظر سخت دارد", -1) }
        for (b in Classic.BENEFIC) if (b != lord) { val sep = Zodiac.sep(c.bodies[b]!!, c.bodies[lord]!!); if (abs(sep - 120) < 6 || abs(sep - 60) < 5 || sep < 6) add("${b.fa} به صاحب خانه نظر نیک دارد", 1) }
        val tier = when { score >= 3 -> "قوی و روشن" to Theme.GREEN; score >= 0 -> "متوسط" to FW.AMBER; else -> "دشوار؛ با تأخیر" to Theme.RED }
        val lines = ArrayList<String>()
        when (house) {
            7 -> {
                val sat = Classic.MALEFIC.contains(Body.SATURN) && (c.houseOf(c.bodies[Body.SATURN]!!) == 7 || abs(Zodiac.sep(c.bodies[Body.SATURN]!!, c.bodies[Body.VENUS]!!) - 90) < 6)
                lines += if (sat) "زحل با خانه‌ی هفتم یا زهره درگیر است: ازدواج دیرتر از معمول یا با فرد مسن‌تر/جدی‌تر." else if (score >= 3) "نشانه‌های ازدواج نسبتاً روان و به‌موقع." else "ازدواج با انتخاب و سنجش بیشتری همراه است."
                lines += "آشنایی با همسر از راه «${Classic.TOPIC[ld.house - 1]}» محتمل‌تر است (صاحب خانه‌ی هفتم در خانه‌ی ${Fa.d(ld.house)})."
                lines += "ویژگی همسر به سبک ${Zodiac.SIGNS[c.houseSign(7)]} و ${lord.fa}: " + Classic.PROF[lord]!!.split("، ").take(2).joinToString(" و ") + " در کار یا طبع او دیده می‌شود."
                val ages = (1..6).map { 6 + 12 * it - 12 }.filter { it >= 18 }.take(4)
                lines += "سال‌هایی که خانه‌ی هفتم فعال می‌شود (انتها): سن ${ages.joinToString("، ") { Fa.d(it) }}"
                val jup = r.trans.filter { it.second.startsWith("مشتری") && (it.second.endsWith("زهره") || it.second.endsWith("طالع")) && it.first > Feat.now }.take(2)
                if (jup.isNotEmpty()) lines += "پنجره‌های مستعد پیش رو: " + jup.joinToString("، ") { FT.jShort(FT.jdnOf(it.first)) }
            }
            10 -> {
                val mc = c.mcSign(); lines += "وسط‌السماء در ${Zodiac.SIGNS[mc]} با صاحب ${Classic.RULER[mc].fa}: زمینه‌های مناسب — ${Classic.PROF[Classic.RULER[mc]]}."
                val in10 = inside.firstOrNull(); if (in10 != null) lines += "${in10.fa} در خانه‌ی دهم: ${Classic.PROF[in10]}."
                lines += "قوی‌ترین سیاره (${r.digs.maxByOrNull { it.total }!!.b.fa}) هم مسیر حرفه‌ای را تقویت می‌کند: ${Classic.PROF[r.digs.maxByOrNull { it.total }!!.b]}."
                lines += when (Zodiac.elem(mc)) { 0 -> "سبک کار: پیشرو، رهبری، تصمیم سریع."; 1 -> "سبک کار: پایدار، مالی و عملی."; 2 -> "سبک کار: ارتباطی، فکری و فناورانه."; else -> "سبک کار: مراقبتی، روان‌شناختی، خلاقانه." }
            }
            2 -> { lines += "درآمد از راه «${Classic.TOPIC[ld.house - 1]}» (صاحب خانه‌ی دوم در خانه‌ی ${Fa.d(ld.house)})."
                r.pof?.let { lines += "سهم سعادت در خانه‌ی ${Fa.d(c.houseOf(it))}: بخت مالی بیش از همه در «${Classic.TOPIC[c.houseOf(it) - 1]}» است." }
                lines += if (kd.total >= 3) "مشتری قوی است: گشایش مالی با اعتبار و سخاوت." else "مشتری قوی نیست: پس‌انداز منظم مهم‌تر از ریسک است." }
            6 -> { val el = IntArray(4); for (b in Classic.SEVEN) el[Zodiac.elem(Zodiac.sign(c.bodies[b]!!))]++
                val dom = el.indices.maxByOrNull { el[it] }!!
                lines += "مزاج غالب: ${listOf("صفراوی (گرم و خشک)", "سوداوی (سرد و خشک)", "دموی (گرم و تر)", "بلغمی (سرد و تر)")[dom]}."
                lines += "عضو حساس سنتی: ${listOf("سر", "گلو", "شانه و ریه", "سینه و معده", "قلب و پشت", "روده", "کلیه و کمر", "دستگاه تناسلی", "ران و کبد", "زانو و استخوان", "ساق و گردش خون", "پا")[c.houseSign(6)]} (برج خانه‌ی ششم)."
                if (inside.any { it in Classic.MALEFIC }) lines += "سیاره‌ی نحس در خانه‌ی ششم: مراقبت پیشگیرانه و چکاپ منظم توصیه می‌شود." }
            9 -> lines += if (inside.isNotEmpty() || ld.house in listOf(9, 3, 12)) "نشانه‌های سفر دور یا زندگی در جای دیگر پررنگ است." else "سفرهای دور بیشتر کاری یا آموزشی است تا مهاجرت."
            5 -> lines += if (score >= 2) "نشانه‌ی فرزند و شادی از فرزندان روشن است." else "موضوع فرزند با برنامه‌ریزی یا تأخیر همراه است."
            3 -> lines += "عطارد ${kd.label} است: " + if (kd.total >= 3) "یادگیری سریع، استعداد زبان و حساب." else "یادگیری با تمرین و تکرار بهتر می‌نشیند."
            4 -> lines += "خانه و ملک از راه «${Classic.TOPIC[ld.house - 1]}»؛ " + if (score >= 2) "خرید ملک در زندگی محتمل است." else "ملک دیرتر یا با شراکت."
        }
        val isOpen = open == i
        val head = Custom(46f, { open = if (open == i) -1 else i; refresh() }) { g, w, h ->
            g.text(title, w, h / 2 - 8f, 15f, Theme.TEXT, 1, 2); g.text("خانه‌ی ${Fa.d(house)} · صاحب: ${lord.fa}", w, h / 2 + 12f, 11f, Theme.TEXT3, 1, 0)
            val tw = g.textWidth(tier.first, 12f, 2) + 22f
            g.rrect(30f, h / 2 - 13f, tw, 26f, 13f, C.a(tier.second, .16f)); g.text(tier.first, 30f + tw / 2, h / 2, 12f, tier.second, 0, 2)
            g.save(); g.translate(12f, h / 2); g.rotate(if (isOpen) -90f else 0f); Icons.draw(g, "chevron", 0f, 0f, 16f, Theme.TEXT3, 1.8f); g.restore()
        }
        val items = arrayListOf<Node>(head)
        items += lines.map { FW.note("• $it", 1, Theme.TEXT, 13f) }
        if (isOpen) { items += FW.title("دلایل امتیاز (${FT.num(score, 0)})"); items += why.map { FW.note("${if (it.second > 0) "＋" else if (it.second < 0) "－" else "·"} ${it.first}", 1, if (it.second > 0) Theme.GREEN else if (it.second < 0) Theme.RED else Theme.TEXT3, 12f) } }
        else items += FW.note("برای دیدن دلایل بزنید", 0, Theme.TEXT3, 10.5f)
        return GlassCard(Column(items, gap = 6f), pad = 14f, glow = tier.second)
    }
}
