package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.places.NearPlace
import ir.nojum.calendar.places.Place
import ir.nojum.calendar.places.PlaceDb

/** places: search Iran (cities + villages) and the world, set the app's place, nearest places. */
object PlacesPage : FPage() {
    var query = ""; var scope = 0
    private var results: List<Place> = emptyList(); private var resKey = ""
    private var gn: List<ir.nojum.calendar.places.Places12.P> = emptyList(); private var gnKey = ""
    private val near = Async<List<NearPlace>>()
    private var app: NojumApp? = null

    /** Feed a GPS fix (shell / location layer): selects the nearest known place. Call from any thread. */
    @JvmStatic fun gpsFix(lat: Double, lon: Double) {
        Feat.bg("gps") {
            val p = PlaceDb.displayPlaceFor(lat, lon)?.place   // v13.1: same city rule as «مکان من» (a town, not an adjacent locality)
            if (p != null) PlaceStore.set(p.copy(lat = lat, lon = lon)) else PlaceStore.set(PlaceStore.Cur(0, "موقعیت من", "${FT.num(lat, 3)}، ${FT.num(lon, 3)}", lat, lon, 0.0, PlaceDb.zoneFor(lat, lon) ?: java.time.ZoneId.systemDefault().id, PlaceDb.countryAt(lat, lon) ?: ""))
            refreshAsync()
        }
    }

    override fun onOpen(app: NojumApp) { this.app = app; PlaceStore.init(app.s) }

    /** v12.4 (review N-M9 / H5): place search runs on a worker, debounced 220 ms per keystroke (it scanned 100k+ records and ran
     *  SQL on the UI thread for every IME character). Both the classic DB and GeoNames results come back together. */
    private class SRes(val q: String, val places: List<Place>, val gn: List<ir.nojum.calendar.places.Places12.P>)
    private val srch = Async<SRes>()
    private fun search() {
        val k = "$scope|$query"; if (k == resKey) return; resKey = k
        if (query.isBlank()) { results = emptyList(); gn = emptyList(); return }
        val q = query; val sc = scope
        srch.load(k, root = { root }) {
            Thread.sleep(220); if (srch.key != k) throw IllegalStateException("superseded")
            val r = try { PlaceDb.search(q, 40, scope = when (sc) { 1 -> PlaceDb.Scope.IRAN; 2 -> PlaceDb.Scope.WORLD; else -> PlaceDb.Scope.ALL }) } catch (e: Exception) { emptyList() }
            val g = if (ir.nojum.calendar.places.Sql12.has(ir.nojum.calendar.places.Places12.LITE)) try { ir.nojum.calendar.places.Places12.search(q, limit = 40).filter { p -> (sc != 1 || p.cc == "IR") && (sc != 2 || p.cc != "IR") &&
                r.none { x -> kotlin.math.abs(x.lat - p.lat) < .03 && kotlin.math.abs(x.lon - p.lon) < .03 } }.take(25) } catch (_: Throwable) { emptyList() } else emptyList()
            SRes(q, r, g)
        }
    }

    // #61: «در شمال‌غرب ایران، … ۱۲ کیلومتری شمال شهر … (مرکز شهرستان …)» for the current Iranian place
    private var relKey = -1L; private var relVal: ir.nojum.calendar.places.PlaceRelPos.RelPos? = null
    private fun relPos(c: PlaceStore.Cur): ir.nojum.calendar.places.PlaceRelPos.RelPos? {
        if (c.id <= 0L) return null
        if (c.id != relKey) { relKey = c.id; relVal = try { PlaceDb.byId(c.id)?.let { ir.nojum.calendar.places.PlaceRelPos.describe(it) } } catch (_: Throwable) { null } }
        return relVal
    }

    private fun pick(app: NojumApp, p: Place) { PlaceStore.set(p); app.toast("مکان: ${p.displayName}"); query = ""; resKey = ""; results = emptyList(); refresh() }

