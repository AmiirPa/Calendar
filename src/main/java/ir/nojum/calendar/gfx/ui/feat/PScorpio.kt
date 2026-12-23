package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.astro.MoonInScorpio
import ir.nojum.calendar.astro.ScorpioMode
import ir.nojum.calendar.astro.TimeInterval
import ir.nojum.calendar.cal.Jalali
import ir.nojum.calendar.gfx.ui.*
import kotlin.math.*

/** scorpio: upcoming moon-in-Scorpio periods (zodiacal sign / IAU constellation) for the next 12 months. */
object ScorpioPage : FPage() {
    var mode = 0
    private val data = arrayOf(Async<List<TimeInterval>>(), Async<List<TimeInterval>>())
    private const val DAY = 86_400_000L

    /** Intervals around [from] for one year (cached per mode & day). Blocking — call off the UI thread. */
    private val yearCache = HashMap<String, List<TimeInterval>>()
    fun year(m: ScorpioMode, from: Long): List<TimeInterval> {
        val k = "$m|${from / DAY}"
        synchronized(yearCache) { yearCache[k]?.let { return it } }
        val r = MoonInScorpio.intervals(from - 3 * DAY, from + 368 * DAY, m)
        synchronized(yearCache) { yearCache[k] = r }
        return r
    }

