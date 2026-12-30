package ir.nojum.calendar.places

import ir.nojum.calendar.core.Res
import kotlin.math.*

/**
 * v12 offline datasets (assets/v12/…, built by the data-asset agent; see assets_v12/MANIFEST.md and the About › licences screen).
 * Pure Kotlin: binary files are read through [Res]; SQLite databases through [Sql12] (Android: SQLiteDatabase on a copy in
 * filesDir; JVM tests: sqlite-jdbc).
 */
interface SqlBackend {
    /** Runs a read-only query on the bundled database [db] (file name under assets/v12db/). Rows of column values. */
    fun query(db: String, sql: String, args: List<Any?> = emptyList()): List<Array<Any?>>
    /** True when the database is shipped in this build (the full places database is optional). */
    fun has(db: String): Boolean = true
}
object Sql12 {
    @Volatile var backend: SqlBackend? = null
    fun q(db: String, sql: String, vararg args: Any?): List<Array<Any?>> = ir.nojum.calendar.core.IoWatch.io("sql:$db").let { backend }?.query(db, sql, args.toList()) ?: emptyList()
    fun has(db: String) = ir.nojum.calendar.core.IoWatch.io("sqlhas:$db").let { backend }?.has(db) ?: false
}

object Data12 {
    private fun bytes(p: String): ByteArray = Res.open("v12/$p").use { it.readBytes() }
    val shrines: List<Shrine> by lazy { try { readShrines(bytes("shrines.bin")) } catch (_: Throwable) { emptyList() } }
    val shrinesX: List<ShrineX> by lazy { try { readShrinesV2(bytes("shrines.bin")) } catch (_: Throwable) { shrines.map { ShrineX(it, 0, 3, "", "", "", "", "") } } }
    val constellations: Pair<List<NjStar>, List<NjConstellation>> by lazy { try { readConstellations(bytes("const88.bin")) } catch (_: Throwable) { emptyList<NjStar>() to emptyList() } }
    val geo: Map<String, List<GeoFeature>> by lazy { try { readGeoLayers(bytes("ne_geo.bin")) } catch (_: Throwable) { emptyMap() } }
    /** H2: v12/cliopatria.njhm (Cliopatria polities, ~30 MB) is NOT shipped — it was never committed and its generator is not in the
     *  repository. [hist] is then null; UI must check [hasHist] and hide the historical-map entry (or show [HIST_MISSING_FA]). */
    val hist: HistMap? by lazy { try { readHistMap(bytes("cliopatria.njhm")) } catch (_: Throwable) { null } }
    val hasHist: Boolean get() = hist != null
    /** Cheap check (opens the asset, decodes nothing) for menus/registration: is the historical-map file in this build at all? */
    val histShipped: Boolean by lazy { try { Res.open("v12/cliopatria.njhm").close(); true } catch (_: Throwable) { false } }
    const val HIST_MISSING_FA = "داده‌ی نقشه‌ی تاریخی در این نسخه همراه برنامه نیست"
    val tz: TzDb? by lazy { try { TzDb(bytes("tzdb.bin")) } catch (_: Throwable) { null } }
    val wmm: Wmm? by lazy { try { Wmm(bytes("wmm2025.bin")) } catch (_: Throwable) { null } }

    /** Persian-name overrides for Cliopatria polities whose Wikidata label is wrong (MANIFEST §7: the Buyid rows carry «خلافت عباسی»). */
    val HIST_FA_OVERRIDE = mapOf("buyid" to "آل بویه")
    fun histNameFa(n: HistName): String { val en = n.nameEn.lowercase(); for ((k, v) in HIST_FA_OVERRIDE) if (en.contains(k)) return v; return n.nameFa.ifEmpty { n.nameEn } }

    /** Magnetic declination (°, east +) from WMM2025, or null outside the model's validity (2025.0–2030.0). */
    fun declination(lat: Double, lon: Double, year: Double, altKm: Double = 0.0): Double? {
        val w = wmm ?: return null; if (year < w.epoch || year > w.validUntil) return null
        return w.declination(lat, lon, altKm, year)
    }

