package ir.nojum.calendar.gfx.ui.feat9

import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.feat.*
import ir.nojum.calendar.places.Data12
import ir.nojum.calendar.places.GeoFeature
import ir.nojum.calendar.places.GeoPart
import ir.nojum.calendar.places.Places12
import ir.nojum.calendar.places.Shrine
import ir.nojum.calendar.places.Sql12
import ir.nojum.calendar.places.search
import kotlin.math.*

/**
 * v12 pages built on the bundled offline datasets (assets_v12/MANIFEST.md): shrine compass (Wikidata/OSM + WMM2025 declination),
 * distances to seas / lakes / rivers / borders (Natural Earth 10m), historical borders with a year slider (Seshat Cliopatria),
 * Mafatih al-Jinan (Wikisource), occasion encyclopedia (Persian Wikipedia) and the data credits page.
 * Every value comes from a dataset; every page names its source and licence.
 */
object Pages12b {
    fun install() {
        Index9.reg(Index9.F("shrines", "حرم‌ها و زیارتگاه‌ها", "جهت و فاصله‌ی حرم‌ها و امامزاده‌ها (بیش از ۲ هزار)، با انحراف مغناطیسی", "compass") { ShrinePage.page(it) })
        // merges the v3 «فاصله تا دریا» page (same id) with the Natural Earth layers: coast, 8 seas, lakes, rivers, land borders
        Index9.reg(Index9.F("sea", "فاصله تا دریا، رود و مرز", "نزدیک‌ترین ساحل، دریا، دریاچه، رود و مرز", "globe") { GeoNearPage.page(it) })
        // H2: v12/cliopatria.njhm is not shipped (never committed, no generator) → no «نقشه‌ی تاریخی» entry at all (Merged/menus skip
        // unregistered ids); if the file is added back, the page registers again
        if (Data12.histShipped) Index9.reg(Index9.F("histmap", "نقشه‌ی تاریخی", "مرز حکومت‌ها از ۳۴۰۰ پ.م تا ۲۰۲۴ م", "globe") { HistMapPage.page(it) })
        Index9.reg(Index9.F("mafatih", "مفاتیح الجنان", "باب اول: تعقیبات، ادعیه‌ی ایام هفته و دعاهای مشهور", "book") { MafatihPage.page(it) })
        Index9.reg(Index9.F("occwiki", "دانشنامه‌ی مناسبت‌ها", "خلاصه‌ی ویکی‌پدیای فارسی برای ۲۰۵ مناسبت و شخصیت", "book") { OccWikiPage.page(it) })
        Index9.reg(Index9.F("occdesc", "توضیحات مناسبت", "متن ویکی‌پدیا / ویکی‌شیعه با ذکر منبع", "book") { OccDescPage.page(it) })
        Index9.reg(Index9.F("credits", "منابع داده و مجوزها", "از کجا آمده‌اند و با چه مجوزی", "book") { CreditsPage.page(it) })
    }

    /** «شمال‌شرق» etc. for a bearing in degrees. */
    fun cardinal(deg: Double): String = listOf("شمال", "شمال‌شرق", "شرق", "جنوب‌شرق", "جنوب", "جنوب‌غرب", "غرب", "شمال‌غرب")[(((deg % 360 + 360) % 360 + 22.5) / 45).toInt() % 8]
    fun km(d: Double): String = if (d < 1) "${Fa.d((d * 1000).roundToInt())} متر" else if (d < 20) "${FT.num(d, 1)} کیلومتر" else "${FT.group(d.roundToLong())} کیلومتر"
    fun deg(d: Double): String = "${Fa.d(d.roundToInt())}°"
    fun decimalYear(ms: Long = Feat.now): Double { val z = java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneOffset.UTC); return z.year + (z.dayOfYear - 1) / 365.25 }
}

