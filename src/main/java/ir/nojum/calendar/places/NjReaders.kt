// Reference readers for the Nojum v12 binary assets (all little-endian). Pure Kotlin/JVM (java.nio only).
// Verified on the JVM against the shipped files by tools/kt_test (see validation/kotlin_readers.txt).
package ir.nojum.calendar.places

import java.nio.ByteBuffer
import java.nio.ByteOrder

private fun ByteBuffer.str16(): String { val n = short.toInt() and 0xFFFF; val b = ByteArray(n); get(b); return String(b, Charsets.UTF_8) }
private fun ByteBuffer.str8(): String { val n = get().toInt() and 0xFF; val b = ByteArray(n); get(b); return String(b, Charsets.US_ASCII) }
private fun ByteBuffer.magic(m: String) { val b = ByteArray(4); get(b); require(String(b, Charsets.US_ASCII) == m) { "bad magic, want $m" } }
fun leBuf(bytes: ByteArray): ByteBuffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)

// ---------------- shrines.bin ----------------
data class Shrine(val lat: Double, val lon: Double, val qid: String, val tier: Int, val coordFromOsm: Boolean,
                  val osmType: Int /*0 none 1 node 2 way 3 relation*/, val osmId: Long, val cc: String,
                  val key: String, val nameFa: String, val nameEn: String, val nameAr: String)

fun readShrines(bytes: ByteArray): List<Shrine> {
    val b = leBuf(bytes); b.magic("NJSH"); b.short; val n = b.short.toInt() and 0xFFFF
    return List(n) {
        val lat = b.int / 1e6; val lon = b.int / 1e6; val q = b.int.toLong() and 0xFFFFFFFFL
        val tier = b.get().toInt(); val src = b.get().toInt(); val ot = b.get().toInt(); b.get(); val oid = b.long
        val ccb = ByteArray(2); b.get(ccb)
        Shrine(lat, lon, "Q$q", tier, src == 1, ot, oid, String(ccb), b.str16(), b.str16(), b.str16(), b.str16())
    }
}

// ---------------- const88.bin ----------------
class NjStar(val hip: Int, val raDeg: Float, val decDeg: Float, val pmRaMasYr: Float, val pmDecMasYr: Float, val mag: Float)
class NjConstellation(val abbr: String, val zodiac: Boolean, val nameEn: String, val nameLatin: String, val nameFa: String,
                    val polylines: List<IntArray> /* indices into stars */)

fun readConstellations(bytes: ByteArray): Pair<List<NjStar>, List<NjConstellation>> {
    val b = leBuf(bytes); b.magic("NJCN"); b.short
    val nc = b.short.toInt() and 0xFFFF; val ns = b.short.toInt() and 0xFFFF
    val stars = List(ns) { NjStar(b.int, b.float, b.float, b.float, b.float, b.float) }
    val cons = List(nc) {
        val ab = ByteArray(3); b.get(ab); val z = b.get().toInt() == 1
        val en = b.str16(); val la = b.str16(); val fa = b.str16()
        val np = b.short.toInt() and 0xFFFF
        NjConstellation(String(ab), z, en, la, fa, List(np) { val m = b.short.toInt() and 0xFFFF; IntArray(m) { b.short.toInt() and 0xFFFF } })
    }
    return stars to cons
}

// ---------------- ne_geo.bin (also the part layout used by .njhm) ----------------
class GeoPart(val role: Int /*0 line,1 outer ring,2 hole,3 point*/, val lonLatE5: IntArray /* lon0,lat0,lon1,lat1,... */)
class GeoFeature(val minLon: Float, val minLat: Float, val maxLon: Float, val maxLat: Float,
                 val code: String, val nameEn: String, val nameFa: String, val parts: List<GeoPart>)

fun readGeoLayers(bytes: ByteArray): Map<String, List<GeoFeature>> {
    val b = leBuf(bytes); b.magic("NJGE"); val ver = b.short.toInt(); val nl = b.short.toInt() and 0xFFFF
    // v12.4 size: version 2 stores each part's lon/lat E5 pairs as zigzag-varint deltas (lossless; 4.0 → 2.7 MB in the APK)
    val out = LinkedHashMap<String, List<GeoFeature>>()
    repeat(nl) {
        val name = b.str8(); val off = b.int; b.int /* byte length */; val cnt = b.int
        val save = b.position(); b.position(off)
        out[name] = List(cnt) {
            val x0 = b.float; val y0 = b.float; val x1 = b.float; val y1 = b.float
            val code = b.str16(); val en = b.str16(); val fa = b.str16()
            val np = b.int
            GeoFeature(x0, y0, x1, y1, code, en, fa, List(np) { val role = b.get().toInt(); val m = b.int
                GeoPart(role, if (ver >= 2) deltaVarints(b, 2 * m) else IntArray(2 * m) { b.int }) })
        }
        b.position(save)
    }
    return out
}

