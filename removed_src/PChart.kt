package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.astro.Ephemeris
import ir.nojum.calendar.astro.HouseSystem
import ir.nojum.calendar.astro.Houses
import ir.nojum.calendar.astro.Observer
import ir.nojum.calendar.cal.Jalali
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.ikh.AspectKind
import ir.nojum.calendar.ikh.Body
import ir.nojum.calendar.ikh.Natal
import ir.nojum.calendar.ikh.NatalChart
import ir.nojum.calendar.ikh.NatalReport
import ir.nojum.calendar.ikh.Zodiac
import java.time.ZoneId
import kotlin.math.*

/** Birth data for one person. */
class Birth(var jdn: Int, var h: Int, var m: Int, var timeKnown: Boolean, var place: PlaceStore.Cur?, var name: String)

/** chart: birth chart wheel, planet table, 9-section traditional reading; couple compatibility (synastry). */
object ChartPage : FPage() {
    var tab = 0
    val a = Birth(0, 12, 0, true, null, "نفر نخست")
    val b = Birth(0, 12, 0, true, null, "نفر دوم")
    private val cache = HashMap<String, Pair<NatalChart, NatalReport?>>()
    private val calc = Async<Pair<NatalChart, NatalReport?>>()
    private val syn = Async<Natal.SynastryReport>()
    var openSec = 0

    val ELEM_COL = intArrayOf(0xFFFF7A59.toInt(), 0xFF8BD66B.toInt(), 0xFFFFD86B.toInt(), 0xFF6FB6FF.toInt())

    override fun onOpen(app: NojumApp) {
        PlaceStore.init(app.s)
        if (a.jdn == 0) a.jdn = Jalali.toJdn(1370, 1, 1); if (b.jdn == 0) b.jdn = Jalali.toJdn(1372, 6, 15)
    }

    fun key(p: Birth): String { val pl = p.place ?: PlaceStore.current; return "${p.jdn}|${p.h}|${p.m}|${p.timeKnown}|${pl.lat}|${pl.lon}|${pl.tz}" }

