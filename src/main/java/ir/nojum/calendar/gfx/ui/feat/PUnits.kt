package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.conv.*
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.Fa
import java.math.BigDecimal
import kotlin.math.*

/** units: hub over conv's 63 converter screens grouped by category, with search and a live market section. */
object UnitsPage : FPage() {
    var open = ""; var query = ""
    private val v = HashMap<String, String>()          // field values per screen
    private val s = HashMap<String, Int>()             // chip selections per screen
    private val market = Async<Fetched<IranMarket.Snapshot>>()
    private val rates = Async<Fetched<CurrencyService.Rates>>()
    private var app: NojumApp? by Weak()   // review M6: weak (no Activity leak)
    private val GROUP_COL = mapOf("units" to 0xFF6FB6FF.toInt(), "money" to 0xFFFFC24A.toInt(), "numbers" to 0xFFB18CFF.toInt(), "daily" to 0xFF5CF29A.toInt(), "life" to 0xFFFF8A9C.toInt())

    fun fv(k: String, def: String = "") = v[k] ?: def
    fun num(k: String, def: Double): Double = v[k]?.let { FInput.parse(it) } ?: def
    fun fmt(x: Double, frac: Int = 6): String = if (x.isNaN() || x.isInfinite()) "—" else ir.nojum.calendar.conv.Fa.format(x, frac, 12, true, true)
    fun money(x: Double) = if (x.isNaN()) "—" else ir.nojum.calendar.conv.Fa.format(Math.round(x).toDouble(), 0, 15, true, true)
    private fun field(label: String, key: String, def: String) = numField(app!!, label, fv(key, def)) { v[key] = it; refresh() }
    private fun chips(key: String, items: List<String>, def: Int = 0, color: Int = Theme.accent) = SelChips(items, s[key] ?: def, color, 11.5f) { s[key] = it; refresh() }

    override fun onOpen(app: NojumApp) { this.app = app }

    private fun loadMarket(force: Boolean = false) { market.load("m", force, { root }) { FNet.market.latest(force) } }
    private fun loadRates(force: Boolean = false) { rates.load("r", force, { root }) { FNet.rates.latest("USD", force) } }

    override fun content(app: NojumApp): List<Node> {
        this.app = app
        val out = ArrayList<Node>()
        if (open.isEmpty()) hub(app, out) else {
            val e = Converters.all.firstOrNull { it.id == open }
            out += FW.pills(listOf("همه‌ی مبدل‌ها" to { open = ""; refresh() }))
            if (e == null) out += FW.errorCard("یافت نشد", open) else { out += FW.hero(e.fa, e.en, "convert", GROUP_COL[e.group] ?: Theme.accent, 86f); screen(e, out) }
        }
        return out
    }

    // ------------------------------------------------------------------ hub
    private fun hub(app: NojumApp, out: ArrayList<Node>) {
        out += FField("جست‌وجوی مبدل یا یکا (مثلاً مثقال، اینچ)", query, FInput.FA, "convert", app) { query = it; refresh() }
        val q = query.trim()
        if (q.isNotEmpty()) {
            val es = Converters.all.filter { it.fa.contains(q) || it.en.contains(q, true) }
            val us = try { UnitCatalog.search(q).take(20) } catch (_: Exception) { emptyList() }
            if (es.isEmpty() && us.isEmpty()) out += FW.card(FW.note("موردی یافت نشد.", 0))
            if (es.isNotEmpty()) out += FW.card(FW.title("مبدل‌ها"), RowList(es.map { RowList.Row4(it.fa, it.en, null, GROUP_COL[it.group] ?: Theme.accent) }) { i -> open = es[i].id; refresh() }, gap = 6f)
            if (us.isNotEmpty()) out += FW.card(FW.title("یکاها"), RowList(us.map { u -> RowList.Row4(u.fa, "${u.en} · ${UnitCatalog.category(u.category).fa}", u.symbol, if (u.traditional) Theme.accent else FW.BLUE) }) { i ->
                open = "unit:${us[i].category}"; s["from:$open"] = UnitCatalog.category(us[i].category).units.indexOf(us[i]); refresh() }, gap = 6f)
            return
        }
        loadMarket()
        out += marketCard(compact = true)
        for ((gid, gname) in Converters.groups) {
            val es = Converters.all.filter { it.group == gid }; if (es.isEmpty()) continue
            // v12.0.11 (bug 22): groups fold — only the first two open by default, so 63 converters are no longer one long wall
            out += FW.fold("units:$gid", gname, "${Fa.d(es.size)} مبدل", "convert", Converters.groups.keys.indexOf(gid) < 2, { refresh() }, { listOf(grid(es, GROUP_COL[gid] ?: Theme.accent)) })
        }
        out += FW.attribution("${Fa.d(UnitCatalog.categories.size)} دسته · ${Fa.d(UnitCatalog.unitCount)} یکا (${Fa.d(UnitCatalog.traditionalUnits().size)} یکای سنتی ایرانی) · ${Fa.d(Converters.all.size)} مبدل")
    }

