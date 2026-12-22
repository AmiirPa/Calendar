package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.cal.Jalali
import ir.nojum.calendar.cal.Qibla
import ir.nojum.calendar.astro.Ephemeris
import ir.nojum.calendar.astro.Observer
import ir.nojum.calendar.astro.RiseSet
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.ikh.Zodiac
import kotlin.math.*
import ir.nojum.calendar.astro.Body as AB

// =====================================================================================================================
//  v6 life tools: shifts, installments, accounting, class timetable, compass + level, BMI, age calculators,
//  three-date difference, remaining time as shapes.
// =====================================================================================================================

/** Tiny line-store helpers for the user's records (one record per line, fields separated by \u001F). */
object Rec {
    private const val SEP = '\u001F'
    fun load(kv: KV, k: String): List<List<String>> = kv.str(k, "").split('\n').filter { it.isNotBlank() }.map { it.split(SEP) }
    fun save(kv: KV, k: String, l: List<List<String>>) = kv.put(k, l.joinToString("\n") { r -> r.joinToString(SEP.toString()) { it.replace('\n', ' ').replace(SEP, ' ') } })
    fun money(v: Long): String = FT.group(v)
}

private fun jPick(app: NojumApp, title: String, jdn: Int, on: (Int) -> Unit) { val j = Jalali.fromJdn(jdn); FPick.date(app, title, 0, j.year, j.month, j.day) { y, m, d -> on(Jalali.toJdn(y, m, min(d, Jalali.monthLength(y, m)))) } }

// ---------------------------------------------------------------------------------------------- شیفت کاری
object ShiftsPage : FPage() {
    private var app: NojumApp? = null
    val PRESETS = listOf("صصععشش‌‌" to "۲ صبح، ۲ عصر، ۲ شب، ۲ استراحت", "صعش‌‌" to "صبح، عصر، شب، ۲ استراحت", "ک‌‌" to "۲۴ کار، ۴۸ استراحت", "صش‌‌" to "۱۲ روز، ۱۲ شب، ۲ استراحت",
        "صصصصص‌‌" to "۵ روز کار، ۲ استراحت", "صصصص‌‌‌" to "۴ کار، ۳ استراحت", "ک‌" to "یک روز در میان", "صصصصصصص‌‌‌‌‌‌‌" to "۷ روز کار، ۷ استراحت")
    val KIND = mapOf('ص' to ("صبح" to 0xFFFFC24A.toInt()), 'ع' to ("عصر" to 0xFFFF8A3D.toInt()), 'ش' to ("شب" to 0xFF7986CB.toInt()), 'ک' to ("۲۴ ساعته" to 0xFFEF5350.toInt()), '‌' to ("استراحت" to 0xFF66BB6A.toInt()))
    var y = 0; var m = 0
    override fun onOpen(app: NojumApp) { this.app = app }
    fun pattern(kv: KV) = kv.str("shift.pattern", PRESETS[0].first)
    /** review 3-M4: the first day the tool is used is stored as the cycle start, so the rotation advances day by day
     *  (the default used to be «today» on every call → always the first shift). */
    fun start(kv: KV): Int { val v = kv.int("shift.start", Int.MIN_VALUE); if (v != Int.MIN_VALUE) return v
        val t = FT.todayJdn(); kv.put("shift.start", t); return t }
    fun at(kv: KV, jdn: Int): Char { val p = pattern(kv); if (p.isEmpty()) return '‌'; return p[Math.floorMod(jdn - start(kv), p.length)] }
    override fun content(app: NojumApp): List<Node> {
        this.app = app; val kv = app.s.kv; if (y == 0) { val j = Jalali.fromJdn(FT.todayJdn()); y = j.year; m = j.month }
        val out = ArrayList<Node>()
        val today = FT.todayJdn(); val k = at(kv, today)
        out += FW.hero("شیفت امروز: ${KIND[k]?.first ?: "—"}", "فردا: ${KIND[at(kv, today + 1)]?.first} · پس‌فردا: ${KIND[at(kv, today + 2)]?.first}", "clock", KIND[k]?.second ?: Theme.accent)
        out += FW.card(FW.title("الگوی چرخش"), SelChips(PRESETS.map { it.second }, PRESETS.indexOfFirst { it.first == pattern(kv) }) { kv.put("shift.pattern", PRESETS[it].first); refresh() },
            FW.field("روز آغاز چرخه", FT.jLong(start(kv))) { jPick(app, "روز اول چرخه", start(kv)) { j -> kv.put("shift.start", j); refresh() } },
            FW.pills(listOf("الگوی دلخواه…" to { FInput.edit(app, "حروف: ص صبح، ع عصر، ش شب، ک ۲۴ساعته، - استراحت", pattern(kv).replace('‌', '-'), FInput.FA) { v -> kv.put("shift.pattern", v.replace('-', '‌').replace(" ", "").filter { it in KIND.keys }); refresh() } })))
        val st = Jalali.toJdn(y, m, 1); val len = Jalali.monthLength(y, m); val fw = CalMath.weekdaySat0(st); val rows = (fw + len + 6) / 7
        out += FW.stepper("${Fa.months[m - 1]} ${Fa.d(y)}", null, { if (--m < 1) { m = 12; y-- }; refresh() }, { if (++m > 12) { m = 1; y++ }; refresh() })
        out += GlassCard(Custom(26f + rows * 58f) { g, w, _ ->
            val cw = w / 7
            for (c in 0 until 7) g.text(DateFmt.WD_SHORT[c], w - cw * c - cw / 2, 10f, 12f, Theme.TEXT3, 0, 1)
            for (d in 0 until len) { val p = d + fw; val c = p % 7; val r = p / 7; val x = w - cw * (c + 1); val yy = 24f + r * 58f; val kk = KIND[at(kv, st + d)]
                val col = kk?.second ?: Theme.TEXT3
                g.rrect(x + 3f, yy, cw - 6f, 52f, 12f, C.a(col, .25f)); if (st + d == today) g.strokeRRect(x + 3f, yy, cw - 6f, 52f, 12f, 2f, -1)
                g.text(Fa.d(d + 1), x + cw / 2, yy + 17f, 14f, Theme.TEXT, 0, 2); g.text(kk?.first ?: "", x + cw / 2, yy + 37f, 9.5f, col, 0, 1) }
        }, pad = 10f)
        val cnt = (0 until len).groupingBy { at(kv, st + it) }.eachCount()
        out += FW.tiles(KIND.map { (ch, v) -> Triple(v.first, Fa.d(cnt[ch] ?: 0) + " روز", v.second) }, 5, 60f, 13f)
        return out
    }
}