private fun deltaVarints(b: ByteBuffer, n: Int): IntArray {
    val a = IntArray(n); var px = 0; var py = 0
    for (i in 0 until n) {
        var u = 0; var sh = 0
        while (true) { val c = b.get().toInt() and 0xFF; u = u or ((c and 0x7F) shl sh); if (c < 0x80) break; sh += 7 }
        val d = (u ushr 1) xor -(u and 1)
        if (i and 1 == 0) { px += d; a[i] = px } else { py += d; a[i] = py }
    }
    return a
}

// ---------------- *.njhm (historical borders) ----------------
class HistName(val wikidata: Int, val nameEn: String, val nameFa: String)
class HistRecord(val fromYear: Int, val toYear: Int, val nameIdx: Int, val type: Int, val precision: Int,
                 val minLon: Float, val minLat: Float, val maxLon: Float, val maxLat: Float, val geomOffset: Int, val geomLen: Int)
class HistMap(val kind: Int, val names: List<HistName>, val records: List<HistRecord>, private val buf: ByteBuffer, private val blobStart: Int) {
    fun recordsAt(year: Int) = records.filter { year in it.fromYear..it.toYear }
    fun geometry(r: HistRecord): List<GeoPart> {
        val b = buf.duplicate().order(ByteOrder.LITTLE_ENDIAN); b.position(blobStart + r.geomOffset)
        val np = b.short.toInt() and 0xFFFF
        return List(np) { val role = b.get().toInt(); val m = b.int; GeoPart(role, IntArray(2 * m) { b.int }) }
    }
}

fun readHistMap(bytes: ByteArray): HistMap {
    val b = leBuf(bytes); b.magic("NJHM"); b.short; val kind = b.short.toInt(); val nn = b.int; val nr = b.int
    val names = List(nn) { HistName(b.int, b.str16(), b.str16()) }
    val recs = List(nr) { HistRecord(b.short.toInt(), b.short.toInt(), b.int, b.get().toInt(), b.get().toInt(), b.float, b.float, b.float, b.float, b.int, b.int) }
    return HistMap(kind, names, recs, b, b.position())
}

// ---------------- tzdb.bin ----------------
class TzZone(val name: String, val utOff: IntArray, val isDst: BooleanArray, val abbr: Array<String>,
             val transUtc: LongArray, val transType: ByteArray, val posixFooter: String) {
    /** UTC offset in seconds at the given UTC epoch second (valid through 2099; after that apply posixFooter). */
    fun offsetAt(utcSec: Long): Int {
        var lo = 0; var hi = transUtc.size - 1; var idx = -1
        while (lo <= hi) { val mid = (lo + hi) ushr 1; if (transUtc[mid] <= utcSec) { idx = mid; lo = mid + 1 } else hi = mid - 1 }
        return if (idx < 0) utOff[0] else utOff[transType[idx].toInt() and 0xFF]
    }
}

class TzDb(bytes: ByteArray) {
    private val b = leBuf(bytes)
    val version: String
    val offsets = HashMap<String, Int>(); val links = HashMap<String, String>()
    init {
        b.magic("NJTZ"); b.short; val nz = b.short.toInt() and 0xFFFF; val nl = b.short.toInt() and 0xFFFF; version = b.str8()
        val names = ArrayList<String>(nz)
        repeat(nz) { val n = b.str8(); names += n; offsets[n] = b.int }
        repeat(nl) { val a = b.str8(); links[a] = names[b.short.toInt() and 0xFFFF] }
    }
    fun zone(id: String): TzZone? {
        val off = offsets[links[id] ?: id] ?: return null
        val z = b.duplicate().order(ByteOrder.LITTLE_ENDIAN); z.position(off)
        val nt = z.short.toInt() and 0xFFFF
        val u = IntArray(nt); val d = BooleanArray(nt); val a = Array(nt) { "" }
        for (i in 0 until nt) { u[i] = z.int; d[i] = z.get().toInt() == 1; val l = z.get().toInt() and 0xFF; val ab = ByteArray(l); z.get(ab); a[i] = String(ab) }
        val n = z.int; val t = LongArray(n) { z.long }; val ty = ByteArray(n); z.get(ty)
        return TzZone(links[id] ?: id, u, d, a, t, ty, z.str16())
    }
}