    private fun grid(es: List<Converters.Entry>, col: Int): Node {
        val cols = 3; val th = 64f; val rows = (es.size + cols - 1) / cols
        return Custom(rows * (th + 8f) - 8f) { g, w, _ ->
            val cw = (w - (cols - 1) * 8f) / cols
            for ((i, e) in es.withIndex()) {
                val c = i % cols; val r = i / cols; val x = w - (c + 1) * cw - c * 8f; val y = r * (th + 8f)
                g.rrect(x, y, cw, th, 15f, C.a(col, .08f)); g.strokeRRect(x + .5f, y + .5f, cw - 1, th - 1, 15f, 1f, C.a(col, .25f))
                g.circle(x + cw - 14f, y + 14f, 3f, col)
                val lines = g.wrap(e.fa, cw - 16f, 12f, 1).take(2)
                var yy = y + th / 2 - (lines.size - 1) * 9f
                for (l in lines) { g.text(g.ellip(l, cw - 12f, 12f, 1), x + cw / 2, yy, 12f, Theme.TEXT, 0, 1); yy += 18f }
            }
        }.also { n -> n.onTapAt = { x, y -> val cw = (n.w - (cols - 1) * 8f) / cols; val c = ((n.w - x) / (cw + 8f)).toInt().coerceIn(0, cols - 1); val r = (y / (th + 8f)).toInt(); es.getOrNull(r * cols + c)?.let { open = it.id; refresh() } } }
    }

    private fun marketCard(compact: Boolean): Node {
        val f = market.data
        if (f == null) return if (market.loading) FW.loading("دریافت نرخ بازار آزاد…") else FW.errorCard("نرخ بازار در دسترس نیست", "اتصال اینترنت را بررسی کنید. ${market.error ?: ""}".trim()) { loadMarket(true); refresh() }
        val sn = f.data
        val show = if (compact) listOf("USD", "EUR", "COIN_EMAMI", "GOLD18").mapNotNull { sn.byCode(it) } else sn.quotes.values.toList()
        val items = ArrayList<Node>()
        items += Custom(28f) { g, w, h ->
            g.rrect(w - 4f, 6f, 4f, 16f, 2f, FW.AMBER); g.text("بازار آزاد تهران", w - 14f, h / 2, 15.5f, Theme.TEXT, 1, 2)
            FW.tradBadge(g, 118f, h / 2, "غیررسمی · tgju")
        }
        if (!compact) items += SelChips(listOf("تومان", "ریال"), if (MarketPref.rial) 1 else 0) { MarketPref.rial = it == 1; refresh() }
        items += RowList(show.map { q -> RowList.Row4(q.def.fa, (if (q.timeText.isNotBlank()) "به‌روز ${ir.nojum.calendar.conv.Fa.toPersianDigits(q.timeText)}" else "") + if (q.def.kind == "global") " · دلار" else if (MarketPref.rial) " · ریال" else " · تومان",
            (if (q.def.kind == "global") fmt(q.price, 2) else money(if (MarketPref.rial) q.unitPrice else q.toman)) + "  " + (if (q.changePercent > 0) "+" else if (q.changePercent < 0) "−" else "") + FT.num(abs(q.changePercent), 2) + "٪",
            when (q.def.kind) { "coin" -> FW.AMBER; "gold", "global" -> 0xFFFFD86B.toInt(); else -> Theme.accent2 }, if (q.changePercent >= 0) Theme.GREEN else Theme.RED) }, 54f) { i -> if (compact) { open = "market"; refresh() } }
        items += FW.note((if (f.stale) "داده‌ی ذخیره‌شده (${FNet.ago(f.fetchedAtMs)}) — اتصال برقرار نشد. " else "دریافت ${FNet.ago(f.fetchedAtMs)} · ") + "قیمت‌ها: tgju.org؛ نرخ غیررسمی بازار آزاد، نه نرخ رسمی بانک مرکزی.", 1)
        return GlassCard(Column(items, gap = 6f), pad = 14f, glow = FW.AMBER)
    }