// ---------------------------------------------------------------------------------------------- اقساط
object InstallmentsPage : FPage() {
    var title = ""; var total = ""; var count = "12"; var first = 0
    override fun content(app: NojumApp): List<Node> {
        val kv = app.s.kv; if (first == 0) first = FT.todayJdn() + 30
        val items = Rec.load(kv, "inst.items")  // title, total, count, firstJdn, paid
        val out = ArrayList<Node>(); val today = FT.todayJdn()
        fun due(r: List<String>, k: Int): Int { val f = Jalali.fromJdn(r[3].toInt()); var mm = f.month - 1 + k; val yy = f.year + mm / 12; mm = mm % 12 + 1; return Jalali.toJdn(yy, mm, min(f.day, Jalali.monthLength(yy, mm))) }
        var sumLeft = 0L; var nextDue: Pair<Int, String>? = null
        for (r in items) { val tot = r[1].toLongOrNull() ?: 0; val n = r[2].toIntOrNull() ?: 1; val paid = r[4].toIntOrNull() ?: 0; sumLeft += if (paid < n) tot - tot / max(1, n) * paid else 0L   // review 3-L17: the remainder of tot / n is paid with the last installment
            if (paid < n) { val d = due(r, paid); if (nextDue == null || d < nextDue.first) nextDue = d to r[0] } }
        out += FW.tiles(listOf(Triple("مانده‌ی کل", Rec.money(sumLeft), Theme.RED), Triple("قسط بعدی", nextDue?.let { "${Fa.d(it.first - today)} روز" } ?: "—", FW.AMBER), Triple("اقساط فعال", Fa.d(items.count { (it[4].toIntOrNull() ?: 0) < (it[2].toIntOrNull() ?: 1) }), Theme.GREEN)), 3, 66f, 15f)
        for ((i, r) in items.withIndex()) { val tot = r[1].toLongOrNull() ?: 0; val n = r[2].toIntOrNull() ?: 1; val paid = r[4].toIntOrNull() ?: 0; val per = tot / max(1, n)
            val nd = if (paid < n) due(r, paid) else 0
            out += GlassCard(Column(arrayListOf(Custom(92f) { g, w, h ->
                val f = paid / n.toFloat(); g.strokeCircle(46f, h / 2, 34f, 7f, 0x22FFFFFF); g.strokeArc(46f, h / 2, 34f, -90f, 360f * f, 7f, if (f >= 1f) Theme.GREEN else Theme.accent)
                g.text("${Fa.d(paid)}/${Fa.d(n)}", 46f, h / 2, 14f, Theme.TEXT, 0, 2)
                g.text(r[0], w, 18f, 16f, Theme.TEXT, 1, 2); g.text("هر قسط ${Rec.money(per)}" + (if (n > 1 && tot % n != 0L) " (آخری ${Rec.money(tot - per * (n - 1))})" else "") + " · کل ${Rec.money(tot)}", w, 44f, 12f, Theme.TEXT2, 1, 0)
                g.text(if (nd == 0) "تسویه شد ✓" else "سررسید: ${FT.jShort(nd)} (${if (nd >= today) "${Fa.d(nd - today)} روز مانده" else "${Fa.d(today - nd)} روز گذشته!"})", w, 70f, 12f, if (nd in 1 until today) Theme.RED else FW.AMBER, 1, 1)
            }, FW.pills(listOf("پرداخت شد ✓" to { val l = items.toMutableList(); l[i] = r.toMutableList().also { it[4] = min(n, paid + 1).toString() }; Rec.save(kv, "inst.items", l); refresh() },
                "برگشت" to { val l = items.toMutableList(); l[i] = r.toMutableList().also { it[4] = max(0, paid - 1).toString() }; Rec.save(kv, "inst.items", l); refresh() },
                "حذف" to { Rec.save(kv, "inst.items", items.filterIndexed { k, _ -> k != i }); refresh() }))), gap = 6f), pad = 14f) }
        out += FW.card(FW.title("قسط تازه"), FField("عنوان (وام، خودرو، گوشی…)", title, FInput.FA, "font", app) { title = it },
            Row(listOf(numField(app, "مبلغ کل (تومان)", total) { total = it }, numField(app, "تعداد اقساط", count) { count = it }), gap = 8f),
            FW.field("سررسید نخستین قسط", FT.jLong(first)) { jPick(app, "سررسید اول", first) { first = it; refresh() } },
            Button("افزودن", "plus") { val t = FInput.parse(total)?.toLong() ?: 0; val n = FInput.parse(count)?.toInt() ?: 0
                if (title.isBlank() || t <= 0 || n <= 0) { app.toast("عنوان، مبلغ و تعداد را وارد کنید"); return@Button }
                Rec.save(kv, "inst.items", items + listOf(listOf(title, t.toString(), n.toString(), first.toString(), "0"))); title = ""; total = ""; refresh() })
        return out
    }
}