    override fun onOpen(app: NojumApp) { PlaceStore.init(app.s) }
    private var mInfo: ir.nojum.calendar.astro.MoonInfo? = null; private var mAt = 0L
    fun moonInfo(): ir.nojum.calendar.astro.MoonInfo { val n = Feat.now; if (mInfo == null || n - mAt > 600_000L) { mInfo = ir.nojum.calendar.astro.Lunar.info(n); mAt = n }; return mInfo!! }

    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += TabBar(listOf("برج عقرب", "صورت فلکی عقرب"), mode) { mode = it; refresh() }
        val m = if (mode == 0) ScorpioMode.SIGN else ScorpioMode.CONSTELLATION
        val now = Feat.now
        val a = data[mode]
        a.load(now / (6 * 3_600_000L), root = { root }) { year(m, FT.midnight(FT.todayJdn())) }
        val list = a.data
        if (list == null) { out += if (a.error != null) FW.errorCard("محاسبه ناموفق بود", a.error ?: "") else FW.loading("محاسبه‌ی دقیق زمان‌ها برای ۱۲ ماه آینده…", 110f); return out }
        val cur = list.firstOrNull { now >= it.startMs && now < it.endMs }
        val next = list.firstOrNull { it.startMs > now }
        expireAt(cur?.endMs ?: next?.startMs)   // review 3-L16: the status follows the clock
        out += status(cur, next)
        // v12.0.4 view modes: «همه» · «فهرست بازه‌ها» · «نمای سالانه»
        val view = app.s.kv.int("sco.view", 0).coerceIn(0, 2)
        out += SelChips(listOf("همه", "فهرست بازه‌ها", "نمای سالانه"), view) { app.s.kv.put("sco.view", it); refresh() }
        if (view != 1) out += calendarStrip(list)
        val z = FT.zone()
        val upcoming = list.filter { it.endMs > now }
        if (view != 2) out += FW.card(FW.title("بازه‌های پیش‌رو", "به وقت ${PlaceStore.current.name} · ${Fa.d(upcoming.size)} بار در ۱۲ ماه"),
            RowList(upcoming.map { iv ->
                val sj = FT.jdnOf(iv.startMs, z); val ej = FT.jdnOf(iv.endMs, z)
                RowList.Row4("از ${FT.jLong(sj).substringBeforeLast(' ')} · ${FT.hm(iv.startMs, z)}", "تا ${FT.jLong(ej).substringBeforeLast(' ')} · ${FT.hm(iv.endMs, z)}",
                    "${Fa.d(((iv.endMs - iv.startMs) / 3_600_000.0).roundToInt())} ساعت", if (iv === cur) Theme.RED else C.a(Theme.RED, .7f), Theme.TEXT2, iv === cur)
            }, 60f), gap = 6f)
        out += FW.card(FW.title("دو شیوه‌ی محاسبه"),
            FW.note("برجی: طول دایره‌البروجی ماه میان ۲۱۰ تا ۲۴۰ درجه (روش رایج تقویم‌های ایرانی، حدود دو و نیم روز در هر ماه قمری).", 1, Theme.TEXT2, 12.5f),
            FW.note("صورت فلکی: ماه درون مرزهای رسمی صورت فلکی Scorpius (اتحادیه بین‌المللی نجوم)؛ کوتاه‌تر است، چون ماه بیشتر در صورت فلکی حوا (مارافسای) سیر می‌کند.", 1, Theme.TEXT2, 12.5f),
            FW.note("زمان‌ها زمین‌مرکزی و با دقت چند ثانیه محاسبه شده‌اند.", 1))
        out.addAll(ScorpioExtra.cards(this))
        out += FW.tradNote("در سنت، هنگام قمر در عقرب از عقد، سفر و آغاز کار پرهیز می‌شود.")
        return out
    }

    /** v10 status card: ring and text are two MEASURED columns (ring | text) when the text fits beside the ring, otherwise the ring
     *  sits above the text (narrow phones / large font). The ring is labelled so its meaning is clear. No text crosses the ring. */
    private fun status(cur: TimeInterval?, next: TimeInterval?) = GlassCard(StatusNode(cur, next), pad = 14f, glow = if (cur != null) Theme.RED else Theme.GREEN)
    private class StatusNode(val cur: TimeInterval?, val next: TimeInterval?) : Node() {
        private var stacked = false; private val RING = 132f
        private fun lines(): List<Triple<String, Float, Int>> {   // text, size, weight
            val now = Feat.now; val z = FT.zone(); val out = ArrayList<Triple<String, Float, Int>>()
            out += Triple(if (cur != null) "قمر در عقرب است" else "قمر در عقرب نیست", 21f, 2)
            if (cur != null) { out += Triple("تا پایان: ${FT.dur(cur.endMs - now)}", 14f, 1); out += Triple("خروج: ${FT.jNoYear(FT.jdnOf(cur.endMs, z))}، ساعت ${FT.hm(cur.endMs, z)}", 12.5f, 0) }
            else if (next != null) { out += Triple("تا ورود بعدی: ${FT.dur(next.startMs - now)}", 14f, 1)
                out += Triple("ورود: ${FT.jNoYear(FT.jdnOf(next.startMs, z))}، ساعت ${FT.hm(next.startMs, z)}", 12.5f, 0)
                out += Triple("خروج: ${FT.jNoYear(FT.jdnOf(next.endMs, z))}، ساعت ${FT.hm(next.endMs, z)}", 12.5f, 0) }
            return out
        }
        private fun lh(sz: Float) = sz * 1.75f
        override fun measure(width: Float): Float {
            w = width; val g = Measure.g; val ls = lines()
            val need = ls.maxOf { (t, sz, wt) -> g?.textWidth(t, sz, wt) ?: t.length * sz * .55f }
            stacked = need > w - RING - 20f
            val textH = ls.sumOf { lh(it.second).toDouble() }.toFloat()
            h = if (stacked) RING + 22f + 12f + textH else maxOf(RING + 22f, textH) + 4f
            return h
        }
        override fun draw(g: G2) {
            val now = Feat.now; val inS = cur != null; val col = if (inS) Theme.RED else Theme.GREEN
            val cx = if (stacked) w / 2 else RING / 2; val cy = RING / 2; val rr = 56f
            g.radial(cx, cy, RING / 2 + 8f, intArrayOf(C.a(col, .28f), C.a(col, 0f)))
            g.strokeCircle(cx, cy, rr, 7f, if (Theme.isLight) 0x163A3F8F else 0x16FFFFFF)
            val frac = if (cur != null) (now - cur.startMs).toFloat() / (cur.endMs - cur.startMs) else next?.let { 1f - ((it.startMs - now).toFloat() / (27.32f * DAY)).coerceIn(0f, 1f) } ?: 0f
            g.strokeArc(cx, cy, rr, -90f, 360f * frac.coerceIn(0f, 1f), 7f, col)
            val mi = ScorpioPage.moonInfo(); g.planet("tex/moon.webp", cx, cy, 30f, if (mi.waxing) 0f else 180f, mi.illumination.toFloat())
            g.text(if (inS) "سپری‌شده از این دوره" else "پیشرفت تا ورود بعدی", cx, RING + 11f, 10.5f, Theme.TEXT3, 0, 0)
            val ls = lines(); val right = w
            var y = if (stacked) RING + 22f + 12f else ((h - ls.sumOf { lh(it.second).toDouble() }.toFloat()) / 2f).coerceAtLeast(0f)
            for ((i, l) in ls.withIndex()) { val (t, sz, wt) = l; val yy = y + lh(sz) / 2
                val c = if (i == 0) col else if (i == 1) Theme.TEXT else Theme.TEXT2
                if (stacked) { if (i == 0) g.glowText(t, w / 2, yy, sz, c, C.a(c, .5f), 8f, 0, wt) else g.text(t, w / 2, yy, sz, c, 0, wt) }
                else { if (i == 0) g.glowText(t, right, yy, sz, c, C.a(c, .5f), 8f, 1, wt) else g.text(t, right, yy, sz, c, 1, wt) }
                y += lh(sz) }
            Ui.ambient()
        }
    }

    /** 12 Jalali-month rows, each a bar of days with the Scorpio spans in red. v10: the label column is MEASURED (longest month
     *  label + gap), bars are clipped to their rounded track, axis captions use TEXT2 (AA contrast). */
    private fun calendarStrip(list: List<TimeInterval>): Node {
        val z = FT.zone(); val j0 = Jalali.fromJdn(FT.todayJdn())
        val months = (0 until 12).map { k -> var y = j0.year; var m = j0.month + k; while (m > 12) { m -= 12; y++ }; y to m }
        val labels = months.map { (y, m) -> "${Fa.months[m - 1]} ${Fa.d(y)}" }
        val RH = 28f
        return FW.card(FW.title("نمای سالانه", "هر ردیف یک ماه؛ بخش قرمز = ماه در عقرب"), Custom(months.size * RH + 24f) { g, w, _ ->
            val lw = labels.maxOf { g.textWidth(it, 11.5f, 0) } + 12f; val bw = w - lw; val now = Feat.now
            val track = if (Theme.isLight) 0xFFE9E8F4.toInt() else 0x1FFFFFFF
            for ((i, ym) in months.withIndex()) {
                val (y, m) = ym; val len = Jalali.monthLength(y, m); val t0 = FT.midnight(Jalali.toJdn(y, m, 1), z); val t1 = t0 + len * DAY
                val yy = i * RH + 8f; val cyy = yy + 6f
                g.text(labels[i], w, cyy, 11.5f, Theme.TEXT2, 1, 0)
                g.rrect(0f, yy, bw, 12f, 6f, track)
                g.save(); g.clipRRect(0f, yy, bw, 12f, 6f)
                for (d in listOf(10, 20)) { val x = bw - bw * d / len; g.line(x, yy, x, yy + 12f, .8f, if (Theme.isLight) 0x333A3F8F else 0x33FFFFFF) }
                for (iv in list) {
                    if (iv.endMs <= t0 || iv.startMs >= t1) continue
                    val a = ((max(iv.startMs, t0) - t0).toFloat() / (t1 - t0)); val b = ((min(iv.endMs, t1) - t0).toFloat() / (t1 - t0))
                    val x0 = bw - bw * b; val x1 = bw - bw * a
                    g.rrect(x0, yy, max(4f, x1 - x0), 12f, 6f, Theme.RED)
                }
                g.restore()
                if (now in t0 until t1) { val x = bw - bw * (now - t0).toFloat() / (t1 - t0); g.line(x, yy - 3f, x, yy + 15f, 2f, Theme.TEXT) }
            }
            val ay = months.size * RH + 12f
            g.text("آغاز ماه", bw, ay, 11f, Theme.TEXT2, 1, 0); g.text("پایان ماه", 0f, ay, 11f, Theme.TEXT2, -1, 0)
        }, gap = 6f)
    }
}
