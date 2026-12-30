package ir.nojum.calendar.places

import ir.nojum.calendar.core.Res
import java.nio.ByteBuffer

/**
 * Offline place database: every Iranian city and village (assets/places/ir.bin) + world cities with population
 * ≥ 15 000 plus every capital / admin seat (assets/places/world.bin, GeoNames cities500 filtered — tools/places/WORLD_BIN.md). Both files load lazily on first use; world.bin is only opened when a query needs
 * it (Latin search, search outside a province filter, GPS fix outside Iran / near a border).
 *
 * On Android, the app can hand over memory-mapped buffers ([useBuffers]) for zero-copy loading (store *.bin
 * uncompressed in the APK). Otherwise the files are read through [Res].
 */
object PlaceDb {
    @Volatile private var irF: PlaceFile? = null
    @Volatile private var worldF: PlaceFile? = null
    private var irSource: () -> ByteBuffer = { ByteBuffer.wrap(Res.open("places/ir.bin").use { NjPack.read(it) }) }   // v12.4: NJPZ-packed
    private var worldSource: () -> ByteBuffer = { ByteBuffer.wrap(Res.open("places/world.bin").use { NjPack.read(it) }) }

    /** Provide buffers (e.g. FileChannel.map of the uncompressed asset). Call before first use. */
    @Synchronized fun useBuffers(ir: () -> ByteBuffer, world: () -> ByteBuffer) {
        irSource = ir; worldSource = world; irF = null; worldF = null
    }

    val iran: PlaceFile get() = irF ?: synchronized(this) { irF ?: PlaceFile(irSource(), "ir").also { irF = it } }
    /** v12.4 (review N1/N12): world.bin is optional. A missing or broken file is detected ONCE and the database degrades to
     *  Iran-only (search, nearest, byId); nothing throws on every keystroke any more. */
    @Volatile private var worldFailed = false
    val worldOrNull: PlaceFile? get() = worldF ?: if (worldFailed) null else synchronized(this) {
        worldF ?: try { PlaceFile(worldSource(), "world").also { worldF = it } } catch (_: Throwable) { worldFailed = true; null } }
    val world: PlaceFile get() = worldOrNull ?: throw IllegalStateException("world.bin not available in this build")
    val isWorldLoaded: Boolean get() = worldF != null
    val hasWorld: Boolean get() = worldOrNull != null

    enum class Scope { ALL, IRAN, WORLD }

