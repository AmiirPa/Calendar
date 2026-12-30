package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.astro.MoonInScorpio
import ir.nojum.calendar.astro.ScorpioMode
import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.cal.Hijri
import ir.nojum.calendar.cal.HijriMode
import ir.nojum.calendar.gfx.ui.*
import kotlin.math.cos
import kotlin.math.sin

/** Shia calendar: births, martyrdoms, eids and devotional days (day 0 = last day of the month). kind: 0 eid/joy, 1 birth, 2 martyrdom/mourning, 3 devotional, 4 historic. */
object ShiaCal {
    /** v12.0.5: every entry carries its source ([src]); loaded from assets/cal/shia_occ.tsv (tools12/shia_build.py):
     *  official calendar 1405 (time.ir / calendar.ut.ac.ir) + WikiShia «فهرست مناسبت‌های شیعه» rev. 1421807. Unsourced v3 extras removed. */
    class E(val m: Int, val d: Int, val title: String, val kind: Int, val off: Boolean = false, val src: String = "", val note: String = "")
    val all: List<E> by lazy {
        try { ir.nojum.calendar.core.Res.text("cal/shia_occ.tsv").lines().filter { it.isNotBlank() && !it.startsWith("#") }.map { val p = it.split('\t')
            E(p[0].toInt(), p[1].toInt(), p[4], p[2].toInt(), p[3] == "1", p[6], p[5]) } } catch (_: Throwable) { emptyList() }
    }
    const val WS_URL = "https://fa.wikishia.net/view/فهرست_مناسبت‌های_شیعه"
    val KIND = listOf("عید و جشن", "ولادت", "شهادت و وفات", "مناسبت عبادی", "تاریخی")
    val KCOL = intArrayOf(0xFF5CF29A.toInt(), 0xFF5CB8FF.toInt(), 0xFFFF5C6E.toInt(), 0xFFFFD54F.toInt(), 0xFFB39DDB.toInt())
    /** Events in [jdnFrom, jdnTo] → (jdn, event). */
    fun between(from: Int, to: Int, mode: HijriMode = HijriMode.IRAN): List<Pair<Int, E>> {
        val out = ArrayList<Pair<Int, E>>()
        val h0 = HijriCache.of(from, mode); var y = h0.year; var m = h0.month
        while (true) {
            val start = try { Hijri.monthStart(y, m, mode) } catch (_: Exception) { break }
            if (start > to) break
            val len = try { Hijri.monthLength(y, m, mode) } catch (_: Exception) { 30 }
            for (e in all) if (e.m == m) { val j = start + (if (e.d == 0) len else e.d) - 1; if (j in from..to) out += j to e }
            if (m == 7) { var j = start; while (CalMath.weekdaySat0(j) != 5) j++; if (j in from..to) out += j to E(7, 0, "لیلة‌الرغائب (شب نخستین جمعه‌ی رجب؛ پنجشنبه شب)", 3, src = "مفاتیح‌الجنان، باب دوم، اعمال ماه رجب") }
            if (m == 9) { var j = start + len - 1; while (CalMath.weekdaySat0(j) != 6) j--; if (j in from..to) out += j to E(9, 0, "روز جهانی قدس (آخرین جمعه‌ی رمضان)", 4, src = "تقویم رسمی ۱۴۰۵ مرکز تقویم مؤسسه‌ی ژئوفیزیک دانشگاه تهران") }
            m++; if (m > 12) { m = 1; y++ }
        }
        return out.sortedBy { it.first }
    }
}