// ------------------------------------------------------------------------------------------------ shrines
object ShrinePage : FPage() {
    private var filter = 0; private var sel = 0; private var query = ""
    class Hit(val x: ir.nojum.calendar.places.ShrineX, val km: Double, val brg: Double) { val s get() = x.s }
    private val res = Async<List<Hit>>()
    /** Display label → exact names in the bundled shrine dataset (assets/v12/shrines.bin). */
    val FAMOUS = listOf("کعبه (مسجدالحرام)" to listOf("کعبه", "مسجد الحرام"), "مسجدالنبی (مدینه)" to listOf("مسجدالنبی"),
        "حرم امام رضا (ع)، مشهد" to listOf("حرم امام رضا"), "حرم امام حسین (ع)، کربلا" to listOf("حرم حسین بن علی"),
        "حرم حضرت عباس (ع)، کربلا" to listOf("حرم عباس بن علی"), "حرم امام علی (ع)، نجف" to listOf("حرم علی بن ابی طالب"),
        "حرم کاظمین (ع)، بغداد" to listOf("حرم کاظمین"), "حرم عسکریین (ع)، سامرا" to listOf("حرم عسکریین"),
        "حرم حضرت معصومه (س)، قم" to listOf("حرم فاطمه معصومه"), "حرم شاهچراغ (ع)، شیراز" to listOf("حرم شاهچراغ"),
        "حرم شاه عبدالعظیم حسنی (ع)، ری" to listOf("حرم شاه عبدالعظیم حسنی"), "مسجدالاقصی، قدس" to listOf("مسجد الاقصی", "مسجدالاقصی", "المسجد الأقصى"),
        "حرم حضرت زینب (س)، دمشق" to listOf("حرم زینب کبری"), "مسجد جمکران، قم" to listOf("مسجد جمکران"), "قبرستان بقیع، مدینه" to listOf("بقیع"))
    fun nameOf(s: Shrine) = s.nameFa.ifBlank { s.nameEn.ifBlank { s.nameAr } }
    private fun sub(x: ir.nojum.calendar.places.ShrineX) = listOf(x.near, x.county.takeIf { it.isNotBlank() }?.let { "شهرستان $it" }, x.province.takeIf { it.isNotBlank() }?.let { "استان $it" })
        .filter { !it.isNullOrBlank() }.joinToString("، ").ifBlank { x.s.cc }
    override fun onOpen(app: NojumApp) { PlaceStore.init(app.s) }
    override fun content(app: NojumApp): List<Node> {
        val c = PlaceStore.current; val out = ArrayList<Node>()
        val all = Data12.shrinesX
        out += FW.hero("حرم‌ها و زیارتگاه‌ها", "فاصله و جهت از ${c.name} · ${Fa.d(all.size)} زیارتگاه", "compass", 0xFF5CF29A.toInt())
        // v13.1.2: the famous shrines first, with the coordinates of the bundled dataset (OSM/Wikidata); one not in the data is flagged,
        // never given made-up coordinates
        if (query.isBlank()) {
            val fam = FAMOUS.map { (label, names) -> label to all.firstOrNull { x -> names.any { n -> x.s.nameFa == n } } }
            val found = fam.filter { it.second != null }; val missing = fam.filter { it.second == null }.map { it.first }
            out += FW.card(FW.title("زیارتگاه‌های مشهور", "جهت و فاصله از ${c.name} · برای دیدن روی قطب‌نما بزنید"),
                RowList(found.map { (label, x) -> val inv = ir.nojum.calendar.places.ShrineGeo.inverse(c.lat, c.lon, x!!.s.lat, x.s.lon); val brg = (inv.azi1 % 360 + 360) % 360
                    RowList.Row4(label, sub(x), "${Pages12b.km(inv.meters / 1000.0)} · ${Pages12b.deg(brg)}", Theme.accent) }, oneLine = false) { i ->
                    val nm = found[i].second!!.s.nameFa; query = nm; sel = 0; refresh() },
                *(if (missing.isEmpty()) emptyArray() else arrayOf<Node>(FW.note("در داده‌ی همراه برنامه نیست (مختصات ساختگی نمی‌گذاریم): " + missing.joinToString("، "), 0))), gap = 6f)
        }
        out += Seg(listOf("همه", "حرم‌های بزرگ", "امامزاده‌ها"), filter) { filter = it; sel = 0; refresh() }
        out += FField("جست‌وجو: نام، شهر، شهرستان یا استان", query, FInput.FA, "search", app) { query = it; sel = 0; refresh() }
        res.load("${c.lat},${c.lon},$filter,$query", root = { root }) {
            (if (query.isBlank()) all else all.search(query)).filter { when (filter) { 1 -> it.s.tier <= 2; 2 -> it.s.tier >= 3; else -> true } }
                .map { val inv = ir.nojum.calendar.places.ShrineGeo.inverse(c.lat, c.lon, it.s.lat, it.s.lon); Hit(it, inv.meters / 1000.0, (inv.azi1 % 360 + 360) % 360) }.sortedBy { it.km }.take(60)
        }
        val l = res.data
        if (l == null) { out += FW.loading("مرتب‌سازی بر اساس فاصله…", 60f); return out }
        if (l.isEmpty()) { out += FW.card(FW.note(if (all.isEmpty()) "داده‌ی زیارتگاه‌ها خوانده نشد." else "موردی پیدا نشد.", 0)); return out }
        val h = l[sel.coerceIn(0, l.lastIndex)]
        val decl = Data12.declination(c.lat, c.lon, Pages12b.decimalYear())
        val mag = decl?.let { ((h.brg - it) % 360 + 360) % 360 }
        out += GlassCard(Column(mutableListOf(
            Label(nameOf(h.s), 17f, Theme.TEXT, 2, 1, 1.5f),
            Label(sub(h.x), 12f, Theme.TEXT2, 0, 1, 1.5f),
            Custom(240f) { g, w, hh -> dial(g, w, hh, h.brg, decl) },
            FW.kv(listOfNotNull(
                "فاصله‌ی مستقیم (ژئودزیک WGS-84)" to Pages12b.km(h.km),
                "جهت نسبت به شمال جغرافیایی" to "${Pages12b.deg(h.brg)} · ${Pages12b.cardinal(h.brg)}",
                mag?.let { "جهت روی قطب‌نمای مغناطیسی" to Pages12b.deg(it) },
                "انحراف مغناطیسی ${c.name}" to (decl?.let { "${FT.num(abs(it), 1)}° ${if (it >= 0) "شرقی" else "غربی"}" } ?: "خارج از بازه‌ی مدل"),
                "مختصات" to "${FT.num(h.s.lat, 5)}، ${FT.num(h.s.lon, 5)}" + if (h.x.approximate) " · مختصات تقریبی" else "",
                "منبع مختصات" to (if (h.x.approximate) "ویکی‌داده (مختصات تقریبی، تأییدنشده)" else if (h.s.coordFromOsm || h.x.coordQ <= 2) "OpenStreetMap" else "ویکی‌داده"))),
            if (h.x.note.isNotBlank()) FW.note(h.x.note, 1) else Spacer(0f),
            FW.note("عقربه‌ی سبز جهت جغرافیایی است. اگر با قطب‌نمای مغناطیسی کار می‌کنید، عدد «قطب‌نمای مغناطیسی» را بخوانید. انحراف از مدل WMM2025 (معتبر ۲۰۲۵ تا ۲۰۳۰) است.", 1)), gap = 8f), pad = 14f, glow = 0xFF5CF29A.toInt())
        out += FW.card(FW.title("نزدیک‌ترین‌ها", "برای دیدن جهت هر کدام بزنید"),
            RowList(l.map { RowList.Row4(nameOf(it.s) + if (it.x.approximate) " (مختصات تقریبی)" else "", sub(it.x),
                "${Pages12b.km(it.km)} · ${Pages12b.cardinal(it.brg)}", if (it.s.tier <= 2) Theme.accent else Theme.accent2) }, oneLine = false) { i -> sel = i; refresh() }, gap = 6f)
        out += FW.attribution("زیارتگاه‌ها: © OpenStreetMap contributors (ODbL)، ویکی‌داده (CC0) و عنوان مقاله‌های ویکی‌پدیای فارسی (CC BY-SA 4.0). انحراف مغناطیسی: World Magnetic Model 2025، NOAA NCEI و BGS (مالکیت عمومی). داده‌ی باز همه‌ی بقاع ایران را ندارد.")
        return out
    }
    private fun dial(g: G2, w: Float, h: Float, brg: Double, decl: Double?) {
        val cx = w / 2; val cy = h / 2; val r = min(w, h) / 2 - 34f
        g.circle(cx, cy, r, C.a(Theme.TEXT, .05f)); g.strokeCircle(cx, cy, r, 2f, C.a(Theme.TEXT, .25f))
        for (k in 0 until 72) { val a = Math.toRadians(k * 5.0 - 90); val l = if (k % 18 == 0) 14f else if (k % 2 == 0) 8f else 4f
            g.line(cx + ((r - l) * cos(a)).toFloat(), cy + ((r - l) * sin(a)).toFloat(), cx + (r * cos(a)).toFloat(), cy + (r * sin(a)).toFloat(), if (k % 18 == 0) 2f else 1f, C.a(Theme.TEXT, .45f)) }
        for ((i, t) in listOf("شمال", "شرق", "جنوب", "غرب").withIndex()) { val a = Math.toRadians(i * 90.0 - 90); val lx = cx + ((r + 18f) * cos(a)).toFloat(); val ly = cy + ((r + 18f) * sin(a)).toFloat()
            val tx = when (i) { 1 -> cx + r + 8f; 3 -> cx - r - 8f; else -> lx }; g.text(t, tx, ly + 5f, 12f, if (i == 0) Theme.RED else Theme.TEXT2, when (i) { 1 -> -1; 3 -> 1; else -> 0 }, 2) }
        if (decl != null) { val a = Math.toRadians(decl - 90); g.line(cx, cy, cx + ((r - 6f) * cos(a)).toFloat(), cy + ((r - 6f) * sin(a)).toFloat(), 1.5f, C.a(0xFF4FA8FF.toInt(), .8f)) }
        val a = Math.toRadians(brg - 90); val ex = cx + ((r - 10f) * cos(a)).toFloat(); val ey = cy + ((r - 10f) * sin(a)).toFloat()
        g.line(cx, cy, ex, ey, 5f, 0xFF5CF29A.toInt()); g.circle(ex, ey, 7f, 0xFF5CF29A.toInt()); g.circle(cx, cy, 6f, Theme.TEXT)
    }
}