// ---------------------------------------------------------------------------------------------- حسابداری
object AccountingPage : FPage() {
    var amount = ""; var note = ""; var income = false; var cat = 0; var y = 0; var m = 0
    val EXP = listOf("خوراک", "خانه و اجاره", "قبوض", "رفت‌وآمد", "درمان", "آموزش", "پوشاک", "تفریح", "هدیه", "اقساط", "سایر")
    val INC = listOf("حقوق", "کسب‌وکار", "سود و اجاره", "هدیه", "سایر")
    val COLS = intArrayOf(0xFFFFB74D.toInt(), 0xFF4FC3F7.toInt(), 0xFFBA68C8.toInt(), 0xFF81C784.toInt(), 0xFFE57373.toInt(), 0xFF64B5F6.toInt(), 0xFFF06292.toInt(), 0xFFFFD54F.toInt(), 0xFFA1887F.toInt(), 0xFF90A4AE.toInt(), 0xFF4DB6AC.toInt())
    override fun content(app: NojumApp): List<Node> {
        val kv = app.s.kv; if (y == 0) { val j = Jalali.fromJdn(FT.todayJdn()); y = j.year; m = j.month }
        val all = Rec.load(kv, "acc.items") // jdn, +1/-1, cat, amount, note
        val st = Jalali.toJdn(y, m, 1); val en = st + Jalali.monthLength(y, m)
        val mon = all.filter { (it[0].toIntOrNull() ?: 0) in st until en }
        val inc = mon.filter { it[1] == "1" }.sumOf { it[3].toLongOrNull() ?: 0 }; val exp = mon.filter { it[1] != "1" }.sumOf { it[3].toLongOrNull() ?: 0 }
        val out = ArrayList<Node>()
        out += FW.stepper("${Fa.months[m - 1]} ${Fa.d(y)}", "گزارش ماهانه", { if (--m < 1) { m = 12; y-- }; refresh() }, { if (++m > 12) { m = 1; y++ }; refresh() })
        out += FW.tiles(listOf(Triple("درآمد", Rec.money(inc), Theme.GREEN), Triple("هزینه", Rec.money(exp), Theme.RED), Triple("مانده", (if (inc - exp < 0) "−" else "") + Rec.money(abs(inc - exp)), if (inc >= exp) Theme.GREEN else Theme.RED)), 3, 66f, 15f)
        // donut by category + daily bars
        val byCat = EXP.indices.map { c -> c to mon.filter { it[1] != "1" && it[2].toIntOrNull() == c }.sumOf { it[3].toLongOrNull() ?: 0 } }.filter { it.second > 0 }
        if (byCat.isNotEmpty()) out += GlassCard(Custom(200f) { g, w, h ->
            val cx = 92f; val cy = h / 2; var a = -90f; val tot = byCat.sumOf { it.second }.toFloat()
            for ((c, v) in byCat) { val sw = v / tot * 360f; g.strokeArc(cx, cy, 64f, a, sw - 1.5f, 26f, COLS[c % COLS.size], false); a += sw }
            g.text(Rec.money(exp), cx, cy - 6f, 13f, Theme.TEXT, 0, 2); g.text("هزینه", cx, cy + 14f, 10f, Theme.TEXT3, 0, 0)
            var yy = 18f; for ((c, v) in byCat.sortedByDescending { it.second }.take(8)) { g.circle(w - 8f, yy, 5f, COLS[c % COLS.size]); g.text("${EXP[c]} · ${FT.num(v * 100.0 / tot, 0)}٪", w - 20f, yy, 12f, Theme.TEXT2, 1, 0); yy += 22f }
        }, pad = 12f)
        val days = Jalali.monthLength(y, m)
        out += GlassCard(Custom(120f) { g, w, h ->
            val per = (0 until days).map { d -> mon.filter { it[0].toInt() == st + d && it[1] != "1" }.sumOf { it[3].toLongOrNull() ?: 0 } }
            val mx = max(1L, per.maxOrNull() ?: 1L); val bw = w / days
            for (d in 0 until days) { val bh = per[d].toFloat() / mx * (h - 24f); g.rrect(w - (d + 1) * bw + 1f, h - 16f - bh, bw - 2f, bh, 2f, C.a(Theme.RED, .7f)) }
            g.text("هزینه‌ی روزانه", w, 8f, 11f, Theme.TEXT3, 1, 0); for (d in listOf(1, 10, 20, days)) g.text(Fa.d(d), w - (d - .5f) * bw, h - 4f, 9f, Theme.TEXT3, 0, 0)
        }, pad = 12f)
        out += FW.card(FW.title("ثبت تراکنش"), SelChips(listOf("هزینه", "درآمد"), if (income) 1 else 0) { income = it == 1; cat = 0; refresh() },
            SelChips(if (income) INC else EXP, cat, Theme.accent2, 12f) { cat = it }, numField(app, "مبلغ (تومان)", amount) { amount = it }, FField("توضیح (اختیاری)", note, FInput.FA, "font", app) { note = it },
            Button("ثبت امروز", "plus") { val a = FInput.parse(amount)?.toLong() ?: 0; if (a <= 0) { app.toast("مبلغ را وارد کنید"); return@Button }
                Rec.save(kv, "acc.items", all + listOf(listOf(FT.todayJdn().toString(), if (income) "1" else "-1", cat.toString(), a.toString(), note))); amount = ""; note = ""; refresh() })
        if (mon.isNotEmpty()) out += FW.card(FW.title("تراکنش‌های ماه", "برای حذف بزنید"), RowList(mon.reversed().take(60).map { r -> val inc2 = r[1] == "1"; val c = r[2].toIntOrNull() ?: 0
            RowList.Row4((if (inc2) INC.getOrElse(c) { "سایر" } else EXP.getOrElse(c) { "سایر" }) + (if (r.getOrNull(4).isNullOrBlank()) "" else " · ${r[4]}"), FT.jShort(r[0].toInt()), (if (inc2) "+" else "−") + Rec.money(r[3].toLongOrNull() ?: 0), if (inc2) Theme.GREEN else COLS[c % COLS.size], if (inc2) Theme.GREEN else Theme.RED) }, 54f) { i ->
            val r = mon.reversed()[i]; Feat.showDialog(app, Dialog("حذف تراکنش؟", Label("${Rec.money(r[3].toLongOrNull() ?: 0)} تومان · ${FT.jShort(r[0].toInt())}", 13f, Theme.TEXT2), listOf("حذف" to { Rec.save(kv, "acc.items", all.filter { it !== r }); refresh() }, "انصراف" to {}))) })
        val yr = all.filter { Jalali.fromJdn(it[0].toIntOrNull() ?: 0).year == y }
        out += FW.card(FW.title("گزارش سال ${Fa.d(y)}"), FW.kv(listOf("درآمد سال" to Rec.money(yr.filter { it[1] == "1" }.sumOf { it[3].toLongOrNull() ?: 0 }), "هزینه‌ی سال" to Rec.money(yr.filter { it[1] != "1" }.sumOf { it[3].toLongOrNull() ?: 0 }),
            "بیشترین هزینه" to (yr.filter { it[1] != "1" }.groupBy { it[2].toIntOrNull() ?: 0 }.maxByOrNull { e -> e.value.sumOf { it[3].toLongOrNull() ?: 0 } }?.key?.let { EXP.getOrElse(it) { "—" } } ?: "—")), rowH = 36f))
        return out
    }
}

