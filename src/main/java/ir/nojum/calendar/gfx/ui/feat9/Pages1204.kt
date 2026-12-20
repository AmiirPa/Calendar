package ir.nojum.calendar.gfx.ui.feat9

import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.feat.*
import ir.nojum.calendar.places.Sql12
import ir.nojum.calendar.places.Places12

/**
 * v12.0.4 «کشورها: پرچم و اطلاعات» (NEXT_BATCH item 4).
 * Flags: flag-icons 7.2.3 (MIT, © Panayiotis Lipiridis) — the 4×3 SVGs are kept in assets_v12/flags_svg and rasterised at build
 * time to assets/flags/<cc>.webp (128×96; WebP since v12.4), because the app's canvas has no SVG parser.
 * Facts: GeoNames countryInfo (CC BY 4.0) from places_lite.sqlite `country`; capital's Persian name and time zone from the
 * capital's own place row (fcode PPLC). Currency and language names in Persian come from the device's CLDR data (java.util.Currency /
 * Locale display names); when the device has none, the ISO code is shown. Nothing is typed in by hand.
 */
object Pages1204 {
    fun install() { Index9.reg(Index9.F("countries", "کشورها: پرچم و اطلاعات", "پایتخت، جمعیت، مساحت، ارز، زبان، پیش‌شماره و منطقه‌ی زمانی", "globe") { CountriesPage.page(it) }) }
}