// ------------------------------------------------------------------------------------------------ distances (Natural Earth)
object GeoNearPage : FPage() {
    class Near(val layer: String, val title: String, val name: String, val km: Double, val brg: Double, val inside: Boolean)
    private val res = Async<List<Near>>()
    private val LAYERS = listOf("coast" to "نزدیک‌ترین ساحل", "sea" to "دریا", "lake" to "دریاچه", "river" to "رود", "border" to "مرز خشکی")
    private fun nm(f: GeoFeature) = f.nameFa.ifBlank { f.nameEn.ifBlank { "بی‌نام" } }
    /** lower bound (km) from the point to a feature's bounding box, to skip far features cheaply. */
    private fun boxKm(lat: Double, lon: Double, f: GeoFeature): Double {
        val la = lat.coerceIn(f.minLat.toDouble(), f.maxLat.toDouble()); val lo = lon.coerceIn(f.minLon.toDouble(), f.maxLon.toDouble())
        return Data12.haversine(lat, lon, la, lo) * 0.995
    }
    fun nearestIn(layer: String, lat: Double, lon: Double, n: Int): List<Pair<GeoFeature, Data12.Nearest>> {
        val fs = Data12.geo[layer] ?: return emptyList()
        val best = ArrayList<Pair<GeoFeature, Data12.Nearest>>()
        for (f in fs.sortedBy { boxKm(lat, lon, it) }) {
            if (best.size >= n && boxKm(lat, lon, f) > best.maxOf { it.second.km }) break
            val r = Data12.nearest(lat, lon, f)
            if (layer == "river" || layer == "lake" || layer == "sea") { val k = nm(f); val ex = best.indexOfFirst { nm(it.first) == k }
                if (ex >= 0) { if (r.km < best[ex].second.km) best[ex] = f to r; continue } }
            best += f to r; best.sortBy { it.second.km }; if (best.size > n) best.removeAt(best.lastIndex)
        }
        return best
    }
    override fun onOpen(app: NojumApp) { PlaceStore.init(app.s) }
    override fun content(app: NojumApp): List<Node> {
        val c = PlaceStore.current; val out = ArrayList<Node>()
        out += FW.hero("فاصله تا دریا، رود و مرز", "از ${c.name} · خط مستقیم روی کره‌ی زمین", "globe", 0xFF4FC3F7.toInt())
        res.load("${c.lat},${c.lon}", root = { root }) {
            val l = ArrayList<Near>()
            for ((layer, title) in LAYERS) for ((f, r) in nearestIn(layer, c.lat, c.lon, if (layer == "coast") 1 else 3))
                l += Near(layer, title, if (layer == "coast") "${FT.num(r.lat, 2)}، ${FT.num(r.lon, 2)}" else nm(f), r.km, Data12.bearing(c.lat, c.lon, r.lat, r.lon), r.inside)
            l
        }
        val l = res.data
        if (l == null) { out += FW.loading("محاسبه روی لایه‌های Natural Earth…", 60f); return out }
        l.firstOrNull { it.layer == "coast" }?.let { co ->
            out += GlassCard(Custom(110f) { g, w, _ -> g.glowText(Pages12b.km(co.km), w / 2, 42f, 32f, 0xFF4FC3F7.toInt(), 0x884FC3F7.toInt(), 14f, 0, 2)
                g.text("تا نزدیک‌ترین ساحل · جهت ${Pages12b.cardinal(co.brg)}", w / 2, 88f, 12.5f, Theme.TEXT2, 0, 0) }, pad = 12f, glow = 0xFF4FC3F7.toInt()) }
        Data12.countryAt(c.lat, c.lon)?.let { out += FW.card(FW.kv(listOf("کشورِ این نقطه (Natural Earth)" to (it.nameFa.ifBlank { it.nameEn })))) }
        for ((layer, title) in LAYERS.drop(1)) {
            val rows = l.filter { it.layer == layer }; if (rows.isEmpty()) continue
            out += FW.card(FW.title(when (layer) { "sea" -> "دریاها"; "lake" -> "دریاچه‌ها"; "river" -> "رودها"; else -> "مرزهای خشکی" }),
                RowList(rows.map { RowList.Row4(it.name, if (it.inside) "داخل محدوده" else "جهت ${Pages12b.cardinal(it.brg)} (${Pages12b.deg(it.brg)})", Pages12b.km(it.km), 0xFF4FC3F7.toInt()) }, oneLine = false), gap = 6f)
        }
        out += FW.note("فاصله‌ها تا نزدیک‌ترین نقطه‌ی خط ساحل، رود یا مرز در داده‌های Natural Earth مقیاس ۱:۱۰ میلیون (ساده‌شده تا حدود ۰٫۰۱ درجه) است؛ خطا معمولاً زیر یک تا دو کیلومتر است. رودهای کوچک در این مقیاس نیستند.", 1)
        out += FW.attribution("Natural Earth 10m (مالکیت عمومی). نام فارسی رودها از ویکی‌داده (CC0)؛ نام «دریای عرب» اصلاح شده است. تنگه‌ی هرمز: ویکی‌داده Q79883.")
        return out
    }
}