// ---------------------------------------------------------------------------------------------- برنامه‌ی کلاسی
object TimetablePage : FPage() {
    val DAYS = listOf("شنبه", "یک‌شنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنج‌شنبه")
    override fun content(app: NojumApp): List<Node> {
        val kv = app.s.kv; val periods = kv.int("tt.periods", 6)
        val today = CalMath.weekdaySat0(FT.todayJdn())
        val out = ArrayList<Node>()
        out += FW.card(FW.title("برنامه‌ی هفتگی کلاس‌ها", "روی هر خانه بزنید و نام درس را بنویسید"), SelChips(listOf("۴ زنگ", "۵ زنگ", "۶ زنگ", "۷ زنگ", "۸ زنگ"), periods - 4) { kv.put("tt.periods", it + 4); refresh() })
        out += GlassCard(Custom(30f + DAYS.size * 56f) { g, w, _ ->
            val lw = 62f; val cw = (w - lw) / periods
            for (p in 0 until periods) g.text("زنگ ${Fa.d(p + 1)}", w - lw - cw * p - cw / 2, 12f, 10.5f, Theme.TEXT3, 0, 1)
            for ((d, dn) in DAYS.withIndex()) { val yy = 28f + d * 56f
                g.text(dn, w, yy + 26f, 12f, if (d == today) Theme.accent else Theme.TEXT2, 1, if (d == today) 2 else 0)
                for (p in 0 until periods) { val t = kv.str("tt.$d.$p", ""); val x = w - lw - cw * (p + 1)
                    val col = if (t.isEmpty()) 0x0CFFFFFF else C.a(Theme.presets[(t.hashCode() and 0xFFFF) % Theme.presets.size].accent, .28f)
                    g.rrect(x + 2f, yy + 2f, cw - 4f, 50f, 10f, col); if (d == today) g.strokeRRect(x + 2f, yy + 2f, cw - 4f, 50f, 10f, 1f, C.a(Theme.accent, .5f))
                    if (t.isNotEmpty()) { val lines = g.wrap(t, cw - 8f, 10.5f); var ly = yy + 27f - (min(lines.size, 2) - 1) * 7f; for (l in lines.take(2)) { g.text(l, x + cw / 2, ly, 10.5f, Theme.TEXT, 0, 1); ly += 14f } } } }
        }.also { n -> n.onTapAt = { tx, ty -> val lw = 62f; val cw = (n.w - lw) / periods; val d = ((ty - 28f) / 56f).toInt(); val p = ((n.w - lw - tx) / cw).toInt()
            if (ty > 28f && d in DAYS.indices && p in 0 until periods) FInput.edit(app, "${DAYS[d]} · زنگ ${Fa.d(p + 1)}", kv.str("tt.$d.$p", ""), FInput.FA) { v -> kv.put("tt.$d.$p", v); refresh() } } }, pad = 10f)
        val todayList = (0 until periods).mapNotNull { p -> kv.str("tt.${min(today, 5)}.$p", "").takeIf { it.isNotEmpty() }?.let { "زنگ ${Fa.d(p + 1)}: $it" } }
        out += FW.card(FW.title("امروز (${Fa.weekdays[today]})"), if (today == 6 || todayList.isEmpty()) FW.note("امروز کلاسی ثبت نشده است.", 1) else Chips(todayList.map { it to Theme.accent }))
        out += FW.card(FW.title("سال تحصیلی"), FW.note("سال تحصیلی ${CalFormatPage.schoolYear(Jalali.fromJdn(FT.todayJdn()).year, Jalali.fromJdn(FT.todayJdn()).month)} · آغاز ۱ مهر، پایان امتحانات خرداد.", 1))
        return out
    }
}