object CountriesPage : FPage() {
    class Cn(val cc: String, val iso3: String, val nameEn: String, val nameFa: String, val capital: String, val area: Double, val pop: Long, val cont: String,
             val tld: String, val cur: String, val curName: String, val phone: String, val langs: String, val neigh: String)
    private var all: List<Cn>? = null
    private var q = ""; private var sel: String? = null; private var more = 1
    private val res = Async<List<Cn>>()
    private val CONT = mapOf("AS" to "آسیا", "EU" to "اروپا", "AF" to "آفریقا", "NA" to "آمریکای شمالی", "SA" to "آمریکای جنوبی", "OC" to "اقیانوسیه", "AN" to "جنوبگان")
    private val FA = java.util.Locale("fa")
    private fun load(): List<Cn> = all ?: Sql12.q(Places12.LITE, "SELECT cc,iso3,name_en,name_fa,capital,area_km2,population,continent,tld,currency,currency_name,phone,languages,neighbours FROM country ORDER BY name_fa").map { r ->
        fun s(i: Int) = (r[i] as String?) ?: ""
        Cn(s(0), s(1), s(2), s(3).ifEmpty { s(2) }, s(4), (r[5] as Number?)?.toDouble() ?: 0.0, (r[6] as Number?)?.toLong() ?: 0L, s(7), s(8), s(9), s(10), s(11), s(12), s(13)) }.also { all = it }
    fun flag(cc: String) = "flags/${cc.lowercase()}.webp"
    private val flagMemo = java.util.concurrent.ConcurrentHashMap<String, Boolean>()
    /** v12.4 (review N-M8): memoised — was an asset open inside the draw lambda on every frame. */
    private fun hasFlag(cc: String) = flagMemo.getOrPut(cc) { try { ir.nojum.calendar.core.Res.open(flag(cc)).close(); true } catch (_: Throwable) { false } }
    private val capital = Async<Array<Any?>>()
    private fun curFa(code: String): String = try { val n = java.util.Currency.getInstance(code).getDisplayName(FA); if (n.isBlank() || n == code) code else "$n ($code)" } catch (_: Throwable) { code }
    private fun langFa(tag: String): String = try { val l = java.util.Locale.forLanguageTag(tag.substringBefore('-')); val n = l.getDisplayLanguage(FA); if (n.isBlank() || n == tag) tag else n } catch (_: Throwable) { tag }
    private fun capitalRow(cc: String): Array<Any?>? = Sql12.q(Places12.LITE, "SELECT p.name_fa,p.name,t.name FROM place p LEFT JOIN tz t ON t.id=p.tz WHERE p.cc=? AND p.fcode='PPLC' ORDER BY p.pop DESC LIMIT 1", cc).firstOrNull()

    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        // #100: the country table is read on a worker (was an SQL query on the UI thread on open); skeleton until it arrives
        if (all == null) { res.load("c", root = { root }) { load() }
            if (res.error != null) { out += FW.note("پایگاه داده‌ی کشورها در دسترس نیست.", 1); return out }
            out += FW.loading("خواندن فهرست کشورها…", 60f); return out }
        val list = all ?: emptyList()
        if (list.isEmpty()) { out += FW.note("پایگاه داده‌ی کشورها در دسترس نیست.", 1); return out }
        val c = sel?.let { s -> list.firstOrNull { it.cc == s } }
        if (c != null) {
            capital.load(c.cc, root = { root }) { hasFlag(c.cc); capitalRow(c.cc) ?: arrayOf<Any?>(null, null, null) }   // review N-M8: SQL off the UI thread
            val cap = capital.data.takeIf { capital.key == c.cc }; val capName = (cap?.get(0) as String?)?.takeIf { it.isNotBlank() } ?: c.capital; val tz = cap?.get(2) as String?
            out += GlassCard(Custom(150f) { g, w, _ -> if (hasFlag(c.cc)) { g.rrect(w / 2 - 82f, 2f, 164f, 123f, 10f, 0x22000000); g.image(flag(c.cc), w / 2 - 80f, 4f, 160f, 120f) }
                g.text(c.nameFa, w / 2, 140f, 17f, Theme.TEXT, 0, 2) }, pad = 12f)
            val rows = arrayListOf("نام انگلیسی" to c.nameEn, "پایتخت" to capName, "قاره" to (CONT[c.cont] ?: c.cont))
            if (c.pop > 0) rows += "جمعیت" to FT.group(c.pop)
            if (c.area > 0) rows += "مساحت" to "${FT.group(Math.round(c.area))} کیلومتر مربع"
            if (c.cur.isNotEmpty()) rows += "ارز" to curFa(c.cur)
            if (c.langs.isNotEmpty()) rows += "زبان‌ها" to c.langs.split(',').map { langFa(it.trim()) }.distinct().take(5).joinToString("، ")
            if (c.phone.isNotEmpty()) rows += "پیش‌شماره‌ی تلفن" to "+" + c.phone.removePrefix("+")
            if (c.tld.isNotEmpty()) rows += "دامنه‌ی اینترنتی" to c.tld
            if (tz != null) rows += "منطقه‌ی زمانی پایتخت" to tz
            rows += "کد ISO" to "${c.cc} · ${c.iso3}"
            out += FW.card(FW.kv(rows.map { it.first to DateFmt.digits(Fa.norm(it.second)) }))
            val nb = c.neigh.split(',').filter { it.isNotBlank() }.mapNotNull { n -> list.firstOrNull { it.cc == n } }
            if (nb.isNotEmpty()) out += FW.card(listOf<Node>(FW.title("همسایه‌ها")) + nb.map { n -> ListItem(n.nameFa, n.nameEn, null, trailing = FlagNode(n.cc), chevron = true) { sel = n.cc; refresh() } as Node })
            out += Button("همه‌ی کشورها", "chevron", filled = false) { sel = null; refresh() }
        } else {
            out += FField("جست‌وجوی کشور", q, FInput.FA, "globe", app) { q = it; refresh() }
            val f = q.trim(); val shown = list.filter { f.isEmpty() || it.nameFa.contains(f) || it.nameEn.contains(f, true) || it.cc.equals(f, true) }
            out += FW.note("${Fa.d(shown.size)} کشور و سرزمین", 1)
            // #100: 40 rows per step instead of 260 flags decoded on the first frame
            out += FW.card(shown.take(40 * more).map { n -> ListItem(n.nameFa, "${n.nameEn} · پایتخت: ${n.capital}", null, trailing = FlagNode(n.cc), chevron = true) { sel = n.cc; refresh() } as Node }, gap = 2f)
            if (shown.size > 40 * more) out += Button("نمایش ${Fa.d(minOf(40, shown.size - 40 * more))} کشور دیگر", "chevron", filled = false) { more++; refresh() }
        }
        out += FW.attribution("پرچم‌ها: flag-icons ۷٫۲٫۳ (مجوز MIT، Panayiotis Lipiridis). اطلاعات کشورها: GeoNames countryInfo (CC BY 4.0). نام فارسی ارز و زبان: داده‌ی CLDR خود گوشی.")
        return out
    }
}

/** Small flag thumbnail (4:3) used as a list trailing item. */
class FlagNode(val cc: String) : Node() {
    override fun measure(width: Float): Float { w = 40f; h = 30f; return h }
    override fun draw(g: G2) { try { g.rrect(-1f, -1f, 42f, 32f, 5f, 0x33000000); g.image(CountriesPage.flag(cc), 0f, 0f, 40f, 30f) } catch (_: Throwable) {} }
}