    /** Computes the chart (ephemeris + houses) for a birth; cached. */
    fun chart(p: Birth, withReport: Boolean): Pair<NatalChart, NatalReport?> {
        val k = key(p) + withReport
        synchronized(cache) { cache[k]?.let { return it } }
        val pl = p.place ?: PlaceStore.current
        val z = try { ZoneId.of(pl.tz) } catch (_: Exception) { FT.TEHRAN }
        val ms = FT.localDate(p.jdn).atTime(if (p.timeKnown) p.h else 12, if (p.timeKnown) p.m else 0).atZone(z).toInstant().toEpochMilli()
        val bodies = LinkedHashMap<Body, Double>(); val retro = HashSet<Body>()
        for (bd in Body.values()) { val pos = Ephemeris.position(ir.nojum.calendar.astro.Body.valueOf(bd.name), ms); bodies[bd] = pos.lonDeg; if (pos.retrograde) retro += bd }
        val c = if (p.timeKnown) { val hc = Houses.compute(ms, Observer(pl.lat, pl.lon, 0.0), HouseSystem.PLACIDUS); NatalChart(bodies, hc.ascendantDeg, hc.mcDeg, hc.cusps.toList(), retro) }
                else NatalChart(bodies, retrograde = retro)
        val r = if (withReport) Natal.interpret(c) else null
        val res = c to r
        synchronized(cache) { if (cache.size > 20) cache.clear(); cache[k] = res }
        return res
    }

    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += TabBar(listOf("زایچه‌ی تولد", "سازگاری زوج"), tab) { tab = it; refresh() }
        if (tab == 0) natal(app, out) else couple(app, out)
        out += FW.tradNote(Natal.label.take(70).ifBlank { "احکام نجوم سنتی؛ جنبه‌ی علمی ندارد." })
        out += FW.attribution("مواضع سیارات: VSOP87 و ELP/MPP02 (محاسبه‌ی آفلاین) · خانه‌ها: پلاسیدوس · منطقة‌البروج استوایی")
        return out
    }

    private fun inputs(app: NojumApp, p: Birth, title: String): Node {
        val pl = p.place ?: PlaceStore.current
        val items = arrayListOf<Node>(FW.title(title),
            FW.field("تاریخ تولد (شمسی)", FT.jLong(p.jdn), "calendar") { val j = Jalali.fromJdn(p.jdn); FPick.date(app, "تاریخ تولد", 0, j.year, j.month, j.day) { y, m, d -> p.jdn = Jalali.toJdn(y, m, clampDay(d, Jalali.monthLength(y, m))); refresh() } },
            SelChips(listOf("ساعت تولد را می‌دانم", "ساعت را نمی‌دانم"), if (p.timeKnown) 0 else 1) { p.timeKnown = it == 0; refresh() })
        if (p.timeKnown) items += FW.field("ساعت تولد (به وقت محلی)", Fa.time(p.h, p.m), "clock", Theme.accent2) { FPick.time(app, "ساعت تولد", p.h, p.m) { h, m -> p.h = h; p.m = m; refresh() } }
        items += FW.field("محل تولد", pl.name + if (pl.sub.isNotEmpty()) "، " + pl.sub else "", "pin", FW.VIOLET) { FPick.place(app, "محل تولد") { pp -> p.place = PlaceStore.Cur(pp.id, pp.displayName, pp.subtitleFa, pp.lat, pp.lon, (pp.elevation ?: 0).toDouble(), pp.tz, pp.countryCode); refresh() } }
        return GlassCard(Column(items, gap = 10f), pad = 14f)
    }

    private fun natal(app: NojumApp, out: ArrayList<Node>) {
        out += inputs(app, a, "مشخصات تولد")
        calc.load(key(a), root = { root }) { chart(a, true) }
        val r = calc.data
        if (r == null || calc.key != key(a)) { out += if (calc.error != null) FW.errorCard("محاسبه ناموفق بود", calc.error ?: "") else FW.loading("محاسبه‌ی زایچه…"); return }
        val (c, rep) = r
        out += GlassCard(Column(arrayListOf(wheel(c, rep), legend()), gap = 8f), pad = 10f, glow = Theme.accent)
        out += summaryTiles(c)
        out += FW.card(FW.title("جدول سیارات", if (c.asc != null) "طالع ${Zodiac.SIGNS[Zodiac.sign(c.asc!!)]} ${FT.deg(Zodiac.degInSign(c.asc!!))} · وسط‌السماء ${Zodiac.SIGNS[c.mcSign()]}" else "بی‌ساعت تولد: خانه‌ها بر پایه‌ی برج خورشید"), planetTable(c), gap = 6f)
        if (rep != null) {
            out += elements(rep)
            for ((i, s) in rep.sections.withIndex()) out += section(i, s.title, s.paragraphs)
        }
    }

    private fun section(i: Int, title: String, paras: List<String>): Node {
        val open = i == openSec || openSec == -1
        val head = Custom(40f, { openSec = if (openSec == i) -2 else i; refresh() }) { g, w, h ->
            g.circle(w - 15f, h / 2, 15f, C.a(Theme.accent, .16f)); g.text(Fa.d(i + 1), w - 15f, h / 2, 13f, Theme.accent, 0, 2)
            g.text(g.ellip(title, w - 150f, 15f, 2), w - 40f, h / 2, 15f, Theme.TEXT, 1, 2)
            FW.tradBadge(g, 118f, h / 2)
            g.save(); g.translate(14f, h / 2); g.rotate(if (open) -90f else 0f); Icons.draw(g, "chevron", 0f, 0f, 18f, Theme.TEXT3, 1.8f); g.restore()
        }
        val items = arrayListOf<Node>(head)
        if (open) for (p in paras) if (p.isNotBlank()) items += Label(p, 13.5f, Theme.TEXT2, 0, 1, 1.75f)
        return GlassCard(Column(items, gap = 8f), pad = 14f)
    }

    private fun summaryTiles(c: NatalChart): Node {
        val sun = Zodiac.sign(c.bodies[Body.SUN]!!); val moon = Zodiac.sign(c.bodies[Body.MOON]!!)
        return FW.tiles(listOf(Triple("برج خورشید", Zodiac.SIGNS[sun], ELEM_COL[sun % 4]), Triple("برج ماه", Zodiac.SIGNS[moon], ELEM_COL[moon % 4]),
            Triple("طالع", c.asc?.let { Zodiac.SIGNS[Zodiac.sign(it)] } ?: "نامعلوم", c.asc?.let { ELEM_COL[Zodiac.sign(it) % 4] } ?: Theme.TEXT3)), 3, 66f, 17f)
    }

    private fun elements(rep: NatalReport): Node = FW.card(FW.title("عناصر و کیفیات", "سیاره‌ی غالب: ${rep.dominant.fa}"), Custom(118f) { g, w, _ ->
        val tot = max(1, rep.elementCounts.sum())
        for (i in 0 until 4) {
            val y = i * 24f + 4f; val bw = (w - 70f) * rep.elementCounts[i] / tot
            g.text(Zodiac.ELEM_FA[i], w, y + 8f, 12f, Theme.TEXT2, 1, 1)
            g.rrect(0f, y + 2f, w - 70f, 12f, 6f, 0x14FFFFFF); g.rrect(w - 70f - bw, y + 2f, bw, 12f, 6f, ELEM_COL[i])
            g.text(Fa.d(rep.elementCounts[i]), w - 76f - bw, y + 8f, 10.5f, Theme.TEXT, 1, 1)
        }
        val modes = listOf("منقلب", "ثابت", "ذوجسدین")
        g.text(modes.indices.joinToString("   ·   ") { "${modes[it]} ${Fa.d(rep.modeCounts.getOrElse(it) { 0 })}" }, w / 2, 110f, 12f, Theme.TEXT3, 0, 1)
    }, gap = 6f)

    private fun planetTable(c: NatalChart): Node = RowList(c.bodies.map { (bd, lon) ->
        val s = Zodiac.sign(lon); val dig = Natal.dignity(bd, s)
        RowList.Row4("${bd.fa} · ${FT.deg(Zodiac.degInSign(lon))} ${Zodiac.SIGNS[s]}", "خانه‌ی ${Fa.d(c.houseOf(lon))}" + (dig?.let { " · $it" } ?: ""),
            if (bd in c.retrograde) "رجعت" else null, ELEM_COL[s % 4], Theme.RED)
    }, 54f)

    private fun legend() = Custom(20f) { g, w, h ->
        val items = listOf("تثلیث/تسدیس" to Theme.GREEN, "تربیع/مقابله" to Theme.RED, "مقارنه" to FW.AMBER)
        var x = w
        for ((t, c) in items) { g.line(x - 18f, h / 2, x - 4f, h / 2, 2f, c); g.text(t, x - 24f, h / 2, 10.5f, Theme.TEXT3, 1, 0); x -= g.textWidth(t, 10.5f) + 44f }
    }

    /** Traditional wheel: ASC on the left, signs counter-clockwise, house cusps, planets, aspect lines. */
    private fun wheel(c: NatalChart, rep: NatalReport?) = object : Node() {
        override fun measure(width: Float): Float { w = width; h = width; return h }
        override fun draw(g: G2) {
            val asc = c.asc ?: (Zodiac.sign(c.bodies[Body.SUN]!!) * 30.0)
            val cx = w / 2; val cy = h / 2; val R = w / 2 - 4f
            fun ang(lon: Double) = Math.toRadians(180.0 + (lon - asc))
            fun px(lon: Double, r: Float) = cx + (cos(ang(lon)) * r).toFloat()
            fun py(lon: Double, r: Float) = cy - (sin(ang(lon)) * r).toFloat()
            fun scr(lon: Double) = (-(180.0 + lon - asc)).toFloat()
            g.radial(cx, cy, R, intArrayOf(0x20FFFFFF, 0x08FFFFFF, 0x00FFFFFF))
            // sign ring
            for (s in 0 until 12) {
                val col = ELEM_COL[s % 4]
                g.strokeArc(cx, cy, R - 16f, scr(s * 30.0 + 30), 30f, 30f, C.a(col, if (s % 2 == 0) .26f else .18f), false)
                g.line(px(s * 30.0, R), py(s * 30.0, R), px(s * 30.0, R - 32f), py(s * 30.0, R - 32f), 1f, 0x44FFFFFF)
                g.text(Zodiac.SIGNS[s], px(s * 30.0 + 15, R - 16f), py(s * 30.0 + 15, R - 16f), 10.5f, col, 0, 2)
            }
            g.strokeCircle(cx, cy, R, 1.2f, C.a(Theme.accent, .6f)); g.strokeCircle(cx, cy, R - 32f, 1f, 0x44FFFFFF)
            // degree ticks
            for (d in 0 until 360 step 5) g.line(px(d.toDouble(), R - 32f), py(d.toDouble(), R - 32f), px(d.toDouble(), R - 36f - if (d % 10 == 0) 3f else 0f), py(d.toDouble(), R - 36f - if (d % 10 == 0) 3f else 0f), .8f, 0x55FFFFFF)
            val inner = R * .42f
            g.strokeCircle(cx, cy, inner, 1f, 0x33FFFFFF)
            // houses
            val cusps = c.cusps ?: List(12) { (Zodiac.sign(asc) * 30.0) + it * 30.0 }
            for (i in 0 until 12) {
                val lon = cusps[i]; val major = i % 3 == 0
                g.line(px(lon, R - 36f), py(lon, R - 36f), px(lon, inner), py(lon, inner), if (major) 1.8f else .8f, if (major) C.a(Theme.accent, .8f) else 0x40FFFFFF)
                val nx = cusps[(i + 1) % 12]; var span = nx - lon; if (span < 0) span += 360.0
                g.text(Fa.d(i + 1), px(lon + span / 2, inner + 12f), py(lon + span / 2, inner + 12f), 9.5f, Theme.TEXT3, 0, 1)
            }
            if (c.asc != null) {
                g.text("طالع", px(asc - 6.0, R - 46f), py(asc - 6.0, R - 46f), 9f, Theme.accent, 0, 2)
                c.mc?.let { g.text("MC", px(it, R - 44f), py(it, R - 44f), 8.5f, Theme.accent, 0, 2) }
            }
            // aspects
            if (rep != null) for (x in rep.aspects) {
                val la = lonOf(c, x.a) ?: continue; val lb = lonOf(c, x.b) ?: continue
                val col = when (x.kind.nature) { "HARM" -> Theme.GREEN; "TENSE" -> Theme.RED; else -> FW.AMBER }
                if (x.kind == AspectKind.CONJ) continue
                g.line(px(la, inner - 4f), py(la, inner - 4f), px(lb, inner - 4f), py(lb, inner - 4f), 1.1f, C.a(col, .55f))
            }
            // planets with collision spreading
            val sorted = c.bodies.entries.sortedBy { Zodiac.norm(it.value - asc) }
            val disp = sorted.map { Zodiac.norm(it.value - asc) }.toMutableList()
            for (pass in 0 until 6) for (i in 1 until disp.size) if (disp[i] - disp[i - 1] < 11.0) disp[i] = disp[i - 1] + 11.0
            val rp = R - 58f
            for ((i, e) in sorted.withIndex()) {
                val lon = e.value; val dl = disp[i] + asc
                val col = ELEM_COL[Zodiac.sign(lon) % 4]
                g.line(px(lon, R - 36f), py(lon, R - 36f), px(dl, rp + 10f), py(dl, rp + 10f), .8f, 0x66FFFFFF)
                g.circle(px(lon, R - 36f), py(lon, R - 36f), 2.4f, col)
                g.radial(px(dl, rp), py(dl, rp), 13f, intArrayOf(C.a(col, .45f), C.a(col, 0f)))
                g.text(e.key.fa, px(dl, rp), py(dl, rp), 9.5f, Theme.TEXT, 0, 2)
                if (e.key in c.retrograde) g.text("ر", px(dl, rp - 13f), py(dl, rp - 13f), 8f, Theme.RED, 0, 2)
                g.circle(px(lon, inner - 4f), py(lon, inner - 4f), 2f, col)
            }
            g.circle(cx, cy, 20f, 0xCC0B0914.toInt()); g.strokeCircle(cx, cy, 20f, 1f, C.a(Theme.accent, .5f))
            Icons.draw(g, "star", cx, cy, 20f, Theme.accent, 1.6f)
        }
    }

    private fun lonOf(c: NatalChart, k: String): Double? = when (k) { "ASC" -> c.asc; "MC" -> c.mc; else -> try { c.bodies[Body.valueOf(k)] } catch (_: Exception) { null } }

    private fun couple(app: NojumApp, out: ArrayList<Node>) {
        out += inputs(app, a, "نفر نخست")
        out += inputs(app, b, "نفر دوم")
        val k = key(a) + "#" + key(b)
        syn.load(k, root = { root }) { Natal.synastry(chart(a, false).first, chart(b, false).first, "نفر نخست", "نفر دوم") }
        val s = syn.data
        if (s == null || syn.key != k) { out += if (syn.error != null) FW.errorCard("محاسبه ناموفق بود", syn.error ?: "") else FW.loading("سنجش سازگاری…"); return }
        out += GlassCard(Custom(190f) { g, w, h ->
            val cx = w / 2; val cy = 100f; val r = 74f; val frac = s.score / 100f
            val col = when { s.score >= 70 -> Theme.GREEN; s.score >= 50 -> FW.AMBER; else -> Theme.RED }
            g.radial(cx, cy, r + 40f, intArrayOf(C.a(col, .25f), C.a(col, 0f)))
            g.strokeArc(cx, cy, r, 150f, 240f, 12f, 0x18FFFFFF); g.strokeArc(cx, cy, r, 150f, 240f * frac, 12f, col)
            g.glowText(Fa.d(s.score), cx, cy - 6f, 44f, col, C.a(col, .6f), 14f, 0, 2)
            g.text("از ۱۰۰", cx, cy + 28f, 12f, Theme.TEXT3, 0, 0)
            g.text("امتیاز سازگاری سنتی", cx, h - 12f, 13.5f, Theme.TEXT, 0, 1)
        }, pad = 12f, glow = Theme.accent2)
        for (sec in s.sections) out += FW.textCard(sec.title, sec.paragraphs, true, Theme.accent2)
    }
}