// ---------------------------------------------------------------------------------------------- قطب‌نما و تراز
object Compass6Page : FPage() {
    private var smooth = 0f
    override fun onOpen(app: NojumApp) { V6Hooks.sensorsOn?.invoke(true) }
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        val c = PlaceStore.current; val obs = Observer(c.lat, c.lon, 0.0); val qb = Qibla.bearing(c.lat, c.lon)
        out += GlassCard(Custom(380f) { g, w, h ->
            val cx = w / 2; val cy = h / 2 + 6f; val R = min(w, h) / 2 - 18f
            val hd = V6Hooks.heading?.invoke()   // true heading only (QiblaPage.heading is magnetic, review 3-H1)
            val target = hd ?: ((Ui.sec() * 8.33f) % 360f)   // review 3-L1: Ui.sec() (a Float of epoch ms cannot step)
            var d = target - smooth; while (d > 180) d -= 360; while (d < -180) d += 360; smooth += d * .15f
            val rot = -smooth
            g.radial(cx, cy, R + 14f, intArrayOf(0x33203050, 0x00000000))
            g.strokeCircle(cx, cy, R, 2f, C.a(Theme.accent, .7f)); g.strokeCircle(cx, cy, R - 30f, 1f, 0x33FFFFFF)
            g.save(); g.translate(cx, cy); g.rotate(rot)
            for (k in 0 until 360 step 5) { val big = k % 30 == 0; val (x1, y1) = Wheel.pt(0f, 0f, R, 90.0 - k); val (x2, y2) = Wheel.pt(0f, 0f, R - if (big) 16f else if (k % 10 == 0) 10f else 6f, 90.0 - k)
                g.line(x1, y1, x2, y2, if (big) 2f else 1f, if (k == 0) Theme.RED else C.a(-1, if (big) .9f else .45f))
                if (big) { val (tx, ty) = Wheel.pt(0f, 0f, R - 26f, 90.0 - k); g.text(when (k) { 0 -> "ش"; 90 -> "خ"; 180 -> "ج"; 270 -> "غ"; else -> Fa.d(k) }, tx, ty, if (k % 90 == 0) 15f else 10f, if (k == 0) Theme.RED else Theme.TEXT, 0, 2) } }
            // qibla, sun, moon markers
            val sun = RiseSet.horizontal(AB.SUN, Feat.now, obs); val moon = RiseSet.horizontal(AB.MOON, Feat.now, obs)
            for ((az, col, nm) in listOf(Triple(qb, 0xFF5CF29A.toInt(), "قبله"), Triple(sun.azimuthDeg, 0xFFFFD27A.toInt(), "خورشید"), Triple(moon.azimuthDeg, 0xFFE8EAF6.toInt(), "ماه"))) {
                val (x, y) = Wheel.pt(0f, 0f, R - 46f, 90.0 - az); g.circle(x, y, 7f, col); g.text(nm, x, y + 15f, 9.5f, col, 0, 1) }
            g.restore()
            // fixed lubber line
            val p = Path2().moveTo(cx, cy - R - 12f).lineTo(cx - 9f, cy - R + 6f).lineTo(cx + 9f, cy - R + 6f).close(); g.fillPath(p, Theme.accent)
            // bubble level
            val tl = V6Hooks.tilt?.invoke(); val bx = ((tl?.getOrNull(1) ?: 0f) / 45f).coerceIn(-1f, 1f); val by = ((tl?.getOrNull(0) ?: 0f) / 45f).coerceIn(-1f, 1f)
            g.strokeCircle(cx, cy, 52f, 1.5f, 0x66FFFFFF); g.strokeCircle(cx, cy, 10f, 1f, 0x66FFFFFF); g.line(cx - 52f, cy, cx + 52f, cy, .6f, 0x33FFFFFF); g.line(cx, cy - 52f, cx, cy + 52f, .6f, 0x33FFFFFF)
            val level = abs(bx) < .03f && abs(by) < .03f
            g.radial(cx + bx * 42f, cy + by * 42f, 14f, intArrayOf(if (level) 0xEE5CF29A.toInt() else 0xEEFFD27A.toInt(), 0x00000000)); g.circle(cx + bx * 42f, cy + by * 42f, 8f, if (level) 0xFF5CF29A.toInt() else 0xFFFFD27A.toInt())
            g.text(if (hd == null) "حسگر جهت در دسترس نیست (پیش‌نمایش)" else "${Fa.d(Math.round(Zodiac.norm(smooth.toDouble())).toInt())}°", cx, 12f, 15f, Theme.TEXT, 0, 2)
            if (tl != null) g.text("شیب: ${FT.num(tl[0].toDouble(), 1)}° · ${FT.num(tl[1].toDouble(), 1)}°" + if (level) " · تراز ✓" else "", cx, h - 8f, 11.5f, if (level) Theme.GREEN else Theme.TEXT2, 0, 1)
            Ui.ambient()   // v12.4: sensor events redraw; motion stops when idle
        }, pad = 6f, glow = Theme.accent)
        out += FW.kv(listOf("جهت قبله" to "${FT.num(qb, 1)}° از شمال", "فاصله تا کعبه" to "${FT.group(Qibla.distanceKm(c.lat, c.lon).roundToLong())} کیلومتر",
            "سمت خورشید" to "${FT.num(RiseSet.horizontal(AB.SUN, Feat.now, obs).azimuthDeg, 1)}°", "ارتفاع خورشید" to "${FT.num(RiseSet.horizontal(AB.SUN, Feat.now, obs).altitudeDeg, 1)}°"))
        out += FW.note("برای دقت، گوشی را از قاب فلزی و آهن‌ربا دور کنید و چند بار به شکل ۸ بچرخانید. تراز حبابی وقتی گوشی کاملاً افقی است سبز می‌شود.", 1)
        return out
    }
}