    /**
     * Prefix/substring search. Persian queries are normalized (ی/ي، ک/ك، ه/ة، آ/ا، diacritics, ZWNJ and spaces
     * ignored); Latin queries match romanized names and, through a consonant skeleton, Finglish spellings
     * ("hoseinabad", "Hosseyn Abad" → حسین‌آباد). Ranking: exact > prefix > substring, then capital/city/village,
     * population. [province] restricts to an Iranian province (or a world region); [county] to a county.
     */
    fun search(query: String, limit: Int = 20, province: Admin? = null, county: Admin? = null, scope: Scope = Scope.ALL): List<Place> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        val hits = ArrayList<Triple<PlaceFile, Int, Float>>()
        val area = county ?: province
        val files = when {
            area != null -> listOf(area.file)
            scope == Scope.IRAN -> listOf(iran)
            scope == Scope.WORLD -> listOfNotNull(worldOrNull)
            else -> listOfNotNull(iran, worldOrNull)
        }
        for (f in files) {
            val filter: ((Int) -> Boolean)? = if (area == null) null else { r ->
                val a = f.adminIdx(r)
                a != 0xFFFF && (a == area.index || (area.level == 1 && f.adminParentIdx(a) == area.index))
            }
            val bonus = if (f === irF) 120f else 0f
            for ((r, s) in f.search(q, limit, filter)) hits.add(Triple(f, r, s + bonus))
        }
        hits.sortByDescending { it.third }
        return hits.take(limit).map { it.first.place(it.second) }
    }

    /**
     * Nearest places to a GPS fix. By default skips places whose position is only approximate.
     * Searches Iran first; the world file is consulted when the point is outside Iran or no Iranian place is
     * within [borderKm].
     */
    fun nearest(lat: Double, lon: Double, limit: Int = 1, maxKm: Double = 300.0, includeApprox: Boolean = false,
                minKind: PlaceKind = PlaceKind.LOCALITY): List<NearPlace> {
        val out = ArrayList<NearPlace>()
        val acceptOf = { f: PlaceFile -> { r: Int -> (includeApprox || !f.approx(r)) && f.kindOrd(r) <= minKind.ordinal } }
        val ir = iran
        var irBest = Double.MAX_VALUE
        // review cal-H1 (v12.4): a fix inside a neighbouring country (Natural Earth polygons) never resolves to an Iranian village
        // across the border — and so never to Asia/Tehran. The polygon test runs only inside Iran's grid box (border areas).
        val inIrGrid = ir.inGrid(lat, lon)
        val cc = if (inIrGrid) countryAt(lat, lon) else null
        // review 4-H2 (v13.1.1): the simplified Natural Earth border (~1 km) put 159 census villages of Iran «abroad» (Asia/Karachi,
        // Kabul, Baku …). A fix within 3 km of an Iranian census record (population > 0, not a known foreign row) stays in Iran.
        val nearCensus = inIrGrid && cc != null && cc != "IR" && ir.nearest(lat, lon, 3, 3.0) { r -> ir.place(r).let { p -> (p.population ?: 0) > 0 && p.id !in FOREIGN_IN_IR } }.isNotEmpty()   // L9: one Place per candidate
        val abroad = cc != null && cc != "IR" && !nearCensus
        if (inIrGrid && !abroad) {
            for ((r, d) in ir.nearest(lat, lon, limit + FOREIGN_IN_IR.size, maxKm, acceptOf(ir))) { val p = ir.place(r)
                if (p.id in FOREIGN_IN_IR) continue   // GeoNames rows across the border labelled IR (Culfa / Nakhchivan, Astara / Azerbaijan)
                if (out.size < limit) { out.add(NearPlace(p, d)); irBest = minOf(irBest, d) } }
        }
        if (!inIrGrid || abroad || irBest > borderKm || out.size < limit) {
            val w = worldOrNull
            if (w != null) for ((r, d) in w.nearest(lat, lon, limit, maxKm, acceptOf(w))) {
                val p = w.place(r); if (abroad && p.countryCode == "IR") continue; out.add(NearPlace(p, d)) }
        }
        out.sortBy { it.distanceKm }
        return out.take(limit)
    }

    /** Nearest single place (any kind), or null when nothing within [maxKm]. */
    fun nearest(lat: Double, lon: Double): Place? = nearest(lat, lon, 1).firstOrNull()?.place

    /** Nearest city (county seat or larger/any city) – useful to label a GPS fix "near X". */
    fun nearestCity(lat: Double, lon: Double, maxKm: Double = 300.0): NearPlace? =
        nearest(lat, lon, 1, maxKm, false, PlaceKind.CITY).firstOrNull()

    /** #70: display name for a GPS fix — the town/city whose built-up area (radius from its population) contains the point wins
     *  over a nearer small village (e.g. a fix inside a small town no longer reads as an adjacent village). Falls back to the nearest place. */
    fun displayPlaceFor(lat: Double, lon: Double): NearPlace? {
        val city = try { nearestCity(lat, lon, 30.0) } catch (_: Throwable) { null }
        if (city != null) { val pop = (city.place.population ?: 0).coerceAtLeast(0)
            val r = (2.5 + Math.sqrt(pop.toDouble()) / 45.0).coerceIn(3.0, 15.0)
            if (city.distanceKm <= r) return city }
        return nearest(lat, lon, 1, 15.0).firstOrNull() ?: city ?: nearestCity(lat, lon)
    }

    var borderKm = 25.0
    /** review 4-H2: rows of ir.bin that are towns of a neighbouring country (Culfa in Nakhchivan, Astara in Azerbaijan) — never
     *  returned for a GPS fix, so a fix there never resolves to Asia/Tehran. */
    val FOREIGN_IN_IR = setOf(200782121689L, 103710920196L, 200177763092L)

    /** ISO-2 code of the country containing the point (Natural Earth, assets/v12/ne_geo.bin), or null (sea / data missing). */
    fun countryAt(lat: Double, lon: Double): String? = try { Data12.countryAt(lat, lon)?.code?.takeIf { it.length == 2 } } catch (_: Throwable) { null }
    /** Zones of Iran's neighbours and the region (single-zone countries), for a GPS fix with no place record. */
    val COUNTRY_TZ = mapOf("IR" to "Asia/Tehran", "AZ" to "Asia/Baku", "AM" to "Asia/Yerevan", "TR" to "Europe/Istanbul", "IQ" to "Asia/Baghdad",
        "AF" to "Asia/Kabul", "PK" to "Asia/Karachi", "TM" to "Asia/Ashgabat", "GE" to "Asia/Tbilisi", "KW" to "Asia/Kuwait", "SA" to "Asia/Riyadh",
        "AE" to "Asia/Dubai", "OM" to "Asia/Muscat", "QA" to "Asia/Qatar", "BH" to "Asia/Bahrain", "SY" to "Asia/Damascus", "JO" to "Asia/Amman",
        "LB" to "Asia/Beirut", "TJ" to "Asia/Dushanbe", "UZ" to "Asia/Tashkent", "KG" to "Asia/Bishkek", "IN" to "Asia/Kolkata", "CN" to "Asia/Shanghai",
        "YE" to "Asia/Aden", "EG" to "Africa/Cairo", "IL" to "Asia/Jerusalem", "PS" to "Asia/Hebron", "CY" to "Asia/Nicosia", "GB" to "Europe/London",
        "DE" to "Europe/Berlin", "FR" to "Europe/Paris", "IT" to "Europe/Rome", "ES" to "Europe/Madrid", "NL" to "Europe/Amsterdam", "SE" to "Europe/Stockholm",
        "NO" to "Europe/Oslo", "AT" to "Europe/Vienna", "CH" to "Europe/Zurich", "BE" to "Europe/Brussels", "DK" to "Europe/Copenhagen", "FI" to "Europe/Helsinki",
        "GR" to "Europe/Athens", "MY" to "Asia/Kuala_Lumpur", "JP" to "Asia/Tokyo", "KR" to "Asia/Seoul", "TH" to "Asia/Bangkok", "BD" to "Asia/Dhaka", "LK" to "Asia/Colombo")
    /** v12.4: the zone for a coordinate without a place record (country → zone; null = unknown, the caller keeps the device zone). */
    fun zoneFor(lat: Double, lon: Double): String? = countryAt(lat, lon)?.let { COUNTRY_TZ[it] }

    fun byId(id: Long): Place? {
        iran.recById(id).let { if (it >= 0) return iran.place(it) }
        worldOrNull?.let { w -> w.recById(id).let { if (it >= 0) return w.place(it) } }
        return null
    }

    /** The 31 provinces of Iran, sorted by Persian name. */
    fun provinces(): List<Admin> = iran.let { f -> (0 until f.adminCount()).mapNotNull { f.admin(it) }.filter { it.level == 1 } }
        .sortedWith(compareBy(faCollator) { it.nameFa })

    /** Counties of an Iranian province, sorted by Persian name. */
    fun counties(province: Admin): List<Admin> {
        val f = province.file
        return (0 until f.adminCount()).filter { f.adminParentIdx(it) == province.index }.mapNotNull { f.admin(it) }
            .sortedWith(compareBy(faCollator) { it.nameFa })
    }

    /** Province by Persian or English name ("تهران", "Tehran"). */
    fun province(name: String): Admin? {
        val k = PlaceText.faKey(name); val l = PlaceText.latKey(name)
        return provinces().firstOrNull { PlaceText.faKey(it.nameFa) == k || PlaceText.latKey(it.nameEn) == l }
    }

    /** All places of a county (or of a province / world region when given one), cities first, then by name. */
    fun placesIn(area: Admin): List<Place> {
        val f = area.file
        val rs = (0 until f.count).filter { r ->
            val a = f.adminIdx(r)
            a != 0xFFFF && (a == area.index || (area.level == 1 && f.adminParentIdx(a) == area.index))
        }
        return rs.map { f.place(it) }.sortedWith(compareBy<Place> { it.kind.ordinal }.thenBy(faCollator) { it.displayName })
    }

    /** World countries (Persian + English names). */
    fun countries(): List<Country> = worldOrNull?.let { f -> (0 until f.countryCount()).map { f.country(it) } } ?: emptyList()

    /** First-level regions of a world country (ISO-2), e.g. "TR". */
    fun regions(countryCode: String): List<Admin> = worldOrNull?.let { f ->
        (0 until f.adminCount()).mapNotNull { f.admin(it) }.filter { it.countryCode == countryCode }
    } ?: emptyList()

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double = Geo.hav(lat1, lon1, lat2, lon2)

    /** Persian alphabetical order (پ چ ژ گ in place), ignoring ZWNJ/space differences. */
    val faCollator: Comparator<String> = Comparator { a, b ->
        val ka = PlaceText.faKey(a); val kb = PlaceText.faKey(b)
        val n = minOf(ka.length, kb.length)
        for (i in 0 until n) {
            val x = order(ka[i]); val y = order(kb[i])
            if (x != y) return@Comparator x - y
        }
        ka.length - kb.length
    }
    private fun order(c: Char): Int { val i = PlaceText.FA_LETTERS.indexOf(c); return if (i >= 0) 1000 + i else c.code }
}