// ------------------------------------------------------------------------------------------------ historical map
object HistMapPage : FPage() {
    private const val LON0 = 20.0; private const val LON1 = 80.0; private const val LAT0 = 5.0; private const val LAT1 = 50.0
    private val K = cos(Math.toRadians(30.0)); private val UW = 1000f
    private val UH = (UW * (LAT1 - LAT0) / ((LON1 - LON0) * K)).toFloat()
    @Volatile var year = 1500
    class View(val year: Int, val polys: List<Triple<String, Path2, Int>>, val names: List<Pair<String, String>>, val here: List<String>)
    private val res = Async<View>()
    private fun px(lon: Double) = ((lon - LON0) * K / ((LON1 - LON0) * K) * UW).toFloat()
    private fun py(lat: Double) = ((LAT1 - lat) / (LAT1 - LAT0) * UH).toFloat()
    // #100: the coastline used to be a lazy val first touched in map() on the UI thread → the whole 5 MB ne_geo.bin was parsed during the
    // first frame (the freeze on open). It is now built on the worker inside load() and decimated; map() only reads the finished paths.
    @Volatile private var coast: Path2? = null
    private fun buildCoast(): Path2 { coast?.let { return it }; val p = Path2()
        for (f in Data12.geo["coast"].orEmpty()) { if (f.maxLon < LON0 || f.minLon > LON1 || f.maxLat < LAT0 || f.minLat > LAT1) continue
            for (part in f.parts) addDecimated(p, part.lonLatE5, false) }
        coast = p; return p }
    /** Adds a ring/line in map units, skipping vertices closer than ~0.9 unit (≈ 0.3 dp on a phone) to the last kept one. */
    private fun addDecimated(p: Path2, a: IntArray, close: Boolean) {
        val n = a.size / 2; if (n == 0) return; var lx = 0f; var ly = 0f; var k = 0
        for (i in 0 until n) { val x = px(a[2 * i] / 1e5); val y = py(a[2 * i + 1] / 1e5)
            if (i == 0) { p.moveTo(x, y); lx = x; ly = y; k++ } else if (i == n - 1 || abs(x - lx) + abs(y - ly) > 0.9f) { p.lineTo(x, y); lx = x; ly = y; k++ } }
        if (close) p.close() }
    /** Parsed views per (year, place), so moving the slider back and forth never re-parses. */
    private val viewCache = object : LinkedHashMap<String, View>(16, .75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<String, View>?) = size > 12 }
    fun yearText(y: Int) = if (y < 0) "${Fa.d(-y)} پیش از میلاد" else "سال ${Fa.d(y)} میلادی" + if (y >= 622) " (≈ ${Fa.d(y - 621)} خورشیدی)" else ""
    private fun pip(parts: List<GeoPart>, lat: Double, lon: Double): Boolean {
        var inside = false
        for (p in parts) { if (p.role != 1 && p.role != 2) continue; val a = p.lonLatE5; val n = a.size / 2; var j = n - 1
            for (i in 0 until n) { val yi = a[2 * i + 1] / 1e5; val yj = a[2 * j + 1] / 1e5; val xi = a[2 * i] / 1e5; val xj = a[2 * j] / 1e5
                if ((yi > lat) != (yj > lat) && lon < (xj - xi) * (lat - yi) / (yj - yi) + xi) inside = !inside; j = i } }
        return inside
    }
    private fun colorOf(i: Int): Int = C.hsv(((i * 137.508) % 360).toFloat(), .55f, .9f)
    private fun load(y: Int, lat: Double, lon: Double) {
        val key = "$y,$lat,$lon"
        synchronized(viewCache) { viewCache[key] }?.let { v -> if (res.key != key) { res.key = key; res.data = v; res.error = null; res.loading = false }; return }
        res.load(key, root = { root }) {
            if (year != y) throw IllegalStateException("")   // a newer year was requested while this one waited
            buildCoast()
            val m = Data12.hist ?: throw IllegalStateException("داده‌ی نقشه‌ی تاریخی خوانده نشد")
            val recs = m.recordsAt(y).filter { !(it.maxLon < LON0 || it.minLon > LON1 || it.maxLat < LAT0 || it.minLat > LAT1) }
            val polys = ArrayList<Triple<String, Path2, Int>>(); val sized = ArrayList<Pair<Double, Pair<String, String>>>(); val here = ArrayList<String>()
            for (r in recs) { val geo = m.geometry(r); val name = Data12.histNameFa(m.names[r.nameIdx]); val p = Path2()
                for (part in geo) { if (part.role != 1 && part.role != 2) continue; addDecimated(p, part.lonLatE5, true) }
                polys += Triple(name, p, colorOf(r.nameIdx))
                val area = (min(r.maxLon.toDouble(), LON1) - max(r.minLon.toDouble(), LON0)) * (min(r.maxLat.toDouble(), LAT1) - max(r.minLat.toDouble(), LAT0))
                sized += area to (name to "${if (r.fromYear < 0) "${Fa.d(-r.fromYear)} پ.م" else Fa.d(r.fromYear)} تا ${if (r.toYear < 0) "${Fa.d(-r.toYear)} پ.م" else Fa.d(r.toYear)}")
                if (lat in r.minLat..r.maxLat && lon in r.minLon..r.maxLon && pip(geo, lat, lon)) here += name }
            View(y, polys, sized.sortedByDescending { it.first }.map { it.second }.distinctBy { it.first }.take(14), here.distinct()).also { synchronized(viewCache) { viewCache[key] = it } }
        }
    }
    override fun onOpen(app: NojumApp) { PlaceStore.init(app.s); year = app.s.kv.int("hist.year", 1500) }
    override fun content(app: NojumApp): List<Node> {
        val c = PlaceStore.current; val out = ArrayList<Node>()
        fun setYear(y: Int) { year = y.coerceIn(-3400, 2024); app.s.kv.put("hist.year", year); load(year, c.lat, c.lon); Ui.frame() }
        load(year, c.lat, c.lon)
        out += GlassCard(Column(mutableListOf(
            Custom(34f) { g, w, _ -> g.text(yearText(year), w - 4f, 24f, 16f, Theme.TEXT, 1, 2) },
            object : Custom(0f, null, { g, w, h -> map(g, w, h, c.lat, c.lon) }) { override fun measure(width: Float): Float { w = width; h = width * UH / UW; return h } },
            Slider(year.toFloat(), -3400f, 2024f, 1f, format = { v -> val y = v.roundToInt(); if (y < 0) "${Fa.d(-y)} پ.م" else Fa.d(y) }) { setYear(it.roundToInt()) },
            FW.pills(listOf("−۱۰۰" to { setYear(year - 100) }, "−۱۰" to { setYear(year - 10) }, "−۱" to { setYear(year - 1) }, "+۱" to { setYear(year + 1) }, "+۱۰" to { setYear(year + 10) }, "+۱۰۰" to { setYear(year + 100) })),
            FW.pills(listOf("هخامنشیان ۵۰۰ پ.م" to { setYear(-500) }, "ساسانیان ۵۰۰" to { setYear(500) }, "آل بویه ۱۰۰۰" to { setYear(1000) }, "صفویه ۱۶۰۰" to { setYear(1600) }, "قاجار ۱۸۵۰" to { setYear(1850) }, "امروز" to { setYear(2024) }))), gap = 8f), pad = 12f)
        val v = res.data
        when {
            res.error != null -> out += FW.card(FW.note(res.error ?: "", 0))
            v == null -> out += FW.loading("خواندن مرزهای سال…", 60f)
            else -> {
                out += FW.card(FW.title("در ${c.name}", yearText(v.year)), FW.note(if (v.here.isEmpty()) "در این داده برای این سال حکومتی روی این نقطه ثبت نشده است." else v.here.joinToString("، "), 1, Theme.TEXT, 14f))
                if (v.names.isNotEmpty()) out += FW.card(FW.title("حکومت‌های روی نقشه", "به ترتیب گستره در این قاب"), RowList(v.names.map { RowList.Row4(it.first, null, it.second) }, oneLine = true), gap = 6f)
            }
        }
        out += FW.note("مرزهای تاریخی تقریبی‌اند: Cliopatria برای هر حکومت بازه‌ی سال و مرز ساده‌شده ثبت کرده و دقت آن در دوره‌های کهن کمتر است. خط ساحل امروزی برای راهنمایی کشیده شده است.", 1)
        out += FW.attribution("مرزهای تاریخی: Seshat Global History Databank — Cliopatria (CC BY 4.0)، ساده‌شده. نام فارسی: ویکی‌داده (CC0)؛ نام «آل بویه» اصلاح شده است. خط ساحل: Natural Earth (مالکیت عمومی).")
        return out
    }
    private fun map(g: G2, w: Float, h: Float, lat: Double, lon: Double) {
        g.rrect(0f, 0f, w, h, 12f, C.a(0xFF4FA8FF.toInt(), .10f))
        val v = res.data; val s = w / UW
        if (v == null) { g.text("در حال خواندن نقشه…", w / 2, h / 2, 13f, Theme.TEXT2, 0, 1) }
        if (v != null) g.cached("hist|${v.year}|${w.roundToInt()}|${Theme.TEXT}", 0f, 0f, w, h) { lg ->
            lg.save(); lg.clipRect(0f, 0f, w, h); lg.scale(s, s)
            if (v != null) for ((_, p, col) in v.polys) { lg.fillPath(p, C.a(col, .42f)); lg.strokePath(p, 1.3f / s, C.a(col, .95f)) }
            coast?.let { lg.strokePath(it, 1f / s, C.a(Theme.TEXT, .45f)) }; lg.restore()
        }
        if (lon in LON0..LON1 && lat in LAT0..LAT1) { val x = px(lon) * s; val y = py(lat) * s; g.circle(x, y, 6f, Theme.RED); g.strokeCircle(x, y, 9f, 2f, -1) }
        g.strokeRRect(0f, 0f, w, h, 12f, 1f, C.a(Theme.TEXT, .2f))
    }
}