object ShiaCalPage : FPage() {
    private var filter = -1; private var view = 0
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>(); val today = FT.todayJdn(); val h = HijriCache.of(today)
        out += FW.hero("تقویم شیعه", "${Fa.d(h.day)} ${Fa.hMonths[h.month - 1]} ${Fa.d(h.year)} · ${FT.jLong(today)}", "moon", 0xFF5CF29A.toInt())
        val todays = ShiaCal.between(today, today)
        if (todays.isNotEmpty()) out += FW.card(listOf(FW.title("امروز")) + todays.map { Label("• " + it.second.title, 14f, ShiaCal.KCOL[it.second.kind], 1) })
        out += SelChips(listOf("پیش‌رو", "کل سال قمری"), view) { view = it; refresh() }
        out += SelChips(listOf("همه") + ShiaCal.KIND, filter + 1) { filter = it - 1; refresh() }
        val list = if (view == 0) ShiaCal.between(today, today + 120) else { val s = Hijri.monthStart(h.year, 1, HijriMode.IRAN); ShiaCal.between(s, s + 354) }
        val f = list.filter { filter < 0 || it.second.kind == filter }
        out += FW.card(RowList(f.map { (j, e) ->
            val hh = HijriCache.of(j); val dd = j - today
            RowList.Row4(e.title, "${Fa.d(hh.day)} ${Fa.hMonths[hh.month - 1]} · ${FT.jLong(j)}" + (if (e.off) " · تعطیل رسمی" else "") + (if (e.src.isNotEmpty()) " · منبع: " + e.src.substringBefore(" · ") else ""),
                when { dd == 0 -> "امروز"; dd > 0 -> "${Fa.d(dd)} روز دیگر"; else -> "${Fa.d(-dd)} روز پیش" }, ShiaCal.KCOL[e.kind], if (e.off) Theme.RED else Theme.TEXT2, dd == 0)
        }, 62f))
        out += FW.attribution("منابع: تقویم رسمی ۱۴۰۵ (time.ir و مرکز تقویم مؤسسه‌ی ژئوفیزیک دانشگاه تهران) و ویکی‌شیعه، «فهرست مناسبت‌های شیعه» (${ShiaCal.WS_URL}، نسخه‌ی ۱۴۲۱۸۰۷). هر مناسبت منبع خود را دارد؛ «به روایتی» یعنی قول دیگری هم هست. تاریخ قمری بر پایه‌ی تقویم رسمی ایران (رؤیت هلال) است و ممکن است با اعلام رسمی یک روز جابه‌جا شود.")
        return out
    }
}

object TasbihPage : FPage() {
    class Z(val text: String, val target: Int, val trans: String = "")
    private val presets = listOf(
        Z("تسبیحات حضرت زهرا (س)", 100, "۳۴ الله اکبر · ۳۳ الحمدلله · ۳۳ سبحان‌الله"), Z("سُبْحَانَ اللَّه", 33, "منزه است خدا"), Z("الْحَمْدُ لِلَّه", 33, "ستایش از آن خداست"),
        Z("اللَّهُ أَكْبَر", 34, "خدا بزرگ‌تر است"), Z("اللَّهُمَّ صَلِّ عَلَى مُحَمَّدٍ وَآلِ مُحَمَّد", 100, "صلوات"), Z("أَسْتَغْفِرُ اللَّهَ رَبِّي وَأَتُوبُ إِلَيْه", 70, "استغفار"),
        Z("لَا إِلَٰهَ إِلَّا اللَّه", 100, "ذکر تهلیل"), Z("سُبْحَانَ اللَّهِ وَبِحَمْدِه", 100), Z("لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّه", 100), Z("یا الله", 0, "شمارش آزاد"))
    private var app: NojumApp? by Weak()   // review M6: weak (no Activity leak)
    private val kv get() = app?.s?.kv
    private var sel: Int get() = kv?.int("tasbih.sel", 0) ?: 0; set(v) { kv?.put("tasbih.sel", v) }
    private var count: Int get() = kv?.int("tasbih.count", 0) ?: 0; set(v) { kv?.put("tasbih.count", v) }
    private var total: Int get() = kv?.int("tasbih.total", 0) ?: 0; set(v) { kv?.put("tasbih.total", v) }
    private var rounds: Int get() = kv?.int("tasbih.rounds", 0) ?: 0; set(v) { kv?.put("tasbih.rounds", v) }
    private var style: Int get() = kv?.int("tasbih.style", 0) ?: 0; set(v) { kv?.put("tasbih.style", v) }
    private val pulse = Spring(0f, 300f, 18f); private var spin = 0f; private val spinS = Spring(0f, 120f, 16f)
    private val BEAD = listOf(intArrayOf(0xFF2E7D32.toInt(), 0xFF8BE39A.toInt()), intArrayOf(0xFF6D4C41.toInt(), 0xFFD7B899.toInt()), intArrayOf(0xFF1565C0.toInt(), 0xFF90CAF9.toInt()), intArrayOf(0xFF8E24AA.toInt(), 0xFFE1BEE7.toInt()), intArrayOf(0xFFB8860B.toInt(), 0xFFFFE082.toInt()))
    private val BNAME = listOf("فیروزه‌ای سبز", "تربت", "لاجورد", "یاقوت", "کهربا")

