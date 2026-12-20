package ir.nojum.calendar.places

import ir.nojum.calendar.core.Res
import kotlin.math.*

/**
 * v12.0.13 #61 — exact coordinates + computed relative position of an Iranian place, in Persian.
 * Port of tools12/fa_names/relpos.py (reference); both must give identical text for test/places/golden_relpos.tsv.
 *
 * Data: assets/places/ir_admgeo.tsv (≈68 KB, built by tools12/fa_names/build_admgeo.py): one row per ir.bin admin unit
 *   adm  level  name_fa  c_lat  c_lon  half_ew_km  half_ns_km  seat_id  seat_name  geom_source  seat_source
 * (adm −1 = Iran). Neighbours are found at run time through PlaceFile.nearest() (the existing 0.1° grid index), so no
 * per-place precomputed fields are needed (size choice: +68 KB instead of ~2.5 MB of precomputed neighbour ids).
 *
 * Definitions: see relpos.py docstring (8-point compass from the initial great-circle bearing; «مرکز» band = |dx|/half_ew < 0.15
 * and |dy|/half_ns < 0.15 from the unit's polygon centroid; county seat = distance + bearing seat→place; neighbours = per 45°
 * sector, min (rank gap, transliterated?, distance) within 25 km, 40 km for cities).
 *
 * UI integration (nojum-1212 / next build agent):
 *   val rp = PlaceRelPos.describe(place) ?: return            // null outside Iran or when data is missing
 *   rp.decimal   «۳۳٫۷۱۱۶۶، ۵۱٫۱۳۰۴۳»
 *   rp.dms       «۳۳°۴۲′۴۲٫۰″ شمالی، ۵۱°۰۷′۴۹٫۵″ شرقی»
 *   rp.position  «در شمال‌غربی ایران، شمال‌غربی استان اصفهان، ۴۲ کیلومتری جنوب‌غربی شهر کاشان (مرکز شهرستان کاشان)»
 *   rp.neighboursText «از شمال با ازوار (۱۲ کیلومتر)، …»  (empty for approximate positions); rp.neighbours for tappable rows
 *   rp.approximate → show «موقعیت تقریبی» badge; coordinates are then the median of sibling villages, not a surveyed point.
 */
object PlaceRelPos {
    class Unit(val adm: Int, val level: Int, val name: String, val lat: Double, val lon: Double, val hx: Double, val hy: Double,
               val seatId: Long?, val seatName: String)
    class Neighbour(val sector: Int, val dirFa: String, val place: Place, val km: Double)
    class RelPos(val decimal: String, val dms: String, val position: String, val neighbours: List<Neighbour>,
                 val neighboursText: String, val approximate: Boolean)

    val D8 = arrayOf("شمال", "شمال\u200cشرقی", "شرق", "جنوب\u200cشرقی", "جنوب", "جنوب\u200cغربی", "غرب", "شمال\u200cغربی")
    private const val R = 6371.0088

    @Volatile private var units: Map<Int, Unit>? = null
    /** Parse ir_admgeo.tsv text (call from tests); otherwise loaded lazily from assets. */
    fun load(text: String): Map<Int, Unit> {
        val m = HashMap<Int, Unit>()
        for (l in text.lineSequence()) {
            if (l.isEmpty() || l.startsWith("#") || l.startsWith("adm\t")) continue
            val c = l.split('\t'); if (c.size < 9 || c[3].isEmpty()) continue
            m[c[0].toInt()] = Unit(c[0].toInt(), c[1].toInt(), c[2], c[3].toDouble(), c[4].toDouble(), c[5].toDouble(), c[6].toDouble(),
                c[7].toLongOrNull(), c[8])
        }
        units = m; return m
    }
    private fun u(): Map<Int, Unit> = units ?: try { load(Res.text("places/ir_admgeo.tsv")) } catch (_: Throwable) { emptyMap<Int, Unit>().also { units = it } }