// ------------------------------------------------------------------------------------------------ Mafatih
object MafatihPage : FPage() {
    const val DB = "mafatih.sqlite"
    private var open = -1; private var query = ""
    class Sec(val id: Int, val level: Int, val title: String)
    // #100: the section list is read on a worker (was SQL on the UI thread on open)
    private val secsA = Async<List<Sec>>()
    private val blocksA = Async<List<Array<Any?>>>()   // v12.4 (review N-M8): section text read on a worker
    private val secs: List<Sec> get() = secsA.data ?: emptyList()
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        if (secsA.data == null && secsA.error == null) { secsA.load("s", root = { root }) { if (!Sql12.has(DB)) emptyList() else Sql12.q(DB, "SELECT id,level,title FROM section ORDER BY id").map { Sec((it[0] as Number).toInt(), (it[1] as Number).toInt(), (it[2] as String?) ?: "") } }
            out += FW.loading("خواندن مفاتیح…", 60f); return out }
        if (secs.isEmpty()) { out += FW.card(FW.note("متن مفاتیح در این نسخه پیدا نشد.", 0)); return out }
        if (open >= 0) {
            val s = secs.firstOrNull { it.id == open }
            out += FW.pills(listOf("بازگشت به فهرست" to { open = -1; refresh() }))
            out += FW.title(s?.title ?: "")
            val sec = open; blocksA.load(sec, root = { root }) { Sql12.q(DB, "SELECT lang,text FROM block WHERE section=? ORDER BY seq", sec) }
            val blocks = blocksA.data; if (blocks == null) { out += FW.loading("خواندن متن…", 60f); return out }
            for (b in blocks) {
                val t = (b[1] as String?)?.trim().orEmpty(); if (t.isEmpty()) continue
                out += if (b[0] == "ar") GlassCard(TashkeelLabel(t, 21f, Theme.TEXT, Theme.accent, 10), pad = 14f) else FW.note(t, 1, Theme.TEXT2, 13.5f)
            }
            out += FW.note("ترجمه‌ی فارسی میان‌سطری دعاها در این نسخه نیست: برای ترجمه‌های رایج (الهی قمشه‌ای، انصاریان) متن دیجیتالِ با مجوز انتشار پیدا نشد. متن‌های فارسی این صفحه عبارت‌های خود شیخ عباس قمی است.", 1)
            out += FW.attribution(Sql12.q(DB, "SELECT v FROM meta WHERE k='attribution'").firstOrNull()?.get(0) as String? ?: "")
            return out
        }
        out += FW.hero("مفاتیح الجنان", "شیخ عباس قمی · باب اول (${Fa.d(secs.size)} بخش)", "book", 0xFF5CF29A.toInt())
        out += FField("جست‌وجو در عنوان‌ها", query, FInput.FA, "book", app) { query = it; refresh() }
        val k = query.trim()
        val l = secs.filter { k.isEmpty() || it.title.contains(k) }
        out += FW.card(RowList(l.map { RowList.Row4(it.title, if (it.level >= 2) "دعا / عمل" else "فصل", null, if (it.level <= 1) Theme.accent else Theme.accent2, strong = it.level <= 1) }, oneLine = false) { i -> open = l[i].id; refresh() }, gap = 6f)
        out += FW.attribution("متن از ویکی‌نبشته‌ی فارسی (fa.wikisource.org)، مفاتیح الجنان، CC BY-SA 4.0. اصل اثر در مالکیت عمومی است.")
        return out
    }
}

