package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.conv.Fetched
import ir.nojum.calendar.conv.IranMarket
import ir.nojum.calendar.gfx.ui.*

/** Lightweight RSS 2.0 / Atom parser (no XML library: tolerant regex over items). */
object Rss {
    class Item(val title: String, val link: String, val date: String, val desc: String, val image: String = "", val full: String = "", var source: String = "") { val ms: Long by lazy { parseDate(date) } }
    /** RFC 822 (RSS) or ISO 8601 (Atom) → epoch ms; 0 if unknown. */
    fun parseDate(raw: String): Long {
        val d = raw.trim().map { c -> if (c in '۰'..'۹') '0' + (c - '۰') else c }.joinToString("")
        if (d.isEmpty()) return 0L
        try { return java.time.ZonedDateTime.parse(d.replace(Regex("\\s+"), " ").replace(" GMT", " +0000").replace(" UTC", " +0000").replace(" UT", " +0000"), java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() } catch (_: Exception) {}
        try { return java.time.OffsetDateTime.parse(d).toInstant().toEpochMilli() } catch (_: Exception) {}
        try { return java.time.Instant.parse(d).toEpochMilli() } catch (_: Exception) {}
        try { return java.time.LocalDateTime.parse(d.take(19)).atZone(java.time.ZoneId.of("Asia/Tehran")).toInstant().toEpochMilli() } catch (_: Exception) {}
        try { val f = java.time.format.DateTimeFormatter.ofPattern("EEE, d MMM yyyy HH:mm:ss Z", java.util.Locale.ENGLISH); return java.time.ZonedDateTime.parse(d, f).toInstant().toEpochMilli() } catch (_: Exception) {}
        try { val f = java.time.format.DateTimeFormatter.ofPattern("EEE, d MMM yyyy HH:mm Z", java.util.Locale.ENGLISH); return java.time.ZonedDateTime.parse(d, f).toInstant().toEpochMilli() } catch (_: Exception) {}
        return 0L
    }
    /** «یکشنبه ۲۴ آبان ۱۴۰۵ · ساعت ۱۳:۴۵ · ۲۰ دقیقه پیش» */
    fun when_(it: Item): String {
        val ms = it.ms; if (ms <= 0L) return it.date
        val ago = (System.currentTimeMillis() - ms) / 60000
        val rel = when { ago < 1 -> "همین حالا"; ago < 60 -> "${Fa.d(ago.toInt())} دقیقه پیش"; ago < 1440 -> "${Fa.d((ago / 60).toInt())} ساعت و ${Fa.d((ago % 60).toInt())} دقیقه پیش"; else -> "${Fa.d((ago / 1440).toInt())} روز پیش" }
        return "${FT.jLong(FT.jdnOf(ms))} · ساعت ${FT.hms(ms)} · $rel"
    }
    private fun tag(x: String, t: String): String {
        val m = Regex("<$t(?:\\s[^>]*)?>([\\s\\S]*?)</$t>", RegexOption.IGNORE_CASE).find(x) ?: return ""
        return clean(m.groupValues[1])
    }
    fun clean(s: String) = s.replace(Regex("<!\\[CDATA\\[([\\s\\S]*?)]]>"), "$1").replace(Regex("<[^>]+>"), " ")
        .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'").replace("&nbsp;", " ").replace(Regex("\\s+"), " ").trim()
    fun parse(xml: String): List<Item> {
        val blocks = Regex("<(item|entry)(?:\\s[^>]*)?>([\\s\\S]*?)</\\1>", RegexOption.IGNORE_CASE).findAll(xml).map { it.groupValues[2] }.toList()
        return blocks.map { b ->
            val link = tag(b, "link").ifEmpty { Regex("<link[^>]*href=\"([^\"]+)\"", RegexOption.IGNORE_CASE).find(b)?.groupValues?.get(1) ?: "" }
            val img = Regex("<enclosure[^>]*url=\"([^\"]+)\"[^>]*", RegexOption.IGNORE_CASE).find(b)?.groupValues?.get(1)
                ?: Regex("<media:(?:content|thumbnail)[^>]*url=\"([^\"]+)\"", RegexOption.IGNORE_CASE).find(b)?.groupValues?.get(1)
                ?: Regex("<img[^>]*src=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE).find(b.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\""))?.groupValues?.get(1) ?: ""
            val full = tag(b, "content:encoded").ifEmpty { tag(b, "description").ifEmpty { tag(b, "summary") } }
            Item(tag(b, "title"), link, tag(b, "pubDate").ifEmpty { tag(b, "updated").ifEmpty { tag(b, "published") } }, full.take(400), img.replace("&amp;", "&").let { if (it.startsWith("//")) "https:$it" else it }, full.take(4000))
        }
    }
    /** Category → feeds. */
    val CATS: List<Pair<String, List<Pair<String, String>>>> = listOf(
        "خبرگزاری‌ها" to listOf("ایرنا" to "https://www.irna.ir/rss", "ایسنا" to "https://www.isna.ir/rss", "مهر" to "https://www.mehrnews.com/rss", "تسنیم" to "https://www.tasnimnews.com/fa/rss/feed/0/7/0",
            "فارس" to "https://www.farsnews.ir/rss", "ایلنا" to "https://www.ilna.ir/rss", "باشگاه خبرنگاران" to "https://www.yjc.ir/fa/rss/allnews", "خبرگزاری صداوسیما" to "https://www.iribnews.ir/fa/rss/allnews",
            "خبرگزاری دانشجو" to "https://www.snn.ir/fa/rss/allnews", "پانا" to "https://www.pana.ir/rss", "آنا" to "https://ana.ir/rss", "ایکنا (قرآنی)" to "https://iqna.ir/fa/rss/allnews",
            "حوزه" to "https://www.hawzahnews.com/rss", "دفاع‌پرس" to "https://defapress.ir/rss", "شبستان" to "https://www.shabestan.ir/rss", "ابنا" to "https://www.abna24.com/rss", "شانا (نفت)" to "https://www.shana.ir/rss",
            "ایرنا انگلیسی" to "https://en.irna.ir/rss", "تسنیم انگلیسی" to "https://www.tasnimnews.com/en/rss/feed/0/7/0", "مهر انگلیسی" to "https://en.mehrnews.com/rss"),
        "سایت‌ها و روزنامه‌ها" to listOf("خبرآنلاین" to "https://www.khabaronline.ir/rss", "همشهری‌آنلاین" to "https://www.hamshahrionline.ir/rss", "مشرق" to "https://www.mashreghnews.ir/rss",
            "عصر ایران" to "https://www.asriran.com/fa/rss/allnews", "انتخاب" to "https://www.entekhab.ir/fa/rss/allnews", "تابناک" to "https://www.tabnak.ir/fa/rss/allnews", "فرارو" to "https://fararu.com/fa/rss/allnews",
            "خبرفوری" to "https://www.khabarfoori.com/fa/rss/allnews", "رویداد۲۴" to "https://www.rouydad24.ir/fa/rss/allnews", "نامه‌نیوز" to "https://www.namehnews.com/fa/rss/allnews",
            "آفتاب‌نیوز" to "https://aftabnews.ir/fa/rss/allnews", "دیده‌بان ایران" to "https://www.didbaniran.ir/fa/rss/allnews", "برترین‌ها" to "https://www.bartarinha.ir/fa/rss/allnews",
            "جماران" to "https://www.jamaran.news/rss", "الف" to "https://www.alef.ir/rss", "اطلاعات" to "https://www.ettelaat.com/rss", "کیهان" to "https://www.kayhan.ir/fa/rss/allnews",
            "جوان" to "https://www.javanonline.ir/fa/rss/allnews", "شرق" to "https://www.sharghdaily.com/fa/rss/allnews", "اعتماد" to "https://www.etemadonline.com/rss", "هم‌میهن" to "https://hammihanonline.ir/rss",
            "قدس آنلاین" to "https://www.qudsonline.ir/rss", "شهرآرا" to "https://shahraranews.ir/rss", "تهران‌تایمز" to "https://www.tehrantimes.com/rss", "پرس‌تی‌وی" to "https://www.presstv.ir/rss.xml"),
        "اقتصادی" to listOf("دنیای اقتصاد" to "https://www.donya-e-eqtesad.com/fa/rss/allnews", "اقتصادنیوز" to "https://www.eghtesadnews.com/fa/rss/allnews", "اقتصادآنلاین" to "https://www.eghtesadonline.com/rss",
            "اکوایران" to "https://ecoiran.com/rss", "تجارت‌نیوز" to "https://tejaratnews.com/feed", "بورس‌نیوز" to "https://www.boursenews.ir/fa/rss/allnews", "سنا (بورس)" to "https://www.sena.ir/rss",
            "خبرگزاری اقتصادی ایران (ایبنا)" to "https://www.ibena.ir/rss", "پول‌نیوز" to "https://www.poolnews.ir/fa/rss/allnews"),
        "ورزشی" to listOf("ورزش سه" to "https://www.varzesh3.com/rss/all", "خبر ورزشی" to "https://www.khabarvarzeshi.com/rss", "ایسنا ورزشی" to "https://www.isna.ir/rss/tp/24",
            "تسنیم ورزشی" to "https://www.tasnimnews.com/fa/rss/feed/0/7/3", "فوتبالی" to "https://www.footballi.net/rss", "BBC Sport" to "https://feeds.bbci.co.uk/sport/rss.xml"),
        "فناوری و علم" to listOf("زومیت" to "https://www.zoomit.ir/feed/", "دیجیاتو" to "https://digiato.com/feed", "گجت‌نیوز" to "https://gadgetnews.net/feed/", "دیجی‌کالا مگ" to "https://www.digikala.com/mag/feed/",
            "ایسنا علمی" to "https://www.isna.ir/rss/tp/5", "The Verge" to "https://www.theverge.com/rss/index.xml", "Ars Technica" to "https://feeds.arstechnica.com/arstechnica/index"),
        "نجوم و فضا" to listOf("ناسا" to "https://www.nasa.gov/news-release/feed/", "اسپیس‌دات‌کام" to "https://www.space.com/feeds/all", "ScienceDaily نجوم" to "https://www.sciencedaily.com/rss/space_time/astronomy.xml",
            "Sky & Telescope" to "https://skyandtelescope.org/feed/", "Universe Today" to "https://www.universetoday.com/feed/", "ESA" to "https://www.esa.int/rssfeed/Our_Activities/Space_Science", "EarthSky" to "https://earthsky.org/feed/"),
        "فارسی‌زبان خارجی" to listOf("بی‌بی‌سی فارسی" to "https://feeds.bbci.co.uk/persian/rss.xml", "ایران اینترنشنال" to "https://www.iranintl.com/feed", "دویچه‌وله فارسی" to "https://rss.dw.com/xml/rss-per-all",
            "ایندیپندنت فارسی" to "https://www.independentpersian.com/rss.xml", "یورونیوز فارسی" to "https://parsi.euronews.com/rss", "رادیو فردا" to "https://www.radiofarda.com/api/", "آر‌اف‌ای فارسی" to "https://www.rfi.fr/fa/rss",
            "رادیو زمانه" to "https://www.radiozamaneh.com/feed/", "ایران‌وایر" to "https://iranwire.com/fa/feed/", "کیهان لندن" to "https://kayhan.london/fa/feed"),
        "بین‌المللی" to listOf("BBC World" to "https://feeds.bbci.co.uk/news/world/rss.xml", "Al Jazeera" to "https://www.aljazeera.com/xml/rss/all.xml", "The Guardian" to "https://www.theguardian.com/world/rss",
            "NYTimes World" to "https://rss.nytimes.com/services/xml/rss/nyt/World.xml", "DW" to "https://rss.dw.com/rdf/rss-en-all", "France 24" to "https://www.france24.com/en/rss", "Euronews" to "https://www.euronews.com/rss",
            "CNN" to "http://rss.cnn.com/rss/edition.rss", "BBC عربی" to "https://feeds.bbci.co.uk/arabic/rss.xml", "NPR" to "https://feeds.npr.org/1001/rss.xml"))
    val DEFAULTS: List<Pair<String, String>> get() = CATS.flatMap { it.second }
    /** Fetches several feeds in parallel (≤ 8 s) and merges them newest first. */
    fun merged(feeds: List<Pair<String, String>>, get: (String) -> String): List<Item> {
        val pool = java.util.concurrent.Executors.newFixedThreadPool(8)
        try {
            val fut = feeds.map { (n, u) -> pool.submit<List<Item>> { try { parse(get(u)).take(15).onEach { it.source = n } } catch (_: Throwable) { emptyList() } } }
            val out = ArrayList<Item>(); val end = System.currentTimeMillis() + 9000
            for (f in fut) try { out += f.get(maxOf(1L, end - System.currentTimeMillis()), java.util.concurrent.TimeUnit.MILLISECONDS) } catch (_: Throwable) {}
            return out.filter { it.title.isNotBlank() }.distinctBy { it.title }.sortedByDescending { it.ms }.take(80)
        } finally { pool.shutdownNow() }
    }
}