    override fun content(app: NojumApp): List<Node> {
        PlaceStore.init(app.s)
        val c = PlaceStore.current; val has = PlaceStore.has
        if (has) near.load("${c.lat},${c.lon}", root = { root }) { PlaceDb.nearest(c.lat, c.lon, 9, 60.0, includeApprox = true).filter { it.distanceKm > 0.05 }.take(8) }
        val out = ArrayList<Node>()
        // v13.1.5: no default city — until one is chosen the page asks for it (search below, or «مکان من» with the phone's position)
        out += if (has) currentCard(c) else FW.card(FW.title(NoCity.TITLE, "هنوز شهری انتخاب نشده است. شهر یا روستای خود را جست‌وجو کنید یا «مکان من» را بزنید."))
        // v13.1: the position is used only when the user asks (opening this page no longer changes the place)
        out += ListCard(listOf(ListItem("مکان من", "شهر نزدیک به موقعیت فعلی گوشی (نیاز به اجازه‌ی موقعیت)", "pin", chevron = true) { app.host.action("askLocation") }))
        relPos(c)?.let { r -> out += FW.card(FW.title("موقعیت نسبی", if (r.approximate) "موقعیت تقریبی" else "از مرزهای OSM و مراکز شهرستان (ویکی‌داده)"),
            Label(r.position, 13.5f, Theme.TEXT, 0, 1, 1.7f),
            FW.kv(listOf("مختصات اعشاری" to r.decimal, "درجه، دقیقه، ثانیه" to r.dms)),
            if (r.neighboursText.isNotBlank()) Label(r.neighboursText, 12f, Theme.TEXT2, 0, 1, 1.6f) else Spacer(0f),
            FW.attribution("مرزها و مراکز: © OpenStreetMap contributors (ODbL) و ویکی‌داده (CC0).")) }
        out += FW.card(FW.title("جست‌وجوی مکان", "بیش از ۱۰۰ هزار شهر و روستای ایران و ۲۳۴ هزار شهر جهان"),
            TabBar(listOf("همه", "ایران", "جهان"), scope) { scope = it; refresh() },
            FField("نام شهر یا روستا (فارسی یا Latin)", query, FInput.FA, "pin", app) { query = it; refresh() }.also { f -> f.onOpen = { if (FInput.usesSystem(app)) FInput.edit(app, "نام شهر یا روستا (فارسی یا Latin)", query, FInput.FA) { query = it; refresh() } else FPick.place(app) { p -> pick(app, p) } } })
        search()
        srch.data?.let { d -> if (d.q == query) { results = d.places; gn = d.gn } }
        if (query.isNotBlank() && (srch.loading || srch.data?.q != query)) out += FW.loading("جست‌وجو…", 60f)
        else if (query.isNotBlank()) {
            out += if (results.isEmpty()) FW.card(FW.note("نتیجه‌ای برای «$query» یافت نشد. املای دیگری را امتحان کنید (مثلاً بدون «آباد» یا با حروف لاتین).", 0))
            else FW.card(FW.title("نتیجه‌ها", "${Fa.d(results.size)} مورد · برای انتخاب بزنید"),
                RowList(results.map { p -> RowList.Row4(p.displayName + if (p.approximate) " (تقریبی)" else "", p.subtitleFa.ifEmpty { p.countryEn },
                    p.kind.fa + (p.population?.takeIf { it > 0 }?.let { " · " + popText(it) } ?: ""), if (p.isIran) (if (p.kind.isCity) Theme.accent else Theme.accent2) else FW.BLUE) }) { i -> pick(app, results[i]) }, gap = 6f)
        }
        // v12: GeoNames (places_lite, 279,701 places with Persian/Arabic/Latin/historic names) — world places the classic DB lacks
        if (query.isNotBlank() && srch.data?.q == query && !srch.loading) {
            // GeoNames results arrive with the async search above
            if (gn.isNotEmpty()) out += FW.card(FW.title("نتیجه‌های بیشتر از GeoNames", "${Fa.d(gn.size)} مورد · نام‌های تاریخی و چندزبانه"),
                RowList(gn.map { p -> RowList.Row4(p.display, listOf(p.subtitle, if (p.display != p.name) p.name else null).filterNotNull().filter { it.isNotBlank() }.joinToString(" · "),
                    if (p.pop > 0) popText(p.pop.toInt()) else null, if (p.cc == "IR") Theme.accent else FW.BLUE) }) { i -> val p = gn[i]
                    PlaceStore.set(PlaceStore.Cur(p.id + 9_000_000_000L, p.display, p.subtitle, p.lat, p.lon, (p.elev ?: 0).toDouble(), p.tz ?: PlaceDb.zoneFor(p.lat, p.lon) ?: java.time.ZoneId.systemDefault().id, p.cc))   // review 3-L8: never UTC for a place with no tz row
                    app.toast("مکان: ${p.display}"); query = ""; resKey = ""; gnKey = ""; results = emptyList(); refresh() }, gap = 6f)
        }
        val rec = PlaceStore.recent().filter { it.name != c.name }
        if (rec.isNotEmpty()) out += FW.card(FW.title("مکان‌های اخیر"), SelChips(rec.map { it.name }, -1) { i -> PlaceStore.set(rec[i]); refresh() })
        val n = if (has) near.data else null
        out += when {
            n != null && n.isNotEmpty() -> FW.card(FW.title("آبادی‌های نزدیک", "در شعاع ۶۰ کیلومتری ${c.name}"),
                RowList(n.map { RowList.Row4(it.place.displayName, it.place.subtitleFa, "${FT.num(it.distanceKm, 1)} کیلومتر", if (it.place.kind.isCity) Theme.accent else Theme.accent2) }) { i -> pick(app, n[i].place) }, gap = 6f)
            has && near.loading -> FW.loading("یافتن آبادی‌های نزدیک…")
            else -> Spacer(0f)
        }
        out += FW.attribution("داده‌های مکان: OpenStreetMap (ODbL)، GeoNames (CC BY 4.0؛ Contains data from GeoNames, www.geonames.org)، Wikidata (CC0)، مرکز آمار ایران (سرشماری ۱۳۹۵)\nنام فارسی شهرهای خارجی: Wikidata و GeoNames؛ بقیه آوانگاری شده‌اند\nنقشه: Solar System Scope (CC BY 4.0)")
        return out
    }