// ------------------------------------------------------------------------------------------------ occasion encyclopedia
object OccWikiPage : FPage() {
    const val DB = "occasions_wiki.sqlite"
    private var open = -1; private var query = ""; private var grp = 0
    class Art(val id: Int, val grp: String, val title: String)
    private val artsA = Async<List<Art>>()
    private val artA = Async<List<Array<Any?>>>()   // v12.4 (review N-M8)
    private val arts: List<Art> get() = artsA.data ?: emptyList()
    private val groups: List<String> get() = listOf("همه") + arts.map { it.grp }.distinct()
    fun grpFa(g: String) = when (g.lowercase()) { "masum" -> "معصومان"; "figure" -> "شخصیت‌ها"; "occasion" -> "مناسبت‌ها"; "app_link" -> "رویدادهای تقویم"; else -> g }
    /** Article linked to a calendar event id (assets/cal/events.json), for the day dialog. */
    fun forEvent(eventId: Int): Int? = (Sql12.q(DB, "SELECT article FROM event_article WHERE event_id=? LIMIT 1", eventId).firstOrNull()?.get(0) as Number?)?.toInt()
    fun show(app: NojumApp, articleId: Int) { open = articleId; Feat.openFeature(app, "occwiki") }
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        if (artsA.data == null && artsA.error == null) { artsA.load("a", root = { root }) { if (!Sql12.has(DB)) emptyList() else Sql12.q(DB, "SELECT id,grp,title FROM article ORDER BY grp,title").map { Art((it[0] as Number).toInt(), (it[1] as String?) ?: "", (it[2] as String?) ?: "") } }
            out += FW.loading("خواندن دانشنامه…", 60f); return out }
        if (arts.isEmpty()) { out += FW.card(FW.note("دانشنامه در این نسخه پیدا نشد.", 0)); return out }
        if (open >= 0) {
            val id = open; artA.load(id, root = { root }) { Sql12.q(DB, "SELECT title,url,extract,history_url,retrieved FROM article WHERE id=?", id) }
            val rows = artA.data; if (rows == null) { out += FW.loading("خواندن مقاله…", 60f); return out }
            val r = rows.firstOrNull()
            out += FW.pills(listOf("بازگشت به فهرست" to { open = -1; refresh() }))
            if (r != null) {
                out += FW.card(FW.title(r[0] as String), Label(((r[2] as String?) ?: "").trim(), 14.5f, Theme.TEXT, 0, 1, 1.85f))
                out += FW.attribution("از ویکی‌پدیا، دانشنامهٔ آزاد — «${r[0]}» (${r[1]})، با مجوز CC BY-SA 4.0. فهرست نویسندگان: ${r[3]}. متن در ${r[4] ?: "۱۴۰۵"} برداشته شده و بدون تغییر است.")
            }
            return out
        }
        out += FW.hero("دانشنامه‌ی مناسبت‌ها", "${Fa.d(arts.size)} مقاله از ویکی‌پدیای فارسی · آفلاین", "book", Theme.accent)
        out += FField("جست‌وجو", query, FInput.FA, "book", app) { query = it; refresh() }
        out += SelChips(groups.map { grpFa(it) }, grp) { grp = it; refresh() }
        val k = query.trim(); val g0 = groups.getOrNull(grp) ?: "همه"
        val l = arts.filter { (grp == 0 || it.grp == g0) && (k.isEmpty() || it.title.contains(k)) }
        out += if (l.isEmpty()) FW.card(FW.note("موردی پیدا نشد.", 0))
        else FW.card(RowList(l.map { RowList.Row4(it.title, grpFa(it.grp), null) }, oneLine = false) { i -> open = l[i].id; refresh() }, gap = 6f)
        out += FW.attribution("خلاصه‌ی بخش آغازین مقاله‌های ویکی‌پدیای فارسی (CC BY-SA 4.0)؛ نشانی و فهرست نویسندگان هر مقاله در صفحه‌ی همان مقاله آمده است.")
        return out
    }
}