object OnlinePage : FPage() {
    private var app: NojumApp? = null
    @JvmStatic var tab = 0; @JvmStatic var mview = 0; private var feed = -1; private var cat = 0; private var newName = ""; private var newUrl = ""
    private val news = Async<List<Rss.Item>>()
    private val market = Async<Fetched<IranMarket.Snapshot>>()
    private var amount = "1"; private var from = "USD"; private var to = "IRT"
    private val kv get() = app?.s?.kv
    private fun feeds(): List<Pair<String, String>> = Rss.DEFAULTS + (kv?.str("rss.custom", "") ?: "").split('\n').filter { it.contains('\t') }.map { it.substringBefore('\t') to it.substringAfter('\t') }
    override fun onOpen(app: NojumApp) { this.app = app }
    override fun content(app: NojumApp): List<Node> {
        this.app = app
        val out = ArrayList<Node>()
        out += SelChips(listOf("اخبار و RSS", "مبدل ارز بازار", "ارز همه‌ی کشورها", "افزودن خبرخوان"), tab) { tab = it; refresh() }
        when (tab) {
            0 -> {
                val cats = Rss.CATS.map { it.first } + "خبرخوان‌های من"
                cat = cat.coerceIn(0, cats.size - 1)
                out += SelChips(cats, cat, FW.BLUE, 12.5f) { cat = it; feed = -1; news.key = null; refresh() }
                val custom = (kv?.str("rss.custom", "") ?: "").split('\n').filter { it.contains('\t') }.map { it.substringBefore('\t') to it.substringAfter('\t') }
                val fs = if (cat < Rss.CATS.size) Rss.CATS[cat].second else custom
                if (fs.isEmpty()) { out += FW.card(EmptyArt("art_notes", "هنوز خبرخوانی اضافه نکرده‌اید؛ از زبانه‌ی «افزودن خبرخوان» اضافه کنید.")); return out }
                feed = feed.coerceIn(-1, fs.size - 1)
                out += SelChips(listOf("همه (جدیدترین)") + fs.map { it.first }, feed + 1) { feed = it - 1; news.key = null; refresh() }
                val key = "$cat/$feed"
                val work: () -> List<Rss.Item> = if (feed < 0) ({ Rss.merged(fs) { u -> FNet.http.get(u) } }) else ({ val u = fs[feed]; Rss.parse(FNet.http.get(u.second)).take(50).onEach { it.source = u.first }.sortedByDescending { it.ms } })
                news.load(key, false, { root }, work)
                val l = news.data
                when {
                    news.loading && l == null -> out += FW.loading(if (feed < 0) "دریافت هم‌زمان از ${Fa.d(fs.size)} خبرگزاری…" else "دریافت خبرها…")
                    l == null -> out += FW.errorCard("خبرها دریافت نشد", (news.error ?: "").take(160)) { news.load(key, true, { root }, work); refresh() }
                    l.isEmpty() -> out += FW.card(FW.note("این خبرخوان موردی نداشت یا در دسترس نبود."))
                    else -> { val imgs = kv?.bool("rss.images", true) ?: true
                        if (news.at > 0) out += FW.note("به‌روزرسانی: ساعت ${FT.hms(news.at)} · ${Fa.d(l.size)} خبر", 1)
                        for (it in l) { val item = it
                            val parts = ArrayList<Node>()
                            if (imgs && item.image.isNotEmpty()) parts += Custom(170f) { g, w, h -> if (!g.netImage(item.image, 0f, 0f, w, h, 14f)) { g.rrect(0f, 0f, w, h, 14f, 0x14FFFFFF); g.text("در حال بارگیری تصویر…", w / 2, h / 2, 11f, Theme.TEXT3, 0, 0) } }
                            if (item.source.isNotEmpty()) parts += Label(item.source, 11f, Theme.accent, 2)
                            parts += Label(item.title, 15f, Theme.TEXT, 2); if (item.desc.isNotBlank() && item.desc != item.title) parts += Label(teaser(item.desc), 12.5f, Theme.TEXT2)
                            parts += Label(Rss.when_(item), 11f, Theme.TEXT3, 0, 1)
                            out += GlassCard(Column(parts, gap = 6f), pad = 14f) { detail(app, item) } } }
                }
                out += FW.pills(listOf("تازه‌سازی" to { news.load(key, true, { root }, work); refresh() },
                    (if (kv?.bool("rss.images", true) != false) "بستن تصاویر" else "نمایش تصاویر") to { kv?.put("rss.images", !(kv?.bool("rss.images", true) ?: true)); refresh() }))
                out += FW.attribution("${Fa.d(Rss.DEFAULTS.size)} خبرخوان در ${Fa.d(Rss.CATS.size)} دسته. تاریخ و ساعت هر خبر به وقت ${PlaceStore.current.name.ifEmpty { "گوشی" }} نمایش داده می‌شود.")
            }
            1 -> {
                market.load("m", false, { root }) { FNet.market.latest(false) }
                val fm = market.data; val sn = fm?.data
                // review 5-H4: data served from the cache (network failed) is never labelled «لحظه‌ای»; its age is shown; a quote
                // the source itself has not updated for > 3 h is shown with its own time (gldata fix pass)
                val ageMs = if (fm != null) System.currentTimeMillis() - fm.fetchedAtMs else 0L
                val stale = fm != null && (fm.stale || ageMs !in 0..3 * 3_600_000L)
                // the source's own quote time: tgju keeps serving frozen quotes when its feed stalls (and overnight / on holidays)
                val mkAt = sn?.marketTimeMs; val mkOld = mkAt != null && System.currentTimeMillis() - mkAt > 3 * 3_600_000L
                fun at(ms: Long) = (if (FT.jdnOf(ms) == FT.todayJdn()) "" else FT.jNoYear(FT.jdnOf(ms)) + " ") + "ساعت " + FT.hm(ms)
                val liveLabel = if (stale) "داده‌ی ذخیره‌شده (${FNet.ago(fm!!.fetchedAtMs)})" else if (mkOld) "آخرین نرخ منبع (${at(mkAt!!)})" else "قیمت لحظه‌ای بازار آزاد"
                if (sn == null) out += if (market.loading) FW.loading("دریافت نرخ بازار آزاد…") else FW.errorCard("نرخ بازار در دسترس نیست", market.error ?: "") { market.load("m", true, { root }) { FNet.market.latest(true) }; refresh() }
                else {
                    val unitT = kv?.int("fx.unit", 0) ?: 0   // 0 toman 1 rial
                    if (stale) out += FW.note("⚠ اتصال به منبع برقرار نشد؛ این نرخ‌ها ${FNet.ago(fm!!.fetchedAtMs)} ذخیره شده‌اند و ممکن است قدیمی باشند.", 1)
                    else if (mkOld) out += FW.note("منبع از ${at(mkAt!!)} نرخ تازه‌ای منتشر نکرده است (بازار بسته یا منبع متوقف)؛ نرخ‌ها مربوط به همان زمان‌اند.", 1)
                    // home ticker / notification (n8.fx): written only from a fresh fetch and always tagged with the quote's own time, so a
                    // value shown later never passes for a current price; cached data older than 24 h removes it
                    if (stale && ageMs >= 24 * 3_600_000L) kv?.put("n8.fx", "")
                    if (!stale) try { val usd = sn.byCode("USD"); val coin = sn.byCode("COIN_EMAMI") ?: sn.byCode("COIN_BAHAR")   // review 5-M9: the real codes of market.json
                        val tag = (mkAt ?: fm!!.fetchedAtMs).let { " (${at(it)})" }
                        kv?.put("n8.fx", listOfNotNull(usd?.let { "دلار ${FT.group(Math.round(it.toman))}" }, coin?.let { "سکه ${FT.group(Math.round(it.toman))}" }).joinToString(" · ") + " تومان" + tag) } catch (_: Throwable) {}
                    out += SelChips(listOf("مبدل", "فهرست نرخ‌ها", "کارت‌ها", "تابلوی بزرگ", "سکه و طلا"), mview, FW.AMBER, 12.5f) { mview = it; refresh() }
                    out += SelChips(listOf("به تومان", "به ریال"), unitT, Theme.accent2, 12f) { kv?.put("fx.unit", it); refresh() }
                    fun pr(q: IranMarket.Quote) = if (q.def.kind == "global") "${FT.num(q.unitPrice, 2)} دلار" else if (unitT == 0) "${FT.group(Math.round(q.toman))} تومان" else "${FT.group(Math.round(q.unitPrice))} ریال"
                    fun chg(q: IranMarket.Quote) = (if (q.direction == "low") "▼ " else if (q.direction == "high") "▲ " else "") + FT.num(q.changePercent, 2) + "٪"
                    fun cc(q: IranMarket.Quote) = if (q.direction == "low") Theme.RED else if (q.direction == "high") Theme.GREEN else Theme.TEXT2
                    when (mview) {
                        1 -> out += FW.card(FW.title("ارزها", liveLabel), RowList(sn.currencies().map { q -> RowList.Row4(q.def.fa, "${q.def.code} · بیشترین ${FT.group(Math.round(if (unitT == 0) q.high / 10 / q.def.per else q.high / q.def.per))} · ساعت ${Fa.d(q.timeText)}", pr(q) + "  " + chg(q), cc(q), Theme.TEXT) }, 56f))
                        2 -> { val qs = sn.currencies().take(24)
                            for (i in qs.indices step 2) out += Row(listOfNotNull(tile(qs[i], ::pr, ::chg, ::cc), if (i + 1 < qs.size) tile(qs[i + 1], ::pr, ::chg, ::cc) else Spacer(96f)), gap = 10f) }
                        3 -> { val main = listOf("USD", "EUR", "GBP", "AED", "TRY").mapNotNull { sn.byCode(it) }
                            for (q in main) out += GlassCard(Custom(118f) { g, w, h ->
                                g.text(q.def.fa, w, 20f, 16f, Theme.TEXT2, 1, 1); g.text(q.def.code, 0f, 20f, 13f, Theme.TEXT3, -1, 1)
                                val big = if (unitT == 0) FT.group(Math.round(q.toman)) else FT.group(Math.round(q.unitPrice))
                                var sz = 44f; while (sz > 18f && g.textWidth(big, sz, 2) > w * .8f) sz -= 2f
                                g.glowText(big, w / 2, 66f, sz, cc(q), C.a(cc(q), .45f), 12f, 0, 2)
                                g.text((if (unitT == 0) "تومان" else "ریال") + " · " + chg(q) + " · ساعت ${Fa.d(q.timeText)}", w / 2, 104f, 12f, Theme.TEXT2, 0, 0) }, pad = 14f, glow = cc(q)) }
                        4 -> { out += FW.card(FW.title("سکه"), RowList(sn.coins().map { q -> RowList.Row4(q.def.fa, chg(q), pr(q), cc(q), Theme.TEXT) }, 52f))
                            out += FW.card(FW.title("طلا و انس جهانی"), RowList(sn.gold().map { q -> RowList.Row4(q.def.fa, chg(q), pr(q), cc(q), Theme.TEXT) }, 52f)) }
                        else -> {
                        val codes = listOf("IRT" to "تومان", "IRR" to "ریال") + sn.quotes.values.filter { it.def.kind != "global" }.map { it.def.code to it.def.fa }
                        out += numField(app, "مقدار", amount) { amount = it; refresh() }
                        out += FW.title("از"); out += SelChips(codes.map { it.second }, codes.indexOfFirst { it.first == from }.coerceAtLeast(0)) { from = codes[it].first; refresh() }
                        out += FW.title("به"); out += SelChips(codes.map { it.second }, codes.indexOfFirst { it.first == to }.coerceAtLeast(0), Theme.accent2) { to = codes[it].first; refresh() }
                        val a = FInput.parse(amount) ?: 0.0
                        val r = try { sn.convert(a, from, to) } catch (e: Exception) { Double.NaN }
                        val nm = codes.firstOrNull { it.first == to }?.second ?: to
                        out += FW.hero(if (r.isNaN()) "—" else "${FT.group(Math.round(r))} $nm", "${amount} ${codes.firstOrNull { it.first == from }?.second ?: from} · نرخ بازار آزاد (tgju)", "convert", 0xFFFFB84A.toInt())
                        if (!r.isNaN() && r < 100) out += FW.note("دقیق: ${FT.num(r, 4)}", 1)
                        out += FW.pills(listOf("جابه‌جایی" to { val t = from; from = to; to = t; refresh() }, "تازه‌سازی نرخ‌ها" to { market.load("m", true, { root }) { FNet.market.latest(true) }; refresh() }))
                        }
                    }
                    out += FW.attribution("نرخ‌ها: tgju.org، بازار آزاد و غیررسمی. هر تومان = ۱۰ ریال.")
                }
            }
            2 -> out.addAll(WorldMoney.content(app, this))
            else -> {
                out += FField("نام خبرخوان", newName, FInput.FA, "font", app) { newName = it }
                out += FField("نشانی RSS (https://…)", newUrl, FInput.EN, "globe", app) { newUrl = it }
                out += Button("افزودن", "plus") {
                    if (!newUrl.startsWith("http")) { app.toast("نشانی معتبر نیست"); return@Button }
                    kv?.put("rss.custom", ((kv?.str("rss.custom", "") ?: "") + "\n" + newName.ifBlank { newUrl } + "\t" + newUrl.trim()).trim()); newName = ""; newUrl = ""; tab = 0; cat = Rss.CATS.size; feed = -1; refresh() }
                val custom = (kv?.str("rss.custom", "") ?: "").split('\n').filter { it.contains('\t') }
                if (custom.isNotEmpty()) out += FW.card(listOf(FW.title("خبرخوان‌های شما")) + custom.map { line -> ListItem(line.substringBefore('\t'), line.substringAfter('\t'), "globe", trailing = Button("حذف", null, false, 36f) { kv?.put("rss.custom", custom.filter { it != line }.joinToString("\n")); refresh() }) })
            }
        }
        return out
    }
    private fun tile(q: IranMarket.Quote, pr: (IranMarket.Quote) -> String, chg: (IranMarket.Quote) -> String, cc: (IranMarket.Quote) -> Int) = GlassCard(Custom(80f) { g, w, h ->
        g.text(q.def.fa, w, 14f, 13f, Theme.TEXT, 1, 2); g.text(q.def.code, 0f, 14f, 10.5f, Theme.TEXT3, -1, 0)
        val p = pr(q); var sz = 16f; while (sz > 10f && g.textWidth(p, sz, 2) > w) sz -= .5f
        g.text(p, w, 44f, sz, Theme.TEXT, 1, 2); g.text(chg(q), w, 68f, 11.5f, cc(q), 1, 1) }, pad = 12f)
    private fun detail(app: NojumApp, it: Rss.Item) {
        val body = Column(arrayListOf(Label(it.full.take(1800).ifEmpty { it.desc }, 13.5f, Theme.TEXT, 0, 1, 1.8f), Label(Rss.when_(it), 11f, Theme.TEXT3, 0, 1)), gap = 8f)
        app.showDialog(Dialog(it.title, body, listOf("باز کردن در مرورگر" to { app.host.action("url", it.link) }, "بستن" to {})))
    }
}