    private fun popText(p: Int) = when { p >= 1_000_000 -> "${FT.num(p / 1e6, 1)} میلیون"; p >= 1000 -> "${Fa.d(p / 1000)} هزار نفر"; else -> "${Fa.d(p)} نفر" }

    private fun currentCard(c: PlaceStore.Cur) = GlassCard(Column(arrayListOf(Custom(170f) { g, w, h ->
        // zoomed world map centred on the place
        val z = 2.6f; val mw = w * z; val mh = mw / 2
        val px = ((c.lon + 180) / 360 * mw).toFloat(); val py = ((90 - c.lat) / 180 * mh).toFloat()
        var ox = w / 2 - px; var oy = h / 2 - py
        ox = ox.coerceIn(w - mw, 0f); oy = oy.coerceIn(h - mh, 0f)
        g.save(); g.clipRRect(0f, 0f, w, h, 18f)
        g.image("tex/earth_day.webp", ox, oy, mw, mh, .8f)
        g.gradRRect(0f, 0f, w, h, 18f, 0f, 0f, 0f, h, intArrayOf(0x22000000, 0x00000000, 0xAA000000.toInt()))
        for (k in -6..6) { val gx = ox + mw * (k * 30f + 180f) / 360f; g.line(gx, 0f, gx, h, .6f, 0x22FFFFFF) }
        for (k in -2..2) { val gy = oy + mh * (90f - k * 30f) / 180f; g.line(0f, gy, w, gy, .6f, 0x22FFFFFF) }
        val mx = ox + px; val my = oy + py
        val pulse = ((Ui.now % 1800) / 1800f)
        g.strokeCircle(mx, my, 8f + 22f * pulse, 2f, C.a(Theme.accent, 1f - pulse)); Ui.ambient()
        g.radial(mx, my, 26f, intArrayOf(C.a(Theme.accent, .7f), C.a(Theme.accent, 0f)))
        g.circle(mx, my, 6f, Theme.accent); g.circle(mx, my, 2.5f, -1)
        g.restore()
        g.strokeRRect(.5f, .5f, w - 1, h - 1, 18f, 1f, Theme.HAIRLINE)
        g.glowText(c.name, w - 14f, h - 44f, 24f, 0xFFFFFFFF.toInt(), 0x99000000.toInt(), 10f, 1, 2)   // v12.3: on the darkened map in both themes
        g.text(g.ellip(c.sub, w - 28f, 12f), w - 14f, h - 16f, 12f, 0xDDFFFFFF.toInt(), 1, 0)
        g.rrect(10f, 10f, 92f, 24f, 12f, 0x99000000.toInt()); g.text("مکان فعلی", 56f, 22f, 11f, Theme.accent, 0, 1)
    }, FW.tiles(listOf(
        Triple("عرض جغرافیایی", FT.num(c.lat, 4) + "°", Theme.accent),
        Triple("طول جغرافیایی", FT.num(c.lon, 4) + "°", Theme.accent2),
        Triple("ارتفاع", if (c.elev != 0.0) "${Fa.d(c.elev.toInt())} متر" else "—", FW.BLUE),
    ), 3, 62f, 15f), FW.kv(listOf("منطقه زمانی" to c.tz, "اختلاف با ساعت گوشی" to tzDiff(c.tz)))), gap = 10f), pad = 12f, glow = Theme.accent)

    private fun tzDiff(tz: String): String = try {
        val now = java.time.Instant.now(); val a = java.time.ZoneId.of(tz).rules.getOffset(now).totalSeconds; val b = java.time.ZoneId.systemDefault().rules.getOffset(now).totalSeconds
        val d = (a - b) / 60; if (d == 0) "هم‌زمان" else (if (d > 0) "+" else "−") + Fa.d(Math.abs(d) / 60) + ":" + Fa.two(Math.abs(d) % 60)
    } catch (_: Exception) { "—" }
}