    fun fa(s: String): String { val b = StringBuilder(); for (ch in s) b.append(when (ch) { in '0'..'9' -> '۰' + (ch - '0'); '.' -> '٫'; else -> ch }); return b.toString() }
    fun hav(a: Double, b: Double, c: Double, d: Double): Double {
        val p1 = Math.toRadians(a); val p2 = Math.toRadians(c); val dp = p2 - p1; val dl = Math.toRadians(d - b)
        val h = sin(dp / 2).pow(2) + cos(p1) * cos(p2) * sin(dl / 2).pow(2); return 2 * R * asin(min(1.0, sqrt(h)))
    }
    fun bearing(a: Double, b: Double, c: Double, d: Double): Double {
        val p1 = Math.toRadians(a); val p2 = Math.toRadians(c); val dl = Math.toRadians(d - b)
        return (Math.toDegrees(atan2(sin(dl) * cos(p2), cos(p1) * sin(p2) - sin(p1) * cos(p2) * cos(dl))) + 360) % 360
    }
    fun dir8(b: Double): Int = (((b + 22.5) % 360) / 45).toInt()
    private fun py1(x: Double) = String.format(java.util.Locale.ROOT, "%.1f", x)
    fun kmText(d: Double): String = if (d < 10) fa(py1(d)) else fa(Math.round(d).toString())   // Python round(): ties never hit in practice
    fun dms(v0: Double, pos: String, neg: String): String {
        val h = if (v0 >= 0) pos else neg; val v = abs(v0); var d = v.toInt(); var m = ((v - d) * 60).toInt(); var s = (v - d - m / 60.0) * 3600
        if (s >= 59.95) { s = 0.0; m += 1 }; if (m == 60) { m = 0; d += 1 }
        return "${fa(d.toString())}°${fa(String.format(java.util.Locale.ROOT, "%02d", m))}′${fa(String.format(java.util.Locale.ROOT, "%04.1f", s))}″ $h"
    }
    private fun part(unit: Int, lat: Double, lon: Double): String? {
        val a = u()[unit] ?: return null
        val dx = Math.toRadians(lon - a.lon) * cos(Math.toRadians((lat + a.lat) / 2)) * R; val dy = Math.toRadians(lat - a.lat) * R
        val uu = dx / a.hx; val vv = dy / a.hy
        if (abs(uu) < 0.15 && abs(vv) < 0.15) return "مرکز"
        return D8[dir8((Math.toDegrees(atan2(uu, vv)) + 360) % 360)]
    }

    fun describe(p: Place): RelPos? {
        if (!p.isIran) return null
        val f = PlaceDb.iran; val r = f.recById(p.id); if (r < 0) return null
        val lat = f.lat(r); val lon = f.lon(r)
        val decimal = "${fa(String.format(java.util.Locale.ROOT, "%.5f", lat))}، ${fa(String.format(java.util.Locale.ROOT, "%.5f", lon))}"
        val dmsS = "${dms(lat, "شمالی", "جنوبی")}، ${dms(lon, "شرقی", "غربی")}"
        val adm = f.adminIdx(r); var cty: Int? = null; var prv: Int? = null
        if (adm != 0xFFFF) { val a = f.admin(adm); if (a != null && a.level == 2) { cty = adm; prv = f.adminParentIdx(adm) } else prv = adm }
        val parts = ArrayList<String>()
        part(-1, lat, lon)?.let { parts += if (it == "مرکز") "در مرکز ایران" else "در $it ایران" }
        if (prv != null) { val nm = f.admin(prv)!!.nameFa; part(prv, lat, lon)?.let { parts += if (it == "مرکز") "مرکز استان $nm" else "$it استان $nm" } }
        else parts += "استان نامعلوم"
        if (cty != null) {
            val cn = f.admin(cty)!!.nameFa; val su = u()[cty]; val sr = su?.seatId?.let { f.recById(it) } ?: -1
            when {
                sr < 0 -> parts += "شهرستان $cn (مرکز شهرستان نامعلوم)"
                f.id(sr) == p.id -> parts += "مرکز شهرستان $cn"
                else -> {
                    val d = hav(f.lat(sr), f.lon(sr), lat, lon)
                    parts += if (d < 0.5) "در شهر ${f.nameFa(sr)}"
                    else "${kmText(d)} کیلومتری ${D8[dir8(bearing(f.lat(sr), f.lon(sr), lat, lon))]} شهر ${f.nameFa(sr)} (مرکز شهرستان $cn)"
                }
            }
        } else parts += "شهرستان نامعلوم"
        var position = parts.joinToString("، ")
        if (f.approx(r)) return RelPos(decimal, dmsS, "موقعیت تقریبی — $position", emptyList(), "", true)
        val kind = f.kindOrd(r); val maxKm = if (kind <= 3) 40.0 else 25.0
        data class K(val gap: Int, val tr: Int, val d: Double, val id: Long) : Comparable<K> {
            override fun compareTo(other: K) = compareValuesBy(this, other, { it.gap }, { it.tr }, { it.d }, { it.id })
        }
        val best = arrayOfNulls<Pair<K, Int>>(8)
        for ((q, d) in f.nearest(lat, lon, 20000, maxKm) { q -> !f.approx(q) && f.kindOrd(q) <= 5 }) {
            if (f.id(q) == p.id || d < 0.3) continue
            val dd = hav(lat, lon, f.lat(q), f.lon(q)); if (dd < 0.3 || dd > maxKm) continue
            val sec = dir8(bearing(lat, lon, f.lat(q), f.lon(q)))
            val k = K(max(0, f.kindOrd(q) - kind), if (f.place(q).transliterated) 1 else 0, dd, f.id(q))
            val cur = best[sec]; if (cur == null || k < cur.first) best[sec] = k to q
        }
        val nb = ArrayList<Neighbour>()
        for (s in 0 until 8) best[s]?.let { nb += Neighbour(s, D8[s], f.place(it.second), it.first.d) }
        val txt = nb.joinToString("، ") { "از ${it.dirFa} با ${it.place.nameFa} (${kmText(it.km)} کیلومتر)" }
        return RelPos(decimal, dmsS, position, nb, txt, false)
    }
}