    // ---------------------------------------------------------------- geodesy on the Natural Earth layers
    const val R_KM = 6371.0088
    fun haversine(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val p1 = Math.toRadians(lat1); val p2 = Math.toRadians(lat2); val dp = p2 - p1; val dl = Math.toRadians(lon2 - lon1)
        val a = sin(dp / 2).pow(2) + cos(p1) * cos(p2) * sin(dl / 2).pow(2); return 2 * R_KM * asin(min(1.0, sqrt(a)))
    }
    /** Initial great-circle bearing, degrees from true north. */
    fun bearing(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val p1 = Math.toRadians(lat1); val p2 = Math.toRadians(lat2); val dl = Math.toRadians(lon2 - lon1)
        return (Math.toDegrees(atan2(sin(dl) * cos(p2), cos(p1) * sin(p2) - sin(p1) * cos(p2) * cos(dl))) + 360) % 360
    }
    class Nearest(val km: Double, val lat: Double, val lon: Double, val inside: Boolean)
    /**
     * Distance from (lat, lon) to the nearest point of a feature's lines/rings (0 when inside a polygon). Each segment is projected in
     * a local equirectangular frame centred on the query point (error < 0.5 % for segments of a few km, as these layers are simplified
     * at ≤ 0.01°); the final distance is the haversine to that nearest point.
     */
    fun nearest(lat: Double, lon: Double, f: GeoFeature): Nearest {
        val k = cos(Math.toRadians(lat)); var best = Double.MAX_VALUE; var bLat = lat; var bLon = lon
        var inside = false
        for (p in f.parts) {
            val a = p.lonLatE5; val n = a.size / 2
            if (p.role == 1 || p.role == 2) { var j = n - 1; for (i in 0 until n) { val yi = a[2 * i + 1] / 1e5; val yj = a[2 * j + 1] / 1e5; val xi = a[2 * i] / 1e5; val xj = a[2 * j] / 1e5
                if ((yi > lat) != (yj > lat) && lon < (xj - xi) * (lat - yi) / (yj - yi) + xi) inside = !inside; j = i } }
            if (n == 1) { val d = haversine(lat, lon, a[1] / 1e5, a[0] / 1e5); if (d < best) { best = d; bLat = a[1] / 1e5; bLon = a[0] / 1e5 }; continue }
            for (i in 0 until n - 1) {
                var x1 = (a[2 * i] / 1e5 - lon); var x2 = (a[2 * i + 2] / 1e5 - lon)
                if (x1 > 180) x1 -= 360; if (x1 < -180) x1 += 360; if (x2 > 180) x2 -= 360; if (x2 < -180) x2 += 360
                val ax = x1 * k; val ay = a[2 * i + 1] / 1e5 - lat; val bx = x2 * k; val by = a[2 * i + 3] / 1e5 - lat
                val dx = bx - ax; val dy = by - ay; val l2 = dx * dx + dy * dy
                val t = if (l2 <= 0) 0.0 else (-(ax * dx + ay * dy) / l2).coerceIn(0.0, 1.0)
                val px = ax + t * dx; val py = ay + t * dy; val d2 = px * px + py * py
                if (d2 < best) { best = d2; bLat = lat + py; bLon = lon + px / max(k, 1e-6) }
            }
        }
        if (inside) return Nearest(0.0, lat, lon, true)
        return Nearest(haversine(lat, lon, bLat, bLon), bLat, bLon, false)
    }
    /** Country (ISO code) containing the point, from the Natural Earth country layer (even-odd rule). */
    fun countryAt(lat: Double, lon: Double): GeoFeature? = geo["country"]?.firstOrNull { f -> lon >= f.minLon && lon <= f.maxLon && lat >= f.minLat && lat <= f.maxLat && nearest(lat, lon, f).inside }
}

/** GeoNames places (CC BY 4.0) from places_lite.sqlite (default) or the full places.sqlite when shipped. */
object Places12 {
    class P(val id: Long, val name: String, val nameFa: String?, val lat: Double, val lon: Double, val fcode: String, val cc: String, val admin1: String?,
            val pop: Long, val elev: Int?, val tz: String?, val admin1Fa: String?, val countryFa: String?) {
        val display: String get() = nameFa?.takeIf { it.isNotBlank() } ?: name
        val subtitle: String get() = listOfNotNull(admin1Fa?.takeIf { it.isNotBlank() }, countryFa?.takeIf { it.isNotBlank() } ?: cc).joinToString("، ")
    }
    const val LITE = "places_lite.sqlite"; const val FULL = "places.sqlite"
    fun fullAvailable() = Sql12.has(FULL)
    fun search(query: String, full: Boolean = false, limit: Int = 30): List<P> {
        val k = NjNorm.norm(query); if (k.isEmpty()) return emptyList()
        val db = if (full && fullAvailable()) FULL else LITE
        val table = if (k.length < 3) "name_top" else "name"
        val rows = Sql12.q(db, "SELECT p.id,p.name,p.name_fa,p.lat_e5,p.lon_e5,p.fcode,p.cc,p.admin1,p.pop,COALESCE(p.elev,p.dem),t.name,a.name_fa,c.name_fa FROM $table n JOIN place p ON p.id=n.pid " +
            "LEFT JOIN tz t ON t.id=p.tz LEFT JOIN admin1 a ON a.code=(p.cc||'.'||p.admin1) LEFT JOIN country c ON c.cc=p.cc WHERE n.key >= ? AND n.key < ? GROUP BY p.id ORDER BY MAX(n.pop) DESC LIMIT $limit",
            k, NjNorm.prefixHigh(k))
        return rows.map { r -> P((r[0] as Number).toLong(), r[1] as String, r[2] as String?, (r[3] as Number).toDouble() / 1e5, (r[4] as Number).toDouble() / 1e5, (r[5] as String?) ?: "",
            (r[6] as String?) ?: "", r[7] as String?, (r[8] as Number?)?.toLong() ?: 0L, (r[9] as Number?)?.toInt(), r[10] as String?, r[11] as String?, r[12] as String?) }
    }
    fun count(db: String = LITE): Long = (Sql12.q(db, "SELECT COUNT(*) FROM place").firstOrNull()?.get(0) as Number?)?.toLong() ?: 0L
}