// ------------------------------------------------------------------------------------------------ credits
object CreditsPage : FPage() {
    val ROWS = listOf(
        "مکان‌ها (GeoNames)" to "Contains data from GeoNames (www.geonames.org), licensed under CC BY 4.0. Modified: filtered to feature class P, names normalized, re-encoded.",
        "مکان‌های ایران" to "OpenStreetMap contributors (ODbL 1.0)، ویکی‌داده (CC0)، مرکز آمار ایران (سرشماری ۱۳۹۵).",
        "زیارتگاه‌ها" to "ویکی‌داده (CC0) و © OpenStreetMap contributors (ODbL).",
        "اذان صبحدل" to "Adhan: Hossein Sobhdel, via Wikimedia Commons, CC BY-SA 4.0 (برش‌خورده از ۲٫۲ تا ۴۲۲ ثانیه).",
        "اذان ماهور" to "Adhan (Mahur): Saeed Hatamzadeh-Varmazyar, via Wikimedia Commons, CC BY-SA 4.0.",
        "قرآن" to "Quran text: Tanzil Project (tanzil.net), CC BY 3.0, verbatim.",
        "ترجمه‌ی الهی قمشه‌ای" to "Persian translation: Mahdi Elahi Ghomshei (1901–1973), digital text via tanzil.net/trans/fa.ghomshei.",
        "ترجمه‌های مکارم، انصاریان، فولادوند" to "Tanzil Project translations (tanzil.net/trans) — non-commercial use.",
        "مفاتیح الجنان" to "متن از ویکی‌نبشته‌ی فارسی (fa.wikisource.org)، CC BY-SA 4.0؛ اصل اثر مالکیت عمومی.",
        "صورت‌های فلکی" to "Constellation lines: Stellarium (modern sky culture), CC BY-SA 4.0. Star data: HYG Database v4.4 by David Nash/astronexus, CC BY-SA 4.0.",
        "جغرافیا" to "Natural Earth 10m — public domain.",
        "مرزهای تاریخی" to "Historical borders: Seshat Cliopatria (CC BY 4.0); modified (simplified).",
        "دانشنامه‌ی مناسبت‌ها" to "ویکی‌پدیای فارسی، CC BY-SA 4.0 (نشانی و نویسندگان در هر مقاله).",
        "منطقه‌های زمانی" to "IANA Time Zone Database (public domain).",
        "میدان مغناطیسی" to "World Magnetic Model 2025, NOAA NCEI / BGS (public domain), valid 2025.0–2030.0.",
        "قلم‌ها" to "Vazirmatn (The Vazirmatn Project Authors)، Scheherazade New (SIL Global)، Amiri Quran (The Amiri Project Authors) — SIL Open Font License 1.1.",
        "پرچم کشورها" to "flag-icons 7.2.3, Copyright (c) 2013 Panayiotis Lipiridis, MIT License.",
        "آب‌وهوا (برخط)" to "Weather data by Open-Meteo.com, CC BY 4.0.",
        "محاسبات نجومی" to "VSOP87 (Bretagnon & Francou 1988) و ELP/MPP02 (Chapront & Francou 2003)، روش‌های Meeus (Astronomical Algorithms، ۱۹۹۸)؛ سنجش با JPL Horizons و astronomy-engine (فقط در آزمون).",
        "مناسبت‌های شیعه و صلوات" to "تقویم رسمی (time.ir)، ویکی‌شیعه «فهرست مناسبت‌های شیعه» (نسخه‌ی 1421807)؛ متن صلوات خاصه: gowharin.ir/gowhar/100011281.")
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += FW.hero("منابع داده و مجوزها", "همه‌ی داده‌ها داخل برنامه و آفلاین‌اند", "book", Theme.accent)
        for ((t, v) in ROWS) out += FW.card(FW.title(t), FW.note(v, 1, Theme.TEXT2, 12.5f), gap = 4f)
        out += FW.note("داده‌های CC BY-SA (صورت‌های فلکی، مفاتیح، دانشنامه و فایل‌های اذان) با همان مجوز در اختیار شماست. متن کامل مجوزها در فایل ATTRIBUTIONS.txt داخل برنامه است.", 1)
        val full = try { ir.nojum.calendar.core.Res.text("ATTRIBUTIONS.txt") } catch (_: Throwable) { "" }
        if (full.isNotEmpty()) out += FW.card(FW.title("ATTRIBUTIONS.txt", "متن کامل، همان فایل داخل برنامه"), Label(full, 10.5f, Theme.TEXT2, 0, -1, 1.45f), gap = 6f)
        return out
    }
}