    private fun zahraPhase(c: Int) = when { c < 34 -> "اللَّهُ أَكْبَر" to 34; c < 67 -> "الْحَمْدُ لِلَّه" to 33; else -> "سُبْحَانَ اللَّه" to 33 }
    private fun tap() {
        val z = presets[sel]; count = count + 1; total = total + 1; pulse.snap(1f); pulse.target = 0f; spinS.target = spinS.target + 1f
        if (sel == 0 && (count == 34 || count == 67)) Ui.haptic()
        if (z.target > 0 && count >= z.target) { rounds = rounds + 1; count = 0; Ui.haptic(); app?.toast("یک دور کامل شد") }
        Ui.haptic(); Ui.frame()
    }
    override fun onOpen(app: NojumApp) { this.app = app }
    override fun content(app: NojumApp): List<Node> {
        this.app = app
        val out = ArrayList<Node>()
        out += SelChips(presets.map { it.text.take(18) }, sel) { sel = it; count = 0; refresh() }
        out += GlassCard(Custom(430f, onTap = { tap() }) { g, w, h ->
            val z = presets[sel]; val cx = w / 2; val cy = 210f; val R = 150f
            val col = BEAD[style % BEAD.size]
            val p = pulse.step(); spin = spinS.step()
            g.radial(cx, cy, R + 60f, intArrayOf(C.a(col[1], .22f + .2f * p), C.a(col[1], 0f)))
            val n = 33; val tgt = if (z.target > 0) z.target else 99
            val done = count.toFloat() / tgt
            g.strokeCircle(cx, cy, R, 2f, C.a(col[1], .25f))
            g.strokeArc(cx, cy, R + 14f, -90f, 360f * done, 5f, col[1])
            for (i in 0 until n) {
                val a = Math.toRadians((i * 360.0 / n) - 90 + spin * (360.0 / n))
                val bx = cx + (R * cos(a)).toFloat(); val by = cy + (R * sin(a)).toFloat()
                val lit = i < (count % n) || (count > 0 && count % n == 0)
                g.radial(bx - 3f, by - 3f, 13f, intArrayOf(if (lit) col[1] else C.mix(col[0], -1, .25f), col[0], C.a(col[0], .9f)), floatArrayOf(0f, .6f, 1f))
                g.circle(bx - 4f, by - 4f, 3f, 0x88FFFFFF.toInt())
            }
            g.radial(cx, cy - R - 26f, 16f, intArrayOf(col[1], col[0])); g.line(cx, cy - R - 12f, cx, cy - R + 2f, 3f, col[0])
            val label = if (sel == 0) zahraPhase(count).first else z.text
            g.glowText(Fa.d(count), cx, cy - 10f, 64f + 10f * p, Theme.TEXT, C.a(col[1], .8f), 18f, 0, 2)
            g.text(if (z.target > 0) "از ${Fa.d(z.target)}" else "شمارش آزاد", cx, cy + 40f, 13f, Theme.TEXT2, 0, 0)
            g.text(label, cx, h - 40f, 22f, col[1], 0, 2)
            g.text("برای شمارش هر جای این کارت را لمس کنید", cx, h - 12f, 11f, Theme.TEXT3, 0, 0)
            if (p > 0.01f) Ui.frame()
        }, pad = 10f, glow = BEAD[style % BEAD.size][1])
        out += FW.tiles(listOf(Triple("دور کامل", Fa.d(rounds), Theme.accent), Triple("کل اذکار", Fa.d(total), Theme.accent2), Triple("هدف", if (presets[sel].target > 0) Fa.d(presets[sel].target) else "∞", Theme.GREEN)))
        out += FW.pills(listOf("صفر کردن" to { count = 0; refresh() }, "یکی کم" to { if (count > 0) count = count - 1; refresh() }, "پاک کردن آمار" to { total = 0; rounds = 0; count = 0; refresh() }))
        out += FW.card(FW.title("جنس دانه‌ها"), SelChips(BNAME, style, BEAD[style % BEAD.size][1]) { style = it; refresh() },
            FW.note(presets[sel].trans.ifEmpty { "ذکر دلخواه" }))
        return out
    }
}