// ---------------- wmm2025.bin : magnetic declination ----------------
class Wmm(bytes: ByteArray) {
    val epoch: Double; val validUntil: Double; private val nmax: Int
    private val g: Array<DoubleArray>; private val h: Array<DoubleArray>; private val gd: Array<DoubleArray>; private val hd: Array<DoubleArray>
    init {
        val b = leBuf(bytes); b.magic("NJMG"); b.short; nmax = b.short.toInt(); epoch = b.double; validUntil = b.double
        g = Array(nmax + 1) { DoubleArray(nmax + 1) }; h = Array(nmax + 1) { DoubleArray(nmax + 1) }
        gd = Array(nmax + 1) { DoubleArray(nmax + 1) }; hd = Array(nmax + 1) { DoubleArray(nmax + 1) }
        for (n in 1..nmax) for (m in 0..n) { g[n][m] = b.float.toDouble(); h[n][m] = b.float.toDouble(); gd[n][m] = b.float.toDouble(); hd[n][m] = b.float.toDouble() }
    }
    /** Declination (deg, east positive). latDeg/lonDeg geodetic WGS84, altKm above ellipsoid, decimal year. */
    fun declination(latDeg: Double, lonDeg: Double, altKm: Double, year: Double): Double {
        val a = 6378.137; val bb = 6356.7523142; val re = 6371.2; val e2 = 1 - bb * bb / (a * a)
        val phi = Math.toRadians(latDeg); val lam = Math.toRadians(lonDeg)
        val rc = a / Math.sqrt(1 - e2 * Math.sin(phi) * Math.sin(phi))
        val p = (rc + altKm) * Math.cos(phi); val zz = (rc * (1 - e2) + altKm) * Math.sin(phi)
        val r = Math.hypot(p, zz); val phis = Math.asin(zz / r); val dt = year - epoch
        val s = Math.sin(phis); val c = Math.cos(phis)
        val P = Array(nmax + 1) { DoubleArray(nmax + 1) }; val dP = Array(nmax + 1) { DoubleArray(nmax + 1) }
        P[0][0] = 1.0
        for (n in 1..nmax) for (m in 0..n) {
            if (n == m) {
                if (n == 1) { P[1][1] = c; dP[1][1] = -s } else {
                    val k = Math.sqrt((2.0 * n - 1) / (2.0 * n))
                    P[n][m] = k * c * P[n - 1][m - 1]; dP[n][m] = k * (c * dP[n - 1][m - 1] - s * P[n - 1][m - 1])
                }
            } else {
                val k1 = (2.0 * n - 1) / Math.sqrt((n * n - m * m).toDouble())
                val k2 = if (n - 1 >= m) Math.sqrt(((n - 1) * (n - 1) - m * m).toDouble() / (n * n - m * m)) else 0.0
                P[n][m] = k1 * s * P[n - 1][m] - (if (n >= 2) k2 * P[n - 2][m] else 0.0)
                dP[n][m] = k1 * (s * dP[n - 1][m] + c * P[n - 1][m]) - (if (n >= 2) k2 * dP[n - 2][m] else 0.0)
            }
        }
        var xp = 0.0; var yp = 0.0; var zp = 0.0
        for (n in 1..nmax) {
            val f = Math.pow(re / r, (n + 2).toDouble())
            for (m in 0..n) {
                val gg = g[n][m] + dt * gd[n][m]; val hh = h[n][m] + dt * hd[n][m]
                val cm = Math.cos(m * lam); val sm = Math.sin(m * lam)
                xp += -f * (gg * cm + hh * sm) * dP[n][m]
                yp += f * m * (gg * sm - hh * cm) * P[n][m] / c
                zp += -(n + 1) * f * (gg * cm + hh * sm) * P[n][m]
            }
        }
        val d = phis - phi
        val x = xp * Math.cos(d) - zp * Math.sin(d)
        return Math.toDegrees(Math.atan2(yp, x))
    }
}