    // ------------------------------------------------------------------ screens
    private fun screen(e: Converters.Entry, out: ArrayList<Node>) {
        val k = e.id
        when (e.kind) {
            Converters.Kind.UNIT -> unitScreen(UnitCatalog.category(e.id.removePrefix("unit:")), k, out)
            Converters.Kind.TRADITIONAL -> {
                val tu = UnitCatalog.traditionalUnits()
                out += FW.card(field("مقدار", "$k:v", "1"), FW.note("یکای سنتی", 1), chips("$k:u", tu.map { it.fa }))
                val u = tu[(s["$k:u"] ?: 0).coerceIn(0, tu.size - 1)]; val cat = UnitCatalog.category(u.category); val x = num("$k:v", 1.0)
                out += resultRows("در دسته‌ی ${cat.fa}", cat.convertAll(x, u.id).filter { it.first.id != u.id }.sortedByDescending { it.first.traditional }.map { (cu, y) -> RowList.Row4(cu.fa, cu.symbol, fmt(y), if (cu.traditional) Theme.accent else FW.BLUE) })
                out += FW.note("ارزش‌های رایج امروزی؛ مقادیر تاریخی در شهرها و دوره‌ها متفاوت بوده‌اند.", 1)
            }
            Converters.Kind.COOKING -> {
                val ing = Cooking.ingredients; val us = Cooking.units
                out += FW.card(field("مقدار", "$k:v", "1"), FW.note("ماده", 1), chips("$k:i", ing.map { it.fa }, 0, Theme.accent2), FW.note("یکای مبدأ", 1), chips("$k:u", us.map { it.fa }))
                val x = num("$k:v", 1.0); val iu = ing[(s["$k:i"] ?: 0).coerceIn(0, ing.size - 1)]; val fu = us[(s["$k:u"] ?: 0).coerceIn(0, us.size - 1)]
                out += resultRows("${iu.fa}", us.filter { it.id != fu.id }.map { u -> RowList.Row4(u.fa, u.symbol, fmt(Cooking.convert(x, fu.id, u.id, iu.id), 2), if (u.isVolume) FW.BLUE else FW.AMBER) })
            }
            Converters.Kind.SIZES -> {
                val ts = Sizes.tables; out += FW.card(chips("$k:t", ts.map { it.fa }))
                val t = ts[(s["$k:t"] ?: 0).coerceIn(0, ts.size - 1)]
                out += FW.card(listOf(FW.title(t.fa), sizeTable(t), FW.note(t.note, 1)), gap = 6f)
            }
            Converters.Kind.NUMBER_BASE -> {
                val bases = listOf(10, 2, 8, 16, 3, 12, 20, 32, 36)
                out += FW.card(FField("عدد", fv("$k:v", "1405"), FInput.EN, "abjad", app!!) { v["$k:v"] = it; refresh() }, FW.note("مبنای عدد ورودی", 1), chips("$k:b", bases.map { Fa.d(it) }))
                val from = bases[(s["$k:b"] ?: 0).coerceIn(0, bases.size - 1)]
                val parsed = try { NumberSystems.parse(NumberSystems.toLatin(fv("$k:v", "1405")), from) } catch (_: Exception) { null }
                if (parsed == null) out += FW.errorCard("عدد نامعتبر", "این عدد در مبنای ${Fa.d(from)} معتبر نیست.")
                else out += resultRows("نمایش در مبناهای دیگر", NumberSystems.namedBases.map { b -> RowList.Row4(b.fa, "مبنای ${Fa.d(b.base)}", if (b.base == 60) NumberSystems.toSexagesimal(parsed.toDouble()) else NumberSystems.format(parsed, b.base, 12), if (b.base == from) Theme.accent else FW.VIOLET) })
            }
            Converters.Kind.ROMAN -> {
                out += FW.card(FField("عدد یا عدد رومی", fv("$k:v", "1405"), FInput.EN, "abjad", app!!) { v["$k:v"] = it; refresh() })
                val t = NumberSystems.toLatin(fv("$k:v", "1405")).trim()
                val n = t.toIntOrNull()
                out += if (n != null) bigResult(try { NumberSystems.toRoman(n) } catch (_: Exception) { "خارج از بازه" }, "به عدد رومی")
                       else bigResult(NumberSystems.fromRoman(t)?.let { Fa.d(it) } ?: "نامعتبر", "به عدد")
                out += FW.note("بازه‌ی ۱ تا ۳٬۹۹۹٬۹۹۹ (با خط بالای حروف برای هزارگان).", 1)
            }
            Converters.Kind.ABJAD -> {
                out += FW.card(FField("عدد یا حروف ابجد", fv("$k:v", "۱۴۰۵"), FInput.FA, "abjad", app!!) { v["$k:v"] = it; refresh() })
                val t = NumberSystems.toLatin(fv("$k:v", "1405")).trim()
                val n = t.toLongOrNull()
                out += if (n != null) bigResult(try { NumberSystems.toAbjad(n) } catch (_: Exception) { "—" }, "به حروف ابجد") else bigResult(Fa.d(NumberSystems.fromAbjad(t)), "ارزش عددی")
            }
            Converters.Kind.DIGITS -> {
                out += FW.card(FField("متن یا عدد", fv("$k:v", "1405.25"), FInput.NUM, "abjad", app!!) { v["$k:v"] = it; refresh() })
                val t = fv("$k:v", "1405.25")
                out += resultRows("ارقام در خط‌های گوناگون", NumberSystems.Script.values().map { sc -> RowList.Row4(sc.fa, sc.en, NumberSystems.toScript(t, sc), FW.VIOLET) })
            }
            Converters.Kind.WORDS -> {
                out += FW.card(FField("عدد یا عدد به حروف", fv("$k:v", "۱۴۰۵"), FInput.NUM, "abjad", app!!) { v["$k:v"] = it; refresh() })
                val t = fv("$k:v", "۱۴۰۵"); val n = ir.nojum.calendar.conv.Fa.parseNumber(t)
                if (n != null) {
                    out += FW.textCard("به حروف", listOf(try { NumberWords.toWords(n) } catch (_: Exception) { "—" }), false)
                    try { out += FW.textCard("ترتیبی", listOf(NumberWords.ordinal(n.toLong())), false, Theme.accent2) } catch (_: Exception) {}
                    try { val (r, tm) = NumberWords.rialWords(n.toLong()); out += FW.textCard("مبلغ", listOf(r, tm), false, FW.AMBER) } catch (_: Exception) {}
                    try { out += FW.textCard("English", listOf(NumberWords.toEnglish(n.toLong())), false, FW.BLUE) } catch (_: Exception) {}
                } else out += bigResult(NumberWords.fromWords(t)?.let { ir.nojum.calendar.conv.Fa.format(it) } ?: "نامعتبر", "به عدد")
            }
            Converters.Kind.TIMEZONE -> {
                out += FW.card(FField("جست‌وجوی شهر یا منطقه", fv("$k:q"), FInput.FA, "globe", app!!) { v["$k:q"] = it; refresh() })
                val q = fv("$k:q").trim(); val now = java.time.Instant.now()
                val zs = if (q.isEmpty()) TimeZones.zones(now, true) else TimeZones.search(q)
                out += resultRows("${Fa.d(zs.size)} منطقه", zs.take(120).map { z -> val t = now.atZone(java.time.ZoneId.of(z.id))
                    RowList.Row4(z.label(true), "${z.id} · ${TimeZones.offsetString(z.offsetSeconds, true)}" + if (TimeZones.isDst(z.id, now)) " · تابستانی" else "", Fa.time(t.hour, t.minute), if (z.id == "Asia/Tehran") Theme.accent else FW.BLUE) })
            }
            Converters.Kind.CURRENCY -> {
                loadRates()
                val codes = listOf("USD", "EUR", "GBP", "AED", "TRY", "CNY", "JPY", "RUB", "CAD", "AUD", "CHF", "INR", "IQD", "AFN", "IRR")
                out += FW.card(field("مبلغ", "$k:v", "100"), FW.note("از ارز", 1), chips("$k:f", codes.map { Currencies.info(it).fa }, 0))
                val r = rates.data
                if (r == null) out += if (rates.loading) FW.loading("دریافت نرخ‌های جهانی…") else FW.errorCard("نرخ‌ها در دسترس نیست", rates.error ?: "") { loadRates(true); refresh() }
                else { val from = codes[(s["$k:f"] ?: 0).coerceIn(0, codes.size - 1)]; val x = num("$k:v", 100.0)
                    out += resultRows("نرخ جهانی (رسمی)", codes.filter { it != from }.mapNotNull { c -> try { RowList.Row4(Currencies.info(c).fa, c, fmt(r.data.convert(x, from, c), 2), Theme.accent2) } catch (_: Exception) { null } })
                    out += FW.note("Rates By Exchange Rate API (open.er-api.com) · نرخ ریال در این منبع رسمی است؛ برای بازار آزاد «بازار آزاد ارز، طلا و سکه» را ببینید." + if (r.stale) " (داده‌ی ذخیره‌شده)" else "", 1) }
            }
            Converters.Kind.IRAN_MARKET -> { loadMarket(); out += marketCard(false); out += FW.pills(listOf("به‌روزرسانی" to { loadMarket(true); refresh() })) }
            Converters.Kind.GOLD -> {
                loadMarket()
                val g18 = market.data?.data?.byCode("GOLD18")?.toman
                val karats = listOf(18.0, 21.0, 22.0, 24.0, 17.0, 14.0)
                out += FW.card(field("وزن (گرم)", "$k:w", "5"), field("قیمت هر گرم طلای ۱۸ عیار (تومان)", "$k:p", g18?.let { Math.round(it).toString() } ?: "11000000"),
                    field("اجرت ساخت (درصد)", "$k:wage", "15"), field("سود فروشنده (درصد)", "$k:pr", "7"), FW.note("عیار", 1), chips("$k:k", karats.map { Fa.d(it.toInt()) }))
                val inv = Calculators.goldInvoice(num("$k:w", 5.0), num("$k:p", g18 ?: 11_000_000.0), num("$k:wage", 15.0), num("$k:pr", 7.0), 10.0, karats[(s["$k:k"] ?: 0).coerceIn(0, karats.size - 1)])
                out += bigResult(money(inv.total) + " تومان", "مبلغ کل فاکتور")
                out += FW.card(FW.kv(listOf("ارزش طلا" to money(inv.goldValue), "اجرت" to money(inv.wage), "سود" to money(inv.profit), "مالیات بر ارزش افزوده (۱۰٪ اجرت و سود)" to money(inv.vat)), FW.AMBER))
                val price = num("$k:p", g18 ?: 11_000_000.0)
                out += resultRows("ارزش ذاتی سکه‌ها", Calculators.coins.map { c -> RowList.Row4(c.fa, "${FT.num(c.grossG, 3)} گرم · عیار ${FT.num(c.karat, 1)}", money(Calculators.coinIntrinsic(c, price)), FW.AMBER) })
            }
            Converters.Kind.PERCENT -> {
                out += FW.card(field("عدد الف", "$k:a", "20"), field("عدد ب", "$k:b", "250"))
                val a = num("$k:a", 20.0); val b = num("$k:b", 250.0)
                out += resultRows("نتیجه‌ها", listOf(RowList.Row4("${fmt(a)}٪ از ${fmt(b)}", null, fmt(Calculators.percentOf(a, b)), Theme.accent),
                    RowList.Row4("${fmt(a)} چند درصد ${fmt(b)} است", null, fmt(Calculators.whatPercent(a, b), 2) + "٪", Theme.accent2),
                    RowList.Row4("تغییر از ${fmt(a)} به ${fmt(b)}", null, fmt(Calculators.percentChange(a, b), 2) + "٪", FW.VIOLET),
                    RowList.Row4("${fmt(b)} به‌علاوه‌ی ${fmt(a)}٪", null, fmt(Calculators.increaseBy(b, a)), Theme.GREEN),
                    RowList.Row4("${fmt(b)} منهای ${fmt(a)}٪", null, fmt(Calculators.decreaseBy(b, a)), Theme.RED)))
            }
            Converters.Kind.DISCOUNT -> {
                out += FW.card(field("قیمت", "$k:p", "1000000"), field("تخفیف اول (٪)", "$k:d1", "20"), field("تخفیف دوم (٪، اختیاری)", "$k:d2", "0"))
                val d = Calculators.discount(num("$k:p", 1e6), num("$k:d1", 20.0), num("$k:d2", 0.0))
                out += bigResult(money(d.finalPrice), "قیمت نهایی")
                out += FW.card(FW.kv(listOf("صرفه‌جویی" to money(d.saved), "تخفیف مؤثر" to fmt(d.effectivePercent, 2) + "٪"), Theme.GREEN))
            }
            Converters.Kind.VAT -> {
                out += FW.card(field("مبلغ", "$k:a", "1000000"), field("نرخ (٪)", "$k:r", "10"))
                val a = num("$k:a", 1e6); val r = num("$k:r", 10.0); val add = Calculators.addVat(a, r); val rem = Calculators.removeVat(a, r)
                out += FW.card(FW.title("افزودن مالیات"), FW.kv(listOf("مالیات" to money(add.vat), "جمع با مالیات" to money(add.gross)), Theme.accent))
                out += FW.card(FW.title("کسر از مبلغ با مالیات"), FW.kv(listOf("مبلغ خالص" to money(rem.net), "مالیات نهفته" to money(rem.vat)), Theme.accent2))
                out += FW.note("نرخ مالیات بر ارزش افزوده‌ی ایران در سال ۱۴۰۵: ۱۰٪", 1)
            }
            Converters.Kind.TIP -> {
                out += FW.card(field("مبلغ صورت‌حساب", "$k:b", "1500000"), field("انعام (٪)", "$k:p", "10"), field("تعداد نفرات", "$k:n", "4"))
                val t = Calculators.tip(num("$k:b", 1.5e6), num("$k:p", 10.0), num("$k:n", 4.0).toInt().coerceAtLeast(1))
                out += bigResult(money(t.perPerson), "سهم هر نفر")
                out += FW.card(FW.kv(listOf("انعام" to money(t.tip), "جمع کل" to money(t.total)), Theme.accent))
            }
            Converters.Kind.LOAN -> {
                out += FW.card(field("مبلغ وام", "$k:p", "300000000"), field("نرخ سود سالانه (٪)", "$k:r", "23"), field("تعداد اقساط (ماه)", "$k:m", "36"))
                val m = num("$k:m", 36.0).toInt().coerceIn(1, 600)
                val l = Calculators.loan(num("$k:p", 3e8), num("$k:r", 23.0), m, true)
                out += bigResult(money(l.monthlyPayment), "قسط ماهانه")
                out += FW.card(FW.kv(listOf("بازپرداخت کل" to money(l.totalPayment), "سود کل" to money(l.totalInterest)), FW.AMBER))
                out += resultRows("جدول اقساط (۱۲ قسط نخست)", l.schedule.take(12).map { r -> RowList.Row4("قسط ${Fa.d(r.month)}", "سود ${money(r.interest)} · اصل ${money(r.principal)}", "مانده ${money(r.balance)}", FW.AMBER) })
            }
            Converters.Kind.BMI -> {
                out += FW.card(field("وزن (کیلوگرم)", "$k:w", "70"), field("قد (سانتی‌متر)", "$k:h", "175"))
                val b = Calculators.bmi(num("$k:w", 70.0), num("$k:h", 175.0))
                out += bigResult(fmt(b.bmi, 1), b.classFa)
                out += FW.card(FW.kv(listOf("وزن سالم برای این قد" to "${fmt(b.healthyMinKg, 1)} تا ${fmt(b.healthyMaxKg, 1)} کیلوگرم", "BMI Prime" to fmt(b.bmiPrime, 2)), Theme.GREEN))
            }
        }
    }