// ------------------------------------------------------------------------------------------------ #65 occasion description sheet
object OccDescPage : FPage() {
    private var eventId = -1; private var title = ""; private var art = 0
    private class Box<T>(val v: T)
    private val descA = Async<Box<ir.nojum.calendar.places.OccasionDesc.Entry?>>()
    private val wikiA = Async<List<Array<Any?>>>()
    fun show(app: NojumApp, id: Int, t: String) { eventId = id; title = t; art = 0; Feat.openFeature(app, "occdesc") }
    override fun onOpen(app: NojumApp) { if (OccDescReq.id != eventId || OccDescReq.title != title) { eventId = OccDescReq.id; title = OccDescReq.title; art = 0 } }
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += FW.hero("توضیحات", title, "book", Theme.accent)
        val ev = eventId; val tt = title; descA.load("$ev|$tt", root = { root }) { Box(try { if (!ir.nojum.calendar.places.OccasionDesc.available()) null else {
            // occasion tap fix: by event id first, then by the exact title (rows built without an id, renamed events)
            val byId = if (ev >= 0) ir.nojum.calendar.places.OccasionDesc.forEvent(ev) else null
            if (byId != null && byId.hasDescription) byId else ir.nojum.calendar.places.OccasionDesc.forTitle(tt)?.takeIf { it.hasDescription } ?: byId } } catch (_: Throwable) { null }) }
        wikiA.load("$ev|$tt", root = { root }) { try { if (!Sql12.has(OccWikiPage.DB)) emptyList() else {
            val id = (if (ev >= 0) OccWikiPage.forEvent(ev) else null) ?: (Sql12.q(OccWikiPage.DB, "SELECT id FROM article WHERE title=? LIMIT 1", tt.trim()).firstOrNull()?.get(0) as Number?)?.toInt()
            if (id == null) emptyList() else Sql12.q(OccWikiPage.DB, "SELECT title,url,extract,history_url,retrieved FROM article WHERE id=?", id) } } catch (_: Throwable) { emptyList() } }
        val box = descA.data; if (box == null) { out += FW.loading("خواندن توضیحات…", 60f); return out }   // v12.4 (review N-M8): off the UI thread
        val e = box.v
        val arts = e?.articles?.filter { it.role != ir.nojum.calendar.places.OccasionDesc.Role.DAY }.orEmpty().ifEmpty { e?.articles.orEmpty() }
        if (e == null || !e.hasDescription || arts.isEmpty()) {
            // fallback: the offline occasion encyclopedia (occasions_wiki.sqlite) lead text, with its source line
            val w = wikiA.data; if (w == null) { out += FW.loading("خواندن توضیحات…", 60f); return out }
            val r = w.firstOrNull()
            if (r == null || ((r[2] as String?) ?: "").isBlank()) { out += FW.card(FW.note("توضیحی در منابع یافت نشد", 0)); return out }
            out += FW.card(FW.title(r[0] as String, "از ویکی‌پدیا، دانشنامهٔ آزاد"), Label(((r[2] as String?) ?: "").trim(), 14.5f, Theme.TEXT, 0, 1, 1.85f))
            out += FW.attribution("از ویکی‌پدیا، دانشنامهٔ آزاد — «${r[0]}» (${r[1]})، با مجوز CC BY-SA 4.0. فهرست نویسندگان: ${r[3]}.")
            out += FW.pills(listOf("مشاهده‌ی منبع: ویکی‌پدیا" to { app.host.action("url", r[1].toString()) }))
            return out }
        if (arts.size > 1) out += SelChips(arts.map { it.title + " · " + it.siteNameFa }, art) { art = it; refresh() }
        val a = arts[art.coerceIn(0, arts.lastIndex)]
        val nodes = ArrayList<Node>()
        val src = if (a.site == ir.nojum.calendar.places.OccasionDesc.Site.WIKISHIA) "از ویکی‌شیعه" else "از ویکی‌پدیا، دانشنامهٔ آزاد"
        nodes += FW.title(a.title, src)
        for (b in ir.nojum.calendar.places.OccasionDesc.blocks(a.id)) { if (b.text.isBlank()) continue
            nodes += if (b.level > 0) Label(b.text, if (b.level == 1) 15.5f else 14f, Theme.TEXT, 2, 1, 1.6f) else Label(b.text.trim(), 14f, Theme.TEXT, 0, 1, 1.85f) }
        out += FW.card(nodes)
        out += FW.attribution("$src — «${a.title}». ${a.attribution} · ${a.licenseName}")
        out += FW.pills(listOf("مشاهده‌ی منبع: ${a.siteNameFa}" to { app.host.action("url", a.url) }))
        return out
    }
}