// ---------------------------------------------------------------------------------------------- BMI
object BmiPage : FPage() {
    override fun content(app: NojumApp): List<Node> {
        val kv = app.s.kv
        val hcm = kv.float("bmi.h", 172f); val wkg = kv.float("bmi.w", 70f); val age = kv.int("bmi.age", 30); val male = kv.bool("bmi.male", true)
        val bmi = wkg / ((hcm / 100f) * (hcm / 100f))
        val zones = listOf(Triple(0f, 16f, "لاغری شدید") to 0xFF42A5F5.toInt(), Triple(16f, 18.5f, "کم‌وزن") to 0xFF4FC3F7.toInt(), Triple(18.5f, 25f, "طبیعی") to 0xFF66BB6A.toInt(),
            Triple(25f, 30f, "اضافه‌وزن") to 0xFFFFCA28.toInt(), Triple(30f, 35f, "چاقی درجه ۱") to 0xFFFF8A65.toInt(), Triple(35f, 40f, "چاقی درجه ۲") to 0xFFEF5350.toInt(), Triple(40f, 50f, "چاقی درجه ۳") to 0xFFB71C1C.toInt())
        val z = zones.firstOrNull { bmi >= it.first.first && bmi < it.first.second } ?: zones.last()
        val out = ArrayList<Node>()
        out += GlassCard(Custom(250f) { g, w, h ->
            val cx = w / 2; val cy = 170f; val R = min(w / 2 - 14f, 150f)
            for ((zz, col) in zones) { val a0 = 180f + (zz.first - 10f) / 40f * 180f; val a1 = 180f + (zz.second - 10f) / 40f * 180f
                g.strokeArc(cx, cy, R, a0.coerceIn(180f, 360f), (a1 - a0).coerceAtLeast(0f).coerceAtMost(360f - a0.coerceIn(180f, 360f)), 22f, col, false) }
            val a = Math.toRadians((180.0 + ((bmi - 10f) / 40f).coerceIn(0f, 1f) * 180.0)); val nx = cx + (R - 30f) * cos(a).toFloat(); val ny = cy + (R - 30f) * sin(a).toFloat()
            g.line(cx, cy, nx, ny, 4f, Theme.TEXT); g.circle(cx, cy, 9f, Theme.TEXT)
            for (v in listOf(15, 18.5, 25, 30, 35, 40)) { val aa = Math.toRadians(180.0 + (v.toDouble() - 10) / 40 * 180); g.text(FT.num(v.toDouble(), if (v == 18.5) 1 else 0), cx + (R + 20f) * cos(aa).toFloat(), cy + (R + 20f) * sin(aa).toFloat(), 10f, Theme.TEXT3, 0, 0) }
            g.glowText(FT.num(bmi.toDouble(), 1), cx, cy + 42f, 34f, z.second, C.a(z.second, .5f), 12f, 0, 2); g.text(z.first.third, cx, cy + 70f, 15f, z.second, 0, 2)
            // silhouette
            val sx = 40f; val sy = 60f; val k = (bmi / 22f).coerceIn(.7f, 1.8f)
            g.circle(sx, sy, 11f, C.a(z.second, .8f)); g.rrect(sx - 12f * k, sy + 14f, 24f * k, 48f, 10f * k, C.a(z.second, .8f)); g.rrect(sx - 10f, sy + 60f, 8f, 40f, 4f, C.a(z.second, .8f)); g.rrect(sx + 2f, sy + 60f, 8f, 40f, 4f, C.a(z.second, .8f))
        }, pad = 10f, glow = z.second)
        out += FW.card(SelChips(listOf("مرد", "زن"), if (male) 0 else 1) { kv.put("bmi.male", it == 0); refresh() },
            FW.title("قد"), Slider(hcm, 100f, 220f, 1f, format = { Fa.d(it.toInt()) + " سانتی‌متر" }) { kv.put("bmi.h", it); refresh() },
            FW.title("وزن"), Slider(wkg, 25f, 200f, .5f, format = { FT.num(it.toDouble(), 1) + " کیلوگرم" }) { kv.put("bmi.w", it); refresh() },
            FW.title("سن"), Slider(age.toFloat(), 2f, 100f, 1f, format = { Fa.d(it.toInt()) + " سال" }) { kv.put("bmi.age", it.toInt()); refresh() })
        val h2 = (hcm / 100f) * (hcm / 100f); val bmr = 10 * wkg + 6.25f * hcm - 5 * age + if (male) 5 else -161
        val bsa = sqrt(hcm * wkg / 3600f); val bf = 1.2f * bmi + .23f * age - (if (male) 16.2f else 5.4f)
        out += FW.tiles(listOf(Triple("وزن ایده‌آل", "${FT.num(18.5 * h2, 0)}–${FT.num(24.9 * h2, 0)} کیلو", Theme.GREEN), Triple("تا وزن طبیعی", when { bmi > 25 -> "−${FT.num(wkg - 24.9 * h2, 1)}"; bmi < 18.5 -> "+${FT.num(18.5 * h2 - wkg, 1)}"; else -> "✓" }, FW.AMBER),
            Triple("سوخت پایه (BMR)", "${FT.num(bmr.toDouble(), 0)} کالری", FW.BLUE), Triple("نیاز روزانه (کم‌تحرک)", "${FT.num(bmr * 1.2, 0)} کالری", FW.BLUE), Triple("سطح بدن", "${FT.num(bsa.toDouble(), 2)} م²", FW.VIOLET), Triple("چربی بدن (برآورد)", "${FT.num(bf.toDouble(), 0)}٪", FW.VIOLET)), 3, 66f, 13f)
        out += FW.note("BMI = وزن ÷ مجذور قد (رده‌بندی سازمان جهانی بهداشت برای بزرگسالان). BMR از فرمول میفلین–سنت‌ژئور و چربی بدن از فرمول دورنبرگ برآورد شده؛ برای کودکان و ورزشکاران دقیق نیست.", 1)
        return out
    }
}