    private fun unitScreen(cat: ConvCategory, k: String, out: ArrayList<Node>) {
        out += FW.card(field("مقدار", "$k:v", "1"), FW.note("یکای مبدأ", 1), chips("from:$k", cat.units.map { it.fa + if (it.symbol.isNotBlank() && it.symbol != it.fa) " (${it.symbol})" else "" }))
        val from = cat.units[(s["from:$k"] ?: 0).coerceIn(0, cat.units.size - 1)]; val x = num("$k:v", 1.0)
        out += resultRows("${fmt(x)} ${from.fa} برابر است با", try { cat.convertAll(x, from.id).filter { it.first.id != from.id }.map { (u, y) -> RowList.Row4(u.fa, u.en + if (u.traditional) " · سنتی" else "", fmt(y) + " " + u.symbol, if (u.traditional) Theme.accent else FW.BLUE) } } catch (_: Exception) { emptyList() })
        cat.note?.let { if (it.isNotBlank()) out += FW.note(it, 1) }
    }

    private fun resultRows(title: String, rows: List<RowList.Row4>) = FW.card(FW.title(title), RowList(rows, 56f), gap = 6f)
    private fun bigResult(v: String, label: String) = GlassCard(Custom(110f) { g, w, h ->
        g.radial(w / 2, h / 2, 140f, intArrayOf(C.a(Theme.accent, .22f), C.a(Theme.accent, 0f)))
        var sz = 34f; while (sz > 14f && g.textWidth(v, sz, 2) > w - 20f) sz -= 1f
        g.glowText(v, w / 2, 44f, sz, Theme.accent, C.a(Theme.accent, .6f), 10f, 0, 2)
        g.text(label, w / 2, 90f, 13f, Theme.TEXT2, 0, 1)
    }, pad = 12f, glow = Theme.accent)

    private fun sizeTable(t: Sizes.Table): Node {
        val rh = 30f
        return Custom((t.rows.size + 1) * rh) { g, w, _ ->
            val cw = w / t.columns.size
            g.rrect(0f, 0f, w, rh, 9f, C.a(Theme.accent, .14f))
            for ((i, c) in t.columns.withIndex()) g.text(g.ellip(c.fa, cw - 4f, 11f, 1), w - (i + .5f) * cw, rh / 2, 11f, Theme.accent, 0, 1)
            for ((r, row) in t.rows.withIndex()) { val y = (r + 1) * rh; if (r % 2 == 1) g.rect(0f, y, w, rh, 0x08FFFFFF)
                for ((i, c) in row.withIndex()) g.text(g.ellip(Sizes.cellText(c), cw - 4f, 12f), w - (i + .5f) * cw, y + rh / 2, 12f, Theme.TEXT2, 0, 0) }
        }
    }
}

/** Rial / Toman display choice for market prices. */
object MarketPref { @Volatile @JvmStatic var rial = false }