/** Every country's currency (CLDR, Persian names) with live conversion (open.er-api.com) and the calendars each country uses. */
object WorldMoney {
    class C(val cc: String, val fa: String, val en: String, val code: String, val curFa: String, val curEn: String, val sym: String)
    val list: List<C> by lazy { ir.nojum.calendar.core.Res.text("feat/currencies.tsv").lines().filter { it.isNotBlank() }.map { val p = it.split('\t'); C(p[0], p[1], p[2], p[3], p[4], p[5], p[6]) } }
    private val rates = Async<Map<String, Double>>()
    private var amount = "100"; private var from = "USD"; private var to = "EUR"; private var q = ""; private var pickFor = 0
    val CAL = mapOf("IR" to "هجری شمسی (رسمی) · هجری قمری (مذهبی) · میلادی", "AF" to "هجری شمسی (برجی) · هجری قمری", "SA" to "هجری قمری ام‌القری · میلادی",
        "IL" to "عبری · میلادی", "ET" to "اتیوپیایی (رسمی)", "ER" to "اتیوپیایی/گعز · میلادی", "TH" to "بودایی تایلندی (سال +۵۴۳)", "KH" to "بودایی · میلادی", "LA" to "بودایی · میلادی", "MM" to "برمه‌ای · میلادی",
        "LK" to "بودایی · سینهالی · میلادی", "NP" to "ویکرم سموت (رسمی) · نپال سموت", "IN" to "ملی هند (شکه) · میلادی · تقویم‌های محلی", "BD" to "بنگالی · میلادی · قمری", "CN" to "میلادی (رسمی) · چینی قمری‌خورشیدی (جشن‌ها)",
        "TW" to "مینگو (سال جمهوری) · چینی", "HK" to "میلادی · چینی", "MO" to "میلادی · چینی", "SG" to "میلادی · چینی · هجری · هندی", "VN" to "میلادی · ویتنامی قمری", "KR" to "میلادی · کره‌ای قمری",
        "KP" to "میلادی (سال جوچه تا ۲۰۲۴)", "JP" to "میلادی · دوره‌های امپراتوری ژاپن (ریوا)", "MN" to "میلادی · مغولی قمری", "BT" to "بوتانی قمری · میلادی", "TJ" to "میلادی · نوروز رسمی",
        "IQ" to "میلادی · هجری قمری", "SY" to "میلادی · هجری قمری · سریانی", "EG" to "میلادی · هجری قمری · قبطی", "TR" to "میلادی (رسمی) · هجری قمری (مذهبی)", "PK" to "میلادی · هجری قمری",
        "MY" to "میلادی · هجری قمری", "ID" to "میلادی · هجری قمری · جاوه‌ای", "AE" to "میلادی · هجری قمری", "QA" to "میلادی · هجری قمری", "KW" to "میلادی · هجری قمری", "BH" to "میلادی · هجری قمری",
        "OM" to "میلادی · هجری قمری", "YE" to "میلادی · هجری قمری", "JO" to "میلادی · هجری قمری", "LB" to "میلادی · هجری قمری", "LY" to "میلادی · هجری قمری", "DZ" to "میلادی · هجری قمری · بربری",
        "MA" to "میلادی · هجری قمری · بربری", "TN" to "میلادی · هجری قمری", "SD" to "میلادی · هجری قمری", "AZ" to "میلادی · نوروز", "UZ" to "میلادی", "KZ" to "میلادی · نوروز (نوریز)")
    @Volatile private var savedAt = 0L
    private const val CK = "er_api_usd"
    /** Worker thread only. Network through [FNet.http]; on failure the last saved copy (its age shown); a fresh copy is used for 3 h. */
    private fun fetch(force: Boolean): Map<String, Double> {
        fun parse(t: String): Map<String, Double> { val n = ir.nojum.calendar.conv.Json.node(t)["rates"]
            return list.map { it.code }.distinct().mapNotNull { c -> n[c].dblOrNull()?.let { c to it } }.toMap().also { if (it.isEmpty()) throw java.io.IOException("پاسخ بدون نرخ") } }
        val cached = try { FNet.cache.read(CK) } catch (_: Throwable) { null }
        if (!force && cached != null && System.currentTimeMillis() - cached.first < 3 * 3600_000L) try { return parse(cached.second).also { savedAt = cached.first } } catch (_: Throwable) {}
        return try { val t = FNet.http.get("https://open.er-api.com/v6/latest/USD"); parse(t).also { try { FNet.cache.write(CK, t) } catch (_: Throwable) {}; savedAt = System.currentTimeMillis() } }
        catch (e: Throwable) { if (cached != null) try { return parse(cached.second).also { savedAt = cached.first } } catch (_: Throwable) {}; throw e }
    }
    fun content(app: NojumApp, page: FPage): List<Node> {
        val out = ArrayList<Node>()
        // review 3-M6: shared client (proxy, retries, connection closed), file cache for offline use, and a retry on the error card
        rates.load("usd", root = { page.root }) { fetch(false) }
        fun nm(code: String) = list.firstOrNull { it.code == code }?.curFa ?: code
        out += numField(app, "مقدار", amount) { amount = it; page.refresh() }
        out += FW.field("از", "${nm(from)} ($from)", "convert") { pickFor = 0; q = ""; page.refresh() }
        out += FW.field("به", "${nm(to)} ($to)", "convert", Theme.accent2) { pickFor = 1; q = ""; page.refresh() }
        val r = rates.data
        if (r == null) out += if (rates.error != null) FW.errorCard("نرخ‌ها دریافت نشد", shortErr(rates.error).ifEmpty { "اتصال برقرار نشد؛ دوباره تلاش کنید." }) { rates.load("usd", true, { page.root }) { fetch(true) }; page.refresh() } else FW.loading("دریافت نرخ ۱۶۰ ارز…", 60f)
        else { val a = FInput.parse(amount) ?: 0.0; val f = r[from]; val t = r[to]
            val age = if (savedAt > 0 && System.currentTimeMillis() - savedAt > 3 * 3600_000L) " · داده‌ی ذخیره‌شده ${FNet.ago(savedAt)}" else ""
            if (f != null && t != null && f > 0) out += FW.hero("${FT.num(a / f * t, if (a / f * t < 10) 4 else 2)} ${nm(to)}", "${amount} ${nm(from)} · نرخ مرجع جهانی$age", "convert", Theme.accent)
            if (from == "IRR" || to == "IRR") out += FW.note("نرخ ریال در این منبع نرخ رسمی است؛ برای بازار آزاد از زبانه‌ی «مبدل ارز بازار» استفاده کنید.") }
        out += FField("جست‌وجوی کشور یا ارز (برای «" + (if (pickFor == 0) "از" else "به") + "»)", q, FInput.FA, "globe", app) { q = it; page.refresh() }
        val shown = list.filter { q.isBlank() || it.fa.contains(q) || it.en.contains(q, true) || it.curFa.contains(q) || it.code.contains(q, true) }.take(if (q.isBlank()) 40 else 80)
        out += FW.card(RowList(shown.map { RowList.Row4("${it.fa} · ${it.curFa}", "${it.en} · ${it.curEn} · ${CAL[it.cc] ?: "تقویم: میلادی"}", "${it.code} ${it.sym}", Theme.accent, Theme.TEXT2) }, 62f) { i ->
            val c = shown[i]; if (pickFor == 0) from = c.code else to = c.code; page.refresh() })
        out += FW.attribution("نام کشورها و ارزها: CLDR یونیکد. نرخ‌ها: open.er-api.com (روزانه).")
        return out
    }
}

/** v10: RSS teaser without «…»: whole sentences up to ~240 characters (the full article opens in-app). */
fun teaser(d: String): String {
    if (d.length <= 240) return d
    val cut = d.take(240); val end = maxOf(cut.lastIndexOf('.'), cut.lastIndexOf('؟'), cut.lastIndexOf('!'), cut.lastIndexOf('؛'))
    return if (end > 80) cut.substring(0, end + 1) else cut.substring(0, cut.lastIndexOf(' ').coerceAtLeast(80))
}