// ---------------------------------------------------------------------------------------------- سن‌ها و تاریخ‌های قانونی
object AgeCalcPage : FPage() {
    var birth = 0; var male = true; var b2 = 0
    override fun content(app: NojumApp): List<Node> {
        if (birth == 0) { birth = FT.todayJdn() - 365 * 12; b2 = FT.todayJdn() - 365 * 26 }
        val out = ArrayList<Node>(); val today = FT.todayJdn(); val bj = Jalali.fromJdn(birth)
        out += FW.card(FW.field("تاریخ تولد", FT.jLong(birth)) { jPick(app, "تاریخ تولد", birth) { birth = it; refresh() } }, SelChips(listOf("پسر / مرد", "دختر / زن"), if (male) 0 else 1) { male = it == 0; refresh() })
        fun annivJ(years: Int) = Jalali.toJdn(bj.year + years, bj.month, min(bj.day, Jalali.monthLength(bj.year + years, bj.month)))
        // Iranian school entry: first grade in the Mehr after the child is 6 full by 31 Shahrivar
        val firstGradeYear = if (annivJ(6) <= Jalali.toJdn(bj.year + 6, 6, 31)) bj.year + 6 else bj.year + 7
        val rows = ArrayList<RowList.Row4>()
        fun add(t: String, j: Int, note: String) { rows += RowList.Row4(t, "${FT.jLong(j)} · $note", if (j > today) "${Fa.d(j - today)} روز مانده" else "گذشته", if (j > today) Theme.accent else Theme.TEXT3) }
        add("پیش‌دبستانی", Jalali.toJdn(firstGradeYear - 1, 7, 1), "سال پیش از کلاس اول")
        for (gr in 1..12) add("کلاس ${Fa.d(gr)}", Jalali.toJdn(firstGradeYear + gr - 1, 7, 1), "سال تحصیلی ${Fa.d(firstGradeYear + gr - 1)}–${Fa.d(firstGradeYear + gr)}")
        add("سن رشد و اهلیت قانونی (۱۸ سال)", annivJ(18), "قراردادها، حساب بانکی مستقل")
        add("گواهینامه‌ی رانندگی پایه‌ی سوم", annivJ(18), "حداقل ۱۸ سال تمام")
        add("گواهینامه‌ی موتورسیکلت", annivJ(17), "بنا بر آیین‌نامه حداقل ۱۷ سال")
        add("حق رأی", annivJ(18), "۱۸ سال تمام")
        if (male) { add("مشمولیت خدمت سربازی", Jalali.toJdn(Jalali.fromJdn(annivJ(19)).year, 1, 1), "از ۱ فروردین سالی که ۱۹ سالگی در آن تمام می‌شود")
            add("سن تکلیف شرعی (۱۵ سال قمری)", birth + (15 * 354.367).toInt(), "تقریب قمری")
            add("حداقل سن قانونی ازدواج (۱۵ سال)", annivJ(15), "ماده‌ی ۱۰۴۱ قانون مدنی") }
        else { add("سن تکلیف شرعی (۹ سال قمری)", birth + (9 * 354.367).toInt(), "تقریب قمری"); add("حداقل سن قانونی ازدواج (۱۳ سال)", annivJ(13), "ماده‌ی ۱۰۴۱ قانون مدنی") }
        add("بازنشستگی عادی (۶۰ سال)", annivJ(60), "بسته به سابقه و صندوق")
        out += FW.card(FW.title("سن‌ها و تاریخ‌های مهم", "تاریخ‌ها بر پایه‌ی قوانین ایران؛ با مرجع مربوط تطبیق دهید"), RowList(rows, 58f))
        // marriage age gap
        val gap = abs(birth - b2)
        out += FW.card(FW.title("اختلاف سن زوجین"), FW.field("تاریخ تولد همسر", FT.jLong(b2)) { jPick(app, "تولد همسر", b2) { b2 = it; refresh() } },
            FW.kv(listOf("اختلاف" to "${Fa.d(gap / 365)} سال و ${Fa.d((gap % 365) / 30)} ماه (${FT.group(gap.toLong())} روز)", "بزرگ‌تر" to if (birth < b2) "شخص اول" else if (birth > b2) "همسر" else "هم‌سن")))
        return out
    }
}

// ---------------------------------------------------------------------------------------------- اختلاف سه تاریخ
object Diff3Page : FPage() {
    var d = intArrayOf(0, 0, 0)
    override fun content(app: NojumApp): List<Node> {
        if (d[0] == 0) { val t = FT.todayJdn(); d = intArrayOf(t - 1000, t, t + 365) }
        val out = ArrayList<Node>(); val names = listOf("تاریخ الف", "تاریخ ب", "تاریخ ج"); val cols = intArrayOf(Theme.accent, Theme.accent2, FW.VIOLET)
        out += FW.card(names.mapIndexed { i, n -> FW.field(n, FT.jLong(d[i]) + " · " + FT.gLong(d[i]), "calendar", cols[i]) { jPick(app, n, d[i]) { d[i] = it; refresh() } } as Node })
        val mn = d.minOrNull()!!; val mx = d.maxOrNull()!!
        out += GlassCard(Custom(110f) { g, w, h ->
            val span = max(1, mx - mn).toFloat(); g.line(14f, 50f, w - 14f, 50f, 3f, 0x44FFFFFF)
            for (i in 0..2) { val x = w - 14f - (d[i] - mn) / span * (w - 28f); g.circle(x, 50f, 9f, cols[i]); g.text(names[i].takeLast(1), x, 50f, 10f, Theme.ON_ACCENT, 0, 2)
                g.text(FT.jShort(d[i]), x, if (i % 2 == 0) 22f else 80f, 10.5f, cols[i], 0, 1) }
        }, pad = 10f)
        fun diff(a: Int, b: Int): String { val n = abs(b - a); val ja = Jalali.fromJdn(min(a, b)); val jb = Jalali.fromJdn(max(a, b))
            var y = jb.year - ja.year; var m = jb.month - ja.month; var dd = jb.day - ja.day; if (dd < 0) { m--; dd += 30 }; if (m < 0) { y--; m += 12 }
            return "${Fa.d(y)} سال، ${Fa.d(m)} ماه، ${Fa.d(dd)} روز · ${FT.group(n.toLong())} روز · ${FT.num(n / 7.0, 1)} هفته" }
        out += FW.card(FW.title("فاصله‌ها"), RowList(listOf(RowList.Row4("الف تا ب", diff(d[0], d[1]), null, cols[0]), RowList.Row4("ب تا ج", diff(d[1], d[2]), null, cols[1]), RowList.Row4("الف تا ج", diff(d[0], d[2]), null, cols[2]),
            RowList.Row4("تا امروز", names.indices.joinToString(" · ") { "${names[it].takeLast(1)}: ${Fa.d(d[it] - FT.todayJdn())}" }, null, Theme.TEXT3)), 62f))
        return out
    }
}

